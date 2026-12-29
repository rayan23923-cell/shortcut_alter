package com.shortcutalter.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.shortcutalter.app.trigger.AppThemeMode

/**
 * The calm palettes. Each is one [GlassColors] (backdrop, pane fill, edge, accent) plus
 * the ink colours text sits in; [schemeFor] derives the Material colour scheme from them
 * with the same transparency rules as the original aurora theme (transparent
 * background/surface, translucent surfaceContainerHighest, opaque dialog containers).
 *
 * Every palette uses a single accent and near-neutral light: the backdrop "orbs" are
 * barely tinted versions of the base, not saturated colour.
 */
private fun calm(
    dark: Boolean,
    top: Long,
    bottom: Long,
    glow: List<Long>,
    accent: Long,
    accent2: Long = accent,
) = GlassColors(
    isDark = dark,
    baseTop = Color(top),
    baseBottom = Color(bottom),
    orbs = glow.map { Color(it) },
    fillTop = if (dark) Color.White.copy(alpha = 0.075f) else Color.White.copy(alpha = 0.82f),
    fillBottom = if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.78f),
    edge = if (dark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f),
    accent = Color(accent),
    accentSecondary = Color(accent2),
)

val PaperGlass = calm(false, 0xFFF6F4EF, 0xFFEFECE5, listOf(0xFFE7E2D8, 0xFFE3E6EA, 0xFFEDE6DC, 0xFFE2E7E4), 0xFF2B59C3, 0xFF3A6BD6)
val SandGlass = calm(false, 0xFFF1E8DA, 0xFFE8DCC8, listOf(0xFFE6D3B8, 0xFFEBDCC6, 0xFFDFCDB2, 0xFFE9D9C3), 0xFFB5573A, 0xFFC4673F)
val RoseGlass = calm(false, 0xFFF7EEEE, 0xFFF0E3E4, listOf(0xFFEFDADD, 0xFFF2E4E1, 0xFFE9D7DC, 0xFFF1E1E4), 0xFFA8475E, 0xFFB5566C)
val GraphiteGlass = calm(true, 0xFF1C1D20, 0xFF131416, listOf(0xFF2A2B2F, 0xFF2D2A25, 0xFF26272B, 0xFF2B2924), 0xFFE0A243, 0xFFE8B05A)
val ForestGlass = calm(true, 0xFF101A15, 0xFF0A110D, listOf(0xFF1B2A21, 0xFF16261E, 0xFF1F2E24, 0xFF14231B), 0xFF7FB38A, 0xFF8FC29A)
val OceanGlass = calm(true, 0xFF0D1722, 0xFF081019, listOf(0xFF142334, 0xFF12283A, 0xFF17283A, 0xFF10222F), 0xFF4FB3BF, 0xFF5FC0CB)

private fun schemeFor(g: GlassColors, ink: Color, muted: Color, dialog: Color, onAccent: Color = Color.White): ColorScheme =
    if (g.isDark) {
        darkColorScheme(
            primary = g.accent, onPrimary = onAccent,
            primaryContainer = g.accent.copy(alpha = 0.22f).compositeOn(dialog), onPrimaryContainer = ink,
            secondaryContainer = g.accent.copy(alpha = if (g.isDark) 0.28f else 0.16f).compositeOn(dialog), onSecondaryContainer = ink,
            secondary = muted, onSecondary = dialog, tertiary = g.accentSecondary,
            background = Color.Transparent, onBackground = ink,
            surface = Color.Transparent, onSurface = ink, onSurfaceVariant = muted,
            surfaceVariant = Color.White.copy(alpha = 0.06f),
            surfaceContainerLowest = dialog.darken(0.35f), surfaceContainerLow = dialog.darken(0.15f),
            surfaceContainer = dialog, surfaceContainerHigh = dialog.lighten(0.04f),
            surfaceContainerHighest = Color.White.copy(alpha = 0.07f),
            outline = Color.White.copy(alpha = 0.40f), outlineVariant = Color.White.copy(alpha = 0.10f),
            // The message bar at the bottom, with its undo.
            inverseSurface = dialog.lighten(0.13f), inverseOnSurface = ink, inversePrimary = g.accent,
        )
    } else {
        lightColorScheme(
            primary = g.accent, onPrimary = onAccent,
            primaryContainer = g.accent.copy(alpha = 0.14f).compositeOn(dialog), onPrimaryContainer = ink,
            secondaryContainer = g.accent.copy(alpha = if (g.isDark) 0.28f else 0.16f).compositeOn(dialog), onSecondaryContainer = ink,
            secondary = muted, onSecondary = Color.White, tertiary = g.accentSecondary,
            background = Color.Transparent, onBackground = ink,
            surface = Color.Transparent, onSurface = ink, onSurfaceVariant = muted,
            surfaceVariant = Color.White.copy(alpha = 0.55f),
            surfaceContainerLowest = Color.White, surfaceContainerLow = dialog.lighten(0.5f),
            surfaceContainer = dialog, surfaceContainerHigh = dialog.darken(0.03f),
            surfaceContainerHighest = Color.White.copy(alpha = 0.62f),
            outline = ink.copy(alpha = 0.55f), outlineVariant = ink.copy(alpha = 0.10f),
            inverseSurface = ink, inverseOnSurface = dialog, inversePrimary = Color.White,
        )
    }

