# Zoom, focus and motor control

## Scope

This document describes how `TCorrectionJM.apk` (package `com.softwinner.tcorrection`) implements three user-visible concerns:

1. **Zoom** — the `Zoom in/out` menu entry, its activity, how the value is computed, clamped, persisted and finally pushed to the display pipeline.
2. **Focus** — everything named "focus" in the app: the on-screen focusing overlay shown while the motor moves, and the related drawables.
3. **Motor control** — every read and write to `/sys/devices/platform/motor0/*` and `/sys/devices/platform/motor_limiter/*`, including values, sequences, direction, timing, threading and error handling.

Out of scope: keystone corner correction itself (documented separately), sensor/accelerometer math, HDCP, USB config update and the general UI framework, except where they feed zoom or motor behaviour.

Constraints of this analysis: static analysis only, performed on the pre-decoded trees already present in the repository (`work\decoded` from apktool, `work\jadx-src` from jadx). No device, no `adb`, no network, no rebuilding. Only English.

## Evidence

All line numbers below are 1-based and refer to the files as present in the repository.

### E1 — Motor logic and threading

`work\jadx-src\sources\com\softwinner\tcorrection\motoctrl\MotorCtrl.java` (184 lines total)

- `MotorCtrl(Context)` constructor, lines 24-39: reads tunables and starts a thread.
  - L25-27: field defaults `Motorliniter1 = 0`, `Motorliniter = 1`, `LiniterLevel = 0`.
  - L28: `bDcMotor = false`.
  - L29: `Motorliniter1 = SystemProperties.getInt("persist.sys.motor.liniter1", 0)`.
  - L30: `Motorliniter = SystemProperties.getInt("persist.sys.motor.liniter", 1)`.
  - L31: `LiniterLevel = SystemProperties.getInt("persist.sys.motor.liniter.level", 0)`.
  - L32-34: if `SystemProperties.get("persist.cus.motor.mode")` equals `"DC"` then `bDcMotor = true`.
  - L35-38: `new Thread(new MotorProcess())`, `setPriority(10)`, `start()`.
- `MotorProcess.run()`, lines 46-113: `while (true)` loop. The whole status machine is gated by `if (bThreadRun)` (L48). `Thread.sleep(40L)` at L108, inside `try`/`catch (InterruptedException)` that rethrows as `RuntimeException` (L109-111).
  - Status `0` (stop), L50-55: writes `Util.Write("/sys/devices/platform/motor0/motor_ctrl", MotorStatus + ",1")` → literal `"0,1"`; on failure logs `"Write Fail, patch: /sys/devices/platform/motor0/motor_ctrl"` (L52); sets `bfirstflag = false`; sets `bThreadRun = false`.
  - Status `1` (forward), L56-76: calls `CheckMotorLiniter(1)` (L57). If `LiniterFF`: `MotorStatus = 0`, `bThreadRun = false`, write `"0,1"` (L62). Else: if `bfirstflag` write `MotorStatus + ",1"` → `"1,1"` (L68); then if `(Motorliniter1 == 0 || bAutoStates) && Util.Read(".../motor_ctrl") == 0` → `MotorStatus = 0`, `bThreadRun = false` (L72-75).
  - Status `2` (reverse), L77-101: calls `CheckMotorLiniter(2)` (L78). If `LiniterFR`: `MotorStatus = 0` (L81), write `"0,0"` (L82), then if `Util.Read(".../motor_step") != 0` write `".../motor_step" = "0"` (L85-87); then if `bAutoStates`: `MotorStatus = 1` and write `"1," + MotorPosCount` (L88-92) else `bThreadRun = false` (L94). Else if `bfirstflag`: write `MotorStatus + ",1"` → `"2,1"` (L98).
  - L103-105: `if (MotorStatus == 0)` set `SystemProperties.set("persist.cus.motor.current.step", String.valueOf(Util.Read(".../motor_step")))`.
- `CheckMotorLiniter(int)`, lines 116-161:
  - L118: if `ro.jm.board.name` equals `"ZL016"`, read `Util.Read("/sys/devices/platform/motor_limiter/motor_limiter")` (L119); on `-1` use `~LiniterLevel` (L120-122); compare against `preGpioLevel` (L123); if equal and `i == 2` set `LiniterFR = true` (L130), else `LiniterFF = true` (L134).
  - L141-145: if `Motorliniter == 0`, both limiters false and return.
  - L146: `str = ".../motor_limiter1"`. L147-148: if `Motorliniter1 > 0` then `str = (i != 2) ? ".../motor_limiter1" : ".../motor_limiter"`. L149-152: else if `i != 2` set `LiniterFF = false` and return.
  - L153-160: `Util.Read(str) != LiniterLevel` → both false; else if `i == 2` → `LiniterFR = true`; else → `LiniterFF = true`.
