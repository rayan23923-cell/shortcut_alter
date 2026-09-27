package com.shortcutalter.core.actions

import com.shortcutalter.core.engine.JsonValue
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/**
 * Phase 6 of docs/IOS_SHORTCUTS_PARITY.md: structured (JSON-shaped) data as a first-
 * class [Value], closing the gap that left `web.get_contents`' response an opaque
 * text blob no later step could actually use.
 */
object DataActions {

    val parseJson = actionHandler(
        ActionDefinition(
            "data.parse_json", "Get Dictionary from JSON", ActionCategory.DATA,
            "Parses JSON text into a dictionary (or list) later steps can read fields from.",
            listOf(ParamSpec("json", "JSON Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, _ ->
        val value = input.value("json")
        // A single {{token}} referencing a prior Dictionary/ListValue result passes
        // through typed (see Interpolator) — no need to round-trip it through text.
        if (value is Value.Dictionary || value is Value.ListValue) value else JsonValue.parse(value.asText())
    }

    val getValue = actionHandler(
        ActionDefinition(
            "data.get_value", "Get Dictionary Value", ActionCategory.DATA,
            "Reads one field from a dictionary by key (dot-separated for nested fields, e.g. \"user.address.city\"; a number segment indexes into a list).",
            listOf(
                ParamSpec("dictionary", "Dictionary", default = "{{input}}"),
                ParamSpec("key", "Key"),
            ),
        ),
    ) { input, _ ->
        val root = input.value("dictionary").let {
            if (it is Value.Dictionary || it is Value.ListValue) it else JsonValue.parse(it.asText())
        }
        getPath(root, input.text("key"))
    }

    val setValue = actionHandler(
        ActionDefinition(
            "data.set_value", "Set Dictionary Value", ActionCategory.DATA,
            "Builds a dictionary from \"key=value\" pairs, one per line.",
            listOf(ParamSpec("entries", "Entries — one per line, key=value", ParamKind.MULTILINE)),
        ),
    ) { input, _ ->
        Value.Dictionary(
            input.text("entries").lines()
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val index = line.indexOf('=')
                    if (index <= 0) null else line.substring(0, index).trim() to line.substring(index + 1).trim()
                }
                .associate { (key, value) -> key to Value.Text(value) },
        )
    }

    /** Missing keys/out-of-range indices resolve to [Value.Empty] rather than
     * throwing — the same "forgiving, chainable" choice [com.shortcutalter.core.engine.Interpolator]
     * makes for an unknown variable. */
    private fun getPath(root: Value, path: String): Value {
        var current = root
        if (path.isBlank()) return current
        for (segment in path.split('.')) {
            current = when (val c = current) {
                is Value.Dictionary -> c.entries[segment] ?: Value.Empty
                is Value.ListValue -> segment.toIntOrNull()?.let { c.items.getOrNull(it) } ?: Value.Empty
                else -> Value.Empty
            }
        }
        return current
    }

    val all = listOf(parseJson, getValue, setValue)
}
