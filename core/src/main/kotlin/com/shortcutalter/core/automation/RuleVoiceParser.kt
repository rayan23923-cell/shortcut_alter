package com.shortcutalter.core.automation

/**
 * Turns a spoken or typed sentence such as «إذا شبكت السماعة كمّل الموسيقى» or
 * «خلي الموبايل صامت وقت الصلاة ٢٠ دقيقة» into a rule draft. Either half can come back
 * null when it wasn't understood; the editor then opens with what was found and the user
 * picks the rest, so a half-heard sentence is still a head start rather than an error.
 *
 * Covers Iraqi/Gulf phrasing as well as MSA and English. [resolveApp] maps a spoken app
 * name to an installed app (the parser itself knows nothing about the device).
 */
class RuleVoiceParser(private val resolveApp: (String) -> AutoAction.OpenApp? = { null }) {

    data class Draft(val trigger: AutoTrigger?, val action: AutoAction?) {
        val isComplete get() = trigger != null && action != null
        val isEmpty get() = trigger == null && action == null
    }

    fun parse(input: String): Draft {
        val text = normalize(input)
        val trigger = parseTrigger(text)
        val action = parseAction(text)
        return Draft(trigger, action)
    }

    // ---------------------------------------------------------------- triggers

    private fun parseTrigger(text: String): AutoTrigger? {
        time(text)?.let { return it }
        prayer(text)?.let { return it }
        if (BATTERY.any { it in text } && LOW.any { it in text }) return AutoTrigger.BatteryLow
        // The reminder's own words («ذكرني اشحن») must not read as a charger trigger.
        val condition = REMIND.firstOrNull { it in text }
            ?.let { text.substringBefore(it) + conditionTail(text.substringAfter(it)) } ?: text
        val unplugged = OUT.any { word -> Regex("(^|\\s)[اوليتن]{0,2}$word").containsMatchIn(condition) }
        if (HEADPHONES.any { it in condition }) return if (unplugged) AutoTrigger.HeadphonesOut else AutoTrigger.HeadphonesIn
        if (CHARGER.any { it in condition }) return if (unplugged) AutoTrigger.ChargerOut else AutoTrigger.ChargerIn
        return null
    }

    /** The part of a reminder sentence after its text that names the trigger («... لمن اشبك الشاحن»). */
    private fun conditionTail(afterRemind: String): String {
        val idx = CONDITION_MARKERS.mapNotNull { m -> Regex("(^|\\s)$m(\\s|$)").find(afterRemind)?.range?.first }.minOrNull()
        return if (idx == null) "" else " " + afterRemind.substring(idx)
    }

    private fun prayer(text: String): AutoTrigger? {
        PRAYER_NAMES.forEach { (word, name) -> if (word in text) return AutoTrigger.PrayerTime(name) }
        return if (PRAYER.any { it in text }) AutoTrigger.PrayerTime(null) else null
    }

    private fun time(text: String): AutoTrigger? {
        val m = Regex("(?:الساعه|ساعه|at)\\s*(\\d{1,2})(?:[:.](\\d{2}))?").find(text)
            ?: Regex("(\\d{1,2})(?:[:.](\\d{2}))?\\s*(?:الصبح|الصباح|صباحا|بالليل|الليل|بالليل|مساء|المسا|العصر|الظهر|am|pm)").find(text)
            ?: return wordHour(text)
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
        if (hour > 23 || minute > 59) return null
        hour = applyPeriod(hour, text.substring(m.range.first))
        return withFraction(AutoTrigger.TimeOfDay(hour, minute), text.substring(m.groups[2]?.range?.last?.plus(1) ?: (m.groups[1]!!.range.last + 1)))
    }

    private fun wordHour(text: String): AutoTrigger? {
        val m = Regex("(?:الساعه)\\s+(\\S+)").find(text) ?: return null
        val hour = HOUR_WORDS[m.groupValues[1]] ?: return null
        return withFraction(AutoTrigger.TimeOfDay(applyPeriod(hour, text.substring(m.range.first)), 0), text.substring(m.range.last + 1))
    }

