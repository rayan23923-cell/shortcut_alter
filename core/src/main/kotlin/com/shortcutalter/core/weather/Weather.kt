package com.shortcutalter.core.weather

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToInt

/** The handful of skies the widgets draw, folded from the WMO weather codes. */
enum class WeatherCondition {
    CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM;

    companion object {
        fun fromWmo(code: Int): WeatherCondition = when (code) {
            0, 1 -> CLEAR
            2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            in 51..57 -> DRIZZLE
            in 61..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> STORM
            else -> CLOUDY
        }
    }
}

data class CurrentWeather(
    val tempC: Double,
    val feelsC: Double,
    val humidity: Int,
    val windKmh: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    /** Where the wind comes from, in degrees from the north. */
    val windDeg: Double? = null,
)

data class HourWeather(val time: LocalDateTime, val tempC: Double, val condition: WeatherCondition, val isDay: Boolean)

data class DayWeather(
    val date: LocalDate,
    val minC: Double,
    val maxC: Double,
    val condition: WeatherCondition,
    val rainChance: Int?,
    val uvMax: Double?,
    val sunrise: LocalDateTime?,
    val sunset: LocalDateTime?,
)

/** One forecast for one place, in the place's local time. */
data class WeatherReport(
    val current: CurrentWeather,
    val now: LocalDateTime,
    val hours: List<HourWeather>,
    val days: List<DayWeather>,
    val fetchedAtMs: Long,
) {
    val today: DayWeather? get() = days.firstOrNull()

    /** The next [count] hours starting with the current one. */
    fun nextHours(count: Int): List<HourWeather> {
        val from = now.withMinute(0).withSecond(0).withNano(0)
        return hours.filter { !it.time.isBefore(from) }.take(count)
    }
}

enum class TempUnit { CELSIUS, FAHRENHEIT;
    fun convert(c: Double): Double = if (this == CELSIUS) c else c * 9 / 5 + 32
    fun format(c: Double, locale: Locale = Locale.getDefault()): String = String.format(locale, "%d°", convert(c).roundToInt())
}

/**
 * Open-Meteo forecast API (no key; data CC BY 4.0, attribution "Weather data by
 * Open-Meteo.com"). Pure parsing here so it can be tested on the JVM.
 */
object OpenMeteo {
    fun url(lat: Double, lon: Double): String = buildString {
        append("https://api.open-meteo.com/v1/forecast?latitude=")
        append(String.format(Locale.ROOT, "%.2f", lat))
        append("&longitude=")
        append(String.format(Locale.ROOT, "%.2f", lon))
        append("&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,is_day,wind_speed_10m,wind_direction_10m")
        append("&hourly=temperature_2m,weather_code,is_day")
        append("&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,uv_index_max")
        append("&timezone=auto&forecast_days=7&forecast_hours=30")
    }

    /** Open-Meteo's air quality API: the US index, for the same places. */
    fun airUrl(lat: Double, lon: Double): String =
        String.format(Locale.ROOT, "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.2f&longitude=%.2f&current=us_aqi", lat, lon)

    fun parseAir(body: String): Int? = runCatching { json.parseToJsonElement(body).jsonObject.obj("current").num("us_aqi")?.roundToInt() }.getOrNull()

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(body: String, fetchedAtMs: Long): WeatherReport {
        val root = json.parseToJsonElement(body).jsonObject
        val cur = root.obj("current")
        val now = LocalDateTime.parse(cur.str("time"))
        val current = CurrentWeather(
            tempC = cur.num("temperature_2m") ?: 0.0,
            feelsC = cur.num("apparent_temperature") ?: cur.num("temperature_2m") ?: 0.0,
            humidity = cur.num("relative_humidity_2m")?.roundToInt() ?: 0,
            windKmh = cur.num("wind_speed_10m") ?: 0.0,
            condition = WeatherCondition.fromWmo(cur.num("weather_code")?.toInt() ?: 3),
            isDay = (cur.num("is_day") ?: 1.0) > 0.5,
            windDeg = cur.num("wind_direction_10m"),
        )
        val hourly = root["hourly"] as? JsonObject
        val hours = if (hourly == null) emptyList() else {
            val times = hourly.arr("time")
            times.indices.mapNotNull { i ->
                val t = (times[i] as? JsonPrimitive)?.content ?: return@mapNotNull null
                HourWeather(
                    time = LocalDateTime.parse(t),
                    tempC = hourly.numAt("temperature_2m", i) ?: return@mapNotNull null,
                    condition = WeatherCondition.fromWmo(hourly.numAt("weather_code", i)?.toInt() ?: 3),
                    isDay = (hourly.numAt("is_day", i) ?: 1.0) > 0.5,
                )
            }
        }
        val daily = root["daily"] as? JsonObject
        val days = if (daily == null) emptyList() else {
            val dates = daily.arr("time")
            dates.indices.mapNotNull { i ->
                val d = (dates[i] as? JsonPrimitive)?.content ?: return@mapNotNull null
                DayWeather(
                    date = LocalDate.parse(d),
                    minC = daily.numAt("temperature_2m_min", i) ?: return@mapNotNull null,
                    maxC = daily.numAt("temperature_2m_max", i) ?: return@mapNotNull null,
                    condition = WeatherCondition.fromWmo(daily.numAt("weather_code", i)?.toInt() ?: 3),
                    rainChance = daily.numAt("precipitation_probability_max", i)?.roundToInt(),
                    uvMax = daily.numAt("uv_index_max", i),
                    sunrise = daily.strAt("sunrise", i)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() },
                    sunset = daily.strAt("sunset", i)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() },
                )
            }
        }
        return WeatherReport(current, now, hours, days, fetchedAtMs)
    }

    private fun JsonObject.obj(key: String) = getValue(key).jsonObject
    private fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content
    private fun JsonObject.num(key: String) = (this[key] as? JsonPrimitive)?.doubleOrNull
    private fun JsonObject.arr(key: String): JsonArray = (this[key] as? JsonArray) ?: JsonArray(emptyList())
    private fun JsonObject.numAt(key: String, i: Int) = (arr(key).getOrNull(i) as? JsonPrimitive)?.doubleOrNull
    private fun JsonObject.strAt(key: String, i: Int) =
        (arr(key).getOrNull(i) as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** A believable report for previews (gallery, customizer) before the first fetch. */
    fun sample(now: LocalDateTime = LocalDateTime.now()): WeatherReport {
        val base = now.withMinute(0).withSecond(0).withNano(0)
        val temps = listOf(18.0, 19.0, 21.0, 22.0, 23.0, 23.0, 22.0, 20.0, 18.0, 16.0, 15.0, 14.0)
        val hours = temps.mapIndexed { i, t ->
            val time = base.plusHours(i.toLong())
            val day = time.hour in 6..17
            HourWeather(time, t, if (i in 4..6) WeatherCondition.PARTLY_CLOUDY else WeatherCondition.CLEAR, day)
        }
        val conds = listOf(
            WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY, WeatherCondition.RAIN, WeatherCondition.CLOUDY,
            WeatherCondition.CLEAR, WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY,
        )
        val days = conds.mapIndexed { i, c ->
            val date = now.toLocalDate().plusDays(i.toLong())
            DayWeather(date, 12.0 + i % 3, 22.0 + (i * 2) % 5, c, if (c == WeatherCondition.RAIN) 70 else 5, 5.0,
                date.atTime(6, 40), date.atTime(17, 5))
        }
        return WeatherReport(
            CurrentWeather(21.0, 20.0, 40, 12.0, WeatherCondition.CLEAR, now.hour in 6..17, 315.0),
            now, hours, days, 0L,
        )
    }
}
