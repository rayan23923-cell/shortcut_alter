package com.shortcutalter.core.voice

/**
 * "عدل اختصار الصبح ...", "ضيف على اختصار الصبح ...", "امسح اختصار الصبح": the user talks about a
 * shortcut they already have. [name] is the saved name, or null when no saved shortcut is
 * called that ([said] is then what they called it).
 */
data class SavedShortcutRequest(val kind: Kind, val name: String?, val said: String, val change: String = "") {
    enum class Kind { EDIT, DELETE }

    companion object {
        private val LEAD = setOf("ريان", "وميض", "يا", "ممكن", "اريد", "اريدك", "تكدر", "رجاء", "please", "can", "you")
        private val EDIT = setOf("عدل", "عدلي", "عدللي", "اعدل", "تعدل", "تعدلي", "غير", "غيرلي", "اغير", "تغير", "edit", "change")
        private val ADD = setOf("ضيف", "ضيفلي", "اضف", "زيد", "add")
        private val DELETE = setOf("امسح", "امسحلي", "تمسح", "احذف", "احذفلي", "تحذف", "حذف", "مسح", "delete", "remove")
        private val LINK = setOf("علي", "ب", "ل", "من", "to", "the", "my")
        private val SHORTCUT = setOf("اختصار", "الاختصار", "باختصار", "لاختصار", "للاختصار", "بالاختصار", "اختصاري", "shortcut")
        private val OPENERS = setOf("مال", "مالت", "اسمه", "اللي", "و", "بحيث", "حتي", "to", "so", "that")

        fun parse(text: String, names: List<String>): SavedShortcutRequest? {
            val words = ArabicFold.tokens(text).dropWhile { it in LEAD }
            val verb = words.firstOrNull() ?: return null
            val kind = if (verb in EDIT || verb in ADD) Kind.EDIT else if (verb in DELETE) Kind.DELETE else return null
            var rest = words.drop(1).dropWhile { it in LINK }
            val named = rest.firstOrNull() in SHORTCUT
            // "ضيف اختصار ..." is a new one; adding to one needs the "to": "ضيف على اختصار".
            if (verb in ADD && (!named || words[1] in setOf("اختصار", "الاختصار", "shortcut"))) return null
            if (named) rest = rest.drop(1).dropWhile { it in OPENERS }

            val name = names.filter { n -> ArabicFold.tokens(n).let { it.isNotEmpty() && startsWith(rest, it) } }
                .maxByOrNull { ArabicFold.tokens(it).size }
            if (name == null) return if (named) SavedShortcutRequest(kind, null, rest.joinToString(" ")) else null
            val after = rest.drop(ArabicFold.tokens(name).size).dropWhile { it in OPENERS }
            // Without the word "اختصار", deleting takes the whole name and nothing else.
            if (kind == Kind.DELETE && after.isNotEmpty() && !named) return null
            val change = after.joinToString(" ")
            return SavedShortcutRequest(kind, name, name, if (verb in ADD && change.isNotEmpty()) "ضيف $change" else change)
        }

        private fun startsWith(words: List<String>, name: List<String>) =
            words.size >= name.size && name.indices.all { words[it].removePrefix("ال") == name[it].removePrefix("ال") }
    }
}

/**
 * What a sentence means while a shortcut is on the table, not saved yet. Only the changes that
 * can be read for certain are named here; anything else is [Other].
 */
sealed interface DraftChange {
    data object Save : DraftChange
    data object Try : DraftChange

    /** Counted from 0; -1 is the last step. */
    data class RemoveStep(val index: Int) : DraftChange
    data class Rename(val name: String) : DraftChange
    data class Add(val what: String) : DraftChange
    data class Other(val text: String) : DraftChange

