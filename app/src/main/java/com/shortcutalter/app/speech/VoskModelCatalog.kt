package com.shortcutalter.app.speech

/**
 * One downloadable offline Vosk speech model — see https://alphacephei.com/vosk/models for
 * the full catalog; this app only lists options actually usable on a phone's storage/download
 * budget. [id] is this app's own stable key (survives alphacephei renaming a model between
 * versions; [SpeechEngineStore] persists this, not [folderName]). [folderName] is the name
 * Vosk expects the model's own subdirectory to have once its .zip is extracted (a Vosk model
 * .zip contains exactly one top-level folder by this name) — see [VoskModelManager].
 */
data class VoskModelInfo(
    val id: String,
    val languageCode: String,
    val displayName: String,
    val downloadUrl: String,
    val approxSizeMb: Int,
    val folderName: String,
    /** Shown in Settings under this model's chip — honest about acoustic-model/dialect
     * coverage instead of presenting every language as equal quality. Null for models with
     * nothing unusual to flag (e.g. English, well-covered by its small model). */
    val qualityNote: String? = null,
)

object VoskModelCatalog {
    /**
     * Arabic has no offline Vosk model trained on Iraqi speech specifically — every option
     * below is Modern Standard Arabic or another dialect's acoustic model. Two are listed on
     * purpose (small vs. more accurate) so a user who prioritizes Arabic/Iraqi recognition
     * quality over download size has that choice, rather than this app silently picking one
     * for them. Whichever one transcribes the audio, the *text* it produces still goes
     * through this app's own Iraqi-dialect matching (`VoiceLanguageRegistry`'s `IraqiPack`,
     * see docs/SMART_AI_PLAN.md Phase 7) exactly like text from the system engine does — the
     * dialect-awareness gap that exists is specifically in the acoustic model (how well raw
     * Iraqi speech gets turned into any Arabic text at all), not in command matching
     * afterward.
     */
    val models: List<VoskModelInfo> = listOf(
        VoskModelInfo(
            id = "en-small",
            languageCode = "en",
            displayName = "English",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
            approxSizeMb = 40,
            folderName = "vosk-model-small-en-us-0.15",
        ),
        VoskModelInfo(
            id = "ar-small-tn",
            languageCode = "ar",
            displayName = "العربية — خفيف",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-ar-tn-0.1-linto.zip",
            approxSizeMb = 158,
            folderName = "vosk-model-small-ar-tn-0.1-linto",
            qualityNote = "نموذج تونسي اللهجة أصلاً (لا يوجد نموذج عراقي مخصص متاح) — " +
                "الأخف حجماً، لكن دقته على الكلام العراقي محدودة.",
        ),
        VoskModelInfo(
            id = "ar-mgb2",
            languageCode = "ar",
            displayName = "العربية — أدق (فصحى)",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-ar-mgb2-0.4.zip",
            approxSizeMb = 318,
            folderName = "vosk-model-ar-mgb2-0.4",
            qualityNote = "مدرَّب على نشرات إخبارية عربية فصحى (MGB2) — أدق مع الفصحى " +
                "والعبارات الرسمية من النموذج التونسي، وأكبر حجماً؛ ليس مدرَّباً على " +
                "اللهجة العراقية تحديداً أيضاً.",
        ),
    )

    fun byId(id: String): VoskModelInfo? = models.find { it.id == id }

    fun defaultForLanguageCode(code: String): VoskModelInfo? = models.find { it.languageCode == code }
}
