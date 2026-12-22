package com.ducmanh.ultra11x.data

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BankBlockReason {
    NEED_WIFI,
    NEED_ONE_TAP_PERMISSION,
    NEED_MIUI_SECURITY_SETTING
}

data class ActionNotice(
    val id: Long = System.nanoTime(),
    val message: String,
    val isError: Boolean = false,
    val copyText: String? = null
)

object RearHubRepository {

    private var prefs: RearHubPrefs? = null
    private val playedGifCycleIds = mutableSetOf<String>()

    private val _config = MutableStateFlow(RearHubConfig())
    val config: StateFlow<RearHubConfig> = _config.asStateFlow()

    private val _displays = MutableStateFlow<List<DetectedDisplayInfo>>(emptyList())
    val displays: StateFlow<List<DetectedDisplayInfo>> = _displays.asStateFlow()

    private val _systemTimeoutMs = MutableStateFlow<Long?>(null)
    val systemTimeoutMs: StateFlow<Long?> = _systemTimeoutMs.asStateFlow()

    private val _rootReady = MutableStateFlow(false)
    val rootReady: StateFlow<Boolean> = _rootReady.asStateFlow()

    private val _appWatcherActive = MutableStateFlow(false)
    val appWatcherActive: StateFlow<Boolean> = _appWatcherActive.asStateFlow()

    private val _statusLog = MutableStateFlow("Sẵn sàng điều khiển màn hình phụ mặc định Xiaomi.")
    val statusLog: StateFlow<String> = _statusLog.asStateFlow()

    private val _devDebugStatus = MutableStateFlow(DevDebugStatus())
    val devDebugStatus: StateFlow<DevDebugStatus> = _devDebugStatus.asStateFlow()

    private val _hasOneTapPermission = MutableStateFlow(false)
    val hasOneTapPermission: StateFlow<Boolean> = _hasOneTapPermission.asStateFlow()

    private val _bankActionBusy = MutableStateFlow(false)
    val bankActionBusy: StateFlow<Boolean> = _bankActionBusy.asStateFlow()

    private val _bankActionFeedback = MutableStateFlow<String?>(null)
    val bankActionFeedback: StateFlow<String?> = _bankActionFeedback.asStateFlow()

    private val _lastRawError = MutableStateFlow<String?>(null)
    val lastRawError: StateFlow<String?> = _lastRawError.asStateFlow()

    private val _actionNotice = MutableStateFlow<ActionNotice?>(null)
    val actionNotice: StateFlow<ActionNotice?> = _actionNotice.asStateFlow()

    private val _subscreenScanBusy = MutableStateFlow(false)
    val subscreenScanBusy: StateFlow<Boolean> = _subscreenScanBusy.asStateFlow()

    private val _subscreenScanResult = MutableStateFlow<String?>(null)
    val subscreenScanResult: StateFlow<String?> = _subscreenScanResult.asStateFlow()

    private val _stockGestureWakeup = MutableStateFlow(true)
    val stockGestureWakeup: StateFlow<Boolean> = _stockGestureWakeup.asStateFlow()

    private val _stockFaceUpWakeup = MutableStateFlow(true)
    val stockFaceUpWakeup: StateFlow<Boolean> = _stockFaceUpWakeup.asStateFlow()

    private val _dismissIconEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val dismissIconEvents: SharedFlow<Unit> = _dismissIconEvents.asSharedFlow()

    private val _gifItems = MutableStateFlow<List<RearGifItem>>(emptyList())
    val gifItems: StateFlow<List<RearGifItem>> = _gifItems.asStateFlow()

    private val _gifDownloadBusy = MutableStateFlow(false)
    val gifDownloadBusy: StateFlow<Boolean> = _gifDownloadBusy.asStateFlow()

    private val _gifDownloadProgress = MutableStateFlow<String?>(null)
    val gifDownloadProgress: StateFlow<String?> = _gifDownloadProgress.asStateFlow()

    private val _bankBlockEvents = MutableSharedFlow<BankBlockReason>(extraBufferCapacity = 4)
    val bankBlockEvents: SharedFlow<BankBlockReason> = _bankBlockEvents.asSharedFlow()

