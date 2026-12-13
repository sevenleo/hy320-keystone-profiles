# Manifest and resources inventory

Static inventory of the packaging, permissions, components and resources of `TCorrectionJM.apk`
(`com.softwinner.tcorrection`). Written by worker **w1** in a fixed-scope static-analysis wave.
No device, no adb, no network, no rebuild: all statements come from the pre-decoded read-only trees
plus one optional read-only REA call.

## Scope

Covered by this file:

1. `AndroidManifest.xml`: declared package, version info, `uses-sdk`, `sharedUserId`, application
   attributes (label/icon/theme/persistent), all `uses-permission` and `uses-feature` entries, and
   every declared component (activity / service / receiver / provider) with exported flags,
   intent-filters and action strings. Identification of the main (launcher) activity and the boot
   receiver.
2. Resources: source of the app label, user-visible UI strings (projection/keystone/zoom/focus
   labels and dialogs), layouts used by the image-adjustment screens, the `autokeystone_*` and
   `focus_jm*` drawables, and the locale folders present.
3. Rebrand analysis: every location where the app NAME and the PACKAGE name appear in the manifest
   and resources (label resource, package attribute, authorities, action strings).
4. Coexistence analysis: which components would cause side effects if a clone also ran, and the safe
   default for each.

Out of scope here: decompiled business logic details, property/motor semantics beyond what is
needed for the coexistence analysis, and any device verification.

## Evidence

Read-only inputs used (paths relative to the project root):

| Input | Used for |
|---|---|
| `work\decoded\AndroidManifest.xml` | package, SDK attributes, permissions, components |
| `work\decoded\apktool.yml` | decoded `sdkInfo` (min/target SDK) and `versionInfo` |
| `work\decoded\res\values\strings.xml` | default (English) label + UI strings |
| `work\decoded\res\values-*/strings.xml` | per-locale label and UI strings (32 app locales) |
| `work\decoded\res\values\arrays.xml` | projection / mounting-mode list strings |
| `work\decoded\res\values\styles.xml` | `Theme.Settings`, `Theme.Settings2` |
| `work\decoded\res\values\public.xml` | pinned resource IDs (indicates public resources) |
| `work\decoded\res\layout\*` | layouts of the adjustment screens and dialogs |
| `work\decoded\res\drawable\*`, `drawable-xhdpi\*`, `mipmap-*\*` | app graphics and icons |
| `work\decoded\smali\com\softwinner\tcorrection\**` | bytecode confirmation of classes and paths |
| `work\jadx-src\sources\com\softwinner\tcorrection\**` | Java view of the same classes |
| `work\decoded\original\META-INF\MANIFEST.MF` | confirmation that the APK has one `classes.dex`, `resources.arsc`, and no `lib/` or `assets/` |
| `TCorrectionJM.md` | repo note used only for cross-checking (label, version) |

Optional confirmation tool (one call, succeeded, read-only, artifact authority):

* `tools.rea.inspect_android_package(path="TCorrectionJM.apk", detail="summary")`
  returned `evidence_id = ev_061fdda5221e37476da57d37b4d633bb9f8da5971a7cd21697daff955d42a909`,
  authority `shipped-artifact`, confidence `derived`, with `package_name=com.softwinner.tcorrection`,
  `version_name=11`, `version_code=30`, `min_sdk=30`, `target_sdk=30`, and the same permission list
  recorded in Observations §2.

Not used: `adb`, `apktool`, `jadx`, any device or network access, any build step.

## Observations

### 1. Manifest identity and SDK

* Declared package is `com.softwinner.tcorrection` (`work\decoded\AndroidManifest.xml:2`), confirmed
  by REA (`package_name=com.softwinner.tcorrection`, evidence above).
* `android:sharedUserId="android.uid.system"` on `<manifest>`
  (`work\decoded\AndroidManifest.xml:2`).
* `android:compileSdkVersion="30"`, `android:compileSdkVersionCodename="11"`,
  `platformBuildVersionCode="30"`, `platformBuildVersionName="11"`
  (`work\decoded\AndroidManifest.xml:2`).
* The decoded manifest XML contains **no** `android:versionCode`, `android:versionName` or
  `<uses-sdk>` element (`work\decoded\AndroidManifest.xml:1-40`). These were moved by the decoder
  into `work\decoded\apktool.yml`: `minSdkVersion: 30`, `targetSdkVersion: 30`
  (`work\decoded\apktool.yml:7-8`) and `versionCode: 30`, `versionName: 11`
  (`work\decoded\apktool.yml:10-11`); both values are independently confirmed by the REA summary
  (`min_sdk=30`, `target_sdk=30`, `version_code=30`, `version_name=11`).
* Resource package id is 127 (`work\decoded\apktool.yml:13`), i.e. base `0x7f`.
* There is no `<permission>` declaration (the app defines no custom permission) and no `<queries>`
  element anywhere in the manifest (`work\decoded\AndroidManifest.xml:1-40`).
