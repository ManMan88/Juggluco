package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.TimeZone;

public class ReadingsTest {
    static final long T0 = 1_766_534_400L; // 2025-12-24 00:00 UTC
    static final TimeZone UTC = TimeZone.getTimeZone("UTC");

    static long pack(long sec, int sensor, float mgdl) {
        return sec << 32 | (long) sensor << 16 | Math.round(mgdl * 10);
    }

    static Readings every(int stepsec, float... values) {
        long[] raw = new long[values.length];
        for (int i = 0; i < values.length; i++) raw[i] = pack(T0 + (long) i * stepsec, 1, values[i]);
        return Readings.decode(raw);
    }

    @Test public void decodesAndSortsByTime() {
        Readings r = Readings.decode(new long[]{pack(T0 + 60, 3, 121), pack(T0, 2, 99.5f)});
        assertEquals(2, r.size());
        assertEquals(T0, r.time(0));
        assertEquals(99.5f, r.mgdl(0), 0.01f);
        assertEquals(2, r.sensor(0));
        assertEquals(121f, r.mgdl(1), 0.01f);
    }

    @Test public void keepsTimesAfter2038Positive() {
        Readings r = Readings.decode(new long[]{pack(0x90000000L, 1, 100)});
        assertEquals(0x90000000L, r.time(0));
    }

    @Test public void copesWithNoData() {
        for (Readings r : new Readings[]{Readings.decode(null), Readings.decode(new long[0])}) {
            assertEquals(0, r.size());
            assertTrue(r.lines(T0, T0 + 100, 70, 180).isEmpty());
            assertEquals(-1, r.nearest(T0, 1000));
            assertTrue(Float.isNaN(r.change(300)));
            assertEquals(0, r.summary(T0, T0 + 100, 70, 180).count);
        }
    }

    @Test public void changeComparesWithFiveMinutesAgo() {
        assertEquals(-12f, every(60, 80, 78, 75, 73, 71, 68).change(300), 0.01f);
        assertEquals(6f, every(300, 100, 104, 110).change(300), 0.01f);
    }

    @Test public void changeIsUnknownAfterAGapOrANewSensor() {
        assertTrue(Float.isNaN(every(3600, 100, 140).change(300)));
        Readings r = Readings.decode(new long[]{pack(T0, 1, 100), pack(T0 + 300, 2, 140)});
        assertTrue(Float.isNaN(r.change(300)));
    }

    @Test public void lineChangesColourAtTheTargetLimit() {
        List<Readings.Line> lines = every(300, 160, 200).lines(T0, T0 + 300, 70, 180);
        assertEquals(2, lines.size());
        assertEquals(Zone.IN, lines.get(0).zone);
        assertEquals(Zone.HIGH, lines.get(1).zone);
        assertEquals(T0 + 150, lines.get(0).time[1], 0.01);
        assertEquals(180f, lines.get(0).mgdl[1], 0.01f);
        assertEquals(180f, lines.get(1).mgdl[0], 0.01f);
    }

    @Test public void lineCrossingBothLimitsHasThreeParts() {
        List<Readings.Line> lines = every(300, 60, 190).lines(T0, T0 + 300, 70, 180);
        assertEquals(3, lines.size());
        assertEquals(Zone.LOW, lines.get(0).zone);
        assertEquals(Zone.IN, lines.get(1).zone);
        assertEquals(Zone.HIGH, lines.get(2).zone);
    }

    @Test public void lineBreaksOnGapsAndBetweenSensors() {
        assertEquals(1, every(300, 100, 101, 102).lines(T0, T0 + 900, 70, 180).size());
        assertEquals(2, every(3600, 100, 101).lines(T0, T0 + 3600, 70, 180).size());
        Readings two = Readings.decode(new long[]{pack(T0, 1, 100), pack(T0 + 60, 2, 101),
                pack(T0 + 120, 1, 102), pack(T0 + 180, 2, 103)});
        List<Readings.Line> lines = two.lines(T0, T0 + 200, 70, 180);
        assertEquals(2, lines.size());
        assertEquals(2, lines.get(0).time.length);
    }

    @Test public void summaryMatchesTheOfficialFormulas() {
        Readings r = every(300, 50, 60, 100, 180, 200, 260, 120, 120, 120, 120);
        Readings.Summary s = r.summary(T0, T0 + 86400, 70, 180);
        assertEquals(10, s.count);
        assertEquals(133f, s.mean, 0.01f);
        assertEquals(3.31 + 0.02392 * 133, s.gmi, 0.001);
        assertEquals(10, s.percent[Readings.Summary.VERY_LOW], 0.01);
        assertEquals(10, s.percent[Readings.Summary.LOW], 0.01);
        assertEquals(60, s.percent[Readings.Summary.IN], 0.01);
        assertEquals(10, s.percent[Readings.Summary.HIGH], 0.01);
        assertEquals(10, s.percent[Readings.Summary.VERY_HIGH], 0.01);
        assertTrue(s.cv > 40 && s.cv < 60);
    }