- `SetMotorStatus(int)`, lines 163-175: sets `bAutoStates = false` (L164), `MotorStatus = i` (L165). If `bDcMotor` (L166-172): writes `motor_ctrl = MotorStatus + ",1"` synchronously and returns, without any thread use. Otherwise sets `bThreadRun = true` (L173) and `bfirstflag = true` (L174).
- `GetMotorStatus()`, lines 177-179: returns `MotorStatus`.
- `exitThread()`, lines 181-183: only sets `mThread = null`; does not interrupt or stop the loop.
- Fields never assigned after initialisation: `MotorPosCount` (L18, only read at L90) and `mThread` (L14, assigned L36 and nulled L182).

Smali confirmation: `work\decoded\smali\com\softwinner\tcorrection\motoctrl\MotorCtrl$MotorProcess.smali` — `Thread.sleep(0x28)` at L409-413 (40 decimal), `persist.cus.motor.current.step` at L404-406, `motor_step` string at L67, `motor_ctrl` string at L75, `"0,0"` at L107, `"0,1"` at L251, `"1,"` at L152.

### E2 — File I/O primitives

`work\jadx-src\sources\com\softwinner\tcorrection\util\Util.java`

- `Util.Write(String, String)`, L51-61: opens `new RandomAccessFile(str, "rw")`, writes `str2.getBytes()`, closes, returns `true`; on `IOException` prints stack trace and returns `false`. **No newline is appended.**
- `Util.Read(String)`, L90-105: opens `new RandomAccessFile(str, "r")`, reads into an 8-byte buffer and does `Integer.parseInt(new String(bArr, 0, randomAccessFile.read(bArr) - 1))` (L95). Returns `-1` on `IOException` or `NumberFormatException` (L92, L98-104). The `- 1` discards the last byte read (assumes a trailing newline).
- `Util.ReadStr(String)`, L63-88: same shape as `Read` but returns a `String`; on failure returns `""`.
- No JNI, no `ioctl`, no `FileDescriptor` usage: motor access is plain `RandomAccessFile` file I/O.

### E3 — Motor entry point and overlay

`work\jadx-src\sources\com\softwinner\tcorrection\service\ProjectorService.java`

- L54: field `private MotorCtrl mMotorCtrl`. L131: `this.mMotorCtrl = new MotorCtrl(this.mContext)` inside `onCreate()`. L177: `this.mMotorCtrl.exitThread()` inside `onDestroy()`.
- L63-64: `mMotorCtlHandler = new MotorCtlHandler(this)` and `mMessenger = new Messenger(mMotorCtlHandler)`.
- L151-154: `onBind(Intent)` returns `this.mMessenger.getBinder()`.
- `MotorCtlHandler.handleMessage(Message)`, L198-228, dispatching on `message.what`:
  - `0` (L202-209): remove pending `3` messages, `SetMotorStatusFunction(0)`, then `FullScreenTouchDisableFloatWindow...stopAnimation()` and `.remove()`.
  - `1` or `2` (L211-214): `FullScreenTouchDisableFloatWindow...show()`, `SetMotorStatusFunction(message.what)`, `sendEmptyMessageDelayed(3, 10L)` (first poll 10 ms later).
  - `3` (L216-225): `GetMotorStatusFunction()`; if `0` stop animation, else `setRotation(status)`; then `sendEmptyMessageDelayed(3, 50L)` (poll every 50 ms).
- L232-234: `SetMotorStatusFunction(int i)` → `mMotorCtrl.SetMotorStatus(i)`.
- L237-239: `GetMotorStatusFunction()` → `mMotorCtrl.GetMotorStatus()`.

`work\decoded\AndroidManifest.xml`
- L2: `android:sharedUserId="android.uid.system"`.
- L21: `android:persistent="true"`.
- L32: `<service android:exported="true" android:name="com.softwinner.tcorrection.service.ProjectorService" android:process="com.softwinner.tcorrection.ProjectorService"/>`.

`work\jadx-src\sources\com\softwinner\tcorrection\focusanim\FullScreenTouchDisableFloatWindow.java`
- L11: `ANIMATION_DURATION = 900`.
- L26-32: `create()` sets `mViewMode = 2`, inflates `R.layout.main_layout_float_full_screen_touch_disable`, keeps `bgImg = findViewById(R.id.bgImg)`.
- L34-39: `stopAnimation()` cancels `bgAnim` if non-null.
- L41-54: `setRotation(int i)` cancels prior animation, builds `ObjectAnimator.ofFloat(bgImg, "rotation", {current, current + (i == 1 ? 360 : -360)})`, duration `ANIMATION_DURATION`, `setRepeatCount(-1)`, start.
- L56-61: `getInstance(Context)` singleton.

`work\jadx-src\sources\com\softwinner\tcorrection\focusanim\AbsFloatBase.java`
- L24: main-looper `Handler`. L32-34, L38-51: forces the `SYSTEM_ALERT_WINDOW` app-op on when `Settings.canDrawOverlays` is false. L57-77: `show()` adds the view; L79-92: `remove()`. L116-138: window type `2038`, full-screen flags when `mViewMode == 2`.

