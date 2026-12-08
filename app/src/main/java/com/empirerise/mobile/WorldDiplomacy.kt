package com.empirerise.mobile

data class NationProfile(
    val id: Int,
    val name: String,
    val title: String,
    val emblem: String,
    val color: Int,
    val temperament: String,
    val aggression: Int,
    val commerce: Int,
    val research: Int
)

object NationCatalog {
    val player = NationProfile(1, "Аурелия", "Союз вольных городов", "✦", 0xFFE0B66A.toInt(), "Созидатели", 35, 55, 55)
    val rivals = listOf(
        NationProfile(10, "Вестмарк", "Купеческая лига", "⚓", 0xFF75B9BE.toInt(), "Торговцы", 28, 92, 48),
        NationProfile(11, "Сильванор", "Лесное королевство", "❧", 0xFF83B77A.toInt(), "Учёные", 34, 52, 94),
        NationProfile(12, "Кара-Джар", "Степная держава", "⚔", 0xFFC97962.toInt(), "Милитаристы", 88, 42, 38)
    )
}

data class RivalNation(
    val profile: NationProfile,
    var gold: Int = 55,
    var food: Int = 0,
    var science: Int = 0,
    var techLevel: Int = 0,
    var relation: Int = 0,
    var atWar: Boolean = false,
    var tradeTurns: Int = 0,
    var nonAggressionTurns: Int = 0,
    var allianceTurns: Int = 0,
    var lastAction: String = "Пока нет дипломатических контактов",
    var aiMood: String = "Осторожное наблюдение"
) {
    fun relationshipName(): String = when {
        atWar -> "ВОЙНА"
        allianceTurns > 0 -> "СОЮЗ"
        relation >= 65 -> "ДРУЖБА"
        relation >= 25 -> "ТЁПЛЫЕ ОТНОШЕНИЯ"
        relation >= -20 -> "НЕЙТРАЛИТЕТ"
        relation >= -60 -> "НАПРЯЖЕНИЕ"
        else -> "ВРАЖДА"
    }

    fun relationDescription(): String = when {
        atWar -> "Границы закрыты. Армии ведут боевые действия."
        allianceTurns > 0 -> "Союзники делятся выгодами и не могут объявлять войну."
        relation >= 65 -> "Надёжный партнёр. Открыты лучшие дипломатические сделки."
        relation >= 25 -> "Партнёр готов обсуждать торговлю и договоры."
        relation >= -20 -> "Отношения ровные, но доверие ещё предстоит заслужить."
        relation >= -60 -> "Ошибочный шаг может привести к конфликту."
        else -> "Почти любое предложение будет встречено отказом."
    }
}

enum class StrategicResource(val title: String, val marker: String) {
    WHEAT("Зерно", "W"),
    IRON("Железо", "Fe"),
    HORSES("Кони", "H"),
    GEMS("Самоцветы", "G"),
    FISH("Рыба", "≈")
}
