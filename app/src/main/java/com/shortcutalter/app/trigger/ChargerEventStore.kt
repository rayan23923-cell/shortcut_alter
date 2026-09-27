package com.shortcutalter.app.trigger

import android.content.Context

/**
 * The single shortcut assigned to run when charging starts, and the single one for
 * when it stops — same "one slot per event" simplification as the Quick Settings
 * tile, not a structural limitation; a list-based "multiple shortcuts per event" UI
 * is easy to add later if that's ever actually asked for.
 */
class ChargerEventStore(context: Context) {
    private val prefs = context.getSharedPreferences("charger_events", Context.MODE_PRIVATE)

    fun connectedShortcutId(): String? = prefs.getString(KEY_CONNECTED, null)
    fun disconnectedShortcutId(): String? = prefs.getString(KEY_DISCONNECTED, null)

    fun setConnected(shortcutId: String) {
        prefs.edit().putString(KEY_CONNECTED, shortcutId).apply()
    }

    fun setDisconnected(shortcutId: String) {
        prefs.edit().putString(KEY_DISCONNECTED, shortcutId).apply()
    }

    fun clearConnected() {
        prefs.edit().remove(KEY_CONNECTED).apply()
    }

    fun clearDisconnected() {
        prefs.edit().remove(KEY_DISCONNECTED).apply()
    }

    private companion object {
        const val KEY_CONNECTED = "connected_shortcut_id"
        const val KEY_DISCONNECTED = "disconnected_shortcut_id"
    }
}
