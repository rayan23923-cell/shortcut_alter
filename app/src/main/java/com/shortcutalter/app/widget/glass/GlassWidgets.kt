package com.shortcutalter.app.widget.glass

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Build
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
        GlassWidgetKind.DATE -> GlassDateWidget::class.java
        GlassWidgetKind.NOTE -> GlassNoteWidget::class.java
        GlassWidgetKind.PRAYER -> GlassPrayerWidget::class.java
        GlassWidgetKind.QIBLA -> GlassQiblaWidget::class.java
        GlassWidgetKind.QUOTE -> GlassQuoteWidget::class.java
        GlassWidgetKind.HIJRI -> GlassHijriWidget::class.java
        GlassWidgetKind.PHOTO -> GlassPhotoWidget::class.java
        GlassWidgetKind.MEDIA -> GlassMediaWidget::class.java
        GlassWidgetKind.APPS -> GlassAppsWidget::class.java
        GlassWidgetKind.CONTACTS -> GlassContactsWidget::class.java
        GlassWidgetKind.SCANNER -> GlassScannerWidget::class.java
        GlassWidgetKind.SOUNDFX -> GlassSoundFxWidget::class.java
        GlassWidgetKind.WEATHER -> GlassWeatherWidget::class.java
        GlassWidgetKind.TODO -> GlassTodoWidget::class.java
        GlassWidgetKind.SEARCH -> GlassSearchWidget::class.java
        GlassWidgetKind.WORLDCLOCK -> GlassWorldClockWidget::class.java
        GlassWidgetKind.ALARM -> GlassAlarmWidget::class.java
        GlassWidgetKind.TOGGLES -> GlassTogglesWidget::class.java
        GlassWidgetKind.DIGITS -> GlassDigitsWidget::class.java
        GlassWidgetKind.DIAL -> GlassDialWidget::class.java
        GlassWidgetKind.CALENDAR -> GlassCalendarWidget::class.java
        GlassWidgetKind.SWITCH -> GlassSwitchWidget::class.java
        GlassWidgetKind.LEVEL -> GlassLevelWidget::class.java
        GlassWidgetKind.DEVICE -> GlassDeviceWidget::class.java
        GlassWidgetKind.LAUNCHER -> GlassLauncherWidget::class.java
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
    fun refreshSystem(context: Context) = refreshKind(context, GlassWidgetKind.SYSTEM)

    /** Re-renders every placed widget of one kind (e.g. the media widgets when the track changes). */
    fun refreshKind(context: Context, kind: GlassWidgetKind) {
        val manager = AppWidgetManager.getInstance(context)
        val store = GlassWidgetStore(context)
        manager.getAppWidgetIds(ComponentName(context, providerClass(kind))).forEach { id ->
            manager.updateAppWidget(id, GlassWidgetRenderer.render(context, kind, id, store.get(id)))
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

    /** Pins [design]'s kind; once the user places it, [WidgetPinReceiver] applies the
     * design's layout and finish to the new widget id. */
    fun requestPin(context: Context, design: WidgetDesign): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val callback = Intent(context, WidgetPinReceiver::class.java)
            .putExtra(WidgetPinReceiver.EXTRA_DESIGN, design.id)
            .setData(Uri.parse("shortcutalter://glass-widget/pin/${design.id}"))
        // Mutable: the launcher fills in EXTRA_APPWIDGET_ID. The intent is explicit, so
        // nothing else can be redirected through it.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val pending = PendingIntent.getBroadcast(context, PIN_REQUEST, callback, flags)
        return manager.requestPinAppWidget(ComponentName(context, providerClass(design.kind)), null, pending)
    }

    private const val PIN_REQUEST = 7300

    /** A negative id for a widget being customized before it is placed (never a real id). */
    fun newDraftId(): Int = -1 - (System.currentTimeMillis() % 1_000_000_000L).toInt()

    /** Pins [kind]; once placed, [WidgetPinReceiver] gives it the draft's saved settings. */
    fun requestPinDraft(context: Context, kind: GlassWidgetKind, draftId: Int): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val callback = Intent(context, WidgetPinReceiver::class.java)
            .putExtra(WidgetPinReceiver.EXTRA_DRAFT_ID, draftId)
            .setData(Uri.parse("shortcutalter://glass-widget/pin-draft/$draftId"))
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val pending = PendingIntent.getBroadcast(context, PIN_REQUEST + 1, callback, flags)
        return manager.requestPinAppWidget(ComponentName(context, providerClass(kind)), null, pending)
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
