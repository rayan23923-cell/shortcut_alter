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
import android.os.SystemClock
import android.text.format.DateFormat
import android.text.format.Formatter
import android.view.View
import android.widget.RemoteViews
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.icons.ShortcutIcons
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.RunShortcutActivity
import com.shortcutalter.app.player.MediaKeyReceiver
import com.shortcutalter.app.player.PlayerActivity
import com.shortcutalter.app.player.PlayerState
import com.shortcutalter.app.player.NowPlaying
import com.shortcutalter.app.audio.SoundFx
import com.shortcutalter.app.audio.SoundFxActivity
import com.shortcutalter.core.prayer.Prayer
import com.shortcutalter.core.prayer.PrayerCalculator
import com.shortcutalter.core.prayer.PrayerMethod
import com.shortcutalter.core.prayer.PrayerTimes
import com.shortcutalter.core.prayer.Qibla
import com.shortcutalter.core.prayer.adjusted
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.TextStyle
import kotlin.math.roundToInt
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

    /**
     * @param preview true when drawing into the app (gallery, customizer): no click
     * intents and no refresh alarms, just the look.
     * @param embedded true when a live widget is drawn in one of Wamid's own windows (the
     * island): taps work, but a scrolling list can't be bound there, so it gets plain rows.
     */
    fun render(context: Context, kind: GlassWidgetKind, widgetId: Int, config: GlassWidgetConfig, preview: Boolean = false, embedded: Boolean = false): RemoteViews {
        // Never an activity's context: the app's own size setting (UiScale) must not reach widgets.
        val r = Ctx(context.applicationContext, widgetId, if (kind == GlassWidgetKind.TODO) todoConfig(context, config) else config, preview, embedded)
        val views = when (kind) {
            GlassWidgetKind.CLOCK -> clock(r)
            GlassWidgetKind.DATE -> date(r)
            GlassWidgetKind.PROGRESS -> progress(r)
            GlassWidgetKind.SYSTEM -> system(r)
            GlassWidgetKind.COUNTDOWN -> countdown(r)
            GlassWidgetKind.DOCK -> dock(r)
            GlassWidgetKind.NOTE -> note(r)
            GlassWidgetKind.PRAYER -> prayer(r)
            GlassWidgetKind.QIBLA -> qibla(r)
            GlassWidgetKind.QUOTE -> quote(r)
            GlassWidgetKind.HIJRI -> hijri(r)
            GlassWidgetKind.PHOTO -> photo(r)
            GlassWidgetKind.MEDIA -> media(r)
            GlassWidgetKind.APPS -> apps(r)
            GlassWidgetKind.CONTACTS -> contacts(r)
            GlassWidgetKind.SCANNER -> scanner(r)
            GlassWidgetKind.SOUNDFX -> soundFx(r)
            GlassWidgetKind.WEATHER -> weather(r)
            GlassWidgetKind.TODO -> todo(r)
            GlassWidgetKind.SEARCH -> search(r)
            GlassWidgetKind.WORLDCLOCK -> worldClock(r)
            GlassWidgetKind.ALARM -> nextAlarm(r)
        }
        // Any widget (except the dock, whose slots are shortcuts already) can run a
        // shortcut when tapped instead of its default action.
        if (!preview && kind !in SLOT_KINDS && config.tapShortcutId.isNotBlank()) {
            views.setOnClickPendingIntent(R.id.glass_root, runIntent(context, widgetId * DOCK_REQUEST_STRIDE + TAP_SLOT, config.tapShortcutId))
        }
        r.flush()
        return views
    }

    /** What every kind's draw function needs. */
    private class Ctx(val context: Context, val widgetId: Int, val config: GlassWidgetConfig, val preview: Boolean, val embedded: Boolean) {
        val style get() = config.style
        val locale: Locale = Locale.getDefault()
        private val drawnViews = mutableListOf<FontRemoteViews>()

        /** The kind's layout, in the widget's chosen font when one is set (see [FontRemoteViews]). */
        fun views(layoutRes: Int): RemoteViews {
            val fontKey = effectiveFont(layoutRes)
            val variant = fontVariant(context, layoutRes, fontKey)
            val views = if (variant != layoutRes) {
                FontRemoteViews(
                    context, variant, WidgetFonts.byKey(fontKey),
                    FontRemoteViews.specsFor(context, layoutRes, primaryText(style), dimText(style)),
                ).also { drawnViews += it }
            } else {
                RemoteViews(context.packageName, layoutRes)
            }
            return views.also {
                applyChrome(it, style)
                if (config.shape != 0) {
                    it.setImageViewResource(R.id.glass_pane, GlassShapes.fill(config.shape))
                    it.setImageViewResource(R.id.glass_edge, GlassShapes.edge(config.shape))
                }
                if (config.padding >= 0) {
                    val px = (config.padding * context.resources.displayMetrics.density).toInt()
                    it.setViewPadding(R.id.glass_content, px, px, px, px)
                }
            }
        }

        /** The calligraphy layouts are designed around Amiri, so that's their default. */
        private fun effectiveFont(layoutRes: Int): String {
            if (config.fontKey.isNotBlank()) return config.fontKey
            val name = runCatching { context.resources.getResourceEntryName(layoutRes) }.getOrDefault("")
            return if (name in CALLIGRAPHY_LAYOUTS) "amiri" else ""
        }

        fun flush() = drawnViews.forEach { it.flush() }
        fun click(views: RemoteViews, id: Int, intent: PendingIntent) {
            if (!preview) views.setOnClickPendingIntent(id, intent)
        }
        // getString(id, *emptyArray) still runs String.format, which throws on a "%s"
        // meant for the widget (the Chronometer's format), so no-arg calls skip it.
        fun string(id: Int, vararg args: Any): String = if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
    }

    private fun pick(layouts: List<Int>, index: Int) = layouts[index.coerceIn(0, layouts.lastIndex)]

    /**
     * Eight clearly different clocks: digital, numerals dial, scalloped, wide digits + hands,
     * stacked, analog with date, thin, and a dotted ring. Index -> (light layout, ink layout).
     */
    private val clockLayouts = listOf(
        R.layout.widget_glass_clock to R.layout.widget_glass_clock,
        R.layout.widget_g_clk_numerals to R.layout.widget_g_clk_numerals_ink,
        R.layout.widget_g_clk_cookie to R.layout.widget_g_clk_cookie_ink,
        R.layout.widget_g_clk_wide to R.layout.widget_g_clk_wide_ink,
        R.layout.widget_g_clock_2 to R.layout.widget_g_clock_2,
        R.layout.widget_g_clock_9 to R.layout.widget_g_clock_9_ink,
        R.layout.widget_g_clock_3 to R.layout.widget_g_clock_3,
        R.layout.widget_g_clk_ring to R.layout.widget_g_clk_ring,
    )

    private fun clockLayout(index: Int, lightText: Boolean): Int =
        clockLayouts[index.coerceIn(0, clockLayouts.lastIndex)].let { if (lightText) it.first else it.second }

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

    private fun clock(r: Ctx): RemoteViews {
        val style = r.style
        val views = r.views(clockLayout(r.config.layout, style.lightText))
        colorTexts(views, style, listOf(R.id.clock_time, R.id.clock_day), listOf(R.id.clock_date, R.id.clock_minutes))
        tintAccent(views, style, R.id.clock_bar)
        val ink = primaryText(style)
        val accent = style.accentOn() or OPAQUE
        when (r.config.layout) {
            1 -> views.setImageViewBitmap(R.id.clock_dial, ClockDials.numerals(DIAL_PX, ink, accent, r.locale))
            2 -> views.setImageViewBitmap(R.id.clock_dial, ClockDials.cookie(DIAL_PX, ink, accent, r.locale))
            3 -> views.setImageViewBitmap(R.id.clock_dial, ClockDials.wide(DIAL_PX * 2, DIAL_PX, ink, accent))
            7 -> views.setImageViewBitmap(R.id.clock_dial, ClockDials.ring(DIAL_PX, ink, accent))
        }
        val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val tap = if (alarms.resolveActivity(r.context.packageManager) != null) {
            PendingIntent.getActivity(r.context, r.widgetId, alarms, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        } else {
            configureIntent(r.context, r.widgetId)
        }
        r.click(views, R.id.glass_root, tap)
        return views
    }

    // ---- Date --------------------------------------------------------------------------

    private val dateLayouts = listOf(
        R.layout.widget_g_date_0, R.layout.widget_g_date_1, R.layout.widget_g_date_2, R.layout.widget_g_date_3,
        R.layout.widget_g_date_4, R.layout.widget_g_date_5, R.layout.widget_g_date_6, R.layout.widget_g_date_7,
    )

    private val calCells = listOf(
        R.id.cal_0, R.id.cal_1, R.id.cal_2, R.id.cal_3, R.id.cal_4, R.id.cal_5, R.id.cal_6,
        R.id.cal_7, R.id.cal_8, R.id.cal_9, R.id.cal_10, R.id.cal_11, R.id.cal_12, R.id.cal_13,
        R.id.cal_14, R.id.cal_15, R.id.cal_16, R.id.cal_17, R.id.cal_18, R.id.cal_19, R.id.cal_20,
        R.id.cal_21, R.id.cal_22, R.id.cal_23, R.id.cal_24, R.id.cal_25, R.id.cal_26, R.id.cal_27,
        R.id.cal_28, R.id.cal_29, R.id.cal_30, R.id.cal_31, R.id.cal_32, R.id.cal_33, R.id.cal_34,
        R.id.cal_35, R.id.cal_36, R.id.cal_37, R.id.cal_38, R.id.cal_39, R.id.cal_40, R.id.cal_41,
    )
    private val calHeaders = listOf(R.id.cal_h0, R.id.cal_h1, R.id.cal_h2, R.id.cal_h3, R.id.cal_h4, R.id.cal_h5, R.id.cal_h6)
    private val weekNames = listOf(R.id.week_name_0, R.id.week_name_1, R.id.week_name_2, R.id.week_name_3, R.id.week_name_4, R.id.week_name_5, R.id.week_name_6)
    private val weekNums = listOf(R.id.week_num_0, R.id.week_num_1, R.id.week_num_2, R.id.week_num_3, R.id.week_num_4, R.id.week_num_5, R.id.week_num_6)
    private val weekDots = listOf(R.id.week_dot_0, R.id.week_dot_1, R.id.week_dot_2, R.id.week_dot_3, R.id.week_dot_4, R.id.week_dot_5, R.id.week_dot_6)

    /** The build-generated copy of [layoutRes] set in the widget's chosen font ("" = as designed). */
    private fun fontVariant(context: Context, layoutRes: Int, fontKey: String): Int {
        if (fontKey.isBlank()) return layoutRes
        val res = context.resources
        return runCatching {
            val name = res.getResourceEntryName(layoutRes) + "__" + res.getResourceEntryName(WidgetFonts.byKey(fontKey).res)
            @Suppress("DiscouragedApi")
            res.getIdentifier(name, "layout", context.packageName)
        }.getOrDefault(0).takeIf { it != 0 } ?: layoutRes
    }

    /** Draws a calligraphy name into the layout's cal_big ImageView in the widget's chosen font. */
    private fun calName(r: Ctx, views: RemoteViews, text: String) {
        val font = WidgetFonts.byKey(r.config.fontKey)
        views.setImageViewBitmap(R.id.cal_big, WidgetFonts.render(r.context, text, font, primaryText(r.style)))
        views.setContentDescription(R.id.cal_big, CalligraphyNames.plain(text))
    }

    private fun date(r: Ctx): RemoteViews {
        val style = r.style
        val views = r.views(pick(dateLayouts, r.config.layout))
        val today = LocalDate.now()
        val firstDay = WeekFields.of(r.locale).firstDayOfWeek
        views.setTextViewText(R.id.date_day, WidgetContent.number(today.dayOfMonth, r.locale))
        val arabic = r.locale.language == "ar"
        views.setTextViewText(
            R.id.date_weekday,
            if (arabic) CalligraphyNames.plain(CalligraphyNames.weekday(today.dayOfWeek)) else today.dayOfWeek.getDisplayName(TextStyle.FULL, r.locale),
        )
        views.setTextViewText(
            R.id.date_month,
            if (arabic) {
                "${CalligraphyNames.plain(CalligraphyNames.gregorianMonth(today.monthValue, r.locale))} ${WidgetContent.number(today.year, r.locale)}"
            } else {
                today.format(DateTimeFormatter.ofPattern("LLLL yyyy", r.locale))
            },
        )
        colorTexts(views, style, listOf(R.id.date_day, R.id.date_month), listOf())
        views.setTextColor(R.id.date_weekday, style.accentOn())

        when (r.config.layout) {
            in 4..7 -> {
                val m = today.monthValue
                val y = CalligraphyNames.digits(today.year)
                val d = CalligraphyNames.digits(today.dayOfMonth)
                val hijri = WidgetContent.hijri(today)
                val hijriText = hijri?.let { "${CalligraphyNames.digits(it.day)} ${CalligraphyNames.plain(CalligraphyNames.hijriMonth(it.month))} ${CalligraphyNames.digits(it.year)} هـ" }.orEmpty()
                when (r.config.layout) {
                    4 -> {
                        calName(r, views, CalligraphyNames.weekday(today.dayOfWeek))
                        views.setTextViewText(R.id.cal_small, "$y/${CalligraphyNames.digits(m)}/$d")
                    }
                    5 -> {
                        views.setTextViewText(R.id.cal_num, d)
                        calName(r, views, CalligraphyNames.gregorianMonth(m))
                        views.setTextViewText(R.id.cal_small, "${CalligraphyNames.gregorianMonthAlt(m)} · $y")
                    }
                    6 -> {
                        calName(r, views, CalligraphyNames.weekday(today.dayOfWeek))
                        views.setTextViewText(R.id.cal_line, "$d ${CalligraphyNames.plain(CalligraphyNames.gregorianMonth(m))} $y")
                        views.setTextViewText(R.id.cal_small, hijriText)
                    }
                    else -> {
                        views.setTextViewText(R.id.cal_small, CalligraphyNames.plain(CalligraphyNames.weekday(today.dayOfWeek)))
                        views.setTextViewText(R.id.cal_num, d)
                        calName(r, views, CalligraphyNames.gregorianMonth(m))
                    }
                }
                colorTexts(views, style, listOf(R.id.cal_num, R.id.cal_line), listOf(R.id.cal_small))
            }
            2 -> {
                views.setTextColor(R.id.date_weekday, dimText(style))
                calHeaders.forEachIndexed { i, id ->
                    views.setTextViewText(id, firstDay.plus(i.toLong()).getDisplayName(TextStyle.NARROW, r.locale))
                    views.setTextColor(id, dimText(style))
                }
                val first = today.withDayOfMonth(1)
                val offset = Math.floorMod(first.dayOfWeek.value - firstDay.value, 7)
                calCells.forEachIndexed { i, id ->
                    val day = i - offset + 1
                    val inMonth = day in 1..today.lengthOfMonth()
                    views.setTextViewText(id, if (inMonth) WidgetContent.number(day, r.locale) else "")
                    views.setTextColor(id, if (day == today.dayOfMonth) style.accentOn() else primaryText(style))
                }
                // Hide a trailing empty sixth row so short months don't leave a gap.
                val rows = (offset + today.lengthOfMonth() + 6) / 7
                if (rows < 6) calCells.drop(35).forEach { views.setViewVisibility(it, View.GONE) }
            }
            3 -> {
                val start = today.minusDays(Math.floorMod(today.dayOfWeek.value - firstDay.value, 7).toLong())
                views.setTextColor(R.id.date_weekday, dimText(style))
                for (i in 0 until 7) {
                    val d = start.plusDays(i.toLong())
                    val isToday = d == today
                    views.setTextViewText(weekNames[i], d.dayOfWeek.getDisplayName(TextStyle.SHORT, r.locale))
                    views.setTextViewText(weekNums[i], WidgetContent.number(d.dayOfMonth, r.locale))
                    views.setTextColor(weekNames[i], dimText(style))
                    views.setTextColor(weekNums[i], if (isToday) style.accentOn() else primaryText(style))
                    views.setViewVisibility(weekDots[i], if (isToday) View.VISIBLE else View.INVISIBLE)
                    views.setInt(weekDots[i], "setColorFilter", style.accentOn())
                }
            }
        }
        val calendar = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val tap = if (calendar.resolveActivity(r.context.packageManager) != null) {
            PendingIntent.getActivity(r.context, r.widgetId, calendar, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        } else {
            refreshIntent(r.context, GlassWidgetKind.DATE, r.widgetId)
        }
        r.click(views, R.id.glass_root, tap)
        if (!r.preview) GlassWidgetAlarms.scheduleMidnight(r.context)
        return views
    }

    // ---- Progress ----------------------------------------------------------------------

    private fun progress(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_glass_progress, R.layout.widget_g_progress_1), r.config.layout))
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
        r.click(views, R.id.glass_root, refreshIntent(context, GlassWidgetKind.PROGRESS, r.widgetId))
        return views
    }

    // ---- System ------------------------------------------------------------------------

    private fun system(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_glass_system, R.layout.widget_g_system_1), r.config.layout))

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
        r.click(views, R.id.glass_root, refreshIntent(context, GlassWidgetKind.SYSTEM, r.widgetId))
        return views
    }

    // ---- Countdown ---------------------------------------------------------------------

    private fun countdown(r: Ctx): RemoteViews {
        val context = r.context
        val config = r.config
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_glass_countdown, R.layout.widget_g_countdown_1), config.layout))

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
        r.click(views, R.id.glass_root, configureIntent(context, r.widgetId))
        if (!r.preview) GlassWidgetAlarms.scheduleMidnight(context)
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

    private fun dock(r: Ctx): RemoteViews {
        val context = r.context
        val config = r.config
        val widgetId = r.widgetId
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_glass_dock, R.layout.widget_g_dock_1), config.layout))
        val repository = (context.applicationContext as ShortcutAlterApp).container.repository

        dockSlots.forEachIndexed { index, slot ->
            val shortcut = config.dockShortcutIds.getOrNull(index)?.takeIf { it.isNotBlank() }?.let { repository.get(it) }
            if (shortcut != null) {
                bindGlyph(views, slot.glyph, slot.icon, shortcut.glyph, primaryText(style))
                views.setTextViewText(slot.label, shortcut.name)
                views.setInt(slot.circle, "setColorFilter", shortcut.color.toInt() or OPAQUE)
                views.setInt(slot.circle, "setImageAlpha", 230)
                r.click(views, slot.root, runIntent(context, widgetId * DOCK_REQUEST_STRIDE + index, shortcut.id))
            } else {
                bindGlyph(views, slot.glyph, slot.icon, "ic:add", primaryText(style))
                views.setTextViewText(slot.label, context.getString(R.string.glass_dock_empty))
                views.setInt(slot.circle, "setColorFilter", style.tint or OPAQUE)
                views.setInt(slot.circle, "setImageAlpha", 60)
                r.click(views, slot.root, configureIntent(context, widgetId))
            }
            views.setTextColor(slot.label, primaryText(style))
        }
        return views
    }

    // ---- Apps & contacts (same 4-slot dock layouts) -------------------------------------

    private fun apps(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_glass_dock, R.layout.widget_g_dock_1), r.config.layout))
        val pm = context.packageManager
        dockSlots.forEachIndexed { index, slot ->
            val pkg = r.config.appPackages.getOrNull(index)?.takeIf { it.isNotBlank() }
            val launch = pkg?.let { runCatching { pm.getLaunchIntentForPackage(it) }.getOrNull() }
            if (pkg != null && launch != null) {
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                val icon = runCatching { themedAppIcon(r.context, pm.getApplicationIcon(pkg)) }.getOrNull()
                views.setViewVisibility(slot.glyph, View.GONE)
                views.setViewVisibility(slot.icon, View.VISIBLE)
                if (icon != null) views.setImageViewBitmap(slot.icon, icon)
                // No tint on a real app icon.
                views.setInt(slot.icon, "setColorFilter", 0)
                views.setInt(slot.circle, "setImageAlpha", 0)
                views.setTextViewText(slot.label, label)
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                r.click(
                    views, slot.root,
                    PendingIntent.getActivity(context, r.widgetId * DOCK_REQUEST_STRIDE + index, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
            } else {
                emptySlot(r, views, slot, R.string.glass_apps_empty)
            }
            views.setTextColor(slot.label, primaryText(style))
        }
        return views
    }

    private fun contacts(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_glass_dock, R.layout.widget_g_dock_1), r.config.layout))
        val canCall = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CALL_PHONE) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        dockSlots.forEachIndexed { index, slot ->
            val entry = r.config.contacts.getOrNull(index)?.takeIf { it.isNotBlank() }
            val name = entry?.substringBefore(CONTACT_SEP).orEmpty()
            val number = entry?.substringAfter(CONTACT_SEP, "").orEmpty()
            if (number.isNotBlank()) {
                val shown = name.ifBlank { number }
                bindGlyph(views, slot.glyph, slot.icon, initials(shown), GlassPalette.TEXT_LIGHT)
                views.setInt(slot.circle, "setColorFilter", CONTACT_COLORS[Math.floorMod(shown.hashCode(), CONTACT_COLORS.size)] or OPAQUE)
                views.setInt(slot.circle, "setImageAlpha", 235)
                views.setTextViewText(slot.label, shown.substringBefore(' '))
                // Direct call when the phone permission is granted, otherwise the dialer.
                val call = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                r.click(
                    views, slot.root,
                    PendingIntent.getActivity(context, r.widgetId * DOCK_REQUEST_STRIDE + index, call, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                )
            } else {
                emptySlot(r, views, slot, R.string.glass_contacts_empty)
            }
            views.setTextColor(slot.label, primaryText(style))
        }
        return views
    }

    private fun scanner(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_g_scanner_0, R.layout.widget_g_scanner_1), r.config.layout))
        views.setTextViewText(R.id.scan_label, r.string(R.string.glass_scan))
        views.setTextColor(R.id.scan_label, primaryText(style))
        views.setInt(R.id.scan_circle, "setColorFilter", style.accentOn() or OPAQUE)
        views.setInt(R.id.scan_circle, "setImageAlpha", 220)
        views.setInt(R.id.scan_icon, "setColorFilter", GlassPalette.TEXT_LIGHT)
        val scan = Intent(context, com.shortcutalter.app.ui.qr.QrScannerActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        r.click(views, R.id.scan_btn, PendingIntent.getActivity(context, r.widgetId * DOCK_REQUEST_STRIDE, scan, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        if (r.config.layout == 0) {
            val on = TorchToggleReceiver.isOn(context)
            views.setTextViewText(R.id.torch_label, r.string(R.string.glass_torch))
            views.setTextColor(R.id.torch_label, primaryText(style))
            views.setInt(R.id.torch_circle, "setColorFilter", (if (on) 0xF2C14E else style.tint) or OPAQUE)
            views.setInt(R.id.torch_circle, "setImageAlpha", if (on) 235 else 90)
            views.setInt(R.id.torch_icon, "setColorFilter", if (on) 0xFF2B2B2B.toInt() else primaryText(style))
            val toggle = Intent(context, TorchToggleReceiver::class.java)
            r.click(views, R.id.torch_btn, PendingIntent.getBroadcast(context, r.widgetId * DOCK_REQUEST_STRIDE + 1, toggle, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        return views
    }

    private fun emptySlot(r: Ctx, views: RemoteViews, slot: DockSlot, label: Int) {
        bindGlyph(views, slot.glyph, slot.icon, "ic:add", primaryText(r.style))
        views.setTextViewText(slot.label, r.context.getString(label))
        views.setInt(slot.circle, "setColorFilter", r.style.tint or OPAQUE)
        views.setInt(slot.circle, "setImageAlpha", 60)
        r.click(views, slot.root, configureIntent(r.context, r.widgetId))
    }

    private fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val first = parts.firstOrNull()?.firstOrNull { it.isLetterOrDigit() } ?: return "?"
        val second = parts.getOrNull(1)?.firstOrNull { it.isLetterOrDigit() }
        // Arabic letters don't join across a gap, so one letter reads better there.
        return if (second != null && first.code < 0x0600) "$first$second".uppercase() else first.uppercase()
    }

    /** The app's icon in the active Wamid theme's icon style, or as-is when none is set. */
    private fun themedAppIcon(context: Context, drawable: android.graphics.drawable.Drawable): android.graphics.Bitmap {
        val style = com.shortcutalter.app.themes.ThemeApplier.activeIconStyle(context) ?: return appIconBitmap(drawable)
        return com.shortcutalter.app.themes.ThemeArt.themedIcon(drawable, style, 144)
    }

    private fun appIconBitmap(drawable: android.graphics.drawable.Drawable): android.graphics.Bitmap {
        val size = 96
        val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }

    // ---- Notes -------------------------------------------------------------------------

    private fun note(r: Ctx): RemoteViews {
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_g_note_0, R.layout.widget_g_note_1, R.layout.widget_g_note_2), r.config.layout))
        views.setTextViewText(R.id.note_title, r.config.caption.ifBlank { r.string(R.string.glass_note_default_title) })
        views.setTextViewText(R.id.note_text, r.config.text.ifBlank { r.string(R.string.glass_note_placeholder) })
        colorTexts(views, style, listOf(R.id.note_text), listOf(R.id.note_title))
        if (r.config.layout == 0) views.setTextColor(R.id.note_title, primaryText(style))
        tintIcon(views, style, R.id.note_icon)
        tintAccent(views, style, R.id.note_bar)
        r.click(views, R.id.glass_root, configureIntent(r.context, r.widgetId))
        return views
    }

    // ---- Prayer times ------------------------------------------------------------------

    private val prayerOrder = listOf(Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
    private val prayerNameIds = listOf(R.id.pr_name_0, R.id.pr_name_1, R.id.pr_name_2, R.id.pr_name_3, R.id.pr_name_4, R.id.pr_name_5)
    private val prayerTimeIds = listOf(R.id.pr_time_0, R.id.pr_time_1, R.id.pr_time_2, R.id.pr_time_3, R.id.pr_time_4, R.id.pr_time_5)

    fun prayerName(context: Context, prayer: Prayer): String = context.getString(
        when (prayer) {
            Prayer.FAJR -> R.string.prayer_fajr
            Prayer.SUNRISE -> R.string.prayer_sunrise
            Prayer.DHUHR -> R.string.prayer_dhuhr
            Prayer.ASR -> R.string.prayer_asr
            Prayer.MAGHRIB -> R.string.prayer_maghrib
            Prayer.ISHA -> R.string.prayer_isha
        },
    )

    private fun prayerTimesFor(place: WidgetPlace, date: LocalDate, methodName: String, adjustments: Map<Prayer, Int> = emptyMap()): PrayerTimes {
        val method = runCatching { PrayerMethod.valueOf(methodName) }.getOrDefault(PrayerMethod.MWL)
        val offsetHours = place.zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        return PrayerCalculator.compute(date, place.lat, place.lon, offsetHours, method).adjusted(adjustments)
    }

    private fun prayer(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_g_prayer_0, R.layout.widget_g_prayer_1, R.layout.widget_g_prayer_2), r.config.layout))
        val place = WidgetPlace.resolve(context, r.config.cityId)
        val now = ZonedDateTime.now(place.zone)
        val today = prayerTimesFor(place, now.toLocalDate(), r.config.prayerMethod, PrayerAdjustments.get(context))
        val nextToday = today.next(now.toLocalTime())
        val (nextPrayer, nextAt) = if (nextToday != null) {
            nextToday to now.toLocalDate().atTime(today[nextToday]).atZone(place.zone)
        } else {
            val tomorrow = now.toLocalDate().plusDays(1)
            Prayer.FAJR to tomorrow.atTime(prayerTimesFor(place, tomorrow, r.config.prayerMethod, PrayerAdjustments.get(context))[Prayer.FAJR]).atZone(place.zone)
        }
        val timeFormat = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", r.locale)

        views.setTextViewText(R.id.prayer_title, place.name)
        WidgetContent.hijri(now.toLocalDate())?.let { h ->
            views.setTextViewText(R.id.prayer_hijri, "${WidgetContent.number(h.day, r.locale)} ${h.monthName(r.locale)}")
        }
        prayerOrder.forEachIndexed { i, p ->
            views.setTextViewText(prayerNameIds[i], prayerName(context, p))
            views.setTextViewText(prayerTimeIds[i], today[p].format(timeFormat))
            val highlight = p == nextToday
            views.setTextColor(prayerNameIds[i], if (highlight) style.accentOn() else if (r.config.layout == 2) dimText(style) else primaryText(style))
            views.setTextColor(prayerTimeIds[i], if (highlight) style.accentOn() else primaryText(style))
        }
        views.setTextViewText(R.id.prayer_next_name, prayerName(context, nextPrayer))
        views.setTextViewText(R.id.prayer_next_time, nextAt.toLocalTime().format(timeFormat))
        val remaining = Duration.between(ZonedDateTime.now(place.zone), nextAt).toMillis().coerceAtLeast(0)
        views.setChronometer(R.id.prayer_next_in, SystemClock.elapsedRealtime() + remaining, r.string(R.string.glass_prayer_in), true)
        views.setChronometerCountDown(R.id.prayer_next_in, true)
        colorTexts(views, style, listOf(R.id.prayer_title, R.id.prayer_next_name), listOf(R.id.prayer_hijri, R.id.prayer_next_time))
        views.setTextColor(R.id.prayer_next_in, style.accentOn())
        if (r.config.layout != 0) views.setTextColor(R.id.prayer_title, dimText(style))
        tintIcon(views, style, R.id.prayer_icon)
        r.click(views, R.id.glass_root, configureIntent(context, r.widgetId))
        if (!r.preview) GlassWidgetAlarms.scheduleAt(context, GlassWidgetKind.PRAYER, nextAt.toInstant().toEpochMilli() + 30_000)
        return views
    }

    // ---- Qibla -------------------------------------------------------------------------

    private fun qibla(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_g_qibla_0, R.layout.widget_g_qibla_1), r.config.layout))
        val place = WidgetPlace.resolve(context, r.config.cityId)
        val bearing = Qibla.bearing(place.lat, place.lon)
        val point = context.resources.getStringArray(R.array.compass_points)[Qibla.compassPoint(bearing)]
        views.setImageViewBitmap(R.id.qibla_compass, QiblaDial.bitmap(bearing, primaryText(style), style.accentOn(), COMPASS_PX))
        views.setTextViewText(R.id.qibla_degrees, "${WidgetContent.number(bearing.roundToInt(), r.locale)}°")
        views.setTextViewText(R.id.qibla_caption, "${place.name} · $point")
        views.setTextViewText(R.id.qibla_title, r.string(R.string.glass_qibla_title))
        colorTexts(views, style, listOf(R.id.qibla_degrees), listOf(R.id.qibla_caption, R.id.qibla_title))
        val open = Intent(context, com.shortcutalter.app.ui.qibla.QiblaActivity::class.java)
            .putExtra(com.shortcutalter.app.ui.qibla.QiblaActivity.EXTRA_CITY, r.config.cityId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        r.click(views, R.id.glass_root, PendingIntent.getActivity(context, r.widgetId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        return views
    }

    // ---- Quote / adhkar ----------------------------------------------------------------

    private fun quote(r: Ctx): RemoteViews {
        val style = r.style
        val views = r.views(pick(listOf(R.layout.widget_g_quote_0, R.layout.widget_g_quote_1, R.layout.widget_g_quote_2), r.config.layout))
        val (text, caption) = if (r.config.text.isNotBlank()) {
            r.config.text to r.config.caption
        } else {
            val d = WidgetContent.dhikrOfDay(LocalDate.now())
            d.text to (if (r.locale.language == "ar") d.sourceAr else d.meaningEn)
        }
        views.setTextViewText(R.id.quote_text, text)
        views.setTextViewText(R.id.quote_caption, caption)
        views.setViewVisibility(R.id.quote_caption, if (caption.isBlank()) View.GONE else View.VISIBLE)
        colorTexts(views, style, listOf(R.id.quote_text), listOf(R.id.quote_caption))
        views.setTextColor(R.id.quote_mark, style.accentOn())
        tintAccent(views, style, R.id.quote_bar)
        r.click(views, R.id.glass_root, configureIntent(r.context, r.widgetId))
        return views
    }

    // ---- Hijri date --------------------------------------------------------------------

    private fun hijri(r: Ctx): RemoteViews {
        val style = r.style
        val views = r.views(
            pick(listOf(R.layout.widget_g_hijri_0, R.layout.widget_g_hijri_1, R.layout.widget_g_hijri_2, R.layout.widget_g_hijri_3), r.config.layout),
        )
        val today = LocalDate.now()
        if (r.config.layout >= 2) {
            WidgetContent.hijri(today)?.let { h ->
                val year = "${CalligraphyNames.digits(h.year)} هـ"
                if (r.config.layout == 2) {
                    calName(r, views, CalligraphyNames.hijriMonth(h.month))
                    views.setTextViewText(R.id.cal_line, "${CalligraphyNames.digits(h.day)} · $year")
                } else {
                    calName(r, views, CalligraphyNames.weekday(today.dayOfWeek))
                    views.setTextViewText(R.id.cal_line, "${CalligraphyNames.digits(h.day)} ${CalligraphyNames.plain(CalligraphyNames.hijriMonth(h.month))} $year")
                }
            }
            views.setTextViewText(R.id.cal_small, formatDate(today))
            colorTexts(views, style, listOf(R.id.cal_line), listOf(R.id.cal_small))
        }
        WidgetContent.hijri(today)?.let { h ->
            views.setTextViewText(R.id.hijri_day, WidgetContent.number(h.day, r.locale))
            views.setTextViewText(R.id.hijri_month, h.monthName(r.locale))
            views.setTextViewText(R.id.hijri_year, r.string(R.string.glass_hijri_year, WidgetContent.number(h.year, r.locale)))
        }
        views.setTextViewText(R.id.hijri_greg, formatDate(today))
        colorTexts(views, style, listOf(R.id.hijri_day, R.id.hijri_month), listOf(R.id.hijri_year, R.id.hijri_greg))
        tintAccent(views, style, R.id.hijri_bar)
        r.click(views, R.id.glass_root, refreshIntent(r.context, GlassWidgetKind.HIJRI, r.widgetId))
        if (!r.preview) GlassWidgetAlarms.scheduleMidnight(r.context)
        return views
    }

    // ---- Photo -------------------------------------------------------------------------

    private fun photo(r: Ctx): RemoteViews {
        val style = r.style
        val views = r.views(R.layout.widget_g_photo_0)
        val bitmap = r.config.photoPath.takeIf { it.isNotBlank() }?.let { WidgetPhotos.load(it) }
        if (bitmap != null) {
            views.setImageViewBitmap(R.id.photo_image, bitmap)
            views.setViewVisibility(R.id.photo_image, View.VISIBLE)
            views.setViewVisibility(R.id.photo_empty, View.GONE)
        } else {
            views.setViewVisibility(R.id.photo_image, View.GONE)
            views.setViewVisibility(R.id.photo_empty, View.VISIBLE)
            views.setTextViewText(R.id.photo_hint, r.string(R.string.glass_photo_hint))
        }
        views.setTextViewText(R.id.photo_caption, r.config.caption)
        views.setViewVisibility(R.id.photo_caption, if (r.config.caption.isBlank()) View.GONE else View.VISIBLE)
        // The caption sits on the photo, so it stays white with a shadow on every finish.
        views.setTextColor(R.id.photo_caption, GlassPalette.TEXT_LIGHT)
        views.setTextColor(R.id.photo_hint, dimText(style))
        tintIcon(views, style, R.id.photo_hint_icon)
        r.click(views, R.id.glass_root, configureIntent(r.context, r.widgetId))
        return views
    }

    // ---- Media -------------------------------------------------------------------------

    private val mediaLayouts = listOf(
        R.layout.widget_g_media_0, R.layout.widget_g_media_1, R.layout.widget_g_media_2, R.layout.widget_g_media_3,
        R.layout.widget_g_media_4, R.layout.widget_g_media_5, R.layout.widget_g_media_6, R.layout.widget_g_media_7,
    )
    private val seekZones = intArrayOf(
        R.id.media_seek_0, R.id.media_seek_1, R.id.media_seek_2, R.id.media_seek_3, R.id.media_seek_4,
        R.id.media_seek_5, R.id.media_seek_6, R.id.media_seek_7, R.id.media_seek_8, R.id.media_seek_9,
    )
    private val volZones = intArrayOf(
        R.id.media_vol_0, R.id.media_vol_1, R.id.media_vol_2, R.id.media_vol_3, R.id.media_vol_4,
        R.id.media_vol_5, R.id.media_vol_6, R.id.media_vol_7, R.id.media_vol_8, R.id.media_vol_9,
    )
    private val fxBoostZones = intArrayOf(
        R.id.fx_boost_0, R.id.fx_boost_1, R.id.fx_boost_2, R.id.fx_boost_3, R.id.fx_boost_4,
        R.id.fx_boost_5, R.id.fx_boost_6, R.id.fx_boost_7, R.id.fx_boost_8, R.id.fx_boost_9,
    )
    private val fxVolZones = intArrayOf(
        R.id.fx_vol_0, R.id.fx_vol_1, R.id.fx_vol_2, R.id.fx_vol_3, R.id.fx_vol_4,
        R.id.fx_vol_5, R.id.fx_vol_6, R.id.fx_vol_7, R.id.fx_vol_8, R.id.fx_vol_9,
    )

    private fun media(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val layout = r.config.layout.coerceIn(0, mediaLayouts.lastIndex)
        val views = r.views(mediaLayouts[layout])
        val info = NowPlaying.current(context)
        val hasTrack = info.title != null
        if (hasTrack) {
            views.setTextViewText(R.id.media_title, info.title)
            val sub = when {
                info.own -> PlayerState.state.value.let { r.string(R.string.player_track_of, it.index + 1, it.queue.size) }
                !info.artist.isNullOrBlank() -> info.artist
                else -> info.appLabel.orEmpty()
            }
            views.setTextViewText(R.id.media_artist, sub)
        } else {
            views.setTextViewText(R.id.media_title, r.string(R.string.glass_media_idle_title))
            views.setTextViewText(R.id.media_artist, r.string(R.string.glass_media_idle_subtitle))
        }
        views.setImageViewResource(R.id.media_play, if (info.playing) R.drawable.sym_pause else R.drawable.sym_play_arrow)
        colorTexts(views, style, listOf(R.id.media_title), listOf(R.id.media_artist))
        val ink = primaryText(style)
        val accent = style.accentOn() or OPAQUE
        when (layout) {
            0 -> listOf(R.id.media_icon, R.id.media_prev, R.id.media_play, R.id.media_next)
            1 -> listOf(R.id.media_prev, R.id.media_play, R.id.media_next)
            2 -> listOf(R.id.media_icon, R.id.media_prev, R.id.media_play, R.id.media_next)
            3 -> listOf(R.id.media_play, R.id.media_next)
            4 -> listOf(R.id.media_prev, R.id.media_play, R.id.media_next)
            5 -> listOf(R.id.media_play, R.id.media_prev, R.id.media_next)
            6 -> listOf(R.id.media_prev, R.id.media_play, R.id.media_next, R.id.media_vol_icon, R.id.media_fx)
            else -> listOf(R.id.media_prev, R.id.media_play, R.id.media_next, R.id.media_fx, R.id.media_volup)
        }.forEach { tintIcon(views, style, it) }

        if (layout == 2 || layout == 4 || layout == 7) {
            accentBar(views, R.id.media_progress, if (r.preview && !hasTrack) 0.35f else info.fraction, style)
            seekZones.forEachIndexed { i, id -> r.click(views, id, MediaKeyReceiver.intent(context, MediaKeyReceiver.SEEK, i)) }
        }
        if (layout == 2 || layout == 7) {
            views.setTextViewText(R.id.media_pos, mmss(info.positionMs))
            views.setTextViewText(R.id.media_dur, if (info.durationMs > 0) mmss(info.durationMs) else "--:--")
            colorTexts(views, style, emptyList(), listOf(R.id.media_pos, R.id.media_dur))
        }
        if (layout == 3 || layout == 7) {
            val seed = (info.title ?: "wamid").hashCode()
            val step = info.positionMs / 1500
            views.setImageViewBitmap(R.id.media_viz, MediaArt.visualizer(560, 150, seed, step, info.playing || r.preview, accent, ink))
        }
        if (layout == 4) {
            views.setImageViewBitmap(R.id.media_disc, MediaArt.disc(240, info.art, if (r.preview && !hasTrack) 0.35f else info.fraction, accent, ink))
        }
        if (layout == 6) {
            accentBar(views, R.id.media_volume, volumeFraction(context), style)
            volZones.forEachIndexed { i, id -> r.click(views, id, MediaKeyReceiver.intent(context, MediaKeyReceiver.VOLUME, i)) }
        }
        if (layout == 6 || layout == 7) {
            r.click(views, R.id.media_fx, fxIntent(context, r.widgetId))
        }
        if (layout == 7) {
            r.click(views, R.id.media_volup, MediaKeyReceiver.intent(context, MediaKeyReceiver.VOLUME_UP))
        }
        if (layout != 3) r.click(views, R.id.media_prev, MediaKeyReceiver.intent(context, MediaKeyReceiver.PREVIOUS))
        r.click(views, R.id.media_play, MediaKeyReceiver.intent(context, MediaKeyReceiver.TOGGLE))
        r.click(views, R.id.media_next, MediaKeyReceiver.intent(context, MediaKeyReceiver.NEXT))
        val open = Intent(context, PlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        r.click(views, R.id.glass_root, PendingIntent.getActivity(context, r.widgetId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        return views
    }

    // ---- Weather -----------------------------------------------------------------------

    private val weatherLayouts = listOf(
        R.layout.widget_g_weather_0, R.layout.widget_g_weather_1, R.layout.widget_g_weather_2,
        R.layout.widget_g_weather_3, R.layout.widget_g_weather_4,
    )
    private val hourTime = listOf(R.id.w_h0_time, R.id.w_h1_time, R.id.w_h2_time, R.id.w_h3_time, R.id.w_h4_time, R.id.w_h5_time)
    private val hourIcon = listOf(R.id.w_h0_icon, R.id.w_h1_icon, R.id.w_h2_icon, R.id.w_h3_icon, R.id.w_h4_icon, R.id.w_h5_icon)
    private val hourTemp = listOf(R.id.w_h0_temp, R.id.w_h1_temp, R.id.w_h2_temp, R.id.w_h3_temp, R.id.w_h4_temp, R.id.w_h5_temp)
    private val dayName = listOf(R.id.w_d0_name, R.id.w_d1_name, R.id.w_d2_name, R.id.w_d3_name, R.id.w_d4_name)
    private val dayIcon = listOf(R.id.w_d0_icon, R.id.w_d1_icon, R.id.w_d2_icon, R.id.w_d3_icon, R.id.w_d4_icon)
    private val dayLo = listOf(R.id.w_d0_lo, R.id.w_d1_lo, R.id.w_d2_lo, R.id.w_d3_lo, R.id.w_d4_lo)
    private val dayHi = listOf(R.id.w_d0_hi, R.id.w_d1_hi, R.id.w_d2_hi, R.id.w_d3_hi, R.id.w_d4_hi)
    private val dayBar = listOf(R.id.w_d0_bar, R.id.w_d1_bar, R.id.w_d2_bar, R.id.w_d3_bar, R.id.w_d4_bar)

    fun weatherConditionName(context: Context, c: com.shortcutalter.core.weather.WeatherCondition): String =
        context.resources.getStringArray(R.array.weather_conditions)[c.ordinal]

    private fun weather(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val layout = r.config.layout.coerceIn(0, weatherLayouts.lastIndex)
        val views = r.views(weatherLayouts[layout])
        val place = WidgetPlace.resolve(context, r.config.cityId)
        val cached = com.shortcutalter.app.weather.WeatherStore.cached(context, place)
        if (!r.preview && com.shortcutalter.app.weather.WeatherStore.isStale(cached)) {
            com.shortcutalter.app.weather.WeatherStore.refreshWidgetsAsync(context)
        }
        val report = cached ?: if (r.preview) com.shortcutalter.core.weather.OpenMeteo.sample() else null
        val unit = com.shortcutalter.app.weather.WeatherStore.unit(context)
        val sky = layout == 4
        val ink = if (sky) 0xFFFFFFFF.toInt() else primaryText(style)
        val dim = if (sky) 0xCCFFFFFF.toInt() else dimText(style)
        fun t(c: Double) = unit.format(c, r.locale)

        views.setTextViewText(R.id.w_city, place.name)
        views.setTextColor(R.id.w_city, ink)
        views.setInt(R.id.w_loc_icon, "setColorFilter", if (sky) ink else style.accentOn())
        views.setViewVisibility(R.id.w_loc_icon, if (r.config.cityId.isBlank()) View.VISIBLE else View.GONE)

        if (report == null) {
            views.setTextViewText(R.id.w_temp, "--°")
            views.setTextViewText(R.id.w_cond, r.string(R.string.weather_loading))
            views.setTextViewText(R.id.w_hilo, "")
            views.setTextColor(R.id.w_temp, ink)
            views.setTextColor(R.id.w_cond, ink)
            if (sky) views.setImageViewBitmap(R.id.w_sky, com.shortcutalter.app.weather.WeatherArt.sky(560, 400, com.shortcutalter.core.weather.WeatherCondition.CLOUDY, true, skyCorner(r.config.shape)))
        } else {
            val cur = report.current
            val today = report.today
            views.setTextViewText(R.id.w_temp, t(cur.tempC))
            views.setTextViewText(R.id.w_cond, weatherConditionName(context, cur.condition))
            views.setImageViewBitmap(R.id.w_icon, com.shortcutalter.app.weather.WeatherArt.icon(cur.condition, cur.isDay, ICON_PX))
            if (today != null) views.setTextViewText(R.id.w_hilo, r.string(R.string.weather_hilo, t(today.maxC), t(today.minC)))
            views.setTextColor(R.id.w_temp, ink)
            views.setTextColor(R.id.w_cond, ink)
            views.setTextColor(R.id.w_hilo, dim)

            val hours = report.nextHours(6)
            val hourFormat = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH" else "h a", r.locale)
            hours.forEachIndexed { i, h ->
                if (i >= hourTime.size) return@forEachIndexed
                views.setTextViewText(hourTime[i], if (i == 0) r.string(R.string.weather_now) else h.time.format(hourFormat))
                views.setImageViewBitmap(hourIcon[i], com.shortcutalter.app.weather.WeatherArt.icon(h.condition, h.isDay, SMALL_ICON_PX))
                views.setTextViewText(hourTemp[i], t(h.tempC))
                views.setTextColor(hourTime[i], dim)
                views.setTextColor(hourTemp[i], ink)
            }

            if (layout == 2) {
                val days = report.days.take(dayName.size)
                val weekMin = days.minOfOrNull { it.minC } ?: 0.0
                val weekMax = days.maxOfOrNull { it.maxC } ?: 1.0
                val track = (dimText(style) and 0x00FFFFFF) or 0x33000000
                days.forEachIndexed { i, d ->
                    val name = if (i == 0) r.string(R.string.weather_today) else d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, r.locale)
                    views.setTextViewText(dayName[i], name)
                    views.setImageViewBitmap(dayIcon[i], com.shortcutalter.app.weather.WeatherArt.icon(d.condition, true, SMALL_ICON_PX))
                    views.setTextViewText(dayLo[i], t(d.minC))
                    views.setTextViewText(dayHi[i], t(d.maxC))
                    views.setImageViewBitmap(
                        dayBar[i],
                        com.shortcutalter.app.weather.WeatherArt.rangeBar(192, 18, weekMin, weekMax, d.minC, d.maxC, if (i == 0) cur.tempC else null, track),
                    )
                    views.setTextColor(dayName[i], ink)
                    views.setTextColor(dayLo[i], dim)
                    views.setTextColor(dayHi[i], ink)
                }
                views.setTextColor(R.id.w_cond, dim)
            }

            if (layout == 3) {
                views.setTextViewText(R.id.w_feels_label, r.string(R.string.weather_feels))
                views.setTextViewText(R.id.w_feels, t(cur.feelsC))
                views.setTextViewText(R.id.w_hum_label, r.string(R.string.weather_humidity))
                views.setTextViewText(R.id.w_hum, "${WidgetContent.number(cur.humidity, r.locale)}%")
                views.setTextViewText(R.id.w_wind_label, r.string(R.string.weather_wind))
                views.setTextViewText(R.id.w_wind, r.string(R.string.weather_wind_value, cur.windKmh.roundToInt()))
                views.setTextViewText(R.id.w_uv_label, r.string(R.string.weather_uv))
                views.setTextViewText(R.id.w_uv, today?.uvMax?.let { WidgetContent.number(it.roundToInt(), r.locale) } ?: "–")
                colorTexts(views, style, listOf(R.id.w_feels, R.id.w_hum, R.id.w_wind, R.id.w_uv), listOf(R.id.w_feels_label, R.id.w_hum_label, R.id.w_wind_label, R.id.w_uv_label))
                listOf(R.id.w_feels_icon, R.id.w_hum_icon, R.id.w_wind_icon, R.id.w_uv_icon).forEach { views.setInt(it, "setColorFilter", style.accentOn()) }
            }
            if (sky) {
                views.setImageViewBitmap(R.id.w_sky, com.shortcutalter.app.weather.WeatherArt.sky(560, 400, cur.condition, cur.isDay, skyCorner(r.config.shape)))
            }
        }
        val open = Intent(context, com.shortcutalter.app.weather.WeatherActivity::class.java)
            .putExtra(com.shortcutalter.app.weather.WeatherActivity.EXTRA_CITY, r.config.cityId)
            .setData(Uri.parse("shortcutalter://weather/${r.widgetId}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        r.click(views, R.id.glass_root, PendingIntent.getActivity(context, r.widgetId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        if (!r.preview) {
            GlassWidgetAlarms.scheduleAt(context, GlassWidgetKind.WEATHER, System.currentTimeMillis() + com.shortcutalter.app.weather.WeatherStore.FRESH_MS + 60_000)
        }
        return views
    }

    private fun skyCorner(shape: Int) = when (shape) {
        2 -> 6f
        3 -> 200f
        1 -> 70f
        else -> 52f
    }

    // ---- To-do -------------------------------------------------------------------------

    private val todoRows = listOf(R.id.todo_row_0, R.id.todo_row_1, R.id.todo_row_2, R.id.todo_row_3, R.id.todo_row_4, R.id.todo_row_5)
    private val todoChecks = listOf(R.id.todo_check_0, R.id.todo_check_1, R.id.todo_check_2, R.id.todo_check_3, R.id.todo_check_4, R.id.todo_check_5)
    private val todoTexts = listOf(R.id.todo_text_0, R.id.todo_text_1, R.id.todo_text_2, R.id.todo_text_3, R.id.todo_text_4, R.id.todo_text_5)

    /** The checklist in widget order: open items oldest first, then the ticked ones (most
     * recent first) under a divider, the way a checklist note keeps them. */
    private fun todoTasks(context: Context, preview: Boolean): List<com.shortcutalter.core.model.Task> {
        val stored = (context.applicationContext as? ShortcutAlterApp)?.container?.taskRepository?.tasks?.value.orEmpty()
        val tasks = if (stored.isEmpty() && preview) {
            context.resources.getStringArray(R.array.todo_samples).mapIndexed { i, t ->
                com.shortcutalter.core.model.Task("s$i", t, done = i == 3, createdAt = i.toLong())
            }
        } else stored
        // The user's own order (they can drag items in the list screen).
        return tasks.filter { !it.done } + tasks.filter { it.done }
    }

    /** The widget's own font when set, otherwise the checklist's font from the list screen. */
    private fun todoConfig(context: Context, config: GlassWidgetConfig): GlassWidgetConfig =
        if (config.fontKey.isNotBlank()) config
        else config.copy(fontKey = runCatching { com.shortcutalter.app.todo.TodoFont.get(context) }.getOrDefault(""))

    /** The item's text with its bold / italic / underline / size, struck through when ticked. */
    private fun styled(task: com.shortcutalter.core.model.Task): CharSequence {
        val s = android.text.SpannableString(task.text)
        val n = s.length
        val face = (if (task.bold) android.graphics.Typeface.BOLD else 0) or (if (task.italic) android.graphics.Typeface.ITALIC else 0)
        if (face != 0) s.setSpan(android.text.style.StyleSpan(face), 0, n, 0)
        if (task.underline) s.setSpan(android.text.style.UnderlineSpan(), 0, n, 0)
        if (task.size != com.shortcutalter.core.model.Task.SIZE_NORMAL) {
            s.setSpan(android.text.style.RelativeSizeSpan(com.shortcutalter.core.model.Task.scaleOf(task.size)), 0, n, 0)
        }
        if (task.done) s.setSpan(android.text.style.StrikethroughSpan(), 0, n, 0)
        return s
    }

    /**
     * Draws one item in [typeface] into an alpha-only bitmap (tinted by the ImageView),
     * wrapped at [TODO_WRAP_DP] and at most three lines. Rendered at up to 2x so a long list
     * stays light; the bitmap's density makes it show at the right size.
     */
    private fun drawTodoText(context: Context, text: CharSequence, typeface: android.graphics.Typeface, scale: Float): android.graphics.Bitmap {
        val dm = context.resources.displayMetrics
        val density = minOf(dm.density, 2f)
        val paint = android.text.TextPaint(android.text.TextPaint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 14f * scale * dm.scaledDensity / dm.density * density
            color = android.graphics.Color.BLACK
        }
        val maxW = (TODO_WRAP_DP * density).toInt()
        val lineW = kotlin.math.ceil(android.text.Layout.getDesiredWidth(text, paint)).toInt() + 2
        val width = lineW.coerceIn(1, maxW)
        val layout = android.text.StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setIncludePad(true).setMaxLines(3).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        val bmp = android.graphics.Bitmap.createBitmap(width, layout.height.coerceAtLeast(1), android.graphics.Bitmap.Config.ALPHA_8)
        layout.draw(android.graphics.Canvas(bmp))
        bmp.density = (density * android.util.DisplayMetrics.DENSITY_DEFAULT).toInt()
        return bmp
    }

    /** True when the to-do rows are drawn as bitmaps in a chosen font (see [todoItems]). */
    private fun todoDrawn(config: GlassWidgetConfig) = config.fontKey.isNotBlank()

    /**
     * One RemoteViews per list row of a placed to-do widget: the items, with a "N ticked"
     * divider before the ticked ones. Each row carries a fill-in intent for the list's
     * toggle template. Used by [todo] (Android 12+) and [TodoWidgetService] (older).
     */
    fun todoItems(context: Context, widgetConfig: GlassWidgetConfig): List<Pair<Long, RemoteViews>> {
        val config = todoConfig(context, widgetConfig)
        val style = config.style
        val typeface = if (todoDrawn(config)) WidgetFonts.typeface(context, WidgetFonts.byKey(config.fontKey)) else null
        val ink = primaryText(style)
        val dim = dimText(style)
        val accent = style.accentOn() or OPAQUE
        val tasks = todoTasks(context, preview = false)
        val doneCount = tasks.count { it.done }
        val out = ArrayList<Pair<Long, RemoteViews>>(tasks.size + 1)
        var dividerAdded = false
        tasks.forEach { task ->
            if (task.done && !dividerAdded) {
                dividerAdded = true
                val d = RemoteViews(context.packageName, R.layout.widget_todo_item_divider)
                d.setTextViewText(R.id.todo_divider_text, context.resources.getQuantityString(R.plurals.todo_ticked_count, doneCount, WidgetContent.number(doneCount, Locale.getDefault())))
                d.setTextColor(R.id.todo_divider_text, dim)
                d.setInt(R.id.todo_divider_icon, "setColorFilter", dim)
                d.setInt(R.id.todo_divider_line, "setColorFilter", dim)
                d.setInt(R.id.todo_divider_line, "setImageAlpha", 90)
                out += Long.MIN_VALUE to d
            }
            val v: RemoteViews
            if (typeface != null) {
                v = RemoteViews(context.packageName, R.layout.widget_todo_item_drawn)
                v.setImageViewBitmap(R.id.todo_item_image, drawTodoText(context, styled(task), typeface, com.shortcutalter.core.model.Task.scaleOf(task.size)))
                v.setInt(R.id.todo_item_image, "setColorFilter", if (task.done) dim or OPAQUE else ink)
                v.setInt(R.id.todo_item_image, "setImageAlpha", android.graphics.Color.alpha(if (task.done) dim else ink))
                v.setContentDescription(R.id.todo_item_image, task.text)
            } else {
                v = RemoteViews(context.packageName, R.layout.widget_todo_item)
                v.setTextViewText(R.id.todo_item_text, styled(task))
                v.setTextColor(R.id.todo_item_text, if (task.done) dim else ink)
            }
            v.setImageViewResource(R.id.todo_item_check, if (task.done) R.drawable.todo_box_checked else R.drawable.todo_box)
            v.setInt(R.id.todo_item_check, "setColorFilter", if (task.done) dim else accentOrInk(style, accent))
            v.setOnClickFillInIntent(R.id.todo_item, Intent().putExtra(com.shortcutalter.app.todo.TodoWidgetReceiver.EXTRA_TASK, task.id))
            out += task.id.hashCode().toLong() to v
        }
        return out
    }

    /** Box colour for open items: the ink on pale notes (like paper), the accent on glass. */
    private fun accentOrInk(style: GlassWidgetStyle, accent: Int) = if (style.opacity >= 90) primaryText(style) else accent

    private fun todo(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val layout = r.config.layout.coerceIn(0, 2)
        val views = r.views(listOf(R.layout.widget_g_todo_0, R.layout.widget_g_todo_1, R.layout.widget_g_todo_2)[layout])
        val tasks = todoTasks(context, r.preview)
        val open = tasks.filter { !it.done }
        val done = tasks.filter { it.done }
        val ink = primaryText(style)
        val dim = dimText(style)
        val accent = style.accentOn() or OPAQUE

        views.setTextViewText(R.id.todo_title, r.config.caption.ifBlank { r.string(R.string.todo_title) })
        views.setTextViewText(R.id.todo_add_label, r.string(R.string.todo_list_item))
        colorTexts(views, style, listOf(R.id.todo_title), listOf(R.id.todo_big, R.id.todo_add_label, R.id.todo_empty))
        if (layout == 2) {
            views.setInt(R.id.todo_add, "setColorFilter", dim)
        } else {
            // A filled round button: accent on glass, the ink on pale paper notes.
            val fill = accentOrInk(style, accent)
            views.setInt(R.id.todo_fab_fill, "setColorFilter", fill)
            views.setInt(R.id.todo_add, "setColorFilter", if (androidx.core.graphics.ColorUtils.calculateLuminance(fill) > 0.5) GlassPalette.TEXT_DARK else GlassPalette.TEXT_LIGHT)
        }
        if (layout == 1) {
            val total = tasks.size
            views.setTextViewText(R.id.todo_big, r.string(R.string.todo_progress, WidgetContent.number(done.size, r.locale), WidgetContent.number(total, r.locale)))
            accentBar(views, R.id.todo_progress, if (total == 0) 0f else done.size.toFloat() / total, style)
        }
        views.setViewVisibility(R.id.todo_empty, if (tasks.isEmpty()) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.todo_empty, r.string(R.string.todo_widget_empty))

        if (r.preview || r.embedded) {
            // Previews are drawn in the app, where a collection can't be bound: plain rows.
            views.setViewVisibility(R.id.todo_list, View.GONE)
            views.setViewVisibility(R.id.todo_static, View.VISIBLE)
            todoRows.forEachIndexed { i, rowId ->
                val task = tasks.getOrNull(i)
                if (task == null) {
                    views.setViewVisibility(rowId, View.GONE)
                    return@forEachIndexed
                }
                views.setViewVisibility(rowId, View.VISIBLE)
                views.setTextViewText(todoTexts[i], styled(task))
                views.setTextColor(todoTexts[i], if (task.done) dim else ink)
                views.setImageViewResource(todoChecks[i], if (task.done) R.drawable.todo_box_checked else R.drawable.todo_box)
                views.setInt(todoChecks[i], "setColorFilter", if (task.done) dim else accentOrInk(style, accent))
            }
        } else {
            views.setViewVisibility(R.id.todo_static, View.GONE)
            views.setViewVisibility(R.id.todo_list, View.VISIBLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !todoDrawn(r.config)) {
                val builder = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(3)
                todoItems(context, r.config).forEach { (id, item) -> builder.addItem(id, item) }
                views.setRemoteAdapter(R.id.todo_list, builder.build())
            } else {
                val service = Intent(context, com.shortcutalter.app.todo.TodoWidgetService::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, r.widgetId)
                    // A new address when the look changes, so the launcher binds afresh.
                    .setData(Uri.parse("shortcutalter://todo/items/${r.widgetId}/${r.config.fontKey}/${r.config.style.hashCode()}"))
                @Suppress("DEPRECATION")
                views.setRemoteAdapter(R.id.todo_list, service)
            }
            views.setPendingIntentTemplate(R.id.todo_list, com.shortcutalter.app.todo.TodoWidgetReceiver.template(context, r.widgetId))
        }

        val list = Intent(context, com.shortcutalter.app.todo.TodoActivity::class.java)
            .setData(Uri.parse("shortcutalter://todo/list/${r.widgetId}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val add = Intent(context, com.shortcutalter.app.todo.TodoQuickAddActivity::class.java)
            .setData(Uri.parse("shortcutalter://todo/add/${r.widgetId}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openList = PendingIntent.getActivity(context, r.widgetId * DOCK_REQUEST_STRIDE + 10, list, flags)
        val addItem = PendingIntent.getActivity(context, r.widgetId * DOCK_REQUEST_STRIDE + 11, add, flags)
        r.click(views, R.id.glass_root, openList)
        r.click(views, R.id.todo_header, openList)
        r.click(views, R.id.todo_empty, addItem)
        r.click(views, if (layout == 2) R.id.todo_add_row else R.id.todo_fab, addItem)
        return views
    }

    // ---- Search bar --------------------------------------------------------------------

    private val searchApps = listOf(R.id.search_app_0, R.id.search_app_1, R.id.search_app_2, R.id.search_app_3)
    private val searchAppLabels = listOf(R.id.search_app_label_0, R.id.search_app_label_1, R.id.search_app_label_2, R.id.search_app_label_3)
    private val searchAppCells = listOf(R.id.search_app_cell_0, R.id.search_app_cell_1, R.id.search_app_cell_2, R.id.search_app_cell_3)

    private fun search(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val layout = r.config.layout.coerceIn(0, 1)
        val views = r.views(if (layout == 0) R.layout.widget_g_search_0 else R.layout.widget_g_search_1)
        views.setTextViewText(R.id.search_hint, r.string(R.string.search_widget_hint))
        colorTexts(views, style, searchAppLabels, listOf(R.id.search_hint))
        listOf(R.id.search_icon, R.id.search_mic, R.id.search_qr).forEach { tintIcon(views, style, it) }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        fun activity(cls: Class<*>, slot: Int) = PendingIntent.getActivity(
            context, r.widgetId * DOCK_REQUEST_STRIDE + slot,
            Intent(context, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).setData(Uri.parse("shortcutalter://search/$slot/${r.widgetId}")), flags,
        )
        r.click(views, R.id.search_bar, activity(com.shortcutalter.app.search.SearchActivity::class.java, 8))
        r.click(views, R.id.search_mic, activity(com.shortcutalter.app.widget.VoiceRunActivity::class.java, 9))
        r.click(views, R.id.search_qr, activity(com.shortcutalter.app.ui.qr.QrScannerActivity::class.java, 10))
        if (layout == 1) {
            val pm = context.packageManager
            val recent = com.shortcutalter.app.search.SearchHistory.recentApps(context)
            val fallback = runCatching {
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .map { it.activityInfo.packageName }.filter { it != context.packageName }.distinct()
            }.getOrDefault(emptyList())
            val pkgs = (recent + fallback).distinct().filter { pm.getLaunchIntentForPackage(it) != null }.take(4)
            searchAppCells.forEachIndexed { i, cell ->
                val pkg = pkgs.getOrNull(i)
                if (pkg == null) { views.setViewVisibility(cell, View.INVISIBLE); return@forEachIndexed }
                views.setViewVisibility(cell, View.VISIBLE)
                runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    views.setImageViewBitmap(searchApps[i], themedAppIcon(context, pm.getApplicationIcon(info)))
                    views.setTextViewText(searchAppLabels[i], pm.getApplicationLabel(info))
                }
                pm.getLaunchIntentForPackage(pkg)?.let { launch ->
                    r.click(views, cell, PendingIntent.getActivity(context, r.widgetId * DOCK_REQUEST_STRIDE + i, launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags))
                }
            }
        }
        return views
    }

    // ---- World clock -------------------------------------------------------------------

    private val wcNames = listOf(R.id.wc_name_0, R.id.wc_name_1, R.id.wc_name_2, R.id.wc_name_3)
    private val wcDiffs = listOf(R.id.wc_diff_0, R.id.wc_diff_1, R.id.wc_diff_2, R.id.wc_diff_3)
    private val wcTimes = listOf(R.id.wc_time_0, R.id.wc_time_1, R.id.wc_time_2, R.id.wc_time_3)
    private val wcIcons = listOf(R.id.wc_icon_0, R.id.wc_icon_1, R.id.wc_icon_2, R.id.wc_icon_3)
    private val wcRows = listOf(R.id.wc_row_0, R.id.wc_row_1, R.id.wc_row_2, R.id.wc_row_3)
    val DEFAULT_WORLD_CITIES = listOf("mecca", "london", "new_york")

    private fun worldClock(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val layout = r.config.layout.coerceIn(0, 1)
        val views = r.views(if (layout == 0) R.layout.widget_g_worldclock_0 else R.layout.widget_g_worldclock_1)
        val arabic = r.locale.language == "ar"
        val localZone = java.time.ZoneId.systemDefault()
        val now = java.time.Instant.now()
        val localOffset = localZone.rules.getOffset(now).totalSeconds
        val cities = r.config.cities.mapNotNull { WidgetCities.byId(it) }.ifEmpty { DEFAULT_WORLD_CITIES.mapNotNull { WidgetCities.byId(it) } }
        val entries = listOf(r.string(R.string.worldclock_here) to localZone) +
            cities.map { (if (arabic) it.ar else it.en) to java.time.ZoneId.of(it.zone) }
        val slots = if (layout == 0) 4 else 3
        wcRows.forEachIndexed { i, rowId ->
            val e = entries.getOrNull(i)
            if (e == null || i >= slots) { views.setViewVisibility(rowId, View.GONE); return@forEachIndexed }
            views.setViewVisibility(rowId, View.VISIBLE)
            val (name, zone) = e
            views.setTextViewText(wcNames[i], name)
            views.setString(wcTimes[i], "setTimeZone", zone.id)
            val diffMin = (zone.rules.getOffset(now).totalSeconds - localOffset) / 60
            val zonedNow = now.atZone(zone)
            val dayShift = zonedNow.toLocalDate().compareTo(now.atZone(localZone).toLocalDate())
            val diffText = when {
                i == 0 -> zonedNow.toLocalDate().dayOfWeek.getDisplayName(TextStyle.FULL, r.locale)
                diffMin == 0 -> r.string(R.string.worldclock_same)
                else -> {
                    val h = diffMin / 60
                    val m = kotlin.math.abs(diffMin % 60)
                    val sign = if (diffMin > 0) "+" else "−"
                    val core = if (m == 0) r.string(R.string.worldclock_hours, sign, WidgetContent.number(kotlin.math.abs(h), r.locale))
                    else r.string(R.string.worldclock_hours_min, sign, WidgetContent.number(kotlin.math.abs(h), r.locale), WidgetContent.number(m, r.locale))
                    when {
                        dayShift > 0 -> core + " · " + r.string(R.string.worldclock_tomorrow)
                        dayShift < 0 -> core + " · " + r.string(R.string.worldclock_yesterday)
                        else -> core
                    }
                }
            }
            views.setTextViewText(wcDiffs[i], diffText)
            val day = zonedNow.hour in 6..17
            views.setImageViewBitmap(wcIcons[i], com.shortcutalter.app.weather.WeatherArt.icon(com.shortcutalter.core.weather.WeatherCondition.CLEAR, day, SMALL_ICON_PX))
            views.setTextColor(wcNames[i], primaryText(style))
            views.setTextColor(wcTimes[i], if (i == 0) style.accentOn() else primaryText(style))
            views.setTextColor(wcDiffs[i], dimText(style))
        }
        r.click(views, R.id.glass_root, configureIntent(context, r.widgetId))
        if (!r.preview) {
            val nextHour = java.time.ZonedDateTime.now().plusHours(1).withMinute(0).withSecond(5)
            GlassWidgetAlarms.scheduleAt(context, GlassWidgetKind.WORLDCLOCK, nextHour.toInstant().toEpochMilli())
        }
        return views
    }

    // ---- Next alarm --------------------------------------------------------------------

    private fun nextAlarm(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val layout = r.config.layout.coerceIn(0, 1)
        val views = r.views(if (layout == 0) R.layout.widget_g_alarm_0 else R.layout.widget_g_alarm_1)
        val info = context.getSystemService(android.app.AlarmManager::class.java)?.nextAlarmClock
        val at = info?.triggerTime ?: if (r.preview) System.currentTimeMillis() + 8 * 3_600_000L else null
        views.setTextViewText(R.id.alarm_label, r.string(R.string.alarm_next))
        if (at == null) {
            views.setTextViewText(R.id.alarm_time, "--:--")
            views.setTextViewText(R.id.alarm_day, r.string(R.string.alarm_none))
            views.setViewVisibility(R.id.alarm_in, View.GONE)
        } else {
            val time = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault())
            val fmt = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", r.locale)
            views.setTextViewText(R.id.alarm_time, time.format(fmt))
            val today = LocalDate.now()
            val day = when (time.toLocalDate()) {
                today -> r.string(R.string.weather_today)
                today.plusDays(1) -> r.string(R.string.worldclock_tomorrow)
                else -> time.dayOfWeek.getDisplayName(TextStyle.FULL, r.locale)
            }
            views.setTextViewText(R.id.alarm_day, day)
            val remaining = (at - System.currentTimeMillis()).coerceAtLeast(0)
            views.setViewVisibility(R.id.alarm_in, View.VISIBLE)
            views.setChronometer(R.id.alarm_in, SystemClock.elapsedRealtime() + remaining, r.string(R.string.alarm_in), true)
            views.setChronometerCountDown(R.id.alarm_in, true)
        }
        colorTexts(views, style, listOf(R.id.alarm_time), listOf(R.id.alarm_label, R.id.alarm_in))
        views.setTextColor(R.id.alarm_day, style.accentOn())
        views.setInt(R.id.alarm_icon, "setColorFilter", style.accentOn())
        val show = info?.showIntent ?: run {
            val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (alarms.resolveActivity(context.packageManager) != null) {
                PendingIntent.getActivity(context, r.widgetId, alarms, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            } else configureIntent(context, r.widgetId)
        }
        r.click(views, R.id.glass_root, show)
        return views
    }

    // ---- Sound effects -----------------------------------------------------------------

    private fun soundFx(r: Ctx): RemoteViews {
        val context = r.context
        val style = r.style
        val layout = r.config.layout.coerceIn(0, 1)
        val views = r.views(if (layout == 0) R.layout.widget_g_soundfx_0 else R.layout.widget_g_soundfx_1)
        val s = SoundFx.load(context)
        val on = s.enabled || r.preview
        val accent = style.accentOn() or OPAQUE
        val ink = primaryText(style)
        views.setTextViewText(R.id.fx_title, r.string(if (layout == 0) R.string.fx_title else R.string.fx_booster))
        views.setTextColor(R.id.fx_title, ink)
        tintIcon(views, style, R.id.fx_icon)
        views.setInt(R.id.fx_power, "setColorFilter", if (on) accent else dimText(style))
        r.click(views, R.id.fx_power, MediaKeyReceiver.intent(context, MediaKeyReceiver.FX_POWER))
        if (layout == 0) {
            val info = SoundFx.bands()
            views.setImageViewBitmap(
                R.id.fx_curve,
                MediaArt.eqCurve(600, 200, SoundFx.bandLevels(s), info.minMb, info.maxMb, on, accent, ink),
            )
            views.setTextViewText(R.id.fx_preset, SoundFx.presetName(context, s.preset))
            views.setTextViewText(R.id.fx_bass, r.string(R.string.fx_bass_short, s.bass / 10))
            views.setTextViewText(R.id.fx_virt, r.string(R.string.fx_virt_short, s.virtualizer / 10))
            colorTexts(views, style, listOf(R.id.fx_preset, R.id.fx_bass, R.id.fx_virt), emptyList())
            views.setInt(R.id.fx_preset_btn_icon, "setColorFilter", if (on) accent else ink)
            views.setInt(R.id.fx_bass_btn_icon, "setColorFilter", if (on && s.bass > 0) accent else ink)
            views.setInt(R.id.fx_virt_btn_icon, "setColorFilter", if (on && s.virtualizer > 0) accent else ink)
            r.click(views, R.id.fx_preset_btn, MediaKeyReceiver.intent(context, MediaKeyReceiver.FX_PRESET))
            r.click(views, R.id.fx_bass_btn, MediaKeyReceiver.intent(context, MediaKeyReceiver.FX_BASS))
            r.click(views, R.id.fx_virt_btn, MediaKeyReceiver.intent(context, MediaKeyReceiver.FX_VIRT))
            r.click(views, R.id.fx_curve, fxIntent(context, r.widgetId))
        } else {
            views.setTextViewText(R.id.fx_boost_value, "+${s.boostPercent}%")
            views.setTextColor(R.id.fx_boost_value, if (on && s.boostMb > 0) accent else ink)
            views.setTextViewText(R.id.fx_boost_label, r.string(R.string.fx_boost))
            views.setTextViewText(R.id.fx_vol_label, r.string(R.string.fx_volume))
            val all = com.shortcutalter.app.audio.SoundFxService.running
            views.setTextViewText(R.id.fx_all, r.string(if (all) R.string.fx_all_apps_on else R.string.fx_all_apps_off))
            colorTexts(views, style, listOf(R.id.fx_all), listOf(R.id.fx_boost_label, R.id.fx_vol_label))
            views.setInt(R.id.fx_all_icon, "setColorFilter", if (all) accent else ink)
            accentBar(views, R.id.fx_boost_bar, if (r.preview && s.boostMb == 0) 0.45f else s.boostPercent / 100f, style)
            accentBar(views, R.id.fx_volume, volumeFraction(context), style)
            fxBoostZones.forEachIndexed { i, id -> r.click(views, id, MediaKeyReceiver.intent(context, MediaKeyReceiver.FX_BOOST, (i * 100 + 4) / 9)) }
            fxVolZones.forEachIndexed { i, id -> r.click(views, id, MediaKeyReceiver.intent(context, MediaKeyReceiver.VOLUME, i)) }
            r.click(views, R.id.fx_all_btn, MediaKeyReceiver.intent(context, MediaKeyReceiver.FX_ALL_APPS))
        }
        r.click(views, R.id.glass_root, fxIntent(context, r.widgetId))
        return views
    }

    private fun fxIntent(context: Context, widgetId: Int): PendingIntent {
        val open = Intent(context, SoundFxActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .setData(Uri.parse("shortcutalter://sound-fx/$widgetId"))
        return PendingIntent.getActivity(context, widgetId * DOCK_REQUEST_STRIDE + 2, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun volumeFraction(context: Context): Float {
        val audio = context.getSystemService(android.media.AudioManager::class.java) ?: return 0f
        val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / max
    }

    private fun mmss(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
    }

    // ---- Shared bits -------------------------------------------------------------------

    /** The accent, unless it would vanish into the text colour (white accent on a light-
     * text finish) — then a calm amber/blue that still reads as "highlighted". */
    private fun GlassWidgetStyle.accentOn(): Int {
        val a = accent or OPAQUE
        return when {
            a == primaryText(this) && lightText -> 0xFFE0A243.toInt()
            a == primaryText(this) -> 0xFF2B59C3.toInt()
            else -> a
        }
    }

    private fun tintAccent(views: RemoteViews, style: GlassWidgetStyle, id: Int) {
        views.setInt(id, "setColorFilter", style.accentOn())
    }

    private fun tintIcon(views: RemoteViews, style: GlassWidgetStyle, id: Int) {
        views.setInt(id, "setColorFilter", primaryText(style))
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

    fun refreshIntent(context: Context, kind: GlassWidgetKind, widgetId: Int): PendingIntent {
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
    const val CONTACT_SEP = "\u001F"
    private val CALLIGRAPHY_LAYOUTS = setOf(
        "widget_g_date_4", "widget_g_date_5", "widget_g_date_6", "widget_g_date_7", "widget_g_hijri_2", "widget_g_hijri_3",
    )
    private val SLOT_KINDS = setOf(GlassWidgetKind.DOCK, GlassWidgetKind.APPS, GlassWidgetKind.CONTACTS, GlassWidgetKind.SCANNER)
    private val CONTACT_COLORS = intArrayOf(0x6F8FAF, 0x7E9F86, 0xB98A6E, 0x8F7F9F, 0x5F9A9A, 0xB07C86, 0xB7A06A)
    private const val PROGRESS_MAX = 1000
    private const val DOCK_REQUEST_STRIDE = 16
    private const val TAP_SLOT = 15
    private const val COMPASS_PX = 360
    private const val DIAL_PX = 420
    private const val TODO_WRAP_DP = 260
    private const val ICON_PX = 144
    private const val SMALL_ICON_PX = 72
}
