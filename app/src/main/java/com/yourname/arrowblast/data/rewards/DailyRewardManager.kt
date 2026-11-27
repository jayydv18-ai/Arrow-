package com.yourname.arrowblast.data.rewards

import java.util.Calendar
import java.util.TimeZone

data class DailyRewardTier(
    val day: Int,
    val hintsAwarded: Int,
    val label: String,
    val isGrandDay: Boolean = false
)

data class DailyRewardStatus(
    val currentDayIndex: Int, // 0..6 for UI highlighting
    val canClaimToday: Boolean,
    val streakBrokenReset: Boolean,
    val tiers: List<DailyRewardTier>
)

data class DailyClaimResult(
    val claimedTier: DailyRewardTier,
    val newLastClaimDay: Long,
    val newStreakIndex: Int
)

object DailyRewardManager {

    val rewardTiers: List<DailyRewardTier> = listOf(
        DailyRewardTier(1, 1, "+1 Hint"),
        DailyRewardTier(2, 1, "+1 Hint"),
        DailyRewardTier(3, 2, "+2 Hints"),
        DailyRewardTier(4, 1, "+1 Hint"),
        DailyRewardTier(5, 2, "+2 Hints"),
        DailyRewardTier(6, 2, "+2 Hints"),
        DailyRewardTier(7, 3, "+3 Hints", isGrandDay = true)
    )

    fun localEpochDay(nowMillis: Long = System.currentTimeMillis(), timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val offset = cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET)
        return (nowMillis + offset) / 86_400_000L
    }

    fun evaluateStatus(
        lastClaimEpochDay: Long,
        storedStreakIndex: Int,
        todayEpochDay: Long = localEpochDay()
    ): DailyRewardStatus {
        if (lastClaimEpochDay < 0L) {
            return DailyRewardStatus(
                currentDayIndex = 0,
                canClaimToday = true,
                streakBrokenReset = false,
                tiers = rewardTiers
            )
        }

        val delta = todayEpochDay - lastClaimEpochDay
        return when {
            delta <= 0L -> {
                // Already claimed today
                DailyRewardStatus(
                    currentDayIndex = storedStreakIndex.coerceIn(0, 6),
                    canClaimToday = false,
                    streakBrokenReset = false,
                    tiers = rewardTiers
                )
            }
            delta == 1L -> {
                // Consecutive day! Advance cleanly 0..6 -> wraps to 0 after Day 7
                val nextIndex = (storedStreakIndex + 1) % rewardTiers.size
                DailyRewardStatus(
                    currentDayIndex = nextIndex,
                    canClaimToday = true,
                    streakBrokenReset = false,
                    tiers = rewardTiers
                )
            }
            else -> {
                // Missed at least one full day -> reset streak to Day 1
                DailyRewardStatus(
                    currentDayIndex = 0,
                    canClaimToday = true,
                    streakBrokenReset = storedStreakIndex > 0,
                    tiers = rewardTiers
                )
            }
        }
    }

    fun claimToday(
        lastClaimEpochDay: Long,
        storedStreakIndex: Int,
        todayEpochDay: Long = localEpochDay()
    ): DailyClaimResult? {
        val status = evaluateStatus(lastClaimEpochDay, storedStreakIndex, todayEpochDay)
        if (!status.canClaimToday) return null
        val tier = rewardTiers[status.currentDayIndex]
        return DailyClaimResult(
            claimedTier = tier,
            newLastClaimDay = todayEpochDay,
            newStreakIndex = status.currentDayIndex
        )
    }
}
