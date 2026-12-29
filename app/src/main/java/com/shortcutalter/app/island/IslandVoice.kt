package com.shortcutalter.app.island

/** What the assistant's card in the island shows. VoiceRunActivity does the listening and
 * thinking and sends one of these whenever something changes. */
data class IslandVoice(
    val name: String,
    /** What was heard, or what the assistant says; a prompt while nothing was [heard] yet. */
    val text: String,
    val heard: Boolean,
    val listening: Boolean,
    /** What the words are understood to mean, and whether that is settled. */
    val meaning: String = "",
    val sure: Boolean = false,
    val hint: String = "",
    /** "Did you mean ...?" */
    val choices: List<Button> = emptyList(),
    /** Yes / no / undo. */
    val replies: List<Button> = emptyList(),
) {
    /** Compared by label only: the action behind it is rebuilt on every update. */
    class Button(val label: String, val onTap: () -> Unit) {
        override fun equals(other: Any?) = other is Button && other.label == label
        override fun hashCode() = label.hashCode()
    }

    companion object {
        /** How loud the user speaks now, 0..1: the orb reads it while it draws. */
        @Volatile var level = 0f
    }
}
