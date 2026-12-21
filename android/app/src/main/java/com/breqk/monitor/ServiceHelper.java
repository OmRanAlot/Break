package com.Break.monitor;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;
import android.util.Log;

import com.Break.prefs.BreakPrefs;
import com.Break.service.BreakVpnService;

/**
 * ServiceHelper
 * --------------
 * Compatibility helper for starting foreground services across API levels.
 * Replaces the repeated if(SDK >= O) pattern that appeared in 4+ locations.
 *
 * Used by: VPNModule, MainActivity
 *
 * Logging tag: ServiceHelper
 * Filter: adb logcat -s ServiceHelper
 * Prefix: [START_SERVICE]
 */
public final class ServiceHelper {

    private static final String TAG = "ServiceHelper";

    /**
     * Starts a service using startForegroundService on API 26+ or startService below.
     *
     * @param context Application or activity context
     * @param intent  Service intent with action set
     */
    public static void startForegroundServiceCompat(Context context, Intent intent) {
        String action = intent.getAction() != null ? intent.getAction() : "null";
        Log.d(TAG, "[START_SERVICE] Starting service action=" + action + " API=" + Build.VERSION.SDK_INT);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
            Log.d(TAG, "[START_SERVICE] Used startForegroundService (API >= O)");
        } else {
            context.startService(intent);
            Log.d(TAG, "[START_SERVICE] Used startService (API < O)");
        }
    }

    /** Whether the user granted Usage Access. Asks the system, not recent usage data. */
    public static boolean hasUsageAccess(Context context) {
        AppOpsManager ops = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        return ops != null && ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), context.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    /**
     * Whether monitoring may start without the user present. AppUsageMonitor opens a
     * settings screen when a permission is missing, so background starts check first.
     */
    public static boolean canMonitor(Context context) {
        boolean enabled = BreakPrefs.get(context).getBoolean(BreakPrefs.KEY_MONITORING_ENABLED, true);
        boolean usage = hasUsageAccess(context);
        boolean overlay = Settings.canDrawOverlays(context);
        Log.d(TAG, "[CAN_MONITOR] enabled=" + enabled + " usage=" + usage + " overlay=" + overlay);
        return enabled && usage && overlay;
    }

    /**
     * Starts background monitoring if it is switched on and permitted. Never throws.
     *
     * @return true if the service start was accepted
     */
    public static boolean startMonitoringIfReady(Context context, String reason) {
        if (!canMonitor(context)) {
            Log.i(TAG, "[RESUME] not starting monitoring, reason=" + reason);
            return false;
        }
        try {
            startForegroundServiceCompat(context,
                    new Intent(context, BreakVpnService.class).setAction("START_MONITORING"));
            Log.i(TAG, "[RESUME] monitoring started, reason=" + reason);
            return true;
        } catch (RuntimeException e) {
            // Android can refuse background service starts; opening Break starts it again.
            Log.w(TAG, "[RESUME] start refused, reason=" + reason, e);
            return false;
        }
    }

    // Prevent instantiation
    private ServiceHelper() {}
}
