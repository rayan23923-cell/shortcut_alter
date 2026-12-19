package com.shortcutalter.core

import com.shortcutalter.core.voice.AppSearchCommand
import com.shortcutalter.core.voice.ContextualCommandParser.parse
import com.shortcutalter.core.voice.SearchApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContextualCommandParserTest {
    private fun yt(q: String) = AppSearchCommand(SearchApp.YOUTUBE, q)

    @Test fun iraqiYoutubeOnTopic() {
        assertEquals(yt("الصيصان"), parse("افتح يوتيوب على الصيصان"))
        assertEquals(yt("الصيصان"), parse("افتحلي اليوتيوب ع الصيصان"))
        assertEquals(yt("الصيصان"), parse("افتح اليوتيوب عالصيصان"))
        assertEquals(yt("الصيصان"), parse("افتح YouTube على الصيصان"))
        assertEquals(yt("طبخ دولمة"), parse("شغل يوتيوب طبخ دولمة"))
    }

    @Test fun queryBeforeApp() {
        assertEquals(yt("الصيصان"), parse("دورلي على الصيصان باليوتيوب"))
        assertEquals(yt("اغنية فيروز"), parse("شغل اغنية فيروز على يوتيوب"))
        assertEquals(yt("cute cats"), parse("search cute cats on youtube"))
    }

    @Test fun otherApps() {
        assertEquals(AppSearchCommand(SearchApp.MAPS, "مطعم قريب"), parse("افتح خرائط كوكل على مطعم قريب"))
        assertEquals(AppSearchCommand(SearchApp.SPOTIFY, "كاظم الساهر"), parse("شغل سبوتيفاي على كاظم الساهر"))
        assertEquals(AppSearchCommand(SearchApp.GOOGLE, "سعر الدولار"), parse("ابحث في جوجل عن سعر الدولار"))
        assertEquals(AppSearchCommand(SearchApp.PLAY_STORE, "واتساب"), parse("افتح المتجر على واتساب"))
        assertEquals(AppSearchCommand(SearchApp.TIKTOK, "وصفات"), parse("دور بالتيك توك على وصفات"))
    }

    @Test fun appOnlyOpensApp() {
        assertEquals(yt(""), parse("افتح يوتيوب"))
        assertEquals(yt(""), parse("ممكن تفتحلي اليوتيوب"))
        assertEquals(yt("الصيصان"), parse("ممكن تفتحلي اليوتيوب على الصيصان"))
    }

    @Test fun navigation() {
        val c = parse("وديني على المنصور مول")!!
        assertEquals(SearchApp.MAPS, c.app)
        assertEquals("المنصور مول", c.query)
        assertTrue(c.navigate)
    }

    @Test fun ignoresUnrelatedSentences() {
        assertNull(parse("شغل الواي فاي"))
        assertNull(parse("اغلق يوتيوب"))
        assertNull(parse("كم الساعة"))
        assertNull(parse(""))
    }

    @Test fun buildsUrls() {
        assertEquals("https://www.youtube.com/results?search_query=%D8%B5%D9%8A%D8%B5%D8%A7%D9%86", SearchApp.YOUTUBE.webUrl("صيصان"))
        assertEquals("spotify:search:a%20b", SearchApp.SPOTIFY.appUrl("a b"))
    }
}
