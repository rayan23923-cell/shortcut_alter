package com.shortcutalter.app.brain

import com.shortcutalter.app.nlu.IraqiIntentCommand
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.nlu.ShortcutMeaningGuard
import com.shortcutalter.app.trigger.QuickRunMatcher
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.SmartCommand
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.voice.ContextualCommandParser
import com.shortcutalter.core.voice.IntentEngine

/**
 * Everything an understander may read, gathered once per request. Plain values and
 * functions only (no Context), so every understander and the whole local brain run in JVM
 * unit tests with a hand-made [BrainContext] (see BrainCorpusTest).
 */
class BrainContext(
    val shortcuts: List<Shortcut>,
    val matcher: IraqiIntentMatcher?,
    val fuzzySensitivity: Int = 0,
    val enabledPacks: Set<String>? = null,
    val usage: Map<String, Int> = emptyMap(),
    /** Shortcut id a phrase key ran before (QuickRunStore). */
    val learnedShortcut: (String) -> String? = { null },
    /** Intent id the user pinned for a phrase with "did you mean" (VoiceHabits). */
    val rememberedIntent: (String) -> String? = { null },
    /** Small per-intent boost from habits (VoiceHabits.priorFor). */
    val prior: (String) -> (String) -> Double = { { 0.0 } },
    /** The request that ran a moment ago, for follow-ups like "بعد" or "طفيه" ([FollowUp]). */
    val last: Proposal? = null,
    /** Names of the apps installed on the phone (launcher labels). */
    val apps: List<String> = emptyList(),
) {
    fun withLast(p: Proposal?) = BrainContext(shortcuts, matcher, fuzzySensitivity, enabledPacks, usage, learnedShortcut, rememberedIntent, prior, p, apps)
}

/**
 * One way of reading an utterance. Each understander only *proposes*: it never runs
 * anything and never decides alone; the [Arbiter] weighs all proposals together.
 *
 * To teach Wamid a new kind of request, add an understander here (and to [Brain.local]),
 * give its proposals honest confidences on the shared scale, and add sentences to the
 * corpus (docs/VOICE_BRAIN.md).
 */
fun interface Understander {
    fun propose(u: Utterance, ctx: BrainContext): List<Proposal>
}

/** "افتح يوتيوب على الصيصان": an app plus what to look for in it. */
val AppSearchUnderstander = Understander { u, _ ->
    val c = ContextualCommandParser.parse(u.text) ?: return@Understander emptyList()
    if (c.query.isBlank()) return@Understander emptyList()
    listOf(Proposal(Target.AppSearch(c.app.name, c.query, c.navigate), 0.97, Source.APP_SEARCH))
}

/** "سويلي اختصار يطفي الصوت": build it, don't run the commands it mentions. */
val DesignUnderstander = Understander { u, ctx ->
    val kind = designKind(u.text, ctx.shortcuts.map { it.name }) ?: return@Understander emptyList()
    // Above an exact shortcut name (1.05): "عدل اختصار الصباح" must not run "الصباح".
    val sure = if (kind == DesignKind.SHORTCUT || kind == DesignKind.WIDGET) 1.02 else 1.06
    listOf(Proposal(Target.Design(com.shortcutalter.core.voice.DesignRequest.corrected(u.text), kind), sure, Source.DESIGN))
}

/** What [text] asks to build or change, or null when it is something to run. */
internal fun designKind(text: String, names: List<String>): DesignKind? {
    com.shortcutalter.core.voice.SavedShortcutRequest.parse(text, names)?.let {
        return if (it.kind == com.shortcutalter.core.voice.SavedShortcutRequest.Kind.DELETE) DesignKind.DELETE else DesignKind.EDIT
    }
    when (val rule = com.shortcutalter.core.automation.RuleRequest.read(text)) {
        com.shortcutalter.core.automation.RuleRequest.UnknownWhen -> return DesignKind.AUTOMATION
        is com.shortcutalter.core.automation.RuleRequest.Rule -> if (rule.sure) return DesignKind.AUTOMATION
        null -> Unit
    }
    return com.shortcutalter.core.voice.DesignRequest.parse(text)?.let { if (it.widget) DesignKind.WIDGET else DesignKind.SHORTCUT }
}

/**
 * Just an app's name ("حصن المسلم", "تطبيق يوتيوب"): open that installed app, even when
 * Google misspelled it a little ([com.shortcutalter.core.voice.AppNames]). Below a sure
 * command, so "الفلاش" stays the flashlight even if an app is called that.
 */
val AppNameUnderstander = Understander { u, ctx ->
    if (ctx.apps.isEmpty()) return@Understander emptyList()
    val label = com.shortcutalter.core.voice.AppNames.closest(u.text, ctx.apps) ?: return@Understander emptyList()
    val exact = com.shortcutalter.core.voice.AppNames.clean(u.text) == com.shortcutalter.core.voice.AppNames.clean(label)
    listOf(Proposal(Target.Intent("OPEN_APP", label, label), if (exact) 0.9 else 0.8, Source.APP_NAME))
}

