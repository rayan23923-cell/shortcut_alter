package com.shortcutalter.core.voice

/**
 * Matches a spoken app name against the apps really installed on the phone, so a misheard
 * name still opens the right app: Google writes "حصن المسلم" as "حسن المسلم" (owner's
 * command log, 2026-12-28). Letters are compared after [ArabicFold.fold], so hamza, taa
 * marbuta and the like never count; one or two wrong letters in a longer name do not either.
 */
object AppNames {
    /** Words that only say "an app": "تطبيق حصن المسلم" is "حصن المسلم". */
    private val APP_WORDS = setOf("تطبيق", "التطبيق", "برنامج", "البرنامج", "app", "application")

    /** The installed label [spoken] means, or null when none is close enough. */
    fun closest(spoken: String, labels: List<String>): String? {
        val said = clean(spoken)
        if (said.length < 3) return null
        var best: String? = null
        var bestScore = 0.0
        for (label in labels) {
            val l = clean(label)
            if (l.length < 2) continue
            val s = similarity(said, l)
            if (s > bestScore) {
                best = label
                bestScore = s
            }
        }
        return best?.takeIf { bestScore >= MIN_SIMILARITY }
    }

    /** 1 for the same name, 0 for nothing alike (edit distance over the longer length). */
    fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val m = maxOf(a.length, b.length)
        return if (m == 0) 0.0 else 1.0 - distance(a, b).toDouble() / m
    }

    /** [spoken] as it is compared: folded, without "تطبيق" and filler words. */
    fun clean(spoken: String): String = ArabicFold.tokens(spoken)
        .filter { it !in APP_WORDS && !ArabicFold.isSoft(it) }
        .joinToString(" ")

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }

    /** One wrong letter in a five-letter name is fine; "يوتيوب" is not "تويتر". */
    const val MIN_SIMILARITY = 0.8
}
