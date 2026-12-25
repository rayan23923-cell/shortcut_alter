package com.shortcutalter.app.brain

import com.shortcutalter.core.voice.ArabicFold

/**
 * The short back-and-forth around one request, Siri-style: confirming a sensitive action
 * before it runs, cancelling it, or replacing it with a correction ("لا قصدي اطفي الفلاش").
 * Pure (no Android), so it is covered by ConversationTest. See docs/VOICE_BRAIN.md.
 */
object Conversation {

    /** What a follow-up sentence says about the request on the table. */
    sealed interface Reply {
        /** "اي", "دزها", "تمام": go ahead. */
        data object Confirm : Reply

        /** "لا", "الغي", "تراجع": don't, or undo what was just done. */
        data object Cancel : Reply

        /** "لا قصدي ...", "مو هاي، ...": drop the request and do [text] instead. */
        data class Replace(val text: String) : Reply

        /** Not about the request at all: a new command ([text]) or nothing. */
        data class Other(val text: String) : Reply
    }

    /** Words that only say yes. */
    private val YES = words("اي", "إي", "ايه", "ايي", "اى", "نعم", "اكيد", "أكيد", "تمام", "موافق", "زين", "ماشي", "اوكي", "اوك", "ok", "okay", "yes", "يلا", "يله",
        "دزها", "دزه", "دز", "سويها", "سويه", "نفذ", "نفذها", "كمل", "كملها", "اتصل", "ارسل", "ارسلها", "صح", "بالضبط", "هيه", "هاي هي")

    /** Words that say no / stop / undo when they stand alone. */
    private val NO = words("لا", "لاء", "لأ", "كلا", "ما", "no", "nope", "cancel", "كنسل", "الغي", "الغيه", "الغيها", "الغ", "إلغاء", "الغاء", "بطل", "بطلها", "وقف", "وقفها",
        "خلاص", "تراجع", "رجعها", "رجعه", "ارجع", "رجع", "لاتسوي", "لاتسويها", "متريد", "ماريد", "مااريد", "اترك", "اتركها", "عوفها", "عوفه", "غلط")

    /** Words that open a correction: what follows is the real request. */
    private val CORRECTION = words("قصدي", "اقصد", "قصدت", "كصدي", "گصدي", "اكصد", "اگصد", "مو", "مب", "بل", "بدالها", "بدلها", "غيرها", "غيره", "خليها", "سوي", "يعني", "اريد", "ابي", "احتاج")

    /** Fillers that carry nothing in a yes/no answer. */
    private val FILLER = words("و", "يا", "بس", "هاي", "هذا", "هذي", "هاذا", "الشي", "شي", "عيني", "حبيبي", "رجاء", "رجاءا", "لو", "سمحت", "مرة", "ثانية", "اخي", "اختي")

    fun read(text: String): Reply {
        val tokens = ArabicFold.tokens(text)
        if (tokens.isEmpty()) return Reply.Other("")
        val meaningful = tokens.filterNot { it in FILLER || ArabicFold.isSoft(it) }
        if (meaningful.isEmpty()) return Reply.Other(text)
        if (meaningful.all { it in YES }) return Reply.Confirm
        if (meaningful.all { it in NO }) return Reply.Cancel

        // "لا قصدي اطفي الفلاش", "لا، شغل البلوتوث", "مو هاي، افتح واتساب": a leading no or
        // correction marker followed by a new request.
        val startsNegative = tokens.first() in NO || tokens.first() in CORRECTION
        if (!startsNegative) return Reply.Other(text)
        var i = 0
        while (i < tokens.size && (tokens[i] in NO || tokens[i] in CORRECTION || tokens[i] in FILLER)) i++
        if (i >= tokens.size) return Reply.Cancel
        return Reply.Replace(tokens.drop(i).joinToString(" "))
    }

    /**
     * Requests worth a "sure?" before running, like Siri before sending a message: they reach
     * another person or can't be taken back. Catalog ids marked `confirmation_recommended`
     * other than alarms (harmless and undoable), plus a smart call.
     */
    fun needsConfirmation(p: Proposal): Boolean = when (val t = p.target) {
        is Target.Intent -> t.id in CONFIRM_FIRST
        is Target.Smart -> t.kind == "call"
        else -> false
    }

    val CONFIRM_FIRST = setOf("CALL_CONTACT", "DIAL_CONTACT", "SEND_SMS", "SEND_EMAIL", "BLOCK_NUMBER", "WHATSAPP_MESSAGE", "TELEGRAM_MESSAGE")

    /** The command that takes [p] back, if there is one ("الغي" right after "شغل الفلاش"). */
    fun undoOf(p: Proposal): Proposal? {
        val t = p.target as? Target.Intent ?: return null
        val back = OPPOSITE[t.id] ?: return null
        return Proposal(Target.Intent(back, back, ""), 1.0, Source.REMEMBERED, "undo")
    }

    /** Commands and the command that reverses each. Extend in pairs. */
    val OPPOSITE: Map<String, String> = buildMap {
        fun pair(a: String, b: String) {
            put(a, b)
            put(b, a)
        }
        pair("SET_FLASHLIGHT_ON", "SET_FLASHLIGHT_OFF")
        pair("VOLUME_UP", "VOLUME_DOWN")
        pair("BRIGHTNESS_UP", "BRIGHTNESS_DOWN")
        pair("MUTE", "UNMUTE")
        pair("SET_DND", "DISABLE_DND")
        pair("PLAY_MEDIA", "PAUSE_MEDIA")
        put("RESUME_MEDIA", "PAUSE_MEDIA")
        pair("NEXT_MEDIA", "PREVIOUS_MEDIA")
        put("TOGGLE_FLASHLIGHT", "TOGGLE_FLASHLIGHT")
    }

    private fun words(vararg w: String): Set<String> = w.flatMap { ArabicFold.tokens(it) }.toSet()
}
