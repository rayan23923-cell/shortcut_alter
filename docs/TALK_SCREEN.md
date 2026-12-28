# The talk screen

Wamid opens on `app/speak/SpeakScreen`: one orb, and everything is done by saying it (or typing
it). The four tabs are unchanged behind the corner button. Speech is Google's recogniser only.

- `SpeakModel`: the conversation. One sentence in, one answer out; no Android, so whole
  conversations run in `SpeakModelTest`. `SpeakPhone` is what it needs from the phone,
  `AndroidSpeakPhone` is the real one.
- `core/automation/RuleRequest`: is this an automation, and where does "when" end and "do" begin.
  A condition Wamid can't watch (a place, a weekday, "after Maghrib by half an hour", a battery
  percentage) is `UnknownWhen` and is said plainly; it must never become a nearby condition.
- `core/voice/ShortcutTalk`: `SavedShortcutRequest` (edit / delete a saved one) and `DraftChange`
  (save, try, remove a step, rename, add) for the draft on screen.
- `StepWords`: everyday steps as a spoken phrase. The draft is read back before saving.

Rules to keep:

- Nothing is saved or deleted before the user says so, and nothing understood only in part is
  built: the rest is asked for, or sent to Gemini when there is a key.
- The understanding on the phone goes first (instant, offline); Gemini only gets what it can't do.
- An automation with more than one built-in action saves a shortcut and a rule that runs it.
- `MainActivity.sayIntent` can be sent by any app, so `SpeakModel.hand` takes designs only,
  never a command.
- The mic opens only while the screen is in front.
