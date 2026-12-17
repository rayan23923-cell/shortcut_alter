package com.shortcutalter.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.trigger.AppThemeMode

/**
 * Glass redesign (docs/GLASS_DESIGN.md). Material3 stays the component library, but the
 * colour scheme is tuned so stock components read as glass over [GlassBackdrop]:
 *
 * - `background`/`surface` are fully transparent, so every Scaffold, TopAppBar and ListItem
 *   lets the aurora show through instead of painting an opaque sheet over it.
 * - `surfaceContainerHighest` (the default fill of `Card`, filled text fields and switch
 *   tracks) is translucent white — so the app's existing Cards become glass panes without
 *   touching each screen.
 * - The lower `surfaceContainer*` roles stay opaque: dialogs, menus and bottom sheets sit
 *   in their own windows above everything, and text over a see-through dialog would be
 *   unreadable.
 */
private val DarkColors = darkColorScheme(
    primary = DarkGlass.accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A2F8F),
    onPrimaryContainer = Color(0xFFE6E0FF),
    secondary = DarkGlass.accentSecondary,
    onSecondary = Color(0xFF00213A),
    tertiary = Color(0xFFFF7AB8),
    background = Color.Transparent,
    onBackground = Color(0xFFF2F1FA),
    surface = Color.Transparent,
    onSurface = Color(0xFFF2F1FA),
    onSurfaceVariant = Color(0xFFB9B7D0),
    surfaceVariant = Color.White.copy(alpha = 0.10f),
    surfaceContainerLowest = Color(0xFF0B0B1E),
    surfaceContainerLow = Color(0xFF141330),
    surfaceContainer = Color(0xFF19183A),
    surfaceContainerHigh = Color(0xFF201F45),
    surfaceContainerHighest = Color.White.copy(alpha = 0.10f),
    outline = Color.White.copy(alpha = 0.28f),
    outlineVariant = Color.White.copy(alpha = 0.14f),
)

private val LightColors = lightColorScheme(
    primary = LightGlass.accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3DEFF),
    onPrimaryContainer = Color(0xFF1B1050),
    secondary = LightGlass.accentSecondary,
    tertiary = Color(0xFFD9468B),
    background = Color.Transparent,
    onBackground = Color(0xFF16142B),
    surface = Color.Transparent,
    onSurface = Color(0xFF16142B),
    onSurfaceVariant = Color(0xFF55536E),
    surfaceVariant = Color.White.copy(alpha = 0.55f),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F6FF),
    surfaceContainer = Color(0xFFF3F0FF),
    surfaceContainerHigh = Color(0xFFEDE9FF),
    surfaceContainerHighest = Color.White.copy(alpha = 0.60f),
    outline = Color(0xFF16142B).copy(alpha = 0.22f),
    outlineVariant = Color(0xFF16142B).copy(alpha = 0.10f),
)

/** Neutral greys for [AppThemeMode.MIDNIGHT]; same transparency rules as [DarkColors]. */
private val MidnightColors = darkColorScheme(
    primary = MidnightGlass.accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1C2B40),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFFB0B0B5),
    onSecondary = Color(0xFF151515),
    tertiary = Color(0xFF8E8E93),
    background = Color.Transparent,
    onBackground = Color(0xFFEDEDED),
    surface = Color.Transparent,
    onSurface = Color(0xFFEDEDED),
    onSurfaceVariant = Color(0xFF9A9A9F),
    surfaceVariant = Color.White.copy(alpha = 0.06f),
    surfaceContainerLowest = Color(0xFF0A0A0A),
    surfaceContainerLow = Color(0xFF141414),
    surfaceContainer = Color(0xFF1A1A1A),
    surfaceContainerHigh = Color(0xFF1F1F1F),
    surfaceContainerHighest = Color.White.copy(alpha = 0.06f),
    outline = Color.White.copy(alpha = 0.20f),
    outlineVariant = Color.White.copy(alpha = 0.10f),
)

private val GlassShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * @param backdrop draw the aurora [GlassBackdrop] behind [content]. On by default since
 * every full-screen activity wants it; translucent/dialog-style activities pass false.
 */
@Composable
fun ShortcutAlterTheme(
    mode: AppThemeMode = AppThemeMode.AUTO,
    backdrop: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val (glass, colors) = when (mode) {
        AppThemeMode.AUTO -> if (systemDark) DarkGlass to DarkColors else LightGlass to LightColors
        AppThemeMode.LIGHT -> LightGlass to LightColors
        AppThemeMode.DARK -> DarkGlass to DarkColors
        AppThemeMode.MIDNIGHT -> MidnightGlass to MidnightColors
    }
    CompositionLocalProvider(LocalGlass provides glass) {
        MaterialTheme(
            colorScheme = colors,
            shapes = GlassShapes,
            typography = WamidTypography,
        ) {
            if (backdrop) GlassBackdrop { content() } else content()
        }
    }
}
