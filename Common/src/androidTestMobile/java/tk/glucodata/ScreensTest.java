package tk.glucodata;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import tk.glucodata.ui.PageStack;

/** Walks through the tabs on a phone filled with made-up data. Needs an app without data of its own. */
@RunWith(AndroidJUnit4.class)
public class ScreensTest {
    private static final App app = new App();
    private static final String INSULIN = "Fast Insuli";

    @BeforeClass public static void fill() throws Exception {
        app.launch();
        if (UiLink.readings(UiLink.STREAM, 0, now()).size() == 0) app.instrumentation.runOnMainSync(TestData::fillAll);
        app.onUi(() -> {
            Applic.app.setunit(2);
            Natives.setTargetRange(70, 180);
            Natives.setInvertColors(false);
            NewUi.welcomed();
            tk.glucodata.ui.TestDoor.open(MainActivity.thisone, tk.glucodata.ui.PageStack.NOW);
            Natives.setShownintro(true);
            return null;
        });
    }

    @Before public void start() throws Exception {
        app.device.setOrientationNatural();
        app.onUi(() -> {
            // One reading of this moment, so that the first tab is live however long the tests take.
            long start = UiLink.sensor().start;
            TestData.reading(TestData.sensor(TestData.SENSOR, start), start, (int) ((now() - start) / 60), 120, 0f);
            return null;
        });
        app.launch();
        app.tap("Now");
    }

    @After public void portrait() throws Exception {
        app.onUi(() -> { Notify.stopalarm(); return null; });
        app.device.setOrientationNatural();
    }

    static long now() {
        return System.currentTimeMillis() / 1000;
    }

    @Test public void nowShowsTheLastReading() throws Exception {
        String value = app.onUi(() -> UiLink.lastGlucose().value);
        app.see(value);
        app.see("mg/dL");
        app.seeStart("Libre 3, ");
        app.see("In range");
    }

    @Test public void addUndoEditAndDeleteAnEntry() throws Exception {
        int before = UiLink.entries(0, now() + 60, 10000).size();
        app.tapButton("Add an entry");
        app.tap(INSULIN);
        app.see("Enter an amount");
        for (String key : new String[]{"2", "Decimal point", "5"}) if (key.length() == 1) app.tap(key); else app.tapButton(key);
        app.tap("Save 2.5 U");
        app.see(INSULIN + " 2.5 U saved");
        List<UiLink.Entry> after = UiLink.entries(0, now() + 60, 10000);
        assertEquals(before + 1, after.size());
        assertEquals(2.5f, after.get(0).value, 0f);
        assertEquals(TestData.RAPID, after.get(0).label);
        assertTrue(Math.abs(after.get(0).time - now()) < 60);
        app.tap("Undo");
        app.waitFor("the entry to go", () -> UiLink.entries(0, now() + 60, 10000).size() == before);

        app.tapButton("Add an entry");
        app.tap(INSULIN);
        app.tap("3");
        app.tap("15 min ago");
        app.tap("Save 3 U");
        assertTrue(Math.abs(UiLink.entries(0, now() + 60, 1).get(0).time - now() + 900) < 60);
        SystemClock.sleep(8000);
        app.scrollTo("3 U").click();
        app.see("Edit entry");
        app.tap("4");
        app.tap("Save 4 U");
        app.waitFor("the change", () -> UiLink.entries(0, now() + 60, 1).get(0).value == 4f);
        assertEquals(before + 1, UiLink.entries(0, now() + 60, 10000).size());
        SystemClock.sleep(5000);
        app.scrollTo("4 U").click();
        app.tap("Delete entry");
        app.waitFor("the entry to go", () -> UiLink.entries(0, now() + 60, 10000).size() == before);
    }

    @Test public void warnsAboutALargeDose() throws Exception {
        app.tapButton("Add an entry");
        app.tap(INSULIN);
        app.tap("4");
        assertFalse(app.has("That is an unusual amount. Check it before you save."));
        app.tap("5");
        app.see("That is an unusual amount. Check it before you save.");
        app.device.pressBack();
        app.gone("Enter an amount");
    }

    @Test public void historyWalksThroughTheDays() throws Exception {
        app.tap("History");
        app.see("Today");
        app.tapButton("Day back");
        app.see("Yesterday");
        app.scrollTo("14 U");
        app.scrollUp();
        app.tapButton("Day later");
        app.gone("Yesterday");
        app.tapButton("Find a value");
        app.see("Latest days");
        app.seeStart("Lowest at ");
    }

