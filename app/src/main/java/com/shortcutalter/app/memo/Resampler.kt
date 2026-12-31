package com.shortcutalter.app.memo

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Turns sound at [from] Hz into [to] Hz piece by piece: a windowed-sinc filter, so what is too
 * high for [to] is taken out and doesn't come back as noise the recogniser mishears.
 */
internal class Resampler(from: Int, to: Int) {
    private val up: Int
    private val down: Int
    private val half: Int
    private val table: Array<FloatArray>
    private var held = ShortArray(0)
    private var heldAt = 0L // place of held[0] in the input
    private var next = 0L // of the output
    private var given = 0L

    init {
        val g = gcd(from, to)
        up = to / g
        down = from / g
        val cut = minOf(1.0, to.toDouble() / from) * 0.94
        half = ceil(ZEROS / cut).toInt()
        table = Array(up) { phase ->
            val shift = phase.toDouble() / up
            val taps = DoubleArray(2 * half) { i ->
                val x = i - half + 1 - shift
                val sinc = if (x == 0.0) cut else sin(PI * cut * x) / (PI * x)
                sinc * (0.5 + 0.5 * cos(PI * (x / half).coerceIn(-1.0, 1.0)))
            }
            val sum = taps.sum()
            FloatArray(taps.size) { (taps[it] / sum).toFloat() }
        }
    }

    /** What can be made after hearing [pcm] too; [last]: nothing follows. */
    fun push(pcm: ShortArray, last: Boolean = false): ShortArray {
        if (up == 1 && down == 1) return pcm
        held += pcm
        given += pcm.size
        val upTo = if (last) given else given - half
        val out = ShortArray((((upTo * up + down - 1) / down) - next).coerceAtLeast(0).toInt())
        var n = 0
        while (n < out.size) {
            val at = next * down / up
            if (at >= upTo) break
            val taps = table[(next * down % up).toInt()]
            val first = (at - half + 1 - heldAt).toInt()
            var sum = 0f
            for (i in taps.indices) {
                val j = first + i
                if (j >= 0 && j < held.size) sum += taps[i] * held[j]
            }
            out[n++] = sum.roundToInt().coerceIn(-32768, 32767).toShort()
            next++
        }
        val keep = (next * down / up - half + 1 - heldAt).coerceIn(0, held.size.toLong()).toInt()
        held = held.copyOfRange(keep, held.size)
        heldAt += keep
        return if (n == out.size) out else out.copyOf(n)
    }

    private companion object {
        const val ZEROS = 16
        tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
    }
}
