package com.shortcutalter.app.platform.screencapture

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.DragEvent
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.shortcutalter.app.R
import kotlin.math.abs

/**
 * iPhone-style floating screenshot preview. After Wamid takes a screenshot, a small card
 * sits in the bottom corner over every app (uses the "display over other apps" permission
 * the floating button already asks for). The user can open any app while it floats, then
 * long-press the card and drag it into that app: it is a global drag
 * ([View.DRAG_FLAG_GLOBAL]) carrying a FileProvider URI with read access granted to the
 * app that takes the drop (Android 7+). Apps that don't accept drops get the Share button.
 * Tap opens the image; swipe sideways or the close button dismisses it.
 *
 * Android doesn't let apps attach to the system's own screenshots, so this covers the
 * screenshots Wamid takes (shortcut action, floating button, assistant).
 */
object ScreenshotThumbnail {
    private val handler = Handler(Looper.getMainLooper())
    private var root: View? = null
    private var windowManager: WindowManager? = null
    private var dragging = false
    private val autoHide = Runnable { if (!dragging) dismiss() }

    fun canShow(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    /** Shows [bitmap] (already saved at [uri], a FileProvider content URI). */
    fun show(context: Context, bitmap: Bitmap, uri: Uri) {
        val app = context.applicationContext
        if (!canShow(app)) return
        handler.post { showNow(app, bitmap, uri) }
    }

    /** Removes the card (also before the next capture, so it never lands in a screenshot). */
    fun dismiss() {
        handler.removeCallbacks(autoHide)
        removeDock()
        val view = root ?: return
        root = null
        dragging = false
        runCatching { windowManager?.removeView(view) }
    }

    /** Hides the card right away from any thread; used just before a new capture. */
    fun hideNow() {
        if (Looper.myLooper() == Looper.getMainLooper()) dismiss() else handler.post { dismiss() }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showNow(context: Context, bitmap: Bitmap, uri: Uri) {
        dismiss()
        val wm = context.getSystemService(WindowManager::class.java) ?: return
        windowManager = wm
        val dm = context.resources.displayMetrics
        fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), dm).toInt()

        val thumbW = dp(THUMB_WIDTH_DP)
        val thumbH = (thumbW * bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)).toInt()
            .coerceIn(dp(80), dp(200))
        val radius = dp(14).toFloat()

