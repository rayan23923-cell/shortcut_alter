package com.shortcutalter.app.ui.theme

import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

private val GlassShapes = Shapes(
    extraSmall = SmoothCornerShape(10.dp),
    small = SmoothCornerShape(14.dp),
    medium = SmoothCornerShape(20.dp),
    large = SmoothCornerShape(24.dp),
    extraLarge = SmoothCornerShape(32.dp),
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
    val (glass, scheme) = paletteFor(mode, isSystemInDarkTheme())
    val colors = scheme ?: if (glass.isDark) DarkColors else LightColors
    val context = LocalContext.current
    if (backdrop) SystemBars(glass.isDark)
    val iconScale = remember(context) { UiScale.appliedTo(context).iconFactor }
    CompositionLocalProvider(LocalGlass provides glass, LocalIconScale provides iconScale) {
        MaterialTheme(
            colorScheme = colors,
            shapes = GlassShapes,
            typography = androidx.compose.runtime.remember(AppFonts.currentKey) { typographyFor(AppFonts.family(AppFonts.currentKey)) },
        ) {
            // Text without a Surface around it would otherwise be black, unreadable on a dark backdrop.
            if (backdrop) CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides colors.onSurface) {
                GlassBackdrop { content() }
            } else content()
        }
    }
}

/** Clear system bars whose icons follow the app's own light or dark theme, not only the phone's. */
@Composable
private fun SystemBars(dark: Boolean) {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(context, dark) {
        val activity = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<androidx.activity.ComponentActivity>().firstOrNull() ?: return@LaunchedEffect
        val clear = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
