package com.shortcutalter.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.ui.nav.GlassNavBar
import com.shortcutalter.app.ui.nav.GlassNavItem
import com.shortcutalter.app.ui.theme.TabHeader
import com.shortcutalter.app.ui.theme.TabPage
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import com.shortcutalter.app.automation.AutomationStore
import com.shortcutalter.app.automation.AutomationTemplates
import com.shortcutalter.app.ui.automation.AutomationsScreen
import com.shortcutalter.app.ui.library.LibraryViewModel
import com.shortcutalter.app.ui.onboarding.Interest
import com.shortcutalter.app.ui.onboarding.InterestsPage
import com.shortcutalter.app.ui.onboarding.ReadyPage
import com.shortcutalter.app.ui.onboarding.SetupPage
import com.shortcutalter.app.ui.onboarding.TopRow
import com.shortcutalter.app.ui.onboarding.WelcomePage
import com.shortcutalter.app.ui.onboarding.itemsFor
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.ui.theme.UiSizes
import androidx.compose.ui.unit.dp
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Pictures of the welcome flow and the Automations screen for design review (build/widget-shots).
 * Never fails the build: it only produces pictures. Compose under Robolectric takes minutes
 * per screen, so it only runs when asked: WAMID_SHOTS=1 ./gradlew :app:testDebugUnitTest. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ar-w411dp-h891dp-night-xhdpi")
class OnboardingScreenshotTest {
    class Screen : com.shortcutalter.app.ui.theme.ScaledActivity()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    @Before fun onlyWhenAsked() = Assume.assumeTrue(System.getenv("WAMID_SHOTS") != null)

