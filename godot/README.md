# Empire: Rise — Godot edition

**Build:** 0.6.1 · **Engine:** Godot 4.7.2 stable · GDScript · GL Compatibility renderer.

## Targets

- Android APK — landscape, ARM64 + ARMv7, minimum Android API 23.
- Windows Desktop — 64-bit executable.
- Linux/X11 — 64-bit executable.

The same campaign model powers every target. The iPhone/browser build is not part of this release line.

## Nations

- **Аурелия:** +1 culture per owned city each turn.
- **Вестмарк:** the merchant AI receives +4 treasury gold each turn and expands more readily.
- **Сильванор:** cities near forests or jungles gain +1 production per turn.

Barbarian camps are hostile neutral units and do not count as a fourth nation. Old 0.6.0 saves migrate by removing the retired Karajar faction and its units/cities.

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

The campaign model contains procedural axial hex maps and exactly 3 civilizations (Aurelia, Westmark and Sylvanor), each with a distinct passive trait; cities, settlers and military units, barbarian camps, movement, founding, combat, sieges and city capture, terrain-validated farms and mines, strategic resources, natural wonders, rivers, four seasons, world events, a prerequisite-based research tree, diplomacy, enemy military AI, fog of war, chronicle, three victory conditions with a dedicated victory summary dialog, a pause/rules menu, keyboard and touch controls, validated JSON saves with backup recovery and legacy-save migration.

## Controls

- Mouse click / touch: select a hex and issue move/found/build orders.
- `N`: end turn; `Ctrl+S`: save; `Esc`: open pause menu or cancel a pending move.
- The pause menu offers resume, save, quick rules and new campaign. Victory conditions open a results dialog.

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

The regression suite includes nation count and legacy-save migration, research prerequisites, combat and capturing, siege resolution, AI warfare, improvement placement, save replacement and localization.

The GitHub Actions workflow downloads the official 4.7.2 stable editor, imports the project, runs the headless test suite and smoke-tests the main scene. The full export job adds Android/Windows/Linux packages after the project parser and game tests are green.
