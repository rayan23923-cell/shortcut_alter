package com.shortcutalter.app.widget

import java.util.Locale

/**
 * Bilingual (Arabic/English) feedback strings for [VoiceRunActivity]. Which language is
 * used for a given voice command is decided by the language *that command was spoken in*
 * (see [detectLanguage]), not a fixed app-wide setting — a household that mixes Arabic and
 * English shortcut names always hears the answer in the same language it asked in, the way
 * a bilingual person would answer back in kind rather than in whatever language their phone
 * happens to be set to.
 */
object VoiceMessages {
    /** Arabic script (main block + supplement) anywhere in [text] counts as Arabic — a
     * command is either spoken in Arabic or it isn't, there's no meaningful "mostly
     * Arabic" middle ground worth detecting more precisely than that. */
    fun detectLanguage(text: String): Locale =
        if (text.any { it in '؀'..'ۿ' || it in 'ݐ'..'ݿ' }) Locale("ar") else Locale.ENGLISH

    private fun isArabic(locale: Locale) = locale.language == "ar"

    fun ran(locale: Locale, name: String): String =
        if (isArabic(locale)) "تم تنفيذ \"$name\"" else "Ran \"$name\""

    fun queuedForUnlock(locale: Locale, name: String): String =
        if (isArabic(locale)) "سيتم تشغيل \"$name\" بعد فتح القفل" else "Will run \"$name\" once you unlock"

    fun noMatch(locale: Locale, query: String): String =
        if (isArabic(locale)) "لم يتم العثور على تطابق مع \"$query\"" else "No match found for \"$query\""

    /** `SmartCommand` already spoke for itself (the computed answer, the call it placed...)
     * via its own "Show Result" step/notification — this is only the generic acknowledgment
     * this activity's own single spoken line falls back to when it has nothing more specific
     * to say than "something happened". */
    fun smartHandled(locale: Locale): String =
        if (isArabic(locale)) "تم" else "Done"

    /** Spoken the moment the robot wakes from a physical trigger (shake, volume button,
     * headset button) rather than a direct tap — "يصحا من نومه ... ويقول نعم او انا جاهز",
     * confirming out loud that it's actually listening before the user starts talking. */
    fun readyGreeting(locale: Locale): String =
        if (isArabic(locale)) "نعم، أنا جاهز" else "Yes, I'm ready"

    fun didNotCatch(locale: Locale): String =
        if (isArabic(locale)) "لم يتم التقاط الصوت بوضوح" else "Didn't catch that"

    fun networkError(locale: Locale): String =
        if (isArabic(locale)) "خطأ في الشبكة" else "Network error"

    fun microphoneError(locale: Locale): String =
        if (isArabic(locale)) "خطأ في الميكروفون" else "Microphone error"

    fun needsMicPermission(locale: Locale): String =
        if (isArabic(locale)) "يحتاج إلى إذن الميكروفون للاستماع" else "Needs microphone access to listen"

    fun recognitionError(locale: Locale): String =
        if (isArabic(locale)) "خطأ في التعرف على الصوت" else "Speech recognition error"
}
