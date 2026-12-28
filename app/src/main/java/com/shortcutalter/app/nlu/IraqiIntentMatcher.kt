package com.shortcutalter.app.nlu

import android.content.Context
import com.shortcutalter.core.voice.IntentEngine
import com.shortcutalter.core.voice.IntentSpec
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

    /** Deep understanding over the same catalog (see [IntentEngine]): any word order,
     * dialect synonyms, fillers anywhere, attached pronouns, small spelling slips. It reads
     * the words as spoken (with its own spelling folding), not through [normalize]: some of
     * the catalog's token rules rewrite common words ("على" -> "ارفع", "دور" -> "شغل") in
     * ways that only make sense for one intent and would garble names and other intents. */
    private val engine: IntentEngine = IntentEngine(
        config.intentCatalog.map { intent ->
            IntentSpec(
                id = intent.id,
                label = intent.nameAr,
                patterns = intent.patterns.filter { it.isNotBlank() }.distinct(),
                // Needs its entity only if it can't run without one: "دز واتساب" alone still
                // opens WhatsApp to write in, while "افتح" alone has no app to open.
                needsSlot = intent.entities.required.isNotEmpty() && !IraqiIntentCommand.canRun(intent.id, ""),
                priority = intent.priority,
            )
        },
        IntentEngine.CATALOG_EQUIVALENTS,
    )

    private val byId: Map<String, IraqiIntent> = config.intentCatalog.associateBy { it.id }

    fun intent(id: String): IraqiIntent? = byId[id]

    /** Ranked understanding of [text]; [partial] while the user is still speaking. */
    fun understand(text: String, partial: Boolean = false, prior: (String) -> Double = { 0.0 }): IntentEngine.Result =
        engine.understand(stripSoftPhrases(text), partial, prior)

    private fun stripSoftPhrases(text: String): String {
        var t = " ${text.trim()} "
        for (f in multiWordFillers) t = t.replace(" $f ", " ")
        return t.trim()
    }

    /** The entity as [IraqiIntentActionMapper] expects it: times, durations, numbers and
     * modes go through [normalize] (its parsers read that canonical form); names, places
     * and free text stay exactly as spoken. */
    fun entityText(intentId: String, slot: String): String = if (intentId in PARSED_SLOTS) normalize(slot) else slot

    private val multiWordFillers = config.normalization.fillers.filter { it.contains(' ') }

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

    data class Match(val intent: IraqiIntent, val remainder: String)

    /** The longest pattern whose tokens are a prefix of [text]'s (normalized) tokens wins;
     * ties broken by the intent's own `priority`. Whatever tokens are left over after the
     * matched pattern become [Match.remainder] — the raw entity text, if this intent needs
     * one (see [IraqiIntentActionMapper]), handed over exactly as spoken/typed rather than
     * further parsed here, since only the mapper for a specific intent knows how to
     * interpret it (a bare phrase, a time expression, a phone number, ...). */
    fun match(text: String, prior: (String) -> Double = { 0.0 }, remembered: String? = null): Match? {
        val result = understand(text, prior = prior)
        // A phrase the user already confirmed: straight to that intent, with its entity
        // read the way that intent reads it.
        remembered?.let { id ->
            val intent = byId[id] ?: return@let
            val c = result.ranked.firstOrNull { it.id == id }
            return Match(intent, entityText(id, c?.slot.orEmpty()))
        }
        result.confident?.let { c ->
            byId[c.id]?.let { return Match(it, entityText(c.id, c.slot)) }
        }
        // The old prefix match only when the engine has no better idea: otherwise a bare
        // "شغل ..." would open an app called "فلاش الموبايل" instead of asking.
        val prefix = prefixMatch(text) ?: return null
        val best = result.best
        return prefix.takeIf { best == null || best.score < IntentEngine.SUGGEST || best.id == it.intent.id }
    }

    /** The original matcher: the sentence must start with one of the catalog's patterns.
     * Kept as a fallback so nothing that matched before stops matching. */
    internal fun prefixMatch(text: String): Match? {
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
        return Match(matched.intent, queryTokens.subList(bestLen, queryTokens.size).joinToString(" "))
    }

    companion object {
        private const val ASSET_NAME = "iraqi_normalizer_master.json"

        private val PARSED_SLOTS = setOf(
            "SET_ALARM", "SET_TIMER", "SET_REMINDER", "SET_VOLUME", "SET_BRIGHTNESS", "CALCULATE_MATH",
            "CREATE_CALENDAR_EVENT", "SET_RINGER_MODE",
        )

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
