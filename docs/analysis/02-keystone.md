# Keystone and trapezoid logic

Static analysis of `TCorrectionJM.apk` (`com.softwinner.tcorrection`). Read-only: no device, no
network, no disassembly performed by this worker. All references are to the pre-decoded trees that
already existed in the repository.

## Scope

Covered (worker `w2`):

- Keystone / trapezoid geometry: the transform math, corner model, scaling factors, rotation,
  aspect override, defaults and clamps.
- Every system-property READ and WRITE related to keystone/trapezoid, with unit/format/range,
  the method and `file:line` performing it, and whether it is synchronous.
- Auto-keystone (`persist.sys.auto.trapezoid`) trigger, timing and computation.
- UI wiring that drives keystone changes (`ProjectionSettingActivity`, `AngleActivity`,
  `ManuelCorrectionActivity`, `ZoomActivity`, `TCorrectionActivity` + `RemoteControllerView`).
- The SurfaceFlinger application step, as far as it is visible inside the APK.

Out of scope for this file: focus/zoom **motor** control (`/sys/devices/platform/motor0/*`,
`motoctrl.MotorCtrl`), USB configuration import (`h713_config.txt`), HDCP key update, mirror/flip
mode (`persist.sys.filp.mode` beyond its role as a gate), resources/PNG content, APK packaging and
signature. Those belong to other workers' files.

