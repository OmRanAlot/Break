/**
 * launchLink.js — hands the deep link that launched the app to navigation once.
 * ─────────────────────────────────────────────────────────────────────────────
 * Android keeps returning the launch intent's URL for the life of the activity, and
 * NavigationContainer asks for it every time it mounts. It remounts after setup and
 * permission repair, so "Go to Home" reopened the Browser the app was launched into.
 *
 * Links that arrive while the app is running do not pass through here.
 *
 * Logging prefix: [LaunchLink]
 */

import { Linking } from 'react-native';

let isPending = true;

/** Drop the launch link: the user was sent to setup/repair and will finish on Home. */
export const discardLaunchLink = () => {
  isPending = false;
};

/** The launch URL the first time it is asked for, then null. */
export const takeLaunchLink = async () => {
  if (!isPending) {
    console.log('[LaunchLink] already used or discarded — starting on Home');
    return null;
  }
  isPending = false;
  return Linking.getInitialURL();
};
