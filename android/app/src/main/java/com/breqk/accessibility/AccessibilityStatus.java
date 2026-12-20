package com.Break.accessibility;

import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.util.Log;

import com.Break.ReelsInterventionService;

/**
 * AccessibilityStatus
 * -------------------
 * The one place that answers "is Break's accessibility service switched on?".
 *
 * Android stores enabled services as a colon-separated list of "package/class"
 * entries. The string rules are pure so they can be unit-tested on the JVM.
 *
 * Logging tag: ACC_GUARD
 */
public final class AccessibilityStatus {

    private static final String TAG = "ACC_GUARD";
    private static final String SEPARATOR = ":";

    private AccessibilityStatus() {}

    /** True when Break's service is in the system's enabled list. Needs no permission. */
    public static boolean isEnabled(Context context) {
        try {
            ComponentName service = serviceName(context);
            return contains(readList(context), service.getPackageName(), service.getClassName());
        } catch (RuntimeException e) {
            Log.w(TAG, "[STATUS] could not read enabled services: " + e.getMessage());
            return false;
        }
    }

    static ComponentName serviceName(Context context) {
        return new ComponentName(context, ReelsInterventionService.class);
    }

    static String readList(Context context) {
        return Settings.Secure.getString(
                context.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
    }

    /** Whether {@code list} holds exactly this service, in full or short ("pkg/.Class") form. */
    static boolean contains(String list, String packageName, String className) {
        if (list == null || list.isEmpty()) return false;
        String fullName = packageName + "/" + className;
        String shortName = className.startsWith(packageName + ".")
                ? packageName + "/" + className.substring(packageName.length())
                : fullName;
        for (String entry : list.split(SEPARATOR)) {
            if (entry.equalsIgnoreCase(fullName) || entry.equalsIgnoreCase(shortName)) return true;
        }
        return false;
    }

    /** Returns {@code list} with this service added. Every other service is kept. */
    static String withService(String list, String packageName, String className) {
        if (contains(list, packageName, className)) return list;
        String fullName = packageName + "/" + className;
        return list == null || list.isEmpty() ? fullName : list + SEPARATOR + fullName;
    }
}
