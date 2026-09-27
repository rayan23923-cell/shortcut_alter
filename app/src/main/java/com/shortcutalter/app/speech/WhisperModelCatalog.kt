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
     *
     * Each size also has a `-q5_1` quantized twin (same upstream repo, listed by whisper.cpp's
     * own models/download-ggml-model.sh). The bundled libwhisper.so has the q5_1 kernels, and
     * these files are roughly 2.5x smaller on disk and in RAM for a small accuracy cost, which
     * matters most on 4 GB phones. The full-precision entries stay so existing downloads and
     * saved selections keep working, and "tiny" stays first because it's the default.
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
            id = "tiny-q5_1",
            displayName = "Tiny — مضغوط",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin",
            approxSizeMb = 32,
            fileName = "ggml-tiny-q5_1.bin",
            qualityNote = "نفس نموذج Tiny بحجم أصغر بمرتين تقريباً وذاكرة أقل، مع فرق دقة بسيط جداً.",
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
            id = "base-q5_1",
            displayName = "Base — مضغوط",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin",
            approxSizeMb = 60,
            fileName = "ggml-base-q5_1.bin",
            qualityNote = "نفس نموذج Base بأقل من نصف الحجم والذاكرة — الأنسب للأجهزة الضعيفة " +
                "إن أردت Whisper.",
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
        WhisperModelInfo(
            id = "small-q5_1",
            displayName = "Small — مضغوط",
            downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin",
            approxSizeMb = 190,
            fileName = "ggml-small-q5_1.bin",
            qualityNote = "نفس نموذج Small بنحو خُمسَي الحجم، لكنه يبقى بطيئاً على الأجهزة الضعيفة.",
        ),
    )

    fun byId(id: String): WhisperModelInfo? = models.find { it.id == id }
}
