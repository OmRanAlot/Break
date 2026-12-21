package com.Break.monitor;

import org.junit.Test;
import static org.junit.Assert.*;

/** Rules for the extra pauses while accessibility is off. */
public class FallbackPolicyTest {
    private static final long START = 1_760_000_000_000L;
    private static final long TWENTY_MINUTES = 20L * 60_000;

    @Test public void activeOnlyWhenOptedInAndTheServiceWentOff() {
        assertTrue(FallbackPolicy.isActive(true, true, false, false));
        assertFalse("not opted in", FallbackPolicy.isActive(false, true, false, false));
        assertFalse("first setup", FallbackPolicy.isActive(true, false, false, false));
        assertFalse("service on", FallbackPolicy.isActive(true, true, true, false));
        assertFalse("free break", FallbackPolicy.isActive(true, true, false, true));
    }
    @Test public void pausesAppsThatRelyOnShortFormBlocking() {
        assertTrue(FallbackPolicy.shouldPause(false, true, true));
        assertFalse("normal rules when inactive", FallbackPolicy.shouldPause(false, true, false));
        assertFalse("app the user does not manage", FallbackPolicy.shouldPause(false, false, true));
        assertTrue("own setting always counts", FallbackPolicy.shouldPause(true, false, false));
    }
    @Test public void pauseReturnsAtLeastEveryFiveMinutes() {
        assertEquals(5, FallbackPolicy.intervalMinutes(PopupDecision.ONCE_SENTINEL, true, true));
        assertEquals(5, FallbackPolicy.intervalMinutes(30, true, true));
        assertEquals("shorter choice kept", 2, FallbackPolicy.intervalMinutes(2, true, true));
        assertEquals(PopupDecision.ONCE_SENTINEL,
                FallbackPolicy.intervalMinutes(PopupDecision.ONCE_SENTINEL, true, false));
    }
    /** A saved 0 would otherwise bring the pause straight back after Continue. */
    @Test public void leftoverIntervalOfASwitchedOffPauseIsIgnored() {
        assertEquals(5, FallbackPolicy.intervalMinutes(0, false, true));
        assertEquals(5, FallbackPolicy.intervalMinutes(2, false, true));
        assertEquals("own pause on: its interval counts", 1, FallbackPolicy.intervalMinutes(1, true, true));
    }
    @Test public void pressingContinueDoesNotSkipTheNextPause() {
        int interval = FallbackPolicy.intervalMinutes(PopupDecision.ONCE_SENTINEL, true, true);
        assertFalse(PopupDecision.shouldShow(START, START, interval, true, START + 5 * 60_000 - 1));
        assertTrue(PopupDecision.shouldShow(START, START, interval, true, START + 5 * 60_000));
    }
    @Test public void freeBreakEndsAfterItsDuration() {
        assertTrue(FallbackPolicy.isFreeBreakRunning(true, START, TWENTY_MINUTES, START + 1));
        assertFalse(FallbackPolicy.isFreeBreakRunning(true, START, TWENTY_MINUTES, START + TWENTY_MINUTES));
        assertFalse(FallbackPolicy.isFreeBreakRunning(false, START, TWENTY_MINUTES, START + 1));
        assertFalse("flag without a start time", FallbackPolicy.isFreeBreakRunning(true, 0, TWENTY_MINUTES, START));
    }
}