        val image = ImageView(context).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) =
                    outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
            clipToOutline = true
            contentDescription = context.getString(R.string.screenshot_thumb_description)
        }
        val card = FrameLayout(context).apply {
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = GradientDrawable().apply {
                cornerRadius = radius + dp(3)
                setColor(Color.WHITE)
                setStroke(dp(1), 0x33000000)
            }
            elevation = dp(10).toFloat()
            addView(image, FrameLayout.LayoutParams(thumbW, thumbH))
        }

        fun circle(iconRes: Int, label: Int, onClick: () -> Unit) = ImageView(context).apply {
            val size = dp(34)
            setImageResource(iconRes)
            setColorFilter(Color.WHITE)
            val pad = dp(8)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xE6202124.toInt())
            }
            elevation = dp(6).toFloat()
            contentDescription = context.getString(label)
            layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(dp(4), 0, dp(4), 0) }
            setOnClickListener { onClick() }
        }

        val buttons = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(circle(R.drawable.sym_ios_share, R.string.screenshot_thumb_share) {
                dismiss()
                share(context, uri)
            })
            addView(circle(R.drawable.sym_close, R.string.screenshot_thumb_close) { dismiss() })
        }

        val column = LinearLayout(context).apply {
            isMotionEventSplittingEnabled = true
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(card)
            addView(buttons, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) })
        }

        // Tap = open, long-press = drag into another app, sideways swipe = dismiss.
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var moved = false
        var longPressed = false
        val startDrag = Runnable {
            longPressed = true
            startDrag(card, image, uri, context)
        }
        card.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; moved = false; longPressed = false
                    handler.removeCallbacks(autoHide)
                    handler.postDelayed(startDrag, ViewConfiguration.getLongPressTimeout().toLong())
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(120).start()
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    if (!longPressed && (abs(dx) > slop || abs(e.rawY - downY) > slop)) {
                        moved = true
                        handler.removeCallbacks(startDrag)
                    }
                    if (moved && !longPressed) {
                        v.translationX = dx
                        v.alpha = (1f - abs(dx) / (v.width * 1.5f)).coerceIn(0.2f, 1f)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(startDrag)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    val dx = e.rawX - downX
                    when {
                        longPressed -> Unit
                        moved && abs(dx) > v.width / 3 -> dismiss()
                        moved -> v.animate().translationX(0f).alpha(1f).setDuration(150).start()
                        e.actionMasked == MotionEvent.ACTION_UP -> { dismiss(); open(context, uri) }
                    }
                    if (!longPressed) scheduleAutoHide()
                }
            }
            true
        }
        // The drag's lifecycle comes back to the view that started it (global drags too).
        card.setOnDragListener { _, event ->
            if (event.action == DragEvent.ACTION_DRAG_ENDED) {
                dragging = false
                card.alpha = 1f
                if (event.result) dismiss() else scheduleAutoHide()
            }
            true
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            // SPLIT_TOUCH: while one finger holds the card, a second finger must still reach
            // the app/launcher underneath (open the target app, swipe home), as on iPhone.
            // Without it every later finger is routed to this window and the screen "freezes".
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            x = dp(8)
            y = dp(96)
            windowAnimations = android.R.style.Animation_Toast
        }
        try {
            wm.addView(column, params)
            root = column
            scheduleAutoHide()
        } catch (e: Exception) {
            root = null
        }
    }

    private fun scheduleAutoHide() {
        handler.removeCallbacks(autoHide)
        handler.postDelayed(autoHide, AUTO_HIDE_MS)
    }

    /**
     * Android gives the whole touch stream to a running drag, so unlike iPhone a second
     * finger can't open another app mid-drag. Instead a dock of apps appears at the top
     * while dragging (spring-loaded, like iPad folders): hover over an app for a moment
     * to open it under your finger and drop into it, or drop straight onto the icon to
     * send the screenshot to that app.
     */
    private fun startDrag(card: View, image: View, uri: Uri, context: Context) {
        val dock = buildDock(context, uri)
        if (dock != null) {
            // The dock window must exist before the drag starts to receive its events.
            dock.viewTreeObserver.addOnGlobalLayoutListener(object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    dock.viewTreeObserver.removeOnGlobalLayoutListener(this)
                    handler.post { beginDrag(card, image, uri, context) }
                }
            })
        } else {
            beginDrag(card, image, uri, context)
        }
    }

    private fun beginDrag(card: View, image: View, uri: Uri, context: Context) {
        val clip = ClipData.newUri(context.contentResolver, "Screenshot", uri)
        val flags = View.DRAG_FLAG_GLOBAL or View.DRAG_FLAG_GLOBAL_URI_READ or View.DRAG_FLAG_OPAQUE
        val started = runCatching {
            image.startDragAndDrop(clip, View.DragShadowBuilder(image), null, flags)
        }.getOrDefault(false)
        if (started) {
            dragging = true
            card.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            card.alpha = 0.4f
            handler.removeCallbacks(autoHide)
        } else {
            // The system refused the drag: offer sharing instead.
            removeDock()
            dismiss()
            share(context, uri)
        }
    }

    private var dockView: View? = null

    private fun removeDock() {
        val v = dockView ?: return
        dockView = null
        runCatching { windowManager?.removeView(v) }
    }

    private fun shareTargets(context: Context): List<android.content.pm.ResolveInfo> {
        val pm = context.packageManager
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
        val all = runCatching { pm.queryIntentActivities(send, 0) }.getOrDefault(emptyList())
            .filter { it.activityInfo.packageName != context.packageName }
            .filter { pm.getLaunchIntentForPackage(it.activityInfo.packageName) != null }
            .distinctBy { it.activityInfo.packageName }
        return all.sortedBy { info ->
            PREFERRED.indexOf(info.activityInfo.packageName).let { if (it < 0) PREFERRED.size else it }
        }.take(DOCK_SIZE)
    }

    private fun buildDock(context: Context, uri: Uri): View? {
        removeDock()
        val wm = windowManager ?: return null
        val targets = shareTargets(context)
        if (targets.isEmpty()) return null
        val dm = context.resources.displayMetrics
        fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), dm).toInt()
        val pm = context.packageManager

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(26).toFloat()
                setColor(0xD9202124.toInt())
            }
            elevation = dp(8).toFloat()
        }
        for (info in targets) {
            val pkg = info.activityInfo.packageName
            val icon = ImageView(context).apply {
                setImageDrawable(runCatching { pm.getApplicationIcon(pkg) }.getOrNull())
                contentDescription = info.loadLabel(pm)
                val pad = dp(6)
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { setMargins(dp(3), 0, dp(3), 0) }
            }
            val springOpen = Runnable {
                icon.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                pm.getLaunchIntentForPackage(pkg)?.let {
                    runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            icon.setOnDragListener { v, e ->
                when (e.action) {
                    DragEvent.ACTION_DRAG_STARTED -> true
                    DragEvent.ACTION_DRAG_ENTERED -> {
                        v.animate().scaleX(1.25f).scaleY(1.25f).setDuration(120).start()
                        handler.postDelayed(springOpen, SPRING_MS)
                        true
                    }
                    DragEvent.ACTION_DRAG_EXITED -> {
                        handler.removeCallbacks(springOpen)
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                        true
                    }
                    DragEvent.ACTION_DROP -> {
                        handler.removeCallbacks(springOpen)
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("image/png")
                            .setClassName(pkg, info.activityInfo.name)
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        send.clipData = ClipData.newRawUri("Screenshot", uri)
                        runCatching { context.startActivity(send) }.isSuccess
                    }
                    DragEvent.ACTION_DRAG_ENDED -> {
                        handler.removeCallbacks(springOpen)
                        handler.post { removeDock() }
                        true
                    }
                    else -> true
                }
            }
            row.addView(icon)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(56)
            windowAnimations = android.R.style.Animation_Toast
        }
        return try {
            wm.addView(row, params)
            dockView = row
            row
        } catch (e: Exception) {
            null
        }
    }

    private fun share(context: Context, uri: Uri) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("Screenshot", uri)
        runCatching {
            context.startActivity(
                Intent.createChooser(send, context.getString(R.string.screenshot_thumb_share))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
        }
    }

    private fun open(context: Context, uri: Uri) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "image/png")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
        }
    }

    private const val THUMB_WIDTH_DP = 96
    private const val DOCK_SIZE = 5
    // Hover time over a dock icon before that app opens under the drag.
    private const val SPRING_MS = 650L
    private val PREFERRED = listOf(
        "com.whatsapp", "org.telegram.messenger", "com.google.android.apps.messaging",
        "com.google.android.gm", "com.google.android.keep", "com.instagram.android",
        "com.facebook.orca", "com.snapchat.android", "com.samsung.android.messaging",
        "com.whatsapp.w4b", "com.viber.voip", "com.google.android.apps.docs",
    )
    // Long enough to open the target app with the card still floating, as the drag needs.
    private const val AUTO_HIDE_MS = 45_000L
}
