package com.Break.prefs;

import android.app.Application;
import android.content.Context;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** B24: an app's "Enable" switch must stop its interventions, not just change the label. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE, application = Application.class)
public class BreakPrefsMasterSwitchTest {
    private static final String APP = "com.google.android.youtube";
    private static final String INTERCEPT = BreakPrefs.FEATURE_APP_OPEN_INTERCEPT;
    private static final String REELS = BreakPrefs.FEATURE_REELS_DETECTION;
    private Context context;

    @Before public void prepare() {
        context = RuntimeEnvironment.getApplication();
        BreakPrefs.get(context).edit().clear().commit();
    }
    private static JSONObject policy(Object... pairs) throws Exception {
        JSONObject json = new JSONObject();
        for (int i = 0; i < pairs.length; i += 2) json.put((String) pairs[i], pairs[i + 1]);
        return json;
    }
    private void store(JSONObject base, JSONObject override) throws Exception {
        JSONObject mode = new JSONObject().put("policy_overrides",
                override == null ? new JSONObject() : new JSONObject().put(APP, override));
        BreakPrefs.get(context).edit()
                .putString(BreakPrefs.KEY_APP_POLICIES, new JSONObject().put(APP, base).toString())
                .putString(BreakPrefs.KEY_MODES, new JSONObject().put("study", mode).toString())
                .putString(BreakPrefs.KEY_ACTIVE_MODE, "study").commit();
    }
    private boolean on(String feature) { return BreakPrefs.isFeatureEnabled(context, APP, feature); }

    @Test public void modeSwitchOffStopsEveryFeature() throws Exception {
        store(policy(INTERCEPT, true, REELS, true), policy("enabled", false, INTERCEPT, true));
        assertFalse(on(INTERCEPT));
        assertFalse(on(REELS));
        BreakPrefs.syncBlockedAppsFromPolicies(context);
        assertTrue(BreakPrefs.getBlockedApps(context).isEmpty());
    }
    @Test public void baseSwitchOffStopsFeaturesTheModeDoesNotSet() throws Exception {
        store(policy("enabled", false, INTERCEPT, true, REELS, true), null);
        assertFalse(on(INTERCEPT));
        assertFalse(on(REELS));
    }
    @Test public void modeThatSetsAFeatureWinsOverBaseSwitch() throws Exception {
        store(policy("enabled", false, INTERCEPT, false, REELS, true), policy(INTERCEPT, true));
        assertTrue(on(INTERCEPT));
        assertFalse("not set by the mode, so the base switch applies", on(REELS));
    }
    @Test public void missingSwitchMeansEnabled() throws Exception {
        store(policy(REELS, true), policy(INTERCEPT, true));
        assertTrue(on(INTERCEPT));
        assertTrue(on(REELS));
    }
}
