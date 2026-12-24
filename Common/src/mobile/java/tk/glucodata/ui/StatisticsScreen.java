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

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.TimeZone;

import tk.glucodata.NewUi;
import tk.glucodata.R;
import tk.glucodata.UiLink;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static tk.glucodata.ui.Readings.Summary.HIGH;
import static tk.glucodata.ui.Readings.Summary.IN;
import static tk.glucodata.ui.Readings.Summary.LOW;
import static tk.glucodata.ui.Readings.Summary.VERY_HIGH;
import static tk.glucodata.ui.Readings.Summary.VERY_LOW;

/** Time in range, averages and the typical day. */
final class StatisticsScreen extends Page {
    private static final int[] PARTS = {R.string.ui_part_night, R.string.ui_part_morning, R.string.ui_part_afternoon, R.string.ui_part_evening};
    private static final int[] DAYS = {7, 14, 30, 90};
    private final LinearLayout result;
    private int round = 0;

    StatisticsScreen(Shell shell) {
        super(shell, shell.ui.str(R.string.ui_statistics), false);
        String[] names = new String[DAYS.length];
        for (int i = 0; i < names.length; i++) names[i] = ui.str(R.string.ui_days, DAYS[i]);
        body.addView(ui.segments(names, choice(), ui.p.surface, 44, true, i -> {
            NewUi.prefs().edit().putInt("days", i).apply();
            shell.render();
        }), Ui.wide());
        result = ui.column();
        body.addView(result, Ui.wide());
        work();
    }

    private static int choice() {
        int choice = NewUi.prefs().getInt("days", 1);
        return choice >= 0 && choice < DAYS.length ? choice : 1;
    }

    /** Reading three months takes too long for the thread that draws the screen. */
    private void work() {
        final int mine = ++round, days = DAYS[choice()];
        final float low = UiLink.targetLow(), high = UiLink.targetHigh();
        final long now = Shell.now(), start = now - days * 86400L;
        shell.worker.execute(() -> {
            try {
                Readings readings = UiLink.mainReadings(start, now);
                Readings.Summary summary = readings.summary(start, now, low, high);
                Readings.Summary[] parts = readings.byPartOfDay(start, now, low, high, TimeZone.getDefault(), PARTS.length);
                float[][] day = readings.typicalDay(start, now, TimeZone.getDefault(), 48);
                shell.inFront(() -> {
                    if (mine == round) show(summary, parts, day, low, high);
                });
            } catch (Throwable th) {
                tk.glucodata.Log.stack("Statistics", "work", th);
            }
        });
    }

