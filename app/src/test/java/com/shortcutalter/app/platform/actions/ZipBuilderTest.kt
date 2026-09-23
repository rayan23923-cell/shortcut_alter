package com.shortcutalter.app.platform.actions

import com.shortcutalter.core.engine.ShortcutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ZipBuilderTest {
    @Test
    fun `round-trips a single text entry`() {
        val zipped = ZipBuilder.singleEntry("note.txt", "hello world")
        assertEquals("hello world", ZipBuilder.firstEntryText(zipped))
    }

    @Test
    fun `preserves unicode content`() {
        val zipped = ZipBuilder.singleEntry("note.txt", "héllo ⚡ world")
        assertEquals("héllo ⚡ world", ZipBuilder.firstEntryText(zipped))
    }

    @Test
    fun `an empty archive is a clear user-facing error`() {
        val emptyZip = java.io.ByteArrayOutputStream().also { out ->
            java.util.zip.ZipOutputStream(out).close()
        }.toByteArray()
        assertFailsWith<ShortcutException> { ZipBuilder.firstEntryText(emptyZip) }
    }

    @Test
    fun `garbage bytes are a clear user-facing error, not a raw parser crash`() {
        assertFailsWith<ShortcutException> { ZipBuilder.firstEntryText("not a zip file".toByteArray()) }
    }
}
