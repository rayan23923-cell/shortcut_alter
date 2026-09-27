package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Whether a press of either volume button wakes the robot (see
 * [VolumeWakeAccessibilityService]) — off by default even once the user grants the
 * Accessibility permission itself, so turning that permission on alone never silently
 * starts hijacking the volume buttons; the user still opts into the behavior separately
 * from this app's own Settings.
 */
class VolumeWakeStore(context: Context) {
    private val prefs = context.getSharedPreferences("volume_wake", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        }

    private companion object {
        const val KEY_ENABLED = "enabled"
    }
}
