package com.dmteam.waselagent.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.dmteam.waselagent.core.AgentState

class WaselTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, WaselOverlayService::class.java).apply {
            action = WaselOverlayService.ACTION_TOGGLE_LIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        syncTile()
    }

    private fun syncTile() {
        qsTile?.apply {
            state = if (AgentState.overlayRunning.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "WASEL Orb"
            updateTile()
        }
    }
}
