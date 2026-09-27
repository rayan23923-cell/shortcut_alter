package com.shortcutalter.app.speech

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WhisperModelCatalogTest {
    @Test
    fun `ids and file names are unique`() {
        val models = WhisperModelCatalog.models
        assertEquals(models.size, models.map { it.id }.toSet().size)
        assertEquals(models.size, models.map { it.fileName }.toSet().size)
    }

    @Test
    fun `each model downloads the file it expects on disk`() {
        for (model in WhisperModelCatalog.models) {
            assertTrue(model.downloadUrl.endsWith("/${model.fileName}"), model.id)
        }
    }

    @Test
    fun `tiny stays the default so existing unpicked selections keep resolving to it`() {
        assertEquals("tiny", WhisperModelCatalog.models.first().id)
    }

    @Test
    fun `every quantized model has a full-precision twin`() {
        val ids = WhisperModelCatalog.models.map { it.id }.toSet()
        for (id in ids.filter { it.endsWith("-q5_1") }) {
            assertTrue(id.removeSuffix("-q5_1") in ids, id)
        }
    }
}
