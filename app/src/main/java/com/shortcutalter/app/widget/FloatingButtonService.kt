package com.shortcutalter.app.widget

import com.shortcutalter.app.platform.enterForegroundOrStop
import android.Manifest
import android.animation.ValueAnimator
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.trigger.FloatingButtonStore
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Wamid's floating assistant: a small glowing orb that lives on the screen edge over any
 * app, like a polished "chat head".
 *
 * - Tap: talk to Wamid straight away ([VoiceRunActivity]).
 * - Hold: a glass capsule opens beside it with Type, Voice note and Hide.
 * - Drag: it follows the finger and, on release, glides to the nearest side edge.
 * - Idle a few seconds: it tucks half behind the edge and dims, out of the way.
 * - Drag it onto the ✕ that appears at the bottom: the assistant is turned off.
 *
 * Plain [View]s in [WindowManager] overlay windows (one for the orb, one for the capsule,
 * one for the ✕ target), not Compose: an overlay has no lifecycle owners to host Compose.
 * A foreground service so Android doesn't remove the orb the user turned on.
 */
class FloatingButtonService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var store: FloatingButtonStore
    private val main = Handler(Looper.getMainLooper())

    private lateinit var orb: FrameLayout
    private lateinit var orbIcon: ImageView
    private lateinit var orbParams: WindowManager.LayoutParams

    private var menu: LinearLayout? = null
    private var dismissTarget: FrameLayout? = null
    private var snapAnimator: ValueAnimator? = null
    private var tucked = false

    private val tuckRunnable = Runnable { tuck() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!enterForegroundOrStop(NOTIFICATION_ID, buildNotification())) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        store = FloatingButtonStore(this)
        buildOrb()
        try {
            windowManager.addView(orb, orbParams)
        } catch (e: Exception) {
            // "Display over other apps" was revoked after this was turned on: nothing to
            // show, so stop rather than sit here as a foreground service doing nothing.
            stopSelf()
            return
        }
        orb.post { snapToEdge(animate = false) }
    }

    override fun onDestroy() {
        // Android refused the foreground start in onCreate: nothing was built.
        if (!::windowManager.isInitialized) {
            super.onDestroy()
            return
        }
        main.removeCallbacksAndMessages(null)
        snapAnimator?.cancel()
        hideMenu()
        hideDismissTarget()
        runCatching { windowManager.removeView(orb) }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    // ---- Views ---------------------------------------------------------------------------

    private fun overlayType() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private val screenWidth get() = resources.displayMetrics.widthPixels
    private val screenHeight get() = resources.displayMetrics.heightPixels

    /**
     * The orb, macOS-inspired and matching the listening screen's: an Aqua-style glass bead
     * (glossy crescent, frosted edge, hairline rim) over a Big Sur aurora. Red while a voice
     * note records.
     */
    private fun orbBackground(recording: Boolean): LayerDrawable {
        val size = dp(ORB_DP)
        val aurora = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.SWEEP_GRADIENT
            colors = if (recording) intArrayOf(0xFFFF453A.toInt(), 0xFFFF9F0A.toInt(), 0xFFFF375F.toInt(), 0xFFFF453A.toInt()) else AURORA
        }
        val frost = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = size / 2f
            colors = intArrayOf(0x00000000, 0x00000000, 0x8C0A0A1A.toInt())
        }
        val gloss = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xA0FFFFFF.toInt(), 0x00FFFFFF)).apply {
            shape = GradientDrawable.OVAL
        }
        val rim = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(dp(1), 0x59FFFFFF)
        }
        return LayerDrawable(arrayOf(aurora, frost, gloss, rim)).apply {
            setLayerInset(2, size * 16 / 100, size * 4 / 100, size * 16 / 100, size * 50 / 100)
        }
    }

    private fun buildOrb() {
        val size = dp(ORB_DP)
        orb = FrameLayout(this).apply {
            background = orbBackground(recording = false)
            alpha = ACTIVE_ALPHA
        }
        orbIcon = ImageView(this).apply {
            setImageResource(R.drawable.sym_mic)
            setColorFilter(Color.WHITE)
            val pad = size * 3 / 10
            setPadding(pad, pad, pad, pad)
        }
        orb.addView(orbIcon, FrameLayout.LayoutParams(size, size))
        orbParams = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = store.x
            y = store.y.coerceIn(0, (screenHeight - size).coerceAtLeast(0))
        }
        setupTouch()
    }

    // ---- Touch: tap, hold, drag, dismiss -------------------------------------------------

    private fun setupTouch() {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        var held = false
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        val hold = Runnable {
            held = true
            orb.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            showMenu()
        }

        orb.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    main.removeCallbacks(tuckRunnable)
                    snapAnimator?.cancel()
                    if (tucked) untuck()
                    downX = e.rawX
                    downY = e.rawY
                    startX = orbParams.x
                    startY = orbParams.y
                    dragging = false
                    held = false
                    orb.animate().scaleX(0.92f).scaleY(0.92f).setDuration(PRESS_MS).start()
                    main.postDelayed(hold, ViewConfiguration.getLongPressTimeout().toLong())
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && !held && (abs(dx) > slop || abs(dy) > slop)) {
                        dragging = true
                        main.removeCallbacks(hold)
                        hideMenu()
                        showDismissTarget()
                    }
                    if (dragging) {
                        orbParams.x = startX + dx.toInt()
                        orbParams.y = startY + dy.toInt()
                        update()
                        highlightDismiss(overDismiss())
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    main.removeCallbacks(hold)
                    orb.animate().scaleX(1f).scaleY(1f).setDuration(PRESS_MS).start()
                    when {
                        dragging && overDismiss() -> turnOff()
                        dragging -> {
                            hideDismissTarget()
                            snapToEdge(animate = true)
                        }
                        held -> Unit // the capsule is open
                        e.action == MotionEvent.ACTION_UP -> {
                            orb.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            hideMenu()
                            open(VoiceRunActivity::class.java)
                            scheduleTuck()
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun update() {
        runCatching { windowManager.updateViewLayout(orb, orbParams) }
    }

    private fun open(activity: Class<*>) {
        startActivity(Intent(this, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ---- Edge snapping and tucking -------------------------------------------------------

    private fun onLeftSide() = orbParams.x + orb.width / 2 < screenWidth / 2

    /** Glides to the nearest side edge (a small margin in), with a soft overshoot. */
    private fun snapToEdge(animate: Boolean) {
        val size = dp(ORB_DP)
        val targetX = if (onLeftSide()) dp(EDGE_MARGIN_DP) else screenWidth - size - dp(EDGE_MARGIN_DP)
        val targetY = orbParams.y.coerceIn(dp(48), (screenHeight - size - dp(64)).coerceAtLeast(dp(48)))
        if (!animate) {
            orbParams.x = targetX
            orbParams.y = targetY
            update()
            save()
            scheduleTuck()
            return
        }
        val fromX = orbParams.x
        val fromY = orbParams.y
        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SNAP_MS
            interpolator = OvershootInterpolator(0.9f)
            addUpdateListener {
                val f = it.animatedValue as Float
                orbParams.x = (fromX + (targetX - fromX) * f).toInt()
                orbParams.y = (fromY + (targetY - fromY) * f.coerceAtMost(1f)).toInt()
                update()
            }
            doOnEnd {
                save()
                scheduleTuck()
            }
            start()
        }
    }

    private fun scheduleTuck() {
        main.removeCallbacks(tuckRunnable)
        main.postDelayed(tuckRunnable, TUCK_AFTER_MS)
    }

    /** Half behind the edge and dimmed, until touched. */
    private fun tuck() {
        if (menu != null || tucked) return
        tucked = true
        val size = dp(ORB_DP)
        val targetX = if (onLeftSide()) -size / 2 else screenWidth - size / 2
        slideTo(targetX)
        orb.animate().alpha(TUCKED_ALPHA).setDuration(SNAP_MS).start()
    }

    private fun untuck() {
        tucked = false
        val size = dp(ORB_DP)
        val targetX = if (onLeftSide()) dp(EDGE_MARGIN_DP) else screenWidth - size - dp(EDGE_MARGIN_DP)
        orbParams.x = targetX
        update()
        orb.animate().alpha(ACTIVE_ALPHA).setDuration(PRESS_MS).start()
    }

    private fun slideTo(targetX: Int) {
        val fromX = orbParams.x
        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(fromX, targetX).apply {
            duration = SNAP_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                orbParams.x = it.animatedValue as Int
                update()
            }
            start()
        }
    }

    private fun save() {
        store.x = orbParams.x
        store.y = orbParams.y
    }

    // ---- The hold capsule ----------------------------------------------------------------

    private fun showMenu() {
        if (menu != null) return
        main.removeCallbacks(tuckRunnable)
        val button = dp(44)
        val capsule = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pad = dp(6)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                cornerRadius = dp(30).toFloat()
                setColor(0xEE16181D.toInt())
                setStroke(dp(1), 0x26FFFFFF)
            }
            alpha = 0f
            scaleX = 0.85f
            scaleY = 0.85f
        }
        fun item(icon: Int, tint: Int = Color.WHITE, onTap: () -> Unit) {
            val v = ImageView(this).apply {
                setImageResource(icon)
                setColorFilter(tint)
                val p = dp(11)
                setPadding(p, p, p, p)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0x1FFFFFFF)
                }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    hideMenu()
                    onTap()
                    scheduleTuck()
                }
            }
            capsule.addView(v, LinearLayout.LayoutParams(button, button).apply { marginStart = dp(4); marginEnd = dp(4) })
        }
        item(R.drawable.sym_mic) { open(VoiceRunActivity::class.java) }
        item(R.drawable.sym_edit_note) { open(TypeRunActivity::class.java) }
        item(R.drawable.sym_radio_button_checked, if (VoiceNoteRecordingService.isRecording) 0xFFFF6B6B.toInt() else Color.WHITE) { toggleVoiceNoteRecording() }
        item(R.drawable.sym_close) { turnOff() }

        val width = button * 4 + dp(8) * 4 + dp(12)
        val height = button + dp(12)
        val size = dp(ORB_DP)
        val left = onLeftSide()
        val params = WindowManager.LayoutParams(
            width, height, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (left) orbParams.x + size + dp(8) else orbParams.x - width - dp(8)
            y = orbParams.y + (size - height) / 2
        }
        capsule.pivotX = if (left) 0f else width.toFloat()
        capsule.pivotY = height / 2f
        capsule.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) {
                hideMenu()
                scheduleTuck()
                true
            } else {
                false
            }
        }
        runCatching { windowManager.addView(capsule, params) }.onSuccess {
            menu = capsule
            capsule.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(MENU_MS).setInterpolator(OvershootInterpolator(1.1f)).start()
        }
    }

    private fun hideMenu() {
        val m = menu ?: return
        menu = null
        m.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(PRESS_MS).withEndAction { runCatching { windowManager.removeView(m) } }.start()
    }

    // ---- The ✕ target --------------------------------------------------------------------

    private fun showDismissTarget() {
        if (dismissTarget != null) return
        val size = dp(DISMISS_DP)
        val target = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC16181D.toInt())
                setStroke(dp(1), 0x40FFFFFF)
            }
            addView(
                ImageView(this@FloatingButtonService).apply {
                    setImageResource(R.drawable.sym_close)
                    setColorFilter(Color.WHITE)
                    val p = size / 3
                    setPadding(p, p, p, p)
                },
                FrameLayout.LayoutParams(size, size),
            )
            alpha = 0f
            translationY = dp(24).toFloat()
        }
        val params = WindowManager.LayoutParams(
            size, size, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(56)
        }
        runCatching { windowManager.addView(target, params) }.onSuccess {
            dismissTarget = target
            target.animate().alpha(1f).translationY(0f).setDuration(MENU_MS).start()
        }
    }

    private fun hideDismissTarget() {
        val t = dismissTarget ?: return
        dismissTarget = null
        t.animate().alpha(0f).setDuration(PRESS_MS).withEndAction { runCatching { windowManager.removeView(t) } }.start()
    }

    private var overTargetBefore = false

    private fun highlightDismiss(over: Boolean) {
        val t = dismissTarget ?: return
        if (over == overTargetBefore) return
        overTargetBefore = over
        if (over) orb.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        t.animate().scaleX(if (over) 1.25f else 1f).scaleY(if (over) 1.25f else 1f).setDuration(PRESS_MS).start()
    }

    private fun overDismiss(): Boolean {
        if (dismissTarget == null) return false
        val size = dp(ORB_DP)
        val cx = orbParams.x + size / 2f
        val cy = orbParams.y + size / 2f
        val tx = screenWidth / 2f
        val ty = screenHeight - dp(56) - dp(DISMISS_DP) / 2f
        return hypot(cx - tx, cy - ty) < dp(DISMISS_DP)
    }

    private fun turnOff() {
        store.enabled = false
        stopSelf()
    }

    // ---- Voice note ----------------------------------------------------------------------

    /** Start or stop a voice note of any length ([VoiceNoteRecordingService]); the orb turns
     * red while recording. */
    private fun toggleVoiceNoteRecording() {
        if (VoiceNoteRecordingService.isRecording) {
            VoiceNoteRecordingService.stop(this)
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                // A service can't ask for a permission: open the voice screen, which does.
                open(VoiceRunActivity::class.java)
                return
            }
            VoiceNoteRecordingService.start(this)
        }
        // The service flips isRecording asynchronously; refresh the orb a moment later.
        main.postDelayed({ orb.background = orbBackground(VoiceNoteRecordingService.isRecording) }, 200)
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

    private fun ValueAnimator.doOnEnd(block: () -> Unit) {
        addListener(object : android.animation.AnimatorListenerAdapter() {
            private var cancelled = false
            override fun onAnimationCancel(animation: android.animation.Animator) {
                cancelled = true
            }

            override fun onAnimationEnd(animation: android.animation.Animator) {
                if (!cancelled) block()
            }
        })
    }

    companion object {
        private const val CHANNEL_ID = "floating_button"
        private const val NOTIFICATION_ID = 4822
        const val ORB_DP = 58
        const val DISMISS_DP = 64
        const val EDGE_MARGIN_DP = 6
        const val PRESS_MS = 120L
        const val MENU_MS = 220L
        const val SNAP_MS = 320L
        const val TUCK_AFTER_MS = 3500L
        const val ACTIVE_ALPHA = 0.96f
        const val TUCKED_ALPHA = 0.5f

        /** Big Sur aurora: violet, pink, amber, cyan, blue (and back to violet). */
        val AURORA = intArrayOf(0xFF7B61FF.toInt(), 0xFFFF5FA2.toInt(), 0xFFFFA94D.toInt(), 0xFF3EC6FF.toInt(), 0xFF4F7BFF.toInt(), 0xFF7B61FF.toInt())
    }
}
