# AI, diplomacy and conflict design

## Rival civilizations

The campaign starts with the player and three rival nations:

| Nation | Role | AI emphasis |
|---|---|---|
| Вестмарк | Merchant league | Higher trade yield, treasury growth, more receptive to commercial agreements |
| Сильванор | Forest kingdom | Faster science generation and earlier research milestones |
| Кара-Джар | Steppe empire | Larger desired army, border pressure and a higher chance of declaring war |

Each rival has its own treasury, food, science, technology level, relationship score, diplomatic mood, treaty timers, cities and units. These values are included in the campaign save.

## AI turn sequence

1. **Economy:** collect city income and controlled resource bonuses, grow population, accumulate science and advance the AI research ladder.
2. **Expansion:** recruit settlers when the civilization has fewer than three cities, score reachable hexes by terrain, resources, distance from owned cities and proximity to competitors, then move toward a high-value site.
3. **Military production:** recruit warriors according to the empire's city count and aggression profile.
4. **Tactical movement:** attack adjacent barbarians, defend/expand in peacetime, and move toward player units or settlements at war.
5. **Siege:** a warrior adjacent to an enemy city reduces its defensive strength. At zero defence the city changes owner and restores its garrison.
6. **Diplomacy:** active agreements tick down. Aggressive rivals become more hostile when the player's settlements approach their borders; a sufficiently hostile warmonger can declare war.

The AI is deterministic at the strategic-rule level and uses the campaign seed for the world. The current tactical pathfinder is a greedy hex-distance heuristic, not a deep-search minimax engine. It makes understandable expansion, defense and attack choices but is still a prototype opponent.

## Trade and diplomacy

- **Trade agreement:** costs 15 gold, lasts 10 turns, returns 2 gold and 1 science to the player each turn while active. A rival's commerce trait contributes to acceptance.
- **Non-aggression pact:** costs 10 gold, lasts 10 turns and improves relations. It blocks AI border-war escalation while active.
- **Alliance:** requires at least 55 relation, active trade and non-aggression agreements; lasts 15 turns.
- **Diplomatic gift:** costs 20 gold and increases relation by 22.
- **War:** ends trade and safety agreements. Enemy warriors pursue player units and cities.
- **Peace offer:** transfers a tribute based on comparative military strength, ends active combat and establishes a short non-aggression period.

Diplomacy is surfaced from the game header and pause menu. The screen shows the rival's personality, relations, army, cities, treasury, research level, mood and most recent action.

## City ownership and sieges

A city has an owner and defensive strength. The default defensive strength is 3. A warrior must be adjacent to an enemy city while at war to perform a siege; each siege action consumes its move and removes one defence point. A captured city changes ownership and can be used as part of the player's empire. Rival AI performs the same siege operation against player cities.

## Technology ladder

The 15 sequential research milestones are: Agriculture, Pottery, Writing, Bronze Working, Wheel, Currency, Architecture, Mathematics, Engineering, Education, Compass, Banking, Gunpowder, Printing Press and Astronomy.

Current gameplay bonuses include extra food from Agriculture, additional science from Writing/Education and extra gold from Currency/Banking. Other milestones extend the progression ladder and are available for later content effects.

## Map and visual language

The generated world combines plains, forest, hills, mountains, water, desert, jungle, tundra and marsh. Strategic resources include grain, iron, horses, gems and fish. The map shows faction-coloured settlement markers, faction border tints, visible resources, city defence pips and dashed trade routes when a contract is active and the foreign capital has been discovered.

## Known prototype limits

- There are three fixed rival archetypes; custom faction creation and a larger faction roster are not implemented.
- Diplomacy is bilateral with the player. There is no multi-party congress, spy network, religion, vassalage or world council yet.
- Trade is a timed recurring treaty, not a multi-good market or path-based caravan logistics system.
- Military movement uses a lightweight greedy path heuristic. There is no transport ship, ranged combat or supply-line system yet.
- The technology ladder is sequential rather than a branching prerequisite graph.
- Device/emulator playtesting is still required for balance, touch layout and long campaigns.
