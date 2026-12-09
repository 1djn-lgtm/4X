extends Node2D

var state = null
var selected := Vector2i(0, 0)
var map_rect := Rect2()
var pixel_style := false
var hex_size := 22.0
var map_center := Vector2.ZERO

const TERRAIN_COLORS := {
    "plains": Color("#789a60"),
    "forest": Color("#315e43"),
    "hills": Color("#aa9061"),
    "mountain": Color("#9aa4a5"),
    "water": Color("#397ba0"),
    "desert": Color("#c5a16b"),
    "jungle": Color("#39734a"),
    "tundra": Color("#8da6a4"),
    "marsh": Color("#647f68")
}
const FACTION_COLORS := {
    "player": Color("#d9b36b"),
    "westmark": Color("#72b8c2"),
    "sylvanor": Color("#88b77d"),
    "barbarian": Color("#c6534d")
}

func configure(state_ref, selected_hex: Vector2i, viewport_rect: Rect2, use_pixel_style: bool) -> void:
    state = state_ref
    selected = selected_hex
    map_rect = viewport_rect
    pixel_style = use_pixel_style
    var radius = float(state.radius) if state != null else 5.0
    var size_x = (map_rect.size.x - 48.0) / (3.0 * radius + 2.0)
    var size_y = (map_rect.size.y - 62.0) / (3.65 * radius + 1.0)
    hex_size = clampf(minf(size_x, size_y), 10.0, 34.0)
    map_center = map_rect.get_center() + Vector2(0, 4)
    queue_redraw()

func hex_to_screen(q: int, r: int) -> Vector2:
    return map_center + Vector2(hex_size * 1.5 * q, hex_size * sqrt(3.0) * (r + q / 2.0))

func screen_to_hex(point: Vector2) -> Vector2i:
    if state == null:
        return Vector2i.ZERO
    var nearest := Vector2i.ZERO
    var best := INF
    for tile in state.tiles:
        var center = hex_to_screen(tile.q, tile.r)
        var distance = center.distance_to(point)
        if distance < best:
            best = distance
            nearest = Vector2i(tile.q, tile.r)
    return nearest if best <= hex_size * 1.25 else Vector2i(999, 999)

func _draw() -> void:
    if state == null:
        return
    draw_rect(map_rect, Color("#15282c"))
    draw_rect(map_rect, Color("#58716c"), false, 1.2)
    for tile in state.tiles:
        var center = hex_to_screen(tile.q, tile.r)
        if not map_rect.grow(hex_size * 1.5).has_point(center):
            continue
        _draw_tile(tile, center)
    _draw_compass()

func _hex_points(center: Vector2, radius: float) -> PackedVector2Array:
    var points := PackedVector2Array()
    for i in range(6):
        var angle = TAU * float(i) / 6.0
        points.append(center + Vector2(cos(angle), sin(angle)) * radius)
    return points

func _draw_tile(tile: Dictionary, center: Vector2) -> void:
    var terrain = str(tile.terrain)
    var base = TERRAIN_COLORS.get(terrain, TERRAIN_COLORS.plains)
    if not tile.discovered:
        base = Color("#19262b")
    var points = _hex_points(center, hex_size * 0.96)
    draw_colored_polygon(points, base)
    var border := Color("#172a2b")
    var territory = str(tile.get("owner", ""))
    if territory != "":
        var faction_color: Color = FACTION_COLORS.get(territory, border)
        draw_colored_polygon(points, Color(faction_color.r, faction_color.g, faction_color.b, 0.14))
        border = faction_color
    if tile.q == selected.x and tile.r == selected.y:
        border = Color("#ffe4a0")
    var outline = PackedVector2Array(points)
    outline.append(points[0])
    draw_polyline(outline, border, 2.8 if pixel_style else (2.5 if tile.q == selected.x and tile.r == selected.y else 1.1), not pixel_style)
    if not tile.discovered:
        _draw_text(center + Vector2(0, 5), "?", 14, Color("#60747a"))
        return
    if not tile.visible:
        draw_colored_polygon(points, Color(0.04, 0.08, 0.10, 0.50))
        var remembered_city = state.city_at(tile.q, tile.r)
        if not remembered_city.is_empty():
            _draw_city(remembered_city, center)
        return
    _draw_terrain(terrain, center)
    if tile.river:
        var river_points = PackedVector2Array([
            center + Vector2(-hex_size * 0.22, -hex_size * 0.50),
            center + Vector2(hex_size * 0.17, -hex_size * 0.16),
            center + Vector2(-hex_size * 0.16, hex_size * 0.13),
            center + Vector2(hex_size * 0.13, hex_size * 0.49)
        ])
        draw_polyline(river_points, Color("#9adbd8"), 2.6 if pixel_style else 1.8, not pixel_style)
        draw_polyline(river_points, Color("#e1f4dd"), 0.7, not pixel_style)
    if str(tile.wonder) != "":
        _draw_wonder(center)
    if str(tile.resource) != "":
        var badge = Rect2(center + Vector2(hex_size * 0.14, hex_size * 0.12), Vector2(hex_size * 0.58, hex_size * 0.54))
        draw_rect(badge, Color("#263b38"))
        _draw_text(badge.get_center() + Vector2(0, 4), _resource_icon(tile.resource), 9, Color("#f1dba8"))
    if str(tile.improvement) != "":
        draw_rect(Rect2(center + Vector2(-hex_size * 0.26, hex_size * 0.31), Vector2(hex_size * 0.52, hex_size * 0.25)),
            Color("#e6bc71"))
        _draw_text(center + Vector2(0, hex_size * 0.49), "F" if tile.improvement == "farm" else "M", 8, Color("#273b34"))
    var city = state.city_at(tile.q, tile.r)
    if not city.is_empty():
        _draw_city(city, center)
    var unit = state.unit_at(tile.q, tile.r)
    if not unit.is_empty():
        _draw_unit(unit, center)

