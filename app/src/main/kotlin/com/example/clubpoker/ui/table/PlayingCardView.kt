package com.example.clubpoker.ui.table

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.delay

private val FourColorClubs = Color(0xFF1B7A43)
private val FourColorDiamonds = Color(0xFF1565C0)

@Composable
fun AnimatedPlayingCard(
    card: PokerCard?,
    animKey: Any,
    modifier: Modifier = Modifier,
    width: Dp = 46.dp,
    height: Dp = 66.dp,
    dimmed: Boolean = false,
    fourColorDeck: Boolean = true,
    delayMs: Long = 0L,
    rotationDeg: Float = 0f,
    dramaticFlip: Boolean = false,
    flipDurationMs: Int = 460,
) {
    val progress = remember(animKey) { Animatable(0f) }
    LaunchedEffect(animKey) {
        if (delayMs > 0L) delay(delayMs)
        if (dramaticFlip) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = flipDurationMs,
                    easing = FastOutSlowInEasing,
                ),
            )
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }
    val p = progress.value
    if (dramaticFlip && card != null) {
        val rotY = (1f - p) * 180f
        val showFront = rotY <= 90f
        val pop = 1f + 0.08f * kotlin.math.sin(p * Math.PI).toFloat()
        PlayingCardView(
            card = if (showFront) card else null,
            width = width,
            height = height,
            dimmed = dimmed,
            fourColorDeck = fourColorDeck,
            modifier = modifier.graphicsLayer {
                cameraDistance = 12f * density
                rotationY = if (showFront) rotY else rotY - 180f
                scaleX = pop
                scaleY = pop
                rotationZ = rotationDeg * p
            },
        )
    } else {
        PlayingCardView(
            card = card,
            width = width,
            height = height,
            dimmed = dimmed,
            fourColorDeck = fourColorDeck,
            modifier = modifier.graphicsLayer {
                val s = 0.78f + (0.22f * p)
                scaleX = s
                scaleY = s
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * -14f
                rotationZ = rotationDeg * p
            },
        )
    }
}

/**
 * Pulsing face-down community card slot used while players are sweating the next turn or river card.
 */
@Composable
fun SweatCardBackSlot(
    width: Dp,
    height: Dp,
    isRiver: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "sweatSlot")
    val pulseScale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRiver) 580 else 760, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sweatScale",
    )
    val glowColor by transition.animateColor(
        initialValue = PokerColors.Gold,
        targetValue = if (isRiver) Color(0xFFE5534B) else Color(0xFFFFE599),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRiver) 580 else 760, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sweatGlow",
    )
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .shadow(if (isRiver) 9.dp else 6.dp, shape, ambientColor = glowColor, spotColor = glowColor)
            .border(1.8.dp, glowColor, shape),
    ) {
        PlayingCardView(card = null, width = width, height = height)
    }
}

@Composable
fun RoyalNavyCardBack(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    compact: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val crPx = cornerRadius.toPx()
        val margin = (if (compact) 1.8.dp else 3.0.dp).toPx()
        val inset = margin + (if (compact) 1.8.dp else 3.0.dp).toPx()

        // Classic ivory/cream casino card outer margin
        drawRoundRect(
            color = Color(0xFFF5F0E4),
            cornerRadius = CornerRadius(crPx, crPx),
        )

        // Royal Navy vertical/diagonal gradient body
        val innerW = (w - margin * 2f).coerceAtLeast(1f)
        val innerH = (h - margin * 2f).coerceAtLeast(1f)
        val innerCr = (crPx - 2.dp.toPx()).coerceAtLeast(2f)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1F3E7A), Color(0xFF142A57), Color(0xFF0C1A3A)),
                start = Offset(margin, margin),
                end = Offset(w - margin, h - margin),
            ),
            topLeft = Offset(margin, margin),
            size = androidx.compose.ui.geometry.Size(innerW, innerH),
            cornerRadius = CornerRadius(innerCr, innerCr),
        )

        // Subtle gold filigree inner frame
        if (w > inset * 2.2f && h > inset * 2.2f) {
            val frameCr = (crPx - 4.dp.toPx()).coerceAtLeast(1.5f)
            drawRoundRect(
                color = PokerColors.Gold.copy(alpha = 0.75f),
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(w - inset * 2f, h - inset * 2f),
                cornerRadius = CornerRadius(frameCr, frameCr),
                style = Stroke(width = (if (compact) 0.8.dp else 1.1.dp).toPx()),
            )
        }

        // Center ornate gold diamond medallion
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.20f
        val outerDiamond = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.78f, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.78f, cy)
            close()
        }
        drawPath(
            path = outerDiamond,
            color = PokerColors.Gold.copy(alpha = 0.85f),
            style = Stroke(width = (if (compact) 1.0.dp else 1.4.dp).toPx()),
        )
        val innerR = r * 0.56f
        val innerDiamond = Path().apply {
            moveTo(cx, cy - innerR)
            lineTo(cx + innerR * 0.78f, cy)
            lineTo(cx, cy + innerR)
            lineTo(cx - innerR * 0.78f, cy)
            close()
        }
        drawPath(
            path = innerDiamond,
            color = PokerColors.Gold.copy(alpha = 0.78f),
        )

        // Outer subtle gold trim stroke
        drawRoundRect(
            color = PokerColors.Gold.copy(alpha = 0.65f),
            cornerRadius = CornerRadius(crPx, crPx),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

@Composable
fun PlayingCardView(
    card: PokerCard?,
    modifier: Modifier = Modifier,
    width: Dp = 46.dp,
    height: Dp = 66.dp,
    dimmed: Boolean = false,
    fourColorDeck: Boolean = true,
) {
    val cornerDp = if (width <= 26.dp) 5.dp else 8.dp
    val shape = RoundedCornerShape(cornerDp)
    if (card == null) {
        RoyalNavyCardBack(
            cornerRadius = cornerDp,
            compact = width <= 30.dp,
            modifier = modifier
                .width(width)
                .height(height)
                .shadow(if (width <= 30.dp) 2.dp else 3.dp, shape)
                .clip(shape),
        )
        return
    }

    val fg = if (fourColorDeck) {
        when (card.suitIndex) {
            0 -> FourColorClubs
            1 -> FourColorDiamonds
            2 -> PokerColors.CardRed
            else -> PokerColors.CardBlack
        }
    } else {
        if (card.isRed) PokerColors.CardRed else PokerColors.CardBlack
    }

    val bgBrush = if (dimmed) {
        Brush.verticalGradient(listOf(Color(0xFFDCDCDC), Color(0xFFC8C8C8)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF2F3F5)))
    }

    val rankFont = when {
        width >= 52.dp -> 18.sp
        width >= 34.dp -> 14.sp
        width >= 25.dp -> 11.sp
        else -> 10.sp
    }
    val suitDp = when {
        width >= 52.dp -> 20.dp
        width >= 34.dp -> 15.dp
        width >= 25.dp -> 11.dp
        else -> 9.dp
    }
    val padH = if (width >= 34.dp) 4.dp else 1.5.dp
    val padV = if (width >= 34.dp) 3.dp else 1.5.dp

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(if (dimmed) 2.dp else 5.dp, shape)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, if (dimmed) Color(0x33000000) else Color(0x28000000), shape)
            .padding(horizontal = padH, vertical = padV),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = card.rankText,
                color = fg,
                fontSize = rankFont,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = rankFont,
                maxLines = 1,
            )
            SuitIcon(
                suitIndex = card.suitIndex,
                color = fg,
                size = suitDp,
            )
        }
    }
}

