package com.yourname.arrowblast.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yourname.arrowblast.BuildConfig
import com.yourname.arrowblast.R
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.game.generator.LevelPackRegistry
import com.yourname.arrowblast.ui.components.AppLogoMark
import com.yourname.arrowblast.ui.game.AppUiState
import com.yourname.arrowblast.update.AppUpdateUiState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    uiState: AppUiState,
    onPlayClick: () -> Unit,
    onOpenLevels: () -> Unit,
    onOpenDailyRewards: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDebugGallery: () -> Unit,
    onDismissMondayPrize: () -> Unit,
    updateState: AppUpdateUiState = AppUpdateUiState.Idle,
    onCheckForUpdates: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val theme = uiState.activeTheme
    val save = uiState.save
    val totalLevels = LevelPackRegistry.totalLevels()
    val rawNext = save.activeBoard?.levelNumber ?: save.highestUnlockedLevel
    val hasResume = save.activeBoard != null
    val allCleared = !hasResume && save.completedLevels[totalLevels]?.completed == true && rawNext > totalLevels
    val nextLevel = rawNext.coerceIn(1, totalLevels)
    val isBossNext = nextLevel % 25 == 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top utility bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip(
                    icon = Icons.Filled.Star,
                    iconTint = GameTheme.HintGold,
                    text = "${save.totalStars}",
                    theme = theme,
                    testTag = "home_stars_chip"
                )
                MetricChip(
                    icon = Icons.Filled.Psychology,
                    iconTint = theme.accent,
                    text = "IQ ${save.iqScore}",
                    theme = theme,
                    testTag = "home_iq_chip"
                )
                MetricChip(
                    icon = Icons.Filled.Lightbulb,
                    iconTint = GameTheme.HintGold,
                    text = "${save.hintCount}",
                    theme = theme,
                    testTag = "home_hints_chip"
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = theme.onBackground
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // Center Brand Showcase
        AppLogoMark(size = 104.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = theme.onBackground
        )
        Text(
            text = "Untangle the maze, one arrow at a time",
            style = MaterialTheme.typography.bodyMedium,
            color = theme.secondaryInk
        )

        Spacer(Modifier.height(26.dp))

        // Main Level Play Card (Long-press level title opens hidden 50-level Debug Gallery)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = onPlayClick,
                            onLongClick = onOpenDebugGallery
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("home_level_title")
                ) {
                    if (isBossNext) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = "Boss level",
                            tint = GameTheme.BossGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isBossNext) "BOSS LEVEL $nextLevel" else "LEVEL $nextLevel",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isBossNext) GameTheme.BossGold else theme.onBackground
                    )
                }

                if (save.winStreak >= 2) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = Color(0xFFFFF3E0),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = Color(0xFFEF6C00),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${save.winStreak} clean streak",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEF6C00)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = onPlayClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("home_play_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBossNext) GameTheme.BossGold else theme.accent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play",
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            hasResume -> "RESUME LEVEL $nextLevel"
                            allCleared -> "ALL $totalLevels CLEARED • REPLAY $nextLevel"
                            else -> "PLAY LEVEL $nextLevel"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Quick action row: Daily Rewards & Themes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onOpenDailyRewards,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("home_daily_rewards_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                BadgedBox(
                    badge = {
                        if (uiState.dailyRewardStatus.canClaimToday) {
                            Badge(containerColor = GameTheme.ErrorRed)
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.CardGiftcard,
                        contentDescription = "Daily Rewards",
                        tint = theme.accent
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Daily Gift",
                    color = theme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onOpenThemes,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("home_themes_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = "Themes",
                    tint = theme.accent
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Themes",
                    color = theme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Secondary navigation shortcuts: Levels & Rivals
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onOpenLevels,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("home_levels_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.GridView, contentDescription = "Levels", tint = theme.accent)
                Spacer(Modifier.width(8.dp))
                Text("Levels", color = theme.onBackground, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = onOpenLeaderboard,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("home_rivals_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.Leaderboard, contentDescription = "Rivals", tint = theme.accent)
                Spacer(Modifier.width(8.dp))
                Text("Rivals #${uiState.weeklyLeaderboard.playerRank}", color = theme.onBackground, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(18.dp))

        // Helpful subtle gameplay tip card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(18.dp),
            color = theme.surfaceVariant.copy(alpha = 0.7f)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = theme.accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Tip",
                            tint = theme.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Tip: Long-press any arrow on the board to preview its exit ray before tapping.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.secondaryInk
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        TextButton(
            onClick = onCheckForUpdates,
            modifier = Modifier.testTag("home_check_updates_button")
        ) {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = "Check for Updates",
                tint = theme.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = when (updateState) {
                    is AppUpdateUiState.Checking -> "Checking for updates..."
                    is AppUpdateUiState.UpdateAvailable -> "Update Available: v${updateState.newVersionName}"
                    is AppUpdateUiState.ReadyToInstall -> "Update Ready — Tap to Install"
                    else -> "Check for Updates • v${BuildConfig.VERSION_NAME}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = theme.accent,
                fontWeight = FontWeight.Bold
            )
        }
    }

    uiState.mondayPrizeNoticeHints?.let { bonus ->
        AlertDialog(
            onDismissRequest = onDismissMondayPrize,
            title = { Text("Weekly Top 10 Prize!", fontWeight = FontWeight.Bold) },
            text = {
                Text("You finished in last week's Top 10 on the Rivals board and earned +$bonus free hints!")
            },
            confirmButton = {
                TextButton(onClick = onDismissMondayPrize) {
                    Text("Awesome!")
                }
            }
        )
    }
}

@Composable
private fun MetricChip(
    icon: ImageVector,
    iconTint: Color,
    text: String,
    theme: GameTheme,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = theme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = iconTint,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = theme.onBackground
            )
        }
    }
}
