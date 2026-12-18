package com.ducmanh.ultra11x.display

import android.app.ActivityOptions
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.PowerManager
import android.view.Display
import androidx.core.content.ContextCompat
import com.ducmanh.ultra11x.data.RearAlert
import com.ducmanh.ultra11x.data.RearHubConfig
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.data.RearPage
import com.ducmanh.ultra11x.data.WakeReason
import com.ducmanh.ultra11x.data.WakeRequest
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.service.RearToolsController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.sqrt

class RearDisplayEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {

    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val toolsController = RearToolsController(context.applicationContext)

    private var attachedDisplayId: Int? = null
    private var isRunning = false
    private var isSleepingByTimeout = false

    private var timeoutJob: Job? = null
    private var tickerJob: Job? = null
    private var configCollectJob: Job? = null
    private var wakeCollectJob: Job? = null
    private var interactionCollectJob: Job? = null
    private var torchCollectJob: Job? = null
    private var appPollJob: Job? = null
    private var alertClearJob: Job? = null

    private var lastObservedTimeoutSec: Int? = null
    private var lastObservedDisplayOverride: Int? = null

    private var accelRegistered = false
    private var proxRegistered = false
    private var isProximityNear = false
    private var isFlippedFaceDown = false
    private var flipDownStartMs = 0L
    private var flipUpStartMs = 0L
    private var shakeFirstPeakMs = 0L
    private var lastShakeWakeMs = 0L

    private var lastForegroundPkg: String? = null
    private var lastOverheatAlertMs = 0L
    private var fullChargeNotified = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshDisplaysAndAttach()

