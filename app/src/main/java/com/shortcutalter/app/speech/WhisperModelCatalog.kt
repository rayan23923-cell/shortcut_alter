package com.shortcutalter.app.speech

/**
 * One downloadable offline Whisper model — see https://huggingface.co/ggerganov/whisper.cpp
 * for the full set of official `ggml-*.bin` conversions this app's whisper-android dependency
 * (a prebuilt whisper.cpp AAR) loads directly. Unlike [VoskModelInfo], a single Whisper model
 * is multilingual (Arabic/Iraqi speech included) rather than one download per language — [id]
 * only distinguishes model *size*, trading download size/speed for accuracy.
 */
data class WhisperModelInfo(
    val id: String,
    val displayName: String,
    val downloadUrl: String,
    val approxSizeMb: Int,
    /** The file name Whisper.loadModel expects on disk — kept separate from [id] so this
     * app's own stable key doesn't have to be the exact upstream file name. */
    val fileName: String,
    val qualityNote: String,
)

object WhisperModelCatalog {
    /**
     * All three are the multilingual `ggml-*.bin` conversions (not the `.en`-suffixed
     * English-only ones) since Arabic/Iraqi support is this app's whole reason for offering
     * Whisper at all (see [VoskModelCatalog]'s own doc comment on the same point for Vosk).
     * Sizes are the well-known official ggml conversion sizes (whisper.cpp's own README).
     */
    val models: List<WhisperModelInfo> = listOf(
        WhisperModelInfo(
            id = "tiny",
            displayName = "Tiny",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin",
            approxSizeMb = 75,
            fileName = "ggml-tiny.bin",
            qualityNote = "الأسرع والأخف حجماً، لكنه الأقل دقة من بين نماذج ويسبر الثلاثة.",
        ),
        WhisperModelInfo(
            id = "base",
            displayName = "Base",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin",
            approxSizeMb = 142,
            fileName = "ggml-base.bin",
            qualityNote = "توازن جيد بين السرعة والدقة — الخيار المُوصى به لمعظم الأجهزة.",
        ),
        WhisperModelInfo(
            id = "small",
            displayName = "Small",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin",
            approxSizeMb = 466,
            fileName = "ggml-small.bin",
            qualityNote = "الأدق بين الثلاثة، لكنه الأبطأ والأكبر حجماً — قد يستغرق التفريغ " +
                "ثوانٍ أطول على الأجهزة الأضعف.",
        ),
    )

    fun byId(id: String): WhisperModelInfo? = models.find { it.id == id }
}
