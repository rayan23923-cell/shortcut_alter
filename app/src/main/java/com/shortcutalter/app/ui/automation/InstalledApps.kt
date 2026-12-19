package com.shortcutalter.app.ui.automation

import android.content.Context
import android.content.Intent
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.RuleVoiceParser

data class InstalledApp(val packageName: String, val label: String)

/** Launchable apps (visible through the manifest's launcher <queries>), sorted by name. */
object InstalledApps {
    fun load(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    /** Best match for a spoken app name: the longest label that appears in what was said,
     * or that what was said appears in. */
    fun resolver(apps: List<InstalledApp>): (String) -> AutoAction.OpenApp? = { spoken ->
        val said = RuleVoiceParser.normalize(spoken)
        apps.map { it to RuleVoiceParser.normalize(it.label) }
            .filter { (_, label) -> label.length >= 2 && (said.contains(label) || label.contains(said)) }
            .maxByOrNull { (_, label) -> label.length }
            ?.let { (app, _) -> AutoAction.OpenApp(app.packageName, app.label) }
    }
}
