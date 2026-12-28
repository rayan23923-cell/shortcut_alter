package com.shortcutalter.app.brain

import android.content.Context
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ai.AiBrainSettings
import com.shortcutalter.app.ai.AiCommandBrain
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.nlu.VoiceHabits
import com.shortcutalter.app.trigger.ProfanityFilter
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.VoiceLanguageStore
import kotlinx.coroutines.flow.first

/**
 * Wamid's command brain: Utterance -> proposals -> decision. See docs/VOICE_BRAIN.md.
 *
 * 1. [local]: every on-device [Understander] proposes readings (fast, offline).
 * 2. [Arbiter] picks one, or says it is unsure.
 * 3. Unsure (or "always" in Settings) and an AI key is set: the AI model reads the whole
 *    sentence against every command and shortcut ([AiCommandBrain]); its answer joins the
 *    proposals as [Source.AI] and the arbiter decides again.
 *
 * Nothing here runs anything; [Actuator] does.
 */
object Brain {
    /** The on-device understanders, in tie-break order (earlier wins a tie). */
    val understanders: List<Understander> = listOf(
        FollowUpUnderstander,
        DesignUnderstander,
        AppSearchUnderstander,
        AppNameUnderstander,
        LearnedPhraseUnderstander,
        ShortcutNameUnderstander,
        RememberedIntentUnderstander,
        SmartUnderstander,
        IntentEngineUnderstander,
    )

    /** All on-device proposals for [u]. Pure given [ctx]; safe off the main thread. */
    fun local(u: Utterance, ctx: BrainContext): List<Proposal> =
        understanders.flatMap { runCatching { it.propose(u, ctx) }.getOrDefault(emptyList()) }

    fun decideLocally(u: Utterance, ctx: BrainContext): Trace {
        val proposals = local(u, ctx)
        return Trace(u.text, proposals, Arbiter.decide(proposals), escalatedToAi = false)
    }

    /** The full decision, asking the AI model when that helps. */
    suspend fun think(context: Context, u: Utterance): Trace = think(context, u, contextFor(context))

    suspend fun think(context: Context, u: Utterance, given: BrainContext): Trace {
        val ctx = if (given.last == null) given.withLast(ConversationMemory.last()) else given
        if (ProfanityFilter.isProfane(u.text)) {
            return Trace(u.text, emptyList(), Decision.Blocked(ProfanityFilter.randomExcuse(u.text)), false)
        }
        val local = decideLocally(u, ctx)
        val brain = (context.applicationContext as ShortcutAlterApp).container.aiCommandBrain
        val wantAi = AiBrainSettings.enabled(context) && brain.available() &&
            (Arbiter.unsure(local.decision) || AiBrainSettings.always(context) && !userWordsDecided(local.decision))
        if (!wantAi || ctx.matcher == null) return local

        val ai = brain.decide(u.text, ctx.matcher.intents, ctx.shortcuts.map { it.name }) ?: return local
        val aiProposals = when (ai) {
            is AiCommandBrain.Decision.Intent -> listOf(Proposal(Target.Intent(ai.id, ai.label, ai.entity, fromAi = true), 0.99, Source.AI))
            is AiCommandBrain.Decision.Shortcut -> ctx.shortcuts.firstOrNull { it.name == ai.name }
                ?.let { listOf(Proposal(Target.Shortcut(it.id, it.name), 0.99, Source.AI)) }.orEmpty()
            is AiCommandBrain.Decision.Ask -> ai.ids.mapNotNull { id ->
                ctx.matcher.intent(id)?.let { Proposal(Target.Intent(id, it.nameAr, ""), 0.6, Source.AI) }
            }
            AiCommandBrain.Decision.Nothing -> emptyList()
        }
        // The model's sure answer outranks on-device guesses, but not the user's own words
        // (an exact shortcut name, a learned or pinned phrase).
        val proposals = local.proposals.filter { it.source != Source.INTENT_ENGINE && it.source != Source.SHORTCUT_LOOSE || aiProposals.isEmpty() } + aiProposals
        return Trace(u.text, proposals, Arbiter.decide(proposals), escalatedToAi = true)
    }

