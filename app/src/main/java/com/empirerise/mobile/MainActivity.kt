package com.empirerise.mobile

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class MainActivity : Activity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(16, 24, 32)
        window.navigationBarColor = Color.rgb(16, 24, 32)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        setContentView(CivilizationView(this))
    }
}

private data class Hex(val q: Int, val r: Int)

private enum class Terrain(val title: String, val marker: String, val color: Int) {
    PLAINS("Равнина", "·", Color.rgb(105, 145, 91)),
    FOREST("Лес", "♣", Color.rgb(48, 105, 72)),
    HILLS("Холмы", "⌃", Color.rgb(153, 133, 87)),
    MOUNTAIN("Горы", "▲", Color.rgb(119, 130, 139)),
    WATER("Вода", "≈", Color.rgb(54, 119, 158)),
    DESERT("Пустыня", "∙", Color.rgb(194, 160, 102))
}

private enum class UnitKind(val title: String, val marker: String) {
    SETTLER("Поселенец", "С"),
    WARRIOR("Воин", "В"),
    BARBARIAN("Варвар", "!")
}

private enum class Improvement(val title: String) {
    FARM("Ферма"), MINE("Рудник")
}

private data class Tile(
    val hex: Hex,
    var terrain: Terrain,
    var discovered: Boolean = false,
    var visible: Boolean = false,
    var improvement: Improvement? = null
)

private data class GameUnit(
    val id: Int,
    val kind: UnitKind,
    var hex: Hex,
    val owner: Int,
    var hp: Int = 2,
    var moves: Int = 1
)

private data class City(
    val id: Int,
    val name: String,
    val hex: Hex,
    var population: Int = 1
)

private class GameEngine {
    companion object {
        const val PLAYER = 1
        const val BARBARIANS = 2
        private val DIRECTIONS = listOf(
            Hex(1, 0), Hex(1, -1), Hex(0, -1),
            Hex(-1, 0), Hex(-1, 1), Hex(0, 1)
        )
    }

    val tiles = mutableListOf<Tile>()
    val units = mutableListOf<GameUnit>()
    val cities = mutableListOf<City>()
    val technologies = mutableListOf<String>()

    var turn = 1
        private set
    var gold = 50
        private set
    var food = 0
        private set
    var science = 0
        private set
    var message = "Выбери поселенца и найди место для столицы"
        private set
    var victory = false
        private set
    private var nextUnitId = 1
    private var nextCityId = 1
    private var techIndex = 0

    private val techTree = listOf(
        "Земледелие" to 12,
        "Гончарное дело" to 28,
        "Письменность" to 50,
        "Обработка бронзы" to 78,
        "Колесо" to 112
    )

    init {
        generateMap()
        units += GameUnit(nextUnitId++, UnitKind.SETTLER, Hex(0, 0), PLAYER)
        units += GameUnit(nextUnitId++, UnitKind.WARRIOR, Hex(0, 1), PLAYER)
        units += GameUnit(nextUnitId++, UnitKind.BARBARIAN, Hex(4, 0), BARBARIANS)
        updateVisibility()
    }

    fun tile(hex: Hex): Tile? = tiles.firstOrNull { it.hex == hex }
    fun cityAt(hex: Hex): City? = cities.firstOrNull { it.hex == hex }
    fun unitAt(hex: Hex, owner: Int? = null): GameUnit? =
        units.firstOrNull { it.hex == hex && (owner == null || it.owner == owner) }
    fun unitById(id: Int?): GameUnit? = units.firstOrNull { it.id == id }

    fun distance(a: Hex, b: Hex): Int {
        val dq = a.q - b.q
        val dr = a.r - b.r
        return (abs(dq) + abs(dr) + abs(dq + dr)) / 2
    }

    fun canFound(unit: GameUnit?): Boolean {
        if (unit == null || unit.owner != PLAYER || unit.kind != UnitKind.SETTLER) return false
        val t = tile(unit.hex) ?: return false
        return t.terrain != Terrain.WATER && t.terrain != Terrain.MOUNTAIN && cityAt(unit.hex) == null
    }

