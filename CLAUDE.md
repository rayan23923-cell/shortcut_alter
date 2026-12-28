# Notes for Claude coding agents

- Voice and typed commands go through one engineered pipeline (the "brain"). Read
  docs/VOICE_BRAIN.md before changing anything in `app/.../brain/`, `app/.../nlu/` or
  `core/.../voice/`.
- When a user sentence is misunderstood, add it to `app/src/test/resources/brain/corpus.tsv`
  first, then fix the word family, the catalog or the policy. Never special-case one sentence.
- Every catalog intent must have an executor (`BrainCorpusTest` enforces it).
- Other guides: docs/ARCHITECTURE.md, docs/ADDING_ACTIONS.md, docs/PERMISSIONS.md, docs/PLAY_RELEASE.md,
  docs/GEMINI.md, docs/TALK_SCREEN.md (the screen the app opens on).
- App screens are drawn at the user's chosen sizes (`ui/theme/UiScale.kt`): extend `ScaledActivity`
  for a new screen, and import `Icon` from `ui.theme`, not `androidx.compose.material3`. Widgets
  and overlays must use the application context, never an activity's.
