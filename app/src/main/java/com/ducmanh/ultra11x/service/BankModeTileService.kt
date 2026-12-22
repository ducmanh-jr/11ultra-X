package com.ducmanh.ultra11x.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator

class BankModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        RearHubRepository.init(applicationContext)
        RearDisplayEngine.init(applicationContext)
        RearDisplayEngine.toggleFromTileAsync {
            updateTileState()
            BankModeWidgetProvider.updateAll(applicationContext)
        }
    }

    private fun updateTileState() {
        try {
            val tile = qsTile ?: return
            RearHubRepository.init(applicationContext)
            val status = PermissionNavigator.readDevDebugStatus(this)
            RearHubRepository.setDevDebugStatus(status)
            val isActive = RearHubRepository.config.value.masterEnabled && !status.isBankSafe
            tile.label = "11ultra-X"
            if (isActive) {
                tile.state = Tile.STATE_ACTIVE
                tile.subtitle = "Đang ON • Chạm để TẮT"
            } else {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = "Đang OFF • Chạm để BẬT"
            }
            tile.updateTile()
        } catch (_: Exception) {
        }
    }
}
