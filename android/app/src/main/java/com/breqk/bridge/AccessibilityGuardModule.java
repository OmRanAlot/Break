package com.Break.bridge;

import android.util.Log;

import com.Break.accessibility.AccessibilityGuard;
import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.Promise;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.bridge.WritableMap;

/**
 * AccessibilityGuardModule
 * ------------------------
 * JS bridge for the "Keep protection on" toggle. The 5-minute pause before turning it
 * off lives in the UI (DeletionDisablePauseModal), as for deletion prevention.
 *
 * Logging tag: ACC_GUARD, prefix [BRIDGE]
 */
public class AccessibilityGuardModule extends ReactContextBaseJavaModule {

    private static final String TAG = "ACC_GUARD";
    private final ReactApplicationContext reactContext;

    public AccessibilityGuardModule(ReactApplicationContext reactContext) {
        super(reactContext);
        this.reactContext = reactContext;
    }

    @Override
    public String getName() {
        return "AccessibilityGuardModule";
    }

    /** Resolves {enabled, autoTurnOn, setupCommand}. */
    @ReactMethod
    public void getState(Promise promise) {
        try {
            promise.resolve(state());
        } catch (RuntimeException e) {
            Log.w(TAG, "[BRIDGE] getState failed", e);
            promise.reject("GUARD_READ_FAILED", "Could not read this setting. Please retry.", e);
        }
    }

    /** Saves the toggle and resolves the new state. */
    @ReactMethod
    public void setEnabled(boolean enabled, Promise promise) {
        try {
            AccessibilityGuard.setEnabled(reactContext, enabled);
            promise.resolve(state());
        } catch (RuntimeException e) {
            Log.w(TAG, "[BRIDGE] setEnabled failed", e);
            promise.reject("GUARD_SAVE_FAILED", "Could not save this setting. Please retry.", e);
        }
    }

    private WritableMap state() {
        WritableMap map = Arguments.createMap();
        map.putBoolean("enabled", AccessibilityGuard.isEnabled(reactContext));
        map.putBoolean("autoTurnOn", AccessibilityGuard.canTurnItselfOn(reactContext));
        map.putString("setupCommand", AccessibilityGuard.setupCommand(reactContext));
        return map;
    }
}
