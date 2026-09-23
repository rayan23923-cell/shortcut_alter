package com.shortcutalter.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme

private val LightColors = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF5E5CE6))
private val DarkColors = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFB4B2FF))

@Composable
fun ShortcutAlterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}
