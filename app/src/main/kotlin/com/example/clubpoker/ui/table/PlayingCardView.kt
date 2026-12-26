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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.delay

private val FourColorClubs = Color(0xFF157A42)
private val FourColorDiamonds = Color(0xFF1560BD)
private val CasinoHeartsRed = Color(0xFFCF222E)
private val CasinoSpadesBlack = Color(0xFF161922)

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

internal enum class ProCardFaceStyle {
    AUTO,
    BOARD_CENTERED,
    HOLE_JUMBO,
}

internal data class ProCardFaceMetrics(
    val isCenteredTwoElement: Boolean,
    val cornerRadiusDp: Float,
    val padStartDp: Float,
    val padTopDp: Float,
    val padEndDp: Float,
    val padBottomDp: Float,
    val rankFontSp: Float,
    val rankLetterSpacingEm: Float,
    val indexSuitDp: Float,
    val indexGapDp: Float,
    val heroSuitDp: Float,
    val indexColumnWidthDp: Float,
)

internal fun computeProCardFaceMetrics(
    widthDp: Float,
    heightDp: Float,
    isTen: Boolean = false,
    style: ProCardFaceStyle = ProCardFaceStyle.AUTO,
): ProCardFaceMetrics {
    val w = widthDp.coerceAtLeast(16f)
    val h = heightDp.coerceAtLeast(22f)
    val cornerRadius = (w * 0.125f).coerceIn(4.5f, 10f)
    val useCentered = when (style) {
        ProCardFaceStyle.BOARD_CENTERED -> true
        ProCardFaceStyle.HOLE_JUMBO -> false
        ProCardFaceStyle.AUTO -> w < 56f
    }
    if (useCentered) {
        val baseRank = (w * 0.46f).coerceIn(10f, 24f)
        val suitSize = (w * 0.50f).coerceIn(9f, 25f)
        val padH = maxOf(1.5f, w * 0.04f)
        val padV = maxOf(1.5f, h * 0.05f)
        return ProCardFaceMetrics(
            isCenteredTwoElement = true,
            cornerRadiusDp = cornerRadius,
            padStartDp = padH,
            padTopDp = padV,
            padEndDp = padH,
            padBottomDp = padV,
            rankFontSp = if (isTen) baseRank * 0.84f else baseRank,
            rankLetterSpacingEm = if (isTen) -0.07f else -0.02f,
            indexSuitDp = suitSize,
            indexGapDp = (h * 0.06f).coerceIn(1.5f, 5.0f),
            heroSuitDp = 0f,
            indexColumnWidthDp = 0f,
        )
    }
    val baseRank = (w * 0.41f).coerceIn(16f, 38f)
    val rankSp = if (isTen) baseRank * 0.84f else baseRank
    val padStart = maxOf(4.0f, w * 0.095f)
    val padTop = maxOf(2.5f, h * 0.045f)
    val padEnd = padStart
    val padBottom = maxOf(6.0f, h * 0.125f)
    val indexColumnWidth = baseRank * 0.94f
    val rankBottomY = padTop + rankSp * 1.05f
    val availableH = maxOf(16f, h - padBottom - rankBottomY - 4f)
    val heroSuit = minOf((w * 0.50f).coerceIn(20f, 52f), availableH)
    return ProCardFaceMetrics(
        isCenteredTwoElement = false,
        cornerRadiusDp = cornerRadius,
        padStartDp = padStart,
        padTopDp = padTop,
        padEndDp = padEnd,
        padBottomDp = padBottom,
        rankFontSp = rankSp,
        rankLetterSpacingEm = if (isTen) -0.08f else -0.02f,
        indexSuitDp = 0f,
        indexGapDp = 0f,
        heroSuitDp = heroSuit,
        indexColumnWidthDp = indexColumnWidth,
    )
}

