package com.shortcutalter.app.island

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.shortcutalter.app.player.NowPlaying
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.app.widget.glass.WidgetDesigns
import com.shortcutalter.core.model.Shortcut
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings
import java.io.File
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Builds the real island view in every state, and its overlay window. Pictures go to build/widget-shots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ar-w411dp-h891dp-xhdpi")
class IslandRenderTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val config = IslandConfig(enabled = true, menuContacts = listOf(IslandContact("علي حسن", "0770"), IslandContact("سارة", "0780")))
    private val log = mutableListOf<String>()

    private fun samples(): List<IslandItem> {
        val pi = PendingIntent.getBroadcast(context, 0, Intent("x"), PendingIntent.FLAG_IMMUTABLE)
        val now = System.currentTimeMillis()
        return listOf(
            IslandItem.Call("c", "الهاتف", "أحمد كريم", null, pi, pi, null, now),
            IslandItem.Note("n", "الرسائل", "سارة", "وصلت، أنا قدام الباب. تعال بسرعة قبل ما يبدأ المطر!", null, now, null, listOf(IslandItem.Action("رد", pi), IslandItem.Action("تمت القراءة", pi)), true),
            IslandItem.Timer("t", "الساعة", "مؤقت الشاي", null, now + 187_000, true, null, listOf(IslandItem.Action("إيقاف", pi))),
            IslandItem.Media(NowPlaying.Info("فوق النخل", "ناظم الغزالي", true, 64_000, 212_000, null, false, "الموسيقى"), now, null),
            IslandItem.Charging(82),
        )
    }

    private fun host(context: Context) = object : IslandView.Host {
        override fun screenWidth() = context.resources.displayMetrics.widthPixels
        override fun resize(spanning: Boolean, height: Int) = Unit
        override fun open(item: IslandItem) { log += "open ${item.id}" }
        override fun dismiss(item: IslandItem) { log += "dismiss" }
        override fun action(item: IslandItem, action: IslandItem.Action, reply: String?) = Unit
        override fun answer(item: IslandItem.Call) { log += "answer" }
        override fun decline(item: IslandItem.Call) { log += "decline" }
        override fun media(key: String) { log += key }
        override fun control(control: IslandControl) = false
        override fun app(packageName: String) = Unit
        override fun contact(contact: IslandContact) = Unit
        override fun typing(on: Boolean) = Unit
        override fun talk() { log += "talk" }
        override fun type() { log += "type" }
        override fun stopTalking() { log += "stop" }
        override fun shortcuts() = listOf(Shortcut("s1", "وضع السيارة", "ic:bolt", 0xFF7B61FF), Shortcut("s2", "الدوام", "ic:work", 0xFF3E8E7E))
        override fun run(shortcut: Shortcut) { log += "run ${shortcut.id}" }
        override fun widget(widget: IslandWidget, show: (android.widget.RemoteViews) -> Unit) =
            show(GlassWidgetRenderer.render(context, GlassWidgetKind.valueOf(widget.kind), widget.id, WidgetDesigns.of(GlassWidgetKind.valueOf(widget.kind)).first().config(), embedded = true))
    }

    @Suppress("UNCHECKED_CAST", "PrivateApi")
    private fun windows(): List<View> {
        val type = Class.forName("android.view.WindowManagerGlobal")
        val global = type.getMethod("getInstance").invoke(null)
        return type.getDeclaredField("mViews").apply { isAccessible = true }.get(global) as List<View>
    }

    private fun View.lay(w: Int, h: Int) {
        measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        layout(0, 0, w, h)
    }

    private fun byDescription(root: View, text: String): View? {
        if (root.contentDescription?.toString() == text) return root
        return (root as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { byDescription(g.getChildAt(it), text) } }
    }

    @Test fun `draws every state and its buttons work`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val w = context.resources.displayMetrics.widthPixels
        val states = samples().flatMap { listOf(it to false, it to true) } + listOf(null to true)
        val rowH = 480
        val sheet = Bitmap.createBitmap(w * 2, rowH * ((states.size + 1) / 2), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { drawColor(0xFF6A7390.toInt()) }
        states.forEachIndexed { i, (item, open) ->
            val view = IslandView(activity, config, host(activity)).apply { alwaysSpanning = true }
            view.setItems(listOfNotNull(item), animate = false)
            view.lay(w, rowH)
            if (item == null) view.openMenu() else if (open) view.expand()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900))
            view.steadyGlow()
            if (!open) view.openButtonOffset = 80
            if (!open && i % 4 == 0) view.orbOffset = 80
            view.lay(w, rowH)
            assertEquals(if (item == null) IslandView.Mode.MENU else if (open) IslandView.Mode.EXPANDED else IslandView.Mode.COMPACT, view.mode)
            canvas.save()
            canvas.translate((i % 2 * w).toFloat(), (i / 2 * rowH + 20).toFloat())
            view.draw(canvas)
            canvas.restore()
            if (open && item is IslandItem.Call) {
                byDescription(view, "رد")!!.performClick()
                byDescription(view, "رفض")!!.performClick()
            }
            if (open && item is IslandItem.Note) byDescription(view, "إغلاق")!!.performClick()
        }
        assertEquals(listOf("answer", "decline", "dismiss"), log)
        val dir = File("build/widget-shots").apply { mkdirs() }
        File(dir, "island-states.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `the overlay window hugs the closed island and opens to full width`() {
        ShadowSettings.setCanDrawOverlays(true)
        val nothing = object : IslandOverlay.Actions {
            override fun open(item: IslandItem) = Unit
            override fun dismiss(item: IslandItem) = Unit
            override fun action(item: IslandItem, action: IslandItem.Action, reply: String?) = Unit
            override fun answer(item: IslandItem.Call) = Unit
            override fun decline(item: IslandItem.Call) = Unit
            override fun media(key: String) = Unit
            override fun control(control: IslandControl) = false
            override fun app(packageName: String) = Unit
            override fun contact(contact: IslandContact) = Unit
            override fun talk() { log += "talk" }
            override fun type() = Unit
            override fun stopTalking() = Unit
            override fun shortcuts() = emptyList<Shortcut>()
            override fun run(shortcut: Shortcut) = Unit
            override fun widget(widget: IslandWidget, show: (android.widget.RemoteViews) -> Unit) = Unit
        }
        val overlay = IslandOverlay(context, config.copy(orb = false), nothing)
        overlay.attach()
        val view = windows().single { it is IslandView }
        fun params() = view.layoutParams as WindowManager.LayoutParams
        assertEquals(1, params().width, "nothing live: an untouchable speck")
        assertTrue(params().flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)

        overlay.setItems(samples())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val screen = context.resources.displayMetrics.widthPixels
        val closed = params().width
        assertTrue(closed in 100 until screen, "closed width $closed")
        assertTrue(params().flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE == 0)

        val arrow = byDescription(view, "افتح الجزيرة")!!
        assertEquals(View.VISIBLE, arrow.visibility)
        assertTrue(params().y + params().height > 24 * 2, "the button must reach below the status bar")
        arrow.performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertEquals(screen, params().width)
        overlay.collapse()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertEquals(closed, params().width)

        // A full-screen game hides the status bar, then leaves.
        fun statusBar(visible: Boolean) {
            val bars = android.view.WindowInsets.Type.statusBars()
            view.dispatchApplyWindowInsets(android.view.WindowInsets.Builder().setVisible(bars, visible).build())
        }
        statusBar(true)
        statusBar(false)
        assertEquals(1, params().width)
        statusBar(true)
        assertEquals(closed, params().width)
        // Android hands the lock screen over: hidden unless the user asked for it there.
        overlay.setLocked(true)
        assertEquals(1, params().width)
        overlay.setConfig(config.copy(orb = false, showOnLockScreen = true))
        assertEquals(closed, params().width)
        overlay.detach()
        assertTrue(windows().none { it is IslandView })
    }

    private fun overlay(config: IslandConfig, topLayer: Boolean) = IslandOverlay(
        context, config,
        object : IslandOverlay.Actions {
            override fun open(item: IslandItem) = Unit
            override fun dismiss(item: IslandItem) = Unit
            override fun action(item: IslandItem, action: IslandItem.Action, reply: String?) = Unit
            override fun answer(item: IslandItem.Call) = Unit
            override fun decline(item: IslandItem.Call) = Unit
            override fun media(key: String) = Unit
            override fun control(control: IslandControl) = false
            override fun app(packageName: String) = Unit
            override fun contact(contact: IslandContact) = Unit
            override fun talk() { log += "talk" }
            override fun type() { log += "type" }
            override fun stopTalking() { log += "stop" }
            override fun shortcuts() = emptyList<Shortcut>()
            override fun run(shortcut: Shortcut) = Unit
            override fun widget(widget: IslandWidget, show: (android.widget.RemoteViews) -> Unit) = Unit
        },
        topLayer = topLayer,
    )

    @Test fun `the orb stays inside the window in every position and talks`() {
        ShadowSettings.setCanDrawOverlays(true)
        for (position in IslandPosition.entries) for (top in listOf(true, false)) for (arrow in listOf(true, false)) {
            log.clear()
            val overlay = overlay(config.copy(position = position, openButton = arrow), top)
            overlay.attach()
            val view = windows().single { it is IslandView }
            val params = view.layoutParams as WindowManager.LayoutParams
            view.lay(params.width, params.height)
            val orb = byDescription(view, context.getString(com.shortcutalter.app.R.string.island_ctl_assistant))!!
            val where = "$position top=$top arrow=$arrow"
            assertEquals(View.VISIBLE, orb.visibility, where)
            assertTrue(orb.left >= 0 && orb.right <= params.width && orb.bottom <= params.height, "$where: ${orb.left}..${orb.right} x ${orb.bottom} in ${params.width} x ${params.height}")
            if (!top) assertTrue(params.y + orb.top >= 24 * 2, "$where: below the status bar")
            orb.performClick()
            orb.performLongClick()
            assertEquals(listOf("talk", "type"), log, where)
            overlay.setLocked(true)
            assertEquals(1, params.width, "$where: hidden on the lock screen")
            overlay.detach()
        }
    }

    @Test fun `menu, widgets and the assistant's card`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val w = context.resources.displayMetrics.widthPixels
        val widgets = listOf(IslandWidget(-1001, "PRAYER"), IslandWidget(-1002, "TODO"), IslandWidget(-1003, "CLOCK"))
        val view = IslandView(activity, config.copy(menuWidgets = widgets), host(activity)).apply { alwaysSpanning = true }
        val h = 1300
        view.setItems(emptyList(), animate = false)
        val sheet = Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { drawColor(0xFF6A7390.toInt()) }
        fun shot(i: Int) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900))
            view.lay(w, h)
            canvas.save()
            canvas.translate((i % 2 * w).toFloat(), (i / 2 * h + 20).toFloat())
            view.draw(canvas)
            canvas.restore()
        }
        view.lay(w, h)
        view.openMenu()
        shot(0)
        byDescription(view, "وضع السيارة")!!.performClick()
        view.openWidgets()
        assertEquals(IslandView.Mode.WIDGETS, view.mode)
        shot(1)
        val said = IslandVoice("ريان", "ريان يسمعك…", heard = false, listening = true)
        view.setVoice(said)
        shot(2)
        view.collapse()
        view.setItems(samples())
        assertEquals(IslandView.Mode.VOICE, view.mode, "only the assistant closes its card")
        view.setVoice(
            said.copy(
                text = "اتصل بعلي", heard = true, meaning = "اتصال · علي حسن", sure = true, hint = "گول اي حتى أنفذ",
                replies = listOf(IslandVoice.Button("نفّذ") { log += "yes" }, IslandVoice.Button("إلغاء") { log += "no" }),
            ),
        )
        shot(3)
        fun byText(root: View, text: String): View? = root.takeIf { (it as? android.widget.TextView)?.text?.toString() == text }
            ?: (root as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { byText(g.getChildAt(it), text) } }
        byText(view, "نفّذ")!!.performClick()
        byDescription(view, "إغلاق")!!.performClick()
        view.setVoice(null)
        assertEquals(IslandView.Mode.COMPACT, view.mode)
        assertEquals(listOf("run s1", "yes", "stop"), log)
        File("build/widget-shots").mkdirs()
        File("build/widget-shots/island-menu.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
