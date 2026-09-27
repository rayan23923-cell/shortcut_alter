package com.shortcutalter.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp

/**
 * Renders each placed widget instance via [RemoteViews] (a home-screen widget can't
 * host Compose directly) and wires its tap to [RunShortcutActivity]. [WidgetConfigActivity]
 * is what actually assigns a shortcut to a newly placed widget — this class only
 * (re)draws existing ones and cleans up [WidgetShortcutStore] entries when they're removed.
 */
class ShortcutWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId -> appWidgetManager.updateAppWidget(widgetId, buildViews(context, widgetId)) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetShortcutStore(context)
        appWidgetIds.forEach { store.remove(it) }
    }

    companion object {
        /** Called by [WidgetConfigActivity] right after it assigns a shortcut, so the
         * widget shows the right name/glyph immediately rather than waiting for the
         * next system-triggered onUpdate. */
        fun redraw(context: Context, widgetId: Int) {
            AppWidgetManager.getInstance(context).updateAppWidget(widgetId, buildViews(context, widgetId))
        }

        private fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val store = WidgetShortcutStore(context)
            val shortcutId = store.shortcutIdFor(widgetId)
            val container = (context.applicationContext as ShortcutAlterApp).container
            val shortcut = shortcutId?.let { container.repository.get(it) }

            val views = RemoteViews(context.packageName, R.layout.widget_shortcut)
            views.setTextViewText(R.id.widget_glyph, shortcut?.glyph ?: "⚡")
            views.setTextViewText(R.id.widget_label, shortcut?.name ?: context.getString(R.string.widget_tap_to_set_up))

            if (shortcutId != null) {
                val runIntent = Intent(context, RunShortcutActivity::class.java).apply {
                    putExtra(RunShortcutActivity.EXTRA_SHORTCUT_ID, shortcutId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                val pendingIntent = PendingIntent.getActivity(
                    context, widgetId, runIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
            return views
        }
    }
}
