# Empire: Rise — iPhone Web Edition

The web client is a responsive, offline-capable Progressive Web App (PWA). It is designed for Safari on iPhone and also works on desktop browsers.

## Play

The web bundle is ready, but GitHub Pages needs a one-time repository setting before the public URL can go live:

1. Open **Repository → Settings → Pages**.
2. Under **Build and deployment**, set **Source** to **GitHub Actions**.
3. Save the setting.
4. Open **Actions → iPhone Web App → Run workflow**.

After the deployment job succeeds, open:

https://1djn-lgtm.github.io/4X/

The connected GitHub integration cannot create the Pages site automatically, so this first setting must be applied by the repository owner. Until then, download the static bundle from the workflow artifact or host it on any static HTTPS host.

### Add to iPhone Home Screen

1. Open the link in **Safari** (not an in-app browser).
2. Tap **Share**.
3. Choose **Add to Home Screen**.
4. Enable **Open as Web App**, if Safari shows that option, then tap **Add**.

The app caches its files after the first successful load. Campaign state is stored in this browser on this device. Use **Export JSON** in the game to move a save to another browser or device.

## Features

- Touch-friendly, responsive hex map with fog of war, faction borders, rivers, terrain, resources and natural wonders.
- Four civilizations: player plus three AI rivals with different economic, scientific and military tendencies.
- City founding, settlement expansion, population, city focus and production queues.
- Buildings: granary, library, barracks, market, walls, monument, university, harbor and workshop.
- Units: settlers, warriors, archers, spearmen, scouts and rival armies.
- Strategic improvements: farms, mines, lumber mills and pastures, with city-yield bonuses applied during each turn.
- Fifteen technologies across four eras, with prerequisites and selected research.
- Diplomacy: gifts, trade agreements, non-aggression pacts, alliances, war and peace.
- AI expansion, production, border pressure, movement, attacks and sieges.
- Three victory paths: domination, science and culture, with live progress shown in the chronicle.
- Four seasonal phases with per-city economy modifiers and a world event every fourth turn.
- One-time discovery rewards for natural wonders, recorded in the chronicle and retained in saves.
- Local auto-save, manual export/import and an in-game chronicle.
- Service-worker cache for offline reopening after the first load.

## Local development and tests

No build step or npm dependencies are required:

\`\`\`bash
node --check web/game-core.js
node --check web/app.js
node --check web/sw.js
node web/tests.js
\`\`\`

Open \`web/index.html\` through a local static HTTP server (service workers require HTTPS or localhost).

## Privacy and limitations

The web version does not require an account, backend, analytics, ads, or network permissions. It stores campaigns in browser localStorage and caches its application files with a service worker. Browser data can be cleared by iOS or by the user; export important campaigns periodically.

This is a playable prototype, not a fully balanced commercial strategy game. Diplomacy, trade logistics, AI pathfinding, sieges and victory conditions are intentionally lightweight. Test on current iOS Safari and a range of screen sizes before wider distribution.


The Chronicle panel includes live progress for each path: two rival capitals, Astronomy plus four cities, or 220 culture plus three cities.


> Архивный клиент. С версии 0.6 развитие сосредоточено на Android APK и настольных сборках Godot. iPhone/PWA-деплой прекращён.
