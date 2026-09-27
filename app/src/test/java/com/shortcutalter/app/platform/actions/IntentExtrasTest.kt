package com.shortcutalter.app.platform.actions

import kotlin.test.Test
import kotlin.test.assertEquals

class IntentExtrasTest {
    @Test
    fun `parses one key=value pair per line`() {
        assertEquals(
            listOf("mode" to "dark", "count" to "3"),
            IntentExtras.parse("mode=dark\ncount=3"),
        )
    }

    @Test
    fun `trims whitespace around key and value`() {
        assertEquals(listOf("key" to "value"), IntentExtras.parse("  key  =  value  "))
    }

    @Test
    fun `only the first equals sign splits a line, so a value may contain one`() {
        assertEquals(listOf("query" to "a=b=c"), IntentExtras.parse("query=a=b=c"))
    }

    @Test
    fun `skips blank lines and lines with no equals sign`() {
        assertEquals(listOf("key" to "value"), IntentExtras.parse("\nkey=value\nnotakeyvalue\n   \n"))
    }

    @Test
    fun `a line starting with equals has no key, so it is skipped`() {
        assertEquals(emptyList(), IntentExtras.parse("=novalue"))
    }

    @Test
    fun `empty input produces no extras`() {
        assertEquals(emptyList(), IntentExtras.parse(""))
    }
}