    fun foundCity(unitId: Int?) {
        val settler = unitById(unitId) ?: return
        if (!canFound(settler)) {
            message = "Здесь нельзя основать город"
            return
        }
        val names = listOf("Новгород", "Рассвет", "Златоград", "Северин", "Аурелия")
        val name = names[cities.size % names.size]
        cities += City(nextCityId++, name, settler.hex)
        units.remove(settler)
        message = "$name основан! Город приносит ресурсы каждый ход"
        updateVisibility()
        if (cities.size >= 3) {
            victory = true
            message = "Победа! Твоя цивилизация основала три города"
        }
    }

    fun canMove(unit: GameUnit?, target: Hex): Boolean {
        if (unit == null || unit.owner != PLAYER || unit.moves <= 0) return false
        if (distance(unit.hex, target) != 1) return false
        val targetTile = tile(target) ?: return false
        if (targetTile.terrain == Terrain.WATER || targetTile.terrain == Terrain.MOUNTAIN) return false
        if (unitAt(target, PLAYER) != null || cityAt(target) != null) return false
        if (unitAt(target, BARBARIANS) != null) return unit.kind == UnitKind.WARRIOR
        return true
    }

    fun moveUnit(unitId: Int?, target: Hex): Boolean {
        val unit = unitById(unitId) ?: return false
        if (!canMove(unit, target)) {
            message = "Нельзя перейти на эту клетку"
            return false
        }
        val barbarian = unitAt(target, BARBARIANS)
        if (barbarian != null) {
            attack(unit, barbarian)
            return true
        }
        unit.hex = target
        unit.moves = 0
        message = "${unit.kind.title}: перемещение выполнено"
        updateVisibility()
        return true
    }

    fun canAttack(unit: GameUnit?): Boolean =
        unit != null && unit.owner == PLAYER && unit.kind == UnitKind.WARRIOR &&
            unit.moves > 0 && units.any { it.owner == BARBARIANS && distance(it.hex, unit.hex) == 1 }

    fun attackNearest(unitId: Int?) {
        val unit = unitById(unitId) ?: return
        val target = units.firstOrNull {
            it.owner == BARBARIANS && distance(it.hex, unit.hex) == 1
        }
        if (target == null || !canAttack(unit)) {
            message = "Рядом нет доступной цели"
            return
        }
        attack(unit, target)
        updateVisibility()
    }

    private fun attack(attacker: GameUnit, defender: GameUnit) {
        defender.hp -= 1
        attacker.moves = 0
        if (defender.hp <= 0) {
            units.remove(defender)
            if (attacker.owner == PLAYER) {
                gold += 8
                message = "Варвар побеждён! Найдено 8 золота"
            } else {
                message = "Варвары атаковали твой отряд"
            }
        } else {
            message = if (attacker.owner == PLAYER) "Враг ранен. Нужна ещё одна атака" else "Твой отряд потерял здоровье"
        }
    }

    fun rest(unitId: Int?) {
        val unit = unitById(unitId) ?: return
        if (unit.owner != PLAYER || unit.kind != UnitKind.WARRIOR) return
        unit.hp = 2
        unit.moves = 0
        message = "Воин укрепился и восстановил силы"
    }

    fun canImprove(hex: Hex): Boolean {
        val t = tile(hex) ?: return false
        if (!t.discovered || t.terrain == Terrain.WATER || t.terrain == Terrain.MOUNTAIN || t.improvement != null) return false
        if (unitAt(hex, PLAYER) != null || cityAt(hex) != null) return false
        return cities.any { distance(it.hex, hex) <= 1 }
    }

    fun buildImprovement(hex: Hex, improvement: Improvement) {
        if (!canImprove(hex)) {
            message = "Улучшения строятся рядом с твоими городами"
            return
        }
        if (gold < 12) {
            message = "Не хватает золота: нужно 12"
            return
        }
        tile(hex)?.improvement = improvement
        gold -= 12
        message = if (improvement == Improvement.FARM) "Ферма построена: +1 еды за ход" else "Рудник построен: +1 золота за ход"
    }

