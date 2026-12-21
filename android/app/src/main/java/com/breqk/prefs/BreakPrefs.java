package com.Break.prefs;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import com.Break.service.BreakVpnService;
import com.Break.monitor.ServiceHelper;
import com.Break.uninstall.PhraseDisableGate;
import com.Break.uninstall.UninstallPhrase;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * BreakPrefs
 * -----------
 * Centralized SharedPreferences constants and accessor for the Break_prefs
 * file.
 * All preference keys used across the app are defined here as constants to
 * prevent typo-induced bugs and make key discovery trivial.
 *
 * Usage:
 * SharedPreferences prefs = BreakPrefs.get(context);
 * Set<String> blocked = BreakPrefs.getBlockedApps(context);
 *
 * Logging: No logging — this is a constants/utility-only class.
 */
public final class BreakPrefs {
    public static final String KEY_ONBOARDING_STATE = "onboarding_state";
    /** Per-app master switch inside a policy object (AppDetail "Enable"). */
    public static final String POLICY_ENABLED = "enabled";

    // ── Preferences file name ────────────────────────────────────────────────
    public static final String PREFS_NAME = "Break_prefs";

    // ── Key constants ────────────────────────────────────────────────────────
    // Blocked apps & monitoring
    public static final String KEY_BLOCKED_APPS = "blocked_apps";
    public static final String KEY_MONITORING_ENABLED = "monitoring_enabled";

    // Instagram redirect
    public static final String KEY_REDIRECT_INSTAGRAM = "redirect_instagram_to_browser";

    // Overlay / delay settings
    public static final String KEY_DELAY_MESSAGE = "delay_message";
    public static final String KEY_DELAY_TIME_SECONDS = "delay_time_seconds";
    public static final String KEY_POPUP_DELAY_MINUTES = "popup_delay_minutes";

    // Recurring overlay (per-mode "nag" setting, lives inside a mode's
    // setting_overrides). When the active mode enables it, the intercept overlay
    // re-shows on a fixed interval while a mode-intercepted app stays foreground.
    public static final String KEY_RECURRING_OVERLAY = "recurring_overlay";
    public static final String KEY_OVERLAY_INTERVAL_SECONDS = "overlay_interval_seconds";
    /** Default gap between recurring overlay re-shows: 5 seconds. */
    public static final int DEFAULT_OVERLAY_INTERVAL_SECONDS = 5;

    // Scroll threshold (Reels intervention)
    public static final String KEY_SCROLL_THRESHOLD = "scroll_threshold";

    // Scroll budget configuration
    public static final String KEY_SCROLL_ALLOWANCE_MINUTES = "scroll_allowance_minutes";
    public static final String KEY_SCROLL_WINDOW_MINUTES = "scroll_window_minutes";

    // Scroll budget runtime state (written by ReelsInterventionService)
    public static final String KEY_SCROLL_TIME_USED_MS = "scroll_time_used_ms";
    public static final String KEY_SCROLL_WINDOW_START_TIME = "scroll_window_start_time";
    public static final String KEY_SCROLL_BUDGET_EXHAUSTED_AT = "scroll_budget_exhausted_at";

    // Reels state detection (written by ReelsInterventionService)
    public static final String KEY_IS_IN_REELS = "is_in_reels";
    public static final String KEY_IS_IN_REELS_TIMESTAMP = "is_in_reels_timestamp";
    public static final String KEY_IS_IN_REELS_PACKAGE = "is_in_reels_package";

    // Free break — one-time 20-min daily suspension of all Reels/Shorts
    // interventions
    public static final String KEY_FREE_BREAK_ENABLED = "free_break_enabled";
    public static final String KEY_FREE_BREAK_ACTIVE = "free_break_active";
    public static final String KEY_FREE_BREAK_START_TIME = "free_break_start_time";
    public static final String KEY_FREE_BREAK_LAST_USED_DATE = "free_break_last_used_date";
    /** Fixed duration for the free break: 20 minutes in milliseconds. */
    public static final long FREE_BREAK_DURATION_MS = 20 * 60 * 1000L;

    // ── Per-app feature policies ───────────────────────────────────────────
    // JSON map: { "com.instagram.android": { "app_open_intercept": true, ... }, ...
    // }
    public static final String KEY_APP_POLICIES = "app_policies";

    /**
     * Per-app intercept overlay customization.
     * JSON: { "com.instagram.android": { "message": "...", "delay_secs": 15, "popup_delay_min": 10 }, ... }
     * Integer.MAX_VALUE for popup_delay_min means "show once per open".
     */
    public static final String KEY_INTERCEPT_SETTINGS = "intercept_settings";

    // ── Modes ────────────────────────────────────────────────────────────────
    // JSON map of mode definitions: { "study": { "name": "Study Mode", ... }, ... }
    public static final String KEY_MODES = "Break_modes";
    // Currently active mode ID (null/empty = no mode active)
    public static final String KEY_ACTIVE_MODE = "active_mode";
    // How the mode was activated: "manual" or "schedule"
    public static final String KEY_ACTIVE_MODE_SOURCE = "active_mode_source";
    // Global on/off for mode start/end + persistent notifications (default true).
    // When false, ModeNotifier suppresses every mode-related notification.
    public static final String KEY_MODE_NOTIFS_ENABLED = "mode_notifs_enabled";
    // Per-mode setting (inside a mode's setting_overrides): show an ongoing
    // (non-dismissible) notification the whole time that mode is active.
    public static final String MODE_PERSISTENT_NOTIFICATION = "persistent_notification";

    // ── Feature flag keys (used inside per-app policy objects) ───────────────
    public static final String FEATURE_APP_OPEN_INTERCEPT = "app_open_intercept";
    public static final String FEATURE_REELS_DETECTION = "reels_detection";
    public static final String FEATURE_SCROLL_BUDGET = "scroll_budget";
    public static final String FEATURE_FREE_BREAK = "free_break";

    // ── AppEventRouter feature flags (used by LaunchInterceptor + ContentFilter)
    // ──
    /**
     * Whether short-form content (Reels / Shorts / FYP) should be ejected via
     * GLOBAL_ACTION_BACK.
     */
    public static final String FEATURE_BLOCK_SHORT_FORM = "block_short_form";
    /**
     * Whether a 15-second mindfulness overlay should appear on fresh app launch.
     */
    public static final String FEATURE_LAUNCH_POPUP = "launch_popup";

    /**
     * SharedPreferences key prefix for LaunchInterceptor debounce timestamps.
     * Full key = KEY_LAUNCH_LAST_FOREGROUND + packageName
     * Example: "launch_last_foreground_com.instagram.android"
     * Stores the System.currentTimeMillis() of the last time the overlay was
     * dismissed
     * (or the app was last foregrounded during an active session).
     */
    public static final String KEY_LAUNCH_LAST_FOREGROUND = "launch_last_foreground_";

    private static final String TAG = "BreakPrefs";

    // Widget cache keys (also defined in WidgetPrefs; aligned here for
    // discoverability)
    public static final String KEY_WIDGET_FOCUS_SCORE = "widget_focus_score";
    public static final String KEY_WIDGET_TIME_SAVED_MIN = "widget_time_saved_min";
    public static final String KEY_WIDGET_APPS_BLOCKED = "widget_apps_blocked";
    public static final String KEY_WIDGET_MONITORING_ENABLED = "widget_monitoring_enabled";
    public static final String KEY_WIDGET_UPDATED_AT = "widget_updated_at";

    // Home feed post limit (Instagram home feed scroll counter)
    public static final String KEY_HOME_FEED_POST_LIMIT = "home_feed_post_limit";

    // Browser content filter — whether ReelsInterventionService redirects blocked domains
    public static final String KEY_CONTENT_FILTER_ENABLED = "content_filter_enabled";

    // ── Mindful Viewing Coach (YouTube launch gate) ───────────────────────────
    // On-device coach: at YouTube launch the user waits the intercept delay, then
    // types why they're opening the app. A deterministic engine
    // (com.Break.coach.VerdictEngine) returns approve/probe/challenge; the message
    // is phrased on-device. These keys hold the coach's config + session state.
    /** Friction level: "chill" | "balanced" | "strict". Read via {@link Mode}. */
    public static final String KEY_COACH_MODE = "coach_mode";
    /** Master toggle for the YouTube viewing coach (default ON). */
    public static final String KEY_COACH_ENABLED = "coach_enabled";
    /** Epoch ms when the current YouTube viewing session began (0 = none). */
    public static final String KEY_COACH_SESSION_START = "coach_session_start";
    /** Videos opened in the current session (incremented on player transitions). */
    public static final String KEY_COACH_VIDEOS_WATCHED = "coach_videos_watched";
    /** Epoch ms YouTube was last seen foreground — drives session boundary. */
    public static final String KEY_COACH_LAST_YT_FOREGROUND = "coach_last_yt_foreground";
    /** True once the coach overlay has run for the current session (show-once). */
    public static final String KEY_COACH_SHOWN_FOR_SESSION = "coach_shown_for_session";
    /** Times the user pushed past a probe/challenge today (resets at midnight). */
    public static final String KEY_COACH_OVERRIDES_TODAY = "coach_overrides_today";
    /** "yyyy-MM-dd" the override counter belongs to; rolls the counter on change. */
    public static final String KEY_COACH_OVERRIDES_DATE = "coach_overrides_date";
    /** True while the coach overlay is currently attached (read across processes). */
    public static final String KEY_COACH_OVERLAY_VISIBLE = "coach_overlay_visible";
    /** Epoch ms the coach overlay was last actually shown — drives the re-show cooldown. */
    public static final String KEY_COACH_LAST_SHOWN_AT = "coach_last_shown_at";

