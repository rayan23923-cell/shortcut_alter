package com.shortcutalter.app.speech

/**
 * Which engine turns spoken audio into text for voice commands ([com.shortcutalter.app.widget.VoiceRunActivity]).
 *
 * [SYSTEM] is Android's built-in `SpeechRecognizer` — the only option before this file
 * existed. Works with zero setup, but on most devices it's backed by Google's recognizer,
 * which may need a network connection and sends audio off-device.
 *
 * [VOSK_OFFLINE] runs entirely on-device via a small Vosk model the user downloads once
 * from Settings (see [VoskModelCatalog]/[VoskModelManager]) — no network needed once that
 * one-time download is done, so voice commands keep working with the phone in airplane
 * mode or with no data connection at all.
 */
enum class SpeechEngineKind(val id: String) {
    SYSTEM("system"),
    VOSK_OFFLINE("vosk_offline"),
}
