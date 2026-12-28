package com.shortcutalter.core.automation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RuleRequestTest {
    private fun rule(s: String) = RuleRequest.read(s) as? RuleRequest.Rule ?: error("not a rule: $s -> ${RuleRequest.read(s)}")
    private fun offers(s: String, trigger: AutoTrigger, action: String) =
        assertTrue(RuleRequest.Half(trigger, action) in rule(s).halves, "$s -> ${rule(s)}")

    @Test fun `when first, then what`() {
        offers("لمن أشبك الشاحن شغل الفلاش", AutoTrigger.ChargerIn, "شغل الفلاش")
        offers("إذا شلت السماعة وقف الأغاني", AutoTrigger.HeadphonesOut, "وقف الاغاني")
        offers("لمن السماعة تنفصل وقف الاغاني", AutoTrigger.HeadphonesOut, "وقف الاغاني")
        offers("كل يوم الساعة 7 الصبح شغل الواي فاي", AutoTrigger.TimeOfDay(7, 0), "شغل الواي فاي")
        offers("كل يوم الساعة 11 ونص بالليل خلي الموبايل صامت", AutoTrigger.TimeOfDay(23, 30), "خلي الموبايل صامت")
        offers("وقت المغرب خلي الموبايل صامت", AutoTrigger.PrayerTime("MAGHRIB"), "خلي الموبايل صامت")
    }

    @Test fun `the first cut never leaves part of the condition in the action`() {
        assertEquals(AutoTrigger.TimeOfDay(23, 0), rule("كل يوم الساعة 11 بالليل خلي الموبايل صامت").halves.first().trigger)
        assertEquals(AutoTrigger.HeadphonesOut, rule("لمن السماعة تنفصل وقف الاغاني").halves.first().trigger)
        assertEquals(AutoTrigger.HeadphonesIn, rule("لمن اشبك السماعة افصل البلوتوث").halves.first().trigger)
    }

    @Test fun `what first, then when`() {
        offers("طفي الصوت كل يوم الساعة 11 بالليل", AutoTrigger.TimeOfDay(23, 0), "طفي الصوت")
        offers("خلي الموبايل صامت وقت الصلاة", AutoTrigger.PrayerTime(null), "خلي الموبايل صامت")
        offers("خلي الموبايل صامت وقت الصلاة 20 دقيقة", AutoTrigger.PrayerTime(null), "خلي الموبايل صامت 20 دقيقه")
        offers("طفي الصوت كل يوم الساعة 11 بالليل وشغل الفلاش", AutoTrigger.TimeOfDay(23, 0), "طفي الصوت وشغل الفلاش")
        offers("سويلي اختصار يشغل الفلاش لمن اشبك الشاحن", AutoTrigger.ChargerIn, "يشغل الفلاش")
    }

    @Test fun `ordinary commands are not automations`() {
        for (s in listOf("شغل الفلاش", "ذكرني الساعة 5 اتصل باحمد", "صحيني الساعة 7 الصبح", "طلع الملف من الشاحن", "افتح كل شي", "سويلي اختصار يطفي الصوت", "كم نسبة الشحن",
            "احذف كل الصور", "شغل كل الاغاني", "دز لاحمد اذا تجي كلمني", "ترجم لمن توصل البيت")) {
            assertNull(RuleRequest.read(s), s)
        }
    }

    @Test fun `a condition Wamid can't watch is said, not guessed`() {
        for (s in listOf(
            "لمن اوصل البيت شغل الواي فاي", "شغل الواي فاي لمن اوصل البيت", "كل جمعة الساعة 9 ذكرني بسورة الكهف", "اذا وصل الشحن 80 ذكرني",
            "لمن يكتمل الشحن ذكرني افصله", "كل ساعة ذكرني اشرب مي", "اذا صار بعد المغرب بنص ساعة طفي الصوت",
        )) assertEquals(RuleRequest.UnknownWhen, RuleRequest.read(s), s)
    }

    @Test fun `only a when`() {
        assertEquals(AutoTrigger.PrayerTime("MAGHRIB"), RuleRequest.onlyWhen("خليها وقت المغرب"))
        assertEquals(AutoTrigger.TimeOfDay(20, 15), RuleRequest.onlyWhen("لا خليها الساعة ثمانية وربع بالليل"))
        assertNull(RuleRequest.onlyWhen("بعد المغرب بنص ساعة"))
        assertNull(RuleRequest.onlyWhen("خليه هزاز"))
    }

    @Test fun `fractions of an hour`() {
        val p = RuleVoiceParser()
        assertEquals(AutoTrigger.TimeOfDay(7, 30), p.parse("الساعة ٧ ونص الصبح").trigger)
        assertEquals(AutoTrigger.TimeOfDay(7, 45), p.parse("الساعة ثمانية الا ربع الصبح").trigger)
        assertEquals(AutoTrigger.TimeOfDay(16, 30), p.parse("الساعة 4:30 العصر").trigger)
    }
}
