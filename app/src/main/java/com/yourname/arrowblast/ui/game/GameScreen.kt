package com.yourname.arrowblast.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yourname.arrowblast.data.save.MAX_REVIVES_PER_LEVEL
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.game.model.Arrow
import com.yourname.arrowblast.render.CelebrationOverlay
import com.yourname.arrowblast.render.GameBoardCanvas
import com.yourname.arrowblast.render.formatDuration
import com.yourname.arrowblast.ui.components.WaterDropLivesRow
import com.yourname.arrowblast.util.findActivity

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GameScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDebugGallery: () -> Unit,
    onArrowTapped: (Arrow) -> Unit,
    onHintClick: () -> Unit,
    onRestart: () -> Unit,
    onResetCamera: () -> Unit,
    onContinueWithAd: () -> Unit,
    onNextLevel: () -> Unit,
    onAutoEnablePerformanceMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val theme = uiState.activeTheme
    val level = uiState.currentLevel
    val settings = uiState.settings

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal, calm Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("game_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = theme.onBackground
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = onOpenDebugGallery
                        )
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("game_level_title")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (level?.isBoss == true) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = "Boss level",
                                tint = GameTheme.BossGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = if (level != null) {
                                if (level.isBoss) "Boss Level ${level.levelNumber}" else "Level ${level.levelNumber}"
                            } else {
                                "Loading..."
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (level?.isBoss == true) GameTheme.BossGold else theme.onBackground
                        )
                    }
                    if (level != null) {
                        Text(
                            text = "${level.shape.name} • ${uiState.remainingArrows.size} left • ${formatDuration(uiState.elapsedSeconds)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.secondaryInk
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("game_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = theme.onBackground
                    )
                }
            }

            // Blue water-drop lives bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = theme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    shadowElevation = 1.dp
                ) {
                    WaterDropLivesRow(
                        livesRemaining = uiState.livesRemaining,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Full-bleed Canvas Board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.isGeneratingLevel || level == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = theme.accent)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Crafting puzzle...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.secondaryInk
                        )
                    }
                } else {
                    GameBoardCanvas(
                        shape = level.shape,
                        arrows = uiState.remainingArrows,
                        flyingArrows = uiState.flyingArrows,
                        blockedArrows = uiState.blockedArrows,
                        hintHighlight = uiState.hintHighlight,
                        theme = theme,
                        isColorfulMode = settings.colorfulArrows,
                        is3DMode = settings.mode3D,
                        showGrid = settings.showGrid,
                        performanceMode = settings.performanceMode,
                        resetCameraSignal = uiState.resetCameraSignal,
                        onArrowTapped = onArrowTapped,
                        onAutoEnablePerformanceMode = onAutoEnablePerformanceMode
                    )
                }
            }

            // Bottom Minimal Control Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = onResetCamera,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("game_reset_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = "Fit board to screen"
                    )
                }

                FilledTonalIconButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("game_restart_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Restart level"
                    )
                }

                // Hint Bulb with red count badge or "AD" badge
                val hintsLeft = uiState.save.hintCount
                Surface(
                    onClick = onHintClick,
                    shape = CircleShape,
                    color = GameTheme.HintGold,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("game_hint_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = if (hintsLeft > 0) GameTheme.ErrorRed else theme.accent,
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        text = if (hintsLeft > 0) "$hintsLeft" else "AD",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lightbulb,
                                contentDescription = if (hintsLeft > 0) "Use hint ($hintsLeft left)" else "Watch ad for hint",
                                tint = Color(0xFF2B2118),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }

        // Game Over Dialog
        if (uiState.isGameOver && uiState.winSummary == null) {
            val canRevive = uiState.revivesUsed < MAX_REVIVES_PER_LEVEL
            val revivesLeft = (MAX_REVIVES_PER_LEVEL - uiState.revivesUsed).coerceAtLeast(0)
            Dialog(
                onDismissRequest = {},
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("game_over_dialog"),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = theme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WaterDropLivesRow(livesRemaining = 0)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Out of Lives!",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = theme.onBackground
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (canRevive) {
                                "Watch a short video to refill all 3 drops, or restart the board for free."
                            } else {
                                "Max revives used for this level. Try again fresh!"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.secondaryInk
                        )

                        Spacer(Modifier.height(20.dp))

                        if (canRevive) {
                            Button(
                                onClick = onContinueWithAd,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("game_over_continue_ad_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = theme.accent,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "CONTINUE (watch ad) • $revivesLeft left",
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                        }

                        OutlinedButton(
                            onClick = onRestart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("game_over_restart_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restart Level", fontWeight = FontWeight.Bold)
                        }

                        Spacer(Modifier.height(6.dp))

                        TextButton(
                            onClick = onBack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("game_over_home_button")
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Home")
                        }
                    }
                }
            }
        }

        // Win Celebration Finale Overlay
        uiState.winSummary?.let { win ->
            CelebrationOverlay(
                levelNumber = win.levelNumber,
                shapeName = win.shapeName,
                isBoss = win.isBoss,
                starsEarned = win.starsEarned,
                elapsedSeconds = win.elapsedSeconds,
                mistakesCount = win.mistakesCount,
                iqScore = win.iqScore,
                streakCount = win.streakCount,
                style = win.style,
                theme = theme,
                onNextLevel = onNextLevel,
                onReplay = onRestart,
                onHome = onBack
            )
        }
    }
}
