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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** An immutable list of glucose readings in order of time, in seconds and mg/dL. */
public final class Readings {
    /** A longer silence than this is not bridged by a line. */
    public static final int MAX_GAP = 20 * 60;
    public static final Readings EMPTY = new Readings(new long[0]);

    private final long[] packed;

    private Readings(long[] packed) {
        this.packed = packed;
    }

    /** Each element is time shl 32 | sensor shl 16 | mg/L. */
    public static Readings decode(long[] raw) {
        if (raw == null || raw.length == 0) return EMPTY;
        long[] sorted = raw.clone();
        Arrays.sort(sorted);
        if (sorted[0] < 0) {
            int negative = 0;
            while (negative < sorted.length && sorted[negative] < 0) negative++;
            Collections.rotate(asList(sorted), sorted.length - negative);
        }
        return new Readings(sorted);
    }

    private static List<Long> asList(final long[] values) {
        return new java.util.AbstractList<Long>() {
            @Override public Long get(int i) { return values[i]; }
            @Override public Long set(int i, Long v) { long old = values[i]; values[i] = v; return old; }
            @Override public int size() { return values.length; }
        };
    }

    public int size() {
        return packed.length;
    }

    public long time(int i) {
        return packed[i] >>> 32;
    }

    public int sensor(int i) {
        return (int) (packed[i] >>> 16) & 0xFFFF;
    }

    public float mgdl(int i) {
        return (packed[i] & 0xFFFF) / 10f;
    }

