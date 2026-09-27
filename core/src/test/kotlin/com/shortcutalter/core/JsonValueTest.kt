package com.shortcutalter.core

import com.shortcutalter.core.engine.JsonValue
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JsonValueTest {
    @Test
    fun `parses an object into a Dictionary`() {
        val value = JsonValue.parse("""{"name":"Ada","age":36,"active":true}""")
        val dict = value as Value.Dictionary
        assertEquals(Value.Text("Ada"), dict.entries["name"])
        assertEquals(Value.Number(36.0), dict.entries["age"])
        assertEquals(Value.Bool(true), dict.entries["active"])
    }

    @Test
    fun `parses nested objects and arrays`() {
        val value = JsonValue.parse("""{"user":{"city":"Riyadh"},"tags":["a","b"]}""")
        val dict = value as Value.Dictionary
        assertEquals(Value.Text("Riyadh"), (dict.entries["user"] as Value.Dictionary).entries["city"])
        assertEquals(Value.ListValue(listOf(Value.Text("a"), Value.Text("b"))), dict.entries["tags"])
    }

    @Test
    fun `parses a top-level array into a ListValue`() {
        assertEquals(Value.ListValue(listOf(Value.Number(1.0), Value.Number(2.0))), JsonValue.parse("[1, 2]"))
    }

    @Test
    fun `null becomes Empty`() {
        val value = JsonValue.parse("""{"x":null}""") as Value.Dictionary
        assertEquals(Value.Empty, value.entries["x"])
    }

    @Test
    fun `invalid JSON is a user-facing error, not a raw parser exception`() {
        assertFailsWith<ShortcutException> { JsonValue.parse("not json") }
    }

    @Test
    fun `dictionaries round-trip back to equivalent JSON`() {
        val original = """{"a":1,"b":"two","c":[true,false]}"""
        val roundTripped = JsonValue.toJson(JsonValue.parse(original))
        assertEquals(JsonValue.parse(original), JsonValue.parse(roundTripped))
    }
}
