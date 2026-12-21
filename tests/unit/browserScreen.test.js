/**
 * BrowserScreen — deep-link validation, offline state and Shorts removal.
 * The platform comes from Break://browser/:platform, which any app or web page can send.
 */
import React from 'react';
import Renderer, { act } from 'react-test-renderer';
import { WebView } from 'react-native-webview';
import { BrowserScreen } from '../../components/Browser/BrowserScreen';
import { YOUTUBE_CSS } from '../../components/Browser/injections';

let renderer;
const navigation = { goBack: jest.fn() };
const render = async platform => {
  await act(async () => {
    renderer = Renderer.create(
      <BrowserScreen
        route={{ params: { platform } }}
        navigation={navigation}
      />,
    );
  });
};
const text = () => JSON.stringify(renderer.toJSON());
afterEach(async () => {
  await act(async () => renderer.unmount());
  jest.clearAllMocks();
});

test('opens a supported platform', async () => {
  await render('youtube');
  expect(renderer.root.findByType(WebView).props.source.uri).toBe(
    'https://www.youtube.com',
  );
});
test.each(['nope', 'constructor', '__proto__'])(
  'unsupported deep link "%s" shows a message instead of crashing',
  async platform => {
    await render(platform);
    expect(renderer.root.findAllByType(WebView)).toHaveLength(0);
    expect(text()).toContain('can’t open that link');
    await act(async () => {
      renderer.root
        .findAllByProps({ accessibilityLabel: 'Close browser' })[0]
        .props.onPress();
    });
    expect(navigation.goBack).toHaveBeenCalled();
  },
);
test('a failed load offers a retry', async () => {
  await render('youtube');
  let failed;
  await act(async () => {
    failed = Renderer.create(
      renderer.root.findByType(WebView).props.renderError(),
    );
  });
  expect(JSON.stringify(failed.toJSON())).toContain('Check your connection');
  expect(
    failed.root.findAllByProps({ accessibilityLabel: 'Try again' }).length,
  ).toBeGreaterThan(0);
  await act(async () => failed.unmount());
});
test('hides Shorts on the mobile YouTube site, which is what phones are served', () => {
  expect(YOUTUBE_CSS).toContain(
    'ytm-pivot-bar-item-renderer:has(.pivot-shorts)',
  );
  expect(YOUTUBE_CSS).toContain('ytm-shorts-lockup-view-model');
});
