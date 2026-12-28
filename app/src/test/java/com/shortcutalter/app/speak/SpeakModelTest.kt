package com.shortcutalter.app.speak

import android.content.Context
import android.os.Looper
import com.google.mlkit.common.MlKit
import com.shortcutalter.app.FakeAndroidKeyStore
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.automation.AutomationStore
import com.shortcutalter.app.brain.Proposal
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.automation.AutomationRule
import com.shortcutalter.core.automation.RingerMode
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Whole conversations with the talk screen: the real understanding, with only the mic, the
 * voice, Gemini and running things replaced. Sentences are written as Google writes them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SpeakModelTest.App::class, qualifiers = "ar")
class SpeakModelTest {
    class App : ShortcutAlterApp() {
        override fun attachBaseContext(base: Context) {
            super.attachBaseContext(base)
            runCatching { MlKit.initialize(base) }
        }
    }

    companion object {
        @JvmStatic @BeforeClass fun keyStore() = FakeAndroidKeyStore.install()
    }

    private class Phone(private val real: AndroidSpeakPhone) : SpeakPhone by real {
        val sentences = ArrayDeque<String>()
        val library = mutableListOf<Shortcut>()
        val rules = mutableListOf<AutomationRule>()
        val ran = mutableListOf<Proposal>()
        val tried = mutableListOf<Shortcut>()
        val asked = mutableListOf<String>()
        var gemini: Made = Made.NoKey
        var listens = 0

        override fun shortcuts() = library
        override suspend fun listen(onWords: (String) -> Unit, onLevel: (Float) -> Unit): Heard {
            listens++
            return Heard(listOfNotNull(sentences.removeFirstOrNull()), problem = "silence")
        }
        override suspend fun say(text: String) = Unit
        override suspend fun design(request: String): Made { asked += request; return gemini }
        override suspend fun change(shortcut: Shortcut, change: String): Made { asked += change; return gemini }
        override suspend fun run(text: String, p: Proposal): String { ran += p; return "تم" }
        override fun tryOut(shortcut: Shortcut) { tried += shortcut }
        override suspend fun save(shortcut: Shortcut) { library.removeAll { it.id == shortcut.id }; library += shortcut }
        override suspend fun delete(shortcut: Shortcut) { library.removeAll { it.id == shortcut.id } }
        override fun addRule(rule: AutomationRule) { rules += rule }
    }

    private lateinit var phone: Phone
    private lateinit var model: SpeakModel

    @Before fun setUp() {
        phone = Phone(AndroidSpeakPhone(RuntimeEnvironment.getApplication() as ShortcutAlterApp))
        model = SpeakModel(phone)
    }

    private fun settle() {
        val until = System.currentTimeMillis() + 20_000
        do {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        } while (model.mic != Mic.OFF && System.currentTimeMillis() < until)
        assertEquals(Mic.OFF, model.mic)
    }

    private fun say(vararg s: String) { phone.sentences += s; model.press(); settle() }
    private fun write(s: String) { model.write(s); settle() }
    private fun types() = model.draft?.shortcut?.actions?.map { it.type }
    private fun have(name: String) = Shortcut(id = name, name = name, actions = listOf(ActionStep("1", "device.torch"), ActionStep("2", "device.vibrate"))).also { phone.library += it }

    @Test fun `make a shortcut by voice and save it by voice`() {
        say("سويلي اختصار يشغل الفلاش ويرفع الصوت", "سميه وقت الدراسة", "احفظه")
        val s = phone.library.single()
        assertEquals("وقت الدراسة", s.name)
        assertEquals(listOf("device.torch", "device.adjust_volume"), s.actions.map { it.type })
        assertNull(model.draft)
        assertTrue(phone.rules.isEmpty())
    }

    @Test fun `nothing is saved before the user says so`() {
        say("سويلي اختصار يشغل الفلاش")
        assertEquals(listOf("device.torch"), types())
        assertTrue(phone.library.isEmpty())
        assertEquals("one more listen, then silence ends it", 2, phone.listens)
        say("لا")
        assertNull(model.draft)
        assertTrue(phone.library.isEmpty())
    }

