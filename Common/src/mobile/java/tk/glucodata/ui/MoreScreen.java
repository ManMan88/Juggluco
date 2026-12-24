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

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import tk.glucodata.AlarmKinds;
import tk.glucodata.Floating;
import tk.glucodata.Natives;
import tk.glucodata.R;
import tk.glucodata.UiLink;
import tk.glucodata.strGlucose;

/** Everything else, by subject, with a search field. */
final class MoreScreen extends Page {
    static String query = "";
    private final LinearLayout results;

    /** One line: its group, page, texts, icon and words that only the search knows. */
    private static final class Item {
        final int group, label;
        final String page, icon, words;

        Item(int group, String page, int label, String icon, String words) {
            this.group = group;
            this.page = page;
            this.label = label;
            this.icon = icon;
            this.words = words;
        }
    }

    private static final Item[] ITEMS = {
            new Item(R.string.ui_glucose, "sensor", R.string.ui_sensor, Icon.SENSOR, "libre dexcom sibionics nfc scan photo bluetooth start stop connection"),
            new Item(R.string.ui_glucose, "alarms", R.string.ui_alarms, Icon.BELL, "vibrate flash light volume quiet do not disturb low high loss signal sound ringtone profile day night schedule snooze"),
            new Item(R.string.ui_glucose, "reminders", R.string.ui_reminders, Icon.CLOCK, "remind forget dose medication"),
            new Item(R.string.ui_glucose, "calibration", R.string.ui_calibration, Icon.TARGET, "fingerstick calibrate meter past values"),
            new Item(R.string.ui_your_data, PageStack.HISTORY, R.string.ui_entries_by_day, Icon.HISTORY, "list amounts date history"),
            new Item(R.string.ui_your_data, PageStack.STATISTICS, R.string.ui_statistics, Icon.STATISTICS, "average gmi a1c time in range percentile typical day"),
            new Item(R.string.ui_your_data, "iob", R.string.ui_iob, Icon.INSULIN, "iob active insulin fiasp aspart lispro"),
            new Item(R.string.ui_your_data, "export", R.string.ui_export, Icon.EXPORT, "file save tsv csv scans stream history"),
            new Item(R.string.ui_your_data, "find", R.string.ui_find_value, Icon.SEARCH, "search below above lows highs"),
            new Item(R.string.ui_your_data, "!meal", R.string.ui_meals, Icon.CARBS, "ingredient food carbohydrate database"),
            new Item(R.string.ui_your_data, "!labels", R.string.ui_entry_types, Icon.TAG, "number labels insulin carbs shortcuts names"),
            new Item(R.string.ui_your_data, "!graph", R.string.ui_classic_graph, Icon.PULSE, "detailed graph menus old screen percentiles report"),
            new Item(R.string.ui_connections, "sharing", R.string.ui_send_to_apps, Icon.SHARE, "aaps iob cob doses xdrip nightscout libreview health connect exchange data broadcast upload web server clarity"),
            new Item(R.string.ui_connections, "!watch", R.string.ui_watch, Icon.WATCH, "garmin wear os kerfstok gadgetbridge watchdrip"),
            new Item(R.string.ui_connections, "!meters", R.string.ui_meters, Icon.INSULIN, "fingerstick bluetooth meter contour accu"),
            new Item(R.string.ui_connections, "!mirror", R.string.ui_mirror, Icon.MIRROR, "mirror follow backup other phone"),
            new Item(R.string.ui_this_phone, "display", R.string.ui_display, Icon.DISPLAY, "unit mmol mg/dl dark light theme clock 24 12 hour rotate side target range graph status bar language colors"),
            new Item(R.string.ui_this_phone, "floating", R.string.ui_floating, Icon.FLOAT, "overlay float window text size transparent"),
            new Item(R.string.ui_this_phone, "talk", R.string.ui_read_aloud, Icon.TALK, "talk speak voice speed"),
            new Item(R.string.ui_help, "help", R.string.ui_help_about, Icon.HELP, "version intro guide"),
            new Item(R.string.ui_help, "!chat", R.string.ui_chat, Icon.CHAT, "ai question chatgpt")};

