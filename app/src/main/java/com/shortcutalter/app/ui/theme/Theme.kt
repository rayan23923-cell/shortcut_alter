package com.shortcutalter.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.shortcutalter.app.trigger.AppThemeMode

/**
 * UI Redesign Phase أ (docs/UI_REDESIGN_PLAN.md) — a tuned Material3 color scheme matching
 * the reference mockup's purple/blue mood (deep indigo primary, blue secondary for the
 * "press and talk" mic accent), rather than a fully custom design system replacing
 * Material3 — the user chose "same organization as Material3" over a pixel-exact clone.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF5E5CE6),
    secondary = Color(0xFF4A7DFF),
    tertiary = Color(0xFF7A5AF8),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB4B2FF),
    secondary = Color(0xFF9AB6FF),
    tertiary = Color(0xFFC7B6FF),
    background = Color(0xFF0F0F1A),
    surface = Color(0xFF16162A),
)

@Composable
fun ShortcutAlterTheme(mode: AppThemeMode = AppThemeMode.AUTO, content: @Composable () -> Unit) {
    val darkTheme = when (mode) {
        AppThemeMode.AUTO -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
