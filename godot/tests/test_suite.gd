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
    _check(game.factions.size() == 4, "four civilizations are created")
    _check(game.units.size() >= 8, "player, rival and barbarian units are present")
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

    loc.language = "en"
    _check(loc.translate("ДИПЛОМАТИЯ") == "DIPLOMACY", "English localization resolves")
    loc.language = "es"
    _check(loc.translate("ДИПЛОМАТИЯ") == "DIPLOMACIA", "Spanish localization resolves")
    loc.language = "ru"
    _check(loc.translate("ДИПЛОМАТИЯ") == "ДИПЛОМАТИЯ", "Russian localization stays original")

    print("GODOT_TESTS: " + str(checks) + " checks, " + str(failures) + " failures")
    quit(1 if failures > 0 else 0)
