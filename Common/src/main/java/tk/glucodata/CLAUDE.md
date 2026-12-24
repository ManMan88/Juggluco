# tk.glucodata (src/main): Android UI architecture

Read this before touching UI. Sensor/BLE classes in this package (`SensorBluetooth`, `*GattCallback`, `BleMirror*`,
`Libre*`, `ScanNfcV`, ...) are documented in `src/CLAUDE.md`. Settings screens: `settings/CLAUDE.md`.
Facts come from reading the code; nothing was run. "Phone" = flavor `mobile`; `isWearable` = `BuildConfig.isWear==1`.

## Big picture
- One activity, `MainActivity` (AppCompat, `singleTask`). No fragments, no Compose, no Material library on phone
  (`com.google.android.material` is `wearImplementation` only). ZXing's capture activity is the other phone activity.
- `MainActivity.startdisplay()` does `setContentView(curve)`; `curve` is `GlucoseCurve`, a `GLSurfaceView`
  (`RENDERMODE_WHEN_DIRTY`). C++ draws the graph, statistics, entered-amount list, scan results and the four tap menus.
- Every other screen is a View overlay added on top with `act.addMyContentView(view, params)`, and removed with
  `Settings.removeContentView(view)`. The graph stays underneath.
- `addMyContentView` also runs `DynamicThemeUtils.applyTheme(view)` (restyles all Buttons) and `makeTextSelectable`
  (makes every TextView selectable and installs a touch listener on clickable ones). Plain `addContentView` skips both.

## Screen stack and Back
- `MainActivity.backrun` is a static `Deque<Runnable>`. Opening a screen calls `setonback(closer)`.
- Close button: either `MainActivity.doonback()` (pops and runs the closer), or `poponback()` plus manual cleanup. Never both.
- System Back -> `backinapp()`: first a native modal (`curve.render.stepresult & STEPBACK` -> `Natives.pressedback()`),
  else `doonback()`, else default Back.
- A child screen hides its parent (`setVisibility(GONE)`) or disables it (`RingTones.EnableControls(parent,false)`);
  its closer must restore it. Many closers also save values, so closing = saving.
- `onConfigurationChanged` (rotation, font scale, uiMode, locale are all in `configChanges`) calls `removeconfig()`,
  which runs ALL closers, then `curve.configurationChanged`. Open screens therefore close (and save) on rotation;
  only `Menus` rebuilds itself. Theme/profile changes call `act.recreate()`.

## Layout.java, the custom container
- `new Layout(ctx, placer, View[] row0, View[] row1, ...)`: rows of views, spread across the full width and height,
  baseline aligned. `placer` is `(view,w,h)->int[]{w,h}` and can also move the view with `setX/setY`.
- `.portraitLayout(rows...)`: alternative rows for portrait using the same views. Without it portrait reuses landscape rows.
- `.systembarPadding(...)` / `.systembarMargins(...)`: insets from the static `MainActivity.systembarLeft/Top/Right/Bottom`.
- `Layout.getMargins(view)`: get or create MarginLayoutParams. Rows are reversed automatically when `MainActivity.rtl`.
- `util.getbutton/getlabel/getcheckbox/getradiobutton` create the controls; `CheckDirectionBox/Radio` are RTL-aware.
- Main-app XML layouts are few: `menus`, `ambilwarna_dialog`, `bluesensor`, `librenumoptions`, spinner items, RemoteViews.

## Menus: two implementations of the same items
1. Native: tapping empty graph selects one of 4 columns by x (`getmenu`, `cpp/curve/appcurve.cpp`). Labels are
   `menustr0..3` in `cpp/curve/*jugglucotext.cpp`; native actions are in `JCurve::doehier`.
2. Java: `mobile/.../Menus.java` + `mobile/res/layout/menus.xml` (7x7 GridLayout), opened by left menu -> Menus, and
   automatically in `onStart` when TalkBack is on. It forces landscape where Android allows it.
   `Menus.on` stays true while a child is open, so closers must call `Menus.show(act)` if it is set.

## Tap -> native -> Java
`GestureListener.onSingleTapUp` -> `graphX/graphY` (undo graph rotation) -> `Natives.tap(x,y)` -> `JCurve::screentap`.
Return: `-1` redraw, `-2` ignore, else `menu = v & 0xf`, `item = v >> 4`, dispatched by the `switch` in `GlucoseCurve`.
`0xe` = edit an entered amount (base in bits 8-11, position from bit 16). Changing a menu item means editing: `menustr*`
(all languages), `doehier`, the Java `switch`, `Menus.java`, `menus.xml`.
Scroll/scale/fling/long press -> `Natives.translate/xscale/flingX/longpress`. After changing native state call
`requestRender()`. C++ calls back by name via JNI (`summaryready`, `showsensorinfo`, `Applic.doglucose`, ...): `@Keep` methods must
keep name and signature.

