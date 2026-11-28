package com.yourname.arrowblast.ui.levels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.game.generator.DifficultyTier
import com.yourname.arrowblast.game.generator.LevelGenerator
import com.yourname.arrowblast.game.generator.LevelPackRegistry
import com.yourname.arrowblast.game.model.PuzzleLevel
import com.yourname.arrowblast.game.shapes.ShapeLibrary
import com.yourname.arrowblast.ui.game.AppUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
private data class TierPresentation(
    val tier: DifficultyTier,
    val levels: List<Int>,
    val completedCount: Int,
    val badgeColor: Color
)

@Composable
fun LevelsScreen(
    uiState: AppUiState,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = uiState.activeTheme
    val save = uiState.save
    val totalLevels = LevelPackRegistry.totalLevels()
    val completedCount = remember(save.completedLevels, totalLevels) {
        save.completedLevels.count { it.key in 1..totalLevels && it.value.completed }
    }
    var selectedTier by remember { mutableStateOf<DifficultyTier?>(null) }

    val visibleTiers = remember(selectedTier) {
        if (selectedTier == null) DifficultyTier.entries else listOf(selectedTier!!)
    }

    val visibleTierData = remember(save.completedLevels, visibleTiers) {
        visibleTiers.map { tier ->
            val tierLevels = tier.range.toList()
            val completed = tierLevels.count { save.completedLevels[it]?.completed == true }
            TierPresentation(
                tier = tier,
                levels = tierLevels,
                completedCount = completed,
                badgeColor = Color(tier.badgeColorHex)
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Levels (1–$totalLevels)",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = theme.onBackground
                )
                Text(
                    text = "$completedCount / $totalLevels cleared • Boss every 25 levels (10 Bosses)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.secondaryInk
                )
            }
            Surface(
                color = theme.surface,
                shape = RoundedCornerShape(50),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Stars",
                        tint = GameTheme.HintGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${save.totalStars} / ${totalLevels * 3}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = theme.onBackground
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { (completedCount.toFloat() / totalLevels.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp),
            color = theme.accent,
            trackColor = theme.surfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        // Tier Filter Chips for fast, instantaneous navigation across all 250 levels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedTier == null,
                onClick = { selectedTier = null },
                label = { Text("All 1–$totalLevels", fontWeight = FontWeight.SemiBold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = theme.accent,
                    selectedLabelColor = Color.White
                ),
                modifier = Modifier.testTag("tier_filter_all")
            )
            DifficultyTier.entries.forEach { tier ->
                FilterChip(
                    selected = selectedTier == tier,
                    onClick = { selectedTier = if (selectedTier == tier) null else tier },
                    label = {
                        Text(
                            text = "${tier.label} (${tier.range.first}–${tier.range.last})",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(tier.badgeColorHex),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("tier_filter_${tier.id}")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 82.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            visibleTierData.forEach { tierData ->
                val tier = tierData.tier
                val tierColor = tierData.badgeColor

                item(
                    key = "header_${tier.id}",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "tier_header"
                ) {
                    Surface(
                        color = tierColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag("tier_header_${tier.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = tierColor,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.size(10.dp)
                                ) {}
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${tier.label} • Levels ${tier.range.first}–${tier.range.last}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = theme.onBackground
                                )
                            }
                            Text(
                                text = "${tierData.completedCount} / ${tierData.levels.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = tierColor
                            )
                        }
                    }
                }

                items(
                    items = tierData.levels,
                    key = { it },
                    contentType = { "level_card" }
                ) { levelNum ->
                    val isUnlocked = levelNum <= save.highestUnlockedLevel
                    val isCurrent = levelNum == save.highestUnlockedLevel.coerceAtMost(totalLevels) &&
                        save.completedLevels[levelNum]?.completed != true
                    val isBoss = levelNum % 25 == 0
                    val record = save.completedLevels[levelNum]
                    val isCompleted = record?.completed == true
                    val stars = record?.stars ?: 0

                    LevelCardItem(
                        levelNum = levelNum,
                        isUnlocked = isUnlocked,
                        isCurrent = isCurrent,
                        isBoss = isBoss,
                        isCompleted = isCompleted,
                        stars = stars,
                        tierColor = tierColor,
                        theme = theme,
                        onClick = remember(levelNum, onSelectLevel) { { onSelectLevel(levelNum) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelCardItem(
    levelNum: Int,
    isUnlocked: Boolean,
    isCurrent: Boolean,
    isBoss: Boolean,
    isCompleted: Boolean,
    stars: Int,
    tierColor: Color,
    theme: GameTheme,
    onClick: () -> Unit
) {
    val containerColor = remember(isCurrent, isCompleted, isUnlocked, theme) {
        when {
            isCurrent -> theme.accent.copy(alpha = 0.16f)
            isCompleted -> theme.surface
            isUnlocked -> theme.surface
            else -> theme.surfaceVariant.copy(alpha = 0.55f)
        }
    }

    val border = remember(isBoss, isUnlocked, isCurrent, isCompleted, theme, tierColor) {
        when {
            isBoss && isUnlocked -> BorderStroke(2.dp, GameTheme.BossGold)
            isCurrent -> BorderStroke(2.dp, theme.accent)
            isCompleted -> BorderStroke(1.dp, tierColor.copy(alpha = 0.4f))
            else -> null
        }
    }

    Card(
        modifier = Modifier
            .aspectRatio(0.92f)
            .testTag("level_card_$levelNum")
            .clickable(enabled = isUnlocked, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Completed",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Spacer(Modifier.size(14.dp))
                }

                if (isBoss) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = "Boss",
                        tint = GameTheme.BossGold,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Spacer(Modifier.height(16.dp))
                }
            }

            if (isUnlocked) {
                Text(
                    text = "$levelNum",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isBoss) GameTheme.BossGold else theme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (s in 1..3) {
                        Icon(
                            imageVector = if (s <= stars) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = null,
                            tint = if (s <= stars) GameTheme.HintGold else theme.secondaryInk.copy(alpha = 0.4f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Locked level $levelNum",
                    tint = theme.secondaryInk.copy(alpha = 0.55f),
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = "$levelNum",
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.secondaryInk.copy(alpha = 0.65f)
                )
            }
        }
    }
}

/**
 * Hidden Debug Gallery of all Levels 1..250 (opened by long-pressing the Level title).
 */
@Composable
fun DebugLevelGalleryDialog(
    theme: GameTheme,
    onDismiss: () -> Unit,
    onJumpToLevel: (Int) -> Unit
) {
    val totalLevels = LevelPackRegistry.totalLevels()
    val batches = remember(totalLevels) {
        val list = mutableListOf<IntRange>()
        var start = 1
        while (start <= totalLevels) {
            val end = minOf(start + 24, totalLevels)
            list.add(start..end)
            start += 25
        }
        list
    }
    var selectedBatchIdx by remember { mutableIntStateOf(0) }
    var previews by remember { mutableStateOf<List<PuzzleLevel>?>(null) }

    LaunchedEffect(selectedBatchIdx) {
        previews = null
        val range = batches[selectedBatchIdx.coerceIn(0, batches.lastIndex)]
        previews = withContext(Dispatchers.Default) {
            var prevBase: String? = null
            range.map { lvl ->
                val p = LevelGenerator.generate(lvl, prevBase)
                prevBase = ShapeLibrary.baseIdOf(p.shape.id)
                p
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .testTag("debug_gallery_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = theme.background
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Debug Level Gallery (1–$totalLevels)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = theme.onBackground
                        )
                        Text(
                            text = "Tap any level to inspect & play immediately",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.secondaryInk
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = theme.onBackground)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    batches.forEachIndexed { idx, range ->
                        FilterChip(
                            selected = selectedBatchIdx == idx,
                            onClick = { selectedBatchIdx = idx },
                            label = { Text("${range.first}–${range.last}") }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                val list = previews
                if (list == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = theme.accent)
                            Spacer(Modifier.height(12.dp))
                            val r = batches[selectedBatchIdx.coerceIn(0, batches.lastIndex)]
                            Text("Generating Levels ${r.first}–${r.last}...", color = theme.secondaryInk)
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(list, key = { it.levelNumber }) { lvl ->
                            val tier = DifficultyTier.forLevel(lvl.levelNumber)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onJumpToLevel(lvl.levelNumber) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = theme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Lv ${lvl.levelNumber}${if (lvl.isBoss) " ★ BOSS" else ""} • ${lvl.shape.name} (${tier.label})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (lvl.isBoss) GameTheme.BossGold else theme.onBackground
                                        )
                                        Text(
                                            text = "${lvl.width}×${lvl.height} • ${lvl.arrows.size} arrows • InitFree=${lvl.initialFreeCount} • AvgFree=${"%.2f".format(lvl.averageFreeCount)} • Depth=${lvl.maxDependencyDepth}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = theme.secondaryInk
                                        )
                                    }
                                    Text(
                                        text = "${"%.1f".format(lvl.oneCellPercentage)}% 1c",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (lvl.oneCellPercentage <= 1.0) Color(0xFF2E7D32) else GameTheme.ErrorRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
