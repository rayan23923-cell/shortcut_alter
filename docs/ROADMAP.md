# Roadmap — reaching iOS Shortcuts feature parity

Ordered by value/effort. Each phase is independently shippable; don't start
a phase before the previous one's actions have tests and docs (per
`docs/ADDING_ACTIONS.md`).

## Phase 1 — Action catalog breadth (fills obvious gaps)

Each is a new file in `platform/actions/` per `docs/ADDING_ACTIONS.md`.

**Shipped — Phase 1 is done:** Set/Get Volume (`VolumeActions`), Call
(`PhoneActions`), Send Message/Email (`MessagingActions`), Set Alarm/Timer
(`AlarmActions`), Get Current Location (`LocationActions`), **`Value.Image`
+ Generate QR Code** (`QrCodeActions`), Take Photo (`CameraActions`, via a
`PhotoCapture` port — same MainActivity-owns-the-launcher pattern as
`PermissionGate`), Scan QR/Barcode (`BarcodeActions`, first ML Kit
dependency), Text Recognition/OCR (`OcrActions`), Speak Text
(`SpeechActions`), Set Brightness (`BrightnessActions`, via
`PermissionGate.ensureWriteSettings()` — see `docs/PERMISSIONS.md`'s
special-permissions section), Wi-Fi Panel (`SettingsPanelActions`) — see PR
history for the commits.

**Bluetooth panel/toggle shipped too, finally:** `SettingsPanelActions.openBluetoothPanel`
(`device.bluetooth_panel`) prompts via `BluetoothAdapter.ACTION_REQUEST_ENABLE`.
The permission guess above was wrong in one detail once actually verified against
docs/real-world reports: it's not a blanket "BLUETOOTH_CONNECT on API 31+"
requirement in the abstract — starting this *specific* intent throws a
`SecurityException` without it on API 31+, confirmed rather than assumed,
so `PermissionGate.ensure` is only called on `SDK_INT >= S`. No permission
needed pre-31.

**`Value.Image` landed:** `:core`'s `Value` now has an `Image(uri: String)`
variant (a URI, never raw bytes — see `docs/ARCHITECTURE.md`), and
`UserInteraction.showResult` takes the whole `Value` so the run UI can
render an image instead of flattening it to text first. `QrCodeActions` is
the first producer, using `zxing-core` for the pixel matrix and a
`FileProvider` (see `res/xml/file_paths.xml` + the manifest `<provider>`)
to expose the PNG it writes to the app's cache dir. Take Photo, Scan QR and
OCR now only need their own action file each — the model and rendering
work is done.

| Action | API used | Permission |
|---|---|---|
| ~~Set volume~~ | `AudioManager` | none |
| ~~Make phone call~~ | `Intent.ACTION_CALL` | `CALL_PHONE` |
| ~~Send SMS~~ | `Intent.ACTION_SENDTO` (`smsto:`) | none |
| ~~Send email~~ | `Intent.ACTION_SENDTO` (`mailto:`) | none |
| ~~Set brightness~~ | `Settings.System` | `WRITE_SETTINGS` (special, not runtime-dialog — see `docs/PERMISSIONS.md`) |
| ~~Wi-Fi panel~~ | `Settings.Panel.ACTION_WIFI` | none |
| ~~Bluetooth panel/toggle~~ | `BluetoothAdapter.ACTION_REQUEST_ENABLE` | `BLUETOOTH_CONNECT` on API 31+ only (verified, not assumed) |
| ~~Set alarm~~ | `AlarmClock.ACTION_SET_ALARM` | none (delegates to Clock app) |
| ~~Set timer~~ | `AlarmClock.ACTION_SET_TIMER` | none |
| ~~Get current location~~ | `LocationManager.getLastKnownLocation` (last known, no fresh fix — chosen over `FusedLocationProviderClient` to avoid a Play Services dependency) | `ACCESS_FINE_LOCATION` |
| ~~Generate QR code~~ | `zxing-core` + `Value.Image` | none |
| ~~Take photo~~ | `ActivityResultContracts.TakePicture()`, result as `Value.Image` | none (delegates to Camera app) |
| ~~Scan QR / barcode~~ | ML Kit Barcode Scanning, decodes a `Value.Image` param — no live preview, so no `CAMERA` permission after all (the table's original guess assumed a CameraX preview UI; decoding an already-captured photo needs none) | none |
| ~~Speak text (TTS)~~ | `TextToSpeech` | none |
| ~~Text recognition (OCR)~~ | ML Kit Text Recognition, same `Value.Image`-param shape as Scan QR/Barcode | none |

Note on `WRITE_SETTINGS`: it's a "special" permission (no runtime dialog;
user grants it in a Settings screen `ACTION_MANAGE_WRITE_SETTINGS`).
`PermissionGate` currently assumes a standard runtime permission — extend it
with a `SpecialPermission` variant before adding Set Brightness.

