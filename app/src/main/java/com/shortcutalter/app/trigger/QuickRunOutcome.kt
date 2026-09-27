package com.shortcutalter.app.trigger

import com.shortcutalter.core.model.Shortcut

/** What happened after matching a typed/spoken query against the library — see
 * [QuickRunExecutor]. */
sealed interface QuickRunOutcome {
    data class Ran(val shortcut: Shortcut) : QuickRunOutcome
    data class QueuedForUnlock(val shortcut: Shortcut) : QuickRunOutcome
    /** [SmartCommand] or [com.shortcutalter.app.nlu.IraqiIntentCommand] matched and ran it
     * directly (a computed answer, a contact call...). [resultText] is the ephemeral
     * shortcut's own "Show Result" output when it had one (a battery %, the current time...)
     * — a caller should echo that verbatim rather than a generic "done" when present; `null`
     * means it really was just an action with nothing to report back (a call placed, an
     * alarm set), same as before this field existed. */
    data class SmartHandled(val resultText: String? = null) : QuickRunOutcome
    data object NoMatch : QuickRunOutcome
    /** [ProfanityFilter] flagged the query before any matching was even attempted —
     * [message] is a random generic apology, never the specific query echoed back. */
    data class Blocked(val message: String) : QuickRunOutcome
}
