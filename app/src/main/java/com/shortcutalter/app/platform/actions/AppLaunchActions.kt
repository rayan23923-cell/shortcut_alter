package com.shortcutalter.app.platform.actions

import android.content.Context
import android.content.Intent
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/**
 * "Open App" by name — the gap `device.run_intent` doesn't cleanly fill: setting just
 * a package on an `Intent` with no action doesn't resolve to anything (there's no
 * `ACTION_MAIN`/`CATEGORY_LAUNCHER`), so opening an app by name needs
 * `PackageManager.getLaunchIntentForPackage`, plus matching a human-typed name (the
 * app's visible label, "WhatsApp") to its package, the same way iOS Shortcuts' own
 * "Open App" action lets you pick by name rather than by bundle id.
 *
 * Finds candidates via `queryIntentActivities(ACTION_MAIN/CATEGORY_LAUNCHER)` rather
 * than `getInstalledApplications` — the former is exactly the query Android's Android
 * 11+ package-visibility model expects a `<queries>` intent-signature declaration for
 * (see the manifest), so this sees every launchable app without needing the
 * `QUERY_ALL_PACKAGES` permission (a sensitive permission Play Store scrutinizes
 * heavily, and unnecessary for "find apps a user could tap to open" specifically).
 */
class AppLaunchActions(private val context: Context) {

    val openApp = actionHandler(
        ActionDefinition(
            "apps.open_app", "Open App", ActionCategory.APPS,
            "Opens another installed app by its name (e.g. \"WhatsApp\") or exact package name.",
            listOf(ParamSpec("name", "App name or package", ParamKind.APP_PICKER, default = "{{input}}")),
        ),
    ) { input, ctx ->
        val query = input.text("name").trim()
        if (query.isBlank()) throw ShortcutException("No app name given")

        val packageManager = context.packageManager
        val launchIntent = packageManager.getLaunchIntentForPackage(query) ?: run {
            val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val candidates = packageManager.queryIntentActivities(launchable, 0)
            val match = candidates.firstOrNull { it.loadLabel(packageManager).toString().equals(query, ignoreCase = true) }
                ?: candidates.firstOrNull { it.loadLabel(packageManager).toString().contains(query, ignoreCase = true) }
                // A misheard name ("حسن المسلم" for "حصن المسلم"): the closest installed label.
                ?: com.shortcutalter.core.voice.AppNames.closest(query, candidates.map { it.loadLabel(packageManager).toString() })
                    ?.let { label -> candidates.firstOrNull { it.loadLabel(packageManager).toString() == label } }
                ?: throw ShortcutException("No installed app matches \"$query\"")
            packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
                ?: throw ShortcutException("\"${match.loadLabel(packageManager)}\" can't be opened directly")
        }
        context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ctx.lastResult
    }

    val all = listOf(openApp)
}
