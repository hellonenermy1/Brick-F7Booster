package com.brick.f7booster;
import org.junit.Test;
import static org.junit.Assert.*;

public final class WindowReviewTest {
    @Test public void exactExpiryAndStopIgnoreFurtherCallbacks(){
        var w=new WindowReview();
        w.begin(0,false,false);
        w.focusLost(59999);
        w.focusLost(60000);
        assertFalse(w.active());
        assertTrue(w.summary().contains("focus losses 1"));
        w.begin(70000,false,false);
        w.end(70001);
        w.picture(70002);
        assertTrue(w.summary().contains("own PiP signals 0"));
    }
    @Test public void resetCountsAndRejectClockReversal(){
        var w=new WindowReview();
        w.begin(100,true,false);
        w.multiWindow(110);
        w.picture(120);
        assertTrue(w.summary().contains("multi-window signals 2"));
        assertTrue(w.summary().contains("own PiP signals 1"));
        w.focusLost(119);
        assertFalse(w.active());
        w.begin(130,false,false);
        assertTrue(w.summary().contains("multi-window signals 0"));
    }
}
