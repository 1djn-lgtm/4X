extends RefCounted
class_name EmpireState

const SEASONS := ["Весна", "Лето", "Осень", "Зима"]
const TECHS := [
    {"id":"agriculture","name":"Земледелие","cost":12,"era":"Древность","requires":[]},
    {"id":"pottery","name":"Гончарное дело","cost":24,"era":"Древность","requires":["agriculture"]},
    {"id":"writing","name":"Письменность","cost":42,"era":"Древность","requires":["pottery"]},
    {"id":"bronze","name":"Обработка бронзы","cost":64,"era":"Древность","requires":["pottery"]},
    {"id":"wheel","name":"Колесо","cost":88,"era":"Классика","requires":["agriculture"]},
    {"id":"currency","name":"Валюта","cost":116,"era":"Классика","requires":["writing"]},
    {"id":"architecture","name":"Архитектура","cost":148,"era":"Классика","requires":["bronze"]},
    {"id":"mathematics","name":"Математика","cost":184,"era":"Классика","requires":["writing"]},
    {"id":"engineering","name":"Инженерное дело","cost":222,"era":"Средневековье","requires":["architecture","mathematics"]},
    {"id":"education","name":"Образование","cost":264,"era":"Средневековье","requires":["mathematics"]},
    {"id":"compass","name":"Компас","cost":310,"era":"Средневековье","requires":["wheel"]},
    {"id":"banking","name":"Банковское дело","cost":360,"era":"Средневековье","requires":["currency"]},
    {"id":"gunpowder","name":"Порох","cost":420,"era":"Возрождение","requires":["engineering"]},
    {"id":"printing","name":"Печатный станок","cost":490,"era":"Возрождение","requires":["education"]},
    {"id":"astronomy","name":"Астрономия","cost":570,"era":"Возрождение","requires":["compass","education"]}
]
const BUILDINGS := [
    {"id":"granary","name":"Амбар","cost":42,"requires":"","effect":"Еда +2"},
    {"id":"library","name":"Библиотека","cost":48,"requires":"writing","effect":"Наука +2"},
    {"id":"market","name":"Рынок","cost":50,"requires":"currency","effect":"Золото +2"},
    {"id":"monument","name":"Монумент","cost":42,"requires":"","effect":"Культура +2"},
    {"id":"barracks","name":"Казармы","cost":48,"requires":"bronze","effect":"Производство +1"},
    {"id":"walls","name":"Крепостные стены","cost":56,"requires":"architecture","effect":"Оборона +2"},
    {"id":"university","name":"Университет","cost":88,"requires":"education","effect":"Наука +4"},
    {"id":"workshop","name":"Мастерская","cost":66,"requires":"engineering","effect":"Производство +2"}
]
const UNIT_ORDERS := [
    {"id":"warrior","name":"Воин","cost":34,"unit":"warrior","requires":"bronze"},
    {"id":"scout","name":"Разведчик","cost":26,"unit":"scout","requires":"wheel"},
    {"id":"archer","name":"Лучник","cost":40,"unit":"archer","requires":"writing"},
    {"id":"spearman","name":"Копейщик","cost":44,"unit":"spearman","requires":"bronze"},
    {"id":"settler","name":"Поселенец","cost":58,"unit":"settler","requires":"pottery"}
]
const WONDER_NAMES := ["Колонны титанов","Серебряный водопад","Сад первых королей","Небесный кратер","Хрустальная роща"]
const CITY_NAMES := ["Новгород","Рассвет","Златоград","Северин","Аурелия","Вольный","Торнхольм","Элдория","Каменный Предел","Лесная Гавань"]

var radius := 5
var difficulty := 1
var seed := 2026
var turn := 1
var gold := 55
var food := 0
var science := 0
var culture := 0
var tiles: Array = []
var cities: Array = []
var units: Array = []
var factions: Array = []
var technologies: Array = []
var selected_tech := "agriculture"
var discovered_wonders: Array = []
var events: Array = []
var world_event: Dictionary = {}
var victory := ""
var game_over := false
var message := ""
var next_unit_id := 1
var next_city_id := 1
var rng := RandomNumberGenerator.new()

func new_campaign(map_radius: int = 5, challenge: int = 1, world_seed: int = 2026) -> void:
    radius = clampi(map_radius, 3, 6)
    difficulty = clampi(challenge, 0, 2)
    seed = world_seed
    rng.seed = seed
    turn = 1
    gold = [75, 55, 38][difficulty]
    food = 0
    science = 0
    culture = 0
    tiles.clear()
    cities.clear()
    units.clear()
    technologies.clear()
    discovered_wonders.clear()
    events.clear()
    world_event = {}
    victory = ""
    game_over = false
    next_unit_id = 1
    next_city_id = 1
    message = "Выбери поселенца и найди место для столицы"
    factions = [
        {"id":"player","name":"Аурелия","title":"Союз вольных городов","color":"#d8ad62","relation":0,"war":false,"trade":0,"peace":0,"alliance":0,"gold":gold,"capital_id":-1,"aggression":35,"trait":"Гражданское равновесие","trait_effect":"+1 культура с каждого города"},
        {"id":"westmark","name":"Вестмарк","title":"Купеческая лига","color":"#72b8c2","relation":12,"war":false,"trade":0,"peace":0,"alliance":0,"gold":75,"capital_id":-1,"aggression":42,"trait":"Купеческие караваны","trait_effect":"+4 золота державе каждый ход"},
        {"id":"sylvanor","name":"Сильванор","title":"Лесное королевство","color":"#88b77d","relation":4,"war":false,"trade":0,"peace":0,"alliance":0,"gold":72,"capital_id":-1,"aggression":58,"trait":"Лесные мастера","trait_effect":"+1 производство в городах у леса"}
    ]
    _generate_map()
    units.append(_new_unit("settler", "player", 0, 0, 2))
    units.append(_new_unit("warrior", "player", 0, 1, 2))
    units.append(_new_unit("barbarian", "barbarian", 0, -radius, 2 if difficulty < 2 else 3))
    var capitals = [
        {"owner":"westmark","name":"Вестмарк","q":radius,"r":0},
        {"owner":"sylvanor","name":"Сильванор","q":-radius,"r":0}
    ]
    for capital in capitals:
        _set_safe_tile(capital.q, capital.r)
        var city_id = _new_city(capital.owner, capital.name, capital.q, capital.r, true)
        _faction(capital.owner)["capital_id"] = city_id
        var spawn = _first_free_neighbour(capital.q, capital.r)
        if not spawn.is_empty():
            units.append(_new_unit("warrior", capital.owner, spawn.q, spawn.r, 2))
        var settler_spawn = _first_free_neighbour(capital.q, capital.r)
        if not settler_spawn.is_empty():
            units.append(_new_unit("settler", capital.owner, settler_spawn.q, settler_spawn.r, 2))
    _update_vision()
    _log("Экспедиция Аурелии отправилась к новым берегам.")

