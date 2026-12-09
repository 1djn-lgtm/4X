extends Control

const StateScript = preload("res://scripts/game_state.gd")
const Map2DScript = preload("res://scripts/hex_map_2d.gd")
const Map3DScript = preload("res://scripts/hex_map_3d.gd")

const BG := Color("#101a20")
const PANEL := Color("#1b2a31")
const PANEL_ALT := Color("#22363a")
const GOLD := Color("#d9b36b")
const TEXT := Color("#f0e8d5")
const MUTED := Color("#9badab")
const GREEN := Color("#315d4a")
const RED := Color("#8f4e3f")
const TERRAIN_RU := {
    "plains":"Равнина","forest":"Лес","hills":"Холмы","mountain":"Горы",
    "water":"Вода","desert":"Пустыня","jungle":"Джунгли","tundra":"Тундра","marsh":"Болото"
}
const RESOURCE_RU := {
    "wheat":"Зерно","iron":"Железо","horses":"Кони","gems":"Самоцветы","fish":"Рыба"
}
const CITY_FOCUS := [
    {"id":"balanced","name":"Сбалансировано"},
    {"id":"food","name":"Еда"},
    {"id":"production","name":"Производство"},
    {"id":"gold","name":"Золото"},
    {"id":"science","name":"Наука"},
    {"id":"culture","name":"Культура"}
]

var game
var selected_hex := Vector2i.ZERO
var selected_unit_id := 1
var selected_city_id := -1
var move_mode := false
var view_mode := "2D"
var quality_mode := "medium"
var pixel_art := false
var active_tab := "map"
var victory_dialog_shown := false

var viewport_container: SubViewportContainer
var map_viewport: SubViewport
var map_renderer: Node
var right_content: VBoxContainer
var resource_labels: Dictionary = {}
var turn_label: Label
var message_label: Label
var score_label: Label
var mode_picker: OptionButton
var quality_picker: OptionButton
var language_picker: OptionButton
var pixel_toggle: CheckButton
var end_turn_button: Button
var current_detail_label: Label

func _ready() -> void:
    game = StateScript.new()
    if not game.load_campaign():
        game.new_campaign(5, 1, int(Time.get_unix_time_from_system()) % 2000000000)
        game.save_campaign()
    var first_unit = game.owned_units("player")
    if not first_unit.is_empty():
        selected_unit_id = first_unit[0].id
        selected_hex = Vector2i(first_unit[0].q, first_unit[0].r)
    _build_interface()
    _create_map_view()
    _refresh_all()

