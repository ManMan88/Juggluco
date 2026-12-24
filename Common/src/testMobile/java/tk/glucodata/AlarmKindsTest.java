package tk.glucodata;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class AlarmKindsTest {
    private static boolean silences(int snoozed, int other) {
        return Arrays.stream(AlarmKinds.silencedWith(snoozed)).anyMatch(k -> k == other);
    }

    @Test public void snoozingLowNeverSilencesVeryLow() {
        assertTrue(silences(AlarmKinds.LOW, AlarmKinds.LOW));
        assertTrue(silences(AlarmKinds.LOW, AlarmKinds.PRE_LOW));
        assertFalse(silences(AlarmKinds.LOW, AlarmKinds.VERY_LOW));
        assertFalse(silences(AlarmKinds.PRE_LOW, AlarmKinds.LOW));
    }

    @Test public void snoozingHighNeverSilencesVeryHigh() {
        assertFalse(silences(AlarmKinds.HIGH, AlarmKinds.VERY_HIGH));
        assertTrue(silences(AlarmKinds.VERY_HIGH, AlarmKinds.HIGH));
    }

    @Test public void oneSideNeverSilencesTheOther() {
        int[] low = {AlarmKinds.LOW, AlarmKinds.VERY_LOW, AlarmKinds.PRE_LOW};
        int[] high = {AlarmKinds.HIGH, AlarmKinds.VERY_HIGH, AlarmKinds.PRE_HIGH};
        for (int l : low) for (int h : high) {
            assertFalse(silences(l, h));
            assertFalse(silences(h, l));
        }
    }

    @Test public void otherAlarmsCannotBeSnoozed() {
        for (int kind : new int[]{-1, AlarmKinds.AVAILABLE, AlarmKinds.REMINDER, AlarmKinds.LOSS})
            assertArrayEquals(new int[0], AlarmKinds.silencedWith(kind));
    }
}
