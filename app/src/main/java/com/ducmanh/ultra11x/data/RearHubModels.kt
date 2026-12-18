package com.ducmanh.ultra11x.data

enum class RearPage(val label: String) {
    ENERGY("Năng lượng"),
    QR("Mã QR"),
    FILL_LIGHT("Đèn trợ sáng")
}

enum class WakeReason {
    MANUAL,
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

data class RearBatteryState(
    val levelPercent: Int = 0,
    val isCharging: Boolean = false,
    val wattageWatts: Float = 0f,
    val tempCelsius: Float = 0f
)

data class RearAlert(
    val text: String,
    val isWarning: Boolean
)

data class RearHubConfig(
    val masterEnabled: Boolean = false,
    val selectedPage: RearPage = RearPage.ENERGY,
    val timeoutSeconds: Int = 60, // 0 = Always On
    val burnInProtection: Boolean = true,
    val accentColorHex: Long = 0xFF0284C7L,
    val fillLightTone: Int = 0, // 0 = Trắng, 1 = Ấm, 2 = Dịu
    val blockFlipSensor: Boolean = true,
    val shakeToWake: Boolean = false,
    val shakeSensitivity: Int = 1, // 0 = Nhẹ, 1 = Vừa, 2 = Mạnh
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
