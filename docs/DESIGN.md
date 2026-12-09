# Empire: Rise — visual and gameplay design

## Art direction

**Theme:** an atlas of a young civilization — a mix of a historical map, engraving, and a premium tabletop strategy game.

**Palette**
- Night slate (#0D141B): background and large surfaces.
- Deep pine (#183B35): forests and friendly territory.
- Old gold (#C29246): primary actions, rewards, and active states.
- Parchment (#F1E8D2): primary text.
- Copper (#A76B45): danger and military actions.
- Mist (#53676B): secondary labels.

**Map graphics**
- Axial hex grid with thin dark borders.
- Terrain differs through both colour and silhouette: trees, mountain peaks, hills, waves, grass and sand.
- Cities use a gold settlement mark; units use circular faction tokens, unit symbols and health pips.
- Undiscovered cells are hidden; explored cells outside current sight are darkened.
- Selected hexes use a gold outline. Available actions are visually distinct from secondary information.

## Information architecture

### Main menu
1. New Empire.
2. Continue Campaign when a save exists.
3. Chronicle and Rules.
4. Settings.
5. Exit.

### New campaign setup
- Map size: small (radius 3), standard (4), large (5).
- Difficulty: Settler, Strategist, Emperor.
- Random seed for reproducible world generation.

### Game screen
- Header: turn, gold, food, science and pause.
- Main area: map, selected hex and fog of war.
- Context panel: selected unit, city or terrain.
- Orders panel: movement, city founding, combat, recruitment and improvements.
- Bottom action: end turn and collect income.

### Pause
- Resume.
- Settings.
- Chronicle.
- Save and return to menu.

### Settings
- High-contrast theme.
- Large text.
- Haptic feedback.

## Core campaign loop

Explore → choose a site → found a city → produce resources → grow population → research → defend with an army → expand. Cities produce income, farms add food, and mines add gold. Barbarians create early military pressure.

## Initial economy targets

| System | Value |
|---|---:|
| Gold per city each turn | 3 |
| Food per city each turn | 2 |
| Science per city each turn | 3 |
| Farm | +1 food each turn |
| Mine | +1 gold each turn |
| Warrior | 25 gold |
| Settler | 45 gold |
| Farm / mine | 12 gold |
| Population growth | 12 food per population |

These values are initial prototype targets, not a final balance. The Python simulator checks the progression curve.

## Roadmap

**Milestone 0.2 — foundations:** main menu, campaign setup, variable map sizes and difficulty, save/load, native C++ hex kernel, Python balance tool and JavaScript map preview.

**Milestone 0.3 — strategic depth:** rival civilizations, AI opponents, diplomacy, city-states, trade routes, strategic resources, more buildings and units.

**Milestone 0.4 — world simulation:** biomes, rivers, coastlines, natural wonders, events, campaigns and science/culture/domination victory paths.

**Milestone 0.5 — campaign goals:** three explicit victory paths, a persistent goal tracker, and automated tests for domination, science and culture wins. Browser/PWA and iPhone-era notes below are historical only; the active release target is Android and desktop.

## UX principles
- All primary actions should be reachable with one hand.
- Primary touch targets should be at least 44 dp high.
- Prices are shown before purchases.
- Ending a turn always requires an explicit action.
- Important actions auto-save.
- Accessibility settings affect the live interface.
- The game is offline and requests no unnecessary permissions.


## Archived browser client design (legacy only; not an active target)

The PWA follows the same night-slate / old-gold atlas theme but adapts the layout for touch:
- a compact safe-area-aware top resource strip;
- a large thumb-scrollable hex map;
- a contextual command panel below the map;
- a fixed five-destination bottom navigation bar;
- no hover-only critical controls;
- system-font fallback and no external font dependency, so core UI remains available offline.

Safari's Add to Home Screen mode uses the standalone display mode, theme metadata and a local service-worker cache. The browser build uses localStorage for one active campaign plus JSON import/export for backup.


## Living world update — 0.4

- **Seasons:** spring boosts food, summer production, autumn gold and winter science. The season is visible beside the turn counter.
- **World events:** every fourth turn a deterministic event adds a short economic or cultural bonus and is recorded in the chronicle.
- **Natural wonders:** the first discovery grants a one-time treasury and culture reward; owning nearby land improves city yields.
- **Rivers:** visible river marks improve food and gold yields for nearby cities. River strokes animate in the iPhone map unless reduced motion is enabled.
- **Visual hierarchy:** the web title screen uses a custom SVG atlas vignette; the map has clearer selection, animated river flow and a subtle glow on wonder markers.


## Victory paths — 0.5

- **Military domination:** capture two rival capitals through siege.
- **Scientific supremacy:** research Astronomy and control four cities.
- **Cultural legacy:** accumulate 220 culture while controlling at least three cities.

Android saves now store the selected victory type. Save format v4 reads earlier Android saves (versions 1–3) without discarding campaign state. The iPhone chronicle displays live progress toward all three conditions.


## Godot migration — 0.6.1

The main client uses Godot 4.7.2 stable so Android and desktop share a scene tree, input layer and campaign model. The previous native Canvas/Kotlin client stays as a compatibility fallback.

### Rendering tiers
- 2D uses a clean atlas treatment: six-sided axial cells, terrain silhouettes, fog-of-war, political borders, resources, city/army tokens and river/wonder details.
- 2.5D tilts an orthographic 3D camera over a low-poly hex world.
- 3D uses a perspective camera, low-poly relief, city keeps, forests and unit markers.
- Pixel mode renders the map through a reduced-resolution viewport with nearest-neighbour scaling; interface text remains crisp.
- Low / Medium / High quality profiles adjust mesh density and shadow settings.

### Platforms and usability
- Android is locked to landscape; the left map region and right contextual command area remain visible at once.
- Desktop starts at 1280×720 and resizes for windowed or full-screen use.
- Russian, English and Spanish share a single translation table. Save files store game state, not translated labels.
- Browser/PWA experiments are archived and are not active targets.

### Nations and gameplay hardening
- Exactly three civilizations: Aurelia, Westmark and Sylvanor. Barbarian camps are hostile neutral units, not a fourth nation.
- Each civilization has a distinct passive trait: Aurelia gains culture from cities; Westmark gains treasury gold; Sylvanor gains production near forests.
- The technology tree requires prerequisite research. City founding and farm/mine placement validate terrain and proximity. Combat, fortification, sieges and rival military AI are tested.
- Save files use version 2 with migration from version-1 campaigns, removal of Karajar, validation and backup recovery.

### Architectural boundary
`EmpireState` is the authoritative rules model. The 2D and 3D renderers consume the same state and report axial selections back to the same input layer. Changing the graphics mode must not alter simulation rules, map generation or campaign saves.
