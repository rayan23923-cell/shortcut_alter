package com.shortcutalter.app.island

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.text.TextUtils
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RemoteViews
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import com.shortcutalter.app.R
import com.shortcutalter.app.player.MediaKeyReceiver
import com.shortcutalter.app.ui.glasswidgets.previewHeight
import com.shortcutalter.app.ui.icons.ShortcutIcons
import com.shortcutalter.app.ui.theme.AppFonts
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetStore
import com.shortcutalter.core.model.Shortcut
import kotlin.math.abs
import kotlin.math.sin

/**
 * The island itself: a black capsule around the camera that opens into a card. The same
 * view draws the real overlay ([IslandOverlay]) and the live preview on the settings page,
 * so the preview can't drift from what the user gets.
 *
 * Plain Views rather than Compose, like Wamid's other overlays: an overlay window has no
 * lifecycle owners to host Compose.
 */
@SuppressLint("ViewConstructor")
class IslandView(context: Context, private var config: IslandConfig, private val host: Host) : FrameLayout(context) {
    enum class Mode { COMPACT, EXPANDED, MENU, WIDGETS, VOICE }

    /** What the island needs from whoever shows it. */
    interface Host {
        /** Width the island lays itself out in, in px. */
        fun screenWidth(): Int
        /** The room the island needs: the whole width ([spanning]) or just the closed capsule. */
        fun resize(spanning: Boolean, height: Int)
        fun open(item: IslandItem)
        fun dismiss(item: IslandItem)
        fun action(item: IslandItem, action: IslandItem.Action, reply: String?)
        fun answer(item: IslandItem.Call)
        fun decline(item: IslandItem.Call)
        fun media(key: String)
        /** Returns true if the menu should close. */
        fun control(control: IslandControl): Boolean
        fun app(packageName: String)
        fun contact(contact: IslandContact)
        fun typing(on: Boolean)
        /** The assistant: talk to it, or type to it. */
        fun talk()
        fun type()
        /** The user closed the assistant's card. */
        fun stopTalking()
        /** The chosen shortcuts that still exist. */
        fun shortcuts(): List<Shortcut>
        fun run(shortcut: Shortcut)
        /** Draws [widget] off the main thread and hands it to [show] on it; never calls back if it can't. */
        fun widget(widget: IslandWidget, show: (RemoteViews) -> Unit)
    }

    var mode = Mode.COMPACT
        private set
    private var items: List<IslandItem> = emptyList()
    private var index = 0
    private val current get() = items.getOrNull(index)

    /** True while the view takes the whole width; false when its window hugs the capsule. */
    private var spanning = false
    /** The settings preview always spans its frame. */
    var alwaysSpanning = false

    private val pill = FrameLayout(context)

    /** Where the open button starts below the capsule's top edge, in px; null hides it. */
    var openButtonOffset: Int? = null
        set(value) {
            field = value
            placeButton()
        }

    /** Where the orb starts below the capsule's top edge, in px; null puts it beside the capsule. */
    var orbOffset: Int? = null
        set(value) {
            field = value
            placeOrb()
        }

    /** On the lock screen: no quick menu, which would open things without unlocking. */
    var locked = false
        set(value) {
            field = value
            placeOrb()
        }
    private val menuAllowed get() = config.menuEnabled && !locked
    private var left = 0
    private var pillWidth = 0
    private var pillHeight = 0
    private var morph: ValueAnimator? = null
    private var glowAlpha = 0f
    private var glowAnimator: ValueAnimator? = null
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glowRect = RectF()
    private val tickers = mutableListOf<() -> Unit>()
    private var replying: IslandItem.Action? = null
    val typing: Boolean get() = replying != null
    var lastTouch = 0L
        private set
    private val typeface: Typeface? = runCatching {
        AppFonts.all.firstOrNull { it.key == AppFonts.currentKey }?.res?.let { ResourcesCompat.getFont(context, it) }
    }.getOrNull()

    private var menuScroll: ScrollView? = null
    /** The finger moved the menu since it came down, so lifting it isn't a swipe to close. */
    private var scrolled = false
    private val widgetHolders = mutableListOf<Pair<IslandWidget, FrameLayout>>()

    private val openButton = ImageView(context).apply {
        setImageResource(R.drawable.sym_expand_more)
        setColorFilter(Color.WHITE)
        background = capsule(0xE6000000.toInt(), dp(IslandLogic.BUTTON_HEIGHT_DP))
        contentDescription = context.getString(R.string.island_open)
        visibility = View.GONE
    }

