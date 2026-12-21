import React, { useRef, useState } from 'react';
import {
  View,
  StyleSheet,
  ActivityIndicator,
  TouchableOpacity,
  Text,
  SafeAreaView,
} from 'react-native';
import { WebView } from 'react-native-webview';
import { INSTAGRAM_CSS, YOUTUBE_CSS, buildInjectionScript } from './injections';
import { colors } from '../../design/tokens';

const s = colors.stitch;

const PLATFORMS = {
  instagram: {
    url: 'https://www.instagram.com',
    css: INSTAGRAM_CSS,
    label: 'Instagram',
  },
  youtube: {
    url: 'https://www.youtube.com',
    css: YOUTUBE_CSS,
    label: 'YouTube',
  },
};

/** Centred message with one action, used when there is no page to show. */
const BrowserMessage = ({ text, action, onPress, style }) => (
  <View style={[styles.message, style]}>
    <Text style={styles.messageText}>{text}</Text>
    {action && (
      <TouchableOpacity
        onPress={onPress}
        style={styles.messageButton}
        accessibilityRole="button"
        accessibilityLabel={action}
      >
        <Text style={styles.messageButtonText}>{action}</Text>
      </TouchableOpacity>
    )}
  </View>
);

/**
 * Validates the platform before mounting the browser. It arrives from a deep link
 * (Break://browser/:platform) that any app or web page can send, so an unknown
 * value must not crash. Own-property check: "constructor" is not a platform.
 */
export function BrowserScreen({ route, navigation }) {
  const platform = route?.params?.platform ?? 'instagram';
  const isSupported = Object.prototype.hasOwnProperty.call(PLATFORMS, platform);
  if (!isSupported) {
    console.warn('[Browser] unsupported platform in link');
    return (
      <SafeAreaView style={styles.container}>
        <TopBar label="Break" onClose={() => navigation.goBack()} />
        <BrowserMessage text="Break can’t open that link." />
      </SafeAreaView>
    );
  }
  return (
    <PlatformBrowser config={PLATFORMS[platform]} navigation={navigation} />
  );
}

/** Close button, optional in-page Back, and title. */
const TopBar = ({ label, onClose, onBack }) => (
  <View style={styles.topBar}>
    <TouchableOpacity
      onPress={onClose}
      style={styles.closeButton}
      accessibilityRole="button"
      accessibilityLabel="Close browser"
    >
      <Text style={styles.closeText}>✕</Text>
    </TouchableOpacity>

    {onBack && (
      <TouchableOpacity onPress={onBack} style={styles.backButton}>
        <Text style={styles.backText}>← Back</Text>
      </TouchableOpacity>
    )}

    <Text style={styles.platformLabel}>{label}</Text>
  </View>
);

/** The WebView itself, for a platform already known to be supported. */
function PlatformBrowser({ config, navigation }) {
  const webviewRef = useRef(null);
  const [loading, setLoading] = useState(true);
  const [canGoBack, setCanGoBack] = useState(false);

  const injectionScript = buildInjectionScript(config.css);

  return (
    <SafeAreaView style={styles.container}>
      <TopBar
        label={`${config.label} — Distraction-Free`}
        onClose={() => navigation.goBack()}
        onBack={canGoBack ? () => webviewRef.current?.goBack() : undefined}
      />

      {loading && (
        <ActivityIndicator
          style={styles.loader}
          size="large"
          color={s.seafoam}
        />
      )}

      <WebView
        ref={webviewRef}
        source={{ uri: config.url }}
        injectedJavaScriptBeforeContentLoaded={injectionScript}
        injectedJavaScript={injectionScript}
        sharedCookiesEnabled={true}
        thirdPartyCookiesEnabled={true}
        allowsInlineMediaPlayback={true}
        mediaPlaybackRequiresUserAction={false}
        allowsAirPlayForMediaPlayback={true}
        // Replaces Android's raw "Webpage not available" page when offline.
        renderError={() => (
          <BrowserMessage
            // Covers the WebView, which keeps Android's own error page underneath.
            style={StyleSheet.absoluteFill}
            text={`Could not load ${config.label}. Check your connection.`}
            action="Try again"
            onPress={() => webviewRef.current?.reload()}
          />
        )}
        onError={({ nativeEvent }) => {
          console.warn('[Browser] load failed, code=' + nativeEvent.code);
          setLoading(false);
        }}
        onLoadStart={() => setLoading(true)}
        onLoadEnd={() => setLoading(false)}
        onNavigationStateChange={state => setCanGoBack(state.canGoBack)}
        onMessage={event => {
          if (__DEV__) console.log('[WebView]', event.nativeEvent.data);
        }}
        style={styles.webview}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: s.navy,
  },
  topBar: {
    height: 48,
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 16,
    backgroundColor: s.appSurface,
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: s.appBorder,
  },
  closeButton: {
    marginRight: 12,
    padding: 4,
  },
  closeText: {
    fontSize: 16,
    color: s.seafoam,
  },
  backButton: {
    marginRight: 12,
  },
  backText: {
    fontSize: 15,
    color: s.seafoam,
  },
  platformLabel: {
    fontSize: 14,
    color: s.mint,
    fontWeight: '500',
    flex: 1,
  },
  loader: {
    position: 'absolute',
    top: '50%',
    left: '50%',
    zIndex: 10,
  },
  webview: {
    flex: 1,
  },
  message: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 20,
    padding: 32,
    backgroundColor: s.navy,
  },
  messageText: {
    fontSize: 17,
    lineHeight: 25,
    color: s.mint,
    textAlign: 'center',
  },
  messageButton: {
    minHeight: 48,
    justifyContent: 'center',
    paddingHorizontal: 28,
    borderRadius: 24,
    backgroundColor: s.seafoam,
  },
  messageButtonText: { fontSize: 16, fontWeight: '600', color: s.navy },
});
