package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Whether the always-available "type or say a shortcut's name" notification (see
 * `QuickRunNotification`) is turned on, and the one shortcut queued to run as soon as
 * the device unlocks (see [UnlockPendingRunReceiver]) — set only when a match arrived
 * while the screen was locked, since running an arbitrary shortcut sight-unseen from a
 * locked screen is the one thing this feature must never do.
 */
class QuickRunStore(context: Context) {
    private val prefs = context.getSharedPreferences("quick_run", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        }

    fun pendingShortcutId(): String? = prefs.getString(KEY_PENDING, null)

    fun setPending(shortcutId: String) {
        prefs.edit().putString(KEY_PENDING, shortcutId).apply()
    }

    fun clearPending() {
        prefs.edit().remove(KEY_PENDING).apply()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_PENDING = "pending_shortcut_id"
    }
}
