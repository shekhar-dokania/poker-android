package com.example.clubpoker.ui.table

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.text.input.KeyboardType
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.clubpoker.data.GameplayDisplayPrefs
import com.example.clubpoker.domain.PokerHandEvaluator
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.PreActionKind
import com.example.clubpoker.proto.SeatStatus
import com.example.clubpoker.proto.ShowMask
import com.example.clubpoker.proto.Street
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure threshold helper: returns true once the player drags a chip stack upward past [thresholdPx].
 */
internal fun isChipTossCommitted(dragY: Float, thresholdPx: Float): Boolean =
    thresholdPx > 0f && (-dragY) >= thresholdPx

/**
 * Pure threshold helper: returns true once the player drags their hole cards upward past [thresholdPx]
 * into the felt Muck Zone.
 */
internal fun isCardMuckCommitted(dragY: Float, thresholdPx: Float): Boolean =
    thresholdPx > 0f && (-dragY) >= thresholdPx

/**
 * Pure helper formatting remaining milliseconds into whole display seconds (`ceil(ms / 1000.0)`),
 * returning `0` when expired (`<= 0`).
 */
internal fun formatCountdownSeconds(ms: Int): Int =
    if (ms <= 0) 0 else ceil(ms / 1000.0).toInt()

/**
 * Formats the Hero turn timebank action button label (e.g. `"+TB 30s ×3"`).
 */
internal fun formatTimebankActionChipLabel(
    timebankChipMs: Int,
    timebankRemainingMs: Int,
    timebankChips: Int,
): String {
    val chipMs = if (timebankChipMs > 0) timebankChipMs else timebankRemainingMs
    val secs = formatCountdownSeconds(chipMs)
    return if (secs > 0) "+TB ${secs}s ×$timebankChips" else "+TB ×$timebankChips"
}

/**
 * Formats the Hero seat timebank chip badge shown between turns (e.g. `"TB ×3"`), or `null` if none.
 */
internal fun formatSeatTimebankChipBadge(timebankChips: Int): String? =
    if (timebankChips > 0) "TB ×$timebankChips" else null

/**
 * Formats the table top-bar variant label (`"ROE • NLH"` / `"ROE • PLO4"` / `"PLO5"`).
 */
internal fun formatTableHeaderVariant(
    isRoe: Boolean,
    variant: com.example.clubpoker.proto.GameVariant,
): String = if (isRoe) "ROE • ${variant.label}" else variant.label

/**
 * Pure helper: Hero can drag/flick their hole cards upward to fold whenever it is Hero's turn
 * and Hero is active in the hand — even when `toCall == 0` (check is an option).
 */
internal fun computeShowCashRebuyCta(
    inTournamentMode: Boolean,
    isQuickSeat: Boolean,
    heroStack: Long?,
    heroStatus: SeatStatus?,
    isHeroTurn: Boolean,
    isPaused: Boolean,
    tableTerminated: Boolean,
    street: Street,
    heroHasHoleCards: Boolean = true,
): Boolean {
    if (inTournamentMode || heroStack == null || heroStatus == null) return false
    if (heroStack != 0L || isHeroTurn || isPaused || tableTerminated) return false
    return street == Street.WAITING ||
        street == Street.SHOWDOWN ||
        !heroHasHoleCards ||
        (heroStatus != SeatStatus.ACTIVE && heroStatus != SeatStatus.ALL_IN)
}

internal fun resolveQuickReloadAmount(
    lastBuyInAmount: Long?,
    minBuyin: Long,
    maxBuyin: Long,
    fallbackAmount: Long,
): Long {
    val safeMin = minBuyin.coerceAtLeast(1L)
    val safeMax = maxBuyin.coerceAtLeast(safeMin)
    val preferred = lastBuyInAmount?.takeIf { it > 0L } ?: fallbackAmount.coerceAtLeast(1L)
    return preferred.coerceIn(safeMin, safeMax)
}

internal fun computeCanDragToFold(
    isHeroTurn: Boolean,
    heroStatus: SeatStatus?,
    pendingAction: Boolean,
): Boolean = isHeroTurn &&
    !pendingAction &&
    heroStatus != null &&
    heroStatus != SeatStatus.FOLDED &&
    heroStatus != SeatStatus.ALL_IN &&
    heroStatus != SeatStatus.EMPTY

internal data class NonOverlappingCardsLayout(
    val cardWidthDp: Float,
    val cardHeightDp: Float,
    val cardSpacingDp: Float,
    val centerOffsetXDp: Float,
    val totalWidthDp: Float,
)

/**
 * Pure helper computing Hero's hole-card size, overlap spacing, and horizontal center offset
 * inside Tier 2 of the personal felt mat so cards NEVER collide with [RadialBettingWheel]
 * at any `restingWheelX` (`normX in 0f..1f`) across `360dp..430dp` viewports.
 */
internal fun computeRadialWheelSizeDp(
    matWidthDp: Float,
    playHeightDp: Float,
    cardCount: Int = 2,
    avoidWheelOverlap: Boolean = false,
): Float {
    val trimForPlo = avoidWheelOverlap && cardCount > 2
    val maxCap = if (trimForPlo) 166f else 176f
    val widthRatio = if (trimForPlo) 0.41f else 0.45f
    val maxByHeight = (playHeightDp - 8f).coerceAtLeast(72f)
    val maxByWidth = matWidthDp * widthRatio
    return min(maxCap, min(maxByHeight, maxByWidth)).coerceIn(72f, maxCap)
}

internal fun computeNonOverlappingCardsLayout(
    matWidthDp: Float,
    playHeightDp: Float,
    cardCount: Int,
    hasContextualPrompt: Boolean,
    wheelVisible: Boolean,
    wheelLeftDp: Float,
    wheelSizeDp: Float,
    avoidWheelOverlap: Boolean = false,
): NonOverlappingCardsLayout {
    val safeW = matWidthDp.coerceAtLeast(240f)
    val safeH = playHeightDp.coerceAtLeast(64f)
    val count = cardCount.coerceIn(1, 5)
    val isTwoCard = count <= 2
    val isFiveCard = count >= 5
    val aspect = if (isTwoCard) 0.72f else if (isFiveCard) 0.62f else 0.66f
    val maxCardH = (safeH - if (safeH < 120f) 18f else 22f).coerceAtLeast(46f)

    if (!wheelVisible || !avoidWheelOverlap) {
        val spacing = if (isTwoCard) -4f else if (isFiveCard) 2f else 4f
        val fanSlack = 12f
        val availableW = (safeW - 16f - fanSlack).coerceAtLeast(80f)
        val maxWByZone = (availableW - (count - 1) * spacing) / count.toFloat()
        val maxWByH = maxCardH * aspect
        val cardW = min(maxWByH, maxWByZone).coerceAtLeast(if (isTwoCard) 46f else if (isFiveCard) 32f else 36f)
        val cardH = min(maxCardH, cardW / aspect)
        val totalW = count * cardW + (count - 1) * spacing + fanSlack
        return NonOverlappingCardsLayout(
            cardWidthDp = cardW,
            cardHeightDp = cardH,
            cardSpacingDp = spacing,
            centerOffsetXDp = 0f,
            totalWidthDp = totalW,
        )
    }

    val edgePad = 8f
    val wheelGap = 6f
    val wheelRight = wheelLeftDp + wheelSizeDp
    val leftZoneLeft = edgePad
    val leftZoneRight = wheelLeftDp - wheelGap
    val leftFreeW = (leftZoneRight - leftZoneLeft).coerceAtLeast(0f)
    val rightZoneLeft = wheelRight + wheelGap
    val rightZoneRight = safeW - edgePad
    val rightFreeW = (rightZoneRight - rightZoneLeft).coerceAtLeast(0f)

    val useRightZone = rightFreeW >= leftFreeW
    val zoneLeft = if (useRightZone) rightZoneLeft else leftZoneLeft
    val zoneRight = if (useRightZone) rightZoneRight else leftZoneRight
    val zoneW = (zoneRight - zoneLeft).coerceAtLeast(60f)

    val fanSlack = if (isTwoCard) 8f else 4f
    val usableW = (zoneW - fanSlack).coerceAtLeast(56f)
    val idealSpacing = if (isTwoCard) -6f else if (isFiveCard) 0f else 2f
    val maxOverlapFrac = if (isTwoCard) 0.14f else if (isFiveCard) 0.42f else 0.36f
    val minCardW = if (isTwoCard) 44f else if (isFiveCard) 30f else 34f
    val effectiveFactor = 1f + (count - 1) * (1f - maxOverlapFrac)

    val cardW = min(maxCardH * aspect, usableW / effectiveFactor).coerceAtLeast(minCardW)
    val cardH = min(maxCardH, cardW / aspect)

    val maxNegSpacing = if (isFiveCard) -cardW * 0.68f else -cardW * 0.65f
    val spacing = when {
        count == 1 -> 0f
        count * cardW + (count - 1) * idealSpacing <= usableW -> idealSpacing
        else -> ((usableW - count * cardW) / (count - 1).toFloat())
            .coerceIn(maxNegSpacing, idealSpacing)
    }

    val totalW = count * cardW + (count - 1) * spacing + fanSlack
    val rawCenter = (zoneLeft + zoneRight) / 2f
    val clampedCenter = if (zoneRight - zoneLeft >= totalW) {
        rawCenter.coerceIn(zoneLeft + totalW / 2f, zoneRight - totalW / 2f)
    } else {
        rawCenter
    }

    return NonOverlappingCardsLayout(
        cardWidthDp = cardW,
        cardHeightDp = cardH,
        cardSpacingDp = spacing,
        centerOffsetXDp = clampedCenter - safeW / 2f,
        totalWidthDp = totalW,
    )
}

internal fun computeWheelFadeAlpha(peekProgress: Float, isFolding: Boolean): Float {
    if (isFolding) return 0f
    if (peekProgress <= 0.05f) return 1f
    if (peekProgress >= 0.55f) return 0f
    return (1f - (peekProgress - 0.05f) / 0.50f).coerceIn(0f, 1f)
}

internal fun computeRealFeltWhisperText(
    isHeroTurn: Boolean,
    toCall: Long,
    hasCards: Boolean,
    postHandRemainingMs: Int,
    street: Street,
    isPaused: Boolean,
    tableTerminated: Boolean,
    heroSeated: Boolean,
    actingPlayerName: String?,
    seatedCount: Int,
): String = when {
    tableTerminated -> "Table closed"
    isPaused -> "Table paused"
    !heroSeated -> "Tap any '+ Sit' seat to join the table"
    isHeroTurn && toCall == 0L -> "Double-tap to check • Wheel ↑ Bet • Cards ↑ Fold"
    isHeroTurn && toCall > 0L -> "Wheel ↑ Call/Raise • Cards ↑ Fold"
    hasCards && street in listOf(Street.PREFLOP, Street.FLOP, Street.TURN, Street.RIVER) ->
        if (toCall == 0L) "Double-tap: Auto-Check • Cards ↑: Fold" else "Chip ↑: Auto-Call • Cards ↑: Fold"
    street == Street.SHOWDOWN && postHandRemainingMs > 0 -> "Next hand in ${formatCountdownSeconds(postHandRemainingMs)}s"
    street == Street.SHOWDOWN -> "Hand complete • Next hand dealing shortly"
    hasCards -> "Hold cards to peek"
    actingPlayerName != null -> "Waiting for $actingPlayerName to act..."
    seatedCount < 2 -> "Waiting for another player to sit..."
    else -> "Waiting for next hand..."
}

/**
 * Pure helper: clamps normalized resting wheel coordinates strictly to `[0f, 1f]` so the radial
 * wheel stays completely inside the bottom action felt at rest.
 */
internal fun clampWheelNormalizedPos(normX: Float, normY: Float): Pair<Float, Float> =
    normX.coerceIn(0f, 1f) to normY.coerceIn(0f, 1f)

/**
 * Pure helper: returns true when the player has dragged the radial wheel upward across the gold
 * divider rail onto the poker table side to commit a bet/call/raise.
 */
internal fun isWheelBetDraggedOntoTable(wheelCenterY: Float, dividerY: Float): Boolean =
    dividerY > 0f && wheelCenterY < dividerY

/**
 * Pure helper: returns true when a quick upward flick on the radial betting wheel exceeds
 * [velocityThresholdPxPerSec] and [minUpwardDistancePx] with upward-dominant motion, committing
 * the bet without requiring the user to drag all the way across the table divider.
 */
internal fun isUpwardFlickCommit(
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
        upward >= abs(dx) * 0.9f &&
        upwardVelocityPxPerSec >= velocityThresholdPxPerSec
}

/**
 * Pure responsive sizing helper for Hero's hole cards inside the bottom personal felt mat.
 * Expands cards to fill almost the entire action felt by default, and smoothly squeezes them
 * when contextual prompts (Show/Muck, Rabbit Hunt, RIT) need vertical room.
 */
internal fun computeFeltMatCardSize(
    matWidthDp: Float,
    matHeightDp: Float,
    cardCount: Int,
    hasContextualPrompt: Boolean,
    squeezeForWheel: Boolean = false,
): Pair<Float, Float> {
    val safeW = matWidthDp.coerceAtLeast(180f)
    val safeH = matHeightDp.coerceAtLeast(140f)
    return if (cardCount <= 2) {
        val targetH = if (hasContextualPrompt) {
            (safeH - 86f).coerceIn(110f, 176f)
        } else {
            (safeH - 34f).coerceIn(156f, 240f)
        }
        val maxWByMat = (safeW - 22f) / 1.84f
        val targetW = min(targetH * 0.72f, maxWByMat).coerceAtLeast(78f)
        val finalH = (targetW / 0.72f).coerceAtMost(targetH)
        targetW to finalH
    } else if (cardCount >= 5) {
        // PLO5 (5 cards): keep cards compact enough across 360dp+ width while preserving top-left rank/suit readability.
        val targetH = if (hasContextualPrompt) {
            (safeH - 90f).coerceIn(106f, 146f)
        } else {
            (safeH - 36f).coerceIn(148f, 214f)
        }
        val maxWByMat = (safeW - 16f) / 4.45f
        val targetW = min(targetH * 0.60f, maxWByMat).coerceAtLeast(52f)
        val finalH = targetH.coerceAtMost(targetW / 0.50f)
        targetW to finalH
    } else {
        // PLO4 (4 cards): keep cards tall so all 4 top-left rank/suit indices sit high in the
        // action felt above a right-hand thumb / radial wheel, squeezing only for contextual prompts.
        val targetH = if (hasContextualPrompt) {
            (safeH - 90f).coerceIn(112f, 162f)
        } else {
            (safeH - 36f).coerceIn(156f, 224f)
        }
        val maxWByMat = (safeW - 16f) / 3.82f
        val targetW = min(targetH * 0.62f, maxWByMat).coerceAtLeast(68f)
        val finalH = targetH.coerceAtMost(targetW / 0.50f)
        targetW to finalH
    }
}

/**
 * Pure state specification for the center chip of the radial betting wheel.
 */
internal data class RealWorldChipActionSpec(
    val title: String,
    val amountLabel: String,
    val actionKind: ActionKind,
    val commitAmount: Long,
    val chipColor: Color,
    val accentColor: Color,
    val stackLayers: Int,
    val commitCue: PokerCue,
)

/**
 * Pure radial preset wedge item for the bottom rim of [RadialBettingWheel].
 */
internal data class RadialPresetWedge(
    val label: String,
    val isCall: Boolean,
    val amount: Long,
)

/**
 * Computes the single unified chip action (`Bet`, `Call`, `Raise`, or `All-In`) for the current
 * betting state, or returns `null` when Hero cannot wager any chips.
 */
