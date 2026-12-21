# TASKS.md — Break Launch Playbook
> **Last updated:** 2026-12-20  
> **Purpose:** Single source of truth for all tasks, architecture, and known issues. Read this first before making any changes.

---

## Table of Contents
- [Task Tracker](#task-tracker)
- [Codebase Directory](#codebase-directory)
- [Architecture Overview](#architecture-overview)
- [Feature Inventory](#feature-inventory)
- [Bug Inventory](#bug-inventory)
- [Fragility Map](#fragility-map)
- [Monetization Plan](#monetization-plan)
- [Growth Strategy](#growth-strategy)
- [Key Design Decisions](#key-design-decisions)
- [Future Features](#future-features-not-urgent)

---

## Task Tracker

### 🔴 P0 — Launch Blockers (Must fix before any public release)

- [x] **B28: Pauses stopped after a reboot or a service restart until Break was opened** ✅ 2026-12-20
  - Files: `mode/ModeSchedulerReceiver.java`, `service/BreakVpnService.java`, `monitor/ServiceHelper.java`, `monitor/AppUsageMonitor.java`; tests `MonitoringRestartTest`
  - Root cause: `BOOT_COMPLETED` only re-registered alarms, and the service returned early on the null intent Android sends when it restarts it.
  - Fix: both start monitoring when it is switched on and permissions are granted. Usage access is now read from AppOps, because usage data can be empty right after a reboot.

- [x] **"Keep protection on": switching accessibility off is no longer a quick bypass (phases 0–2)** ✅ 2026-12-20
  - Plan: `.claude/plan/accessibility-turn-off-protection.md`
  - Files: `accessibility/AccessibilityGuard.java` (+ `Policy`, `Restorer`, `GuardNotifier`, `AccessibilityStatus`), `bridge/AccessibilityGuardModule.java`, `components/Customize/KeepProtection*.js`, `components/Permissions/KeepProtectionExit.js`
  - Opt-in, off by default. Break turns its accessibility service back on after `adb shell pm grant com.Break android.permission.WRITE_SECURE_SETTINGS`; without that it sends a reminder. Max 3 turn-ons in 10 minutes. Other apps' services are kept.
  - Way out: 5-minute pause, in Customize or on the repair screen.
  - Also fixed: the pause popup's two explanation lines were invisible (also in deletion prevention).

- [x] **"Keep protection on", phases 3–5: settings-page pause, pauses while off, onboarding choice, privacy copy** ✅ 2026-12-20
  - Files: `accessibility/AccessibilityPagePause.java`, `AccessibilityPageDetector.java`, `AccessibilityOffNotice.java`, `monitor/FallbackPolicy.java`, `uninstall/PauseScreen.java`, `onboarding/OnboardingStore.java`, `components/Permissions/PermissionsScreen.js`
  - Break's page in Android's accessibility settings shows the 60-second pause (and the phrase, if set). It never shows right after turning the service on. With the ADB setup done, its button opens the 5-minute way out in Break.
  - While accessibility is off, apps with a pause or Reels/Shorts blocking pause on every open and at least every 5 minutes. Free break, modes and switched-off apps are respected.
  - Monitoring now also starts when Break opens on the repair screen; before, only Home started it.
  - Privacy copy said "no data read" and "no network connection"; both were wrong and are corrected.

- [x] **B29: Staying in one app for over a minute counted as leaving and reopening it** ✅ 2026-12-20
  - Files: `monitor/ForegroundTracker.java` (new), `monitor/AppUsageMonitor.java`; tests `ForegroundTrackerTest`
  - Symptom: the opening pause could return after about a minute, even when set to "once per open" or "every 10 minutes".
  - Root cause: the app on screen was worked out from the last 60 seconds of Android's app-switch events. With no switches it became unknown, which ended the session.
  - Fix: keep the last known app until an event changes it.

- [x] **B16: Overnight modes never switch back to default** ✅ 2026-06-28
  - Files: `android/app/src/main/java/com/breqk/mode/ModeManager.java`, `bridge/SettingsModule.java`
  - Symptom: Bedtime (22:00–07:00) auto-activated at night but never deactivated in the morning — stuck on, no fallback to default.
  - Root cause: `registerScheduleAlarms` applied `if (endMillis <= startMillis) endMillis += 24h` after `getNextAlarmTime()` already returned the next future time. When START fired and re-registered, START→tomorrow 22:00, END→tomorrow 07:00, then the adjustment pushed END to the *day after* — so the END alarm never fired the next morning. Compounded by `SettingsModule.saveModes` never re-registering alarms (schedule edits only applied after reboot).
  - Fix applied: removed the overnight adjustment (register START/END as independent next-future occurrences); `saveModes` now calls `ModeManager.reregisterAllAlarms`. Added a `Testing` mode + editor "Quick test" button to arm a near-future window for verifying the switch-on/switch-back cycle. Added disableable mode notifications (global `mode_notifs_enabled` toggle + per-mode persistent "active" badge).

- [x] **B23: New users could not finish onboarding** ✅ 2026-12-19
  - Files: `prefs/BreakPrefs.java`, `mode/ModeManager.java`, `onboarding/OnboardingStore.java`; tests `OnboardingStoreTest`
  - Symptom: ~2 min after first launch, "Finish setup" / "Activate pauses" failed with "Switch to Default mode before activating setup", and Instagram was blocked before the user had chosen anything.
  - Root cause: the seeded "Testing" mode shipped with a daily schedule starting 2 min after install. It activated mid-setup, and setup only completes in Default mode.
  - Fix: fresh installs seed no schedules; schedules cannot activate while setup is pending (`OnboardingStore.isSetupPending`), and one already active is released.

- [x] **B24: An app's "Enable" switch did not stop its interventions** ✅ 2026-12-19
  - Files: `prefs/BreakPrefs.java` (`isFeatureEnabled`), `components/shared/activeModeSettings.js` (`resolveAppPolicy`), Home, AppDetail, ModesScreen; tests `BreakPrefsMasterSwitchTest`, `resolveAppPolicy.test.js`
  - Symptom: with Enable off, YouTube still showed the pause. In Study mode Home listed Instagram as "Off" while it was being paused.
  - Root cause: native never read the `enabled` key.
  - Rule (native and JS must agree): the mode's own `enabled` decides when present; otherwise features the mode sets win, and base features need base `enabled` not false.

- [x] **B25: Crash when reopening Break after Android reclaimed it in the background** ✅ 2026-12-19
  - Files: `MainActivity.java`
  - Root cause: react-native-screens cannot restore fragments; `onCreate` passed `savedInstanceState` through.
  - Fix: `super.onCreate(null)`. On a restore the old launch link is dropped too.
  - Reproduce: open Break, go to the launcher, `adb shell run-as com.Break kill -9 <pid>`, tap the icon.

- [x] **B26: Screen time over-counted, then dropped** ✅ 2026-12-19
  - Files: `monitor/ForegroundTimeCalculator.java` (new, pure Java), `monitor/ScreenTimeTracker.java`; tests `ForegroundTimeCalculatorTest`
  - Symptom: Home went from 1h59m to 1h11m in 12 minutes; Instagram from 55m to 1m.
  - Root cause: a visit ended by the screen turning off may record only ACTIVITY_STOPPED. Only PAUSED was handled, so the visit kept growing and was discarded at the next open.

- [x] **B27: Deep link, browser and Reflections faults** ✅ 2026-12-19
  - `Break://browser/<unknown>` crashed the app (any web page could send it) → message screen.
  - The launch link replayed after setup/repair, so "Go to Home" opened the Browser → `components/shared/launchLink.js` uses it once.
  - Cold start from a widget link had no Home behind the Browser → `initialRouteName` in the linking config.
  - The "no Shorts" browser showed Shorts: the CSS targeted desktop YouTube, phones get m.youtube.com → mobile selectors in `injections.js`.
  - Leaving a saved reflection threw "destroy is not a function" (`useEffect(load)` returned a promise).

- [x] **Onboarding UI pass** ✅ 2026-12-19
  - Side padding, readable status bar, AA-contrast text, pinned buttons, permission counter and reassurance card, Usage Access opens Break's own page, Home setup button and Usage Access prompt.

- [x] **B21: YouTube "Time is up!" overlay flickered away ~100 ms after showing** ✅ 2026-12-15
  - Files: `ReelsInterventionService.java`, `shortform/detection/YouTubeShortsRules.java`; tests in `YouTubeShortsRulesTest.exitVerdict_*`
  - Symptom: with the scroll budget exhausted, every Shorts swipe showed the overlay and removed it within ~100 ms (4 show/dismiss cycles in one device run) — the budget never actually stopped the user.
  - Root cause: the overlay becomes the active window. The TYPE_VIEW_SCROLLED slow path read `getRootInActiveWindow()` (= com.Break), found no Shorts player, called `resetReelsState()`, which dismissed the overlay. B19 had guarded only the STATE_CHANGED path.
  - Fix: new pure rule `YouTubeShortsRules.canTrustExitVerdict(activeRootPkg)` (true only for a YouTube root), used by both the STATE_CHANGED and scroll paths. Logcat: `[YT_SHORTS] SCROLL while in Shorts but active root pkg=... keeping state`.

- [x] **B22: App crashed on first launch after install/update; Android then disabled accessibility** ✅ 2026-12-15
  - Files: `android/app/src/main/AndroidManifest.xml`
  - Symptom: `ClassNotFoundException: com.Break.lock.UninstallExpiryReceiver` on first launch after an install. Android turns off a crashed app's accessibility service, so all Reels/Shorts blocking silently stopped.
  - Root cause: commit `bea60ea` deleted the class but left its `<receiver>` (BOOT_COMPLETED) in the manifest. Android 15+ delivers BOOT_COMPLETED when an app leaves the stopped state, and on every reboot.
  - Fix: removed the dead receiver entry. All other manifest components were audited and have classes.

- [x] **B20: Reels "Lock In" popup appeared on top of the launch intercept** ✅ 2026-12-14
  - Files: `ReelsInterventionService.java`, `shortform/AppEventRouter.java`, `monitor/LaunchInterceptor.java`
  - Symptom: opening Instagram showed the Lock In button over the launch intercept overlay.
  - Root cause: Instagram auto-scrolls Home on open; that scroll tripped the Reels trigger while the intercept was still up.
  - Fix: `triggerIntervention()` returns early when `eventRouter.isLaunchInterceptShowing()` (new `LaunchInterceptor.isShowing()`). Logcat tag `[LOCKIN_SUPPRESSED]`. Not yet verified on device.

- [x] **B19: YouTube Shorts detection never stuck — no budget, no intervention** ✅ 2026-12-14
  - Files: `shortform/detection/YouTubeDetector.java`, `shortform/detection/YouTubeShortsRules.java` (new, pure Java), `shortform/platform/youtube/YouTubeViewIds.java`, `shortform/FullScreenCheck.java`, `ReelsInterventionService.java`; tests `src/test/java/com/breqk/shortform/detection/YouTubeShortsRulesTest.java` + fixtures `src/test/resources/fixtures/youtube/*.xml`
  - Symptom: with Shorts Detection on (and the B17 stale-bundle fix in place), scrolling YouTube Shorts never accumulated budget or showed the intervention. Instagram Reels worked.
  - Root cause: three "YouTube floating overlay" guards in `ReelsInterventionService` treated a **framework class name** as proof of a background overlay window. On YouTube 21.47 (a) the real window root is the DecorView, which reports `android.widget.FrameLayout`, and (b) Home↔Shorts tab switches fire STATE_CHANGED with `android.view.ViewGroup`. So: the scroll slow path dropped every Shorts swipe (`[BG_PLAYER] ... skipping`), `isStillInReels()` reset state on the first heartbeat tick (~1s after any detection), and every tab-switch STATE_CHANGED was ignored. Device evidence: only one TYPE_APPLICATION YouTube window exists. The "overlay" those guards were written for was really `reel_time_bar`, a window-sized `[0,0][1008,2244]` node present on **every** YouTube screen, used as a Tier 2 "Shorts" signal. Also stale: `youtube_controls_seekbar` no longer exists (Shorts now has its own SeekBar), and the Shorts action buttons are no longer in the a11y tree (Tier 3B dead).
  - Fix applied: detection now mirrors Instagram — one rule in pure `YouTubeShortsRules`: a Shorts **player container** (`reel_recycler` / `reel_player_page_container` / `reel_watch_player` / `reel_watch_fragment_root`, + legacy `shorts_*`) must be visible, full-screen and in the active app window. Removed Tier 2 (`reel_time_bar`), Tier 3 text scan, Tier 3B action buttons, the seekbar guards, `shorts_shelf_container`, and all three framework-class root guards. STATE_CHANGED while in Shorts only exits when the active root is YouTube (our overlay being active can't dismiss itself).
  - Tests: `YouTubeShortsRulesTest` replays 10 sanitized `uiautomator` captures (3 Shorts entry paths; Home, Home Shorts shelf, Home after leaving Shorts, long-form, mini-player, search, Subs) + synthetic invisible / background-window / not-full-screen cases. Re-adding `reel_time_bar` makes 4 tests fail.
  - Re-capture fixtures when YouTube changes layout: see header of `YouTubeViewIds.java`.

- [x] **B15 (PRIORITY 1): YouTube "Lock In" overlay persists on home / long-form after leaving Shorts** ✅ 2026-12-14 (fixed by B19)
  - Files: `android/app/src/main/java/com/Break/shortform/detection/YouTubeDetector.java`, `ReelsInterventionService.java`, `shortform/budget/BudgetHeartbeat.java`
  - Symptom: With scroll budget exhausted on YouTube only, opening a Short and then leaving it (tap Home tab, open a long-form video, etc.) leaves the "Time is up! Lock In" overlay attached on the YouTube home feed and long-form video player. It never dismisses on its own.
  - Root cause: `YouTubeDetector` Tier 3 (`scanNodeForShortsText`, lines 256-287) walks the accessibility tree for any "shorts" text — and matches YouTube's persistent **bottom-nav "Shorts" tab** even when the user has clearly left the Shorts player. `ReelsInterventionService.handleReelsScrollEvent()` and `isStillInReels()` therefore think the user is still in Shorts → no `resetReelsState()` → no `dismissIntervention()`. Compounded by empty `SHORTS_CLASS_NAMES` (Tier 0 never fires), `STICKY-FIX-HEARTBEAT` (heartbeat refuses to dismiss while overlay is up), and the framework-class STATE_CHANGED early-return that swallows real exit transitions.
  - Fix: see plan `.claude/plan/youtube-shorts-overlay-persistence-fix.md`. Three layers: (1) add `YouTubeDetector.detectStrict()` (Tier 1+2 only, no text walk) and use it for "still-in" / exit checks; (2) tighten Tier 3 with bounds check (reject nodes < 30% screen height or in bottom 15%) + seekbar-absence sanity; (3) replace `BudgetHeartbeat` `STICKY-FIX-HEARTBEAT` unconditional-true with a 2-tick failure counter using the strict detector.
  - Effort: 2-3 hours including manual QA on a real device.
  - **Resolved 2026-12-14 by B19:** the Tier 3 text scan (and Tier 2 / 3B) no longer exist, and `isStillInReels()` / heartbeat / STATE_CHANGED all use `detectStrict()` = the player-container rule, so the bottom-nav "Shorts" tab can't keep the user "in Shorts". Covered by `YouTubeShortsRulesTest.b15_*` and the `home_after_leaving_shorts.xml` fixture.

- [x] **B17: Mode `setting_overrides` were never applied — modes did not take over** ✅ 2026-07-14
  - Files: `prefs/BreakPrefs.java`, `monitor/AppUsageMonitor.java`, `monitor/UsageStatsQuery.java` (new), `service/BreakVpnService.java`, `bridge/SettingsModule.java`, `bridge/VPNModule.java`, `components/shared/useDefaultModeGate.js` + `ModeGateBanner.js` (new), `components/Customize/customize.js`, `components/AppDetail/AppDetail.js`, `components/Home/ActiveModeBanner.js` (new)
  - Root cause: `BreakPrefs.getEffectiveSettingInt()` — the resolver for a mode's `setting_overrides` — had **zero callers**. Every settings read hit raw SharedPreferences, so Study/Bedtime's `delay_time_seconds: 20` was persisted, shown in the mode editor, and then ignored at runtime. Only `policy_overrides` worked (via `isFeatureEnabled`).
  - Fix applied: all settings reads now resolve through the active mode (precedence: **active mode → per-app → base global**). `AppUsageMonitor.reloadSettings()` re-reads its cached values on every mode transition, wired to the `UPDATE_BLOCKED_APPS` dispatch that `ModeManager.activate()` already sends.
  - Also: **base settings are now editable ONLY in Default mode.** Customize + AppDetail go read-only behind a `ModeGateBanner` ("Switch to Default mode to change these settings") whenever another mode is active, and every native setter enforces the same rule independently (`[MODE_GATE]`; Promise setters reject with `MODE_ACTIVE`). Not gated: the Modes screen, the derived `blocked_apps` cache, and the safety locks (uninstall / settings / content-filter double-safe). Home's one-line mode text became a mode-coloured `ActiveModeBanner` with an **End** button — the escape hatch back to Default.
  - Note: `UsageStatsQuery.java` extracted from `AppUsageMonitor` (which crossed the 1500-line hard limit; test_060).
  - Verification: static 24 PASS / 0 FAIL, jest 40/40, Java compiles clean. **Device QA still pending** — exercise a scheduled mode activating while Customize is open.
  - **⚠ Superseded 2026-07-24 by B18** — the Default-mode lock (`ModeGateBanner` / `MODE_ACTIVE`) it introduced was removed; see below.

- [x] **B18: Home screen edits the ACTIVE mode; base-settings lock + mode-editor page removed** ✅ 2026-07-24
  - Files: `prefs/BreakPrefs.java`, `bridge/SettingsModule.java`, `MainApplication.kt`, `mode/ModeSchedulerReceiver.java`, `components/shared/activeModeSettings.js` (new), `components/AppDetail/AppDetail.js`, `components/Customize/customize.js`, `components/Modes/ModesScreen.js`, `components/Modes/ModeMetaSheet.js` + `.styles.js` (new); **deleted** `components/Modes/ModeEditorModal.js` (+styles), `components/shared/useDefaultModeGate.js`, `components/shared/ModeGateBanner.js` (+styles)
  - Root cause: home edits wrote to base `app_policies`/prefs, but the active mode's `policy_overrides` (Default ships its own) mask base in resolution — so the write was invisible ("doesn't save to the mode").
  - Fix applied: home screens now edit **whatever mode is active** (activate-to-edit) via `saveAppSettingsToActiveMode` → `saveModes` (which re-syncs blocked_apps live). Removed the read-only lock (`isBaseSettingsEditable`/`assertBaseSettingsEditable` are inert stubs) and the full mode-editor page (replaced by a metadata-only `ModeMetaSheet`: name/icon/color/schedule). No data migration needed — the active mode's `policy_overrides` are read first and were already authoritative (base was masked), so nothing resets. Per-mode: per-app blocking + reels + forced-pause; global: scroll budget, browser safety, deletion prevention, settings-lock.
  - Verification: eslint 0 errors, jest 38/38, static test_021 PASS / test_041 SKIP, `:app:compileDebugJavaWithJavac` clean. **Device QA pending** — editing a non-default mode from Home takes effect live, one forced-pause per mode, fresh install keeps Default's curated behavior.

- [x] **B16: YouTube intercept fired twice (delay overlay + typing coach stacked)** ✅ 2026-07-13
  - Files: `coach/YouTubeCoachGate.java` (new), `ReelsInterventionService.java`, `monitor/AppUsageMonitor.java`, `monitor/PopupDecision.java`, `prefs/BreakPrefs.java`, `bridge/SettingsModule.java`, `components/AppDetail/*`
  - Fix applied: the typing coach is now YouTube's App Open Intercept STYLE — exactly one surface fires. Coach ON (toggle in AppDetail → App Open Intercept): typing gate at launch + re-fires every X minutes (per-app "Re-show overlay" interval; once-per-open disables re-fire); AppUsageMonitor suppresses the delay overlay (`[COACH_OWNS]`). Coach OFF: normal delay overlay, like Instagram. Trigger logic extracted to `YouTubeCoachGate` (service was >1500 lines). Unit tests: `PopupDecisionTest` 29/29.

- [x] **B2: Migrate BreakVpnService away from VpnService** ✅ 2026-04-30
  - File: `android/app/src/main/java/com/Break/service/BreakVpnService.java`
  - Fix applied: Changed `extends VpnService` → `extends Service`. Removed `BIND_VPN_SERVICE` permission from AndroidManifest. Replaced VPN service declaration with a plain foreground service (`foregroundServiceType=specialUse`). Removed VPN intent-filter. Updated notification channel to `"BreakMonitoring"`, notification text to `"Break Active"`. Renamed actions to `START_MONITORING`/`STOP_MONITORING`. Stubbed `requestVpnPermission()` as a no-op in `VPNModule.java`.

- [ ] **B3: Set up agentic review system
  - File: `android/app/src/main/java/com/Break/service/BreakVpnService.java`
  - Problem: We need to set up a system that can review the app and provide feedback on the code.
  - Fix: Set up emulator and run the app on it with instagram installed and logged in. Create script to run the app and provide feedback on the code. Use agents to run tests and see what the issue is and provide feedback on the code.
  - Effort: 2 days

- [x] **B5: Set real versionCode/versionName** ✅ 2026-06-26
  - File: `android/app/build.gradle` (lines 85-86)
  - Problem: `versionCode 1` and `versionName "1.0"` — Play Store requires incrementing versionCode on every upload.
  - Fix applied: Baseline set to `versionCode 100` / `versionName "1.0.0"`. Release convention: increment the patch number of `versionName`, and set `versionCode` to `versionName` with the dots removed (`1.0.0`→100, `1.0.1`→101, … `1.0.9`→109, `1.0.10`→1010, `1.0.11`→1011). versionCode strictly increases on every upload.

- [ ] **B8: Generate release signing keystore**
  - File: `android/app/build.gradle` (line 106)
  - Problem: Release builds use the debug keystore. Once uploaded to Play Store, you can never change the key pair.
  - Fix: Generate a production keystore with `keytool -genkeypair -v -keystore Break-release.keystore -alias Break -keyalg RSA -keysize 2048 -validity 10000`. Create a `keystore.properties` file (gitignored) and reference it in `build.gradle`. Use Play App Signing if possible.
  - Effort: 30 minutes

- [ ] **B6: Remove empty TouchableOpacity in Home screen**
  - File: `components/Home/home.js` (lines 556-562)
  - Problem: Renders an empty, pressable view with no content or handler. Tapping it does nothing.
  - Fix: Delete lines 556-562 entirely (the `<View><TouchableOpacity></TouchableOpacity></View>` block).
  - Effort: 5 minutes

- [x] **B9: Disable VERBOSE_LOGGING for production** ✅ 2026-04-15
  - File: `android/app/src/main/java/com/Break/ReelsInterventionService.java`
  - Fix applied: `logVerbose()` helper gates all chatty scroll/tree-traversal `Log.d` calls behind `BuildConfig.DEBUG`. Release builds emit zero SCROLL_DECISION noise.

### 🟡 P1 — High Priority (Fix before v1.1)

- [x] **B1: Extract shared YouTube Shorts view IDs into a single constant file** ✅ 2026-04-15
  - Fix applied: Moved to `com.Break.reels.ShortFormIds`. Both `ContentFilter` and `ReelsInterventionService` now reference `ShortFormIds.YOUTUBE_SHORTS_VIEW_IDS`. A single file to update when YouTube changes IDs.

- [ ] **Integrate Firebase Crashlytics**
  - Files: `android/app/build.gradle`, `android/build.gradle`, new `google-services.json`
  - Problem: Zero crash reporting. When users report "it doesn't work", you have no data.
  - Fix: Add `com.google.firebase:firebase-crashlytics` dependency. Add `apply plugin: 'com.google.gms.google-services'` and `apply plugin: 'com.google.firebase.crashlytics'`. Create Firebase project and download `google-services.json`.
  - Effort: 2 hours

- [ ] **Integrate Firebase Analytics (basic events)**
  - Same files as Crashlytics (bundle together)
  - Events to track: `app_open`, `reels_blocked`, `shorts_blocked`, `mode_activated`, `free_break_started`, `paywall_shown`, `purchase_completed`
  - Effort: 1 hour (after Crashlytics is set up)

- [ ] **Add error boundary to React Native app**
  - File: `App.tsx`
  - Problem: A JS crash in any screen takes down the entire app. Native services keep running, but the user can't access settings.
  - Fix: Wrap the navigator in a custom `ErrorBoundary` component that shows a "Something went wrong — tap to restart" screen and logs the error.
  - Effort: 1 hour

- [ ] **B10: Make adult content domain list configurable**
  - File: `android/app/src/main/java/com/Break/ContentFilterService.java` (lines 55-68)
  - Problem: Hardcoded list, no user customization, `lower.contains(domain)` can false-positive.
  - Fix: Move to SharedPreferences or a remote config. Use proper URL parsing instead of `contains()`.
  - Effort: 3 hours

- [ ] **B11: Add TikTok to per-app policies UI**
  - File: `components/Customize/customize.js` (lines 270-273)
  - Problem: Only Instagram and YouTube are shown. TikTok is handled natively but has no settings toggle.
  - Fix: Add `{ packageName: 'com.zhiliaoapp.musically', label: 'TikTok' }` to the APPS array. Verify SettingsModule supports it.
  - Effort: 30 minutes

- [ ] **Add a TikTok browser-mode opener with JS/CSS scroll lock**
  - Files: `components/Browser/BrowserScreen.js`, `components/Browser/injections.js`
  - Problem: We need an easy fallback path that opens the browser version of a blocked app and removes scrolling so the user stays in a more intentional flow.
  - Fix: Add a one-tap browser entry point for blocked apps, inject JS/CSS to disable scroll, and verify the flow works reliably on TikTok first.
  - Effort: 2-4 hours

- [x] **Rename "VPN" terminology throughout the codebase** ✅ 2026-04-30
  - Fix applied (as part of B2): Notification text → "Break Active". Channel ID → "BreakMonitoring". Actions → START_MONITORING/STOP_MONITORING. `BreakVpnService` → `service/BreakVpnService`. `VPNModule.requestVpnPermission()` stubbed as no-op. AndroidManifest cleaned of all VPN references. Class name `VPNModule` retained for JS bridge backward compatibility.

### 🟢 P2 — Growth Features (Weeks 2-4)

- [ ] **Implement paywall with Google Play Billing**
  - New files: `BreakBilling.java`, `PaywallScreen.js`
  - Free tier: 1 app + app-open intercept only + default mode
  - Premium ($3.99/mo or $29.99/yr): Unlimited apps, Reels/Shorts blocking, custom modes, scroll budget, free break, full dashboard
  - Gate: `BreakPrefs.isPremium()` checked by ContentFilter, ModeManager, scroll budget logic
  - Effort: 3 days

- [ ] **Build dark mode**
  - Files: `components/Home/home.js`, `components/Customize/customize.js`, new `theme.js`
  - Extract color palette into a `theme.js` with light/dark variants. Use React Context to propagate. Respect system setting + manual toggle in Customize.
  - Effort: 1 day

- [ ] **Build usage streak tracker**
  - Files: New `BreakPrefs` keys, `home.js` (new card), new `StreakCard.js` component
  - Track consecutive days where total screen time < user-defined goal. Show streak count + emoji on Home. "🔥 7-day streak!"
  - Effort: 1 day

- [ ] **Build "Share my stats" card generator**
  - New component: `ShareCard.js`
  - Generate a branded image with streak count, screen time, days tracked. Share via Android share intent.
  - Effort: 2 days

- [x] **Add mode start/end notifications** ✅ 2026-06-18
  - File: `android/app/src/main/java/com/breqk/mode/ModeNotifier.java`
  - Fix applied: Created `ModeNotifier` utility class with `notifyModeStarted()` and `notifyModeEnded()`. Posts dismissible notifications on a dedicated `BreakModeAlerts` channel so users can mute mode alerts independently of the monitoring notification. Stable per-mode notification ID replaces the start alert with the end alert instead of stacking. `ModeManager` calls notifier on both scheduled (AlarmManager) and manual mode transitions.
  - Log tag: `MODE_NOTIFY` — filter: `adb logcat -s MODE_NOTIFY`

- [ ] **Build daily/weekly summary notification**
  - New file: `NotificationHelper.java`
  - "You saved 45min today by skipping Reels" — push notification at 9pm daily.
  - Effort: 1 day

- [ ] **Refactor customize.js (B12)**
  - File: `components/Customize/customize.js` (1,723 lines)
  - Break into: `ModeSection.js`, `ScrollBudgetSection.js`, `InterceptMessageSection.js`, `AppPolicyCard.js`
  - Effort: 2 hours

### 🔵 P3 — Moat Features (Month 2+)

- [ ] **Focus sessions** — "I want to be off my phone for 2 hours" with progress ring + completion celebration
- [ ] **Friend accountability** — share invite link, see each other's streaks, notification if friend relapses
- [ ] **Widget redesign** — show today's screen time + streak on home screen
- [ ] **Scheduled modes with geofencing** — auto-activate Study Mode at the library
- [ ] **iOS private beta** via Screen Time API (full rewrite of native layer)

### ⚪ Future Features (Not Urgent)

- [ ] Require a short "why do you want to open this app?" check-in before launching a blocked app
- [ ] Show a reminder of today's to-do list or goals before opening a blocked app
- [ ] Display a specific motivational image before opening a blocked app
- [ ] Add a simple browser-version launcher for blocked apps with injected JS/CSS to remove scrolling
- [ ] **Redirect on block** — instead of just showing a delay overlay, let the user configure a redirect destination (an app package name OR a URL) that launches immediately when a blocked app is intercepted. Example: blocking Instagram redirects to Kindle, blocking TikTok redirects to Duolingo. UI: per-app "Redirect to" picker in Customize. Native: `LaunchInterceptor` fires an Intent to open the redirect target after a short pause rather than just waiting. Unlocks a powerful habit-replacement pattern ("when I reach for Instagram, open my book instead").

---

## Codebase Directory

### Project Root
```
DoomScrollStopper/
├── App.tsx                          # RN entry point, navigation setup, permission gate
├── package.json                     # React Native 0.80.2, React 19.1.0
├── TASKS.md                         # ← YOU ARE HERE
├── LOGGING.md                       # Logging tag reference
│
├── components/
│   ├── Home/
│   │   ├── home.js                  # Dashboard: stats, scroll budget, free break, top apps (898 lines)
│   │   └── useDigitalWellbeing.js   # Hook: polls VPNModule for stats with 5-min TTL cache
│   ├── Customize/
│   │   ├── customize.js             # Settings: per-app toggles, modes, budget, message (1,723 lines) ⚠️ NEEDS SPLIT
│   │   └── useDebouncedSaver.js     # Hook: coalesces rapid toggle writes (7s window)
│   ├── Permissions/
│   │   └── PermissionsScreen.js     # Onboarding: permission request flow
│   └── BlockerInterstitial/
│       └── BlockerInterstitial.js   # Preview of the delay overlay (used in Customize)
│
└── android/app/src/main/
    ├── AndroidManifest.xml           # Service declarations, permissions, receivers
    ├── java/com/Break/
    │   ├── ReelsInterventionService.java      # 🔴 CORE — AccessibilityService: Reels/Shorts detection, scroll budget, overlay
    │   ├── MainApplication.kt                 # RN application class, module registration
    │   ├── MainActivity.java                  # RN host activity
    │   │
    │   ├── accessibility/
    │   │   └── AccessibilityPermissionActivity.java  # Permission gate shown before MainActivity
    │   ├── bridge/
    │   │   ├── VPNModule.java                 # RN bridge: monitoring, permissions, free break, modes, stats
    │   │   ├── SettingsModule.java             # RN bridge: settings read/write, blocked apps, modes
    │   │   └── BreakReactPackage.java          # Registers VPNModule + SettingsModule with RN
    │   ├── mode/
    │   │   ├── ModeManager.java                # Mode lifecycle, AlarmManager scheduling
    │   │   ├── ModeNotifier.java               # Posts start/end notifications for mode transitions
    │   │   └── ModeSchedulerReceiver.java      # BroadcastReceiver for AlarmManager mode triggers
    │   ├── monitor/
    │   │   ├── AppUsageMonitor.java            # Foreground polling (1s) + delay overlay injection
    │   │   ├── AppNameResolver.java            # LRU cache for package → app name resolution
    │   │   ├── LaunchInterceptor.java          # 15s mindfulness overlay on app launch
    │   │   ├── ScreenTimeTracker.java          # Digital wellbeing: screen time, unlocks, notifications
    │   │   └── ServiceHelper.java              # startForegroundServiceCompat() wrapper
    │   ├── prefs/
    │   │   └── BreakPrefs.java                 # SharedPreferences hub, policy resolution, migrations
    │   ├── service/
    │   │   └── BreakVpnService.java            # Foreground service — keeps AppUsageMonitor alive (plain Service, not VPN)
    │   ├── shortform/
    │   │   ├── AppConfig.java                  # Per-app configuration
    │   │   ├── AppEventRouter.java             # Event dispatcher with 5s config cache
    │   │   ├── ContentFilter.java              # Surgical Reels/Shorts EJECTION via GLOBAL_ACTION_BACK
    │   │   ├── FrameworkClassFilter.java       # Filters out Android framework accessibility events
    │   │   ├── FullScreenCheck.java            # Geometry constants for full-screen detection
    │   │   ├── budget/
    │   │   │   ├── BudgetHeartbeat.java        # Periodic check: still in reels? still over budget?
    │   │   │   ├── BudgetState.java            # Immutable scroll-budget snapshot
    │   │   │   ├── HomeFeedCounter.java        # Counts home-feed post scrolls (non-Reels)
    │   │   │   └── ScrollBudgetLogic.java      # Core budget arithmetic
    │   │   ├── detection/
    │   │   │   ├── InstagramDetector.java      # Instagram Reels view-ID detection
    │   │   │   ├── ShortFormDetector.java      # Interface for all platform detectors
    │   │   │   └── YouTubeDetector.java        # YouTube Shorts detection (Tier 1/2/3)
    │   │   ├── intervention/
    │   │   │   ├── InterventionOverlay.java    # Shows/dismisses the budget-exhausted popup
    │   │   │   └── ShortFormStateMachine.java  # State machine for scroll intervention flow
    │   │   ├── metrics/
    │   │   │   └── HomeFeedScrollMeter.java    # Meters non-Reels home feed scrolls
    │   │   └── platform/
    │   │       ├── FilterHandler.java          # Interface for per-platform filter handlers
    │   │       ├── Platform.java               # Enum of supported platforms
    │   │       ├── PlatformRegistry.java       # Maps package names → FilterHandler instances
    │   │       ├── facebook/
    │   │       │   ├── FacebookDetector.java
    │   │       │   ├── FacebookFilterHandler.java
    │   │       │   └── FacebookViewIds.java
    │   │       ├── instagram/
    │   │       │   ├── InstagramFilterHandler.java
    │   │       │   └── InstagramViewIds.java
    │   │       ├── snapchat/
    │   │       │   ├── SnapchatDetector.java
    │   │       │   ├── SnapchatFilterHandler.java
    │   │       │   └── SnapchatViewIds.java
    │   │       ├── tiktok/
    │   │       │   ├── TikTokDetector.java
    │   │       │   ├── TikTokFilterHandler.java
    │   │       │   └── TikTokViewIds.java
    │   │       └── youtube/
    │   │           ├── YouTubeFilterHandler.java
    │   │           └── YouTubeViewIds.java
    │   ├── uninstall/
    │   │   ├── UninstallLockOverlay.java       # Shows overlay blocking uninstall attempt
    │   │   └── UninstallScreenDetector.java    # Detects when user navigates to uninstall screen
    │   └── widget/
    │       └── BreakWidgetProvider.java        # Home screen widget provider
    │
    └── res/
        ├── layout/
        │   ├── activity_accessibility_permission.xml  # Permission gate UI
        │   ├── delay_overlay.xml                      # App-open delay overlay
        │   ├── overlay_reels_intervention.xml          # Reels/Shorts budget exhausted overlay
        │   └── widget_Break.xml                       # Home screen widget layout
        └── xml/
            ├── reels_intervention_service_config.xml   # AccessibilityService config for ReelsInterventionService
            ├── content_filter_accessibility_config.xml  # AccessibilityService config for ContentFilterService
            └── widget_Break_info.xml                   # Widget metadata
```

---

## Architecture Overview

### Data Flow

```
User toggles setting in Customize
  → SettingsModule.setAppFeature() writes to SharedPreferences (Break_prefs)
  → BreakPrefs.syncBlockedAppsFromPolicies() updates legacy blocked_apps set
  → SharedPreferences listener in VPNModule re-syncs its AppUsageMonitor
  → UPDATE_BLOCKED_APPS intent sent to BreakVpnService
  → BreakVpnService's AppUsageMonitor updates its blocked apps set
  → ReelsInterventionService reads BreakPrefs.isFeatureEnabled() on next event (5s cache)
```

### Event Processing Pipeline

```
Android OS fires AccessibilityEvent
  → ReelsInterventionService.onAccessibilityEvent()
    → AppEventRouter.onAccessibilityEvent()
      → [1] TYPE_WINDOW_STATE_CHANGED → LaunchInterceptor.onWindowStateChanged()
      → [2] TYPE_VIEW_SCROLLED / TYPE_WINDOW_CONTENT_CHANGED → ContentFilter.onContentChanged()
    → [3] (existing) handleReelsScrollEvent() for scroll budget tracking
```

### Two Independent Intervention Systems

| System | Trigger | Action | Config Flag |
|--------|---------|--------|-------------|
| **ContentFilter** (ejection) | Reels/Shorts detected via view IDs + full-screen check | `GLOBAL_ACTION_BACK` — kicks user out of Reels | `blockShortForm` / `FEATURE_BLOCK_SHORT_FORM` |
| **ReelsInterventionService** (budget) | Scroll budget exhausted after N minutes of Reels | Shows overlay popup — user must wait or leave | `reelsDetection` / `FEATURE_REELS_DETECTION` (scroll budget) |

These are **independent features**. Both can be active for the same app at the same time. ContentFilter fires regardless of budget state.

### Policy Resolution Chain

```
BreakPrefs.isFeatureEnabled(context, packageName, featureKey):
  1. Check active mode's policy_overrides for this package+feature
  2. If found → return the override value
  3. If not → check base per-app policy (app_policies JSON)
  4. If not → return false (default)
```

### Dual Monitor Architecture (⚠️ Known Risk — see B3)

```
VPNModule (React Native bridge)
  └── AppUsageMonitor instance #1   ← used ONLY for getAppName(), usage stats queries
                                       NOT started for monitoring

BreakVpnService (foreground service)
  └── AppUsageMonitor instance #2   ← runs the actual 1s polling loop
                                       manages delay overlay
                                       
Both must have synchronized blocked apps lists!
Sync mechanism: SharedPreferences.OnSharedPreferenceChangeListener + UPDATE_BLOCKED_APPS intent
```

---

## Feature Inventory

| Feature | Status | Native File | JS File | Config Key |
|---------|--------|-------------|---------|------------|
| App-open 15s pause | ✅ Working | LaunchInterceptor.java | customize.js | `FEATURE_LAUNCH_POPUP` / `app_open_intercept` |
| Instagram Reels block | ✅ Working | ContentFilter.java | customize.js | `FEATURE_BLOCK_SHORT_FORM` / `reels_detection` |
| YouTube Shorts block | ⚠️ Fragile | ContentFilter.java, ReelsInterventionService.java | customize.js | Same as above |
| TikTok full-app block | ✅ Working | ContentFilter.java | ❌ No UI toggle (B11) | Same as above |
| Scroll budget | ✅ Working | ReelsInterventionService.java, AppUsageMonitor.java | customize.js, home.js | `scroll_allowance_minutes`, `scroll_window_minutes` |
| Free break (20-min daily) | ✅ Working | VPNModule.java | home.js, customize.js | `free_break_enabled`, `free_break_active` |
| Custom modes (Study, Bedtime) | ✅ Working | ModeManager.java, BreakPrefs.java | customize.js | `modes` JSON, `active_mode` |
| Scheduled modes (AlarmManager) | ✅ Working | ModeManager.java, ModeSchedulerReceiver.java | customize.js | Mode schedule JSON |
| Browser adult content blocker | ✅ Working | ContentFilterService.java | — (no UI) | Hardcoded domain list |
| Deletion prevention (uninstall pause overlay) | ✅ Working | UninstallScreenDetector.java, UninstallLockOverlay.java | customize.js (Prevent deletion toggle) | `uninstall_lock_enabled` |
| Typed-phrase deletion safeguard (optional) | ✅ Implemented 2026-10-12 (device verification pending) | UninstallPhrase.java, UninstallLockOverlay.java, BreakPrefs.java, SettingsModule.java | DeletionPhraseSection.js ("Require phrase to delete") | `uninstall_phrase_enabled`, `uninstall_phrase` (never logged) |
| 24-hour Uninstall Lock | ✅ Implemented 2026-05-05 | UninstallLockManager.java, UninstallExpiryReceiver.java | DangerZone.js, useUninstallLock.js | `uninstall_lock_enabled`, `delete_request_at_wall`, `delete_request_expires_at` |
| Settings Change Lock (opt-in per-scope edit lock) | ✅ Implemented 2026-06-22 (not built/run) — replaced Commitment Cooldown | lock/SettingsLockManager.java, bridge/SettingsModule.java | Customize/useSettingsLock.js, SettingsLockGate.js, SettingsLockSection.js, customize.js, AppDetail/AppDetail.js | `settings_lock_enabled`, `settings_lock_duration_ms`, `settings_lock_until` |
| Screen time dashboard | ✅ Working | ScreenTimeTracker.java | home.js, useDigitalWellbeing.js | UsageStatsManager |
| Top apps by usage | ✅ Working | ScreenTimeTracker.java | home.js | UsageEvents |
| Unlock count | ✅ Working (API 28+) | ScreenTimeTracker.java | home.js | KEYGUARD_HIDDEN events |
| Notification count | ⚠️ OEM-dependent | ScreenTimeTracker.java | home.js | NOTIFICATION_SEEN events |
| Home screen widget | 🟡 Partial | widget_Break.xml, widget_Break_info.xml | — | Layout exists, minimal logic |

---

## Bug Inventory

### 🔴 Critical (Launch Blockers)

| ID | Bug | File | Line(s) | Status |
|----|-----|------|---------|--------|
| B15 | YouTube "Lock In" overlay persists on home / long-form after leaving Shorts (Tier 3 matches bottom-nav Shorts tab) | shortform/detection/YouTubeDetector.java + ReelsInterventionService.java | — | [x] FIXED 2026-12-14 (via B19) |
| B2 | BreakVpnService extends VpnService but never tunnels — Play Store rejection risk | service/BreakVpnService.java | — | [x] FIXED 2026-04-30 |
| B3 | Dual AppUsageMonitor instances can desync — intermittent overlay failure | bridge/VPNModule.java + service/BreakVpnService.java | 81, 55 | [ ] TODO |
| B4 | Null action in onStartCommand crashes on OS service restart | service/BreakVpnService.java | — | [x] FIXED 2026-04-30 |
| B5 | versionCode=1 blocks future Play Store updates | build.gradle | 85-86 | [x] FIXED 2026-06-26 |
| B8 | Release builds use debug keystore — permanent key lock-in | build.gradle | 106 | [ ] TODO |
| B16 | UI edits "don't save" — AppDetail saved to Default mode while no mode was active (load/enforcement read base policies); per-app delay overwrote the mode-wide delay for every app; scroll budget persisted with 1–30 / 15–120 clamps the UI exceeds | shared/activeModeSettings.js + prefs/BreakPrefs.java + bridge/SettingsModule.java + bridge/VPNModule.java | — | [x] FIXED 2026-12-14 (not yet verified on device) |
| B19 | YouTube Shorts never detected while scrolling — framework-class "overlay" guards rejected YouTube's real DecorView root + tab-switch events; `reel_time_bar` (on every screen) was a Shorts signal | ReelsInterventionService.java + shortform/detection/YouTubeDetector.java + YouTubeShortsRules.java + YouTubeViewIds.java | — | [x] FIXED 2026-12-14 (verified on Pixel 9 Pro XL, YouTube 21.47) |
| B21 | YouTube "Time is up!" overlay dismissed ~100 ms after showing — scroll slow path read our own overlay as the active root and reset Shorts state | ReelsInterventionService.java + YouTubeShortsRules.java | — | [x] FIXED 2026-12-15 |
| B22 | Crash on first launch after install/reboot (dead `UninstallExpiryReceiver` in manifest) → Android disabled the accessibility service | AndroidManifest.xml | — | [x] FIXED 2026-12-15 |
| B17 | YouTube Shorts toggle had no effect — stale committed `assets/index.android.bundle` ran old save JS whenever Metro was unreachable; active Default mode kept `reels_detection=false` | android/app/src/main/assets/ + .gitignore + tests/static/test_085 | — | [x] FIXED 2026-12-14 (re-toggle on device to confirm) |

### 🟡 High

| ID | Bug | File | Line(s) | Status |
|----|-----|------|---------|--------|
| B1 | YOUTUBE_SHORTS_VIEW_IDS duplicated between two files | ContentFilter.java + ReelsInterventionService.java | 86-94 | [x] FIXED 2026-04-15 |
| B6 | Empty TouchableOpacity renders invisible tappable area | home.js | 556-562 | [ ] TODO |
| B7 | source.recycle() before slow path — fragile control flow | ContentFilter.java | 211 | [ ] TODO |
| B9 | VERBOSE_LOGGING=true in production — battery drain | ReelsInterventionService.java | — | [x] FIXED 2026-04-15 |
| B10 | Hardcoded adult content domains, no user config, false-positive risk | ContentFilterService.java | 55-68 | [ ] TODO |

### 🟢 Low

| ID | Bug | File | Line(s) | Status |
|----|-----|------|---------|--------|
| B11 | TikTok missing from per-app policies UI | customize.js | 270-273 | [ ] TODO |
| B14 | Scroll-budget overlay disappears ~2s after showing — heartbeat's isStillInReels() sees overlay as active window (pkg=com.Break), not Instagram | ReelsInterventionService.java | ~1560 | [x] FIXED 2026-04-13 |
| B12 | customize.js is 1,723 lines — needs splitting | customize.js | all | [ ] TODO |
| B13 | No React Native error boundary | App.tsx | — | [ ] TODO |

---

## Fragility Map

> **How to read:** 🔴 = breaks easily (external dependency changes), 🟡 = moderate risk, 🟢 = stable. "Fragility" measures how likely the component is to break WITHOUT any code changes on our side.

| Component | Fragility | Why | Mitigation |
|-----------|-----------|-----|------------|
| **YouTube Shorts detection** | 🔴 **HIGH** | YouTube frequently changes view IDs in app updates. The `YOUTUBE_SHORTS_VIEW_IDS` array becomes stale every few months. Tier 2 heuristic (`reel_time_bar`) is a fallback but also fragile. | Monitor `adb logcat -s REELS_WATCH` after YouTube updates. Add Crashlytics breadcrumbs for detection success rate. Consider a remote-config list of IDs. |
| **Instagram Reels detection** | 🟡 **MEDIUM** | Instagram has been stable with `clips_viewer_view_pager` and `clips_viewer_pager`, but one rename would break detection. | Same monitoring strategy. Two ID variants already provide resilience. |
| **TikTok detection** | 🟢 **LOW** | The entire app is short-form video — no view ID detection needed. ContentFilter ejects on any scroll event when blockShortForm=true. | Basically unbreakable unless TikTok fundamentally changes their app architecture. |
| **Browser content filter** | 🟡 **MEDIUM** | Depends on browser URL bar view IDs (16 browsers mapped). Browser updates can change these. Chrome is stable; smaller browsers are less predictable. | The fallback path uses event.getText() for URL extraction. Consider using AccessibilityNodeInfo text traversal. |
| **AccessibilityService itself** | 🟡 **MEDIUM** | Android OS updates can change AccessibilityService behavior. Android 14 tightened background service restrictions. Android 15+ may add further restrictions. | Test on latest Android beta before each OS release. |
| **SharedPreferences as IPC** | 🟢 **LOW** | Multiple processes/threads write to `Break_prefs`. SharedPreferences uses apply() (async) which is safe for single-process. Multi-process access would be unsafe but we're single-process. | Stay single-process. If ever going multi-process, migrate to DataStore or ContentProvider. |
| **AlarmManager scheduling** | 🟢 **LOW** | ModeManager correctly handles Android 12+ exact alarm permission checks and falls back to inexact alarms. | Already handles SecurityException gracefully. |
| **React Native bridge** | 🟢 **LOW** | Standard ReactMethod pattern. RN 0.80.2 is stable. | Keep bridge methods simple. Avoid complex data types across the bridge. |
| **Full-screen bounds check** | 🟢 **LOW** | Four-signal validation (visibility + width + height + top offset) is robust. Thresholds (90% width, 70% height, 200px top) account for status/nav bars. | Only breaks if an app renders Reels in a non-standard container. Hasn't happened yet. |

### External Dependencies & Their Risk

| Dependency | Version | Risk | Notes |
|------------|---------|------|-------|
| React Native | 0.80.2 | 🟢 Low | Current stable. No need to upgrade immediately. |
| React | 19.1.0 | 🟢 Low | Latest. No compatibility issues noted. |
| @react-navigation/* | 7.x | 🟢 Low | Stable major version. |
| @react-native-community/slider | 4.5.7 | 🟢 Low | Simple component, rarely breaks. |
| react-native-webview | 13.16.1 | 🟢 Low | Used for "Open Instagram (Safe Mode)" browser. |
| react-native-svg | 15.15.3 | 🟢 Low | Used for icons only. |

---

## Monetization Plan

### Free vs Premium Split

```
FREE TIER                          PREMIUM ($3.99/mo or $29.99/yr)
──────────────────────────         ──────────────────────────────────
✅ 1 app (Instagram OR YouTube)        ✅ Unlimited apps
✅ App-open intercept only             ✅ Reels/Shorts surgical blocking - ONLY IG(5m/60m)
✅ Default mode only                   ✅ Custom modes (Study, Bedtime, etc.)
✅ Scroll budget - ONLY IG(5m/60m)     ✅ Scroll budget + Free Break
❌ No usage dashboard                  ✅ Full digital wellbeing dashboard
❌ No streak tracking                  ✅ Streak tracking + share cards
```

### Implementation Checklist

- [ ] Add Google Play Billing Library dependency
- [ ] Create `BreakBilling.java` — product fetch, purchase flow, entitlement cache
- [ ] Add `BreakPrefs.isPremium()` — checks cached entitlement
- [ ] Gate ContentFilter (Reels ejection) behind premium check
- [ ] Gate ModeManager (custom modes) behind premium check
- [ ] Gate scroll budget UI and logic behind premium check
- [ ] Build PaywallScreen.js — feature comparison, purchase button, restore button
- [ ] Handle subscription lifecycle: renew, cancel, grace period, billing retry
- [ ] Test on Play Console internal test track

### Revenue Targets

| Metric | Month 1 | Month 3 | Month 6 |
|--------|---------|---------|---------|
| Installs | 500 | 3,000 | 15,000 |
| Conversion | 8% | 6% | 5% |
| Premium subs | 40 | 180 | 750 |
| MRR | $160 | $720 | $3,000 |

---

## Growth Strategy

### Content Pillars

| Pillar | Platform | Format | Frequency |
|--------|----------|--------|-----------|
| "Before vs After" | TikTok, Reels, Shorts | 15-30s vertical video | 3x/week |
| Screen time reveals | Instagram Stories, X | Screenshot + caption | Daily |
| Build in public | X (Twitter) | Text + screenshot thread | 2x/week |
| Founder story | TikTok, Reddit | 60s storytelling video | 1x/week |
| Educational | YouTube, Reddit | 3-5min explainer | 2x/month |

### Launch Channels

- **Reddit:** r/digitalminimalism, r/nosurf, r/androidapps, r/productivity — lead with value, link app only when asked
- **Product Hunt:** Tuesday launch, GIF demos, engage maker community 2 weeks before
- **X (Twitter):** Build-in-public threads, engage @HumaneByDesign, @CalNewport communities
- **TikTok:** Hook format: "POV: you try to open Instagram but your custom app blocks you"

### Viral Mechanics to Build

- [ ] Share card generator — branded image with streak + screen time
- [ ] Referral system — "Invite a friend → both get 1 week Premium free"
- [ ] Weekly push — "You were in the top 10% of focused users this week"

---

## Key Design Decisions

### Why AccessibilityService instead of VPN-based blocking?
- VPN approach (like DNS filtering) blocks the ENTIRE app. We need to surgically block Reels while keeping DMs, profiles, etc. working.
- AccessibilityService can inspect the UI tree and detect specific views (Reels viewer).
- AccessibilityService is also used for the app-open interception (detecting window state changes).
- Trade-off: Fragile to app updates (view IDs change). But the alternative (VPN) can't distinguish Reels from the rest of Instagram.

### Why SharedPreferences instead of a database?
- The data is small (a few KB of JSON policies and flags).
- SharedPreferences is synchronous and available from both the RN bridge and native services.
- It's the simplest IPC mechanism for our single-process architecture.
- Migration path: If we ever need structured queries or multi-process access, move to Room + ContentProvider.

### Why two AppUsageMonitor instances?
- **Historical accident**, not a design choice. VPNModule created one for usage stats queries. BreakVpnService created another for the polling loop.
- The correct fix is to make VPNModule's instance query-only (no polling) and have BreakVpnService own the only running monitor. This is already the case in practice — VPNModule's monitor is never started for monitoring.
- The risk is blocked-apps desync. Mitigated by SharedPreferences listener + UPDATE_BLOCKED_APPS intent.

### Why the 5-second config cache in AppEventRouter?
- Accessibility events fire hundreds of times per second during scroll.
- Reading SharedPreferences on every event would be a performance disaster.
- 5 seconds is a good balance: settings changes take effect within 5s (imperceptible to user, perceptible to developer during testing).

### Why debounced saves (7s) in Customize?
- Users rapidly toggle switches during initial setup. Each toggle triggers a SharedPreferences write + service restart.
- Without debouncing: 10 rapid toggles = 10 writes + 10 service notifications in 2 seconds.
- With 7s debounce: 10 rapid toggles = 1 coalesced write after the user stops toggling.
- Flush on blur/background ensures no writes are ever dropped.
