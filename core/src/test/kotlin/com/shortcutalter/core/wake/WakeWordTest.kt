package com.shortcutalter.core.wake

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertFalse

/**
 * Synthetic "words": a voiced source shaped by formant trajectories (like vowels and glides
 * changing over time). Same trajectory = same word, said faster/slower, higher/lower, with
 * noise; a different trajectory = a different word.
 */
class WakeWordTest {
    private val rate = 16_000

    /** [formants]: per segment, (F1, F2) in Hz; the word glides through them. */
    private fun word(formants: List<Pair<Double, Double>>, seconds: Double, f0: Double, noise: Double, seed: Int): ShortArray {
        val rnd = Random(seed)
        val n = (seconds * rate).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / n
            val pos = t * (formants.size - 1)
            val k = pos.toInt().coerceAtMost(formants.size - 2)
            val frac = pos - k
            val f1 = formants[k].first * (1 - frac) + formants[k + 1].first * frac
            val f2 = formants[k].second * (1 - frac) + formants[k + 1].second * frac
            phase += 2 * PI * f0 / rate
            var s = 0.0
            for (h in 1..40) {
                val fh = f0 * h
                if (fh > 7000) break
                val g = exp(-((fh - f1) * (fh - f1)) / (2 * 90.0 * 90.0)) + 0.6 * exp(-((fh - f2) * (fh - f2)) / (2 * 120.0 * 120.0)) + 0.02
                s += g * sin(h * phase)
            }
            val env = sin(PI * t).coerceAtLeast(0.0)
            out[i] = ((s * 0.25 * env + noise * (rnd.nextDouble() - 0.5)) * 12000).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    private val rayan = listOf(400.0 to 1400.0, 750.0 to 1300.0, 300.0 to 2300.0, 750.0 to 1300.0, 350.0 to 1500.0)
    private val other = listOf(300.0 to 2300.0, 350.0 to 900.0, 700.0 to 1100.0, 300.0 to 800.0, 600.0 to 1800.0)

    private fun silence(seconds: Double, seed: Int) = word(listOf(0.0 to 0.0, 0.0 to 0.0), seconds, 100.0, 0.01, seed).also { a ->
        val r = Random(seed)
        for (i in a.indices) a[i] = (40 * (r.nextDouble() - 0.5)).toInt().toShort()
    }

    private fun enrolled(): WakeWordModel {
        val recs = listOf(
            word(rayan, 0.55, 120.0, 0.02, 1),
            word(rayan, 0.62, 125.0, 0.02, 2),
            word(rayan, 0.50, 118.0, 0.02, 3),
        )
        val e = WakeWordModel.enroll(recs.map { WakeWordDetector.trimRecording(silence(0.3, 9) + it + silence(0.3, 10))!! })
        assertTrue(e is WakeWordModel.Companion.Enrollment.Ready, "$e")
        return e.model
    }

    @Test
    fun `same word matches, a different word does not`() {
        val m = enrolled()
        val mfcc = Mfcc()
        val same = m.score(WakeWordDetector.trimSilence(mfcc.features(word(rayan, 0.7, 135.0, 0.05, 7))))
        val diff = m.score(WakeWordDetector.trimSilence(mfcc.features(word(other, 0.6, 122.0, 0.05, 8))))
        println("same=$same diff=$diff threshold=${WakeWordModel.thresholdFor(0.5f)}")
        assertTrue(same <= WakeWordModel.thresholdFor(0.5f), "same=$same")
        assertTrue(diff > WakeWordModel.thresholdFor(0.5f), "diff=$diff")
    }

    @Test
    fun `streaming hears the name alone and before a command, not other words`() {
        val m = enrolled()
        fun heard(pcm: ShortArray): Boolean {
            val d = WakeWordDetector(m)
            var hit = false
            pcm.toList().chunked(1024).forEach { if (d.feed(it.toShortArray())) hit = true }
            return hit
        }
        assertTrue(heard(silence(1.0, 20) + word(rayan, 0.6, 128.0, 0.03, 21) + silence(0.8, 22)), "name alone")
        assertTrue(heard(silence(1.0, 23) + word(rayan, 0.58, 120.0, 0.03, 24) + word(other, 1.2, 120.0, 0.03, 25) + silence(0.8, 26)), "name then command")
        assertFalse(heard(silence(1.0, 27) + word(other, 0.6, 120.0, 0.03, 28) + silence(0.8, 29)), "other word")
        assertFalse(heard(silence(3.0, 30)), "silence")
    }

    @Test
    fun `a model survives saving`() {
        val m = enrolled()
        val back = WakeWordModel.fromBytes(m.toBytes())!!
        assertTrue(back.templates.size == m.templates.size && back.spread == m.spread)
    }
}
