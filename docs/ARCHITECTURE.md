# Architecture by language

HTML is not the source of the Android game: the original mobile prototype was already written in Kotlin. The app remains native Android and the project assigns each language to an appropriate role.

- **Kotlin** — Android app, Canvas rendering, turn loop, AI rivals, diplomacy, trade, city ownership, technology progression, save/load and touch interaction.
- **C++17 (Android NDK/JNI)** — deterministic axial-hex distance and seeded map helpers. The app keeps Kotlin fallbacks if the native library is not available.
- **Python 3** — offline economy simulator and design validation for research thresholds, rival archetypes and diplomacy contracts.
- **JavaScript (Node.js)** — developer-time SVG map preview with biomes and resource markers. It is not an embedded WebView and is not required by the APK.

## Data flow

Campaign seed and axial coordinates → C++ deterministic helpers → Kotlin world model → Android Canvas.

Player and rival state (treasury, research, cities, units, relations and treaty timers) → versioned JSON snapshot → Android SharedPreferences.

Balance rules and nation archetypes → Python validation. Map samples → JavaScript SVG preview.