    @Test public void veryLowIsPartOfLowWhenTheTargetStartsBelow54() {
        Readings.Summary s = every(300, 45, 52, 100, 100).summary(T0, T0 + 86400, 50, 180);
        assertEquals(25, s.percent[Readings.Summary.VERY_LOW], 0.01);
        assertEquals(0, s.percent[Readings.Summary.LOW], 0.01);
        assertEquals(75, s.percent[Readings.Summary.IN], 0.01);
    }

    @Test public void highTargetAbove250LeavesNoHighBand() {
        Readings.Summary s = every(300, 260, 320).summary(T0, T0 + 86400, 70, 300);
        assertEquals(50, s.percent[Readings.Summary.IN], 0.01);
        assertEquals(0, s.percent[Readings.Summary.HIGH], 0.01);
        assertEquals(50, s.percent[Readings.Summary.VERY_HIGH], 0.01);
    }

    @Test public void findsTheLastLowBeforeAMoment() {
        Readings r = every(300, 60, 100, 65, 100, 100);
        assertEquals(T0 + 600, r.findLast(true, 70, T0 + 5000));
        assertEquals(T0, r.findLast(true, 70, T0 + 600));
        assertEquals(-1, r.findLast(false, 180, T0 + 5000));
    }

    @Test public void listsTheWorstReadingOfEachDay() {
        long d = 86400;
        Readings r = Readings.decode(new long[]{pack(T0 + 100, 1, 65), pack(T0 + 200, 1, 55), pack(T0 + d + 50, 1, 100),
                pack(T0 + 2 * d + 9, 1, 69)});
        List<Readings.Point> days = r.extremes(true, 70, UTC, 10);
        assertEquals(2, days.size());
        assertEquals(T0 + 2 * d + 9, days.get(0).time);
        assertEquals(55f, days.get(1).mgdl, 0.01f);
        assertEquals(1, r.extremes(true, 70, UTC, 1).size());
    }

    @Test public void typicalDayUsesLocalTimeOfDay() {
        long[] raw = new long[3];
        for (int day = 0; day < 3; day++) raw[day] = pack(T0 + day * 86400L + 6 * 3600, 1, 100 + day * 10);
        float[][] bands = Readings.decode(raw).typicalDay(T0, T0 + 3 * 86400L, UTC, 48);
        assertEquals(110f, bands[12][2], 0.01f);
        assertTrue(Float.isNaN(bands[11][2]));
        assertTrue(bands[12][0] <= bands[12][1] && bands[12][1] <= bands[12][2]);
        assertTrue(bands[12][2] <= bands[12][3] && bands[12][3] <= bands[12][4]);
    }

    @Test public void leavesOutWhatAnotherListAlreadyCovers() {
        Readings stream = every(60, 100, 101, 102), history = Readings.decode(new long[]{pack(T0 - 3600, 1, 90), pack(T0 + 60, 1, 99),
                pack(T0 + 700, 1, 98), pack(T0 + 1800, 1, 97)});
        Readings left = history.outside(stream, 600);
        assertEquals(2, left.size());
        assertEquals(T0 - 3600, left.time(0));
        assertEquals(T0 + 1800, left.time(1));
        assertEquals(4, history.outside(Readings.EMPTY, 600).size());
    }

    @Test public void splitsTimeInRangeByPartOfTheDay() {
        long h = 3600;
        Readings r = Readings.decode(new long[]{pack(T0 + 2 * h, 1, 60), pack(T0 + 3 * h, 1, 100), pack(T0 + 86400 + h, 1, 100), pack(T0 + 86400 + 2 * h, 1, 100),
                pack(T0 + 6 * h, 1, 100), pack(T0 + 18 * h, 1, 200), pack(T0 + 24 * h - 1, 1, 100)});
        Readings.Summary[] parts = r.byPartOfDay(T0, T0 + 3 * 86400, 70, 180, UTC, 4);
        assertEquals(75, parts[0].percent[Readings.Summary.IN], 0.01);
        assertEquals(25, parts[0].percent[Readings.Summary.LOW], 0.01);
        assertEquals(100, parts[1].percent[Readings.Summary.IN], 0.01);
        assertEquals(0, parts[2].count);
        assertEquals(50, parts[3].percent[Readings.Summary.HIGH], 0.01);
        assertEquals(0, Readings.weakestPart(new Readings.Summary[]{parts[0], parts[1], parts[2]}));
        assertEquals(-1, Readings.weakestPart(new Readings.Summary[]{parts[1], parts[1], parts[2]}));
        Readings.Summary few = new Readings.Summary(), many = new Readings.Summary(), bad = new Readings.Summary();
        few.count = 10;
        many.count = bad.count = 400;
        many.percent[Readings.Summary.IN] = 80;
        bad.percent[Readings.Summary.IN] = 60;
        assertEquals("few readings say little", 2, Readings.weakestPart(new Readings.Summary[]{few, many, bad}));
    }

    @Test public void nearestStaysWithinReach() {
        Readings r = every(300, 100, 110, 120);
        assertEquals(1, r.nearest(T0 + 320, 200));
        assertEquals(-1, r.nearest(T0 + 5000, 200));
        assertFalse(r.nearest(T0 - 100, 200) < 0);
    }
}
