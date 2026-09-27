package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/** Versioned JSON format for stored tasks — same shape/reasoning as [NfcTagBindingCodec]. */
object TaskCodec {
    const val FORMAT_VERSION = 1

    @Serializable
    private data class Envelope(val version: Int, val tasks: List<Task>)

    fun encode(tasks: List<Task>): String =
        ShortcutCodec.json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, tasks))

    fun decode(text: String): List<Task> {
        val envelope = ShortcutCodec.json.decodeFromString(Envelope.serializer(), text)
        require(envelope.version <= FORMAT_VERSION) { "Unsupported task format version ${envelope.version}" }
        return envelope.tasks
    }
}
