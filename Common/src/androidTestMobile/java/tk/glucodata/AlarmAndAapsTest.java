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
            for (int kind : new int[]{AlarmKinds.FALLING, AlarmKinds.RISING, AlarmKinds.SENSOR_ENDS}) ExtraAlarms.setOn(kind, false);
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

    @Test public void fallingFastRingsOnlyWhenItIsOn() throws Exception {
        send(160, -3f, 170);
        SystemClock.sleep(1000);
        assertFalse("rings although it is off", Natives.getisalarm());
        app.tapButton("Alarms");
        app.scrollTo("Falling fast").click();
        app.tapButton("Alarm on");
        app.see("\u221210 in 5 min");
        app.device.pressBack();
        send(140, -1.8f, 1);
        SystemClock.sleep(1000);
        assertFalse("rings below its level", Natives.getisalarm());
        send(130, -2.2f, 1);
        waitRinging(AlarmKinds.FALLING);
        app.see("Glucose is falling fast");
        app.tap("Stop alarm");
        waitQuiet();
        send(120, -3f, 1);
        SystemClock.sleep(1000);
        assertFalse("rings again within its quiet time", Natives.getisalarm());
        send(118, -3f, 25);
        waitRinging(AlarmKinds.FALLING);
        app.tap("Snooze 15 min");
        waitQuiet();
    }

    @Test public void fallingFastRingsOnUntilTheFallIsOver() throws Exception {
        app.onUi(() -> { ExtraAlarms.setOn(AlarmKinds.FALLING, true); return null; });
        send(180, -3f, 240);
        waitRinging(AlarmKinds.FALLING);
        send(177, -2.5f, 1);
        send(175, -1.8f, 1);
        SystemClock.sleep(1500);
        assertEquals("a reading in range ended the alarm", AlarmKinds.FALLING, UiLink.ringing());
        app.see("Glucose is falling fast");
        send(175, 0f, 1);
        waitQuiet();
    }

    @Test public void aFastFallAfterAHighAlarmRings() throws Exception {
        app.onUi(() -> { ExtraAlarms.setOn(AlarmKinds.FALLING, true); return null; });
        send(300, 0f, 280);
        waitRinging(AlarmKinds.HIGH);
        app.tap("Stop alarm");
        waitQuiet();
        send(240, -3f, 3);
        waitRinging(AlarmKinds.FALLING);
    }

    @Test public void lowAlarmIsNotReplacedByFallingFast() throws Exception {
        app.onUi(() -> { ExtraAlarms.setOn(AlarmKinds.FALLING, true); return null; });
        send(62, -3f, 200);
        waitRinging(AlarmKinds.LOW);
        send(60, -3f, 1);
        SystemClock.sleep(1000);
        assertEquals(AlarmKinds.LOW, UiLink.ringing());
        app.tap("Stop alarm");
        waitQuiet();
        send(59, -3f, 1);
        SystemClock.sleep(1000);
        assertFalse(Natives.getisalarm());
    }

    @Test public void sensorEndRingsOnce() throws Exception {
        app.onUi(() -> {
            NewUi.prefs().edit().remove("warnedSensor").apply();
            ExtraAlarms.setOn(AlarmKinds.SENSOR_ENDS, true);
            return null;
        });
        send(120, 0, 220);
        SystemClock.sleep(1000);
        assertFalse("rings days too early", Natives.getisalarm());
        ExtraAlarms.setLevel(AlarmKinds.SENSOR_ENDS, 24 * 10);
        send(120, 0, 1);
        waitRinging(AlarmKinds.SENSOR_ENDS);
        app.see("Your sensor ends soon");
        app.tap("Stop alarm");
        waitQuiet();
        send(121, 0, 1);
        SystemClock.sleep(1000);
        assertFalse("rings twice for one sensor", Natives.getisalarm());
        android.app.NotificationManager shown = app.context.getSystemService(android.app.NotificationManager.class);
        assertTrue("the notification is gone", java.util.Arrays.stream(shown.getActiveNotifications())
                .anyMatch(one -> "Sensor ends soon".contentEquals(String.valueOf(one.getNotification().extras.getCharSequence("android.title")))));
        ExtraAlarms.setLevel(AlarmKinds.SENSOR_ENDS, 24);
    }

    private void fromAaps(String action, Bundle extras) {
        app.context.sendBroadcast(new Intent("tk.glucodata.test.FORWARD").setPackage("info.nightscout.androidaps").putExtra("action", action).putExtra("extras", extras));
    }

    private static Bundle board(double iob, double cob) {
        Bundle extras = new Bundle();
        extras.putDouble("bolusIob", iob);
        extras.putDouble("basalIob", 0);
        extras.putDouble("iob", iob);
        extras.putDouble("cob", cob);
        return extras;
    }

    private static Bundle treatments(String... all) {
        Bundle extras = new Bundle();
        extras.putString("treatments", "[" + String.join(",", all) + "]");
        return extras;
    }

    @Test public void showsWhatAapsSendsAndKeepsItApart() throws Exception {
        assumeTrue("the stand-in for AAPS is not installed", standInInstalled());
        long now = System.currentTimeMillis();
        String dose = "{\"insulin\":3.7,\"type\":\"NORMAL\",\"isValid\":true,\"isSMB\":false,\"pumpId\":77,\"date\":" + (now - 600000) + "}";
        int before = UiLink.entries(0, now / 1000 + 86400, 10000).size();
        app.onUi(() -> { AapsReceiver.setOn(false); return null; });
        fromAaps(AapsReceiver.STATUS, board(9.99, 99));
        SystemClock.sleep(1500);
        assertNull("received although it is off", AapsReceiver.board());

        app.tap("AAPS");
        app.scrollTo("Show insulin and carbs from AAPS").click();
        app.waitFor("the switch", AapsReceiver::isOn);
        app.tap("Now");
        app.scrollTo("Nothing received yet. Tap to see what to turn on in AAPS.");
        SystemClock.sleep(1500);
        fromAaps(AapsReceiver.STATUS, board(2.35, 24));
        app.scrollTo("2.35 U");
        app.scrollTo("24 g");
        app.screenshot("aaps-board");
        fromAaps(AapsReceiver.TREATMENTS, treatments(dose, "{\"carbs\":41,\"isValid\":true,\"date\":" + (now - 500000) + "}",
                "{\"insulin\":0.15,\"type\":\"SMB\",\"isSMB\":true,\"date\":" + (now - 400000) + "}"));
        app.waitFor("the entries", () -> AapsReceiver.entries(0, now / 1000, true, 10).size() == 3);
        app.scrollTo("3.7 U");
        app.scrollTo("41 g");
        assertEquals("mixed with the entries of the user", before, UiLink.entries(0, now / 1000 + 86400, 10000).size());
        fromAaps(AapsReceiver.TREATMENTS, treatments(dose));
        fromAaps(AapsReceiver.TREATMENTS, treatments(dose.replace("\"isValid\":true", "\"isValid\":false")));
        app.waitFor("the deleted dose to go", () -> AapsReceiver.entries(0, now / 1000, true, 10).size() == 2);
        String pending = "{\"insulin\":2.2,\"type\":\"NORMAL\",\"isValid\":true,\"isSMB\":false,\"pumpSerial\":\"S1\",\"date\":" + (now - 300000) + "}";
        String confirmed = pending.replace("" + (now - 300000), "" + (now - 270000)).replace("}", ",\"pumpId\":78}");
        fromAaps(AapsReceiver.TREATMENTS, treatments(pending));
        app.waitFor("the unconfirmed dose", () -> AapsReceiver.entries(0, now / 1000, true, 10).size() == 3);
        fromAaps(AapsReceiver.TREATMENTS, treatments(confirmed));
        app.waitFor("the confirmed dose", () -> AapsReceiver.entries(0, now / 1000, true, 10).stream().anyMatch(one -> one.key.equals("ipS1/78")));
        assertEquals("one dose is shown twice", 3, AapsReceiver.entries(0, now / 1000, true, 10).size());
        app.tap("History");
        app.scrollTo("Automatic doses");
        app.scrollTo("AAPS, once");
        app.screenshot("aaps-history");
        app.scrollUp();
        fromAaps(AapsReceiver.STATUS, board(1.2, -1));
        app.waitFor("the new numbers", () -> AapsReceiver.board().iob == 1.2);
        app.tap("Now");
        app.scrollTo("1.20 U");
        NewUi.prefs().edit().putBoolean("aaps", false).apply();
        app.onUi(() -> { AapsReceiver.setOn(false); return null; });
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
