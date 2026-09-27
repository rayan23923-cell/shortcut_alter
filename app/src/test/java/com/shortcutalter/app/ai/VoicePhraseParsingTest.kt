package com.shortcutalter.app.ai

import kotlin.test.Test
import kotlin.test.assertEquals

class VoicePhraseParsingTest {
    @Test
    fun `a bare array inside markdown fences is read`() {
        val reply = "```json\n[\"افتحلي شاهد\", \"شغللي شاهد\", \"open shahid\"]\n```"
        assertEquals(listOf("افتحلي شاهد", "شغللي شاهد", "open shahid"), VoicePhraseGenerator.parsePhrases(reply))
    }

    @Test
    fun `an object with a phrases key is read`() {
        val reply = """{"phrases": ["افتح شاهد", "ابي شاهد"]}"""
        assertEquals(listOf("افتح شاهد", "ابي شاهد"), VoicePhraseGenerator.parsePhrases(reply))
    }

    @Test
    fun `blanks and case-insensitive duplicates are dropped`() {
        val reply = """["Open Shahid", "open shahid", "  ", "شغللي شاهد"]"""
        assertEquals(listOf("Open Shahid", "شغللي شاهد"), VoicePhraseGenerator.parsePhrases(reply))
    }

    @Test
    fun `an unreadable reply means no phrases`() {
        assertEquals(emptyList(), VoicePhraseGenerator.parsePhrases("sorry, I can't help with that"))
    }
}
