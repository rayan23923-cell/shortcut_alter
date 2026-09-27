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

    @Test
    fun `round-trips multi-app rules`() {
        val original = listOf(
            NotificationRule(id = "r1", shortcutId = "s1", appPackages = listOf("com.whatsapp", "org.telegram.messenger")),
        )
        assertEquals(original, NotificationRuleCodec.decode(NotificationRuleCodec.encode(original)))
    }

    @Test
    fun `effective packages falls back to the legacy single field`() {
        val legacy = NotificationRule(id = "r1", shortcutId = "s1", appPackage = "com.whatsapp")
        assertEquals(listOf("com.whatsapp"), legacy.effectiveAppPackages)

        val migrated = NotificationRule(id = "r2", shortcutId = "s2", appPackages = listOf("com.whatsapp", "org.telegram.messenger"))
        assertEquals(listOf("com.whatsapp", "org.telegram.messenger"), migrated.effectiveAppPackages)

        val unfiltered = NotificationRule(id = "r3", shortcutId = "s3")
        assertEquals(emptyList(), unfiltered.effectiveAppPackages)
    }
}
