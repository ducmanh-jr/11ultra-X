package com.ducmanh.ultra11x.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BankModeTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        RearDisplayEngine.init(applicationContext)
        val status = PermissionNavigator.readDevDebugStatus(this)

        scope.launch {
            if (status.isBankSafe) {
                val ok = RearDisplayEngine.enableDebuggingForUltra()
                updateTileState()
                BankModeWidgetProvider.updateAll(applicationContext)
                if (ok) {
                    Toast.makeText(
                        applicationContext,
                        "✓ Đã bật lại USB & Wi-Fi — bấm Bắt đầu trong Shizuku",
                        Toast.LENGTH_SHORT
                    ).show()
                    val shizukuLaunch = packageManager.getLaunchIntentForPackage(ShizukuBridge.SHIZUKU_PACKAGE)
                        ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    if (shizukuLaunch != null) {
                        openIntentAndCollapse(shizukuLaunch)
                    } else {
                        openDevOptionsAndCollapse()
                    }
                } else {
                    openDevOptionsAndCollapse()
                }
            } else {
                val ok = RearDisplayEngine.activateBankMode("Ô cài đặt nhanh")
                updateTileState()
                BankModeWidgetProvider.updateAll(applicationContext)
                if (ok) {
                    Toast.makeText(
                        applicationContext,
                        "Đã tắt Gỡ lỗi USB & Wi-Fi — Sẵn sàng vào Ngân hàng",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    openDevOptionsAndCollapse()
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val status = PermissionNavigator.readDevDebugStatus(this)
        RearHubRepository.setDevDebugStatus(status)
        tile.label = "Chế độ Ngân hàng"
        if (status.isBankSafe) {
            tile.state = Tile.STATE_ACTIVE
            tile.subtitle = "An toàn • Chạm bật lại"
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.subtitle = "Chạm tắt USB & Wi-Fi"
        }
        tile.updateTile()
    }

    private fun openDevOptionsAndCollapse() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        openIntentAndCollapse(intent)
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openIntentAndCollapse(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                1601,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
