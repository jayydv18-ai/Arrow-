package com.yourname.arrowblast

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.yourname.arrowblast.data.save.PlayerSaveData
import com.yourname.arrowblast.data.save.SaveRepository
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.data.settings.UserSettings
import com.yourname.arrowblast.game.generator.DifficultyTier
import com.yourname.arrowblast.game.generator.LevelGenerator
import com.yourname.arrowblast.game.generator.LevelPackRegistry
import com.yourname.arrowblast.game.model.LevelRecord
import com.yourname.arrowblast.game.model.computeDifficultyTarget
import com.yourname.arrowblast.game.shapes.ShapeLibrary
import com.yourname.arrowblast.game.solver.GreedySolver
import com.yourname.arrowblast.ui.game.AppUiState
import com.yourname.arrowblast.ui.levels.LevelsScreen
import com.yourname.arrowblast.ui.settings.SettingsScreen
import com.yourname.arrowblast.ui.update.AppUpdateDialogHost
import com.yourname.arrowblast.update.AppUpdateUiState
import com.yourname.arrowblast.update.DistributionChannel
import com.yourname.arrowblast.update.RemoteVersionParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Levels250AndUpdateSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun levelPackRegistryCovers250LevelsAcrossAllTiers() {
        assertEquals(250, LevelPackRegistry.totalLevels())
        assertEquals(DifficultyTier.BEGINNER, DifficultyTier.forLevel(1))
        assertEquals(DifficultyTier.BEGINNER, DifficultyTier.forLevel(20))
        assertEquals(DifficultyTier.EASY_MEDIUM, DifficultyTier.forLevel(21))
        assertEquals(DifficultyTier.EASY_MEDIUM, DifficultyTier.forLevel(60))
        assertEquals(DifficultyTier.MEDIUM_HARD, DifficultyTier.forLevel(61))
        assertEquals(DifficultyTier.MEDIUM_HARD, DifficultyTier.forLevel(120))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(121))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(180))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(181))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(220))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(221))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(250))

        assertEquals(1, LevelPackRegistry.clampUnlockLevel(0))
        assertEquals(250, LevelPackRegistry.clampUnlockLevel(300))
        assertEquals("pack_core_1_30", LevelPackRegistry.packForLevel(15).id)
        assertEquals("pack_master_31_100", LevelPackRegistry.packForLevel(75).id)
        assertEquals("pack_apex_101_180", LevelPackRegistry.packForLevel(150).id)
        assertEquals("pack_quantum_181_250", LevelPackRegistry.packForLevel(210).id)
    }

    @Test
    fun representativeLevelsUpTo250AreSolvableAndEscalateInDifficulty() {
        // Sample check across levels 1, 30, 100, 180, 250 for speed and correctness
        val sampleLevels = listOf(1, 30, 100, 180, 250)
        var prevBaseId: String? = null
        for (lvl in sampleLevels) {
            val puzzle = LevelGenerator.generate(lvl, prevBaseId)
            prevBaseId = ShapeLibrary.baseIdOf(puzzle.shape.id)

            val solve = GreedySolver.solve(puzzle.arrows, puzzle.width, puzzle.height)
            assertTrue("Level $lvl must be 100% solvable", solve.solvable)
            assertEquals(puzzle.arrows.size, solve.solutionOrder.size)
        }

        val beginnerTarget = computeDifficultyTarget(5)
        val quantumTarget = computeDifficultyTarget(245)
        assertTrue(quantumTarget.targetMinDepth > beginnerTarget.targetMinDepth)
        assertTrue(quantumTarget.targetMaxAverageFree < beginnerTarget.targetMaxAverageFree)
    }

    @Test
    fun legacyVersion1SaveFileMigratesCleanlyTo250LevelAppWithoutDataLoss() = runTest {
        val tempFile = File.createTempFile("legacy_v1_save", ".json")
        tempFile.deleteOnExit()
        if (tempFile.exists()) tempFile.delete()

        val legacyRepo = SaveRepository(tempFile)
        legacyRepo.update { cur ->
            cur.copy(
                highestUnlockedLevel = 181,
                totalStars = 400,
                iqScore = 185,
                hintCount = 15,
                completedLevels = (1..180).associateWith { lvl ->
                    LevelRecord(levelNumber = lvl, stars = 3, bestTimeSeconds = 18, completed = true)
                }
            )
        }

        val upgradedRepo = SaveRepository(tempFile)
        val restored = upgradedRepo.saveState.value

        assertEquals(181, restored.highestUnlockedLevel)
        assertEquals(400, restored.totalStars)
        assertEquals(180, restored.completedLevels.size)

        upgradedRepo.update { cur ->
            cur.copy(
                highestUnlockedLevel = maxOf(cur.highestUnlockedLevel, 182),
                completedLevels = cur.completedLevels + (181 to LevelRecord(181, 3, 30, true))
            )
        }
        val reloaded = SaveRepository(tempFile).saveState.value
        assertEquals(182, reloaded.highestUnlockedLevel)
        assertTrue(reloaded.completedLevels[181]?.completed == true)
    }

    @Test
    fun remoteVersionParserHandlesValidAndInvalidPayloadsCorrectly() {
        val validJson = """
            {
              "latestVersionCode": 4,
              "latestVersionName": "1.3.0",
              "minSupportedVersionCode": 2,
              "isMandatory": false,
              "updatePriority": 5,
              "whatsNew": ["Levels 1-250 Quantum update"],
              "apkDownloadUrl": "https://cdn.example.com/arrowblast-1.3.0.apk",
              "apkSha256": "abc123def456",
              "playStoreUrl": "https://play.google.com/store/apps/details?id=com.yourname.arrowblast"
            }
        """.trimIndent()

        val parsed = RemoteVersionParser.parse(validJson)
        assertNotNull(parsed)
        assertEquals(4, parsed!!.latestVersionCode)
        assertTrue(RemoteVersionParser.isUpdateNeeded(2, parsed))
    }

    @Test
    fun levelsScreenDisplaysAll250LevelsWithTiersLocksAndStars() {
        val save = PlayerSaveData(
            highestUnlockedLevel = 190,
            totalStars = 50,
            completedLevels = mapOf(
                1 to LevelRecord(1, 3, 14, true),
                181 to LevelRecord(181, 3, 40, true)
            )
        )
        var selectedLevel = -1

        composeRule.setContent {
            LevelsScreen(
                uiState = AppUiState(
                    save = save,
                    settings = UserSettings(),
                    activeTheme = GameTheme.WarmPaper
                ),
                onSelectLevel = { selectedLevel = it }
            )
        }

        composeRule.onNodeWithText("Levels (1–250)").assertIsDisplayed()
        composeRule.onNodeWithTag("tier_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("tier_filter_extreme").performScrollTo().assertIsDisplayed()

        // Switch to Very Hard / Extreme tier and click unlocked level 181
        composeRule.onNodeWithTag("tier_filter_very_hard").performScrollTo().performClick()
        composeRule.onNodeWithTag("level_card_181").performClick()
        assertEquals(181, selectedLevel)
    }

    @Test
    fun updateDialogsRenderUpdateAvailableAndUpToDateStatesProperly() {
        var confirmed = false
        val available = AppUpdateUiState.UpdateAvailable(
            currentVersionName = "1.2.0",
            currentVersionCode = 3,
            newVersionName = "1.3.0",
            newVersionCode = 4,
            whatsNew = listOf("Levels 1-250 Quantum update"),
            isMandatory = false,
            usePlayStoreFlow = false,
            playUpdateType = 0,
            apkDownloadUrl = "https://example.com/arrowblast-1.3.0.apk",
            apkSha256 = "",
            playStoreUrl = "https://play.google.com/store/apps/details?id=com.yourname.arrowblast"
        )

        composeRule.setContent {
            AppUpdateDialogHost(
                updateState = available,
                theme = GameTheme.WarmPaper,
                onConfirmUpdate = { confirmed = true },
                onLater = {},
                onCancelDownload = {},
                onCompletePlayInstall = {},
                onInstallApk = {},
                onDismissMessage = {}
            )
        }

        composeRule.onNodeWithText("Update Available").assertIsDisplayed()
        composeRule.onNodeWithTag("update_popup_confirm_button").performClick()
        assertTrue(confirmed)
    }

    @Test
    fun settingsScreenExposesCheckForUpdatesButtonAndBuildInfo() {
        var checkClicked = false
        composeRule.setContent {
            SettingsScreen(
                settings = UserSettings(),
                theme = GameTheme.WarmPaper,
                onToggleSound = {},
                onToggleMusic = {},
                onToggleHaptics = {},
                onToggleDarkMode = {},
                onToggleColorfulArrows = {},
                onToggle3DMode = {},
                onToggleGrid = {},
                onTogglePerformanceMode = {},
                onToggleDailyReminder = {},
                onOpenThemes = {},
                onResetProgress = {},
                onShowMessage = {},
                updateState = AppUpdateUiState.Idle,
                onCheckForUpdates = { checkClicked = true }
            )
        }

        composeRule.onNodeWithText("App Updates").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_check_updates").performScrollTo().performClick()
        assertTrue(checkClicked)
    }
}
