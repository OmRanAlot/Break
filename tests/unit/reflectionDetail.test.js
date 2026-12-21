/** ReflectionDetailScreen — leaving the screen must not throw. */
import React from 'react';
import Renderer, { act } from 'react-test-renderer';
import { NativeModules } from 'react-native';

jest.mock('react-native-safe-area-context', () => ({
  useSafeAreaInsets: () => ({ top: 0, bottom: 0, left: 0, right: 0 }),
}));

test('opens an entry and closes without an effect-cleanup error', async () => {
  const entry = {
    id: '1',
    domain: 'youtube.com',
    message: 'Looking for a tutorial',
    createdAtMs: 0,
    typingDurationMs: 4000,
  };
  NativeModules.ReflectionModule = {
    getReflection: jest.fn().mockResolvedValue(entry),
  };
  const Screen =
    require('../../components/Reflections/ReflectionDetailScreen').default;
  let renderer;
  await act(async () => {
    renderer = Renderer.create(
      <Screen navigation={{}} route={{ params: { id: '1' } }} />,
    );
  });
  expect(JSON.stringify(renderer.toJSON())).toContain('Looking for a tutorial');
  await expect(act(async () => renderer.unmount())).resolves.not.toThrow();
});
