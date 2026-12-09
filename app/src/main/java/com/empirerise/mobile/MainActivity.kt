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
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private var activeGameView: CivilizationView? = null
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(16, 24, 32)
        window.navigationBarColor = Color.rgb(16, 24, 32)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        activeGameView = CivilizationView(this)
        setContentView(activeGameView)
    }

    @Deprecated("Use in-game navigation")
    override fun onBackPressed() {
        activeGameView?.handleBack()
    }
}

internal data class Hex(val q: Int, val r: Int)

internal enum class Terrain(val title: String, val marker: String, val color: Int) {
    PLAINS("Равнина", "·", Color.rgb(105, 145, 91)),
    FOREST("Лес", "♣", Color.rgb(48, 105, 72)),
    HILLS("Холмы", "⌃", Color.rgb(153, 133, 87)),
    MOUNTAIN("Горы", "▲", Color.rgb(119, 130, 139)),
    WATER("Вода", "≈", Color.rgb(54, 119, 158)),
    DESERT("Пустыня", "∙", Color.rgb(194, 160, 102)),
    JUNGLE("Джунгли", "♣", Color.rgb(57, 111, 66)),
    TUNDRA("Тундра", "❄", Color.rgb(132, 157, 157)),
    MARSH("Болото", "≋", Color.rgb(79, 117, 98))
}

internal enum class UnitKind(val title: String, val marker: String) {
    SETTLER("Поселенец", "С"),
    WARRIOR("Воин", "В"),
    BARBARIAN("Варвар", "!")
}

internal enum class Improvement(val title: String) {
    FARM("Ферма"), MINE("Рудник")
}

internal data class Tile(
    val hex: Hex,
    var terrain: Terrain,
    var discovered: Boolean = false,
    var visible: Boolean = false,
    var improvement: Improvement? = null,
    var resource: StrategicResource? = null,
    var river: Boolean = false,
    var wonder: String? = null
)

internal data class GameUnit(
    val id: Int,
    val kind: UnitKind,
    var hex: Hex,
    val owner: Int,
    var hp: Int = 2,
    var moves: Int = 1
)

internal data class City(
    val id: Int,
    val name: String,
    val hex: Hex,
    var population: Int = 1,
    var owner: Int = GameEngine.PLAYER,
    var defense: Int = 3
)

internal class GameEngine(val radius: Int = 4, val difficulty: Int = 1, val seed: Int = 2026) {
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
    val rivals = mutableListOf<RivalNation>()
    val discoveredWonders = mutableSetOf<String>()

    var turn = 1
        private set
    var gold = if (difficulty == 0) 70 else if (difficulty == 2) 35 else 50
        private set
    var food = 0
        private set
    var science = 0
        private set
    var culture = 0
        private set
    var message = "Выбери поселенца и найди место для столицы"
        private set
    var victory = false
        private set
    var victoryType: String? = null
        private set
    private var nextUnitId = 1
    private var nextCityId = 1
    private var techIndex = 0

    private val techTree = listOf(
        "Земледелие" to 12,
        "Гончарное дело" to 24,
        "Письменность" to 42,
        "Обработка бронзы" to 64,
        "Колесо" to 88,
        "Валюта" to 116,
        "Архитектура" to 148,
        "Математика" to 184,
        "Инженерное дело" to 222,
        "Образование" to 264,
        "Компас" to 310,
        "Банковское дело" to 360,
        "Порох" to 420,
        "Печатный станок" to 490,
        "Астрономия" to 570
    )

    init {
        generateMap()
        units += GameUnit(nextUnitId++, UnitKind.SETTLER, Hex(0, 0), PLAYER)
        units += GameUnit(nextUnitId++, UnitKind.WARRIOR, Hex(0, 1), PLAYER)
        units += GameUnit(nextUnitId++, UnitKind.BARBARIAN, Hex(0, -radius), BARBARIANS, hp = if (difficulty == 2) 3 else 2)
        setupRivalCivilizations()
        updateVisibility()
    }

    fun currentSeason(): String = listOf("Весна", "Лето", "Осень", "Зима")[(turn - 1) % 4]

    fun currentEra(): String = when {
        technologies.size >= 12 -> "Возрождение"
        technologies.size >= 8 -> "Средневековье"
        technologies.size >= 5 -> "Классика"
        else -> "Древность"
    }

    fun tile(hex: Hex): Tile? = tiles.firstOrNull { it.hex == hex }
    fun cityAt(hex: Hex): City? = cities.firstOrNull { it.hex == hex }
    fun unitAt(hex: Hex, owner: Int? = null): GameUnit? =
        units.firstOrNull { it.hex == hex && (owner == null || it.owner == owner) }
    fun unitById(id: Int?): GameUnit? = units.firstOrNull { it.id == id }

