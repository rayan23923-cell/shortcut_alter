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

    /** r-i-y-aa-n: not the same both ways, like real names. */
    private val rayan = listOf(450.0 to 1300.0, 300.0 to 2300.0, 320.0 to 2200.0, 750.0 to 1250.0, 350.0 to 1400.0)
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

    private fun noise(seconds: Double, amp: Double, seed: Int): ShortArray {
        val r = Random(seed)
        return ShortArray((seconds * rate).toInt()) { (amp * 12000 * (r.nextDouble() - 0.5)).toInt().toShort() }
    }

    private fun tone(seconds: Double, hz: Double): ShortArray =
        ShortArray((seconds * rate).toInt()) { (6000 * sin(2 * PI * hz * it / rate)).toInt().toShort() }

    /** A knock: a sharp click decaying in 60 ms. */
    private fun knock(seed: Int): ShortArray {
        val r = Random(seed)
        return ShortArray((0.06 * rate).toInt()) { i -> (20000 * exp(-i / 200.0) * (r.nextDouble() - 0.5)).toInt().toShort() }
    }

    @Test
    fun `random sounds do not wake it`() {
        val m = enrolled()
        for (sens in listOf(0.5f, 1f)) {
            fun heard(pcm: ShortArray): Boolean {
                val d = WakeWordDetector(m, sens)
                var hit = false
                pcm.toList().chunked(1024).forEach { if (d.feed(it.toShortArray())) hit = true }
                println("sens=$sens score=${d.lastScore} cohort=${d.lastCohort} hit=$hit")
                return hit
            }
            assertFalse(heard(silence(1.0, 40) + noise(0.6, 0.8, 41) + silence(0.8, 42)), "noise burst")
            assertFalse(heard(silence(1.0, 43) + knock(44) + silence(0.8, 45)), "knock")
            assertFalse(heard(silence(1.0, 46) + knock(47) + silence(0.15, 48) + knock(49) + silence(0.8, 50)), "double knock")
            assertFalse(heard(silence(1.0, 51) + tone(0.6, 440.0) + silence(0.8, 52)), "beep")
            assertFalse(heard(silence(1.0, 53) + word(other, 0.6, 120.0, 0.03, 54) + silence(0.8, 55)), "other word")
            assertFalse(heard(silence(1.0, 56) + word(rayan.reversed(), 0.6, 120.0, 0.03, 57) + silence(0.8, 58)), "name backwards")
        }
    }

    @Test
    fun `a take of noise is refused`() {
        val good = listOf(word(rayan, 0.55, 120.0, 0.02, 1), word(rayan, 0.62, 125.0, 0.02, 2))
        val e = WakeWordModel.enroll(good + listOf(noise(0.6, 0.8, 3)))
        assertTrue(e !is WakeWordModel.Companion.Enrollment.Ready, "$e")
    }

    @Test
    fun `a model survives saving`() {
        val m = enrolled()
        val back = WakeWordModel.fromBytes(m.toBytes())!!
        assertTrue(back.templates.size == m.templates.size && back.spread == m.spread)
    }

    /** A random everyday word: its own formant path. */
    private fun chatter(seed: Int): ShortArray {
        val r = Random(seed)
        val path = List(4 + r.nextInt(3)) { (280.0 + r.nextDouble() * 500) to (800.0 + r.nextDouble() * 1600) }
        return word(path, 0.4 + r.nextDouble() * 0.5, 105.0 + r.nextDouble() * 40, 0.03, seed)
    }

    private fun feedAll(d: WakeWordDetector, pcm: ShortArray): Boolean {
        var hit = false
        pcm.toList().chunked(1024).forEach { if (d.feed(it.toShortArray())) hit = true }
        return hit
    }

    @Test
    fun `after hearing everyday talk it still answers to the name`() {
        val d = WakeWordDetector(enrolled(), 0.5f)
        var wokeOnTalk = 0
        for (k in 0 until 30) if (feedAll(d, silence(0.5, 100 + k) + chatter(200 + k) + silence(0.5, 300 + k))) wokeOnTalk++
        println("woke on talk: $wokeOnTalk of 30")
        assertTrue(wokeOnTalk <= 1, "woke on $wokeOnTalk ordinary words")
        assertTrue(feedAll(d, silence(1.0, 400) + word(rayan, 0.6, 126.0, 0.03, 401) + silence(0.8, 402)), "name after talk")
        assertTrue(feedAll(d, silence(1.0, 403) + word(rayan, 0.52, 119.0, 0.04, 404) + silence(0.8, 405)), "name again")
    }

    @Test
    fun `a sound that woke it by mistake is refused next time, the name is not`() {
        val mfcc = Mfcc()
        // A word close to the name: at the highest sensitivity it can slip through.
        val near = listOf(450.0 to 1300.0, 300.0 to 2300.0, 330.0 to 2100.0, 700.0 to 1150.0, 420.0 to 1700.0)
        val nearPcm = word(near, 0.58, 122.0, 0.03, 60)
        val base = enrolled()
        val nearFeats = WakeWordDetector.trimSilence(mfcc.features(WakeWordDetector.trimRecording(silence(0.3, 61) + nearPcm + silence(0.3, 62))!!))
        val learned = base.withRejected(nearFeats)
        assertFalse(learned.matches(WakeWordDetector.trimSilence(mfcc.features(word(near, 0.6, 124.0, 0.03, 63))), 1f), "the mistake again")
        assertTrue(learned.matches(WakeWordDetector.trimSilence(mfcc.features(word(rayan, 0.6, 127.0, 0.03, 64))), 0.5f), "the name")
    }

    @Test
    fun `what it learned survives saving, and a confirmed call helps`() {
        val mfcc = Mfcc()
        val call = WakeWordDetector.trimSilence(mfcc.features(word(rayan, 0.75, 140.0, 0.05, 70)))
        val m = enrolled().withConfirmed(call).withRejected(WakeWordDetector.trimSilence(mfcc.features(word(other, 0.6, 120.0, 0.03, 71))))
        val back = WakeWordModel.fromBytes(m.toBytes())!!
        assertTrue(back.learned.size == 1 && back.negatives.size == 1 && back.templates.size == 3)
        assertTrue(back.score(call) < enrolled().score(call), "a learned call is closer")
    }
}
