package com.shortcutalter.app.widget.glass

/**
 * The design library: every (kind, layout, finish) combination offered in the gallery.
 * One design per layout; the finish shown is only a starting point.
 * Designs are data, not separate widgets — placing one pins its kind's provider and
 * stores the layout and finish for the new widget id.
 */
data class WidgetDesign(val kind: GlassWidgetKind, val layout: Int, val finish: GlassFinish) {
    val id: String get() = "${kind.name}-$layout-${finish.key}"

    fun config(): GlassWidgetConfig = GlassWidgetConfig(style = finish.style, layout = layout)
}

object WidgetDesigns {
    /** Layouts older than the signature ones, per kind: those come after them in the gallery. */
    private val OLDER = mapOf(
        GlassWidgetKind.CLOCK to 8, GlassWidgetKind.PROGRESS to 2, GlassWidgetKind.SYSTEM to 2, GlassWidgetKind.COUNTDOWN to 2,
        GlassWidgetKind.DOCK to 2, GlassWidgetKind.NOTE to 3, GlassWidgetKind.PRAYER to 3, GlassWidgetKind.QIBLA to 2,
        GlassWidgetKind.QUOTE to 3, GlassWidgetKind.PHOTO to 1, GlassWidgetKind.MEDIA to 8, GlassWidgetKind.APPS to 2,
        GlassWidgetKind.CONTACTS to 2, GlassWidgetKind.WEATHER to 5, GlassWidgetKind.SEARCH to 2,
    )

    /** One design per layout, all in the same glass with the same single accent, so a home
     * screen matches. Everything is still adjustable in the customizer. */
    val all: List<WidgetDesign> = GlassWidgetKind.entries.flatMap { kind ->
        val older = OLDER[kind] ?: 0
        val faces = FACES[kind] ?: kind.molded
        ((kind.molded until kind.layoutCount) + (faces until kind.molded) + (older until faces) + (0 until older)).map { layout ->
            WidgetDesign(kind, layout, GlassPalette.finishes.first())
        }
    }

    /** From here on a kind's layouts are the drawn faces ([WidgetFaces]); they open the gallery. */
    private val FACES get() = mapOf(
        GlassWidgetKind.CLOCK to 14, GlassWidgetKind.SYSTEM to 6, GlassWidgetKind.WEATHER to 8,
        GlassWidgetKind.MEDIA to 10, GlassWidgetKind.TOGGLES to 4,
    )

    fun byId(id: String): WidgetDesign? = all.firstOrNull { it.id == id }

    fun of(kind: GlassWidgetKind): List<WidgetDesign> = all.filter { it.kind == kind }
}

/** Cities offered for prayer times and Qibla when the device location isn't used. */
object WidgetCities {
    data class City(val id: String, val ar: String, val en: String, val lat: Double, val lon: Double, val zone: String)