Note on package naming (decompiler artifacts, same original package
`com.softwinner.tcorrection.trapezoid`): JADX writes it as
`work\jadx-src\sources\com\softwinner\tcorrection\p000trapezoid\`, apktool writes it as
`work\decoded\smali\com\softwinner\tcorrection\trapezoid.1\` (the `.1` suffix exists only because
`Trapezoid` and `trapezoid` collide on a case-insensitive filesystem). See
`work\decoded\smali\com\softwinner\tcorrection\trapezoid.1\SetTrapezoid.smali:1`
(`.class public Lcom/softwinner/tcorrection/trapezoid/SetTrapezoid;`).

## Evidence

Artifacts read (all pre-existing, unmodified):

| Reference | What it contains |
|---|---|
| `work\jadx-src\sources\com\softwinner\tcorrection\p000trapezoid\SetTrapezoid.java:1-335` | The whole geometry engine: `matrix_transform`, `setzoomrotate`, `writeParcelToFlinger`, `getKeyStoneParame`, `setKeyStoneParame`, `setAutoKeyStone`, `resetKeyStone` |
| `work\decoded\smali\com\softwinner\tcorrection\trapezoid.1\SetTrapezoid.smali` | Same class in bytecode; used to resolve JADX loop artifacts (`:1451-1526` in `ProjectorService`, nesting confirmed) and to locate property constants (`:766-825`, `:836-980`, `:1032-1116`, `:1805-1882`) |
| `work\jadx-src\sources\com\softwinner\tcorrection\projection\ProjectionSettingActivity.java:15-142` | Launcher screen; menu items and click routing |
| `work\jadx-src\sources\com\softwinner\tcorrection\projection\AngleActivity.java:17-536` | Corner-correction UI (four corner states + reset) |
| `work\jadx-src\sources\com\softwinner\tcorrection\projection\ManuelCorrectionActivity.java:16-150` | Fast (edge) keystone UI |
| `work\jadx-src\sources\com\softwinner\tcorrection\projection\ZoomActivity.java:17-141` | Zoom percentage UI |
| `work\jadx-src\sources\com\softwinner\tcorrection\projection\RecyclerviewBaseActivity.java:24-140` | Menu list plumbing (`itemClick`/`dropLeft`/`dropRight` dispatch) |
| `work\jadx-src\sources\com\softwinner\tcorrection\Trapezoid\TCorrectionActivity.java:17-468` | Second, exported keystone editor (corner table A/B/C/D) that bypasses `SetTrapezoid` |
| `work\jadx-src\sources\com\softwinner\tcorrection\view\RemoteControllerView.java:25-418` | D-pad/OK widget used by `TCorrectionActivity` |
| `work\jadx-src\sources\com\softwinner\tcorrection\service\ProjectorService.java:46-756` | Sensor loop, auto-trapezoid filter, calibration |
| `work\decoded\smali\com\softwinner\tcorrection\service\ProjectorService.smali:1389-1591, 2413-2764, 2799-3221` | Bytecode for `getAccelerometer`, `initTrapezoidParame`, `setAutoTrapezoid`, `setforceAutoTrapezoid` |
| `work\jadx-src\sources\com\softwinner\tcorrection\BaseApplication.java:8-16` | Starts `ProjectorService` on app start |
| `work\jadx-src\sources\com\softwinner\tcorrection\receiver\BootBroadcastReceiver.java:8-12` | Boot receiver (no-op) |
| `work\decoded\AndroidManifest.xml:21-38` | `persistent="true"` app, activities, service process, receiver |
| `work\decoded\res\values\arrays.xml:3-17` | Menu labels, in order, mapping list index → feature |
| `work\decoded\res\values\strings.xml:113,115,116` | `Projection Settings`, adjust/reset/back footers |
| `work\decoded\res\layout\activity_manuel_correction.xml:5-10`, `work\decoded\res\layout\activity_zoomscreen.xml:5-10` | Edge/zoom frame views |

Optional REA confirmation tool: **not used for evidence.** One attempt was made,
`tools.rea.search_android_classes` without a `path` argument, and it failed input validation
(`path: Invalid input: expected string, received undefined`). No retry was made on purpose: further
use risked triggering a fresh decode/index of the APK, which the task forbids ("do not run apktool
or jadx again"). All findings below therefore rest on the decoded trees only.

## Observations

### O1. Class/flow map (who calls what)

| Stage | Code | Reference |
|---|---|---|
| Menu list built | `ProjectionSettingActivity.initData()` → `setSettingAdapterLists(mProjectionArray, ...)` | `ProjectionSettingActivity.java:33-41` |
| Item labels (index order) | `Projection Mode`(0), `Zoom in/out`(1), `Auto Trapezoid`(2), `Fast Keystone Correction`(3), `Corner Correction`(4), `Projection Horizontal calibration`(5) | `arrays.xml:10-17` |
| Click dispatch | `RecyclerviewBaseActivity` → `OnItemListener.onItemClick` → `ProjectionSettingActivity.itemClick(i, view)` | `RecyclerviewBaseActivity.java:31-45`, `ProjectionSettingActivity.java:128-141` |
| Left/right key dispatch | `RecyclerviewBaseActivity` → `dropLeft(mPosition)` / `dropRight(mPosition)` | `RecyclerviewBaseActivity.java:47-78` |
| Item 1 → zoom screen | `dropRight:96` `Util.startActivityByIntent(this, new Intent(this, ZoomActivity.class))` | `ProjectionSettingActivity.java:95-96` |
| Item 3 → fast keystone screen | `dropRight:97-98` → `ManuelCorrectionActivity` | `ProjectionSettingActivity.java:97-98` |
| Item 4 → corner screen | `dropRight:99-100` → `AngleActivity` | `ProjectionSettingActivity.java:99-100` |
| Item 5 → sensor calibration | `dropRight:101-102` writes `vendor.jm.calibration.sensor=true` | `ProjectionSettingActivity.java:101-102` |
| Item 2 → auto trapezoid toggle | `itemClick:131-135` | `ProjectionSettingActivity.java:130-135` |
| Geometry engine | `SetTrapezoid.matrix_transform` / `setzoomrotate` / `writeParcelToFlinger` | `SetTrapezoid.java:25-209` |
| Second editor | `TCorrectionActivity` (exported, its own parcel writer) | `TCorrectionActivity.java:404-452` |
| Sensor-driven path | `ProjectorService.onSensorChanged` → `getAccelerometer` → `setAutoTrapezoid`/`setforceAutoTrapezoid` → `SetTrapezoid.setAutoKeyStone` | `ProjectorService.java:183-189, 298-341, 444-521` |
| App start → service | `BaseApplication.onCreate` → `startService(ProjectorService)` | `BaseApplication.java:10-15` |

Flow A (corner correction, item 4):
`AngleActivity.onKeyDown` → corner state `onLeft/onRight/onUp/onDown` → `update()` →
`SetTrapezoid.setKeyStoneParame(<corner index>, ui * 3)` (two calls, one per axis)
(`AngleActivity.java:20-121, 122-218, 219-315, 316-412`) → `setKeyStoneParame` writes one
`persist.cus.keystone.*` property, then reads **all four** (zoom, rotation, horizontal, vertical)
and calls `setzoomrotate` (`SetTrapezoid.java:242-288`) → `matrix_transform` reads all eight
`persist.cus.keystone.*` and produces 8 floats (`SetTrapezoid.java:25-106`) →
`writeParcelToFlinger` → SurfaceFlinger `transact(1050, ...)` + 8 `persist.display.keystone_*`
writes (`SetTrapezoid.java:177-209`).

Flow B (fast keystone, item 3): `ManuelCorrectionActivity.onKeyDown` arrow keys →
`setKeyStoneParame(11, vdegree±1)` / `setKeyStoneParame(10, hdegree±1)`; the same tail as Flow A
(`ManuelCorrectionActivity.java:76-132`).

Flow C (zoom, item 1): `ZoomActivity.onKeyDown` → `setKeyStoneParame(8, pct±1)`; same tail
(`ZoomActivity.java:60-114`).

Flow D (auto, item 2): toggle writes `persist.sys.auto.trapezoid`, then
`vendor.force.auto.trapezoid` (`ProjectionSettingActivity.java:132-133`) → `ProjectorService`
accelerometer path (`ProjectorService.java:332-339`) → `SetTrapezoid.setAutoKeyStone`
(`SetTrapezoid.java:290-314`) → same geometry tail as Flow A, plus three `persist.keystone.*.degree`
writes.

Flow E (legacy editor): `TCorrectionActivity` reads `persist.display.keystone_*` as ints
(`TCorrectionActivity.java:271-278`), edits them as `±1..±200` with a D-pad, and writes a parcel
plus the same properties as **abs ints** — it never calls `SetTrapezoid` and therefore never applies
zoom/rotation/ToF (`TCorrectionActivity.java:283-452`).

Flow F (reset): `AngleActivity` menu key (82) resets the four corner states and calls
`SetTrapezoid.resetKeyStone()` (`AngleActivity.java:464-473`), which pushes eight zero floats to
SurfaceFlinger and zeroes all 8 `persist.cus.keystone.*` plus zoom=100, rotation=0, horizontal=0,
vertical=0 (`SetTrapezoid.java:316-334`). `ManuelCorrectionActivity` menu key only zeroes
horizontal/vertical (`ManuelCorrectionActivity.java:125-131`). `ZoomActivity` menu key sets zoom
back to 100 (`ZoomActivity.java:90-94`). `TCorrectionActivity` resets on a double OK press within
2 s (`TCorrectionActivity.java:141-147`, `454-467`).

### O2. Properties — reads

`getKeyStoneParame(int)` is a pure dispatcher, default `0` (zoom default `100`, `SetTrapezoid.java:211-240`;
smali `:25-173`). `SystemProperties.getInt/getBoolean/get` are synchronous process-local reads.

| Property | Type / unit | Default | Reader (file:line) |
|---|---|---|---|
| `persist.cus.keystone.lbx` | int, corner offset unit | 0 | `SetTrapezoid.getKeyStoneParame` case 0 `SetTrapezoid.java:213-214`; `matrix_transform` `SetTrapezoid.java:32` |
| `persist.cus.keystone.lby` | int | 0 | case 1 `:215-216`; `:33` |
| `persist.cus.keystone.ltx` | int | 0 | case 2 `:217-218`; `:28` |
| `persist.cus.keystone.lty` | int | 0 | case 3 `:219-220`; `:29` |
| `persist.cus.keystone.rbx` | int | 0 | case 4 `:221-222`; `:34` |
| `persist.cus.keystone.rby` | int | 0 | case 5 `:223-224`; `:35` |
| `persist.cus.keystone.rtx` | int | 0 | case 6 `:225-226`; `:30` |
| `persist.cus.keystone.rty` | int | 0 | case 7 `:227-228`; `:31` |
| `persist.keystone.zoom.percent` | int, percent | 100 | case 8 `:229-230`; `setKeyStoneParame:281`; `setAutoKeyStone:299` |
| `persist.keystone.rotation.degree` | int, degrees (sign = tilt direction) | 0 | case 9 `:231-232`; `setKeyStoneParame:282` |
| `persist.keystone.horizontal.degree` | int, degrees | 0 | case 10 `:233-234`; `setKeyStoneParame:283` |
| `persist.keystone.vertical.degree` | int, degrees | 0 | case 11 `:235-236`; `setKeyStoneParame:284-286` |
| `persist.keystone.ro.correct` | boolean | false | `setAutoKeyStone:300` (only reader in the APK) |
| `ro.jm.model.name` | string, compared to `PRO` | n/a | `setzoomrotate:117, 151` |
| `persist.display.keystone_{lbx,lby,ltx,lty,rtx,rty,rbx,rby}` | int, `getInt` | 0 | `TCorrectionActivity.initData:271-278` (smali `:474-537`) |
| `persist.sys.auto.trapezoid` | boolean | false | `ProjectionSettingActivity:38, 60, 123, 132-133`; `ProjectorService:332` |
| `vendor.force.auto.trapezoid` | boolean | false | `ProjectorService:333` |
| `persist.trapezoid.acc.current.xdegree` | int, degrees | 0 | `ProjectorService.setAutoTrapezoid:460`, `setforceAutoTrapezoid` (smali `:3179`) |
| `persist.trapezoid.acc.current.ydegree` | int, degrees | 0 | `ProjectorService.setAutoTrapezoid:461` (smali `:2818`, `:3192`) |
| `persist.trapezoid.tof.current.zdegree` | int, degrees (written outside this app) | 0 | `ProjectorService:448, 462` (smali `:2831`, `:3159`) |
| `persist.sensor.angle.threshold` | int, degrees | 3 | `ProjectorService.initTrapezoidParame:253` (smali `:2459`) |
| `persist.sensor.angle.stablenum` | int, sample count | 4 | `ProjectorService.initTrapezoidParame:254` (smali `:2471`) |
| `persist.sys.filp.mode` | int | 0 | `ProjectorService:329, 433`; `ProjectionSettingActivity:77, 110` |
| `vendor.sensor.angle.debug` | boolean | false | `ProjectorService:347, 409, 415` |
| `vendor.jm.calibration.sensor` | boolean | false | `ProjectorService:355`; written from `ProjectionSettingActivity:102` |

### O3. Properties — writes

Every write is `SystemProperties.set(String, String)` — a synchronous, blocking call to the
property service (the caller waits for the change to land) — including `persist.*`, i.e. the values
survive reboot. The app is `android:sharedUserId="android.uid.system"` and platform-signed
(`AndroidManifest.xml:2`; `TCorrectionJM.md`), which is what allows those `persist.*` writes.

| Property | Value written (format) | Writer (file:line) |
|---|---|---|
| `persist.cus.keystone.lbx` | `String.valueOf(int)` | `setKeyStoneParame` case 0 `SetTrapezoid.java:244-245`; zeroed by `setAutoKeyStone:291` and `resetKeyStone:322` |
| `persist.cus.keystone.lby` | int | case 1 `:247-248`; `:292`; `:323` |
| `persist.cus.keystone.ltx` | int | case 2 `:250-251`; `:293`; `:324` |
| `persist.cus.keystone.lty` | int | case 3 `:253-254`; `:294`; `:325` |
| `persist.cus.keystone.rbx` | int | case 4 `:256-257`; `:295`; `:326` |
| `persist.cus.keystone.rby` | int | case 5 `:259-260`; `:296`; `:327` |
| `persist.cus.keystone.rtx` | int | case 6 `:262-263`; `:297`; `:328` |
| `persist.cus.keystone.rty` | int | case 7 `:265-266`; `:298`; `:329` |
| `persist.keystone.zoom.percent` | int percent | case 8 `:268-269`; `resetKeyStone:330` = `"100"` |
| `persist.keystone.rotation.degree` | int degrees | case 9 `:271-272`; `setAutoKeyStone:311` |
| `persist.keystone.horizontal.degree` | int degrees | case 10 `:274-275`; `setAutoKeyStone:312` |
| `persist.keystone.vertical.degree` | int degrees | case 11 `:277-278`; `setAutoKeyStone:313` |
| `persist.display.keystone_{lbx,lby,ltx,lty,rtx,rty,rbx,rby}` | `String.valueOf(FLOAT)` e.g. `"531.25"`, `"0.0"` | `SetTrapezoid.writeParcelToFlinger` `SetTrapezoid.java:195-202` (smali `:1805-1882`) |
| `persist.display.keystone_{lbx,ltx,rbx,rtx,lby,lty,rby,rty}` | `Integer.toString(abs(int))` e.g. `"200"` | `TCorrectionActivity.updateKeystoneProperties` `TCorrectionActivity.java:443-452` (smali `:630-735`) |
| `persist.sys.auto.trapezoid` | `"true"`/`"false"` (toggled) | `ProjectionSettingActivity.itemClick` `ProjectionSettingActivity.java:132` (smali `:457`) |
| `vendor.force.auto.trapezoid` | `"true"` when switching auto on, `"false"` when off | `ProjectionSettingActivity.java:133` (smali `:492`); cleared by `ProjectorService.java:334` |
| `persist.trapezoid.acc.current.xdegree` | int degrees | `ProjectorService.setforceAutoTrapezoid:449`; `setAutoTrapezoid:501` |
| `persist.trapezoid.acc.current.ydegree` | int degrees | `ProjectorService.setforceAutoTrapezoid:450`; `setAutoTrapezoid:476` |
| `vendor.jm.calibration.sensor` | `"true"` (start), `"false"` (done/fail) | `ProjectionSettingActivity.java:102`; `ProjectorService.java:361, 374` |
| `vendor.sensor.angle.debug` | not written (read-only) | — |

The single choke point of the geometry path is `SetTrapezoid.setKeyStoneParame`
(`SetTrapezoid.java:242-288`): write one `persist.cus.keystone.*` or `persist.keystone.*` value
(`:244-280`), read back all four zoom/rotation/horizontal/vertical values (`:281-286`), then
`setzoomrotate(...)` (`:287`). So one key press = 1 property write + 4 property reads + a full
matrix computation + a blocking SurfaceFlinger transaction + 8 property writes.

### O4. The transform math (`SetTrapezoid.matrix_transform`, `SetTrapezoid.java:25-106`)

Called only from `setzoomrotate:173` with
`(rotation*m, dAbs2, dAbs3, f3, horizontal, vertical, fArr)`.

1. **Input** — the eight `persist.cus.keystone.*` ints are read and cast to `double`
   (`:28-36`).
2. **Centering / mirroring** (`:37-52`): `ltx -= 500`, `lty = 500 - lty`, `rtx = 500 - rtx`,
   `rty = 500 - rty`, `lbx -= 500`, `lby -= 500`, `rbx = 500 - rbx`, `rby -= 500`. With the
   defaults (all `0`) this yields LT `(-500, 500)`, RT `(500, 500)`, LB `(-500, -500)`,
   RB `(500, -500)` — a canonical 1000 × 1000 square centred on the origin.
3. **Rotation + zoom** (`:53-68`): the stored corners are multiplied by the 2×2 matrix built in
   `setzoomrotate:165-168`, `z * [[cos θ, sin θ], [-sin θ, cos θ]]` with `θ = -rotationDegree`
   and `z = zoomPercent/100` (`:148`, `:169-172`). The product is written as
   `x' = c·x + s·y`, `y' = -s·x + c·y` (row-vector convention, i.e. a rotation of `θ = -rotation`).
4. **Horizontal keystone** (`:69-79`): factor `d = (100 - |horizontal|) / 100`
   (`setzoomrotate:149`). If `horizontal >= 0` the four **left** points (`ltx, lty, lbx, lby`) are
   multiplied by `d`; otherwise the four **right** points. One vertical edge is therefore scaled as
   a whole — this is an edge-shrink emulation, not a projective homography.
5. **Vertical keystone** (`:80-90`): factor `d2 = (100 - |vertical| * K) / 100` where
   `K = dAbs - d*(100 - zoom)` (`setzoomrotate:150`, `:132`, `:134`). If `vertical >= 0` the four
   **top** points (`ltx, lty, rtx, rty`) are multiplied by `d2`; otherwise the four **bottom**
   points. Because `K` contains `(100 - zoom)`, the vertical correction strength depends on the
   current zoom level.
6. **Aspect override** (`:99-105`): unconditionally, `fArr[3] = fArr[2] * 16/f` and
   `fArr[5] = fArr[4] * 16/f` when `vertical >= 0` (top edge), else `fArr[1] = fArr[0]*16/f` and
   `fArr[7] = fArr[6]*16/f` (bottom edge). `f` here is `f3 = f * (1 + (1 - zoom/100) * 1.4|1.7)`
   (`setzoomrotate:160`), with the base `f` from the model table (`:118-146`, 6.0 … 9.2). So the
   y of the top (or bottom) corner pair is replaced by `x * 16/f3` — a straight line through the
   origin, with slope ≈1.02 … 2.67. No clamp and no `abs` are applied here.
7. **Write-back** (`:91-98`): the un-centered coordinates are restored and laid out as eight
   floats in the order `(0,1)=LB`, `(2,3)=LT`, `(4,5)=RT`, `(6,7)=RB`.

Constants and lookup tables of `setzoomrotate` (`SetTrapezoid.java:108-175`):

| Input | `ro.jm.model.name == "PRO"` | otherwise |
|---|---|---|
| `dAbs` (base vertical coefficient) | `1.0 - d5*|vertical|` (`:132`) with `d5` = 0.00708 (`|v|>=43`), 0.00722 (`33..42`), 0.00675 (`19..32`), 0.00425 (`0..18`) (`:119-129`) | `0.61` default; `0.514` (`|v|>=48`), `0.524` (`|v|>=43`), `0.574` (`|v|>=33`) (`:116, 135-146`) |
| `d` (zoom-coupling coefficient) | `0.0055` (`:131`) | `0.0044` (`:134`) |
| `f` (aspect base) | `6.9` (`|v|>=48`), `7.0` (`|v|>=43`), `8.1` (`|v|>=33`), else `9.2` (`:118-129`) | `6.0` (`|v|>=48`), `6.5` (`|v|>=43`), `7.5` (`|v|>=33`), else `8.6` (`|v|>=25`) or `9.0` (`:137-145`) |
| aspect multiplier | `1.4` (`:154`) | `1.7` (`:158`) |

There is no lookup table, no interpolation between breakpoints (the tables above are step functions)
and no clamping of `d` / `d2` anywhere.

### O5. Application to the display

`writeParcelToFlinger(float[])` (`SetTrapezoid.java:177-209`, smali `:1619-…`):

- Lazily resolves `ServiceManager.getService("SurfaceFlinger")` once and caches it in the static
  field `mSurfaceFlinger` (`:12`, `:179-181`).
- Writes the interface token `android.ui.ISurfaceComposer` then eight floats
  `|fArr[i]| * 0.001` (`:184-192`) and issues `mSurfaceFlinger.transact(1050, parcel, null, 0)`
  (`:193`). Flags `0` means a normal (non-oneway) transaction, so the call blocks until
  SurfaceFlinger returns; it is a hidden/vendor method (code 1050) not present in AOSP.
- Only when that succeeds are the eight `persist.display.keystone_*` values written
  (`:195-202`) — the property write is inside the `if (mSurfaceFlinger != null)` branch.
- `Math.abs` is taken for every value, so sign information is not transmitted; orientation is
  implied by the slot index only.
- On a null service or an exception it logs `error get surfaceflinger service` /
  `error talk with surfaceflinger service` and returns (`:204-208`), leaving
  `persist.display.keystone_*` stale.

`TCorrectionActivity.writeParcelToFlinger()` (`TCorrectionActivity.java:404-441`) performs the same
protocol with its own eight magnitudes, then calls `updateKeystoneProperties()`
(`:440`, `:443-452`) which unconditionally stores `Math.abs(int)` for each corner.

### O6. Defaults, ranges and clamps observed in the UIs

| Parameter | UI range enforced | Step | Where |
|---|---|---|---|
| `vertical.degree` | `-40 … 40` | 1 | `ManuelCorrectionActivity.java:84-99` |
| `horizontal.degree` | `-40 … 40` | 1 | `ManuelCorrectionActivity.java:106-121` |
| `zoom.percent` | `50 … 100` (grows only `<100`, shrinks only `>50`) | 1 | `ZoomActivity.java:97-104, 106-114` |
| corner `ltx` (`param 2`), `lty` (`param 3`) | `0 … 70` UI units → `0 … 210` stored (`×3`) | 3 stored | `AngleActivity.java:21-22, 36-80` |
| corner `rtx` (`param 6`), `rty` (`param 7`) | `0 … 70` → `0 … 210` | 3 | `AngleActivity.java:123-124, 137-182` |
| corner `rbx` (`param 4`), `rby` (`param 5`) | `0 … 70` → `0 … 210` | 3 | `AngleActivity.java:220-221, 234-279` |
| corner `lbx` (`param 0`), `lby` (`param 1`) | `0 … 70` → `0 … 210` | 3 | `AngleActivity.java:317-318, 331-376` |
| `TCorrectionActivity` corners | `lbx/lby/rby`: `0 … 200`; `ltx/lty/rtx/rbx`: `-200 … 0` | 1 | `TCorrectionActivity.java:283-398`, clamp helper `:400-402` |
| `persist.cus.keystone.*` default | `0` | — | `SetTrapezoid.java:28-35, 211-240` |
| `zoom.percent` default / reset | `100` | — | `SetTrapezoid.java:230, 330` |
| rotation/horizontal/vertical default / reset | `0` | — | `SetTrapezoid.java:232-236, 331-333` |

`SetTrapezoid.setKeyStoneParame` itself performs **no validation** of the incoming `int` — every
clamp lives in the calling activity, and the `default:` branch of both `getKeyStoneParame` and
`setKeyStoneParame` silently ignores unknown indices (`SetTrapezoid.java:237-239`, `:280`).

### O7. Auto-keystone path

- Sensor registration: `sensorManager.registerListener(this, sensorManager.getDefaultSensor(1), 1)`
  in `ProjectorService.onCreate` (`ProjectorService.java:124-126`) — sensor type 1 =
  `TYPE_ACCELEROMETER`, rate `1` = `SENSOR_DELAY_GAME` (nominally 20 ms / 50 Hz).
- Gate: `getAccelerometer` runs `FlipScreen` only when `persist.sys.filp.mode == 0` (`:329-331`) and
  the auto path only when `persist.sys.auto.trapezoid == true` (`:332`).
- Two branches when enabled (`:333-338`):
  - `vendor.force.auto.trapezoid == true` → clear it, then `setforceAutoTrapezoid(accelAngle)`
    (`:334-335`, `:444-457`): `aCurDegree = {accelX, accelY, persist.trapezoid.tof.current.zdegree}`,
    writes `persist.trapezoid.acc.current.{x,y}degree` (`:449-450`), calls
    `SetTrapezoid.setAutoKeyStone` (`:451`) → immediate correction. This is what happens on the
    first sensor event after the user switches auto trapezoid on.
  - otherwise `setAutoTrapezoid(1, accelAngle)` (`:337`, `:459-521`).
- Filtering in `setAutoTrapezoid` (`:459-521`): the last applied values are re-read from
  `persist.trapezoid.acc.current.{x,y}degree` and the ToF value (`:460-462`). For each axis, when
  `|newAngle - lastApplied| >= threshold`, a counter is incremented and the raw angles are
  accumulated; when the counter reaches `mStableNum` the average is committed and persisted
  (`:463-509`). If the delta drops below the threshold the counter and accumulator are reset
  (`:481-484`, `:506-509`). Thresholds/stability: Y uses `persist.sensor.angle.threshold`
  (default 3) and `persist.sensor.angle.stablenum` (default 4) (`:253-254`); X uses hardcoded
  `mThreshold = 3`, `mStableNum = 4` (`:246-247`).
- X dead zone: a committed X value in `[-2, 2]` is snapped to `0` (`:497-499`). The Y axis has no
  dead zone.
- Apply: when either axis reports `bChanged`, both flags are cleared and
  `SetTrapezoid.setAutoKeyStone(this.aCurDegree)` is called (`:511-520`), i.e. X and Y are applied
  together even if only one changed.
- `SetTrapezoid.setAutoKeyStone(int[3])` (`SetTrapezoid.java:290-314`): zeroes all eight
  `persist.cus.keystone.*` (`:291-298`), reads zoom (`:299`), sets rotation to `accelAngle[0]` only
  if `persist.keystone.ro.correct` is true, else `0` (`:300`), wraps the Y angle into `(-90, 90)`
  (`:303-309`: `>55 && <=90` → `-90`, `< -55 && >= -90` → `+90`), calls
  `setzoomrotate(zoom, rotation, accelAngle[2] /*horizontal = ToF z*/, wrappedAccelY /*vertical*/)`
  (`:310`) and then writes `persist.keystone.rotation/horizontal/vertical.degree` (`:311-313`).
- Angle derivation: `getAccelAngle` computes three tilt angles as
  `atan( v[i] / sqrt(v[j]² + v[k]²) )` in degrees, cast to `int` (`ProjectorService.java:343-351`).
  The input vector is the average of the accelerometer ring buffer after per-axis offset removal:
  the sum runs over `mAccBuf.length` samples (`:312-321`) but the division uses
  `mAcctmpoffset.length` (`:325-327`) — buffer sizes are `96` vs `100` (`stk83xx`) or `9` vs `50`
  (other sensors), set in `initTrapezoidParame:287-295`; the smali confirms the loops are ordinary
  nested loops and the divisor is indeed the other array (`ProjectorService.smali:1451-1526`).
- Calibration (`vendor.jm.calibration.sensor`, set by menu item 5): averages `mAcctmpoffset.length`
  samples and stores them via `mTvSystemManager.setEnv("acc_{x,y,z}angle_offset", …)`
  (`ProjectorService.java:353-419`), then subtracts them from every sample (`:412-414`).

### O8. UI wiring details

- `ProjectionSettingActivity.setAutoTrapezoid(Boolean)` hides menu items 3, 4 and 5 when auto is on
  and shows them when off (`ProjectionSettingActivity.java:43-53`), so manual keystone entry points
  are unavailable while auto is enabled; `refreshUI(2)` re-applies that visibility after a toggle
  (`:121-124`).
- `AngleActivity` is a pure D-pad screen: `onKeyDown` maps `19/20/21/22` to the current state's
  `onUp/onDown/onLeft/onRight` and `23/66` to `onCenter()`, which cycles
  `lt → rt → rb → lb → lt` (`AngleActivity.java:29-32, 131-134, 228-231, 325-328, 444-476`);
  it sizes its views from `ScreenUtils.getAppScreenWidth/Height` (`:504-527`).
- View ids used for feedback: `arrow_keys_image`, `top_line`, `bottom_line`, `left_line`,
  `right_line` (`ManuelCorrectionActivity.java:51-56`); `zoom_correction_frame_in/out`
  (`ZoomActivity.java:39-40`); `activity_manuel_correction.xml:5-10`,
  `activity_zoomscreen.xml:5-10`.
- `RemoteControllerView` renders a round D-pad, converts key 23 repeats into `centerLongPress`
  (`RemoteControllerView.java:222-286`) and click gestures through `remoteClickAction`
  (`:311-342`); it calls back into `TCorrectionActivity` (`:411-417`), where
  `centerOkClick` advances the edited column and re-writes the parcel
  (`TCorrectionActivity.java:102-110`) and `centerLongPress` resets when pressed twice within 2 s
  (`:141-147`).
- `TCorrectionActivity` displays the four corners as A/B/C/D with x/y text views
  (`TCorrectionActivity.java:41-48, 207-248`).
- Every activity is exported in the manifest; only `ProjectionSettingActivity` has the `MAIN`
  action (`AndroidManifest.xml:22-31`).

## Inferences

1. **Property unit meaning.** `persist.cus.keystone.*` is an offset in a 1000-unit canvas: the
   centering step uses `500` (`SetTrapezoid.java:37-52`), the output adds/subtracts `500`
   (`:91-98`) and the parcel multiplies by `0.001` (`:185-192`). So one property unit ≈ 0.1 % of
   the frame width/height; the largest values reachable from the UI (`210`) are ≈21 % offsets.
2. **Sign convention is lost twice.** `writeParcelToFlinger` transmits `|value|*0.001`
   (`SetTrapezoid.java:185-192`) and `TCorrectionActivity` stores `Math.abs(...)`
   (`TCorrectionActivity.java:444-451`). Consequence: the direction of a correction cannot be
   recovered from `persist.display.keystone_*`; it is inferred by SurfaceFlinger from the slot order
   (`LB, LT, RT, RB`). For the AX/BX corners (`-200 … 0`, `TCorrectionActivity.java:326, 331,
   385, 390`) the sign round trip is asymmetric, so re-entering `TCorrectionActivity` after a
   negative correction starts from a positive value.
3. **Format mismatch on the same property.** `SetTrapezoid` writes `persist.display.keystone_*` as
   float strings (`String.valueOf(float)`, `:195-202`), while `TCorrectionActivity` writes the same
   keys as integer strings (`Integer.toString`, `:444-451`) and *reads* them with
   `SystemProperties.getInt` (`:271-278`). A float-formatted value such as `"531.25"` is not a valid
   integer for `getInt`, so those reads fall back to the default `0`; only values previously written
   by `TCorrectionActivity` parse cleanly. The two writers also store different quantities for the
   same key (transformed canvas offset ≈0…1000 vs. raw correction step ≤200).
4. **`rotation.degree` is effectively dead.** Within this APK, `setKeyStoneParame(9, …)` and
   `getKeyStoneParame(9)` have no callers (grep over `work\jadx-src\sources`), and `setAutoKeyStone`
   only copies `accelAngle[0]` into it when `persist.keystone.ro.correct` is true
   (`SetTrapezoid.java:300`), a property nothing in the APK ever writes. So rotation is always `0`
   in the auto path and can only change if an external component sets that property.
5. **Zoom couples into keystone strength and aspect.** The vertical factor contains
   `(100 - zoom)` (`setzoomrotate:150`) and the aspect override divides by `f3`, which itself
   contains `(1 - zoom/100) * 1.4|1.7` (`:160`). Changing zoom therefore also changes the applied
   trapezoid, even though the stored `persist.cus.keystone.*` values do not change — observed in
   code; the resulting visual behaviour is not measured here.
6. **Auto-keystone overwrites manual corners irreversibly.** `setAutoKeyStone` zeroes all eight
   `persist.cus.keystone.*` before computing (`SetTrapezoid.java:291-298`) and no copy is kept;
   the manual editors are hidden while auto is on (`ProjectionSettingActivity.java:43-53`). Turning
   auto off therefore does not restore the previous manual trapezoid.
7. **No re-application at boot by this app.** `ProjectorService.onCreate` calls
   `initTrapezoidParame()` (`ProjectorService.java:132`), which only reads sensor configuration
   (`:241-296`); neither `setzoomrotate` nor `writeParcelToFlinger` is called there, and
   `BootBroadcastReceiver` is an empty no-op (`BootBroadcastReceiver.java:10-12`). With
   `android:persistent="true"` and `BaseApplication` starting the service
   (`AndroidManifest.xml:21`, `BaseApplication.java:10-15`) the geometry is re-applied only when the
   accelerometer path fires (auto mode on) — not from the persisted corner values. Whether
   SurfaceFlinger itself restores its state on boot is outside the APK.
8. **The aspect override changes meaning with rotation.** `fArr[3] = fArr[2]*16/f` (and `fArr[5]`)
   uses `fArr[2]`/`fArr[4]`, the *x* of the top corners, as the argument of a line
   (`SetTrapezoid.java:99-105`). Since `x' = x*c + y*s` includes the rotation term, the override
   depends on `rotation.degree` even though it comes after the scaling steps. With the defaults
   (`fArr[2] == fArr[4] == 0`) the override is a no-op.
