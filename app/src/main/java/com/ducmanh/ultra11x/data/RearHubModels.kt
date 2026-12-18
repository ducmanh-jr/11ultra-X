package com.ducmanh.ultra11x.data

enum class RearPage(val label: String) {
    CLOCK("Đồng hồ"),
    ENERGY("Năng lượng"),
    NOTIFICATION("Thông báo"),
    MEDIA("Nhạc"),
    QR("Mã QR")
}

enum class WakeReason {
    MANUAL,
    CALL,
    NOTIFICATION,
    APP,
    SHAKE,
    FLIP,
    ALERT
}

data class WakeRequest(
    val reason: WakeReason,
    val page: RearPage? = null
)

data class DetectedDisplayInfo(
    val displayId: Int,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val isDefault: Boolean,
    val stateName: String
)

data class RearNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMs: Long
)

data class RearMediaState(
    val title: String = "Chưa có nhạc đang phát",
    val artist: String = "Mở Spotify / YouTube / Zing",
    val isPlaying: Boolean = false,
    val hasActiveSession: Boolean = false
)

data class RearBatteryState(
    val levelPercent: Int = 0,
    val isCharging: Boolean = false,
    val wattageWatts: Float = 0f,
    val tempCelsius: Float = 0f
)

data class RearCallState(
    val key: String,
    val callerName: String,
    val appName: String,
    val statusText: String,
    val startedAtMs: Long
)

data class RearAlert(
    val text: String,
    val isWarning: Boolean
)

data class RearHubConfig(
    val masterEnabled: Boolean = false,
    val selectedPage: RearPage = RearPage.CLOCK,
    val timeoutSeconds: Int = 60, // 0 = Always On
    val landscapeMode: Boolean = false,
    val burnInProtection: Boolean = true,
    val customAodTagline: String = "11ultra-X",
    val accentColorHex: Long = 0xFF0284C7L,
    val bgImagePath: String? = null,
    val blockFlipSensor: Boolean = true,
    val shakeToWake: Boolean = false,
    val shakeSensitivity: Int = 1, // 0 = Nhẹ, 1 = Vừa, 2 = Mạnh
    val wakeOnCall: Boolean = true,
    val wakeOnNotification: Boolean = true,
    val allowAllNotificationApps: Boolean = true,
    val allowedPackages: Set<String> = emptySet(),
    val wakeOnAppLaunch: Boolean = false,
    val appWakePackages: Set<String> = emptySet(),
    val appWakeShowQr: Boolean = true,
    val qrImagePath: String? = null,
    val overheatAlert: Boolean = true,
    val overheatThresholdC: Int = 42,
    val fullChargeAlert: Boolean = true,
    val fullChargeThreshold: Int = 100,
    val bedtimeEnabled: Boolean = false,
    val bedtimeStartMin: Int = 23 * 60,
    val bedtimeEndMin: Int = 6 * 60 + 30,
    val targetDisplayIdOverride: Int? = null,
    val manualRestrictedAck: Boolean = false,
    val manualAutostartAck: Boolean = false,
    val manualOtherPermAck: Boolean = false
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)
