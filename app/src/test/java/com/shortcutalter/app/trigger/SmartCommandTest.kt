package com.shortcutalter.app.trigger

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SmartCommandTest {
    @Test
    fun `call commands are recognized in Arabic and English`() {
        assertEquals("أحمد", SmartCommand.parseCallCommand("اتصل بأحمد"))
        assertEquals("أحمد", SmartCommand.parseCallCommand("اتصل على أحمد"))
        assertEquals("أحمد", SmartCommand.parseCallCommand("كلم أحمد"))
        assertEquals("Ahmed", SmartCommand.parseCallCommand("call Ahmed"))
        assertEquals("Ahmed", SmartCommand.parseCallCommand("phone Ahmed"))
    }

    @Test
    fun `a trailing tatweel after the attached ب is stripped from the name`() {
        assertEquals("أحمد", SmartCommand.parseCallCommand("اتصل بـأحمد"))
    }

    @Test
    fun `text with no call prefix is not a call command`() {
        assertNull(SmartCommand.parseCallCommand("شغل اختصار الطقس"))
        assertNull(SmartCommand.parseCallCommand("Weather"))
    }

    @Test
    fun `a math expression is extracted regardless of the surrounding verb`() {
        assertEquals("1+1", SmartCommand.extractMathExpression("اجمعلي 1+1"))
        assertEquals("2*3", SmartCommand.extractMathExpression("اضربلي 2*3"))
        assertEquals("10/2", SmartCommand.extractMathExpression("اقسملي 10/2"))
        assertEquals("5-2", SmartCommand.extractMathExpression("اطرحلي 5-2"))
        assertEquals("2 * 3", SmartCommand.extractMathExpression("what's 2 x 3"))
    }

    @Test
    fun `a bare number or code with no operator is never treated as math`() {
        assertNull(SmartCommand.extractMathExpression("شغل اختصار 12345678"))
        assertNull(SmartCommand.extractMathExpression("رقم الجهاز 12345678"))
    }

    @Test
    fun `text with no numbers at all is not a math command`() {
        assertNull(SmartCommand.extractMathExpression("Weather"))
    }
}