    /** «٧ ونص», «سبعة وربع», «ثمانية إلا ربع»: the fraction right after the hour. */
    private fun withFraction(t: AutoTrigger.TimeOfDay, after: String): AutoTrigger.TimeOfDay {
        if (t.minute != 0) return t
        val shift = FRACTIONS.firstOrNull { (words, _) -> (after.trim() + " ").startsWith("$words ") }?.second ?: return t
        val total = Math.floorMod(t.hour * 60 + shift, 24 * 60)
        return AutoTrigger.TimeOfDay(total / 60, total % 60)
    }

    private fun applyPeriod(hour: Int, after: String): Int {
        val window = after.take(40)
        val pm = PM.any { it in window }
        val am = AM.any { it in window }
        return when {
            hour == 12 && am -> 0
            hour == 12 && window.contains("بالليل") -> 0
            hour in 1..11 && pm -> hour + 12
            else -> hour
        }
    }

    // ----------------------------------------------------------------- actions

    private fun parseAction(text: String): AutoAction? {
        remind(text)?.let { return it }
        ringer(text)?.let { return it }
        val music = MUSIC.any { it in text }
        if (PAUSE.any { word -> Regex("(^|\\s)$word").containsMatchIn(text) } && (music || "pause" in text)) return AutoAction.PauseMusic
        if (music && (PLAY.any { it in text } || "play" in text)) return AutoAction.ResumeMusic
        openApp(text)?.let { return it }
        return null
    }

    private fun remind(text: String): AutoAction? {
        val word = REMIND.firstOrNull { it in text } ?: return null
        var rest = text.substringAfter(word).trim()
        rest = rest.removePrefix("to ").removePrefix("ان ").trim()
        // Cut the condition off the end: «ذكرني بالاذكار وقت الفجر» → «بالاذكار».
        val cut = CONDITION_MARKERS.mapNotNull { m -> Regex("(^|\\s)$m(\\s|$)").find(rest)?.range?.first }.minOrNull()
        if (cut != null) rest = rest.substring(0, cut).trim()
        if (rest.startsWith("ب") && rest.length > 2) rest = rest.substring(1)
        return AutoAction.Remind(rest.ifBlank { "" })
    }

    private fun ringer(text: String): AutoAction? {
        val mode = when {
            SILENT.any { it in text } -> RingerMode.SILENT
            VIBRATE.any { it in text } -> RingerMode.VIBRATE
            RINGER_BACK.any { it in text } -> RingerMode.NORMAL
            else -> return null
        }
        return AutoAction.Ringer(mode, duration(text))
    }

    private fun duration(text: String): Int? {
        Regex("(\\d{1,3})\\s*(دقيقه|دقايق|دقائق|min)").find(text)?.let { return it.groupValues[1].toInt() }
        Regex("(\\d{1,2})\\s*(ساعات|ساعه|hour)").find(text)?.let { m ->
            // «الساعة ١١» is a time, not a duration — only count «٣ ساعات» / «2 hours».
            if (!text.substring(0, m.range.first).trimEnd().endsWith("الساعه")) return m.groupValues[1].toInt() * 60
        }
        return when {
            "نص ساعه" in text || "half an hour" in text -> 30
            "ربع ساعه" in text -> 15
            "ساعتين" in text -> 120
            "عشرين دقيقه" in text -> 20
            "عشر دقايق" in text || "عشر دقائق" in text -> 10
            "ربع" in text && "ساعه" in text -> 15
            else -> null
        }
    }

    private fun openApp(text: String): AutoAction? {
        val m = Regex("(?:^|\\s)(?:افتح|افتحلي|افتحي|شغل|شغللي|شغلي|open|launch)\\s+(.+)").find(text) ?: return null
        var name = m.groupValues[1]
        val cut = CONDITION_MARKERS.mapNotNull { mk -> Regex("(^|\\s)$mk(\\s|$)").find(name)?.range?.first }.minOrNull()
        if (cut != null) name = name.substring(0, cut)
        name = name.trim().removePrefix("تطبيق ").removePrefix("برنامج ").removePrefix("app ").trim()
        if (name.isBlank()) return null
        return resolveApp(name)
    }