* No `android:allowBackup`, `android:debuggable`, `android:enabled`, `android:process` (on
  `<application>`) or `<uses-library>` element is present
  (`work\decoded\AndroidManifest.xml:1-40`).

### 2. `uses-feature` and `uses-permission`

`uses-feature` (`work\decoded\AndroidManifest.xml:3-4`):

| Line | Feature | required |
|---|---|---|
| 3 | `android.software.leanback` | `false` |
| 4 | `android.hardware.touchscreen` | `false` |

`uses-permission` (`work\decoded\AndroidManifest.xml:5-20`, reproduced verbatim and in order by the
REA summary):

| Line | Permission |
|---|---|
| 5 | `android.permission.BLUETOOTH_CONNECT` |
| 6 | `android.permission.BLUETOOTH` |
| 7 | `android.permission.BLUETOOTH_ADMIN` |
| 8 | `android.permission.SYSTEM_ALERT_WINDOW` |
| 9 | `android.permission.MANAGE_APP_OPS_MODES` |
| 10 | `android.permission.RECEIVE_BOOT_COMPLETED` |
| 11 | `android.permission.WRITE_SECURE_SETTINGS` |
| 12 | `android.permission.FOREGROUND_SERVICE` |
| 13 | `android.permission.WRITE_MEDIA_STORAGE` |
| 14 | `android.permission.READ_MEDIA_STORAGE` |
| 15 | `android.permission.READ_EXTERNAL_STORAGE` |
| 16 | `android.permission.WRITE_EXTERNAL_STORAGE` |
| 17 | `android.permission.ACTION_MEDIA_MOUNTED` |
| 18 | `android.permission.ACTION_MEDIA_REMOVED` |
| 19 | `android.permission.ACTION_MEDIA_UNMOUNTED` |
| 20 | `android.permission.RECEIVE_BOOT_COMPLETED` (**duplicate of line 10**) |

### 3. `<application>` element

Single `application` element, `work\decoded\AndroidManifest.xml:21`:

* `android:name="com.softwinner.tcorrection.BaseApplication"`
* `android:label="@string/app_name"`
* `android:icon="@mipmap/ic_launcher"`
* `android:theme="@style/Theme.Settings"`
* `android:persistent="true"`
* `android:appComponentFactory="androidx.core.app.CoreComponentFactory"`
* `android:extractNativeLibs="false"`, `android:supportsRtl="true"`, `android:usesNonSdkApi="true"`

`BaseApplication.onCreate` starts `ProjectorService` as soon as the process starts, with a new task
flag (`work\jadx-src\sources\com\softwinner\tcorrection\BaseApplication.java:12-15`).

### 4. Components

All components are declared inside the single `<application>` block
(`work\decoded\AndroidManifest.xml:22-38`).

| Type | Name | Line | exported | Other attributes | Intent filter |
|---|---|---|---|---|---|
| activity | `com.softwinner.tcorrection.projection.ProjectionSettingActivity` | 22 | `true` | `launchMode="singleTask"`, `screenOrientation="landscape"`, `configChanges="keyboardHidden\|orientation"` | `android.intent.action.MAIN` only (lines 23-25) |
| activity | `com.softwinner.tcorrection.projection.ManuelCorrectionActivity` | 27 | `true` | `theme="@style/Theme.Settings2"` | none |
| activity | `com.softwinner.tcorrection.projection.RecyclerviewBaseActivity` | 28 | `false` | abstract base class | none |
| activity | `com.softwinner.tcorrection.projection.AngleActivity` | 29 | `true` | `theme="@style/Theme.Settings2"` | none |
| activity | `com.softwinner.tcorrection.projection.ZoomActivity` | 30 | `true` | `theme="@style/Theme.Settings2"` | none |
| activity | `com.softwinner.tcorrection.Trapezoid.TCorrectionActivity` | 31 | `true` | — | none |
| service | `com.softwinner.tcorrection.service.ProjectorService` | 32 | `true` | `android:process="com.softwinner.tcorrection.ProjectorService"` | none |
| receiver | `com.softwinner.tcorrection.receiver.BootBroadcastReceiver` | 33 | not set (implicit default) | `android:priority="2147483647"` on the filter (line 34) | `android.intent.action.BOOT_COMPLETED` (line 35) |
| provider | `androidx.lifecycle.ProcessLifecycleOwnerInitializer` | 38 | `false` | `android:authorities="androidx.lifecycle.extensions.lifecycle-process"`, `android:multiprocess="true"` | none |

* **Main activity:** `ProjectionSettingActivity` is the only activity with action `MAIN`
  (`work\decoded\AndroidManifest.xml:22-26`). The manifest declares **no**
  `android.intent.category.LAUNCHER` (and no `<category>` element at all) anywhere
  (`work\decoded\AndroidManifest.xml:1-40`), so the app has no home-screen launcher entry and is
  meant to be started by explicit component name.
* **Boot receiver:** `BootBroadcastReceiver`, filtered on `BOOT_COMPLETED` at maximum integer
  priority (`work\decoded\AndroidManifest.xml:33-37`).
