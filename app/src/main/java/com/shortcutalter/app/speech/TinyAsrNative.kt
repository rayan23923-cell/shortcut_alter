package com.shortcutalter.app.speech

/** The Rust bridge in `tools/tinyasr`. Handles are raw pointers: use them only through [TinyAsrEngine]. */
internal object TinyAsrNative {
    /** False on phones the library isn't built for (it is arm64 only). */
    val available: Boolean by lazy { runCatching { System.loadLibrary("wamid_tinyasr") }.isSuccess }

    external fun load(asrPath: String, vadPath: String): Long
    external fun free(models: Long)

    /** Starts one take in dialect [lang], leaning towards [phrases]. */
    external fun begin(models: Long, lang: String, phrases: Array<String>, lowCpu: Boolean): Long

    /** Feeds [count] samples of 16 kHz mono; the answer is read by [TinyAsrUpdate.read]. */
    external fun push(take: Long, pcm: ShortArray, count: Int): String

    /** Decodes everything heard once more, with its full context. */
    external fun finish(take: Long): String
    external fun end(take: Long)
}
