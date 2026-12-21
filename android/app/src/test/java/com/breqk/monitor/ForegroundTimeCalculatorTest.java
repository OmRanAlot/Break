package com.Break.monitor;

import static com.Break.monitor.ForegroundTimeCalculator.*;
import static org.junit.Assert.*;

import org.junit.Test;

/** B26: today's screen time dropped from 1h59m to 1h11m because closed visits were missed. */
public class ForegroundTimeCalculatorTest {
    private static final String APP = "com.example.app";
    private static final long MIN = 60_000L;
    private final ForegroundTimeCalculator calc = new ForegroundTimeCalculator();

    private void event(int type, String cls, long minute) { calc.onEvent(type, APP, cls, minute * MIN); }
    private long minutes(long end) {
        Long ms = calc.finish(end * MIN).get(APP);
        return ms == null ? 0 : ms / MIN;
    }

    @Test public void visitClosedOnlyByStoppedEndsThereAndSurvivesReopening() {
        event(ACTIVITY_RESUMED, "Main", 0);
        event(ACTIVITY_STOPPED, "Main", 19);  // screen off: no PAUSED recorded
        event(ACTIVITY_RESUMED, "Main", 57);
        event(ACTIVITY_PAUSED, "Main", 58);
        event(ACTIVITY_STOPPED, "Main", 58);
        assertEquals(20, minutes(70));
    }
    @Test public void closedVisitDoesNotKeepGrowing() {
        event(ACTIVITY_RESUMED, "Main", 0);
        event(ACTIVITY_STOPPED, "Main", 19);
        assertEquals(19, minutes(54));
    }
    @Test public void movingBetweenScreensOfOneAppLosesNoTime() {
        event(ACTIVITY_RESUMED, "Main", 0);
        event(ACTIVITY_PAUSED, "Main", 5);
        event(ACTIVITY_RESUMED, "Modal", 5);
        event(ACTIVITY_STOPPED, "Main", 6);   // late STOPPED of the old screen
        event(ACTIVITY_RESUMED, "Main", 8);   // overlap: new one resumes first
        event(ACTIVITY_PAUSED, "Modal", 9);
        event(ACTIVITY_PAUSED, "Main", 12);
        assertEquals(12, minutes(30));
    }
    @Test public void screenOffClosesAVisitWithNoCloseEvent() {
        event(ACTIVITY_RESUMED, "Main", 0);
        calc.onEvent(SCREEN_NON_INTERACTIVE, "android", null, 10 * MIN);
        event(ACTIVITY_STOPPED, "Main", 11);
        assertEquals(10, minutes(60));
    }
    @Test public void appStillOpenCountsUpToNow() {
        event(ACTIVITY_RESUMED, "Main", 3);
        assertEquals(7, minutes(10));
    }
    @Test public void closeWithoutOpenIsIgnored() {
        event(ACTIVITY_PAUSED, "Service", 300);
        assertEquals(0, minutes(400));
    }
}
