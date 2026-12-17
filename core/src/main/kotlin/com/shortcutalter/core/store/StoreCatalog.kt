package com.shortcutalter.core.store

import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A text that ships in both store languages; [get] picks Arabic or English. */
data class StoreText(val ar: String, val en: String) {
    fun get(arabic: Boolean): String = if (arabic) ar.ifBlank { en } else en.ifBlank { ar }
}

data class StoreCategory(val id: String, val name: StoreText, val color: Long, val icon: String = "")

/** One step template. A param value is either plain text or a [StoreText] picked by locale. */
data class StoreStep(val type: String, val params: Map<String, StoreText>)

data class StoreItem(
    val id: String,
    val category: String,
    val name: StoreText,
    val description: StoreText,
    val glyph: String,
    val color: Long,
    val steps: List<StoreStep>,
) {
    /** Builds a library shortcut from this template, filed under the category's name. */
    fun toShortcut(arabic: Boolean, folder: String?, now: Long, newId: () -> String): Shortcut = Shortcut(
        id = newId(),
        name = name.get(arabic),
        glyph = glyph,
        color = color,
        actions = steps.map { step -> ActionStep(newId(), step.type, step.params.mapValues { it.value.get(arabic) }) },
        createdAt = now,
        updatedAt = now,
        folder = folder,
    )

    /** Lower-cased text the store's search box matches against, in both languages. */
    val searchText: String by lazy {
        listOf(name.ar, name.en, description.ar, description.en).joinToString(" ").lowercase()
    }
}

data class StoreCatalog(val version: Int, val categories: List<StoreCategory>, val items: List<StoreItem>) {
    fun itemsIn(categoryId: String?): List<StoreItem> =
        if (categoryId == null) items else items.filter { it.category == categoryId }

    fun search(query: String, categoryId: String? = null): List<StoreItem> {
        val q = query.trim().lowercase()
        val base = itemsIn(categoryId)
        if (q.isEmpty()) return base
        val words = q.split(Regex("\\s+"))
        return base.filter { item -> words.all { item.searchText.contains(it) } }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): StoreCatalog {
            val root = json.parseToJsonElement(text).jsonObject
            val categories = root.getValue("categories").jsonArray.map { el ->
                val o = el.jsonObject
                StoreCategory(o.str("id"), o.getValue("name").text(), parseColor(o.str("color")), o["icon"]?.jsonPrimitive?.content.orEmpty())
            }
            val items = root.getValue("items").jsonArray.map { el ->
                val o = el.jsonObject
                StoreItem(
                    id = o.str("id"),
                    category = o.str("cat"),
                    name = o.getValue("name").text(),
                    description = o.getValue("desc").text(),
                    glyph = o.str("glyph"),
                    color = parseColor(o.str("color")),
                    steps = o.getValue("steps").jsonArray.map { s ->
                        val so = s.jsonObject
                        StoreStep(
                            type = so.str("t"),
                            params = (so["p"] as? JsonObject).orEmpty().mapValues { it.value.text() },
                        )
                    },
                )
            }
            return StoreCatalog(root["version"]?.jsonPrimitive?.int ?: 1, categories, items)
        }

        private fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content

        private fun JsonElement.text(): StoreText = when (this) {
            is JsonPrimitive -> StoreText(content, content)
            is JsonObject -> StoreText(this["ar"]?.jsonPrimitive?.content.orEmpty(), this["en"]?.jsonPrimitive?.content.orEmpty())
            else -> StoreText("", "")
        }

        private fun parseColor(raw: String): Long = raw.removePrefix("0x").removePrefix("0X").toLong(16)
    }
}
