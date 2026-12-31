package com.shortcutalter.app.wake

import com.shortcutalter.core.voice.ArabicFold

/**
 * Finds the assistant's name in what TinyASR wrote. Spelling is forgiven: "رايان", "ريّان",
 * "يا ريان", "وريان" and "ريان،" all count. In a name of four letters or more one letter
 * may be added ("رايان"), in five or more also missing, never swapped: a swap turns "ريان" into "ريال".
 */
class NameSpotter(name: String) {
    private val target = key(name)

    /** The words after the name when it is there ("" for the name alone); null when it isn't. */
    fun find(text: String): String? {
        val words = text.split(Regex("[\\s،,.؟?!:؛;]+")).filter { it.isNotBlank() }
        val at = words.indexOfFirst(::isName)
        if (at < 0) return null
        // "ريان، ريان": calling twice is still just the name.
        return words.drop(at + 1).dropWhile(::isName).joinToString(" ")
    }

    private fun isName(w: String): Boolean {
        val k = key(w)
        return listOf(k, k.removePrefix("يا"), k.removePrefix("و")).any { it.isNotEmpty() && matches(it) }
    }

    private fun matches(word: String): Boolean =
        word == target ||
            target.length >= 4 && oneAdded(word, target) ||
            // A letter missing only from longer names: "ريان" short of one is "ران" or "رين".
            target.length >= 5 && oneAdded(target, word)

    private companion object {
        fun key(s: String) = ArabicFold.fold(s).replace(" ", "").lowercase()

        /** [long] is [short] with one letter more. */
        fun oneAdded(long: String, short: String): Boolean {
            if (long.length != short.length + 1) return false
            for (i in long.indices) if (long.removeRange(i, i + 1) == short) return true
            return false
        }
    }
}
