package com.shortcutalter.app.ui.theme

import androidx.compose.ui.semantics.Role
import androidx.compose.material3.ripple
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The "frosted glass" design language: every surface is a translucent pane floating over
 * a still, soft backdrop ([GlassBackdrop]) with an even hairline edge ([glassBorder])
 * instead of a solid card colour. Panes are flat: no gradients or highlights competing
 * with what is written on them.
 *
 * Real backdrop blur (RenderEffect) only exists on API 31+ and costs a full extra render
 * pass per pane, so the frosted look here comes from the backdrop itself already being
 * soft (large radial gradients, no hard edges) plus a translucent fill — it looks the same
 * on every API level from minSdk 26 up and never stutters while scrolling.
 */
@Immutable
data class GlassColors(
    val isDark: Boolean,
    /** Backdrop base gradient (top → bottom). */
    val baseTop: Color,
    val baseBottom: Color,
    /** The aurora orbs drifting behind the glass. */
    val orbs: List<Color>,
    /** Pane fill, top → bottom (top slightly brighter: light falls from above). */
    val fillTop: Color,
    val fillBottom: Color,
    /** Hairline around a pane. */
    val edge: Color,
    /** Main accent for selected states, progress and primary buttons. */
    val accent: Color,
    val accentSecondary: Color,
)

val DarkGlass = GlassColors(
    isDark = true,
    baseTop = Color(0xFF0B0B1E),
    baseBottom = Color(0xFF05050F),
    orbs = listOf(Color(0xFF6C4BFF), Color(0xFF2E8BFF), Color(0xFFFF4FA3), Color(0xFF19C3B4)),
    fillTop = Color.White.copy(alpha = 0.10f),
    fillBottom = Color.White.copy(alpha = 0.09f),
    edge = Color.White.copy(alpha = 0.08f),
    accent = Color(0xFF8F7BFF),
    accentSecondary = Color(0xFF45B5FF),
)

val LightGlass = GlassColors(
    isDark = false,
    baseTop = Color(0xFFEEF0FF),
    baseBottom = Color(0xFFF7F3FF),
    orbs = listOf(Color(0xFFA99BFF), Color(0xFF8CC8FF), Color(0xFFFFB3D9), Color(0xFF9BE8DD)),
    fillTop = Color.White.copy(alpha = 0.80f),
    fillBottom = Color.White.copy(alpha = 0.76f),
    edge = Color.Black.copy(alpha = 0.05f),
    accent = Color(0xFF5B45F0),
    accentSecondary = Color(0xFF1E88E5),
)

/** "Midnight": the app's signature look. Black, with charcoal cards lit from above and one
 * lime, the same as the drawn widgets' own, for whatever is on or selected. */
val MidnightGlass = GlassColors(
    isDark = true,
    baseTop = Color.Black,
    baseBottom = Color.Black,
    orbs = listOf(Color.Black, Color.Black),
    fillTop = Color(0xFF1B1C22),
    fillBottom = Color(0xFF111215),
    edge = Color.White.copy(alpha = 0.06f),
    accent = Color(0xFFC6FF00),
    accentSecondary = Color(0xFFDCFF5C),
)

val LocalGlass = staticCompositionLocalOf { DarkGlass }

/** Corners get smaller with what they hold: a page-wide pane, a card among others, a choice inside a pane. */
object GlassDefaults {
    val CornerRadius: Dp = 28.dp
    val CardShape: Shape = SmoothCornerShape(22.dp)
    val TileShape: Shape = SmoothCornerShape(16.dp)
    val Shape: Shape = SmoothCornerShape(CornerRadius)
    val PillShape: Shape = RoundedCornerShape(50)
}

/** Translucent pane fill: a soft top-lit vertical gradient. */
fun Modifier.glassFill(colors: GlassColors, shape: Shape): Modifier =
    clip(shape).background(Brush.verticalGradient(listOf(colors.fillTop, colors.fillBottom)), shape)

/** An even hairline around a pane, just enough to tell it from the backdrop. */
fun Modifier.glassBorder(colors: GlassColors, shape: Shape, width: Dp = 0.8.dp): Modifier =
    border(BorderStroke(width, colors.edge), shape)

/** One complete glass pane: fill + edge (+ optional tap). */
@Composable
fun Modifier.glass(shape: Shape = GlassDefaults.Shape, onClick: (() -> Unit)? = null): Modifier {
    val colors = LocalGlass.current
    if (onClick == null) return glassFill(colors, shape).glassBorder(colors, shape)
    val source = remember { MutableInteractionSource() }
    return pressScale(source)
        .glassFill(colors, shape)
        .glassBorder(colors, shape)
        .clickable(source, ripple(), role = Role.Button, onClick = onClick)
}

/** Convenience container: a glass pane laid out as a [Box]. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = GlassDefaults.Shape,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.glass(shape, onClick), content = content)
}

/**
 * The backdrop behind every screen: the theme's base colour with two large, soft pools of
 * its own light. It doesn't move, so an open screen draws nothing while nobody touches it.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val colors = LocalGlass.current
    Box(
        modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(listOf(colors.baseTop, colors.baseBottom)))
            val r = size.maxDimension * 0.6f
            val alpha = if (colors.isDark) 0.28f else 0.45f
            listOf(Offset(size.width * 0.1f, 0f), Offset(size.width, size.height * 0.9f)).forEachIndexed { i, center ->
                val color = colors.orbs[i % colors.orbs.size]
                drawRect(Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), center, r))
            }
        },
        content = content,
    )
}

/** Gradient used for primary accents (hero mic, play buttons, progress). */
@Composable
fun glassAccentBrush(): Brush {
    val c = LocalGlass.current
    return Brush.linearGradient(listOf(c.accent, c.accentSecondary))
}

/** The glass edge as a [BorderStroke], for Material components that take a `border`
 * parameter (Card, OutlinedButton...) — lets existing screens adopt the glass edge
 * without restructuring their layouts. */
@Composable
fun glassBorderStroke(width: Dp = 0.8.dp): BorderStroke = BorderStroke(width, LocalGlass.current.edge)
