package com.shortcutalter.core.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull

/**
 * Converts between arbitrary JSON text and [Value] (object → [Value.Dictionary], array
 * → [Value.ListValue], everything else → the matching scalar [Value]) — with no fixed
 * schema, since a shortcut's input JSON (an API response, say) isn't known ahead of
 * time. This is what makes [com.shortcutalter.core.model.ActionDefinition]-based JSON
 * actions possible without generating Kotlin classes per API shape.
 */
object JsonValue {
    private val json = Json { ignoreUnknownKeys = true }

    /** Throws [ShortcutException] (not a raw parser exception) on invalid JSON, since
     * this runs from inside a shortcut step and needs a user-facing message. */
    fun parse(text: String): Value = try {
        fromElement(json.parseToJsonElement(text))
    } catch (e: Exception) {
        throw ShortcutException("That text isn't valid JSON")
    }

    fun toJson(value: Value): String = toElement(value).toString()

    private fun fromElement(element: JsonElement): Value = when (element) {
        is JsonNull -> Value.Empty
        is JsonObject -> Value.Dictionary(element.mapValues { (_, v) -> fromElement(v) })
        is JsonArray -> Value.ListValue(element.map { fromElement(it) })
        is JsonPrimitive -> when {
            !element.isString && element.booleanOrNull != null -> Value.Bool(element.boolean)
            !element.isString && element.doubleOrNull != null -> Value.Number(element.double)
            else -> Value.Text(element.content)
        }
    }

    private fun toElement(value: Value): JsonElement = when (value) {
        Value.Empty -> JsonNull
        is Value.Text -> JsonPrimitive(value.text)
        is Value.Number -> JsonPrimitive(value.number)
        is Value.Bool -> JsonPrimitive(value.value)
        is Value.Image -> JsonPrimitive(value.uri)
        is Value.ListValue -> buildJsonArray { value.items.forEach { add(toElement(it)) } }
        is Value.Dictionary -> buildJsonObject { value.entries.forEach { (key, v) -> put(key, toElement(v)) } }
    }
}