9. **High-frequency, non-coalesced writes.** Each corner key press performs two `setKeyStoneParame`
   calls (`AngleActivity.java:25-26`, etc.), each of which does 1 write + 4 reads + a full transform
   + a blocking `transact(1050)` + 8 writes (`SetTrapezoid.java:244-287`, `:177-209`), and each
   D-pad repeat triggers another round (`ManuelCorrectionActivity.java:76-132`). Because the writes
   are synchronous, this is one blocking binder round trip to SurfaceFlinger plus nine property
   operations per axis step — inferred to be the dominant cost while holding a key.
10. **Auto-keystone thresholds are asymmetric by construction.** Y is configurable through
    `persist.sensor.angle.threshold` / `persist.sensor.angle.stablenum`
    (`ProjectorService.java:253-254`) while X is fixed at `3` / `4` (`:246-247`); the X axis is also
    the only one with a dead zone (`:497-499`). The `SensorData.mDegreeMax = 60` field (`:256`) is
    assigned but never read, so it does not clamp anything.
11. **The accelerometer average is scaled by the wrong divisor**, `mAcctmpoffset.length` instead of
    `mAccBuf.length` (`ProjectorService.java:312-327`; smali `:1451-1526`). For sensors whose name
    does not contain `stk83xx` the ratio is `9/50`, so the averaged vector is ≈0.18× the real one;
    since `getAccelAngle` uses ratios of components, the *magnitude* scales out of the `atan`, but
    `getCalibrationData`'s offset subtraction and `mTvSystemManager` values are affected. The
    practical impact on the applied angle is therefore inferred to be small for the angle itself,
    but real for calibration.
