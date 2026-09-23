package com.shortcutalter.app.data

import kotlin.test.Test
import kotlin.test.assertEquals

class ExportFileNameTest {
    @Test
    fun `keeps letters, digits, spaces, hyphens and underscores`() {
        assertEquals("My Shortcut-1_test", ExportFileName.sanitize("My Shortcut-1_test"))
    }

    @Test
    fun `strips path separators and other punctuation that would break a filename`() {
        // Unsafe characters (including every '.' and '/') are dropped outright, not replaced
        // with a separator — the letters around them just end up concatenated.
        assertEquals("evilnamejson", ExportFileName.sanitize("../evil/../name?.json"))
    }

    @Test
    fun `falls back to a default name when nothing safe is left`() {
        assertEquals("Shortcut", ExportFileName.sanitize(""))
        assertEquals("Shortcut", ExportFileName.sanitize("???"))
        assertEquals("Shortcut", ExportFileName.sanitize("   "))
    }
}
