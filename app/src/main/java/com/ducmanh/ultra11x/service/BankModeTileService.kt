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
        if (status.isBankSafe) {
            openDevOptionsAndCollapse()
            return
        }

        scope.launch {
            val ok = RearDisplayEngine.activateBankMode("Ô cài đặt nhanh")
            updateTileState()
            if (ok) {
                Toast.makeText(
                    applicationContext,
                    "Đã tắt 3 mục — Sẵn sàng vào Ngân hàng",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                openDevOptionsAndCollapse()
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
            tile.subtitle = "An toàn • Đã tắt"
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.subtitle = "Chạm tắt 3 mục"
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openDevOptionsAndCollapse() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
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
