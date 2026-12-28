package com.shortcutalter.app.gemini

import com.shortcutalter.app.brain.Arbiter
import com.shortcutalter.app.brain.Brain
import com.shortcutalter.app.brain.BrainContext
import com.shortcutalter.app.brain.Decision
import com.shortcutalter.app.brain.Proposal
import com.shortcutalter.app.brain.Source
import com.shortcutalter.app.brain.Target
import com.shortcutalter.app.brain.Utterance
import com.shortcutalter.app.nlu.IraqiIntentActionMapper
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.widget.glass.GlassWidgetConfig
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.voice.ArabicFold
import com.shortcutalter.core.voice.DesignRequest
import java.util.UUID

/**
 * The simple designs Wamid can make alone, without Gemini or internet: a shortcut whose every
 * part is a command the brain is sure of ("يطفي الفلاش ويرفع الصوت"), and a widget named by its
 * kind ("ويدجت للطقس"). Anything it doesn't fully understand is null, never a half design.
 */
object LocalDesign {
    private val KINDS: Map<GlassWidgetKind, Set<String>> = mapOf(
        GlassWidgetKind.CLOCK to setOf("ساعه", "clock"),
        GlassWidgetKind.WEATHER to setOf("طقس", "جو", "weather"),
        GlassWidgetKind.PRAYER to setOf("صلاه", "صلوات", "اذان", "prayer"),
        GlassWidgetKind.QIBLA to setOf("قبله", "qibla"),
        GlassWidgetKind.HIJRI to setOf("هجري", "hijri"),
        GlassWidgetKind.DATE to setOf("تاريخ", "date"),
        GlassWidgetKind.SYSTEM to setOf("بطاريه", "battery"),
        GlassWidgetKind.TODO to setOf("مهام", "todo", "tasks"),
        GlassWidgetKind.MEDIA to setOf("موسيقي", "اغاني", "music"),
        GlassWidgetKind.PHOTO to setOf("صوره", "photo"),
        GlassWidgetKind.ALARM to setOf("منبه", "alarm"),
        GlassWidgetKind.SEARCH to setOf("بحث", "search"),
    )
    private val FILLER = setOf("مواقيت", "وقت", "اوقات", "شاشه", "رييسيه", "علي", "the", "my", "on", "home", "screen")

    fun build(request: String, matcher: IraqiIntentMatcher?, known: (String) -> Boolean, now: Long = System.currentTimeMillis()): DesignResult? {
        val r = DesignRequest.parse(request) ?: return null
        if (r.widget) return widget(r.body)?.let { DesignResult(emptyList(), listOf(it)) }
        val ctx = BrainContext(shortcuts = emptyList(), matcher = matcher)
        val sentence = imperative(r.body)
        val proposals = Brain.split(Utterance(sentence), ctx)?.map { it.second }
            ?: listOfNotNull((Brain.decideLocally(Utterance(sentence), ctx).decision as? Decision.Run)?.proposal?.takeIf { it.confidence >= Arbiter.SURE })
        // More "and it ..." parts than understood requests: one was missed, or swallowed as an app's name.
        if (proposals.size < 1 + r.body.split(' ').count { it.startsWith("وي") && it.length >= 5 }) return null
        val steps = proposals.flatMap { steps(it) ?: return null }
        if (steps.any { !known(it.type) }) return null
        val shortcut = Shortcut(
            id = UUID.randomUUID().toString(), name = r.body.take(40),
            actions = steps.map { it.copy(id = UUID.randomUUID().toString()) }, createdAt = now, updatedAt = now,
        )
        return DesignResult(listOf(shortcut), emptyList())
    }

    private fun steps(p: Proposal) = (p.target as? Target.Intent)
        ?.takeIf { p.source == Source.INTENT_ENGINE && it.id != "EMERGENCY_SOS" }
        ?.let { IraqiIntentActionMapper.buildSteps(it.id, it.entity) }?.takeIf { it.isNotEmpty() }

    private fun widget(body: String): DesignedWidget? {
        val words = body.split(' ').map { w -> listOf("لل", "ال", "ل").firstOrNull { w.startsWith(it) && w.length - it.length >= 2 }?.let { w.removePrefix(it) } ?: w }
        val kinds = words.map { w -> KINDS.entries.firstOrNull { w in it.value }?.key }
        val kind = kinds.filterNotNull().distinct().singleOrNull() ?: return null
        if (words.indices.any { kinds[it] == null && words[it] !in FILLER }) return null
        return DesignedWidget(kind, GlassWidgetConfig())
    }

    /** "يطفي" → "طفي": what the shortcut does, as the command that does it. */
    private fun imperative(body: String) = body.split(' ').joinToString(" ") { w -> verb(w)?.let { (and, v) -> and + v } ?: w }

    private fun verb(word: String): Pair<String, String>? {
        val and = if (word.startsWith("وي")) "و" else ""
        val w = word.removePrefix(and)
        if (!w.startsWith("ي") || w.length < 4) return null
        val v = w.drop(1)
        return listOf(v, "ا$v").firstOrNull { ArabicFold.concept(ArabicFold.stem(it)) != null }?.let { and to it }
    }
}
