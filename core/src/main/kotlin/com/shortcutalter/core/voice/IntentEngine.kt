package com.shortcutalter.core.voice

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** One intent the engine can recognise: its example [patterns] (the words that *trigger*
 * it, without the entity), and whether it needs an entity ([needsSlot]) such as an app
 * name, a contact or a time. */
data class IntentSpec(
    val id: String,
    val label: String,
    val patterns: List<String>,
    val needsSlot: Boolean = false,
    val priority: Int = 1,
)

/**
 * On-device intent understanding: scores a spoken sentence against every intent instead of
 * demanding that it start with one of the catalog's exact example phrases.
 *
 * For each intent pattern the engine finds the best counterpart of every pattern word in
 * the sentence, anywhere in it and in any order ("البلوتوث شغله" == "شغل البلوتوث"), with
 * graded similarity: same spelling, same stem ("شغللي"/"شغل"), same dialect synonym
 * ("ولّع"/"شغّل", see [ArabicFold.concept]), or a small spelling slip. Words are weighted by
 * how *telling* they are across the catalog (an inverse document frequency): "البلوتوث" says
 * far more about the intent than "شغل", which half the catalog shares. Politeness and filler
 * ([ArabicFold.softWords]) never count for or against.
 *
 * The result is a ranked list of [Candidate]s with a 0..1 [Candidate.score], so the caller
 * can act on a clear winner, ask "did you mean ...?" between close ones, and show the best
 * guess live while the user is still talking ([understand] with `partial = true` lets the
 * last, half-spoken word match as a prefix).
 *
 * Pure Kotlin with no Android or network dependency: everything runs on the phone.
 */