func _generate_map() -> void:
    for q in range(-radius, radius + 1):
        for r in range(-radius, radius + 1):
            if axial_distance(q, r, 0, 0) > radius:
                continue
            var roll = rng.randf()
            var terrain = "plains"
            if axial_distance(q, r, 0, 0) > 2:
                if roll < 0.12: terrain = "water"
                elif roll < 0.29: terrain = "forest"
                elif roll < 0.43: terrain = "hills"
                elif roll < 0.49: terrain = "mountain"
                elif roll < 0.57: terrain = "desert"
                elif roll < 0.68: terrain = "jungle"
                elif roll < 0.75: terrain = "tundra"
                elif roll < 0.81: terrain = "marsh"
            var resource := ""
            var resource_roll = rng.randf()
            if terrain == "water" and resource_roll < 0.13: resource = "fish"
            elif terrain != "water" and terrain != "mountain":
                if resource_roll < 0.05: resource = "wheat"
                elif resource_roll < 0.09: resource = "iron"
                elif resource_roll < 0.13: resource = "horses"
                elif resource_roll < 0.16: resource = "gems"
            var river = terrain != "water" and rng.randf() < 0.13
            var wonder = ""
            if terrain != "water" and terrain != "mountain" and axial_distance(q, r, 0, 0) > 1 and rng.randf() < 0.035:
                wonder = WONDER_NAMES[rng.randi_range(0, WONDER_NAMES.size() - 1)]
            tiles.append({
                "q":q,"r":r,"terrain":terrain,"resource":resource,"river":river,"wonder":wonder,
                "discovered":false,"visible":false,"improvement":"","owner":"","camp":false
            })
    for safe in [Vector2i(0,0),Vector2i(0,1),Vector2i(1,0),Vector2i(-1,0),Vector2i(1,-1),Vector2i(-1,1)]:
        _set_safe_tile(safe.x, safe.y)
    _set_safe_tile(0, -radius)
    var camp_tile = get_tile(0, -radius)
    if not camp_tile.is_empty():
        camp_tile.camp = true

func _set_safe_tile(q: int, r: int) -> void:
    var tile = get_tile(q, r)
    if tile.is_empty(): return
    tile.terrain = "plains"
    tile.resource = ""
    tile.river = false
    tile.wonder = ""

func _new_unit(kind: String, owner: String, q: int, r: int, hp: int = 2) -> Dictionary:
    var value = {"id":next_unit_id,"type":kind,"owner":owner,"q":q,"r":r,"hp":3 if kind == "spearman" else hp,
        "moves":2 if kind == "scout" else 1,"fortified":false}
    next_unit_id += 1
    return value

func _new_city(owner: String, city_name: String, q: int, r: int, capital: bool = false) -> int:
    var city_id = next_city_id
    next_city_id += 1
    cities.append({"id":city_id,"name":city_name,"owner":owner,"q":q,"r":r,"population":2 if capital else 1,
        "defense":3,"capital":capital,"focus":"balanced","production":"","progress":0,"buildings":[]})
    var tile = get_tile(q, r)
    if not tile.is_empty(): tile.owner = owner
    return city_id

func _first_free_neighbour(q: int, r: int) -> Dictionary:
    for d in [Vector2i(1,0),Vector2i(1,-1),Vector2i(0,-1),Vector2i(-1,0),Vector2i(-1,1),Vector2i(0,1)]:
        var tq=q+d.x
        var tr=r+d.y
        var tile=get_tile(tq,tr)
        if not tile.is_empty() and tile.terrain not in ["water","mountain"] and unit_at(tq,tr).is_empty() and city_at(tq,tr).is_empty():
            return {"q":tq,"r":tr}
    return {}

func axial_distance(q1: int, r1: int, q2: int, r2: int) -> int:
    return int((abs(q1-q2)+abs(r1-r2)+abs((q1+r1)-(q2+r2)))/2)

func get_tile(q: int, r: int) -> Dictionary:
    for tile in tiles:
        if tile.q == q and tile.r == r: return tile
    return {}

func city_at(q: int, r: int) -> Dictionary:
    for city in cities:
        if city.q == q and city.r == r: return city
    return {}

func unit_at(q: int, r: int, owner: String = "") -> Dictionary:
    for unit in units:
        if unit.q == q and unit.r == r and (owner.is_empty() or unit.owner == owner):
            return unit
    return {}

func unit_by_id(unit_id: int) -> Dictionary:
    for unit in units:
        if unit.id == unit_id: return unit
    return {}

func _faction(owner: String) -> Dictionary:
    for faction in factions:
        if faction.id == owner: return faction
    return {}

func owned_cities(owner: String = "player") -> Array:
    var result: Array = []
    for city in cities:
        if city.owner == owner: result.append(city)
    return result

func owned_units(owner: String = "player") -> Array:
    var result: Array = []
    for unit in units:
        if unit.owner == owner: result.append(unit)
    return result

func current_season() -> String:
    return SEASONS[(turn - 1) % SEASONS.size()]

func current_era() -> String:
    if technologies.size() >= 12: return "Возрождение"
    if technologies.size() >= 8: return "Средневековье"
    if technologies.size() >= 5: return "Классика"
    return "Древность"

func current_tech() -> Dictionary:
    for tech in TECHS:
        if tech.id == selected_tech: return tech
    return {}

func is_tech_available(tech_id: String) -> bool:
    for tech in TECHS:
        if str(tech.id) != tech_id or tech_id in technologies:
            continue
        for prerequisite in tech.get("requires", []):
            if prerequisite not in technologies:
                return false
        return true
    return false

func available_technologies() -> Array:
    var result: Array = []
    for tech in TECHS:
        if is_tech_available(str(tech.id)):
            result.append(tech)
    return result

func choose_research(tech_id: String) -> bool:
    if game_over or not is_tech_available(tech_id):
        message = "Сначала изучи необходимые технологии"
        return false
    for tech in TECHS:
        if tech.id == tech_id:
            selected_tech = tech_id
            _log("Выбрано исследование: " + tech.name)
            return true
    return false

func production_orders(city_id: int) -> Array:
    var city := {}
    for candidate in cities:
        if candidate.id == city_id and candidate.owner == "player":
            city = candidate
            break
    if city.is_empty():
        return []
    var result: Array = []
    for order in UNIT_ORDERS:
        if order.requires == "" or order.requires in technologies:
            result.append({"id":order.id,"name":order.name,"cost":order.cost,"kind":"unit","effect":"Отряд · " + str(order.cost) + " производства"})
    for building in BUILDINGS:
        if building.id not in city.get("buildings",[]) and (building.requires == "" or building.requires in technologies):
            result.append({"id":building.id,"name":building.name,"cost":building.cost,"kind":"building","effect":building.effect + " · " + str(building.cost) + " производства"})
    return result

