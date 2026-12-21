import React from 'react';
import Renderer, { act } from 'react-test-renderer';
import {
  AppState,
  NativeModules,
  PermissionsAndroid,
  Platform,
  Switch,
} from 'react-native';
import KeepProtectionSection from '../../components/Customize/KeepProtectionSection';
import KeepProtectionExit from '../../components/Permissions/KeepProtectionExit';
import { DISABLE_PAUSE_MS } from '../../components/Customize/DeletionDisablePauseModal';

const guard = NativeModules.AccessibilityGuardModule;
const COMMAND =
  'adb shell pm grant com.Break android.permission.WRITE_SECURE_SETTINGS';
const native = (enabled, autoTurnOn = false) => ({
  enabled,
  autoTurnOn,
  setupCommand: COMMAND,
});
let renderer;
let listeners;
const onSaved = jest.fn();
let restores = [];
// Some React Native properties are getters or mocks that jest cannot replace directly.
const override = (target, key, value) => {
  const original = Object.getOwnPropertyDescriptor(target, key);
  Object.defineProperty(target, key, { configurable: true, value });
  restores = [...restores, () => Object.defineProperty(target, key, original)];
};

beforeEach(() => {
  jest.useFakeTimers();
  jest.clearAllMocks();
  listeners = [];
  override(AppState, 'currentState', 'active');
  override(Platform, 'OS', 'android');
  override(Platform, 'Version', 34);
  jest.spyOn(AppState, 'addEventListener').mockImplementation((_, cb) => {
    listeners.push(cb);
    return { remove: jest.fn() };
  });
  jest.spyOn(PermissionsAndroid, 'request').mockResolvedValue('granted');
  guard.setEnabled.mockImplementation(async value => native(value));
});
afterEach(async () => {
  await act(async () => renderer.unmount());
  jest.restoreAllMocks();
  restores.forEach(restore => restore());
  restores = [];
  jest.useRealTimers();
});

const render = async (element, state) => {
  guard.getState.mockResolvedValue(state);
  await act(async () => {
    renderer = Renderer.create(element);
  });
};
const toggle = () => renderer.root.findByType(Switch);
const byLabel = label =>
  renderer.root.findAllByProps({ accessibilityLabel: label });
const press = async label => {
  const target = byLabel(label).find(node => node.props.onPress);
  await act(async () => target.props.onPress());
};
const text = () => JSON.stringify(renderer.toJSON());

describe('Customize toggle', () => {
  const section = <KeepProtectionSection onSaved={onSaved} />;

  it('asks for consent before turning on', async () => {
    await render(section, native(false));
    await act(async () => toggle().props.onValueChange(true));
    expect(guard.setEnabled).not.toHaveBeenCalled();

    await press('Turn on Keep protection on');
    expect(guard.setEnabled).toHaveBeenCalledWith(true);
    expect(toggle().props.value).toBe(true);
    expect(onSaved).toHaveBeenCalledTimes(1);
    expect(PermissionsAndroid.request).toHaveBeenCalledTimes(1);
  });

  it('stays off when consent is cancelled', async () => {
    await render(section, native(false));
    await act(async () => toggle().props.onValueChange(true));
    await press('Cancel');
    expect(guard.setEnabled).not.toHaveBeenCalled();
    expect(toggle().props.value).toBe(false);
  });

  it('stays on when notifications are refused', async () => {
    PermissionsAndroid.request.mockRejectedValue(new Error('refused'));
    await render(section, native(false));
    await act(async () => toggle().props.onValueChange(true));
    await press('Turn on Keep protection on');
    expect(toggle().props.value).toBe(true);
  });

  it('needs the full five minutes before turning off', async () => {
    await render(section, native(true));
    await act(async () => toggle().props.onValueChange(false));
    await act(async () => jest.advanceTimersByTime(DISABLE_PAUSE_MS - 1000));
    expect(byLabel('Turn off Keep protection on')[0].props.disabled).toBe(true);
    expect(guard.setEnabled).not.toHaveBeenCalled();

    await act(async () => jest.advanceTimersByTime(1000));
    await press('Turn off Keep protection on');
    expect(guard.setEnabled).toHaveBeenCalledWith(false);
    expect(toggle().props.value).toBe(false);
  });

  it('shows the setup command until setup is done, then updates on return', async () => {
    await render(section, native(true));
    expect(text()).toContain(COMMAND);

    guard.getState.mockResolvedValue(native(true, true));
    await act(async () => listeners.forEach(cb => cb('active')));
    expect(text()).not.toContain(COMMAND);
    expect(text()).toContain('Auto turn-on: ready.');
  });

  it('reports a failed save and keeps the old value', async () => {
    guard.setEnabled.mockRejectedValue(new Error('disk'));
    await render(section, native(false));
    await act(async () => toggle().props.onValueChange(true));
    await press('Turn on Keep protection on');
    expect(toggle().props.value).toBe(false);
    expect(text()).toContain('Could not save this setting');
    expect(onSaved).not.toHaveBeenCalled();
  });

  it('cannot be used before the setting is known', async () => {
    guard.getState.mockRejectedValue(new Error('read'));
    await act(async () => {
      renderer = Renderer.create(section);
    });
    expect(toggle().props.disabled).toBe(true);
    expect(text()).toContain('Could not read this setting');
  });
});

describe('repair screen way out', () => {
  it('offers a retry when the first read fails', async () => {
    guard.getState.mockRejectedValue(new Error('read'));
    await act(async () => {
      renderer = Renderer.create(<KeepProtectionExit />);
    });
    expect(text()).toContain('Tap to retry');
    guard.getState.mockResolvedValue(native(true));
    const retry = renderer.root.findAll(node => node.props.onPress)[0];
    await act(async () => retry.props.onPress());
    expect(byLabel('Turn off Keep protection on').length).toBeGreaterThan(0);
  });

  it('does not ask for a second wait when turning off fails', async () => {
    await render(<KeepProtectionExit />, native(true));
    await press('Turn off Keep protection on');
    await act(async () => jest.advanceTimersByTime(DISABLE_PAUSE_MS));
    guard.setEnabled.mockRejectedValueOnce(new Error('disk'));
    const confirm = () => {
      const nodes = byLabel('Turn off Keep protection on').filter(
        node => node.props.onPress,
      );
      return nodes[nodes.length - 1].props.onPress();
    };
    await act(async () => confirm());
    expect(text()).toContain('Could not save this setting');
    await act(async () => confirm());
    expect(renderer.toJSON()).toBeNull();
  });

  it('is hidden when the feature is off', async () => {
    await render(<KeepProtectionExit />, native(false));
    expect(renderer.toJSON()).toBeNull();
  });

  it('turns the feature off after the pause', async () => {
    await render(<KeepProtectionExit />, native(true));
    await press('Turn off Keep protection on');
    await act(async () => jest.advanceTimersByTime(DISABLE_PAUSE_MS));
    const confirm = byLabel('Turn off Keep protection on').filter(
      node => node.props.onPress,
    );
    await act(async () => confirm[confirm.length - 1].props.onPress());
    expect(guard.setEnabled).toHaveBeenCalledWith(false);
    expect(renderer.toJSON()).toBeNull();
  });
});
