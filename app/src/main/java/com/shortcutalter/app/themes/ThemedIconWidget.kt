package com.shortcutalter.app.themes

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.shortcutalter.app.R

/**
 * A 1x1 home-screen widget that looks like an app icon in the active theme's style. Launchers
 * draw the publishing app's badge on pinned shortcuts; a widget carries no badge, so this is
 * how themed icons appear clean. Each widget id maps to the package it opens.
 */
class ThemedIconWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val edit = prefs(context).edit()
        ids.forEach { edit.remove(key(it)) }
        edit.apply()
    }

    companion object {
        private const val PIN_REQUEST = 7400
        const val EXTRA_PACKAGE = "themed_icon_package"

        private fun prefs(context: Context) =
            context.applicationContext.getSharedPreferences("themed_icon_widgets", Context.MODE_PRIVATE)

        private fun key(id: Int) = "w_$id"

        fun packageOf(context: Context, id: Int): String? = prefs(context).getString(key(id), null)

        fun bind(context: Context, id: Int, pkg: String) {
            prefs(context).edit().putString(key(id), pkg).apply()
            update(context, AppWidgetManager.getInstance(context), id)
        }

        fun isPinSupported(context: Context) =
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

        /** Asks the launcher to place an icon widget for [pkg]; [ThemedIconPinReceiver] binds it. */
        fun requestPin(context: Context, pkg: String): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val callback = Intent(context, ThemedIconPinReceiver::class.java)
                .putExtra(EXTRA_PACKAGE, pkg)
                .setData(Uri.parse("shortcutalter://themed-icon/pin/$pkg"))
            // Mutable so the launcher can fill in EXTRA_APPWIDGET_ID; the intent is explicit.
            val pending = PendingIntent.getBroadcast(
                context, PIN_REQUEST, callback,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            return manager.requestPinAppWidget(ComponentName(context, ThemedIconWidget::class.java), null, pending)
        }

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, ThemedIconWidget::class.java))
                .forEach { update(context, manager, it) }
        }

        private fun style(context: Context): IconStyle =
            ThemeApplier.activeIconStyle(context) ?: WamidThemes.all.first().icon

        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_themed_icon)
            val pkg = packageOf(context, id)
            val pm = context.packageManager
            val launch = pkg?.let { pm.getLaunchIntentForPackage(it) }
            if (pkg != null && launch != null) {
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                ThemeArt.themedIcon(context, pkg, style(context), 192)?.let { views.setImageViewBitmap(R.id.themed_icon, it) }
                views.setTextViewText(R.id.themed_label, label)
                views.setContentDescription(R.id.themed_root, label)
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                views.setOnClickPendingIntent(
                    R.id.themed_root,
                    PendingIntent.getActivity(context, id, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
            } else {
                views.setImageViewResource(R.id.themed_icon, R.drawable.ic_themed_icon_placeholder)
                views.setTextViewText(R.id.themed_label, context.getString(R.string.themes_icon_widget_pick))
                val open = Intent(context, ThemesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                views.setOnClickPendingIntent(
                    R.id.themed_root,
                    PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
            }
            manager.updateAppWidget(id, views)
        }
    }
}

/** Receives the launcher's "placed" callback and binds the new widget id to its app. */
class ThemedIconPinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val pkg = intent.getStringExtra(ThemedIconWidget.EXTRA_PACKAGE) ?: return
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        ThemedIconWidget.bind(context, id, pkg)
    }
}