func set_city_production(city_id: int, order_id: String) -> bool:
    if game_over:
        return false
    for city in cities:
        if city.id != city_id or city.owner != "player":
            continue
        var valid := false
        for order in UNIT_ORDERS:
            if order.id == order_id and (order.requires == "" or order.requires in technologies):
                valid = true
        for building in BUILDINGS:
            if building.id == order_id and building.id not in city.get("buildings",[]) and (building.requires == "" or building.requires in technologies):
                valid = true
        if not valid:
            message = "Этот проект пока недоступен"
            return false
        city.production = order_id
        city.progress = 0
        message = "Город " + city.name + " начал производство"
        _log(message)
        return true
    return false

func _production_order(order_id: String) -> Dictionary:
    for order in UNIT_ORDERS:
        if order.id == order_id:
            return {"id":order.id,"name":order.name,"cost":order.cost,"kind":"unit","unit":order.unit}
    for building in BUILDINGS:
        if building.id == order_id:
            return {"id":building.id,"name":building.name,"cost":building.cost,"kind":"building"}
    return {}

func _advance_city_production(city: Dictionary) -> void:
    var order_id = str(city.get("production",""))
    if order_id.is_empty():
        return
    var order = _production_order(order_id)
    if order.is_empty():
        city.production = ""
        city.progress = 0
        return
    var points = 2 + int(city.population)
    if city.focus == "production":
        points += 2
    if "barracks" in city.get("buildings",[]):
        points += 1
    if "workshop" in city.get("buildings",[]):
        points += 2
    if str(city.get("owner", "")) == "sylvanor":
        for tile in tiles:
            if tile.terrain in ["forest", "jungle"] and axial_distance(int(city.q), int(city.r), int(tile.q), int(tile.r)) <= 2:
                points += 1
                break
    city.progress += points
    if city.progress < int(order.cost):
        return
    if order.kind == "building":
        if not city.has("buildings"):
            city.buildings = []
        if order.id not in city.buildings:
            city.buildings.append(order.id)
        if order.id == "walls":
            city.defense = mini(5, int(city.defense) + 2)
        message = city.name + " завершил строительство: " + order.name
        _log(message)
        city.production = ""
        city.progress = 0
        return
    var spawn = _first_free_neighbour(city.q, city.r)
    if spawn.is_empty():
        message = "В " + city.name + " готов " + order.name + ", но нет свободной клетки"
        city.progress = int(order.cost)
        return
    units.append(_new_unit(str(order.unit), str(city.owner), spawn.q, spawn.r, 2))
    message = city.name + " подготовил отряд: " + order.name
    _log(message)
    city.production = ""
    city.progress = 0

func can_found(unit_id: int) -> bool:
    if game_over:
        return false
    var unit = unit_by_id(unit_id)
    if unit.is_empty() or unit.owner != "player" or unit.type != "settler" or unit.moves <= 0:
        return false
    var tile = get_tile(unit.q, unit.r)
    if tile.is_empty() or tile.terrain in ["water","mountain"] or not city_at(unit.q,unit.r).is_empty():
        return false
    for city in cities:
        if axial_distance(unit.q, unit.r, city.q, city.r) < 2:
            return false
    return true

func found_city(unit_id: int) -> bool:
    if not can_found(unit_id):
        message = "Здесь нельзя основать город"
        return false
    var unit = unit_by_id(unit_id)
    var name = CITY_NAMES[owned_cities().size() % CITY_NAMES.size()]
    _new_city("player", name, unit.q, unit.r, owned_cities().is_empty())
    units.erase(unit)
    message = name + " основан! Город приносит ресурсы каждый ход"
    _log(message)
    _update_vision()
    _check_victory()
    return true

func can_move(unit_id: int, q: int, r: int) -> bool:
    if game_over:
        return false
    var unit = unit_by_id(unit_id)
    if unit.is_empty() or unit.owner != "player" or unit.moves <= 0:
        return false
    if axial_distance(unit.q,unit.r,q,r) != 1: return false
    var tile = get_tile(q,r)
    if tile.is_empty() or tile.terrain in ["water","mountain"]: return false
    if not unit_at(q,r,"player").is_empty() or not city_at(q,r).is_empty(): return false
    var enemy = unit_at(q,r)
    if not enemy.is_empty():
        var faction = _faction(enemy.owner)
        return unit.type in ["warrior","archer","spearman"] and (enemy.owner == "barbarian" or faction.get("war",false))
    return true

func move_unit(unit_id: int, q: int, r: int) -> bool:
    if not can_move(unit_id,q,r):
        message = "Нельзя перейти на эту клетку"
        return false
    var unit = unit_by_id(unit_id)
    var enemy = unit_at(q,r)
    if not enemy.is_empty():
        var defeated = _attack(unit,enemy)
        if defeated:
            unit.q = q
            unit.r = r
            message = "Победа в бою: клетка занята"
    else:
        unit.q = q
        unit.r = r
        unit.moves = maxi(0, int(unit.moves) - 1)
        message = "Отряд переместился"
    _update_vision()
    _check_victory()
    return true

func _attack(attacker: Dictionary, defender: Dictionary) -> bool:
    var damage := 2 if attacker.type in ["archer", "spearman"] else 1
    if attacker.owner == "player" and "gunpowder" in technologies:
        damage = maxi(damage, 2)
    if bool(defender.get("fortified", false)):
        damage = maxi(1, damage - 1)
        defender.fortified = false
    defender.hp = maxi(0, int(defender.get("hp", 1)) - damage)
    attacker.moves = 0
    if defender.hp <= 0:
        var dead_owner = str(defender.owner)
        units.erase(defender)
        if dead_owner == "barbarian":
            var camp = get_tile(int(defender.q), int(defender.r))
            if not camp.is_empty():
                camp.camp = false
        if attacker.owner == "player":
            gold += 8 if dead_owner == "barbarian" else 4
            message = "Враг побеждён! Казна пополнена"
        else:
            message = "Вражеский отряд уничтожен"
        _log(message)
        return true
    message = "Враг ранен. Нужна ещё одна атака"
    _log(message)
    return false

func _has_ranged_line_of_sight(from_q: int, from_r: int, to_q: int, to_r: int) -> bool:
    if axial_distance(from_q, from_r, to_q, to_r) != 2:
        return true
    for tile in tiles:
        if axial_distance(from_q, from_r, int(tile.q), int(tile.r)) == 1 and axial_distance(int(tile.q), int(tile.r), to_q, to_r) == 1:
            if str(tile.terrain) not in ["mountain", "water"]:
                return true
    return false

