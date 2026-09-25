package com.shortcutalter.app.nlu

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [IraqiCalendarParser] is pure logic (no Context/Android dependency), so every case here
 * runs as a plain JVM unit test. Dates are computed relative to [LocalDate.now] rather than
 * hardcoded, since the parser itself is relative-day-based (today/tomorrow/day-after) and a
 * hardcoded expectation would go stale the day after it's written. */
class IraqiCalendarParserTest {
    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    @Test
    fun `today with an explicit time and a title`() {
        val fields = IraqiCalendarParser.parse("اجتماع مع الفريق اليوم الساعه خمسه المسا")
        requireNotNull(fields)
        assertEquals("اجتماع مع الفريق", fields.title)
        assertEquals("${dateFormat.format(LocalDate.now())} 17:00", fields.start)
        assertEquals("${dateFormat.format(LocalDate.now())} 18:00", fields.end)
    }

    @Test
    fun `tomorrow, title after the day word`() {
        val fields = IraqiCalendarParser.parse("باچر الساعه تسعه الصبح موعد الدكتور")
        requireNotNull(fields)
        assertEquals("موعد الدكتور", fields.title)
        assertEquals("${dateFormat.format(LocalDate.now().plusDays(1))} 09:00", fields.start)
    }

    @Test
    fun `day after tomorrow is matched whole, not just its tomorrow suffix`() {
        val fields = IraqiCalendarParser.parse("بعد بكره اجتماع")
        requireNotNull(fields)
        assertEquals(LocalDate.now().plusDays(2), LocalDate.parse(fields.start.substringBefore(" "), dateFormat))
    }

    @Test
    fun `no time defaults to 9am for a one-hour event`() {
        val fields = IraqiCalendarParser.parse("اليوم اجتماع الفريق")
        requireNotNull(fields)
        assertEquals("${dateFormat.format(LocalDate.now())} 09:00", fields.start)
        assertEquals("${dateFormat.format(LocalDate.now())} 10:00", fields.end)
    }

    @Test
    fun `no title falls back to a generic default rather than a blank string`() {
        val fields = IraqiCalendarParser.parse("اليوم الساعه خمسه")
        requireNotNull(fields)
        assertEquals("موعد", fields.title)
    }

    @Test
    fun `no recognizable day is declined rather than guessing today`() {
        assertNull(IraqiCalendarParser.parse("اجتماع مع الفريق الساعه خمسه"))
    }

    @Test
    fun `blank remainder is declined`() {
        assertNull(IraqiCalendarParser.parse("   "))
    }
}
