package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HomeStateTest {
    static final long NOW = 1_766_580_000L, DAY = 86400;

    static SensorState sensor(boolean used, long start, long end, long last) {
        return SensorState.decode(new long[]{used ? 1 : 0, 3, start, end, last, 60, 4});
    }

    @Test public void noSensorEver() {
        assertEquals(HomeState.NO_SENSOR, HomeState.of(SensorState.decode(new long[0]), 0, NOW));
        assertEquals(HomeState.NO_SENSOR, HomeState.of(SensorState.decode(null), 0, NOW));
    }

    @Test public void finishedSensorIsNoSensor() {
        assertEquals(HomeState.NO_SENSOR, HomeState.of(sensor(false, NOW - 15 * DAY, NOW - DAY, NOW - DAY), NOW - DAY, NOW));
    }

    @Test public void freshReadingIsLive() {
        assertEquals(HomeState.LIVE, HomeState.of(sensor(true, NOW - 5 * DAY, NOW + 9 * DAY, NOW - 60), NOW - 60, NOW));
    }

    @Test public void readingGoesStaleAfterElevenMinutes() {
        SensorState s = sensor(true, NOW - 5 * DAY, NOW + 9 * DAY, NOW - 1);
        assertEquals(HomeState.LIVE, HomeState.of(s, NOW - 659, NOW));
        assertEquals(HomeState.LOST, HomeState.of(s, NOW - 661, NOW));
    }

    @Test public void newSensorWarmsUp() {
        SensorState s = sensor(true, NOW - 600, NOW + 14 * DAY, 0);
        assertEquals(HomeState.WARMING_UP, HomeState.of(s, 0, NOW));
        assertEquals(50, s.warmupLeft(NOW));
    }

    @Test public void oldReadingFromThePreviousSensorDoesNotHideTheWarmUp() {
        SensorState s = sensor(true, NOW - 1200, NOW + 14 * DAY, 0);
        assertEquals(HomeState.WARMING_UP, HomeState.of(s, NOW - 1500, NOW));
    }

    @Test public void warmUpEndsWithTheFirstReading() {
        SensorState s = sensor(true, NOW - 3000, NOW + 14 * DAY, NOW - 30);
        assertEquals(HomeState.LIVE, HomeState.of(s, NOW - 30, NOW));
    }

    @Test public void silentAfterWarmUpIsLost() {
        assertEquals(HomeState.LOST, HomeState.of(sensor(true, NOW - 7200, NOW + 14 * DAY, 0), 0, NOW));
    }

    @Test public void mirroredValueWithoutOwnSensorIsLive() {
        assertEquals(HomeState.LIVE, HomeState.of(SensorState.decode(null), NOW - 60, NOW));
    }

    @Test public void daysLeftCountsWholeDays() {
        assertEquals(9, sensor(true, NOW, NOW + 9 * DAY + 3600, NOW).daysLeft(NOW));
        assertEquals(0, sensor(true, NOW, NOW + 3600, NOW).daysLeft(NOW));
        assertTrue(sensor(true, NOW - 15 * DAY, NOW - 10, NOW).expired(NOW));
        assertFalse(sensor(true, NOW, NOW + 10, NOW).expired(NOW));
    }

    @Test public void countsTheDaysInUse() {
        SensorState s = sensor(true, NOW - 5 * DAY - 60, NOW + 9 * DAY + 660, NOW);
        assertEquals(14, s.daysTotal());
        assertEquals(6, s.dayOfUse(NOW));
        assertEquals(5 / 14f, s.partUsed(NOW), 0.01f);
        assertEquals(1, s.dayOfUse(NOW - 5 * DAY));
        assertEquals(14, s.dayOfUse(NOW + 20 * DAY));
        assertEquals(1f, s.partUsed(NOW + 20 * DAY), 0f);
        assertEquals(0f, SensorState.decode(null).partUsed(NOW), 0f);
    }

    @Test public void namesEverySensorFamily() {
        assertEquals("Libre 3", SensorState.name(3));
        assertEquals("Libre 2", SensorState.name(2));
        assertEquals("Dexcom G7", SensorState.name(0x40));
        assertEquals("Sibionics", SensorState.name(0x10));
        assertEquals("Sibionics GS3", SensorState.name(0x15));
        assertEquals("Accu-Chek SmartGuide", SensorState.name(0x20));
        assertEquals("CareSens Air", SensorState.name(0x30));
        assertEquals("Aidex X", SensorState.name(0x50));
    }
}
