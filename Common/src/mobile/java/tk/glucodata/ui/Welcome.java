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
import android.widget.LinearLayout;
import android.widget.TextView;

import tk.glucodata.Applic;
import tk.glucodata.Natives;
import tk.glucodata.NewUi;
import tk.glucodata.R;
import tk.glucodata.UiLink;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/** The first start: unit, target range and AAPS. */
final class Welcome {
    private static final int STEPS = 3;
    private static int step = 0;

    private Welcome() {}

    static boolean back(Shell shell) {
        if (step == 0) return false;
        step--;
        shell.render();
        return true;
    }

    private static void to(Shell shell, int next) {
        step = next;
        shell.render();
    }

    /** The older screens get a theme that fits, and the tabs open. */
    private static void done(Shell shell, String page) {
        step = 0;
        NewUi.welcomed();
        shell.pages.tab(PageStack.NOW);
        if (page != null) shell.pages.open(page);
        if (UiLink.matchTheme(shell.ui.p.dark)) shell.act.recreate();
        else shell.render();
    }

    static Screen make(final Shell shell) {
        final Ui ui = shell.ui;
        Page page = new Page(shell, "", false);
        LinearLayout root = (LinearLayout) page.view;
        root.removeViewAt(0);
        LinearLayout dots = ui.row();
        dots.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(16));
        for (int i = 0; i < STEPS; i++) {
            View dot = new View(shell.act);
            dot.setBackground(ui.shape(i <= step ? ui.p.accent : ui.p.track, 3));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ui.dp(5), 1);
            if (i > 0) params.setMarginStart(ui.dp(6));
            dots.addView(dot, params);
        }
        root.addView(dots, 0, Ui.wide());
        LinearLayout buttons = ui.column();
        buttons.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(16));
        root.addView(buttons, Ui.wide());
        if (step == 0) unit(shell, page, buttons);
        else if (step == 1) range(shell, page, buttons);
        else aaps(shell, page, buttons);
        return page;
    }

    private static void words(Page page, Ui ui, int title, int text) {
        TextView head = ui.text(ui.str(title), 32, Ui.BOLD, ui.p.ink);
        page.loose(head, 12);
        TextView words = ui.text(ui.str(text), 17, Ui.REGULAR, ui.p.muted);
        words.setLineSpacing(0, 1.25f);
        page.loose(words, 10);
    }

    private static void unit(final Shell shell, Page page, LinearLayout buttons) {
        final Ui ui = shell.ui;
        words(page, ui, R.string.ui_which_unit, R.string.ui_which_unit_text);
        final int unit = Natives.getunit();
        String[][] units = {{"mg/dL", "110"}, {"mmol/L", "6.1"}};
        for (int i = 0; i < 2; i++) {
            final int value = i == 0 ? 2 : 1;
            LinearLayout card = ui.column();
            android.graphics.drawable.GradientDrawable shape = ui.shape(ui.p.surface, 20);
            shape.setStroke(ui.dp(3), unit == value ? ui.p.accent : ui.p.surface);
            card.setBackground(ui.touchable(shape, 20));
            card.setPadding(ui.dp(24), ui.dp(22), ui.dp(24), ui.dp(22));
            card.addView(ui.text(units[i][0], 23, Ui.BOLD, ui.p.ink), Ui.wide());
            card.addView(ui.text(ui.str(R.string.ui_for_example, units[i][1]), 16, Ui.REGULAR, ui.p.muted), ui.top(Ui.wide(), 5));
            card.setSelected(unit == value);
            page.loose(ui.button(card, () -> {
                Applic.app.setunit(value);
                shell.render();
            }), 14);
        }
        TextView next = ui.primary(ui.str(R.string.ui_next), () -> to(shell, 1));
        ui.enable(next, unit == 1 || unit == 2);
        buttons.addView(next, Ui.wide());
    }

    private static void range(final Shell shell, Page page, LinearLayout buttons) {
        Ui ui = shell.ui;
        words(page, ui, R.string.ui_your_target, R.string.ui_your_target_text);
        page.section(0);
        page.step(R.string.ui_target_from, null, Pages.target(true, UiLink.mmol(), shell));
        page.step(R.string.ui_target_to, null, Pages.target(false, UiLink.mmol(), shell));
        buttons.addView(ui.primary(ui.str(R.string.ui_next), () -> to(shell, 2)), Ui.wide());
        buttons.addView(ui.pill(ui.str(R.string.ui_back), 16, 48, 0, ui.p.accent, () -> to(shell, 0)), ui.top(Ui.wide(), 4));
    }

    private static void aaps(final Shell shell, Page page, LinearLayout buttons) {
        Ui ui = shell.ui;
        words(page, ui, R.string.ui_use_aaps, R.string.ui_use_aaps_text);
        page.section(0);
        page.toggle(R.string.ui_send_to_aaps, null, () -> UiLink.sendsTo(Receivers::isAaps), on -> Pages.sendTo(shell, "AAPS", Receivers::isAaps, on));
        buttons.addView(ui.primary(ui.str(R.string.ui_start_a_sensor), () -> done(shell, "newsensor")), Ui.wide());
        buttons.addView(ui.pill(ui.str(R.string.ui_later), 16, 48, 0, ui.p.accent, () -> done(shell, null)), ui.top(Ui.wide(), 4));
    }
}
