package com.ducmanh.ultra11x.display

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Display
import android.widget.Toast
import com.ducmanh.ultra11x.BuildConfig
import com.ducmanh.ultra11x.data.AppWakeMode
import com.ducmanh.ultra11x.data.BankBlockReason
import com.ducmanh.ultra11x.data.RearGifItem
import com.ducmanh.ultra11x.data.RearHubConfig
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.root.RootManager
import com.ducmanh.ultra11x.service.BankModeWidgetProvider
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.shizuku.ShizukuState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object RearDisplayEngine {

    private var initialized = false
    private lateinit var appContext: Context
    private lateinit var displayManager: DisplayManager
    private lateinit var powerManager: PowerManager
    private lateinit var usageStatsManager: UsageStatsManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val debugToggleMutex = Mutex()

    private var configJob: Job? = null
    private var shizukuStateJob: Job? = null
    private var appPollJob: Job? = null
    private var keepAwakeJob: Job? = null
    private var restoreStockJob: Job? = null

    private var lastWakeMs = 0L
    private var lastIconLaunchMs = 0L
    private var lastIconPkg: String? = null
    private var lastForegroundPkg: String? = null
    private var lastResumedTimestamp = 0L
    private var hasSeededForegroundPkg = false
    private var lastObservedShizukuState: ShizukuState? = null
    private var autoGrantAttempted = false
    private val lastDisplayStates = mutableMapOf<Int, Int>()

    private val baseHomePackages = setOf(
        "com.miui.home",
        "com.android.launcher",
        "com.android.launcher3"
    )

    private val baseSystemIgnoredPackages = setOf(
        "com.android.systemui",
        "com.xiaomi.misubscreenui",
        "com.android.permissioncontroller",
        "com.google.android.inputmethod.latin",
        "com.miui.securityadd",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.notification",
        "com.xiaomi.xmsf"
    )

    private val debugSettingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            if (!initialized) return
            val status = PermissionNavigator.readDevDebugStatus(appContext)
            RearHubRepository.setDevDebugStatus(status)
            RearHubRepository.setHasOneTapPermission(
                PermissionNavigator.hasWriteSecureSettings(appContext)
            )
            BankModeWidgetProvider.updateAll(appContext)
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            if (!initialized) return
            RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(appContext))
        }

        override fun onDisplayRemoved(displayId: Int) {
            if (!initialized) return
            lastDisplayStates.remove(displayId)
            RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(appContext))
        }

        override fun onDisplayChanged(displayId: Int) {
            if (!initialized) return
            RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(appContext))
            if (displayId == Display.DEFAULT_DISPLAY) return

            val display = displayManager.getDisplay(displayId) ?: return
            val prevState = lastDisplayStates[displayId] ?: Display.STATE_UNKNOWN
            val newState = display.state
            lastDisplayStates[displayId] = newState

            val cfg = RearHubRepository.config.value
            if (newState == Display.STATE_OFF) {
                lastIconLaunchMs = 0L
                if (RearAppIconActivity.isShowingGifOnRear) {
                    RearHubRepository.requestDismissIcon()
                }
                return
            }

            if (prevState != Display.STATE_ON &&
                newState == Display.STATE_ON &&
                cfg.masterEnabled &&
                cfg.gifModeEnabled &&
                !RearHubRepository.bankActionBusy.value &&
                !debugToggleMutex.isLocked &&
                !RearAppIconActivity.isShowingOnRear &&
                (System.currentTimeMillis() - lastIconLaunchMs > 1800L) &&
                RearHubRepository.gifItems.value.any { it.enabled }
            ) {
                showRandomGifOnRearAsync()
            }
        }
    }

    fun init(context: Context) {
        if (initialized) {
            refreshStatus(probeRoot = false)
            return
        }
        initialized = true
        appContext = context.applicationContext
        displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        usageStatsManager =
            appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        RearHubRepository.init(appContext)
        ShizukuBridge.init(appContext)

        RearDisplayInspector.listDisplays(appContext).forEach { info ->
            displayManager.getDisplay(info.displayId)?.let { d ->
                lastDisplayStates[info.displayId] = d.state
            }
        }
        displayManager.registerDisplayListener(displayListener, null)

        try {
            val cr = appContext.contentResolver
            listOf(
                Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
                Settings.Global.getUriFor("adb_wifi_enabled"),
                Settings.Global.getUriFor(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
            ).forEach { uri ->
                if (uri != null) cr.registerContentObserver(uri, false, debugSettingsObserver)
            }
        } catch (_: Exception) {
        }

        configJob = scope.launch {
            RearHubRepository.config.collect { cfg ->
                evaluateAppWatcher(cfg)
                if (!cfg.masterEnabled || !cfg.keepAwakeEnforced) {
                    keepAwakeJob?.cancel()
                    keepAwakeJob = null
                }
                if (!cfg.masterEnabled) {
                    restoreStockJob?.cancel()
                    restoreStockJob = null
                    RearHubRepository.requestDismissIcon()
                }
            }
        }

        shizukuStateJob = scope.launch {
            ShizukuBridge.state.collect { st ->
                val prev = lastObservedShizukuState
                lastObservedShizukuState = st
                if (st != ShizukuState.READY) {
                    autoGrantAttempted = false
                    RearHubRepository.setHasOneTapPermission(
                        PermissionNavigator.hasWriteSecureSettings(appContext)
                    )
                } else if (prev != ShizukuState.READY) {
                    RearHubRepository.setRootReady(true)
                    val timeoutMs = RootManager.readSystemSubscreenTimeoutMs(appContext)
                    RearHubRepository.setSystemTimeoutMs(timeoutMs)
                    if (!RearHubRepository.config.value.masterEnabled) {
                        return@collect
                    }
                    RearHubRepository.setStatusLog(
                        "Shizuku đã sẵn sàng (không cần Root). Bạn có thể đổi thời gian sáng hoặc bật màn phụ ngay."
                    )
                    val hasNow = PermissionNavigator.hasWriteSecureSettings(appContext)
                    RearHubRepository.setHasOneTapPermission(hasNow)
                    // Silently auto-grant WRITE_SECURE_SETTINGS once per Shizuku session
                    if (!autoGrantAttempted && !hasNow) {
                        autoGrantAttempted = true
                        val res = RootManager.grantWriteSecureSettings(appContext)
                        if (res.ok) delay(150L)
                        val grantedAfter = PermissionNavigator.hasWriteSecureSettings(appContext)
                        RearHubRepository.setHasOneTapPermission(grantedAfter)
                        if (grantedAfter) {
                            RearHubRepository.setBankActionFeedback("✓ Đã tự cấp quyền bật/tắt 1 chạm!")
                            Toast.makeText(
                                appContext,
                                "✓ Đã tự cấp quyền bật/tắt 1 chạm!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }

        refreshStatus(probeRoot = false)
    }

    fun refreshStatus(probeRoot: Boolean = false) {
        if (!initialized) return
        RearHubRepository.setDevDebugStatus(PermissionNavigator.readDevDebugStatus(appContext))
        RearHubRepository.setHasOneTapPermission(
            PermissionNavigator.hasWriteSecureSettings(appContext)
        )
        RearHubRepository.setStockSensorStates(
            gestureWakeup = RootManager.readStockSubscreenBool(appContext, "subscreen_gesture_wakeup", true),
            faceUpWakeup = RootManager.readStockSubscreenBool(appContext, "sub_screen_face_up", true)
        )
        BankModeWidgetProvider.updateAll(appContext)
        val list = RearDisplayInspector.listDisplays(appContext)
        RearHubRepository.setDisplays(list)
        list.forEach { info ->
            displayManager.getDisplay(info.displayId)?.let { d ->
                lastDisplayStates[info.displayId] = d.state
            }
        }
        evaluateAppWatcher(RearHubRepository.config.value)

        scope.launch {
            val shizukuState = ShizukuBridge.refreshState()
            val timeoutMs = RootManager.readSystemSubscreenTimeoutMs(appContext)
            RearHubRepository.setSystemTimeoutMs(timeoutMs)

            if (shizukuState == ShizukuState.READY) {
                RearHubRepository.setRootReady(true)
                if (probeRoot) {
                    val msg = "✓ Đã quét lại • Shizuku sẵn sàng"
                    RearHubRepository.setStatusLog(msg)
                    RearHubRepository.showNotice(msg)
                }
            } else if (probeRoot) {
                val hasSu = RootManager.isSuBinaryPresent()
                if (hasSu && RootManager.requestRoot()) {
                    RearHubRepository.setRootReady(true)
                    val msg = "✓ Đã quét lại • Root sẵn sàng"
                    RearHubRepository.setStatusLog(msg)
                    RearHubRepository.showNotice(msg)
                } else {
                    RearHubRepository.setRootReady(false)
                    val msg = when (shizukuState) {
                        ShizukuState.PERMISSION_REQUIRED ->
                            "Đã thấy Shizuku đang chạy — bấm 'Cấp quyền Shizuku' để kích hoạt."
                        ShizukuState.NOT_RUNNING ->
                            "Shizuku chưa bật — mở app Shizuku bấm Bắt đầu."
                        ShizukuState.NOT_INSTALLED ->
                            "Chưa cài Shizuku (miễn phí, không cần Root)."
                        ShizukuState.READY ->
                            "✓ Đã quét lại • Shizuku sẵn sàng"
                    }
                    RearHubRepository.setStatusLog(msg)
                    RearHubRepository.showNotice(msg, isError = true)
                }
            }
        }
    }

    fun applyTimeoutSeconds(seconds: Int) {
        if (!initialized) return
        val ms = if (seconds == 0) 2_147_483_647L else seconds * 1000L

        scope.launch {
            val beforeMs = RootManager.readSystemSubscreenTimeoutMs(appContext)
            if (beforeMs != null && beforeMs in 5_000L..60_000L) {
                RearHubRepository.saveStockTimeoutMs(beforeMs)
            }
            val res = RootManager.setSystemSubscreenTimeoutMs(ms)
            val actual = RootManager.readSystemSubscreenTimeoutMs(appContext)
            RearHubRepository.setSystemTimeoutMs(actual)

            if (res.ok) {
                RearHubRepository.setLastRawError(null)
                RearHubRepository.updateConfig { it.copy(timeoutSeconds = seconds) }
                RearHubRepository.setRootReady(true)
                val okMsg = "✓ Đã đổi thời gian sáng: ${formatTimeoutLabel(seconds)}"
                RearHubRepository.setStatusLog(
                    "Đã đổi thời gian sáng màn phụ thành ${formatTimeoutLabel(seconds)} (subscreen_display_time=${actual ?: ms} ms)."
                )
                RearHubRepository.showNotice(okMsg)
            } else {
                if (!ShizukuBridge.isReady()) {
                    RearHubRepository.setRootReady(false)
                }
                val detail = res.output.ifBlank { "exit=${res.exitCode}" }
                val diag = try {
                    RootManager.collectShellDiagnostic()
                } catch (_: Exception) {
                    ""
                }
                val full = buildString {
                    append("cmd=settings put system subscreen_display_time ")
                    append(ms)
                    append("\nexit=")
                    append(res.exitCode)
                    append('\n')
                    append(detail)
                    if (diag.isNotBlank()) {
                        append("\n---\n")
                        append(diag)
                    }
                }
                RearHubRepository.setLastRawError(full)
                val msg = "Chưa đổi được thời gian sáng: $detail"
                RearHubRepository.setStatusLog(msg)
                RearHubRepository.showNotice(msg, isError = true, copyText = full)
            }
        }
    }

    fun wakeRearScreenAsync(reason: String) {
        if (!initialized) return
        scope.launch {
            wakeRearScreen(reason)
        }
    }

    suspend fun wakeRearScreenNow(): Boolean {
        if (!initialized) return false
        return wakeRearScreen("Bật thủ công")
    }

    private var lastNotifPkg: String? = null
    private var lastNotifMs = 0L

    fun testAppIconPreview() {
        if (!initialized) return
        scope.launch {
            showRearAppIcon(
                targetPkg = appContext.packageName,
                durationSec = RearHubRepository.config.value.appIconDurationSec,
                isHome = false,
                bypassThrottle = true
            )
        }
    }

    fun testRearNotificationPreview() {
        if (!initialized) return
        scope.launch {
            val cfg = RearHubRepository.config.value
            val title = if (cfg.showNotificationContent) "11ultra-X" else "Thông báo mới"
            val text = if (cfg.showNotificationContent) {
                "Thử hiển thị thông báo trên màn hình phụ"
            } else {
                null
            }
            showRearAppIcon(
                targetPkg = appContext.packageName,
                durationSec = cfg.appIconDurationSec,
                isHome = false,
                bypassThrottle = true,
                notifTitle = title,
                notifText = text
            )
        }
    }

    fun grantNotificationAccessAsync(onNeedManualFallback: () -> Unit) {
        if (!initialized) return
        scope.launch {
            if (PermissionNavigator.hasNotificationAccess(appContext)) {
                RearHubRepository.showNotice("✓ Đã có quyền đọc thông báo")
                return@launch
            }
            if (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()) {
                RootManager.grantNotificationListener(appContext)
                delay(180L)
            }
            if (PermissionNavigator.hasNotificationAccess(appContext)) {
                RearHubRepository.showNotice("✓ Đã cấp quyền đọc thông báo")
            } else {
                RearHubRepository.showNotice("Hãy bật 11ultra-X trong Quyền truy cập thông báo")
                onNeedManualFallback()
            }
        }
    }

    fun onNotificationPosted(pkg: String, title: String?, text: String?) {
        if (!initialized) return
        val cfg = RearHubRepository.config.value
        if (!cfg.masterEnabled || !cfg.showNotificationsOnRear) return
        if (RearHubRepository.bankActionBusy.value || debugToggleMutex.isLocked) return
        if (PermissionNavigator.readDevDebugStatus(appContext).isBankSafe) return
        if (!ShizukuBridge.isReady() && !RearHubRepository.rootReady.value) return

        val target = RearDisplayInspector.findTargetRearDisplay(appContext, null)
        val rearDisplayOn = target != null &&
            displayManager.getDisplay(target.displayId)?.state == Display.STATE_ON
        val wasStockOrGifShowing = rearDisplayOn &&
            (!RearAppIconActivity.isShowingOnRear || RearAppIconActivity.isShowingGifOnRear)
        val mainScreenOn = powerManager.isInteractive

        // Rule V2: When main screen is OFF/locked AND rear screen is idle (OFF),
        // yield 100% to Xiaomi's native LightNotificationService.
        if (!mainScreenOn && !rearDisplayOn) return

        val now = System.currentTimeMillis()
        if (pkg == lastNotifPkg && now - lastNotifMs < 1500L) return
        lastNotifPkg = pkg
        lastNotifMs = now

        val displayTitle = if (cfg.showNotificationContent) {
            title?.takeIf { it.isNotBlank() } ?: resolveAppLabel(pkg)
        } else {
            resolveAppLabel(pkg)
        }
        val displayText = if (cfg.showNotificationContent) {
            text?.takeIf { it.isNotBlank() }
        } else {
            "Thông báo mới"
        }

        scope.launch {
            showRearAppIcon(
                targetPkg = pkg,
                durationSec = cfg.appIconDurationSec,
                isHome = false,
                bypassThrottle = true,
                notifTitle = displayTitle,
                notifText = displayText,
                returnToStockOnFinish = wasStockOrGifShowing
            )
        }
    }

    fun scanSubscreenSettingsAsync() {
        if (!initialized) return
        scope.launch {
            RearHubRepository.setSubscreenScanBusy(true)
            RearHubRepository.setSubscreenScanResult("Đang thu thập toàn bộ trạng thái ứng dụng, quyền, màn hình và khóa cảm biến...")
            val localReport = buildLocalDiagnosticSnapshot()
            val res = RootManager.scanSubscreenSettingsKeys()
            RearHubRepository.setSubscreenScanBusy(false)
            val shellSection = if (res.ok) {
                res.output.trim().ifBlank { "[shell]\nempty" }
            } else {
                val detail = res.output.ifBlank { "exit=${res.exitCode}" }
                "[shell]\nunavailable=$detail"
            }
            val fullReport = "$localReport\n$shellSection"
            RearHubRepository.setSubscreenScanResult(fullReport)
            if (res.ok) {
                RearHubRepository.setStatusLog("Đã quét xong chẩn đoán toàn hệ thống.")
                RearHubRepository.showNotice("✓ Đã quét xong chẩn đoán toàn hệ thống")
            } else {
                RearHubRepository.setStatusLog("Đã quét trạng thái app (chưa có shell Shizuku/Root).")
                RearHubRepository.showNotice("Đã quét phần app (chưa có Shizuku/Root)")
            }
        }
    }

    private fun buildLocalDiagnosticSnapshot(): String {
        val cfg = RearHubRepository.config.value
        val devDebug = PermissionNavigator.readDevDebugStatus(appContext)
        val displays = RearHubRepository.displays.value
        val displayLines = if (displays.isEmpty()) {
            "none"
        } else {
            displays.joinToString("\n") { d ->
                "id=${d.displayId} name=${d.name} ${d.widthPx}x${d.heightPx} state=${d.stateName} default=${d.isDefault}"
            }
        }
        return buildString {
            appendLine("[app]")
            appendLine("version=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("pkg=${appContext.packageName}")
            appendLine("master_enabled=${cfg.masterEnabled}")
            appendLine("shizuku_state=${ShizukuBridge.state.value} ready=${ShizukuBridge.isReady()} root_ready=${RearHubRepository.rootReady.value}")
            appendLine("app_watcher_active=${RearHubRepository.appWatcherActive.value}")
            appendLine("misubscreen_installed=${PermissionNavigator.isMiSubscreenInstalled(appContext)}")
            appendLine("[device]")
            appendLine("model=${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("android=${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) build=${Build.DISPLAY}")
            appendLine("[permissions]")
            appendLine(
                "write_secure=${PermissionNavigator.hasWriteSecureSettings(appContext)} " +
                    "usage=${PermissionNavigator.hasUsageAccess(appContext)} " +
                    "notif_access=${PermissionNavigator.hasNotificationAccess(appContext)} " +
                    "overlay=${PermissionNavigator.canDrawOverlays(appContext)} " +
                    "notif=${PermissionNavigator.hasPostNotificationPermission(appContext)} " +
                    "battery=${PermissionNavigator.isIgnoringBatteryOptimizations(appContext)} " +
                    "install=${PermissionNavigator.canRequestPackageInstalls(appContext)}"
            )
            appendLine(
                "wifi_connected=${PermissionNavigator.isWifiConnected(appContext)} " +
                    "usb_debug=${devDebug.usbDebugOn} wifi_debug=${devDebug.wifiDebugOn} bank_safe=${devDebug.isBankSafe}"
            )
            appendLine("[config]")
            appendLine(
                "timeout_sec=${cfg.timeoutSeconds} keep_awake=${cfg.keepAwakeEnforced} " +
                    "show_icon=${cfg.showAppIconOnLaunch} icon_sec=${cfg.appIconDurationSec} icon_home=${cfg.showIconOnHome}"
            )
            appendLine(
                "wake_on_app=${cfg.wakeOnAppLaunch} wake_mode=${cfg.appWakeMode} wake_pkgs=${cfg.appWakePackages.size} " +
                    "show_notif=${cfg.showNotificationsOnRear} notif_content=${cfg.showNotificationContent} " +
                    "auto_bank=${cfg.autoBankModeOnAppLaunch} bank_pkgs=${cfg.bankAppPackages.size}"
            )
            appendLine(
                "stock_gesture_wakeup=${RearHubRepository.stockGestureWakeup.value} " +
                    "stock_face_up=${RearHubRepository.stockFaceUpWakeup.value} " +
                    "system_timeout_ms=${RearHubRepository.systemTimeoutMs.value}"
            )
            appendLine("[displays_local]")
            appendLine(displayLines)
            appendLine("[logs]")
            appendLine("status_log=${RearHubRepository.statusLog.value}")
            appendLine("last_raw_error=${RearHubRepository.lastRawError.value ?: "none"}")
            append("bank_feedback=${RearHubRepository.bankActionFeedback.value ?: "none"}")
        }
    }

    fun activateBankModeAsync(onFallbackOpenDevOptions: () -> Unit) {
        if (!initialized) return
        scope.launch {
            val ok = activateBankMode("Chế độ Ngân hàng")
            if (!ok) {
                onFallbackOpenDevOptions()
            }
        }
    }

    fun setStockSensorAsync(key: String, label: String, enable: Boolean) {
        if (!initialized) return
        scope.launch {
            val res = RootManager.setStockSubscreenBool(key, enable)
            val actual = RootManager.readStockSubscreenBool(appContext, key, enable)
            RearHubRepository.setStockSensorStates(
                gestureWakeup = RootManager.readStockSubscreenBool(appContext, "subscreen_gesture_wakeup", true),
                faceUpWakeup = RootManager.readStockSubscreenBool(appContext, "sub_screen_face_up", true)
            )
            if (res.ok && actual == enable) {
                RearHubRepository.showNotice(if (enable) "✓ Đã bật $label" else "✓ Đã tắt $label")
            } else {
                val detail = res.output.ifBlank { "exit=${res.exitCode}" }
                RearHubRepository.showNotice("Chưa đổi được $label: $detail", isError = true, copyText = detail)
            }
        }
    }

    fun switchToStockSubscreenQuickAsync() {
        if (!initialized) return
        scope.launch {
            val target = RearDisplayInspector.findTargetRearDisplay(appContext, null)
            if (target != null && target.displayId > 0) {
                val mode = target.mode
                RootManager.doubleTapRearDisplayOnly(
                    rearDisplayId = target.displayId,
                    centerX = mode.physicalWidth / 2,
                    centerY = mode.physicalHeight / 2
                )
            }
        }
    }

    fun sleepRearFromGifDoubleTap(rearDisplayId: Int) {
        if (!initialized || rearDisplayId <= 0) return
        lastIconLaunchMs = 0L
        scope.launch {
            if (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()) {
                RootManager.sleepRearDisplayOnly(rearDisplayId)
            }
        }
    }

    fun showRandomGifOnRearAsync() {
        if (!initialized) return
        scope.launch { showGifOnRear(specificItem = null, bypassThrottle = false) }
    }

    fun showGifPreviewAsync(item: RearGifItem) {
        if (!initialized) return
        scope.launch { showGifOnRear(specificItem = item, bypassThrottle = true) }
    }

    private suspend fun showGifOnRear(specificItem: RearGifItem?, bypassThrottle: Boolean): Boolean {
        val cfg = RearHubRepository.config.value
        if (!cfg.masterEnabled || RearHubRepository.bankActionBusy.value || debugToggleMutex.isLocked) {
            return false
        }
        val now = System.currentTimeMillis()
        if (!bypassThrottle && now - lastIconLaunchMs < 1500L) {
            return false
        }
        val chosen = specificItem ?: RearHubRepository.pickNextRandomGif() ?: return false
        val target = RearDisplayInspector.findTargetRearDisplay(appContext, null)
            ?: return false
        if (target.displayId <= 0) return false

        lastIconLaunchMs = now
        lastIconPkg = appContext.packageName

        if (displayManager.getDisplay(target.displayId)?.state != Display.STATE_ON) {
            RootManager.wakeRearDisplayOnly(target.displayId)
            delay(100L)
        }

        val durMs = if (cfg.timeoutSeconds <= 0) 86_400_000L else cfg.timeoutSeconds * 1000L
        val launchRes = RootManager.launchRearAppIcon(
            appPackage = appContext.packageName,
            rearDisplayId = target.displayId,
            targetPackage = appContext.packageName,
            durationMs = durMs,
            sessionId = now,
            isHome = false,
            returnToStock = false,
            gifPath = chosen.filePath,
            gifScaleMode = cfg.gifScaleMode.name,
            gifClockPos = cfg.gifClockPosition.name,
            gifHaptic = cfg.gifHapticEnabled
        )
        if (launchRes.ok && bypassThrottle) {
            RearHubRepository.showNotice("✓ Đang phát GIF: ${chosen.name}")
        }
        return launchRes.ok
    }

    fun onRearIconClosed(rearDisplayId: Int, returnToStock: Boolean) {
        if (!initialized || rearDisplayId <= 0) return
        val cfg = RearHubRepository.config.value
        if (!cfg.masterEnabled) return
        if (!returnToStock) return
        scope.launch {
            if (cfg.gifModeEnabled && RearHubRepository.gifItems.value.any { it.enabled }) {
                showGifOnRear(specificItem = null, bypassThrottle = true)
            } else if (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()) {
                RootManager.switchToStockSubscreenQuick(rearDisplayId)
            }
        }
    }

    suspend fun restoreStockSubscreenNow(): Boolean {
        if (!initialized) return false
        val cfg = RearHubRepository.config.value
        if (cfg.masterEnabled && cfg.gifModeEnabled && RearHubRepository.gifItems.value.any { it.enabled }) {
            return showGifOnRear(specificItem = null, bypassThrottle = true)
        }
        val target = RearDisplayInspector.findTargetRearDisplay(appContext, null)
        if (target == null || target.displayId <= 0) {
            RearHubRepository.showNotice("Không tìm thấy màn hình phụ (displayId ≠ 0)", isError = true)
            return false
        }
        if (RearAppIconActivity.isShowingOnRear) {
            RearHubRepository.requestDismissIcon()
            delay(240L)
        }
        // Clean, zero-blink path first: wake + SUB_SCREEN_TIME_ON + no-animation reorder-to-front
        val wakeRes = RootManager.wakeRearDisplayOnly(target.displayId)
        RootManager.triggerXiaomiSubscreenTimeOn()
        delay(100L)
        var res = RootManager.switchToStockSubscreenQuick(target.displayId)
        delay(180L)
        val state = displayManager.getDisplay(target.displayId)?.state ?: Display.STATE_UNKNOWN
        // Only reset subscreen_switch (0 -> 1) if Display #2 is genuinely stuck OFF
        if (state != Display.STATE_ON || !wakeRes.ok) {
            res = RootManager.restoreStockSubscreen(target.displayId)
        }
        if (res.ok) {
            RearHubRepository.setStatusLog("✓ Đã khôi phục màn hình phụ mặc định (ID=${target.displayId}).")
            RearHubRepository.showNotice("✓ Đã khôi phục màn hình phụ mặc định")
        } else {
            val detail = res.output.ifBlank { "exit=${res.exitCode}" }
            RearHubRepository.showNotice("Chưa khôi phục được: $detail", isError = true, copyText = detail)
        }
        return res.ok
    }

    fun restoreStockSubscreenAsync() {
        if (!initialized) return
        scope.launch {
            restoreStockSubscreenNow()
        }
    }

    private fun stopRearOverrides() {
        restoreStockJob?.cancel()
        restoreStockJob = null
        RearHubRepository.requestDismissIcon()
        keepAwakeJob?.cancel()
        keepAwakeJob = null
    }

    fun onMainUiFinishing() {
        if (!initialized) return
        stopRearOverrides()
    }

    fun toggleFromTileAsync(onUpdated: () -> Unit) {
        if (!initialized) return
        scope.launch {
            val status = PermissionNavigator.readDevDebugStatus(appContext)
            val isActive = RearHubRepository.config.value.masterEnabled && !status.isBankSafe
            if (!isActive) {
                enableDebuggingForUltra()
                onUpdated()
                BankModeWidgetProvider.updateAll(appContext)
            } else {
                val ok = activateBankMode("Ô cài đặt nhanh")
                onUpdated()
                BankModeWidgetProvider.updateAll(appContext)
                Toast.makeText(
                    appContext,
                    if (ok) "✓ Đã TẮT 11ultra-X — Màn phụ về mặc định"
                    else "Cần cấp quyền 1 chạm trong tab Shizuku",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    suspend fun activateBankMode(reason: String = "Thủ công"): Boolean = debugToggleMutex.withLock {
        if (!initialized) return@withLock false
        RearHubRepository.setBankActionBusy(true)
        try {
        // Phase 1: Instant Lock & Cleanup
        RearHubRepository.updateConfig { it.copy(masterEnabled = false) }
        evaluateAppWatcher(RearHubRepository.config.value)
        stopRearOverrides()
        BankModeWidgetProvider.updateAll(appContext)
        delay(120L)

        val before = PermissionNavigator.readDevDebugStatus(appContext)
        RearHubRepository.setDevDebugStatus(before)

        // Phase 2: Wait up to 2000ms for Shizuku cold-start bind BEFORE touching ADB/debugging
        if (!ShizukuBridge.isReady() && !RootManager.isSuBinaryPresent()) {
            repeat(20) {
                if (ShizukuBridge.refreshState() == ShizukuState.READY || ShizukuBridge.isReady()) {
                    return@repeat
                }
                delay(100L)
            }
        }

        // Atomic Handover: restore stock timeout -> reset sensors -> bring SubScreenMainActivity to top -> SUB_SCREEN_TIME_ON
        var handedOverToStock = false
        if (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()) {
            try {
                val stockTimeoutMs = RearHubRepository.loadStockTimeoutMs()
                val curTimeoutMs = RootManager.readSystemSubscreenTimeoutMs(appContext)
                if (curTimeoutMs != null && curTimeoutMs != stockTimeoutMs) {
                    RootManager.setSystemSubscreenTimeoutMs(stockTimeoutMs)
                    RearHubRepository.setSystemTimeoutMs(stockTimeoutMs)
                }
                val sensorRes = RootManager.resetStockSubscreenSensors()
                val rearTarget = RearDisplayInspector.findTargetRearDisplay(appContext, null)
                if (rearTarget != null && rearTarget.displayId > 0) {
                    RootManager.switchToStockSubscreenQuick(rearTarget.displayId)
                }
                val timeOnRes = RootManager.triggerXiaomiSubscreenTimeOn()
                handedOverToStock = sensorRes.ok || timeOnRes.ok
                // Allow misubscreenui time to process handover BEFORE tearing down adbd/Shizuku
                delay(250L)
            } catch (_: Exception) {
            }
        }

        if (before.isBankSafe) {
            BankModeWidgetProvider.updateAll(appContext)
            val msg = if (handedOverToStock) {
                "✓ Đã TẮT 11ultra-X & khôi phục màn phụ mặc định."
            } else {
                "Đã tắt gỡ lỗi sẵn — Shizuku chưa chạy nên chưa reset cảm biến màn phụ."
            }
            RearHubRepository.setStatusLog(msg)
            RearHubRepository.showNotice(msg, isError = !handedOverToStock)
            return@withLock true
        }

        // Fast direct toggle via WRITE_SECURE_SETTINGS (instant 5ms, no Shizuku required)
        val directSafe = PermissionNavigator.setUsbWifiDebuggingDirect(appContext, enable = false)
        if (!directSafe) {
            val hasPrivilege = ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()
            if (hasPrivilege) {
                try {
                    RootManager.disableDevAndAdbForBank()
                } catch (_: Exception) {
                    // Expected when adbd stops and tears down Shizuku mid-call
                }
            }
        }

        val after = waitForDebugState(maxAttempts = 6, stepMs = 100L) { it.isBankSafe }
        RearHubRepository.setDevDebugStatus(after)
        BankModeWidgetProvider.updateAll(appContext)
        val shizukuAfter = ShizukuBridge.refreshState()
        if (shizukuAfter != ShizukuState.READY) {
            RearHubRepository.setRootReady(false)
        }

        if (after.isBankSafe) {
            stopRearOverrides()
            RearHubRepository.setBankActionFeedback(null)
            RearHubRepository.setStatusLog(
                "✓ Đã tắt Gỡ lỗi USB & Wi-Fi ($reason) — Quay về mặc định & an toàn vào Ngân hàng."
            )
            RearHubRepository.showNotice("✓ Đã tắt gỡ lỗi — quay về mặc định")
            return@withLock true
        }

        val remaining = buildList {
            if (after.usbDebugOn) add("Gỡ lỗi USB")
            if (after.wifiDebugOn) add("Gỡ lỗi Wi-Fi")
        }
        val errMsg = "Chưa tắt hết (${remaining.joinToString(", ")})"
        RearHubRepository.setStatusLog("$errMsg — hãy mở Tùy chọn nhà phát triển để tắt.")
        RearHubRepository.showNotice(errMsg, isError = true, copyText = errMsg)
        if (reason.startsWith("Mở ")) {
            Toast.makeText(
                appContext,
                "Chưa tắt được ${remaining.joinToString(", ")} — mở 11ultra-X để cấp quyền 1 chạm",
                Toast.LENGTH_LONG
            ).show()
        }
        if (!PermissionNavigator.hasWriteSecureSettings(appContext) && !ShizukuBridge.isReady()) {
            RearHubRepository.emitBankBlock(BankBlockReason.NEED_ONE_TAP_PERMISSION)
        } else {
            RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
        }
        return@withLock false
        } finally {
            RearHubRepository.setBankActionBusy(false)
        }
    }

    suspend fun enableDebuggingForUltra(): Boolean = debugToggleMutex.withLock {
        if (!initialized) return@withLock false
        RearHubRepository.setBankActionBusy(true)
        try {
        val wifiConnected = PermissionNavigator.isWifiConnected(appContext)
        val hasSu = RootManager.isSuBinaryPresent()
        // Rule V3: Without Wi-Fi (and without Root), stay OFF and clearly require Wi-Fi
        if (!wifiConnected && !hasSu) {
            RearHubRepository.updateConfig { it.copy(masterEnabled = false) }
            val msg = "Yêu cầu kết nối Wi-Fi (hoặc Hotspot 5 giây) để bật lại 11ultra-X"
            RearHubRepository.setStatusLog(msg)
            RearHubRepository.setBankActionFeedback(msg)
            RearHubRepository.showNotice(msg, isError = true)
            Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
            BankModeWidgetProvider.updateAll(appContext)
            return@withLock false
        }

        // Snapshot current stock timeout before enabling 11ultra-X
        val curStockMs = RootManager.readSystemSubscreenTimeoutMs(appContext)
        if (curStockMs != null && curStockMs in 5_000L..60_000L) {
            RearHubRepository.saveStockTimeoutMs(curStockMs)
        }

        val usbRes = PermissionNavigator.setUsbDebuggingDirectResult(appContext, enable = true)
        var wifiError: String? = null
        if (wifiConnected) {
            if (usbRes.wrote) delay(80L)
            val wifiRes = PermissionNavigator.setWifiDebuggingDirectResult(appContext, enable = true)
            wifiError = wifiRes.error
        }

        // Fallback via Shizuku/Root shell if WRITE_SECURE_SETTINGS was denied or missing
        if (!usbRes.wrote || (wifiConnected && wifiError != null)) {
            if (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()) {
                try {
                    RootManager.enableUsbWifiDebugging(includeWifi = wifiConnected)
                } catch (_: Exception) {
                }
            }
        }

        val after = waitForDebugState(maxAttempts = 8, stepMs = 125L) { st ->
            if (wifiConnected) st.usbDebugOn && st.wifiDebugOn else st.usbDebugOn
        }
        RearHubRepository.setDevDebugStatus(after)
        RearHubRepository.setHasOneTapPermission(
            PermissionNavigator.hasWriteSecureSettings(appContext)
        )

        if (!after.isBankSafe) {
            RearHubRepository.updateConfig { it.copy(masterEnabled = true) }
            BankModeWidgetProvider.updateAll(appContext)
            evaluateAppWatcher(RearHubRepository.config.value)
            val msg = when {
                wifiConnected && after.usbDebugOn && !after.wifiDebugOn ->
                    "✓ Đã bật USB • Wi-Fi debug chưa bật lại được"
                wifiConnected ->
                    "✓ Đã bật USB & Wi-Fi — mở Shizuku bấm Bắt đầu"
                else ->
                    "✓ Đã bật USB • Nối Wi-Fi để bật Gỡ lỗi Wi-Fi"
            }
            RearHubRepository.setStatusLog(msg)
            RearHubRepository.setBankActionFeedback(null)
            RearHubRepository.showNotice(msg)
            return@withLock true
        }
        val errDetail = usbRes.error ?: wifiError
        val missing = when {
            errDetail == "MISSING_WRITE_SECURE_SETTINGS" || !PermissionNavigator.hasWriteSecureSettings(appContext) -> {
                RearHubRepository.emitBankBlock(BankBlockReason.NEED_ONE_TAP_PERMISSION)
                "Chưa có quyền 1 chạm — bấm Cấp trong tab Shizuku hoặc cấp qua cáp USB"
            }
            !errDetail.isNullOrBlank() -> {
                RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                "Chưa bật được gỡ lỗi: $errDetail"
            }
            else -> {
                RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                "Chưa bật được USB & Wi-Fi"
            }
        }
        // Rollback to OFF if debugging failed to turn on
        RearHubRepository.updateConfig { it.copy(masterEnabled = false) }
        BankModeWidgetProvider.updateAll(appContext)
        RearHubRepository.setStatusLog(missing)
        RearHubRepository.setBankActionFeedback(missing)
        RearHubRepository.showNotice(missing, isError = true, copyText = errDetail ?: missing)
        return@withLock false
        } finally {
            RearHubRepository.setBankActionBusy(false)
        }
    }

    fun enableDebuggingAsync(
        onSuccessOpenShizuku: () -> Unit = {},
        onFallbackOpenDevOptions: () -> Unit = {}
    ) {
        if (!initialized) return
        scope.launch {
            if (enableDebuggingForUltra()) {
                onSuccessOpenShizuku()
            } else {
                onFallbackOpenDevOptions()
            }
        }
    }

    fun setUsbDebuggingAsync(enable: Boolean) {
        if (!initialized) return
        scope.launch {
            debugToggleMutex.withLock {
                val direct = PermissionNavigator.setUsbDebuggingDirectResult(appContext, enable)
                var shellErr: String? = null
                if (!direct.wrote && (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent())) {
                    try {
                        val r = RootManager.setUsbDebugging(enable)
                        if (!r.ok) shellErr = r.output
                    } catch (e: Exception) {
                        shellErr = e.message
                    }
                }

                val after = waitForDebugState { it.usbDebugOn == enable }
                RearHubRepository.setDevDebugStatus(after)
                RearHubRepository.setHasOneTapPermission(
                    PermissionNavigator.hasWriteSecureSettings(appContext)
                )
                BankModeWidgetProvider.updateAll(appContext)
                ShizukuBridge.refreshState()

                if (after.usbDebugOn != enable) {
                    val msg = when {
                        !PermissionNavigator.hasWriteSecureSettings(appContext) && !ShizukuBridge.isReady() -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_ONE_TAP_PERMISSION)
                            "Cần cấp quyền 1 chạm (hoặc cấp qua cáp USB) để bật/tắt Gỡ lỗi USB"
                        }
                        !shellErr.isNullOrBlank() -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                            "Gỡ lỗi USB lỗi: $shellErr"
                        }
                        direct.error != null && direct.error != "MISSING_WRITE_SECURE_SETTINGS" -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                            "Gỡ lỗi USB lỗi: ${direct.error}"
                        }
                        else -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                            "Không đổi được Gỡ lỗi USB — kiểm tra 'Gỡ lỗi USB (Cài đặt bảo mật)'"
                        }
                    }
                    RearHubRepository.setBankActionFeedback(msg)
                    RearHubRepository.showNotice(msg, isError = true, copyText = shellErr ?: direct.error ?: msg)
                } else {
                    if (after.isBankSafe) {
                        stopRearOverrides()
                        RearHubRepository.setRootReady(false)
                    }
                    RearHubRepository.setBankActionFeedback(null)
                    RearHubRepository.showNotice(
                        if (after.isBankSafe) "✓ Đã tắt gỡ lỗi — quay về mặc định"
                        else if (enable) "✓ Đã bật Gỡ lỗi USB" else "✓ Đã tắt Gỡ lỗi USB"
                    )
                }
            }
        }
    }

    fun setWifiDebuggingAsync(enable: Boolean) {
        if (!initialized) return
        scope.launch {
            debugToggleMutex.withLock {
                if (enable && !PermissionNavigator.isWifiConnected(appContext)) {
                    val msg = "Cần kết nối mạng Wi-Fi để bật Gỡ lỗi Wi-Fi"
                    RearHubRepository.setBankActionFeedback(msg)
                    RearHubRepository.showNotice(msg, isError = true)
                    RearHubRepository.emitBankBlock(BankBlockReason.NEED_WIFI)
                    return@withLock
                }

                val direct = PermissionNavigator.setWifiDebuggingDirectResult(appContext, enable)
                var shellErr: String? = null
                if (!direct.wrote && (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent())) {
                    try {
                        val r = RootManager.setWifiDebugging(enable)
                        if (!r.ok) shellErr = r.output
                    } catch (e: Exception) {
                        shellErr = e.message
                    }
                }

                val after = waitForDebugState { it.wifiDebugOn == enable }
                RearHubRepository.setDevDebugStatus(after)
                RearHubRepository.setHasOneTapPermission(
                    PermissionNavigator.hasWriteSecureSettings(appContext)
                )
                BankModeWidgetProvider.updateAll(appContext)
                ShizukuBridge.refreshState()

                if (after.wifiDebugOn != enable) {
                    val msg = when {
                        !PermissionNavigator.hasWriteSecureSettings(appContext) && !ShizukuBridge.isReady() -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_ONE_TAP_PERMISSION)
                            "Cần cấp quyền 1 chạm (hoặc cấp qua cáp USB) để bật/tắt Gỡ lỗi Wi-Fi"
                        }
                        enable && !PermissionNavigator.isWifiConnected(appContext) -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_WIFI)
                            "Cần kết nối mạng Wi-Fi để bật Gỡ lỗi Wi-Fi"
                        }
                        !shellErr.isNullOrBlank() -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                            "Gỡ lỗi Wi-Fi lỗi: $shellErr"
                        }
                        direct.error != null && direct.error != "MISSING_WRITE_SECURE_SETTINGS" -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                            "Gỡ lỗi Wi-Fi lỗi: ${direct.error}"
                        }
                        else -> {
                            RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                            "Không đổi được Gỡ lỗi Wi-Fi — kiểm tra 'Gỡ lỗi USB (Cài đặt bảo mật)'"
                        }
                    }
                    RearHubRepository.setBankActionFeedback(msg)
                    RearHubRepository.showNotice(msg, isError = true, copyText = shellErr ?: direct.error ?: msg)
                } else {
                    if (after.isBankSafe) {
                        stopRearOverrides()
                        RearHubRepository.setRootReady(false)
                    }
                    RearHubRepository.setBankActionFeedback(null)
                    RearHubRepository.showNotice(
                        if (after.isBankSafe) "✓ Đã tắt gỡ lỗi — quay về mặc định"
                        else if (enable) "✓ Đã bật Gỡ lỗi Wi-Fi" else "✓ Đã tắt Gỡ lỗi Wi-Fi"
                    )
                }
            }
        }
    }

    private suspend fun waitForDebugState(
        maxAttempts: Int = 5,
        stepMs: Long = 100L,
        predicate: (com.ducmanh.ultra11x.data.DevDebugStatus) -> Boolean
    ): com.ducmanh.ultra11x.data.DevDebugStatus {
        var latest = PermissionNavigator.readDevDebugStatus(appContext)
        repeat(maxAttempts) {
            if (predicate(latest)) return latest
            delay(stepMs)
            latest = PermissionNavigator.readDevDebugStatus(appContext)
        }
        return latest
    }

    fun ensureUsageAccessQuietly() {
        if (!initialized) return
        if (PermissionNavigator.hasUsageAccess(appContext)) return
        scope.launch {
            if (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()) {
                val res = RootManager.setSystemPermission(appContext, "usage", true)
                if (res.ok) {
                    evaluateAppWatcher(RearHubRepository.config.value)
                    Toast.makeText(appContext, "Đã bật Truy cập sử dụng", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun toggleSystemPermissionAsync(
        key: String,
        enable: Boolean,
        onDone: () -> Unit,
        onNeedManualFallback: () -> Unit
    ) {
        if (!initialized) return
        scope.launch {
            if (ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()) {
                val res = RootManager.setSystemPermission(appContext, key, enable)
                delay(150L)
                evaluateAppWatcher(RearHubRepository.config.value)
                val verified = when (key) {
                    "notif" -> PermissionNavigator.hasPostNotificationPermission(appContext) == enable
                    "usage" -> PermissionNavigator.hasUsageAccess(appContext) == enable
                    "install" -> PermissionNavigator.canRequestPackageInstalls(appContext) == enable
                    else -> res.ok
                }
                onDone()
                if (!verified) {
                    val errMsg = res.output.ifBlank { "Hệ thống chưa xác nhận thay đổi quyền" }
                    RearHubRepository.showNotice(errMsg, isError = true, copyText = errMsg)
                    onNeedManualFallback()
                } else {
                    RearHubRepository.showNotice(if (enable) "✓ Đã bật quyền" else "✓ Đã tắt quyền")
                }
            } else {
                onNeedManualFallback()
            }
        }
    }

    fun grantOneTapPermissionAsync() {
        if (!initialized) return
        scope.launch {
            RearHubRepository.setBankActionBusy(true)
            RearHubRepository.setBankActionFeedback("Đang cấp quyền bật/tắt 1 chạm qua Shizuku...")
            val res = RootManager.grantWriteSecureSettings(appContext)
            var granted = PermissionNavigator.hasWriteSecureSettings(appContext)
            if (!granted && res.ok) {
                delay(150L)
                granted = PermissionNavigator.hasWriteSecureSettings(appContext)
            }
            RearHubRepository.setHasOneTapPermission(granted)
            RearHubRepository.setBankActionBusy(false)

            if (granted) {
                RearHubRepository.setLastRawError(null)
                val msg = "✓ Đã cấp quyền bật/tắt 1 chạm!"
                RearHubRepository.setStatusLog(msg)
                RearHubRepository.setBankActionFeedback(msg)
                RearHubRepository.showNotice(msg)
            } else {
                val detail = res.output.ifBlank {
                    if (res.ok) "Hệ thống chưa xác nhận quyền WRITE_SECURE_SETTINGS" else "exit=${res.exitCode}"
                }
                val diag = try {
                    RootManager.collectShellDiagnostic()
                } catch (_: Exception) {
                    ""
                }
                val full = buildString {
                    append("cmd=pm grant WRITE_SECURE_SETTINGS\nexit=")
                    append(res.exitCode)
                    append('\n')
                    append(detail)
                    if (diag.isNotBlank()) {
                        append("\n---\n")
                        append(diag)
                    }
                }
                RearHubRepository.setLastRawError(full)
                val needsSecuritySetting = (res.ok && !granted) ||
                    listOf(
                        "SecurityException",
                        "Permission",
                        "denied",
                        "not allowed",
                        "GRANT_RUNTIME_PERMISSIONS",
                        "miui"
                    ).any { detail.contains(it, ignoreCase = true) }
                val msg = if (needsSecuritySetting) {
                    RearHubRepository.emitBankBlock(BankBlockReason.NEED_MIUI_SECURITY_SETTING)
                    "Chưa cấp được: $detail"
                } else {
                    "Chưa cấp được: $detail"
                }
                RearHubRepository.setStatusLog(msg)
                RearHubRepository.setBankActionFeedback(msg)
                RearHubRepository.showNotice(msg, isError = true, copyText = full)
            }
        }
    }

    private suspend fun showRearAppIcon(
        targetPkg: String,
        durationSec: Int,
        isHome: Boolean,
        bypassThrottle: Boolean = false,
        notifTitle: String? = null,
        notifText: String? = null,
        returnToStockOnFinish: Boolean = false
    ) {
        if (!RearHubRepository.config.value.masterEnabled ||
            RearHubRepository.bankActionBusy.value ||
            debugToggleMutex.isLocked
        ) return
        val now = System.currentTimeMillis()
        if (!bypassThrottle && targetPkg == lastIconPkg && now - lastIconLaunchMs < 1200L) {
            return
        }

        val target = RearDisplayInspector.findTargetRearDisplay(appContext, null)
        if (target == null || target.displayId == Display.DEFAULT_DISPLAY) {
            RearHubRepository.setStatusLog(
                "Không tìm thấy màn hình phụ (displayId ≠ 0) — đã hủy để không ảnh hưởng màn chính."
            )
            return
        }

        // Update throttle BEFORE launching wake/am so rapid back-to-back events don't duplicate
        lastIconLaunchMs = now
        lastIconPkg = targetPkg

        val wakeRes = RootManager.wakeRearDisplayOnly(target.displayId)
        if (!wakeRes.ok) {
            if (!ShizukuBridge.isReady()) {
                RearHubRepository.setRootReady(false)
            }
            val detail = wakeRes.output.ifBlank { "exit=${wakeRes.exitCode}" }
            val errMsg = "Chưa bật được icon trên ID=${target.displayId}: $detail"
            RearHubRepository.setStatusLog(errMsg)
            if (bypassThrottle) {
                RearHubRepository.showNotice(errMsg, isError = true, copyText = detail)
            }
            return
        }

        RearHubRepository.setRootReady(true)
        delay(120L)

        // Final guard right before launching RearAppIconActivity
        if (!RearHubRepository.config.value.masterEnabled ||
            RearHubRepository.bankActionBusy.value ||
            debugToggleMutex.isLocked
        ) return
        val safeDurationSec = durationSec.coerceIn(1, 30)
        val launchRes = RootManager.launchRearAppIcon(
            appPackage = appContext.packageName,
            rearDisplayId = target.displayId,
            targetPackage = targetPkg,
            durationMs = safeDurationSec * 1000L,
            sessionId = now,
            isHome = isHome,
            notifTitle = notifTitle,
            notifText = notifText,
            returnToStock = returnToStockOnFinish
        )

        if (!launchRes.ok || launchRes.output.contains("Error:", ignoreCase = true)) {
            val detail = launchRes.output.ifBlank { "exit=${launchRes.exitCode}" }
            val errMsg = "Lỗi mở icon trên ID=${target.displayId}: $detail"
            RearHubRepository.setStatusLog(errMsg)
            if (bypassThrottle) {
                RearHubRepository.showNotice(errMsg, isError = true, copyText = detail)
            }
            return
        }

        val label = if (isHome) "Màn hình chính" else resolveAppLabel(targetPkg)
        RearHubRepository.setStatusLog(
            "Đã bật icon $label trên ID=${target.displayId} (${safeDurationSec}s)."
        )
        if (bypassThrottle) {
            RearHubRepository.showNotice("✓ Đã hiện icon trên màn phụ (${safeDurationSec}s)")
        }

        // Guarantee Display #2 actually turns ON instead of staying dark
        delay(160L)
        val postState = displayManager.getDisplay(target.displayId)?.state ?: Display.STATE_UNKNOWN
        if (postState != Display.STATE_ON) {
            RootManager.wakeRearDisplayOnly(target.displayId)
            val mode = target.mode
            RootManager.doubleTapRearDisplayOnly(
                rearDisplayId = target.displayId,
                centerX = mode.physicalWidth / 2,
                centerY = mode.physicalHeight / 2
            )
        }

        restoreStockJob?.cancel()
        restoreStockJob = null
    }

    private suspend fun wakeRearScreen(reason: String): Boolean {
        val now = System.currentTimeMillis()
        if (reason != "Bật thủ công" && now - lastWakeMs < 2000L) {
            return false
        }

        val target = RearDisplayInspector.findTargetRearDisplay(appContext, null)
        if (target == null || target.displayId == Display.DEFAULT_DISPLAY) {
            val msg = "Không tìm thấy màn hình phụ (displayId ≠ 0)"
            RearHubRepository.setStatusLog(msg)
            if (reason == "Bật thủ công") {
                RearHubRepository.showNotice(msg, isError = true)
            }
            return false
        }

        if (reason == "Bật thủ công") {
            RearHubRepository.requestDismissIcon()
            delay(240L)
        }
        lastWakeMs = now
        val wakeRes = RootManager.wakeRearDisplayOnly(target.displayId)
        if (!wakeRes.ok) {
            if (!ShizukuBridge.isReady()) {
                RearHubRepository.setRootReady(false)
            }
            val detail = wakeRes.output.ifBlank { "exit=${wakeRes.exitCode}" }
            val errMsg = "Chưa bật được màn phụ ID=${target.displayId}: $detail"
            RearHubRepository.setStatusLog(errMsg)
            if (reason == "Bật thủ công") {
                RearHubRepository.showNotice(errMsg, isError = true, copyText = detail)
            }
            return false
        }

        RearHubRepository.setRootReady(true)
        RootManager.triggerXiaomiSubscreenTimeOn()
        delay(120L)
        RootManager.switchToStockSubscreenQuick(target.displayId)
        delay(220L)

        var state = displayManager.getDisplay(target.displayId)?.state ?: Display.STATE_UNKNOWN
        if (state != Display.STATE_ON) {
            val mode = target.mode
            RootManager.doubleTapRearDisplayOnly(
                rearDisplayId = target.displayId,
                centerX = mode.physicalWidth / 2,
                centerY = mode.physicalHeight / 2
            )
            delay(250L)
            state = displayManager.getDisplay(target.displayId)?.state ?: Display.STATE_UNKNOWN
        }
        lastDisplayStates[target.displayId] = state
        RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(appContext))

        if (state == Display.STATE_ON) {
            RearHubRepository.setStatusLog("Đã bật sáng màn phụ (ID=${target.displayId}) • $reason")
            if (reason == "Bật thủ công") {
                RearHubRepository.showNotice("✓ Đã bật sáng màn phụ (ID=${target.displayId})")
            }
        } else {
            RearHubRepository.setStatusLog(
                "Đã gửi lệnh đánh thức tới ID=${target.displayId} ($reason) • Trạng thái: ${RearDisplayInspector.displayStateLabel(state)}"
            )
            if (reason == "Bật thủ công") {
                RearHubRepository.showNotice("Đã gửi lệnh đánh thức màn phụ (ID=${target.displayId})")
            }
        }

        val cfg = RearHubRepository.config.value
        if (cfg.keepAwakeEnforced && (cfg.timeoutSeconds > 30 || cfg.timeoutSeconds == 0)) {
            startKeepAwakeWindow(target.displayId, cfg.timeoutSeconds)
        }
        return state == Display.STATE_ON
    }

    private fun startKeepAwakeWindow(rearDisplayId: Int, timeoutSeconds: Int) {
        if (rearDisplayId <= 0) return
        keepAwakeJob?.cancel()
        keepAwakeJob = scope.launch {
            val deadlineMs = if (timeoutSeconds <= 0) {
                Long.MAX_VALUE
            } else {
                System.currentTimeMillis() + timeoutSeconds * 1000L
            }
            var consecutiveWakes = 0

            while (System.currentTimeMillis() < deadlineMs &&
                RearHubRepository.config.value.masterEnabled &&
                RearHubRepository.config.value.keepAwakeEnforced
            ) {
                delay(2000L)
                val d = displayManager.getDisplay(rearDisplayId) ?: break
                if (d.state == Display.STATE_ON) {
                    consecutiveWakes = 0
                } else {
                    if (!ShizukuBridge.isReady() && !RootManager.isSuBinaryPresent()) {
                        RearHubRepository.setRootReady(false)
                        break
                    }
                    consecutiveWakes++
                    if (consecutiveWakes > 3) {
                        // Back off instead of fighting pocket/power-off sleep forever
                        break
                    }
                    val r = RootManager.wakeRearDisplayOnly(rearDisplayId)
                    if (!r.ok) {
                        if (!ShizukuBridge.isReady()) {
                            RearHubRepository.setRootReady(false)
                        }
                        break
                    }
                }
            }
        }
    }

    private fun evaluateAppWatcher(cfg: RearHubConfig) {
        val shouldPoll = cfg.masterEnabled && (
            cfg.showAppIconOnLaunch ||
                cfg.wakeOnAppLaunch ||
                (cfg.autoBankModeOnAppLaunch && cfg.bankAppPackages.isNotEmpty())
            ) && PermissionNavigator.hasUsageAccess(appContext)

        RearHubRepository.setAppWatcherActive(shouldPoll)

        if (shouldPoll && appPollJob == null) {
            hasSeededForegroundPkg = false
            lastForegroundPkg = null
            lastResumedTimestamp = 0L
            appPollJob = scope.launch {
                while (true) {
                    delay(1000L)
                    if (powerManager.isInteractive) {
                        pollForegroundApp()
                    }
                }
            }
        } else if (!shouldPoll && appPollJob != null) {
            appPollJob?.cancel()
            appPollJob = null
            hasSeededForegroundPkg = false
            lastForegroundPkg = null
            lastResumedTimestamp = 0L
        }
    }

    private suspend fun pollForegroundApp() {
        val cfg = RearHubRepository.config.value
        val now = System.currentTimeMillis()
        val events = try {
            usageStatsManager.queryEvents(now - 3000L, now)
        } catch (_: Exception) {
            return
        }

        var latestPkg: String? = null
        var latestTs = lastResumedTimestamp
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                event.timeStamp >= latestTs
            ) {
                latestTs = event.timeStamp
                latestPkg = event.packageName
            }
        }

        if (latestPkg == null) return
        if (!hasSeededForegroundPkg) {
            hasSeededForegroundPkg = true
            lastForegroundPkg = latestPkg
            lastResumedTimestamp = latestTs
            return
        }
        if (latestTs <= lastResumedTimestamp) return
        if (latestPkg == lastForegroundPkg) {
            lastResumedTimestamp = latestTs
            return
        }

        val systemIgnored = baseSystemIgnoredPackages + appContext.packageName
        if (latestPkg in systemIgnored) return

        lastResumedTimestamp = latestTs
        lastForegroundPkg = latestPkg

        val isHome = latestPkg in resolveHomePackages()
        if (isHome) {
            RearHubRepository.requestDismissIcon()
            return
        }

        if (latestPkg in cfg.bankAppPackages) {
            RearHubRepository.requestDismissIcon()
            if (cfg.autoBankModeOnAppLaunch && !PermissionNavigator.readDevDebugStatus(appContext).isBankSafe) {
                val label = resolveAppLabel(latestPkg)
                scope.launch { activateBankMode("Mở $label") }
            }
            return
        }

        // Strict isolation: when debugging is off (Bank/default mode) or Shizuku/Root isn't active,
        // do not touch the rear display at all — preserve stock Xiaomi behavior 100%.
        val debugStatus = PermissionNavigator.readDevDebugStatus(appContext)
        if (!cfg.masterEnabled || debugStatus.isBankSafe) return
        if (!ShizukuBridge.isReady() && !RearHubRepository.rootReady.value) return

        val matchesFilter = cfg.appWakeMode == AppWakeMode.ANY_APP ||
            latestPkg in cfg.appWakePackages
        if (!matchesFilter) return

        // Rule V1: On app launch, show only for 3/5/8s (never keep Display #2 awake 60s)
        // so Xiaomi's stock double-tap & tilt-to-wake keep working after timeout.
        if (cfg.showAppIconOnLaunch || cfg.wakeOnAppLaunch) {
            val pkg = latestPkg
            val dur = cfg.appIconDurationSec
            scope.launch { showRearAppIcon(pkg, dur, isHome = false) }
        }
    }

    private fun resolveHomePackages(): Set<String> {
        val homes = baseHomePackages.toMutableSet()
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = appContext.packageManager.resolveActivity(
                homeIntent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            resolved?.activityInfo?.packageName?.let { homes += it }
        } catch (_: Exception) {
        }
        return homes
    }

    private fun resolveAppLabel(packageName: String): String {
        return try {
            val pm = appContext.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    private fun formatTimeoutLabel(seconds: Int): String = when (seconds) {
        0 -> "Luôn sáng"
        300 -> "5 phút"
        else -> "${seconds}s"
    }
}
