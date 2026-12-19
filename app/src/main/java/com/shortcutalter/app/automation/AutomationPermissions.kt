package com.shortcutalter.app.automation

import android.Manifest
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets

object AutomationPermissions {
    fun hasDnd(context: Context) = context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun hasOverlay(context: Context) = Settings.canDrawOverlays(context)

    fun hasLocation(context: Context) = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        .any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** A prayer widget already fixes the city; otherwise location decides it. */
    fun hasPrayerPlace(context: Context): Boolean {
        if (hasLocation(context)) return true
        val placed = runCatching {
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, GlassWidgets.providerClass(GlassWidgetKind.PRAYER))).isNotEmpty()
        }.getOrDefault(false)
        return placed
    }

    fun dndSettings() = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    fun overlaySettings(context: Context) =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    fun granted(context: Context, need: AutomationNeed) = when (need) {
        AutomationNeed.NOTIFICATIONS -> AutomationActions.canNotify(context)
        AutomationNeed.DND_ACCESS -> hasDnd(context)
        AutomationNeed.OVERLAY -> hasOverlay(context)
        AutomationNeed.LOCATION -> hasPrayerPlace(context)
    }
}