    fun recruit(cityId: Int?, kind: UnitKind) {
        val city = cities.firstOrNull { it.id == cityId } ?: return
        val cost = if (kind == UnitKind.WARRIOR) 25 else 45
        if (gold < cost) {
            message = "Не хватает золота: нужно $cost"
            return
        }
        val spawn = DIRECTIONS.map { Hex(city.hex.q + it.q, city.hex.r + it.r) }
            .firstOrNull { h ->
                val t = tile(h)
                t != null && t.terrain != Terrain.WATER && t.terrain != Terrain.MOUNTAIN &&
                    unitAt(h) == null && cityAt(h) == null
            }
        if (spawn == null) {
            message = "Нет свободной клетки рядом с городом"
            return
        }
        gold -= cost
        val created = GameUnit(nextUnitId++, kind, spawn, PLAYER)
        units += created
        message = if (kind == UnitKind.WARRIOR) "Новый воин готов к походу" else "Новый поселенец готов основать город"
        updateVisibility()
    }

    fun endTurn() {
        if (victory) return
        turn += 1
        val farms = tiles.count { it.improvement == Improvement.FARM }
        val mines = tiles.count { it.improvement == Improvement.MINE }
        val population = cities.sumOf { it.population }
        food += cities.size * 2 + farms
        gold += cities.size * 3 + mines
        science += cities.size * 3

        if (population > 0 && food >= population * 12) {
            food -= population * 12
            cities.forEach { if (it.population < 6) it.population += 1 }
            message = "Население твоих городов выросло"
        } else {
            message = "Ход $turn. Империя развивается"
        }

        units.filter { it.owner == PLAYER }.forEach { it.moves = 1 }
        barbarianTurn()
        checkResearch()
        updateVisibility()
    }

    private fun barbarianTurn() {
        val barbarians = units.filter { it.owner == BARBARIANS }.toList()
        for (barbarian in barbarians) {
            val nearby = units.firstOrNull {
                it.owner == PLAYER && distance(it.hex, barbarian.hex) == 1
            }
            if (nearby != null) {
                nearby.hp -= 1
                if (nearby.hp <= 0) {
                    units.remove(nearby)
                    message = "Варвары уничтожили отряд ${nearby.kind.title.lowercase()}!"
                } else {
                    message = "Варвары атаковали твой отряд"
                }
                continue
            }
            val target = cities.minByOrNull { distance(it.hex, barbarian.hex) }?.hex
                ?: units.filter { it.owner == PLAYER }.minByOrNull { distance(it.hex, barbarian.hex) }?.hex
                ?: continue
            val next = DIRECTIONS.map { Hex(barbarian.hex.q + it.q, barbarian.hex.r + it.r) }
                .filter { h ->
                    val t = tile(h)
                    t != null && t.terrain != Terrain.WATER && t.terrain != Terrain.MOUNTAIN &&
                        unitAt(h) == null && cityAt(h) == null
                }
                .minByOrNull { distance(it, target) }
            if (next != null && distance(next, target) < distance(barbarian.hex, target)) {
                barbarian.hex = next
            }
        }
    }

    private fun checkResearch() {
        while (techIndex < techTree.size && science >= techTree[techIndex].second) {
            val tech = techTree[techIndex].first
            technologies += tech
            techIndex += 1
            gold += 5
            message = "Открыта технология «$tech»! +5 золота"
        }
    }

