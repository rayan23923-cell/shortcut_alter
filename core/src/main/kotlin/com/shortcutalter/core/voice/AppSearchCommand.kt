package com.shortcutalter.core.voice

import java.net.URLEncoder

/**
 * An app the voice assistant can open straight onto its search results.
 * [packageName] is the app's own package (tried first); [webSearch] is the
 * https fallback used when the app isn't installed or refuses the intent.
 */
enum class SearchApp(
    val packageName: String?,
    /** Spoken/written names, already normalised (see [ContextualCommandParser.normalize]), without "ال". */
    val aliases: List<String>,
    private val webSearch: String,
    private val appUri: String? = null,
) {
    YOUTUBE(
        "com.google.android.youtube",
        listOf("يوتيوب", "يوتوب", "يوتيب", "يوتيوپ", "يويتوب", "youtube", "you tube", "يو تيوب"),
        "https://www.youtube.com/results?search_query=%s",
    ),
    GOOGLE(
        "com.google.android.googlequicksearchbox",
        listOf("كوكل", "جوجل", "غوغل", "قوقل", "كوغل", "جوغل", "google", "گوگل", "متصفح", "النت", "انترنت", "الانترنت"),
        "https://www.google.com/search?q=%s",
    ),
    MAPS(
        "com.google.android.apps.maps",
        listOf(
            "خرائط", "خريطه", "خرايط", "الخرائط", "خرائط كوكل", "خرائط جوجل", "خرائط غوغل", "خرائط قوقل",
            "كوكل ماب", "كوكل مابس", "جوجل ماب", "جوجل مابس", "ماب", "مابس", "maps", "google maps", "map",
        ),
        "https://www.google.com/maps/search/?api=1&query=%s",
        "geo:0,0?q=%s",
    ),
    SPOTIFY(
        "com.spotify.music",
        listOf("سبوتيفاي", "سبوتفاي", "سبوتيفي", "سپوتيفاي", "spotify"),
        "https://open.spotify.com/search/%s",
        "spotify:search:%s",
    ),
    ANGHAMI(
        "com.anghami",
        listOf("انغامي", "أنغامي", "نغامي", "anghami"),
        "https://play.anghami.com/search/%s",
    ),
    SOUNDCLOUD(
        "com.soundcloud.android",
        listOf("ساوند كلاود", "ساوندكلاود", "soundcloud", "sound cloud"),
        "https://soundcloud.com/search?q=%s",
    ),
    TIKTOK(
        "com.zhiliaoapp.musically",
        listOf("تيك توك", "تيكتوك", "تك توك", "تكتوك", "tiktok", "tik tok"),
        "https://www.tiktok.com/search?q=%s",
    ),
    INSTAGRAM(
        "com.instagram.android",
        listOf("انستا", "انستغرام", "انستكرام", "انستجرام", "انستقرام", "instagram", "insta"),
        "https://www.instagram.com/explore/search/keyword/?q=%s",
    ),
    X(
        "com.twitter.android",
        listOf("تويتر", "اكس", "twitter", "x"),
        "https://x.com/search?q=%s",
    ),
    FACEBOOK(
        "com.facebook.katana",
        listOf("فيسبوك", "فيس بوك", "فيس", "فيسبوك لايت", "facebook", "fb"),
        "https://www.facebook.com/search/top?q=%s",
    ),
    PLAY_STORE(
        "com.android.vending",
        listOf("بلي ستور", "بلاي ستور", "متجر بلي", "متجر بلاي", "كوكل بلي", "جوجل بلاي", "قوقل بلاي", "المتجر", "متجر", "play store", "google play"),
        "https://play.google.com/store/search?q=%s&c=apps",
        "market://search?q=%s&c=apps",
    ),
    WIKIPEDIA(
        "org.wikipedia",
        listOf("ويكيبيديا", "ويكبيديا", "ويكي", "wikipedia", "wiki"),
        "https://ar.wikipedia.org/w/index.php?search=%s",
    ),
    NETFLIX(
        "com.netflix.mediaclient",
        listOf("نتفلكس", "نتفليكس", "netflix"),
        "https://www.netflix.com/search?q=%s",
    ),
    AMAZON(
        "com.amazon.mShop.android.shopping",
        listOf("امازون", "أمازون", "amazon"),
        "https://www.amazon.com/s?k=%s",
    ),
    ;

    fun webUrl(query: String): String = webSearch.format(encode(query))

    /** The app's own search URI, if it has one (null: open [webUrl] in the app instead). */
    fun appUrl(query: String): String? = appUri?.format(encode(query))

    private fun encode(q: String) = URLEncoder.encode(q.trim(), "UTF-8").replace("+", "%20")
}

