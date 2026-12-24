# Native graph and menu renderer

Draws the main screen of the app (graph, current value, four popup menus, statistics, amount list, scan result/error screens) with NanoVG on OpenGL ES 2. Settings, dialogs, keyboards and date pickers are Android views laid over it. Facts below were read from the code, not tested on a device, unless marked otherwise.

`J/` = `Common/src/main/java/tk/glucodata/`, `M/` = `Common/src/mobile/java/tk/glucodata/`.

## Render path

1. `J/MainActivity.java` `startdisplay()` creates `GlucoseCurve` (a `GLSurfaceView`) and makes it the content view. Overlays are added with `addMyContentView`.
2. `J/MyRenderer.java`: `onSurfaceCreated` -> `Natives.initopengl(small, menu, density, head)`; `onSurfaceChanged` -> `Natives.resize`; `onDrawFrame` -> `Natives.step()`, or `Natives.badscan(...)` after a failed scan.
3. `javacurve.cpp` holds the JNI functions (`fromjava(name)` macro). `step` -> `appcurve.onestep(genVG)`.
4. `JCurve::onestep` (`appcurve.cpp`) picks one screen: scan result (`showoldscan`), amount list (`shownumlist`), else `withredisplay` -> `graphpercentiles` (if `showpers`) or `displaycurve`, then `showtext` for an open menu.
5. `step` returning 1 (`STEPBACK`) means a modal native screen is up: `onTouchEvent` then only tests its OK button (`Natives.isbutton`).

Rendering is on demand (`RENDERMODE_WHEN_DIRTY`); there is no animation loop. Redraws come from Java `requestRender()` / `Applic.app.redraw()`, from native `render()` (`javacurve.cpp`; does nothing while `setpaused(null)` is in effect), and once a minute from `ACTION_TIME_TICK` (`Applic.domintime`).

Threading: drawing runs on the GL thread, but `tap`, `longpress`, `translate`, `xscale` and the setters run on the UI thread and change the same `appcurve`. The summary graph is built on a detached thread (`makesummarygraph`), which calls Java `summaryready()` when done.

## Files

| File | Role |
|---|---|
| `JCurve.hpp` | `struct JCurve`: all view state (time range, toggles, sizes, insets, fonts, unit), colour getters, rotation logic. `AppCurve appcurve` is the on-screen instance |
| `curve.hpp` | Colour constants, default palette `allcolors`, time formatting |
| `curve.cpp` | `displaycurve` and its parts: `showsaverange`, `timelines`, `glucoselines`, `showlineScan`, `histcurve`, `showScan`, `showbluevalue`, `showlastsstream`, `showvalue`, `drawarrow`; also `initfont`, `setfontsize`, `createcolors`, `setlocale`, `drawText` |
| `appcurve.cpp` | App only: GL setup, menus (`showtext`, `showtextPortrait`, `doehier`), touch, scan/error screens, list paging, resize and insets |
| `javacurve.cpp` | JNI, `JNI_OnLoad`, calls back into Java. Not only graph code: also glucose callbacks and speech |
| `percentile.cpp` | Statistics text and bar (`otherstats`, `showbar`), percentile graph (`showpercentiles`), and PNG rendering for the web server |
| `numdisplayfuncs.hpp` | Amounts (insulin, carbs...) and meals on the graph: `NumDisplay::showNums`, `mealdisplay` |
| `shownums.cpp` | Rows and columns of the amount list. Its buttons are Android views (`GlucoseCurve.getnumcontrol`) |
| `search.cpp` | Finds values/amounts and moves the graph to them. The search form is Android views |
| `scriptFonts.cpp` | Fallback fonts from `/system/fonts` for non-Latin scripts in labels |
| `fonts.h` | Embedded glyph font used first for menu text (`MENUARROWS`) |
| `nanovg/` | Vendored NanoVG, plus `nanovg_rt.h`, a software renderer used for PNGs |

Much state is outside `JCurve`, as globals reached by `extern`: `genVG`, `nrmenu`, `selmenu`, `menupos`, `numlist`, `showpers`, `showsummarygraph`, `tapx`, `tapy`, `selshown`, `scantoshow`, `usedtext`.

## Touch

`GlucoseCurve.GestureListener` converts to graph coordinates (`graphX`/`graphY`) before calling native code.

- **Tap**: `screentap`. Order: "Show" (hidden sensors) button, amount list row, open menu, meal, speak value/date (talk-on-touch only), then a 10dp strip at the left/right edge = previous/next screen. Otherwise it only stores `tapx`/`tapy`; the *next frame* selects a point within 24dp (22 on Wear), or else opens a menu.
- **Which menu**: `getmenu` splits the graph width into 4 invisible zones (2 on Wear). Nothing on screen hints at this.
- **Long press**: within `3*smallfontsize` of an edge = day back/later; on an amount = edit; on a glucose point = sensor info (`Sensors.show`) or the scan screen; on a label row = new amount.
- **Drag**: horizontal scrolls time; vertical rescales glucose (top half moves the maximum, bottom half the minimum). **Pinch** zooms time, 10 minutes to 30 days. `fixatex`/`fixatey` disable zooming. **Fling** jumps in time.

## Menus: native item to Java action

Labels are `usedtext->menustr[menu][item]`. `menutap` -> `JCurve::doehier(menu, item, right)` either handles it and returns `-1`, or returns `menu + item*0x10`. `onSingleTapUp` decodes `choice & 0xf` (menu) and `choice >> 4` (item) in a `switch`. Special returns: `-2` ignore, `-3` redraw, low nibble `0xe` = open amount (`pos<<16 | base<<8`).

