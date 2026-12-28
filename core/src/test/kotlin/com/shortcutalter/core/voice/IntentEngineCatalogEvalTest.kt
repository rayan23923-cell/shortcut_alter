package com.shortcutalter.core.voice

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Accuracy over the catalog's own generation templates ("تكدر افتح الكاميرا؟", "دور على
 * {place_or_query}" ...) with sample entities: guards against a change that quietly makes
 * the engine worse across the board rather than on one hand-picked sentence.
 */
class IntentEngineCatalogEvalTest {
    private val samples = mapOf(
        "app" to "واتساب", "contact" to "احمد", "phone_number" to "07701234567", "place" to "المنصور",
        "place_or_query" to "مطعم قريب", "search_query" to "سعر الذهب", "media_query" to "فيروز", "url" to "google.com",
        "time" to "الساعه سبعه الصبح", "date" to "باجر", "duration" to "خمس دقايق", "percent" to "خمسين",
        "message_text" to "وصلت البيت", "note_text" to "اشتري خبز", "task_text" to "ادفع الفاتوره",
        "notification_text" to "اشرب ماي", "math_expression" to "5 زائد 7", "ringer_mode" to "صامت",
        "title" to "اجتماع", "qr_content" to "مرحبا", "shortcut_name" to "الطقس",
    )

    @Test
    fun `catalog templates are understood`() {
        val file = listOf("../app/src/main/assets/iraqi_normalizer_master.json", "app/src/main/assets/iraqi_normalizer_master.json")
            .map(::File).first { it.exists() }
        val intents = Json.parseToJsonElement(file.readText()).jsonObject["intent_catalog"]!!.jsonArray.map { it.jsonObject }
        val specs = intents.map { o ->
            IntentSpec(
                o["id"]!!.jsonPrimitive.content, "",
                o["patterns"]!!.jsonArray.map { it.jsonPrimitive.content },
                o["entities"]?.jsonObject?.get("required")?.jsonArray?.isNotEmpty() == true,
                o["priority"]?.jsonPrimitive?.int ?: 1,
            )
        }
        val engine = IntentEngine(specs, IntentEngine.CATALOG_EQUIVALENTS)
        val group = IntentEngine.CATALOG_EQUIVALENTS
        var total = 0
        var right = 0
        var wrong = 0
        val misses = mutableListOf<String>()
        for (o in intents) {
            val id = o["id"]!!.jsonPrimitive.content
            val templates = o["generation_templates"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
            for (t in templates) {
                val text = Regex("""\{(\w+)\}""").replace(t) { samples[it.groupValues[1]] ?: "شي" }
                total++
                val r = engine.understand(text)
                val got = r.confident?.id
                val same = got == id || group.any { id in it && got in it } ||
                    // Two intents triggered by the very same words: either is right.
                    (got != null && specs.first { it.id == id }.patterns.any { p -> specs.first { it.id == got }.patterns.contains(p) })
                when {
                    same -> right++
                    got != null -> { wrong++; misses += "$text: $id -> $got" }
                    else -> misses += "$text: $id -> ? ${r.ranked.take(2).map { it.id + ":" + "%.2f".format(it.score) }}"
                }
            }
        }
        println("IntentEngine catalog eval: $right/$total right, $wrong wrong, ${total - right - wrong} unsure")
        misses.take(60).forEach { println("  $it") }
        assertTrue(right >= total * 0.85, "accuracy ${right * 100 / total}%")
        assertTrue(wrong <= total * 0.05, "wrong ${wrong * 100 / total}%")
    }
}
