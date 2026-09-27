package com.shortcutalter.app.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils

/**
 * A comic-style speech bubble shown beside the floating robot so its reply visibly "comes
 * from" the robot rather than appearing as an anonymous toast somewhere on screen.
 *
 * It lives in its own [WindowManager] overlay window instead of inside the robot's window:
 * the robot's window has a fixed, small canvas (so dragging never has to resize it), and a
 * reply of a few lines would not fit there. A separate WRAP_CONTENT window can be exactly as
 * big as the text needs and can sit above or below the robot wherever there is room.
 *
 * Plain [View]s for the same reason as [FloatingButtonService]: a Service has no lifecycle
 * owner to host Compose.
 *
 * Threading: every method must be called on the main thread. [WindowManager] views are
 * owned by the thread that added them, and the auto-hide timer posts to the main looper.
 */
class RobotReplyBubble(
    private val context: Context,
    private val windowManager: WindowManager,
    private val overlayType: Int,
) {
    /** Called with true when the bubble appears and false when it goes away (so the robot can "talk"). */
    var onVisibilityChanged: ((Boolean) -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val hideRunnable = Runnable { hide() }

    /** Created lazily so a user who never gets a reply never pays for the views. */
    private var bubbleView: BubbleView? = null

    /** Whether the view is currently attached to the WindowManager (including while fading out). */
    private var attached = false

    /** Logical visibility as reported to [onVisibilityChanged]; false as soon as a hide starts. */
    private var visible = false

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType,
        // LAYOUT_IN_SCREEN makes x/y true screen coordinates, matching the
        // getLocationOnScreen() values the anchor is given in; NO_LIMITS lets the bubble
        // sit near the status bar without the system nudging it.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
    }

    /**
     * Shows [text] in a bubble pointing at the robot. Calling this while a bubble is already
     * visible replaces the text, repositions it and restarts the auto-hide timer rather than
     * stacking a second bubble.
     *
     * anchor* = the robot's on-screen rect in px (x,y = top-left in screen coordinates).
     *
     * Main thread only.
     */
    fun show(
        text: String,
        anchorX: Int,
        anchorY: Int,
        anchorWidth: Int,
        anchorHeight: Int,
        style: RobotStyle,
        durationMs: Long = defaultDurationFor(text),
    ) {
        handler.removeCallbacks(hideRunnable)
        val view = bubbleView ?: BubbleView(context).also { v ->
            v.setOnClickListener { hide() }
            bubbleView = v
        }
        // Cancelling also drops a pending fade-out's end action, so a bubble that was
        // mid-dismissal is revived instead of being removed right after we update it.
        view.animate().cancel()
        view.applyStyle(style)
        view.text.text = text

        val metrics = context.resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels
        val margin = dp(SCREEN_MARGIN_DP)
        val gap = dp(ANCHOR_GAP_DP)

        // Tail height is the same on either side, so one measurement serves both placements.
        view.setTailOnBottom(true)
        val maxW = minOf(dp(MAX_WIDTH_DP), screenW - 2 * margin).coerceAtLeast(dp(MIN_WIDTH_DP))
        view.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val bw = view.measuredWidth
        val bh = view.measuredHeight

        val anchorCenterX = anchorX + anchorWidth / 2
        val aboveY = anchorY - gap - bh
        val placeAbove = aboveY >= margin || anchorY + anchorHeight + gap + bh > screenH - margin &&
            // Neither side fits fully: pick whichever side has more room.
            anchorY > screenH - (anchorY + anchorHeight)
        view.setTailOnBottom(placeAbove)

        val rawY = if (placeAbove) aboveY else anchorY + anchorHeight + gap
        val y = rawY.coerceIn(margin, (screenH - margin - bh).coerceAtLeast(margin))
        val x = (anchorCenterX - bw / 2).coerceIn(margin, (screenW - margin - bw).coerceAtLeast(margin))
        view.setTailX((anchorCenterX - x).toFloat())

        params.x = x
        params.y = y

        if (!attached) {
            view.pivotX = (anchorCenterX - x).toFloat().coerceIn(0f, bw.toFloat())
            view.pivotY = if (placeAbove) bh.toFloat() else 0f
            view.scaleX = APPEAR_SCALE
            view.scaleY = APPEAR_SCALE
            view.alpha = 0f
            attached = runCatching { windowManager.addView(view, params) }.isSuccess
            if (!attached) return
        } else {
            runCatching { windowManager.updateViewLayout(view, params) }
        }
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(APPEAR_MS)
            .start()

        if (!visible) {
            visible = true
            onVisibilityChanged?.invoke(true)
        }
        handler.postDelayed(hideRunnable, durationMs)
    }

    /** Fades the bubble out and removes its window. No-op if nothing is shown. Main thread only. */
    fun hide() {
        handler.removeCallbacks(hideRunnable)
        val view = bubbleView ?: return
        if (!attached) return
        if (visible) {
            visible = false
            onVisibilityChanged?.invoke(false)
        }
        view.animate().cancel()
        view.animate()
            .alpha(0f)
            .setDuration(DISAPPEAR_MS)
            .withEndAction { removeNow() }
            .start()
    }

    /**
     * Removes the bubble immediately, without animation, and stops the timer. Call from the
     * host's onDestroy so no window outlives the service. Main thread only.
     */
    fun release() {
        handler.removeCallbacks(hideRunnable)
        bubbleView?.animate()?.cancel()
        removeNow()
        if (visible) {
            visible = false
            onVisibilityChanged?.invoke(false)
        }
        bubbleView = null
    }

    private fun removeNow() {
        val view = bubbleView ?: return
        if (attached) {
            runCatching { windowManager.removeView(view) }
            attached = false
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics,
    ).toInt()

    /**
     * Rounded card + triangular tail drawn as a single path, so the outline flows around the
     * tail without a seam. The tail side gets extra padding so the text never overlaps it.
     */
    @SuppressLint("ViewConstructor")
    private class BubbleView(context: Context) : FrameLayout(context) {
        private val density = context.resources.displayMetrics.density
        private val radius = 16f * density
        private val tailHalfW = 9f * density
        private val tailH = TAIL_HEIGHT_DP * density
        private val strokeW = 2f * density
        private val pad = (PADDING_DP * density).toInt()

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeJoin = Paint.Join.ROUND
        }
        private val path = Path()
        private val tailPath = Path()
        private val rect = RectF()

        private var tailOnBottom = true
        private var tailX = 0f

        val text: TextView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            // FIRST_STRONG lets an Arabic reply lay out right-to-left and an English one
            // left-to-right regardless of the device locale.
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            textAlignment = View.TEXT_ALIGNMENT_TEXT_START
            maxLines = MAX_LINES
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(0f, 1.1f)
        }

        init {
            setWillNotDraw(false)
            // A very short reply ("Hi") would otherwise give a card narrower than its two
            // rounded corners plus the tail base, pushing the tail over a corner.
            minimumWidth = (2f * radius + 2f * tailHalfW + 2f * strokeW).toInt()
            addView(
                text,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
            )
            applyPadding()
        }

        /**
         * The card stays near-white with dark text in every style so the reply is always
         * legible for young and old users alike; the style's head color only tints the card
         * faintly and colors the outline, which is what ties the bubble to that robot.
         */
        fun applyStyle(style: RobotStyle) {
            val outline = if (ColorUtils.calculateLuminance(style.head) > 0.7) {
                // Very light heads (white, pastel) would vanish against the card: darken.
                ColorUtils.blendARGB(style.head, Color.BLACK, 0.45f)
            } else {
                ColorUtils.blendARGB(style.head, Color.BLACK, 0.1f)
            }
            strokePaint.color = outline or OPAQUE
            fillPaint.color = ColorUtils.blendARGB(Color.WHITE, style.head or OPAQUE, 0.06f)
            text.setTextColor(TEXT_COLOR)
            invalidate()
        }

        fun setTailOnBottom(bottom: Boolean) {
            if (tailOnBottom == bottom) return
            tailOnBottom = bottom
            applyPadding()
        }

        fun setTailX(x: Float) {
            tailX = x
            invalidate()
        }

        private fun applyPadding() {
            val tail = tailH.toInt()
            setPadding(
                pad,
                pad + if (tailOnBottom) 0 else tail,
                pad,
                pad + if (tailOnBottom) tail else 0,
            )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val inset = strokeW / 2f
            val top = if (tailOnBottom) inset else tailH + inset
            val bottom = if (tailOnBottom) h - tailH - inset else h - inset
            rect.set(inset, top, w - inset, bottom)

            // Keep the tail's base on the straight edge (not over a rounded corner); its tip
            // still aims at the robot even when the card was clamped away from it.
            val minBase = rect.left + radius + tailHalfW
            val maxBase = rect.right - radius - tailHalfW
            val base = if (minBase <= maxBase) tailX.coerceIn(minBase, maxBase) else w / 2f
            val tipMin = rect.left + radius / 2f
            val tipMax = rect.right - radius / 2f
            // Guarded: coerceIn throws when min > max, which a degenerate width could cause.
            val tip = if (tipMin <= tipMax) tailX.coerceIn(tipMin, tipMax) else w / 2f

            path.reset()
            path.addRoundRect(rect, radius, radius, Path.Direction.CW)
            // Reused field rather than a new Path per draw: onDraw runs on every invalidate
            // (restyle, tail move) and should not allocate.
            val tail = tailPath
            tail.reset()
            if (tailOnBottom) {
                // Start slightly inside the card so the union has no hairline gap.
                tail.moveTo(base - tailHalfW, rect.bottom - strokeW)
                tail.lineTo(tip, h - inset)
                tail.lineTo(base + tailHalfW, rect.bottom - strokeW)
            } else {
                tail.moveTo(base - tailHalfW, rect.top + strokeW)
                tail.lineTo(tip, inset)
                tail.lineTo(base + tailHalfW, rect.top + strokeW)
            }
            tail.close()
            path.op(tail, Path.Op.UNION)

            canvas.drawPath(path, fillPaint)
            canvas.drawPath(path, strokePaint)
        }
    }

    companion object {
        /** ~2.5s base plus reading time per character, clamped so short replies don't flash and long ones don't linger. */
        fun defaultDurationFor(text: String): Long =
            (BASE_DURATION_MS + PER_CHAR_MS * text.length).coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)

        private const val BASE_DURATION_MS = 2_500L
        private const val PER_CHAR_MS = 60L
        private const val MIN_DURATION_MS = 3_000L
        private const val MAX_DURATION_MS = 10_000L

        private const val MAX_WIDTH_DP = 240
        private const val MIN_WIDTH_DP = 120
        private const val PADDING_DP = 12
        private const val TAIL_HEIGHT_DP = 8f
        private const val SCREEN_MARGIN_DP = 8
        private const val ANCHOR_GAP_DP = 2
        private const val MAX_LINES = 6

        private const val APPEAR_SCALE = 0.85f
        private const val APPEAR_MS = 160L
        private const val DISAPPEAR_MS = 180L

        private const val OPAQUE = 0xFF000000.toInt()
        private const val TEXT_COLOR = 0xFF1F2328.toInt()
    }
}