    fun distance(a: Hex, b: Hex): Int = NativeEngine.hexDistance(a.q, a.r, b.q, b.r)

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
        val names = listOf("Новгород", "Рассвет", "Златоград", "Северин", "Аурелия", "Вольный")
        val name = names[playerCities().size % names.size]
        cities += City(nextCityId++, name, settler.hex, owner = PLAYER)
        units.remove(settler)
        message = "$name основан! Город приносит ресурсы каждый ход"
        updateVisibility()
    }

    fun canMove(unit: GameUnit?, target: Hex): Boolean {
        if (unit == null || unit.owner != PLAYER || unit.moves <= 0) return false
        if (distance(unit.hex, target) != 1) return false
        val targetTile = tile(target) ?: return false
        if (targetTile.terrain == Terrain.WATER || targetTile.terrain == Terrain.MOUNTAIN) return false
        if (unitAt(target, PLAYER) != null || cities.any { it.hex == target }) return false
        val enemyUnit = unitAt(target)
        if (enemyUnit != null) return unit.kind == UnitKind.WARRIOR &&
            (enemyUnit.owner == BARBARIANS || rivals.any { it.profile.id == enemyUnit.owner && it.atWar })
        return true
    }

    fun moveUnit(unitId: Int?, target: Hex): Boolean {
        val unit = unitById(unitId) ?: return false
        if (!canMove(unit, target)) {
            message = "Нельзя перейти на эту клетку"
            return false
        }
        val enemy = unitAt(target)
        if (enemy != null && (enemy.owner == BARBARIANS || rivals.any { it.profile.id == enemy.owner && it.atWar })) {
            attack(unit, enemy)
            updateVisibility()
            return true
        }
        unit.hex = target
        unit.moves = 0
        message = "${unit.kind.title}: перемещение выполнено"
        updateVisibility()
        return true
    }

    fun canSiege(unit: GameUnit?): Boolean =
        unit != null && unit.owner == PLAYER && unit.kind == UnitKind.WARRIOR && unit.moves > 0 &&
            cities.any { city -> city.owner != PLAYER && distance(city.hex, unit.hex) == 1 &&
                rivals.any { it.profile.id == city.owner && it.atWar } }

    fun siegeNearestCity(unitId: Int?): Boolean {
        val unit = unitById(unitId) ?: return false
        if (!canSiege(unit)) return false
        val target = cities.firstOrNull { city ->
            city.owner != PLAYER && distance(city.hex, unit.hex) == 1 &&
                rivals.any { it.profile.id == city.owner && it.atWar }
        } ?: return false
        target.defense -= 1
        unit.moves = 0
        if (target.defense <= 0) {
            val formerOwner = target.owner
            target.owner = PLAYER
            target.defense = 3
            rivalById(formerOwner)?.let { it.lastAction = "Город " + target.name + " потерян в результате осады" }
            message = "Город " + target.name + " взят! Теперь он принадлежит тебе"
        } else {
            message = "Осада " + target.name + ": оборона " + target.defense + "/3"
        }
        updateVisibility()
        return true
    }

    fun canAttack(unit: GameUnit?): Boolean =
        unit != null && unit.owner == PLAYER && unit.kind == UnitKind.WARRIOR &&
            unit.moves > 0 && units.any { enemy ->
                distance(enemy.hex, unit.hex) == 1 &&
                    (enemy.owner == BARBARIANS || rivals.any { it.profile.id == enemy.owner && it.atWar })
            }

    fun attackNearest(unitId: Int?) {
        val unit = unitById(unitId) ?: return
        val target = units.firstOrNull { enemy ->
            distance(enemy.hex, unit.hex) == 1 &&
                (enemy.owner == BARBARIANS || rivals.any { it.profile.id == enemy.owner && it.atWar })
        }
        if (target == null || !canAttack(unit)) {
            message = "Рядом нет доступной цели"
            return
        }
        attack(unit, target)
        updateVisibility()
    }

    private fun attack(attacker: GameUnit, defender: GameUnit) {
        val attackerDamage = if (attacker.owner == PLAYER) {
            if ("Порох" in technologies) 2 else 1
        } else if ((rivalById(attacker.owner)?.techLevel ?: 0) >= 13) 2 else 1
        defender.hp -= attackerDamage
        attacker.moves = 0
        if (defender.hp <= 0) {
            units.remove(defender)
            if (attacker.owner == PLAYER) {
                gold += if (defender.owner == BARBARIANS) 8 else 4
                message = if (defender.owner == BARBARIANS) "Варвар побеждён! Найдено 8 золота" else "Вражеский отряд выведен из строя"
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
        unit.hp = maxUnitHp(unit)
        unit.moves = 0
        message = "Воин укрепился и восстановил силы"
    }

    fun canImprove(hex: Hex): Boolean {
        val t = tile(hex) ?: return false
        if (!t.discovered || t.terrain == Terrain.WATER || t.terrain == Terrain.MOUNTAIN || t.improvement != null) return false
        if (unitAt(hex, PLAYER) != null || cityAt(hex) != null) return false
        return playerCities().any { distance(it.hex, hex) <= 1 }
    }

    fun buildImprovement(hex: Hex, improvement: Improvement) {
        if (!canImprove(hex)) {
            message = "Улучшения строятся рядом с твоими городами"
            return
        }
        val cost = if ("Инженерное дело" in technologies) 8 else 12
        if (gold < cost) {
            message = "Не хватает золота: нужно " + cost
            return
        }
        tile(hex)?.improvement = improvement
        gold -= cost
        message = if (improvement == Improvement.FARM) "Ферма построена: +1 еды за ход" else "Рудник построен: +1 золота за ход"
    }

    fun recruit(cityId: Int?, kind: UnitKind) {
        val city = cities.firstOrNull { it.id == cityId && it.owner == PLAYER } ?: return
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
        val created = GameUnit(nextUnitId++, kind, spawn, PLAYER,
            hp = if (kind == UnitKind.WARRIOR && "Обработка бронзы" in technologies) 3 else 2)
        units += created
        message = if (kind == UnitKind.WARRIOR) "Новый воин готов к походу" else "Новый поселенец готов основать город"
        updateVisibility()
    }

    fun endTurn() {
        if (victory) return
        turn += 1
        val ownedCities = playerCities()
        val population = ownedCities.sumOf { it.population }
        val controlledResources = tiles.filter { tile ->
            tile.resource != null && ownedCities.any { distance(it.hex, tile.hex) <= 1 }
        }.mapNotNull { it.resource }
        val farmCount = tiles.count { it.improvement == Improvement.FARM }
        val mineCount = tiles.count { it.improvement == Improvement.MINE }
        val wheatAndFish = controlledResources.count { it == StrategicResource.WHEAT || it == StrategicResource.FISH }
        val gems = controlledResources.count { it == StrategicResource.GEMS }
        val controlledTiles = tiles.filter { tile -> ownedCities.any { distance(it.hex, tile.hex) <= 2 } }
        val riverCount = controlledTiles.count { it.river }
        val wonderCount = controlledTiles.count { it.wonder != null }
        val tradePartners = rivals.count { it.tradeTurns > 0 }
        val agricultureBonus = if ("Земледелие" in technologies) ownedCities.size else 0
        val currencyBonus = if ("Валюта" in technologies || "Банковское дело" in technologies) ownedCities.size else 0
        val literacyBonus = if ("Письменность" in technologies || "Образование" in technologies) ownedCities.size else 0
        val mathematicsBonus = if ("Математика" in technologies) ownedCities.size else 0
        val printingBonus = if ("Печатный станок" in technologies) ownedCities.size * 2 else 0
        val astronomyBonus = if ("Астрономия" in technologies) ownedCities.size else 0
        val engineeringMineBonus = if ("Инженерное дело" in technologies) mineCount else 0
        val bankingBonus = if ("Банковское дело" in technologies) ownedCities.size * 2 else 0
        val growthCostPerPopulation = if ("Гончарное дело" in technologies) 10 else 12

        food += ownedCities.size * 2 + farmCount + wheatAndFish + agricultureBonus + riverCount + wonderCount
        gold += ownedCities.size * 3 + mineCount + gems + currencyBonus + bankingBonus + engineeringMineBonus + riverCount + wonderCount * 2
        science += ownedCities.size * 3 + literacyBonus + mathematicsBonus + printingBonus + astronomyBonus + wonderCount * 2
        culture += ownedCities.size + wonderCount * 2
        when (currentSeason()) {
            "Весна" -> food += ownedCities.size
            "Лето" -> gold += ownedCities.size
            "Осень" -> culture += ownedCities.size * 2
            "Зима" -> science += ownedCities.size
        }

        if (population > 0 && food >= population * growthCostPerPopulation) {
            food -= population * growthCostPerPopulation
            ownedCities.forEach { if (it.population < maxPopulation()) it.population += 1 }
            message = "Население твоих городов выросло"
        } else {
            message = "Ход " + turn + ". Империя развивается"
        }
        if (turn % 4 == 0) {
            when (NativeEngine.seededRoll(seed + turn, turn, 83, 0) % 4) {
                0 -> { food += 12; message = "Благодатный урожай! +12 еды" }
                1 -> { gold += 14; message = "Купеческий караван! +14 золота" }
                2 -> { science += 12; message = "Небесные наблюдатели! +12 науки" }
                else -> { culture += 14; message = "Праздник фонарей! +14 культуры" }
            }
        }

        units.filter { it.owner == PLAYER }.forEach { it.moves = 1 }
        barbarianTurn()
        advanceRivalTurns()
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


    private fun setupRivalCivilizations() {
        rivals.clear()
        val startingSites = listOf(Hex(radius, 0), Hex(-radius, 0), Hex(0, radius))
        NationCatalog.rivals.forEachIndexed { index, profile ->
            val rival = RivalNation(
                profile = profile,
                gold = 55 + profile.commerce / 3,
                relation = when (index) { 0 -> 12; 1 -> 4; else -> -8 },
                aiMood = when (index) {
                    0 -> "Ищет торговых партнёров"
                    1 -> "Изучает новые земли"
                    else -> "Оценивает военную силу соседей"
                }
            )
            rivals += rival
            val site = startingSites[index]
            tile(site)?.let { it.terrain = Terrain.PLAINS; it.resource = null }
            cities += City(nextCityId++, profile.name, site, population = 2, owner = profile.id)
            val spawn = DIRECTIONS.map { Hex(site.q + it.q, site.r + it.r) }
                .firstOrNull { candidate ->
                    val t = tile(candidate)
                    t != null && t.terrain != Terrain.WATER && t.terrain != Terrain.MOUNTAIN &&
                        unitAt(candidate) == null && cityAt(candidate) == null
                }
            if (spawn != null) units += GameUnit(nextUnitId++, UnitKind.WARRIOR, spawn, profile.id)
        }
        tile(Hex(0, -radius))?.let { it.terrain = Terrain.PLAINS; it.resource = null }
    }

    fun rivalById(id: Int): RivalNation? = rivals.firstOrNull { it.profile.id == id }
    fun playerCities(): List<City> = cities.filter { it.owner == PLAYER }
    fun rivalCities(id: Int): List<City> = cities.filter { it.owner == id }
    fun playerArmySize(): Int = units.count { it.owner == PLAYER && it.kind == UnitKind.WARRIOR }
    fun rivalArmySize(id: Int): Int = units.count { it.owner == id && it.kind == UnitKind.WARRIOR }
    fun maxUnitHp(unit: GameUnit): Int = when {
        unit.kind != UnitKind.WARRIOR -> 2
        unit.owner == PLAYER && "Обработка бронзы" in technologies -> 3
        (rivalById(unit.owner)?.techLevel ?: 0) >= 4 -> 3
        else -> 2
    }

    private fun maxPopulation(): Int = if ("Архитектура" in technologies) 8 else 6

    fun diplomacyText(id: Int): String {
        val rival = rivalById(id) ?: return "Цивилизация неизвестна"
        return rival.relationshipName() + " · " + rival.relation + "/100"
    }

    fun signTradeAgreement(id: Int): Boolean {
        val rival = rivalById(id) ?: return false
        if (rival.atWar) { message = "Торговля невозможна во время войны"; return false }
        if (rival.tradeTurns > 0) { message = "Торговый договор уже действует ещё " + rival.tradeTurns + " ходов"; return false }
        if (gold < 15) { message = "Для торгового договора нужно 15 золота"; return false }
        val acceptance = rival.relation + rival.profile.commerce / 4
        if (acceptance < -5) {
            rival.relation = (rival.relation - 2).coerceAtLeast(-100)
            rival.lastAction = "Отклонил торговое предложение"
            message = rival.profile.name + " отказался от сделки"
            return false
        }
        gold -= 15
        rival.gold += 15
        rival.tradeTurns = 10
        rival.relation = (rival.relation + 8).coerceAtMost(100)
        rival.lastAction = "Заключён торговый договор на 10 ходов"
        message = "Торговля с " + rival.profile.name + ": +2 золота и +1 наука за ход"
        return true
    }

    fun signNonAggression(id: Int): Boolean {
        val rival = rivalById(id) ?: return false
        if (rival.atWar || rival.allianceTurns > 0) { message = "Сейчас нельзя заключить этот договор"; return false }
        if (rival.nonAggressionTurns > 0) { message = "Договор о ненападении уже действует"; return false }
        if (gold < 10) { message = "Для договора нужно 10 золота"; return false }
        if (rival.relation < -35) {
            rival.lastAction = "Отказался гарантировать безопасность границ"
            message = rival.profile.name + " не доверяет тебе"
            return false
        }
        gold -= 10
        rival.nonAggressionTurns = 10
        rival.relation = (rival.relation + 14).coerceAtMost(100)
        rival.lastAction = "Договор о ненападении на 10 ходов"
        rival.aiMood = "Соблюдает дипломатические обязательства"
        message = "Подписан договор о ненападении с " + rival.profile.name
        return true
    }

    fun signAlliance(id: Int): Boolean {
        val rival = rivalById(id) ?: return false
        if (rival.atWar || rival.relation < 55 || rival.tradeTurns <= 0 || rival.nonAggressionTurns <= 0) {
            message = "Для союза нужны хорошие отношения, торговля и договор о ненападении"
            return false
        }
        rival.allianceTurns = 15
        rival.relation = (rival.relation + 20).coerceAtMost(100)
        rival.lastAction = "Заключён союз на 15 ходов"
        rival.aiMood = "Считает твою державу союзником"
        message = rival.profile.name + " вступил с тобой в союз"
        return true
    }

    fun sendDiplomaticGift(id: Int): Boolean {
        val rival = rivalById(id) ?: return false
        if (rival.atWar) { message = "Во время войны подарки не принимаются"; return false }
        if (gold < 20) { message = "Нужно 20 золота для дипломатического дара"; return false }
        gold -= 20
        rival.gold += 20
        rival.relation = (rival.relation + 22).coerceAtMost(100)
        rival.lastAction = "Получил дипломатический дар"
        rival.aiMood = "Благосклонно относится к твоей державе"
        message = "Дар укрепил отношения с " + rival.profile.name + ": +22 доверия"
        return true
    }

    fun declareWar(id: Int): Boolean {
        val rival = rivalById(id) ?: return false
        if (rival.atWar) { message = "Война уже идёт"; return false }
        rival.atWar = true
        rival.tradeTurns = 0
        rival.nonAggressionTurns = 0
        rival.allianceTurns = 0
        rival.relation = -100
        rival.lastAction = "Объявлена война"
        rival.aiMood = "Мобилизует войска и ищет слабые границы"
        message = "Война объявлена державе " + rival.profile.name
        return true
    }

    fun offerPeace(id: Int): Boolean {
        val rival = rivalById(id) ?: return false
        if (!rival.atWar) { message = "Между державами и так мир"; return false }
        val playerPower = playerArmySize() + playerCities().size * 2
        val rivalPower = rivalArmySize(id) + rivalCities(id).size * 2
        val tribute = if (playerPower < rivalPower) 35 else 15
        if (gold < tribute && rival.relation <= -85) {
            message = "Соперник не готов к миру. Для предложения нужно " + tribute + " золота"
            return false
        }
        if (gold >= tribute) { gold -= tribute; rival.gold += tribute }
        rival.atWar = false
        rival.nonAggressionTurns = 5
        rival.relation = -25
        rival.lastAction = "Мирное соглашение подписано"
        rival.aiMood = "Восстанавливает торговлю и города"
        message = "Мир с " + rival.profile.name + " восстановлен"
        return true
    }

    private fun aiCanStand(hex: Hex, owner: Int): Boolean {
        val ground = tile(hex) ?: return false
        if (ground.terrain == Terrain.WATER || ground.terrain == Terrain.MOUNTAIN) return false
        if (cityAt(hex) != null) return false
        return unitAt(hex) == null
    }

    private fun aiExpansionScore(hex: Hex, owner: Int): Int {
        val ground = tile(hex) ?: return Int.MIN_VALUE
        if (ground.terrain == Terrain.WATER || ground.terrain == Terrain.MOUNTAIN || cityAt(hex) != null)
            return Int.MIN_VALUE
        val occupant = unitAt(hex)
        if (occupant != null && occupant.owner != owner) return Int.MIN_VALUE
        val ownCities = rivalCities(owner)
        val enemyCities = cities.filter { it.owner != owner && it.owner != BARBARIANS }
        val terrainValue = when (ground.terrain) {
            Terrain.PLAINS -> 14
            Terrain.FOREST -> 10
            Terrain.HILLS -> 12
            Terrain.DESERT -> 4
            Terrain.JUNGLE -> 7
            Terrain.TUNDRA -> 3
            Terrain.MARSH -> 4
            Terrain.MOUNTAIN, Terrain.WATER -> -100
        }
        val resourceValue = when (ground.resource) {
            StrategicResource.WHEAT -> 8
            StrategicResource.IRON, StrategicResource.HORSES -> 9
            StrategicResource.GEMS -> 7
            StrategicResource.FISH -> 4
            null -> 0
        }
        val spacing = ownCities.minOfOrNull { distance(it.hex, hex) } ?: 0
        val competition = enemyCities.minOfOrNull { distance(it.hex, hex) } ?: 6
        return terrainValue + resourceValue + min(spacing, 6) * 2 + min(competition, 6)
    }

    private fun aiFoundCity(settler: GameUnit, rival: RivalNation) {
        val ownerCities = rivalCities(rival.profile.id)
        val ground = tile(settler.hex) ?: return
        if (ground.terrain == Terrain.WATER || ground.terrain == Terrain.MOUNTAIN ||
            cityAt(settler.hex) != null || ownerCities.any { distance(it.hex, settler.hex) < 3 }) return
        val names = listOf("Торнхольм", "Элдория", "Каменный Предел", "Лесная Гавань", "Астэр")
        val name = names[(ownerCities.size + rival.profile.id) % names.size]
        cities += City(nextCityId++, name, settler.hex, population = 1, owner = rival.profile.id)
        units.remove(settler)
        rival.lastAction = "Основан город " + name
        rival.aiMood = "Расширяет границы и развивает поселения"
    }

    private fun recruitForRival(rival: RivalNation, kind: UnitKind) {
        val ownerCities = rivalCities(rival.profile.id)
        val price = if (kind == UnitKind.SETTLER) 42 else 28
        if (rival.gold < price || ownerCities.isEmpty()) return
        val spawn = ownerCities.asSequence().flatMap { city ->
            DIRECTIONS.asSequence().map { direction -> Hex(city.hex.q + direction.q, city.hex.r + direction.r) }
        }.firstOrNull { aiCanStand(it, rival.profile.id) }
        if (spawn != null) {
            rival.gold -= price
            units += GameUnit(nextUnitId++, kind, spawn, rival.profile.id,
                hp = if (kind == UnitKind.WARRIOR && rival.techLevel >= 4) 3 else 2)
        }
    }

    private fun advanceRivalTurns() {
        for (rival in rivals) {
            val owner = rival.profile.id
            var ownerCities = rivalCities(owner)
            if (ownerCities.isEmpty()) continue

            if (rival.tradeTurns > 0) {
                rival.gold += 2
                gold += 2
                science += 1
                rival.tradeTurns -= 1
            }
            if (rival.nonAggressionTurns > 0) rival.nonAggressionTurns -= 1
            if (rival.allianceTurns > 0) rival.allianceTurns -= 1

            val rivalResources = tiles.filter { tile ->
                tile.resource != null && ownerCities.any { distance(it.hex, tile.hex) <= 1 }
            }.mapNotNull { it.resource }
            rival.gold += ownerCities.size * (3 + rival.profile.commerce / 45) +
                rivalResources.count { it == StrategicResource.GEMS }
            rival.food += ownerCities.size * 2 +
                rivalResources.count { it == StrategicResource.WHEAT || it == StrategicResource.FISH }
            rival.science += ownerCities.size * (2 + rival.profile.research / 45)
            val aiThresholds = listOf(12, 24, 42, 64, 88, 116, 148, 184, 222, 264, 310, 360, 420, 490, 570)
            while (rival.techLevel < aiThresholds.size && rival.science >= aiThresholds[rival.techLevel]) {
                rival.techLevel += 1
                rival.gold += 4
                rival.lastAction = "Открыта технология уровня " + rival.techLevel
            }
            val growthCost = ownerCities.sumOf { it.population } * 12
            if (rival.food >= growthCost) {
                rival.food -= growthCost
                val aiPopulationCap = if (rival.techLevel >= 7) 8 else 6
            ownerCities.forEach { if (it.population < aiPopulationCap) it.population += 1 }
            }

            val ownUnits = units.filter { it.owner == owner }
            ownUnits.forEach { it.moves = 1 }
            val settlers = ownUnits.filter { it.kind == UnitKind.SETTLER }
            for (settler in settlers) {
                if (ownerCities.any { distance(it.hex, settler.hex) >= 3 } &&
                    aiExpansionScore(settler.hex, owner) > Int.MIN_VALUE / 2) {
                    aiFoundCity(settler, rival)
                    continue
                }
                val next = DIRECTIONS.map { Hex(settler.hex.q + it.q, settler.hex.r + it.r) }
                    .filter { aiExpansionScore(it, owner) > Int.MIN_VALUE / 2 }
                    .maxByOrNull { aiExpansionScore(it, owner) }
                if (next != null) {
                    settler.hex = next
                    settler.moves = 0
                    if (ownerCities.any { distance(it.hex, next) >= 3 } && aiExpansionScore(next, owner) > 0)
                        aiFoundCity(settler, rival)
                }
            }

            val warTarget = if (rival.atWar) {
                units.filter { it.owner == PLAYER }.minByOrNull { unit ->
                    ownerCities.minOfOrNull { distance(it.hex, unit.hex) } ?: 99
                }?.hex ?: playerCities().minByOrNull { city ->
                    ownerCities.minOfOrNull { distance(it.hex, city.hex) } ?: 99
                }?.hex
            } else null

            val warriors = units.filter { it.owner == owner && it.kind == UnitKind.WARRIOR }
            for (warrior in warriors) {
                val besiegedCity = if (rival.atWar) playerCities().firstOrNull { distance(it.hex, warrior.hex) == 1 } else null
                if (besiegedCity != null && warrior.moves > 0) {
                    besiegedCity.defense -= 1
                    warrior.moves = 0
                    if (besiegedCity.defense <= 0) {
                        besiegedCity.owner = owner
                        besiegedCity.defense = 3
                        rival.lastAction = "Захвачен город " + besiegedCity.name
                        message = rival.profile.name + " захватил город " + besiegedCity.name
                    } else {
                        message = rival.profile.name + " осаждает " + besiegedCity.name +
                            " · оборона " + besiegedCity.defense + "/3"
                    }
                    continue
                }
                val adjacentEnemy = units.firstOrNull { enemy ->
                    distance(enemy.hex, warrior.hex) == 1 &&
                        (enemy.owner == BARBARIANS || (enemy.owner == PLAYER && rival.atWar))
                }
                if (adjacentEnemy != null && warrior.moves > 0) {
                    attack(warrior, adjacentEnemy)
                    continue
                }
                if (warTarget != null && warrior.moves > 0) {
                    val next = DIRECTIONS.map { Hex(warrior.hex.q + it.q, warrior.hex.r + it.r) }
                        .filter { candidate ->
                            val t = tile(candidate)
                            t != null && t.terrain != Terrain.WATER && t.terrain != Terrain.MOUNTAIN &&
                                unitAt(candidate) == null &&
                                (cityAt(candidate) == null || cityAt(candidate)?.owner == owner)
                        }.minByOrNull { distance(it, warTarget) }
                    if (next != null && distance(next, warTarget) < distance(warrior.hex, warTarget)) {
                        warrior.hex = next
                        warrior.moves = 0
                    }
                } else if (warrior.moves > 0) {
                    val enemyCamp = units.filter { it.owner == BARBARIANS }
                        .minByOrNull { distance(it.hex, warrior.hex) }?.hex
                    if (enemyCamp != null) {
                        val next = DIRECTIONS.map { Hex(warrior.hex.q + it.q, warrior.hex.r + it.r) }
                            .filter { aiCanStand(it, owner) && cityAt(it) == null }
                            .minByOrNull { distance(it, enemyCamp) }
                        if (next != null && distance(next, enemyCamp) < distance(warrior.hex, enemyCamp)) {
                            warrior.hex = next
                            warrior.moves = 0
                        }
                    }
                }
            }

            ownerCities = rivalCities(owner)
            val settlerCount = units.count { it.owner == owner && it.kind == UnitKind.SETTLER }
            val warriorCount = units.count { it.owner == owner && it.kind == UnitKind.WARRIOR }
            if (settlerCount == 0 && ownerCities.size < 3 && rival.gold >= 42 && (turn + owner) % 4 == 0)
                recruitForRival(rival, UnitKind.SETTLER)
            val desiredArmy = if (rival.profile.aggression >= 75) ownerCities.size + 2 else ownerCities.size
            if (warriorCount < desiredArmy && rival.gold >= 28 && (turn + owner) % 3 == 0)
                recruitForRival(rival, UnitKind.WARRIOR)

            val playerBorderDistance = playerCities().minOfOrNull { city ->
                ownerCities.minOfOrNull { distance(it.hex, city.hex) } ?: 99
            } ?: 99
            if (rival.profile.aggression >= 75 && playerBorderDistance <= 3 &&
                rival.nonAggressionTurns == 0 && rival.allianceTurns == 0 && !rival.atWar) {
                rival.relation = (rival.relation - 2).coerceAtLeast(-100)
            }
            if (!rival.atWar && rival.allianceTurns == 0 && rival.nonAggressionTurns == 0 &&
                rival.relation < -58 && rival.profile.aggression >= 70 &&
                (turn + owner) % 7 == 0 && warriorCount >= 2) {
                rival.atWar = true
                rival.tradeTurns = 0
                rival.relation = -100
                rival.lastAction = "Объявил войну из-за обострения отношений"
                rival.aiMood = "Перевёл войска к границам"
                message = rival.profile.name + " объявил тебе войну!"
            } else if (!rival.atWar && rival.relation >= 35 && turn % 6 == 0) {
                rival.lastAction = "Предложил расширить торговые связи"
            } else if (!rival.atWar && rival.relation < -35) {
                rival.aiMood = "С подозрением следит за твоими границами"
            }
        }
    }

    fun tradeSummary(id: Int): String {
        val rival = rivalById(id) ?: return "Нет данных"
        return when {
            rival.atWar -> "Торговые пути закрыты из-за войны"
            rival.tradeTurns > 0 -> "Договор: ещё " + rival.tradeTurns + " ходов · +2 золота и +1 наука за ход"
            else -> "Предложение: 15 золота · договор действует 10 ходов"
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
        val random = Random(seed)
        tiles.clear()
        for (q in -radius..radius) {
            for (r in -radius..radius) {
                val hex = Hex(q, r)
                if (distance(hex, Hex(0, 0)) > radius) continue
                val terrain = if (distance(hex, Hex(0, 0)) <= 2) {
                    when (NativeEngine.seededRoll(seed, q, r, random.nextInt(100))) {
                        in 0..17 -> Terrain.FOREST
                        in 18..32 -> Terrain.HILLS
                        in 33..38 -> Terrain.DESERT
                        in 39..44 -> Terrain.JUNGLE
                        in 45..49 -> Terrain.MARSH
                        in 50..55 -> Terrain.TUNDRA
                        else -> Terrain.PLAINS
                    }
                } else {
                    when (NativeEngine.seededRoll(seed, q, r, random.nextInt(100))) {
                        in 0..17 -> Terrain.WATER
                        in 18..38 -> Terrain.FOREST
                        in 39..57 -> Terrain.HILLS
                        in 58..67 -> Terrain.MOUNTAIN
                        in 68..77 -> Terrain.DESERT
                        in 78..83 -> Terrain.JUNGLE
                        in 84..89 -> Terrain.TUNDRA
                        in 90..94 -> Terrain.MARSH
                        else -> Terrain.PLAINS
                    }
                }
                val resourceRoll = NativeEngine.seededRoll(seed + 701, q, r, random.nextInt(100))
                val resource = when {
                    terrain == Terrain.WATER && resourceRoll < 12 -> StrategicResource.FISH
                    terrain != Terrain.WATER && terrain != Terrain.MOUNTAIN && resourceRoll < 5 -> StrategicResource.WHEAT
                    terrain != Terrain.WATER && terrain != Terrain.MOUNTAIN && resourceRoll in 5..8 -> StrategicResource.IRON
                    terrain != Terrain.WATER && terrain != Terrain.MOUNTAIN && resourceRoll in 9..12 -> StrategicResource.HORSES
                    terrain != Terrain.WATER && terrain != Terrain.MOUNTAIN && resourceRoll in 13..15 -> StrategicResource.GEMS
                    else -> null
                }
                val riverRoll = NativeEngine.seededRoll(seed + 1301, q, r, random.nextInt(100))
                val river = terrain != Terrain.WATER && riverRoll < 13
                val wonderRoll = NativeEngine.seededRoll(seed + 1907, q, r, random.nextInt(100))
                val wonders = listOf("Колонны титанов", "Серебряный водопад", "Сад первых королей", "Небесный кратер", "Хрустальная роща")
                val wonder = if (terrain != Terrain.WATER && terrain != Terrain.MOUNTAIN &&
                    distance(hex, Hex(0, 0)) > 1 && wonderRoll < 4) {
                    wonders[NativeEngine.seededRoll(seed + 2309, q, r, 0) % wonders.size]
                } else null
                tiles += Tile(hex, terrain, resource = resource, river = river, wonder = wonder)
            }
        }
        listOf(Hex(0, 0), Hex(0, 1), Hex(1, 0), Hex(-1, 0), Hex(1, -1), Hex(-1, 1), Hex(radius, 0))
            .forEach { h -> tile(h)?.let { it.terrain = Terrain.PLAINS; it.resource = null; it.river = false; it.wonder = null } }
    }

    private fun updateVisibility() {
        tiles.forEach { it.visible = false }
        val sources = units.filter { it.owner == PLAYER }.map { it.hex } + playerCities().map { it.hex }
        for (source in sources) {
            val sightRange = if ("Компас" in technologies || "Астрономия" in technologies) 3 else 2
            tiles.filter { distance(it.hex, source) <= sightRange }.forEach {
                it.discovered = true
                it.visible = true
                val key = "${it.hex.q},${it.hex.r}"
                if (it.wonder != null && discoveredWonders.add(key)) {
                    gold += 5
                    culture += 8
                    message = "Обнаружено чудо природы: ${it.wonder}! +5 золота и +8 культуры"
                }
            }
        }
        checkVictory()
    }

    private fun checkVictory() {
        if (victory) return
        val cityCount = playerCities().size
        val capturedCapitals = cities.count { city ->
            city.owner == PLAYER && rivals.any { it.profile.name == city.name }
        }
        val achieved = when {
            capturedCapitals >= 2 -> "domination"
            "Астрономия" in technologies && cityCount >= 4 -> "science"
            culture >= 220 && cityCount >= 3 -> "culture"
            else -> null
        }
        if (achieved != null) {
            victoryType = achieved
            victory = true
            message = when (achieved) {
                "domination" -> "Победа! Захвачены две вражеские столицы"
                "science" -> "Победа! Астрономия и четыре города принесли научное превосходство"
                else -> "Победа! Культурное наследие Аурелии стало величайшим"
            }
        }
    }

    fun victoryTitle(): String = when (victoryType) {
        "domination" -> "ПОБЕДА · ВОЕННОЕ ДОМИНИРОВАНИЕ"
        "science" -> "ПОБЕДА · НАУЧНОЕ ПРЕВОСХОДСТВО"
        "culture" -> "ПОБЕДА · КУЛЬТУРНОЕ НАСЛЕДИЕ"
        else -> "ИМПЕРИЯ ПРОЦВЕТАЕТ"
    }

    fun victoryProgress(): String {
        val cityCount = playerCities().size
        val capturedCapitals = cities.count { city ->
            city.owner == PLAYER && rivals.any { it.profile.name == city.name }
        }
        val scienceProgress = if ("Астрономия" in technologies) "ГОТОВО" else "${technologies.size}/15"
        return "ЦЕЛИ: ГОРОДА $cityCount/4 · НАУКА $scienceProgress · КУЛЬТУРА ${culture.coerceAtMost(220)}/220 · СТОЛИЦЫ $capturedCapitals/2"
    }

    fun score(): Int = playerCities().size * 100 + units.count { it.owner == PLAYER } * 15 + technologies.size * 25 + culture + turn * 2
    fun nextTechnology(): String = techTree.getOrNull(techIndex)?.let {
        it.first + " · " + (it.second - science) + " науки"
    } ?: "Все технологии открыты"

    fun technologyTree(): List<Pair<String, Int>> = techTree
    fun technologyUnlocked(index: Int): Boolean = index < technologies.size
    fun technologyScience(): Int = science

    fun toSaveJson(): String {
        val root = JSONObject()
            .put("version", 4).put("radius", radius).put("difficulty", difficulty).put("seed", seed)
            .put("turn", turn).put("gold", gold).put("food", food).put("science", science)
            .put("culture", culture).put("victory", victory).put("victoryType", victoryType ?: "").put("message", message)
        val tileArray = JSONArray()
        tiles.forEach { tile ->
            tileArray.put(JSONObject().put("q", tile.hex.q).put("r", tile.hex.r)
                .put("terrain", tile.terrain.name).put("discovered", tile.discovered)
                .put("improvement", tile.improvement?.name ?: "")
                .put("resource", tile.resource?.name ?: "")
                .put("river", tile.river).put("wonder", tile.wonder ?: ""))
        }
        val unitArray = JSONArray()
        units.forEach { unit ->
            unitArray.put(JSONObject().put("id", unit.id).put("kind", unit.kind.name)
                .put("q", unit.hex.q).put("r", unit.hex.r).put("owner", unit.owner)
                .put("hp", unit.hp).put("moves", unit.moves))
        }
        val cityArray = JSONArray()
        cities.forEach { city ->
            cityArray.put(JSONObject().put("id", city.id).put("name", city.name)
                .put("q", city.hex.q).put("r", city.hex.r).put("population", city.population)
                .put("owner", city.owner).put("defense", city.defense))
        }
        val rivalArray = JSONArray()
        rivals.forEach { rival ->
            rivalArray.put(JSONObject()
                .put("id", rival.profile.id).put("gold", rival.gold).put("food", rival.food)
                .put("science", rival.science).put("techLevel", rival.techLevel)
                .put("relation", rival.relation).put("atWar", rival.atWar)
                .put("tradeTurns", rival.tradeTurns).put("nonAggressionTurns", rival.nonAggressionTurns)
                .put("allianceTurns", rival.allianceTurns).put("lastAction", rival.lastAction)
                .put("aiMood", rival.aiMood))
        }
        root.put("tiles", tileArray).put("units", unitArray).put("cities", cityArray)
            .put("rivals", rivalArray).put("technologies", JSONArray(technologies))
            .put("discoveredWonders", JSONArray(discoveredWonders.toList()))
        return root.toString()
    }

    fun restoreSave(raw: String): Boolean {
        return try {
            val root = JSONObject(raw)
            if (root.optInt("version", 0) !in 1..4) return false
            val tileArray = root.optJSONArray("tiles") ?: JSONArray()
            for (i in 0 until tileArray.length()) {
                val item = tileArray.getJSONObject(i)
                val target = tile(Hex(item.getInt("q"), item.getInt("r"))) ?: continue
                target.terrain = Terrain.valueOf(item.getString("terrain"))
                target.discovered = item.optBoolean("discovered", false)
                val improvement = item.optString("improvement", "")
                target.improvement = if (improvement.isBlank()) null else Improvement.valueOf(improvement)
                val resource = item.optString("resource", "")
                target.resource = if (resource.isBlank()) null else StrategicResource.valueOf(resource)
                target.river = item.optBoolean("river", false)
                target.wonder = item.optString("wonder", "").let { if (it.isBlank()) null else it }
            }
            units.clear()
            val unitArray = root.optJSONArray("units") ?: JSONArray()
            for (i in 0 until unitArray.length()) {
                val item = unitArray.getJSONObject(i)
                units += GameUnit(item.getInt("id"), UnitKind.valueOf(item.getString("kind")),
                    Hex(item.getInt("q"), item.getInt("r")), item.getInt("owner"),
                    item.optInt("hp", 2), item.optInt("moves", 1))
            }
            cities.clear()
            val cityArray = root.optJSONArray("cities") ?: JSONArray()
            for (i in 0 until cityArray.length()) {
                val item = cityArray.getJSONObject(i)
                cities += City(item.getInt("id"), item.getString("name"),
                    Hex(item.getInt("q"), item.getInt("r")), item.optInt("population", 1),
                    item.optInt("owner", PLAYER), item.optInt("defense", 3).coerceIn(0, 3))
            }
            technologies.clear()
            val techArray = root.optJSONArray("technologies") ?: JSONArray()
            for (i in 0 until techArray.length()) technologies += techArray.getString(i)
            turn = root.optInt("turn", 1).coerceAtLeast(1)
            gold = root.optInt("gold", 50).coerceAtLeast(0)
            food = root.optInt("food", 0).coerceAtLeast(0)
            science = root.optInt("science", 0).coerceAtLeast(0)
            culture = root.optInt("culture", 0).coerceAtLeast(0)
            discoveredWonders.clear()
            val wonderArray = root.optJSONArray("discoveredWonders") ?: JSONArray()
            for (i in 0 until wonderArray.length()) discoveredWonders += wonderArray.getString(i)
            victory = root.optBoolean("victory", false)
            val restoredVictoryType = root.optString("victoryType", "")
            victoryType = if (restoredVictoryType.isBlank()) null else restoredVictoryType
            message = root.optString("message", "Партия загружена")
            nextUnitId = (units.maxOfOrNull { it.id } ?: 0) + 1
            nextCityId = (cities.maxOfOrNull { it.id } ?: 0) + 1
            techIndex = technologies.size.coerceAtMost(techTree.size)
            val rivalArray = root.optJSONArray("rivals") ?: JSONArray()
            for (i in 0 until rivalArray.length()) {
                val item = rivalArray.getJSONObject(i)
                rivalById(item.optInt("id", -1))?.let { rival ->
                    rival.gold = item.optInt("gold", rival.gold)
                    rival.food = item.optInt("food", 0)
                    rival.science = item.optInt("science", 0)
                    rival.techLevel = item.optInt("techLevel", 0).coerceIn(0, 15)
                    rival.relation = item.optInt("relation", rival.relation).coerceIn(-100, 100)
                    rival.atWar = item.optBoolean("atWar", false)
                    rival.tradeTurns = item.optInt("tradeTurns", 0).coerceAtLeast(0)
                    rival.nonAggressionTurns = item.optInt("nonAggressionTurns", 0).coerceAtLeast(0)
                    rival.allianceTurns = item.optInt("allianceTurns", 0).coerceAtLeast(0)
                    rival.lastAction = item.optString("lastAction", rival.lastAction)
                    rival.aiMood = item.optString("aiMood", rival.aiMood)
                }
            }
            updateVisibility()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun difficultyTitle(): String =
        listOf("Поселенец", "Стратег", "Император").getOrElse(difficulty) { "Стратег" }
}

private enum class Action {
    NONE, FOUND_CITY, MOVE, CANCEL_MOVE, ATTACK, SIEGE_CITY, REST,
    RECRUIT_WARRIOR, RECRUIT_SETTLER, FARM, MINE
}

private data class ButtonHit(
    val rect: RectF = RectF(),
    val label: String = "",
    val action: Action = Action.NONE,
    val enabled: Boolean = false
)

private enum class AppScreen { MENU, NEW_GAME, GAME, PAUSE, SETTINGS, CODEX, DIPLOMACY, TECHNOLOGIES }

private class CivilizationView(context: Context) : View(context) {
    private val prefs = context.getSharedPreferences("empire_rise", Context.MODE_PRIVATE)
    private var game = GameEngine()
    private var screen = AppScreen.MENU
    private var lastInfoScreen = AppScreen.MENU
    private var hasSave = prefs.contains("campaign_save")
    private var mapRadiusChoice = 4
    private var difficultyChoice = 1
    private var highContrast = prefs.getBoolean("high_contrast", false)
    private var largeText = prefs.getBoolean("large_text", false)
    private var haptics = prefs.getBoolean("haptics", true)
    private val textScale get() = if (largeText) 1.12f else 1f
    private var newGameRect = RectF()
    private var continueRect = RectF()
    private var codexRect = RectF()
    private var settingsRect = RectF()
    private var exitRect = RectF()
    private var startRect = RectF()
    private var backRect = RectF()
    private var radiusMinusRect = RectF()
    private var radiusPlusRect = RectF()
    private var difficultyMinusRect = RectF()
    private var difficultyPlusRect = RectF()
    private var paletteRect = RectF()
    private var largeTextRect = RectF()
    private var hapticsRect = RectF()
    private var languageRect = RectF()
    private var pauseRect = RectF()
    private var diplomacyRect = RectF()
    private var diplomacyBackRect = RectF()
    private var diplomacyPrevRect = RectF()
    private var diplomacyNextRect = RectF()
    private var technologyBackRect = RectF()
    private var diplomacyIndex = 0
    private val diplomacyActionRects = mutableListOf<Pair<RectF, Int>>()
    private var technologyTreeRect = RectF()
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

    init {
        GameLocale.initialize(context, prefs.getString("language", "ru") ?: "ru")
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width / densityScale
        val h = height / densityScale
        canvas.save()
        canvas.scale(densityScale, densityScale)
        canvas.drawColor(if (highContrast) Color.rgb(7, 12, 17) else Color.rgb(13, 20, 27))
        when (screen) {
            AppScreen.MENU -> drawMainMenu(canvas, w, h)
            AppScreen.NEW_GAME -> drawNewGame(canvas, w, h)
            AppScreen.GAME -> {
                drawHeader(canvas, w, h)
                drawMap(canvas, w, h)
                drawSelection(canvas, w)
                drawActionButtons(canvas, w)
                drawEndTurn(canvas, w, h)
            }
            AppScreen.PAUSE -> drawPause(canvas, w, h)
            AppScreen.SETTINGS -> drawSettings(canvas, w, h)
            AppScreen.CODEX -> drawCodex(canvas, w, h)
            AppScreen.DIPLOMACY -> drawDiplomacy(canvas, w, h)
            AppScreen.TECHNOLOGIES -> drawTechnologyTree(canvas, w, h)
        }
        canvas.restore()
    }


    private fun drawBackdrop(canvas: Canvas, w: Float, h: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(24, 208, 177, 115)
            strokeWidth = 1f
        }
        val random = Random(29)
        repeat(24) {
            val x = random.nextFloat() * w
            val y = random.nextFloat() * h
            canvas.drawPath(hexPath(x, y, random.nextFloat() * 18f + 8f), p)
        }
        fillPaint.color = Color.argb(24, 205, 157, 76)
        canvas.drawCircle(w / 2f, h * 0.27f, min(w * 0.46f, 180f), fillPaint)
    }

    private fun menuButton(canvas: Canvas, w: Float, y: Float, height: Float, label: String, primary: Boolean): RectF =
        menuButtonAt(canvas, RectF(24f, y, w - 24f, y + height), label, primary)

    private fun menuButtonAt(canvas: Canvas, rect: RectF, label: String, primary: Boolean): RectF {
        drawRound(canvas, rect, 11f, if (primary) Color.rgb(192, 146, 70) else Color.rgb(37, 54, 61))
        if (primary) {
            strokePaint.color = Color.rgb(233, 195, 120)
            strokePaint.strokeWidth = 1f
            canvas.drawRoundRect(rect, 11f, 11f, strokePaint)
        } else canvas.drawRoundRect(rect, 11f, 11f, panelStroke)
        drawFitText(canvas, label, rect.left + 8f, rect.centerY() + 4f, rect.width() - 16f, 10f * textScale, 7f,
            if (primary) Color.rgb(29, 37, 37) else Color.rgb(235, 229, 213), true)
        return rect
    }

    private fun drawMainMenu(canvas: Canvas, w: Float, h: Float) {
        drawBackdrop(canvas, w, h)
        if (w > h) {
            val emblemX = w * 0.25f
            val emblemY = h * 0.37f
            fillPaint.color = Color.rgb(36, 54, 58)
            canvas.drawCircle(emblemX, emblemY, min(h * 0.23f, 78f), fillPaint)
            strokePaint.color = Color.rgb(215, 171, 94)
            strokePaint.strokeWidth = 2f
            canvas.drawPath(hexPath(emblemX, emblemY, min(h * 0.18f, 60f)), strokePaint)
            drawCentered(canvas, "♜", emblemX, emblemY + 13f, 48f, Color.rgb(235, 195, 116), true)
            drawCentered(canvas, "EMPIRE", emblemX, h * 0.68f, 28f * textScale, Color.rgb(246, 238, 216), true)
            drawCentered(canvas, "RISE", emblemX, h * 0.78f, 20f * textScale, Color.rgb(225, 180, 95), true)
            drawCentered(canvas, "СТРОЙ · ИССЛЕДУЙ · ПРАВЬ", emblemX, h * 0.88f, 7f, Color.rgb(149, 169, 169), true)
            val left = w * 0.53f
            val right = w - 24f
            var y = h * 0.10f
            newGameRect = menuButtonAt(canvas, RectF(left, y, right, y + 44f), "НОВАЯ ИМПЕРИЯ", true)
            y += 51f
            continueRect = if (hasSave) {
                val rect = menuButtonAt(canvas, RectF(left, y, right, y + 42f), "ПРОДОЛЖИТЬ ПАРТИЮ", false)
                y += 48f
                rect
            } else RectF()
            codexRect = menuButtonAt(canvas, RectF(left, y, right, y + 40f), "ЛЕТОПИСЬ И ПРАВИЛА", false)
            y += 46f
            settingsRect = menuButtonAt(canvas, RectF(left, y, right, y + 40f), "НАСТРОЙКИ", false)
            exitRect = RectF(left, h - 48f, right, h - 12f)
            drawCentered(canvas, "ВЫЙТИ", exitRect.centerX(), exitRect.centerY() + 3f, 8f, Color.rgb(123, 146, 149), true)
            drawCentered(canvas, "ОДИНОЧНАЯ СТРАТЕГИЯ · БЕЗ ИНТЕРНЕТА", (left + right) / 2f, h - 58f, 7f, Color.rgb(100, 123, 128), false)
            return
        }
        val emblemY = h * 0.245f
        fillPaint.color = Color.rgb(36, 54, 58)
        canvas.drawCircle(w / 2f, emblemY, min(w * 0.23f, 88f), fillPaint)
        strokePaint.color = Color.rgb(215, 171, 94)
        strokePaint.strokeWidth = 2f
        canvas.drawPath(hexPath(w / 2f, emblemY, min(w * 0.18f, 67f)), strokePaint)
        drawCentered(canvas, "♜", w / 2f, emblemY + 16f, 56f, Color.rgb(235, 195, 116), true)
        drawCentered(canvas, "EMPIRE", w / 2f, h * 0.385f, 31f * textScale, Color.rgb(246, 238, 216), true)
        drawCentered(canvas, "RISE", w / 2f, h * 0.435f, 22f * textScale, Color.rgb(225, 180, 95), true)
        drawCentered(canvas, "СТРОЙ · ИССЛЕДУЙ · ПРАВЬ", w / 2f, h * 0.47f, 8f, Color.rgb(149, 169, 169), true)

        var y = h * 0.535f
        newGameRect = menuButton(canvas, w, y, 48f, "НОВАЯ ИМПЕРИЯ", true)
        y += 58f
        continueRect = if (hasSave) {
            val rect = menuButton(canvas, w, y, 46f, "ПРОДОЛЖИТЬ ПАРТИЮ", false)
            y += 55f
            rect
        } else RectF()
        codexRect = menuButton(canvas, w, y, 42f, "ЛЕТОПИСЬ И ПРАВИЛА", false)
        y += 51f
        settingsRect = menuButton(canvas, w, y, 42f, "НАСТРОЙКИ", false)
        exitRect = RectF(24f, h - 52f, w - 24f, h - 16f)
        drawCentered(canvas, "ВЫЙТИ", w / 2f, h - 29f, 8f, Color.rgb(123, 146, 149), true)
        drawCentered(canvas, "ОДИНОЧНАЯ СТРАТЕГИЯ · БЕЗ ИНТЕРНЕТА", w / 2f, h - 66f, 7f, Color.rgb(100, 123, 128), false)
    }

    private fun drawNewGame(canvas: Canvas, w: Float, h: Float) {
        drawBackdrop(canvas, w, h)
        if (w > h) {
            drawText(canvas, "НОВАЯ ИМПЕРИЯ", 24f, 42f, 20f * textScale, Color.rgb(244, 237, 220), true)
            drawText(canvas, "Выбери правила своей кампании", 24f, 62f, 8f, Color.rgb(150, 171, 171), false)
            val panel = RectF(18f, 78f, w - 18f, h - 70f)
            drawRound(canvas, panel, 15f, Color.rgb(28, 42, 49))
            canvas.drawRoundRect(panel, 15f, 15f, panelStroke)
            val divider = panel.centerX()
            strokePaint.color = Color.rgb(76, 96, 93)
            strokePaint.strokeWidth = 1f
            canvas.drawLine(divider, panel.top + 16f, divider, panel.bottom - 16f, strokePaint)
            drawText(canvas, "РАЗМЕР КАРТЫ", panel.left + 18f, panel.top + 32f, 9f, Color.rgb(225, 187, 111), true)
            val sizes = listOf("МАЛЕНЬКАЯ · 37 ГЕКСОВ", "СТАНДАРТНАЯ · 61 ГЕКС", "БОЛЬШАЯ · 91 ГЕКС")
            drawFitText(canvas, sizes[mapRadiusChoice - 3], panel.left + 18f, panel.top + 70f, divider - panel.left - 125f, 12f, 8f, Color.rgb(245, 239, 222), true)
            radiusMinusRect = choiceButton(canvas, RectF(divider - 96f, panel.top + 46f, divider - 58f, panel.top + 84f), "−")
            radiusPlusRect = choiceButton(canvas, RectF(divider - 50f, panel.top + 46f, divider - 12f, panel.top + 84f), "+")
            drawText(canvas, "СЛОЖНОСТЬ", divider + 18f, panel.top + 32f, 9f, Color.rgb(225, 187, 111), true)
            drawText(canvas, listOf("ПОСЕЛЕНЕЦ", "СТРАТЕГ", "ИМПЕРАТОР")[difficultyChoice], divider + 18f, panel.top + 70f, 12f * textScale, Color.rgb(245, 239, 222), true)
            val descriptions = listOf("Больше золота и слабые варвары", "Сбалансированное испытание", "Мало золота и сильные варвары")
            drawFitText(canvas, descriptions[difficultyChoice], divider + 18f, panel.top + 94f, panel.right - divider - 120f, 8f, 6f, Color.rgb(154, 174, 172), false)
            difficultyMinusRect = choiceButton(canvas, RectF(panel.right - 96f, panel.top + 46f, panel.right - 58f, panel.top + 84f), "−")
            difficultyPlusRect = choiceButton(canvas, RectF(panel.right - 50f, panel.top + 46f, panel.right - 12f, panel.top + 84f), "+")
            startRect = menuButtonAt(canvas, RectF(w * 0.53f, h - 56f, w - 18f, h - 12f), "НАЧАТЬ ПОХОД", true)
            backRect = menuButtonAt(canvas, RectF(18f, h - 56f, w * 0.47f, h - 12f), "НАЗАД", false)
            return
        }
        drawText(canvas, "НОВАЯ ИМПЕРИЯ", 24f, 58f, 22f * textScale, Color.rgb(244, 237, 220), true)
        drawText(canvas, "Выбери правила своей кампании", 24f, 82f, 9f, Color.rgb(150, 171, 171), false)
        val panel = RectF(18f, h * 0.22f, w - 18f, h * 0.57f)
        drawRound(canvas, panel, 15f, Color.rgb(28, 42, 49))
        canvas.drawRoundRect(panel, 15f, 15f, panelStroke)
        drawText(canvas, "РАЗМЕР КАРТЫ", panel.left + 16f, panel.top + 31f, 9f, Color.rgb(225, 187, 111), true)
        val sizes = listOf("МАЛЕНЬКАЯ · 37 ГЕКСОВ", "СТАНДАРТНАЯ · 61 ГЕКС", "БОЛЬШАЯ · 91 ГЕКС")
        drawText(canvas, sizes[mapRadiusChoice - 3], panel.left + 16f, panel.top + 61f, 11f * textScale, Color.rgb(245, 239, 222), true)
        radiusMinusRect = choiceButton(canvas, RectF(panel.right - 95f, panel.top + 39f, panel.right - 59f, panel.top + 76f), "−")
        radiusPlusRect = choiceButton(canvas, RectF(panel.right - 49f, panel.top + 39f, panel.right - 13f, panel.top + 76f), "+")
        strokePaint.color = Color.rgb(76, 96, 93)
        strokePaint.strokeWidth = 1f
        canvas.drawLine(panel.left + 16f, panel.top + 97f, panel.right - 16f, panel.top + 97f, strokePaint)
        drawText(canvas, "СЛОЖНОСТЬ", panel.left + 16f, panel.top + 130f, 9f, Color.rgb(225, 187, 111), true)
        drawText(canvas, listOf("ПОСЕЛЕНЕЦ", "СТРАТЕГ", "ИМПЕРАТОР")[difficultyChoice],
            panel.left + 16f, panel.top + 158f, 11f * textScale, Color.rgb(245, 239, 222), true)
        val descriptions = listOf("Больше золота и слабые варвары", "Сбалансированное испытание", "Мало золота и сильные варвары")
        drawText(canvas, descriptions[difficultyChoice], panel.left + 16f, panel.top + 180f, 8f, Color.rgb(154, 174, 172), false)
        difficultyMinusRect = choiceButton(canvas, RectF(panel.right - 95f, panel.top + 139f, panel.right - 59f, panel.top + 176f), "−")
        difficultyPlusRect = choiceButton(canvas, RectF(panel.right - 49f, panel.top + 139f, panel.right - 13f, panel.top + 176f), "+")
        drawCentered(canvas, "МИР ГЕНЕРИРУЕТСЯ ЗАНОВО ДЛЯ КАЖДОЙ ПАРТИИ", w / 2f, panel.bottom + 27f, 7f, Color.rgb(136, 158, 158), false)
        startRect = menuButton(canvas, w, h * 0.78f, 50f, "НАЧАТЬ ПОХОД", true)
        backRect = menuButton(canvas, w, h * 0.78f + 61f, 40f, "НАЗАД", false)
    }

    private fun choiceButton(canvas: Canvas, rect: RectF, label: String): RectF {
        drawRound(canvas, rect, 8f, Color.rgb(59, 79, 80))
        drawCentered(canvas, label, rect.centerX(), rect.centerY() + 6f, 18f, Color.rgb(244, 223, 180), true)
        return rect
    }

    private fun drawPause(canvas: Canvas, w: Float, h: Float) {
        drawBackdrop(canvas, w, h)
        if (w > h) {
            drawCentered(canvas, "ПАУЗА", w / 2f, 43f, 22f * textScale, Color.rgb(245, 237, 214), true)
            drawCentered(canvas, "ХОД " + game.turn + " · " + game.playerCities().size + " ГОРОДОВ", w / 2f, 63f, 8f, Color.rgb(148, 169, 169), false)
            val left = w * 0.12f
            val right = w - left
            val gap = 14f
            val col = (right - left - gap) / 2f
            val top = 88f
            val rowH = 43f
            continueRect = menuButtonAt(canvas, RectF(left, top, left + col, top + rowH), "ПРОДОЛЖИТЬ", true)
            diplomacyRect = menuButtonAt(canvas, RectF(left + col + gap, top, right, top + rowH), "ДИПЛОМАТИЯ И ТОРГОВЛЯ", false)
            technologyTreeRect = menuButtonAt(canvas, RectF(left, top + 55f, left + col, top + 55f + rowH), "ДЕРЕВО ТЕХНОЛОГИЙ", false)
            settingsRect = menuButtonAt(canvas, RectF(left + col + gap, top + 55f, right, top + 55f + rowH), "НАСТРОЙКИ", false)
            codexRect = menuButtonAt(canvas, RectF(left, top + 110f, left + col, top + 110f + rowH), "ЛЕТОПИСЬ", false)
            newGameRect = menuButtonAt(canvas, RectF(left + col + gap, top + 110f, right, top + 110f + rowH), "СОХРАНИТЬ И В МЕНЮ", false)
            return
        }
        drawCentered(canvas, "ПАУЗА", w / 2f, h * 0.32f, 26f * textScale, Color.rgb(245, 237, 214), true)
        drawCentered(canvas, "ХОД " + game.turn + " · " + game.playerCities().size + " ГОРОДОВ", w / 2f, h * 0.36f, 8f, Color.rgb(148, 169, 169), false)
        continueRect = menuButton(canvas, w, h * 0.40f, 45f, "ПРОДОЛЖИТЬ", true)
        diplomacyRect = menuButton(canvas, w, h * 0.40f + 52f, 43f, "ДИПЛОМАТИЯ И ТОРГОВЛЯ", false)
        technologyTreeRect = menuButton(canvas, w, h * 0.40f + 102f, 43f, "ДЕРЕВО ТЕХНОЛОГИЙ", false)
        settingsRect = menuButton(canvas, w, h * 0.40f + 152f, 43f, "НАСТРОЙКИ", false)
        codexRect = menuButton(canvas, w, h * 0.40f + 202f, 43f, "ЛЕТОПИСЬ", false)
        newGameRect = menuButton(canvas, w, h * 0.40f + 252f, 43f, "СОХРАНИТЬ И В МЕНЮ", false)
    }


    private fun drawDiplomacy(canvas: Canvas, w: Float, h: Float) {
        drawBackdrop(canvas, w, h)
        drawText(canvas, "ДИПЛОМАТИЯ", 22f, 52f, 21f * textScale, Color.rgb(244, 237, 220), true)
        drawText(canvas, "Державы, договоры и торговые пути", 22f, 75f, 8f, Color.rgb(149, 169, 169), false)
        val rival = game.rivals.getOrNull(diplomacyIndex)
        if (rival == null) {
            drawCentered(canvas, "Нет известных держав", w / 2f, h * 0.5f, 12f, Color.rgb(241, 235, 218), true)
            diplomacyBackRect = menuButton(canvas, w, h - 90f, 46f, "НАЗАД", true)
            return
        }

        if (w > h) {
            val card = RectF(16f, 86f, w * 0.43f, h - 66f)
            drawRound(canvas, card, 15f, Color.rgb(29, 43, 50))
            canvas.drawRoundRect(card, 15f, 15f, panelStroke)
            fillPaint.color = rival.profile.color
            canvas.drawCircle(card.left + 34f, card.top + 34f, 22f, fillPaint)
            drawCentered(canvas, rival.profile.emblem, card.left + 34f, card.top + 41f, 20f, Color.rgb(24, 34, 39), true)
            drawFitText(canvas, rival.profile.name, card.left + 68f, card.top + 29f, card.width() - 172f, 15f, 9f, Color.rgb(246, 239, 220), true)
            drawFitText(canvas, rival.profile.title, card.left + 68f, card.top + 48f, card.width() - 172f, 8f, 6f, Color.rgb(167, 184, 178), false)
            diplomacyPrevRect = RectF(card.right - 93f, card.top + 8f, card.right - 55f, card.top + 54f)
            diplomacyNextRect = RectF(card.right - 48f, card.top + 8f, card.right - 10f, card.top + 54f)
            drawCentered(canvas, "‹", diplomacyPrevRect.centerX(), diplomacyPrevRect.centerY() + 6f, 23f, Color.rgb(220, 189, 128), true)
            drawCentered(canvas, "›", diplomacyNextRect.centerX(), diplomacyNextRect.centerY() + 6f, 23f, Color.rgb(220, 189, 128), true)
            drawText(canvas, rival.relationshipName(), card.left + 14f, card.top + 82f, 9f,
                if (rival.atWar) Color.rgb(224, 120, 97) else Color.rgb(225, 190, 119), true)
            drawText(canvas, rival.relation.toString() + " / 100", card.right - 14f, card.top + 82f, 8f, Color.rgb(196, 206, 192), true, Paint.Align.RIGHT)
            val relationBar = RectF(card.left + 14f, card.top + 91f, card.right - 14f, card.top + 98f)
            drawRound(canvas, relationBar, 4f, Color.rgb(53, 65, 68))
            drawRound(canvas, RectF(relationBar.left, relationBar.top, relationBar.left + relationBar.width() * ((rival.relation + 100f) / 200f).coerceIn(0f, 1f), relationBar.bottom), 4f, rival.profile.color)
            drawFitText(canvas, rival.relationDescription(), card.left + 14f, card.top + 120f, card.width() - 28f, 8f, 6f, Color.rgb(191, 202, 190), false)
            drawFitText(canvas, "ХАРАКТЕР: " + rival.profile.temperament + " · " + rival.aiMood, card.left + 14f, card.top + 144f, card.width() - 28f, 7f, 5f, Color.rgb(221, 188, 121), true)
            drawFitText(canvas, "ГОРОДА: " + game.rivalCities(rival.profile.id).size + " · АРМИЯ: " + game.rivalArmySize(rival.profile.id) + " · КАЗНА: " + rival.gold,
                card.left + 14f, card.top + 165f, card.width() - 28f, 7f, 5f, Color.rgb(147, 171, 168), false)
            drawFitText(canvas, "ПОСЛЕДНЕЕ: " + rival.lastAction, card.left + 14f, card.bottom - 34f, card.width() - 28f, 7f, 5f, Color.rgb(211, 218, 202), false)
            diplomacyBackRect = menuButtonAt(canvas, RectF(card.left + 12f, card.bottom - 27f, card.right - 12f, card.bottom - 5f), "НАЗАД К ИМПЕРИИ", false)

            diplomacyActionRects.clear()
            val actions = listOf(
                Triple(0, "ТОРГОВЫЙ ДОГОВОР", "15 ◈ · 10 ходов"),
                Triple(1, "НЕНАПАДЕНИЕ", "10 ◈ · 10 ходов"),
                Triple(2, "ВОЕННЫЙ СОЮЗ", "Нужны доверие и договоры"),
                Triple(3, "ДИПЛОМАТИЧЕСКИЙ ДАР", "20 ◈ · +22 доверия"),
                Triple(4, if (rival.atWar) "ПРЕДЛОЖИТЬ МИР" else "ОБЪЯВИТЬ ВОЙНУ", if (rival.atWar) "Перемирие и выплата" else "Разрывает договоры")
            )
            val areaLeft = w * 0.46f
            val areaRight = w - 16f
            val gap = 10f
            val colW = (areaRight - areaLeft - gap) / 2f
            actions.forEachIndexed { index, item ->
                val row = index / 2
                val colIndex = index % 2
                val x = areaLeft + colIndex * (colW + gap)
                val rect = if (index == 4) RectF(areaLeft, 86f + row * 76f, areaRight, 86f + row * 76f + 62f)
                    else RectF(x, 86f + row * 76f, x + colW, 86f + row * 76f + 62f)
                val enabled = when (item.first) {
                    0 -> !rival.atWar && rival.tradeTurns == 0 && game.gold >= 15 && rival.relation + rival.profile.commerce / 4 >= -5
                    1 -> !rival.atWar && rival.nonAggressionTurns == 0 && game.gold >= 10 && rival.relation >= -35
                    2 -> !rival.atWar && rival.relation >= 55 && rival.tradeTurns > 0 && rival.nonAggressionTurns > 0
                    3 -> !rival.atWar && game.gold >= 20
                    else -> true
                }
                drawRound(canvas, rect, 9f, when {
                    !enabled -> Color.rgb(38, 49, 54)
                    item.first == 4 && !rival.atWar -> Color.rgb(105, 61, 52)
                    else -> Color.rgb(48, 73, 71)
                })
                drawFitText(canvas, item.second, rect.left + 8f, rect.top + 25f, rect.width() - 16f, 8f, 6f,
                    if (enabled) Color.rgb(244, 235, 216) else Color.rgb(109, 127, 131), true)
                drawFitText(canvas, item.third, rect.left + 8f, rect.top + 45f, rect.width() - 16f, 6.5f, 5f, Color.rgb(161, 177, 166), false)
                diplomacyActionRects += rect to item.first
            }
            return
        }

        val card = RectF(16f, 96f, w - 16f, 286f)
        drawRound(canvas, card, 15f, Color.rgb(29, 43, 50))
        canvas.drawRoundRect(card, 15f, 15f, panelStroke)
        fillPaint.color = rival.profile.color
        canvas.drawCircle(card.left + 42f, card.top + 44f, 24f, fillPaint)
        drawCentered(canvas, rival.profile.emblem, card.left + 42f, card.top + 51f, 23f, Color.rgb(24, 34, 39), true)
        drawText(canvas, rival.profile.name, card.left + 79f, card.top + 37f, 16f * textScale, Color.rgb(246, 239, 220), true)
        drawText(canvas, rival.profile.title, card.left + 79f, card.top + 56f, 8f, Color.rgb(167, 184, 178), false)
        drawCentered(canvas, "‹", card.right - 72f, card.top + 48f, 25f, Color.rgb(220, 189, 128), true)
        diplomacyPrevRect = RectF(card.right - 102f, card.top + 13f, card.right - 60f, card.top + 72f)
        drawCentered(canvas, "›", card.right - 27f, card.top + 48f, 25f, Color.rgb(220, 189, 128), true)
        diplomacyNextRect = RectF(card.right - 49f, card.top + 13f, card.right - 7f, card.top + 72f)

        drawText(canvas, rival.relationshipName(), card.left + 17f, card.top + 95f, 9f,
            if (rival.atWar) Color.rgb(224, 120, 97) else Color.rgb(225, 190, 119), true)
        drawText(canvas, rival.relation.toString() + " / 100", card.right - 17f, card.top + 95f, 8f,
            Color.rgb(196, 206, 192), true, Paint.Align.RIGHT)
        val bar = RectF(card.left + 17f, card.top + 104f, card.right - 17f, card.top + 112f)
        drawRound(canvas, bar, 4f, Color.rgb(53, 65, 68))
        val fillWidth = bar.width() * ((rival.relation + 100f) / 200f).coerceIn(0f, 1f)
        drawRound(canvas, RectF(bar.left, bar.top, bar.left + fillWidth, bar.bottom), 4f, rival.profile.color)
        drawText(canvas, rival.relationDescription(), card.left + 17f, card.top + 132f, 8f, Color.rgb(191, 202, 190), false)
        drawText(canvas, "ХАРАКТЕР: " + rival.profile.temperament + " · " + rival.aiMood, card.left + 17f, card.top + 153f, 7f, Color.rgb(221, 188, 121), true)
        drawText(canvas, "ГОРОДА: " + game.rivalCities(rival.profile.id).size +
            "   АРМИЯ: " + game.rivalArmySize(rival.profile.id) +
            "   КАЗНА: " + rival.gold + "   НАУКА: " + rival.techLevel + "/15",
            card.left + 17f, card.top + 173f, 7f, Color.rgb(147, 171, 168), false)

        drawText(canvas, "ПОСЛЕДНЕЕ ДЕЙСТВИЕ", 20f, 309f, 8f, Color.rgb(224, 187, 111), true)
        drawText(canvas, rival.lastAction, 20f, 326f, 8f, Color.rgb(211, 218, 202), false)
        drawText(canvas, "ТОРГОВЛЯ: " + if (rival.tradeTurns > 0) "ЕЩЁ " + rival.tradeTurns + " ХОДОВ" else "НЕ ЗАКЛЮЧЕНА",
            20f, 347f, 8f, Color.rgb(143, 166, 162), true)
        diplomacyActionRects.clear()
        val left = 18f
        val right = w - 18f
        val gap = 9f
        val col = (right - left - gap) / 2f
        val top = 369f
        val actions = listOf(
            Triple(0, "ТОРГОВЫЙ ДОГОВОР", "15 ◈ · 10 ходов"),
            Triple(1, "НЕНАПАДЕНИЕ", "10 ◈ · 10 ходов"),
            Triple(2, "ВОЕННЫЙ СОЮЗ", "Нужны доверие и договоры"),
            Triple(3, "ДИПЛОМАТИЧЕСКИЙ ДАР", "20 ◈ · +22 доверия"),
            Triple(4, if (rival.atWar) "ПРЕДЛОЖИТЬ МИР" else "ОБЪЯВИТЬ ВОЙНУ",
                if (rival.atWar) "Перемирие и выплата" else "Разрывает договоры")
        )
        actions.forEachIndexed { index, item ->
            val row = index / 2
            val colIndex = index % 2
            val rect = if (index == 4) {
                RectF(left, top + row * 60f, right, top + row * 60f + 50f)
            } else {
                val x = left + colIndex * (col + gap)
                RectF(x, top + row * 60f, x + col, top + row * 60f + 50f)
            }
            val enabled = when (item.first) {
                0 -> !rival.atWar && rival.tradeTurns == 0 && game.gold >= 15 && rival.relation + rival.profile.commerce / 4 >= -5
                1 -> !rival.atWar && rival.nonAggressionTurns == 0 && game.gold >= 10 && rival.relation >= -35
                2 -> !rival.atWar && rival.relation >= 55 && rival.tradeTurns > 0 && rival.nonAggressionTurns > 0
                3 -> !rival.atWar && game.gold >= 20
                else -> true
            }
            drawRound(canvas, rect, 9f, when {
                !enabled -> Color.rgb(38, 49, 54)
                item.first == 4 && !rival.atWar -> Color.rgb(105, 61, 52)
                else -> Color.rgb(48, 73, 71)
            })
            drawCentered(canvas, item.second, rect.centerX(), rect.top + 21f, 8f,
                if (enabled) Color.rgb(244, 235, 216) else Color.rgb(109, 127, 131), true)
            drawCentered(canvas, item.third, rect.centerX(), rect.top + 37f, 6f, Color.rgb(161, 177, 166), false)
            diplomacyActionRects += rect to item.first
        }
        diplomacyBackRect = menuButton(canvas, w, h - 67f, 42f, "НАЗАД К ИМПЕРИИ", true)
    }

    private fun drawTechnologyTree(canvas: Canvas, w: Float, h: Float) {
        drawBackdrop(canvas, w, h)
        if (w > h) {
            drawText(canvas, "ДЕРЕВО ТЕХНОЛОГИЙ", 20f, 38f, 18f * textScale, Color.rgb(244, 237, 220), true)
            drawText(canvas, "НАУКА: " + game.technologyScience() + " · 15 ОТКРЫТИЙ", 20f, 59f, 8f, Color.rgb(149, 169, 169), false)
            val nodes = game.technologyTree()
            val currentIndex = nodes.indices.firstOrNull { !game.technologyUnlocked(it) } ?: -1
            val colGap = 9f
            val colW = (w - 48f - colGap * 2f) / 3f
            nodes.forEachIndexed { index, node ->
                val col = index / 5
                val row = index % 5
                val x = 16f + col * (colW + colGap)
                val y = 80f + row * 42f
                val rect = RectF(x, y, x + colW, y + 36f)
                val done = game.technologyUnlocked(index)
                drawRound(canvas, rect, 7f, if (done) Color.rgb(42, 75, 62) else Color.rgb(28, 42, 49))
                if (!done && index == currentIndex) {
                    strokePaint.color = Color.rgb(224, 183, 104)
                    strokePaint.strokeWidth = 1f
                    canvas.drawRoundRect(rect, 7f, 7f, strokePaint)
                }
                drawText(canvas, if (done) "✓" else (index + 1).toString().padStart(2, '0'), rect.left + 8f, rect.centerY() + 4f, 7f,
                    if (done) Color.rgb(235, 206, 140) else Color.rgb(126, 151, 152), true)
                drawFitText(canvas, node.first, rect.left + 30f, rect.centerY() + 4f, rect.width() - 65f, 8f, 5.5f,
                    Color.rgb(238, 233, 217), done)
                drawText(canvas, node.second.toString(), rect.right - 9f, rect.centerY() + 4f, 7f, Color.rgb(163, 183, 176), false, Paint.Align.RIGHT)
            }
            drawFitText(canvas, "СЛЕДУЮЩАЯ ЦЕЛЬ: " + game.nextTechnology(), 20f, h - 20f, w - 210f, 7f, 5.5f, Color.rgb(226, 188, 111), true)
            technologyBackRect = menuButtonAt(canvas, RectF(w - 160f, h - 49f, w - 16f, h - 9f), "НАЗАД", true)
            return
        }
        drawText(canvas, "ДЕРЕВО ТЕХНОЛОГИЙ", 21f, 53f, 18f * textScale, Color.rgb(244, 237, 220), true)
        drawText(canvas, "Наука: " + game.technologyScience() + " · изучай новые эпохи", 21f, 76f, 8f, Color.rgb(149, 169, 169), false)
        val nodes = game.technologyTree()
        val currentIndex = nodes.indices.firstOrNull { !game.technologyUnlocked(it) } ?: -1
        var y = 101f
        nodes.forEachIndexed { index, node ->
            val done = game.technologyUnlocked(index)
            val rect = RectF(16f, y, w - 16f, y + 29f)
            drawRound(canvas, rect, 7f, if (done) Color.rgb(42, 75, 62) else Color.rgb(28, 42, 49))
            if (!done && index == currentIndex) {
                strokePaint.color = Color.rgb(224, 183, 104)
                strokePaint.strokeWidth = 1f
                canvas.drawRoundRect(rect, 7f, 7f, strokePaint)
            }
            drawText(canvas, if (done) "✓" else (index + 1).toString().padStart(2, '0'),
                rect.left + 10f, rect.centerY() + 4f, 8f, if (done) Color.rgb(235, 206, 140) else Color.rgb(126, 151, 152), true)
            drawText(canvas, node.first, rect.left + 36f, rect.centerY() + 4f, 8f * textScale,
                Color.rgb(238, 233, 217), done)
            drawText(canvas, node.second.toString() + " НАУКИ", rect.right - 10f, rect.centerY() + 4f, 7f,
                Color.rgb(163, 183, 176), false, Paint.Align.RIGHT)
            y += 34f
        }
        drawText(canvas, "СЛЕДУЮЩАЯ ЦЕЛЬ: " + game.nextTechnology(), 20f, y + 8f, 7f, Color.rgb(226, 188, 111), true)
        technologyBackRect = menuButton(canvas, w, h - 63f, 42f, "НАЗАД", true)
    }

    private fun drawSettings(canvas: Canvas, w: Float, h: Float) {
        drawBackdrop(canvas, w, h)
        drawText(canvas, "НАСТРОЙКИ", 24f, 58f, 22f * textScale, Color.rgb(244, 237, 220), true)
        drawText(canvas, "Настрой интерфейс под себя", 24f, 82f, 9f, Color.rgb(150, 171, 171), false)
        val rows = listOf("Контрастная тема" to highContrast, "Крупный текст" to largeText, "Тактильный отклик" to haptics)
        var y = if (w > h) 78f else h * 0.18f
        rows.forEachIndexed { index, pair ->
            val rect = RectF(if (w > h) w * 0.16f else 20f, y, if (w > h) w * 0.84f else w - 20f, y + 48f)
            drawRound(canvas, rect, 11f, Color.rgb(30, 45, 51))
            canvas.drawRoundRect(rect, 11f, 11f, panelStroke)
            drawText(canvas, pair.first, rect.left + 14f, rect.centerY() + 4f, 10f * textScale, Color.rgb(241, 235, 218), true)
            drawText(canvas, if (pair.second) "ВКЛ" else "ВЫКЛ", rect.right - 65f, rect.centerY() + 4f, 8f,
                if (pair.second) Color.rgb(226, 186, 104) else Color.rgb(137, 154, 155), true)
            when (index) {
                0 -> paletteRect = rect
                1 -> largeTextRect = rect
                2 -> hapticsRect = rect
            }
            y += if (w > h) 55f else 61f
        }
        languageRect = RectF(if (w > h) w * 0.16f else 20f, y, if (w > h) w * 0.84f else w - 20f, y + 48f)
        drawRound(canvas, languageRect, 11f, Color.rgb(30, 45, 51))
        canvas.drawRoundRect(languageRect, 11f, 11f, panelStroke)
        drawText(canvas, "ЯЗЫК: ${GameLocale.displayName()}", languageRect.left + 14f, languageRect.centerY() + 4f, 10f * textScale, Color.rgb(241, 235, 218), true)
        drawText(canvas, "‹   ›", languageRect.right - 48f, languageRect.centerY() + 4f, 12f, Color.rgb(226, 186, 104), true)
        backRect = menuButton(canvas, w, h - 60f, 42f, "НАЗАД", true)
    }

    private fun drawCodex(canvas: Canvas, w: Float, h: Float) {
        drawBackdrop(canvas, w, h)
        drawText(canvas, "ЛЕТОПИСЬ", 24f, 58f, 22f * textScale, Color.rgb(244, 237, 220), true)
        drawText(canvas, "Три пути к победе и правила державы", 24f, 82f, 9f, Color.rgb(150, 171, 171), false)
        val panel = RectF(18f, 105f, w - 18f, h - 140f)
        drawRound(canvas, panel, 14f, Color.rgb(27, 41, 47))
        canvas.drawRoundRect(panel, 14f, 14f, panelStroke)
        val sections = listOf(
            "01 · ОСНОВАНИЕ" to "Выбери поселенца, нажми ПЕРЕМЕСТИТЬ и коснись соседнего гекса. На равнине основай город.",
            "02 · ЭКОНОМИКА" to "Города приносят золото, еду и науку. Еда растит население. Золото оплачивает найм и улучшения.",
            "03 · АРМИЯ И ОСАДЫ" to "Воины сражаются с варварами и армиями соперников. Во время войны осаждай вражеские города и захватывай их.",
            "04 · ДИПЛОМАТИЯ" to "Заключай торговые договоры, ненападение и союзы. Подарки улучшают отношения. Кара-Джар опаснее других держав.",
            "05 · ТЕХНОЛОГИИ" to "Пятнадцать открытий дают бонусы: бронза усиливает воинов, инженерия улучшает шахты, астрономия расширяет обзор.",
            "06 · ТРИ ПУТИ К ПОБЕДЕ" to "Военное доминирование: захвати две вражеские столицы. Научное превосходство: открой астрономию и контролируй четыре города. Культурное наследие: набери 220 культуры и удерживай три города."
        )
        var y = panel.top + 24f
        sections.forEach { section ->
            drawText(canvas, section.first, panel.left + 13f, y, 8f, Color.rgb(226, 187, 109), true)
            y += 17f
            var line = ""
            section.second.split(" ").forEach { word ->
                val candidate = if (line.isEmpty()) word else line + " " + word
                if (candidate.length > 43) {
                    drawText(canvas, line, panel.left + 13f, y, 7f, Color.rgb(205, 211, 199), false)
                    y += 12f
                    line = word
                } else line = candidate
            }
            if (line.isNotEmpty()) {
                drawText(canvas, line, panel.left + 13f, y, 7f, Color.rgb(205, 211, 199), false)
                y += 12f
            }
            y += 12f
        }
        backRect = menuButton(canvas, w, h - 108f, 46f, "НАЗАД", true)
    }

    private fun startNewGame() {
        game = GameEngine(mapRadiusChoice, difficultyChoice, Random.nextInt(1, Int.MAX_VALUE))
        selectedHex = Hex(0, 0)
        selectedUnitId = 1
        moveMode = false
        screen = AppScreen.GAME
        saveGame()
        feedback()
    }

    private fun continueGame() {
        val raw = prefs.getString("campaign_save", null)
        if (raw.isNullOrBlank()) {
            hasSave = false
            screen = AppScreen.NEW_GAME
            return
        }
        try {
            val data = JSONObject(raw)
            val radius = data.optInt("radius", 4).coerceIn(3, 5)
            val difficulty = data.optInt("difficulty", 1).coerceIn(0, 2)
            val seed = data.optInt("seed", 2026)
            val loaded = GameEngine(radius, difficulty, seed)
            if (loaded.restoreSave(raw)) {
                game = loaded
                selectedHex = game.units.firstOrNull { it.owner == GameEngine.PLAYER }?.hex ?: Hex(0, 0)
                selectedUnitId = game.units.firstOrNull { it.owner == GameEngine.PLAYER }?.id
                screen = AppScreen.GAME
            } else {
                hasSave = false
                screen = AppScreen.NEW_GAME
            }
        } catch (_: Exception) {
            hasSave = false
            screen = AppScreen.NEW_GAME
        }
    }

    private fun saveGame() {
        prefs.edit().putString("campaign_save", game.toSaveJson()).apply()
        hasSave = true
    }

    private fun feedback() {
        if (haptics) performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun openInfo(target: AppScreen) {
        lastInfoScreen = screen
        screen = target
    }

    fun handleBack() {
        when (screen) {
            AppScreen.GAME -> { saveGame(); screen = AppScreen.PAUSE }
            AppScreen.PAUSE -> screen = AppScreen.GAME
            AppScreen.NEW_GAME -> screen = AppScreen.MENU
            AppScreen.SETTINGS, AppScreen.CODEX -> screen = lastInfoScreen
            AppScreen.DIPLOMACY -> screen = AppScreen.GAME
            AppScreen.TECHNOLOGIES -> screen = AppScreen.PAUSE
            AppScreen.MENU -> (context as? Activity)?.finish()
        }
        invalidate()
    }

    private fun drawHeader(canvas: Canvas, w: Float, h: Float) {
        if (w > h) {
            drawText(canvas, "EMPIRE / RISE", 16f, 22f, 10f, Color.rgb(232, 185, 91), true)
            drawText(canvas, "Восхождение · ${game.currentEra()}", 16f, 43f, 14f * textScale, Color.rgb(243, 240, 228), true)
            val gap = 6f
            val chipStart = 158f
            val chipW = ((w - chipStart - 220f - gap * 3f) / 4f).coerceAtLeast(72f)
            drawStatChip(canvas, chipStart, 10f, chipW, "ЗОЛОТО", game.gold.toString(), "◈")
            drawStatChip(canvas, chipStart + chipW + gap, 10f, chipW, "ЕДА", game.food.toString(), "◆")
            drawStatChip(canvas, chipStart + (chipW + gap) * 2f, 10f, chipW, "НАУКА", game.science.toString(), "✦")
            drawStatChip(canvas, chipStart + (chipW + gap) * 3f, 10f, chipW, "КУЛЬТ", game.culture.toString(), "❧")
            val turnLabel = if (game.victory) "ПОБЕДА" else "ХОД ${game.turn} · ${game.currentSeason().uppercase()}"
            val badge = RectF(w - 194f, 13f, w - 108f, 46f)
            drawRound(canvas, badge, 10f, Color.rgb(51, 65, 72))
            drawCentered(canvas, turnLabel, badge.centerX(), 33f, 8f, Color.rgb(242, 207, 135), true)
            diplomacyRect = RectF(w - 101f, 10f, w - 57f, 50f)
            pauseRect = RectF(w - 49f, 10f, w - 10f, 50f)
            drawRound(canvas, diplomacyRect, 9f, Color.rgb(42, 57, 62))
            drawRound(canvas, pauseRect, 9f, Color.rgb(42, 57, 62))
            drawCentered(canvas, "⚖", diplomacyRect.centerX(), diplomacyRect.centerY() + 6f, 16f, Color.rgb(226, 190, 117), true)
            drawCentered(canvas, "Ⅱ", pauseRect.centerX(), pauseRect.centerY() + 6f, 16f, Color.rgb(236, 218, 183), true)
            val banner = RectF(14f, 55f, w - 14f, 77f)
            drawRound(canvas, banner, 8f, if (moveMode) Color.rgb(89, 67, 39) else Color.rgb(34, 52, 58))
            val bannerText = when {
                game.victory -> game.victoryTitle()
                moveMode -> "ВЫБЕРИ СОСЕДНЮЮ КЛЕТКУ ДЛЯ ПЕРЕХОДА"
                game.playerCities().isEmpty() -> "ЦЕЛЬ: ОСНОВАТЬ ПЕРВЫЙ ГОРОД"
                else -> game.message.uppercase()
            }
            drawCentered(canvas, bannerText, banner.centerX(), banner.centerY() + 3f, 8f, Color.rgb(235, 225, 203), true)
            return
        }
        drawText(canvas, "EMPIRE  /  RISE", 18f, 24f, 10f, Color.rgb(232, 185, 91), true)
        drawText(canvas, "Восхождение · ${game.currentEra()}", 18f, 48f, 17f * textScale, Color.rgb(243, 240, 228), true)
        pauseRect = RectF(w - 48f, 12f, w - 12f, 49f)
        drawRound(canvas, pauseRect, 9f, Color.rgb(42, 57, 62))
        drawCentered(canvas, "Ⅱ", pauseRect.centerX(), pauseRect.centerY() + 6f, 16f, Color.rgb(236, 218, 183), true)
        val turnLabel = if (game.victory) "ПОБЕДА" else "ХОД ${game.turn} · ${game.currentSeason().uppercase()}"
        diplomacyRect = RectF(w - 96f, 12f, w - 56f, 49f)
        drawRound(canvas, diplomacyRect, 9f, Color.rgb(42, 57, 62))
        drawCentered(canvas, "⚖", diplomacyRect.centerX(), diplomacyRect.centerY() + 6f, 16f, Color.rgb(226, 190, 117), true)
        val badge = RectF(w - 186f, 15f, w - 103f, 42f)
        drawRound(canvas, badge, 13f, Color.rgb(51, 65, 72))
        drawCentered(canvas, turnLabel, badge.centerX(), 32f, 10f, Color.rgb(242, 207, 135), true)

        val statsTop = 61f
        val gap = 7f
        val chipW = (w - 36f - gap * 3f) / 4f
        drawStatChip(canvas, 14f, statsTop, chipW, "ЗОЛОТО", game.gold.toString(), "◈")
        drawStatChip(canvas, 14f + chipW + gap, statsTop, chipW, "ЕДА", game.food.toString(), "◆")
        drawStatChip(canvas, 14f + (chipW + gap) * 2f, statsTop, chipW, "НАУКА", game.science.toString(), "✦")
        drawStatChip(canvas, 14f + (chipW + gap) * 3f, statsTop, chipW, "КУЛЬТ", game.culture.toString(), "❧")

        val banner = RectF(14f, 99f, w - 14f, 123f)
        drawRound(canvas, banner, 9f, if (moveMode) Color.rgb(89, 67, 39) else Color.rgb(34, 52, 58))
        val bannerText = when {
            game.victory -> "ТРИ ГОРОДА ОСНОВАНЫ · ТЫ ПОБЕДИЛ"
            moveMode -> "ВЫБЕРИ СОСЕДНЮЮ КЛЕТКУ ДЛЯ ПЕРЕХОДА"
            game.playerCities().isEmpty() -> "ЦЕЛЬ: ОСНОВАТЬ ПЕРВЫЙ ГОРОД"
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
        if (w > h) {
            mapRect = RectF(12f, 85f, w * 0.635f, h - 12f)
        } else {
            val top = 131f
            val bottom = min(h * 0.62f, h - 285f).coerceAtLeast(top + 130f)
            mapRect = RectF(12f, top, w - 12f, bottom)
        }
        drawRound(canvas, mapRect, 15f, Color.rgb(24, 36, 44))
        canvas.drawRoundRect(mapRect, 15f, 15f, panelStroke)
        drawText(canvas, "КАРТА МИРА", mapRect.left + 13f, mapRect.top + 17f, 9f, Color.rgb(159, 178, 179), true)
        drawText(canvas, "${game.tiles.size} ГЕКСОВ", mapRect.right - 13f, mapRect.top + 17f, 8f, Color.rgb(113, 140, 148), true, Paint.Align.RIGHT)

        val centerX = mapRect.centerX()
        val centerY = mapRect.centerY() + 8f
        val radius = min((mapRect.width() - 34f) / (3f * game.radius + 2f), (mapRect.height() - 37f) / (3.9f * game.radius)).coerceIn(9f, 25f)
        for (tile in game.tiles) {
            val point = hexCenter(tile.hex, centerX, centerY, radius)
            drawTile(canvas, tile, point.first, point.second, radius)
        }
        drawTradeRoutes(canvas, centerX, centerY, radius)

        drawText(canvas, "ЛЕС   ХОЛМЫ   ГОРЫ   ДЖУНГЛИ   ТУНДРА   РЕСУРСЫ", mapRect.left + 13f, mapRect.bottom - 8f, 6f, Color.rgb(126, 149, 151), false)
    }


    private fun drawTradeRoutes(canvas: Canvas, centerX: Float, centerY: Float, radius: Float) {
        val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 237, 191, 105)
            style = Paint.Style.STROKE
            strokeWidth = 2f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        val capital = game.playerCities().firstOrNull() ?: return
        val start = hexCenter(capital.hex, centerX, centerY, radius)
        for (rival in game.rivals.filter { it.tradeTurns > 0 && !it.atWar }) {
            val foreignCapital = game.rivalCities(rival.profile.id).firstOrNull() ?: continue
            if (game.tile(foreignCapital.hex)?.discovered != true) continue
            val end = hexCenter(foreignCapital.hex, centerX, centerY, radius)
            canvas.drawLine(start.first, start.second, end.first, end.second, routePaint)
            fillPaint.color = rival.profile.color
            canvas.drawCircle(end.first, end.second, 3f, fillPaint)
        }
    }

    private fun drawTile(canvas: Canvas, tile: Tile, cx: Float, cy: Float, radius: Float) {
        val path = hexPath(cx, cy, radius)
        val visible = tile.visible
        val fill = if (!tile.discovered) Color.rgb(20, 31, 39) else tile.terrain.color
        fillPaint.color = fill
        canvas.drawPath(path, fillPaint)
        val borderOwner = game.cities
            .filter { game.distance(it.hex, tile.hex) <= 2 }
            .minByOrNull { game.distance(it.hex, tile.hex) }
            ?.owner
        strokePaint.color = if (tile.hex == selectedHex) Color.rgb(246, 207, 117) else when (borderOwner) {
            GameEngine.PLAYER -> Color.argb(155, 210, 170, 95)
            GameEngine.BARBARIANS, null -> Color.argb(130, 21, 35, 40)
            else -> {
                val nationColor = game.rivalById(borderOwner ?: -1)?.profile?.color ?: Color.DKGRAY
                Color.argb(155, android.graphics.Color.red(nationColor),
                    android.graphics.Color.green(nationColor), android.graphics.Color.blue(nationColor))
            }
        }
        strokePaint.strokeWidth = if (tile.hex == selectedHex) 2f else 1f
        canvas.drawPath(path, strokePaint)

        if (tile.discovered) {
            if (!visible) {
                fillPaint.color = Color.argb(130, 13, 23, 31)
                canvas.drawPath(path, fillPaint)
            } else {
                drawTerrainArt(canvas, tile.terrain, cx, cy, radius)
                if (tile.river) drawRiverArt(canvas, cx, cy, radius)
                tile.wonder?.let { drawWonderArt(canvas, cx, cy, radius) }
                tile.improvement?.let {
                    drawRound(canvas, RectF(cx - 10f, cy + radius * 0.33f, cx + 10f, cy + radius * 0.33f + 10f), 4f, Color.rgb(232, 185, 91))
                    drawCentered(canvas, if (it == Improvement.FARM) "F" else "M", cx, cy + radius * 0.33f + 7.5f, 7f, Color.rgb(32, 40, 37), true)
                }
                val city = game.cityAt(tile.hex)
                if (city != null) {
                    fillPaint.color = when (city.owner) {
                        GameEngine.PLAYER -> NationCatalog.player.color
                        else -> game.rivalById(city.owner)?.profile?.color ?: Color.rgb(230, 184, 91)
                    }
                    canvas.drawCircle(cx, cy - radius * 0.2f, radius * 0.39f, fillPaint)
                    drawCentered(canvas, "⌂", cx, cy - radius * 0.05f, radius * 0.58f, Color.rgb(27, 38, 40), true)
                    if (city.defense < 3) {
                        drawCentered(canvas, "D" + city.defense, cx, cy + radius * 0.61f, radius * 0.3f, Color.rgb(250, 231, 183), true)
                    }
                    if (city.owner != GameEngine.PLAYER) {
                        drawCentered(canvas, city.name.take(1), cx, cy + radius * 0.55f, radius * 0.34f, Color.rgb(245, 239, 218), true)
                    }
                }
                tile.resource?.let { resource ->
                    val badge = RectF(cx + radius * 0.16f, cy + radius * 0.19f, cx + radius * 0.82f, cy + radius * 0.82f)
                    drawRound(canvas, badge, 3f, Color.rgb(32, 45, 43))
                    drawCentered(canvas, resource.marker, badge.centerX(), badge.centerY() + radius * 0.10f, radius * 0.38f, Color.rgb(240, 218, 164), true)
                }
                val unit = game.unitAt(tile.hex)
                if (unit != null) {
                    val color = when (unit.owner) {
                        GameEngine.PLAYER -> if (unit.kind == UnitKind.SETTLER) Color.rgb(239, 215, 164) else Color.rgb(118, 184, 218)
                        GameEngine.BARBARIANS -> Color.rgb(202, 83, 75)
                        else -> game.rivalById(unit.owner)?.profile?.color ?: Color.rgb(202, 83, 75)
                    }
                    fillPaint.color = color
                    canvas.drawCircle(cx + radius * 0.53f, cy - radius * 0.49f, radius * 0.31f, fillPaint)
                    drawCentered(canvas, unit.kind.marker, cx + radius * 0.53f, cy - radius * 0.37f, radius * 0.39f, Color.rgb(25, 34, 39), true)
                }
            }
        } else {
            drawCentered(canvas, "?", cx, cy + 4f, radius * 0.6f, Color.rgb(82, 102, 111), true)
        }
    }


    private fun drawTerrainArt(canvas: Canvas, terrain: Terrain, cx: Float, cy: Float, radius: Float) {
        when (terrain) {
            Terrain.PLAINS -> {
                strokePaint.color = Color.argb(170, 226, 218, 164)
                strokePaint.strokeWidth = 1f
                canvas.drawLine(cx - radius * 0.45f, cy + radius * 0.18f, cx - radius * 0.18f, cy - radius * 0.15f, strokePaint)
                canvas.drawLine(cx + radius * 0.12f, cy + radius * 0.28f, cx + radius * 0.42f, cy - radius * 0.08f, strokePaint)
            }
            Terrain.FOREST -> {
                for (offset in listOf(-0.3f, 0f, 0.3f)) {
                    val tx = cx + radius * offset
                    fillPaint.color = Color.rgb(33, 75, 52)
                    val tree = Path().apply {
                        moveTo(tx, cy - radius * 0.46f)
                        lineTo(tx - radius * 0.21f, cy + radius * 0.13f)
                        lineTo(tx + radius * 0.21f, cy + radius * 0.13f)
                        close()
                    }
                    canvas.drawPath(tree, fillPaint)
                }
            }
            Terrain.HILLS -> {
                strokePaint.color = Color.argb(205, 232, 204, 145)
                strokePaint.strokeWidth = 2f
                canvas.drawArc(RectF(cx - radius * 0.43f, cy - radius * 0.12f, cx + radius * 0.02f, cy + radius * 0.34f), 190f, 160f, false, strokePaint)
                canvas.drawArc(RectF(cx - radius * 0.03f, cy - radius * 0.32f, cx + radius * 0.43f, cy + radius * 0.14f), 190f, 160f, false, strokePaint)
            }
            Terrain.MOUNTAIN -> {
                fillPaint.color = Color.rgb(220, 218, 202)
                val peak = Path().apply {
                    moveTo(cx - radius * 0.48f, cy + radius * 0.3f)
                    lineTo(cx - radius * 0.04f, cy - radius * 0.48f)
                    lineTo(cx + radius * 0.48f, cy + radius * 0.3f)
                    close()
                }
                canvas.drawPath(peak, fillPaint)
                fillPaint.color = Color.rgb(111, 121, 127)
                val shade = Path().apply {
                    moveTo(cx - radius * 0.18f, cy - radius * 0.22f)
                    lineTo(cx - radius * 0.04f, cy - radius * 0.48f)
                    lineTo(cx + radius * 0.16f, cy - radius * 0.17f)
                    lineTo(cx + radius * 0.02f, cy - radius * 0.08f)
                    close()
                }
                canvas.drawPath(shade, fillPaint)
            }
            Terrain.WATER -> {
                strokePaint.color = Color.argb(195, 178, 218, 226)
                strokePaint.strokeWidth = 1.4f
                for (offset in listOf(-0.22f, 0f, 0.22f)) {
                    val y = cy + radius * offset
                    canvas.drawArc(RectF(cx - radius * 0.4f, y - 3f, cx + radius * 0.4f, y + 3f), 0f, 180f, false, strokePaint)
                }
            }
            Terrain.DESERT -> {
                fillPaint.color = Color.argb(160, 239, 211, 153)
                canvas.drawCircle(cx - radius * 0.24f, cy - radius * 0.13f, 1.3f, fillPaint)
                canvas.drawCircle(cx + radius * 0.22f, cy + radius * 0.13f, 1.5f, fillPaint)
            }
            Terrain.JUNGLE -> {
                fillPaint.color = Color.rgb(28, 73, 46)
                for (offset in listOf(-0.28f, 0.12f, 0.43f)) {
                    val tx = cx + radius * offset
                    val leaf = Path().apply {
                        moveTo(tx, cy - radius * 0.4f)
                        quadTo(tx - radius * 0.34f, cy - radius * 0.05f, tx - radius * 0.12f, cy + radius * 0.27f)
                        quadTo(tx + radius * 0.24f, cy + radius * 0.08f, tx, cy - radius * 0.4f)
                    }
                    canvas.drawPath(leaf, fillPaint)
                }
            }
            Terrain.TUNDRA -> {
                strokePaint.color = Color.argb(190, 225, 238, 230)
                strokePaint.strokeWidth = 1.3f
                canvas.drawLine(cx - radius * 0.35f, cy + radius * 0.19f, cx + radius * 0.34f, cy - radius * 0.18f, strokePaint)
                canvas.drawLine(cx - radius * 0.23f, cy - radius * 0.18f, cx + radius * 0.28f, cy + radius * 0.24f, strokePaint)
            }
            Terrain.MARSH -> {
                strokePaint.color = Color.argb(190, 205, 215, 163)
                strokePaint.strokeWidth = 1.4f
                for (offset in listOf(-0.26f, 0f, 0.26f)) {
                    val x = cx + radius * offset
                    canvas.drawLine(x, cy + radius * 0.27f, x + radius * 0.08f, cy - radius * 0.2f, strokePaint)
                }
            }
        }
    }


    private fun drawRiverArt(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val river = Path().apply {
            moveTo(cx - radius * 0.22f, cy - radius * 0.48f)
            cubicTo(cx + radius * 0.18f, cy - radius * 0.12f,
                cx - radius * 0.2f, cy + radius * 0.12f,
                cx + radius * 0.12f, cy + radius * 0.48f)
        }
        strokePaint.color = Color.argb(230, 159, 220, 218)
        strokePaint.strokeWidth = maxOf(1.7f, radius * 0.085f)
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.setShadowLayer(2f, 0f, 0f, Color.argb(120, 74, 173, 180))
        canvas.drawPath(river, strokePaint)
        strokePaint.clearShadowLayer()
        strokePaint.strokeCap = Paint.Cap.BUTT
        strokePaint.color = Color.argb(170, 231, 245, 220)
        strokePaint.strokeWidth = maxOf(0.7f, radius * 0.025f)
        canvas.drawPath(river, strokePaint)
    }

    private fun drawWonderArt(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val r = radius * 0.34f
        fillPaint.color = Color.rgb(242, 206, 126)
        canvas.drawCircle(cx, cy - radius * 0.32f, r * 1.24f, fillPaint)
        strokePaint.color = Color.rgb(255, 242, 190)
        strokePaint.strokeWidth = 1.2f
        val rays = Path()
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val inner = r * 0.48f
            val outer = r * if (i % 2 == 0) 1.75f else 1.25f
            val x1 = cx + kotlin.math.cos(a).toFloat() * inner
            val y1 = cy - radius * 0.32f + kotlin.math.sin(a).toFloat() * inner
            val x2 = cx + kotlin.math.cos(a).toFloat() * outer
            val y2 = cy - radius * 0.32f + kotlin.math.sin(a).toFloat() * outer
            if (i == 0) rays.moveTo(x1, y1) else rays.lineTo(x1, y1)
            rays.lineTo(x2, y2)
        }
        canvas.drawPath(rays, strokePaint)
        drawCentered(canvas, "✧", cx, cy - radius * 0.24f, r * 1.7f, Color.rgb(74, 55, 33), true)
    }

    private fun drawSelection(canvas: Canvas, w: Float) {
        val landscape = w > height / densityScale
        val rect = if (landscape) RectF(mapRect.right + 10f, mapRect.top, w - 14f, mapRect.top + 102f)
            else RectF(14f, mapRect.bottom + 9f, w - 14f, mapRect.bottom + 91f)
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
                title = "${unit.kind.title} · здоровье ${unit.hp}/${game.maxUnitHp(unit)}"
                subtitle = if (unit.kind == UnitKind.SETTLER) "Основывает новые города · перемещений: ${unit.moves}" else "Защищает земли и сражается с варварами · ходов: ${unit.moves}"
            }
            city != null -> {
                val ownerName = if (city.owner == GameEngine.PLAYER) "Твоя держава" else game.rivalById(city.owner)?.profile?.name ?: "Чужая держава"
                title = "Город ${city.name} · население ${city.population}"
                subtitle = ownerName + " · город приносит ресурсы каждый ход"
            }
            tile == null || !tile.discovered -> {
                title = "Неизведанная территория"
                subtitle = "Отправь отряд, чтобы открыть эту часть карты"
            }
            else -> {
                title = tile.terrain.title +
                    (tile.wonder?.let { " · Чудо природы" } ?: "") +
                    (tile.improvement?.let { " · ${it.title}" } ?: "")
                subtitle = when {
                    tile.wonder != null -> tile.wonder + " · +2 культуры, науки и золота рядом с городом"
                    tile.river -> "Река · +1 еды и золота в зоне города"
                    !tile.visible -> "Разведанная местность · сейчас скрыта туманом войны"
                    unit != null -> "Выбран ${unit.kind.title.lowercase()} · выбери действие ниже"
                    else -> "${tile.terrain.title} · ${if (game.canImprove(selectedHex)) "рядом с городом можно строить улучшения" else "найди подходящее место для поселения"}"
                }
            }
        }
        if (landscape) {
            drawFitText(canvas, title, rect.left + 12f, rect.top + 25f, rect.width() - 24f, 12f, 8f, Color.rgb(245, 240, 226), true)
            drawFitText(canvas, subtitle, rect.left + 12f, rect.top + 44f, rect.width() - 24f, 8f, 6f, Color.rgb(159, 176, 178), false)
            drawFitText(canvas, game.victoryProgress(), rect.left + 12f, rect.top + 63f, rect.width() - 24f, 6.4f, 5f, Color.rgb(190, 170, 128), false)
            drawText(canvas, "${game.playerCities().size} ГОРОД(А) · ${game.score()} ОЧКОВ", rect.left + 12f, rect.bottom - 8f, 7f, Color.rgb(215, 181, 111), true)
        } else {
            drawText(canvas, title, rect.left + 13f, rect.top + 27f, 13f, Color.rgb(245, 240, 226), true)
            drawText(canvas, subtitle, rect.left + 13f, rect.top + 49f, 9f, Color.rgb(159, 176, 178), false)
            drawText(canvas, game.victoryProgress(), rect.left + 13f, rect.top + 63f, 5.8f, Color.rgb(190, 170, 128), false)
            drawText(canvas, "${game.playerCities().size} ГОРОД(А)  ·  ${game.score()} ОЧКОВ", rect.left + 13f, rect.bottom - 7f, 7.5f, Color.rgb(215, 181, 111), true)
        }
    }

    private fun drawActionButtons(canvas: Canvas, w: Float) {
        val landscape = w > height / densityScale
        val top = if (landscape) mapRect.top + 116f else mapRect.bottom + 100f
        val bottom = top + if (landscape) 46f else 55f
        val sideLeft = mapRect.right + 10f
        val sideRight = w - 14f
        val half = (sideRight - sideLeft - 8f) / 2f
        val leftRect = if (landscape) RectF(sideLeft, top, sideLeft + half, bottom) else RectF(14f, top, w / 2f - 5f, bottom)
        val rightRect = if (landscape) RectF(sideLeft + half + 8f, top, sideRight, bottom) else RectF(w / 2f + 5f, top, w - 14f, bottom)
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
                    val siege = game.canSiege(unit)
                    val attack = game.canAttack(unit)
                    val action = when { siege -> Action.SIEGE_CITY; attack -> Action.ATTACK; else -> Action.MOVE }
                    val label = when { siege -> "ОСАДИТЬ ГОРОД"; attack -> "АТАКОВАТЬ"; else -> "ПЕРЕМЕСТИТЬ" }
                    leftButton = ButtonHit(leftRect, label, action, unit.moves > 0)
                    rightButton = ButtonHit(rightRect, "УКРЕПИТЬСЯ", Action.REST, unit.hp < 2 || unit.moves > 0)
                }
                UnitKind.BARBARIAN -> {
                    leftButton = ButtonHit(leftRect, "ВРАГ", Action.NONE, false)
                    rightButton = ButtonHit(rightRect, "", Action.NONE, false)
                }
            }
        } else if (city != null && city.owner == GameEngine.PLAYER) {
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
        endTurnRect = if (w > h) RectF(mapRect.right + 10f, h - 60f, w - 14f, h - 10f)
            else RectF(14f, h - 65f, w - 14f, h - 10f)
        drawRound(canvas, endTurnRect, 13f, if (game.victory) Color.rgb(116, 105, 62) else Color.rgb(197, 149, 70))
        drawCentered(canvas, if (game.victory) game.victoryTitle() else "ЗАВЕРШИТЬ ХОД   ›", endTurnRect.centerX(), endTurnRect.centerY() + 4f,
            if (game.victory) 9.5f else 13f, Color.rgb(31, 39, 39), true)
        val research = game.nextTechnology()
        if (w > h) drawFitText(canvas, "НАУКА: $research", mapRect.right + 14f, h - 66f, w - mapRect.right - 28f, 7f, 5.5f, Color.rgb(135, 157, 159), false)
        else drawText(canvas, "НАУКА: $research", 18f, h - 72f, 7f, Color.rgb(135, 157, 159), false)
    }

    private fun handleAction(button: ButtonHit) {
        if (!button.enabled) return
        when (button.action) {
            Action.FOUND_CITY -> game.foundCity(selectedUnitId)
            Action.MOVE -> moveMode = true
            Action.CANCEL_MOVE -> moveMode = false
            Action.ATTACK -> game.attackNearest(selectedUnitId)
            Action.SIEGE_CITY -> game.siegeNearestCity(selectedUnitId)
            Action.REST -> game.rest(selectedUnitId)
            Action.RECRUIT_WARRIOR -> game.recruit(game.cityAt(selectedHex)?.id, UnitKind.WARRIOR)
            Action.RECRUIT_SETTLER -> game.recruit(game.cityAt(selectedHex)?.id, UnitKind.SETTLER)
            Action.FARM -> game.buildImprovement(selectedHex, Improvement.FARM)
            Action.MINE -> game.buildImprovement(selectedHex, Improvement.MINE)
            Action.NONE -> Unit
        }
        saveGame()
        feedback()
        invalidate()
    }

    private fun selectMapHex(hex: Hex) {
        if (moveMode) {
            val moved = game.moveUnit(selectedUnitId, hex)
            moveMode = false
            if (moved) selectedHex = game.unitById(selectedUnitId)?.hex ?: hex
            saveGame()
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
        if (event.action != MotionEvent.ACTION_UP) return true
        val x = event.x / densityScale
        val y = event.y / densityScale
        when (screen) {
            AppScreen.MENU -> when {
                newGameRect.contains(x, y) -> screen = AppScreen.NEW_GAME
                continueRect.contains(x, y) -> continueGame()
                codexRect.contains(x, y) -> openInfo(AppScreen.CODEX)
                settingsRect.contains(x, y) -> openInfo(AppScreen.SETTINGS)
                exitRect.contains(x, y) -> (context as? Activity)?.finish()
            }
            AppScreen.NEW_GAME -> when {
                radiusMinusRect.contains(x, y) -> mapRadiusChoice = (mapRadiusChoice - 1).coerceAtLeast(3)
                radiusPlusRect.contains(x, y) -> mapRadiusChoice = (mapRadiusChoice + 1).coerceAtMost(5)
                difficultyMinusRect.contains(x, y) -> difficultyChoice = (difficultyChoice - 1).coerceAtLeast(0)
                difficultyPlusRect.contains(x, y) -> difficultyChoice = (difficultyChoice + 1).coerceAtMost(2)
                startRect.contains(x, y) -> startNewGame()
                backRect.contains(x, y) -> screen = AppScreen.MENU
            }
            AppScreen.GAME -> when {
                diplomacyRect.contains(x, y) -> { screen = AppScreen.DIPLOMACY; diplomacyIndex = 0 }
                pauseRect.contains(x, y) -> { saveGame(); screen = AppScreen.PAUSE }
                endTurnRect.contains(x, y) -> {
                    if (!game.victory) game.endTurn()
                    moveMode = false
                    saveGame()
                    feedback()
                }
                leftButton.rect.contains(x, y) -> handleAction(leftButton)
                rightButton.rect.contains(x, y) -> handleAction(rightButton)
                mapRect.contains(x, y) -> hitTestMap(x, y)?.let { selectMapHex(it) }
            }
            AppScreen.PAUSE -> when {
                continueRect.contains(x, y) -> screen = AppScreen.GAME
                diplomacyRect.contains(x, y) -> screen = AppScreen.DIPLOMACY
                technologyTreeRect.contains(x, y) -> screen = AppScreen.TECHNOLOGIES
                settingsRect.contains(x, y) -> openInfo(AppScreen.SETTINGS)
                codexRect.contains(x, y) -> openInfo(AppScreen.CODEX)
                newGameRect.contains(x, y) -> { saveGame(); screen = AppScreen.MENU }
            }
            AppScreen.SETTINGS -> when {
                paletteRect.contains(x, y) -> {
                    highContrast = !highContrast
                    prefs.edit().putBoolean("high_contrast", highContrast).apply()
                }
                largeTextRect.contains(x, y) -> {
                    largeText = !largeText
                    prefs.edit().putBoolean("large_text", largeText).apply()
                }
                hapticsRect.contains(x, y) -> {
                    haptics = !haptics
                    prefs.edit().putBoolean("haptics", haptics).apply()
                }
                languageRect.contains(x, y) -> {
                    GameLocale.cycle()
                    prefs.edit().putString("language", GameLocale.current()).apply()
                    feedback()
                }
                backRect.contains(x, y) -> screen = lastInfoScreen
            }
            AppScreen.CODEX -> if (backRect.contains(x, y)) screen = lastInfoScreen
            AppScreen.DIPLOMACY -> {
                when {
                    diplomacyPrevRect.contains(x, y) -> diplomacyIndex = (diplomacyIndex - 1).mod(game.rivals.size.coerceAtLeast(1))
                    diplomacyNextRect.contains(x, y) -> diplomacyIndex = (diplomacyIndex + 1).mod(game.rivals.size.coerceAtLeast(1))
                    diplomacyBackRect.contains(x, y) -> screen = AppScreen.GAME
                    else -> diplomacyActionRects.firstOrNull { it.first.contains(x, y) }?.let { action ->
                        val id = game.rivals.getOrNull(diplomacyIndex)?.profile?.id
                        if (id != null) {
                            when (action.second) {
                                0 -> game.signTradeAgreement(id)
                                1 -> game.signNonAggression(id)
                                2 -> game.signAlliance(id)
                                3 -> game.sendDiplomaticGift(id)
                                4 -> {
                                    val rival = game.rivalById(id)
                                    if (rival?.atWar == true) game.offerPeace(id) else game.declareWar(id)
                                }
                            }
                            saveGame()
                            feedback()
                        }
                    }
                }
            }
            AppScreen.TECHNOLOGIES -> if (technologyBackRect.contains(x, y)) screen = AppScreen.PAUSE
        }
        invalidate()
        return true
    }

    private fun hitTestMap(x: Float, y: Float): Hex? {
        val centerX = mapRect.centerX()
        val centerY = mapRect.centerY() + 8f
        val radius = min((mapRect.width() - 34f) / (3f * game.radius + 2f), (mapRect.height() - 37f) / (3.9f * game.radius)).coerceIn(9f, 25f)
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

    private fun drawFitText(canvas: Canvas, text: String, x: Float, y: Float, maxWidth: Float, baseSize: Float, minSize: Float, color: Int, bold: Boolean) {
        var drawSize = baseSize
        textPaint.textSize = drawSize
        while (textPaint.measureText(GameLocale.translate(text)) > maxWidth && drawSize > minSize) {
            drawSize -= 0.5f
            textPaint.textSize = drawSize
        }
        drawText(canvas, text, x, y, drawSize, color, bold)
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
        val localizedText = GameLocale.translate(text)
        textPaint.textSize = size
        textPaint.color = color
        textPaint.textAlign = align
        textPaint.typeface = android.graphics.Typeface.create(
            "sans-serif",
            if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
        )
        canvas.drawText(localizedText, x, y, textPaint)
    }

    private fun drawCentered(canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean) {
        drawText(canvas, text, x, y, size, color, bold, Paint.Align.CENTER)
    }
}
