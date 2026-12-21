import React, { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  AppState,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { PERMISSION_STEPS } from './permissionSteps';
import { Eyebrow, PillButton, ReassuranceCard } from './onboarding/components';
import { allGranted, checkPermissions } from './setupState';
import { styles } from './PermissionsScreen.styles';

export default function PermissionPanel({ onChecked }) {
  const [permissions, setPermissions] = useState(null);
  const [error, setError] = useState('');
  const [checking, setChecking] = useState(false);
  const refresh = useCallback(async () => {
    setChecking(true);
    try {
      const result = await checkPermissions();
      setPermissions(result);
      setError('');
      onChecked(result);
    } catch (e) {
      setError('Could not check permissions. Please retry.');
    } finally {
      setChecking(false);
    }
  }, [onChecked]);
  useEffect(() => {
    refresh();
    const sub = AppState.addEventListener('change', state => {
      if (state === 'active') refresh();
    });
    return () => sub.remove();
  }, [refresh]);
  const missing = PERMISSION_STEPS.find(
    config => !permissions?.[config.permKey],
  );
  const position = PERMISSION_STEPS.indexOf(missing) + 1;
  return (
    <View>
      {missing && (
        <>
          <View style={styles.permIconTile}>
            <missing.Icon />
          </View>
          <Eyebrow style={styles.permCount}>
            {`Permission ${position} of ${PERMISSION_STEPS.length}`}
          </Eyebrow>
        </>
      )}
      <Text style={styles.h2}>
        {missing ? missing.headline : 'Permissions ready'}
      </Text>
      <Text style={styles.p}>
        {missing ? missing.body : 'Your opening pauses can now run.'}
      </Text>
      {missing && <ReassuranceCard>{missing.reassurance}</ReassuranceCard>}
      {checking && <ActivityIndicator />}
      {error ? (
        <Text accessibilityRole="alert" style={styles.errorText}>
          {error}
        </Text>
      ) : null}
      {permissions && !allGranted(permissions) && (
        <View style={styles.sectionGap}>
          <PillButton
            label={missing.cta}
            disabled={checking}
            onPress={async () => {
              try {
                await missing.request();
              } catch (e) {
                setError('Could not open Android Settings. Please try again.');
              }
            }}
          />
        </View>
      )}
      <TouchableOpacity
        style={styles.skipLink}
        accessibilityRole="button"
        accessibilityLabel="Check permissions again"
        disabled={checking}
        onPress={refresh}
      >
        <Text style={styles.skipLinkText}>Check permissions again</Text>
      </TouchableOpacity>
      {missing && (
        <Text style={styles.p}>
          Return to Break after enabling the permission. Your choices stay saved
          on this phone.
        </Text>
      )}
    </View>
  );
}