    private fun generateMap() {
        val random = Random(2026)
        for (q in -4..4) {
            for (r in -4..4) {
                val hex = Hex(q, r)
                if (distance(hex, Hex(0, 0)) > 4) continue
                val terrain = if (distance(hex, Hex(0, 0)) <= 2) {
                    when (random.nextInt(100)) {
                        in 0..17 -> Terrain.FOREST
                        in 18..32 -> Terrain.HILLS
                        in 33..38 -> Terrain.DESERT
                        else -> Terrain.PLAINS
                    }
                } else {
                    when (random.nextInt(100)) {
                        in 0..17 -> Terrain.WATER
                        in 18..38 -> Terrain.FOREST
                        in 39..57 -> Terrain.HILLS
                        in 58..67 -> Terrain.MOUNTAIN
                        in 68..77 -> Terrain.DESERT
                        else -> Terrain.PLAINS
                    }
                }
                tiles += Tile(hex, terrain)
            }
        }
        listOf(Hex(0, 0), Hex(0, 1), Hex(1, 0), Hex(-1, 0), Hex(1, -1), Hex(-1, 1))
            .forEach { h -> tile(h)?.let { it.terrain = Terrain.PLAINS } }
    }

    private fun updateVisibility() {
        tiles.forEach { it.visible = false }
        val sources = units.filter { it.owner == PLAYER }.map { it.hex } + cities.map { it.hex }
        for (source in sources) {
            tiles.filter { distance(it.hex, source) <= 2 }.forEach {
                it.discovered = true
                it.visible = true
            }
        }
    }

    fun score(): Int = cities.size * 100 + units.count { it.owner == PLAYER } * 15 + technologies.size * 25 + turn * 2
    fun nextTechnology(): String = techTree.getOrNull(techIndex)?.let { "${it.first} · ${it.second - science} науки" } ?: "Все технологии открыты"
}

private enum class Action {
    NONE, FOUND_CITY, MOVE, CANCEL_MOVE, ATTACK, REST,
    RECRUIT_WARRIOR, RECRUIT_SETTLER, FARM, MINE
}

private data class ButtonHit(
    val rect: RectF = RectF(),
    val label: String = "",
    val action: Action = Action.NONE,
    val enabled: Boolean = false
)

