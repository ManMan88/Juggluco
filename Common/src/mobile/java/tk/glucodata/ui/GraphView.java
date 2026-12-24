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
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/** Draws glucose against time. Touching it shows the value at that moment, or moves through time when a mover is set. */
final class GraphView extends View {
    static final class Mark {
        final long time;
        final EntryKind kind;
        /** Null for a small dose that AAPS gave by itself. */
        final String text;

        Mark(long time, EntryKind kind, String text) {
            this.time = time;
            this.kind = kind;
            this.text = text;
        }
    }

    interface Clock {
        String time(long sec);
    }

    interface Mover {
        void move(double seconds);
        void zoom(float factor);
        void settle(float pixelsPerSecond, double secondsPerPixel);
    }

    private static final float BOTTOM_VALUE = 40, TOP_VALUE = 280;

    private final Palette p;
    private final float density, sp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private Readings main = Readings.EMPTY, history = Readings.EMPTY, scans = Readings.EMPTY;
    private List<Mark> marks = Collections.emptyList();
    private long start, end = 1, now;
    private float low = 70, high = 180, top = TOP_VALUE;
    private boolean mmol, live;
    private Clock clock = sec -> "";
    private float padTop, padBottom, padLeft;
    private double touched = Double.NaN;
    private Mover mover;
    private GestureDetector gestures;
    private ScaleGestureDetector scaling;

    GraphView(Context context, Palette palette) {
        super(context);
        p = palette;
        density = getResources().getDisplayMetrics().density;
        sp = getResources().getDisplayMetrics().scaledDensity;
        text.setTypeface(Ui.MEDIUM);
        text.setTextSize(12 * sp);
        pads(14, 26, 34);
    }

    void pads(float topDp, float bottomDp, float leftDp) {
        padTop = topDp * density;
        padBottom = Math.max(bottomDp * density, 20 * sp);
        padLeft = leftDp * density;
    }

    void setClock(Clock clock) {
        this.clock = clock;
    }

    void setTarget(float low, float high, boolean mmol) {
        this.low = low;
        this.high = high;
        this.mmol = mmol;
    }

    void setData(Readings main, Readings history, Readings scans, List<Mark> marks) {
        this.main = main;
        this.history = history;
        this.scans = scans;
        this.marks = marks;
    }

    /** @param live whether the last reading is the value of this moment */
    void setRange(long start, long end, long now, boolean live) {
        this.start = start;
        this.end = Math.max(end, start + 1);
        this.now = now;
        this.live = live;
        float highest = 0;
        for (Readings r : new Readings[]{main, history, scans})
            for (int i = 0; i < r.size(); i++)
                if (r.time(i) >= start && r.time(i) <= end) highest = Math.max(highest, r.mgdl(i));
        top = Math.max(TOP_VALUE, highest + 15);
        invalidate();
    }