    /**
     * "شغل الفلاش وارفع الصوت", "طفي الواي فاي وبعدين افتح يوتيوب": several requests in one
     * sentence. Null unless every part, on its own, is a sure request (so a name with "و" in
     * it, or "الفلاش والصوت", stays one request). Pure given [ctx].
     */
    fun split(u: Utterance, ctx: BrainContext): List<Pair<String, Proposal>>? {
        val words = u.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size < 3) return null
        // "سويلي اختصار يطفي الصوت ويشغل الفلاش" is one thing to build, not two to run.
        if (com.shortcutalter.core.voice.DesignRequest.parse(u.text) != null) return null
        return splitFrom(words, ctx, depth = 0)?.takeIf { it.size >= 2 }
    }

    private fun splitFrom(words: List<String>, ctx: BrainContext, depth: Int): List<Pair<String, Proposal>>? {
        val whole = words.joinToString(" ")
        fun sure(text: String): Proposal? {
            if (text.isBlank()) return null
            val d = decideLocally(Utterance(text), ctx).decision as? Decision.Run ?: return null
            return d.proposal.takeIf { it.confidence >= Arbiter.SURE && it.source != Source.SHORTCUT_LOOSE }
        }
        if (depth >= MAX_PARTS - 1) return sure(whole)?.let { listOf(whole to it) }
        for (i in 1 until words.size) {
            val w = words[i]
            val (rightFirst, joiner) = when {
                w in JOINERS -> null to true
                w.length >= 4 && (w.startsWith("و") || w.startsWith("ف")) -> w.substring(1) to false
                else -> continue
            }
            val right = (if (joiner) emptyList() else listOf(rightFirst!!)) + words.drop(i + 1).dropWhile { it in JOINERS }
            if (right.isEmpty()) continue
            val left = words.subList(0, i).joinToString(" ")
            val leftP = sure(left) ?: continue
            val rest = splitFrom(right, ctx, depth + 1) ?: continue
            if (rest.any { it.second.target == leftP.target }) continue
            return listOf(left to leftP) + rest
        }
        return sure(whole)?.let { listOf(whole to it) }
    }

    /** Words that join two requests. */
    private val JOINERS = setOf("و", "ثم", "بعدين", "وبعدين", "بعدها", "وبعدها", "وبعد", "and", "then")
    private const val MAX_PARTS = 4

    private fun userWordsDecided(d: Decision): Boolean =
        d is Decision.Run && d.proposal.source in setOf(Source.DESIGN, Source.LEARNED, Source.SHORTCUT_EXACT, Source.REMEMBERED, Source.APP_SEARCH)

    /** Builds a [BrainContext] from the app's stores. */
    /** Launcher labels, read at most every few minutes (reading them takes ~0.1 s). */
    private object InstalledAppNames {
        @Volatile private var cached: Pair<Long, List<String>>? = null
        fun get(context: Context): List<String> {
            val now = System.currentTimeMillis()
            cached?.let { (at, list) -> if (now - at < 5 * 60_000) return list }
            val list = runCatching { com.shortcutalter.app.ui.automation.InstalledApps.load(context).map { it.label } }.getOrDefault(emptyList())
            cached = now to list
            return list
        }
    }

    suspend fun contextFor(context: Context): BrainContext {
        val container = (context.applicationContext as ShortcutAlterApp).container
        val store = QuickRunStore(context)
        val habits = VoiceHabits(context)
        return BrainContext(
            shortcuts = container.repository.shortcuts.value.filter { it.enabled },
            matcher = runCatching { IraqiIntentMatcher.load(context) }.getOrNull(),
            fuzzySensitivity = store.fuzzySensitivity,
            enabledPacks = VoiceLanguageStore(context).enabledCodes,
            usage = runCatching { container.recentRunsStore.runCounts.first() }.getOrDefault(emptyMap()),
            learnedShortcut = store::learnedShortcutId,
            rememberedIntent = habits::rememberedIntent,
            prior = habits::priorFor,
            apps = InstalledAppNames.get(context),
        )
    }
}
