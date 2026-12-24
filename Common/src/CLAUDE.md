# Glucose data flow, sensors and integrations (all source sets)

Read from the code, not tested on a device, unless marked otherwise.
`J/` = `main/java/tk/glucodata/`, `M/` = `mobile/java/tk/glucodata/`. More detail: `J/CLAUDE.md` (Java UI), `M/CLAUDE.md` (phone only), `wear/CLAUDE.md`, `main/cpp/curve/CLAUDE.md` (graph).

The UI process is also the CGM: sensor connection, alarms and the AAPS feed run in the same process as the screens.

## Path of a glucose value

1. **Bluetooth.** `J/SensorBluetooth.java` (singleton `blueone`) scans and holds one `SuperGattCallback` per active sensor in `gattcallbacks`. Each subclass receives packets, native code decrypts, stores and calibrates them and returns a packed `long`, and the subclass calls `handleGlucoseResult(res, timmsec)`.
   - bits 0-31 glucose in mg/L (mg/dL x 10), bits 32-47 rate x 1000 (signed), bits 48-55 alarm code. Built by `glucoselong` in `main/cpp/g.cpp`.
2. **Mirror** (another phone, or a watch that holds the sensor). Native `processglucosevalue` (`main/cpp/curve/appcurve.cpp`) -> `telldoglucose` -> Java `Applic.doglucose`. Values older than 330 s are not passed on. Receiving one can switch off local Bluetooth (`dontusebluetooth`).
3. Both end in static **`SuperGattCallback.dowithglucose`**, the central fan-out. In order:
   1. `glucosealarms.setagealarm` (re-arms the loss-of-signal alarm)
   2. floating window invalidate
   3. `Notify.onenot.*glucose(...)`: notification and alarms (inside try/catch)
   4. `Applic.updatescreen()`: curve redraw
   5. speech (`Talker`), watch complications
   6. `glucodata.Minute` broadcast, on every reading
   7. phone: Garmin (`numdata.sendglucose`), `GlucoseWidget.update()`
   8. at most once per 55 s: Patched Libre, EverSense, **xDrip/AAPS**, Watchdrip, Gadgetbridge
4. Back in `handleGlucoseResult`: Health Connect, then `SensorBluetooth.othersworking` (reconnects silent sensors).

These steps run in sequence, so **code called here (redraw, speech, Garmin, widget) must never throw**: the broadcasts come last. This runs on a Bluetooth or native thread, not the UI thread.

The 55 s limit (`nexttime`) is static, so it is shared by all sensors: with two active sensors, AAPS can get readings from either.

**NFC.** `MainActivity.setnfc` turns on reader mode -> `onTagDiscovered` -> `startnfc`. NfcV tags go to `ScanNfcV.scan` (Libre 2: `AlgNfcV` + `Natives.nfcdata`; Libre 3: `libre3/NFC.java`), IsoDep tags to `NovoPen.Scan`, others to `Sib3Scan`. A scan result is shown on the curve and does not go through `dowithglucose`. A scan can also activate a sensor or enable streaming, which leads to `SensorBluetooth.resetDevice`.

## Sensor classes (`SensorBluetooth.getGattCallback`)

| `sensorgen` | Class | Source set |
|---|---|---|
| 3 | `Libre3GattCallback` | `libre3` (stub in `libreOld`) |
| 0x40 | `DexGattCallback` (G7) | `dex` (stub in `nodex`) |
| 0x20 | `AccuGattCallback` | `dex` |
| 0x30 | `AirGattCallback` (CareSens Air) | `dex` |
| 0x50 | `AidexXGattCallback` | `dex` |
| 0x10 | `SiGattCallback` | `mobileSi` (stub in `nosi`) |
| 0x15 | `Si3GattCallback` | `mobileSi` |
| other | `Libre2GattCallback` | `main` |

`wearSi/.../SiGattCallback.java` and `Si3GattCallback.java` are symlinks to `mobileSi`. Stubs must keep the same signatures as the real classes.

## Staying alive

- `J/keeprunning.java`: `START_STICKY` foreground service, type `connectedDevice`. Started by `Applic.initbluetooth`/`updateservice` when Bluetooth or a mirror is in use (always on watches).
- On the phone its foreground notification **is** the glucose notification: `Notify.fornotify` calls `startForeground(81431, ...)` for every reading.
- `LossOfSensorAlarm`: exact alarm, about 20 s after the reading is due to expire (330 s; 6 min for G7, Accu-Chek, CareSens). `GlucoseAlarms.handlealarm` then reconnects all sensors and may sound the loss alarm. It is a recovery mechanism, not only an alarm.
- `GattRecoveryAlarm` + `ConnectReceiver`: delayed reconnects. `NumAlarm`: boot, medication reminders, "stop alarm". `Maintenance`: daily.
- `Applic.initproc()` loads the native library and must run before any `Natives` call. Receivers call it first.
- Permissions: `MainActivity.finepermission` and `queuePermissionRequest`; Bluetooth ones are cached by `Applic.refreshBluetoothPermissions`. Also notifications, exact alarm, overlay, battery optimisation.

## AAPS

