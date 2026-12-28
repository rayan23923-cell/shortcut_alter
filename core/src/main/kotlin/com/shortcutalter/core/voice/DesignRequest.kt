package com.shortcutalter.core.voice

/**
 * "سويلي اختصار يطفي الصوت", "صمم ويدجت للطقس", "make a shortcut that ...": the user asks for
 * something new to be built, not run. [body] is what it should be, folded ([ArabicFold.fold]).
 */
data class DesignRequest(val widget: Boolean, val body: String) {
    companion object {
        private val CREATE = setOf(
            "سوي", "سويلي", "سولي", "سويلنا", "سو", "اسوي", "تسوي", "تسويلي", "اعمل", "اعملي", "اعمللي", "اصنع", "اصنعلي", "صمم", "صمملي", "صممي",
            "انشي", "انشيلي", "انشء", "انشا", "انشاء", "انشئ", "انشئلي", "انشالي", "ابني", "ابنيلي", "ركب", "ركبلي", "ضيف", "ضيفلي", "اضف", "اضفلي", "خلق", "اخلق",
            "create", "make", "build", "design", "add",
        )

        /** Wanting is weaker: "اريد اختصار الطقس" may just mean the shortcut that exists. */
        private val WANT = setOf("اريد", "اريدلك", "ابي", "ابغي", "احتاج", "عايز", "بدي", "want", "need")
        private val SHORTCUT = setOf("اختصار", "اختصارات", "الاختصار", "الاختصارات", "اختصاري", "shortcut")
        private val WIDGET = setOf("ويدجت", "ودجت", "ويدجيت", "ودجيت", "ويدجات", "ودجات", "ويجت", "ويدجتات", "ودجتات", "ودجه", "ويدجه", "الويدجت", "الودجت", "الويجت", "widget")

        /** How Google writes "ويدجت" in Iraqi speech (owner's command log, 2026-12-28). */
        private val MISHEARD_WIDGET = setOf("وجد", "وجهد", "وجهك", "وجت", "ويجد")

        /** May stand between the parts without changing them. */
        private val LINK = setOf(
            "ريان", "وميض", "ممكن", "تكدر", "رجاء", "لي", "الي", "هسه", "جديد", "جديده", "واحد", "وحده", "منك", "انت",
            "please", "can", "you", "me", "a", "an", "new", "i",
        )
        private val OPENERS = setOf("اللي", "الي", "حتي", "مال", "مالت", "حق", "عن", "الذي", "that", "which", "to", "for", "of", "جديد", "جديده", "new")

        /** [text] with a misheard "ويدجت" put right, for Gemini and for the screen. */
        fun corrected(text: String): String {
            if (parse(text)?.widget != true) return text
            val words = text.trim().split(Regex("\\s+"))
            val at = words.indexOfFirst { ArabicFold.fold(it) in WIDGET || ArabicFold.fold(it) in MISHEARD_WIDGET }
            return words.mapIndexed { i, w -> if (i == at && ArabicFold.fold(w) in MISHEARD_WIDGET) "ويدجت" else w }.joinToString(" ")
        }

        fun parse(text: String): DesignRequest? {
            val words = ArabicFold.tokens(text)
            val at = words.indexOfFirst { it in SHORTCUT || it in WIDGET || it in MISHEARD_WIDGET }
            if (at < 1) return null
            val before = words.subList(0, at)
            if (before.any { it !in CREATE && it !in WANT && it !in LINK }) return null
            val widget = words[at] !in SHORTCUT
            val rest = words.drop(at + 1)
            val body = rest.dropWhile { it in OPENERS }
            if (before.none { it in CREATE }) {
                if (before.none { it in WANT }) return null
                if (!widget && rest.firstOrNull() !in OPENERS && body.firstOrNull()?.startsWith("ي") != true) return null
            }
            // "سوي ويدجت" with nothing more opens the widget gallery, which the catalog does.
            if (widget && body.isEmpty()) return null
            return DesignRequest(widget, body.joinToString(" "))
        }
    }
}
