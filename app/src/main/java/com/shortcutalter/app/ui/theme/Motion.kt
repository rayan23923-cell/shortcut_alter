package com.shortcutalter.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * The app's few movements, in one place: quick, no bounce, and only as an answer to a touch.
 * Compose drops them all when the phone's "remove animations" setting is on.
 */
object Motion {
    /** Starts fast and settles, so a tap is answered at once. */
    val Out = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** A control giving under the finger. */
    fun <T> press(): FiniteAnimationSpec<T> = tween(120, easing = Out)

    /** Something changing where it stands: a colour, a chosen tab, a turned arrow. */
    fun <T> change(): FiniteAnimationSpec<T> = tween(200, easing = Out)
}

/** Shrinks a touch while pressed. Put it before the shape is clipped, and give the same [source] to the click. */
@Composable
fun Modifier.pressScale(source: InteractionSource, to: Float = 0.97f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) to else 1f, Motion.press(), label = "press")
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}
