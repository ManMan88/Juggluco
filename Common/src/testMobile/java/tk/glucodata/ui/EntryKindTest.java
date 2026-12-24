package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class EntryKindTest {
    static EntryKind of(String label, int index) {
        return EntryKind.of(label, index, 6, 0, 0, false);
    }

    @Test public void readsTheDefaultLabels() {
        String[] names = {"Carbohydra", "Dextro", "Rapid Insul", "Long Insuli", "Bike", "Walk", "Blood"};
        EntryKind[] kinds = {EntryKind.CARBS, EntryKind.CARBS, EntryKind.INSULIN, EntryKind.INSULIN, EntryKind.ACTIVITY,
                EntryKind.ACTIVITY, EntryKind.BLOOD};
        for (int i = 0; i < names.length; i++) assertEquals(names[i], kinds[i], of(names[i], i));
    }

    @Test public void userChoicesWinOverTheName() {
        assertEquals(EntryKind.INSULIN, EntryKind.of("Fiasp", 2, 6, 5, 0, false));
        assertEquals(EntryKind.INSULIN, EntryKind.of("Mix", 2, 6, 0, 1, false));
        assertEquals(EntryKind.INSULIN, EntryKind.of("Mix", 2, 6, 0, 2, false));
        assertEquals(EntryKind.CARBS, EntryKind.of("Mix", 2, 6, 0, 3, false));
        assertEquals(EntryKind.BLOOD, EntryKind.of("Carbs", 6, 6, 0, 3, false));
    }

    @Test public void unknownNamesStayNeutral() {
        assertEquals(EntryKind.OTHER, of("Vitamin", 4));
        assertEquals("", EntryKind.OTHER.unit(false));
        assertEquals("U", EntryKind.INSULIN.unit(false));
        assertEquals("mmol/L", EntryKind.BLOOD.unit(true));
    }
}
