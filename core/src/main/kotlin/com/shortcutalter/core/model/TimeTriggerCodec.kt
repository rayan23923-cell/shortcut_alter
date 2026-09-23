package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/** Versioned JSON format for stored time triggers — same shape/reasoning as [ShortcutCodec]. */
object TimeTriggerCodec {
    const val FORMAT_VERSION = 1

    @Serializable
    private data class Envelope(val version: Int, val triggers: List<TimeTrigger>)

    fun encode(triggers: List<TimeTrigger>): String =
        ShortcutCodec.json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, triggers))

    fun decode(text: String): List<TimeTrigger> {
        val envelope = ShortcutCodec.json.decodeFromString(Envelope.serializer(), text)
        require(envelope.version <= FORMAT_VERSION) { "Unsupported time trigger format version ${envelope.version}" }
        return envelope.triggers
    }
}
