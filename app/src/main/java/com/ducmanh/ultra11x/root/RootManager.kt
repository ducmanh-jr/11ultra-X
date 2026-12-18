package com.ducmanh.ultra11x.root

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.service.RearNotificationListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

data class RootResult(
    val ok: Boolean,
    val exitCode: Int,
    val output: String
)

object RootManager {

    private val SU_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/data/adb/magisk",
        "/data/adb/ksu",
        "/data/adb/ap"
    )

    suspend fun isSuBinaryPresent(): Boolean = withContext(Dispatchers.IO) {
        SU_PATHS.any { path ->
            try {
                File(path).exists()
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun run(cmd: String): RootResult = withContext(Dispatchers.IO) {
        var process: Process? = null
        try {
            process = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val finished = process.waitFor(20, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                return@withContext RootResult(false, -1, "Hết thời gian chờ (20s)")
            }
            val code = process.exitValue()
            RootResult(code == 0, code, output)
        } catch (e: Exception) {
            RootResult(false, -1, e.message ?: "Không chạy được lệnh su")
        } finally {
            try {
                process?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun requestRoot(): Boolean {
        val res = run("id")
        return res.ok && res.output.contains("uid=0")
    }

    suspend fun grantAll(context: Context): List<Pair<String, Boolean>> {
        val pkg = context.packageName
        val listener = "$pkg/${RearNotificationListenerService::class.java.name}"
        val commands = listOf(
            "Hiện trên ứng dụng khác" to "appops set $pkg SYSTEM_ALERT_WINDOW allow",
            "Truy cập dữ liệu sử dụng" to "appops set $pkg GET_USAGE_STATS allow",
            "Cài ứng dụng (OTA)" to "appops set $pkg REQUEST_INSTALL_PACKAGES allow",
            "Thông báo" to "pm grant $pkg android.permission.POST_NOTIFICATIONS",
            "Đọc thông báo" to "cmd notification allow_listener $listener",
            "Cài đặt bị hạn chế" to "appops set $pkg ACCESS_RESTRICTED_SETTINGS allow",
            "Chạy nền" to "cmd appops set $pkg RUN_IN_BACKGROUND allow; cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow",
            "Bỏ tối ưu pin" to "dumpsys deviceidle whitelist +$pkg"
        )
        return commands.map { (label, cmd) ->
            val res = run(cmd)
            label to res.ok
        }
    }

    suspend fun setXiaomiSubscreenEnabled(enabled: Boolean): RootResult {
        val pkg = PermissionNavigator.XIAOMI_SUBSCREEN_PACKAGE
        val cmd = if (enabled) {
            "pm enable $pkg"
        } else {
            "pm disable-user --user 0 $pkg"
        }
        return run(cmd)
    }

    fun isXiaomiSubscreenEnabled(context: Context): Boolean? {
        return try {
            val pkg = PermissionNavigator.XIAOMI_SUBSCREEN_PACKAGE
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    pkg,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS)
            }
            info.enabled
        } catch (_: Exception) {
            null
        }
    }

    suspend fun restartXiaomiSubscreen(): RootResult {
        return run("am force-stop ${PermissionNavigator.XIAOMI_SUBSCREEN_PACKAGE}")
    }
}
