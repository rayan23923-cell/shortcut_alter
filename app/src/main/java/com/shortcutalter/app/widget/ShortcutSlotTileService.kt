package com.shortcutalter.app.widget

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp

/**
 * One of [QuickTiles.COUNT] fixed Quick Settings tiles, each linked to a single shortcut
 * (see [QuickTiles]). Linked: shows the shortcut's name and icon, a tap runs it through
 * [RunShortcutActivity] (the same headless trampoline a widget uses). Not linked yet: a tap
 * opens [TileSlotActivity] to choose one. A long-press opens [TileSlotActivity] too, via
 * the QS_TILE_PREFERENCES intent, to change it.
 */
abstract class ShortcutSlotTileService(private val slot: Int) : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val shortcut = QuickTiles.shortcutId(this, slot)?.let { (application as ShortcutAlterApp).container.repository.get(it) }
        tile.label = shortcut?.name ?: getString(R.string.quick_tile_slot_label, slot)
        tile.icon = QuickTiles.icon(this, shortcut)
        tile.state = if (shortcut != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (shortcut != null) getString(R.string.app_name) else getString(R.string.quick_tile_unassigned)
        }
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val shortcutId = QuickTiles.shortcutId(this, slot)
        val linked = shortcutId != null && (application as ShortcutAlterApp).container.repository.get(shortcutId) != null
        val intent = if (linked) {
            Intent(this, RunShortcutActivity::class.java).putExtra(RunShortcutActivity.EXTRA_SHORTCUT_ID, shortcutId)
        } else {
            Intent(this, TileSlotActivity::class.java).putExtra(TileSlotActivity.EXTRA_SLOT, slot)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launch = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    PendingIntent.getActivity(this, 100 + slot, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
        // A shortcut can open apps or send messages, so ask for an unlock first on a locked screen.
        if (isLocked) unlockAndRun { launch() } else launch()
    }
}

class ShortcutSlotTile1 : ShortcutSlotTileService(1)
class ShortcutSlotTile2 : ShortcutSlotTileService(2)
class ShortcutSlotTile3 : ShortcutSlotTileService(3)
class ShortcutSlotTile4 : ShortcutSlotTileService(4)
class ShortcutSlotTile5 : ShortcutSlotTileService(5)
class ShortcutSlotTile6 : ShortcutSlotTileService(6)
class ShortcutSlotTile7 : ShortcutSlotTileService(7)
class ShortcutSlotTile8 : ShortcutSlotTileService(8)
