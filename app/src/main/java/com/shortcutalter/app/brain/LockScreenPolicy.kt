package com.shortcutalter.app.brain

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import com.shortcutalter.app.nlu.IraqiIntentActionMapper
import com.shortcutalter.core.model.ActionStep
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * What may run while the phone is locked, like Siri: switches that show nothing private
 * (flashlight, volume, a timer, do-not-disturb, play/pause) run straight from the lock
 * screen; anything that opens an app, reads or contacts someone asks for the unlock first
 * (fingerprint / PIN on the system's own prompt) and then carries on by itself.
 *
 * One list for every caller: [Actuator] asks [allowedLocked] before running a decision, and
 * [com.shortcutalter.app.trigger.runEphemeralShortcut] asks [stepsAllowed] as the last guard.
 * To let a new action run on the lock screen, add its step type to [SAFE_STEPS] (or its
 * intent id to [SAFE_INTENTS] when it runs without steps) — only if it reveals nothing
 * and reaches no one.
 */
object LockScreenPolicy {
    /** Step types that show nothing private and reach no one. */
    val SAFE_STEPS = setOf(
        "device.torch", "device.set_volume", "device.adjust_volume", "device.set_brightness",
        "device.set_ringer_mode", "device.vibrate", "device.set_timer", "device.set_alarm",
        "device.battery_level", "device.is_charging", "date.current",
        "media.control", "media.speak_text", "math.calculate",
        "interaction.show_result", "interaction.notify",
    )

    /** Catalog intents that run without steps (see SystemIntentCommands) and are just as harmless. */
    val SAFE_INTENTS = setOf("TOGGLE_FLASHLIGHT", "SET_DND", "DISABLE_DND", "STOP_EXECUTION", "CANCEL", "CONFIRM", "MAKE_PDF")

    /** Smart-command kinds that are harmless (a call is not). */
    private val SAFE_SMART = setOf("alarm", "math")

    fun isLocked(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    fun stepsAllowed(steps: List<ActionStep>): Boolean = steps.isNotEmpty() && steps.all { it.type in SAFE_STEPS }

    /**
     * Whether [p] may run with the phone locked. [shortcutSteps] gives a saved shortcut's
     * steps by id (null when unknown, which means no).
     */
    fun allowedLocked(p: Proposal, shortcutSteps: (String) -> List<ActionStep>? = { null }): Boolean = when (val t = p.target) {
        is Target.Intent -> t.id in SAFE_INTENTS ||
            IraqiIntentActionMapper.buildSteps(t.id, t.entity)?.let(::stepsAllowed) == true
        is Target.Shortcut -> shortcutSteps(t.id)?.let(::stepsAllowed) == true
        is Target.Smart -> t.kind in SAFE_SMART
        is Target.AppSearch, is Target.Design -> false
    }

    /**
     * Shows the system's unlock prompt over [activity] (which must be showing on the lock
     * screen). True once the phone is unlocked, false if the user backed out.
     */
    suspend fun requestUnlock(activity: Activity): Boolean {
        val keyguard = activity.getSystemService(KeyguardManager::class.java) ?: return false
        if (!keyguard.isKeyguardLocked) return true
        return suspendCancellableCoroutine { cont ->
            keyguard.requestDismissKeyguard(activity, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { if (cont.isActive) cont.resume(true) }
                override fun onDismissCancelled() { if (cont.isActive) cont.resume(false) }
                override fun onDismissError() { if (cont.isActive) cont.resume(false) }
            })
        }
    }
}
