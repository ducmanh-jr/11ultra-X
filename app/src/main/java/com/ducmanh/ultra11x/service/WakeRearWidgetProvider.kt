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
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.root.RootManager
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.shizuku.ShizukuState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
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
                    setImageViewResource(
                        R.id.widget_wake_icon,
                        if (busy) R.drawable.ic_widget_sun else R.drawable.ic_widget_moon
                    )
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
        RearHubRepository.init(appCtx)
        val masterOn = RearHubRepository.config.value.masterEnabled &&
            !PermissionNavigator.readDevDebugStatus(appCtx).isBankSafe
        if (!masterOn) {
            isWaking.set(false)
            Toast.makeText(
                appCtx,
                "11ultra-X đang OFF — bấm nút tròn để bật lại",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        updateAll(appCtx, busy = true)
        val pendingResult = goAsync()
        RearDisplayEngine.init(appCtx)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            try {
                withTimeoutOrNull(8_000L) {
                    if (!ShizukuBridge.isReady() && !RootManager.isSuBinaryPresent()) {
                        repeat(12) {
                            if (ShizukuBridge.refreshState() == ShizukuState.READY || ShizukuBridge.isReady()) {
                                return@repeat
                            }
                            delay(100L)
                        }
                    }
                    val hasPrivilege = ShizukuBridge.isReady() || RootManager.isSuBinaryPresent()
                    if (!hasPrivilege) {
                        Toast.makeText(
                            appCtx,
                            "Cần kết nối Shizuku để khôi phục màn phụ",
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
                    val ok = RearDisplayEngine.restoreStockSubscreenNow()
                    Toast.makeText(
                        appCtx,
                        if (ok) "✓ Đã khôi phục màn phụ mặc định" else "Chưa khôi phục được màn phụ",
                        Toast.LENGTH_SHORT
                    ).show()
                    delay(1200L)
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
