package com.Break.accessibility;

import android.Manifest;
import android.app.Application;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import com.Break.ReelsInterventionService;
import com.Break.prefs.BreakPrefs;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Detection, reminders and self turn-on against real preferences and secure settings. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE, application = Application.class)
public class AccessibilityGuardTest {
    private static final String OTHER = "com.other.app/com.other.app.ReaderService";
    private static final long START = 1_760_000_000_000L;
    private static final long MINUTE = 60_000L;
    private static final long DAY = 24 * 60 * MINUTE;
    private Application context;
    private String service;

    @Before public void prepare() {
        context = RuntimeEnvironment.getApplication();
        service = new ComponentName(context, ReelsInterventionService.class).flattenToString();
        BreakPrefs.get(context).edit().clear().putBoolean(BreakPrefs.KEY_MONITORING_ENABLED, true).commit();
        setServices(service);
    }
    private void setServices(String list) {
        Settings.Secure.putString(context.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, list);
    }
    private String services() {
        return Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
    }
    private void grant() {
        Shadows.shadowOf(context).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS);
    }
    private int notifications() {
        return Shadows.shadowOf((NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE)).size();
    }
    private void clearNotifications() {
        ((NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE)).cancelAll();
    }
    private void check(long now) { AccessibilityGuard.check(context, "test", now); }

    @Test public void neverActsBeforeTheServiceHasBeenOn() {
        AccessibilityGuard.setEnabled(context, true, START);
        grant();
        BreakPrefs.get(context).edit().remove(BreakPrefs.KEY_ACC_GUARD_SEEN_ON).commit();
        setServices(OTHER);
        check(START);
        assertEquals(OTHER, services());
        assertEquals(0, notifications());
    }
    @Test public void withoutConsentNothingHappens() {
        check(START);
        setServices("");
        check(START + MINUTE);
        check(START + 3 * DAY);
        assertEquals("", services());
        assertEquals(0, notifications());
    }
    @Test public void turningTheToggleOffRemovesAVisibleReminder() {
        AccessibilityGuard.setEnabled(context, true, START);
        setServices("");
        check(START);
        assertEquals(1, notifications());
        AccessibilityGuard.setEnabled(context, false, START + MINUTE);
        assertEquals(0, notifications());
        AccessibilityGuard.setEnabled(context, true, START + 2 * MINUTE);
        assertEquals("turning it on again starts fresh", 1, notifications());
    }
    @Test public void toggleOnWithoutSetupRemindsDaily() {
        AccessibilityGuard.setEnabled(context, true, START);
        setServices("");
        check(START);
        assertEquals(1, notifications());
        clearNotifications();
        check(START + DAY - 1);
        assertEquals(0, notifications());
        check(START + DAY);
        assertEquals(1, notifications());
    }
    @Test public void turningBackOnClearsTheReminder() {
        AccessibilityGuard.setEnabled(context, true, START);
        setServices("");
        check(START);
        setServices(service);
        check(START + MINUTE);
        assertEquals(0, notifications());
        setServices("");
        check(START + 2 * MINUTE);
        assertEquals("a new turn-off reminds again", 1, notifications());
    }
    @Test public void withSetupTurnsBackOnAndKeepsOtherServices() {
        AccessibilityGuard.setEnabled(context, true, START);
        grant();
        setServices(OTHER);
        check(START);
        assertEquals(OTHER + ":" + service, services());
        assertEquals(1, Settings.Secure.getInt(context.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0));
        assertEquals(0, notifications());
    }
    @Test public void setupAloneIsNotConsent() {
        check(START);
        grant();
        setServices(OTHER);
        check(START);
        assertEquals(OTHER, services());
    }
    @Test public void stopsAfterThreeAttemptsThenRetriesLater() {
        AccessibilityGuard.setEnabled(context, true, START);
        grant();
        for (int i = 0; i < 3; i++) {
            setServices("");
            check(START + i);
            assertEquals(service, services());
            check(START + i);
        }
        setServices("");
        check(START + 4);
        assertEquals("", services());
        assertEquals(1, notifications());
        check(START + 10 * MINUTE);
        assertEquals(service, services());
    }
    @Test public void turningTheToggleOffStopsEverything() {
        AccessibilityGuard.setEnabled(context, true, START);
        grant();
        AccessibilityGuard.setEnabled(context, false, START);
        setServices(OTHER);
        check(START);
        assertEquals(OTHER, services());
    }
    @Test public void doesNothingWhileMonitoringIsSwitchedOff() {
        AccessibilityGuard.setEnabled(context, true, START);
        grant();
        BreakPrefs.get(context).edit().putBoolean(BreakPrefs.KEY_MONITORING_ENABLED, false).commit();
        setServices(OTHER);
        check(START);
        assertEquals(OTHER, services());
        assertEquals(0, notifications());
    }
    @Test public void clockMovedBackDoesNotBlockRemindersOrRetries() {
        assertTrue(AccessibilityGuardPolicy.restoreAllowed(START, 3, START - DAY));
        assertEquals(AccessibilityGuardPolicy.Action.NOTIFY,
                AccessibilityGuardPolicy.decide(false, true, true, false, START, START - DAY));
    }
    @Test public void fallbackOnlyWhileOptedInAndOff() {
        check(START);
        setServices("");
        assertFalse("not opted in", AccessibilityGuard.isFallbackActive(context));
        AccessibilityGuard.setEnabled(context, true, START);
        assertTrue(AccessibilityGuard.isFallbackActive(context));
        setServices(service);
        assertFalse("service is on", AccessibilityGuard.isFallbackActive(context));
        setServices("");
        AccessibilityGuard.setEnabled(context, false, START);
        assertFalse("turned off in Break", AccessibilityGuard.isFallbackActive(context));
    }
    @Test public void fallbackRespectsFreeBreakAndMonitoringSwitch() {
        AccessibilityGuard.setEnabled(context, true, START);
        setServices("");
        BreakPrefs.get(context).edit().putBoolean(BreakPrefs.KEY_FREE_BREAK_ACTIVE, true)
                .putLong(BreakPrefs.KEY_FREE_BREAK_START_TIME, System.currentTimeMillis()).commit();
        assertFalse(AccessibilityGuard.isFallbackActive(context));
        BreakPrefs.get(context).edit().putBoolean(BreakPrefs.KEY_FREE_BREAK_ACTIVE, false).commit();
        assertTrue(AccessibilityGuard.isFallbackActive(context));
        BreakPrefs.get(context).edit().putBoolean(BreakPrefs.KEY_MONITORING_ENABLED, false).commit();
        assertFalse(AccessibilityGuard.isFallbackActive(context));
        assertFalse(AccessibilityGuard.isActive(context));
    }
    @Test public void enablingRecordsConsent() {
        AccessibilityGuard.setEnabled(context, true, START);
        assertTrue(AccessibilityGuard.isEnabled(context));
        assertEquals(START, BreakPrefs.get(context).getLong(BreakPrefs.KEY_ACC_GUARD_CONSENT_AT, 0));
        assertNotNull(BreakPrefs.get(context).getString(BreakPrefs.KEY_ACC_GUARD_CONSENT_VERSION, null));
    }
}
