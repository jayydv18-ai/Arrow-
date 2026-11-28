package com.yourname.arrowblast

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.yourname.arrowblast.data.save.ActiveBoardSnapshot
import com.yourname.arrowblast.data.save.CURRENT_SCHEMA_VERSION
import com.yourname.arrowblast.data.save.PlayerSaveData
import com.yourname.arrowblast.data.save.SaveCodec
import com.yourname.arrowblast.data.save.SaveRepository
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.data.settings.SettingsRepository
import com.yourname.arrowblast.game.model.LevelRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpgradeAndDataMigrationTest {

    @Test
    fun upgradeFromPreviousVersion1SaveMigratesSeamlesslyWithCoinsAndProgressPreserved() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val saveFile = File(context.filesDir, "arrow_blast_save.json")
        val backupFile = File(context.filesDir, "arrow_blast_save.json.bak")
        saveFile.delete()
        backupFile.delete()

        // Simulate an installed v1 app with substantial player progress:
        // Level 145 reached, 380 stars, IQ 160, 8 hints, streak 5, 144 completed levels
        val legacyV1Json = """
            {
              "highestUnlockedLevel": 145,
              "totalStars": 380,
              "iqScore": 160,
              "hintCount": 8,
              "winStreak": 5,
              "lastCelebrationStyle": 2,
              "lastDailyClaimDay": 19500,
              "dailyStreakIndex": 4,
              "lastWeeklyPrizeWeek": 2800,
              "lastEnteredWeekId": 2801,
              "qualifiedTop10LastWeek": true,
              "completedLevels": [
                {"l": 1, "s": 3, "t": 12, "c": true},
                {"l": 50, "s": 3, "t": 45, "c": true},
                {"l": 100, "s": 3, "t": 72, "c": true},
                {"l": 144, "s": 2, "t": 95, "c": true}
              ],
              "activeBoard": null
            }
        """.trimIndent()
        saveFile.writeText(legacyV1Json, Charsets.UTF_8)

        // Launch app on updated version (SaveRepository initializes with context)
        val upgradedRepo = SaveRepository(context)
        val state = upgradedRepo.saveState.value

        // Verify all existing user progress is 100% preserved
        assertEquals(CURRENT_SCHEMA_VERSION, state.schemaVersion)
        assertEquals(145, state.highestUnlockedLevel)
        assertEquals(380, state.totalStars)
        assertEquals(160, state.iqScore)
        assertEquals(8, state.hintCount)
        assertEquals(5, state.winStreak)
        assertEquals(4, state.completedLevels.size)
        assertEquals(3, state.completedLevels[50]?.stars)
        assertEquals(45, state.completedLevels[50]?.bestTimeSeconds)
        assertEquals(2, state.completedLevels[144]?.stars)

        // Verify backward compatibility bonus coins were awarded based on stars
        assertTrue("Coins should be credited on v1->v2 upgrade", state.coins >= 380 * 15)

        // Verify backup files and SharedPreferences were synced automatically
        assertTrue(backupFile.exists())
        val prefs = context.getSharedPreferences("arrow_blast_storage", Context.MODE_PRIVATE)
        assertEquals(145, prefs.getInt("highest_unlocked_level", -1))
        assertEquals(380, prefs.getInt("total_stars", -1))
        assertEquals(state.coins, prefs.getInt("coins", -1))
    }

    @Test
    fun corruptedOrDeletedJsonFileRecoversEntirelyFromSharedPreferencesStorage() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val saveFile = File(context.filesDir, "arrow_blast_save.json")
        val backupFile = File(context.filesDir, "arrow_blast_save.json.bak")
        saveFile.delete()
        backupFile.delete()

        // Establish progress via SaveRepository with dual storage active
        val repo1 = SaveRepository(context)
        repo1.update { cur ->
            cur.copy(
                highestUnlockedLevel = 95,
                totalStars = 260,
                coins = 1250,
                iqScore = 148,
                hintCount = 12,
                completedLevels = mapOf(
                    1 to LevelRecord(1, 3, 14, true),
                    94 to LevelRecord(94, 3, 58, true)
                )
            )
        }

        // Simulate catastrophic file corruption during an OS crash / interrupted APK update
        saveFile.writeText("{ corrupted broken json content !@#$%", Charsets.UTF_8)
        backupFile.delete()

        // New app session launches
        val repo2 = SaveRepository(context)
        val recovered = repo2.saveState.value

        // Verify 100% of player progress was recovered from SharedPreferences
        assertEquals(95, recovered.highestUnlockedLevel)
        assertEquals(260, recovered.totalStars)
        assertEquals(1250, recovered.coins)
        assertEquals(148, recovered.iqScore)
        assertEquals(12, recovered.hintCount)
        assertEquals(2, recovered.completedLevels.size)
        assertEquals(3, recovered.completedLevels[94]?.stars)

        // Verify the corrupted JSON file on disk was repaired with valid data
        val repairedText = saveFile.readText(Charsets.UTF_8)
        val decodedFromRepaired = SaveCodec.decode(repairedText)
        assertEquals(95, decodedFromRepaired.highestUnlockedLevel)
    }

    @Test
    fun nonDestructiveMergeGuaranteesNoProgressRegressionOnUpdate() = runTest {
        // Player state A: has higher level (level 60) but fewer stars (120)
        val dataA = PlayerSaveData(
            schemaVersion = 2,
            highestUnlockedLevel = 60,
            totalStars = 120,
            coins = 500,
            completedLevels = (1..50).associateWith { LevelRecord(it, 2, 30, true) }
        )

        // Player state B (e.g. from SharedPreferences backup): level 55 but 3-star completions (150 stars)
        val dataB = PlayerSaveData(
            schemaVersion = 2,
            highestUnlockedLevel = 55,
            totalStars = 150,
            coins = 800,
            completedLevels = (1..55).associateWith { LevelRecord(it, 3, 22, true) }
        )

        val merged = SaveRepository.mergeSaveData(dataA, dataB)

        // Highest level must be preserved at 60
        assertEquals(60, merged.highestUnlockedLevel)
        // Stars must take the maximum available
        assertTrue("Total stars should be at least 150", merged.totalStars >= 150)
        // Coins must take maximum
        assertEquals(800, merged.coins)
        // Completed levels union: all 55 levels completed, with 3 stars preferred
        assertEquals(55, merged.completedLevels.size)
        assertEquals(3, merged.completedLevels[1]?.stars)
        assertEquals(22, merged.completedLevels[1]?.bestTimeSeconds)
    }

    @Test
    fun settingsRepositoryPersistsAndRecoversThemeAndSoundPreferences() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val settingsRepo = SettingsRepository(context)

        settingsRepo.selectTheme(GameTheme.EspressoGold.id)
        settingsRepo.setSoundOn(true)
        settingsRepo.setMusicOn(false)
        settingsRepo.setMode3D(true)

        val current = settingsRepo.settingsFlow.first()
        assertEquals(GameTheme.EspressoGold.id, current.selectedThemeId)
        assertFalse(current.musicOn)
        assertTrue(current.soundOn)
        assertTrue(current.mode3D)

        // Verify backup SharedPreferences holds identical values
        val backup = context.getSharedPreferences("arrow_blast_settings_backup", Context.MODE_PRIVATE)
        assertEquals(GameTheme.EspressoGold.id, backup.getString("theme_id", null))
        assertFalse(backup.getBoolean("music_on", true))
        assertTrue(backup.getBoolean("sound_on", false))
        assertTrue(backup.getBoolean("mode_3d", false))
    }
}
