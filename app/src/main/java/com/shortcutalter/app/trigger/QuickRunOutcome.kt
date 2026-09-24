package com.shortcutalter.app.trigger

import com.shortcutalter.core.model.Shortcut

/** What happened after matching a typed/spoken query against the library — see
 * [QuickRunExecutor]. */
sealed interface QuickRunOutcome {
    data class Ran(val shortcut: Shortcut) : QuickRunOutcome
    data class QueuedForUnlock(val shortcut: Shortcut) : QuickRunOutcome
    /** No saved shortcut matched, but [SmartCommand] recognized and handled the query itself
     * (a math expression, a "call X" command) — it already gave its own feedback. */
    data object SmartHandled : QuickRunOutcome
    data object NoMatch : QuickRunOutcome
}