| Menu | Items (phone) | Handled in |
|---|---|---|
| 0 | ChatGPT, Menus, Watch, Sensor, Settings, Photo/About, Close, Stop Alarm | Java `case 0` |
| 1 | Export, Mirror, New Amount, List, Statistics, Talk, Float | Java `case 1`; List and Statistics also set native state |
| 2 | System UI, Scans, Stream, History, Amounts, Meals, Dark mode | native; Java `case 2` only adjusts system bars |
| 3 | current time/value (= go to now), Search, Date, Day back/later, Week back/later | native, except Search and Date (Java `case 3`) |

In menu 2, Scans/Stream/History have two toggles: tapping the right half switches the normal series, the left half the calibrated one (mirrored for RTL).

"Stop Alarm" must stay last in `menustr0`: `getmenulen` hides the last item when no alarm is active.

The phone also has a **complete Android-view version of these menus**: `M/Menus.java` + `Common/src/mobile/res/layout/menus.xml` (menu 0 > Menus). It uses `Natives.setshow*`, `settonow`, `makepercentages`, etc., so all actions are already callable from Java. It forces landscape where it can.

## Recipes

**Change a data colour default**: edit `allcolors` in `curve.hpp`. This only affects new installs, because colours are saved in `settings->data()->colors`. For existing users add a step in `createcolors()` with a higher `colorscreated` number; that overwrites their choices.
- Slots: 0-39 light, 40-79 dark (`startbackground`); `getcolor(i)` adds `startincolors`. Dark defaults are RGB inversions of the light ones.
- Low indexes are label types; sensor series use `segcolor(sensorindex, seg)` in `displaycurve`, so a series' colour depends on the sensor's index.

**Change a fixed colour**: edit the constants in `curve.hpp` or getters in `JCurve.hpp` (`getwhite` = background, `getblack` = text, `getgray`, `getthreehour`, `getmenucolor`). Out-of-range band: `unsavecolor`; low line: `lowlinecolor`; "now" line: `dooryellow`; age fill: `getoldcolor`; stats bar: `cols` in `showbar`. The gray/lightred/dooryellow/threehour slots written by `createcolors` are not read when drawing.

**How users pick colours**: Settings > colours (`SetColors.java`, mobile and wear versions). The user taps a point or amount, drawing sets `lasttouchedcolor`, and the picker calls `Natives.setlastcolor`, which writes the slot for the current mode only.

**Dark mode**: `Natives.setInvertColors` -> `setinvertcolors`; saved. It is separate from the Android theme used by the overlay views, and also switches the font (light: `blackfont`, Roboto Black; dark: `whitefont`, Roboto Regular).

**Text sizes and strokes**: sizes come from AppCompat dimens in `Applic.needsnatives()`; derived sizes and stroke widths are set in `JCurve::setfontsize`. NanoVG runs at pixel ratio 1, so multiply by `density`. Menu rows are 48dp, shrunk by `withbottom()` if the longest menu would not fit.

**Add a menu item** (phone):
1. Enlarge `menustrN[...]` in `jugglucotext.hpp`.
2. Append the label in *every* `*jugglucotext.cpp`. Do not insert in the middle: any file you miss shifts its labels against the actions.
3. Extend the matching `menuopt*` array (and `premenuopt1` for menu 2) in `appcurve.cpp`; `nullptr` = no checkbox.
4. Handle it in the non-Wear `doehier`, and in the `switch` in `GlucoseCurve.onSingleTapUp` if Java must act.
5. Mirror it in `Menus.java`, `menus.xml` and `strings.xml`.

Wear has its own arrays (`menustr0[5]`, `menustr2[4]`), `menuopt0` and `doehier`.

**Add a translated string**: add a field to `struct jugglucotext`, then `.field=` in every language file *in declaration order*, inside the same `#ifdef` blocks. A language that omits it gets an empty string, not English.

**Add a language**: copy a file, name the struct `xxtext`, end with `addlang(xx)`, add the file to both the `g` and `juggluco` targets (and `depfiles`) in `../CMakeLists.txt`, and add fonts in `initfont`/`setlocale` if needed. Android strings are separate (`res/values-xx/strings.xml`).

**Arabic and Persian**: edit `ar`/`fajugglucotext.cpp` (strings wrapped in `RTL(...)`). Never edit `*gen.cpp`: CMake regenerates them with `../rtlpp.cpp` (needs ICU on the host).

## Traps

- **Portrait is a rotated landscape.** With `rotateText` on, the graph is turned a quarter: logical x is physical vertical. Use `drawText()` for upright graph labels, and check `portraitReadable()` for placement. `graphRotationMode()` must match the Java conversion. Statistics and the amount list avoid the rotation with `PhysicalPortraitLayout`.
- **Shared with PNG output.** The web server (`x/curve`, `x/stats`, `x/summarygraph`, `x/report`) creates its own `JCurve` and calls `displaycurve`, `showpercentiles`, etc. (`getCurveImage` in `percentile.cpp`), using the same saved colours. Visual changes there show up in PNGs too.
- **Shared with the desktop `juggluco` program.** It compiles `curve.cpp`, `percentile.cpp`, `scriptFonts.cpp` and the translations without `JUGGLUCO_APP`; guard app-only code.
- **Shared with watches.** The `wear` and `small` flavors both define `WEAROS` and run this renderer with two menus and no statistics, search or amount list. The Wear watch face and complications draw separately.
- Other switches: `DOESSEARCH` (phone app only), `DONTTALK` (set for non-app builds), `NOCUTOFF`/`NOLEFT` (Wear), `SIBIONICS` (Photo instead of About).
- The floating window, notification and widgets are drawn by Java, not here.