**Steps per action:** definition + handler → register → capability/manifest
entry if needed → unit test (fake the platform call where possible) → update
`docs/PERMISSIONS.md` if a permission was added.

## Phase 2 — Editor UX (the part users touch most)

1. **Reorder steps — shipped, in two parts:**
   - ✅ **Correctness**: the up/down buttons had a real bug — moving a step
     adjacent to a marker (e.g. the last item in an `If`'s "then" branch,
     next to `Otherwise`) could silently corrupt the block. Fixed by
     `core/editing/StepReorder`, which also added a *missing* "move down"
     button and made both work correctly at any nesting depth, not just
     top-level. See `docs/ARCHITECTURE.md`.
   - ✅ **Drag gesture shipped, code-complete but unverified on-device**: a
     `DragHandle` icon per reorderable row, `detectDragGesturesAfterLongPress`
     translating vertical drag distance into the same `StepReorder.moveUp`/
     `moveDown` calls the buttons already use — no new move logic, just a
     gesture-to-call translation layer. Tracked by step id (not index):
     the current index is re-derived from the live action list on every
     threshold crossing, which is what keeps a whole dragged block (not
     just a one-line leaf) landing correctly, since a block spans several
     rows in the flat list. **Known, disclosed limitation**: the drag
     threshold (`rowHeightPx`) is one fixed approximate value, not each
     row's real measured height, so a multi-line block row can feel
     slightly off compared to a plain leaf — exactly the "item-height
     variance" this item was originally deferred over. This was shipped
     without a device/emulator on hand (none available in this sandbox),
     so unlike everything else in this codebase, **it has not been
     confirmed to feel right in the hand** — try it on a real device
     and tune `rowHeightPx` (or switch to a per-row measured height via
     `onGloballyPositioned`) before relying on it.
2. ✅ **Search + recents** in `ActionPickerScreen` — a search field filters
   `registry.catalog` by title/description; `RecentActionsStore` (DataStore
   Preferences, comma-joined — action types are dotted identifiers that
   never contain a comma, so no JSON needed for five short strings) tracks
   the last 5 used types, shown as a "Recent" section when not searching.
3. ✅ **Import/export**: `ShortcutExporter` shares a shortcut as a `.json`
   file (`ShortcutCodec`, unchanged format) via the share sheet;
   `DocumentImporter` reads one back via `ACTION_OPEN_DOCUMENT`, always
   assigning a fresh id (it's an interchange format, not a database
   record — importing must never silently overwrite an existing shortcut
   that happens to share an id). This is also the escape hatch for backup
   until Phase 4's sync exists.
