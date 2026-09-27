package com.shortcutalter.app.trigger

import android.content.Context

/**
 * The single shortcut assigned to run when a Bluetooth device connects, and the
 * single one for when it disconnects — same "one slot per event" simplification as
 * [ChargerEventStore], not a structural limitation. Deliberately doesn't distinguish
 * *which* device connected: reading a device's name/address needs `BLUETOOTH_CONNECT`
 * on API 31+, and this trigger has no per-device use case yet to justify that
 * permission — see [BluetoothReceiver]'s doc comment.
 */
class BluetoothEventStore(context: Context) {
    private val prefs = context.getSharedPreferences("bluetooth_events", Context.MODE_PRIVATE)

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
