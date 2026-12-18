package com.shortcutalter.core.engine

/** Typed data flowing between actions (the "magic variable" content in iOS Shortcuts). */
sealed interface Value {
    data object Empty : Value
    data class Text(val text: String) : Value
    data class Number(val number: Double) : Value
    data class Bool(val value: Boolean) : Value
    data class ListValue(val items: List<Value>) : Value

    /**
     * An image, referenced by URI (typically a `content://` URI from a platform action's
     * FileProvider) rather than raw bytes — keeps :core free of any image-decoding
     * dependency and Value cheap to pass/copy. Not persisted: like every other Value,
     * this lives only for the duration of one run (see ExecutionContext); a shortcut
     * definition never stores one, only ActionStep.params strings do.
     */
    data class Image(val uri: String) : Value

    /**
     * A JSON object — the piece that was missing to make `data.parse_json`-style
     * actions (parsing `web.get_contents`' response, say) actually useful inside a
     * shortcut, rather than leaving JSON as an opaque blob of [Text]. Built and read
     * by [JsonValue], not constructed by hand elsewhere.
     */
    data class Dictionary(val entries: Map<String, Value>) : Value

    fun asText(): String = when (this) {
        Empty -> ""
        is Text -> text
        is Number -> formatNumber(number)
        is Bool -> value.toString()
        is ListValue -> items.joinToString("\n") { it.asText() }
        is Image -> uri
        is Dictionary -> JsonValue.toJson(this)
    }

    fun asNumber(): Double? = when (this) {
        is Number -> number
        is Bool -> if (value) 1.0 else 0.0
        is Text -> text.trim().toDoubleOrNull()
        else -> null
    }

    fun asList(): List<Value> = when (this) {
        Empty -> emptyList()
        is ListValue -> items
        else -> listOf(this)
    }

    fun isEmpty(): Boolean = when (this) {
        Empty -> true
        is Text -> text.isEmpty()
        is ListValue -> items.isEmpty()
        is Dictionary -> entries.isEmpty()
        else -> false
    }

    /**
     * True when showing this value would show nothing: [isEmpty], whitespace-only text,
     * or a list/dictionary whose contents are all blank. An image or a number never is.
     */
    fun isBlankResult(): Boolean = when (this) {
        Empty -> true
        is Text -> text.isBlank()
        is ListValue -> items.all { it.isBlankResult() }
        is Dictionary -> entries.values.all { it.isBlankResult() }
        else -> false
    }

    companion object {
        fun of(text: String): Value = Text(text)
        fun of(number: Double): Value = Number(number)

        fun formatNumber(n: Double): String =
            if (n.isFinite() && n == Math.rint(n) && kotlin.math.abs(n) < 1e15) n.toLong().toString()
            else n.toString()
    }
}