    /** Settings inside the pages, so that the search finds them too: page, label, title of the page. */
    private static final Object[][] SETTINGS = {
            {"alarm:" + AlarmKinds.VERY_LOW, R.string.ui_very_low, R.string.ui_alarms}, {"alarm:" + AlarmKinds.LOW, R.string.ui_zone_low, R.string.ui_alarms},
            {"alarm:" + AlarmKinds.PRE_LOW, R.string.ui_soon_low, R.string.ui_alarms}, {"alarm:" + AlarmKinds.HIGH, R.string.ui_zone_high, R.string.ui_alarms},
            {"alarm:" + AlarmKinds.PRE_HIGH, R.string.ui_soon_high, R.string.ui_alarms}, {"alarm:" + AlarmKinds.VERY_HIGH, R.string.ui_very_high, R.string.ui_alarms},
            {"alarm:" + AlarmKinds.FALLING, R.string.ui_falling_fast, R.string.ui_alarms}, {"alarm:" + AlarmKinds.RISING, R.string.ui_rising_fast, R.string.ui_alarms},
            {"alarm:" + AlarmKinds.SENSOR_ENDS, R.string.ui_sensor_ends, R.string.ui_alarms}, {"aaps", R.string.ui_show_aaps, R.string.ui_aaps},
            {"alarm:" + AlarmKinds.LOSS, R.string.ui_no_readings, R.string.ui_alarms}, {"schedule", R.string.ui_schedule, R.string.ui_alarms},
            {"newsensor", R.string.ui_start_new_sensor, R.string.ui_sensor}, {"sensor", R.string.ui_receive_bluetooth, R.string.ui_sensor},
            {"calibration", R.string.ui_use_calibrated, R.string.ui_calibration}, {"aaps", R.string.ui_send_to_aaps, R.string.ui_send_to_apps},
            {"sharing", R.string.ui_health_connect, R.string.ui_send_to_apps}, {"nightscout", R.string.ui_nightscout, R.string.ui_send_to_apps},
            {"!libreview", R.string.ui_libreview, R.string.ui_send_to_apps}, {"webserver", R.string.ui_web_server, R.string.ui_send_to_apps},
            {"display", R.string.ui_glucose_unit, R.string.ui_display}, {"display", R.string.ui_target_from, R.string.ui_display},
            {"display", R.string.ui_target_to, R.string.ui_display}, {"display", R.string.ui_theme, R.string.ui_display},
            {"display", R.string.ui_side_graph, R.string.ui_display}, {"display", R.string.ui_clock, R.string.ui_display},
            {"display", R.string.ui_status_bar, R.string.ui_display}, {"display", R.string.ui_tabs, R.string.ui_display}};