    /** Index of the first reading at or after a moment. */
    private int from(long sec) {
        int low = 0, high = packed.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (time(mid) < sec) low = mid + 1;
            else high = mid;
        }
        return low;
    }

    public int nearest(long sec, long reach) {
        int after = from(sec), best = -1;
        long distance = reach + 1;
        for (int i = Math.max(0, after - 1); i <= after && i < packed.length; i++) {
            long d = Math.abs(time(i) - sec);
            if (d < distance) {
                distance = d;
                best = i;
            }
        }
        return best;
    }

    /** The readings that have none of another list near them. */
    public Readings outside(Readings other, int reach) {
        long[] kept = new long[packed.length];
        int count = 0;
        for (int i = 0; i < packed.length; i++) if (other.nearest(time(i), reach) < 0) kept[count++] = packed[i];
        return new Readings(Arrays.copyOf(kept, count));
    }

    /** Change of the last reading compared with the same sensor some seconds earlier, or NaN. */
    public float change(int seconds) {
        if (packed.length < 2) return Float.NaN;
        int last = packed.length - 1;
        long wanted = time(last) - seconds;
        int best = -1;
        long distance = seconds / 2 + 1;
        for (int i = last - 1; i >= 0 && time(i) >= wanted - distance; i--) {
            long d = Math.abs(time(i) - wanted);
            if (sensor(i) == sensor(last) && d < distance) {
                distance = d;
                best = i;
            }
        }
        return best < 0 ? Float.NaN : mgdl(last) - mgdl(best);
    }

    public static final class Point {
        public final long time;
        public final float mgdl;

        Point(long time, float mgdl) {
            this.time = time;
            this.mgdl = mgdl;
        }
    }

    /** A connected piece of the graph within one zone. */
    public static final class Line {
        public final Zone zone;
        public final double[] time;
        public final float[] mgdl;

        private Line(Zone zone, List<double[]> points) {
            this.zone = zone;
            time = new double[points.size()];
            mgdl = new float[points.size()];
            for (int i = 0; i < time.length; i++) {
                time[i] = points.get(i)[0];
                mgdl[i] = (float) points.get(i)[1];
            }
        }
    }

    public List<Line> lines(long start, long end, float low, float high) {
        Map<Integer, List<double[]>> bySensor = new LinkedHashMap<>();
        for (int i = from(start); i < packed.length && time(i) <= end; i++) {
            List<double[]> points = bySensor.get(sensor(i));
            if (points == null) bySensor.put(sensor(i), points = new ArrayList<>());
            points.add(new double[]{time(i), mgdl(i)});
        }
        List<Line> lines = new ArrayList<>();
        for (List<double[]> points : bySensor.values()) addLines(lines, points, low, high);
        return lines;
    }

    private static void addLines(List<Line> lines, List<double[]> points, float low, float high) {
        List<double[]> piece = new ArrayList<>();
        Zone zone = null;
        double[] previous = null;
        for (double[] point : points) {
            Zone next = Zone.of((float) point[1], low, high);
            if (previous == null || point[0] - previous[0] > MAX_GAP) {
                if (!piece.isEmpty()) lines.add(new Line(zone, piece));
                piece = new ArrayList<>();
                zone = next;
            }
            while (zone != next) {
                boolean up = next.compareTo(zone) > 0;
                double limit = zone == Zone.LOW || (zone == Zone.IN && !up) ? low : high;
                double part = (limit - previous[1]) / (point[1] - previous[1]);
                double[] crossing = {previous[0] + part * (point[0] - previous[0]), limit};
                piece.add(crossing);
                lines.add(new Line(zone, piece));
                piece = new ArrayList<>();
                piece.add(crossing);
                zone = Zone.values()[zone.ordinal() + (up ? 1 : -1)];
            }
            piece.add(point);
            previous = point;
        }
        if (!piece.isEmpty()) lines.add(new Line(zone, piece));
    }

    public static final class Summary {
        public static final int VERY_LOW = 0, LOW = 1, IN = 2, HIGH = 3, VERY_HIGH = 4;
        public static final int VERY_LOW_BELOW = 54, VERY_HIGH_ABOVE = 250;
        public int count;
        public float mean = Float.NaN, gmi = Float.NaN, cv = Float.NaN;
        public final float[] percent = new float[5];
    }

    /** Adds readings up to a summary. */
    private static final class Adder {
        final Summary s = new Summary();
        final int[] counts = new int[5];
        double sum = 0, squares = 0;

        void add(float v, float low, float high) {
            sum += v;
            squares += (double) v * v;
            s.count++;
            Zone zone = Zone.of(v, low, high);
            counts[zone == Zone.IN ? Summary.IN
                    : zone == Zone.LOW ? (v < Summary.VERY_LOW_BELOW ? Summary.VERY_LOW : Summary.LOW)
                    : v > Summary.VERY_HIGH_ABOVE ? Summary.VERY_HIGH : Summary.HIGH]++;
        }

        Summary done() {
            if (s.count == 0) return s;
            double mean = sum / s.count;
            s.mean = (float) mean;
            s.gmi = (float) (3.31 + 0.02392 * mean);
            if (s.count > 1)
                s.cv = (float) (100 * Math.sqrt(Math.max(0, (squares - s.count * mean * mean) / (s.count - 1))) / mean);
            for (int i = 0; i < 5; i++) s.percent[i] = 100f * counts[i] / s.count;
            return s;
        }
    }

    public Summary summary(long start, long end, float low, float high) {
        Adder all = new Adder();
        for (int i = from(start); i < packed.length && time(i) <= end; i++) all.add(mgdl(i), low, high);
        return all.done();
    }

    private static int partOfDay(long sec, TimeZone zone, int parts) {
        long local = sec + zone.getOffset(sec * 1000) / 1000;
        return (int) (Math.floorMod(local, 86400L) * parts / 86400);
    }

    /** A summary for each equal part of the day, the first of which starts at midnight. */
    public Summary[] byPartOfDay(long start, long end, float low, float high, TimeZone zone, int parts) {
        Adder[] adders = new Adder[parts];
        for (int p = 0; p < parts; p++) adders[p] = new Adder();
        for (int i = from(start); i < packed.length && time(i) <= end; i++) adders[partOfDay(time(i), zone, parts)].add(mgdl(i), low, high);
        Summary[] result = new Summary[parts];
        for (int p = 0; p < parts; p++) result[p] = adders[p].done();
        return result;
    }

    /** The part with the least time in range, or -1 when no part stands out by five percent. Parts with few readings do not count. */
    public static int weakestPart(Summary[] parts) {
        int worst = -1;
        float least = 101, next = 101;
        int most = 0;
        for (Summary part : parts) most = Math.max(most, part.count);
        for (int p = 0; p < parts.length; p++) {
            if (parts[p].count == 0 || parts[p].count < most / 4) continue;
            float in = parts[p].percent[Summary.IN];
            if (in < least) {
                next = least;
                least = in;
                worst = p;
            } else if (in < next) next = in;
        }
        return next <= 100 && next - least >= 5 ? worst : -1;
    }

    /** For each part of the day the 10th, 25th, 50th, 75th and 90th percentile, or NaN without readings. */
    public float[][] typicalDay(long start, long end, TimeZone zone, int parts) {
        int[] sizes = new int[parts];
        int first = from(start), stop = from(end);
        int[] part = new int[Math.max(0, stop - first)];
        for (int i = first; i < stop; i++) {
            part[i - first] = partOfDay(time(i), zone, parts);
            sizes[part[i - first]]++;
        }
        float[][] values = new float[parts][];
        for (int p = 0; p < parts; p++) values[p] = new float[sizes[p]];
        for (int i = first; i < stop; i++) values[part[i - first]][--sizes[part[i - first]]] = mgdl(i);
        float[] fractions = {0.1f, 0.25f, 0.5f, 0.75f, 0.9f};
        float[][] bands = new float[parts][fractions.length];
        for (int p = 0; p < parts; p++) {
            Arrays.sort(values[p]);
            for (int f = 0; f < fractions.length; f++)
                bands[p][f] = values[p].length == 0 ? Float.NaN : values[p][Math.round(fractions[f] * (values[p].length - 1))];
        }
        return bands;
    }

    /** Time of the last reading before a moment that is outside a limit, or -1. */
    public long findLast(boolean below, float limit, long before) {
        for (int i = from(before) - 1; i >= 0; i--)
            if (below ? mgdl(i) < limit : mgdl(i) > limit) return time(i);
        return -1;
    }

    /** The lowest or highest reading of each day that passed the limit, latest day first. */
    public List<Point> extremes(boolean below, float limit, TimeZone zone, int max) {
        List<Point> days = new ArrayList<>();
        long current = Long.MIN_VALUE;
        for (int i = packed.length - 1; i >= 0; i--) {
            float v = mgdl(i);
            if (below ? v >= limit : v <= limit) continue;
            long day = Math.floorDiv(time(i) + zone.getOffset(time(i) * 1000) / 1000, 86400L);
            if (day != current) {
                if (days.size() == max) break;
                days.add(new Point(time(i), v));
                current = day;
            } else {
                Point worst = days.get(days.size() - 1);
                if (below ? v < worst.mgdl : v > worst.mgdl) days.set(days.size() - 1, new Point(time(i), v));
            }
        }
        return days;
    }
}
