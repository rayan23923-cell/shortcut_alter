package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/** Versioned JSON format for stored NFC tag bindings — same shape/reasoning as [ShortcutCodec]. */
object NfcTagBindingCodec {
    const val FORMAT_VERSION = 1

    @Serializable
    private data class Envelope(val version: Int, val bindings: List<NfcTagBinding>)

    fun encode(bindings: List<NfcTagBinding>): String =
        ShortcutCodec.json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, bindings))

    fun decode(text: String): List<NfcTagBinding> {
        val envelope = ShortcutCodec.json.decodeFromString(Envelope.serializer(), text)
        require(envelope.version <= FORMAT_VERSION) { "Unsupported NFC tag binding format version ${envelope.version}" }
        return envelope.bindings
    }
}
