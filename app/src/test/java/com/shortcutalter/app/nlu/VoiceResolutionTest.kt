package com.shortcutalter.app.nlu

import com.shortcutalter.app.trigger.QuickRunMatcher
import com.shortcutalter.core.model.Shortcut
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The whole decision a typed or spoken command goes through (saved shortcuts, then the
 * built-in commands), against a typical library: what actually *runs* must be right, not
 * only what is understood.
 */
class VoiceResolutionTest {
    private val matcher by lazy {
        IraqiIntentMatcher.from(
            Json { ignoreUnknownKeys = true }.decodeFromString(
                IraqiNormalizerConfig.serializer(), File("src/main/assets/iraqi_normalizer_master.json").readText(),
            ),
        )
    }

    private val library = listOf("قل لي الطقس", "وقت صلاة الفجر", "ارفع الصوت", "تشغيل الفلاش", "اهتزاز", "وضع النوم", "روتين الصباح", "افتح الكاميرا")
        .mapIndexed { i, n -> Shortcut(id = "s$i", name = n) }

    /** "shortcut:<name>" or the intent id. */
    private fun resolve(q: String): String? {
        QuickRunMatcher.matchDetailed(q, library)
            ?.takeIf { it.exact || !ShortcutMeaningGuard.conflicts(matcher, q, it.shortcut) }
            ?.let { return "shortcut:${it.shortcut.name}" }
        return matcher.match(q)?.intent?.id
    }

    private val cases = listOf(
        "نزل الصوت" to "VOLUME_DOWN",
        "وطي الصوت" to "VOLUME_DOWN",
        "ارفع الصوت" to "shortcut:ارفع الصوت",
        "علي الصوت" to "shortcut:ارفع الصوت",
        "شغل الصوت" to "UNMUTE",
        "طفي الفلاش" to "SET_FLASHLIGHT_OFF",
        "شغل الفلاش" to "shortcut:تشغيل الفلاش",
        "شغل فلاش الموبايل" to "shortcut:تشغيل الفلاش",
        "افتح الكاميرا الامامية" to "OPEN_FRONT_CAMERA",
        "افتح الكاميرا" to "shortcut:افتح الكاميرا",
        "شلون الجو" to "shortcut:قل لي الطقس",
        "شلون الجو باجر" to "GET_WEATHER_FORECAST",
        "روتين الصباح" to "shortcut:روتين الصباح",
        "شغل روتين الصباح" to "shortcut:روتين الصباح",
        "وقت صلاة الفجر" to "shortcut:وقت صلاة الفجر",
        "شوكت الاذان" to "WAMID_PRAYER_TIMES",
        "هز الموبايل" to "VIBRATE_DEVICE",
        "اهتزاز" to "shortcut:اهتزاز",
        "كم بطارية الموبايل" to "GET_BATTERY_LEVEL",
        "شغل البلوتوث" to "REQUEST_BLUETOOTH_ENABLE",
        "افتح واتساب" to "OPEN_APP",
        "اتصل على احمد" to "DIAL_CONTACT",
        "سكت الموبايل" to "MUTE",
        "وقف الاغنية" to "PAUSE_MEDIA",
        "شوفلي شنو الطقس" to "shortcut:قل لي الطقس",
        "شوفلي الطقس" to "shortcut:قل لي الطقس",
        "شنو الطقس اليوم" to "shortcut:قل لي الطقس",
        "ابحث عن سعر الذهب" to "WEB_SEARCH",
    )

    @Test
    fun `without the guard loose name matching runs the opposite command`() {
        // Documents the bug the guard fixes.
        for (sens in 0..2) for ((q, _) in cases) {
            val old = QuickRunMatcher.match(q, library, fuzzySensitivity = sens)?.name ?: continue
            val now = resolve(q)
            if (now != "shortcut:$old") println("  OLD s$sens $q -> shortcut:$old, now $now")
        }
    }

    @Test
    fun `what runs is what was meant`() {
        val bad = cases.mapNotNull { (q, want) ->
            val got = resolve(q)
            // The built-in command doing the same as the shortcut is right too.
            val same = mapOf("shortcut:قل لي الطقس" to "GET_CURRENT_WEATHER", "shortcut:ارفع الصوت" to "VOLUME_UP", "shortcut:تشغيل الفلاش" to "SET_FLASHLIGHT_ON", "WEB_SEARCH" to "SEARCH_PLACE")
            val ok = got == want || same[want] == got
            if (ok) null else "$q: want $want got $got"
        }
        bad.forEach { println("  MISS $it") }
        assertTrue(bad.isEmpty(), bad.joinToString("\n"))
    }
}
