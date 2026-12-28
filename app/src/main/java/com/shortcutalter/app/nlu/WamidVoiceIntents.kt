package com.shortcutalter.app.nlu

import android.content.Context
import android.content.Intent
import com.shortcutalter.app.MainActivity
import com.shortcutalter.app.R
import com.shortcutalter.app.player.PlayerActivity
import com.shortcutalter.app.ui.qibla.QiblaActivity
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.app.widget.glass.GlassWidgetStore
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.app.widget.glass.WidgetContent
import com.shortcutalter.app.widget.glass.WidgetPlace
import com.shortcutalter.core.prayer.Prayer
import com.shortcutalter.core.prayer.PrayerCalculator
import com.shortcutalter.core.prayer.PrayerMethod
import com.shortcutalter.core.prayer.adjusted
import com.shortcutalter.app.widget.glass.PrayerAdjustments
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Voice intents for Wamid's own features (catalog ids WAMID_*, added by
 * tools/voice/add_dialects.py): prayer times, the next prayer, Qibla, Hijri date, a daily
 * dhikr, and opening the player, widget library or store. Answers are spoken/shown with
 * the same result step every other command uses; screens open directly.
 */
object WamidVoiceIntents {
    sealed interface Outcome {
        data class Say(val text: String) : Outcome
        data class Open(val intent: Intent) : Outcome
    }

    fun handle(context: Context, intentId: String): Outcome? = when (intentId) {
        "WAMID_PRAYER_TIMES" -> Outcome.Say(prayerTimes(context))
        "WAMID_NEXT_PRAYER" -> Outcome.Say(nextPrayer(context))
        "WAMID_HIJRI_DATE" -> Outcome.Say(hijri(context))
        "WAMID_NEXT_ALARM" -> Outcome.Say(com.shortcutalter.app.brain.Answers.nextAlarm(context))
        "WAMID_DHIKR" -> WidgetContent.dhikrOfDay(LocalDate.now()).let { Outcome.Say("${it.text} (${it.sourceAr})") }
        "WAMID_QIBLA" -> Outcome.Open(Intent(context, QiblaActivity::class.java))
        "WAMID_OPEN_PLAYER" -> Outcome.Open(Intent(context, PlayerActivity::class.java))
        "WAMID_OPEN_WIDGETS" -> Outcome.Open(mainTab(context, MainActivity.TAB_WIDGETS))
        "WAMID_OPEN_STORE" -> Outcome.Open(mainTab(context, MainActivity.TAB_STORE))
        else -> null
    }

    private fun mainTab(context: Context, tab: String) =
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_TAB, tab)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    /** City and method of the user's first prayer widget, else their location / Baghdad. */
    private fun settings(context: Context): Pair<WidgetPlace, PrayerMethod> {
        val ids = runCatching {
            android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetIds(
                android.content.ComponentName(context, GlassWidgets.providerClass(GlassWidgetKind.PRAYER)),
            )
        }.getOrNull()
        val config = ids?.firstOrNull()?.let { GlassWidgetStore(context).get(it) }
        val place = WidgetPlace.resolve(context, config?.cityId.orEmpty())
        val method = runCatching { PrayerMethod.valueOf(config?.prayerMethod ?: "MWL") }.getOrDefault(PrayerMethod.MWL)
        adjustments = PrayerAdjustments.get(context)
        return place to method
    }

    private var adjustments: Map<Prayer, Int> = emptyMap()

    private fun times(place: WidgetPlace, method: PrayerMethod, date: LocalDate) =
        PrayerCalculator.compute(date, place.lat, place.lon, place.zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0, method)
            .adjusted(adjustments)

    private val order = listOf(Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)

    private fun prayerTimes(context: Context): String {
        val (place, method) = settings(context)
        val today = ZonedDateTime.now(place.zone).toLocalDate()
        val t = times(place, method, today)
        val fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        val list = order.joinToString("، ") { "${GlassWidgetRenderer.prayerName(context, it)} ${t[it].format(fmt)}" }
        return context.getString(R.string.voice_prayer_times, place.name, list)
    }

    private fun nextPrayer(context: Context): String {
        val (place, method) = settings(context)
        val now = ZonedDateTime.now(place.zone)
        val today = times(place, method, now.toLocalDate())
        val next = today.next(now.toLocalTime())
        val (prayer, at) = if (next != null) {
            next to now.toLocalDate().atTime(today[next]).atZone(place.zone)
        } else {
            val tomorrow = now.toLocalDate().plusDays(1)
            Prayer.FAJR to tomorrow.atTime(times(place, method, tomorrow)[Prayer.FAJR]).atZone(place.zone)
        }
        val left = Duration.between(now, at)
        val fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        return context.getString(
            R.string.voice_next_prayer,
            GlassWidgetRenderer.prayerName(context, prayer),
            at.toLocalTime().format(fmt),
            left.toHours().toInt(),
            (left.toMinutes() % 60).toInt(),
        )
    }

    private fun hijri(context: Context): String {
        val locale = Locale.getDefault()
        val h = WidgetContent.hijri(LocalDate.now()) ?: return context.getString(R.string.voice_hijri_unavailable)
        return context.getString(R.string.voice_hijri_date, h.day, h.monthName(locale), h.year)
    }
}
