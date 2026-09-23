package com.shortcutalter.app.platform.actions

import kotlin.test.Test
import kotlin.test.assertEquals

class WeatherCodesTest {
    @Test
    fun `describes known WMO codes`() {
        assertEquals("Clear sky", WeatherCodes.describe(0))
        assertEquals("Partly cloudy", WeatherCodes.describe(2))
        assertEquals("Thunderstorm with heavy hail", WeatherCodes.describe(99))
    }

    @Test
    fun `unknown codes fall back to a plain label instead of crashing`() {
        assertEquals("Unknown", WeatherCodes.describe(-1))
        assertEquals("Unknown", WeatherCodes.describe(12345))
    }
}
