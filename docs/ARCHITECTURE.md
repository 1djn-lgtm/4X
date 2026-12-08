# Architecture by language

There is no HTML implementation in the repository: the first Android prototype was already written in Kotlin. The project is therefore split by the role each language performs, rather than inventing a fake HTML-to-four-languages conversion.

- **Kotlin** — Android application, UI, game state, touch controls and save/load.
- **C++17 (Android NDK/JNI)** — fast deterministic hex-grid operations: axial distance and seeded terrain rolls. Kotlin includes a fallback if the native library is unavailable.
- **Python 3** — external game-balance tools, economy simulation and progression checks. Python is not embedded in the APK.
- **JavaScript (Node.js)** — browser-free SVG map preview and development data checks. This is a developer tool, not an Android WebView wrapper.

This keeps the mobile app native and avoids starting Python or JavaScript runtimes on the phone for basic UI.

## Data flow

seed + axial coordinates → C++ deterministic helpers → Kotlin world model → Android Canvas.

Development tools read the same initial economy rules from tools/balance/balance.json to validate balance and visualize sample maps.
