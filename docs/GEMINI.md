# Gemini and Wamid

Page: Settings > Voice & assistant > Gemini (`app/.../gemini/GeminiActivity`).

## What Google allows (checked 2026-12-28)

| Route | State |
|---|---|
| [App Actions](https://developer.android.com/develop/devices/assistant/overview) (`shortcuts.xml` capabilities) | Deprecated, no new integrations; needed a Play release, and [the open-feature intent](https://developer.android.com/reference/app-actions/built-in-intents/common/open-app-feature) never listed Arabic |
| [AppFunctions](https://developer.android.com/ai/appfunctions) (Gemini calls the app's functions) | Android 16+, preview; [needs an app bundle uploaded to Play and a tester list](https://developer.android.com/ai/appfunctions/create-manage-connected-apps) |
| ["Open \[app name\]"](https://support.google.com/gemini/answer/15235441) | Works for ordinary apps; the Gemini app itself needs [Android 9+ and supports Arabic](https://support.google.com/gemini/answer/14579026) |

So on older phones and sideloaded builds the only door is opening an app by name. AppFunctions
is the proper next step once Wamid is on Google Play.

## Running a shortcut: names

`GeminiName` is a fixed list of launcher entries (`activity-alias`, off by default) because
Android can't change a launcher label at run time. Linking a shortcut turns its entry on.
Every entry lands in `GeminiRunActivity`. `ASSISTANT` ("ريان") opens Wamid's own assistant,
which then understands any command, including those Gemini can't do.

- The filters have priority -1 so `getLaunchIntentForPackage` keeps returning `MainActivity`.
- The entries are exported, so any app could open one. Sensitive steps therefore always show
  their confirmation, and a locked phone asks for the unlock (`LockScreenPolicy`).
- Not verified on a phone: whether Gemini picks the exact entry or only the app's main one.
- To add a name: enum entry, alias in the manifest, `ic_gemini_*` icon, two strings.
  `GeminiTest` fails if the alias is missing.

## Designing with Gemini

`GeminiDesign.lesson` describes every action, widget and option and the JSON to answer with,
generated from the live catalog. `GeminiDesign.parse` reads the answer from any surrounding
text; unknown actions, params and choices are dropped and listed to the user, and unbalanced
blocks are refused. It gets back in three ways: straight from the API (user's own key), pasted,
or shared to Wamid (`ShareReceiverActivity`). The user always reviews before saving; widgets
open in the normal customizer as a draft. This is instruction in a chat, not model training,
so a new Gemini chat needs the lesson again.

By voice or in the command box: "سويلي اختصار يطفي الصوت" (`core/voice/DesignRequest`,
`Target.Design`) opens the talk screen (docs/TALK_SCREEN.md); "سويلي ويدجت ..." opens this page
already working. `LocalDesign` builds a request alone if every part is a command the brain is
sure of or a plainly named widget; otherwise it says it needs Gemini. It never builds half.
