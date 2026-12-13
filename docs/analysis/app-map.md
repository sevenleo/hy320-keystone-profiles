# TCorrectionJM — consolidated static map

Aggregation of the four subsystem dossiers produced by the static-analysis wave.
Static analysis only: the APK and its decoded trees were inspected, no device was
used, and no code was executed.

- Target: `TCorrectionJM.apk` (4,401,241 bytes, md5 `382355ae2ed10de73204cf11a2d4a52c`)
- Decoded trees: `work\decoded` (apktool: manifest + smali + resources) and `work\jadx-src` (jadx Java decompilation, `jadx -d work\jadx-src original-apk\TCorrectionJM.apk`); the dossiers cite both by path and line
- Dossiers: [01 manifest/resources](01-manifest-resources.md) ·
  [02 keystone](02-keystone.md) · [03 zoom/focus/motor](03-zoom-focus-motor.md) ·
  [04 service/call-sites](04-service-lifecycle.md)

## Identity (observed)

| Item | Value | Source |
|---|---|---|
| Manifest package | `com.softwinner.tcorrection` | `work\decoded\AndroidManifest.xml:2` |
| Label (`app_name`) | **`TCorrectionJM`**  | `res\values\strings.xml:32` |
| versionName / versionCode | `11` / `30` (not in the decoded manifest; in `apktool.yml:7-11`) | `apktool.yml` |
| `sharedUserId` | `android.uid.system` | `AndroidManifest.xml:2` |
| Application flags | `android:persistent="true"`, `android:usesNonSdkApi="true"` | `AndroidManifest.xml:21` |
| Process name | `com.softwinner.tcorrection.ProjectorService` (own process) | `AndroidManifest.xml:32` |
| SDK | min/target/compile 30 | `apktool.yml:7-8`, `AndroidManifest.xml:2` |

## Component inventory (observed)

- **Activities (6)**: `ProjectionSettingActivity` (only `MAIN` entry), `TCorrectionActivity`,
  `AngleActivity`, `ManuelCorrectionActivity`, `ZoomActivity`, `RecyclerviewBaseActivity`
  (not exported). Five are `exported="true"`. **There is no `LAUNCHER` category anywhere**, so the
  app has no home-screen/app-drawer entry — it is started by explicit component name.
- **Service (1)**: `ProjectorService` — own process, `exported="true"`, `Messenger`-based.
- **Receiver (1)**: `BootBroadcastReceiver`, `BOOT_COMPLETED`, priority `2147483647` — **no-op**
  (`receiver\BootBroadcastReceiver.smali:18-30`).
- **Provider (1)**: non-exported, fixed literal authority
  `androidx.lifecycle.extensions.lifecycle-process` (`AndroidManifest.xml:38`).
- **Permissions (16)**: includes `WRITE_SECURE_SETTINGS`, `MANAGE_APP_OPS_MODES`,
  `WRITE/READ_MEDIA_STORAGE` (signature|privileged — inference), 3 unused Bluetooth permissions,
  `FOREGROUND_SERVICE` (never used), a duplicated `RECEIVE_BOOT_COMPLETED`, and three
  media-mount action strings misused as permissions.
- **Native code**: none (`work\decoded\lib` does not exist). Motor control is plain
  `RandomAccessFile` sysfs I/O.

## Privileged surface (what needs system identity)

| Surface | Where | Notes |
|---|---|---|
| System properties | 71 `SystemProperties;->set` call sites: `SetTrapezoid` 43, `ProjectorService` 15, `TCorrectionActivity` 8, `ProjectionSettingActivity` 4, `MotorCtrl$MotorProcess` 1 | namespace: `persist.keystone.*.degree`, `persist.keystone.zoom.percent`, `persist.keystone.rotation.degree`, `persist.display.keystone_*`, `persist.sys.auto.trapezoid`, `persist.cus.keystone.*`, `persist.cus.motor.current.step`, `persist.sensor.angle.*`, `persist.keystone.ro.correct` |
| Motor sysfs | `/sys/devices/platform/motor0/motor_ctrl`, `motor_step`, `motor_limiter*` | `MotorCtrl.smali:456` region; 40 ms polling thread |
| Display pipeline | `SurfaceFlinger` `transact(1050)` | wrapped in `catch (Exception)`: best-effort only |
| OEM storage | `/oem/**`, `/Reserve0/**`, `h713_config.txt`, `/vendor/etc/firmware/fw_ksv.bin` | vendor update/HDCP paths — highest risk |
| Overlay | `SYSTEM_ALERT_WINDOW` + self-granted `AppOps` mode 24 | self-grant needs system uid |
| Surface control | `android.permission.SURFACE_FLINGER`-class usage | inference from `usesNonSdkApi` |

## Behaviour flow (observed)

1. `BaseApplication.onCreate` starts `ProjectorService` in its own process (boot re-apply path);
   `BootBroadcastReceiver` is inert and contributes nothing.
2. Keystone: adjustment screens (`activity_angle`, `activity_manuel_correction`,
   `activity_Trapezoid_main`, `activity_zoomscreen`) → `SetTrapezoid` geometry math →
   `persist.*` mirror + `SurfaceFlinger.transact(1050)`.