    /** A gap this long with YouTube not foregrounded starts a fresh session. */
    public static final long COACH_SESSION_GAP_MS = 30L * 60 * 1000;
    /**
     * Minimum gap since YouTube was last foreground for a WINDOW_STATE_CHANGED event
     * to count as a genuine (re)launch rather than YouTube's own internal window churn.
     * YouTube's internal transitions fire back-to-back within a few hundred ms; a real
     * return from elsewhere (Home, another app, screen off) always exceeds this.
     */
    public static final long COACH_RELAUNCH_GAP_MS = 1500L;
    /**
     * Minimum time between two coach overlay *shows*, so a single launch that emits
     * several WINDOW_STATE_CHANGED events cannot double-fire the overlay. Independent
     * of {@link #COACH_RELAUNCH_GAP_MS}, which decides whether an event is a launch.
     */
    public static final long COACH_RESHOW_COOLDOWN_MS = 60_000L;
    /**
     * Grace window AppUsageMonitor waits, once YouTube is foreground and blocked, for
     * the coach to actually show before falling back to the ordinary delay overlay.
     * Defense in depth: guarantees YouTube is never left with zero interception if the
     * coach fails to fire.
     */
    public static final long COACH_FALLBACK_GRACE_MS = 4000L;
    /** Default friction level when the user has not chosen one. */
    public static final String DEFAULT_COACH_MODE = "balanced";

    // ── Uninstall Lock ────────────────────────────────────────────────────────
    // Opt-in 24-hour cooldown before Break can be uninstalled. Plan:
    // .claude/plan/24h-delete-lock.md
    // CRITICAL: NEVER include any of these keys in a "reset to defaults" routine —
    // wiping them while a delete request is active would let the user bypass the
    // wait.
    public static final String KEY_UNINSTALL_LOCK_ENABLED = "uninstall_lock_enabled";
    public static final String KEY_UNINSTALL_LOCK_CONSENT_VERSION = "uninstall_lock_consent_version";
    public static final String KEY_UNINSTALL_LOCK_CONSENT_AT = "uninstall_lock_consent_at";

    // Optional typed-phrase confirmation after the 60s uninstall pause.
    // Default OFF. Phrase is local-only and must NEVER be logged.
    // Like the keys above, never include these in a "reset to defaults" routine.
    public static final String KEY_UNINSTALL_PHRASE_ENABLED = "uninstall_phrase_enabled";
    public static final String KEY_UNINSTALL_PHRASE = "uninstall_phrase";
    // Epoch ms of the first "turn off" attempt; drives the 1h wait + 15min window
    // (see PhraseDisableGate). Never wipe in a reset-to-defaults routine.
    public static final String KEY_UNINSTALL_PHRASE_DISABLE_REQUEST_AT = "uninstall_phrase_disable_request_at";
    // Epoch ms of the first "change phrase" attempt; drives the same 1h wait + 15min
    // window (see PhraseDisableGate). Never wipe in a reset-to-defaults routine.
    public static final String KEY_UNINSTALL_PHRASE_CHANGE_REQUEST_AT = "uninstall_phrase_change_request_at";

    // Twin-clock state for tamper detection (see UninstallLockManager).
    // request_at_wall = System.currentTimeMillis() captured at requestDelete()
    // request_at_boot = SystemClock.elapsedRealtime() captured at requestDelete()
    // boot_id = approximate boot wall-time; lets us detect a reboot
    // expires_at = wall-clock target (request_at_wall + 24h)
    public static final String KEY_DELETE_REQUEST_AT_WALL = "delete_request_at_wall";
    public static final String KEY_DELETE_REQUEST_AT_BOOT = "delete_request_at_boot";
    public static final String KEY_DELETE_REQUEST_EXPIRES_AT = "delete_request_expires_at";
    public static final String KEY_DELETE_REQUEST_BOOT_ID = "delete_request_boot_id";

    public static final long UNINSTALL_LOCK_DURATION_MS = 60_000L; // 60-second pause before Keep/Delete appear
    public static final String UNINSTALL_LOCK_CONSENT_VERSION_CURRENT = "2026-05-12-v1";

    // ── Configuration Cooldown ("Commitment Lock") ─────────────────────────────
    // A user-chosen delay that gates ANY loosening of scroll-budget / per-app /
    // monitoring / delay settings. Tightening changes apply instantly; loosening
    // changes are queued and only take effect after the cooldown elapses. This is
    // a deliberate friction device so an impulsive user cannot instantly disable
    // their own protections. See com.Break.cooldown.CooldownManager.
    // CRITICAL: never wipe KEY_PENDING_CHANGES / KEY_CONFIG_COOLDOWN_MS in a
    // "reset to defaults" routine — doing so would discard queued loosenings and
    // shortcut the wait.
    public static final String KEY_CONFIG_COOLDOWN_MS = "config_cooldown_ms";
    public static final String KEY_PENDING_CHANGES = "pending_config_changes";
    public static final String KEY_COOLDOWN_ONBOARDED = "config_cooldown_onboarded";

    /** Default cooldown: 48 hours. */
    public static final long DEFAULT_CONFIG_COOLDOWN_MS = 48L * 60 * 60 * 1000;
    /** Minimum cooldown the onboarding adjuster allows: 24 hours. */
    public static final long MIN_CONFIG_COOLDOWN_MS = 24L * 60 * 60 * 1000;
    /** Maximum cooldown the onboarding adjuster allows: 7 days (1 week). */
    public static final long MAX_CONFIG_COOLDOWN_MS = 7L * 24 * 60 * 60 * 1000;

    // ── Keep protection on (accessibility guard) ───────────────────────────────
    // Opt-in (default OFF). Responds when Break's accessibility service is switched off.
    // See com.Break.accessibility.AccessibilityGuard. Times are epoch ms.
    public static final String KEY_ACC_GUARD_ENABLED = "acc_guard_enabled";
    public static final String KEY_ACC_GUARD_CONSENT_VERSION = "acc_guard_consent_version";
    public static final String KEY_ACC_GUARD_CONSENT_AT = "acc_guard_consent_at";
    /** True once the service has been on, so first-time setup is never treated as a turn-off. */
    public static final String KEY_ACC_GUARD_SEEN_ON = "acc_guard_seen_on";
    /** Last reminder for the current turn-off; absent while the service is on. */
    public static final String KEY_ACC_GUARD_LAST_NOTIFIED_AT = "acc_guard_last_notified_at";
    /** Start of the current self turn-on window, and how many were made in it. */
    public static final String KEY_ACC_GUARD_RESTORE_WINDOW_AT = "acc_guard_restore_window_at";
    public static final String KEY_ACC_GUARD_RESTORE_COUNT = "acc_guard_restore_count";
    /** Change when the text in KeepProtectionInfoModal.js changes meaning. */
    public static final String ACC_GUARD_CONSENT_VERSION_CURRENT = "2026-12-20-v2";

    // ── Settings Change Lock ───────────────────────────────────────────────────
    // Opt-in (default OFF, like the uninstall lock). When enabled, each settings
    // SCOPE — "global" (the Customize screen) or a per-app package name — locks for
    // a user-chosen duration after the user edits it and leaves the screen. While a
    // scope is locked, that screen is read-only and shows a countdown. Scopes are
    // INDEPENDENT: editing the global settings never starts a per-app scope's timer.
    //
    // Model: ONE timestamp per scope (no pending queue, no promotion alarm). A scope
    // is locked iff (enabled && now < lockUntil[scope]). See com.Break.lock.SettingsLockManager.
    // CRITICAL: never wipe KEY_SETTINGS_LOCK_UNTIL in a "reset to defaults" routine —
    // doing so would shortcut an active wait.
    public static final String KEY_SETTINGS_LOCK_ENABLED = "settings_lock_enabled";
    public static final String KEY_SETTINGS_LOCK_DURATION_MS = "settings_lock_duration_ms";
    public static final String KEY_SETTINGS_LOCK_UNTIL = "settings_lock_until"; // JSON {scope: epochMs}

    /** Default lock length when the user first enables the feature: 24 hours. */
    public static final long DEFAULT_SETTINGS_LOCK_MS = 24L * 60 * 60 * 1000;
    /** Minimum lock length the duration picker allows: 24 hours. */
    public static final long MIN_SETTINGS_LOCK_MS = 24L * 60 * 60 * 1000;
    /** Maximum lock length the duration picker allows: 7 days (1 week). */
    public static final long MAX_SETTINGS_LOCK_MS = 7L * 24 * 60 * 60 * 1000;

    // ── Settings Lock grace (legacy, unused) ──────────────────────────────────
    // Re-arm is removed. The key is kept for SharedPreferences compatibility;
    // SettingsLockManager.getGraceMs always returns 0 regardless of the stored
    // value. DEFAULT is 0 so any fresh install or cleared storage starts correct.
    public static final String KEY_SETTINGS_LOCK_GRACE_MS = "settings_lock_grace_ms";

