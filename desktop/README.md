# Empire: Rise — Desktop

Offline PC release of the Empire: Rise turn-based 4X strategy.

## Development

Requirements: Node.js 24 and npm.

```bash
npm install
npm start
```

## Packages

```bash
npm run dist -- --win
npm run dist -- --mac
npm run dist -- --linux
```

The build produces a Windows NSIS installer and portable executable, macOS DMG, and Linux AppImage/deb packages. Unsigned packages are intended for testing; official code-signing certificates are not included.

The renderer is shared with the web game client under `../web`. Saves are stored by Electron in the app's local user-data directory.

## Keyboard

- WASD / arrows: move selected unit.
- Space / Enter: end turn.
- 1–5: switch panels.
- Escape: settings.
- Ctrl+N: new campaign.
- Ctrl+E: export save.
