package com.shortcutalter.app.trigger

import android.app.KeyguardManager
import android.content.Context
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.app.widget.QuickRunNotification
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut

/** Whether [SmartCommand]/[com.shortcutalter.app.nlu.IraqiIntentCommand] recognized a query,
 * and — when the ephemeral shortcut it ran ended in a "Show Result" step — the actual value
 * that step showed, so a caller (the voice/typed-command UI) can echo the real answer
 * ("76%", the current time...) instead of just a generic "done" acknowledgement. */
sealed interface QuickCommandResult {
    data object NotMatched : QuickCommandResult
    data class Matched(val resultText: String? = null) : QuickCommandResult
}

/**
 * Runs a throwaway (never saved) [Shortcut] built from [actions] through the same
 * [com.shortcutalter.core.engine.ShortcutRunner] pipeline every real, saved shortcut goes
 * through — permission checks, sensitive-step confirmation, and the headless result
 * notification all come for free that way, instead of duplicating call/contact/alarm/etc.
 * logic per caller. Shared by [SmartCommand] and
 * [com.shortcutalter.app.nlu.IraqiIntentCommand] (`internal`, not `private`, is enough since
 * both live in this same `:app` module) so neither duplicates the "locked? bail with a
 * notification instead of running blind" check — split out of [SmartCommand] once a second
 * caller needed the exact same behavior.
 *
 * Returns the run's final result as text, but ONLY when [actions] actually ends in an
 * explicit "Show Result" step — `RunResult.Success.output` is whatever the *last* step
 * happened to return regardless of whether anyone asked for it shown (e.g.
 * `communication.call` passes the dialed number straight through as its own output), so
 * using it unconditionally would read that number back out loud after every voice-placed
 * call. Requiring the explicit step keeps this to the deliberate "the user asked a
 * question" case (battery %, current time...), not an accidental one. `null` for a
 * locked/failed/cancelled run, or one with no such step, means "nothing further to say",
 * never "something went wrong silently".
 */
internal suspend fun runEphemeralShortcut(context: Context, name: String, actions: List<ActionStep>): String? {
    val keyguard = context.getSystemService(KeyguardManager::class.java)
    if (keyguard?.isKeyguardLocked == true) {
        QuickRunNotification.post(context, "Unlock your phone first to run this")
        return null
    }
    val shortcut = Shortcut(id = "smart-command", name = name, actions = actions)
    val container = (context.applicationContext as ShortcutAlterApp).container
    val result = container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
    if (actions.lastOrNull()?.type != "interaction.show_result") return null
    return (result as? RunResult.Success)?.output?.asText()?.takeIf { it.isNotBlank() }
}
