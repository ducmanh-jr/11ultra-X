package com.ducmanh.ultra11x.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class RearHubPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ultra11x_prefs", Context.MODE_PRIVATE)

    fun load(): RearHubConfig {
        val pageOrdinal = prefs.getInt(KEY_PAGE, 0).coerceIn(0, RearPage.entries.lastIndex)
        val overrideId = if (prefs.contains(KEY_DISPLAY_OVERRIDE)) {
            prefs.getInt(KEY_DISPLAY_OVERRIDE, -1).takeIf { it >= 0 }
        } else {
            null
        }
        return RearHubConfig(
            masterEnabled = prefs.getBoolean(KEY_MASTER_ENABLED, false),
            selectedPage = RearPage.entries[pageOrdinal],
            timeoutSeconds = prefs.getInt(KEY_TIMEOUT_SEC, 60),
            landscapeMode = prefs.getBoolean(KEY_LANDSCAPE, false),
            burnInProtection = prefs.getBoolean(KEY_BURN_IN, true),
            customAodTagline = prefs.getString(KEY_TAGLINE, "11ultra-X") ?: "11ultra-X",
            accentColorHex = prefs.getLong(KEY_ACCENT, 0xFF0284C7L),
            bgImagePath = prefs.getString(KEY_BG_IMAGE, null),
            blockFlipSensor = prefs.getBoolean(KEY_BLOCK_FLIP, true),
            shakeToWake = prefs.getBoolean(KEY_SHAKE_WAKE, false),
            shakeSensitivity = prefs.getInt(KEY_SHAKE_SENS, 1).coerceIn(0, 2),
            wakeOnCall = prefs.getBoolean(KEY_WAKE_CALL, true),
            wakeOnNotification = prefs.getBoolean(KEY_WAKE_NOTIF, true),
            allowAllNotificationApps = prefs.getBoolean(KEY_ALLOW_ALL_NOTIF, true),
            allowedPackages = prefs.getStringSet(KEY_ALLOWED_PKGS, emptySet())?.toSet() ?: emptySet(),
            wakeOnAppLaunch = prefs.getBoolean(KEY_WAKE_APP, false),
            appWakePackages = prefs.getStringSet(KEY_APP_WAKE_PKGS, emptySet())?.toSet() ?: emptySet(),
            appWakeShowQr = prefs.getBoolean(KEY_APP_SHOW_QR, true),
            qrImagePath = prefs.getString(KEY_QR_IMAGE, null),
            overheatAlert = prefs.getBoolean(KEY_OVERHEAT_ALERT, true),
            overheatThresholdC = prefs.getInt(KEY_OVERHEAT_THRESHOLD, 42),
            fullChargeAlert = prefs.getBoolean(KEY_FULL_CHARGE_ALERT, true),
            fullChargeThreshold = prefs.getInt(KEY_FULL_CHARGE_THRESHOLD, 100),
            bedtimeEnabled = prefs.getBoolean(KEY_BEDTIME_ENABLED, false),
            bedtimeStartMin = prefs.getInt(KEY_BEDTIME_START, 23 * 60),
            bedtimeEndMin = prefs.getInt(KEY_BEDTIME_END, 6 * 60 + 30),
            targetDisplayIdOverride = overrideId,
            manualRestrictedAck = prefs.getBoolean(KEY_ACK_RESTRICTED, false),
            manualAutostartAck = prefs.getBoolean(KEY_ACK_AUTOSTART, false),
            manualOtherPermAck = prefs.getBoolean(KEY_ACK_OTHER_PERM, false)
        )
    }

    fun save(config: RearHubConfig) {
        prefs.edit {
            putBoolean(KEY_MASTER_ENABLED, config.masterEnabled)
            putInt(KEY_PAGE, config.selectedPage.ordinal)
            putInt(KEY_TIMEOUT_SEC, config.timeoutSeconds)
            putBoolean(KEY_LANDSCAPE, config.landscapeMode)
            putBoolean(KEY_BURN_IN, config.burnInProtection)
            putString(KEY_TAGLINE, config.customAodTagline)
            putLong(KEY_ACCENT, config.accentColorHex)
            if (config.bgImagePath != null) {
                putString(KEY_BG_IMAGE, config.bgImagePath)
            } else {
                remove(KEY_BG_IMAGE)
            }
            putBoolean(KEY_BLOCK_FLIP, config.blockFlipSensor)
            putBoolean(KEY_SHAKE_WAKE, config.shakeToWake)
            putInt(KEY_SHAKE_SENS, config.shakeSensitivity)
            putBoolean(KEY_WAKE_CALL, config.wakeOnCall)
            putBoolean(KEY_WAKE_NOTIF, config.wakeOnNotification)
            putBoolean(KEY_ALLOW_ALL_NOTIF, config.allowAllNotificationApps)
            putStringSet(KEY_ALLOWED_PKGS, config.allowedPackages)
            putBoolean(KEY_WAKE_APP, config.wakeOnAppLaunch)
            putStringSet(KEY_APP_WAKE_PKGS, config.appWakePackages)
            putBoolean(KEY_APP_SHOW_QR, config.appWakeShowQr)
            if (config.qrImagePath != null) {
                putString(KEY_QR_IMAGE, config.qrImagePath)
            } else {
                remove(KEY_QR_IMAGE)
            }
            putBoolean(KEY_OVERHEAT_ALERT, config.overheatAlert)
            putInt(KEY_OVERHEAT_THRESHOLD, config.overheatThresholdC)
            putBoolean(KEY_FULL_CHARGE_ALERT, config.fullChargeAlert)
            putInt(KEY_FULL_CHARGE_THRESHOLD, config.fullChargeThreshold)
            putBoolean(KEY_BEDTIME_ENABLED, config.bedtimeEnabled)
            putInt(KEY_BEDTIME_START, config.bedtimeStartMin)
            putInt(KEY_BEDTIME_END, config.bedtimeEndMin)
            if (config.targetDisplayIdOverride != null) {
                putInt(KEY_DISPLAY_OVERRIDE, config.targetDisplayIdOverride)
            } else {
                remove(KEY_DISPLAY_OVERRIDE)
            }
            putBoolean(KEY_ACK_RESTRICTED, config.manualRestrictedAck)
            putBoolean(KEY_ACK_AUTOSTART, config.manualAutostartAck)
            putBoolean(KEY_ACK_OTHER_PERM, config.manualOtherPermAck)
        }
    }

    private companion object {
        const val KEY_MASTER_ENABLED = "master_enabled"
        const val KEY_PAGE = "selected_page"
        const val KEY_TIMEOUT_SEC = "timeout_seconds"
        const val KEY_LANDSCAPE = "landscape_mode"
        const val KEY_BURN_IN = "burn_in_protection"
        const val KEY_TAGLINE = "custom_tagline"
        const val KEY_ACCENT = "accent_color"
        const val KEY_BG_IMAGE = "bg_image_path"
        const val KEY_BLOCK_FLIP = "block_flip_sensor"
        const val KEY_SHAKE_WAKE = "shake_to_wake"
        const val KEY_SHAKE_SENS = "shake_sensitivity"
        const val KEY_WAKE_CALL = "wake_on_call"
        const val KEY_WAKE_NOTIF = "wake_on_notification"
        const val KEY_ALLOW_ALL_NOTIF = "allow_all_notif"
        const val KEY_ALLOWED_PKGS = "allowed_pkgs"
        const val KEY_WAKE_APP = "wake_on_app_launch"
        const val KEY_APP_WAKE_PKGS = "app_wake_pkgs"
        const val KEY_APP_SHOW_QR = "app_wake_show_qr"
        const val KEY_QR_IMAGE = "qr_image_path"
        const val KEY_OVERHEAT_ALERT = "overheat_alert"
        const val KEY_OVERHEAT_THRESHOLD = "overheat_threshold_c"
        const val KEY_FULL_CHARGE_ALERT = "full_charge_alert"
        const val KEY_FULL_CHARGE_THRESHOLD = "full_charge_threshold"
        const val KEY_BEDTIME_ENABLED = "bedtime_enabled"
        const val KEY_BEDTIME_START = "bedtime_start_min"
        const val KEY_BEDTIME_END = "bedtime_end_min"
        const val KEY_DISPLAY_OVERRIDE = "display_override"
        const val KEY_ACK_RESTRICTED = "ack_restricted"
        const val KEY_ACK_AUTOSTART = "ack_autostart"
        const val KEY_ACK_OTHER_PERM = "ack_other_perm"
    }
}
