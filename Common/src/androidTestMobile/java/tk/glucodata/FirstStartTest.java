package tk.glucodata;

import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

/** The steps of a first start. */
@RunWith(AndroidJUnit4.class)
public class FirstStartTest {
    @Test public void asksUnitRangeAndAaps() throws Exception {
        App app = new App();
        app.launch();
        app.onUi(() -> { NewUi.welcome(); return null; });
        app.see("Which unit do you use?");
        app.tap("mmol/L");
        app.tap("Next");
        app.see("Your target range");
        assertEquals(1, Natives.getunit());
        app.tapButton("Raise Target from");
        app.launch();
        app.see("Your target range");
        app.see("4.0");
        app.device.pressBack();
        app.tap("mg/dL");
        app.tap("Next");
        app.device.pressBack();
        app.see("Which unit do you use?");
        app.tap("Next");
        app.tap("Next");
        app.see("Do you use AAPS?");
        app.tap("Later");
        app.see("Now");
        app.onUi(() -> { Natives.setTargetRange(70, 180); return null; });
        app.launch();
        app.see("Now");
    }
}
