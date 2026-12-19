package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Look of the listening border (see `com.shortcutalter.app.widget.VoiceRunActivity`) —
 * its color style and how thick it gets at full voice volume. User-configurable from
 * Settings rather than fixed, since "how visible should this be" is a matter of taste.
 */
class VoiceBorderStore(context: Context) {
    private val prefs = context.getSharedPreferences("voice_border", Context.MODE_PRIVATE)

    var style: VoiceBorderStyle
        get() = VoiceBorderStyle.entries.find { it.name == prefs.getString(KEY_STYLE, null) } ?: VoiceBorderStyle.THEME
        set(value) {
            prefs.edit().putString(KEY_STYLE, value.name).apply()
        }

    /** Physical centimeters — the ring's thickness at full voice volume never exceeds this. */
    var maxThicknessCm: Float
        get() = prefs.getFloat(KEY_THICKNESS_CM, DEFAULT_THICKNESS_CM)
        set(value) {
            prefs.edit().putFloat(KEY_THICKNESS_CM, value).apply()
        }

    /** A short haptic "signature" when listening starts and when the answer comes. */
    var haptics: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_HAPTICS, value).apply()
        }

    /** The glowing orb at the bottom of the listening screen. */
    var orb: Boolean
        get() = prefs.getBoolean(KEY_ORB, true)
        set(value) {
            prefs.edit().putBoolean(KEY_ORB, value).apply()
        }

    companion object {
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_ORB = "orb"
        const val MIN_THICKNESS_CM = 0.3f
        const val MAX_THICKNESS_CM = 1.5f
        const val DEFAULT_THICKNESS_CM = 1f

        private const val KEY_STYLE = "style"
        private const val KEY_THICKNESS_CM = "thickness_cm"
    }
}

enum class VoiceBorderStyle(val label: String) {
    /** Follows the app theme (and the applied Wamid theme): Wamid's own signature look. */
    THEME("Theme"),
    RAINBOW("Rainbow"),
    PURPLE("Purple"),
    OCEAN("Ocean"),
}
