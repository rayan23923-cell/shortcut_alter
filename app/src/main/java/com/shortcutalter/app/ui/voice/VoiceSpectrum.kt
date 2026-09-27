package com.shortcutalter.app.ui.voice

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The look of a [VoiceSpectrum] — an alternative to the screen-edge listening border for
 * showing that the mic hears you. Every style is driven by the same single 0f..1f voice level
 * (the only signal the speech engines expose, see
 * [com.shortcutalter.app.speech.SpeechSession]), so the "spectrum" is really a history /
 * animation built from that one number, not a real FFT. Entry names are stable so the
 * choice can be persisted by [name].
 */
enum class VoiceSpectrumStyle {
    /** Instagram voice-message waveform: rounded bars of past levels scrolling across, IG gradient. */
    INSTAGRAM,

    /** Classic bottom-aligned equalizer with a slowly falling peak-hold dot per bar. */
    BARS,

    /** The equalizer mirrored up/down from the center line, blue to cyan. */
    MIRROR,

    /** Three layered translucent sine waves (Siri-like), amplitude from the smoothed level. */
    WAVE,

    /** Radial bars around a slowly rotating circle, sweep-gradient colored. */
    CIRCLE,

    /** A dot-matrix meter: each column is a past level, lit from the bottom up. */
    DOTS,
}

/**
 * Draws [level] (0f..1f, silence to loud, typically updated 10-30 times a second by the speech
 * engine) as the chosen [style], filling whatever size [modifier] gives it — the caller must
 * size it (e.g. `Modifier.fillMaxWidth().height(56.dp)`), since a Canvas has no intrinsic size.
 *
 * Why a frame loop instead of drawing `level` directly: engines report at an uneven, slow
 * rate and some (Vosk) report one fixed value for the whole session, so drawing the raw
 * number would stutter or freeze. Instead a [VoiceSpectrumEngine] is advanced on every frame: it
 * smooths the level (fast attack, slower release, like a VU meter), samples it into a ring
 * buffer every [SAMPLE_INTERVAL_NANOS] so the scrolling styles have a history to show, and
 * keeps its own clock for the time-based animations. A small per-sample variation and a tiny
 * idle floor keep every style visibly alive even on a constant or silent signal.
 *
 * Each style carries its own palette, chosen to read on both the dark voice overlay
 * (0xFF0F0F1A) and a light Material surface, so no colors are taken from the theme.
 */
@Composable
fun VoiceSpectrum(level: Float, style: VoiceSpectrumStyle, modifier: Modifier = Modifier) {
    val latestLevel by rememberUpdatedState(level)
    val engine = remember { VoiceSpectrumEngine() }
    // Advanced once per frame by the loop below and read inside the Canvas lambda, so each
    // frame invalidates only this Canvas's draw pass — never composition.
    val clockNanos = remember { mutableLongStateOf(0L) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    LaunchedEffect(Unit) {
        var lastFrameNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                // Clamped so a long pause (app backgrounded, frames dropped) doesn't make the
                // history jump or the animations skip ahead in one step.
                val dt = if (lastFrameNanos < 0L) 0L else (frameNanos - lastFrameNanos).coerceIn(0L, MAX_FRAME_STEP_NANOS)
                lastFrameNanos = frameNanos
                val elapsed = clockNanos.longValue + dt
                engine.advance(latestLevel, dt, elapsed)
                clockNanos.longValue = elapsed
            }
        }
    }

    Canvas(modifier) {
        // This read is what subscribes the draw pass to the frame loop; the engine's plain
        // arrays were already advanced for this frame before the clock changed.
        val timeSec = clockNanos.longValue / NANOS_PER_SECOND
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        when (style) {
            VoiceSpectrumStyle.INSTAGRAM -> drawInstagram(engine, rtl)
            VoiceSpectrumStyle.BARS -> drawEqualizer(engine)
            VoiceSpectrumStyle.MIRROR -> drawMirror(engine)
            VoiceSpectrumStyle.WAVE -> drawWaves(engine, timeSec)
            VoiceSpectrumStyle.CIRCLE -> drawCircleSpectrum(engine, timeSec)
            VoiceSpectrumStyle.DOTS -> drawDots(engine, rtl)
        }
    }
}

