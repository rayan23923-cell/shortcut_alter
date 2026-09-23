# Roadmap — reaching iOS Shortcuts feature parity

Ordered by value/effort. Each phase is independently shippable; don't start
a phase before the previous one's actions have tests and docs (per
`docs/ADDING_ACTIONS.md`).

## Phase 1 — Action catalog breadth (fills obvious gaps)

Each is a new file in `platform/actions/` per `docs/ADDING_ACTIONS.md`.

**Shipped:** Set/Get Volume (`VolumeActions`), Call (`PhoneActions`), Send
Message/Email (`MessagingActions`), Set Alarm/Timer (`AlarmActions`) — see
PR history for the commits.

| Action | API used | Permission |
|---|---|---|
| ~~Set volume~~ | `AudioManager` | none |
| ~~Make phone call~~ | `Intent.ACTION_CALL` | `CALL_PHONE` |
| ~~Send SMS~~ | `Intent.ACTION_SENDTO` (`smsto:`) | none |
| ~~Send email~~ | `Intent.ACTION_SENDTO` (`mailto:`) | none |
| Set brightness | `Settings.System` | `WRITE_SETTINGS` (special, not runtime-dialog — see note below) |
| Toggle Wi-Fi / Bluetooth panel | `Settings.Panel.ACTION_*` intents | none (opens system panel, can't force-toggle post-Android 10) |
| ~~Set alarm~~ | `AlarmClock.ACTION_SET_ALARM` | none (delegates to Clock app) |
| ~~Set timer~~ | `AlarmClock.ACTION_SET_TIMER` | none |
| Get current location | `FusedLocationProviderClient` | `ACCESS_FINE_LOCATION` |
| Take photo | `MediaStore.ACTION_IMAGE_CAPTURE` | none (delegates to Camera app) |
| Scan QR / barcode | ML Kit Barcode Scanning (on-device) | `CAMERA` |
| Generate QR code | `zxing-core` (pure Kotlin, no permission) | none |
| Speak text (TTS) | `TextToSpeech` | none |
| Text recognition (OCR) | ML Kit Text Recognition | none (needs an image input action first) |

Note on `WRITE_SETTINGS`: it's a "special" permission (no runtime dialog;
user grants it in a Settings screen `ACTION_MANAGE_WRITE_SETTINGS`).
`PermissionGate` currently assumes a standard runtime permission — extend it
with a `SpecialPermission` variant before adding Set Brightness.

**Steps per action:** definition + handler → register → capability/manifest
entry if needed → unit test (fake the platform call where possible) → update
`docs/PERMISSIONS.md` if a permission was added.

## Phase 2 — Editor UX (the part users touch most)

1. **Drag-to-reorder** steps (replace the up/down buttons) —
   `androidx.compose.foundation` `LazyColumn` + `Modifier.pointerInput` drag,
   or adopt `reorderable` (a small, well-known Compose library) so block
   ranges (`BlockParser.blockRange`) still move as a unit.
2. **Search + recents** in `ActionPickerScreen` (filter `registry.catalog`
   by title/description; store last-5-used types in DataStore).
3. **Import/export**: share a shortcut as a `.json` file (`ShortcutCodec`
   already versioned for this) via the system share sheet; import via
   `ACTION_OPEN_DOCUMENT`. This is also the escape hatch for backup until
   Phase 4's sync exists.
4. **Duplicate shortcut** and **folders/tags** in `LibraryScreen` once the
   list grows past a handful of items.
5. **Undo/redo** in the editor (a small command stack around
   `EditorViewModel`'s state) — do this after drag-to-reorder, not before,
   so it captures the richer interaction.

## Phase 3 — Automations (the biggest gap vs. iOS)

iOS's "Automation" tab = a shortcut that runs itself on a trigger. Android
has no equivalent of iOS's app-open trigger (would need an Accessibility
Service — invasive, avoid), but these map cleanly:

| Trigger | Android mechanism |
|---|---|
| Time of day / repeating | `AlarmManager.setExactAndAllowWhileIdle` (exact) or `WorkManager` `PeriodicWorkRequest` (inexact, battery-friendly) |
| Device boots | `BroadcastReceiver` on `ACTION_BOOT_COMPLETED` (`RECEIVE_BOOT_COMPLETED`) |
| Charger connected/disconnected | `BroadcastReceiver` on `ACTION_POWER_CONNECTED`/`_DISCONNECTED` |
| Connects to Wi-Fi network | `BroadcastReceiver` on `WifiManager.NETWORK_STATE_CHANGED_ACTION`, filter by SSID |
| NFC tag scanned | `NfcAdapter` foreground dispatch, or a `TAG_DISCOVERED` intent filter |
| Home screen widget tap | `AppWidgetProvider` — one shortcut per widget instance |
| Quick Settings Tile tap | `TileService` |
| Shared into from another app | `Intent.ACTION_SEND`/`ACTION_SEND_MULTIPLE` intent filter on a lightweight "run shortcut with this input" activity |

**Architecture implication:** introduce a `Trigger` model (parallel to
`ActionStep`) and a `TriggerRegistry`, each trigger type owning its own
registration (a `BroadcastReceiver`, a `TileService`, a `WorkManager` job).
`ShortcutRunner` itself doesn't change — a trigger just calls
`runner.run(shortcut, HeadlessUserInteraction, triggerPayload)`.
`HeadlessUserInteraction` (new) auto-answers/skips `interaction.*` actions
when there's no UI to show a dialog in (e.g. a boot-time run) — decide the
policy (skip vs. fail) per action, document it, and surface a notification
instead of a dialog when a headless run needs a `showResult`.

**Suggested order:** widget (simplest, no background permission), then time
trigger (most requested), then the rest.

## Phase 4 — Sync & backup

1. Google Drive AppData folder (invisible to user, auto-backup) using the
   Drive REST API and the existing `ShortcutCodec` JSON — no new storage
   format needed.
2. Or, simpler first cut: `androidx.documentfile` + `ACTION_CREATE_DOCUMENT`
   to let the user pick a backup file location manually (covers "I'm
   switching phones" without needing an OAuth flow at all).

## Phase 5 — Extensibility

1. **Generic "Run Intent" action**: user supplies action string, package/
   component, and extras (as key/value pairs, reusing `ActionStep.params`);
   this alone unlocks calling into most other apps without writing a
   dedicated action for each one. Ship this *before* chasing long tails of
   individual app integrations — it's the highest leverage single action in
   the whole roadmap.
2. **Third-party action provider**: define an `AIDL`/`ContentProvider`
   contract other apps can implement to publish their own actions into the
   catalog (Android's answer to iOS App Intents) — only worth it once there's
   real demand from other app developers, this is a v2+ idea.

## Immediate next step

Phase 1's first 4 rows (volume, phone call, SMS/email, alarm/timer) are
shipped on PR #1. Next up: **Get current location** (`FusedLocationProviderClient`,
needs `ACCESS_FINE_LOCATION` — the next permission-gated action after
`communication.call`) or **Generate QR code** (`zxing-core`, pure Kotlin, no
permission, could even live in `:core`) — either is a good next PR.
