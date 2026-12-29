package com.shortcutalter.app.widget.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Photo widget storage: the picked image is centre-cropped to a square, scaled down and
 * saved once in the app's private files (so the widget never needs storage access), then
 * drawn with rounded corners. Small on purpose: RemoteViews bitmaps travel over binder.
 */
object WidgetPhotos {
    private const val SIZE = 640

    fun importPhoto(context: Context, widgetId: Int, uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val side = min(decoded.width, decoded.height)
        val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
        val scaled = if (side > SIZE) Bitmap.createScaledBitmap(square, SIZE, SIZE, true) else square
        val dir = File(context.filesDir, "widget_photos").apply { mkdirs() }
        val file = File(dir, "$widgetId.jpg")
        file.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        file.absolutePath
    }.getOrNull()

    fun raw(path: String): Bitmap? = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()

    /** Stands in until a photo is picked: the accent fading into the dark. */
    fun placeholder(accent: Int): Bitmap = Bitmap.createBitmap(420, 420, Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawRect(0f, 0f, 420f, 420f, Paint().apply {
            shader = android.graphics.LinearGradient(420f, 0f, 0f, 420f, accent, 0xFF17181B.toInt(), Shader.TileMode.CLAMP)
        })
    }

    fun load(path: String): Bitmap? {
        val src = raw(path) ?: return null
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        val radius = max(src.width, src.height) * 0.15f
        Canvas(out).drawRoundRect(RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), radius, radius, paint)
        return out
    }

    fun delete(path: String) {
        if (path.isNotBlank()) runCatching { File(path).delete() }
    }
}
