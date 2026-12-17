package com.shortcutalter.app.widget.glass

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.shortcutalter.app.widget.ShortcutWidgetProvider

/** Entry points the rest of the app uses to talk to the glass widgets. */
object GlassWidgets {
    fun providerClass(kind: GlassWidgetKind): Class<out GlassWidgetProvider> = when (kind) {
        GlassWidgetKind.CLOCK -> GlassClockWidget::class.java
        GlassWidgetKind.PROGRESS -> GlassProgressWidget::class.java
        GlassWidgetKind.SYSTEM -> GlassSystemWidget::class.java
        GlassWidgetKind.COUNTDOWN -> GlassCountdownWidget::class.java
        GlassWidgetKind.DOCK -> GlassDockWidget::class.java
    }

    /** Which kind a placed widget id belongs to, or null if it isn't one of ours. */
    fun kindOf(context: Context, widgetId: Int): GlassWidgetKind? {
        val className = AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)?.provider?.className ?: return null
        return GlassWidgetKind.entries.find { providerClass(it).name == className }
    }

    fun redraw(context: Context, widgetId: Int) {
        val kind = kindOf(context, widgetId) ?: return
        val config = GlassWidgetStore(context).get(widgetId)
        AppWidgetManager.getInstance(context).updateAppWidget(widgetId, GlassWidgetRenderer.render(context, kind, widgetId, config))
    }

    /** Re-renders every placed glass widget (and the single-shortcut widget). Cheap: a
     * handful of RemoteViews at most, and a no-op when none are placed. */
    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val store = GlassWidgetStore(context)
        GlassWidgetKind.entries.forEach { kind ->
            manager.getAppWidgetIds(ComponentName(context, providerClass(kind))).forEach { id ->
                manager.updateAppWidget(id, GlassWidgetRenderer.render(context, kind, id, store.get(id)))
            }
        }
        manager.getAppWidgetIds(ComponentName(context, ShortcutWidgetProvider::class.java)).forEach { id ->
            ShortcutWidgetProvider.redraw(context, id)
        }
    }

    /** Re-renders only the battery/storage widgets — called on charger plug/unplug. */
    fun refreshSystem(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val store = GlassWidgetStore(context)
        manager.getAppWidgetIds(ComponentName(context, GlassSystemWidget::class.java)).forEach { id ->
            manager.updateAppWidget(id, GlassWidgetRenderer.render(context, GlassWidgetKind.SYSTEM, id, store.get(id)))
        }
    }

    /** Asks the launcher to place a [kind] widget ("Add to home screen" in the gallery).
     * Returns false when the launcher doesn't support pinning — the gallery then tells the
     * user to add it from the launcher's own widget picker instead. */
    fun requestPin(context: Context, kind: GlassWidgetKind): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(ComponentName(context, providerClass(kind)), null, null)
    }

    fun requestPinShortcutWidget(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(ComponentName(context, ShortcutWidgetProvider::class.java), null, null)
    }

    /** How many of [kind] are on the home screen right now. */
    fun placedCount(context: Context, kind: GlassWidgetKind): Int =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, providerClass(kind))).size
}
