package com.example.clubpoker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

    // Refined surface, border & accent tokens (Midnight Felt & Champagne Gold)
    val SheetBg = Color(0xFF0B1A15)
    val CardGradientTop = Color(0xFF132C24)
    val CardGradientBottom = Color(0xFF0C1E18)
    val BorderSubtle = Color(0x24FFFFFF)
    val BorderEmerald = Color(0x3834D399)
    val BorderGold = Color(0x66D9B25F)
    val GoldBright = Color(0xFFF3D58D)
    val SurfacePressed = Color(0xFF1A3A30)
}

private val ClubPokerTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.15.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.25.sp,
    ),
    labelSmall = TextStyle(
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.45.sp,
    ),
)

private val ClubPokerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
)

internal val ClubPokerDarkScheme = darkColorScheme(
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
    surfaceContainerLowest = PokerColors.DeepBg,
    surfaceContainerLow = PokerColors.SheetBg,
    surfaceContainer = PokerColors.SurfaceDark,
    surfaceContainerHigh = PokerColors.SurfaceElevated,
    surfaceContainerHighest = PokerColors.SurfacePressed,
    error = PokerColors.CrimsonFold,
    onError = Color.White,
)

@Composable
fun ClubPokerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClubPokerDarkScheme,
        typography = ClubPokerTypography,
        shapes = ClubPokerShapes,
        content = content,
    )
}
