package com.shortcutalter.app.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.sin

/**
 * The floating button's face: a small robot that idles while it waits for a command —
 * it bobs gently, its antenna light pulses, its eyes scan side to side and blink every
 * few seconds, and three dots on its mouth cycle like "waiting for you". [attentive]
 * (set while the bubble is expanded) turns the dots into a smile and widens the eyes.
 *
 * Drawn on a [Canvas] rather than an animated drawable so it scales cleanly to any
 * overlay size and needs no assets. Redraws at ~30fps only while it's on screen, so an
 * always-on overlay doesn't burn more battery than it has to.
 */
class RobotView(context: Context) : View(context) {
    var attentive: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private val startTime = SystemClock.uptimeMillis()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val t = (SystemClock.uptimeMillis() - startTime) / 1000f
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val bob = sin(t * 2f * PI.toFloat() / BOB_PERIOD_S) * dp(2.5f)

        canvas.save()
        canvas.translate(0f, bob)

        // Body: shoulders peeking out under the head, with a pulsing chest light.
        val bodyTop = h * 0.70f
        rect.set(w * 0.22f, bodyTop, w * 0.78f, h * 0.98f)
        fill.color = BODY
        canvas.drawRoundRect(rect, dp(8f), dp(8f), fill)
        val chestPulse = 0.5f + 0.5f * sin(t * 2f * PI.toFloat() / 1.6f)
        fill.color = withAlpha(ACCENT, 0.45f + 0.55f * chestPulse)
        canvas.drawCircle(cx, (bodyTop + h * 0.98f) / 2f, dp(3f), fill)

        // Antenna with a glowing tip.
        val headTop = h * 0.18f
        stroke.color = BODY
        stroke.strokeWidth = dp(2f)
        canvas.drawLine(cx, headTop, cx, h * 0.07f, stroke)
        val glow = 0.5f + 0.5f * sin(t * 2f * PI.toFloat() / 1.2f)
        fill.color = withAlpha(ANTENNA, 0.25f * glow)
        canvas.drawCircle(cx, h * 0.07f, dp(6f), fill)
        fill.color = withAlpha(ANTENNA, 0.6f + 0.4f * glow)
        canvas.drawCircle(cx, h * 0.07f, dp(3.2f), fill)

        // Ears, then the head over them.
        val headBottom = h * 0.72f
        fill.color = BODY
        rect.set(w * 0.06f, h * 0.36f, w * 0.16f, h * 0.56f)
        canvas.drawRoundRect(rect, dp(3f), dp(3f), fill)
        rect.set(w * 0.84f, h * 0.36f, w * 0.94f, h * 0.56f)
        canvas.drawRoundRect(rect, dp(3f), dp(3f), fill)
        rect.set(w * 0.13f, headTop, w * 0.87f, headBottom)
        fill.color = HEAD
        canvas.drawRoundRect(rect, dp(14f), dp(14f), fill)

        // Face screen.
        rect.set(w * 0.21f, headTop + h * 0.08f, w * 0.79f, headBottom - h * 0.07f)
        fill.color = SCREEN
        canvas.drawRoundRect(rect, dp(10f), dp(10f), fill)
        val screen = RectF(rect)

        // Eyes: scan left/right slowly, blink every few seconds.
        val look = if (attentive) 0f else sin(t * 2f * PI.toFloat() / SCAN_PERIOD_S) * screen.width() * 0.08f
        val blinkPhase = t % BLINK_EVERY_S
        val openness = when {
            blinkPhase < BLINK_S / 2 -> 1f - blinkPhase / (BLINK_S / 2)
            blinkPhase < BLINK_S -> (blinkPhase - BLINK_S / 2) / (BLINK_S / 2)
            else -> 1f
        }.coerceIn(0.08f, 1f)
        val eyeY = screen.top + screen.height() * 0.40f
        val eyeW = screen.width() * (if (attentive) 0.20f else 0.17f)
        val eyeH = screen.height() * (if (attentive) 0.40f else 0.34f) * openness
        fill.color = EYE
        for (ex in floatArrayOf(screen.left + screen.width() * 0.30f, screen.left + screen.width() * 0.70f)) {
            rect.set(ex + look - eyeW / 2, eyeY - eyeH / 2, ex + look + eyeW / 2, eyeY + eyeH / 2)
            canvas.drawRoundRect(rect, eyeW / 2, eyeW / 2, fill)
        }

        // Mouth: "waiting" dots that light up in turn, or a smile once it's listening.
        val mouthY = screen.top + screen.height() * 0.78f
        if (attentive) {
            stroke.color = EYE
            stroke.strokeWidth = dp(2f)
            rect.set(cx - screen.width() * 0.18f, mouthY - screen.height() * 0.22f, cx + screen.width() * 0.18f, mouthY + screen.height() * 0.06f)
            canvas.drawArc(rect, 20f, 140f, false, stroke)
        } else {
            val step = screen.width() * 0.13f
            for (i in 0..2) {
                val phase = ((t / DOTS_PERIOD_S) * 3f - i).mod(3f)
                val lit = if (phase < 1f) 1f - phase else 0f
                fill.color = withAlpha(EYE, 0.3f + 0.7f * lit)
                canvas.drawCircle(cx + (i - 1) * step, mouthY - lit * dp(1.5f), dp(1.8f), fill)
            }
        }
        canvas.restore()

        if (isShown) postInvalidateDelayed(FRAME_MS)
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) invalidate()
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24)

    private companion object {
        const val HEAD = 0xFF5E5CE6.toInt()
        const val BODY = 0xFF4A48C4.toInt()
        const val SCREEN = 0xFF1C1B3A.toInt()
        const val EYE = 0xFF64D2FF.toInt()
        const val ACCENT = 0xFF30D158.toInt()
        const val ANTENNA = 0xFFFF9F0A.toInt()
        const val BOB_PERIOD_S = 2.4f
        const val SCAN_PERIOD_S = 4f
        const val BLINK_EVERY_S = 3.5f
        const val BLINK_S = 0.18f
        const val DOTS_PERIOD_S = 1.2f
        const val FRAME_MS = 33L
    }
}