/**
 * "افتح يوتيوب على الصيصان" → [SearchApp.YOUTUBE] + "الصيصان". A spoken request is split into
 * an optional verb (open / play / search, in many dialects), an app name, and whatever the user
 * wants inside that app; both orders work ("دورلي على الصيصان باليوتيوب", "search cats on youtube").
 * [query] is empty when only the app was named ("افتح يوتيوب"): the caller just opens the app.
 * [navigate] is set for "ودّيني على ..." style requests that want directions, not a search.
 */
data class AppSearchCommand(val app: SearchApp, val query: String, val navigate: Boolean = false)

object ContextualCommandParser {

    private val VERBS = setOf(
        "افتح", "فتح", "افتحلي", "تفتح", "تفتحلي", "تشغل", "تشغللي", "تشغلي", "تدور", "تدورلي", "تبحث", "تبحثلي", "تطلعلي", "فتحلي", "افتحي", "افتحيلي", "افتحو", "افتحوا", "افتحه", "اتفتح",
        "شغل", "شغلي", "شغللي", "شغليلي", "شغلو", "تشغيل", "شغلنا", "شغلها",
        "ابحث", "بحث", "ابحثلي", "ابحثي", "ابحثيلي", "دور", "دورلي", "دوري", "ادور", "دوريلي", "دورولي", "فتش", "فتشلي", "ابحثو",
        "اريد", "ابي", "ابغي", "بدي", "عايز", "عاوز", "حابب", "ودي", "اريدك", "ابيك",
        "جيب", "جيبلي", "هات", "هاتلي", "هاتيلي", "طلع", "طلعلي", "طلعي", "اعرض", "اعرضلي", "وريني", "ورني", "فرجيني", "شوفلي", "شوف", "شوفي",
        "اكتب", "اكتبلي", "اسمعني", "سمعني", "خليني", "اسمع", "اتفرج", "نشوف", "ادخل", "دخلني", "روح", "روحلي",
        "open", "play", "search", "find", "show", "launch", "start", "watch", "listen", "look", "go",
    )
    private val NAV_VERBS = setOf(
        "وديني", "ودني", "وصلني", "خذني", "اخذني", "وجهني", "دلني", "طريق", "navigate", "directions", "take",
    )
    private val FILLERS = setOf(
        "لي", "الي", "إلي", "لو", "سمحت", "سمحتي", "ممكن", "رجاء", "رجاءا", "من", "فضلك", "يا", "وميض", "هلا",
        "تطبيق", "التطبيق", "برنامج", "البرنامج", "app", "application",
        "please", "can", "you", "could", "hey", "me", "up", "to", "the", "a", "an", "for",
    )

    /** Joins the app name to the request: "افتح يوتيوب [على] الصيصان". */
    private val CONNECTORS = setOf(
        "على", "ع", "عن", "علي", "في", "فى", "ب", "بي", "حول", "بخصوص", "من", "ال", "و", "اله", "الها", "له",
        "for", "about", "on", "in", "at", "with",
        "وابحث", "ابحث", "ودور", "دور", "وشغل", "شغل", "واكتب", "اكتب", "وافتح", "وطلع", "وطلعلي", "ودورلي", "وابحثلي",
        "search", "find", "play", "and",
    )
    /** Prefixes glued to an app name: باليوتيوب، عاليوتيوب، بيوتيوب، فاليوتيوب، واليوتيوب، لليوتيوب. */
    private val APP_PREFIXES = listOf("بال", "عال", "فال", "وال", "لل", "وب", "ال", "ب", "ع", "ف", "ل", "و")

    private val aliasIndex: List<Pair<List<String>, SearchApp>> by lazy {
        SearchApp.entries.flatMap { app -> app.aliases.map { normalize(it).split(' ') to app } }
            .sortedByDescending { it.first.size }
    }

