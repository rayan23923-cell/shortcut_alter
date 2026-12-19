package com.shortcutalter.core.prayer

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Calculation conventions. [fajrAngle]/[ishaAngle] are the sun's depression below the
 * horizon; [ishaMinutes] (when set) places Isha a fixed time after Maghrib instead;
 * [maghribAngle] (when set) delays Maghrib until the sun is that far below the horizon.
 */
enum class PrayerMethod(
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaMinutes: Int? = null,
    val maghribAngle: Double? = null,
) {
    MWL(18.0, 17.0),
    ISNA(15.0, 15.0),
    EGYPT(19.5, 17.5),
    UMM_AL_QURA(18.5, 0.0, ishaMinutes = 90),
    KARACHI(18.0, 18.0),
    TEHRAN(17.7, 14.0, maghribAngle = 4.5),
    JAFARI(16.0, 14.0, maghribAngle = 4.0),
}

/** Shadow factor for Asr: 1 = Shafi'i/Maliki/Hanbali/Ja'fari, 2 = Hanafi. */
enum class AsrJuristic(val factor: Int) { STANDARD(1), HANAFI(2) }

enum class Prayer { FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA }

data class PrayerTimes(val date: LocalDate, val times: Map<Prayer, LocalTime>) {
    operator fun get(p: Prayer): LocalTime = times.getValue(p)

    /** The next of the five prayers (sunrise excluded) at or after [now], or null after Isha. */
    fun next(now: LocalTime): Prayer? =
        listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA).firstOrNull { !times.getValue(it).isBefore(now) }
}

/**
 * Offline prayer-time calculation from the sun's position (the standard astronomical
 * method: solar declination and equation of time for the date, then the hour angle at
 * which the sun reaches each prayer's altitude). Accurate to about a minute at ordinary
 * latitudes — no network, no data files, so widgets can refresh instantly.
 */
object PrayerCalculator {
    fun compute(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        utcOffsetHours: Double,
        method: PrayerMethod = PrayerMethod.MWL,
        asr: AsrJuristic = AsrJuristic.STANDARD,
    ): PrayerTimes {
        val jDate = julian(date.year, date.monthValue, date.dayOfMonth) - longitude / (15.0 * 24.0)

        fun sunPosition(jd: Double): Pair<Double, Double> {
            val d = jd - 2451545.0
            val g = fixAngle(357.529 + 0.98560028 * d)
            val q = fixAngle(280.459 + 0.98564736 * d)
            val l = fixAngle(q + 1.915 * dSin(g) + 0.020 * dSin(2 * g))
            val e = 23.439 - 0.00000036 * d
            val ra = fixHour(dAtan2(dCos(e) * dSin(l), dCos(l)) / 15.0)
            val eqt = q / 15.0 - ra
            val decl = dAsin(dSin(e) * dSin(l))
            return decl to eqt
        }

        fun midDay(t: Double): Double = fixHour(12 - sunPosition(jDate + t).second)

        fun sunAngleTime(angle: Double, t: Double, ccw: Boolean = false): Double {
            val decl = sunPosition(jDate + t).first
            val noon = midDay(t)
            val cosArg = (-dSin(angle) - dSin(decl) * dSin(latitude)) / (dCos(decl) * dCos(latitude))
            // Out of range = the sun never reaches that angle today (high latitudes in
            // summer); NaN here is resolved by the night-portion rule below.
            if (cosArg < -1.0 || cosArg > 1.0) return Double.NaN
            val hours = dAcos(cosArg) / 15.0
            return noon + if (ccw) -hours else hours
        }

        fun asrTime(factor: Int, t: Double): Double {
            val decl = sunPosition(jDate + t).first
            val angle = -dAcot(factor + dTan(abs(latitude - decl)))
            return sunAngleTime(angle, t)
        }

        // Day-fraction first guesses, refined once (plenty for minute precision).
        val guess = doubleArrayOf(5.0, 6.0, 12.0, 13.0, 18.0, 18.0, 18.0).map { it / 24.0 }
        var fajr = sunAngleTime(method.fajrAngle, guess[0], ccw = true)
        val sunrise = sunAngleTime(RISE_SET, guess[1], ccw = true)
        val dhuhr = midDay(guess[2])
        val asrT = asrTime(asr.factor, guess[3])
        val sunset = sunAngleTime(RISE_SET, guess[4])
        val maghrib = method.maghribAngle?.let { sunAngleTime(it, guess[5]) } ?: sunset
        var isha = method.ishaMinutes?.let { maghrib + it / 60.0 } ?: sunAngleTime(method.ishaAngle, guess[6])

        // High-latitude safeguard ("angle-based" rule): Fajr/Isha never stray further from
        // sunrise/sunset than angle/60 of the night.
        val night = 24.0 - (sunset - sunrise)
        val fajrLimit = method.fajrAngle / 60.0 * night
        if (fajr.isNaN() || sunrise - fajr > fajrLimit) fajr = sunrise - fajrLimit
        if (method.ishaMinutes == null) {
            val ishaLimit = method.ishaAngle / 60.0 * night
            if (isha.isNaN() || isha - sunset > ishaLimit) isha = sunset + ishaLimit
        }

        val shift = utcOffsetHours - longitude / 15.0
        fun clock(h: Double): LocalTime {
            val minutes = (fixHour(h + shift) * 60.0).roundToInt() % (24 * 60)
            return LocalTime.of(minutes / 60, minutes % 60)
        }
        return PrayerTimes(
            date,
            mapOf(
                Prayer.FAJR to clock(fajr),
                Prayer.SUNRISE to clock(sunrise),
                Prayer.DHUHR to clock(dhuhr),
                Prayer.ASR to clock(asrT),
                Prayer.MAGHRIB to clock(maghrib),
                Prayer.ISHA to clock(isha),
            ),
        )
    }

