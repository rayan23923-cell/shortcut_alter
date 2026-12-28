package com.shortcutalter.app.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class AiAnswerTest {
    @Test
    fun cleanMakesSpeakableText() {
        assertEquals("عاصمة اليابان هي طوكيو.", AiAnswer.clean("**عاصمة اليابان** هي\n طوكيو."))
        assertEquals("خطوة اولى خطوة ثانية", AiAnswer.clean("# خطوة اولى\n- خطوة ثانية").replace("- ", ""))
    }
}
