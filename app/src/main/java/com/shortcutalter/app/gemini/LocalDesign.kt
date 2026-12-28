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
        GlassWidgetKind.SYSTEM to setOf("بطاريه", "شحن", "battery"),
        GlassWidgetKind.TODO to setOf("مهام", "todo", "tasks"),
        GlassWidgetKind.MEDIA to setOf("موسيقي", "اغاني", "music"),
        GlassWidgetKind.PHOTO to setOf("صوره", "photo"),
        GlassWidgetKind.ALARM to setOf("منبه", "alarm"),
        GlassWidgetKind.SEARCH to setOf("بحث", "search"),
    )
    private val NOT_VERBS = setOf("يوتيوب", "يوم", "يمين", "يسار", "يا")
    private val FILLER = setOf("يعرض", "يعرف", "يبين", "نسبه", "مواقيت", "وقت", "اوقات", "شاشه", "رييسيه", "علي", "the", "my", "on", "home", "screen")

    fun build(request: String, matcher: IraqiIntentMatcher?, known: (String) -> Boolean, now: Long = System.currentTimeMillis()): DesignResult? {
        val r = DesignRequest.parse(request) ?: return null
        if (r.widget) return widget(r.body)?.let { DesignResult(emptyList(), listOf(it)) }
        val ctx = BrainContext(shortcuts = emptyList(), matcher = matcher)
        // Every part must be understood.
        val proposals = parts(r.body).flatMap { part -> understand(part, ctx) ?: return null }
        val steps = proposals.flatMap { steps(it) ?: return null }
        if (steps.isEmpty() || steps.any { !known(it.type) }) return null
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

    /** What one part does, tried as the command that does it: "يطفي الصوت" → "طفي الصوت", "ينص الصوت" → "نصي الصوت". */
    private fun understand(part: List<String>, ctx: BrainContext): List<Proposal>? {
        val first = part.first().let { if (it.startsWith("وي")) it.drop(1) else it }
        val stem = first.removePrefix("ي")
        val verbs = if (stem == first) listOf(first) else listOf(stem, "ا$stem", "${stem}ي", first)
        return verbs.sortedBy { if (isVerb(it)) 0 else 1 }.firstNotNullOfOrNull { verb ->
            val said = Utterance((listOf(verb) + part.drop(1)).joinToString(" "))
            val found = Brain.split(said, ctx)?.map { it.second }
                ?: listOfNotNull((Brain.decideLocally(said, ctx).decision as? Decision.Run)?.proposal?.takeIf { it.confidence >= Arbiter.SURE })
            // An unknown verb must not become the name of an app to open.
            found.takeIf { it.isNotEmpty() && (isVerb(verb) || it.none { p -> (p.target as? Target.Intent)?.id == "OPEN_APP" }) }
        }
    }

    private fun isVerb(word: String) = ArabicFold.concept(ArabicFold.stem(word)) != null

    /** "يعلي الصوت يشغل الفلاش" → one part per "it does ..." verb, joined with "و" or not. */
    private fun parts(body: String): List<List<String>> {
        val out = mutableListOf<MutableList<String>>()
        for (w in body.split(' ').filter { it.isNotBlank() }) {
            val opens = w.removePrefix("و").let { it.startsWith("ي") && it.length >= 3 && it !in NOT_VERBS }
            if (out.isEmpty() || opens) out += mutableListOf(w) else out.last() += w
        }
        return out
    }
}