    private fun shot(name: String, heightDp: Int = 891, mode: AppThemeMode = AppThemeMode.MIDNIGHT, content: @Composable () -> Unit) {
        runCatching {
            val activity = Robolectric.buildActivity(Screen::class.java).setup().get()
            activity.setContent {
                ShortcutAlterTheme(mode) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    ) { content() }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            val d = context.resources.displayMetrics.density
            val root: View = activity.window.decorView
            val w = (411 * d).toInt()
            val h = (heightDp * d).toInt()
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            val dir = File("build/widget-shots").apply { mkdirs() }
            File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.onFailure { println("$name skipped: $it"); it.printStackTrace() }
    }

    @Test fun onboarding() {
        val items = (itemsFor(Interest.PRAYER) + itemsFor(Interest.MUSIC))
        shot("ob-1-welcome.png") { Column { TopRow(0, {}, {}); WelcomePage {} } }
        shot("ob-2-interests.png") { Column { TopRow(1, {}, {}); InterestsPage(listOf("PRAYER", "MUSIC"), {}, {}) } }
        shot("ob-3-setup.png") { Column { TopRow(2, {}, {}); SetupPage(items, listOf("widget:HIJRI"), {}, {}) } }
        shot("ob-4-ready.png") { Column { TopRow(3, {}, {}); ReadyPage(items.filterNot { it.id == "widget:HIJRI" }) {} } }
    }

    @Test fun sizes() {
        val registry = com.shortcutalter.core.engine.ActionRegistry(com.shortcutalter.core.actions.CoreActions.all)
        listOf("normal" to UiSizes.Normal, "smallest" to UiSizes.Smallest, "large" to UiSizes.Large).forEach { (name, sizes) ->
            com.shortcutalter.app.ui.theme.UiScale.set(context, sizes)
            shot("size-settings-$name.png") { Column(Modifier.padding(16.dp)) { com.shortcutalter.app.ui.settings.SizeGroup() } }
            shot("size-list-$name.png") {
                com.shortcutalter.app.ui.picker.ActionPickerScreen(registry, registry.catalog.take(2).map { it.type }, {}, {})
            }
        }
    }

    @Test fun island() {
        com.shortcutalter.app.island.IslandStore.get(context).update { it.copy(enabled = true) }
        shot("island-page.png", heightDp = 2900) { com.shortcutalter.app.ui.settings.IslandSettingsScreen({}, { true }, {}) }
    }

    @Test fun automations() {
        val store = AutomationStore.get(context)
        listOf("prayer_silent", "headphones_play", "night_vibrate").forEach { id ->
            store.add(AutomationTemplates.byId(id)!!.toRule(context))
        }
        store.rules.value.last().let { store.setEnabled(it.id, false) }
        shot("auto-screen.png") { AutomationsScreen({}) { Header("الاختصارات", listOf("اختصاراتي", "جاهزة", "تلقائية"), 2) } }
    }

    @Test fun shortcuts() {
        val registry = com.shortcutalter.core.engine.ActionRegistry(com.shortcutalter.core.actions.CoreActions.all)
        val catalog = kotlinx.coroutines.runBlocking { com.shortcutalter.app.ui.store.StoreCatalogLoader.load(context) }
        val samples = catalog.items.filter { it.steps.size >= 3 }.take(5).mapIndexed { i, item ->
            item.toShortcut(true, if (i < 3) null else "العمل", 0L) { java.util.UUID.randomUUID().toString() }.copy(enabled = i != 1)
        }
        shot("sc-library.png") {
            com.shortcutalter.app.ui.library.GroupedShortcutList(samples, false, samples, {}, { _, _ -> }, {}, {}) {
                androidx.compose.material3.Text("  ⋮  ")
            }
        }
        shot("sc-picker.png") {
            com.shortcutalter.app.ui.picker.ActionPickerScreen(registry, registry.catalog.take(2).map { it.type }, {}, {})
        }
    }

    @Test fun shortcutEditor() {
        val registry = com.shortcutalter.core.engine.ActionRegistry(com.shortcutalter.core.actions.CoreActions.all)
        val repository = com.shortcutalter.app.data.FileShortcutRepository(File(context.filesDir, "s.json"), kotlinx.coroutines.MainScope())
        val catalog = kotlinx.coroutines.runBlocking { com.shortcutalter.app.ui.store.StoreCatalogLoader.load(context) }
        val target = catalog.items.filter { item -> item.steps.size in 4..7 }.first().toShortcut(true, null, 0L) { java.util.UUID.randomUUID().toString() }
        val editor = com.shortcutalter.app.ui.editor.EditorViewModel.Factory(
            repository, registry, com.shortcutalter.core.engine.ShortcutRunner(registry), target.id, target, {},
        ).create(com.shortcutalter.app.ui.editor.EditorViewModel::class.java)
        shot("sc-editor.png") { com.shortcutalter.app.ui.editor.EditorScreen(editor, {}, {}) }
    }

    @Composable private fun Header(title: String, pages: List<String>, selected: Int) =
        TabHeader(title, pages.map { TabPage(it, it) }, pages.getOrNull(selected))

    /** A tab with the bottom bar under it, as the app shows it. */
    @Composable private fun InTab(tab: Int, content: @Composable () -> Unit) = Column {
        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { content() }
        GlassNavBar(
            listOf(
                GlassNavItem("0", Icons.Default.Home, "الرئيسية"),
                GlassNavItem("1", Icons.Default.Bolt, "الاختصارات"),
                GlassNavItem("2", Icons.Default.Palette, "التصميم"),
                GlassNavItem("3", Icons.Default.Settings, "الإعدادات"),
            ),
            "$tab", {},
        )
    }

    /** The four tabs of the calm redesign, dark and light. */
    @Test fun tabs() {
        val registry = com.shortcutalter.core.engine.ActionRegistry(com.shortcutalter.core.actions.CoreActions.all)
        val repository = com.shortcutalter.app.data.FileShortcutRepository(File(context.filesDir, "tabs.json"), kotlinx.coroutines.MainScope())
        val catalog = kotlinx.coroutines.runBlocking { com.shortcutalter.app.ui.store.StoreCatalogLoader.load(context) }
        val samples = catalog.items.distinctBy { it.category }.take(8).map { it.toShortcut(true, null, 0L) { java.util.UUID.randomUUID().toString() } }
        listOf("dark" to AppThemeMode.MIDNIGHT, "light" to AppThemeMode.PAPER).forEach { (name, mode) ->
            shot("tab-home-$name.png", mode = mode) { InTab(0) { com.shortcutalter.app.ui.home.HomeContent(samples, {}, {}, {}, {}) } }
            shot("tab-library-$name.png", mode = mode) {
                InTab(1) {
                    Column {
                        Header("الاختصارات", listOf("اختصاراتي", "جاهزة", "تلقائية"), 0)
                        com.shortcutalter.app.ui.library.GroupedShortcutList(samples, false, samples, {}, { _, _ -> }, {}, {}) { androidx.compose.material3.Text(" ⋮  ") }
                    }
                }
            }
            shot("tab-store-$name.png", mode = mode) {
                InTab(1) { com.shortcutalter.app.ui.store.StoreScreen(repository, registry, {}) { Header("الاختصارات", listOf("اختصاراتي", "جاهزة", "تلقائية"), 1) } }
            }
            shot("tab-themes-$name.png", mode = mode) {
                InTab(2) { com.shortcutalter.app.themes.ThemesScreen { Header("التصميم", listOf("الودجت", "الخلفيات", "القفل", "الثيمات"), 3) } }
            }
            shot("tab-settings-$name.png", mode = mode) { InTab(3) { com.shortcutalter.app.ui.settings.SettingsHome("داكن هادئ", {}, {}, {}) } }
        }
        com.shortcutalter.app.ui.theme.UiScale.set(context, UiSizes.Smallest)
        shot("tab-settings-smallest.png") { InTab(3) { com.shortcutalter.app.ui.settings.SettingsHome("داكن هادئ", {}, {}, {}) } }
        com.shortcutalter.app.ui.theme.UiScale.set(context, UiSizes.Large)
        shot("tab-settings-large.png") { InTab(3) { com.shortcutalter.app.ui.settings.SettingsHome("داكن هادئ", {}, {}, {}) } }
    }
}
