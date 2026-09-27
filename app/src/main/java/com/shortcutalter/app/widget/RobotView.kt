package com.shortcutalter.app.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The floating button's face: a small robot that idles while it waits for a command —
 * it bobs gently, its antenna light pulses, its eyes scan side to side and blink every
 * few seconds, and three dots on its mouth cycle like "waiting for you". [attentive]
 * (set while the bubble is expanded) turns the dots into a smile and widens the eyes.
 *
 * Three more inputs let it take part in a conversation rather than just sit there:
 * [style] picks one of the [RobotStyle] looks, [level] makes it visibly react to the
 * user's voice while it listens, and [talking] animates its mouth while a reply is shown,
 * so the reply reads as coming *from* the robot rather than from somewhere on screen.
 *
 * Drawn on a [Canvas] rather than an animated drawable so it scales cleanly to any
 * overlay size and needs no assets: every size is derived from the view's own
 * width/height (see [DESIGN_W]), so the same drawing works at 48dp in a picker, 60x68dp
 * in the overlay and 120dp in a preview. Redraws at ~30fps only while it's on screen, so
 * an always-on overlay doesn't burn more battery than it has to, and reuses its
 * [RectF]/[Path] scratch objects so those frames allocate nothing.
 */
class RobotView(context: Context) : View(context) {
    var attentive: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    /** Which look to draw. Every color and every optional part comes from here. */
    var style: RobotStyle = RobotStyle.CLASSIC
        set(value) {
            field = value
            invalidate()
        }

    /**
     * True while the assistant's reply is being shown/spoken: the mouth becomes an open
     * shape that flaps at speech rate. Takes priority over the smile and the waiting dots.
     */
    var talking: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    /**
     * Current voice level, 0 (silence) to 1 (loud), e.g. a normalized mic RMS reading.
     * The antenna glow, chest light and eyes grow with it so the user can see the robot
     * is hearing them. Out-of-range values are clamped and NaN counts as silence; the
     * drawn value is eased toward this each frame, so a jumpy meter doesn't flicker.
     */
    var level: Float = 0f
        set(value) {
            field = if (value.isNaN()) 0f else value.coerceIn(0f, 1f)
            invalidate()
        }

    /**
     * True while the robot is docked at a screen edge with nothing to do: eyes close to a
     * thin line and the scanning/blinking and waiting-dots stop, for a restful "asleep"
     * look. Ignored while [talking] or [attentive] — those already say what the face should
     * be doing. Dimming/shrinking the view itself is the caller's job (e.g. lowering
     * [android.view.View.setAlpha]); this only changes what gets drawn on the face.
     */
    var sleeping: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val headRect = RectF()
    private val screenRect = RectF()
    private val path = Path()
    private val startTime = SystemClock.uptimeMillis()

    /** [level] as currently drawn, eased toward the real value every frame. */
    private var shownLevel = 0f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = style
        val t = (SystemClock.uptimeMillis() - startTime) / 1000f
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        // One "design dp": the robot was laid out on a 60x68 grid, so fixed sizes (strokes,
        // dots, the bob) are given in that grid and scaled to whatever box we actually got.
        val u = min(w / DESIGN_W, h / DESIGN_H)
        shownLevel += (level - shownLevel) * LEVEL_EASE
        val lv = shownLevel
        val bob = sin(t * TWO_PI / BOB_PERIOD_S) * 2.5f * u

        canvas.save()
        canvas.translate(0f, bob)

        // The head box comes first because ears and antennas hang off it. A round head gets
        // a slightly bigger box so its oval still has room for the face screen.
        if (s.headShape == RobotHeadShape.ROUND) {
            headRect.set(w * 0.10f, h * 0.15f, w * 0.90f, h * 0.74f)
        } else {
            headRect.set(w * 0.13f, h * 0.18f, w * 0.87f, h * 0.72f)
        }

        drawBody(canvas, s, w, h, cx, u, t, lv)
        drawAntennas(canvas, s, h, cx, u, t, lv)
        drawEars(canvas, s, h, cx, u)
        drawHead(canvas, s, u)
        drawFace(canvas, s, u, t, lv)

