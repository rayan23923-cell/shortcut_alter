package com.shortcutalter.app.ui.editor

import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Exercises the undo/redo stack without touching viewModelScope (only [EditorViewModel.save]
 * does), so this runs as a plain JVM unit test — no Android runtime/Robolectric needed.
 */
class EditorViewModelTest {
    private class FakeRepository : ShortcutRepository {
        override val shortcuts = MutableStateFlow<List<Shortcut>>(emptyList())
        override suspend fun save(shortcut: Shortcut) = Unit
        override suspend fun delete(id: String) = Unit
        override fun get(id: String): Shortcut? = null
        override suspend fun replaceAll(shortcuts: List<Shortcut>) = Unit
    }

    private fun newViewModel(): EditorViewModel {
        val blank = Shortcut(id = "s1", name = "Test")
        return EditorViewModel(FakeRepository(), ActionRegistry(emptyList()), ShortcutRunner(ActionRegistry(emptyList())), "s1", blank)
    }

    @Test
    fun `undo reverts the last action-list edit, redo reapplies it`() {
        val vm = newViewModel()
        assertFalse(vm.canUndo)

        vm.addAction("text.text")
        assertEquals(1, vm.shortcut.actions.size)
        assertTrue(vm.canUndo)
        assertFalse(vm.canRedo)

        vm.addAction("text.text")
        assertEquals(2, vm.shortcut.actions.size)

        vm.undo()
        assertEquals(1, vm.shortcut.actions.size)
        assertTrue(vm.canRedo)

        vm.undo()
        assertEquals(0, vm.shortcut.actions.size)
        assertFalse(vm.canUndo)

        vm.redo()
        assertEquals(1, vm.shortcut.actions.size)
        vm.redo()
        assertEquals(2, vm.shortcut.actions.size)
        assertFalse(vm.canRedo)
    }

    @Test
    fun `a new edit after undoing clears the redo stack`() {
        val vm = newViewModel()
        vm.addAction("text.text")
        vm.addAction("text.text")
        vm.undo()
        assertTrue(vm.canRedo)

        vm.addAction("text.text") // a fresh edit, not a redo
        assertFalse(vm.canRedo)
        assertEquals(2, vm.shortcut.actions.size)
    }

    @Test
    fun `renaming never touches the undo stack`() {
        val vm = newViewModel()
        vm.rename("New Name")
        assertFalse(vm.canUndo)
        assertEquals("New Name", vm.shortcut.name)
    }

    @Test
    fun `undo and redo on an empty stack are safe no-ops`() {
        val vm = newViewModel()
        vm.undo()
        vm.redo()
        assertEquals(0, vm.shortcut.actions.size)
    }
}