    private void show(Readings.Summary s, Readings.Summary[] parts, float[][] day, float low, float high) {
        result.removeAllViews();
        if (s.count == 0) {
            TextView none = ui.text(ui.str(R.string.ui_no_readings_in_period), 16, Ui.REGULAR, ui.p.muted);
            none.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            result.addView(none, ui.top(Ui.wide(), 60));
            return;
        }
        result.addView(ranges(s, low, high), ui.top(Ui.wide(), 14));
        boolean mmol = UiLink.mmol();
        LinearLayout tiles = ui.row();
        tile(tiles, R.string.ui_average, GlucoseText.format(s.mean, mmol));
        tile(tiles, R.string.ui_gmi, String.format(Locale.US, "%.1f%%", s.gmi));
        tile(tiles, R.string.ui_variability, Float.isNaN(s.cv) ? "-" : Math.round(s.cv) + "%");
        result.addView(tiles, ui.top(Ui.wide(), 14));
        result.addView(partsOfDay(parts), ui.top(Ui.wide(), 14));
        LinearLayout card = ui.card();
        card.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(12));
        card.addView(ui.text(ui.str(R.string.ui_typical_day), 16, Ui.BOLD, ui.p.ink), Ui.wide());
        String[] hours = new String[5];
        for (int i = 0; i < 5; i++) hours[i] = i == 4 && tk.glucodata.Applic.hour24 ? "24:00" : shell.wholeHour(i * 6 % 24);
        DayView graph = new DayView(shell.act, ui.p, day, low, high, hours);
        graph.setContentDescription(ui.str(R.string.ui_typical_day));
        card.addView(graph, ui.top(new LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(190)), 12));
        TextView words = ui.text(ui.str(R.string.ui_typical_day_text), 13, Ui.REGULAR, ui.p.muted);
        card.addView(words, ui.top(Ui.wide(), 8));
        result.addView(card, ui.top(Ui.wide(), 14));
    }

    /** Time in range for each quarter of the day, so that a difficult part stands out. */
    private View partsOfDay(Readings.Summary[] parts) {
        LinearLayout card = ui.card();
        card.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(14));
        card.addView(ui.text(ui.str(R.string.ui_in_range_by_part), 16, Ui.BOLD, ui.p.ink), Ui.wide());
        int weakest = Readings.weakestPart(parts);
        if (weakest >= 0) card.addView(ui.text(ui.str(R.string.ui_weakest_part, ui.str(PARTS[weakest])), 14, Ui.REGULAR, ui.p.muted), ui.top(Ui.wide(), 4));
        int[] order = {VERY_LOW, LOW, IN, HIGH, VERY_HIGH}, colors = {ui.p.low, ui.p.lowSoft, ui.p.ok, ui.p.highSoft, ui.p.high};
        int hours = 24 / parts.length;
        for (int p = 0; p < parts.length; p++) {
            Readings.Summary s = parts[p];
            LinearLayout line = ui.row();
            line.addView(ui.text(ui.str(PARTS[p]), 16, Ui.MEDIUM, ui.p.ink), Ui.wrap());
            line.addView(ui.text(shell.wholeHour(p * hours) + " \u2013 " + shell.wholeHour((p + 1) * hours % 24), 13, Ui.REGULAR, ui.p.muted), ui.start(Ui.share(1), 8));
            line.addView(ui.text(s.count == 0 ? "-" : percent(s.percent[IN]), 17, Ui.BOLD, p == weakest ? ui.p.high : ui.p.ink), Ui.wrap());
            card.addView(line, ui.top(Ui.wide(), 14));
            if (s.count == 0) continue;
            LinearLayout bar = ui.row();
            bar.setBackground(ui.shape(ui.p.surface, 5));
            bar.setClipToOutline(true);
            for (int i = 0; i < order.length; i++) {
                if (s.percent[order[i]] <= 0) continue;
                View part = new View(shell.act);
                part.setBackgroundColor(colors[i]);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, MATCH_PARENT, Math.max(s.percent[order[i]], 0.8f));
                if (bar.getChildCount() > 0) params.setMarginStart(ui.dp(2));
                bar.addView(part, params);
            }
            card.addView(bar, ui.top(new LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(10)), 6));
            float low = s.percent[LOW] + s.percent[VERY_LOW], high = s.percent[HIGH] + s.percent[VERY_HIGH];
            card.addView(ui.text(ui.str(R.string.ui_low_and_high, percent(low), percent(high)), 13, Ui.REGULAR, ui.p.muted), ui.top(Ui.wide(), 5));
        }
        return card;
    }

    private void tile(LinearLayout row, int name, String value) {
        LinearLayout tile = ui.column();
        tile.setPadding(ui.dp(14), ui.dp(12), ui.dp(8), ui.dp(12));
        tile.setBackground(ui.shape(ui.p.surface, 18));
        tile.addView(ui.oneLine(ui.text(ui.str(name), 14, Ui.REGULAR, ui.p.muted)), Ui.wide());
        tile.addView(ui.oneLine(ui.text(value, 23, Ui.BOLD, ui.p.ink)), ui.top(Ui.wide(), 4));
        LinearLayout.LayoutParams params = Ui.share(1);
        if (row.getChildCount() > 0) params.setMarginStart(ui.dp(10));
        row.addView(tile, params);
    }

    static String percent(float percent) {
        return percent > 0 && percent < 1 ? "<1%" : Math.round(percent) + "%";
    }

    private View ranges(Readings.Summary s, float low, float high) {
        boolean mmol = UiLink.mmol();
        String veryLow = GlucoseText.format(Readings.Summary.VERY_LOW_BELOW, mmol), veryHigh = GlucoseText.format(Readings.Summary.VERY_HIGH_ABOVE, mmol);
        String from = GlucoseText.format(low, mmol), to = GlucoseText.format(high, mmol);
        int[] order = {VERY_HIGH, HIGH, IN, LOW, VERY_LOW};
        int[] names = {R.string.ui_very_high, R.string.ui_zone_high, R.string.ui_zone_in, R.string.ui_zone_low, R.string.ui_very_low};
        int[] colors = {ui.p.high, ui.p.highSoft, ui.p.ok, ui.p.lowSoft, ui.p.low};
        String[] texts = {ui.str(R.string.ui_above, high > Readings.Summary.VERY_HIGH_ABOVE ? to : veryHigh), ui.str(R.string.ui_from_to, to, veryHigh),
                ui.str(R.string.ui_from_to, from, to), ui.str(R.string.ui_from_to, veryLow, from),
                ui.str(R.string.ui_below, low < Readings.Summary.VERY_LOW_BELOW ? from : veryLow)};
        LinearLayout card = ui.card();
        LinearLayout row = ui.row();
        row.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        LinearLayout bar = ui.column();
        bar.setBackground(ui.shape(ui.p.surface, 8));
        bar.setClipToOutline(true);
        LinearLayout legend = ui.column();
        for (int i = 0; i < order.length; i++) {
            boolean empty = order[i] == HIGH && high >= Readings.Summary.VERY_HIGH_ABOVE || order[i] == LOW && low <= Readings.Summary.VERY_LOW_BELOW;
            if (empty) continue;
            View part = new View(shell.act);
            part.setBackgroundColor(colors[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, 0, Math.max(s.percent[order[i]], 0.8f));
            if (bar.getChildCount() > 0) params.topMargin = ui.dp(2);
            bar.addView(part, params);
            LinearLayout line = ui.row();
            line.setMinimumHeight(ui.dp(42));
            View dot = new View(shell.act);
            dot.setBackground(ui.shape(colors[i], 3));
            line.addView(dot, new LinearLayout.LayoutParams(ui.dp(10), ui.dp(10)));
            LinearLayout words = ui.column();
            words.addView(ui.text(ui.str(names[i]), 16, Ui.MEDIUM, ui.p.ink), Ui.wide());
            words.addView(ui.text(texts[i], 14, Ui.REGULAR, ui.p.muted), ui.top(Ui.wide(), 2));
            line.addView(words, ui.start(Ui.share(1), 10));
            line.addView(ui.text(percent(s.percent[order[i]]), 18, Ui.BOLD, ui.p.ink), Ui.wrap());
            legend.addView(line, Ui.wide());
        }
        row.addView(bar, new LinearLayout.LayoutParams(ui.dp(44), MATCH_PARENT));
        row.addView(legend, ui.start(Ui.share(1), 18));
        card.addView(row, Ui.wide());
        return card;
    }
}
