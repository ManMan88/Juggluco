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

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import androidx.core.graphics.PathParser;

/** A line drawing on a grid of 24 by 24. */
public final class Icon extends Drawable {
    public static final String
            NOW = "M12 3s7 7.2 7 12a7 7 0 0 1-14 0c0-4.8 7-12 7-12z",
            HISTORY = "M4 6h16M4 12h16M4 18h10",
            PLUS = "M12 5v14M5 12h14",
            STATISTICS = "M5 20V11M12 20V4M19 20v-6",
            MORE = "M5 12h.01M12 12h.01M19 12h.01",
            CLOCK = "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 8v4l3 2",
            PULSE = "M3 12h4l3-7 4 14 3-7h4",
            BACK = "M15 5l-7 7 7 7",
            NEXT = "M9 5l7 7-7 7",
            BELL = "M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4",
            SENSOR = "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 11v2",
            SHARE = "M4 12h13M12 6l6 6-6 6",
            WATCH = "M8 7h8v10H8zM9 7l1-4h4l1 4M9 17l1 4h4l1-4",
            JUMP = "M5 5h14v15H5zM5 10h14M9 3v4M15 3v4",
            SEARCH = "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM16 16l4 4",
            TALK = "M5 9v6h4l5 4V5L9 9zM17 9a4 4 0 0 1 0 6",
            FLOAT = "M4 5h16v14H4zM12 12h6v5h-6z",
            EXPORT = "M12 15V4M8 8l4-4 4 4M5 14v6h14v-6",
            MIRROR = "M4 7h7v10H4zM15 9h5v8h-5z",
            DISPLAY = "M7 3h10v18H7zM11 18h2",
            INSULIN = "M9 3h6M12 3v5M8 8h8v9a4 4 0 0 1-8 0z",
            CARBS = "M12 8c-6-4-9 1-7 7 1 4 4 6 7 4 3 2 6 0 7-4 2-6-1-11-7-7zM12 8c0-2 1-4 3-5",
            TAG = "M4 4h8l8 8-8 8-8-8zM8 8h.01",
            HELP = "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM10 10a2 2 0 1 1 2.5 2v1.5M12 16.5h.01",
            CHAT = "M4 5h16v11H10l-4 4v-4H4z",
            TARGET = "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z",
            ARROW = "M4 12h16M13 5l7 7-7 7",
            DELETE = "M9 5h11v14H9l-6-7zM12 9l5 6M17 9l-5 6";

    private final Path source;
    private final Path scaled = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    private final float width;

    public Icon(String path, int color, int sizePx, float strokeOf24) {
        source = PathParser.createPathFromPathData(path);
        size = sizePx;
        width = strokeOf24;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }

    static String of(EntryKind kind) {
        switch (kind) {
            case INSULIN: return INSULIN;
            case CARBS: return CARBS;
            case ACTIVITY: return PULSE;
            case BLOOD: return TARGET;
            default: return TAG;
        }
    }

    @Override public void draw(Canvas canvas) {
        float scale = Math.min(getBounds().width(), getBounds().height()) / 24f;
        paint.setStrokeWidth(width * scale);
        android.graphics.Matrix matrix = new android.graphics.Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate(getBounds().exactCenterX() - 12 * scale, getBounds().exactCenterY() - 12 * scale);
        source.transform(matrix, scaled);
        canvas.drawPath(scaled, paint);
    }

    @Override public int getIntrinsicWidth() {
        return size;
    }

    @Override public int getIntrinsicHeight() {
        return size;
    }

    @Override public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
    }

    @Override public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
