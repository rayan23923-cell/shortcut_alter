# Shortcut Alter

An Android alternative to iOS **Shortcuts**: build multi-step automations (text,
math, variables, If/Repeat blocks, device actions) from a visual editor and run
them on demand.

## Status

Early build. The execution engine (`:core`) is complete and unit-tested. The
Android app (`:app`) has a working library/editor/run UI and a first batch of
platform actions (clipboard, vibration, flashlight, notifications, share/open
URL, contacts, battery). No release build has shipped yet.

> This sandbox has no access to `dl.google.com` (Android SDK downloads), so the
> `:app` module hasn't been compiled here — only `:core` (pure Kotlin/JVM) was
> built and tested locally. CI (`.github/workflows/ci.yml`) builds both.

## Modules

```
core/   Pure Kotlin. The interpreter: models, control flow, the action
        registry/runner, and platform-independent actions (text, math,
        variables, interaction). No Android dependency — runs and tests
        on the JVM in milliseconds.
app/    Android app. Compose UI (library, editor, action picker, run
        dialogs) + platform actions that need a Context (clipboard,
        vibration, flashlight, notifications, contacts...) + JSON-file
        storage. Depends on :core, never the reverse.
```

See **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** for the full design (this
is the project wiki — start there for anything beyond a quick read).

## Why this split

- `:core` has zero Android imports, so the engine — the part with real logic
  (control flow, variable resolution, math) — is tested on the JVM, not an
  emulator. That's the majority of the test suite and it runs in CI without
  an Android SDK at all.
- `:app` only adds *I/O*: Compose screens and actions that need a `Context`.
  A new platform action never touches `:core`; a new pure action (new text/math
  op) never touches `:app`.

## Adding an action (the most common change)

Pure (no Android API)? See `core/.../actions/CoreActions.kt`, add one
`actionHandler {...}` entry, register it in `CoreActions.all`, done.

Needs Android (`Context`, a permission, an Intent)? See
**[docs/ADDING_ACTIONS.md](docs/ADDING_ACTIONS.md)** — it also covers the
permission-per-action model (`docs/PERMISSIONS.md`), which is enforced by a
test so the manifest can't silently grow a permission nothing declares a need
for.

## Build & test

```bash
./gradlew :core:test        # engine unit tests, JVM only, no SDK needed
./gradlew :app:testDebug    # app-module unit tests (needs Android SDK)
./gradlew assembleDebug     # full APK (needs Android SDK)
```

## Docs index

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — module boundaries, the
  interpreter design, data flow, why choices were made this way.
- [docs/ADDING_ACTIONS.md](docs/ADDING_ACTIONS.md) — step-by-step for adding
  a new action, pure or platform.
- [docs/PERMISSIONS.md](docs/PERMISSIONS.md) — the permission-per-action model
  and how it's enforced.
- [docs/CONTRIBUTING.md](docs/CONTRIBUTING.md) — branch/PR/review conventions
  for a multi-person team.
- [docs/ROADMAP.md](docs/ROADMAP.md) — phased plan for reaching iOS Shortcuts
  feature parity (more actions, editor UX, automations/triggers, sync).
- [docs/IOS_SHORTCUTS_PARITY.md](docs/IOS_SHORTCUTS_PARITY.md) — a full
  feature-by-feature comparison against iOS Shortcuts (every category), with
  what's shipped, what's a real Android platform limitation vs. just unbuilt,
  and the Phase 6+ plan to close the gap.
- [docs/SMART_AI_PLAN.md](docs/SMART_AI_PLAN.md) — the official numbered
  roadmap (Phases 1-9) for an AI shortcut-building agent, a
  confirm-before-sensitive-action framework, and a pluggable multi-language
  architecture for voice commands.
- [docs/VOICE_VOCABULARY.md](docs/VOICE_VOCABULARY.md) /
  [docs/voice_vocabulary.json](docs/voice_vocabulary.json) — the command-word/
  day-name/language-name vocabulary behind voice matching, per language pack
  (Arabic and English shipped; Iraqi dialect and English slang are drafts for
  Phase 7, data only, not yet wired into any code).
- [docs/VOICE_COMMANDS_CATALOG.md](docs/VOICE_COMMANDS_CATALOG.md) — 162 more
  Iraqi voice intents (emergencies/disasters with Iraq's 911/104/122/115,
  calls, messaging, email, notes, phone modes, full voice control, popular Iraqi
  apps) in the master catalog's schema, plus a 6,463-utterance corpus. Data only,
  not yet wired into any code.