12. **`persist.display.keystone_*` is not re-applied at startup by anything in this APK except the
    legacy editor**, which reads them only to seed its own on-screen numbers
    (`TCorrectionActivity.java:271-279`). The key is best understood as a persisted mirror of the
    last geometry pushed to SurfaceFlinger, in two mutually incompatible formats (inference 3).

## Unknowns

1. The semantics of SurfaceFlinger transaction code `1050` on this SoC build (argument order,
   coordinate origin, whether values are normalized, whether a 9th parameter exists). It is not in
   AOSP and the framework side of the device is not part of the APK.
2. Who writes `persist.trapezoid.tof.current.zdegree` (the ToF/time-of-flight Z angle consumed by
   `setAutoTrapezoid`/`setforceAutoTrapezoid`), and its unit/range/update rate. Inside this APK it is
   read only (`ProjectorService.java:448, 462`).
3. Who may write `persist.keystone.ro.correct`; nothing here does, so the rotation branch of
   auto-keystone is unreachable through this app.
4. The real accelerometer sensor name resolved from `/sys/class/input/input3/name`
   (`ProjectorService.java:287-295`) on the target device, and hence which buffer sizes
   (96/100 vs 9/50) are actually in effect.
5. The exact pixel/panel geometry assumed by the `500`/`1000` canvas and by the `16/f` aspect
   override (`SetTrapezoid.java:37-105`) — no panel resolution is hard-coded in this APK.
