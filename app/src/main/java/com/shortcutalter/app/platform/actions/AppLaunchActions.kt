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
        val launchIntent = categoryIntentFor(query)
            ?: packageManager.getLaunchIntentForPackage(query)
            ?: run {
                val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val candidates = packageManager.queryIntentActivities(launchable, 0)
                val match = candidates.firstOrNull { it.loadLabel(packageManager).toString().equals(query, ignoreCase = true) }
                    ?: candidates.firstOrNull { it.loadLabel(packageManager).toString().contains(query, ignoreCase = true) }
                    ?: throw ShortcutException("No installed app matches \"$query\"")
                packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
                    ?: throw ShortcutException("\"${match.loadLabel(packageManager)}\" can't be opened directly")
            }
        context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ctx.lastResult
    }

    /** A generic/localized name for one of the handful of app roles Android itself
     * defines a `CATEGORY_APP_*` selector for ("calendar", "الكالندر", "التقويم" all mean
     * the same thing here) resolves to whichever app the device actually treats as that
     * role, sidestepping the exact-label match below entirely — no alias table entry
     * could otherwise guess a specific OEM's installed label (or its language) for its
     * calendar/browser/gallery/etc. app. Only for names in [CATEGORY_ALIASES]: anything
     * else (a real app's own name, "WhatsApp") still goes through the label match. */
    private fun categoryIntentFor(query: String): Intent? {
        val category = CATEGORY_ALIASES[query.lowercase()] ?: return null
        val selector = Intent(Intent.ACTION_MAIN).addCategory(category)
        return selector.takeIf { context.packageManager.resolveActivity(it, 0) != null }
    }

    companion object {
        private val CATEGORY_ALIASES: Map<String, String> = buildMap {
            fun alias(category: String, vararg names: String) = names.forEach { put(it, category) }
            alias(Intent.CATEGORY_APP_CALENDAR, "calendar", "كالندر", "الكالندر", "تقويم", "التقويم", "رزنامة", "الرزنامة")
            alias(Intent.CATEGORY_APP_BROWSER, "browser", "متصفح", "المتصفح", "كروم", "chrome")
            alias(Intent.CATEGORY_APP_CONTACTS, "contacts", "جهات الاتصال", "جهات اتصال", "الأسماء", "الاسماء")
            alias(Intent.CATEGORY_APP_EMAIL, "email", "بريد", "البريد", "ايميل", "الايميل", "الإيميل")
            alias(Intent.CATEGORY_APP_GALLERY, "gallery", "معرض", "المعرض", "الصور", "صور")
            alias(Intent.CATEGORY_APP_MAPS, "maps", "خرائط", "الخرائط", "خريطة", "خارطة")
            alias(Intent.CATEGORY_APP_MESSAGING, "messages", "رسائل", "الرسائل")
            alias(Intent.CATEGORY_APP_MUSIC, "music", "موسيقى", "الموسيقى", "اغاني", "الأغاني", "أغاني")
            alias(Intent.CATEGORY_APP_CALCULATOR, "calculator", "حاسبة", "الحاسبة")
        }
    }

    val all = listOf(openApp)
}
