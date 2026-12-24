package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class GlucoseTextTest {
    @Test public void formatsInTheChosenUnit() {
        assertEquals("141", GlucoseText.format(141f, false));
        assertEquals("70", GlucoseText.format(69.6f, false));
        assertEquals("7.8", GlucoseText.format(141f, true));
        assertEquals("10.0", GlucoseText.format(180f, true));
        assertEquals("-", GlucoseText.format(Float.NaN, false));
    }

    @Test public void convertsBothWays() {
        assertEquals(180f, GlucoseText.toMgdl(10f, true), 0.001f);
        assertEquals(112f, GlucoseText.toMgdl(112f, false), 0.001f);
        assertEquals(3.9f, GlucoseText.fromMgdl(70f, true), 0.05f);
    }

    @Test public void targetLimitsBelongToTheTarget() {
        assertEquals(Zone.LOW, Zone.of(69f, 70f, 180f));
        assertEquals(Zone.IN, Zone.of(70f, 70f, 180f));
        assertEquals(Zone.IN, Zone.of(180f, 70f, 180f));
        assertEquals(Zone.HIGH, Zone.of(181f, 70f, 180f));
    }

    @Test public void trendFollowsTheRateNames() {
        assertEquals(Trend.STEADY, Trend.of(0f));
        assertEquals(Trend.STEADY, Trend.of(0.99f));
        assertEquals(Trend.STEADY, Trend.of(-0.99f));
        assertEquals(Trend.RISING, Trend.of(1f));
        assertEquals(Trend.FALLING, Trend.of(-1f));
        assertEquals(Trend.RISING_FAST, Trend.of(2f));
        assertEquals(Trend.FALLING_FAST, Trend.of(-2.5f));
        assertEquals(Trend.UNKNOWN, Trend.of(Float.NaN));
    }

    @Test public void deltaHasASign() {
        assertEquals("+3", GlucoseText.delta(3.2f, false));
        assertEquals("−12", GlucoseText.delta(-12f, false));
        assertEquals("+0", GlucoseText.delta(-0.2f, false));
        assertEquals("−0.7", GlucoseText.delta(-12f, true));
        assertNull(GlucoseText.delta(Float.NaN, false));
    }

    @Test public void stepsStayOnTheGridOfTheUnit() {
        assertEquals(75f, GlucoseText.step(70f, 1, false, 40f, 400f), 0.001f);
        assertEquals(70f, GlucoseText.step(72f, -1, false, 40f, 400f), 0.001f);
        assertEquals(75f, GlucoseText.step(72f, 1, false, 40f, 400f), 0.001f);
        assertEquals(40f, GlucoseText.step(42f, -1, false, 40f, 400f), 0.001f);
        assertEquals(4.0f, GlucoseText.step(3.9f, 1, true, 2.2f, 22f), 0.001f);
        assertEquals(3.8f, GlucoseText.step(3.9f, -1, true, 2.2f, 22f), 0.001f);
        assertEquals(22f, GlucoseText.step(22f, 1, true, 2.2f, 22f), 0.001f);
    }
}
