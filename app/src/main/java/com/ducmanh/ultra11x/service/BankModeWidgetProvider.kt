package com.ducmanh.ultra11x.service

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast
import com.ducmanh.ultra11x.R
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class BankModeWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE = "com.ducmanh.ultra11x.ACTION_TOGGLE_BANK_MODE"

        fun updateAll(context: Context) {
            try {
                val appCtx = context.applicationContext
                val manager = AppWidgetManager.getInstance(appCtx)
                val ids = manager.getAppWidgetIds(
                    ComponentName(appCtx, BankModeWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return

                val status = PermissionNavigator.readDevDebugStatus(appCtx)
                val toggleIntent = Intent(appCtx, BankModeWidgetProvider::class.java).apply {
                    action = ACTION_TOGGLE
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    appCtx,
                    1610,
                    toggleIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )

                val views = RemoteViews(appCtx.packageName, R.layout.widget_bank_mode).apply {
                    if (status.isBankSafe) {
                        setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_safe)
                        setTextViewText(R.id.widget_title, "Ngân hàng ✓")
                        setTextColor(R.id.widget_title, 0xFF15803D.toInt())
                        setTextViewText(R.id.widget_subtitle, "Chạm bật lại")
                        setTextColor(R.id.widget_subtitle, 0xFF166534.toInt())
                    } else {
                        setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_debug)
                        setTextViewText(R.id.widget_title, "USB & Wi-Fi BẬT")
                        setTextColor(R.id.widget_title, 0xFF0F172A.toInt())
                        setTextViewText(R.id.widget_subtitle, "Chạm tắt ngay")
                        setTextColor(R.id.widget_subtitle, 0xFF3482FF.toInt())
                    }
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                }

                ids.forEach { id ->
                    manager.updateAppWidget(id, views)
                }
            } catch (_: Exception) {
            }
        }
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
        if (intent.action != ACTION_TOGGLE) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        RearDisplayEngine.init(appCtx)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            try {
                // Hard 8s cap so goAsync() never triggers a 10s BroadcastReceiver ANR
                withTimeoutOrNull(8_000L) {
                    val status = PermissionNavigator.readDevDebugStatus(appCtx)
                    if (!status.isBankSafe) {
                        val ok = RearDisplayEngine.activateBankMode("Nút màn hình")
                        Toast.makeText(
                            appCtx,
                            if (ok) "✓ Đã tắt USB & Wi-Fi" else "Chưa tắt được — mở 11ultra-X kiểm tra quyền 1 chạm",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        // enableDebuggingForUltra() already shows the exact Wi-Fi-aware Toast
                        RearDisplayEngine.enableDebuggingForUltra()
                    }
                    updateAll(appCtx)
                }
            } finally {
                pendingResult.finish()
                scope.cancel()
            }
        }
    }
}
