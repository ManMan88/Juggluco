package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AmountInputTest {
    static String type(String keys) {
        String s = "";
        for (char c : keys.toCharArray()) s = AmountInput.press(s, c);
        return s;
    }

    @Test public void typesAnAmount() {
        assertEquals("4.5", type("4.5"));
        assertEquals("52", type("52"));
        assertEquals("4", type("4.5<<"));
        assertEquals("", type("<"));
    }

    @Test public void allowsOnePointAndNoneAtTheStart() {
        assertEquals("4.5", type("4..5."));
        assertEquals("0.5", type(".5"));
    }

    @Test public void dropsLeadingZeros() {
        assertEquals("5", type("05"));
        assertEquals("0.5", type("0.5"));
        assertEquals("0", type("00"));
    }

    @Test public void stopsAtFiveCharacters() {
        assertEquals("12345", type("1234567"));
    }

    @Test public void onlyPositiveAmountsCanBeSaved() {
        assertFalse(AmountInput.canSave(""));
        assertFalse(AmountInput.canSave("0"));
        assertFalse(AmountInput.canSave("0.0"));
        assertFalse(AmountInput.canSave("x"));
        assertTrue(AmountInput.canSave("0.5"));
        assertTrue(AmountInput.canSave("4."));
        assertEquals(4f, AmountInput.value("4."), 0f);
    }

    @Test public void warnsAboutLargeAmounts() {
        assertFalse(AmountInput.unusual(EntryKind.INSULIN, 30, false));
        assertTrue(AmountInput.unusual(EntryKind.INSULIN, 30.5f, false));
        assertFalse(AmountInput.unusual(EntryKind.CARBS, 200, false));
        assertTrue(AmountInput.unusual(EntryKind.CARBS, 201, false));
        assertFalse(AmountInput.unusual(EntryKind.OTHER, 900, false));
    }

    @Test public void warnsAboutFingersticksInTheWrongUnit() {
        assertTrue(AmountInput.unusual(EntryKind.BLOOD, 6.1f, false));
        assertFalse(AmountInput.unusual(EntryKind.BLOOD, 112, false));
        assertTrue(AmountInput.unusual(EntryKind.BLOOD, 112, true));
        assertFalse(AmountInput.unusual(EntryKind.BLOOD, 6.1f, true));
    }

    @Test public void showsAmountsWithoutUselessZeros() {
        assertEquals("4.5", AmountInput.format(4.5f));
        assertEquals("52", AmountInput.format(52f));
        assertEquals("0.05", AmountInput.format(0.05f));
        assertEquals("1.2", AmountInput.format(1.2000000476f));
    }
}
