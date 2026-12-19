package com.shortcutalter.core

import com.shortcutalter.core.prayer.Prayer
import com.shortcutalter.core.prayer.PrayerTimes
import com.shortcutalter.core.prayer.adjusted
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class PrayerAdjustTest {
    private val base = PrayerTimes(
        LocalDate.of(2026, 12, 17),
        Prayer.entries.associateWith { LocalTime.of(12, 0) },
    )

    @Test fun movesEachPrayerByItsOffset() {
        val t = base.adjusted(mapOf(Prayer.FAJR to 3, Prayer.ISHA to -5))
        assertEquals(LocalTime.of(12, 3), t[Prayer.FAJR])
        assertEquals(LocalTime.of(11, 55), t[Prayer.ISHA])
        assertEquals(LocalTime.of(12, 0), t[Prayer.DHUHR])
    }

    @Test fun clampsAndSkipsZero() {
        assertEquals(LocalTime.of(13, 0), base.adjusted(mapOf(Prayer.ASR to 500))[Prayer.ASR])
        assertSame(base, base.adjusted(emptyMap()))
    }
}
