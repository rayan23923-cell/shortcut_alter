package com.shortcutalter.core.automation

/**
 * Tells a sentence that asks for an automation («لمن اشبك الشاحن طفي الصوت», «طفي الصوت كل يوم
 * الساعة 11 بالليل») from an ordinary command, and cuts it into "when" and "do".
 *
 * Where the condition ends can't be known from the words alone, so [Found.halves] lists every
 * reasonable cut, best first, and the caller keeps the first one whose "do" it understands.
 */
object RuleRequest {
    data class Half(val trigger: AutoTrigger, val action: String)

    sealed interface Found

    /** [sure]: the sentence opens like an automation, so it is one even if its "do" isn't understood. */
    data class Rule(val trigger: AutoTrigger, val halves: List<Half>, val sure: Boolean) : Found

    /** An automation, but its "when" is one Wamid can't watch for. */
    data object UnknownWhen : Found

    private val parser = RuleVoiceParser()

    /** Asking for one, before the sentence itself: «سويلي أتمتة لمن ...». */
    private val LEAD = setOf(
        "ريان", "وميض", "يا", "ممكن", "اريد", "اريدك", "سوي", "سويلي", "سولي", "لي", "اعمل", "اعملي", "صمم", "صمملي", "ضيف", "ضيفلي",
        "اتمته", "الاتمته", "اوتوماتيكيه", "قاعده", "ماكرو", "اختصار", "جديد", "جديده", "make", "create", "a", "an", "automation", "shortcut", "that",
    )
    private val STRONG = setOf("اذا", "لمن", "لما", "كلما", "عندما", "if", "when", "whenever")
    private val AT = setOf("الساعه", "ساعه", "بالساعه", "علي", "من", "at")
    private val TURN = setOf("لا", "و", "خليها", "خليه", "خلي", "قصدي", "اقصد", "بدلها", "غيرها", "غيره", "تشتغل", "يشتغل", "تصير", "يصير", "اريدها", "اريده", "بس")
    private val EVERY = setOf("كل", "يوميا", "every", "daily")
    /** What "كل" repeats over; "كل الصور" repeats nothing. */
    private val SPANS = setOf(
        "يوم", "ليله", "صبح", "صباح", "مسا", "مساء", "فجر", "ظهر", "عصر", "مغرب", "عشاء", "صلاه", "اذان", "ساعه", "ساعتين", "دقيقه", "نص", "ربع", "اسبوع", "شهر",
        "day", "night", "morning", "evening", "hour", "week", "month", "prayer",
    )
    private val CARRIES_WORDS = setOf(
        "دز", "دزلي", "ارسل", "ارسلي", "رسل", "ابعث", "اكتب", "اكتبلي", "ترجم", "ترجملي", "كول", "قول", "كلي", "قلي", "شوف", "شوفلي", "ابحث", "دور", "دورلي", "اسال",
        "send", "text", "write", "translate", "search", "check", "tell",
    )
    private val WEAK = setOf("وقت", "عند")
    private val PERIOD = setOf(
        "الصبح", "الصباح", "صباحا", "بالليل", "الليل", "ليلا", "مساء", "المسا", "المساء", "العصر", "الظهر", "المغرب", "الفجر", "العشا", "العشاء",
        "ونص", "ونصف", "وربع", "وثلث", "الا", "ربع", "ثلث", "نص", "و", "am", "pm", "يوم", "كل", "يوميا", "الواطيه", "العاديه", "الاذان", "الموبايل", "بالموبايل", "بالشاحن",
    )
    private val DAYS = Regex("(^|\\s)(ال|بال)?(جمعه|سبت|احد|اثنين|ثلاثاء|اربعاء|خميس|monday|tuesday|wednesday|thursday|friday|saturday|sunday)(\\s|$)")
    private val EVERY_OTHER = Regex("(^|\\s)(كل|every)\\s+(\\d+|ساعه|ساعتين|نص|ربع|دقيقه|اسبوع|شهر|hour|week|month)(\\s|$)")
    private val OFFSET = Regex("(^|\\s)(قبل|بعد|before|after)\\s.*(ساعه|ساعتين|ساعات|دقيقه|دقايق|دقائق|minute|hour)")
    /** «الشحن صار 80», «البطارية توصل ل 20». */
    private val LEVEL = Regex("(شحن|بطاري|battery)\\S*\\s+(\\S+\\s+){0,2}ل?\\d+(?!\\d|\\s*(دقيقه|دقايق|دقائق|ساع|min|hour))")
    private val FULL = Regex("((شحن|بطاري)\\S*\\s+(\\S+\\s+)?(يكتمل|اكتمل|تكتمل|يكمل|كمل|تكمل|فول|كامل|يمتلي|تمتلي))|((يكتمل|اكتمل|تكتمل|يكمل|كمل|تمتلي)\\s+(ال)?(شحن|بطاري))")
    private val DETACH = Regex("[اوليتن]{0,2}(فصل|نفصل|شال|طلع|نزع|قطع|نقطع)\\S*")

