package com.shortcutalter.app.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * Continuous ("squircle") rounded corners, the soft corner style of macOS/iOS windows and
 * menus: instead of a quarter circle meeting the straight edge abruptly, each corner is a
 * single cubic that starts further along the edge and bends gradually, so the curvature
 * ramps up smoothly. Corner sizes are the visual radius, comparable to RoundedCornerShape.
 *
 * A [CornerBasedShape], so it can be the Material theme's shapes too: menus, dialogs,
 * sheets and chips all get the same corners (sheets copy it with square bottom corners).
 */
class SmoothCornerShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {

    constructor(radius: Dp) : this(CornerSize(radius), CornerSize(radius), CornerSize(radius), CornerSize(radius))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) =
        SmoothCornerShape(topStart, topEnd, bottomEnd, bottomStart)

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        val ltr = layoutDirection == LayoutDirection.Ltr
        val tl = if (ltr) topStart else topEnd
        val tr = if (ltr) topEnd else topStart
        val br = if (ltr) bottomEnd else bottomStart
        val bl = if (ltr) bottomStart else bottomEnd
        val w = size.width
        val h = size.height
        // The curve begins 1.5x the radius from the corner (clamped to half the side),
        // with control points pulled close to the corner: that is what makes it continuous.
        fun span(r: Float) = minOf(r * 1.5f, w / 2f, h / 2f)
        val sTl = span(tl); val sTr = span(tr); val sBr = span(br); val sBl = span(bl)
        val k = 0.18f
        val path = Path().apply {
            moveTo(sTl, 0f)
            lineTo(w - sTr, 0f)
            cubicTo(w - sTr * k, 0f, w, sTr * k, w, sTr)
            lineTo(w, h - sBr)
            cubicTo(w, h - sBr * k, w - sBr * k, h, w - sBr, h)
            lineTo(sBl, h)
            cubicTo(sBl * k, h, 0f, h - sBl * k, 0f, h - sBl)
            lineTo(0f, sTl)
            cubicTo(0f, sTl * k, sTl * k, 0f, sTl, 0f)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is SmoothCornerShape && topStart == other.topStart && topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd && bottomStart == other.bottomStart

    override fun hashCode(): Int = ((topStart.hashCode() * 31 + topEnd.hashCode()) * 31 + bottomEnd.hashCode()) * 31 + bottomStart.hashCode()
}
