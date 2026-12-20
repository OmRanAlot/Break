module.exports = {
  root: true,
  extends: '@react-native',
  // Vendored repo and build output, not this app's code.
  ignorePatterns: ['everything-claude-code/', 'android/', 'ios/'],
};
