package com.example.clubpoker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PokerColors {
    val DeepBg = Color(0xFF071310)
    val SurfaceDark = Color(0xFF0E211B)
    val SurfaceElevated = Color(0xFF153128)
    val FeltCenter = Color(0xFF125A43)
    val FeltEdge = Color(0xFF093225)
    val RailWood = Color(0xFF2B1D14)
    val Gold = Color(0xFFD9B25F)
    val GoldSoft = Color(0x44D9B25F)
    val OnGold = Color(0xFF1B1405)
    val EmeraldAction = Color(0xFF167A52)
    val CrimsonFold = Color(0xFFB22A30)
    val ErrorTint = Color(0xFFFFB4AB)
    val CallSlate = Color(0xFF2C5E8A)
    val TextPrimary = Color(0xFFF3F8F5)
    val TextMuted = Color(0xFF9BB8AC)
    val CardBg = Color(0xFFFAFAFA)
    val CardRed = Color(0xFFC62828)
    val CardBlack = Color(0xFF1A1C1E)
    val SignalGood = Color(0xFF34D399)
    val SignalFair = Color(0xFFFBBF24)
    val SignalPoor = Color(0xFFF87171)
}

private val ClubPokerDarkScheme = darkColorScheme(
    primary = PokerColors.Gold,
    onPrimary = PokerColors.OnGold,
    secondary = PokerColors.EmeraldAction,
    onSecondary = Color.White,
    background = PokerColors.DeepBg,
    onBackground = PokerColors.TextPrimary,
    surface = PokerColors.SurfaceDark,
    onSurface = PokerColors.TextPrimary,
    surfaceVariant = PokerColors.SurfaceElevated,
    onSurfaceVariant = PokerColors.TextMuted,
    error = PokerColors.CrimsonFold,
    onError = Color.White,
)

@Composable
fun ClubPokerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClubPokerDarkScheme,
        content = content,
    )
}
