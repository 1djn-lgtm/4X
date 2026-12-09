"use strict";
const assert = require("node:assert/strict");
const Core = require("./game-core.js");

function run(name, fn) {
  try {
    fn();
    process.stdout.write("✓ " + name + "\n");
  } catch (error) {
    process.stderr.write("✗ " + name + ": " + error.stack + "\n");
    process.exitCode = 1;
  }
}

run("standard map has 91 hexes and four nations", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 777 });
  assert.equal(Object.keys(game.tiles).length, 91);
  assert.equal(game.factions.length, 4);
  assert.equal(game.cities.length, 4);
  assert.equal(game.units.filter(u => u.owner === "player").length, 2);
});


run("frontier includes neutral barbarian camps", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 777 });
  assert.ok(game.units.some(u => u.owner === "barbarian"));
  assert.ok(Object.values(game.tiles).some(t => t.camp));
});

run("hex distance uses axial coordinates", function () {
  assert.equal(Core.axialDistance({q:0,r:0},{q:3,r:-2}), 3);
  assert.equal(Core.axialDistance({q:-2,r:3},{q:2,r:-1}), 4);
});

run("player can move and establish a second city", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 777 });
  const settler = game.units.find(u => u.owner === "player" && u.type === "settler");
  const firstTile = Core.tileAt(game, 2, 0);
  firstTile.terrain = "plains";
  const moved = Core.moveUnit(game, settler.id, 2, 0);
  assert.equal(moved.ok, true);
  settler.moves = 1;
  const secondTile = Core.tileAt(game, 3, -1);
  secondTile.terrain = "plains";
  const movedAgain = Core.moveUnit(game, settler.id, 3, -1);
  assert.equal(movedAgain.ok, true);
  const founded = Core.foundCity(game, settler.id);
  assert.equal(founded.ok, true);
  assert.equal(Core.ownedCities(game, "player").length, 2);
});


run("farms, mines and rivers affect city economy", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 777 });
  const city = Core.ownedCities(game, "player")[0];
  const farmTile = Core.tileAt(game, 0, 1);
  const mineTile = Core.tileAt(game, 1, 0);
  farmTile.owner = "player";
  farmTile.terrain = "plains";
  farmTile.improvement = "farm";
  mineTile.owner = "player";
  mineTile.terrain = "hills";
  mineTile.improvement = "mine";
  mineTile.river = true;
  const yieldNow = Core.cityYield(game, city);
  assert.ok(yieldNow.food >= 4);
  assert.ok(yieldNow.production >= 3);
  assert.ok(yieldNow.gold >= 4);
});

run("defeating a neutral barbarian clears its camp", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 777 });
  game.units = game.units.filter(u => u.owner !== "barbarian");
  const tile = Core.tileAt(game, 1, 1);
  tile.terrain = "plains";
  tile.camp = true;
  game.units.push({ id: 999, type: "barbarian", owner: "barbarian", q: 1, r: 1, hp: 2, moves: 1, veteran: 0, fortified: false });
  const warrior = game.units.find(u => u.owner === "player" && u.type === "warrior");
  const result = Core.moveUnit(game, warrior.id, 1, 1);
  assert.equal(result.ok, true);
  assert.equal(game.units.some(u => u.id === 999), false);
  assert.equal(tile.camp, false);
});

run("campaign save restores map, cities, units and treasury", function () {
  const game = Core.createGame({ radius: 4, difficulty: 0, seed: 987 });
  game.gold += 37;
  const restored = Core.restore(Core.snapshot(game));
  assert.equal(restored.gold, game.gold);
  assert.equal(Object.keys(restored.tiles).length, 61);
  assert.equal(restored.units.length, game.units.length);
  assert.equal(restored.cities.length, game.cities.length);
});

run("gift diplomacy spends gold and improves relations", function () {
  const game = Core.createGame({ radius: 5, difficulty: 0, seed: 222 });
  const rival = Core.faction(game, "westmark");
  const before = rival.relation;
  const gold = game.gold;
  const result = Core.diplomacy(game, "westmark", "gift");
  assert.equal(result.ok, true);
  assert.equal(game.gold, gold - 20);
  assert.equal(rival.relation, before + 22);
});

run("technology prerequisites are respected", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 12 });
  const locked = Core.chooseResearch(game, "writing");
  assert.equal(locked.ok, false);
  assert.equal(Core.chooseResearch(game, "agriculture").ok, true);
});

run("long campaign turns advance without invalid state", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 456 });
  for (let i = 0; i < 30 && !game.gameOver; i++) Core.endTurn(game);
  assert.equal(game.turn, 31);
  assert.ok(game.gold >= 0);
  assert.ok(game.cities.length >= 4);
  assert.ok(game.units.every(u => Number.isInteger(u.q) && Number.isInteger(u.r)));
});