    /** Always 0 — re-arm is removed. */
    public static final long DEFAULT_SETTINGS_LOCK_GRACE_MS = 0L;
    /** Unused — kept to avoid breaking any residual references. */
    public static final long MAX_SETTINGS_LOCK_GRACE_MS = 24L * 60 * 60 * 1000;

    // ── Content Filter double-safe disable ─────────────────────────────────────
    // Opt-in two-layer protection for the browser content filter.
    //
    // Layer 1 — Double-safe toggle:
    //   Turning it OFF is instant but starts a mandatory wait equal to the
    //   Settings Change Lock duration. Filter stays ON during the wait.
    //   KEY_CF_PENDING_DISABLE_AT = epoch-ms when the layer was turned off.
    //   KEY_CF_PENDING_READY_AT   = epoch-ms when the filter disable is allowed.
    //
    // Layer 2 — Content filter switch:
    //   Only disableable after the wait (state = LAYER_OFF_READY). Disabling
    //   stamps KEY_CF_AUTO_ON_AT = now + CF_AUTO_ON_MS (12h). The filter re-
    //   enables lazily on the next ContentFilterGuard.getState() call.
    //
    // CRITICAL: never wipe these keys in a "reset to defaults" routine — doing
    // so would shortcut (or spuriously restart) an active wait/auto-on timer.
    public static final String KEY_CF_DOUBLE_SAFE_ENABLED = "content_filter_double_safe_enabled";
    public static final String KEY_CF_PENDING_DISABLE_AT  = "content_filter_pending_disable_at";
    public static final String KEY_CF_PENDING_READY_AT    = "content_filter_pending_ready_at";
    public static final String KEY_CF_AUTO_ON_AT          = "content_filter_auto_on_at";

    /** How long the content filter stays off before auto-reenabling: 12 hours. */
    public static final long CF_AUTO_ON_MS = 12L * 60 * 60 * 1000;

    /** @deprecated No longer used — confirm window removed. Kept for compile compat. */
    @Deprecated
    public static final long CF_INTERNAL_CONFIRM_WINDOW_MS = 4L * 60 * 60 * 1000;

    // ── Default values ───────────────────────────────────────────────────────
    public static final int DEFAULT_DELAY_TIME_SECONDS = 15;
    public static final int DEFAULT_POPUP_DELAY_MINUTES = 10;
    /** Sentinel for "show once per app open, never re-show on a timer". */
    public static final int POPUP_DELAY_ONCE_SENTINEL = Integer.MAX_VALUE;
    public static final int DEFAULT_SCROLL_THRESHOLD = 4;
    public static final int DEFAULT_SCROLL_ALLOWANCE_MINUTES = 5;
    public static final int DEFAULT_HOME_FEED_POST_LIMIT = 30;
    public static final int DEFAULT_SCROLL_WINDOW_MINUTES = 60;

    // ── Scroll budget persistence bounds ─────────────────────────────────────
    // Must cover every value the Customize steppers can produce (allowance 0–15,
    // window 45–240). Previously the persist path clamped to 1–30 / 15–120, so a
    // 0m allowance or a >120m window silently snapped back on the next reload.
    public static final int MIN_SCROLL_ALLOWANCE_MINUTES = 0;
    public static final int MAX_SCROLL_ALLOWANCE_MINUTES = 30;
    public static final int MIN_SCROLL_WINDOW_MINUTES = 15;
    public static final int MAX_SCROLL_WINDOW_MINUTES = 240;

    /**
     * Mode JSON key holding per-app forced-pause durations:
     * {@code {"app_delay_overrides": {"com.instagram.android": 30, ...}}}.
     * Written by AppDetail (via activeModeSettings.js) so each app keeps its own
     * delay inside a mode instead of every app sharing one mode-wide value.
     */
    public static final String MODE_APP_DELAY_OVERRIDES = "app_delay_overrides";

    /** Clamps a scroll allowance to the persisted range. */
    public static int clampScrollAllowance(int minutes) {
        return Math.max(MIN_SCROLL_ALLOWANCE_MINUTES, Math.min(MAX_SCROLL_ALLOWANCE_MINUTES, minutes));
    }

    /** Clamps a scroll window to the persisted range. */
    public static int clampScrollWindow(int minutes) {
        return Math.max(MIN_SCROLL_WINDOW_MINUTES, Math.min(MAX_SCROLL_WINDOW_MINUTES, minutes));
    }

    // ── Accessor ─────────────────────────────────────────────────────────────

    /**
     * Returns the SharedPreferences instance for Break_prefs.
     * Android caches SharedPreferences internally so calling this repeatedly is
     * cheap.
     */
    public static SharedPreferences get(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Returns a defensive copy of the blocked apps set.
     * Android documentation warns that getStringSet() returns the internal backing
     * set
     * which must not be modified. This method always returns a safe copy.
     *
     * @return New HashSet containing blocked package names; never null.
     */
    public static Set<String> getBlockedApps(Context context) {
        Set<String> raw = get(context).getStringSet(KEY_BLOCKED_APPS, new HashSet<>());
        return new HashSet<>(raw != null ? raw : new HashSet<>());
    }

    // ── Per-App Policy helpers ─────────────────────────────────────────────

    /**
     * Parses the app_policies JSON from SharedPreferences.
     * Returns a map of packageName → { featureKey → enabled }.
     * On parse error or missing key, returns an empty map.
     *
     * Logging: [POLICY]
     */
    public static Map<String, Map<String, Boolean>> getAppPolicies(Context context) {
        String json = get(context).getString(KEY_APP_POLICIES, "");
        Map<String, Map<String, Boolean>> result = new HashMap<>();
        if (json == null || json.isEmpty())
            return result;
        try {
            JSONObject root = new JSONObject(json);
            Iterator<String> pkgs = root.keys();
            while (pkgs.hasNext()) {
                String pkg = pkgs.next();
                JSONObject features = root.getJSONObject(pkg);
                Map<String, Boolean> featureMap = new HashMap<>();
                Iterator<String> keys = features.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    featureMap.put(key, features.getBoolean(key));
                }
                result.put(pkg, featureMap);
            }
        } catch (JSONException e) {
            Log.e(TAG, "[POLICY] Failed to parse app_policies JSON: " + e.getMessage());
        }
        return result;
    }

    /**
     * Saves the full app policies map to SharedPreferences as JSON.
     *
     * Also syncs the legacy blocked_apps set (derived from app_open_intercept
     * flags)
     * so AppUsageMonitor/MyVpnService continue working without changes.
     */
    public static void saveAppPolicies(Context context, Map<String, Map<String, Boolean>> policies) {
        JSONObject root = new JSONObject();
        try {
            for (Map.Entry<String, Map<String, Boolean>> entry : policies.entrySet()) {
                JSONObject features = new JSONObject();
                for (Map.Entry<String, Boolean> feat : entry.getValue().entrySet()) {
                    features.put(feat.getKey(), feat.getValue());
                }
                root.put(entry.getKey(), features);
            }
        } catch (JSONException e) {
            Log.e(TAG, "[POLICY] Failed to serialize app_policies: " + e.getMessage());
        }
        get(context).edit().putString(KEY_APP_POLICIES, root.toString()).apply();
        Log.d(TAG, "[POLICY] Saved app_policies: " + root.toString());

        // Sync legacy blocked_apps set from effective policies
        syncBlockedAppsFromPolicies(context);
        // Notify live monitors so policy changes take effect without a service restart
        dispatchBlockedAppsReload(context);
    }

    // ── Per-app intercept settings ────────────────────────────────────────────

    /**
     * Returns the raw intercept_settings JSONObject, or empty object on error.
     */
    private static JSONObject getInterceptSettingsJson(Context context) {
        String json = get(context).getString(KEY_INTERCEPT_SETTINGS, "{}");
        try {
            return new JSONObject(json != null ? json : "{}");
        } catch (JSONException e) {
            Log.e(TAG, "[INTERCEPT_SETTINGS] Parse error: " + e.getMessage());
            return new JSONObject();
        }
    }

