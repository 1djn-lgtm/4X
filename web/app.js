(function () {
  "use strict";
  const C = window.EmpireCore;
  if (!C) return;
  const root = document.getElementById("app");
  const I18n = window.EmpireI18n;
  const SAVE_KEY = "empire-rise-web-campaign-v3";
  let language = I18n ? I18n.getLanguage() : "ru";
  let game = null;
  let panel = "map";
  let selected = null;
  let moveMode = false;
  let toastTimer = 0;
  let toastMessage = "";
  let showSettings = false;
  let victoryDismissed = false;

  function esc(value) {
    return String(value == null ? "" : value).replace(/[&<>"']/g, function (ch) {
      return ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[ch];
    });
  }
  function fmt(value) { return I18n ? I18n.formatNumber(value, language) : Math.floor(Number(value) || 0).toLocaleString("ru-RU"); }
  function languagePicker() {
    const current = I18n ? language : "ru";
    return '<div class="language-row"><label for="language-select">Язык</label><select id="language-select" data-language aria-label="Язык">' +
      '<option value="ru" ' + (current === "ru" ? "selected" : "") + '>Русский</option>' +
      '<option value="en" ' + (current === "en" ? "selected" : "") + '>English</option>' +
      '<option value="zh-CN" ' + (current === "zh-CN" ? "selected" : "") + '>中文</option>' +
      '</select></div>';
  }
  function f(id) { return C.faction(game, id); }
  function selectedUnit() {
    return selected && selected.type === "unit" ? game.units.find(function (u) { return u.id === selected.id; }) : null;
  }
  function selectedCity() {
    return selected && selected.type === "city" ? C.getCity(game, selected.id) : null;
  }
  function selectedTile() {
    return selected && selected.type === "tile" ? C.tileAt(game, selected.q, selected.r) : null;
  }
  function message(text) {
    toastMessage = text;
    const node = document.querySelector(".toast");
    if (node) {
      node.textContent = I18n ? I18n.translateText(text, language) : text;
      node.classList.add("show");
      clearTimeout(toastTimer);
      toastTimer = setTimeout(function () { node.classList.remove("show"); }, 2400);
    }
  }
  function save() {
    if (!game) return;
    try { localStorage.setItem(SAVE_KEY, JSON.stringify(C.snapshot(game))); }
    catch (error) { message("Не удалось сохранить партию: " + error.message); }
  }
  function load() {
    try {
      const raw = localStorage.getItem(SAVE_KEY);
      return raw ? C.restore(raw) : null;
    } catch (error) { return null; }
  }
  function newGame(radius, difficulty) {
    game = C.createGame({ radius: radius, difficulty: difficulty });
    victoryDismissed = false;
    selected = { type: "unit", id: 1 };
    panel = "map";
    moveMode = false;
    save();
    render();
  }
  function selectTile(q, r) {
    const unit = C.unitAt(game, q, r, "player");
    const city = C.cityAt(game, q, r);
    if (moveMode) {
      const result = C.moveUnit(game, selected && selected.id, q, r);
      moveMode = false;
      if (!result.ok) message(result.message);
      else {
        const moved = game.units.find(function (u) { return selected && u.id === selected.id; });
        if (moved) selected = { type: "unit", id: moved.id };
        save();
        message(result.message);
      }
    } else if (unit) selected = { type: "unit", id: unit.id };
    else if (city && city.owner === "player") selected = { type: "city", id: city.id };
    else selected = { type: "tile", q: q, r: r };
    panel = "map";
    render();
  }
  function actionResult(result) {
    if (result && result.message) message(result.message);
    if (result && result.ok) save();
    render();
  }

  function resourcePill(icon, label, value, tone) {
    return '<div class="resource-pill"><span class="resource-icon ' + (tone || "") + '">' + icon +
      '</span><div><span class="resource-label">' + label + '</span><strong class="resource-value">' + fmt(value) + '</strong></div></div>';
  }

  function navButton(id, icon, label) {
    return '<button class="rail-button ' + (panel === id ? "active" : "") + '" data-tab="' + id + '" aria-label="' + label + '">' +
      icon + '<small>' + label + '</small></button>';
  }
  function mobileNavButton(id, icon, label) {
    return '<button class="' + (panel === id ? "active" : "") + '" data-tab="' + id + '">' + icon +
      '<span>' + label + '</span></button>';
  }

  function renderHeader() {
    const tech = C.getCurrentTech(game);
    const techLabel = tech ? tech.name : "все технологии";
    return '<header class="topbar"><div class="brand"><div class="brand-icon">✦</div><div class="brand-name">EMPIRE<span>RISE · АУРЕЛИЯ</span></div></div>' +
      '<div class="top-resources">' +
      resourcePill("◈", "Золото", game.gold, "gold") +
      resourcePill("◆", "Еда", game.food) +
      resourcePill("✦", "Наука", game.science) +
      resourcePill("❧", "Культура", game.culture) +
      '</div><div class="turn-area"><div class="turn-badge">ХОД ' + game.turn + ' · ' + esc(C.currentSeason(game).name) + '</div>' +
      '<button class="icon-button" data-action="pause" aria-label="Пауза">Ⅱ</button></div></header>';
  }

  function hexPoint(tile, size, cx, cy) {
    return [cx + size * 1.5 * tile.q, cy + size * Math.sqrt(3) * (tile.r + tile.q / 2)];
  }
  function hexPolygon(cx, cy, r) {
    const pts = [];
    for (let i = 0; i < 6; i++) {
      const angle = Math.PI * i / 3;
      pts.push((cx + r * Math.cos(angle)).toFixed(1) + "," + (cy + r * Math.sin(angle)).toFixed(1));
    }
    return pts.join(" ");
  }
  function svgText(x, y, text, cls, size) {
    return '<text x="' + x.toFixed(1) + '" y="' + y.toFixed(1) + '" class="' + cls +
      '" font-size="' + (size || 11) + '">' + esc(text) + '</text>';
  }
  function terrainDetails(tile, x, y, size) {
    const r = size;
    let art = "";
    if (tile.terrain === "forest" || tile.terrain === "jungle") {
      const fill = tile.terrain === "forest" ? "#183f31" : "#1d4e2c";
      [-.28, 0, .28].forEach(function (offset) {
        const tx = x + r * offset;
        art += '<path d="M' + tx + " " + (y-r*.45) + " l" + (-r*.2) + " " + (r*.52) +
          " h" + (r*.4) + " Z" + '" fill="' + fill + '" stroke="#a8bd87" stroke-opacity=".25"/>';
        art += '<path d="M' + tx + " " + (y-r*.24) + " l" + (-r*.16) + " " + (r*.43) +
          " h" + (r*.32) + " Z" + '" fill="#557b4e" opacity=".8"/>';
      });
    } else if (tile.terrain === "mountain") {
      art += '<path d="M' + (x-r*.48) + " " + (y+r*.34) + " L" + (x-r*.05) + " " + (y-r*.49) +
        " L" + (x+r*.48) + " " + (y+r*.34) + ' Z" fill="#d2d3c7" stroke="#667b7c" stroke-width="1"/>';
      art += '<path d="M' + (x-r*.18) + " " + (y-r*.22) + " L" + (x-r*.05) + " " + (y-r*.49) +
        " L" + (x+r*.16) + " " + (y-r*.16) + " L" + x + " " + (y-r*.06) + ' Z" fill="#f3ead7"/>';
    } else if (tile.terrain === "hills") {
      art += '<path d="M' + (x-r*.42) + " " + (y+r*.2) + " Q" + (x-r*.18) + " " + (y-r*.38) + " " +
        (x+r*.06) + " " + (y+r*.2) + " M" + (x-r*.02) + " " + (y+r*.2) + " Q" + (x+r*.22) + " " +
        (y-r*.28) + " " + (x+r*.44) + " " + (y+r*.2) + '" fill="none" stroke="#ddc58c" stroke-width="2" opacity=".8"/>';
    } else if (tile.terrain === "water") {
      [-.22,0,.22].forEach(function (dy) {
        art += '<path d="M' + (x-r*.4) + " " + (y+r*dy) + " q" + (r*.2) + " -4 " + (r*.4) + " 0 t" + (r*.4) + " 0" +
          '" fill="none" stroke="#b6dadd" stroke-width="1.7" opacity=".8"/>';
      });
    } else if (tile.terrain === "desert") {
      art += '<circle cx="' + (x-r*.23) + '" cy="' + (y-r*.12) + '" r="1.6" fill="#f5dba5"/><circle cx="' +
        (x+r*.22) + '" cy="' + (y+r*.14) + '" r="1.3" fill="#f5dba5"/>';
    } else if (tile.terrain === "tundra") {
      art += '<path d="M' + (x-r*.25) + " " + y + " l" + (r*.5) + " 0 m" + (-r*.25) + " " + (-r*.24) +
        " l0 " + (r*.48) + ' M' + (x-r*.18) + " " + (y-r*.17) + " l" + (r*.36) + " " + (r*.34) +
        " m0 " + (-r*.34) + " l" + (-r*.36) + " " + (r*.34) + '" stroke="#d7e5df" stroke-width="1.4" opacity=".8"/>';
    } else if (tile.terrain === "marsh") {
      art += '<path d="M' + (x-r*.4) + " " + (y-r*.1) + " q" + (r*.18) + " -.15 " + (r*.36) + " 0 t" + (r*.36) + " 0" +
        ' M' + (x-r*.3) + " " + (y+r*.2) + " q" + (r*.15) + " -.15 " + (r*.3) + " 0 t" + (r*.3) + " 0" +
        ' fill="none" stroke="#c7d4a0" stroke-width="1.4" opacity=".7"/>';
    } else {
      art += '<path d="M' + (x-r*.3) + " " + (y+r*.16) + " l" + (r*.22) + " " + (-r*.29) +
        " M" + (x+r*.05) + " " + (y+r*.26) + " l" + (r*.2) + " " + (-r*.27) +
        '" stroke="#d6d99b" stroke-width="1.5" opacity=".8"/>';
    }
    return art;
  }

  function renderMap() {
    const tiles = Object.values(game.tiles);
    const size = game.radius >= 6 ? 26 : game.radius === 5 ? 30 : 34;
    const coords = tiles.map(function (t) { return hexPoint(t, size, 0, 0); });
    const minX = Math.min.apply(null, coords.map(function (p) { return p[0]; })) - size - 8;
    const maxX = Math.max.apply(null, coords.map(function (p) { return p[0]; })) + size + 8;
    const minY = Math.min.apply(null, coords.map(function (p) { return p[1]; })) - size - 8;
    const maxY = Math.max.apply(null, coords.map(function (p) { return p[1]; })) + size + 8;
    const width = maxX - minX, height = maxY - minY;
    const cx = width / 2, cy = height / 2;
    let cells = "";
    tiles.forEach(function (tile) {
      const point = hexPoint(tile, size, cx, cy);
      const x = point[0], y = point[1];
      const id = C.hexId(tile.q, tile.r);
      const isSelected = selected && selected.type === "tile" && selected.q === tile.q && selected.r === tile.r;
      const isSelectedUnit = selected && selected.type === "unit" && game.units.some(function (u) { return u.id === selected.id && u.q === tile.q && u.r === tile.r; });
      const isSelectedCity = selected && selected.type === "city" && game.cities.some(function (c) { return c.id === selected.id && c.q === tile.q && c.r === tile.r; });
      const selectedClass = isSelected || isSelectedUnit || isSelectedCity ? " selected" : "";
      const visible = tile.visible || tile.discovered;
      const actual = tile.visible;
      const color = visible ? C.TERRAIN[tile.terrain].color : "#1a292b";
      const faction = tile.owner ? f(tile.owner) : null;
      const fog = !actual;
      cells += '<g class="hex-cell' + selectedClass + '" data-hex="' + id + '" opacity="' + (visible ? (fog ? ".72" : "1") : ".9") + '">';
      cells += '<polygon points="' + hexPolygon(x,y,size-1) + '" fill="' + color + '" stroke="' +
        (faction && actual ? faction.color : "#1a302f") + '" stroke-opacity="' + (faction && actual ? ".74" : ".8") + '" stroke-width="' + (faction && actual ? "2" : "1") + '"/>';
      if (!visible) {
        cells += '<path d="M' + (x-size*.45) + " " + (y-size*.25) + " l" + (size*.9) + " " + (size*.5) +
          ' M' + (x-size*.45) + " " + (y+size*.25) + " l" + (size*.9) + " " + (-size*.5) +
          '" stroke="#5d7470" stroke-opacity=".12" stroke-width="1"/>';
      } else {
        cells += terrainDetails(tile,x,y,size);
        if (fog) cells += '<polygon points="' + hexPolygon(x,y,size-1) + '" fill="#0b171a" opacity=".48"/>';
        if (actual && tile.camp) {
          cells += '<circle cx="' + x + '" cy="' + (y-size*.34) + '" r="' + (size*.27) + '" fill="#241b18" stroke="#d88e6e" stroke-width="1.5"/>';
          cells += svgText(x,y-size*.29,"☠","hex-label",size*.32);
        }
        if (actual && tile.river) cells += '<path d="M' + (x-size*.22) + " " + (y-size*.4) + " q" + (size*.18) + " " + (size*.35) + " 0 " + (size*.55) +
          '" class="river-flow" stroke="#a7d6d3" stroke-width="2" fill="none" stroke-opacity=".75"/>';
        if (actual && tile.resource) {
          const label = ({ wheat:"W", iron:"Fe", horses:"H", gems:"G", fish:"≈" })[tile.resource];
          cells += '<circle cx="' + (x+size*.42) + '" cy="' + (y+size*.38) + '" r="' + (size*.22) + '" fill="#f0d99f" stroke="#58452a" stroke-width="1"/>';
          cells += svgText(x+size*.42,y+size*.42,label,"hex-label",size*.22);
        }
        if (actual && tile.wonder) {
          cells += '<circle cx="' + x + '" cy="' + (y-size*.3) + '" r="' + (size*.28) + '" class="wonder-halo" fill="#f0d99f" stroke="#8a6233" stroke-width="1"/>';
          cells += svgText(x,y-size*.25,"✧","hex-label wonder-sigil",size*.36);
        }
        const city = C.cityAt(game,tile.q,tile.r);
        if (city && actual) {
          const owner = f(city.owner);
          cells += '<circle cx="' + x + '" cy="' + (y-size*.12) + '" r="' + (size*.35) + '" fill="' + owner.color + '" stroke="#162327" stroke-width="2"/>';
          cells += svgText(x,y-size*.02,"⌂","hex-label",size*.55);
          cells += '<rect x="' + (x-size*.68) + '" y="' + (y+size*.45) + '" width="' + (size*1.36) + '" height="9" rx="4" fill="#102024" stroke="' + owner.color + '" stroke-width=".8"/>';
          cells += '<text x="' + x + '" y="' + (y+size*.45+6.5) + '" text-anchor="middle" fill="#f7edda" font-size="5.8" font-weight="700">' + city.defense + ' DEF</text>';
        }
        const unit = C.unitAt(game,tile.q,tile.r);
        if (unit && actual) {
          const owner = f(unit.owner);
          const unitColor = owner ? owner.color : "#c47b62";
          cells += '<circle cx="' + (x+size*.48) + '" cy="' + (y-size*.46) + '" r="' + (size*.32) + '" fill="' + unitColor + '" stroke="#17282a" stroke-width="1.6"/>';
          cells += svgText(x+size*.48,y-size*.36,C.UNITS[unit.type].icon,"hex-label",size*.42);
          if (unit.hp < 3) {
            cells += '<rect x="' + (x-size*.26) + '" y="' + (y+size*.55) + '" width="' + (size*.52) + '" height="3" rx="2" fill="#301a18"/>';
            cells += '<rect x="' + (x-size*.26) + '" y="' + (y+size*.55) + '" width="' + (size*.52*unit.hp/3) + '" height="3" rx="2" fill="#e69a7a"/>';
          }
        }
      }
      cells += '</g>';
    });
    let routes = "";
    game.routes.forEach(function (route) {
      const from = C.getCity(game,route.from);
      const to = C.getCity(game,route.to);
      if (!from || !to || !tileAtVisible(game,to.q,to.r)) return;
      const a = hexPoint(from,size,cx,cy), b = hexPoint(to,size,cx,cy);
      routes += '<path d="M' + a[0] + " " + a[1] + " L" + b[0] + " " + b[1] +
        '" fill="none" stroke="#e5c27c" stroke-width="2" stroke-dasharray="5 6" opacity=".72"/>';
    });
    return '<svg class="world-svg" viewBox="0 0 ' + width + ' ' + height + '" role="img" aria-label="Шестиугольная карта мира">' +
      '<defs><pattern id="grid" width="36" height="36" patternUnits="userSpaceOnUse"><path d="M36 0H0V36" fill="none" stroke="#cfddc5" stroke-opacity=".035"/></pattern></defs>' +
      '<rect width="100%" height="100%" fill="url(#grid)"/>' + routes + cells + '</svg>';
  }
  function tileAtVisible(g,q,r) { const t=C.tileAt(g,q,r); return !!(t&&t.discovered); }

  function renderActionStrip() {
    let title = "Неизведанная земля", desc = "Выбери отряд или клетку на карте.", buttons = "";
    const unit = selectedUnit(), city = selectedCity(), tile = selectedTile();
    if (unit) {
      title = C.UNITS[unit.type].name + (unit.owner === "player" ? "" : " · " + f(unit.owner).name);
      desc = "Здоровье: " + unit.hp + " · Действий осталось: " + unit.moves + " · Опыт: " + unit.veteran;
      if (unit.owner === "player") {
        if (unit.type === "settler" && C.canFoundCity(game,unit)) buttons += btn("Основать город","found","primary");
        buttons += btn(moveMode ? "Выбери соседний гекс…" : "Переместить","move",moveMode ? "primary" : "");
        if (unit.type !== "settler") buttons += btn("Укрепиться","fortify","");
        const enemyCity = game.cities.find(function (c) { return c.owner !== "player" && f(c.owner).atWar && C.axialDistance(c,unit) === 1; });
        if (enemyCity) buttons += btn("Начать осаду","siege");
      } else buttons += '<span class="badge red">Чужой отряд</span>';
    } else if (city) {
      title = city.name + (city.capital ? " · Столица" : "");
      desc = "Население: " + city.population + " · Оборона: " + city.defense + " · Производство: " + city.production +
        (city.queue ? " · Строится: " + buildingName(city.queue) : " · Выбери здание или отряд.");
      if (city.owner === "player") {
        buttons += btn("Нанять воина · 25 ◈","recruit","primary",25>game.gold);
        buttons += btn("Поселенец · 46 ◈","settler","",46>game.gold);
      } else buttons += '<span class="badge red">Город соперника</span>';
    } else if (tile) {
      title = C.TERRAIN[tile.terrain].name;
      desc = (tile.camp ? "Лагерь варваров · " : "") +
        (tile.resource ? "Ресурс: " + C.resourceName(tile.resource) + " · " : "") +
        (tile.wonder ? "Чудо природы: " + tile.wonder + " · " : "") +
        (tile.river ? "У реки · " : "") +
        (tile.improvement ? "Улучшение: " + tile.improvement : "Выбери подходящее улучшение или отправь отряд.");
      if (tile.owner === "player") {
        Object.keys(C.IMPROVEMENTS).forEach(function (id) {
          const spec = C.IMPROVEMENTS[id];
          if (!tile.improvement && spec.terrain.indexOf(tile.terrain) >= 0)
            buttons += btn(spec.icon + " " + spec.name + " · " + spec.cost + " ◈","improve:" + id,"small",game.gold<spec.cost);
        });
      }
      const enemyCity = C.cityAt(game,tile.q,tile.r);
      if (enemyCity && enemyCity.owner !== "player") buttons += btn("Открыть дипломатию","diplomacy");
    }
    if (!buttons) buttons = '<span class="badge">Нет доступных приказов</span>';
    return '<section class="action-strip"><div class="selected-info"><div class="selected-kicker">Выбранная область</div>' +
      '<div class="selected-title">' + esc(title) + '</div><div class="selected-desc">' + esc(desc) + '</div></div>' +
      '<div class="action-buttons">' + buttons + '</div></section>';
  }
  function btn(label,action,style,disabled) {
    return '<button class="btn ' + (style||"") + '" data-action="' + esc(action) + '"' + (disabled?" disabled":"") + '>' + esc(label) + '</button>';
  }
  function buildingName(id) { const b=C.BUILDINGS.find(function(x){return x.id===id;}); return b?b.name:id; }

  function panelHeader(title, subtitle) {
    return '<div class="pane-head"><div><div class="pane-title">' + title + '</div><div class="card-subtitle">' + (subtitle||"") + '</div></div>' +
      '<span class="badge gold">АУРЕЛИЯ</span></div>';
  }
  function renderMapPanel() {
    const unit=selectedUnit(), city=selectedCity(), tile=selectedTile();
    if (unit) {
      return panelHeader("Командование","Сведения о выбранном отряде") +
        '<div class="pane-content"><div class="card"><div class="card-title">' + esc(C.UNITS[unit.type].name) + '</div>' +
        '<div class="card-subtitle">' + esc(C.UNITS[unit.type].desc) + '</div>' +
        statRow("Здоровье",unit.hp + "/3") + statRow("Передвижение",unit.moves) +
        statRow("Опыт",unit.veteran) + statRow("Боевой потенциал",C.UNITS[unit.type].strength) +
        '<div class="pane-actions">' + (unit.type==="settler" ? '<span class="badge gold">Основатель городов</span>' : '<span class="badge blue">Военный отряд</span>') + '</div></div>' +
        renderMiniObjectives() + '</div>';
    }
    if (city) {
      if (city.owner !== "player") {
        const owner=f(city.owner);
        return panelHeader("Чужой город","Город державы " + esc(owner.name)) +
          '<div class="pane-content"><div class="card"><div class="card-title">' + esc(city.name) + '</div>' +
          statRow("Население",city.population) + statRow("Оборона",city.defense) +
          '<p class="card-subtitle">Во время войны ослабь оборону соседним отрядом, затем захвати город.</p>' +
          '<button class="btn" data-action="goto-diplomacy">Дипломатия</button></div></div>';
      }
      return renderCityPanel(city);
    }
    if (tile) {
      const y=C.tileYield(game,tile,"player");
      return panelHeader("Провинция","Тактическая и экономическая информация") +
        '<div class="pane-content"><div class="card"><div class="card-title">' + esc(C.TERRAIN[tile.terrain].name) + '</div>' +
        '<div class="card-subtitle">' + (tile.resource ? "Ресурс: "+esc(C.resourceName(tile.resource)) : "Обычная местность") + '</div>' +
        statRow("Еда на клетке",y.food) + statRow("Производство",y.production) + statRow("Золото",y.gold) +
        statRow("Наука",y.science) + statRow("Культура",y.culture) +
        (tile.wonder ? '<div class="tag-row"><span class="badge gold">Чудо природы</span><span class="pill">' + esc(tile.wonder) + '</span></div>' : "") +
        (tile.river ? '<div class="tag-row"><span class="badge blue">Река</span></div>' : "") +
        (tile.owner ? '<div class="tag-row"><span class="pill">Владение: ' + esc(f(tile.owner).name) + '</span></div>' : "") + '</div>' +
        renderMiniObjectives() + '</div>';
    }
    return panelHeader("Обозрение","Выбери клетку, отряд или город") + '<div class="pane-content">' + renderMiniObjectives() + '</div>';
  }
  function statRow(label,value) { return '<div class="stat-row"><span>' + esc(label) + '</span><strong>' + esc(value) + '</strong></div>'; }
  function renderMiniObjectives() {
    return '<div class="section-label">Пути к победе</div>' +
      '<div class="card"><div class="card-title">Доминирование</div><div class="card-subtitle">Захвати две вражеские столицы.</div>' +
      statRow("Столицы под контролем",game.factions.filter(function(x){return x.capitalId && game.cities.some(function(c){return c.id===x.capitalId&&c.owner==="player";});}).length+"/3") +
      '</div><div class="card"><div class="card-title">Научное превосходство</div><div class="card-subtitle">Изучи астрономию и основай четыре города.</div>' +
      statRow("Технологии",game.researched.length+"/"+C.TECHS.length) + '</div>' +
      '<div class="card"><div class="card-title">Культурное наследие</div><div class="card-subtitle">Набери 220 культуры и имей три города.</div>' +
      statRow("Культура",fmt(game.culture)+"/220") + '</div>';
  }

  function renderCityPanel(city) {
    const y=C.cityYield(game,city);
    const buildings = city.buildings.map(function(id){
      const b=C.BUILDINGS.find(function(x){return x.id===id;});
      return '<span class="pill">' + (b?b.icon+" ":"") + esc(b?b.name:id) + '</span>';
    }).join("");
    const available=C.BUILDINGS.filter(function(b){
      return !city.buildings.includes(b.id) && !city.queue && (!b.tech || game.researched.includes(b.tech)) &&
        (!b.coastal || C.neighbors(city).some(function(n){const t=C.tileAt(game,n.q,n.r);return t&&t.terrain==="water";}));
    });
    return panelHeader("Городская управа","Производство и развитие поселения") +
      '<div class="pane-content"><div class="card"><div class="card-title">' + esc(city.name) + (city.capital?" · Столица":"") + '</div>' +
      statRow("Население",city.population) + statRow("Пища",city.food+"/"+(city.population*12)) +
      '<div class="progress"><span style="width:' + Math.min(100,city.food/(city.population*12)*100) + '%"></span></div>' +
      statRow("Оборона",city.defense) + statRow("Еда / ход",y.food) + statRow("Производство / ход",y.production) +
      statRow("Золото / ход",y.gold) + statRow("Наука / ход",y.science) + statRow("Культура / ход",y.culture) +
      (buildings ? '<div class="tag-row">' + buildings + '</div>' : '<div class="card-subtitle">Пока нет построек.</div>') +
      (city.queue ? '<div class="install-hint">В производстве: ' + esc(buildingName(city.queue)) + '</div>' : '') + '</div>' +
      '<div class="section-label">Специализация города</div><div class="card"><div class="pane-actions">' +
      ["balanced","food","production","gold","science","culture"].map(function(focus){
        const labels={balanced:"Баланс",food:"Еда",production:"Производство",gold:"Золото",science:"Наука",culture:"Культура"};
        return '<button class="btn small ' + (city.focus===focus?"primary":"") + '" data-action="focus:' + focus + '">' + labels[focus] + '</button>';
      }).join("") + '</div></div>' +
      '<div class="section-label">Строительство</div><div class="building-list">' +
      (available.length?available.map(function(b){
        return '<div class="building-row"><div class="building-icon">' + b.icon + '</div><div class="building-body"><div class="building-name">' + esc(b.name) + ' · ' + b.cost + ' производства</div><div class="building-desc">' + esc(b.desc) + '</div></div>' +
          '<button class="btn small" data-action="build:' + b.id + '">В очередь</button></div>';
      }).join(""):'<div class="empty-state">Нет доступных строений или город уже занят производством.</div>') +
      '</div></div>';
  }

  function renderDiplomacy() {
    return panelHeader("Дипломатия","Судьба империи решается не только на поле боя") +
      '<div class="pane-content"><div class="card"><div class="card-title">Совет Аурелии</div><div class="card-subtitle">Дар укрепляет отношения. Торговля приносит доход. Союз требует доверия и действующих договоров.</div>' +
      statRow("Твоя казна",fmt(game.gold)+" ◈") + statRow("Активных торговых путей",game.routes.length) + '</div>' +
      game.factions.filter(function(n){return n.id!=="player";}).map(function(n){
        const war=n.atWar, alliance=n.treaties.alliance>0;
        const relation=war?"ВОЙНА":alliance?"СОЮЗ":n.relation>=65?"ДРУЖБА":n.relation>=25?"ТЁПЛО":n.relation>=-20?"НЕЙТРАЛИТЕТ":n.relation>=-60?"НАПРЯЖЕНИЕ":"ВРАЖДА";
        return '<div class="nation-row"><div class="nation-sigil" style="color:' + n.color + ';border-color:' + n.color + '">' + esc(n.sigil) + '</div>' +
          '<div class="nation-main"><div class="nation-name">' + esc(n.name) + '</div><div class="nation-role">' + esc(n.epithet) + ' · ' + esc(n.style) + '</div>' +
          '<div class="tag-row"><span class="badge ' + (war?"red":alliance?"blue":"") + '">' + relation + '</span><span class="pill">Отношения ' + n.relation + '</span></div></div>' +
          '<div class="nation-score">' + ownedCities(game,n.id).length + '<div class="card-subtitle">городов</div></div></div>' +
          '<div class="card"><div class="card-subtitle">' + esc(n.lastAction) + '</div>' +
          statRow("Казна соперника",fmt(n.gold)+" ◈") + statRow("Уровень науки",n.techLevel) +
          statRow("Торговый договор",n.treaties.trade+" ходов") + statRow("Ненападение",n.treaties.peace+" ходов") +
          statRow("Союз",n.treaties.alliance+" ходов") +
          '<div class="pane-actions">' +
          btn("Подарок · 20 ◈","diplomacy:gift:"+n.id,"small",game.gold<20) +
          btn("Торговля · 15 ◈","diplomacy:trade:"+n.id,"small",game.gold<15||war||n.treaties.trade>0) +
          btn("Ненападение · 10 ◈","diplomacy:nonaggression:"+n.id,"small",game.gold<10||war||n.treaties.peace>0) +
          btn("Союз","diplomacy:alliance:"+n.id,"small",n.relation<55||war||n.treaties.trade<=0||n.treaties.peace<=0) +
          (war?btn("Предложить мир","diplomacy:peace:"+n.id,"small primary"):btn("Объявить войну","diplomacy:war:"+n.id,"small danger",alliance)) +
          '</div></div>';
      }).join("") + '</div>';
  }

  function renderResearch() {
    const current=C.getCurrentTech(game);
    const choices=C.availableTechs(game);
    const percent=current?Math.min(100,game.science/current.cost*100):100;
    return panelHeader("Академия наук","Пятнадцать открытий в четырёх эпохах") +
      '<div class="pane-content"><div class="card"><div class="card-title">Текущее исследование</div>' +
      '<div class="card-subtitle">' + (current?esc(current.era+" · "+current.desc):"Все технологии изучены") + '</div>' +
      '<div style="display:flex;justify-content:space-between;align-items:end;margin-top:12px"><strong style="font-family:Marcellus;font-size:19px">' + (current?esc(current.name):"Эпоха будущего") + '</strong><span class="badge gold">' + fmt(game.science) + " / " + (current?current.cost:current) + ' науки</span></div>' +
      '<div class="progress"><span style="width:' + percent + '%"></span></div></div>' +
      '<div class="section-label">Доступные открытия</div>' +
      choices.map(function(tech){
        return '<div class="tech-card"><div class="tech-icon">' + tech.icon + '</div><div><div class="tech-name">' + esc(tech.name) + ' · ' + tech.cost + ' науки</div><div class="tech-desc">' + esc(tech.era+" · "+tech.desc) + '</div></div>' +
          '<button class="btn small ' + (current&&current.id===tech.id?"primary":"") + '" data-action="research:' + tech.id + '">' + (current&&current.id===tech.id?"Выбрано":"Изучать") + '</button></div>';
      }).join("") +
      '<div class="section-label">Изученные технологии</div>' +
      (game.researched.length?game.researched.map(function(id){
        const t=C.TECHS.find(function(x){return x.id===id;});
        return '<div class="tech-card"><div class="tech-icon">✓</div><div><div class="tech-name">' + esc(t.name) + '</div><div class="tech-desc">Открыта · ' + esc(t.era) + '</div></div><span class="badge">Готово</span></div>';
      }).join(""):'<div class="empty-state">Первые открытия ждут тебя.</div>') + '</div>';
  }

  function renderCities() {
    const cities=ownedCities(game,"player");
    return panelHeader("Города Аурелии","Поселения — сердце экономики и культуры") +
      '<div class="pane-content"><div class="card">' + statRow("Количество городов",cities.length) +
      statRow("Население",cities.reduce(function(a,c){return a+c.population;},0)) +
      statRow("Доход золота",cities.reduce(function(a,c){return a+C.cityYield(game,c).gold;},0)) +
      statRow("Научный доход",cities.reduce(function(a,c){return a+C.cityYield(game,c).science;},0)) + '</div>' +
      cities.map(function(city){
        return '<div class="nation-row"><div class="nation-sigil">⌂</div><div class="nation-main"><div class="nation-name">' + esc(city.name) + (city.capital?" · столица":"") + '</div><div class="nation-role">Население ' + city.population + ' · оборона ' + city.defense + '</div></div>' +
          '<button class="btn small" data-action="select-city:' + city.id + '">Открыть</button></div>';
      }).join("") + '</div>';
  }

  function renderJournal() {
    const cities = C.ownedCities(game, "player").length;
    const capturedCapitals = game.factions.filter(function(faction) {
      return faction.id !== "player" && game.cities.some(function(city) {
        return city.id === faction.capitalId && city.owner === "player";
      });
    }).length;
    const scienceProgress = game.researched.includes("astronomy") ? "Астрономия открыта" :
      "Технологии " + game.researched.length + "/" + C.TECHS.length;
    return panelHeader("Летопись","История и цели твоей цивилизации") +
      '<div class="pane-content"><div class="card">' + statRow("Текущий ход",game.turn) +
      statRow("Очки империи",game.cities.length*100+game.units.length*18+game.researched.length*26+game.culture) +
      statRow("Держав в мире",game.factions.length) + '</div>' +
      '<div class="card"><div class="card-title">Пути к победе</div><div class="card-subtitle">Три направления к величию — выбери своё.</div>' +
      statRow("Доминирование",capturedCapitals + "/2 столицы") +
      statRow("Наука",scienceProgress + " · города " + cities + "/4") +
      statRow("Культура",fmt(Math.min(220,game.culture)) + "/220 · города " + cities + "/3") + '</div>' +
      (game.worldEvent ? '<div class="world-event-card"><div class="eyebrow">СОБЫТИЕ МИРА · ХОД ' + fmt(game.worldEvent.turn) + '</div><strong>' + esc(game.worldEvent.title) + '</strong><p>' + esc(game.worldEvent.text) + '</p></div>' : '') +
      game.events.map(function(event){
        return '<div class="event-item ' + esc(event.tone) + '"><div class="event-turn">ХОД ' + event.turn + '</div><div class="event-text">' + esc(event.text) + '</div></div>';
      }).join("") + '</div>';
  }

  function renderRightPane() {
    if (panel === "diplomacy") return renderDiplomacy();
    if (panel === "research") return renderResearch();
    if (panel === "cities") return renderCities();
    if (panel === "journal") return renderJournal();
    return renderMapPanel();
  }

  function renderGame() {
    const heading=panel==="map"?"Политическая карта":panel==="cities"?"Управление городами":panel==="diplomacy"?"Дипломатический совет":panel==="research"?"Научная академия":"Летопись империи";
    const sub=panel==="map"?"Исследуй земли, расширяй границы и находи чудеса природы.":panel==="cities"?"Развивай поселения и направляй производство.":panel==="diplomacy"?"Торговля, договоры, союзы и войны.":panel==="research"?"Выбирай путь развития цивилизации.":"События, достижения и история партии.";
    return renderHeader() + '<main class="shell"><aside class="rail" aria-label="Навигация">' +
      navButton("map","⌖","Карта") + navButton("cities","⌂","Города") + navButton("diplomacy","⚖","Дипломатия") +
      navButton("research","✦","Наука") + navButton("journal","▤","Летопись") +
      '<div class="rail-spacer"></div><button class="rail-button" data-action="save-export" aria-label="Экспорт сохранения">⇧<small>Экспорт</small></button>' +
      '<button class="rail-button" data-action="settings" aria-label="Настройки">⚙<small>Настройки</small></button></aside>' +
      '<section class="world-stage"><div class="stage-heading"><div><div class="eyebrow">АТЛАС АУРЕЛИИ · ЭПОХА ' + esc(C.currentEra(game).toUpperCase()) + '</div><h1>' + heading + '</h1><div class="stage-subtitle">' + sub + '</div></div>' +
      '<div class="map-toolbar"><button class="btn primary small" data-action="end-turn">Завершить ход ›</button><button class="map-tool" data-action="save-export">⇧</button><button class="map-tool" data-action="settings">⚙</button></div></div>' +
      '<div class="map-card"><div class="map-hud"><span class="hud-chip">◈ ' + fmt(game.gold) + '</span><span class="hud-chip">◆ ' + fmt(game.food) + '</span><span class="hud-chip">✦ ' + fmt(game.science) + '</span></div>' +
      '<div class="map-status">' + esc(C.currentSeason(game).name.toUpperCase()) + ' · ' + game.radius + ' ГЕКС-РАДИУС</div>' + renderMap() +
      '<div class="map-legend"><span class="legend-item"><i class="legend-dot" style="background:#d9b36b"></i> Аурелия</span><span class="legend-item"><i class="legend-dot" style="background:#73b7bd"></i> Вестмарк</span><span class="legend-item"><i class="legend-dot" style="background:#8eb77a"></i> Сильванор</span><span class="legend-item"><i class="legend-dot" style="background:#c97862"></i> Кара-Джар</span></div></div>' +
      (panel==="map"?renderActionStrip(): '<div class="action-strip"><div class="selected-info"><div class="selected-kicker">Кампания</div><div class="selected-title">' + heading + '</div><div class="selected-desc">Управляй своей державой, затем возвращайся к карте для приказов.</div></div><div class="action-buttons">' + btn("Вернуться к карте","tab:map","primary") + btn("Завершить ход","end-turn") + '</div></div>') +
      '<div class="app-footer">EMPIRE: RISE · ОФЛАЙН-СТРАТЕГИЯ · СОХРАНЕНИЕ НА ЭТОМ УСТРОЙСТВЕ</div></section>' +
      '<aside class="right-pane">' + renderRightPane() + '</aside></main>' +
      '<nav class="mobile-nav">' + mobileNavButton("map","⌖","Карта") + mobileNavButton("cities","⌂","Города") +
      mobileNavButton("diplomacy","⚖","Дипломатия") + mobileNavButton("research","✦","Наука") + mobileNavButton("journal","▤","Летопись") + '</nav>' +
      renderToast() + (game.gameOver?renderVictoryModal():"") + (showSettings?renderSettingsModal():"");
  }
  function renderToast() { return '<div class="toast">' + esc(toastMessage) + '</div>'; }

  function renderMenu() {
    const saved=load();
    return '<div class="modal-scrim"><section class="modal"><div class="modal-brand"><div class="modal-seal">♜</div><h1>EMPIRE<span>RISE</span></h1><div class="modal-tagline">СТРОЙ · ИССЛЕДУЙ · ПРАВЬ</div></div>' +
      '<div class="modal-atlas" aria-hidden="true"><svg viewBox="0 0 640 190" role="presentation" focusable="false"><defs><linearGradient id="atlasSky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#d5a45c" stop-opacity=".85"/><stop offset="1" stop-color="#203b3a" stop-opacity=".15"/></linearGradient><linearGradient id="atlasRiver" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#9ad0c9"/><stop offset="1" stop-color="#3d7c83"/></linearGradient></defs><rect width="640" height="190" rx="18" fill="url(#atlasSky)"/><circle cx="488" cy="43" r="22" fill="#f3d28a" opacity=".85"/><path d="M0 128 90 40 150 102 230 26 315 112 392 51 480 118 565 58 640 124V190H0Z" fill="#738d7a"/><path d="m0 146 104-50 67 36 83-55 86 66 78-38 91 42 79-43 52 26v66H0Z" fill="#315744"/><path d="M292 190c-9-24 34-28 15-54-16-22-13-32 10-48 18-13 9-25-3-37 38 14 51 36 33 60-13 18-28 27-9 43 23 19 14 24 6 36Z" fill="url(#atlasRiver)" opacity=".95"/><path d="M214 135 256 84 297 135Z" fill="#e1d3b2"/><path d="M242 135V108h30v27m-22-1v-12h14v12" fill="#c18d4e"/><path d="M420 145v-48l24-24 24 24v48Z" fill="#b98346"/><path d="M432 145v-28h24v28m-15-28v-18h7v18" fill="#e1cb9f"/><path d="M45 155q12-43 25-8 12-36 25 8m430 0q13-49 27-8 14-38 29 8" fill="none" stroke="#1b4636" stroke-width="15" stroke-linecap="round"/><path d="M15 174H625" stroke="#d6b36f" stroke-opacity=".65"/><path d="M10 10h620v170H10Z" fill="none" stroke="#e0bf7a" stroke-opacity=".55" stroke-width="2"/></svg></div>' +
      '<p class="menu-intro">Создай империю, исследуй забытые земли, заключай союзы и выбери путь к величию. Мир меняется с каждым новым походом.</p>' +
      '<div class="modal-buttons"><button class="btn primary" data-action="new-game">Новая империя</button>' +
      (saved?'<button class="btn" data-action="continue">Продолжить</button>':"") + '</div>' +
      '<div class="install-hint">ПК: WASD или стрелки — движение · Пробел — завершить ход · 1–5 — вкладки.</div>' +
      languagePicker() +
      '<div class="save-row"><span class="badge gold">4X · ПОШАГОВАЯ</span><span class="badge blue">OFFLINE READY</span></div></section></div>' +
      renderToast();
  }
  function renderSetup() {
    return '<div class="modal-scrim"><section class="modal"><div class="eyebrow">НОВАЯ КАМПАНИЯ</div><h2>Выбери свою эпоху величия</h2><p>Настрой размер мира и уровень испытания. В мире будут три соперничающие державы.</p>' +
      '<div class="form-row"><label>Размер карты</label><div class="stepper"><button data-action="radius:-1">−</button><strong id="radius-label">Стандарт · 91 клетка</strong><button data-action="radius:1">+</button></div></div>' +
      '<div class="form-row"><label>Сложность</label><div class="stepper"><button data-action="difficulty:-1">−</button><strong id="difficulty-label">Стратег</strong><button data-action="difficulty:1">+</button></div></div>' +
      '<div class="modal-buttons"><button class="btn ghost" data-action="back-menu">Назад</button><button class="btn primary" data-action="start-game">Начать поход</button></div></section></div>';
  }
  function renderVictoryModal() {
    const labels={domination:"Военное доминирование",science:"Научное превосходство",culture:"Культурное наследие"};
    return '<div class="modal-scrim"><section class="modal"><div class="modal-seal">✦</div><div class="eyebrow">ВЕЛИКАЯ ПОБЕДА</div><h2>' + labels[game.victory] + '</h2><p>Имя Аурелии войдёт в летописи мира. Твоя цивилизация определила ход истории.</p>' +
      '<div class="modal-buttons"><button class="btn primary" data-action="new-game">Новая кампания</button><button class="btn" data-action="close-victory">Продолжить обзор</button></div></section></div>';
  }
  function renderSettingsModal() {
    return '<div class="modal-scrim"><section class="modal"><div class="eyebrow">УПРАВЛЕНИЕ ПАРТИЕЙ</div><h2>Сохранение и данные</h2><p>Кампания сохраняется автоматически в локальном хранилище браузера. Экспорт пригодится для переноса между устройствами.</p>' +
      '<div class="modal-buttons"><button class="btn" data-action="save-export">Экспорт JSON</button><button class="btn" data-action="save-import">Импорт JSON</button></div>' +
      languagePicker() +
      '<div class="save-row"><button class="btn danger" data-action="delete-save">Удалить сохранение</button><button class="btn ghost" data-action="close-settings">Закрыть</button></div>' +
      '<div class="install-hint">Кампания хранится локально на этом компьютере. Экспортируй файл для переноса.</div></section></div>';
  }

  function render() {
    if (panel === "setup") root.innerHTML = renderSetup();
    else if (!game) root.innerHTML = renderMenu();
    else root.innerHTML = renderGame();
    if (I18n) {
      I18n.apply(root, language);
      document.documentElement.lang = language;
    }
    if (toastMessage) {
      const node=document.querySelector(".toast");
      if (node) { node.textContent=I18n ? I18n.translateText(toastMessage, language) : toastMessage; if (toastTimer) node.classList.add("show"); }
    }
  }

  let setupRadius=5, setupDifficulty=1;
  function refreshSetupLabels() {
    const r=document.getElementById("radius-label"),d=document.getElementById("difficulty-label");
    if(r)r.textContent=({3:"Маленькая · 37 клеток",4:"Стандарт · 61 клетка",5:"Большая · 91 клетка",6:"Огромная · 127 клеток"})[setupRadius];
    if(d)d.textContent=["Поселенец","Стратег","Император"][setupDifficulty];
  }
  function exportSave() {
    const blob=new Blob([JSON.stringify(C.snapshot(game),null,2)],{type:"application/json"});
    const url=URL.createObjectURL(blob);
    const a=document.createElement("a");a.href=url;a.download="empire-rise-save.json";a.click();
    URL.revokeObjectURL(url);
    message("Файл сохранения подготовлен.");
  }
  function importSave() {
    const input=document.createElement("input");input.type="file";input.accept=".json,application/json";
    input.onchange=function(){
      const file=input.files&&input.files[0];if(!file)return;
      const reader=new FileReader();
      reader.onload=function(){
        try{
          game=C.restore(String(reader.result));
          selected={type:"unit",id:game.units.find(function(u){return u.owner==="player";})?.id||1};
          panel="map";save();render();message("Кампания восстановлена.");
        }catch(error){message("Файл сохранения не распознан.");}
      };
      reader.readAsText(file);
    };
    input.click();
  }

  root.addEventListener("change",function(event){
    const target = event.target;
    if (target && target.matches("[data-language]")) {
      language = I18n ? I18n.setLanguage(target.value) : "ru";
      render();
    }
  });

  root.addEventListener("click",function(event){
    const target=event.target.closest("[data-action],[data-tab],[data-hex]");
    if(!target)return;
    if(target.dataset.hex){
      const parts=target.dataset.hex.split(",");
      selectTile(Number(parts[0]),Number(parts[1]));
      return;
    }
    if(target.dataset.tab){panel=target.dataset.tab;moveMode=false;render();return;}
    const action=target.dataset.action;
    if(action==="new-game"){game=null;panel="setup";setupRadius=5;setupDifficulty=1;render();refreshSetupLabels();}
    else if(action==="continue"){game=load();if(!game){message("Сохранение не найдено.");render();return;}panel="map";selected={type:"unit",id:game.units.find(function(u){return u.owner==="player";})?.id||1};render();}
    else if(action==="back-menu"){game=null;panel="menu";render();}
    else if(action==="radius:1"||action==="radius:-1"){setupRadius=Math.max(3,Math.min(6,setupRadius+(action==="radius:1"?1:-1)));refreshSetupLabels();}
    else if(action==="difficulty:1"||action==="difficulty:-1"){setupDifficulty=Math.max(0,Math.min(2,setupDifficulty+(action==="difficulty:1"?1:-1)));refreshSetupLabels();}
    else if(action==="start-game"){newGame(setupRadius,setupDifficulty);message("Экспедиция началась. Основывай города и исследуй карту.");}
    else if(action==="tab:map"){panel="map";render();}
    else if(action==="pause"||action==="settings"){showSettings=true;render();}
    else if(action==="close-settings"){showSettings=false;render();}
    else if(action==="close-victory"){victoryDismissed=true;render();}
    else if(action==="save-export"){exportSave();}
    else if(action==="save-import"){importSave();}
    else if(action==="delete-save"){if(confirm("Удалить сохранённую кампанию на этом устройстве?")){localStorage.removeItem(SAVE_KEY);showSettings=false;game=null;render();}}
    else if(action==="end-turn"){const result=C.endTurn(game);if(!result.ok)message(result.message);save();render();}
    else if(action==="found"){
      const unit=selectedUnit();
      const before=ownedCities(game,"player").length;
      const result=C.foundCity(game,unit&&unit.id);
      if(result.ok && ownedCities(game,"player").length>before){
        const city=ownedCities(game,"player").slice(-1)[0];
        selected={type:"city",id:city.id};
      }
      actionResult(result);
    }
    else if(action==="move"){moveMode=!moveMode;message(moveMode?"Выбери соседнюю открытую клетку.":"Перемещение отменено.");render();}
    else if(action==="fortify"){const unit=selectedUnit();if(unit){unit.fortified=true;unit.moves=0;C.log(game,"Отряд укрепил позиции.","info");save();render();}}
    else if(action==="recruit"){const city=selectedCity();actionResult(C.recruitUnit(game,city&&city.id,"warrior"));}
    else if(action==="settler"){const city=selectedCity();actionResult(C.recruitUnit(game,city&&city.id,"settler"));}
    else if(action.indexOf("improve:")===0){const tile=selectedTile();actionResult(C.buildImprovement(game,tile.q,tile.r,action.split(":")[1]));}
    else if(action.indexOf("build:")===0){const city=selectedCity();actionResult(C.queueBuilding(game,city.id,action.split(":")[1]));}
    else if(action.indexOf("focus:")===0){const city=selectedCity();C.setFocus(game,city.id,action.split(":")[1]);save();render();}
    else if(action.indexOf("research:")===0){actionResult(C.chooseResearch(game,action.split(":")[1]));}
    else if(action.indexOf("diplomacy:")===0){const parts=action.split(":");actionResult(C.diplomacy(game,parts[2],parts[1]));}
    else if(action==="goto-diplomacy"){panel="diplomacy";render();}
    else if(action.indexOf("select-city:")===0){selected={type:"city",id:Number(action.split(":")[1])};panel="map";render();}
    else if(action==="siege"){const unit=selectedUnit();const enemy=game.cities.find(function(c){return c.owner!=="player"&&f(c.owner).atWar&&C.axialDistance(c,unit)===1;});if(enemy)actionResult(C.siegeCity(game,unit.id,enemy.id));}
  });

  window.addEventListener("keydown", function(event) {
    if (event.altKey || event.ctrlKey || event.metaKey) return;
    const active = document.activeElement;
    if (active && ["INPUT","SELECT","TEXTAREA"].includes(active.tagName)) return;
    if (!game) return;
    const key = event.key.toLowerCase();
    const tabs = ["map","cities","diplomacy","research","journal"];
    if (key >= "1" && key <= "5") {
      event.preventDefault();
      panel = tabs[Number(key) - 1];
      moveMode = false;
      render();
      return;
    }
    if (key === " " || key === "enter") {
      event.preventDefault();
      const result = C.endTurn(game);
      if (!result.ok) message(result.message);
      save();
      render();
      return;
    }
    if (key === "escape") {
      event.preventDefault();
      showSettings = !showSettings;
      render();
      return;
    }
    const directions = {
      arrowup:[0,-1], w:[0,-1],
      arrowdown:[0,1], s:[0,1],
      arrowleft:[-1,0], a:[-1,0],
      arrowright:[1,0], d:[1,0]
    };
    const delta = directions[key];
    if (delta) {
      event.preventDefault();
      const unit = selectedUnit();
      if (!unit || unit.owner !== "player") {
        message("Выбери свой отряд на карте.");
        return;
      }
      const result = C.moveUnit(game, unit.id, unit.q + delta[0], unit.r + delta[1]);
      if (result.ok) {
        const moved = game.units.find(function(u){return u.id===unit.id;});
        if (moved) selected = {type:"unit",id:moved.id};
        moveMode = false;
        save();
        message(result.message);
      } else message(result.message);
      render();
    }
  });

  window.EmpireDesktop = {
    newCampaign: function () { game = null; panel = "setup"; setupRadius = 5; setupDifficulty = 1; render(); refreshSetupLabels(); },
    endTurn: function () { if (!game) return; const result = C.endTurn(game); if (!result.ok) message(result.message); save(); render(); },
    exportSave: function () { if (game) exportSave(); },
    openSettings: function () { showSettings = true; render(); }
  };
  render();
})();
