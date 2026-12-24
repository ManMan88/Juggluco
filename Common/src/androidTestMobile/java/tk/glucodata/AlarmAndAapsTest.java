package tk.glucodata;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import tk.glucodata.ui.Receivers;

/** Sends readings through the same code as a sensor, and looks at the alarms and at what AAPS would get. */
@RunWith(AndroidJUnit4.class)
public class AlarmAndAapsTest {
    private static final String EXTRA = "com.eveningoutpost.dexdrip.Extras.";
    private final App app = new App();
    private final LinkedBlockingQueue<Bundle> received = new LinkedBlockingQueue<>();
    private final BroadcastReceiver echo = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            received.add(intent.getExtras());
        }
    };
    private static long clock = 0;

    @Before public void start() throws Exception {
        app.device.setOrientationNatural();
        app.launch();
        if (UiLink.readings(UiLink.STREAM, 0, System.currentTimeMillis() / 1000).size() == 0) app.instrumentation.runOnMainSync(TestData::fillAll);
        app.onUi(() -> {
            NewUi.welcomed();
            tk.glucodata.ui.TestDoor.open(MainActivity.thisone, tk.glucodata.ui.PageStack.NOW);
            Natives.setShownintro(true);
            Applic.app.setunit(2);
            UiLink.setAlarm(AlarmKinds.LOW, true, 70);
            UiLink.setAlarm(AlarmKinds.HIGH, true, 250);
            UiLink.setAlarm(AlarmKinds.VERY_LOW, true, 55);
            UiLink.setAlarm(AlarmKinds.LOSS, false, 0);
            for (int kind : new int[]{0, 1, 5}) UiLink.setQuietMinutes(kind, 5);
            return null;
        });
        app.launch();
        app.tap("Now");
        app.context.registerReceiver(echo, new IntentFilter("tk.glucodata.test.ECHO"), Context.RECEIVER_EXPORTED);
    }

    @After public void stop() throws Exception {
        app.onUi(() -> { Notify.stopalarm(); return null; });
        app.context.unregisterReceiver(echo);
    }

    /** A new reading, passed on like SuperGattCallback does. The clock runs a minute ahead for each, so that none is held back. */
    private long send(int mgdl, float rate, int minutesLater) throws Exception {
        clock = Math.max(clock, System.currentTimeMillis() / 1000) + minutesLater * 60L;
        final long at = clock * 1000;
        app.onUi(() -> {
            long start = UiLink.sensor().start;
            long sensor = TestData.sensor(TestData.SENSOR, start);
            long result = TestData.reading(sensor, start, (int) ((clock - start) / 60), mgdl, rate);
            int alarm = (int) (result >> 48 & 0xFF);
            SuperGattCallback.dowithglucose(TestData.SENSOR, mgdl, mgdl, rate, alarm, at, start * 1000, Notify.glucosetimeout, 3);
            return null;
        });
        return at;
    }

    private void waitRinging(int kind) throws Exception {
        app.waitFor("alarm " + kind, () -> UiLink.ringing() == kind);
    }

    private void waitQuiet() throws Exception {
        app.waitFor("the alarm to stop", () -> !Natives.getisalarm());
        assertEquals(-1, UiLink.ringing());
    }

    @Test public void lowAlarmShowsABannerAndStops() throws Exception {
        send(62, -1.5f, 10);
        waitRinging(AlarmKinds.LOW);
        app.see("Low glucose alarm");
        app.screenshot("alarm");
        app.tap("Stop alarm");
        waitQuiet();
        app.gone("Low glucose alarm");
    }

    @Test public void snoozeKeepsLowQuietButNotVeryLow() throws Exception {
        send(62, -1.5f, 30);
        waitRinging(AlarmKinds.LOW);
        app.tap("Snooze 15 min");
        app.gone("Low glucose alarm");
        waitQuiet();
        long base = clock;
        clock = System.currentTimeMillis() / 1000;
        send(61, -0.5f, 10);
        SystemClock.sleep(1200);
        assertFalse("rings although it is snoozed", Natives.getisalarm());
        send(48, -2f, 1);
        waitRinging(AlarmKinds.VERY_LOW);
        app.see("Very low glucose alarm");
        app.tap("Stop alarm");
        clock = base;
    }

    @Test public void snoozedAlarmRingsAgainAfterwards() throws Exception {
        send(62, -1.5f, 60);
        waitRinging(AlarmKinds.LOW);
        app.tap("Snooze 15 min");
        clock = System.currentTimeMillis() / 1000;
        send(60, -0.5f, 17);
        waitRinging(AlarmKinds.LOW);
    }

    @Test public void alarmIsShownOnEveryTabAndOnItsSide() throws Exception {
        app.tap("Statistics");
        send(300, 2.5f, 90);
        waitRinging(AlarmKinds.HIGH);
        app.see("High glucose alarm");
        app.device.setOrientationLeft();
        app.see("Stop alarm");
        app.device.setOrientationNatural();
        app.tap("Stop alarm");
        waitQuiet();
    }

    @Test public void alarmOverAnOlderScreenStillHasItsDialog() throws Exception {
        app.tap("More");
        app.scrollTo("Watch").click();
        app.waitFor("the older screen", () -> MainActivity.onbacknr() > 0);
        send(62, -1.5f, 120);
        waitRinging(AlarmKinds.LOW);
        app.waitFor("the dialog", () -> MainActivity.thisone.shownglucosealert != null);
        app.onUi(() -> { MainActivity.thisone.cancelglucosedialog(); return null; });
        app.device.pressBack();
    }

    private boolean standInInstalled() {
        return UiLink.listening().stream().anyMatch(Receivers::isAaps);
    }

    @Test public void aapsGetsEveryValueUnchanged() throws Exception {
        assumeTrue("the stand-in for AAPS is not installed", standInInstalled());
        app.onUi(() -> { UiLink.sendTo(Receivers::isAaps, false); return null; });
        app.tap("Now");
        app.tap("AAPS");
        app.tapButton("Send glucose to AAPS");
        assertTrue(UiLink.sendsTo(Receivers::isAaps));
        for (int unit : new int[]{2, 1}) {
            app.onUi(() -> { Applic.app.setunit(unit); return null; });
            received.clear();
            long at = send(143, -2.5f, 150);
            Bundle got = received.poll(10, TimeUnit.SECONDS);
            assertNotNull("nothing arrived", got);
            assertEquals(143.0, got.getDouble(EXTRA + "BgEstimate"), 0);
            assertEquals("SingleDown", got.getString(EXTRA + "BgSlopeName"));
            assertEquals(-2.5 / 60000, got.getDouble(EXTRA + "BgSlope"), 1e-9);
            assertEquals(at, got.getLong(EXTRA + "Time"));
            assertEquals("Libre3", got.getString(EXTRA + "SourceInfo"));
        }
        app.onUi(() -> { Applic.app.setunit(2); return null; });
        app.seeStart("Last value sent");
        received.clear();
        app.tap("Send the last value again");
        Bundle again = received.poll(10, TimeUnit.SECONDS);
        assertNotNull("not sent again", again);
        assertEquals(143.0, again.getDouble(EXTRA + "BgEstimate"), 0);
        app.tapButton("Send glucose to AAPS");
        app.see("Stop sending to AAPS?");
        app.tap("Turn off");
        app.waitFor("AAPS to be off", () -> !UiLink.sendsTo(Receivers::isAaps));
        received.clear();
        send(140, 0, 2);
        assertNull(received.poll(2, TimeUnit.SECONDS));
    }
}
