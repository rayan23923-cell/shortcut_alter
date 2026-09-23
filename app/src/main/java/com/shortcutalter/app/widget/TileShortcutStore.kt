package com.shortcutalter.app.widget

import android.content.Context

/** The single shortcut currently assigned to the Quick Settings tile — see
 * [ShortcutTileService]'s doc comment for why there's only one, unlike the widget. */
class TileShortcutStore(context: Context) {
    private val prefs = context.getSharedPreferences("tile_shortcut", Context.MODE_PRIVATE)

    fun get(): String? = prefs.getString(KEY, null)

    fun set(shortcutId: String) {
        prefs.edit().putString(KEY, shortcutId).apply()
    }

    private companion object {
        const val KEY = "shortcut_id"
    }
}
