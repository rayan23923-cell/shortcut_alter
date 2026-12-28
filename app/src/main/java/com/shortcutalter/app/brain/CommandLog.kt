package com.shortcutalter.app.brain

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What the user said and what Wamid made of it, one line per request: the text Google
 * returned (and its other guesses), the decision, and what happened next (ran, nothing,
 * a correction, an undo). Kept only on the phone (last 500 requests) and shared only when
 * the user taps "Share my commands" in Settings > Voice & assistant, or turned off there.
 *
 * Its purpose is the corpus: each shared line is ready to become a line of
 * app/src/test/resources/brain/corpus.tsv, so the brain is improved from the user's real
 * sentences (CLAUDE.md, docs/VOICE_BRAIN.md "The corpus").
 */
object CommandLog {
    private const val MAX = 500
    private const val PREFS = "command_log"
    private val time = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    fun enabled(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on", true)

    fun setEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on", on).apply()
        if (!on) clear(context)
    }

    private fun file(context: Context) = File(context.applicationContext.filesDir, "brain/commands.tsv")

    /** [heard]: the chosen text; [others]: the recogniser's other guesses; [result]: what happened. */
    @Synchronized
    fun add(context: Context, heard: String, others: List<String>, decision: String, result: String) {
        if (!enabled(context) || heard.isBlank()) return
        val f = file(context)
        runCatching {
            f.parentFile?.mkdirs()
            val clean = { s: String -> s.replace('\t', ' ').replace('\n', ' ').trim() }
            val line = listOf(time.format(Date()), clean(heard), decision, clean(result), others.filter { it != heard }.take(3).joinToString(" | ", transform = clean)).joinToString("\t")
            val lines = (if (f.exists()) f.readLines() else emptyList()) + line
            f.writeText(lines.takeLast(MAX).joinToString("\n") + "\n")
        }
    }

    fun count(context: Context): Int = runCatching { file(context).takeIf { it.exists() }?.readLines()?.count { it.isNotBlank() } ?: 0 }.getOrDefault(0)

    /** The log as text to share: a short header, then one request per line. */
    fun report(context: Context): String {
        val body = runCatching { file(context).readText() }.getOrDefault("")
        return "Wamid commands (time\theard\tunderstood\tresult\tother guesses)\n$body"
    }

    fun clear(context: Context) {
        file(context).delete()
    }

    /** A decision in the corpus's own words (intent:ID, shortcut:NAME, search:APP, smart:KIND, ask, nothing). */
    fun label(d: Decision?): String = when (d) {
        is Decision.Run -> label(d.proposal)
        is Decision.Ask -> "ask:" + d.options.joinToString(",") { label(it) }
        is Decision.Blocked -> "blocked"
        else -> "nothing"
    }

    fun label(p: Proposal): String = when (val t = p.target) {
        is Target.Intent -> "intent:${t.id}"
        is Target.Shortcut -> "shortcut:${t.name}"
        is Target.AppSearch -> "search:${t.app}"
        is Target.Smart -> "smart:${t.kind}"
        is Target.Design -> if (t.widget) "design:widget" else "design:shortcut"
    }
}
