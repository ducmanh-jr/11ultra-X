package com.ducmanh.ultra11x.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.DeadObjectException
import android.os.IBinder
import android.os.RemoteException
import androidx.core.net.toUri
import com.ducmanh.ultra11x.BuildConfig
import com.ducmanh.ultra11x.root.RootResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuState {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY
}

object ShizukuBridge {

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val LEGACY_SHIZUKU_PACKAGE = "moe.shizuku.manager"
    private const val REQUEST_CODE = 1104

    private var initialized = false
    private lateinit var appContext: Context

    private val _state = MutableStateFlow(ShizukuState.NOT_INSTALLED)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private val bindMutex = Mutex()
    @Volatile
    private var userService: IRearShellService? = null
    @Volatile
    private var activeConnection: ServiceConnection? = null
    @Volatile
    private var lastBindError: String? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        activeConnection = null
        refreshState()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
            if (requestCode == REQUEST_CODE) {
                refreshState()
            }
        }

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, RearShellUserService::class.java.name)
        )
            .tag("ultra11x_rear_shell")
            .daemon(false)
            .processNameSuffix("rear_shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    fun init(context: Context) {
        if (initialized) {
            refreshState()
            return
        }
        initialized = true
        appContext = context.applicationContext
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        } catch (_: Exception) {
        }
        refreshState()
    }

    fun isInstalled(context: Context): Boolean {
        return listOf(SHIZUKU_PACKAGE, LEGACY_SHIZUKU_PACKAGE).any { pkg ->
            try {
                context.packageManager.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun refreshState(): ShizukuState {
        if (!initialized) return ShizukuState.NOT_INSTALLED
        val next = when {
            safePingBinder() -> {
                if (!safeIsPreV11() && safeHasPermission()) {
                    ShizukuState.READY
                } else {
                    ShizukuState.PERMISSION_REQUIRED
                }
            }
            isInstalled(appContext) -> ShizukuState.NOT_RUNNING
            else -> ShizukuState.NOT_INSTALLED
        }
        _state.value = next
        return next
    }

    fun isReady(): Boolean = refreshState() == ShizukuState.READY

    fun requestPermission(): Boolean {
        refreshState()
        return try {
            if (safePingBinder() && !safeIsPreV11() && !safeHasPermission()) {
                Shizuku.requestPermission(REQUEST_CODE)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun openOrInstallShizuku(context: Context) {
        for (pkg in listOf(SHIZUKU_PACKAGE, LEGACY_SHIZUKU_PACKAGE)) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            if (launch != null && launchSafely(context, launch)) {
                return
            }
        }
        val market = Intent(Intent.ACTION_VIEW, "market://details?id=$SHIZUKU_PACKAGE".toUri())
            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        if (launchSafely(context, market)) {
            return
        }
        val web = Intent(Intent.ACTION_VIEW, "https://shizuku.rikka.app/download/".toUri())
            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        launchSafely(context, web)
    }

    suspend fun run(cmd: String): RootResult = withContext(Dispatchers.IO) {
        if (!isReady()) {
            return@withContext RootResult(false, -1, "Shizuku chưa sẵn sàng")
        }

        val service = ensureServiceBound()
            ?: return@withContext RootResult(
                false,
                -1,
                "Không kết nối được Shizuku UserService (${lastBindError ?: "hết thời gian chờ"})"
            )

        return@withContext try {
            val raw = service.exec(cmd) ?: return@withContext RootResult(false, -1, "Kết quả rỗng")
            val sep = raw.indexOf('\n')
            val codeStr = if (sep >= 0) raw.substring(0, sep) else raw
            val output = if (sep >= 0) raw.substring(sep + 1).trim() else ""
            val code = codeStr.trim().toIntOrNull() ?: -1
            RootResult(code == 0, code, output)
        } catch (_: DeadObjectException) {
            userService = null
            activeConnection = null
            RootResult(false, -1, "Mất kết nối Shizuku UserService")
        } catch (_: RemoteException) {
            userService = null
            activeConnection = null
            RootResult(false, -1, "Mất kết nối Shizuku UserService")
        } catch (e: Exception) {
            RootResult(false, -1, e.message ?: e.javaClass.simpleName)
        }
    }

    private suspend fun ensureServiceBound(): IRearShellService? {
        userService?.let { existing ->
            if (existing.asBinder().isBinderAlive) {
                return existing
            }
            userService = null
        }

        return bindMutex.withLock {
            userService?.let { existing ->
                if (existing.asBinder().isBinderAlive) {
                    return@withLock existing
                }
                userService = null
            }

            val first = attemptBindOnce()
            if (first != null) return@withLock first

            if (isReady()) {
                delay(300L)
                return@withLock attemptBindOnce()
            }
            null
        }
    }

    private suspend fun attemptBindOnce(): IRearShellService? {
        val prev = activeConnection
        if (prev != null) {
            try {
                withContext(Dispatchers.Main) {
                    Shizuku.unbindUserService(userServiceArgs, prev, true)
                }
            } catch (_: Exception) {
            }
        }
        activeConnection = null
        userService = null
        lastBindError = null

        val deferred = CompletableDeferred<IRearShellService?>()
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val stub = service?.let { IRearShellService.Stub.asInterface(it) }
                if (activeConnection === this) {
                    userService = stub
                }
                deferred.complete(stub)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (activeConnection === this) {
                    userService = null
                    activeConnection = null
                }
            }
        }
        activeConnection = conn

        return try {
            withContext(Dispatchers.Main) {
                Shizuku.bindUserService(userServiceArgs, conn)
            }
            val bound = withTimeoutOrNull(6000L) { deferred.await() }
            if (bound == null) {
                lastBindError = "hết thời gian chờ"
                if (activeConnection === conn) {
                    activeConnection = null
                }
            }
            bound
        } catch (e: Exception) {
            lastBindError = e.message ?: e.javaClass.simpleName
            if (activeConnection === conn) {
                activeConnection = null
            }
            null
        }
    }

    private fun safePingBinder(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Exception) {
        false
    }

    private fun safeIsPreV11(): Boolean = try {
        Shizuku.isPreV11()
    } catch (_: Exception) {
        true
    }

    private fun safeHasPermission(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) {
        false
    }

    private fun launchSafely(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}