    /**
     * Returns the intercept settings for one app, or an empty JSONObject if none set.
     * Keys: "message" (String), "delay_secs" (int), "popup_delay_min" (int).
     */
    public static JSONObject getAppInterceptSettings(Context context, String packageName) {
        try {
            return getInterceptSettingsJson(context).optJSONObject(packageName) != null
                    ? getInterceptSettingsJson(context).getJSONObject(packageName)
                    : new JSONObject();
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /**
     * Saves intercept settings for a single app.
     * Pass null/empty message to clear the override and fall back to global.
     */
    public static void setAppInterceptSettings(Context context, String packageName,
            String message, int delaySecs, int popupDelayMin) {
        try {
            JSONObject all = getInterceptSettingsJson(context);
            JSONObject entry = new JSONObject();
            entry.put("message", message != null ? message : "");
            entry.put("delay_secs", clampDelaySecs(delaySecs));
            entry.put("popup_delay_min", popupDelayMin);
            all.put(packageName, entry);
            get(context).edit().putString(KEY_INTERCEPT_SETTINGS, all.toString()).apply();
            Log.d(TAG, "[INTERCEPT_SETTINGS] Saved pkg=" + packageName
                    + " delaySecs=" + clampDelaySecs(delaySecs) + " popupDelayMin=" + popupDelayMin);
        } catch (JSONException e) {
            Log.e(TAG, "[INTERCEPT_SETTINGS] Save error pkg=" + packageName + ": " + e.getMessage());
        }
    }

    /** Clamps overlay countdown to the same range Customize / AppDetail sliders use. */
    public static int clampDelaySecs(int seconds) {
        return Math.max(5, Math.min(120, seconds));
    }

    /**
     * Global default countdown from Customize → Forced Pause Duration, with the
     * active mode's {@code setting_overrides} layered on top. A mode that sets
     * delay_time_seconds (e.g. Bedtime's 20s) wins over the base pref.
     */
    public static int getGlobalDelaySecs(Context context) {
        return clampDelaySecs(
                getEffectiveSettingInt(context, KEY_DELAY_TIME_SECONDS, DEFAULT_DELAY_TIME_SECONDS));
    }

    /**
     * True when this app has its own row in intercept_settings (per-app overlay config).
     */
    public static boolean hasPerAppInterceptSettings(Context context, String packageName) {
        return getInterceptSettingsJson(context).has(packageName);
    }

    /**
     * Effective re-show interval (minutes) for one app: per-app
     * {@code popup_delay_min} when configured, otherwise the global
     * {@link #KEY_POPUP_DELAY_MINUTES}. May return the once-per-open sentinel
     * ({@code Integer.MAX_VALUE}); callers normalize via
     * {@code PopupDecision.normalizeDelayMinutes()}.
     *
     * Mirrors AppUsageMonitor's private per-app lookup so the YouTube typing
     * coach (ReelsInterventionService) re-fires on the SAME "Every X min"
     * setting the delay overlay uses — one adjustable cadence for both styles.
     */
    public static int getEffectivePopupDelayMinutes(Context context, String packageName) {
        // Active mode's setting_overrides win outright — same precedence as
        // getEffectiveDelaySecs.
        Integer modeOverride = getModeSettingOverrideInt(context, KEY_POPUP_DELAY_MINUTES);
        if (modeOverride != null) {
            return modeOverride;
        }
        JSONObject entry = getAppInterceptSettings(context, packageName);
        if (entry.has("popup_delay_min")) {
            return entry.optInt("popup_delay_min", DEFAULT_POPUP_DELAY_MINUTES);
        }
        return get(context).getInt(KEY_POPUP_DELAY_MINUTES, DEFAULT_POPUP_DELAY_MINUTES);
    }

    /**
     * Effective overlay countdown for one app.
     *
     * Resolution: active mode's per-app delay (app_delay_overrides) → active
     * mode's mode-wide delay_time_seconds → per-app delay_secs → global base.
     *
     * The active mode stays the OUTERMOST layer, but within it a per-app value
     * (what AppDetail saves) beats the mode-wide one. Previously AppDetail wrote
     * the mode-wide value, so saving app B's delay silently replaced app A's.
     */
    public static int getEffectiveDelaySecs(Context context, String packageName) {
        // 0. Active mode's per-app delay — the value AppDetail saved for this app.
        Integer modeAppDelay = getModeAppDelayOverride(context, packageName);
        if (modeAppDelay != null) {
            return clampDelaySecs(modeAppDelay);
        }

        // 1. Active mode's mode-wide setting_overrides.
        Integer modeOverride = getModeSettingOverrideInt(context, KEY_DELAY_TIME_SECONDS);
        if (modeOverride != null) {
            return clampDelaySecs(modeOverride);
        }

        // 2. Per-app override from AppDetail's intercept customization.
        try {
            JSONObject all = getInterceptSettingsJson(context);
            if (all.has(packageName)) {
                JSONObject entry = all.getJSONObject(packageName);
                if (entry.has("delay_secs")) {
                    return clampDelaySecs(entry.optInt("delay_secs", getGlobalDelaySecs(context)));
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "[INTERCEPT_SETTINGS] getEffectiveDelaySecs pkg=" + packageName
                    + ": " + e.getMessage());
        }

        // 3. Global base pref.
        return getGlobalDelaySecs(context);
    }

    /**
     * Effective intercept-overlay message for an app.
     *
     * Precedence (most specific wins): active-mode custom message →
     * per-app intercept message → global delay_message → built-in fallback.
     */
    public static String getEffectiveMessage(Context context, String packageName) {
        // 1. Active mode custom message wins.
        String modeMsg = getModeSettingOverrideString(context, KEY_DELAY_MESSAGE);
        if (modeMsg != null) {
            return modeMsg;
        }

        // 2. Per-app message.
        JSONObject perApp = getAppInterceptSettings(context, packageName);
        String perAppMsg = perApp.optString("message", "");
        if (perAppMsg != null && !perAppMsg.trim().isEmpty()) {
            return perAppMsg;
        }

        // 3. Global delay_message.
        String global = get(context).getString(KEY_DELAY_MESSAGE, "");
        if (global != null && !global.trim().isEmpty()) {
            return global;
        }

        // 4. Built-in fallback.
        return "Is this intentional?";
    }

    /**
     * Copies the given intercept settings to every app that has an entry in app_policies.
     * Creates entries for apps that don't have one yet.
     */
    public static void setAllAppsInterceptSettings(Context context,
            String message, int delaySecs, int popupDelayMin) {
        try {
            Map<String, Map<String, Boolean>> policies = getAppPolicies(context);
            JSONObject all = getInterceptSettingsJson(context);
            for (String pkg : policies.keySet()) {
                JSONObject entry = new JSONObject();
                entry.put("message", message != null ? message : "");
                entry.put("delay_secs", clampDelaySecs(delaySecs));
                entry.put("popup_delay_min", popupDelayMin);
                all.put(pkg, entry);
            }
            get(context).edit().putString(KEY_INTERCEPT_SETTINGS, all.toString()).apply();
            Log.d(TAG, "[INTERCEPT_SETTINGS] Applied to all " + policies.size() + " apps"
                    + " delaySecs=" + delaySecs + " popupDelayMin=" + popupDelayMin);
        } catch (JSONException e) {
            Log.e(TAG, "[INTERCEPT_SETTINGS] setAllApps error: " + e.getMessage());
        }
    }

    /**
     * Gets the base policy for a single app. Returns a map with all feature flags.
     * Missing features default to false.
     */
    public static Map<String, Boolean> getAppPolicy(Context context, String packageName) {
        Map<String, Map<String, Boolean>> all = getAppPolicies(context);
        Map<String, Boolean> policy = all.get(packageName);
        if (policy == null)
            policy = new HashMap<>();
        return policy;
    }

    /**
     * Checks if a feature is enabled for a given app, considering active mode
     * overrides.
     * Resolution order: active mode override → base policy → false.
     *
     * This is the primary method services should call to check feature state.
     */
    public static boolean isFeatureEnabled(Context context, String packageName, String featureKey) {
        SharedPreferences prefs = get(context);

        // Check active mode overrides first
        String activeMode = prefs.getString(KEY_ACTIVE_MODE, "");
        if (activeMode != null && !activeMode.isEmpty()) {
            // The app's master "Enable" switch in this mode turns every feature off (B24).
            if (Boolean.FALSE.equals(getModeFeatureOverride(context, activeMode, packageName, POLICY_ENABLED))) {
                Log.d(TAG, "[POLICY] isFeatureEnabled pkg=" + packageName + " feature=" + featureKey
                        + " → false (app disabled in mode '" + activeMode + "')");
                return false;
            }
            Boolean modeOverride = getModeFeatureOverride(context, activeMode, packageName, featureKey);
            if (modeOverride != null) {
                Log.d(TAG, "[POLICY] isFeatureEnabled pkg=" + packageName + " feature=" + featureKey
                        + " → " + modeOverride + " (from mode '" + activeMode + "')");
                return modeOverride;
            }
        }

        // Fall through to base policy
        Map<String, Boolean> policy = getAppPolicy(context, packageName);
        // Absent means enabled: policies saved before the switch existed have no such key.
        boolean enabled = Boolean.TRUE.equals(policy.get(featureKey))
                && !Boolean.FALSE.equals(policy.get(POLICY_ENABLED));
        Log.d(TAG, "[POLICY] isFeatureEnabled pkg=" + packageName + " feature=" + featureKey
                + " → " + enabled + " (base policy)");
        return enabled;
    }

    /**
     * Returns the active mode's override for a global int setting, or null when
     * no mode is active or the active mode does not override this key. Null means
     * "fall through to the next layer" — callers decide what that layer is.
     *
     * This is the single place the setting_overrides JSON is walked; every
     * effective-value getter routes through it so mode precedence stays uniform.
     */
    public static Integer getModeSettingOverrideInt(Context context, String settingKey) {
        SharedPreferences prefs = get(context);
        String activeMode = prefs.getString(KEY_ACTIVE_MODE, "");
        if (activeMode == null || activeMode.isEmpty()) {
            return null;
        }
        try {
            String modesJson = prefs.getString(KEY_MODES, "");
            if (modesJson == null || modesJson.isEmpty()) {
                return null;
            }
            JSONObject modes = new JSONObject(modesJson);
            if (!modes.has(activeMode)) {
                return null;
            }
            JSONObject mode = modes.getJSONObject(activeMode);
            if (!mode.has("setting_overrides")) {
                return null;
            }
            JSONObject overrides = mode.getJSONObject("setting_overrides");
            if (!overrides.has(settingKey)) {
                return null;
            }
            int value = overrides.getInt(settingKey);
            Log.d(TAG, "[POLICY] mode setting override key=" + settingKey
                    + " → " + value + " (from mode '" + activeMode + "')");
            return value;
        } catch (JSONException e) {
            Log.w(TAG, "[POLICY] Error reading mode setting override: " + e.getMessage());
            return null;
        }
    }

    /**
     * Returns the active mode's per-app forced-pause override for one package,
     * or null when no mode is active or the mode has no entry for it.
     * Logging: [POLICY]
     */
    public static Integer getModeAppDelayOverride(Context context, String packageName) {
        SharedPreferences prefs = get(context);
        String activeMode = prefs.getString(KEY_ACTIVE_MODE, "");
        if (activeMode == null || activeMode.isEmpty() || packageName == null) {
            return null;
        }
        try {
            JSONObject modes = new JSONObject(prefs.getString(KEY_MODES, "{}"));
            JSONObject mode = modes.optJSONObject(activeMode);
            if (mode == null) {
                return null;
            }
            JSONObject perApp = mode.optJSONObject(MODE_APP_DELAY_OVERRIDES);
            if (perApp == null || !perApp.has(packageName)) {
                return null;
            }
            int value = perApp.getInt(packageName);
            Log.d(TAG, "[POLICY] mode app delay override pkg=" + packageName
                    + " → " + value + "s (from mode '" + activeMode + "')");
            return value;
        } catch (JSONException e) {
            Log.w(TAG, "[POLICY] Error reading mode app delay override: " + e.getMessage());
            return null;
        }
    }

    /**
     * Returns the effective value of a global setting, considering mode overrides.
     * Resolution: active mode setting_overrides → base SharedPreferences →
     * defaultValue.
     */
    public static int getEffectiveSettingInt(Context context, String settingKey, int defaultValue) {
        Integer modeOverride = getModeSettingOverrideInt(context, settingKey);
        if (modeOverride != null) {
            return modeOverride;
        }
        return get(context).getInt(settingKey, defaultValue);
    }

    // ── Default-mode gate ─────────────────────────────────────────────────────

    /**
     * The ID of the always-on baseline mode. It is not a mode the user
     * deliberately enters — it IS the base configuration, so base settings are
     * editable while it (and only it) is active.
     */
    public static final String MODE_DEFAULT = "default";

    /**
     * ALWAYS TRUE. The former "base settings are editable only in Default mode"
     * lock has been removed: the home-screen settings now write directly into the
     * ACTIVE mode's overrides (see the RN AppDetail / Customize save paths), so a
     * write can never be masked by the active mode — there is nothing to gate.
     *
     * Kept as a returning-true stub so any residual caller (native setter guards,
     * the {@code getBaseSettingsEditable} bridge) keeps compiling and behaves as
     * "always editable". Safety features (uninstall lock, settings lock,
     * content-filter double-safe) carry their own independent friction and are
     * unaffected by this method either way.
     *
     * Logging: [MODE_GATE]
     */
    public static boolean isBaseSettingsEditable(Context context) {
        return true;
    }

    /**
     * ALWAYS TRUE. See {@link #isBaseSettingsEditable(Context)} — the base-settings
     * lock is removed. Retained so existing guard call sites keep compiling; every
     * write now proceeds.
     *
     * @param operation Short name of the write, for parity with old call sites.
     */
    public static boolean assertBaseSettingsEditable(Context context, String operation) {
        return true;
    }

    /**
     * Atomically updates a single feature flag for a single app in the base policy.
     * Creates the app entry if it doesn't exist.
     */
    public static void setAppFeature(Context context, String packageName, String featureKey, boolean enabled) {
        Map<String, Map<String, Boolean>> policies = getAppPolicies(context);
        Map<String, Boolean> appPolicy = policies.get(packageName);
        if (appPolicy == null) {
            appPolicy = new HashMap<>();
            policies.put(packageName, appPolicy);
        }
        appPolicy.put(featureKey, enabled);
        saveAppPolicies(context, policies);
        Log.d(TAG, "[POLICY] setAppFeature pkg=" + packageName + " " + featureKey + "=" + enabled);
    }

    // ── Mode helpers ─────────────────────────────────────────────────────────

    /**
     * Returns the modes JSON object from SharedPreferences.
     * Each mode has: name, icon, color, policy_overrides, setting_overrides,
     * schedule.
     */
    public static JSONObject getModes(Context context) {
        String json = get(context).getString(KEY_MODES, "");
        if (json == null || json.isEmpty())
            return new JSONObject();
        try {
            return new JSONObject(json);
        } catch (JSONException e) {
            Log.e(TAG, "[MODE] Failed to parse modes JSON: " + e.getMessage());
            return new JSONObject();
        }
    }

    /**
     * Saves the full modes JSON to SharedPreferences.
     */
    public static void saveModes(Context context, JSONObject modes) {
        get(context).edit().putString(KEY_MODES, modes.toString()).apply();
        Log.d(TAG, "[MODE] Saved modes: " + modes.toString());
    }

    /**
     * Whether mode notifications (start/end + persistent) are globally enabled.
     * Defaults to true so users are informed when a mode auto-switches.
     */
    public static boolean isModeNotifsEnabled(Context context) {
        return get(context).getBoolean(KEY_MODE_NOTIFS_ENABLED, true);
    }

    /** Sets the global mode-notifications toggle. */
    public static void setModeNotifsEnabled(Context context, boolean enabled) {
        get(context).edit().putBoolean(KEY_MODE_NOTIFS_ENABLED, enabled).apply();
    }

    /**
     * Whether the given mode opts into an ongoing "active" notification via its
     * setting_overrides.persistent_notification flag. Defaults to false.
     */
    public static boolean isModePersistentNotification(Context context, String modeId) {
        try {
            JSONObject modes = getModes(context);
            if (!modes.has(modeId)) return false;
            JSONObject mode = modes.getJSONObject(modeId);
            if (!mode.has("setting_overrides") || mode.isNull("setting_overrides")) return false;
            JSONObject settings = mode.getJSONObject("setting_overrides");
            return settings.optBoolean(MODE_PERSISTENT_NOTIFICATION, false);
        } catch (JSONException e) {
            Log.w(TAG, "[MODE] isModePersistentNotification error: " + e.getMessage());
            return false;
        }
    }

    /**
     * Returns the feature override value from a specific mode for a specific
     * app+feature.
     * Returns null if the mode doesn't override this feature (caller should fall
     * through).
     */
    public static Boolean getModeFeatureOverride(Context context, String modeId,
            String packageName, String featureKey) {
        try {
            JSONObject modes = getModes(context);
            if (!modes.has(modeId))
                return null;
            JSONObject mode = modes.getJSONObject(modeId);
            if (!mode.has("policy_overrides"))
                return null;
            JSONObject policyOverrides = mode.getJSONObject("policy_overrides");
            if (!policyOverrides.has(packageName))
                return null;
            JSONObject appOverrides = policyOverrides.getJSONObject(packageName);
            if (!appOverrides.has(featureKey))
                return null;
            return appOverrides.getBoolean(featureKey);
        } catch (JSONException e) {
            Log.w(TAG, "[MODE] Error reading mode override: " + e.getMessage());
            return null;
        }
    }

    /**
     * Returns the currently active mode ID, or empty string if none.
     */
    public static String getActiveMode(Context context) {
        return get(context).getString(KEY_ACTIVE_MODE, "");
    }

    /**
     * Returns the active mode's setting_overrides JSONObject, or null when no mode
     * is active or the active mode declares no overrides.
     */
    private static JSONObject getActiveModeSettingOverrides(Context context) {
        String activeMode = getActiveMode(context);
        if (activeMode == null || activeMode.isEmpty())
            return null;
        try {
            JSONObject modes = getModes(context);
            if (!modes.has(activeMode))
                return null;
            JSONObject mode = modes.getJSONObject(activeMode);
            if (!mode.has("setting_overrides") || mode.isNull("setting_overrides"))
                return null;
            return mode.getJSONObject("setting_overrides");
        } catch (JSONException e) {
            Log.w(TAG, "[MODE] Error reading active mode setting_overrides: " + e.getMessage());
            return null;
        }
    }

    // NOTE: a private duplicate of getModeSettingOverrideInt(Context, String) used
    // to live here and broke compilation; callers now use the public version
    // above, which has identical semantics (null = no override) plus logging.

    /**
     * Active mode's String override for {@code key}, or null when absent/blank.
     */
    private static String getModeSettingOverrideString(Context context, String key) {
        JSONObject overrides = getActiveModeSettingOverrides(context);
        if (overrides == null || !overrides.has(key))
            return null;
        String value = overrides.optString(key, "");
        return (value != null && !value.trim().isEmpty()) ? value : null;
    }

    /**
     * True when the active mode requests a repeating intervention overlay
     * (setting_overrides.recurring_overlay). Default false.
     */
    public static boolean isRecurringOverlayEnabled(Context context) {
        JSONObject overrides = getActiveModeSettingOverrides(context);
        return overrides != null && overrides.optBoolean(KEY_RECURRING_OVERLAY, false);
    }

    /**
     * Gap (seconds) between recurring overlay re-shows for the active mode.
     * Clamped to [1, 300]; falls back to {@link #DEFAULT_OVERLAY_INTERVAL_SECONDS}.
     */
    public static int getRecurringOverlayIntervalSecs(Context context) {
        JSONObject overrides = getActiveModeSettingOverrides(context);
        int value = overrides != null
                ? overrides.optInt(KEY_OVERLAY_INTERVAL_SECONDS, DEFAULT_OVERLAY_INTERVAL_SECONDS)
                : DEFAULT_OVERLAY_INTERVAL_SECONDS;
        return Math.max(1, Math.min(300, value));
    }

    // ── Migration ────────────────────────────────────────────────────────────

    /**
     * Migrates from the legacy blocked_apps set to the new per-app policy format.
     * Only runs if app_policies is empty and blocked_apps has entries.
     * All features are enabled for each previously blocked app (preserves old
     * behavior).
     *
     * Should be called once during app startup (e.g., from MainApplication or first
     * module init).
     */
    public static void migrateIfNeeded(Context context) {
        SharedPreferences prefs = get(context);
        String existingPolicies = prefs.getString(KEY_APP_POLICIES, "");
        if (existingPolicies != null && !existingPolicies.isEmpty()) {
            return; // Already migrated
        }

        Set<String> blockedApps = getBlockedApps(context);
        if (blockedApps.isEmpty()) {
            // No legacy data either — write default policies for Instagram + YouTube
            Log.d(TAG, "[MIGRATION] No legacy data — creating default policies");
            Map<String, Map<String, Boolean>> defaults = new HashMap<>();
            Map<String, Boolean> igPolicy = new HashMap<>();
            igPolicy.put(FEATURE_APP_OPEN_INTERCEPT, true);
            igPolicy.put(FEATURE_REELS_DETECTION, true);
            igPolicy.put(FEATURE_SCROLL_BUDGET, true);
            igPolicy.put(FEATURE_FREE_BREAK, true);
            defaults.put("com.instagram.android", igPolicy);

            Map<String, Boolean> ytPolicy = new HashMap<>();
            ytPolicy.put(FEATURE_APP_OPEN_INTERCEPT, true);
            ytPolicy.put(FEATURE_REELS_DETECTION, true);
            ytPolicy.put(FEATURE_SCROLL_BUDGET, true);
            ytPolicy.put(FEATURE_FREE_BREAK, true);
            defaults.put("com.google.android.youtube", ytPolicy);

            // TikTok: the entire app is short-form — block Reels-equivalent content
            // and show launch popup. No scroll budget (TikTok ejection is policy-based).
            Map<String, Boolean> tikTokPolicy = new HashMap<>();
            tikTokPolicy.put(FEATURE_BLOCK_SHORT_FORM, true);
            tikTokPolicy.put(FEATURE_LAUNCH_POPUP, true);
            defaults.put("com.zhiliaoapp.musically", tikTokPolicy);

            saveAppPolicies(context, defaults);
            return;
        }

        // Migrate: all features ON for each previously blocked app
        Log.i(TAG, "[MIGRATION] Migrating " + blockedApps.size() + " blocked apps to per-app policies");
        Map<String, Map<String, Boolean>> policies = new HashMap<>();
        for (String pkg : blockedApps) {
            Map<String, Boolean> features = new HashMap<>();
            features.put(FEATURE_APP_OPEN_INTERCEPT, true);
            features.put(FEATURE_REELS_DETECTION, true);
            features.put(FEATURE_SCROLL_BUDGET, true);
            features.put(FEATURE_FREE_BREAK, true);
            policies.put(pkg, features);
        }
        saveAppPolicies(context, policies);
    }

    /**
     * Creates default modes on first run (Default + Study Mode + Bedtime).
     * Only runs if KEY_MODES is empty.
     *
     * "Default" mode is always active unless another mode is selected. It carries
     * the baseline per-app policies so users configure everything through modes.
     */
    // Version key — bump this to force re-creation of default modes on next launch
    private static final int DEFAULT_MODES_VERSION = 3;
    private static final String KEY_DEFAULT_MODES_VERSION = "default_modes_version";

    public static void createDefaultModesIfNeeded(Context context) {
        SharedPreferences prefs = get(context);
        int currentVersion = prefs.getInt(KEY_DEFAULT_MODES_VERSION, 0);
        if (currentVersion >= DEFAULT_MODES_VERSION)
            return;

        // An upgrade must not replace a user's existing modes.
        if (!getModes(context).toString().equals("{}")) {
            prefs.edit().putInt(KEY_DEFAULT_MODES_VERSION, DEFAULT_MODES_VERSION).apply();
            return;
        }

        // Mark version immediately to prevent re-runs
        prefs.edit().putInt(KEY_DEFAULT_MODES_VERSION, DEFAULT_MODES_VERSION).apply();

        Log.d(TAG, "[MODE] Creating default modes (Default + Study + Bedtime)");
        try {
            JSONObject modes = new JSONObject();

            // Default mode: Instagram = reels only, YouTube = intercept only.
            // Always active unless another mode is selected.
            JSONObject defaultMode = new JSONObject();
            defaultMode.put("name", "Default");
            defaultMode.put("icon", "default");
            defaultMode.put("color", "#1A1A1A");
            defaultMode.put("is_default", true); // marker — UI treats this specially
            JSONObject defaultPolicies = new JSONObject();
            JSONObject defaultIg = new JSONObject();
            defaultIg.put(FEATURE_APP_OPEN_INTERCEPT, false);
            defaultIg.put(FEATURE_REELS_DETECTION, true);
            defaultIg.put(FEATURE_SCROLL_BUDGET, true);
            defaultIg.put(FEATURE_FREE_BREAK, true);
            defaultPolicies.put("com.instagram.android", defaultIg);
            JSONObject defaultYt = new JSONObject();
            defaultYt.put(FEATURE_APP_OPEN_INTERCEPT, true);
            defaultYt.put(FEATURE_REELS_DETECTION, false);
            defaultYt.put(FEATURE_SCROLL_BUDGET, false);
            defaultYt.put(FEATURE_FREE_BREAK, false);
            defaultPolicies.put("com.google.android.youtube", defaultYt);
            // TikTok default: block short-form + show launch popup
            JSONObject defaultTikTok = new JSONObject();
            defaultTikTok.put(FEATURE_BLOCK_SHORT_FORM, true);
            defaultTikTok.put(FEATURE_LAUNCH_POPUP, true);
            defaultPolicies.put("com.zhiliaoapp.musically", defaultTikTok);
            defaultMode.put("policy_overrides", defaultPolicies);
            if (com.Break.onboarding.OnboardingStore.isFreshSetup(context)) {
                defaultMode.put("policy_overrides", new JSONObject());
            }
            defaultMode.put("setting_overrides", new JSONObject());
            modes.put("default", defaultMode);

            // Study Mode: intercepts ON for all apps, 20s delay, no schedule
            JSONObject study = new JSONObject();
            study.put("name", "Study Mode");
            study.put("icon", "book");
            study.put("color", "#FF9800");
            JSONObject studyPolicies = new JSONObject();
            JSONObject studyIg = new JSONObject();
            studyIg.put(FEATURE_APP_OPEN_INTERCEPT, true);
            studyIg.put(FEATURE_REELS_DETECTION, true);
            studyPolicies.put("com.instagram.android", studyIg);
            JSONObject studyYt = new JSONObject();
            studyYt.put(FEATURE_APP_OPEN_INTERCEPT, true);
            studyYt.put(FEATURE_REELS_DETECTION, false);
            studyPolicies.put("com.google.android.youtube", studyYt);
            // TikTok: always block in study mode
            JSONObject studyTikTok = new JSONObject();
            studyTikTok.put(FEATURE_BLOCK_SHORT_FORM, true);
            studyTikTok.put(FEATURE_LAUNCH_POPUP, true);
            studyPolicies.put("com.zhiliaoapp.musically", studyTikTok);
            study.put("policy_overrides", studyPolicies);
            JSONObject studySettings = new JSONObject();
            studySettings.put("delay_time_seconds", 20);
            study.put("setting_overrides", studySettings);
            modes.put("study", study);

            // Bedtime: all features ON, 20s delay, schedule 10pm–7am all days
            JSONObject bedtime = new JSONObject();
            bedtime.put("name", "Bedtime");
            bedtime.put("icon", "moon");
            bedtime.put("color", "#7C4DFF");
            JSONObject bedPolicies = new JSONObject();
            JSONObject bedIg = new JSONObject();
            bedIg.put(FEATURE_APP_OPEN_INTERCEPT, true);
            bedIg.put(FEATURE_REELS_DETECTION, true);
            bedPolicies.put("com.instagram.android", bedIg);
            JSONObject bedYt = new JSONObject();
            bedYt.put(FEATURE_APP_OPEN_INTERCEPT, true);
            bedYt.put(FEATURE_REELS_DETECTION, true);
            bedPolicies.put("com.google.android.youtube", bedYt);
            // TikTok: always block at bedtime
            JSONObject bedTikTok = new JSONObject();
            bedTikTok.put(FEATURE_BLOCK_SHORT_FORM, true);
            bedTikTok.put(FEATURE_LAUNCH_POPUP, true);
            bedPolicies.put("com.zhiliaoapp.musically", bedTikTok);
            bedtime.put("policy_overrides", bedPolicies);
            JSONObject bedSettings = new JSONObject();
            bedSettings.put("delay_time_seconds", 15);
            bedSettings.put("delay_message", "It's bedtime. Put the phone down.");
            bedSettings.put(KEY_RECURRING_OVERLAY, true);
            bedSettings.put(KEY_OVERLAY_INTERVAL_SECONDS, DEFAULT_OVERLAY_INTERVAL_SECONDS);
            bedtime.put("setting_overrides", bedSettings);
            JSONObject schedule = new JSONObject();
            schedule.put("start_time", "22:00");
            schedule.put("end_time", "07:00");
            schedule.put("days", new org.json.JSONArray(new int[] { 0, 1, 2, 3, 4, 5, 6 }));
            bedtime.put("schedule", schedule);
            if (com.Break.onboarding.OnboardingStore.isFreshSetup(context)) {
                // A missing schedule is the existing disabled-schedule representation.
                bedtime.remove("schedule");
            }
            modes.put("bedtime", bedtime);

            // Testing: a throwaway mode for verifying the schedule timers yourself.
            // Ships with a near-future schedule (starts ~2 min from now, ends ~2 min
            // later) so you can watch it auto-switch ON and auto-switch back to
            // default. Re-arm a fresh window anytime via the editor's "Quick test"
            // button. Short 5s delay + persistent notification make the timers
            // obvious while testing.
            JSONObject testing = new JSONObject();
            testing.put("name", "Testing");
            testing.put("icon", "focus");
            testing.put("color", "#2196F3");
            JSONObject testPolicies = new JSONObject();
            JSONObject testIg = new JSONObject();
            testIg.put(FEATURE_APP_OPEN_INTERCEPT, true);
            testPolicies.put("com.instagram.android", testIg);
            testing.put("policy_overrides", testPolicies);
            JSONObject testSettings = new JSONObject();
            testSettings.put("delay_time_seconds", 5);
            testSettings.put(MODE_PERSISTENT_NOTIFICATION, true);
            testing.put("setting_overrides", testSettings);
            JSONObject testSchedule = new JSONObject();
            testSchedule.put("start_time", hhmmFromNow(2));
            testSchedule.put("end_time", hhmmFromNow(4));
            testSchedule.put("days", new org.json.JSONArray(new int[] { 0, 1, 2, 3, 4, 5, 6 }));
            testing.put("schedule", testSchedule);
            if (com.Break.onboarding.OnboardingStore.isFreshSetup(context)) {
                // B23: on a new install this window opened ~2 min into onboarding and
                // blocked it from finishing. "Quick test" in the editor still arms one.
                testing.remove("schedule");
            }
            modes.put("testing", testing);

            saveModes(context, modes);

            // Auto-activate the Default mode
            get(context).edit()
                    .putString(KEY_ACTIVE_MODE, "default")
                    .putString(KEY_ACTIVE_MODE_SOURCE, "manual")
                    .apply();
            Log.d(TAG, "[MODE] Default mode auto-activated on first run");

        } catch (JSONException e) {
            Log.e(TAG, "[MODE] Failed to create default modes: " + e.getMessage());
        }
    }

    /**
     * Returns an "HH:mm" string for {@code minutes} from now (24h clock, wraps at
     * midnight). Used to seed the Testing mode's near-future schedule.
     */
    public static String hhmmFromNow(int minutes) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.add(java.util.Calendar.MINUTE, minutes);
        return String.format(java.util.Locale.US, "%02d:%02d",
                cal.get(java.util.Calendar.HOUR_OF_DAY),
                cal.get(java.util.Calendar.MINUTE));
    }

    // ── Sync helper ──────────────────────────────────────────────────────────

    /**
     * Recomputes the legacy blocked_apps set from effective per-app policies.
     * An app is "blocked" (in the legacy sense) if its effective app_open_intercept
     * is true.
     * This keeps AppUsageMonitor and MyVpnService working without changes.
     *
     * CRITICAL: Must iterate ALL known apps — both from base policies AND from the
     * active mode's policy_overrides. A mode can enable app_open_intercept for an
     * app
     * that has it disabled in base policy. Only iterating base policy keys would
     * miss
     * these mode-added apps entirely.
     */
    public static void syncBlockedAppsFromPolicies(Context context) {
        Set<String> blockedApps = new HashSet<>();

        // Collect all known app package names from both sources
        Set<String> allApps = new HashSet<>();

        // 1. Apps from base policies
        Map<String, Map<String, Boolean>> policies = getAppPolicies(context);
        allApps.addAll(policies.keySet());

        // 2. Apps from active mode's policy_overrides (mode can add new app-level
        // overrides)
        String activeMode = get(context).getString(KEY_ACTIVE_MODE, "");
        if (activeMode != null && !activeMode.isEmpty()) {
            try {
                JSONObject modes = getModes(context);
                if (modes.has(activeMode)) {
                    JSONObject mode = modes.getJSONObject(activeMode);
                    if (mode.has("policy_overrides")) {
                        JSONObject overrides = mode.getJSONObject("policy_overrides");
                        Iterator<String> keys = overrides.keys();
                        while (keys.hasNext()) {
                            allApps.add(keys.next());
                        }
                    }
                }
            } catch (JSONException e) {
                Log.w(TAG, "[POLICY] Error reading mode overrides during sync: " + e.getMessage());
            }
        }

        // 3. Resolve effective app_open_intercept for each known app
        for (String pkg : allApps) {
            if (isFeatureEnabled(context, pkg, FEATURE_APP_OPEN_INTERCEPT)) {
                blockedApps.add(pkg);
            }
        }

        get(context).edit().putStringSet(KEY_BLOCKED_APPS, blockedApps).apply();
        Log.d(TAG, "[POLICY] Synced blocked_apps from policies: " + blockedApps
                + " (allApps=" + allApps.size() + " activeMode=" + activeMode + ")");
    }

    /**
     * Notifies the running MyVpnService to reload its in-memory blocked apps list.
     * Must be called after any write that changes the effective blocked_apps set
     * (setAppFeature, saveAppPolicies, mode activation, etc.) so the live monitor
     * picks up the change without requiring a service restart.
     *
     * VPNModule's appMonitor instance is updated separately via a
     * SharedPreferences.OnSharedPreferenceChangeListener registered in its
     * constructor.
     *
     * Logging: [POLICY_RELOAD]
     */
    public static void dispatchBlockedAppsReload(Context context) {
        try {
            Set<String> blocked = getBlockedApps(context);
            Intent intent = new Intent(context, BreakVpnService.class);
            intent.setAction("UPDATE_BLOCKED_APPS");
            intent.putStringArrayListExtra("blockedApps", new ArrayList<>(blocked));
            ServiceHelper.startForegroundServiceCompat(context, intent);
            Log.d(TAG, "[POLICY_RELOAD] dispatched UPDATE_BLOCKED_APPS size=" + blocked.size());
        } catch (Exception e) {
            Log.w(TAG, "[POLICY_RELOAD] dispatch failed: " + e.getMessage());
        }
    }

    // ── Widget cache accessors (consolidated from WidgetPrefs) ────────────────

    public static void updateWidgetCache(Context context, int focusScore, int timeSavedMin,
            int appsBlocked, boolean monitoringEnabled) {
        get(context).edit()
                .putInt(KEY_WIDGET_FOCUS_SCORE, focusScore)
                .putInt(KEY_WIDGET_TIME_SAVED_MIN, timeSavedMin)
                .putInt(KEY_WIDGET_APPS_BLOCKED, appsBlocked)
                .putBoolean(KEY_WIDGET_MONITORING_ENABLED, monitoringEnabled)
                .putLong(KEY_WIDGET_UPDATED_AT, System.currentTimeMillis())
                .apply();
    }

    public static int getWidgetFocusScore(Context context) {
        return get(context).getInt(KEY_WIDGET_FOCUS_SCORE, 0);
    }

    public static int getWidgetTimeSavedMin(Context context) {
        return get(context).getInt(KEY_WIDGET_TIME_SAVED_MIN, 0);
    }

    public static int getWidgetAppsBlocked(Context context) {
        return get(context).getInt(KEY_WIDGET_APPS_BLOCKED, 0);
    }

    public static boolean isWidgetMonitoringEnabled(Context context) {
        return get(context).getBoolean(KEY_WIDGET_MONITORING_ENABLED, false);
    }

    public static long getWidgetUpdatedAt(Context context) {
        return get(context).getLong(KEY_WIDGET_UPDATED_AT, 0L);
    }

    // ── Content filter helpers ────────────────────────────────────────────────

    /**
     * Browser bar / blocked-domain redirects (via {@link ReelsInterventionService}).
     * Opt-in: an absent preference is disabled. Explicitly saved choices are preserved.
     */
    public static boolean isContentFilterEnabled(Context context) {
        return get(context).getBoolean(KEY_CONTENT_FILTER_ENABLED, false);
    }

    /** Enables or disables the browser content filter. */
    public static void setContentFilterEnabled(Context context, boolean enabled) {
        get(context).edit().putBoolean(KEY_CONTENT_FILTER_ENABLED, enabled).apply();
    }

    // ── Uninstall lock helpers ────────────────────────────────────────────────

    /**
     * Whether the deletion-prevention lock screen is active. Opt-in: default false
     * so the uninstall friction never fires unless the user explicitly enabled it
     * in Customize. Gates the detection branch in ReelsInterventionService.
     */
    public static boolean isUninstallLockEnabled(Context context) {
        return get(context).getBoolean(KEY_UNINSTALL_LOCK_ENABLED, false);
    }

    /** Enables or disables the deletion-prevention lock screen. */
    public static void setUninstallLockEnabled(Context context, boolean enabled) {
        get(context).edit().putBoolean(KEY_UNINSTALL_LOCK_ENABLED, enabled).apply();
    }

    /**
     * Whether the optional "type a phrase to delete" step is required after the
     * uninstall pause. Default false (existing behavior unchanged). Never
     * returns true when no usable phrase is stored, so an unsatisfiable
     * requirement can't lock the user out.
     */
    public static boolean isUninstallPhraseRequired(Context context) {
        SharedPreferences prefs = get(context);
        return prefs.getBoolean(KEY_UNINSTALL_PHRASE_ENABLED, false)
                && UninstallPhrase.isValid(prefs.getString(KEY_UNINSTALL_PHRASE, ""));
    }

    /** Raw toggle value (ignores phrase validity) — used by the settings UI. */
    public static boolean getUninstallPhraseToggle(Context context) {
        return get(context).getBoolean(KEY_UNINSTALL_PHRASE_ENABLED, false);
    }

    /**
     * Returns the stored (trimmed) phrase, or "" if unset. Callers MUST NOT log it.
     */
    public static String getUninstallPhrase(Context context) {
        return UninstallPhrase.normalize(get(context).getString(KEY_UNINSTALL_PHRASE, ""));
    }

    /**
     * Stores the trimmed phrase. A blank phrase is rejected (returns false) and
     * changes nothing. Returns true if persisted. The value is never logged.
     *
     * When the requirement is already on (locked), direct saves are refused —
     * use {@link #changeUninstallPhrase(Context, String, String)} with the 1-hour
     * gate instead. Saving while the requirement is off stays free so first-time
     * setup and the enable flow work normally.
     */
    public static boolean setUninstallPhrase(Context context, String phrase) {
        if (isUninstallPhraseChangeLocked(context)) {
            return false;
        }
        String normalized = UninstallPhrase.normalize(phrase);
        if (normalized.isEmpty()) {
            return false;
        }
        get(context).edit().putString(KEY_UNINSTALL_PHRASE, normalized).apply();
        return true;
    }

    /**
     * Turns the phrase requirement ON. Rejected (false) when no usable phrase is
     * stored. There is deliberately NO plain "turn off" setter: disabling only
     * happens through {@link #confirmUninstallPhraseDisable(Context)} after the
     * 1-hour wait ({@link PhraseDisableGate}).
     */
    public static boolean enableUninstallPhrase(Context context) {
        if (!UninstallPhrase.isValid(get(context).getString(KEY_UNINSTALL_PHRASE, ""))) {
            return false;
        }
        get(context).edit()
                .putBoolean(KEY_UNINSTALL_PHRASE_ENABLED, true)
                .remove(KEY_UNINSTALL_PHRASE_DISABLE_REQUEST_AT)
                .apply();
        return true;
    }

    /**
     * Returns the live disable-request timestamp (epoch ms), or 0 if none. An
     * expired request (1h wait + 15min window elapsed) is cleared, so the
     * safeguard stays on and the next attempt restarts the wait.
     */
    public static long getUninstallPhraseDisableRequestAt(Context context) {
        long at = get(context).getLong(KEY_UNINSTALL_PHRASE_DISABLE_REQUEST_AT, 0L);
        if (at != 0L
                && PhraseDisableGate.stateOf(at, System.currentTimeMillis()) == PhraseDisableGate.State.NONE) {
            get(context).edit().remove(KEY_UNINSTALL_PHRASE_DISABLE_REQUEST_AT).apply();
            return 0L;
        }
        return at;
    }

    /**
     * Starts the disable wait if none is live (idempotent while one is live) and
     * returns the request timestamp.
     */
    public static long requestUninstallPhraseDisable(Context context) {
        long at = getUninstallPhraseDisableRequestAt(context);
        if (at == 0L) {
            at = System.currentTimeMillis();
            get(context).edit().putLong(KEY_UNINSTALL_PHRASE_DISABLE_REQUEST_AT, at).apply();
        }
        return at;
    }

    /**
     * Actually turns the requirement off. Succeeds ONLY while the request is in
     * its READY window; otherwise returns false and changes nothing.
     * Also clears any pending change request so it cannot carry over.
     */
    public static boolean confirmUninstallPhraseDisable(Context context) {
        long at = getUninstallPhraseDisableRequestAt(context);
        if (PhraseDisableGate.stateOf(at, System.currentTimeMillis()) != PhraseDisableGate.State.READY) {
            return false;
        }
        get(context).edit()
                .putBoolean(KEY_UNINSTALL_PHRASE_ENABLED, false)
                .remove(KEY_UNINSTALL_PHRASE_DISABLE_REQUEST_AT)
                .remove(KEY_UNINSTALL_PHRASE_CHANGE_REQUEST_AT)
                .apply();
        return true;
    }

    // ── Phrase change gate ────────────────────────────────────────────────────

    /**
     * True when the requirement is on AND a valid phrase is stored, meaning the
     * phrase cannot be changed via {@link #setUninstallPhrase} directly — the
     * caller must use the gated {@link #changeUninstallPhrase} path instead.
     */
    public static boolean isUninstallPhraseChangeLocked(Context context) {
        return getUninstallPhraseToggle(context)
                && UninstallPhrase.isValid(get(context).getString(KEY_UNINSTALL_PHRASE, ""));
    }

    /**
     * Returns the live change-request timestamp (epoch ms), or 0 if none.
     * An expired request is cleared and 0 is returned.
     */
    public static long getUninstallPhraseChangeRequestAt(Context context) {
        long at = get(context).getLong(KEY_UNINSTALL_PHRASE_CHANGE_REQUEST_AT, 0L);
        if (at != 0L
                && PhraseDisableGate.stateOf(at, System.currentTimeMillis()) == PhraseDisableGate.State.NONE) {
            get(context).edit().remove(KEY_UNINSTALL_PHRASE_CHANGE_REQUEST_AT).apply();
            return 0L;
        }
        return at;
    }

    /**
     * Starts the change wait if none is live (idempotent while one is live) and
     * returns the request timestamp.
     */
    public static long requestUninstallPhraseChange(Context context) {
        long at = getUninstallPhraseChangeRequestAt(context);
        if (at == 0L) {
            at = System.currentTimeMillis();
            get(context).edit().putLong(KEY_UNINSTALL_PHRASE_CHANGE_REQUEST_AT, at).apply();
        }
        return at;
    }

    /** Result codes for {@link #changeUninstallPhrase}. */
    public enum ChangeResult {
        OK,
        NOT_READY,
        WRONG_CURRENT,
        BLANK,
        SAME
    }

    /**
     * Atomically replaces the stored phrase. Enforces:
     * 1. The change gate must be in its READY window.
     * 2. {@code typedCurrent} must match the stored phrase (case-sensitive).
     * 3. {@code newPhrase} must be non-blank after trimming.
     * 4. {@code newPhrase} must differ from the stored phrase.
     * On {@link ChangeResult#OK} the new phrase is saved and the change request
     * is cleared. Neither phrase value is ever logged.
     */
    public static ChangeResult changeUninstallPhrase(
            Context context, String typedCurrent, String newPhrase) {
        long at = getUninstallPhraseChangeRequestAt(context);
        if (PhraseDisableGate.stateOf(at, System.currentTimeMillis()) != PhraseDisableGate.State.READY) {
            return ChangeResult.NOT_READY;
        }
        String current = getUninstallPhrase(context);
        if (!UninstallPhrase.matches(current, typedCurrent)) {
            return ChangeResult.WRONG_CURRENT;
        }
        String normalized = UninstallPhrase.normalize(newPhrase);
        if (normalized.isEmpty()) {
            return ChangeResult.BLANK;
        }
        if (normalized.equals(current)) {
            return ChangeResult.SAME;
        }
        get(context).edit()
                .putString(KEY_UNINSTALL_PHRASE, normalized)
                .remove(KEY_UNINSTALL_PHRASE_CHANGE_REQUEST_AT)
                .apply();
        return ChangeResult.OK;
    }

    // ── Mindful Viewing Coach helpers ─────────────────────────────────────────

    /**
     * Whether the YouTube mindful-viewing coach is enabled. Default true so the
     * gate is on once the feature ships; the Customize screen can turn it off.
     *
     * TEMP: coach disabled — revive later by restoring the prefs read below.
     * YouTube App Open Intercept currently uses the delay overlay only.
     */
    public static boolean isCoachEnabled(Context context) {
        // return get(context).getBoolean(KEY_COACH_ENABLED, true);
        return false;
    }

    /** Enables or disables the YouTube viewing coach. */
    public static void setCoachEnabled(Context context, boolean enabled) {
        get(context).edit().putBoolean(KEY_COACH_ENABLED, enabled).apply();
    }

    /**
     * Raw stored friction level string ("chill"|"balanced"|"strict"). Falls back
     * to {@link #DEFAULT_COACH_MODE}. Parse with {@code Mode.fromString(...)}.
     */
    public static String getCoachMode(Context context) {
        return get(context).getString(KEY_COACH_MODE, DEFAULT_COACH_MODE);
    }

    /** Persists the user's chosen friction level (lowercase mode key). */
    public static void setCoachMode(Context context, String modeKey) {
        get(context).edit().putString(KEY_COACH_MODE, modeKey).apply();
    }

    // Prevent instantiation
    private BreakPrefs() {
    }
}
