package com.shortcutalter.app.island

import com.shortcutalter.app.island.IslandLogic.NoteFacts
import com.shortcutalter.app.island.IslandLogic.NoteUse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IslandLogicTest {
    private val on = IslandConfig(enabled = true, orb = false)

    @Test fun `settings survive saving, and a broken file means defaults`() {
        val c = on.copy(position = IslandPosition.RIGHT, menuContacts = listOf(IslandContact("علي", "0770")), hiddenApps = setOf("a.b"))
        assertEquals(c, IslandStore.decode(IslandStore.encode(c)))
        assertEquals(IslandConfig(), IslandStore.decode("{not json"))
        assertEquals(IslandConfig(), IslandStore.decode(null))
        assertEquals(IslandPosition.CENTER, IslandStore.decode("""{"position":"GONE","old":1}""").position)
    }

    @Test fun `every default control exists`() {
        assertTrue(IslandConfig().menuControls.all { IslandControl.byName(it) != null })
        assertNull(IslandControl.byName("NOPE"))
    }

    @Test fun `when it shows`() {
        assertFalse(IslandLogic.visible(IslandConfig(), hasContent = true, landscape = false, fullScreen = false))
        assertTrue(IslandLogic.visible(on, hasContent = true, landscape = false, fullScreen = false))
        assertFalse(IslandLogic.visible(on, hasContent = false, landscape = false, fullScreen = false))
        assertTrue(IslandLogic.visible(on.copy(showAlways = true), hasContent = false, landscape = false, fullScreen = false))
        assertTrue(IslandLogic.visible(on.copy(orb = true), hasContent = false, landscape = false, fullScreen = false))
        assertFalse(IslandLogic.visible(on.copy(orb = true, showOnLockScreen = true), hasContent = false, landscape = false, fullScreen = false, locked = true))
        assertFalse(IslandLogic.visible(on, hasContent = true, landscape = true, fullScreen = false))
        assertTrue(IslandLogic.visible(on.copy(hideInLandscape = false), hasContent = true, landscape = true, fullScreen = false))
        assertFalse(IslandLogic.visible(on, hasContent = true, landscape = false, fullScreen = true))
        assertTrue(IslandLogic.visible(on.copy(showInFullScreen = true), hasContent = true, landscape = false, fullScreen = true))
    }

    @Test fun `the lock screen is opt-in`() {
        assertFalse(IslandLogic.visible(on, hasContent = true, landscape = false, fullScreen = false, locked = true))
        assertTrue(IslandLogic.visible(on.copy(showOnLockScreen = true), hasContent = true, landscape = false, fullScreen = false, locked = true))
    }

    @Test fun `the open button sits below the status bar, and only when needed`() {
        assertEquals(40, IslandLogic.openButtonTop(on, statusBarDp = 24, topLayer = false)) // capsule ends at 38
        assertEquals(50, IslandLogic.openButtonTop(on, statusBarDp = 48, topLayer = false))
        assertNull(IslandLogic.openButtonTop(on, statusBarDp = 24, topLayer = true))
        assertNull(IslandLogic.openButtonTop(on.copy(topMargin = 20), statusBarDp = 24, topLayer = false))
        assertNull(IslandLogic.openButtonTop(on.copy(openButton = false), statusBarDp = 24, topLayer = false))
    }

    @Test fun `stays on the screen on every side`() {
        val w = IslandLogic.compactWidthDp(on)
        assertEquals((400 - w) / 2, IslandLogic.compactLeftDp(on, 400))
        assertEquals(12, IslandLogic.compactLeftDp(on.copy(position = IslandPosition.LEFT), 400))
        assertEquals(400 - w - 12, IslandLogic.compactLeftDp(on.copy(position = IslandPosition.RIGHT), 400))
        assertEquals(0, IslandLogic.compactLeftDp(on.copy(position = IslandPosition.RIGHT, sideMargin = 120), 150))
    }

    @Test fun `fits a centre hole, a corner hole and a double camera`() {
        val centre = IslandLogic.fitToCutout(on, 190, 0, 216, 34, 406)
        assertEquals(IslandPosition.CENTER, centre.position)
        assertEquals(1, centre.cameras)
        assertTrue(centre.topMargin + centre.height >= 34)

        val left = IslandLogic.fitToCutout(on, 80, 0, 106, 34, 406)
        assertEquals(IslandPosition.LEFT, left.position)
        // The gap in the middle of the island lands on the camera.
        assertEquals(93, IslandLogic.compactLeftDp(left, 406) + IslandLogic.compactWidthDp(left) / 2)

        assertEquals(2, IslandLogic.fitToCutout(on, 180, 0, 230, 34, 406).cameras)
    }

    @Test fun `what counts as a notification`() {
        assertEquals(NoteUse.NOTE, IslandLogic.classify(NoteFacts(), true))
        assertEquals(NoteUse.IGNORE, IslandLogic.classify(NoteFacts(silent = true), true))
        assertEquals(NoteUse.IGNORE, IslandLogic.classify(NoteFacts(ongoing = true), true))
        assertEquals(NoteUse.IGNORE, IslandLogic.classify(NoteFacts(groupSummary = true), true))
        assertEquals(NoteUse.TIMER, IslandLogic.classify(NoteFacts(ongoing = true, chronometer = true, silent = true), true))
        assertEquals(NoteUse.CALL, IslandLogic.classify(NoteFacts(call = true, ongoing = true, chronometer = true), true))
        assertEquals(NoteUse.IGNORE, IslandLogic.classify(NoteFacts(call = true), false))
        assertEquals(NoteUse.IGNORE, IslandLogic.classify(NoteFacts(call = true, hiddenApp = true), true))
    }

    @Test fun `finds the answer and decline buttons`() {
        assertEquals(IslandLogic.CallButtons(1, 0), IslandLogic.callButtons(listOf("Decline", "Answer")))
        assertEquals(IslandLogic.CallButtons(0, 1), IslandLogic.callButtons(listOf("رد", "رفض")))
        assertEquals(IslandLogic.CallButtons(null, 0), IslandLogic.callButtons(listOf("إنهاء المكالمة", "مكبر الصوت")))
        assertEquals(IslandLogic.CallButtons(null, 1), IslandLogic.callButtons(listOf("Speaker", "Hang up")))
        assertEquals(IslandLogic.CallButtons(1, 0), IslandLogic.callButtons(listOf("Ablehnen", "Annehmen")))
        assertEquals(IslandLogic.CallButtons(null, null), IslandLogic.callButtons(emptyList()))
    }

    @Test fun clock() {
        assertEquals("3:07", IslandLogic.clock(187_000))
        assertEquals("1:02:09", IslandLogic.clock(3_729_000))
        assertEquals("0:00", IslandLogic.clock(-5))
    }
}
