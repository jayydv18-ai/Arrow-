package com.yourname.arrowblast.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yourname.arrowblast.data.settings.GameTheme

/**
 * Custom vector-drawn intertwining snake-arrow emblem matching our launcher icon.
 */
@Composable
fun AppLogoMark(
    size: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.26f),
        color = Color(0xFFF5EBDD),
        shadowElevation = 6.dp
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .semantics { contentDescription = "Arrow Blast logo" }
        ) {
            val w = this.size.width
            val h = this.size.height
            val strokeW = w * 0.095f

            // Subtle corner grid dots
            val dotR = w * 0.025f
            val dotColor = Color(0xFFD6C3AD)
            for (gx in listOf(0.22f, 0.5f, 0.78f)) {
                for (gy in listOf(0.22f, 0.5f, 0.78f)) {
                    drawCircle(dotColor, radius = dotR, center = Offset(w * gx, h * gy))
                }
            }

            // Blue snake arrow sweeping up-right
            val bluePath = Path().apply {
                moveTo(w * 0.24f, h * 0.74f)
                lineTo(w * 0.24f, h * 0.48f)
                lineTo(w * 0.54f, h * 0.48f)
                lineTo(w * 0.54f, h * 0.26f)
                lineTo(w * 0.70f, h * 0.26f)
            }
            drawPath(
                bluePath,
                color = Color(0xFF1E88E5),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val blueHead = Path().apply {
                moveTo(w * 0.84f, h * 0.26f)
                lineTo(w * 0.65f, h * 0.14f)
                lineTo(w * 0.65f, h * 0.38f)
                close()
            }
            drawPath(blueHead, color = Color(0xFF1E88E5))

            // Warm Brown snake arrow sweeping right-up-left
            val brownPath = Path().apply {
                moveTo(w * 0.40f, h * 0.76f)
                lineTo(w * 0.76f, h * 0.76f)
                lineTo(w * 0.76f, h * 0.54f)
            }
            drawPath(
                brownPath,
                color = Color(0xFF6B4A2B),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val brownHead = Path().apply {
                moveTo(w * 0.76f, h * 0.40f)
                lineTo(w * 0.64f, h * 0.57f)
                lineTo(w * 0.88f, h * 0.57f)
                close()
            }
            drawPath(brownHead, color = Color(0xFF6B4A2B))

            // Crimson short snake pointing left at top-left
            val redPath = Path().apply {
                moveTo(w * 0.52f, h * 0.25f)
                lineTo(w * 0.30f, h * 0.25f)
            }
            drawPath(
                redPath,
                color = Color(0xFFE53935),
                style = Stroke(width = strokeW * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val redHead = Path().apply {
                moveTo(w * 0.16f, h * 0.25f)
                lineTo(w * 0.33f, h * 0.14f)
                lineTo(w * 0.33f, h * 0.36f)
                close()
            }
            drawPath(redHead, color = Color(0xFFE53935))
        }
    }
}

/**
 * Water-drop lives bar: 3 blue drops (#4DA3E8 filled, #E0CFAF empty).
 */
@Composable
fun WaterDropLivesRow(
    livesRemaining: Int,
    maxLives: Int = 3,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .testTag("lives_row")
            .semantics { contentDescription = "$livesRemaining of $maxLives lives remaining" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..maxLives) {
            val active = i <= livesRemaining
            Canvas(modifier = Modifier.size(22.dp)) {
                val w = size.width
                val h = size.height
                val dropColor = if (active) GameTheme.LifeBlue else GameTheme.LifeEmptyBeige
                val drop = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    cubicTo(w * 0.88f, h * 0.48f, w * 0.88f, h * 0.92f, w * 0.5f, h * 0.92f)
                    cubicTo(w * 0.12f, h * 0.92f, w * 0.12f, h * 0.48f, w * 0.5f, h * 0.08f)
                    close()
                }
                drawPath(drop, color = dropColor)
                if (active) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.55f),
                        radius = w * 0.1f,
                        center = Offset(w * 0.39f, h * 0.62f)
                    )
                }
            }
        }
    }
}

/**
 * Fake 3-second "Test ad" dialog displayed in DEBUG builds when UNITY_GAME_ID is still placeholder.
 */
@Composable
fun FakeTestAdDialog(
    secondsLeft: Int
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fake_test_ad_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2430))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = Color(0xFF4DA3E8).copy(alpha = 0.2f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Test Ad",
                            tint = Color(0xFF4DA3E8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Test Ad (Debug Mode)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF4DA3E8)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                CircularProgressIndicator(color = Color(0xFFFFB300))
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Rewarded video preview",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Reward unlocks in ${secondsLeft}s...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB8C1D1)
                )
            }
        }
    }
}
