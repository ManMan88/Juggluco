package tk.glucodata;

import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Not a check: fills the app so that a person can look at it. Run it by name. */
@RunWith(AndroidJUnit4.class)
public class SeedTest {
    @Test public void seed() throws Exception {
        new App().launch();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(TestData::fillAll);
        assertTrue(UiLink.readings(UiLink.STREAM, 0, System.currentTimeMillis() / 1000).size() > 5000);
    }
}
