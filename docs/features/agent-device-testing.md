# Feature draft — Agent-driven device testing

> **Status:** DRAFT / idea stage — nothing implemented yet.
> **Branch:** `feature/agent-device-testing`
> **Started:** 2026-12-14
> **Goal:** An AI agent builds Break, installs it on a phone or emulator, drives
> it (and YouTube / Instagram), checks what actually happened, and reports
> pass/fail with evidence, so a human no longer has to do manual testing.

---

## 1. Why now — what manual testing kept missing

Two bugs from 2026-12-14 show the gap. Both were only found by an agent reading
device state over `adb`, not by tapping through the UI:

| Bug | What a human saw | What the device actually showed |
|-----|------------------|---------------------------------|
| UI edits "don't save" | Toggle reverts | Save wrote one prefs layer, load/enforcement read another |
| YouTube Shorts toggle dead | Toggle does nothing | Phone ran a **stale bundled JS** from Nov 2, not Metro's code |

What found them: dumping `shared_prefs/Break_prefs.xml` with `run-as`,
filtered `logcat`, and checking what was inside the APK. An agent can do all of
that on every run, faster and more consistently than a person. This feature turns that
one-off debugging into a repeatable loop.

---

## 2. The loop (what "the agent tests itself" means)

```text
 ┌─────────── 1. BUILD ───────────┐   gradlew app:installDebug, verify APK contents
 │                                ▼
 │   2. PREPARE DEVICE   grant permissions via adb, seed prefs to a known state
 │                                ▼
 │   3. DRIVE            run a scenario: tap/swipe Break + YouTube/Instagram
 │                                ▼
 │   4. OBSERVE          logcat (LOGGING.md tags), dumpsys state, screenshots,
 │                       UI hierarchy
 │                                ▼
 │   5. ASSERT           expected vs actual, per scenario
 │                                ▼
 └── 6. REPORT / FIX     pass/fail + evidence; on failure, diagnose, and
                         optionally fix and loop again
```

Two modes:

- **Regression mode:** fixed scenarios (`.maestro/*.yaml`) run on every change.
  Deterministic and cheap.