private class CivilizationView(context: Context) : View(context) {
    private val game = GameEngine()
    private val densityScale = resources.displayMetrics.density
    private var selectedHex = Hex(0, 0)
    private var selectedUnitId: Int? = 1
    private var moveMode = false
    private var mapRect = RectF()
    private var leftButton = ButtonHit()
    private var rightButton = ButtonHit()
    private var endTurnRect = RectF()

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 24, 32) }
    private val panelStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(55, 72, 81)
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width / densityScale
        val h = height / densityScale
        canvas.save()
        canvas.scale(densityScale, densityScale)
        canvas.drawRect(0f, 0f, w, h, backgroundPaint)
        drawHeader(canvas, w)
        drawMap(canvas, w, h)
        drawSelection(canvas, w)
        drawActionButtons(canvas, w)
        drawEndTurn(canvas, w, h)
        canvas.restore()
    }

    private fun drawHeader(canvas: Canvas, w: Float) {
        drawText(canvas, "EMPIRE  /  RISE", 18f, 24f, 10f, Color.rgb(232, 185, 91), true)
        drawText(canvas, "Восхождение империй", 18f, 48f, 20f, Color.rgb(243, 240, 228), true)
        val turnLabel = if (game.victory) "ПОБЕДА" else "ХОД ${game.turn}"
        val badge = RectF(w - 96f, 15f, w - 14f, 42f)
        drawRound(canvas, badge, 13f, Color.rgb(51, 65, 72))
        drawCentered(canvas, turnLabel, badge.centerX(), 32f, 11f, Color.rgb(242, 207, 135), true)

        val statsTop = 61f
        val gap = 7f
        val chipW = (w - 36f - gap * 2f) / 3f
        drawStatChip(canvas, 14f, statsTop, chipW, "ЗОЛОТО", game.gold.toString(), "◈")
        drawStatChip(canvas, 14f + chipW + gap, statsTop, chipW, "ЕДА", game.food.toString(), "◆")
        drawStatChip(canvas, 14f + (chipW + gap) * 2f, statsTop, chipW, "НАУКА", game.science.toString(), "✦")

        val banner = RectF(14f, 99f, w - 14f, 123f)
        drawRound(canvas, banner, 9f, if (moveMode) Color.rgb(89, 67, 39) else Color.rgb(34, 52, 58))
        val bannerText = when {
            game.victory -> "ТРИ ГОРОДА ОСНОВАНЫ · ТЫ ПОБЕДИЛ"
            moveMode -> "ВЫБЕРИ СОСЕДНЮЮ КЛЕТКУ ДЛЯ ПЕРЕХОДА"
            game.cities.isEmpty() -> "ЦЕЛЬ: ОСНОВАТЬ ПЕРВЫЙ ГОРОД"
            else -> game.message.uppercase()
        }
        drawCentered(canvas, bannerText, w / 2f, 115f, 9f, Color.rgb(235, 225, 203), true)
    }

    private fun drawStatChip(canvas: Canvas, x: Float, y: Float, width: Float, title: String, value: String, symbol: String) {
        val rect = RectF(x, y, x + width, y + 29f)
        drawRound(canvas, rect, 8f, Color.rgb(31, 45, 54))
        drawText(canvas, symbol, x + 8f, y + 19f, 12f, Color.rgb(232, 185, 91), true)
        drawText(canvas, title, x + 25f, y + 11f, 7f, Color.rgb(145, 164, 169), true)
        drawText(canvas, value, x + 25f, y + 23f, 11f, Color.rgb(246, 243, 232), true)
    }

    private fun drawMap(canvas: Canvas, w: Float, h: Float) {
        val top = 131f
        val bottom = min(h * 0.62f, h - 285f).coerceAtLeast(top + 130f)
        mapRect = RectF(12f, top, w - 12f, bottom)
        drawRound(canvas, mapRect, 15f, Color.rgb(24, 36, 44))
        canvas.drawRoundRect(mapRect, 15f, 15f, panelStroke)
        drawText(canvas, "КАРТА МИРА", mapRect.left + 13f, mapRect.top + 17f, 9f, Color.rgb(159, 178, 179), true)
        drawText(canvas, "${game.tiles.size} ГЕКСОВ", mapRect.right - 13f, mapRect.top + 17f, 8f, Color.rgb(113, 140, 148), true, Paint.Align.RIGHT)

        val centerX = mapRect.centerX()
        val centerY = mapRect.centerY() + 8f
        val radius = min((mapRect.width() - 34f) / 14f, (mapRect.height() - 37f) / 15.65f).coerceIn(11f, 25f)
        for (tile in game.tiles) {
            val point = hexCenter(tile.hex, centerX, centerY, radius)
            drawTile(canvas, tile, point.first, point.second, radius)
        }

        drawText(canvas, "ЛЕС ♣   ХОЛМЫ ⌃   ГОРЫ ▲   ВОДА ≈", mapRect.left + 13f, mapRect.bottom - 8f, 7f, Color.rgb(126, 149, 151), false)
    }

    private fun drawTile(canvas: Canvas, tile: Tile, cx: Float, cy: Float, radius: Float) {
        val path = hexPath(cx, cy, radius)
        val visible = tile.visible
        val fill = if (!tile.discovered) Color.rgb(20, 31, 39) else tile.terrain.color
        fillPaint.color = fill
        canvas.drawPath(path, fillPaint)
        strokePaint.color = if (tile.hex == selectedHex) Color.rgb(246, 207, 117) else Color.argb(150, 21, 35, 40)
        strokePaint.strokeWidth = if (tile.hex == selectedHex) 2f else 1f
        canvas.drawPath(path, strokePaint)

        if (tile.discovered) {
            if (!visible) {
                fillPaint.color = Color.argb(130, 13, 23, 31)
                canvas.drawPath(path, fillPaint)
            } else {
                drawCentered(canvas, tile.terrain.marker, cx, cy + 4f, radius * 0.72f, Color.argb(225, 244, 241, 220), true)
                tile.improvement?.let {
                    drawRound(canvas, RectF(cx - 10f, cy + radius * 0.33f, cx + 10f, cy + radius * 0.33f + 10f), 4f, Color.rgb(232, 185, 91))
                    drawCentered(canvas, if (it == Improvement.FARM) "F" else "M", cx, cy + radius * 0.33f + 7.5f, 7f, Color.rgb(32, 40, 37), true)
                }
                val city = game.cityAt(tile.hex)
                if (city != null) {
                    fillPaint.color = Color.rgb(230, 184, 91)
                    canvas.drawCircle(cx, cy - radius * 0.2f, radius * 0.36f, fillPaint)
                    drawCentered(canvas, "⌂", cx, cy - radius * 0.05f, radius * 0.58f, Color.rgb(42, 48, 48), true)
                }
                val unit = game.unitAt(tile.hex)
                if (unit != null) {
                    val color = if (unit.owner == GameEngine.PLAYER) {
                        if (unit.kind == UnitKind.SETTLER) Color.rgb(239, 215, 164) else Color.rgb(118, 184, 218)
                    } else Color.rgb(202, 83, 75)
                    fillPaint.color = color
                    canvas.drawCircle(cx + radius * 0.53f, cy - radius * 0.49f, radius * 0.31f, fillPaint)
                    drawCentered(canvas, unit.kind.marker, cx + radius * 0.53f, cy - radius * 0.37f, radius * 0.39f, Color.rgb(25, 34, 39), true)
                }
            }
        } else {
            drawCentered(canvas, "?", cx, cy + 4f, radius * 0.6f, Color.rgb(82, 102, 111), true)
        }
    }

    private fun drawSelection(canvas: Canvas, w: Float) {
        val rect = RectF(14f, mapRect.bottom + 9f, w - 14f, mapRect.bottom + 91f)
        drawRound(canvas, rect, 13f, Color.rgb(27, 40, 49))
        canvas.drawRoundRect(rect, 13f, 13f, panelStroke)

        val unit = game.unitById(selectedUnitId)?.takeIf { it.owner == GameEngine.PLAYER }
        val city = game.cityAt(selectedHex)
        val tile = game.tile(selectedHex)
        val title: String
        val subtitle: String
        when {
            moveMode && unit != null -> {
                title = "Куда отправить: ${unit.kind.title.lowercase()}"
                subtitle = "Коснись соседнего открытого гекса, чтобы перейти"
            }
            unit != null && selectedHex == unit.hex -> {
                title = "${unit.kind.title} · здоровье ${unit.hp}/2"
                subtitle = if (unit.kind == UnitKind.SETTLER) "Основывает новые города · перемещений: ${unit.moves}" else "Защищает земли и сражается с варварами · ходов: ${unit.moves}"
            }
            city != null -> {
                title = "Город ${city.name} · население ${city.population}"
                subtitle = "Производит еду, золото и науку каждый ход"
            }
            tile == null || !tile.discovered -> {
                title = "Неизведанная территория"
                subtitle = "Отправь отряд, чтобы открыть эту часть карты"
            }
            else -> {
                title = tile.terrain.title + (tile.improvement?.let { " · ${it.title}" } ?: "")
                subtitle = when {
                    !tile.visible -> "Разведанная местность · сейчас скрыта туманом войны"
                    unit != null -> "Выбран ${unit.kind.title.lowercase()} · выбери действие ниже"
                    else -> "${tile.terrain.title} · ${if (game.canImprove(selectedHex)) "рядом с городом можно строить улучшения" else "найди подходящее место для поселения"}"
                }
            }
        }
        drawText(canvas, title, rect.left + 13f, rect.top + 27f, 13f, Color.rgb(245, 240, 226), true)
        drawText(canvas, subtitle, rect.left + 13f, rect.top + 49f, 9f, Color.rgb(159, 176, 178), false)
        drawText(canvas, "${game.cities.size} ГОРОД(А)  ·  ${game.score()} ОЧКОВ", rect.left + 13f, rect.bottom - 11f, 8f, Color.rgb(215, 181, 111), true)
    }

    private fun drawActionButtons(canvas: Canvas, w: Float) {
        val top = mapRect.bottom + 100f
        val bottom = top + 55f
        val leftRect = RectF(14f, top, w / 2f - 5f, bottom)
        val rightRect = RectF(w / 2f + 5f, top, w - 14f, bottom)
        val unit = game.unitById(selectedUnitId)?.takeIf { it.owner == GameEngine.PLAYER }
        val city = game.cityAt(selectedHex)

        if (moveMode) {
            leftButton = ButtonHit(leftRect, "ОТМЕНА", Action.CANCEL_MOVE, true)
            rightButton = ButtonHit(rightRect, "ВЫБЕРИ ГЕКС", Action.NONE, false)
        } else if (unit != null) {
            when (unit.kind) {
                UnitKind.SETTLER -> {
                    leftButton = ButtonHit(leftRect, "ОСНОВАТЬ ГОРОД", Action.FOUND_CITY, game.canFound(unit))
                    rightButton = ButtonHit(rightRect, "ПЕРЕМЕСТИТЬ", Action.MOVE, unit.moves > 0)
                }
                UnitKind.WARRIOR -> {
                    val attack = game.canAttack(unit)
                    leftButton = ButtonHit(leftRect, if (attack) "АТАКОВАТЬ" else "ПЕРЕМЕСТИТЬ", if (attack) Action.ATTACK else Action.MOVE, unit.moves > 0)
                    rightButton = ButtonHit(rightRect, "УКРЕПИТЬСЯ", Action.REST, unit.hp < 2 || unit.moves > 0)
                }
                UnitKind.BARBARIAN -> {
                    leftButton = ButtonHit(leftRect, "ВРАГ", Action.NONE, false)
                    rightButton = ButtonHit(rightRect, "", Action.NONE, false)
                }
            }
        } else if (city != null) {
            leftButton = ButtonHit(leftRect, "ВОИН · 25 ◈", Action.RECRUIT_WARRIOR, game.gold >= 25)
            rightButton = ButtonHit(rightRect, "ПОСЕЛЕНЕЦ · 45 ◈", Action.RECRUIT_SETTLER, game.gold >= 45)
        } else if (game.canImprove(selectedHex)) {
            leftButton = ButtonHit(leftRect, "ФЕРМА · 12 ◈", Action.FARM, game.gold >= 12)
            rightButton = ButtonHit(rightRect, "РУДНИК · 12 ◈", Action.MINE, game.gold >= 12)
        } else {
            leftButton = ButtonHit(leftRect, "НЕТ ДЕЙСТВИЙ", Action.NONE, false)
            rightButton = ButtonHit(rightRect, "", Action.NONE, false)
        }

        drawActionButton(canvas, leftButton)
        if (rightButton.label.isNotBlank()) drawActionButton(canvas, rightButton)
    }

    private fun drawActionButton(canvas: Canvas, button: ButtonHit) {
        val color = when {
            !button.enabled -> Color.rgb(42, 54, 61)
            button.action == Action.FOUND_CITY || button.action == Action.ATTACK -> Color.rgb(125, 82, 49)
            else -> Color.rgb(57, 82, 82)
        }
        drawRound(canvas, button.rect, 10f, color)
        drawCentered(canvas, button.label, button.rect.centerX(), button.rect.centerY() + 4f, 9f,
            if (button.enabled) Color.rgb(248, 239, 218) else Color.rgb(115, 132, 137), true)
    }

    private fun drawEndTurn(canvas: Canvas, w: Float, h: Float) {
        endTurnRect = RectF(14f, h - 65f, w - 14f, h - 10f)
        drawRound(canvas, endTurnRect, 13f, if (game.victory) Color.rgb(116, 105, 62) else Color.rgb(197, 149, 70))
        drawCentered(canvas, if (game.victory) "ИМПЕРИЯ ПРОЦВЕТАЕТ" else "ЗАВЕРШИТЬ ХОД   ›", endTurnRect.centerX(), endTurnRect.centerY() + 4f,
            13f, Color.rgb(31, 39, 39), true)
        val research = game.nextTechnology()
        drawText(canvas, "НАУКА: $research", 18f, h - 72f, 7f, Color.rgb(135, 157, 159), false)
    }

    private fun handleAction(button: ButtonHit) {
        if (!button.enabled) return
        when (button.action) {
            Action.FOUND_CITY -> game.foundCity(selectedUnitId)
            Action.MOVE -> moveMode = true
            Action.CANCEL_MOVE -> moveMode = false
            Action.ATTACK -> game.attackNearest(selectedUnitId)
            Action.REST -> game.rest(selectedUnitId)
            Action.RECRUIT_WARRIOR -> game.recruit(game.cityAt(selectedHex)?.id, UnitKind.WARRIOR)
            Action.RECRUIT_SETTLER -> game.recruit(game.cityAt(selectedHex)?.id, UnitKind.SETTLER)
            Action.FARM -> game.buildImprovement(selectedHex, Improvement.FARM)
            Action.MINE -> game.buildImprovement(selectedHex, Improvement.MINE)
            Action.NONE -> Unit
        }
        invalidate()
    }

    private fun selectMapHex(hex: Hex) {
        if (moveMode) {
            val moved = game.moveUnit(selectedUnitId, hex)
            moveMode = false
            if (moved) selectedHex = game.unitById(selectedUnitId)?.hex ?: hex
            invalidate()
            return
        }
        val ownUnit = game.unitAt(hex, GameEngine.PLAYER)
        if (ownUnit != null) {
            selectedUnitId = ownUnit.id
            selectedHex = hex
        } else {
            selectedHex = hex
            if (game.cityAt(hex) != null) selectedUnitId = null
            else if (game.unitAt(hex, GameEngine.BARBARIANS) == null) {
                if (game.unitById(selectedUnitId) == null) selectedUnitId = null
            }
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val x = event.x / densityScale
            val y = event.y / densityScale
            when {
                endTurnRect.contains(x, y) -> {
                    if (!game.victory) game.endTurn()
                    moveMode = false
                    invalidate()
                }
                leftButton.rect.contains(x, y) -> handleAction(leftButton)
                rightButton.rect.contains(x, y) -> handleAction(rightButton)
                mapRect.contains(x, y) -> hitTestMap(x, y)?.let { selectMapHex(it) }
            }
        }
        return true
    }

    private fun hitTestMap(x: Float, y: Float): Hex? {
        val centerX = mapRect.centerX()
        val centerY = mapRect.centerY() + 8f
        val radius = min((mapRect.width() - 34f) / 14f, (mapRect.height() - 37f) / 15.65f).coerceIn(11f, 25f)
        return game.tiles.asReversed().firstOrNull { tile ->
            val point = hexCenter(tile.hex, centerX, centerY, radius)
            val dx = abs(x - point.first)
            val dy = abs(y - point.second)
            val halfHeight = radius * sqrt(3f) / 2f
            dx <= radius && dy <= halfHeight && (dx <= radius / 2f || dy <= halfHeight * (2f - 2f * dx / radius))
        }?.hex
    }

    private fun hexCenter(hex: Hex, centerX: Float, centerY: Float, radius: Float): Pair<Float, Float> {
        return Pair(centerX + radius * 1.5f * hex.q, centerY + radius * sqrt(3f) * (hex.r + hex.q / 2f))
    }

    private fun hexPath(cx: Float, cy: Float, radius: Float): Path {
        val path = Path()
        for (i in 0..5) {
            val angle = Math.toRadians((i * 60).toDouble())
            val x = cx + radius * cos(angle).toFloat()
            val y = cy + radius * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun drawRound(canvas: Canvas, rect: RectF, radius: Float, color: Int) {
        fillPaint.color = color
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        bold: Boolean,
        align: Paint.Align = Paint.Align.LEFT
    ) {
        textPaint.textSize = size
        textPaint.color = color
        textPaint.textAlign = align
        textPaint.typeface = android.graphics.Typeface.create(
            "sans-serif",
            if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
        )
        canvas.drawText(text, x, y, textPaint)
    }

    private fun drawCentered(canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean) {
        drawText(canvas, text, x, y, size, color, bold, Paint.Align.CENTER)
    }
}
