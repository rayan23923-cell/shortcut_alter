package com.shortcutalter.app.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp

/**
 * The talk button at rest: a bead of the same dark glass as the widgets, lit from above and
 * holding a pool of the [accent]'s light at its foot. Nothing on it moves until it listens.
 */
fun DrawScope.drawGlassOrb(accent: Color) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.minDimension / 2f * 0.66f
    // The light it throws on the page below it.
    val floor = Offset(c.x, c.y + r * 1.04f)
    scale(1f, 0.2f, floor) { drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.34f), Color.Transparent), floor, r), r, floor) }
    drawCircle(Brush.verticalGradient(listOf(Color(0xFF34363E), Color(0xFF0C0D10)), c.y - r, c.y + r), r, c)
    clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }) {
        val pool = Offset(c.x, c.y + r * 0.92f)
        drawCircle(
            Brush.radialGradient(
                0f to lerp(accent, Color.White, 0.45f), 0.3f to accent, 0.62f to accent.copy(alpha = 0.35f), 1f to Color.Transparent,
                center = pool, radius = r * 1.35f,
            ),
            r * 1.35f, pool,
        )
        // The far wall of the bead darkens towards its edge, which is what makes it round.
        drawCircle(Brush.radialGradient(0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f), center = c, radius = r), r, c)
        // The window it reflects.
        drawOval(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.02f)), c.y - r * 0.92f, c.y - r * 0.2f),
            Offset(c.x - r * 0.62f, c.y - r * 0.92f), Size(r * 1.24f, r * 0.74f),
        )
    }
    drawCircle(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.08f), accent.copy(alpha = 0.9f)), c.y - r, c.y + r),
        r, c, style = Stroke(r * 0.022f),
    )
}
