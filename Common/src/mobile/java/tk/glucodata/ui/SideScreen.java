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
import android.widget.LinearLayout;
import android.widget.OverScroller;
import android.widget.TextView;

import java.util.List;
import java.util.TimeZone;

import tk.glucodata.AapsReceiver;
import tk.glucodata.R;
import tk.glucodata.UiLink;
import tk.glucodata.strGlucose;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** The graph over the whole screen, for a phone on its side. */
final class SideScreen extends Screen implements GraphView.Mover {
    private static final long MIN_SPAN = 1800, MAX_SPAN = 7 * 86400L;
    private final Shell shell;
    private final Ui ui;
    private final GraphView graph;
    private final FrameLayout head, ranges, away;
    private View later;
    private double span = NowScreen.RANGES[NowScreen.range()] * 3600.0, end;
    private boolean following = true, live;
    private long loadedFrom, loadedTo;
    private Readings main = Readings.EMPTY;
    private final OverScroller scroller;

    SideScreen(Shell shell) {
        this.shell = shell;
        ui = shell.ui;
        scroller = new OverScroller(shell.act);
        LinearLayout row = ui.row();
        FrameLayout field = new FrameLayout(shell.act);
        graph = new GraphView(shell.act, ui.p);
        graph.setClock(shell::clock);
        graph.pads(84, 26, 0);
        graph.setMover(this);
        field.addView(graph, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        head = new FrameLayout(shell.act);
        FrameLayout.LayoutParams headParams = new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP | Gravity.START);
        headParams.setMargins(ui.dp(20), ui.dp(8), ui.dp(20), 0);
        field.addView(head, headParams);
        ranges = new FrameLayout(shell.act);
        FrameLayout.LayoutParams rangeParams = new FrameLayout.LayoutParams(ui.dp(290), WRAP_CONTENT, Gravity.TOP | Gravity.END);
        rangeParams.setMargins(0, ui.dp(8), ui.dp(12), 0);
        field.addView(ranges, rangeParams);
        away = new FrameLayout(shell.act);
        FrameLayout.LayoutParams awayParams = new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP | Gravity.END);
        awayParams.setMargins(0, ui.dp(54), ui.dp(12), 0);
        field.addView(away, awayParams);
        row.addView(field, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        row.addView(buttons(), sideParams());
        view = row;
        update();
    }

