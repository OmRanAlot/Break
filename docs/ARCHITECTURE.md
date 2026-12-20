# Architecture

A plain-language map of how Break is put together. For the detailed internal notes, bug list, and task history, see [TASKS.md](TASKS.md).

## The big picture

Break has two halves that talk to each other:

- **The app screens** are written in React Native and TypeScript. They handle setup, settings, modes, and the usage overview.
- **The phone-side services** are written in Java and Kotlin for Android. They do the work that has to keep running when the app is closed: watching which app is open, reading the screen for feeds, and drawing the pause screens.

The screens talk to the services through a small bridge of native modules.

```text
 Break screens (React Native)
        │  bridge (native modules)
        ▼
 Android services (Java/Kotlin)
   ├─ App monitor        checks the open app, shows the pause
   ├─ Accessibility      recognizes Reels, Shorts, and blocked sites
   ├─ Background service keeps monitoring running
   └─ Modes & schedules  switches modes on a timer or alarm
        │
        ▼
 Android system APIs (usage stats, accessibility, overlays, alarms)
```

## Main pieces

| Piece | What it does |
|-------|--------------|
| **Screens** (`components/`) | Home, Customize, permissions and setup, the browser, and progress |
| **Bridge modules** (`android/app/src/main/java/com/breqk/bridge/`) | Let the screens read settings and start or stop monitoring |
| **App monitor** (`monitor/`) | Checks the open app about once a second and shows the pause when needed |
| **Accessibility service** (`accessibility/`, `shortform/`) | Reads what's on screen to find the Reels and Shorts feeds and blocked sites, and leaves DMs and long-form video alone. Nothing is stored |
| **Background service** (`service/`) | Keeps monitoring alive while Break is closed |
| **Preferences** (`prefs/`) | Stores settings on the phone in one place |
| **Modes** (`mode/`) | Per-app overrides and schedules, managed through alarms |
| **Reflection gate** (`reflection/`) | Blocks a site until a reflection is saved to a private on-device database. See [REFLECTIONS.md](REFLECTIONS.md) |

## Project layout

```text
App.tsx                                  App entry point and navigation
components/                              Screens and shared UI
android/app/src/main/java/com/breqk/     Native Android services, modules, and detectors
tests/unit/                              Jest tests for JavaScript logic
tests/static/                            Checks that the native and JS pieces are wired correctly
docs/                                    These docs, plus task history in TASKS.md
```

## Design choices

- **Everything local.** Break is built around the phone, not a server, so there is nothing to sign in to and nothing to sync. See [PRIVACY.md](PRIVACY.md).
- **Android-first.** The features rely on Android APIs (usage stats, accessibility, overlays) that iOS does not offer to apps like this.
- **Block the scroll, not the app.** Break targets only the infinite short-video feeds (Instagram Reels, YouTube Shorts). DMs and long-form video stay usable. See [FEATURES.md](FEATURES.md#reels-and-shorts-only-the-infinite-scroll-is-blocked).
- **Friction over lock.** The protections are meant to slow you down, not to be impossible to undo. See [FEATURES.md](FEATURES.md#keep-protection-on-optional).

## Status

Break is actively developed. The Android app and its core flows are working, but accessibility-based detection can break when the apps it watches change their interfaces. Automated tests cover selected logic and project wiring; they don't replace testing on a real device.

Only Android is supported. iOS is not supported.

## Where to go next

- [DEVELOPMENT.md](DEVELOPMENT.md): set up a dev environment, run tests, and find your way around the code
- [TASKS.md](TASKS.md): architecture notes, bug inventory, and task history
- [LOGGING.md](LOGGING.md): log tags and filter commands for debugging on a device