        override fun onDisplayRemoved(displayId: Int) {
            if (displayId == attachedDisplayId) {
                attachedDisplayId = null
                RearHubRepository.setPanelActive(false)
                RearHubRepository.setPresentationAttached(false)
            }
            RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(context))
        }

        override fun onDisplayChanged(displayId: Int) {
            RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(context))
            if (isRunning && !isSleepingByTimeout && displayId != Display.DEFAULT_DISPLAY) {
                val d = displayManager.getDisplay(displayId)
                if (d != null &&
                    d.state == Display.STATE_ON &&
                    RearHubRepository.panelActive.value &&
                    !RearHubRepository.presentationAttached.value
                ) {
                    refreshDisplaysAndAttach()
                }
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            toolsController.refreshBattery()
            evaluateBatteryAlerts()
        }
    }

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val cfg = RearHubRepository.config.value
            when (event.sensor.type) {
                Sensor.TYPE_PROXIMITY -> {
                    val maxRange = event.sensor.maximumRange
                    isProximityNear = event.values[0] < maxRange
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val now = System.currentTimeMillis()

                    if (!cfg.blockFlipSensor) {
                        handleFlipSensor(z, now)
                    } else {
                        isFlippedFaceDown = false
                        flipDownStartMs = 0L
                        flipUpStartMs = 0L
                    }

                    if (cfg.shakeToWake && !isProximityNear) {
                        handleShakeSensor(x, y, z, cfg.shakeSensitivity, now)
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun start() {
        if (isRunning) return
        isRunning = true
        RearHubRepository.setRearServiceRunning(true)

        toolsController.register()
        displayManager.registerDisplayListener(displayListener, null)
        ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val initCfg = RearHubRepository.config.value
        lastObservedTimeoutSec = initCfg.timeoutSeconds
        lastObservedDisplayOverride = initCfg.targetDisplayIdOverride

        startObservers()
        startTicker()
        evaluateSensorsAndPollers(initCfg)
        wake(WakeRequest(WakeReason.MANUAL))
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        timeoutJob?.cancel()
        tickerJob?.cancel()
        configCollectJob?.cancel()
        wakeCollectJob?.cancel()
        interactionCollectJob?.cancel()
        torchCollectJob?.cancel()
        appPollJob?.cancel()
        appPollJob = null
        alertClearJob?.cancel()
        unregisterSensors()
        attachedDisplayId = null
        RearHubRepository.setPanelActive(false)
        RearHubRepository.setPresentationAttached(false)
        try {
            displayManager.unregisterDisplayListener(displayListener)
        } catch (_: Exception) {
        }
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
        toolsController.unregister()
        RearHubRepository.setRearServiceRunning(false)
        RearHubRepository.setStatusLog("Đã trả màn hình phụ về mặc định Xiaomi.")
    }

    fun wake(request: WakeRequest) {
        val cfg = RearHubRepository.config.value
        if (request.reason != WakeReason.MANUAL && isInBedtime(cfg)) {
            return
        }

        val targetPage = request.page ?: cfg.selectedPage
        RearHubRepository.setActivePage(targetPage)
        isSleepingByTimeout = false
        refreshDisplaysAndAttach()
        scheduleTimeoutReset()
    }

    fun sleep() {
        timeoutJob?.cancel()
        isSleepingByTimeout = true
        attachedDisplayId = null
        RearHubRepository.setPanelActive(false)
        RearHubRepository.setPresentationAttached(false)
        RearHubRepository.setActivePage(RearHubRepository.config.value.selectedPage)
        RearHubRepository.setStatusLog("Đã trả màn hình phụ về mặc định Xiaomi.")
    }

    fun refreshOnly() {
        isSleepingByTimeout = false
        refreshDisplaysAndAttach()
        scheduleTimeoutReset()
    }

    private fun startObservers() {
        wakeCollectJob = scope.launch {
            RearHubRepository.wakeRequests.collect { req ->
                wake(req)
            }
        }

        interactionCollectJob = scope.launch {
            RearHubRepository.userInteractionTick.collect {
                scheduleTimeoutReset()
            }
        }

        torchCollectJob = scope.launch {
            RearHubRepository.torchToggleEvents.collect {
                toolsController.toggleTorch()
            }
        }

        configCollectJob = scope.launch {
            RearHubRepository.config.collect { cfg ->
                if (cfg.timeoutSeconds != lastObservedTimeoutSec) {
                    lastObservedTimeoutSec = cfg.timeoutSeconds
                    if (isSleepingByTimeout && cfg.timeoutSeconds == 0) {
                        wake(WakeRequest(WakeReason.MANUAL))
                    } else {
                        scheduleTimeoutReset()
                    }
                }
                if (cfg.targetDisplayIdOverride != lastObservedDisplayOverride) {
                    lastObservedDisplayOverride = cfg.targetDisplayIdOverride
                    refreshDisplaysAndAttach()
                }
                evaluateSensorsAndPollers(cfg)
            }
        }
    }

    private fun startTicker() {
        tickerJob = scope.launch {
            while (true) {
                delay(10_000L)
                toolsController.refreshBattery()
                evaluateBatteryAlerts()
            }
        }
    }

    private fun evaluateSensorsAndPollers(cfg: RearHubConfig) {
        val needAccel = !cfg.blockFlipSensor || cfg.shakeToWake
        val needProx = cfg.shakeToWake

        if (needAccel && !accelRegistered) {
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { accel ->
                accelRegistered = sensorManager.registerListener(
                    sensorListener,
                    accel,
                    SensorManager.SENSOR_DELAY_UI
                )
            }
        } else if (!needAccel && accelRegistered) {
            sensorManager.unregisterListener(sensorListener)
            accelRegistered = false
            proxRegistered = false
            isFlippedFaceDown = false
        }

        if (needProx && !proxRegistered) {
            sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let { prox ->
                proxRegistered = sensorManager.registerListener(
                    sensorListener,
                    prox,
                    SensorManager.SENSOR_DELAY_UI
                )
            }
        } else if (!needProx && proxRegistered) {
            sensorManager.unregisterListener(sensorListener, sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY))
            proxRegistered = false
            isProximityNear = false
        }

        val shouldPollApps = cfg.wakeOnAppLaunch &&
            cfg.appWakePackages.isNotEmpty() &&
            PermissionNavigator.hasUsageAccess(context)

        if (shouldPollApps && appPollJob == null) {
            appPollJob = scope.launch {
                while (true) {
                    delay(1500L)
                    if (powerManager.isInteractive) {
                        pollForegroundApp()
                    }
                }
            }
        } else if (!shouldPollApps && appPollJob != null) {
            appPollJob?.cancel()
            appPollJob = null
            lastForegroundPkg = null
        }
    }

    private fun unregisterSensors() {
        if (accelRegistered || proxRegistered) {
            try {
                sensorManager.unregisterListener(sensorListener)
            } catch (_: Exception) {
            }
            accelRegistered = false
            proxRegistered = false
        }
    }

    private fun handleFlipSensor(z: Float, now: Long) {
        if (z < -8f) {
            flipUpStartMs = 0L
            if (flipDownStartMs == 0L) {
                flipDownStartMs = now
            } else if (!isFlippedFaceDown && now - flipDownStartMs >= 600L) {
                isFlippedFaceDown = true
                wake(WakeRequest(WakeReason.FLIP))
            }
        } else if (z > 8f) {
            flipDownStartMs = 0L
            if (flipUpStartMs == 0L) {
                flipUpStartMs = now
            } else if (isFlippedFaceDown && now - flipUpStartMs >= 600L) {
                isFlippedFaceDown = false
                sleep()
            }
        } else {
            flipDownStartMs = 0L
            flipUpStartMs = 0L
        }
    }

    private fun handleShakeSensor(
        x: Float,
        y: Float,
        z: Float,
        sensitivity: Int,
        now: Long
    ) {
        val gForce = sqrt(x * x + y * y + z * z) / 9.81f
        val threshold = when (sensitivity) {
            0 -> 1.8f
            2 -> 2.8f
            else -> 2.3f
        }
        if (gForce >= threshold) {
            if (shakeFirstPeakMs == 0L || now - shakeFirstPeakMs > 500L) {
                shakeFirstPeakMs = now
            } else if (now - lastShakeWakeMs >= 1500L) {
                shakeFirstPeakMs = 0L
                lastShakeWakeMs = now
                wake(WakeRequest(WakeReason.SHAKE))
            }
        }
    }

    private fun pollForegroundApp() {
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
        if (latestPkg == null || latestPkg == lastForegroundPkg) return
        lastForegroundPkg = latestPkg
        if (latestPkg in cfg.appWakePackages) {
            val page = if (cfg.appWakeShowQr && !cfg.qrImagePath.isNullOrBlank()) {
                RearPage.QR
            } else {
                RearPage.ENERGY
            }
            wake(WakeRequest(WakeReason.APP, page))
        }
    }

    private fun evaluateBatteryAlerts() {
        val cfg = RearHubRepository.config.value
        val bat = RearHubRepository.batteryState.value
        val now = System.currentTimeMillis()

        if (!bat.isCharging) {
            fullChargeNotified = false
        }

        if (cfg.overheatAlert && bat.tempCelsius >= cfg.overheatThresholdC) {
            if (now - lastOverheatAlertMs >= 600_000L) {
                lastOverheatAlertMs = now
                showTemporaryAlert(
                    RearAlert(
                        text = String.format(Locale.US, "Máy nóng %.1f°C", bat.tempCelsius),
                        isWarning = true
                    )
                )
                wake(WakeRequest(WakeReason.ALERT, RearPage.ENERGY))
            }
        }

        if (cfg.fullChargeAlert && bat.isCharging && bat.levelPercent >= cfg.fullChargeThreshold) {
            if (!fullChargeNotified) {
                fullChargeNotified = true
                showTemporaryAlert(
                    RearAlert(
                        text = "Đã sạc đầy ${bat.levelPercent}% – rút sạc",
                        isWarning = false
                    )
                )
                wake(WakeRequest(WakeReason.ALERT, RearPage.ENERGY))
            }
        }
    }

    private fun showTemporaryAlert(alert: RearAlert) {
        alertClearJob?.cancel()
        RearHubRepository.setAlert(alert)
        alertClearJob = scope.launch {
            delay(15_000L)
            RearHubRepository.setAlert(null)
        }
    }

    private fun refreshDisplaysAndAttach() {
        val list = RearDisplayInspector.listDisplays(context)
        RearHubRepository.setDisplays(list)
        if (isSleepingByTimeout) return

        val overrideId = RearHubRepository.config.value.targetDisplayIdOverride
        val target = RearDisplayInspector.findTargetRearDisplay(context, overrideId)
        if (target == null) {
            attachedDisplayId = null
            RearHubRepository.setPanelActive(false)
            RearHubRepository.setPresentationAttached(false)
            RearHubRepository.setStatusLog("Chưa thấy displayId phụ từ DisplayManager.")
            return
        }

        RearHubRepository.setPanelActive(true)
        launchRearPanel(target)
    }

    private fun launchRearPanel(target: Display) {
        val intent = Intent(context, RearPanelActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
            putExtra(RearPanelActivity.EXTRA_EXPECTED_DISPLAY_ID, target.displayId)
        }
        val options = ActivityOptions.makeBasic().apply {
            launchDisplayId = target.displayId
        }
        try {
            context.startActivity(intent, options.toBundle())
            attachedDisplayId = target.displayId
            if (target.state == Display.STATE_OFF) {
                RearHubRepository.setStatusLog(
                    "Đã gửi lên displayId=${target.displayId} (màn phụ đang OFF — hãy chạm đúp 2 lần vào mặt lưng để bật sáng)"
                )
            } else {
                RearHubRepository.setStatusLog(
                    "Đã bật tiện ích trên displayId=${target.displayId} (${target.mode.physicalWidth}×${target.mode.physicalHeight})"
                )
            }
        } catch (e: Exception) {
            attachedDisplayId = null
            RearHubRepository.setPanelActive(false)
            RearHubRepository.setPresentationAttached(false)
            RearHubRepository.setStatusLog(
                "Lỗi mở displayId=${target.displayId}: ${e.javaClass.simpleName}: ${e.message}"
            )
        }
    }

    private fun scheduleTimeoutReset() {
        timeoutJob?.cancel()
        val cfg = RearHubRepository.config.value
        if (cfg.timeoutSeconds <= 0 || isFlippedFaceDown) return
        timeoutJob = scope.launch {
            delay(cfg.timeoutSeconds * 1000L)
            sleep()
        }
    }

    private fun isInBedtime(cfg: RearHubConfig): Boolean {
        if (!cfg.bedtimeEnabled) return false
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = cfg.bedtimeStartMin
        val end = cfg.bedtimeEndMin
        return when {
            start < end -> nowMin in start until end
            start > end -> nowMin >= start || nowMin < end
            else -> false
        }
    }
}
