package com.yourname.arrowblast.render

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yourname.arrowblast.data.settings.GameTheme
import com.yourname.arrowblast.game.generator.LevelPackRegistry
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class CelebrationStyle {
    RADIAL_BURST,
    WATERFALL_CASCADE,
    FIREWORKS_SPIRAL
}

private data class BurstParticle(
    val startX: Float,
    val startY: Float,
    val vx: Float,
    val vy: Float,
    val rotationDeg: Float,
    val size: Float,
    val color: Color,
    val isArrowShape: Boolean,
    val delayFraction: Float
)

@Composable
fun CelebrationOverlay(
    levelNumber: Int,
    shapeName: String,
    isBoss: Boolean,
    starsEarned: Int,
    elapsedSeconds: Int,
    mistakesCount: Int,
    iqScore: Int,
    streakCount: Int,
    style: CelebrationStyle,
    theme: GameTheme,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onHome: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    var showCard by remember { mutableStateOf(false) }
    var visibleStars by remember { mutableStateOf(0) }
    var animRadiusFactor by remember { mutableFloatStateOf(0f) }

    val particles = remember(levelNumber, style, isBoss, theme.id) {
        val rng = Random(levelNumber * 9973L + style.ordinal * 31L)
        val palette = if (isBoss) {
            listOf(Color(0xFFFFD54F), Color(0xFFFFB300), Color(0xFFFF6F00), Color(0xFFFFF8E1)) + theme.arrowPalette
        } else {
            theme.arrowPalette + listOf(GameTheme.HintGold)
        }
        val count = if (isBoss) 72 else 48
        List(count) { i ->
            val angle = when (style) {
                CelebrationStyle.RADIAL_BURST -> (i.toFloat() / count) * 2f * PI.toFloat() + rng.nextFloat() * 0.25f
                CelebrationStyle.WATERFALL_CASCADE -> PI.toFloat() * 0.5f + (rng.nextFloat() - 0.5f) * 0.7f
                CelebrationStyle.FIREWORKS_SPIRAL -> i * 0.45f
            }
            val speed = when (style) {
                CelebrationStyle.RADIAL_BURST -> 0.45f + rng.nextFloat() * 0.65f
                CelebrationStyle.WATERFALL_CASCADE -> 0.55f + rng.nextFloat() * 0.55f
                CelebrationStyle.FIREWORKS_SPIRAL -> 0.35f + (i.toFloat() / count) * 0.7f
            }
            val sx = when (style) {
                CelebrationStyle.WATERFALL_CASCADE -> 0.1f + rng.nextFloat() * 0.8f
                else -> 0.5f
            }
            val sy = when (style) {
                CelebrationStyle.WATERFALL_CASCADE -> -0.05f - rng.nextFloat() * 0.15f
                else -> 0.42f
            }
            BurstParticle(
                startX = sx,
                startY = sy,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                rotationDeg = Math.toDegrees(angle.toDouble()).toFloat(),
                size = 12f + rng.nextFloat() * 14f,
                color = palette[i % palette.size],
                isArrowShape = i % 3 != 0,
                delayFraction = if (style == CelebrationStyle.FIREWORKS_SPIRAL) (i.toFloat() / count) * 0.35f else 0f
            )
        }
    }

    LaunchedEffect(levelNumber) {
        progress.snapTo(0f)
        showCard = false
        visibleStars = 0
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing)
        ) {
            animRadiusFactor = value
            if (value >= 0.28f && !showCard) showCard = true
        }
        showCard = true
        for (s in 1..starsEarned.coerceIn(1, 3)) {
            delay(180)
            visibleStars = s
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tGlobal = animRadiusFactor
            val center = Offset(size.width * 0.5f, size.height * 0.42f)
            val maxDim = hypot(size.width, size.height)

            // Expanding golden shockwave ring
            if (tGlobal < 0.85f) {
                val ringAlpha = (1f - tGlobal / 0.85f).coerceIn(0f, 1f) * 0.65f
                drawCircle(
                    color = (if (isBoss) GameTheme.BossGold else theme.accent).copy(alpha = ringAlpha),
                    radius = tGlobal * maxDim * 0.42f,
                    center = center,
                    style = Stroke(width = (10f * (1f - tGlobal)).coerceAtLeast(2f))
                )
            }

            // Flying mini-arrows & confetti
            for (p in particles) {
                val localT = ((tGlobal - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
                if (localT <= 0f) continue
                val alpha = (1f - localT * 0.85f).coerceIn(0f, 1f)
                val gravity = if (style == CelebrationStyle.WATERFALL_CASCADE) 0.45f else 0.18f
                val px = size.width * p.startX + p.vx * size.width * 0.72f * localT
                val py = size.height * p.startY + p.vy * size.height * 0.62f * localT +
                    gravity * size.height * localT * localT

                if (p.isArrowShape) {
                    val arrowLen = p.size * 1.4f
                    val path = Path().apply {
                        moveTo(px - arrowLen * 0.5f, py)
                        lineTo(px + arrowLen * 0.35f, py)
                    }
                    rotate(degrees = p.rotationDeg, pivot = Offset(px, py)) {
                        drawPath(
                            path = path,
                            color = p.color.copy(alpha = alpha),
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        val head = Path().apply {
                            moveTo(px + arrowLen * 0.65f, py)
                            lineTo(px + arrowLen * 0.15f, py - p.size * 0.38f)
                            lineTo(px + arrowLen * 0.15f, py + p.size * 0.38f)
                            close()
                        }
                        drawPath(head, color = p.color.copy(alpha = alpha))
                    }
                } else {
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = p.size * 0.36f,
                        center = Offset(px, py)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showCard,
            enter = fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.86f)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isBoss) {
                        Surface(
                            color = GameTheme.BossGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = "Boss Crown",
                                    tint = GameTheme.BossGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "BOSS CLEARED!",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GameTheme.BossGold
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    Text(
                        text = "Level $levelNumber Cleared!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = theme.onBackground
                    )
                    Text(
                        text = shapeName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.secondaryInk
                    )

                    Spacer(Modifier.height(16.dp))

                    // Animated Stars
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 1..3) {
                            val lit = i <= visibleStars
                            Icon(
                                imageVector = if (lit) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = if (lit) "Earned star $i" else "Empty star $i",
                                tint = if (lit) GameTheme.HintGold else theme.secondaryInk.copy(alpha = 0.4f),
                                modifier = Modifier.size(if (i == 2) 52.dp else 44.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (streakCount >= 2) {
                        Surface(
                            color = GameTheme.HintGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = "Win streak",
                                    tint = Color(0xFFEF6C00),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "$streakCount Clean Streak!",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF6C00)
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    // Stats pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatBadge("Time", formatDuration(elapsedSeconds), theme)
                        StatBadge("Mistakes", mistakesCount.toString(), theme)
                        StatBadge("IQ", iqScore.toString(), theme)
                    }

                    Spacer(Modifier.height(22.dp))

                    val isCampaignComplete = levelNumber >= LevelPackRegistry.totalLevels()
                    Button(
                        onClick = onNextLevel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("celebration_next_level_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBoss) GameTheme.BossGold else theme.accent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (isCampaignComplete) "ALL 100 CLEARED • LEVELS" else "NEXT LEVEL",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = if (isCampaignComplete) "All levels" else "Next level"
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = onReplay,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("celebration_replay_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Replay", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Replay")
                        }
                        Spacer(Modifier.width(10.dp))
                        TextButton(
                            onClick = onHome,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("celebration_home_button")
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = "Home", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Home")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String, theme: GameTheme) {
    Surface(
        color = theme.surfaceVariant,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = theme.onBackground
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = theme.secondaryInk
            )
        }
    }
}

fun formatDuration(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(m, s)
}
