/**
 * activeModeSettings.js — write home-screen edits into the ACTIVE mode.
 * ─────────────────────────────────────────────────────────────────────────────
 * The home screens (AppDetail per-app settings) are the ONLY place a mode is
 * edited. Whatever mode is active is what they edit: every per-app toggle lands
 * in that mode's `policy_overrides`, and the forced-pause duration lands in its
 * per-app `app_delay_overrides`. When NO mode is active the edit goes to base
 * `app_policies` instead (see below). No editor modal — see docs/current_task.md.
 *
 * Persisting through `SettingsModule.saveModes` reuses the native reconcile that
 * already re-derives the effective blocked_apps set and pushes it to the live
 * monitor, so edits to the active mode take effect immediately.
 *
 * Save must target the SAME layer the load + native enforcement read, or edits
 * appear to "not save":
 *   - No active mode → native reads base `app_policies`, and AppDetail's load
 *     only layers mode overrides when a mode is active. So with no active mode
 *     we write base policies (previously we wrote the Default mode, which
 *     nothing read → the toggle reverted).
 *   - Forced-pause delay is stored PER APP inside the mode
 *     (`app_delay_overrides[pkg]`). Previously it overwrote the mode-wide
 *     `setting_overrides.delay_time_seconds`, so saving app B's delay replaced
 *     app A's.
 *
 * Logging prefix: [ActiveModeSettings]
 */

import { NativeModules } from 'react-native';

const { SettingsModule } = NativeModules;

/** The always-on baseline mode. Editing while it is active edits Default itself. */
export const DEFAULT_MODE_ID = 'default';

/** Mode JSON key for per-app delays — mirrors BreakPrefs.MODE_APP_DELAY_OVERRIDES. */
export const APP_DELAY_OVERRIDES_KEY = 'app_delay_overrides';

/**
 * Raw active mode id from native ('' when no mode is active).
 * @returns {Promise<string>}
 */
function readActiveModeId() {
  return new Promise(resolve => SettingsModule.getActiveMode(id => resolve(id || '')));
}

/**
 * Copies every boolean key of `policy` onto `target` (non-boolean keys such as
 * the numeric session_post_limit persist through their own setters).
 * @param {Record<string, unknown>} target
 * @param {Record<string, unknown>} policy
 * @returns {Record<string, boolean>} new merged object
 */
function mergeBooleanPolicy(target, policy) {
  const next = { ...(target || {}) };
  Object.entries(policy || {}).forEach(([key, value]) => {
    if (typeof value === 'boolean') {
      next[key] = value;
    }
  });
  return next;
}

/**
 * The policy in force for one app: base settings with the active mode's overrides
 * on top. Mirrors BreakPrefs.isFeatureEnabled, so screens show what native does:
 * the mode's own `enabled` switch decides when it has one; otherwise the features
 * the mode sets are live even if the app is switched off in the base settings,
 * and the remaining base features stay off with that switch.
 * @param {Record<string, unknown>} [base]
 * @param {Record<string, unknown>} [overrides]
 * @returns {Record<string, unknown>} new object
 */
export function resolveAppPolicy(base = {}, overrides = {}) {
  const isBaseOnly =
    Object.keys(overrides).length === 0 ||
    typeof overrides.enabled === 'boolean' ||
    base.enabled !== false;
  if (isBaseOnly) {
    return { ...base, ...overrides };
  }
  const switchedOffBase = Object.fromEntries(
    Object.entries(base).map(([key, value]) => [
      key,
      typeof value === 'boolean' ? false : value,
    ]),
  );
  return { ...switchedOffBase, ...overrides, enabled: true };
}

/**
 * No active mode: merge the app's policy into base app_policies — the layer
 * native enforcement and AppDetail's load both read in that state.
 * @param {string} packageName
 * @param {Record<string, unknown>} policy
 */
async function saveAppSettingsToBase(packageName, policy) {
  const json = await new Promise(resolve => SettingsModule.getAppPolicies(resolve));
  let base = {};
  try {
    base = JSON.parse(json || '{}');
  } catch (e) {
    console.warn('[ActiveModeSettings] parse app_policies failed:', e);
  }
  const next = { ...base, [packageName]: mergeBooleanPolicy(base[packageName], policy) };
  console.log('[ActiveModeSettings] no active mode → saving', packageName, 'into base app_policies');
  await SettingsModule.saveAppPolicies(JSON.stringify(next));
}

/**
 * Reads the active mode id and the full modes map. Falls back to the Default
 * mode id when nothing is active, so callers always have a concrete write target.
 *
 * @returns {Promise<{ activeModeId: string, modes: object }>}
 */
export async function getActiveModeContext() {
  const activeId = await readActiveModeId();
  const modesJson = await new Promise(resolve => SettingsModule.getModes(resolve));
  let modes = {};
  try {
    modes = JSON.parse(modesJson || '{}');
  } catch (e) {
    console.warn('[ActiveModeSettings] parse modes failed:', e);
  }
  return { activeModeId: activeId || DEFAULT_MODE_ID, modes };
}

/**
 * Folds one app's settings into the ACTIVE mode and persists via saveModes.
 *
 * Every boolean key in `policy` is written into
 * `modes[active].policy_overrides[packageName]` (these are exactly the per-app
 * policy features — reels/feed/short-form detection, app_open_intercept,
 * enabled, free_break_enabled …). Non-boolean keys (e.g. the numeric
 * session_post_limit) are ignored here — they persist through their own global
 * setters in the caller.
 *
 * `delaySecs`, when provided, becomes THIS app's forced-pause duration in the
 * active mode (`app_delay_overrides[packageName]`). The mode-wide
 * `setting_overrides.delay_time_seconds` stays as the fallback for other apps.
 *
 * @param {string} packageName
 * @param {Record<string, unknown>} policy Full local policy object for the app.
 * @param {number} [delaySecs] Forced-pause duration in seconds.
 * @returns {Promise<string>} The mode id written to ('' = base app_policies).
 */
export async function saveAppSettingsToActiveMode(packageName, policy, delaySecs) {
  // No active mode → native falls through to base policies; write there so the
  // edit is both enforced and shown on reload. The per-app delay is persisted by
  // the caller's setAppInterceptSettings, which is what native reads here.
  const rawActiveId = await readActiveModeId();
  if (!rawActiveId) {
    await saveAppSettingsToBase(packageName, policy);
    return '';
  }

  const { activeModeId, modes } = await getActiveModeContext();

  const mode = modes[activeModeId] ? { ...modes[activeModeId] } : {};
  mode.policy_overrides = {
    ...(mode.policy_overrides || {}),
    [packageName]: mergeBooleanPolicy(
      (mode.policy_overrides || {})[packageName],
      policy,
    ),
  };

  // Per-app delay inside the mode — leaves other apps' delays untouched.
  if (typeof delaySecs === 'number' && Number.isFinite(delaySecs)) {
    mode[APP_DELAY_OVERRIDES_KEY] = {
      ...(mode[APP_DELAY_OVERRIDES_KEY] || {}),
      [packageName]: Math.round(delaySecs),
    };
  }

  const nextModes = { ...modes, [activeModeId]: mode };
  console.log(
    '[ActiveModeSettings] saving',
    packageName,
    'into mode',
    activeModeId,
  );
  await SettingsModule.saveModes(JSON.stringify(nextModes));
  return activeModeId;
}
