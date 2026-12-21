package com.Break.monitor;

/**
 * FallbackPolicy
 * --------------
 * Pure rules (no Android dependencies) for the pauses Break uses in place of Reels and
 * Shorts blocking while its accessibility service is off. Only applies when the user
 * opted in to "Keep protection on".
 *
 * Logging: none.
 */
public final class FallbackPolicy {

    /** While accessibility is off, the pause returns at least this often. */
    public static final int MAX_INTERVAL_MINUTES = 5;

    private FallbackPolicy() {}

    /**
     * @param optedIn         "Keep protection on" is on and Break is monitoring
     * @param seenOn          the service has been on before, so this is not first setup
     * @param serviceOn       the accessibility service is on
     * @param freeBreakActive the user is using their free break
     */
    public static boolean isActive(boolean optedIn, boolean seenOn, boolean serviceOn,
            boolean freeBreakActive) {
        return optedIn && seenOn && !serviceOn && !freeBreakActive;
    }

    /**
     * Whether opening this app shows the pause.
     *
     * @param interceptOn     the app's own pause-on-open setting
     * @param blocksShortForm the app has Reels or Shorts blocking, which needs the service
     */
    public static boolean shouldPause(boolean interceptOn, boolean blocksShortForm, boolean active) {
        return interceptOn || (active && blocksShortForm);
    }

    /**
     * The app's own interval, shortened while the fallback is active. A leftover interval
     * of an app whose own pause is off is ignored: 0 would bring the pause straight back
     * after Continue.
     */
    public static int intervalMinutes(int ownMinutes, boolean interceptOn, boolean active) {
        if (!active) return ownMinutes;
        return interceptOn ? Math.min(ownMinutes, MAX_INTERVAL_MINUTES) : MAX_INTERVAL_MINUTES;
    }

    /** A free break that was never ended properly still stops after its duration. */
    public static boolean isFreeBreakRunning(boolean active, long startedAt, long durationMs, long now) {
        return active && now - startedAt < durationMs;
    }
}