    MoreScreen(Shell shell) {
        super(shell, shell.ui.str(R.string.ui_more), false);
        EditText search = new EditText(shell.act);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setHint(R.string.ui_find_setting);
        search.setText(query);
        search.setTextSize(16);
        search.setTextColor(ui.p.ink);
        search.setHintTextColor(ui.p.muted);
        search.setMinHeight(ui.dp(50));
        search.setPadding(ui.dp(20), 0, ui.dp(20), 0);
        android.graphics.drawable.GradientDrawable shape = ui.shape(ui.p.surface, 25);
        shape.setStroke(ui.dp(1), ui.p.track);
        search.setBackground(shape);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override public void afterTextChanged(Editable s) {
                query = s.toString();
                show();
            }
        });
        search.setOnEditorActionListener((v, id, event) -> {
            shell.hideKeyboard();
            return true;
        });
        body.setFocusableInTouchMode(true);
        body.addView(search, Ui.wide());
        results = ui.column();
        body.addView(results, Ui.wide());
        show();
    }

    private void show() {
        results.removeAllViews();
        boolean searching = !query.trim().isEmpty();
        int group = 0;
        Page page = null;
        for (final Item item : ITEMS) {
            if (!searching && (item.page.equals(PageStack.HISTORY) || item.page.equals(PageStack.STATISTICS))) continue;
            if (!SettingSearch.matches(query, ui.str(item.label), item.words, ui.str(item.group))) continue;
            if (page == null || group != item.group) page = part(ui.str(item.group));
            group = item.group;
            Runnable open = () -> Pages.go(shell, item.page);
            if (item.page.equals("floating"))
                page.split(item.icon, ui.str(item.label), sub(item.page), Natives::getfloatglucose, on -> Floating.setfloatglucose(shell.act, on), open);
            else if (item.page.equals("talk"))
                page.split(item.icon, ui.str(item.label), sub(item.page), Natives::getVoiceActive, on -> Pages.setTalk(shell, on), open);
            else page.nav(item.icon, ui.str(item.label), sub(item.page), null, open);
        }
        boolean first = true;
        for (final Object[] setting : SETTINGS) {
            if (!searching || !SettingSearch.matches(query, ui.str((int) setting[1]))) continue;
            if (first) page = part(ui.str(R.string.ui_settings));
            first = false;
            page.nav(null, ui.str((int) setting[1]), ui.str((int) setting[2]), null, () -> Pages.go(shell, (String) setting[0]));
        }
        if (page == null) {
            TextView none = ui.text(ui.str(R.string.ui_no_matches), 16, Ui.REGULAR, ui.p.muted);
            none.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            results.addView(none, ui.top(Ui.wide(), 40));
        }
    }

    /** A titled card in the list of results. */
    private Page part(String title) {
        Page part = new Page(shell, "", false);
        part.section(title);
        Ui.clear(part.body);
        part.body.setPadding(0, ui.dp(16), 0, 0);
        results.addView(part.body, Ui.wide());
        return part;
    }

    private String sub(String page) {
        switch (page) {
            case "sensor": {
                strGlucose last = UiLink.lastGlucose();
                SensorState sensor = UiLink.sensor();
                long now = Shell.now();
                return NowScreen.sensorWord(ui, sensor, HomeState.of(sensor, last == null ? 0 : last.time, now), now);
            }
            case "alarms": {
                boolean mmol = UiLink.mmol();
                return ui.str(R.string.ui_alarms_sub, level(AlarmKinds.LOW, mmol), level(AlarmKinds.HIGH, mmol));
            }
            case "reminders": {
                int count = Natives.getNumAlarmCount();
                return count == 0 ? ui.str(R.string.ui_none) : ui.context.getResources().getQuantityString(R.plurals.ui_active_count, count, count);
            }
            case "calibration": return onOff(Natives.getDoCalibrate());
            case "iob": return onOff(Natives.getIOB());
            case "export": return ui.str(R.string.ui_export_sub);
            case "find": return ui.str(R.string.ui_find_sub);
            case "!meal": return ui.str(R.string.ui_meals_sub);
            case "!labels": return ui.str(R.string.ui_entry_types_sub);
            case "!graph": return ui.str(R.string.ui_classic_graph_sub);
            case "sharing": return ui.str(UiLink.sendsTo(Receivers::isAaps) ? R.string.ui_sending_to_aaps : R.string.ui_sharing_sub);
            case "!watch": return "Garmin, Wear OS, Gadgetbridge";
            case "display": return ui.str(R.string.ui_display_sub);
            case "floating": return onOff(Natives.getfloatglucose());
            case "talk": return onOff(Natives.getVoiceActive());
            default: return null;
        }
    }

    private String level(int kind, boolean mmol) {
        return UiLink.alarmOn(kind) ? GlucoseText.inUnit(UiLink.alarmLevel(kind), mmol) : ui.str(R.string.ui_off_inside);
    }

    private String onOff(boolean on) {
        return ui.str(on ? R.string.ui_on : R.string.ui_off);
    }
}