func _build_interface() -> void:
    set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    _set_panel_style(self, BG, Color("#314b4c"), 0)

    var outer = VBoxContainer.new()
    outer.add_theme_constant_override("separation", 6)
    outer.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    outer.add_theme_constant_override("margin_left", 10)
    outer.add_theme_constant_override("margin_right", 10)
    outer.add_theme_constant_override("margin_top", 8)
    outer.add_theme_constant_override("margin_bottom", 8)
    add_child(outer)

    var header = PanelContainer.new()
    header.custom_minimum_size.y = 72
    _set_panel_style(header, PANEL, Color("#3d5a58"), 12)
    outer.add_child(header)
    var head_row = HBoxContainer.new()
    head_row.add_theme_constant_override("separation", 12)
    header.add_child(head_row)

    var brand = VBoxContainer.new()
    brand.custom_minimum_size.x = 158
    brand.add_theme_constant_override("separation", 0)
    head_row.add_child(brand)
    brand.add_child(_label("EMPIRE: RISE", 17, GOLD, true))
    brand.add_child(_label("ATLAS STRATEGY", 9, MUTED, true))

    var stats = HBoxContainer.new()
    stats.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    stats.add_theme_constant_override("separation", 8)
    head_row.add_child(stats)
    for entry in [["gold","◈","ЗОЛОТО"],["food","◆","ЕДА"],["science","✦","НАУКА"],["culture","❧","КУЛЬТУРА"]]:
        var card = PanelContainer.new()
        card.size_flags_horizontal = Control.SIZE_EXPAND_FILL
        _set_panel_style(card, PANEL_ALT, Color("#354c49"), 8)
        stats.add_child(card)
        var row = HBoxContainer.new()
        row.add_theme_constant_override("separation", 5)
        card.add_child(row)
        row.add_child(_label(entry[1], 17, GOLD, true))
        var values = VBoxContainer.new()
        values.add_theme_constant_override("separation", 0)
        row.add_child(values)
        values.add_child(_label(entry[2], 8, MUTED, true))
        var value_label = _label("0", 15, TEXT, true)
        values.add_child(value_label)
        resource_labels[entry[0]] = value_label

    var control_box = VBoxContainer.new()
    control_box.custom_minimum_size.x = 326
    control_box.add_theme_constant_override("separation", 3)
    head_row.add_child(control_box)
    var controls = HBoxContainer.new()
    controls.add_theme_constant_override("separation", 4)
    control_box.add_child(controls)
    mode_picker = OptionButton.new()
    for item in ["2D", "2.5D", "3D"]:
        mode_picker.add_item(item)
    mode_picker.selected = 0
    mode_picker.custom_minimum_size.x = 88
    mode_picker.item_selected.connect(_on_mode_changed)
    controls.add_child(mode_picker)

    quality_picker = OptionButton.new()
    for item in ["Низкое","Среднее","Высокое"]:
        quality_picker.add_item(Loc.translate(item))
    quality_picker.selected = 1
    quality_picker.custom_minimum_size.x = 94
    quality_picker.item_selected.connect(_on_quality_changed)
    controls.add_child(quality_picker)

    pixel_toggle = CheckButton.new()
    pixel_toggle.text = "PIXEL"
    pixel_toggle.button_pressed = pixel_art
    pixel_toggle.toggled.connect(_on_pixel_toggled)
    controls.add_child(pixel_toggle)

    language_picker = OptionButton.new()
    language_picker.add_item("RU")
    language_picker.add_item("EN")
    language_picker.add_item("ES")
    language_picker.selected = ["ru","en","es"].find(Loc.language)
    language_picker.custom_minimum_size.x = 60
    language_picker.item_selected.connect(_on_language_changed)
    controls.add_child(language_picker)

    turn_label = _label("ХОД 1 · ВЕСНА", 10, GOLD, true)
    turn_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_RIGHT
    control_box.add_child(turn_label)

    var save_actions = HBoxContainer.new()
    save_actions.add_theme_constant_override("separation", 6)
    control_box.add_child(save_actions)
    var save_button = _button("СОХРАНИТЬ", false)
    save_button.custom_minimum_size.y = 26
    save_button.pressed.connect(_save_campaign)
    save_actions.add_child(save_button)
    var new_button = _button("НОВАЯ ПАРТИЯ", false)
    new_button.custom_minimum_size.y = 26
    new_button.pressed.connect(_confirm_new_campaign)
    save_actions.add_child(new_button)

    var main_row = HBoxContainer.new()
    main_row.size_flags_vertical = Control.SIZE_EXPAND_FILL
    main_row.add_theme_constant_override("separation", 8)
    outer.add_child(main_row)

    viewport_container = SubViewportContainer.new()
    viewport_container.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    viewport_container.size_flags_vertical = Control.SIZE_EXPAND_FILL
    viewport_container.custom_minimum_size = Vector2(310, 180)
    viewport_container.stretch = true
    viewport_container.mouse_filter = Control.MOUSE_FILTER_STOP
    viewport_container.gui_input.connect(_on_map_input)
    main_row.add_child(viewport_container)

    map_viewport = SubViewport.new()
    map_viewport.size = Vector2i(850, 620)
    map_viewport.render_target_update_mode = SubViewport.UPDATE_ALWAYS
    map_viewport.handle_input_locally = false
    viewport_container.add_child(map_viewport)

    var side = PanelContainer.new()
    side.custom_minimum_size.x = 270
    side.size_flags_vertical = Control.SIZE_EXPAND_FILL
    _set_panel_style(side, PANEL, Color("#3d5a58"), 12)
    main_row.add_child(side)
    var side_box = VBoxContainer.new()
    side_box.add_theme_constant_override("separation", 6)
    side.add_child(side_box)

    var tabs = GridContainer.new()
    tabs.columns = 3
    tabs.add_theme_constant_override("h_separation", 4)
    tabs.add_theme_constant_override("v_separation", 4)
    side_box.add_child(tabs)
    for tab in [
        ["map","КАРТА"],["cities","ГОРОДА"],["research","НАУКА"],
        ["diplomacy","ДИПЛОМАТИЯ"],["journal","ЛЕТОПИСЬ"]
    ]:
        var button = _button(tab[1], false)
        button.custom_minimum_size.y = 34
        button.pressed.connect(_on_tab_pressed.bind(tab[0]))
        tabs.add_child(button)

    var separator = HSeparator.new()
    side_box.add_child(separator)
    var scroll = ScrollContainer.new()
    scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
    scroll.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    side_box.add_child(scroll)
    right_content = VBoxContainer.new()
    right_content.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    right_content.add_theme_constant_override("separation", 8)
    scroll.add_child(right_content)

    var footer = PanelContainer.new()
    footer.custom_minimum_size.y = 50
    _set_panel_style(footer, PANEL, Color("#3d5a58"), 10)
    outer.add_child(footer)
    var footer_row = HBoxContainer.new()
    footer_row.add_theme_constant_override("separation", 12)
    footer.add_child(footer_row)
    message_label = _label("Экспедиция Аурелии отправилась к новым берегам.", 11, TEXT)
    message_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    footer_row.add_child(message_label)
    score_label = _label("ОЧКИ 0", 11, GOLD, true)
    footer_row.add_child(score_label)
    end_turn_button = _button("ЗАВЕРШИТЬ ХОД  ›", true)
    end_turn_button.custom_minimum_size = Vector2(186, 42)
    end_turn_button.pressed.connect(_on_end_turn)
    footer_row.add_child(end_turn_button)

