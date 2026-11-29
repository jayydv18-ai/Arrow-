package com.yourname.arrowblast.ui.game

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yourname.arrowblast.ads.AdState
import com.yourname.arrowblast.ads.AdsManager
import com.yourname.arrowblast.ads.UnityAdsManager
import com.yourname.arrowblast.audio.AudioEngine
import com.yourname.arrowblast.data.rewards.DailyRewardManager
import com.yourname.arrowblast.data.rewards.DailyRewardStatus
import com.yourname.arrowblast.data.rivals.LeaderboardSnapshot
import com.yourname.arrowblast.data.rivals.RivalsManager
import com.yourname.arrowblast.data.save.ActiveBoardSnapshot
import com.yourname.arrowblast.data.save.MAX_REVIVES_PER_LEVEL
import com.yourname.arrowblast.data.save.PlayerSaveData
import com.yourname.arrowblast.data.save.SaveRepository
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.data.settings.SettingsRepository
import com.yourname.arrowblast.data.settings.UserSettings
import com.yourname.arrowblast.game.generator.LevelGenerator
import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.game.model.BlockedArrowState
import com.yourname.arrowblast.game.model.FlyingArrowState
import com.yourname.arrowblast.game.model.HintHighlightState
import com.yourname.arrowblast.game.model.LevelRecord
import com.yourname.arrowblast.game.model.PuzzleLevel
import com.yourname.arrowblast.game.shapes.ShapeLibrary
import com.yourname.arrowblast.game.solver.GreedySolver
import com.yourname.arrowblast.render.CelebrationStyle
import com.yourname.arrowblast.render.SnakeExitPathBuilder
import com.yourname.arrowblast.update.AppUpdateController
import com.yourname.arrowblast.update.AppUpdateUiState
import com.yourname.arrowblast.util.HapticsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

data class WinSummary(
    val levelNumber: Int,
    val shapeName: String,
    val isBoss: Boolean,
    val starsEarned: Int,
    val elapsedSeconds: Int,
    val mistakesCount: Int,
    val iqScore: Int,
    val streakCount: Int,
    val style: CelebrationStyle
)

