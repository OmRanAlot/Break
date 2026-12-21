package com.Break.accessibility;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import com.Break.monitor.FallbackPolicy;
import com.Break.prefs.BreakPrefs;

/**
 * AccessibilityGuard
 * ------------------
 * Notices when Break's accessibility service is switched off and, only if the user opted
 * in to "Keep protection on", responds:
 *   - with the one-time ADB setup done: turns it back on ({@link AccessibilityRestorer});
 *   - otherwise: a reminder notification, at most once a day;
 *   - while it stays off: the user's apps pause more often ({@link #isFallbackActive}).
 * {@link AccessibilityPagePause} adds a pause on the settings page where it is switched off.
 *
 * Turning the toggle off in Break stops all of this at once. That way out must always
 * exist: never make the guard itself impossible to switch off.
 *
 * Checks run when the system setting changes (observer owned by BreakVpnService), on the
 * monitor's 30s schedule heartbeat, and when Break is opened.
 *
 * Logging tag: ACC_GUARD — adb logcat -s ACC_GUARD
 */
public final class AccessibilityGuard {

    private static final String TAG = "ACC_GUARD";

    /** Settings writes several values per switch; act once, after they have settled. */
    private static final long SETTLE_MS = 1_000L;

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable checkRunnable;
    private final ContentObserver observer;

    public AccessibilityGuard(Context context) {
        this.context = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        this.checkRunnable = () -> check(this.context, "setting_changed");
        this.observer = new ContentObserver(handler) {
            @Override
            public void onChange(boolean selfChange) {
                scheduleCheck();
            }
        };
    }