/**
 * Vector-drawn poker suit symbol so suit color ALWAYS matches the rank color exactly
 * (never overridden by Android/Samsung color emoji font glyphs).
 *
 * `suitIndex`: `0 = Clubs`, `1 = Diamonds`, `2 = Hearts`, `3 = Spades`.
 */
@Composable
fun SuitIcon(
    suitIndex: Int,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        when (suitIndex) {
            // Clubs ♣
            0 -> {
                val r = w * 0.22f
                drawCircle(color = color, radius = r, center = Offset(w * 0.50f, h * 0.29f))
                drawCircle(color = color, radius = r, center = Offset(w * 0.27f, h * 0.56f))
                drawCircle(color = color, radius = r, center = Offset(w * 0.73f, h * 0.56f))
                drawCircle(color = color, radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.50f))
                val stem = Path().apply {
                    moveTo(w * 0.44f, h * 0.58f)
                    lineTo(w * 0.56f, h * 0.58f)
                    lineTo(w * 0.65f, h * 0.94f)
                    lineTo(w * 0.35f, h * 0.94f)
                    close()
                }
                drawPath(path = stem, color = color)
            }
            // Diamonds ♦
            1 -> {
                val diamond = Path().apply {
                    moveTo(w * 0.50f, h * 0.05f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.50f, h * 0.95f)
                    lineTo(w * 0.12f, h * 0.50f)
                    close()
                }
                drawPath(path = diamond, color = color)
            }
            // Hearts ♥
            2 -> {
                val heart = Path().apply {
                    moveTo(w * 0.50f, h * 0.92f)
                    cubicTo(w * 0.16f, h * 0.68f, w * 0.04f, h * 0.46f, w * 0.06f, h * 0.30f)
                    cubicTo(w * 0.08f, h * 0.11f, w * 0.28f, h * 0.05f, w * 0.42f, h * 0.16f)
                    cubicTo(w * 0.46f, h * 0.20f, w * 0.49f, h * 0.25f, w * 0.50f, h * 0.29f)
                    cubicTo(w * 0.51f, h * 0.25f, w * 0.54f, h * 0.20f, w * 0.58f, h * 0.16f)
                    cubicTo(w * 0.72f, h * 0.05f, w * 0.92f, h * 0.11f, w * 0.94f, h * 0.30f)
                    cubicTo(w * 0.96f, h * 0.46f, w * 0.84f, h * 0.68f, w * 0.50f, h * 0.92f)
                    close()
                }
                drawPath(path = heart, color = color)
            }
            // Spades ♠
            else -> {
                val spade = Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    cubicTo(w * 0.84f, h * 0.30f, w * 0.95f, h * 0.48f, w * 0.92f, h * 0.64f)
                    cubicTo(w * 0.89f, h * 0.79f, w * 0.70f, h * 0.83f, w * 0.56f, h * 0.71f)
                    lineTo(w * 0.53f, h * 0.68f)
                    lineTo(w * 0.65f, h * 0.94f)
                    lineTo(w * 0.35f, h * 0.94f)
                    lineTo(w * 0.47f, h * 0.68f)
                    lineTo(w * 0.44f, h * 0.71f)
                    cubicTo(w * 0.30f, h * 0.83f, w * 0.11f, h * 0.79f, w * 0.08f, h * 0.64f)
                    cubicTo(w * 0.05f, h * 0.48f, w * 0.16f, h * 0.30f, w * 0.50f, h * 0.06f)
                    close()
                }
                drawPath(path = spade, color = color)
            }
        }
    }
}
