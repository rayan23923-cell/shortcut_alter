package com.shortcutalter.app.nlu

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shortcutalter.core.voice.AppSearchCommand
import com.shortcutalter.core.voice.ContextualCommandParser
import com.shortcutalter.core.voice.SearchApp
import java.net.URLEncoder

/**
 * Understands the context of a spoken sentence ("افتح يوتيوب على الصيصان") and opens the
 * named app straight on its search results. Parsing is offline ([ContextualCommandParser]);
 * launching only uses explicit intents and plain links, so no package-visibility or other
 * sensitive permission is needed. Each app is tried in-app first, then in the browser.
 */
object ContextualSearchCommand {

    fun parse(query: String): AppSearchCommand? = ContextualCommandParser.parse(query)

    /** True if [command] was opened. */
    fun launch(context: Context, command: AppSearchCommand): Boolean {
        val app = command.app
        val q = command.query.trim()
        val pkg = app.packageName
        val candidates = mutableListOf<Intent>()

        if (q.isEmpty()) {
            pkg?.let { p -> context.packageManager.getLaunchIntentForPackage(p)?.let(candidates::add) }
            if (candidates.isEmpty()) return false
        } else if (command.navigate) {
            val dest = URLEncoder.encode(q, "UTF-8")
            candidates += view("google.navigation:q=$dest", pkg)
            candidates += view("https://www.google.com/maps/dir/?api=1&destination=$dest", null)
        } else {
            when (app) {
                SearchApp.YOUTUBE -> candidates += Intent(Intent.ACTION_SEARCH).setPackage(pkg).putExtra("query", q)
                SearchApp.GOOGLE -> candidates += Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q)
                else -> Unit
            }
            app.appUrl(q)?.let { candidates += view(it, pkg) }
            candidates += view(app.webUrl(q), pkg)
            candidates += view(app.webUrl(q), null)
        }

        // A new search must replace the one already open: an app that is already running
        // (YouTube, TikTok...) otherwise just comes back to front showing the old results.
        val fresh = q.isNotEmpty() && !command.navigate
        for (intent in candidates) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (fresh && intent.`package` != null) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        return false
    }

    private fun view(uri: String, pkg: String?) =
        Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply { if (pkg != null) setPackage(pkg) }
}
