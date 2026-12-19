package com.shortcutalter.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import com.shortcutalter.app.automation.AutomationStore
import com.shortcutalter.app.automation.AutomationTemplates
import com.shortcutalter.app.ui.automation.AutomationsScreen
import com.shortcutalter.app.ui.onboarding.Interest
import com.shortcutalter.app.ui.onboarding.InterestsPage
import com.shortcutalter.app.ui.onboarding.ReadyPage
import com.shortcutalter.app.ui.onboarding.SetupPage
import com.shortcutalter.app.ui.onboarding.TopRow
import com.shortcutalter.app.ui.onboarding.WelcomePage
import com.shortcutalter.app.ui.onboarding.itemsFor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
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
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    @Before fun onlyWhenAsked() = Assume.assumeTrue(System.getenv("WAMID_SHOTS") != null)

    private fun shot(name: String, content: @Composable () -> Unit) {
        runCatching {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            activity.setContent {
                ShortcutAlterTheme {
                    // A still stand-in for the drifting aurora (an endless animation never lets the looper idle).
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(androidx.compose.ui.graphics.Color(0xFF0B0B1E), androidx.compose.ui.graphics.Color(0xFF241A4A), androidx.compose.ui.graphics.Color(0xFF0E2340)),
                            ),
                        ),
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalContentColor provides androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                        ) { content() }
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            val d = context.resources.displayMetrics.density
            val root: View = activity.window.decorView
            val w = (411 * d).toInt()
            val h = (891 * d).toInt()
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

    @Test fun automations() {
        val store = AutomationStore.get(context)
        listOf("prayer_silent", "headphones_play", "night_vibrate").forEach { id ->
            store.add(AutomationTemplates.byId(id)!!.toRule(context))
        }
        store.rules.value.last().let { store.setEnabled(it.id, false) }
        shot("auto-screen.png") { AutomationsScreen(onBack = {}) }
    }
}
