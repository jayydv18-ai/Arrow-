package com.yourname.arrowblast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yourname.arrowblast.ads.AdState
import com.yourname.arrowblast.game.generator.LevelPackRegistry
import com.yourname.arrowblast.ui.components.FakeTestAdDialog
import com.yourname.arrowblast.ui.components.UnityBannerAd
import com.yourname.arrowblast.ui.game.GameScreen
import com.yourname.arrowblast.ui.game.GameViewModel
import com.yourname.arrowblast.ui.home.HomeScreen
import com.yourname.arrowblast.ui.leaderboard.LeaderboardScreen
import com.yourname.arrowblast.ui.levels.DebugLevelGalleryDialog
import com.yourname.arrowblast.ui.levels.LevelsScreen
import com.yourname.arrowblast.ui.rewards.DailyRewardDialog
import com.yourname.arrowblast.ui.settings.SettingsScreen
import com.yourname.arrowblast.ui.splash.SplashScreen
import com.yourname.arrowblast.ui.themes.ThemesDialog
import com.yourname.arrowblast.ui.theme.ArrowBlastTheme
import com.yourname.arrowblast.ui.update.AppUpdateDialogHost
import com.yourname.arrowblast.util.findActivity
import kotlinx.coroutines.launch

private enum class MainTab {
    HOME, LEVELS, RIVALS, SETTINGS
}

private enum class AppRoute {
    SPLASH, MAIN, GAME
}

class MainActivity : ComponentActivity() {

    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        ArrowBlastApplication.installCrashGuard()
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ArrowBlastApp(viewModel = gameViewModel)
        }
    }
}

