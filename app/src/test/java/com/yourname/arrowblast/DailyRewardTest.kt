package com.yourname.arrowblast

import com.yourname.arrowblast.data.rewards.DailyRewardManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyRewardTest {

    @Test
    fun sevenDayStreakAdvancesResetsAndWrapsProperly() {
        // Day 1 fresh claim
        val day100 = 20_000L
        val res1 = DailyRewardManager.claimToday(-1L, 0, day100)
        assertNotNull(res1)
        assertEquals(1, res1!!.claimedTier.day)
        assertEquals(0, res1.newStreakIndex)

        // Same day cannot claim twice
        val sameDay = DailyRewardManager.claimToday(res1.newLastClaimDay, res1.newStreakIndex, day100)
        assertNull(sameDay)

        // Advance consecutive days 2..7
        var lastDay = res1.newLastClaimDay
        var idx = res1.newStreakIndex
        for (expectedDay in 2..7) {
            val res = DailyRewardManager.claimToday(lastDay, idx, lastDay + 1L)
            assertNotNull(res)
            assertEquals(expectedDay, res!!.claimedTier.day)
            lastDay = res.newLastClaimDay
            idx = res.newStreakIndex
        }
        assertEquals(6, idx)

        // Consecutive day after Day 7 wraps cleanly back to Day 1 without "missed streak" flag
        val wrapStatus = DailyRewardManager.evaluateStatus(lastDay, idx, lastDay + 1L)
        assertTrue(wrapStatus.canClaimToday)
        assertEquals(0, wrapStatus.currentDayIndex)
        assertFalse(wrapStatus.streakBrokenReset)

        // Skipping a full day resets streak back to Day 1 and sets streakBrokenReset = true
        val missedStatus = DailyRewardManager.evaluateStatus(lastDay, 3, lastDay + 2L)
        assertTrue(missedStatus.canClaimToday)
        assertEquals(0, missedStatus.currentDayIndex)
        assertTrue(missedStatus.streakBrokenReset)
    }
}
