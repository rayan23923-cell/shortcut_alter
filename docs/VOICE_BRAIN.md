# Wamid's command brain

How Wamid turns a typed or spoken sentence into one action. Written for the people and the
Claude coding agents who extend it: read this before touching anything under
`app/src/main/java/com/shortcutalter/app/brain/`, `nlu/` or `core/voice/`.

## The pipeline

```
 words ──► Utterance ──► Understanders ──► Proposals ──► Arbiter ──► Decision ──► Actuator ──► phone
 (Google            (text, N-best,     (each proposes     (one shared     (Run / Ask /        (the only code
  recogniser         partial?)          readings, never    confidence      Nothing /           that acts)
  or keyboard)                          runs anything)     scale)          Blocked)
                                                               │
                                                  unsure? ─────┴──► AI model (optional, user's key)
                                                                    adds a Source.AI proposal,
                                                                    Arbiter decides again
```

| Piece | File | Job |
|---|---|---|
| Data types | `brain/BrainModel.kt` | `Utterance`, `Target`, `Proposal`, `Decision`, `Trace` |
| Understanders | `brain/Understanders.kt` | Turn an utterance into proposals. Pure, given a `BrainContext` |
| Arbiter | `brain/Arbiter.kt` | Pure policy: run one, ask between close ones, or give up |
| Brain | `brain/Brain.kt` | Runs the understanders, asks the AI model when unsure |
| Actuator | `brain/Actuator.kt` | Runs a decision: shortcuts, catalog intents, app searches, learning |
| Executors | `nlu/IraqiIntentActionMapper.kt`, `nlu/SystemIntentCommands.kt`, `nlu/WamidVoiceIntents.kt` | How each catalog intent is carried out |
| Intent engine | `core/voice/IntentEngine.kt`, `core/voice/ArabicFold.kt` | Scores every catalog intent against the words (JVM, offline) |
| Catalog | `app/src/main/assets/iraqi_normalizer_master.json` | 105 intents, their Iraqi patterns and entities |

Entry points that use it:

* `widget/VoiceRunActivity` (the listening screen). It shows the live meaning from
  `VoiceInterpreter` (a thin view over `Brain.local`), so what is shown is what will run.
  It also asks "تقصد؟" with the `Decision.Ask` options and pins the user's pick.
* `trigger/QuickRunExecutor` (notification reply and other headless runs). Here an `Ask`
  ends as no match, because there is nobody to ask.

## The understanders

All of them read the same `Utterance` and `BrainContext` and return proposals. None of them
runs anything, and none of them decides alone.

| Understander | Source | Confidence | Reads |
|---|---|---|---|
| `DesignUnderstander` | `DESIGN` | 1.02 | "سويلي اختصار ...", "صمم ويدجت ..." (core `DesignRequest`): opens the Gemini page, see docs/GEMINI.md |
| `AppSearchUnderstander` | `APP_SEARCH` | 0.97 | "افتح يوتيوب على X" (core `ContextualCommandParser`) |
| `LearnedPhraseUnderstander` | `LEARNED` | 1.10 | Exact words that ran a shortcut before, unless they clearly mean another command |
| `ShortcutNameUnderstander` | `SHORTCUT_EXACT` / `SHORTCUT_LOOSE` | 1.05 / 0.80 | Saved shortcut names. A loose (spelling) match that means a different command is dropped (`ShortcutMeaningGuard`) |
| `RememberedIntentUnderstander` | `REMEMBERED` | 1.08 | Words the user pinned to an intent by picking it in "تقصد؟" |
| `SmartUnderstander` | `SMART` | 0.95 | Calls, alarms at a time, arithmetic (`SmartCommand`) |
| `IntentEngineUnderstander` | `INTENT_ENGINE` | engine score | The whole catalog. Only the engine's confident pick may reach `SURE`. Other readings stay offers |