`work\decoded\res\layout\main_layout_float_full_screen_touch_disable.xml`
- L4: `ImageView @id/bgImg`, background `@drawable/focusing_compass_bg`, size `@dimen/focus_anim_img_size`.
- L5: `ImageView @id/fgImg`, `android:src="@drawable/focusing_compass_jm"`.

### E4 — Zoom UI and value flow

`work\jadx-src\sources\com\softwinner\tcorrection\projection\ZoomActivity.java` (141 lines)

- L22: `private int zoompercent = 100;`.
- L27: `setContentView(R.layout.activity_zoomscreen)`.
- L32-35: `onResume()` sets `zoompercent = SetTrapezoid.getKeyStoneParame(8)`.
- L37-50: `initView()` binds `arrow_keys_image`, `zoom_correction_frame_out`, `zoom_correction_frame_in`, `tv_tip`; tip text from `R.string.tip_manuel_option`.
- L60-95: `onKeyDown(int, KeyEvent)`.
  - L62: `if (i != 82)` — keycode 82 is `KEYCODE_MENU`.
  - L64-68: key `19` (up) → arrow `arrow_keys_up`, `setZoomBig()`, show `outLine`.
  - L70-74: key `20` (down) → `arrow_keys_down`, `setZoomSmall()`, show `inLine`.
  - L76-80: key `21` (left) → `arrow_keys_left`, `setZoomSmall()`, show `inLine`.
  - L82-86: key `22` (right) → `arrow_keys_right`, `setZoomBig()`, show `outLine`.
  - L90-94: key `82` → `arrowKeysImage.invalidate()`, `zoompercent = 100`, `SetTrapezoid.setKeyStoneParame(8, 100)`, `return true`.
- L97-104: `setZoomBig()` — `if (zoompercent < 100) { zoompercent = zoompercent + 1; setKeyStoneParame(8, zoompercent); }`.
- L106-114: `setZoomSmall()` — `if (50 < zoompercent) { zoompercent = zoompercent - 1; setKeyStoneParame(8, zoompercent); }`.
- L116-130: `onKeyUp` hides both frames and restores `arrow_keys_normal`.

`work\jadx-src\sources\com\softwinner\tcorrection\projection\ProjectionSettingActivity.java`
- L95-96: menu row index `1` starts `ZoomActivity` via `Util.startActivityByIntent`.
- L101-103: index `5` sets `vendor.jm.calibration.sensor = "true"` (sensor calibration, not zoom).

`work\decoded\res\values\arrays.xml`
- L11-16: menu labels `Projection Mode`, `Zoom in/out`, `Auto Trapezoid`, `Fast Keystone Correction`, `Corner Correction`, `Projection Horizontal calibration` (the row that launches `ZoomActivity` is `Zoom in/out`, index 1).
- L4-8: projection-mode labels `Auto`, `Front-Desktop`, `Rear-Desktop`, `Front-Ceiling`, `Rear-Ceiling`.

`work\decoded\AndroidManifest.xml`
- L30: `<activity android:exported="true" android:name="com.softwinner.tcorrection.projection.ZoomActivity" android:theme="@style/Theme.Settings2"/>`.

### E5 — Zoom persistence and display write

`work\jadx-src\sources\com\softwinner\tcorrection\p000trapezoid\SetTrapezoid.java`

- `getKeyStoneParame(int)`, L211-240. Index `8` → `SystemProperties.getInt("persist.keystone.zoom.percent", 100)` (L229-230). Other indices: `0..7` = `persist.cus.keystone.lbx/lby/ltx/lty/rbx/rby/rtx/rty` (default `0`); `9` = `persist.keystone.rotation.degree` (default `0`); `10` = `persist.keystone.horizontal.degree` (default `0`); `11` = `persist.keystone.vertical.degree` (default `0`); default → `0` (L237-238).
- `setKeyStoneParame(int, int)`, L242-288. Writes the corresponding property for the given index (index `8` → property `persist.keystone.zoom.percent`, L268-270). Then L281-286 recomputes the four values for the pipeline: `i3 = (i == 8) ? i2 : getKeyStoneParame(8)`, `i4 = (i == 9) ? i2 : rotation`, `i5 = (i == 10) ? i2 : horizontal`, and `i2 = (i != 11) ? vertical : i2`. L287: `setzoomrotate(i3, i4, i5, i2)`. So every keystone change re-applies the stored zoom.
- `setzoomrotate(int zoom, int rotation, int horizontal, int vertical)`, L108-175:
  - L117-147: model/geometry constants selected by `ro.jm.model.name == "PRO"` and by `Math.abs(vertical)` thresholds (`48`, `43`, `33`, `25`/`19`), choosing `dAbs` and `f`, plus `d` (`0.0055` for PRO, `0.0044` otherwise).
  - L148: `double d6 = ((double) zoom) * 0.01d;` → zoom 100 → `1.0`, zoom 50 → `0.5`.
  - L149: `dAbs2 = (100 - |horizontal|) * 0.01`.
  - L150: `dAbs3 = (100 - (|vertical| * (dAbs - (d * (100 - zoom))))) * 0.01`.
  - L151-159: `d3 = 1.0 - d6`, `d4 = 1.4` (PRO) or `1.7`.
  - L160: `f3 = f * ((d3 * d4) + 1.0)`.
  - L162-168: rotation matrix from `-rotation` degrees.
  - L169-172: matrix scaled by `d6` — this is where zoom enters as a linear scale.
  - L173: `matrix_transform(dArr2, dAbs2, dAbs3, f3, horizontal, vertical, fArr)`.
  - L174: `writeParcelToFlinger(fArr)`.