func _create_map_view() -> void:
    for child in map_viewport.get_children():
        map_viewport.remove_child(child)
        child.queue_free()
    if view_mode == "2D":
        map_renderer = Map2DScript.new()
        map_viewport.add_child(map_renderer)
        map_renderer.configure(game, selected_hex, Rect2(Vector2.ZERO, Vector2(map_viewport.size)), pixel_art)
    else:
        map_renderer = Map3DScript.new()
        map_viewport.add_child(map_renderer)
        map_renderer.set_campaign(game, selected_hex, view_mode, quality_mode)

func _sync_map_view() -> void:
    if map_renderer == null: return
    viewport_container.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST if pixel_art else CanvasItem.TEXTURE_FILTER_LINEAR
    if view_mode == "2D":
        map_renderer.configure(game, selected_hex, Rect2(Vector2.ZERO, Vector2(map_viewport.size)), pixel_art)
    else:
        map_renderer.rebuild(game, selected_hex)

func _notification(what: int) -> void:
    if what == NOTIFICATION_RESIZED and is_inside_tree():
        call_deferred("_resize_map_viewport")

func _resize_map_viewport() -> void:
    if viewport_container == null or map_viewport == null: return
    var scale_factor := 0.42 if pixel_art else 1.0
    var new_size = Vector2i(
        maxi(1, int(viewport_container.size.x * scale_factor)),
        maxi(1, int(viewport_container.size.y * scale_factor))
    )
    viewport_container.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST if pixel_art else CanvasItem.TEXTURE_FILTER_LINEAR
    if map_viewport.size != new_size:
        map_viewport.size = new_size
        _sync_map_view()

func _refresh_all() -> void:
    _refresh_header()
    _refresh_side_panel()
    _sync_map_view()
    if game.game_over and not victory_dialog_shown:
        victory_dialog_shown = true
        call_deferred("_show_victory_dialog")

func _refresh_header() -> void:
    resource_labels.gold.text = _number(game.gold)
    resource_labels.food.text = _number(game.food)
    resource_labels.science.text = _number(game.science)
    resource_labels.culture.text = _number(game.culture)
    turn_label.text = Loc.translate("ХОД") + " " + str(game.turn) + " · " + Loc.translate(game.current_season()).to_upper()
    message_label.text = Loc.translate(game.message)
    score_label.text = Loc.translate("ОЧКИ") + " " + str(game.score())
    end_turn_button.text = Loc.translate("ИМПЕРИЯ ПРОЦВЕТАЕТ") if game.game_over else Loc.translate("ЗАВЕРШИТЬ ХОД  ›")
    end_turn_button.disabled = game.game_over

