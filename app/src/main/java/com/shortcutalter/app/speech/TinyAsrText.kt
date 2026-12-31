package com.shortcutalter.app.speech

/** What the engine reports after each piece of sound: see `Take::report` in tools/tinyasr. */
internal data class TinyAsrUpdate(val ended: Boolean, val settled: String, val open: String) {
    val isBlank get() = settled.isBlank() && open.isBlank()

    companion object {
        fun read(report: String): TinyAsrUpdate {
            val lines = report.split('\n')
            return TinyAsrUpdate(lines[0] == "1", lines.getOrElse(1) { "" }, lines.getOrElse(2) { "" })
        }
    }
}

internal object TinyAsrText {
    private val marks = Regex("[.…،,؛;:؟?!]+(?=\\s|$)")

    /** A command as Google would write it: no sentence marks ("7:30" and "2.5" stay, "قول له:" loses its colon). */
    fun command(text: String): String = text.replace(marks, "").replace(Regex("\\s+"), " ").trim()
}

/**
 * When a take is over, counted in sound heard rather than clock time, so a slow phone that
 * falls behind doesn't cut the speaker off.
 *
 * A command ends as soon as the engine says the sentence is finished. Dictation
 * ([longPauses]) goes on through sentence ends until the speaker is quiet for longer.
 */
internal class TinyAsrTakeEnd(private val longPauses: Boolean) {
    private var heardMs = 0L
    private var changedAt = 0L
    private var last: TinyAsrUpdate? = null

    fun isOver(update: TinyAsrUpdate, soundMs: Long): Boolean {
        heardMs += soundMs
        if (update.settled != last?.settled || update.open != last?.open) changedAt = heardMs
        last = update
        if (update.isBlank) return heardMs >= START_MS
        if (update.ended && !longPauses) return true
        return heardMs - changedAt >= (if (longPauses) LONG_QUIET_MS else QUIET_MS) || heardMs >= MAX_MS
    }

    companion object {
        const val START_MS = 8_000L
        const val QUIET_MS = 1_800L
        const val LONG_QUIET_MS = 3_000L
        const val MAX_MS = 60_000L
    }
}
