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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import tk.glucodata.Natives;
import tk.glucodata.R;
import tk.glucodata.UiLink;

/** Adds an entry, or changes one. */
final class AddSheet extends Sheet {
    private static final int[] MINUTES_AGO = {0, 15, 30, 60};
    private static final String LAST_LABEL = "label";
    private static final char[] KEYS = {'1', '2', '3', '4', '5', '6', '7', '8', '9', '.', '0', AmountInput.DELETE};

    private final UiLink.Entry edit;
    private final List<String> labels = UiLink.labels();
    private final boolean mmol = UiLink.mmol();
    private int label, ago = 0;
    private long time;
    private String amount;
    private boolean fresh, exclude, excludeChosen;
    private TextView amountView, unitView, warning, save;

    AddSheet(Shell shell, UiLink.Entry edit, int label, String amount) {
        super(shell);
        this.edit = edit;
        this.amount = amount;
        if (edit != null) {
            this.label = edit.label;
            this.amount = AmountInput.format(edit.value);
            time = edit.time;
            fresh = true;
        } else {
            this.label = label >= 0 ? label : tk.glucodata.NewUi.prefs().getInt(LAST_LABEL, firstInsulin());
        }
        if (this.label >= labels.size()) this.label = 0;
    }

    private int firstInsulin() {
        for (int i = 0; i < labels.size(); i++) if (UiLink.kind(i, labels.get(i)) == EntryKind.INSULIN) return i;
        return 0;
    }

    private EntryKind kind() {
        return UiLink.kind(label, labels.get(label));
    }

    private long moment() {
        return edit != null ? time : Shell.now() - MINUTES_AGO[ago] * 60L;
    }

    @Override float sideWidth() {
        return 720;
    }

    @Override void fill(LinearLayout body, boolean side) {
        body.addView(ui.text(ui.str(edit == null ? R.string.ui_add_entry : R.string.ui_edit_entry), 20, Ui.BOLD, ui.p.ink), Ui.wide());
        LinearLayout first = body, second = body;
        if (side) {
            LinearLayout both = ui.row();
            both.setGravity(Gravity.TOP);
            first = ui.column();
            second = ui.column();
            both.addView(first, Ui.share(1.1f));
            both.addView(second, ui.start(Ui.share(1), 20));
            body.addView(both, Ui.wide());
        }
        addTypes(first);
        addAmount(first, side);
        if (edit == null) addShortcuts(first);
        warning = ui.text(ui.str(R.string.ui_large_amount), 15, Ui.MEDIUM, ui.p.high);
        warning.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        first.addView(warning, ui.top(Ui.wide(), 6));
        addTimes(first);
        if (UiLink.calibrates(label) && edit == null) addCalibration(first);
        addKeys(second, side);
        save = ui.primary("", this::save);
        second.addView(save, ui.top(Ui.wide(), 12));
        if (edit != null) {
            TextView delete = ui.pill(ui.str(R.string.ui_delete_entry), 16, 48, 0, ui.p.low, this::delete);
            second.addView(delete, ui.top(Ui.wide(), 4));
        }
        showAmount();
    }

    private void addTypes(LinearLayout body) {
        Flow flow = new Flow(shell.act, ui.dp(8));
        for (int i = 0; i < labels.size(); i++) {
            final int index = i;
            boolean on = i == label;
            TextView chip = ui.pill(labels.get(i), 15, 44, on ? ui.p.accent : ui.p.soft, on ? ui.p.onAccent : ui.p.ink, () -> {
                if (index == label) return;
                label = index;
                if (edit == null) amount = "";
                excludeChosen = false;
                refill();
            });
            chip.setSelected(on);
            flow.addView(chip);
        }
        body.addView(flow, ui.top(Ui.wide(), 14));
    }

    private void addAmount(LinearLayout body, boolean side) {
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        row.setBaselineAligned(true);
        amountView = ui.text("", side ? 40 : 54, Ui.BOLD, ui.p.ink);
        amountView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        unitView = ui.text("", 20, Ui.REGULAR, ui.p.muted);
        row.addView(amountView, Ui.wrap());
        row.addView(unitView, ui.start(Ui.wrap(), 8));
        body.addView(row, ui.top(Ui.wide(), side ? 8 : 14));
    }