internal fun computeRealWorldChipSpec(
    toCall: Long,
    currentBet: Long,
    heroStack: Long,
    selectedRaise: Long,
    maxTotal: Long,
    maxStackTotal: Long = maxTotal,
    bigBlind: Long,
    raiseMode: Boolean,
    canRaise: Boolean,
    displayInBigBlinds: Boolean,
): RealWorldChipActionSpec? {
    val bbStep = bigBlind.coerceAtLeast(1L)
    if (toCall <= 0L) {
        if (!canRaise) return null
        val isAllIn = selectedRaise >= maxStackTotal
        val isRaise = currentBet > 0L
        val actionKind = when {
            isAllIn -> ActionKind.ALL_IN
            isRaise -> ActionKind.RAISE_TO
            else -> ActionKind.BET
        }
        val title = when {
            isAllIn -> "All-In"
            isRaise -> "Raise"
            else -> "Bet"
        }
        val amountLabel = formatChipAmount(selectedRaise, bbStep, displayInBigBlinds)
        val chipColor = pokerBetChipColor(selectedRaise, bbStep)
        val accentColor = if (isAllIn) PokerColors.Gold else Color(0xFF4ADE80)
        val layers = when {
            isAllIn -> 4
            selectedRaise >= bbStep * 8 -> 3
            selectedRaise >= bbStep * 3 -> 2
            else -> 1
        }
        return RealWorldChipActionSpec(
            title = title,
            amountLabel = amountLabel,
            actionKind = actionKind,
            commitAmount = selectedRaise,
            chipColor = chipColor,
            accentColor = accentColor,
            stackLayers = layers,
            commitCue = if (isAllIn) PokerCue.ALL_IN else PokerCue.CHIP_BET,
        )
    }

    val isRaising = raiseMode && canRaise
    val callAmt = toCall.coerceAtMost(heroStack)
    val isAllIn = if (isRaising) selectedRaise >= maxStackTotal else callAmt >= heroStack
    val actionKind = when {
        isAllIn -> ActionKind.ALL_IN
        isRaising -> ActionKind.RAISE_TO
        else -> ActionKind.CALL
    }
    val title = when {
        isAllIn -> "All-In"
        isRaising -> "Raise"
        else -> "Call"
    }
    val commitAmt = if (isRaising) selectedRaise else callAmt
    val amountLabel = formatChipAmount(commitAmt, bbStep, displayInBigBlinds)
    val chipColor = pokerBetChipColor(if (isRaising) selectedRaise else maxOf(currentBet, callAmt), bbStep)
    val accentColor = when {
        isAllIn -> PokerColors.Gold
        !isRaising -> Color(0xFF34D399)
        else -> PokerColors.Gold
    }
    val layers = when {
        isAllIn -> 4
        commitAmt >= bbStep * 8 -> 3
        commitAmt >= bbStep * 3 -> 2
        else -> 1
    }
    val commitCue = when {
        isAllIn -> PokerCue.ALL_IN
        isRaising -> PokerCue.CHIP_BET
        else -> PokerCue.CHIP_CALL
    }
    return RealWorldChipActionSpec(
        title = title,
        amountLabel = amountLabel,
        actionKind = actionKind,
        commitAmount = commitAmt,
        chipColor = chipColor,
        accentColor = accentColor,
        stackLayers = layers,
        commitCue = commitCue,
    )
}

internal const val RADIAL_ARC_START_DEG = 205f
internal const val RADIAL_ARC_SWEEP_DEG = 130f
internal const val RADIAL_WEDGE_START_DEG = 26f
internal const val RADIAL_WEDGE_SWEEP_DEG = 128f

/**
 * Pure helper: maps a normalized touch angle in `[0, 360)` (0 = right, 90 = bottom, 180 = left,
 * 270 = top) onto the top slider arc fraction `0f..1f`. Returns `null` if outside the top arc band.
 */
internal fun computeArcFractionFromAngle(angleDeg: Float): Float? {
    val norm = ((angleDeg % 360f) + 360f) % 360f
    if (norm < 185f || norm > 355f) return null
    val clamped = norm.coerceIn(RADIAL_ARC_START_DEG, RADIAL_ARC_START_DEG + RADIAL_ARC_SWEEP_DEG)
    return ((clamped - RADIAL_ARC_START_DEG) / RADIAL_ARC_SWEEP_DEG).coerceIn(0f, 1f)
}

/**
 * Pure helper for continuous arc-slider dragging: maps `205f..335f` -> `0f..1f`, clamping left
 * overflow (`90f..205f`) -> `0f` and right overflow (`335f..360f`, `0f..90f`) -> `1f`, so dragging
 * past either arc end smoothly holds min or max.
 */
internal fun computeContinuousArcDragFraction(angleDeg: Float): Float {
    val norm = ((angleDeg % 360f) + 360f) % 360f
    return when {
        norm in 90f..RADIAL_ARC_START_DEG -> 0f
        norm >= (RADIAL_ARC_START_DEG + RADIAL_ARC_SWEEP_DEG) || norm < 90f -> 1f
        else -> ((norm - RADIAL_ARC_START_DEG) / RADIAL_ARC_SWEEP_DEG).coerceIn(0f, 1f)
    }
}

/**
 * Pure helper: maps a normalized touch angle in `[0, 360)` onto one of [wedgeCount] bottom preset
 * wedges (indexed left-to-right from `148°` down to `32°`). Returns `-1` if outside the bottom band.
 */
internal fun computeRadialWedgeIndex(angleDeg: Float, wedgeCount: Int): Int {
    if (wedgeCount <= 0) return -1
    val norm = ((angleDeg % 360f) + 360f) % 360f
    val endDeg = RADIAL_WEDGE_START_DEG + RADIAL_WEDGE_SWEEP_DEG
    if (norm < RADIAL_WEDGE_START_DEG || norm > endDeg) return -1
    val fromLeft = (endDeg - norm) / RADIAL_WEDGE_SWEEP_DEG
    return (fromLeft * wedgeCount).toInt().coerceIn(0, wedgeCount - 1)
}

/**
 * Builds up to 4 roomy preset wedges (`32°` each) for the bottom rim of [RadialBettingWheel].
 * - Facing a bet (`toCall > 0`): `Call` + 3 raises (e.g. `Call · Min · 3x · All`, `Call · 3x · Pot · All`, `Call · 1/2 · 3/4 · Pot`)
 * - Free to bet (`toCall == 0`): up to 4 presets (e.g. `1/3 · 1/2 · Pot · All`, `1/3 · 1/2 · 3/4 · Pot`)
 */
internal fun buildRadialPresetWedges(
    toCall: Long,
    presets: List<BetSizingPreset>,
): List<RadialPresetWedge> {
    val compact = { label: String ->
        when (label) {
            "⅓ Pot" -> "1/3"
            "½ Pot" -> "1/2"
            "¾ Pot" -> "3/4"
            "All-In" -> "All"
            else -> label
        }
    }
    return if (toCall > 0L) {
        val hasMinAndAll = presets.size == 4 && presets.first().label == "Min" && presets.last().label == "All-In"
        val picked = when {
            presets.size <= 3 -> presets
            hasMinAndAll -> listOf(presets[0], presets[1], presets[3]) // [Min, 3x, All-In]
            presets.size == 4 -> presets.drop(1) // [Min, 1/2, 3/4, Pot] -> [1/2, 3/4, Pot]; [2.5x, 3x, Pot, All] -> [3x, Pot, All]
            else -> listOf(presets[1], presets[presets.size - 2], presets.last()) // e.g. [1/2, Pot, All]
        }
        buildList {
            add(RadialPresetWedge(label = "Call", isCall = true, amount = toCall))
            picked.forEach { add(RadialPresetWedge(label = compact(it.label), isCall = false, amount = it.amount)) }
        }
    } else {
        val picked = when {
            presets.size <= 4 -> presets
            else -> listOf(presets[1], presets[2], presets[presets.size - 2], presets.last()) // e.g. [1/2, 3/4, Pot, All]
        }
        picked.map { RadialPresetWedge(label = compact(it.label), isCall = false, amount = it.amount) }
    }
}

internal fun isRadialWedgeSelected(
    index: Int,
    wedge: RadialPresetWedge,
    raiseMode: Boolean,
    selectedWedgeIndex: Int?,
): Boolean = if (wedge.isCall) !raiseMode else (raiseMode && selectedWedgeIndex == index)

internal fun isPreActionCompactChipMode(
    isHeroTurn: Boolean,
    preActionActive: Boolean,
    toCall: Long,
): Boolean = !isHeroTurn && preActionActive && toCall > 0L

internal fun computePreActionChipSizeDp(wheelSizeDp: Float): Float =
    min(wheelSizeDp, (wheelSizeDp * 0.72f).coerceIn(112f, 128f))

// -----------------------------------------------------------------------------
// Poker-Pro Non-Linear Wheel Sizing Math
// -----------------------------------------------------------------------------

internal data class ArcLandmark(
    val label: String,
    val amount: Long,
    val fraction: Float,
    val isPrimary: Boolean = false,
)

internal fun computePotRaiseAmount(
    currentBet: Long,
    potTotal: Long,
    playerStreetBet: Long,
    bigBlind: Long,
): Long {
    val safeBb = maxOf(1L, bigBlind)
    val callAmt = maxOf(0L, currentBet - playerStreetBet)
    val potAfterCall = maxOf(safeBb, potTotal + callAmt)
    return currentBet + potAfterCall
}

private fun roundToStep(value: Long, step: Long): Long {
    if (step <= 1L) return value
    return ((value + step / 2L) / step) * step
}

private data class ArcBreakpoints(
    val usePiecewise: Boolean,
    val p1: Long,
    val p25: Long,
    val f1: Float,
    val f2: Float,
)

private fun arcBreakpoints(
    minRaise: Long,
    maxTotal: Long,
    potRaiseAmount: Long,
    currentBet: Long,
    bigBlind: Long,
    isPlo4: Boolean,
): ArcBreakpoints {
    if (isPlo4 || maxTotal <= minRaise || potRaiseAmount <= minRaise || maxTotal <= potRaiseAmount) {
        return ArcBreakpoints(false, maxTotal, maxTotal, 1.0f, 1.0f)
    }
    val potUnit = maxOf(maxOf(1L, bigBlind), potRaiseAmount - currentBet)
    val p25 = currentBet + (potUnit * 2.5).roundToInt().toLong()
    return if (maxTotal <= p25) {
        ArcBreakpoints(true, potRaiseAmount, maxTotal, 0.60f, 1.0f)
    } else {
        ArcBreakpoints(true, potRaiseAmount, p25, 0.45f, 0.82f)
    }
}

internal fun computeArcFractionFromAmount(
    amount: Long,
    minRaise: Long,
    maxTotal: Long,
    potRaiseAmount: Long,
    currentBet: Long,
    bigBlind: Long,
    isPlo4: Boolean,
): Float {
    if (maxTotal <= minRaise) return 0f
    val clamped = amount.coerceIn(minRaise, maxTotal)
    val bp = arcBreakpoints(minRaise, maxTotal, potRaiseAmount, currentBet, bigBlind, isPlo4)
    if (!bp.usePiecewise) {
        return ((clamped - minRaise).toFloat() / (maxTotal - minRaise).toFloat()).coerceIn(0f, 1f)
    }
    if (clamped <= bp.p1) {
        val denom = maxOf(1L, bp.p1 - minRaise)
        return ((clamped - minRaise).toFloat() / denom.toFloat()) * bp.f1
    }
    if (clamped <= bp.p25 || bp.f2 >= 1.0f) {
        val denom = maxOf(1L, bp.p25 - bp.p1)
        return bp.f1 + ((clamped - bp.p1).toFloat() / denom.toFloat()) * (bp.f2 - bp.f1)
    }
    val denom = maxOf(1L, maxTotal - bp.p25)
    return bp.f2 + ((clamped - bp.p25).toFloat() / denom.toFloat()) * (1.0f - bp.f2)
}

internal fun computeArcLandmarks(
    minRaise: Long,
    maxTotal: Long,
    potRaiseAmount: Long,
    currentBet: Long,
    bigBlind: Long,
    street: Street,
    isPlo4: Boolean,
): List<ArcLandmark> {
    if (maxTotal <= minRaise) return emptyList()
    val safeBb = maxOf(1L, bigBlind)
    val potUnit = maxOf(safeBb, potRaiseAmount - currentBet)
    val candidates: List<Triple<String, Long, Boolean>> = if (street == Street.PREFLOP && !isPlo4) {
        if (currentBet <= safeBb) {
            listOf(
                Triple("2.2x", roundToStep((safeBb * 22L) / 10L, maxOf(1L, safeBb / 10L)), false),
                Triple("2.5x", roundToStep((safeBb * 25L) / 10L, maxOf(1L, safeBb / 10L)), false),
                Triple("3x", safeBb * 3L, false),
                Triple("4x", safeBb * 4L, true),
                Triple("1.5x Pot", currentBet + (potUnit * 1.5).roundToInt().toLong(), false),
                Triple("2x Pot", currentBet + potUnit * 2L, false),
            )
        } else {
            listOf(
                Triple("2.5x", (currentBet * 25L) / 10L, false),
                Triple("3x", currentBet * 3L, false),
                Triple("Pot", potRaiseAmount, true),
                Triple("1.5x", currentBet + (potUnit * 1.5).roundToInt().toLong(), false),
                Triple("2x", currentBet + potUnit * 2L, false),
            )
        }
    } else {
        buildList {
            add(Triple("1/3", currentBet + potUnit / 3L, false))
            add(Triple("1/2", currentBet + potUnit / 2L, false))
            add(Triple("2/3", currentBet + (potUnit * 2L) / 3L, false))
            add(Triple("3/4", currentBet + (potUnit * 3L) / 4L, false))
            add(Triple("Pot", potRaiseAmount, true))
            if (!isPlo4) {
                add(Triple("1.25x", currentBet + (potUnit * 1.25).roundToInt().toLong(), false))
                add(Triple("1.5x", currentBet + (potUnit * 1.5).roundToInt().toLong(), false))
                add(Triple("2x", currentBet + potUnit * 2L, false))
            }
        }
    }

    val seen = HashSet<Long>()
    return candidates.mapNotNull { (label, rawAmt, isPrimary) ->
        if (rawAmt <= minRaise || rawAmt >= maxTotal || !seen.add(rawAmt)) {
            null
        } else {
            ArcLandmark(
                label = label,
                amount = rawAmt,
                fraction = computeArcFractionFromAmount(rawAmt, minRaise, maxTotal, potRaiseAmount, currentBet, safeBb, isPlo4),
                isPrimary = isPrimary,
            )
        }
    }.sortedBy { it.fraction }
}

internal fun computeArcAmountFromFraction(
    fraction: Float,
    minRaise: Long,
    maxTotal: Long,
    potRaiseAmount: Long,
    currentBet: Long,
    bigBlind: Long,
    isPlo4: Boolean,
    street: Street,
    enableMagneticSnap: Boolean = true,
): Long {
    if (maxTotal <= minRaise) return minRaise
    val f = fraction.coerceIn(0f, 1f)
    if (f <= 0.002f) return minRaise
    if (f >= 0.998f) return maxTotal

    if (enableMagneticSnap) {
        val landmarks = computeArcLandmarks(minRaise, maxTotal, potRaiseAmount, currentBet, bigBlind, street, isPlo4)
        val nearest = landmarks.minByOrNull { abs(it.fraction - f) }
        if (nearest != null && abs(nearest.fraction - f) <= 0.015f) {
            return nearest.amount.coerceIn(minRaise, maxTotal)
        }
    }

    val safeBb = maxOf(1L, bigBlind)
    val potUnit = maxOf(safeBb, potRaiseAmount - currentBet)
    val bp = arcBreakpoints(minRaise, maxTotal, potRaiseAmount, currentBet, safeBb, isPlo4)
    val raw: Long
    val step: Long
    when {
        !bp.usePiecewise -> {
            raw = minRaise + ((maxTotal - minRaise) * f.toDouble()).roundToInt().toLong()
            step = safeBb
        }
        f <= bp.f1 -> {
            val localF = (f / bp.f1).toDouble()
            raw = minRaise + ((bp.p1 - minRaise) * localF).roundToInt().toLong()
            step = safeBb
        }
        f <= bp.f2 || bp.f2 >= 1.0f -> {
            val localF = ((f - bp.f1) / maxOf(0.001f, bp.f2 - bp.f1)).toDouble()
            raw = bp.p1 + ((bp.p25 - bp.p1) * localF).roundToInt().toLong()
            val fivePctPot = (potUnit * 0.05).roundToInt().toLong()
            step = maxOf(safeBb, roundToStep(fivePctPot, safeBb))
        }
        else -> {
            val localF = ((f - bp.f2) / maxOf(0.001f, 1.0f - bp.f2)).toDouble()
            raw = bp.p25 + ((maxTotal - bp.p25) * localF).roundToInt().toLong()
            val fifteenPctPot = (potUnit * 0.15).roundToInt().toLong()
            step = maxOf(safeBb, roundToStep(fifteenPctPot, safeBb))
        }
    }

    if (raw >= maxTotal - step / 2L) return maxTotal
    val snapped = minRaise + ((raw - minRaise + step / 2L) / step) * step
    return snapped.coerceIn(minRaise, maxTotal)
}