    fun read(input: String): Found? {
        val all = RuleVoiceParser.normalize(input).split(' ').filter { it.isNotEmpty() }
        val words = all.dropWhile { it in LEAD }
        if (words.size < 2) return null
        val first = words.first()
        val opens = first in STRONG || isEvery(words, 0) || first in WEAK || (first == "من" && startsVerb(words[1]))
        val sure = first in STRONG || isEvery(words, 0)
        val daily = words.indices.any { isEvery(words, it) }

        if (opens) {
            val whole = trigger(words, daily || sure)
            // Look for limits only in the "when" part, as far as it can be told apart.
            if (sure && (whole == null || unsupported(words))) return UnknownWhen
            if (whole == null) return null
            val halves = (2 until words.size).mapNotNull { i ->
                if (words[i] in PERIOD || words[i - 1] in setOf("الا", "الساعه", "ساعه", "كل")) return@mapNotNull null
                // «لمن السماعة تنفصل ...»: the verb still belongs to the condition.
                if (i == 2 && DETACH.matches(words[i])) return@mapNotNull null
                trigger(words.take(i), daily || sure)?.let { Half(it, words.drop(i).joinToString(" ")) }
            }
            return Rule(whole, halves, sure)
        }
        // "دزلي لاحمد اذا تجي كلمني": the condition is part of the message, not one for Wamid.
        if (first in CARRIES_WORDS) return null
        val at = (1 until words.size).firstOrNull { i ->
            words[i] in STRONG || words[i] in WEAK || isEvery(words, i) || (words[i] == "من" && i + 1 < words.size && startsVerb(words[i + 1]))
        } ?: return null
        val condition = words.drop(at)
        val t = trigger(condition, daily || words[at] in STRONG)
        val named = words[at] in STRONG || isEvery(words, at)
        if (t == null || unsupported(condition)) return if (named) UnknownWhen else null
        // What follows the condition still belongs to the action: «... وقت الصلاة 20 دقيقة», «... وشغل الفلاش».
        var end = (1..condition.size).first { trigger(condition.take(it), daily || words[at] in STRONG) != null }
        while (end < condition.size && (condition[end] in PERIOD || trigger(condition.take(end), true) != t)) end++
        return Rule(t, listOf(Half(t, (words.take(at) + condition.drop(end)).joinToString(" "))), named)
    }

    /** The "when" of a sentence that is only a "when": «كل يوم الساعة 8», «خليها وقت المغرب». */
    fun onlyWhen(input: String): AutoTrigger? {
        val words = RuleVoiceParser.normalize(input).split(' ').filter { it.isNotEmpty() }
            .dropWhile { it in TURN }
        // "اعرض نسبة الشحن" names the charge but is something to do, not a time to do it.
        val first = words.firstOrNull() ?: return null
        if (first !in STRONG && first !in EVERY && first !in WEAK && first !in AT && words.size > 2) return null
        if (unsupported(words)) return null
        val draft = parser.parse(input)
        return draft.trigger?.takeIf { draft.action == null }
    }

    private fun trigger(words: List<String>, timeCounts: Boolean): AutoTrigger? =
        parser.parse(words.joinToString(" ")).trigger?.takeIf { timeCounts || it !is AutoTrigger.TimeOfDay }

    /** A plain time without "every day" is a one-off (an alarm, a reminder), which the assistant does. */
    private fun isEvery(words: List<String>, i: Int) =
        words[i] in EVERY && (words[i] !in setOf("كل", "every") || words.getOrNull(i + 1).orEmpty().let { it in SPANS || it.toIntOrNull() != null || DAYS.matches(it) })

    private fun startsVerb(word: String) = word.length >= 4 && word[0] in "ايتن" && !word.startsWith("ال")

    private fun unsupported(words: List<String>): Boolean {
        val text = words.joinToString(" ")
        return DAYS.containsMatchIn(text) || EVERY_OTHER.containsMatchIn(text) || OFFSET.containsMatchIn(text) || LEVEL.containsMatchIn(text) || FULL.containsMatchIn(text)
    }
}