func can_attack_nearby(unit_id: int) -> bool:
    var unit = unit_by_id(unit_id)
    if game_over or unit.is_empty() or unit.owner != "player" or unit.type not in ["warrior","archer","spearman"] or unit.moves <= 0:
        return false
    var attack_range = 2 if unit.type == "archer" else 1
    for enemy in units:
        if enemy.owner == "player":
            continue
        var faction = _faction(str(enemy.owner))
        if enemy.owner != "barbarian" and not faction.get("war", false):
            continue
        var distance = axial_distance(unit.q, unit.r, int(enemy.q), int(enemy.r))
        if distance < 1 or distance > attack_range:
            continue
        var target_tile = get_tile(int(enemy.q), int(enemy.r))
        if target_tile.is_empty() or not bool(target_tile.get("visible", false)):
            continue
        if distance == 2 and not _has_ranged_line_of_sight(int(unit.q), int(unit.r), int(enemy.q), int(enemy.r)):
            continue
        return true
    return false

func attack_nearby(unit_id: int) -> bool:
    if not can_attack_nearby(unit_id):
        message = "Рядом нет доступной цели"
        return false
    var unit = unit_by_id(unit_id)
    var attack_range = 2 if unit.type == "archer" else 1
    var target = {}
    var best_distance = 999
    for enemy in units:
        if enemy.owner == "player":
            continue
        var faction = _faction(str(enemy.owner))
        if enemy.owner != "barbarian" and not faction.get("war", false):
            continue
        var distance = axial_distance(unit.q, unit.r, int(enemy.q), int(enemy.r))
        if distance < 1 or distance > attack_range or distance >= best_distance:
            continue
        var target_tile = get_tile(int(enemy.q), int(enemy.r))
        if target_tile.is_empty() or not bool(target_tile.get("visible", false)):
            continue
        if distance == 2 and not _has_ranged_line_of_sight(int(unit.q), int(unit.r), int(enemy.q), int(enemy.r)):
            continue
        target = enemy
        best_distance = distance
    if target.is_empty():
        message = "Рядом нет доступной цели"
        return false
    _attack(unit, target)
    _update_vision()
    _check_victory()
    return true

func can_siege(unit_id: int) -> bool:
    var unit=unit_by_id(unit_id)
    if unit.is_empty() or unit.owner!="player" or unit.type!="warrior" or unit.moves<=0: return false
    for city in cities:
        if city.owner!="player" and _faction(city.owner).get("war",false) and axial_distance(unit.q,unit.r,city.q,city.r)==1:
            return true
    return false

func siege_city(unit_id: int) -> bool:
    if game_over or not can_siege(unit_id):
        return false
    var unit = unit_by_id(unit_id)
    for city in cities:
        if city.owner != "player" and _faction(str(city.owner)).get("war", false) and axial_distance(unit.q, unit.r, city.q, city.r) == 1:
            city.defense = maxi(0, int(city.defense) - 1)
            unit.moves = 0
            if city.defense <= 0:
                var former = _faction(str(city.owner))
                city.owner = "player"
                city.defense = 3
                var tile = get_tile(int(city.q), int(city.r))
                if not tile.is_empty():
                    tile.owner = "player"
                message = "Город " + str(city.name) + " захвачен!"
                if not former.is_empty():
                    former.relation = -100
                _log(message)
                _update_vision()
            else:
                message = "Осада " + str(city.name) + ": оборона " + str(city.defense) + "/3"
                _log(message)
            _check_victory()
            return true
    return false

func can_build_improvement(q: int, r: int, kind: String) -> bool:
    if game_over or kind not in ["farm", "mine"]:
        return false
    var tile = get_tile(q, r)
    if tile.is_empty() or str(tile.get("improvement", "")) != "" or str(tile.terrain) in ["water", "mountain"]:
        return false
    if str(tile.get("owner", "")) not in ["", "player"]:
        return false
    if kind == "farm" and str(tile.terrain) not in ["plains", "forest", "jungle", "marsh", "tundra"]:
        return false
    if kind == "mine" and str(tile.terrain) not in ["hills", "desert", "tundra"]:
        return false
    for city in owned_cities():
        if axial_distance(q, r, city.q, city.r) <= 1:
            return gold >= 12
    return false

func build_improvement(q: int, r: int, kind: String) -> bool:
    if not can_build_improvement(q, r, kind):
        message = "Нужно подходящее место рядом с твоим городом и 12 золота"
        return false
    var tile = get_tile(q, r)
    tile.improvement = kind
    tile.owner = "player"
    gold -= 12
    message = "Построено: " + ("Ферма" if kind == "farm" else "Рудник")
    _log(message)
    return true

func recruit(city_id: int, kind: String) -> bool:
    if game_over or kind not in ["warrior", "scout", "archer", "spearman", "settler"]:
        return false
    var city = {}
    for candidate in cities:
        if candidate.id == city_id and candidate.owner == "player":
            city = candidate
            break
    if city.is_empty():
        return false
    var cost = {"warrior":25,"scout":30,"archer":40,"spearman":42,"settler":60}.get(kind, 0)
    if gold < cost:
        message = "Не хватает золота: " + str(cost)
        return false
    var spawn = _first_free_neighbour(city.q, city.r)
    if spawn.is_empty():
        message = "Нет свободной клетки рядом с городом"
        return false
    gold -= cost
    units.append(_new_unit(kind, "player", spawn.q, spawn.r, 2))
    message = "Новый отряд готов к походу"
    _update_vision()
    _log(message)
    return true

func diplomacy(owner: String, action: String) -> bool:
    if game_over:
        return false
    var faction=_faction(owner)
    if faction.is_empty() or owner=="player": return false
    match action:
        "gift":
            if gold<20 or faction.war: return false
            gold-=20
            faction.relation=mini(100,faction.relation+22)
            message="Дипломатический дар улучшил отношения"
        "trade":
            if gold<15 or faction.war or faction.trade>0 or faction.relation < -5: return false
            gold-=15
            faction.trade=10
            faction.relation=mini(100,faction.relation+8)
            message="Торговый договор заключён на 10 ходов"
        "nonaggression":
            if gold<10 or faction.war or faction.peace>0 or faction.relation < -35: return false
            gold-=10
            faction.peace=10
            faction.relation=mini(100,faction.relation+10)
            message="Договор о ненападении подписан"
        "alliance":
            if faction.war or faction.relation<55 or faction.trade<=0 or faction.peace<=0: return false
            faction.alliance=15
            message="Военный союз заключён на 15 ходов"
        "war":
            if faction.alliance>0: return false
            faction.war=true
            faction.trade=0
            faction.peace=0
            faction.relation=-100
            message="Война объявлена державе " + faction.name
        "peace":
            if not faction.war: return false
            faction.war=false
            faction.relation=-25
            message="Мир восстановлен с державой " + faction.name
        _:
            return false
    _log(message)
    return true

