package com.lanmic.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * 下拉控制中心快捷磁贴：兼容 Android 11–17
 * 当 Android 14+ 系统限制后台直接拉起麦克风前台服务时，自动唤醒主界面立即开启收音
 */
class MicTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        if (MicService.isRunning.get()) {
            stopService(Intent(this, MicService::class.java))
            syncTile()
            return
        }

        val hasMic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val prefs = getSharedPreferences("lanmic", MODE_PRIVATE)
        val savedIp = prefs.getString("ip", "") ?: ""

        if (hasMic && savedIp.isNotBlank()) {
            try {
                val intent = Intent(this, MicService::class.java).putExtra(MicService.EXTRA_IP, savedIp)
                startForegroundService(intent)
                syncTile()
                return
            } catch (_: Exception) {
                // Android 14+ 退后台启动 microphone FGS 受限时，走下方唤醒兜底
            }
        }

        val launch = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_FORCE_START, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this, 200, launch,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launch)
        }
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val active = MicService.isRunning.get()
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "收音中" else "LanMic"
        tile.updateTile()
    }
}
