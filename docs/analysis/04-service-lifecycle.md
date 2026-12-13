# Service lifecycle, boot behavior and privileged call-sites

Worker: w4. Static analysis only — no device, no network, no build, no re-decode.
Target: `TCorrectionJM.apk` (read-only). Rebrand impact = a clone rebuilt under a new package id, delivered as an ordinary (non-system) APK.

## Scope

In scope (read from the pre-decoded trees only):

1. `ProjectorService` — declared components, process placement, `onCreate` / `onStartCommand` / `onBind` / `onDestroy`, startup work, what is re-applied after boot, how persisted values are read back, dependency on system-app / shared-uid status.
2. `BootBroadcastReceiver` — intent filter, ordering versus the service, whether it starts a service or an activity.
3. Consolidated privileged / system touch-point index with `file:line` for every `SystemProperties` call, every direct `/sys` and system-partition file access, every hidden API or reflective call, and every uid / permission / signature assumption.
4. Rebrand hazards — every literal occurrence of the original package id and every OEM-owned action / component / authority string, with a change / keep / ambiguous verdict.
5. Failure assessment and minimal adaptation for a clone that is not a system app.

Out of scope (other workers): UI layout and string resources (except where they carry the package id), decompiler quality, runtime behaviour, device state.

## Evidence

Read-only inputs used (paths relative to the project root):

| Input | Purpose |
|---|---|
| `work/decoded/AndroidManifest.xml` | components, process names, permissions, package id |
| `work/decoded/smali/com/softwinner/**` | authoritative instruction-level behaviour and line numbers |
| `work/jadx-src/sources/com/softwinner/**` | readable logic, cross-checked against smali |
| `work/decoded/res/**` | package-id literals in layout XML, app strings |
| `work/decoded/apktool.yml` | version / sdk metadata |
| `TCorrectionJM.md` | supplied context (package, version, system-app claim, property families) |
| REA `tools.rea.inspect_android_package` | one confirmation call, succeeded (see below) |

MEASURED (probably == maybe): every `file:line` below was read from the decoded tree. Unless stated otherwise, `...smali:NNN` and the corresponding `.java:MMM` are the same instruction; when only one is cited, the other was not needed.

REA confirmation (1 call, succeeded, `confidence=derived`, `authority=shipped-artifact`, evidence `ev_11fa5e88…b09863`): `package_name=com.softwinner.tcorrection`, `version_name=11`, `version_code=30`, `min_sdk=30`, `target_sdk=30`, `class_count=687`, and the 16 declared permissions matching `work/decoded/AndroidManifest.xml:5-20`. REA reported `signature_verification: not_performed`; the manifest in `work/decoded` is the authoritative decoded form. No other REA tool was needed; no REA call failed.

## Observations

All observations are sourced. Numbering is stable for the Inferences / Change candidates sections.

### O1. Declared components and process placement

- O1.1 The manifest declares `package="com.softwinner.tcorrection"`, `android:sharedUserId="android.uid.system"`, `compileSdkVersion=30` — `work/decoded/AndroidManifest.xml:2`.
- O1.2 `android:persistent="true"` and `android:usesNonSdkApi="true"` are set on `<application>` — `work/decoded/AndroidManifest.xml:21`.
- O1.3 `ProjectorService` is declared `exported="true"` with **no** `intent-filter` and **no** `android:permission`, in a private process: `android:name="…service.ProjectorService" android:process="com.softwinner.tcorrection.ProjectorService"` — `work/decoded/AndroidManifest.xml:32`.
- O1.4 It is a **bound** service as well as started: `onBind` returns `Messenger.getBinder()` — `work/jadx-src/sources/com/softwinner/tcorrection/service/ProjectorService.java:151-153`, smali `work/decoded/smali/com/softwinner/tcorrection/service/ProjectorService.smali:3228-3247`.
- O1.5 Five activities are `exported="true"` without any permission: `ProjectionSettingActivity` (also the only `MAIN` entry, no `LAUNCHER` category), `ManuelCorrectionActivity`, `AngleActivity`, `ZoomActivity`, `TCorrectionActivity` — `work/decoded/AndroidManifest.xml:22-31`.
- O1.6 A provider with the unprefixed authority `androidx.lifecycle.extensions.lifecycle-process` is declared `exported="false"`, `multiprocess="true"` — `work/decoded/AndroidManifest.xml:38`.
- O1.7 No `android:directBootAware` attribute exists anywhere in the manifest — `work/decoded/AndroidManifest.xml:1-40`.

### O2. Lifecycle: startup, re-apply, read-back