    @Test fun `the draft is read back in plain Arabic`() {
        say("لمن أشبك الشاحن شغل الفلاش وارفع الصوت")
        assertEquals("لمن تشبك الشاحن: يشغل الفلاش، يعلي الصوت. أحفظها؟", model.answer)
        say("لا")
        say("سويلي اختصار يطفي الواي فاي")
        assertEquals(listOf("device.wifi_panel"), types())
        assertTrue(model.answer, "بإيدك" in model.answer && model.answer.none { it in 'a'..'z' })
    }

    @Test fun `change the draft`() {
        say("سويلي اختصار يشغل الفلاش", "ويرفع الصوت")
        assertEquals(2, types()?.size)
        say("شيل الخطوة الاولى")
        assertEquals(listOf("device.adjust_volume"), types())
        say("شيل الخطوة الاولى")
        assertEquals("the only step stays", 1, types()?.size)
        say("جربه")
        assertEquals(1, phone.tried.size)
        assertNotNull(model.draft)
    }

    @Test fun `asks what it should do when only told to make one`() {
        say("سويلي اختصار", "يشغل الفلاش")
        assertEquals(listOf("device.torch"), types())
    }

    @Test fun `everyday automations from one sentence`() {
        val silent = AutoAction.Ringer(RingerMode.SILENT, null)
        val expected = listOf(
            Triple("لمن أشبك السماعة شغل الأغاني", AutoTrigger.HeadphonesIn, AutoAction.ResumeMusic),
            Triple("إذا شلت السماعة وقف الأغاني", AutoTrigger.HeadphonesOut, AutoAction.PauseMusic),
            Triple("خلي الموبايل صامت وقت الصلاة 20 دقيقة", AutoTrigger.PrayerTime(null), AutoAction.Ringer(RingerMode.SILENT, 20)),
            Triple("كل يوم الساعة 11 بالليل خلي الموبايل صامت", AutoTrigger.TimeOfDay(23, 0), silent),
            Triple("كل يوم الساعة 7 ونص الصبح خلي الموبايل هزاز", AutoTrigger.TimeOfDay(7, 30), AutoAction.Ringer(RingerMode.VIBRATE, null)),
            Triple("لمن تخلص البطارية ذكرني أشحن الموبايل", AutoTrigger.BatteryLow, AutoAction.Remind("اشحن الموبايل")),
            Triple("كل يوم الساعة 9 الصبح ذكرني بالدوا", AutoTrigger.TimeOfDay(9, 0), AutoAction.Remind("الدوا")),
            Triple("ذكرني بأذكار الصباح وقت الفجر", AutoTrigger.PrayerTime("FAJR"), AutoAction.Remind("اذكار الصباح")),
        )
        for ((sentence, trigger, action) in expected) {
            phone.rules.clear()
            say(sentence, "اي")
            assertEquals(sentence, listOf(trigger to action), phone.rules.map { it.trigger to it.action })
        }
        for ((sentence, trigger, steps) in listOf(
            Triple("لمن أشبك الشاحن شغل الفلاش", AutoTrigger.ChargerIn, listOf("device.torch")),
            Triple("لمن افصل الشاحن شغل الفلاش وارفع الصوت", AutoTrigger.ChargerOut, listOf("device.torch", "device.adjust_volume")),
            Triple("سويلي اختصار كل يوم الساعة 7 الصبح يشغل الفلاش", AutoTrigger.TimeOfDay(7, 0), listOf("device.torch")),
        )) {
            phone.rules.clear(); phone.library.clear()
            say(sentence, "احفظ")
            val rule = phone.rules.single()
            assertEquals(sentence, trigger, rule.trigger)
            assertEquals(sentence, phone.library.single().id, (rule.action as AutoAction.RunShortcut).shortcutId)
            assertEquals(sentence, steps, phone.library.single().actions.map { it.type })
        }
    }

    @Test fun `no part of an automation is dropped quietly`() {
        say("لمن أشبك السماعة شغل الأغاني وارفع الصوت")
        val d = model.draft
        if (d != null) assertEquals(2, d.shortcut?.actions?.size) else assertNotNull(model.needsGemini)
    }

