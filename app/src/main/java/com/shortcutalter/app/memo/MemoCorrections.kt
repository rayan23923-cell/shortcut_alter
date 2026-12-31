package com.shortcutalter.app.memo

import com.shortcutalter.core.memo.MemoText
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * How the user corrected memo words, newest last: offered first when the same word is heard again, and
 * given to the recogniser as words to expect. Stays on the phone.
 */
class MemoCorrections(private val file: File) {
    private val format = ListSerializer(ListSerializer(String.serializer()))
    private val pairs: MutableList<Pair<String, String>> by lazy {
        runCatching { Json.decodeFromString(format, file.readText()).filter { it.size == 2 }.map { it[0] to it[1] } }.getOrDefault(emptyList()).toMutableList()
    }

    @Synchronized
    fun add(heard: String, corrected: String) {
        val pair = MemoText.bare(heard) to MemoText.bare(corrected)
        if (pair.first.isEmpty() || pair.second.isEmpty()) return
        pairs.remove(pair)
        // Put back to what was heard: the correction was the mistake.
        if (pair.first == pair.second) pairs.removeAll { it.first == pair.first } else pairs += pair
        while (pairs.size > MOST) pairs.removeAt(0)
        runCatching { file.writeText(Json.encodeToString(format, pairs.map { listOf(it.first, it.second) })) }
    }

    /** What each word heard was corrected to, newest first. */
    @Synchronized
    fun learned(): Map<String, List<String>> = pairs.asReversed().groupBy({ it.first }, { it.second })

    /** Newest first; short words are left out, they would be heard everywhere. */
    @Synchronized
    fun words(): List<String> = pairs.asReversed().map { it.second }.filter { it.length >= 4 }.distinct()

    private companion object {
        const val MOST = 500
    }
}