- O2.1 `BaseApplication.onCreate()` start-services the component explicitly with `Intent("android.intent.action.RUN")`, `setClass(…, ProjectorService.class)`, flags `0x10000000` (FLAG_ACTIVITY_NEW_TASK) — `work/jadx-src/sources/com/softwinner/tcorrection/BaseApplication.java:10-16`; smali `work/decoded/smali/com/softwinner/tcorrection/BaseApplication.smali:27,36,40,50`.
- O2.2 `ProjectorService.onCreate()` does, in order: register accelerometer listener (`getDefaultSensor(1)`, rate `1`) — `…service/ProjectorService.java:124-126`, smali `…ProjectorService.smali:3273-3291`; cache `AwTvSystemManager` / `AwTvDisplayManager` / `TvSystemCtrl` / `ActivityManager` — java `:127-131`, smali `:3296-3327`; construct `MotorCtrl` — java `:131`, smali `:3330-3336`; `initTrapezoidParame()` — java `:132`, smali `:3339`; `initProjectorView()` — java `:133`, smali `:3342`; `UpdateHdcpkey("/vendor/etc/firmware/fw_ksv.bin")` — java `:134`, smali `:3344-3347`; register the media/storage receiver for `MEDIA_MOUNTED/_CHECKING/_EJECT/_UNMOUNTED/_REMOVED` with data scheme `file` — java `:135-142`, smali `:3350-3389`.
- O2.3 `onStartCommand` is a pure pass-through to `super` — java `:146-148`, smali `:3450-3459` (`invoke-super` then `return`).
- O2.4 `onDestroy` nulls `mContext` and `mMessenger`, calls `mMotorCtrl.exitThread()`, unregisters the sensor listener and the storage receiver — java `:174-181`, smali `:3394-3420`.
- O2.5 `initTrapezoidParame()` reads back persisted values: `persist.sensor.angle.threshold` (default 3) and `persist.sensor.angle.stablenum` (default 4) — java `:253-254`, smali `:2459,2471`; three vendor-service env values `acc_xangle_offset` / `acc_yangle_offset` / `acc_zangle_offset` via `mTvSystemManager.getEnv` — java `:258-260`, applied at java `:265-285`; then `Util.ReadStr("/sys/class/input/input3/name")` to pick the filter buffer size by sensor model (`stk83xx` → 100×3 else 50×3) — java `:287-295`, smali `:2647`.
- O2.6 `initProjectorView()` adds an always-on overlay: `WindowManager.LayoutParams.type = 2010` (0x7da, `TYPE_SYSTEM_ERROR`), `format = 1`, `flags = 40` (0x28, FLAG_NOT_FOCUSABLE|FLAG_NOT_TOUCH_MODAL), `gravity = 0x800033`, `x = y = 20`, `width = height = WRAP_CONTENT`, root view `R.layout.floatview` (`0x7f0d0032`) with `TextView` `R.id.project` (`0x7f0a0191`) — java `:156-171`, smali `:2326-2411` (`0x7da` at `:2345`, flags `0x28` at `:2355`, `addView` at `:2408`).
- O2.7 `MotorCtrl`'s constructor reads `persist.sys.motor.liniter1`, `persist.sys.motor.liniter`, `persist.sys.motor.liniter.level`, `persist.cus.motor.mode` (`"DC"` → DC mode) and starts a priority-10 thread — java `:24-39`, smali `MotorCtrl.smali:89,98,107,116`; `ro.jm.board.name` is read per limiter check — java `:118`, smali `MotorCtrl.smali:164`.
- O2.8 The read-back into the UI happens only when the keystone activity is opened: `TCorrectionActivity.initData()` reads the eight `persist.display.keystone_*` properties into fields and **immediately** calls `writeParcelToFlinger()` — java `:250-280` (reads `:271-278`, call `:279`), smali `TCorrectionActivity.smali:474-537,547`.
- O2.9 The only write-back path to the display composer is `IBinder.transact(0x41a /* 1050 */)` on the `SurfaceFlinger` binder after `writeInterfaceToken("android.ui.ISurfaceComposer")`, passing 8 floats scaled by `0.001` — `SetTrapezoid.writeParcelToFlinger` java `:177-203` (token `:184`, transact `:193`), smali `SetTrapezoid.smali:1626-1800`; duplicate implementation `TCorrectionActivity.writeParcelToFlinger` java `:405-441` (`ServiceManager.getService` `:418`, transact `:432`), smali `:1827,1981`.
- O2.10 The service re-applies keystone automatically only while it runs and only when auto-trapezoid is enabled: `getAccelerometer()` calls `setAutoTrapezoid(1, accelAngle)` when `persist.sys.auto.trapezoid` is true, which calls `SetTrapezoid.setAutoKeyStone()` — java `:332-339`, `:459-521` (call `:514`), smali `:1550,3119,3199`; the force path `vendor.force.auto.trapezoid` resets the flag and calls `setforceAutoTrapezoid()` → `setAutoKeyStone()` — java `:333-335`, `:444-457` (call `:451`), smali `:1559-1571`.
- O2.11 `setAutoKeyStone()` zeroes the eight `persist.cus.keystone.*` corner properties, recomputes via `setzoomrotate`, then stores `persist.keystone.rotation.degree` / `horizontal.degree` / `vertical.degree` — `SetTrapezoid.java:290-314`.
- O2.12 Storage/media side effects of the service: the dynamic receiver reads `sys.powerctl` and `persist.sys.setup.wizard`, calls `Util.checkPackage(context, "com.tigerleap.tigeres")`, calls `mAM.getRunningTasks(1)` and inspects `topActivity.getClassName()`, may start `com.softwinner.TvdFileManager/.DeviceNotifyActivity`, and calls `UpdateConfig(storageVolume)` — `ProjectorService$1.smali:62,80,87,114,199-244`, java `:76-112`.
- O2.13 `UpdateConfig()` writes `vendor.jm.usb.path`; reads `h713_config.txt` from the volume; copies it to `/oem/h713_config.txt`; writes `vendor.jm.usb.upgrade = "1"`; copies `bootlogo.bmp` → `/Reserve0/advert.bmp`, `bootanimation.zip` → `/oem/media/bootanimation.zip`, `bootvideo.mp4` → `/oem/media/bootvideo.mp4`; sets `persist.sys.virtual.emmc`, `persist.sys.virtual.ddr`, `persist.sys.virtual.identity`, `persist.sys.virtual.version`, `persist.sys.timezone`, `persist.sys.locale`; reads `persist.sys.cus.firware` (default `h713_upgrade`) and, if `<name>.zip` exists, launches `com.softwinner.update/.ui.AbUpdate` with extras `status=force`, `update_path` — java `:551-627`, smali `:325,342,373,466,492,552,608,741,778,818,901,920,973-975`.
- O2.14 `UpdateHdcpkey()` reads `/vendor/etc/firmware/fw_ksv.bin` if present, compares the current key sum against the literal `"581b62"` and calls `AwTvSystemManager.setHDCP1xKey(bytes)` — java `:535-547`, smali `:1022-1135,3344`.
- O2.15 `Util.FileCopyExample` creates the destination directory, grants max permission (`setWritable/setReadable/setExecutable(true,false)`) and copies via `java.nio.file.Files.copy(…, REPLACE_EXISTING)` on API ≥ 26 — `Util.java:107-143` (`grantMaxPermission` `:139-143`).