**Normal route:** Settings > Exchange data > "xDrip broadcast" (`Settings.exchanges` -> `Broadcasts.setxdripreceivers`). The user ticks receiving apps from a list; in AAPS the BG source is xDrip+. Sent by `J/SendLikexDrip.java`:

- Action `com.eveningoutpost.dexdrip.BgEstimate`, one explicit broadcast per selected package (`setPackage`), with `FLAG_INCLUDE_STOPPED_PACKAGES`
- Extras, all prefixed `com.eveningoutpost.dexdrip.Extras.`:

| Extra | Type | Value |
|---|---|---|
| `BgEstimate` | double | **always mg/dL**, whole number, calibrated if calibration is on |
| `BgSlope` | double | mg/dL per **millisecond** (rate / 60000) |
| `BgSlopeName` | String | trend name from native `getdeltaname`, or empty |
| `Time` | long | ms since epoch |
| `SensorStartedAt` | long | ms since epoch |
| `SourceInfo` | String | `Libre2`, `Libre3`, `G7`, `GS1Sb`, `GS3`, `AccuChek`, `CareSenseAir`, `AidexX` |

Checked against AndroidAPS `master` on 2026-12-24: it reads `BgEstimate`, `BgSlopeName`, `Time`, `SensorStartedAt` and `SourceInfo` by these names, and matches the sensor by the `SourceInfo` text. Other AAPS versions not checked.

- On/off is not a separate flag: it is "at least one package selected" (`settings->data()->xdripBroadcast.nr`, max 10). The list is cached in `SendLikexDrip.names`, refreshed by `setreceivers()`.
- The checkbox only opens the picker. Its listener reverts the tick and the picker sets it. Keep the `setxdripRecepters` + `setreceivers` pair if this screen is rebuilt.

**Other routes:** AAPS also listens to the EverSense action below (its MM640g source). The app's help describes AAPS using Juggluco's web server through NSClientV3 (not tested).

**From AAPS to Juggluco: nothing.** No receiver for treatments, profile or loop status exists. Insulin and carbs are entered in Juggluco, or come from pens; they go out through the web server, Nightscout and Libreview.

## Other outgoing integrations

| Setting | Class | Contract |
|---|---|---|
| Glucodata broadcast | `J/JugglucoSend.java` | Action `glucodata.Minute`; extras `glucodata.Minute.` + `SerialNumber`, `mgdl` (int), `glucose` (float, user's unit), `Rate` (mg/dL/min), `Alarm` (int), `Time` (ms). Used by G-Watch |
| Patched Libre | `M/XInfuus.java` | `com.librelink.app.ThirdPartyIntegration.GLUCOSE_READING` (`glucose` double mg/dL, `timestamp`, `bleManager` bundle with `sensorSerial`) and `.SENSOR_ACTIVATE` |
| EverSense | `M/EverSense.java` | `com.eveningoutpost.dexdrip.NS_EMULATOR`; `collection`="entries", `data`=JSON array (`type`, `date`, `sgv`, `direction`) |
| Uploader | `J/NightPost.java` + `main/cpp/net/watchserver/uploader.cpp` | Nightscout v1/v3 upload |
| Web server | `M/Nightscout.java` + `main/cpp/net/watchserver/` | Nightscout-like read API, HTTP port 17580 by default |
| Mirror | `J/Backup.java`, `MessageSender.kt`, `BleMirror.java` | Juggluco to Juggluco over TCP, Wear messages or BLE |

Phone-only ones (Health Connect, Libreview, Garmin, Watchdrip, Gadgetbridge) are in `M/CLAUDE.md`. On watches `XInfuus` and `EverSense` are stubs.

## Do not break

- `SuperGattCallback`, `SensorBluetooth`, every `*GattCallback`, `ScanNfcV`, `AlgNfcV`: a UI task should not need to edit these. `ScanNfcV.newsensor` does contain a dialog.
- `Notify`, `RemoteGlucose`, `GlucoseAlarms`, `LossOfSensorAlarm`, `keeprunning`: restyle notifications only through the layout and drawing. Keep channel ids, notification ids, `startForeground` and `stopalarm`. `RemoteGlucose` also draws the widget.
- `SendLikexDrip`, `JugglucoSend`, `Broadcasts`, `EverSense`, `XInfuus`: action and extra names and units are contracts with other apps. Never convert `BgEstimate` to mmol/L.
- Methods marked `@Keep` are called from C++ by name and signature (`Applic.doglucose`, `updateDevices`, `NightPost.upload`, `Libreview.*`, `MessageSender.*`...). So are `GlucoseCurve.summaryready` and `showsensorinfo`. Renaming them compiles and then fails at run time.
- `MainActivity` `onStart`/`onResume`/`onPause`/`onStop` also control NFC reader mode, permissions, the uploader, the floating window and pending alarm dialogs (`showmessage`). Moving screens to new activities would bypass this.
- `Applic.isWearable` is a compile-time constant from `BuildConfig.isWear`. Classes outside `main` exist once per variant, so a new method called from `main` must be added in `mobile` **and** `wear`.
- After changes near here, check on a device: a reading arrives, the notification updates, a low alarm sounds and can be stopped, and AAPS shows the new value.
