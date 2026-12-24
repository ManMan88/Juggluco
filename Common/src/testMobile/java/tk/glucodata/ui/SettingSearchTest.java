package tk.glucodata.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SettingSearchTest {
    @Test public void emptyQueryMatchesAll() {
        assertTrue(SettingSearch.matches("  ", "Alarms"));
        assertTrue(SettingSearch.matches(null, "Alarms"));
    }

    @Test public void matchesTheStartOfAnyWord() {
        assertTrue(SettingSearch.matches("vib", "Alarms", "vibrate flash volume"));
        assertTrue(SettingSearch.matches("night", "Nightscout"));
        assertFalse(SettingSearch.matches("scout", "Nightscout"));
        assertFalse(SettingSearch.matches("arm", "Alarms"));
    }

    @Test public void ignoresCaseSignsAndExtraSpaces() {
        assertTrue(SettingSearch.matches("XDRIP+", "Send to other apps", "aaps xDrip+"));
        assertTrue(SettingSearch.matches(" mg/dl ", "Glucose unit mg/dL mmol/L"));
        assertTrue(SettingSearch.matches("dark   mode", "Units, ranges, dark mode"));
    }

    @Test public void keepsLettersOfOtherScripts() {
        assertTrue(SettingSearch.matches("вугл", "Вуглеводи"));
        assertFalse(SettingSearch.matches("вугл", "Sensor"));
    }
}