    companion object {
        private val SAVE = setOf("احفظ", "احفظه", "احفظها", "احفظلي", "خزن", "خزنه", "خزنها", "سيفه", "حفظ", "save", "it")
        private val TRY = setOf("جرب", "جربه", "جربها", "جربلي", "شغله", "شغلها", "تجربه", "try", "run", "it")
        private val FILLER = setOf("يلا", "يله", "اي", "تمام", "زين", "هسه", "الاختصار", "اوكي", "ريان", "خلص", "خلاص", "اول", "خلي", "نجربه")
        private val REMOVE = setOf("شيل", "شل", "شيللي", "امسح", "احذف", "الغي", "remove", "delete")
        private val STEP = setOf("الخطوه", "خطوه", "الخطوة", "step")
        private val LAST = setOf("الاخيره", "اخر", "اخيره", "last")
        private val ORDINALS = listOf(
            setOf("الاولي", "الاوله", "اول", "first"), setOf("الثانيه", "ثاني", "second"), setOf("الثالثه", "ثالث", "third"), setOf("الرابعه", "رابع", "fourth"), setOf("الخامسه", "خامس", "fifth"),
            setOf("السادسه"), setOf("السابعه"), setOf("الثامنه"), setOf("التاسعه"), setOf("العاشره"),
        )
        private val ADD = setOf("ضيف", "ضيفله", "ضيفلي", "اضف", "زيدله", "وبعدين", "بعدين", "وبعدها", "بعدها", "وهم", "وضيف", "add", "then")
        private val AFTER_ADD = setOf("عليه", "عليها", "اله", "الها", "خطوه", "هم", "بعد", "له", "و")
        private val CALL_IT = setOf("سميه", "سميها", "سمي", "سمه", "وسميه")
        private val ITS_NAME = setOf("اسمه", "اسمها", "الاسم", "name")
        private val AFTER_NAME = setOf("الي", "ل", "يصير", "الاختصار", "to", "it")

        fun parse(text: String): DraftChange {
            val words = ArabicFold.tokens(text)
            val meant = words.filterNot { it in FILLER }
            if (meant.isNotEmpty() && meant.all { it in SAVE } && meant.any { it != "it" }) return Save
            if (meant.isNotEmpty() && meant.all { it in TRY } && meant.any { it != "it" }) return Try
            step(words)?.let { return it }
            rename(text)?.let { return it }
            val first = words.firstOrNull() ?: return Other(text)
            val rest = words.drop(1).dropWhile { it in AFTER_ADD }
            if (first in ADD && rest.isNotEmpty()) return Add(rest.joinToString(" "))
            // "زيد الصوت" raises the volume; only "زيد عليه ..." adds to the shortcut.
            if (first == "زيد" && words.getOrNull(1) in setOf("عليه", "عليها", "خطوه") && rest.isNotEmpty()) return Add(rest.joinToString(" "))
            if (first.length >= 4 && first.startsWith("وي")) return Add((listOf(first.drop(1)) + words.drop(1)).joinToString(" "))
            return Other(text)
        }

        private fun step(words: List<String>): DraftChange? {
            if (words.firstOrNull() !in REMOVE || words.none { it in STEP }) return null
            val rest = words.drop(1).filterNot { it in STEP || it == "رقم" || it == "the" }
            val which = rest.singleOrNull() ?: return null
            if (which in LAST) return RemoveStep(-1)
            which.toIntOrNull()?.let { return if (it >= 1) RemoveStep(it - 1) else null }
            return ORDINALS.indexOfFirst { which in it }.takeIf { it >= 0 }?.let(::RemoveStep)
        }

        /** Keeps the name as it was written, not folded. */
        private fun rename(text: String): DraftChange? {
            val raw = text.trim().split(Regex("\\s+"))
            val folded = raw.map { ArabicFold.fold(it) }
            val at = folded.take(3).indexOfFirst { it in CALL_IT || it in ITS_NAME }
            if (at < 0 || folded.take(at).any { it !in setOf("خلي", "غير", "بدل", "و", "change", "its", "the", "لا") }) return null
            var from = at + 1
            while (from < raw.size && folded[from] in AFTER_NAME) from++
            val name = raw.drop(from).joinToString(" ").trim()
            return if (name.isEmpty()) null else Rename(name.take(40))
        }
    }
}