### O3. Boot receiver

- O3.1 `BootBroadcastReceiver` is declared with a single action `android.intent.action.BOOT_COMPLETED` and `android:priority="2147483647"`; it is **not** exported-flagged and has no permission — `work/decoded/AndroidManifest.xml:33-37`.
- O3.2 Its whole body is `intent.getAction().equals("android.intent.action.BOOT_COMPLETED")` with the result discarded; it starts nothing and returns `void` — `BootBroadcastReceiver.java:10-12`, smali `BootBroadcastReceiver.smali:18-31` (`getAction` `:22`, `equals` `:28`, `return-void` `:30`).
- O3.3 The manifest declares `RECEIVE_BOOT_COMPLETED` twice — `work/decoded/AndroidManifest.xml:10,20`.

### O4. Privileged call-site index

Hidden-API / system touch points, with `file:line` (smali line first, `.java` line in parentheses when a Java source exists).

#### O4.a `SystemProperties` (all calls are to the hidden `android.os.SystemProperties`)

| # | Property | R/W | Location |
|---|---|---|---|
| 1 | `sys.powerctl` | R | `ProjectorService$1.smali:62` (`ProjectorService.java:81`) |
| 2 | `persist.sys.setup.wizard` | R | `ProjectorService$1.smali:87` (java `:83`) |
| 3 | `persist.sensor.angle.threshold` | R | `ProjectorService.smali:2459` (java `:253`) |
| 4 | `persist.sensor.angle.stablenum` | R | `ProjectorService.smali:2471` (java `:254`) |
| 5 | `persist.sys.filp.mode` | R | `ProjectorService.smali:241,1533` (java `:433,329`); `ProjectionSettingActivity.smali:145` (java `:77`) |
| 6 | `persist.sys.filp.mode` | W | `ProjectionSettingActivity.smali:616` (java `:110`) |
| 7 | `persist.sys.auto.trapezoid` | R | `ProjectorService.smali:1550` (java `:332`); `ProjectionSettingActivity.smali:100,294,457,572` (java `:38,60,123,132`) |
| 8 | `persist.sys.auto.trapezoid` | W | `ProjectionSettingActivity.smali:480` (java `:132`) |
| 9 | `vendor.force.auto.trapezoid` | R | `ProjectorService.smali:1559` (java `:333`); `ProjectionSettingActivity.smali:483` (java `:133`) |
| 10 | `vendor.force.auto.trapezoid` | W | `ProjectorService.smali:1571` (java `:334`); `ProjectionSettingActivity.smali:494` (java `:133`) |
| 11 | `vendor.jm.calibration.sensor` | R | `ProjectorService.smali:1596` (java `:355`) |
| 12 | `vendor.jm.calibration.sensor` | W | `ProjectorService.smali:1654,1704` (java `:361,374`); `ProjectionSettingActivity.smali:370` (java `:102`) |
| 13 | `vendor.sensor.angle.debug` | R | `ProjectorService.smali:1332,1876,1943` (java `:347,409,415`) |
| 14 | `vendor.jm.usb.path` | W | `ProjectorService.smali:327` (java `:552`) |
| 15 | `vendor.jm.usb.upgrade` | W | `ProjectorService.smali:471` (java `:566`) |
| 16 | `persist.sys.virtual.emmc` | R/W | `ProjectorService.smali:316,688` (java `:583,584`) |
| 17 | `persist.sys.virtual.ddr` | R/W | `ProjectorService.smali:314,731` (java `:591,592`) |
| 18 | `persist.sys.virtual.identity` | W | `ProjectorService.smali:741,746` (java `:598`) |
| 19 | `persist.sys.virtual.version` | R/W | `ProjectorService.smali:778,797` (java `:604,605`) |
| 20 | `persist.sys.timezone` | R/W | `ProjectorService.smali:818,837` (java `:608,609`) |
| 21 | `persist.sys.locale` | R/W | `ProjectorService.smali:901,917` (java `:614,615`) |
| 22 | `persist.sys.cus.firware` | R | `ProjectorService.smali:920,925` (java `:619`) |
| 23 | `persist.trapezoid.acc.current.xdegree` | R/W | `ProjectorService.smali:2805,3179,2941` (java `:460,449,501`) |
| 24 | `persist.trapezoid.acc.current.ydegree` | R/W | `ProjectorService.smali:2818,3192,3071` (java `:461,450,476`) |
| 25 | `persist.trapezoid.tof.current.zdegree` | R | `ProjectorService.smali:2831,3159` (java `:462,448`) |
| 26 | `persist.cus.keystone.{lbx,lby,ltx,lty,rbx,rby,rtx,rty}` | R | `SetTrapezoid.smali:147,137,127,117,107,97,87,77` (java `:28-35`, `getKeyStoneParame` `:214-228`) |
| 27 | `persist.cus.keystone.{lbx,lby,ltx,lty,rbx,rby,rtx,rty}` | W | `SetTrapezoid.smali:766-803,1002-1118` (java `:291-298`, `:245-266`) |
| 28 | `persist.keystone.zoom.percent` | R/W | `SetTrapezoid.smali:67,808,878,980` (java `:230,269,281,299,330`) |
| 29 | `persist.keystone.rotation.degree` | R/W | `SetTrapezoid.smali:55,815,946,978` (java `:232,272,311,331`) |
| 30 | `persist.keystone.horizontal.degree` | R/W | `SetTrapezoid.smali:45,820,955,976` (java `:234,275,312,332`) |
| 31 | `persist.keystone.vertical.degree` | R/W | `SetTrapezoid.smali:35,825,964,974` (java `:236,278,313,333`) |
| 32 | `persist.keystone.ro.correct` | R | `SetTrapezoid.smali:887` (java `:300`) |
| 33 | `ro.jm.model.name` | R | `SetTrapezoid.smali:1238,1452` (java `:117,151`) |
| 34 | `ro.jm.board.name` | R | `MotorCtrl.smali:164` (java `:118`) |
| 35 | `persist.display.keystone_{lbx,lby,ltx,lty,rbx,rby,rtx,rty}` | R | `TCorrectionActivity.smali:474-537` (java `:271-278`); `SetTrapezoid.smali:1805-1882` (java `:195-202`) |
| 36 | `persist.display.keystone_{lbx,lby,ltx,lty,rbx,rby,rtx,rty}` | W | `TCorrectionActivity.smali:630-735` (java `:444-451`); `SetTrapezoid.smali:1814-1891` (java `:195-202`) |
| 37 | `persist.sys.motor.liniter1` / `.liniter` / `.liniter.level` | R | `MotorCtrl.smali:89,98,107` (java `:29-31`) |
| 38 | `persist.cus.motor.mode` | R | `MotorCtrl.smali:116` (java `:32`) |
| 39 | `persist.cus.motor.current.step` | W | `MotorCtrl$MotorProcess.smali:404` (java `:104`) |

