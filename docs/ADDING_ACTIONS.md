# Adding an action

## Pure action (no `Context`, no permission) — e.g. a new text/math op

1. Open `core/src/main/kotlin/com/shortcutalter/core/actions/CoreActions.kt`.
2. Add one `val myAction = actionHandler(ActionDefinition(...)) { input, ctx -> ... }`.
   - `type`: unique, dotted, e.g. `"text.trim"`.
   - `params`: drives the editor's form automatically — no UI code needed.
   - Throw `ShortcutException("message")` for user-facing errors.
3. Append it to `CoreActions.all`.
4. Add a case to `ShortcutRunnerTest` or a focused test near `CoreActions`.
5. Run `./gradlew :core:test` — no emulator, no SDK.

## Platform action (needs `Context`, an `Intent`, or a permission)

1. Pick (or create) a file under `app/src/main/java/com/shortcutalter/app/platform/actions/`,
   grouped by feature (e.g. `WebActions.kt`, not one giant `PlatformActions.kt`).
2. Write it the same shape as a core action: `actionHandler(definition) { input, ctx -> ... }`,
   taking `Context` (and `PermissionGate` if it needs a runtime permission) in
   the constructor.
3. **Needs a dangerous permission?**
   - Add a `PlatformCapability(actionType, permission, rationale)` entry to
     `platform/permissions/PlatformCapability.kt`.
   - Call `permissions.ensure("your.action.type")` as the first line of the handler.
   - Add `<uses-permission android:name="..." />  <!-- your.action.type -->` to
     `AndroidManifest.xml` — the trailing comment is required, see
     `docs/PERMISSIONS.md`.
4. Register the handler in `PlatformActionRegistry.build(...)`.
5. If it needs a runtime UI test (e.g. a real permission dialog), that's an
   `androidTest`; a plain `ActionInput`/fake-context unit test covers logic.

## Adding a control-flow block (rare)

Blocks (`If`, `Repeat`, ...) are not `ActionHandler`s — they're markers
`ShortcutRunner` interprets directly via `engine/ControlFlow.kt` and
`engine/BlockParser.kt`. Only touch these for a genuinely new block shape
(e.g. `While`); a new *action* almost never needs this.

## Checklist before opening a PR

- [ ] Handler added to the right registry (`CoreActions.all` or
      `PlatformActionRegistry.build`).
- [ ] Permission (if any) declared in both `PlatformCapabilities.all` *and*
      the manifest, with the matching `<!-- action.type -->` comment.
- [ ] A test exercises the happy path and at least one `ShortcutException`.
- [ ] `ParamSpec.default` set so the action is usable without touching every field.