6. Whether the `int` cast in `getAccelAngle` (`ProjectorService.java:344-346`) or the ±90 wrap in
   `setAutoKeyStone` (`:303-309`) is reached in practice for the device's mounting angles.
7. Whether SurfaceFlinger persists or restores its own keystone state across reboot, which would
   explain the absence of a boot re-application in this app (inference 7).
8. Whether image quality (e.g. black borders or clipping) is acceptable at the maximum reachable
   values; nothing was exercised on hardware.
9. Which other system components read `persist.display.keystone_*` / `persist.keystone.*` (e.g. a
   settings UI or the display HAL). Within this APK, `persist.display.keystone_*` has exactly one
   reader (`TCorrectionActivity.initData`) and the eight `persist.cus.keystone.*` are read only by
   `SetTrapezoid`.

## Change candidates

Each item names the exact method a clone would modify; all are minimal, behaviour-scoped edits.

1. **Unify the `persist.display.keystone_*` format.**
   `SetTrapezoid.writeParcelToFlinger` (`SetTrapezoid.java:195-202`) writes
   `String.valueOf(float)`; switch it to the same integer form used by
   `TCorrectionActivity.updateKeystoneProperties` (`TCorrectionActivity.java:443-452`), or change
   `TCorrectionActivity.initData` (`TCorrectionActivity.java:271-278`) to read with
   `SystemProperties.getFloat`. Restores the int round trip that `getInt` currently breaks
   (inference 3).