func end_turn() -> void:
    if game_over:
        return
    turn += 1
    var owned = owned_cities()
    var population = 0
    var worked_tiles := {}
    for city in owned:
        population+=city.population
        var city_food := 2
        var city_gold := 3
        var city_science := 3
        var city_culture := 1
        if str(city.owner) == "player":
            city_culture += 1
        match str(city.focus):
            "food":
                city_food += 3
                city_gold -= 1
            "production":
                city_gold += 1
                city_science += 1
            "gold":
                city_gold += 3
                city_science -= 1
            "science":
                city_science += 3
                city_gold -= 1
            "culture":
                city_culture += 3
                city_science -= 1
        food += maxi(0, city_food)
        gold += maxi(0, city_gold)
        science += maxi(0, city_science)
        culture += maxi(0, city_culture)
        if current_season()=="Весна": food+=1
        elif current_season()=="Лето": gold+=1
        elif current_season()=="Осень": culture+=2
        else: science+=1
        for building in city.get("buildings",[]):
            match building:
                "granary": food += 2
                "library": science += 2
                "market": gold += 2
                "monument": culture += 2
                "university": science += 4
        for tile in tiles:
            var tile_key = str(tile.q) + ":" + str(tile.r)
            if axial_distance(city.q,city.r,tile.q,tile.r)<=2 and not worked_tiles.has(tile_key):
                worked_tiles[tile_key] = true
                if str(tile.get("owner", "")) in ["", "player"]:
                    if tile.river: food+=1; gold+=1
                    if tile.wonder!="": gold+=1; science+=1; culture+=1
                    if tile.improvement=="farm": food+=1
                    elif tile.improvement=="mine": gold+=1
        _advance_city_production(city)
    for rival_faction in factions:
        if rival_faction.id == "player": continue
        for rival_city in cities:
            if rival_city.owner == rival_faction.id:
                _advance_city_production(rival_city)
    if population>0 and food>=population*12:
        food-=population*12
        for city in owned:
            city.population=mini(8,city.population+1)
        message="Население твоих городов выросло"
    else:
        message="Ход " + str(turn) + ". Империя развивается"
    if turn%4==0:
        _resolve_world_event()
    for unit in units:
        if unit.owner=="player":
            unit.moves = 2 if unit.type == "scout" else 1
    _update_barbarians()
    _update_rivals()
    _update_rival_military()
    _complete_research()
    _update_vision()
    _check_victory()

func _resolve_world_event() -> void:
    var events_pool=[
        {"id":"harvest","title":"Благодатный урожай","text":"Тёплый сезон принёс богатый урожай. +12 еды.","resource":"food","amount":12},
        {"id":"caravan","title":"Купеческий караван","text":"Купцы пополнили казну. +14 золота.","resource":"gold","amount":14},
        {"id":"stars","title":"Небесные наблюдатели","text":"Астрономы составили новые карты звёзд. +12 науки.","resource":"science","amount":12},
        {"id":"festival","title":"Праздник фонарей","text":"Города объединились в большой праздник. +14 культуры.","resource":"culture","amount":14}
    ]
    var event=events_pool[rng.randi_range(0,events_pool.size()-1)]
    match event.resource:
        "food": food+=event.amount
        "gold": gold+=event.amount
        "science": science+=event.amount
        "culture": culture+=event.amount
    world_event=event.duplicate()
    world_event.turn=turn
    message=event.title + "! " + event.text
    _log(message)

func _complete_research() -> void:
    var tech = current_tech()
    if tech.is_empty() or science < int(tech.cost):
        return
    science -= int(tech.cost)
    technologies.append(str(tech.id))
    message = "Открыта технология «" + str(tech.name) + "»"
    _log(message)
    selected_tech = ""
    var available = available_technologies()
    if not available.is_empty():
        selected_tech = str(available[0].id)

func _update_barbarians() -> void:
    for barbarian in units.duplicate():
        if barbarian.owner != "barbarian":
            continue
        var closest := {}
        var best := 999
        var target_is_city := false
        for player_unit in owned_units():
            var dist = axial_distance(barbarian.q, barbarian.r, player_unit.q, player_unit.r)
            if dist < best:
                best = dist
                closest = player_unit
                target_is_city = false
        # Barbarians must remain a threat even after the player loses every field unit.
        for player_city in owned_cities():
            var city_dist = axial_distance(barbarian.q, barbarian.r, player_city.q, player_city.r)
            if city_dist < best:
                best = city_dist
                closest = player_city
                target_is_city = true
        if closest.is_empty():
            continue
        if best == 1 and target_is_city:
            closest.defense = maxi(0, int(closest.defense) - 1)
            message = "Варвары осаждают город " + str(closest.name)
            _log(message)
            continue
        if best == 1:
            var damage = 1 if not bool(closest.get("fortified", false)) else 0
            if damage > 0:
                closest.hp = maxi(0, int(closest.hp) - damage)
                closest.fortified = false
                if closest.hp <= 0:
                    units.erase(closest)
                    message = "Варвары уничтожили твой отряд"
                    _log(message)
            continue
        var step = _nearest_open_step(barbarian.q, barbarian.r, int(closest.q), int(closest.r))
        if not step.is_empty():
            barbarian.q = step.q
            barbarian.r = step.r

func _nearest_open_step(q: int, r: int, target_q: int, target_r: int) -> Dictionary:
    var best_step={}
    var best=999
    for d in [Vector2i(1,0),Vector2i(1,-1),Vector2i(0,-1),Vector2i(-1,0),Vector2i(-1,1),Vector2i(0,1)]:
        var tq=q+d.x
        var tr=r+d.y
        var tile=get_tile(tq,tr)
        if tile.is_empty() or tile.terrain in ["water","mountain"] or not unit_at(tq,tr).is_empty() or not city_at(tq,tr).is_empty(): continue
        var dist=axial_distance(tq,tr,target_q,target_r)
        if dist<best: best=dist; best_step={"q":tq,"r":tr}
    return best_step