* **Declared action strings:** the only action declared in the manifest is
  `android.intent.action.BOOT_COMPLETED` (line 35) plus `android.intent.action.MAIN` (line 24). There
  is no app-specific (custom) action string in the manifest.
* **Action strings used in code:** `android.intent.action.RUN` as the explicit start intent for
  `ProjectorService` (`work\jadx-src\sources\com\softwinner\tcorrection\BaseApplication.java:12-13`),
  and, registered dynamically at runtime by the service, `android.intent.action.MEDIA_MOUNTED`,
  `MEDIA_CHECKING`, `MEDIA_EJECT`, `MEDIA_UNMOUNTED`, `MEDIA_REMOVED` with data scheme `file`
  (`work\jadx-src\sources\com\softwinner\tcorrection\service\ProjectorService.java:135-142`).
* `ProjectorService` binds a `Messenger` in `onBind`
  (`work\jadx-src\sources\com\softwinner\tcorrection\service\ProjectorService.java:151-154`) and
  registers an accelerometer listener at startup
  (`work\jadx-src\sources\com\softwinner\tcorrection\service\ProjectorService.java:126`).
* Screen-to-layout mapping (each `setContentView` / inflate call):
  `RecyclerviewBaseActivity` → `R.layout.layout_recyclerview_base`
  (`work\jadx-src\sources\com\softwinner\tcorrection\projection\RecyclerviewBaseActivity.java:86`);
  `AngleActivity` → `activity_angle`
  (`work\jadx-src\sources\com\softwinner\tcorrection\projection\AngleActivity.java:417`);
  `ZoomActivity` → `activity_zoomscreen`
  (`work\jadx-src\sources\com\softwinner\tcorrection\projection\ZoomActivity.java:27`);
  `ManuelCorrectionActivity` → `activity_manuel_correction`
  (`work\jadx-src\sources\com\softwinner\tcorrection\projection\ManuelCorrectionActivity.java:29`);
  `TCorrectionActivity` → `activity_Trapezoid_main`
  (`work\jadx-src\sources\com\softwinner\tcorrection\Trapezoid\TCorrectionActivity.java:61`);
  the service's float view → `floatview`
  (`work\jadx-src\sources\com\softwinner\tcorrection\service\ProjectorService.java:167`);
  the full-screen touch-disable overlay → `main_layout_float_full_screen_touch_disable`
  (`work\jadx-src\sources\com\softwinner\tcorrection\focusanim\FullScreenTouchDisableFloatWindow.java:29`);
  the recycler row → `common_item_list`
  (`work\jadx-src\sources\com\softwinner\tcorrection\projection\adapter\RecyclerviewBaseAdapter.java:77`).
* `ProjectionSettingActivity` is the item list of the image-adjustment page; its rows come from
  `R.array.projection_array` and `R.array.mounting_mode_values`
  (`work\jadx-src\sources\com\softwinner\tcorrection\projection\ProjectionSettingActivity.java:34-37`),
  its title from `R.string.str_settings_title_projection`
  (`...\ProjectionSettingActivity.java:28`), and it navigates to `ZoomActivity`,
  `ManuelCorrectionActivity` and `AngleActivity` by explicit `Intent`
  (`...\ProjectionSettingActivity.java:96-101`).

### 5. Label, icon, theme

* App label source: `android:label="@string/app_name"` (`work\decoded\AndroidManifest.xml:21`), whose
  default value is **`TCorrectionJM`** (`work\decoded\res\values\strings.xml:32`).
  The repo note instead calls the label *TCorrection* (`TCorrectionJM.md:7`); the shipped resource is
  the `JM` form. `app_name` is a **public** resource with a pinned id
  (`work\decoded\res\values\public.xml:3324`).
* Icon source: `android:icon="@mipmap/ic_launcher"` (`work\decoded\AndroidManifest.xml:21`); the
  bitmap exists for five densities — `res\mipmap-mdpi`, `mipmap-hdpi`, `mipmap-xhdpi`,
  `mipmap-xxhdpi`, `mipmap-xxxhdpi`, each with `ic_launcher.png` and `ic_launcher_round.png`
  (directory listings; `res\drawable\ic_launcher_background.xml` also exists and, by naming convention,
  is an adaptive-icon background layer).
* Themes used: `Theme.Settings` on `<application>` (`work\decoded\AndroidManifest.xml:21`) and
  `Theme.Settings2` on three activities (lines 27, 29, 30). Both are defined in
  `work\decoded\res\values\styles.xml:2403` and `:2413`, both extending
  `@style/Theme.AppCompat.Light.NoActionBar`; `Theme.Settings` sets
  `android:windowBackground=@color/blue2`, `Theme.Settings2` sets `@mipmap/settings_bg`
  (`work\decoded\res\values\styles.xml:2404`, `:2414`).

### 6. User-visible strings (English default, `res\values\strings.xml`)

App-authored strings relevant to the image-adjustment UI:

