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
import com.ducmanh.ultra11x.permissions.PermissionNavigator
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

class BankModeWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE = "com.ducmanh.ultra11x.ACTION_TOGGLE_BANK_MODE"
        private val isToggling = AtomicBoolean(false)

        fun updateAll(context: Context, busy: Boolean = false) {
            try {
                val appCtx = context.applicationContext
                val manager = AppWidgetManager.getInstance(appCtx)
                val ids = manager.getAppWidgetIds(
                    ComponentName(appCtx, BankModeWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return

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
                    if (busy) {
                        setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_busy)
                        setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_busy)
                        setImageViewResource(R.id.widget_icon, R.drawable.ic_widget_power)
                        setTextViewText(R.id.widget_title, "Đang xử lý...")
                        setTextColor(R.id.widget_title, 0xFF334155.toInt())
                        setTextViewText(R.id.widget_subtitle, "Vui lòng đợi")
                        setTextColor(R.id.widget_subtitle, 0xFF64748B.toInt())
                    } else {
                        val status = PermissionNavigator.readDevDebugStatus(appCtx)
                        if (status.isBankSafe) {
                            setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_safe)
                            setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_safe)
                            setImageViewResource(R.id.widget_icon, R.drawable.ic_widget_shield)
                            setTextViewText(R.id.widget_title, "Ngân hàng")
                            setTextColor(R.id.widget_title, 0xFF065F46.toInt())
                            setTextViewText(R.id.widget_subtitle, "An toàn • Chạm bật lại")
                            setTextColor(R.id.widget_subtitle, 0xFF15803D.toInt())
                        } else {
                            val activeLabel = when {
                                status.usbDebugOn && status.wifiDebugOn -> "Chạm tắt USB & Wi-Fi"
                                status.usbDebugOn -> "Chạm tắt Gỡ lỗi USB"
                                else -> "Chạm tắt Gỡ lỗi Wi-Fi"
                            }
                            setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_debug)
                            setInt(R.id.widget_badge, "setBackgroundResource", R.drawable.widget_badge_debug)
                            setImageViewResource(R.id.widget_icon, R.drawable.ic_widget_power)
                            setTextViewText(R.id.widget_title, "Gỡ lỗi BẬT")
                            setTextColor(R.id.widget_title, 0xFF0F172A.toInt())
                            setTextViewText(R.id.widget_subtitle, activeLabel)
                            setTextColor(R.id.widget_subtitle, 0xFF0D84FF.toInt())
                        }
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
        if (intent.action != ACTION_TOGGLE) return
        if (!isToggling.compareAndSet(false, true)) return

        val appCtx = context.applicationContext
        val hasDirect = PermissionNavigator.hasWriteSecureSettings(appCtx)
        val hasShell = ShizukuBridge.isReady()
        if (!hasDirect && !hasShell) {
            isToggling.set(false)
            Toast.makeText(
                appCtx,
                "Cần cấp Quyền bật/tắt 1 chạm trong 11ultra-X",
                Toast.LENGTH_LONG
            ).show()
            try {
                appCtx.startActivity(
                    Intent(appCtx, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                )
            } catch (_: Exception) {
            }
            updateAll(appCtx)
            return
        }

        updateAll(appCtx, busy = true)
        val pendingResult = goAsync()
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
                            if (ok) "✓ Đã tắt USB & Wi-Fi — An toàn vào Ngân hàng"
                            else "Chưa tắt được — mở 11ultra-X kiểm tra quyền 1 chạm",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        val enabledOk = RearDisplayEngine.enableDebuggingForUltra()
                        if (enabledOk && PermissionNavigator.isWifiConnected(appCtx)) {
                            delay(250L)
                            if (ShizukuBridge.refreshState() != ShizukuState.READY) {
                                try {
                                    val shizukuIntent = appCtx.packageManager
                                        .getLaunchIntentForPackage(ShizukuBridge.SHIZUKU_PACKAGE)
                                        ?.apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    if (shizukuIntent != null) {
                                        appCtx.startActivity(shizukuIntent)
                                    }
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                }
            } finally {
                isToggling.set(false)
                updateAll(appCtx, busy = false)
                pendingResult.finish()
                scope.cancel()
            }
        }
    }
}
