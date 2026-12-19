package com.shortcutalter.app.i18n

import android.content.Context
import com.shortcutalter.app.R
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.trigger.TtsVoiceGender
import com.shortcutalter.app.trigger.VoiceBorderStyle

/** i18n for the handful of small Settings-screen enum labels — separate from
 * [ActionCatalogLocalization] since these live in `:app`'s `trigger` package, not the action
 * catalog, but the same "keep the English literal as the enum's own field, translate only at
 * render time" shape. */
fun VoiceBorderStyle.localizedLabel(context: Context): String = context.getString(
    when (this) {
        VoiceBorderStyle.THEME -> R.string.enum_voice_border_theme
        VoiceBorderStyle.RAINBOW -> R.string.enum_voice_border_rainbow
        VoiceBorderStyle.PURPLE -> R.string.enum_voice_border_purple
        VoiceBorderStyle.OCEAN -> R.string.enum_voice_border_ocean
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
        AppThemeMode.MIDNIGHT -> R.string.enum_theme_midnight
        AppThemeMode.PAPER -> R.string.enum_theme_paper
        AppThemeMode.SAND -> R.string.enum_theme_sand
        AppThemeMode.GRAPHITE -> R.string.enum_theme_graphite
        AppThemeMode.FOREST -> R.string.enum_theme_forest
        AppThemeMode.OCEAN -> R.string.enum_theme_ocean
        AppThemeMode.ROSE -> R.string.enum_theme_rose
    },
)
