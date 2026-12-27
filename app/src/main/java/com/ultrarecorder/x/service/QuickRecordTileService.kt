package com.ultrarecorder.x.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class QuickRecordTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val isRec = RecordingStateHolder.state.value.status == RecordStatus.RECORDING
        qsTile?.let { tile ->
            tile.state = if (isRec) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = if (isRec) "Stop Recording" else "Ultra Record"
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val isRec = RecordingStateHolder.state.value.status == RecordStatus.RECORDING
        if (isRec) {
            val stopIntent = Intent(this, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_STOP
            }
            startService(stopIntent)
        } else {
            val permIntent = Intent(this, ProjectionPermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(permIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(permIntent)
            }
        }
    }
}
