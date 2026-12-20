# Privacy

Break is built so your data stays on your phone. This page lists what Break handles, where it goes, and what it never does.

## The short version

- No account, no login, no server.
- Break has no internet permission in its Android manifest, and the app code makes no network requests of its own.
- Nothing about your usage is uploaded.
- The only network traffic is the built-in browser, which loads the sites you choose to open, the same way any browser does.

## What Break stores, and where

| Data | Where it lives | Notes |
|------|----------------|-------|
| Settings (blocked apps, timers, scroll limits, modes, schedules) | On your phone, in Android SharedPreferences | Never sent anywhere |
| Reflections from the restricted-site gate | On your phone, in a private Room database (`reflections.db`) | Only the blocked domain is stored. Full URLs are never saved. See [REFLECTIONS.md](REFLECTIONS.md) |
| App usage and screen-time numbers | Read from Android's usage stats while Break runs | Not copied into Break's own storage |
| Screen content (for feed detection) | Read by Break's accessibility service | Used right away to decide whether to step in. Never saved or sent off the phone |

Android app backup is disabled for Break, so your data isn't copied to a Google backup.

## Permissions and why

| Permission | Why Break needs it |
|------------|--------------------|
| Usage Access | To know which apps you're using |
| Accessibility | To recognize Reels, Shorts, blocked websites, and the settings pages it protects |
| Display over other apps | To show the pause and intervention screens |

Break only uses these for the features in [FEATURES.md](FEATURES.md).

## Optional: deletion phrase

Under Customize → Deletion Prevention you can turn on **"Require phrase to delete"** and choose a phrase. After the 60-second uninstall pause, you must type it exactly (case-sensitive, outer spaces ignored) before the overlay lets the uninstall continue.

- The phrase is stored only in on-device preferences.
- It is checked natively on the phone.
- It is never logged or sent off-device.
- It is off by default. When it's off, the normal 60-second pause is unchanged.

## Questions

If something here doesn't match what you see in the app, that's a bug. Please open an issue in the repository.
