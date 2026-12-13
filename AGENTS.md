# Agent Instructions — Keystone Profiles

Rules for any contributor or coding agent working in this repository. Start at the
[README](README.md), which explains the app, the supported device, the build and every guide.

## Scope

- This repository builds Keystone Profiles (`io.github.sevenleo.keystoneprofiles`), a
  side-by-side profile manager for the keystone app of the HY320 projector
  (`com.softwinner.tcorrection`). The original app applies every image change; this app only
  writes the twelve allowlisted geometry properties.
- Never publish the vendor APK (`original-apk/`) or anything decoded from it outside the built APK.
- Device work (install, uninstall, property writes) is done only with the device owner's consent.
  Read the twelve geometry properties before any write so the change can be undone.

## Layout

| Path | Tracked by Git | Content |
|---|---|---|
| `src/`, `build/`, `tools/env.ps1` | yes | Overlay resources, Java sources, tests, build scripts, environment script |
| `docs/` | yes | Analysis of the original app, changelog, plans |
| `LICENSE` | yes | MIT License for original code, scripts, and documentation |
| `release/KeystoneProfiles.apk` | yes | The published APK |
| `tools/` (rest), `original-apk/`, `work/`, `out/`, `keys/` | no | Toolchain, vendor APK, decoded tree, build output, signing key |

## Build and validation

From the project root (toolchain and steps in the README):

```powershell
powershell -ExecutionPolicy Bypass -File build\build-all.ps1 -Clean
```

`build-all.ps1` rebuilds the dex and ends with `apksigner verify` and `aapt2 dump badging`
checks. Run `JsonProfileTest` (README > Tests) after any change under `profile/`.

## Releases

1. Bump `$VersionName` and `$VersionCode` at the top of `build\build-all.ps1` (semver).
2. Build, then copy `out\KeystoneProfiles.apk` to `release\KeystoneProfiles.apk`.
3. Sign every release with the same key, or users cannot update over the installed app.

## Documentation maintenance

1. For every change, review the affected documentation and keep `README.md` accurate as the index.
2. A bug fix that leaves the documented behavior accurate is recorded only in
   [docs/CHANGELOG.md](docs/CHANGELOG.md).
3. Plans live in `docs/PLAN/`, prefixed `todo_`, `done_` or `archived_`, each listed once in
   [docs/PLAN/README.md](docs/PLAN/README.md). Mark items resolved only with cited verification.
4. Each changelog entry starts with `-c <English commit message>` of at most six words. Bump the
   version (semver) only for user-visible changes.
5. Never commit signing keys or passwords.
