/* eslint-env jest */
/**
 * activeModeSettings.test.js
 * --------------------------
 * Regression tests for "edits in AppDetail don't save / revert to defaults".
 *
 * The save path must write to the SAME layer that the load path and native
 * enforcement read:
 *   - no active mode  → base app_policies (not the Default mode)
 *   - active mode     → that mode's policy_overrides, with the forced-pause
 *                       stored per app (app_delay_overrides) so saving one
 *                       app's delay never overwrites another's.
 */
import { NativeModules } from 'react-native';
import {
  saveAppSettingsToActiveMode,
  APP_DELAY_OVERRIDES_KEY,
} from '../../components/shared/activeModeSettings';

const IG = 'com.instagram.android';
const YT = 'com.google.android.youtube';

/** In-memory stand-in for the native prefs the bridge reads/writes. */
function installFakeSettingsModule({ activeMode, modes, policies }) {
  const store = {
    activeMode,
    modes: JSON.stringify(modes || {}),
    policies: JSON.stringify(policies || {}),
  };
  // activeModeSettings.js destructures SettingsModule at import time, so patch
  // the existing object in place rather than replacing it.
  Object.assign(NativeModules.SettingsModule, {
    getActiveMode: cb => cb(store.activeMode),
    getModes: cb => cb(store.modes),
    getAppPolicies: cb => cb(store.policies),
    saveModes: jest.fn(json => {
      store.modes = json;
    }),
    saveAppPolicies: jest.fn(json => {
      store.policies = json;
    }),
  });
  return store;
}

describe('saveAppSettingsToActiveMode', () => {
  test('writes base app_policies when no mode is active', async () => {
    // Arrange
    const store = installFakeSettingsModule({
      activeMode: '',
      modes: { default: { name: 'Default', policy_overrides: {} } },
      policies: { [YT]: { app_open_intercept: true } },
    });

    // Act
    const target = await saveAppSettingsToActiveMode(
      IG,
      {
        app_open_intercept: true,
        reels_detection: false,
        session_post_limit: 25,
      },
      30,
    );

    // Assert
    expect(target).toBe('');
    expect(NativeModules.SettingsModule.saveModes).not.toHaveBeenCalled();
    const policies = JSON.parse(store.policies);
    expect(policies[IG]).toEqual({
      app_open_intercept: true,
      reels_detection: false,
    });
    expect(policies[YT]).toEqual({ app_open_intercept: true }); // untouched
  });

  test('writes the active mode overrides and keeps per-app delays separate', async () => {
    // Arrange
    const store = installFakeSettingsModule({
      activeMode: 'study',
      modes: {
        study: {
          name: 'Study Mode',
          policy_overrides: {},
          setting_overrides: { delay_time_seconds: 20 },
        },
      },
    });

    // Act — save Instagram at 30s, then YouTube at 10s
    await saveAppSettingsToActiveMode(IG, { app_open_intercept: true }, 30);
    await saveAppSettingsToActiveMode(YT, { app_open_intercept: false }, 10);

    // Assert
    const study = JSON.parse(store.modes).study;
    expect(study.policy_overrides[IG]).toEqual({ app_open_intercept: true });
    expect(study.policy_overrides[YT]).toEqual({ app_open_intercept: false });
    expect(study[APP_DELAY_OVERRIDES_KEY]).toEqual({ [IG]: 30, [YT]: 10 });
    // Mode-wide fallback is preserved, not clobbered by the last app saved.
    expect(study.setting_overrides.delay_time_seconds).toBe(20);
    expect(NativeModules.SettingsModule.saveAppPolicies).not.toHaveBeenCalled();
  });
});
