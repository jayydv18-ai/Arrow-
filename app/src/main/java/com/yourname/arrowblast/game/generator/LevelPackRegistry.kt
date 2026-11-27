package com.yourname.arrowblast.game.generator

enum class DifficultyTier(
    val id: String,
    val label: String,
    val range: IntRange,
    val badgeColorHex: Long
) {
    BEGINNER("beginner", "Beginner", 1..15, 0xFF4CAF50L),
    EASY_MEDIUM("easy_medium", "Easy to Medium", 16..45, 0xFF26A69AL),
    MEDIUM_HARD("medium_hard", "Medium to Hard", 46..85, 0xFFFF9800L),
    HARD("hard", "Hard", 86..120, 0xFFF57C00L),
    VERY_HARD("very_hard", "Very Hard", 121..140, 0xFFE53935L),
    EXTREME("extreme", "Extreme", 141..150, 0xFF8E24AAL);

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
 * Modular level pack registry for 150 campaign levels.
 */
object LevelPackRegistry {

    const val CORE_CLASSIC_END_LEVEL = 30
    const val TOTAL_CAMPAIGN_LEVELS = 150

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
        ),
        LevelPack(
            id = "pack_apex_101_150",
            title = "Apex Mastery",
            subtitle = "Levels 101–150 • Ultimate Arrow Maze Trials",
            startLevel = 101,
            endLevel = 150
        )
    )

    fun totalLevels(): Int = packs.maxOfOrNull { it.endLevel } ?: TOTAL_CAMPAIGN_LEVELS

    fun packForLevel(levelNumber: Int): LevelPack {
        return packs.firstOrNull { levelNumber in it.startLevel..it.endLevel } ?: packs.last()
    }

    fun clampUnlockLevel(candidate: Int): Int = candidate.coerceIn(1, totalLevels())
}