func _refresh_side_panel() -> void:
    for child in right_content.get_children():
        right_content.remove_child(child)
        child.queue_free()
    match active_tab:
        "cities": _show_cities()
        "research": _show_research()
        "diplomacy": _show_diplomacy()
        "journal": _show_journal()
        _: _show_selection()

func _show_selection() -> void:
    _section("ВЫБРАННАЯ КЛЕТКА")
    var unit = game.unit_by_id(selected_unit_id)
    var city = game.city_at(selected_hex.x, selected_hex.y)
    var tile = game.get_tile(selected_hex.x, selected_hex.y)
    var unit_on_selected_hex = not unit.is_empty() and int(unit.q) == selected_hex.x and int(unit.r) == selected_hex.y
    var title := "Неизведанная территория"
    var description := "Отправь отряд, чтобы открыть эту часть карты"
    if unit_on_selected_hex:
        title = {
            "settler":"Поселенец","warrior":"Воин","scout":"Разведчик",
            "archer":"Лучник","spearman":"Копейщик","barbarian":"Варвары"
        }.get(str(unit.type), "Отряд")
        description = "Здоровье: " + str(unit.hp)
        if unit.owner == "player":
            description += " · Ходы: " + str(unit.moves)
        else:
            var faction = game._faction(str(unit.owner))
            description += " · " + str(faction.get("name", "Вражеский отряд"))
    elif not city.is_empty():
        title = str(city.name)
        description = "Население: " + str(city.population) + " · Оборона: " + str(city.defense)
        if city.owner != "player":
            var owner = game._faction(str(city.owner))
            description += " · " + str(owner.get("name", "Чужая держава"))
    elif not tile.is_empty():
        title = Loc.translate(TERRAIN_RU.get(str(tile.terrain), str(tile.terrain)))
        description = "Река" if tile.river else "Открой соседние клетки и развивай земли"
        if str(tile.wonder) != "": description += " · " + Loc.translate(str(tile.wonder))
        if str(tile.resource) != "": description += " · " + Loc.translate(RESOURCE_RU.get(str(tile.resource), str(tile.resource)))
        if str(tile.improvement) != "": description += " · " + ("Ферма" if tile.improvement == "farm" else "Рудник")
    _section(title)
    _muted(description)
    _muted("ЦЕЛИ КАМПАНИИ")
    _muted("Доминирование: " + str(_captured_capitals()) + "/2")
    _muted("Наука: " + ("✓" if "astronomy" in game.technologies else str(game.technologies.size()) + "/15") + " · " + str(game.owned_cities().size()) + "/4 города")
    _muted("Культура: " + str(mini(game.culture,220)) + "/220 · " + str(game.owned_cities().size()) + "/3 города")
    right_content.add_child(HSeparator.new())
    var own_unit = unit_on_selected_hex and unit.owner == "player"
    if own_unit:
        if unit.type == "settler":
            _action_button("ОСНОВАТЬ ГОРОД", "found", game.can_found(unit.id))
        elif unit.type != "scout":
            _action_button("ОСАДИТЬ ГОРОД", "siege", game.can_siege(unit.id))
            _action_button("АТАКОВАТЬ", "attack", game.can_attack_nearby(unit.id))
        _action_button("ПЕРЕМЕСТИТЬ", "move", unit.moves > 0)
        _action_button("УКРЕПИТЬСЯ", "fortify", unit.moves > 0)
    elif not city.is_empty() and city.owner == "player":
        _muted("ПРОИЗВОДСТВО · " + str(city.production if city.production != "" else "Очередь пуста"))
        _action_button("ОЧЕРЕДЬ: ВОИН", "queue_warrior", city.production != "warrior")
        _action_button("ОЧЕРЕДЬ: РАЗВЕДЧИК", "queue_scout", city.production != "scout")
        _action_button("ОЧЕРЕДЬ: ЛУЧНИК", "queue_archer", city.production != "archer")
        _action_button("ОЧЕРЕДЬ: КОПЕЙЩИК", "queue_spearman", city.production != "spearman")
        _action_button("ОЧЕРЕДЬ: ПОСЕЛЕНЕЦ", "queue_settler", city.production != "settler")
    elif not tile.is_empty() and tile.discovered:
        _action_button("ПОСТРОИТЬ ФЕРМУ · 12 ◈", "farm", game.can_build_improvement(selected_hex.x, selected_hex.y, "farm"))
        _action_button("ПОСТРОИТЬ РУДНИК · 12 ◈", "mine", game.can_build_improvement(selected_hex.x, selected_hex.y, "mine"))
    if move_mode:
        _action_button("ОТМЕНИТЬ ПЕРЕМЕЩЕНИЕ", "cancel_move", true)

