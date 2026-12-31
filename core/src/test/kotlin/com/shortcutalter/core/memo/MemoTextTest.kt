package com.shortcutalter.core.memo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The alternatives here are what TinyASR gave for the owner's own recording. */
class MemoTextTest {
    private fun word(text: String, vararg others: Pair<String, Double>, at: Int = 0) =
        MemoWord(text, at, at + 300, alternatives = others.map { Alternative(it.first, it.second.toFloat()) })

    @Test fun `reads what the engine reports`() {
        val words = MemoText.read("26560\t27080\t0\tالطباق\tالطباخ\t0.4500\tالطباق\t0.4330\n27360\t27520\t1\tبعد")
        assertEquals(MemoWord("الطباق", 26_560, 27_080, false, listOf(Alternative("الطباخ", 0.45f), Alternative("الطباق", 0.433f))), words[0])
        assertEquals(MemoWord("بعد", 27_360, 27_520, true), words[1])
        assertEquals(emptyList(), MemoText.read(""))
    }

    @Test fun `offers the word that was really said`() {
        val words = listOf(
            word("الطباق", "الطباخ" to 0.446, "الطباق" to 0.429, "الطباخ،" to 0.046, "الطباق،" to 0.036, "الطباغ" to 0.012, "الطباخ بعد" to 0.002),
            word("بعد"),
        )
        assertEquals(listOf("الطباخ", "الطباغ"), MemoText.choices(words, 0))
    }

    @Test fun `leaves out the start of the next word and the end of the one before`() {
        val words = listOf(
            word("طفل", "طفل" to 0.725, "طفل ب" to 0.02, "طفي الب" to 0.01, "طفل، الب" to 0.01),
            word("البلوتوث"),
            word("نص", "نص" to 0.8, "البلوتوث نص" to 0.1, "نصف" to 0.14, "نص، ا" to 0.1, "" to 0.1),
        )
        assertEquals(listOf("طفي"), MemoText.choices(words, 0))
        assertEquals(listOf("نصف"), MemoText.choices(words, 2))
    }

    @Test fun `past corrections come first, and the word first heard can be put back`() {
        val words = listOf(word("شقد", "شقد" to 0.8, "شكد" to 0.09))
        assertEquals(listOf("اشكد", "شكد"), MemoText.choices(words, 0, mapOf("شقد" to listOf("اشكد"))))
        val changed = listOf(words[0].copy(text = "شكد", heard = "شقد"))
        assertEquals(listOf("شقد"), MemoText.choices(changed, 0))
    }

    @Test fun `knows when the engine wavered`() {
        assertTrue(MemoText.isUnsure(word("الطباق", "الطباخ" to 0.5, "الطباق" to 0.47)))
        assertFalse(MemoText.isUnsure(word("اتصل", "اتصل" to 0.5, "إتصل" to 0.3, "أتصل،" to 0.1)))
        assertFalse(MemoText.isUnsure(word("الطباخ", "الطباق" to 0.9).copy(heard = "الطباق")))
        assertFalse(MemoText.isUnsure(word("شي")))
    }

    @Test fun `a new word keeps the marks around the old one`() {
        assertEquals("الدولمة.", MemoText.replace("الدورما.", "الدولمة"))
        assertEquals("«حط لي»،", MemoText.replace("«حطلي»،", " حط  لي "))
        assertEquals("ليش؟", MemoText.replace("ليش.", "ليش؟"))
        assertEquals("", MemoText.replace("ليش.", " "))
    }

    @Test fun `completes what is typed from the sound first, then from the user's words`() {
        val vocabulary = MemoText.vocabulary(listOf("الدوام باجر، الدوام", "الدكتور ا"))
        assertEquals(listOf("الدولمة", "الدوام", "الدكتور"), MemoText.complete("الد", listOf("الدولمة", "دور"), vocabulary))
        assertEquals(listOf("أحمد"), MemoText.complete("اح", listOf("أحمد"), emptyMap()))
        assertEquals(listOf("الدولمة"), MemoText.complete("", listOf("الدولمة"), vocabulary))
    }

    @Test fun `a word's clip takes the silence before it, not the word before`() {
        val words = listOf(word("هلا", at = 50), word("شلونك", at = 400), word("باجر", at = 2_000))
        assertEquals(listOf(0..550, 300..900, 1_700..2_500), words.indices.map { MemoText.clip(words, it) })
    }

    @Test fun `paragraphs follow the pauses`() {
        val memo = VoiceMemo("ar-IQ", listOf(word("هلا."), word("شلونك؟", at = 500), word("باجر", at = 5_000), word("ز", at = 5_400).copy(join = true)))
        assertEquals(listOf(0..1, 2..3), memo.paragraphs())
        assertEquals("هلا. شلونك؟\nباجرز", memo.text)
        assertEquals(memo, VoiceMemoCodec.decode(VoiceMemoCodec.encode(memo)))
        assertEquals("", VoiceMemo("ar", emptyList()).text)
        assertEquals(listOf(-1, 0, 1, 2), listOf(-5, 400, 900, 5_100).map { MemoText.wordAt(memo.words, it) })
    }
}