    private LinearLayout.LayoutParams sideParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ui.dp(84), MATCH_PARENT);
        params.setMargins(0, ui.dp(10), ui.dp(10), ui.dp(10));
        return params;
    }

    private View buttons() {
        LinearLayout bar = ui.column();
        bar.setBackground(ui.shape(ui.p.surface, 22));
        bar.addView(button(Icon.PLUS, R.string.ui_add, shell::openAdd), share());
        bar.addView(button(Icon.BACK, R.string.ui_day_back, () -> jump(end - 86400)), share());
        later = button(Icon.NEXT, R.string.ui_day_later, () -> jump(end + 86400));
        bar.addView(later, share());
        bar.addView(button(Icon.JUMP, R.string.ui_go_to, this::openGoTo), share());
        return bar;
    }

    private static LinearLayout.LayoutParams share() {
        return new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1);
    }

    private View button(String icon, int label, Runnable action) {
        LinearLayout box = ui.column();
        box.setGravity(Gravity.CENTER);
        box.addView(ui.icon(icon, ui.p.ink, 24), Ui.wrap());
        box.addView(ui.oneLine(ui.text(ui.str(label), 13, Ui.MEDIUM, ui.p.ink)), ui.top(Ui.wrap(), 4));
        box.setBackground(ui.touchable(null, 22));
        return ui.button(box, action);
    }

    private double rightNow() {
        return Shell.now() + span * 0.1;
    }

    @Override void update() {
        long now = Shell.now();
        strGlucose last = UiLink.lastGlucose();
        SensorState sensor = UiLink.sensor();
        HomeState state = HomeState.of(sensor, last == null ? 0 : last.time, now);
        live = state == HomeState.LIVE;
        head.removeAllViews();
        head.addView(live ? value(last) : trouble(sensor, state, now));
        showRanges();
        loadedTo = 0;
        show();
    }

    private void showRanges() {
        ranges.removeAllViews();
        ranges.addView(NowScreen.rangeChoice(shell, () -> {
            double middle = end - span / 2;
            span = NowScreen.RANGES[NowScreen.range()] * 3600.0;
            end = middle + span / 2;
            showRanges();
            show();
        }));
    }

    private View value(strGlucose last) {
        Readings recent = UiLink.mainReadings(last.time - 900, last.time);
        Zone zone = Zone.of(NowScreen.mgdl(last, recent), UiLink.targetLow(), UiLink.targetHigh());
        Trend trend = Trend.of(last.rate);
        LinearLayout row = ui.row();
        TextView number = ui.text(last.value, 56, Ui.BOLD, zone == Zone.IN ? ui.p.ink : ui.p.zone(zone));
        number.setLetterSpacing(-0.03f);
        row.addView(number, Ui.wrap());
        LinearLayout.LayoutParams arrow = new LinearLayout.LayoutParams(ui.dp(46), ui.dp(46));
        row.addView(NowScreen.arrow(ui, trend, ui.p.zone(zone), 46), ui.start(arrow, 12));
        LinearLayout words = ui.column();
        words.addView(ui.text(NowScreen.trendWords(ui, trend, recent), 15, Ui.BOLD, ui.p.ink), Ui.wrap());
        words.addView(ui.text(GlucoseText.unit(UiLink.mmol()) + ", " + shell.ago(last.time), 14, Ui.REGULAR, ui.p.muted),
                ui.top(Ui.wrap(), 4));
        String[] board = NowScreen.onBoard(AapsReceiver.board());
        if (board != null) words.addView(ui.text(ui.str(R.string.ui_aaps_on_board, board[0], board[1]), 14, Ui.REGULAR, ui.p.muted), ui.top(Ui.wrap(), 4));
        row.addView(words, ui.start(Ui.wrap(), 12));
        return row;
    }

    private View trouble(SensorState sensor, HomeState state, long now) {
        TextView text = ui.text(NowScreen.sensorWord(ui, sensor, state, now), 26, Ui.BOLD, ui.p.ink);
        text.setPadding(0, ui.dp(8), 0, 0);
        return ui.button(text, () -> shell.open("sensor"));
    }

    private void show() {
        if (following) end = rightNow();
        long from = (long) (end - span), to = (long) end;
        if (from < loadedFrom || to > loadedTo) {
            loadedFrom = (long) (from - span);
            loadedTo = (long) (to + span);
            main = UiLink.mainReadings(loadedFrom, loadedTo);
        }
        NowScreen.fillGraph(graph, shell, main, from, to, live);
        ui.enable(later, !following);
        away.removeAllViews();
        if (!following && end < rightNow() - span * 0.05) {
            LinearLayout row = ui.row();
            row.addView(ui.text(shell.longDate((long) (end - span / 2)), 14, Ui.MEDIUM, ui.p.muted), Ui.wrap());
            row.addView(ui.pill(ui.str(R.string.ui_back_to_now), 14, 40, ui.p.surface, ui.p.accent, this::toNow), ui.start(Ui.wrap(), 10));
            away.addView(row);
        }
    }

    private void toNow() {
        scroller.forceFinished(true);
        following = true;
        show();
    }

    private void jump(double to) {
        scroller.forceFinished(true);
        moveTo(to);
    }

    private void moveTo(double to) {
        following = to >= rightNow();
        end = to;
        show();
    }

    private void center(long moment) {
        if (moment <= 0) {
            shell.say(ui.str(R.string.ui_nothing_found), null);
            return;
        }
        jump(moment + span / 2);
    }

    @Override public void move(double seconds) {
        scroller.forceFinished(true);
        moveTo(end + seconds);
    }

    @Override public void zoom(float factor) {
        double middle = end - span / 2;
        span = Math.max(MIN_SPAN, Math.min(MAX_SPAN, span / factor));
        if (!following) end = middle + span / 2;
        show();
    }

    @Override public void settle(float speed, double secondsPerPixel) {
        scroller.fling(0, 0, (int) speed, 0, Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 0);
        graph.postOnAnimation(new Runnable() {
            private int x = 0;

            @Override public void run() {
                if (!scroller.computeScrollOffset() || !graph.isAttachedToWindow()) return;
                int next = scroller.getCurrX();
                moveTo(end - (next - x) * secondsPerPixel);
                x = next;
                if (following) scroller.forceFinished(true);
                else graph.postOnAnimation(this);
            }
        });
    }

    private void openGoTo() {
        shell.open(new Sheet(shell) {
            private LinearLayout pair;

            @Override void fill(LinearLayout body, boolean side) {
                pair = null;
                body.addView(ui.text(ui.str(R.string.ui_go_to), 20, Ui.BOLD, ui.p.ink), Ui.wide());
                add(body, R.string.ui_time_now, SideScreen.this::toNow);
                add(body, R.string.ui_week_back, () -> jump(end - 7 * 86400));
                add(body, R.string.ui_week_later, () -> jump(end + 7 * 86400));
                add(body, R.string.ui_last_low, () -> center(lastOutside(true, (long) (end - span / 2))));
                add(body, R.string.ui_last_high, () -> center(lastOutside(false, (long) (end - span / 2))));
                add(body, R.string.ui_last_entry, () -> {
                    List<UiLink.Entry> last = shell.entries(0, Shell.now(), 1);
                    center(last.isEmpty() ? -1 : last.get(0).time);
                });
            }

            private void add(LinearLayout body, int label, Runnable action) {
                View button = ui.pill(ui.str(label), 16, 56, ui.p.soft, ui.p.ink, () -> {
                    shell.closeSheet();
                    action.run();
                });
                if (pair != null) {
                    pair.addView(button, ui.start(Ui.share(1), 8));
                    pair = null;
                    return;
                }
                pair = ui.row();
                pair.addView(button, Ui.share(1));
                body.addView(pair, ui.top(Ui.wide(), 10));
            }
        });
    }

    /** Looks back a month at a time. */
    static long lastOutside(boolean below, long before) {
        float limit = below ? UiLink.targetLow() : UiLink.targetHigh();
        final long month = 30 * 86400L;
        for (int i = 0; i < 12; i++) {
            long to = before - i * month;
            long found = UiLink.mainReadings(to - month, to).findLast(below, limit, to);
            if (found > 0) return found;
        }
        return -1;
    }

}
