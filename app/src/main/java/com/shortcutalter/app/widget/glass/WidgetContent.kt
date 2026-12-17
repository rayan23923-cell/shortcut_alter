package com.shortcutalter.app.widget.glass

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.util.Locale

/** Built-in content the widgets show when the user hasn't written their own. */
object WidgetContent {
    data class Dhikr(val text: String, val sourceAr: String, val meaningEn: String)

    /** Short, well-known adhkar and verses. One is shown per day on the quote widget. */
    val adhkar = listOf(
        Dhikr("سبحان الله وبحمده، سبحان الله العظيم", "ذكر", "Glory be to God and praise Him; glory be to God, the Most Great."),
        Dhikr("لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير", "ذكر", "There is no god but God alone; His is the dominion and the praise."),
        Dhikr("أستغفر الله وأتوب إليه", "ذكر", "I seek God's forgiveness and turn to Him."),
        Dhikr("لا حول ولا قوة إلا بالله", "ذكر", "There is no power nor strength except through God."),
        Dhikr("سبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر", "ذكر", "Glory be to God, praise be to God, there is no god but God, God is Greatest."),
        Dhikr("اللهم صلِّ وسلم على نبينا محمد", "ذكر", "O God, send blessings and peace upon our Prophet Muhammad."),
        Dhikr("اللهم إني أسألك العفو والعافية", "دعاء", "O God, I ask You for pardon and well-being."),
        Dhikr("يا حي يا قيوم برحمتك أستغيث", "دعاء", "O Ever-Living, O Sustainer, in Your mercy I seek relief."),
        Dhikr("حسبي الله لا إله إلا هو، عليه توكلت وهو رب العرش العظيم", "التوبة ١٢٩", "God is enough for me; in Him I put my trust."),
        Dhikr("ربنا آتنا في الدنيا حسنة وفي الآخرة حسنة وقنا عذاب النار", "البقرة ٢٠١", "Our Lord, give us good in this world and good in the Hereafter."),
        Dhikr("رب اشرح لي صدري ويسر لي أمري", "طه ٢٥–٢٦", "My Lord, expand my chest and ease my task for me."),
        Dhikr("رب زدني علمًا", "طه ١١٤", "My Lord, increase me in knowledge."),
        Dhikr("فإن مع العسر يسرًا", "الشرح ٥", "For indeed, with hardship comes ease."),
        Dhikr("ألا بذكر الله تطمئن القلوب", "الرعد ٢٨", "Verily, in the remembrance of God do hearts find rest."),
        Dhikr("فاذكروني أذكركم", "البقرة ١٥٢", "Remember Me, and I will remember you."),
        Dhikr("الحمد لله رب العالمين", "الفاتحة ٢", "All praise is due to God, Lord of the worlds."),
        Dhikr("ومن يتوكل على الله فهو حسبه", "الطلاق ٣", "Whoever relies upon God, He is sufficient for him."),
        Dhikr("لا يكلف الله نفسًا إلا وسعها", "البقرة ٢٨٦", "God does not burden a soul beyond what it can bear."),
        Dhikr("وقل رب ارحمهما كما ربياني صغيرًا", "الإسراء ٢٤", "My Lord, have mercy upon them as they raised me when I was small."),
        Dhikr("وتوكل على الحي الذي لا يموت", "الفرقان ٥٨", "And rely upon the Ever-Living who does not die."),
    )

    fun dhikrOfDay(date: LocalDate): Dhikr = adhkar[Math.floorMod(date.toEpochDay(), adhkar.size.toLong()).toInt()]

    private val hijriMonthsAr = listOf(
        "محرّم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوّال", "ذو القعدة", "ذو الحجة",
    )
    private val hijriMonthsEn = listOf(
        "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Akhirah",
        "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah",
    )

    data class Hijri(val day: Int, val month: Int, val year: Int) {
        fun monthName(locale: Locale): String =
            (if (locale.language == "ar") hijriMonthsAr else hijriMonthsEn)[month - 1]
    }

    /** Umm al-Qura date for [date]. Falls back to null outside the supported range. */
    fun hijri(date: LocalDate): Hijri? = runCatching {
        val h = HijrahDate.from(date)
        Hijri(h.get(ChronoField.DAY_OF_MONTH), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.YEAR))
    }.getOrNull()

    fun number(n: Int, locale: Locale = Locale.getDefault()): String = String.format(locale, "%d", n)
}

/** Where prayer times and the Qibla are computed for: a picked city, or the last known
 * device location when the user chose "my location" and granted location access. */
data class WidgetPlace(val name: String, val lat: Double, val lon: Double, val zone: ZoneId) {
    companion object {
        const val DEFAULT_CITY = "baghdad"

        fun resolve(context: Context, cityId: String): WidgetPlace {
            val arabic = Locale.getDefault().language == "ar"
            if (cityId.isBlank()) {
                lastKnown(context)?.let { (lat, lon) ->
                    val name = context.getString(com.shortcutalter.app.R.string.glass_place_my_location)
                    return WidgetPlace(name, lat, lon, ZoneId.systemDefault())
                }
            }
            val city = WidgetCities.byId(cityId) ?: WidgetCities.byId(DEFAULT_CITY)!!
            return WidgetPlace(if (arabic) city.ar else city.en, city.lat, city.lon, ZoneId.of(city.zone))
        }

        @SuppressLint("MissingPermission") // checked just above
        private fun lastKnown(context: Context): Pair<Double, Double>? {
            val granted = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                .any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
            if (!granted) return null
            val manager = context.getSystemService(LocationManager::class.java) ?: return null
            return runCatching {
                manager.getProviders(true)
                    .mapNotNull { manager.getLastKnownLocation(it) }
                    .maxByOrNull { it.time }
                    ?.let { it.latitude to it.longitude }
            }.getOrNull()
        }
    }
}
