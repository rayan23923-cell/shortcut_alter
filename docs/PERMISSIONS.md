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
