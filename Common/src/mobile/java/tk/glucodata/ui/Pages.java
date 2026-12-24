/*      This file is part of Juggluco, an Android app to receive and display         */
/*      glucose values from Freestyle Libre 2 and 3 sensors.                         */
/*                                                                                   */
/*      Juggluco is free software: you can redistribute it and/or modify             */
/*      it under the terms of the GNU General Public License as published            */
/*      by the Free Software Foundation, either version 3 of the License, or         */
/*      (at your option) any later version.                                          */
/*                                                                                   */
/*      Juggluco is distributed in the hope that it will be useful, but              */
/*      WITHOUT ANY WARRANTY; without even the implied warranty of                   */
/*      MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.                         */
/*      See the GNU General Public License for more details.                         */
/*                                                                                   */
/*      You should have received a copy of the GNU General Public License            */
/*      along with Juggluco. If not, see <https://www.gnu.org/licenses/>.            */

package tk.glucodata.ui;

import android.content.Intent;
import android.nfc.NfcAdapter;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.TimeZone;

import tk.glucodata.AapsReceiver;
import tk.glucodata.Applic;
import tk.glucodata.BuildConfig;
import tk.glucodata.Floating;
import tk.glucodata.Natives;
import tk.glucodata.NewUi;
import tk.glucodata.Notify;
import tk.glucodata.R;
import tk.glucodata.SendLikexDrip;
import tk.glucodata.UiLink;
import tk.glucodata.strGlucose;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/** Makes the page with a given name. A name can hold a number after a colon. */
final class Pages {
    /** A reading older than this is not sent again. */
    private static final long RESEND_WITHIN = 15 * 60;

    private Pages() {}

    static Screen make(Shell shell, String name) {
        int colon = name.indexOf(':');
        int number = colon < 0 ? 0 : Integer.parseInt(name.substring(colon + 1));
        switch (colon < 0 ? name : name.substring(0, colon)) {
            case PageStack.HISTORY: return new HistoryScreen(shell);
            case PageStack.STATISTICS: return new StatisticsScreen(shell);
            case PageStack.MORE: return new MoreScreen(shell);
            case "alarms": return Alarms.overview(shell);
            case "alarm": return Alarms.one(shell, number);
            case "sound": return Alarms.sound(shell, number);
            case "schedule": return Alarms.schedule(shell);
            case "reminders": return reminders(shell);
            case "sensor": return sensor(shell);
            case "newsensor": return newSensor(shell);
            case "calibration": return calibration(shell);
            case "iob": return iob(shell);
            case "export": return export(shell);
            case "find": return find(shell);
            case "sharing": return sharing(shell);
            case "aaps": return aaps(shell);
            case "nightscout": return Online.nightscout(shell);
            case "webserver": return Online.webServer(shell);
            case "display": return display(shell);
            case "floating": return floating(shell);
            case "talk": return talk(shell);
            case "help": return help(shell);
            case Shell.WELCOME: return Welcome.make(shell);
            default: return new NowScreen(shell);
        }
    }

    /** Opens a page, or an older screen when the name starts with an exclamation mark. */
    static void go(Shell shell, String name) {
        shell.hideKeyboard();
        switch (name) {
            case "!meal":
                if (UiLink.entriesLocked()) shell.say(shell.ui.str(R.string.ui_entries_locked), null);
                else UiLink.openMeal(shell.act);
                break;
            case "!labels": UiLink.openLabels(shell.act); break;
            case "!graph": shell.openClassicGraph(); break;
            case "!watch": UiLink.openWatch(shell.act); break;
            case "!meters": UiLink.openMeters(shell.act); break;
            case "!mirror": UiLink.openMirror(shell.act); break;
            case "!chat": UiLink.openChat(shell.act); break;
            case "!libreview": UiLink.openLibreview(shell.act); break;
            default: shell.open(name);
        }
    }

    /** Puts pages back at their start when another tab is chosen. */
    static void forget() {
        HistoryScreen.day = 0;
        MoreScreen.query = "";
    }

    static boolean welcomeBack(Shell shell) {
        return Welcome.back(shell);
    }

    static Screen failed(Shell shell) {
        Page page = new Page(shell, shell.ui.str(R.string.ui_page_failed), true);
        page.section(0);
        page.note(R.string.ui_page_failed_text);
        page.nav(R.string.ui_classic_graph, null, shell::openClassicGraph);
        return page;
    }

