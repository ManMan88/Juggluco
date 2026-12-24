# Wear OS variant

Same app as the phone, built with `BuildConfig.isWear=1`: it can connect to a sensor itself or show values mirrored from the phone. Read from the code, not tested on a watch. Data flow and the do-not-break list: `Common/src/CLAUDE.md`.

## What is shared

- Everything in `main`: `MainActivity`, `GlucoseCurve` and the C++ graph, `Settings`, `SensorBluetooth`, `Notify`. Watch differences are `if(isWearable)` branches there, so a change to a shared screen changes the watch too.
- `wear/java/tk/glucodata/` holds watch versions of classes that differ, mostly **empty stubs** of phone features (`Libreview`, `Meal`, `Stats`, `HealthConnection`, `XInfuus`, `EverSense`, `Gadgetbridge`, `Menus`, `nums/AllData`...). Keep their signatures in line with `Common/src/mobile`.
- `wearSi` sensor classes are symlinks to `mobileSi`.
- **`small` is mostly symlinks into `wear`** (Java and `res`). Editing such a file changes both. Own Java files in `small`: `Switch`, `Specific`, `Above33`, `ActivityHealth`, `ActivityNative`, `ActivitySettings`. Its `glucosecomplication` links to the `mobile` stubs, so it has no complications. `small` also sets `isWear=1`.
- Check `git status` after editing, and do not replace a symlink with a copy.

## Classes with real watch code

| Class | Role |
|---|---|
| `Specific` | Start screen while waiting for the phone (`initScreen`, `R.layout.startview`), watch face installation |
| `Switch` | Screen shown when the watch has no sensor: take over the sensor stream and/or amounts from the phone, Bluetooth state |
| `UseWifi` | Requests Wi-Fi for syncing |
| `GlucoseAlarms` | Loss-of-signal handling; also refreshes complications |
| `Display`, `FloatingConfig`, `settings/SetColors` | Watch versions of settings screens |
| `glucosecomplication/*` | Complications |
| `WatchFacePushHelper`, `Above33` | Installs the watch face |
| `watchface/*` | Kotlin watch face, see below |

## Complications

Seven services in `glucosecomplication/`, all declared in `AndroidManifest.xml`: `ArrowValue`, `Number`, `Arrow`, `IconValue`, `IconArrow`, `ShortArrowValue` (each `...DataSourceService`) and `TimeStampComplicationService`.

- Drawn by `GlucoseValue.java`, colours in `ColorConfig.java`.
- `GlucoseValue.updateall()` refreshes them for every reading, from `SuperGattCallback.dowithglucose`, before the xDrip broadcast. The system also asks every 600 s.
- Do not rename the service classes: a watch face refers to a complication source by class name (general Wear OS behaviour, not tested here).

## Watch face

- What is installed is a separate prebuilt app, `assets/default_watchface.apk` (package `tk.glucodata.watchfacepush.watchface3`), through Wear's Watch Face Push. Its source is not in this repo. If push is not supported, `Specific.installwatchface` opens Google Play.
- `watchface/WatchFaceService.kt` and `WatchRenderer.kt` compile but are **not declared** in the active manifest, only in backups such as `AndroidManifest.xml.withWatchFace`. `WatchFaceConfigActivity` is declared. Editing the renderer therefore has no visible effect.

## Link with the phone

`main` `MessageSender.kt` and `MessageReceiver.kt` (paths `/netinfo`, `/start`, `/bluetooth`, `/defaults`, `/mirrorstream`...), with BLE (`BleMirror`) as an alternative. Paths are listed in the manifest. Phone and watch need compatible versions. Glucose itself travels through the native mirror. If the watch holds the sensor, the phone gets values that way and still feeds AAPS.

## UI notes

- Watch screens are usually wrapped in a full-size `ScrollView` with padding for round screens (see `Display.show`).
- Watch notifications use another path in `Notify`: `notify(81432)`, not `startForeground`, and without the custom arrow layout.