/**
 * A looping synthetic voice level for previewing [VoiceSpectrum] styles in Settings, where no
 * mic is open. It imitates speech rather than a plain sine so the previews look like they will
 * when the user talks: phrases of 3-8 syllables (short bursts of random loudness shaped by a
 * half-sine envelope) separated by pauses of near-silence. Seeded, so every preview plays the
 * same "sentence".
 *
 * The returned value changes every frame and is read during composition, so the caller
 * recomposes each frame — keep the call inside the small composable that hosts the preview.
 */
@Composable
fun rememberDemoVoiceLevel(): Float {
    val level = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val speech = DemoSpeechScript(Random(DEMO_SEED))
        var lastFrameNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                val dtNanos = if (lastFrameNanos < 0L) 0L else (frameNanos - lastFrameNanos).coerceIn(0L, MAX_FRAME_STEP_NANOS)
                lastFrameNanos = frameNanos
                level.floatValue = speech.advance(dtNanos / NANOS_PER_SECOND_F)
            }
        }
    }
    return level.floatValue
}

/**
 * All per-frame state behind one [VoiceSpectrum], kept in plain arrays/fields (not snapshot
 * state) because it's rewritten every frame and only ever read by the draw pass that the
 * clock state already invalidates — making each value observable would just add overhead.
 * Also owns the reusable [Path]s and the cached [Brush], so a steady frame allocates nothing
 * beyond the small draw-style objects.
 */
private class VoiceSpectrumEngine {
    private val history = FloatArray(HISTORY_SIZE)

    /** Slot the next sample goes into; the newest sample sits just before it. */
    private var head = 0
    private var sampleCounter = 0
    private var sinceSampleNanos = 0L

    /** Loudest [fast] value seen since the last sample, so a burst between samples isn't lost. */
    private var pendingPeak = 0f

    /** Responsive smoothed level (VU-meter like) — feeds the history and the equalizer bars. */
    var fast = 0f
        private set

    /** Lazier smoothed level for the styles that should breathe rather than twitch (WAVE, CIRCLE glow). */
    var soft = 0f
        private set

    val barValues = FloatArray(EQ_BAR_COUNT)
    val barPeaks = FloatArray(EQ_BAR_COUNT)
    private val barHold = FloatArray(EQ_BAR_COUNT)

    // Per-bar wobble parameters from a fixed hash, so the equalizer has a stable "character"
    // (some bars livelier than others) instead of uniform noise.
    private val barSpeedA = FloatArray(EQ_BAR_COUNT) { 1.7f + 2.4f * hash01(it * 4 + 1) }
    private val barSpeedB = FloatArray(EQ_BAR_COUNT) { 3.1f + 3.3f * hash01(it * 4 + 2) }
    private val barPhaseA = FloatArray(EQ_BAR_COUNT) { TWO_PI_F * hash01(it * 4 + 3) }
    private val barPhaseB = FloatArray(EQ_BAR_COUNT) { TWO_PI_F * hash01(it * 4 + 4) }

    /** A gentle bell over the bars, like the mid-range hump of a real speech spectrum. */
    private val barEnvelope = FloatArray(EQ_BAR_COUNT) { 0.62f + 0.38f * sin(PI_F * (it + 0.5f) / EQ_BAR_COUNT) }

    /** Unit direction of each CIRCLE bar, starting at 12 o'clock; rotation is applied to the canvas. */
    val circleCos = FloatArray(CIRCLE_BAR_COUNT) { cos(TWO_PI_F * it / CIRCLE_BAR_COUNT - HALF_PI_F) }
    val circleSin = FloatArray(CIRCLE_BAR_COUNT) { sin(TWO_PI_F * it / CIRCLE_BAR_COUNT - HALF_PI_F) }

