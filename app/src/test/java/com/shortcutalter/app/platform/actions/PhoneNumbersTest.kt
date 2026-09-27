package com.shortcutalter.app.platform.actions

import kotlin.test.Test
import kotlin.test.assertEquals

class PhoneNumbersTest {
    @Test
    fun `strips formatting punctuation but keeps digits and a leading plus`() {
        assertEquals("+15551234567", PhoneNumbers.sanitize("+1 (555) 123-4567"))
        assertEquals("5551234567", PhoneNumbers.sanitize("555.123.4567"))
        assertEquals("", PhoneNumbers.sanitize("   "))
        assertEquals("+1", PhoneNumbers.sanitize("+1"))
    }

    @Test
    fun `a plus in the middle of the number is dropped, not just a leading one`() {
        // Only a genuinely leading '+' is preserved; a stray one elsewhere is noise, not a country code.
        assertEquals("155512345", PhoneNumbers.sanitize("1+555-12345"))
    }
}
