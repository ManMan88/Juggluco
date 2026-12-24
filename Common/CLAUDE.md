# Common: build, variants, layout

The only Gradle module (`:Common`, namespace `tk.glucodata`). Java and Kotlin plus one large native library, `libg.so`.
Facts below come from the build files and from Gradle dry runs. **No full build has been run yet.** Unproven points are marked (unverified).

## Toolchain

| Needs | Where set |
|---|---|
| NDK 30.0.16248370 | `build.gradle` `ndkver` |
| CMake 4.1.2 | `build.gradle` `CMAKEVERSION` |
| compileSdk 36 | `build.gradle` |
| JDK 17+, Gradle 9.3.1, AGP 9.1.0 | wrapper, root `build.gradle` |
| Host C++ compiler and ICU dev files | `cmake/rtlpp-host` builds a text tool on the host |

Install: `sdkmanager "ndk;30.0.16248370" "cmake;4.1.2"`.

- Without that NDK, every Gradle command fails, even `tasks`. The message is misleading: "NDK not configured. Preferred NDK version is '28.2.13676358'".
- AGP may download missing SDK packages by itself. To prevent it: `-Pandroid.builder.sdkDownload=false`.
- `ndkver`, `CMAKEVERSION`, `MINSDK` and similar in `gradle.properties` are not used. Edit `Common/build.gradle`.
- `local.properties` is committed with the author's `/home/jka` paths. With `ANDROID_HOME` set, Gradle warns and falls back to it.
- The root `.gitignore` covers only private notes: build output (`.gradle/`, `build/`, `Common/.cxx/`) shows up as untracked. Never use `git add -A`.

## Commands (from the repo root)

```sh
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew :Common:assembleMobileLibre3SiDexNogoogleDebug -Pabi=arm64-v8a   # UI work: use this one
./gradlew :Common:installMobileLibre3SiDexNogoogleDebug -Pabi=arm64-v8a
./gradlew :Common:assembleMobileLibre3SiDexNogoogleReleaselog              # minified, with logging
```

Why this variant: it has all phone screens and sensors, is not minified, and its id `tk.glucodata.debug` installs next to a normal Juggluco.
The README's `...ReleaseLog` also works (Gradle ignores case); the real name is `Releaselog`. The task names in `debug.sh`, `makeapk.sh` and `over.sh` are outdated.

`-P` properties:
- `abi=all|arm64-v8a|armeabi-v7a` (default `all`). x86 is not accepted.
- `libreIndependent=true` (or `libre2Eu`): uses `cpp/libre2_imp` in place of Abbott's libraries for Libre 1/2. Use it with `Libre3` variants.
- `thekeyfile`, `thepassword`, `thekeyalias`, `thekeypassword`: own signing key. Default is the public `everyone.keystore`.

**Emulator:** the APK is ARM only. x86_64 images without ARM translation cannot install it. Use an ARM phone.

## Variants

Dimensions, in order: `wearos` (mobile/wear/small), `libreVersion` (libre3/libreOld), `SiBionics` (si/nosi), `DexCom` (dex/nodex), `Google` (google/nogoogle).
`beforeVariants` turns off all but six combinations:

| Variant | Extra source directories (`sourceSets` in `build.gradle`) |
|---|---|
| mobileLibre3SiDexGoogle | `mobileSi`, `mobileSiGoogle` |
| mobileLibre3SiDexNogoogle | `mobileSi`, `mobileSiNogoogle` |
| mobileLibreOldNosiNodexNogoogle | `mobileNosi` |
| wearLibre3SiDexGoogle | `wearSi` |
| wearLibre3SiDexNogoogle | `wearSi`; own manifest path in `build.gradle` |
| smallLibreOldNosiNodexNogoogle | none |

Each variant also uses `main` and the directory of each of its flavors (`mobile`, `libre3`, `dex`, `nosi`, ...).
`mobileSi`, `mobileNosi` etc. are not flavor names: they work only because `build.gradle` lists them. `smallSi` is not used.
minSdk: 21; 26 for `google` and `wear`.

### Same class in several source sets: keep signatures in sync

Shared code is compiled against each copy, so change a used method in all of them:
- `mobile` / `wear` / `small`: about 40 classes, including `Menus`, `Dialogs`, `Display`, `Stats`, `Watch`, `Meal`, `GlucoseWidget`, `GlucoseAlarms`, `FloatingConfig`, `Specific`, `settings/{SetColors,SelectTheme,LabelsClass,LibreNumbers,Shortcuts}`. The `wear` copy is often a stub.
- `GlucoseDraw`: `mobileNosi`, `mobileSiGoogle`, `mobileSiNogoogle`, `wear`, `small`.
- `StatusIcon`, `QRmake`: `mobileSi`, `mobileNosi`, `wear`, `small`.
- `PhotoScan`, `ZXing`, `Sib3Scan`, `SiGattCallback`, `Si3GattCallback`: `mobileSi`, `nosi`, `wearSi`.
- `dex` / `nodex`: `Dex`, `Air`, `Accu` and `AidexX` `GattCallback`, `UnpairOverlayHost`.
- `libre3` / `libreOld`: `Libre3GattCallback`, `libre3init`, `libre3/NFC`.

