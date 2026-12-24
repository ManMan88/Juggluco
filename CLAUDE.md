# Juggluco

Android app that reads glucose sensors (Libre 2/3, Dexcom G7, Sibionics, CareSens Air, Accu-Chek, Aidex X) over Bluetooth and NFC, shows the values, sounds alarms, and passes them to other apps such as AAPS, to watches and to web services. GPL-3.0.

Remotes: `origin` is the owner's public fork, https://github.com/ManMan88/Juggluco; `upstream` is the original, https://github.com/j-kaltes/Juggluco. Default branch: `primary`. Open pull requests against the fork, not upstream, unless asked.

**Current goal: improve the UI, phone first.** Libre sensors and AAPS are the setup to keep working above all.

`CLAUDE.local.md` (git-ignored) holds private notes, when present. This repo is public: keep personal data, machine details and unreported findings there, not in these files.

These notes come from reading the code. Nothing has been built or run on a device yet, so correct them when reality differs.

## Safety

People dose insulin on these values, and AAPS doses automatically from them. UI work must not change:
- how a value is decoded, calibrated, converted or timestamped
- alarms, the foreground service and sensor reconnects
- broadcast actions, extras and units

The UI shares a process with all of this, so UI code must not throw. The do-not-break list is in `Common/src/CLAUDE.md`. Never change medical-data code as a side effect of UI work; ask the owner first.

## Where things are

One Gradle module, `Common`: Java and some Kotlin in package `tk.glucodata`, plus one large C++ library, `libg.so`.

| Read | For |
|---|---|
| `Common/CLAUDE.md` | building, variants, source sets, tests, SDK versions |
| `Common/src/CLAUDE.md` | path of a glucose value, sensor classes, AAPS and other integrations |
| `Common/src/main/java/tk/glucodata/CLAUDE.md` | Android UI: screens, Back, `Layout`, menus, themes, strings |
| `Common/src/main/java/tk/glucodata/settings/CLAUDE.md` | settings pages, adding a setting end to end |
| `Common/src/mobile/java/tk/glucodata/CLAUDE.md` | phone-only classes |
| `Common/src/wear/CLAUDE.md` | watch variants |
| `Common/src/main/cpp/CLAUDE.md` | native core: storage, units, JNI |
| `Common/src/main/cpp/curve/CLAUDE.md` | the graph and native menus (NanoVG) |
| `Common/src/main/cpp/net/CLAUDE.md` | mirror, web server, uploads |

## The UI in short

- One activity, `MainActivity`. Its content view is `GlucoseCurve`, a `GLSurfaceView` on which C++ draws the graph, current value, tap menus, statistics and amount list.
- Every other screen is a hand-built Java view laid over the graph. No fragments, no Compose, no Material library on the phone.
- The menus exist twice: natively (`cpp/curve`) and as Android views (`Menus.java`, `menus.xml`).
- View themes and the graph's dark mode are separate settings, and neither follows the system.

## Rules that are easy to break

- **Settings and data files are memory-mapped C++ structs**, also sent raw between devices. Never reorder, resize, insert or remove fields; append only. See `cpp/CLAUDE.md`.
- **C++ calls Java by name.** Renaming a `@Keep` method, `GlucoseCurve.summaryready` or `showsensorinfo` compiles, then fails at run time. The same goes for `Natives.java` against `fromjava(...)`.
- **`src/main` also compiles for watches.** A method called from `main` on a per-variant class must exist in both `mobile` and `wear`.
- **Text lives in two places:** `res/values*/strings.xml` for Android views and `cpp/curve/*jugglucotext.cpp` for text drawn by C++.
- `AppTheme` is saved by position: never reorder it.

## Build

```
export ANDROID_HOME=~/Android/Sdk
./gradlew :Common:assembleMobileLibre3SiDexNogoogleDebug -Pabi=arm64-v8a
```

Needs NDK 30.0.16248370 and CMake 4.1.2; without that NDK even `./gradlew tasks` fails, with a misleading version message. The APK is ARM only, so use an ARM phone or an ARM emulator image. The debug app has its own id (`tk.glucodata.debug`) and installs beside the normal one. Do not connect it to a sensor in use: two apps can compete for the sensor.

## Repo habits

- The root `.gitignore` covers only private notes, not build output. Never `git add -A`; add files by name.
- `local.properties` is tracked with the author's paths. Use `ANDROID_HOME` instead of committing changes to it.
- A native build rewrites `cpp/curve/arjugglucotextgen.cpp` and `fajugglucotextgen.cpp`. Do not commit that by accident.
- Do not reformat existing files: it makes upstream merges harder.
- Ignore the author's scratch files: root `mkgit.sh`, `addgit.sh`, `backup.txt`, `dirs.*`, `tasks.txt`, and most `.txt` and `.sh` files in `cpp/`.
- Clone with `--recurse-submodules` (`libjuice`).
