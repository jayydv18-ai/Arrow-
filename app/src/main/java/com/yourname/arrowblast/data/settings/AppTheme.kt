package com.yourname.arrowblast.data.settings

import androidx.compose.ui.graphics.Color

data class GameTheme(
    val id: String,
    val name: String,
    val unlockStars: Int,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val secondaryInk: Color,
    val accent: Color,
    val classicArrow: Color,
    val gridDot: Color,
    val boardCellTint: Color,
    val arrowPalette: List<Color>
) {
    companion object {
        val ErrorRed = Color(0xFFE53935)
        val HintGold = Color(0xFFFFB300)
        val LifeBlue = Color(0xFF4DA3E8)
        val LifeEmptyBeige = Color(0xFFE0CFAF)
        val BossGold = Color(0xFFD4A017)

        val WarmPaper = GameTheme(
            id = "warm_paper",
            name = "Warm Paper",
            unlockStars = 0,
            isDark = false,
            background = Color(0xFFF5EBDD),
            surface = Color(0xFFFFFBF5),
            surfaceVariant = Color(0xFFEBDCCB),
            onBackground = Color(0xFF2B2118),
            secondaryInk = Color(0xFF6F5E4D),
            accent = Color(0xFF6B4A2B),
            classicArrow = Color(0xFF4E341D),
            gridDot = Color(0xFFD6C3AD),
            boardCellTint = Color(0xFFEDE0CF),
            arrowPalette = listOf(
                Color(0xFF1E88E5), // Ocean Blue
                Color(0xFFE53935), // Crimson Red
                Color(0xFF43A047), // Leaf Green
                Color(0xFFFB8C00), // Amber Orange
                Color(0xFF8E24AA), // Plum Purple
                Color(0xFF00897B)  // Teal
            )
        )

        val MidnightDark = GameTheme(
            id = "midnight_dark",
            name = "Midnight Dark",
            unlockStars = 3,
            isDark = true,
            background = Color(0xFF12161F),
            surface = Color(0xFF1C2230),
            surfaceVariant = Color(0xFF273042),
            onBackground = Color(0xFFF3EFE8),
            secondaryInk = Color(0xFFAAB4C4),
            accent = Color(0xFF5CAEFF),
            classicArrow = Color(0xFFE5D7C3),
            gridDot = Color(0xFF333E52),
            boardCellTint = Color(0xFF1A202D),
            arrowPalette = listOf(
                Color(0xFF4FC3F7),
                Color(0xFFFF6B6B),
                Color(0xFF69F0AE),
                Color(0xFFFFB74D),
                Color(0xFFCE93D8),
                Color(0xFF4DB6AC)
            )
        )

        val PastelMint = GameTheme(
            id = "pastel_mint",
            name = "Pastel Mint",
            unlockStars = 10,
            isDark = false,
            background = Color(0xFFE7F5EF),
            surface = Color(0xFFF8FFFC),
            surfaceVariant = Color(0xFFD3ECE2),
            onBackground = Color(0xFF18362D),
            secondaryInk = Color(0xFF4B6D62),
            accent = Color(0xFF1F8A70),
            classicArrow = Color(0xFF145A49),
            gridDot = Color(0xFFB7DEC8),
            boardCellTint = Color(0xFFDCEEE6),
            arrowPalette = listOf(
                Color(0xFF26A69A),
                Color(0xFFFF7043),
                Color(0xFF42A5F5),
                Color(0xFFAB47BC),
                Color(0xFF66BB6A),
                Color(0xFFEC407A)
            )
        )

        val OceanBlue = GameTheme(
            id = "ocean_blue",
            name = "Ocean Blue",
            unlockStars = 20,
            isDark = false,
            background = Color(0xFFE6F1FB),
            surface = Color(0xFFF8FCFF),
            surfaceVariant = Color(0xFFD1E5F7),
            onBackground = Color(0xFF112942),
            secondaryInk = Color(0xFF4A6885),
            accent = Color(0xFF1565C0),
            classicArrow = Color(0xFF0E3E75),
            gridDot = Color(0xFFB3D1EC),
            boardCellTint = Color(0xFFD9E9F8),
            arrowPalette = listOf(
                Color(0xFF1565C0),
                Color(0xFF00ACC1),
                Color(0xFFFF7043),
                Color(0xFF2E7D32),
                Color(0xFF7E57C2),
                Color(0xFFD81B60)
            )
        )

        val ForestGreen = GameTheme(
            id = "forest_green",
            name = "Forest Green",
            unlockStars = 35,
            isDark = true,
            background = Color(0xFF132219),
            surface = Color(0xFF1B3024),
            surfaceVariant = Color(0xFF264232),
            onBackground = Color(0xFFEBF5EE),
            secondaryInk = Color(0xFFA0BFB0),
            accent = Color(0xFF6BCB77),
            classicArrow = Color(0xFFD2EAD7),
            gridDot = Color(0xFF31523E),
            boardCellTint = Color(0xFF182A20),
            arrowPalette = listOf(
                Color(0xFF6BCB77),
                Color(0xFFFFD166),
                Color(0xFF4ECDC4),
                Color(0xFFFF6B6B),
                Color(0xFFA8DADC),
                Color(0xFFC77DFF)
            )
        )

        val SunsetCoral = GameTheme(
            id = "sunset_coral",
            name = "Sunset Coral",
            unlockStars = 55,
            isDark = false,
            background = Color(0xFFFCEBE4),
            surface = Color(0xFFFFF8F5),
            surfaceVariant = Color(0xFFF7D5C8),
            onBackground = Color(0xFF3E1C16),
            secondaryInk = Color(0xFF7D5248),
            accent = Color(0xFFD94F3D),
            classicArrow = Color(0xFF8C281C),
            gridDot = Color(0xFFE7BFB0),
            boardCellTint = Color(0xFFF6DFD6),
            arrowPalette = listOf(
                Color(0xFFE65100),
                Color(0xFFD81B60),
                Color(0xFF5E35B1),
                Color(0xFF00897B),
                Color(0xFF1E88E5),
                Color(0xFFF4511E)
            )
        )

        val RoyalPurple = GameTheme(
            id = "royal_purple",
            name = "Royal Purple",
            unlockStars = 80,
            isDark = true,
            background = Color(0xFF1C1429),
            surface = Color(0xFF271D38),
            surfaceVariant = Color(0xFF35284B),
            onBackground = Color(0xFFF5ECFF),
            secondaryInk = Color(0xFFBAAAD4),
            accent = Color(0xFFB388FF),
            classicArrow = Color(0xFFE8DAFF),
            gridDot = Color(0xFF473763),
            boardCellTint = Color(0xFF221832),
            arrowPalette = listOf(
                Color(0xFFB388FF),
                Color(0xFFFF80AB),
                Color(0xFF80D8FF),
                Color(0xFFFFD180),
                Color(0xFF69F0AE),
                Color(0xFFEA80FC)
            )
        )

        val MonochromeInk = GameTheme(
            id = "monochrome_ink",
            name = "Monochrome Ink",
            unlockStars = 120,
            isDark = false,
            background = Color(0xFFF3F3F0),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE2E2DD),
            onBackground = Color(0xFF111111),
            secondaryInk = Color(0xFF5A5A56),
            accent = Color(0xFF1A1A1A),
            classicArrow = Color(0xFF1A1A1A),
            gridDot = Color(0xFFCCCCCC),
            boardCellTint = Color(0xFFEAEAE6),
            arrowPalette = listOf(
                Color(0xFF1E1E1E),
                Color(0xFF525252),
                Color(0xFF2F4F4F),
                Color(0xFF707070),
                Color(0xFF3B3B3B),
                Color(0xFF8C8C8C)
            )
        )

        val allThemes: List<GameTheme> = listOf(
            WarmPaper,
            MidnightDark,
            PastelMint,
            OceanBlue,
            ForestGreen,
            SunsetCoral,
            RoyalPurple,
            MonochromeInk
        )

        fun byId(id: String): GameTheme = allThemes.find { it.id == id } ?: WarmPaper
    }
}
