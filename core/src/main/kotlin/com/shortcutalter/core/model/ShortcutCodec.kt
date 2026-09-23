package com.shortcutalter.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Versioned JSON format used for storage and for sharing shortcuts between users. */
object ShortcutCodec {
    const val FORMAT_VERSION = 1

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    @Serializable
    private data class Envelope(val version: Int, val shortcuts: List<Shortcut>)

    fun encode(shortcuts: List<Shortcut>): String =
        json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, shortcuts))

    fun decode(text: String): List<Shortcut> {
        val envelope = json.decodeFromString(Envelope.serializer(), text)
        require(envelope.version <= FORMAT_VERSION) {
            "Unsupported shortcut format version ${envelope.version}"
        }
        return envelope.shortcuts
    }
}
