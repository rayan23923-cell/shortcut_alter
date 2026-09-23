package com.shortcutalter.app.trigger

import android.content.Context

/**
 * The single shortcut assigned to run on a physical shake gesture — same "one slot"
 * simplification as the other Phase 3 triggers. Unlike those, there's no system
 * broadcast for "the device was shaken", so [ShakeDetectorService] (a foreground
 * service, since always-on accelerometer listening needs a live process) is what
 * actually watches for it; this store is only what it reads.
 */
class ShakeTriggerStore(context: Context) {
    private val prefs = context.getSharedPreferences("shake_trigger", Context.MODE_PRIVATE)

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
