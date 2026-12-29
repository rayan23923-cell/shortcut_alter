package com.shortcutalter.app.island

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.RemoteViews
import com.shortcutalter.core.model.Shortcut

/**
 * Puts an [IslandView] over every app, in one of two window layers:
 *
 * - "Display over other apps" (always available): below the status bar, which keeps the
 *   touches that land on it, and hidden by the lock screen. So a small button under the
 *   closed island opens it, and the open card is fully touchable.
 * - [topLayer] ([IslandTopLayerService], test builds only): above the status bar, system
 *   pop-ups and the lock screen, so the island itself takes the tap.
 *
 * [context] must be that service for the top layer: its windows carry the service's token.
 */
class IslandOverlay(private val context: Context, private var config: IslandConfig, private val actions: Actions, val topLayer: Boolean = false) {
    /** What the buttons do; window handling stays here. */
    interface Actions {
        fun open(item: IslandItem)
        fun dismiss(item: IslandItem)
        fun action(item: IslandItem, action: IslandItem.Action, reply: String?)
        fun answer(item: IslandItem.Call)
        fun decline(item: IslandItem.Call)
        fun media(key: String)
        fun control(control: IslandControl): Boolean
        fun app(packageName: String)
        fun contact(contact: IslandContact)
        fun talk()
        fun type()
        fun stopTalking()
        fun shortcuts(): List<Shortcut>
        fun run(shortcut: Shortcut)
        fun widget(widget: IslandWidget, show: (RemoteViews) -> Unit)
    }

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val ordinaryWindows by lazy { context.applicationContext.getSystemService(WindowManager::class.java) }
    private var items: List<IslandItem> = emptyList()
    private var fullScreen = false
    private var sawStatusBar = false
    private var locked = false
    private var spanning = false
    private var contentHeight = 0
    var attached = false
        private set

    /** Top layer only: a speck in the ordinary layer that says when the status bar hides. */
    private var probe: View? = null

    private val host = object : IslandView.Host {
        override fun screenWidth() = displaySize().x
        override fun resize(spanning: Boolean, height: Int) {
            this@IslandOverlay.spanning = spanning
            contentHeight = height
            layout()
        }
        override fun open(item: IslandItem) = closing { actions.open(item) }
        override fun dismiss(item: IslandItem) = closing { actions.dismiss(item) }
        override fun action(item: IslandItem, action: IslandItem.Action, reply: String?) = closing { actions.action(item, action, reply) }
        override fun answer(item: IslandItem.Call) = closing { actions.answer(item) }
        override fun decline(item: IslandItem.Call) = closing { actions.decline(item) }
        override fun media(key: String) = actions.media(key)
        override fun control(control: IslandControl) = actions.control(control)
        override fun app(packageName: String) = actions.app(packageName)
        override fun contact(contact: IslandContact) = actions.contact(contact)
        override fun talk() = actions.talk()
        override fun type() = actions.type()
        override fun stopTalking() = actions.stopTalking()
        override fun shortcuts() = actions.shortcuts()
        override fun run(shortcut: Shortcut) = actions.run(shortcut)
        override fun widget(widget: IslandWidget, show: (RemoteViews) -> Unit) = actions.widget(widget, show)
        override fun typing(on: Boolean) {
            params.flags = if (on) params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv() else params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            update()
        }
    }

    // Before `view`: building it already asks the host for room.
    private val params = WindowManager.LayoutParams(
        1, 1, if (topLayer) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        @SuppressLint("RtlHardcoded")
        gravity = Gravity.TOP or Gravity.LEFT
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        title = "Wamid Island"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private val view = IslandView(context, config, host)

    init {
        // The top layer sits above the status bar, and Android tells such windows the bar is
        // hidden even when it isn't, so there a probe in the ordinary layer listens instead.
        if (!topLayer) watchStatusBar(view)
    }

    /** A video or game going full screen hides the status bar: windows below it are told. */
    private fun watchStatusBar(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.setOnApplyWindowInsetsListener { _, insets ->
                val bar = insets.isVisible(WindowInsets.Type.statusBars())
                // Only trust "hidden" from a phone that has also said "visible", so one that
                // never reports the bar to overlays can't keep the island hidden for good.
                if (bar) sawStatusBar = true
                setFullScreen(!bar && sawStatusBar)
                insets
            }
        } else {
            @Suppress("DEPRECATION")
            view.setOnSystemUiVisibilityChangeListener { flags -> setFullScreen(flags and View.SYSTEM_UI_FLAG_FULLSCREEN != 0) }
        }
    }

    val empty: Boolean get() = items.isEmpty() && !config.showAlways && !config.orb
    val open: Boolean get() = view.mode != IslandView.Mode.COMPACT

    /** The user is typing a reply, or touched the island within [ms]. */
    fun busy(ms: Long): Boolean = view.typing || SystemClock.uptimeMillis() - view.lastTouch < ms