private fun Color.compositeOn(bg: Color): Color = Color(
    red = red * alpha + bg.red * (1 - alpha),
    green = green * alpha + bg.green * (1 - alpha),
    blue = blue * alpha + bg.blue * (1 - alpha),
)
private fun Color.lighten(f: Float) = Color(red + (1 - red) * f, green + (1 - green) * f, blue + (1 - blue) * f)
private fun Color.darken(f: Float) = Color(red * (1 - f), green * (1 - f), blue * (1 - f))

private val PaperScheme = schemeFor(PaperGlass, Color(0xFF1C1B19), Color(0xFF6B6760), Color(0xFFFBFAF7))
private val SandScheme = schemeFor(SandGlass, Color(0xFF2A2218), Color(0xFF7A6A55), Color(0xFFF7F0E5))
private val RoseScheme = schemeFor(RoseGlass, Color(0xFF2B1D21), Color(0xFF7D6066), Color(0xFFFBF5F5))
private val MidnightScheme = schemeFor(MidnightGlass, Color(0xFFF5F5F7), Color(0xFF9B9CA3), Color(0xFF17181C), onAccent = Color(0xFF14160A))
private val GraphiteScheme = schemeFor(GraphiteGlass, Color(0xFFECEAE6), Color(0xFFA3A09A), Color(0xFF222326), onAccent = Color(0xFF1C1D20))
private val ForestScheme = schemeFor(ForestGlass, Color(0xFFE6EEE8), Color(0xFF94A89A), Color(0xFF16221B), onAccent = Color(0xFF0E1A13))
private val OceanScheme = schemeFor(OceanGlass, Color(0xFFE4EEF4), Color(0xFF8FA5B4), Color(0xFF132030), onAccent = Color(0xFF07131C))

/** The glass colours for [mode] — also what decides light vs dark system-bar icons. */
fun glassFor(mode: AppThemeMode, systemDark: Boolean): GlassColors = paletteFor(mode, systemDark).first

internal fun paletteFor(mode: AppThemeMode, systemDark: Boolean): Pair<GlassColors, ColorScheme?> = when (mode) {
    AppThemeMode.AUTO -> if (systemDark) MidnightGlass to MidnightScheme else PaperGlass to PaperScheme
    AppThemeMode.PAPER -> PaperGlass to PaperScheme
    AppThemeMode.MIDNIGHT -> MidnightGlass to MidnightScheme
    AppThemeMode.SAND -> SandGlass to SandScheme
    AppThemeMode.GRAPHITE -> GraphiteGlass to GraphiteScheme
    AppThemeMode.FOREST -> ForestGlass to ForestScheme
    AppThemeMode.OCEAN -> OceanGlass to OceanScheme
    AppThemeMode.ROSE -> RoseGlass to RoseScheme
    // The original aurora schemes live in Theme.kt; null tells it to use them.
    AppThemeMode.LIGHT -> LightGlass to null
    AppThemeMode.DARK -> DarkGlass to null
}
