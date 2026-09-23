package com.shortcutalter.app.platform.actions

/** Pure formatting logic split out of the actions that use it so it's unit-testable without a Context. */
object PhoneNumbers {
    /** Keeps digits and a single leading '+', dropping spaces/dashes/parentheses users tend to paste in. */
    fun sanitize(raw: String): String {
        val trimmed = raw.trim()
        val plus = if (trimmed.startsWith("+")) "+" else ""
        return plus + trimmed.filter { it.isDigit() }
    }
}
