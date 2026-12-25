package com.example.clubpoker.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.zIndex
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private val PeekFourColorClubs = Color(0xFF1B7A43)
private val PeekFourColorDiamonds = Color(0xFF1565C0)

internal enum class PeelCorner {
    BOTTOM_RIGHT,
    BOTTOM_LEFT,
}

/**
 * Pure helper mapping finger drag displacement `(dragX, dragY)` to peel progress in `0f..1f`.
 * Upward drag lifts the bottom edge; horizontal drag also contributes so diagonal corner peels
 * feel natural with one thumb.
 */
internal fun computePeelProgress(
    dragX: Float,
    dragY: Float,
    cardHeightPx: Float,
): Float {
    if (cardHeightPx <= 1f) return 0f
    val upward = (-dragY).coerceAtLeast(0f)
    val lateral = abs(dragX) * 0.55f
    val effective = upward + lateral
    return (effective / (cardHeightPx * 1.15f)).coerceIn(0f, 1f)
}

/**
 * Determines which corner lifts based on horizontal drag direction (defaults to bottom-right for
 * natural right-thumb lifting, switches to bottom-left when dragging up-and-right).
 */
internal fun resolvePeelCorner(dragX: Float): PeelCorner =
    if (dragX > 18f) PeelCorner.BOTTOM_LEFT else PeelCorner.BOTTOM_RIGHT

internal const val QUICK_TAP_MAX_DURATION_MS = 260L
internal const val DOUBLE_TAP_MAX_INTERVAL_MS = 400L

/**
 * Pure helper: returns true when a pointer down→up sequence is short enough and stayed within
 * [maxTravelThresholdPx] to count as a quick tap rather than a hold-to-peek or drag.
 */
internal fun isQuickTap(
    durationMs: Long,
    maxTravelPx: Float,
    maxTravelThresholdPx: Float,
): Boolean = durationMs in 0L..QUICK_TAP_MAX_DURATION_MS &&
    maxTravelThresholdPx > 0f &&
    maxTravelPx >= 0f &&
    maxTravelPx <= maxTravelThresholdPx

/**
 * Pure helper: returns true when a second quick tap completes within [maxIntervalMs] of the first.
 */
internal fun isDoubleTapWithinWindow(
    previousTapReleaseMs: Long,
    currentTapReleaseMs: Long,
    maxIntervalMs: Long = DOUBLE_TAP_MAX_INTERVAL_MS,
): Boolean = previousTapReleaseMs > 0L &&
    currentTapReleaseMs >= previousTapReleaseMs &&
    (currentTapReleaseMs - previousTapReleaseMs) <= maxIntervalMs

/**
 * Pure helper: returns true when a release velocity & upward-dominant drag on the hole cards
 * counts as an intentional flick-to-fold (muck), while keeping diagonal/slow corner peels safe.
 */
internal fun isCardMuckFlick(
    dx: Float,
    dy: Float,
    upwardVelocityPxPerSec: Float,
    velocityThresholdPxPerSec: Float,
    minUpwardDistancePx: Float,
): Boolean {
    val upward = -dy
    return velocityThresholdPxPerSec > 0f &&
        minUpwardDistancePx > 0f &&
        upward >= minUpwardDistancePx &&
        upward >= abs(dx) * 1.1f &&
        upwardVelocityPxPerSec >= velocityThresholdPxPerSec
}

enum class FoldStyle {
    BUTTON_TAP,
    GENTLE_SLIDE,
    ANGLED_FLICK,
    POWER_WHIP,
}

data class FoldGestureKinematics(
    val style: FoldStyle,
    val intensity: Float,
    val angleNorm: Float,
    val exitDurationMs: Int,
    val feltDurationMs: Int,
) {
    companion object {
        fun buttonTap(): FoldGestureKinematics = FoldGestureKinematics(
            style = FoldStyle.BUTTON_TAP,
            intensity = 0.15f,
            angleNorm = 0f,
            exitDurationMs = 150,
            feltDurationMs = 370,
        )

        fun defaultSubtle(): FoldGestureKinematics = FoldGestureKinematics(
            style = FoldStyle.GENTLE_SLIDE,
            intensity = 0.22f,
            angleNorm = 0f,
            exitDurationMs = 155,
            feltDurationMs = 380,
        )
    }
}

internal fun classifyFoldGesture(
    dxDp: Float,
    dyDp: Float,
    vxDpPerSec: Float,
    vyDpPerSec: Float,
    fromButton: Boolean = false,
): FoldGestureKinematics {
    if (fromButton) return FoldGestureKinematics.buttonTap()
    val upwardSpeed = (-vyDpPerSec).coerceAtLeast(0f)
    val speed = hypot(vxDpPerSec.toDouble(), upwardSpeed.toDouble()).toFloat()
    val rawLat = if (upwardSpeed >= 220f) {
        vxDpPerSec / max(upwardSpeed, 180f)
    } else {
        dxDp / max(-dyDp, 40f)
    }
    val angleNorm = (rawLat / 0.85f).coerceIn(-1f, 1f)
    val intensity = ((speed - 180f) / 1820f).coerceIn(0.08f, 1f)
    val style = when {
        intensity >= 0.72f -> FoldStyle.POWER_WHIP
        intensity >= 0.30f || (abs(angleNorm) >= 0.28f && speed >= 340f) -> FoldStyle.ANGLED_FLICK
        else -> FoldStyle.GENTLE_SLIDE
    }
    val exitDurationMs = (165f - intensity * 55f).roundToInt().coerceIn(110, 165)
    val feltDurationMs = (410f - intensity * 120f).roundToInt().coerceIn(290, 410)
    return FoldGestureKinematics(
        style = style,
        intensity = intensity,
        angleNorm = angleNorm,
        exitDurationMs = exitDurationMs,
        feltDurationMs = feltDurationMs,
    )
}

internal fun resolveFoldFeedbackCue(kinematics: FoldGestureKinematics): PokerCue =
    if (kinematics.style == FoldStyle.POWER_WHIP ||
        (kinematics.style == FoldStyle.ANGLED_FLICK && kinematics.intensity >= 0.52f)
    ) {
        PokerCue.FOLD_WHIP
    } else {
        PokerCue.FOLD_MUCK
    }

enum class ChipMotionStyle {
    SMOOTH_SLIDE,
    PLACED_PUSH,
    ARCED_TOSS,
    CHIP_SPLASH,
}

