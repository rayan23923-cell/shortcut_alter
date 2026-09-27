package com.shortcutalter.core

import com.shortcutalter.core.model.Task
import com.shortcutalter.core.model.TaskCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TaskCodecTest {
    @Test
    fun `round-trips tasks, done and not`() {
        val original = listOf(
            Task(id = "t1", text = "Call the dentist", done = false, createdAt = 1000L),
            Task(id = "t2", text = "اشرب مي", done = true, createdAt = 2000L),
        )
        assertEquals(original, TaskCodec.decode(TaskCodec.encode(original)))
    }

    @Test
    fun `rejects a future format version`() {
        assertFailsWith<IllegalArgumentException> {
            TaskCodec.decode("""{"version":99,"tasks":[]}""")
        }
    }
}
