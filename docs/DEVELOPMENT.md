# Development

How to set up Break for development, run its tests, and find your way around the code. For installing the app on a phone, see [INSTALLATION.md](INSTALLATION.md).

## Requirements

- Node.js 18 or newer
- Python 3 (the test runner is a Python script)
- Android Studio with an Android SDK, plus a phone or emulator
- A JDK compatible with the Android Gradle Plugin in this project

## Setup and run

```bash
npm install
npm start            # terminal 1: Metro bundler
npm run android      # terminal 2: build and launch on the connected phone or emulator
```

Feature detection and blocking should be checked on a real phone with the target apps installed. Emulator behavior can differ.

## Commands

| Command | What it does |
|---------|--------------|
| `npm test` | Runs all tests (Jest and Python static checks) |
| `npm run test:jest` | JavaScript unit tests only |
| `npm run test:static` | Python checks of the native and JS wiring, manifest, and project rules |
| `npm run lint` | ESLint |

More detail on the tests is in [tests/README.md](../tests/README.md).

## Debugging on a device

Break logs with tagged messages. [LOGGING.md](LOGGING.md) lists every tag and the `adb logcat` filter commands to see them.

## Finding your way around

- [ARCHITECTURE.md](ARCHITECTURE.md) gives the big picture and the main pieces.
- [TASKS.md](TASKS.md) has the detailed architecture notes, the known-bug list, and task history. Read it before making changes.
- [current_task.md](current_task.md) is the running log of the work in progress.

## Branches

Branch and pull request conventions are in [git-workflow.md](git-workflow.md).

If you use a coding agent, point it at [ARCHITECTURE.md](ARCHITECTURE.md) and [TASKS.md](TASKS.md) first. They give it the context it needs.
