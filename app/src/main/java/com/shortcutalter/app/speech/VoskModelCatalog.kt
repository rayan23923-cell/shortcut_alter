package com.shortcutalter.app.speech

/**
 * One downloadable offline Vosk speech model — see https://alphacephei.com/vosk/models for
 * the full catalog; this app only lists the smallest option per language actually usable on
 * a phone's storage/download budget. [folderName] is the name Vosk expects the model's own
 * subdirectory to have once its .zip is extracted (a Vosk model .zip contains exactly one
 * top-level folder by this name) — see [VoskModelManager].
 */
data class VoskModelInfo(
    val languageCode: String,
    val displayName: String,
    val downloadUrl: String,
    val approxSizeMb: Int,
    val folderName: String,
)

object VoskModelCatalog {
    /**
     * Arabic has no "small" Vosk model the way English does — the smallest one published
     * (`vosk-model-small-ar-tn-0.1-linto`) is a Tunisian-Arabic acoustic model, at ~158MB
     * still four times the English model's size, and not trained specifically on Iraqi
     * speech. It is the best available small-ish offline option today, not a perfect match
     * — flagged here and in the Settings copy rather than presented as equivalent quality.
     */
    val models: List<VoskModelInfo> = listOf(
        VoskModelInfo(
            languageCode = "en",
            displayName = "English",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
            approxSizeMb = 40,
            folderName = "vosk-model-small-en-us-0.15",
        ),
        VoskModelInfo(
            languageCode = "ar",
            displayName = "العربية",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-ar-tn-0.1-linto.zip",
            approxSizeMb = 158,
            folderName = "vosk-model-small-ar-tn-0.1-linto",
        ),
    )

    fun byLanguageCode(code: String): VoskModelInfo? = models.find { it.languageCode == code }
}
