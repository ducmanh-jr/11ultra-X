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
            selectedPage = RearPage.entries[pageOrdinal],
            timeoutSeconds = prefs.getInt(KEY_TIMEOUT_SEC, 60),
            landscapeMode = prefs.getBoolean(KEY_LANDSCAPE, false),
            burnInProtection = prefs.getBoolean(KEY_BURN_IN, true),
            customAodTagline = prefs.getString(KEY_TAGLINE, "11ultra-X") ?: "11ultra-X",
            accentColorHex = prefs.getLong(KEY_ACCENT, 0xFF0284C7L),
            bgImagePath = prefs.getString(KEY_BG_IMAGE, null),
            allowAllNotificationApps = prefs.getBoolean(KEY_ALLOW_ALL_NOTIF, true),
            allowedPackages = prefs.getStringSet(KEY_ALLOWED_PKGS, emptySet()) ?: emptySet(),
            targetDisplayIdOverride = overrideId,
            manualRestrictedAck = prefs.getBoolean(KEY_ACK_RESTRICTED, false),
            manualAutostartAck = prefs.getBoolean(KEY_ACK_AUTOSTART, false),
            manualOtherPermAck = prefs.getBoolean(KEY_ACK_OTHER_PERM, false)
        )
    }

    fun save(config: RearHubConfig) {
        prefs.edit {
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
            putBoolean(KEY_ALLOW_ALL_NOTIF, config.allowAllNotificationApps)
            putStringSet(KEY_ALLOWED_PKGS, config.allowedPackages)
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
        const val KEY_PAGE = "selected_page"
        const val KEY_TIMEOUT_SEC = "timeout_seconds"
        const val KEY_LANDSCAPE = "landscape_mode"
        const val KEY_BURN_IN = "burn_in_protection"
        const val KEY_TAGLINE = "custom_tagline"
        const val KEY_ACCENT = "accent_color"
        const val KEY_BG_IMAGE = "bg_image_path"
        const val KEY_ALLOW_ALL_NOTIF = "allow_all_notif"
        const val KEY_ALLOWED_PKGS = "allowed_pkgs"
        const val KEY_DISPLAY_OVERRIDE = "display_override"
        const val KEY_ACK_RESTRICTED = "ack_restricted"
        const val KEY_ACK_AUTOSTART = "ack_autostart"
        const val KEY_ACK_OTHER_PERM = "ack_other_perm"
    }
}
