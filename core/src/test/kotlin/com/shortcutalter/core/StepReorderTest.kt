package com.shortcutalter.core

import com.shortcutalter.core.editing.StepReorder
import com.shortcutalter.core.engine.ControlFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StepReorderTest {
    private fun typesOf(steps: List<com.shortcutalter.core.model.ActionStep>) = steps.map { it.type }
    private fun idsOf(steps: List<com.shortcutalter.core.model.ActionStep>) = steps.map { it.id }

    @Test
    fun `moves a top-level leaf up and down among its siblings`() {
        val a = step("text.text", "text" to "a")
        val b = step("text.text", "text" to "b")
        val c = step("text.text", "text" to "c")
        val steps = listOf(a, b, c)

        assertEquals(listOf(b.id, a.id, c.id), idsOf(StepReorder.moveUp(steps, 1)))
        assertEquals(listOf(a.id, c.id, b.id), idsOf(StepReorder.moveDown(steps, 1)))
        // No-ops at the ends.
        assertEquals(idsOf(steps), idsOf(StepReorder.moveUp(steps, 0)))
        assertEquals(idsOf(steps), idsOf(StepReorder.moveDown(steps, 2)))
    }

    @Test
    fun `moving a block opener carries the whole block as one unit`() {
        val before = step("text.text", "text" to "before")
        val ifBlock = ControlFlow.expand(ControlFlow.IF, idGen())
        val after = step("text.text", "text" to "after")
        val steps = listOf(before) + ifBlock + listOf(after)
        val ifIndex = 1

        val movedUp = StepReorder.moveUp(steps, ifIndex)
        assertEquals(listOf("control.if", "control.otherwise", "control.end_if", "text.text", "text.text"), typesOf(movedUp))
        assertEquals(before.id, movedUp[3].id) // "before" ended up right after the whole block, not spliced into it
        assertEquals(after.id, movedUp[4].id) // "after" is untouched — the move didn't reach past its own sibling

        val movedDown = StepReorder.moveDown(steps, ifIndex)
        assertEquals(listOf("text.text", "text.text", "control.if", "control.otherwise", "control.end_if"), typesOf(movedDown))
        assertEquals(after.id, movedDown[1].id)
    }

    @Test
    fun `markers can never move on their own`() {
        val ifBlock = ControlFlow.expand(ControlFlow.IF, idGen())
        val steps = listOf(step("text.text", "text" to "x")) + ifBlock

        assertFalse(StepReorder.canMove(steps, 2)) // Otherwise
        assertFalse(StepReorder.canMove(steps, 3)) // End If
        assertEquals(idsOf(steps), idsOf(StepReorder.moveUp(steps, 2)))
        assertEquals(idsOf(steps), idsOf(StepReorder.moveDown(steps, 3)))
    }

    @Test
    fun `reorders siblings nested inside a branch without leaking out of it`() {
        val gen = idGen()
        val steps = listOf(
            step(ControlFlow.IF, "left" to "1", "operator" to "equals", "right" to "1"),
            step("text.text", "text" to "then-1"),
            step("text.text", "text" to "then-2"),
            step(ControlFlow.OTHERWISE),
            step("text.text", "text" to "else-1"),
            step(ControlFlow.END_IF),
        )
        val thenFirst = steps[1]
        val thenSecond = steps[2]

        val result = StepReorder.moveDown(steps, 1) // swap then-1 and then-2
        assertEquals(
            listOf(steps[0].id, thenSecond.id, thenFirst.id, steps[3].id, steps[4].id, steps[5].id),
            idsOf(result),
        )
        // The branch boundary itself never moved.
        assertEquals(ControlFlow.OTHERWISE, result[3].type)

        // The last item in a branch can't swap past its closing marker.
        assertFalse(StepReorder.canMove(steps, 5)) // End If itself
        val stuck = StepReorder.moveDown(steps, 2) // then-2 is last in the "then" branch
        assertEquals(idsOf(steps), idsOf(stuck))
    }

    @Test
    fun `nested repeat block moves as a unit past a sibling leaf`() {
        val gen = idGen()
        val repeatBlock = ControlFlow.expand(ControlFlow.REPEAT, gen)
        val leaf = step("text.text", "text" to "after")
        val steps = repeatBlock + listOf(leaf)

        val result = StepReorder.moveDown(steps, 0)
        assertEquals(listOf(leaf.id, repeatBlock[0].id, repeatBlock[1].id), idsOf(result))
        assertTrue(StepReorder.canMove(result, 0))
    }

    @Test
    fun `unbalanced or unknown input is a safe no-op`() {
        val steps = listOf(step(ControlFlow.END_IF))
        assertFalse(StepReorder.canMove(steps, 0))
        assertEquals(idsOf(steps), idsOf(StepReorder.moveUp(steps, 0)))
        assertFalse(StepReorder.canMove(steps, 5)) // out of range
    }

    private fun idGen(): () -> String {
        var n = 0
        return { "gen${n++}" }
    }
}