2. **Make the corner step adjustable.**
   In `AngleActivity`'s four state `update()` methods (`AngleActivity.java:24-27, 126-129,
   223-226, 320-323`) the property value is `uiValue * 3`. Replacing the `3` with a single named
   constant (or wiring it to a new integer menu item) gives a finer 1-unit step, which is what the
   property granularity already supports because `setKeyStoneParame` stores raw ints.
3. **Publish the clamp limits as configuration.**
   The limits live in three unrelated places: `ManuelCorrectionActivity.onKeyDown`
   (±40, `ManuelCorrectionActivity.java:84, 95, 106, 117`), `ZoomActivity.setZoomBig/setZoomSmall`
   (50…100, `ZoomActivity.java:98-113`) and each `AngleActivity` state (0…70,
   `AngleActivity.java:36, 48, 60, 72`). Because the transform caps the correction at
   `(100-|h|)/100 = 0.6` at ±40 (`SetTrapezoid.setzoomrotate:149`), raising the limit is the direct
   way to get a stronger keystone; lowering it restricts the maximum distortion.
4. **Resolve the sign-convention conflict for the top/right corners.**
   `AngleActivity` only produces `0…210` for every corner (`AngleActivity.java:25-26, 127-128,
   224-225, 321-322`) while `TCorrectionActivity.checkValidValue` expects `-200…0` for
   `ltx/lty/rtx/rbx` (`TCorrectionActivity.java:326, 331, 385, 390`). Picking one convention in the
   producers (or negating in one `update()`) removes the ambiguity that `Math.abs` then hides.
5. **Preserve the manual trapezoid when auto is enabled.**
   `SetTrapezoid.setAutoKeyStone` (`SetTrapezoid.java:290-314`) zeroes the eight
   `persist.cus.keystone.*` (`:291-298`) with no backup, and
   `ProjectionSettingActivity.setAutoTrapezoid` (`ProjectionSettingActivity.java:43-53`) hides the
   manual editors. A minimal fix is to save them into one differently named property inside
   `setAutoKeyStone` and restore them from `ProjectionSettingActivity.itemClick` (`:131-135`) when
   auto is switched off.
6. **Re-apply the stored geometry at service start.**
   `ProjectorService.initTrapezoidParame` (`ProjectorService.java:241-296`) reads configuration but
   never calls `setzoomrotate`; adding a single
   `SetTrapezoid.setKeyStoneParame(8, getKeyStoneParame(8))`-style re-apply (or a direct
   `setzoomrotate` using the four persisted degrees) makes the boot path independent of
   SurfaceFlinger's own persistence (inference 7, unknown 7).
7. **Align the accelerometer buffer and divisor.**
   `ProjectorService.getAccelerometer` (`ProjectorService.java:312-327`, smali `:1451-1526`) divides
   by `mAcctmpoffset.length` while summing `mAccBuf.length` samples. Dividing by
   `this.mAccBuf.length` (or allocating both arrays with the same size in
   `initTrapezoidParame`, `ProjectorService.java:287-295`) yields a true mean.
8. **Make the X-axis auto thresholds symmetric with Y.**
   `ProjectorService.initTrapezoidParame` hardcodes X (`.mThreshold = 3`, `.mStableNum = 4`,
   `ProjectorService.java:246-247`) while Y is property-driven (`:253-254`). Reusing the same two
   properties for `mAccX` (or adding `persist.sensor.angle.xthreshold`/`xstablenum`) makes the
   hysteresis tunable per axis; the X dead-zone constant `-2…2` at `:497-499` is the third knob.
9. **Keep the display properties in sync even when SurfaceFlinger is unreachable.**
   In `SetTrapezoid.writeParcelToFlinger` the eight `SystemProperties.set` calls sit inside the
   `if (mSurfaceFlinger != null)` branch (`SetTrapezoid.java:182-204`); moving them after the
   `try/catch` makes the persisted mirror reflect the requested geometry regardless of the binder
   outcome.
10. **Clamp the transform factors.**
    `SetTrapezoid.matrix_transform` clamps nothing, and `setzoomrotate` passes `dAbs2`/`dAbs3`/`f3`
    through unchecked (`SetTrapezoid.java:148-173`); clamping `d`, `d2` and the `16/f3` slope to
    their reachable ranges inside `matrix_transform` (`:69-105`) bounds the emitted corner values,
    which is the cheapest guard against a future caller passing an out-of-range degree (the
    activities clamp, `setKeyStoneParame` does not — observation O6).
11. **Expose rotation.**
    `setKeyStoneParame(9, …)` / `persist.keystone.rotation.degree` exists but no UI calls it
    (inference 4). A minimal addition is one extra `ManuelCorrectionActivity` key branch
    (`ManuelCorrectionActivity.java:76-132`) that calls `SetTrapezoid.setKeyStoneParame(9, …)`,
    which the transform already consumes (`SetTrapezoid.java:282`).