- **Exploratory mode:** the agent gets a charter ("try to break the scroll
  budget") and drives freely through an MCP device server, then files what it
  found.

---

## 3. Building blocks

### 3a. How the agent controls the phone (pick one primary; options exist today)

| Option | What it is | Fit for Break |
|--------|-----------|---------------|
| **Maestro + Maestro MCP** (recommended primary) | Mobile UI test runner with YAML flows; MCP server built into the Maestro CLI (`claude mcp add maestro -- maestro mcp`). Tools: list devices, inspect screen, screenshot, run flow. Needs Java 17+. | Best for **regression mode**: flows live in the repo, are reviewable, and the agent can write and repair them. Works on emulators and physical Android. |
| **ADB-based Android MCP servers** (e.g. CursorTouch Android-MCP, agent-droid-bridge) | Expose tap/swipe/type/view-hierarchy/shell over MCP. agent-droid-bridge has an allowlist mode and can disable shell. | Good for **exploratory mode** and for reaching into system Settings (accessibility, uninstall screen). |
| **DroidRun / Mobilerun** | Python LLM-agent framework; installs a "Portal" app on the device; goal-in, actions-out. | Heavier and has its own agent loop. Worth trying for exploratory runs; not needed for v1. |
| **Plain `adb` from Claude Code's shell** | What we already do: `input tap/swipe`, `uiautomator dump`, `screencap`, `logcat`, `run-as`. | Always available. The **observe** layer uses this no matter which driver is picked. |

**Recommendation:** Maestro for driving and asserting UI. Plain adb for state
and logs. An ADB MCP server later, for exploratory mode only.

### 3b. Device: emulator first, real phone second

- **Default target: a dedicated emulator (AVD)** with a Google Play image.
  - It's disposable: wipe it, use snapshots, and nobody's personal data is on it.
  - The agent can run it unattended, including on CI later.
  - **One-time manual step (human):** sign in to YouTube/Instagram with a
    **throwaway test account**, then save an AVD snapshot. The agent restores
    that snapshot. The agent never types passwords.
- **Real phone (Pixel 9 Pro XL):** only for a final "does it work on real
  hardware" pass, because it holds personal accounts and data.

### 3c. Permission bootstrap (no human taps)

Break's gates (accessibility, overlay, usage access) can be granted from the
shell on an emulator or a debug build. Proposed script `scripts/agent/grant-permissions.ps1`:

```powershell
$pkg = "com.Break"
adb shell settings put secure enabled_accessibility_services "$pkg/$pkg.ReelsInterventionService"
adb shell settings put secure accessibility_enabled 1
adb shell appops set $pkg SYSTEM_ALERT_WINDOW allow
adb shell appops set $pkg GET_USAGE_STATS allow
adb shell pm grant $pkg android.permission.POST_NOTIFICATIONS
```

*To verify:* whether `settings put secure` is allowed on the physical Pixel without root.
It works on emulators.

### 3d. Make the app observable to an agent (app-side, debug only)

Today the agent has to piece state together from raw prefs XML. Add first-class
hooks that exist **only in debug builds** (`android/app/src/debug/`):

1. **`dumpsys` state report.** Override `dump()` in `BreakVpnService` so that
   `adb shell dumpsys activity service com.Break/.service.BreakVpnService`
   prints JSON:
   - active mode, and the **effective** value of every feature for every app (the
     same resolution `BreakPrefs.isFeatureEnabled` uses), with which layer won
     (mode / base)
   - effective delay per app and where it came from
   - permission status (accessibility, overlay, usage)
   - monitor state: blocked apps, scroll budget, free break
   - **JS build stamp** (see 3e) and native build git SHA

   This adds no new exported component. `dumpsys` is the standard Android way
   to expose this.
2. **State seeding receiver** (debug manifest only, guarded by
   `android:permission="android.permission.DUMP"` so only `adb shell` can
   send it): `SEED` (load a named fixture: e.g. "fresh install", "default mode,
   YouTube shorts on"), `RESET`, `SET_ACTIVE_MODE`. Every scenario then starts
   from a known state instead of whatever the last run left behind.
3. **One structured log tag, `BREAK_AGENT`,** emitting single-line JSON events
   for the moments scenarios assert on: `pref_saved`, `mode_activated`,
   `shorts_detected`, `intervention_shown`, `overlay_shown`. Agents can then
   assert on events instead of grepping free-text logs. Add it to `docs/LOGGING.md`.

### 3e. Guard against "the phone isn't running the code you think"

The stale-bundle bug can happen again in other ways: Metro unreachable,
`adb reverse` dropped, an old APK. Before every run the agent checks:

- APK contains no `assets/index.android.bundle` (static test_085 enforces this
  in the repo on `bugs/ui-save-and-shorts-detection`).
- `adb reverse tcp:8081 tcp:8081` is active and `localhost:8081/status` returns
  `packager-status:running`.
- **The JS build stamp in the dumpsys report matches `git rev-parse HEAD`.**
  Inject it at bundle time (e.g. a tiny `buildInfo.js` generated by a Metro/babel
  step). If they differ, stop and report "wrong bundle"; don't run tests against stale code.

---

## 4. First scenarios (turn today's bugs into regression tests)

| ID | Scenario | Assert |
|----|----------|--------|
| S1 | Default mode active → AppDetail(YouTube) → Shorts Detection ON → Save → leave → reopen | Toggle still ON; dumpsys `youtube.reels_detection = true (mode)` |
| S2 | S1, then open YouTube → Shorts tab → swipe past threshold | `BREAK_AGENT shorts_detected` then `intervention_shown`; screenshot shows overlay |
| S3 | No active mode → toggle Instagram intercept → Save → reopen | Persists; base layer wins in dumpsys |
| S4 | Set IG delay 30s, YT delay 10s → reopen IG | IG still 30s |
| S5 | Customize → scroll window 150m, allowance 0m → reopen | 150 / 0 persist |
| S6 | Enable deletion prevention → Settings → Apps → Break → Uninstall | Lock overlay visible |
| S7 | Activate Study Mode → open YouTube | Intercept with mode delay |

S1 and S3–S5 need only Break itself, so they can run on CI.
S2, S6 and S7 touch YouTube or system Settings, so they run on the emulator snapshot.

*Open technical question:* whether Maestro's view hierarchy includes Break's
`TYPE_APPLICATION_OVERLAY` windows. If not, assert overlays through
`BREAK_AGENT` events plus a screenshot instead.

---

## 5. Making detection testable without a live feed

Shorts/Reels detection relies on third-party view IDs
(`shortform/platform/youtube/YouTubeViewIds.java`), which change when YouTube
updates. Live feeds are also non-deterministic. Proposal:

- The agent captures **golden UI-hierarchy fixtures** (`uiautomator dump` XML) of
  YouTube Shorts / home / long-form and Instagram Reels / feed. Store them under
  `android/app/src/test/resources/fixtures/`.
- JVM unit tests feed those fixtures to `YouTubeDetector` / `InstagramDetector`.
  Fast, deterministic, and runnable in CI.
- A **weekly exploratory run** re-captures fixtures from the live apps and
  diffs them. A changed view ID becomes a clear "YouTube changed its layout"
  report instead of a silent detection failure.

---

## 6. How it plugs into Claude Code

- A project skill **`/device-test`** (`.claude/skills/device-test/`) that does
  the whole loop: build → verify bundle → bootstrap → seed → run flows → collect
  artifacts → report. Report goes to `docs/test-runs/<date>.md` with screenshots
  and the logcat excerpt for each failure.
- Known environment trap: this harness sets
  `NoDefaultCurrentDirectoryInExePath=1`, so `npm run android` can't find
  `gradlew.bat`. The skill should call `android\gradlew.bat` by explicit path.
- Optional: a Stop hook that runs the fast scenarios (S1, S3–S5) after
  code changes that touch `components/` or `prefs/`.

---

## 7. Phases

| Phase | Scope | Rough size |
|-------|-------|-----------|
| P0 | adb scripts (grant, reset, collect) + `/device-test` skill using plain adb | 1 day |
| P1 | debug `dumpsys` report + `BREAK_AGENT` events + JS build stamp | 1–2 days |
| P2 | Maestro + MCP; flows S1, S3–S5 | 1–2 days |
| P3 | Emulator snapshot with test accounts; S2, S6, S7 | 1 day + one manual sign-in |
| P4 | Golden hierarchy fixtures + detector unit tests | 2 days |
| P5 | CI: GitHub Actions emulator job running P2 flows on each PR to `bugs/_root` / `feature/_root` | 1 day |
| P6 | Exploratory agent with an ADB MCP server (allowlist mode) + weekly fixture diff | later |

---

## 8. Safety and limits

- The agent runs on an emulator or test device by default, and uses throwaway
  accounts only. Personal accounts on the real phone are out of scope.
- The agent never enters passwords or one-time codes. A human signs in once, and
  the snapshot keeps the session.
- Seeding hooks and `dumpsys` output exist only in **debug** builds. A static test
  should assert the release manifest has no `BREAK_AGENT`/seed receiver.
- Automating YouTube/Instagram is for testing our own detector on our own test
  device, not scraping. Keep runs short and low-volume.
- Use an ADB MCP server in allowlist mode (no arbitrary shell) for exploratory runs.

---

## 9. Open questions (need your call)

1. Emulator-first is fine, or must tests run on the Pixel?
2. OK to create throwaway YouTube/Instagram accounts for the emulator snapshot?
3. Is a CI emulator job wanted now (P5), or local-only at first?
4. Should the agent be allowed to **fix** failures on its own (open a
   `bugs/<name>` branch + PR), or only report them?

---

## References

- Maestro MCP docs: https://docs.maestro.dev/get-started/maestro-mcp
- Maestro + coding agents: https://maestro.dev/blog/mobile-ui-testing-with-coding-agents
- Android-MCP (ADB + Accessibility API): https://github.com/CursorTouch/Android-MCP
- agent-droid-bridge (allowlist mode): https://mcpservers.org/id/servers/neverlow512/agent-droid-bridge
- DroidRun / Mobilerun: https://github.com/droidrun/mobilerun
- In-repo: `docs/LOGGING.md` (log tags), `docs/current_task.md` (2026-12-14 bug write-ups)
