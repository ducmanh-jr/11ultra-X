package com.ducmanh.ultra11x.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class RearHubPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ultra11x_prefs", Context.MODE_PRIVATE)

    fun load(): RearHubConfig {
        val modeOrdinal = prefs.getInt(KEY_APP_WAKE_MODE, 0)
            .coerceIn(0, AppWakeMode.entries.lastIndex)
        return RearHubConfig(
            masterEnabled = prefs.getBoolean(KEY_MASTER_ENABLED, true),
            showAppIconOnLaunch = prefs.getBoolean(KEY_SHOW_APP_ICON, true),
            appIconDurationSec = prefs.getInt(KEY_APP_ICON_DURATION_SEC, 5),
            showIconOnHome = prefs.getBoolean(KEY_SHOW_ICON_ON_HOME, true),
            timeoutSeconds = prefs.getInt(KEY_TIMEOUT_SEC, 60),
            keepAwakeEnforced = prefs.getBoolean(KEY_KEEP_AWAKE_ENFORCED, true),
            wakeOnAppLaunch = prefs.getBoolean(KEY_WAKE_APP, false),
            appWakeMode = AppWakeMode.entries[modeOrdinal],
            appWakePackages = prefs.getStringSet(KEY_APP_WAKE_PKGS, emptySet())?.toSet() ?: emptySet(),
            autoBankModeOnAppLaunch = prefs.getBoolean(KEY_AUTO_BANK_MODE, false),
            bankAppPackages = prefs.getStringSet(KEY_BANK_APP_PKGS, emptySet())?.toSet() ?: emptySet(),
            showNotificationsOnRear = prefs.getBoolean(KEY_SHOW_NOTIFICATIONS_ON_REAR, false),
            showNotificationContent = prefs.getBoolean(KEY_SHOW_NOTIFICATION_CONTENT, true),
            manualRestrictedAck = prefs.getBoolean(KEY_ACK_RESTRICTED, false),
            manualAutostartAck = prefs.getBoolean(KEY_ACK_AUTOSTART, false),
            manualOtherPermAck = prefs.getBoolean(KEY_ACK_OTHER_PERM, false)
        )
    }

    fun save(config: RearHubConfig) {
        prefs.edit {
            putBoolean(KEY_MASTER_ENABLED, config.masterEnabled)
            putBoolean(KEY_SHOW_APP_ICON, config.showAppIconOnLaunch)
            putInt(KEY_APP_ICON_DURATION_SEC, config.appIconDurationSec)
            putBoolean(KEY_SHOW_ICON_ON_HOME, config.showIconOnHome)
            putInt(KEY_TIMEOUT_SEC, config.timeoutSeconds)
            putBoolean(KEY_KEEP_AWAKE_ENFORCED, config.keepAwakeEnforced)
            putBoolean(KEY_WAKE_APP, config.wakeOnAppLaunch)
            putInt(KEY_APP_WAKE_MODE, config.appWakeMode.ordinal)
            putStringSet(KEY_APP_WAKE_PKGS, config.appWakePackages)
            putBoolean(KEY_AUTO_BANK_MODE, config.autoBankModeOnAppLaunch)
            putStringSet(KEY_BANK_APP_PKGS, config.bankAppPackages)
            putBoolean(KEY_SHOW_NOTIFICATIONS_ON_REAR, config.showNotificationsOnRear)
            putBoolean(KEY_SHOW_NOTIFICATION_CONTENT, config.showNotificationContent)
            putBoolean(KEY_ACK_RESTRICTED, config.manualRestrictedAck)
            putBoolean(KEY_ACK_AUTOSTART, config.manualAutostartAck)
            putBoolean(KEY_ACK_OTHER_PERM, config.manualOtherPermAck)
        }
    }

    fun loadStockTimeoutMs(): Long =
        prefs.getLong(KEY_STOCK_TIMEOUT_MS, 30_000L).coerceIn(5_000L, 60_000L)

    fun saveStockTimeoutMs(ms: Long) {
        if (ms in 5_000L..60_000L) {
            prefs.edit { putLong(KEY_STOCK_TIMEOUT_MS, ms) }
        }
    }

    private companion object {
        const val KEY_STOCK_TIMEOUT_MS = "stock_system_timeout_ms"
        const val KEY_MASTER_ENABLED = "master_enabled"
        const val KEY_SHOW_APP_ICON = "show_app_icon_on_launch"
        const val KEY_APP_ICON_DURATION_SEC = "app_icon_duration_sec"
        const val KEY_SHOW_ICON_ON_HOME = "show_icon_on_home"
        const val KEY_TIMEOUT_SEC = "timeout_seconds"
        const val KEY_KEEP_AWAKE_ENFORCED = "keep_awake_enforced"
        const val KEY_WAKE_APP = "wake_on_app_launch"
        const val KEY_APP_WAKE_MODE = "app_wake_mode"
        const val KEY_APP_WAKE_PKGS = "app_wake_pkgs"
        const val KEY_AUTO_BANK_MODE = "auto_bank_mode_on_launch"
        const val KEY_BANK_APP_PKGS = "bank_app_pkgs"
        const val KEY_SHOW_NOTIFICATIONS_ON_REAR = "show_notifications_on_rear"
        const val KEY_SHOW_NOTIFICATION_CONTENT = "show_notification_content"
        const val KEY_ACK_RESTRICTED = "ack_restricted"
        const val KEY_ACK_AUTOSTART = "ack_autostart"
        const val KEY_ACK_OTHER_PERM = "ack_other_perm"
    }
}