- `matrix_transform(...)`, L25-106: reads the eight `persist.cus.keystone.*` corner values (L28-36), centres them by 500 (L37-52), applies the scaled rotation and the per-corner horizontal/vertical correction (L53-90), and writes to `fArr[0..7]` (L91-105).
- `writeParcelToFlinger(float[])`, L177-209: lazily gets `ServiceManager.getService("SurfaceFlinger")` (L179-181), builds a `Parcel` with interface token `"android.ui.ISurfaceComposer"` (L184) and eight `Math.abs(...)*0.001` floats (L185-192), calls `mSurfaceFlinger.transact(1050, parcelObtain, null, 0)` (L193), then persists the eight results as `persist.display.keystone_lbx/lby/ltx/lty/rtx/rty/rbx/rby` (L195-202). On any `Exception` logs `"error talk with surfaceflinger service"` (L207).
- `setAutoKeyStone(int[])`, L290-314: zeroes the eight `persist.cus.keystone.*` properties (L291-298), reads the stored zoom (L299), optionally uses `iArr[0]` as rotation if `persist.keystone.ro.correct` is true (L300), normalises `iArr[1]` across the ±90 boundary (L303-309), calls `setzoomrotate(zoom, rotation, horizontal, vertical)` (L310) and writes back `persist.keystone.rotation/horizontal/vertical.degree` (L311-313).
- `resetKeyStone()`, L316-334: writes a zero float array to the pipeline (L321) and sets all `persist.cus.keystone.*` to `"0"` (L322-329) plus `persist.keystone.zoom.percent = "100"` and the three degree properties to `"0"` (L330-333).

### E6 — Focus-related resources and their usage

- `work\jadx-src\sources\com\softwinner\tcorrection\R.java` L2416-2424 declares `focus_compass`, `focus_compass_bg`, `focus_jm`, `focus_normal`, `focus_press`, `focus_select`, `focusing_compass`, `focusing_compass_bg`, `focusing_compass_jm` (drawable ids `0x7f08007e`-`0x7f080086`).
- `work\decoded\res\values\public.xml` L2391-2399 declares the same nine drawables.
- `work\decoded\res\layout\main_layout_float_full_screen_touch_disable.xml` L4-5 uses `focusing_compass_bg` and `focusing_compass_jm`.
- `work\decoded\res\drawable\main_list_selector.xml` L4-6 uses `focus_normal`, `focus_select`, `focus_press` as list-row focused/pressed states (Android view focus, unrelated to motor focus).
- `work\decoded\original\META-INF\MANIFEST.MF` L1020-1044 lists the nine drawable PNGs (`focus_compass.png`, `focus_compass_bg.png`, `focus_jm.png`, `focus_normal.9.png`, `focus_press.9.png`, `focus_select.9.png`, `focusing_compass.png`, `focusing_compass_bg.png`, `focusing_compass_jm.png`).

### E7 — Absence of native code

- No `work\decoded\lib` directory exists; `glob` for `work/decoded/lib/**` returns no files.
- The only `.so` files anywhere on disk are under `tools\build-tools\renderscript\...` (Android SDK toolchain, unrelated to the APK).
- `work\decoded\original\META-INF\MANIFEST.MF` contains no `lib/` entries.
- `grep` over `work\jadx-src\sources\com\softwinner\tcorrection` finds no `System.loadLibrary`, no `native` method declaration and no `JNI` reference for motor control.

### E8 — Call sites

- `grep` for `MotorCtrl|SetMotorStatus|GetMotorStatus` over `work\jadx-src\sources\com\softwinner\tcorrection` matches only `ProjectorService.java` and `MotorCtrl.java`. `SetMotorStatusFunction` is `private` and is reached only from `MotorCtlHandler.handleMessage` (L206, L213). No in-APK component sends messages to the service.
- `grep` for `setKeyStoneParame` / `getKeyStoneParame` shows zoom index `8` used only by `ZoomActivity.java` (L34, L93, L102, L112); other indices are used by `AngleActivity.java` (corner/edge) and `ManuelCorrectionActivity.java` (horizontal/vertical degrees).

## Observations

Each observation states only what the evidence above shows.

### Zoom