data class ChipGestureKinematics(
    val style: ChipMotionStyle,
    val intensity: Float,
    val angleNorm: Float,
    val exitDurationMs: Int,
    val feltDurationMs: Int,
) {
    companion object {
        fun smoothSlide(isAllIn: Boolean = false): ChipGestureKinematics = ChipGestureKinematics(
            style = ChipMotionStyle.SMOOTH_SLIDE,
            intensity = 0.12f,
            angleNorm = 0f,
            exitDurationMs = 0,
            feltDurationMs = if (isAllIn) 620 else 480,
        )

        fun defaultSubtle(isAllIn: Boolean = false): ChipGestureKinematics = smoothSlide(isAllIn)

        fun opponentBet(): ChipGestureKinematics = ChipGestureKinematics(
            style = ChipMotionStyle.ARCED_TOSS,
            intensity = 0.42f,
            angleNorm = 0f,
            exitDurationMs = 120,
            feltDurationMs = 540,
        )

        fun opponentAllIn(): ChipGestureKinematics = ChipGestureKinematics(
            style = ChipMotionStyle.CHIP_SPLASH,
            intensity = 0.78f,
            angleNorm = 0f,
            exitDurationMs = 110,
            feltDurationMs = 720,
        )
    }
}

internal fun classifyChipGesture(
    dxDp: Float,
    dyDp: Float,
    vxDpPerSec: Float,
    vyDpPerSec: Float,
    wasButtonOrQuickTap: Boolean,
    draggedOverTable: Boolean,
    isAllIn: Boolean = false,
): ChipGestureKinematics {
    if (wasButtonOrQuickTap) return ChipGestureKinematics.smoothSlide(isAllIn)
    val upwardSpeed = (-vyDpPerSec).coerceAtLeast(0f)
    val speed = hypot(vxDpPerSec.toDouble(), upwardSpeed.toDouble()).toFloat()
    val rawLat = if (upwardSpeed >= 240f) {
        vxDpPerSec / max(upwardSpeed, 200f)
    } else {
        dxDp / max(-dyDp, 60f)
    }
    val angleNorm = (rawLat / 0.85f).coerceIn(-1f, 1f)
    val rawIntensity = ((speed - 220f) / 1520f).coerceIn(0.18f, 1f)
    val style = when {
        isAllIn -> if (rawIntensity >= 0.42f) ChipMotionStyle.CHIP_SPLASH else ChipMotionStyle.PLACED_PUSH
        rawIntensity >= 0.48f -> ChipMotionStyle.CHIP_SPLASH
        speed >= 420f -> ChipMotionStyle.ARCED_TOSS
        draggedOverTable -> ChipMotionStyle.PLACED_PUSH
        else -> ChipMotionStyle.ARCED_TOSS
    }
    val intensity = if (style == ChipMotionStyle.PLACED_PUSH && !isAllIn) {
        rawIntensity.coerceIn(0.18f, 0.34f)
    } else {
        rawIntensity
    }
    val exitDurationMs = (155f - intensity * 45f).roundToInt().coerceIn(110, 155)
    val feltDurationMs = when (style) {
        ChipMotionStyle.SMOOTH_SLIDE -> if (isAllIn) 620 else 480
        ChipMotionStyle.PLACED_PUSH -> if (isAllIn) 640 else 520
        ChipMotionStyle.ARCED_TOSS -> 560
        ChipMotionStyle.CHIP_SPLASH -> if (isAllIn) 720 else 660
    }
    return ChipGestureKinematics(
        style = style,
        intensity = intensity,
        angleNorm = angleNorm,
        exitDurationMs = exitDurationMs,
        feltDurationMs = feltDurationMs,
    )
}

internal fun resolveChipFeedbackCue(
    actionKind: ActionKind,
    kinematics: ChipGestureKinematics,
): PokerCue = when {
    actionKind == ActionKind.ALL_IN -> PokerCue.ALL_IN
    kinematics.style == ChipMotionStyle.CHIP_SPLASH -> PokerCue.CHIP_SPLASH
    actionKind == ActionKind.CALL -> if (
        kinematics.style == ChipMotionStyle.ARCED_TOSS && kinematics.intensity >= 0.48f
    ) {
        PokerCue.CHIP_BET
    } else {
        PokerCue.CHIP_CALL
    }
    else -> PokerCue.CHIP_BET
}

/**
 * Pure helper resolving Hero's hole-card visibility at showdown / post-hand:
 * - Muck: keeps cards face-down only when the user's Hide Hole Cards pref is on and Rabbit Hunt is not revealed.
 * - Show 1 / Show 2: flips only the chosen card face-up while keeping the other hidden if `hidePref` is on.
 * - Show Both / mandatory showdown reveal / winning combo: reveals all cards (`hideByDefault = false`).
 */
internal data class OrderedHoleCard(
    val originalIndex: Int,
    val card: PokerCard,
)

/**
 * Arranges PLO hole cards (> 2 cards) holistically for instant comprehension:
 * - Paired / trips / quads: keeps every rank group contiguous while maximizing adjacent
 *   same-suit cards (e.g., A♥ A♠ Q♠ 9♦, K♠ A♠ A♥ Q♥, A♥ A♠ K♠ K♥, A♥ A♦ A♠ K♠).
 * - Unpaired connected rundowns (4 or 5 distinct ranks spanning <= 4 or <= 5 ranks, or wheel wrap)
 *   preserve descending rank sequence (e.g., J♠ T♥ 9♦ 8♠) instead of scrambling the wrap.
 * - Other unpaired hands: groups suited cards together (suit count desc, strongest card
 *   in suit desc, then rank desc), e.g., A♠ 8♠ K♥ 4♥, A♠ 9♠ K♦ 4♣.
 * Always preserves [OrderedHoleCard.originalIndex] for ShowMask bitmasks.
 */
internal fun orderHoleCardsForDisplay(cards: List<PokerCard>): List<OrderedHoleCard> {
    val indexed = cards.mapIndexed { idx, c -> OrderedHoleCard(idx, c) }
    if (cards.size <= 2) return indexed
    val rankCounts = cards.groupingBy { it.rankIndex }.eachCount()
    val hasPairs = rankCounts.values.any { it >= 2 }
    if (hasPairs) {
        return orderPairedHoleCardsWithSuits(indexed, rankCounts)
    }

    // Preserve tight connected rundowns (e.g. J-T-9-8, Q-J-T-8, A-5-4-3) in rank order
    // so suit grouping does not scramble straight wraps.
    if (isConnectedRundown(cards)) {
        return indexed.sortedWith(
            compareByDescending<OrderedHoleCard> { it.card.rankIndex }
                .thenByDescending { it.card.suitIndex }
                .thenBy { it.originalIndex },
        )
    }

    val suitCounts = cards.groupingBy { it.suitIndex }.eachCount()
    val suitMaxRank = cards.groupBy { it.suitIndex }
        .mapValues { (_, list) -> list.maxOf { it.rankIndex } }
    return indexed.sortedWith(
        compareByDescending<OrderedHoleCard> { suitCounts[it.card.suitIndex] ?: 0 }
            .thenByDescending { suitMaxRank[it.card.suitIndex] ?: -1 }
            .thenByDescending { it.card.suitIndex }
            .thenByDescending { it.card.rankIndex }
            .thenBy { it.originalIndex },
    )
}

