package com.shortcutalter.app.widget.glass

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.text.format.Formatter
import android.view.View
import android.widget.RemoteViews
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.icons.ShortcutIcons
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.RunShortcutActivity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Builds the [RemoteViews] for every glass widget kind. A home-screen widget can't run
 * Compose, blur, or arbitrary drawing — so the glass look is assembled from three stacked
 * layers (see res/layout/widget_glass_*.xml): a white rounded pane tinted and faded per
 * widget ([applyChrome]), an untinted sheen + edge highlight, and the content on top.
 */
object GlassWidgetRenderer {

    fun render(context: Context, kind: GlassWidgetKind, widgetId: Int, config: GlassWidgetConfig): RemoteViews =
        when (kind) {
            GlassWidgetKind.CLOCK -> clock(context, widgetId, config)
            GlassWidgetKind.PROGRESS -> progress(context, widgetId, config)
            GlassWidgetKind.SYSTEM -> system(context, widgetId, config)
            GlassWidgetKind.COUNTDOWN -> countdown(context, widgetId, config)
            GlassWidgetKind.DOCK -> dock(context, widgetId, config)
        }

    /** Tints/fades the pane. Shared with ShortcutWidgetProvider's single-shortcut widget. */
    fun applyChrome(views: RemoteViews, style: GlassWidgetStyle) {
        views.setInt(R.id.glass_pane, "setColorFilter", style.tint or OPAQUE)
        views.setInt(R.id.glass_pane, "setImageAlpha", style.paneAlpha)
    }

    fun primaryText(style: GlassWidgetStyle) = if (style.lightText) GlassPalette.TEXT_LIGHT else GlassPalette.TEXT_DARK
    fun dimText(style: GlassWidgetStyle) = if (style.lightText) GlassPalette.TEXT_LIGHT_DIM else GlassPalette.TEXT_DARK_DIM

    private fun colorTexts(views: RemoteViews, style: GlassWidgetStyle, primary: List<Int>, dim: List<Int>) {
        primary.forEach { views.setTextColor(it, primaryText(style)) }
        dim.forEach { views.setTextColor(it, dimText(style)) }
    }

