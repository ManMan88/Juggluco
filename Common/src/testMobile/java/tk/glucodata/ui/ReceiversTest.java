package tk.glucodata.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ReceiversTest {
    static final String AAPS = "info.nightscout.androidaps", XDRIP = "com.eveningoutpost.dexdrip", OTHER = "com.example.watch";
    static final List<String> LISTENING = Arrays.asList(OTHER, AAPS, XDRIP);

    @Test public void recognisesAapsAndItsVariants() {
        assertTrue(Receivers.isAaps(AAPS));
        assertTrue(Receivers.isAaps("info.nightscout.androidaps.dev"));
        assertTrue(Receivers.isAaps("info.nightscout.aapsclient"));
        assertFalse(Receivers.isAaps(XDRIP));
        assertFalse(Receivers.isAaps(null));
        assertTrue(Receivers.isXdrip(XDRIP));
    }

    @Test public void turningAapsOnKeepsTheOtherApps() {
        assertArrayEquals(new String[]{OTHER, AAPS}, Receivers.with(new String[]{OTHER}, LISTENING, Receivers::isAaps));
        assertArrayEquals(new String[]{AAPS}, Receivers.with(null, LISTENING, Receivers::isAaps));
    }

    @Test public void turningItOnTwiceChangesNothing() {
        assertArrayEquals(new String[]{AAPS, OTHER}, Receivers.with(new String[]{AAPS, OTHER}, LISTENING, Receivers::isAaps));
    }

    @Test public void turningItOffKeepsTheOtherApps() {
        assertArrayEquals(new String[]{OTHER}, Receivers.without(new String[]{OTHER, AAPS}, Receivers::isAaps));
        assertArrayEquals(new String[0], Receivers.without(new String[]{AAPS}, Receivers::isAaps));
    }

    @Test public void cannotTurnOnAnAppThatDoesNotListen() {
        assertNull(Receivers.with(new String[]{OTHER}, Collections.singletonList(OTHER), Receivers::isAaps));
    }

    @Test public void neverDropsAnAppToMakeRoom() {
        String[] ten = new String[10];
        Arrays.setAll(ten, i -> "app" + i);
        assertNull(Receivers.with(ten, LISTENING, Receivers::isAaps));
    }
}
