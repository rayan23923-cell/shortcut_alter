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
    /** One design per layout (no repeats of the same face in other finishes: the finish,
     * or "material", is picked in the customizer). Finishes rotate so the gallery varies. */
    val all: List<WidgetDesign> = GlassWidgetKind.entries.flatMap { kind ->
        (0 until kind.layoutCount).map { layout ->
            WidgetDesign(kind, layout, SHOWCASE[(layout + kind.ordinal) % SHOWCASE.size])
        }
    }

    private val SHOWCASE get() = GlassPalette.finishes.filter { it.key in setOf("frost", "smoke", "night", "onyx", "mist", "ice") }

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
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }
}
