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

The assistant answers to its name, Hey-Siri style, fully on the phone:

* `core/wake/` (pure Kotlin, `WakeWordTest`): `Mfcc` features, `Dtw` matching, `WakeWordModel`
  (learned from 3 recordings of the user saying the name, `enroll` rejects an odd take),
  and `WakeWordDetector` (a streaming 10 ms loudness gate; MFCC + DTW run once per burst of
  speech, also on the start of a longer sentence such as "ريان شغل الفلاش").
* `app/wake/`: `WakeWordSetupActivity` (record, try live, sensitivity, always-listen switch,
  forget), `WakeWordStore` (settings, assistant name, model file), and `WakeWordService` (a
  microphone foreground service with a visible notification). It pauses while any
  `VoiceRunActivity` is open, because Google's recogniser needs the mic.
* No audio leaves the phone. The enrollment takes are kept on the phone only. Opening the assistant from the background needs "display over other apps". Without
  it, a heads-up notification is shown instead.
* False wakes are stopped by two gates besides the distance. The **cohort** gate compares the
  sound with the recordings and with the same recordings reversed: noise is equally close to
  both, the real name is much closer forwards. The **length** gate rejects knocks and long sounds.
  Enrollment refuses a take that is noise.
* Two more gates learn on the phone. **Background**: the detector keeps the last ~20 bursts of
  everyday talk that were clearly not the name, and a burst must be much closer to the name
  than to that talk (`BACKGROUND_MAX`), which stops ordinary conversation from waking it.
  **Mistakes**: after each wake, `VoiceRunActivity` tells `WakeWordService.learnFromWake`
  whether the user then spoke. If they did, the sound is kept as one more example of the name
  (`learned`, max 6). If they stayed silent, it is kept as a sound to refuse (`negatives`,
  max 12), unless it matched the name strongly. Model file v3; v1/v2 files still load.
* **Neural ear (main matcher).** `core/wake/NameEmbeddings` compares speech embeddings from
  Google's pre-trained `speech_embedding` network (Apache-2.0, TFLite via LiteRT in
  `app/wake/TfliteSpeechEmbedder`, files in `assets/wake`, notice in docs/licenses). Each 80 ms
  gives a 96-value vector of the last 775 ms of sound; the windows that end on the name are
  compared, after taking away the average of everyday sound (`mean`, refined as it listens),
  by cosine similarity with the user's takes. Measured on recorded speech
  (`NameEmbeddingsTest`, fixture from `tools/wake/`): own name about 0.94, other words about
  0.1, closest look-alikes about 0.55, threshold 0.76 at the default sensitivity. It learns
  from wakes the same way (`learned`, `negatives`). The takes' audio is kept on the phone
  (`WakeWordStore.saveTakes`), so a better matcher later never needs a new recording. If the
  network can't load, the MFCC/DTW matcher below is used.
* Limits of the MFCC matcher: personal (one speaker), DTW (not a neural model). Tune the score scale in
  `WakeWordModel.thresholdFor` and keep `WakeWordTest` passing.

## Speech input

`speech/SpeechEngines` picks the recogniser for every screen. Online it is Google's (the system's,
`speech/SystemSpeechSession`). It provides 5
alternatives with confidences, unstable partials drawn dimmer, and biasing toward shortcut
names (Android 13+). `VoiceInterpreter.pickBest` takes the alternative that *means*
something. The offline options are the system's offline pack (`speech/OfflineSpeech`) and
ML Kit GenAI on supported phones (`speech/MlKitSpeechSession`). Whisper and Vosk were removed
by the owner's decision.

**TinyASR (offline, added 2026-12-31 at the owner's request).** Telegram's Arabic model, with a
dialect of its own for Iraqi (`ar-IQ`), about 32 MB, downloaded once from Settings > Voice
(`speech/TinyAsrModel`: pinned addresses, SHA-256 checked) and run by `speech/TinyAsrSession`. Used
when there is no internet, when "prefer offline" is on, or when the phone has no recogniser. It
gives one guess, not five; shortcut names go in as expected phrases. The native library is
`tools/tinyasr` (Rust, arm64 only; the built `.so` is committed, `build.sh` rebuilds it).
Measured on 130 sentences of an open Iraqi set (hnaalbhadly6/iraqi_arabic_speech_youssef, one clean
voice, possibly synthetic): 8.8% of words wrong with `ar-IQ`, 9.3% with plain `ar`. Not measured on
the owner's voice, where the earlier open models got one command in three wrong.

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

## My commands in my voice ("أوامري بصوتي")

Open speech-to-text for Iraqi Arabic is weak everywhere (measured 2026-12-26 on the owner's
voice: Moonshine tiny-ar, an Iraqi-tuned Whisper small and a dialect Whisper large all got
about one command in three wrong once the sentences were not in the candidate list). What
held up is the Nokia idea: compare sound with sound.

- `core/wake/CommandTemplates`: each command is a phrase plus two takes as speech
  embeddings (the wake word's network). DTW, cost 1 − cosine after removing each
  utterance's own average frame (steady noise cancels), normalised by path length. Accept
  below `ACCEPT` (0.26), `MARGIN` ahead of the next command and, with 3+ commands, under
  `RATIO` × the others' median. Quiet room: right command 0.11–0.25, others ≥ 0.28. In
  noise every distance shrinks (first phone test 2026-12-27: every new command was refused
  as "too close"), hence the ratio, and a new command clashes only when an existing one is
  as close as its own second take (`clash`). Takes are cut with 80 ms either side
  (`PersonalCommands.trimPadded`): more padding means more noise in noisy rooms.
- `app/wake/PersonalCommands` (store in private files, recorder, embedding) and
  `PersonalCommandsActivity` (Settings > Voice). Adding a command refuses two takes that
  disagree, and a command that sounds too much like one already recorded.
- `VoiceRunActivity.tryMyCommands`: when commands exist, the assistant first records one
  sentence itself. A match runs its phrase through the normal brain (as if Google had heard
  it). No match: "عيدها" and Google listens as before. The recording can't be handed to
  Google on Android 12 (EXTRA_AUDIO_SOURCE is Android 13+), hence the repeat.
- Every match is logged with its distances in the wake diagnostics log: retune `ACCEPT` from
  those, never from one sentence.
- Learning by itself (owner's idea): while Google listens, Wamid records the same sentence
  on the side (`PersonalCommands.recordUntil`), started 150 ms before Google so Google is the
  newest listener. Android 12 may give one of them silence: Wamid getting zeros sets the side
  recording to "silent", Google hearing nothing while Wamid heard speech sets "breaks"; both
  turn it off for good (logged). A take is offered only when the first request ran and was not
  undone or corrected; two agreeing takes of the same text become a command
  (`offerTake`), unless it sounds like one already recorded. When a recorded-command attempt
  misses, that recording is the take instead (the user then says it again for Google).
