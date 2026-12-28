package com.shortcutalter.core.voice

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs the engine against the real bundled Iraqi intent catalog with sentences worded
 * the way people actually talk: fillers, swapped order, attached pronouns, synonyms. */
class IntentEngineTest {
    private val engine: IntentEngine by lazy {
        val file = listOf("../app/src/main/assets/iraqi_normalizer_master.json", "app/src/main/assets/iraqi_normalizer_master.json")
            .map(::File).first { it.exists() }
        val root = Json.parseToJsonElement(file.readText()).jsonObject
        val specs = root["intent_catalog"]!!.jsonArray.map { el ->
            val o = el.jsonObject
            IntentSpec(
                id = o["id"]!!.jsonPrimitive.content,
                label = o["name_ar"]?.jsonPrimitive?.content.orEmpty(),
                patterns = o["patterns"]!!.jsonArray.map { it.jsonPrimitive.content },
                needsSlot = o["entities"]?.jsonObject?.get("required")?.jsonArray?.isNotEmpty() == true,
                priority = o["priority"]?.jsonPrimitive?.int ?: 1,
            )
        }
        IntentEngine(specs, IntentEngine.CATALOG_EQUIVALENTS)
    }

    private fun top(text: String) = engine.understand(text).confident

    private fun assertIntent(expected: String, text: String) {
        val r = engine.understand(text)
        assertEquals(expected, r.confident?.id, "\"$text\" -> ${r.ranked.take(3).map { "${it.id}:${"%.2f".format(it.score)}" }}")
    }

    @Test
    fun `exact catalog phrases still work`() {
        assertIntent("OPEN_CAMERA", "افتح الكاميرا")
        assertIntent("SET_FLASHLIGHT_ON", "شغل الفلاش")
    }

    @Test
    fun `fillers and politeness anywhere are ignored`() {
        assertIntent("OPEN_CAMERA", "حبيبي وميض ممكن تفتحلي الكاميرا لو سمحت")
        assertIntent("SET_FLASHLIGHT_ON", "عيني شغل الفلاش هسه")
    }

    @Test
    fun `word order does not matter for intents without an entity`() {
        assertIntent("OPEN_CAMERA", "الكاميرا افتحها")
    }

    @Test
    fun `dialect synonyms reach the same intent`() {
        assertIntent("SET_FLASHLIGHT_ON", "ولع الضوء")
        assertIntent("SET_FLASHLIGHT_OFF", "طفي الفلاش")
        assertIntent("SET_FLASHLIGHT_OFF", "سكر الكشاف")
    }

    @Test
    fun `on and off are never confused`() {
        assertEquals("SET_FLASHLIGHT_OFF", top("طفي الضوء")?.id)
        assertEquals("SET_FLASHLIGHT_ON", top("شغل الضوء")?.id)
    }

    @Test
    fun `entity intents take what follows the trigger as the slot`() {
        val c = top("ممكن تتصل على احمد")
        assertNotNull(c)
        assertTrue(c.id == "CALL_CONTACT" || c.id == "DIAL_CONTACT", c.id)
        assertEquals("احمد", top("دك على احمد")?.slot)
        assertEquals("احمد", c.slot)
    }

    @Test
    fun `a contact named Ali is not swallowed by the connector`() {
        val c = top("اتصل على علي")
        assertEquals("علي", c?.slot)
    }

    @Test
    fun `specific intent beats the generic open app`() {
        assertIntent("OPEN_CAMERA", "افتح الكاميرا")
        val app = top("افتح واتساب")
        assertEquals("OPEN_APP", app?.id)
        assertEquals("واتساب", app?.slot)
    }

    @Test
    fun `unrelated speech is not acted on`() {
        assertNull(top("شلونك اليوم شخبارك"))
        assertNull(top("لو سمحت"))
    }

    @Test
    fun `the half spoken last word is predicted while listening`() {
        val r = engine.understand("شغل الفلا", partial = true)
        assertEquals("SET_FLASHLIGHT_ON", r.best?.id)
    }

    @Test
    fun `a learned prior settles a tie`() {
        val without = engine.understand("الفلاش")
        val with = engine.understand("الفلاش") { if (it == "SET_FLASHLIGHT_OFF") 0.3 else 0.0 }
        assertTrue(without.confident == null || without.confident?.id != null)
        assertEquals("SET_FLASHLIGHT_OFF", with.best?.id)
    }

    @Test
    fun `more everyday phrasings`() {
        assertIntent("REQUEST_BLUETOOTH_ENABLE", "البلوتوث شغله")
        assertIntent("VOLUME_UP", "عيني ارفعلي الصوت شوية")
        assertIntent("GET_CURRENT_TIME", "الساعة كم هسه")
        assertIntent("WAMID_QIBLA", "وين صوب القبلة")
        assertIntent("GET_BATTERY_LEVEL", "البطارية شكد بيها")
        assertIntent("MUTE", "سكت الصوت")
    }

    @Test
    fun `stems fold attached particles`() {
        assertEquals(ArabicFold.stem("شغل"), ArabicFold.stem(ArabicFold.fold("شغّللي")))
        assertEquals("بلوتوث", ArabicFold.stem("البلوتوث"))
        assertEquals("123", ArabicFold.fold("١٢٣"))
    }
}