@Composable
fun ArrowBlastApp(viewModel: GameViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val updateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.updateController.handlePlayActivityResult(result.resultCode)
    }

    var route by remember { mutableStateOf(AppRoute.SPLASH) }
    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var returnFromSettingsToGame by remember { mutableStateOf(false) }

    var showDailyDialog by remember { mutableStateOf(false) }
    var showThemesDialog by remember { mutableStateOf(false) }
    var showDebugGallery by remember { mutableStateOf(false) }

    DisposableEffect(updateLauncher) {
        viewModel.updateController.attachUpdateLauncher(updateLauncher)
        onDispose { viewModel.updateController.attachUpdateLauncher(null) }
    }

    // Sync lifecycle for background music pause/resume & stalled Play update resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setForeground(true)
                Lifecycle.Event.ON_RESUME -> {
                    val curState = viewModel.updateController.updateState.value
                    if (curState is com.yourname.arrowblast.update.AppUpdateUiState.PermissionRequired) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && context.packageManager.canRequestPackageInstalls()) {
                            viewModel.updateController.startSelectedUpdate(curState.pendingUpdate)
                        }
                    } else {
                        viewModel.updateController.checkForUpdates(isManual = false)
                    }
                }
                Lifecycle.Event.ON_STOP -> viewModel.setForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Track whether the board timer should run
    LaunchedEffect(route) {
        viewModel.setGameScreenActive(route == AppRoute.GAME)
    }

    // Show toast/snackbar messages cleanly
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    ArrowBlastTheme(gameTheme = uiState.activeTheme) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = uiState.activeTheme.background,
            bottomBar = {
                if (route == AppRoute.MAIN) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        UnityBannerAd(
                            adsManager = viewModel.adsManager,
                            modifier = Modifier.fillMaxWidth()
                        )
                        BoxWithConstraints {
                            if (maxWidth < 600.dp) {
                                NavigationBar(
                                    containerColor = uiState.activeTheme.surface
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val (label, icon) = when (tab) {
                                            MainTab.HOME -> "Home" to Icons.Filled.Home
                                            MainTab.LEVELS -> "Levels" to Icons.Filled.GridView
                                            MainTab.RIVALS -> "Rivals" to Icons.Filled.Leaderboard
                                            MainTab.SETTINGS -> "Settings" to Icons.Filled.Settings
                                        }
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = {
                                                viewModel.audioEngine.playClick()
                                                returnFromSettingsToGame = false
                                                currentTab = tab
                                            },
                                            icon = { Icon(icon, contentDescription = label) },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            when (route) {
                AppRoute.SPLASH -> {
                    SplashScreen(
                        theme = uiState.activeTheme,
                        onFinished = { route = AppRoute.MAIN }
                    )
                }

                AppRoute.MAIN -> {
                    if (currentTab != MainTab.HOME) {
                        BackHandler {
                            if (currentTab == MainTab.SETTINGS && returnFromSettingsToGame) {
                                returnFromSettingsToGame = false
                                route = AppRoute.GAME
                            } else {
                                currentTab = MainTab.HOME
                            }
                        }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        val useRail = maxWidth >= 600.dp
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = uiState.activeTheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val (label, icon) = when (tab) {
                                            MainTab.HOME -> "Home" to Icons.Filled.Home
                                            MainTab.LEVELS -> "Levels" to Icons.Filled.GridView
                                            MainTab.RIVALS -> "Rivals" to Icons.Filled.Leaderboard
                                            MainTab.SETTINGS -> "Settings" to Icons.Filled.Settings
                                        }
                                        NavigationRailItem(
                                            selected = currentTab == tab,
                                            onClick = {
                                                viewModel.audioEngine.playClick()
                                                returnFromSettingsToGame = false
                                                currentTab = tab
                                            },
                                            icon = { Icon(icon, contentDescription = label) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (currentTab) {
                                    MainTab.HOME -> HomeScreen(
                                        uiState = uiState,
                                        onPlayClick = {
                                            viewModel.audioEngine.playClick()
                                            viewModel.playOrResumeLevel()
                                            route = AppRoute.GAME
                                        },
                                        onOpenLevels = {
                                            viewModel.audioEngine.playClick()
                                            currentTab = MainTab.LEVELS
                                        },
                                        onOpenDailyRewards = {
                                            viewModel.audioEngine.playClick()
                                            showDailyDialog = true
                                        },
                                        onOpenThemes = {
                                            viewModel.audioEngine.playClick()
                                            showThemesDialog = true
                                        },
                                        onOpenLeaderboard = {
                                            viewModel.audioEngine.playClick()
                                            currentTab = MainTab.RIVALS
                                        },
                                        onOpenSettings = {
                                            viewModel.audioEngine.playClick()
                                            returnFromSettingsToGame = false
                                            currentTab = MainTab.SETTINGS
                                        },
                                        onOpenDebugGallery = { showDebugGallery = true },
                                        onDismissMondayPrize = { viewModel.dismissMondayPrizeNotice() },
                                        updateState = updateState,
                                        onCheckForUpdates = { viewModel.checkForUpdatesManually() }
                                    )

                                    MainTab.LEVELS -> LevelsScreen(
                                        uiState = uiState,
                                        onSelectLevel = { levelNum ->
                                            viewModel.audioEngine.playClick()
                                            viewModel.playOrResumeLevel(requestedLevel = levelNum)
                                            route = AppRoute.GAME
                                        }
                                    )

                                    MainTab.RIVALS -> LeaderboardScreen(uiState = uiState)

                                    MainTab.SETTINGS -> SettingsScreen(
                                        settings = uiState.settings,
                                        theme = uiState.activeTheme,
                                        onToggleSound = { scope.launch { viewModel.settingsRepo.setSoundOn(it) } },
                                        onToggleMusic = { scope.launch { viewModel.settingsRepo.setMusicOn(it) } },
                                        onToggleHaptics = { scope.launch { viewModel.settingsRepo.setHapticsOn(it) } },
                                        onToggleDarkMode = { scope.launch { viewModel.settingsRepo.setDarkMode(it) } },
                                        onToggleColorfulArrows = { scope.launch { viewModel.settingsRepo.setColorfulArrows(it) } },
                                        onToggle3DMode = { scope.launch { viewModel.settingsRepo.setMode3D(it) } },
                                        onToggleGrid = { scope.launch { viewModel.settingsRepo.setShowGrid(it) } },
                                        onTogglePerformanceMode = { scope.launch { viewModel.settingsRepo.setPerformanceMode(it) } },
                                        onToggleDailyReminder = { scope.launch { viewModel.settingsRepo.setDailyReminder(it) } },
                                        onOpenThemes = { showThemesDialog = true },
                                        onResetProgress = { scope.launch { viewModel.saveRepo.resetAllProgress() } },
                                        onShowMessage = { viewModel.showMessage(it) },
                                        updateState = updateState,
                                        onCheckForUpdates = { viewModel.checkForUpdatesManually() }
                                    )
                                }
                            }
                        }
                    }
                }

                AppRoute.GAME -> {
                    GameScreen(
                        uiState = uiState,
                        onBack = {
                            viewModel.audioEngine.playClick()
                            val goHome = { route = AppRoute.MAIN }
                            if (uiState.winSummary != null && viewModel.adsManager.shouldShowInterstitial()) {
                                viewModel.adsManager.showInterstitialAd(activity) {
                                    goHome()
                                }
                            } else {
                                goHome()
                            }
                        },
                        onOpenSettings = {
                            viewModel.audioEngine.playClick()
                            returnFromSettingsToGame = true
                            currentTab = MainTab.SETTINGS
                            route = AppRoute.MAIN
                        },
                        onOpenDebugGallery = { showDebugGallery = true },
                        onArrowTapped = { viewModel.onArrowTapped(it) },
                        onHintClick = { viewModel.onHintClicked(activity) },
                        onRestart = { viewModel.restartCurrentLevel() },
                        onResetCamera = { viewModel.resetCamera() },
                        onContinueWithAd = { viewModel.onWatchAdContinue(activity) },
                        onNextLevel = {
                            val current = uiState.currentLevel?.levelNumber ?: uiState.save.highestUnlockedLevel
                            val advance = {
                                if (current < LevelPackRegistry.totalLevels()) {
                                    viewModel.playOrResumeLevel(requestedLevel = current + 1, forceRestart = true)
                                } else {
                                    currentTab = MainTab.LEVELS
                                    route = AppRoute.MAIN
                                }
                            }
                            viewModel.recordLevelCompletedForAds()
                            if (viewModel.adsManager.shouldShowInterstitial()) {
                                viewModel.adsManager.showInterstitialAd(activity) {
                                    advance()
                                }
                            } else {
                                advance()
                            }
                        },
                        onAutoEnablePerformanceMode = { viewModel.onAutoEnablePerformanceMode() }
                    )
                }
            }
        }

        if (showDailyDialog) {
            DailyRewardDialog(
                status = uiState.dailyRewardStatus,
                theme = uiState.activeTheme,
                onClaim = { viewModel.claimDailyReward() },
                onWatchAdForBonus = {
                    viewModel.onWatchAdForBonusHints(activity)
                },
                onDismiss = { showDailyDialog = false }
            )
        }

        if (showThemesDialog) {
            ThemesDialog(
                totalStars = uiState.save.totalStars,
                activeTheme = uiState.activeTheme,
                onSelectTheme = { chosen ->
                    scope.launch { viewModel.settingsRepo.selectTheme(chosen.id) }
                    showThemesDialog = false
                },
                onDismiss = { showThemesDialog = false }
            )
        }

        if (showDebugGallery) {
            DebugLevelGalleryDialog(
                theme = uiState.activeTheme,
                onDismiss = { showDebugGallery = false },
                onJumpToLevel = { levelNum ->
                    showDebugGallery = false
                    viewModel.playOrResumeLevel(requestedLevel = levelNum, forceRestart = true)
                    route = AppRoute.GAME
                }
            )
        }

        val adState = uiState.adState
        if (adState is AdState.ShowingFakeTestAd) {
            FakeTestAdDialog(secondsLeft = adState.secondsLeft)
        }

        AppUpdateDialogHost(
            updateState = updateState,
            theme = uiState.activeTheme,
            onConfirmUpdate = { available -> viewModel.updateController.startSelectedUpdate(available) },
            onLater = { viewModel.updateController.dismissNotice() },
            onCancelDownload = { viewModel.updateController.cancelDownload() },
            onCompletePlayInstall = { viewModel.updateController.completePlayFlexibleUpdate() },
            onInstallApk = { apkPath -> viewModel.updateController.installDownloadedApk(apkPath) },
            onDismissMessage = { viewModel.updateController.dismissNotice() }
        )
    }
}
