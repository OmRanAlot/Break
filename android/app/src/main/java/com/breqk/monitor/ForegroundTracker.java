package com.Break.monitor;

/**
 * ForegroundTracker
 * -----------------
 * Remembers which app is on screen between polls (no Android dependencies).
 *
 * Android only reports changes. Someone who stays in one app produces no events, so the
 * last known app stays correct until an event says otherwise, however long ago it was.
 *
 * Not thread-safe: used only by AppUsageMonitor's polling loop. Logging: none.
 */
final class ForegroundTracker {

    /** How far back to look on the first poll. */
    static final long LOOKBACK_MS = 60_000L;

    private String current;
    private long lastEventAt;
    private long lastQueryAt;

    /** Start of the next events query; reaches back over any polls that were delayed. */
    long beginQuery(long now) {
        if (now < lastQueryAt) {
            // The clock was set back, so stored times no longer compare with new events.
            lastEventAt = 0L;
            lastQueryAt = 0L;
        }
        long start = now - LOOKBACK_MS;
        if (lastQueryAt > 0L) start = Math.min(start, lastQueryAt);
        lastQueryAt = now;
        return start;
    }

    void onForeground(String packageName, long at) {
        if (at < lastEventAt) return;
        current = packageName;
        lastEventAt = at;
    }

    void onBackground(String packageName, long at) {
        if (at < lastEventAt || !packageName.equals(current)) return;
        current = null;
        lastEventAt = at;
    }

    /** The app on screen, or null when unknown. */
    String current() {
        return current;
    }
}
