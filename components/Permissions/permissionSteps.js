/**
 * permissionSteps.js — Config for the three required permission steps (4–6).
 * ─────────────────────────────────────────────────────────────────────────────
 * Each entry drives one permission screen in the onboarding flow: its icon,
 * copy, CTA label, reassurance JSX, and the native request it triggers.
 * Extracted from PermissionsScreen.js to keep that screen focused on flow logic.
 */

import React from 'react';
import { Text, NativeModules } from 'react-native';
import { TargetIcon, BarsIcon, LayersIcon } from './onboarding/icons';
import { strongStyle } from './PermissionsScreen.styles';

const { VPNModule } = NativeModules;

// Steps 4–6 are the three required permissions, in display order.
export const PERMISSION_STEPS = [
  {
    permKey: 'accessibility',
    Icon: TargetIcon,
    headline: 'Allow Accessibility',
    body: 'This lets Break spot Reels, Shorts and blocked websites so it can step in. Android will ask you to enable Break’s accessibility service.',
    cta: 'Enable Accessibility',
    reassurance: (
      <>
        Break reads what is on screen to recognize these, on your phone only. It
        is <Text style={strongStyle}>never sent anywhere</Text>.
      </>
    ),
    request: () => VPNModule.requestAccessibilityPermission(),
  },
  {
    permKey: 'usage',
    Icon: BarsIcon,
    headline: 'Allow Usage Access',
    body: 'This powers your screen-time totals and save events on the home screen. Every number is counted on your phone alone.',
    cta: 'Enable Usage Access',
    reassurance: (
      <>
        Usage stays on this phone and is{' '}
        <Text style={strongStyle}>never uploaded</Text>. There is no account.
      </>
    ),
    request: () => VPNModule.requestPermissions(),
  },
  {
    permKey: 'overlay',
    Icon: LayersIcon,
    headline: 'Allow Display Over Apps',
    body: 'This lets the breathing pause appear on top of the app you opened. Android shows a list of apps: pick Break, then allow it.',
    cta: 'Enable Display Over Apps',
    reassurance: (
      <>
        Break uses this only to show its pauses. It does{' '}
        <Text style={strongStyle}>not let Break read other apps</Text>.
      </>
    ),
    request: () => VPNModule.requestOverlayPermission(),
  },
];
