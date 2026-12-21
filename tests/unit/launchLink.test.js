/** The deep link that launched the app must open once, never again on remount. */
const load = () => {
  jest.resetModules();
  const { Linking } = require('react-native');
  jest
    .spyOn(Linking, 'getInitialURL')
    .mockResolvedValue('Break://browser/youtube');
  return require('../../components/shared/launchLink');
};

test('returns the launch link once, then nothing', async () => {
  const { takeLaunchLink } = load();
  expect(await takeLaunchLink()).toBe('Break://browser/youtube');
  expect(await takeLaunchLink()).toBeNull();
});
test('a link discarded by setup is not opened afterwards', async () => {
  const { discardLaunchLink, takeLaunchLink } = load();
  discardLaunchLink();
  expect(await takeLaunchLink()).toBeNull();
});
