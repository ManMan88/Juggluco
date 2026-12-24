package tk.glucodata.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ExtraRulesTest {
    static final long NOW = 1_766_580_000L;

    @Test public void fallsFastFromTheChosenLevel() {
        assertTrue(ExtraRules.fallsFast(-2f, 10, NOW, 0));
        assertTrue(ExtraRules.fallsFast(-4f, 10, NOW, 0));
        assertFalse(ExtraRules.fallsFast(-1.9f, 10, NOW, 0));
        assertFalse(ExtraRules.fallsFast(3f, 10, NOW, 0));
        assertTrue(ExtraRules.fallsFast(-3f, 15, NOW, 0));
    }

    @Test public void risesFastIsTheMirrorImage() {
        assertTrue(ExtraRules.risesFast(2f, 10, NOW, 0));
        assertFalse(ExtraRules.risesFast(1.9f, 10, NOW, 0));
        assertFalse(ExtraRules.risesFast(-3f, 10, NOW, 0));
    }

    @Test public void unknownRateNeverRings() {
        assertFalse(ExtraRules.fallsFast(Float.NaN, 10, NOW, 0));
        assertFalse(ExtraRules.risesFast(Float.NaN, 10, NOW, 0));
        assertFalse(ExtraRules.fallsFast(-3f, 0, NOW, 0));
    }

    @Test public void staysQuietForAWhile() {
        assertFalse(ExtraRules.fallsFast(-3f, 10, NOW, NOW + 60));
        assertTrue(ExtraRules.fallsFast(-3f, 10, NOW + 60, NOW + 60));
    }

    private static SensorState sensor(boolean used, long start, long end) {
        return SensorState.decode(new long[]{used ? 1 : 0, 3, start, end, NOW, 60, 4});
    }

    @Test public void sensorEndRingsOnceInTheLastHours() {
        long start = NOW - 13 * 86400;
        assertFalse(ExtraRules.sensorEnds(sensor(true, start, NOW + 25 * 3600), NOW, 24, 0));
        assertTrue(ExtraRules.sensorEnds(sensor(true, start, NOW + 24 * 3600), NOW, 24, 0));
        assertTrue(ExtraRules.sensorEnds(sensor(true, start, NOW + 60), NOW, 24, start - 14 * 86400));
        assertFalse(ExtraRules.sensorEnds(sensor(true, start, NOW + 60), NOW, 24, start));
        assertFalse(ExtraRules.sensorEnds(sensor(true, start, NOW - 1), NOW, 24, 0));
        assertFalse(ExtraRules.sensorEnds(sensor(false, start, NOW + 60), NOW, 24, 0));
        assertFalse(ExtraRules.sensorEnds(SensorState.decode(null), NOW, 24, 0));
    }
}
