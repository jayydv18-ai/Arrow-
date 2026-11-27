package com.yourname.arrowblast

import com.yourname.arrowblast.data.save.ActiveBoardSnapshot
import com.yourname.arrowblast.data.save.SaveRepository
import com.yourname.arrowblast.game.model.LevelRecord
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SaveRestoreTest {

    @Test
    fun saveAndRestoreMidLevelSnapshotSurvivesDiskReload() = runTest {
        val tempFile = File.createTempFile("arrow_blast_save_test", ".json")
        tempFile.deleteOnExit()
        if (tempFile.exists()) tempFile.delete()

        val repo1 = SaveRepository(tempFile)
        repo1.update { cur ->
            cur.copy(
                highestUnlockedLevel = 8,
                totalStars = 20,
                iqScore = 132,
                hintCount = 5,
                winStreak = 4,
                completedLevels = mapOf(
                    1 to LevelRecord(1, 3, 18, true),
                    2 to LevelRecord(2, 2, 31, true)
                ),
                activeBoard = ActiveBoardSnapshot(
                    levelNumber = 8,
                    generatorVersion = 1,
                    removedArrowIds = listOf(1, 3, 5, 9),
                    livesRemaining = 2,
                    mistakesCount = 1,
                    revivesUsed = 0,
                    elapsedSeconds = 42
                )
            )
        }

        // Reload fresh repository from the same file on disk
        val repo2 = SaveRepository(tempFile)
        val restored = repo2.saveState.value

        assertEquals(8, restored.highestUnlockedLevel)
        assertEquals(20, restored.totalStars)
        assertEquals(132, restored.iqScore)
        assertEquals(5, restored.hintCount)
        assertEquals(4, restored.winStreak)
        assertEquals(2, restored.completedLevels.size)
        assertEquals(3, restored.completedLevels[1]?.stars)

        val ab = restored.activeBoard
        assertNotNull(ab)
        assertEquals(8, ab!!.levelNumber)
        assertEquals(listOf(1, 3, 5, 9), ab.removedArrowIds)
        assertEquals(2, ab.livesRemaining)
        assertEquals(1, ab.mistakesCount)
        assertEquals(42, ab.elapsedSeconds)
    }
}
