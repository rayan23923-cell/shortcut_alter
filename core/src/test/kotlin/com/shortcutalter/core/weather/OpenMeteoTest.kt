package com.shortcutalter.core.weather

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenMeteoTest {
    private val body = """
        {"latitude":33.3,"longitude":44.4,"timezone":"Asia/Baghdad","utc_offset_seconds":10800,
         "current":{"time":"2026-12-18T10:15","interval":900,"temperature_2m":17.4,"apparent_temperature":15.9,
                    "relative_humidity_2m":52,"weather_code":2,"is_day":1,"wind_speed_10m":9.8},
         "hourly":{"time":["2026-12-18T09:00","2026-12-18T10:00","2026-12-18T11:00","2026-12-18T12:00"],
                   "temperature_2m":[15.1,17.0,18.6,null],"weather_code":[1,2,61,3],"is_day":[1,1,1,1]},
         "daily":{"time":["2026-12-18","2026-12-19"],"weather_code":[2,95],"temperature_2m_max":[19.9,16.2],
                  "temperature_2m_min":[8.1,7.4],"sunrise":["2026-12-18T06:59","2026-12-19T07:00"],
                  "sunset":["2026-12-18T16:57","2026-12-19T16:58"],"precipitation_probability_max":[3,80],
                  "uv_index_max":[3.1,null]}}
    """.trimIndent()

    @Test fun parsesCurrent() {
        val r = OpenMeteo.parse(body, 42)
        assertEquals(17.4, r.current.tempC)
        assertEquals(52, r.current.humidity)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, r.current.condition)
        assertTrue(r.current.isDay)
        assertEquals(42, r.fetchedAtMs)
    }

    @Test fun nextHoursStartAtCurrentHourAndSkipNulls() {
        val r = OpenMeteo.parse(body, 0)
        val next = r.nextHours(5)
        assertEquals(listOf(10, 11), next.map { it.time.hour })
        assertEquals(WeatherCondition.RAIN, next[1].condition)
    }

    @Test fun parsesDays() {
        val r = OpenMeteo.parse(body, 0)
        assertEquals(2, r.days.size)
        assertEquals(LocalDate.of(2026, 12, 19), r.days[1].date)
        assertEquals(WeatherCondition.STORM, r.days[1].condition)
        assertEquals(80, r.days[1].rainChance)
        assertEquals(null, r.days[1].uvMax)
        assertEquals(LocalDateTime.of(2026, 12, 18, 16, 57), r.days[0].sunset)
    }

    @Test fun wmoFolding() {
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmo(0))
        assertEquals(WeatherCondition.FOG, WeatherCondition.fromWmo(48))
        assertEquals(WeatherCondition.DRIZZLE, WeatherCondition.fromWmo(53))
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmo(81))
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmo(86))
        assertEquals(WeatherCondition.STORM, WeatherCondition.fromWmo(99))
    }

    @Test fun urlAndUnits() {
        assertTrue(OpenMeteo.url(33.3152, 44.3661).contains("latitude=33.32&longitude=44.37"))
        assertEquals("64°", TempUnit.FAHRENHEIT.format(17.8, java.util.Locale.ROOT))
        assertEquals("18°", TempUnit.CELSIUS.format(17.6, java.util.Locale.ROOT))
        assertTrue(OpenMeteo.sample().nextHours(5).size == 5)
    }
}
