/** Home entry points back into setup: the pause CTA and the Usage Access prompt. */
import React from 'react';
import Renderer, { act } from 'react-test-renderer';
import { NativeModules } from 'react-native';
import ManagedAppsList from '../../components/Home/ManagedAppsList';
import UsageAccessPrompt from '../../components/Home/UsageAccessPrompt';
import { PillButton } from '../../components/Permissions/onboarding/components';

let renderer;
const render = async element => {
  await act(async () => {
    renderer = Renderer.create(element);
  });
};
beforeEach(() => {
  NativeModules.SettingsModule.getInstalledSupportedApps.mockResolvedValue(
    JSON.stringify(['com.google.android.youtube']),
  );
});
afterEach(async () => {
  await act(async () => renderer.unmount());
});

test('"Set up opening pauses" is a real button and reports failures', async () => {
  const onSetup = jest
    .fn()
    .mockRejectedValue(new Error('Settings are locked.'));
  await render(<ManagedAppsList onSelect={jest.fn()} onSetup={onSetup} />);
  const cta = renderer.root.findByType(PillButton);
  expect(cta.props.label).toBe('Set up opening pauses');
  await act(async () => {
    await cta.props.onPress();
  });
  expect(onSetup).toHaveBeenCalledTimes(1);
  expect(JSON.stringify(renderer.toJSON())).toContain('Settings are locked.');
});
test('no setup button once apps are configured', async () => {
  await render(<ManagedAppsList onSelect={jest.fn()} />);
  expect(renderer.root.findAllByType(PillButton)).toHaveLength(0);
});
test('missing Usage Access is explained and opens the Android setting', async () => {
  NativeModules.VPNModule.requestPermissions.mockResolvedValue(true);
  await render(<UsageAccessPrompt />);
  expect(JSON.stringify(renderer.toJSON())).toContain('Usage Access');
  await act(async () => {
    await renderer.root
      .findAllByProps({ accessibilityLabel: 'Turn on Usage Access' })[0]
      .props.onPress();
  });
  expect(NativeModules.VPNModule.requestPermissions).toHaveBeenCalled();
});