/** A phrase that ran a shortcut before, unless the sentence clearly means another command. */
val LearnedPhraseUnderstander = Understander { u, ctx ->
    val id = ctx.learnedShortcut(QuickRunStore.phraseKey(u.text)) ?: return@Understander emptyList()
    val s = ctx.shortcuts.firstOrNull { it.id == id } ?: return@Understander emptyList()
    if (ctx.matcher != null && ShortcutMeaningGuard.conflicts(ctx.matcher, u.text, s)) return@Understander emptyList()
    listOf(Proposal(Target.Shortcut(s.id, s.name), 1.1, Source.LEARNED))
}

/** Saved shortcuts by name / voice phrase. A loose (spelling) match that means a different
 * command than the sentence is dropped; see [ShortcutMeaningGuard]. */
val ShortcutNameUnderstander = Understander { u, ctx ->
    val found = (
        if (ctx.enabledPacks != null) {
            QuickRunMatcher.matchDetailed(u.text, ctx.shortcuts, ctx.fuzzySensitivity, ctx.enabledPacks, ctx.usage)
        } else {
            QuickRunMatcher.matchDetailed(u.text, ctx.shortcuts, ctx.fuzzySensitivity, usage = ctx.usage)
        }
        ) ?: return@Understander emptyList()
    val target = Target.Shortcut(found.shortcut.id, found.shortcut.name)
    when {
        found.exact -> listOf(Proposal(target, 1.05, Source.SHORTCUT_EXACT))
        ctx.matcher != null && ShortcutMeaningGuard.conflicts(ctx.matcher, u.text, found.shortcut) -> emptyList()
        oppositeVerbs(u.text, found.shortcut.name) -> emptyList()
        else -> listOf(Proposal(target, 0.8, Source.SHORTCUT_LOOSE))
    }
}

/**
 * "طفي الكاميرا" against a shortcut called "افتح الكاميرا": the same thing, the opposite act.
 * A loose match must never turn "off" into "on" (owner's command log 2026-12-26).
 */
internal fun oppositeVerbs(sentence: String, name: String): Boolean {
    fun acts(t: String) = com.shortcutalter.core.voice.ArabicFold.tokens(t)
        .mapNotNull { com.shortcutalter.core.voice.ArabicFold.concept(com.shortcutalter.core.voice.ArabicFold.stem(it)) }
        .filter { it in OPPOSITES }.toSet()
    val a = acts(sentence)
    val b = acts(name)
    return a.any { OPPOSITES[it] in b }
}

private val OPPOSITES = mapOf("ON" to "OFF", "OFF" to "ON", "UP" to "DOWN", "DOWN" to "UP")

/** Call someone, set an alarm at a time, compute a sum. */
val SmartUnderstander = Understander { u, _ ->
    SmartCommand.parseCallCommand(u.text)?.let { return@Understander listOf(Proposal(Target.Smart("call", it), 0.95, Source.SMART)) }
    SmartCommand.parseAlarmCommand(u.text)?.let { (h, m) ->
        return@Understander listOf(Proposal(Target.Smart("alarm", "%d:%02d".format(h, m)), 0.95, Source.SMART))
    }
    SmartCommand.extractMathExpression(u.text)?.let { return@Understander listOf(Proposal(Target.Smart("math", it), 0.95, Source.SMART)) }
    emptyList()
}

/** A phrase the user pinned to an intent by picking it in "did you mean". */
val RememberedIntentUnderstander = Understander { u, ctx ->
    val m = ctx.matcher ?: return@Understander emptyList()
    val id = ctx.rememberedIntent(u.text) ?: return@Understander emptyList()
    val match = m.match(u.text, remembered = id) ?: return@Understander emptyList()
    listOf(Proposal(Target.Intent(id, match.intent.nameAr, match.remainder), 1.08, Source.REMEMBERED))
}

/** The on-device intent engine over the whole command catalog. */
val IntentEngineUnderstander = Understander { u, ctx ->
    val m = ctx.matcher ?: return@Understander emptyList()
    val result = m.understand(u.text, partial = u.partial, prior = ctx.prior(u.text))
    val confident = result.confident
    val out = result.ranked.asSequence()
        .filter { !it.missingSlot && it.score >= IntentEngine.SUGGEST }
        .map { c -> c to m.entityText(c.id, c.slot) }
        .filter { (c, e) -> IraqiIntentCommand.canRun(c.id, e) }
        .take(3)
        .map { (c, e) ->
            // Only the engine's confident pick may reach SURE; other readings stay offers.
            val conf = if (c === confident || u.partial && c === result.best) c.score.coerceIn(Arbiter.SURE, 1.0) else (0.7 * c.score).coerceAtMost(Arbiter.SURE - 0.01)
            Proposal(Target.Intent(c.id, c.label, e), conf, Source.INTENT_ENGINE, "fit=%.2f".format(c.fit))
        }
        .toList()
    if (out.isNotEmpty()) return@Understander out
    // The catalog's original prefix match, when the engine has nothing better.
    m.match(u.text)?.let { listOf(Proposal(Target.Intent(it.intent.id, it.intent.nameAr, it.remainder), 0.76, Source.INTENT_ENGINE, "prefix")) }
        .orEmpty()
}
