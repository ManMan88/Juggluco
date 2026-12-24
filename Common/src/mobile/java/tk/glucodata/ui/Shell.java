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

import android.annotation.SuppressLint;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import tk.glucodata.AapsReceiver;
import tk.glucodata.AlarmKinds;
import tk.glucodata.Applic;
import tk.glucodata.Log;
import tk.glucodata.MainActivity;
import tk.glucodata.Natives;
import tk.glucodata.NewUi;
import tk.glucodata.R;
import tk.glucodata.UiLink;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * The tabs, the page in front of them, the alarm banner and the sheets.
 * It lies over the graph and looks at the stored data by itself, so that nothing has to be called when a reading arrives.
 */
@SuppressLint("ViewConstructor")
public final class Shell extends FrameLayout {
    private static final String LOG_ID = "Shell";
    private static final int TICK = 500;
    private static final int SNOOZE_MINUTES = 15;
    static final String WELCOME = "welcome";

    final MainActivity act;
    final PageStack pages;
    Ui ui;
    /** Statistics are worked out here, one after the other. */
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Insets bars = Insets.NONE;
    private int keyboard = 0;

    private LinearLayout main;
    private FrameLayout banner, content, sheets;
    private View tabBar;
    private Screen screen;
    private Sheet sheet;
    private View snack;
    private boolean running, away, covered;
    private long mark = Long.MIN_VALUE;
    private int ring = -1;
    private boolean testing;

    public Shell(MainActivity act, PageStack pages) {
        super(act);
        this.act = act;
        this.pages = pages;
        setMotionEventSplittingEnabled(false);
        ViewCompat.setOnApplyWindowInsetsListener(this, (v, insets) -> {
            Insets now = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            if (!now.equals(bars) || ime != keyboard) {
                bars = now;
                keyboard = ime;
                applyInsets();
            }
            return insets;
        });
        rebuild();
    }

    /* ------------------------------------------------------------ building */

    boolean landscape() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    boolean showsSideGraph() {
        return landscape() && pages.current().equals(PageStack.NOW);
    }

