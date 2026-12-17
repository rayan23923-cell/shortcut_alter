package com.shortcutalter.core

import com.shortcutalter.core.prayer.Prayer
import com.shortcutalter.core.prayer.PrayerCalculator
import com.shortcutalter.core.prayer.PrayerMethod
import com.shortcutalter.core.prayer.Qibla
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

class PrayerTimesTest {
    private fun near(actual: LocalTime, expected: String, toleranceMin: Long = 3) {
        val diff = abs(ChronoUnit.MINUTES.between(LocalTime.parse(expected), actual))
        assertTrue(diff <= toleranceMin, "expected ~$expected, got $actual")
    }

    @Test
    fun `makkah umm al-qura matches published times`() {
        // 2024-03-20, Makkah (UTC+3), Umm al-Qura timetable: Fajr 05:08, Sunrise 06:25,
        // Dhuhr 12:28, Asr 15:53, Maghrib 18:32, Isha 20:02.
        val t = PrayerCalculator.compute(LocalDate.of(2024, 3, 20), 21.4225, 39.8262, 3.0, PrayerMethod.UMM_AL_QURA)
        near(t[Prayer.FAJR], "05:08")
        near(t[Prayer.SUNRISE], "06:25")
        near(t[Prayer.DHUHR], "12:28")
        near(t[Prayer.ASR], "15:53")
        near(t[Prayer.MAGHRIB], "18:32")
        assertTrue(ChronoUnit.MINUTES.between(t[Prayer.MAGHRIB], t[Prayer.ISHA]) == 90L)
    }

    @Test
    fun `times are ordered through the day`() {
        listOf(33.3152 to 44.3661, 51.5074 to -0.1278, -33.86 to 151.21).forEach { (lat, lon) ->
            val t = PrayerCalculator.compute(LocalDate.of(2026, 12, 17), lat, lon, Math.round(lon / 15.0).toDouble())
            val order = listOf(Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA).map { t[it] }
            assertTrue(order.zipWithNext().all { (a, b) -> a.isBefore(b) }, "unordered at $lat,$lon: $order")
        }
    }

    @Test
    fun `london midsummer still gets ordered fajr and isha`() {
        val t = PrayerCalculator.compute(LocalDate.of(2024, 6, 21), 51.5074, -0.1278, 1.0)
        assertTrue(t[Prayer.FAJR].isBefore(t[Prayer.SUNRISE]))
        assertTrue(t[Prayer.MAGHRIB].isBefore(t[Prayer.ISHA]))
    }

    @Test
    fun `baghdad dhuhr is near solar noon`() {
        val t = PrayerCalculator.compute(LocalDate.of(2026, 12, 17), 33.3152, 44.3661, 3.0)
        near(t[Prayer.DHUHR], "11:58", 3)
    }

    @Test
    fun `qibla bearings match known values`() {
        assertTrue(abs(Qibla.bearing(40.7128, -74.0060) - 58.5) < 0.5)   // New York
        assertTrue(abs(Qibla.bearing(51.5074, -0.1278) - 119.0) < 0.5)  // London
        assertTrue(abs(Qibla.bearing(33.3152, 44.3661) - 199.8) < 0.5)  // Baghdad
    }
}