    private static final class Following extends Page {
        Runnable follow = () -> {};

        Following(Shell shell, int title) {
            super(shell, shell.ui.str(title), true);
        }

        @Override void update() {
            follow.run();
        }
    }

    /* ------------------------------------------------------------ sensor */

    private static Screen sensor(final Shell shell) {
        final Ui ui = shell.ui;
        long now = Shell.now();
        SensorState sensor = UiLink.sensor();
        strGlucose last = UiLink.lastGlucose();
        HomeState state = HomeState.of(sensor, last == null ? 0 : last.time, now);
        Following page = new Following(shell, R.string.ui_sensor);
        page.follow = shell::render;
        String serial = UiLink.sensorName();
        page.section(sensor.known ? SensorState.name(sensor.generation) : null);
        if (!sensor.known) page.note(R.string.ui_never_sensor_text);
        else {
            if (serial != null) page.info(R.string.ui_serial, serial);
            page.info(R.string.ui_started, shell.shortDate(sensor.start) + ", " + shell.clock(sensor.start));
            if (sensor.used) {
                page.add(new DaysBar(shell.ui, sensor, now).view);
                int days = sensor.daysLeft(now);
                String left = sensor.expired(now) ? ui.str(R.string.ui_ended_on, shell.shortDate(sensor.end))
                        : days == 0 ? ui.str(R.string.ui_ends_at, shell.shortDate(sensor.end), shell.clock(sensor.end))
                        : shell.act.getResources().getQuantityString(R.plurals.ui_ends_in_days, days, shell.shortDate(sensor.end), days);
                page.info(R.string.ui_ends, left);
            }
            if (state == HomeState.WARMING_UP)
                page.info(R.string.ui_first_reading, ui.str(R.string.ui_in_minutes, sensor.warmupLeft(now)));
            else page.info(R.string.ui_last_reading, sensor.last == 0 ? ui.str(R.string.ui_none) : shell.ago(sensor.last));
            if (sensor.used)
                page.info(R.string.ui_connection, ui.str(!Natives.getusebluetooth() ? R.string.ui_bluetooth_off
                        : state == HomeState.LOST ? R.string.ui_out_of_reach : state == HomeState.LIVE ? R.string.ui_bluetooth_good : R.string.ui_waiting));
        }
        if (state == HomeState.LOST && UiLink.canReconnect())
            page.primary(R.string.ui_reconnect, () -> {
                UiLink.reconnect();
                shell.say(ui.str(R.string.ui_reconnecting), null);
            });
        page.section(0);
        page.nav(R.string.ui_start_new_sensor, ui.str(R.string.ui_start_new_sensor_sub), () -> shell.open("newsensor"));
        if (UiLink.hasCamera()) page.action(R.string.ui_read_code, ui.str(R.string.ui_read_code_sub), () -> UiLink.scanCode(shell.act));
        page.section(R.string.ui_manage);
        page.toggle(R.string.ui_receive_bluetooth, null, Natives::getusebluetooth, on -> {
            if (on) {
                shell.act.setbluetoothmain(true);
                return;
            }
            shell.ask(ui.str(R.string.ui_bluetooth_off_ask), ui.str(R.string.ui_bluetooth_off_text), ui.str(R.string.ui_turn_off), () -> {
                shell.act.setbluetoothmain(false);
                shell.render();
            });
        });
        page.nav(R.string.ui_calibration, ui.str(Natives.getDoCalibrate() ? R.string.ui_on : R.string.ui_off), () -> shell.open("calibration"));
        page.nav(R.string.ui_connection_details, ui.str(R.string.ui_connection_details_sub), () -> UiLink.openConnection(shell.act));
        final String finish = UiLink.sensorToFinish();
        if (finish != null)
            page.danger(R.string.ui_stop_sensor, () -> shell.ask(ui.str(R.string.ui_stop_sensor_ask, finish), ui.str(R.string.ui_stop_sensor_text),
                    ui.str(R.string.ui_stop_sensor_yes), () -> {
                        UiLink.finishSensor(shell.act, finish);
                        shell.render();
                    }));
        return page;
    }

