package com.shortcutalter.app.widget.glass

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

/**
 * One AppWidgetProvider per glass widget kind — the launcher's widget picker lists
 * providers, so each kind needs its own entry (and its own `res/xml/glass_widget_*.xml`
 * size/preview metadata), but all the behaviour lives here and in [GlassWidgetRenderer].
 */
abstract class GlassWidgetProvider(private val kind: GlassWidgetKind) : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val store = GlassWidgetStore(context)
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, GlassWidgetRenderer.render(context, kind, id, store.get(id)))
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = GlassWidgetStore(context)
        appWidgetIds.forEach(store::remove)
    }
}

class GlassClockWidget : GlassWidgetProvider(GlassWidgetKind.CLOCK)
class GlassProgressWidget : GlassWidgetProvider(GlassWidgetKind.PROGRESS)
class GlassSystemWidget : GlassWidgetProvider(GlassWidgetKind.SYSTEM)
class GlassCountdownWidget : GlassWidgetProvider(GlassWidgetKind.COUNTDOWN)
class GlassDockWidget : GlassWidgetProvider(GlassWidgetKind.DOCK)
