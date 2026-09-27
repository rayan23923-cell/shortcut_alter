package com.shortcutalter.app.nlu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [IraqiEntityParsers] is pure logic (no Context/Android dependency), so every case here
 * runs as a plain JVM unit test. Inputs are written in the post-`normalize()` spelling
 * (ة already folded to ه) since that's what these functions actually receive in production —
 * see the "ه not ة" notes on each parser in the source file. */
class IraqiEntityParsersTest {
    @Test
    fun `parses an on-the-hour morning time`() {
        assertEquals(9 to 0, IraqiEntityParsers.parseAlarmTime("الساعه تسعه الصبح"))
    }

    @Test
    fun `parses a PM time by adding 12`() {
        assertEquals(21 to 0, IraqiEntityParsers.parseAlarmTime("الساعه تسعه بالليل"))
    }

    @Test
    fun `noon stays 12, not 24`() {
        assertEquals(12 to 0, IraqiEntityParsers.parseAlarmTime("الساعه اثنا عشر الظهر"))
    }

    @Test
    fun `half past adds 30 minutes without changing the hour`() {
        assertEquals(19 to 30, IraqiEntityParsers.parseAlarmTime("الساعه سبعه والنص المسا"))
    }

    @Test
    fun `twenty past adds 20 minutes`() {
        // Regression test for a real bug found alongside parseDurationSeconds' own: this
        // branch checked for "دقيقة" (ة), which normalize() always folds to "دقيقه" (ه)
        // before this function ever runs, so it could never actually match in production.
        assertEquals(9 to 20, IraqiEntityParsers.parseAlarmTime("الساعه تسعه وعشرين دقيقه الصبح"))
    }

    @Test
    fun `quarter to rolls back to the previous hour, and الظهر still means afternoon not noon`() {
        // "quarter to three, الظهر" = 2:45 PM = 14:45 — also a regression test for a real
        // bug caught while writing this: treating bare "12 + الظهر" as PM (needed so 1-11
        // o'clock said with الظهر shifts into the afternoon) must NOT also zero out an
        // exact 12 o'clock noon (see the next test).
        assertEquals(14 to 45, IraqiEntityParsers.parseAlarmTime("الساعه ثلاثه الا ربع الظهر"))
    }

    @Test
    fun `quarter to one in the morning rolls back to twelve, then the morning marker zeroes it`() {
        // "quarter to 1 AM" = 12:45 AM = 00:45 the next day-boundary-wise, i.e. hour 0.
        assertEquals(0 to 45, IraqiEntityParsers.parseAlarmTime("الساعه واحد الا ربع الصبح"))
    }

    @Test
    fun `an optional trailing label is stripped before parsing the time`() {
        assertEquals(9 to 0, IraqiEntityParsers.parseAlarmTime("الساعه تسعه الصبح خاص منبه الدوام"))
    }

    @Test
    fun `no hour word returns null rather than guessing`() {
        assertNull(IraqiEntityParsers.parseAlarmTime("بعد نص ساعة"))
    }

    @Test
    fun `percent parses a digit form`() {
        assertEquals(70, IraqiEntityParsers.parsePercent("70%"))
    }

    @Test
    fun `percent parses an Arabic tens word`() {
        assertEquals(20, IraqiEntityParsers.parsePercent("عشرين بالمية"))
    }

    @Test
    fun `duration parses a fraction-of-an-hour phrase`() {
        // ه, not ة — a real bug found while adding calendar-event support: these branches
        // used to check for "ساعة" (ة), which normalize() always folds to "ساعه" (ه) before
        // parseDurationSeconds ever runs, so they could never actually match in production.
        assertEquals(15 * 60, IraqiEntityParsers.parseDurationSeconds("ربع ساعه"))
        assertEquals(30 * 60, IraqiEntityParsers.parseDurationSeconds("نص ساعه"))
    }

    @Test
    fun `duration parses a bare hour word`() {
        assertEquals(3600, IraqiEntityParsers.parseDurationSeconds("ساعه"))
        assertEquals(2 * 3600, IraqiEntityParsers.parseDurationSeconds("ساعتين"))
    }

    @Test
    fun `duration parses a plural minute-count word`() {
        // "دقايق" (plural) does NOT contain "دقيق" as a substring — a real bug this
        // regression-tests against (see the "دق not دقيق" comment on the source).
        assertEquals(5 * 60, IraqiEntityParsers.parseDurationSeconds("خمس دقايق"))
        assertEquals(10 * 60, IraqiEntityParsers.parseDurationSeconds("عشر دقايق"))
    }

    @Test
    fun `ringer mode maps silent and vibrate, defaulting to normal`() {
        assertEquals("Silent", IraqiEntityParsers.mapRingerMode("صامت"))
        assertEquals("Vibrate", IraqiEntityParsers.mapRingerMode("اهتزاز"))
        assertEquals("Normal", IraqiEntityParsers.mapRingerMode("عادي"))
    }

    @Test
    fun `math expression parses a word-form addition`() {
        assertEquals("5+3", IraqiEntityParsers.parseArabicMathExpression("خمسه زائد ثلاثه"))
    }

    @Test
    fun `math expression parses a tens word with a word-form operator`() {
        assertEquals("20*2", IraqiEntityParsers.parseArabicMathExpression("عشرين ضرب اثنين"))
    }

    @Test
    fun `math expression prefers an already-numeric substring`() {
        assertEquals("12+5", IraqiEntityParsers.parseArabicMathExpression("احسبلي 12 + 5 هلا"))
    }

    @Test
    fun `math expression returns null when nothing recognizable is present`() {
        assertNull(IraqiEntityParsers.parseArabicMathExpression("شنو الاخبار"))
    }

    @Test
    fun `math expression parses subtraction with either synonym`() {
        assertEquals("10-3", IraqiEntityParsers.parseArabicMathExpression("عشره ناقص ثلاثه"))
        assertEquals("10-3", IraqiEntityParsers.parseArabicMathExpression("عشره طرح ثلاثه"))
    }

    @Test
    fun `math expression parses division with any of its synonyms`() {
        assertEquals("10/2", IraqiEntityParsers.parseArabicMathExpression("عشره تقسيم اثنين"))
        assertEquals("10/2", IraqiEntityParsers.parseArabicMathExpression("عشره على اثنين"))
        assertEquals("10/2", IraqiEntityParsers.parseArabicMathExpression("عشره مقسوم على اثنين"))
    }

    @Test
    fun `math expression parses multiplication with the في synonym`() {
        assertEquals("5*3", IraqiEntityParsers.parseArabicMathExpression("خمسه مضروب في ثلاثه"))
    }

    @Test
    fun `math expression parses teens, formal and informal Iraqi forms`() {
        assertEquals("11+2", IraqiEntityParsers.parseArabicMathExpression("احد عشر زائد اثنين"))
        assertEquals("15-3", IraqiEntityParsers.parseArabicMathExpression("خمسطعش ناقص ثلاثه"))
    }

    @Test
    fun `math expression parses a two-digit compound number`() {
        // "خمسه وعشرين" = 25 — "و" (and) is attached to the following word ("وعشرين"),
        // not its own token, so the tens word must be recognized both ways.
        assertEquals("25+1", IraqiEntityParsers.parseArabicMathExpression("خمسه وعشرين زائد واحد"))
    }
}
