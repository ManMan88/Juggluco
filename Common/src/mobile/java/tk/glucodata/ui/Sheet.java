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

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.core.graphics.Insets;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A panel that slides over the page: from the bottom, or from the side when the phone lies on its side. */
abstract class Sheet {
    final Shell shell;
    Ui ui;
    private LinearLayout body;
    private FrameLayout frame;
    private boolean side;
    private Insets bars = Insets.NONE;

    Sheet(Shell shell) {
        this.shell = shell;
        ui = shell.ui;
    }

    abstract void fill(LinearLayout body, boolean side);

    float sideWidth() {
        return 400;
    }

    void attach(FrameLayout parent, boolean side, Insets bars) {
        this.side = side;
        ui = shell.ui;
        ScrollView scroll = new ScrollView(shell.act);
        scroll.setVerticalScrollBarEnabled(false);
        body = ui.column();
        scroll.addView(body, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        frame = new FrameLayout(shell.act);
        GradientDrawable shape = ui.shape(ui.p.surface, 0);
        float r = ui.dp(26);
        shape.setCornerRadii(side ? new float[]{r, r, 0, 0, 0, 0, r, r} : new float[]{r, r, r, r, 0, 0, 0, 0});
        frame.setBackground(shape);
        frame.setClickable(true);
        frame.addView(scroll, new FrameLayout.LayoutParams(MATCH_PARENT, side ? MATCH_PARENT : WRAP_CONTENT));
        FrameLayout.LayoutParams params = side
                ? new FrameLayout.LayoutParams(Math.min(ui.dp(sideWidth()) + bars.right, shell.getResources().getDisplayMetrics().widthPixels - ui.dp(60)), MATCH_PARENT, Gravity.RIGHT)
                : new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM);
        parent.addView(frame, params);
        insets(bars);
        fill(body, side);
    }

    void insets(Insets bars) {
        this.bars = bars;
        if (body == null) return;
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) frame.getLayoutParams();
        params.topMargin = side ? 0 : bars.top + ui.dp(12);
        frame.setLayoutParams(params);
        body.setPadding(ui.dp(20) + (side ? 0 : bars.left), ui.dp(side ? 12 : 20) + (side ? bars.top : 0), ui.dp(20) + bars.right,
                ui.dp(20) + bars.bottom);
    }

    void refill() {
        body.removeAllViews();
        fill(body, side);
        insets(bars);
    }
}
