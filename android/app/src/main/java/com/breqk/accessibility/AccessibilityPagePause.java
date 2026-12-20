package com.Break.accessibility;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import com.Break.MainActivity;
import com.Break.R;
import com.Break.uninstall.PauseScreen;
import com.Break.uninstall.UninstallLockOverlay;

/**
 * AccessibilityPagePause
 * ----------------------
 * Part of the opt-in "Keep protection on": covers Break's page in Android's accessibility
 * settings with a 60-second pause before it can be switched off there.
 *
 * Never a trap:
 *   - "Return to home" works at any time, and leaving Settings ends the pause.
 *   - It never appears right after the user turns the service on, because that happens on
 *     this same page. It waits until another screen has been opened ({@link #armed}).
 *   - With the ADB setup done, switching off here would be undone seconds later, so the
 *     button opens the real way out in Break instead.
 *
 * Owned by ReelsInterventionService. Logging tag: ACC_GUARD, prefix [PAGE]
 */
public final class AccessibilityPagePause {

    private static final String TAG = "ACC_GUARD";
    private static final String LOG_PREFIX = "[PAGE]";

    /** A new page fills in after its first event, so look once it has settled. */
    private static final long SCAN_DELAY_MS = 300L;
    /** Content changes are frequent while scrolling, so look less often. */
    private static final long CONTENT_SCAN_DELAY_MS = 1_000L;
    /** Longer than Android's app-switch animation. */
    private static final long LEAVE_CHECK_DELAY_MS = 800L;
    /** Time to use the switch after "Turn off anyway". */
    private static final long PROCEED_SUPPRESS_MS = 60_000L;
    /** Just long enough for Break to open over Settings. */
    private static final long OPEN_BREAK_SUPPRESS_MS = 3_000L;
    private static final Uri WAY_OUT_LINK = Uri.parse("Break://customize?section=protection");

    private static final String[] MESSAGES = {
            "You turned on protection for moments like this one.",
            "Without this switch, Reels, Shorts and website blocking all stop.",
            "The urge to turn this off usually passes in a minute. Give it one.",
            "Future you asked for this pause.",
    };

    private final AccessibilityService service;
    private final Handler handler;
    private final UninstallLockOverlay overlay;
    private final String description;
    private final Runnable scan = this::scan;
    private final Runnable leaveCheck = this::checkLeft;

    private boolean armed;
    private boolean isScanPending;

    /** Create when the service connects. */
    public AccessibilityPagePause(AccessibilityService service, Handler handler) {
        this.service = service;
        this.handler = handler;
        this.overlay = new UninstallLockOverlay(service, handler);
        this.description = service.getString(R.string.accessibility_reels_intervention_description);
        scheduleLeaveCheck();
        Log.d(TAG, LOG_PREFIX + " watching");
    }

    public void onEvent(String packageName, AccessibilityEvent event) {
        int type = event.getEventType();
        boolean windowChanged = type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        if (AccessibilityPageDetector.isSettingsPackage(packageName)) {
            if (windowChanged) requestScan(SCAN_DELAY_MS);
            else if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) requestScan(CONTENT_SCAN_DELAY_MS);
            return;
        }
        boolean needsUpdate = !armed || overlay.isShowing();
        if (needsUpdate && windowChanged
                && AccessibilityPageDetector.isAnotherScreen(packageName, event.getClassName())) {
            scheduleLeaveCheck();
        }
    }

    // ── Leaving Settings ──────────────────────────────────────────────────────

    private void scheduleLeaveCheck() {
        handler.removeCallbacks(leaveCheck);
        handler.postDelayed(leaveCheck, LEAVE_CHECK_DELAY_MS);
    }

    /**
     * Looks once the screen has settled: launchers also send events while they are only
     * behind Settings, and a system dialog can cover the page as the service connects.
     */
    private void checkLeft() {
        if (isSettingsActive() || isPageVisible()) return;
        if (!armed) Log.d(TAG, LOG_PREFIX + " armed");
        armed = true;
        overlay.dismiss();
    }

    /** Unknown counts as Settings, so the pause errs towards not showing. */
    private boolean isSettingsActive() {
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        if (root == null) return true;
        boolean isSettings = AccessibilityPageDetector.isSettingsPackage(root.getPackageName());
        root.recycle();
        return isSettings;
    }

    // ── Break's page ──────────────────────────────────────────────────────────

    private void requestScan(long delayMs) {
        if (isScanPending || !(armed || overlay.isShowing())) return;
        if (!AccessibilityGuard.isActive(service)) return;
        isScanPending = true;
        handler.postDelayed(scan, delayMs);
    }

    private void scan() {
        isScanPending = false;
        boolean shouldPause = AccessibilityGuard.isActive(service) && isPageVisible();
        if (overlay.isShowing()) {
            // Another Settings page opened underneath, or the toggle was turned off.
            if (!shouldPause) overlay.dismiss();
            return;
        }
        if (!armed || !shouldPause) return;
        boolean turnsItselfOn = AccessibilityGuard.canTurnItselfOn(service);
        Log.i(TAG, LOG_PREFIX + " Break's settings page is open, autoTurnOn=" + turnsItselfOn);
        overlay.show(screen(turnsItselfOn),
                () -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME),
                turnsItselfOn ? this::openWayOut : null);
    }

    private boolean isPageVisible() {
        return AccessibilityPageDetector.isPageVisible(service.getWindows(), description);
    }

    private static PauseScreen screen(boolean turnsItselfOn) {
        return turnsItselfOn
                // Break's own 5-minute wait follows, so no phrase and no free minute here.
                ? new PauseScreen(LOG_PREFIX, MESSAGES, "Keep Break on", "Turn off in Break",
                        OPEN_BREAK_SUPPRESS_MS, false)
                : new PauseScreen(LOG_PREFIX, MESSAGES, "Keep Break on", "Turn off anyway",
                        PROCEED_SUPPRESS_MS, true);
    }

    private void openWayOut() {
        Intent intent = new Intent(Intent.ACTION_VIEW, WAY_OUT_LINK, service, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            service.startActivity(intent);
        } catch (RuntimeException e) {
            Log.w(TAG, LOG_PREFIX + " could not open Break", e);
        }
    }

    /** Call when the service stops. */
    public void stop() {
        handler.removeCallbacks(scan);
        handler.removeCallbacks(leaveCheck);
        isScanPending = false;
        overlay.dismiss();
    }
}
