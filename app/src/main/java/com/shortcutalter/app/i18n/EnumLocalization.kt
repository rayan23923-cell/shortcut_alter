package com.shortcutalter.app.i18n

import android.content.Context
import com.shortcutalter.app.R
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.trigger.TtsVoiceGender
import com.shortcutalter.app.trigger.ListeningIndicator
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.ui.voice.VoiceSpectrumStyle
import com.shortcutalter.app.widget.RobotStyle

/** i18n for the handful of small Settings-screen enum labels — separate from
 * [ActionCatalogLocalization] since these live in `:app`'s `trigger` package, not the action
 * catalog, but the same "keep the English literal as the enum's own field, translate only at
 * render time" shape. */
fun VoiceBorderStyle.localizedLabel(context: Context): String = context.getString(
    when (this) {
        VoiceBorderStyle.RAINBOW -> R.string.enum_voice_border_rainbow
        VoiceBorderStyle.PURPLE -> R.string.enum_voice_border_purple
        VoiceBorderStyle.OCEAN -> R.string.enum_voice_border_ocean
    },
)

fun ListeningIndicator.localizedLabel(context: Context): String = context.getString(
    when (this) {
        ListeningIndicator.FRAME -> R.string.enum_listening_indicator_frame
        ListeningIndicator.SPECTRUM -> R.string.enum_listening_indicator_spectrum
    },
)

fun VoiceSpectrumStyle.localizedLabel(context: Context): String = context.getString(
    when (this) {
        VoiceSpectrumStyle.INSTAGRAM -> R.string.enum_spectrum_instagram
        VoiceSpectrumStyle.BARS -> R.string.enum_spectrum_bars
        VoiceSpectrumStyle.MIRROR -> R.string.enum_spectrum_mirror
        VoiceSpectrumStyle.WAVE -> R.string.enum_spectrum_wave
        VoiceSpectrumStyle.CIRCLE -> R.string.enum_spectrum_circle
        VoiceSpectrumStyle.DOTS -> R.string.enum_spectrum_dots
    },
)

fun RobotStyle.localizedLabel(context: Context): String = context.getString(
    when (this) {
        RobotStyle.CLASSIC -> R.string.enum_robot_classic
        RobotStyle.SKY -> R.string.enum_robot_sky
        RobotStyle.MINT -> R.string.enum_robot_mint
        RobotStyle.SUNNY -> R.string.enum_robot_sunny
        RobotStyle.BUBBLEGUM -> R.string.enum_robot_bubblegum
        RobotStyle.PANDA -> R.string.enum_robot_panda
        RobotStyle.KITTY -> R.string.enum_robot_kitty
        RobotStyle.ASTRO -> R.string.enum_robot_astro
        RobotStyle.RETRO -> R.string.enum_robot_retro
        RobotStyle.NEON -> R.string.enum_robot_neon
    },
)

fun TtsVoiceGender.localizedLabel(context: Context): String = context.getString(
    when (this) {
        TtsVoiceGender.DEFAULT -> R.string.enum_tts_gender_default
        TtsVoiceGender.MALE -> R.string.enum_tts_gender_male
        TtsVoiceGender.FEMALE -> R.string.enum_tts_gender_female
    },
)

fun AppThemeMode.localizedLabel(context: Context): String = context.getString(
    when (this) {
        AppThemeMode.AUTO -> R.string.enum_theme_auto
        AppThemeMode.LIGHT -> R.string.enum_theme_light
        AppThemeMode.DARK -> R.string.enum_theme_dark
    },
)