    private static Screen newSensor(final Shell shell) {
        final Ui ui = shell.ui;
        Page page = new Page(shell, ui.str(R.string.ui_start_a_sensor), true);
        NfcAdapter nfc = NfcAdapter.getDefaultAdapter(shell.act);
        page.body.addView(new SensorPicture(shell.act, ui.p), ui.top(new LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(shell.landscape() ? 120 : 210)), 20));
        boolean ready = nfc != null && nfc.isEnabled();
        page.loose(ui.text(ui.str(nfc == null ? R.string.ui_no_nfc : ready ? R.string.ui_hold_phone : R.string.ui_nfc_off), 24, Ui.BOLD, ui.p.ink), 24);
        TextView text = ui.text(ui.str(nfc == null ? R.string.ui_no_nfc_text : ready ? R.string.ui_hold_phone_text : R.string.ui_nfc_off_text), 17, Ui.REGULAR, ui.p.muted);
        text.setLineSpacing(0, 1.3f);
        page.loose(text, 8);
        if (nfc != null && !ready)
            page.loose(ui.primary(ui.str(R.string.ui_nfc_settings), () -> {
                try {
                    shell.act.startActivity(new Intent(Settings.ACTION_NFC_SETTINGS));
                } catch (Throwable th) {
                    shell.say(ui.str(R.string.ui_not_available), null);
                }
            }), 20);
        page.section(R.string.ui_before_you_start);
        page.note(R.string.ui_account_text);
        page.nav(R.string.ui_libreview, ui.str(Natives.getlibreAccountIDnumber() > 0 ? R.string.ui_account_set : R.string.ui_account_not_set),
                () -> UiLink.openLibreview(shell.act));
        if (UiLink.hasCamera()) {
            page.section(R.string.ui_other_sensors);
            page.action(R.string.ui_read_code, ui.str(R.string.ui_read_code_sub), () -> UiLink.scanCode(shell.act));
        }
        return page;
    }

    private static Screen calibration(final Shell shell) {
        Ui ui = shell.ui;
        Page page = new Page(shell, ui.str(R.string.ui_calibration), true);
        page.section(R.string.ui_fingerstick);
        page.toggle(R.string.ui_use_calibrated, ui.str(R.string.ui_use_calibrated_sub), Natives::getDoCalibrate, on -> {
            Natives.setDoCalibrate(on);
            if (on) Natives.setshowcalibratedstream(true);
            shell.act.requestRender();
        });
        final int blood = Natives.getbloodvar();
        List<String> labels = UiLink.labels();
        if (blood >= 0 && blood < labels.size())
            page.nav(R.string.ui_add_fingerstick, ui.str(R.string.ui_add_fingerstick_sub), () -> shell.openAdd(null, blood, ""));
        page.section(R.string.ui_details);
        page.toggle(R.string.ui_calibrate_past, null, Natives::getCalibratePast, on -> {
            Natives.setCalibratePast(on);
            shell.act.requestRender();
        });
        page.toggle(R.string.ui_calibrate_a, null, Natives::getCalibrateA, Natives::setCalibrateA);
        page.choices(R.string.ui_fingerstick_label, labels.toArray(new String[0]), blood, i -> {
            Natives.setbloodvar((byte) i);
            shell.render();
        });
        return page;
    }

    /* ------------------------------------------------------------ data */

    private static int remindLabel = 0, remindBy = 22 * 60, remindHours = 6;

    private static Screen reminders(final Shell shell) {
        final Ui ui = shell.ui;
        final List<String> labels = UiLink.labels();
        Page page = new Page(shell, ui.str(R.string.ui_reminders), true);
        page.section(R.string.ui_active);
        int count = Natives.getNumAlarmCount();
        if (count == 0) page.note(R.string.ui_no_reminders);
        for (int i = 0; i < count; i++) {
            final Object[] alarm = Natives.getNumAlarm(i);
            if (alarm == null) continue;
            final float value = (Float) alarm[0];
            final short[] rest = (short[]) alarm[1];
            final String name = rest[3] >= 0 && rest[3] < labels.size() ? labels.get(rest[3]) : "?";
            String text = ui.str(R.string.ui_if_not_between, shell.minutesOfDay(rest[0]), shell.minutesOfDay(rest[1]));
            if (value > 0) text = ui.str(R.string.ui_more_than, AmountInput.format(value)) + ", " + text;
            page.nav(null, name, text, ui.str(R.string.ui_delete), () -> shell.ask(ui.str(R.string.ui_delete_reminder),
                    ui.str(R.string.ui_delete_reminder_text, name), ui.str(R.string.ui_delete), () -> {
                        for (int j = 0; j < Natives.getNumAlarmCount(); j++) {
                            Object[] now = Natives.getNumAlarm(j);
                            if (now == null || (Float) now[0] != value || !java.util.Arrays.equals((short[]) now[1], rest)) continue;
                            Natives.delNumAlarm(j);
                            break;
                        }
                        UiLink.scheduleChanged();
                        shell.render();
                        shell.say(ui.str(R.string.ui_reminder_deleted), () -> {
                            Natives.setNumAlarm(rest[3], value, rest[0], rest[1]);
                            UiLink.scheduleChanged();
                            shell.render();
                        });
                    }));
        }
        page.section(R.string.ui_new_reminder);
        if (remindLabel >= labels.size()) remindLabel = 0;
        page.choices(R.string.ui_for, labels.toArray(new String[0]), remindLabel, i -> {
            remindLabel = i;
            shell.render();
        });
        page.step(R.string.ui_not_entered_by, null, new Page.Stepper() {
            @Override public String text() {
                return shell.minutesOfDay(remindBy);
            }

            @Override public void step(int direction) {
                remindBy = Math.floorMod(Alarms.onGrid(remindBy, 30, direction), 1440);
            }
        });
        page.step(R.string.ui_look_back, null, new Page.Stepper() {
            @Override public String text() {
                return ui.str(R.string.ui_hours, remindHours);
            }

            @Override public void step(int direction) {
                remindHours = Math.max(1, Math.min(23, remindHours + direction));
            }
        });
        page.primary(R.string.ui_add_reminder, () -> {
            int before = Natives.getNumAlarmCount();
            Natives.setNumAlarm(remindLabel, 0, Math.floorMod(remindBy - remindHours * 60, 1440), remindBy);
            UiLink.scheduleChanged();
            shell.render();
            shell.say(ui.str(Natives.getNumAlarmCount() > before ? R.string.ui_reminder_added : R.string.ui_too_many), null);
        });
        return page;
    }

    private static final int[] INSULINS = {R.string.not, R.string.humaninsulin, R.string.aspart, R.string.lispro, R.string.glulisine,
            R.string.fiasp, R.string.urli, R.string.afrezza};

    private static Screen iob(final Shell shell) {
        final Ui ui = shell.ui;
        Page page = new Page(shell, ui.str(R.string.ui_iob), true);
        page.section(0);
        page.toggle(R.string.ui_show_iob, null, Natives::getIOB, on -> {
            if (!Natives.setIOB(on)) shell.say(ui.str(R.string.ui_iob_choose_first), null);
        });
        page.section(R.string.ui_how_it_works);
        page.note(R.string.ui_iob_text);
        page.section(R.string.ui_rapid_insulin);
        String[] names = new String[INSULINS.length];
        for (int i = 0; i < names.length; i++) names[i] = ui.str(INSULINS[i]);
        List<String> labels = UiLink.labels();
        for (int i = 0; i < labels.size(); i++) {
            final int label = i;
            if (Natives.getInsulinType(i) == 0 && UiLink.kind(i, labels.get(i)) != EntryKind.INSULIN) continue;
            LinearLayout rows = ui.column();
            rows.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
            rows.addView(ui.text(labels.get(i), 16, Ui.MEDIUM, ui.p.ink), Ui.wide());
            Flow flow = new Flow(shell.act, ui.dp(8));
            for (int t = 0; t < names.length; t++) {
                final int type = t;
                boolean on = Natives.getInsulinType(i) == t;
                TextView chip = ui.pill(names[t], 15, 44, on ? ui.p.accent : ui.p.soft, on ? ui.p.onAccent : ui.p.ink, () -> {
                    Natives.setInsulinType(label, type);
                    shell.render();
                });
                chip.setSelected(on);
                flow.addView(chip);
            }
            rows.addView(flow, ui.top(Ui.wide(), 10));
            page.add(rows);
        }
        page.nav(R.string.ui_other_labels, null, () -> UiLink.openInsulinTypes(shell.act));
        return page;
    }

    private static int exportPeriod = 0;

    private static Screen export(final Shell shell) {
        final Ui ui = shell.ui;
        final Page page = new Page(shell, ui.str(R.string.ui_export), true);
        final int all = (int) Math.max(1, (System.currentTimeMillis() - Natives.oldestdatatime()) / 86400000L + 1);
        final int[] days = {14, 90, Math.min(all, 20000)};
        page.section(R.string.ui_period);
        page.choices(R.string.ui_last, new String[]{ui.str(R.string.ui_days, 14), ui.str(R.string.ui_days, 90), ui.str(R.string.ui_all)}, exportPeriod, i -> {
            exportPeriod = i;
            shell.render();
        });
        page.section(R.string.ui_save_to_file);
        final TextView status = ui.text("", 15, Ui.MEDIUM, ui.p.accent);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        int[] names = {R.string.ui_export_entries, R.string.ui_scans, R.string.ui_bluetooth_readings, R.string.ui_sensor_history,
                R.string.ui_meals, R.string.ui_libreview, R.string.ui_activities};
        String[] files = {"amounts", "scans", "stream", "history", "meals", "libreview", "activities"};
        for (int type : new int[]{0, 2, 3, 1, 4, 5, 6})
            page.nav(names[type], null, () -> {
                status.setText("");
                UiLink.export(shell.act, type, files[type], days[exportPeriod], status);
            });
        page.loose(status, 14);
        return page;
    }

    private static boolean findBelow = true;
    private static float findLevel = Float.NaN;

    private static Screen find(final Shell shell) {
        final Ui ui = shell.ui;
        final boolean mmol = UiLink.mmol();
        final Page page = new Page(shell, ui.str(R.string.ui_find_value), true);
        page.section(R.string.ui_glucose);
        page.choice(R.string.ui_show_days, new String[]{ui.str(R.string.ui_below_label), ui.str(R.string.ui_above_label)}, findBelow ? 0 : 1, i -> {
            findBelow = i == 0;
            findLevel = Float.NaN;
            shell.render();
        });
        if (Float.isNaN(findLevel)) findLevel = GlucoseText.fromMgdl(findBelow ? UiLink.targetLow() : UiLink.targetHigh(), mmol);
        final LinearLayout list = ui.column();
        final int[] round = {0};
        final Runnable search = () -> {
            final int mine = ++round[0];
            final boolean below = findBelow;
            final float limit = GlucoseText.toMgdl(findLevel, mmol);
            final long now = Shell.now();
            shell.worker.execute(() -> {
                final List<Readings.Point> days = UiLink.mainReadings(now - 90 * 86400L, now).extremes(below, limit, TimeZone.getDefault(), 30);
                shell.inFront(() -> {
                    if (mine == round[0]) showFound(shell, list, days, below, mmol, now);
                });
            });
        };
        page.step(R.string.ui_level, null, new Page.Stepper() {
            @Override public String text() {
                return GlucoseText.inUnit(findLevel, mmol);
            }

            @Override public void step(int direction) {
                findLevel = GlucoseText.step(findLevel, direction, mmol, mmol ? 2.2f : 40f, mmol ? 27.5f : 500f);
                search.run();
            }
        });
        page.loose(list, 0);
        search.run();
        return page;
    }

    private static void showFound(final Shell shell, LinearLayout list, List<Readings.Point> days, boolean below, boolean mmol, long now) {
        Ui ui = shell.ui;
        list.removeAllViews();
        Page part = new Page(shell, "", false);
        part.section(R.string.ui_latest_days);
        if (days.isEmpty()) part.note(R.string.ui_nothing_in_90_days);
        for (final Readings.Point point : days) {
            final int day = TimeAxis.daysBetween(now, point.time, TimeZone.getDefault());
            part.nav(null, HistoryScreen.dayName(shell, day, point.time), ui.str(below ? R.string.ui_lowest_at : R.string.ui_highest_at, shell.clock(point.time)),
                    GlucoseText.format(point.mgdl, mmol), () -> {
                        HistoryScreen.day = day;
                        shell.open(PageStack.HISTORY);
                    });
        }
        Ui.clear(part.body);
        part.body.setPadding(0, ui.dp(18), 0, 0);
        list.addView(part.body, Ui.wide());
    }

    /* ------------------------------------------------------------ other apps */

    private static String sentWord(Shell shell) {
        long sent = SendLikexDrip.lasttime() / 1000;
        return shell.ui.str(sent == 0 ? R.string.ui_on_waiting : R.string.ui_last_sent, shell.ago(sent));
    }

    private static Screen sharing(final Shell shell) {
        final Ui ui = shell.ui;
        Following page = new Following(shell, R.string.ui_send_to_apps);
        page.follow = shell::render;
        page.section(R.string.ui_on_this_phone);
        page.nav(null, "AAPS", UiLink.sendsTo(Receivers::isAaps) ? sentWord(shell) : ui.str(R.string.ui_off), null, () -> shell.open("aaps"));
        page.toggle("xDrip+", ui.str(R.string.ui_glucose_only), () -> UiLink.sendsTo(Receivers::isXdrip),
                on -> sendTo(shell, "xDrip+", Receivers::isXdrip, on));
        if (UiLink.hasHealthConnect())
            page.toggle(R.string.ui_health_connect, ui.str(R.string.ui_health_connect_sub), Natives::gethealthConnect, on -> UiLink.setHealthConnect(shell.act, on));
        page.nav(R.string.ui_other_apps, ui.str(R.string.ui_other_apps_sub), () -> UiLink.chooseReceivers(shell.act));
        page.section(R.string.ui_online);
        page.nav(R.string.ui_nightscout, ui.str(Natives.getuseuploader() ? R.string.ui_on : R.string.ui_off), () -> shell.open("nightscout"));
        page.nav(R.string.ui_libreview, ui.str(Natives.getuselibreview() ? R.string.ui_on : R.string.ui_off), () -> UiLink.openLibreview(shell.act));
        page.section(R.string.ui_watches_and_scripts);
        page.nav(R.string.ui_web_server, ui.str(Natives.getusexdripwebserver() ? R.string.ui_on : R.string.ui_off), () -> shell.open("webserver"));
        page.section(0);
        page.nav(R.string.ui_more_sharing, ui.str(R.string.ui_more_sharing_sub), () -> UiLink.openSettings(shell.act));
        return page;
    }

    static boolean sendTo(Shell shell, String name, Receivers.App app, boolean on) {
        if (UiLink.sendTo(app, on)) return true;
        shell.say(shell.ui.str(R.string.ui_app_not_found, name), null);
        return false;
    }

    private static Screen aaps(final Shell shell) {
        final Ui ui = shell.ui;
        Following page = new Following(shell, R.string.ui_aaps);
        page.follow = shell::render;
        page.section(0);
        page.toggle(R.string.ui_send_to_aaps, UiLink.sendsTo(Receivers::isAaps) ? sentWord(shell) : null, () -> UiLink.sendsTo(Receivers::isAaps), on -> {
            if (on) {
                if (sendTo(shell, "AAPS", Receivers::isAaps, true)) shell.render();
                return;
            }
            shell.ask(ui.str(R.string.ui_aaps_off_ask), ui.str(R.string.ui_aaps_off_text), ui.str(R.string.ui_turn_off), () -> {
                sendTo(shell, "AAPS", Receivers::isAaps, false);
                shell.render();
            });
        });
        page.section(R.string.ui_in_aaps);
        page.note(R.string.ui_aaps_setup);
        page.section(R.string.ui_from_aaps);
        page.toggle(R.string.ui_show_aaps, ui.str(R.string.ui_show_aaps_sub), AapsReceiver::isOn, on -> {
            AapsReceiver.setOn(on);
            shell.render();
        });
        if (AapsReceiver.isOn()) {
            AapsBoard board = AapsReceiver.board();
            page.info(R.string.ui_on_board_received, board == null ? ui.str(R.string.ui_nothing_yet) : shell.ago(board.received / 1000));
            List<AapsEntry> last = AapsReceiver.entries(0, Shell.now() + 86400, true, 1);
            page.info(R.string.ui_last_aaps_entry, last.isEmpty() ? ui.str(R.string.ui_nothing_yet) : shell.ago(last.get(0).time));
        }
        page.note(R.string.ui_from_aaps_setup);
        page.note(R.string.ui_from_aaps_text);
        page.section(R.string.ui_aaps_no_update);
        page.action(R.string.ui_send_again, null, () -> {
            long sent = SendLikexDrip.lasttime() / 1000;
            boolean recent = sent > 0 && Shell.now() - sent < RESEND_WITHIN;
            shell.say(ui.str(recent && SendLikexDrip.sendagain() ? R.string.ui_sent : R.string.ui_nothing_to_send), null);
        });
        return page;
    }

    /* ------------------------------------------------------------ phone */

    private static Screen display(final Shell shell) {
        final Ui ui = shell.ui;
        final boolean mmol = UiLink.mmol();
        Page page = new Page(shell, ui.str(R.string.ui_display), true);
        page.section(R.string.ui_units_and_range);
        page.choice(R.string.ui_glucose_unit, new String[]{"mg/dL", "mmol/L"}, mmol ? 1 : 0, i -> {
            Applic.app.setunit(i == 0 ? 2 : 1);
            findLevel = Float.NaN;
            shell.act.requestRender();
            shell.render();
        });
        page.step(R.string.ui_target_from, null, target(true, mmol, shell));
        page.step(R.string.ui_target_to, null, target(false, mmol, shell));
        page.section(R.string.ui_look);
        page.choice(R.string.ui_theme, new String[]{ui.str(R.string.ui_light), ui.str(R.string.ui_dark)}, ui.p.dark ? 1 : 0, i -> setDark(shell, i == 1));
        page.toggle(R.string.ui_side_graph, ui.str(R.string.ui_side_graph_sub), NewUi::sideGraph, on -> NewUi.setSideGraph(shell.act, on));
        page.choice(R.string.ui_clock, new String[]{ui.str(R.string.ui_hours, 24), ui.str(R.string.ui_hours, 12)}, Applic.hour24 ? 0 : 1, i -> {
            Applic.sethour24(i == 0);
            shell.render();
        });
        page.section(R.string.ui_show_on_graph);
        page.toggle(R.string.ui_bluetooth_readings, null, Natives::getshowstream, on -> graph(shell, () -> Natives.setshowstream(on)));
        page.toggle(R.string.ui_sensor_history, null, Natives::getshowhistories, on -> graph(shell, () -> Natives.setshowhistories(on)));
        page.toggle(R.string.ui_scans, null, Natives::getshowscans, on -> graph(shell, () -> Natives.setshowscans(on)));
        page.toggle(R.string.ui_entries, null, Natives::getshownumbers, on -> graph(shell, () -> Natives.setshownumbers(on)));
        page.section(R.string.ui_outside_app);
        page.toggle(R.string.ui_status_bar, null, Natives::getshowalways, Notify::glucosestatus);
        page.nav(R.string.ui_floating, ui.str(R.string.ui_floating_sub), () -> shell.open("floating"));
        page.section(R.string.ui_screens);
        page.toggle(R.string.ui_tabs, ui.str(R.string.ui_tabs_sub), NewUi::enabled, on -> NewUi.setEnabled(shell.act, on));
        page.nav(R.string.ui_all_settings, ui.str(R.string.ui_all_settings_sub), () -> UiLink.openSettings(shell.act));
        return page;
    }

    private static void graph(Shell shell, Runnable change) {
        change.run();
        shell.act.requestRender();
    }

    static void setDark(Shell shell, boolean dark) {
        Natives.setInvertColors(dark);
        if (UiLink.matchTheme(dark)) shell.act.recreate();
        else shell.rebuild();
    }

    static Page.Stepper target(final boolean from, final boolean mmol, final Shell shell) {
        return new Page.Stepper() {
            @Override public String text() {
                return GlucoseText.inUnit(from ? Natives.targetlow() : Natives.targethigh(), mmol);
            }

            @Override public void step(int direction) {
                float low = Natives.targetlow(), high = Natives.targethigh(), gap = mmol ? 0.5f : 10f;
                if (from) low = GlucoseText.step(low, direction, mmol, mmol ? 2.2f : 40f, high - gap);
                else high = GlucoseText.step(high, direction, mmol, low + gap, mmol ? 22f : 400f);
                Natives.setTargetRange(low, high);
                shell.act.requestRender();
            }
        };
    }

    private static Screen floating(final Shell shell) {
        final Ui ui = shell.ui;
        Page page = new Page(shell, ui.str(R.string.ui_floating), true);
        page.section(R.string.ui_window);
        page.toggle(R.string.ui_float_on, null, Natives::getfloatglucose, on -> Floating.setfloatglucose(shell.act, on));
        page.toggle(R.string.ui_float_touch, null, Natives::getfloatingTouchable, on -> {
            if (Natives.getfloatglucose()) Floating.setTouchable(on);
            else Natives.setfloatingTouchable(on);
        });
        page.toggle(R.string.ui_float_time, null, Natives::getfloattime, on -> UiLink.setFloatTime(shell.act, on));
        page.section(R.string.ui_look);
        page.step(R.string.ui_text_size, null, new Page.Stepper() {
            @Override public String text() {
                return String.valueOf(UiLink.floatSize());
            }

            @Override public void step(int direction) {
                Natives.setfloatingFontsize(Math.max(16, Math.min(600, Alarms.onGrid(UiLink.floatSize(), 8, direction))));
                UiLink.refreshFloat(shell.act);
            }
        });
        page.nav(R.string.ui_float_colors, null, () -> UiLink.openFloating(shell.act));
        return page;
    }

    static void setTalk(Shell shell, boolean on) {
        UiLink.saveVoice(shell.act, on, Natives.getVoiceSpeed(), voiceGap());
    }

    private static int voiceGap() {
        int seconds = Natives.getVoiceSeparation();
        return Natives.getVoiceSpeed() == 0 && seconds == 0 ? 15 * 60 : seconds;
    }

    private static final float[] SPEEDS = {0.75f, 1f, 1.4f};

    private static Screen talk(final Shell shell) {
        final Ui ui = shell.ui;
        Page page = new Page(shell, ui.str(R.string.ui_read_aloud), true);
        page.section(R.string.ui_speak);
        page.toggle(R.string.ui_speak_values, null, Natives::getVoiceActive, on -> setTalk(shell, on));
        page.toggle(R.string.ui_speak_alarms, null, Natives::speakalarms, on -> {
            Natives.setspeakalarms(on);
            UiLink.voiceChanged(shell.act);
        });
        page.toggle(R.string.ui_speak_messages, null, Natives::speakmessages, on -> {
            Natives.setspeakmessages(on);
            UiLink.voiceChanged(shell.act);
        });
        page.section(R.string.ui_voice);
        page.step(R.string.ui_at_most_every, null, new Page.Stepper() {
            @Override public String text() {
                int seconds = voiceGap();
                return seconds < 60 ? ui.str(R.string.ui_seconds, seconds) : ui.str(R.string.ui_minutes, seconds / 60);
            }

            @Override public void step(int direction) {
                int minutes = Alarms.onGrid(voiceGap() / 60, 5, direction);
                UiLink.saveVoice(shell.act, Natives.getVoiceActive(), Natives.getVoiceSpeed(), Math.max(1, Math.min(120, minutes)) * 60);
            }
        });
        float speed = Natives.getVoiceSpeed() <= 0 ? 1 : Natives.getVoiceSpeed();
        int selected = speed < 0.9f ? 0 : speed > 1.15f ? 2 : 1;
        page.choices(R.string.ui_speed, new String[]{ui.str(R.string.ui_slow), ui.str(R.string.ui_normal), ui.str(R.string.ui_fast)}, selected, i -> {
            UiLink.saveVoice(shell.act, Natives.getVoiceActive(), SPEEDS[i], voiceGap());
            shell.render();
        });
        page.nav(R.string.ui_more_voice, ui.str(R.string.ui_more_voice_sub), () -> UiLink.openTalk(shell.act));
        return page;
    }

    private static Screen help(final Shell shell) {
        Page page = new Page(shell, shell.ui.str(R.string.ui_help_about), true);
        page.section(0);
        page.nav(R.string.ui_guide, shell.ui.str(R.string.ui_guide_sub), () -> UiLink.openGuide(shell.act));
        page.nav(R.string.ui_about, null, () -> UiLink.openAbout(shell.act));
        page.info(R.string.ui_version, BuildConfig.VERSION_NAME);
        return page;
    }

    /** A phone that is held against a sensor. */
    private static final class SensorPicture extends View {
        private final Palette p;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        SensorPicture(android.content.Context context, Palette palette) {
            super(context);
            p = palette;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            float scale = getHeight() / 190f;
            canvas.translate((getWidth() - 230 * scale) / 2, 0);
            canvas.scale(scale, scale);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(p.surface);
            canvas.drawCircle(62, 96, 46, paint);
            canvas.drawRoundRect(152, 26, 220, 166, 13, 13, paint);
            paint.setColor(p.track);
            canvas.drawCircle(62, 96, 5, paint);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setStrokeWidth(3);
            canvas.drawCircle(62, 96, 46, paint);
            paint.setColor(p.ink);
            canvas.drawRoundRect(152, 26, 220, 166, 13, 13, paint);
            canvas.drawLine(178, 38, 194, 38, paint);
            paint.setColor(p.accent);
            paint.setStrokeWidth(5);
            canvas.drawArc(51.6f, 56, 131.6f, 136, -40, 80, false, paint);
            canvas.drawArc(32.2f, 38, 148.2f, 154, -40, 80, false, paint);
        }
    }

    static FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.TOP);
    }

    static final int URL = InputType.TYPE_TEXT_VARIATION_URI;

    static String textOf(EditText field) {
        return field.getText().toString().trim();
    }
}