    private void addShortcuts(LinearLayout body) {
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER);
        for (final UiLink.Entry entry : shell.entries(0, Shell.now(), 200)) {
            if (entry.label != label) continue;
            final String last = AmountInput.format(entry.value);
            row.addView(ui.pill(ui.str(R.string.ui_same_as_last, withUnit(last)), 15, 44, 0, ui.p.accent, () -> {
                amount = last;
                fresh = true;
                showAmount();
            }), Ui.wrap());
            break;
        }
        if (label == Natives.getmealvar())
            row.addView(ui.pill(ui.str(R.string.ui_work_out_meal), 15, 44, 0, ui.p.accent, () -> {
                shell.closeSheet();
                UiLink.openMeal(shell.act);
            }), Ui.wrap());
        if (row.getChildCount() > 0) body.addView(row, ui.top(Ui.wide(), 4));
    }

    private void addTimes(LinearLayout body) {
        if (edit == null) {
            String[] names = {ui.str(R.string.ui_time_now), ui.str(R.string.ui_min_ago, 15), ui.str(R.string.ui_min_ago, 30),
                    ui.str(R.string.ui_hours_ago, 1)};
            body.addView(ui.segments(names, ago, ui.p.soft, 44, true, i -> {
                ago = i;
                refill();
            }), ui.top(Ui.wide(), 12));
            return;
        }
        LinearLayout row = ui.row();
        row.addView(ui.pill(ui.str(R.string.ui_minus_5), 15, 44, ui.p.soft, ui.p.ink, () -> move(-300)), Ui.share(1));
        TextView when = ui.text(shell.shortDate(time) + "  " + shell.clock(time), 17, Ui.BOLD, ui.p.ink);
        when.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        row.addView(when, Ui.share(1.4f));
        row.addView(ui.pill(ui.str(R.string.ui_plus_5), 15, 44, ui.p.soft, ui.p.ink, () -> move(300)), Ui.share(1));
        body.addView(row, ui.top(Ui.wide(), 12));
    }

    private void move(int seconds) {
        time = Math.min(Shell.now(), time + seconds);
        refill();
    }

    private void addCalibration(LinearLayout body) {
        final boolean must = UiLink.mustExclude(moment());
        if (must) exclude = true;
        else if (!excludeChosen) exclude = false;
        LinearLayout row = ui.row();
        LinearLayout words = ui.column();
        words.addView(ui.text(ui.str(R.string.ui_use_to_calibrate), 16, Ui.MEDIUM, ui.p.ink));
        if (must) words.addView(ui.text(ui.str(R.string.ui_not_steady), 14, Ui.REGULAR, ui.p.muted), ui.top(Ui.wrap(), 2));
        row.addView(words, Ui.share(1));
        Toggle toggle = new Toggle(shell.act, ui.p, !exclude);
        toggle.setPadding(0, ui.dp(11), 0, ui.dp(11));
        toggle.setContentDescription(ui.str(R.string.ui_use_to_calibrate));
        toggle.setEnabled(!must);
        toggle.setAlpha(must ? 0.45f : 1);
        toggle.setOnClickListener(v -> {
            exclude = !exclude;
            excludeChosen = true;
            toggle.set(!exclude);
        });
        row.addView(toggle, Ui.wrap());
        body.addView(row, ui.top(Ui.wide(), 6));
    }

    private void addKeys(LinearLayout body, boolean side) {
        for (int r = 0; r < 4; r++) {
            LinearLayout row = ui.row();
            for (int c = 0; c < 3; c++) {
                final char key = KEYS[r * 3 + c];
                View view;
                if (key == AmountInput.DELETE) {
                    ImageView icon = ui.icon(Icon.DELETE, ui.p.ink, 26);
                    icon.setScaleType(ImageView.ScaleType.CENTER);
                    icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                    icon.setContentDescription(ui.str(R.string.ui_delete_digit));
                    icon.setBackground(ui.touchable(ui.shape(ui.p.soft, 14), 14));
                    view = ui.button(icon, () -> press(key));
                } else {
                    TextView text = ui.pill(String.valueOf(key), 22, 50, ui.p.soft, ui.p.ink, () -> press(key));
                    text.setBackground(ui.touchable(ui.shape(ui.p.soft, 14), 14));
                    if (key == '.') text.setContentDescription(ui.str(R.string.ui_decimal_point));
                    view = text;
                }
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ui.dp(side ? 46 : 50), 1);
                if (c > 0) params.setMarginStart(ui.dp(6));
                row.addView(view, params);
            }
            body.addView(row, ui.top(Ui.wide(), r == 0 ? 12 : 6));
        }
    }

    private void press(char key) {
        if (fresh && key != AmountInput.DELETE) amount = "";
        fresh = false;
        amount = AmountInput.press(amount, key);
        showAmount();
    }

    private String withUnit(String text) {
        String unit = kind().unit(mmol);
        return unit.isEmpty() ? text : text + " " + unit;
    }

    private void showAmount() {
        amountView.setText(amount.isEmpty() ? "0" : amount);
        amountView.setTextColor(amount.isEmpty() ? ui.p.muted : ui.p.ink);
        String unit = kind().unit(mmol);
        unitView.setText(unit);
        unitView.setVisibility(unit.isEmpty() ? View.GONE : View.VISIBLE);
        boolean good = AmountInput.canSave(amount);
        warning.setVisibility(good && AmountInput.unusual(kind(), AmountInput.value(amount), mmol) ? View.VISIBLE : View.GONE);
        save.setText(good ? ui.str(R.string.ui_save_amount, withUnit(AmountInput.format(AmountInput.value(amount))))
                : ui.str(R.string.ui_enter_amount));
        ui.enable(save, good);
    }

    private void save() {
        if (!AmountInput.canSave(amount)) return;
        final float value = AmountInput.value(amount);
        final int savedLabel = label;
        final String said = labels.get(label) + " " + withUnit(AmountInput.format(value));
        if (edit == null) {
            final long when = moment();
            UiLink.addEntry(when, value, savedLabel, exclude);
            tk.glucodata.NewUi.prefs().edit().putInt(LAST_LABEL, savedLabel).apply();
            shell.closeSheet();
            shell.say(ui.str(R.string.ui_saved, said), () -> {
                UiLink.Entry added = UiLink.findEntry(when, value, savedLabel);
                shell.say(ui.str(added != null && UiLink.deleteEntry(added) ? R.string.ui_undone : R.string.ui_not_found), null);
            });
            return;
        }
        boolean done = UiLink.changeEntry(edit, time, value, savedLabel);
        shell.closeSheet();
        shell.say(done ? ui.str(R.string.ui_updated, said) : ui.str(R.string.ui_not_found), null);
        if (done) shell.render();
    }

    private void delete() {
        final String name = labels.get(edit.label);
        boolean done = UiLink.deleteEntry(edit);
        shell.closeSheet();
        shell.say(done ? ui.str(R.string.ui_deleted, name) : ui.str(R.string.ui_not_found), !done ? null
                : () -> UiLink.addEntry(edit.time, edit.value, edit.label, edit.meal != 0));
    }
}
