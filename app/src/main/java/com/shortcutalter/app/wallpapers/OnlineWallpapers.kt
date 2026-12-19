package com.shortcutalter.app.wallpapers

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** One wallpaper offered from the network: a small preview and the full image. */
data class OnlineWallpaper(
    val id: String,
    val title: String,
    val category: String,
    val thumbUrl: String,
    val imageUrl: String,
    /** A second, smaller full-size choice tried first (Wikimedia thumbnails), or null. */
    val sizedUrl: String? = null,
    val author: String = "",
    val license: String = "",
    val sourceUrl: String = "",
    val color: Int = 0xFF202020.toInt(),
)

internal object Http {
    private const val AGENT = "Wamid/1.0 (Android wallpaper gallery)"

    fun get(url: String, timeoutMs: Int = 12_000): ByteArray? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeoutMs
        c.readTimeout = timeoutMs
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", AGENT)
        try {
            if (c.responseCode !in 200..299) null else c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    fun getText(url: String): String? = get(url)?.toString(Charsets.UTF_8)
}

/**
 * Wamid's own wallpaper collection, without a server: the images and an `index.json` live
 * in the app's public GitHub repository (folder `wallpapers/`, built by
 * `tools/wallpapers/build_index.py`), and are read through jsDelivr, a free CDN that mirrors
 * GitHub, with raw.githubusercontent.com as the fallback. Adding wallpapers is a commit;
 * phones see them on the next refresh, no app update needed. The index is cached for
 * [CACHE_MS] so the gallery opens instantly and works offline.
 */
object WamidCollection {
    private const val REPO = "rayan23923-cell/shortcut_alter"
    private val bases = listOf(
        "https://cdn.jsdelivr.net/gh/$REPO@main/wallpapers/",
        "https://raw.githubusercontent.com/$REPO/main/wallpapers/",
        // Until these branches are merged into main, the collection lives on them.
        "https://raw.githubusercontent.com/$REPO/claude/glass-redesign/wallpapers/",
        "https://raw.githubusercontent.com/$REPO/claude/project-thread-a78ugs/wallpapers/",
    )
    private const val CACHE_MS = 12 * 60 * 60 * 1000L

    suspend fun load(context: Context, arabic: Boolean, force: Boolean = false): List<OnlineWallpaper> = withContext(Dispatchers.IO) {
        val cache = File(context.cacheDir, "wallpapers/index.json")
        val cached = runCatching { JSONObject(cache.readText()) }.getOrNull()
        val fresh = cached != null && System.currentTimeMillis() - cache.lastModified() < CACHE_MS
        if (cached != null && fresh && !force) return@withContext parse(cached.getString("body"), cached.getString("base"), arabic)
        for (base in bases) {
            val body = Http.getText(base + "index.json") ?: continue
            val items = runCatching { parse(body, base, arabic) }.getOrNull() ?: continue
            if (items.isEmpty()) continue
            cache.parentFile?.mkdirs()
            runCatching { cache.writeText(JSONObject().put("base", base).put("body", body).toString()) }
            return@withContext items
        }
        // Offline: an old index still beats an empty gallery.
        cached?.let { parse(it.getString("body"), it.getString("base"), arabic) } ?: emptyList()
    }

    fun parse(body: String, base: String, arabic: Boolean): List<OnlineWallpaper> {
        val items = JSONObject(body).optJSONArray("items") ?: return emptyList()
        return List(items.length()) { i ->
            val o = items.getJSONObject(i)
            OnlineWallpaper(
                id = "wamid_" + o.getString("id"),
                title = o.optString(if (arabic) "title_ar" else "title_en"),
                category = o.optString(if (arabic) "category_ar" else "category_en", o.optString("category")),
                thumbUrl = base + o.getString("thumb"),
                imageUrl = base + o.getString("image"),
                author = o.optString("author"),
                license = o.optString("license"),
                sourceUrl = o.optString("source"),
                color = runCatching { android.graphics.Color.parseColor(o.optString("color", "#202020")) }.getOrDefault(0xFF202020.toInt()),
            )
        }
    }
}

/**
 * Wikipedia's "Picture of the day": a hand-picked, freely licensed photo every day, read
 * from Wikimedia's public feed (no key, no account). Each one carries its author and
 * licence, shown in the preview, since the licences ask for credit.
 */
object PictureOfTheDay {
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy/MM/dd")

    suspend fun recent(context: Context, days: Int = 14): List<OnlineWallpaper> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "wallpapers/potd").apply { mkdirs() }
        val today = LocalDate.now()
        // A few days at a time: Wikimedia rate-limits clients that fire many requests at once.
        (0 until days).chunked(3).flatMap { batch -> coroutineScope {
            batch.map { back ->
                async {
                    val date = today.minusDays(back.toLong())
                    val file = File(dir, date.toString() + ".json")
                    val body = file.takeIf { it.exists() && it.length() > 0 }?.readText() ?: fetch(date)?.also {
                        // Today's entry can still change; older days never do.
                        if (back > 0) runCatching { file.writeText(it) }
                    }
                    body?.let { runCatching { parse(it, date) }.getOrNull() }
                }
            }.awaitAll()
        } }.filterNotNull()
    }

    private fun fetch(date: LocalDate): String? {
        val path = dateFmt.format(date)
        return Http.getText("https://en.wikipedia.org/api/rest_v1/feed/featured/$path")
            ?: Http.getText("https://api.wikimedia.org/feed/v1/wikipedia/en/featured/$path")
    }

    fun parse(body: String, date: LocalDate): OnlineWallpaper? {
        val image = JSONObject(body).optJSONObject("image") ?: return null
        val thumb = image.optJSONObject("thumbnail")?.optString("source").orEmpty()
        val full = image.optJSONObject("image") ?: return null
        val fullUrl = full.optString("source")
        if (thumb.isEmpty() || fullUrl.isEmpty()) return null
        // The feed adds "?utm_source=..." to its links, so look at the path only.
        val path = fullUrl.substringBefore('?')
        if (!path.endsWith(".jpg", true) && !path.endsWith(".jpeg", true) && !path.endsWith(".png", true)) return null
        val width = full.optInt("width")
        // Wikimedia serves fixed thumbnail steps; 1920 px is plenty for a phone and far
        // lighter than the original, which can be tens of megabytes.
        val sized = if (width > 1920) Regex("/\\d+px-").replace(thumb, "/1920px-").takeIf { it != thumb } else null
        val artist = image.optJSONObject("artist")?.optString("text").orEmpty().let(::stripHtml)
        val license = image.optJSONObject("license")?.optString("type").orEmpty()
        val description = image.optJSONObject("description")?.optString("text").orEmpty().let(::stripHtml)
        return OnlineWallpaper(
            id = "potd_$date",
            title = description.take(80).ifBlank { image.optString("title").removePrefix("File:") },
            category = date.toString(),
            thumbUrl = thumb,
            imageUrl = fullUrl,
            sizedUrl = sized,
            author = artist,
            license = license,
            sourceUrl = image.optString("file_page"),
        )
    }

    private fun stripHtml(s: String) = s.replace(Regex("<[^>]+>"), "").replace(Regex("\\s+"), " ").trim()
}