1. The zoom value is a single integer persisted in the system property `persist.keystone.zoom.percent`, read with default `100` and written verbatim as a decimal string (E5: `SetTrapezoid.java` L229-230, L268-270).
2. The zoom UI has exactly one adjustment step of `1` per key press: increment only while `zoompercent < 100`, decrement only while `50 < zoompercent` (E4: `ZoomActivity.java` L97-114). The effective range enforced by the UI is therefore `51..100` inclusive for decrement/increment boundaries, i.e. the value never leaves `50..100`.
3. The MENU key (`82`) resets zoom to `100` and immediately writes it (E4: `ZoomActivity.java` L90-94).
4. The value is re-read from the property every time the activity resumes, so the activity's local field is only a cache of the property (E4: `ZoomActivity.java` L32-35).
5. Four arrow keys map to two actions: `19`/`22` → zoom bigger, `20`/`21` → zoom smaller (E4: `ZoomActivity.java` L64-86). Only visual arrow icons and frame outlines differ between the pairs.
6. Every zoom change re-applies all keystone parameters, because `setKeyStoneParame` always recomputes and calls `setzoomrotate` (E5: `SetTrapezoid.java` L281-287).
7. The zoom integer is converted to a linear scale by `zoom * 0.01`, so `50` → `0.5` and `100` → `1.0` (E5: `SetTrapezoid.java` L148, L169-172).
8. The zoom scale multiplies a rotation matrix whose other terms depend on the current vertical and horizontal correction angles and on `ro.jm.model.name` (E5: `SetTrapezoid.java` L117-160).
9. The resulting eight normalised corner coordinates are sent to SurfaceFlinger through transact code `1050` on the `android.ui.ISurfaceComposer` interface and are then mirrored into `persist.display.keystone_*` properties (E5: `SetTrapezoid.java` L177-202).
10. The eight values are written as `Math.abs(...) * 0.001`, so sign information is dropped before transmission (E5: `SetTrapezoid.java` L185-192).
11. `resetKeyStone()` restores zoom to `100` (E5: `SetTrapezoid.java` L330). `AngleActivity` calls `resetKeyStone()` (E8 grep: `AngleActivity.java` L470).
12. The zoom UI never reads, writes or otherwise touches the motor or any `/sys` node (E4, E5, E8).

### Focus

13. The app has no optical-focus control: no `/sys` path for focus exists in the code, and no `focus`-named system property is read or written (E6, E8; no match for focus paths or properties in `grep` over the sources).
14. "Focus" in this app is (a) the drawable family used by generic list-row focus states, and (b) the rotating overlay shown while the motor moves (E6).
15. `focus_jm.png`, `focus_compass.png`, `focus_compass_bg.png` and `focusing_compass.png` are declared in `R.java`/`public.xml` and shipped in the APK but are not referenced by any layout or Java source (E6). The overlay layout uses `focusing_compass_bg` and `focusing_compass_jm`; the list selector uses `focus_normal`, `focus_select`, `focus_press` (E6).
16. The overlay rotation direction is derived from the motor status: `i == 1` rotates `+360°`, any other non-zero status rotates `-360°`, repeat count `-1` (infinite), duration `900` ms (E3: `FullScreenTouchDisableFloatWindow.java` L41-54).
17. The overlay is shown when a `1` or `2` message arrives and removed when a `0` message arrives; the removal path also calls `stopAnimation()` before `remove()` (E3: `ProjectorService.java` L202-214).
18. The overlay is a system window of type `2038` and the app forces `SET_ALERT_WINDOW` mode on for itself when the permission check fails (E3: `AbsFloatBase.java` L32-51, L118).

### Motor