## Phone screens
| Screen | Class (m = src/mobile) |
|---|---|
| Graph, search, list controls | `GlucoseCurve` (`startsearch`, `getnumcontrol`) |
| Enter/edit amount, own numeric keypad, date/time pickers | `NumberView` |
| Meals, ingredients | m `Meal` |
| Sensor list/details; none in use | `bluediag`, `Sensors`; m `MirrorSensors` |
| Settings, alarms, profiles, display, exchanges | `settings/Settings` |
| Alarm sound, reminders | `RingTones`, `setNumAlarm` |
| Calibration | `settings/Calibration`, `CalibrateList` |
| Mirror connections | `Backup`, `TurnServer` |
| Watch, Garmin, Wear OS | m `Watch`, `GarminStatus`, `GarminAlarms`, `Wearos` |
| Statistics, export, IOB | m `Stats` (native drawing + buttons), `Dialogs`, `IOB` |
| Nightscout upload; web server; LibreView; Clarity | `NightPost`; m `Nightscout`, `Libreview`, `Clarity` |
| Talk, floating config | `Talker`; m `FloatingConfig` |
| Theme, graph colours, labels, shortcuts | m `settings/SelectTheme`, `SetColors`, `LabelsClass`, `Shortcuts` |
| Bluetooth meters, activities, chat | m `MeterList`, `ActivitySettings`, `JugglucoChat` (own Dialog window) |
| Help/intro (HTML strings, searchable) | `help` |

## Themes, colours, size, orientation
- Two unrelated systems. Views: `AppTheme` enum (55 styles, `mobile/res/values/styles.xml`), stored as an ordinal in
  `Natives.getTheme()`: never reorder the enum. Graph: `Natives.getInvertColors()` ("Dark mode") plus native colours.
- No `values-night`; system dark mode is ignored. On settings migration, `settings.hpp darkmode2profile()` picks a RANDOM
  theme (0-54) and corner radius; by reading, a fresh install hits it too.
- `DynamicThemeUtils` replaces Button backgrounds in code. Screen background = `Applic.backgroundcolor` (theme
  `windowBackground`). Popups use `R.drawable.dialogbackground` / `helpbackground`.
- System bar icons are switched by hand: `themeLightBars()` for View screens, `lightBars(!getInvertColors())` for the graph.
- Sizes: `GlucoseCurve.metrics.density*N` in code; `Applic.needsnatives()` derives font sizes from appcompat dimens and
  sets `NumberView.smallScreen`.
- Phones stay landscape unless Display -> auto-rotate (`Natives.getRotate`) is on and system rotation is on
  (`applyScreenOrientation`). Large screens have special cases.
- Edge-to-edge only on API 30+. Bars hide via deprecated `setSystemUiVisibility` unless `Natives.getsystemUI()`.

## Strings
- Java: `main/res/values*/strings.xml` and `activity.xml`; phone-only `mobile/res/values*/html.xml` (help) and `chatgpt.xml`.
  English default + 20 translations: ar az be de es fa fr hi it ja ko nl pl pt ru sv tr uk uz zh. Many are incomplete
  (pt has 242 of 641 in strings.xml) and fall back to English. Lint does not abort the build.
- Add a string: `values/strings.xml`, then translations. A string used by shared code must be in `main`, or in both `mobile` and `wear`.
- Text drawn by C++ is separate: `cpp/curve/jugglucotext.hpp` + one `<lang>jugglucotext.cpp` each.
- New language: also `xml/locales_config.xml` and `Settings.supportedlanguages`.

## Outside the activity
- `Notify`: channels, alarms, foreground notification. `RemoteGlucose` paints value + arrow into a Bitmap for RemoteViews;
  shared by notifications and `mobile/GlucoseWidget`.
- Status-bar icon: if `BuildConfig.minSDK>=23` (google flavors) `StatusIcon` draws it. Nogoogle builds (minSDK 21) use
  719 prerendered `glucose_*.png` per density via `GlucoseDraw`. They live in `mobileNosi/res`;
  `mobileSiNogoogle/res` is a symlink to it. Do not delete them as unused.
- `Floating`: a `View` in a `TYPE_APPLICATION_OVERLAY` window, painted in `onDraw`.

## Wear constraint
Everything here compiles for `mobile`, `wear` and `small`. Same-named classes in `src/mobile` and `src/wear` (stubs or
variants; `src/small` is largely symlinks to wear) supply per-device behaviour: `Menus`, `Stats`, `Meal`, `Specific`,
`DynamicThemeUtils`, `SelectTheme`, `Dialogs`, ... A method called from main must exist in all of them.
To make a shared screen phone-only, move the class out of `main` and add a wear version; one class cannot exist in both.
