/* Empire: Rise web simulation core. No browser APIs; works in Node for tests. */
(function (root) {
  "use strict";

  const TERRAIN = {
    plains:   { name: "Равнина", color: "#7d9d60", food: 2, production: 1, defense: 0 },
    forest:   { name: "Лес", color: "#345f43", food: 1, production: 2, defense: 2 },
    hills:    { name: "Холмы", color: "#a18a5d", food: 1, production: 2, defense: 1 },
    mountain: { name: "Горы", color: "#8b969b", food: 0, production: 2, defense: 4, impassable: true },
    water:    { name: "Море", color: "#397d9e", food: 1, production: 0, defense: 0, impassable: true },
    desert:   { name: "Пустыня", color: "#c5a36d", food: 0, production: 1, defense: 0 },
    jungle:   { name: "Джунгли", color: "#426d42", food: 2, production: 1, defense: 2 },
    tundra:   { name: "Тундра", color: "#869fa0", food: 1, production: 1, defense: 1 },
    marsh:    { name: "Болото", color: "#577e6b", food: 2, production: 0, defense: 0 }
  };

  const NATIONS = [
    { id: "player", name: "Аурелия", epithet: "Союз вольных городов", sigil: "✦", color: "#d9b36b", style: "Созидатели", aggression: 32, trade: 58, science: 55 },
    { id: "westmark", name: "Вестмарк", epithet: "Купеческая лига", sigil: "⚓", color: "#73b7bd", style: "Торговцы", aggression: 25, trade: 94, science: 48 },
    { id: "sylvanor", name: "Сильванор", epithet: "Лесное королевство", sigil: "❧", color: "#8eb77a", style: "Хранители знаний", aggression: 30, trade: 54, science: 92 },
    { id: "karajar", name: "Кара-Джар", epithet: "Степная держава", sigil: "⚔", color: "#c97862", style: "Завоеватели", aggression: 88, trade: 39, science: 42 }
  ];

  const TECHS = [
    { id: "agriculture", name: "Земледелие", era: "Древность", cost: 12, desc: "+1 еды с каждого города", prereq: [], icon: "♧", effect: "food" },
    { id: "pottery", name: "Гончарное дело", era: "Древность", cost: 20, desc: "Открывает амбары и хранение зерна", prereq: [], icon: "◉" },
    { id: "writing", name: "Письменность", era: "Древность", cost: 30, desc: "+1 науки с каждого города", prereq: ["pottery"], icon: "✒", effect: "science" },
    { id: "bronze", name: "Обработка бронзы", era: "Древность", cost: 35, desc: "Открывает копейщиков и оружейные", prereq: ["agriculture"], icon: "⚒" },
    { id: "wheel", name: "Колесо", era: "Древность", cost: 42, desc: "Открывает торговые обозы и дороги", prereq: ["pottery"], icon: "◉" },
    { id: "currency", name: "Денежное дело", era: "Классика", cost: 55, desc: "+2 золота с каждого города", prereq: ["writing", "wheel"], icon: "◈", effect: "gold" },
    { id: "mathematics", name: "Математика", era: "Классика", cost: 62, desc: "Усиливает инженерию и осадные машины", prereq: ["writing", "bronze"], icon: "∑" },
    { id: "engineering", name: "Инженерия", era: "Классика", cost: 78, desc: "Открывает акведуки и крепостные стены", prereq: ["mathematics"], icon: "⌂" },
    { id: "education", name: "Образование", era: "Средневековье", cost: 96, desc: "+2 науки с каждого города", prereq: ["mathematics"], icon: "✦", effect: "education" },
    { id: "compass", name: "Компас", era: "Средневековье", cost: 108, desc: "Открывает морскую торговлю", prereq: ["engineering"], icon: "⊕" },
    { id: "banking", name: "Банковское дело", era: "Средневековье", cost: 125, desc: "+3 золота с каждого города", prereq: ["currency", "education"], icon: "▤", effect: "banking" },
    { id: "gunpowder", name: "Порох", era: "Возрождение", cost: 155, desc: "Открывает мушкетёров и артиллерию", prereq: ["engineering", "banking"], icon: "✹" },
    { id: "printing", name: "Книгопечатание", era: "Возрождение", cost: 175, desc: "+3 культуры с каждого города", prereq: ["education"], icon: "▥", effect: "culture" },
    { id: "astronomy", name: "Астрономия", era: "Возрождение", cost: 210, desc: "Ключ к научной победе", prereq: ["compass", "printing"], icon: "☼" },
    { id: "industrial", name: "Промышленность", era: "Индустрия", cost: 260, desc: "Усиливает производство городов", prereq: ["gunpowder", "astronomy"], icon: "⚙" }
  ];

  const BUILDINGS = [
    { id: "granary", name: "Амбар", icon: "▤", cost: 24, production: 1, desc: "+2 еды за ход", food: 2, tech: "pottery" },
    { id: "library", name: "Библиотека", icon: "▥", cost: 34, production: 1, desc: "+3 науки за ход", science: 3, tech: "writing" },
    { id: "barracks", name: "Казармы", icon: "⚔", cost: 30, production: 1, desc: "Новые отряды начинают с бонусом опыта", tech: "bronze" },
    { id: "market", name: "Рынок", icon: "◈", cost: 38, production: 1, desc: "+4 золота за ход", gold: 4, tech: "currency" },
    { id: "walls", name: "Крепостные стены", icon: "▦", cost: 42, production: 2, desc: "+4 к обороне города", defense: 4, tech: "engineering" },
    { id: "monument", name: "Монумент", icon: "♜", cost: 28, production: 1, desc: "+3 культуры за ход", culture: 3 },
    { id: "university", name: "Университет", icon: "✦", cost: 62, production: 2, desc: "+6 науки за ход", science: 6, tech: "education" },
    { id: "harbor", name: "Гавань", icon: "⚓", cost: 48, production: 2, desc: "+3 золота и +2 еды за ход", gold: 3, food: 2, tech: "compass", coastal: true },
    { id: "workshop", name: "Мастерская", icon: "⚒", cost: 54, production: 2, desc: "+4 производства за ход", productionBonus: 4, tech: "engineering" }
  ];

  const UNITS = {
    settler: { name: "Поселенец", icon: "♙", cost: 46, strength: 0, moves: 1, desc: "Основывает города" },
    warrior: { name: "Воин", icon: "⚔", cost: 25, strength: 2, moves: 1, desc: "Ближний бой" },
    archer: { name: "Лучник", icon: "➶", cost: 38, strength: 3, moves: 1, desc: "Оборона и поддержка" },
    spearman: { name: "Копейщик", icon: "⚝", cost: 42, strength: 4, moves: 1, desc: "Сильный защитник" },
    scout: { name: "Разведчик", icon: "⌖", cost: 28, strength: 1, moves: 2, desc: "Быстро исследует мир" },
    barbarian: { name: "Варвар", icon: "!", cost: 0, strength: 2, moves: 1, desc: "Нейтральная угроза" }
  };

  const IMPROVEMENTS = {
    farm: { name: "Ферма", icon: "♧", cost: 12, food: 2, terrain: ["plains", "hills", "tundra", "marsh"] },
    mine: { name: "Рудник", icon: "⛏", cost: 14, production: 2, terrain: ["hills", "mountain", "desert"] },
    lumber: { name: "Лесопилка", icon: "♣", cost: 14, production: 2, terrain: ["forest", "jungle"] },
    pasture: { name: "Пастбище", icon: "♘", cost: 13, gold: 1, food: 1, terrain: ["plains", "tundra"] }
  };

  function axialDistance(a, b) {
    return (Math.abs(a.q - b.q) + Math.abs(a.r - b.r) + Math.abs(a.q + a.r - b.q - b.r)) / 2;
  }
  function hexId(q, r) { return q + "," + r; }
  function neighbors(hex) {
    return [[1,0],[1,-1],[0,-1],[-1,0],[-1,1],[0,1]].map(function (d) {
      return { q: hex.q + d[0], r: hex.r + d[1] };
    });
  }
  function hash(seed, q, r) {
    let x = (seed ^ (q * 0x9E3779B9) ^ (r * 0x85EBCA6B)) >>> 0;
    x = Math.imul(x ^ (x >>> 16), 0x7feb352d) >>> 0;
    x = Math.imul(x ^ (x >>> 15), 0x846ca68b) >>> 0;
    return (x ^ (x >>> 16)) >>> 0;
  }
  function rand(seed, q, r, salt) { return hash(seed + (salt || 0), q, r) / 4294967296; }
  function pick(list, n) { return list[Math.floor(n * list.length) % list.length]; }
  function faction(game, id) { return game.factions.find(function (f) { return f.id === id; }); }
  function tileAt(game, q, r) { return game.tiles[hexId(q, r)]; }
  function cityAt(game, q, r) { return game.cities.find(function (c) { return c.q === q && c.r === r; }); }
  function unitAt(game, q, r, owner) {
    return game.units.find(function (u) { return u.q === q && u.r === r && (owner == null || u.owner === owner); });
  }
  function ownedCities(game, owner) { return game.cities.filter(function (c) { return c.owner === owner; }); }
  function ownedUnits(game, owner) { return game.units.filter(function (u) { return u.owner === owner; }); }
  function log(game, text, tone) {
    game.events.unshift({ turn: game.turn, text: text, tone: tone || "normal" });
    game.events = game.events.slice(0, 60);
  }

  function createGame(options) {
    options = options || {};
    const radius = Math.max(3, Math.min(6, Number(options.radius) || 5));
    const difficulty = Math.max(0, Math.min(2, Number(options.difficulty) || 1));
    const seed = Number(options.seed) || Math.floor(Math.random() * 0x7fffffff);
    const game = {
      version: 3, radius: radius, seed: seed, difficulty: difficulty, turn: 1,
      gold: [75, 55, 38][difficulty], food: 0, science: 0, culture: 0,
      tiles: {}, cities: [], units: [], factions: [], treaties: [], routes: [],
      researched: [], currentTech: "agriculture", selected: null, events: [],
      worldEvent: null, discoveredWonders: [],
      activePanel: "map", victory: null, gameOver: false, lastIncome: { gold: 0, food: 0, science: 0, culture: 0 }
    };
    game.factions = NATIONS.map(function (n) {
      return {
        id: n.id, name: n.name, epithet: n.epithet, sigil: n.sigil, color: n.color,
        style: n.style, aggression: n.aggression, trade: n.trade, scienceTrait: n.science,
        gold: n.id === "player" ? game.gold : 48 + Math.floor(rand(seed, n.id.length, 2, 8) * 55),
        food: 0, science: 0, culture: 0, relation: n.id === "player" ? 0 : 0,
        atWar: false, techLevel: 0, capitalId: null, mood: "Осторожное наблюдение",
        treaties: { trade: 0, peace: 0, alliance: 0 }, lastAction: "Пока нет дипломатических контактов"
      };
    });
    for (let q = -radius; q <= radius; q++) {
      for (let r = -radius; r <= radius; r++) {
        const h = { q: q, r: r };
        const distance = axialDistance({ q: 0, r: 0 }, h);
        if (distance > radius) continue;
        const roll = rand(seed, q, r, 13);
        let terrain;
        if (distance <= 2) {
          terrain = roll < .15 ? "forest" : roll < .27 ? "hills" : roll < .34 ? "jungle" : "plains";
        } else {
          terrain = roll < .13 ? "water" : roll < .25 ? "mountain" : roll < .41 ? "forest" :
            roll < .55 ? "hills" : roll < .68 ? "desert" : roll < .77 ? "tundra" : roll < .86 ? "jungle" : "plains";
        }
        const t = {
          q: q, r: r, terrain: terrain, discovered: distance <= 2, visible: distance <= 2,
          resource: null, wonder: null, improvement: null, owner: null, river: false, camp: false
        };
        if (rand(seed, q, r, 31) > .91 && terrain !== "water" && terrain !== "mountain") {
          t.resource = pick(["wheat", "iron", "horses", "gems"], rand(seed, q, r, 32));
        } else if (terrain === "water" && rand(seed, q, r, 33) > .79) t.resource = "fish";
        if (rand(seed, q, r, 45) > .986 && distance > 1) t.wonder = pick(["Колонны титанов", "Серебряный водопад", "Сад первых королей", "Небесный кратер"], rand(seed, q, r, 46));
        if (rand(seed, q, r, 57) > .89 && terrain !== "water") t.river = true;
        game.tiles[hexId(q, r)] = t;
      }
    }
    const rivalStarts = [
      { id: "westmark", q: radius - 1, r: 0, name: "Порт Вест" },
      { id: "sylvanor", q: -(radius - 1), r: radius - 1, name: "Элленвуд" },
      { id: "karajar", q: 0, r: -(radius - 1), name: "Кара-Кала" }
    ];
    rivalStarts.forEach(function (start, index) {
      const t = tileAt(game, start.q, start.r);
      if (t) t.terrain = index === 0 ? "plains" : "forest";
      for (const n of neighbors({ q: start.q, r: start.r })) {
        const near = tileAt(game, n.q, n.r);
        if (near && near.terrain === "water") near.terrain = "plains";
      }
    });
    const center = tileAt(game, 0, 0);
    if (center) center.terrain = "plains";
    const pCity = createCity(game, "player", 0, 0, "Аурелия", true);
    game.units.push(makeUnit(game, "settler", "player", 1, 0));
    game.units.push(makeUnit(game, "warrior", "player", 0, 1));
    rivalStarts.forEach(function (start) {
      const city = createCity(game, start.id, start.q, start.r, start.name, true);
      const f = faction(game, start.id);
      f.capitalId = city.id;
      game.units.push(makeUnit(game, "warrior", start.id, start.q + (start.q > 0 ? -1 : 1), start.r));
      game.units.push(makeUnit(game, "settler", start.id, start.q, start.r + 1));
    });
    faction(game, "player").capitalId = pCity.id;
    const campCandidates = Object.values(game.tiles).filter(function (tile) {
      return axialDistance({q:0,r:0}, tile) >= radius - 1 &&
        !TERRAIN[tile.terrain].impassable && !tile.owner && !cityAt(game,tile.q,tile.r) &&
        !unitAt(game,tile.q,tile.r);
    }).sort(function (a,b) {
      return rand(seed,a.q,a.r,71) - rand(seed,b.q,b.r,71);
    });
    campCandidates.slice(0, Math.min(2, Math.max(1, Math.floor(radius / 3)))).forEach(function (tile) {
      tile.camp = true;
      game.units.push(makeUnit(game, "barbarian", "barbarian", tile.q, tile.r));
    });
    game.selected = { type: "unit", id: 1 };
    updateVision(game);
    log(game, "Экспедиция Аурелии вышла к неизвестным землям.", "gold");
    log(game, "В мире пробуждаются три соперничающие державы.", "info");
    return game;
  }

  function makeUnit(game, type, owner, q, r) {
    const spec = UNITS[type];
    const id = Math.max(0, ...game.units.map(function (u) { return u.id; })) + 1;
    return { id: id, type: type, owner: owner, q: q, r: r, hp: type === "warrior" ? 3 : 2,
      moves: spec.moves, veteran: 0, fortified: false };
  }

  function createCity(game, owner, q, r, name, capital) {
    const id = Math.max(0, ...game.cities.map(function (c) { return c.id; })) + 1;
    const city = {
      id: id, owner: owner, q: q, r: r, name: name, capital: !!capital,
      population: 1, food: 0, production: 0, defense: capital ? 4 : 2,
      buildings: capital ? [] : [], queue: null, focus: "balanced"
    };
    game.cities.push(city);
    const tile = tileAt(game, q, r);
    if (tile) tile.owner = owner;
    claimTiles(game, city);
    return city;
  }

  function claimTiles(game, city) {
    for (const tile of Object.values(game.tiles)) {
      if (axialDistance(city, tile) <= 2 && (!tile.owner || tile.owner === city.owner)) {
        tile.owner = city.owner;
      }
    }
  }

  function updateVision(game) {
    Object.values(game.tiles).forEach(function (tile) { tile.visible = false; });
    const sources = ownedUnits(game, "player").map(function (u) { return u; }).concat(ownedCities(game, "player"));
    sources.forEach(function (source) {
      Object.values(game.tiles).forEach(function (tile) {
        if (axialDistance(source, tile) <= (source.population ? 2 : 2)) {
          tile.discovered = true;
          tile.visible = true;
          game.discoveredWonders = game.discoveredWonders || [];
          const wonderKey = hexId(tile.q, tile.r);
          if (tile.wonder && game.discoveredWonders.indexOf(wonderKey) < 0) {
            game.discoveredWonders.push(wonderKey);
            game.gold += 5;
            game.culture += 8;
            const player = faction(game, "player");
            if (player) { player.gold = game.gold; player.culture = game.culture; }
            log(game, "Обнаружено чудо природы: " + tile.wonder + ". +5 золота и +8 культуры.", "gold");
          }
        }
      });
    });
  }

  function resourceName(id) {
    return ({ wheat: "Зерно", iron: "Железо", horses: "Кони", gems: "Самоцветы", fish: "Рыба" })[id] || id;
  }

  function currentSeason(game) {
    const seasons = [
      { id: "spring", name: "Весна", stat: "food", bonus: 1, description: "Посевная пора: +1 еды с каждого города." },
      { id: "summer", name: "Лето", stat: "production", bonus: 1, description: "Длинные дни: +1 производства с каждого города." },
      { id: "autumn", name: "Осень", stat: "gold", bonus: 1, description: "Время ярмарок: +1 золота с каждого города." },
      { id: "winter", name: "Зима", stat: "science", bonus: 1, description: "Долгие ночи: +1 науки с каждого города." }
    ];
    return seasons[(Math.max(1, game.turn) - 1) % seasons.length];
  }

  function currentEra(game) {
    const researched = (game.researched || []).length;
    if (researched >= 12) return "Возрождение";
    if (researched >= 8) return "Средневековье";
    if (researched >= 5) return "Классика";
    return "Древность";
  }

  const WORLD_EVENTS = [
    { id: "harvest", title: "Благодатный урожай", text: "Тёплый сезон принёс богатый урожай. +12 еды.", resource: "food", amount: 12 },
    { id: "caravan", title: "Купеческий караван", text: "Купцы из дальних земель пополнили казну. +14 золота.", resource: "gold", amount: 14 },
    { id: "stargazers", title: "Небесные наблюдатели", text: "Астрономы составили новые карты звёзд. +12 науки.", resource: "science", amount: 12 },
    { id: "festival", title: "Праздник фонарей", text: "Города объединились в большой праздник. +14 культуры.", resource: "culture", amount: 14 },
    { id: "craftsmen", title: "Съезд мастеров", text: "Ремесленники передали знания строителям. +10 золота и +6 науки.", resource: "goldScience", amount: 10 }
  ];

  function resolveWorldEvent(game) {
    if (game.turn < 4 || game.turn % 4 !== 0) return null;
    const event = WORLD_EVENTS[Math.floor(rand(game.seed, game.turn, 83) * WORLD_EVENTS.length)];
    if (event.resource === "goldScience") {
      game.gold += event.amount;
      game.science += 6;
    } else {
      game[event.resource] += event.amount;
    }
    const player = faction(game, "player");
    if (player) {
      player.gold = game.gold;
      player.food = game.food;
      player.science = game.science;
      player.culture = game.culture;
    }
    game.worldEvent = { id: event.id, title: event.title, text: event.text, turn: game.turn };
    log(game, event.title + ". " + event.text, "gold");
    return game.worldEvent;
  }

  function tileYield(game, tile, owner) {
    const terrain = TERRAIN[tile.terrain];
    let food = terrain.food, production = terrain.production, gold = 0, science = 0, culture = 0;
    if (tile.resource) {
      if (tile.resource === "wheat" || tile.resource === "fish") food += 2;
      if (tile.resource === "iron" || tile.resource === "horses") production += 1;
      if (tile.resource === "gems") gold += 2;
    }
    if (tile.improvement && IMPROVEMENTS[tile.improvement]) {
      const improvement = IMPROVEMENTS[tile.improvement];
      food += improvement.food || 0;
      production += improvement.production || 0;
      gold += improvement.gold || 0;
    }
    if (tile.wonder) { food += 1; gold += 2; science += 2; culture += 2; }
    if (tile.river) { food += 1; gold += 1; }
    return { food: food, production: production, gold: gold, science: science, culture: culture };
  }

  function cityYield(game, city) {
    let totals = { food: 2, production: 1, gold: 3, science: 2, culture: 1 };
    const f = faction(game, city.owner);
    if (f && f.techLevel >= 1 && city.owner === "player" && game.researched.includes("agriculture")) totals.food += 1;
    if (city.owner === "player" && game.researched.includes("writing")) totals.science += 1;
    if (city.owner === "player" && game.researched.includes("currency")) totals.gold += 2;
    if (city.owner === "player" && game.researched.includes("education")) totals.science += 2;
    if (city.owner === "player" && game.researched.includes("banking")) totals.gold += 3;
    if (city.owner === "player" && game.researched.includes("printing")) totals.culture += 3;
    const season = currentSeason(game);
    if (season.stat === "food") totals.food += season.bonus;
    if (season.stat === "production") totals.production += season.bonus;
    if (season.stat === "gold") totals.gold += season.bonus;
    if (season.stat === "science") totals.science += season.bonus;
    city.buildings.forEach(function (id) {
      const b = BUILDINGS.find(function (x) { return x.id === id; });
      if (!b) return;
      totals.food += b.food || 0;
      totals.gold += b.gold || 0;
      totals.science += b.science || 0;
      totals.culture += b.culture || 0;
      totals.production += b.productionBonus || 0;
    });
    const owned = Object.values(game.tiles).filter(function (t) { return t.owner === city.owner && axialDistance(city, t) <= 2; });
    owned.forEach(function (t) {
      if (t.wonder) {
        totals.food += 1; totals.gold += 2; totals.science += 2; totals.culture += 2;
      }
      if (t.resource === "gems") totals.gold += 1;
      if (t.resource === "wheat" || t.resource === "fish") totals.food += 1;
      if (t.resource === "iron" || t.resource === "horses") totals.production += 1;
      if (t.river) { totals.food += 1; totals.gold += 1; }
      if (t.improvement && IMPROVEMENTS[t.improvement]) {
        const improvement = IMPROVEMENTS[t.improvement];
        totals.food += improvement.food || 0;
        totals.production += improvement.production || 0;
        totals.gold += improvement.gold || 0;
      }
    });
    return totals;
  }

  function currentFactionTurn(game, owner) {
    const cities = ownedCities(game, owner);
    const units = ownedUnits(game, owner);
    const f = faction(game, owner);
    if (!f) return;
    let income = { gold: 0, food: 0, science: 0, culture: 0 };
    cities.forEach(function (city) {
      const y = cityYield(game, city);
      income.gold += y.gold; income.food += y.food; income.science += y.science; income.culture += y.culture;
      f.gold += y.gold; f.food += y.food; f.science += y.science; f.culture += y.culture;
      city.food += y.food;
      city.production += y.production;
      if (city.focus === "food") city.food += 2;
      if (city.focus === "production") city.production += 2;
      if (city.focus === "gold") { f.gold += 2; if (owner === "player") game.gold += 2; }
      if (city.focus === "science") { f.science += 2; if (owner === "player") game.science += 2; }
      if (city.focus === "culture") { f.culture += 2; if (owner === "player") game.culture += 2; }
      if (city.food >= city.population * 12 && city.population < 8) {
        city.food -= city.population * 12;
        city.population += 1;
        if (owner === "player") log(game, "Население города " + city.name + " выросло до " + city.population + ".", "green");
      }
      if (city.queue) {
        const building = BUILDINGS.find(function (b) { return b.id === city.queue; });
        if (building && city.production >= building.cost) {
          city.production -= building.cost;
          city.buildings.push(building.id);
          city.queue = null;
          if (owner === "player") log(game, city.name + " завершил строительство: " + building.name + ".", "gold");
        }
      }
    });
    if (owner === "player") {
      game.gold = f.gold; game.food = f.food; game.science = f.science; game.culture = f.culture;
      game.lastIncome = income;
    }
    f.techLevel = game.researched.length;
    return income;
  }

  function canFoundCity(game, unit) {
    if (!unit || unit.type !== "settler" || unit.owner !== "player") return false;
    const tile = tileAt(game, unit.q, unit.r);
    if (!tile || tile.terrain === "water" || tile.terrain === "mountain" || cityAt(game, unit.q, unit.r)) return false;
    return !game.cities.some(function (c) { return c.owner === unit.owner && axialDistance(c, unit) < 3; });
  }

  function foundCity(game, unitId) {
    const unit = game.units.find(function (u) { return u.id === unitId; });
    if (!canFoundCity(game, unit)) return { ok: false, message: "Город нельзя основать на этой клетке." };
    const name = ["Новоград", "Златоград", "Северин", "Рассвет", "Белогорск", "Аурелия"][ownedCities(game, "player").length % 6];
    const city = createCity(game, "player", unit.q, unit.r, name, false);
    game.units = game.units.filter(function (u) { return u.id !== unit.id; });
    updateVision(game);
    log(game, "Основан новый город: " + city.name + ".", "gold");
    checkVictory(game);
    return { ok: true, message: city.name + " основан." };
  }

  function canMove(game, unit, q, r) {
    if (!unit || unit.owner !== "player" || unit.moves <= 0 || axialDistance(unit, { q: q, r: r }) !== 1) return false;
    const tile = tileAt(game, q, r);
    if (!tile || TERRAIN[tile.terrain].impassable) return false;
    const friendly = unitAt(game, q, r, "player");
    if (friendly || (cityAt(game, q, r) && cityAt(game, q, r).owner === "player")) return false;
    const enemy = unitAt(game, q, r);
    if (enemy && enemy.owner !== "player") {
      if (enemy.owner === "barbarian") return unit.type !== "settler";
      if (!faction(game, enemy.owner) || !faction(game, enemy.owner).atWar) return false;
    }
    return true;
  }

  function ownerName(game, owner) {
    const n = faction(game, owner);
    return n ? n.name : (owner === "barbarian" ? "Варвары" : String(owner));
  }

  function combat(game, attacker, defender) {
    const terrain = TERRAIN[tileAt(game, defender.q, defender.r).terrain];
    const attackStrength = UNITS[attacker.type].strength + Math.floor(attacker.veteran / 2) + (attacker.fortified ? 1 : 0);
    const defenseStrength = UNITS[defender.type].strength + terrain.defense + Math.floor(defender.veteran / 2);
    const damage = attackStrength >= defenseStrength ? 2 : 1;
    defender.hp -= damage;
    attacker.moves = 0;
    attacker.veteran += 1;
    if (defender.hp <= 0) {
      game.units = game.units.filter(function (u) { return u.id !== defender.id; });
      if (defender.owner === "barbarian") {
        const clearedTile = tileAt(game, defender.q, defender.r);
        if (clearedTile) clearedTile.camp = false;
      }
      attacker.q = defender.q; attacker.r = defender.r;
      log(game, ownerName(game, attacker.owner) + " победил отряд " + ownerName(game, defender.owner) + ".", "combat");
      return { won: true };
    }
    log(game, "В бою отряд " + faction(game, defender.owner).name + " получил урон.", "combat");
    return { won: false };
  }

  function moveUnit(game, unitId, q, r) {
    const unit = game.units.find(function (u) { return u.id === unitId; });
    if (!canMove(game, unit, q, r)) return { ok: false, message: "Эта клетка недоступна для перемещения." };
    const enemy = unitAt(game, q, r);
    if (enemy && enemy.owner !== unit.owner) {
      if (enemy.owner !== "barbarian" && (!faction(game, enemy.owner) || !faction(game, enemy.owner).atWar))
        return { ok: false, message: "Сначала объяви войну этой державе." };
      combat(game, unit, enemy);
    } else {
      unit.q = q; unit.r = r; unit.moves -= 1; unit.fortified = false;
    }
    updateVision(game);
    checkVictory(game);
    return { ok: true, message: "Отряд перемещён." };
  }

  function siegeCity(game, unitId, cityId) {
    const unit = game.units.find(function (u) { return u.id === unitId && u.owner === "player"; });
    const city = game.cities.find(function (c) { return c.id === cityId; });
    if (!unit || !city || !faction(game, city.owner).atWar || axialDistance(unit, city) !== 1 || unit.moves <= 0) {
      return { ok: false, message: "Для осады нужен готовый отряд рядом с вражеским городом." };
    }
    city.defense -= 1;
    unit.moves = 0;
    log(game, "Осада " + city.name + ": оборона " + Math.max(0, city.defense) + ".", "combat");
    if (city.defense <= 0) {
      const old = city.owner;
      const oldFaction = faction(game, old);
      oldFaction.relation = Math.max(-100, oldFaction.relation - 35);
      city.owner = "player";
      city.defense = 2;
      const tile = tileAt(game, city.q, city.r);
      if (tile) tile.owner = "player";
      claimTiles(game, city);
      log(game, "Город " + city.name + " захвачен Аурелией!", "gold");
      checkVictory(game);
    }
    return { ok: true, message: "Осадные работы завершены." };
  }

  function recruitUnit(game, cityId, type) {
    const city = game.cities.find(function (c) { return c.id === cityId && c.owner === "player"; });
    const spec = UNITS[type];
    if (!city || !spec || type === "barbarian") return { ok: false, message: "Невозможно нанять этот отряд." };
    const techNeeded = type === "spearman" ? "bronze" : null;
    if (techNeeded && !game.researched.includes(techNeeded)) return { ok: false, message: "Сначала изучи бронзовую обработку." };
    if (game.gold < spec.cost) return { ok: false, message: "Недостаточно золота." };
    const spawn = neighbors(city).find(function (h) {
      const tile = tileAt(game, h.q, h.r);
      return tile && !TERRAIN[tile.terrain].impassable && !unitAt(game, h.q, h.r) && !cityAt(game, h.q, h.r);
    });
    if (!spawn) return { ok: false, message: "Нет свободной клетки рядом с городом." };
    game.gold -= spec.cost;
    faction(game, "player").gold = game.gold;
    const unit = makeUnit(game, type, "player", spawn.q, spawn.r);
    if (city.buildings.includes("barracks")) unit.veteran = 1;
    game.units.push(unit);
    log(game, "В " + city.name + " нанят отряд: " + spec.name + ".", "gold");
    updateVision(game);
    return { ok: true, message: spec.name + " готов." };
  }

  function buildImprovement(game, q, r, improvementId) {
    const tile = tileAt(game, q, r);
    const spec = IMPROVEMENTS[improvementId];
    if (!tile || !spec || tile.improvement || tile.owner !== "player" || spec.terrain.indexOf(tile.terrain) < 0) {
      return { ok: false, message: "Такое улучшение нельзя построить на этой клетке." };
    }
    if (game.gold < spec.cost || game.cities.every(function (c) { return c.owner !== "player" || axialDistance(c, tile) > 2; })) {
      return { ok: false, message: "Не хватает золота или клетка далеко от города." };
    }
    game.gold -= spec.cost; faction(game, "player").gold = game.gold;
    tile.improvement = improvementId;
    log(game, "Построено улучшение: " + spec.name + ".", "gold");
    return { ok: true, message: spec.name + " построено." };
  }

  function queueBuilding(game, cityId, buildingId) {
    const city = game.cities.find(function (c) { return c.id === cityId && c.owner === "player"; });
    const spec = BUILDINGS.find(function (b) { return b.id === buildingId; });
    if (!city || !spec || city.buildings.includes(buildingId) || city.queue) return { ok: false, message: "Город занят или строение уже есть." };
    if (spec.tech && !game.researched.includes(spec.tech)) return { ok: false, message: "Нужна технология: " + (TECHS.find(function (t) { return t.id === spec.tech; }) || {}).name };
    if (spec.coastal && !neighbors(city).some(function (n) { return tileAt(game, n.q, n.r) && tileAt(game, n.q, n.r).terrain === "water"; })) {
      return { ok: false, message: "Гавань можно строить только у моря." };
    }
    city.queue = buildingId;
    log(game, city.name + " начал строительство: " + spec.name + ".", "info");
    return { ok: true, message: "Строительство началось." };
  }

  function chooseResearch(game, techId) {
    const tech = TECHS.find(function (t) { return t.id === techId; });
    if (!tech || game.researched.includes(techId)) return { ok: false, message: "Технология недоступна." };
    if (!tech.prereq.every(function (id) { return game.researched.includes(id); })) return { ok: false, message: "Сначала изучи предыдущие технологии." };
    game.currentTech = techId;
    log(game, "Начато исследование: " + tech.name + ".", "info");
    return { ok: true, message: "Исследование выбрано." };
  }

  function diplomacy(game, rivalId, action) {
    const rival = faction(game, rivalId);
    if (!rival || rivalId === "player") return { ok: false, message: "Дипломат недоступен." };
    const rel = rival.relation;
    if (action === "gift") {
      if (game.gold < 20) return { ok: false, message: "Нужно 20 золота для дара." };
      game.gold -= 20; faction(game, "player").gold = game.gold;
      rival.relation = Math.min(100, rel + 22); rival.lastAction = "Принят дипломатический дар";
      log(game, "Аурелия отправила дар державе " + rival.name + ".", "gold");
    } else if (action === "trade") {
      if (game.gold < 15 || rival.atWar || rival.treaties.trade > 0) return { ok: false, message: "Торговля невозможна сейчас." };
      const chance = 35 + rival.trade * .35 + rel * .25;
      if (rand(game.seed, game.turn, rivalId.length, 91) * 100 > chance) return { ok: false, message: rival.name + " отказался от торгового договора." };
      game.gold -= 15; faction(game, "player").gold = game.gold;
      rival.treaties.trade = 10; rival.relation = Math.min(100, rel + 8); rival.lastAction = "Заключено торговое соглашение";
      game.routes.push({ from: 1, to: rival.capitalId, rival: rivalId, turns: 10 });
      log(game, "Заключён торговый договор с державой " + rival.name + ".", "gold");
    } else if (action === "peace") {
      if (!rival.atWar) return { ok: false, message: "Сейчас нет войны." };
      rival.atWar = false; rival.treaties.peace = 8; rival.relation = Math.max(-30, rel + 24);
      rival.lastAction = "Подписан мир";
      log(game, "Подписан мир с державой " + rival.name + ".", "gold");
    } else if (action === "nonaggression") {
      if (game.gold < 10 || rival.atWar || rival.treaties.peace > 0) return { ok: false, message: "Пакт сейчас невозможен." };
      game.gold -= 10; faction(game, "player").gold = game.gold;
      rival.treaties.peace = 10; rival.relation = Math.min(100, rel + 12); rival.lastAction = "Пакт о ненападении";
      log(game, "Подписан пакт о ненападении с " + rival.name + ".", "info");
    } else if (action === "alliance") {
      if (rel < 55 || rival.atWar || rival.treaties.trade <= 0 || rival.treaties.peace <= 0) return { ok: false, message: "Нужны дружба, торговля и пакт о ненападении." };
      rival.treaties.alliance = 15; rival.relation = Math.min(100, rel + 10); rival.lastAction = "Заключён союз";
      log(game, "Аурелия заключила союз с " + rival.name + ".", "gold");
    } else if (action === "war") {
      if (rival.treaties.alliance > 0) return { ok: false, message: "Нельзя объявить войну союзнику." };
      rival.atWar = true; rival.treaties.trade = 0; rival.treaties.peace = 0; rival.relation = -100;
      rival.lastAction = "Аурелия объявила войну";
      game.routes = game.routes.filter(function (route) { return route.rival !== rivalId; });
      log(game, "Аурелия объявила войну державе " + rival.name + ".", "combat");
    } else return { ok: false, message: "Неизвестное дипломатическое действие." };
    return { ok: true, message: rival.lastAction };
  }

  function availableTechs(game) {
    return TECHS.filter(function (tech) {
      return !game.researched.includes(tech.id) && tech.prereq.every(function (id) { return game.researched.includes(id); });
    });
  }

  function aiPathStep(game, unit, target) {
    const options = neighbors(unit).filter(function (h) {
      const tile = tileAt(game, h.q, h.r);
      return tile && !TERRAIN[tile.terrain].impassable && !unitAt(game, h.q, h.r, unit.owner) &&
        (!cityAt(game, h.q, h.r) || cityAt(game, h.q, h.r).owner === unit.owner);
    });
    options.sort(function (a, b) {
      return axialDistance(a, target) - axialDistance(b, target) + (rand(game.seed, a.q, a.r, game.turn) - rand(game.seed, b.q, b.r, game.turn)) * .2;
    });
    return options[0] || null;
  }

  function aiTurn(game, owner) {
    const f = faction(game, owner);
    if (!f || ownedCities(game, owner).length === 0) return;
    const cities = ownedCities(game, owner);
    cities.forEach(function (city) {
      const y = cityYield(game, city);
      f.gold += y.gold; f.food += y.food; f.science += y.science; f.culture += y.culture;
      city.food += y.food;
      city.production += y.production;
      if (city.food >= city.population * 12 && city.population < 8) {
        city.food -= city.population * 12; city.population += 1;
      }
    });
    f.techLevel = Math.min(TECHS.length, Math.floor(f.science / 45));
    if (f.aggression > 70 && f.treaties.peace <= 0 && f.treaties.alliance <= 0 && !f.atWar) {
      const borderDistance = Math.min.apply(null,
        ownedCities(game, "player").map(function (city) {
          return Math.min.apply(null, cities.map(function (rivalCity) { return axialDistance(city, rivalCity); }));
        }).concat([99]));
      if (borderDistance <= 3) {
        f.relation = Math.max(-100, f.relation - 4);
        f.mood = "Раздражение у пограничных поселений";
        if (f.relation <= -35) {
          f.atWar = true;
          f.lastAction = "Объявлена война Аурелии";
          log(game, f.name + " объявил войну Аурелии из-за пограничного конфликта!", "combat");
        }
      }
    }
    let settlers = ownedUnits(game, owner).filter(function (u) { return u.type === "settler"; });
    const desiredCities = owner === "karajar" ? 4 : 3;
    if (settlers.length === 0 && cities.length < desiredCities && f.gold >= UNITS.settler.cost + 8) {
      const city = cities[0];
      const spawn = neighbors(city).find(function (h) {
        const t = tileAt(game, h.q, h.r);
        return t && !TERRAIN[t.terrain].impassable && !unitAt(game, h.q, h.r) && !cityAt(game, h.q, h.r);
      });
      if (spawn) {
        f.gold -= UNITS.settler.cost;
        game.units.push(makeUnit(game, "settler", owner, spawn.q, spawn.r));
        settlers = ownedUnits(game, owner).filter(function (u) { return u.type === "settler"; });
      }
    }
    settlers.forEach(function (settler) {
      const candidates = Object.values(game.tiles).filter(function (tile) {
        return !TERRAIN[tile.terrain].impassable && !cityAt(game, tile.q, tile.r) &&
          !game.cities.some(function (c) { return c.owner === owner && axialDistance(c, tile) < 3; });
      }).sort(function (a, b) {
        const score = function (t) {
          return (TERRAIN[t.terrain].food * 2 + TERRAIN[t.terrain].production +
            (t.resource ? 2 : 0) + (t.river ? 2 : 0) + (t.wonder ? 5 : 0) -
            Math.min(8, axialDistance(settler, t)) * 1.1 - (t.owner && t.owner !== owner ? 3 : 0));
        };
        return score(b) - score(a);
      });
      const target = candidates[0];
      if (!target) return;
      if (axialDistance(settler, target) === 0) {
        const city = createCity(game, owner, target.q, target.r, owner === "westmark" ? "Новый Вест" : owner === "sylvanor" ? "Лесной Предел" : "Степной Дозор", false);
        game.units = game.units.filter(function (u) { return u.id !== settler.id; });
        f.lastAction = "Основан новый город " + city.name;
      } else {
        const step = aiPathStep(game, settler, target);
        if (step) { settler.q = step.q; settler.r = step.r; settler.moves = 0; }
      }
    });
    const desiredWarriors = Math.max(2, cities.length * (owner === "karajar" ? 2 : 1));
    if (ownedUnits(game, owner).filter(function (u) { return u.type !== "settler"; }).length < desiredWarriors && f.gold >= 25) {
      const city = cities[0];
      const spawn = neighbors(city).find(function (h) {
        const t = tileAt(game, h.q, h.r);
        return t && !TERRAIN[t.terrain].impassable && !unitAt(game, h.q, h.r) && !cityAt(game, h.q, h.r);
      });
      if (spawn) {
        f.gold -= 25;
        game.units.push(makeUnit(game, "warrior", owner, spawn.q, spawn.r));
      }
    }
    ownedUnits(game, owner).filter(function (u) { return u.type !== "settler"; }).forEach(function (unit) {
      unit.moves = 1;
      const playerUnits = ownedUnits(game, "player");
      const playerCities = ownedCities(game, "player");
      const targets = f.atWar ? playerUnits.concat(playerCities) : [];
      if (targets.length) {
        const adjacent = neighbors(unit).map(function (h) { return unitAt(game, h.q, h.r, "player"); }).find(Boolean);
        if (adjacent) {
          combat(game, unit, adjacent);
        } else {
          const target = targets.sort(function (a, b) { return axialDistance(unit, a) - axialDistance(unit, b); })[0];
          const targetCity = playerCities.find(function (city) { return axialDistance(unit, city) === 1; });
          if (targetCity) {
            targetCity.defense -= 1;
            unit.moves = 0;
            log(game, f.name + " осаждает город " + targetCity.name + ".", "combat");
            if (targetCity.defense <= 0) {
              targetCity.owner = owner;
              targetCity.defense = 2;
              const t = tileAt(game, targetCity.q, targetCity.r);
              if (t) t.owner = owner;
              log(game, f.name + " захватил город " + targetCity.name + ".", "combat");
            }
          } else {
            const step = aiPathStep(game, unit, target);
            if (step) { unit.q = step.q; unit.r = step.r; unit.moves = 0; }
          }
        }
      } else {
        const patrolTarget = playerCities[0] || playerUnits[0];
        if (f.aggression > 70 && patrolTarget && !f.atWar) {
          const distance = axialDistance(unit, patrolTarget);
          if (distance < 4 && f.relation < -35 && f.treaties.peace <= 0 && f.treaties.alliance <= 0) {
            f.atWar = true; f.lastAction = "Объявлена война Аурелии";
            log(game, f.name + " объявил войну Аурелии!", "combat");
          }
        }
      }
    });
  }

  function endTurn(game) {
    if (game.gameOver) return { ok: false, message: "Партия завершена." };
    game.turn += 1;
    currentFactionTurn(game, "player");
    resolveWorldEvent(game);
    const tech = TECHS.find(function (t) { return t.id === game.currentTech; });
    if (tech && game.science >= tech.cost) {
      game.science -= tech.cost;
      faction(game, "player").science = game.science;
      game.researched.push(tech.id);
      log(game, "Изучена технология: " + tech.name + ".", "gold");
      if (tech.effect === "food") log(game, "Земледелие повысило урожайность городов.", "info");
      const next = availableTechs(game)[0];
      game.currentTech = next ? next.id : null;
    }
    game.factions.filter(function (f) { return f.id !== "player"; }).forEach(function (f) {
      aiTurn(game, f.id);
      Object.keys(f.treaties).forEach(function (key) {
        if (f.treaties[key] > 0) f.treaties[key] -= 1;
      });
      if (f.treaties.trade > 0) {
        game.gold += 2; game.science += 1;
        faction(game, "player").gold = game.gold;
        faction(game, "player").science = game.science;
      }
      if (f.treaties.alliance > 0) f.relation = Math.min(100, f.relation + 1);
    });
    game.routes = game.routes.filter(function (route) {
      const partner = faction(game, route.rival);
      return partner && partner.treaties.trade > 0;
    });
    game.units.forEach(function (u) { if (u.owner === "player") { u.moves = UNITS[u.type].moves; u.fortified = false; } });
    barbariansTurn(game);
    updateVision(game);
    checkVictory(game);
    log(game, "Начался ход " + game.turn + ".", "info");
    return { ok: true, message: "Новый ход начался." };
  }

  function barbariansTurn(game) {
    if (game.turn % 3 !== 0) return;
    const barbarians = game.units.filter(function (u) { return u.owner === "barbarian"; });
    barbarians.forEach(function (unit) {
      const targets = ownedCities(game, "player").concat(ownedUnits(game, "player"));
      if (!targets.length) return;
      unit.moves = 1;
      const adjacent = neighbors(unit).map(function (h) { return unitAt(game, h.q, h.r, "player"); }).find(Boolean);
      if (adjacent) {
        combat(game, unit, adjacent);
        return;
      }
      const target = targets.sort(function (a, b) { return axialDistance(unit, a) - axialDistance(unit, b); })[0];
      const city = ownedCities(game, "player").find(function (c) { return axialDistance(unit, c) === 1; });
      if (city) {
        city.defense = Math.max(0, city.defense - 1);
        log(game, "Варвары осаждают город " + city.name + ".", "combat");
        return;
      }
      const step = aiPathStep(game, unit, target);
      if (step) { unit.q = step.q; unit.r = step.r; unit.moves = 0; }
    });
  }

  function checkVictory(game) {
    if (game.gameOver) return;
    const playerCities = ownedCities(game, "player");
    const enemyCapitals = game.factions.filter(function (f) { return f.id !== "player"; })
      .map(function (f) { return game.cities.find(function (c) { return c.id === f.capitalId; }); })
      .filter(Boolean);
    const captured = enemyCapitals.filter(function (c) { return c.owner === "player"; }).length;
    if (captured >= 2) {
      game.victory = "domination";
    } else if (game.researched.includes("astronomy") && playerCities.length >= 4) {
      game.victory = "science";
    } else if (game.culture >= 220 && playerCities.length >= 3) {
      game.victory = "culture";
    }
    if (game.victory) {
      game.gameOver = true;
      log(game, "Победа достигнута: " + ({ domination: "Доминирование", science: "Научное превосходство", culture: "Культурное наследие" })[game.victory] + "!", "gold");
    }
  }

  function getCurrentTech(game) { return TECHS.find(function (t) { return t.id === game.currentTech; }) || null; }
  function getCity(game, id) { return game.cities.find(function (c) { return c.id === id; }) || null; }
  function setFocus(game, cityId, focus) {
    const city = getCity(game, cityId);
    if (!city || city.owner !== "player" || ["balanced","food","production","gold","science","culture"].indexOf(focus) < 0) return false;
    city.focus = focus;
    return true;
  }
  function snapshot(game) { return JSON.parse(JSON.stringify(game)); }
  function restore(raw) {
    const parsed = typeof raw === "string" ? JSON.parse(raw) : raw;
    if (!parsed || parsed.version !== 3 || !parsed.tiles || !parsed.factions) throw new Error("Сохранение несовместимо.");
    parsed.discoveredWonders = Array.isArray(parsed.discoveredWonders) ? parsed.discoveredWonders : [];
    parsed.worldEvent = parsed.worldEvent || null;
    return parsed;
  }

  const api = {
    TERRAIN: TERRAIN, NATIONS: NATIONS, TECHS: TECHS, BUILDINGS: BUILDINGS, UNITS: UNITS,
    IMPROVEMENTS: IMPROVEMENTS,
    axialDistance: axialDistance, hexId: hexId, neighbors: neighbors,
    createGame: createGame, tileAt: tileAt, cityAt: cityAt, unitAt: unitAt,
    faction: faction, ownedCities: ownedCities, ownedUnits: ownedUnits,
    tileYield: tileYield, cityYield: cityYield, canFoundCity: canFoundCity,
    foundCity: foundCity, canMove: canMove, moveUnit: moveUnit, combat: combat, siegeCity: siegeCity,
    recruitUnit: recruitUnit, buildImprovement: buildImprovement, queueBuilding: queueBuilding,
    chooseResearch: chooseResearch, diplomacy: diplomacy, availableTechs: availableTechs,
    getCurrentTech: getCurrentTech, currentSeason: currentSeason, currentEra: currentEra,
    resolveWorldEvent: resolveWorldEvent, updateVision: updateVision, endTurn: endTurn, checkVictory: checkVictory,
    resourceName: resourceName, getCity: getCity, setFocus: setFocus,
    snapshot: snapshot, restore: restore, log: log
  };
  if (typeof module !== "undefined" && module.exports) module.exports = api;
  root.EmpireCore = api;
})(typeof globalThis !== "undefined" ? globalThis : this);
