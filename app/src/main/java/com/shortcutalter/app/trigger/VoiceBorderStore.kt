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
        get() = VoiceBorderStyle.entries.find { it.name == prefs.getString(KEY_STYLE, null) } ?: VoiceBorderStyle.RAINBOW
        set(value) {
            prefs.edit().putString(KEY_STYLE, value.name).apply()
        }

    /** Physical centimeters — the ring's thickness at full voice volume never exceeds this. */
    var maxThicknessCm: Float
        get() = prefs.getFloat(KEY_THICKNESS_CM, DEFAULT_THICKNESS_CM)
        set(value) {
            prefs.edit().putFloat(KEY_THICKNESS_CM, value).apply()
        }

    companion object {
        const val MIN_THICKNESS_CM = 0.3f
        const val MAX_THICKNESS_CM = 1.5f
        const val DEFAULT_THICKNESS_CM = 1f

        private const val KEY_STYLE = "style"
        private const val KEY_THICKNESS_CM = "thickness_cm"
    }
}

enum class VoiceBorderStyle(val label: String) {
    RAINBOW("Rainbow"),
    PURPLE("Purple"),
    OCEAN("Ocean"),
}