    fun init(context: Context) {
        if (prefs == null) {
            val store = RearHubPrefs(context.applicationContext)
            prefs = store
            _config.value = store.load()
            _gifItems.value = store.loadGifItems().filter { java.io.File(it.filePath).exists() }
        }
    }

    fun isMasterActive(): Boolean {
        return _config.value.masterEnabled && !_devDebugStatus.value.isBankSafe
    }

    fun updateConfig(transform: (RearHubConfig) -> RearHubConfig) {
        _config.update { current ->
            val updated = transform(current)
            prefs?.save(updated)
            updated
        }
    }

    fun setDisplays(list: List<DetectedDisplayInfo>) {
        _displays.value = list
    }

    fun setSystemTimeoutMs(ms: Long?) {
        _systemTimeoutMs.value = ms
    }

    fun setRootReady(ready: Boolean) {
        _rootReady.value = ready
    }

    fun setAppWatcherActive(active: Boolean) {
        _appWatcherActive.value = active
    }

    fun setStatusLog(message: String) {
        _statusLog.value = message
    }

    fun setDevDebugStatus(status: DevDebugStatus) {
        _devDebugStatus.value = status
    }

    fun setHasOneTapPermission(granted: Boolean) {
        _hasOneTapPermission.value = granted
    }

    fun setBankActionBusy(busy: Boolean) {
        _bankActionBusy.value = busy
    }

    fun setBankActionFeedback(message: String?) {
        _bankActionFeedback.value = message
    }

    fun setLastRawError(error: String?) {
        _lastRawError.value = error
    }

    fun showNotice(message: String, isError: Boolean = false, copyText: String? = null) {
        _actionNotice.value = ActionNotice(
            id = System.nanoTime(),
            message = message,
            isError = isError,
            copyText = copyText
        )
    }

    fun clearNotice() {
        _actionNotice.value = null
    }

    fun setSubscreenScanBusy(busy: Boolean) {
        _subscreenScanBusy.value = busy
    }

    fun setSubscreenScanResult(result: String?) {
        _subscreenScanResult.value = result
    }

    fun setStockSensorStates(gestureWakeup: Boolean, faceUpWakeup: Boolean) {
        _stockGestureWakeup.value = gestureWakeup
        _stockFaceUpWakeup.value = faceUpWakeup
    }

    fun requestDismissIcon() {
        _dismissIconEvents.tryEmit(Unit)
    }

    fun emitBankBlock(reason: BankBlockReason) {
        _bankBlockEvents.tryEmit(reason)
    }

    fun loadStockTimeoutMs(): Long = prefs?.loadStockTimeoutMs() ?: 30_000L

    fun saveStockTimeoutMs(ms: Long) {
        prefs?.saveStockTimeoutMs(ms)
    }

    fun updateGifItems(transform: (List<RearGifItem>) -> List<RearGifItem>) {
        val next = transform(_gifItems.value)
        _gifItems.value = next
        prefs?.saveGifItems(next)
    }

    fun setGifDownloadState(busy: Boolean, progress: String? = null) {
        _gifDownloadBusy.value = busy
        _gifDownloadProgress.value = progress
    }

    @Synchronized
    fun pickNextRandomGif(): RearGifItem? {
        val active = _gifItems.value.filter {
            it.enabled && java.io.File(it.filePath).let { f -> f.exists() && f.length() > 100L }
        }
        val chosen = selectNextGif(active, prefs?.loadLastGifId(), playedGifCycleIds) ?: return null
        prefs?.saveLastGifId(chosen.id)
        return chosen
    }

    internal fun selectNextGif(
        activeItems: List<RearGifItem>,
        lastId: String?,
        cycleIds: MutableSet<String>
    ): RearGifItem? {
        if (activeItems.isEmpty()) return null
        if (activeItems.size == 1) {
            cycleIds.clear()
            cycleIds.add(activeItems[0].id)
            return activeItems[0]
        }
        var candidates = activeItems.filter { it.id !in cycleIds && it.id != lastId }
        if (candidates.isEmpty()) {
            cycleIds.clear()
            candidates = activeItems.filter { it.id != lastId }.ifEmpty { activeItems }
        }
        val chosen = candidates.random()
        cycleIds.add(chosen.id)
        return chosen
    }
}
