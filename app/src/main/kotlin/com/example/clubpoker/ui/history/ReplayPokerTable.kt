package com.example.clubpoker.ui.history

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.ui.common.PokerAvatarBadge
import com.example.clubpoker.ui.table.PlayingCardView
import com.example.clubpoker.ui.table.computeBetChipCenter
import com.example.clubpoker.ui.table.drawCasinoChipDisc
import com.example.clubpoker.ui.table.computeSeatRingGeometry
import com.example.clubpoker.ui.table.formatChipAmount
import com.example.clubpoker.ui.table.computeTableChipThresholds
import com.example.clubpoker.ui.table.isOversizedAllIn
import com.example.clubpoker.ui.table.pokerBetChipColor
import com.example.clubpoker.ui.theme.PokerColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal data class ReplayBlindSeats(
    val sbSeat: Int?,
    val bbSeat: Int?,
    val straddleSeat: Int?,
)

internal fun computeReplayBlindSeats(replay: HandReplayView): ReplayBlindSeats {
    val sb = replay.timeline.firstOrNull { it.kind == "post_sb" }?.seat
    val bb = replay.timeline.firstOrNull { it.kind == "post_bb" }?.seat
    val str = replay.timeline.firstOrNull { it.kind == "straddle" }?.seat
    return ReplayBlindSeats(sbSeat = sb, bbSeat = bb, straddleSeat = str)
}

internal data class ReplaySeatState(
    val seat: Int,
    val displayName: String,
    val userId: Long?,
    val stack: Long,
    val streetBet: Long,
    val folded: Boolean,
    val hasShowdownReveal: Boolean = false,
    val holeCards: List<PokerCard?>,
    val actionLabel: String?,
    val wonAmount: Long,
    val showdownCategory: String?,
)

internal data class ReplayFrame(
    val streetLabel: String,
    val caption: String,
    val potTotal: Long,
    val boardA: List<PokerCard?>,
    val boardB: List<PokerCard?>,
    val rabbitHunt: List<PokerCard>,
    val seats: Map<Int, ReplaySeatState>,
    val actingSeat: Int?,
) {
    val hasBoardB: Boolean get() = boardB.any { it != null }
}

internal fun placeBoardCardsByStreet(
    slots: MutableList<PokerCard?>,
    street: String,
    cards: List<PokerCard>,
) {
    val startIdx = when (street.trim().lowercase()) {
        "flop" -> 0
        "turn" -> 3
        "river" -> 4
        else -> -1
    }
    if (startIdx >= 0) {
        cards.forEachIndexed { offset, card ->
            val idx = startIdx + offset
            if (idx in 0 until 5) {
                slots[idx] = card
            }
        }
    } else {
        for (card in cards) {
            val nextEmpty = slots.indexOfFirst { it == null }
            if (nextEmpty in 0 until 5) {
                slots[nextEmpty] = card
            }
        }
    }
}

