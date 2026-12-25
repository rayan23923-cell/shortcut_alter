package com.shortcutalter.app.brain

import com.shortcutalter.core.model.ActionStep
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LockScreenPolicyTest {
    private fun intent(id: String, entity: String = "") = Proposal(Target.Intent(id, id, entity), 0.9, Source.INTENT_ENGINE)

    @Test
    fun `harmless switches run while locked`() {
        for (id in listOf("SET_FLASHLIGHT_ON", "SET_FLASHLIGHT_OFF", "TOGGLE_FLASHLIGHT", "SET_DND", "DISABLE_DND")) {
            assertTrue(LockScreenPolicy.allowedLocked(intent(id)), id)
        }
        assertTrue(LockScreenPolicy.allowedLocked(Proposal(Target.Smart("alarm", "7:00"), 0.95, Source.SMART)))
    }

    @Test
    fun `private or outgoing commands need the unlock`() {
        assertFalse(LockScreenPolicy.allowedLocked(Proposal(Target.Smart("call", "احمد"), 0.95, Source.SMART)))
        assertFalse(LockScreenPolicy.allowedLocked(Proposal(Target.AppSearch("YOUTUBE", "x", false), 0.9, Source.APP_SEARCH)))
        for (id in listOf("SEND_SMS", "WHATSAPP_MESSAGE", "OPEN_GALLERY", "OPEN_CONTACTS", "OPEN_SETTINGS")) {
            assertFalse(LockScreenPolicy.allowedLocked(intent(id, "هلو")), id)
        }
        assertFalse(LockScreenPolicy.allowedLocked(Proposal(Target.Shortcut("s", "x"), 0.9, Source.SHORTCUT_EXACT)))
    }

    @Test
    fun `a saved shortcut runs locked only if every step is harmless`() {
        val torch = listOf(ActionStep("1", "device.torch", mapOf("on" to "On")))
        val mixed = torch + ActionStep("2", "communication.call", emptyMap())
        val p = Proposal(Target.Shortcut("s", "x"), 0.9, Source.SHORTCUT_EXACT)
        assertTrue(LockScreenPolicy.allowedLocked(p) { torch })
        assertFalse(LockScreenPolicy.allowedLocked(p) { mixed })
        assertFalse(LockScreenPolicy.stepsAllowed(emptyList()))
    }
}