Most of `small` is symlinks into `wear` (`glucosecomplication` points to `mobile`). `wearSi` links partly to `mobileSi` and `nosi`, and `mobileSiNogoogle/res` to `mobileNosi/res`. An edit through a link changes the other variant.
After changing a shared class, compile at least one phone and one wear variant.

## Build types

| Type (same id = replaces the other) | Application id | Minified | Java log |
|---|---|---|---|
| release / releaselog | `tk.glucodata` | yes | no / yes |
| releasedub / releasedublog | `.dub` | yes | no / yes |
| debugdub | `.dub` | no | yes |
| debug | `.debug` | no | yes |
| release2 / release2log | `.debug` | yes / no | no / yes |
| debug2 / debug3 | `tk.glucodata` | yes / no | yes |

`BuildConfig` has `isWear`, `libreVersion`, `SiBionics`, `DexCom`, `Google`, `doLog`, `isRelease`, `isReleaseID`, `minSDK`.
ProGuard: `proguard-rules.{pro,my,log}`. Native code finds Java classes and methods by name, so test renamed or JNI-called code in a minified build.

## Native build (`src/main/cpp/CMakeLists.txt`)

- One hand-written source list, `add_library(g SHARED ...)`. Add new `.cpp` files there.
- `g` includes `libjuice` (git submodule), `clarity_core` (phone only) and `jgchat` (phone only). `libnative.so` is a small executable. `juggluco` and `readlog` are Linux command-line programs, not built by Gradle.
- `rtlpp` rewrites the tracked files `curve/arjugglucotextgen.cpp` and `curve/fajugglucotextgen.cpp`. Edit `arjugglucotext.cpp` / `fajugglucotext.cpp`; expect git changes after a build.
- `viewer.html` is embedded in `net/watchserver/watchserver.cpp` with a fixed Content-Length of 17402. Update that number if the file size changes.

### Proprietary libraries (not in the repo, all loaded at run time with `dlopen`)

Neither CMake nor Gradle refers to them as inputs, so the build should pass without them (unverified). Take them from a released APK.

| File | Put in | Without it |
|---|---|---|
| `libcalibrat2.so`, `libcalibrate.so` | `src/main/jniLibs/<abi>/` | `abbottinit()` fails: no Libre 2 decoding |
| `libnative-algorithm-*`, `libnative-sensitivity-v110`, `libnative-encrypy-decrypt-v110`, `libnative-struct2json` | `src/mobileSi/jniLibs/<abi>/` | `siInit()` fails: Sibionics sensors do not open |
| `libCALCULATION.so` | `src/mobileSi/jniLibs/<abi>/` | CareSens Air algorithm not available |
| `liblibre_receiver_skb.so` (not named in the README) | `src/mobile/jniLibs/<abi>/` or `main` | Libreview receiver login and Clarity upload fail |

The screens do not load these libraries, so UI work should be possible without them (unverified).

## Tests and lint

- One test, `src/test/java/tk/glucodata/ActivityDisplayTest.java`: a `main()` method, no JUnit and no test dependency. `testMobile...DebugUnitTest` will not run its checks. This works:
  ```sh
  mkdir -p /tmp/t && cd Common/src && javac -d /tmp/t test/java/tk/glucodata/ActivityDisplayTest.java mobile/java/tk/glucodata/ActivityFormat.java && java -cp /tmp/t tk.glucodata.ActivityDisplayTest
  ```
- No instrumented tests. Native tests outside the Gradle build: `cpp/activity/tests`, `cpp/air/tests`.
- Lint: `:Common:lintMobileLibre3SiDexNogoogleDebug`; `abortOnError false`, no `lint.xml`. No formatter config: match the file you are editing.

## Ignore (author's scratch files)

- Repo root: `addgit.sh`, `mkgit.sh`, `backup.txt`, `dirs.*`, `tasks.txt` (old task list), `debug.sh`, `makeapk.sh`, `over.sh`, `Makefile`, `google*.html`, `index.html`.
- `AndroidManifest.xml.*` (only the plain `.xml` is used), `*.bak`, `*.zonder`, `src/main/aapt.txt`.
- `src/main/cpp/` top level: `*.txt` except `CMakeLists.txt`, `*.sh`, `*.sed`, `*.grep`, `Makefile*`. Not `used/`: its headers are included by the native code.