func _update_rivals() -> void:
    for faction in factions:
        if faction.id=="player": continue
        faction.gold += 4 if faction.id == "westmark" else 2
        if faction.trade>0:
            faction.trade-=1
            gold+=2
            science+=1
        if faction.peace>0: faction.peace-=1
        if faction.alliance>0: faction.alliance-=1
        var rival_cities=[]
        for city in cities:
            if city.owner==faction.id: rival_cities.append(city)
        if rival_cities.is_empty(): continue

        # Rival settlers expand their borders and establish new towns.
        var rival_settlers=[]
        for unit in units:
            if unit.owner==faction.id and unit.type=="settler":
                rival_settlers.append(unit)
        for settler in rival_settlers:
            var site = _choose_rival_city_site(faction.id, settler.q, settler.r)
            if not site.is_empty():
                var nearest_city_distance = 999
                for existing_city in cities:
                    nearest_city_distance = mini(nearest_city_distance, axial_distance(settler.q, settler.r, existing_city.q, existing_city.r))
                if axial_distance(settler.q, settler.r, site.q, site.r) <= 1 and nearest_city_distance >= 2 and _can_found_for_owner(str(faction.id), int(settler.q), int(settler.r)):
                    var city_name = faction.name + " " + str(rival_cities.size() + 1)
                    _new_city(str(faction.id), city_name, int(settler.q), int(settler.r))
                    units.erase(settler)
                    rival_cities.append(cities.back())
                    faction.gold += 8
                    _log(faction.name + " основал новый город " + city_name)
                else:
                    var step = _nearest_open_step(settler.q, settler.r, site.q, site.r)
                    if not step.is_empty():
                        settler.q = step.q
                        settler.r = step.r
                        settler.moves = 0

        if rival_cities.size() < 3 and rival_settlers.is_empty() and faction.gold >= 45 and turn % 5 == 0:
            var spawn = _first_free_neighbour(rival_cities[0].q, rival_cities[0].r)
            if not spawn.is_empty():
                faction.gold -= 45
                units.append(_new_unit("settler", faction.id, spawn.q, spawn.r, 2))
                _log(faction.name + " собрал отряд поселенцев")

        var active_settlers := 0
        for rival_unit in owned_units(faction.id):
            if rival_unit.type == "settler": active_settlers += 1
        for rival_city in rival_cities:
            if str(rival_city.production) == "":
                if rival_cities.size() < 3 and active_settlers == 0:
                    rival_city.production = "settler"
                else:
                    rival_city.production = "warrior"

        # Diplomatic pressure rises only when rival settlements approach player borders.
        var nearest_border := 999
        for rival_city in rival_cities:
            for player_city in owned_cities():
                nearest_border = mini(nearest_border, axial_distance(
                    int(rival_city.q), int(rival_city.r), int(player_city.q), int(player_city.r)
                ))
        if faction.aggression >= 55 and nearest_border <= 3 and not faction.war and faction.alliance == 0 and faction.peace == 0 and turn % 3 == 0:
            faction.relation = maxi(-100, int(faction.relation) - 2)
            faction.set("last_action", "Пограничное напряжение растёт")
        if faction.aggression >= 55 and not faction.war and faction.alliance == 0 and faction.peace == 0 and turn % 7 == 0 and faction.relation < -55 and owned_units(str(faction.id)).size() >= 2:
            faction.war = true
            faction.trade = 0
            faction.relation = -100
            message = faction.name + " объявил тебе войну!"
            _log(message)

func _update_rival_military() -> void:
    for faction in factions:
        if faction.id == "player" or not bool(faction.get("war", false)):
            continue
        for enemy_unit in owned_units(str(faction.id)).duplicate():
            if enemy_unit.type not in ["warrior", "archer", "spearman"]:
                continue
            var nearest_unit = {}
            var nearest_unit_distance = 999
            for player_unit in owned_units():
                var unit_distance = axial_distance(enemy_unit.q, enemy_unit.r, player_unit.q, player_unit.r)
                if unit_distance < nearest_unit_distance:
                    nearest_unit_distance = unit_distance
                    nearest_unit = player_unit
            if not nearest_unit.is_empty() and nearest_unit_distance <= 1:
                _attack(enemy_unit, nearest_unit)
                continue

            var nearest_city = {}
            var nearest_city_distance = 999
            for player_city in owned_cities():
                var city_distance = axial_distance(enemy_unit.q, enemy_unit.r, player_city.q, player_city.r)
                if city_distance < nearest_city_distance:
                    nearest_city_distance = city_distance
                    nearest_city = player_city
            if not nearest_city.is_empty() and nearest_city_distance <= 1:
                nearest_city.defense = maxi(0, int(nearest_city.defense) - 1)
                enemy_unit.moves = 0
                message = str(faction.name) + " осаждает город " + str(nearest_city.name)
                if nearest_city.defense <= 0:
                    nearest_city.owner = str(faction.id)
                    var captured_tile = get_tile(int(nearest_city.q), int(nearest_city.r))
                    if not captured_tile.is_empty():
                        captured_tile.owner = str(faction.id)
                    message = str(faction.name) + " захватил город " + str(nearest_city.name)
                _log(message)
                continue

            var target := {}
            var target_distance := 999
            if not nearest_unit.is_empty() and nearest_unit_distance < target_distance:
                target = nearest_unit
                target_distance = nearest_unit_distance
            if not nearest_city.is_empty() and nearest_city_distance < target_distance:
                target = nearest_city
                target_distance = nearest_city_distance
            if not target.is_empty():
                var step = _nearest_open_step(enemy_unit.q, enemy_unit.r, int(target.q), int(target.r))
                if not step.is_empty():
                    enemy_unit.q = step.q
                    enemy_unit.r = step.r

func _can_found_for_owner(owner: String, q: int, r: int) -> bool:
    var tile = get_tile(q, r)
    if tile.is_empty() or str(tile.terrain) in ["water", "mountain"] or not city_at(q, r).is_empty():
        return false
    if str(tile.get("owner", "")) not in ["", owner]:
        return false
    for city in cities:
        if axial_distance(q, r, int(city.q), int(city.r)) < 2:
            return false
    return true

func _choose_rival_city_site(owner: String, from_q: int, from_r: int) -> Dictionary:
    var best := {}
    var best_score := -999
    for tile in tiles:
        if not _can_found_for_owner(owner, int(tile.q), int(tile.r)):
            continue
        if not unit_at(tile.q,tile.r).is_empty() and (tile.q != from_q or tile.r != from_r):
            continue
        var nearest = 999
        for city in cities:
            if city.owner == owner:
                nearest = mini(nearest, axial_distance(tile.q,tile.r,city.q,city.r))
        if nearest < 2 or nearest > 5:
            continue
        var centre_distance = axial_distance(tile.q,tile.r,0,0)
        var score = (5 - abs(nearest - 3)) * 10 - centre_distance * 2
        if tile.river: score += 4
        if tile.resource != "": score += 3
        if tile.terrain in ["plains","hills","forest"]: score += 2
        if score > best_score:
            best_score = score
            best = tile
    return best

func _update_vision(grant_discovery_rewards: bool = true) -> void:
    for tile in tiles: tile.visible=false
    var sources=[]
    for unit in owned_units(): sources.append({"q":unit.q,"r":unit.r})
    for city in owned_cities(): sources.append({"q":city.q,"r":city.r})
    for source in sources:
        for tile in tiles:
            if axial_distance(source.q,source.r,tile.q,tile.r)<= (3 if "compass" in technologies else 2):
                tile.visible=true
                tile.discovered=true
                var wonder_key=str(tile.q)+":"+str(tile.r)
                if tile.wonder!="" and wonder_key not in discovered_wonders:
                    discovered_wonders.append(wonder_key)
                    if grant_discovery_rewards:
                        gold += 5
                        culture += 8
                        message = "Обнаружено чудо природы: " + tile.wonder + " · +5 золота · +8 культуры"
                        _log(message)