internal fun computeReplayFrame(replay: HandReplayView, stepCount: Int): ReplayFrame {
    val seats = mutableMapOf<Int, ReplaySeatState>()
    replay.participants.forEach { p ->
        val cards = p.holeCards.map { raw -> raw?.takeIf { it in 0..51 }?.let { PokerCard(it) } }
        seats[p.seat] = ReplaySeatState(
            seat = p.seat,
            displayName = p.displayName.ifBlank { "Seat ${p.seat + 1}" },
            userId = p.userId,
            stack = p.startingStack,
            streetBet = 0L,
            folded = false,
            hasShowdownReveal = p.revealedMask != 0,
            holeCards = cards,
            actionLabel = null,
            wonAmount = 0L,
            showdownCategory = null,
        )
    }

    var potTotal = 0L
    val boardA = MutableList<PokerCard?>(5) { null }
    val boardB = MutableList<PokerCard?>(5) { null }
    val rabbitHunt = mutableListOf<PokerCard>()
    var currentStreet = "Preflop"
    var caption = "Hand Dealt"
    var actingSeat: Int? = null
    val isDualBoard = !replay.boardB.isNullOrEmpty()

    val limit = stepCount.coerceIn(0, replay.timeline.size)
    for (idx in 0 until limit) {
        val ev = replay.timeline[idx]
        if (ev.street.isNotBlank() && ev.street != currentStreet) {
            currentStreet = ev.street
            seats.keys.toList().forEach { k ->
                seats[k]?.let { seats[k] = it.copy(streetBet = 0L, actionLabel = null) }
            }
        }
        actingSeat = ev.seat
        val seatNum = ev.seat
        val cur = seatNum?.let { seats[it] }

        when (ev.kind) {
            "post_sb", "post_bb", "post_ante", "straddle", "bomb_ante", "bet", "call" -> {
                if (cur != null) {
                    val paid = ev.amount.coerceAtMost(cur.stack)
                    potTotal += paid
                    seats[seatNum] = cur.copy(
                        stack = (cur.stack - paid).coerceAtLeast(0L),
                        streetBet = cur.streetBet + paid,
                        actionLabel = ev.label,
                    )
                    caption = "${cur.displayName}: ${ev.label}"
                }
            }
            "raise_to" -> {
                if (cur != null) {
                    val delta = (ev.amount - cur.streetBet).coerceAtLeast(0L).coerceAtMost(cur.stack)
                    potTotal += delta
                    seats[seatNum] = cur.copy(
                        stack = (cur.stack - delta).coerceAtLeast(0L),
                        streetBet = cur.streetBet + delta,
                        actionLabel = ev.label,
                    )
                    caption = "${cur.displayName}: ${ev.label}"
                }
            }
            "check" -> {
                if (cur != null) {
                    seats[seatNum] = cur.copy(actionLabel = ev.label)
                    caption = "${cur.displayName}: ${ev.label}"
                }
            }
            "fold" -> {
                if (cur != null) {
                    seats[seatNum] = cur.copy(folded = true, actionLabel = ev.label)
                    caption = "${cur.displayName}: ${ev.label}"
                }
            }
            "board_dealt" -> {
                val dealt = ev.cards.filter { it in 0..51 }.map { PokerCard(it) }
                if (ev.boardIndex == 1) {
                    placeBoardCardsByStreet(boardB, ev.street, dealt)
                    caption = "Run 2 ${ev.street} dealt"
                } else {
                    placeBoardCardsByStreet(boardA, ev.street, dealt)
                    caption = if (isDualBoard) "Run 1 ${ev.street} dealt" else "${ev.street} dealt"
                }
                seats.keys.toList().forEach { k ->
                    seats[k]?.let { seats[k] = it.copy(streetBet = 0L, actionLabel = null) }
                }
            }
            "showdown" -> {
                seats.keys.toList().forEach { k ->
                    seats[k]?.let { seats[k] = it.copy(streetBet = 0L, actionLabel = null) }
                }
                if (cur != null) {
                    seats[seatNum]?.let { latest ->
                        seats[seatNum] = latest.copy(
                            hasShowdownReveal = true,
                            showdownCategory = ev.category ?: ev.label,
                        )
                    }
                    caption = "${cur.displayName}: ${ev.category ?: ev.label}"
                }
            }
            "pot_award" -> {
                seats.keys.toList().forEach { k ->
                    seats[k]?.let { seats[k] = it.copy(streetBet = 0L, actionLabel = null) }
                }
                if (cur != null) {
                    seats[seatNum]?.let { latest ->
                        seats[seatNum] = latest.copy(
                            stack = latest.stack + ev.amount,
                            wonAmount = latest.wonAmount + ev.amount,
                            actionLabel = null,
                        )
                    }
                    potTotal = (potTotal - ev.amount).coerceAtLeast(0L)
                    caption = "${cur.displayName} won ${ev.amount}"
                }
            }
            "rabbit_hunt" -> {
                rabbitHunt.clear()
                rabbitHunt.addAll(ev.cards.filter { it in 0..51 }.map { PokerCard(it) })
                caption = "Rabbit Hunt revealed"
            }
        }
    }

    return ReplayFrame(
        streetLabel = currentStreet,
        caption = caption,
        potTotal = potTotal,
        boardA = boardA,
        boardB = boardB,
        rabbitHunt = rabbitHunt,
        seats = seats,
        actingSeat = actingSeat,
    )
}