    void setMover(Mover mover) {
        this.mover = mover;
        gestures = new GestureDetector(getContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override public boolean onSingleTapUp(MotionEvent e) {
                touched = Double.isNaN(touched) ? timeAt(e.getX()) : Double.NaN;
                invalidate();
                return true;
            }

            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                touched = Double.NaN;
                GraphView.this.mover.move(dx * secondsPerPixel());
                return true;
            }

            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                GraphView.this.mover.settle(vx, secondsPerPixel());
                return true;
            }
        });
        scaling = new ScaleGestureDetector(getContext(), new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                GraphView.this.mover.zoom(detector.getScaleFactor());
                return true;
            }
        });
    }

    private double secondsPerPixel() {
        return (end - start) / (double) Math.max(1, getWidth() - padLeft);
    }

    private double timeAt(float x) {
        return start + (x - padLeft) * secondsPerPixel();
    }

    private float x(double time) {
        return (float) (padLeft + (time - start) / secondsPerPixel());
    }

    private float y(float mgdl) {
        float height = getHeight() - padTop - padBottom;
        return padTop + height * (1 - (Math.max(BOTTOM_VALUE, mgdl) - BOTTOM_VALUE) / (top - BOTTOM_VALUE));
    }

    private float downX, downY;

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (mover != null) {
            scaling.onTouchEvent(event);
            if (!scaling.isInProgress()) gestures.onTouchEvent(event);
            return true;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                touched = timeAt(downX);
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(event.getX() - downX), dy = Math.abs(event.getY() - downY);
                if (dx > ViewConfiguration.get(getContext()).getScaledTouchSlop() && dx > dy)
                    getParent().requestDisallowInterceptTouchEvent(true);
                touched = timeAt(event.getX());
                break;
            default:
                touched = Double.NaN;
        }
        invalidate();
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        float width = getWidth(), bottom = getHeight() - padBottom;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.band);
        canvas.drawRect(0, y(high), width, y(low), paint);
        drawTicks(canvas, width, bottom);
        canvas.save();
        canvas.clipRect(padLeft, 0, width, getHeight());
        drawLines(canvas, history, 150);
        drawLines(canvas, main, 255);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < scans.size(); i++) {
            paint.setColor(p.ink);
            canvas.drawCircle(x(scans.time(i)), y(scans.mgdl(i)), 2.5f * density, paint);
        }
        drawMarks(canvas, width, bottom);
        canvas.restore();
        drawNow(canvas);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(p.muted);
        canvas.drawText(GlucoseText.format(high, mmol), 4 * density, y(high) - 5 * density, text);
        canvas.drawText(GlucoseText.format(low, mmol), 4 * density, y(low) + 14 * density, text);
        drawTouched(canvas, width, bottom);
    }

    private void drawTicks(Canvas canvas, float width, float bottom) {
        paint.setColor(p.line);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        text.setColor(p.muted);
        text.setTextAlign(Paint.Align.CENTER);
        float free = 0;
        for (long tick : TimeAxis.ticks(start, end, TimeZone.getDefault())) {
            float x = x(tick);
            if (x < padLeft) continue;
            canvas.drawLine(x, padTop, x, bottom, paint);
            String label = clock.time(tick);
            float half = text.measureText(label) / 2;
            if (x - half < free || x + half > width) continue;
            canvas.drawText(label, x, getHeight() - 6 * density, text);
            free = x + half + 6 * density;
        }
    }

    private void drawLines(Canvas canvas, Readings readings, int alpha) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3 * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        long margin = Readings.MAX_GAP;
        for (Readings.Line line : readings.lines(start - margin, end + margin, low, high)) {
            paint.setColor(p.zone(line.zone));
            paint.setAlpha(alpha);
            path.rewind();
            path.moveTo(x(line.time[0]), y(line.mgdl[0]));
            for (int i = 1; i < line.time.length; i++) path.lineTo(x(line.time[i]), y(line.mgdl[i]));
            if (line.time.length == 1) path.lineTo(x(line.time[0]) + 0.1f, y(line.mgdl[0]));
            canvas.drawPath(path, paint);
        }
        paint.setAlpha(255);
    }

    private void drawMarks(Canvas canvas, float width, float bottom) {
        boolean dots = end - start > 7.5 * 3600;
        paint.setStyle(Paint.Style.FILL);
        text.setTextSize(11 * sp);
        text.setTextAlign(Paint.Align.CENTER);
        float height = 17 * sp;
        List<RectF> used = new ArrayList<>();
        for (Mark mark : marks) {
            if (mark.time < start || mark.time > end) continue;
            int level = mark.kind == EntryKind.CARBS ? 1 : mark.kind == EntryKind.INSULIN ? 0 : 2;
            float x = x(mark.time), y = bottom - 6 * density - height * (0.5f + level * 1.35f);
            if (mark.text == null) {
                paint.setColor(p.markInk);
                canvas.drawCircle(x, bottom - 4 * density, 2 * density, paint);
                continue;
            }
            if (dots) {
                paint.setColor(p.markInk);
                canvas.drawCircle(x, y, 4 * density, paint);
                continue;
            }
            float half = text.measureText(mark.text) / 2 + 6 * density;
            x = Math.max(padLeft + half, Math.min(width - half, x));
            box.set(x - half, y - height / 2, x + half, y + height / 2);
            for (int i = 0; i < used.size(); i++) {
                if (!RectF.intersects(used.get(i), box)) continue;
                box.offset(0, -height * 1.1f);
                i = -1;
                if (box.top < padTop) break;
            }
            used.add(new RectF(box));
            paint.setColor(p.mark);
            canvas.drawRoundRect(box, height / 2, height / 2, paint);
            text.setColor(p.markInk);
            canvas.drawText(mark.text, x, box.centerY() + 4 * sp, text);
        }
        text.setTextSize(12 * sp);
    }

    private void drawNow(Canvas canvas) {
        if (!live || main.size() == 0) return;
        int last = main.size() - 1;
        if (main.time(last) < start || main.time(last) > end) return;
        dot(canvas, x(main.time(last)), y(main.mgdl(last)), p.zone(Zone.of(main.mgdl(last), low, high)));
    }

    private void dot(Canvas canvas, float x, float y, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.surface);
        canvas.drawCircle(x, y, 8 * density, paint);
        paint.setColor(color);
        canvas.drawCircle(x, y, 5 * density, paint);
    }

    private void drawTouched(Canvas canvas, float width, float bottom) {
        if (Double.isNaN(touched)) return;
        long reach = Math.max(600, (long) (24 * density * secondsPerPixel()));
        Readings from = main.size() > 0 ? main : history.size() > 0 ? history : scans;
        int i = from.nearest((long) touched, reach);
        if (i < 0 || from.time(i) < start || from.time(i) > end) return;
        float x = x(from.time(i));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor(p.muted);
        canvas.drawLine(x, padTop, x, bottom, paint);
        dot(canvas, x, y(from.mgdl(i)), p.zone(Zone.of(from.mgdl(i), low, high)));
        String label = GlucoseText.format(from.mgdl(i), mmol) + "  " + clock.time(from.time(i));
        text.setTextSize(13 * sp);
        text.setTextAlign(Paint.Align.CENTER);
        float half = text.measureText(label) / 2 + 10 * density, height = 24 * sp;
        float center = Math.max(half, Math.min(width - half, x));
        float y = mover == null ? 0 : padTop;
        box.set(center - half, y, center + half, y + height);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.ink);
        canvas.drawRoundRect(box, height / 2, height / 2, paint);
        text.setColor(p.bg);
        canvas.drawText(label, center, box.centerY() + 4.5f * sp, text);
        text.setTextSize(12 * sp);
    }
}