    val fillPath = Path()
    val strokePath = Path()
    val brush = SpectrumBrushSlot()

    /** How far (0f..1f) the next sample is from being taken — lets INSTAGRAM scroll smoothly between samples. */
    val scrollFraction: Float
        get() = (sinceSampleNanos.toFloat() / SAMPLE_INTERVAL_NANOS).coerceIn(0f, 1f)

    fun advance(rawLevel: Float, dtNanos: Long, elapsedNanos: Long) {
        val target = if (rawLevel.isNaN()) 0f else rawLevel.coerceIn(0f, 1f)
        val dt = dtNanos / NANOS_PER_SECOND_F
        fast = approach(fast, target, dt, FAST_ATTACK_SEC, FAST_RELEASE_SEC)
        soft = approach(soft, target, dt, SOFT_ATTACK_SEC, SOFT_RELEASE_SEC)
        pendingPeak = max(pendingPeak, fast)

        sinceSampleNanos += dtNanos
        while (sinceSampleNanos >= SAMPLE_INTERVAL_NANOS) {
            sinceSampleNanos -= SAMPLE_INTERVAL_NANOS
            // The per-sample variation is what gives a constant-level engine a waveform with
            // texture instead of a flat block; real speech keeps its shape under it.
            val variation = SAMPLE_VARIATION_FLOOR + (1f - SAMPLE_VARIATION_FLOOR) * hash01(sampleCounter)
            history[head] = pendingPeak * variation
            head = (head + 1) % HISTORY_SIZE
            sampleCounter++
            pendingPeak = fast
        }

        updateBars(dt, elapsedNanos / NANOS_PER_SECOND)
    }

    /** The sample taken [age] samples ago (0 = newest), for 0 <= age < [HISTORY_SIZE]. */
    fun sample(age: Int): Float {
        val index = ((head - 1 - age) % HISTORY_SIZE + HISTORY_SIZE) % HISTORY_SIZE
        return history[index]
    }

    private fun updateBars(dt: Float, timeSec: Double) {
        for (i in 0 until EQ_BAR_COUNT) {
            val wobble = 0.5f + 0.5f * (
                0.6 * sin(timeSec * barSpeedA[i] + barPhaseA[i]) +
                    0.4 * sin(timeSec * barSpeedB[i] + barPhaseB[i])
                ).toFloat()
            val shape = EQ_PROFILE_FLOOR + (1f - EQ_PROFILE_FLOOR) * wobble
            val value = (fast * shape * barEnvelope[i]).coerceIn(0f, 1f)
            barValues[i] = value
            if (value >= barPeaks[i]) {
                barPeaks[i] = value
                barHold[i] = PEAK_HOLD_SEC
            } else if (barHold[i] > 0f) {
                barHold[i] -= dt
            } else {
                barPeaks[i] = max(value, barPeaks[i] - PEAK_FALL_PER_SEC * dt)
            }
        }
    }
}

/** Builds a gradient for the current canvas size; implementations are top-level singletons. */
private fun interface SpectrumBrushFactory {
    fun create(width: Float, height: Float): Brush
}

/**
 * Caches one [Brush] per (factory, size): a gradient brush also caches its native shader for
 * the size it was created at, so rebuilding it every frame would recreate the shader too.
 */
private class SpectrumBrushSlot {
    private var factory: SpectrumBrushFactory? = null
    private var width = -1f
    private var height = -1f
    private var cached: Brush? = null

    fun get(width: Float, height: Float, factory: SpectrumBrushFactory): Brush {
        val current = cached
        if (current != null && factory === this.factory && width == this.width && height == this.height) return current
        val created = factory.create(width, height)
        cached = created
        this.factory = factory
        this.width = width
        this.height = height
        return created
    }
}

/**
 * Instagram voice-message waveform. New samples enter at the layout's end edge (right in LTR,
 * left in RTL — the side text flows toward, like IG's own recorder) and scroll toward the start
 * edge, sliding by a fraction of a bar between samples so the motion is continuous rather than
 * ticking. Bars are centered on the horizontal midline and fade out near the old edge.
 */
