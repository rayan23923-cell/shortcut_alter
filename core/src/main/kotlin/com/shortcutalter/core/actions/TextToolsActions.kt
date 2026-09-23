package com.shortcutalter.core.actions

import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

/**
 * Phase 7 of docs/IOS_SHORTCUTS_PARITY.md: text tools with no platform dependency
 * (regex, Base64, URL encoding, loose extraction) — all plain JDK, so these live in
 * `:core` next to the rest of the text actions rather than needing an Android
 * `Context` like the app's platform action files do.
 */
object TextToolsActions {

    val matchRegex = actionHandler(
        ActionDefinition(
            "text.match_regex", "Match Text", ActionCategory.TEXT,
            "Finds every match of a regular expression in the text, as a list.",
            listOf(
                ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}"),
                ParamSpec("pattern", "Regular expression"),
            ),
        ),
    ) { input, _ ->
        val regex = try {
            Regex(input.text("pattern"))
        } catch (e: Exception) {
            throw ShortcutException("Invalid regular expression: ${e.message}")
        }
        Value.ListValue(regex.findAll(input.text("text")).map { Value.Text(it.value) }.toList())
    }

    val base64Encode = actionHandler(
        ActionDefinition(
            "text.base64_encode", "Base64 Encode", ActionCategory.TEXT, "Encodes text as Base64.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, _ -> Value.Text(Base64.getEncoder().encodeToString(input.text("text").toByteArray())) }

    val base64Decode = actionHandler(
        ActionDefinition(
            "text.base64_decode", "Base64 Decode", ActionCategory.TEXT, "Decodes Base64 text.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, _ ->
        try {
            Value.Text(Base64.getDecoder().decode(input.text("text")).decodeToString())
        } catch (e: IllegalArgumentException) {
            throw ShortcutException("That text isn't valid Base64")
        }
    }

    val urlEncode = actionHandler(
        ActionDefinition(
            "text.url_encode", "URL Encode", ActionCategory.TEXT, "Percent-encodes text for use in a URL.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, _ -> Value.Text(URLEncoder.encode(input.text("text"), "UTF-8")) }

    val urlDecode = actionHandler(
        ActionDefinition(
            "text.url_decode", "URL Decode", ActionCategory.TEXT, "Reverses percent-encoding in text.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, _ ->
        try {
            Value.Text(URLDecoder.decode(input.text("text"), "UTF-8"))
        } catch (e: IllegalArgumentException) {
            throw ShortcutException("That text isn't validly percent-encoded")
        }
    }

    /** Loose, "good enough" patterns — not RFC-perfect (a real email/URL grammar is
     * much larger), same tradeoff a phone-shaped shortcut action already makes
     * elsewhere in this app (see `PhoneNumbers.sanitize`). */
    val extract = actionHandler(
        ActionDefinition(
            "text.extract", "Extract from Text", ActionCategory.TEXT,
            "Pulls every URL, email address, or phone number out of free-form text, as a list.",
            listOf(
                ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}"),
                ParamSpec("kind", "Extract", ParamKind.CHOICE, "URLs", listOf("URLs", "Email Addresses", "Phone Numbers")),
            ),
        ),
    ) { input, _ ->
        val pattern = when (input.text("kind")) {
            "Email Addresses" -> EMAIL_PATTERN
            "Phone Numbers" -> PHONE_PATTERN
            else -> URL_PATTERN
        }
        Value.ListValue(pattern.findAll(input.text("text")).map { Value.Text(it.value) }.toList())
    }

    private val URL_PATTERN = Regex("""https?://\S+""")
    private val EMAIL_PATTERN = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val PHONE_PATTERN = Regex("""\+?[0-9][0-9()\-\s]{7,}[0-9]""")

    val all = listOf(matchRegex, base64Encode, base64Decode, urlEncode, urlDecode, extract)
}