func _show_cities() -> void:
    _section("ГОРОДА АУРЕЛИИ")
    var cities = game.owned_cities()
    if cities.is_empty():
        _muted("Сначала основай первую столицу.")
    for city in cities:
        _section(city.name + (" · СТОЛИЦА" if city.capital else ""))
        _muted("Население " + str(city.population) + " · Оборона " + str(city.defense))
        var focus = OptionButton.new()
        var current_focus := 0
        for index in range(CITY_FOCUS.size()):
            focus.add_item(Loc.translate(CITY_FOCUS[index].name))
            if CITY_FOCUS[index].id == city.focus:
                current_focus = index
        focus.select(current_focus)
        var city_id = city.id
        focus.item_selected.connect(func(index: int):
            for target_city in game.cities:
                if target_city.id == city_id:
                    target_city.focus = CITY_FOCUS[index].id
            game.save_campaign()
            _refresh_all()
        )
        right_content.add_child(focus)
        _muted("Очередь производства")
        var production = OptionButton.new()
        production.add_item("Без очереди")
        production.set_item_metadata(0, "")
        var selected_order := 0
        for order in game.production_orders(city_id):
            production.add_item(Loc.translate(str(order.name)) + " · " + str(order.cost))
            production.set_item_metadata(production.item_count - 1, str(order.id))
            if str(order.id) == str(city.production):
                selected_order = production.item_count - 1
        production.select(selected_order)
        production.item_selected.connect(func(index: int, target_city_id: int = city_id, picker: OptionButton = production):
            var order_id = str(picker.get_item_metadata(index))
            if order_id.is_empty():
                for target_city in game.cities:
                    if target_city.id == target_city_id:
                        target_city.production = ""
                        target_city.progress = 0
            else:
                game.set_city_production(target_city_id, order_id)
            game.save_campaign()
            _refresh_all()
        )
        right_content.add_child(production)
        if str(city.production) != "":
            var current = game._production_order(str(city.production))
            if not current.is_empty():
                _muted("Прогресс: " + str(city.progress) + " / " + str(current.cost))

func _show_research() -> void:
    _section("АКАДЕМИЯ НАУК")
    var current = game.current_tech()
    if current.is_empty():
        _muted("Все технологии открыты.")
    else:
        _section(str(current.name))
        _muted(str(current.era) + " · " + str(game.science) + " / " + str(current.cost) + " науки")
    _muted("Открывай технологии последовательно: часть знаний требует предварительных исследований.")
    for tech in StateScript.TECHS:
        if tech.id in game.technologies:
            continue
        var available = game.is_tech_available(str(tech.id))
        var btn = _button(str(tech.name) + " · " + str(tech.cost), tech.id == game.selected_tech)
        btn.disabled = not available or game.game_over
        btn.pressed.connect(func(tech_id: String = str(tech.id)):
            game.choose_research(tech_id)
            game.save_campaign()
            _refresh_all()
        )
        right_content.add_child(btn)

