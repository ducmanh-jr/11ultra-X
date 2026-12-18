package com.ducmanh.ultra11x.data

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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

    private val _panelActive = MutableStateFlow(false)
    val panelActive: StateFlow<Boolean> = _panelActive.asStateFlow()

    private val _userInteractionTick = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val userInteractionTick: SharedFlow<Unit> = _userInteractionTick.asSharedFlow()

    private val _torchToggleEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val torchToggleEvents: SharedFlow<Unit> = _torchToggleEvents.asSharedFlow()

    private val _batteryState = MutableStateFlow(RearBatteryState())
    val batteryState: StateFlow<RearBatteryState> = _batteryState.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _alert = MutableStateFlow<RearAlert?>(null)
    val alert: StateFlow<RearAlert?> = _alert.asStateFlow()

    private val _activePage = MutableStateFlow(RearPage.ENERGY)
    val activePage: StateFlow<RearPage> = _activePage.asStateFlow()

    private val _wakeRequests = MutableSharedFlow<WakeRequest>(extraBufferCapacity = 16)
    val wakeRequests: SharedFlow<WakeRequest> = _wakeRequests.asSharedFlow()

    private val _statusLog = MutableStateFlow("Chế độ song song: trả về mặc định Xiaomi khi tắt.")
    val statusLog: StateFlow<String> = _statusLog.asStateFlow()

    fun init(context: Context) {
        if (prefs == null) {
            val store = RearHubPrefs(context.applicationContext)
            prefs = store
            val loaded = store.load()
            _config.value = loaded
            _activePage.value = loaded.selectedPage
        }
    }

    fun updateConfig(transform: (RearHubConfig) -> RearHubConfig) {
        _config.update { current ->
            val updated = transform(current)
            prefs?.save(updated)
            if (updated.selectedPage != current.selectedPage) {
                _activePage.value = updated.selectedPage
            }
            updated
        }
    }

    fun nextPage() {
        val entries = RearPage.entries
        val nextIdx = (_activePage.value.ordinal + 1) % entries.size
        val next = entries[nextIdx]
        _activePage.value = next
        updateConfig { it.copy(selectedPage = next) }
    }

    fun prevPage() {
        val entries = RearPage.entries
        val prevIdx = (_activePage.value.ordinal - 1 + entries.size) % entries.size
        val prev = entries[prevIdx]
        _activePage.value = prev
        updateConfig { it.copy(selectedPage = prev) }
    }

    fun cycleFillLightTone() {
        updateConfig { cfg ->
            cfg.copy(fillLightTone = (cfg.fillLightTone + 1) % 3)
        }
    }

    fun setActivePage(page: RearPage) {
        _activePage.value = page
    }

    fun requestWake(request: WakeRequest) {
        _wakeRequests.tryEmit(request)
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

    fun setPanelActive(active: Boolean) {
        _panelActive.value = active
    }

    fun notifyUserInteraction() {
        _userInteractionTick.tryEmit(Unit)
    }

    fun requestToggleTorch() {
        _torchToggleEvents.tryEmit(Unit)
    }

    fun setBatteryState(state: RearBatteryState) {
        _batteryState.value = state
    }

    fun setTorchEnabled(enabled: Boolean) {
        _torchEnabled.value = enabled
    }

    fun setAlert(alert: RearAlert?) {
        _alert.value = alert
    }

    fun setStatusLog(message: String) {
        _statusLog.value = message
    }
}
