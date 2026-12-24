package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** The messages are written the way AAPS 3.2 to 3.4 writes them. */
public class AapsTest {
    static final long T = 1_766_580_000_000L;
    static final String MEAL = "{\"eventType\":\"Meal Bolus\",\"insulin\":4.5,\"created_at\":\"2025-12-24T12:40:00.000Z\",\"date\":" + T
            + ",\"type\":\"NORMAL\",\"isValid\":true,\"isSMB\":false,\"pumpId\":4102,\"pumpType\":\"DANA_I\",\"pumpSerial\":\"X1\"}";

    @Test public void readsDosesAndCarbs() {
        List<AapsEntry> all = AapsEntry.read("[" + MEAL + ",{\"eventType\":\"Carb Correction\",\"carbs\":10,\"date\":" + (T + 1000)
                + ",\"isValid\":true},{\"eventType\":\"Correction Bolus\",\"insulin\":0.2,\"type\":\"SMB\",\"isSMB\":true,\"date\":" + (T + 2000) + "}]");
        assertEquals(3, all.size());
        assertEquals(4.5f, all.get(0).amount, 0);
        assertEquals(T / 1000, all.get(0).time);
        assertTrue(all.get(0).insulin && !all.get(0).automatic && all.get(0).valid);
        assertFalse(all.get(1).insulin);
        assertEquals(10f, all.get(1).amount, 0);
        assertTrue(all.get(2).automatic);
    }

    @Test public void aChangedEntryKeepsItsKey() {
        AapsEntry before = AapsEntry.read("[" + MEAL + "]").get(0);
        AapsEntry after = AapsEntry.read("[" + MEAL.replace("4.5", "4.4").replace("\"isValid\":true", "\"isValid\":false").replace("" + T, "" + (T + 5000)) + "]").get(0);
        assertEquals(before.key, after.key);
        assertFalse(after.valid);
        assertEquals("it" + T, AapsEntry.read("[{\"insulin\":1,\"date\":" + T + "}]").get(0).key);
    }

    @Test public void leavesOutEverythingElse() {
        assertTrue(AapsEntry.read("[{\"eventType\":\"Temp Basal\",\"rate\":0.8,\"duration\":30,\"date\":" + T + "},{\"insulin\":7,\"type\":\"PRIMING\",\"date\":" + T
                + "},{\"insulin\":3},{\"insulin\":1e9,\"date\":" + T + "},7,null]").isEmpty());
    }

    @Test public void aDoseThatBecomesZeroIsRemoved() {
        AapsEntry before = AapsEntry.read("[" + MEAL + "]").get(0);
        AapsEntry after = AapsEntry.read("[" + MEAL.replace("4.5", "0") + "]").get(0);
        assertEquals(before.key, after.key);
        assertFalse(after.valid);
    }

    private static AapsEntry dose(double amount, long msec, String serial, String pumpId) {
        return AapsEntry.read("[{\"insulin\":" + amount + ",\"date\":" + msec + ",\"pumpSerial\":\"" + serial + "\""
                + (pumpId == null ? "" : ",\"pumpId\":" + pumpId) + "}]").get(0);
    }

    @Test public void aConfirmedDoseReplacesTheUnconfirmedOne() {
        AapsEntry first = dose(4.5, T, "X1", null), second = dose(0.3, T + 200000, "X1", null);
        List<AapsEntry> waiting = java.util.Arrays.asList(first, second);
        assertTrue(first.temporary);
        assertEquals(first, AapsEntry.replacedBy(dose(4.5, T + 40000, "X1", "12"), waiting));
        assertEquals("less was given", first, AapsEntry.replacedBy(dose(2, T + 190000, "X1", "12"), waiting));
        assertEquals(second, AapsEntry.replacedBy(dose(0.3, T + 210000, "X1", "13"), waiting));
        assertNull("more than was asked", AapsEntry.replacedBy(dose(6, T, "X1", "14"), waiting));
        assertNull("too long ago", AapsEntry.replacedBy(dose(0.3, T + 900000, "X1", "15"), waiting));
        assertNull(AapsEntry.replacedBy(first, waiting));
        assertNull("typed in by hand", AapsEntry.replacedBy(AapsEntry.read("[{\"insulin\":1,\"date\":" + T + "}]").get(0), waiting));
    }

    @Test public void survivesNonsense() {
        for (String text : new String[]{null, "", "{", "{}", "[[]]", "[\"x\"]"}) assertTrue(AapsEntry.read(text).isEmpty());
    }

    @Test public void numbersGoStale() {
        AapsBoard board = AapsBoard.of(2.35, 24, T);
        assertTrue(board.fresh(T));
        assertTrue(board.fresh(T + 14 * 60000));
        assertFalse(board.fresh(T + 15 * 60000));
        assertFalse(board.fresh(T - 3600000));
    }

    @Test public void unknownNumbersAreNotShownAsZero() {
        assertNull(AapsBoard.of(Double.NaN, 24, T));
        assertTrue(Double.isNaN(AapsBoard.of(1, -1, T).cob));
        assertEquals(-0.4, AapsBoard.of(-0.4, 0, T).iob, 0);
        assertEquals(0, AapsBoard.of(-0.4, 0, T).cob, 0);
    }
}
