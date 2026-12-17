package com.shortcutalter.app.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * Continuous ("squircle") rounded corners, the soft corner style of macOS/iOS windows and
 * menus: instead of a quarter circle meeting the straight edge abruptly, each corner is a
 * single cubic that starts further along the edge and bends gradually, so the curvature
 * ramps up smoothly. [radius] is the visual radius, comparable to RoundedCornerShape's.
 */
class SmoothCornerShape(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        // The curve begins 1.5x the radius from the corner (clamped to half the side),
        // with control points pulled close to the corner — that is what makes it "continuous".
        val s = minOf(r * 1.5f, size.width / 2f, size.height / 2f)
        val c = s * 0.18f
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(s, 0f)
            lineTo(w - s, 0f)
            cubicTo(w - c, 0f, w, c, w, s)
            lineTo(w, h - s)
            cubicTo(w, h - c, w - c, h, w - s, h)
            lineTo(s, h)
            cubicTo(c, h, 0f, h - c, 0f, h - s)
            lineTo(0f, s)
            cubicTo(0f, c, c, 0f, s, 0f)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?) = other is SmoothCornerShape && other.radius == radius
    override fun hashCode() = radius.hashCode()
}