run("season cycle gives predictable city bonuses", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 53 });
  assert.equal(Core.currentSeason(game).name, "Весна");
  for (let i = 0; i < 1; i++) Core.endTurn(game);
  assert.equal(Core.currentSeason(game).name, "Лето");
  for (let i = 0; i < 2; i++) Core.endTurn(game);
  assert.equal(Core.currentSeason(game).name, "Зима");
  assert.equal(Core.currentEra(game), "Древность");
});

run("world event appears on a four-turn cycle and updates the chronicle", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 91 });
  for (let i = 0; i < 3; i++) Core.endTurn(game);
  assert.ok(game.worldEvent);
  assert.equal(game.worldEvent.turn, 4);
  assert.ok(game.events.some(event => event.text.indexOf(game.worldEvent.title) >= 0));
  const restored = Core.restore(Core.snapshot(game));
  assert.equal(restored.worldEvent.id, game.worldEvent.id);
});

run("discovering a natural wonder gives a one-time reward", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 18 });
  const tile = Core.tileAt(game, 2, 0);
  tile.terrain = "plains";
  tile.wonder = "Небесный кратер";
  const settler = game.units.find(unit => unit.owner === "player" && unit.type === "settler");
  settler.q = 1;
  settler.r = 0;
  settler.moves = 1;
  const beforeGold = game.gold;
  const beforeCulture = game.culture;
  const result = Core.moveUnit(game, settler.id, 2, 0);
  assert.equal(result.ok, true);
  assert.ok(game.discoveredWonders.includes(Core.hexId(2, 0)));
  assert.equal(game.gold, beforeGold + 5);
  assert.equal(game.culture, beforeCulture + 8);
  const once = game.gold;
  Core.updateVision(game);
  assert.equal(game.gold, once);
});

run("era advances as research milestones accumulate", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 44 });
  game.researched = ["agriculture","pottery","writing","bronze","wheel"];
  assert.equal(Core.currentEra(game), "Классика");
  game.researched = ["agriculture","pottery","writing","bronze","wheel","currency","mathematics","engineering"];
  assert.equal(Core.currentEra(game), "Средневековье");
});


run("domination victory requires two rival capitals", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 777 });
  const rivals = game.factions.filter(faction => faction.id !== "player");
  const firstCapital = game.cities.find(city => city.id === rivals[0].capitalId);
  const secondCapital = game.cities.find(city => city.id === rivals[1].capitalId);
  firstCapital.owner = "player";
  Core.checkVictory(game);
  assert.equal(game.gameOver, false);
  secondCapital.owner = "player";
  Core.checkVictory(game);
  assert.equal(game.victory, "domination");
  assert.equal(game.gameOver, true);
});

run("science victory requires astronomy and four controlled cities", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 778 });
  const capital = Core.ownedCities(game, "player")[0];
  for (let i = 0; i < 3; i++) {
    game.cities.push(Object.assign({}, capital, { id: 900 + i, q: i + 2, r: 2, name: "Научный город " + i }));
  }
  Core.checkVictory(game);
  assert.equal(game.gameOver, false);
  game.researched.push("astronomy");
  Core.checkVictory(game);
  assert.equal(game.victory, "science");
  assert.equal(game.gameOver, true);
});

run("culture victory requires 220 culture and three controlled cities", function () {
  const game = Core.createGame({ radius: 5, difficulty: 1, seed: 779 });
  const capital = Core.ownedCities(game, "player")[0];
  game.cities.push(Object.assign({}, capital, { id: 910, q: 2, r: 1, name: "Культурный город" }));
  game.culture = 220;
  Core.checkVictory(game);
  assert.equal(game.gameOver, false);
  game.cities.push(Object.assign({}, capital, { id: 911, q: 3, r: 0, name: "Город мастеров" }));
  Core.checkVictory(game);
  assert.equal(game.victory, "culture");
  assert.equal(game.gameOver, true);
});


run("three-language localization covers common interface labels", function () {
  const I18n = require("./i18n.js");
  assert.equal(I18n.translateText("НАСТРОЙКИ", "en"), "SETTINGS");
  assert.equal(I18n.translateText("НАСТРОЙКИ", "zh-CN"), "设置");
  assert.equal(I18n.translateText("Весна", "en"), "Spring");
  assert.equal(I18n.translateText("Весна", "zh-CN"), "春季");
  assert.equal(I18n.translateText("Союз вольных городов", "en"), "Free Cities League");
  assert.equal(I18n.translateText("Союз вольных городов", "zh-CN"), "自由城邦联盟");
  assert.equal(I18n.translateText("Настройки", "ru"), "Настройки");
});
