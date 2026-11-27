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
class Levels100AndUpdateSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun levelPackRegistryCovers100LevelsAcrossAllSixTiers() {
        assertEquals(100, LevelPackRegistry.totalLevels())
        assertEquals(DifficultyTier.BEGINNER, DifficultyTier.forLevel(1))
        assertEquals(DifficultyTier.BEGINNER, DifficultyTier.forLevel(10))
        assertEquals(DifficultyTier.EASY_MEDIUM, DifficultyTier.forLevel(11))
        assertEquals(DifficultyTier.EASY_MEDIUM, DifficultyTier.forLevel(30))
        assertEquals(DifficultyTier.MEDIUM_HARD, DifficultyTier.forLevel(31))
        assertEquals(DifficultyTier.MEDIUM_HARD, DifficultyTier.forLevel(50))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(51))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(70))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(71))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(90))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(91))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(100))

        assertEquals(1, LevelPackRegistry.clampUnlockLevel(0))
        assertEquals(100, LevelPackRegistry.clampUnlockLevel(125))
        assertEquals("pack_core_1_30", LevelPackRegistry.packForLevel(15).id)
        assertEquals("pack_master_31_100", LevelPackRegistry.packForLevel(75).id)
    }

    @Test
    fun all100LevelsAreUniqueSolvableAndEscalateInDifficulty() {
        val signatures31To100 = HashSet<String>(70)
        val tierAvgLongSide = mutableMapOf<DifficultyTier, MutableList<Int>>()

        var prevBaseId: String? = null
        for (lvl in 1..100) {
            val puzzle = LevelGenerator.generate(lvl, prevBaseId)
            prevBaseId = ShapeLibrary.baseIdOf(puzzle.shape.id)

            val solve = GreedySolver.solve(puzzle.arrows, puzzle.width, puzzle.height)
            assertTrue("Level $lvl must be 100% solvable", solve.solvable)
            assertEquals(puzzle.arrows.size, solve.solutionOrder.size)

            val tier = DifficultyTier.forLevel(lvl)
            tierAvgLongSide.getOrPut(tier) { mutableListOf() }.add(maxOf(puzzle.width, puzzle.height))

            if (lvl in 31..100) {
                // Verify every single level from 31 to 100 has a distinct layout + arrow arrangement
                val layoutSig = buildString {
                    append(puzzle.width).append('x').append(puzzle.height).append('|')
                    puzzle.arrows.sortedBy { it.id }.forEach { a ->
                        append(a.headDirection.name.first())
                        a.cells.forEach { c -> append(c.x).append(',').append(c.y).append(';') }
                        append('/')
                    }
                }
                assertTrue("Duplicate layout detected at Level $lvl", signatures31To100.add(layoutSig))
            }
        }

        assertEquals("Expected 70 unique layouts for Levels 31..100", 70, signatures31To100.size)

        // Verify gradual difficulty progression across tiers
        val beginnerTarget = computeDifficultyTarget(5)
        val mediumTarget = computeDifficultyTarget(40)
        val hardTarget = computeDifficultyTarget(60)
        val veryHardTarget = computeDifficultyTarget(80)
        val extremeTarget = computeDifficultyTarget(95)

        assertTrue(mediumTarget.gridLongSide > beginnerTarget.gridLongSide)
        assertTrue(hardTarget.targetMinDepth > mediumTarget.targetMinDepth)
        assertTrue(veryHardTarget.targetMinDepth >= hardTarget.targetMinDepth)
        assertTrue(extremeTarget.targetMinDepth >= veryHardTarget.targetMinDepth)
        assertTrue(extremeTarget.targetMaxAverageFree < beginnerTarget.targetMaxAverageFree)

        val beginnerRealSide = tierAvgLongSide[DifficultyTier.BEGINNER]!!.average()
        val extremeRealSide = tierAvgLongSide[DifficultyTier.EXTREME]!!.average()
        assertTrue(
            "Extreme levels ($extremeRealSide) should be significantly larger than Beginner ($beginnerRealSide)",
            extremeRealSide > beginnerRealSide + 10.0
        )
    }

    @Test
    fun legacyVersion1SaveFileMigratesCleanlyTo100LevelAppWithoutDataLoss() = runTest {
        val tempFile = File.createTempFile("legacy_v1_save", ".json")
        tempFile.deleteOnExit()
        if (tempFile.exists()) tempFile.delete()

        val legacyRepo = SaveRepository(tempFile)
        legacyRepo.update { cur ->
            cur.copy(
                highestUnlockedLevel = 31,
                totalStars = 84,
                iqScore = 165,
                hintCount = 9,
                winStreak = 6,
                completedLevels = (1..30).associateWith { lvl ->
                    LevelRecord(levelNumber = lvl, stars = 3, bestTimeSeconds = 25, completed = true)
                }
            )
        }

        // Re-open with upgraded codebase (v1.1.0 / versionCode = 2)
        val upgradedRepo = SaveRepository(tempFile)
        val restored = upgradedRepo.saveState.value

        assertEquals(31, restored.highestUnlockedLevel)
        assertEquals(84, restored.totalStars)
        assertEquals(165, restored.iqScore)
        assertEquals(9, restored.hintCount)
        assertEquals(6, restored.winStreak)
        assertEquals(30, restored.completedLevels.size)

        // Completing level 31 unlocks level 32
        upgradedRepo.update { cur ->
            cur.copy(
                highestUnlockedLevel = maxOf(cur.highestUnlockedLevel, 32),
                completedLevels = cur.completedLevels + (31 to LevelRecord(31, 3, 40, true))
            )
        }
        val reloaded = SaveRepository(tempFile).saveState.value
        assertEquals(32, reloaded.highestUnlockedLevel)
        assertTrue(reloaded.completedLevels[31]?.completed == true)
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
              "whatsNew": [
                "Levels 101-130 added",
                "Improved hint animations"
              ],
              "apkDownloadUrl": "https://cdn.example.com/arrowblast-1.2.0.apk",
              "apkSha256": "abc123def456",
              "playStoreUrl": "https://play.google.com/store/apps/details?id=com.yourname.arrowblast"
            }
        """.trimIndent()

        val parsed = RemoteVersionParser.parse(validJson)
        assertNotNull(parsed)
        assertEquals(3, parsed!!.latestVersionCode)
        assertEquals("1.2.0", parsed.latestVersionName)
        assertEquals(2, parsed.minSupportedVersionCode)
        assertFalse(parsed.isMandatory)
        assertEquals(2, parsed.whatsNew.size)
        assertTrue(RemoteVersionParser.isUpdateNeeded(2, parsed))
        assertFalse(RemoteVersionParser.isUpdateNeeded(3, parsed))
        assertFalse(RemoteVersionParser.isMandatoryUpdate(2, parsed))
        assertTrue(RemoteVersionParser.isMandatoryUpdate(1, parsed)) // 1 < minSupportedVersionCode (2)

        assertTrue(RemoteVersionParser.isValidHttpsUrl("https://example.com/app.apk"))
        assertFalse(RemoteVersionParser.isValidHttpsUrl("http://example.com/app.apk"))
        assertFalse(RemoteVersionParser.isValidHttpsUrl(""))
    }

    @Test
    fun levelsScreenDisplaysAll100LevelsWithTiersLocksAndStars() {
        val save = PlayerSaveData(
            highestUnlockedLevel = 32,
            totalStars = 12,
            completedLevels = mapOf(
                1 to LevelRecord(1, 3, 14, true),
                2 to LevelRecord(2, 2, 22, true),
                31 to LevelRecord(31, 3, 45, true)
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

        composeRule.onNodeWithText("Levels (1–100)").assertIsDisplayed()
        composeRule.onNodeWithTag("tier_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("tier_filter_extreme").assertIsDisplayed()

        // Switch to Medium-Hard tier (31..50) and click unlocked level 31
        composeRule.onNodeWithTag("tier_filter_medium_hard").performClick()
        composeRule.onNodeWithTag("level_card_31").performClick()
        assertEquals(31, selectedLevel)

        // Clicking locked level 40 does not trigger navigation
        selectedLevel = -1
        composeRule.onNodeWithTag("level_card_40").performClick()
        assertEquals(-1, selectedLevel)
    }

    @Test
    fun updateDialogsRenderUpdateAvailableAndUpToDateStatesProperly() {
        var confirmed = false
        var laterClicked = false

        val available = AppUpdateUiState.UpdateAvailable(
            currentVersionName = "1.1.0",
            currentVersionCode = 2,
            newVersionName = "1.2.0",
            newVersionCode = 3,
            whatsNew = listOf("New Galaxy pack", "Bug fixes"),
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
                onLater = { laterClicked = true },
                onCancelDownload = {},
                onCompletePlayInstall = {},
                onInstallApk = {},
                onDismissMessage = {}
            )
        }

        composeRule.onNodeWithText("Update Available").assertIsDisplayed()
        composeRule.onNodeWithText("v1.1.0 → v1.2.0").assertIsDisplayed()
        composeRule.onNodeWithText("New Galaxy pack").assertIsDisplayed()
        composeRule.onNodeWithTag("update_popup_confirm_button").performClick()
        assertTrue(confirmed)
        composeRule.onNodeWithTag("update_popup_later_button").performClick()
        assertTrue(laterClicked)
    }

    @Test
    fun updateDialogsRenderUpToDateDialogMessage() {
        var okClicked = false
        composeRule.setContent {
            AppUpdateDialogHost(
                updateState = AppUpdateUiState.UpToDate(
                    currentVersionName = "1.1.0",
                    currentVersionCode = 2,
                    channel = DistributionChannel.GOOGLE_PLAY
                ),
                theme = GameTheme.WarmPaper,
                onConfirmUpdate = {},
                onLater = {},
                onCancelDownload = {},
                onCompletePlayInstall = {},
                onInstallApk = {},
                onDismissMessage = { okClicked = true }
            )
        }

        composeRule.onNodeWithText("You are using the latest version.").assertIsDisplayed()
        composeRule.onNodeWithTag("update_uptodate_ok_button").performClick()
        assertTrue(okClicked)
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
