package com.Break.accessibility;

import android.Manifest;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;

/**
 * AccessibilityRestorer
 * ---------------------
 * Turns Break's accessibility service back on. Android only allows this after the user
 * grants WRITE_SECURE_SETTINGS from a computer, once per install:
 *
 *   adb shell pm grant com.Break android.permission.WRITE_SECURE_SETTINGS
 *
 * Only {@link AccessibilityGuard} calls this, and only while "Keep protection on" is on.
 *
 * Logging tag: ACC_GUARD, prefix [RESTORE]
 */
final class AccessibilityRestorer {

    private static final String TAG = "ACC_GUARD";

    private AccessibilityRestorer() {}

    /** Whether the one-time ADB setup was done. */
    static boolean isSetUp(Context context) {
        return context.checkCallingOrSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Adds Break's service to the enabled list. Other apps' services are kept: replacing
     * the list would switch off things like a screen reader.
     *
     * @return true if the setting was written
     */
    static boolean restore(Context context) {
        try {
            ContentResolver resolver = context.getContentResolver();
            ComponentName service = AccessibilityStatus.serviceName(context);
            String updated = AccessibilityStatus.withService(AccessibilityStatus.readList(context),
                    service.getPackageName(), service.getClassName());
            boolean written = Settings.Secure.putString(
                    resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
                    && Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
            Log.i(TAG, "[RESTORE] written=" + written);
            return written;
        } catch (RuntimeException e) {
            // SecurityException if the grant was revoked; some devices throw others.
            Log.w(TAG, "[RESTORE] failed: " + e.getMessage());
            return false;
        }
    }
}
