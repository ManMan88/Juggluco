# settings: how settings screens work

Read `../CLAUDE.md` first (overlays, back stack, `Layout`). No PreferenceFragment, no XML: all hand-built views.

## Files
- `Settings.java` (shared with wear/small): main page and most subpages, plus static helpers used app-wide
  (`removeContentView`, `editoptions`, `str2float`, `float2string`, `getGenSpin`).
- `Calibration`, `Broadcasts` (receiver selection), `LogConfig` (only when `doLog`): shared.
- `src/mobile/.../settings/`: `SelectTheme`, `AppTheme`, `SetColors`, `LabelsClass`, `LibreNumbers`, `Shortcuts`.
  Wear has its own same-named `SelectTheme`, `SetColors`, `LabelsClass`, `LibreNumbers`, `Shortcuts`.

## Methods in Settings.java
| Method | Page |
|---|---|
| `set(act)` | entry point (left menu, `Menus`, first run when no unit is set) |
| `mksettings` | main page: unit, NFC, buttons to everything else |
| `displaysettings` | graph/target range, scaling, rotation, language, theme, colours |
| `alarmsettings` / `advancedalarm` | low/high/loss alarms; very low/high and forecast alarms |
| `scheduleProfiles` / `changeProfile` / `setProfile` | profiles by time of day |
| `exchanges` | broadcasts, uploads, web server, LibreView, Health Connect, mirror |

The main page cannot be closed until mmol/L or mg/dL is chosen (`Closerun`).

## Page pattern
1. Create controls: `getcheckbox(ctx,R.string.x,Natives.getX())`, `getbutton`, `getlabel`, `EditText`, `getGenSpin`.
2. Arrange rows twice: phone landscape in the `Layout` constructor and portrait in `.portraitLayout(...)`.
   Shared pages have a third arrangement in the `if(isWearable)` branch.
3. Set `Applic.backgroundcolor` (full page) or `R.drawable.dialogbackground` (popup); add `systembarPadding`; wrap in `ScrollView`.
4. `context.addMyContentView(...)`, then `MainActivity.setonback(closer)`; Close triggers the same closer.

When values are saved differs per control: checkboxes usually write at once in their listener; text fields (ranges,
threshold, alarm levels) are saved by the closer, so Back also saves. In `displaysettings` the two "manually scale"
boxes are also saved only on close. There is no cancel on these pages.

## Storage
- Settings live in C++: `settings->data()->field` in struct `Tings` (`src/main/cpp/settings/settings.hpp`), an mmapped
  `settings.dat`. Setters write straight into the map. `Natives.java` declares the JNI getters/setters.
- The struct layout IS the file format. Never insert, remove, resize or reorder fields. Append at the end (see the
  comment above `clarity`), or use an unused `reserved*` field after checking it was never written.
- Defaults: new memory is zero, so name a flag so that `false` is the old behaviour (example: `dontshowalways`). Other
  defaults need a step in the `initVersion` upgrade code in the `Settings` constructor.
- Per-profile values (alarms, talk, theme, `invertcolors`, `isOval`, `radius`) are also copied to/from `AlarmProfile`
  (`setproel` lists); a new per-profile setting needs that too.
- SharedPreferences is used only by a few phone integrations (Garmin classes, `ActivitySettings` mapping), not for settings here.

## Add one boolean setting, end to end
Model: `rotateText`.
1. `cpp/settings/settings.hpp`: add the field under the rules above.
2. `cpp/settings/javasettings.cpp`:
   ```cpp
   extern "C" JNIEXPORT void JNICALL fromjava(setMyFlag)(JNIEnv *env, jclass cl,jboolean val) {
       settings->data()->myFlag=val;
       }
   extern "C" JNIEXPORT jboolean JNICALL fromjava(getMyFlag)(JNIEnv *env, jclass cl) {
       return settings->data()->myFlag;
       }
   ```
   If the graph keeps a copy (as with `fixatex`, `invertcolors`), put the setter in `cpp/curve/javacurve.cpp` and update `appcurve`.
3. `Natives.java`: `public static native void setMyFlag(boolean val);` and `public static native boolean getMyFlag( );`.
   A name mismatch compiles but throws `UnsatisfiedLinkError` when called.
4. `main/res/values/strings.xml`: add the label (translations optional). If the page has a help text, extend it in
   `mobile/res/values/html.xml` (for example `displayhelp`).
5. In the page method:
   ```java
   var myflag=getcheckbox(context,R.string.myflag,Natives.getMyFlag());
   myflag.setOnCheckedChangeListener((b,isChecked)-> {
       Natives.setMyFlag(isChecked);
       context.requestRender();   // only if it changes the graph
       });
   ```
6. Add the view to the landscape rows AND the `.portraitLayout` rows (and the wear rows if wanted). A view left out of
   one of them silently disappears in that orientation.
7. Check: rotate with the page open, reopen it, restart the app, and compile a wear variant.

## Traps
- `EnableControls(parent,false)` before a popup must be undone in the popup's closer.
- `Spinner.onItemSelected` also fires on first layout; existing code compares with the initial position.
- `AppTheme` ordinals are persisted; add themes at the end only, and `randomTheme()` in `settings.hpp` hardcodes 55.
- `NumberView.gettimepicker` is the shared time picker; ringtone results return through `MainActivity.onActivityResult`.
