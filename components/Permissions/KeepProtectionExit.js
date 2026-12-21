/**
 * KeepProtectionExit.js — way out of "Keep protection on" from the repair screen.
 * ─────────────────────────────────────────────────────────────────────────────
 * While a permission is missing, the repair screen replaces the whole app, so the
 * toggle in Customize cannot be reached. Same 5-minute pause as there.
 * Renders nothing when the feature is off.
 */

import React, { useState } from 'react';
import { Text, TouchableOpacity, View } from 'react-native';
import DeletionDisablePauseModal from '../Customize/DeletionDisablePauseModal';
import { keepProtectionPauseCopy } from '../Customize/KeepProtectionSection';
import useAccessibilityGuard from '../Customize/useAccessibilityGuard';
import { styles } from './PermissionsScreen.styles';

export default function KeepProtectionExit() {
  const { state, error, refresh, setEnabled } = useAccessibilityGuard();
  const [pauseVisible, setPauseVisible] = useState(false);
  if (!state && error) {
    // Never hide the way out just because one read failed.
    return (
      <TouchableOpacity
        style={styles.skipLink}
        accessibilityRole="button"
        onPress={refresh}
      >
        <Text style={styles.skipLinkText}>
          Could not check “Keep protection on”. Tap to retry.
        </Text>
      </TouchableOpacity>
    );
  }
  if (!state?.enabled) return null;

  return (
    <View>
      <TouchableOpacity
        style={styles.skipLink}
        accessibilityRole="button"
        accessibilityLabel="Turn off Keep protection on"
        onPress={() => setPauseVisible(true)}
      >
        <Text style={styles.skipLinkText}>Turn off “Keep protection on”</Text>
      </TouchableOpacity>
      <DeletionDisablePauseModal
        visible={pauseVisible}
        copy={keepProtectionPauseCopy(error)}
        onCancel={() => setPauseVisible(false)}
        // Success hides this whole component; failure keeps the pause open to retry.
        onConfirm={() => setEnabled(false)}
      />
    </View>
  );
}
