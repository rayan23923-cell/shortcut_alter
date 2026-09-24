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
}
