package com.shortcutalter.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.google.mlkit.common.MlKit
import com.shortcutalter.app.FakeAndroidKeyStore
import com.shortcutalter.app.MainActivity
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.glass.WidgetStudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
 * Opens the real app and walks through every tab, every page of a tab and every settings
 * page by tapping what a person would tap, so a page that crashes on opening, or an option
 * that can no longer be reached, fails here. With WAMID_SHOTS=1 each stop is also saved as
 * a picture (build/widget-shots/nav-*.png).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = NavigationSmokeTest.App::class, qualifiers = "en-w411dp-h891dp-night-xhdpi")
class NavigationSmokeTest {
    /** The real app; ML Kit's own start-up provider doesn't run under Robolectric. */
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

    /** Lets a tap's animations finish. Compose only places its content when the window is drawn, so it is. */
    private fun settle() = repeat(12) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(60))
        picture()
    }

    private fun picture(): Bitmap {
        val root = activity.window.decorView
        return Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
    }

    private fun roots(view: View): List<RootForTest> =
        (if (view is RootForTest) listOf(view) else emptyList()) +
            ((view as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { roots(g.getChildAt(it)) } } ?: emptyList())

    /** Everything on screen; a tab that is only kept alive in the background isn't placed. */
    private fun nodes(): List<SemanticsNode> = roots(activity.window.decorView).flatMap { below(it.semanticsOwner.unmergedRootSemanticsNode) }

    private fun below(n: SemanticsNode): List<SemanticsNode> =
        if (n.layoutInfo.isPlaced) listOf(n) + n.children.flatMap(::below) else emptyList()

    private fun texts(n: SemanticsNode): List<String> = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun shows(text: String) = nodes().any { text in texts(it) }

    private fun tap(text: String) {
        val hits = nodes().filter { n -> n.config.getOrNull(SemanticsActions.OnClick) != null && below(n).any { text in texts(it) } }
        assertTrue("nothing to tap called \"$text\"; on screen: ${nodes().flatMap(::texts).take(60)}", hits.isNotEmpty())
        hits.last().config[SemanticsActions.OnClick].action!!.invoke()
        settle()
    }

    /** The Studio's sample widgets, as a fingerprint of their pixels. */
    private fun stage(): Int = picture().let { p ->
        (p.height / 7 until p.height / 3 step 9).sumOf { y -> (p.width / 5 until p.width * 4 / 5 step 9).sumOf { x -> p.getPixel(x, y) * 31 + x } }
    }

    private fun stop(name: String, vararg expected: String) {
        expected.forEach { assertTrue("$name doesn't show \"$it\"; it shows ${nodes().flatMap(::texts).take(60)}", shows(it)) }
        if (System.getenv("WAMID_SHOTS") == null) return
        File("build/widget-shots").apply { mkdirs() }.resolve("nav-$name.png").outputStream().use { picture().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `every tab and settings page opens`() {
        (RuntimeEnvironment.getApplication() as ShortcutAlterApp).container.onboardingStore.completed = true
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        settle()
        stop("speak", "What should I do?", "Try saying")
        assertTrue("the tab bar stays out of the talk screen", !shows("Studio"))
        tap("Type instead"); stop("speak-type", "Write what you want")
        tap("Everything else in Wamid")
        stop("home", "Tools", "Qibla")

        tap("Mine")
        stop("mine", "New shortcut")
        tap("Ready-made"); stop("ready", "All")
        tap("Automatic"); stop("automatic", "When a notification arrives")

        tap("Widgets"); stop("widgets", "Search widgets", "Favourites", "29", "2×2")
        tap("Add to favourites")
        tap("Favourites"); stop("widgets-favourites", "Remove from favourites", "1")
        tap("Digital Clock"); assertTrue("each word shows its own kind", !shows("29")); stop("widgets-digits", "33")
        tap("Studio"); stop("studio", "Glass style", "Accent colour")
        val before = stage()
        tap("Paper")
        assertEquals("one tap restyles every widget", 94, WidgetStudio.look(activity).style.opacity)
        repeat(20) { if (stage() == before) { Thread.sleep(100); settle() } }
        assertNotEquals("the widgets on the page are redrawn too", before, stage())
        stop("studio-paper")
        tap("Themes"); stop("themes")
        tap("Wallpapers"); stop("wallpapers")
        tap("Lock"); stop("lock")

        tap("Settings")
        stop("settings", "Text and element size", "Smallest", "Small", "Normal", "Large")
        tap("Fine control: text, icons, buttons"); stop("size", "Apply"); tap("Back")
        tap("Look & font"); stop("look", "More colours", "More fonts")
        tap("More colours"); stop("look-more"); tap("Back")
        tap("Voice & assistant"); stop("voice", "Advanced options", "Gemini")
        tap("Advanced options"); stop("voice-more"); tap("Back")
        tap("Emergency"); stop("emergency"); tap("Back")
        tap("AI"); stop("ai"); tap("Back")
        tap("Permissions"); stop("permissions"); tap("Back")
        tap("Wamid Island"); stop("island", "Advanced options"); tap("Back")
        stop("settings-again", "Text and element size")
        tap("Shortcuts"); tap("Home"); tap("Press and Talk"); stop("speak-again", "Try saying")
    }

    /** The owner's own setting: Arabic (Iraq), and the text a step larger than usual. */
    @Test @Config(qualifiers = "ar-rIQ-ldrtl-w411dp-h891dp-night-xhdpi")
    fun `the tabs open in Arabic with large text`() {
        RuntimeEnvironment.setFontScale(1.15f)
        (RuntimeEnvironment.getApplication() as ShortcutAlterApp).container.onboardingStore.completed = true
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        fun word(id: Int) = activity.getString(id)
        settle(); stop("ar-speak", word(R.string.speak_prompt))
        tap(word(R.string.speak_open_rest)); stop("ar-home", word(R.string.home_tools), word(R.string.home_no_shortcuts))
        tap(word(R.string.page_mine)); stop("ar-mine", word(R.string.lib_new_shortcut))
        tap(word(R.string.page_ready)); stop("ar-ready")
        tap(word(R.string.page_automatic)); stop("ar-automatic")
        tap(word(R.string.page_widgets)); stop("ar-widgets", word(R.string.gallery_favorites))
        tap(word(R.string.nav_studio)); stop("ar-studio")
        tap(word(R.string.page_wallpapers)); stop("ar-wall"); tap(word(R.string.page_lock)); stop("ar-lock")
        tap(word(R.string.settings_title)); stop("ar-settings")
        tap(word(R.string.settings_page_look)); stop("ar-look")
    }
}
