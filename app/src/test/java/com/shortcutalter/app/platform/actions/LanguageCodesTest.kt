package com.shortcutalter.app.platform.actions

import com.shortcutalter.core.engine.ShortcutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LanguageCodesTest {
    @Test
    fun `an ISO code or BCP-47 tag resolves directly`() {
        assertEquals("en", LanguageCodes.resolve("en"))
        assertEquals("ar", LanguageCodes.resolve("AR"))
    }

    @Test
    fun `a common English or Arabic language name resolves to its code`() {
        assertEquals("en", LanguageCodes.resolve("English"))
        assertEquals("ar", LanguageCodes.resolve("العربية"))
        assertEquals("fr", LanguageCodes.resolve("french"))
        assertEquals("tr", LanguageCodes.resolve("التركية"))
    }

    @Test
    fun `an unsupported or unrecognized language fails clearly`() {
        assertFailsWith<ShortcutException> { LanguageCodes.resolve("Klingon") }
        assertFailsWith<ShortcutException> { LanguageCodes.resolve("") }
    }
}