func _show_diplomacy() -> void:
    _section("ДИПЛОМАТИЧЕСКИЙ СОВЕТ")
    var player_faction = game._faction("player")
    if not player_faction.is_empty():
        _section(str(player_faction.name) + " · " + Loc.translate("ТВОЯ НАЦИЯ"))
        _muted(Loc.translate(str(player_faction.trait)) + ": " + Loc.translate(str(player_faction.trait_effect)))
    for faction in game.factions:
        if faction.id == "player": continue
        _section(str(faction.name))
        _muted(str(faction.title) + " · " + str(faction.relation) + "/100")
        _muted(Loc.translate(str(faction.trait)) + ": " + Loc.translate(str(faction.trait_effect)))
        _muted("Война" if faction.war else ("Союз" if faction.alliance > 0 else "Мир"))
        var offers = [
            ["ПОДАРОК · 20 ◈","gift"],
            ["ТОРГОВЛЯ · 15 ◈","trade"],
            ["НЕНАПАДЕНИЕ · 10 ◈","nonaggression"],
            ["СОЮЗ","alliance"]
        ]
        offers.append(["ПРЕДЛОЖИТЬ МИР","peace"] if faction.war else ["ОБЪЯВИТЬ ВОЙНУ","war"])
        for item in offers:
            var button = _button(item[0], false)
            button.pressed.connect(func(owner: String = faction.id, action: String = item[1]):
                var success = game.diplomacy(owner, action)
                if not success: game.message = "Предложение не может быть выполнено сейчас"
                game.save_campaign()
                _refresh_all()
            )
            right_content.add_child(button)

func _show_journal() -> void:
    _section("ЛЕТОПИСЬ И ЦЕЛИ")
    _muted("Ход " + str(game.turn) + " · " + Loc.translate(game.current_era()))
    _muted("Очки империи: " + str(game.score()))
    _section("УПРАВЛЕНИЕ")
    _muted("ЛКМ / касание: выбрать гекс")
    _muted("N: завершить ход")
    _muted("Ctrl+S: сохранить кампанию")
    _muted("Esc: пауза или отмена перемещения")
    _section("ТРИ ПУТИ К ПОБЕДЕ")
    _muted("Доминирование · " + str(_captured_capitals()) + "/2 столицы")
    _muted("Наука · " + ("Астрономия открыта" if "astronomy" in game.technologies else "Астрономия не изучена") + " · " + str(game.owned_cities().size()) + "/4 города")
    _muted("Культура · " + str(game.culture) + "/220 · " + str(game.owned_cities().size()) + "/3 города")
    for entry in game.events:
        _muted("ХОД " + str(entry.turn) + " · " + Loc.translate(str(entry.text)))

func _captured_capitals() -> int:
    var count := 0
    for faction in game.factions:
        if faction.id == "player": continue
        for city in game.cities:
            if city.id == faction.capital_id and city.owner == "player":
                count += 1
    return count

func _section(text: String) -> void:
    right_content.add_child(_label(Loc.translate(text), 13, GOLD, true))

func _muted(text: String) -> void:
    var label = _label(Loc.translate(text), 10, MUTED)
    label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
    right_content.add_child(label)

func _action_button(title: String, action: String, enabled: bool) -> void:
    var button = _button(Loc.translate(title), action == "found")
    button.disabled = not enabled
    button.pressed.connect(_on_action_pressed.bind(action))
    right_content.add_child(button)

func _button(text: String, primary: bool) -> Button:
    var button = Button.new()
    button.text = Loc.translate(text)
    button.custom_minimum_size.y = 34
    button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    button.add_theme_font_size_override("font_size", 11)
    button.add_theme_color_override("font_color", TEXT)
    var normal = StyleBoxFlat.new()
    normal.bg_color = GOLD.darkened(0.05) if primary else PANEL_ALT
    normal.border_color = Color("#d6bd8b") if primary else Color("#405b56")
    normal.set_border_width_all(1)
    normal.set_corner_radius_all(7)
    normal.content_margin_left = 8
    normal.content_margin_right = 8
    button.add_theme_stylebox_override("normal", normal)
    var hover = normal.duplicate()
    hover.bg_color = normal.bg_color.lightened(0.13)
    button.add_theme_stylebox_override("hover", hover)
    return button

func _label(text: String, size: int = 11, tint: Color = TEXT, bold: bool = false) -> Label:
    var label = Label.new()
    label.text = Loc.translate(text)
    label.add_theme_font_size_override("font_size", size)
    label.add_theme_color_override("font_color", tint)
    if bold:
        label.add_theme_color_override("font_shadow_color", Color(0,0,0,0.28))
    return label