#### O4.b Direct file access under `/sys` and system partitions

| # | Path | R/W | Location |
|---|---|---|---|
| 40 | `/sys/devices/platform/motor0/motor_ctrl` | W | `MotorCtrl.smali:456` (java `:167`, DC mode); `MotorCtrl$MotorProcess.smali:75` (java `:51,62,68,82,90,98`) |
| 41 | `/sys/devices/platform/motor0/motor_ctrl` | R | `MotorCtrl$MotorProcess.smali` (java `:72`) |
| 42 | `/sys/devices/platform/motor0/motor_step` | R/W | `MotorCtrl$MotorProcess.smali:67` (java `:85,86,104`) |
| 43 | `/sys/devices/platform/motor_limiter/motor_limiter` | R | `MotorCtrl.smali:177` (java `:119`) |
| 44 | `/sys/devices/platform/motor_limiter/motor_limiter1` | R | `MotorCtrl.smali:261` (java `:146,148`) |
| 45 | `/sys/class/input/input3/name` | R | `ProjectorService.smali:2647` (java `:287`) |
| 46 | `/vendor/etc/firmware/fw_ksv.bin` | R | `ProjectorService.smali:3344` (java `:134,536`) |
| 47 | `/oem/h713_config.txt` | W | `ProjectorService.smali:373` (java `:556-563`) |
| 48 | `/Reserve0/advert.bmp` | W | `ProjectorService.smali:492` (java `:567`) |
| 49 | `/oem/media/bootanimation.zip` | W | `ProjectorService.smali:552` (java `:572`) |
| 50 | `/oem/media/bootvideo.mp4` | W | `ProjectorService.smali:608` (java `:576`) |

File I/O primitives: `Util.Write` opens `RandomAccessFile(path,"rw")` — `Util.java:51-61`; `Util.Read`/`ReadStr` open `RandomAccessFile(path,"r")` — `Util.java:63-105`; `Util.FileCopyExample` + `grantMaxPermission` — `Util.java:107-143`.

#### O4.c Hidden / reflective APIs, binder and window-level assumptions

