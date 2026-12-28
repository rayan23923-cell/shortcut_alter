package com.shortcutalter.app.gemini

import android.content.Context
import android.content.Intent
import com.google.mlkit.common.MlKit
import com.shortcutalter.app.FakeAndroidKeyStore
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.glass.GlassWidgetConfigActivity
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetStore
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = GeminiTest.App::class)
class GeminiTest {
    class App : ShortcutAlterApp() {
        override fun attachBaseContext(base: Context) {
            super.attachBaseContext(base)
            runCatching { MlKit.initialize(base) }
        }
    }

    companion object {
        @JvmStatic @BeforeClass fun keyStore() = FakeAndroidKeyStore.install()
    }

    private val app get() = RuntimeEnvironment.getApplication() as ShortcutAlterApp
    private val registry get() = app.container.actionRegistry
    private fun parse(reply: String) = GeminiDesign.parse(reply, registry::definition)

    @Test fun `reads a shortcut and a widget out of a chatty answer`() {
        val reply = """
            تمام، هذا التصميم {جاهز}:
            ```json
            {"wamid":1,"shortcuts":[{"name":"ضوء هادئ","icon":"flashlight_on","phrases":["شغل الضوء"],
              "steps":[{"type":"device.torch","params":{}},{"type":"device.set_volume","params":{"made_up":"1"}},{"type":"magic.fly"}]}],
             "widgets":[{"kind":"COUNTDOWN","layout":9,"finish":"night","title":"العيد","date":"2027-03-20","tap":"ضوء هادئ"}]}
            ```
        """.trimIndent()
        assertTrue(GeminiDesign.looksLikeDesign(reply))
        val r = parse(reply)
        val s = r.shortcuts.single()
        assertEquals(listOf("device.torch", "device.set_volume"), s.actions.map { it.type })
        assertTrue(s.actions[1].params.isEmpty())
        assertEquals("ic:flashlight_on", s.glyph)
        assertEquals(listOf("magic.fly"), r.skipped)
        val w = r.widgets.single()
        assertEquals(0, w.config.layout)
        assertEquals("العيد", w.config.countdownTitle)
        assertEquals("2027-03-20", java.time.LocalDate.ofEpochDay(w.config.countdownEpochDay!!).toString())
        assertEquals(s.id, GeminiDesign.resolve(w, listOf(s)) { null }.tapShortcutId)
    }

    @Test fun `curly quotes still parse, plain text is not a design, an open block is refused`() {
        assertEquals(1, parse("{“wamid”:1,“widgets”:[{“kind”:“CLOCK”}]}").widgets.size)
        assertFalse(GeminiDesign.looksLikeDesign("شلونك؟ {هلا}"))
        assertTrue(parse("شلونك؟ {هلا}").isEmpty)
        val open = parse("""{"wamid":1,"shortcuts":[{"name":"x","steps":[{"type":"control.repeat"},{"type":"device.torch"}]}]}""")
        assertTrue(open.shortcuts.isEmpty())
    }

    @Test fun `the lesson lists every action and every widget and its own example parses`() {
        val lesson = GeminiDesign.lesson(registry.catalog, listOf("بيتي"))
        println("LESSON_CHARS=${lesson.length} actions=${registry.catalog.size}")
        registry.catalog.forEach { assertTrue(it.type, "\n${it.type} (" in lesson) }
        GlassWidgetKind.entries.forEach { assertTrue(it.name, it.name in lesson) }
        val example = parse(lesson)
        assertEquals("device.torch", example.shortcuts.single().actions.single().type)
        assertEquals(GlassWidgetKind.CLOCK, example.widgets.single().kind)
    }

    @Test fun `a linked name shows up as an app and runs its shortcut, and Wamid itself still opens`() {
        val pm = app.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(app.packageName)
        fun labels() = pm.queryIntentActivities(launcher, 0).map { it.activityInfo.name }
        assertEquals(1, labels().size)

        val shortcut = Shortcut(id = "s1", name = "x", actions = listOf(ActionStep("a", "clipboard.missing")))
        runBlocking { app.container.repository.save(shortcut) }
        GeminiNames.link(app, GeminiName.HOME, "s1")
        assertEquals(2, labels().size)
        assertEquals("com.shortcutalter.app.MainActivity", pm.getLaunchIntentForPackage(app.packageName)!!.component!!.className)
        val alias = GeminiNames.component(app, GeminiName.HOME)
        assertEquals(GeminiName.HOME, GeminiNames.of(alias))
        assertEquals("com.shortcutalter.app.gemini.GeminiRunActivity", pm.getActivityInfo(alias, 0).targetActivity)

        GeminiNames.link(app, GeminiName.HOME, null)
        assertEquals(1, labels().size)
        assertNull(GeminiNames.shortcutId(app, GeminiName.HOME))
    }