func _set_panel_style(control: Control, fill: Color, outline: Color, radius: int) -> void:
    var style = StyleBoxFlat.new()
    style.bg_color = fill
    style.border_color = outline
    style.set_border_width_all(1)
    style.set_corner_radius_all(radius)
    style.content_margin_left = 8
    style.content_margin_right = 8
    style.content_margin_top = 5
    style.content_margin_bottom = 5
    control.add_theme_stylebox_override("panel", style)

func _number(value: int) -> String:
    return String.num_int64(value)

func _on_map_input(event: InputEvent) -> void:
    var local := Vector2.ZERO
    if event is InputEventMouseButton:
        if not event.pressed or event.button_index != MOUSE_BUTTON_LEFT:
            return
        local = event.position
    elif event is InputEventScreenTouch:
        if not event.pressed:
            return
        local = event.position
    else:
        return
    local *= Vector2(map_viewport.size) / Vector2(viewport_container.size)
    var axial = Vector2i(999,999)
    if view_mode == "2D":
        axial = map_renderer.screen_to_hex(local)
    else:
        axial = map_renderer.screen_to_axial(local, Vector2(map_viewport.size))
    if axial.x == 999: return
    _select_hex(axial.x, axial.y)

func _select_hex(q: int, r: int) -> void:
    if move_mode:
        var success = game.move_unit(selected_unit_id, q, r)
        move_mode = false
        if not success:
            message_label.text = Loc.translate(game.message)
        else:
            var moved = game.unit_by_id(selected_unit_id)
            if not moved.is_empty():
                selected_hex = Vector2i(moved.q, moved.r)
        game.save_campaign()
        _refresh_all()
        return
    selected_hex = Vector2i(q, r)
    selected_unit_id = -1
    selected_city_id = -1
    var tile = game.get_tile(q, r)
    var unit = game.unit_at(q, r)
    var city = game.city_at(q, r)
    if not unit.is_empty() and not tile.is_empty() and tile.visible:
        selected_unit_id = int(unit.id)
    elif not city.is_empty() and not tile.is_empty() and tile.discovered:
        selected_city_id = int(city.id)
    _refresh_all()

func _on_action_pressed(action: String) -> void:
    match action:
        "found": game.found_city(selected_unit_id)
        "move": move_mode = true
        "cancel_move": move_mode = false
        "attack": game.attack_nearby(selected_unit_id)
        "siege": game.siege_city(selected_unit_id)
        "recruit_warrior":
            if selected_city_id >= 0: game.recruit(selected_city_id,"warrior")
        "recruit_settler":
            if selected_city_id >= 0: game.recruit(selected_city_id,"settler")
        "farm": game.build_improvement(selected_hex.x,selected_hex.y,"farm")
        "mine": game.build_improvement(selected_hex.x,selected_hex.y,"mine")
        "fortify":
            var unit = game.unit_by_id(selected_unit_id)
            if not unit.is_empty(): unit.fortified = true; unit.moves = 0
        "queue":
            if selected_city_id >= 0:
                game.set_city_production(selected_city_id, "warrior")
        "queue_warrior":
            if selected_city_id >= 0: game.set_city_production(selected_city_id, "warrior")
        "queue_scout":
            if selected_city_id >= 0: game.set_city_production(selected_city_id, "scout")
        "queue_archer":
            if selected_city_id >= 0: game.set_city_production(selected_city_id, "archer")
        "queue_spearman":
            if selected_city_id >= 0: game.set_city_production(selected_city_id, "spearman")
        "queue_settler":
            if selected_city_id >= 0: game.set_city_production(selected_city_id, "settler")
    game.save_campaign()
    _refresh_all()

func _on_end_turn() -> void:
    if game.game_over:
        return
    game.end_turn()
    if game.unit_by_id(selected_unit_id).is_empty():
        selected_unit_id = -1
        selected_city_id = -1
    game.save_campaign()
    _refresh_all()

func _save_campaign() -> void:
    game.message = "Кампания сохранена" if game.save_campaign() else "Не удалось сохранить кампанию"
    _refresh_header()

