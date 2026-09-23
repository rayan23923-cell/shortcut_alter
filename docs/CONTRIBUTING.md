# Contributing

## Branching

- `main` is always releasable.
- Feature branches: `feature/<short-name>`; fixes: `fix/<short-name>`.
- One PR per action or per screen where possible — see `docs/ADDING_ACTIONS.md`,
  the design keeps these independent on purpose, so keep the diffs that way too.

## Before opening a PR

```bash
./gradlew :core:test ktlintCheck   # engine tests + formatting, seconds
./gradlew :app:testDebug           # if you touched :app
```

## Review checklist

- [ ] New action registered (`CoreActions.all` / `PlatformActionRegistry.build`).
- [ ] New permission, if any, follows `docs/PERMISSIONS.md` exactly
      (capability entry + manifest comment + `ensure()` call).
- [ ] `ShortcutException` messages are things a non-technical user could read.
- [ ] No new dependency from `:core` on Android — if the IDE lets you import
      `android.*` in `:core`, something is misconfigured; flag it.
- [ ] Tests added near the code (`core/src/test` for engine/actions,
      `app/src/test` for view models / repositories / the capability audit).

## Code owners

`.github/CODEOWNERS` routes `core/**` (engine + pure actions) and
`app/src/main/.../platform/**` + `AndroidManifest.xml` (permissions surface)
to separate review groups — fill in real usernames/teams there once the repo
has more than one contributor.

## Commit messages

Imperative, one logical change per commit (`Add device.torch action`, not
`fixes`). PRs squash-merge; commit history inside a branch can be messy,
`main`'s history should not be.
