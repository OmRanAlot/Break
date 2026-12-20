# Installation

This guide covers building Break for Android, installing it on your phone, and removing it. Break has no app store release, so you build it from source.

> Break is Android-only. The `ios/` folder exists from the React Native template, but the monitoring and blocking features are not implemented for iOS.

## What you need

- A computer (Windows, macOS, or Linux)
- Node.js 18 or newer
- Android Studio with an Android SDK (for the build tools and an emulator, if you want one)
- A JDK compatible with the Android Gradle Plugin in this project (Android Studio's bundled JDK works)
- An Android phone with **Developer options** and **USB debugging** turned on

## 1. Build and install from source

```bash
npm install
npm start            # terminal 1: keep this running
npm run android      # terminal 2: builds and installs on the connected phone or emulator
```

For a release build you can install on your phone without a computer connected:

```bash
cd android
./gradlew assembleRelease
```

The APK is written to `android/app/build/outputs/apk/release/`.

## 2. Install the APK on a phone

1. Copy `app-release.apk` to the phone and open it, or install it from the computer with `adb install app-release.apk`.
2. Open Break and follow the setup screens. It asks for:
   - **Usage Access**
   - **Accessibility**
   - **Display over other apps**
3. **If Android says the accessibility setting is restricted:** this happens on Android 13 and newer for apps installed from a file. Open Android Settings → Apps → Break → ⋮ → **Allow restricted settings**, then try again. The menu item appears only after Android has refused once.

## 3. Optional: let Break turn its accessibility service back on

Only needed for the automatic part of "Keep protection on" (see [FEATURES.md](FEATURES.md#keep-protection-on-optional)). Without it, Break adds pauses and reminds you, but can't turn itself back on.

1. On the phone, turn on Developer options → USB debugging and connect it to the computer.
2. Run:

   ```bash
   adb shell pm grant com.Break android.permission.WRITE_SECURE_SETTINGS
   ```

3. Customize → Accessibility protection should now say **Auto turn-on: ready**.

This permission lets an app change Android's protected settings. Break uses it only to switch its own accessibility service back on. To undo it:

```bash
adb shell pm revoke com.Break android.permission.WRITE_SECURE_SETTINGS
```

### Limits

"Keep protection on" adds friction; it can't lock the phone. These still work:

- Waiting out the pauses, or turning the option off in Break after 5 minutes.
- Force-stopping Break. It starts again when you open it.
- Safe mode, where Android runs no installed apps.
- Uninstalling Break.
- Android's Advanced Protection Mode may block Break's accessibility service altogether. Break can't change that.

Some phone brands build their own settings pages, so the settings-page pause may not appear on every phone.

## 4. Removing Break

1. If "Keep protection on" is on, turn it off first: Customize → Accessibility protection, then wait 5 minutes.
2. If "Prevent deletion" is on, wait out its 60-second pause on the uninstall screen. If you set a deletion phrase, you'll also need to type it (see [PRIVACY.md](PRIVACY.md#optional-deletion-phrase)).
3. Uninstall Break as usual. Its settings and permissions, including the one granted from a computer, go with it.

If you are stuck, start the phone in safe mode and uninstall Break there, or run `adb uninstall com.Break`.

## Troubleshooting

| Problem | Try |
|---------|-----|
| Metro shows stale code | `npx react-native start --reset-cache` |
| Android build fails | `cd android`, `./gradlew clean`, then `cd ..` and rebuild |
| Strange dependency errors | Delete `node_modules`, then run `npm install` again |
| `npm run android` can't find a device | Check `adb devices` shows your phone, and that USB debugging is allowed |

For developer setup and project layout, see [DEVELOPMENT.md](DEVELOPMENT.md).
