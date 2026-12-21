package com.Break.accessibility;

/**
 * AccessibilityGuardPolicy
 * ------------------------
 * Pure rules (no Android dependencies) for what Break does about its accessibility
 * service being off. {@link AccessibilityGuard} supplies the facts and acts on the answer.
 *
 * Logging: none.
 */
final class AccessibilityGuardPolicy {

    enum Action {
        /** Nothing to do. */
        NONE,
        /** Service is on: drop any reminder left over from when it was off. */
        CLEAR,
        /** Turn the service back on (the user opted in and did the ADB setup). */
        RESTORE,
        /** Remind the user with a notification. */
        NOTIFY
    }

    /** With "Keep protection on", remind at most this often while the service stays off. */
    static final long NOTIFY_INTERVAL_MS = 24L * 60 * 60 * 1000;

    /**
     * At most {@link #MAX_RESTORES} turn-ons per window. If the service crashes as it
     * starts, Android switches it off again, and without a limit Break would loop.
     */
    static final long RESTORE_WINDOW_MS = 10L * 60 * 1000;
    static final int MAX_RESTORES = 3;

    private AccessibilityGuardPolicy() {}

    /**
     * @param serviceOn      Break's accessibility service is enabled
     * @param seenOn         it has been on at least once, so "off" is a change and not first setup
     * @param guardEnabled   the user turned on "Keep protection on"
     * @param canRestore     ADB permission granted and attempts left
     * @param lastNotifiedAt epoch ms of the last reminder for this turn-off, or 0
     */
    static Action decide(boolean serviceOn, boolean seenOn, boolean guardEnabled,
            boolean canRestore, long lastNotifiedAt, long now) {
        if (serviceOn) return Action.CLEAR;
        // Without the user's consent, switching the service off is simply their choice.
        if (!guardEnabled || !seenOn) return Action.NONE;
        if (canRestore) return Action.RESTORE;
        boolean reminderDue = lastNotifiedAt <= 0
                || isWindowOver(lastNotifiedAt, NOTIFY_INTERVAL_MS, now);
        return reminderDue ? Action.NOTIFY : Action.NONE;
    }

    /** Whether another turn-on fits in the current window. */
    static boolean restoreAllowed(long windowStart, int attempts, long now) {
        return attempts < MAX_RESTORES || isWindowOver(windowStart, RESTORE_WINDOW_MS, now);
    }

    /** A clock moved backwards also ends the window, so it can never block for longer. */
    static boolean isWindowOver(long startedAt, long lengthMs, long now) {
        return now < startedAt || now - startedAt >= lengthMs;
    }
}