    @Test public void statisticsAddUpToTheWholeDay() throws Exception {
        app.tap("Statistics");
        app.see("Average");
        app.see("GMI");
        app.tap("7 days");
        app.scrollTo("Typical day");
        tk.glucodata.ui.Readings.Summary s = UiLink.mainReadings(now() - 7 * 86400, now()).summary(0, now(), 70, 180);
        app.see(Math.round(s.mean) + "");
        app.scrollTo("In range by part of the day");
        app.scrollTo("Night");
        app.scrollTo("Evening");
        app.screenshot("parts");
    }

    @Test public void searchFindsSettings() throws Exception {
        app.tap("More");
        app.find(androidx.test.uiautomator.By.clazz("android.widget.EditText")).setText("vibr");
        app.see("Alarms");
        app.gone("Sensor");
        app.find(androidx.test.uiautomator.By.clazz("android.widget.EditText")).setText("target");
        app.see("Target from");
        app.find(androidx.test.uiautomator.By.clazz("android.widget.EditText")).setText("zzz");
        app.see("Nothing matches. Try a shorter word.");
    }

    @Test public void changingOneAlarmKeepsTheOthers() throws Exception {
        app.onUi(() -> {
            for (int kind : new int[]{0, 1, 5, 6, 7, 8}) UiLink.setAlarm(kind, kind < 2, 60 + 20 * kind);
            return null;
        });
        app.tapButton("Alarms");
        app.tap("Very low");
        app.tapButton("Alarm on");
        app.tapButton("Lower Below");
        app.see("155");
        app.device.pressBack();
        assertTrue(Natives.hasalarmverylow());
        assertEquals(155f, Natives.alarmverylow(), 0.01f);
        assertTrue(Natives.hasalarmlow());
        assertEquals(60f, Natives.alarmlow(), 0.01f);
        assertEquals(80f, Natives.alarmhigh(), 0.01f);
        assertFalse(Natives.hasalarmveryhigh());
        assertEquals(180f, Natives.alarmveryhigh(), 0.01f);
        assertEquals(200f, Natives.alarmprelow(), 0.01f);
        assertEquals(220f, Natives.alarmprehigh(), 0.01f);
        app.onUi(() -> {
            UiLink.setAlarm(0, true, 70);
            UiLink.setAlarm(1, true, 250);
            UiLink.setAlarm(5, false, 55);
            UiLink.setAlarm(6, false, 300);
            UiLink.setAlarm(7, false, 70);
            UiLink.setAlarm(8, false, 250);
            return null;
        });
    }

    @Test public void changingTheUnitChangesEveryScreen() throws Exception {
        app.tap("More");
        app.open("Display", "mmol/L");
        assertEquals(1, Natives.getunit());
        app.see("3.9");
        app.tap("Now");
        app.see(app.onUi(() -> UiLink.lastGlucose().value));
        app.see("mmol/L");
        app.tap("Statistics");
        app.see("3.9 to 10.0");
        app.tap("More");
        app.open("Display", "mg/dL");
        assertEquals(2, Natives.getunit());
        assertEquals(70f, Natives.targetlow(), 0.5f);
        assertEquals(180f, Natives.targethigh(), 0.5f);
    }

    @Test public void themeStaysAfterItWasChanged() throws Exception {
        app.tap("More");
        app.open("Display", "Dark");
        SystemClock.sleep(2500);
        assertTrue(Natives.getInvertColors());
        app.see("Display");
        app.open("Light");
        SystemClock.sleep(2500);
        assertFalse(Natives.getInvertColors());
    }

    @Test public void remindersCanBeAddedAndDeleted() throws Exception {
        int before = Natives.getNumAlarmCount();
        app.tap("More");
        app.open("Reminders", "Add reminder");
        app.see("Reminder added");
        assertEquals(before + 1, Natives.getNumAlarmCount());
        app.scrollUp();
        app.tap("Delete");
        app.see("Delete this reminder?");
        app.device.findObjects(androidx.test.uiautomator.By.text("Delete")).stream()
                .max((a, b) -> a.getVisibleBounds().top - b.getVisibleBounds().top).get().click();
        app.waitFor("the reminder to go", () -> Natives.getNumAlarmCount() == before);
    }

