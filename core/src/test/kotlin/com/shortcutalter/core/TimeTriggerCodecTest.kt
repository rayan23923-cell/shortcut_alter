package com.shortcutalter.core

import com.shortcutalter.core.model.TimeTrigger
import com.shortcutalter.core.model.TimeTriggerCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TimeTriggerCodecTest {
    @Test
    fun `round-trips time triggers`() {
        val original = listOf(
            TimeTrigger(id = "s1", shortcutId = "s1", hour = 7, minute = 30),
            TimeTrigger(id = "s2", shortcutId = "s2", hour = 22, minute = 0, enabled = false),
        )
        assertEquals(original, TimeTriggerCodec.decode(TimeTriggerCodec.encode(original)))
    }

    @Test
    fun `rejects a future format version`() {
        assertFailsWith<IllegalArgumentException> {
            TimeTriggerCodec.decode("""{"version":99,"triggers":[]}""")
        }
    }
}
