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
        AppSearchUnderstander,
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

    suspend fun think(context: Context, u: Utterance, ctx: BrainContext): Trace {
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

    private fun userWordsDecided(d: Decision): Boolean =
        d is Decision.Run && d.proposal.source in setOf(Source.LEARNED, Source.SHORTCUT_EXACT, Source.REMEMBERED, Source.APP_SEARCH)

    /** Builds a [BrainContext] from the app's stores. */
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
        )
    }
}
