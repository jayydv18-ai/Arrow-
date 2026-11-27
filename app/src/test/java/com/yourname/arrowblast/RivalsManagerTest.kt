package com.yourname.arrowblast

import com.yourname.arrowblast.data.rivals.RivalsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RivalsManagerTest {

    @Test
    fun challengerPoolIsRichAndRankingsAreSorted() {
        assertTrue("Expected ~300 nicknames", RivalsManager.challengerPool.size >= 280)
        assertEquals(
            RivalsManager.challengerPool.size,
            RivalsManager.challengerPool.toSet().size
        )

        val weekly = RivalsManager.buildWeeklyBoard(playerStars = 42, playerLevelsCleared = 15)
        assertEquals(1, weekly.entries.count { it.isPlayer })
        for (i in 0 until weekly.entries.size - 1) {
            assertTrue(weekly.entries[i].score >= weekly.entries[i + 1].score)
            assertEquals(i + 1, weekly.entries[i].rank)
        }

        val allTime = RivalsManager.buildAllTimeBoard(playerIq = 140, playerTotalStars = 60, playerLevelsCleared = 22)
        assertEquals(1, allTime.entries.count { it.isPlayer })
    }
}
