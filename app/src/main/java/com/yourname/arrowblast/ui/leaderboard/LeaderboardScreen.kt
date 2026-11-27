package com.yourname.arrowblast.ui.leaderboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yourname.arrowblast.R
import com.yourname.arrowblast.data.rivals.RivalsManager
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.ui.game.AppUiState

@Composable
fun LeaderboardScreen(
    uiState: AppUiState,
    modifier: Modifier = Modifier
) {
    val theme = uiState.activeTheme
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Weekly, 1 = All time
    val snapshot = if (selectedTab == 0) uiState.weeklyLeaderboard else uiState.allTimeLeaderboard

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Rivals",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = theme.onBackground
        )
        Text(
            text = if (selectedTab == 0) {
                "Top 10 by Monday earn +${RivalsManager.MONDAY_TOP10_HINT_PRIZE} Hints!"
            } else {
                "Global puzzle mastery standings"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = theme.secondaryInk
        )

        Spacer(Modifier.height(12.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("rivals_weekly_tab")
            ) {
                Text("Weekly")
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("rivals_alltime_tab")
            ) {
                Text("All time")
            }
        }

        Spacer(Modifier.height(12.dp))

        // Player Rank Summary Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = theme.accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Your rank",
                        tint = GameTheme.HintGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Your Rank: #${snapshot.playerRank}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = theme.onBackground
                    )
                }
                if (selectedTab == 0 && snapshot.playerQualifiedForMondayPrize) {
                    Surface(
                        color = Color(0xFF2E7D32).copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Top 10 Prize Active",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(snapshot.entries, key = { "${it.rank}_${it.name}" }) { entry ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (entry.isPlayer) theme.accent.copy(alpha = 0.18f) else theme.surface
                    ),
                    border = if (entry.isPlayer) BorderStroke(1.5.dp, theme.accent) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = when (entry.rank) {
                                    1 -> "🥇"
                                    2 -> "🥈"
                                    3 -> "🥉"
                                    else -> "#${entry.rank}"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = theme.onBackground,
                                modifier = Modifier.width(42.dp)
                            )
                            Text(
                                text = "${entry.badge} ${entry.name}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (entry.isPlayer) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = theme.onBackground
                            )
                        }
                        Text(
                            text = "${entry.score} pts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (entry.isPlayer) theme.accent else theme.secondaryInk
                        )
                    }
                }
            }
        }

        // Honest footer note
        Text(
            text = stringResource(R.string.rivals_footer),
            style = MaterialTheme.typography.labelMedium,
            color = theme.secondaryInk,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 6.dp, bottom = 4.dp)
                .testTag("rivals_honest_footer")
        )
    }
}