19. Motor access is plain Java file I/O only — `RandomAccessFile` open/read/write through `Util.Write` and `Util.Read`; there is no JNI, no `ioctl`, and no native library in the APK (E2, E7).
20. `Util.Write` writes the exact bytes of the given string with no trailing newline (E2 L51-61); `Util.Read` discards the last byte read before parsing and returns `-1` on failure (E2 L90-105).
21. Every motor write target is under `/sys/devices/platform/motor0/`: `motor_ctrl` and `motor_step` (E1). Limiter reads target `/sys/devices/platform/motor_limiter/motor_limiter` and `/sys/devices/platform/motor_limiter/motor_limiter1` (E1 L119, L146, L148).
22. The complete set of values written to `motor_ctrl` is: `"0,1"`, `"1,1"`, `"2,1"` (from `MotorStatus + ",1"` where status ∈ {0,1,2}), `"0,0"`, and `"1," + MotorPosCount` (E1 L51, L62, L68, L82, L90, L98, L167). The second field is `"1"` for the forward/stop-resume paths and `"0"` only on the reverse-limit stop.
23. `motor_step` is read in two places and written once: read to test completion before stopping the reverse motion (L85), written as `"0"` only when that read is non-zero (L86), and read again to update `persist.cus.motor.current.step` (L104).
24. `MotorPosCount` is declared and read at L90 but never assigned anywhere in the APK, so the value written there is always the literal `"1,0"` (E1 L18, L90; E8 grep).
25. Motor movement runs on one background thread created in the constructor, set to priority `10`, and the loop always sleeps `40` ms per iteration, so the status machine is polled at roughly 25 Hz (E1 L35-38, L108).
26. `persist.cus.motor.current.step` is written only while `bThreadRun` is true and `MotorStatus == 0`, i.e. on stop transitions (E1 L48, L103-105).
27. `SetMotorStatus` has a DC shortcut: when `persist.cus.motor.mode == "DC"`, it writes `motor_ctrl` synchronously and never sets `bThreadRun`, so no thread loop, limiter check, or `motor_step` handling occurs in that mode (E1 L32-34, L163-175).
28. In non-DC mode, `SetMotorStatus` only flips `bThreadRun`/`bfirstflag`; the actual first write happens in the thread's next iteration because `bfirstflag` gates the write at L66-71 and L96-100 (E1 L173-174, L66-71, L96-100).
29. Limiter behaviour is board-dependent: on `ro.jm.board.name == "ZL016"` the app reads a single node `motor_limiter` and, when the read fails, substitutes `~LiniterLevel` as an edge value (E1 L118-139); on other boards it uses `motor_limiter1` or `motor_limiter` selected by `Motorliniter1` and direction (E1 L141-160).
30. When `persist.sys.motor.liniter` equals `0`, limiter detection is disabled entirely and both limit flags are forced false (E1 L141-144).
31. `CheckMotorLiniter` ignores repeated identical readings: it only re-evaluates when the freshly read GPIO/level differs from `preGpioLevel` (E1 L123-138).
32. All motor write failures are logged with the fixed string `"Write Fail, patch: /sys/devices/platform/motor0/motor_ctrl"` and otherwise ignored; the status value is not changed and the thread is not stopped by a write failure (E1 L52, L63, L69, L83, L91, L99, L170).
33. `exitThread()` only nulls the thread reference; the running loop has no exit condition other than `while (true)` (E1 L47, L181-183).
34. `onDestroy()` calls `exitThread()` and `GetMotorStatus` remains callable afterwards, returning the last status value (E3 L177; E1 L177-179).
35. The overlay status is polled every `50` ms after an initial `10` ms delay, and each poll either stops the animation (`status == 0`) or restarts it with the direction derived from the status (E3 L211-225).
36. No in-APK component calls `SetMotorStatus`: the service is `exported="true"` and bound via `Messenger`, and its handler is the only place `SetMotorStatusFunction` is invoked. The caller must therefore be an external component holding the same `android.uid.system` identity or an equivalent privileged client (E3 L151-153, E8; `AndroidManifest.xml` L2, L32).
37. The APK declares `android:persistent="true"`, so the service process is restarted by the framework and the motor thread is re-created on each service `onCreate()` (E3 `AndroidManifest.xml` L21; `ProjectorService.java` L131).

### Interaction between motor and zoom/focus

38. There is no code path that connects zoom to the motor: zoom changes write only properties and the SurfaceFlinger transaction, while the motor is driven only by service messages (E4, E5, E3, E8).
39. The motor overlay rotation uses motor status `1` for one direction and any other non-zero status for the opposite direction (`i == 1 ? +360 : -360`), so status `2` and any unexpected status produce the same visual direction (E3 L47).

## Inferences

These are conclusions drawn from the observations, not directly stated in the code.

