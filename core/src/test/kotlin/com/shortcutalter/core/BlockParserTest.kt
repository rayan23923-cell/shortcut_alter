package com.shortcutalter.core

import com.shortcutalter.core.engine.BlockParser
import com.shortcutalter.core.engine.ControlFlow
import com.shortcutalter.core.engine.ShortcutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BlockParserTest {
    private val nested = listOf(
        step(ControlFlow.REPEAT),          // 0
        ifStep("a", "equals", "b"),        // 1
        step("text.text"),                 // 2
        step(ControlFlow.OTHERWISE),       // 3
        step("text.text"),                 // 4
        step(ControlFlow.END_IF),          // 5
        step(ControlFlow.END_REPEAT),      // 6
        step("text.text"),                 // 7
    )

    @Test
    fun `indent levels follow block depth`() {
        assertEquals(listOf(0, 1, 2, 1, 2, 1, 0, 0), BlockParser.indentLevels(nested))
    }

    @Test
    fun `block range spans opener to matching closer`() {
        assertEquals(0..6, BlockParser.blockRange(nested, 0))
        assertEquals(1..5, BlockParser.blockRange(nested, 1))
        assertEquals(2..2, BlockParser.blockRange(nested, 2))
    }

    @Test
    fun `mismatched markers are rejected`() {
        assertFailsWith<ShortcutException> { BlockParser.parse(listOf(step(ControlFlow.END_IF))) }
        assertFailsWith<ShortcutException> { BlockParser.parse(listOf(step(ControlFlow.REPEAT), step(ControlFlow.END_IF))) }
        assertFailsWith<ShortcutException> { BlockParser.parse(listOf(step(ControlFlow.REPEAT), step(ControlFlow.OTHERWISE))) }
        assertFailsWith<ShortcutException> {
            BlockParser.parse(listOf(ifStep("", "is empty"), step(ControlFlow.OTHERWISE), step(ControlFlow.OTHERWISE)))
        }
    }

    @Test
    fun `expand inserts block closers`() {
        var i = 0
        val types = ControlFlow.expand(ControlFlow.IF, { "id${i++}" }).map { it.type }
        assertEquals(listOf(ControlFlow.IF, ControlFlow.OTHERWISE, ControlFlow.END_IF), types)
    }
}