func _draw_terrain(terrain: String, center: Vector2) -> void:
    var r = hex_size
    if terrain == "plains":
        for offset in [-0.34, -0.12, 0.16, 0.36]:
            var x = center.x + r * offset
            draw_line(Vector2(x - r * 0.06, center.y + r * 0.10), Vector2(x + r * 0.02, center.y - r * 0.08), Color("#c0cf8b"), 1.0)
    elif terrain in ["forest", "jungle"]:
        for offset in [-0.28, 0.0, 0.28]:
            var x = center.x + r * offset
            var tree = PackedVector2Array([
                Vector2(x, center.y - r * 0.45),
                Vector2(x - r * 0.20, center.y + r * 0.15),
                Vector2(x + r * 0.20, center.y + r * 0.15)
            ])
            draw_colored_polygon(tree, Color("#1d4935") if terrain == "forest" else Color("#1d532e"))
            if not pixel_style:
                draw_line(Vector2(x, center.y - r * 0.12), Vector2(x, center.y + r * 0.29), Color("#b4c08a"), 1.0)
    elif terrain == "mountain":
        var peak = PackedVector2Array([
            center + Vector2(-r * 0.48, r * 0.35),
            center + Vector2(-r * 0.05, -r * 0.50),
            center + Vector2(r * 0.48, r * 0.35)
        ])
        draw_colored_polygon(peak, Color("#d7ddd4"))
        var snow = PackedVector2Array([
            center + Vector2(-r * 0.18, -r * 0.23),
            center + Vector2(-r * 0.05, -r * 0.50),
            center + Vector2(r * 0.15, -r * 0.16),
            center + Vector2(0, -r * 0.06)
        ])
        draw_colored_polygon(snow, Color("#fff3d9"))
    elif terrain == "hills":
        draw_arc(center + Vector2(-r * 0.12, r * 0.13), r * 0.35, PI, TAU, 20, Color("#e0c58e"), 2.0, true)
        draw_arc(center + Vector2(r * 0.22, r * 0.2), r * 0.27, PI, TAU, 18, Color("#e0c58e"), 2.0, true)
    elif terrain == "water":
        for offset in [-0.2, 0.0, 0.2]:
            draw_arc(center + Vector2(0, offset * r), r * 0.36, 0, PI, 18, Color("#bddfe4"), 1.6, true)
    elif terrain == "desert":
        draw_circle(center + Vector2(-r * 0.2, -r * 0.08), 1.4, Color("#f7e0b0"))
        draw_circle(center + Vector2(r * 0.22, r * 0.16), 1.2, Color("#f7e0b0"))
    elif terrain == "tundra":
        draw_line(center + Vector2(-r * 0.3, r * 0.2), center + Vector2(r * 0.3, -r * 0.2), Color("#e3efea"), 1.4)
        draw_line(center + Vector2(-r * 0.22, -r * 0.2), center + Vector2(r * 0.22, r * 0.22), Color("#e3efea"), 1.4)
    elif terrain == "marsh":
        for offset in [-0.25, 0.0, 0.25]:
            draw_line(center + Vector2(r * offset, r * 0.28), center + Vector2(r * (offset + 0.08), -r * 0.24), Color("#c8d6a5"), 1.4)
        draw_circle(center + Vector2(-r * 0.24, -r * 0.13), maxf(1.0, r * 0.045), Color("#a7c2a0"))
        draw_circle(center + Vector2(r * 0.25, r * 0.03), maxf(1.0, r * 0.04), Color("#a7c2a0"))

