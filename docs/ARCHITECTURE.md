# Architecture

## Module graph

```
:app  ──depends on──>  :core
```

One direction only. `:core` is a `kotlin-jvm` module (no Android Gradle
plugin), so it physically cannot import `android.*` — a bad dependency is a
compile error, not a code-review nit.

## The interpreter (`:core`)

A `Shortcut` is a flat `List<ActionStep>` — same as iOS Shortcuts stores them.
Blocks (`If`/`Otherwise`/`End If`, `Repeat`/`End Repeat`) are just steps with
special types; there's no tree in storage.

```
Shortcut.actions (flat)  --BlockParser.parse()-->  List<Node>  --ShortcutRunner-->  RunResult
```

- **`model/`** — `Shortcut`, `ActionStep` (data), `ActionDefinition`/`ParamSpec`
  (metadata the editor renders forms from), `ShortcutCodec` (versioned JSON).
- **`engine/BlockParser`** — turns the flat list into a `Node` tree
  (`Leaf`/`If`/`Repeat`), rejecting unbalanced markers *before* anything runs.
  Also gives the editor `indentLevels()` and `blockRange()` so the UI can
  indent steps and delete a whole block atomically.
- **`editing/StepReorder`** — the editor's move-up/move-down, built on the
  same `Node` tree: it's used read-only to find which adjacent flat-list
  slice is the correct sibling to swap with (so a marker never moves alone
  and a nested block always moves as one unit, at any depth), but the
  mutation always swaps contiguous ranges of the *original* flat list
  directly rather than re-serializing the tree — that keeps every
  `ActionStep`'s identity (including markers') stable across a move. Lives
  in `:core` next to `BlockParser` since it depends on nothing else and is
  exactly as JVM-testable; despite the name it's editor-support, not
  interpreter, logic.
- **`engine/ShortcutRunner`** — walks the tree. Each step's output becomes
  `{{input}}` for the next (`ExecutionContext.lastResult`); `Value` is the
  typed union (Text/Number/Bool/List/Image/Empty) that flows between actions
  so a list survives a round trip instead of being flattened to text early.
  `Value.Image` holds a URI string, never raw bytes — a platform action that
  produces an image (`QrCodeActions`, e.g.) writes it to its app's cache dir
  and exposes it via a `FileProvider` `content://` URI; :core stays free of
  any image-decoding dependency and doesn't need to know images exist beyond
  this one case class.
- **`engine/Interpolator`** — resolves `{{name}}` in param strings. A
  parameter that is *exactly* one placeholder returns the variable's real
  `Value` (so `{{a_list}}` passed to Repeat-with-Each stays a list); mixed
  text falls back to string substitution.
- **`engine/ActionHandler`** / **`ActionRegistry`** — an action is
  `definition` (metadata) + a suspend function `(ActionInput, ExecutionContext) -> Value`.
  The registry is the single source of truth for "what can this shortcut call,"
  shared by the runner (to execute) and the editor (to render the catalog).
- **`engine/UserInteraction`** — the *only* way an action talks to a human
  (`showResult`/`askForInput`/`chooseFromList`). It's an interface so core
  tests use a scripted fake and the app wires it to Compose dialogs
  (`ComposeUserInteraction` in `:app`) — the engine never imports Compose.

Errors are `ShortcutException` (user-facing message) caught per-step and
reported as `RunResult.Failure(message, stepIndex)`; a bug in an action
handler still identifies *which* step failed. Cancelling the calling
coroutine stops a run at the next suspension point — no manual stop flags.

## The app (`:app`)

- **`data/ShortcutRepository`** — interface; `FileShortcutRepository` is a
  JSON-file store (temp-file + rename, one writer via `Mutex`). A shortcuts
  app has dozens of records, not millions — Room would be pure ceremony.
  Swapping storage later means implementing the interface, not touching UI.
- **`platform/`** — Android actions (need `Context`). Split by feature file
  (`ClipboardActions`, `VibrationActions`, ...), each returning a `List<ActionHandler>`
  wired together in `PlatformActionRegistry`. See `docs/PERMISSIONS.md` for
  the capability/permission model these go through.
- **`di/AppContainer`** — manual DI root (no Hilt). The graph is shallow and
  static (repository, registry, runner — one of each, no scoping). Reach for
  Hilt the day a second build variant or a per-screen scoped dependency shows
  up; until then a framework buys indirection, not safety.
- **`ui/`** — one package per screen (`library/`, `editor/`, `picker/`) each
  with a `ViewModel` (plain `ViewModelProvider.Factory`, constructor-injected
  from `AppContainer` — no DI framework needed for this either) and a
  `@Composable` screen. `ui/nav/NavGraph.kt` wires them with Navigation-Compose.
  `ui/RunHost.kt` is the `UserInteraction` ⇄ Compose bridge described above.

## Data flow for "run a shortcut"

1. `LibraryScreen` → `LibraryViewModel.run(shortcut)` creates a
   `ComposeUserInteraction` and launches `ShortcutRunner.run(...)` in
   `viewModelScope`.
2. The runner walks the step tree; any `interaction.*` action suspends on a
   `Channel`, which `RunPromptHost` (observing `ComposeUserInteraction.pending`)
   resolves from a Compose dialog.
3. A platform action needing a permission calls `PermissionGate.ensure(type)`,
   which — if not already granted — suspends through the same kind of channel,
   this time answered by `MainActivity`'s single `ActivityResultLauncher`.
4. The run ends as `Success`, `Failure(message, stepIndex)`, or `Cancelled`
   (user dismissed a prompt); the Library screen surfaces failures.

## Scaling this to a larger team

- **Ownership splits along the module boundary**: an "actions" sub-team can
  own `core/actions` + `app/platform` without touching UI; a "UI" sub-team
  owns `app/ui` against the `ActionRegistry`/`Shortcut` contracts without
  needing to know how any action is implemented.
- **New action = new file**, not an edit to a shared `when` block — see
  `docs/ADDING_ACTIONS.md`. Merge conflicts on the action set are structurally
  rare.
- **The engine's tests never need an emulator** (pure JVM), so the fast
  feedback loop (`:core:test`, seconds) stays fast as the app grows; only
  `:app`'s own tests need the Android SDK/emulator.
