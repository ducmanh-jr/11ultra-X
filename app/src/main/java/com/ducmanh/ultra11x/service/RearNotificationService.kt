package com.ducmanh.ultra11x.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine

class RearNotificationService : NotificationListenerService() {

    private var lastKey: String? = null
    private var lastPostMs: Long = 0L

    override fun onListenerConnected() {
        super.onListenerConnected()
        RearHubRepository.init(applicationContext)
        RearDisplayEngine.init(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return

        RearHubRepository.init(applicationContext)
        val cfg = RearHubRepository.config.value
        if (!cfg.masterEnabled || !cfg.showNotificationsOnRear) return

        val notification = sbn.notification ?: return
        val flags = notification.flags
        val ignoreMask = Notification.FLAG_ONGOING_EVENT or
            Notification.FLAG_FOREGROUND_SERVICE or
            Notification.FLAG_GROUP_SUMMARY
        if ((flags and ignoreMask) != 0) return

        val category = notification.category
        if (category == Notification.CATEGORY_SERVICE ||
            category == Notification.CATEGORY_PROGRESS
        ) {
            return
        }

        val now = System.currentTimeMillis()
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val text = (bigText?.takeIf { it.isNotBlank() }
            ?: extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim())

        val dedupKey = "${sbn.key}|$title|$text"
        if (dedupKey == lastKey && now - lastPostMs < 1500L) {
            return
        }
        lastKey = dedupKey
        lastPostMs = now

        RearDisplayEngine.init(applicationContext)
        RearDisplayEngine.onNotificationPosted(
            pkg = sbn.packageName,
            title = title,
            text = text
        )
    }
}
