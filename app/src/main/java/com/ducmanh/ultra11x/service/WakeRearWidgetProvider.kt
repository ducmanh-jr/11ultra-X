package com.ducmanh.ultra11x.service

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.Toast
import com.ducmanh.ultra11x.MainActivity
import com.ducmanh.ultra11x.R
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.root.RootManager
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

class WakeRearWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_WAKE = "com.ducmanh.ultra11x.ACTION_WAKE_REAR_NOW"
        private val isWaking = AtomicBoolean(false)

        fun updateAll(context: Context, busy: Boolean = false) {
            try {
                val appCtx = context.applicationContext
                val manager = AppWidgetManager.getInstance(appCtx)
                val ids = manager.getAppWidgetIds(
                    ComponentName(appCtx, WakeRearWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return

                val wakeIntent = Intent(appCtx, WakeRearWidgetProvider::class.java).apply {
                    action = ACTION_WAKE
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    appCtx,
                    1611,
                    wakeIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )

                val views = RemoteViews(appCtx.packageName, R.layout.widget_wake_rear).apply {
                    if (busy) {
                        setInt(R.id.widget_wake_root, "setBackgroundResource", R.drawable.widget_bg_busy)
                        setInt(R.id.widget_wake_badge, "setBackgroundResource", R.drawable.widget_badge_busy)
                        setTextViewText(R.id.widget_wake_title, "Đang bật...")
                        setTextColor(R.id.widget_wake_title, 0xFF334155.toInt())
                        setTextViewText(R.id.widget_wake_subtitle, "Đánh thức màn phụ")
                        setTextColor(R.id.widget_wake_subtitle, 0xFF64748B.toInt())
                    } else {
                        setInt(R.id.widget_wake_root, "setBackgroundResource", R.drawable.widget_bg_debug)
                        setInt(R.id.widget_wake_badge, "setBackgroundResource", R.drawable.widget_badge_debug)
                        setTextViewText(R.id.widget_wake_title, "Sáng ngay")
                        setTextColor(R.id.widget_wake_title, 0xFF0F172A.toInt())
                        setTextViewText(R.id.widget_wake_subtitle, "Chạm bật màn phụ")
                        setTextColor(R.id.widget_wake_subtitle, 0xFF0D84FF.toInt())
                    }
                    setOnClickPendingIntent(R.id.widget_wake_root, pendingIntent)
                }

                ids.forEach { id ->
                    manager.updateAppWidget(id, views)
                }
            } catch (_: Exception) {
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        updateAll(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAll(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        updateAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            updateAll(context)
            return
        }
        if (intent.action != ACTION_WAKE) return
        if (!isWaking.compareAndSet(false, true)) return

        val appCtx = context.applicationContext
        updateAll(appCtx, busy = true)
        val pendingResult = goAsync()
        RearDisplayEngine.init(appCtx)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            try {
                withTimeoutOrNull(8_000L) {
                    val hasPrivilege = ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()
                    if (!hasPrivilege) {
                        Toast.makeText(
                            appCtx,
                            "Cần kết nối Shizuku để bật sáng màn phụ",
                            Toast.LENGTH_SHORT
                        ).show()
                        try {
                            appCtx.startActivity(
                                Intent(appCtx, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                }
                            )
                        } catch (_: Exception) {
                        }
                        return@withTimeoutOrNull
                    }
                    val woke = RearDisplayEngine.wakeRearScreenNow()
                    Toast.makeText(
                        appCtx,
                        if (woke) "✓ Đã bật sáng màn phụ" else "Đã gửi lệnh đánh thức màn phụ",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } finally {
                isWaking.set(false)
                updateAll(appCtx, busy = false)
                pendingResult.finish()
                scope.cancel()
            }
        }
    }
}
