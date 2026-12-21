/** resolveAppPolicy must agree with BreakPrefs.isFeatureEnabled (BreakPrefsMasterSwitchTest). */
import { resolveAppPolicy } from '../../components/shared/activeModeSettings';

test('a mode that pauses an app shows it as on, even if it is off in base settings', () => {
  const base = {
    enabled: false,
    app_open_intercept: false,
    scroll_budget: true,
    session_post_limit: 20,
  };
  expect(resolveAppPolicy(base, { app_open_intercept: true })).toEqual({
    enabled: true,
    app_open_intercept: true,
    scroll_budget: false,
    session_post_limit: 20,
  });
  expect(base.enabled).toBe(false);
});
test('the mode switch wins and keeps the saved feature choices', () => {
  expect(
    resolveAppPolicy(
      { enabled: true },
      { enabled: false, app_open_intercept: true },
    ),
  ).toEqual({ enabled: false, app_open_intercept: true });
});
test('without overrides the base policy is unchanged', () => {
  expect(resolveAppPolicy({ enabled: false, reels_detection: true })).toEqual({
    enabled: false,
    reels_detection: true,
  });
  expect(resolveAppPolicy(undefined, undefined)).toEqual({});
});