func _check_victory() -> void:
    if game_over: return
    var captured=0
    for faction in factions:
        if faction.id=="player": continue
        var capital_found=false
        for city in cities:
            if city.id==faction.capital_id and city.owner=="player": capital_found=true
        if capital_found: captured+=1
    var city_count=owned_cities().size()
    if captured>=2: victory="domination"
    elif "astronomy" in technologies and city_count>=4: victory="science"
    elif culture>=220 and city_count>=3: victory="culture"
    if victory!="":
        game_over=true
        message="Победа достигнута: " + victory
        _log(message)

func _log(text: String) -> void:
    events.push_front({"turn":turn,"text":text})
    if events.size()>80: events.resize(80)

func score() -> int:
    return owned_cities().size()*100 + owned_units().size()*18 + technologies.size()*26 + culture + turn*2

func to_dict() -> Dictionary:
    return {
        "version":2,"radius":radius,"difficulty":difficulty,"seed":seed,"turn":turn,
        "gold":gold,"food":food,"science":science,"culture":culture,"tiles":tiles,
        "cities":cities,"units":units,"factions":factions,"technologies":technologies,
        "selected_tech":selected_tech,"discovered_wonders":discovered_wonders,
        "events":events,"world_event":world_event,"victory":victory,"game_over":game_over,
        "message":message,"next_unit_id":next_unit_id,"next_city_id":next_city_id
    }

func _is_integer_value(value: Variant) -> bool:
    if typeof(value) == TYPE_INT:
        return true
    if typeof(value) == TYPE_FLOAT:
        var numeric := float(value)
        return absf(numeric) < 2147483648.0 and numeric == floorf(numeric)
    return false

func restore(data: Dictionary) -> bool:
    var version = int(data.get("version", 0))
    if version not in [1, 2]:
        return false
    var raw_tiles = data.get("tiles", [])
    var raw_cities = data.get("cities", [])
    var raw_units = data.get("units", [])
    var raw_factions = data.get("factions", [])
    var raw_technologies = data.get("technologies", [])
    if typeof(raw_tiles) != TYPE_ARRAY or typeof(raw_cities) != TYPE_ARRAY:
        return false
    if typeof(raw_units) != TYPE_ARRAY or typeof(raw_factions) != TYPE_ARRAY or typeof(raw_technologies) != TYPE_ARRAY:
        return false
    if raw_tiles.is_empty() or raw_factions.is_empty():
        return false
    for tile in raw_tiles:
        if typeof(tile) != TYPE_DICTIONARY or not tile.has("q") or not tile.has("r") or not tile.has("terrain"):
            return false
    for city in raw_cities:
        if typeof(city) != TYPE_DICTIONARY or not city.has("id") or not city.has("owner") or not city.has("q") or not city.has("r"):
            return false
    for unit in raw_units:
        if typeof(unit) != TYPE_DICTIONARY or not unit.has("id") or not unit.has("owner") or not unit.has("type") or not unit.has("q") or not unit.has("r"):
            return false
    for faction in raw_factions:
        if typeof(faction) != TYPE_DICTIONARY or not faction.has("id"):
            return false

    # Validate the complete candidate save before changing the active campaign.
    # Karajar is accepted only as a legacy v1/v2 owner and is removed below.
    var candidate_radius := clampi(int(data.get("radius", 5)), 3, 6)
    var required_factions := ["player", "westmark", "sylvanor"]
    var faction_ids: Array = []
    for faction_data in raw_factions:
        var faction_id := str(faction_data.get("id", ""))
        if faction_id == "karajar":
            continue
        if faction_id not in required_factions or faction_ids.has(faction_id):
            return false
        if str(faction_data.get("name", "")).strip_edges().is_empty():
            return false
        faction_ids.append(faction_id)
    if faction_ids.size() != required_factions.size():
        return false
    for required_id in required_factions:
        if required_id not in faction_ids:
            return false

    var valid_terrains := ["plains", "forest", "hills", "mountain", "water", "desert", "jungle", "tundra", "marsh"]
    var valid_resources := ["", "wheat", "iron", "horses", "gems", "fish"]
    var valid_improvements := ["", "farm", "mine"]
    var valid_units := ["settler", "warrior", "scout", "archer", "spearman", "barbarian"]
    var valid_buildings := BUILDINGS.map(func(building): return str(building.id))
    var valid_tech_ids := TECHS.map(func(tech): return str(tech.id))
    var seen_tiles := {}
    for tile_data in raw_tiles:
        if not _is_integer_value(tile_data.get("q")) or not _is_integer_value(tile_data.get("r")):
            return false
        var tile_q := int(tile_data.q)
        var tile_r := int(tile_data.r)
        if axial_distance(tile_q, tile_r, 0, 0) > candidate_radius:
            return false
        var tile_key := str(tile_q) + ":" + str(tile_r)
        if seen_tiles.has(tile_key):
            return false
        seen_tiles[tile_key] = true
        if str(tile_data.get("terrain", "")) not in valid_terrains:
            return false
        if str(tile_data.get("resource", "")) not in valid_resources:
            return false
        if str(tile_data.get("improvement", "")) not in valid_improvements:
            return false
        if str(tile_data.get("owner", "")) not in ["", "player", "westmark", "sylvanor", "barbarian", "karajar"]:
            return false
    if seen_tiles.size() != 1 + 3 * candidate_radius * (candidate_radius + 1):
        return false

    var seen_city_ids := {}
    for city_data in raw_cities:
        if not _is_integer_value(city_data.get("id")) or not _is_integer_value(city_data.get("q")) or not _is_integer_value(city_data.get("r")):
            return false
        var city_id := int(city_data.id)
        var city_key := str(int(city_data.q)) + ":" + str(int(city_data.r))
        if city_id <= 0 or seen_city_ids.has(city_id) or not seen_tiles.has(city_key):
            return false
        seen_city_ids[city_id] = true
        if str(city_data.get("owner", "")) not in ["player", "westmark", "sylvanor", "karajar"]:
            return false
        if typeof(city_data.get("buildings", [])) != TYPE_ARRAY:
            return false
        for building_id in city_data.get("buildings", []):
            if str(building_id) not in valid_buildings:
                return false
        if str(city_data.get("focus", "balanced")) not in ["balanced", "food", "production", "gold", "science", "culture"]:
            return false

    var seen_unit_ids := {}
    for unit_data in raw_units:
        if not _is_integer_value(unit_data.get("id")) or not _is_integer_value(unit_data.get("q")) or not _is_integer_value(unit_data.get("r")):
            return false
        var unit_id := int(unit_data.id)
        var unit_key := str(int(unit_data.q)) + ":" + str(int(unit_data.r))
        if unit_id <= 0 or seen_unit_ids.has(unit_id) or not seen_tiles.has(unit_key):
            return false
        seen_unit_ids[unit_id] = true
        if str(unit_data.get("owner", "")) not in ["player", "westmark", "sylvanor", "barbarian", "karajar"]:
            return false
        if str(unit_data.get("type", "")) not in valid_units:
            return false

    var seen_technologies := {}
    for technology_id in raw_technologies:
        var tech_key := str(technology_id)
        if typeof(technology_id) != TYPE_STRING or tech_key not in valid_tech_ids or seen_technologies.has(tech_key):
            return false
        seen_technologies[tech_key] = true
    if str(data.get("victory", "")) not in ["", "domination", "science", "culture"]:
        return false

    var allowed_owners = ["player", "westmark", "sylvanor", "barbarian"]
    var allowed_factions = ["player", "westmark", "sylvanor"]
    radius = candidate_radius
    difficulty = clampi(int(data.get("difficulty", 1)), 0, 2)
    seed = int(data.get("seed", 2026))
    turn = maxi(1, int(data.get("turn", 1)))
    gold = maxi(0, int(data.get("gold", 55)))
    food = maxi(0, int(data.get("food", 0)))
    science = maxi(0, int(data.get("science", 0)))
    culture = maxi(0, int(data.get("culture", 0)))
    tiles = raw_tiles.duplicate(true)
    cities = raw_cities.filter(func(city): return str(city.get("owner", "")) in allowed_factions)
    units = raw_units.filter(func(unit): return str(unit.get("owner", "")) in allowed_owners)
    factions = raw_factions.filter(func(faction): return str(faction.get("id", "")) in allowed_factions)
    technologies = raw_technologies.filter(func(tech_id): return typeof(tech_id) == TYPE_STRING and tech_id in TECHS.map(func(tech): return str(tech.id)))
    if factions.size() != 3:
        return false
    var default_traits = {
        "player":["Гражданское равновесие","+1 культура с каждого города"],
        "westmark":["Купеческие караваны","+4 золота державе каждый ход"],
        "sylvanor":["Лесные мастера","+1 производство в городах у леса"]
    }
    for faction in factions:
        var trait_data = default_traits.get(str(faction.id), ["", ""])
        faction.trait = str(faction.get("trait", trait_data[0]))
        faction.trait_effect = str(faction.get("trait_effect", trait_data[1]))
    for tile in tiles:
        if str(tile.get("owner", "")) not in allowed_owners:
            tile.owner = ""
    for unit in units:
        unit.hp = maxi(1, int(unit.get("hp", 1)))
        unit.moves = clampi(int(unit.get("moves", 0)), 0, 2)
        unit.fortified = bool(unit.get("fortified", false))
    discovered_wonders = data.get("discovered_wonders", [])
    if typeof(discovered_wonders) != TYPE_ARRAY:
        discovered_wonders = []
    events = data.get("events", [])
    if typeof(events) != TYPE_ARRAY:
        events = []
    events = events.slice(0, 80)
    world_event = data.get("world_event", {})
    if typeof(world_event) != TYPE_DICTIONARY:
        world_event = {}
    victory = str(data.get("victory", ""))
    game_over = bool(data.get("game_over", false)) and victory != ""
    message = str(data.get("message", "Кампания загружена"))
    var max_unit_id = 0
    for unit in units:
        max_unit_id = maxi(max_unit_id, int(unit.id))
    var max_city_id = 0
    for city in cities:
        max_city_id = maxi(max_city_id, int(city.id))
        city.population = clampi(int(city.get("population", 1)), 1, 99)
        city.defense = clampi(int(city.get("defense", 3)), 0, 5)
        city.progress = maxi(0, int(city.get("progress", 0)))
        if typeof(city.get("buildings", [])) != TYPE_ARRAY:
            city.buildings = []
    next_unit_id = maxi(int(data.get("next_unit_id", 1)), max_unit_id + 1)
    next_city_id = maxi(int(data.get("next_city_id", 1)), max_city_id + 1)
    var known_research = false
    for tech in TECHS:
        if str(tech.id) == str(data.get("selected_tech", "")) and is_tech_available(str(tech.id)):
            selected_tech = str(tech.id)
            known_research = true
            break
    if not known_research:
        var available = available_technologies()
        selected_tech = str(available[0].id) if not available.is_empty() else ""
    rng.seed = seed
    # Rebuild visibility without paying discovery rewards again during load.
    _update_vision(false)
    return true

