# Empire: Rise — Android 4X strategy

An original, offline-first, turn-based civilization strategy game for Android phones. The interface is drawn natively with Android Canvas; the project does not embed an HTML game or WebView.

## Version 0.2.0

- Main menu, new-campaign setup, pause screen, chronicle and settings.
- Three map sizes: 37, 61 and 91 hexes.
- Three difficulty presets with different starting gold and barbarian strength.
- Auto-save after meaningful actions and continue-campaign loading.
- Axial hex map with fog of war and illustrated terrain silhouettes.
- Settlers, warriors, cities, population, farms, mines and barbarians.
- Gold, food, science and a seven-step research ladder.
- Offline play; no account, ads, analytics or network permission.

## Languages and architecture

- **Kotlin** — Android UI, game loop, campaign state and persistence.
- **C++17 / Android NDK / JNI** — deterministic hex distance and seeded map helper routines. Kotlin fallback is retained.
- **Python 3** — economy simulator and automated balance checks in `tools/balance`.
- **JavaScript / Node.js** — development-time SVG map preview in `tools/map-preview`.

There is no HTML source to translate: the previous game was already native Kotlin. The new tools are separate by purpose instead of placing unrelated runtimes inside the APK.

## Build and tests

GitHub Actions runs Python unit tests, checks the JavaScript tool, installs Android NDK/CMake, builds the Android debug APK, uploads the APK artifact and publishes a prerelease.

Local build requirements: JDK 17, Android SDK Platform 35, NDK 27.0.12077973, CMake 3.22.1 and Gradle 8.9.

```bash
python3 -m unittest tools/balance/test_balance.py
node --check tools/map-preview/preview.js
node tools/map-preview/preview.js tools/map-preview/sample-map.json /tmp/empire-map.svg
gradle --no-daemon clean assembleDebug
```

Install on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Android details

- Application ID: `com.empirerise.mobile` (debug suffix: `.debug`)
- Minimum Android: 6.0 (API 23)
- Compile / target SDK: 35
- Version: `0.2.0` (versionCode 2)
- Permissions requested: none

The APK from Actions is a debug-signed test build. It is not a Play Store production release. The app should still be smoke-tested on real devices across different screen sizes.