    /** Starts watching the system setting, and checks once in case it changed meanwhile. */
    public void start() {
        context.getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
                false, observer);
        scheduleCheck();
        Log.d(TAG, "[WATCH] started");
    }

    public void stop() {
        context.getContentResolver().unregisterContentObserver(observer);
        handler.removeCallbacks(checkRunnable);
        Log.d(TAG, "[WATCH] stopped");
    }

    private void scheduleCheck() {
        handler.removeCallbacks(checkRunnable);
        handler.postDelayed(checkRunnable, SETTLE_MS);
    }

    // ── Toggle ────────────────────────────────────────────────────────────────

    /** Whether the user turned on "Keep protection on" (default false). */
    public static boolean isEnabled(Context context) {
        return BreakPrefs.get(context).getBoolean(BreakPrefs.KEY_ACC_GUARD_ENABLED, false);
    }

    /** Opted in, and Break itself is switched on. */
    static boolean isActive(Context context) {
        return isEnabled(context)
                && BreakPrefs.get(context).getBoolean(BreakPrefs.KEY_MONITORING_ENABLED, true);
    }

    /**
     * Whether apps should pause more often because the service is off, see
     * {@link FallbackPolicy}. Read on every monitor tick.
     */
    public static boolean isFallbackActive(Context context) {
        if (!isActive(context)) return false;
        SharedPreferences prefs = BreakPrefs.get(context);
        boolean freeBreak = FallbackPolicy.isFreeBreakRunning(
                prefs.getBoolean(BreakPrefs.KEY_FREE_BREAK_ACTIVE, false),
                prefs.getLong(BreakPrefs.KEY_FREE_BREAK_START_TIME, 0L),
                BreakPrefs.FREE_BREAK_DURATION_MS, System.currentTimeMillis());
        return FallbackPolicy.isActive(true,
                prefs.getBoolean(BreakPrefs.KEY_ACC_GUARD_SEEN_ON, false),
                AccessibilityStatus.isEnabled(context), freeBreak);
    }

    public static void setEnabled(Context context, boolean enabled) {
        setEnabled(context, enabled, System.currentTimeMillis());
    }

    static synchronized void setEnabled(Context context, boolean enabled, long now) {
        SharedPreferences.Editor edit = BreakPrefs.get(context).edit()
                .putBoolean(BreakPrefs.KEY_ACC_GUARD_ENABLED, enabled)
                .remove(BreakPrefs.KEY_ACC_GUARD_RESTORE_WINDOW_AT)
                .remove(BreakPrefs.KEY_ACC_GUARD_RESTORE_COUNT);
        if (enabled) {
            edit.putString(BreakPrefs.KEY_ACC_GUARD_CONSENT_VERSION,
                            BreakPrefs.ACC_GUARD_CONSENT_VERSION_CURRENT)
                    .putLong(BreakPrefs.KEY_ACC_GUARD_CONSENT_AT, now);
        } else {
            edit.remove(BreakPrefs.KEY_ACC_GUARD_LAST_NOTIFIED_AT);
            AccessibilityGuardNotifier.clear(context);
        }
        edit.apply();
        Log.i(TAG, "[TOGGLE] keep protection on = " + enabled);
        checkSafely(context, "toggle", now);
    }

    /** Whether the one-time ADB setup was done, so Break can turn its service back on. */
    public static boolean canTurnItselfOn(Context context) {
        return AccessibilityRestorer.isSetUp(context);
    }

    /** The command to run once from a computer to allow {@link #canTurnItselfOn}. */
    public static String setupCommand(Context context) {
        return "adb shell pm grant " + context.getPackageName()
                + " android.permission.WRITE_SECURE_SETTINGS";
    }

    // ── Check ─────────────────────────────────────────────────────────────────

    /** Never throws: callers include the monitoring loop, which must keep running. */
    public static void check(Context context, String reason) {
        checkSafely(context, reason, System.currentTimeMillis());
    }

    private static void checkSafely(Context context, String reason, long now) {
        try {
            check(context, reason, now);
        } catch (RuntimeException e) {
            Log.e(TAG, "[CHECK] failed, reason=" + reason, e);
        }
    }

    /** Compares the service with what Break expects and responds. Safe to call often. */
    static synchronized void check(Context context, String reason, long now) {
        SharedPreferences prefs = BreakPrefs.get(context);
        // Break itself is switched off, or first-time setup is unfinished: stay quiet.
        if (!prefs.getBoolean(BreakPrefs.KEY_MONITORING_ENABLED, true)) return;

        boolean canRestore = AccessibilityRestorer.isSetUp(context)
                && AccessibilityGuardPolicy.restoreAllowed(
                        prefs.getLong(BreakPrefs.KEY_ACC_GUARD_RESTORE_WINDOW_AT, 0L),
                        prefs.getInt(BreakPrefs.KEY_ACC_GUARD_RESTORE_COUNT, 0), now);
        AccessibilityGuardPolicy.Action action = AccessibilityGuardPolicy.decide(
                AccessibilityStatus.isEnabled(context),
                prefs.getBoolean(BreakPrefs.KEY_ACC_GUARD_SEEN_ON, false),
                isEnabled(context),
                canRestore,
                prefs.getLong(BreakPrefs.KEY_ACC_GUARD_LAST_NOTIFIED_AT, 0L),
                now);

        switch (action) {
            case CLEAR:
                onServiceOn(context, prefs);
                break;
            case RESTORE:
                Log.i(TAG, "[OFF] reason=" + reason + " → turning back on");
                recordRestore(prefs, now);
                if (!AccessibilityRestorer.restore(context)) remind(context, prefs, now);
                break;
            case NOTIFY:
                Log.i(TAG, "[OFF] reason=" + reason + " → reminding");
                remind(context, prefs, now);
                break;
            case NONE:
            default:
                break;
        }
    }

    private static void onServiceOn(Context context, SharedPreferences prefs) {
        if (!prefs.getBoolean(BreakPrefs.KEY_ACC_GUARD_SEEN_ON, false)) {
            prefs.edit().putBoolean(BreakPrefs.KEY_ACC_GUARD_SEEN_ON, true).apply();
            Log.d(TAG, "[ON] first time seen on");
        }
        if (prefs.getLong(BreakPrefs.KEY_ACC_GUARD_LAST_NOTIFIED_AT, 0L) != 0L) {
            prefs.edit().remove(BreakPrefs.KEY_ACC_GUARD_LAST_NOTIFIED_AT).apply();
            AccessibilityGuardNotifier.clear(context);
            Log.i(TAG, "[ON] service is back — reminder cleared");
        }
    }

    private static void recordRestore(SharedPreferences prefs, long now) {
        long windowStart = prefs.getLong(BreakPrefs.KEY_ACC_GUARD_RESTORE_WINDOW_AT, 0L);
        boolean newWindow = AccessibilityGuardPolicy.isWindowOver(
                windowStart, AccessibilityGuardPolicy.RESTORE_WINDOW_MS, now);
        int previous = newWindow ? 0 : prefs.getInt(BreakPrefs.KEY_ACC_GUARD_RESTORE_COUNT, 0);
        prefs.edit()
                .putLong(BreakPrefs.KEY_ACC_GUARD_RESTORE_WINDOW_AT, newWindow ? now : windowStart)
                .putInt(BreakPrefs.KEY_ACC_GUARD_RESTORE_COUNT, previous + 1)
                .apply();
    }

    /** Only counts as a reminder if Android will show it, so a later grant still gets one. */
    private static void remind(Context context, SharedPreferences prefs, long now) {
        if (AccessibilityGuardNotifier.show(context)) {
            prefs.edit().putLong(BreakPrefs.KEY_ACC_GUARD_LAST_NOTIFIED_AT, now).apply();
        }
    }
}