data class AppUiState(
    val settings: UserSettings = UserSettings(),
    val save: PlayerSaveData = PlayerSaveData(),
    val activeTheme: GameTheme = GameTheme.WarmPaper,
    val currentLevel: PuzzleLevel? = null,
    val remainingArrows: List<Arrow> = emptyList(),
    val flyingArrows: List<FlyingArrowState> = emptyList(),
    val blockedArrows: List<BlockedArrowState> = emptyList(),
    val hintHighlight: HintHighlightState? = null,
    val livesRemaining: Int = 3,
    val mistakesCount: Int = 0,
    val revivesUsed: Int = 0,
    val elapsedSeconds: Int = 0,
    val isGameOver: Boolean = false,
    val isGeneratingLevel: Boolean = false,
    val winSummary: WinSummary? = null,
    val resetCameraSignal: Int = 0,
    val dailyRewardStatus: DailyRewardStatus = DailyRewardManager.evaluateStatus(-1L, 0),
    val weeklyLeaderboard: LeaderboardSnapshot = RivalsManager.buildWeeklyBoard(0, 0),
    val allTimeLeaderboard: LeaderboardSnapshot = RivalsManager.buildAllTimeBoard(100, 0, 0),
    val adState: AdState = AdState.Idle,
    val snackbarMessage: String? = null,
    val mondayPrizeNoticeHints: Int? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    val settingsRepo = SettingsRepository(application)
    val saveRepo = SaveRepository(application)
    val adsManager: AdsManager = UnityAdsManager()
    val audioEngine = AudioEngine()
    val haptics = HapticsHelper(application)
    val updateController = AppUpdateController(application, viewModelScope)

    private val levelCache = ConcurrentHashMap<Int, PuzzleLevel>()
    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()
    val updateState: StateFlow<AppUpdateUiState> = updateController.updateState

    private var timerJob: Job? = null
    private var pregenJob: Job? = null
    private var pendingWinJob: Job? = null
    private var isInGameScreen: Boolean = false

    init {
        // Deferred ad loading: Let the splash screen and home screen load smoothly with zero delay
        viewModelScope.launch(Dispatchers.IO) {
            delay(2000L)
            runCatching {
                adsManager.initialize(application)
            }.onFailure { err ->
                android.util.Log.e("GameViewModel", "Deferred ads init safely handled", err)
            }
        }

        viewModelScope.launch {
            settingsRepo.settingsFlow.collectLatest { settings ->
                audioEngine.updateSettings(settings.soundOn, settings.musicOn)
                _uiState.update {
                    it.copy(
                        settings = settings,
                        activeTheme = settings.resolveTheme()
                    )
                }
            }
        }

        viewModelScope.launch {
            saveRepo.saveState.collectLatest { save ->
                val daily = DailyRewardManager.evaluateStatus(
                    lastClaimEpochDay = save.lastDailyClaimDay,
                    storedStreakIndex = save.dailyStreakIndex
                )
                val weekly = RivalsManager.buildWeeklyBoard(save.totalStars, save.completedLevels.size)
                val allTime = RivalsManager.buildAllTimeBoard(save.iqScore, save.totalStars, save.completedLevels.size)
                _uiState.update {
                    it.copy(
                        save = save,
                        dailyRewardStatus = daily,
                        weeklyLeaderboard = weekly,
                        allTimeLeaderboard = allTime
                    )
                }
            }
        }

        viewModelScope.launch {
            adsManager.adState.collectLatest { adState ->
                _uiState.update { it.copy(adState = adState) }
            }
        }

        checkMondayWeeklyPrize()
        pregenerateLevelAsync(com.yourname.arrowblast.game.generator.LevelPackRegistry.clampUnlockLevel(saveRepo.saveState.value.highestUnlockedLevel))
        updateController.checkForUpdates(isManual = false)
    }

    fun checkForUpdatesManually() {
        updateController.checkForUpdates(isManual = true)
    }

    private fun checkMondayWeeklyPrize() {
        viewModelScope.launch {
            val save = saveRepo.saveState.value
            val currentWeek = RivalsManager.currentWeekId()
            val weekly = RivalsManager.buildWeeklyBoard(save.totalStars, save.completedLevels.size)

            // If week rolled over AND player had qualified top-10 in previous active week, grant prize!
            val rolledOver = save.lastEnteredWeekId != -1L && currentWeek > save.lastEnteredWeekId
            val shouldReward = rolledOver && save.qualifiedTop10LastWeek && save.lastWeeklyPrizeWeek < currentWeek

            saveRepo.update { cur ->
                cur.copy(
                    lastEnteredWeekId = currentWeek,
                    hintCount = if (shouldReward) cur.hintCount + RivalsManager.MONDAY_TOP10_HINT_PRIZE else cur.hintCount,
                    lastWeeklyPrizeWeek = if (shouldReward) currentWeek else cur.lastWeeklyPrizeWeek,
                    qualifiedTop10LastWeek = weekly.playerQualifiedForMondayPrize
                )
            }

            if (shouldReward) {
                audioEngine.playChime()
                _uiState.update { it.copy(mondayPrizeNoticeHints = RivalsManager.MONDAY_TOP10_HINT_PRIZE) }
            }
        }
    }

    fun dismissMondayPrizeNotice() {
        _uiState.update { it.copy(mondayPrizeNoticeHints = null) }
    }

    fun setForeground(foreground: Boolean) {
        audioEngine.setForeground(foreground)
    }

    fun setGameScreenActive(active: Boolean) {
        isInGameScreen = active
        if (!active) {
            timerJob?.cancel()
            timerJob = null
        } else {
            startTimerIfPlaying()
        }
    }

    fun playOrResumeLevel(requestedLevel: Int? = null, forceRestart: Boolean = false) {
        pendingWinJob?.cancel()
        pendingWinJob = null
        val save = saveRepo.saveState.value
        val activeSnap = save.activeBoard
        val totalLevels = com.yourname.arrowblast.game.generator.LevelPackRegistry.totalLevels()
        val targetLevel = (requestedLevel ?: activeSnap?.levelNumber ?: save.highestUnlockedLevel).coerceIn(1, totalLevels)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingLevel = true,
                    winSummary = null,
                    isGameOver = false,
                    hintHighlight = null,
                    flyingArrows = emptyList(),
                    blockedArrows = emptyList()
                )
            }

            val puzzle = getOrGenerateLevel(targetLevel)

            // Restore mid-level snapshot if matching same level & generatorVersion and not restarting
            val validSnapshot = if (!forceRestart &&
                activeSnap != null &&
                activeSnap.levelNumber == targetLevel &&
                activeSnap.generatorVersion == LevelGenerator.GENERATOR_VERSION
            ) {
                activeSnap
            } else null

            val removedSet = validSnapshot?.removedArrowIds?.toHashSet() ?: emptySet()
            val remaining = puzzle.arrows.filterNot { removedSet.contains(it.id) }
            val lives = validSnapshot?.livesRemaining?.coerceIn(1, 3) ?: 3
            val mistakes = validSnapshot?.mistakesCount ?: 0
            val revives = validSnapshot?.revivesUsed ?: 0
            val elapsed = validSnapshot?.elapsedSeconds ?: 0

            // Persist fresh active snapshot if starting new/restarting
            if (validSnapshot == null) {
                saveRepo.update { cur ->
                    cur.copy(
                        activeBoard = ActiveBoardSnapshot(
                            levelNumber = targetLevel,
                            generatorVersion = LevelGenerator.GENERATOR_VERSION,
                            removedArrowIds = emptyList(),
                            livesRemaining = 3,
                            mistakesCount = 0,
                            revivesUsed = 0,
                            elapsedSeconds = 0
                        )
                    )
                }
            }

            _uiState.update {
                it.copy(
                    currentLevel = puzzle,
                    remainingArrows = remaining,
                    livesRemaining = lives,
                    mistakesCount = mistakes,
                    revivesUsed = revives,
                    elapsedSeconds = elapsed,
                    isGameOver = lives <= 0,
                    isGeneratingLevel = false,
                    resetCameraSignal = it.resetCameraSignal + 1
                )
            }
            startTimerIfPlaying()
            pregenerateLevelAsync(targetLevel + 1)
        }
    }

    private suspend fun getOrGenerateLevel(levelNumber: Int): PuzzleLevel {
        levelCache[levelNumber]?.let { return it }
        val generated = withContext(Dispatchers.Default) {
            val prevBase = levelCache[levelNumber - 1]?.let { ShapeLibrary.baseIdOf(it.shape.id) }
            LevelGenerator.generate(levelNumber, prevBase)
        }
        levelCache[levelNumber] = generated
        return generated
    }

    private fun pregenerateLevelAsync(levelNumber: Int) {
        if (levelNumber !in 1..com.yourname.arrowblast.game.generator.LevelPackRegistry.totalLevels()) return
        if (levelCache.containsKey(levelNumber)) return
        pregenJob?.cancel()
        pregenJob = viewModelScope.launch(Dispatchers.Default) {
            getOrGenerateLevel(levelNumber)
        }
    }

    private fun startTimerIfPlaying() {
        timerJob?.cancel()
        if (!isInGameScreen) return
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value
                if (state.currentLevel != null &&
                    !state.isGameOver &&
                    state.winSummary == null &&
                    !state.isGeneratingLevel
                ) {
                    val nextSec = state.elapsedSeconds + 1
                    _uiState.update { it.copy(elapsedSeconds = nextSec) }
                    if (nextSec % 5 == 0) {
                        persistActiveProgress()
                    }
                }
            }
        }
    }

    fun onArrowTapped(arrow: Arrow) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        if (state.isGameOver || state.winSummary != null || state.isGeneratingLevel) return

        val remaining = state.remainingArrows
        if (remaining.none { it.id == arrow.id }) return

        val ownerGrid = GreedySolver.buildOwnerGrid(remaining, level.width, level.height)
        val exitCheck = GreedySolver.checkExit(arrow, ownerGrid, level.width, level.height)
        val nowNs = System.nanoTime()

        if (exitCheck.isFree) {
            // Arrow is FREE -> slither off the board along a collision-safe serpentine path!
            audioEngine.playSlide()
            haptics.lightTick(state.settings.hapticsOn)

            val trajectory = SnakeExitPathBuilder.build(
                arrow = arrow,
                remainingArrows = remaining,
                width = level.width,
                height = level.height
            )
            val exitDistance = (trajectory.totalArcLength - trajectory.bodyArcLength).coerceAtLeast(3f)
            val durationMs = (340L + (exitDistance * 16f).toLong()).coerceIn(440L, 960L)
            val durationNs = durationMs * 1_000_000L
            val flyItem = FlyingArrowState(
                arrow = arrow,
                startTimeNs = nowNs,
                durationNs = durationNs,
                trajectory = trajectory
            )

            val nextRemaining = remaining.filterNot { it.id == arrow.id }
            val clearedHint = if (state.hintHighlight?.arrowId == arrow.id) null else state.hintHighlight

            _uiState.update {
                it.copy(
                    remainingArrows = nextRemaining,
                    flyingArrows = it.flyingArrows + flyItem,
                    hintHighlight = clearedHint
                )
            }

            // Cleanup flying animation entry after completion
            viewModelScope.launch {
                delay(durationMs + 50L)
                _uiState.update { cur ->
                    cur.copy(flyingArrows = cur.flyingArrows.filterNot { it.arrow.id == arrow.id && it.startTimeNs == nowNs })
                }
            }

            if (nextRemaining.isEmpty()) {
                // Freeze timer on final tap and defer win overlay until final snake exits off-board
                timerJob?.cancel()
                val completionMistakes = state.mistakesCount
                val completionElapsed = state.elapsedSeconds
                pendingWinJob?.cancel()
                pendingWinJob = viewModelScope.launch {
                    delay(durationMs)
                    handleLevelWon(level, completionMistakes, completionElapsed)
                }
            } else {
                persistActiveProgress(nextRemaining = nextRemaining)
            }
        } else {
            // Arrow is BLOCKED -> flash red, shake, buzz, lose 1 water drop
            audioEngine.playBlocked()
            haptics.errorBuzz(state.settings.hapticsOn)

            val blockedItem = BlockedArrowState(
                arrow = arrow,
                blockerCell = exitCheck.blockerCell,
                startTimeNs = nowNs
            )
            val newLives = (state.livesRemaining - 1).coerceAtLeast(0)
            val newMistakes = state.mistakesCount + 1
            val gameOver = newLives == 0

            _uiState.update {
                it.copy(
                    blockedArrows = it.blockedArrows + blockedItem,
                    livesRemaining = newLives,
                    mistakesCount = newMistakes,
                    isGameOver = gameOver
                )
            }

            viewModelScope.launch {
                delay(350L)
                _uiState.update { cur ->
                    cur.copy(blockedArrows = cur.blockedArrows.filterNot { it.arrow.id == arrow.id && it.startTimeNs == nowNs })
                }
            }

            persistActiveProgress(lives = newLives, mistakes = newMistakes)
        }
    }

    private fun handleLevelWon(level: PuzzleLevel, mistakes: Int, elapsedSec: Int) {
        timerJob?.cancel()
        val state = _uiState.value
        audioEngine.playWin()
        haptics.victoryPulse(state.settings.hapticsOn)

        val stars = when {
            mistakes == 0 -> 3
            mistakes == 1 -> 2
            else -> 1
        }

        val save = state.save
        val styles = CelebrationStyle.entries
        val nextStyleIndex = ((save.lastCelebrationStyle + 1) % styles.size).let { idx ->
            if (idx == save.lastCelebrationStyle) (idx + 1) % styles.size else idx
        }
        val style = styles[nextStyleIndex]

        val prevRecord = save.completedLevels[level.levelNumber]
        val starDelta = max(0, stars - (prevRecord?.stars ?: 0))
        val newStreak = if (mistakes == 0) save.winStreak + 1 else 0
        val iqGain = if (prevRecord == null) {
            (stars * 3) + if (level.isBoss) 8 else 1
        } else if (starDelta > 0) {
            starDelta * 2
        } else 0
        val nextIq = save.iqScore + iqGain

        val winSummary = WinSummary(
            levelNumber = level.levelNumber,
            shapeName = level.shape.name,
            isBoss = level.isBoss,
            starsEarned = stars,
            elapsedSeconds = elapsedSec,
            mistakesCount = mistakes,
            iqScore = nextIq,
            streakCount = newStreak,
            style = style
        )

        _uiState.update { it.copy(winSummary = winSummary) }

        viewModelScope.launch {
            saveRepo.update { cur ->
                val prevRec = cur.completedLevels[level.levelNumber]
                val updatedRec = LevelRecord(
                    levelNumber = level.levelNumber,
                    stars = max(stars, prevRec?.stars ?: 0),
                    bestTimeSeconds = if (prevRec == null || prevRec.bestTimeSeconds == 0) {
                        elapsedSec
                    } else {
                        minOf(prevRec.bestTimeSeconds, elapsedSec)
                    },
                    completed = true
                )
                val updatedMap = cur.completedLevels.toMutableMap().apply {
                    put(level.levelNumber, updatedRec)
                }
                val recalculatedStars = updatedMap.values.sumOf { it.stars }
                val updatedWeekly = RivalsManager.buildWeeklyBoard(recalculatedStars, updatedMap.size)
                cur.copy(
                    highestUnlockedLevel = max(cur.highestUnlockedLevel, level.levelNumber + 1),
                    totalStars = recalculatedStars,
                    iqScore = nextIq,
                    winStreak = newStreak,
                    lastCelebrationStyle = nextStyleIndex,
                    completedLevels = updatedMap,
                    qualifiedTop10LastWeek = updatedWeekly.playerQualifiedForMondayPrize,
                    activeBoard = null
                )
            }
        }
    }

    fun onHintClicked(activity: Activity?) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        if (state.isGameOver || state.winSummary != null || state.remainingArrows.isEmpty()) return

        if (state.save.hintCount > 0) {
            applyHintFromInventory(level)
        } else {
            adsManager.showRewardedAd(
                activity = activity,
                onRewarded = {
                    viewModelScope.launch {
                        saveRepo.update { cur -> cur.copy(hintCount = cur.hintCount + 1) }
                        applyHintFromInventory(level)
                    }
                },
                onUnavailable = { msg ->
                    showMessage(msg)
                }
            )
        }
    }

    private fun applyHintFromInventory(level: PuzzleLevel) {
        val state = _uiState.value
        val hintArrow = GreedySolver.pickHintArrow(
            state.remainingArrows,
            level.width,
            level.height
        ) ?: return

        audioEngine.playChime()
        haptics.lightTick(state.settings.hapticsOn)

        val nowNs = System.nanoTime()
        _uiState.update {
            it.copy(
                hintHighlight = HintHighlightState(arrowId = hintArrow.id, startTimeNs = nowNs)
            )
        }

        viewModelScope.launch {
            saveRepo.update { cur -> cur.copy(hintCount = (cur.hintCount - 1).coerceAtLeast(0)) }
            delay(2500L)
            _uiState.update { cur ->
                if (cur.hintHighlight?.startTimeNs == nowNs) cur.copy(hintHighlight = null) else cur
            }
        }
    }

    fun onWatchAdContinue(activity: Activity?) {
        val state = _uiState.value
        if (!state.isGameOver || state.revivesUsed >= MAX_REVIVES_PER_LEVEL) return

        adsManager.showRewardedAd(
            activity = activity,
            onRewarded = {
                audioEngine.playChime()
                val nextRevives = _uiState.value.revivesUsed + 1
                _uiState.update {
                    it.copy(
                        livesRemaining = 3,
                        isGameOver = false,
                        revivesUsed = nextRevives
                    )
                }
                persistActiveProgress(lives = 3, revives = nextRevives)
                startTimerIfPlaying()
            },
            onUnavailable = { msg ->
                showMessage(msg)
            }
        )
    }

    fun recordLevelCompletedForAds() {
        adsManager.recordLevelCompleted()
    }

    fun onWatchAdForBonusHints(activity: Activity?, onGranted: () -> Unit = {}) {
        adsManager.showRewardedAd(
            activity = activity,
            onRewarded = {
                audioEngine.playChime()
                viewModelScope.launch {
                    saveRepo.update { cur -> cur.copy(hintCount = cur.hintCount + 2) }
                    showMessage("+2 Free Hints added to your inventory!")
                    onGranted()
                }
            },
            onUnavailable = { msg ->
                showMessage(msg)
            }
        )
    }

    fun restartCurrentLevel() {
        val lvl = _uiState.value.currentLevel?.levelNumber ?: return
        playOrResumeLevel(requestedLevel = lvl, forceRestart = true)
    }

    fun resetCamera() {
        _uiState.update { it.copy(resetCameraSignal = it.resetCameraSignal + 1) }
    }

    fun claimDailyReward() {
        val save = saveRepo.saveState.value
        val result = DailyRewardManager.claimToday(save.lastDailyClaimDay, save.dailyStreakIndex) ?: return
        audioEngine.playChime()
        haptics.victoryPulse(_uiState.value.settings.hapticsOn)

        viewModelScope.launch {
            saveRepo.update { cur ->
                cur.copy(
                    hintCount = cur.hintCount + result.claimedTier.hintsAwarded,
                    lastDailyClaimDay = result.newLastClaimDay,
                    dailyStreakIndex = result.newStreakIndex
                )
            }
            showMessage("Claimed Day ${result.claimedTier.day}: ${result.claimedTier.label}!")
        }
    }

    fun onAutoEnablePerformanceMode() {
        if (_uiState.value.settings.performanceMode) return
        viewModelScope.launch {
            settingsRepo.setPerformanceMode(true)
            showMessage("Performance mode on")
        }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun persistActiveProgress(
        nextRemaining: List<Arrow> = _uiState.value.remainingArrows,
        lives: Int = _uiState.value.livesRemaining,
        mistakes: Int = _uiState.value.mistakesCount,
        revives: Int = _uiState.value.revivesUsed
    ) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        val remainingIds = nextRemaining.map { it.id }.toHashSet()
        val removedIds = level.arrows.filterNot { remainingIds.contains(it.id) }.map { it.id }

        viewModelScope.launch {
            saveRepo.update { cur ->
                cur.copy(
                    activeBoard = ActiveBoardSnapshot(
                        levelNumber = level.levelNumber,
                        generatorVersion = LevelGenerator.GENERATOR_VERSION,
                        removedArrowIds = removedIds,
                        livesRemaining = lives,
                        mistakesCount = mistakes,
                        revivesUsed = revives,
                        elapsedSeconds = _uiState.value.elapsedSeconds
                    )
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pendingWinJob?.cancel()
        updateController.release()
        audioEngine.release()
    }
}
