package com.shortcutalter.app.platform.actions

import kotlin.test.Test
import kotlin.test.assertEquals

class BrightnessLevelTest {
    @Test
    fun `maps percent to the 0-255 Android brightness range`() {
        assertEquals(0, BrightnessLevel.fromPercent(0.0))
        assertEquals(255, BrightnessLevel.fromPercent(100.0))
        assertEquals(128, BrightnessLevel.fromPercent(50.0))
    }

    @Test
    fun `rounds instead of truncating`() {
        // 10% of 255 = 25.5, which should round up to 26, not truncate to 25.
        assertEquals(26, BrightnessLevel.fromPercent(10.0))
    }

    @Test
    fun `clamps out-of-range input rather than overflowing`() {
        assertEquals(0, BrightnessLevel.fromPercent(-50.0))
        assertEquals(255, BrightnessLevel.fromPercent(150.0))
    }
}
