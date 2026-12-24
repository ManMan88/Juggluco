# Native data core (Common/src/main/cpp)

Built into one library, `libg.so`. It holds the database, settings, glucose decoding, calibration, alarm decisions,
the mirror/web server and the curve drawing. Java handles Bluetooth, screens, notifications and sounds.
Networking: `net/CLAUDE.md`. Curve and native menus: `curve/CLAUDE.md`.
Facts below were read from the code, not tested by running it.

## Safety: people dose insulin on these numbers

Do not change the following as a side effect of UI work:
- Decoding: the sensor folders listed below, `g.cpp`, `libre2.cpp`.
- `glucoselong`, `glucoseback`, `getalarmonly` in `g.cpp` (current value, rate, alarm code).
- `calibrate/` (calibrated values), `ScanData`/`Glucose` and their `valid()` in `SensorGlucoseData.hpp`.
- Unit conversion: `gconvert`, `backconvert`, `settings->tomgperL`.

A UI must show the unit, the age of the value, and whether it is calibrated. Never show an old value as current.

## Units

| Where | Unit |
|---|---|
| `ScanData.g`, `getmgdL()` | mg/dL |
| `Glucose.glu[1]`, `getmgL()`, `getsputnik()`, thresholds and ranges in `Tings` | mg/L = mg/dL x 10 |
| Rate (`ScanData.ch`) | mg/dL per minute |
| `settings->data()->unit` | 1 = mmol/L, 2 = mg/dL, 0 = not set |

- mmol/L = mg/L / 180 (`convfactor`), so 3.9 mmol/L is stored as 702.
- `gconvert(mgL)` gives the display unit, `backconvert(x)` the reverse. Convert only at the edge (JNI, drawing, web).
- `getunitstring`, `getunitformat` and `gconvert` are at the end of `settings/settings.hpp`.

## Glucose path

1. A sensor decoder stores the raw value (`savestream`, `savepollallIDs`) and calls `glucoseback(time, mgdL, rate, sens)`.
2. `glucoselong` applies `calibrateNow` and packs a `jlong`: bits 0-31 mg/L, 32-47 rate x 1000 (signed), 48+ alarm code.
3. Java `SuperGattCallback` unpacks it and calls `dowithglucose`, which does the alarms, notification and broadcasts.
4. Values from a mirror arrive through `processglucosevalue` (`curve/appcurve.cpp`) and `Applic.doglucose`.

Alarm codes (`g.cpp`, near line 981): 3 again, 4 highest, 5 lowest, 6 high, 7 low, 16 very high, 17 very low,
18 pre-high, 19 pre-low. Java sets bit 8 when the alarm should sound. The check uses the calibrated value if there is one.

Calibration: files keep the **uncalibrated** value; calibration is applied on reading.
`calibrate/calculate.cpp` computes a and b (at most 50 entries per sensor), `calibrateValue.hpp` applies
`value*a+b` with a weight that fades with age. Switches: `DoCalibrate`, `CalibratePast`, `DoNotCalibrateA`.

## Storage

Files are memory-mapped C++ structs (`Mmap<T>` in `inout.hpp`). Assigning to a field changes the file. There is no
transaction, no version conversion and no explicit msync. A file that is too short is extended with zeros.

| File under the app's files directory | Type |
|---|---|
| `settings.dat` | `Tings` in `settings/settings.hpp`, global `settings` |
| `sensors/sensors.dat` | `sensor` list in `sensoren.hpp`, global `sensors` |
| `sensors/<name>/info.dat` | `SensorGlucoseData::Info` |
| `sensors/<name>/polls.dat`, `current.dat` | `ScanData`: stream, scans |
| `sensors/<name>/data.dat`, `trends.dat` | history (`Glucose`, element size varies), scan trends |
| `nums/` | `Num` records (`nums/num.h`), class `Numdata`: insulin, carbs, blood glucose |
| `meals.dat` | `mealdata` in `meal/Meal.hpp` |
| `activities.dat`, `activity-data.dat` | `activity/store.hpp`, see `activity/README.md` |
| `backup.dat` | `updatedata` in `datbackup.hpp`: mirror hosts and progress |

**Never reorder, resize, insert or remove fields** in these structs, or change `maxallhosts`, `maxsendtohost`, `maxcaliNr`:
- Existing files are opened as they are, so a shifted field silently becomes wrong data.
- The mirror sends raw bytes by `offsetof` into the other device's file, which may run another version.
- 32- and 64-bit builds must agree.

