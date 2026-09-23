package com.shortcutalter.core.engine

/**
 * Resolves `{{name}}` placeholders in parameter text.
 *
 * If a parameter consists of exactly one placeholder, the variable's typed [Value]
 * is passed through unchanged (so lists and numbers survive); otherwise the
 * placeholders are substituted as text. Unknown variables resolve to empty.
 */
object Interpolator {
    private val TOKEN = Regex("""\{\{\s*([A-Za-z_][A-Za-z0-9_]*)\s*\}\}""")

    fun resolve(raw: String, lookup: (String) -> Value?): Value {
        val single = TOKEN.matchEntire(raw.trim())
        if (single != null) return lookup(single.groupValues[1]) ?: Value.Empty
        if (!raw.contains("{{")) return Value.Text(raw)
        return Value.Text(TOKEN.replace(raw) { lookup(it.groupValues[1])?.asText().orEmpty() })
    }

    fun referencedVariables(raw: String): Set<String> =
        TOKEN.findAll(raw).map { it.groupValues[1] }.toSet()
}