private fun isConnectedRundown(cards: List<PokerCard>): Boolean {
    if (cards.size !in 4..5) return false
    val ranks = cards.map { it.rankIndex }.sortedDescending()
    if (ranks.distinct().size != cards.size) return false
    val maxSpan = if (cards.size == 4) 4 else 5
    if (ranks.first() - ranks.last() <= maxSpan) return true
    // Wheel rundown: Ace (12) + low cards within 2..5 (4-card) or 2..6 (5-card)
    val wheelCap = if (cards.size == 4) 3 else 4
    if (ranks.first() == 12 && ranks[1] <= wheelCap) return true
    return false
}

private fun orderPairedHoleCardsWithSuits(
    indexed: List<OrderedHoleCard>,
    rankCounts: Map<Int, Int>,
): List<OrderedHoleCard> {
    if (indexed.size > 6) {
        return indexed.sortedWith(
            compareByDescending<OrderedHoleCard> { rankCounts[it.card.rankIndex] ?: 0 }
                .thenByDescending { it.card.rankIndex }
                .thenByDescending { it.card.suitIndex }
                .thenBy { it.originalIndex },
        )
    }

    val distinctRanks = rankCounts.size
    var best: List<OrderedHoleCard>? = null
    val working = indexed.toMutableList()

    fun isBetter(lhs: List<OrderedHoleCard>, rhs: List<OrderedHoleCard>): Boolean {
        var lhsAdjSuit = 0
        var rhsAdjSuit = 0
        var lhsBridge = 0
        var rhsBridge = 0
        for (i in 0 until lhs.size - 1) {
            if (lhs[i].card.suitIndex == lhs[i + 1].card.suitIndex) {
                lhsAdjSuit++
                lhsBridge += (lhs[i].card.rankIndex + lhs[i + 1].card.rankIndex) * 4 + lhs[i].card.suitIndex
            }
            if (rhs[i].card.suitIndex == rhs[i + 1].card.suitIndex) {
                rhsAdjSuit++
                rhsBridge += (rhs[i].card.rankIndex + rhs[i + 1].card.rankIndex) * 4 + rhs[i].card.suitIndex
            }
        }
        if (lhsAdjSuit != rhsAdjSuit) return lhsAdjSuit > rhsAdjSuit
        if (lhsBridge != rhsBridge) return lhsBridge > rhsBridge

        for (i in lhs.indices) {
            val lc = rankCounts[lhs[i].card.rankIndex] ?: 0
            val rc = rankCounts[rhs[i].card.rankIndex] ?: 0
            if (lc != rc) return lc > rc
            if (lhs[i].card.rankIndex != rhs[i].card.rankIndex) {
                return lhs[i].card.rankIndex > rhs[i].card.rankIndex
            }
        }
        for (i in lhs.indices) {
            if (lhs[i].card.suitIndex != rhs[i].card.suitIndex) {
                return lhs[i].card.suitIndex > rhs[i].card.suitIndex
            }
        }
        for (i in lhs.indices) {
            if (lhs[i].originalIndex != rhs[i].originalIndex) {
                return lhs[i].originalIndex < rhs[i].originalIndex
            }
        }
        return false
    }

    fun permute(start: Int) {
        if (start == working.size) {
            var runs = 1
            for (i in 1 until working.size) {
                if (working[i].card.rankIndex != working[i - 1].card.rankIndex) runs++
            }
            if (runs != distinctRanks) return
            val currentBest = best
            if (currentBest == null || isBetter(working, currentBest)) {
                best = working.toList()
            }
            return
        }
        for (i in start until working.size) {
            val tmp = working[start]
            working[start] = working[i]
            working[i] = tmp
            permute(start + 1)
            working[i] = working[start]
            working[start] = tmp
        }
    }

    permute(0)
    return best ?: indexed
}

internal fun resolveHeroShowdownCardVisibility(
    hideByDefaultPref: Boolean,
    heroAlreadyShown: Boolean,
    showMuckChoice: com.example.clubpoker.proto.ShowMask?,
    decidedThisHand: Boolean,
    hasWinningCombo: Boolean,
    showMuckCustomMask: Int = 0,
    userHideHoleCardsPref: Boolean = hideByDefaultPref,
    isRabbitHuntRevealed: Boolean = false,
): Pair<Boolean, Set<Int>> {
    val choice = if (decidedThisHand) showMuckChoice else null
    return when {
        choice == com.example.clubpoker.proto.ShowMask.MUCK -> (userHideHoleCardsPref && !isRabbitHuntRevealed) to emptySet()
        heroAlreadyShown || choice == com.example.clubpoker.proto.ShowMask.BOTH || hasWinningCombo -> false to emptySet()
        choice == com.example.clubpoker.proto.ShowMask.FIRST -> hideByDefaultPref to setOf(0)
        choice == com.example.clubpoker.proto.ShowMask.SECOND -> hideByDefaultPref to setOf(1)
        choice == com.example.clubpoker.proto.ShowMask.CUSTOM -> {
            val revealed = (0 until 5).filter { (showMuckCustomMask and (1 shl it)) != 0 }.toSet()
            hideByDefaultPref to revealed
        }
        else -> hideByDefaultPref to emptySet()
    }
}