    val all = listOf(
        City("baghdad", "بغداد", "Baghdad", 33.3152, 44.3661, "Asia/Baghdad"),
        City("basra", "البصرة", "Basra", 30.5085, 47.7804, "Asia/Baghdad"),
        City("mosul", "الموصل", "Mosul", 36.3350, 43.1189, "Asia/Baghdad"),
        City("erbil", "أربيل", "Erbil", 36.1911, 44.0092, "Asia/Baghdad"),
        City("najaf", "النجف", "Najaf", 32.0259, 44.3462, "Asia/Baghdad"),
        City("karbala", "كربلاء", "Karbala", 32.6160, 44.0249, "Asia/Baghdad"),
        City("sulaymaniyah", "السليمانية", "Sulaymaniyah", 35.5613, 45.4306, "Asia/Baghdad"),
        City("kirkuk", "كركوك", "Kirkuk", 35.4681, 44.3922, "Asia/Baghdad"),
        City("hilla", "الحلة", "Hillah", 32.4637, 44.4196, "Asia/Baghdad"),
        City("nasiriyah", "الناصرية", "Nasiriyah", 31.0439, 46.2576, "Asia/Baghdad"),
        City("ramadi", "الرمادي", "Ramadi", 33.4206, 43.3078, "Asia/Baghdad"),
        City("kut", "الكوت", "Kut", 32.5128, 45.8182, "Asia/Baghdad"),
        City("mecca", "مكة المكرمة", "Mecca", 21.3891, 39.8579, "Asia/Riyadh"),
        City("medina", "المدينة المنورة", "Medina", 24.5247, 39.5692, "Asia/Riyadh"),
        City("riyadh", "الرياض", "Riyadh", 24.7136, 46.6753, "Asia/Riyadh"),
        City("kuwait", "الكويت", "Kuwait City", 29.3759, 47.9774, "Asia/Kuwait"),
        City("dubai", "دبي", "Dubai", 25.2048, 55.2708, "Asia/Dubai"),
        City("doha", "الدوحة", "Doha", 25.2854, 51.5310, "Asia/Qatar"),
        City("amman", "عمّان", "Amman", 31.9454, 35.9284, "Asia/Amman"),
        City("damascus", "دمشق", "Damascus", 33.5138, 36.2765, "Asia/Damascus"),
        City("beirut", "بيروت", "Beirut", 33.8938, 35.5018, "Asia/Beirut"),
        City("cairo", "القاهرة", "Cairo", 30.0444, 31.2357, "Africa/Cairo"),
        City("istanbul", "إسطنبول", "Istanbul", 41.0082, 28.9784, "Europe/Istanbul"),
        City("tehran", "طهران", "Tehran", 35.6892, 51.3890, "Asia/Tehran"),
        City("muscat", "مسقط", "Muscat", 23.5880, 58.3829, "Asia/Muscat"),
        City("manama", "المنامة", "Manama", 26.2285, 50.5860, "Asia/Bahrain"),
        City("jerusalem", "القدس", "Jerusalem", 31.7780, 35.2354, "Asia/Jerusalem"),
        City("casablanca", "الدار البيضاء", "Casablanca", 33.5731, -7.5898, "Africa/Casablanca"),
        City("tunis", "تونس", "Tunis", 36.8065, 10.1815, "Africa/Tunis"),
        City("algiers", "الجزائر", "Algiers", 36.7538, 3.0588, "Africa/Algiers"),
        City("khartoum", "الخرطوم", "Khartoum", 15.5007, 32.5599, "Africa/Khartoum"),
        City("london", "لندن", "London", 51.5074, -0.1278, "Europe/London"),
        City("paris", "باريس", "Paris", 48.8566, 2.3522, "Europe/Paris"),
        City("berlin", "برلين", "Berlin", 52.5200, 13.4050, "Europe/Berlin"),
        City("stockholm", "ستوكهولم", "Stockholm", 59.3293, 18.0686, "Europe/Stockholm"),
        City("moscow", "موسكو", "Moscow", 55.7558, 37.6173, "Europe/Moscow"),
        City("new_york", "نيويورك", "New York", 40.7128, -74.0060, "America/New_York"),
        City("toronto", "تورنتو", "Toronto", 43.6532, -79.3832, "America/Toronto"),
        City("detroit", "ديترويت", "Detroit", 42.3314, -83.0458, "America/Detroit"),
        City("los_angeles", "لوس أنجلوس", "Los Angeles", 34.0522, -118.2437, "America/Los_Angeles"),
        City("karachi", "كراتشي", "Karachi", 24.8607, 67.0011, "Asia/Karachi"),
        City("delhi", "دلهي", "Delhi", 28.6139, 77.2090, "Asia/Kolkata"),
        City("kuala_lumpur", "كوالالمبور", "Kuala Lumpur", 3.1390, 101.6869, "Asia/Kuala_Lumpur"),
        City("jakarta", "جاكرتا", "Jakarta", -6.2088, 106.8456, "Asia/Jakarta"),
        City("beijing", "بكين", "Beijing", 39.9042, 116.4074, "Asia/Shanghai"),
        City("tokyo", "طوكيو", "Tokyo", 35.6762, 139.6503, "Asia/Tokyo"),
        City("sydney", "سيدني", "Sydney", -33.8688, 151.2093, "Australia/Sydney"),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }
}
