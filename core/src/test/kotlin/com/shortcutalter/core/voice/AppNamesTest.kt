package com.shortcutalter.core.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppNamesTest {
    private val apps = listOf("حصن المسلم", "يوتيوب", "واتساب", "تويتر", "الآلة الحاسبة")

    @Test
    fun `a misheard name finds the installed app`() {
        assertEquals("حصن المسلم", AppNames.closest("حسن المسلم", apps))
        assertEquals("حصن المسلم", AppNames.closest("تطبيق حسن المسلم", apps))
        assertEquals("الآلة الحاسبة", AppNames.closest("الالة الحاسبه", apps))
    }

    @Test
    fun `other words do not open an app`() {
        assertNull(AppNames.closest("شغل الفلاش", apps))
        assertNull(AppNames.closest("تم", apps))
        assertNull(AppNames.closest("تيك توك", apps))
    }
}