1. **Zoom here is digital image scaling, not optical zoom.** The only outputs of a zoom change are (a) the `persist.keystone.zoom.percent` property and (b) a normalized corner-quad transform pushed to SurfaceFlinger. Nothing touches a lens, motor or sensor (Obs. 6, 7, 9, 12, 38).
2. **`persist.keystone.zoom.percent` is misnamed.** It behaves as a percentage only in the range `50..100` because the UI clamps it, and it is consumed as a scale factor `0.5..1.0`, i.e. "zoom in only" relative to the default of 100 (Obs. 1, 2, 7).
3. **The effective zoom range is 1.0× to 2.0× relative magnification, but only 1.0× is the default.** Because the scale used is `zoom*0.01`, a value of `50` yields a transform that halves the matrix scale while the base geometry (`f`) is unchanged, so the practical magnification factor is not a plain linear zoom (Obs. 7, 8). The exact optical result depends on the `f`/`dAbs`/`d4` constants and the current vertical/horizontal angles.
4. **Zoom response is coupled to keystone state.** `setzoomrotate` mixes zoom with `vertical` (`dAbs3` and the `d * (100 - zoom)` term) and with `horizontal` (`dAbs2`), so the same zoom value renders differently at different tilt/pan angles (Obs. 6, 8).
5. **Motor control is a software re-implementation of what would normally be kernel/PWM logic.** A Java thread at priority 10 polls at 25 Hz, writes a two-field command to `motor_ctrl`, and infers completion by re-reading the node (Obs. 22, 25). This is fragile: the loop is timing-based, and completion detection relies on the driver returning `0` from a read of `motor_ctrl`.
6. **Limiter handling is a hardware-variant workaround.** The special `ZL016` branch and the `~LiniterLevel` fallback exist to cope with a board whose limiter node reports inverted or missing values (Obs. 29, 31).
7. **"Focus" is a product-language label for motor movement.** The rotating "focusing compass" overlay is bound to motor status transitions, and there is no optical focus control, so in this product moving the motor is presented to the user as focusing (Obs. 13, 14, 16, 17, 35).
8. **The motor is normally driven by an external privileged client, not by this APK's own UI.** The exported `Messenger` service and the absence of an in-APK caller imply an external component sends `what = 0/1/2` messages (Obs. 36). This also means the app cannot, by itself, stop a runaway motor requested from outside.
9. **Write failures are silent to the user.** A missing `sysfs` node produces a single `Log.e` and leaves `MotorStatus` unchanged (Obs. 32), which can make the overlay spin indefinitely while nothing moves (Obs. 35).
10. **`Util.Read`'s `-1` is an off-by-one guard, not a general parser.** It assumes exactly one trailing byte (newline) on every node; a node without a newline would lose its last character, and a numeric node whose value is exactly 8 characters or longer would be truncated or mis-parsed (Obs. 20).
11. **`exitThread()` does not stop anything.** Given the `while (true)` loop and no interrupt, the thread keeps polling forever even after `onDestroy()` nulls the reference; only process death ends it (Obs. 33, 37).
12. **Unused focus art suggests a removed feature.** `focus_jm.png` and the `focus_compass*`/`focusing_compass` set are shipped but unreferenced; they most likely belong to an earlier or planned focus UI that was never wired up (Obs. 15).
13. **Zoom is re-applied on every keystone change, so a "reset keystone" also resets zoom to 100.** `resetKeyStone` and `setAutoKeyStone` both recompute from the stored zoom, and `resetKeyStone` explicitly sets it to 100 (Obs. 6, 11; E5 L299-313, L330).

## Unknowns

1. Whether the sysfs nodes in question exist and are writable on the target firmware, and what the second field of the `motor_ctrl` command (`",1"` / `"0,0"` semantics) actually means to the kernel driver. The APK never documents it and no driver source is present.
2. What `motor_step` counts (driver steps, GPIO pulses or degrees) and how many steps correspond to a full optical focus travel; the APK only reads it and writes `"0"`.
3. The runtime values of `persist.sys.motor.liniter1`, `persist.sys.motor.liniter`, `persist.sys.motor.liniter.level`, `persist.cus.motor.mode` and the `persist.keystone.*` properties on a real device, since these decide whether the limiter branch or the DC branch is taken.
4. Which external component binds `com.softwinner.tcorrection.service.ProjectorService` and which `what` values it sends, when, and with what user gesture. No caller exists inside this APK.
5. Whether the overlay's rotation sign genuinely reflects motor direction on hardware, or whether it is cosmetic; the code maps `1 → +360°` and everything else non-zero `→ -360°` (E3 L47).
6. Whether the `-1` returned by `Util.Read` ever reaches `CheckMotorLiniter` as `LiniterLevel` (default `0`) and thus triggers the `~LiniterLevel` fallback on non-`ZL016` boards; the fallback is only coded for the `ZL016` branch (E1 L120-122 vs L153).
7. Whether `MotorPosCount` was intended to be set from an external message or from `persist.cus.motor.current.step`; it is read at L90 but never assigned, so the `"1,<count>"` auto-return command is effectively always `"1,0"`.
8. Which model strings exist for `ro.jm.model.name` besides `"PRO"`, and what board names besides `"ZL016"` are expected.
9. Whether `focus_jm.png` and the other unused `focus*` drawables are legacy leftovers or reserved for a not-yet-wired focus feature.
10. What happens to the motor thread after `onDestroy()` if the service is restarted by `android:persistent="true"`: whether two loops can temporarily coexist.
11. Whether the SurfaceFlinger transact `1050` is a public or vendor-specific API, and whether any client-side validation (e.g. range clamping) exists on the receiving side; the app performs none.

## Change candidates

Each candidate names the exact method a clone would modify, keeps the diff minimal, and is tied to the evidence above. None of these were applied; this section is analysis only.

1. **Finer zoom step.**
   Modify `ZoomActivity.setZoomBig()` (`ZoomActivity.java` L97-104) and `ZoomActivity.setZoomSmall()` (L106-114) so the increment/decrement is configurable (e.g. `1`, `2`, `5`) instead of the hard-coded `1`. Because `SetTrapezoid.setzoomrotate` maps zoom as `zoom * 0.01`, an alternative that needs no change to the transform is to keep the property in tenths and divide inside `setzoomrotate` (E5 L148) — pick one, not both, to avoid double-scaling. (Obs. 2, 7.)