class IntentEngine(
    specs: List<IntentSpec>,
    /** Groups of intent ids that do the same thing (e.g. two "call" intents): only the
     * best of a group is ranked, so they never make each other look ambiguous. */
    equivalent: List<Set<String>> = emptyList(),
) {
    private val groupOf: Map<String, Int> = buildMap {
        equivalent.forEachIndexed { i, ids -> ids.forEach { put(it, i) } }
    }


    data class Candidate(
        val id: String,
        val label: String,
        val score: Double,
        /** Entity words, as spoken (original spelling), for intents that need one. */
        val slot: String,
        val needsSlot: Boolean,
        val pattern: String,
        /** Stems of [pattern], to tell when two intents were matched by the same words. */
        internal val patternKey: String = "",
        /** How much of the pattern the sentence covers (0..1), before ranking bonuses. */
        val fit: Double = score,
        /** Every pattern word heard exactly as written, in order. */
        val exact: Boolean = false,
    ) {
        val missingSlot: Boolean get() = needsSlot && slot.isBlank()
    }

    data class Result(val ranked: List<Candidate>) {
        val best: Candidate? get() = ranked.firstOrNull()
        val runnerUp: Candidate? get() = ranked.getOrNull(1)

        /** A winner good enough to act on without asking. */
        val confident: Candidate?
            get() {
                val b = best ?: return null
                if (b.score < ACCEPT || b.fit < ACCEPT_FIT || b.missingSlot) return null
                val r = runnerUp ?: return b
                // Same trigger words in two intents: the catalog priority decides.
                if (r.patternKey == b.patternKey && b.patternKey.isNotEmpty()) return b
                // Said word for word as one intent's example, only roughly like the other's.
                if (b.exact && !r.exact && b.score >= r.score) return b
                if (b.exact && r.exact && b.patternKey.count { it == ' ' } > r.patternKey.count { it == ' ' }) return b
                return b.takeIf { it.score - r.score >= MARGIN || r.score < ACCEPT - 0.1 }
            }

        /** Up to [n] plausible intents to offer as "did you mean ...?". */
        fun suggestions(n: Int = 3): List<Candidate> = ranked.filter { it.score >= SUGGEST && !it.missingSlot }.take(n)
    }

    private class Tok(val surface: String, val fold: String, val stem: String, val concept: String?, val soft: Boolean)

    private class Pattern(val spec: IntentSpec, val text: String, val toks: List<Tok>, val weights: DoubleArray, val clitic: String?) {
        val total = weights.sum()
        val key = toks.joinToString(" ") { it.stem }
    }

    private val patterns: List<Pattern>

    /** Stems that strongly point at a few intents (appear in at most 3). */
    private val telling: Set<String>

    init {
        // Document frequency per stem: in how many intents does this word appear?
        val df = HashMap<String, Int>()
        val tokenized = specs.map { spec -> spec to spec.patterns.map { p -> p to toks(p) } }
        for ((_, pats) in tokenized) {
            pats.flatMap { (_, t) -> t.filterNot { it.soft }.map { it.stem } }.toSet().forEach { df[it] = (df[it] ?: 0) + 1 }
        }
        // Words of the commands that take no entity ("كاميرا", "اعدادات", "فلاش"): heard as
        // an app name or search, they more likely mean that command.
        val slotlessDf = HashMap<String, Int>()
        for ((spec, pats) in tokenized) {
            if (spec.needsSlot) continue
            pats.flatMap { (_, t) -> t.filterNot { it.soft }.map { it.stem } }.toSet().forEach { slotlessDf[it] = (slotlessDf[it] ?: 0) + 1 }
        }
        telling = slotlessDf.filter { (stem, count) -> count <= 15 && stem.length >= 3 && ArabicFold.concept(stem) !in VERBS }.keys
        val n = max(1, specs.size).toDouble()
        patterns = tokenized.flatMap { (spec, pats) ->
            pats.mapNotNull { (text, t) ->
                // "اتصل بـ" / "وديني لـ": the one-letter preposition is glued to the entity
                // when spoken ("اتصل باحمد"), so it is not a word to look for.
                val content = t.filterNot { it.soft || it.fold.length == 1 }
                // Nothing left but connectors ("خلي الموبايل على" -> "على"): not a trigger.
                if (content.all { it.fold in LIGHT || it.fold in SLOT_GLUE }) return@mapNotNull null
                // A preposition says little about the intent ("خلي الصوت على" said as "خلي
                // الصوت خمسين"): it weighs a fixed small amount, not its rarity.
                val w = DoubleArray(content.size) { i ->
                    if (content[i].fold in LIGHT || content[i].fold in SLOT_GLUE || content[i].stem in LIGHT) 0.3 else 0.6 + ln(n / (df[content[i].stem] ?: 1).toDouble())
                }
                val clitic = t.lastOrNull()?.fold?.takeIf { it.length == 1 }
                Pattern(spec, text, content, w, clitic)
            }
        }
    }

    private fun toks(text: String): List<Tok> {
        var folded = ArabicFold.fold(text)
        for (p in ArabicFold.softPhrases) {
            val fp = ArabicFold.fold(p)
            if (folded.contains(fp)) folded = (" $folded ").replace(" $fp ", " ").trim()
        }
        // Surface tokens kept in the original spelling for the slot; fold/stem for matching.
        val originals = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val folds = folded.split(' ').filter { it.isNotEmpty() }
        val sameShape = originals.size == folds.size
        return folds.mapIndexed { i, f ->
            val stem = ArabicFold.stem(f)
            Tok(if (sameShape) originals[i] else f, f, stem, ArabicFold.concept(stem), ArabicFold.isSoft(f))
        }
    }

    /** Similarity of a pattern word and a spoken word, 0 (unrelated) to 1 (identical). */
    private fun sim(p: Tok, q: Tok, prefixOk: Boolean): Double {
        if (p.fold == q.fold) return 1.0
        if (p.stem == q.stem) return 0.95
        if (p.concept != null && p.concept == q.concept) return 0.85
        val a = p.stem
        val b = q.stem
        val len = max(a.length, b.length)
        val budget = when {
            len <= 3 -> 0
            len <= 5 -> 1
            else -> 2
        }
        if (budget > 0 && kotlin.math.abs(a.length - b.length) <= budget) {
            val d = PhraseCleanup.levenshtein(a, b)
            if (d <= budget) return 0.9 - 0.12 * d
        }
        if (prefixOk && q.fold.length >= 2 && (p.fold.startsWith(q.fold) || p.stem.startsWith(q.stem))) {
            return if (q.stem.length >= 3) 0.92 else 0.8
        }
        return 0.0
    }

    /**
     * Ranks every intent for [text]. [prior] adds a small, already-bounded boost per intent
     * id (learned habits, see the app's history store). [partial] = the user is still
     * speaking, so the last word may be cut short.
     */
    fun understand(text: String, partial: Boolean = false, prior: (String) -> Double = { 0.0 }): Result {
        val query = toks(text)
        val content = query.indices.filter { !query[it].soft }
        if (content.isEmpty()) return Result(emptyList())
        val lastIndex = query.lastIndex

        val bestPerIntent = HashMap<String, Candidate>()
        for (pattern in patterns) {
            val c = score(pattern, query, content, lastIndex, partial) ?: continue
            val withPrior = c.copy(score = c.score + prior(c.id))
            val key = groupOf[c.id]?.let { "#$it" } ?: c.id
            val existing = bestPerIntent[key]
            if (existing == null || withPrior.score > existing.score) bestPerIntent[key] = withPrior
        }
        val ranked = bestPerIntent.values.sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.id })
        return Result(ranked)
    }

    private fun score(pattern: Pattern, query: List<Tok>, content: List<Int>, lastIndex: Int, partial: Boolean): Candidate? {
        val used = BooleanArray(query.size)
        val matchedAt = IntArray(pattern.toks.size) { -1 }
        var got = 0.0
        var prev = -1
        for ((i, p) in pattern.toks.withIndex()) {
            var bestJ = -1
            var bestSim = 0.0
            for (j in content) {
                if (used[j]) continue
                val s = sim(p, query[j], partial && j == lastIndex)
                // Prefer the next word in order when two are equally good.
                val better = s > bestSim + 1e-9 || (s > 0 && kotlin.math.abs(s - bestSim) < 1e-9 && bestJ < prev && j > prev)
                if (better) {
                    bestSim = s
                    bestJ = j
                }
            }
            if (bestJ >= 0 && bestSim >= MIN_SIM) {
                used[bestJ] = true
                matchedAt[i] = bestJ
                got += pattern.weights[i] * bestSim
                prev = bestJ
            }
        }
        if (got <= 0.0) return null
        var coverage = got / pattern.total
        val exactAll = matchedAt.all { it >= 0 }
        // The most telling word of the pattern must be there; "شلون اليوم" is not the weather.
        val key = pattern.weights.indices.maxBy { pattern.weights[it] }
        if (pattern.toks.size > 1 && matchedAt[key] < 0) coverage *= 0.7
        // Every missing pattern word costs on top of its weight.
        val missing = matchedAt.indices.count { matchedAt[it] < 0 && pattern.toks[it].fold !in LIGHT }
        repeat(missing) { coverage *= 0.85 }
        // A pattern word that matched nothing must not be the *telling* one.
        val positions = matchedAt.filter { it >= 0 }
        val first = positions.min()
        val last = positions.max()
        val inOrder = positions.zipWithNext().all { (a, b) -> a < b }
        val contiguous = inOrder && last - first == positions.size - 1

        val spec = pattern.spec
        val slot: String
        if (spec.needsSlot) {
            // The trigger has to open the sentence (after fillers): "افتح يوتيوب", not
            // "يوتيوب ... افتح" — otherwise anything containing "افتح" would qualify.
            val leading = content.count { it < first }
            if (leading > 1) return null
            val after = (last + 1..lastIndex).filter { !used[it] }
            val before = (0 until first).filter { !used[it] && !query[it].soft }
            val slotIdx = after.ifEmpty { before }
            slot = trimSoft(slotIdx.map { query[it] }).let { raw ->
                val c = pattern.clitic
                if (c != null && slotIdx.firstOrNull() == last + 1 && raw.startsWith(c) && raw.substringBefore(' ').length > c.length + 1) {
                    raw.substring(c.length)
                } else {
                    raw
                }
            }
            if (slot.isBlank()) coverage *= 0.75
            // A "slot" made of words other intents are built on ("افتح الكاميرا" as an app
            // called "الكاميرا") is more likely that other intent.
            val suspicious = slotIdx.count { i ->
                val st = query[i].stem
                st in telling || (partial && i == lastIndex && st.length >= 3 && telling.any { it.startsWith(st) })
            }
            // Mostly such words: almost certainly the other intent ("افتح كاميرا").
            if (suspicious > 0) coverage *= if (suspicious * 2 >= slotIdx.size) 0.72 else 0.9
            // Words stuck *inside* the trigger ("اتصل بسرعه على") are tolerated, not slot.
        } else {
            slot = ""
            // "شوفلي الطقس", "كلي شنو الوقت": asking/showing words don't change the command.
            // A pattern that is only a verb ("شغل", "وقف") explains nothing about a noun said
            // after it: "شغل الواتساب" is opening an app, not "play".
            val bareVerb = pattern.toks.all { it.concept in VERBS }
            // "دز رسالة لعلي قول له هاني جاي": what comes after a word of saying is the
            // message itself, said in the user's own words, not more of the command.
            val quote = content.firstOrNull { !used[it] && it > first && it < lastIndex && query[it].fold in SAYING } ?: Int.MAX_VALUE
            val unexplained = content.filter { !used[it] }.sumOf {
                if (it >= quote) 0.02 else if (query[it].fold in LIGHT || query[it].concept in ASKING) 0.1 else if (bareVerb) 0.6 else 0.3
            }
            coverage /= 1.0 + unexplained
        }
        val fit = coverage
        val exact = exactAll && contiguous && pattern.toks.indices.all { query[matchedAt[it]].fold == pattern.toks[it].fold }
        if (inOrder) coverage += 0.02
        if (contiguous && first == content.first()) coverage += 0.02
        // Specificity: matching more telling words beats matching fewer ("افتح الكاميرا"
        // as OPEN_CAMERA, not OPEN_APP with slot "الكاميرا").
        coverage += 0.03 * min(got, 8.0) + 0.002 * spec.priority
        return Candidate(spec.id, spec.label, coverage, slot, spec.needsSlot, pattern.text, pattern.key, fit, exact)
    }

    private fun trimSoft(toks: List<Tok>): String {
        var from = 0
        var to = toks.size
        while (from < to && (toks[from].soft || (from < to - 1 && toks[from].fold in SLOT_GLUE))) from++
        while (to > from && toks[to - 1].soft) to--
        return toks.subList(from, to).joinToString(" ") { it.surface }
    }

    companion object {
        /** Similarity under which two words are treated as unrelated. */
        const val MIN_SIM = 0.62

        /** Score to act on directly. */
        const val ACCEPT = 0.74

        /** Share of the pattern a sentence must cover to act on it directly. */
        const val ACCEPT_FIT = 0.7

        /** Score to offer as a suggestion. */
        const val SUGGEST = 0.5

        /** How far ahead the winner must be of the runner-up to skip asking. */
        const val MARGIN = 0.05

        /** Connectors between the trigger and its entity ("اتصل على احمد", "دور على مطعم"). */
        /** Intents of the bundled catalog that run the same action. */
        val CATALOG_EQUIVALENTS: List<Set<String>> = listOf(
            setOf("DIAL_CONTACT", "CALL_CONTACT"),
            setOf("OPEN_BLUETOOTH_SETTINGS", "REQUEST_BLUETOOTH_ENABLE"),
            setOf("PLAY_MEDIA", "RESUME_MEDIA"),
            setOf("OPEN_CAMERA", "TAKE_PHOTO"),
            setOf("SEARCH_PLACE", "GET_MAPS_LINK"),
        )

        /** Prepositions and the like: an extra one barely changes what was asked. */
        private val LIGHT = setOf("صوب", "اتجاه", "علي", "الى", "عن", "في", "بي", "من", "مال", "مالت", "شوي", "شويه", "شوية", "كلش", "هواي", "بيها", "بيه", "اليوم", "to", "in", "on", "of", "the", "a")

        private val ASKING = setOf("SHOW", "TELL", "WHAT")

        /** "Tell him ...": a message follows (folded spellings; گ folds to ك). */
        private val SAYING = setOf(
            "قول", "كول", "قل", "قله", "كله", "قوله", "كوله", "قلها", "قولها", "كولها", "تكول", "تقول", "يكول", "يقول",
            "وقول", "وكول", "وقله", "وكله", "بلغه", "خبره", "tell", "say", "saying",
        )

        /** Word families that are verbs, not things. */
        private val VERBS = setOf("ON", "OFF", "MAKE", "FIND", "SHOW", "TELL", "UP", "DOWN")

        private val SLOT_GLUE = setOf("علي", "عن", "ب", "الى", "ال", "لل", "to", "on", "for")
    }
}
