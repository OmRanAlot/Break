package com.Break.monitor;

import android.app.AppOpsManager;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.os.Process;
import com.Break.mode.ModeSchedulerReceiver;
import com.Break.prefs.BreakPrefs;
import com.Break.service.BreakVpnService;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSettings;
import static org.junit.Assert.*;

/** Monitoring must come back by itself after a reboot or when Android restarts the service. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE, application = Application.class)
public class MonitoringRestartTest {
    private TestContext context;

    private static final class TestContext extends ContextWrapper {
        final List<String> actions = new ArrayList<>();
        boolean rejectStart;
        TestContext(Context base) { super(base); }
        @Override public ComponentName startForegroundService(Intent intent) {
            if (rejectStart) throw new IllegalStateException("Start rejected");
            actions.add(intent.getAction());
            return intent.getComponent();
        }
    }

    @Before public void prepare() {
        context = new TestContext(RuntimeEnvironment.getApplication());
        BreakPrefs.get(context).edit().clear().putBoolean(BreakPrefs.KEY_MONITORING_ENABLED, true).commit();
        ShadowSettings.setCanDrawOverlays(true);
        setUsageAccess(AppOpsManager.MODE_ALLOWED);
    }
    private void setUsageAccess(int mode) {
        AppOpsManager ops = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        Shadows.shadowOf(ops).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.getPackageName(), mode);
    }
    private boolean startedAfterBoot() {
        new ModeSchedulerReceiver().onReceive(context, new Intent(Intent.ACTION_BOOT_COMPLETED));
        return context.actions.contains("START_MONITORING");
    }
    private static boolean isMonitoring(BreakVpnService service) throws Exception {
        Field monitor = BreakVpnService.class.getDeclaredField("monitor");
        monitor.setAccessible(true);
        Object instance = monitor.get(service);
        Field active = AppUsageMonitor.class.getDeclaredField("isMonitoring");
        active.setAccessible(true);
        return instance != null && active.getBoolean(instance);
    }

    @Test public void bootStartsMonitoring() { assertTrue(startedAfterBoot()); }

    @Test public void bootRespectsMonitoringSwitchedOff() {
        BreakPrefs.get(context).edit().putBoolean(BreakPrefs.KEY_MONITORING_ENABLED, false).commit();
        assertFalse(startedAfterBoot());
    }
    @Test public void bootWithoutPermissionsDoesNotStart() {
        ShadowSettings.setCanDrawOverlays(false);
        assertFalse(startedAfterBoot());
        ShadowSettings.setCanDrawOverlays(true);
        setUsageAccess(AppOpsManager.MODE_IGNORED);
        assertFalse(startedAfterBoot());
    }
    @Test public void bootSurvivesARejectedStart() {
        context.rejectStart = true;
        assertFalse(startedAfterBoot());
    }
    @Test public void systemRestartResumesMonitoring() throws Exception {
        BreakVpnService service = Robolectric.buildService(BreakVpnService.class).create().get();
        assertFalse(isMonitoring(service));
        service.onStartCommand(null, 0, 1);
        assertTrue(isMonitoring(service));
    }
    @Test public void systemRestartRespectsMonitoringSwitchedOff() throws Exception {
        BreakPrefs.get(context).edit().putBoolean(BreakPrefs.KEY_MONITORING_ENABLED, false).commit();
        BreakVpnService service = Robolectric.buildService(BreakVpnService.class).create().get();
        service.onStartCommand(null, 0, 1);
        assertFalse(isMonitoring(service));
    }
}
