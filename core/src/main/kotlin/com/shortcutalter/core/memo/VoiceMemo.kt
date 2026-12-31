package com.shortcutalter.core.memo

import com.shortcutalter.core.model.ShortcutCodec
import kotlinx.serialization.Serializable

/** Another way the recogniser could have written a word, and how likely it found it (0 to 1). */
@Serializable
data class Alternative(val text: String, val chance: Float)

/** A word of a memo with where it is in the recording (ms). [join]: no space goes before it. */
@Serializable
data class MemoWord(
    val text: String,
    val start: Int,
    val end: Int,
    val join: Boolean = false,
    val alternatives: List<Alternative> = emptyList(),
    /** What the recogniser wrote, once the user has changed it. */
    val heard: String? = null,
)

/** A recording as text. [language]: the recogniser's code it was heard in. */
@Serializable
data class VoiceMemo(val language: String, val words: List<MemoWord>) {
    val text: String get() = paragraphs().joinToString("\n") { p -> textOf(words.subList(p.first, p.last + 1)) }

    /** Word ranges that read as one paragraph: split where the speaker paused, and a long one at a sentence's end. */
    fun paragraphs(): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var from = 0
        for (i in words.indices) {
            val next = words.getOrNull(i + 1)
            val long = i - from + 1 >= LONG_PARAGRAPH && MemoText.endsSentence(words[i].text)
            if (next == null || next.start - words[i].end >= PAUSE_MS || long) {
                out += from..i
                from = i + 1
            }
        }
        return out
    }

    companion object {
        const val PAUSE_MS = 2_500
        const val LONG_PARAGRAPH = 40

        fun textOf(words: List<MemoWord>): String = buildString {
            words.forEachIndexed { i, w ->
                if (i > 0 && !w.join) append(' ')
                append(w.text)
            }
        }
    }
}

/** How a memo's text is kept beside its recording. */
object VoiceMemoCodec {
    const val FORMAT_VERSION = 1

    @Serializable
    private data class Envelope(val version: Int, val memo: VoiceMemo)

    fun encode(memo: VoiceMemo): String = ShortcutCodec.json.encodeToString(Envelope.serializer(), Envelope(FORMAT_VERSION, memo))

    fun decode(text: String): VoiceMemo {
        val envelope = ShortcutCodec.json.decodeFromString(Envelope.serializer(), text)
        require(envelope.version <= FORMAT_VERSION) { "Unsupported memo format version ${envelope.version}" }
        return envelope.memo
    }
}
