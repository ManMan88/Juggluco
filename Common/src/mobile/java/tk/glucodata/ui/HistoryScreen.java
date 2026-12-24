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
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.TimeZone;

import tk.glucodata.AapsReceiver;
import tk.glucodata.R;
import tk.glucodata.UiLink;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/** One day: its graph and its entries. */
final class HistoryScreen extends Page {
    /** The day on screen, as days from today. */
    static int day = 0;
    private final TextView name, date;
    private final View later;
    private final GraphView graph;
    private final LinearLayout list;

    HistoryScreen(Shell shell) {
        super(shell, shell.ui.str(R.string.ui_history), false,
                shell.ui.iconButton(Icon.SEARCH, R.string.ui_find_value, shell.ui.p.ink, () -> shell.open("find")));
        LinearLayout card = ui.card();
        LinearLayout top = ui.row();
        top.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), 0);
        View back = ui.iconButton(Icon.BACK, R.string.ui_day_back, ui.p.ink, () -> show(day - 1));
        later = ui.iconButton(Icon.NEXT, R.string.ui_day_later, ui.p.ink, () -> show(day + 1));
        LinearLayout words = ui.column();
        name = ui.text("", 18, Ui.BOLD, ui.p.ink);
        date = ui.text("", 14, Ui.REGULAR, ui.p.muted);
        name.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        date.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        words.addView(name, Ui.wide());
        words.addView(date, ui.top(Ui.wide(), 3));
        top.addView(back);
        top.addView(words, Ui.share(1));
        top.addView(later);
        card.addView(top, Ui.wide());
        graph = new GraphView(shell.act, ui.p);
        graph.setClock(shell::clock);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(210));
        params.setMargins(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(8));
        card.addView(graph, params);
        body.addView(card, Ui.wide());
        HorizontalScrollView jumps = new HorizontalScrollView(shell.act);
        jumps.setHorizontalScrollBarEnabled(false);
        LinearLayout row = ui.row();
        jump(row, R.string.ui_today, () -> show(0));
        jump(row, R.string.ui_week_back, () -> show(day - 7));
        jump(row, R.string.ui_last_low, () -> toLast(true));
        jump(row, R.string.ui_last_high, () -> toLast(false));
        jumps.addView(row);
        body.addView(jumps, ui.top(Ui.wide(), 14));
        list = ui.column();
        body.addView(list, ui.top(Ui.wide(), 14));
        update();
    }

    private void jump(LinearLayout row, int label, Runnable action) {
        LinearLayout.LayoutParams params = Ui.wrap();
        if (row.getChildCount() > 0) params.setMarginStart(ui.dp(8));
        row.addView(ui.pill(ui.str(label), 14, 44, ui.p.surface, ui.p.ink, action), params);
    }

    private void toLast(boolean below) {
        TimeZone zone = TimeZone.getDefault();
        long found = SideScreen.lastOutside(below, TimeAxis.dayStart(Shell.now(), day, zone));
        if (day == 0) {
            long today = UiLink.mainReadings(TimeAxis.dayStart(Shell.now(), 0, zone), Shell.now())
                    .findLast(below, below ? UiLink.targetLow() : UiLink.targetHigh(), Shell.now());
            if (today > 0) {
                shell.say(ui.str(below ? R.string.ui_low_today : R.string.ui_high_today, shell.clock(today)), null);
                return;
            }
        }
        if (found > 0) show(TimeAxis.daysBetween(Shell.now(), found, zone));
        else shell.say(ui.str(R.string.ui_nothing_found), null);
    }

    private void show(int next) {
        day = Math.min(0, next);
        update();
    }

    static String dayName(Shell shell, int day, long moment) {
        return day == 0 ? shell.ui.str(R.string.ui_today) : day == -1 ? shell.ui.str(R.string.ui_yesterday) : shell.shortDate(moment);
    }

    @Override void update() {
        TimeZone zone = TimeZone.getDefault();
        long now = Shell.now(), start = TimeAxis.dayStart(now, day, zone), end = TimeAxis.dayStart(now, day + 1, zone);
        name.setText(dayName(shell, day, start));
        date.setText(shell.longDate(start));
        ui.enable(later, day < 0);
        Readings main = UiLink.mainReadings(start - Readings.MAX_GAP, end);
        boolean live = day == 0 && main.size() > 0 && now - main.time(main.size() - 1) < HomeState.STALE_AFTER;
        NowScreen.fillGraph(graph, shell, main, start, end, live);
        graph.setContentDescription(ui.str(R.string.ui_graph_of, shell.longDate(start)));
        list.removeAllViews();
        List<UiLink.Entry> entries = shell.entries(start, end - 1, 1000);
        List<AapsEntry> fromAaps = AapsReceiver.entries(start, end - 1, false, 1000);
        int automatic = 0;
        float sum = 0;
        for (AapsEntry entry : AapsReceiver.entries(start, end - 1, true, 2000)) {
            if (!entry.automatic) continue;
            automatic++;
            sum += entry.amount;
        }
        if (entries.isEmpty() && fromAaps.isEmpty() && automatic == 0) {
            TextView none = ui.text(ui.str(R.string.ui_no_entries), 15, Ui.REGULAR, ui.p.muted);
            none.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            none.setPadding(0, ui.dp(16), 0, 0);
            list.addView(none, Ui.wide());
        } else
            showEntries(entries, fromAaps, automatic, sum);
    }

    private void showEntries(List<UiLink.Entry> entries, List<AapsEntry> fromAaps, int automatic, float sum) {
        LinearLayout card = (LinearLayout) NowScreen.entryCard(shell, entries, fromAaps, Integer.MAX_VALUE, false);
        if (automatic > 0) {
            if (card.getChildCount() > 0) card.addView(ui.divider());
            card.addView(NowScreen.row(shell, EntryKind.INSULIN, ui.str(R.string.ui_automatic_doses), ui.context.getResources().getQuantityString(R.plurals.ui_aaps_times, automatic, automatic), 0,
                    AmountInput.format(Math.round(sum * 100) / 100f) + " U", false), Ui.wide());
        }
        list.addView(card, Ui.wide());
    }
}
