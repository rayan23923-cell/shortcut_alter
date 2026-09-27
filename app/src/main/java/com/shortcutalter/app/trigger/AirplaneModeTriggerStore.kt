package com.shortcutalter.app.trigger

import android.content.Context

/**
 * The single shortcut assigned to run when airplane mode turns on, and the single
 * one for when it turns off — same "one slot per event" shape as
 * [ChargerEventStore]/[BluetoothEventStore].
 */
class AirplaneModeTriggerStore(context: Context) {
    private val prefs = context.getSharedPreferences("airplane_mode_events", Context.MODE_PRIVATE)

    fun onShortcutId(): String? = prefs.getString(KEY_ON, null)
    fun offShortcutId(): String? = prefs.getString(KEY_OFF, null)

    fun setOn(shortcutId: String) {
        prefs.edit().putString(KEY_ON, shortcutId).apply()
    }

    fun setOff(shortcutId: String) {
        prefs.edit().putString(KEY_OFF, shortcutId).apply()
    }

    fun clearOn() {
        prefs.edit().remove(KEY_ON).apply()
    }

    fun clearOff() {
        prefs.edit().remove(KEY_OFF).apply()
    }

    private companion object {
        const val KEY_ON = "on_shortcut_id"
        const val KEY_OFF = "off_shortcut_id"
    }
}
