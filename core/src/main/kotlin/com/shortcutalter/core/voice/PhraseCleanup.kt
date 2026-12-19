package com.shortcutalter.core.voice

import kotlin.math.min

/**
 * Text clean-up for spoken or typed commands before they are matched against shortcut
 * names. Speech recognizers (and people) repeat themselves: "الطقس الطقس", "افتح الطقس
 * افتح الطقس", "هلاااا". [collapseRepeats] folds those back to one copy so the matcher
 * compares the name the person meant, not the stutter around it.
 *
 * [tokenMatchCount] is the word-level fuzzy step: it counts how many words of a name
 * appear in the command, in any order, each allowed a small spelling slip, so "شغل
 * اختصار طقس اليوم" still finds "طقس اليوم" and "report weather" finds "Weather Report".
 */
object PhraseCleanup {
    private val whitespace = Regex("\\s+")

    /** Folds stretched letters (3 or more of the same letter in a row) to one, then drops
     * a word or a run of up to [maxGram] words that repeats right after itself. */
    fun collapseRepeats(text: String, maxGram: Int = 4, fold: (String) -> String = { it.lowercase() }): String {
        val stretched = collapseStretchedLetters(text.trim())
        var tokens = stretched.split(whitespace).filter { it.isNotEmpty() }
        var changed = true
        while (changed) {
            changed = false
            for (n in maxGram downTo 1) {
                val out = ArrayList<String>(tokens.size)
                var i = 0
                while (i < tokens.size) {
                    out += tokens[i]
                    i++
                    // After emitting n tokens, skip any immediate repeat of the last n.
                    if (out.size >= n) {
                        while (i + n <= tokens.size && sameRun(out, out.size - n, tokens, i, n, fold)) {
                            i += n
                            changed = true
                        }
                    }
                }
                tokens = out
            }
        }
        return tokens.joinToString(" ")
    }

    private fun sameRun(a: List<String>, aFrom: Int, b: List<String>, bFrom: Int, n: Int, fold: (String) -> String): Boolean {
        for (k in 0 until n) if (fold(a[aFrom + k]) != fold(b[bFrom + k])) return false
        return true
    }

    /** "هلاااا" -> "هلا", "yesss" -> "yes": runs of 3+ identical letters become one.
     * Two in a row are left alone (real words have them: "Lights Off", "الله"). */
    fun collapseStretchedLetters(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            var j = i
            while (j < text.length && text[j] == c) j++
            val run = j - i
            if (run >= 3 && c.isLetter()) sb.append(c) else sb.append(text, i, j)
            i = j
        }
        return sb.toString()
    }

    /**
     * How many of [name]'s words have a counterpart in [query] (order ignored, each query
     * word used once), or -1 if any of the name's words is missing. Words are compared after
     * [fold] (the language pack's spelling folding) and with a leading Arabic "ال" ignored,
     * within a small per-word edit budget.
     */
    fun tokenMatchCount(query: String, name: String, fold: (String) -> String, extraBudget: Int = 0): Int {
        val q = words(query, fold).toMutableList()
        val n = words(name, fold)
        if (n.isEmpty() || q.isEmpty()) return -1
        var matched = 0
        for (word in n) {
            val budget = wordBudget(word.length) + extraBudget
            var bestIndex = -1
            var bestDistance = Int.MAX_VALUE
            q.forEachIndexed { index, candidate ->
                val d = levenshtein(word, candidate)
                if (d <= budget && d < bestDistance) {
                    bestDistance = d
                    bestIndex = index
                }
            }
            if (bestIndex < 0) return -1
            q.removeAt(bestIndex)
            matched++
        }
        return matched
    }

    private fun words(text: String, fold: (String) -> String): List<String> =
        text.split(whitespace).map { stripArticle(fold(it)) }.filter { it.isNotEmpty() }

    /** "الطقس" and "طقس" are the same word for matching. */
    fun stripArticle(word: String): String =
        if (word.length > 3 && (word.startsWith("ال") || word.startsWith("لل"))) word.substring(2) else word

    /** Short words must match exactly; longer ones forgive one slip, long ones two. */
    fun wordBudget(length: Int): Int = when {
        length <= 3 -> 0
        length <= 6 -> 1
        else -> 2
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = min(min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost)
            }
            val t = previous
            previous = current
            current = t
        }
        return previous[b.length]
    }
}
