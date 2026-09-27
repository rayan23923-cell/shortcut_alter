package com.shortcutalter.app.nlu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Exercises [IraqiIntentMatcher] against a small hand-built fixture config (via
 * [IraqiIntentMatcher.from], not the real bundled asset) so this runs as a plain JVM unit
 * test — no Android runtime/asset loading needed, same convention `EditorViewModelTest`
 * documents for the same reason. */
class IraqiIntentMatcherTest {
    private val fixture = IraqiNormalizerConfig(
        normalization = NormalizationConfig(
            unicodeMap = mapOf("ة" to "ه"),
            fillers = listOf("لو", "سمحت"),
            tokenRules = listOf(
                // Mirrors the real asset's attached-time rules — specifically chosen to
                // catch the Python re.sub (\1/\2) vs. Java Regex.replace ($1/$2) mismatch:
                // this rule would silently fail to substitute the captured hour if that
                // conversion in IraqiIntentMatcher.normalize() were ever removed/broken.
                IraqiTokenRule(id = "attach", pattern = "بال(تسعه)", replacement = "الساعه \\1", priority = 5),
            ),
        ),
        intentCatalog = listOf(
            IraqiIntent(
                id = "OPEN_APP",
                patterns = listOf("افتح", "شغل"),
                entities = IraqiIntentEntities(required = listOf("app")),
                priority = 4,
            ),
            IraqiIntent(
                id = "OPEN_CAMERA",
                patterns = listOf("افتح الكاميرا"),
                priority = 3,
            ),
            IraqiIntent(
                id = "SET_ALARM",
                patterns = listOf("سويلي منبه"),
                entities = IraqiIntentEntities(required = listOf("time")),
                priority = 3,
            ),
        ),
    )
    private val matcher = IraqiIntentMatcher.from(fixture)

    @Test
    fun `normalize applies the unicode map before token rules`() {
        // "بالتسعة" -> unicode_map folds ة to ه first ("بالتسعه"), then the token_rule's
        // "بال(تسعه)" pattern can match at all (it wouldn't if ة were still present).
        assertEquals("الساعه تسعه", matcher.normalize("بالتسعة"))
    }

    @Test
    fun `token rule backreferences use the captured group, not a literal backslash-digit`() {
        val normalized = matcher.normalize("منبه بالتسعة")
        assertEquals("منبه الساعه تسعه", normalized)
    }

    @Test
    fun `fillers are removed as whole tokens`() {
        assertEquals("افتح", matcher.normalize("لو سمحت افتح"))
    }

    @Test
    fun `longest matching pattern wins over a shorter one`() {
        val match = matcher.match("افتح الكاميرا")
        assertEquals("OPEN_CAMERA", match?.intent?.id)
        assertEquals("", match?.remainder)
    }

    @Test
    fun `shorter pattern still matches and captures the remainder as entity text`() {
        val match = matcher.match("افتح يوتيوب")
        assertEquals("OPEN_APP", match?.intent?.id)
        assertEquals("يوتيوب", match?.remainder)
    }

    @Test
    fun `attached time phrasing normalizes to the same canonical form the alarm parser expects`() {
        val match = matcher.match("سويلي منبه بالتسعة")
        assertEquals("SET_ALARM", match?.intent?.id)
        assertEquals("الساعه تسعه", match?.remainder)
    }

    @Test
    fun `no match returns null rather than a wrong guess`() {
        assertNull(matcher.match("شنو الساعة هسه"))
    }

    @Test
    fun `an intent that expects an entity is full-confidence even with leftover tokens`() {
        val match = matcher.match("افتح يوتيوب")
        assertEquals(1.0, match?.confidence)
    }

    @Test
    fun `an entity-less intent with no leftover tokens is full-confidence`() {
        val match = matcher.match("افتح الكاميرا")
        assertEquals(1.0, match?.confidence)
    }

    @Test
    fun `an entity-less intent drops confidence in proportion to leftover tokens`() {
        val match = matcher.match("افتح الكاميرا الحين")
        assertEquals("OPEN_CAMERA", match?.intent?.id)
        assertEquals(2.0 / 3.0, match?.confidence)
    }
}
