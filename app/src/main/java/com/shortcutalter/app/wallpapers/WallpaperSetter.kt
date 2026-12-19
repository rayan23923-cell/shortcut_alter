package com.shortcutalter.app.wallpapers

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/** Where a wallpaper goes. */
enum class WallTarget(val flags: Int) {
    HOME(WallpaperManager.FLAG_SYSTEM),
    LOCK(WallpaperManager.FLAG_LOCK),
    BOTH(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/** Where the lock-screen text sits. */
enum class LockTextPosition(val fraction: Float) { TOP(0.36f), MIDDLE(0.55f), BOTTOM(0.80f) }

/** Text drawn into a lock-screen wallpaper (Android has no API to set the lock message). */
data class LockText(
    val text: String,
    val typeface: Typeface,
    val color: Int = 0xFFFFFFFF.toInt(),
    /** Fraction of the screen width the text height is based on. */
    val size: Float = 0.075f,
    val position: LockTextPosition = LockTextPosition.BOTTOM,
    val shadow: Boolean = true,
)

object WallpaperSetter {
    @Suppress("DEPRECATION")
    fun screenSize(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
            m.widthPixels to m.heightPixels
        }
    }

    /** Downloads and decodes [wallpaper] at about screen size, or null if it failed. */
    suspend fun download(context: Context, wallpaper: OnlineWallpaper): Bitmap? = withContext(Dispatchers.IO) {
        val (w, h) = screenSize(context)
        // Same cache as the preview, so the image shown is the one that gets set.
        listOfNotNull(wallpaper.sizedUrl, wallpaper.imageUrl).firstNotNullOfOrNull { url ->
            ThumbLoader.load(context, url, maxOf(w, h))
        }
    }

    suspend fun decodeUri(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val (w, h) = screenSize(context)
        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()?.let { decodeSampled(it, w, h) }
    }

    private fun decodeSampled(bytes: ByteArray, w: Int, h: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** [src] scaled to cover [w]x[h] and centre-cropped. */
    fun cover(src: Bitmap, w: Int, h: Int): Bitmap {
        if (src.width == w && src.height == h) return src
        val scale = max(w / src.width.toFloat(), h / src.height.toFloat())
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val m = Matrix().apply {
            postScale(scale, scale)
            postTranslate((w - src.width * scale) / 2f, (h - src.height * scale) / 2f)
        }
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** A copy of [base] (already screen-sized) with [text] drawn in, centred. */
    fun withLockText(base: Bitmap, text: LockText): Bitmap {
        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        if (text.text.isBlank()) return out
        val c = Canvas(out)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = text.typeface
            color = text.color
            textSize = out.width * text.size
            if (text.shadow) setShadowLayer(textSize * 0.12f, 0f, textSize * 0.04f, 0x99000000.toInt())
        }
        val width = (out.width * 0.84f).toInt()
        val layout = StaticLayout.Builder.obtain(text.text, 0, text.text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.1f)
            .setIncludePad(true)
            .build()
        val top = out.height * text.position.fraction - layout.height / 2f
        c.save()
        c.translate((out.width - width) / 2f, top)
        layout.draw(c)
        c.restore()
        return out
    }

    /** Blocking: call off the main thread. */
    fun set(context: Context, bitmap: Bitmap, target: WallTarget): Boolean = runCatching {
        val (w, h) = screenSize(context)
        WallpaperManager.getInstance(context).setBitmap(cover(bitmap, w, h), null, true, target.flags)
    }.isSuccess
}