3. Zoom is a **digital scale** (`zoom * 0.01`) pushed to SurfaceFlinger, not an optical/motor zoom.
4. "Focus" maps only to the motor movement overlay; several `focus_jm*` assets are shipped but
   unreferenced, and `autokeystone_*` PNGs are public resources with no in-app reference.
5. Auto-keystone (`persist.sys.auto.trapezoid`) is driven by an accelerometer mean computed in
   `ProjectorService`.

## Defects found (each cited in its dossier)

| # | Defect | Pointer | Dossier |
|---|---|---|---|
| D1 | `persist.display.keystone_*` written as float string but read with `getInt` → values fall back to 0 | `SetTrapezoid.java:195-202` vs `TCorrectionActivity.java:443-452`, `:271-278` | 02 |
| D2 | `Math.abs` at persistence points drops the correction sign | `SetTrapezoid.smali:1266-1431`, `TCorrectionActivity.smali:622-727` | 02 |
| D3 | Conflicting sign/clamp conventions between the two editors (`0…210` vs `-200…0`) | `AngleActivity.java:25-26` vs `TCorrectionActivity.java:326-390` | 02 |
| D4 | Accelerometer mean divides by `mAcctmpoffset.length` while summing `mAccBuf.length` samples | `ProjectorService.java:312-327` | 02 |
| D5 | `Util.Read` blindly drops the last byte instead of trimming, mis-parsing sysfs nodes without newline | `Util.java:90-105` | 03 |
| D6 | `MotorCtrl.SetMotorStatus` ignores write failure → thread keeps spinning when the sysfs node is missing; `exitThread` never stops the loop | `MotorCtrl.java:163-175`, `:181-183` | 03 |
| D7 | `MotorPosCount` never assigned → auto-return always writes `"1,0"` | `MotorCtrl.java` (`MotorProcess.run`) | 03 |
| D8 | `persist.keystone.rotation.degree` unreachable: no caller of `setKeyStoneParame(9)` | `SetTrapezoid.java:282` | 02, 04 |
| D9 | Auto-keystone zeroes the eight manual corners with no backup | `SetTrapezoid.java:291-298` | 02 |
| D10 | SurfaceFlinger state writes are inside the `mSurfaceFlinger != null` branch → mirror can diverge from what is applied | `SetTrapezoid.java:182-204` | 02 |
| D11 | X-axis auto thresholds hardcoded while Y is property-driven | `ProjectorService.java:246-247` vs `:253-254` | 02 |

## Coexistence constraints (why a side-by-side clone needs care)

1. **Install conflict**: the provider authority `androidx.lifecycle.extensions.lifecycle-process` is
   a fixed literal — the second install of the same authority fails. The clone needs its own
   authority.
2. **Process-name collision**: `android:process` uses the original package string.
3. **Global shared state**: `persist.*` properties and the `motor0` device are device-global, not
   per-package. Two apps that auto-apply at boot would race over them, plus the accelerometer.
   A coexisting clone must not auto-apply until the user opens it.
4. **No launcher entry** in the original: a clone that keeps the manifest as-is would install with
   no way to open it from the UI.
5. `sharedUserId=android.uid.system` cannot be kept by a differently signed, non-platform app.

## Candidate changes (decision menu)

**A. Rebrand + coexistence** (minimum to install side by side)
a new package and label; own provider authority; own process name;
**add a `LAUNCHER` entry**; drop `sharedUserId` and signature/privileged permissions; remove the
inert boot receiver and `persistent=true`; do not start the service at boot; set the five activities
and the service to non-exported.

**B. Privileged write with su fallback** (needed to work outside the system uid)
One abstraction for the three families — direct write → `su`-assisted (`setprop` / `echo > sysfs`) →
logged user-visible failure. Covers the 71 property writes, the `motor0` sysfs writes and the
SurfaceFlinger call.

**C. Bug fixes** (from the defect table)
D1, D2, D3, D4, D5, D6, D7, D8, D9, D10, D11.

**D. Feature increments**
Configurable keystone step (now `uiValue * 3`) and zoom step (now `1`); single-source clamp/default
limits; re-apply stored geometry when the UI opens (replacing boot auto-apply); zoom/focus presets
via keys; expose rotation as a UI control; overlay without AppOps self-grant.

**E. Remove OEM vendor paths** (risk reduction)
`/oem/**`, `/Reserve0/**`, `h713_config.txt` merge, `com.softwinner.update` launch, `UpdateHdcpkey`
(`fw_ksv.bin`), `persist.sys.virtual.*` / timezone / locale overrides, `TvdFileManager` launches.

## Unknowns (static limits)

- Whether the ROM is signed with AOSP test keys (would allow keeping `android.uid.system`) —
  **cannot be determined without the device**, and the device is out of scope.
- Whether `SurfaceFlinger` transact 1050 requires system uid.
- Whether the geometry survives reboot by other firmware components (the APK does not re-apply it).
- Runtime behaviour of remote-control key handling on the actual hardware.
- Two jadx decompilation errors (986 units, 2 failed) — the smali tree is the fallback of record.