    /** Drawn off screen; WAMID_SHOTS=1 saves build/widget-shots/gemini-*.png. */
    @Test @Config(qualifiers = "ar-w411dp-h1500dp-night-xhdpi")
    fun `the page and the review of a shared answer draw`() {
        val reply = """{"wamid":1,"shortcuts":[{"name":"وقت النوم","steps":[{"type":"device.torch"},{"type":"device.set_volume"}]}],"widgets":[{"kind":"NOTE","title":"تذكير","text":"اشرب مي"}]}"""
        listOf("page" to Intent(), "review" to GeminiActivity.reviewIntent(app, reply)).forEach { (name, intent) ->
            val root = Robolectric.buildActivity(GeminiActivity::class.java, intent).setup().get().window.decorView
            var picture: android.graphics.Bitmap? = null
            repeat(6) {
                shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60))
                picture = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888).also { root.draw(android.graphics.Canvas(it)) }
            }
            if (System.getenv("WAMID_SHOTS") != null) java.io.File("build/widget-shots").apply { mkdirs() }.resolve("gemini-$name.png")
                .outputStream().use { picture!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun `simple requests are designed without Gemini, others are refused whole`() {
        val matcher = com.shortcutalter.app.nlu.IraqiIntentMatcher.load(app)
        fun make(s: String) = LocalDesign.build(s, matcher, { registry.definition(it) != null })
        fun types(s: String) = make(s)?.shortcuts?.singleOrNull()?.actions?.map { it.type }
        assertEquals(listOf("device.torch"), types("سويلي اختصار يطفي الفلاش"))
        assertEquals("device.torch", types("سويلي اختصار يشغل الفلاش ويرفع الصوت")?.first())
        assertEquals(2, types("سويلي اختصار يشغل الفلاش ويرفع الصوت")?.size)
        assertNull(types("سويلي اختصار يشغل الفلاش ويترجم الرسالة للصيني"))
        assertNull(types("سويلي اختصار"))
        // The owner's sentences, as Google wrote them (2026-12-28).
        val three = make("سوي الاختصار يعلي الصوت يشغل الفلاش ينص الصوت")!!.shortcuts.single().actions
        assertEquals(listOf("device.adjust_volume", "device.torch", "device.adjust_volume"), three.map { it.type })
        assertEquals(listOf("Up", null, "Down"), three.map { it.params["direction"] })
        assertEquals("device.battery_level", types("سوي لي اختصار يعرف نسبه الشحن")?.first())
        assertEquals(GlassWidgetKind.PRAYER, make("سوي لي وجد لمواقيت الصلاه")?.widgets?.single()?.kind)
        assertEquals(GlassWidgetKind.SYSTEM, make("سوي لي وجهك يعرض نسبه الشحن")?.widgets?.single()?.kind)
        assertEquals("سوي لي ويدجت يعرض الشحن", com.shortcutalter.core.voice.DesignRequest.corrected("سوي لي وجهك يعرض الشحن"))
        assertEquals(GlassWidgetKind.WEATHER, make("سويلي ويدجت للطقس")?.widgets?.single()?.kind)
        assertEquals(GlassWidgetKind.PRAYER, make("ضيف ويدجت مواقيت الصلاة")?.widgets?.single()?.kind)
        assertNull(make("سويلي ويدجت للطقس بلون احمر"))
    }

    @Test fun `a request said to the assistant is designed straight away`() {
        val c = Robolectric.buildActivity(GeminiActivity::class.java, GeminiActivity.designIntent(app, "سويلي اختصار يطفي الفلاش")).setup()
        val root = c.get().window.decorView
        fun texts(v: android.view.View): String = when (v) {
            is androidx.compose.ui.node.RootForTest -> v.semanticsOwner.unmergedRootSemanticsNode.let(::all)
            is android.view.ViewGroup -> (0 until v.childCount).joinToString(" ") { texts(v.getChildAt(it)) }
            else -> ""
        }
        var shown = ""
        val until = System.currentTimeMillis() + 15_000
        while ("Save to my shortcuts" !in shown && System.currentTimeMillis() < until) {
            Thread.sleep(50)
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60))
            root.draw(android.graphics.Canvas(android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)))
            shown = texts(root)
        }
        assertTrue(shown, "Save to my shortcuts" in shown)
        assertTrue("nothing is saved before the review", app.container.repository.shortcuts.value.none { "فلاش" in it.name })
    }

    private fun all(n: androidx.compose.ui.semantics.SemanticsNode): String =
        n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }.orEmpty().joinToString(" ") { it.text } +
            " " + n.children.joinToString(" ", transform = ::all)

    @Test fun `every name has its launcher entry`() = GeminiName.entries.forEach {
        app.packageManager.getActivityInfo(GeminiNames.component(app, it), android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS)
    }

    @Test fun `opening an unlinked name leads to the Gemini page`() {
        val intent = Intent().setComponent(GeminiNames.component(app, GeminiName.CAR))
        val activity = Robolectric.buildActivity(GeminiRunActivity::class.java, intent).create().get()
        assertTrue(activity.isFinishing)
        assertEquals(GeminiActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
    }

    @Test fun `a designed widget reaches the customizer with its settings`() {
        val w = parse("""{"kind":"NOTE","text":"اشرب مي","finish":"sand"}""").widgets.single()
        val intent = GlassWidgetConfigActivity.draftIntent(app, w.kind, w.config)
        val id = intent.extras!!.getInt("glass_draft_id")
        assertTrue(id < 0)
        assertEquals("اشرب مي", GlassWidgetStore(app).get(id).text)
        Robolectric.buildActivity(GlassWidgetConfigActivity::class.java, intent).create().get().let { assertFalse(it.isFinishing) }
    }
}
