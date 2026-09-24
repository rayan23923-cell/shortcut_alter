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

    /** How much extra edit-distance [QuickRunMatcher]'s fuzzy step tolerates, on top of its
     * own length-based budget — 0 keeps the built-in budget as-is, higher values forgive
     * more mis-transcription at the cost of more false positives. User-configurable from
     * Settings since "how loose should this be" depends on how well the device's speech
     * recognizer tends to do with the user's voice/accent. */
    var fuzzySensitivity: Int
        get() = prefs.getInt(KEY_FUZZY_SENSITIVITY, DEFAULT_FUZZY_SENSITIVITY)
        set(value) {
            prefs.edit().putInt(KEY_FUZZY_SENSITIVITY, value).apply()
        }

    companion object {
        const val MIN_FUZZY_SENSITIVITY = 0
        const val MAX_FUZZY_SENSITIVITY = 3
        const val DEFAULT_FUZZY_SENSITIVITY = 0

        private const val KEY_ENABLED = "enabled"
        private const val KEY_PENDING = "pending_shortcut_id"
        private const val KEY_FUZZY_SENSITIVITY = "fuzzy_sensitivity"
    }
}
