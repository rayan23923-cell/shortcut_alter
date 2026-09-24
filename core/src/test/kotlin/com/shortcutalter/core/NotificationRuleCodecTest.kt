package com.shortcutalter.core

import com.shortcutalter.core.model.NotificationRule
import com.shortcutalter.core.model.NotificationRuleCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NotificationRuleCodecTest {
    @Test
    fun `round-trips notification rules, filters included or omitted`() {
        val original = listOf(
            NotificationRule(id = "r1", shortcutId = "s1", appPackage = "com.whatsapp", keyword = "code"),
            NotificationRule(id = "r2", shortcutId = "s2"),
        )
        assertEquals(original, NotificationRuleCodec.decode(NotificationRuleCodec.encode(original)))
    }

    @Test
    fun `rejects a future format version`() {
        assertFailsWith<IllegalArgumentException> {
            NotificationRuleCodec.decode("""{"version":99,"rules":[]}""")
        }
    }
}
