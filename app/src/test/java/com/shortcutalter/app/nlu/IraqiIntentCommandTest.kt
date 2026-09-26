package com.shortcutalter.app.nlu

import kotlin.test.Test
import kotlin.test.assertEquals

/** [IraqiIntentCommand.emergencyResultMessage] is pure (no Context dependency), so it runs
 * as a plain JVM unit test. [IraqiIntentCommand.tryHandle] itself needs a real [android.content.Context]
 * (loads the bundled asset via [IraqiIntentMatcher.load]) and has no dedicated test here. */
class IraqiIntentCommandTest {
    @Test
    fun `nothing configured tells the user to set it up first`() {
        val result = EmergencySosExecutor.Result(called = false, messagedCount = 0, locationIncluded = false, nothingConfigured = true)
        assertEquals(
            "لم يتم إعداد رقم طوارئ أو تفعيل تنبيه الجهات المفضلة بعد — افتح الإعدادات > الطوارئ لتهيئتها أولاً.",
            IraqiIntentCommand.emergencyResultMessage(result),
        )
    }

    @Test
    fun `call and message both succeeding are both reported`() {
        val result = EmergencySosExecutor.Result(called = true, messagedCount = 2, locationIncluded = true, nothingConfigured = false)
        assertEquals(
            "تم الاتصال بجهة الطوارئ، فُتحت رسالة طوارئ مع موقعك الحالي لِـ2 جهات — اضغط إرسال لتأكيدها.",
            IraqiIntentCommand.emergencyResultMessage(result),
        )
    }

    @Test
    fun `a single recipient uses singular wording`() {
        val result = EmergencySosExecutor.Result(called = false, messagedCount = 1, locationIncluded = false, nothingConfigured = false)
        assertEquals(
            "فُتحت رسالة طوارئ لِـ1 جهة — اضغط إرسال لتأكيدها.",
            IraqiIntentCommand.emergencyResultMessage(result),
        )
    }

    @Test
    fun `configured but everything failed (permissions denied) surfaces a clear error`() {
        val result = EmergencySosExecutor.Result(called = false, messagedCount = 0, locationIncluded = false, nothingConfigured = false)
        assertEquals(
            "تعذّر تنفيذ إجراءات الطوارئ — تحقّق من أذونات الاتصال والرسائل والموقع بالإعدادات.",
            IraqiIntentCommand.emergencyResultMessage(result),
        )
    }
}