internal fun computeAdaptiveStepAmount(
    currentAmount: Long,
    direction: Int,
    minRaise: Long,
    maxTotal: Long,
    potRaiseAmount: Long,
    currentBet: Long,
    bigBlind: Long,
    isPlo4: Boolean,
): Long {
    if (maxTotal <= minRaise) return minRaise
    val safeBb = maxOf(1L, bigBlind)
    val clamped = currentAmount.coerceIn(minRaise, maxTotal)
    if (isPlo4 || maxTotal <= potRaiseAmount) {
        return (clamped + direction.toLong() * safeBb).coerceIn(minRaise, maxTotal)
    }
    val potUnit = maxOf(safeBb, potRaiseAmount - currentBet)
    val overbetStops = listOf(1.0, 1.25, 1.5, 1.75, 2.0, 2.5, 3.0, 4.0)
        .map { mult -> minOf(maxTotal, currentBet + (potUnit * mult).roundToInt().toLong()) } + maxTotal

    return if (direction > 0) {
        if (clamped < potRaiseAmount) {
            minOf(potRaiseAmount, clamped + safeBb)
        } else {
            overbetStops.firstOrNull { it > clamped } ?: maxTotal
        }
    } else {
        if (clamped <= potRaiseAmount) {
            maxOf(minRaise, clamped - safeBb)
        } else {
            overbetStops.reversed().firstOrNull { it < clamped } ?: maxOf(minRaise, potRaiseAmount)
        }
    }
}

internal fun buildOverbetPresetWedges(
    minRaise: Long,
    maxTotal: Long,
    potRaiseAmount: Long,
    currentBet: Long,
    bigBlind: Long,
    isPlo4: Boolean,
): List<RadialPresetWedge> {
    if (isPlo4 || maxTotal <= potRaiseAmount) return emptyList()
    val safeBb = maxOf(1L, bigBlind)
    val potUnit = maxOf(safeBb, potRaiseAmount - currentBet)
    val candidates = listOf(
        "1.25x" to (currentBet + (potUnit * 1.25).roundToInt().toLong()),
        "1.5x" to (currentBet + (potUnit * 1.5).roundToInt().toLong()),
        "2x" to (currentBet + potUnit * 2L),
    )
    val seen = HashSet<Long>()
    return buildList {
        candidates.forEach { (label, amt) ->
            if (amt > minRaise && amt < maxTotal && seen.add(amt)) {
                add(RadialPresetWedge(label = label, isCall = false, amount = amt))
            }
        }
        add(RadialPresetWedge(label = "All", isCall = false, amount = maxTotal))
    }
}

internal fun formatLiveSizingBadge(
    amount: Long,
    currentBet: Long,
    potTotal: Long,
    playerStreetBet: Long,
    bigBlind: Long,
    street: Street,
    maxTotal: Long,
    isPlo4: Boolean,
): String {
    if (amount >= maxTotal && !isPlo4) return "ALL-IN"
    val safeBb = maxOf(1L, bigBlind)
    val callAmt = maxOf(0L, currentBet - playerStreetBet)
    val potAfterCall = maxOf(safeBb, potTotal + callAmt)

    if (street == Street.PREFLOP && !isPlo4) {
        return if (currentBet <= safeBb) {
            val mult = amount.toDouble() / safeBb.toDouble()
            String.format(Locale.US, "%.1fx BB", mult).replace(".0x", "x")
        } else {
            val mult = amount.toDouble() / maxOf(1L, currentBet).toDouble()
            val potPct = ((amount - currentBet).toDouble() / potAfterCall.toDouble() * 100.0).roundToInt().coerceAtLeast(0)
            String.format(Locale.US, "%.1fx • %d%% Pot", mult, potPct).replace(".0x", "x")
        }
    }

    val ratio = maxOf(0L, amount - currentBet).toDouble() / potAfterCall.toDouble()
    if (ratio >= 0.99) {
        if (abs(ratio - 1.0) <= 0.02) return "Pot"
        return String.format(Locale.US, "%.2fx Pot", ratio)
            .replace(".00x", "x")
            .replace("0x", "x")
    }
    val pct = (ratio * 100.0).roundToInt().coerceAtLeast(0)
    return "$pct% Pot"
}

/**
 * Pokerrrr-style Split-Screen Real-World Felt container:
 * - Top ~56%: Live poker table arena ([tableContent]).
 * - Crisp metallic gold divider rail separating table from Hero's personal felt mat.
 * - Bottom ~44%: Rich green personal felt mat with FULL-AREA fanned hole cards (auto-squeezing
 *   smoothly only when contextual prompts appear), Royal Navy card backs for high contrast,
 *   double-tap-to-check anywhere on the mat/cards, and slide-up-to-muck.
 * - Movable [RadialBettingWheel] confined strictly INSIDE the action felt at rest; user can
 *   reposition it anywhere in the action felt (remembered via [onSaveWheelPosition]) or drag
 *   it upward across the gold divider onto the table side to bet!
 */
internal fun computeRealWorldSplitHeightsDp(
    totalWidthDp: Float,
    totalHeightDp: Float,
): Pair<Float, Float> {
    val tableFraction = if (totalWidthDp > totalHeightDp) 0.62f else 0.55f
    val rawMatHeight = maxOf(168f, totalHeightDp - totalHeightDp * tableFraction - 2.5f)
    val matHeight = minOf(300f, minOf(rawMatHeight, maxOf(150f, totalHeightDp * 0.48f)))
    val tableHeight = (totalHeightDp - matHeight - 2.5f).coerceAtLeast(0f)
    return tableHeight to matHeight
}

