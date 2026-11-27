package com.yourname.arrowblast.game.generator

enum class DifficultyTier(
    val id: String,
    val label: String,
    val range: IntRange,
    val badgeColorHex: Long
) {
    BEGINNER("beginner", "Beginner", 1..10, 0xFF4CAF50L),
    EASY_MEDIUM("easy_medium", "Easy to Medium", 11..30, 0xFF26A69AL),
    MEDIUM_HARD("medium_hard", "Medium to Hard", 31..50, 0xFFFF9800L),
    HARD("hard", "Hard", 51..70, 0xFFF57C00L),
    VERY_HARD("very_hard", "Very Hard", 71..90, 0xFFE53935L),
    EXTREME("extreme", "Extreme", 91..100, 0xFF8E24AAL);

    companion object {
        fun forLevel(levelNumber: Int): DifficultyTier {
            return entries.firstOrNull { levelNumber in it.range }
                ?: if (levelNumber < 1) BEGINNER else EXTREME
        }
    }
}

data class LevelPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val startLevel: Int,
    val endLevel: Int
) {
    val levelCount: Int get() = (endLevel - startLevel + 1).coerceAtLeast(0)
}

/**
 * Modular level pack registry.
 * To add Levels 101, 102, 103... in a future app update, append a new LevelPack here
 * and update totalCampaignLevels without rewriting existing packs 1..100.
 */
object LevelPackRegistry {

    const val CORE_CLASSIC_END_LEVEL = 30
    const val TOTAL_CAMPAIGN_LEVELS = 100

    val packs: List<LevelPack> = listOf(
        LevelPack(
            id = "pack_core_1_30",
            title = "Classic Beginnings",
            subtitle = "Levels 1–30 • Original Handcrafted Progression",
            startLevel = 1,
            endLevel = 30
        ),
        LevelPack(
            id = "pack_master_31_100",
            title = "Master Labyrinth",
            subtitle = "Levels 31–100 • Complex Paths & Extreme Trials",
            startLevel = 31,
            endLevel = 100
        )
    )

    fun totalLevels(): Int = packs.maxOfOrNull { it.endLevel } ?: TOTAL_CAMPAIGN_LEVELS

    fun packForLevel(levelNumber: Int): LevelPack {
        return packs.firstOrNull { levelNumber in it.startLevel..it.endLevel } ?: packs.last()
    }

    fun clampUnlockLevel(candidate: Int): Int = candidate.coerceIn(1, totalLevels())
}
