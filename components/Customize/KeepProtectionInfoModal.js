/**
 * KeepProtectionInfoModal.js — consent sheet shown before "Keep protection on"
 * can be turned on.
 * ─────────────────────────────────────────────────────────────────────────────
 * If the meaning of this text changes, also change
 * BreakPrefs.ACC_GUARD_CONSENT_VERSION_CURRENT.
 */

import React from 'react';
import { Modal, ScrollView, Text, TouchableOpacity, View } from 'react-native';
import { styles } from './customize.styles';

const WHAT_IT_DOES = [
  'Opening Break’s page in Android’s accessibility settings shows a 60-second pause, and asks for your deletion phrase if you set one. Going home always works.',
  'If accessibility is switched off anyway, Break turns it back on. This needs a one-time setup from a computer.',
  'Without that setup, Break sends a reminder, at most once a day.',
  'While accessibility is off, the apps you manage pause every time you open them, and at least every 5 minutes.',
  'Other apps’ accessibility services are never changed.',
];

const LIMITS = [
  'You can turn this off in Break at any time, after a 5-minute wait. Then all of this stops.',
  'Websites can’t be blocked while accessibility is off.',
  'Force-stopping Break stops everything until you open it again.',
  'If Break has to turn itself back on 3 times within 10 minutes, it pauses for a while in case something is wrong.',
  'Uninstalling Break removes all of this.',
];

const Bullets = ({ lines }) =>
  lines.map(line => (
    <View key={line} style={styles.infoModalBulletRow}>
      <Text style={styles.infoModalBullet}>{'•'}</Text>
      <Text style={styles.infoModalBulletText}>{line}</Text>
    </View>
  ));

const KeepProtectionInfoModal = ({
  visible,
  onCancel,
  onConfirm,
  animationType = 'fade',
}) => (
  <Modal
    visible={visible}
    transparent
    animationType={animationType}
    onRequestClose={onCancel}
  >
    <View style={styles.infoModalOverlay}>
      <View style={styles.infoModalCard}>
        <ScrollView
          style={styles.infoModalScroll}
          contentContainerStyle={styles.infoModalContent}
          showsVerticalScrollIndicator={false}
        >
          <Text style={styles.infoModalTitle}>Before you turn this on</Text>
          <Text style={styles.infoModalSectionHeading}>What it does</Text>
          <Bullets lines={WHAT_IT_DOES} />
          <Text style={styles.infoModalSectionHeading}>Good to know</Text>
          <Bullets lines={LIMITS} />
        </ScrollView>

        <View style={styles.infoModalButtonRow}>
          <TouchableOpacity
            style={styles.infoModalCancelButton}
            activeOpacity={0.7}
            accessibilityRole="button"
            accessibilityLabel="Cancel"
            onPress={onCancel}
          >
            <Text style={styles.infoModalCancelText}>Cancel</Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={styles.infoModalEnableButton}
            activeOpacity={0.7}
            accessibilityRole="button"
            accessibilityLabel="Turn on Keep protection on"
            onPress={onConfirm}
          >
            <Text style={styles.infoModalEnableText}>Turn on</Text>
          </TouchableOpacity>
        </View>
      </View>
    </View>
  </Modal>
);

export default KeepProtectionInfoModal;
