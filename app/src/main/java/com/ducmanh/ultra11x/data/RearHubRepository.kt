package com.ducmanh.ultra11x.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object RearHubRepository {

    private var prefs: RearHubPrefs? = null

    private val _config = MutableStateFlow(RearHubConfig())
    val config: StateFlow<RearHubConfig> = _config.asStateFlow()

    private val _displays = MutableStateFlow<List<DetectedDisplayInfo>>(emptyList())
    val displays: StateFlow<List<DetectedDisplayInfo>> = _displays.asStateFlow()

    private val _rearServiceRunning = MutableStateFlow(false)
    val rearServiceRunning: StateFlow<Boolean> = _rearServiceRunning.asStateFlow()

    private val _presentationAttached = MutableStateFlow(false)
    val presentationAttached: StateFlow<Boolean> = _presentationAttached.asStateFlow()

    private val _mirrorActive = MutableStateFlow(false)
    val mirrorActive: StateFlow<Boolean> = _mirrorActive.asStateFlow()

    private val _latestNotification = MutableStateFlow<RearNotificationItem?>(null)
    val latestNotification: StateFlow<RearNotificationItem?> = _latestNotification.asStateFlow()

    private val _mediaState = MutableStateFlow(RearMediaState())
    val mediaState: StateFlow<RearMediaState> = _mediaState.asStateFlow()

    private val _batteryState = MutableStateFlow(RearBatteryState())
    val batteryState: StateFlow<RearBatteryState> = _batteryState.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _pomodoroSeconds = MutableStateFlow(25 * 60)
    val pomodoroSeconds: StateFlow<Int> = _pomodoroSeconds.asStateFlow()

    private val _pomodoroRunning = MutableStateFlow(false)
    val pomodoroRunning: StateFlow<Boolean> = _pomodoroRunning.asStateFlow()

    private val _statusLog = MutableStateFlow("Sẵn sàng kết nối màn hình phụ 11ultra-X.")
    val statusLog: StateFlow<String> = _statusLog.asStateFlow()

    fun init(context: Context) {
        if (prefs == null) {
            val store = RearHubPrefs(context.applicationContext)
            prefs = store
            _config.value = store.load()
        }
    }

    fun updateConfig(transform: (RearHubConfig) -> RearHubConfig) {
        _config.update { current ->
            val updated = transform(current)
            prefs?.save(updated)
            updated
        }
    }

    fun nextPage() {
        updateConfig { cfg ->
            val entries = RearPage.entries
            val nextIdx = (cfg.selectedPage.ordinal + 1) % entries.size
            cfg.copy(selectedPage = entries[nextIdx])
        }
    }

    fun prevPage() {
        updateConfig { cfg ->
            val entries = RearPage.entries
            val prevIdx = (cfg.selectedPage.ordinal - 1 + entries.size) % entries.size
            cfg.copy(selectedPage = entries[prevIdx])
        }
    }

    fun setDisplays(list: List<DetectedDisplayInfo>) {
        _displays.value = list
    }

    fun setRearServiceRunning(running: Boolean) {
        _rearServiceRunning.value = running
    }

    fun setPresentationAttached(attached: Boolean) {
        _presentationAttached.value = attached
    }

    fun setMirrorActive(active: Boolean) {
        _mirrorActive.value = active
    }

    fun setLatestNotification(item: RearNotificationItem?) {
        _latestNotification.value = item
    }

    fun setMediaState(state: RearMediaState) {
        _mediaState.value = state
    }

    fun setBatteryState(state: RearBatteryState) {
        _batteryState.value = state
    }

    fun setTorchEnabled(enabled: Boolean) {
        _torchEnabled.value = enabled
    }

    fun setPomodoro(seconds: Int, running: Boolean) {
        _pomodoroSeconds.value = seconds
        _pomodoroRunning.value = running
    }

    fun setStatusLog(message: String) {
        _statusLog.value = message
    }
}
