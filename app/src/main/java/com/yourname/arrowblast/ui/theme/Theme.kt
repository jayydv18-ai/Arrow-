package com.yourname.arrowblast.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yourname.arrowblast.data.settings.GameTheme

val ArrowBlastShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun ArrowBlastTheme(
    gameTheme: GameTheme = GameTheme.WarmPaper,
    content: @Composable () -> Unit
) {
    val colorScheme = if (gameTheme.isDark) {
        darkColorScheme(
            primary = gameTheme.accent,
            onPrimary = Color.Black,
            secondary = gameTheme.arrowPalette.firstOrNull() ?: gameTheme.accent,
            onSecondary = Color.Black,
            background = gameTheme.background,
            onBackground = gameTheme.onBackground,
            surface = gameTheme.surface,
            onSurface = gameTheme.onBackground,
            surfaceVariant = gameTheme.surfaceVariant,
            onSurfaceVariant = gameTheme.secondaryInk,
            error = GameTheme.ErrorRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = gameTheme.accent,
            onPrimary = Color.White,
            secondary = gameTheme.arrowPalette.firstOrNull() ?: gameTheme.accent,
            onSecondary = Color.White,
            background = gameTheme.background,
            onBackground = gameTheme.onBackground,
            surface = gameTheme.surface,
            onSurface = gameTheme.onBackground,
            surfaceVariant = gameTheme.surfaceVariant,
            onSurfaceVariant = gameTheme.secondaryInk,
            error = GameTheme.ErrorRed,
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ArrowBlastTypography,
        shapes = ArrowBlastShapes,
        content = content
    )
}