@Composable
internal fun ReplayPokerTable(
    replay: HandReplayView,
    frame: ReplayFrame,
    heroUserId: Long,
    fourColorDeck: Boolean,
    displayInBigBlinds: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wDp = maxWidth.value
        val hDp = maxHeight.value
        val isCompactPreview = hDp < 270f
        val maxSeatIdx = (replay.participants.maxOfOrNull { it.seat } ?: 1).coerceAtLeast(1)
        val totalSlots = when {
            maxSeatIdx >= 6 -> 9
            maxSeatIdx >= 2 -> 6
            else -> 2
        }
        val heroSeatNum = replay.participants.firstOrNull { it.userId == heroUserId }?.seat ?: 0
        val geom = if (!isCompactPreview) {
            computeSeatRingGeometry(
                widthDp = wDp,
                heightDp = hDp,
                totalSeats = totalSlots,
                edgeMarginDp = 12f,
                bottomMarginDp = if (totalSlots >= 7) 18f else 16f,
            )
        } else {
            computeSeatRingGeometry(
                widthDp = wDp,
                heightDp = hDp,
                totalSeats = totalSlots,
                edgeMarginDp = 6f,
                bottomMarginDp = 6f,
                badgeWidthOverride = if (totalSlots >= 7) 60f else 72f,
                badgeHeightOverride = 60f,
            )
        }
        val hasAnyWinner = frame.seats.values.any { it.wonAmount > 0L }
        val winCardsA = remember(hasAnyWinner, replay.winningCards) {
            if (hasAnyWinner) replay.winningCards.toSet() else emptySet()
        }
        val winCardsB = remember(hasAnyWinner, replay.winningCardsB) {
            if (hasAnyWinner) replay.winningCardsB.toSet() else emptySet()
        }
        val winCardsAll = remember(winCardsA, winCardsB) { winCardsA + winCardsB }
        val blindSeats = remember(replay) { computeReplayBlindSeats(replay) }
        val participantsBySeat = remember(replay.participants) {
            replay.participants.associateBy { it.seat }
        }
        val effectiveBb = replay.bigBlind.coerceAtLeast(1L)

        // Smooth acting spotlight cone pointing at the active seat (matching live TableScreen)
        val activeActorPos = if (!hasAnyWinner && frame.actingSeat != null) {
            val visualSlot = (frame.actingSeat - heroSeatNum + totalSlots * 4) % totalSlots
            geom.seats.firstOrNull { it.visualSlot == visualSlot }
        } else {
            null
        }
        val hasSpotlightTarget = activeActorPos != null
        val targetAngleRad = if (activeActorPos != null) {
            atan2(
                (activeActorPos.centerY - geom.cy).toDouble(),
                (activeActorPos.centerX - geom.cx).toDouble(),
            ).toFloat()
        } else {
            0f
        }
        var unwrappedSpotlightAngle by remember { mutableFloatStateOf(targetAngleRad) }
        LaunchedEffect(targetAngleRad, hasSpotlightTarget) {
            if (hasSpotlightTarget) {
                var delta = targetAngleRad - unwrappedSpotlightAngle
                while (delta > PI.toFloat()) delta -= (2.0 * PI).toFloat()
                while (delta < -PI.toFloat()) delta += (2.0 * PI).toFloat()
                unwrappedSpotlightAngle += delta
            }
        }
        val animatedSpotlightAngle by animateFloatAsState(
            targetValue = unwrappedSpotlightAngle,
            animationSpec = tween(durationMillis = 320),
            label = "replaySpotlightAngle",
        )
        val spotlightAlpha by animateFloatAsState(
            targetValue = if (hasSpotlightTarget) 1f else 0f,
            animationSpec = tween(durationMillis = 220),
            label = "replaySpotlightAlpha",
        )
        val spotlightColor = Color(0xFFF5D782)

        // Stadium felt geometry + wood rail + gold trim + acting spotlight cone matching live TableScreen
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = size.width * when {
                isCompactPreview -> 0.065f
                geom.compact -> 0.105f
                else -> 0.145f
            }
            val padTop = size.height * when {
                isCompactPreview -> 0.045f
                geom.compact -> 0.085f
                else -> 0.115f
            }
            val padBottom = size.height * when {
                isCompactPreview -> 0.045f
                geom.compact -> 0.125f
                else -> 0.165f
            }
            val ovalW = (size.width - padX * 2f).coerceAtLeast(20f)
            val ovalH = (size.height - padTop - padBottom).coerceAtLeast(20f)
            val corner = minOf(ovalW, ovalH) * (if (isCompactPreview) 0.44f else 0.42f)
            val railPx = 7.dp.toPx()
            val trimPx = 2.dp.toPx()
            val trimStrokePx = 1.5.dp.toPx()
            val insetPx = 11.dp.toPx()
            val feltCenterY = padTop + ovalH / 2f

            // Outer wood rail
            drawRoundRect(
                color = PokerColors.RailWood,
                topLeft = Offset(padX - railPx, padTop - railPx),
                size = Size(ovalW + railPx * 2f, ovalH + railPx * 2f),
                cornerRadius = CornerRadius(corner + railPx, corner + railPx),
            )
            // Gold trim
            drawRoundRect(
                color = PokerColors.BorderGold.copy(alpha = 0.72f),
                topLeft = Offset(padX - trimPx, padTop - trimPx),
                size = Size(ovalW + trimPx * 2f, ovalH + trimPx * 2f),
                cornerRadius = CornerRadius(corner + trimPx, corner + trimPx),
                style = Stroke(width = trimStrokePx),
            )
            // Radial felt fill
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(PokerColors.FeltCenter, PokerColors.FeltEdge),
                    center = Offset(size.width / 2f, feltCenterY),
                    radius = maxOf(ovalW, ovalH) * 0.65f,
                ),
                topLeft = Offset(padX, padTop),
                size = Size(ovalW, ovalH),
                cornerRadius = CornerRadius(corner, corner),
            )
            // Inner casino betting line ring
            if (ovalW > insetPx * 3f && ovalH > insetPx * 3f) {
                drawRoundRect(
                    color = PokerColors.Gold.copy(alpha = 0.12f),
                    topLeft = Offset(padX + insetPx, padTop + insetPx),
                    size = Size(ovalW - insetPx * 2f, ovalH - insetPx * 2f),
                    cornerRadius = CornerRadius((corner - insetPx).coerceAtLeast(10f)),
                    style = Stroke(width = 1.5f),
                )
            }
            // Rotating casino spotlight cone pointing toward the acting player
            if (spotlightAlpha > 0.01f && ovalW > 20f && ovalH > 20f) {
                val feltClip = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = padX,
                            top = padTop,
                            right = padX + ovalW,
                            bottom = padTop + ovalH,
                            cornerRadius = CornerRadius(corner, corner),
                        ),
                    )
                }
                clipPath(feltClip) {
                    val cx = size.width / 2f
                    val cy = feltCenterY
                    val spread = 0.38f
                    val reach = hypot(ovalW, ovalH) * 0.62f
                    val leftPt = Offset(
                        cx + cos(animatedSpotlightAngle - spread) * reach,
                        cy + sin(animatedSpotlightAngle - spread) * reach,
                    )
                    val rightPt = Offset(
                        cx + cos(animatedSpotlightAngle + spread) * reach,
                        cy + sin(animatedSpotlightAngle + spread) * reach,
                    )
                    val endPt = Offset(
                        cx + cos(animatedSpotlightAngle) * reach,
                        cy + sin(animatedSpotlightAngle) * reach,
                    )
                    val conePath = Path().apply {
                        moveTo(cx, cy)
                        lineTo(leftPt.x, leftPt.y)
                        lineTo(rightPt.x, rightPt.y)
                        close()
                    }
                    drawPath(
                        path = conePath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                spotlightColor.copy(alpha = 0.03f * spotlightAlpha),
                                spotlightColor.copy(alpha = 0.24f * spotlightAlpha),
                            ),
                            start = Offset(cx, cy),
                            end = endPt,
                        ),
                    )
                    val poolCenter = Offset(
                        cx + cos(animatedSpotlightAngle) * ovalW * 0.43f,
                        cy + sin(animatedSpotlightAngle) * ovalH * 0.43f,
                    )
                    val poolRadius = (if (geom.compact) 48f else 62f) * density
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                spotlightColor.copy(alpha = 0.26f * spotlightAlpha),
                                Color.Transparent,
                            ),
                            center = poolCenter,
                            radius = poolRadius,
                        ),
                        radius = poolRadius,
                        center = poolCenter,
                    )
                }
            }
        }

        // Center Pot + Community Board + Winning-Combo Highlights + Rabbit Hunt Pill
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = if (!isCompactPreview) (-8).dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompactPreview) 3.dp else if (frame.hasBoardB) 5.dp else 7.dp),
        ) {
            if (frame.potTotal > 0L || frame.boardA.any { it != null }) {
                Box(
                    modifier = Modifier
                        .shadow(
                            elevation = if (isCompactPreview) 2.dp else 6.dp,
                            shape = RoundedCornerShape(999.dp),
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xB806120F))
                        .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(999.dp))
                        .padding(
                            horizontal = if (isCompactPreview) 9.dp else 14.dp,
                            vertical = if (isCompactPreview) 2.dp else 4.dp,
                        ),
                ) {
                    Text(
                        text = "POT ${formatChipAmount(frame.potTotal, effectiveBb, displayInBigBlinds)}",
                        color = PokerColors.GoldBright,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = when {
                            isCompactPreview -> 10.sp
                            frame.hasBoardB -> 12.5.sp
                            else -> 14.sp
                        },
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                }
            }

            val tightFullArena = geom.compact || wDp < 375f
            val cardW = when {
                frame.hasBoardB && isCompactPreview -> 20.dp
                frame.hasBoardB && tightFullArena -> 26.dp
                frame.hasBoardB -> 31.dp
                isCompactPreview -> 24.dp
                tightFullArena -> 32.dp
                else -> 38.dp
            }
            val cardH = when {
                frame.hasBoardB && isCompactPreview -> 28.dp
                frame.hasBoardB && tightFullArena -> 37.dp
                frame.hasBoardB -> 44.dp
                isCompactPreview -> 34.dp
                tightFullArena -> 46.dp
                else -> 54.dp
            }
            val cardCorner = if (cardW <= 26.dp) 5.dp else 8.dp
            val boardCardSpacing = when {
                isCompactPreview -> 2.dp
                frame.hasBoardB && tightFullArena -> 3.dp
                else -> 4.dp
            }
            val dealtCountA = frame.boardA.count { it != null }
            val hasWinComboA = winCardsA.isNotEmpty()

            Row(
                horizontalArrangement = Arrangement.spacedBy(boardCardSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (frame.hasBoardB) {
                    Text(
                        text = "R1",
                        color = PokerColors.GoldBright,
                        fontSize = if (isCompactPreview) 8.5.sp else 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.width(if (isCompactPreview) 14.dp else 15.dp),
                    )
                }
                for (i in 0 until 5) {
                    val card = frame.boardA.getOrNull(i)
                    val rabbit = if (card == null) frame.rabbitHunt.getOrNull(i - dealtCountA) else null
                    if (card != null) {
                        val inCombo = hasWinComboA && card.raw in winCardsA
                        val comboDimmed = hasWinComboA && !inCombo
                        Box(
                            modifier = Modifier
                                .offset(y = if (inCombo) (-4).dp else 0.dp)
                                .alpha(if (comboDimmed) 0.42f else 1f)
                                .then(
                                    if (inCombo) {
                                        Modifier.border(1.5.dp, PokerColors.GoldBright, RoundedCornerShape(cardCorner))
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            PlayingCardView(card = card, width = cardW, height = cardH, fourColorDeck = fourColorDeck)
                        }
                    } else if (rabbit != null) {
                        PlayingCardView(card = rabbit, width = cardW, height = cardH, dimmed = true, fourColorDeck = fourColorDeck)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(width = cardW, height = cardH)
                                .clip(RoundedCornerShape(cardCorner))
                                .border(1.dp, PokerColors.BorderSubtle, RoundedCornerShape(cardCorner)),
                        )
                    }
                }
            }

            if (frame.hasBoardB) {
                val hasWinComboB = winCardsB.isNotEmpty()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(boardCardSpacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "R2",
                        color = PokerColors.GoldBright,
                        fontSize = if (isCompactPreview) 8.5.sp else 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.width(if (isCompactPreview) 14.dp else 15.dp),
                    )
                    for (i in 0 until 5) {
                        val card = frame.boardB.getOrNull(i)
                        if (card != null) {
                            val inCombo = hasWinComboB && card.raw in winCardsB
                            val comboDimmed = hasWinComboB && !inCombo
                            Box(
                                modifier = Modifier
                                    .offset(y = if (inCombo) (-4).dp else 0.dp)
                                    .alpha(if (comboDimmed) 0.42f else 1f)
                                    .then(
                                        if (inCombo) {
                                            Modifier.border(1.5.dp, PokerColors.GoldBright, RoundedCornerShape(cardCorner))
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                PlayingCardView(card = card, width = cardW, height = cardH, fourColorDeck = fourColorDeck)
                            }
                        } else {
                            Spacer(modifier = Modifier.size(width = cardW, height = cardH))
                        }
                    }
                }
            }

            if (frame.rabbitHunt.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "RABBIT HUNT",
                        color = PokerColors.Gold,
                        fontSize = if (isCompactPreview) 8.5.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        geom.seats.forEach { pos ->
            val seatIdx = (pos.visualSlot + heroSeatNum) % totalSlots
            val st = frame.seats[seatIdx] ?: return@forEach
            val isHeroSeat = st.userId != null && st.userId == heroUserId && heroUserId > 0L
            val isActing = !hasAnyWinner && frame.actingSeat == seatIdx
            val isLeftSide = pos.centerX < geom.cx - geom.rx * 0.25f
            val isRightSide = pos.centerX > geom.cx + geom.rx * 0.25f
            val isSideMidSeat = geom.compact && abs(pos.centerY - geom.cy) < geom.ry * 0.35f

            val showHoleCards = st.holeCards.isNotEmpty() && (!st.folded || st.hasShowdownReveal)
            val isFourPlusCards = st.holeCards.size >= 4
            val holeCardW = when {
                isCompactPreview && isFourPlusCards && geom.compact -> 15.dp
                isCompactPreview && isFourPlusCards -> 17.dp
                isCompactPreview && geom.compact -> 18.dp
                isCompactPreview -> 21.dp
                isFourPlusCards && geom.compact -> 16.dp
                isFourPlusCards -> 19.dp
                geom.compact -> 20.dp
                else -> 24.dp
            }
            val holeCardH = when {
                isCompactPreview && isFourPlusCards && geom.compact -> 21.dp
                isCompactPreview && isFourPlusCards -> 24.dp
                isCompactPreview && geom.compact -> 25.dp
                isCompactPreview -> 30.dp
                isFourPlusCards && geom.compact -> 23.dp
                isFourPlusCards -> 27.dp
                geom.compact -> 28.dp
                else -> 34.dp
            }
            val holeCardCorner = if (holeCardW <= 26.dp) 5.dp else 8.dp
            val avatarSize = when {
                isCompactPreview && geom.compact -> 22.dp
                isCompactPreview -> 26.dp
                geom.compact -> 38.dp
                else -> 46.dp
            }
            val dealerSize = when {
                isCompactPreview -> 15.dp
                geom.compact -> 18.dp
                else -> 20.dp
            }
            val nameplateMinW = when {
                isCompactPreview -> 48.dp
                geom.compact -> 56.dp
                else -> 64.dp
            }
            val nameplateMaxW = when {
                isCompactPreview && geom.compact -> 62.dp
                isCompactPreview -> 78.dp
                geom.compact -> 76.dp
                else -> 86.dp
            }
            val seatScale by animateFloatAsState(
                targetValue = if (isActing) 1.05f else 1f,
                animationSpec = tween(durationMillis = 180),
                label = "replaySeatScale_$seatIdx",
            )
            val blindLabel = when {
                blindSeats.straddleSeat == seatIdx -> "STR"
                blindSeats.sbSeat == seatIdx -> "SB"
                blindSeats.bbSeat == seatIdx -> "BB"
                else -> null
            }

            // Anchor Avatar + Nameplate cleanly at (pos.centerX, pos.centerY) matching live SeatBadge
            Box(
                modifier = Modifier
                    .offset(x = pos.left.dp, y = pos.top.dp)
                    .size(width = geom.badgeWidth.dp, height = geom.badgeHeight.dp)
                    .scale(seatScale)
                    .alpha(if (st.folded) 0.48f else 1f)
                    .zIndex(if (isActing) 8f else 1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(avatarSize)
                            .drawBehind {
                                if (isActing) {
                                    val haloRadius = maxOf(1f, (avatarSize + 24.dp).toPx() / 2f)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                PokerColors.SignalGood.copy(alpha = 0.42f),
                                                Color.Transparent,
                                            ),
                                            center = center,
                                            radius = haloRadius,
                                        ),
                                        radius = haloRadius,
                                        center = center,
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isActing) {
                            Canvas(modifier = Modifier.size(avatarSize + 4.dp)) {
                                drawCircle(
                                    color = PokerColors.SignalGood,
                                    style = Stroke(width = 3.dp.toPx()),
                                )
                            }
                        }
                        val avatarBorder = when {
                            isActing -> Color.Transparent
                            st.wonAmount > 0L -> PokerColors.Gold
                            isHeroSeat -> PokerColors.EmeraldAction
                            st.folded -> Color(0x55666666)
                            else -> Color(0x99FFFFFF)
                        }
                        PokerAvatarBadge(
                            avatarId = participantsBySeat[seatIdx]?.avatarId,
                            displayName = st.displayName,
                            fallbackText = st.displayName.take(2).uppercase().ifBlank { "P${seatIdx + 1}" },
                            size = avatarSize,
                            borderColor = avatarBorder,
                            borderWidth = if (isActing) 0.dp else 2.dp,
                            bgFallback = if (st.folded) Color(0x88181818) else PokerColors.SurfaceElevated,
                            initialColor = if (st.folded) PokerColors.TextMuted else PokerColors.TextPrimary,
                        )
                        if (replay.dealerSeat == seatIdx) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .offset(x = if (isCompactPreview) 6.dp else 9.dp)
                                    .size(dealerSize)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFAF8F2))
                                    .border(1.5.dp, PokerColors.Gold, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "D",
                                    color = Color(0xFF1A1304),
                                    style = TextStyle(
                                        fontSize = if (isCompactPreview) 8.sp else if (geom.compact) 9.sp else 10.sp,
                                        lineHeight = if (isCompactPreview) 8.sp else if (geom.compact) 9.sp else 10.sp,
                                        fontWeight = FontWeight.Black,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                        if (blindLabel != null) {
                            val blindBg = when (blindLabel) {
                                "STR" -> Color(0xFF7C3AED)
                                "SB" -> Color(0xFF1D6FA5)
                                else -> Color(0xFFD97706)
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .offset(x = if (isCompactPreview) (-7).dp else (-10).dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(blindBg)
                                    .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = if (isCompactPreview) 3.dp else 4.dp, vertical = 1.5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = blindLabel,
                                    color = Color.White,
                                    style = TextStyle(
                                        fontSize = if (isCompactPreview) 7.sp else if (geom.compact) 8.sp else 9.sp,
                                        lineHeight = if (isCompactPreview) 7.sp else if (geom.compact) 8.sp else 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    val nameplateOffsetX = when {
                        isLeftSide -> (-4).dp
                        isRightSide -> 4.dp
                        else -> 0.dp
                    }
                    Column(
                        modifier = Modifier
                            .wrapContentWidth(unbounded = true)
                            .widthIn(min = nameplateMinW, max = nameplateMaxW)
                            .offset(x = nameplateOffsetX, y = (-4).dp)
                            .then(
                                if (isActing) {
                                    Modifier.shadow(
                                        elevation = 6.dp,
                                        shape = RoundedCornerShape(8.dp),
                                        ambientColor = PokerColors.SignalGood,
                                        spotColor = PokerColors.SignalGood,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isActing) Color(0xF00A1813) else Color(0xE60A1813))
                            .then(
                                if (isActing) {
                                    Modifier.background(PokerColors.SignalGood.copy(alpha = 0.14f))
                                } else {
                                    Modifier
                                },
                            )
                            .border(
                                width = if (st.wonAmount > 0L || isActing) 1.5.dp else 1.dp,
                                color = when {
                                    st.wonAmount > 0L -> PokerColors.GoldBright
                                    isActing -> PokerColors.SignalGood
                                    else -> PokerColors.BorderSubtle
                                },
                                shape = RoundedCornerShape(8.dp),
                            )
                            .padding(
                                horizontal = if (isCompactPreview || geom.compact) 5.dp else 7.dp,
                                vertical = if (isCompactPreview || geom.compact) 2.dp else 3.dp,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        val tightStyle = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                        Text(
                            text = st.displayName,
                            color = PokerColors.TextPrimary,
                            fontSize = if (isCompactPreview) 9.sp else if (geom.compact) 10.sp else 11.sp,
                            lineHeight = if (isCompactPreview) 10.sp else 12.sp,
                            fontWeight = FontWeight.Medium,
                            style = tightStyle,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatChipAmount(st.stack, effectiveBb, displayInBigBlinds),
                            color = if (st.wonAmount > 0L) PokerColors.SignalGood else PokerColors.GoldBright,
                            fontSize = if (isCompactPreview) 9.sp else if (geom.compact) 10.sp else 11.5.sp,
                            lineHeight = if (isCompactPreview) 10.sp else 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = tightStyle.copy(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                    }
                }

                if (showHoleCards) {
                    val cardsOffsetX = when {
                        isSideMidSeat && isLeftSide -> (-6).dp
                        isSideMidSeat && isRightSide -> 6.dp
                        else -> 0.dp
                    }
                    val cardsOffsetY = -(holeCardH + if (isCompactPreview) 2.dp else 4.dp)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = cardsOffsetX, y = cardsOffsetY)
                            .wrapContentWidth(unbounded = true)
                            .zIndex(7f),
                        horizontalArrangement = Arrangement.spacedBy(if (isFourPlusCards) 1.dp else 2.dp),
                    ) {
                        st.holeCards.forEach { card ->
                            val isWinHole = hasAnyWinner && st.wonAmount > 0L && card != null && card.raw in winCardsAll
                            Box(
                                modifier = Modifier
                                    .offset(y = if (isWinHole) (-3).dp else 0.dp)
                                    .then(
                                        if (isWinHole) {
                                            Modifier.border(1.5.dp, PokerColors.Gold, RoundedCornerShape(holeCardCorner))
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                PlayingCardView(
                                    card = card,
                                    width = holeCardW,
                                    height = holeCardH,
                                    fourColorDeck = fourColorDeck,
                                )
                            }
                        }
                    }
                }
            }

            // Floating Won / Action pill rendered OUTSIDE the dimmed seat Box at full opacity
            // and anchored on the avatar/nameplate seam so hole cards, stack, and board stay 100% clear.
            val pillAnchorY = pos.centerY + if (isCompactPreview) -4f else 2f
            if (st.wonAmount > 0L) {
                val wonText = "+${formatChipAmount(st.wonAmount, effectiveBb, displayInBigBlinds)}"
                Box(
                    modifier = Modifier
                        .offset(x = (pos.centerX - 42f).dp, y = pillAnchorY.dp)
                        .width(84.dp)
                        .zIndex(10f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(PokerColors.EmeraldAction)
                            .border(1.dp, PokerColors.GoldBright, RoundedCornerShape(999.dp))
                            .padding(horizontal = 7.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = wonText,
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            } else if (!hasAnyWinner && st.actionLabel != null) {
                val badgeColor = when {
                    st.actionLabel.startsWith("FOLD") || st.actionLabel.startsWith("AUTO FOLD") -> PokerColors.CrimsonFold
                    st.actionLabel.startsWith("RAISE") || st.actionLabel.startsWith("BET") || st.actionLabel.startsWith("ALL") -> PokerColors.EmeraldAction
                    st.actionLabel.startsWith("CALL") -> PokerColors.CallSlate
                    else -> Color(0xFF334155)
                }
                Box(
                    modifier = Modifier
                        .offset(x = (pos.centerX - 46f).dp, y = pillAnchorY.dp)
                        .width(92.dp)
                        .zIndex(10f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(badgeColor)
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = st.actionLabel,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            if (st.streetBet > 0L && !hasAnyWinner) {
                val (betCx, betCy) = computeBetChipCenter(
                    pos = pos,
                    geom = geom,
                    heroInDock = false,
                    hasDualBoard = frame.hasBoardB,
                    isReplay = isCompactPreview,
                )
                Box(
                    modifier = Modifier
                        .offset(x = (betCx - 38f).dp, y = (betCy - 11f).dp)
                        .width(76.dp)
                        .zIndex(6f),
                    contentAlignment = Alignment.Center,
                ) {
                    val replayPriorPot = if (frame.potTotal > 0L) (frame.potTotal - st.streetBet).coerceAtLeast(effectiveBb) else 0L
                    val isSeatAllIn = (st.actionLabel?.startsWith("ALL") == true) || st.stack == 0L
                    ReplayCasinoBetChipPill(
                        amount = st.streetBet,
                        bigBlind = effectiveBb,
                        displayInBigBlinds = displayInBigBlinds,
                        compact = isCompactPreview,
                        isOversizedAllIn = isOversizedAllIn(
                            amount = st.streetBet,
                            potTotal = replayPriorPot,
                            bigBlind = effectiveBb,
                            isAllIn = isSeatAllIn,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplayCasinoBetChipPill(
    amount: Long,
    bigBlind: Long,
    displayInBigBlinds: Boolean,
    compact: Boolean,
    isOversizedAllIn: Boolean = false,
) {
    val chipColor = pokerBetChipColor(amount, bigBlind, isOversizedAllIn = isOversizedAllIn)
    val stacked = amount >= computeTableChipThresholds(bigBlind).crimsonMin
    val chipHeight = if (compact) 12.dp else 15.dp
    val chipWidth = if (stacked) (if (compact) 15.dp else 18.dp) else chipHeight

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xD9071310))
            .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(999.dp))
            .padding(start = 4.dp, end = 7.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(modifier = Modifier.size(width = chipWidth, height = chipHeight)) {
            val r = size.height / 2f
            val chipRadius = (r - 0.5.dp.toPx()).coerceAtLeast(1f)
            if (stacked) {
                drawCasinoChipDisc(center = Offset(r, r), radius = chipRadius, chipColor = chipColor)
                drawCasinoChipDisc(center = Offset(r + 3.dp.toPx(), r), radius = chipRadius, chipColor = chipColor)
            } else {
                drawCasinoChipDisc(center = Offset(r, r), radius = chipRadius, chipColor = chipColor)
            }
        }
        Text(
            text = formatChipAmount(amount, bigBlind, displayInBigBlinds),
            color = Color.White,
            fontSize = if (compact) 9.5.sp else 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
        )
    }
}
