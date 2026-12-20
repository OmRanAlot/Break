package com.Break.monitor;

import org.junit.Test;
import static org.junit.Assert.*;

public class ForegroundTrackerTest {
    private static final long START = 1_760_000_000_000L;
    private static final long MINUTE = 60_000L;
    private static final String YOUTUBE = "com.google.android.youtube";
    private static final String LAUNCHER = "com.android.launcher3";
    private final ForegroundTracker tracker = new ForegroundTracker();

    /** Staying in an app used to count as leaving it after 60 seconds. */
    @Test public void stayingInAnAppKeepsItCurrent() {
        tracker.beginQuery(START);
        tracker.onForeground(YOUTUBE, START);
        for (int i = 1; i <= 30; i++) tracker.beginQuery(START + i * MINUTE);
        assertEquals(YOUTUBE, tracker.current());
    }
    @Test public void leavingALongOpenAppIsNoticed() {
        tracker.onForeground(YOUTUBE, START);
        tracker.beginQuery(START + 10 * MINUTE);
        tracker.onBackground(YOUTUBE, START + 10 * MINUTE - 1);
        assertNull(tracker.current());
        tracker.onForeground(LAUNCHER, START + 10 * MINUTE);
        assertEquals(LAUNCHER, tracker.current());
    }
    @Test public void anotherAppsBackgroundEventChangesNothing() {
        tracker.onForeground(LAUNCHER, START);
        tracker.onForeground(YOUTUBE, START + 1);
        tracker.onBackground(LAUNCHER, START + 2);
        assertEquals(YOUTUBE, tracker.current());
    }
    /** Every poll reads the same recent events again. */
    @Test public void repeatedOldEventsAreIgnored() {
        tracker.onForeground(LAUNCHER, START);
        tracker.onForeground(YOUTUBE, START + 1000);
        tracker.onForeground(LAUNCHER, START);
        tracker.onBackground(LAUNCHER, START + 900);
        assertEquals(YOUTUBE, tracker.current());
    }
    @Test public void queriesCoverDelayedPolls() {
        assertEquals(START - MINUTE, tracker.beginQuery(START));
        assertEquals(START + 1000 - MINUTE, tracker.beginQuery(START + 1000));
        assertEquals("phone slept for 20 minutes", START + 1000, tracker.beginQuery(START + 20 * MINUTE));
    }
    @Test public void settingTheClockBackKeepsTheAppAndAcceptsNewEvents() {
        tracker.beginQuery(START);
        tracker.onForeground(YOUTUBE, START);
        long earlier = START - 60 * MINUTE;
        assertEquals(earlier - MINUTE, tracker.beginQuery(earlier));
        assertEquals(YOUTUBE, tracker.current());
        tracker.onForeground(LAUNCHER, earlier);
        assertEquals(LAUNCHER, tracker.current());
    }
}
