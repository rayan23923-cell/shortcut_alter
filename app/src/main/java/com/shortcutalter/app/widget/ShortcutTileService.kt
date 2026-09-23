package com.shortcutalter.app.widget

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.shortcutalter.app.R

/**
 * A single Quick Settings tile that opens [TilePickerActivity] to run any shortcut in the
 * library — the closest match Android's one-tile-per-declared-`TileService` model has to
 * iOS Control Center's general-purpose "Shortcuts" button. (An earlier version bound the
 * tile to one pre-assigned shortcut instead; that store/controller is gone now that every
 * tap opens the picker.)
 */
class ShortcutTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = getString(R.string.app_name)
            icon = Icon.createWithResource(this@ShortcutTileService, R.mipmap.ic_launcher)
            state = Tile.STATE_ACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, TilePickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
