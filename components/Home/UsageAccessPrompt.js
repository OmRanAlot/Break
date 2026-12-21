/**
 * UsageAccessPrompt.js — shown in "Today's Top Apps" when Usage Access is off.
 *
 * Without it Home said "No usage data available yet", which reads as "wait" when
 * the real fix is a permission. Home's stats refetch on foreground, so returning
 * from Settings fills the screen in without a manual refresh.
 *
 * Logging prefix: [UsageAccessPrompt]
 */

import React, { useState } from 'react';
import {
  NativeModules,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { L } from './home.styles';

const { VPNModule } = NativeModules;

const UsageAccessPrompt = () => {
  const [error, setError] = useState('');

  const openSettings = async () => {
    console.log('[UsageAccessPrompt] opening Usage Access settings');
    setError('');
    try {
      await VPNModule.requestPermissions();
    } catch (e) {
      console.warn('[UsageAccessPrompt] could not open settings:', e);
      setError('Could not open Android Settings. Please try again.');
    }
  };

  return (
    <View style={styles.container}>
      <Text style={styles.body}>
        Break needs Usage Access to show your screen time. It is counted on this
        phone only.
      </Text>
      {/* A link, not a pill: "Set up opening pauses" below is the main action. */}
      <TouchableOpacity
        style={styles.link}
        activeOpacity={0.7}
        accessibilityRole="button"
        accessibilityLabel="Turn on Usage Access"
        onPress={openSettings}
      >
        <Text style={styles.linkText}>Turn on Usage Access ›</Text>
      </TouchableOpacity>
      {error ? (
        <Text accessibilityRole="alert" style={styles.body}>
          {error}
        </Text>
      ) : null}
    </View>
  );
};

const styles = StyleSheet.create({
  container: { paddingVertical: 4 },
  body: { fontSize: 14, lineHeight: 21, color: L.muted },
  link: { minHeight: 48, justifyContent: 'center', alignSelf: 'flex-start' },
  linkText: { fontSize: 15, fontWeight: '600', color: L.charcoal },
});

export default UsageAccessPrompt;