private fun DrawScope.drawInstagram(engine: VoiceSpectrumEngine, rtl: Boolean) {
    val w = size.width
    val h = size.height
    val count = (w / 5.dp.toPx()).toInt().coerceIn(MIN_SCROLL_BARS, HISTORY_SIZE - 1)
    val pitch = w / count
    val barW = pitch * 0.58f
    val maxH = h * 0.92f
    val cy = h / 2f
    val fade = pitch * 4f
    val scroll = engine.scrollFraction
    val brush = engine.brush.get(w, h, if (rtl) InstagramRtlBrush else InstagramLtrBrush)
    val corner = CornerRadius(barW / 2f)
    clipRect {
        // One extra bar beyond `count` covers the one sliding out at the old edge.
        for (age in 0..count) {
            val fromEntry = pitch * (age + scroll) - pitch / 2f
            val x = if (rtl) fromEntry else w - fromEntry
            val toExit = w - fromEntry
            val alpha = (toExit / fade).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            val barH = max(barW, withIdleFloor(engine.sample(age)) * maxH)
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x - barW / 2f, cy - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = corner,
                alpha = alpha,
            )
        }
    }
}

/** Bottom-aligned equalizer; a peak dot rides above each bar, holds briefly, then falls. */
private fun DrawScope.drawEqualizer(engine: VoiceSpectrumEngine) {
    val w = size.width
    val h = size.height
    val pitch = w / EQ_BAR_COUNT
    val barW = pitch * 0.62f
    val dotR = min(barW / 2f, 3.dp.toPx())
    val dotGap = dotR * 1.4f
    val usable = (h - dotR * 2f - dotGap).coerceAtLeast(0f)
    val brush = engine.brush.get(w, h, EqualizerBrush)
    val corner = CornerRadius(barW / 2f)
    for (i in 0 until EQ_BAR_COUNT) {
        val x = pitch * (i + 0.5f)
        val barH = max(barW, withIdleFloor(engine.barValues[i]) * usable)
        drawRoundRect(
            brush = brush,
            topLeft = Offset(x - barW / 2f, h - barH),
            size = Size(barW, barH),
            cornerRadius = corner,
        )
        val peakTop = max(barW, withIdleFloor(engine.barPeaks[i]) * usable)
        drawCircle(brush = brush, radius = dotR, center = Offset(x, h - peakTop - dotGap - dotR))
    }
}

/** The equalizer mirrored about the horizontal midline, with a peak dot on each side. */
private fun DrawScope.drawMirror(engine: VoiceSpectrumEngine) {
    val w = size.width
    val h = size.height
    val cy = h / 2f
    val pitch = w / EQ_BAR_COUNT
    val barW = pitch * 0.62f
    val dotR = min(barW / 2f, 2.5.dp.toPx())
    val dotGap = dotR * 1.4f
    val halfUsable = (cy - dotR * 2f - dotGap).coerceAtLeast(0f)
    val brush = engine.brush.get(w, h, MirrorBrush)
    val corner = CornerRadius(barW / 2f)
    for (i in 0 until EQ_BAR_COUNT) {
        val x = pitch * (i + 0.5f)
        val half = max(barW / 2f, withIdleFloor(engine.barValues[i]) * halfUsable)
        drawRoundRect(
            brush = brush,
            topLeft = Offset(x - barW / 2f, cy - half),
            size = Size(barW, half * 2f),
            cornerRadius = corner,
        )
        val peak = max(barW / 2f, withIdleFloor(engine.barPeaks[i]) * halfUsable) + dotGap + dotR
        drawCircle(brush = brush, radius = dotR, center = Offset(x, cy - peak))
        drawCircle(brush = brush, radius = dotR, center = Offset(x, cy + peak))
    }
}

