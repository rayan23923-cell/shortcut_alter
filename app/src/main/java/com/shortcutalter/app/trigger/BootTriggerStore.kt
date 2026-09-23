package com.shortcutalter.app.trigger

import android.content.Context

/** The single shortcut assigned to run when the device finishes booting — same
 * "one slot" simplification as the Quick Settings tile and charger events. */
class BootTriggerStore(context: Context) {
    private val prefs = context.getSharedPreferences("boot_trigger", Context.MODE_PRIVATE)

    fun get(): String? = prefs.getString(KEY, null)

    fun set(shortcutId: String) {
        prefs.edit().putString(KEY, shortcutId).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val KEY = "shortcut_id"
    }
}
