package com.shortcutalter.app.widget

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService

/** Assigns a shortcut to the Quick Settings tile and nudges Android to redraw it
 * immediately, rather than waiting for the next time the tile happens to refresh. */
class TileShortcutController(private val context: Context) {
    private val store = TileShortcutStore(context)

    fun current(): String? = store.get()

    fun assign(shortcutId: String) {
        store.set(shortcutId)
        TileService.requestListeningState(context, ComponentName(context, ShortcutTileService::class.java))
    }
}
