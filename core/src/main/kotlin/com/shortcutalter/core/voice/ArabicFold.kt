package com.shortcutalter.core.voice

/**
 * Spelling folding and light stemming for spoken commands (Iraqi / Gulf / Levantine /
 * Egyptian / MSA Arabic, plus English). Everything here is offline and deterministic, so
 * the same sentence always lands on the same keys whether it came from the recogniser,
 * the keyboard or the intent catalog.
 *
 * - [fold]: one canonical spelling (hamza forms, ى/ي, ة/ه, گ/ك, Persian letters, tashkeel,
 *   tatweel, stretched letters, Arabic-Indic digits, punctuation).
 * - [stem]: drops attached particles a command naturally carries ("وال", "بال", "لل",
 *   "ال" in front; "لي", "ها", "ه", "نا"... behind) so "شغللي" / "شغلها" / "شغل" and
 *   "البلوتوث" / "بلوتوث" / "للبلوتوث" each share one key.
 * - [concept]: groups dialect synonyms that mean the same thing in a command (ولّع / شغّل /
 *   افتح, طفّي / سكّر / بنّد, ...), so a sentence worded differently from every catalog
 *   example still lines up with the right intent.
 */
object ArabicFold {
    private val tashkeel = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
    private val punctuation = Regex("[\\p{P}\\p{S}&&[^+\\-*/×÷^%:.]]")
    private val spaces = Regex("\\s+")

    private val letterMap = mapOf(
        'أ' to 'ا', 'إ' to 'ا', 'آ' to 'ا', 'ٱ' to 'ا', 'ى' to 'ي', 'ئ' to 'ي', 'ؤ' to 'و',
        'ة' to 'ه', 'گ' to 'ك', 'ڭ' to 'ك', 'ک' to 'ك', 'چ' to 'ج', 'پ' to 'ب', 'ڤ' to 'ف',
        'ی' to 'ي', 'ۀ' to 'ه', 'ە' to 'ه',
    )

    /** Words a recogniser splits that people say as one ("واي فاي" -> "وايفاي"). */
    private val joins = listOf(
        "واي فاي" to "وايفاي", "وي فاي" to "وايفاي", "wi fi" to "wifi", "يو تيوب" to "يوتيوب",
        "انستا كرام" to "انستكرام", "انستا" to "انستكرام", "فيس بوك" to "فيسبوك", "واتس اب" to "واتساب",
        "واتس" to "واتساب", "تيك توك" to "تيكتوك", "سناب شات" to "سناب",
    )

    fun fold(text: String): String {
        val sb = StringBuilder(text.length)
        for (c in text.lowercase()) {
            when (c) {
                in '٠'..'٩' -> sb.append('0' + (c - '٠'))
                in '۰'..'۹' -> sb.append('0' + (c - '۰'))
                'ـ' -> Unit
                else -> sb.append(letterMap[c] ?: c)
            }
        }
        var t = tashkeel.replace(sb.toString(), "")
        t = punctuation.replace(t, " ")
        t = PhraseCleanup.collapseStretchedLetters(t)
        t = spaces.replace(t, " ").trim()
        for ((from, to) in joins) {
            if (t.contains(from)) t = (" $t ").replace(" $from ", " $to ").trim()
        }
        return t
    }

    fun tokens(text: String): List<String> = fold(text).split(' ').filter { it.isNotEmpty() }

    private val prefixes = listOf("وبال", "وال", "بال", "فال", "كال", "ولل", "لل", "ال")
    private val suffixes = listOf("لكم", "لهم", "لها", "لنا", "ليه", "اته", "لي", "ها", "هم", "كم", "نا", "ني", "ات", "ين", "ه", "ك", "ي")

    /** A light stem of an already [fold]ed token. Never shorter than two letters. */
    fun stem(token: String): String {
        if (token.isEmpty() || !token[0].isArabicLetter()) return token
        var t = token
        for (p in prefixes) {
            if (t.length - p.length >= 3 && t.startsWith(p)) {
                t = t.substring(p.length)
                break
            }
        }
        for (s in suffixes) {
            if (t.length - s.length >= 3 && t.endsWith(s)) {
                t = t.substring(0, t.length - s.length)
                break
            }
        }
        // "حطلي" / "دزلي": the dative "لي" on a two-letter verb (too short for the rule above).
        if (t == token && t.length == 4 && t.endsWith("لي")) t = t.dropLast(2)
        // Doubled last letter left by "شغللي" -> "شغلل".
        if (t.length >= 4 && t[t.length - 1] == t[t.length - 2]) t = t.dropLast(1)
        return t
    }

    private fun Char.isArabicLetter() = this in '\u0620'..'\u064A' || this in '\u066E'..'\u06D3'

