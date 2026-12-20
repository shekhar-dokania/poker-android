package com.example.clubpoker.ui.history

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.clubpoker.ui.table.computeSeatRingGeometry
import com.example.clubpoker.ui.theme.PokerColors
import kotlin.math.abs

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
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wDp = maxWidth.value
        val hDp = maxHeight.value

        // Stadium felt geometry matching live PortraitPokerFelt
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = size.width * 0.065f
            val padY = size.height * 0.045f
            val ovalW = size.width - padX * 2f
            val ovalH = size.height - padY * 2f
            val corner = minOf(ovalW, ovalH) * 0.46f

            drawRoundRect(
                color = PokerColors.RailWood,
                topLeft = Offset(padX - 12f, padY - 12f),
                size = Size(ovalW + 24f, ovalH + 24f),
                cornerRadius = CornerRadius(corner + 12f, corner + 12f),
            )
            drawRoundRect(
                color = PokerColors.GoldSoft,
                topLeft = Offset(padX - 3f, padY - 3f),
                size = Size(ovalW + 6f, ovalH + 6f),
                cornerRadius = CornerRadius(corner + 3f, corner + 3f),
                style = Stroke(width = 2.5f),
            )
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(PokerColors.FeltCenter, PokerColors.FeltEdge),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = maxOf(ovalW, ovalH) * 0.65f,
                ),
                topLeft = Offset(padX, padY),
                size = Size(ovalW, ovalH),
                cornerRadius = CornerRadius(corner, corner),
            )
            val innerInset = 10f
            if (ovalW > innerInset * 3f && ovalH > innerInset * 3f) {
                drawRoundRect(
                    color = PokerColors.Gold.copy(alpha = 0.12f),
                    topLeft = Offset(padX + innerInset, padY + innerInset),
                    size = Size(ovalW - innerInset * 2f, ovalH - innerInset * 2f),
                    cornerRadius = CornerRadius((corner - innerInset).coerceAtLeast(8f)),
                    style = Stroke(width = 1f),
                )
            }
        }

        // Center Pot + Community Board + Rabbit Hunt (compact widths leaving clear margin from side seats)
        val isCompactPreview = hDp < 240f
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompactPreview) 3.dp else 5.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x99000000))
                    .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "POT ${frame.potTotal}",
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (isCompactPreview) 10.sp else 11.sp,
                )
            }

            val cardW = when {
                frame.hasBoardB && isCompactPreview -> 20.dp
                frame.hasBoardB -> 23.dp
                isCompactPreview -> 24.dp
                else -> 26.dp
            }
            val cardH = when {
                frame.hasBoardB && isCompactPreview -> 28.dp
                frame.hasBoardB -> 33.dp
                isCompactPreview -> 34.dp
                else -> 37.dp
            }
            val dealtCountA = frame.boardA.count { it != null }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (frame.hasBoardB) {
                    Text(
                        text = "R1",
                        color = PokerColors.Gold,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.width(14.dp),
                    )
                }
                for (i in 0 until 5) {
                    val card = frame.boardA.getOrNull(i)
                    val rabbit = if (card == null) frame.rabbitHunt.getOrNull(i - dealtCountA) else null
                    if (card != null) {
                        PlayingCardView(card = card, width = cardW, height = cardH, fourColorDeck = fourColorDeck)
                    } else if (rabbit != null) {
                        PlayingCardView(card = rabbit, width = cardW, height = cardH, dimmed = true, fourColorDeck = fourColorDeck)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(width = cardW, height = cardH)
                                .clip(RoundedCornerShape(5.dp))
                                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(5.dp)),
                        )
                    }
                }
            }

            if (frame.hasBoardB) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "R2",
                        color = PokerColors.Gold,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.width(14.dp),
                    )
                    for (i in 0 until 5) {
                        val card = frame.boardB.getOrNull(i)
                        if (card != null) {
                            PlayingCardView(card = card, width = cardW, height = cardH, fourColorDeck = fourColorDeck)
                        } else {
                            Spacer(modifier = Modifier.size(width = cardW, height = cardH))
                        }
                    }
                }
            }
        }

        val maxSeatIdx = (replay.participants.maxOfOrNull { it.seat } ?: 1).coerceAtLeast(1)
        val totalSlots = when {
            maxSeatIdx >= 6 -> 9
            maxSeatIdx >= 2 -> 6
            else -> 2
        }
        val heroSeatNum = replay.participants.firstOrNull { it.userId == heroUserId }?.seat ?: 0
        val geom = computeSeatRingGeometry(
            widthDp = wDp,
            heightDp = hDp,
            totalSeats = totalSlots,
            edgeMarginDp = 6f,
            bottomMarginDp = 6f,
            badgeWidthOverride = if (totalSlots >= 7) 60f else 72f,
            badgeHeightOverride = 60f,
        )
        val hasAnyWinner = frame.seats.values.any { it.wonAmount > 0L }

        geom.seats.forEach { pos ->
            val seatIdx = (pos.visualSlot + heroSeatNum) % totalSlots
            val st = frame.seats[seatIdx] ?: return@forEach
            val isActing = !hasAnyWinner && frame.actingSeat == seatIdx
            val isLeftSide = pos.centerX < geom.cx - geom.rx * 0.25f
            val isRightSide = pos.centerX > geom.cx + geom.rx * 0.25f
            val isTopSeat = pos.centerY < geom.cy - geom.ry * 0.45f
            val isSideMidSeat = geom.compact && abs(pos.centerY - geom.cy) < geom.ry * 0.35f

            val showHoleCards = st.holeCards.isNotEmpty() && (!st.folded || st.hasShowdownReveal)
            val isFourPlusCards = st.holeCards.size >= 4
            val holeCardW = when {
                isFourPlusCards && geom.compact -> 15.dp
                isFourPlusCards -> 17.dp
                geom.compact -> 18.dp
                else -> 21.dp
            }
            val holeCardH = when {
                isFourPlusCards && geom.compact -> 21.dp
                isFourPlusCards -> 24.dp
                geom.compact -> 25.dp
                else -> 30.dp
            }
            val avatarSize = if (geom.compact) 24.dp else 28.dp
            val nameplateMaxW = if (geom.compact) 62.dp else 82.dp

            // Anchor Avatar + Nameplate cleanly at (pos.centerX, pos.centerY) with zero downward shift
            Box(
                modifier = Modifier
                    .offset(x = pos.left.dp, y = pos.top.dp)
                    .size(width = geom.badgeWidth.dp, height = geom.badgeHeight.dp)
                    .alpha(if (st.folded) 0.45f else 1f),
                contentAlignment = Alignment.Center,
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        val participantAvatar = replay.participants.firstOrNull { it.seat == seatIdx }?.avatarId
                        PokerAvatarBadge(
                            avatarId = participantAvatar,
                            displayName = st.displayName,
                            size = avatarSize,
                            borderColor = if (st.wonAmount > 0L) PokerColors.Gold else if (isActing) PokerColors.SignalGood else null,
                        )
                        val nameplateOffsetX = when {
                            isLeftSide && !isSideMidSeat -> 4.dp
                            isRightSide && !isSideMidSeat -> (-4).dp
                            else -> 0.dp
                        }
                        Column(
                            modifier = Modifier
                                .offset(x = nameplateOffsetX)
                                .widthIn(min = 48.dp, max = nameplateMaxW)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xDD0B1C16))
                                .border(
                                    width = if (st.wonAmount > 0L || isActing) 1.5.dp else 1.dp,
                                    color = if (st.wonAmount > 0L) PokerColors.Gold else if (isActing) PokerColors.SignalGood else PokerColors.SurfaceElevated,
                                    shape = RoundedCornerShape(7.dp),
                                )
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(0.5.dp),
                        ) {
                            val tightStyle = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            Text(
                                text = st.displayName,
                                color = PokerColors.TextPrimary,
                                fontSize = if (geom.compact) 9.sp else 10.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = tightStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = st.stack.toString(),
                                color = PokerColors.Gold,
                                fontSize = if (geom.compact) 9.sp else 10.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                style = tightStyle,
                                maxLines = 1,
                            )
                        }
                    }
                    if (replay.dealerSeat == seatIdx) {
                        Box(
                            modifier = Modifier
                                .offset(x = 5.dp, y = (-3).dp)
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(1.dp, Color.Black, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "D",
                                color = Color.Black,
                                fontSize = 8.sp,
                                lineHeight = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (showHoleCards) {
                    val cardsOffsetX = when {
                        isSideMidSeat && isLeftSide -> (-6).dp
                        isSideMidSeat && isRightSide -> 6.dp
                        else -> 0.dp
                    }
                    val cardsOffsetY = -(holeCardH + 2.dp)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = cardsOffsetX, y = cardsOffsetY)
                            .wrapContentWidth(unbounded = true)
                            .zIndex(7f),
                        horizontalArrangement = Arrangement.spacedBy(if (isFourPlusCards) 1.dp else 2.dp),
                    ) {
                        st.holeCards.forEach { card ->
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

            // Floating Won / Action pill rendered OUTSIDE the dimmed seat Box at full opacity
            // and anchored on the avatar/nameplate seam so hole cards, stack, and board stay 100% clear.
            val pillAnchorY = pos.centerY - 4f
            if (st.wonAmount > 0L) {
                Box(
                    modifier = Modifier
                        .offset(x = (pos.centerX - 36f).dp, y = pillAnchorY.dp)
                        .width(72.dp)
                        .zIndex(10f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(PokerColors.EmeraldAction)
                            .border(1.dp, PokerColors.Gold, RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text("+${st.wonAmount}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                    }
                }
            } else if (!hasAnyWinner && st.actionLabel != null) {
                val badgeColor = when {
                    st.actionLabel.startsWith("FOLD") || st.actionLabel.startsWith("AUTO FOLD") -> PokerColors.CrimsonFold
                    st.actionLabel.startsWith("RAISE") || st.actionLabel.startsWith("BET") -> PokerColors.EmeraldAction
                    st.actionLabel.startsWith("CALL") -> PokerColors.CallSlate
                    else -> Color(0xFF475569)
                }
                Box(
                    modifier = Modifier
                        .offset(x = (pos.centerX - 44f).dp, y = pillAnchorY.dp)
                        .width(88.dp)
                        .zIndex(10f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(badgeColor)
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(st.actionLabel, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }

            if (st.streetBet > 0L && !hasAnyWinner) {
                val (betCx, betCy) = computeBetChipCenter(
                    pos = pos,
                    geom = geom,
                    heroInDock = false,
                    hasDualBoard = frame.hasBoardB,
                    isReplay = true,
                )
                Box(
                    modifier = Modifier
                        .offset(x = (betCx - 30f).dp, y = (betCy - 11f).dp)
                        .width(60.dp)
                        .zIndex(6f),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xD9071310))
                            .border(1.dp, PokerColors.Gold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Canvas(modifier = Modifier.size(10.dp)) {
                            val r = size.minDimension / 2f
                            drawCircle(color = PokerColors.Gold, radius = r)
                            drawCircle(color = Color.White, radius = r * 0.5f, style = Stroke(width = 1f))
                        }
                        Text("${st.streetBet}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