func save_campaign() -> bool:
    var target_path = "user://empire-rise-campaign.json"
    var temp_path = target_path + ".tmp"
    var backup_path = target_path + ".bak"
    var file = FileAccess.open(temp_path, FileAccess.WRITE)
    if file == null:
        message = "Не удалось открыть файл сохранения"
        return false
    file.store_string(JSON.stringify(to_dict()))
    file.flush()
    var write_error = file.get_error()
    file.close()
    if write_error != OK:
        DirAccess.remove_absolute(ProjectSettings.globalize_path(temp_path))
        message = "Не удалось записать файл сохранения"
        return false
    var target_absolute = ProjectSettings.globalize_path(target_path)
    var temp_absolute = ProjectSettings.globalize_path(temp_path)
    var backup_absolute = ProjectSettings.globalize_path(backup_path)
    var had_previous = FileAccess.file_exists(target_path)
    if had_previous:
        if FileAccess.file_exists(backup_path):
            DirAccess.remove_absolute(backup_absolute)
        var backup_error = DirAccess.rename_absolute(target_absolute, backup_absolute)
        if backup_error != OK:
            DirAccess.remove_absolute(temp_absolute)
            message = "Не удалось создать резервную копию сохранения"
            return false
    var rename_error = DirAccess.rename_absolute(temp_absolute, target_absolute)
    if rename_error != OK:
        if had_previous:
            DirAccess.rename_absolute(backup_absolute, target_absolute)
        message = "Не удалось завершить сохранение"
        return false
    # Keep one known-good previous save for recovery if the newest file is damaged.
    return true

func load_campaign() -> bool:
    var paths = ["user://empire-rise-campaign.json", "user://empire-rise-campaign.json.bak"]
    for path in paths:
        if not FileAccess.file_exists(path):
            continue
        var file = FileAccess.open(path, FileAccess.READ)
        if file == null:
            continue
        var serialized = file.get_as_text()
        file.close()
        var parser = JSON.new()
        if parser.parse(serialized) != OK:
            continue
        var parsed = parser.data
        if typeof(parsed) == TYPE_DICTIONARY and restore(parsed):
            return true
    return false
