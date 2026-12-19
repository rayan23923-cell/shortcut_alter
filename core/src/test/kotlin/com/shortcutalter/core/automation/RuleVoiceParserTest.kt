package com.shortcutalter.core.automation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RuleVoiceParserTest {
    private val apps = mapOf("يوتيوب" to "com.google.android.youtube", "سبوتيفاي" to "com.spotify.music")
    private val parser = RuleVoiceParser { name ->
        apps.entries.firstOrNull { RuleVoiceParser.normalize(it.key) in name }?.let { AutoAction.OpenApp(it.value, it.key) }
    }

    @Test fun `headphones in resumes music`() {
        val d = parser.parse("إذا شبكت السماعة كمّل الموسيقى")
        assertEquals(AutoTrigger.HeadphonesIn, d.trigger)
        assertEquals(AutoAction.ResumeMusic, d.action)
    }

    @Test fun `headphones out pauses music`() {
        val d = parser.parse("لمن أشيل السماعات وقف الأغاني")
        assertEquals(AutoTrigger.HeadphonesOut, d.trigger)
        assertEquals(AutoAction.PauseMusic, d.action)
    }

    @Test fun `prayer silent with duration`() {
        val d = parser.parse("خلي الموبايل صامت وقت الصلاة ٢٠ دقيقة")
        assertEquals(AutoTrigger.PrayerTime(null), d.trigger)
        assertEquals(AutoAction.Ringer(RingerMode.SILENT, 20), d.action)
    }

    @Test fun `specific prayer reminder`() {
        val d = parser.parse("ذكرني بأذكار الصباح وقت الفجر")
        assertEquals(AutoTrigger.PrayerTime("FAJR"), d.trigger)
        assertEquals(AutoAction.Remind("اذكار الصباح"), d.action)
    }

    @Test fun `time at night vibrate`() {
        val d = parser.parse("الساعة 11 بالليل خلي الموبايل هزاز")
        assertEquals(AutoTrigger.TimeOfDay(23, 0), d.trigger)
        assertEquals(AutoAction.Ringer(RingerMode.VIBRATE, null), d.action)
    }

    @Test fun `word hour in the morning`() {
        val d = parser.parse("الساعة سبعة الصبح افتح يوتيوب")
        assertEquals(AutoTrigger.TimeOfDay(7, 0), d.trigger)
        assertEquals(AutoAction.OpenApp("com.google.android.youtube", "يوتيوب"), d.action)
    }

    @Test fun `asr hour is a time not a prayer`() {
        assertEquals(AutoTrigger.TimeOfDay(16, 30), parser.parse("الساعة 4:30 العصر ذكرني بالرياضة").trigger)
    }

    @Test fun `charger with app`() {
        val d = parser.parse("اذا شبكت الشاحن افتح سبوتيفاي")
        assertEquals(AutoTrigger.ChargerIn, d.trigger)
        assertEquals(AutoAction.OpenApp("com.spotify.music", "سبوتيفاي"), d.action)
    }

    @Test fun `reminder words are not a charger trigger`() {
        val d = parser.parse("اذا قلت البطارية ذكرني اشحن الموبايل")
        assertEquals(AutoTrigger.BatteryLow, d.trigger)
        assertEquals(AutoAction.Remind("اشحن الموبايل"), d.action)
    }

    @Test fun `unplugged charger`() {
        assertEquals(AutoTrigger.ChargerOut, parser.parse("لمن افصل الشاحن ذكرني اخذ الموبايل").trigger)
    }

    @Test fun `english sentence`() {
        val d = parser.parse("When headphones connect, play music")
        assertEquals(AutoTrigger.HeadphonesIn, d.trigger)
        assertEquals(AutoAction.ResumeMusic, d.action)
    }

    @Test fun `half heard sentence keeps what it found`() {
        val d = parser.parse("وقت المغرب")
        assertEquals(AutoTrigger.PrayerTime("MAGHRIB"), d.trigger)
        assertNull(d.action)
        assertTrue(!d.isComplete)
    }

    @Test fun `codec round trip`() {
        val rules = listOf(
            AutomationRule("a", AutoTrigger.PrayerTime(null), AutoAction.Ringer(RingerMode.SILENT, 20), templateId = "prayer_silent"),
            AutomationRule("b", AutoTrigger.TimeOfDay(23, 0), AutoAction.Remind("نام"), enabled = false),
            AutomationRule("c", AutoTrigger.HeadphonesIn, AutoAction.OpenApp("x.y", "X")),
        )
        assertEquals(rules, AutomationCodec.decode(AutomationCodec.encode(rules)))
        assertEquals(emptyList(), AutomationCodec.decode("not json"))
    }

    @Test fun `matching any prayer`() {
        assertTrue(AutoTrigger.PrayerTime(null).matches(AutoTrigger.PrayerTime("ASR")))
        assertTrue(!AutoTrigger.PrayerTime("FAJR").matches(AutoTrigger.PrayerTime("ASR")))
    }
}
