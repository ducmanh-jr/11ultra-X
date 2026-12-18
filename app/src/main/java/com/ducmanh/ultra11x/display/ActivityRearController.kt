package com.ducmanh.ultra11x.display

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.core.content.ContextCompat
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.service.RearNotificationListenerService
import com.ducmanh.ultra11x.service.RearToolsController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ActivityRearController(private val activity: Activity) : RearSubscreenPresentation.Callbacks {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val displayManager = activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val toolsController = RearToolsController(activity.applicationContext, scope)

    private var presentation: RearSubscreenPresentation? = null
    private var attachedDisplayId: Int? = null
    private var timeoutJob: Job? = null
    private var renderLoopJob: Job? = null
    private var tickerJob: Job? = null
    private var isActive = false
    private var isSleepingByTimeout = false
    private var lastObservedTimeoutSec: Int? = null
    private var burnInShiftX = 0f
    private var burnInShiftY = 0f

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshDisplaysAndAttachIfActive()
        override fun onDisplayRemoved(displayId: Int) {
            if (displayId == attachedDisplayId) {
                detachPresentation()
            }
            RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(activity))
        }

        override fun onDisplayChanged(displayId: Int) {
            RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(activity))
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            toolsController.refreshBattery()
        }
    }

    fun startInspecting() {
        toolsController.register()
        displayManager.registerDisplayListener(displayListener, null)
        ContextCompat.registerReceiver(
            activity,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(activity))
    }

    fun stopAll() {
        stopProjection()
        try {
            displayManager.unregisterDisplayListener(displayListener)
        } catch (_: Exception) {
        }
        try {
            activity.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
        toolsController.unregister()
        scope.cancel()
    }

    fun startProjection() {
        isActive = true
        isSleepingByTimeout = false
        RearHubRepository.setRearServiceRunning(true)
        lastObservedTimeoutSec = RearHubRepository.config.value.timeoutSeconds
        refreshDisplaysAndAttachIfActive()
        startLoops()
        scheduleTimeoutReset()
    }

    fun stopProjection() {
        isActive = false
        timeoutJob?.cancel()
        renderLoopJob?.cancel()
        tickerJob?.cancel()
        detachPresentation()
        RearHubRepository.setRearServiceRunning(false)
        RearHubRepository.setStatusLog("Đã tắt hiển thị màn hình phụ.")
    }

    fun wakeAndRefresh() {
        RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(activity))
        if (!isActive) return
        isSleepingByTimeout = false
        refreshDisplaysAndAttachIfActive()
        scheduleTimeoutReset()
    }

    private fun refreshDisplaysAndAttachIfActive() {
        val list = RearDisplayInspector.listDisplays(activity)
        RearHubRepository.setDisplays(list)
        if (!isActive || isSleepingByTimeout) return

        val overrideId = RearHubRepository.config.value.targetDisplayIdOverride
        val target = RearDisplayInspector.findTargetRearDisplay(activity, overrideId)
        if (target == null) {
            detachPresentation()
            RearHubRepository.setStatusLog(
                "Chưa thấy displayId phụ từ DisplayManager. Đang chờ màn hình phụ kích hoạt..."
            )
            return
        }
        if (attachedDisplayId == target.displayId && presentation?.isShowing == true) {
            return
        }
        attachPresentation(target)
    }

    private fun attachPresentation(display: Display) {
        detachPresentation()
        try {
            val pres = RearSubscreenPresentation(activity, display, this)
            pres.show()
            presentation = pres
            attachedDisplayId = display.displayId
            RearHubRepository.setPresentationAttached(true)
            RearHubRepository.setStatusLog(
                "Đã gắn lên displayId=${display.displayId} (${display.mode.physicalWidth}×${display.mode.physicalHeight})"
            )
            renderCurrentSnapshot()
        } catch (e: Exception) {
            RearHubRepository.setPresentationAttached(false)
            RearHubRepository.setStatusLog(
                "Lỗi gắn Presentation lên displayId=${display.displayId}: ${e.javaClass.simpleName} - ${e.message}"
            )
        }
    }

    private fun detachPresentation() {
        try {
            presentation?.dismiss()
        } catch (_: Exception) {
        }
        presentation = null
        attachedDisplayId = null
        RearHubRepository.setPresentationAttached(false)
    }

    private fun startLoops() {
        renderLoopJob?.cancel()
        renderLoopJob = scope.launch {
            combine(
                RearHubRepository.config,
                RearHubRepository.latestNotification,
                RearHubRepository.mediaState,
                RearHubRepository.batteryState,
                RearHubRepository.torchEnabled
            ) { config, notif, media, battery, torch ->
                listOf(config, notif, media, battery, torch)
            }.collect {
                val timeoutSec = RearHubRepository.config.value.timeoutSeconds
                if (timeoutSec != lastObservedTimeoutSec) {
                    lastObservedTimeoutSec = timeoutSec
                    if (isSleepingByTimeout && timeoutSec == 0) {
                        wakeAndRefresh()
                    } else {
                        scheduleTimeoutReset()
                    }
                }
                renderCurrentSnapshot()
            }
        }
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var tick = 0
            while (true) {
                delay(1000L)
                tick++
                if (tick % 45 == 0) {
                    burnInShiftX = listOf(-3f, 0f, 3f, 0f)[(tick / 45) % 4]
                    burnInShiftY = listOf(0f, -3f, 0f, 3f)[(tick / 45) % 4]
                }
                if (tick % 10 == 0) {
                    toolsController.refreshBattery()
                }
                renderCurrentSnapshot()
            }
        }
    }

    private fun renderCurrentSnapshot() {
        presentation?.render(
            config = RearHubRepository.config.value,
            notif = RearHubRepository.latestNotification.value,
            media = RearHubRepository.mediaState.value,
            battery = RearHubRepository.batteryState.value,
            torchOn = RearHubRepository.torchEnabled.value,
            pomodoroSec = RearHubRepository.pomodoroSeconds.value,
            pomodoroRunning = RearHubRepository.pomodoroRunning.value,
            shiftX = burnInShiftX,
            shiftY = burnInShiftY
        )
    }

    private fun scheduleTimeoutReset() {
        timeoutJob?.cancel()
        val timeoutSec = RearHubRepository.config.value.timeoutSeconds
        if (timeoutSec <= 0 || !isActive) return
        timeoutJob = scope.launch {
            delay(timeoutSec * 1000L)
            isSleepingByTimeout = true
            detachPresentation()
            RearHubRepository.setStatusLog("Đã tạm tắt màn hình phụ sau ${timeoutSec}s.")
        }
    }

    override fun onSwipeNextPage() = RearHubRepository.nextPage()
    override fun onSwipePrevPage() = RearHubRepository.prevPage()
    override fun onPlayPause() = RearNotificationListenerService.playPause()
    override fun onNextTrack() = RearNotificationListenerService.skipNext()
    override fun onPrevTrack() = RearNotificationListenerService.skipPrevious()
    override fun onDismissNotification(key: String?) =
        RearNotificationListenerService.dismissNotification(key)
    override fun onToggleTorch() = toolsController.toggleTorch()
    override fun onTogglePomodoro() = toolsController.togglePomodoro()
    override fun onResetPomodoro() = toolsController.resetPomodoro()
    override fun onUserInteractionWake() = scheduleTimeoutReset()
}