        canvas.restore()

        if (isShown) postInvalidateDelayed(FRAME_MS)
    }

    /** Shoulders peeking out under the head, with a chest light that pulses and brightens with the voice. */
    private fun drawBody(canvas: Canvas, s: RobotStyle, w: Float, h: Float, cx: Float, u: Float, t: Float, lv: Float) {
        rect.set(w * 0.22f, h * 0.70f, w * 0.78f, h * 0.98f)
        val r = min(rect.width(), rect.height()) * 0.42f
        fill.color = s.body
        canvas.drawRoundRect(rect, r, r, fill)
        val chestPulse = 0.5f + 0.5f * sin(t * TWO_PI / 1.6f)
        fill.color = withAlpha(s.accent, 0.45f + 0.55f * max(chestPulse, lv))
        canvas.drawCircle(cx, rect.centerY(), 3f * u * (1f + 0.3f * lv), fill)
    }

    /** Antennas are drawn before the head so their bases tuck in under it on every head shape. */
    private fun drawAntennas(canvas: Canvas, s: RobotStyle, h: Float, cx: Float, u: Float, t: Float, lv: Float) {
        val hw = headRect.width()
        val base = headRect.top + headRect.height() * 0.08f
        stroke.color = s.body
        stroke.strokeWidth = 2f * u
        when (s.antenna) {
            RobotAntenna.SINGLE ->
                drawAntenna(canvas, s.antennaColor, cx, base, cx, h * 0.07f, 3.2f * u, glow(t, 0f), lv)
            RobotAntenna.DOUBLE -> {
                // Out of step with each other, so the pair looks like it's "thinking".
                val tipY = h * 0.09f
                drawAntenna(canvas, s.antennaColor, cx - hw * 0.13f, base, cx - hw * 0.28f, tipY, 2.6f * u, glow(t, 0f), lv)
                drawAntenna(canvas, s.antennaColor, cx + hw * 0.13f, base, cx + hw * 0.28f, tipY, 2.6f * u, glow(t, 0.5f), lv)
            }
            RobotAntenna.NONE -> Unit
        }
    }

    /** One antenna stick with a glowing tip; [stroke] must already be set up for the stick. */
    private fun drawAntenna(
        canvas: Canvas,
        color: Int,
        baseX: Float,
        baseY: Float,
        tipX: Float,
        tipY: Float,
        tipR: Float,
        glow: Float,
        lv: Float,
    ) {
        canvas.drawLine(baseX, baseY, tipX, tipY, stroke)
        // The halo mostly brightens rather than grows with the voice: the tip sits near the
        // top edge, and a halo that grew much would visibly get clipped by the view bounds.
        fill.color = withAlpha(color, 0.25f * glow + 0.35f * lv)
        canvas.drawCircle(tipX, tipY, tipR * HALO_RATIO * (1f + 0.25f * lv), fill)
        fill.color = withAlpha(color, 0.6f + 0.4f * max(glow, lv))
        canvas.drawCircle(tipX, tipY, tipR * (1f + 0.3f * lv), fill)
    }

    /** 0..1 idle pulse of an antenna tip; [phase] (in cycles) offsets one tip from another. */
    private fun glow(t: Float, phase: Float): Float = 0.5f + 0.5f * sin((t / ANTENNA_PERIOD_S + phase) * TWO_PI)

    /**
     * Ears go under the head, with their bases placed well inside the head box, so the
     * head covers the joint whatever its outline (rounded corners or oval) happens to be.
     */
    private fun drawEars(canvas: Canvas, s: RobotStyle, h: Float, cx: Float, u: Float) {
        val hw = headRect.width()
        val hh = headRect.height()
        val top = headRect.top
        val halfW = hw / 2f
        fill.color = s.body
        when (s.ears) {
            RobotEars.BOLTS -> {
                val out = hw * 0.095f
                val r = hw * 0.0675f
                rect.set(headRect.left - out, top + hh * 0.333f, headRect.left + hw * 0.06f, top + hh * 0.704f)
                canvas.drawRoundRect(rect, r, r, fill)
                rect.set(headRect.right - hw * 0.06f, top + hh * 0.333f, headRect.right + out, top + hh * 0.704f)
                canvas.drawRoundRect(rect, r, r, fill)
            }
            RobotEars.CAT -> {
                val tipY = h * 0.05f
                stroke.color = s.body
                stroke.strokeWidth = 2f * u
                for (i in 0..1) {
                    // sgn * (halfW - f * hw) is the point a fraction f in from this side's edge.
                    val sgn = if (i == 0) -1f else 1f
                    triangle(
                        cx + sgn * (halfW - hw * 0.16f), tipY,
                        cx + sgn * (halfW - hw * 0.08f), top + hh * 0.35f,
                        cx + sgn * (halfW - hw * 0.45f), top + hh * 0.25f,
                    )
                    fill.color = s.body
                    canvas.drawPath(path, fill)
                    // Same path stroked with round joins: softens the tips for a friendlier cat.
                    canvas.drawPath(path, stroke)
                    triangle(
                        cx + sgn * (halfW - hw * 0.185f), tipY + hh * 0.12f,
                        cx + sgn * (halfW - hw * 0.14f), top + hh * 0.20f,
                        cx + sgn * (halfW - hw * 0.35f), top + hh * 0.15f,
                    )
                    fill.color = withAlpha(CHEEK, 0.6f)
                    canvas.drawPath(path, fill)
                }
            }
            RobotEars.BEAR -> {
                val r = hw * 0.15f
                val ey = top + hh * 0.07f
                for (i in 0..1) {
                    val sgn = if (i == 0) -1f else 1f
                    val ex = cx + sgn * (halfW - hw * 0.17f)
                    fill.color = s.body
                    canvas.drawCircle(ex, ey, r, fill)
                    fill.color = withAlpha(CHEEK, 0.55f)
                    canvas.drawCircle(ex, ey, r * 0.55f, fill)
                }
            }
            RobotEars.NONE -> Unit
        }
    }

    /** Loads a closed triangle into [path]. */
    private fun triangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        path.reset()
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
        path.lineTo(x3, y3)
        path.close()
    }

    /**
     * The head outline, then the face screen fitted inside it into [screenRect]. Radii are
     * fractions of the boxes they round, not fixed sizes, so the shapes keep their
     * proportions at any view size (and a round head is just a round rect with half-size radii).
     */
    private fun drawHead(canvas: Canvas, s: RobotStyle, u: Float) {
        val hw = headRect.width()
        val hh = headRect.height()
        val minSide = min(hw, hh)
        val rx = when (s.headShape) {
            RobotHeadShape.ROUND -> hw / 2f
            RobotHeadShape.SQUARE -> minSide * 0.12f
            RobotHeadShape.HELMET -> minSide * 0.46f
            RobotHeadShape.ROUNDED -> minSide * 0.38f
        }
        val ry = if (s.headShape == RobotHeadShape.ROUND) hh / 2f else rx

        if (s.headShape == RobotHeadShape.HELMET) {
            // Astronaut glass: a faint, slightly larger bubble around the helmet.
            val gap = 2.8f * u
            rect.set(headRect)
            rect.inset(-gap, -gap)
            fill.color = withAlpha(s.head, 0.14f)
            canvas.drawRoundRect(rect, rx + gap, ry + gap, fill)
            stroke.color = withAlpha(s.head, 0.5f)
            stroke.strokeWidth = 1.4f * u
            canvas.drawRoundRect(rect, rx + gap, ry + gap, stroke)
        }
        fill.color = s.head
        canvas.drawRoundRect(headRect, rx, ry, fill)

        // Insets are tuned per outline so the screen's corners always stay inside the head:
        // an oval needs more room at the corners, a helmet's visor can go wider.
        when (s.headShape) {
            RobotHeadShape.ROUND ->
                screenRect.set(headRect.left + hw * 0.13f, headRect.top + hh * 0.17f, headRect.right - hw * 0.13f, headRect.bottom - hh * 0.16f)
            RobotHeadShape.HELMET ->
                screenRect.set(headRect.left + hw * 0.09f, headRect.top + hh * 0.13f, headRect.right - hw * 0.09f, headRect.bottom - hh * 0.12f)
            RobotHeadShape.ROUNDED, RobotHeadShape.SQUARE ->
                screenRect.set(headRect.left + hw * 0.108f, headRect.top + hh * 0.148f, headRect.right - hw * 0.108f, headRect.bottom - hh * 0.13f)
        }
        val screenFactor = when (s.headShape) {
            RobotHeadShape.ROUND -> 0.45f
            RobotHeadShape.HELMET -> 0.46f
            RobotHeadShape.SQUARE -> 0.14f
            RobotHeadShape.ROUNDED -> 0.38f
        }
        val sr = min(screenRect.width(), screenRect.height()) * screenFactor

        if (s.headShape == RobotHeadShape.SQUARE) {
            // Tin-toy rivets, centered in the margins between the head edge and the screen.
            val mx = screenRect.left - headRect.left
            val myTop = screenRect.top - headRect.top
            val myBottom = headRect.bottom - screenRect.bottom
            val r = minOf(mx, myTop, myBottom) * 0.28f
            fill.color = s.body
            canvas.drawCircle(headRect.left + mx / 2f, headRect.top + myTop / 2f, r, fill)
            canvas.drawCircle(headRect.right - mx / 2f, headRect.top + myTop / 2f, r, fill)
            canvas.drawCircle(headRect.left + mx / 2f, headRect.bottom - myBottom / 2f, r, fill)
            canvas.drawCircle(headRect.right - mx / 2f, headRect.bottom - myBottom / 2f, r, fill)
        }

        fill.color = s.screen
        canvas.drawRoundRect(screenRect, sr, sr, fill)
    }

    /** Cheeks, eyes and mouth on [screenRect]; everything is a fraction of the screen. */
    private fun drawFace(canvas: Canvas, s: RobotStyle, u: Float, t: Float, lv: Float) {
        val sw = screenRect.width()
        val sh = screenRect.height()
        val scx = screenRect.centerX()

        // Cheeks go first so a wide-open eye can overlap them rather than the other way round.
        if (s.cheeks) {
            fill.color = withAlpha(CHEEK, 0.5f)
            val cy = screenRect.top + sh * 0.68f
            for (i in 0..1) {
                val ccx = if (i == 0) screenRect.left + sw * 0.17f else screenRect.right - sw * 0.17f
                rect.set(ccx - sw * 0.085f, cy - sh * 0.055f, ccx + sw * 0.085f, cy + sh * 0.055f)
                canvas.drawOval(rect, fill)
            }
        }

        // Eyes: scan left/right slowly, blink every few seconds, look straight at the user
        // while attentive or talking, open a little wider the louder the user speaks, and
        // close to a thin line while sleeping (which also cancels the scan and the blink).
        val asleep = sleeping && !attentive && !talking
        val look = if (attentive || talking || asleep) 0f else sin(t * TWO_PI / SCAN_PERIOD_S) * sw * 0.08f
        val blinkPhase = t % BLINK_EVERY_S
        val openness = if (asleep) {
            SLEEP_EYE_OPENNESS
        } else {
            when {
                blinkPhase < BLINK_S / 2 -> 1f - blinkPhase / (BLINK_S / 2)
                blinkPhase < BLINK_S -> (blinkPhase - BLINK_S / 2) / (BLINK_S / 2)
                else -> 1f
            }.coerceIn(0.08f, 1f)
        }
        val eyeY = screenRect.top + sh * 0.40f
        val eyeW = sw * (if (attentive) 0.20f else 0.17f) * (1f + 0.12f * lv)
        val eyeH = sh * (if (attentive) 0.40f else 0.34f) * (1f + 0.18f * lv) * openness
        fill.color = s.eye
        for (i in 0..1) {
            val ex = screenRect.left + sw * (if (i == 0) 0.30f else 0.70f)
            rect.set(ex + look - eyeW / 2, eyeY - eyeH / 2, ex + look + eyeW / 2, eyeY + eyeH / 2)
            canvas.drawRoundRect(rect, eyeW / 2, eyeW / 2, fill)
        }

        // Mouth: flapping while talking, a smile once it's listening, otherwise "waiting" dots.
        val mouthY = screenRect.top + sh * 0.78f
        when {
            talking -> {
                // Summed sines at unrelated rates (dominant ~6Hz, a typical syllable rate) so
                // the flapping never settles into an obviously mechanical loop.
                val open = (
                    0.55f +
                        0.30f * sin(t * TWO_PI * 6.3f) +
                        0.20f * sin(t * TWO_PI * 4.1f + 1.7f) +
                        0.10f * sin(t * TWO_PI * 9.7f + 0.6f)
                    ).coerceIn(0.12f, 1f)
                // Narrows a little as it opens, like a real mouth going from "ee" to "oh".
                val mw = sw * (0.30f - 0.08f * open)
                val mh = sh * (0.05f + 0.17f * open)
                val my = screenRect.top + sh * 0.79f
                rect.set(scx - mw / 2, my - mh / 2, scx + mw / 2, my + mh / 2)
                val r = min(mw, mh) / 2f
                fill.color = s.eye
                canvas.drawRoundRect(rect, r, r, fill)
            }
            attentive -> {
                stroke.color = s.eye
                stroke.strokeWidth = 2f * u
                rect.set(scx - sw * 0.18f, mouthY - sh * 0.22f, scx + sw * 0.18f, mouthY + sh * 0.06f)
                canvas.drawArc(rect, 20f, 140f, false, stroke)
            }
            asleep -> {
                // A short flat line: a resting mouth, neither smiling nor waiting.
                stroke.color = withAlpha(s.eye, 0.7f)
                stroke.strokeWidth = 2f * u
                canvas.drawLine(scx - sw * 0.09f, mouthY, scx + sw * 0.09f, mouthY, stroke)
            }
            else -> {
                val step = sw * 0.13f
                for (i in 0..2) {
                    val phase = ((t / DOTS_PERIOD_S) * 3f - i).mod(3f)
                    val lit = if (phase < 1f) 1f - phase else 0f
                    fill.color = withAlpha(s.eye, 0.3f + 0.7f * lit)
                    canvas.drawCircle(scx + (i - 1) * step, mouthY - lit * 1.5f * u, 1.8f * u, fill)
                }
            }
        }

        if (s.headShape == RobotHeadShape.HELMET) {
            // A reflection on the visor glass, drawn last because it sits on top of the face.
            rect.set(screenRect)
            rect.inset(sw * 0.08f, sh * 0.10f)
            stroke.color = withAlpha(GLINT, 0.35f)
            stroke.strokeWidth = 1.5f * u
            canvas.drawArc(rect, 195f, 45f, false, stroke)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) invalidate()
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24)

    private companion object {
        /** The 60x68 grid the robot was designed on; see the `u` unit in [onDraw]. */
        const val DESIGN_W = 60f
        const val DESIGN_H = 68f

        /** Soft blush for cheeks and inner ears; shared by every style so it always reads as "cute". */
        const val CHEEK = 0xFFFF7A9C.toInt()
        const val GLINT = 0xFFFFFFFF.toInt()
        const val TWO_PI = 6.2831855f

        /** Halo radius relative to the antenna tip it surrounds. */
        const val HALO_RATIO = 1.875f

        /** Fraction of the gap to the target [level] closed per frame (~30fps). */
        const val LEVEL_EASE = 0.35f
        const val BOB_PERIOD_S = 2.4f
        const val SCAN_PERIOD_S = 4f
        const val ANTENNA_PERIOD_S = 1.2f
        const val BLINK_EVERY_S = 3.5f
        const val BLINK_S = 0.18f
        const val DOTS_PERIOD_S = 1.2f
        // A thin line rather than fully 0, so the eye shape still reads as an eye, not a gap.
        const val SLEEP_EYE_OPENNESS = 0.10f
        const val FRAME_MS = 33L
    }
}
