package com.ducmanh.ultra11x.display

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.PowerManager
import android.view.Display
import android.widget.Toast
import com.ducmanh.ultra11x.data.AppWakeMode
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

object RearDisplayEngine {

    private var initialized = false
    private lateinit var appContext: Context
    private lateinit var displayManager: DisplayManager
    private lateinit var powerManager: PowerManager
    private lateinit var usageStatsManager: UsageStatsManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var configJob: Job? = null
    private var shizukuStateJob: Job? = null
    private var appPollJob: Job? = null
    private var keepAwakeJob: Job? = null

    private var lastWakeMs = 0L
    private var lastIconLaunchMs = 0L
    private var lastIconPkg: String? = null
    private var lastForegroundPkg: String? = null
    private var hasSeededForegroundPkg = false
    private var lastObservedShizukuState: ShizukuState? = null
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
        "com.google.android.inputmethod.latin"
    )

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
            val prevState = lastDisplayStates[displayId]
            val newState = display.state
            lastDisplayStates[displayId] = newState

            val cfg = RearHubRepository.config.value
            val justTurnedOn = newState == Display.STATE_ON && prevState != Display.STATE_ON
            if (justTurnedOn &&
                cfg.keepAwakeEnforced &&
                (cfg.timeoutSeconds > 30 || cfg.timeoutSeconds == 0) &&
                keepAwakeJob?.isActive != true
            ) {
                startKeepAwakeWindow(displayId, cfg.timeoutSeconds)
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

        configJob = scope.launch {
            RearHubRepository.config.collect { cfg ->
                evaluateAppWatcher(cfg)
                if (!cfg.keepAwakeEnforced) {
                    keepAwakeJob?.cancel()
                    keepAwakeJob = null
                }
            }
        }

        shizukuStateJob = scope.launch {
            ShizukuBridge.state.collect { st ->
                val prev = lastObservedShizukuState
                lastObservedShizukuState = st
                if (st == ShizukuState.READY && prev != ShizukuState.READY) {
                    RearHubRepository.setRootReady(true)
                    val timeoutMs = RootManager.readSystemSubscreenTimeoutMs(appContext)
                    RearHubRepository.setSystemTimeoutMs(timeoutMs)
                    RearHubRepository.setStatusLog(
                        "Shizuku đã sẵn sàng (không cần Root). Bạn có thể đổi thời gian sáng hoặc bật màn phụ ngay."
                    )
                }
            }
        }

        refreshStatus(probeRoot = false)
    }

    fun refreshStatus(probeRoot: Boolean = false) {
        if (!initialized) return
        RearHubRepository.setDevDebugStatus(PermissionNavigator.readDevDebugStatus(appContext))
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
                    RearHubRepository.setStatusLog("Đã quét lại • Shizuku sẵn sàng (không cần Root).")
                }
            } else if (probeRoot) {
                val hasSu = RootManager.isSuBinaryPresent()
                if (hasSu && RootManager.requestRoot()) {
                    RearHubRepository.setRootReady(true)
                    RearHubRepository.setStatusLog("Đã quét lại • Root sẵn sàng.")
                } else {
                    RearHubRepository.setRootReady(false)
                    val msg = when (shizukuState) {
                        ShizukuState.PERMISSION_REQUIRED ->
                            "Đã thấy Shizuku đang chạy — bấm 'Cấp quyền Shizuku' để kích hoạt."
                        ShizukuState.NOT_RUNNING ->
                            "Đã cài Shizuku nhưng chưa bật — mở app Shizuku bấm Bắt đầu (Gỡ lỗi không dây)."
                        ShizukuState.NOT_INSTALLED ->
                            "Máy chưa Root — cần cài Shizuku (miễn phí, không cần Root) để đổi thời gian sáng & bật màn phụ."
                        ShizukuState.READY ->
                            "Đã quét lại • Shizuku sẵn sàng (không cần Root)."
                    }
                    RearHubRepository.setStatusLog(msg)
                }
            }
        }
    }

    fun applyTimeoutSeconds(seconds: Int) {
        if (!initialized) return
        RearHubRepository.updateConfig { it.copy(timeoutSeconds = seconds) }
        val ms = if (seconds == 0) 2_147_483_647L else seconds * 1000L

        scope.launch {
            val res = RootManager.setSystemSubscreenTimeoutMs(ms)
            val actual = RootManager.readSystemSubscreenTimeoutMs(appContext)
            RearHubRepository.setSystemTimeoutMs(actual)

            if (res.ok) {
                RearHubRepository.setRootReady(true)
                RearHubRepository.setStatusLog(
                    "Đã đổi thời gian sáng màn phụ thành ${formatTimeoutLabel(seconds)} (subscreen_display_time=${actual ?: ms} ms)."
                )
            } else {
                if (!ShizukuBridge.isReady()) {
                    RearHubRepository.setRootReady(false)
                }
                val detail = res.output.ifBlank { "exit=${res.exitCode}" }
                RearHubRepository.setStatusLog(
                    "Không ghi được cài đặt hệ thống (cần kết nối Shizuku không cần Root ở tab Cấp quyền). Lỗi: $detail"
                )
            }
        }
    }

    fun wakeRearScreenAsync(reason: String) {
        if (!initialized) return
        scope.launch {
            wakeRearScreen(reason)
        }
    }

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

    fun scanSubscreenSettingsAsync() {
        if (!initialized) return
        scope.launch {
            RearHubRepository.setSubscreenScanBusy(true)
            RearHubRepository.setSubscreenScanResult("Đang quét khóa ẩn subscreen / rear / flip / tilt...")
            val res = RootManager.scanSubscreenSettingsKeys()
            RearHubRepository.setSubscreenScanBusy(false)
            if (res.ok) {
                val out = res.output.trim().ifBlank { "Không tìm thấy khóa nào phù hợp." }
                RearHubRepository.setSubscreenScanResult(out)
                RearHubRepository.setStatusLog("Đã quét xong các khóa cài đặt ẩn màn phụ.")
            } else {
                val detail = res.output.ifBlank { "exit=${res.exitCode}" }
                RearHubRepository.setSubscreenScanResult("Chưa quét được (cần Shizuku/Root đang chạy): $detail")
            }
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

    suspend fun activateBankMode(reason: String = "Thủ công"): Boolean {
        if (!initialized) return false
        RearHubRepository.requestDismissIcon()
        keepAwakeJob?.cancel()
        keepAwakeJob = null

        val before = PermissionNavigator.readDevDebugStatus(appContext)
        RearHubRepository.setDevDebugStatus(before)
        if (before.isBankSafe) {
            BankModeWidgetProvider.updateAll(appContext)
            RearHubRepository.setStatusLog("✓ Gỡ lỗi USB & Wi-Fi đã tắt sẵn — An toàn vào Ngân hàng.")
            return true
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
                delay(400L)
            }
        } else {
            delay(150L)
        }

        val after = PermissionNavigator.readDevDebugStatus(appContext)
        RearHubRepository.setDevDebugStatus(after)
        BankModeWidgetProvider.updateAll(appContext)
        val shizukuAfter = ShizukuBridge.refreshState()
        if (shizukuAfter != ShizukuState.READY) {
            RearHubRepository.setRootReady(false)
        }

        if (after.isBankSafe) {
            RearHubRepository.setStatusLog(
                "✓ Đã tắt Gỡ lỗi USB & Wi-Fi ($reason) — Sẵn sàng vào Ngân hàng! (Giữ nguyên Tùy chọn nhà phát triển & thời gian sáng màn phụ)"
            )
            return true
        }

        val remaining = buildList {
            if (after.usbDebugOn) add("Gỡ lỗi USB")
            if (after.wifiDebugOn) add("Gỡ lỗi Wi-Fi")
        }
        RearHubRepository.setStatusLog(
            "Chưa tắt hết (${remaining.joinToString(", ")}) — hãy mở Tùy chọn nhà phát triển để tắt."
        )
        return false
    }

    suspend fun enableDebuggingForUltra(): Boolean {
        if (!initialized) return false
        val directOk = PermissionNavigator.setUsbWifiDebuggingDirect(appContext, enable = true)
        delay(250L)
        val after = PermissionNavigator.readDevDebugStatus(appContext)
        RearHubRepository.setDevDebugStatus(after)
        BankModeWidgetProvider.updateAll(appContext)
        if (directOk || !after.isBankSafe) {
            RearHubRepository.setStatusLog(
                "✓ Đã bật lại Gỡ lỗi USB & Wi-Fi! Mở Shizuku bấm Bắt đầu là dùng được ngay."
            )
            return true
        }
        RearHubRepository.setStatusLog(
            "Chưa có quyền bật/tắt 1 chạm (WRITE_SECURE_SETTINGS) — hãy cấp 1 lần qua Shizuku ở tab Cấp quyền."
        )
        return false
    }

    fun enableDebuggingAsync(
        onSuccessOpenShizuku: () -> Unit,
        onFallbackOpenDevOptions: () -> Unit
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
            RearHubRepository.setBankActionBusy(false)

            if (granted) {
                val msg = "✓ Đã cấp quyền bật/tắt 1 chạm vĩnh viễn! Giờ bạn có thể chạm nút/Widget bật tắt trực tiếp."
                RearHubRepository.setStatusLog(msg)
                RearHubRepository.setBankActionFeedback(msg)
                Toast.makeText(
                    appContext,
                    "✓ Đã cấp quyền bật/tắt 1 chạm!",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val detail = res.output.ifBlank {
                    if (res.ok) "Hệ thống chưa xác nhận quyền WRITE_SECURE_SETTINGS" else "exit=${res.exitCode}"
                }
                val needsSecuritySetting = (res.ok && !granted) ||
                    listOf(
                        "SecurityException",
                        "Permission",
                        "denied",
                        "not allowed",
                        "GRANT_RUNTIME_PERMISSIONS",
                        "miui"
                    ).any { detail.contains(it, ignoreCase = true) }
                val hint = if (needsSecuritySetting) {
                    " — Hãy bật 'Gỡ lỗi USB (Cài đặt bảo mật)' trong Tùy chọn nhà phát triển rồi thử lại."
                } else {
                    ""
                }
                val msg = "Chưa cấp được quyền bật/tắt 1 chạm: $detail$hint"
                RearHubRepository.setStatusLog(msg)
                RearHubRepository.setBankActionFeedback(msg)
                Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private suspend fun showRearAppIcon(
        targetPkg: String,
        durationSec: Int,
        isHome: Boolean,
        bypassThrottle: Boolean = false
    ) {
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

        val wakeRes = RootManager.wakeRearDisplayOnly(target.displayId)
        if (!wakeRes.ok) {
            if (!ShizukuBridge.isReady()) {
                RearHubRepository.setRootReady(false)
            }
            val detail = wakeRes.output.ifBlank { "exit=${wakeRes.exitCode}" }
            RearHubRepository.setStatusLog(
                "Chưa bật được icon trên ID=${target.displayId} (cần kết nối Shizuku): $detail"
            )
            return
        }

        RearHubRepository.setRootReady(true)
        delay(120L)

        val safeDurationSec = durationSec.coerceIn(1, 30)
        val launchRes = RootManager.launchRearAppIcon(
            appPackage = appContext.packageName,
            rearDisplayId = target.displayId,
            targetPackage = targetPkg,
            durationMs = safeDurationSec * 1000L,
            sessionId = now,
            isHome = isHome
        )

        lastIconLaunchMs = now
        lastIconPkg = targetPkg

        if (!launchRes.ok || launchRes.output.contains("Error:", ignoreCase = true)) {
            val detail = launchRes.output.ifBlank { "exit=${launchRes.exitCode}" }
            RearHubRepository.setStatusLog("Lỗi mở icon trên ID=${target.displayId}: $detail")
            return
        }

        val label = if (isHome) "Màn hình chính" else resolveAppLabel(targetPkg)
        RearHubRepository.setStatusLog(
            "Đã bật icon $label trên ID=${target.displayId} (${safeDurationSec}s)."
        )

        val cfg = RearHubRepository.config.value
        if (cfg.keepAwakeEnforced && (cfg.timeoutSeconds > 30 || cfg.timeoutSeconds == 0)) {
            startKeepAwakeWindow(target.displayId, cfg.timeoutSeconds)
        }
    }

    private suspend fun wakeRearScreen(reason: String) {
        val now = System.currentTimeMillis()
        if (reason != "Bật thủ công" && now - lastWakeMs < 2000L) {
            return
        }

        val target = RearDisplayInspector.findTargetRearDisplay(appContext, null)
        if (target == null || target.displayId == Display.DEFAULT_DISPLAY) {
            RearHubRepository.setStatusLog(
                "Không tìm thấy màn hình phụ (displayId ≠ 0) — đã hủy để không ảnh hưởng màn chính."
            )
            return
        }

        lastWakeMs = now
        val res = RootManager.wakeRearDisplayOnly(target.displayId)
        if (!res.ok) {
            if (!ShizukuBridge.isReady()) {
                RearHubRepository.setRootReady(false)
            }
            val detail = res.output.ifBlank { "exit=${res.exitCode}" }
            RearHubRepository.setStatusLog(
                "Chưa bật được màn phụ ID=${target.displayId} (cần kết nối Shizuku không cần Root ở tab Cấp quyền): $detail"
            )
            return
        }

        RearHubRepository.setRootReady(true)
        delay(250L)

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
        } else {
            RearHubRepository.setStatusLog(
                "Đã gửi lệnh đánh thức tới ID=${target.displayId} ($reason) • Trạng thái: ${RearDisplayInspector.displayStateLabel(state)}"
            )
        }

        val cfg = RearHubRepository.config.value
        if (cfg.keepAwakeEnforced && (cfg.timeoutSeconds > 30 || cfg.timeoutSeconds == 0)) {
            startKeepAwakeWindow(target.displayId, cfg.timeoutSeconds)
        }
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

            while (System.currentTimeMillis() < deadlineMs &&
                RearHubRepository.config.value.keepAwakeEnforced
            ) {
                delay(2000L)
                val d = displayManager.getDisplay(rearDisplayId) ?: break
                if (d.state != Display.STATE_ON) {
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
        val shouldPoll = (
            cfg.showAppIconOnLaunch ||
                cfg.wakeOnAppLaunch ||
                (cfg.autoBankModeOnAppLaunch && cfg.bankAppPackages.isNotEmpty())
            ) && PermissionNavigator.hasUsageAccess(appContext)

        RearHubRepository.setAppWatcherActive(shouldPoll)

        if (shouldPoll && appPollJob == null) {
            hasSeededForegroundPkg = false
            lastForegroundPkg = null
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
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                latestPkg = event.packageName
            }
        }

        if (latestPkg == null) return
        if (!hasSeededForegroundPkg) {
            hasSeededForegroundPkg = true
            lastForegroundPkg = latestPkg
            return
        }
        if (latestPkg == lastForegroundPkg) return

        val systemIgnored = baseSystemIgnoredPackages + appContext.packageName
        if (latestPkg in systemIgnored) return

        lastForegroundPkg = latestPkg

        val isHome = latestPkg in resolveHomePackages()
        if (isHome) {
            RearHubRepository.requestDismissIcon()
            return
        }

        if (latestPkg in cfg.bankAppPackages) {
            RearHubRepository.requestDismissIcon()
            if (cfg.autoBankModeOnAppLaunch && !PermissionNavigator.readDevDebugStatus(appContext).isBankSafe) {
                activateBankMode("Mở ${resolveAppLabel(latestPkg)}")
            }
            return
        }

        val matchesFilter = cfg.appWakeMode == AppWakeMode.ANY_APP ||
            latestPkg in cfg.appWakePackages
        if (!matchesFilter) return

        if (cfg.showAppIconOnLaunch) {
            showRearAppIcon(latestPkg, cfg.appIconDurationSec, isHome = false)
        } else if (cfg.wakeOnAppLaunch) {
            val label = resolveAppLabel(latestPkg)
            wakeRearScreen("Mở $label")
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
