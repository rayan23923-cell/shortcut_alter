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
        context.startActivity(resolveLaunchIntent(input.text("name")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ctx.lastResult
    }

    /**
     * Plan phase 9a — Android has no public API for a third-party app to force two
     * arbitrary other apps into split screen; entering multi-window is the system's /
     * launcher's call (usually a drag from Recents). The closest real thing is
     * `FLAG_ACTIVITY_LAUNCH_ADJACENT` (API 24+), which opens the second app in the
     * adjacent pane *only if the device is already in multi-window mode* — tablets,
     * foldables, Samsung DeX. On a normal phone in full screen it just opens the two
     * apps one after the other, so the description says so up front instead of
     * promising a split the platform won't give us.
     */
    val openTwoSplit = actionHandler(
        ActionDefinition(
            "apps.open_two_split", "Open Two Apps (Split Screen)", ActionCategory.APPS,
            "Opens two apps side by side when the device is already in split-screen / multi-window mode " +
                "(tablets, foldables, DeX). On a phone in full screen, Android opens them one after the other instead.",
            listOf(
                ParamSpec("first", "First app", ParamKind.APP_PICKER),
                ParamSpec("second", "Second app", ParamKind.APP_PICKER, default = "{{input}}"),
            ),
        ),
    ) { input, ctx ->
        // Resolve both before launching either, so a typo in the second app doesn't
        // leave the first one open on its own.
        val first = resolveLaunchIntent(input.text("first"))
        val second = resolveLaunchIntent(input.text("second"))
        context.startActivity(first.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        context.startActivity(second.addFlags(SplitLaunch.ADJACENT_FLAGS))
        ctx.lastResult
    }

    private fun resolveLaunchIntent(rawQuery: String): Intent {
        val query = rawQuery.trim()
        if (query.isBlank()) throw ShortcutException("No app name given")

        val packageManager = context.packageManager
        packageManager.getLaunchIntentForPackage(query)?.let { return it }
        val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val candidates = packageManager.queryIntentActivities(launchable, 0)
        val labels = candidates.map { it.loadLabel(packageManager).toString() }
        val index = AppNameMatcher.bestMatch(labels, query)
            ?: throw ShortcutException("No installed app matches \"$query\"")
        val match = candidates[index]
        return packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: throw ShortcutException("\"${labels[index]}\" can't be opened directly")
    }

    val all = listOf(openApp, openTwoSplit)
}

/** Pure logic split out so it's unit-testable without a Context, same as [PhoneNumbers.sanitize]. */
object AppNameMatcher {
    /** Index of the label matching [query]: an exact (case-insensitive) label wins over a partial one. */
    fun bestMatch(labels: List<String>, query: String): Int? {
        val q = query.trim()
        if (q.isEmpty()) return null
        return labels.indexOfFirst { it.equals(q, ignoreCase = true) }.takeIf { it >= 0 }
            ?: labels.indexOfFirst { it.contains(q, ignoreCase = true) }.takeIf { it >= 0 }
    }
}

object SplitLaunch {
    /**
     * Flags for the second app of [AppLaunchActions.openTwoSplit]. `MULTIPLE_TASK` is what
     * the platform docs pair with `LAUNCH_ADJACENT` so the adjacent pane gets its own task
     * rather than the system just bringing an existing one forward in place.
     */
    const val ADJACENT_FLAGS: Int =
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
}
