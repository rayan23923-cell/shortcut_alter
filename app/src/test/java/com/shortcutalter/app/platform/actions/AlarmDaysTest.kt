package com.shortcutalter.app.platform.actions

import com.shortcutalter.core.engine.ShortcutException
import java.util.Calendar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AlarmDaysTest {
    @Test
    fun `blank input means one-time, not every day`() {
        assertTrue(AlarmDays.parse("").isEmpty())
        assertTrue(AlarmDays.parse("   ").isEmpty())
    }

    @Test
    fun `English day names, full or abbreviated, comma or space separated`() {
        assertEquals(
            listOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY),
            AlarmDays.parse("Mon,Wed,Fri"),
        )
        assertEquals(
            listOf(Calendar.SATURDAY, Calendar.SUNDAY),
            AlarmDays.parse("Saturday Sunday"),
        )
    }

    @Test
    fun `Arabic day names, with or without the definite article, are recognized`() {
        assertEquals(
            listOf(Calendar.SUNDAY, Calendar.MONDAY),
            AlarmDays.parse("الأحد,الاثنين"),
        )
        assertEquals(
            listOf(Calendar.SATURDAY, Calendar.THURSDAY),
            AlarmDays.parse("سبت, خميس"),
        )
    }

    @Test
    fun `an unrecognized token fails clearly instead of silently dropping it`() {
        assertFailsWith<ShortcutException> { AlarmDays.parse("Mon,Funday") }
    }
}
