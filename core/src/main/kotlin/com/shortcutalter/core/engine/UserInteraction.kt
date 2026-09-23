package com.shortcutalter.core.engine

/**
 * Port through which a running shortcut talks to the user. The Android app implements it
 * with Compose dialogs; tests use a scripted fake.
 *
 * Returning `null` means the user dismissed the prompt, which cancels the shortcut.
 */
interface UserInteraction {
    suspend fun showResult(title: String, text: String)
    suspend fun askForInput(prompt: String, defaultValue: String): String?
    suspend fun chooseFromList(prompt: String, items: List<String>): Int?
}

/** Thrown when the user dismisses an interaction; the run ends as [RunResult.Cancelled]. */
class UserCancelledException : Exception("Cancelled by user")
