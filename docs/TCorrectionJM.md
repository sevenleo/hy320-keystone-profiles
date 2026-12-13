# TCorrectionJM — the original keystone app

**Function: the app that adjusts the projected image** — keystone (trapezoid) geometry, zoom and
focus. Keystone Profiles depends on it and never replaces it.

| Property | Details |
|---|---|
| Package | `com.softwinner.tcorrection` (label *TCorrectionJM*) |
| Version | `versionName=11`, `versionCode=30` |
| Device path | `/system/app/TCorrectionJM/TCorrectionJM.apk` — system app, platform-signed, runs as `android.uid.system` (uid 1000) |
| APK checked | 4,401,241 bytes, md5 `382355ae2ed10de73204cf11a2d4a52c` |

The vendor APK is not distributed with this project. To build from source, copy it from your own
projector (see [README — Build from Source](../README.md#build-from-source)).

**Name.** `TCorrection` = *trapezoid* (keystone) correction; the app's own resources are named
`autokeystone_*.png`. The `JM` suffix also appears inside its resources (`focus_jm.png`) and reads
as an OEM build tag — meaning unknown.

**What it does**

- Its screen is `ProjectionSettingActivity`, the image adjustment page (keystone corners, zoom,
  background, focus dialogs).
- It writes the projector geometry as system properties — `persist.keystone.*.degree`,
  `persist.keystone.zoom.percent`, `persist.cus.keystone.*`, `persist.display.keystone_*`,
  `persist.sys.auto.trapezoid` — and moves a focus/zoom motor through
  `/sys/devices/platform/motor0/*`.
- It runs a boot receiver plus a persistent background process,
  `com.softwinner.tcorrection.ProjectorService`, which reapplies the saved settings after every
  boot.

> [!CAUTION]
> `TCorrectionJM` is the only controller of keystone, zoom, and focus on the projector, and no app
> store can reinstall it. Do not uninstall or disable it.

The full static analysis is in [analysis/app-map.md](analysis/app-map.md). See also the project [README](../README.md).
