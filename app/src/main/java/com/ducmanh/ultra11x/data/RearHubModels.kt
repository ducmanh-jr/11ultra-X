package com.ducmanh.ultra11x.data

enum class RearPage(val label: String) {
    CLOCK("Đồng hồ"),
    NOTIFICATION("Thông báo"),
    MEDIA("Nhạc"),
    BATTERY_TOOLS("Pin & Tiện ích")
}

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

data class RearHubConfig(
    val selectedPage: RearPage = RearPage.CLOCK,
    val timeoutSeconds: Int = 60, // 0 = Always On
    val landscapeMode: Boolean = false,
    val burnInProtection: Boolean = true,
    val customAodTagline: String = "11ultra-X",
    val accentColorHex: Long = 0xFF0284C7L,
    val bgImagePath: String? = null,
    val allowAllNotificationApps: Boolean = true,
    val allowedPackages: Set<String> = emptySet(),
    val targetDisplayIdOverride: Int? = null,
    val manualRestrictedAck: Boolean = false,
    val manualAutostartAck: Boolean = false,
    val manualOtherPermAck: Boolean = false
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)
