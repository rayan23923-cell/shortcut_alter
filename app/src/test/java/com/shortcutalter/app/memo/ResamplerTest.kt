package com.shortcutalter.app.memo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResamplerTest {
    private fun tone(hz: Double, rate: Int, seconds: Double = 1.0) =
        ShortArray((rate * seconds).toInt()) { (10_000 * sin(2 * PI * hz * it / rate)).toInt().toShort() }

    private fun loudness(pcm: ShortArray) = sqrt(pcm.sumOf { it.toDouble() * it } / pcm.size)

    private fun inPieces(from: Int, pcm: ShortArray, piece: Int): ShortArray {
        val r = Resampler(from, 16_000)
        var out = ShortArray(0)
        for (at in pcm.indices step piece) out += r.push(pcm.copyOfRange(at, minOf(at + piece, pcm.size)))
        return out + r.push(ShortArray(0), last = true)
    }

    @Test fun `keeps speech as it was, at every rate phones record`() {
        for (rate in listOf(8_000, 22_050, 44_100, 48_000)) {
            val out = inPieces(rate, tone(1_000.0, rate), 1_024)
            assertEquals(16_000, out.size, "$rate")
            val want = tone(1_000.0, 16_000)
            val worst = (200 until 15_800).maxOf { abs(out[it] - want[it]) }
            assertTrue(worst < 200, "$rate: off by $worst")
        }
    }

    @Test fun `what is too high is taken out, not folded back`() =
        assertTrue(loudness(inPieces(44_100, tone(11_000.0, 44_100), 4_096)) < 60)

    @Test fun `the size of the pieces makes no difference`() {
        val pcm = tone(700.0, 44_100, 0.5)
        assertContentEquals(inPieces(44_100, pcm, pcm.size), inPieces(44_100, pcm, 333))
    }

    @Test fun `sound at 16 kHz passes through`() = assertContentEquals(tone(300.0, 16_000), inPieces(16_000, tone(300.0, 16_000), 1_000))

    @Test fun `bars show where it is loud, also past the recording's end`() {
        val pcm = ShortArray(1_000) + tone(500.0, 16_000, 1.0).copyOf(1_000)
        val bars = MemoSound.bars(pcm, 4, 4_000)
        assertEquals(listOf(0f, 1f, 0f, 0f), bars.toList().map { if (it > 0.9f) 1f else it })
    }
}