    /**
     * Dialect synonym groups. Each group holds *stems* (see [stem]) that mean the same
     * thing inside a command. Groups are kept narrow on purpose: on/off, up/down, play/stop
     * never share a group, so a synonym can't flip what a command does.
     */
    private val conceptGroups: Map<String, List<String>> = mapOf(
        "ON" to listOf("شغل", "افتح", "فتح", "ولع", "شعل", "فعل", "تشغيل", "تفعيل", "اشعال", "start", "open", "on", "enable"),
        "OFF" to listOf("طفي", "اطفي", "سكر", "بند", "اغلق", "سد", "عطل", "اطفا", "طفا", "اقفل", "قفل",
            // Formal / verbal-noun forms ("ايقاف الفلاش", "اطفاء", "تعطيل"): same meaning.
            "ايقاف", "اوقف", "وقف", "وكف", "اوكف", "اطفاء", "تعطيل", "اغلاق", "ابطال", "close", "off", "disable", "stop"),
        "MAKE" to listOf("سوي", "اضبط", "ضبط", "ظبط", "حط", "عدل", "set", "make", "create", "اعمل"),
        "FIND" to listOf("دور", "ابحث", "بحث", "فتش", "لكي", "لكا", "search", "find"),
        "CALL" to listOf("اتصل", "اتصلل", "دك", "رن", "خابر", "كلم", "call", "ring", "phone"),
        "SEND" to listOf("دز", "دزل", "ارسل", "ابعث", "بعث", "ابعثل", "send"),
        "UP" to listOf("زيد", "ارفع", "رفع", "كبر", "increase", "raise", "louder"),
        "DOWN" to listOf("نزل", "قلل", "وطي", "صغر", "خفض", "خفف", "decrease", "lower", "quieter"),
        "TELL" to listOf("كلي", "كولي", "كول", "قول", "قلي", "خبرني", "احجيلي", "احجي", "tell", "say"),
        "SHOW" to listOf("وريني", "وري", "راويني", "راوي", "اعرض", "عرض", "شوف", "شوفلي", "جيب", "جيبلي", "طلعلي", "show"),
        "HOW_MUCH" to listOf("شكد", "قديش", "كم", "how"),
        "WHAT" to listOf("شنو", "شو", "ايش", "وش", "شنهو", "what"),
        "TORCH" to listOf("فلاش", "كشاف", "ضو", "ضوء", "لايت", "تورج", "torch", "flashlight"),
        "WIFI" to listOf("وايفاي", "wifi", "نت", "انترنت", "الانترنيت", "انترنيت"),
        "BT" to listOf("بلوتوث", "بلوث", "بلو", "bluetooth"),
        "SOUND" to listOf("صوت", "حس", "volume", "sound"),
        "BRIGHT" to listOf("سطوع", "اضاء", "اضاءه", "brightness"),
        "ALARM" to listOf("منبه", "منبهات", "alarm"),
        "PHOTO" to listOf("صور", "صوره", "لقط", "photo", "picture"),
        "CAMERA" to listOf("كاميرا", "كامير", "كامره", "camera"),
        "SONG" to listOf("اغني", "اغان", "اغاني", "اغنيه", "موسيق", "موسيقى", "مقطع", "مقاطع", "song", "music"),
        "MESSAGE" to listOf("رسال", "رساله", "مسج", "مسجات", "message", "sms"),
        "NOTE" to listOf("ملاحظ", "ملاحظه", "نوت", "note"),
        "NOW" to listOf("الان", "هسه", "هسع", "حين", "now"),
    )

    private val conceptOf: Map<String, String> = buildMap {
        for ((concept, words) in conceptGroups) for (w in words) {
            val key = stem(fold(w))
            if (key !in this) put(key, concept)
        }
    }

    fun concept(stem: String): String? = conceptOf[stem]

    /**
     * Words that carry no command meaning — politeness, addressing the assistant, small
     * talk and time fillers. They are neither required nor counted against a match, so
     * "حبيبي وميض ممكن تشغللي البلوتوث هسه لو سمحت" reads as "شغل البلوتوث".
     */
    val softWords: Set<String> = setOf(
        "يا", "حبيبي", "حبيبتي", "عيني", "عيوني", "اغاتي", "عمي", "خويه", "اخي", "اخوي", "وميض", "wamid",
        "ممكن", "لو", "سمحت", "سمحتي", "رجاء", "رجاءا", "بليز", "please", "فضلك", "فضلكم",
        "اريد", "اريدك", "ريد", "ريدك", "ابي", "ابغى", "ابغي", "بدي", "عايز", "عاوز", "ودي", "حاب",
        "تكدر", "تقدر", "تكدرين", "تقدرين", "تستطيع", "can", "you", "could", "would",
        "بس", "هم", "هيه", "هاي", "هذا", "هذي", "هسه", "هسع", "الان", "الحين", "now", "اسا", "ارجوك",
        "شكرا", "thanks", "thank", "اوكي", "ok", "okay", "يلا", "يله", "طيب", "زين", "خلي", "خليني",
        // "خلص" / "خلاص" (enough, OK) is a filler, and Google writes "خلي" as "خلص" too.
        "خلص", "خلاص",
        "الي", "لي", "ليه", "اني", "انا", "want", "منك", "عليك", "اذا",
        "ممكنن", "مثلا", "يعني", "بسرعه", "فدوه", "فدوة", "اله", "الله", "ماشاء", "والله",
        // The phone itself and "mine": "شغل فلاش الموبايل" is "شغل الفلاش".
        "الموبايل", "موبايل", "موبايلي", "الجهاز", "جهاز", "جهازي", "التلفون", "تلفون", "تلفوني",
        "الهاتف", "هاتف", "هاتفي", "الجوال", "جوالي", "الفون", "فوني", "phone", "mobile",
        "مال", "مالت", "مالتي", "مالي", "مالته", "مالها", "شوي", "شويه", "شوية", "هواي", "كلش",
    )

    /** Multi-word fillers removed as a whole before tokenising. */
    val softPhrases: List<String> = listOf("لو سمحت", "من فضلك", "اذا ممكن", "اذا تكدر", "اذا تقدر", "الله يخليك", "الله يرضى عليك", "بعد عيني", "please can you")

    fun isSoft(token: String): Boolean = token in softWords
}
