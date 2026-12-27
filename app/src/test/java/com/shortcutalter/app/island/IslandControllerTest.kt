package com.shortcutalter.app.island

import android.app.Application
import android.app.KeyguardManager
import android.content.Intent
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import java.time.Duration
import kotlin.test.assertEquals

/** The island must come back by itself: after unlocking, and in the top layer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class, qualifiers = "ar-w411dp-h891dp-xhdpi")
class IslandControllerTest {
    class Listener : NotificationListenerService()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val keyguard get() = shadowOf(context.getSystemService(KeyguardManager::class.java))
    private val status get() = IslandController.status()

    @Before fun start() {
        ShadowSettings.setCanDrawOverlays(true)
        IslandStore.get(context).update { it.copy(enabled = true, showAlways = true, showOnLockScreen = false) }
        IslandController.start(Robolectric.setupService(Listener::class.java))
        idle()
    }

    @After fun stop() {
        IslandController.setTopLayer(null)
        IslandController.stop()
    }

    private fun idle(seconds: Long = 0) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

    private fun send(action: String) {
        context.sendBroadcast(Intent(action))
        idle()
    }

    private fun topLayer() {
        IslandController.setTopLayer(Robolectric.setupService(IslandTopLayerService::class.java))
        idle()
    }

    @Suppress("UNCHECKED_CAST", "PrivateApi")
    private fun window(type: Int): View {
        val global = Class.forName("android.view.WindowManagerGlobal")
        val views = global.getDeclaredField("mViews").apply { isAccessible = true }.get(global.getMethod("getInstance").invoke(null)) as List<View>
        return views.single { (it.layoutParams as WindowManager.LayoutParams).type == type }
    }

    private fun statusBar(view: View, visible: Boolean) {
        view.dispatchApplyWindowInsets(WindowInsets.Builder().setVisible(WindowInsets.Type.statusBars(), visible).build())
    }

    @Test fun `unlocking brings it back even while Android still reports the keyguard`() {
        topLayer()
        assertEquals(IslandController.Status.SHOWN, status)
        keyguard.setKeyguardLocked(true)
        send(Intent.ACTION_SCREEN_ON)
        assertEquals(IslandController.Status.HIDDEN, status)
        send(Intent.ACTION_USER_PRESENT)
        assertEquals(IslandController.Status.SHOWN, status)
    }

    @Test fun `an unlock nobody announced is noticed`() {
        topLayer()
        keyguard.setKeyguardLocked(true)
        send(Intent.ACTION_SCREEN_ON)
        keyguard.setKeyguardLocked(false)
        idle(2)
        assertEquals(IslandController.Status.SHOWN, status)
    }

    @Test fun `the ordinary layer leaves the lock screen to Android`() {
        keyguard.setKeyguardLocked(true)
        send(Intent.ACTION_SCREEN_ON)
        assertEquals(IslandController.Status.SHOWN, status)
    }

    @Test fun `the top layer hears full screen from its probe, not from its own window`() {
        topLayer()
        val island = window(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        statusBar(island, true)
        statusBar(island, false)
        assertEquals(IslandController.Status.SHOWN, status)
        val probe = window(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        statusBar(probe, true)
        statusBar(probe, false)
        assertEquals(IslandController.Status.HIDDEN, status)
        statusBar(probe, true)
        assertEquals(IslandController.Status.SHOWN, status)
    }

    @Test fun `switching the top layer off returns to the ordinary one`() {
        topLayer()
        IslandController.setTopLayer(null)
        idle()
        window(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        assertEquals(IslandController.Status.SHOWN, status)
    }

    @Test fun `the lock screen never shows what a notification says`() {
        IslandStore.get(context).update { it.copy(showOnLockScreen = true) }
        topLayer()
        val secret = context.getString(com.shortcutalter.app.R.string.island_sample_text)
        fun says(view: View): Boolean = (view as? android.widget.TextView)?.text?.contains(secret) == true ||
            (view as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).any { says(g.getChildAt(it)) } } == true
        val island = window(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        IslandController.showSample(context)
        idle(1)
        assertEquals(true, says(island), "unlocked: the open card has the text")
        keyguard.setKeyguardLocked(true)
        send(Intent.ACTION_SCREEN_ON)
        island.performClick()
        idle(1)
        assertEquals(false, says(island))
    }

    @Test fun `the assistant moves into the island only when the island can show it`() {
        val voice = IslandVoice("ريان", "...", heard = false, listening = true)
        assertEquals(true, IslandController.showVoice(voice) {})
        IslandController.endVoice()
        IslandStore.get(context).update { it.copy(voiceInIsland = false) }
        idle()
        assertEquals(false, IslandController.showVoice(voice) {})
        IslandStore.get(context).update { it.copy(voiceInIsland = true) }
        topLayer()
        keyguard.setKeyguardLocked(true)
        send(Intent.ACTION_SCREEN_ON)
        assertEquals(false, IslandController.showVoice(voice) {})
    }
}
