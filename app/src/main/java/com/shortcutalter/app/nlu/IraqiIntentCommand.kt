package com.shortcutalter.app.nlu

import android.content.Context
import com.shortcutalter.app.trigger.runEphemeralShortcut

/**
 * Bridges [IraqiIntentMatcher]/[IraqiIntentActionMapper] into
 * [com.shortcutalter.app.trigger.QuickRunExecutor]'s resolution chain — same shape as
 * [com.shortcutalter.app.trigger.SmartCommand.tryHandle], tried right after it so a phrasing
 * [com.shortcutalter.app.trigger.SmartCommand]'s own narrower regexes already handle (its
 * feminine-ordinal alarm times, its call/math patterns) keeps working exactly as before —
 * this only gets a turn once that's already declined the query.
 */
object IraqiIntentCommand {
    /** True if this was recognized and handled (successfully or not) — the caller should
     * stop, rather than falling through to the AI fallback or "no match". */
    suspend fun tryHandle(context: Context, query: String): Boolean {
        val match = IraqiIntentMatcher.load(context).match(query) ?: return false
        val steps = IraqiIntentActionMapper.buildSteps(match.intent.id, match.remainder) ?: return false
        runEphemeralShortcut(context, "Iraqi Voice Command", steps)
        return true
    }
}