@Composable
internal fun ProPlayingCardFace(
    card: PokerCard,
    width: Dp,
    height: Dp,
    dimmed: Boolean,
    fourColorDeck: Boolean,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    style: ProCardFaceStyle = ProCardFaceStyle.AUTO,
) {
    val metrics = computeProCardFaceMetrics(
        widthDp = width.value,
        heightDp = height.value,
        isTen = card.rankText == "10",
        style = style,
    )
    val baseFg = if (fourColorDeck) {
        when (card.suitIndex) {
            0 -> FourColorClubs
            1 -> FourColorDiamonds
            2 -> CasinoHeartsRed
            else -> CasinoSpadesBlack
        }
    } else {
        if (card.isRed) CasinoHeartsRed else CasinoSpadesBlack
    }
    val fg = if (dimmed) baseFg.copy(alpha = 0.72f) else baseFg

    val bgBrush = if (dimmed) {
        Brush.verticalGradient(listOf(Color(0xFFD4D8DE), Color(0xFFC2C7CE)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFAFBFD), Color(0xFFEEF1F5)))
    }
    val shape = RoundedCornerShape(cornerRadius)
    val rankStyle = TextStyle(
        color = fg,
        fontSize = metrics.rankFontSp.sp,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = metrics.rankFontSp.sp,
        letterSpacing = metrics.rankLetterSpacingEm.em,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    Box(
        modifier = modifier
            .background(bgBrush)
            .border(1.dp, if (dimmed) Color(0x380F172A) else Color(0x280F172A), shape),
    ) {
        if (!dimmed) {
            // Whisper-subtle suit-colored bottom wash for effortless peripheral suit recognition
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1.0f to baseFg.copy(alpha = 0.055f),
                        ),
                    ),
            )
            // Crisp top specular highlight
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .padding(horizontal = cornerRadius * 0.5f)
                    .align(Alignment.TopCenter)
                    .background(Color.White.copy(alpha = 0.85f)),
            )
        }

        if (metrics.isCenteredTwoElement) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = metrics.padStartDp.dp,
                        vertical = metrics.padTopDp.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(metrics.indexGapDp.dp, Alignment.CenterVertically),
            ) {
                Text(
                    text = card.rankText,
                    style = rankStyle,
                    maxLines = 1,
                    softWrap = false,
                )
                SuitIcon(
                    suitIndex = card.suitIndex,
                    color = fg,
                    size = metrics.indexSuitDp.dp,
                )
            }
        } else {
            // Clean 2-element GGPoker/ClubGG Hero hole card: top-left bold rank + single centered lower suit
            Text(
                text = card.rankText,
                style = rankStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        start = metrics.padStartDp.dp,
                        top = metrics.padTopDp.dp,
                    ),
            )

            SuitIcon(
                suitIndex = card.suitIndex,
                color = fg,
                size = metrics.heroSuitDp.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = metrics.padBottomDp.dp),
            )
        }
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
    val cornerDp = computeProCardFaceMetrics(
        widthDp = width.value,
        heightDp = height.value,
        isTen = card?.rankText == "10",
    ).cornerRadiusDp.dp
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

    ProPlayingCardFace(
        card = card,
        width = width,
        height = height,
        dimmed = dimmed,
        fourColorDeck = fourColorDeck,
        cornerRadius = cornerDp,
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(if (dimmed) 2.dp else 5.dp, shape)
            .clip(shape),
    )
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
            // Clubs ♣ — sculpted casino trefoil + concave-flared stem
            0 -> {
                val r = w * 0.215f
                drawCircle(color = color, radius = r, center = Offset(w * 0.50f, h * 0.28f))
                drawCircle(color = color, radius = r, center = Offset(w * 0.275f, h * 0.55f))
                drawCircle(color = color, radius = r, center = Offset(w * 0.725f, h * 0.55f))
                drawCircle(color = color, radius = w * 0.15f, center = Offset(w * 0.50f, h * 0.50f))
                val stem = Path().apply {
                    moveTo(w * 0.46f, h * 0.56f)
                    lineTo(w * 0.54f, h * 0.56f)
                    quadraticTo(w * 0.56f, h * 0.80f, w * 0.67f, h * 0.93f)
                    lineTo(w * 0.33f, h * 0.93f)
                    quadraticTo(w * 0.44f, h * 0.80f, w * 0.46f, h * 0.56f)
                    close()
                }
                drawPath(path = stem, color = color)
            }
            // Diamonds ♦ — concave-waisted 4-facet casino diamond
            1 -> {
                val diamond = Path().apply {
                    moveTo(w * 0.50f, h * 0.05f)
                    quadraticTo(w * 0.63f, h * 0.33f, w * 0.88f, h * 0.50f)
                    quadraticTo(w * 0.63f, h * 0.67f, w * 0.50f, h * 0.95f)
                    quadraticTo(w * 0.37f, h * 0.67f, w * 0.12f, h * 0.50f)
                    quadraticTo(w * 0.37f, h * 0.33f, w * 0.50f, h * 0.05f)
                    close()
                }
                drawPath(path = diamond, color = color)
            }
            // Hearts ♥ — sculpted deep-cleft symmetrical heart
            2 -> {
                val heart = Path().apply {
                    moveTo(w * 0.50f, h * 0.92f)
                    cubicTo(w * 0.18f, h * 0.69f, w * 0.04f, h * 0.48f, w * 0.07f, h * 0.31f)
                    cubicTo(w * 0.09f, h * 0.12f, w * 0.27f, h * 0.06f, w * 0.41f, h * 0.15f)
                    cubicTo(w * 0.455f, h * 0.185f, w * 0.485f, h * 0.24f, w * 0.50f, h * 0.29f)
                    cubicTo(w * 0.515f, h * 0.24f, w * 0.545f, h * 0.185f, w * 0.59f, h * 0.15f)
                    cubicTo(w * 0.73f, h * 0.06f, w * 0.91f, h * 0.12f, w * 0.93f, h * 0.31f)
                    cubicTo(w * 0.96f, h * 0.48f, w * 0.82f, h * 0.69f, w * 0.50f, h * 0.92f)
                    close()
                }
                drawPath(path = heart, color = color)
            }
            // Spades ♠ — spear-tipped recurve spade + concave-flared stem
            else -> {
                val spade = Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    cubicTo(w * 0.83f, h * 0.30f, w * 0.95f, h * 0.49f, w * 0.92f, h * 0.65f)
                    cubicTo(w * 0.89f, h * 0.80f, w * 0.70f, h * 0.83f, w * 0.56f, h * 0.705f)
                    lineTo(w * 0.535f, h * 0.675f)
                    quadraticTo(w * 0.555f, h * 0.81f, w * 0.67f, h * 0.93f)
                    lineTo(w * 0.33f, h * 0.93f)
                    quadraticTo(w * 0.445f, h * 0.81f, w * 0.465f, h * 0.675f)
                    lineTo(w * 0.44f, h * 0.705f)
                    cubicTo(w * 0.30f, h * 0.83f, w * 0.11f, h * 0.80f, w * 0.08f, h * 0.65f)
                    cubicTo(w * 0.05f, h * 0.49f, w * 0.17f, h * 0.30f, w * 0.50f, h * 0.06f)
                    close()
                }
                drawPath(path = spade, color = color)
            }
        }
    }
}
