package com.ducmanh.ultra11x.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.data.RearMediaState
import com.ducmanh.ultra11x.data.RearNotificationItem
import com.ducmanh.ultra11x.data.RearPage

class RearNotificationListenerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushMediaState()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushMediaState()
        }
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            attachPrimaryController(controllers)
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        RearHubRepository.init(applicationContext)
        setupMediaSessionListener()
    }

    override fun onListenerDisconnected() {
        detachController()
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
        if (instance === this) {
            instance = null
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return
        val notif = sbn.notification ?: return
        if (notif.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val config = RearHubRepository.config.value
        if (!config.allowAllNotificationApps && sbn.packageName !in config.allowedPackages) {
            return
        }

        val extras = notif.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val appLabel = resolveAppLabel(sbn.packageName)
        RearHubRepository.setLatestNotification(
            RearNotificationItem(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = appLabel,
                title = title.ifEmpty { appLabel },
                text = text,
                timestampMs = sbn.postTime
            )
        )
        if (RearHubRepository.rearServiceRunning.value) {
            RearHubRepository.updateConfig { it.copy(selectedPage = RearPage.NOTIFICATION) }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val current = RearHubRepository.latestNotification.value ?: return
        if (current.key == sbn.key) {
            RearHubRepository.setLatestNotification(null)
        }
    }

    private fun setupMediaSessionListener() {
        try {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            sessionManager = msm
            val cn = ComponentName(this, RearNotificationListenerService::class.java)
            msm.addOnActiveSessionsChangedListener(sessionsListener, cn)
            attachPrimaryController(msm.getActiveSessions(cn))
        } catch (_: Exception) {
        }
    }

    private fun attachPrimaryController(controllers: List<MediaController>?) {
        detachController()
        val chosen = controllers?.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers?.firstOrNull()
        activeController = chosen
        chosen?.registerCallback(controllerCallback)
        pushMediaState()
    }

    private fun detachController() {
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {
        }
        activeController = null
    }

    private fun pushMediaState() {
        val ctrl = activeController
        if (ctrl == null) {
            RearHubRepository.setMediaState(RearMediaState())
            return
        }
        val meta = ctrl.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Đang phát media"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: resolveAppLabel(ctrl.packageName)
        val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        RearHubRepository.setMediaState(
            RearMediaState(
                title = title,
                artist = artist,
                isPlaying = playing,
                hasActiveSession = true
            )
        )
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    companion object {
        @Volatile
        private var instance: RearNotificationListenerService? = null

        fun playPause() {
            val ctrl = instance?.activeController ?: return
            val state = ctrl.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING) {
                ctrl.transportControls.pause()
            } else {
                ctrl.transportControls.play()
            }
        }

        fun skipNext() {
            instance?.activeController?.transportControls?.skipToNext()
        }

        fun skipPrevious() {
            instance?.activeController?.transportControls?.skipToPrevious()
        }

        fun dismissNotification(key: String?) {
            if (key != null) {
                try {
                    instance?.cancelNotification(key)
                } catch (_: Exception) {
                }
            }
            RearHubRepository.setLatestNotification(null)
        }
    }
}
