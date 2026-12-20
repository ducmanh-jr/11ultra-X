package com.ducmanh.ultra11x.data

enum class AppWakeMode(val label: String) {
    ANY_APP("Bất kỳ app nào"),
    SELECTED_APPS("App đã chọn")
}

data class DetectedDisplayInfo(
    val displayId: Int,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val isDefault: Boolean,
    val stateName: String
)

data class DevDebugStatus(
    val devOptionsOn: Boolean = false,
    val usbDebugOn: Boolean = false,
    val wifiDebugOn: Boolean = false
) {
    val isBankSafe: Boolean get() = !usbDebugOn && !wifiDebugOn
}

data class RearHubConfig(
    val masterEnabled: Boolean = true,
    val showAppIconOnLaunch: Boolean = true,
    val appIconDurationSec: Int = 5, // 3, 5, 8
    val showIconOnHome: Boolean = true,
    val timeoutSeconds: Int = 60, // 30, 60, 120, 300, 0 = Luôn sáng
    val keepAwakeEnforced: Boolean = true,
    val wakeOnAppLaunch: Boolean = false,
    val appWakeMode: AppWakeMode = AppWakeMode.ANY_APP,
    val appWakePackages: Set<String> = emptySet(),
    val autoBankModeOnAppLaunch: Boolean = false,
    val bankAppPackages: Set<String> = emptySet(),
    val showNotificationsOnRear: Boolean = false,
    val showNotificationContent: Boolean = true,
    val manualRestrictedAck: Boolean = false,
    val manualAutostartAck: Boolean = false,
    val manualOtherPermAck: Boolean = false
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)
