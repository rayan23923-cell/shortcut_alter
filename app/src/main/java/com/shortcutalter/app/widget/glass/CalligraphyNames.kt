package com.shortcutalter.app.widget.glass

import java.time.DayOfWeek
import java.util.Locale

/**
 * Day and month names for the calligraphy widgets: fully voweled and stretched with
 * kashida (ـ) at a joining point, which is what makes Amiri read as calligraphy rather than
 * plain text. Written out by hand rather than generated, because a kashida only belongs
 * between two letters that actually join.
 */
object CalligraphyNames {
    private val weekdays = mapOf(
        DayOfWeek.SATURDAY to "السَّبْـــت",
        DayOfWeek.SUNDAY to "الأَحَـــد",
        DayOfWeek.MONDAY to "الإِثْنَيْـــن",
        DayOfWeek.TUESDAY to "الثُّلَاثَـــاء",
        DayOfWeek.WEDNESDAY to "الأَرْبِعَـــاء",
        DayOfWeek.THURSDAY to "الخَمِيـــس",
        DayOfWeek.FRIDAY to "الجُمُعَـــة",
    )

    /** Levantine/Iraqi month names (كانون، شباط...), the default. */
    private val syriacMonths = listOf(
        "كَانُـــون الثَّانِي", "شُبَـــاط", "آذَار", "نَيْسَـــان", "أَيَّـــار", "حَزِيـــرَان",
        "تَمُّـــوز", "آب", "أَيْلُـــول", "تِشْرِيـــن الأَوَّل", "تِشْرِيـــن الثَّانِي", "كَانُـــون الأَوَّل",
    )

    /** Egyptian/Gulf/Maghreb month names (يناير، فبراير...). */
    private val latinMonths = listOf(
        "يَنَايِـــر", "فِبْرَايِـــر", "مَـــارِس", "أَبْرِيـــل", "مَايُـــو", "يُونْيُـــو",
        "يُولْيُـــو", "أَغُسْطُـــس", "سِبْتَمْبِـــر", "أُكْتُوبَـــر", "نُوفَمْبِـــر", "دِيسَمْبِـــر",
    )

    private val hijriMonths = listOf(
        "مُحَـــرَّم", "صَفَـــر", "رَبِيـــع الأَوَّل", "رَبِيـــع الآخِر", "جُمَـــادَى الأُولَى", "جُمَـــادَى الآخِرَة",
        "رَجَـــب", "شَعْبَـــان", "رَمَضَـــان", "شَـــوَّال", "ذُو القَعْـــدَة", "ذُو الحِجَّـــة",
    )

    fun weekday(day: DayOfWeek): String = weekdays.getValue(day)

    /** Month 1..12. Syriac names (Iraq, Levant) unless the device is set to a country that
     * uses the Latin-derived ones. */
    fun gregorianMonth(month: Int, locale: Locale = Locale.getDefault()): String =
        (if (usesLatinMonths(locale)) latinMonths else syriacMonths)[month - 1]

    /** The other naming, shown small under the calligraphy so both readings are there. */
    fun gregorianMonthAlt(month: Int, locale: Locale = Locale.getDefault()): String =
        plain((if (usesLatinMonths(locale)) syriacMonths else latinMonths)[month - 1])

    fun hijriMonth(month: Int): String = hijriMonths[month - 1]

    /** Without tashkeel and kashida, for small captions. */
    fun plain(text: String): String = text.filterNot { it in '\u064B'..'\u0652' || it == '\u0640' }

    private val levant = setOf("IQ", "SY", "LB", "JO", "PS")

    private fun usesLatinMonths(locale: Locale): Boolean = locale.country.isNotEmpty() && locale.country !in levant

    /** Arabic-Indic digits, as in the calligraphy designs. */
    fun digits(n: Int): String = String.format(Locale("ar"), "%d", n)
}
