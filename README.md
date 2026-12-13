# Keystone Profiles

Named **image-geometry profiles** for the HY320 Android TV projector. Keystone Profiles saves the
current keystone corners, zoom and keystone angles under a name, and puts any saved profile back
later, for example one profile per wall or room. It installs next to the projector's own keystone
app and never replaces it.

> **Tested on one device only.** It was built and tested on the projector and firmware listed under
> [Supported device](#supported-device). On the same model and firmware it is expected to work. On
> any other model or firmware it is **untested**: check the compatibility commands below first, and
> keep the [recovery steps](#recovery) at hand.

## Download

| File | What it is |
|---|---|
| [**release/KeystoneProfiles.apk**](release/KeystoneProfiles.apk) | Keystone Profiles 3.0.0, ready to install (package `io.github.sevenleo.keystoneprofiles`) |
| Original keystone app (`TCorrectionJM.apk`) | **Not distributed here**: it is the manufacturer's software and is already on the projector (`/system/app/TCorrectionJM/TCorrectionJM.apk`). It is needed only to build from source; [Build](#build) shows how to copy it from your own device. |

On GitHub, open the APK link and choose **Download raw file**.

## Supported device

| Property | Value | How to read it (`adb shell getprop …`) |
|---|---|---|
| Model | **HY320** projector | `ro.product.model` |
| Firmware | **H713M-android11-v1.0** | `ro.product.firmware` |
| Build | `SP1A.210812.015-1730867974`, incremental `7679548`, built 2021-08-27 | `ro.build.display.id`, `ro.build.version.incremental` |
| Android | 11 (API 30), security patch 2021-10-05 | `ro.build.version.release`, `ro.build.version.security_patch` |
| SoC | Allwinner H713M (`sun50iw12p1`, platform `ares`), `armeabi-v7a` user space | `ro.sys.cputype`, `ro.hardware`, `ro.board.platform` |
| Panel | 1280×720 | `adb shell wm size` |
| Keystone app | `com.softwinner.tcorrection`, versionName `11`, versionCode `30`; APK md5 `382355ae2ed10de73204cf11a2d4a52c` | `adb shell dumpsys package com.softwinner.tcorrection` |

The build fingerprint on this firmware reports a Google Pixel 3 (`google/blueline/blueline`), so
`ro.product.brand`, `ro.product.manufacturer` and `ro.product.device` do not identify the projector;
use `ro.product.model` and `ro.product.firmware`.

**Quick compatibility check** (with ADB connected to the projector):

```powershell
adb shell getprop ro.product.model
adb shell getprop ro.product.firmware
adb shell pm path com.softwinner.tcorrection
adb shell getprop persist.keystone.zoom.percent
```

The app depends on the keystone app `com.softwinner.tcorrection` being installed and on its twelve
geometry properties (listed under [How it works](#how-it-works)). If the package is missing or
those properties are empty, the app cannot work on that device.

## Features

- **Save current** — saves the geometry that is on screen (8 corners, zoom, rotation, horizontal
  and vertical keystone) under a name. The name dialog is pre-filled with the next free
  `Profile N`, so it can be confirmed with the remote alone.
- **Profile menu** — selecting a profile opens **Apply** (with confirmation), **Rename**,
  **Delete** (with confirmation) and Cancel. A long press deletes directly.
- **Remote-friendly name entry** — the save and rename dialogs have their own key grid (digits,
  letters with an `ABC`/`abc` toggle, `- _ . ,`, Space, Delete, Clear). The system keyboard is not
  used, because the projector's Bluetooth remote sends `ENTER` on OK, which the system keyboard
  takes as "done" instead of typing the selected key. The grid accepts both `ENTER` and
  `DPAD_CENTER`. The first key typed replaces the suggested name.
- **Export and import** — *Export* writes every profile to
  `Download/keystone-profiles-<date>-<time>.json` (through MediaStore; no permission needed, and
  visible to file managers), for a backup or to copy profiles to another projector. *Import* opens
  the installed file picker and adds the profiles of the chosen file to the list. Names already in
  the list get a number (`Living room (2)`), and a file with any profile outside the limits is
  refused whole.
- **Projected-image check** — the list marks the profile that is on screen with
  `[projected now]`. *Save current* refuses to save stored settings that are not what the
  projector shows, and after an apply the app reports **Image verified** or **Not projected yet**
  with the keys to press.
- **Undo last apply** — the geometry in use is saved before every apply and can be written back.
- **Shortcut to the original** — opens the projector's own image settings screen.
- **Dark theme** by default, with a light/dark toggle.
- **Visible in every launcher** — declares both `LAUNCHER` and `LEANBACK_LAUNCHER` (TV launchers
  list only the latter) and has a 320×180 TV banner.
- **No background work** — no service, no boot receiver, no permissions. Nothing runs until the
  app is opened.

## How to use

1. Adjust the image as usual in the projector's own keystone settings.
2. Open **Keystone Profiles** → **Configuration profiles** → **Save current**, type a name and
   press **OK**.
3. To use a profile later: select it → **Apply** → confirm. The app writes the profile and opens
   the original app's **Zoom** screen. Press **Down, then Up** there (or **Up, then Down** if the
   profile's zoom is 50), then **Back**. The projector moves the image only when the original app
   re-applies it, which those two key presses do.
4. Back in the list, the app confirms **Image verified** when the image matches the profile.

## How it works

The keystone app runs as the system user. Every image change ends in a SurfaceFlinger binder call
(`transact(1050, "android.ui.ISurfaceComposer")` with eight corner offsets) that SurfaceFlinger
accepts only from uid 0 or 1000. An ordinary app cannot make that call, so the work is split:

1. **Keystone Profiles writes the twelve source properties** of a profile:
   `persist.cus.keystone.{lbx,lby,ltx,lty,rbx,rby,rtx,rty}` (corners),
   `persist.keystone.zoom.percent`, `persist.keystone.rotation.degree`,
   `persist.keystone.horizontal.degree` and `persist.keystone.vertical.degree`.
2. **The original app moves the image.** Each Up/Down press in its exported
   `com.softwinner.tcorrection.projection.ZoomActivity` recomputes the whole geometry from those
   properties and sends it to SurfaceFlinger. The original then stores the result in eight mirror
   properties, `persist.display.keystone_*`.

`Geometry.java` is a pure-Java copy of the original's corner math, checked bit-exact against two
geometries read from the device. Comparing its result with the mirrors tells whether a geometry is
the one projected now.

### Safety guards on every apply

- **Allowlist:** only the twelve properties above are written; never a mirror, motor, vendor or
  auto-keystone property.
- **Limits of the original screens:** zoom `50..100`; horizontal and vertical `-40..40`; corners
  `0..210` in steps of `3`; rotation `0`. Values outside are rejected, never clamped, both on import
  and on apply.
- **Auto keystone:** applying is refused while `persist.sys.auto.trapezoid` is on, because the
  original's sensor loop would overwrite the corners.
- **Backup and Undo:** the values in use are saved before every apply.
- **Read-back:** every written property is read back; on any mismatch the previous values are
  restored and the apply is reported as failed.
- **No privileged paths:** writes use the hidden `SystemProperties.set` through reflection only.
  The app never runs `su`, never calls SurfaceFlinger and never writes sysfs.

## Install

Download [release/KeystoneProfiles.apk](release/KeystoneProfiles.apk) and install it from a USB
drive with a file manager, or over ADB:

```powershell
adb install release\KeystoneProfiles.apk
```

It installs next to the original keystone app and appears in the launcher as
**Keystone Profiles**. To remove it: `adb uninstall io.github.sevenleo.keystoneprofiles` (the
saved profiles are removed with it; export them first).

## Recovery

If an applied geometry is unusable:

1. **Undo last apply** in Keystone Profiles, then Down/Up in the original Zoom screen.
2. In the original app's *Corner Correction* screen, MENU resets all corners and angles to `0`
   and the zoom to `100`.
3. Over ADB, if the shell can run `su` (it can on the tested firmware), write known values back
   and re-apply them from the original Zoom screen, for example:

```powershell
adb shell su 0 setprop persist.keystone.zoom.percent 100
```

Before experimenting on a new device, note the twelve values with
`adb shell getprop | findstr keystone`.

## Known limitations

- **Property writes from an ordinary app** work on the tested firmware. Other firmware may refuse
  them; the apply then fails safely and nothing changes.
- **Applying needs two key presses** in the original Zoom screen; the app cannot move the image
  by itself.
- **Focus and aspect ratio are not covered.** Focus is driven by a separate privileged component,
  and the original app has no aspect-ratio control.
- **The original `TCorrectionActivity` must not be opened directly**: it reads the
  `persist.display.keystone_*` floats as integers and would zero the keystone. Keystone Profiles
  never opens it.
- **Not yet verified on the device:** an apply that changes the image to a *different* saved
  profile end to end (applies of the profile already projected, save, rename, delete, export and
  import were verified).

## Build

The build runs on Windows with PowerShell. It decodes the original APK with Apktool, overlays the
manifest and resources, applies smali transforms, compiles the Java sources into a second dex and
signs the result.

### Toolchain

Place these under `tools\` (the folder is not tracked; `tools\env.ps1` puts them on `PATH`):

| Folder | Content | Version used |
|---|---|---|
| `tools\apktool\` | `apktool_3.0.3.jar` and `apktool.bat` | Apktool 3.0.3 |
| `tools\build-tools\` | Android SDK build-tools (aapt2, d8, zipalign, apksigner) | 34.0.0 |
| `tools\android-30\` | `android.jar` of the Android 11 SDK platform | API 30 |
| `tools\platform-tools\` | `adb` | 37.0.1 |

A JDK 17 must be installed (`javac` on `PATH`).

### Steps

```powershell
# 1. copy the original APK from your projector (never published here)
adb pull /system/app/TCorrectionJM/TCorrectionJM.apk original-apk\TCorrectionJM.apk

# 2. decode it (once)
java -jar tools\apktool\apktool_3.0.3.jar d original-apk\TCorrectionJM.apk -o work\decoded

# 3. create a signing key (once) and keys\signing.ps1
keytool -genkeypair -keystore keys\release.keystore -storetype PKCS12 -alias release -keyalg RSA -keysize 4096 -validity 10950 -dname "CN=Keystone Profiles"

# 4. build
powershell -ExecutionPolicy Bypass -File build\build-all.ps1 -Clean
```

`keys\signing.ps1` is a small untracked script read by the build:

```powershell
$Keystore = "$root\keys\release.keystore"
$KeyAlias = 'release'
$KsPass   = '<keystore password>'
$KeyPass  = '<key password>'
```

Keep the same key for every release: Android installs an update over the app only when it is
signed with the same key. A build made with your own key cannot update the published APK; uninstall
it first.

`build-all.ps1` rebuilds `classes2.dex` (`build-dex.ps1`), copies `work\decoded`, writes the app
version, overlays manifest, icons and values, applies the smali transforms, runs `apktool b`,
injects the dex, zip-aligns, signs, and checks the result with `apksigner verify` and
`aapt2 dump badging`. The output is `out\KeystoneProfiles.apk`; copy it to `release\` to publish.
The version is set at the top of `build-all.ps1`.

### Tests

`JsonProfileTest` is a plain `main` program that needs only the JDK:

```powershell
$t = Join-Path $env:TEMP 'kp-test'
$p = 'src\java\io\github\sevenleo\keystoneprofiles\profile'
javac -d $t "$p\Json.java" "$p\Profile.java" "$p\ProfileJson.java" "$p\Geometry.java" src\test\io\github\sevenleo\keystoneprofiles\profile\JsonProfileTest.java
java -cp $t io.github.sevenleo.keystoneprofiles.profile.JsonProfileTest
```

It prints one `PASS` line per case and `ALL TESTS PASSED`. The cases cover JSON round trips,
malformed input, import merge renaming, the validation limits, whole-file import rejection, the
re-apply key order and the corner math against two geometries read from the device.

## Source layout

```
src\app-overlay\
    AndroidManifest.main.xml   manifest: two activities, lifecycle provider, <queries> for the original
    res\values\                mod_strings.xml, mod_colors.xml, styles.xml (with the dark themes)
    icons\                     projector-source.png and the generated mipmaps and TV banner
src\java\io\github\sevenleo\keystoneprofiles\
    Props.java                 system-property access (setDirect: reflection only)
    Prefs.java, ThemeKit.java  theme preference and theme application
    profile\Json.java          dependency-free JSON writer and parser
    profile\Profile.java       profile model, limits, re-apply key order
    profile\Geometry.java      copy of the original corner math
    profile\ProfileJson.java   (de)serialization, validated import, import merge
    profile\ProfileStore.java  profiles.json and the Undo backup in the app's files folder
    profile\ProfileApply.java  allowlisted write with backup and read-back, Undo, capture
    ui\ModSettingsActivity.java    start screen
    ui\ProfileListActivity.java    profile list, menu, key grid, export and import
    FileIo.java, sys\FlingerBridge.java   used only by original code that no manifest entry reaches
src\test\...\JsonProfileTest.java  pure-JVM tests
build\build-all.ps1            full build
build\build-dex.ps1            javac + d8 -> classes2.dex
build\apply-smali-patch.ps1    smali transforms with read-back assertions
build\build-icons.ps1          launcher icons and TV banner from the source PNG
release\KeystoneProfiles.apk   published APK
docs\                          analysis of the original app, changelog
```

Local, untracked folders: `tools\` (toolchain), `original-apk\` (your copy of the vendor APK),
`work\` (decoded tree and intermediates), `out\` (build output) and `keys\` (signing key).

The decoded original code is still compiled into the APK, but no manifest entry points to its
screens, so it never runs. Strings for the new screens are resolved by name (`getIdentifier`)
because the dex has no generated `R` class for the new package.

## Documentation

| Guide | Content |
|---|---|
| [docs/analysis/app-map.md](docs/analysis/app-map.md) | Static map of the original keystone app, with four subsystem dossiers |
| [docs/TCorrectionJM.md](docs/TCorrectionJM.md) | Short note on the original app |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | Change history |
| [AGENTS.md](AGENTS.md) | Rules for contributors and coding agents |

## Disclaimer

Keystone Profiles is an independent project, not affiliated with or endorsed by the projector's
manufacturer. The APK is built from the manufacturer's keystone app and contains its code and
resources. It changes display settings of the projector: use it at your own risk, and only on a
device you own.
