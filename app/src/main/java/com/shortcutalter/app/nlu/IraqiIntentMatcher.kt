package com.shortcutalter.app.nlu

import android.content.Context
import kotlinx.serialization.json.Json

/**
 * Loads `assets/iraqi_normalizer_master.json` (see [IraqiNormalizerConfig]) and matches a
 * spoken/typed Iraqi-Arabic command against its intent catalog — the same normalization
 * pipeline (`unicode_map` → `token_rules` → filler removal) the dataset itself was generated
 * and validated with in `data/iraqi_normalizer/`, now run in reverse to recognize live input
 * instead of producing training examples.
 *
 * Matching is deliberately simple — longest-matching-pattern-wins over a fixed pattern list,
 * not a trained classifier — consistent with [com.shortcutalter.app.trigger.SmartCommand] and
 * [com.shortcutalter.app.trigger.QuickRunMatcher]'s own rule-based approach elsewhere in this
 * app, and easy to reason about when a match is wrong. It only ever gets a turn after both of
 * those already declined the query (see [com.shortcutalter.app.trigger.QuickRunExecutor]).
 */
class IraqiIntentMatcher private constructor(config: IraqiNormalizerConfig) {
    private val unicodeMap = config.normalization.unicodeMap
    private val tokenRules = config.normalization.tokenRules.sortedByDescending { it.priority }
    private val fillers = config.normalization.fillers.toHashSet()

    /** The raw catalog, exposed read-only for [com.shortcutalter.app.ui.voice.VoiceCommandsCatalogScreen]
     * — a browsable "what can I say" list, separate from [match]'s own compiled/normalized
     * pattern index above (that one's shaped for matching speed, not for display). */
    val intents: List<IraqiIntent> = config.intentCatalog

    /** Pattern tokens are normalized once here at load time, not per incoming query — the
     * catalog is static for the app's whole lifetime, so re-normalizing ~700 fixed pattern
     * strings on every single voice command would be pure waste. */
    private data class CompiledPattern(val intent: IraqiIntent, val tokens: List<String>)
    private val compiledPatterns: List<CompiledPattern> = config.intentCatalog.flatMap { intent ->
        intent.patterns.map { pattern -> CompiledPattern(intent, tokenize(normalize(pattern))) }
            .filter { it.tokens.isNotEmpty() }
    }

    fun normalize(text: String): String {
        var t = text
        for ((from, to) in unicodeMap) t = t.replace(from, to)
        for (rule in tokenRules) {
            val regex = runCatching { Regex(rule.pattern) }.getOrNull() ?: continue
            // The JSON's replacement strings were authored for Python's re.sub, which uses
            // \1/\2 for backreferences — Java/Kotlin's Regex.replace expects $1/$2 instead,
            // and would otherwise either throw or emit a literal "\1". Substituting via this
            // lambda form (plain string concatenation, not a special replacement pattern)
            // sidesteps needing to escape "$" for Kotlin's own replacement-string syntax too.
            t = runCatching {
                regex.replace(t) { m -> expandBackreferences(rule.replacement, m) }
            }.getOrDefault(t)
        }
        val tokens = t.split(Regex("\\s+")).filter { it.isNotBlank() && it !in fillers }
        return tokens.joinToString(" ")
    }

    private fun expandBackreferences(replacement: String, match: MatchResult): String =
        Regex("""\\(\d)""").replace(replacement) { ref ->
            val group = ref.groupValues[1].toInt()
            match.groupValues.getOrElse(group) { "" }
        }

    private fun tokenize(normalized: String): List<String> =
        normalized.split(" ").filter { it.isNotBlank() }

    /** [confidence] is a plain heuristic, not a calibrated probability — see its own note
     * below. It exists so a caller can log it (or, once real usage data justifies picking
     * a threshold, gate on it) without the matcher itself deciding what "low confidence"
     * means. */
    data class Match(val intent: IraqiIntent, val remainder: String, val confidence: Double)

    /** The longest pattern whose tokens are a prefix of [text]'s (normalized) tokens wins;
     * ties broken by the intent's own `priority`. Whatever tokens are left over after the
     * matched pattern become [Match.remainder] — the raw entity text, if this intent needs
     * one (see [IraqiIntentActionMapper]), handed over exactly as spoken/typed rather than
     * further parsed here, since only the mapper for a specific intent knows how to
     * interpret it (a bare phrase, a time expression, a phone number, ...). */
    fun match(text: String): Match? {
        val queryTokens = tokenize(normalize(text))
        if (queryTokens.isEmpty()) return null

        var best: CompiledPattern? = null
        var bestLen = 0
        for (candidate in compiledPatterns) {
            val len = candidate.tokens.size
            if (len == 0 || len > queryTokens.size) continue
            if (queryTokens.subList(0, len) != candidate.tokens) continue
            val better = len > bestLen ||
                (len == bestLen && best != null && candidate.intent.priority > best!!.intent.priority)
            if (better || best == null) {
                best = candidate
                bestLen = len
            }
        }
        val matched = best ?: return null
        val remainderTokens = queryTokens.subList(bestLen, queryTokens.size)
        return Match(matched.intent, remainderTokens.joinToString(" "), confidence(matched.intent, bestLen, remainderTokens.size))
    }

    /** A grounded but deliberately simple heuristic, not a trained/calibrated score (this
     * matcher has no model to produce one — see this class's own doc comment). Leftover
     * tokens are *expected* for an intent that takes an entity (a name, a place, ...), so
     * they say nothing about match quality there — full confidence. For an intent that
     * takes none, leftover tokens after the matched pattern are the one real signal this
     * rule-based matcher has: either the speaker said something extra, or the prefix match
     * only coincidentally matched part of a longer, unrelated sentence. Confidence drops in
     * proportion to how much of the query that leftover is. Never used to gate execution by
     * itself yet — only logged — until real transcripts show where a sensible cutoff is. */
    private fun confidence(intent: IraqiIntent, matchedTokens: Int, remainderTokens: Int): Double {
        if (intent.entities.required.isNotEmpty() || intent.entities.optional.isNotEmpty()) return 1.0
        if (remainderTokens == 0) return 1.0
        return matchedTokens.toDouble() / (matchedTokens + remainderTokens)
    }

    companion object {
        private const val ASSET_NAME = "iraqi_normalizer_master.json"

        @Volatile
        private var cached: IraqiIntentMatcher? = null

        /** Parsed once per process and cached — the underlying asset never changes at
         * runtime, so there's nothing to invalidate the cache for. */
        fun load(context: Context): IraqiIntentMatcher {
            cached?.let { return it }
            synchronized(this) {
                cached?.let { return it }
                val json = context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
                val config = Json { ignoreUnknownKeys = true }
                    .decodeFromString(IraqiNormalizerConfig.serializer(), json)
                return IraqiIntentMatcher(config).also { cached = it }
            }
        }

        /** Builds a matcher from an in-memory [IraqiNormalizerConfig] instead of the bundled
         * asset — `internal`, not `private`, purely so tests can exercise [normalize]/[match]
         * with a small fixture config, without needing a [Context] or its `assets`. */
        internal fun from(config: IraqiNormalizerConfig): IraqiIntentMatcher = IraqiIntentMatcher(config)
    }
}
