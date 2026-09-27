package com.shortcutalter.app.platform.actions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppNameMatcherTest {
    private val labels = listOf("WhatsApp Business", "WhatsApp", "YouTube")

    @Test
    fun `an exact label wins over an earlier partial match`() {
        assertEquals(1, AppNameMatcher.bestMatch(labels, "whatsapp"))
    }

    @Test
    fun `falls back to the first partial match`() {
        assertEquals(2, AppNameMatcher.bestMatch(labels, "tube"))
    }

    @Test
    fun `no match or a blank query gives null`() {
        assertNull(AppNameMatcher.bestMatch(labels, "Telegram"))
        assertNull(AppNameMatcher.bestMatch(labels, "   "))
    }
}