`settings.dat` holds the user's secrets. Do not log or attach it.

## Add a persisted setting

1. Add the field at the **end** of the data members of `struct Tings`, after `clarity`. Zero must mean the old behaviour,
   because existing files are extended with zeros. Name it inverted if needed, as `nobluetooth` does.
2. For a non-zero default, treat 0 as "not set" when reading, as is done for `httpport`. The alternative is an
   `initVersion` step in the `Settings` constructor; the version is also set in Java `Applic.initbroadcasts`
   (`setinitVersion`) and in `cmdline/main.cpp`, so all must agree.
3. In `settings/javasettings.cpp`:
   ```cpp
   extern "C" JNIEXPORT void JNICALL fromjava(setX)(JNIEnv *env, jclass cl, jboolean val) { settings->data()->X=val; }
   extern "C" JNIEXPORT jboolean JNICALL fromjava(getX)(JNIEnv *env, jclass cl) { return settings->data()->X; }
   ```
4. In `Common/src/main/java/tk/glucodata/Natives.java`: `public static native void setX(boolean val);` and the getter.
5. Alarm, theme and voice settings exist per profile (`AlarmProfile`). Use the existing accessors, not the raw field, and
   copy new profile fields in `newprofile`.
6. New fields are not mirrored: `updateone::update` in `datbackup.cpp` sends fixed ranges only.

## JNI

- `fromjava(x)` in `share/fromjava.h` expands to `Java_tk_glucodata_Natives_x`. Most calls are in `Natives.java`.
- Matching is by name when first called. A missing function gives `UnsatisfiedLinkError` at run time; wrong argument
  types are not detected. Change both sides together and call the function once to check.
- `JNI_OnLoad` is in `curve/javacurve.cpp`. It caches Java methods of `Applic`, `GlucoseCurve` and others by name and
  signature. Renaming these in Java breaks them; the failure is only logged. Keep `@Keep` on them.
- From a native thread use `getenv()` (`curve/javacurve.cpp`), which attaches the thread.
- Pointers cross as `long`: `dataptr` is a `streamdata*`, `sensorptr` a `SensorGlucoseData*`. Do not mix them.
- Helpers: `CritAr`, `CritArSave` (`jniclass.hpp`), `myNewStringUTF`.
- `jnisub.*` and `jnisubin.hpp` are a fake JNIEnv for Abbott's libraries, not a helper for normal JNI.

## Build

- A new `.cpp` must be added to the long `add_library( g SHARED` line in `CMakeLists.txt`.
- The command-line program `juggluco` (`cmdline/`) shares many files and has its own source list. Shared files must
  compile with `NOJAVA` and `NOTAPP`, so guard JNI code.
- Variant defines: `WEAROS`, `LIBRE3`, `SIBIONICS`, `DEXCOM`, `USE_MEAL`, `LIBRE2_EU_INDEPENDENT`, `NOLOG`.

## Folders

- Sensors: `libre2_imp/` independent Libre 2, `libre3/` Libre 3, `dexcom/` G7/ONE+, `sibionics/` GS1, `sibionics3/` GS3,
  `aidexx/` AiDEX X, `air/` CareSens Air, `accu/` Accu-Chek SmartGuide, `meter/` Bluetooth blood glucose meters.
- Data: `nums/`, `meal/`, `foods/` (built-in food table), `calibrate/`, `activity/` (Health Connect), `export/`.
- `jgchat/`: ChatGPT client over the user's data, phone only, JNI class `tk.glucodata.JugglucoChat`. It checks the meal
  layout with static_asserts.
- `watch/`: watch messages. `share/`: logging and small helpers.
- Third party, do not edit: `libjuice/`, `LibAscon/`, `curve/nanovg/`, `include/openssl/`, `jgchat/vendor/`,
  `bcrypt/tinycrypt/`, `extra/`, `jni.h`.
- Reproduces a manufacturer's algorithm, do not refactor: `libre2_imp/processing/`, `libre3/process/`.

## Conventions

- Logging (`share/logs.hpp`): `LOGGER(fmt, ...)`, `LOGAR("literal only")`, `lerror`, `flerror`. Output goes to
  `logs/trace.log`. `NOLOG` compiles it out. Do not log secrets.
- 4 spaces, and closing braces are indented to the level of the body. Match the file; do not reformat.
- Functions are often declared `extern` where they are used, without a header. Search for these before changing a signature.
- Dutch names: `gegs` data, `uit` out, `zoek` search, `nu` now, `tim` time.
