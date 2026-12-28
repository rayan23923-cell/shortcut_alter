package com.shortcutalter.app.trigger

import com.shortcutalter.core.model.Shortcut

/** What happened after matching a typed/spoken query against the library — see
 * [QuickRunExecutor]. */
sealed interface QuickRunOutcome {
    data class Ran(val shortcut: Shortcut) : QuickRunOutcome
    data class QueuedForUnlock(val shortcut: Shortcut) : QuickRunOutcome
    /** [SmartCommand] matched and ran it directly (a computed answer, a contact call...) —
     * it already gave its own feedback (e.g. the ephemeral shortcut's "Show Result" step),
     * so callers have nothing further to post/speak beyond acknowledging that *something*
     * happened, unlike [NoMatch] where nothing did. */
    data object SmartHandled : QuickRunOutcome
    data object NoMatch : QuickRunOutcome
    /** A question answered on the phone ("شكد الساعة"): [text] is the answer to say and show. */
    data class Answered(val text: String) : QuickRunOutcome
    /** [ProfanityFilter] flagged the query before any matching was even attempted —
     * [message] is a random generic apology, never the specific query echoed back. */
    data class Blocked(val message: String) : QuickRunOutcome
}
