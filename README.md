# Empire: Rise — Android 4X strategy

An original, offline-first, turn-based civilization strategy game for Android phones. The interface is drawn natively with Android Canvas; the project does not embed an HTML game or WebView.

## Version 0.5.0

- Main menu, campaign setup, pause, chronicle, settings and a technology-tree screen.
- Three map sizes: 37, 61 and 91 hexes; nine terrain types and strategic resources.
- Three AI rival civilizations with different economic, research and military personalities.
- AI city expansion, settler and warrior recruitment, barbarian hunting, war-time movement and sieges.
- Trade routes, non-aggression pacts, alliances, diplomatic gifts, declarations of war and peace offers.
- City ownership, defensive strength and capture by siege.
- Fifteen research milestones with economy bonuses.
- Three victory paths: capture two rival capitals, unlock Astronomy and control four cities, or reach 220 culture with three cities; progress is visible during play.
- Auto-save of map, units, cities, rival economies, relations, treaties and research.
- Dynamic four-season cycle with seasonal economy modifiers and world events every fourth turn.
- Discoverable natural wonders grant one-time gold and culture rewards; rivers and wonders improve nearby city yields.
- Improved Android hex rendering for rivers and wonders, plus cultural resource display.
- Offline play; no account, ads, analytics or network permission.

## Four-language architecture

- **Kotlin** — Android UI, game loop, nation simulation, diplomacy, campaign state and persistence.
- **C++17 / Android NDK / JNI** — deterministic axial-hex distance and seeded map helpers. Kotlin fallback is retained.
- **Python 3** — economy and AI design validation, balance simulator and unit tests in `tools/balance`.
- **JavaScript / Node.js** — development-time SVG map preview with biomes and strategic resources in `tools/map-preview`.

There is no HTML source to translate: the previous game was already native Kotlin. The new tools are separated by purpose instead of placing unrelated runtimes inside the APK.

## Build and tests

GitHub Actions validates Python balance and nation rules, checks and runs the JavaScript map preview, installs Android NDK/CMake, builds the Android debug APK, uploads the APK artifact and publishes a prerelease.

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

## Strategy systems

See [AI and diplomacy design](docs/AI_DIPLOMACY.md), [visual/gameplay design](docs/DESIGN.md) and [technical architecture](docs/ARCHITECTURE.md).

## Android details

- Application ID: `com.empirerise.mobile` (debug suffix: `.debug`)
- Minimum Android: 6.0 (API 23)
- Compile / target SDK: 35
- Version: `0.5.0` (versionCode 5)
- Permissions requested: none

The APK from Actions is a debug-signed test build. It is not a Play Store production release. The app should still be smoke-tested on real devices across different screen sizes.


## iPhone / Web version 0.5.0

A separate Progressive Web App is available in `web/`. It uses the same strategic design language and provides a responsive, touch-first client for Safari on iPhone, iPad and desktop browsers.

When the GitHub Pages deployment workflow is complete, open:

**https://1djn-lgtm.github.io/4X/**

On iPhone, open that page in Safari, tap Share → Add to Home Screen, and enable Open as Web App when offered. The service worker caches the client for offline reopening after its first successful load. Save data is kept in local browser storage; use Export JSON / Import JSON to move a campaign between devices.

The web client adds a 15-technology progression tree, four rival civilizations counting the player, city production/focus, buildings and tile improvements, diplomatic gifts and agreements, trade, war, sieges and three victory paths. It is not a native iOS App Store binary.

Web tests:

```bash
node --check web/game-core.js
node --check web/app.js
node --check web/sw.js
node web/tests.js
```

See [web setup and iPhone installation](web/README.md).


### Enable iPhone hosting once

GitHub Pages is not automatically enabled for this repository. Before the public iPhone URL can go live, the repository owner needs to open **Settings → Pages**, choose **GitHub Actions** as the deployment source, and save. Then run **Actions → iPhone Web App → Run workflow**. The target URL is https://1djn-lgtm.github.io/4X/ after the deploy job succeeds.
