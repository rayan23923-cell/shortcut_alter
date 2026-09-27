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

    /** G-force [ShakeDetectorService] must see before it counts as a shake — lower is more
     * sensitive. User-configurable since how hard a "shake" needs to be depends heavily on
     * the device (a tablet can't reach the same G-force a phone can, see the service's own
     * doc comment) and how the user actually holds/carries theirs. */
    var thresholdG: Float
        get() = prefs.getFloat(KEY_THRESHOLD, DEFAULT_THRESHOLD_G)
        set(value) {
            prefs.edit().putFloat(KEY_THRESHOLD, value).apply()
        }

    /** Independent of [get]/[set] above — a shake can both wake the robot (mic on, "أنا
     * جاهز") *and* run an assigned shortcut, since they're unrelated actions the user
     * might well want at once. Off by default: this app never starts listening on its
     * own until the user turns it on, same as every other wake trigger here. */
    var wakeRobotEnabled: Boolean
        get() = prefs.getBoolean(KEY_WAKE_ROBOT, false)
        set(value) {
            prefs.edit().putBoolean(KEY_WAKE_ROBOT, value).apply()
        }

    companion object {
        const val MIN_THRESHOLD_G = 1f
        const val MAX_THRESHOLD_G = 3f
        const val DEFAULT_THRESHOLD_G = 1.5f

        private const val KEY = "shortcut_id"
        private const val KEY_THRESHOLD = "threshold_g"
        private const val KEY_WAKE_ROBOT = "wake_robot_enabled"
    }
}
