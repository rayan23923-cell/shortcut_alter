package com.shortcutalter.core.wake

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Real speech embeddings (espeak-ng voices through Google's speech_embedding, recorded by
 * tools/wake/make_fixture.py): the name "ريان" in three voices, and everyday words and
 * look-alikes (ريال, حيوان, ميزان, عنوان, رنان ...) the model never saw while being built.
 */
class NameEmbeddingsTest {
    private data class Clip(val id: String, val isName: Boolean, val frames: Array<FloatArray>)

    private val clips: List<Clip> = javaClass.getResource("/wake/embeddings.tsv")!!.readText().lines()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { line ->
            val (id, kind, data) = line.split('\t')
            Clip(id, kind == "name", data.split(';').map { f -> f.split(',').map(String::toFloat).toFloatArray() }.toTypedArray())
        }

    private fun clip(id: String) = clips.first { it.id == id }

    /** Enrolled like the setup screen: three takes by one speaker. */
    private fun enrolled(): NameEmbeddings {
        val e = NameEmbeddings.enroll(listOf("pos_ar+m1_160_55", "pos_ar+m1_130_35", "pos_ar+m1_190_55").map { clip(it).frames })
        assertTrue(e is NameEmbeddings.Companion.Enrollment.Ready, "$e")
        return e.model
    }

    @Test
    fun `the user's own name passes, other words do not`() {
        val m = enrolled()
        val takes = setOf("pos_ar+m1_160_55", "pos_ar+m1_130_35", "pos_ar+m1_190_55")
        val own = clips.filter { it.isName && it.id.startsWith("pos_ar+m1_") && it.id !in takes }
        val others = clips.filter { !it.isName }
        for (c in own) assertTrue(m.accepts(m.check(c.frames), 0.5f), "${c.id} ${m.score(c.frames)}")
        val woke = others.filter { m.accepts(m.check(it.frames), 0.5f) }
        println("own: ${own.map { m.score(it.frames) }} others max: ${others.maxOf { m.score(it.frames) }}")
        assertTrue(woke.isEmpty(), "woke on ${woke.map { it.id }}")
        // Even at the highest sensitivity everyday words stay out.
        assertTrue(others.none { m.accepts(m.check(it.frames), 1f) }, "sensitivity 1")
    }

    @Test
    fun `the name said by other voices mostly passes at high sensitivity`() {
        val m = enrolled()
        val names = clips.filter { it.isName && !it.id.startsWith("pos_ar+m1_") }
        val passed = names.count { m.accepts(m.check(it.frames), 1f) }
        println("other voices passed $passed of ${names.size}")
        assertTrue(passed * 2 >= names.size, "$passed of ${names.size}")
    }

    @Test
    fun `a mistake is refused next time, a learned call is kept`() {
        val m = enrolled()
        val lookAlike = clips.filter { !it.isName }.maxBy { m.score(it.frames) }
        val learned = m.withRejected(lookAlike.frames)
        assertTrue(!learned.accepts(learned.check(lookAlike.frames), 1f))
        val own = clip("pos_ar+m1_160_35")
        assertTrue(learned.accepts(learned.check(own.frames), 0.5f))
        val back = NameEmbeddings.fromBytes(learned.withConfirmed(own.frames).toBytes())!!
        assertEquals(1, back.negatives.size)
        assertEquals(1, back.learned.size)
        assertEquals(3, back.templates.size)
    }

    @Test
    fun `a take of another word is sent back`() {
        val other = clips.first { !it.isName }.frames
        val e = NameEmbeddings.enroll(listOf(clip("pos_ar+m1_160_55").frames, clip("pos_ar+m1_130_35").frames, other))
        assertEquals(NameEmbeddings.Companion.Enrollment.Redo(2), e)
    }

    @Test
    fun `windows are picked around the end of the word`() {
        val frames = Array(20) { FloatArray(NameEmbeddings.DIM) { _ -> it.toFloat() } }
        val end = SpeechEmbedder.windowEnd(10)
        val picked = NameEmbeddings.around(frames, end).map { it[0].toInt() }
        assertTrue(10 in picked && picked.all { it in 9..13 }, "$picked")
    }
}
