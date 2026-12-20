/**
 * useAccessibilityGuard.js — state for the "Keep protection on" toggle.
 * ─────────────────────────────────────────────────────────────────────────────
 * Reads and writes AccessibilityGuardModule. Re-reads when Break returns to the
 * foreground, because the computer setup is done outside the app.
 *
 * Logging prefix: [KeepProtection]
 */

import { useCallback, useEffect, useState } from 'react';
import {
  AppState,
  NativeModules,
  PermissionsAndroid,
  Platform,
} from 'react-native';

const ANDROID_13 = 33;

/** The reminder needs this on Android 13+. Refusing it does not block the feature. */
export async function requestNotifications() {
  if (Platform.OS !== 'android' || Platform.Version < ANDROID_13) return;
  try {
    const result = await PermissionsAndroid.request(
      PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS,
    );
    console.log('[KeepProtection] notification permission:', result);
  } catch (e) {
    console.warn('[KeepProtection] notification request failed:', e);
  }
}

/**
 * @returns {{
 *   state: {enabled: boolean, autoTurnOn: boolean, setupCommand: string} | null,
 *   error: string,
 *   refresh: () => Promise<void>,
 *   setEnabled: (enabled: boolean) => Promise<boolean>,
 * }} `state` is null until the first read succeeds.
 */
export default function useAccessibilityGuard() {
  const [state, setState] = useState(null);
  const [error, setError] = useState('');

  const refresh = useCallback(async () => {
    try {
      setState(await NativeModules.AccessibilityGuardModule.getState());
      setError('');
    } catch (e) {
      console.warn('[KeepProtection] read failed:', e);
      setError('Could not read this setting. Please reopen Break.');
    }
  }, []);

  useEffect(() => {
    refresh();
    const sub = AppState.addEventListener('change', next => {
      if (next === 'active') refresh();
    });
    return () => sub.remove();
  }, [refresh]);

  const setEnabled = useCallback(async enabled => {
    try {
      setState(
        await NativeModules.AccessibilityGuardModule.setEnabled(enabled),
      );
      setError('');
      console.log('[KeepProtection] enabled →', enabled);
      return true;
    } catch (e) {
      console.warn('[KeepProtection] save failed:', e);
      setError('Could not save this setting. Please try again.');
      return false;
    }
  }, []);

  return { state, error, refresh, setEnabled };
}
