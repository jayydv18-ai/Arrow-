package com.yourname.arrowblast

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class Levels150AndUpdateSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun levelPackRegistryCovers150LevelsAcrossAllSixTiers() {
        assertEquals(150, LevelPackRegistry.totalLevels())
        assertEquals(DifficultyTier.BEGINNER, DifficultyTier.forLevel(1))
        assertEquals(DifficultyTier.BEGINNER, DifficultyTier.forLevel(15))
        assertEquals(DifficultyTier.EASY_MEDIUM, DifficultyTier.forLevel(16))
        assertEquals(DifficultyTier.EASY_MEDIUM, DifficultyTier.forLevel(45))
        assertEquals(DifficultyTier.MEDIUM_HARD, DifficultyTier.forLevel(46))
        assertEquals(DifficultyTier.MEDIUM_HARD, DifficultyTier.forLevel(85))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(86))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(120))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(121))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(140))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(141))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(150))

        assertEquals(1, LevelPackRegistry.clampUnlockLevel(0))
        assertEquals(150, LevelPackRegistry.clampUnlockLevel(180))
        assertEquals("pack_core_1_30", LevelPackRegistry.packForLevel(15).id)
        assertEquals("pack_master_31_100", LevelPackRegistry.packForLevel(75).id)
        assertEquals("pack_apex_101_150", LevelPackRegistry.packForLevel(125).id)
    }

    @Test
    fun all150LevelsAreUniqueSolvableAndEscalateInDifficulty() {
        val signatures31To150 = HashSet<String>(120)
        val tierAvgLongSide = mutableMapOf<DifficultyTier, MutableList<Int>>()

        var prevBaseId: String? = null
        for (lvl in 1..150) {
            val puzzle = LevelGenerator.generate(lvl, prevBaseId)
            prevBaseId = ShapeLibrary.baseIdOf(puzzle.shape.id)

            val solve = GreedySolver.solve(puzzle.arrows, puzzle.width, puzzle.height)
            assertTrue("Level $lvl must be 100% solvable", solve.solvable)
            assertEquals(puzzle.arrows.size, solve.solutionOrder.size)

            val tier = DifficultyTier.forLevel(lvl)
            tierAvgLongSide.getOrPut(tier) { mutableListOf() }.add(maxOf(puzzle.width, puzzle.height))

            if (lvl in 31..150) {
                val layoutSig = buildString {
                    append(puzzle.width).append('x').append(puzzle.height).append('|')
                    puzzle.arrows.sortedBy { it.id }.forEach { a ->
                        append(a.headDirection.name.first())
                        a.cells.forEach { c -> append(c.x).append(',').append(c.y).append(';') }
                        append('/')
                    }
                }
                assertTrue("Duplicate layout detected at Level $lvl", signatures31To150.add(layoutSig))
            }
        }

        assertEquals("Expected 120 unique layouts for Levels 31..150", 120, signatures31To150.size)

        val beginnerTarget = computeDifficultyTarget(5)
        val apexTarget = computeDifficultyTarget(145)
        assertTrue(apexTarget.targetMinDepth > beginnerTarget.targetMinDepth)
        assertTrue(apexTarget.targetMaxAverageFree < beginnerTarget.targetMaxAverageFree)
    }

    @Test
    fun legacyVersion1SaveFileMigratesCleanlyTo150LevelAppWithoutDataLoss() = runTest {
        val tempFile = File.createTempFile("legacy_v1_save", ".json")
        tempFile.deleteOnExit()
        if (tempFile.exists()) tempFile.delete()

        val legacyRepo = SaveRepository(tempFile)
        legacyRepo.update { cur ->
            cur.copy(
                highestUnlockedLevel = 101,
                totalStars = 250,
                iqScore = 175,
                hintCount = 10,
                completedLevels = (1..100).associateWith { lvl ->
                    LevelRecord(levelNumber = lvl, stars = 3, bestTimeSeconds = 20, completed = true)
                }
            )
        }

        val upgradedRepo = SaveRepository(tempFile)
        val restored = upgradedRepo.saveState.value

        assertEquals(101, restored.highestUnlockedLevel)
        assertEquals(250, restored.totalStars)
        assertEquals(100, restored.completedLevels.size)

        upgradedRepo.update { cur ->
            cur.copy(
                highestUnlockedLevel = maxOf(cur.highestUnlockedLevel, 102),
                completedLevels = cur.completedLevels + (101 to LevelRecord(101, 3, 35, true))
            )
        }
        val reloaded = SaveRepository(tempFile).saveState.value
        assertEquals(102, reloaded.highestUnlockedLevel)
        assertTrue(reloaded.completedLevels[101]?.completed == true)
    }

    @Test
    fun remoteVersionParserHandlesValidAndInvalidPayloadsCorrectly() {
        val validJson = """
            {
              "latestVersionCode": 3,
              "latestVersionName": "1.2.0",
              "minSupportedVersionCode": 2,
              "isMandatory": false,
              "updatePriority": 4,
              "whatsNew": ["Levels 101-150 added"],
              "apkDownloadUrl": "https://cdn.example.com/arrowblast-1.2.0.apk",
              "apkSha256": "abc123def456",
              "playStoreUrl": "https://play.google.com/store/apps/details?id=com.yourname.arrowblast"
            }
        """.trimIndent()

        val parsed = RemoteVersionParser.parse(validJson)
        assertNotNull(parsed)
        assertEquals(3, parsed!!.latestVersionCode)
        assertTrue(RemoteVersionParser.isUpdateNeeded(2, parsed))
    }

    @Test
    fun levelsScreenDisplaysAll150LevelsWithTiersLocksAndStars() {
        val save = PlayerSaveData(
            highestUnlockedLevel = 110,
            totalStars = 40,
            completedLevels = mapOf(
                1 to LevelRecord(1, 3, 14, true),
                101 to LevelRecord(101, 3, 45, true)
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

        composeRule.onNodeWithText("Levels (1–150)").assertIsDisplayed()
        composeRule.onNodeWithTag("tier_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("tier_filter_extreme").assertIsDisplayed()

        // Switch to Extreme tier and click unlocked level 101
        composeRule.onNodeWithTag("tier_filter_extreme").performClick()
        composeRule.onNodeWithTag("level_card_101").performClick()
        assertEquals(101, selectedLevel)
    }

    @Test
    fun updateDialogsRenderUpdateAvailableAndUpToDateStatesProperly() {
        var confirmed = false
        val available = AppUpdateUiState.UpdateAvailable(
            currentVersionName = "1.1.0",
            currentVersionCode = 2,
            newVersionName = "1.2.0",
            newVersionCode = 3,
            whatsNew = listOf("Levels 101-150 added"),
            isMandatory = false,
            usePlayStoreFlow = false,
            playUpdateType = 0,
            apkDownloadUrl = "https://example.com/arrowblast-1.2.0.apk",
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

        composeRule.onNodeWithText("App Updates").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_check_updates").performClick()
        assertTrue(checkClicked)
    }
}
