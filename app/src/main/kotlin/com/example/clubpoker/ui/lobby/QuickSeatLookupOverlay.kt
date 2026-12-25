package com.example.clubpoker.ui.lobby

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen animated casino-styled table lookup overlay shown while launching a fresh Quick Seat table.
 */
@Composable
fun QuickSeatLookupOverlay(
    variant: String,
    maxSeats: Int,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = 4_500L,
) {
    val seatCount = if (maxSeats >= 9) 9 else 6
    val displayVariant = when {
        variant.equals("plo5", ignoreCase = true) -> "PLO5"
        variant.equals("plo4", ignoreCase = true) -> "PLO4"
        variant.equals("roe", ignoreCase = true) -> "ROE"
        else -> "NLH"
    }
    val gameSummary = "$displayVariant • 10/20 • $seatCount-Max"

    var phase by remember { mutableIntStateOf(0) }
    var litSeats by remember { mutableIntStateOf(1) }

    LaunchedEffect(seatCount, durationMs) {
        phase = 0
        litSeats = 1
        val animFillMs = (durationMs - 650L).coerceAtLeast(3_350L)
        val steps = (seatCount - 1).coerceAtLeast(1)
        val stepMs = animFillMs / steps
        for (i in 2..seatCount) {
            delay(stepMs)
            litSeats = i
            if (i >= (seatCount / 2) + 1 && phase < 1) {
                phase = 1
            }
            if (i == seatCount) {
                phase = 2
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "qsLookup")
    val radarPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar",
    )
    val radarPhase2 by infinite.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar2",
    )
    val sweepAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep",
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow",
    )

    val statusText = when (phase) {
        0 -> "Finding an open table..."
        1 -> "Checking available seats..."
        else -> "Seat reserved — joining table"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        PokerColors.FeltCenter.copy(alpha = 0.82f),
                        PokerColors.SheetBg,
                        Color(0xFF040B09),
                    ),
                ),
            ),
    ) {
        // Subtle ambient suit watermarks
        Text(
            text = "♠",
            color = PokerColors.Gold.copy(alpha = 0.045f),
            fontSize = 110.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 18.dp, top = 48.dp),
        )
        Text(
            text = "♦",
            color = PokerColors.Gold.copy(alpha = 0.04f),
            fontSize = 96.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 24.dp, bottom = 84.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(modifier = Modifier.weight(1f))

            // Game & stakes badge
            PokerStatusPill(
                text = gameSummary,
                tone = PokerPillTone.GOLD,
                leadingDot = true,
            )

            Spacer(modifier = Modifier.height(34.dp))

            // Animated mini stadium-oval table with gold radar ripples & seat lock-in dots
            Box(
                modifier = Modifier.size(256.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    // Expanding radar rings
                    listOf(radarPhase % 1f, radarPhase2 % 1f).forEach { p ->
                        val r = 56.dp.toPx() + p * 68.dp.toPx()
                        val alpha = ((1f - p) * 0.42f).coerceIn(0f, 1f)
                        drawCircle(
                            color = PokerColors.Gold.copy(alpha = alpha),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.6.dp.toPx()),
                        )
                    }

                    // Mini stadium-oval table
                    val tableW = 148.dp.toPx()
                    val tableH = 196.dp.toPx()
                    val left = cx - tableW / 2f
                    val top = cy - tableH / 2f
                    val corner = tableW * 0.48f

                    // Outer rail shadow glow
                    drawRoundRect(
                        color = PokerColors.EmeraldAction.copy(alpha = 0.18f * glowPulse),
                        topLeft = Offset(left - 10.dp.toPx(), top - 10.dp.toPx()),
                        size = Size(tableW + 20.dp.toPx(), tableH + 20.dp.toPx()),
                        cornerRadius = CornerRadius(corner + 10.dp.toPx(), corner + 10.dp.toPx()),
                    )

                    // Wood rail
                    drawRoundRect(
                        color = PokerColors.RailWood,
                        topLeft = Offset(left - 6.dp.toPx(), top - 6.dp.toPx()),
                        size = Size(tableW + 12.dp.toPx(), tableH + 12.dp.toPx()),
                        cornerRadius = CornerRadius(corner + 6.dp.toPx(), corner + 6.dp.toPx()),
                    )

                    // Gold trim ring
                    drawRoundRect(
                        color = PokerColors.GoldSoft,
                        topLeft = Offset(left - 1.5.dp.toPx(), top - 1.5.dp.toPx()),
                        size = Size(tableW + 3.dp.toPx(), tableH + 3.dp.toPx()),
                        cornerRadius = CornerRadius(corner + 1.5.dp.toPx(), corner + 1.5.dp.toPx()),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )

                    // Emerald felt
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(PokerColors.FeltCenter, PokerColors.FeltEdge),
                            center = Offset(cx, cy),
                            radius = tableH * 0.58f,
                        ),
                        topLeft = Offset(left, top),
                        size = Size(tableW, tableH),
                        cornerRadius = CornerRadius(corner, corner),
                    )

                    // Orbiting radar scanner bead inside the table rim
                    val angleRad = (sweepAngle * PI / 180.0)
                    val beadX = cx + (tableW * 0.37f) * cos(angleRad).toFloat()
                    val beadY = cy + (tableH * 0.38f) * sin(angleRad).toFloat()
                    drawCircle(
                        color = PokerColors.Gold.copy(alpha = 0.25f),
                        radius = 12.dp.toPx(),
                        center = Offset(beadX, beadY),
                    )
                    drawCircle(
                        color = PokerColors.Gold,
                        radius = 3.5.dp.toPx(),
                        center = Offset(beadX, beadY),
                    )

                    // Center glowing diamond emblem
                    drawCircle(
                        color = (if (phase == 2) PokerColors.EmeraldAction else PokerColors.Gold).copy(alpha = 0.22f * glowPulse),
                        radius = 22.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = if (phase == 2) PokerColors.EmeraldAction else PokerColors.Gold,
                        radius = 18.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )

                    // Seat indicator nodes around the oval
                    val rx = tableW * 0.50f + 16.dp.toPx()
                    val ry = tableH * 0.48f + 14.dp.toPx()
                    for (i in 0 until seatCount) {
                        val theta = (PI / 2.0) + (2.0 * PI * i.toDouble() / seatCount.toDouble())
                        val sx = cx + rx * cos(theta).toFloat()
                        val sy = cy + ry * sin(theta).toFloat()
                        val isLit = i < litSeats
                        val isHero = i == 0
                        val nodeColor = when {
                            isHero && phase == 2 -> PokerColors.EmeraldAction
                            isHero -> PokerColors.Gold
                            isLit -> PokerColors.EmeraldAction
                            else -> Color(0x33FFFFFF)
                        }
                        if (isLit) {
                            drawCircle(
                                color = nodeColor.copy(alpha = 0.28f),
                                radius = (if (isHero) 12.dp else 10.dp).toPx(),
                                center = Offset(sx, sy),
                            )
                        }
                        drawCircle(
                            color = nodeColor,
                            radius = (if (isHero) 7.dp else 5.5.dp).toPx(),
                            center = Offset(sx, sy),
                        )
                        drawCircle(
                            color = Color(0xCC06130E),
                            radius = (if (isHero) 3.dp else 2.2.dp).toPx(),
                            center = Offset(sx, sy),
                        )
                    }
                }

                Text(
                    text = if (phase == 2) "✓" else "♠",
                    color = if (phase == 2) PokerColors.EmeraldAction else PokerColors.Gold,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Crossfading status line
            AnimatedContent(
                targetState = statusText,
                transitionSpec = {
                    fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                },
                label = "qsStatusText",
            ) { text ->
                Text(
                    text = text,
                    color = if (phase == 2) PokerColors.SignalGood else PokerColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Seating you with players at your stakes",
                color = PokerColors.TextMuted,
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.weight(1f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = PokerColors.SignalGood.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "Every hand is sealed before the flop",
                    color = PokerColors.TextMuted,
                    fontSize = 12.sp,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, PokerColors.BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PokerColors.TextMuted),
                modifier = Modifier
                    .width(156.dp)
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = "Cancel",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
