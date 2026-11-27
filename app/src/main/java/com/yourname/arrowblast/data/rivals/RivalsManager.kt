package com.yourname.arrowblast.data.rivals

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.random.Random

data class RivalEntry(
    val rank: Int,
    val name: String,
    val score: Int,
    val badge: String,
    val isPlayer: Boolean
)

data class LeaderboardSnapshot(
    val weekId: Long,
    val entries: List<RivalEntry>,
    val playerRank: Int,
    val playerQualifiedForMondayPrize: Boolean
)

object RivalsManager {

    const val MONDAY_TOP10_HINT_PRIZE = 2

    private val adjectives = listOf(
        "Swift", "Clever", "Bright", "Calm", "Sharp", "Silent", "Golden", "Silver",
        "Steady", "Brave", "Nimble", "Crisp", "Amber", "Cobalt", "Velvet", "Solar",
        "Lunar", "Frost", "Mint", "Coral", "Zen", "Lucky", "Quick", "Wise",
        "Neat", "Bold", "Keen", "Clear", "Pure", "Vivid"
    )

    private val nouns = listOf(
        "Fox", "Owl", "Hawk", "Lynx", "Otter", "Crane", "Panda", "Koala",
        "Finch", "Heron", "Raven", "Wren", "Bear", "Wolf", "Deer", "Hare",
        "Puffin", "Falcon", "Badger", "Seal", "Robin", "Tiger", "Spark", "Leaf",
        "Comet", "Arrow", "Prism", "Wave", "Brook", "Peak"
    )

    // ~300 deterministic challenger nicknames built cleanly from curated word pairs + tags
    val challengerPool: List<String> by lazy {
        val list = ArrayList<String>(300)
        var i = 0
        for (adj in adjectives) {
            for (noun in nouns) {
                if (list.size >= 300) break
                val suffix = if (i % 3 == 0) "" else "${(i % 89) + 10}"
                list.add("$adj$noun$suffix")
                i++
            }
            if (list.size >= 300) break
        }
        list
    }

    fun currentWeekId(nowMillis: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(tz).apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = nowMillis
        }
        val offset = cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET)
        val epochDay = (nowMillis + offset) / 86_400_000L
        // Jan 1 1970 was Thursday (day index 3 since Monday=0). Shift so Monday starts a new integer week!
        return (epochDay + 3L) / 7L
    }

    fun dayProgressInWeek(nowMillis: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Double {
        val cal = Calendar.getInstance(tz).apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = nowMillis
        }
        val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return ((dow * 24.0 + hour) / 168.0).coerceIn(0.05, 1.0)
    }

    fun buildWeeklyBoard(
        playerStars: Int,
        playerLevelsCleared: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): LeaderboardSnapshot {
        val weekId = currentWeekId(nowMillis)
        val progress = dayProgressInWeek(nowMillis)
        val playerWeeklyScore = max(0, (playerStars * 15) + (playerLevelsCleared * 25))
        return buildBoard(
            seed = weekId * 0x9E3779B97F4A7C15uL.toLong(),
            weekId = weekId,
            playerScore = playerWeeklyScore,
            maxRivalCeiling = (180 + (progress * 1150)).toInt(),
            progressFactor = progress
        )
    }

    fun buildAllTimeBoard(
        playerIq: Int,
        playerTotalStars: Int,
        playerLevelsCleared: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): LeaderboardSnapshot {
        val weekId = currentWeekId(nowMillis)
        val playerScore = (playerIq * 8) + (playerTotalStars * 35) + (playerLevelsCleared * 40)
        return buildBoard(
            seed = 0xBF58476D1CE4E5B9uL.toLong(),
            weekId = weekId,
            playerScore = playerScore,
            maxRivalCeiling = max(4800, playerScore + 1200),
            progressFactor = 1.0
        )
    }

    private fun buildBoard(
        seed: Long,
        weekId: Long,
        playerScore: Int,
        maxRivalCeiling: Int,
        progressFactor: Double
    ): LeaderboardSnapshot {
        val rng = Random(seed)
        val pool = challengerPool.shuffled(rng).take(35)
        val flags = listOf("🌟", "🎯", "🧩", "⚡", "🏆", "🌿", "🔷", "✨")

        val raw = ArrayList<RivalEntry>(pool.size + 1)
        pool.forEachIndexed { idx, name ->
            val rankRatio = 1.0 - (idx.toDouble() / pool.size)
            val variance = rng.nextInt(-30, 35)
            val s = max(25, (maxRivalCeiling * (0.12 + 0.85 * rankRatio * rankRatio) * progressFactor).toInt() + variance)
            raw.add(
                RivalEntry(
                    rank = 0,
                    name = name,
                    score = s,
                    badge = flags[idx % flags.size],
                    isPlayer = false
                )
            )
        }
        raw.add(
            RivalEntry(
                rank = 0,
                name = "You",
                score = playerScore,
                badge = "👑",
                isPlayer = true
            )
        )

        val sorted = raw.sortedWith(
            compareByDescending<RivalEntry> { it.score }
                .thenByDescending { it.isPlayer }
                .thenBy { it.name }
        ).mapIndexed { i, entry ->
            entry.copy(rank = i + 1)
        }

        val playerRank = sorted.first { it.isPlayer }.rank
        return LeaderboardSnapshot(
            weekId = weekId,
            entries = sorted,
            playerRank = playerRank,
            playerQualifiedForMondayPrize = playerRank <= 10 && playerScore > 0
        )
    }
}