/**
 * Three layered sine waves, each tapered to zero at both ends (so they meet at the edges like
 * Siri's), moving at different speeds and directions and gently "breathing" in amplitude. Each
 * is filled translucently between curve and midline, then stroked, so the overlaps mix.
 */
private fun DrawScope.drawWaves(engine: VoiceSpectrumEngine, timeSec: Double) {
    val w = size.width
    val h = size.height
    val cy = h / 2f
    val amplitude = withIdleFloor(engine.soft) * cy * 0.92f
    val segments = (w / 3.dp.toPx()).toInt().coerceIn(16, 160)
    val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fill = engine.fillPath
    val line = engine.strokePath

    drawLine(
        color = WaveColors[0],
        start = Offset(0f, cy),
        end = Offset(w, cy),
        strokeWidth = 1.dp.toPx(),
        alpha = 0.25f,
    )
    for (k in 0 until WAVE_COUNT) {
        val phase = ((timeSec * WaveSpeeds[k] + k * 2.1) % TWO_PI).toFloat()
        val breathe = 0.8f + 0.2f * sin(timeSec * (1.1 + 0.37 * k) + k).toFloat()
        val waveAmp = amplitude * WaveScales[k] * breathe
        val cycles = WaveCycles[k]
        fill.reset()
        line.reset()
        fill.moveTo(0f, cy)
        for (s in 0..segments) {
            val u = s.toFloat() / segments
            val taper = 4f * u * (1f - u)
            val y = cy + waveAmp * taper * taper * sin(TWO_PI_F * cycles * u + phase)
            val x = w * u
            fill.lineTo(x, y)
            if (s == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        fill.lineTo(w, cy)
        fill.close()
        drawPath(path = fill, color = WaveColors[k], alpha = 0.26f)
        drawPath(path = line, color = WaveColors[k], alpha = 0.9f, style = stroke)
    }
}

/**
 * Radial bars around a ring centered in the canvas. Bar i shows the sample min(i, n - i)
 * samples old, so the newest sample sits at one point and history spreads symmetrically both
 * ways round; the whole figure (gradient included) rotates slowly so it never looks static.
 */
private fun DrawScope.drawCircleSpectrum(engine: VoiceSpectrumEngine, timeSec: Double) {
    val c = center
    val outer = min(size.width, size.height) / 2f
    val inner = outer * 0.46f
    val strokeW = (TWO_PI_F * inner / CIRCLE_BAR_COUNT * 0.5f).coerceIn(1.5.dp.toPx(), 4.dp.toPx())
    val maxLen = (outer - inner - strokeW).coerceAtLeast(0f)
    val brush = engine.brush.get(size.width, size.height, CircleBrush)
    val degrees = ((timeSec * CIRCLE_DEG_PER_SEC) % 360.0).toFloat()
    rotate(degrees = degrees, pivot = c) {
        drawCircle(brush = brush, radius = inner * (0.7f + 0.25f * withIdleFloor(engine.soft)), center = c, alpha = 0.18f)
        drawCircle(brush = brush, radius = (inner - strokeW).coerceAtLeast(0f), center = c, alpha = 0.55f, style = Stroke(width = 1.dp.toPx()))
        for (i in 0 until CIRCLE_BAR_COUNT) {
            val age = if (i <= CIRCLE_BAR_COUNT / 2) i else CIRCLE_BAR_COUNT - i
            val len = max(strokeW * 0.25f, withIdleFloor(engine.sample(age)) * maxLen)
            val dx = engine.circleCos[i]
            val dy = engine.circleSin[i]
            drawLine(
                brush = brush,
                start = Offset(c.x + dx * inner, c.y + dy * inner),
                end = Offset(c.x + dx * (inner + len), c.y + dy * (inner + len)),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Dot-matrix meter. Columns are samples (newest at the layout's end edge, like INSTAGRAM, but
 * stepping column by column as a real LED matrix would); each column lights from the bottom,
 * the topmost lit dot partially for the fractional part so heights change smoothly. Unlit dots
 * stay faintly tinted in their own row color, which reads on dark and light backgrounds alike.
 */
private fun DrawScope.drawDots(engine: VoiceSpectrumEngine, rtl: Boolean) {
    val w = size.width
    val h = size.height
    val pitchTarget = 8.dp.toPx()
    val cols = (w / pitchTarget).toInt().coerceIn(6, HISTORY_SIZE)
    val rows = (h / pitchTarget).toInt().coerceIn(3, 12)
    val pitchX = w / cols
    val pitchY = h / rows
    val radius = min(pitchX, pitchY) * 0.34f
    for (row in 0 until rows) {
        val color = dotColor(row / (rows - 1f))
        val y = h - pitchY * (row + 0.5f)
        for (col in 0 until cols) {
            val fromEntry = pitchX * (col + 0.5f)
            val x = if (rtl) fromEntry else w - fromEntry
            val lit = withIdleFloor(engine.sample(col)) * rows
            val on = (lit - row).coerceIn(0f, 1f)
            val ageFade = 1f - 0.45f * col / cols
            drawCircle(
                color = color,
                radius = radius,
                center = Offset(x, y),
                alpha = (DOT_OFF_ALPHA + (1f - DOT_OFF_ALPHA) * on) * ageFade,
            )
        }
    }
}

/**
 * The fake talker behind [rememberDemoVoiceLevel]: a phrase is a run of syllables, each a
 * half-sine loudness burst, and phrases are separated by quiet pauses.
 */
private class DemoSpeechScript(private val random: Random) {
    private var syllablesLeft = 0
    private var inPause = true
    private var segmentTime = 0f
    private var segmentLength = 0f
    private var peak = 0f

    fun advance(dt: Float): Float {
        segmentTime += dt
        if (segmentTime >= segmentLength) startNextSegment()
        if (inPause) return 0.03f * random.nextFloat()
        val envelope = sin(PI_F * (segmentTime / segmentLength).coerceIn(0f, 1f))
        return (peak * envelope * (0.85f + 0.15f * random.nextFloat())).coerceIn(0f, 1f)
    }

    private fun startNextSegment() {
        segmentTime = 0f
        if (syllablesLeft == 0 && !inPause) {
            // The phrase's last syllable just ended: breathe before the next one.
            inPause = true
            segmentLength = 0.35f + 0.6f * random.nextFloat()
            return
        }
        if (syllablesLeft == 0) syllablesLeft = 3 + random.nextInt(6)
        syllablesLeft--
        inPause = false
        segmentLength = 0.11f + 0.17f * random.nextFloat()
        peak = 0.35f + 0.65f * random.nextFloat()
    }
}

/** Exponential approach toward [target], with a shorter time constant rising than falling. */
private fun approach(current: Float, target: Float, dt: Float, attackSec: Float, releaseSec: Float): Float {
    if (dt <= 0f) return current
    val tau = if (target > current) attackSec else releaseSec
    return current + (target - current) * (1f - exp(-dt / tau))
}

/** Lifts a 0f..1f value onto the idle floor so silence still draws a faint shape. */
private fun withIdleFloor(value: Float): Float = IDLE_FLOOR + (1f - IDLE_FLOOR) * value.coerceIn(0f, 1f)

/** Deterministic integer hash to 0f..1f — stable pseudo-randomness without a Random per frame. */
private fun hash01(n: Int): Float {
    var x = n * 0x27D4EB2D + 0x165667B1
    x = x xor (x ushr 15)
    x *= 0x2C1B3C6D
    x = x xor (x ushr 12)
    x *= 0x297A2D39
    x = x xor (x ushr 15)
    return (x and 0xFFFFFF) / 16_777_215f
}

private fun dotColor(fraction: Float): Color {
    val scaled = fraction.coerceIn(0f, 1f) * (DotColors.size - 1)
    val index = scaled.toInt().coerceAtMost(DotColors.size - 2)
    return lerp(DotColors[index], DotColors[index + 1], scaled - index)
}

// Palettes. Mid-to-deep saturated tones throughout: pastel or near-white stops vanish on a
// light surface, and very dark ones vanish on the 0xFF0F0F1A overlay.

private val InstagramColors = listOf(
    Color(0xFF833AB4), Color(0xFFC13584), Color(0xFFE1306C), Color(0xFFFD1D1D), Color(0xFFF77737), Color(0xFFFCAF45),
)

/** Purple on the old (start) side, orange where new samples enter, in either direction. */
private val InstagramLtrBrush = SpectrumBrushFactory { w, _ -> Brush.horizontalGradient(InstagramColors, startX = 0f, endX = w) }
private val InstagramRtlBrush = SpectrumBrushFactory { w, _ -> Brush.horizontalGradient(InstagramColors, startX = w, endX = 0f) }

/** Top to bottom: coral peaks, amber, green, teal floor — the classic hot-top meter. */
private val EqualizerColors = listOf(Color(0xFFFF3B5C), Color(0xFFFFA000), Color(0xFF34C759), Color(0xFF00B894))
private val EqualizerBrush = SpectrumBrushFactory { _, h -> Brush.verticalGradient(EqualizerColors, startY = 0f, endY = h) }

/** Cyan tips, deep blue at the midline. */
private val MirrorColors = listOf(Color(0xFF00C6FF), Color(0xFF0072FF), Color(0xFF3D5AFE), Color(0xFF0072FF), Color(0xFF00C6FF))
private val MirrorBrush = SpectrumBrushFactory { _, h -> Brush.verticalGradient(MirrorColors, startY = 0f, endY = h) }

/** First and last stops match so the sweep has no seam. */
private val CircleColors = listOf(
    Color(0xFF7C4DFF), Color(0xFFE040FB), Color(0xFFFF4081), Color(0xFFFFAB40), Color(0xFF1DE9B6), Color(0xFF7C4DFF),
)
private val CircleBrush = SpectrumBrushFactory { w, h -> Brush.sweepGradient(CircleColors, center = Offset(w / 2f, h / 2f)) }

private val WaveColors = listOf(Color(0xFFFF4FA3), Color(0xFF06B6D4), Color(0xFF8B5CF6))
private val WaveCycles = floatArrayOf(1.5f, 2.2f, 3.1f)
private val WaveSpeeds = doubleArrayOf(2.4, -3.3, 4.1)
private val WaveScales = floatArrayOf(1f, 0.72f, 0.5f)
private const val WAVE_COUNT = 3

/** Bottom row to top row. */
private val DotColors = listOf(Color(0xFF00C9A7), Color(0xFF3A86FF), Color(0xFF8338EC), Color(0xFFFF006E))
private const val DOT_OFF_ALPHA = 0.14f

private const val HISTORY_SIZE = 48
private const val SAMPLE_INTERVAL_NANOS = 45_000_000L
private const val MAX_FRAME_STEP_NANOS = 100_000_000L
private const val NANOS_PER_SECOND = 1_000_000_000.0
private const val NANOS_PER_SECOND_F = 1_000_000_000f

private const val IDLE_FLOOR = 0.06f
private const val SAMPLE_VARIATION_FLOOR = 0.68f
private const val FAST_ATTACK_SEC = 0.03f
private const val FAST_RELEASE_SEC = 0.14f
private const val SOFT_ATTACK_SEC = 0.08f
private const val SOFT_RELEASE_SEC = 0.35f

private const val MIN_SCROLL_BARS = 8
private const val EQ_BAR_COUNT = 24
private const val EQ_PROFILE_FLOOR = 0.28f
private const val PEAK_HOLD_SEC = 0.35f
private const val PEAK_FALL_PER_SEC = 0.55f

private const val CIRCLE_BAR_COUNT = 40
private const val CIRCLE_DEG_PER_SEC = 18.0

private const val DEMO_SEED = 7

private const val PI_F = 3.1415927f
private const val HALF_PI_F = 1.5707964f
private const val TWO_PI_F = 6.2831855f
private const val TWO_PI = 6.283185307179586
