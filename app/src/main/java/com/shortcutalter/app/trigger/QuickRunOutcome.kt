package com.shortcutalter.app.trigger

import com.shortcutalter.core.model.Shortcut

/** What happened after matching a typed/spoken query against the library — see
 * [QuickRunExecutor]. */
sealed interface QuickRunOutcome {
    data class Ran(val shortcut: Shortcut) : QuickRunOutcome
    data class QueuedForUnlock(val shortcut: Shortcut) : QuickRunOutcome
    data object NoMatch : QuickRunOutcome
}
