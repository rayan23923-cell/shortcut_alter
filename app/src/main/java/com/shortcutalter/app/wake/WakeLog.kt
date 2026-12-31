package com.shortcutalter.app.wake

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A plain-text diary of what the assistant's listener did on this phone: mic opened, closed
 * or taken away, every sound it judged (score, verdict), wakes, how long the screen took to
 * come up, recognition errors. Kept on the phone (last ~1500 lines) and shared only when the
 * user taps "Send diagnostics" in the wake word settings, so fixes come from what really
 * happens on their phone instead of guesses. No audio and no recognised words are written.
 */
object WakeLog {
    private const val MAX_LINES = 1500
    private val time = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    private var file: File? = null
    private val lines = ArrayDeque<String>()
    private var dirty = 0

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.applicationContext.filesDir, "wake/diagnostics.log")
        file = f
        runCatching { if (f.exists()) lines.addAll(f.readLines().takeLast(MAX_LINES)) }
    }

    @Synchronized
    fun add(event: String) {
        lines.addLast("${time.format(Date())} $event")
        while (lines.size > MAX_LINES) lines.removeFirst()
        if (++dirty >= 10) flush()
    }

    @Synchronized
    fun flush() {
        dirty = 0
        val f = file ?: return
        runCatching {
            f.parentFile?.mkdirs()
            f.writeText(lines.joinToString("\n"))
        }
    }

    /** The diary with a short header about the phone, ready to share. */
    @Synchronized
    fun report(context: Context): String {
        flush()
        val pm = context.getSystemService(android.os.PowerManager::class.java)
        val store = WakeWordStore(context)
        val header = listOf(
            "Wamid wake-word diagnostics",
            "Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
            "Battery optimisation lifted: ${pm?.isIgnoringBatteryOptimizations(context.packageName)}",
            "Overlay allowed: ${Build.VERSION.SDK_INT < 23 || android.provider.Settings.canDrawOverlays(context)}",
            "Enabled: ${store.enabled}, ear: TinyASR ${com.shortcutalter.app.speech.TinyAsrModel.language(context)} ready=${com.shortcutalter.app.speech.TinyAsrModel.isReady(context)}, running: ${WakeWordService.isRunning}",
            "----",
        )
        // Newest last, and only the latest stretch: a long diary pasted into a chat gets cut at
        // the end, which hid every line of a new build (owner 2026-12-26).
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        val recent = lines.toList().takeLast(SHARE_LINES)
        return (header.dropLast(1) + "App: $version, lines ${recent.size} of ${lines.size} (newest at the end)" + "----" + recent).joinToString("\n")
    }

    @Synchronized
    fun clear() {
        lines.clear()
        flush()
    }

    /** About 15,000 characters: fits a chat message whole. */
    private const val SHARE_LINES = 250
}
