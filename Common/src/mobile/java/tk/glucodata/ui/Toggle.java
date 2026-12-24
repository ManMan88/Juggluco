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

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Switch;

/** An on/off switch. */
final class Toggle extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Palette p;
    private final float density;
    private boolean on;

    Toggle(Context context, Palette palette, boolean on) {
        super(context);
        p = palette;
        this.on = on;
        density = getResources().getDisplayMetrics().density;
    }

    boolean isOn() {
        return on;
    }

    void set(boolean value) {
        on = value;
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(Math.round(46 * density) + getPaddingLeft() + getPaddingRight(),
                Math.round(26 * density) + getPaddingTop() + getPaddingBottom());
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = 46 * density, h = 26 * density, x = getPaddingLeft(), y = getPaddingTop();
        paint.setColor(on ? p.accent : p.track);
        canvas.drawRoundRect(x, y, x + w, y + h, h / 2, h / 2, paint);
        paint.setColor(on ? p.onAccent : p.surface);
        boolean right = on != (getLayoutDirection() == LAYOUT_DIRECTION_RTL);
        canvas.drawCircle(right ? x + w - h / 2 : x + h / 2, y + h / 2, h / 2 - 3 * density, paint);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Switch.class.getName());
        info.setCheckable(true);
        info.setChecked(on);
    }
}
