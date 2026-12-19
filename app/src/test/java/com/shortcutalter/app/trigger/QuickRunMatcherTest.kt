package com.shortcutalter.app.trigger

import com.shortcutalter.core.model.Shortcut
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QuickRunMatcherTest {
    private fun shortcut(name: String, voicePhrase: String? = null) = Shortcut(id = name, name = name, voicePhrase = voicePhrase)

    private val library = listOf(shortcut("Weather"), shortcut("Weather Report"), shortcut("Lights Off"))

    @Test
    fun `an exact case-insensitive name wins outright`() {
        assertEquals("Weather", QuickRunMatcher.match("weather", library)?.name)
        assertEquals("Lights Off", QuickRunMatcher.match("LIGHTS OFF", library)?.name)
    }

    @Test
    fun `a single unambiguous substring match is used when there is no exact name`() {
        assertEquals("Lights Off", QuickRunMatcher.match("lights", library)?.name)
    }

    @Test
    fun `an ambiguous substring match returns null rather than guessing`() {
        // "Weat" is a substring of both "Weather" and "Weather Report" (ambiguous), and
        // short enough that neither is within the fuzzy edit-distance budget either
        // (finishing either word costs more edits than a 4-letter query gets).
        assertNull(QuickRunMatcher.match("Weat", library))
    }

    @Test
    fun `a close-enough fuzzy match resolves even when it was an ambiguous substring`() {
        // "weath" is only 2 edits from "Weather" (add "er") but far more from "Weather
        // Report" — no longer ambiguous once fuzzy distance, not raw substring
        // containment, is what breaks the tie.
        assertEquals("Weather", QuickRunMatcher.match("weath", library)?.name)
    }

    @Test
    fun `no match and blank input both return null`() {
        assertNull(QuickRunMatcher.match("nonexistent", library))
        assertNull(QuickRunMatcher.match("   ", library))
    }

    private val arabic = listOf(shortcut("ساعة"), shortcut("Lights Off"))

    @Test
    fun `taa marbuta and haa spelling variants are treated as identical`() {
        assertEquals("ساعة", QuickRunMatcher.match("ساعه", arabic)?.name)
    }

    @Test
    fun `a dropped or extra letter from imperfect speech recognition still matches`() {
        // "ساع" (missing the trailing letter) and "سعة" (two middle letters swapped) are
        // both one edit away from "ساعة" once ة/ه are folded together — exactly what a
        // speech recognizer's transcription of the same spoken word tends to produce.
        assertEquals("ساعة", QuickRunMatcher.match("ساع", arabic)?.name)
        assertEquals("ساعة", QuickRunMatcher.match("سعة", arabic)?.name)
    }

    @Test
    fun `fuzzy matching never guesses between two equally close candidates`() {
        // "سار" and "ساق" are each exactly one letter away from "سا" — an equally close
        // tie, so neither should win.
        val ambiguous = listOf(shortcut("سار"), shortcut("ساق"))
        assertNull(QuickRunMatcher.match("سا", ambiguous))
    }

    @Test
    fun `fuzzy matching does not fire on something that is not actually close`() {
        assertNull(QuickRunMatcher.match("Lights", listOf(shortcut("ساعة"))))
    }

    @Test
    fun `a spoken run-command sentence has its filler words stripped before matching`() {
        assertEquals("ساعة", QuickRunMatcher.match("شغل اختصار ساعة", arabic)?.name)
        assertEquals("ساعة", QuickRunMatcher.match("شغّل ساعة", arabic)?.name)
        assertEquals("Lights Off", QuickRunMatcher.match("run the lights off shortcut", library)?.name)
    }

    @Test
    fun `a custom voice phrase runs the shortcut, wholly unrelated to its real name`() {
        val commute = listOf(shortcut("Leave for Work", voicePhrase = "يلا نطلع"))
        assertEquals("Leave for Work", QuickRunMatcher.match("يلا نطلع", commute)?.name)
    }

    @Test
    fun `the real name still works even after a voice phrase is set`() {
        val commute = listOf(shortcut("Leave for Work", voicePhrase = "يلا نطلع"))
        assertEquals("Leave for Work", QuickRunMatcher.match("leave for work", commute)?.name)
    }

    @Test
    fun `matching through both the name and the phrase at once is still one unambiguous candidate`() {
        // "leave" is a substring of the name only; "يلا" only of the phrase — each stage
        // must fold both aliases back to the same Shortcut rather than ever seeing two.
        val commute = listOf(shortcut("Leave for Work", voicePhrase = "يلا نطلع"))
        assertEquals("Leave for Work", QuickRunMatcher.match("leave", commute)?.name)
        assertEquals("Leave for Work", QuickRunMatcher.match("يلا", commute)?.name)
    }

    @Test
    fun `a substring shared between one shortcut's name and another's phrase is still ambiguous`() {
        val ambiguous = listOf(shortcut("Weather Report"), shortcut("Storm", voicePhrase = "Weather Alert"))
        assertNull(QuickRunMatcher.match("Weather", ambiguous))
    }

    @Test
    fun `any AI-generated dialect variant runs the shortcut`() {
        val shahid = listOf(
            Shortcut(id = "s", name = "Open Shahid", voicePhrases = listOf("شغللي شاهد", "افتحلي شوفلي شغلي", "open shahid for me")),
            shortcut("Weather Report"),
        )
        assertEquals("Open Shahid", QuickRunMatcher.match("افتحلي شوفلي شغلي", shahid)?.name)
        assertEquals("Open Shahid", QuickRunMatcher.match("شغللي شاهد", shahid)?.name)
    }

    @Test
    fun `a stuttered or repeated command still finds the name`() {
        val lib = listOf(shortcut("الطقس"), shortcut("Lights Off"), shortcut("Lights On"))
        assertEquals("الطقس", QuickRunMatcher.match("الطقس الطقس", lib)?.name)
        assertEquals("Lights Off", QuickRunMatcher.match("lights off lights off", lib)?.name)
    }

    @Test
    fun `name words in another order or among extra words still match`() {
        assertEquals("Weather Report", QuickRunMatcher.match("report weather please", library)?.name)
        val lib = listOf(shortcut("طقس اليوم"), shortcut("ساعة"))
        assertEquals("طقس اليوم", QuickRunMatcher.match("ابي الطقس اليوم هسه", lib)?.name)
    }

    @Test
    fun `a tie is settled by the shortcut used most often`() {
        assertNull(QuickRunMatcher.match("Weat", library))
        assertEquals("Weather Report", QuickRunMatcher.match("Weat", library, usage = mapOf("Weather Report" to 5, "Weather" to 1))?.name)
    }
}