| # | Touch point | Location | Privilege / hidden-API basis |
|---|---|---|---|
| 51 | `android.os.SystemProperties` get/set/getInt/getBoolean (rows 1-39) | see O4.a | `@hide`; permitted only via `android:usesNonSdkApi="true"` (`AndroidManifest.xml:21`) and/or system signature |
| 52 | `ServiceManager.getService("SurfaceFlinger")` | `SetTrapezoid.smali:1633` (java `:180`); `TCorrectionActivity.smali:1827` (java `:418`) | `android.os.ServiceManager` is `@hide` |
| 53 | `IBinder.transact(0x41a /*1050*/, parcel, null, 0)` with token `"android.ui.ISurfaceComposer"` | `SetTrapezoid.smali:1796,1800` (java `:184,193`); `TCorrectionActivity.smali:1975,1981` (java `:423,432`) | raw binder transaction to SurfaceFlinger; transaction code is not an AOSP `ISurfaceComposer` AIDL method |
| 54 | `ActivityManager.getRunningTasks(1)` → `topActivity.getClassName()` | `ProjectorService$1.smali:114` (java `:85`) | deprecated/restricted API, only returns own tasks on modern Android |
| 55 | `AppOpsManager.setMode(0x18 /*24*/ = OP_SYSTEM_ALERT_WINDOW, uid, pkgName, 0)` | `AbsFloatBase.smali:180,205` (java `:49`) | self-grant of overlay op; guarded by `MANAGE_APP_OPS_MODES` (`AndroidManifest.xml:9`) — signature\|privileged |
| 56 | `PackageManager.getPackageInfo(pkg, 0x8001200 /*134222336*/)` | `AbsFloatBase.smali:122,124` (java `:42`) | flag mask includes the signing-certificates flag `0x08000000`; result only used for `applicationInfo.uid` (`AbsFloatBase.smali:183-185`) |
| 57 | `Settings.canDrawOverlays(context)` | `AbsFloatBase.smali:73` (java `:32`) | public API, but the fallback is the op self-grant at #55 |
| 58 | `WindowManager.addView` with `type = 0x7f6 /*2038* = TYPE_APPLICATION_OVERLAY` | `AbsFloatBase.smali:245,248,557` (java `:118,69`) | needs `SYSTEM_ALERT_WINDOW`; app self-grants it (#55) |
| 59 | `WindowManager.addView` with `type = 0x7da /*2010* = TYPE_SYSTEM_ERROR`, `flags = 0x28` | `ProjectorService.smali:2345,2355,2408` (java `:159,161,170`) | `TYPE_SYSTEM_ERROR` is reserved for the system / `INTERNAL_SYSTEM_WINDOW` holders |
| 60 | Vendor HIDL service fetch `ITvServer.getService(true)` | `TvSystemCtrl.smali:28` (`TvSystemCtrl.java:47`); `AwTvServerManagerProxy.smali:221` (java `:32`) | vendor `android.hardware…`-style HIDL interface `vendor.aw.homlet.tvsystem.tvserver@1.0::ITvServer` |
| 61 | `setHdcpKey(0, bytes)`, `getEnv`, `setEnv` via the vendor service | `AwTvSystemManager.java:41,50,59` | writes HDCP key material to the TV server |
| 62 | `factorySetPanelValue` / `factoryGetPanelValue` (panel mirror mode) | `AwTvDisplayManager.java:41,56` (java `:44,59`) | flips the panel mirror configuration |
| 63 | `getEnv` / `setEnv("acc_xangle_offset"/"acc_yangle_offset"/"acc_zangle_offset", …)` via the vendor service | reads `ProjectorService.smali:2492,2501,2510` (java `:258-260`); writes `ProjectorService.smali:1831,1846,1861` (java `:402-404`) | persists accelerometer calibration into the vendor env |
| 64 | `ServiceManager`-free but shell-free process execution: **none** | grep for `Runtime.exec`/`"su"`/`ProcessBuilder` over `work/decoded/smali/com/softwinner/**` returned **no matches** | the app performs all privileged work through its own uid; it has no escalation path |
| 65 | `startForeground` — **not called anywhere** in `work/decoded/smali/com/softwinner/**` | grep returned no matches | service is kept alive by `android:persistent`, not by a foreground notification |

#### O4.d uid / permission / signature assumptions

- O4.1 `android:sharedUserId="android.uid.system"` — `work/decoded/AndroidManifest.xml:2`. Requires the platform certificate at install time.
- O4.2 Declared permissions with a privileged/signature basis: `MANAGE_APP_OPS_MODES` (`:9`, used at #55), `WRITE_SECURE_SETTINGS` (`:11`), `SYSTEM_ALERT_WINDOW` (`:8`, self-granted at #55), `FOREGROUND_SERVICE` (`:12`), `WRITE_MEDIA_STORAGE`/`READ_MEDIA_STORAGE` (`:13,14`) — `work/decoded/AndroidManifest.xml:5-20`.
- O4.3 `WRITE_SECURE_SETTINGS`, the two Bluetooth permissions, and the three storage-copy permissions have **no** matching API usage in the decoded app classes: greps for `android/provider/Settings$Secure|$System`, `BluetoothAdapter|BluetoothDevice`, and `Settings.canDrawOverlays`-adjacent storage APIs over `work/decoded/smali/com/softwinner/**` produced no matches beyond the items listed in O4.c.
- O4.4 No `Process.myUid`, `Binder.getCallingUid`, `UserHandle`, `checkCallingOrSelfPermission`, `checkPermission`, `getPackageInfo(…, GET_SIGNATURES)`-based branch, or `SharedPreferences` usage exists in `work/decoded/smali/com/softwinner/**` (grep returned no matches for the first six; the only `SharedPreferences` classes in the APK belong to `com.blankj.utilcode.util.SPUtils` — `work/decoded/smali/com/blankj/utilcode/util/SPUtils.smali:28,56` — and the app never calls it; the app only uses `ScreenUtils` — `work/decoded/smali/com/softwinner/tcorrection/projection/AngleActivity.smali:219,224`).
- O4.5 The service is reachable and drivable by any caller: `exported="true"`, no permission (`AndroidManifest.xml:32`), and `Messenger` messages `0/1/2` drive `MotorCtrl.SetMotorStatus` → `/sys` writes — `ProjectorService.java:199-234`, smali `ProjectorService$MotorCtlHandler.smali` (`what` comparisons) plus `MotorCtrl.smali:456,466`.

### O5. Rebrand hazards — literal occurrences of the package id / OEM strings

- O5.1 Manifest `package` attribute = `com.softwinner.tcorrection` — `work/decoded/AndroidManifest.xml:2`.
- O5.2 Manifest component FQCNs carrying the app's own prefix (9 occurrences + 1 process name) — `work/decoded/AndroidManifest.xml:21,22,27,28,29,30,31,32,33`; the process name literal `com.softwinner.tcorrection.ProjectorService` at `:32`.
- O5.3 Resource-file literals: two custom-view FQCNs in `work/decoded/res/layout/activity_angle.xml:9,13` and one in `work/decoded/res/layout/content_main.xml:4` (`com.softwinner.tcorrection.projection.view.NoSpaceTextView`, `com.softwinner.tcorrection.view.RemoteControllerView`).
- O5.4 App label / strings do **not** contain the package id: `TCorrectionJM` and `TCorrection`-related strings are plain text — `work/decoded/res/values/strings.xml:32,108-113`.
- O5.5 Smali type descriptors: **3047** occurrences of `com/softwinner/tcorrection` across **45** `.smali` files under `work/decoded/smali/com/softwinner/tcorrection/**` (measured by recursive count). Heaviest files: `service/ProjectorService.smali` (342), `Trapezoid/TCorrectionActivity.smali` (247), `projection/AngleActivity$2.smali` (239), `projection/AngleActivity$3.smali` (251), `projection/AngleActivity$1.smali` (263), `view/RemoteControllerView.smali` (159).
- O5.6 **No string literal anywhere in the smali contains the app's own package id** (a `const-string … "com.softwinner.tcorrection…"` search over `work/decoded/smali/**` returned zero matches). The package id therefore appears only as type descriptors (O5.5), manifest attributes (O5.1, O5.2) and resource XML FQCNs (O5.3).
- O5.7 OEM-owned **foreign** component strings in smali: `com.softwinner.update` / `com.softwinner.update.ui.AbUpdate` — `ProjectorService.smali:973,975`; `com.tigerleap.tigeres` — `ProjectorService$1.smali:80`; `com.softwinner.TvdFileManager` — `ProjectorService$1.smali:199`; `com.softwinner.TvdVideo` — `:208`; `com.softwinner.ImageParser` — `:235`; `com.softwinner.TvdFileManager/.DeviceNotifyActivity` — `:244`.
- O5.8 OEM/SoC strings in resources, three critical safety strings for a clone: `work/decoded/res/values/strings.xml:108,109,111` are hardware-behaviour messages (level calibration, calibration success, external device removed).
- O5.9 Decoded-tree case collision: `work/decoded/smali/com/softwinner/tcorrection/Trapezoid/TCorrectionActivity.smali:1` declares `Lcom/softwinner/tcorrection/Trapezoid/TCorrectionActivity;` while `work/decoded/smali/com/softwinner/tcorrection/trapezoid.1/SetTrapezoid.smali:1` declares `Lcom/softwinner/tcorrection/trapezoid/SetTrapezoid;`. apktool renamed the second directory to `trapezoid.1` (**not** to match the DEX descriptor) and jadx calls it `p000trapezoid` (`work/jadx-src/sources/com/softwinner/tcorrection/p000trapezoid/SetTrapezoid.java:1`).
- O5.10 The provider authority at `work/decoded/AndroidManifest.xml:38` is an unprefixed library authority (`androidx.lifecycle.extensions.lifecycle-process`) and contains no app package id.
- O5.11 `work/decoded/apktool.yml` records `minSdkVersion: 30`, `targetSdkVersion: 30`, `versionCode: 30`, `versionName: "11"`, `resourcesInfo.packageId: 127`.

## Inferences

- I1 (from O1.1, O1.2, O4.1, O4.2): the app's privileged behaviour is *not* granted per call site — it is granted wholesale by the shared uid `android.uid.system` plus the platform signature. Every row in O4.a–O4.c that requires a signature-level permission succeeds because of that identity, not because of code.
- I2 (from O2.1, O2.3, O1.2, O1.7): the boot path is `persistent process start → Application.onCreate → explicit startService → Service.onCreate`; `onStartCommand` contributes nothing (`invoke-super`, O2.3). The documented "boot receiver plus persistent process" claim is realised by the persistent process only, because the receiver body is inert (O3.2). Whether the platform honours `android:persistent` on a non-system install is a platform policy not visible in the artifact (see U3).
- I3 (from O2.3 and the framework default): `onStartCommand` returning `super`'s value means the restart policy is inherited from `Service.onStartCommand`, whose default return is `START_STICKY`. Not verifiable inside the APK — the framework class is not in the artifact (see U4).
- I4 (from O2.5, O2.7, O2.8, O2.10): "reads back persisted values" has three distinct meanings in this app: (a) the service reads properties/env only to size buffers and seed thresholds; (b) `MotorCtrl` reads motor/limiter configuration; (c) the eight `persist.display.keystone_*` corner values are read back **only** by `TCorrectionActivity` when a user opens it (O2.8). The service itself never restores the keystone at boot unless auto-trapezoid is on and the sensor produces a batch (O2.10).
- I5 (from O2.8, O2.9, O4.c #53): the corner values are re-pushed to SurfaceFlinger with a *non-AOSP* transaction code 1050 on the `android.ui.ISurfaceComposer` token. Because the AOSP `ISurfaceComposer` AIDL does not define 1050, this is very likely an Allwinner-patched SurfaceFlinger entry point, i.e. the clone depends on vendor framework behaviour, not on any APK code (see U5).
- I6 (from O4.5, O1.5): the security posture is "trusted by identity": the motor-driving service and every geometry-editing activity are exported without permission, so any installed app can move the projector's motor or rewrite keystone properties. In the original this is *amplified*, not mitigated, by the system uid.
- I7 (from O2.13, O2.14, O4.b rows 46-50): a large part of `ProjectorService` is not keystone logic but an OEM update/distribution channel (config file, boot logo, boot animation, boot video, firmware zip, HDCP key). For a clone these are the highest-risk writes and are unrelated to image correction.
- I8 (from O5.6, O5.5, O5.2, O5.3): rebranding is a *symbolic* rename, not a string search: the package id never appears as a runtime string, so nothing is looked up by name at runtime. The rename is compile-time consistent across 45 smali files / 3047 descriptors plus 9 manifest names, 1 process name and 3 resource FQCNs.
- I9 (from O5.7): the foreign OEM literals are *integration* literals, not identity literals — they name other vendors' packages (`com.softwinner.update`, `TvdFileManager`, `TigerLeap`). A clone on non-Allwinner hardware should not rename them; it should delete or gate the code paths that use them.
- I10 (from O5.9): a naive `apktool b` on the decoded tree may mis-handle the `Trapezoid` / `trapezoid` case collision; the `trapezoid.1` directory name does not match the descriptor in O5.9, so a rebuild must preserve the `.class` descriptor text rather than the folder name.
- I11 (from O4.3, O4.4, #64): the app has *no* escalation mechanism (no `su`, no `Runtime.exec`) and no in-app permission/signature gate. Therefore, in a non-system clone, every privileged write either fails silently (property write rejected, `Util.Write` returns `false`/logs "Write Fail") or throws and is swallowed by an empty `catch` (O2.9 `catch (Exception unused)`).
- I12 (from #59 and #55): overlay strategy in the original is "self-grant the op, then use the reserved system window type". A clone must do the opposite (get the user's overlay grant), and `TYPE_SYSTEM_ERROR` must become `TYPE_APPLICATION_OVERLAY`.

## Unknowns

- U1 SELinux: whether the ROM's `system_app` / platform-app domain is what permits the `persist.*` and `vendor.*` property writes (O4.a). The APK cannot show the policy.
- U2 Which of the *writes* are load-bearing versus cosmetic. E.g. `persist.sys.virtual.*` and `persist.sys.timezone/locale` (O2.13) look like device-identity/regional overrides; whether the platform or other Allwinner components consume them is not visible here.
- U3 Whether `android:persistent="true"` (O1.2) is honoured for a non-system install, and whether the process would be restarted after a kill. Platform policy, not in the artifact.
- U4 The exact restart constant returned by `Service.onStartCommand` in this ROM's framework (I3).
- U5 The semantics, ownership and permission check of SurfaceFlinger transaction code 1050 (O4.c #53, I5). The APK only shows that 8 floats scaled by `0.001` travel with token `android.ui.ISurfaceComposer`.
- U6 Who re-applies the saved display geometry at boot in the *original* firmware. The app writes `persist.display.keystone_*` (O4.a rows 35-36) but the boot-time consumer is not in this APK; if it is SurfaceFlinger/SurfaceFlinger-initi or a vendor service, a clone keeps the visible result only if those very properties keep being written.
- U7 Whether the `MotionEvent`/overlay window (`TYPE_SYSTEM_ERROR`, O2.6/#59) is required for the original UX or is legacy.
- U8 Whether the `0x581b62` HDCP key checksum literal (O2.14) is device-unique.
- U9 Whether the app is the *only* writer of the keystone properties in a clone's deployment — two writers (clone + original) on the same device would fight over `persist.display.keystone_*`.
- U10 The claim in `TCorrectionJM.md:18` that the service "reapplies the saved settings after every boot" is only partially supported by the artifact: confirmed for the sensor/auto-trapezoid path with the caveats in I4/U6, not confirmed for a single deterministic boot-time restore.

## Change candidates

Ordered by risk. Each item is minimal and cites the observation it answers.

C1 — **Package-id literal replacement list** (answers O5.1-O5.6, I8). Exactly these locations, no others:
1. `work/decoded/AndroidManifest.xml:2` — `package="…"` (and the matching `applicationId` in the build).
2. `work/decoded/AndroidManifest.xml:21,22,27,28,29,30,31,32,33` — 9 `android:name` FQCNs.
3. `work/decoded/AndroidManifest.xml:32` — `android:process` name literal (keep it *equal* to the new package + `.ProjectorService`, or set it to a bare private name).
4. `work/decoded/res/layout/activity_angle.xml:9,13` and `work/decoded/res/layout/content_main.xml:4` — 3 custom-view FQCNs.
5. All 45 `.smali` files carrying `com/softwinner/tcorrection` descriptors (3047 occurrences) — a single consistent textual rename of `com/softwinner/tcorrection` → `<new>/…` also covers the `.source` file names and the `trapezoid` package, so `SetTrapezoid`'s descriptor stays consistent (O5.9).
No other file needs touching for identity: there is no package-id string literal (O5.6) and no shared-preference path (O4.4).

C2 — **Disable auto-apply on boot in the clone** (answers O2.10, I4, U3, U10). Minimal change: do not start the service from the application at boot, i.e. remove the `startService` call in `BaseApplication.onCreate` (`BaseApplication.java:12-15`, smali `:25-50`) and drop `android:persistent="true"` (`AndroidManifest.xml:21`), so the service runs only when the user opens `ProjectionSettingActivity`. If the sensor-driven correction is wanted, start it explicitly from the activity's `onResume`/`onPause` pair instead. Do not rely on `onStartCommand` returning `START_STICKY` while removing the reason the process exists (O2.3, I3).

C3 — **Privileged-write abstraction with a su fallback** (answers O4.a, O4.b, #64, I11). Wrap the three write families behind one interface with an ordered strategy:
1. direct write (`SystemProperties.set` / `RandomAccessFile`) — current code (O4.a, `Util.java:51-61`);
2. `su`-assisted write (`getprop`/`setprop`, or `echo > /sys/…` via a shell) for the `/sys` motor writes and the `persist.*` properties when (1) fails;
3. no-op with a logged, user-visible failure.
Trigger (2) only when (1) returns failure — `Util.Write` already returns `false` on `IOException` (`Util.java:57-60`) and `MotorCtrl` already logs `"Write Fail, patch: /sys/devices/platform/motor0/motor_ctrl"` (`MotorCtrl.smali:456` region), so the fallback has an existing detection point. Note the app currently has *no* escalation path (`#64`), so this is the only new privileged code required.

C4 — **Remove the shared uid and the privileged permissions** (answers O1.1, O4.1, O4.2, I1, I12). Drop `android:sharedUserId="android.uid.system"` (`AndroidManifest.xml:2`), `MANAGE_APP_OPS_MODES` (`:9`), `WRITE_SECURE_SETTINGS` (`:11`, unused — O4.3), the three Bluetooth permissions (unused — O4.3) and `FOREGROUND_SERVICE` (`:12`, `startForeground` never called — #65).

C5 — **Overlay without self-grant** (answers #55, #57, #58, #59, I12). Delete the `AppOpsManager.setMode(24, …)` self-grant (`AbsFloatBase.java:38-51`, smali `:205`) and the `getPackageInfo(0x8001200)` call it needs (`AbsFloatBase.java:42`), keep `Settings.canDrawOverlays` (`:32`) as the gate, and request `SYSTEM_ALERT_WINDOW` from the user. In `AbsFloatBase` keep `type = 2038` (`:118`); in `ProjectorService.initProjectorView` change `type = 2010` → `2038` (`ProjectorService.java:159`, smali `:2345`).

C6 — **Degrade the SurfaceFlinger path** (answers #52, #53, O2.9, I5, U5). Keep writing `persist.display.keystone_*` (they are the only durable record, rows 35-36) but treat the direct `transact(1050)` as best-effort: it is already wrapped in `catch (Exception unused)` in both copies (`SetTrapezoid.java:206-208`, `TCorrectionActivity.java:437-439`), so no new error handling is needed. If the vendor transaction turns out to require the system uid, the minimal alternative is a `su -c "service call SurfaceFlinger 1050 …"` behind the C3 abstraction, or dropping live application of the keystone and relying on the boot-time consumer (U6).

C7 — **Cut the OEM update/distribution paths from the clone** (answers O2.13, O2.14, O4.b rows 46-50, O5.7, I7, I9). Remove or gate behind "original vendor only": `UpdateConfig` writes to `/oem/**` and `/Reserve0/**`, the `h713_config.txt` merge, the `com.softwinner.update/.ui.AbUpdate` launch (`ProjectorService.smali:973-975`), the `persist.sys.virtual.*` / `timezone` / `locale` overrides, `UpdateHdcpkey` (`/vendor/etc/firmware/fw_ksv.bin` read + vendor key write), and the `TvdFileManager`/`TigerLeap` launches (`ProjectorService$1.smali:80,199-244`). These are the write paths most likely to brick or mis-identify a device.

C8 — **Close the exported surface** (answers O1.3, O1.5, O4.5, I6). Change `ProjectorService` to `exported="false"` (`AndroidManifest.xml:32`) and give the five geometry activities a signature-level permission or `exported="false"` (`:22,27,29,30,31`), so third-party apps cannot drive the motor or rewrite keystone values. This is a one-line-per-component change and does not affect the original's in-app flows.

C9 — **Rebuild-safe smali handling** (answers O5.9, I10). When reassembling, rename the directory `trapezoid.1` back to `trapezoid` on a case-sensitive step or verify that the `.class` descriptor text (`Lcom/softwinner/tcorrection/trapezoid/SetTrapezoid;`) is unchanged; do not "fix" the folder name to `Trapezoid`, which would merge it with the `Trapezoid` package of `TCorrectionActivity` (O5.9).

C10 — **Decide the fate of the boot receiver** (answers O3.1-O3.3, I2). The receiver is inert (O3.2) but carries the maximum possible priority `2147483647` (`AndroidManifest.xml:34`) and a duplicated permission declaration (`:10,20`). Minimal housekeeping: delete the receiver plus `BootBroadcastReceiver` and one duplicate `RECEIVE_BOOT_COMPLETED`, or implement the boot re-apply explicitly if the clone needs it (then it becomes the single, auditable boot entry point and C2's "no auto-apply" decision is revisited deliberately).
