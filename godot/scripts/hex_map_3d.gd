extends Node3D

var state = null
var camera: Camera3D
var light: DirectionalLight3D
var quality := "medium"
var view_mode := "2.5D"
var selected := Vector2i.ZERO
var hex_spacing := 1.15

const TERRAIN_COLORS := {
    "plains": Color("#789a60"),
    "forest": Color("#315e43"),
    "hills": Color("#a88f60"),
    "mountain": Color("#8d999a"),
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
    "karajar": Color("#c87961"),
    "barbarian": Color("#c6534d")
}

func _ready() -> void:
    _setup_lighting()
    camera = Camera3D.new()
    camera.name = "StrategyCamera"
    add_child(camera)
    camera.current = true
    configure_view("2.5D", "medium")

func _setup_lighting() -> void:
    var world_env = WorldEnvironment.new()
    var environment = Environment.new()
    environment.background_mode = Environment.BG_COLOR
    environment.background_color = Color("#132329")
    environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
    environment.ambient_light_color = Color("#a9b5a2")
    environment.ambient_light_energy = 0.55
    world_env.environment = environment
    add_child(world_env)

    light = DirectionalLight3D.new()
    light.name = "AtlasSun"
    light.rotation_degrees = Vector3(-54, -28, 0)
    light.light_color = Color("#ffe4b2")
    light.light_energy = 1.15
    light.shadow_enabled = true
    add_child(light)

func configure_view(mode: String, quality_level: String) -> void:
    view_mode = mode
    quality = quality_level
    if camera == null: return
    if view_mode == "3D":
        camera.projection = Camera3D.PROJECTION_PERSPECTIVE
        camera.fov = 43.0
        camera.position = Vector3(13.0, 27.0, 34.0)
    else:
        camera.projection = Camera3D.PROJECTION_ORTHOGONAL
        camera.size = 25.0 if view_mode == "2.5D" else 23.0
        camera.position = Vector3(0.0, 29.0, 20.0) if view_mode == "2.5D" else Vector3(0.0, 34.0, 0.1)
    camera.look_at(Vector3.ZERO, Vector3.UP)
    light.shadow_enabled = quality != "low" and view_mode != "2D"
    light.light_energy = 0.9 if quality == "low" else (1.05 if quality == "medium" else 1.2)
    if state != null:
        rebuild(state, selected)

func set_campaign(state_ref, selected_hex: Vector2i, mode: String, quality_level: String) -> void:
    state = state_ref
    selected = selected_hex
    configure_view(mode, quality_level)

func world_position(q: int, r: int) -> Vector3:
    return Vector3(hex_spacing * 1.5 * q, 0.0, hex_spacing * sqrt(3.0) * (r + q / 2.0))

func rebuild(state_ref = null, selected_hex: Vector2i = Vector2i.ZERO) -> void:
    if state_ref != null:
        state = state_ref
    selected = selected_hex
    if state == null: return
    for child in get_children():
        if child.is_in_group("map_generated"):
            remove_child(child)
            child.queue_free()

    for tile in state.tiles:
        _build_tile(tile)
    for city in state.cities:
        _build_city(city)
    for unit in state.units:
        _build_unit(unit)

func _build_tile(tile: Dictionary) -> void:
    var q = int(tile.q)
    var r = int(tile.r)
    var base = MeshInstance3D.new()
    base.add_to_group("map_generated")
    var cylinder = CylinderMesh.new()
    cylinder.radial_segments = 6
    cylinder.top_radius = 1.02
    cylinder.bottom_radius = 1.08
    cylinder.height = 0.22 if tile.terrain != "water" else 0.11
    base.mesh = cylinder
    var tint = TERRAIN_COLORS.get(str(tile.terrain), TERRAIN_COLORS.plains)
    if not tile.discovered:
        tint = Color("#1b2a30")
    elif not tile.visible:
        tint = tint.darkened(0.55)
    if q == selected.x and r == selected.y:
        tint = tint.lightened(0.20)
    base.material_override = _material(tint)
    var pos = world_position(q, r)
    base.position = Vector3(pos.x, -0.10, pos.z)
    add_child(base)
    if not tile.discovered or not tile.visible:
        return
    if tile.terrain == "forest" or tile.terrain == "jungle":
        _build_trees(pos, str(tile.terrain))
    elif tile.terrain == "mountain":
        _build_mountain(pos)
    elif tile.terrain == "hills":
        _build_hill(pos)
    if tile.river:
        _build_river_marker(pos)
    if str(tile.wonder) != "":
        _build_wonder(pos)
    if str(tile.resource) != "":
        _build_resource(pos, str(tile.resource))
    if str(tile.improvement) != "":
        _build_improvement(pos, str(tile.improvement))
    if q == selected.x and r == selected.y:
        _build_selection_ring(pos)

