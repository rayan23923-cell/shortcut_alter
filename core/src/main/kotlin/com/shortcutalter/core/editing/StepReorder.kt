package com.shortcutalter.core.editing

import com.shortcutalter.core.engine.BlockParser
import com.shortcutalter.core.engine.Node
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.model.ActionStep

/**
 * Moves a step or a whole nested block up/down among its siblings — the editor's
 * "reorder" support. [BlockParser]'s tree is used only to decide *which* adjacent
 * slice is the sibling to swap with; the actual mutation always swaps contiguous
 * ranges of the original flat list directly; a block moves as one atomic unit
 * (opener through its matching closer) and markers (Otherwise/End If/End Repeat)
 * are never reordered on their own — [canMove] is false for them, since they never
 * appear as a node's own step in the tree, only as structure around one.
 *
 * This lives in `:core` (not the editor UI) because it depends only on
 * [BlockParser]/[Node], the same way [BlockParser.indentLevels]/[BlockParser.blockRange]
 * do — it's editor-support logic, not engine logic, but it's exactly as
 * pure-Kotlin-testable as the rest of this package, so it belongs next to it rather
 * than duplicated or reinvented in `:app`.
 */
object StepReorder {
    fun canMove(steps: List<ActionStep>, index: Int): Boolean = siblingsOf(steps, index) != null

    fun moveUp(steps: List<ActionStep>, index: Int): List<ActionStep> = move(steps, index, up = true)

    fun moveDown(steps: List<ActionStep>, index: Int): List<ActionStep> = move(steps, index, up = false)

    private fun move(steps: List<ActionStep>, index: Int, up: Boolean): List<ActionStep> {
        val (siblings, position) = siblingsOf(steps, index) ?: return steps
        val otherPosition = if (up) position - 1 else position + 1
        if (otherPosition !in siblings.indices) return steps

        val currentRange = nodeRange(steps, siblings[position])
        val otherRange = nodeRange(steps, siblings[otherPosition])
        val currentChunk = steps.subList(currentRange.first, currentRange.last + 1).toList()
        val otherChunk = steps.subList(otherRange.first, otherRange.last + 1).toList()

        // Adjacent siblings are always contiguous in the flat list, so this span has no gap.
        val start = minOf(currentRange.first, otherRange.first)
        val end = maxOf(currentRange.last, otherRange.last)
        // Whichever chunk should end up earlier goes first: current, if it was after other (an "up" move
        // or an equivalent swap), otherwise other (a "down" move) — this one rule covers both directions.
        val newOrder = if (currentRange.first < otherRange.first) otherChunk + currentChunk else currentChunk + otherChunk

        val result = steps.toMutableList()
        result.subList(start, end + 1).clear()
        result.addAll(start, newOrder)
        return result
    }

    /** A node's full span in the flat list: just its own step for a leaf, opener..matching-closer for a block. */
    private fun nodeRange(steps: List<ActionStep>, node: Node): IntRange {
        val start = steps.indexOfFirst { it.id == node.step.id }
        return BlockParser.blockRange(steps, start)
    }

    /**
     * The sibling list containing the node whose own step is at [index], and that
     * node's position within it — or null if [index] isn't itself a node's own step
     * (it's a marker, or a position inside a block's interior that isn't the start
     * of one of its direct children), or if the list doesn't currently parse at all.
     */
    private fun siblingsOf(steps: List<ActionStep>, index: Int): Pair<List<Node>, Int>? {
        if (index !in steps.indices) return null
        val targetId = steps[index].id
        val root = try {
            BlockParser.parse(steps)
        } catch (_: ShortcutException) {
            return null
        }

        fun search(nodes: List<Node>): Pair<List<Node>, Int>? {
            nodes.forEachIndexed { i, node ->
                if (node.step.id == targetId) return nodes to i
                val nested = when (node) {
                    is Node.If -> search(node.then) ?: search(node.otherwise)
                    is Node.Repeat -> search(node.body)
                    is Node.Leaf -> null
                }
                if (nested != null) return nested
            }
            return null
        }

        return search(root)
    }
}
