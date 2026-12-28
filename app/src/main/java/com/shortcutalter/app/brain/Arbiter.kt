package com.shortcutalter.app.brain

import com.shortcutalter.core.voice.IntentEngine

/**
 * Pure decision policy, no Android: from all proposals pick one to run, ask between close
 * ones, or give up. Kept small and table-like on purpose, so a change to *how* Wamid decides
 * is one reviewed edit here plus a corpus run (see docs/VOICE_BRAIN.md), never scattered
 * if-chains across the app.
 */
object Arbiter {
    /** Act without asking at or above this. */
    const val SURE = 0.74

    /** Offer as a "did you mean" choice at or above this. */
    const val SUGGEST = 0.5

    /** The winner must lead the runner-up (a different target) by this much. */
    const val MARGIN = 0.05

    fun decide(proposals: List<Proposal>): Decision {
        val ranked = dedupe(proposals).sortedWith(compareByDescending<Proposal> { it.confidence }.thenBy { it.source.ordinal })
        val best = ranked.firstOrNull() ?: return Decision.Nothing
        if (best.confidence >= SURE) {
            val runner = ranked.getOrNull(1)
            if (runner == null || best.confidence - runner.confidence >= MARGIN || runner.confidence < SURE ||
                best.source.ordinal < runner.source.ordinal && best.source in DECISIVE
            ) {
                return Decision.Run(best)
            }
        }
        val options = ranked.filter { it.confidence >= SUGGEST }.take(3)
        return when {
            options.size >= 2 -> Decision.Ask(options)
            options.size == 1 && best.confidence >= SURE -> Decision.Run(best)
            options.size == 1 -> Decision.Ask(options)
            else -> Decision.Nothing
        }
    }

    /** Whether asking an AI model is worth it: nothing sure, or a close call. */
    fun unsure(decision: Decision): Boolean = decision !is Decision.Run && decision !is Decision.Blocked

    /** Sources whose word is final when they are sure (the user's own words and names). */
    private val DECISIVE = setOf(Source.DESIGN, Source.APP_SEARCH, Source.LEARNED, Source.SHORTCUT_EXACT, Source.REMEMBERED)

    /**
     * One proposal per *meaning*. Two understanders reading the same request their own way
     * ("افتح يوتيوب على ..." as an app search and as the catalog's APP_SEARCH) are agreement,
     * not a close call: the group keeps its highest confidence, carried by its most specific
     * member (earliest [Source]), which knows the most about how to run it.
     */
    private fun dedupe(proposals: List<Proposal>): List<Proposal> =
        proposals.groupBy { meaning(it.target) }.map { (_, ps) ->
            ps.minBy { it.source.ordinal }.copy(confidence = ps.maxOf { it.confidence })
        }

    /** Targets that do the same thing share a meaning key. Extend [SAME_INTENTS] for catalog twins. */
    fun meaning(t: Target): String = when (t) {
        is Target.Shortcut -> "s:${t.id}"
        is Target.Intent -> intentKey(t.id)
        is Target.AppSearch -> intentKey(if (t.navigate) "NAVIGATE_TO_PLACE" else "APP_SEARCH")
        is Target.Design -> "design"
        is Target.Smart -> intentKey(
            when (t.kind) {
                "call" -> "DIAL_CONTACT"
                "alarm" -> "SET_ALARM"
                else -> "CALCULATE_MATH"
            },
        )
    }

    private fun intentKey(id: String) = "i:" + (SAME_INTENTS.firstOrNull { id in it }?.first() ?: id)

    /** Catalog intents that do the same thing; the first id names the group. */
    val SAME_INTENTS: List<Set<String>> = IntentEngine.CATALOG_EQUIVALENTS.map { it.sorted().toCollection(LinkedHashSet()) } 
}
