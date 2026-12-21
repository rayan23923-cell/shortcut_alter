package com.shortcutalter.app.brain

import com.shortcutalter.app.brain.Conversation.Reply
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConversationTest {
    @Test
    fun `yes and no answers`() {
        for (s in listOf("اي", "إي دزها", "تمام", "اي نعم", "أكيد", "يلا سويها")) assertEquals(Reply.Confirm, Conversation.read(s), s)
        for (s in listOf("لا", "لا لا", "الغي", "كنسل", "تراجع", "لا خلاص", "بطلها", "لا ما اريد")) assertEquals(Reply.Cancel, Conversation.read(s), s)
    }

    @Test
    fun `a correction replaces the request`() {
        val r = Conversation.read("لا قصدي اطفي الفلاش")
        assertTrue(r is Reply.Replace && r.text.contains("الفلاش") && !r.text.contains("قصدي"), "$r")
        val r2 = Conversation.read("لا، شغل البلوتوث")
        assertTrue(r2 is Reply.Replace && r2.text.contains("البلوتوث"), "$r2")
        val r3 = Conversation.read("مو هاي افتح واتساب")
        assertTrue(r3 is Reply.Replace && r3.text.contains("واتساب"), "$r3")
    }

    @Test
    fun `a new command is not a reply`() {
        assertTrue(Conversation.read("افتح الكاميرا") is Reply.Other)
        assertTrue(Conversation.read("شغل الفلاش") is Reply.Other)
    }

    @Test
    fun `undo pairs and confirmation`() {
        val on = Proposal(Target.Intent("SET_FLASHLIGHT_ON", "", ""), 0.9, Source.INTENT_ENGINE)
        assertEquals("SET_FLASHLIGHT_OFF", (Conversation.undoOf(on)?.target as Target.Intent).id)
        assertNull(Conversation.undoOf(Proposal(Target.Intent("OPEN_APP", "", "x"), 0.9, Source.INTENT_ENGINE)))
        assertTrue(Conversation.needsConfirmation(Proposal(Target.Smart("call", "احمد"), 0.95, Source.SMART)))
        assertTrue(!Conversation.needsConfirmation(on))
    }
}
