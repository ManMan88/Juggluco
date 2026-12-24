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

import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import tk.glucodata.R;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A scrolling page with a title and cards of rows. */
class Page extends Screen {
    interface Get<T> {
        T get();
    }

    interface Set<T> {
        void set(T value);
    }

    final Shell shell;
    final Ui ui;
    final LinearLayout body;
    private LinearLayout card;

    Page(Shell shell, String title, boolean back) {
        this(shell, title, back, null);
    }

    Page(Shell shell, String title, boolean back, View action) {
        this.shell = shell;
        ui = shell.ui;
        LinearLayout root = ui.column();
        LinearLayout header = ui.row();
        header.setPadding(ui.dp(back ? 8 : 20), ui.dp(8), ui.dp(12), ui.dp(6));
        header.setMinimumHeight(ui.dp(62));
        if (back) {
            View arrow = ui.iconButton(Icon.BACK, R.string.ui_back, ui.p.ink, shell::back);
            if (shell.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) arrow.setRotation(180);
            header.addView(arrow);
        }
        TextView heading = ui.text(title, 26, Ui.BOLD, ui.p.ink);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        header.addView(heading, ui.start(Ui.share(1), back ? 4 : 0));
        if (action != null) header.addView(action);
        root.addView(header, Ui.wide());
        body = ui.column();
        body.setPadding(ui.dp(20), ui.dp(2), ui.dp(20), ui.dp(28));
        ScrollView scroll = new ScrollView(shell.act);
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(shell.landscape() ? ui.dp(560) : MATCH_PARENT, WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL);
        scroll.addView(body, params);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        view = root;
    }

    /* ------------------------------------------------------------ cards */

    Page section(int title) {
        return section(title == 0 ? null : ui.str(title));
    }

    Page section(String title) {
        boolean first = body.getChildCount() == 0;
        if (title != null) {
            TextView head = ui.text(title, 15, Ui.MEDIUM, ui.p.muted);
            if (android.os.Build.VERSION.SDK_INT >= 28) head.setAccessibilityHeading(true);
            body.addView(head, ui.top(Ui.wide(), first ? 4 : 20));
        }
        card = ui.card();
        body.addView(card, ui.top(Ui.wide(), title != null ? 8 : first ? 0 : 16));
        return this;
    }

    void add(View row) {
        if (card.getChildCount() > 0) card.addView(ui.divider());
        card.addView(row, Ui.wide());
    }

    void loose(View view, float top) {
        body.addView(view, ui.top(Ui.wide(), top));
    }

    /* ------------------------------------------------------------ rows */

