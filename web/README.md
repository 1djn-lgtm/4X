# Empire: Rise — PC edition

This directory contains the desktop renderer and the shared JavaScript game simulation. It is packaged into Windows, macOS and Linux desktop builds by the Electron shell in `desktop/`.

## Run in a browser for development

Open `index.html` through a local static HTTP server, or run the Electron development build from `desktop/`. No game account or backend is needed.

## Languages

The interface can be switched between Russian, English and Simplified Chinese from the title screen or Settings. The selected language is stored locally on the computer.

## PC controls

- WASD or arrow keys: move the selected unit by one adjacent hex.
- Space or Enter: end the current turn.
- 1–5: open Map, Cities, Diplomacy, Science or Chronicle.
- Escape: open or close Settings.
- Ctrl+N: start a new campaign from the desktop menu.
- Ctrl+E: export the current save.

## Features

- Touch-free mouse and keyboard interaction on the full-width desktop layout.
- Three rival civilizations, economy, diplomacy, wars, trade, sieges and city development.
- Four seasons, world events, rivers, natural wonders and fog of war.
- Three victory paths: capture two rival capitals; research Astronomy and control four cities; or reach 220 culture with three cities.
- Local auto-save and manual JSON export/import.

## Tests

```bash
node --check i18n.js
node --check game-core.js
node --check app.js
node tests.js
```

The former iPhone/PWA deployment is discontinued. No GitHub Pages setup is required.
