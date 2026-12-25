package com.shortcutalter.app.trigger

import android.content.Context
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.brain.LockScreenPolicy
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.app.widget.QuickRunNotification
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut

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
 */
internal suspend fun runEphemeralShortcut(context: Context, name: String, actions: List<ActionStep>) {
    // Harmless switches (flashlight, volume, a timer...) run on the lock screen too.
    if (LockScreenPolicy.isLocked(context) && !LockScreenPolicy.stepsAllowed(actions)) {
        QuickRunNotification.post(context, "Unlock your phone first to run this")
        return
    }
    val shortcut = Shortcut(id = "smart-command", name = name, actions = actions)
    val container = (context.applicationContext as ShortcutAlterApp).container
    container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
}