func _draw_wonder(center: Vector2) -> void:
    var star_center = center + Vector2(0, -hex_size * 0.26)
    draw_circle(star_center, hex_size * 0.22, Color("#f1cc7d"))
    for i in range(8):
        var angle = TAU * i / 8.0
        var start = star_center + Vector2(cos(angle), sin(angle)) * hex_size * 0.28
        var finish = star_center + Vector2(cos(angle), sin(angle)) * hex_size * 0.43
        draw_line(start, finish, Color("#fff0be"), 1.3)

func _draw_city(city: Dictionary, center: Vector2) -> void:
    var tint: Color = FACTION_COLORS.get(str(city.owner), Color("#d9b36b"))
    if pixel_style:
        draw_rect(Rect2(center + Vector2(-hex_size * 0.32, -hex_size * 0.32), Vector2(hex_size * 0.64, hex_size * 0.64)), Color("#172a2b"))
        draw_rect(Rect2(center + Vector2(-hex_size * 0.27, -hex_size * 0.27), Vector2(hex_size * 0.54, hex_size * 0.54)), tint)
        draw_rect(Rect2(center + Vector2(-hex_size * 0.14, -hex_size * 0.15), Vector2(hex_size * 0.28, hex_size * 0.28)), Color("#e8dfc7"))
    else:
        draw_circle(center + Vector2(0, -hex_size * 0.12), hex_size * 0.34, Color("#172a2b"))
        draw_circle(center + Vector2(0, -hex_size * 0.15), hex_size * 0.29, tint)
        draw_colored_polygon(PackedVector2Array([
            center + Vector2(-hex_size * 0.22, hex_size * 0.20),
            center + Vector2(-hex_size * 0.15, -hex_size * 0.12),
            center + Vector2(-hex_size * 0.02, -hex_size * 0.28),
            center + Vector2(hex_size * 0.12, -hex_size * 0.11),
            center + Vector2(hex_size * 0.22, hex_size * 0.20)
        ]), Color("#e7dcc1"))
        draw_line(center + Vector2(hex_size * 0.19, -hex_size * 0.22), center + Vector2(hex_size * 0.19, -hex_size * 0.56), Color("#e9d8b2"), 1.4)
        draw_colored_polygon(PackedVector2Array([
            center + Vector2(hex_size * 0.20, -hex_size * 0.55),
            center + Vector2(hex_size * 0.48, -hex_size * 0.48),
            center + Vector2(hex_size * 0.20, -hex_size * 0.36)
        ]), tint)
    _draw_text(center + Vector2(0, hex_size * 0.14), "⌂", 12, Color("#fff1d2"))

func _draw_unit(unit: Dictionary, center: Vector2) -> void:
    var tint: Color = FACTION_COLORS.get(str(unit.owner), Color("#c6534d"))
    var tokens = {"settler":"S","scout":"R","warrior":"W","archer":"A","spearman":"P","barbarian":"B"}
    var token = str(tokens.get(str(unit.type), "U"))
    var badge_center = center + Vector2(hex_size * 0.52, -hex_size * 0.46)
    if pixel_style:
        draw_rect(Rect2(badge_center - Vector2(hex_size * 0.26, hex_size * 0.26), Vector2(hex_size * 0.52, hex_size * 0.52)), Color("#172729"))
        draw_rect(Rect2(badge_center - Vector2(hex_size * 0.22, hex_size * 0.22), Vector2(hex_size * 0.44, hex_size * 0.44)), tint)
        _draw_text(badge_center + Vector2(0, 4), token, 8, Color("#172729"))
    else:
        draw_circle(badge_center, hex_size * 0.28, Color("#172729"))
        draw_circle(badge_center, hex_size * 0.235, tint)
        _draw_text(badge_center + Vector2(0, 4), token, 9, Color("#172729"))

func _draw_compass() -> void:
    var origin = map_rect.position + Vector2(28, 28)
    draw_circle(origin, 12, Color("#243b3a"))
    draw_line(origin + Vector2(0, -8), origin + Vector2(0, 8), Color("#d8bb7e"), 1.5)
    draw_line(origin + Vector2(-8, 0), origin + Vector2(8, 0), Color("#d8bb7e"), 1.5)
    _draw_text(origin + Vector2(0, -17), "N", 9, Color("#e8d2a5"))

func _draw_text(position: Vector2, text: String, size: int, tint: Color) -> void:
    var font = ThemeDB.fallback_font
    if font:
        draw_string(font, position, text, HORIZONTAL_ALIGNMENT_CENTER, -1, size, tint)

func _resource_icon(resource: String) -> String:
    return {"wheat":"W","iron":"Fe","horses":"H","gems":"G","fish":"≈"}.get(resource, "•")
