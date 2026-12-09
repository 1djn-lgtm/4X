# Empire: Rise — Godot edition

**Engine:** Godot 4.7.2 stable · GDScript · GL Compatibility renderer.

## Targets

- Android APK — landscape, ARM64 + ARMv7, minimum Android API 23.
- Windows Desktop — 64-bit executable.
- Linux/X11 — 64-bit executable.

The same campaign model powers every target. The iPhone/browser build is not part of this release line.

## Graphics profiles

- **2D Atlas:** vector-drawn axial hexes, fog of war, faction tint, terrain silhouettes, rivers, resource markers, cities and unit tokens.
- **2.5D:** orthographic camera with an oblique angle, stylized terrain relief and isometric-like city silhouettes.
- **3D:** perspective camera, low-poly terrain meshes, trees, mountain peaks, settlements, unit markers and selectable hexes.
- **Pixel:** reduced-resolution SubViewport with nearest-neighbour scaling for a crisp pixel-art presentation.
- **Quality:** Low reduces detail and disables dynamic shadows; Medium balances detail and performance; High enables the full low-poly scene detail and lighting.

The Android preset is landscape. The desktop baseline is 1280×720 and scales with the window.

## Localization

The base language is Russian. English and Spanish are loaded from `localization/strings.tsv`. The current language is persisted in `user://settings.cfg`; the campaign model and save format are independent of language.

## Game systems

The campaign model contains procedural axial hex maps, 4 factions, cities, settlers and warriors, barbarian camps, movement, founding, combat, sieges, farms and mines, strategic resources, natural wonders, rivers, four seasons, world events, research, diplomacy, fog of war, AI turns, chronicle, three victory conditions, JSON campaign save/load.

## Project map

- `scripts/game_state.gd` — deterministic-ish campaign model and save state.
- `scripts/main.gd` — unified landscape interface and input.
- `scripts/hex_map_2d.gd` — 2D atlas and pixel-style renderer.
- `scripts/hex_map_3d.gd` — 2.5D/3D renderer.
- `scripts/localization.gd` and `localization/strings.tsv` — RU/EN/ES translation.
- `scenes/main.tscn` — main screen.
- `tests/test_suite.gd` — headless game and localization checks.
- `export_presets.cfg` — Android, Windows and Linux export targets.

## Local workflow

Install Godot 4.7.2 stable and open this folder.

```bash
godot --headless --editor --path . --quit
godot --headless --path . --script res://tests/test_suite.gd
mkdir -p ../build
godot --headless --path . --export-release "Android" ../build/Empire-Rise.apk
godot --headless --path . --export-release "Windows Desktop" ../build/Empire-Rise.exe
godot --headless --path . --export-release "Linux/X11" ../build/Empire-Rise.x86_64
```

Android export requires OpenJDK 17, Android SDK and Godot's matching 4.7.2 export templates. Desktop export requires the matching export templates.

## Testing

The GitHub Actions workflow downloads the official 4.7.2 stable editor, imports the project, runs the headless test suite and smoke-tests the main scene. The full export job adds Android/Windows/Linux packages after the project parser and game tests are green.
