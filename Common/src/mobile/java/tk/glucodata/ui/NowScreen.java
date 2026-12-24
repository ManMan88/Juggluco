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

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

import tk.glucodata.AapsReceiver;
import tk.glucodata.Natives;
import tk.glucodata.NewUi;
import tk.glucodata.R;
import tk.glucodata.UiLink;
import tk.glucodata.strGlucose;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** The first tab: the glucose of this moment, or what keeps it from being shown. */
final class NowScreen extends Screen {
    static final int[] RANGES = {3, 6, 12, 24};
    private static final int LATEST = 5;
    /** The history of a sensor runs behind its stream, so it is only drawn where the stream has nothing. */
    private static final int HISTORY_REACH = 15 * 60;
    private final Shell shell;
    private final Ui ui;
    private final TextView sensorName;
    private final View sensorDot;
    private final FrameLayout hero, ranges;
    private final LinearLayout tiles, aaps, latest;
    private final GraphView graph;

    NowScreen(final Shell shell) {
        this.shell = shell;
        ui = shell.ui;
        LinearLayout root = ui.column();
        LinearLayout top = ui.row();
        top.setPadding(ui.dp(12), ui.dp(4), ui.dp(12), 0);
        LinearLayout sensor = ui.row();
        sensor.setPadding(ui.dp(14), 0, ui.dp(14), 0);
        sensor.setMinimumHeight(ui.dp(48));
        sensorDot = new View(shell.act);
        sensor.addView(sensorDot, new LinearLayout.LayoutParams(ui.dp(9), ui.dp(9)));
        sensorName = ui.oneLine(ui.text("", 15, Ui.MEDIUM, ui.p.ink));
        sensor.addView(sensorName, ui.start(Ui.wrap(), 8));
        sensor.setBackground(ui.touchable(null, 24));
        top.addView(ui.button(sensor, () -> shell.open("sensor")), Ui.wrap());
        top.addView(new View(shell.act), new LinearLayout.LayoutParams(0, 1, 1));
        top.addView(ui.iconButton(Icon.BELL, R.string.ui_alarms, ui.p.ink, () -> shell.open("alarms")));
        root.addView(top, Ui.wide());

        LinearLayout body = ui.column();
        body.setPadding(ui.dp(20), 0, ui.dp(20), ui.dp(24));
        ScrollView scroll = new ScrollView(shell.act);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

        hero = new FrameLayout(shell.act);
        body.addView(hero, Ui.wide());
        LinearLayout card = ui.card();
        card.setPadding(0, ui.dp(10), 0, ui.dp(8));
        graph = new GraphView(shell.act, ui.p);
        graph.setClock(shell::clock);
        LinearLayout.LayoutParams graphParams = new LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(210));
        graphParams.setMargins(ui.dp(10), 0, ui.dp(10), 0);
        card.addView(graph, graphParams);
        ranges = new FrameLayout(shell.act);
        LinearLayout.LayoutParams rangeParams = ui.top(Ui.wide(), 6);
        rangeParams.setMarginStart(ui.dp(10));
        rangeParams.setMarginEnd(ui.dp(10));
        card.addView(ranges, rangeParams);
        body.addView(card, ui.top(Ui.wide(), 14));
        tiles = ui.row();
        body.addView(tiles, ui.top(Ui.wide(), 14));
        aaps = ui.column();
        body.addView(aaps, Ui.wide());
        latest = ui.column();
        body.addView(latest, Ui.wide());
        view = root;
        update();
    }

    static int range() {
        int range = NewUi.prefs().getInt("range", 1);
        return range >= 0 && range < RANGES.length ? range : 1;
    }

    private void showRanges() {
        ranges.removeAllViews();
        ranges.addView(rangeChoice(shell, this::update));
    }

    static View rangeChoice(Shell shell, Runnable changed) {
        String[] names = new String[RANGES.length];
        for (int i = 0; i < names.length; i++) names[i] = shell.ui.str(R.string.ui_hours, RANGES[i]);
        return shell.ui.segments(names, range(), 0, 44, true, i -> {
            NewUi.prefs().edit().putInt("range", i).apply();
            changed.run();
        });
    }

    @Override void update() {
        long now = Shell.now();
        SensorState sensor = UiLink.sensor();
        strGlucose last = UiLink.lastGlucose();
        HomeState state = HomeState.of(sensor, last == null ? 0 : last.time, now);
        String word = sensorWord(ui, sensor, state, now);
        sensorName.setText(word);
        sensorName.setContentDescription(ui.str(R.string.ui_sensor) + ": " + word);
        sensorDot.setBackground(ui.shape(state == HomeState.LIVE ? ui.p.ok : state == HomeState.WARMING_UP ? ui.p.high : ui.p.low, 5));
        showRanges();

        long span = RANGES[range()] * 3600L;
        long day = TimeAxis.dayStart(now, 0, TimeZone.getDefault());
        Readings main = UiLink.mainReadings(Math.min(day, now - span - Readings.MAX_GAP), now + 60);
        hero.removeAllViews();
        hero.addView(state == HomeState.LIVE ? glucose(last, main, now) : trouble(sensor, state, last, now));
        fillGraph(graph, shell, main, now - span, now + span / 14, state == HomeState.LIVE);
        showTiles(main, day, now, state);
        showAaps();
        showLatest(now);
    }

    static String sensorWord(Ui ui, SensorState sensor, HomeState state, long now) {
        if (!sensor.used) return ui.str(state == HomeState.LIVE ? R.string.ui_other_phone : R.string.ui_no_sensor);
        String name = SensorState.name(sensor.generation);
        switch (state) {
            case LOST: return ui.str(R.string.ui_out_of_reach);
            case WARMING_UP: return ui.str(R.string.ui_name_warming_up, name);
            default:
                if (sensor.expired(now)) return ui.str(R.string.ui_name_ended, name);
                int days = sensor.daysLeft(now);
                if (days == 0) return ui.str(R.string.ui_name_last_day, name);
                return ui.context.getResources().getQuantityString(R.plurals.ui_name_days_left, days, name, days);
        }
    }

    private static final int[] TREND = {R.string.ui_falling_fast, R.string.ui_falling, R.string.ui_steady, R.string.ui_rising,
            R.string.ui_rising_fast, R.string.ui_no_trend};

    static String trendWords(Ui ui, Trend trend, Readings main) {
        String delta = GlucoseText.delta(main.change(300), UiLink.mmol());
        String word = ui.str(TREND[trend.ordinal()]);
        return delta == null ? word : word + " " + delta;
    }

    /** Glucose of the last reading, in mg/dL. */
    static float mgdl(strGlucose last, Readings main) {
        if (main.size() > 0 && Math.abs(main.time(main.size() - 1) - last.time) < 2) return main.mgdl(main.size() - 1);
        try {
            return GlucoseText.toMgdl(Float.parseFloat(last.value.replaceAll("[^0-9.]", "")), UiLink.mmol());
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    static ImageView arrow(Ui ui, Trend trend, int color, float size) {
        ImageView arrow = new ImageView(ui.context);
        arrow.setImageDrawable(new Icon(Icon.ARROW, ui.p.bg, ui.dp(size * 0.5f), 2.6f));
        arrow.setScaleType(ImageView.ScaleType.CENTER);
        arrow.setBackground(ui.shape(color, size / 2));
        arrow.setRotation(trend.degrees);
        arrow.setVisibility(trend == Trend.UNKNOWN ? View.INVISIBLE : View.VISIBLE);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return arrow;
    }

    private View glucose(strGlucose last, Readings main, long now) {
        Zone zone = Zone.of(mgdl(last, main), UiLink.targetLow(), UiLink.targetHigh());
        int color = ui.p.zone(zone);
        LinearLayout row = ui.row();
        LinearLayout left = ui.column();
        LinearLayout number = ui.row();
        number.setBaselineAligned(true);
        number.setGravity(Gravity.BOTTOM);
        TextView value = ui.text(last.value, 84, Ui.BOLD, zone == Zone.IN ? ui.p.ink : color);
        value.setLetterSpacing(-0.04f);
        value.setContentDescription(last.value + " " + GlucoseText.unit(UiLink.mmol()));
        number.addView(value, Ui.wrap());
        number.addView(ui.text(GlucoseText.unit(UiLink.mmol()), 17, Ui.REGULAR, ui.p.muted), ui.start(Ui.wrap(), 8));
        left.addView(number, Ui.wrap());
        LinearLayout below = ui.row();
        int[] names = {R.string.ui_zone_low, R.string.ui_zone_in, R.string.ui_zone_high};
        below.addView(ui.text(ui.str(names[zone.ordinal()]), 16, Ui.BOLD, color), Ui.wrap());
        below.addView(ui.text(", " + shell.ago(last.time), 16, Ui.REGULAR, ui.p.muted), Ui.wrap());
        left.addView(below, ui.top(Ui.wrap(), 2));
        row.addView(left, ui.start(Ui.share(1), 4));
        LinearLayout right = ui.column();
        right.setGravity(Gravity.CENTER_HORIZONTAL);
        Trend trend = Trend.of(last.rate);
        right.addView(arrow(ui, trend, color, 68), new LinearLayout.LayoutParams(ui.dp(68), ui.dp(68)));
        right.addView(ui.text(trendWords(ui, trend, main), 15, Ui.BOLD, ui.p.ink), ui.top(Ui.wrap(), 6));
        row.addView(right, Ui.wrap());
        return row;
    }

    private View trouble(SensorState sensor, HomeState state, strGlucose last, long now) {
        LinearLayout box = ui.column();
        String title, text, button;
        Runnable action;
        if (state == HomeState.WARMING_UP) {
            title = ui.str(R.string.ui_first_reading_in, sensor.warmupLeft(now));
            text = ui.str(R.string.ui_warming_text, SensorState.name(sensor.generation));
            button = ui.str(R.string.ui_sensor_details);
            action = () -> shell.open("sensor");
        } else if (state == HomeState.LOST) {
            long since = Math.max(sensor.last, last == null ? 0 : last.time);
            title = since == 0 ? ui.str(R.string.ui_no_readings_yet) : ui.str(R.string.ui_no_readings_for, duration(now - since));
            text = ui.str(sensor.expired(now) ? R.string.ui_lost_ended_text : R.string.ui_lost_text);
            button = ui.str(R.string.ui_check_sensor);
            action = () -> shell.open("sensor");
        } else {
            title = ui.str(R.string.ui_no_sensor);
            text = sensor.last > 0 ? ui.str(R.string.ui_last_sensor_text, shell.ago(sensor.last)) : ui.str(R.string.ui_never_sensor_text);
            button = ui.str(R.string.ui_start_a_sensor);
            action = () -> shell.open("newsensor");
        }
        box.addView(ui.text(title, 30, Ui.BOLD, ui.p.ink), ui.top(Ui.wide(), 6));
        TextView words = ui.text(text, 16, Ui.REGULAR, ui.p.muted);
        words.setLineSpacing(0, 1.25f);
        box.addView(words, ui.top(Ui.wide(), 8));
        box.addView(ui.primary(button, action), ui.top(Ui.wide(), 14));
        return box;
    }

    private String duration(long seconds) {
        long minutes = seconds / 60;
        return minutes < 120 ? ui.str(R.string.ui_minutes, minutes) : minutes < 48 * 60 ? ui.str(R.string.ui_hours, minutes / 60)
                : ui.str(R.string.ui_days, minutes / 1440);
    }

    /** Fills a graph with everything that is switched on in the display settings. */
    static void fillGraph(GraphView graph, Shell shell, Readings main, long start, long end, boolean live) {
        long now = Shell.now();
        Readings none = Readings.EMPTY;
        boolean streams = Natives.getshowstream(), histories = Natives.getshowhistories();
        Readings history = histories ? UiLink.readings(UiLink.HISTORY, start - Readings.MAX_GAP, end) : none;
        Readings scans = Natives.getshowscans() ? UiLink.readings(UiLink.SCANS, start, end) : none;
        graph.setTarget(UiLink.targetLow(), UiLink.targetHigh(), UiLink.mmol());
        Readings stream = streams ? main : none;
        graph.setData(stream, history.outside(stream, HISTORY_REACH), scans, marks(start, end));
        graph.setRange(start, end, now, live);
        graph.setContentDescription(shell.ui.str(R.string.ui_graph_from_to, shell.clock(start), shell.clock(Math.min(now, end))));
    }

    static List<GraphView.Mark> marks(long start, long end) {
        List<GraphView.Mark> marks = new ArrayList<>();
        if (!Natives.getshownumbers()) return marks;
        for (AapsEntry entry : AapsReceiver.entries(start, end, true, 2000))
            marks.add(new GraphView.Mark(entry.time, entry.insulin ? EntryKind.INSULIN : EntryKind.CARBS, entry.automatic ? null : amount(entry)));
        List<String> labels = UiLink.labels();
        for (UiLink.Entry entry : UiLink.entries(start, end, 500)) {
            if (entry.label < 0 || entry.label >= labels.size()) continue;
            EntryKind kind = UiLink.kind(entry.label, labels.get(entry.label));
            String unit = kind == EntryKind.BLOOD ? "" : kind.unit(false);
            String amount = AmountInput.format(entry.value);
            marks.add(new GraphView.Mark(entry.time, kind, unit.isEmpty() ? labels.get(entry.label) + " " + amount : amount + " " + unit));
        }
        return marks;
    }

    private void tile(LinearLayout tiles, String name, String value, Runnable open) {
        LinearLayout tile = ui.column();
        tile.setPadding(ui.dp(14), ui.dp(12), ui.dp(8), ui.dp(12));
        tile.setBackground(ui.touchable(ui.shape(ui.p.surface, 18), 18));
        tile.addView(ui.oneLine(ui.text(name, 14, Ui.REGULAR, ui.p.muted)), Ui.wide());
        tile.addView(ui.oneLine(ui.text(value, 20, Ui.BOLD, ui.p.ink)), ui.top(Ui.wide(), 4));
        LinearLayout.LayoutParams params = Ui.share(1);
        if (tiles.getChildCount() > 0) params.setMarginStart(ui.dp(10));
        tiles.addView(ui.button(tile, open), params);
    }

    private void showTiles(Readings main, long day, long now, HomeState state) {
        tiles.removeAllViews();
        Readings.Summary today = main.summary(day, now, UiLink.targetLow(), UiLink.targetHigh());
        tile(tiles, ui.str(R.string.ui_in_range), today.count == 0 ? "-" : Math.round(today.percent[Readings.Summary.IN]) + "%",
                () -> shell.open(PageStack.STATISTICS));
        // Two numbers for insulin on board would be read as two amounts, so the one of AAPS replaces the other.
        float iob = Natives.getIOB() && !AapsReceiver.isOn() ? Natives.getIOBvalue(System.currentTimeMillis()) : Float.NaN;
        if (Float.isNaN(iob))
            tile(tiles, ui.str(R.string.ui_average), GlucoseText.format(today.mean, UiLink.mmol()), () -> shell.open(PageStack.STATISTICS));
        else
            tile(tiles, ui.str(R.string.ui_iob_logged), String.format(java.util.Locale.US, "%.1f U", iob), () -> shell.open("iob"));
        boolean sends = UiLink.sendsTo(Receivers::isAaps);
        tile(tiles, "AAPS", ui.str(!sends ? R.string.ui_off : state == HomeState.LIVE ? R.string.ui_sending : R.string.ui_waiting),
                () -> shell.open("aaps"));
    }

    /** Insulin and carbs on board in words, or null when AAPS did not send them for a while. */
    static String[] onBoard(AapsBoard board) {
        if (board == null || !board.fresh(System.currentTimeMillis())) return null;
        return new String[]{String.format(java.util.Locale.US, "%.2f U", Math.round(board.iob * 100) / 100.0).replace('-', '\u2212'),
                Double.isNaN(board.cob) ? "-" : Math.round(board.cob) + " g"};
    }

    private void showAaps() {
        aaps.removeAllViews();
        if (!AapsReceiver.isOn()) return;
        AapsBoard board = AapsReceiver.board();
        String[] now = onBoard(board);
        aaps.addView(ui.text(ui.str(R.string.ui_from_aaps) + (now == null ? "" : ", " + shell.ago(board.received / 1000)), 15, Ui.MEDIUM, ui.p.muted), ui.top(Ui.wide(), 16));
        if (now == null) {
            LinearLayout card = ui.card();
            TextView text = ui.text(board == null ? ui.str(R.string.ui_aaps_nothing) : ui.str(R.string.ui_aaps_stale, shell.ago(board.received / 1000)), 15, Ui.REGULAR, ui.p.muted);
            text.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
            card.addView(text, Ui.wide());
            card.setForeground(ui.touchable(null, 20));
            aaps.addView(ui.button(card, () -> shell.open("aaps")), ui.top(Ui.wide(), 8));
            return;
        }
        LinearLayout row = ui.row();
        tile(row, ui.str(R.string.ui_iob), now[0], () -> shell.open("aaps"));
        tile(row, ui.str(R.string.ui_cob), now[1], () -> shell.open("aaps"));
        aaps.addView(row, ui.top(Ui.wide(), 8));
    }

    private void showLatest(long now) {
        latest.removeAllViews();
        List<UiLink.Entry> entries = shell.entries(0, now + 86400, LATEST);
        List<AapsEntry> fromAaps = AapsReceiver.entries(0, now + 86400, false, LATEST);
        if (entries.isEmpty() && fromAaps.isEmpty()) return;
        latest.addView(ui.text(ui.str(R.string.ui_latest_entries), 15, Ui.MEDIUM, ui.p.muted), ui.top(Ui.wide(), 16));
        latest.addView(entryCard(shell, entries, fromAaps, LATEST, true), ui.top(Ui.wide(), 8));
    }

    /** The entries of the user and those of AAPS in one list, latest first. */
    static View entryCard(final Shell shell, List<UiLink.Entry> entries, List<AapsEntry> fromAaps, int max, boolean withDay) {
        Ui ui = shell.ui;
        LinearLayout card = ui.card();
        List<String> labels = UiLink.labels();
        int own = 0, other = 0;
        while (own + other < max && (own < entries.size() || other < fromAaps.size())) {
            if (card.getChildCount() > 0) card.addView(ui.divider());
            if (own < entries.size() && (other == fromAaps.size() || entries.get(own).time >= fromAaps.get(other).time)) {
                final UiLink.Entry entry = entries.get(own++);
                String name = entry.label >= 0 && entry.label < labels.size() ? labels.get(entry.label) : "?";
                EntryKind kind = UiLink.kind(entry.label, name);
                String unit = kind == EntryKind.BLOOD ? "" : kind.unit(UiLink.mmol());
                View row = row(shell, kind, name, null, entry.time, AmountInput.format(entry.value) + (unit.isEmpty() ? "" : " " + unit), withDay);
                row.setBackground(ui.touchable(null, 0));
                card.addView(ui.button(row, () -> shell.openAdd(entry, -1, "")), Ui.wide());
            } else {
                AapsEntry entry = fromAaps.get(other++);
                card.addView(row(shell, entry.insulin ? EntryKind.INSULIN : EntryKind.CARBS, ui.str(entry.insulin ? R.string.ui_insulin : R.string.ui_carbs),
                        "AAPS", entry.time, amount(entry), withDay), Ui.wide());
            }
        }
        return card;
    }

    static String amount(AapsEntry entry) {
        return AmountInput.format(Math.round(entry.amount * 100) / 100f) + (entry.insulin ? " U" : " g");
    }

    static LinearLayout row(Shell shell, EntryKind kind, String name, String source, long moment, String amount, boolean withDay) {
        Ui ui = shell.ui;
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(54));
        row.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8));
        ImageView icon = ui.icon(Icon.of(kind), ui.p.markInk, 20);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        icon.setBackground(ui.shape(ui.p.mark, 18));
        row.addView(icon, new LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)));
        LinearLayout words = ui.column();
        words.addView(ui.oneLine(ui.text(name, 16, Ui.MEDIUM, ui.p.ink)), Ui.wide());
        if (source != null) words.addView(ui.oneLine(ui.text(source, 13, Ui.REGULAR, ui.p.muted)), ui.top(Ui.wide(), 2));
        row.addView(words, ui.start(Ui.share(1), 12));
        boolean today = TimeAxis.daysBetween(moment, Shell.now(), TimeZone.getDefault()) == 0;
        if (moment > 0) {
            String time = shell.clock(moment);
            row.addView(ui.text(withDay && !today ? shell.shortDate(moment) + ", " + time : time, 14, Ui.REGULAR, ui.p.muted), ui.start(Ui.wrap(), 8));
        }
        TextView value = ui.text(amount, 17, Ui.BOLD, ui.p.ink);
        value.setMinWidth(ui.dp(62));
        value.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        row.addView(value, ui.start(Ui.wrap(), 8));
        return row;
    }
}