    fun normalize(text: String): String = text.lowercase()
        .replace(Regex("[\\u064B-\\u0652\\u0670\\u0640]"), "")
        .replace(Regex("[أإآٱ]"), "ا")
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .replace('ؤ', 'و')
        .replace('ئ', 'ي')
        .replace('گ', 'ك')
        .replace('ڤ', 'ف')
        .replace('پ', 'ب')
        .replace(Regex("[،,.!?؟:;\"«»]"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")

    fun parse(text: String): AppSearchCommand? {
        val original = text.replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
            .replace(Regex("[،,.!?؟:;\"«»]"), " ").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (original.isEmpty()) return null
        val norm = original.map { normalize(it) }

        var i = 0
        var sawVerb = false
        var nav = false
        while (i < norm.size) {
            val t = norm[i]
            when {
                t in VERBS || t.removePrefix("و") in VERBS -> sawVerb = true
                t in NAV_VERBS -> { sawVerb = true; nav = true }
                t in FILLERS -> Unit
                else -> break
            }
            i++
        }

        val hit = findApp(norm, i)
        if (hit == null) {
            if (!nav) return null
            val dest = trimConnectors(original.subList(i, original.size), norm.subList(i, norm.size), leading = true)
            return if (dest.isBlank()) null else AppSearchCommand(SearchApp.MAPS, dest, navigate = true)
        }
        val (start, end, app, prefixed) = hit
        // Without a verb the app must come first ("يوتيوب الصيصان") or be marked by a
        // preposition ("الصيصان على يوتيوب", "الصيصان باليوتيوب") — otherwise an app name that
        // merely appears in a sentence ("اغلق يوتيوب") must not turn into a search.
        val prepBefore = start > i && norm[start - 1] in setOf("على", "ع", "في", "ب", "بال", "on", "in")
        if (!sawVerb && start != i && !prefixed && !prepBefore) return null

        val before = trimConnectors(original.subList(i, start), norm.subList(i, start), leading = true, trailing = true)
        val after = trimConnectors(original.subList(end, original.size), norm.subList(end, norm.size), leading = true)
        val query = listOf(before, after).filter { it.isNotBlank() }.joinToString(" ")
        return AppSearchCommand(app, query, navigate = nav && app == SearchApp.MAPS)
    }

    private data class Hit(val start: Int, val end: Int, val app: SearchApp, val prefixed: Boolean)

    private fun findApp(norm: List<String>, from: Int): Hit? {
        for (s in from until norm.size) {
            for ((words, app) in aliasIndex) {
                if (s + words.size > norm.size) continue
                val first = norm[s]
                val firstMatch = when {
                    first == words[0] -> false
                    first == "ال" + words[0] -> false
                    else -> APP_PREFIXES.firstOrNull { p -> first.startsWith(p) && first.removePrefix(p).let { it == words[0] || it == "ال" + words[0] } }
                        ?.let { true } ?: continue
                }
                var ok = true
                for (k in 1 until words.size) if (norm[s + k] != words[k] && norm[s + k] != "ال" + words[k]) { ok = false; break }
                if (!ok) continue
                // Single-letter Latin aliases ("x") only count right after a verb, never mid-query.
                if (words.size == 1 && words[0].length == 1 && s != from) continue
                return Hit(s, s + words.size, app, firstMatch)
            }
        }
        return null
    }

    private fun trimConnectors(orig: List<String>, norm: List<String>, leading: Boolean, trailing: Boolean = false): String {
        var a = 0
        var b = norm.size
        if (leading) while (a < b && (norm[a] in CONNECTORS || norm[a] in FILLERS)) a++
        if (trailing) while (b > a && (norm[b - 1] in CONNECTORS || norm[b - 1] in FILLERS)) b--
        if (a >= b) return ""
        val words = orig.subList(a, b).toMutableList()
        // "عالصيصان" → "الصيصان" (Iraqi/Levantine "ع" glued to the next word).
        if (leading && norm[a].startsWith("عال") && norm[a].length > 4) words[0] = words[0].drop(1)
        return words.joinToString(" ")
    }
}
