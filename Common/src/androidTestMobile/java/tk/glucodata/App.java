package tk.glucodata;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.Direction;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import java.io.File;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.regex.Pattern;

/** Works the app the way a person does. */
final class App {
    static final int WAIT = 8000;
    final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    final UiDevice device = UiDevice.getInstance(instrumentation);
    final Context context = instrumentation.getTargetContext();

    void launch() throws Exception {
        final MainActivity old = MainActivity.thisone;
        if (old != null) {
            instrumentation.runOnMainSync(old::finish);
            waitFor("the old activity to end", old::isDestroyed);
        }
        Intent intent = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(intent);
        waitFor("the activity", () -> MainActivity.thisone != null && MainActivity.thisone.active && MainActivity.thisone.curve != null);
        SystemClock.sleep(1500);
    }

    <T> T onUi(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        instrumentation.runOnMainSync(task);
        return task.get();
    }

    void waitFor(String what, Callable<Boolean> condition) throws Exception {
        long end = SystemClock.uptimeMillis() + WAIT;
        while (SystemClock.uptimeMillis() < end) {
            if (condition.call()) return;
            SystemClock.sleep(100);
        }
        assertTrue("waited for " + what, condition.call());
    }

    private static BySelector exact(String text) {
        return By.text(Pattern.compile(Pattern.quote(text)));
    }

    UiObject2 find(BySelector selector) {
        UiObject2 found = device.wait(Until.findObject(selector), WAIT);
        assertNotNull("not on screen: " + selector, found);
        return found;
    }

    /** A text, or the description of a button without one. */
    private UiObject2 now(String text) {
        UiObject2 found = device.findObject(exact(text));
        return found != null ? found : device.findObject(By.desc(Pattern.compile(Pattern.quote(text))));
    }

    UiObject2 any(String text) {
        long end = SystemClock.uptimeMillis() + WAIT;
        UiObject2 found;
        while ((found = now(text)) == null && SystemClock.uptimeMillis() < end) SystemClock.sleep(100);
        assertNotNull("not on screen: " + text, found);
        return found;
    }

    void see(String text) {
        any(text);
    }

    void seeStart(String text) {
        find(By.textStartsWith(text));
    }

    void gone(String text) {
        assertTrue("still on screen: " + text, device.wait(Until.gone(exact(text)), WAIT));
    }

    boolean has(String text) {
        return now(text) != null;
    }

    void tap(String text) {
        try {
            any(text).click();
        } catch (androidx.test.uiautomator.StaleObjectException e) {
            any(text).click();
        }
        device.waitForIdle(500);
    }

    void tapButton(String description) {
        find(By.desc(description)).click();
        device.waitForIdle(500);
    }

    /** Scrolls down until a text is on screen, away from the tabs. */
    UiObject2 scrollTo(String text) {
        for (int i = 0; i < 14; i++) {
            try {
                UiObject2 found = device.findObject(exact(text));
                if (found != null && found.getVisibleBounds().bottom < device.getDisplayHeight() * 0.86) return found;
            } catch (androidx.test.uiautomator.StaleObjectException e) {
                // The page was made again because something arrived.
                continue;
            }
            swipe(0.72, 0.45);
        }
        return find(exact(text));
    }

    void swipe(double from, double to) {
        int x = device.getDisplayWidth() / 40, h = device.getDisplayHeight();
        device.swipe(x, (int) (h * from), x, (int) (h * to), 20);
        SystemClock.sleep(350);
    }

    void scrollUp() {
        for (int i = 0; i < 4; i++) swipe(0.3, 0.8);
    }

    void open(String... path) {
        for (String step : path) {
            scrollTo(step).click();
            device.waitForIdle(500);
        }
    }

    void screenshot(String name) {
        SystemClock.sleep(700);
        File folder = context.getExternalFilesDir("shots");
        device.takeScreenshot(new File(folder, name + ".png"));
    }
}
