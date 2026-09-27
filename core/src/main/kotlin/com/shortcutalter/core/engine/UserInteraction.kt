package com.shortcutalter.core.engine

/**
 * Port through which a running shortcut talks to the user. The Android app implements it
 * with Compose dialogs; tests use a scripted fake.
 *
 * Returning `null` means the user dismissed the prompt, which cancels the shortcut.
 */
interface UserInteraction {
    /** [value] is passed through untouched (not pre-flattened to text) so an image can render as one. */
    suspend fun showResult(title: String, value: Value)
    suspend fun askForInput(prompt: String, defaultValue: String): String?
    suspend fun chooseFromList(prompt: String, items: List<String>): Int?

    /** Asked automatically before any [com.shortcutalter.core.model.ActionDefinition.sensitive]
     * step — `true` to proceed, `false` to cancel the run. A background/headless
     * implementation (no one present to ask) must always return `false`: a sensitive
     * action never runs unattended just because nothing was there to say no. */
    suspend fun confirm(title: String, detail: String): Boolean
}

/** Thrown when the user dismisses an interaction; the run ends as [RunResult.Cancelled]. */
class UserCancelledException : Exception("Cancelled by user")