@Composable
fun RealWorldSplitTableLayout(
    state: TableUiState,
    displayPrefs: GameplayDisplayPrefs,
    feedback: PokerFeedbackEngine,
    onAction: (ActionKind, Long) -> Unit,
    onRit: (Boolean) -> Unit,
    onShowCards: (ShowMask, Int) -> Unit,
    onRabbitHunt: () -> Unit,
    onOpenTopUp: () -> Unit,
    rebuyCtaLabel: String = "Rebuy Chips",
    onToggleSitOut: (Boolean) -> Unit = {},
    onActivateTimebank: () -> Unit = {},
    onSetPreAction: (PreActionKind, Long) -> Unit = { _, _ -> },
    onOpenGuide: () -> Unit = {},
    onBottomMatHeightChanged: (Int) -> Unit = {},
    onSaveWheelPosition: (Float, Float) -> Unit,
    onHeroFoldKinematics: (FoldGestureKinematics) -> Unit = {},
    onHeroChipActionKinematics: (ChipGestureKinematics) -> Unit = {},
    tableContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hero = state.heroSeat
    val toCall = if (hero != null) (state.currentBet - hero.streetBet).coerceAtLeast(0L) else 0L
    val maxStackTotal = if (hero != null) hero.stack + hero.streetBet else 0L
    val maxTotal = if (hero != null) {
        computeMaxLegalStreetBet(
            variant = state.variant,
            currentBet = state.currentBet,
            playerStreetBet = hero.streetBet,
            heroStack = hero.stack,
            potTotal = state.potTotal,
        )
    } else {
        0L
    }
    val allowAllIn = maxTotal >= maxStackTotal
    val minRaise = state.minRaiseTo
        .coerceAtLeast(state.currentBet + state.bigBlind)
        .coerceAtMost(maxTotal)
    val canRaise = hero != null && computeCanRaise(
        maxTotal = maxTotal,
        currentBet = state.currentBet,
        heroSeat = hero.seat,
        seats = state.seats,
    )
    val bbStep = state.bigBlind.coerceAtLeast(1L)
    val enabled = state.pendingActionMsgId == null

    var raiseMode by remember(state.handId, state.turnToken, toCall) {
        mutableStateOf(toCall == 0L)
    }
    var sliderValue by remember(state.handId, state.turnToken, minRaise, maxTotal) {
        mutableFloatStateOf(minRaise.toFloat())
    }
    var showOverbetBank by remember(state.handId, state.turnToken) {
        mutableStateOf(false)
    }
    var selectedWedgeIndex by remember(state.handId, state.turnToken, toCall == 0L, showOverbetBank) {
        mutableStateOf<Int?>(null)
    }
    var isScrubbingArc by remember(state.handId, state.turnToken) {
        mutableStateOf(false)
    }
    var customKeypadOpen by remember(state.handId, state.turnToken) {
        mutableStateOf(false)
    }
    val selectedRaise = sliderValue.roundToInt().toLong().coerceIn(minRaise, maxTotal)
    val isPlo4 = state.variant.isOmaha
    val potRaiseAmount = computePotRaiseAmount(
        currentBet = state.currentBet,
        potTotal = state.potTotal,
        playerStreetBet = hero?.streetBet ?: 0L,
        bigBlind = bbStep,
    )
    val presets = remember(
        state.variant,
        state.street,
        state.currentBet,
        state.potTotal,
        state.bigBlind,
        minRaise,
        maxTotal,
        allowAllIn,
        hero?.streetBet,
        canRaise,
    ) {
        if (canRaise) {
            computeBetSizingPresets(
                street = state.street,
                currentBet = state.currentBet,
                potTotal = state.potTotal,
                bigBlind = state.bigBlind,
                minRaise = minRaise,
                maxTotal = maxTotal,
                allowAllIn = allowAllIn,
                variant = state.variant,
                playerStreetBet = hero.streetBet,
            )
        } else {
            emptyList()
        }
    }
    val preActionActive = state.canShowPreActions() && hero != null && enabled
    val standardWedges = remember(toCall, presets, state.isHeroTurn) {
        if (state.isHeroTurn) buildRadialPresetWedges(toCall, presets) else emptyList()
    }
    val overbetWedges = remember(minRaise, maxTotal, potRaiseAmount, state.currentBet, bbStep, isPlo4, state.isHeroTurn) {
        if (state.isHeroTurn) {
            buildOverbetPresetWedges(minRaise, maxTotal, potRaiseAmount, state.currentBet, bbStep, isPlo4)
        } else {
            emptyList()
        }
    }
    val hasOverbetBank = overbetWedges.isNotEmpty()
    val wedges = if (showOverbetBank && hasOverbetBank) overbetWedges else standardWedges
    val arcLandmarks = remember(minRaise, maxTotal, potRaiseAmount, state.currentBet, bbStep, state.street, isPlo4, canRaise, state.isHeroTurn) {
        if (canRaise && state.isHeroTurn) {
            computeArcLandmarks(minRaise, maxTotal, potRaiseAmount, state.currentBet, bbStep, state.street, isPlo4)
        } else {
            emptyList()
        }
    }
    val liveSizingBadge = formatLiveSizingBadge(
        amount = selectedRaise,
        currentBet = state.currentBet,
        potTotal = state.potTotal,
        playerStreetBet = hero?.streetBet ?: 0L,
        bigBlind = bbStep,
        street = state.street,
        maxTotal = maxTotal,
        isPlo4 = isPlo4,
    )

    val chipSpec = when {
        hero != null && state.isHeroTurn -> computeRealWorldChipSpec(
            toCall = toCall,
            currentBet = state.currentBet,
            heroStack = hero.stack,
            selectedRaise = selectedRaise,
            maxTotal = maxTotal,
            maxStackTotal = maxStackTotal,
            bigBlind = bbStep,
            raiseMode = raiseMode,
            canRaise = canRaise,
            displayInBigBlinds = displayPrefs.displayInBigBlinds,
        )
        preActionActive && toCall > 0L && hero != null -> computeRealWorldChipSpec(
            toCall = toCall,
            currentBet = state.currentBet,
            heroStack = hero.stack,
            selectedRaise = selectedRaise,
            maxTotal = maxTotal,
            maxStackTotal = maxStackTotal,
            bigBlind = bbStep,
            raiseMode = false,
            canRaise = false,
            displayInBigBlinds = displayPrefs.displayInBigBlinds,
        )
        else -> null
    }

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val matCheckRipple = remember { Animatable(0f) }
    var matTapOffset by remember { mutableStateOf(Offset.Zero) }
    var lastDoubleTapCheckMs by remember(state.handId) { mutableLongStateOf(0L) }
    var tier1HeightPx by remember { mutableStateOf(0) }
    var selectedShowMask by remember(state.handId) { mutableStateOf(0) }

    // Live wheel drag state (for repositioning inside action felt OR dragging onto table to bet)
    val wheelDragX = remember { Animatable(0f) }
    val wheelDragY = remember { Animatable(0f) }
    val wheelTossRot = remember { Animatable(0f) }
    val wheelTossScale = remember { Animatable(1f) }
    val wheelTossAlpha = remember { Animatable(1f) }
    var wheelDragBanner by remember { mutableStateOf<String?>(null) }
    var wheelOverTable by remember { mutableStateOf(false) }
    var bannerWidthPx by remember { mutableStateOf(0) }
    var cardPeekProgress by remember(state.handId) { mutableFloatStateOf(0f) }
    var cardFoldDragging by remember(state.handId) { mutableStateOf(false) }
    val wheelFadeAlpha by animateFloatAsState(
        targetValue = computeWheelFadeAlpha(cardPeekProgress, cardFoldDragging),
        animationSpec = tween(100),
        label = "wheelFadeAlpha",
    )

    LaunchedEffect(state.handId) {
        wheelDragX.snapTo(0f)
        wheelDragY.snapTo(0f)
        wheelTossRot.snapTo(0f)
        wheelTossScale.snapTo(1f)
        wheelTossAlpha.snapTo(1f)
        wheelDragBanner = null
        wheelOverTable = false
    }

    val isRitEligible = hero != null && (state.ritEligibleSeats.isEmpty() || hero.seat in state.ritEligibleSeats)
    val hasCardsInHand = hero != null && (hero.holeCards.isNotEmpty() || hero.holeCardCount > 0)
    val heroAlreadyShown = hero != null && hero.seat in state.showdownRevealedSeats
    val showMuckPending = computeShowMuckPending(state, hero)
    val alreadyShownMask = computeShowMuckRevealedMask(state)
    androidx.compose.runtime.LaunchedEffect(showMuckPending) {
        if (!showMuckPending) selectedShowMask = 0
    }
    val heroMucked = hero != null &&
        state.street == Street.SHOWDOWN &&
        state.showMuckDecidedHandId == state.handId &&
        state.showMuckChoice == ShowMask.MUCK
    val showRebuyCta = computeShowCashRebuyCta(
        inTournamentMode = state.inTournamentMode,
        isQuickSeat = state.isQuickSeat,
        heroStack = hero?.stack,
        heroStatus = hero?.status,
        isHeroTurn = state.isHeroTurn,
        isPaused = state.isPaused,
        tableTerminated = state.tableTerminated,
        street = state.street,
        heroHasHoleCards = hasCardsInHand,
    )
    val showImBackCta = hero != null &&
        hero.status == SeatStatus.SITTING_OUT &&
        !showRebuyCta &&
        !state.tableTerminated
    val canDoubleTapCheck = hero != null && (state.isHeroTurn || preActionActive) && toCall == 0L && enabled
    fun triggerDoubleTapCheck(tapPos: Offset?) {
        if (!canDoubleTapCheck) return
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastDoubleTapCheckMs < 400L) return
        lastDoubleTapCheckMs = nowMs
        feedback.play(
            PokerCue.CHECK_KNOCK,
            displayPrefs.soundEffectsEnabled,
            displayPrefs.hapticsEnabled,
        )
        if (tapPos != null) {
            matTapOffset = tapPos
            scope.launch {
                matCheckRipple.snapTo(0.05f)
                matCheckRipple.animateTo(1f, tween(280))
                matCheckRipple.snapTo(0f)
            }
        }
        if (state.isHeroTurn) {
            onAction(ActionKind.CHECK, 0L)
        } else if (preActionActive && toCall == 0L) {
            val nextKind = if (state.viewerPreAction == PreActionKind.PRE_ACTION_CHECK) {
                PreActionKind.PRE_ACTION_NONE
            } else {
                PreActionKind.PRE_ACTION_CHECK
            }
            onSetPreAction(nextKind, 0L)
        }
    }
    val showHeroTurnTimer = state.isHeroTurn && state.turnRemainingMs > 0
    val hasQueuedPreAction = preActionActive && state.viewerPreAction != PreActionKind.PRE_ACTION_NONE
    val hasPrompt = showHeroTurnTimer ||
        showImBackCta ||
        hasQueuedPreAction ||
        (state.ritOffered && isRitEligible) ||
        state.rabbitHuntAvailable ||
        showMuckPending

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val (tableHeightValDp, matHeightValDp) = computeRealWorldSplitHeightsDp(
            totalWidthDp = maxWidth.value,
            totalHeightDp = maxHeight.value,
        )
        val dividerYPx = with(density) { tableHeightValDp.dp.toPx() }
        val matHeightDp = matHeightValDp.dp
        val minTier1Dp = if (hasPrompt) 44f else 0f
        val measuredTier1Dp = if (hasPrompt) with(density) { tier1HeightPx.toDp().value } else 0f
        val tier1ReservedDp = max(minTier1Dp, measuredTier1Dp)
        val tier3HeightDp = 24f
        val middlePlayHeightDp = (matHeightDp.value - tier1ReservedDp - tier3HeightDp).coerceAtLeast(72f)
        val cardCount = hero?.holeCards?.size ?: 2
        val avoidWheelOverlap = !displayPrefs.hideHoleCardsByDefault
        val effectiveMatWidthDp = maxWidth.value.coerceAtMost(720f)
        val effectiveMatWidthPx = with(density) { effectiveMatWidthDp.dp.toPx() }
        val matSideInsetPx = ((totalWidthPx - effectiveMatWidthPx) * 0.5f).coerceAtLeast(0f)
        val wheelSizeDp = computeRadialWheelSizeDp(
            matWidthDp = effectiveMatWidthDp,
            playHeightDp = middlePlayHeightDp,
            cardCount = cardCount,
            avoidWheelOverlap = avoidWheelOverlap,
        ).dp
        val wheelSizePx = with(density) { wheelSizeDp.toPx() }

        // Strict resting bounds for RadialBettingWheel INSIDE Tier 2 of the personal felt mat
        val padXPx = with(density) { 8.dp.toPx() }
        val padTopPx = with(density) { (tier1ReservedDp + 4f).dp.toPx() }
        val padBottomPx = with(density) { (tier3HeightDp + 4f).dp.toPx() }
        val minWheelX = matSideInsetPx + padXPx
        val maxWheelX = (matSideInsetPx + effectiveMatWidthPx - wheelSizePx - padXPx).coerceAtLeast(minWheelX)
        val minWheelY = (dividerYPx + padTopPx).coerceAtMost(totalHeightPx - wheelSizePx - padBottomPx)
        val maxWheelY = (totalHeightPx - wheelSizePx - padBottomPx).coerceAtLeast(minWheelY)

        val (clampedNormX, clampedNormY) = clampWheelNormalizedPos(
            displayPrefs.radialWheelPosX,
            displayPrefs.radialWheelPosY,
        )
        val restingWheelX = minWheelX + clampedNormX * (maxWheelX - minWheelX)
        val restingWheelY = minWheelY + clampedNormY * (maxWheelY - minWheelY)
        val wheelLeftDp = with(density) { restingWheelX.toDp().value }

        // Responsive hole card dimensions: unchanged centered big cards when hidden by default;
        // side-by-side non-overlapping beside wheel only when cards are shown face up.
        val cardsLayout = computeNonOverlappingCardsLayout(
            matWidthDp = effectiveMatWidthDp,
            playHeightDp = middlePlayHeightDp,
            cardCount = cardCount,
            hasContextualPrompt = hasPrompt,
            wheelVisible = chipSpec != null,
            wheelLeftDp = wheelLeftDp,
            wheelSizeDp = wheelSizeDp.value,
            avoidWheelOverlap = avoidWheelOverlap,
        )
        val animatedCardW by animateDpAsState(
            targetValue = cardsLayout.cardWidthDp.dp,
            animationSpec = tween(180),
            label = "feltCardW",
        )
        val animatedCardH by animateDpAsState(
            targetValue = cardsLayout.cardHeightDp.dp,
            animationSpec = tween(180),
            label = "feltCardH",
        )
        val animatedCardSpacing by animateDpAsState(
            targetValue = cardsLayout.cardSpacingDp.dp,
            animationSpec = tween(180),
            label = "feltCardSpacing",
        )
        val cardsHorizontalBiasOffsetDp by animateDpAsState(
            targetValue = cardsLayout.centerOffsetXDp.dp,
            animationSpec = tween(180),
            label = "feltCardsBiasX",
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top Poker Table Arena (matches iOS 300dp mat cap so the felt breathes on tall screens)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(tableHeightValDp.dp)
                    .pointerInput(canDoubleTapCheck, displayPrefs.hapticsEnabled, displayPrefs.soundEffectsEnabled) {
                        if (!canDoubleTapCheck) return@pointerInput
                        detectTapGestures(
                            onDoubleTap = {
                                triggerDoubleTapCheck(null)
                            },
                        )
                    },
            ) {
                tableContent()
            }

            // 2. Crisp Metallic Gold Rail Divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF5D4422),
                                Color(0xFFE0BC72),
                                Color(0xFFF6DCA0),
                                Color(0xFFE0BC72),
                                Color(0xFF5D4422),
                            ),
                        ),
                    ),
            )

            // 3. Bottom Personal Felt Mat (capped at 300dp to match iOS) — disciplined 3-tier vertical layout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(matHeightDp)
                    .onSizeChanged { onBottomMatHeightChanged(it.height) }
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1F5A42),
                                Color(0xFF164330),
                                Color(0xFF0E2E20),
                            ),
                        ),
                    )
                    .pointerInput(canDoubleTapCheck, displayPrefs.hapticsEnabled, displayPrefs.soundEffectsEnabled) {
                        if (!canDoubleTapCheck) return@pointerInput
                        detectTapGestures(
                            onDoubleTap = { tapPos ->
                                triggerDoubleTapCheck(tapPos)
                            },
                        )
                    },
            ) {
                // Subtle felt vignette & double-tap check ripple ring
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x55000000), Color.Transparent),
                            startY = 0f,
                            endY = 20.dp.toPx(),
                        ),
                        size = Size(size.width, 20.dp.toPx()),
                    )
                    if (matCheckRipple.value > 0.01f) {
                        val center = if (matTapOffset == Offset.Zero) {
                            Offset(size.width / 2f, size.height / 2f)
                        } else {
                            matTapOffset
                        }
                        val radius = 18.dp.toPx() + matCheckRipple.value * 58.dp.toPx()
                        drawCircle(
                            color = PokerColors.Gold.copy(alpha = (1f - matCheckRipple.value) * 0.7f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // TIER 1: Top Strip (Turn Timer + +TB, "I'm Back", RIT / Rabbit / Show-Muck Prompts)
                    if (hasPrompt) {
                        RealWorldTier1PromptStrip(
                            state = state,
                            hero = hero,
                            displayPrefs = displayPrefs,
                            feedback = feedback,
                            enabled = enabled,
                            showHeroTurnTimer = showHeroTurnTimer,
                            showImBackCta = showImBackCta,
                            hasQueuedPreAction = hasQueuedPreAction,
                            isRitEligible = isRitEligible,
                            showMuckPending = showMuckPending,
                            selectedShowMask = selectedShowMask,
                            alreadyShownMask = alreadyShownMask,
                            onSelectedShowMaskChange = { selectedShowMask = it },
                            onHeightMeasured = { tier1HeightPx = it },
                            onOpenTopUp = onOpenTopUp,
                            onToggleSitOut = onToggleSitOut,
                            onActivateTimebank = onActivateTimebank,
                            onSetPreAction = onSetPreAction,
                            onRit = onRit,
                            onRabbitHunt = onRabbitHunt,
                            onShowCards = onShowCards,
                        )
                    }

                    // TIER 2: Middle Play Zone (Fanned Hole Cards / Rebuy CTA — non-overlapping with Wheel & Tier 3)
                    RealWorldTier2CardZone(
                        state = state,
                        hero = hero,
                        displayPrefs = displayPrefs,
                        feedback = feedback,
                        heroAlreadyShown = heroAlreadyShown,
                        heroMucked = heroMucked,
                        showMuckPending = showMuckPending,
                        selectedShowMask = selectedShowMask,
                        alreadyShownMask = alreadyShownMask,
                        showRebuyCta = showRebuyCta,
                        preActionActive = preActionActive,
                        toCall = toCall,
                        canDoubleTapCheck = canDoubleTapCheck,
                        animatedCardW = animatedCardW,
                        animatedCardH = animatedCardH,
                        animatedCardSpacing = animatedCardSpacing,
                        cardsHorizontalBiasOffsetDp = cardsHorizontalBiasOffsetDp,
                        onSelectedShowMaskChange = { selectedShowMask = it },
                        onHeroFoldKinematics = onHeroFoldKinematics,
                        onAction = onAction,
                        onSetPreAction = onSetPreAction,
                        onDoubleTapCheck = { triggerDoubleTapCheck(null) },
                        onOpenTopUp = onOpenTopUp,
                        rebuyCtaLabel = rebuyCtaLabel,
                        onCardInteractionChanged = { progress, isFolding ->
                            cardPeekProgress = progress
                            cardFoldDragging = isFolding
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )

                    // TIER 3: Dedicated Bottom Whisper Bar (24.dp height, zero overlap with cards or wheel)
                    RealWorldTier3WhisperBar(
                        state = state,
                        hero = hero,
                        toCall = toCall,
                        hasCardsInHand = hasCardsInHand,
                        onOpenGuide = onOpenGuide,
                    )
                }
            }
        }

        // 4. Movable Radial Casino Betting Wheel, scrub pill, overbet/exact controls, keypad, and drop banner
        RealWorldWheelSection(
            state = state,
            hero = hero,
            displayPrefs = displayPrefs,
            feedback = feedback,
            haptic = haptic,
            scope = scope,
            chipSpec = chipSpec,
            wedges = wedges,
            arcLandmarks = arcLandmarks,
            liveSizingBadge = liveSizingBadge,
            toCall = toCall,
            minRaise = minRaise,
            maxTotal = maxTotal,
            potRaiseAmount = potRaiseAmount,
            bbStep = bbStep,
            isPlo4 = isPlo4,
            canRaise = canRaise,
            enabled = enabled,
            preActionActive = preActionActive,
            hasOverbetBank = hasOverbetBank,
            raiseMode = raiseMode,
            selectedRaise = selectedRaise,
            showOverbetBank = showOverbetBank,
            selectedWedgeIndex = selectedWedgeIndex,
            isScrubbingArc = isScrubbingArc,
            customKeypadOpen = customKeypadOpen,
            wheelFadeAlpha = wheelFadeAlpha,
            wheelDragX = wheelDragX,
            wheelDragY = wheelDragY,
            wheelTossRot = wheelTossRot,
            wheelTossScale = wheelTossScale,
            wheelTossAlpha = wheelTossAlpha,
            wheelDragBanner = wheelDragBanner,
            wheelOverTable = wheelOverTable,
            bannerWidthPx = bannerWidthPx,
            totalWidthPx = totalWidthPx,
            totalHeightPx = totalHeightPx,
            dividerYPx = dividerYPx,
            wheelSizeDp = wheelSizeDp,
            wheelSizePx = wheelSizePx,
            minWheelX = minWheelX,
            maxWheelX = maxWheelX,
            minWheelY = minWheelY,
            maxWheelY = maxWheelY,
            restingWheelX = restingWheelX,
            restingWheelY = restingWheelY,
            onRaiseModeChange = { raiseMode = it },
            onSliderValueChange = { sliderValue = it },
            onShowOverbetBankChange = { showOverbetBank = it },
            onSelectedWedgeIndexChange = { selectedWedgeIndex = it },
            onIsScrubbingArcChange = { isScrubbingArc = it },
            onCustomKeypadOpenChange = { customKeypadOpen = it },
            onWheelDragBannerChange = { wheelDragBanner = it },
            onWheelOverTableChange = { wheelOverTable = it },
            onBannerWidthPxChange = { bannerWidthPx = it },
            onSaveWheelPosition = onSaveWheelPosition,
            onHeroChipActionKinematics = onHeroChipActionKinematics,
            onAction = onAction,
            onSetPreAction = onSetPreAction,
        )
    }
}

