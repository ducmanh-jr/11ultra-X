package com.ducmanh.ultra11x.root

import android.content.Context
import android.provider.Settings
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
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

    suspend fun run(cmd: String): RootResult {
        if (ShizukuBridge.isReady()) {
            return ShizukuBridge.run(cmd)
        }
        if (isSuBinaryPresent()) {
            return runSu(cmd)
        }
        return RootResult(false, -1, "Chưa kết nối Shizuku (không cần Root) hoặc Root.")
    }

    private suspend fun runSu(cmd: String): RootResult = withContext(Dispatchers.IO) {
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
        val res = runSu("id")
        return res.ok && res.output.contains("uid=0")
    }

    suspend fun isPrivilegedReady(): Boolean =
        ShizukuBridge.isReady() || (isSuBinaryPresent() && requestRoot())

    suspend fun grantAll(context: Context): List<Pair<String, Boolean>> {
        val pkg = context.packageName
        val commands = listOf(
            "Bật/tắt 1 chạm (WRITE_SECURE_SETTINGS)" to "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS",
            "Truy cập dữ liệu sử dụng" to "appops set $pkg GET_USAGE_STATS allow",
            "Cài ứng dụng (OTA)" to "appops set $pkg REQUEST_INSTALL_PACKAGES allow",
            "Thông báo" to "pm grant $pkg android.permission.POST_NOTIFICATIONS",
            "Cài đặt bị hạn chế" to "appops set $pkg ACCESS_RESTRICTED_SETTINGS allow",
            "Chạy nền" to "cmd appops set $pkg RUN_IN_BACKGROUND allow; cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow",
            "Bỏ tối ưu pin" to "dumpsys deviceidle whitelist +$pkg"
        )
        return commands.map { (label, cmd) ->
            val res = run(cmd)
            label to res.ok
        }
    }

    suspend fun readSystemSubscreenTimeoutMs(context: Context): Long? {
        val direct = try {
            Settings.System.getString(context.contentResolver, "subscreen_display_time")
                ?.trim()
                ?.toLongOrNull()
        } catch (_: Exception) {
            null
        }
        if (direct != null) return direct
        val res = run("settings get system subscreen_display_time")
        return res.output.trim().toLongOrNull()
    }

    suspend fun setSystemSubscreenTimeoutMs(timeoutMs: Long): RootResult {
        if (timeoutMs <= 0L) {
            return RootResult(false, -1, "Giá trị thời gian sáng không hợp lệ: $timeoutMs")
        }
        return run("settings put system subscreen_display_time $timeoutMs")
    }

    fun readStockSubscreenBool(context: Context, key: String, defaultValue: Boolean = true): Boolean {
        return try {
            Settings.System.getInt(context.contentResolver, key, if (defaultValue) 1 else 0) == 1
        } catch (_: Exception) {
            defaultValue
        }
    }

    suspend fun setStockSubscreenBool(key: String, enable: Boolean): RootResult {
        val v = if (enable) 1 else 0
        return run("settings put system $key $v")
    }

    suspend fun resetStockSubscreenSensors(): RootResult {
        return run(
            "settings put system subscreen_switch 0; " +
                "sleep 0.25; " +
                "settings put system subscreen_switch 1; " +
                "settings put system subscreen_gesture_wakeup 1; " +
                "settings put system sub_screen_face_up 1"
        )
    }

    suspend fun triggerXiaomiSubscreenTimeOn(): RootResult {
        return run(
            "am broadcast -a subscreen.action.intent.SUB_SCREEN_TIME_ON " +
                "-n com.xiaomi.misubscreenui/.receiver.LightDeviceStatusReceiver"
        )
    }

    suspend fun switchToStockSubscreenQuick(rearDisplayId: Int): RootResult {
        if (rearDisplayId <= 0) {
            return RootResult(false, -1, "Từ chối tác động displayId=$rearDisplayId (màn chính)")
        }
        return run(
            "am start --activity-no-animation --activity-reorder-to-front -W --display $rearDisplayId " +
                "-n com.xiaomi.misubscreenui/.SubScreenMainActivity"
        )
    }

    suspend fun restoreStockSubscreen(rearDisplayId: Int): RootResult {
        if (rearDisplayId <= 0) {
            return RootResult(false, -1, "Từ chối tác động displayId=$rearDisplayId (màn chính)")
        }
        return run(
            "settings put system subscreen_switch 0; " +
                "sleep 0.25; " +
                "settings put system subscreen_switch 1; " +
                "sleep 0.25; " +
                "input -d $rearDisplayId keyevent KEYCODE_WAKEUP; " +
                "am start --activity-no-animation --activity-reorder-to-front -W --display $rearDisplayId " +
                "-n com.xiaomi.misubscreenui/.SubScreenMainActivity"
        )
    }

    suspend fun wakeRearDisplayOnly(rearDisplayId: Int): RootResult {
        if (rearDisplayId <= 0) {
            return RootResult(false, -1, "Từ chối tác động displayId=$rearDisplayId (màn chính)")
        }
        return run("input -d $rearDisplayId keyevent KEYCODE_WAKEUP")
    }

    suspend fun sleepRearDisplayOnly(rearDisplayId: Int): RootResult {
        if (rearDisplayId <= 0) {
            return RootResult(false, -1, "Từ chối tác động displayId=$rearDisplayId (màn chính)")
        }
        return run("input -d $rearDisplayId keyevent KEYCODE_SLEEP")
    }

    suspend fun doubleTapRearDisplayOnly(
        rearDisplayId: Int,
        centerX: Int,
        centerY: Int
    ): RootResult {
        if (rearDisplayId <= 0) {
            return RootResult(false, -1, "Từ chối tác động displayId=$rearDisplayId (màn chính)")
        }
        val x = centerX.coerceAtLeast(1)
        val y = centerY.coerceAtLeast(1)
        return run("input -d $rearDisplayId tap $x $y; sleep 0.12; input -d $rearDisplayId tap $x $y")
    }

    suspend fun launchRearAppIcon(
        appPackage: String,
        rearDisplayId: Int,
        targetPackage: String,
        durationMs: Long,
        sessionId: Long,
        isHome: Boolean,
        notifTitle: String? = null,
        notifText: String? = null,
        returnToStock: Boolean = false,
        gifPath: String? = null,
        gifScaleMode: String? = null,
        gifClockPos: String? = null,
        gifHaptic: Boolean = true
    ): RootResult {
        if (rearDisplayId <= 0) {
            return RootResult(false, -1, "Từ chối mở trên displayId=$rearDisplayId (màn chính)")
        }
        val pkgRegex = Regex("^[A-Za-z0-9._]+$")
        if (!pkgRegex.matches(targetPackage) || !pkgRegex.matches(appPackage)) {
            return RootResult(false, -1, "Tên gói ứng dụng không hợp lệ")
        }
        val safeDuration = durationMs.coerceIn(1000L, 86_400_000L)
        fun shellQuote(raw: String): String =
            "'" + raw.replace("'", "'\\''").take(200) + "'"

        val extraArgs = buildString {
            if (!notifTitle.isNullOrBlank()) {
                append(" --es notif_title ").append(shellQuote(notifTitle))
            }
            if (!notifText.isNullOrBlank()) {
                append(" --es notif_text ").append(shellQuote(notifText))
            }
            if (!gifPath.isNullOrBlank()) {
                append(" --es gif_path ").append(shellQuote(gifPath))
                if (!gifScaleMode.isNullOrBlank()) {
                    append(" --es gif_scale ").append(shellQuote(gifScaleMode))
                }
                if (!gifClockPos.isNullOrBlank()) {
                    append(" --es gif_clock ").append(shellQuote(gifClockPos))
                }
            }
            append(" --ez gif_haptic ").append(gifHaptic)
            append(" --ez return_to_stock ").append(returnToStock)
        }
        return run(
            "am start -W --display $rearDisplayId -n $appPackage/.display.RearAppIconActivity " +
                "--es target_pkg $targetPackage " +
                "--el duration_ms $safeDuration " +
                "--el session_id $sessionId " +
                "--ez is_home $isHome" +
                extraArgs
        )
    }

    suspend fun disableDevAndAdbForBank(): RootResult {
        return run(
            "trap '' HUP; " +
                "settings put global adb_wifi_enabled 0; " +
                "settings put global adb_enabled 0"
        )
    }

    suspend fun setUsbDebugging(enable: Boolean): RootResult {
        val v = if (enable) 1 else 0
        return run("settings put global adb_enabled $v")
    }

    suspend fun setWifiDebugging(enable: Boolean): RootResult {
        val v = if (enable) 1 else 0
        return run("settings put global adb_wifi_enabled $v")
    }

    suspend fun enableUsbWifiDebugging(includeWifi: Boolean): RootResult {
        return if (includeWifi) {
            run("settings put global adb_enabled 1; sleep 0.1; settings put global adb_wifi_enabled 1")
        } else {
            run("settings put global adb_enabled 1")
        }
    }

    suspend fun setSystemPermission(context: Context, key: String, enable: Boolean): RootResult {
        val pkg = context.packageName
        val cmd = when (key) {
            "notif" -> if (enable) {
                "pm grant $pkg android.permission.POST_NOTIFICATIONS"
            } else {
                "pm revoke $pkg android.permission.POST_NOTIFICATIONS"
            }
            "usage" -> "appops set $pkg GET_USAGE_STATS ${if (enable) "allow" else "default"}"
            "install" -> "appops set $pkg REQUEST_INSTALL_PACKAGES ${if (enable) "allow" else "default"}"
            "restricted" -> "appops set $pkg ACCESS_RESTRICTED_SETTINGS ${if (enable) "allow" else "default"}"
            else -> return RootResult(false, -1, "Quyền không hỗ trợ bật trực tiếp qua shell")
        }
        return run(cmd)
    }

    suspend fun grantWriteSecureSettings(context: Context): RootResult {
        val pkg = context.packageName
        val first = run("pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")
        if (first.ok) return first
        return run("pm grant --user 0 $pkg android.permission.WRITE_SECURE_SETTINGS")
    }

    suspend fun grantNotificationListener(context: Context): RootResult {
        val component = "${context.packageName}/com.ducmanh.ultra11x.service.RearNotificationService"
        return run("cmd notification allow_listener $component")
    }

    suspend fun collectShellDiagnostic(): String {
        val res = run("id; getprop persist.security.adbinput; settings get global adb_enabled; settings get global adb_wifi_enabled")
        return res.output.ifBlank { "diag_exit=${res.exitCode}" }
    }

    suspend fun scanSubscreenSettingsKeys(): RootResult {
        return run(
            "echo \"[shell_identity]\"; " +
                "id; " +
                "echo \"miui=\$(getprop ro.miui.ui.version.name) inc=\$(getprop ro.build.version.incremental) adbinput=\$(getprop persist.security.adbinput)\"; " +
                "echo \"[debugging_bank]\"; " +
                "echo \"adb_enabled=\$(settings get global adb_enabled) adb_wifi_enabled=\$(settings get global adb_wifi_enabled) dev=\$(settings get global development_settings_enabled)\"; " +
                "for ns in system secure global; do " +
                "echo \"[\$ns]\"; " +
                "settings list \$ns | grep -iE 'subscreen|sub_screen|rear|flip|tilt|aod_rear|back_screen|wake_gesture|double_tap' || true; " +
                "done; " +
                "echo \"[display2_state]\"; " +
                "dumpsys display | grep -iE 'Display Id=2|mDisplayId=2|mState=|mScreenState=' | head -n 15 || true; " +
                "echo \"[display2_top]\"; " +
                "dumpsys activity activities | grep -A 8 'Display #2' | head -n 12 || true; " +
                "echo \"[subscreen_pkg]\"; " +
                "dumpsys package com.xiaomi.misubscreenui | grep -iE 'Action:|SubScreenMainActivity|LightDeviceStatusReceiver|LightNotificationService|User 0:|enabled=|stopped=' | head -n 30 || true; " +
                "echo \"[app_services]\"; " +
                "dumpsys activity services com.ducmanh.ultra11x | grep -iE 'ServiceRecord|app=|isForeground=|RearKeepAliveService' | head -n 15 || true; " +
                "dumpsys activity services com.xiaomi.misubscreenui | grep -iE 'ServiceRecord|app=|LightNotificationService' | head -n 10 || true"
        )
    }
}
