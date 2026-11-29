package com.yourname.arrowblast.ui.rewards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayCircle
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.yourname.arrowblast.data.rewards.DailyRewardStatus
import com.yourname.arrowblast.data.settings.GameTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyRewardDialog(
    status: DailyRewardStatus,
    theme: GameTheme,
    onClaim: () -> Unit,
    onWatchAdForBonus: () -> Unit = {},
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("daily_reward_dialog"),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = "Daily Rewards",
                            tint = theme.accent
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Daily Rewards",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = theme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = theme.onBackground)
                    }
                }

                if (status.streakBrokenReset) {
                    Text(
                        text = "Streak reset — welcome back to Day 1!",
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.secondaryInk
                    )
                } else {
                    Text(
                        text = "Come back daily to build your 7-day hint streak",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.secondaryInk
                    )
                }

                Spacer(Modifier.height(16.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    status.tiers.forEachIndexed { idx, tier ->
                        val isPast = if (status.canClaimToday) idx < status.currentDayIndex else idx <= status.currentDayIndex
                        val isTodayClaim = status.canClaimToday && idx == status.currentDayIndex

                        Surface(
                            modifier = Modifier.width(if (tier.isGrandDay) 140.dp else 84.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = when {
                                isTodayClaim -> theme.accent.copy(alpha = 0.16f)
                                isPast -> theme.surfaceVariant
                                else -> theme.background
                            },
                            border = when {
                                isTodayClaim -> BorderStroke(2.dp, theme.accent)
                                tier.isGrandDay -> BorderStroke(1.5.dp, GameTheme.BossGold)
                                else -> null
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Day ${tier.day}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = theme.onBackground
                                )
                                Spacer(Modifier.height(4.dp))
                                if (isPast) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Claimed",
                                        tint = Color(0xFF2E7D32),
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Lightbulb,
                                        contentDescription = "Hints",
                                        tint = if (tier.isGrandDay) GameTheme.BossGold else GameTheme.HintGold,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = tier.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = theme.onBackground
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = onClaim,
                    enabled = status.canClaimToday,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("claim_daily_reward_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = if (status.canClaimToday) "CLAIM TODAY'S GIFT" else "ALREADY CLAIMED TODAY",
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onWatchAdForBonus,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("watch_ad_bonus_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, GameTheme.HintGold),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = theme.onBackground
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircle,
                        contentDescription = "Watch Ad",
                        tint = GameTheme.HintGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "BONUS: Watch Video (+2 Hints)",
                        fontWeight = FontWeight.Bold,
                        color = theme.onBackground
                    )
                }
            }
        }
    }
}
