package com.shortcutalter.app.brain

/**
 * The data that flows through Wamid's command brain. See docs/VOICE_BRAIN.md for the whole
 * picture: [Understander]s turn an [Utterance] into [Proposal]s, the [Arbiter] turns those
 * into one [Decision], and the [Actuator] carries the decision out.
 */

/** One typed or spoken request. [alternatives] are the recogniser's other guesses, best first. */
data class Utterance(val text: String, val alternatives: List<String> = emptyList(), val partial: Boolean = false)

/** What a proposal would do if chosen. */
sealed interface Target {
    /** A saved shortcut, by id. */
    data class Shortcut(val id: String, val name: String) : Target

    /** A built-in command of the intent catalog, with its entity in the form its runner reads. */
    data class Intent(val id: String, val label: String, val entity: String, val fromAi: Boolean = false) : Target

    /** Open an app straight on its search ("افتح يوتيوب على ..."). */
    data class AppSearch(val app: String, val query: String, val navigate: Boolean) : Target

    /** A call / alarm / math answer handled by SmartCommand. */
    data class Smart(val kind: String, val detail: String) : Target

    /** Build or change something ("سويلي اختصار ...", "لمن اشبك الشاحن ..."): handed to the talk
     * screen (app/speak), or for a widget to the Gemini page, with [request]. */
    data class Design(val request: String, val kind: DesignKind) : Target
}

/** What a [Target.Design] is about: a new shortcut or widget, an automation, or a saved shortcut. */
enum class DesignKind { SHORTCUT, WIDGET, AUTOMATION, EDIT, DELETE }

/** Who proposed it: used for tracing, tests and tie-breaking. */
enum class Source { FOLLOW_UP, DESIGN, APP_SEARCH, APP_NAME, LEARNED, SHORTCUT_EXACT, SHORTCUT_LOOSE, SMART, INTENT_ENGINE, REMEMBERED, AI }

/**
 * One reading of the utterance. [confidence] is on one scale for every source:
 * ≥ [Arbiter.SURE] acts without asking, ≥ [Arbiter.SUGGEST] is worth offering.
 */
data class Proposal(val target: Target, val confidence: Double, val source: Source, val note: String = "")

sealed interface Decision {
    data class Run(val proposal: Proposal) : Decision
    /** Close readings: ask "did you mean ...?". */
    data class Ask(val options: List<Proposal>) : Decision
    data object Nothing : Decision
    data class Blocked(val message: String) : Decision
}

/** Why the brain decided what it did, for logs, tests and a future debug screen. */
data class Trace(val utterance: String, val proposals: List<Proposal>, val decision: Decision, val escalatedToAi: Boolean)