| Line | Name | Value |
|---|---|---|
| 32 | `app_name` | `TCorrectionJM` |
| 31 | `angle_too_large` | `The angle is too large, please re-adjust the device placement` |
| 3 | `OK` | `OK` |
| 101 | `projection_back` | `Back` |
| 102 | `reset` | `reset` |
| 113 | `str_settings_title_projection` | `Projection Settings` |
| 114 | `tip_angle_center` | `When the center circle for roundness image best proportion.` |
| 115 | `tip_manuel_option` | icon+`Adjust` / `Reset` / `Back` template |
| 116 | `tip_option` | icon+`Select` / `Adjust` / `Reset` / `Back` template |
| 117 | `tips` | 短按“OK”切换四角，长按“OK”重置 (Chinese, untranslated, also Chinese in the `zh-*` and all other folders) |
| 108 | `sensor_calibration_fail` | `Please keep the projector level` |
| 109 | `sensor_calibration_success` | `Projector calibration successful!` |
| 111 | `storage_device_move` | `External device removed` |
| 112 | `str_main_activity_not_found` | `The app could not be found!` |
| 44 | `iv_description` | `image description` (contentDescription for the arrow/circle images) |
| 83-86 | `left_bottom_x/y`, `left_top_x/y` | corner labels (values are the uppercase names themselves) |
| 103-106 | `right_bottom_x/y`, `right_top_x/y` | corner labels (uppercase names) |

Projection-mode list strings, `work\decoded\res\values\arrays.xml`:

* `mounting_mode_values` (lines 3-9): `Auto`, `Front-Desktop`, `Rear-Desktop`, `Front-Ceiling`,
  `Rear-Ceiling`.
* `projection_array` (lines 10-17): `Projection Mode`, `Zoom in/out`, `Auto Trapezoid`,
  `Fast Keystone Correction`, `Corner Correction`, `Projection Horizontal calibration`.

Both arrays plus `str_settings_title_projection` are public resources
(`work\decoded\res\values\public.xml:80-81`, `:3405`).

Strings consumed by layouts (so they are visible without code): `tip_angle_center`,
`iv_description` (`work\decoded\res\layout\activity_angle.xml:4`, `:8`, `:12`, `:18-22`),
`str_settings_title_projection` (`work\decoded\res\layout\layout_recyclerview_base.xml:4`),
`left_top_x/y`, `right_top_x/y`, `tips`, `left_bottom_x/y`, `right_bottom_x/y`
(`work\decoded\res\layout\activity_Trapezoid_main.xml:6-7`, `:10-11`, `:15`, `:22-23`, `:26-27`).
The tip TextViews in the zoom/manual screens start empty and are filled from code via
`R.string.tip_manuel_option` (`work\decoded\res\layout\activity_zoomscreen.xml:11`,
`work\decoded\res\layout\activity_manuel_correction.xml:11`,
`work\jadx-src\sources\com\softwinner\tcorrection\projection\ZoomActivity.java:42`,
`...\ManuelCorrectionActivity.java:57`).

### 7. Layouts of the image-adjustment screens