    companion object {
        private val HEADPHONES = listOf("سماع", "هيدفون", "هدفون", "ايربود", "اير بود", "headphone", "earbud", "headset", "airpod")
        private val CHARGER = listOf("شاحن", "الشحن", "شحن", "charg")
        private val BATTERY = listOf("بطاري", "battery", "الشحن")
        private val LOW = listOf("قل", "خلص", "ضعف", "نزل", "واطي", "low", "قربت تخلص")
        private val OUT = listOf("فصل", "شل", "شال", "شيل", "طلع", "نزع", "قطع", "انفصل", "disconnect", "unplug", "remove")
        private val PRAYER = listOf("صلا", "اذان", "الاذان", "prayer", "adhan", "azan")
        private val PRAYER_NAMES = listOf(
            "فجر" to "FAJR", "ظهر" to "DHUHR", "عصر" to "ASR",
            "مغرب" to "MAGHRIB", "عشاء" to "ISHA", "العشا" to "ISHA",
            "fajr" to "FAJR", "dhuhr" to "DHUHR", "asr" to "ASR", "maghrib" to "MAGHRIB", "isha" to "ISHA",
        )
        private val AM = listOf("الصبح", "الصباح", "صباحا", "الفجر", "am")
        private val PM = listOf("بالليل", "الليل", "مساء", "المسا", "العصر", "الظهر", "بعد الظهر", "العصريه", "pm")
        private val HOUR_WORDS = mapOf(
            "وحده" to 1, "واحده" to 1, "ثنتين" to 2, "اثنين" to 2, "ثلاثه" to 3, "ثلاث" to 3, "اربعه" to 4, "اربع" to 4,
            "خمسه" to 5, "خمس" to 5, "سته" to 6, "ست" to 6, "سبعه" to 7, "سبع" to 7, "ثمانيه" to 8, "ثمان" to 8, "ثمنيه" to 8,
            "تسعه" to 9, "تسع" to 9, "عشره" to 10, "عشر" to 10, "احدعش" to 11, "حداعش" to 11, "احدعشر" to 11,
            "اثنعش" to 12, "ثنعش" to 12, "اثناعشر" to 12,
        )
        private val FRACTIONS = listOf("ونص" to 30, "و نص" to 30, "ونصف" to 30, "وربع" to 15, "و ربع" to 15, "وثلث" to 20, "الا ربع" to -15, "الا ثلث" to -20)
        private val REMIND = listOf("ذكرني", "ذكريني", "نبهني", "نبهيني", "remind me")
        private val SILENT = listOf("صامت", "صامته", "سايلنت", "سايلينت", "silent", "اسكت", "كتم", "اكتم", "mute")
        private val VIBRATE = listOf("هزاز", "اهتزاز", "vibrat")
        private val RINGER_BACK = listOf("رجع الصوت", "رجع الرنين", "رجعه عادي", "الرنين عادي", "صوت عالي", "ring normal", "unmute")
        private val MUSIC = listOf("موسيق", "اغاني", "اغنيه", "اغان", "الاغاني", "music", "song", "playlist", "بودكاست", "podcast")
        private val PLAY = listOf("شغل", "كمل", "ابدا", "resume", "play")
        private val PAUSE = listOf("وقف", "اوقف", "طفي", "سكت", "pause", "stop")
        private val CONDITION_MARKERS = listOf("اذا", "لمن", "لما", "من", "وقت", "عند", "كل", "if", "when", "at", "الساعه")

        /** Arabic letter folding (alef forms, ta marbuta, ya, hamza seats), diacritics and
         * tatweel removed, Arabic-Indic digits to ASCII, lower case. */
        fun normalize(s: String): String {
            val sb = StringBuilder(s.length)
            for (ch in s.lowercase()) {
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                    'ة' -> sb.append('ه')
                    'ى' -> sb.append('ي')
                    'ؤ' -> sb.append('و')
                    'ئ' -> sb.append('ي')
                    'ـ' -> {}
                    in '\u064B'..'\u0652', '\u0670' -> {}
                    in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                    in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                    '،', ',', '؟', '?', '!', '«', '»', '"' -> sb.append(' ')
                    'گ' -> sb.append('ك')
                    'چ' -> sb.append('ج')
                    else -> sb.append(ch)
                }
            }
            return sb.toString().replace(Regex("\\s+"), " ").trim()
        }
    }
}
