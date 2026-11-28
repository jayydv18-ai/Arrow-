package com.yourname.arrowblast

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.ui.update.AppUpdateDialogHost
import com.yourname.arrowblast.update.AppUpdateUiState
import com.yourname.arrowblast.update.DistributionChannel
import com.yourname.arrowblast.update.RemoteVersionInfo
import com.yourname.arrowblast.update.RemoteVersionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GitHubReleaseUpdateSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleGitHubReleaseJson = """
        {
          "tag_name": "release-v1.5.0-build-12-1",
          "name": "Arrow Blast v1.5.0 (Build #12)",
          "body": "### Arrow Blast v1.5.0 Release\n- **In-Place Seamless Update**: Signed with consistent, permanent repository keystore. Installs directly over existing installations without requiring uninstall or resetting data.\n- **100% Data Preservation**: Dual-layer persistent storage (Android SharedPreferences + Atomic JSON) protects all 250 unlocked levels, completed level records, stars, coins, hints, themes, and settings.\n- **Safe Migrations**: Schema v2 backward compatibility ensures older save files seamlessly migrate without data loss.\n- **Package ID**: com.yourname.arrowblast\n- **Version**: 1.5.0 (versionCode 6)\n- **SHA-256 (Release)**: e524381340edbebfe2fb70c506c4b965e856343656e36416be6ec32ab3438ec3",
          "assets": [
            {
              "name": "arrow--debug-v1.5.0-build-12.apk",
              "browser_download_url": "https://github.com/jayydv18-ai/Arrow-/releases/download/release-v1.5.0-build-12-1/arrow--debug-v1.5.0-build-12.apk",
              "size": 22472092,
              "digest": "sha256:51b282ff068e0ccfc350416d0d095cbf6cb89d25aca26d994232ce215f75eccf"
            },
            {
              "name": "arrow--release-v1.5.0-build-12.apk",
              "browser_download_url": "https://github.com/jayydv18-ai/Arrow-/releases/download/release-v1.5.0-build-12-1/arrow--release-v1.5.0-build-12.apk",
              "size": 4890095,
              "digest": "sha256:e524381340edbebfe2fb70c506c4b965e856343656e36416be6ec32ab3438ec3"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parseGitHubReleaseExtractsVersionAndPrioritizesReleaseApkAsset() {
        val parsed = RemoteVersionParser.parseGitHubRelease(
            json = sampleGitHubReleaseJson,
            currentVersionCode = 6,
            currentVersionName = "1.5.0"
        )

        assertNotNull(parsed)
        val info = parsed!!
        assertEquals("Version code should be parsed from release body", 6, info.latestVersionCode)
        assertEquals("Version name should be 1.5.0", "1.5.0", info.latestVersionName)
        assertEquals(4890095L, info.apkSizeBytes)
        assertTrue(info.apkDownloadUrl.contains("arrow--release-v1.5.0-build-12.apk"))
        assertEquals("e524381340edbebfe2fb70c506c4b965e856343656e36416be6ec32ab3438ec3", info.apkSha256)

        // Metadata lines must be filtered out from what's new
        assertTrue(info.whatsNew.size >= 3)
        assertFalse(info.whatsNew.any { it.contains("Package ID", ignoreCase = true) })
        assertFalse(info.whatsNew.any { it.contains("versionCode", ignoreCase = true) })
        assertFalse(info.whatsNew.any { it.contains("SHA-256", ignoreCase = true) })
    }

    @Test
    fun isUpdateNeededDetectsNewVersionCodeAndSemanticIncrements() {
        val infoV150Code6 = RemoteVersionInfo(
            latestVersionCode = 6,
            latestVersionName = "1.5.0"
        )
        val infoV151Code7 = RemoteVersionInfo(
            latestVersionCode = 7,
            latestVersionName = "1.5.1"
        )
        val infoV160Code6 = RemoteVersionInfo(
            latestVersionCode = 6,
            latestVersionName = "1.6.0"
        )

        // Same version -> no update needed
        assertFalse(RemoteVersionParser.isUpdateNeeded(6, infoV150Code6, "1.5.0"))

        // Older version installed (versionCode 5, 1.4.0) -> update needed
        assertTrue(RemoteVersionParser.isUpdateNeeded(5, infoV150Code6, "1.4.0"))

        // Higher versionCode available -> update needed
        assertTrue(RemoteVersionParser.isUpdateNeeded(6, infoV151Code7, "1.5.0"))

        // Higher semantic version available -> update needed
        assertTrue(RemoteVersionParser.isUpdateNeeded(6, infoV160Code6, "1.5.0"))

        // Newer local version running -> no update needed
        assertFalse(RemoteVersionParser.isUpdateNeeded(8, infoV151Code7, "1.5.2"))
    }

    @Test
    fun dialogRendersUpdateAvailableWithUpdateNowButtonAndPreservationNotice() {
        var confirmed = false
        var laterClicked = false

        val state = AppUpdateUiState.UpdateAvailable(
            currentVersionName = "1.4.0",
            currentVersionCode = 5,
            newVersionName = "1.5.0",
            newVersionCode = 6,
            whatsNew = listOf(
                "In-Place Seamless Update: Signed with persistent keystore",
                "100% Data Preservation: All 250 unlocked levels and stars safe"
            ),
            isMandatory = false,
            usePlayStoreFlow = false,
            playUpdateType = 0,
            apkDownloadUrl = "https://github.com/jayydv18-ai/Arrow-/releases/download/v1.5.0/app-release.apk",
            apkSha256 = "abc123def456",
            playStoreUrl = "",
            apkSizeBytes = 4890095L
        )

        composeRule.setContent {
            AppUpdateDialogHost(
                updateState = state,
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
        composeRule.onNodeWithText("v1.4.0 → v1.5.0").assertIsDisplayed()
        composeRule.onNodeWithText("• In-Place Seamless Update: Signed with persistent keystore").assertIsDisplayed()
        composeRule.onNodeWithText("Download size: 4.7 MB").assertIsDisplayed()
        composeRule.onNodeWithText("Your unlocked levels, stars, high score, coins, and settings will remain safely preserved.").assertIsDisplayed()

        composeRule.onNodeWithTag("update_popup_confirm_button").assertIsDisplayed()
        composeRule.onNodeWithText("Update Now").assertIsDisplayed().performClick()
        assertTrue("Confirm button must trigger update callback", confirmed)

        composeRule.onNodeWithTag("update_popup_later_button").assertIsDisplayed().performClick()
        assertTrue("Later button must trigger later callback", laterClicked)
    }

    @Test
    fun dialogRendersDownloadingWithLiveCountersAndCancelButton() {
        var cancelClicked = false

        val downloadingState = AppUpdateUiState.Downloading(
            progressPercent = 45,
            bytesDownloaded = 2202009L,
            totalBytes = 4890095L,
            statusText = "Downloading update (45%)..."
        )

        composeRule.setContent {
            AppUpdateDialogHost(
                updateState = downloadingState,
                theme = GameTheme.WarmPaper,
                onConfirmUpdate = {},
                onLater = {},
                onCancelDownload = { cancelClicked = true },
                onCompletePlayInstall = {},
                onInstallApk = {},
                onDismissMessage = {}
            )
        }

        composeRule.onNodeWithText("Updating Arrow Blast").assertIsDisplayed()
        composeRule.onNodeWithText("Downloading update (45%)...").assertIsDisplayed()
        composeRule.onNodeWithText("2.1 / 4.7 MB").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        assertTrue(cancelClicked)
    }

    @Test
    fun dialogRendersReadyToInstallWithInstallNowButton() {
        var installedPath: String? = null

        val readyState = AppUpdateUiState.ReadyToInstall(
            isPlayFlexible = false,
            downloadedApkPath = "/data/user/0/com.yourname.arrowblast/cache/updates/arrowblast-v6.apk"
        )

        composeRule.setContent {
            AppUpdateDialogHost(
                updateState = readyState,
                theme = GameTheme.WarmPaper,
                onConfirmUpdate = {},
                onLater = {},
                onCancelDownload = {},
                onCompletePlayInstall = {},
                onInstallApk = { installedPath = it },
                onDismissMessage = {}
            )
        }

        composeRule.onNodeWithText("Update Ready").assertIsDisplayed()
        composeRule.onNodeWithText("The update package has finished downloading. Tap Install to update over your existing app without uninstalling.").assertIsDisplayed()
        composeRule.onNodeWithTag("update_install_now_button").assertIsDisplayed().performClick()
        assertEquals("/data/user/0/com.yourname.arrowblast/cache/updates/arrowblast-v6.apk", installedPath)
    }

    @Test
    fun dialogRendersPermissionRequiredWhenInstallBlocked() {
        var grantClicked = false
        val pendingUpdate = AppUpdateUiState.UpdateAvailable(
            currentVersionName = "1.4.0",
            currentVersionCode = 5,
            newVersionName = "1.5.0",
            newVersionCode = 6,
            whatsNew = emptyList(),
            isMandatory = false,
            usePlayStoreFlow = false,
            playUpdateType = 0,
            apkDownloadUrl = "https://example.com/app.apk",
            apkSha256 = "",
            playStoreUrl = ""
        )
        val permState = AppUpdateUiState.PermissionRequired(pendingUpdate = pendingUpdate)

        composeRule.setContent {
            AppUpdateDialogHost(
                updateState = permState,
                theme = GameTheme.WarmPaper,
                onConfirmUpdate = { grantClicked = true },
                onLater = {},
                onCancelDownload = {},
                onCompletePlayInstall = {},
                onInstallApk = {},
                onDismissMessage = {}
            )
        }

        composeRule.onNodeWithText("Permission Required").assertIsDisplayed()
        composeRule.onNodeWithTag("update_permission_grant_button").performClick()
        assertTrue(grantClicked)
    }

    @Test
    fun dialogRendersErrorWithRetryAction() {
        var retryTriggered = false
        val errorState = AppUpdateUiState.Error(
            message = "Network connection failed while downloading APK.",
            retryAction = { retryTriggered = true }
        )

        composeRule.setContent {
            AppUpdateDialogHost(
                updateState = errorState,
                theme = GameTheme.WarmPaper,
                onConfirmUpdate = {},
                onLater = {},
                onCancelDownload = {},
                onCompletePlayInstall = {},
                onInstallApk = {},
                onDismissMessage = {}
            )
        }

        composeRule.onNodeWithText("Update Notice").assertIsDisplayed()
        composeRule.onNodeWithText("Network connection failed while downloading APK.").assertIsDisplayed()
        composeRule.onNodeWithTag("update_error_retry_button").performClick()
        assertTrue(retryTriggered)
    }
}
