package com.shortcutalter.app.trigger

import com.shortcutalter.app.voice.VoiceLanguageRegistry
import com.shortcutalter.core.model.Shortcut
import kotlin.math.min

/**
 * Matches free-form text (typed or spoken) against the library by name — pure logic so
 * it's unit-testable without a Context, same idea as
 * [com.shortcutalter.app.platform.actions.UrlNormalizer]. Tried in order, each one only
 * a fallback for when the previous found nothing (or found more than one candidate, which
 * counts as nothing rather than a guess):
 * 1. An exact (case-insensitive) name or [Shortcut.voicePhrase].
 * 2. A single unambiguous substring match.
 * 3. A single unambiguous *fuzzy* match — [VoiceLanguageRegistry.normalizeForFuzzyMatch]
 *    first, so spelling variants a speech recognizer routinely produces (ة/ه, أ/إ/آ/ا, ى/ي,
 *    and tashkeel it may or may not transcribe) count as identical, then a small edit-distance budget
 *    ([fuzzyBudget]) absorbs the rest (a dropped/added letter, one substitution) — e.g.
 *    "ساع" and "سعة" both land on "ساعة" at distance 1. Never guesses between two
 *    candidates that are equally close.
 *
 * Before any of that, [stripCommandWords] removes the verb/noun a spoken command naturally
 * carries around the shortcut's actual name ("شغل اختصار الطقس", "run the weather shortcut")
 * — [VoiceRunActivity] hands over the whole sentence verbatim, and without this step every
 * step above would be comparing that whole sentence against a name, not the name alone.
 *
 * A shortcut with a [Shortcut.voicePhrase] set is reachable by *either* its real name or
 * that phrase — never only the phrase — the same way iOS Shortcuts' own custom Siri phrase
 * doesn't retire the shortcut's actual name. [aliasesOf] is where that fan-out happens;
 * every stage below matches against aliases, then folds back to the owning [Shortcut] so a
 * shortcut matched through two aliases at once still counts as one unambiguous candidate,
 * not two.
 */
object QuickRunMatcher {
    /** [fuzzySensitivity] is added straight onto [fuzzyBudget]'s length-based budget — see
     * [QuickRunStore.fuzzySensitivity], the user-facing "predictive text detection level"
     * Settings control. [enabledPackCodes] is Phase 7's per-pack on/off toggle (see
     * [com.shortcutalter.app.trigger.VoiceLanguageStore]) — defaults to every registered
     * pack, same as before this parameter existed. */
    fun match(
        query: String,
        shortcuts: List<Shortcut>,
        fuzzySensitivity: Int = 0,
        enabledPackCodes: Set<String> = VoiceLanguageRegistry.allCodes,
    ): Shortcut? {
        val q = stripCommandWords(query.trim(), enabledPackCodes)
        if (q.isEmpty()) return null
        val aliases = shortcuts.flatMap(::aliasesOf)
        aliases.firstOrNull { (alias, _) -> alias.equals(q, ignoreCase = true) }?.let { return it.second }
        aliases.filter { (alias, _) -> alias.contains(q, ignoreCase = true) }
            .map { it.second }.distinct().singleOrNull()?.let { return it }
        return fuzzyMatch(q, aliases, fuzzySensitivity)
    }

    /** A shortcut's name, plus its voice phrase and dialect variants too if it has any. */
    private fun aliasesOf(shortcut: Shortcut): List<Pair<String, Shortcut>> = buildList {
        add(shortcut.name to shortcut)
        val phrase = shortcut.voicePhrase
        if (!phrase.isNullOrBlank()) add(phrase to shortcut)
        shortcut.voicePhrases.filter { it.isNotBlank() }.forEach { add(it to shortcut) }
    }

    /** Strips filler words a spoken (or typed) run-command sentence carries around the
     * actual shortcut name, in both Arabic and English, then rejoins whatever whitespace
     * that leaves behind. Splits on whitespace and drops whole tokens, rather than a
     * `\b`-based regex replace — Java's `\b` is defined in terms of `\w`, which by default
     * only covers ASCII letters, so it never finds a boundary around an Arabic word at all
     * (every character on both sides is equally "non-word"). Whole-token comparison also
     * means it never eats a substring inside the shortcut's own name (a shortcut named
     * "افتح الباب" keeps "الباب" — only the standalone "افتح" token is dropped). */
    private fun stripCommandWords(text: String, enabledPackCodes: Set<String>): String =
        text.split(Regex("\\s+"))
            .filter { token -> VoiceLanguageRegistry.commandWords(enabledPackCodes).none { it.equals(token, ignoreCase = true) } }
            .joinToString(" ")
            .trim()

    private fun fuzzyMatch(query: String, aliases: List<Pair<String, Shortcut>>, fuzzySensitivity: Int): Shortcut? {
        val normalizedQuery = VoiceLanguageRegistry.normalizeForFuzzyMatch(query)
        val budget = fuzzyBudget(normalizedQuery.length) + fuzzySensitivity
        val scored = aliases
            .map { (alias, shortcut) -> shortcut to levenshtein(normalizedQuery, VoiceLanguageRegistry.normalizeForFuzzyMatch(alias)) }
            .filter { (_, distance) -> distance <= budget }
            // A shortcut with two aliases (name + phrase) is one candidate, scored by
            // whichever alias came closest — not two separate, possibly-tying candidates.
            .groupBy({ it.first }, { it.second })
            .map { (shortcut, distances) -> shortcut to distances.min() }
            .sortedBy { it.second }
        if (scored.isEmpty()) return null
        if (scored.size == 1) return scored[0].first
        // A clear winner (strictly closer than the runner-up) is still unambiguous; a tie is not.
        return scored[0].takeIf { it.second < scored[1].second }?.first
    }

    /** A short name can't absorb much edit distance before it stops meaning anything;
     * a longer one can absorb proportionally more without turning into a different word. */
    private fun fuzzyBudget(length: Int): Int = when {
        length <= 3 -> 1
        length <= 8 -> 2
        else -> 3
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        val current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = min(min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost)
            }
            for (j in 0..b.length) previous[j] = current[j]
        }
        return previous[b.length]
    }
}
