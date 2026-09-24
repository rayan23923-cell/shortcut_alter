package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/** Versioned JSON format for stored notes — same shape/reasoning as [NfcTagBindingCodec]. */
object NoteCodec {
    const val FORMAT_VERSION = 1

    @Serializable
    private data class Envelope(val version: Int, val notes: List<Note>)

    fun encode(notes: List<Note>): String =
        ShortcutCodec.json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, notes))

    fun decode(text: String): List<Note> {
        val envelope = ShortcutCodec.json.decodeFromString(Envelope.serializer(), text)
        require(envelope.version <= FORMAT_VERSION) { "Unsupported note format version ${envelope.version}" }
        return envelope.notes
    }
}