    /** Makes everything again, after a change of colours or size. */
    public void rebuild() {
        ui = new Ui(act, Natives.getInvertColors() ? Palette.DARK : Palette.LIGHT);
        hideKeyboard();
        removeAllViews();
        Sheet open = sheet;
        sheet = null;
        snack = null;
        ring = -1;
        setBackgroundColor(ui.p.bg);
        main = ui.column();
        banner = new FrameLayout(act);
        content = new FrameLayout(act);
        main.addView(content, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        addView(main, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        sheets = new FrameLayout(act);
        addView(sheets, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        render();
        if (open != null) open(open);
        checkAlarm();
        act.lightBars(!ui.p.dark);
    }

    private boolean fullPage() {
        return showsSideGraph() || pages.current().equals(WELCOME) || pages.current().equals("newsensor");
    }

    /** Shows the current page, at the place where it was scrolled to if it is the same page. */
    void render() {
        ScrollView old = screen == null ? null : findScroll(screen.view);
        String page = pages.current();
        int scroll = old != null && page.equals(old.getTag()) ? old.getScrollY() : 0;
        content.removeAllViews();
        try {
            screen = showsSideGraph() ? new SideScreen(this) : Pages.make(this, page);
        } catch (Throwable th) {
            Log.stack(LOG_ID, "page " + page, th);
            screen = Pages.failed(this);
        }
        content.addView(screen.view, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        placeBanner();
        final ScrollView now = findScroll(screen.view);
        if (now != null) {
            now.setTag(page);
            if (scroll > 0) {
                final int to = scroll;
                now.addOnLayoutChangeListener(new OnLayoutChangeListener() {
                    @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                        now.removeOnLayoutChangeListener(this);
                        now.scrollTo(0, to);
                    }
                });
            }
        }
        if (tabBar != null) main.removeView(tabBar);
        tabBar = null;
        if (!fullPage()) {
            tabBar = makeTabs();
            main.addView(tabBar, Ui.wide());
        }
        applyInsets();
        mark = dataMark();
    }

    /** Below the header of a page, because the notification of the alarm covers the top of the screen for a while. */
    private void placeBanner() {
        Ui.clear(banner);
        if (fullPage()) main.addView(banner, 0, Ui.wide());
        else ((LinearLayout) screen.view).addView(banner, 1, Ui.wide());
    }

    private static ScrollView findScroll(View view) {
        if (view instanceof ScrollView) return (ScrollView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                ScrollView found = findScroll(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private void applyInsets() {
        if (main == null) return;
        main.setPadding(bars.left, bars.top, bars.right, tabBar == null ? Math.max(keyboard, bars.bottom) : 0);
        if (tabBar != null) {
            tabBar.setPadding(0, ui.dp(8), 0, ui.dp(8) + bars.bottom);
            tabBar.setVisibility(keyboard > bars.bottom ? GONE : VISIBLE);
            if (keyboard > bars.bottom) main.setPadding(bars.left, bars.top, bars.right, keyboard);
        }
        if (sheet != null) sheet.insets(bars);
        placeSnack();
    }

    private View makeTabs() {
        LinearLayout bar = ui.row();
        bar.setBackgroundColor(ui.p.surface);
        String on = pages.highlighted();
        bar.addView(tab(Icon.NOW, R.string.ui_now, PageStack.NOW, on), Ui.share(1));
        bar.addView(tab(Icon.HISTORY, R.string.ui_history, PageStack.HISTORY, on), Ui.share(1));
        ImageView add = ui.icon(Icon.PLUS, ui.p.onAccent, 26);
        add.setScaleType(ImageView.ScaleType.CENTER);
        add.setContentDescription(ui.str(R.string.ui_add_entry));
        add.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        add.setBackground(ui.touchable(ui.shape(ui.p.accent, 22), 22));
        ui.button(add, this::openAdd);
        bar.addView(add, new LinearLayout.LayoutParams(ui.dp(64), ui.dp(56)));
        bar.addView(tab(Icon.STATISTICS, R.string.ui_statistics, PageStack.STATISTICS, on), Ui.share(1));
        bar.addView(tab(Icon.MORE, R.string.ui_more, PageStack.MORE, on), Ui.share(1));
        return bar;
    }

    private View tab(String icon, int label, final String page, String on) {
        boolean selected = page.equals(on);
        int color = selected ? ui.p.accent : ui.p.muted;
        LinearLayout tab = ui.column();
        tab.setGravity(Gravity.CENTER);
        tab.setMinimumHeight(ui.dp(56));
        tab.addView(ui.icon(icon, color, 24), Ui.wrap());
        TextView text = ui.oneLine(ui.text(ui.str(label), 12.5f, Ui.MEDIUM, color));
        tab.addView(text, ui.top(Ui.wrap(), 4));
        tab.setSelected(selected);
        tab.setBackground(ui.touchable(null, 16));
        tab.setContentDescription(ui.str(label));
        text.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return ui.button(tab, () -> {
            pages.tab(page);
            Pages.forget();
            hideKeyboard();
            render();
        });
    }

    /* ------------------------------------------------------------ moving around */

    void open(String page) {
        hideKeyboard();
        pages.open(page);
        render();
    }

    public void welcome() {
        pages.tab(PageStack.NOW);
        pages.open(WELCOME);
        render();
    }

    public boolean back() {
        if (away) return false;
        if (sheet != null) {
            closeSheet();
            return true;
        }
        if (pages.current().equals(WELCOME)) return Pages.welcomeBack(this);
        if (!pages.back()) return false;
        hideKeyboard();
        render();
        return true;
    }

    /** Opens the full graph with its own menus. Back returns to the tabs. */
    void openClassicGraph() {
        closeSheet();
        away = true;
        setVisibility(INVISIBLE);
        act.showui = false;
        MainActivity.setonback(() -> {
            // Turning the phone also closes the older screens, but the graph has to stay.
            if (act.isHandlingConfigurationChange()) {
                MainActivity.clearonback();
                handler.post(this::openClassicGraph);
                return;
            }
            away = false;
            act.applyScreenOrientation(getResources().getConfiguration());
            tick();
        });
        act.applyScreenOrientation(getResources().getConfiguration());
        act.requestRender();
    }

    public boolean isAway() {
        return away;
    }

    /** True when the person looks at the shell and nothing covers it. */
    public boolean isInFront() {
        return running && !away && !covered && getVisibility() == VISIBLE && !UiLink.oldScreenOpen();
    }

    void hideKeyboard() {
        tk.glucodata.help.hidekeyboard(act);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        return UiLink.oldScreenOpen();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) {
        return true;
    }

    /* ------------------------------------------------------------ following the data */

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!running) return;
            try {
                tick();
            } catch (Throwable th) {
                Log.stack(LOG_ID, "tick", th);
            }
            handler.postDelayed(this, TICK);
        }
    };

    public void start() {
        if (running) return;
        running = true;
        handler.post(ticker);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(ticker);
    }

    private void tick() {
        boolean message = UiLink.graphHasMessage(act);
        int visible = away || message ? INVISIBLE : VISIBLE;
        if (getVisibility() != visible) setVisibility(visible);
        if (away) return;
        boolean old = UiLink.oldScreenOpen();
        if (covered && !old) {
            covered = false;
            main.setAlpha(1);
            boolean dark = Natives.getInvertColors();
            if (dark != ui.p.dark) rebuild();
            else render();
            act.lightBars(!ui.p.dark);
        }
        if (old && !covered) {
            covered = true;
            // The older windows are easier to read when the page behind them is faint.
            main.setAlpha(0.35f);
        }
        if (!covered && !message && !act.showui) {
            act.showui = true;
            act.showSystemUI();
        }
        checkAlarm();
        long now = dataMark();
        if (now != mark) {
            mark = now;
            screen.update();
        }
    }

    private long dataMark() {
        SensorState sensor = UiLink.sensor();
        long minute = System.currentTimeMillis() / 60000;
        return ((minute * 31 + sensor.last) * 31 + sensor.start + (sensor.used ? 1 : 0)) * 31 + UiLink.entriesMark() + AapsReceiver.mark() * 1000003L;
    }

    /* ------------------------------------------------------------ alarm */

    void testAlarm(int kind) {
        testing = true;
        UiLink.testAlarm(kind, 10);
        checkAlarm();
    }

    private void checkAlarm() {
        int kind = UiLink.ringing();
        if (kind == ring) return;
        ring = kind;
        banner.removeAllViews();
        if (kind < 0) {
            testing = false;
            return;
        }
        final boolean high = kind == AlarmKinds.HIGH || kind == AlarmKinds.VERY_HIGH || kind == AlarmKinds.PRE_HIGH || kind == AlarmKinds.RISING;
        int back = high ? ui.p.high : ui.p.alarm, front = ui.p.onAlarm;
        LinearLayout card = ui.column();
        card.setBackground(ui.shape(back, 20));
        card.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(16));
        LinearLayout title = ui.row();
        title.addView(ui.icon(Icon.BELL, front, 24));
        String name = ui.str(Alarms.title(kind));
        TextView text = ui.text(testing ? ui.str(R.string.ui_alarm_test, name) : name, 17, Ui.BOLD, front);
        text.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        title.addView(text, ui.start(Ui.share(1), 10));
        card.addView(title, Ui.wide());
        LinearLayout buttons = ui.row();
        TextView stop = ui.pill(ui.str(R.string.ui_stop_alarm), 16, 56, front, back, () -> {
            UiLink.stopAlarm();
            checkAlarm();
        });
        stop.setTypeface(Ui.BOLD);
        buttons.addView(stop, Ui.share(1.25f));
        if (!testing && UiLink.canSnooze(kind)) {
            TextView snooze = ui.pill(ui.str(R.string.ui_snooze, SNOOZE_MINUTES), 15, 56, 0, front, () -> {
                UiLink.snooze(kind, SNOOZE_MINUTES);
                checkAlarm();
                say(ui.str(R.string.ui_snoozed, SNOOZE_MINUTES), null);
            });
            GradientDrawable ringShape = ui.shape(0, 28);
            ringShape.setStroke(ui.dp(2), front);
            snooze.setBackground(ui.touchable(ringShape, 28));
            snooze.setPadding(ui.dp(8), 0, ui.dp(8), 0);
            buttons.addView(snooze, ui.start(Ui.share(1), 10));
        }
        card.addView(buttons, ui.top(Ui.wide(), 12));
        LayoutParams params = new LayoutParams(landscape() ? ui.dp(420) : MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
        params.setMargins(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(4));
        banner.addView(card, params);
    }

    /* ------------------------------------------------------------ sheets and messages */

    void openAdd() {
        openAdd(null, -1, "");
    }

    void openAdd(UiLink.Entry edit, int label, String amount) {
        if (UiLink.entriesLocked()) {
            say(ui.str(R.string.ui_entries_locked), null);
            return;
        }
        if (edit != null && UiLink.needsOldEditor(edit)) {
            UiLink.openOldEditor(act, edit);
            return;
        }
        if (UiLink.labels().isEmpty()) return;
        open(new AddSheet(this, edit, label, amount));
    }

    void open(Sheet next) {
        closeSheet();
        hideKeyboard();
        sheet = next;
        View shade = new View(act);
        shade.setBackgroundColor(0x80000000);
        shade.setContentDescription(ui.str(R.string.ui_close));
        ui.button(shade, this::closeSheet);
        sheets.addView(shade, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        next.attach(sheets, landscape(), bars);
        main.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    void closeSheet() {
        if (sheet == null) return;
        sheet = null;
        sheets.removeAllViews();
        main.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    /** A question with a button that can not be undone. */
    void ask(String title, String text, String yes, Runnable action) {
        open(new Sheet(this) {
            @Override void fill(LinearLayout body, boolean side) {
                body.addView(ui.text(title, 20, Ui.BOLD, ui.p.ink), Ui.wide());
                TextView message = ui.text(text, 16, Ui.REGULAR, ui.p.muted);
                message.setLineSpacing(0, 1.25f);
                body.addView(message, ui.top(Ui.wide(), 10));
                LinearLayout buttons = ui.row();
                buttons.addView(ui.pill(ui.str(R.string.ui_cancel), 16, 56, ui.p.soft, ui.p.ink, shell::closeSheet), Ui.share(1));
                buttons.addView(ui.pill(yes, 16, 56, ui.p.low, ui.p.dark ? ui.p.onAlarm : 0xFFFFFFFF, () -> {
                    shell.closeSheet();
                    action.run();
                }), ui.start(Ui.share(1), 10));
                body.addView(buttons, ui.top(Ui.wide(), 22));
            }
        });
    }

    private final Runnable hideSnack = this::removeSnack;

    private void removeSnack() {
        handler.removeCallbacks(hideSnack);
        if (snack != null) removeView(snack);
        snack = null;
    }

    void say(String message, Runnable undo) {
        removeSnack();
        LinearLayout bar = ui.row();
        bar.setBackground(ui.shape(ui.p.ink, 16));
        bar.setPadding(ui.dp(16), 0, ui.dp(6), 0);
        bar.setMinimumHeight(ui.dp(52));
        TextView text = ui.text(message, 15, Ui.MEDIUM, ui.p.bg);
        text.setPadding(0, ui.dp(8), ui.dp(10), ui.dp(8));
        text.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        bar.addView(text, Ui.share(1));
        if (undo != null)
            bar.addView(ui.pill(ui.str(R.string.ui_undo), 15, 44, 0, ui.p.dark ? 0xFF0A6470 : 0xFF6FD3DC, () -> {
                removeSnack();
                undo.run();
            }), Ui.wrap());
        snack = bar;
        addView(bar, new LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM));
        placeSnack();
        handler.postDelayed(hideSnack, undo == null ? 4000 : 7000);
    }

    private void placeSnack() {
        if (snack == null) return;
        LayoutParams params = (LayoutParams) snack.getLayoutParams();
        int bottom = bars.bottom + ui.dp(tabBar == null ? 12 : 84);
        params.setMargins(bars.left + ui.dp(16), 0, bars.right + ui.dp(16), Math.max(bottom, keyboard + ui.dp(12)));
        snack.setLayoutParams(params);
    }

    /* ------------------------------------------------------------ words for times */

    String clock(long sec) {
        return new SimpleDateFormat(Applic.hour24 ? "HH:mm" : "h:mm a", Locale.getDefault()).format(new Date(sec * 1000));
    }

    String minutesOfDay(int minutes) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, minutes / 60);
        cal.set(Calendar.MINUTE, minutes % 60);
        return clock(cal.getTimeInMillis() / 1000);
    }

    String wholeHour(int hour) {
        if (Applic.hour24) return minutesOfDay(hour * 60);
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour);
        return new SimpleDateFormat("h a", Locale.getDefault()).format(cal.getTime());
    }

    String shortDate(long sec) {
        String pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "d MMM");
        return new SimpleDateFormat(pattern, Locale.getDefault()).format(new Date(sec * 1000));
    }

    String longDate(long sec) {
        String pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEE d MMMM");
        return new SimpleDateFormat(pattern, Locale.getDefault()).format(new Date(sec * 1000));
    }

    String fullDate(long sec) {
        return DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(sec * 1000));
    }

    String ago(long sec) {
        long minutes = Math.max(0, now() - sec) / 60;
        if (minutes < 1) return ui.str(R.string.ui_just_now);
        if (minutes < 120) return ui.str(R.string.ui_min_ago, minutes);
        if (minutes < 48 * 60) return ui.str(R.string.ui_hours_ago, minutes / 60);
        return ui.str(R.string.ui_days_ago, minutes / 1440);
    }

    static long now() {
        return System.currentTimeMillis() / 1000;
    }

    void inFront(Runnable result) {
        handler.post(() -> {
            if (isAttachedToWindow()) result.run();
        });
    }

    List<UiLink.Entry> entries(long from, long to, int max) {
        return UiLink.entries(from, to, max);
    }
}
