package com.shortcutalter.app.widget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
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
    private lateinit var bubble: ImageView
    private lateinit var typeButton: ImageView
    private lateinit var sayButton: ImageView
    private lateinit var recordButton: TextView
    private var expanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        buildViews()
        try {
            windowManager.addView(root, params)
        } catch (e: Exception) {
            // "Display over other apps" was revoked after this was turned on (e.g. from
            // Settings directly, bypassing SettingsViewModel) — nothing to show, so stop
            // rather than sit here as a foreground service doing nothing.
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { windowManager.removeView(root) }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun overlayType() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    /** A round button showing one of the bundled Material Symbols icons in white. */
    private fun iconCircle(diameterDp: Int, backgroundColor: Int, iconRes: Int): ImageView {
        val size = dp(diameterDp)
        return ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val pad = size / 4
            setPadding(pad, pad, pad, pad)
            layoutParams = FrameLayout.LayoutParams(size, size)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(backgroundColor)
            }
        }
    }

    private fun circle(diameterDp: Int, backgroundColor: Int, textSizeSp: Float, label: String): TextView {
        val size = dp(diameterDp)
        return TextView(this).apply {
            text = label
            gravity = android.view.Gravity.CENTER
            textSize = textSizeSp
            setTextColor(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(size, size)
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

        root = FrameLayout(this)

        bubble = iconCircle(56, 0xE62A2D33.toInt(), R.drawable.sym_bolt).apply {
            alpha = IDLE_ALPHA
            (layoutParams as FrameLayout.LayoutParams).gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }
        typeButton = iconCircle(44, 0xFF3A3A3C.toInt(), R.drawable.sym_edit_note).apply {
            visibility = View.GONE
            (layoutParams as FrameLayout.LayoutParams).gravity = Gravity.TOP or Gravity.START
        }
        sayButton = iconCircle(44, 0xFF3A3A3C.toInt(), R.drawable.sym_mic).apply {
            visibility = View.GONE
            (layoutParams as FrameLayout.LayoutParams).gravity = Gravity.TOP or Gravity.END
        }
        recordButton = circle(40, 0xFF3A3A3C.toInt(), 16f, RECORD_IDLE_LABEL).apply {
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
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = store.x
            y = store.y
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
        var dragging = false
        var longPressTriggered = false
        val longPressHandler = Handler(Looper.getMainLooper())
        // Long-pressing the bubble jumps straight into voice mode — the same destination
        // the expand-then-tap-the-mic path reaches, but without the extra step, since
        // holding it down is the more natural "talk to it" gesture.
        val longPressRunnable = Runnable {
            longPressTriggered = true
            if (expanded) collapse()
            startActivity(Intent(this, VoiceRunActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downParamX = params.x
                    downParamY = params.y
                    dragging = false
                    longPressTriggered = false
                    longPressHandler.postDelayed(longPressRunnable, android.view.ViewConfiguration.getLongPressTimeout().toLong())
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!dragging && (abs(dx) > TOUCH_SLOP_PX || abs(dy) > TOUCH_SLOP_PX)) {
                        dragging = true
                        longPressHandler.removeCallbacks(longPressRunnable)
                    }
                    if (dragging) {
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
                        dragging -> {
                            store.x = params.x
                            store.y = params.y
                        }
                        else -> toggleExpanded()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    longPressHandler.removeCallbacks(longPressRunnable)
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleExpanded() {
        if (expanded) collapse() else expand()
    }

    private fun expand() {
        expanded = true
        refreshRecordButtonIcon()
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
        bubble.animate().alpha(IDLE_ALPHA).scaleX(1f).scaleY(1f).setDuration(ANIM_MS).start()
        typeButton.animate().alpha(0f).setDuration(ANIM_MS).withEndAction { typeButton.visibility = View.GONE }.start()
        sayButton.animate().alpha(0f).setDuration(ANIM_MS).withEndAction { sayButton.visibility = View.GONE }.start()
        recordButton.animate().alpha(0f).setDuration(ANIM_MS).withEndAction { recordButton.visibility = View.GONE }.start()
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
        recordButton.text = if (VoiceNoteRecordingService.isRecording) RECORD_ACTIVE_LABEL else RECORD_IDLE_LABEL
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

    private companion object {
        const val CHANNEL_ID = "floating_button"
        const val NOTIFICATION_ID = 4822
        const val ANIM_MS = 150L
        const val TOUCH_SLOP_PX = 12
        const val IDLE_ALPHA = 0.55f
        const val RECORD_IDLE_LABEL = "⏺"
        const val RECORD_ACTIVE_LABEL = "⏹"

        // dp. Wide/tall enough for the two 44dp corner buttons, the 40dp record button
        // between them, and the 56dp bubble below, all with a visible gap (see buildViews'
        // doc comment) — not so large that the collapsed bubble's invisible hit-rectangle
        // eats a noticeable chunk of screen.
        const val CANVAS_W = 148
        const val CANVAS_H = 116
    }

}
