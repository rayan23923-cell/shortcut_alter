package com.shortcutalter.app.widget.glass.mold

import android.content.Context
import android.os.BatteryManager
import android.text.format.DateFormat
import com.shortcutalter.app.weather.WeatherStore
import com.shortcutalter.app.widget.glass.GlassWidgetConfig
import com.shortcutalter.app.widget.glass.WidgetPlace
import com.shortcutalter.core.weather.OpenMeteo
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.util.Locale

/** What the drawings read. Everything is looked up only when a design asks for it. */
class MoldData(val context: Context, val config: GlassWidgetConfig, val widgetId: Int, val preview: Boolean) {
    val locale: Locale = Locale.getDefault()
    val arabic = locale.language == "ar"

    /** The words that were drawn, for a screen reader. */
    val said = mutableListOf<String>()

    /** The smallest writing on the drawing, in its own units, and what it says. */
    var smallest = Float.MAX_VALUE; private set
    var smallestText = ""; private set
    fun wrote(s: String, size: Float) { if (s.isNotBlank() && size < smallest) { smallest = size; smallestText = s } }

    fun s(id: Int, vararg args: Any): String = plain(if (args.isEmpty()) context.getString(id) else context.getString(id, *args))

    /** A counted thing in the phone's own grammar: "3 أيام" but "11 يوماً". */
    fun many(id: Int, n: Int): String = plain(context.resources.getQuantityString(id, n, n))

    /** The widgets write every number in one set of digits, the same as the clocks beside them. */
    fun plain(s: String): String = if (s.none { it in '\u0660'..'\u0669' }) s else s.map { if (it in '\u0660'..'\u0669') '0' + (it - '\u0660') else it }.joinToString("")

    // ---- Time ----

    val now: LocalDateTime by lazy {
        val t = LocalDateTime.now()
        if (preview) t.toLocalDate().atTime(LocalTime.of(10, 28)) else t.withSecond(0)
    }
    val today: LocalDate get() = now.toLocalDate()
    val is24: Boolean by lazy { DateFormat.is24HourFormat(context) }
    fun hourOf(t: LocalTime) = if (is24) t.hour else (t.hour + 11) % 12 + 1
    fun two(n: Int): String = String.format(Locale.US, "%02d", n)
    val hh: String get() = two(hourOf(now.toLocalTime()))
    val mm: String get() = two(now.minute)
    val time: String get() = "$hh:$mm"
    /** AM or PM in the phone's words. */
    val half: String get() = date("a")
    fun clock(t: LocalTime): String = "${hourOf(t)}:${two(t.minute)}"

    /** Dates in words of the phone's language with the digits the faces are drawn in. */
    fun date(pattern: String, at: java.time.temporal.TemporalAccessor = now): String =
        DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.STANDARD).format(at).let { if (arabic) it else it }
    fun day(style: TextStyle = TextStyle.FULL, at: LocalDate = today): String = at.dayOfWeek.getDisplayName(style, locale).caps()
    fun month(style: TextStyle = TextStyle.FULL_STANDALONE, at: LocalDate = today): String = at.month.getDisplayName(style, locale).caps()
    fun String.caps(): String = if (arabic) this else uppercase(locale)
    /** A weekday as narrow as the language allows. */
    fun dayLetter(d: java.time.DayOfWeek): String = if (arabic) d.getDisplayName(TextStyle.FULL, locale).removePrefix("ال").take(1) else d.getDisplayName(TextStyle.NARROW, locale)
    fun dayShort(d: java.time.DayOfWeek): String = if (arabic) d.getDisplayName(TextStyle.FULL, locale).removePrefix("ال") else d.getDisplayName(TextStyle.SHORT, locale).uppercase(locale)

    /** The owner's apps first, then the phone's everyday ones. */
    val apps: List<String> by lazy {
        val picked = config.appPackages.filter { it.isNotBlank() }
        picked + (com.shortcutalter.app.widget.glass.GlassWidgetRenderer.everydayApps(context, Molds.ZONES + picked.size) - picked.toSet())
    }

    // ---- Battery ----

    private val battery by lazy { context.getSystemService(BatteryManager::class.java) }
    val level: Int by lazy { battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: if (preview) 68 else 0 }
    val charge: Float get() = level / 100f
    val charging: Boolean by lazy { battery?.isCharging == true }

    // ---- Weather ----

    val place: WidgetPlace by lazy { WidgetPlace.resolve(context, config.cityId) }
    val unit by lazy { WeatherStore.unit(context) }
    val report by lazy { WeatherStore.cached(context, place) ?: if (preview) OpenMeteo.sample() else null }
    /** The US air quality index, once it was fetched. */
    val aqi: Int? by lazy { WeatherStore.airQuality(context, place) ?: if (preview) 49 else null }
    fun temp(c: Double?): String = c?.let { unit.format(it, Locale.US) } ?: "--°"
}
