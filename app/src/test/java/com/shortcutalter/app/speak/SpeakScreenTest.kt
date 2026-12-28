package com.shortcutalter.app.speak

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.google.mlkit.common.MlKit
import com.shortcutalter.app.FakeAndroidKeyStore
import com.shortcutalter.app.MainActivity
import com.shortcutalter.app.ShortcutAlterApp
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/**
 * The real app opening on the talk screen, in Arabic, with the owner's phone size. With
 * WAMID_SHOTS=1 each stop is saved as build/widget-shots/speak-*.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = SpeakScreenTest.App::class, qualifiers = "ar-w360dp-h820dp-night-xhdpi")
class SpeakScreenTest {
    class App : ShortcutAlterApp() {
        override fun attachBaseContext(base: Context) {
            super.attachBaseContext(base)
            runCatching { MlKit.initialize(base) }
        }
    }

    companion object {
        @JvmStatic @BeforeClass fun keyStore() = FakeAndroidKeyStore.install()
    }

    private lateinit var activity: MainActivity

    private fun open(intent: Intent) {
        (RuntimeEnvironment.getApplication() as ShortcutAlterApp).container.onboardingStore.completed = true
        activity = Robolectric.buildActivity(MainActivity::class.java, intent).setup().get()
    }

    private fun picture(): Bitmap {
        val root = activity.window.decorView
        return Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
    }

    private fun roots(view: View): List<RootForTest> =
        (if (view is RootForTest) listOf(view) else emptyList()) +
            ((view as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { roots(g.getChildAt(it)) } } ?: emptyList())

    private fun below(n: SemanticsNode): List<SemanticsNode> = if (n.layoutInfo.isPlaced) listOf(n) + n.children.flatMap(::below) else emptyList()

    private fun shown(): List<String> = roots(activity.window.decorView).flatMap { below(it.semanticsOwner.unmergedRootSemanticsNode) }
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { t -> t.text } }

    private fun waitFor(name: String, vararg texts: String) {
        val until = System.currentTimeMillis() + 20_000
        var tries = 0
        while (tries++ < 12 || System.currentTimeMillis() < until && !shown().containsAll(texts.toList())) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(60))
            picture()
        }
        assertTrue("$name should show ${texts.toList()}; it shows ${shown()}", shown().containsAll(texts.toList()))
        if (System.getenv("WAMID_SHOTS") == null) return
        File("build/widget-shots").apply { mkdirs() }.resolve("speak-$name.png").outputStream().use { picture().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `the app opens on the talk screen`() {
        open(Intent())
        waitFor("home", "شتريد أسوي لك؟", "جرّب تگول")
    }

    @Test fun `an automation said to the assistant is on the table, not saved`() {
        open(MainActivity.sayIntent(RuntimeEnvironment.getApplication(), "لمن أشبك الشاحن شغل الفلاش وارفع الصوت"))
        waitFor("automation", "بعده ما محفوظ", "احفظ", "جرّبه", "اتركه")
        assertTrue((RuntimeEnvironment.getApplication() as ShortcutAlterApp).container.repository.shortcuts.value.none { "الفلاش" in it.name })
    }

    @Test fun `what needs Gemini offers the way to it`() {
        open(MainActivity.sayIntent(RuntimeEnvironment.getApplication(), "سويلي اختصار يترجم الرسالة للصيني"))
        waitFor("needs-gemini", "ضيف مفتاح جيمني المجاني", "سويه بتطبيق جيمني")
    }
}
