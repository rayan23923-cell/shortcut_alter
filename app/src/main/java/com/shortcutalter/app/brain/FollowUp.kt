package com.shortcutalter.app.brain

import com.shortcutalter.core.voice.ArabicFold

/**
 * Short sentences that only make sense after the last request, like with Siri: "ارفع الصوت"
 * then "بعد" (more), "اقل" (less), "طفيه" (turn *it* off), "شغله" (back on), "عيدها" (again).
 * Pure: [read] gets the sentence and the last request that ran ([BrainContext.last], kept a
 * few minutes by [ConversationMemory]) and says what the sentence means now. Covered by
 * FollowUpTest. To support a new kind, add its words and families here, in pairs.
 */
object FollowUp {
    private fun words(vararg w: String): Set<String> = w.flatMap { ArabicFold.tokens(it) }.toSet()

    private val MORE = words("بعد", "اكثر", "أكثر", "زيد", "زيده", "زيدها", "زود", "زوده", "زودها", "كمان", "هم", "زياده", "اكو بعد", "more")
    private val LESS = words("اقل", "أقل", "قلله", "قللها", "خففه", "خففها", "نزله", "نزلها", "وطيه", "وطيها", "less")
    private val OFF_IT = words("طفيه", "طفيها", "اطفيه", "اطفيها", "سكره", "سكرها", "وقفه", "وقفها", "بطله", "بطلها", "اغلقه", "اغلقها", "عطله", "عطلها")
    private val ON_IT = words("شغله", "شغلها", "ولعه", "ولعها", "فتحه", "افتحه", "فعله", "فعلها", "رجعه", "رجعها", "رجعلي")
    private val AGAIN = words("مره", "ثانيه", "ثاني", "عيدها", "عيده", "اعيدها", "كررها", "كرره", "نفس", "الشي", "again", "repeat")
    private val FILLER = words("يا", "ريان", "شوي", "شويه", "شوية", "هواي", "كلش", "بس", "و", "رجاء", "حبيبي", "عيني", "هم", "لو", "سمحت", "مثل", "قبل")

    /** Steps that a "more" repeats and a "less" turns around. */
    private val STEP_UP_DOWN = mapOf("VOLUME_UP" to "VOLUME_DOWN", "BRIGHTNESS_UP" to "BRIGHTNESS_DOWN")
    private val REPEATABLE = setOf("VOLUME_UP", "VOLUME_DOWN", "BRIGHTNESS_UP", "BRIGHTNESS_DOWN", "NEXT_MEDIA", "PREVIOUS_MEDIA")

    /** On / off variants of the same thing. */
    private val ON_OFF = listOf(
        "SET_FLASHLIGHT_ON" to "SET_FLASHLIGHT_OFF",
        "UNMUTE" to "MUTE",
        "SET_DND" to "DISABLE_DND",
        "PLAY_MEDIA" to "PAUSE_MEDIA",
        "RESUME_MEDIA" to "PAUSE_MEDIA",
    )

    /** What [text] means after [last], or null when it isn't a follow-up of it. */
    fun read(text: String, last: Proposal?): Proposal? {
        if (last == null) return null
        val tokens = ArabicFold.tokens(text)
        if (tokens.isEmpty() || tokens.size > 4) return null
        // "هم" is both "again/also" and a filler: only words that carry the meaning are counted.
        val core = tokens.filterNot { it in FILLER && it !in MORE && it !in AGAIN }.ifEmpty { tokens }
        val lastId = (last.target as? Target.Intent)?.id
        fun intent(id: String) = Proposal(Target.Intent(id, id, ""), CONFIDENCE, Source.FOLLOW_UP, "after ${CommandLog.label(last)}")
        return when {
            core.all { it in LESS || it in FILLER } && core.any { it in LESS } -> when (lastId) {
                null -> null
                in STEP_UP_DOWN -> intent(STEP_UP_DOWN.getValue(lastId))
                in STEP_UP_DOWN.values -> intent(lastId)
                else -> null
            }
            core.all { it in MORE || it in FILLER } && core.any { it in MORE } ->
                if (lastId in REPEATABLE) intent(lastId!!) else null
            core.all { it in OFF_IT || it in FILLER } && core.any { it in OFF_IT } ->
                ON_OFF.firstOrNull { (on, off) -> lastId == on || lastId == off }?.second?.let(::intent)
            core.all { it in ON_IT || it in FILLER } && core.any { it in ON_IT } ->
                ON_OFF.firstOrNull { (on, off) -> lastId == on || lastId == off }?.first?.let(::intent)
            core.all { it in AGAIN || it in MORE || it in FILLER } && core.any { it in AGAIN } ->
                last.copy(confidence = CONFIDENCE, source = Source.FOLLOW_UP, note = "again")
            else -> null
        }
    }

    /** Above every on-device guess: right after a request, these words mean that request. */
    const val CONFIDENCE = 1.07
}

/** The last request that ran, for [FollowUp] (in memory, a few minutes, like a conversation). */
object ConversationMemory {
    private const val KEEP_MS = 3 * 60_000L
    @Volatile private var last: Proposal? = null
    @Volatile private var at = 0L

    fun remember(p: Proposal, now: Long = System.currentTimeMillis()) {
        last = p
        at = now
    }

    fun last(now: Long = System.currentTimeMillis()): Proposal? = last?.takeIf { now - at <= KEEP_MS }
}

/** Reads a sentence as a follow-up of [BrainContext.last]. */
val FollowUpUnderstander = Understander { u, ctx -> listOfNotNull(FollowUp.read(u.text, ctx.last)) }
