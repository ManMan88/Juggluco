package tk.glucodata.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PageStackTest {
    @Test public void startsOnNow() {
        PageStack s = new PageStack();
        assertEquals(PageStack.NOW, s.current());
        assertFalse(s.back());
    }

    @Test public void backReturnsThroughThePages() {
        PageStack s = new PageStack();
        s.tab(PageStack.MORE);
        s.open("alarms");
        s.open("alarm:low");
        assertEquals("alarm:low", s.current());
        assertTrue(s.back());
        assertEquals("alarms", s.current());
        assertTrue(s.back());
        assertEquals(PageStack.MORE, s.current());
        assertTrue(s.back());
        assertEquals(PageStack.NOW, s.current());
        assertFalse(s.back());
    }

    @Test public void openingTheSamePageAgainDoesNotStackIt() {
        PageStack s = new PageStack();
        s.open("sensor");
        s.open("sensor");
        s.back();
        assertEquals(PageStack.NOW, s.current());
    }

    @Test public void choosingATabForgetsThePagesOnTop() {
        PageStack s = new PageStack();
        s.open("alarms");
        s.tab(PageStack.HISTORY);
        assertEquals(PageStack.HISTORY, s.current());
        s.back();
        assertEquals(PageStack.NOW, s.current());
    }

    @Test public void highlightsTheTabThePageBelongsTo() {
        PageStack s = new PageStack();
        assertEquals(PageStack.NOW, s.highlighted());
        s.open("alarms");
        assertEquals(PageStack.MORE, s.highlighted());
        s.tab(PageStack.STATISTICS);
        assertEquals(PageStack.STATISTICS, s.highlighted());
    }
}
