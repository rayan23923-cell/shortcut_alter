package com.shortcutalter.core

import com.shortcutalter.core.engine.BlockParser
import com.shortcutalter.core.store.StoreCatalog
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StoreCatalogTest {
    private val catalog: StoreCatalog by lazy {
        val file = listOf("../app/src/main/assets/store/catalog.json", "app/src/main/assets/store/catalog.json")
            .map(::File).first { it.exists() }
        StoreCatalog.parse(file.readText())
    }

    @Test
    fun `store ships at least 400 shortcuts with unique ids`() {
        assertTrue(catalog.items.size >= 400, "only ${catalog.items.size} shortcuts")
        assertEquals(catalog.items.size, catalog.items.map { it.id }.toSet().size)
    }

    @Test
    fun `every shortcut belongs to a known category and has both names`() {
        val ids = catalog.categories.map { it.id }.toSet()
        catalog.items.forEach {
            assertTrue(it.category in ids, "${it.id} has unknown category ${it.category}")
            assertTrue(it.name.ar.isNotBlank() && it.name.en.isNotBlank(), "${it.id} is missing a name")
            assertTrue(it.steps.isNotEmpty(), "${it.id} has no steps")
        }
    }

    @Test
    fun `every shortcut has balanced blocks in both languages`() {
        var n = 0
        catalog.items.forEach { item ->
            for (arabic in listOf(true, false)) {
                val shortcut = item.toShortcut(arabic, null, 0) { "s${n++}" }
                BlockParser.parse(shortcut.actions) // throws on unbalanced If/Repeat
            }
        }
    }

    @Test
    fun `localized params resolve per language`() {
        val item = catalog.items.first { it.id == "battery" }
        val ar = item.toShortcut(true, null, 0) { "x" }
        val en = item.toShortcut(false, null, 0) { "x" }
        assertTrue(ar.actions.last().params.getValue("text").contains("البطارية"))
        assertTrue(en.actions.last().params.getValue("text").startsWith("Battery"))
    }

    @Test
    fun `search matches both languages`() {
        assertTrue(catalog.search("كشاف").isNotEmpty() || catalog.search("الكشّاف").isNotEmpty())
        assertTrue(catalog.search("flashlight").isNotEmpty())
        assertTrue(catalog.search("weather", "weather").all { it.category == "weather" })
    }
}
