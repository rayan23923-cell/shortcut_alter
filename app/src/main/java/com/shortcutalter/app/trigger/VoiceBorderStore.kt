package com.shortcutalter.app.trigger

import android.content.Context
import com.shortcutalter.app.ui.voice.VoiceSpectrumStyle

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

    /** Whether listening is shown as the screen-edge frame or as a voice spectrum. */
    var indicator: ListeningIndicator
        get() = ListeningIndicator.entries.find { it.name == prefs.getString(KEY_INDICATOR, null) } ?: ListeningIndicator.FRAME
        set(value) {
            prefs.edit().putString(KEY_INDICATOR, value.name).apply()
        }

    /** Which spectrum is drawn when [indicator] is [ListeningIndicator.SPECTRUM] — also used
     * by the "Create with AI" mic's level display. */
    var spectrumStyle: VoiceSpectrumStyle
        get() = VoiceSpectrumStyle.entries.find { it.name == prefs.getString(KEY_SPECTRUM_STYLE, null) } ?: VoiceSpectrumStyle.INSTAGRAM
        set(value) {
            prefs.edit().putString(KEY_SPECTRUM_STYLE, value.name).apply()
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
        private const val KEY_INDICATOR = "indicator"
        private const val KEY_SPECTRUM_STYLE = "spectrum_style"
        private const val KEY_THICKNESS_CM = "thickness_cm"
    }
}

/** How the voice screen shows that it's listening: [FRAME] is the colored ring around the
 * screen edge ([VoiceBorderStyle]), [SPECTRUM] a voice-print visual ([VoiceSpectrumStyle]). */
enum class ListeningIndicator { FRAME, SPECTRUM }

enum class VoiceBorderStyle(val label: String) {
    RAINBOW("Rainbow"),
    PURPLE("Purple"),
    OCEAN("Ocean"),
}
