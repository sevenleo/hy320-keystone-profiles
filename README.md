<div align="center">
  <img src="src/app-overlay/icons/projector-source.png" width="88" alt="Keystone Profiles icon" />
  <h1>Keystone Profiles</h1>
  <p>
    Named image-geometry profiles for the <strong>HY320</strong> Android TV projector (<code>H713M-android11-v1.0</code>).<br/>
    Save keystone corners, zoom, and keystone angles per room or wall, and switch between them safely without replacing the stock projector app.
  </p>

  <p>
    <img src="https://img.shields.io/badge/Android-11%20(API%2030)-3DDC84?logo=android&logoColor=white" alt="Android 11 (API 30)" />
    <img src="https://img.shields.io/badge/Tested-HY320%20(H713M--android11--v1.0)-0A66C2" alt="Tested on HY320 (H713M-android11-v1.0)" />
    <img src="https://img.shields.io/badge/Permissions-None-brightgreen" alt="Zero Permissions" />
    <img src="https://img.shields.io/badge/Root-Not%20Required-brightgreen" alt="Root Not Required" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License" /></a>
  </p>
</div>

> [!WARNING]
> **Tested on one exact device and firmware only.**
> Keystone Profiles was built and tested exclusively on the **HY320** projector running firmware **`H713M-android11-v1.0`** (details under [Supported Device](#supported-device)).
> - **Same model and firmware:** expected to work out of the box.
> - **Any other model or firmware:** **untested** — run the [Quick Compatibility Check](#quick-compatibility-check) first and keep the [Recovery](#recovery) steps at hand.

## Contents

- [Download & Install](#download--install)
- [Supported Device](#supported-device)
- [Features](#features)
- [How to Use](#how-to-use)
- [How It Works](#how-it-works)
- [Safety Guards](#safety-guards)
- [Recovery](#recovery)
- [Known Limitations](#known-limitations)
- [Build from Source](#build-from-source)
- [Project Structure](#project-structure)
- [Documentation](#documentation)
- [License & Disclaimer](#license--disclaimer)

---

## Download & Install

| Artifact | Where to get it | Notes |
|---|---|---|
| **Keystone Profiles APK** (`io.github.sevenleo.keystoneprofiles`) | [**GitHub Releases**](../../releases) or direct file [**release/KeystoneProfiles.apk**](release/KeystoneProfiles.apk) | Ready-to-install side-by-side APK. On GitHub, open the file link and choose **Download raw file**, or download from Releases. See [CHANGELOG](docs/CHANGELOG.md) for release notes. |
| **Original keystone app** (`TCorrectionJM.apk`) | Already on the projector (`/system/app/TCorrectionJM/TCorrectionJM.apk`) | **Never distributed here** (manufacturer software). Required only if you build from source; [Build from Source](#build-from-source) shows how to pull it from your own device. |

### Installation

Install **Keystone Profiles** from a USB drive using a file manager on the projector, or over ADB:

```powershell
adb install release\KeystoneProfiles.apk
```

It installs side-by-side next to the original keystone app and appears in the launcher as **Keystone Profiles**.

To uninstall (export your profiles first, as app data is deleted on uninstall):

```powershell
adb uninstall io.github.sevenleo.keystoneprofiles
```

---

## Supported Device

This is the exact hardware and firmware environment the project was designed for and verified against:

| Property | Verified Value | How to read it (`adb shell getprop ...`) |
|---|---|---|
| **Model** | **HY320** projector | `ro.product.model` |
| **Firmware** | **`H713M-android11-v1.0`** | `ro.product.firmware` |
| **Build** | `SP1A.210812.015-1730867974`, incremental `7679548`, built `2021-08-27` | `ro.build.display.id`, `ro.build.version.incremental` |
| **Android** | 11 (API 30), security patch `2021-10-05` | `ro.build.version.release`, `ro.build.version.security_patch` |
| **SoC** | Allwinner H713M (`sun50iw12p1`, platform `ares`), `armeabi-v7a` user space | `ro.sys.cputype`, `ro.hardware`, `ro.board.platform` |
| **Panel** | `1280×720` | `adb shell wm size` |
| **Keystone app** | `com.softwinner.tcorrection` (`versionName=11`, `versionCode=30`, APK md5 `382355ae2ed10de73204cf11a2d4a52c`) | `adb shell dumpsys package com.softwinner.tcorrection` |

> [!NOTE]
> The build fingerprint on this firmware spoofs a Google Pixel 3 (`google/blueline/blueline`), so `ro.product.brand`, `ro.product.manufacturer`, and `ro.product.device` do **not** identify the projector. Always check `ro.product.model` and `ro.product.firmware`.

### Quick Compatibility Check

Run these four commands over ADB before installing on an unverified unit:

```powershell
adb shell getprop ro.product.model
adb shell getprop ro.product.firmware
adb shell pm path com.softwinner.tcorrection
adb shell getprop persist.keystone.zoom.percent
```

Keystone Profiles requires `com.softwinner.tcorrection` to be present and the twelve geometry properties (listed under [How It Works](#how-it-works)) to be populated. If the package is missing or those properties are empty, the app cannot operate on that device.

---

## Features

### Profile Management
- **Unified main screen** — opens directly to your saved profiles with **Save Current**, **Undo**, **Import**, **Export**, **Projector Settings**, and the **Theme** toggle reachable from one screen.
- **Save current geometry** — captures the active on-screen geometry (8 corners, zoom, rotation, horizontal and vertical keystone) under a custom name. Pre-fills `Profile N` so you can confirm with a single remote click.
- **One-click profile actions** — select any profile card to apply it with a single confirmation (**Apply & Open Zoom**), or use the inline **Rename** and **Delete** buttons on the same row (Delete prompts with a simple confirmation).
- **Backup & portability** — **Export** writes all profiles to `Download/keystone-profiles-<date>-<time>.json` via `MediaStore` (no storage permission needed). **Import** merges profiles from a chosen JSON file, auto-numbering duplicate names (`Living room (2)`) and rejecting the entire file if any profile violates safety limits.

### Remote-Friendly TV UX
- **Custom D-pad key grid** — save and rename dialogs include a built-in key grid (digits, `ABC`/`abc` toggle, `- _ . ,`, Space, Delete, Clear) accepting both `ENTER` and `DPAD_CENTER`. The system IME is avoided because the HY320 Bluetooth remote sends `ENTER` on OK, which Android's keyboard interprets as "Done" instead of typing characters. The first key press replaces the suggested name.
- **High-contrast D-pad focus** — rounded cards and action buttons highlight clearly in both dark and light themes for effortless navigation on a 1280×720 screen.
- **Universal launcher visibility** — declares both `LAUNCHER` and `LEANBACK_LAUNCHER` (required by Android TV launchers) and ships a `320×180` TV banner.
- **Theme support** — defaults to dark theme for projector viewing, with a header toggle between Light and Dark.
- **Direct shortcut** — includes a header button to open the original projector image settings.

### Verification & Safety
- **Projected-image verification** — marks the currently active profile with a `PROJECTED` badge and green accent bar. **Save Current** refuses to record unapplied settings when stored properties differ from what is projected, and returning from the Zoom screen verifies the hardware mirrors automatically (prompting only if the image has not been updated yet).
- **One-step Undo** — backs up the previous geometry before every apply so it can be restored anytime with a single confirmation.

### Zero-Footprint Design
- **No background work** — no persistent service, no boot receiver, and zero Android permissions. Nothing runs until you open the app.

---

## How to Use

1. Adjust the image as usual in the projector's own keystone settings (or use **Projector Settings** in the header).
2. Open **Keystone Profiles** → **Save Current**, enter a name, and select **OK**.
3. To restore a profile later, select its card → **Apply & Open Zoom**. Keystone Profiles writes the profile properties and opens the stock app's **Zoom** screen directly.
4. On the **Zoom** screen, press **Down, then Up** on the remote (or **Up, then Down** if the profile's zoom is `50`), then press **Back**. These two key presses instruct the stock app to push the updated geometry to the display hardware.
5. Back in Keystone Profiles, the app verifies the hardware mirrors and marks the profile as **PROJECTED**.
6. To rename or remove a profile, press **→** on the remote from any profile row to reach its inline **Rename** or **Delete** button.

---

## How It Works

The stock keystone app (`com.softwinner.tcorrection`) runs with system UID (`android.uid.system`). Every visual geometry update ends in a SurfaceFlinger binder call (`transact(1050, "android.ui.ISurfaceComposer")` carrying eight corner offsets) that SurfaceFlinger accepts only from UID `0` or `1000`. Because an ordinary third-party app cannot make that call, Keystone Profiles splits the responsibility cleanly:

```mermaid
flowchart LR
    A["Keystone Profiles<br/>(unprivileged app)"] -->|"1. Writes 12 allowlisted<br/>SystemProperties"| B["Android Property Service<br/>(persist.cus.keystone.* / persist.keystone.*)"]
    A -->|"2. Launches"| C["com.softwinner.tcorrection<br/>(ZoomActivity)"]
    C -->|"3. User presses Down/Up<br/>recomputes & commits"| D["SurfaceFlinger<br/>transact(1050)"]
    D -->|"4. Updates mirrors"| E["persist.display.keystone_*<br/>(8 corner floats)"]
    E -->|"5. Verified by Geometry.java"| A
```

1. **Keystone Profiles writes the 12 source properties:**
   - Corners: `persist.cus.keystone.{lbx,lby,ltx,lty,rbx,rby,rtx,rty}`
   - Controls: `persist.keystone.zoom.percent`, `persist.keystone.rotation.degree`, `persist.keystone.horizontal.degree`, `persist.keystone.vertical.degree`
2. **The stock app updates the display:** Pressing Up/Down in `com.softwinner.tcorrection.projection.ZoomActivity` recalculates the geometry from those source properties, sends it to `SurfaceFlinger`, and persists the resulting eight mirror values in `persist.display.keystone_*`.
3. **Bit-exact verification:** `Geometry.java` mirrors the original app's corner math (validated bit-exact against device captures) and compares the expected corners against `persist.display.keystone_*` to confirm whether a profile is currently projected.

---

## Safety Guards

Every apply and import enforces strict validation:

- **Strict allowlist:** only the 12 source properties above are ever written — never display mirrors, motor sysfs nodes, OEM vendor paths, or auto-keystone flags.
- **Exact range enforcement:** zoom `50..100`; horizontal and vertical `-40..40`; corners `0..210` in steps of `3`; rotation `0`. Out-of-range values are rejected rather than clamped, both on import and on apply.
- **Auto-keystone lock check:** applying is blocked while `persist.sys.auto.trapezoid` is enabled, preventing the stock sensor loop from immediately overwriting your corners.
- **Pre-apply backup & Undo:** current property values are saved internally before every apply.
- **Read-back verification:** every written property is read back immediately; if any value mismatches, the previous values are restored and the apply fails safely.
- **No privileged escalation:** writes use Android's hidden `SystemProperties.set` via reflection only — never `su`, never direct `SurfaceFlinger` calls, and never `sysfs` writes.

---

## Recovery

If an applied geometry ever leaves the image distorted or unusable:

1. Use **Undo last apply** inside Keystone Profiles, then press **Down, then Up** in the stock Zoom screen.
2. Open the stock app's **Corner Correction** screen and press **MENU** on the remote to reset all corners and angles to `0` and zoom to `100`.
3. Over ADB (if your shell supports `su`, which the tested `H713M-android11-v1.0` firmware allows), restore safe values manually and trigger a re-apply in the stock Zoom screen:

> [!CAUTION]
> Always record your current twelve keystone properties (`adb shell getprop | findstr keystone`) before experimenting on an untested device or firmware.

```powershell
adb shell su 0 setprop persist.keystone.zoom.percent 100
```

---

## Known Limitations

- **Unverified firmware behavior:** property writes from an ordinary app succeed on `H713M-android11-v1.0`, whereas stricter firmware builds may block them; in that case, applies fail safely without altering settings.
- **Two-press handoff:** updating the live image requires pressing Down/Up (or Up/Down) in the stock Zoom screen because only the system-signed app can invoke `SurfaceFlinger`.
- **Focus & aspect ratio:** focus is controlled by a separate privileged motor subsystem, and the stock app exposes no aspect-ratio setting.
- **Stock `TCorrectionActivity` quirk:** never launch the original `TCorrectionActivity` directly — it reads `persist.display.keystone_*` floats as integers and zeroes out keystone values. Keystone Profiles never opens it.
- **End-to-end profile switch verification:** saving, renaming, deleting, exporting, importing, and re-applying the already-projected profile were verified on hardware; switching end-to-end to a *different* saved profile has not yet been hardware-verified.

---

## Build from Source

The build pipeline runs on Windows with PowerShell. It decodes your projector's stock APK with Apktool, overlays the manifest, resources, and icons, applies smali patches, compiles the Java sources into `classes2.dex`, and signs the output APK.

### Toolchain

Place the required tools under `tools\` (untracked; `tools\env.ps1` adds them to `PATH`). **JDK 17** (`javac`) must also be available on `PATH`.

| Folder | Contents | Version used |
|---|---|---|
| `tools\apktool\` | `apktool_3.0.3.jar` and `apktool.bat` | Apktool `3.0.3` |
| `tools\build-tools\` | Android SDK build-tools (`aapt2`, `d8`, `zipalign`, `apksigner`) | `34.0.0` |
| `tools\android-30\` | Android 11 SDK platform (`android.jar`) | API `30` |
| `tools\platform-tools\` | `adb` | `37.0.1` |

### Build Steps

```powershell
# 1. Pull the original APK from your own projector (never distributed here)
adb pull /system/app/TCorrectionJM/TCorrectionJM.apk original-apk\TCorrectionJM.apk

# 2. Decode it once with Apktool
java -jar tools\apktool\apktool_3.0.3.jar d original-apk\TCorrectionJM.apk -o work\decoded

# 3. Create a signing keystore (once) and configure keys\signing.ps1
keytool -genkeypair -keystore keys\release.keystore -storetype PKCS12 -alias release -keyalg RSA -keysize 4096 -validity 10950 -dname "CN=Keystone Profiles"

# 4. Run the full clean build
powershell -ExecutionPolicy Bypass -File build\build-all.ps1 -Clean
```

Create an untracked `keys\signing.ps1` file with your keystore credentials:

```powershell
$Keystore = "$root\keys\release.keystore"
$KeyAlias = 'release'
$KsPass   = '<keystore password>'
$KeyPass  = '<key password>'
```

> [!IMPORTANT]
> Keep the same signing key across upgrades. Android only installs updates signed with the same certificate; self-signed builds require uninstalling any pre-installed release first.

`build-all.ps1` compiles `classes2.dex` (`build-dex.ps1`), copies `work\decoded`, sets the version from the top of `build-all.ps1`, overlays the manifest, icons, and resources, runs `apply-smali-patch.ps1`, rebuilds via `apktool b`, injects `classes2.dex`, runs `zipalign`, signs the APK, and validates it with `apksigner verify` and `aapt2 dump badging`. Output is written to `out\KeystoneProfiles.apk`.

### Tests

`JsonProfileTest` is a standalone pure-JVM test runner requiring only the JDK:

```powershell
$t = Join-Path $env:TEMP 'kp-test'
$p = 'src\java\io\github\sevenleo\keystoneprofiles\profile'
javac -d $t "$p\Json.java" "$p\Profile.java" "$p\ProfileJson.java" "$p\Geometry.java" src\test\io\github\sevenleo\keystoneprofiles\profile\JsonProfileTest.java
java -cp $t io.github.sevenleo.keystoneprofiles.profile.JsonProfileTest
```

It outputs `PASS` per case followed by `ALL TESTS PASSED`, covering JSON serialization round trips, malformed inputs, import merge renaming, range validation, whole-file import rejection, re-apply key order, and corner math verified against hardware captures.

---

## Project Structure

```text
src\
  app-overlay\
    AndroidManifest.main.xml         manifest (single activity, isolated provider, <queries>)
    res\values\                      mod_strings.xml, mod_colors.xml, styles.xml (dark themes)
    icons\                           projector-source.png and generated mipmaps + TV banner
  java\io\github\sevenleo\keystoneprofiles\
    Props.java                       reflection-based SystemProperties access
    Prefs.java, ThemeKit.java        theme preference and UI theme helper
    profile\Json.java                dependency-free JSON parser/writer
    profile\Profile.java             profile model, validation limits, key order
    profile\Geometry.java            mirror of stock corner geometry math
    profile\ProfileJson.java         JSON (de)serialization and import validation/merge
    profile\ProfileStore.java        profiles.json and Undo backup storage
    profile\ProfileApply.java        allowlisted property write, backup, read-back, Undo
    ui\ModSettingsActivity.java      unified main screen, profile list, D-pad key grid, export/import
    ui\UiKit.java                    dark/light palettes, D-pad focus drawables, styled controls
    FileIo.java, sys\FlingerBridge.java   unused stubs referenced only by unreachable original code
  test\...\JsonProfileTest.java      pure-JVM test suite
build\
  build-all.ps1                      end-to-end build pipeline
  build-dex.ps1                      javac + d8 -> classes2.dex
  apply-smali-patch.ps1              smali transformations with read-back checks
  build-icons.ps1                    generates launcher icons and TV banner
release\KeystoneProfiles.apk         published release APK
docs\                                original app reverse engineering, changelog, plans
```

Untracked local directories: `tools\`, `original-apk\`, `work\`, `out\`, and `keys\`.

---

## Documentation

| Document | Description |
|---|---|
| [docs/analysis/app-map.md](docs/analysis/app-map.md) | Consolidated static analysis of `TCorrectionJM.apk` and links to the four subsystem dossiers |
| [docs/TCorrectionJM.md](docs/TCorrectionJM.md) | Summary of the stock keystone app (`com.softwinner.tcorrection`) |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | Release history and changes |
| [AGENTS.md](AGENTS.md) | Repository rules and conventions for contributors and coding agents |

---

## License & Disclaimer

Original source code, overlay resources, build scripts, and documentation in this repository are licensed under the [MIT License](LICENSE).

Keystone Profiles is an independent project and is not affiliated with or endorsed by the projector's manufacturer. Because the built APK repackages components of the manufacturer's stock keystone application, those vendor binaries and resources remain the property of their respective copyright holders and are excluded from the MIT License. Modifying projector display properties is done at your own risk and only on hardware you own.
