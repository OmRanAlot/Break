package com.Break;

/*
 * MainActivity
 * ------------
 * Standard ReactActivity host. Launches the foreground monitoring service on start.
 */

import com.facebook.react.ReactActivity;
import com.facebook.react.ReactActivityDelegate;
import com.facebook.react.ReactRootView;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import com.Break.accessibility.AccessibilityGuard;
import com.Break.mode.ModeManager;
import com.Break.monitor.ServiceHelper;
import com.Break.service.BreakVpnService;
import com.Break.monitor.ServiceHelper;

public class MainActivity extends ReactActivity {
    private static final String TAG = "MainActivity";

    /**
     * Returns the name of the main component registered from JavaScript.
     * This is used to schedule rendering of the component.
     */
    @Override
    protected String getMainComponentName() {
        return "Break"; // This should match the "name" in app.json
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Restored after Android killed the process: the task still carries the intent it
        // was first started with. If that was a widget link, opening the app from its icon
        // would jump back into the Browser, so treat a restore as a plain launch.
        if (savedInstanceState != null && Intent.ACTION_VIEW.equals(getIntent().getAction())) {
            Log.d(TAG, "onCreate: restored — dropping the old launch link");
            setIntent(new Intent(Intent.ACTION_MAIN).setClass(this, MainActivity.class));
        }
        // Always null: react-native-screens cannot restore its fragments and throws, which
        // crashed every reopen after Android reclaimed the app in the background (B25).
        // React Native rebuilds its own UI, so there is nothing to lose.
        super.onCreate(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Alarm-free schedule safety net: reconcile scheduled modes whenever the
        // user opens the app, so mode state is correct even if an AlarmManager
        // transition was deferred (Doze / no exact-alarm permission) or lost
        // (force-stop). Idempotent — only acts on an actual window transition.
        ModeManager.applyCurrentScheduleState(this);
        // A force-stop switches accessibility off and stops monitoring; opening Break is
        // the first chance to turn it back on ("Keep protection on").
        AccessibilityGuard.check(this, "app_open");
        // Without accessibility the app stays on the repair screen, and only Home starts
        // monitoring, so the replacement pauses have to be started here.
        if (AccessibilityGuard.isFallbackActive(this)) {
            ServiceHelper.startMonitoringIfReady(this, "app_open");
        }
    }
}
