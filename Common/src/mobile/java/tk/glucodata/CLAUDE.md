# Phone-only package

Classes only in the phone app (`mobile` flavor). How screens are built (`Layout`, `addMyContentView`, `setonback`) is in `Common/src/main/java/tk/glucodata/CLAUDE.md`. Data flow, AAPS and the do-not-break list are in `Common/src/CLAUDE.md`. Facts read from the code, not tested on a device.

Most classes here have a stub with the same name in `Common/src/wear/java/tk/glucodata/`. If shared code in `main` calls a new method, add it to the stub too. `main` guards most calls with `if(!isWearable)`, but both variants must still compile.

## New UI (`ui/`, checked on an emulator)

`NewUi` lays `ui/Shell` over the graph: tabs Now, History, Statistics and More, pages (`Pages`, `Alarms`) and sheets. The older screens open on top of it. `UiLink` is the only door from `ui/` to the older classes. Rules without Android in them (`Readings`, `SensorState`, `ExtraRules`, `AapsEntry`, `AapsBoard`) have unit tests in `src/testMobile`. End-to-end tests are in `src/androidTestMobile`.

**Data from AAPS** (`AapsReceiver`, off until the user turns it on; the receiver is disabled in the manifest until then):
- `info.nightscout.androidaps.status` has `iob` and `cob` (-1 when unknown). AAPS 3 sends it when Samsung Tizen is on in Config Builder > Synchronization.
- `info.nightscout.client.NEW_FOOD` has the extra `treatments`. AAPS 3 sends it when xDrip+ is on in the same list. It holds doses and carbs of the last day, and sends a changed one again.
- They are only shown. Never use them for alarms or calculations, and never upload them or add them to the entries of the user. They are in their own database, `aaps.db`.
- Numbers on board older than 15 minutes are not shown.
- Some pumps first give a dose without `pumpId`, and later the confirmed one with `pumpId` and another time. `AapsEntry.replacedBy` finds the first, so that one dose is not shown twice.

**Extra alarms** (`ExtraAlarms`, kinds 9 to 11 in `AlarmKinds`): falling fast, rising fast, sensor ends. Their settings are in the shared preferences `ui`, not in the native settings. `SuperGattCallback.dowithglucose` calls them last, after the AAPS broadcast. A reading in range ends other glucose alarms, but not these.

## Older UI (safe to restyle)

| Class | Screen |
|---|---|
| `Menus` | Android-view version of the menus, opened from the left menu and automatically with TalkBack. The normal menus are drawn in C++ (`main/cpp/curve`) |
| `Dialogs` | Export and other curve dialogs |
| `Stats` | Statistics buttons and choice of the number of days |
| `Display` | Display options |
| `FloatingConfig` | Settings of the floating glucose window (`main` `Floating`) |
| `GlucoseWidget` | Home screen widget, see below |
| `settings/SelectTheme`, `AppTheme`, `DynamicThemeUtils` | Theme choice and application |
| `settings/SetColors` | Curve colours |
| `settings/LabelsClass`, `LabelListHolder`, `Shortcuts` | Labels for amounts, shortcuts |
| `settings/LibreNumbers`, `LibreNumberHolder` | Maps labels to insulin/carb types for Libreview, Nightscout and the web server |
| `Meal`, `MealItemViewHolder`, `MealDatabaseViewHolder`, `IngredientViewHolder` | Meals and ingredients |
| `IOB`, `InsulinTypeHolder` | Insulin type per label for insulin on board |
| `JugglucoChat` | ChatGPT screen (large, native backend) |
| `Watch`, `Wearos`, `GarminStatus` | Watch settings |

Mapping screens (`LibreNumbers`, `IOB`, `LabelsClass`) decide what is sent as insulin or carbs. Restyle them, but keep label indexes and saved values unchanged.

`GlucoseWidget.update()` is called inside `SuperGattCallback.dowithglucose` **before** the AAPS broadcast, so it must never throw. It draws with `RemoteGlucose`, which the notification also uses.

## Integrations

| Class | Role | Switched on by |
|---|---|---|
| `HealthConnection.kt`, `GlucoseList`, `GlucoseIterator` | Writes glucose to Health Connect (API 28+) in batches of 500. Asks permission through `LaunchShit.kt` | Exchange data > Health Connect |
| `ActivityHealth.kt`, `ActivitySettings`, other `Activity*` | Reads exercise from Health Connect. Not Android `Activity` classes | Exchange data > activities |
| `Libreview`, `LibreReceiverApi`, `LibreReceiverPss` | LibreView upload and account id. **Libre 3 activation needs the account id** | Exchange data > Libreview |
| `Clarity*` | Dexcom Clarity | Exchange data > Dexcom Clarity |
| `Nightscout`, `WebPageUpload` | Settings of the local web server | Exchange data > Web server |
| `XInfuus`, `EverSense` | Broadcasts, contracts in `Common/src/CLAUDE.md` | Exchange data |
| `WearInt`, `watchdrip` | xDrip watch protocol for Watchdrip+ | Watch > Watchdrip |
| `Gadgetbridge` | Sends glucose disguised as a weather broadcast | Watch > GadgetBridge |
| `nums/AllData`, `nums/DirectGarminIQ`, `Garmin*` | Garmin watch app (Kerfstok): glucose, amounts, alarms, and Libre 3 connected directly to the watch | Watch > Kerfstok |
| `Wearos` + `main` `MessageSender.kt`, `MessageReceiver.kt` | Wear OS link, choice of phone or watch as sensor owner | Watch > WearOS |

"Exchange data" is built by `Settings.exchanges` in `main`. The Watch screen is `Watch.show`.

Package and field names under `com/eveningoutpost/dexdrip/...` and `nodomain/freeyourgadget/...` are parcel formats of other apps. Do not move or rename them.

## Pens and glucose meters

- `NovoPen/Scan.onTag`: reads insulin pens by NFC. Protocol in `NovoPen/opennov/`. `setInsulin` is the dialog that chooses a label and saves the doses.
- `BluetoothGlucoseMeter`, `GlucoseMeterGatt`, `MeterScanner`: Bluetooth fingerstick meters, started from `Applic.initbluetooth`. `MeterList`, `MeterConfig`, `DeviceList` are their screens.

## Risky here

- `GlucoseAlarms`: loss-of-signal handling and reconnection of all sensors, not a UI class.
- `nums/AllData` (5000 lines) and `Garmin*`: protocol code, also called for every reading.
- `Wearos` radio buttons move the sensor between phone and watch. Keep the order of calls when restyling.
- `Flash`: camera light used by alarms.
