package com.Break.accessibility;

import org.junit.Test;
import static org.junit.Assert.*;

/** String rules for Android's colon-separated list of enabled accessibility services. */
public class AccessibilityStatusTest {
    private static final String PKG = "com.Break";
    private static final String CLS = "com.Break.ReelsInterventionService";
    private static final String BREAK = PKG + "/" + CLS;
    private static final String OTHER = "com.other.app/com.other.app.ReaderService";

    @Test public void findsServiceAloneOrAmongOthers() {
        assertTrue(AccessibilityStatus.contains(BREAK, PKG, CLS));
        assertTrue(AccessibilityStatus.contains(OTHER + ":" + BREAK, PKG, CLS));
    }
    @Test public void findsShortClassForm() {
        assertTrue(AccessibilityStatus.contains(PKG + "/.ReelsInterventionService", PKG, CLS));
    }
    @Test public void missingWhenListIsNullEmptyOrOnlyOthers() {
        assertFalse(AccessibilityStatus.contains(null, PKG, CLS));
        assertFalse(AccessibilityStatus.contains("", PKG, CLS));
        assertFalse(AccessibilityStatus.contains(OTHER, PKG, CLS));
    }
    @Test public void similarPackageNameIsNotBreak() {
        assertFalse(AccessibilityStatus.contains("com.Breakfast/com.Break.ReelsInterventionService", PKG, CLS));
        assertFalse(AccessibilityStatus.contains(BREAK + "Old", PKG, CLS));
    }
    @Test public void addKeepsOtherServices() {
        assertEquals(OTHER + ":" + BREAK, AccessibilityStatus.withService(OTHER, PKG, CLS));
    }
    @Test public void addToEmptyListHasNoSeparator() {
        assertEquals(BREAK, AccessibilityStatus.withService(null, PKG, CLS));
        assertEquals(BREAK, AccessibilityStatus.withService("", PKG, CLS));
    }
    @Test public void addIsANoOpWhenAlreadyListed() {
        assertEquals(BREAK + ":" + OTHER, AccessibilityStatus.withService(BREAK + ":" + OTHER, PKG, CLS));
    }
}
