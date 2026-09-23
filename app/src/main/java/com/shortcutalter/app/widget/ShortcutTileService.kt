package com.shortcutalter.app.widget

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * A single Quick Settings tile that runs one "designated" shortcut (see
 * [TileShortcutStore]/[TileShortcutController]) — unlike the home-screen widget,
 * Android's Quick Settings model is one tile per declared `TileService`, not one per
 * placement, so there is exactly one tile here, running whichever shortcut the user
 * most recently assigned to it from `LibraryScreen`'s overflow menu.
 */
class ShortcutTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val container = (applicationContext as ShortcutAlterApp).container
        val shortcutId = TileShortcutStore(this).get() ?: return
        val shortcut = container.repository.get(shortcutId) ?: return
        CoroutineScope(Dispatchers.Default).launch {
            container.runner.run(shortcut, HeadlessUserInteraction(this@ShortcutTileService), Value.Empty)
        }
    }

    private fun refresh() {
        val container = (applicationContext as ShortcutAlterApp).container
        val shortcutId = TileShortcutStore(this).get()
        val shortcut = shortcutId?.let { container.repository.get(it) }
        qsTile?.apply {
            label = shortcut?.name ?: getString(R.string.app_name)
            icon = Icon.createWithResource(this@ShortcutTileService, R.mipmap.ic_launcher)
            state = if (shortcut != null) Tile.STATE_ACTIVE else Tile.STATE_UNAVAILABLE
            updateTile()
        }
    }
}
