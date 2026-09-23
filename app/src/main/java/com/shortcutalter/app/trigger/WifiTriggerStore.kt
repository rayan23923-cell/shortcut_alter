package com.shortcutalter.app.trigger

import android.content.Context

/** The single Wi-Fi network (by SSID) and shortcut assigned to run when connecting
 * to it — same "one slot" simplification as the other Phase 3 triggers. */
class WifiTriggerStore(context: Context) {
    private val prefs = context.getSharedPreferences("wifi_trigger", Context.MODE_PRIVATE)

    fun ssid(): String? = prefs.getString(KEY_SSID, null)
    fun shortcutId(): String? = prefs.getString(KEY_SHORTCUT, null)

    fun set(ssid: String, shortcutId: String) {
        prefs.edit().putString(KEY_SSID, ssid).putString(KEY_SHORTCUT, shortcutId).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_SSID).remove(KEY_SHORTCUT).apply()
    }

    private companion object {
        const val KEY_SSID = "ssid"
        const val KEY_SHORTCUT = "shortcut_id"
    }
}
