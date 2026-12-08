# Empire: Rise — Android strategy prototype

An original, offline-first, turn-based 4X strategy game for Android phones. The project is dependency-light: the game is drawn with Android Canvas and uses the Android SDK only.

## Current gameplay

- Procedurally generated 61-hex map with plains, forests, hills, mountains, deserts and water.
- Exploration and persistent fog of war.
- A settler and a warrior at the start of a new campaign.
- City founding, population growth, and turn-based food, gold and science income.
- Recruitment of warriors and settlers, plus farms and mines near owned cities.
- Barbarians that advance toward your territory and can be fought by warriors.
- A small technology tree and a victory objective: found three cities.
- Russian-language, portrait-first touch interface. No account, network access or ads.

## Controls

1. Tap a friendly unit to select it.
2. With a settler selected, choose **Основать город** to create a city.
3. Choose **Переместить**, then tap an adjacent hex to move.
4. Tap a city to recruit a warrior or settler. Tap an eligible nearby tile to build a farm or mine.
5. Use **Завершить ход** to collect income, grow cities, research technologies and advance barbarians.

Warriors attack adjacent barbarians. A warrior needs two successful attacks to defeat a full-health barbarian. Farms add food each turn; mines add gold.

## Build a debug APK

The GitHub Actions workflow builds `app/build/outputs/apk/debug/app-debug.apk` on every push to `main` and uploads it as an Actions artifact. It also publishes the APK as a prerelease asset named `mobile-v0.1.0`.

The debug APK is signed with the standard Android debug key. It is suitable for local testing and sideloading, but is **not** a Play Store release build. A production release needs a developer-controlled upload key and a separate signing configuration.

### Local build

Requires JDK 17, Android SDK Platform 35 and Gradle 8.9:

```bash
gradle --no-daemon assembleDebug
```

Then install with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Project details

- Package: `com.empirerise.mobile` (`.debug` suffix for debug builds)
- Minimum Android version: Android 6.0 (API 23)
- Compile / target SDK: 35
- Version: `0.1.0` (versionCode 1)
- Permissions: none requested