2. **Different zoom limits / clamp in one place.**
   The bounds currently live in two methods of `ZoomActivity` (`< 100` at L99, `50 <` at L109) and the default in `SetTrapezoid.getKeyStoneParame` (L230) / `resetKeyStone` (L330). Move the min/max/default into a single constant pair and reference it from all three sites so the clamp cannot drift. (Obs. 1, 2, 11.)

3. **Clamp on write, not only in the UI.**
   Add a clamp in `SetTrapezoid.setKeyStoneParame` immediately before `SystemProperties.set("persist.keystone.zoom.percent", ...)` (E5 L268-270), so a value injected through the property by another process cannot push the transform out of the intended range. (Obs. 1, 2.)

4. **Configurable default zoom.**
   Replace the literal `100` in `ZoomActivity.onKeyDown` key `82` (L92-93), in `getKeyStoneParame` (L230) and in `resetKeyStone` (L330) with a value read once from a dedicated property (e.g. `persist.keystone.zoom.default`), keeping `100` as its fallback. (Obs. 3, 11.)

5. **Change the zoom-to-scale mapping.**
   Modify the single line `double d6 = ((double) i) * 0.01d;` in `SetTrapezoid.setzoomrotate` (L148) — or the `d4` factor (`1.4`/`1.7`, L154/L158) — to alter how aggressive zoom feels without touching the UI or the persisted units. (Obs. 7, 8; Inf. 3, 4.)

6. **Extra zoom preset or key binding.**
   Add a key code alongside the existing `19/20/21/22` cases in `ZoomActivity.onKeyDown` (L63-88) that calls `SetTrapezoid.setKeyStoneParame(8, <preset>)`, reusing the existing `onResume` read (L34) for the current value. This is a UI-level feature and needs no motor change. (Obs. 1, 5.)

7. **Graceful failure when a sysfs node is missing.**
   In `MotorCtrl.SetMotorStatus` (`MotorCtrl.java` L163-175), check the return value of `Util.Write` in the DC branch (L167) and, on failure, leave `MotorStatus = 0` instead of the requested value. In the non-DC branch, add the same guard to the first write inside `MotorProcess.run` (L51, L68, L98, L167) and, on failure, set `MotorStatus = 0` and `bThreadRun = false` so the overlay stops instead of spinning forever. This is the smallest change that fixes Obs. 32 + 35. (Obs. 32, 35; Inf. 9.)

8. **Configurable motor poll interval.**
   The `40` ms constant in `MotorCtrl.MotorProcess.run` (`Thread.sleep(40L)`, L108) and the `10`/`50` ms constants in `ProjectorService.MotorCtlHandler.handleMessage` (L214, L223) are hard-coded. Hoist them into named fields (optionally seeded from `persist.*` properties) so the poll rate can be tuned per board. (Obs. 25, 35.)

9. **Stop the motor thread cleanly.**
   Change `MotorCtrl.exitThread()` (L181-183) to also interrupt the thread and set a stop flag checked by the `while (true)` loop (L47), so `ProjectorService.onDestroy()` no longer leaves a polling thread behind on a persistent service. (Obs. 33, 37; Inf. 11.)

10. **Board-independent limiter fallback.**
    Extend the `-1 → ~LiniterLevel` substitution that currently exists only in the `ZL016` branch of `CheckMotorLiniter` (L120-122) to the general branch (L153), so a failed read of `motor_limiter`/`motor_limiter1` does not silently disable both limit flags. (Obs. 29, 30; Inf. 6.)

11. **Safer node parsing.**
    `Util.Read` (L90-105) assumes one trailing byte. Make it trim whitespace after `new String(bArr, 0, n)` instead of blindly dropping the last byte, so nodes without a newline are parsed correctly. This helper is shared by every motor and limiter read. (Obs. 20; Inf. 10.)

12. **Direction from status, not from `i == 1`.**
    In `FullScreenTouchDisableFloatWindow.setRotation` (L47) the sign is `i == 1 ? +360 : -360`. If a clone adds a third motor state, map the sign explicitly per status so an unexpected status does not silently render as reverse. (Obs. 16, 39.)

13. **Focus preset / focus key via the existing service contract.**
    If a clone wants real "focus" behaviour, the least invasive path is to reuse the existing `MotorCtlHandler` `what` values (`0` stop, `1`/`2` move) in `ProjectorService.MotorCtlHandler.handleMessage` (L198-228) and add a UI action that binds the exported service and sends them, rather than writing `motor_ctrl` directly from a new activity. This keeps the limiter, `motor_step` and overlay logic in one place. (Obs. 22, 36; Inf. 7, 8.)

14. **Persist the real motor position.**
    `MotorPosCount` is never assigned (Obs. 24) even though `motor_step` and `persist.cus.motor.current.step` already carry a position. In `MotorCtrl.MotorProcess.run`, initialise `MotorPosCount` from `persist.cus.motor.current.step` so the `"1,<count>"` auto-return write (L90) is not always `"1,0"`. (Obs. 24; Unk. 7.)