    private val orb = IslandOrb(context, icon = true).apply {
        contentDescription = context.getString(R.string.island_ctl_assistant)
        visibility = View.GONE
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            host.talk()
        }
        setOnLongClickListener {
            host.type()
            true
        }
    }

    /** The assistant's card keeps one orb, so redrawing the card doesn't restart it. */
    private val voiceOrb = IslandOrb(context, icon = false)
    private var voice: IslandVoice? = null

    private val orbBeside get() = config.orb && !locked && orbOffset == null
    private val orbSize get() = if (orbBeside) dp(config.height) else dp(IslandLogic.ORB_DP)
    /** Room the closed island's window needs beside the capsule for the orb, in px. */
    val roomLeft: Int get() = if (orbBeside && config.position == IslandPosition.RIGHT) orbSize + dp(IslandLogic.ORB_GAP_DP) else 0
    val roomRight: Int get() = if (orbBeside && config.position != IslandPosition.RIGHT) orbSize + dp(IslandLogic.ORB_GAP_DP) else 0

    /** Where the capsule starts inside this view. */
    private val originX get() = if (spanning) left else pad + roomLeft

    val pad: Int get() = dp(config.glowWidth * 3 + 2)

    private val tick = object : Runnable {
        override fun run() {
            tickers.forEach { it() }
            if (tickers.isNotEmpty()) postDelayed(this, 1000)
        }
    }

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (mode == Mode.COMPACT) return false
            val scroll = menuScroll
            when {
                abs(vy) > abs(vx) && vy < 0 && mode == Mode.VOICE -> host.stopTalking()
                // A long menu scrolls; only a menu that is at its end is swiped away.
                abs(vy) > abs(vx) && vy < 0 && scroll != null && (scroll.canScrollVertically(1) || scrolled) -> return false
                abs(vy) > abs(vx) && vy < 0 -> collapse()
                abs(vx) > abs(vy) && mode == Mode.EXPANDED && items.size > 1 -> {
                    val forward = (vx < 0) != (layoutDirection == LAYOUT_DIRECTION_RTL)
                    index = (index + if (forward) 1 else items.size - 1) % items.size
                    replying = null
                    show(Mode.EXPANDED, animate = true)
                }
            }
            return true
        }
    })

    init {
        setWillNotDraw(false)
        clipChildren = false
        layoutDirection = resources.configuration.layoutDirection
        pill.background = capsule(Color.BLACK, height = 0)
        pill.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius(view.height))
        }
        pill.clipToOutline = true
        addView(pill, LayoutParams(0, 0, Gravity.TOP or Gravity.LEFT))
        addView(openButton, LayoutParams(dp(BUTTON_WIDTH_DP), dp(IslandLogic.BUTTON_HEIGHT_DP), Gravity.TOP or Gravity.LEFT))
        addView(orb, LayoutParams(0, 0, Gravity.TOP or Gravity.LEFT))
        openButton.setOnClickListener { performClick() }
        openButton.setOnLongClickListener { performLongClick() }
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            when (mode) {
                Mode.COMPACT -> if (current != null) show(Mode.EXPANDED, true) else if (menuAllowed) show(Mode.MENU, true)
                Mode.EXPANDED -> current?.let { host.open(it) }
                Mode.MENU, Mode.WIDGETS, Mode.VOICE -> Unit
            }
        }
        setOnLongClickListener {
            if (mode == Mode.COMPACT && menuAllowed) {
                show(Mode.MENU, true)
                true
            } else {
                false
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_OUTSIDE) {
            collapse()
            return true
        }
        lastTouch = ev.eventTime
        if (ev.action == MotionEvent.ACTION_DOWN) scrolled = false
        gestures.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    // ---- State ---------------------------------------------------------------------------

    fun setConfig(new: IslandConfig) {
        config = new
        show(mode, animate = false)
    }

    /** New list of live things, most important first. Keeps the page the user is reading. */
    fun setItems(new: List<IslandItem>, animate: Boolean = true) {
        val reading = if (mode == Mode.EXPANDED) current?.id else null
        items = new
        index = new.indexOfFirst { it.id == reading }.coerceAtLeast(0)
        if (mode == Mode.MENU || mode == Mode.WIDGETS || mode == Mode.VOICE) return
        // Don't rebuild the card under the user's typing.
        if (replying != null && reading != null && new.any { it.id == reading }) return
        replying = null
        show(if (new.isEmpty()) Mode.COMPACT else mode, animate)
    }

    // While the assistant is listening its card stays: only the assistant itself closes it.

    fun expand() {
        if (mode != Mode.VOICE) show(Mode.EXPANDED, true)
    }

    fun collapse() {
        if (mode != Mode.COMPACT && mode != Mode.VOICE) show(Mode.COMPACT, true)
    }

    fun openMenu() {
        if (mode != Mode.VOICE) show(Mode.MENU, true)
    }

    fun openWidgets() {
        if (mode != Mode.VOICE) show(Mode.WIDGETS, true)
    }

    /** What the assistant is hearing or saying; null when it is done. */
    fun setVoice(new: IslandVoice?) {
        voice = new
        when {
            new != null -> show(Mode.VOICE, animate = mode != Mode.VOICE)
            mode == Mode.VOICE -> show(Mode.COMPACT, true)
        }
    }

    /** Something the widgets show changed (a new song): draw them again. */
    fun refreshWidgets() {
        if (mode == Mode.WIDGETS) widgetHolders.forEach { (widget, holder) -> fill(widget, holder) }
    }

    private fun show(target: Mode, animate: Boolean) {
        val wasTyping = replying != null
        if (target != Mode.EXPANDED) replying = null
        if (wasTyping && replying == null) host.typing(false)
        mode = when {
            target == Mode.EXPANDED && current == null -> Mode.COMPACT
            target == Mode.VOICE && voice == null -> Mode.COMPACT
            target == Mode.WIDGETS && config.menuWidgets.isEmpty() -> Mode.MENU
            else -> target
        }
        menuScroll = null
        widgetHolders.clear()
        tickers.clear()
        removeCallbacks(tick)

        val content = when (mode) {
            Mode.COMPACT -> compact()
            Mode.EXPANDED -> expanded(current!!)
            Mode.MENU -> menu()
            Mode.WIDGETS -> widgets()
            Mode.VOICE -> voiceCard(voice!!)
        }
        val open = mode != Mode.COMPACT
        val screen = host.screenWidth()
        val toWidth = if (open) minOf(screen - dp(16), dp(420)) else dp(IslandLogic.compactWidthDp(config))
        content.measure(
            MeasureSpec.makeMeasureSpec(toWidth, MeasureSpec.EXACTLY),
            if (open) MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED) else MeasureSpec.makeMeasureSpec(dp(config.height), MeasureSpec.EXACTLY),
        )
        val toHeight = content.measuredHeight
        val screenDp = (screen / resources.displayMetrics.density).toInt()
        val toLeft = if (open) (screen - toWidth) / 2 else dp(IslandLogic.compactLeftDp(config, screenDp))

        pill.removeAllViews()
        pill.addView(content, LayoutParams(toWidth, toHeight))
        contentDescription = describe()

        morph?.cancel()
        val fromWidth = pillWidth
        val fromHeight = pillHeight
        val fromLeft = left
        val grows = open || toHeight != fromHeight
        spanning = alwaysSpanning || open || (animate && fromHeight > dp(config.height))
        host.resize(spanning, maxOf(toHeight, if (animate) fromHeight else 0) + 2 * pad)
        if (!animate || fromWidth == 0 || !grows && toWidth == fromWidth) {
            place(toLeft, toWidth, toHeight)
            settle()
        } else {
            content.alpha = 0f
            content.animate().alpha(1f).setDuration(MORPH_MS).start()
            morph = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = MORPH_MS
                interpolator = OvershootInterpolator(if (open) 0.8f else 0.3f)
                addUpdateListener {
                    val f = it.animatedValue as Float
                    fun mix(a: Int, b: Int) = (a + (b - a) * f).toInt().coerceAtLeast(0)
                    place(mix(fromLeft, toLeft), mix(fromWidth, toWidth), mix(fromHeight, toHeight))
                }
                addListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(animation: Animator) { cancelled = true }
                    override fun onAnimationEnd(animation: Animator) { if (!cancelled) settle() }
                })
                start()
            }
        }
        if (tickers.isNotEmpty()) postDelayed(tick, 1000)
    }

    /** The morph is over: give back the room the open card needed. */
    private fun settle() {
        spanning = alwaysSpanning || mode != Mode.COMPACT
        host.resize(spanning, pillHeight + 2 * pad)
        place(left, pillWidth, pillHeight)
    }

    private fun place(l: Int, w: Int, h: Int) {
        left = l
        pillWidth = w
        pillHeight = h
        (pill.layoutParams as LayoutParams).apply {
            width = w
            height = h
            leftMargin = originX
            topMargin = pad
        }
        (pill.background as GradientDrawable).cornerRadius = radius(h)
        pill.invalidateOutline()
        pill.requestLayout()
        placeButton()
        placeOrb()
        invalidate()
    }

    private fun placeButton() {
        val offset = openButtonOffset
        openButton.visibility = if (offset != null && mode == Mode.COMPACT) View.VISIBLE else View.GONE
        if (offset == null) return
        (openButton.layoutParams as LayoutParams).apply {
            leftMargin = originX + (pillWidth - width) / 2
            topMargin = pad + offset
        }
        openButton.requestLayout()
    }

    /** Beside the closed island, or below the status bar next to the open button. */
    private fun placeOrb() {
        orb.visibility = if (config.orb && !locked && mode == Mode.COMPACT) View.VISIBLE else View.GONE
        val offset = orbOffset
        (orb.layoutParams as? LayoutParams ?: return).apply {
            width = orbSize
            height = orbSize
            leftMargin = originX + when {
                offset != null && openButtonOffset != null -> (pillWidth + dp(BUTTON_WIDTH_DP)) / 2 + dp(IslandLogic.ORB_GAP_DP)
                offset != null -> (pillWidth - width) / 2
                config.position == IslandPosition.RIGHT -> -roomLeft
                else -> pillWidth + dp(IslandLogic.ORB_GAP_DP)
            }
            topMargin = pad + (offset ?: 0)
        }
        orb.requestLayout()
    }

    private fun radius(height: Int): Float = minOf(height / 2f, dp(30).toFloat())

    private fun describe(): String {
        val c = current
        return when {
            mode == Mode.VOICE -> voice?.name.orEmpty()
            mode == Mode.WIDGETS -> context.getString(R.string.island_menu_widgets)
            mode == Mode.MENU -> context.getString(R.string.island_menu_title)
            c == null -> context.getString(R.string.island_title)
            c is IslandItem.Note -> "${c.app}: ${c.title}"
            c is IslandItem.Call -> c.name
            c is IslandItem.Timer -> c.title
            c is IslandItem.Media -> c.info.title.orEmpty()
            else -> context.getString(R.string.island_charging)
        }
    }

    // ---- Edge glow -----------------------------------------------------------------------

    /** Lights the edge for a few seconds; [hold] keeps it pulsing (a ringing call). */
    fun glow(hold: Boolean = false) {
        glowAnimator?.cancel()
        if (!config.glow) {
            glowAlpha = 0f
            invalidate()
            return
        }
        glowAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (hold) 1600 else 3600
            if (hold) repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val f = it.animatedValue as Float
                glowAlpha = if (hold) 0.35f + 0.65f * sin(f * Math.PI).toFloat() else minOf(1f, f * 6, (1 - f) * 4)
                invalidate()
            }
            start()
        }
    }

    fun stopGlow() {
        glowAnimator?.cancel()
        glowAlpha = 0f
        invalidate()
    }

    /** The settings preview shows the glow steadily while it is being edited. */
    fun steadyGlow() {
        glowAnimator?.cancel()
        glowAlpha = if (config.glow) 1f else 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (glowAlpha <= 0f || pillWidth == 0) return
        val x = originX.toFloat()
        val stroke = dp(config.glowWidth).toFloat()
        glowPaint.shader = LinearGradient(
            x, 0f, x + pillWidth, 0f,
            intArrayOf(config.glowStart, config.glowEnd, config.glowStart), null, Shader.TileMode.CLAMP,
        )
        // Three strokes, wide and faint to thin and bright: a soft light without a blur pass.
        for ((spread, alpha) in GLOW_LAYERS) {
            glowPaint.strokeWidth = stroke * spread
            glowPaint.alpha = (255 * alpha * glowAlpha).toInt()
            val out = stroke / 2
            glowRect.set(x - out, pad - out, x + pillWidth + out, pad + pillHeight + out)
            val r = radius(pillHeight) + out
            canvas.drawRoundRect(glowRect, r, r, glowPaint)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        morph?.cancel()
        glowAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    // ---- Closed --------------------------------------------------------------------------

    private fun compact(): View {
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val slot = dp(IslandLogic.slotDp(config.height))
        val inner = dp(config.height * 5 / 8)
        fun side(view: View?) = FrameLayout(context).also { box ->
            view?.let { box.addView(it, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)) }
            row.addView(box, LinearLayout.LayoutParams(slot, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        val (start, end) = compactSides(inner)
        side(start)
        row.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        side(end)
        return row
    }

    private fun compactSides(size: Int): Pair<View?, View?> = when (val item = current) {
        null -> null to null
        is IslandItem.Note -> {
            val notes = items.count { it is IslandItem.Note }
            picture(item.icon, R.drawable.sym_notifications, size) to
                if (notes > 1) label("$notes", 13f, config.titleColor, bold = true) else dot(config.glowStart)
        }
        is IslandItem.Call -> glyph(R.drawable.sym_call, GREEN, size) to
            if (item.ringing) Bars(context, GREEN, true).sized(size) else running { IslandLogic.clock(it - item.startedAt) }
        is IslandItem.Timer -> glyph(R.drawable.sym_timer, AMBER, size) to running(AMBER) { IslandLogic.clock(item.value(it)) }
        is IslandItem.Media -> picture(item.info.art, R.drawable.sym_music_note, size) to
            Bars(context, config.glowEnd, item.info.playing && config.musicAnimation).sized(size)
        is IslandItem.Charging -> glyph(R.drawable.sym_bolt, GREEN, size) to label("${item.percent}%", 12f, GREEN, bold = true)
    }

    // ---- Open card -----------------------------------------------------------------------

    private fun expanded(item: IslandItem): View {
        val column = column()
        val (app, icon) = when (item) {
            is IslandItem.Note -> item.app to item.icon
            is IslandItem.Call -> item.app to item.icon
            is IslandItem.Timer -> item.app to item.icon
            is IslandItem.Media -> item.info.appLabel.orEmpty() to null
            is IslandItem.Charging -> context.getString(R.string.island_charging) to null
        }
        column.addView(topStrip(app, icon, showMenu = menuAllowed))
        val body = column().apply { setPadding(dp(16), dp(6), dp(16), dp(14)) }
        when (item) {
            is IslandItem.Note -> note(body, item)
            is IslandItem.Call -> call(body, item)
            is IslandItem.Timer -> {
                body.addView(running(AMBER, 34f) { IslandLogic.clock(item.value(it)) }, LinearLayout.LayoutParams(WRAP, WRAP))
                body.addView(label(item.title, 14f, config.titleColor))
                actions(body, item, item.actions)
            }
            is IslandItem.Media -> media(body, item)
            is IslandItem.Charging -> {
                body.addView(label("${item.percent}%", 30f, GREEN, bold = true))
                body.addView(bar(item.percent, GREEN), LinearLayout.LayoutParams(MATCH, dp(6)).apply { topMargin = dp(8) })
            }
        }
        if (items.size > 1) body.addView(pages(), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        column.addView(body)
        return column
    }

    /** The row level with the camera: app on one side, menu and close on the other. */
    private fun topStrip(title: String, icon: Bitmap?, showMenu: Boolean, showWidgets: Boolean = false, onClose: (() -> Unit)? = null): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(maxOf(config.height, 40))
        // A corner camera sits inside this row; keep text clear of it.
        val clear = dp(IslandLogic.gapDp(config.cameras) + config.sideMargin + 24)
        setPadding(
            if (config.position == IslandPosition.LEFT) clear else dp(16), dp(4),
            if (config.position == IslandPosition.RIGHT) clear else dp(8), 0,
        )
        icon?.let { addView(picture(it, R.drawable.sym_notifications, dp(18)), LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }) }
        // Capped so it never runs under a centre camera.
        addView(label(title, 12f, MUTED).apply { maxWidth = host.screenWidth() / 3 - dp(10) })
        addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        if (showMenu) addView(round(R.drawable.sym_grid_view, R.string.island_menu_title) { show(Mode.MENU, true) })
        if (showWidgets) addView(round(R.drawable.sym_widgets, R.string.island_menu_widgets) { show(Mode.WIDGETS, true) })
        val item = current
        addView(
            round(R.drawable.sym_close, R.string.island_close) {
                if (onClose != null) onClose() else if (mode == Mode.EXPANDED && item is IslandItem.Note) host.dismiss(item) else collapse()
            },
        )
    }

    private fun note(body: LinearLayout, item: IslandItem.Note) {
        if (item.title.isNotBlank()) body.addView(label(item.title, 16f, config.titleColor, bold = true))
        if (item.text.isNotBlank()) {
            body.addView(label(item.text, 14f, 0xFFD6D8DE.toInt(), lines = 4), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(2) })
        }
        val reply = replying
        if (reply != null) replyBox(body, item, reply) else actions(body, item, item.actions)
    }

    private fun actions(body: LinearLayout, item: IslandItem, actions: List<IslandItem.Action>) {
        if (actions.isEmpty()) return
        val row = LinearLayout(context)
        actions.take(3).forEach { a ->
            row.addView(
                button(a.title, 0x24FFFFFF) {
                    if (a.isReply) {
                        replying = a
                        show(Mode.EXPANDED, animate = true)
                        host.typing(true)
                    } else {
                        host.action(item, a, null)
                    }
                },
                LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(8) },
            )
        }
        body.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
    }

    private fun replyBox(body: LinearLayout, item: IslandItem, action: IslandItem.Action) {
        val field = EditText(context).apply {
            hint = action.title
            setTextColor(Color.WHITE)
            setHintTextColor(MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            this@IslandView.typeface?.let { typeface = it }
            background = capsule(0x24FFFFFF, dp(40))
            setPadding(dp(14), 0, dp(14), 0)
            imeOptions = EditorInfo.IME_ACTION_SEND
            isSingleLine = true
        }
        fun send() {
            val text = field.text.toString().trim()
            if (text.isEmpty()) return
            host.action(item, action, text)
            collapse()
        }
        field.setOnEditorActionListener { _, id, _ -> (id == EditorInfo.IME_ACTION_SEND).also { if (it) send() } }
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(field, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(8) })
        row.addView(button(context.getString(R.string.island_send), config.glowStart) { send() }, LinearLayout.LayoutParams(WRAP, dp(40)))
        body.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        field.requestFocus()
    }

    private fun call(body: LinearLayout, item: IslandItem.Call) {
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(avatar(item.name, dp(44)), LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) })
        val names = column()
        names.addView(label(item.name, 17f, config.titleColor, bold = true))
        names.addView(if (item.ringing) label(context.getString(R.string.island_incoming), 13f, MUTED) else running(MUTED, 13f) { IslandLogic.clock(it - item.startedAt) }, LinearLayout.LayoutParams(WRAP, WRAP))
        row.addView(names, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (item.decline != null) row.addView(round(R.drawable.sym_close, R.string.island_decline, 46, RED) { host.decline(item) })
        if (item.answer != null) row.addView(round(R.drawable.sym_call, R.string.island_answer, 46, GREEN) { host.answer(item) })
        body.addView(row)
    }

    private fun media(body: LinearLayout, item: IslandItem.Media) {
        val info = item.info
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(picture(info.art, R.drawable.sym_music_note, dp(52), corner = dp(12)), LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(12) })
        val names = column()
        names.addView(label(info.title.orEmpty(), 16f, config.titleColor, bold = true))
        info.artist?.takeIf { it.isNotBlank() }?.let { names.addView(label(it, 13f, MUTED)) }
        row.addView(names, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(Bars(context, config.glowEnd, info.playing && config.musicAnimation).sized(dp(22)), LinearLayout.LayoutParams(dp(22), dp(22)))
        body.addView(row)
        if (info.durationMs > 0) {
            val progress = bar(0, Color.WHITE)
            val update = { progress.progress = (item.position(System.currentTimeMillis()) * 100 / info.durationMs).toInt() }
            update()
            if (info.playing) tickers += update
            body.addView(progress, LinearLayout.LayoutParams(MATCH, dp(5)).apply { topMargin = dp(12) })
        }
        // Playback runs left to right in every language.
        val keys = LinearLayout(context).apply { gravity = Gravity.CENTER; layoutDirection = LAYOUT_DIRECTION_LTR }
        keys.addView(round(R.drawable.sym_skip_previous, R.string.island_previous, 46) { host.media(MediaKeyReceiver.PREVIOUS) })
        keys.addView(round(if (info.playing) R.drawable.sym_pause else R.drawable.sym_play_arrow, R.string.island_play, 54) { host.media(MediaKeyReceiver.TOGGLE) })
        keys.addView(round(R.drawable.sym_skip_next, R.string.island_next, 46) { host.media(MediaKeyReceiver.NEXT) })
        body.addView(keys, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
    }

    private fun pages(): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        items.indices.forEach { i ->
            addView(
                View(context).apply { background = capsule(if (i == index) Color.WHITE else 0x40FFFFFF, dp(6)) },
                LinearLayout.LayoutParams(if (i == index) dp(16) else dp(6), dp(6)).apply { marginStart = dp(3); marginEnd = dp(3) },
            )
        }
    }

    // ---- Quick menu ----------------------------------------------------------------------

    private fun menu(): View {
        val column = column()
        column.addView(topStrip(context.getString(R.string.island_menu_title), null, showMenu = false, showWidgets = config.menuWidgets.isNotEmpty()))
        val body = column().apply { setPadding(dp(12), dp(6), dp(12), dp(14)) }
        body.addView(assistantBar(), LinearLayout.LayoutParams(MATCH, dp(48)))
        val controls = config.menuControls.mapNotNull(IslandControl::byName)
        grid(body, controls) { c ->
            val on = c.isOn(context)
            cell(context.getString(c.label), glyph(c.icon, if (on) Color.BLACK else Color.WHITE, dp(22)), if (on) Color.WHITE else 0x24FFFFFF) {
                if (host.control(c)) collapse() else postDelayed({ if (mode == Mode.MENU) show(Mode.MENU, false) }, 250)
            }
        }
        grid(body, host.shortcuts()) { s ->
            val icon = ShortcutIcons.drawableFor(s.glyph)?.let { glyph(it, Color.WHITE, dp(22)) } ?: label(s.glyph, 20f, Color.WHITE).centered()
            cell(s.name, icon, s.color.toInt() or 0xFF000000.toInt()) { host.run(s); collapse() }
        }
        grid(body, config.menuApps) { pkg ->
            cell(appLabel(context, pkg), picture(appIcon(context, pkg), R.drawable.sym_grid_view, dp(40)), Color.TRANSPARENT) { host.app(pkg); collapse() }
        }
        grid(body, config.menuContacts) { contact ->
            cell(contact.name, avatar(contact.name, dp(48)), Color.TRANSPARENT) { host.contact(contact); collapse() }
        }
        column.addView(scrolling(body))
        return column
    }

    /** The orb talks, the field types: both reach the same assistant. */
    private fun assistantBar(): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        val talk = IslandOrb(context, icon = true).apply {
            contentDescription = context.getString(R.string.island_ctl_assistant)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                collapse()
                host.talk()
            }
        }
        addView(talk, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(10) })
        val field = label(context.getString(R.string.island_type_hint), 14f, MUTED).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)
            background = capsule(0x24FFFFFF, dp(44))
            tap(this) { collapse(); host.type() }
        }
        addView(field, LinearLayout.LayoutParams(0, dp(44), 1f))
    }

    // ---- Widgets -------------------------------------------------------------------------

    private fun widgets(): View {
        val column = column()
        column.addView(topStrip(context.getString(R.string.island_menu_widgets), null, showMenu = true))
        val body = column().apply { setPadding(dp(12), dp(6), dp(12), dp(14)) }
        val store = GlassWidgetStore(context)
        config.menuWidgets.forEach { widget ->
            val kind = GlassWidgetKind.entries.firstOrNull { it.name == widget.kind } ?: return@forEach
            val holder = WidgetHolder(context) {
                // Widgets that open a screen leave the island; the ones with switches stay.
                if (kind !in STAYS_OPEN) postDelayed({ if (mode == Mode.WIDGETS) collapse() }, 350)
            }
            val height = previewHeight(kind, store.get(widget.id).layout).value.toInt()
            body.addView(holder, LinearLayout.LayoutParams(MATCH, dp(height)).apply { topMargin = dp(8) })
            widgetHolders += widget to holder
            fill(widget, holder)
        }
        // Clocks run by themselves; the rest (battery, next prayer) is redrawn every minute.
        var seconds = 0
        tickers += { if (++seconds % 60 == 0) refreshWidgets() }
        column.addView(scrolling(body))
        return column
    }

    private fun fill(widget: IslandWidget, holder: FrameLayout) = host.widget(widget) { views ->
        runCatching { views.apply(context, holder) }.onSuccess {
            holder.removeAllViews()
            holder.addView(it)
        }
    }

    /** Tells when its widget was tapped, without taking the tap from it. */
    private class WidgetHolder(context: Context, private val onTap: () -> Unit) : FrameLayout(context) {
        private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
        private var x = 0f
        private var y = 0f

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> { x = ev.x; y = ev.y }
                MotionEvent.ACTION_UP -> if (abs(ev.x - x) < slop && abs(ev.y - y) < slop) onTap()
            }
            return super.dispatchTouchEvent(ev)
        }
    }

    /** [body] as tall as it is, up to a good part of the screen; the rest scrolls. */
    private fun scrolling(body: View): View {
        val screen = if (alwaysSpanning && height > 0) height - 2 * pad - dp(56) else resources.displayMetrics.heightPixels * 6 / 10
        return object : ScrollView(context) {
            override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(screen, MeasureSpec.AT_MOST))
        }.apply {
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            setOnScrollChangeListener { _, _, _, _, _ -> scrolled = true }
            addView(body)
            menuScroll = this
        }
    }

    // ---- Assistant -----------------------------------------------------------------------

    private fun voiceCard(v: IslandVoice): View {
        val column = column()
        column.addView(topStrip(v.name, null, showMenu = false) { host.stopTalking() })
        val body = column().apply { setPadding(dp(16), dp(4), dp(16), dp(16)) }
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        voiceOrb.live = v.listening
        (voiceOrb.parent as? ViewGroup)?.removeView(voiceOrb)
        row.addView(voiceOrb, LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(14) })
        val words = column()
        words.addView(label(v.text, 16f, if (v.heard) config.titleColor else MUTED, bold = v.heard, lines = 5))
        if (v.meaning.isNotBlank()) {
            words.addView(label((if (v.sure) "✓ " else "") + v.meaning, 13f, config.glowEnd, lines = 2), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
        }
        if (v.hint.isNotBlank()) words.addView(label(v.hint, 12f, MUTED, lines = 2), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
        row.addView(words, LinearLayout.LayoutParams(0, WRAP, 1f))
        body.addView(row)
        v.choices.forEach { c ->
            body.addView(button(c.label, 0x24FFFFFF, c.onTap), LinearLayout.LayoutParams(MATCH, dp(42)).apply { topMargin = dp(8) })
        }
        if (v.replies.isNotEmpty()) {
            val replies = LinearLayout(context)
            v.replies.forEachIndexed { i, r ->
                replies.addView(button(r.label, if (i == 0) config.glowStart else 0x24FFFFFF, r.onTap), LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(8) })
            }
            body.addView(replies, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        }
        column.addView(body)
        return column
    }

    private fun <T> grid(body: LinearLayout, entries: List<T>, cell: (T) -> View) {
        entries.chunked(4).forEach { rowEntries ->
            val row = LinearLayout(context)
            rowEntries.forEach { row.addView(cell(it), LinearLayout.LayoutParams(0, WRAP, 1f)) }
            repeat(4 - rowEntries.size) { row.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f)) }
            body.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        }
    }

    private fun cell(name: String, icon: View, fill: Int, onTap: () -> Unit): View = column().apply {
        gravity = Gravity.CENTER_HORIZONTAL
        val tile = FrameLayout(context).apply {
            background = capsule(fill, dp(48))
            addView(icon, LayoutParams(WRAP, WRAP, Gravity.CENTER))
        }
        addView(tile, LinearLayout.LayoutParams(dp(48), dp(48)))
        addView(label(name, 11f, 0xFFD6D8DE.toInt()).centered(), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
        contentDescription = name
        tap(this, onTap)
    }

    // ---- Small pieces --------------------------------------------------------------------

    private fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private fun label(text: String, sp: Float, color: Int, bold: Boolean = false, lines: Int = 1) = TextView(context).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        maxLines = lines
        ellipsize = TextUtils.TruncateAt.END
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        setTypeface(this@IslandView.typeface ?: typeface, if (bold) Typeface.BOLD else Typeface.NORMAL)
        includeFontPadding = false
    }

    private fun TextView.centered() = apply {
        gravity = Gravity.CENTER
        textAlignment = View.TEXT_ALIGNMENT_GRAVITY
    }

    /** A label that follows the clock once a second. */
    private fun running(color: Int = config.titleColor, sp: Float = 12f, text: (Long) -> String): TextView {
        val view = label(text(System.currentTimeMillis()), sp, color, bold = true).apply { textDirection = View.TEXT_DIRECTION_LTR }
        tickers += { view.text = text(System.currentTimeMillis()) }
        return view
    }

    private fun glyph(res: Int, color: Int, size: Int) = ImageView(context).apply {
        setImageResource(res)
        setColorFilter(color)
        minimumWidth = size
        minimumHeight = size
        adjustViewBounds = true
        maxWidth = size
        maxHeight = size
    }

    private fun picture(bitmap: Bitmap?, fallback: Int, size: Int, corner: Int = size / 4): View {
        if (bitmap == null) return glyph(fallback, Color.WHITE, size)
        return SizedImage(context, size).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, corner.toFloat())
            }
            clipToOutline = true
        }
    }

    private fun avatar(name: String, size: Int): View = FrameLayout(context).apply {
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(config.glowStart, config.glowEnd)).apply { shape = GradientDrawable.OVAL }
        val initial = label(name.trim().take(1).ifEmpty { "?" }, 18f, Color.WHITE, bold = true).centered()
        addView(initial, LayoutParams(size, size, Gravity.CENTER))
    }

    private fun dot(color: Int): View = SizedImage(context, dp(8)).apply { background = capsule(color, dp(8)) }

    private fun bar(percent: Int, color: Int) = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 100
        progress = percent
        progressDrawable = context.getDrawable(R.drawable.island_progress)
        progressTintList = ColorStateList.valueOf(color)
    }

    private fun round(icon: Int, description: Int, sizeDp: Int = 36, fill: Int = Color.TRANSPARENT, onTap: () -> Unit): View = FrameLayout(context).apply {
        addView(glyph(icon, Color.WHITE, dp(sizeDp * 5 / 9)), LayoutParams(dp(sizeDp * 5 / 9), dp(sizeDp * 5 / 9), Gravity.CENTER))
        background = capsule(fill, dp(sizeDp))
        contentDescription = context.getString(description)
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { marginStart = dp(4); marginEnd = dp(4) }
        tap(this, onTap)
    }

    private fun button(text: String, fill: Int, onTap: () -> Unit): View = label(text, 14f, Color.WHITE, bold = true).apply {
        centered()
        setPadding(dp(14), 0, dp(14), 0)
        background = capsule(fill, dp(40))
        tap(this, onTap)
    }

    private fun tap(view: View, onTap: () -> Unit) {
        view.background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), view.background, capsule(Color.WHITE, dp(48)))
        view.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onTap()
        }
    }

    private fun capsule(color: Int, height: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = height / 2f
    }

    private fun Bars.sized(size: Int): View = apply { side = size }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    /** An image that is exactly [size] even inside wrap-content parents. */
    private class SizedImage(context: Context, private val size: Int) : ImageView(context) {
        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(size, size)
    }

    /** Four equalizer bars: moving while something plays, still when paused or turned off. */
    private class Bars(context: Context, color: Int, private val moving: Boolean) : View(context) {
        var side = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        private var phase = 0f
        private var animator: ValueAnimator? = null

        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(side, side)

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (!moving) return
            animator = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
                duration = 1100
                repeatCount = ValueAnimator.INFINITE
                interpolator = null
                addUpdateListener { phase = it.animatedValue as Float; invalidate() }
                start()
            }
        }

        override fun onDetachedFromWindow() {
            animator?.cancel()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width / 7f
            for (i in 0 until 4) {
                // Whole multiples of the phase, so the loop has no visible seam.
                val level = if (moving) 0.35f + 0.6f * abs(sin(phase * (1 + i % 2) + i * 1.3f)) else 0.3f + 0.15f * (i % 2)
                val h = height * level
                val x = i * 2 * w
                canvas.drawRoundRect(x, (height - h) / 2, x + w, (height + h) / 2, w / 2, w / 2, paint)
            }
        }
    }

    companion object {
        private const val BUTTON_WIDTH_DP = 52
        private val STAYS_OPEN = setOf(GlassWidgetKind.MEDIA, GlassWidgetKind.SOUNDFX, GlassWidgetKind.SCANNER)
        private const val MORPH_MS = 300L
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private val GREEN = 0xFF34C759.toInt()
        private val RED = 0xFFFF453A.toInt()
        private val AMBER = 0xFFFFB340.toInt()
        private val MUTED = 0xFF9A9DA6.toInt()
        private val GLOW_LAYERS = listOf(5f to 0.12f, 3f to 0.25f, 1f to 1f)

        fun appLabel(context: Context, pkg: String): String = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))

        fun appIcon(context: Context, pkg: String): Bitmap? =
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96) }.getOrNull()
    }
}
