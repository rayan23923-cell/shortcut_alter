package com.shortcutalter.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Remembers the last crash on the phone itself (nothing is sent anywhere), so that on the
 * next launch the user can choose to share the report. Testers of a sideloaded build have
 * no Play Console vitals, and "it closed" is not enough to fix a bug.
 *
 * The report holds the app version, the Android version and model, and the stack trace:
 * no shortcut contents, no typed text.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { File(app.filesDir, FILE).writeText(report(app, thread, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun report(context: Context, thread: Thread, error: Throwable): String {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
        return buildString {
            appendLine("Wamid $version (${BuildConfig.BUILD_TYPE})")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(trace.take(12_000))
        }
    }

    /** If the app crashed last time, asks once whether to share the report. */
    fun offerReport(activity: Activity) {
        val file = File(activity.filesDir, FILE)
        if (!file.exists()) return
        val text = runCatching { file.readText() }.getOrNull()
        file.delete()
        if (text.isNullOrBlank()) return
        AlertDialog.Builder(activity)
            .setTitle(R.string.crash_title)
            .setMessage(R.string.crash_body)
            .setPositiveButton(R.string.crash_share) { _, _ ->
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, activity.getString(R.string.crash_subject))
                    .putExtra(Intent.EXTRA_TEXT, text)
                com.shortcutalter.app.platform.SafeStart.activity(activity, Intent.createChooser(send, null))
            }
            .setNegativeButton(R.string.crash_dismiss, null)
            .show()
    }
}