    @Test public void sideShowsTheFullGraph() throws Exception {
        app.device.setOrientationLeft();
        app.see("Day back");
        app.tap("Day back");
        app.see("Back to now");
        app.tap("Back to now");
        app.gone("Back to now");
        app.tap("Go to");
        app.tap("Last low");
        app.see("Back to now");
        app.device.setOrientationNatural();
        app.see("AAPS");
    }

    @Test public void aHalfTypedAmountSurvivesTurningThePhone() throws Exception {
        app.tapButton("Add an entry");
        app.tap(INSULIN);
        app.tap("7");
        app.device.setOrientationLeft();
        app.see("Save 7 U");
        app.device.setOrientationNatural();
        app.see("Save 7 U");
        app.device.pressBack();
    }

    @Test public void backLeavesPagesInOrder() throws Exception {
        app.tap("More");
        app.open("Send to other apps", "AAPS");
        app.see("Send glucose to AAPS");
        app.device.pressBack();
        app.see("Health Connect");
        app.device.pressBack();
        app.see("Find a setting");
        app.device.pressBack();
        app.see("AAPS");
        assertEquals(0, MainActivity.onbacknr());
    }

    /** Every older screen has to open over the tabs, and give the tabs back when it is closed. */
    @Test public void olderScreensOpenAndClose() throws Exception {
        String[] older = {"Entry types", "Watch", "Blood glucose meters", "Mirror to another phone", "Meals"};
        for (String name : older) {
            app.tap("Now");
            app.tap("More");
            app.scrollTo(name).click();
            app.waitFor(name + " to open", () -> MainActivity.onbacknr() > 0);
            app.screenshot("old-" + name.replace(' ', '-'));
            for (int i = 0; i < 4 && MainActivity.onbacknr() > 0; i++) {
                app.device.pressBack();
                SystemClock.sleep(700);
            }
            assertEquals(name, 0, MainActivity.onbacknr());
            app.see("More");
        }
    }

    @Test public void classicGraphOpensAndReturns() throws Exception {
        app.tap("More");
        app.scrollTo("Classic graph").click();
        app.gone("Classic graph");
        SystemClock.sleep(2500);
        app.screenshot("old-graph");
        app.device.pressBack();
        app.see("More");
        app.waitFor("portrait", () -> app.device.getDisplayHeight() > app.device.getDisplayWidth());
    }

    @Test public void sensorPageShowsTheDaysUsed() throws Exception {
        app.onUi(() -> { tk.glucodata.ui.TestDoor.open(MainActivity.thisone, "sensor"); return null; });
        app.see("Days used");
        app.see("Day 6 of 14");
        app.screenshot("sensor");
    }

    @Test public void everyPageCanBeMade() throws Exception {
        String[] pages = {PageStack.NOW, PageStack.HISTORY, PageStack.STATISTICS, PageStack.MORE, "alarms", "alarm:0", "alarm:1", "alarm:4", "alarm:5", "alarm:6",
                "alarm:7", "alarm:8", "alarm:9", "alarm:10", "alarm:11", "sound:0", "sound:9", "schedule", "reminders", "sensor", "newsensor", "calibration", "iob", "export", "find", "sharing", "aaps",
                "nightscout", "webserver", "display", "floating", "talk", "help"};
        for (String page : pages) {
            app.onUi(() -> { tk.glucodata.ui.TestDoor.open(MainActivity.thisone, page); return null; });
            SystemClock.sleep(150);
            assertFalse(page, app.has("Something went wrong"));
        }
        app.onUi(() -> { tk.glucodata.ui.TestDoor.open(MainActivity.thisone, PageStack.NOW); return null; });
    }

    @Test public void readingsAreReadBackAsTheyWereStored() throws Exception {
        long start = UiLink.sensor().start;
        tk.glucodata.ui.Readings r = UiLink.readings(UiLink.STREAM, start + 3600, start + 7200);
        assertEquals(61, r.size());
        for (int i = 0; i < r.size(); i++) {
            assertEquals(60, i == 0 ? 60 : r.time(i) - r.time(i - 1));
            assertTrue(r.mgdl(i) >= 45 && r.mgdl(i) <= 320);
        }
        assertNotNull(app.onUi(UiLink::lastGlucose));
    }
}
