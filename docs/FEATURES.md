# Features

A detailed look at what Break does. For a short overview, see the [README](../README.md).

## Core features

- **App open intercepts:** Choose apps to monitor and add a configurable pause when opening them.
- **Short-form feed interventions:** Detects supported Reels, Shorts, and similar feeds, then shows an in-context intervention. Detection covers Instagram, YouTube, TikTok, Facebook, and Snapchat. Behavior depends on each app's current UI and on Android's accessibility service, so it can change when those apps update.

## Reels and Shorts: only the infinite scroll is blocked

The main idea of Break's feed detection is to stop the endless scroll, not to stop the apps.

- **Instagram Reels:** When you scroll the Reels feed too far, Break steps in. You can still use Instagram normally.
- **YouTube Shorts:** When you scroll the Shorts feed too far, Break steps in. You can still use YouTube normally.

**Still works:**

- Direct messages on Instagram. You can still DM people.
- Long-form YouTube videos, including the ones you open from search, your subscriptions, or the home page.
- Posts, stories, and your feed on Instagram, and everything else in those apps outside the short-video feed.

Break uses the accessibility service to tell the short-video feed apart from the rest of the app. The YouTube detector is written to avoid false matches on long-form pages, and the Instagram detector looks for the Reels screen. If a detection is wrong for your app version, see the notes in [TASKS.md](TASKS.md).
- **Modes and schedules:** Create modes with per-app overrides and schedules. Switch modes by hand, or let them start on a schedule.
- **Scroll budgets:** Set limits for supported feeds and track feed activity.
- **Restricted-site reflection gate:** Block configured domains in Break's browser. Before you continue, you save a short reflection. See [REFLECTIONS.md](REFLECTIONS.md).
- **Usage overview:** See screen-time and app-usage information from Android's usage statistics.
- **Privacy and safety controls:** Optional settings and uninstall protection. Break does not use a VPN for monitoring.

## Keep protection on (optional)

Reels, Shorts, and website blocking all need Break's accessibility service. Switching that service off is the quickest way around Break. This option is **off by default**. Turn it on during setup, or under Customize → Accessibility protection.

When it's on, Break does four things:

1. **Pauses the settings page.** Opening Break's page in Android's accessibility settings shows a 60-second pause. If you set a deletion phrase, it also asks for that. Going home always works.
2. **Turns itself back on.** This needs a one-time command from a computer (see [INSTALLATION.md](INSTALLATION.md#3-optional-let-break-turn-its-accessibility-service-back-on)). Break tries at most 3 times in 10 minutes and never changes other apps' services.
3. **Reminds you**, at most once a day, if it can't turn itself back on.
4. **Pauses your apps more often while accessibility is off:** on every open and at least every 5 minutes. Websites can't be blocked during that time.

It adds friction, not a lock. You can turn it off in Break after a 5-minute wait. The [limits](INSTALLATION.md#limits) section lists the ways around it that always remain.

## Related docs

- [INSTALLATION.md](INSTALLATION.md): build, install, and remove the app
- [PRIVACY.md](PRIVACY.md): what data Break handles and where it stays
- [REFLECTIONS.md](REFLECTIONS.md): the reflection gate and its database
- [ARCHITECTURE.md](ARCHITECTURE.md): how the pieces fit together
- [DEVELOPMENT.md](DEVELOPMENT.md): developer setup, tests, and project layout
