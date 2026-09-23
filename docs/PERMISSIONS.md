# Permission model

**Rule: every `<uses-permission>` in `AndroidManifest.xml` is claimed by
exactly one action type, and that claim is visible in both places.**

This exists so the manifest — which every reviewer and every store listing
has to trust — never silently grows a permission "just in case." A team of
several people adding actions independently is exactly how that happens if
nothing enforces it.

## How it works

1. **`platform/permissions/PlatformCapability.kt`** lists every dangerous
   permission the app can ever request, tied to the action type that needs it
   and a one-line user-facing reason:

   ```kotlin
   PlatformCapability("device.vibrate", Manifest.permission.VIBRATE, "To vibrate the device.")
   ```

2. **`AndroidManifest.xml`** declares the same permission with a trailing
   comment naming the action type:

   ```xml
   <uses-permission android:name="android.permission.VIBRATE" /> <!-- device.vibrate -->
   ```

3. **The action handler** calls `permissions.ensure("device.vibrate")` as its
   first line. `PermissionGate` checks `ContextCompat.checkSelfPermission`;
   if not granted, it suspends through `MainActivity`'s
   `ActivityResultLauncher` and throws a `ShortcutException` with the
   capability's `rationale` if the user denies it. The permission is only
   ever requested at the moment a shortcut actually tries to use it — never
   at app launch, never speculatively.

4. **`CapabilityAuditTest`** (`app/src/test/.../CapabilityAuditTest.kt`) reads
   the manifest as text and fails the build if a `<uses-permission>` has no
   trailing action-type comment. It's a cheap regex check, deliberately not
   parsing intent, so it runs in milliseconds with no Android framework.

## Adding a permission-gated action

See the "needs a dangerous permission" step in `docs/ADDING_ACTIONS.md`. In
short: capability entry → manifest line + comment → `ensure()` call. Missing
any one of the three either fails `CapabilityAuditTest` or leaves the action
silently non-functional (permission never actually requested) — both are
caught in review or CI, not in production.

## Permissions that don't need this

`INTERNET`-less, contextless actions (text/math, clipboard, share sheet, open
URL) need no entry here — they use no dangerous permission. Don't add a
capability for a normal permission Android grants at install time; this
registry is for the runtime-requested (`dangerous`) ones only.

## Special permissions (`WRITE_SETTINGS` and friends)

A handful of Android permissions — `WRITE_SETTINGS` is the one this project
uses — are neither install-time nor runtime-dialog: Android only grants them
through a dedicated Settings screen (`ACTION_MANAGE_WRITE_SETTINGS`), and the
calling app finds out whether it was granted by checking back
(`Settings.System.canWrite()`) after the user returns, not from a result
code. That doesn't fit `PlatformCapability`/`ensure()` — there's no
"the user tapped Deny" dialog to plumb — so it gets its own method,
`PermissionGate.ensureWriteSettings()`, backed by its own `MainActivity`
launcher (`ActivityResultContracts.StartActivityForResult()`, not
`RequestPermission()`) in `AppContainer.writeSettingsRequester`.

It's still declared in the manifest (special permissions need this too,
same as a dangerous one) and still tagged with a trailing
`<!-- action.type -->` comment so `CapabilityAuditTest`'s "no untagged
permission" check still holds — it's just not required to also appear in
`PlatformCapabilities.all`, since that list is specifically the ones
`ensure()` can handle. A future special permission follows the same shape:
a new `PermissionGate.ensure<Whatever>()` method, its own `MainActivity`
launcher, a manifest entry with a comment, and a note here.
