package com.shortcutalter.app.wake

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NameSpotterTest {
    private val rayan = NameSpotter("ريان")

    @Test fun `the name as TinyASR writes it on the owner's recording`() {
        // TinyASR (ar-IQ) on the owner's calls of 2026-12-25: "ريان، ريان، أنت ريان".
        assertEquals("", rayan.find("ريان."))
        assertEquals("", rayan.find("ريان، ريان"))
        assertEquals("", rayan.find("أنت ريان"))
        assertEquals("", rayan.find("يا ريان"))
        assertEquals("", rayan.find("ريّان؟"))
        assertEquals("", rayan.find("رايان"))
    }

    @Test fun `a command in the same breath comes along`() {
        assertEquals("شغل الفلاش", rayan.find("ريان، شغل الفلاش."))
        assertEquals("شكد الشحن", rayan.find("ريان شكد الشحن"))
    }

    @Test fun `near words are not the name`() {
        assertNull(rayan.find("ما أقول."))
        assertNull(rayan.find("خمسين ريال"))
        assertNull(rayan.find("ران"))
        assertNull(rayan.find("بيان"))
        assertNull(rayan.find(""))
    }

    @Test fun `another name works the same way`() {
        val name = NameSpotter("وميض")
        assertEquals("", name.find("يا وميض"))
        assertEquals("افتح يوتيوب", name.find("وميض افتح يوتيوب"))
        assertNull(rayan.find("وميض"))
    }
}
