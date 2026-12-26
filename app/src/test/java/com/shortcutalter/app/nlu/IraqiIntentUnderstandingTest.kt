package com.shortcutalter.app.nlu

import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The real bundled catalog through [IraqiIntentMatcher.match], now backed by the deep
 * understanding engine with the old prefix matcher as fallback. */
class IraqiIntentUnderstandingTest {
    private val matcher by lazy {
        val json = File("src/main/assets/iraqi_normalizer_master.json").readText()
        IraqiIntentMatcher.from(Json { ignoreUnknownKeys = true }.decodeFromString(IraqiNormalizerConfig.serializer(), json))
    }

    @Test
    fun `natural phrasing reaches the intent`() {
        assertEquals("SET_FLASHLIGHT_ON", matcher.match("حبيبي ممكن تولعلي الضوء لو سمحت")?.intent?.id)
        assertEquals("REQUEST_BLUETOOTH_ENABLE", matcher.match("البلوتوث شغله")?.intent?.id)
        assertEquals("VOLUME_UP", matcher.match("عيني ارفعلي الصوت شوية")?.intent?.id)
        assertEquals("SET_FLASHLIGHT_ON", matcher.match("شغل فلاش الموبايل")?.intent?.id)
        assertEquals("OPEN_CAMERA", matcher.match("افتح كاميرا الموبايل")?.intent?.id)
        assertEquals("OPEN_SETTINGS", matcher.match("افتح اعدادات الموبايل")?.intent?.id)
    }

    @Test
    fun `alarm time survives as the slot in the form the parser reads`() {
        val m = matcher.match("ممكن تسويلي منبه بالسبعة الصبح")
        assertNotNull(m)
        assertEquals("SET_ALARM", m.intent.id)
        assertEquals(7 to 0, IraqiEntityParsers.parseAlarmTime(m.remainder))
    }

    @Test
    fun `contact keeps its name after an attached preposition`() {
        val m = matcher.match("اتصل باحمد")
        assertNotNull(m)
        assertEquals("احمد", m.remainder)
    }

    @Test
    fun `a confirmed choice wins for the same words`() {
        val m = matcher.match("الفلاش", remembered = "SET_FLASHLIGHT_OFF")
        assertEquals("SET_FLASHLIGHT_OFF", m?.intent?.id)
    }

    @Test
    fun `old prefix phrasing still works`() {
        assertEquals("OPEN_APP", matcher.match("افتح يوتيوب")?.intent?.id)
        assertEquals("يوتيوب", matcher.match("افتح يوتيوب")?.remainder)
    }
}