@Composable
internal fun HandStrengthPill(
    label: String,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .testTag("table_hand_strength_pill")
            .graphicsLayer {
                shadowElevation = 8.dp.toPx()
                shape = pillShape
                clip = true
            }
            .background(Color(0xE6071711), pillShape)
            .border(1.dp, PokerColors.Gold.copy(alpha = 0.55f), pillShape)
            .padding(horizontal = 10.dp, vertical = 2.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = PokerColors.Gold,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PeekableHoleCardTray(
    cards: List<PokerCard>,
    handId: Long,
    hideByDefault: Boolean,
    dimmed: Boolean,
    fourColorDeck: Boolean,
    hapticsEnabled: Boolean,
    soundEnabled: Boolean = true,
    feedback: PokerFeedbackEngine? = null,
    canDragToFold: Boolean = false,
    onFoldByMuck: () -> Unit = {},
    onFoldByMuckKinematics: ((FoldGestureKinematics) -> Unit)? = null,
    canDoubleTapCheck: Boolean = false,
    onDoubleTapCheck: () -> Unit = {},
    highlightedCards: Set<Int> = emptySet(),
    forcedRevealedIndices: Set<Int> = emptySet(),
    cardWidth: Dp? = null,
    cardHeight: Dp? = null,
    cardSpacing: Dp? = null,
    fanAngleDeg: Float? = null,
    showPeekHint: Boolean = true,
    handStrengthLabel: String? = null,
    selectableForShow: Boolean = false,
    selectedShowMask: Int = 0,
    alreadyShownMask: Int = 0,
    onToggleShowCardIndex: ((Int) -> Unit)? = null,
    onCardInteractionChanged: (peekProgress: Float, isFolding: Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val isTwoCard = cards.size == 2
    val cardW = cardWidth ?: if (isTwoCard) 66.dp else 48.dp
    val cardH = cardHeight ?: if (isTwoCard) 94.dp else 68.dp
    val cardHeightPx = with(density) { cardH.toPx() }
    val quickTapSlopPx = with(density) { 20.dp.toPx() }
    val holdMoveSlopPx = with(density) { 22.dp.toPx() }
    val muckEngagePx = with(density) { 28.dp.toPx() }
    val muckCommitPx = with(density) { 88.dp.toPx() }
    val muckFlickVelPxPerSec = with(density) { 480.dp.toPx() }
    val muckFlickMinDistPx = with(density) { 26.dp.toPx() }
    val muckFlyPx = with(density) { 210.dp.toPx() }

    val hideByDefaultState by rememberUpdatedState(hideByDefault)
    val canDragToFoldState by rememberUpdatedState(canDragToFold)
    val canDoubleTapCheckState by rememberUpdatedState(canDoubleTapCheck)
    val hapticsEnabledState by rememberUpdatedState(hapticsEnabled)
    val soundEnabledState by rememberUpdatedState(soundEnabled)
    val onFoldByMuckState by rememberUpdatedState(onFoldByMuck)
    val onFoldByMuckKinematicsState by rememberUpdatedState(onFoldByMuckKinematics)
    val onDoubleTapCheckState by rememberUpdatedState(onDoubleTapCheck)
    val selectableForShowState by rememberUpdatedState(selectableForShow)
    val alreadyShownMaskState by rememberUpdatedState(alreadyShownMask)
    val onToggleShowCardIndexState by rememberUpdatedState(onToggleShowCardIndex)
    val onCardInteractionChangedState by rememberUpdatedState(onCardInteractionChanged)

    val peekProgress = remember(handId) { Animatable(if (hideByDefault) 0f else 1f) }
    val muckOffsetX = remember(handId) { Animatable(0f) }
    val muckOffsetY = remember(handId) { Animatable(0f) }
    val muckRotDeg = remember(handId) { Animatable(0f) }
    val muckSplay = remember(handId) { Animatable(0f) }
    val muckAlpha = remember(handId) { Animatable(1f) }
    val checkKnockScale = remember(handId) { Animatable(1f) }
    var peelCorner by remember(handId) { mutableStateOf(PeelCorner.BOTTOM_RIGHT) }
    var hasPeekedThisHand by remember(handId) { mutableStateOf(false) }
    var isHoldingPeek by remember(handId) { mutableStateOf(false) }
    var muckDragging by remember(handId) { mutableStateOf(false) }
    var muckCommitted by remember(handId) { mutableStateOf(false) }
    var isFoldExiting by remember(handId) { mutableStateOf(false) }
    var lastQuickTapReleaseMs by remember(handId) { mutableStateOf(0L) }

    LaunchedEffect(handId) {
        snapshotFlow {
            computeActiveCardPeekInteraction(
                hideByDefault = hideByDefaultState,
                isHoldingPeek = isHoldingPeek,
                peekProgress = peekProgress.value,
            ) to muckDragging
        }.collect { (progress, isFolding) ->
            onCardInteractionChangedState(progress, isFolding)
        }
    }
    DisposableEffect(handId) {
        onDispose { onCardInteractionChangedState(0f, false) }
    }

    // Sync smoothly whenever hideByDefault flips (e.g., Showdown reveal or menu toggle)
    LaunchedEffect(hideByDefault, handId) {
        if (!hideByDefault) {
            peekProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else {
            peekProgress.snapTo(0f)
        }
    }

    val gestureModifier = Modifier.pointerInput(handId) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!hideByDefaultState && !canDragToFoldState && !canDoubleTapCheckState && !selectableForShowState) {
                return@awaitEachGesture
            }
            val startPos = down.position
            val downTimeMs = down.uptimeMillis
            var lastUptimeMs = downTimeMs
            var maxTravelPx = 0f
            var dragging = false
            var holdPeekActive = false
            var hapticFired = false
            var muckHapticFired = false
            var lastDx = 0f
            var lastDy = 0f
            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, startPos)

            // Lock corner once on touch-down so the fold crease never jumps mid-peel
            peelCorner = if (startPos.x < size.width * 0.42f) {
                PeelCorner.BOTTOM_LEFT
            } else {
                PeelCorner.BOTTOM_RIGHT
            }

            var holdJob: Job? = if (hideByDefaultState) {
                scope.launch {
                    delay(130L)
                    if (!dragging && hideByDefaultState) {
                        holdPeekActive = true
                        isHoldingPeek = true
                        hasPeekedThisHand = true
                        if (!hapticFired) {
                            hapticFired = true
                            if (feedback != null) {
                                feedback.play(PokerCue.CARD_PEEK, soundEnabledState, hapticsEnabledState)
                            } else if (hapticsEnabledState) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        peekProgress.animateTo(
                            targetValue = if (isTwoCard) 0.88f else 1.0f,
                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                        )
                    }
                }
            } else {
                null
            }

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: event.changes.firstOrNull()
                    if (change != null) {
                        lastUptimeMs = change.uptimeMillis
                    }
                    if (change == null || !change.pressed) {
                        break
                    }
                    val dx = change.position.x - startPos.x
                    val dy = change.position.y - startPos.y
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                    maxTravelPx = max(maxTravelPx, dist)
                    lastDx = dx
                    lastDy = dy
                    val upward = (-dy).coerceAtLeast(0f)
                    val isStraightUpwardMuck = canDragToFoldState &&
                        upward >= muckEngagePx &&
                        upward >= abs(dx) * 1.15f

                    if (!dragging && !holdPeekActive && dist > holdMoveSlopPx) {
                        dragging = true
                        holdJob?.cancel()
                        holdJob = null
                    }

                    if (isStraightUpwardMuck || (muckDragging && canDragToFoldState && upward > holdMoveSlopPx)) {
                        change.consume()
                        holdPeekActive = false
                        isHoldingPeek = false
                        holdJob?.cancel()
                        holdJob = null
                        dragging = true
                        val wasMucking = muckDragging
                        muckDragging = true
                        val committed = isCardMuckCommitted(dy, muckCommitPx)
                        muckCommitted = committed
                        if (committed && !muckHapticFired) {
                            muckHapticFired = true
                            if (feedback != null) {
                                feedback.play(PokerCue.DRAG_THRESHOLD, soundEnabledState, hapticsEnabledState)
                            } else if (hapticsEnabledState) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        } else if (!committed) {
                            muckHapticFired = false
                        }
                        // Smooth 1:1 upward glide + subtle directional bank from the moment muck engages
                        val glideY = -(upward - muckEngagePx * 0.7f).coerceAtLeast(0f).coerceAtMost(muckFlyPx * 0.85f)
                        val maxLatPx = with(density) { 64.dp.toPx() }
                        val glideX = (dx * 0.42f).coerceIn(-maxLatPx, maxLatPx)
                        val bankDeg = (glideX / with(density) { 6.5.dp.toPx() }).coerceIn(-11f, 11f)
                        scope.launch {
                            if (!wasMucking && peekProgress.value > 0.02f) {
                                launch { peekProgress.animateTo(0f, tween(90)) }
                            }
                            muckOffsetX.snapTo(glideX)
                            muckOffsetY.snapTo(glideY)
                            muckRotDeg.snapTo(bankDeg)
                        }
                    } else {
                        if (muckDragging) {
                            muckDragging = false
                            muckCommitted = false
                            scope.launch {
                                muckOffsetX.snapTo(0f)
                                muckOffsetY.snapTo(0f)
                                muckRotDeg.snapTo(0f)
                                muckSplay.snapTo(0f)
                                peekProgress.animateTo(
                                    targetValue = if (hideByDefaultState) 0f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                        if (holdPeekActive) {
                            // Consume movements while holding to peek so the card stays smoothly open
                            change.consume()
                        }
                    }
                }
            } finally {
                holdJob?.cancel()
                isHoldingPeek = false
                val vel = velocityTracker.calculateVelocity()
                val velX = vel.x
                val upwardVel = -vel.y
                val shouldFold = canDragToFoldState && (
                    isCardMuckCommitted(lastDy, muckCommitPx) ||
                        isCardMuckFlick(
                            dx = lastDx,
                            dy = lastDy,
                            upwardVelocityPxPerSec = upwardVel,
                            velocityThresholdPxPerSec = muckFlickVelPxPerSec,
                            minUpwardDistancePx = muckFlickMinDistPx,
                        )
                    )
                val durationMs = (lastUptimeMs - downTimeMs).coerceAtLeast(0L)
                val quickTapEligible = !shouldFold && isQuickTap(durationMs, maxTravelPx, quickTapSlopPx)
                val wasQuickTap = quickTapEligible && canDoubleTapCheckState
                muckDragging = false
                muckCommitted = false
                if (shouldFold) {
                    lastQuickTapReleaseMs = 0L
                    isFoldExiting = true
                    val d = density.density.coerceAtLeast(1f)
                    val kin = classifyFoldGesture(
                        dxDp = lastDx / d,
                        dyDp = lastDy / d,
                        vxDpPerSec = velX / d,
                        vyDpPerSec = vel.y / d,
                        fromButton = false,
                    )
                    feedback?.play(resolveFoldFeedbackCue(kin), soundEnabledState, hapticsEnabledState)
                    val targetX = muckOffsetX.value + kin.angleNorm * with(density) { (68f + kin.intensity * 72f).dp.toPx() }
                    val targetY = -muckFlyPx * (1.0f + kin.intensity * 0.25f)
                    val whipBonus = if (kin.style == FoldStyle.POWER_WHIP) {
                        if (kin.angleNorm >= 0f) 14f else -14f
                    } else {
                        0f
                    }
                    val targetRot = kin.angleNorm * (18f + kin.intensity * 26f) + whipBonus
                    val targetSplay = 0.25f + kin.intensity * 0.75f
                    val exitMs = kin.exitDurationMs
                    scope.launch {
                        try {
                            launch {
                                muckOffsetX.animateTo(targetX, tween(exitMs, easing = FastOutLinearInEasing))
                            }
                            launch {
                                muckOffsetY.animateTo(targetY, tween(exitMs, easing = FastOutLinearInEasing))
                            }
                            launch {
                                muckRotDeg.animateTo(targetRot, tween(exitMs, easing = FastOutLinearInEasing))
                            }
                            launch {
                                muckSplay.animateTo(targetSplay, tween(exitMs, easing = FastOutSlowInEasing))
                            }
                            launch {
                                muckAlpha.animateTo(0f, tween(exitMs))
                            }.join()
                            onFoldByMuckKinematicsState?.invoke(kin)
                            onFoldByMuckState()
                            muckOffsetX.snapTo(0f)
                            muckOffsetY.snapTo(0f)
                            muckRotDeg.snapTo(0f)
                            muckSplay.snapTo(0f)
                            muckAlpha.snapTo(1f)
                            peekProgress.snapTo(if (hideByDefaultState) 0f else 1f)
                        } finally {
                            isFoldExiting = false
                        }
                    }
                } else if (quickTapEligible && selectableForShowState) {
                    lastQuickTapReleaseMs = 0L
                    val orderedCards = orderHoleCardsForDisplay(cards)
                    val w = size.width.coerceAtLeast(1)
                    val displayIdx = ((startPos.x / w.toFloat()) * orderedCards.size).toInt().coerceIn(0, orderedCards.lastIndex)
                    val idx = orderedCards[displayIdx].originalIndex
                    if ((alreadyShownMaskState and (1 shl idx)) == 0) {
                        if (hapticsEnabledState) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onToggleShowCardIndexState?.invoke(idx)
                    }
                    scope.launch {
                        peekProgress.animateTo(
                            targetValue = if (hideByDefaultState) 0f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                } else if (wasQuickTap) {
                    if (isDoubleTapWithinWindow(lastQuickTapReleaseMs, lastUptimeMs)) {
                        lastQuickTapReleaseMs = 0L
                        if (feedback != null) {
                            feedback.play(PokerCue.CHECK_KNOCK, soundEnabledState, hapticsEnabledState)
                        } else if (hapticsEnabledState) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        scope.launch {
                            checkKnockScale.animateTo(0.93f, tween(55))
                            checkKnockScale.animateTo(1.03f, tween(70))
                            checkKnockScale.animateTo(1f, tween(70))
                        }
                        onDoubleTapCheckState()
                    } else {
                        lastQuickTapReleaseMs = lastUptimeMs
                        scope.launch {
                            checkKnockScale.animateTo(0.97f, tween(45))
                            checkKnockScale.animateTo(1f, tween(60))
                        }
                    }
                    scope.launch {
                        peekProgress.animateTo(
                            targetValue = if (hideByDefaultState) 0f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                } else {
                    lastQuickTapReleaseMs = 0L
                    scope.launch {
                        launch {
                            muckOffsetX.animateTo(
                                0f,
                                spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
                            )
                        }
                        launch {
                            muckOffsetY.animateTo(
                                0f,
                                spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
                            )
                        }
                        launch {
                            muckRotDeg.animateTo(
                                0f,
                                spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
                            )
                        }
                        launch {
                            muckSplay.snapTo(0f)
                        }
                        launch {
                            peekProgress.animateTo(
                                targetValue = if (hideByDefaultState) 0f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier.testTag("hole_cards_tray"),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(modifier = gestureModifier) {
                Row(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = muckOffsetX.value
                            translationY = muckOffsetY.value
                            val shrink = if (muckOffsetY.value < 0f) {
                                (1f + (muckOffsetY.value / (muckFlyPx * 3.2f))).coerceIn(0.68f, 1f)
                            } else {
                                1f
                            }
                            scaleX = shrink * checkKnockScale.value
                            scaleY = shrink * checkKnockScale.value
                            rotationZ = muckRotDeg.value
                            alpha = muckAlpha.value
                        }
                        .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(cardSpacing ?: if (isTwoCard) 8.dp else 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val baseFan = fanAngleDeg ?: if (isTwoCard) 3.5f else 0f
                    val midIdx = (cards.size - 1) / 2f
                    val orderedCards = orderHoleCardsForDisplay(cards)
                    orderedCards.forEachIndexed { displayIdx, entry ->
                        val idx = entry.originalIndex
                        val card = entry.card
                        val tilt = if (cards.size > 1 && baseFan > 0f) {
                            val norm = (displayIdx - midIdx) / midIdx.coerceAtLeast(1f)
                            norm * baseFan
                        } else {
                            0f
                        }
                        val arcDropY = if (cards.size > 1 && baseFan > 4f) {
                            val norm = abs(displayIdx - midIdx) / midIdx.coerceAtLeast(1f)
                            (norm * 6f).dp
                        } else {
                            0.dp
                        }
                        val hasHighlight = highlightedCards.isNotEmpty()
                        val inCombo = hasHighlight && card.raw in highlightedCards
                        val comboDimmed = hasHighlight && !inCombo
                        val isForcedRevealed = idx in forcedRevealedIndices
                        val isSelectedToShow = selectableForShow && ((selectedShowMask and (1 shl idx)) != 0)
                        val isAlreadyShown = (alreadyShownMask and (1 shl idx)) != 0
                        val cardPeekProvider: () -> Float = if ((!hideByDefault && !muckDragging && !isFoldExiting) || isForcedRevealed || isSelectedToShow || isAlreadyShown) {
                            { 1f }
                        } else {
                            { peekProgress.value }
                        }
                        val liftDp by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (isSelectedToShow) (-10).dp else 0.dp,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "show_card_lift",
                        )
                        val cardNorm = if (cards.size > 1) {
                            (displayIdx - midIdx) / midIdx.coerceAtLeast(1f)
                        } else {
                            0f
                        }
                        Box(
                            modifier = Modifier
                                .offset(y = arcDropY + (if (inCombo) (-6).dp else 0.dp) + liftDp)
                                .graphicsLayer {
                                    val sp = muckSplay.value
                                    if (sp > 0.001f) {
                                        translationX = cardNorm * sp * 14.dp.toPx()
                                        translationY = abs(displayIdx) * sp * 10.dp.toPx()
                                        rotationZ = cardNorm * sp * 12f
                                    }
                                },
                        ) {
                            PeelableHoleCard(
                                card = card,
                                animKey = "${handId}_hero_${idx}_${card.raw}",
                                peekProgressProvider = cardPeekProvider,
                                peelCorner = peelCorner,
                                showCornerCue = false,
                                showTopRightIndex = isTwoCard && displayIdx == cards.lastIndex,
                                highlighted = inCombo || isSelectedToShow,
                                isMultiCard = !isTwoCard,
                                width = cardW,
                                height = cardH,
                                dimmed = dimmed,
                                contentAlpha = if (comboDimmed) 0.45f else 1f,
                                fourColorDeck = fourColorDeck,
                                delayMs = idx * 65L,
                                rotationDeg = tilt,
                            )
                            if (isSelectedToShow || isAlreadyShown) {
                                Text(
                                    text = if (isSelectedToShow) "SHOW" else "SHOWN",
                                    color = if (isSelectedToShow) Color(0xFF1A1304) else Color.White,
                                    fontSize = if (isSelectedToShow) 8.5.sp else 8.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-7).dp)
                                        .graphicsLayer { rotationZ = tilt }
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isSelectedToShow) PokerColors.Gold else Color(0xFF166534))
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }

                // Hand strength pill overlaid at bottom center ON TOP of cards (matches iOS PeekableHoleCardTrayView)
                val cardsRevealed = !hideByDefault ||
                    peekProgress.value > 0.35f ||
                    forcedRevealedIndices.isNotEmpty() ||
                    alreadyShownMask != 0
                if (!handStrengthLabel.isNullOrBlank() && cardsRevealed && !muckDragging) {
                    HandStrengthPill(
                        label = handStrengthLabel,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 4.dp)
                            .zIndex(20f),
                    )
                }
            }

            if (showPeekHint && hideByDefault && !hasPeekedThisHand) {
                Text(
                    text = "Hold cards to peek",
                    color = PokerColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Floating Muck Zone indicator at the top edge of the cards while sliding upward
        if (muckDragging) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-6).dp)
                    .zIndex(30f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (muckCommitted) PokerColors.CrimsonFold else Color(0xE02A0E12))
                    .border(
                        width = 1.5.dp,
                        color = if (muckCommitted) Color.White else PokerColors.CrimsonFold,
                        shape = RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (muckCommitted) "✓ Release to fold" else "↑ Slide up to fold",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun PeelableHoleCard(
    card: PokerCard,
    animKey: Any,
    peekProgressProvider: () -> Float,
    peelCorner: PeelCorner,
    showCornerCue: Boolean,
    showTopRightIndex: Boolean = false,
    highlighted: Boolean = false,
    isMultiCard: Boolean = false,
    width: Dp,
    height: Dp,
    dimmed: Boolean,
    contentAlpha: Float = 1f,
    fourColorDeck: Boolean,
    delayMs: Long,
    rotationDeg: Float,
) {
    val dealAnim = remember(animKey) { Animatable(0f) }
    LaunchedEffect(animKey) {
        if (delayMs > 0L) delay(delayMs)
        dealAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val shape = RoundedCornerShape(9.dp)

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                val deal = dealAnim.value
                val p = peekProgressProvider().coerceIn(0f, 1f)
                val isPeelInFlight = p >= 0.005f && p < 0.995f
                val dealScale = 0.78f + (0.22f * deal)
                val liftScale = 1f + ((if (isMultiCard) 0.03f else 0.055f) * p)
                scaleX = dealScale * liftScale
                scaleY = dealScale * liftScale
                alpha = deal.coerceIn(0f, 1f) * contentAlpha.coerceIn(0f, 1f)
                translationY = ((1f - deal) * -14f) - (p * if (isMultiCard) 26.dp.toPx() else 6.dp.toPx())
                rotationZ = rotationDeg * deal * (1f - 0.35f * p)
                rotationX = p * 6f
                cameraDistance = 12f * density
                shadowElevation = if (isPeelInFlight) 0f else if (dimmed) 2.dp.toPx() else 6.dp.toPx()
                this.shape = shape
                clip = true
            }
            .clip(shape)
            .then(
                if (highlighted) {
                    Modifier.border(2.5.dp, PokerColors.Gold, shape)
                } else {
                    Modifier
                },
            ),
    ) {
        // Layer 1: Full Hero Card Face (shown when card is revealed flat face-up)
        HeroCardFace(
            card = card,
            dimmed = dimmed,
            fourColorDeck = fourColorDeck,
            compact = width < 58.dp,
            medium = width in 68.dp..109.dp,
            large = width >= 110.dp,
            showTopRightIndex = showTopRightIndex,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (peekProgressProvider().coerceIn(0f, 1f) >= 0.995f) 1f else 0f
                },
        )

        // Layer 2: Draw-phase-only physical corner-lift card back + curled flap with rank/suit
        PeelingCardBackOverlay(
            card = card,
            dimmed = dimmed,
            fourColorDeck = fourColorDeck,
            cardWidthDp = width.value,
            peelProgressProvider = peekProgressProvider,
            peelCorner = peelCorner,
            showCornerCue = showCornerCue,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun HeroCardFace(
    card: PokerCard,
    dimmed: Boolean,
    fourColorDeck: Boolean,
    compact: Boolean,
    medium: Boolean = false,
    large: Boolean = false,
    showTopRightIndex: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val fg = if (fourColorDeck) {
        when (card.suitIndex) {
            0 -> PeekFourColorClubs
            1 -> PeekFourColorDiamonds
            2 -> PokerColors.CardRed
            else -> PokerColors.CardBlack
        }
    } else {
        if (card.isRed) PokerColors.CardRed else PokerColors.CardBlack
    }

    val bgBrush = if (dimmed) {
        Brush.verticalGradient(listOf(Color(0xFFDCDCDC), Color(0xFFC8C8C8)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF3F4F6)))
    }

    val cornerRankSp = when {
        compact -> 12.sp
        large -> 24.sp
        medium -> 20.sp
        else -> 15.sp
    }
    val cornerSuitDp = when {
        compact -> 10.dp
        large -> 20.dp
        medium -> 16.dp
        else -> 13.dp
    }
    val centerSuitDp = when {
        compact -> 20.dp
        large -> 48.dp
        medium -> 36.dp
        else -> 26.dp
    }
    val padH = when {
        compact -> 4.dp
        large -> 10.dp
        medium -> 7.dp
        else -> 5.dp
    }
    val padV = when {
        compact -> 3.dp
        large -> 8.dp
        medium -> 6.dp
        else -> 4.dp
    }

    Box(
        modifier = modifier
            .background(bgBrush)
            .border(1.dp, if (dimmed) Color(0x33000000) else Color(0x28000000), RoundedCornerShape(9.dp))
            .padding(horizontal = padH, vertical = padV),
    ) {
        // Top-left corner index
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = card.rankText,
                color = fg,
                fontSize = cornerRankSp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = cornerRankSp,
                maxLines = 1,
            )
            SuitIcon(
                suitIndex = card.suitIndex,
                color = fg,
                size = cornerSuitDp,
            )
        }

        if (showTopRightIndex) {
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = card.rankText,
                    color = fg,
                    fontSize = cornerRankSp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = cornerRankSp,
                    maxLines = 1,
                )
                SuitIcon(
                    suitIndex = card.suitIndex,
                    color = fg,
                    size = cornerSuitDp,
                )
            }
        }

        // Center suit pip matching corner color
        SuitIcon(
            suitIndex = card.suitIndex,
            color = fg,
            size = centerSuitDp,
            modifier = Modifier.align(Alignment.Center),
        )

        // Bottom-right corner index (upright so lifting the bottom-right corner reveals rank & suit immediately)
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = card.rankText,
                color = fg,
                fontSize = cornerRankSp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = cornerRankSp,
                maxLines = 1,
            )
            SuitIcon(
                suitIndex = card.suitIndex,
                color = fg,
                size = cornerSuitDp,
            )
        }
    }
}

@Composable
private fun PeelingCardBackOverlay(
    card: PokerCard,
    dimmed: Boolean,
    fourColorDeck: Boolean,
    cardWidthDp: Float,
    peelProgressProvider: () -> Float,
    peelCorner: PeelCorner,
    showCornerCue: Boolean,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val fg = if (fourColorDeck) {
        when (card.suitIndex) {
            0 -> PeekFourColorClubs
            1 -> PeekFourColorDiamonds
            2 -> PokerColors.CardRed
            else -> PokerColors.CardBlack
        }
    } else {
        if (card.isRed) PokerColors.CardRed else PokerColors.CardBlack
    }
    val rankFontSp = minOf(maxOf(13f, cardWidthDp * 0.21f), 30f).sp
    val suitSizeDp = minOf(maxOf(11f, cardWidthDp * 0.17f), 24f).dp
    val measuredRank = remember(card.rankText, rankFontSp, fg) {
        textMeasurer.measure(
            text = card.rankText,
            style = TextStyle(
                color = fg,
                fontSize = rankFontSp,
                fontWeight = FontWeight.Black,
                lineHeight = rankFontSp,
            ),
            maxLines = 1,
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p = peelProgressProvider().coerceIn(0f, 1f)
        if (p >= 0.995f) return@Canvas

        val effectiveP = if (p < 0.005f && showCornerCue) 0.09f else p
        val isPeeling = effectiveP >= 0.005f
        val maxPeelD = minOf(w * 1.02f, h * 0.84f)
        val d = (effectiveP / 0.88f).coerceAtMost(1f) * maxPeelD
        val isRight = peelCorner == PeelCorner.BOTTOM_RIGHT

        val backPath = Path()
        var edgeA = Offset.Zero
        var edgeB = Offset.Zero
        var cornerPt = Offset.Zero

        if (!isPeeling) {
            backPath.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        } else if (isRight) {
            cornerPt = Offset(w, h)
            edgeA = if (d <= w) Offset(w - d, h) else Offset(0f, h - (d - w))
            edgeB = if (d <= h) Offset(w, h - d) else Offset(w - (d - h), 0f)

            backPath.moveTo(0f, 0f)
            if (d <= h) {
                backPath.lineTo(w, 0f)
                backPath.lineTo(edgeB.x, edgeB.y)
            } else {
                backPath.lineTo(edgeB.x, 0f)
            }
            backPath.lineTo(edgeA.x, edgeA.y)
            if (d <= w) {
                backPath.lineTo(0f, h)
            }
            backPath.close()
        } else {
            cornerPt = Offset(0f, h)
            edgeA = if (d <= w) Offset(d, h) else Offset(w, h - (d - w))
            edgeB = if (d <= h) Offset(0f, h - d) else Offset(d - h, 0f)

            backPath.moveTo(w, 0f)
            if (d <= h) {
                backPath.lineTo(0f, 0f)
                backPath.lineTo(edgeB.x, edgeB.y)
            } else {
                backPath.lineTo(edgeB.x, 0f)
            }
            backPath.lineTo(edgeA.x, edgeA.y)
            if (d <= w) {
                backPath.lineTo(w, h)
            }
            backPath.close()
        }

        val vx = edgeB.x - edgeA.x
        val vy = edgeB.y - edgeA.y
        val lenSq = vx * vx + vy * vy

        fun reflect(pt: Offset): Pair<Offset, Offset> {
            if (lenSq <= 1f) return edgeA to edgeA
            val t = ((pt.x - edgeA.x) * vx + (pt.y - edgeA.y) * vy) / lenSq
            val px = edgeA.x + t * vx
            val py = edgeA.y + t * vy
            return Offset(px, py) to Offset(px + (px - pt.x) * 0.85f, py + (py - pt.y) * 0.85f)
        }

        val (projPt, tipPt) = if (isPeeling) reflect(cornerPt) else (Offset.Zero to Offset.Zero)
        val flapPath = Path().apply {
            if (isPeeling && lenSq > 1f) {
                moveTo(edgeA.x, edgeA.y)
                if (d > w) {
                    val secondCorner = if (isRight) Offset(0f, h) else Offset(w, h)
                    val (_, reflSecond) = reflect(secondCorner)
                    lineTo(reflSecond.x, reflSecond.y)
                }
                lineTo(tipPt.x, tipPt.y)
                lineTo(edgeB.x, edgeB.y)
                close()
            }
        }

        // 1. Subtle shadow behind unpeeled card back over the green felt while peeling
        if (isPeeling) {
            translate(left = 0f, top = 2.5.dp.toPx()) {
                drawPath(path = backPath, color = Color(0x40000000))
            }
        }

        // 2. Royal Casino Navy & Gold card back with crisp ivory border clipped to unpeeled region
        clipPath(backPath) {
            drawRect(color = Color(0xFFF5F0E4))

            val margin = 3.5.dp.toPx()
            val innerW = (w - margin * 2f).coerceAtLeast(1f)
            val innerH = (h - margin * 2f).coerceAtLeast(1f)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF1F3E7A), Color(0xFF142A57), Color(0xFF0C1A3A)),
                    start = Offset(margin, margin),
                    end = Offset(w - margin, h - margin),
                ),
                topLeft = Offset(margin, margin),
                size = androidx.compose.ui.geometry.Size(innerW, innerH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )
            val inset = margin + 3.5.dp.toPx()
            if (w > inset * 2.2f && h > inset * 2.2f) {
                drawRoundRect(
                    color = PokerColors.Gold.copy(alpha = 0.72f),
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(w - inset * 2f, h - inset * 2f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = 1.1.dp.toPx()),
                )
            }
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) * 0.19f
            val outerDiamond = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r * 0.78f, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r * 0.78f, cy)
                close()
            }
            drawPath(
                outerDiamond,
                color = PokerColors.Gold.copy(alpha = 0.85f),
                style = Stroke(width = 1.4.dp.toPx()),
            )
            val innerR = r * 0.56f
            val innerDiamond = Path().apply {
                moveTo(cx, cy - innerR)
                lineTo(cx + innerR * 0.78f, cy)
                lineTo(cx, cy + innerR)
                lineTo(cx - innerR * 0.78f, cy)
                close()
            }
            drawPath(innerDiamond, color = PokerColors.Gold.copy(alpha = 0.78f))
            drawRoundRect(
                color = Color(0x55000000),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )

            // Soft crease shadow cast by curled flap onto the unpeeled back
            if (isPeeling && lenSq > 1f) {
                translate(left = if (isRight) -2.5.dp.toPx() else 2.5.dp.toPx(), top = -3.dp.toPx()) {
                    drawPath(path = flapPath, color = Color(0x4D000000))
                }
            }
        }

        // 3. Curled white underside flap folded up along the crease + large upright rank & suit
        if (isPeeling && effectiveP < 0.96f && lenSq > 1f) {
            drawPath(
                path = flapPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFF1F5F3),
                        Color(0xFFD8E0DC),
                    ),
                    start = tipPt,
                    end = projPt,
                ),
            )
            drawPath(
                path = flapPath,
                color = Color(0xFFCBD5D0),
                style = Stroke(width = 1.dp.toPx()),
            )

            val rankAlpha = ((effectiveP - 0.14f) / 0.28f).coerceIn(0f, 1f) * (if (dimmed) 0.65f else 1f)
            if (rankAlpha > 0.01f) {
                val anchor = Offset(
                    x = 0.25f * edgeA.x + 0.25f * edgeB.x + 0.50f * tipPt.x,
                    y = 0.25f * edgeA.y + 0.25f * edgeB.y + 0.50f * tipPt.y,
                )
                val suitPx = suitSizeDp.toPx()
                val gapPx = 1.5.dp.toPx()
                val totalIndexH = measuredRank.size.height + gapPx + suitPx

                clipPath(flapPath) {
                    rotate(degrees = if (isRight) 8f else -8f, pivot = anchor) {
                        val rankTopLeft = Offset(
                            x = anchor.x - measuredRank.size.width / 2f,
                            y = anchor.y - totalIndexH / 2f,
                        )
                        drawText(
                            textLayoutResult = measuredRank,
                            topLeft = rankTopLeft,
                            alpha = rankAlpha,
                        )
                        val suitTopLeft = Offset(
                            x = anchor.x - suitPx / 2f,
                            y = rankTopLeft.y + measuredRank.size.height + gapPx,
                        )
                        drawSuitVector(
                            suitIndex = card.suitIndex,
                            color = fg.copy(alpha = rankAlpha),
                            topLeft = suitTopLeft,
                            suitSize = suitPx,
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawSuitVector(
    suitIndex: Int,
    color: Color,
    topLeft: Offset,
    suitSize: Float,
) {
    translate(left = topLeft.x, top = topLeft.y) {
        val w = suitSize
        val h = suitSize
        when (suitIndex) {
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

internal fun computeActiveCardPeekInteraction(
    hideByDefault: Boolean,
    isHoldingPeek: Boolean,
    peekProgress: Float,
): Float = if (hideByDefault && isHoldingPeek) {
    peekProgress.coerceIn(0f, 1f)
} else {
    0f
}
