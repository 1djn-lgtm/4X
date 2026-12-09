extends SceneTree

const StateScript = preload("res://scripts/game_state.gd")
const LocalizationScript = preload("res://scripts/localization.gd")
var loc

var failures := 0
var checks := 0

func _initialize() -> void:
    loc = LocalizationScript.new()
    root.add_child(loc)
    call_deferred("_run_tests")

func _check(condition: bool, label: String) -> void:
    checks += 1
    if condition:
        print("PASS: " + label)
    else:
        failures += 1
        push_error("FAIL: " + label)

func _run_tests() -> void:
    var game = StateScript.new()
    game.new_campaign(5, 1, 777)
    _check(game.tiles.size() == 91, "standard world has 91 hexes")
    _check(game.factions.size() == 3, "exactly three civilizations are created")
    _check(game.factions.map(func(faction): return str(faction.id)).has("player") and
        game.factions.map(func(faction): return str(faction.id)).has("westmark") and
        game.factions.map(func(faction): return str(faction.id)).has("sylvanor"),
        "the three playable nations are Aurelia, Westmark and Sylvanor")
    _check(game.units.size() >= 7, "player, two rival civilizations and barbarians are present")
    _check(game.owned_units("westmark").any(func(unit): return unit.type == "settler"),
        "rival civilizations begin with settlers")
    _check(game.current_season() == "Весна", "new campaign starts in spring")
    _check(game.axial_distance(0,0,3,-2) == 3, "axial hex distance is correct")

    var settler = game.unit_by_id(1)
    _check(not settler.is_empty() and settler.type == "settler", "settler exists")
    _check(game.can_found(1), "starting settler can found the capital")
    _check(game.found_city(1), "capital can be founded")
    _check(game.owned_cities().size() == 1, "founded city belongs to player")

    var movable = false
    for tile in game.tiles:
        if game.axial_distance(0,0,tile.q,tile.r) == 1 and game.can_move(2,tile.q,tile.r):
            movable = game.move_unit(2,tile.q,tile.r)
            break
    _check(movable, "warrior can move to an adjacent open hex")

    var farm_target = {}
    for tile in game.tiles:
        if tile.terrain not in ["water","mountain"] and tile.improvement == "" and game.axial_distance(tile.q,tile.r,0,0) == 1:
            farm_target = tile
            break
    game.gold = 100
    _check(not farm_target.is_empty() and game.build_improvement(farm_target.q,farm_target.r,"farm"),
        "farm can be built inside city radius")

    game.gold = 100
    var relation_before = game._faction("westmark").relation
    _check(game.diplomacy("westmark","gift"), "diplomatic gift is accepted")
    _check(game._faction("westmark").relation > relation_before, "diplomatic gift improves relations")

    game.turn = 1
    game.end_turn()
    _check(game.turn == 2 and game.current_season() == "Лето", "turn advances into summer")

    var focus_game = StateScript.new()
    focus_game.new_campaign(5,1,333)
    focus_game._new_city("player","Aurelia",0,0,true)
    var focus_city = focus_game.owned_cities()[0]
    focus_city.focus = "science"
    var before_science = focus_game.science
    focus_game.end_turn()
    _check(focus_game.science - before_science >= 6, "science city focus improves science yield")

    var production_game = StateScript.new()
    production_game.new_campaign(5,1,334)
    var production_city_id = production_game._new_city("player","Workshop",0,0,true)
    var production_city = production_game.cities.back()
    _check(production_game.set_city_production(production_city_id,"monument"), "city accepts monument production")
    production_city.progress = 40
    production_game.end_turn()
    _check("monument" in production_city.get("buildings",[]), "city completes a monument through production")
    production_game.technologies.append("bronze")
    var units_before_queue = production_game.owned_units().size()
    _check(production_game.set_city_production(production_city_id,"warrior"), "city accepts warrior training")
    production_city.progress = 31
    production_game.end_turn()
    _check(production_game.owned_units().size() == units_before_queue + 1, "production queue creates a warrior unit")

    var rival_game = StateScript.new()
    rival_game.new_campaign(5,1,444)
    var rival_settler = rival_game.owned_units("westmark").filter(func(unit): return unit.type == "settler")
    _check(not rival_settler.is_empty(), "rival settler is available for expansion")
    var rival_start = Vector2i(rival_settler[0].q, rival_settler[0].r)
    rival_game._update_rivals()
    _check(Vector2i(rival_settler[0].q, rival_settler[0].r) != rival_start or rival_game.owned_cities("westmark").size() > 1,
        "rival settler evaluates and begins moving toward a city site")

    var saved = game.to_dict()
    var restored = StateScript.new()
    _check(restored.restore(saved), "campaign save restores")
    _check(restored.tiles.size() == game.tiles.size(), "restored map size is preserved")
    _check(restored.cities.size() == game.cities.size(), "restored cities are preserved")

    var domination = StateScript.new()
    domination.new_campaign(5,1,99)
    var rival_capitals: Array = []
    for faction in domination.factions:
        if faction.id != "player":
            for city in domination.cities:
                if city.id == faction.capital_id:
                    rival_capitals.append(city)
    rival_capitals[0].owner = "player"
    domination._check_victory()
    _check(not domination.game_over, "one captured capital is not enough")
    rival_capitals[1].owner = "player"
    domination._check_victory()
    _check(domination.victory == "domination", "domination victory needs two capitals")

    var science = StateScript.new()
    science.new_campaign(5,1,100)
    science._new_city("player","Capital",0,0)
    for point in [Vector2i(2,2),Vector2i(-2,2),Vector2i(2,-2)]:
        science._new_city("player","Science " + str(science.cities.size()),point.x,point.y)
    science.technologies.append("astronomy")
    science._check_victory()
    _check(science.victory == "science", "science victory requires astronomy and four cities")

    var culture = StateScript.new()
    culture.new_campaign(5,1,101)
    culture._new_city("player","Capital",0,0)
    culture._new_city("player","Culture One",2,1)
    culture._new_city("player","Culture Two",3,0)
    culture.culture = 220
    culture._check_victory()
    _check(culture.victory == "culture", "culture victory needs 220 culture and three cities")

    var research_game = StateScript.new()
    research_game.new_campaign(5, 1, 909)
    _check(research_game.is_tech_available("agriculture"), "first technology is available at start")
    _check(not research_game.is_tech_available("astronomy"), "late technology is locked behind prerequisites")
    _check(not research_game.choose_research("astronomy"), "player cannot skip the technology tree")
    research_game.technologies.append("agriculture")
    _check(research_game.is_tech_available("pottery") and research_game.is_tech_available("wheel"),
        "agriculture unlocks pottery and the wheel")
    _check(not research_game.is_tech_available("writing"), "writing remains locked until pottery")

    var combat_game = StateScript.new()
    combat_game.new_campaign(5, 1, 910)
    var target_barbarian = combat_game.unit_at(0, -combat_game.radius)
    target_barbarian.q = 1
    target_barbarian.r = 0
    target_barbarian.hp = 1
    _check(combat_game.can_move(2, 1, 0), "military unit can engage an adjacent barbarian")
    _check(combat_game.move_unit(2, 1, 0), "attack through movement resolves")
    _check(combat_game.unit_by_id(2).q == 1 and combat_game.unit_by_id(2).r == 0 and
        combat_game.unit_at(1, 0, "barbarian").is_empty(),
        "victorious attacker occupies the cleared enemy hex")

    var siege_game = StateScript.new()
    siege_game.new_campaign(5, 1, 915)
    var westmark = siege_game._faction("westmark")
    westmark.war = true
    var westmark_capital = siege_game.cities.filter(func(city): return city.owner == "westmark" and city.capital)[0]
    var siege_warrior = siege_game.unit_by_id(2)
    siege_warrior.q = int(westmark_capital.q) - 1
    siege_warrior.r = int(westmark_capital.r)
    westmark_capital.defense = 1
    _check(siege_game.can_siege(2), "warrior can besiege a capital while at war")
    _check(siege_game.siege_city(2) and westmark_capital.owner == "player",
        "siege captures a city when its defenses reach zero")

    var build_game = StateScript.new()
    build_game.new_campaign(5, 1, 911)
    build_game._new_city("player", "Test Capital", 0, 0, true)
    build_game.gold = 50
    _check(build_game.can_build_improvement(0, 1, "farm"), "farm placement is valid on nearby plains")
    _check(not build_game.can_build_improvement(0, 1, "mine"), "mine cannot be placed on plains")
    _check(not build_game.build_improvement(0, 1, "road"), "unknown improvements are rejected")

    var ai_war_game = StateScript.new()
    ai_war_game.new_campaign(5, 1, 912)
    ai_war_game._faction("westmark").war = true
    var player_target = ai_war_game.unit_by_id(1)
    player_target.q = 0
    player_target.r = 0
    ai_war_game.units.erase(ai_war_game.unit_by_id(2))
    var rival_warrior = ai_war_game.owned_units("westmark").filter(func(unit): return unit.type == "warrior")[0]
    rival_warrior.q = 1
    rival_warrior.r = 0
    var player_hp_before = player_target.hp
    ai_war_game._update_rival_military()
    _check(player_target.hp < player_hp_before, "rival army attacks when war is active")

    var legacy_game = StateScript.new()
    legacy_game.new_campaign(5, 1, 913)
    legacy_game._new_city("karajar", "Legacy city", 0, 3, true)
    legacy_game.units.append(legacy_game._new_unit("warrior", "karajar", 0, 2, 2))
    var legacy_save = legacy_game.to_dict()
    legacy_save.version = 1
    legacy_save.factions.append({"id":"karajar","name":"Кара-Джар","title":"Old nation","capital_id":-1})
    var migrated_game = StateScript.new()
    _check(migrated_game.restore(legacy_save), "legacy four-nation save migrates successfully")
    _check(migrated_game.factions.size() == 3 and migrated_game.owned_cities("karajar").is_empty() and
        migrated_game.owned_units("karajar").is_empty(),
        "legacy save removes the retired fourth nation and its units")
    _check(migrated_game._faction("player").get("trait", "") == "Гражданское равновесие" and
        migrated_game._faction("sylvanor").get("trait_effect", "") == "+1 производство в городах у леса",
        "legacy saves receive the new nation trait metadata")

    var save_game = StateScript.new()
    save_game.new_campaign(5, 1, 914)
    _check(save_game.save_campaign(), "campaign saves successfully using temporary file")
    save_game.gold += 10
    _check(save_game.save_campaign(), "existing save is replaced safely with a backup")
    var saved_file_exists = FileAccess.file_exists("user://empire-rise-campaign.json")
    var saved_file = FileAccess.open("user://empire-rise-campaign.json", FileAccess.READ) if saved_file_exists else null
    var saved_text = saved_file.get_as_text() if saved_file != null else ""
    if saved_file != null:
        saved_file.close()
    var saved_payload = JSON.parse_string(saved_text)
    _check(saved_file_exists and typeof(saved_payload) == TYPE_DICTIONARY,
        "campaign save exists and contains valid JSON")
    var direct_loaded = StateScript.new()
    var direct_restore_ok = typeof(saved_payload) == TYPE_DICTIONARY and direct_loaded.restore(saved_payload)
    _check(direct_restore_ok and direct_loaded.gold == save_game.gold,
        "serialized campaign restores with the expected treasury")
    var save_loaded = StateScript.new()
    var load_ok = save_loaded.load_campaign()
    _check(load_ok and save_loaded.gold == save_game.gold,
        "saved campaign can be loaded after replacement")
    var current_save = FileAccess.open("user://empire-rise-campaign.json", FileAccess.WRITE)
    if current_save != null:
        current_save.store_string("{corrupted save")
        current_save.close()
    var recovered_backup = StateScript.new()
    var backup_recovered = recovered_backup.load_campaign()
    _check(backup_recovered and recovered_backup.gold == save_game.gold - 10,
        "damaged current save recovers from the previous backup")

    # A hostile neutral army must attack cities even when no player field unit survives.
    var barbarian_city_game = StateScript.new()
    barbarian_city_game.new_campaign(5, 1, 916)
    barbarian_city_game._new_city("player", "Пограничная столица", 0, 0, true)
    var raiders = barbarian_city_game.units.filter(func(unit): return unit.owner == "barbarian")
    barbarian_city_game.units = raiders
    var city_raider = barbarian_city_game.units[0]
    city_raider.q = 1
    city_raider.r = 0
    var raided_city = barbarian_city_game.city_at(0, 0)
    var defense_before_raid = raided_city.defense
    barbarian_city_game._update_barbarians()
    _check(raided_city.defense == defense_before_raid - 1,
        "barbarians raid an exposed city after player units are lost")

    # Border contact now affects diplomacy and can lead a hostile AI to declare war.
    var border_game = StateScript.new()
    border_game.new_campaign(5, 1, 917)
    border_game._new_city("player", "Пограничный форпост", -3, 0, false)
    var woodland_rival = border_game._faction("sylvanor")
    woodland_rival.aggression = 60
    woodland_rival.relation = 0
    border_game.turn = 6
    border_game._update_rivals()
    _check(woodland_rival.relation == -2,
        "rival relations deteriorate when settlements approach the player border")
    woodland_rival.relation = -56
    border_game.turn = 7
    border_game.units.append(border_game._new_unit("warrior", "sylvanor", -4, 1, 2))
    border_game._update_rivals()
    _check(woodland_rival.war,
        "hostile rival declares war after relations collapse and mobilization threshold is met")

    # Invalid data must be rejected before the active in-memory campaign is mutated.
    var atomic_game = StateScript.new()
    atomic_game.new_campaign(4, 1, 918)
    var atomic_turn_before = atomic_game.turn
    var atomic_gold_before = atomic_game.gold
    var invalid_payload = atomic_game.to_dict().duplicate(true)
    invalid_payload.tiles[0].terrain = "lava"
    _check(not atomic_game.restore(invalid_payload),
        "save loader rejects unknown terrain values")
    _check(atomic_game.turn == atomic_turn_before and atomic_game.gold == atomic_gold_before and
        atomic_game.tiles[0].terrain != "lava",
        "rejected save leaves the active campaign unchanged")

    loc.language = "en"
    _check(loc.translate("ДИПЛОМАТИЯ") == "DIPLOMACY", "English localization resolves")
    loc.language = "es"
    _check(loc.translate("ДИПЛОМАТИЯ") == "DIPLOMACIA", "Spanish localization resolves")
    loc.language = "ru"
    _check(loc.translate("ДИПЛОМАТИЯ") == "ДИПЛОМАТИЯ", "Russian localization stays original")

    print("GODOT_TESTS: " + str(checks) + " checks, " + str(failures) + " failures")
    quit(1 if failures > 0 else 0)