    @Test fun `move the time of an automation, or give a shortcut one`() {
        say("كل يوم الساعة 11 بالليل خلي الموبايل صامت", "خليها وقت المغرب")
        assertEquals(AutoTrigger.PrayerTime("MAGHRIB"), model.draft?.trigger)
        say("لا")
        say("سويلي اختصار يشغل الفلاش", "كل يوم الساعة 8 بالليل", "احفظ")
        assertEquals(AutoTrigger.TimeOfDay(20, 0), phone.rules.single().trigger)
    }

    @Test fun `a condition it doesn't know is said plainly`() {
        say("لمن اوصل البيت شغل الواي فاي")
        assertEquals(phone.text(com.shortcutalter.app.R.string.speak_unknown_when), model.answer)
        assertNull(model.draft)
        assertTrue(phone.ran.isEmpty())
    }

    @Test fun `edit and delete saved shortcuts`() {
        val old = have("روتين الصباح")
        say("عدل اختصار روتين الصباح", "شيل الخطوة الثانية", "احفظ")
        assertEquals(listOf("device.torch"), phone.library.single().actions.map { it.type })
        assertEquals(old.id, phone.library.single().id)
        say("امسح اختصار روتين الصباح", "لا")
        assertEquals(1, phone.library.size)
        say("امسح اختصار روتين الصباح", "اي")
        assertTrue(phone.library.isEmpty())
        say("عدل اختصار السيارة")
        assertNull(model.draft)
    }

    @Test fun `without a key it says it needs Gemini and keeps the draft`() {
        say("سويلي اختصار يترجم الرسالة للصيني")
        assertNotNull(model.needsGemini)
        assertNull(model.draft)
        say("سويلي اختصار يشغل الفلاش", "خليه يترجم الرسالة للصيني بدل الفلاش")
        assertEquals(listOf("device.torch"), types())
    }

    @Test fun `a Gemini design is reviewed, and a change keeps the shortcut's identity`() {
        val made = Shortcut("g", "السوك", actions = listOf(ActionStep("a", "device.vibrate")))
        phone.gemini = Made.Design(made, "هذا هو", listOf("magic.teleport"))
        say("سويلي اختصار يترجم الرسالة للصيني")
        assertTrue(model.draft!!.byGemini)
        assertTrue("what was left out is shown", "magic.teleport" in model.draft!!.note)
        say("لا")
        val old = have("النوم")
        say("عدل اختصار النوم خليه يهز بس", "احفظ")
        assertEquals(old.id, phone.library.single().id)
        assertEquals("السوك", phone.library.single().name)
    }

    @Test fun `ordinary commands just run, sensitive ones ask first`() {
        say("طفي الفلاش")
        assertEquals(1, phone.ran.size)
        assertNull(model.draft)
        say("اتصل باحمد")
        assertEquals("asked, not called", 1, phone.ran.size)
        assertTrue(model.question is Question.Run)
        say("اي")
        assertEquals(2, phone.ran.size)
    }

    @Test fun `typing answers without opening the mic`() {
        write("سويلي اختصار يشغل الفلاش")
        assertEquals(0, phone.listens)
        assertNotNull(model.draft)
    }

    @Test fun `another app can hand over a design but never a command`() {
        model.hand("اتصل باحمد"); settle()
        model.hand("طفي الفلاش"); settle()
        assertTrue(phone.ran.isEmpty())
        assertNull(model.question)
        model.hand("سويلي اختصار يشغل الفلاش"); settle()
        assertNotNull(model.draft)
        assertTrue(phone.library.isEmpty())
    }

    @Test fun `out of sight the mic never opens`() {
        model.visible = false
        say("سويلي اختصار يشغل الفلاش")
        assertEquals(0, phone.listens)
    }

    @Test fun `a saved automation reaches the real store`() {
        val real = AndroidSpeakPhone(RuntimeEnvironment.getApplication() as ShortcutAlterApp)
        real.addRule(AutomationRule("r", AutoTrigger.ChargerIn, AutoAction.ResumeMusic))
        assertTrue(AutomationStore.get(RuntimeEnvironment.getApplication()).rules.value.any { it.id == "r" })
    }
}
