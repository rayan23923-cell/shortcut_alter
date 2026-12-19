package com.shortcutalter.app.wallpapers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Downloads wallpaper previews with Wamid's own User-Agent (Wikimedia refuses generic
 * HTTP-library agents), a few at a time with one retry, and keeps them on disk so the
 * gallery opens instantly the next time and works offline.
 */
object ThumbLoader {
    private val gate = Semaphore(4)

    suspend fun load(context: Context, url: String, maxSide: Int = 480): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "wallpapers/img/" + hash(url) + ".bin")
        val bytes = file.takeIf { it.exists() && it.length() > 0 }?.readBytes() ?: gate.withPermit {
            (Http.get(url, 20_000) ?: run { delay(1200); Http.get(url, 20_000) })?.also {
                file.parentFile?.mkdirs()
                runCatching { file.writeBytes(it) }
            }
        } ?: return@withContext null
        decode(bytes, maxSide)
    }

    private fun decode(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
