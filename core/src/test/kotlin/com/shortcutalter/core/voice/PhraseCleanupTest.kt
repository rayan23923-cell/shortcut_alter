package com.shortcutalter.core.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhraseCleanupTest {
    private val fold: (String) -> String = { it.lowercase().replace('ة', 'ه').replace('أ', 'ا').replace('إ', 'ا') }

    @Test
    fun `a repeated word is kept once`() {
        assertEquals("افتح الطقس", PhraseCleanup.collapseRepeats("افتح الطقس الطقس"))
        assertEquals("Weather", PhraseCleanup.collapseRepeats("Weather weather WEATHER"))
    }

    @Test
    fun `a repeated phrase is kept once`() {
        assertEquals("افتح الطقس", PhraseCleanup.collapseRepeats("افتح الطقس افتح الطقس"))
        assertEquals("run lights off", PhraseCleanup.collapseRepeats("run lights off run lights off run lights off"))
    }

    @Test
    fun `stretched letters fold but real double letters stay`() {
        assertEquals("هلا", PhraseCleanup.collapseStretchedLetters("هلاااا"))
        assertEquals("Lights Off", PhraseCleanup.collapseStretchedLetters("Lights Off"))
        assertEquals("الله", PhraseCleanup.collapseStretchedLetters("الله"))
    }

    @Test
    fun `different words are untouched`() {
        assertEquals("شغل اختصار الطقس", PhraseCleanup.collapseRepeats("شغل اختصار الطقس"))
    }

    @Test
    fun `name words are found in any order with the article ignored`() {
        assertEquals(2, PhraseCleanup.tokenMatchCount("شغل طقس اليوم هسه", "الطقس اليوم", fold))
        assertEquals(2, PhraseCleanup.tokenMatchCount("report weather", "Weather Report", fold))
    }

    @Test
    fun `a close spelling of a word still counts`() {
        assertEquals(1, PhraseCleanup.tokenMatchCount("افتح الصلاه", "الصلاة", fold))
        assertEquals(2, PhraseCleanup.tokenMatchCount("wether report", "Weather Report", fold))
    }

    @Test
    fun `a missing name word means no match`() {
        assertEquals(-1, PhraseCleanup.tokenMatchCount("weather", "Weather Report", fold))
        assertTrue(PhraseCleanup.tokenMatchCount("lights", "Weather", fold) < 0)
    }

    @Test
    fun `short words need an exact match`() {
        assertEquals(-1, PhraseCleanup.tokenMatchCount("ون", "وي", fold))
    }
}