    private fun accentBar(views: RemoteViews, barId: Int, fraction: Float, style: GlassWidgetStyle) {
        views.setProgressBar(barId, PROGRESS_MAX, (fraction.coerceIn(0f, 1f) * PROGRESS_MAX).toInt(), false)
        // RemoteViews can only push a ColorStateList from API 31; older devices keep the
        // drawable's own white fill, which still reads well on any tint.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(barId, "setProgressTintList", ColorStateList.valueOf(style.accent or OPAQUE))
        }
    }

    // ---- Clock -------------------------------------------------------------------------

    private fun clock(context: Context, widgetId: Int, config: GlassWidgetConfig): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_glass_clock)
        applyChrome(views, config.style)
        colorTexts(views, config.style, listOf(R.id.clock_time), listOf(R.id.clock_date))
        val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val tap = if (alarms.resolveActivity(context.packageManager) != null) {
            PendingIntent.getActivity(context, widgetId, alarms, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        } else {
            configureIntent(context, widgetId)
        }
        views.setOnClickPendingIntent(R.id.glass_root, tap)
        return views
    }

    // ---- Progress ----------------------------------------------------------------------

    private fun progress(context: Context, widgetId: Int, config: GlassWidgetConfig): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_glass_progress)
        val style = config.style
        applyChrome(views, style)
        val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val p = GlassWidgetMath.progress(LocalDateTime.now(), firstDay)
        views.setTextViewText(R.id.progress_title, context.getString(R.string.glass_progress_title))
        val rows = listOf(
            Triple(R.id.day_label to R.id.day_percent, R.id.day_bar, R.string.glass_progress_day to p.day),
            Triple(R.id.week_label to R.id.week_percent, R.id.week_bar, R.string.glass_progress_week to p.week),
            Triple(R.id.month_label to R.id.month_percent, R.id.month_bar, R.string.glass_progress_month to p.month),
            Triple(R.id.year_label to R.id.year_percent, R.id.year_bar, R.string.glass_progress_year to p.year),
        )
        rows.forEach { (ids, bar, labelAndValue) ->
            val (labelId, percentId) = ids
            val (label, value) = labelAndValue
            views.setTextViewText(labelId, context.getString(label))
            views.setTextViewText(percentId, context.getString(R.string.glass_percent, GlassWidgetMath.percent(value)))
            accentBar(views, bar, value, style)
        }
        colorTexts(
            views, style,
            primary = listOf(R.id.progress_title, R.id.day_percent, R.id.week_percent, R.id.month_percent, R.id.year_percent),
            dim = listOf(R.id.day_label, R.id.week_label, R.id.month_label, R.id.year_label),
        )
        views.setOnClickPendingIntent(R.id.glass_root, refreshIntent(context, GlassWidgetKind.PROGRESS, widgetId))
        return views
    }

    // ---- System ------------------------------------------------------------------------

    private fun system(context: Context, widgetId: Int, config: GlassWidgetConfig): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_glass_system)
        val style = config.style
        applyChrome(views, style)

        val battery = context.getSystemService(BatteryManager::class.java)
        val level = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 0
        val charging = battery?.isCharging == true
        views.setTextViewText(R.id.system_battery_value, context.getString(R.string.glass_percent, level))
        views.setTextViewText(
            R.id.system_battery_state,
            context.getString(if (charging) R.string.glass_system_charging else R.string.glass_system_on_battery),
        )
        views.setTextViewText(R.id.battery_label, context.getString(R.string.glass_system_battery))
        views.setTextViewText(R.id.battery_percent, "")
        accentBar(views, R.id.battery_bar, level / 100f, style)

        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.coerceAtLeast(1)
        val free = stat.availableBytes
        val usedFraction = 1f - free.toFloat() / total
        views.setTextViewText(R.id.storage_label, context.getString(R.string.glass_system_storage))
        views.setTextViewText(
            R.id.storage_percent,
            context.getString(R.string.glass_system_storage_free, Formatter.formatShortFileSize(context, free)),
        )
        accentBar(views, R.id.storage_bar, usedFraction, style)

        colorTexts(
            views, style,
            primary = listOf(R.id.system_battery_value, R.id.battery_percent, R.id.storage_percent),
            dim = listOf(R.id.system_battery_state, R.id.battery_label, R.id.storage_label),
        )
        views.setOnClickPendingIntent(R.id.glass_root, refreshIntent(context, GlassWidgetKind.SYSTEM, widgetId))
        return views
    }

    // ---- Countdown ---------------------------------------------------------------------

    private fun countdown(context: Context, widgetId: Int, config: GlassWidgetConfig): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_glass_countdown)
        val style = config.style
        applyChrome(views, style)

        val today = LocalDate.now()
        val target = config.countdownEpochDay?.let(LocalDate::ofEpochDay) ?: GlassWidgetMath.nextNewYear(today)
        val days = GlassWidgetMath.daysUntil(today, target)
        val title = config.countdownTitle.ifBlank { context.getString(R.string.glass_countdown_default_title) }

        views.setTextViewText(R.id.countdown_title, title)
        views.setTextViewText(R.id.countdown_days, kotlin.math.abs(days).toString())
        views.setTextViewText(
            R.id.countdown_caption,
            context.getString(
                when {
                    days > 0 -> R.string.glass_countdown_days_left
                    days == 0L -> R.string.glass_countdown_today
                    else -> R.string.glass_countdown_days_ago
                },
            ),
        )
        views.setTextViewText(R.id.countdown_date, formatDate(target))
        views.setTextColor(R.id.countdown_days, style.accent or OPAQUE)
        colorTexts(views, style, primary = listOf(R.id.countdown_title), dim = listOf(R.id.countdown_caption, R.id.countdown_date))
        views.setOnClickPendingIntent(R.id.glass_root, configureIntent(context, widgetId))
        return views
    }

    // ---- Dock --------------------------------------------------------------------------

    private val dockSlots = listOf(
        DockSlot(R.id.dock_slot_0, R.id.dock_circle_0, R.id.dock_glyph_0, R.id.dock_icon_0, R.id.dock_label_0),
        DockSlot(R.id.dock_slot_1, R.id.dock_circle_1, R.id.dock_glyph_1, R.id.dock_icon_1, R.id.dock_label_1),
        DockSlot(R.id.dock_slot_2, R.id.dock_circle_2, R.id.dock_glyph_2, R.id.dock_icon_2, R.id.dock_label_2),
        DockSlot(R.id.dock_slot_3, R.id.dock_circle_3, R.id.dock_glyph_3, R.id.dock_icon_3, R.id.dock_label_3),
    )

    private data class DockSlot(val root: Int, val circle: Int, val glyph: Int, val icon: Int, val label: Int)

    /** Shows an `ic:` glyph as its bundled vector in [iconId] (tinted [color]), or a
     * legacy emoji/text glyph in [textId] — whichever applies, hiding the other. */
    fun bindGlyph(views: RemoteViews, textId: Int, iconId: Int, glyph: String, color: Int) {
        val res = ShortcutIcons.drawableFor(glyph)
        if (res != null) {
            views.setViewVisibility(textId, View.GONE)
            views.setViewVisibility(iconId, View.VISIBLE)
            views.setImageViewResource(iconId, res)
            views.setInt(iconId, "setColorFilter", color)
        } else {
            views.setViewVisibility(iconId, View.GONE)
            views.setViewVisibility(textId, View.VISIBLE)
            views.setTextViewText(textId, glyph)
            views.setTextColor(textId, color)
        }
    }

    private fun dock(context: Context, widgetId: Int, config: GlassWidgetConfig): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_glass_dock)
        val style = config.style
        applyChrome(views, style)
        val repository = (context.applicationContext as ShortcutAlterApp).container.repository

        dockSlots.forEachIndexed { index, slot ->
            val shortcut = config.dockShortcutIds.getOrNull(index)?.takeIf { it.isNotBlank() }?.let { repository.get(it) }
            if (shortcut != null) {
                bindGlyph(views, slot.glyph, slot.icon, shortcut.glyph, primaryText(style))
                views.setTextViewText(slot.label, shortcut.name)
                views.setInt(slot.circle, "setColorFilter", shortcut.color.toInt() or OPAQUE)
                views.setInt(slot.circle, "setImageAlpha", 230)
                views.setOnClickPendingIntent(slot.root, runIntent(context, widgetId * DOCK_REQUEST_STRIDE + index, shortcut.id))
            } else {
                bindGlyph(views, slot.glyph, slot.icon, "ic:add", primaryText(style))
                views.setTextViewText(slot.label, context.getString(R.string.glass_dock_empty))
                views.setInt(slot.circle, "setColorFilter", style.tint or OPAQUE)
                views.setInt(slot.circle, "setImageAlpha", 60)
                views.setOnClickPendingIntent(slot.root, configureIntent(context, widgetId))
            }
            views.setTextColor(slot.label, primaryText(style))
        }
        return views
    }

    // ---- Intents -----------------------------------------------------------------------

    fun runIntent(context: Context, requestCode: Int, shortcutId: String): PendingIntent {
        val intent = Intent(context, RunShortcutActivity::class.java).apply {
            putExtra(RunShortcutActivity.EXTRA_SHORTCUT_ID, shortcutId)
            // Distinct data per request so PendingIntents for different slots never merge.
            data = Uri.parse("shortcutalter://glass-widget/run/$requestCode")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun configureIntent(context: Context, widgetId: Int): PendingIntent {
        val intent = Intent(context, GlassWidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra(GlassWidgetConfigActivity.EXTRA_RECONFIGURE, true)
            data = Uri.parse("shortcutalter://glass-widget/configure/$widgetId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(context, widgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun refreshIntent(context: Context, kind: GlassWidgetKind, widgetId: Int): PendingIntent {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
            component = ComponentName(context, GlassWidgets.providerClass(kind))
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
            data = Uri.parse("shortcutalter://glass-widget/refresh/$widgetId")
        }
        return PendingIntent.getBroadcast(context, widgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun formatDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

    private const val OPAQUE = 0xFF000000.toInt()
    private const val PROGRESS_MAX = 1000
    private const val DOCK_REQUEST_STRIDE = 16
}
