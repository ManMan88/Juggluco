package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.TimeZone;

public class TimeAxisTest {
    static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    static final long NOON = 1_766_577_600L; // 2025-12-24 12:00 UTC

    @Test public void stepFollowsTheRange() {
        assertEquals(30, TimeAxis.stepMinutes(3 * 3600));
        assertEquals(60, TimeAxis.stepMinutes(6 * 3600));
        assertEquals(180, TimeAxis.stepMinutes(12 * 3600));
        assertEquals(360, TimeAxis.stepMinutes(24 * 3600));
        assertEquals(1440, TimeAxis.stepMinutes(72 * 3600));
    }

    @Test public void ticksAreRoundLocalHours() {
        long[] ticks = TimeAxis.ticks(NOON - 6 * 3600 + 120, NOON + 600, UTC);
        assertEquals(6, ticks.length);
        assertEquals(NOON - 5 * 3600, ticks[0]);
        assertEquals(NOON, ticks[5]);
    }

    @Test public void ticksFollowAZoneWithHalfHours() {
        TimeZone india = TimeZone.getTimeZone("Asia/Kolkata");
        long[] ticks = TimeAxis.ticks(NOON - 24 * 3600, NOON, india);
        for (long t : ticks) assertEquals(0, (t + 19800) % (6 * 3600));
    }

    @Test public void daysStartAtLocalMidnightAlsoWhenTheClockChanges() {
        TimeZone nl = TimeZone.getTimeZone("Europe/Amsterdam");
        long march30 = 1_774_738_800L + 0; // 2026-03-29 00:00 CET
        assertEquals(march30, TimeAxis.dayStart(march30 + 12 * 3600, 0, nl));
        assertEquals(march30 + 23 * 3600, TimeAxis.dayStart(march30 + 3600, 1, nl));
        assertEquals(march30 - 24 * 3600, TimeAxis.dayStart(march30 + 3600, -1, nl));
    }

    @Test public void countsDaysBetweenMoments() {
        assertEquals(0, TimeAxis.daysBetween(NOON, NOON + 3600, UTC));
        assertEquals(1, TimeAxis.daysBetween(NOON, NOON + 13 * 3600, UTC));
        assertEquals(-7, TimeAxis.daysBetween(NOON, NOON - 7 * 86400L, UTC));
    }
}
