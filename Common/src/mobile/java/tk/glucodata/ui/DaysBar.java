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

import tk.glucodata.R;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/** How much of the life of a sensor is used. */
final class DaysBar {
    /** From this part on the bar has the colour of a warning. */
    private static final float NEARLY_DONE = 0.9f;
    final View view;

    DaysBar(Ui ui, SensorState sensor, long now) {
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
        LinearLayout words = ui.row();
        words.addView(ui.text(ui.str(R.string.ui_days_used), 16, Ui.REGULAR, ui.p.muted), Ui.share(1));
        words.addView(ui.text(ui.str(R.string.ui_day_of, sensor.dayOfUse(now), sensor.daysTotal()), 16, Ui.MEDIUM, ui.p.ink), Ui.wrap());
        box.addView(words, Ui.wide());
        float used = sensor.partUsed(now);
        LinearLayout bar = ui.row();
        bar.setBackground(ui.shape(ui.p.soft, 5));
        bar.setClipToOutline(true);
        View done = new View(ui.context);
        done.setBackground(ui.shape(used >= NEARLY_DONE ? ui.p.high : ui.p.accent, 5));
        bar.addView(done, new LinearLayout.LayoutParams(0, MATCH_PARENT, Math.max(0.02f, used)));
        bar.addView(new View(ui.context), new LinearLayout.LayoutParams(0, MATCH_PARENT, 1 - used));
        box.addView(bar, ui.top(new LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(10)), 10));
        view = box;
    }
}
