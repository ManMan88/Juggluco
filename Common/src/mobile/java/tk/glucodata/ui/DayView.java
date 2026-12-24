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
import android.graphics.Path;
import android.view.View;

/** The typical day: the middle value and how far most days lie from it. */
final class DayView extends View {
    private final Palette p;
    private final float density, sp;
    private final float[][] bands;
    private final float low, high, top;
    private final String[] hours;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    DayView(Context context, Palette palette, float[][] bands, float low, float high, String[] hours) {
        super(context);
        p = palette;
        this.bands = bands;
        this.low = low;
        this.high = high;
        this.hours = hours;
        density = getResources().getDisplayMetrics().density;
        sp = getResources().getDisplayMetrics().scaledDensity;
        float highest = 265;
        for (float[] band : bands) if (band[4] > highest) highest = band[4];
        top = highest + 15;
    }

    private float bottom() {
        return getHeight() - 22 * sp;
    }

    private float x(int i) {
        return getWidth() * i / (float) (bands.length - 1);
    }

    private float y(float v) {
        return bottom() * (1 - (Math.max(40, v) - 40) / (top - 40));
    }

    @Override protected void onDraw(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.band);
        canvas.drawRect(0, y(high), getWidth(), y(low), paint);
        area(canvas, 0, 4, 50);
        area(canvas, 1, 3, 90);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3 * density);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(p.ok);
        path.rewind();
        boolean pen = false;
        for (int i = 0; i < bands.length; i++) {
            boolean known = !Float.isNaN(bands[i][2]);
            if (known && pen) path.lineTo(x(i), y(bands[i][2]));
            else if (known) path.moveTo(x(i), y(bands[i][2]));
            pen = known;
        }
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.muted);
        paint.setTextSize(12 * sp);
        for (int i = 0; i < hours.length; i++) {
            paint.setTextAlign(i == 0 ? Paint.Align.LEFT : i == hours.length - 1 ? Paint.Align.RIGHT : Paint.Align.CENTER);
            canvas.drawText(hours[i], getWidth() * i / (float) (hours.length - 1), getHeight() - 4 * density, paint);
        }
    }

    private void area(Canvas canvas, int under, int above, int alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.ok);
        paint.setAlpha(alpha);
        for (int from = 0; from < bands.length; from++) {
            if (Float.isNaN(bands[from][2])) continue;
            int to = from;
            while (to + 1 < bands.length && !Float.isNaN(bands[to + 1][2])) to++;
            path.rewind();
            path.moveTo(x(from), y(bands[from][above]));
            for (int i = from + 1; i <= to; i++) path.lineTo(x(i), y(bands[i][above]));
            for (int i = to; i >= from; i--) path.lineTo(x(i), y(bands[i][under]));
            path.close();
            canvas.drawPath(path, paint);
            from = to;
        }
        paint.setAlpha(255);
    }
}
