package com.ducmanh.ultra11x.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.ducmanh.ultra11x.MainActivity
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.data.WakeReason
import com.ducmanh.ultra11x.data.WakeRequest
import com.ducmanh.ultra11x.display.RearDisplayEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class RearDisplayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var engine: RearDisplayEngine

    override fun onCreate() {
        super.onCreate()
        RearHubRepository.init(applicationContext)
        createChannel()
        val notif = buildForegroundNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
        RearHubRepository.setRearServiceRunning(true)
        engine = RearDisplayEngine(applicationContext, scope)
        engine.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                RearHubRepository.updateConfig { it.copy(masterEnabled = false) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_WAKE -> engine.wake(WakeRequest(WakeReason.MANUAL))
            ACTION_REFRESH -> engine.refreshOnly()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (::engine.isInitialized) {
            engine.stop()
        }
        RearHubRepository.setRearServiceRunning(false)
        RearHubRepository.setPresentationAttached(false)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(
            CHANNEL_ID,
            "11ultra-X",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Dịch vụ điều khiển màn hình phụ Mi 11 Ultra"
        }
        nm.createNotificationChannel(ch)
    }

    private fun buildForegroundNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, RearDisplayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("11ultra-X")
            .setContentText("Màn hình phụ đang hoạt động")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Tắt", stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "ultra11x_rear_channel"
        private const val NOTIFICATION_ID = 1101

        const val ACTION_START = "com.ducmanh.ultra11x.START"
        const val ACTION_STOP = "com.ducmanh.ultra11x.STOP"
        const val ACTION_WAKE = "com.ducmanh.ultra11x.WAKE"
        const val ACTION_REFRESH = "com.ducmanh.ultra11x.REFRESH"

        fun start(context: Context) {
            try {
                context.startForegroundService(
                    Intent(context, RearDisplayService::class.java).setAction(ACTION_START)
                )
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.startService(
                    Intent(context, RearDisplayService::class.java).setAction(ACTION_STOP)
                )
            } catch (_: Exception) {
            }
        }

        fun wake(context: Context) {
            try {
                context.startService(
                    Intent(context, RearDisplayService::class.java).setAction(ACTION_WAKE)
                )
            } catch (_: Exception) {
            }
        }

        fun refresh(context: Context) {
            try {
                context.startService(
                    Intent(context, RearDisplayService::class.java).setAction(ACTION_REFRESH)
                )
            } catch (_: Exception) {
            }
        }
    }
}