    private const val RISE_SET = 0.833

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }
}

/** Great-circle bearing to the Kaaba, in degrees clockwise from true north. */
object Qibla {
    const val KAABA_LAT = 21.4225
    const val KAABA_LON = 39.8262

    fun bearing(latitude: Double, longitude: Double): Double {
        val dLon = KAABA_LON - longitude
        val y = dSin(dLon)
        val x = dCos(latitude) * dTan(KAABA_LAT) - dSin(latitude) * dCos(dLon)
        return fixAngle(dAtan2(y, x))
    }

    /** One of 16 compass points (0 = N, 1 = NNE, ... 15 = NNW) for [bearing]. */
    fun compassPoint(bearing: Double): Int = (((bearing % 360) + 360) % 360 / 22.5 + 0.5).toInt() % 16
}

private fun rad(d: Double) = Math.toRadians(d)
private fun deg(r: Double) = Math.toDegrees(r)
private fun dSin(d: Double) = sin(rad(d))
private fun dCos(d: Double) = cos(rad(d))
private fun dTan(d: Double) = tan(rad(d))
private fun dAsin(x: Double) = deg(asin(x))
private fun dAcos(x: Double) = deg(acos(x))
private fun dAtan2(y: Double, x: Double) = deg(atan2(y, x))
private fun dAcot(x: Double) = deg(atan(1 / x))
private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
private fun fixHour(a: Double) = a - 24.0 * floor(a / 24.0)

/**
 * Manual correction, as mosques and local calendars often differ from the calculation by a
 * few minutes: each prayer moved by its offset in minutes (positive = later). Offsets are
 * clamped to ±60 minutes.
 */
fun PrayerTimes.adjusted(offsets: Map<Prayer, Int>): PrayerTimes {
    if (offsets.values.all { it == 0 }) return this
    return copy(
        times = times.mapValues { (p, t) -> t.plusMinutes((offsets[p] ?: 0).coerceIn(-60, 60).toLong()) },
    )
}
