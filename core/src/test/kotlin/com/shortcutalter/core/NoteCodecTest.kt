package com.shortcutalter.core

import com.shortcutalter.core.model.Note
import com.shortcutalter.core.model.NoteCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NoteCodecTest {
    @Test
    fun `round-trips notes`() {
        val original = listOf(
            Note(id = "n1", text = "Buy milk", createdAt = 1000L),
            Note(id = "n2", text = "اليوم يوم مهم", createdAt = 2000L),
        )
        assertEquals(original, NoteCodec.decode(NoteCodec.encode(original)))
    }

    @Test
    fun `rejects a future format version`() {
        assertFailsWith<IllegalArgumentException> {
            NoteCodec.decode("""{"version":99,"notes":[]}""")
        }
    }
}
