/**
 * KeepProtectionSection.js — "Keep protection on" on the Customize screen.
 * ─────────────────────────────────────────────────────────────────────────────
 * Turning it on shows the consent sheet first. Turning it off needs the same
 * 5-minute pause as deletion prevention. The repair screen offers the same way
 * out (KeepProtectionExit), because Customize cannot be reached from there.
 *
 * Logging prefix: [KeepProtection]
 */

import React, { useState } from 'react';
import { Switch, Text, View } from 'react-native';
import DeletionDisablePauseModal from './DeletionDisablePauseModal';
import KeepProtectionInfoModal from './KeepProtectionInfoModal';
import useAccessibilityGuard, {
  requestNotifications,
} from './useAccessibilityGuard';
import { styles, L } from './customize.styles';

/**
 * Wording for DeletionDisablePauseModal. Shared with KeepProtectionExit.
 * @param {string} error - shown in place of the "ready" line after a failed save
 */
export const keepProtectionPauseCopy = error => ({
  title: 'Turn off “Keep protection on”?',
  intro:
    'You turned this on so Break could not be switched off on impulse. Are you sure you want to remove that protection?',
  ready: error || 'You can now turn this off.',
  waiting: 'Your protection stays active during this wait.',
  keepLabel: 'Keep protection on',
  offLabel: 'Turn off Keep protection on',
});

const KeepProtectionSection = ({ onSaved }) => {
  const { state, error, setEnabled } = useAccessibilityGuard();
  const [infoVisible, setInfoVisible] = useState(false);
  const [pauseVisible, setPauseVisible] = useState(false);
  const enabled = state?.enabled === true;

  const save = async next => {
    setInfoVisible(false);
    // On failure the pause stays open, so the 5 minutes are not waited out twice.
    if (!(await setEnabled(next))) return;
    setPauseVisible(false);
    onSaved();
    if (next) await requestNotifications();
  };

  return (
    <View style={styles.section}>
      <Text style={styles.sectionLabel}>Accessibility Protection</Text>
      <View style={styles.toggleRow}>
        <View style={styles.toggleLabelGroup}>
          <Text style={styles.toggleLabel}>Keep protection on</Text>
          <Text style={styles.toggleCaption}>
            Break needs accessibility access to block Reels, Shorts and
            websites. This adds a pause before it can be switched off, and more
            pauses while it is off.
          </Text>
        </View>
        <Switch
          value={enabled}
          onValueChange={next =>
            next ? setInfoVisible(true) : setPauseVisible(true)
          }
          disabled={!state || pauseVisible}
          trackColor={{ false: L.border, true: L.charcoal }}
          thumbColor="#FFFFFF"
          accessibilityLabel="Keep protection on"
        />
      </View>

      {error ? (
        <Text accessibilityRole="alert" style={styles.guardStatusWarn}>
          {error}
        </Text>
      ) : null}

      {enabled && state.autoTurnOn && (
        <Text style={[styles.guardStatusText, styles.keepProtectionStatus]}>
          <Text style={styles.guardStatusStrong}>Auto turn-on: ready.</Text>{' '}
          Break turns its accessibility access back on by itself.
        </Text>
      )}
      {enabled && !state.autoTurnOn && (
        <View style={styles.keepProtectionStatus}>
          <Text style={styles.guardStatusText}>
            <Text style={styles.guardStatusStrong}>
              Auto turn-on: needs computer setup.
            </Text>{' '}
            Until then, Break reminds you and adds pauses, but can’t turn itself
            back on. To set it up, connect this phone to a computer with USB
            debugging on and run this once:
          </Text>
          <Text selectable style={styles.keepProtectionCommand}>
            {state.setupCommand}
          </Text>
        </View>
      )}

      <KeepProtectionInfoModal
        visible={infoVisible}
        onCancel={() => setInfoVisible(false)}
        onConfirm={() => save(true)}
      />
      <DeletionDisablePauseModal
        visible={pauseVisible}
        copy={keepProtectionPauseCopy(error)}
        onCancel={() => setPauseVisible(false)}
        onConfirm={() => save(false)}
      />
    </View>
  );
};

export default KeepProtectionSection;
