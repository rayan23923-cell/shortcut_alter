package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/** Versioned JSON format for stored notification rules — same shape/reasoning as [NfcTagBindingCodec]. */
object NotificationRuleCodec {
    const val FORMAT_VERSION = 1

    @Serializable
    private data class Envelope(val version: Int, val rules: List<NotificationRule>)

    fun encode(rules: List<NotificationRule>): String =
        ShortcutCodec.json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, rules))

    fun decode(text: String): List<NotificationRule> {
        val envelope = ShortcutCodec.json.decodeFromString(Envelope.serializer(), text)
        require(envelope.version <= FORMAT_VERSION) { "Unsupported notification rule format version ${envelope.version}" }
        return envelope.rules
    }
}