func _build_trees(pos: Vector3, terrain: String) -> void:
    var count = 1 if quality == "low" else (2 if quality == "medium" else 3)
    for i in range(count):
        var offset = Vector3((float(i) - float(count - 1) / 2.0) * 0.38, 0.0, 0.10 if i % 2 == 0 else -0.12)
        var trunk = MeshInstance3D.new()
        trunk.add_to_group("map_generated")
        var cylinder = CylinderMesh.new()
        cylinder.top_radius = 0.07
        cylinder.bottom_radius = 0.10
        cylinder.height = 0.36
        cylinder.radial_segments = 5
        trunk.mesh = cylinder
        trunk.material_override = _material(Color("#765b3b"))
        trunk.position = pos + Vector3(offset.x, 0.17, offset.z)
        add_child(trunk)
        var foliage = MeshInstance3D.new()
        foliage.add_to_group("map_generated")
        var cone = CylinderMesh.new()
        cone.top_radius = 0.0
        cone.bottom_radius = 0.34 if terrain == "forest" else 0.40
        cone.height = 0.82
        cone.radial_segments = 6
        foliage.mesh = cone
        foliage.material_override = _material(Color("#22543c") if terrain == "forest" else Color("#27643a"))
        foliage.position = pos + Vector3(offset.x, 0.66, offset.z)
        add_child(foliage)

func _build_mountain(pos: Vector3) -> void:
    var peak = MeshInstance3D.new()
    peak.add_to_group("map_generated")
    var cone = CylinderMesh.new()
    cone.top_radius = 0.0
    cone.bottom_radius = 0.68
    cone.height = 1.55
    cone.radial_segments = 6
    peak.mesh = cone
    peak.material_override = _material(Color("#d4d7ce"))
    peak.position = pos + Vector3(0, 0.82, 0)
    add_child(peak)
    var snow = MeshInstance3D.new()
    snow.add_to_group("map_generated")
    var cap = CylinderMesh.new()
    cap.top_radius = 0.0
    cap.bottom_radius = 0.30
    cap.height = 0.55
    cap.radial_segments = 6
    snow.mesh = cap
    snow.material_override = _material(Color("#f4edda"))
    snow.position = pos + Vector3(-0.02, 1.36, -0.04)
    add_child(snow)

func _build_hill(pos: Vector3) -> void:
    var hill = MeshInstance3D.new()
    hill.add_to_group("map_generated")
    var sphere = SphereMesh.new()
    sphere.radius = 0.42
    sphere.height = 0.34
    hill.mesh = sphere
    hill.material_override = _material(Color("#c4a774"))
    hill.position = pos + Vector3(0.0, 0.18, 0.04)
    hill.scale = Vector3(1.3, 0.65, 0.85)
    add_child(hill)

func _build_river_marker(pos: Vector3) -> void:
    var ribbon = MeshInstance3D.new()
    ribbon.add_to_group("map_generated")
    var box = BoxMesh.new()
    box.size = Vector3(0.10, 0.025, 1.45)
    ribbon.mesh = box
    ribbon.material_override = _material(Color("#83c9ce"))
    ribbon.position = pos + Vector3(0.12, 0.035, 0.0)
    ribbon.rotation_degrees.y = 25.0
    add_child(ribbon)

func _build_wonder(pos: Vector3) -> void:
    var plinth = MeshInstance3D.new()
    plinth.add_to_group("map_generated")
    var cylinder = CylinderMesh.new()
    cylinder.top_radius = 0.35
    cylinder.bottom_radius = 0.42
    cylinder.height = 0.32
    cylinder.radial_segments = 6
    plinth.mesh = cylinder
    plinth.material_override = _material(Color("#b98e54"))
    plinth.position = pos + Vector3(0, 0.18, 0)
    add_child(plinth)
    var crystal = MeshInstance3D.new()
    crystal.add_to_group("map_generated")
    var prism = PrismMesh.new()
    prism.size = Vector3(0.45, 0.85, 0.45)
    crystal.mesh = prism
    crystal.material_override = _material(Color("#eacb86"))
    crystal.position = pos + Vector3(0, 0.72, 0)
    add_child(crystal)

func _build_resource(pos: Vector3, resource: String) -> void:
    var marker = MeshInstance3D.new()
    marker.add_to_group("map_generated")
    var sphere = SphereMesh.new()
    sphere.radius = 0.14
    sphere.height = 0.28
    marker.mesh = sphere
    marker.material_override = _material(Color("#f3dfa9"))
    marker.position = pos + Vector3(0.48, 0.25, 0.38)
    add_child(marker)