func _show_pause_menu() -> void:
    var dialog = ConfirmationDialog.new()
    dialog.title = Loc.translate("ПАУЗА")
    dialog.dialog_text = Loc.translate("Партия приостановлена. Выбери действие.")
    dialog.get_ok_button().text = Loc.translate("ПРОДОЛЖИТЬ")
    dialog.add_button(Loc.translate("СОХРАНИТЬ"), false, "save")
    dialog.add_button(Loc.translate("ПРАВИЛА"), false, "rules")
    dialog.add_button(Loc.translate("НОВАЯ ПАРТИЯ"), false, "new")
    dialog.custom_action.connect(func(action: String):
        dialog.queue_free()
        match action:
            "save":
                _save_campaign()
            "rules":
                _show_rules_dialog()
            "new":
                _confirm_new_campaign()
    )
    dialog.confirmed.connect(func(): dialog.queue_free())
    dialog.canceled.connect(func(): dialog.queue_free())
    add_child(dialog)
    dialog.popup_centered()

func _show_rules_dialog() -> void:
    var dialog = AcceptDialog.new()
    dialog.title = Loc.translate("КРАТКИЕ ПРАВИЛА")
    dialog.dialog_text = Loc.translate("Основывай города поселенцами. Развивай их зданиями и отрядами. Исследуй технологии по цепочке, заключай договоры и объявляй войну. Для победы захвати две столицы, изучи астрономию и построй четыре города или накопи 220 культуры и имей три города.")
    add_child(dialog)
    dialog.popup_centered()

func _show_victory_dialog() -> void:
    var titles = {
        "domination":"ПОБЕДА · ВОЕННОЕ ДОМИНИРОВАНИЕ",
        "science":"ПОБЕДА · НАУЧНОЕ ПРЕВОСХОДСТВО",
        "culture":"ПОБЕДА · КУЛЬТУРНОЕ НАСЛЕДИЕ"
    }
    var descriptions = {
        "domination":"Захвачены столицы обоих соперников.",
        "science":"Астрономия и четыре города принесли научное превосходство.",
        "culture":"Культурное наследие Аурелии стало величайшим."
    }
    var dialog = AcceptDialog.new()
    dialog.title = Loc.translate(str(titles.get(game.victory, "ПОБЕДА")))
    dialog.dialog_text = Loc.translate(str(descriptions.get(game.victory, "Империя достигла своей цели."))) + "\n\n" + Loc.translate("ОЧКИ") + ": " + str(game.score())
    add_child(dialog)
    dialog.popup_centered()

func _confirm_new_campaign() -> void:
    var dialog = ConfirmationDialog.new()
    dialog.title = Loc.translate("Новая кампания")
    dialog.dialog_text = Loc.translate("Начать новую кампанию? Текущее сохранение будет заменено.")
    dialog.confirmed.connect(_start_new_campaign)
    add_child(dialog)
    dialog.popup_centered()

func _start_new_campaign() -> void:
    game.new_campaign(5, 1, int(Time.get_unix_time_from_system()) % 2000000000)
    victory_dialog_shown = false
    selected_hex = Vector2i.ZERO
    selected_unit_id = 1
    selected_city_id = -1
    move_mode = false
    active_tab = "map"
    game.save_campaign()
    _create_map_view()
    _refresh_all()

func _unhandled_key_input(event: InputEvent) -> void:
    if not event is InputEventKey or not event.pressed or event.echo:
        return
    if event.keycode == KEY_N:
        _on_end_turn()
    elif event.keycode == KEY_S and event.ctrl_pressed:
        _save_campaign()
    elif event.keycode == KEY_ESCAPE:
        if move_mode:
            move_mode = false
            active_tab = "map"
            _refresh_side_panel()
        else:
            _show_pause_menu()

func _on_mode_changed(index: int) -> void:
    view_mode = ["2D","2.5D","3D"][index]
    _create_map_view()

func _on_quality_changed(index: int) -> void:
    quality_mode = ["low","medium","high"][index]
    if view_mode != "2D":
        _create_map_view()

func _on_pixel_toggled(pressed: bool) -> void:
    pixel_art = pressed
    _resize_map_viewport()

func _on_language_changed(index: int) -> void:
    Loc.language = ["ru","en","es"][index]
    Loc.settings.set_value("game","language",Loc.language)
    Loc.settings.save("user://settings.cfg")
    _refresh_all()

func _on_tab_pressed(tab: String) -> void:
    active_tab = tab
    _refresh_side_panel()

