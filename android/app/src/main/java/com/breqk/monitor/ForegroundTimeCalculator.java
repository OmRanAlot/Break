package com.Break.monitor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Turns a time-ordered stream of UsageEvents into foreground time per app.
 * Pure Java (no Android types) so real event sequences can be replayed in tests.
 *
 * An app is in the foreground while at least one of its activities is resumed. An
 * activity closes on PAUSED or STOPPED: when the screen turns off Android may record
 * only STOPPED. Relying on PAUSED alone left such visits open, so they kept growing
 * and were then discarded when the app was next opened (B26). Turning the screen off
 * also closes everything, in case no close event was recorded at all.
 */
public final class ForegroundTimeCalculator {
    // UsageEvents.Event constants, inlined because some are newer than minSdk.
    static final int ACTIVITY_RESUMED = 1;
    static final int ACTIVITY_PAUSED = 2;
    static final int SCREEN_NON_INTERACTIVE = 16;
    static final int ACTIVITY_STOPPED = 23;
    static final int DEVICE_SHUTDOWN = 26;

    private final Map<String, Long> totals = new HashMap<>();
    private final Map<String, Long> openSince = new HashMap<>();
    private final Map<String, Set<String>> resumedActivities = new HashMap<>();

    /** Feed one event; events must arrive in time order. Unrelated types are ignored. */
    public void onEvent(int type, String packageName, String className, long timestampMs) {
        switch (type) {
            case ACTIVITY_RESUMED:
                if (!openSince.containsKey(packageName)) {
                    openSince.put(packageName, timestampMs);
                    resumedActivities.put(packageName, new HashSet<>());
                }
                resumedActivities.get(packageName).add(className);
                break;
            case ACTIVITY_PAUSED:
            case ACTIVITY_STOPPED:
                Set<String> resumed = resumedActivities.get(packageName);
                // A close with no matching open (background service, or opened before the
                // range) adds nothing.
                if (resumed != null && resumed.remove(className) && resumed.isEmpty()) {
                    close(packageName, timestampMs);
                }
                break;
            case SCREEN_NON_INTERACTIVE:
            case DEVICE_SHUTDOWN:
                closeAll(timestampMs);
                break;
            default:
                break;
        }
    }

    /** Ends any visit still open at {@code endMs} and returns package → milliseconds. */
    public Map<String, Long> finish(long endMs) {
        closeAll(endMs);
        return new HashMap<>(totals);
    }

    private void closeAll(long timestampMs) {
        for (String packageName : new HashSet<>(openSince.keySet())) close(packageName, timestampMs);
    }

    private void close(String packageName, long timestampMs) {
        Long start = openSince.remove(packageName);
        resumedActivities.remove(packageName);
        if (start == null || timestampMs <= start) return;
        Long existing = totals.get(packageName);
        totals.put(packageName, (existing == null ? 0L : existing) + timestampMs - start);
    }
}
