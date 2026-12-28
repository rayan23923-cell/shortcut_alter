package com.shortcutalter.core.wake

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommandTemplatesTest {
    private val zero = FloatArray(NameEmbeddings.DIM)

    /** A made-up "utterance": a few sounds, each held for some frames, plus a little noise. */
    private fun utterance(sounds: List<FloatArray>, hold: Int, rnd: Random, noise: Float = 0.15f): Array<FloatArray> =
        sounds.flatMap { s -> List(hold) { FloatArray(s.size) { i -> s[i] + noise * (rnd.nextFloat() - 0.5f) } } }.toTypedArray()

    private fun sound(rnd: Random) = FloatArray(NameEmbeddings.DIM) { rnd.nextFloat() - 0.5f }

    @Test
    fun `the same command at another speed matches, another command does not`() {
        val rnd = Random(3)
        val flash = List(6) { sound(rnd) }
        val call = List(6) { sound(rnd) }
        val t = CommandTemplates(
            listOf(
                CommandTemplates.Command("شغل الفلاش", listOf(utterance(flash, 4, rnd), utterance(flash, 5, rnd))),
                CommandTemplates.Command("اتصل بأمي", listOf(utterance(call, 4, rnd), utterance(call, 5, rnd))),
            ),
            zero,
        )
        val m = t.match(utterance(flash, 6, rnd))
        assertNotNull(m)
        assertEquals("شغل الفلاش", m.phrase)
        assertNull(t.match(utterance(List(6) { sound(rnd) }, 5, rnd)), "an unrecorded sentence must go to Google")
    }

    @Test
    fun `distance is zero for identical sequences`() {
        val rnd = Random(1)
        val a = CommandTemplates.center(utterance(List(4) { sound(rnd) }, 3, rnd), zero)
        assertTrue(CommandTemplates.distance(a, a) < 1e-4f)
    }

    @Test
    fun `takes that disagree are refused`() {
        val rnd = Random(5)
        val s = List(5) { sound(rnd) }
        assertTrue(CommandTemplates.takesAgree(listOf(utterance(s, 4, rnd), utterance(s, 5, rnd)), zero))
        assertTrue(!CommandTemplates.takesAgree(listOf(utterance(s, 4, rnd), utterance(List(5) { sound(rnd) }, 4, rnd)), zero))
    }

    @Test
    fun `saved commands load back`() {
        val rnd = Random(9)
        val t = CommandTemplates(listOf(CommandTemplates.Command("ارفع الصوت", listOf(utterance(List(3) { sound(rnd) }, 2, rnd)))))
        val back = CommandTemplates.fromBytes(t.toBytes())
        assertNotNull(back)
        assertEquals(listOf("ارفع الصوت"), back.commands.map { it.phrase })
        assertEquals(t.commands[0].takes[0][3][7], back.commands[0].takes[0][3][7])
        assertEquals(0, back.without("ارفع الصوت").commands.size)
    }

    @Test
    fun `a steady background in every take does not make commands look alike`() {
        val rnd = Random(11)
        val hum = FloatArray(NameEmbeddings.DIM) { 3f * (rnd.nextFloat() - 0.5f) }
        fun noisy(u: Array<FloatArray>) = Array(u.size) { k -> FloatArray(u[k].size) { u[k][it] + hum[it] } }
        val a = List(6) { sound(rnd) }
        val b = List(6) { sound(rnd) }
        val c = List(6) { sound(rnd) }
        val t = CommandTemplates(
            listOf(
                CommandTemplates.Command("a", listOf(noisy(utterance(a, 4, rnd)), noisy(utterance(a, 5, rnd)))),
                CommandTemplates.Command("b", listOf(noisy(utterance(b, 4, rnd)), noisy(utterance(b, 5, rnd)))),
            ),
            zero,
        )
        val newTakes = listOf(noisy(utterance(c, 4, rnd)), noisy(utterance(c, 5, rnd)))
        assertNull(CommandTemplates.clash(t, newTakes), "a different command must not be refused as too close")
        val withC = t.with(CommandTemplates.Command("c", newTakes))
        assertEquals("b", withC.match(noisy(utterance(b, 6, rnd)))?.phrase)
    }
}