@Composable
private fun RealWorldTier1PromptStrip(
    state: TableUiState,
    hero: com.example.clubpoker.proto.SeatView?,
    displayPrefs: GameplayDisplayPrefs,
    feedback: PokerFeedbackEngine,
    enabled: Boolean,
    showHeroTurnTimer: Boolean,
    showImBackCta: Boolean,
    hasQueuedPreAction: Boolean,
    isRitEligible: Boolean,
    showMuckPending: Boolean,
    selectedShowMask: Int,
    alreadyShownMask: Int,
    onSelectedShowMaskChange: (Int) -> Unit,
    onHeightMeasured: (Int) -> Unit,
    onOpenTopUp: () -> Unit,
    onToggleSitOut: (Boolean) -> Unit,
    onActivateTimebank: () -> Unit,
    onSetPreAction: (PreActionKind, Long) -> Unit,
    onRit: (Boolean) -> Unit,
    onRabbitHunt: () -> Unit,
    onShowCards: (ShowMask, Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(20f)
            .onSizeChanged { onHeightMeasured(it.height) }
            .padding(top = 8.dp, start = 12.dp, end = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showHeroTurnTimer) {
                val secs = formatCountdownSeconds(state.turnRemainingMs)
                val tbMs = hero?.timebankRemainingMs ?: 0
                val pillBg = when {
                    state.isDisconnectGrace -> Color(0xE692400E)
                    state.isTimebankActive -> Color(0xE678350F)
                    secs <= 3 -> Color(0xE67F1D1D)
                    secs <= 5 -> Color(0xE678350F)
                    else -> Color(0xE60B291E)
                }
                val pillBorder = when {
                    state.isTimebankActive -> Color(0xFFF59E0B)
                    state.isDisconnectGrace -> PokerColors.SignalFair
                    secs <= 3 -> PokerColors.CrimsonFold
                    secs <= 5 -> PokerColors.Gold
                    else -> PokerColors.EmeraldAction
                }
                val timerLabel = when {
                    state.isDisconnectGrace -> "RECONNECT • ${secs}s"
                    state.isTimebankActive -> "TIMEBANK • ${secs}s"
                    else -> "YOUR TURN • ${secs}s"
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBg)
                            .border(1.2.dp, pillBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = timerLabel,
                            color = if (state.isTimebankActive) PokerColors.Gold else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                    val tbChips = hero?.timebankChips ?: 0
                    if (!state.isDisconnectGrace && tbChips > 0) {
                        val tbLabel = formatTimebankActionChipLabel(
                            timebankChipMs = state.timebankChipMs,
                            timebankRemainingMs = tbMs,
                            timebankChips = tbChips,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xE62E2208))
                                .border(1.2.dp, PokerColors.Gold, RoundedCornerShape(999.dp))
                                .clickable(enabled = enabled) { onActivateTimebank() }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = tbLabel,
                                color = PokerColors.Gold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (showImBackCta) {
                Button(
                    onClick = { onToggleSitOut(false) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1304),
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp),
                ) {
                    Text("I'm Back", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }

            if (hasQueuedPreAction) {
                QueuedPreActionPill(
                    viewerPreAction = state.viewerPreAction,
                    viewerPreActionAmount = state.viewerPreActionAmount,
                    bigBlind = state.bigBlind.coerceAtLeast(1L),
                    displayInBigBlinds = displayPrefs.displayInBigBlinds,
                    onCancel = {
                        if (displayPrefs.hapticsEnabled) {
                            feedback.play(PokerCue.CARD_PEEK, playSound = false, playHaptic = true)
                        }
                        onSetPreAction(PreActionKind.PRE_ACTION_NONE, 0L)
                    },
                )
            }

            if (state.ritOffered && isRitEligible) {
                val ritSecs = formatCountdownSeconds(state.ritRemainingMs)
                val ritProgress = (state.ritRemainingMs.toFloat() / 8000f).coerceIn(0f, 1f)
                val heroChoice = hero?.let { state.ritChoices[it.seat] }
                val hasHeroVoted = heroChoice != null && heroChoice != com.example.clubpoker.proto.RitChoiceKind.PENDING
                val voteSummary = state.ritEligibleSeats.map { seatIdx ->
                    val seatName = state.seats.firstOrNull { it.seat == seatIdx }?.displayName?.ifBlank { null } ?: "Seat ${seatIdx + 1}"
                    val firstName = seatName.substringBefore(' ')
                    val tag = when (state.ritChoices[seatIdx]) {
                        com.example.clubpoker.proto.RitChoiceKind.TWICE -> "2x"
                        com.example.clubpoker.proto.RitChoiceKind.ONCE -> "1x"
                        else -> "…"
                    }
                    "$firstName: $tag"
                }.joinToString(" • ")
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC0A1C15))
                        .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (hasHeroVoted && heroChoice != null) {
                        val choiceLabel = if (heroChoice == com.example.clubpoker.proto.RitChoiceKind.TWICE) "Twice (2x)" else "Once (1x)"
                        Text(
                            text = "You chose $choiceLabel • Waiting…",
                            color = PokerColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Text(
                            text = if (ritSecs > 0) "Run It Twice? • ${ritSecs}s" else "Run It Twice?",
                            color = PokerColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (state.ritRemainingMs > 0) {
                        LinearProgressIndicator(
                            progress = { ritProgress },
                            color = PokerColors.Gold,
                            trackColor = Color(0x33FFFFFF),
                            modifier = Modifier
                                .width(136.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                    }
                    if (!hasHeroVoted) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onRit(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .height(28.dp)
                                    .testTag("rit_accept_btn"),
                            ) { Text("YES (2x)", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                            OutlinedButton(
                                onClick = { onRit(false) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp),
                            ) { Text("Once (1x)", color = Color.White, fontSize = 11.5.sp, maxLines = 1) }
                        }
                    }
                    if (voteSummary.isNotBlank()) {
                        Text(
                            text = voteSummary,
                            color = PokerColors.TextMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (state.rabbitHuntAvailable) {
                val postSecs = formatCountdownSeconds(state.postHandRemainingMs)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xCC0A1C15))
                        .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(999.dp))
                        .clickable { onRabbitHunt() }
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (postSecs > 0) "Rabbit Hunt • ${postSecs}s" else "Rabbit Hunt Peek",
                        color = PokerColors.Gold,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (showMuckPending && hero != null) {
                val postSecs = formatCountdownSeconds(state.postHandRemainingMs)
                val cardCount = if (hero.holeCards.isNotEmpty()) hero.holeCards.size else hero.holeCardCount
                ShowMuckPickerBar(
                    postSecs = postSecs,
                    cardCount = cardCount.coerceIn(2, 5),
                    selectedShowMask = selectedShowMask,
                    alreadyShownMask = alreadyShownMask,
                    onShowCards = { mask, customMask ->
                        onShowCards(mask, customMask)
                        onSelectedShowMaskChange(0)
                    },
                )
            }
        }
    }
}

@Composable
private fun RealWorldTier2CardZone(
    state: TableUiState,
    hero: com.example.clubpoker.proto.SeatView?,
    displayPrefs: GameplayDisplayPrefs,
    feedback: PokerFeedbackEngine,
    heroAlreadyShown: Boolean,
    heroMucked: Boolean,
    showMuckPending: Boolean,
    selectedShowMask: Int,
    alreadyShownMask: Int,
    showRebuyCta: Boolean,
    preActionActive: Boolean,
    toCall: Long,
    canDoubleTapCheck: Boolean,
    animatedCardW: androidx.compose.ui.unit.Dp,
    animatedCardH: androidx.compose.ui.unit.Dp,
    animatedCardSpacing: androidx.compose.ui.unit.Dp,
    cardsHorizontalBiasOffsetDp: androidx.compose.ui.unit.Dp,
    onSelectedShowMaskChange: (Int) -> Unit,
    onHeroFoldKinematics: (FoldGestureKinematics) -> Unit,
    onAction: (ActionKind, Long) -> Unit,
    onSetPreAction: (PreActionKind, Long) -> Unit,
    onDoubleTapCheck: () -> Unit,
    onOpenTopUp: () -> Unit,
    rebuyCtaLabel: String = "Rebuy Chips",
    onCardInteractionChanged: (Float, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (hero != null && hero.holeCards.isNotEmpty()) {
            val heroWinningCards = if (hero.seat in state.winningSeatIndices && state.winningCardsAll.isNotEmpty()) {
                state.winningCardsAll
            } else {
                emptySet()
            }
            val (hideCards, forcedRevealed) = resolveHeroShowdownCardVisibility(
                hideByDefaultPref = if (
                    state.street == Street.SHOWDOWN ||
                    (state.isAllInRunout && hero.status != SeatStatus.FOLDED)
                ) {
                    false
                } else {
                    displayPrefs.hideHoleCardsByDefault
                },
                heroAlreadyShown = heroAlreadyShown,
                showMuckChoice = state.showMuckChoice,
                decidedThisHand = state.street == Street.SHOWDOWN && state.showMuckDecidedHandId == state.handId,
                hasWinningCombo = heroWinningCards.isNotEmpty(),
                showMuckCustomMask = state.showMuckCustomMask,
                userHideHoleCardsPref = displayPrefs.hideHoleCardsByDefault,
                isRabbitHuntRevealed = state.rabbitHuntCards.isNotEmpty(),
            )
            val canDragToFold = computeCanDragToFold(
                isHeroTurn = state.isHeroTurn,
                heroStatus = hero.status,
                pendingAction = state.pendingActionMsgId != null,
            )
            val isTwoCard = hero.holeCards.size == 2
            val handStrengthLabel = remember(
                displayPrefs.showHandStrength,
                hero.holeCards,
                hero.status,
                heroMucked,
                state.boardA,
                state.boardB,
                state.variant,
            ) {
                if (displayPrefs.showHandStrength && hero.holeCards.isNotEmpty() && hero.status != SeatStatus.FOLDED && !heroMucked) {
                    PokerHandEvaluator.evaluateLabel(
                        holeCards = hero.holeCards,
                        boardA = state.boardA,
                        boardB = state.boardB,
                        variant = state.variant,
                    )
                } else {
                    null
                }
            }
            Box(
                modifier = Modifier
                    .offset(x = cardsHorizontalBiasOffsetDp)
                    .graphicsLayer {
                        alpha = if (showRebuyCta) 0.42f else 1f
                        clip = false
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    .zIndex(5f),
                contentAlignment = Alignment.Center,
            ) {
                PeekableHoleCardTray(
                    cards = hero.holeCards,
                    handId = state.handId,
                    hideByDefault = hideCards,
                    dimmed = heroMucked,
                    fourColorDeck = displayPrefs.fourColorDeck,
                    hapticsEnabled = displayPrefs.hapticsEnabled,
                    soundEnabled = displayPrefs.soundEffectsEnabled,
                    feedback = feedback,
                    canDragToFold = canDragToFold || preActionActive,
                    selectableForShow = showMuckPending,
                    selectedShowMask = selectedShowMask,
                    alreadyShownMask = alreadyShownMask,
                    onToggleShowCardIndex = { idx ->
                        onSelectedShowMaskChange(selectedShowMask xor (1 shl idx))
                    },
                    onFoldByMuckKinematics = { kin ->
                        if (state.isHeroTurn) {
                            onHeroFoldKinematics(kin)
                        }
                    },
                    onFoldByMuck = {
                        if (state.isHeroTurn) {
                            onAction(ActionKind.FOLD, 0L)
                        } else if (preActionActive) {
                            val targetKind = if (toCall == 0L) {
                                PreActionKind.PRE_ACTION_CHECK_OR_FOLD
                            } else {
                                PreActionKind.PRE_ACTION_FOLD
                            }
                            val nextKind = if (state.viewerPreAction == targetKind) {
                                PreActionKind.PRE_ACTION_NONE
                            } else {
                                targetKind
                            }
                            onSetPreAction(nextKind, 0L)
                        }
                    },
                    canDoubleTapCheck = canDoubleTapCheck,
                    onDoubleTapCheck = onDoubleTapCheck,
                    highlightedCards = heroWinningCards,
                    forcedRevealedIndices = forcedRevealed,
                    cardWidth = animatedCardW,
                    cardHeight = animatedCardH,
                    cardSpacing = animatedCardSpacing,
                    fanAngleDeg = if (isTwoCard) 4f else 0f,
                    showPeekHint = false,
                    handStrengthLabel = handStrengthLabel,
                    onCardInteractionChanged = onCardInteractionChanged,
                )
            }
        }
        if (showRebuyCta) {
            Button(
                onClick = onOpenTopUp,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                modifier = Modifier
                    .zIndex(12f)
                    .testTag("cash_rebuy_cta"),
            ) {
                Text(rebuyCtaLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun RealWorldTier3WhisperBar(
    state: TableUiState,
    hero: com.example.clubpoker.proto.SeatView?,
    toCall: Long,
    hasCardsInHand: Boolean,
    onOpenGuide: () -> Unit,
) {
    val actingName = state.actingSeat?.let { sIdx ->
        state.seats.firstOrNull { it.seat == sIdx }?.displayName?.ifBlank { "Seat ${sIdx + 1}" }
    }
    val footerText = computeRealFeltWhisperText(
        isHeroTurn = state.isHeroTurn,
        toCall = toCall,
        hasCards = hasCardsInHand,
        postHandRemainingMs = state.postHandRemainingMs,
        street = state.street,
        isPaused = state.isPaused,
        tableTerminated = state.tableTerminated,
        heroSeated = hero != null,
        actingPlayerName = actingName,
        seatedCount = state.seatedCount,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .background(Color(0x5506140E))
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = footerText,
            color = if (state.isHeroTurn) PokerColors.GoldSoft else PokerColors.TextMuted,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(0xE60A1C15))
                .border(1.dp, PokerColors.Gold.copy(alpha = 0.65f), CircleShape)
                .clickable { onOpenGuide() },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "?",
                color = PokerColors.Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.RealWorldWheelSection(
    state: TableUiState,
    hero: com.example.clubpoker.proto.SeatView?,
    displayPrefs: GameplayDisplayPrefs,
    feedback: PokerFeedbackEngine,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    scope: kotlinx.coroutines.CoroutineScope,
    chipSpec: RealWorldChipActionSpec?,
    wedges: List<RadialPresetWedge>,
    arcLandmarks: List<ArcLandmark>,
    liveSizingBadge: String,
    toCall: Long,
    minRaise: Long,
    maxTotal: Long,
    potRaiseAmount: Long,
    bbStep: Long,
    isPlo4: Boolean,
    canRaise: Boolean,
    enabled: Boolean,
    preActionActive: Boolean,
    hasOverbetBank: Boolean,
    raiseMode: Boolean,
    selectedRaise: Long,
    showOverbetBank: Boolean,
    selectedWedgeIndex: Int?,
    isScrubbingArc: Boolean,
    customKeypadOpen: Boolean,
    wheelFadeAlpha: Float,
    wheelDragX: Animatable<Float, *>,
    wheelDragY: Animatable<Float, *>,
    wheelTossRot: Animatable<Float, *>,
    wheelTossScale: Animatable<Float, *>,
    wheelTossAlpha: Animatable<Float, *>,
    wheelDragBanner: String?,
    wheelOverTable: Boolean,
    bannerWidthPx: Int,
    totalWidthPx: Float,
    totalHeightPx: Float,
    dividerYPx: Float,
    wheelSizeDp: androidx.compose.ui.unit.Dp,
    wheelSizePx: Float,
    minWheelX: Float,
    maxWheelX: Float,
    minWheelY: Float,
    maxWheelY: Float,
    restingWheelX: Float,
    restingWheelY: Float,
    onRaiseModeChange: (Boolean) -> Unit,
    onSliderValueChange: (Float) -> Unit,
    onShowOverbetBankChange: (Boolean) -> Unit,
    onSelectedWedgeIndexChange: (Int?) -> Unit,
    onIsScrubbingArcChange: (Boolean) -> Unit,
    onCustomKeypadOpenChange: (Boolean) -> Unit,
    onWheelDragBannerChange: (String?) -> Unit,
    onWheelOverTableChange: (Boolean) -> Unit,
    onBannerWidthPxChange: (Int) -> Unit,
    onSaveWheelPosition: (Float, Float) -> Unit,
    onHeroChipActionKinematics: (ChipGestureKinematics) -> Unit,
    onAction: (ActionKind, Long) -> Unit,
    onSetPreAction: (PreActionKind, Long) -> Unit,
) {
    val density = LocalDensity.current
    val latestState by rememberUpdatedState(state)
    val latestPreActionActive by rememberUpdatedState(preActionActive)
    val latestToCall by rememberUpdatedState(toCall)
    val latestOnAction by rememberUpdatedState(onAction)
    val latestOnSetPreAction by rememberUpdatedState(onSetPreAction)
    val latestOnHeroChipActionKinematics by rememberUpdatedState(onHeroChipActionKinematics)
    val latestWheelDragBanner by rememberUpdatedState(wheelDragBanner)

    val isCompactPreAction = isPreActionCompactChipMode(
        isHeroTurn = state.isHeroTurn,
        preActionActive = preActionActive,
        toCall = toCall,
    )
    val isAutoCallArmed = state.viewerPreAction == PreActionKind.PRE_ACTION_CALL &&
        state.viewerPreActionAmount >= state.currentBet
    val compactChipSizeDp = computePreActionChipSizeDp(wheelSizeDp.value).dp

    val handleCenterDragMove: (RealWorldChipActionSpec, Float, Float, Boolean) -> Unit =
        { spec, dx, dy, isMoving ->
            val minDx = minWheelX - restingWheelX
            val maxDx = maxWheelX - restingWheelX
            val maxDy = maxWheelY - restingWheelY
            val minTableDy = (dividerYPx - wheelSizePx * 0.9f) - restingWheelY
            val clampedDx = dx.coerceIn(minDx, maxDx)
            val clampedDy = dy.coerceIn(minTableDy, maxDy)
            val centerY = restingWheelY + wheelSizePx / 2f + clampedDy
            val overTable = isWheelBetDraggedOntoTable(centerY, dividerYPx)
            if (overTable && !wheelOverTable) {
                feedback.play(PokerCue.DRAG_THRESHOLD, displayPrefs.soundEffectsEnabled, displayPrefs.hapticsEnabled)
            }
            onWheelOverTableChange(overTable)
            onWheelDragBannerChange(
                when {
                    !isMoving -> null
                    isCompactPreAction && overTable ->
                        if (isAutoCallArmed) "✓ Release on table to Cancel Auto-Call"
                        else "✓ Release on table to Auto-Call ${spec.amountLabel}"
                    isCompactPreAction ->
                        if (isAutoCallArmed) "Move chip • Flick up to cancel"
                        else "Move chip • Flick up to Auto-Call"
                    overTable -> "✓ Release on table to ${spec.title} ${spec.amountLabel}"
                    else -> "Move wheel • Flick up to ${spec.title}"
                },
            )
            scope.launch {
                wheelDragX.snapTo(clampedDx)
                wheelDragY.snapTo(clampedDy)
            }
        }

    val handleCenterDragEnd: (RealWorldChipActionSpec, Float, Float, Float, Float, Boolean) -> Unit =
        { spec, dx, dy, velocityXPxPerSec, upwardVelocityPxPerSec, wasQuickTap ->
            val commitHandId = state.handId
            val isAllInCommit = state.isHeroTurn && spec.actionKind == ActionKind.ALL_IN
            val finalCenterY = restingWheelY + wheelSizePx / 2f + wheelDragY.value
            val flickVelThreshold = with(density) { 720.dp.toPx() }
            val flickMinDist = with(density) { 24.dp.toPx() }
            val draggedOverTable = isWheelBetDraggedOntoTable(finalCenterY, dividerYPx)
            val flickCommitted = !isAllInCommit && isUpwardFlickCommit(
                dx = dx,
                dy = dy,
                upwardVelocityPxPerSec = upwardVelocityPxPerSec,
                velocityThresholdPxPerSec = flickVelThreshold,
                minUpwardDistancePx = flickMinDist,
            )
            val committedByDragOrFlick = draggedOverTable || flickCommitted
            onWheelDragBannerChange(null)
            onWheelOverTableChange(false)

            if (committedByDragOrFlick) {
                val d = density.density.coerceAtLeast(1f)
                val kin = classifyChipGesture(
                    dxDp = dx / d,
                    dyDp = dy / d,
                    vxDpPerSec = velocityXPxPerSec / d,
                    vyDpPerSec = -upwardVelocityPxPerSec / d,
                    wasButtonOrQuickTap = false,
                    draggedOverTable = draggedOverTable,
                    isAllIn = isAllInCommit,
                )
                feedback.play(
                    resolveChipFeedbackCue(spec.actionKind, kin),
                    displayPrefs.soundEffectsEnabled,
                    displayPrefs.hapticsEnabled,
                )
                val exitMs = kin.exitDurationMs
                val targetX = wheelDragX.value + kin.angleNorm * with(density) { (36f + kin.intensity * 56f).dp.toPx() }
                val targetY = wheelDragY.value - with(density) { (84f + kin.intensity * 44f).dp.toPx() }
                val targetRot = kin.angleNorm * (6f + kin.intensity * 10f)
                val targetScale = (0.92f - kin.intensity * 0.08f)
                scope.launch {
                    try {
                        launch {
                            wheelDragX.animateTo(targetX, tween(exitMs, easing = FastOutLinearInEasing))
                        }
                        launch {
                            wheelDragY.animateTo(targetY, tween(exitMs, easing = FastOutLinearInEasing))
                        }
                        launch {
                            wheelTossRot.animateTo(targetRot, tween(exitMs, easing = FastOutLinearInEasing))
                        }
                        launch {
                            wheelTossScale.animateTo(targetScale, tween(exitMs, easing = FastOutLinearInEasing))
                        }
                        launch {
                            wheelTossAlpha.animateTo(0f, tween(exitMs))
                        }.join()
                        val curState = latestState
                        if (curState.handId == commitHandId) {
                            if (curState.isHeroTurn) {
                                latestOnHeroChipActionKinematics(kin)
                                latestOnAction(spec.actionKind, spec.commitAmount)
                            } else if (latestPreActionActive && latestToCall > 0L) {
                                val isSame = curState.viewerPreAction == PreActionKind.PRE_ACTION_CALL &&
                                    curState.viewerPreActionAmount >= curState.currentBet
                                latestOnSetPreAction(
                                    if (isSame) PreActionKind.PRE_ACTION_NONE else PreActionKind.PRE_ACTION_CALL,
                                    if (isSame) 0L else curState.currentBet,
                                )
                            }
                        }
                    } finally {
                        wheelDragX.snapTo(0f)
                        wheelDragY.snapTo(0f)
                        wheelTossRot.snapTo(0f)
                        wheelTossScale.snapTo(1f)
                        wheelTossAlpha.snapTo(1f)
                    }
                }
            } else if (wasQuickTap && isAllInCommit) {
                if (displayPrefs.hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onWheelDragBannerChange("Drag wheel onto table to go All-In")
                scope.launch {
                    wheelDragX.snapTo(0f)
                    wheelDragY.snapTo(0f)
                    wheelTossRot.snapTo(0f)
                    wheelTossScale.snapTo(1f)
                    kotlinx.coroutines.delay(1500L)
                    if (latestWheelDragBanner == "Drag wheel onto table to go All-In") {
                        onWheelDragBannerChange(null)
                    }
                }
            } else if (wasQuickTap) {
                val kin = ChipGestureKinematics.smoothSlide(isAllIn = isAllInCommit)
                feedback.play(
                    resolveChipFeedbackCue(spec.actionKind, kin),
                    displayPrefs.soundEffectsEnabled,
                    displayPrefs.hapticsEnabled,
                )
                scope.launch {
                    wheelDragX.snapTo(0f)
                    wheelDragY.snapTo(0f)
                    wheelTossRot.snapTo(0f)
                    wheelTossScale.snapTo(1f)
                }
                if (state.isHeroTurn) {
                    onHeroChipActionKinematics(kin)
                    onAction(spec.actionKind, spec.commitAmount)
                } else if (preActionActive && toCall > 0L) {
                    val isSame = state.viewerPreAction == PreActionKind.PRE_ACTION_CALL &&
                        state.viewerPreActionAmount >= state.currentBet
                    onSetPreAction(
                        if (isSame) PreActionKind.PRE_ACTION_NONE else PreActionKind.PRE_ACTION_CALL,
                        if (isSame) 0L else state.currentBet,
                    )
                }
            } else {
                val targetX = (restingWheelX + dx).coerceIn(minWheelX, maxWheelX)
                val targetY = (restingWheelY + dy).coerceIn(minWheelY, maxWheelY)
                val spanX = (maxWheelX - minWheelX).coerceAtLeast(1f)
                val spanY = (maxWheelY - minWheelY).coerceAtLeast(1f)
                val (nx, ny) = clampWheelNormalizedPos(
                    (targetX - minWheelX) / spanX,
                    (targetY - minWheelY) / spanY,
                )
                onSaveWheelPosition(nx, ny)
                scope.launch {
                    wheelDragX.snapTo(0f)
                    wheelDragY.snapTo(0f)
                    wheelTossRot.snapTo(0f)
                    wheelTossScale.snapTo(1f)
                }
            }
        }

    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .size(wheelSizeDp)
            .then(
                if (chipSpec != null && state.isHeroTurn) {
                    Modifier.testTag("action_bet_raise")
                } else {
                    Modifier
                },
            )
            .offset {
                IntOffset(
                    x = (restingWheelX + wheelDragX.value).roundToInt(),
                    y = (restingWheelY + wheelDragY.value).roundToInt(),
                )
            }
            .graphicsLayer {
                alpha = wheelTossAlpha.value * wheelFadeAlpha
                val s = (if (wheelOverTable) 1.07f else 1f) * wheelTossScale.value
                scaleX = s
                scaleY = s
                rotationZ = wheelTossRot.value
            }
            .zIndex(30f),
        contentAlignment = Alignment.Center,
    ) {
        val spec = chipSpec
        AnimatedVisibility(
            visible = spec != null && state.isHeroTurn,
            enter = fadeIn(tween(170)) + scaleIn(
                initialScale = 0.56f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            ),
            exit = fadeOut(tween(130)) + scaleOut(
                targetScale = 0.58f,
                animationSpec = tween(130),
            ),
        ) {
            if (spec != null) {
                val sliderFraction = if (canRaise && maxTotal > minRaise && raiseMode) {
                    computeArcFractionFromAmount(
                        amount = selectedRaise,
                        minRaise = minRaise,
                        maxTotal = maxTotal,
                        potRaiseAmount = potRaiseAmount,
                        currentBet = state.currentBet,
                        bigBlind = bbStep,
                        isPlo4 = isPlo4,
                    )
                } else {
                    0f
                }
                RadialBettingWheel(
                    wheelSize = wheelSizeDp,
                    spec = spec,
                    wedges = wedges,
                    raiseMode = raiseMode,
                    selectedWedgeIndex = selectedWedgeIndex,
                    canRaise = canRaise && state.isHeroTurn,
                    sliderFraction = sliderFraction,
                    landmarks = arcLandmarks,
                    enabled = enabled && wheelFadeAlpha > 0.5f,
                    hapticsEnabled = displayPrefs.hapticsEnabled,
                    feedback = feedback,
                    onArcDragStateChange = { dragging -> onIsScrubbingArcChange(dragging) },
                    onSliderFractionChange = { frac ->
                        if (canRaise && maxTotal > minRaise) {
                            onRaiseModeChange(true)
                            onSelectedWedgeIndexChange(null)
                            val amount = computeArcAmountFromFraction(
                                fraction = frac,
                                minRaise = minRaise,
                                maxTotal = maxTotal,
                                potRaiseAmount = potRaiseAmount,
                                currentBet = state.currentBet,
                                bigBlind = bbStep,
                                isPlo4 = isPlo4,
                                street = state.street,
                            )
                            onSliderValueChange(amount.coerceIn(minRaise, maxTotal).toFloat())
                        }
                    },
                    onStepDown = {
                        onSelectedWedgeIndexChange(null)
                        if (toCall > 0L && (!raiseMode || selectedRaise <= minRaise)) {
                            onRaiseModeChange(false)
                        } else if (canRaise) {
                            onRaiseModeChange(true)
                            onSliderValueChange(
                                computeAdaptiveStepAmount(
                                    currentAmount = selectedRaise,
                                    direction = -1,
                                    minRaise = minRaise,
                                    maxTotal = maxTotal,
                                    potRaiseAmount = potRaiseAmount,
                                    currentBet = state.currentBet,
                                    bigBlind = bbStep,
                                    isPlo4 = isPlo4,
                                ).toFloat(),
                            )
                        }
                        if (displayPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onStepUp = {
                        if (canRaise) {
                            onSelectedWedgeIndexChange(null)
                            if (!raiseMode) {
                                onRaiseModeChange(true)
                                onSliderValueChange(minRaise.toFloat())
                            } else {
                                onSliderValueChange(
                                    computeAdaptiveStepAmount(
                                        currentAmount = selectedRaise,
                                        direction = 1,
                                        minRaise = minRaise,
                                        maxTotal = maxTotal,
                                        potRaiseAmount = potRaiseAmount,
                                        currentBet = state.currentBet,
                                        bigBlind = bbStep,
                                        isPlo4 = isPlo4,
                                    ).toFloat(),
                                )
                            }
                            if (displayPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onSelectWedge = { idx, wedge ->
                        if (wedge.isCall) {
                            onRaiseModeChange(false)
                            onSelectedWedgeIndexChange(null)
                        } else if (canRaise) {
                            onRaiseModeChange(true)
                            onSelectedWedgeIndexChange(idx)
                            onSliderValueChange(wedge.amount.coerceIn(minRaise, maxTotal).toFloat())
                        }
                        if (displayPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onCenterDragMove = { dx, dy, isMoving -> handleCenterDragMove(spec, dx, dy, isMoving) },
                    onCenterDragEnd = { dx, dy, velocityXPxPerSec, upwardVelocityPxPerSec, wasQuickTap ->
                        handleCenterDragEnd(spec, dx, dy, velocityXPxPerSec, upwardVelocityPxPerSec, wasQuickTap)
                    },
                )
            }
        }
        AnimatedVisibility(
            visible = spec != null && isCompactPreAction,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.82f,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
            ),
            exit = fadeOut(tween(110)) + scaleOut(
                targetScale = 1.24f,
                animationSpec = tween(120),
            ),
        ) {
            if (spec != null) {
                PreActionCasinoChip(
                    chipSize = compactChipSizeDp,
                    spec = spec,
                    isArmed = isAutoCallArmed,
                    enabled = enabled && wheelFadeAlpha > 0.5f,
                    onCenterDragMove = { dx, dy, isMoving -> handleCenterDragMove(spec, dx, dy, isMoving) },
                    onCenterDragEnd = { dx, dy, velocityXPxPerSec, upwardVelocityPxPerSec, wasQuickTap ->
                        handleCenterDragEnd(spec, dx, dy, velocityXPxPerSec, upwardVelocityPxPerSec, wasQuickTap)
                    },
                )
            }
        }
    }

    // Live % Pot / xBB scrub readout pill — reads drag Animatables strictly inside offset {}
    if (isScrubbingArc && canRaise && wheelFadeAlpha > 0.5f) {
        val amountStr = formatChipAmount(selectedRaise, bbStep, displayPrefs.displayInBigBlinds)
        val halfPillPx = with(density) { 64.dp.toPx() }
        val minPillXPx = with(density) { 8.dp.toPx() }
        val maxPillXPx = (totalWidthPx - with(density) { 140.dp.toPx() }).coerceAtLeast(minPillXPx)
        val pillLiftPx = with(density) { 26.dp.toPx() }
        val minPillYPx = with(density) { 8.dp.toPx() }
        Box(
            modifier = Modifier
                .offset {
                    val pillX = (restingWheelX + wheelSizePx / 2f + wheelDragX.value - halfPillPx)
                        .coerceIn(minPillXPx, maxPillXPx)
                    val pillY = (restingWheelY + wheelDragY.value - pillLiftPx)
                        .coerceAtLeast(minPillYPx)
                    IntOffset(pillX.roundToInt(), pillY.roundToInt())
                }
                .zIndex(42f)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xF20B1813))
                .border(1.dp, PokerColors.Gold.copy(alpha = 0.75f), RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(
                text = "$amountStr • $liveSizingBadge",
                color = PokerColors.Gold,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }

    // Compact Overbet Bank toggle (1x+/Std) & Exact Custom Keypad button tucked under wheel
    if (state.isHeroTurn && canRaise && wheelFadeAlpha > 0.5f && wheelDragBanner == null) {
        val controlsY = (restingWheelY + wheelSizePx + with(density) { 2.dp.toPx() })
            .coerceAtMost((totalHeightPx - with(density) { 28.dp.toPx() }).coerceAtLeast(0f))
        val controlsCenterX = (restingWheelX + wheelSizePx / 2f)
            .coerceIn(with(density) { 68.dp.toPx() }, (totalWidthPx - with(density) { 68.dp.toPx() }).coerceAtLeast(with(density) { 68.dp.toPx() }))
        val controlsHalfW = with(density) { (if (hasOverbetBank) 54.dp else 28.dp).toPx() }
        Row(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (controlsCenterX - controlsHalfW).roundToInt(),
                        controlsY.roundToInt(),
                    )
                }
                .zIndex(32f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasOverbetBank) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xEB0B1A14))
                        .border(1.dp, PokerColors.Gold.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .clickable {
                            onShowOverbetBankChange(!showOverbetBank)
                            if (displayPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (showOverbetBank) "Std" else "1x+",
                        color = PokerColors.Gold,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xEB0B1A14))
                    .border(1.dp, PokerColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clickable {
                        onCustomKeypadOpenChange(true)
                        if (displayPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "# Exact",
                    color = PokerColors.TextPrimary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }

    if (customKeypadOpen) {
        CustomBetKeypadModal(
            initialAmount = selectedRaise,
            minRaise = minRaise,
            maxTotal = maxTotal,
            potRaiseAmount = potRaiseAmount,
            currentBet = state.currentBet,
            potTotal = state.potTotal,
            playerStreetBet = hero?.streetBet ?: 0L,
            bigBlind = bbStep,
            street = state.street,
            isPlo4 = isPlo4,
            displayInBigBlinds = displayPrefs.displayInBigBlinds,
            onDismiss = { onCustomKeypadOpenChange(false) },
            onApply = { amount ->
                onRaiseModeChange(true)
                onSelectedWedgeIndexChange(null)
                onSliderValueChange(amount.coerceIn(minRaise, maxTotal).toFloat())
                onCustomKeypadOpenChange(false)
                if (displayPrefs.hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
        )
    }

    // Floating Betting-Line Drop Indicator — reads drag Animatables strictly inside offset {}
    val minBannerX = with(density) { 110.dp.toPx() }
    val minBannerY = with(density) { 24.dp.toPx() }
    val maxBannerY = (totalHeightPx - with(density) { 40.dp.toPx() }).coerceAtLeast(minBannerY)
    val restingBannerY = (dividerYPx - with(density) { 42.dp.toPx() }).coerceAtLeast(with(density) { 20.dp.toPx() })
    AnimatedVisibility(
        visible = wheelDragBanner != null,
        enter = fadeIn(tween(90)),
        exit = fadeOut(tween(110)),
        modifier = Modifier
            .align(Alignment.TopStart)
            .onSizeChanged { onBannerWidthPxChange(it.width) }
            .offset {
                val wheelCenterX = restingWheelX + wheelSizePx / 2f + wheelDragX.value
                val wheelCenterY = restingWheelY + wheelSizePx / 2f + wheelDragY.value
                val bannerCenterX = if (wheelOverTable) {
                    wheelCenterX.coerceIn(minBannerX, (totalWidthPx - minBannerX).coerceAtLeast(minBannerX))
                } else {
                    totalWidthPx / 2f
                }
                val bannerY = if (wheelOverTable) {
                    (wheelCenterY + wheelSizePx * 0.34f).coerceIn(minBannerY, maxBannerY)
                } else {
                    restingBannerY
                }
                val xPx = (bannerCenterX - bannerWidthPx / 2f)
                    .roundToInt()
                    .coerceIn(0, (totalWidthPx - bannerWidthPx).roundToInt().coerceAtLeast(0))
                IntOffset(xPx, bannerY.roundToInt())
            }
            .zIndex(40f),
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (wheelOverTable) PokerColors.EmeraldAction else Color(0xCC0B1C16))
                .border(
                    width = 1.5.dp,
                    color = if (wheelOverTable) PokerColors.Gold else PokerColors.GoldSoft,
                    shape = RoundedCornerShape(999.dp),
                )
                .padding(horizontal = 14.dp, vertical = 5.dp),
        ) {
            Text(
                text = wheelDragBanner.orEmpty(),
                color = if (wheelOverTable) Color.White else PokerColors.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Circular Pokerrrr-style Radial Casino Betting Wheel:
 * - Outer metallic bronze/gold ring with top curved arc slider (`205°..335°`) + golden thumb knob
 * - Left (`−`) and right (`+`) 1-BB step buttons
 * - Bottom curved preset wedges (`Call` / `⅓` / `½` / `Pot` / `Max`)
 * - Center glowing Call / Bet / Raise / All-In chip button:
 *   - Quick tap commits immediately
 *   - Drag sideways/downward inside the action felt repositions the wheel
 *   - Drag upward across the gold divider onto the table side tosses & commits the bet!
 */
@Composable
private fun QueuedPreActionPill(
    viewerPreAction: PreActionKind,
    viewerPreActionAmount: Long,
    bigBlind: Long,
    displayInBigBlinds: Boolean,
    onCancel: () -> Unit,
) {
    val label = when (viewerPreAction) {
        PreActionKind.PRE_ACTION_NONE -> ""
        PreActionKind.PRE_ACTION_CHECK_OR_FOLD -> "AUTO: CHECK / FOLD"
        PreActionKind.PRE_ACTION_CHECK -> "AUTO: CHECK"
        PreActionKind.PRE_ACTION_FOLD -> "AUTO: FOLD"
        PreActionKind.PRE_ACTION_CALL -> {
            val amt = formatChipAmount(viewerPreActionAmount, bigBlind, displayInBigBlinds)
            "AUTO: CALL $amt"
        }
        PreActionKind.PRE_ACTION_CALL_ANY -> "AUTO: CALL ANY"
    }
    if (label.isEmpty()) return
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xEB0B291E))
            .border(1.2.dp, PokerColors.Gold, RoundedCornerShape(999.dp))
            .clickable { onCancel() }
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = PokerColors.Gold,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        Text(
            text = "✕",
            color = PokerColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun RadialBettingWheel(
    wheelSize: androidx.compose.ui.unit.Dp = 168.dp,
    spec: RealWorldChipActionSpec,
    wedges: List<RadialPresetWedge>,
    raiseMode: Boolean,
    selectedWedgeIndex: Int? = null,
    canRaise: Boolean,
    sliderFraction: Float,
    landmarks: List<ArcLandmark> = emptyList(),
    enabled: Boolean,
    hapticsEnabled: Boolean,
    feedback: PokerFeedbackEngine?,
    onArcDragStateChange: (Boolean) -> Unit = {},
    onSliderFractionChange: (Float) -> Unit,
    onStepDown: () -> Unit,
    onStepUp: () -> Unit,
    onSelectWedge: (Int, RadialPresetWedge) -> Unit,
    onCenterDragMove: (dx: Float, dy: Float, isMoving: Boolean) -> Unit,
    onCenterDragEnd: (dx: Float, dy: Float, velocityXPxPerSec: Float, upwardVelocityPxPerSec: Float, wasQuickTap: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val centerScale = remember { Animatable(1f) }
    var lastHapticBucket by remember { mutableStateOf(-1) }
    var activeDragFraction by remember { mutableStateOf<Float?>(null) }
    val displayFraction = (activeDragFraction ?: sliderFraction).coerceIn(0f, 1f)
    val isKnobDragging = activeDragFraction != null
    val quickTapSlopPx = with(density) { 14.dp.toPx() }
    val knobHitRadiusPx = with(density) { 28.dp.toPx() }

    val currentWedges by rememberUpdatedState(wedges)
    val currentLandmarks by rememberUpdatedState(landmarks)
    val currentSliderFraction by rememberUpdatedState(sliderFraction)
    val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val currentFeedback by rememberUpdatedState(feedback)
    val currentOnArcDragStateChange by rememberUpdatedState(onArcDragStateChange)
    val currentOnSliderFractionChange by rememberUpdatedState(onSliderFractionChange)
    val currentOnStepDown by rememberUpdatedState(onStepDown)
    val currentOnStepUp by rememberUpdatedState(onStepUp)
    val currentOnSelectWedge by rememberUpdatedState(onSelectWedge)
    val currentOnCenterDragMove by rememberUpdatedState(onCenterDragMove)
    val currentOnCenterDragEnd by rememberUpdatedState(onCenterDragEnd)

    Box(
        modifier = Modifier
            .size(wheelSize)
            .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .pointerInput(enabled, canRaise) {
                if (!enabled) return@pointerInput
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerR = size.width / 2f
                val innerR = outerR * 0.44f
                val trackR = outerR * 0.74f

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val startPos = down.position
                    val downTimeMs = down.uptimeMillis
                    var lastUptimeMs = downTimeMs
                    val dx0 = startPos.x - cx
                    val dy0 = startPos.y - cy
                    val r0 = hypot(dx0.toDouble(), dy0.toDouble()).toFloat()
                    val angle0 = ((Math.toDegrees(atan2(dy0.toDouble(), dx0.toDouble())).toFloat()) + 360f) % 360f

                    val baseFrac = (activeDragFraction ?: currentSliderFraction).coerceIn(0f, 1f)
                    val knobAngleRad = Math.toRadians((RADIAL_ARC_START_DEG + RADIAL_ARC_SWEEP_DEG * baseFrac).toDouble())
                    val kx = cx + (cos(knobAngleRad) * trackR).toFloat()
                    val ky = cy + (sin(knobAngleRad) * trackR).toFloat()
                    val hitKnob = canRaise && hypot((startPos.x - kx).toDouble(), (startPos.y - ky).toDouble()).toFloat() <= knobHitRadiusPx

                    if (r0 <= innerR) {
                        // Center chip: quick tap commits; flick up or drag onto table bets; slow drag repositions!
                        scope.launch { centerScale.animateTo(0.93f, tween(55)) }
                        var curDx = 0f
                        var curDy = 0f
                        var maxTravelPx = 0f
                        var moving = false
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, Offset.Zero)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change != null) lastUptimeMs = change.uptimeMillis
                                if (change == null || !change.pressed) break
                                change.consume()
                                // Accumulate incremental delta because the wheel itself moves with translation!
                                val delta = change.position - change.previousPosition
                                curDx += delta.x
                                curDy += delta.y
                                velocityTracker.addPosition(change.uptimeMillis, Offset(curDx, curDy))
                                val dist = hypot(curDx.toDouble(), curDy.toDouble()).toFloat()
                                maxTravelPx = max(maxTravelPx, dist)
                                if (!moving && dist > quickTapSlopPx) {
                                    moving = true
                                }
                                if (moving) {
                                    currentOnCenterDragMove(curDx, curDy, true)
                                }
                            }
                        } finally {
                            scope.launch {
                                centerScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                            }
                            val durationMs = (lastUptimeMs - downTimeMs).coerceAtLeast(0L)
                            val wasQuickTap = isQuickTap(durationMs, maxTravelPx, quickTapSlopPx)
                            val vel = velocityTracker.calculateVelocity()
                            currentOnCenterDragEnd(curDx, curDy, vel.x, -vel.y, wasQuickTap)
                        }
                    } else if (hitKnob || (canRaise && computeArcFractionFromAngle(angle0) != null)) {
                        // Top curved arc slider drag (continuous across endpoints + 28dp knob grab priority)
                        val initFrac = if (hitKnob) baseFrac else computeContinuousArcDragFraction(angle0)
                        activeDragFraction = initFrac
                        currentOnArcDragStateChange(true)
                        currentOnSliderFractionChange(initFrac)
                        val initLandmark = currentLandmarks.indexOfFirst { abs(it.fraction - initFrac) <= 0.015f }
                        lastHapticBucket = if (initLandmark >= 0) 100 + initLandmark else (initFrac * 12).roundToInt()
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) break
                                change.consume()
                                val dx = change.position.x - cx
                                val dy = change.position.y - cy
                                val a = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()) + 360f) % 360f
                                val frac = computeContinuousArcDragFraction(a)
                                activeDragFraction = frac
                                currentOnSliderFractionChange(frac)
                                val lmIdx = currentLandmarks.indexOfFirst { abs(it.fraction - frac) <= 0.015f }
                                val bucket = if (lmIdx >= 0) 100 + lmIdx else (frac * 12).roundToInt()
                                if (bucket != lastHapticBucket) {
                                    lastHapticBucket = bucket
                                    currentFeedback?.play(PokerCue.DRAG_THRESHOLD, false, currentHapticsEnabled)
                                }
                            }
                        } finally {
                            activeDragFraction = null
                            currentOnArcDragStateChange(false)
                        }
                    } else {
                        // Side (− / +) or Bottom preset wedges (commit on release inside ring)
                        var lastPos = startPos
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) break
                            change.consume()
                            lastPos = change.position
                        }
                        val dx = lastPos.x - cx
                        val dy = lastPos.y - cy
                        val r = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        if (r in (innerR * 0.85f)..(outerR * 1.15f)) {
                            val a = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()) + 360f) % 360f
                            val wedgeList = currentWedges
                            val wedgeIdx = computeRadialWedgeIndex(a, wedgeList.size)
                            when {
                                wedgeIdx in wedgeList.indices -> currentOnSelectWedge(wedgeIdx, wedgeList[wedgeIdx])
                                a in 154f..205f -> currentOnStepDown()
                                a <= 26f || a >= 335f -> currentOnStepUp()
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val labelRadiusDp = wheelSize * 0.365f
        val sideOffsetDp = wheelSize * 0.365f
        val centerChipDp = wheelSize * 0.42f

        // Midnight Emerald, Obsidian Slate & Champagne Gold casino wheel (matches table & room theme)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension / 2f
            val innerR = outerR * 0.44f
            val ringMidR = (outerR + innerR) / 2f
            val ringThick = outerR - innerR - 4.dp.toPx()

            // 1. Deep midnight emerald & obsidian metallic casing
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A3E2F), Color(0xFF0E241B), Color(0xFF07140F)),
                    center = Offset(cx, cy),
                    radius = outerR,
                ),
                radius = outerR,
                center = Offset(cx, cy),
            )
            // Crisp champagne gold outer rim
            drawCircle(
                color = PokerColors.Gold,
                radius = outerR - 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.8.dp.toPx()),
            )
            drawCircle(
                color = PokerColors.GoldSoft.copy(alpha = 0.25f),
                radius = outerR - 4.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 0.8.dp.toPx()),
            )

            // 2. Left (−) and Right (+) dark emerald-slate pockets (only when Hero can raise)
            val sideArcTopLeft = Offset(cx - ringMidR, cy - ringMidR)
            val sideArcSize = Size(ringMidR * 2f, ringMidR * 2f)
            if (canRaise) {
                drawArc(
                    color = Color(0xFF133327),
                    startAngle = 156f,
                    sweepAngle = 42f,
                    useCenter = false,
                    topLeft = sideArcTopLeft,
                    size = sideArcSize,
                    style = Stroke(width = ringThick * 0.78f),
                )
                drawArc(
                    color = Color(0xFF133327),
                    startAngle = -18f,
                    sweepAngle = 42f,
                    useCenter = false,
                    topLeft = sideArcTopLeft,
                    size = sideArcSize,
                    style = Stroke(width = ringThick * 0.78f),
                )
            }

            // 3. Bottom curved preset wedges (dark emerald glass -> solid champagne gold when selected)
            if (wedges.isNotEmpty()) {
                val perWedge = RADIAL_WEDGE_SWEEP_DEG / wedges.size
                val endDeg = RADIAL_WEDGE_START_DEG + RADIAL_WEDGE_SWEEP_DEG
                wedges.forEachIndexed { idx, wedge ->
                    val startA = endDeg - (idx + 1) * perWedge
                    val isSelected = isRadialWedgeSelected(
                        index = idx,
                        wedge = wedge,
                        raiseMode = raiseMode,
                        selectedWedgeIndex = selectedWedgeIndex,
                    )
                    drawArc(
                        color = if (isSelected) PokerColors.Gold else Color(0xFF102A20),
                        startAngle = startA + 1.4f,
                        sweepAngle = (perWedge - 2.8f).coerceAtLeast(4f),
                        useCenter = false,
                        topLeft = sideArcTopLeft,
                        size = sideArcSize,
                        style = Stroke(width = ringThick * 0.80f),
                    )
                }
            }

            // 4. Top Curved Arc Slider obsidian groove + champagne gold fill + machined gold knob
            val trackR = outerR * 0.74f
            val trackTopLeft = Offset(cx - trackR, cy - trackR)
            val trackSize = Size(trackR * 2f, trackR * 2f)
            if (canRaise) {
                drawArc(
                    color = Color(0xFF050E0A),
                    startAngle = RADIAL_ARC_START_DEG,
                    sweepAngle = RADIAL_ARC_SWEEP_DEG,
                    useCenter = false,
                    topLeft = trackTopLeft,
                    size = trackSize,
                    style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            // Subtle poker landmark tick dots along the arc (Pot highlighted in gold)
            if (canRaise) {
                landmarks.forEach { mark ->
                    val mRad = Math.toRadians((RADIAL_ARC_START_DEG + RADIAL_ARC_SWEEP_DEG * mark.fraction).toDouble())
                    val mx = cx + (cos(mRad) * trackR).toFloat()
                    val my = cy + (sin(mRad) * trackR).toFloat()
                    drawCircle(
                        color = if (mark.isPrimary) PokerColors.Gold.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.38f),
                        radius = (if (mark.isPrimary) 2.6.dp else 1.5.dp).toPx(),
                        center = Offset(mx, my),
                    )
                }
            }
            if (canRaise && displayFraction > 0.01f) {
                drawArc(
                    color = PokerColors.Gold,
                    startAngle = RADIAL_ARC_START_DEG,
                    sweepAngle = RADIAL_ARC_SWEEP_DEG * displayFraction,
                    useCenter = false,
                    topLeft = trackTopLeft,
                    size = trackSize,
                    style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            if (canRaise) {
                val knobAngleRad = Math.toRadians((RADIAL_ARC_START_DEG + RADIAL_ARC_SWEEP_DEG * displayFraction).toDouble())
                val kx = cx + (cos(knobAngleRad) * trackR).toFloat()
                val ky = cy + (sin(knobAngleRad) * trackR).toFloat()
                val knobRadius = 9.5.dp.toPx() * (if (isKnobDragging) 1.18f else 1f)
                if (isKnobDragging) {
                    drawCircle(
                        color = PokerColors.Gold.copy(alpha = 0.28f),
                        radius = knobRadius * 1.65f,
                        center = Offset(kx, ky),
                    )
                }
                drawCircle(
                    color = Color(0x88000000),
                    radius = knobRadius + 1.dp.toPx(),
                    center = Offset(kx, ky + 1.5.dp.toPx()),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF4CC), PokerColors.Gold, Color(0xFF9C7224)),
                        center = Offset(kx - 2.dp.toPx(), ky - 2.dp.toPx()),
                        radius = knobRadius + 1.5.dp.toPx(),
                    ),
                    radius = knobRadius,
                    center = Offset(kx, ky),
                )
                drawCircle(
                    color = Color(0xFF0A1A13),
                    radius = knobRadius,
                    center = Offset(kx, ky),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }

            // 5. Inner obsidian bezel ring surrounding the center chip button
            drawCircle(
                color = Color(0xFF050D0A),
                radius = innerR + 3.dp.toPx(),
                center = Offset(cx, cy),
            )
        }

        // Side − and + labels in champagne gold (only when Hero can raise)
        val sideFontSp = if (wheelSize >= 180.dp) 22.sp else 19.sp
        val wedgeFontSp = if (wheelSize >= 180.dp) 13.sp else 11.5.sp
        if (canRaise) {
            Text(
                text = "−",
                color = PokerColors.Gold,
                fontSize = sideFontSp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.offset(x = -sideOffsetDp, y = 2.dp),
            )
            Text(
                text = "+",
                color = PokerColors.Gold,
                fontSize = sideFontSp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.offset(x = sideOffsetDp, y = 2.dp),
            )
        }

        // Bottom preset wedge labels positioned along the arc
        if (wedges.isNotEmpty()) {
            val perWedge = RADIAL_WEDGE_SWEEP_DEG / wedges.size
            val endDeg = RADIAL_WEDGE_START_DEG + RADIAL_WEDGE_SWEEP_DEG
            wedges.forEachIndexed { idx, wedge ->
                val midAngleDeg = endDeg - (idx + 0.5f) * perWedge
                val rad = Math.toRadians(midAngleDeg.toDouble())
                val lx = (cos(rad) * labelRadiusDp.value).dp
                val ly = (sin(rad) * labelRadiusDp.value).dp
                val isSelected = isRadialWedgeSelected(
                    index = idx,
                    wedge = wedge,
                    raiseMode = raiseMode,
                    selectedWedgeIndex = selectedWedgeIndex,
                )
                Text(
                    text = wedge.label,
                    color = if (isSelected) Color(0xFF08140F) else Color(0xFFE6EFEA),
                    fontSize = wedgeFontSp,
                    lineHeight = wedgeFontSp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset(x = lx, y = ly),
                )
            }
        }

        // Center Glowing Action Chip Button (Midnight Emerald / Obsidian-Gold / Crimson)
        val centerBrush = when (spec.actionKind) {
            ActionKind.ALL_IN -> Brush.radialGradient(listOf(Color(0xFF8B1D24), Color(0xFF4D0D12)))
            ActionKind.RAISE_TO, ActionKind.BET -> Brush.radialGradient(listOf(Color(0xFF2B220D), Color(0xFF151005)))
            else -> Brush.radialGradient(listOf(Color(0xFF124633), Color(0xFF08241A)))
        }
        val centerBorderColor = when (spec.actionKind) {
            ActionKind.ALL_IN -> PokerColors.CrimsonFold
            ActionKind.RAISE_TO, ActionKind.BET -> PokerColors.Gold
            else -> Color(0xFF22C55E)
        }
        val centerTitleColor = when (spec.actionKind) {
            ActionKind.ALL_IN -> Color(0xFFFFD6D9)
            ActionKind.RAISE_TO, ActionKind.BET -> PokerColors.Gold
            else -> Color(0xFF86EFAC)
        }
        Box(
            modifier = Modifier
                .size(centerChipDp)
                .graphicsLayer {
                    val s = centerScale.value
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .background(centerBrush)
                .border(3.dp, centerBorderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "↑ ${spec.title.uppercase()}",
                    color = centerTitleColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 12.sp,
                    maxLines = 1,
                )
                Text(
                    text = spec.amountLabel,
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal data class PreActionCasinoChipPalette(
    val bodyColors: List<Color>,
    val medallionColors: List<Color>,
)

internal fun preActionCasinoChipPalette(
    chipColor: Color,
    isArmed: Boolean,
): PreActionCasinoChipPalette = when (chipColor) {
    Color(0xFFD99B26) -> PreActionCasinoChipPalette(
        bodyColors = listOf(Color(0xFFF0BA4B), Color(0xFFD99B26), Color(0xFF80560D)),
        medallionColors = if (isArmed) {
            listOf(Color(0xFF38290C), Color(0xFF1E1606), Color(0xFF0F0B03))
        } else {
            listOf(Color(0xFF2B1F09), Color(0xFF161004), Color(0xFF0B0802))
        },
    )
    Color(0xFFC62828) -> PreActionCasinoChipPalette(
        bodyColors = listOf(Color(0xFFE03A3A), Color(0xFFC62828), Color(0xFF6E1212)),
        medallionColors = if (isArmed) {
            listOf(Color(0xFF451214), Color(0xFF24080A), Color(0xFF130405))
        } else {
            listOf(Color(0xFF360C0E), Color(0xFF1C0607), Color(0xFF0F0304))
        },
    )
    else -> PreActionCasinoChipPalette(
        bodyColors = listOf(Color(0xFF2D84DB), Color(0xFF1E6BB8), Color(0xFF0E3A6B)),
        medallionColors = if (isArmed) {
            listOf(Color(0xFF192E47), Color(0xFF0D1A2B), Color(0xFF060D17))
        } else {
            listOf(Color(0xFF0F2640), Color(0xFF081626), Color(0xFF040B14))
        },
    )
}

@Composable
internal fun PreActionCasinoChip(
    chipSize: androidx.compose.ui.unit.Dp,
    spec: RealWorldChipActionSpec,
    isArmed: Boolean,
    enabled: Boolean,
    onCenterDragMove: (dx: Float, dy: Float, isMoving: Boolean) -> Unit,
    onCenterDragEnd: (dx: Float, dy: Float, velocityXPxPerSec: Float, upwardVelocityPxPerSec: Float, wasQuickTap: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val centerScale = remember { Animatable(1f) }
    val quickTapSlopPx = with(density) { 14.dp.toPx() }
    val currentOnCenterDragMove by rememberUpdatedState(onCenterDragMove)
    val currentOnCenterDragEnd by rememberUpdatedState(onCenterDragEnd)

    val isAllIn = spec.actionKind == ActionKind.ALL_IN
    val eyebrowText = when {
        isArmed && isAllIn -> "✓ ALL-IN"
        isArmed -> "✓ AUTO CALL"
        isAllIn -> "↑ AUTO ALL-IN"
        else -> "↑ AUTO CALL"
    }
    val eyebrowColor = when {
        isArmed -> Color(0xFFFFE599)
        isAllIn -> Color(0xFFFFD6D9)
        else -> PokerColors.Gold
    }

    Box(
        modifier = Modifier
            .size(chipSize)
            .graphicsLayer {
                scaleX = centerScale.value
                scaleY = centerScale.value
            }
            .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val downTimeMs = down.uptimeMillis
                    var lastUptimeMs = downTimeMs
                    scope.launch { centerScale.animateTo(0.93f, tween(55)) }
                    var curDx = 0f
                    var curDy = 0f
                    var maxTravelPx = 0f
                    var moving = false
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, Offset.Zero)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change != null) lastUptimeMs = change.uptimeMillis
                            if (change == null || !change.pressed) break
                            change.consume()
                            val delta = change.position - change.previousPosition
                            curDx += delta.x
                            curDy += delta.y
                            velocityTracker.addPosition(change.uptimeMillis, Offset(curDx, curDy))
                            val dist = hypot(curDx.toDouble(), curDy.toDouble()).toFloat()
                            maxTravelPx = max(maxTravelPx, dist)
                            if (!moving && dist > quickTapSlopPx) {
                                moving = true
                            }
                            if (moving) {
                                currentOnCenterDragMove(curDx, curDy, true)
                            }
                        }
                    } finally {
                        scope.launch {
                            centerScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                        }
                        val durationMs = (lastUptimeMs - downTimeMs).coerceAtLeast(0L)
                        val wasQuickTap = isQuickTap(durationMs, maxTravelPx, quickTapSlopPx)
                        val vel = velocityTracker.calculateVelocity()
                        currentOnCenterDragEnd(curDx, curDy, vel.x, -vel.y, wasQuickTap)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f

            // Base clay/metallic radial gradient fill aligned with canonical denomination tier
            val palette = preActionCasinoChipPalette(spec.chipColor, isArmed)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = palette.bodyColors,
                    center = Offset(cx - r * 0.18f, cy - r * 0.22f),
                    radius = r * 1.15f,
                ),
                radius = r,
                center = Offset(cx, cy),
            )

            // 8 bold casino clay edge inlays (warm ivory + champagne-gold center accent)
            val inlayColor = Color(0xFFFAF0D4).copy(alpha = if (isArmed) 0.95f else 0.90f)
            val inlayR = r - 6.dp.toPx()
            val inlayTopLeft = Offset(cx - inlayR, cy - inlayR)
            val inlaySize = Size(inlayR * 2f, inlayR * 2f)
            for (i in 0 until 8) {
                drawArc(
                    color = inlayColor,
                    startAngle = i * 45f - 9f,
                    sweepAngle = 18f,
                    useCenter = false,
                    topLeft = inlayTopLeft,
                    size = inlaySize,
                    style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Butt),
                )
                drawArc(
                    color = PokerColors.Gold.copy(alpha = 0.75f),
                    startAngle = i * 45f - 3f,
                    sweepAngle = 6f,
                    useCenter = false,
                    topLeft = inlayTopLeft,
                    size = inlaySize,
                    style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Butt),
                )
            }

            // Outer soft champagne-gold glow when armed
            if (isArmed) {
                drawCircle(
                    color = PokerColors.Gold.copy(alpha = 0.42f),
                    radius = r - 2.5.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 5.5.dp.toPx()),
                )
            }

            // Crisp outer metallic champagne-gold rim stroke
            val rimColor = if (isArmed) Color(0xFFFFE599) else PokerColors.Gold
            val rimWidth = if (isArmed) 2.8.dp.toPx() else 2.2.dp.toPx()
            drawCircle(
                color = rimColor,
                radius = r - 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = rimWidth),
            )

            // Subtle top specular rim sheen
            val sheenR = r - 3.dp.toPx()
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = 210f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(cx - sheenR, cy - sheenR),
                size = Size(sheenR * 2f, sheenR * 2f),
                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
            )

            // Inner recessed obsidian medallion + champagne-gold border + micro-ring
            val innerR = r * 0.69f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = palette.medallionColors,
                    center = Offset(cx, cy - innerR * 0.14f),
                    radius = innerR * 1.1f,
                ),
                radius = innerR,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = if (isArmed) Color(0xFFFFE599) else PokerColors.Gold.copy(alpha = 0.80f),
                radius = innerR,
                center = Offset(cx, cy),
                style = Stroke(width = if (isArmed) 1.8.dp.toPx() else 1.5.dp.toPx()),
            )
            drawCircle(
                color = PokerColors.Gold.copy(alpha = 0.28f),
                radius = innerR * 0.89f,
                center = Offset(cx, cy),
                style = Stroke(width = 0.8.dp.toPx()),
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = eyebrowText,
                color = eyebrowColor,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = spec.amountLabel,
                color = Color.White,
                fontSize = 22.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun isPreActionOptionSelected(
    option: PreActionOption,
    viewerPreAction: PreActionKind,
    viewerPreActionAmount: Long,
    currentBet: Long,
    allowCheckOrFoldAlias: Boolean = true,
): Boolean = when (option.kind) {
    PreActionKind.PRE_ACTION_CALL ->
        viewerPreAction == PreActionKind.PRE_ACTION_CALL && viewerPreActionAmount >= currentBet
    PreActionKind.PRE_ACTION_FOLD ->
        viewerPreAction == PreActionKind.PRE_ACTION_FOLD ||
            (allowCheckOrFoldAlias && viewerPreAction == PreActionKind.PRE_ACTION_CHECK_OR_FOLD)
    else -> viewerPreAction == option.kind
}

@Composable
internal fun ShowMuckPickerBar(
    postSecs: Int,
    cardCount: Int,
    selectedShowMask: Int,
    alreadyShownMask: Int,
    onShowCards: (ShowMask, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allMask = (1 shl cardCount.coerceIn(2, 5)) - 1
    val unshownMask = allMask and alreadyShownMask.inv()
    val effectiveSelection = selectedShowMask and unshownMask
    val selectedCount = Integer.bitCount(effectiveSelection)
    val unshownCount = Integer.bitCount(unshownMask)

    val primaryTitle = when {
        selectedCount == 0 -> if (alreadyShownMask != 0) "Show Rest" else "Show All"
        selectedCount == unshownCount && alreadyShownMask == 0 -> "Show All"
        selectedCount == 1 -> "Show 1 Card"
        else -> "Show $selectedCount Cards"
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = if (postSecs > 0) "Tap cards to show • ${postSecs}s" else "Tap cards to show",
            color = PokerColors.Gold,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xE0091913))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .height(30.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF132E23))
                    .border(1.dp, PokerColors.Gold.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
                    .clickable { onShowCards(ShowMask.MUCK, 0) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Muck",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Box(
                modifier = Modifier
                    .height(30.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(PokerColors.Gold)
                    .clickable {
                        if (selectedCount == 0) {
                            if (alreadyShownMask != 0) {
                                onShowCards(ShowMask.CUSTOM, unshownMask)
                            } else {
                                onShowCards(ShowMask.BOTH, 0)
                            }
                        } else {
                            onShowCards(ShowMask.CUSTOM, effectiveSelection)
                        }
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = primaryTitle,
                    color = Color(0xFF1A1304),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
internal fun PreActionToggleBar(
    options: List<PreActionOption>,
    viewerPreAction: PreActionKind,
    viewerPreActionAmount: Long,
    currentBet: Long,
    hapticsEnabled: Boolean,
    onSelect: (PreActionOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val allowCheckOrFoldAlias = options.none { it.kind == PreActionKind.PRE_ACTION_CHECK_OR_FOLD }
        options.forEach { option ->
            val selected = isPreActionOptionSelected(
                option = option,
                viewerPreAction = viewerPreAction,
                viewerPreActionAmount = viewerPreActionAmount,
                currentBet = currentBet,
                allowCheckOrFoldAlias = allowCheckOrFoldAlias,
            )
            val isFold = option.kind == PreActionKind.PRE_ACTION_FOLD
            val bgColor = when {
                selected && isFold -> Color(0xFF3A1216)
                selected -> Color(0xFF143D2C)
                else -> Color(0xCC0D231B)
            }
            val borderColor = when {
                selected && isFold -> PokerColors.CrimsonFold
                selected -> PokerColors.Gold
                else -> Color.White.copy(alpha = 0.22f)
            }
            val textColor = when {
                selected && isFold -> Color(0xFFFFD6D9)
                selected -> PokerColors.Gold
                else -> PokerColors.TextPrimary
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bgColor)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelect(option)
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (selected) "✓ ${option.label}" else option.label,
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomBetKeypadModal(
    initialAmount: Long,
    minRaise: Long,
    maxTotal: Long,
    potRaiseAmount: Long,
    currentBet: Long,
    potTotal: Long,
    playerStreetBet: Long,
    bigBlind: Long,
    street: Street,
    isPlo4: Boolean,
    displayInBigBlinds: Boolean,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bbMode by remember { mutableStateOf(displayInBigBlinds) }
    var inputText by remember {
        mutableStateOf(
            if (displayInBigBlinds) {
                val bb = initialAmount.toDouble() / maxOf(1L, bigBlind).toDouble()
                if (bb % 1.0 == 0.0) bb.toLong().toString() else String.format(Locale.US, "%.1f", bb)
            } else {
                initialAmount.toString()
            },
        )
    }

    val parsedChips = inputText.trim().let { t ->
        if (t.isEmpty()) {
            null
        } else if (bbMode) {
            t.toDoubleOrNull()?.let { (it * maxOf(1L, bigBlind)).roundToInt().toLong() }
        } else {
            t.toLongOrNull()
        }
    }
    val clampedPreview = (parsedChips ?: initialAmount).coerceIn(minRaise, maxTotal)
    val liveBadge = formatLiveSizingBadge(
        amount = clampedPreview,
        currentBet = currentBet,
        potTotal = potTotal,
        playerStreetBet = playerStreetBet,
        bigBlind = bigBlind,
        street = street,
        maxTotal = maxTotal,
        isPlo4 = isPlo4,
    )
    val quickOverbets = remember(minRaise, maxTotal, potRaiseAmount, currentBet, bigBlind, isPlo4) {
        buildOverbetPresetWedges(minRaise, maxTotal, potRaiseAmount, currentBet, bigBlind, isPlo4)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0E1F18),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Custom Bet Size",
                    color = PokerColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF163126))
                        .border(1.dp, PokerColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                        .clickable {
                            bbMode = !bbMode
                            inputText = if (bbMode) {
                                val bb = clampedPreview.toDouble() / maxOf(1L, bigBlind).toDouble()
                                if (bb % 1.0 == 0.0) bb.toLong().toString() else String.format(Locale.US, "%.1f", bb)
                            } else {
                                clampedPreview.toString()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (bbMode) "BB" else "Chips",
                        color = PokerColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it.filter { ch -> ch.isDigit() || (bbMode && ch == '.') } },
                    singleLine = true,
                    placeholder = {
                        Text(if (bbMode) "Amount in BB" else "Exact chips", color = PokerColors.TextMuted)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = if (bbMode) KeyboardType.Decimal else KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF0B1813),
                        unfocusedContainerColor = Color(0xFF0B1813),
                        focusedBorderColor = PokerColors.Gold,
                        unfocusedBorderColor = PokerColors.Gold.copy(alpha = 0.5f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF163126))
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = liveBadge,
                        color = PokerColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Min: ${formatChipAmount(minRaise, bigBlind, bbMode)}",
                    color = PokerColors.TextMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Max: ${formatChipAmount(maxTotal, bigBlind, bbMode)}",
                    color = PokerColors.TextMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (quickOverbets.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickOverbets.forEach { w ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF142C22))
                                .border(1.dp, PokerColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .clickable { onApply(w.amount) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = w.label,
                                color = PokerColors.Gold,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Cancel", color = PokerColors.TextPrimary)
                }
                Button(
                    onClick = { onApply(clampedPreview) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1304),
                    ),
                ) {
                    Text(
                        text = "Set ${formatChipAmount(clampedPreview, bigBlind, displayInBigBlinds)}",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}
