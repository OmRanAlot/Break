package com.Break.accessibility;

import android.app.Application;
import android.view.accessibility.AccessibilityNodeInfo;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Page texts below were read from Android 16 and 17. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE, application = Application.class)
public class AccessibilityPageDetectorTest {
    private static final String DESCRIPTION =
            "Monitors Instagram Reels, YouTube Shorts, browser domains, and app launches to help you stay intentional.";

    private static AccessibilityNodeInfo node(String text, String contentDescription) {
        AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain();
        node.setText(text);
        node.setContentDescription(contentDescription);
        return node;
    }
    private static AccessibilityNodeInfo page(AccessibilityNodeInfo... children) {
        AccessibilityNodeInfo root = node(null, null);
        AccessibilityNodeInfo list = node(null, null);
        for (AccessibilityNodeInfo child : children) Shadows.shadowOf(list).addChild(child);
        Shadows.shadowOf(root).addChild(list);
        return root;
    }
    private static boolean matches(AccessibilityNodeInfo root) {
        return AccessibilityPageDetector.containsDescription(root, DESCRIPTION);
    }

    @Test public void matchesBreaksOwnPage() {
        assertTrue(matches(page(node("Use Break", null), node("Break shortcut", null),
                node(DESCRIPTION, "About Break\n\n" + DESCRIPTION))));
    }
    @Test public void matchesInAnyLanguageAndWhenTheTextIsWrapped() {
        assertTrue(matches(page(node("Break verwenden", null),
                node(null, "Info\n\n" + DESCRIPTION.replace("browser domains", "browser\ndomains")))));
    }
    @Test public void ignoresTheListOfServicesAndOtherPages() {
        assertFalse(matches(page(node("Break", null), node("On", null), node("TalkBack", null))));
        assertFalse(matches(page(node("Use TalkBack", null), node("Provides spoken feedback", null))));
        assertFalse(matches(page(node("Turn off Break?", null), node("Keep on", null))));
    }
    @Test public void missingDescriptionNeverMatches() {
        assertFalse(AccessibilityPageDetector.containsDescription(page(node("Break", null)), ""));
        assertFalse(AccessibilityPageDetector.containsDescription(page(node("Break", null)), null));
    }
    @Test public void onlySettingsAppsAreSettings() {
        assertTrue(AccessibilityPageDetector.isSettingsPackage("com.android.settings"));
        assertTrue(AccessibilityPageDetector.isSettingsPackage("com.samsung.accessibility"));
        assertFalse(AccessibilityPageDetector.isSettingsPackage("com.android.settings.intelligence"));
        assertFalse(AccessibilityPageDetector.isSettingsPackage(null));
    }
    @Test public void thingsDrawnOnTopAreNotAnotherScreen() {
        assertTrue(AccessibilityPageDetector.isAnotherScreen("com.android.launcher3", "com.android.launcher3.Launcher"));
        assertTrue(AccessibilityPageDetector.isAnotherScreen("com.Break", "com.Break.MainActivity"));
        assertFalse("Break's own pause",
                AccessibilityPageDetector.isAnotherScreen("com.Break", "android.widget.FrameLayout"));
        assertFalse("notification shade",
                AccessibilityPageDetector.isAnotherScreen("com.android.systemui", "com.android.systemui.Shade"));
        assertFalse("keyboard", AccessibilityPageDetector.isAnotherScreen(
                "com.google.android.inputmethod.latin", "android.inputmethodservice.SoftInputWindow"));
        assertFalse("still in Settings",
                AccessibilityPageDetector.isAnotherScreen("com.android.settings", "com.android.settings.SubSettings"));
        assertFalse(AccessibilityPageDetector.isAnotherScreen("com.example", null));
    }
}
