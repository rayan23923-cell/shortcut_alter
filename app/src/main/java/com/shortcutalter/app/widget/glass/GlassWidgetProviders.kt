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
        appWidgetIds.forEach { id ->
            WidgetPhotos.delete(store.get(id).photoPath)
            store.remove(id)
        }
    }
}

/** Also receives [WidgetTicker]'s minute, for the clocks that are drawings. */
class GlassClockWidget : GlassWidgetProvider(GlassWidgetKind.CLOCK) {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        when (intent.action) {
            WidgetTicker.ACTION_TICK -> WidgetTicker.tick(context)
            android.content.Intent.ACTION_TIME_CHANGED, android.content.Intent.ACTION_TIMEZONE_CHANGED -> WidgetTicker.tick(context, force = true)
            else -> super.onReceive(context, intent)
        }
    }
}
class GlassProgressWidget : GlassWidgetProvider(GlassWidgetKind.PROGRESS)
class GlassSystemWidget : GlassWidgetProvider(GlassWidgetKind.SYSTEM)
class GlassCountdownWidget : GlassWidgetProvider(GlassWidgetKind.COUNTDOWN)
class GlassDockWidget : GlassWidgetProvider(GlassWidgetKind.DOCK)
class GlassDateWidget : GlassWidgetProvider(GlassWidgetKind.DATE)
class GlassNoteWidget : GlassWidgetProvider(GlassWidgetKind.NOTE)
class GlassPrayerWidget : GlassWidgetProvider(GlassWidgetKind.PRAYER)
class GlassQiblaWidget : GlassWidgetProvider(GlassWidgetKind.QIBLA)
class GlassQuoteWidget : GlassWidgetProvider(GlassWidgetKind.QUOTE)
class GlassHijriWidget : GlassWidgetProvider(GlassWidgetKind.HIJRI)
class GlassPhotoWidget : GlassWidgetProvider(GlassWidgetKind.PHOTO)
class GlassMediaWidget : GlassWidgetProvider(GlassWidgetKind.MEDIA)
class GlassAppsWidget : GlassWidgetProvider(GlassWidgetKind.APPS)
class GlassContactsWidget : GlassWidgetProvider(GlassWidgetKind.CONTACTS)
class GlassScannerWidget : GlassWidgetProvider(GlassWidgetKind.SCANNER)
class GlassSoundFxWidget : GlassWidgetProvider(GlassWidgetKind.SOUNDFX)
class GlassWeatherWidget : GlassWidgetProvider(GlassWidgetKind.WEATHER)
class GlassTodoWidget : GlassWidgetProvider(GlassWidgetKind.TODO)
class GlassSearchWidget : GlassWidgetProvider(GlassWidgetKind.SEARCH)
class GlassWorldClockWidget : GlassWidgetProvider(GlassWidgetKind.WORLDCLOCK)

class GlassTogglesWidget : GlassWidgetProvider(GlassWidgetKind.TOGGLES)
class GlassDigitsWidget : GlassWidgetProvider(GlassWidgetKind.DIGITS)
class GlassDialWidget : GlassWidgetProvider(GlassWidgetKind.DIAL)
class GlassCalendarWidget : GlassWidgetProvider(GlassWidgetKind.CALENDAR)
class GlassSwitchWidget : GlassWidgetProvider(GlassWidgetKind.SWITCH)
class GlassLevelWidget : GlassWidgetProvider(GlassWidgetKind.LEVEL)
class GlassDeviceWidget : GlassWidgetProvider(GlassWidgetKind.DEVICE)
class GlassLauncherWidget : GlassWidgetProvider(GlassWidgetKind.LAUNCHER)

/** Also re-draws when the user sets or changes an alarm in any clock app. */
class GlassAlarmWidget : GlassWidgetProvider(GlassWidgetKind.ALARM) {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        if (intent.action == android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED) {
            GlassWidgets.refreshKind(context, GlassWidgetKind.ALARM)
            return
        }
        super.onReceive(context, intent)
    }
}

/**
 * Receives the launcher's "widget placed" callback from [GlassWidgets.requestPin] and
 * gives the new widget id the design picked in the gallery (layout + finish).
 */
class WidgetPinReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (intent.hasExtra(EXTRA_DRAFT_ID)) {
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
            val store = GlassWidgetStore(context)
            val draftId = intent.getIntExtra(EXTRA_DRAFT_ID, 0)
            store.save(widgetId, store.get(draftId))
            store.remove(draftId) // its photo file (if any) now belongs to the placed widget
            GlassWidgets.redraw(context, widgetId)
            return
        }
        val design = intent.getStringExtra(EXTRA_DESIGN)?.let(WidgetDesigns::byId) ?: return
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val store = GlassWidgetStore(context)
        var config = store.get(widgetId).copy(style = design.finish.style, layout = design.layout)
        if (design.kind == GlassWidgetKind.DOCK && config.dockShortcutIds.none { it.isNotBlank() }) {
            val repository = (context.applicationContext as com.shortcutalter.app.ShortcutAlterApp).container.repository
            config = config.copy(dockShortcutIds = repository.shortcuts.value.take(GlassWidgetConfig.DOCK_SLOTS).map { it.id })
        }
        store.save(widgetId, config)
        GlassWidgets.redraw(context, widgetId)
    }

    companion object {
        const val EXTRA_DESIGN = "design"
        const val EXTRA_DRAFT_ID = "draft_id"
    }
}
