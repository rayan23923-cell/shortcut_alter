package com.shortcutalter.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * The "frosted glass" design language: every surface is a translucent pane floating over
 * a slowly drifting aurora backdrop ([GlassBackdrop]), outlined by a thin light-catching
 * edge ([glassBorder]) instead of a solid card colour.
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
    /** Edge highlight, bright top-start fading to near-invisible bottom-end. */
    val edgeBright: Color,
    val edgeDim: Color,
    /** Main accent for selected states, progress and primary buttons. */
    val accent: Color,
    val accentSecondary: Color,
)

val DarkGlass = GlassColors(
    isDark = true,
    baseTop = Color(0xFF0B0B1E),
    baseBottom = Color(0xFF05050F),
    orbs = listOf(Color(0xFF6C4BFF), Color(0xFF2E8BFF), Color(0xFFFF4FA3), Color(0xFF19C3B4)),
    fillTop = Color.White.copy(alpha = 0.14f),
    fillBottom = Color.White.copy(alpha = 0.06f),
    edgeBright = Color.White.copy(alpha = 0.45f),
    edgeDim = Color.White.copy(alpha = 0.06f),
    accent = Color(0xFF8F7BFF),
    accentSecondary = Color(0xFF45B5FF),
)

val LightGlass = GlassColors(
    isDark = false,
    baseTop = Color(0xFFEEF0FF),
    baseBottom = Color(0xFFF7F3FF),
    orbs = listOf(Color(0xFFA99BFF), Color(0xFF8CC8FF), Color(0xFFFFB3D9), Color(0xFF9BE8DD)),
    fillTop = Color.White.copy(alpha = 0.72f),
    fillBottom = Color.White.copy(alpha = 0.48f),
    edgeBright = Color.White.copy(alpha = 0.95f),
    edgeDim = Color.White.copy(alpha = 0.35f),
    accent = Color(0xFF5B45F0),
    accentSecondary = Color(0xFF1E88E5),
)

/** "Midnight": a calm, near-black neutral theme — grey frosted panes with hairline
 * edges, barely-there grey light instead of the colourful aurora, and a single blue
 * accent reserved for selected states. */
val MidnightGlass = GlassColors(
    isDark = true,
    baseTop = Color(0xFF171717),
    baseBottom = Color(0xFF0D0D0D),
    orbs = listOf(Color(0xFF2C2C2E), Color(0xFF1F2733), Color(0xFF262626), Color(0xFF1E2A2E)),
    fillTop = Color.White.copy(alpha = 0.07f),
    fillBottom = Color.White.copy(alpha = 0.035f),
    edgeBright = Color.White.copy(alpha = 0.16f),
    edgeDim = Color.White.copy(alpha = 0.05f),
    accent = Color(0xFF2F8CFF),
    accentSecondary = Color(0xFF3D7BFF),
)

val LocalGlass = staticCompositionLocalOf { DarkGlass }

object GlassDefaults {
    val CornerRadius: Dp = 24.dp
    val Shape: Shape = RoundedCornerShape(CornerRadius)
    val PillShape: Shape = RoundedCornerShape(50)
}

/** Translucent pane fill: a soft top-lit vertical gradient. */
fun Modifier.glassFill(colors: GlassColors, shape: Shape): Modifier =
    clip(shape).background(Brush.verticalGradient(listOf(colors.fillTop, colors.fillBottom)), shape)

/** The light-catching edge: bright where light hits (top-start), fading to nothing. */
fun Modifier.glassBorder(colors: GlassColors, shape: Shape, width: Dp = 1.dp): Modifier =
    border(
        BorderStroke(
            width,
            Brush.linearGradient(
                listOf(colors.edgeBright, colors.edgeDim, colors.edgeDim, colors.edgeBright.copy(alpha = colors.edgeBright.alpha * 0.4f)),
                start = Offset.Zero,
                end = Offset.Infinite,
            ),
        ),
        shape,
    )

/** One complete glass pane: fill + edge (+ optional tap). */
@Composable
fun Modifier.glass(shape: Shape = GlassDefaults.Shape, onClick: (() -> Unit)? = null): Modifier {
    val colors = LocalGlass.current
    return this
        .glassFill(colors, shape)
        .glassBorder(colors, shape)
        .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }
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
 * The aurora backdrop drawn behind every screen: a dark (or pastel) base with four large,
 * soft colour orbs orbiting slowly. One infinite transition drives all of them, so it's a
 * single cheap redraw of the Canvas per frame — no recomposition of the content above it.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val colors = LocalGlass.current
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 40_000, easing = LinearEasing), RepeatMode.Restart),
        label = "auroraPhase",
    )
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(colors.baseTop, colors.baseBottom)))
            val w = size.width
            val h = size.height
            val r = maxOf(w, h) * 0.55f
            // Each orb: an anchor point + an orbit radius + its own phase offset/speed.
            val anchors = listOf(
                Triple(0.15f, 0.12f, 0f),
                Triple(0.90f, 0.30f, 1.7f),
                Triple(0.20f, 0.78f, 3.1f),
                Triple(0.85f, 0.92f, 4.4f),
            )
            val orbAlpha = if (colors.isDark) 0.55f else 0.70f
            anchors.forEachIndexed { i, (ax, ay, offset) ->
                val t = phase * (if (i % 2 == 0) 1f else -1f) + offset
                val center = Offset(w * ax + cos(t) * w * 0.08f, h * ay + sin(t) * h * 0.05f)
                val color = colors.orbs[i % colors.orbs.size]
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(color.copy(alpha = orbAlpha), color.copy(alpha = 0f)),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )
            }
        }
        content()
    }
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
fun glassBorderStroke(width: Dp = 1.dp): BorderStroke {
    val c = LocalGlass.current
    return BorderStroke(
        width,
        Brush.linearGradient(listOf(c.edgeBright, c.edgeDim, c.edgeDim, c.edgeBright.copy(alpha = c.edgeBright.alpha * 0.4f))),
    )
}
