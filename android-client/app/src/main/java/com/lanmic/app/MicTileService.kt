package com.lanmic.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class MicTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (MicService.isRunning.get()) {
            stopService(Intent(this, MicService::class.java))
        } else {
            val hasMic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val prefs = getSharedPreferences("lanmic", MODE_PRIVATE)
            val savedIp = prefs.getString("ip", "") ?: ""
            if (hasMic && savedIp.isNotBlank()) {
                try {
                    val intent = Intent(this, MicService::class.java).putExtra(MicService.EXTRA_IP, savedIp)
                    startForegroundService(intent)
                } catch (_: Exception) {
                }
            }
        }
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val active = MicService.isRunning.get()
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "收音中" else "LanMic"
        tile.updateTile()
    }
}