4. ✅ **Duplicate shortcut** — an overflow menu (⋮) per row now holds
   Duplicate/Share/Delete, replacing the flat icon row (which was starting
   to crowd, and doesn't scale as more per-item actions get added).
5. ✅ **Folders shipped** (the deferred data-model change above): `Shortcut`
   gained a flat `folder: String? = null` field (no nesting, same shape as
   iOS Shortcuts' own folders — a `@Serializable` default keeps old
   exports with no `folder` key decoding unchanged). `LibraryScreen`
   groups shortcuts by folder — ungrouped ones shown first, folders below
   as collapsible headers (tap to expand/collapse, state kept in Compose
   `remember`, not persisted — resets to expanded on next app open, a
   deliberate simplification) — and a new "Move to Folder" overflow-menu
   item opens a dialog with a free-text field plus a row of existing-folder
   chips to pick from. `LibraryViewModel.setFolder` just re-saves the
   shortcut with the new folder value; blank/whitespace-only input clears
   it back to ungrouped. **Tags were not built**: iOS Shortcuts itself only
   has folders, not tags — there was never a real second feature here to
   defer, just a documentation habit of writing "folders/tags" as one
   bullet.
6. ✅ **Undo/redo** — `EditorViewModel` snapshots `shortcut.actions` before
   every structural edit (add/update-params/remove/move); `rename` is
   deliberately excluded (it fires per keystroke — coalescing text edits
   into one undo entry is a real but separate feature, not worth the
   complexity until someone asks for it). Since it's the action *list*
   being snapshotted, not the interaction that changed it, it already
   covers the eventual drag gesture (step 1's still-pending half) for
   free — no rework needed when that lands.

## Phase 3 — Automations (the biggest gap vs. iOS)

iOS's "Automation" tab = a shortcut that runs itself on a trigger. Android
has no equivalent of iOS's app-open trigger (would need an Accessibility
Service — invasive, avoid), but these map cleanly:

| Trigger | Android mechanism |
|---|---|
| ~~Time of day / repeating~~ | `AlarmManager.setAndAllowWhileIdle` (inexact — no `SCHEDULE_EXACT_ALARM` permission needed; see `TimeTriggerScheduler`) |
| Device boots | `BroadcastReceiver` on `ACTION_BOOT_COMPLETED` (`RECEIVE_BOOT_COMPLETED`) |
| ~~Charger connected/disconnected~~ | `BroadcastReceiver` on `ACTION_POWER_CONNECTED`/`_DISCONNECTED` — one shortcut slot per event |
| ~~Connects to Wi-Fi network~~ | `BroadcastReceiver` on `WifiManager.NETWORK_STATE_CHANGED_ACTION`, filter by SSID |
| ~~NFC tag scanned~~ | `TAG_DISCOVERED` intent filter on `MainActivity` |
| ~~Home screen widget tap~~ | `AppWidgetProvider` — one shortcut per widget instance |
| ~~Quick Settings Tile tap~~ | `TileService` — one tile for the whole app (Android's model, not a limitation here), opening a picker over the whole library |
| ~~Shared into from another app~~ | `Intent.ACTION_SEND` intent filter on a lightweight "run shortcut with this input" activity |

**Architecture implication:** introduce a `Trigger` model (parallel to
`ActionStep`) and a `TriggerRegistry`, each trigger type owning its own
registration (a `BroadcastReceiver`, a `TileService`, a `WorkManager` job).
`ShortcutRunner` itself doesn't change — a trigger just calls
`runner.run(shortcut, HeadlessUserInteraction, triggerPayload)`.

**Widget shipped — the pattern every later trigger reuses:**
`HeadlessUserInteraction` (`:app/widget`) implements `UserInteraction` for
a run with no UI to show a dialog in: `showResult` posts a notification
(silently skipped if the user hasn't enabled them — a background run must
never crash or block on this), `askForInput`/`chooseFromList` immediately
return null (cancels the run — there's no one to ask). `ShortcutWidgetProvider`
(`AppWidgetProvider` + `RemoteViews`, since a widget can't host Compose)
renders one shortcut per placed widget instance (`WidgetShortcutStore`,
plain SharedPreferences, maps widget id → shortcut id);
`WidgetConfigActivity` — the one Activity in this app that's
`exported="true"`, because the *system* launches it during widget
placement — lets the user pick which shortcut a new widget runs; tapping
the widget lands in `RunShortcutActivity`, a translucent trampoline that
runs the shortcut via `HeadlessUserInteraction` and finishes with no
visible screen.

**Known gap, not yet worth solving:** a widget doesn't repaint when its
shortcut is renamed/deleted until the system's next (rare —
`updatePeriodMillis="0"`) `onUpdate` call. Fixing it means
`LibraryViewModel.delete()`/`save()` calling into
`ShortcutWidgetProvider.redraw()` for every placed widget pointing at that
shortcut — cross-cutting from the library UI into the widget package.
Do it once someone hits the stale-label case in practice, not
speculatively.

**Verification note:** unlike the engine/action code so far, a widget's
actual on-home-screen behavior (layout rendering, tap → run → notification)
could not be visually confirmed in this sandbox (no device/emulator) — only
that it compiles and the logic reads correctly. Test on a real device
before relying on it.

**Time trigger shipped:** `TimeTrigger` (`:core/model`, JSON-versioned via
`TimeTriggerCodec` — round-trip tested) is one-per-shortcut, set from a
"Schedule" item in `LibraryScreen`'s overflow menu (hour/minute text
fields, no `TimePicker` — kept simple to avoid an untested API surface).
`TimeTriggerScheduler` arms an inexact daily `AlarmManager` alarm (see its
doc comment for the exact-vs-inexact tradeoff); `TimeTriggerReceiver` runs
the shortcut headlessly (reusing the widget's `HeadlessUserInteraction`)
and reschedules itself for the next day; `BootReceiver` re-arms every
enabled trigger after a reboot, since alarms don't survive one.
`TimeTriggerRepository` reads its (always-tiny) trigger file synchronously
at construction rather than async like `FileShortcutRepository` — a
receiver has no Activity to await a load against, so this avoids a real
race instead of just moving it. Same **verification caveat as the
widget**: the actual on-device alarm/notification behavior could not be
tested here — confirm on a real device.

**Quick Settings Tile shipped:** `ShortcutTileService` — Android gives one
tile per declared `TileService`, not one per placement like the widget, so
there's exactly one. Tapping it opens `TilePickerActivity`, a picker over
the whole library, run visibly via `ComposeUserInteraction` (same pattern
as `ShareReceiverActivity`) — closer to iOS Control Center's general-
purpose "Shortcuts" button than the earlier one-pre-assigned-shortcut
design (`TileShortcutController`/`TileShortcutStore`, now removed). Same
verification caveat as the widget/time trigger.

**Charger connected/disconnected shipped:** `ChargerReceiver` +
`ChargerEventStore` (one shortcut slot per event), assigned via two more
`LibraryScreen` overflow-menu items.
Both actions are exempted from Android 8+'s implicit-broadcast manifest
restrictions (same exemption `BOOT_COMPLETED` gets), so this should fire
even from a killed process — not verified on-device, same caveat as
every other Phase 3 item so far.

**Boot-as-user-facing-trigger shipped:** `BootReceiver` now does two
unrelated things on the same `ACTION_BOOT_COMPLETED` broadcast —
rescheduling `TimeTrigger`s (its original job) and running whichever
shortcut `BootTriggerStore` has assigned (one slot, same shape as the
charger/tile), via `LibraryScreen`'s new "Run on Boot" item. No new
manifest entry needed — the receiver was already registered.

**Wi-Fi network trigger shipped:** one slot (`WifiTriggerStore`, SSID +
shortcut id), set via a new "Run on Wi-Fi Connect" `LibraryScreen`
overflow-menu item (a dialog with a plain SSID text field — no network
picker/scan, kept simple like the time trigger's hour/minute fields).
Reading the *connected* SSID needs `ACCESS_FINE_LOCATION` on API 27+ (new
`trigger.wifi_connect` `PlatformCapability`, requested up front in
`LibraryViewModel.setWifiTrigger` while an Activity exists — reuses the
same permission `device.get_location` already declares, no new manifest
line for it). `WifiTriggerReceiver` is the one Phase 3 trigger that
*cannot* be manifest-registered at all: `NETWORK_STATE_CHANGED_ACTION` is
not on Android 8+'s implicit-broadcast exemption list (unlike
`BOOT_COMPLETED`/`ACTION_POWER_CONNECTED`), so it's registered dynamically
in `ShortcutAlterApp.onCreate` instead — meaning, unlike every other
trigger here, it only fires while the app process is alive. Same
verification caveat as every other Phase 3 item: not confirmed on a real
device from this sandbox.

**NFC tag trigger shipped:** many-slot (unlike every other Phase 3
trigger) — `NfcTagRepository` (`:app/trigger`, JSON-file-backed, one
`NfcTagBinding(tagId, shortcutId)` per registered tag) since scanning
several distinct physical tags to run different shortcuts is the realistic
use case. Registration has no dedicated scan screen: "Register NFC Tag" in
`LibraryScreen`'s overflow menu just arms
`AppContainer.pendingNfcRegistration` with the target shortcut id, and
whichever tag is scanned next binds to it. `MainActivity` doubles as both
the registration and run endpoint via the manifest's `TAG_DISCOVERED`
intent-filter (`onCreate` for a cold launch by a scan, `onNewIntent` for a
warm one, `launchMode="singleTop"` so a scan while already open reuses the
same instance) — checks `pendingNfcRegistration` first, otherwise looks up
the tag in `NfcTagRepository` and runs it headlessly. `NFC` and
`android.hardware.nfc` (`required="false"`, since NFC-less devices should
still install fine) are both normal, install-time permissions — no runtime
dialog, no `PermissionGate` involvement, same category as
`RECEIVE_BOOT_COMPLETED`. Same verification caveat: no NFC hardware in
this sandbox to scan a real tag against.

**Share-into shipped:** `ShareReceiverActivity` (`:app/share`), the one
trigger that's a normal *visible* run (`ComposeUserInteraction`, not
`HeadlessUserInteraction`) since the user is actively present for a share
action — receives `ACTION_SEND` (`text/plain` only) from the system share
sheet, lets the user pick which shortcut runs with the shared text as its
input value, and finishes itself once the run completes (or shows the
failure dialog first). `exported="true"` for the same reason as
`WidgetConfigActivity`/`ShortcutTileService`: the system, not this app,
launches it.

**Phase 3 is now fully shipped — all eight triggers from the table above.**
Every item still carries the same standing verification caveat: none of
this could be confirmed against real on-device behavior (widget rendering,
alarms firing, NFC scans, actual Wi-Fi roaming) from this sandbox — test on
a real device before relying on any of it.

**Two more triggers shipped later (see `docs/IOS_SHORTCUTS_PARITY.md`'s
Phase 12, though structurally these are Phase 3 triggers):** Bluetooth
device connect/disconnect (`BluetoothReceiver`, manifest-registered —
both `ACTION_ACL_CONNECTED`/`_DISCONNECTED` are on Android 8+'s implicit-
broadcast exemption list, verified directly rather than assumed; no
permission needed since the receiver never reads which device connected)
and airplane mode on/off (`AirplaneModeReceiver`, registered dynamically
in `ShortcutAlterApp.onCreate` like `WifiTriggerReceiver` since
`ACTION_AIRPLANE_MODE_CHANGED` is *not* on that exemption list — verified,
not assumed). Neither of these is the Phase 1 "Bluetooth panel/toggle"
item just above — that's a different feature (an *action* to open the
Bluetooth-enable panel, not a trigger) — though that item has since been
shipped too, separately (see its own note above). Same verification
caveat as every other trigger here.

**A ninth trigger shipped: shake gesture.** Per a user request for
gesture-based invocation (matching iOS's "shake to undo"-adjacent idea,
here repurposed as a general trigger): unlike every trigger above, there
is no system broadcast for "the device was shaken", so `ShakeDetectorService`
is a foreground service that registers a `SensorEventListener` on
`TYPE_ACCELEROMETER` and runs `ShakeTriggerStore`'s assigned shortcut when
total acceleration crosses ~2.5g, with a 1.5s cooldown against one shake
firing repeatedly. Requires `FOREGROUND_SERVICE`/
`FOREGROUND_SERVICE_SPECIAL_USE` (both normal, install-time-granted — no
PermissionGate involvement) plus `POST_NOTIFICATIONS` (already required
for `interaction.notify`, reused here since a foreground service needs a
visible notification) — requested the same way as the Wi-Fi trigger's
location permission, via `LibraryViewModel.setShakeTriggerShortcut`. Only
runs while a shortcut is actually assigned (`LibraryScreen`'s "Run on
Shake" toggle); `ShortcutAlterApp.onCreate` restarts it on process start if
one still is, since — unlike a manifest receiver — a service doesn't
survive a process death on its own. **Investigated but not built: a lock-
button double-press trigger** (the other half of the same request) —
Android deliberately never delivers power-key events to any app,
Accessibility Service included; only OEM-specific Settings (e.g. Samsung's
side-key remap) can bind it, and only to a fixed OEM-provided action list,
never a third-party app's own shortcut. **Also investigated but not built:
a double-tap-the-screen-while-locked trigger** (a follow-up to the same
request) — same underlying security boundary as the lock button, not a
separate gap: Android has deliberately blocked third-party apps from
reading touch input while the keyguard is showing since Android 9, so
nothing bypassing that exists to build against. The system's own "double
tap to wake" gesture doesn't help either — it's a hardware/firmware-level
wake signal with no public listenable API, and even the framework only
ever uses it to turn the screen on (never to run arbitrary code), so there
is no hook here even in principle. The only thing actually buildable along
these lines — detecting a double-tap while the app is already open and
unlocked — isn't a real "invoke from anywhere" trigger, since the app has
to be in the foreground already, so it wasn't built as a trigger. Same
verification caveat as every other trigger: the actual shake-detection
feel/threshold could not be tested on a real device from this sandbox.

## Phase 4 — Sync & backup

**Manual backup/restore shipped (the "simpler first cut" below):**
`BackupManager` (`:app/data`) writes the *whole* library to a
user-picked location via `ActivityResultContracts.CreateDocument` and
reads it back via `OpenDocument` — both wired up in `MainActivity`, same
launcher-ownership shape as `DocumentImporter`/`PhotoCapture`. Reuses
`ShortcutCodec`'s existing versioned JSON — no new format. Two new
`LibraryScreen` top-bar actions: "Back up library" (silent on cancel) and
"Restore library" (a confirmation dialog first, since — unlike
`DocumentImporter`'s single-shortcut import, which mints fresh ids to
merge safely — a restore calls the new `ShortcutRepository.replaceAll()`
and **overwrites every shortcut currently in the app**, ids included, to
reproduce the backup's state exactly). No OAuth, no network permission,
no Drive API — just SAF, so this needed no new manifest entry or
`PlatformCapability` at all.

**Not done — the auto-sync half:** a Google Drive AppData folder (or
similar) auto-backup using the Drive REST API is real OAuth/network work
(new scopes, a sign-in flow, background sync scheduling) and a much
bigger lift than the manual cut above; only worth doing once "I forgot to
back up before switching phones" is an actual reported problem rather
than a theoretical one — the manual flow already covers that case today,
just not automatically.

## Phase 5 — Extensibility

**"Run Intent" shipped:** `RunIntentActions` (`device.run_intent`,
`:app/platform/actions`) — every field optional except that at least an
action, package, or component must be given: `action` (e.g.
`android.intent.action.VIEW`), `package_name`, `component` (accepts either
a bare class name, paired with `package_name`, or a full
`pkg/pkg.Class` flattened string via `ComponentName.unflattenFromString`),
`data_uri`/`mime_type` (`setDataAndType`/`data`/`type` as appropriate), and
`extras` — the one field that can't be a fixed `ParamSpec` per key since
they're unknown ahead of time, so it's a single multiline "one `key=value`
per line" text field instead, parsed by the pure, unit-tested
`IntentExtras.parse` (only the first `=` on a line splits it, so a value
may itself contain one). Every extra is put as a `String` — an intent
expecting a different extra type from the target app is a known
limitation of a generic text-based action, not a bug. No new permission:
`startActivity` needs none, same as `WebActions.openUrl`; a target with no
app able to handle the intent throws a `ShortcutException` instead of
crashing, same `ActivityNotFoundException`-catching pattern `WebActions`
already uses.

This unlocks calling into most other apps without writing a dedicated
action for each one — chase long tails of individual app integrations only
once someone hits a real gap this can't cover with a well-known Intent
contract.

**Not done — the plugin half:** define an `AIDL`/`ContentProvider`
   contract other apps can implement to publish their own actions into the
   catalog (Android's answer to iOS App Intents) — only worth it once there's
   real demand from other app developers, this is a v2+ idea.

**Third-party widget hosting shipped (a different, legitimate answer to the
same "surface other apps' stuff" question as the plugin idea above):**
`widget.host.WidgetHostController` wraps `AppWidgetHost`/`AppWidgetManager`
— unlike `LauncherApps.getShortcuts()` (restricted to the default-launcher
role, see GitHub Issue #5's blocker writeup), *hosting* another app's home-
screen widget needs no special role, just one `ACTION_APPWIDGET_BIND` user
confirmation per widget (`MainActivity.bindWidgetRequester`), plus its own
configure Activity if it declares one (`configureWidgetRequester`). New
`ui.widgets.WidgetsScreen` (reachable from Library's top bar) browses every
installed app's published widgets grouped by app — the same "apps as the
outer list" shape as iOS Shortcuts' own action gallery, just for widgets
instead of actions — and renders added ones live via `AndroidView`-wrapped
`AppWidgetHostView`. Needs a `<queries>` manifest entry (matched by the
`APPWIDGET_UPDATE` intent signature, Android 11+ package-visibility rule)
so `getInstalledProviders()` sees every widget-publishing app, not just
already-visible ones. **Unverified**, same standing caveat as every other
system-integration item in this roadmap: binding/rendering a real
third-party widget needs a real device with real widget-providing apps
installed, which this sandbox has neither of — confirmed only by reading
the code against Android's documented `AppWidgetHost` contract.

## Immediate next step

**Phase 1 is fully done**, including the once-deferred Bluetooth
panel/toggle action. **Phase 2 is now fully done**, including the drag
gesture — shipped code-complete, but genuinely unverified on a real
device (see its note above); confirm the feel and tune `rowHeightPx`
before relying on it. **Phase 3 is
now fully done — all eight triggers shipped** (widget, time trigger,
Quick Settings tile, charger connected/disconnected, boot, Wi-Fi network,
NFC tag, share-into — see its section above, including a verification
caveat worth reading before relying on any of them).

**Phase 4's manual backup/restore is now shipped** (see its section
above) — the low-risk half of sync & backup, no OAuth needed. What's
left in Phase 4 is the auto-sync (Google Drive AppData) half, which is
real OAuth/network scope and only worth it once manual backup's gap
("I forgot to do it before switching phones") is an actual reported
problem.

**Phase 5's "Run Intent" action is now shipped too** (see its section
above) — the single highest-leverage action in the whole roadmap, done.
A `web.get_contents` action (real HTTP fetch, not just opening a browser)
was also added outside the phase numbering, since it was a plain gap in
the Web category with no product decision needed.

**A full iOS Shortcuts feature-parity audit now exists:**
[docs/IOS_SHORTCUTS_PARITY.md](IOS_SHORTCUTS_PARITY.md) — every iOS
Shortcuts category compared feature-by-feature against what's shipped
here, with each gap marked as either a real Android platform limitation
(explained why) or genuinely unbuilt, and a **Phase 6 onward** plan
prioritized by leverage rather than by iOS's own category order. Highest
priority there: a `Value.Dictionary`/JSON type (Phase 6 — unlocks real use
of `web.get_contents`'s output), nested `Run Shortcut` calls (Phase 13 —
a real gap in Scripting itself, not an app integration), file
actions via SAF (Phase 9 — reuses the existing `BackupManager`/
`DocumentImporter` pattern directly), and Bluetooth-connect/airplane-mode
triggers (Phase 12 — same `BroadcastReceiver` shape as every Phase 3
trigger). See that document for the full category-by-category breakdown
and the complete phase list before picking one to start.
