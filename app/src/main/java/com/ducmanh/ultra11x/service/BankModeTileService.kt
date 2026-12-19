package com.ducmanh.ultra11x.service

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

        scope.launch {
            if (status.isBankSafe) {
                RearDisplayEngine.enableDebuggingForUltra()
                updateTileState()
                BankModeWidgetProvider.updateAll(applicationContext)
            } else {
                val ok = RearDisplayEngine.activateBankMode("Ô cài đặt nhanh")
                updateTileState()
                BankModeWidgetProvider.updateAll(applicationContext)
                Toast.makeText(
                    applicationContext,
                    if (ok) "✓ Đã tắt Gỡ lỗi USB & Wi-Fi" else "Cần cấp quyền 1 chạm trong tab Shizuku",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun updateTileState() {
        try {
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
        } catch (_: Exception) {
        }
    }
}
