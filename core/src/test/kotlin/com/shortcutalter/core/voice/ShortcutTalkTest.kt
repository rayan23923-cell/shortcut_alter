package com.shortcutalter.core.voice

import com.shortcutalter.core.voice.SavedShortcutRequest.Kind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ShortcutTalkTest {
    private val names = listOf("روتين الصباح", "وضع النوم", "النوم", "Work")
    private fun saved(s: String) = SavedShortcutRequest.parse(s, names)

    @Test fun `edit a saved shortcut`() {
        assertEquals(SavedShortcutRequest(Kind.EDIT, "روتين الصباح", "روتين الصباح", "خليه يطفي الواي فاي"), saved("عدل اختصار روتين الصباح خليه يطفي الواي فاي"))
        assertEquals("ضيف يشغل الفلاش", saved("ضيف على اختصار وضع النوم يشغل الفلاش")?.change)
        assertEquals("وضع النوم", saved("عدّل وضع النوم")?.name)
        assertEquals("النوم", saved("عدل اختصار نوم")?.name)
    }

    @Test fun `delete a saved shortcut`() {
        assertEquals(Kind.DELETE, saved("امسح اختصار وضع النوم")?.kind)
        assertNull(saved("امسح وضع النوم من الشاشة"))
        assertNull(saved("امسح الرسائل"))
    }

    @Test fun `an unknown name is reported, a new shortcut is not an edit`() {
        assertEquals(SavedShortcutRequest(Kind.EDIT, null, "السياره"), saved("عدل اختصار السيارة"))
        assertNull(saved("ضيف اختصار يشغل الفلاش"))
        assertNull(saved("سويلي اختصار يطفي الصوت"))
        assertNull(saved("زيد الصوت"))
    }

    @Test fun `changes to the draft`() {
        assertEquals(DraftChange.Save, DraftChange.parse("احفظه"))
        assertEquals(DraftChange.Save, DraftChange.parse("تمام احفظ الاختصار"))
        assertEquals(DraftChange.Try, DraftChange.parse("جربه هسه"))
        assertEquals(DraftChange.RemoveStep(1), DraftChange.parse("شيل الخطوة الثانية"))
        assertEquals(DraftChange.RemoveStep(2), DraftChange.parse("امسح خطوة رقم 3"))
        assertEquals(DraftChange.RemoveStep(-1), DraftChange.parse("احذف اخر خطوة"))
        assertEquals(DraftChange.Rename("وقت الدراسة"), DraftChange.parse("سميه وقت الدراسة"))
        assertEquals(DraftChange.Rename("السيارة"), DraftChange.parse("غير اسمه إلى السيارة"))
        assertEquals(DraftChange.Add("يشغل الفلاش"), DraftChange.parse("ضيف عليه يشغل الفلاش"))
        assertEquals(DraftChange.Add("يشغل البلوتوث"), DraftChange.parse("ويشغل البلوتوث"))
        assertEquals(DraftChange.Add("يرفع الصوت"), DraftChange.parse("وبعدين يرفع الصوت"))
        assertIs<DraftChange.Other>(DraftChange.parse("زيد الصوت"))
        assertIs<DraftChange.Other>(DraftChange.parse("خليه يطفي الواي فاي بدل الفلاش"))
    }
}
