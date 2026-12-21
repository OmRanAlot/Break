package com.Break.accessibility;

import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import com.Break.shortform.FrameworkClassFilter;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * AccessibilityPageDetector
 * -------------------------
 * Recognises Break's own page in Android's accessibility settings, where its service is
 * switched off.
 *
 * The page shows the service description from Break's own resources. That text does not
 * depend on the phone's language, and the list of all services does not show it, so other
 * apps' pages and the list never match. Checked on Android 16 and 17.
 *
 * Logging: none.
 */
final class AccessibilityPageDetector {

    /** Samsung keeps its accessibility pages in a separate app. */
    private static final String[] SETTINGS_PACKAGES = {
            "com.android.settings",
            "com.samsung.accessibility",
    };
    private static final String SYSTEM_UI = "com.android.systemui";
    private static final String KEYBOARD_CLASS_PREFIX = "android.inputmethodservice.";

    /** Upper bound on nodes read per window, for very long settings pages. */
    private static final int MAX_NODES = 400;

    private AccessibilityPageDetector() {}

    static boolean isSettingsPackage(CharSequence packageName) {
        if (packageName == null) return false;
        for (String settings : SETTINGS_PACKAGES) {
            if (settings.contentEquals(packageName)) return true;
        }
        return false;
    }

    /**
     * Whether a window change means another app's screen opened, as opposed to something
     * drawn on top: the notification shade, a keyboard, a dialog or Break's own pause.
     */
    static boolean isAnotherScreen(String packageName, CharSequence className) {
        if (className == null || className.length() == 0) return false;
        String name = className.toString();
        return !isSettingsPackage(packageName)
                && !SYSTEM_UI.equals(packageName)
                && !name.startsWith(KEYBOARD_CLASS_PREFIX)
                && !FrameworkClassFilter.isFrameworkClass(name);
    }

    /** Whether any visible settings window shows Break's page. */
    static boolean isPageVisible(List<AccessibilityWindowInfo> windows, String description) {
        if (windows == null) return false;
        for (AccessibilityWindowInfo window : windows) {
            AccessibilityNodeInfo root = window == null ? null : window.getRoot();
            if (root == null) continue;
            boolean found = isSettingsPackage(root.getPackageName())
                    && containsDescription(root, description);
            root.recycle();
            if (found) return true;
        }
        return false;
    }

    /** Bounded breadth-first search. The caller keeps ownership of {@code root}. */
    static boolean containsDescription(AccessibilityNodeInfo root, String description) {
        String wanted = normalize(description);
        if (wanted.isEmpty()) return false;
        Deque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        boolean found = false;
        int visited = 0;
        while (!queue.isEmpty()) {
            AccessibilityNodeInfo node = queue.poll();
            // Keep draining after a match or the limit, so every node is recycled.
            if (!found && visited++ < MAX_NODES) {
                found = normalize(node.getText()).contains(wanted)
                        || normalize(node.getContentDescription()).contains(wanted);
                for (int i = 0; !found && i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) queue.add(child);
                }
            }
            if (node != root) node.recycle();
        }
        return found;
    }

    /** Settings may re-wrap the text, so compare without case or line breaks. */
    private static String normalize(CharSequence text) {
        return text == null ? ""
                : text.toString().trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
