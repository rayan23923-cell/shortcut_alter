package com.shortcutalter.core.memo

/** The words of a memo as text: what the recogniser reports, the choices for a word, and changing it. */
object MemoText {
    /** Reads one sentence as the native side writes it (see `memoNext` in tools/tinyasr): a line per word. */
    fun read(report: String): List<MemoWord> = report.split('\n').mapNotNull { line ->
        val f = line.split('\t')
        if (f.size < 4 || f[3].isBlank()) return@mapNotNull null
        val start = f[0].toIntOrNull() ?: return@mapNotNull null
        val end = f[1].toIntOrNull() ?: return@mapNotNull null
        val others = f.drop(4).chunked(2).mapNotNull { a -> a.getOrNull(1)?.toFloatOrNull()?.let { Alternative(a[0], it) } }
        MemoWord(f[3], start, maxOf(end, start), f[2] == "1", others)
    }

    /** [text] without the marks around it ("الفلاش،" is "الفلاش"). */
    fun bare(text: String): String = text.trim { !it.isLetterOrDigit() }

    fun endsSentence(text: String): Boolean = text.trimEnd('"', '»', '”').lastOrNull()?.let { it in SENTENCE_ENDS } == true

    /** [new] in the place of [old]'s letters: the marks around the old word stay, unless new ones were written. */
    fun replace(old: String, new: String): String {
        val word = new.trim().replace(Regex("\\s+"), " ")
        val core = bare(old)
        if (word.isEmpty() || core.isEmpty() || bare(word) != word) return word
        val at = old.indexOf(core)
        return old.substring(0, at) + word + old.substring(at + core.length)
    }

    /** One spelling for the hamza forms of alef, so أحمد and احمد count as one word heard. */
    private fun same(text: String) = bare(text).lowercase().map { if (it in "أإآٱ") 'ا' else it }.joinToString("")

    /**
     * Whether the recogniser itself wavered over [word]: other words together were about as likely.
     * A word the user wrote is never unsure.
     */
    fun isUnsure(word: MemoWord): Boolean {
        if (word.heard != null || word.alternatives.isEmpty()) return false
        val mine = same(word.text)
        return word.alternatives.filter { same(it.text) == mine }.sumOf { it.chance.toDouble() } < SURE
    }

    /**
     * What else the word at [index] may be, best first: how this user corrected the same word before ([learned]:
     * heard to corrected), then what the recogniser heard in its sound. Never the word as it stands.
     */
    fun choices(words: List<MemoWord>, index: Int, learned: Map<String, List<String>> = emptyMap(), limit: Int = 8): List<String> {
        val word = words[index]
        val now = bare(word.text)
        val before = words.getOrNull(index - 1)?.let { bare(it.text) }.orEmpty()
        val after = words.getOrNull(index + 1)?.let { bare(it.text) }.orEmpty()
        val heard = LinkedHashMap<String, Float>()
        for (a in word.alternatives) {
            val text = tidy(a.text, before, after) ?: continue
            heard[text] = (heard[text] ?: 0f) + a.chance
        }
        val byChance = heard.filterValues { it >= LEAST }.entries.sortedByDescending { it.value }.map { it.key }
        val first = listOfNotNull(word.heard?.let(::bare)) + learned[bare(word.heard ?: word.text)].orEmpty()
        return (first + byChance).filter { it.isNotEmpty() && it != now }.distinct().take(limit)
    }

    /** An alternative as one choice: without marks, and without the bits of its neighbours the search ran into. */
    private fun tidy(text: String, before: String, after: String): String? {
        var parts = text.split(' ').map(::bare).filter { it.isNotEmpty() }
        if (parts.size > 1 && after.isNotEmpty() && after.startsWith(parts.last())) parts = parts.dropLast(1)
        if (parts.size > 1 && before.isNotEmpty() && before.endsWith(parts.first())) parts = parts.drop(1)
        // a lone letter at the end is a word cut off ("الصوت، ا"); at the start it can be one ("ب أمي")
        if (parts.isEmpty() || parts.size > 2 || (parts.size == 2 && parts[1].length == 1 && !parts[1][0].isDigit())) return null
        return parts.joinToString(" ")
    }

    /**
     * Predictive text while the user types: [choices] that go on from [typed], then the user's own words
     * ([vocabulary]: word to how often it was used).
     */
    fun complete(typed: String, choices: List<String>, vocabulary: Map<String, Int>, limit: Int = 8): List<String> {
        val start = same(typed.trim())
        if (start.isEmpty()) return choices.take(limit)
        fun goesOn(w: String) = same(w).startsWith(start) && w != typed.trim()
        val own = vocabulary.entries.filter { goesOn(it.key) }.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.length }).map { it.key }
        return (choices.filter(::goesOn) + own).distinct().take(limit)
    }

    /** How often each word is used in [texts], for [complete]. */
    fun vocabulary(texts: Iterable<String>): Map<String, Int> {
        val count = HashMap<String, Int>()
        for (t in texts) for (w in t.split(' ', '\n')) bare(w).takeIf { it.length > 1 }?.let { count[it] = (count[it] ?: 0) + 1 }
        return count
    }

    /** The word being said at [ms]: the last that has begun; -1 before the first. */
    fun wordAt(words: List<MemoWord>, ms: Int): Int = words.indexOfLast { it.start <= ms }

    /**
     * What to play of the recording (ms) to hear the word at [index]. The engine often times a word's start late,
     * so a silence before it is taken along, up to a point. These lengths kept the most words recognisable
     * of the ones tried on a real recording, without playing much of the neighbours.
     */
    fun clip(words: List<MemoWord>, index: Int): IntRange {
        val w = words[index]
        val before = words.getOrNull(index - 1)?.end ?: 0
        return maxOf(0, minOf(w.start - 100, maxOf(before, w.start - 300)))..w.end + 200
    }

    private const val SENTENCE_ENDS = ".?!…؟。？！"
    private const val SURE = 0.6
    private const val LEAST = 0.002f
}