App-authored layouts present in `work\decoded\res\layout\` (the rest of the folder is appcompat /
material / leanback):

* `layout_recyclerview_base.xml` — shell of `ProjectionSettingActivity` (title + `RecyclerView`),
  `work\decoded\res\layout\layout_recyclerview_base.xml:4-5`.
* `common_item_list.xml` — one row of the settings list, inflated by the adapter
  (`work\jadx-src\...\adapter\RecyclerviewBaseAdapter.java:77`).
* `activity_zoomscreen.xml` (`work\decoded\res\layout\activity_zoomscreen.xml:1-12`).
* `activity_manuel_correction.xml` (`work\decoded\res\layout\activity_manuel_correction.xml:1-12`).
* `activity_angle.xml` (`work\decoded\res\layout\activity_angle.xml:1-23`).
* `activity_Trapezoid_main.xml` (corner-correction screen with the `left/right_*` labels and `tips`).
* `content_main.xml` — hosts `com.softwinner.tcorrection.view.RemoteControllerView`
  (`work\decoded\res\layout\content_main.xml:4`).
* `custom_dialog.xml` — one button with the hard-coded text `" Ok "`
  (`work\decoded\res\layout\custom_dialog.xml:4`).
* `floatview.xml` (service overlay) and `main_layout_float_full_screen_touch_disable.xml`
  (focus animation overlay), `work\decoded\res\layout\floatview.xml:4`,
  `work\decoded\res\layout\main_layout_float_full_screen_touch_disable.xml:4-5`.
* Two layout files reference app classes by fully-qualified name:
  `com.softwinner.tcorrection.projection.view.NoSpaceTextView`
  (`work\decoded\res\layout\activity_angle.xml:9`, `:13`) and
  `com.softwinner.tcorrection.view.RemoteControllerView`
  (`work\decoded\res\layout\content_main.xml:4`).

### 8. Graphics named in the repo note

* `autokeystone_*` bitmaps exist only in the density-independent `res\drawable\` folder:
  `autokeystone_6.png`, `autokeystone_negative.png`, `autokeystone_negative2.png` through
  `_negative6.png`, `autokeystone_negative8.png`, `autokeystone_negative5_bak.png`,
  `autokeystone_white.png` (directory listing), all registered as public drawables with pinned ids
  (`work\decoded\res\values\public.xml:2359-2368`).
* They have **no reference** in any app layout (`grep autokeystone over work\decoded\res\layout`
  returns nothing) and none in the app code except the generated constants
  (`work\jadx-src\sources\com\softwinner\tcorrection\R.java:2384-2393`). Inside the APK they are only
  shipped + published.
* Focus graphics: `res\drawable\focus_jm.png` (`work\decoded\res\values\public.xml:2393`),
  `res\drawable\focusing_compass_jm.png` (`work\decoded\res\values\public.xml:2399`,
  referenced as `android:src` by
  `work\decoded\res\layout\main_layout_float_full_screen_touch_disable.xml:5`), plus
  `focus_compass.png`, `focus_compass_bg.png`, `focusing_compass.png`, `focusing_compass_bg.png`
  (directory listing; `focusing_compass_bg` is the overlay background,
  `...main_layout_float_full_screen_touch_disable.xml:4`).
* Other app-specific graphics: `res\mipmap-hdpi\zoom_center_bg.png`, `bg_centere.png`,
  `bg_angle.png`, `arrow_keys_{up,down,left,right,normal}.png`, `ic_adjust/ic_back/ic_menu/ic_select.png`,
  `jiantou.png`, `green_arrow_up.png`, `settings_bg.png`, `settings_switch_{on,off}.png`;
  `res\drawable\keystone_auto_4dkeystone.png` (`public.xml:2407`), `cus_background.png`
  (`public.xml:2379`, used as `windowBackground` of a style at
  `work\decoded\res\values\styles.xml:1485`), `displaybackgroud{,_1,_2,4,_5}.png`, `icon.png`.

### 9. Locale folders present

* `work\decoded\res\` contains **100** `values-*` configuration folders (directory count),
  including density/size/night/watch qualifiers (`values-land`, `values-night`, `values-watch`,
  `values-sw600dp`, …) that come from the bundled libraries.
* The app ships its **own** translations in 32 of them — the folders that override
  `angle_too_large` (verified by grep on `name="angle_too_large"`, all at line 31 of each file):
  `values-ar`, `values-ar-rXB`, `values-de`, `values-en-rAU`, `values-en-rCA`, `values-en-rGB`,
  `values-en-rIN`, `values-en-rXA`, `values-es`, `values-es-rUS`, `values-fa`, `values-fr`,
  `values-fr-rCA`, `values-hi`, `values-in`, `values-it`, `values-ja`, `values-ko`, `values-ms`,
  `values-nl`, `values-pl`, `values-pt`, `values-pt-rBR`, `values-pt-rPT`, `values-ru`,
  `values-th`, `values-tr`, `values-uk`, `values-vi`, `values-zh-rCN`, `values-zh-rHK`,
  `values-zh-rTW`.
* `app_name` is overridden in 29 folders, i.e. 28 locales plus the default file
  (`work\decoded\res\values\strings.xml:32` and line 32 of each of `values-ar`, `values-ar-rXB`,
  `values-de`, `values-en-rAU`, `values-en-rCA`, `values-en-rGB`, `values-en-rIN`, `values-es`,
  `values-es-rUS`, `values-fa`, `values-fr`, `values-fr-rCA`, `values-hi`, `values-in`, `values-it`,
  `values-ja`, `values-ko`, `values-ms`, `values-nl`, `values-pl`, `values-pt`, `values-pt-rBR`,
  `values-pt-rPT`, `values-ru`, `values-th`, `values-tr`, `values-uk`, `values-vi`). The four
  localized folders that translate UI text but not the label are `values-en-rXA`, `values-zh-rCN`,
  `values-zh-rHK`, `values-zh-rTW`, which therefore inherit the default label `TCorrectionJM`.
* `values-ar-rXB` (pseudo-locale, RTL) holds the bidi-wrapped label
  `‏‮TCorrectionJM‬‏` (`work\decoded\res\values-ar-rXB\strings.xml:32`).

### 10. Where the NAME and the PACKAGE name appear (rebrand map)

| Location | Value | Source | Nature |
|---|---|---|---|
| Manifest package attribute | `com.softwinner.tcorrection` | `work\decoded\AndroidManifest.xml:2` | package id — must be unique per install |
| Component class names (9 declarations) | `com.softwinner.tcorrection.*` | `work\decoded\AndroidManifest.xml:22,27,28,29,30,31,32,33` | Java package of the classes, not the install id |
| Service process name | `com.softwinner.tcorrection.ProjectorService` | `work\decoded\AndroidManifest.xml:32` | global process name string |
| Provider authority | `androidx.lifecycle.extensions.lifecycle-process` | `work\decoded\AndroidManifest.xml:38` | global authority string (**not** derived from the package id) |
| App label | `@string/app_name` = `TCorrectionJM` | `work\decoded\AndroidManifest.xml:21`, `work\decoded\res\values\strings.xml:32` (+28 locale overrides) | display name |
| Java package of every class | `com.softwinner.tcorrection.*` | `work\jadx-src\sources\com\softwinner\tcorrection\R.java:1` and every sibling file | code namespace |
| Layout FQN view references | `com.softwinner.tcorrection.projection.view.NoSpaceTextView`, `com.softwinner.tcorrection.view.RemoteControllerView` | `work\decoded\res\layout\activity_angle.xml:9`, `\content_main.xml:4` | resource text that must match the class package |
| `R` class reference | `com.softwinner.tcorrection.R` | `work\jadx-src\...\BaseApplication.java:5`, `...\service\ProjectorService.java:27`, `...\util\Util.java:11`, other app classes | code namespace |
| Runtime self-reference | `getPackageName()` used for the AppOps mode and the window `packageName` | `work\jadx-src\sources\com\softwinner\tcorrection\focusanim\AbsFloatBase.java:42,44,49,120` | follows the install package id at runtime |

Not present: no custom action string carrying the package name anywhere in the manifest
(`work\decoded\AndroidManifest.xml:1-40`), and no `const-string` in the app's smali that contains the
package name — a targeted grep for `const-string.*tcorrection` over `work\decoded\smali` returns
**no matches**; the package string exists only as class descriptors and as manifest attributes.
Other packages referenced by the copy (not part of the app identity) are
`com.softwinner.TvdFileManager/.DeviceNotifyActivity`
(`work\jadx-src\...\service\ProjectorService.java:95`), `com.tigerleap.tigeres`
(`...\ProjectorService.java:82`) and the OEM media apps in the same comparison
(`...\ProjectorService.java:94`).

### 11. Packaging facts

* The APK carries a single `classes.dex`, `resources.arsc`, and `res/`/`smali` trees only; there is
  no `lib/` and no `assets/` entry (`work\decoded\original\META-INF\MANIFEST.MF`, entries for
  `classes.dex` and `resources.arsc` only; `work\decoded\` root listing = `original`, `res`,
  `smali`, `AndroidManifest.xml`, `apktool.yml`), consistent with
  `android:extractNativeLibs="false"` and no native code.
* Bundled vendor/library code inside the APK: `com.softwinner.tcorrection.**` (app),
  `com.softwinner.TvSystemCtrl` and `com.softwinner.tv.**`
  (`work\decoded\smali\com\softwinner\TvSystemCtrl.smali`,
  `work\decoded\smali\com\softwinner\tv\AwTvDisplayManager.smali`,
  `...\com\softwinner\tv\client\AwTvServerManagerProxy.smali`), `vendor.aw.homlet.tvsystem.tvserver.V1_0`
  (`work\decoded\smali\vendor\aw\homlet\tvsystem\tvserver\V1_0`), `com.blankj.utilcode`,
  `com.google.android.material`, `android.support.*`, `androidx.*` (smali top-level package
  listing).

## Inferences

Everything in this section is a reasoned conclusion, not a directly read value.

1. **Privilege level of the permissions.** `WRITE_SECURE_SETTINGS` (line 11), `MANAGE_APP_OPS_MODES`
   (line 9), `WRITE_MEDIA_STORAGE`/`READ_MEDIA_STORAGE` (lines 13-14) are `signature|privileged`
   platform permissions; `BLUETOOTH_CONNECT` (line 5), `READ/WRITE_EXTERNAL_STORAGE` (15-16) and
   `BLUETOOTH`/`BLUETOOTH_ADMIN` (6-7) are runtime/normal permissions; `FOREGROUND_SERVICE` (12) and
   `RECEIVE_BOOT_COMPLETED` (10, 20) are normal. Because the app is platform-signed and runs in
   `android.uid.system` (`work\decoded\AndroidManifest.xml:2`; `TCorrectionJM.md:9`), the
   privileged ones are granted without user interaction. These levels come from the platform
   definition, not from the APK text.
2. **`ACTION_MEDIA_MOUNTED` / `ACTION_MEDIA_REMOVED` / `ACTION_MEDIA_UNMOUNTED` as permissions
   (lines 17-19) are unknown to the package manager** and therefore grant nothing; the service does
   not need them because it registers those actions dynamically at runtime
   (`...\service\ProjectorService.java:137-141`). They appear to be a copy/paste artifact of a
   hand-written manifest.
3. **The duplicated `RECEIVE_BOOT_COMPLETED` (lines 10 and 20)** is harmless duplication; the
   package manager de-duplicates requested permissions.
4. **`android:persistent="true"` (line 21) only has an effect for a privileged/system app.** For a
   non-system install the system ignores persistence, so the persistent-process behaviour depends on
   the clone being a system app, not only on the attribute.
5. **`BootBroadcastReceiver.onReceive` is a no-op.** The smali body loads the intent action,
   compares it with `"android.intent.action.BOOT_COMPLETED"` and returns without using the result
   (`work\decoded\smali\com\softwinner\tcorrection\receiver\BootBroadcastReceiver.smali:18-30`,
   matching `work\jadx-src\sources\com\softwinner\tcorrection\receiver\BootBroadcastReceiver.java:11`).
   So today the boot re-application of settings is triggered by the persistent application process
   (`BaseApplication.onCreate` → `ProjectorService`,
   `...\BaseApplication.java:12-15`), not by the receiver.
6. **The provider authority is a fixed library constant, not `applicationId`-derived.** The value
   `androidx.lifecycle.extensions.lifecycle-process` (`work\decoded\AndroidManifest.xml:38`) is the
   literal authority declared by the older `lifecycle-extensions` artifact; therefore it stays
   identical in a clone unless edited by hand.
7. **`usesNonSdkApi="true"` (line 21)** is the reason the app can call the hidden/`SystemProperties`
   and vendor TV-manager APIs it uses (`...\service\ProjectorService.java:18`, `:127-129`).
8. **`autokeystone_*` drawables are public resources with no in-app user**, so they are most likely
   consumed by another OEM component on the device (or are legacy leftovers kept for ABI stability of
   the resource table); their `public.xml` ids must not be renumbered.
9. **`RecyclerviewBaseActivity` is the abstract base of `ProjectionSettingActivity`** (declared
   exported=false at line 28 of the manifest, abstract per
   `...\projection\RecyclerviewBaseActivity.java:18`); it cannot be launched on its own.
10. **The app is expected to be started by explicit component name by another system app**, since
    `ProjectionSettingActivity` is the only `MAIN` activity and there is no `LAUNCHER` category
    (Observation §4) and the user-facing entry is elsewhere (likely the OEM Settings app).
11. **The `tips` string (line 117) is Chinese in every locale**, including the default English file
    and the pseudo-locales; it is therefore shown untranslated on the corner-correction screen
    (`work\decoded\res\layout\activity_Trapezoid_main.xml:15`) on every device.
12. **Two apps cannot coexist while both declare the same authority** (line 38): installing a clone
    that keeps the literal authority while the original is present would fail with a conflicting
    provider (platform rule).
13. **Two apps cannot both use `android.uid.system` unless signed with the same platform
    certificate** (platform rule); hence any clone of this app must be platform-signed, or must drop
    `sharedUserId` and accept the loss of the privileged behaviours.

## Unknowns

1. Which external component starts `ProjectionSettingActivity`. The APK declares no `LAUNCHER`
   category (`work\decoded\AndroidManifest.xml:22-26`), so the caller lives outside this APK; the
   repo note does not name it (`TCorrectionJM.md:16`). Possibly documented in `apps.md`/`clean.md`
   (not in this worker's inputs).
2. Whether the APK's binary manifest really stores `versionCode`/`versionName`, or they were only in
   `resources.arsc`/the AOSP build metadata: the decoded XML omits them
   (`work\decoded\AndroidManifest.xml:1-40`) while `apktool.yml:10-11` and REA report 30 / 11.
   No re-decode is allowed, so the placement is unverified.
3. Why the shipped label is `TCorrectionJM` while the note says *TCorrection*
   (`work\decoded\res\values\strings.xml:32` vs `TCorrectionJM.md:7`); which one the device actually
   shows in Settings (the note's observation was probably taken before/independently of the
   resource) is unresolved here.
4. Whether any other APK on the device consumes this app's public resources by ID (the
   `autokeystone_*` / `keystone_auto_4dkeystone` / `focus_jm` public ids) — cannot be checked without
   the device or the other APKs (out of scope: no adb, no network).
5. Whether the two `supportsRtl`/`ar-rXB` variants are actually exercised on the device, and whether
   `values-en-rXA` (pseudo-localization) is part of the shipped product or a leftover framework
   resource.
6. The values/naming behind the `JM` tag (the repo note itself calls it an OEM build tag of unknown
   meaning, `TCorrectionJM.md:12`).
7. Whether the original AndroidManifest in the APK declares `android:exported` on the receiver
   explicitly (the decoded file omits it, `work\decoded\AndroidManifest.xml:33`); the effective value
   on targetSdk 30 with an intent-filter is `true`, but the literal absence is what the decoded tree
   shows.

## Change candidates

Concrete and minimal, ordered by necessity. Each item is scoped to this worker's areas (manifest,
resources, packaging); behaviour changes belong to the code workers.

### Rebrand (minimum set to make a distinct, installable clone)

1. **Assign a new package id**: change `package` at `work\decoded\AndroidManifest.xml:2` and the
   `resourcesInfo.packageId`/resource table rebuild handled by the build tool
   (`work\decoded\apktool.yml:13`). Keep the Java class packages (`com.softwinner.tcorrection.*`,
   lines 22-38) unchanged to avoid touching 100+ files, or rename them and then also fix
   `work\decoded\res\layout\activity_angle.xml:9,13` and
   `work\decoded\res\layout\content_main.xml:4`.
2. **Change the label value**: `work\decoded\res\values\strings.xml:32` plus the 28 locale overrides
   listed in Observation §9 (all at line 32 of their files). Do **not** rename the resource
   `app_name` (it is public, `work\decoded\res\values\public.xml:3324`).
3. **Change the process name**: `android:process="com.softwinner.tcorrection.ProjectorService"`
   (`work\decoded\AndroidManifest.xml:32`) must not stay byte-identical to the original app's process
   name, otherwise the two installs share a process name string; use a clone-specific name (e.g.
   derived from the new package id).
4. **Change the provider authority**: `android:authorities="androidx.lifecycle.extensions.lifecycle-process"`
   (`work\decoded\AndroidManifest.xml:38`) is a fixed literal; give the clone its own authority
   (e.g. `<new.package>.lifecycle-process`) or leave it out if the lifecycle initializer is not
   needed.
5. **New signing identity / privilege decision**: either keep
   `android:sharedUserId="android.uid.system"` (`work\decoded\AndroidManifest.xml:2`) and sign with
   the platform certificate, or drop the `sharedUserId` and the signature|privileged permissions
   (Inference 1) and accept that the app is no longer a system app.
6. **Rename the OEM-tagged graphics only if the branding must change**: `focus_jm.png`,
   `focusing_compass_jm.png` (used by
   `work\decoded\res\layout\main_layout_float_full_screen_touch_disable.xml:4-5`) and the
   `autokeystone_*` set (unused inside the APK, Observation §8). Renaming them requires keeping the
   `public.xml` ids consistent (`work\decoded\res\values\public.xml:2359-2368`, `:2393`, `:2399`).
7. **Leave the icon alone unless a new identity is required**: `android:icon="@mipmap/ic_launcher"`
   (`work\decoded\AndroidManifest.xml:21`) resolves to the five density folders (Observation §5);
   swapping them is a pure resource replacement with no code impact.

### Coexistence (what to disable in the clone so both can run)

8. **Boot receiver**: `BootBroadcastReceiver` (`work\decoded\AndroidManifest.xml:33-37`) is a no-op
   today (Inference 5), so the safe default is to remove the whole `<receiver>` block in the clone —
   zero behaviour loss, and one fewer max-priority `BOOT_COMPLETED` receiver competing with the
   original.
9. **Persistent application**: `android:persistent="true"` (`work\decoded\AndroidManifest.xml:21`)
   plus `BaseApplication.onCreate` starting `ProjectorService`
   (`work\jadx-src\...\BaseApplication.java:12-15`) is what makes the original re-apply the saved
   geometry after every boot. If both apps run, two processes would hold the accelerometer
   (`...\service\ProjectorService.java:126`), write the same `persist.keystone.*` /
   `persist.sys.auto.trapezoid` properties and drive the same `/sys/devices/platform/motor0/motor_ctrl`
   device (`work\decoded\smali\com\softwinner\tcorrection\motoctrl\MotorCtrl.smali:456`), i.e. they
   would fight over shared device state: the `persist.*` property namespace and the motor device
   are global to the whole device, not per-package. Safe default for a clone that is not meant to
   replace the original: **drop `android:persistent`, do not start the service at application
   startup, and keep the service component disabled** until the user explicitly opens the
   adjustment UI.
10. **Exported service**: `ProjectorService` has `android:exported="true"`
    (`work\decoded\AndroidManifest.xml:32`) and binds a `Messenger`
    (`...\service\ProjectorService.java:151-154`). In a clone that coexists, set
    `android:exported="false"` so only the clone's own code can bind/start it.
11. **Exported activities**: `ManuelCorrectionActivity`, `AngleActivity`, `ZoomActivity`,
    `TCorrectionActivity` and `ProjectionSettingActivity` are all `exported="true"`
    (`work\decoded\AndroidManifest.xml:22,27,29,30,31`). If the original app should stay the only
    entry point, set them to `exported="false"` in the clone.
12. **Two apps that both write the same properties**: the shared device state in item 9 also means
    that nothing in the manifest can isolate the clone — the isolation must be behavioural (do not
    write `persist.*` / do not move the motor while the original is installed). Manifest-level
    action: if the clone must be inert by default, remove the `SYSTEM_ALERT_WINDOW` overlay path
    (`work\decoded\AndroidManifest.xml:8` permission plus the float window in
    `...\service\ProjectorService.java:156-171`) so no clone overlay is drawn over the projector
    output.

### Do not touch

13. Keep `public.xml` ids stable (Observation §7-8): renumbering public resources would break any
    external consumer of the `autokeystone_*` / `keystone_auto_4dkeystone` / `focus_jm` ids
    (`work\decoded\res\values\public.xml:2359-2368`, `:2393`, `:2399`, `:2407`).
14. Keep the target/min SDK at 30 (`work\decoded\apktool.yml:7-8`) unless the whole app is retargeted;
    the manual manifest edits above do not require a change.