The AI model (`ai/AiCommandBrain`, through the user's own Gemini or Claude key) adds
`Source.AI` proposals at 0.99. It is used only when the local decision is unsure, or for every
command if the user turned "استعمله لكل أمر" on. Even then it never overrides the user's own
words (an exact shortcut name, a learned or pinned phrase, an app search).

## The confidence scale

One scale for every source, so the arbiter can compare them:

| Value | Meaning |
|---|---|
| > 1.0 | The user's own words (exact name, learned or pinned phrase). Final |
| ≥ `Arbiter.SURE` (0.74) | Act without asking |
| ≥ `Arbiter.SUGGEST` (0.50) | Worth offering in "تقصد؟" |
| < 0.50 | Ignored |

An understander must give **honest** confidences. If it is guessing, it stays below `SURE`
and lets the arbiter ask.

## The arbiter's rules

`Arbiter.decide` is short and table-like on purpose:

1. Proposals that **mean the same** are merged (`Arbiter.meaning`). For example, an app
   search and the catalog's `APP_SEARCH`, a smart call and `DIAL_CONTACT`, or the catalog
   twins in `IntentEngine.CATALOG_EQUIVALENTS`. Agreement between understanders is not a
   close call. The merged group keeps its highest confidence and its most specific member
   (the earliest `Source`).
2. The best proposal runs if it is ≥ `SURE` and either leads the runner-up by `MARGIN` (0.05),
   or the runner-up is not sure, or it comes from a decisive source (the user's own words).
3. Otherwise, the two or three proposals ≥ `SUGGEST` are offered (`Decision.Ask`).
4. If there is nothing at all, the result is `Decision.Nothing`.

## The contract: every understood command can run

`BrainCorpusTest` fails if any catalog intent has no executor. A command that is understood
correctly but does nothing is the worst outcome, so when an intent is added to the catalog,
its executor is added in the same change:

* `IraqiIntentActionMapper`: commands built from existing shortcut steps (torch, volume, alarm…).
* `SystemIntentCommands`: commands Android does (settings screens, camera, gallery, Do Not
  Disturb, messaging apps, weather screen…). Use standard Intents only (Play policy).
* `WamidVoiceIntents`: Wamid's own features (`WAMID_*`: prayer times, Qibla…).

An intent "needs its entity" (e.g. `OPEN_APP` without an app name) only when it can't run
without one. So "دز واتساب" alone still opens WhatsApp.

## The corpus: how to change the brain

`app/src/test/resources/brain/corpus.tsv` lists real sentences and where each must lead:

```
شغل فلاش الموبايل	shortcut:تشغيل الفلاش|intent:SET_FLASHLIGHT_ON
طفي الفلاش	intent:SET_FLASHLIGHT_OFF	the opposite shortcut must not run
افتح يوتيوب على الصيصان	search:YOUTUBE
```

`BrainCorpusTest` runs every line through the real catalog and a typical shortcut library
(the `@library` line), with no AI involved. Failures print the top proposals with their
confidences, so you can see which understander was wrong.

**Workflow when a user sentence goes wrong:**

1. Add the sentence to `corpus.tsv` with what it should do. Watch it fail.
2. Fix it at the right level, in this order of preference:
   * **Missing words** (a new Iraqi way to say an existing command): add patterns to the
     catalog JSON (`tools/voice/add_dialects.py`, or edit with
     `json.dumps(ensure_ascii=False, indent=1, separators=(',', ': '))`).
   * **A word family** (synonyms, filler and phone words like "الموبايل" or "مالتي"):
     `core/voice/ArabicFold.kt` concepts and soft words. One edit helps every command.
   * **A new kind of request**: a new `Understander` (add it to `Brain.understanders`).
   * **How to choose**: `Arbiter`. This is rarely needed. Change it only with a corpus run.
3. Run all the checks. None may drop:

   ```
   ./gradlew :core:test --tests '*IntentEngine*'
   ./gradlew :app:testDebugUnitTest --tests '*brain*' --tests '*nlu*' --tests '*trigger*'
   ```

   `IntentEngineCatalogEvalTest` (core) checks every catalog template and
   `IntentEngineRealSpeechTest` checks everyday speech.

Never special-case one sentence in Kotlin (`if (text == ...)`). Fix the word family, the
catalog or the policy, so that every similar sentence gets fixed too.

## Conversation (confirm, cancel, correct)

`brain/Conversation.kt` (pure, `ConversationTest`) reads what the user says *around* a
request. `VoiceRunActivity.converse` drives it:

* **Confirm first**: `Conversation.needsConfirmation` covers calls and messages
  (`CONFIRM_FIRST`). The screen asks "اتصل بأحمد؟". Yes runs it. No cancels it. A
  correction ("لا قصدي امي") or a new sentence is thought through again.
* **After running**: the mic stays open a few seconds, but only while the screen is in front.
  "الغي" runs `Conversation.undoOf` (the `OPPOSITE` pairs). "لا قصدي ..." undoes the request
  and runs the correction. Any other sentence runs as the next command, with no need to call
  the assistant again.
* `Reply` words (`YES`, `NO`, `CORRECTION`, `FILLER`) are word families. Extend them there,
  and add a case to `ConversationTest`. Both behaviours can be turned off in Settings >
  Assistant > Conversation (`ConversationSettings`).

## Locked phone

`brain/LockScreenPolicy` decides, in one place, what runs while the phone is locked, like Siri:
harmless switches (flashlight, volume, brightness, ringer, timer, alarm, do-not-disturb, media
keys, a spoken answer) run straight from the lock screen. Anything that opens an app, shows
private content or reaches someone (calls, messages, contacts, gallery, settings, app search)
makes `Actuator` show the system unlock prompt over the listening screen
(`requestDismissKeyguard`) and carry on by itself once unlocked. A saved shortcut runs locked
only if every step is in `SAFE_STEPS`. To allow a new action on the lock screen, add its step
type to `SAFE_STEPS` (or its intent id to `SAFE_INTENTS`), and only if it reveals nothing and
contacts no one. `LockScreenPolicyTest` holds the examples.

## Learning on the phone

* A shortcut that ran from the user's exact words is learned (`QuickRunStore.learn`). A loose
  spelling match is never learned, so a wrong guess can't stick.
* An intent picked in "تقصد؟" is pinned to those words (`VoiceHabits`, `Source.REMEMBERED`).
* Every run adds a small per-intent prior (`VoiceHabits.priorFor`). This breaks ties toward
  what the user usually means.
* Settings > Assistant can clear what was learned.

## Wake word ("ريان")

The assistant answers to its name, Hey-Siri style, fully on the phone, and since 2026-12-31
(owner's choice) with nothing to teach: TinyASR hears the name as a word.

* `app/wake/NameEar`: a loudness gate against the room's own noise floor opens a take only
  while someone speaks (with 0.4 s before it); 1.2 s of quiet closes it, a long stretch is cut
  at 10 s. Inside a take TinyASR's text is checked after every 64 ms of sound. Once the name is
  there, the end of the sentence or a 0.6 s pause wakes the assistant, with any words said
  after the name (`VoiceRunActivity.EXTRA_SAID`): "ريان شغل الفلاش" runs at once.
* `app/wake/NameSpotter` finds the name in the text: folded spelling, "يا"/"و" in front, one
  letter added ("رايان"), never one swapped ("ريال"). `NameSpotterTest` holds the cases.
  The name is not passed to TinyASR as an expected phrase: on the owner's recording that made
  it write the name where there was side talk.
* `app/wake/WakeWordService`: a microphone foreground service with a visible notification. It
  pauses while any `VoiceRunActivity` is open. Every 10 minutes it logs what listening cost
  ("ear: N min on, bursts, s of speech, model s"): the battery numbers come from there.
* `app/wake/WakeWordSetupActivity`: the name, "try it", always-listen, the power-button way.
  It needs the TinyASR model of the user's language; otherwise it sends the user to download it.
* No audio is recorded or kept. Builds before 2026-12-31 kept six takes of the name and the
  «أوامري بصوتي» recordings; `WakeWordStore` deletes them once. The old ear (MFCC/DTW and
  Google's speech_embedding via LiteRT, `core/wake`) is gone with them.
* Measured: TinyASR wrote "ريان" for every call on the owner's recording of 2026-12-25 and "ما
  أقول" for one stretch of side talk. On a 4-core server, one thread, low-CPU mode, speech costs
  about 0.13 s of CPU per second heard; silence never reaches the model.

## Speech input

`speech/SpeechEngines` picks the recogniser for every screen. Since 2026-12-31 (owner's choice)
it is **TinyASR, on the phone, always**: Telegram's models (Apache-2.0), one per language or
family, downloaded once from Settings > Voice > Speech recognition (`speech/SpeechLanguagesActivity`,
`speech/TinyAsrModel`: all 38 packs of the pinned commit, pinned addresses, SHA-256 checked, one
at a time or all at once). Arabic comes down by itself on Wi-Fi at first start (`autoDownload`,
once). The user listens in one language at a time (`TinyAsrModel.language`, default `ar-IQ`);
a screen with a language of its own (dictation) uses TinyASR when that language is downloaded.
`speech/TinyAsrSession` runs it; it gives one guess, not five; shortcut names go in as
expected phrases. The native library is `tools/tinyasr` (Rust, arm64 only; the built `.so` is
committed, `build.sh` rebuilds it).

Google's recogniser (`speech/SystemSpeechSession`, 5 alternatives, biasing on Android 13+) is
used only when the user turns "Use Google online" on, or while the language isn't downloaded
yet. ML Kit GenAI (`speech/MlKitSpeechSession`) stays as the offline path on those phones when
Google is chosen and there is no internet.

Measured on the owner's own recording (32 sentences, 2026-12-26, `ar-IQ`): almost every word right
("شغل الفلاش", "اتصل بأمي", "نزل الإضاءة شوية", "شغل أغنية كاظم الساهر" word for word); the slips
were small ("شقد" for "شكد", "صحين" for "صحيني"). The earlier open models (Moonshine tiny-ar,
Whisper) got about one command in three wrong. The brain on TinyASR's text: the corpus block
"TinyASR (ar-IQ) on the owner's own recording". About 0.35 s per sentence on a server.

## Conversation, answers and the command log

- `brain/FollowUp.kt`: "بعد", "اقل", "طفيه", "مرة ثانية" continue the last command for 3 minutes
  (`ConversationMemory`). It runs first, so a bare "بعد" never reaches the catalog.
- `Brain.split`: "شغل الفلاش وعلي الصوت" runs two commands. Every part must be a sure run on its own,
  otherwise the sentence is understood as one.
- `brain/Answers.kt`: questions (time, battery, weather, prayer, next alarm, math) are answered out
  loud instead of opening a screen (`QuickRunOutcome.Answered`).
- `brain/CommandLog.kt`: what the recognizer heard, what was decided and whether it ran. The owner
  shares it from Settings > Voice; turn its failing lines into corpus rows.
- Engine rules worth knowing: a preposition in a pattern weighs a fixed 0.3; a pattern that is only a
  verb ("شغل") pays more for each unexplained noun, so "شغل الواتساب" opens the app.
- The ten everyday commands (call, message, alarm, timer, reminder, open app, flashlight,
  volume/brightness, music, weather/prayer) have their own corpus block. Keep it green.

## Voice memos (`memo/`)

A recording (`VoiceNoteRecordingService`: the floating button, "سجل مذكرة صوتية", or Home > Tools) becomes a memo:
text where every word can be tapped, heard on its own and corrected.

- `MemoStore` keeps `Music/voice_notes/<name>.m4a` with its text in `<name>.json`. TinyASR hears the recording
  decoded to 16 kHz (`MemoSound`, in the cache); word clips play from those same samples (`MemoPlayer`).
- Alternatives come from `tools/tinyasr/alternatives.patch`: each word's sound is searched again with all before it fixed, and
  the choices are scored by how well the next word follows. Our addition to TinyASR, applied by `build.sh`.
- `core/memo/MemoText` decides what is offered (`choices`), typed ahead (`complete`), underlined as unsure
  (`isUnsure`) and played (`clip`). `MemoCorrections` remembers corrections: offered first next time, and given to
  TinyASR as words to expect.
- `TinyAsrTest` with `WAMID_TINYASR_DIR` runs the real engine on a real recording.
