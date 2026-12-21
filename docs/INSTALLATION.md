# Installation Guide for Bare React Native Project

This guide is specifically for setting up the Break app in a **bare React Native project** (not Expo).

## Prerequisites

- **Node.js** >= 18
- **React Native CLI** installed globally
- **Android Studio** (for Android development)
- **Xcode** (for iOS development - macOS only)
- **Java Development Kit (JDK)** 11 or newer

## Setup Steps

### 1. Install Dependencies

```bash
# Install all npm dependencies
npm install

# Install the slider component specifically
npm install @react-native-community/slider
```

### 2. Android Setup

#### Install Android Dependencies
```bash
# Navigate to Android directory
cd android

# Clean and build (if needed)
./gradlew clean
./gradlew build

# Return to root
cd ..
```

#### Run on Android
```bash
# Start Metro bundler
npm start

# In another terminal, run Android
npm run android
```

### 3. iOS Setup (macOS only)

#### Install CocoaPods Dependencies
```bash
# Navigate to iOS directory
cd ios

# Install CocoaPods if not already installed
sudo gem install cocoapods

# Install pod dependencies
pod install

# Return to root
cd ..
```

#### Run on iOS
```bash
# Start Metro bundler
npm start

# In another terminal, run iOS
npm run ios
```

## Installing an APK on a phone

1. Install it from a computer with `adb install app-release.apk`, or open the file on the phone.
2. Open Break and follow the setup. It asks for accessibility, usage access and display over other apps.
3. **If Android says the accessibility setting is restricted:** this happens on Android 13 and newer for apps installed from a file. Open Android Settings → Apps → Break → ⋮ → **Allow restricted settings**, then try again. The menu item appears only after Android has refused once.

## Optional: let Break turn its accessibility service back on

Only needed for the automatic part of "Keep protection on". Without it, Break adds pauses and reminds you, but can't turn itself back on.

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

## Removing Break

1. If "Keep protection on" is on, turn it off first: Customize → Accessibility protection, then wait 5 minutes.
2. If "Prevent deletion" is on, wait out its 60-second pause on the uninstall screen.
3. Uninstall Break as usual. Its settings and permissions, including the one granted from a computer, go with it.

If you are stuck, start the phone in safe mode and uninstall Break there, or run `adb uninstall com.Break`.

## Project Structure

```
Break/
├── App.tsx                 # Main app with navigation
├── components/
│   ├── Home/
│   │   └── home.js        # Home tab with overview
│   ├── Customize/
│   │   └── customize.js   # Settings customization
│   └── Progress/
│       └── progress.js    # Progress tracking
├── android/                # Native Android code
├── ios/                    # Native iOS code
└── package.json
```

## Key Features

### Modern UI Design
- **Three-tab navigation**: Home, Customize, Progress
- **Emoji-based icons**: No external icon dependencies
- **Consistent styling**: Modern color scheme and typography
- **Responsive layout**: Works on different screen sizes

### Components
- **Home**: Daily overview, blocked apps, quick actions
- **Customize**: App selection, delay settings, focus modes
- **Progress**: Statistics, achievements, weekly graphs

## Troubleshooting

### Common Issues

#### Metro Bundler Issues
```bash
# Clear Metro cache
npx react-native start --reset-cache
```

#### Android Build Issues
```bash
cd android
./gradlew clean
./gradlew build
cd ..
```

#### iOS Build Issues
```bash
cd ios
pod deintegrate
pod install
cd ..
```

#### Dependencies Issues
```bash
# Remove node_modules and reinstall
rm -rf node_modules
npm install
```

### Platform-Specific Notes

#### Android
- Ensure Android SDK is properly configured
- Check that ANDROID_HOME environment variable is set
- Verify that Android emulator or device is running

#### iOS
- Requires macOS and Xcode
- Ensure CocoaPods is installed and up to date
- Check that iOS Simulator or device is available

## Development

### Start Development Server
```bash
npm start
```

### Run on Device/Emulator
```bash
# Android
npm run android

# iOS
npm run ios
```

### Build for Production
```bash
# Android
cd android
./gradlew assembleRelease
cd ..

# iOS
# Use Xcode to archive and distribute
```

## Dependencies

### Core Dependencies
- `react-native`: 0.80.2
- `react`: 19.1.0
- `@react-navigation/*`: Navigation components
- `@react-native-community/slider`: Customizable slider component

### Development Dependencies
- `typescript`: 5.0.4
- `@types/react-native-vector-icons`: Type definitions
- `eslint`, `prettier`: Code quality tools

## Notes

- This is a **bare React Native project**, not Expo
- All icons are emoji-based for simplicity and compatibility
- The slider component requires proper linking in native projects
- TypeScript is configured but some type warnings may appear (non-blocking)

## Support

For issues specific to this project, check the main README.md file or contact the development team. 