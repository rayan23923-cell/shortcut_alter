package com.shortcutalter.core.voice

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Sentences the way people actually say them to their phone (with "الموبايل", no article,
 * extra words, dialect verbs), each with the intent it must run. */
class IntentEngineRealSpeechTest {
    private val cases = listOf(
        "شغل فلاش الموبايل" to "SET_FLASHLIGHT_ON",
        "شغل فلاش" to "SET_FLASHLIGHT_ON",
        "ولع ضوء التلفون" to "SET_FLASHLIGHT_ON",
        "طفي فلاش الموبايل" to "SET_FLASHLIGHT_OFF",
        "سكر الضوء مال الموبايل" to "SET_FLASHLIGHT_OFF",
        "شغل البلوتوث مال الموبايل" to "REQUEST_BLUETOOTH_ENABLE",
        "شغل بلوتوث" to "REQUEST_BLUETOOTH_ENABLE",
        "افتح واي فاي" to "OPEN_WIFI_SETTINGS",
        "ارفع صوت الموبايل" to "VOLUME_UP",
        "نزل صوت الجهاز شوية" to "VOLUME_DOWN",
        "سكت الموبايل" to "MUTE",
        "خلي الموبايل صامت" to "SET_DND",
        "افتح كاميرا الموبايل" to "OPEN_CAMERA",
        "صورني سيلفي" to "OPEN_FRONT_CAMERA",
        "كم بطارية الموبايل" to "GET_BATTERY_LEVEL",
        "شكد شحن الموبايل" to "GET_BATTERY_LEVEL",
        "شكد الساعة" to "GET_CURRENT_TIME",
        "شلون الجو باجر" to "GET_WEATHER_FORECAST",
        "شلون الجو" to "GET_CURRENT_WEATHER",
        "افتح اعدادات الموبايل" to "OPEN_SETTINGS",
        "افتح الاعدادات" to "OPEN_SETTINGS",
        "افتح الكالكوليتر" to "OPEN_APP",
        "افتح واتساب" to "OPEN_APP",
        "شغل يوتيوب" to "OPEN_APP",
        "افتح المعرض" to "OPEN_GALLERY",
        "افتح الصور مالتي" to "OPEN_GALLERY",
        "خذ سكرين شوت" to "TAKE_SCREENSHOT",
        "صور الشاشة" to "TAKE_SCREENSHOT",
        "وقف الاغنية" to "PAUSE_MEDIA",
        "الاغنية الجاية" to "NEXT_MEDIA",
        "شوكت الاذان" to "WAMID_PRAYER_TIMES",
        "وين القبلة" to "WAMID_QIBLA",
        "اتصل على امي" to "DIAL_CONTACT",
        "دك على ابو علي" to "DIAL_CONTACT",
        "وديني للمنصور" to "NAVIGATE_TO_PLACE",
        "افتح الخرائط" to "OPEN_MAP",
        "افتح الساعة" to "OPEN_ALARM_APP",
        "سويلي منبه الساعة ستة الصبح" to "SET_ALARM",
        "فعل عدم الازعاج" to "SET_DND",
        "هز الموبايل" to "VIBRATE_DEVICE",
    )

    @Test
    fun `everyday sentences run the right command`() {
        val file = listOf("../app/src/main/assets/iraqi_normalizer_master.json", "app/src/main/assets/iraqi_normalizer_master.json")
            .map(::File).first { it.exists() }
        val specs = Json.parseToJsonElement(file.readText()).jsonObject["intent_catalog"]!!.jsonArray.map { it.jsonObject }.map { o ->
            IntentSpec(
                o["id"]!!.jsonPrimitive.content, "",
                o["patterns"]!!.jsonArray.map { it.jsonPrimitive.content },
                o["entities"]?.jsonObject?.get("required")?.jsonArray?.isNotEmpty() == true,
                o["priority"]?.jsonPrimitive?.int ?: 1,
            )
        }
        val engine = IntentEngine(specs, IntentEngine.CATALOG_EQUIVALENTS)
        val groups = IntentEngine.CATALOG_EQUIVALENTS
        val bad = cases.mapNotNull { (text, want) ->
            val r = engine.understand(text)
            val got = r.confident?.id
            if (got == want || groups.any { want in it && got in it }) null
            else "$text: want $want got $got ${r.ranked.take(3).map { it.id + ":" + "%.2f".format(it.score) + "/" + "%.2f".format(it.fit) }}"
        }
        bad.forEach { println("  MISS $it") }
        println("Real speech: ${cases.size - bad.size}/${cases.size}")
        assertTrue(bad.isEmpty(), bad.joinToString("\n"))
    }
}