    fun attach() {
        if (attached || !topLayer && !Settings.canDrawOverlays(context)) return
        view.setItems(items, animate = false)
        layout()
        attached = runCatching { windowManager.addView(view, params) }.isSuccess
        if (attached && topLayer && Settings.canDrawOverlays(context)) addProbe()
    }

    private fun addProbe() {
        val speck = View(context).also(::watchStatusBar)
        val place = WindowManager.LayoutParams().apply {
            copyFrom(params)
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            token = null
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            x = 0
            y = 0
            width = 1
            height = 1
            title = "Wamid Island probe"
        }
        // Not the accessibility service's window manager: that one adds its own token.
        if (runCatching { ordinaryWindows.addView(speck, place) }.isSuccess) probe = speck
    }

    fun detach() {
        if (!attached) return
        attached = false
        runCatching { windowManager.removeViewImmediate(view) }
        probe?.let { runCatching { ordinaryWindows.removeViewImmediate(it) } }
        probe = null
    }

    fun setConfig(new: IslandConfig) {
        config = new
        view.setConfig(new)
        layout()
    }

    fun setItems(new: List<IslandItem>) {
        items = new
        view.setItems(new, animate = attached && shown())
        layout()
    }

    fun expand() = view.expand()
    fun collapse() = view.collapse()
    fun refreshWidgets() = view.refreshWidgets()

    /** The assistant's card may take over: nothing (full screen, landscape, the lock) hides the island. */
    fun canTalk(): Boolean = attached && !locked && visible(hasContent = true)

    fun setVoice(voice: IslandVoice?) {
        view.setVoice(voice)
        layout()
    }
    fun glow(hold: Boolean) = view.glow(hold)
    fun stopGlow() = view.stopGlow()

    /** The screen turned or changed size. */
    fun onConfigurationChanged() {
        view.setConfig(config)
        layout()
    }

    fun setLocked(on: Boolean) {
        if (on == locked) return
        locked = on
        view.locked = on
        view.collapse()
        layout()
    }

    private fun setFullScreen(on: Boolean) {
        if (on == fullScreen) return
        fullScreen = on
        layout()
    }

    /** Once the assistant talks here its own screen is empty, so its card always stays visible. */
    fun shown() = view.mode == IslandView.Mode.VOICE || visible(items.isNotEmpty())

    private fun visible(hasContent: Boolean) = IslandLogic.visible(
        config, hasContent,
        landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
        fullScreen = fullScreen,
        locked = locked,
    )

    /** Fits the window to what is drawn. Hidden means an untouchable 1x1 window, not a
     * removed one, so it still hears when the status bar comes back. */
    private fun layout() {
        val shown = shown()
        view.alpha = if (shown) 1f else 0f
        val density = context.resources.displayMetrics.density
        val screen = displaySize().x
        val pad = view.pad
        params.y = (config.topMargin * density).toInt() - pad
        val button = IslandLogic.openButtonTop(config, (statusBarHeight() / density).toInt(), topLayer)
        view.openButtonOffset = button?.let { ((it - config.topMargin) * density).toInt() }
        val orb = IslandLogic.orbTop(config, (statusBarHeight() / density).toInt(), topLayer)
        view.orbOffset = orb?.let { ((it - config.topMargin) * density).toInt() }
        if (!shown) {
            params.width = 1
            params.height = 1
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            if (spanning) {
                params.x = 0
                params.width = screen
                params.height = contentHeight
            } else {
                params.x = (IslandLogic.compactLeftDp(config, (screen / density).toInt()) * density).toInt() - pad - view.roomLeft
                params.width = (IslandLogic.compactWidthDp(config) * density).toInt() + 2 * pad + view.roomLeft + view.roomRight
                fun under(top: Int?, size: Int) = top?.let { ((it + size) * density).toInt() + 1 - params.y } ?: 0
                val bottom = maxOf(under(button, IslandLogic.BUTTON_HEIGHT_DP), if (config.orb && !locked) under(orb, IslandLogic.ORB_DP) else 0)
                params.height = maxOf(contentHeight, bottom)
            }
        }
        update()
    }

    private fun update() {
        if (attached) runCatching { windowManager.updateViewLayout(view, params) }
    }

    private inline fun closing(block: () -> Unit) {
        view.collapse()
        block()
    }

    private fun displaySize(): Point {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = windowManager.maximumWindowMetrics.bounds
            if (b.width() > 0) return Point(b.width(), b.height())
        }
        @Suppress("DEPRECATION")
        return Point().also { windowManager.defaultDisplay.getRealSize(it) }
    }

    @SuppressLint("InternalInsetResource", "DiscouragedApi")
    private fun statusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else (24 * context.resources.displayMetrics.density).toInt()
    }
}
