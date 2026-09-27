package com.shortcutalter.app.widget

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.trigger.FloatingButtonStore
import kotlin.math.abs

/**
 * A draggable, always-on-top bubble that expands into "Type"/"Say"/"Record" buttons on
 * tap, and jumps straight into voice mode on a long press — the on-screen equivalent of
 * [QuickRunNotification]'s two actions, for when the notification shade isn't open. Plain
 * [View]s, not Compose: a [WindowManager] overlay has no natural
 * `LifecycleOwner`/`ViewModelStoreOwner`/`SavedStateRegistryOwner` the way an Activity
 * does, and standing one up just to host two buttons would be more code than the classic
 * View approach every "chat heads"-style Android app already uses.
 *
 * A foreground service (not a plain background one) for the same reason
 * [ShakeDetectorService] is: without it Android can and will kill this process the moment
 * the app itself isn't visible, silently removing the bubble the user explicitly turned on.
 */
class FloatingButtonService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var root: FrameLayout
    private lateinit var bubble: RobotView
    private lateinit var typeButton: ImageView
    private lateinit var sayButton: ImageView
    private lateinit var recordButton: ImageView
    private lateinit var floatingButtonStore: FloatingButtonStore
    private lateinit var replyBubble: RobotReplyBubble
    private lateinit var robotStyleListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener
    private var expanded = false

    /** True once the bubble has finished sliding to an edge and gone to sleep there — see
     * [snapToNearestEdgeAndSleep]. A tap or long-press while this is true wakes it up first
     * instead of acting immediately, so the bubble is never grabbed or tapped mid-flight. */
    private var docked = false
    private var isDragging = false
    private var snapAnimator: ValueAnimator? = null
    private val dockHandler = Handler(Looper.getMainLooper())
    private val dockRunnable = Runnable { snapToNearestEdgeAndSleep() }

    // "بعد انتهاء بكم ثانية او عند عدم استخدامه يرجع الى حافة الشاشة وينام" — any time the
    // bubble is left sitting awake in the open (expanded with no button tapped, or
    // collapsed but not yet re-docked) for this long, it collapses (if needed) and docks
    // itself, same as the existing after-reply auto-dock but for plain inactivity too.
    private val idleTimeoutRunnable = Runnable {
        if (expanded) collapse()
        dockHandler.postDelayed(dockRunnable, ANIM_MS + 20)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        replyBubble = RobotReplyBubble(this, windowManager, overlayType())
        buildViews()
        try {
            windowManager.addView(root, params)
            running = true
            instance = this
            dockHandler.postDelayed(dockRunnable, IDLE_DOCK_DELAY_MS)
        } catch (e: Exception) {
            // "Display over other apps" was revoked after this was turned on (e.g. from
            // Settings directly, bypassing SettingsViewModel) — nothing to show, so stop
            // rather than sit here as a foreground service doing nothing. `running` stays
            // false so a concurrent showReply() no-ops instead of acting on an
            // unattached, unmeasured RobotView.
            stopSelf()
        }
    }

    override fun onDestroy() {
        running = false
        if (instance === this) instance = null
        dockHandler.removeCallbacks(dockRunnable)
        dockHandler.removeCallbacks(idleTimeoutRunnable)
        // Cancelling a still-running ValueAnimator synchronously fires its onAnimationEnd
        // listener (after onAnimationCancel), which for a dock/wake animation would try to
        // mutate the bubble or show a reply. Clear the listener first so cancel() can't run
        // those side effects against a service that's already tearing down.
        snapAnimator?.removeAllListeners()
        snapAnimator?.cancel()
        floatingButtonStore.unregisterRobotStyleListener(robotStyleListener)
        replyBubble.release()
        runCatching { windowManager.removeView(root) }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_SHOW_REPLY) {
            val text = intent.getStringExtra(EXTRA_TEXT)
            if (!text.isNullOrBlank()) showReplyBubble(text)
        }
        return START_STICKY
    }

    private fun showReplyBubble(text: String) {
        if (!::bubble.isInitialized) return
        // A sleeping bubble is shrunk and parked half off-screen — waking it first (and
        // waiting for that slide to finish) is what keeps the reply anchored to a robot
        // the user can actually see, instead of pointing off the edge of the screen. This
        // also has to cover the window while it's still mid-flight *toward* the edge
        // (snapAnimator running but `docked` not yet flipped to true by its onEnd), since
        // anchoring to that transient, still-moving position is just as wrong.
        if (docked || snapAnimator?.isRunning == true) {
            wakeFromSleep { presentReplyBubble(text) }
        } else {
            presentReplyBubble(text)
        }
    }

    private fun presentReplyBubble(text: String) {
        val location = IntArray(2)
        bubble.getLocationOnScreen(location)
        replyBubble.show(
            text = text,
            anchorX = location[0],
            anchorY = location[1],
            anchorWidth = bubble.width,
            anchorHeight = bubble.height,
            style = floatingButtonStore.robotStyle,
        )
    }

    private fun overlayType() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    /** A round background with a centered vector icon — Material-style icons instead of
     * emoji glyphs, since an emoji renders however the system font/keyboard happens to
     * draw it (skin tones, different shapes per Android version) rather than a
     * consistent, intentional look. */
    private fun circleIcon(diameterDp: Int, backgroundColor: Int, iconRes: Int, iconSizeDp: Int): ImageView {
        val size = dp(diameterDp)
        val iconSize = dp(iconSizeDp)
        return ImageView(this).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(size, size)
            setPadding((size - iconSize) / 2, (size - iconSize) / 2, (size - iconSize) / 2, (size - iconSize) / 2)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(backgroundColor)
            }
        }
    }

    /** Everything lives inside one fixed-size canvas, positioned with [Gravity] corner/edge
     * anchoring rather than computed margins — a manual `leftMargin = canvasWidth - 44`
     * for a "right-aligned" child is one extra place a density/scaling quirk of this
     * particular overlay-window setup could throw the math off; letting [FrameLayout]
     * itself pin each child to a corner or center sidesteps that entirely. The bubble
     * sits bottom-center, the two buttons appear top-start/top-end when expanded — all
     * three always within [CANVAS_W]x[CANVAS_H], so nothing needs to resize (and
     * therefore reposition, to keep the bubble from visually jumping) between the
     * collapsed and expanded states. */
    private fun buildViews() {
        val store = FloatingButtonStore(this)
        floatingButtonStore = store

        root = FrameLayout(this)

        // An animated robot waiting for a command, instead of a plain ⚡ circle.
        bubble = RobotView(this).apply {
            alpha = IDLE_ALPHA
            style = store.robotStyle
            contentDescription = getString(R.string.floating_button_robot_desc)
            layoutParams = FrameLayout.LayoutParams(dp(ROBOT_W), dp(ROBOT_H)).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            }
        }
        replyBubble.onVisibilityChanged = { visible ->
            bubble.talking = visible
            // "عند اكمال الطلب" — once the reply has been shown and goes away again, the
            // robot settles back to sleep at the nearest edge, unless it's mid-interaction.
            if (!visible && !expanded && !isDragging) {
                dockHandler.removeCallbacks(dockRunnable)
                dockHandler.postDelayed(dockRunnable, DOCK_AFTER_REPLY_DELAY_MS)
            }
        }
        robotStyleListener = store.registerRobotStyleListener { style -> bubble.style = style }
        typeButton = circleIcon(44, 0xFF3A3A3C.toInt(), R.drawable.ic_keyboard, 22).apply {
            visibility = View.GONE
            (layoutParams as FrameLayout.LayoutParams).gravity = Gravity.TOP or Gravity.START
        }
        sayButton = circleIcon(44, 0xFF3A3A3C.toInt(), R.drawable.ic_mic, 22).apply {
            visibility = View.GONE
            (layoutParams as FrameLayout.LayoutParams).gravity = Gravity.TOP or Gravity.END
        }
        recordButton = circleIcon(40, 0xFF3A3A3C.toInt(), RECORD_IDLE_ICON, 18).apply {
            visibility = View.GONE
            (layoutParams as FrameLayout.LayoutParams).gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }

        root.addView(typeButton)
        root.addView(sayButton)
        root.addView(recordButton)
        root.addView(bubble) // added last so the main bubble is always on top / hit-tested first

        typeButton.setOnClickListener {
            collapse()
            startActivity(Intent(this, TypeRunActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        sayButton.setOnClickListener {
            collapse()
            startActivity(Intent(this, VoiceRunActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        recordButton.setOnClickListener { toggleVoiceNoteRecording() }

        params = WindowManager.LayoutParams(
            dp(CANVAS_W),
            dp(CANVAS_H),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // Clamped defensively: a value saved before the drag-time clamp above existed
            // (or from a build that predates it) can still be sitting in prefs, and loading
            // it verbatim would place the whole window off-screen with nothing to tap.
            val metrics = resources.displayMetrics
            x = store.x.coerceIn(0, (metrics.widthPixels - dp(CANVAS_W)).coerceAtLeast(0))
            y = store.y.coerceIn(0, (metrics.heightPixels - dp(CANVAS_H)).coerceAtLeast(0))
        }

        setupDragAndTap(store)
    }

    /** One touch listener drives drag, tap-to-expand, long-press-to-speak and
     * tap-outside-to-collapse — a `dispatchTouchEvent`-level override would need its own
     * Window/View hierarchy, more machinery than this bubble's single hit target justifies. */
    private fun setupDragAndTap(store: FloatingButtonStore) {
        var downRawX = 0f
        var downRawY = 0f
        var downParamX = 0
        var downParamY = 0
        var longPressTriggered = false
        val longPressHandler = Handler(Looper.getMainLooper())
        // Long-pressing the bubble jumps straight into voice mode — the same destination
        // the expand-then-tap-the-mic path reaches, but without the extra step, since
        // holding it down is the more natural "talk to it" gesture.
        val longPressRunnable = Runnable {
            longPressTriggered = true
            if (expanded) collapse()
            if (docked) wakeFromSleep()
            startActivity(Intent(this, VoiceRunActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downParamX = params.x
                    downParamY = params.y
                    isDragging = false
                    longPressTriggered = false
                    dockHandler.removeCallbacks(dockRunnable)
                    dockHandler.removeCallbacks(idleTimeoutRunnable)
                    longPressHandler.postDelayed(longPressRunnable, android.view.ViewConfiguration.getLongPressTimeout().toLong())
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!isDragging && (abs(dx) > TOUCH_SLOP_PX || abs(dy) > TOUCH_SLOP_PX)) {
                        isDragging = true
                        longPressHandler.removeCallbacks(longPressRunnable)
                        replyBubble.hide()
                        // Grabbing a sleeping (or still mid-flight *toward* sleep) bubble
                        // wakes it on the spot — its window position tracks the finger from
                        // here on, so it can't stay shrunk/dimmed/peeking off-screen, or
                        // have the dock animation's own updateViewLayout calls fight the
                        // drag's, while being dragged.
                        if (docked || snapAnimator?.isRunning == true) {
                            snapAnimator?.removeAllListeners()
                            snapAnimator?.cancel()
                            docked = false
                            bubble.sleeping = false
                            bubble.alpha = IDLE_ALPHA
                            bubble.scaleX = 1f
                            bubble.scaleY = 1f
                        }
                    }
                    if (isDragging) {
                        params.x = downParamX + dx
                        params.y = downParamY + dy
                        runCatching { windowManager.updateViewLayout(root, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    longPressHandler.removeCallbacks(longPressRunnable)
                    when {
                        longPressTriggered -> {} // already handled by longPressRunnable
                        isDragging -> {
                            // Clamp before persisting: an unclamped drag can let params.x/y
                            // land past the screen edge (e.g. flung past 0 or the max), and
                            // a value like that saved as-is would load fully off-screen next
                            // launch, with nothing left on-screen to tap to recover it.
                            val metrics = resources.displayMetrics
                            val canvasW = dp(CANVAS_W)
                            val canvasH = dp(CANVAS_H)
                            params.x = params.x.coerceIn(0, (metrics.widthPixels - canvasW).coerceAtLeast(0))
                            params.y = params.y.coerceIn(0, (metrics.heightPixels - canvasH).coerceAtLeast(0))
                            store.x = params.x
                            store.y = params.y
                            // Reset before snapping: snapToNearestEdgeAndSleep() guards on
                            // !isDragging, so it must see the drag as already finished here.
                            isDragging = false
                            // "او سحبه على الحواف" — letting go always settles the bubble
                            // against whichever edge is nearest and puts it to sleep there.
                            snapToNearestEdgeAndSleep()
                        }
                        else -> toggleExpanded()
                    }
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    longPressHandler.removeCallbacks(longPressRunnable)
                    isDragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleExpanded() {
        if (docked) {
            wakeFromSleep()
            return
        }
        if (expanded) collapse() else expand()
    }

    /** Slides the bubble to rest flush against whichever of the four screen edges is
     * nearest its current position, then shrinks and dims it and puts [RobotView.sleeping]
     * on — "attached to the screen, waiting for your command" rather than sitting in the
     * open wherever it was last left. A no-op while expanded or mid-drag. */
    private fun snapToNearestEdgeAndSleep() {
        if (!::root.isInitialized || expanded || isDragging) return
        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels
        val canvasW = dp(CANVAS_W)
        val canvasH = dp(CANVAS_H)
        // The canvas is padded well past the robot itself (room for the corner buttons
        // and a comfortable drag/tap hit-box), so basing the peek fraction on the full
        // canvas mostly just hides that invisible padding and barely touches the robot —
        // it needs to reach past the robot's own near-edge margin before it starts
        // covering any of the robot, or "asleep at the edge" won't read as the robot
        // actually being tucked in.
        val robotW = dp(ROBOT_W)
        val robotH = dp(ROBOT_H)
        // The robot sits horizontally centered but bottom-anchored in the canvas (see
        // buildViews' Gravity.BOTTOM|CENTER_HORIZONTAL), so only the horizontal peek needs
        // to account for the margin on its near side; vertically the robot already starts
        // right at the canvas edge on both the top and bottom docking directions.
        val marginX = (canvasW - robotW) / 2
        val peekX = marginX + (robotW * DOCK_PEEK_FRACTION).toInt()
        val peekY = (robotH * DOCK_PEEK_FRACTION).toInt()

        val distLeft = params.x
        val distRight = screenW - (params.x + canvasW)
        val distTop = params.y
        val distBottom = screenH - (params.y + canvasH)
        val nearest = minOf(distLeft, distRight, distTop, distBottom)

        val clampedX = params.x.coerceIn(0, (screenW - canvasW).coerceAtLeast(0))
        val clampedY = params.y.coerceIn(0, (screenH - canvasH).coerceAtLeast(0))
        val targetX: Int
        val targetY: Int
        when (nearest) {
            distLeft -> {
                targetX = -peekX
                targetY = clampedY
            }
            distRight -> {
                targetX = screenW - canvasW + peekX
                targetY = clampedY
            }
            distTop -> {
                targetX = clampedX
                targetY = -peekY
            }
            else -> {
                targetX = clampedX
                targetY = screenH - canvasH + peekY
            }
        }

        animateWindowTo(targetX, targetY) {
            docked = true
            bubble.sleeping = true
            bubble.animate().alpha(DOCK_ALPHA).scaleX(DOCK_SCALE).scaleY(DOCK_SCALE).setDuration(ANIM_MS).start()
        }
    }

    /** Slides a docked bubble back to a fully on-screen position at full size/brightness.
     * Safe to call when not docked (a no-op besides invoking [onDone]). */
    private fun wakeFromSleep(onDone: (() -> Unit)? = null) {
        dockHandler.removeCallbacks(dockRunnable)
        if (!docked && snapAnimator?.isRunning != true) {
            onDone?.invoke()
            return
        }
        docked = false
        bubble.sleeping = false
        bubble.animate().cancel()
        bubble.animate().alpha(IDLE_ALPHA).scaleX(1f).scaleY(1f).setDuration(ANIM_MS).start()

        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels
        val canvasW = dp(CANVAS_W)
        val canvasH = dp(CANVAS_H)
        val targetX = params.x.coerceIn(0, (screenW - canvasW).coerceAtLeast(0))
        val targetY = params.y.coerceIn(0, (screenH - canvasH).coerceAtLeast(0))
        animateWindowTo(targetX, targetY) {
            floatingButtonStore.x = targetX
            floatingButtonStore.y = targetY
            onDone?.invoke()
        }
    }

    /** Animates the overlay window's position from wherever it is now to ([targetX],
     * [targetY]), driving [WindowManager.updateViewLayout] on every frame — a window's
     * position isn't a normal View property [ViewPropertyAnimator] can tween, so this
     * animates a plain 0..1 fraction and applies it to [params] by hand. Cancels any
     * snap/dock animation already running. */
    private fun animateWindowTo(targetX: Int, targetY: Int, onEnd: (() -> Unit)? = null) {
        // cancel() still fires the outgoing animator's onAnimationEnd (Android calls it on
        // cancellation, not just on natural completion), so drop its listeners first —
        // otherwise preempting an in-flight dock animation here would replay its onEnd
        // (docked = true, sleeping = true) right as we're trying to wake the bubble.
        snapAnimator?.removeAllListeners()
        snapAnimator?.cancel()
        val startX = params.x
        val startY = params.y
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SNAP_ANIM_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                params.x = startX + ((targetX - startX) * f).toInt()
                params.y = startY + ((targetY - startY) * f).toInt()
                runCatching { windowManager.updateViewLayout(root, params) }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    params.x = targetX
                    params.y = targetY
                    runCatching { windowManager.updateViewLayout(root, params) }
                    onEnd?.invoke()
                }
            })
        }
        snapAnimator = animator
        animator.start()
    }

    private fun expand() {
        expanded = true
        bubble.attentive = true
        refreshRecordButtonIcon()
        dockHandler.removeCallbacks(dockRunnable)
        dockHandler.removeCallbacks(idleTimeoutRunnable)
        dockHandler.postDelayed(idleTimeoutRunnable, IDLE_DOCK_DELAY_MS)
        typeButton.visibility = View.VISIBLE
        sayButton.visibility = View.VISIBLE
        recordButton.visibility = View.VISIBLE
        typeButton.alpha = 0f
        sayButton.alpha = 0f
        recordButton.alpha = 0f
        typeButton.animate().alpha(1f).setDuration(ANIM_MS).start()
        sayButton.animate().alpha(1f).setDuration(ANIM_MS).start()
        recordButton.animate().alpha(1f).setDuration(ANIM_MS).start()
        bubble.animate().alpha(1f).scaleX(1.15f).scaleY(1.15f).setDuration(ANIM_MS).start()
    }

    private fun collapse() {
        expanded = false
        bubble.attentive = false
        bubble.animate().alpha(IDLE_ALPHA).scaleX(1f).scaleY(1f).setDuration(ANIM_MS).start()
        typeButton.animate().alpha(0f).setDuration(ANIM_MS).withEndAction { typeButton.visibility = View.GONE }.start()
        sayButton.animate().alpha(0f).setDuration(ANIM_MS).withEndAction { sayButton.visibility = View.GONE }.start()
        recordButton.animate().alpha(0f).setDuration(ANIM_MS).withEndAction { recordButton.visibility = View.GONE }.start()
        // Collapsed but still sitting awake wherever it was — same "not being used" case
        // [idleTimeoutRunnable] handles for the expanded state, just without needing to
        // collapse first.
        dockHandler.removeCallbacks(idleTimeoutRunnable)
        dockHandler.removeCallbacks(dockRunnable)
        dockHandler.postDelayed(dockRunnable, IDLE_DOCK_DELAY_MS)
    }

    /** Press to start a variable-duration voice note, press again to stop it (Phase 5 of
     * docs/SMART_AI_PLAN.md) — unlike `media.record_audio`'s fixed-seconds shortcut step,
     * this is a UI-driven action with no shortcut run involved at all, so it talks straight
     * to [VoiceNoteRecordingService] rather than going through [com.shortcutalter.core.engine.ShortcutRunner].
     * Recording keeps going even if the bubble is later collapsed — the service's own
     * notification has a Stop action as a fallback way to end it. */
    private fun toggleVoiceNoteRecording() {
        if (VoiceNoteRecordingService.isRecording) {
            VoiceNoteRecordingService.stop(this)
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                // A Service has no Activity to request a runtime permission from — this
                // silently no-ops rather than crashing MediaRecorder.start(); the user
                // grants RECORD_AUDIO the normal way first, e.g. via media.record_audio.
                return
            }
            VoiceNoteRecordingService.start(this)
        }
        // onStartCommand runs asynchronously relative to this click, so isRecording may
        // not have flipped yet — a short delay is simpler than wiring a callback/broadcast
        // back from the service just to keep this icon in sync.
        Handler(Looper.getMainLooper()).postDelayed({ refreshRecordButtonIcon() }, 150)
    }

    private fun refreshRecordButtonIcon() {
        recordButton.setImageResource(if (VoiceNoteRecordingService.isRecording) RECORD_ACTIVE_ICON else RECORD_IDLE_ICON)
    }

    private fun buildNotification(): android.app.Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, getString(R.string.floating_button_channel_name), NotificationManager.IMPORTANCE_MIN)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.floating_button_notif_title))
            .setContentText(getString(R.string.floating_button_notif_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .build()
    }

    companion object {
        /** Whether the service is currently up — [showReply] no-ops (rather than briefly
         * starting the service just to show a bubble with nothing to anchor to) when this
         * is false, e.g. the user never turned the floating button on. */
        @Volatile var running: Boolean = false
            private set

        @Volatile private var instance: FloatingButtonService? = null

        private const val ACTION_SHOW_REPLY = "com.shortcutalter.app.action.SHOW_REPLY"
        private const val EXTRA_TEXT = "text"

        /** Shows [text] in a speech bubble next to the floating robot, if it's on screen. */
        fun showReply(context: android.content.Context, text: String) {
            if (!running) return
            val intent = Intent(context, FloatingButtonService::class.java)
                .setAction(ACTION_SHOW_REPLY)
                .putExtra(EXTRA_TEXT, text)
            context.startService(intent)
        }

        /** Hides the overlay window for the duration of [ScreenshotAccessibilityService]'s
         * own screen capture — "يجب ان لايظهر الروبوت عند تصوير او لقطة الشاشة": without
         * this, the floating robot (drawn on top of every other window) would show up
         * inside whatever the app just captured for OCR/vision actions. No-op if the
         * bubble isn't on screen. Always pair with [showAfterCapture]. */
        fun hideForCapture() {
            val svc = instance ?: return
            if (svc::root.isInitialized) svc.root.visibility = View.GONE
        }

        fun showAfterCapture() {
            val svc = instance ?: return
            if (svc::root.isInitialized) svc.root.visibility = View.VISIBLE
        }

        private const val CHANNEL_ID = "floating_button"
        private const val NOTIFICATION_ID = 4822
        const val ANIM_MS = 150L
        const val TOUCH_SLOP_PX = 12
        // Higher than a plain circle would need: the robot's face should read clearly
        // while it waits, not fade into the background.
        const val IDLE_ALPHA = 0.9f
        val RECORD_IDLE_ICON = R.drawable.ic_record_dot
        val RECORD_ACTIVE_ICON = R.drawable.ic_stop_square

        // dp. Wide/tall enough for the two 44dp corner buttons, the 40dp record button
        // between them, and the 56dp bubble below, all with a visible gap (see buildViews'
        // doc comment) — not so large that the collapsed bubble's invisible hit-rectangle
        // eats a noticeable chunk of screen.
        const val CANVAS_W = 148
        const val CANVAS_H = 120

        // dp. The robot, bottom-center of the canvas under the 44dp buttons.
        const val ROBOT_W = 60
        const val ROBOT_H = 68

        /** How long a drag-release or dock-to-sleep glide to the edge takes. */
        const val SNAP_ANIM_MS = 220L

        /** How long after a reply bubble goes away the robot waits before dozing off at
         * the edge — long enough to not feel like it vanishes the instant it answers. */
        const val DOCK_AFTER_REPLY_DELAY_MS = 900L

        /** How long the bubble can sit awake and untouched (expanded with nothing tapped,
         * collapsed but not yet re-docked, or just freshly shown and ignored) before it
         * gives up and docks itself at the nearest edge — "عند عدم استخدامه يرجع الى حافة
         * الشاشة وينام". Any touch on the bubble cancels this (see the ACTION_DOWN case in
         * [setupDragAndTap]), so it only ever fires on genuine inactivity. */
        const val IDLE_DOCK_DELAY_MS = 8000L

        /** Docked (asleep) size/brightness — noticeably smaller and dimmer than
         * [IDLE_ALPHA], so it reads as tucked away rather than merely idle. */
        const val DOCK_SCALE = 0.62f
        const val DOCK_ALPHA = 0.42f

        /** Fraction of the canvas that stays hidden past the screen edge while docked, so
         * only part of the robot peeks in — the "attached to the edge" look. */
        const val DOCK_PEEK_FRACTION = 0.55f
    }

}