func _build_improvement(pos: Vector3, kind: String) -> void:
    var marker = MeshInstance3D.new()
    marker.add_to_group("map_generated")
    var box = BoxMesh.new()
    box.size = Vector3(0.38, 0.08, 0.38)
    marker.mesh = box
    marker.material_override = _material(Color("#d8b26b") if kind == "farm" else Color("#89959a"))
    marker.position = pos + Vector3(-0.45, 0.05, 0.38)
    add_child(marker)

func _build_city(city: Dictionary) -> void:
    var pos = world_position(int(city.q), int(city.r))
    var tint = FACTION_COLORS.get(str(city.owner), Color("#d9b36b"))
    var base = MeshInstance3D.new()
    base.add_to_group("map_generated")
    var base_mesh = CylinderMesh.new()
    base_mesh.top_radius = 0.47
    base_mesh.bottom_radius = 0.53
    base_mesh.height = 0.19
    base_mesh.radial_segments = 8
    base.mesh = base_mesh
    base.material_override = _material(tint)
    base.position = pos + Vector3(0, 0.17, 0)
    add_child(base)
    var keep = MeshInstance3D.new()
    keep.add_to_group("map_generated")
    var building = BoxMesh.new()
    building.size = Vector3(0.48, 0.75, 0.42)
    keep.mesh = building
    keep.material_override = _material(Color("#e5d4ad"))
    keep.position = pos + Vector3(0, 0.62, 0)
    add_child(keep)
    var roof = MeshInstance3D.new()
    roof.add_to_group("map_generated")
    var cone = CylinderMesh.new()
    cone.top_radius = 0.0
    cone.bottom_radius = 0.37
    cone.height = 0.42
    cone.radial_segments = 4
    roof.mesh = cone
    roof.material_override = _material(Color("#9e6d44"))
    roof.position = pos + Vector3(0, 1.16, 0)
    add_child(roof)

func _build_unit(unit: Dictionary) -> void:
    var pos = world_position(int(unit.q), int(unit.r))
    var marker = MeshInstance3D.new()
    marker.add_to_group("map_generated")
    var sphere = SphereMesh.new()
    sphere.radius = 0.27 if unit.type != "settler" else 0.23
    sphere.height = sphere.radius * 2.0
    marker.mesh = sphere
    marker.material_override = _material(FACTION_COLORS.get(str(unit.owner), Color("#c6534d")))
    marker.position = pos + Vector3(0.48, 0.42, -0.42)
    add_child(marker)
    var banner = MeshInstance3D.new()
    banner.add_to_group("map_generated")
    var flag = BoxMesh.new()
    flag.size = Vector3(0.045, 0.52, 0.035)
    banner.mesh = flag
    banner.material_override = _material(Color("#f0e2c2"))
    banner.position = pos + Vector3(0.48, 0.78, -0.42)
    add_child(banner)

func _build_selection_ring(pos: Vector3) -> void:
    var ring = MeshInstance3D.new()
    ring.add_to_group("map_generated")
    var torus = TorusMesh.new()
    torus.inner_radius = 0.86
    torus.outer_radius = 0.93
    ring.mesh = torus
    ring.material_override = _material(Color("#ffe0a0"))
    ring.position = pos + Vector3(0, 0.045, 0)
    add_child(ring)

func _material(color: Color) -> StandardMaterial3D:
    var material = StandardMaterial3D.new()
    material.albedo_color = color
    material.roughness = 0.82
    material.metallic = 0.0
    return material

func screen_to_axial(screen_point: Vector2, camera_size: Vector2) -> Vector2i:
    if camera == null: return Vector2i(999, 999)
    var origin = camera.project_ray_origin(screen_point)
    var direction = camera.project_ray_normal(screen_point)
    var hit = Plane(Vector3.UP, 0.0).intersects_ray(origin, direction)
    if hit == null: return Vector2i(999, 999)
    var x = hit.x / hex_spacing
    var z = hit.z / hex_spacing
    var q = (2.0 / 3.0) * x
    var r = (-1.0 / 3.0) * x + (sqrt(3.0) / 3.0) * z
    return _cube_round(q, r)

func _cube_round(q: float, r: float) -> Vector2i:
    var x = q
    var z = r
    var y = -x - z
    var rx = round(x)
    var ry = round(y)
    var rz = round(z)
    var dx = abs(rx - x)
    var dy = abs(ry - y)
    var dz = abs(rz - z)
    if dx > dy and dx > dz:
        rx = -ry - rz
    elif dy > dz:
        ry = -rx - rz
    else:
        rz = -rx - ry
    return Vector2i(int(rx), int(rz))