    private LinearLayout line(float minHeight) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(minHeight));
        row.setPadding(ui.dp(16), ui.dp(9), ui.dp(16), ui.dp(9));
        return row;
    }

    private LinearLayout words(String label, String sub, int color) {
        LinearLayout words = ui.column();
        words.addView(ui.text(label, 16, Ui.MEDIUM, color), Ui.wide());
        if (sub != null && !sub.isEmpty()) words.addView(ui.text(sub, 14, Ui.REGULAR, ui.p.muted), ui.top(Ui.wide(), 4));
        return words;
    }

    private View arrow() {
        View arrow = ui.icon(Icon.NEXT, ui.p.muted, 20);
        if (shell.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) arrow.setRotation(180);
        return arrow;
    }

    /** A row that opens something. */
    Page nav(String icon, String label, String sub, String value, Runnable open) {
        LinearLayout row = line(60);
        if (icon != null) row.addView(ui.icon(icon, ui.p.accent, 24), pad());
        row.addView(words(label, sub, ui.p.ink), Ui.share(1));
        if (value != null) {
            TextView text = ui.oneLine(ui.text(value, 16, Ui.MEDIUM, ui.p.muted));
            text.setMaxWidth(ui.dp(170));
            row.addView(text, ui.start(Ui.wrap(), 8));
        }
        row.addView(arrow(), ui.start(new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)), 8));
        row.setBackground(ui.touchable(null, 0));
        add(ui.button(row, open));
        return this;
    }

    private LinearLayout.LayoutParams pad() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ui.dp(24), ui.dp(24));
        params.setMarginEnd(ui.dp(14));
        return params;
    }

    Page nav(int label, String sub, Runnable open) {
        return nav(null, ui.str(label), sub, null, open);
    }

    /** A row that does something at once. */
    Page action(int label, String sub, Runnable action) {
        LinearLayout row = line(60);
        row.addView(words(ui.str(label), sub, ui.p.ink), Ui.share(1));
        row.setBackground(ui.touchable(null, 0));
        add(ui.button(row, action));
        return this;
    }

    Page danger(int label, Runnable action) {
        LinearLayout row = line(60);
        row.addView(words(ui.str(label), null, ui.p.low), Ui.share(1));
        row.setBackground(ui.touchable(null, 0));
        add(ui.button(row, action));
        return this;
    }

    private Toggle toggle(String label, final Get<Boolean> get, final Set<Boolean> set) {
        final Toggle toggle = new Toggle(shell.act, ui.p, get.get());
        toggle.setPadding(ui.dp(6), ui.dp(11), 0, ui.dp(11));
        toggle.setContentDescription(label);
        toggle.setOnClickListener(v -> {
            set.set(!toggle.isOn());
            toggle.set(get.get());
        });
        return toggle;
    }

    Page toggle(int label, String sub, Get<Boolean> get, Set<Boolean> set) {
        return toggle(ui.str(label), sub, get, set);
    }

    Page toggle(String label, String sub, Get<Boolean> get, Set<Boolean> set) {
        LinearLayout row = line(60);
        LinearLayout words = words(label, sub, ui.p.ink);
        words.getChildAt(0).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(words, Ui.share(1));
        final Toggle toggle = toggle(label, get, set);
        row.addView(toggle, Ui.wrap());
        row.setBackground(ui.touchable(null, 0));
        row.setOnClickListener(v -> toggle.performClick());
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(row);
        return this;
    }

    /** A row that opens a page, with a switch of its own. */
    Page split(String icon, String label, String sub, Get<Boolean> get, Set<Boolean> set, Runnable open) {
        LinearLayout row = ui.row();
        LinearLayout left = line(60);
        if (icon != null) left.addView(ui.icon(icon, ui.p.accent, 24), pad());
        left.addView(words(label, sub, ui.p.ink), Ui.share(1));
        left.setBackground(ui.touchable(null, 0));
        row.addView(ui.button(left, open), Ui.share(1));
        Toggle toggle = toggle(label, get, set);
        LinearLayout.LayoutParams params = Ui.wrap();
        params.setMarginEnd(ui.dp(16));
        row.addView(toggle, params);
        add(row);
        return this;
    }

    interface Stepper {
        String text();
        void step(int direction);
    }

    Page step(int label, String sub, Stepper stepper) {
        return step(ui.str(label), sub, stepper);
    }

    Page step(String label, String sub, Stepper stepper) {
        LinearLayout rows = ui.column();
        rows.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(12));
        rows.addView(words(label, sub, ui.p.ink), Ui.wide());
        LinearLayout row = ui.row();
        TextView value = ui.text(stepper.text(), 24, Ui.BOLD, ui.p.ink);
        value.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        value.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        row.addView(stepButton("−", ui.str(R.string.ui_lower, label), -1, stepper, value), square());
        row.addView(value, Ui.share(1));
        row.addView(stepButton("+", ui.str(R.string.ui_raise, label), 1, stepper, value), square());
        rows.addView(row, ui.top(Ui.wide(), 6));
        add(rows);
        return this;
    }

    private LinearLayout.LayoutParams square() {
        return new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48));
    }

    /** Repeats while it is held. */
    private View stepButton(String sign, String description, int direction, Stepper stepper, TextView value) {
        Runnable step = () -> {
            stepper.step(direction);
            value.setText(stepper.text());
        };
        TextView button = ui.pill(sign, 22, 48, ui.p.soft, ui.p.ink, step);
        button.setPadding(0, 0, 0, 0);
        button.setContentDescription(description);
        Runnable repeat = new Runnable() {
            @Override public void run() {
                if (!button.isPressed() || !button.isAttachedToWindow()) return;
                step.run();
                button.postDelayed(this, 120);
            }
        };
        button.setOnLongClickListener(v -> {
            repeat.run();
            return true;
        });
        button.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL)
                v.removeCallbacks(repeat);
            return false;
        });
        return button;
    }

    Page choice(int label, String[] options, int selected, Ui.Pick pick) {
        LinearLayout row = line(68);
        row.addView(ui.text(ui.str(label), 16, Ui.MEDIUM, ui.p.ink), Ui.share(1));
        row.addView(ui.segments(options, selected, ui.p.soft, 44, false, pick), ui.start(Ui.wrap(), 10));
        add(row);
        return this;
    }

    /** Choices that need more room than one row has. */
    Page choices(int label, String[] options, int selected, Ui.Pick pick) {
        LinearLayout rows = ui.column();
        rows.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
        rows.addView(ui.text(ui.str(label), 16, Ui.MEDIUM, ui.p.ink), Ui.wide());
        Flow flow = new Flow(shell.act, ui.dp(8));
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            boolean on = i == selected;
            TextView chip = ui.pill(options[i], 15, 44, on ? ui.p.accent : ui.p.soft, on ? ui.p.onAccent : ui.p.ink,
                    () -> pick.picked(index));
            chip.setSelected(on);
            flow.addView(chip);
        }
        rows.addView(flow, ui.top(Ui.wide(), 10));
        add(rows);
        return this;
    }

    Page radio(String label, boolean on, Runnable pick) {
        LinearLayout row = line(56);
        row.addView(words(label, null, on ? ui.p.accent : ui.p.ink), Ui.share(1));
        if (on) row.addView(ui.icon("M5 12l5 5 9-10", ui.p.accent, 22));
        row.setSelected(on);
        row.setBackground(ui.touchable(null, 0));
        add(ui.button(row, pick));
        return this;
    }

    Page info(int label, String value) {
        LinearLayout row = line(52);
        row.addView(ui.text(ui.str(label), 16, Ui.REGULAR, ui.p.muted), Ui.wrap());
        TextView text = ui.text(value, 16, Ui.MEDIUM, ui.p.ink);
        text.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        row.addView(text, ui.start(Ui.share(1), 12));
        add(row);
        return this;
    }

    Page note(int text) {
        return note(ui.str(text));
    }

    Page note(String text) {
        TextView note = ui.text(text, 15, Ui.REGULAR, ui.p.muted);
        note.setLineSpacing(0, 1.25f);
        note.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
        add(note);
        return this;
    }

    Page primary(int label, Runnable action) {
        FrameLayout box = new FrameLayout(shell.act);
        box.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        box.addView(ui.primary(ui.str(label), action));
        add(box);
        return this;
    }

    EditText field(int label, String text, String hint, boolean secret, int type) {
        LinearLayout rows = ui.column();
        rows.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(8));
        TextView name = ui.text(ui.str(label), 14, Ui.MEDIUM, ui.p.muted);
        rows.addView(name, Ui.wide());
        EditText edit = new EditText(shell.act);
        edit.setId(View.generateViewId());
        name.setLabelFor(edit.getId());
        edit.setInputType(InputType.TYPE_CLASS_TEXT | type | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (secret) {
            edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            edit.setTransformationMethod(new PasswordTransformationMethod());
        }
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        edit.setSingleLine(true);
        edit.setText(text);
        edit.setHint(hint);
        edit.setTextSize(17);
        edit.setTextColor(ui.p.ink);
        edit.setHintTextColor(ui.p.muted);
        edit.setBackground(null);
        edit.setPadding(0, 0, 0, 0);
        edit.setMinHeight(ui.dp(44));
        edit.setContentDescription(null);
        rows.addView(edit, Ui.wide());
        add(rows);
        return edit;
    }
}
