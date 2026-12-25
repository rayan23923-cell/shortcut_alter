package com.shortcutalter.app.brain

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.shortcutalter.app.nlu.SystemIntentCommands
import com.shortcutalter.app.nlu.WamidVoiceIntents
import com.shortcutalter.app.trigger.SmartCommand
import com.shortcutalter.app.weather.WeatherStore
import com.shortcutalter.app.widget.glass.WidgetPlace
import com.shortcutalter.core.engine.MathEvaluator
import com.shortcutalter.core.weather.WeatherCondition
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Questions answered out loud on the assistant screen, like Siri: "شكد الساعة", "شكد
 * البطارية", "شلون الجو", "شوكت الأذان", "شكد 15 ضرب 4", "شوكت المنبه". Everything is worked
 * out on the phone (the weather uses the same forecast as the weather widget). [answer]
 * returns the sentence to say, or null when the request is an action, not a question; the
 * [Actuator] then runs it as before. To answer a new kind of question, add its intent here.
 */
object Answers {
    /** Intents that are questions. Their answers show nothing private (no clipboard, no contacts). */
    val QUESTIONS = setOf(
        "GET_CURRENT_TIME", "GET_BATTERY_LEVEL", "CHECK_IS_CHARGING", "GET_CURRENT_WEATHER", "GET_WEATHER_FORECAST",
        "WAMID_PRAYER_TIMES", "WAMID_NEXT_PRAYER", "WAMID_HIJRI_DATE", "WAMID_DHIKR", "CALCULATE_MATH", "WAMID_NEXT_ALARM",
    )

    suspend fun answer(context: Context, p: Proposal): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        when (val t = p.target) {
            is Target.Intent -> if (t.id in QUESTIONS || t.id in SAY_ONLY) runCatching { forIntent(context, t.id, t.entity) }.getOrNull() else null
            is Target.Smart -> if (t.kind == "math") math(t.detail) else null
            else -> null
        }
    }

    private suspend fun forIntent(context: Context, id: String, entity: String): String? = when (id) {
        "GET_CURRENT_TIME" -> {
            val now = java.time.LocalTime.now()
            val day = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()))
            "الساعة ${now.format(DateTimeFormatter.ofPattern("h:mm", Locale.getDefault()))} ${if (now.hour < 12) "الصبح" else if (now.hour < 17) "الظهر" else "المسا"}، $day"
        }
        "GET_BATTERY_LEVEL", "CHECK_IS_CHARGING" -> battery(context)
        "GET_CURRENT_WEATHER", "GET_WEATHER_FORECAST" -> weather(context, tomorrow = id == "GET_WEATHER_FORECAST" && listOf("باچر", "باجر", "بكره", "بكرة", "غدا", "tomorrow").any { entity.contains(it) })
        "WAMID_PRAYER_TIMES", "WAMID_NEXT_PRAYER", "WAMID_HIJRI_DATE", "WAMID_DHIKR" ->
            (WamidVoiceIntents.handle(context, id) as? WamidVoiceIntents.Outcome.Say)?.text
        "CALCULATE_MATH" -> math(entity)
        "WAMID_NEXT_ALARM" -> nextAlarm(context)
        else -> (SystemIntentCommands.handle(context, id, entity) as? SystemIntentCommands.Outcome.Say)?.text
            ?.takeIf { id in SAY_ONLY }
    }

    /** SystemIntentCommands whose whole job is a sentence (safe to compute without side effects). */
    private val SAY_ONLY = setOf("MAKE_PDF", "CONFIRM")

    private fun battery(context: Context): String {
        val bm = context.getSystemService(BatteryManager::class.java)
        val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return when {
            level < 0 -> if (charging) "الموبايل على الشاحن" else "الموبايل مو على الشاحن"
            charging -> "البطارية $level٪ وهي على الشاحن"
            level <= 15 -> "البطارية $level٪ بس، اشحنه قريب"
            else -> "البطارية $level٪"
        }
    }

    private fun weather(context: Context, tomorrow: Boolean): String? {
        val place = WidgetPlace.resolve(context, "")
        val r = WeatherStore.cached(context, place)?.takeIf { !WeatherStore.isStale(it) } ?: WeatherStore.fetch(context, place)
            ?: return null
        if (tomorrow) {
            val d = r.days.getOrNull(1) ?: return null
            val rain = d.rainChance?.takeIf { it >= 30 }?.let { "، احتمال مطر $it٪" }.orEmpty()
            return "باچر ب${place.name} ${sky(d.condition)}، العظمى ${d.maxC.roundToInt()} والصغرى ${d.minC.roundToInt()}$rain"
        }
        val c = r.current
        val today = r.today
        val range = today?.let { "، العظمى اليوم ${it.maxC.roundToInt()} والصغرى ${it.minC.roundToInt()}" }.orEmpty()
        return "ب${place.name} هسه ${c.tempC.roundToInt()} درجة و${sky(c.condition)}$range"
    }

    private fun sky(c: WeatherCondition) = when (c) {
        WeatherCondition.CLEAR -> "صافي"
        WeatherCondition.PARTLY_CLOUDY -> "غائم جزئياً"
        WeatherCondition.CLOUDY -> "غائم"
        WeatherCondition.FOG -> "ضباب"
        WeatherCondition.DRIZZLE -> "رذاذ"
        WeatherCondition.RAIN -> "ممطر"
        WeatherCondition.SNOW -> "ثلج"
        WeatherCondition.STORM -> "عاصفة"
    }

    private fun math(text: String): String? {
        val expr = SmartCommand.extractMathExpression(text) ?: text.takeIf { it.any(Char::isDigit) } ?: return null
        val v = runCatching { MathEvaluator.evaluate(expr) }.getOrNull() ?: return null
        val shown = if (v == Math.floor(v) && kotlin.math.abs(v) < 1e15) v.toLong().toString() else "%.4f".format(Locale.US, v).trimEnd('0').trimEnd('.')
        return "الجواب $shown"
    }

    internal fun nextAlarm(context: Context): String {
        val next = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return "ما عندك منبه مضبوط"
        val at = Instant.ofEpochMilli(next.triggerTime).atZone(ZoneId.systemDefault())
        val day = when (at.toLocalDate()) {
            LocalDate.now() -> "اليوم"
            LocalDate.now().plusDays(1) -> "باچر"
            else -> at.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))
        }
        return "منبهك الجاي $day الساعة ${at.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))}"
    }
}
