# On-device speech to text: Vosk vs Whisper (and what else is out there)

Target: live mic voice commands in Iraqi Arabic and English on low-end Android, with the
Tecno Pova 3 (MediaTek Helio G88: 2× Cortex-A75 + 6× Cortex-A55, 4–6 GB RAM) as the
reference device.

**How these numbers were gathered.** The session that wrote this could not download model
weights or audio datasets (Hugging Face and alphacephei.com are blocked from it), so
nothing below was measured on a device. Accuracy figures come from published results
(cited per row) and this repo's own Vosk training report. Latency and RAM are estimates
from whisper.cpp's and Vosk's published figures scaled to an A75-class CPU, and are
marked as such. The last section says how to confirm them on a real Pova 3.

## What the app already has

Both on-device engines are already shipped behind Settings → speech engine
(`SpeechEngineKind`), so this is not a "should we add Whisper" question anymore:

| Engine | Where | How it listens |
|---|---|---|
| Vosk, Iraqi v2 (`ar-iq-v2`) | bundled in the APK, `VoskModelCatalog` | streaming, partial results while you talk |
| Vosk, English small (`en-small`) and two MSA/Tunisian Arabic models | downloaded | streaming |
| Whisper tiny / base / small (multilingual) via whisper.cpp AAR | downloaded, `WhisperModelCatalog` | records until ~1.2 s of silence, then transcribes the whole clip |

## Comparison

| | Vosk Iraqi v2 | Vosk EN small | Whisper tiny | Whisper base | Whisper small |
|---|---|---|---|---|---|
| Size on disk | 26 MB (bundled) | 40 MB | 75 MB (32 MB q5_1) | 142 MB (60 MB q5_1) | 466 MB (190 MB q5_1) |
| Iraqi Arabic accuracy | **36% WER** on unseen real Iraqi speech (repo's `assets/vosk/README.md`) | n/a | poor: roughly 60%+ WER on FLEURS Arabic, which is read MSA; dialect is worse | roughly 50% WER on FLEURS Arabic | roughly 30% WER on FLEURS Arabic |
| English accuracy (LibriSpeech clean) | n/a | ~10% WER (alphacephei model table) | ~7.5% | ~5% | ~3.5% |
| Both languages in one model | no | no | yes | yes | yes |
| Time from end of speech to text on Pova 3 (estimate) | well under 0.5 s | well under 0.5 s | ~1.2 s silence wait + ~1–2 s | ~1.2 s + ~3–5 s | ~1.2 s + ~15 s or more |
| Model load per session | once, then cached (`VoskModelCache`) | same | reloaded every session (<1 s) | reloaded (~1 s) | reloaded (several s) |
| Peak RAM (estimate) | ~100–200 MB | ~100–200 MB | ~150–250 MB | ~250–400 MB | ~600–900 MB |
| Live partial text | yes | yes | no | no | no |

Whisper FLEURS figures are from the Whisper paper's per-language appendix (Radford et al.,
2022) and are rounded; they are on read news-style MSA, so Iraqi command speech will score
worse. whisper.cpp always runs the encoder over a fixed 30 s window, so a 2 s command costs
about as much as a 30 s one; that is why Whisper's latency barely improves for short
commands.

## Verdict

**No other engine is a clear winner for live mic commands on a Pova-3-class phone.**

- **Iraqi Arabic:** Vosk Iraqi v2 is the best option available. It is the only model
  trained on Iraqi speech, it is by far the smallest, and it streams. Whisper only
  catches up at `small`, which takes 15 s or more per command on this CPU.
- **English:** Whisper tiny and base are more accurate than Vosk small, but they add
  several seconds per command. Vosk is the better default for live commands, and
  Whisper base is a reasonable opt-in for people who value accuracy over speed.
- **Mixed Arabic and English:** this is Whisper's one structural advantage, because a
  single model handles both. With Vosk the user has to pick one language model.

## Changes in the draft PR

Both changes stay inside the existing Whisper setting and default to today's behavior.

1. **Quantized Whisper models** (`tiny-q5_1`, `base-q5_1`, `small-q5_1`). They are the
   same models at roughly 40% of the download and memory, with a small accuracy cost.
   The bundled `libwhisper.so` already includes the q5_1 kernels. On a 4 GB phone,
   base-q5_1 is the largest Whisper model worth offering.
2. **A Whisper language setting** (Auto / Arabic / English). The app used to always pass
   `language = "auto"`, and auto-detection is least reliable on 1–3 s clips; dialectal
   Arabic is sometimes detected as another language. Pinning the language removes that
   failure mode.

## Other options considered

- **sherpa-onnx (k2):** a good Android runtime with real streaming zipformer models, but
  there is no public Arabic or Iraqi streaming model for it. Running Whisper through it
  gives Whisper's accuracy with a different runtime, so it is no improvement.
- **Moonshine:** small encoder-decoder models that scale compute with clip length instead
  of a fixed 30 s window. Arabic variants have been reported but were not checked here,
  and they would be MSA-trained, not Iraqi. Worth a look if one exists with an Android
  runtime.
- **Android's own on-device recognizer** (`SpeechRecognizer.createOnDeviceSpeechRecognizer`,
  API 31+): nothing to download in-app, but it depends on the phone's installed Google
  language packs. Whether offline Arabic is available on HiOS/Pova 3 is unknown.

## What would actually move accuracy

1. **Vosk grammar mode for commands.** The Iraqi v2 model ships a graph that supports a
   restricted phrase list, but `VoskSpeechSession` never passes one (`Recognizer(model,
   rate)` with no grammar). Constraining recognition to the app's command phrases plus
   `[unk]` is typically the single biggest accuracy gain for command-and-control. The
   trade-off is that free-form input (message text, AI fallback) needs a second,
   unconstrained pass.
2. **Fine-tuning Whisper tiny or base on the same 25 h of Iraqi speech** used for Vosk
   v2, then converting to ggml q5_1. That is the only path to a Whisper that
   understands Iraqi dialect at a size the Pova 3 can run.

## How to confirm on a real Pova 3

For each engine, record 20 real Iraqi commands and 20 English commands from
`docs/VOICE_COMMANDS_CATALOG.md`. Note what the app heard (it is shown on the voice
screen) and time from end of speech to result. Word error rate on those 40 clips, plus
the median delay, is enough to confirm or overturn the verdict above.
