package com.example.clubpoker.ui.table

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.clubpoker.data.GameplayDisplayPrefs
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.SeatStatus
import com.example.clubpoker.proto.ShowMask
import com.example.clubpoker.proto.Street
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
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
        val chipColor = when {
            isAllIn -> PokerColors.CrimsonFold
            selectedRaise >= bbStep * 10 -> PokerColors.Gold
            else -> PokerColors.EmeraldAction
        }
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
    val chipColor = when {
        isAllIn -> PokerColors.CrimsonFold
        !isRaising -> PokerColors.EmeraldAction
        selectedRaise >= bbStep * 10 -> PokerColors.Gold
        else -> PokerColors.EmeraldAction
    }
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
internal const val RADIAL_WEDGE_START_DEG = 32f
internal const val RADIAL_WEDGE_SWEEP_DEG = 116f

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
 * Builds up to 4 compact preset wedges for the bottom rim of [RadialBettingWheel].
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
        val picked = when {
            presets.size <= 3 -> presets
            presets.size == 4 -> presets.drop(1) // e.g. [1/3, 1/2, 3/4, Pot] -> [1/2, 3/4, Pot]
            else -> listOf(presets[1], presets[presets.size - 2], presets.last()) // e.g. [1/2, Pot, All]
        }
        buildList {
            add(RadialPresetWedge(label = "Call", isCall = true, amount = toCall))
            picked.forEach { add(RadialPresetWedge(label = compact(it.label), isCall = false, amount = it.amount)) }
        }
    } else {
        val picked = when {
            presets.size <= 4 -> presets
            else -> listOf(presets[0], presets[1], presets[presets.size - 2], presets.last())
        }
        picked.map { RadialPresetWedge(label = compact(it.label), isCall = false, amount = it.amount) }
    }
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
    onSaveWheelPosition: (Float, Float) -> Unit,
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
    val canRaise = hero != null && maxTotal > state.currentBet
    val bbStep = state.bigBlind.coerceAtLeast(1L)
    val enabled = state.pendingActionMsgId == null

    var raiseMode by remember(state.handId, state.turnToken, toCall) {
        mutableStateOf(toCall == 0L)
    }
    var sliderValue by remember(state.handId, state.turnToken, minRaise, maxTotal) {
        mutableFloatStateOf(minRaise.toFloat())
    }
    val selectedRaise = sliderValue.roundToInt().toLong().coerceIn(minRaise, maxTotal)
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
                playerStreetBet = hero?.streetBet ?: 0L,
            )
        } else {
            emptyList()
        }
    }
    val wedges = remember(toCall, presets) { buildRadialPresetWedges(toCall, presets) }

    val chipSpec = if (hero != null && state.isHeroTurn) {
        computeRealWorldChipSpec(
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
    } else {
        null
    }

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val matCheckRipple = remember { Animatable(0f) }
    var matTapOffset by remember { mutableStateOf(Offset.Zero) }

    // Live wheel drag state (for repositioning inside action felt OR dragging onto table to bet)
    val wheelDragX = remember { Animatable(0f) }
    val wheelDragY = remember { Animatable(0f) }
    val wheelTossAlpha = remember { Animatable(1f) }
    var wheelDragBanner by remember { mutableStateOf<String?>(null) }
    var wheelOverTable by remember { mutableStateOf(false) }

    val isRitEligible = hero != null && (state.ritEligibleSeats.isEmpty() || hero.seat in state.ritEligibleSeats)
    val hasCardsInHand = hero != null && (hero.holeCards.isNotEmpty() || hero.holeCardCount > 0)
    val heroAlreadyShown = hero != null && hero.seat in state.showdownRevealedSeats
    val showMuckPending = hero != null &&
        state.street == Street.SHOWDOWN &&
        hasCardsInHand &&
        !heroAlreadyShown &&
        state.showMuckDecidedHandId != state.handId
    val heroMucked = hero != null &&
        state.street == Street.SHOWDOWN &&
        state.showMuckDecidedHandId == state.handId &&
        state.showMuckChoice == ShowMask.MUCK
    val showRebuyCta = hero != null &&
        hero.stack == 0L &&
        !state.isHeroTurn &&
        !state.isPaused &&
        !state.tableTerminated &&
        state.street in listOf(Street.WAITING, Street.SHOWDOWN)
    val canDoubleTapCheck = hero != null && state.isHeroTurn && toCall == 0L && enabled
    val hasPrompt = (state.ritOffered && isRitEligible) ||
        state.rabbitHuntAvailable ||
        showMuckPending

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val tableFraction = 0.55f
        val dividerYPx = totalHeightPx * tableFraction
        val matHeightDp = maxHeight * (1f - tableFraction)
        val wheelSizeDp = 168.dp
        val wheelSizePx = with(density) { wheelSizeDp.toPx() }

        // Strict resting bounds for RadialBettingWheel INSIDE the action felt (below gold divider)
        val padXPx = with(density) { 6.dp.toPx() }
        val padTopPx = with(density) { 6.dp.toPx() }
        val padBottomPx = with(density) { 24.dp.toPx() }
        val minWheelX = padXPx
        val maxWheelX = (totalWidthPx - wheelSizePx - padXPx).coerceAtLeast(minWheelX)
        val minWheelY = dividerYPx + padTopPx
        val maxWheelY = (totalHeightPx - wheelSizePx - padBottomPx).coerceAtLeast(minWheelY)

        val (clampedNormX, clampedNormY) = clampWheelNormalizedPos(
            displayPrefs.radialWheelPosX,
            displayPrefs.radialWheelPosY,
        )
        val restingWheelX = minWheelX + clampedNormX * (maxWheelX - minWheelX)
        val restingWheelY = minWheelY + clampedNormY * (maxWheelY - minWheelY)

        // Responsive full-area hole card dimensions that auto-squeeze only when contextual prompts appear
        val cardCount = hero?.holeCards?.size ?: 2
        val (targetCardW, targetCardH) = computeFeltMatCardSize(
            matWidthDp = maxWidth.value,
            matHeightDp = matHeightDp.value,
            cardCount = cardCount,
            hasContextualPrompt = hasPrompt,
        )
        val animatedCardW by animateDpAsState(
            targetValue = targetCardW.dp,
            animationSpec = tween(180),
            label = "feltCardW",
        )
        val animatedCardH by animateDpAsState(
            targetValue = targetCardH.dp,
            animationSpec = tween(180),
            label = "feltCardH",
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top Poker Table Arena (~55% height)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(tableFraction),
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

            // 3. Bottom Personal Felt Mat (~45% height) — full-area fanned cards + double-tap check + clean prompts
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f - tableFraction)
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
                                matTapOffset = tapPos
                                feedback.play(
                                    PokerCue.CHECK_KNOCK,
                                    displayPrefs.soundEffectsEnabled,
                                    displayPrefs.hapticsEnabled,
                                )
                                scope.launch {
                                    matCheckRipple.snapTo(0.05f)
                                    matCheckRipple.animateTo(1f, tween(280))
                                    matCheckRipple.snapTo(0f)
                                }
                                onAction(ActionKind.CHECK, 0L)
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

                // Contextual prompts neatly docked inside the TOP of the personal felt mat (cards auto-squeeze below!)
                if (hasPrompt) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp, start = 12.dp, end = 12.dp)
                            .zIndex(20f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.ritOffered && isRitEligible) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onRit(true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp),
                                ) { Text("Run It Twice: YES", color = Color.White, fontSize = 12.sp, maxLines = 1) }
                                OutlinedButton(
                                    onClick = { onRit(false) },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp),
                                ) { Text("Once", color = Color.White, fontSize = 12.sp, maxLines = 1) }
                            }
                        }
                        if (state.rabbitHuntAvailable) {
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
                                    text = "Rabbit Hunt Peek",
                                    color = PokerColors.Gold,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        if (showMuckPending) {
                            val isPlo = state.variant == com.example.clubpoker.proto.GameVariant.PLO4 ||
                                (hero?.holeCards?.size ?: 0) > 2
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xCC091913))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                val chipColors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFF132E23),
                                    labelColor = Color.White,
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { onShowCards(ShowMask.FIRST, 0) },
                                    colors = chipColors,
                                    label = { Text("Show 1", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.height(28.dp),
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { onShowCards(ShowMask.SECOND, 0) },
                                    colors = chipColors,
                                    label = { Text("Show 2", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.height(28.dp),
                                )
                                if (isPlo) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { onShowCards(ShowMask.CUSTOM, 0b0100) },
                                        colors = chipColors,
                                        label = { Text("Show 3", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.height(28.dp),
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { onShowCards(ShowMask.CUSTOM, 0b1000) },
                                        colors = chipColors,
                                        label = { Text("Show 4", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.height(28.dp),
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = { onShowCards(ShowMask.BOTH, 0) },
                                    colors = chipColors,
                                    label = {
                                        Text(
                                            text = if (isPlo) "Show All" else "Show Both",
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                    modifier = Modifier.height(28.dp),
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { onShowCards(ShowMask.MUCK, 0) },
                                    colors = chipColors,
                                    label = { Text("Muck", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.height(28.dp),
                                )
                            }
                        }
                    }
                }

                // FULL-AREA Fanned Hero Hole Cards resting on the personal felt mat (auto-squeeze for prompts)
                if (hero != null && hero.holeCards.isNotEmpty()) {
                    val heroWinningCards = if (hero.seat in state.winningSeatIndices && state.winningCardsAll.isNotEmpty()) {
                        state.winningCardsAll
                    } else {
                        emptySet()
                    }
                    val (hideCards, forcedRevealed) = resolveHeroShowdownCardVisibility(
                        hideByDefaultPref = if (state.isAllInRunout && hero.status != SeatStatus.FOLDED) false else displayPrefs.hideHoleCardsByDefault,
                        heroAlreadyShown = heroAlreadyShown,
                        showMuckChoice = state.showMuckChoice,
                        decidedThisHand = state.street == Street.SHOWDOWN && state.showMuckDecidedHandId == state.handId,
                        hasWinningCombo = heroWinningCards.isNotEmpty(),
                        showMuckCustomMask = state.showMuckCustomMask,
                    )
                    val canDragToFold = state.isHeroTurn && toCall > 0L && enabled
                    val isTwoCard = hero.holeCards.size == 2

                    PeekableHoleCardTray(
                        cards = hero.holeCards,
                        handId = state.handId,
                        hideByDefault = hideCards,
                        dimmed = heroMucked,
                        fourColorDeck = displayPrefs.fourColorDeck,
                        hapticsEnabled = displayPrefs.hapticsEnabled,
                        soundEnabled = displayPrefs.soundEffectsEnabled,
                        feedback = feedback,
                        canDragToFold = canDragToFold,
                        onFoldByMuck = { onAction(ActionKind.FOLD, 0L) },
                        canDoubleTapCheck = canDoubleTapCheck,
                        onDoubleTapCheck = { onAction(ActionKind.CHECK, 0L) },
                        highlightedCards = heroWinningCards,
                        forcedRevealedIndices = forcedRevealed,
                        cardWidth = animatedCardW,
                        cardHeight = animatedCardH,
                        cardSpacing = if (isTwoCard) (-20).dp else (-4).dp,
                        fanAngleDeg = if (isTwoCard) 7.5f else 3f,
                        showPeekHint = false,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp)
                            .zIndex(5f),
                    )
                } else if (showRebuyCta) {
                    Button(
                        onClick = onOpenTopUp,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.Gold,
                            contentColor = Color(0xFF1A1304),
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        Text("Rebuy Chips", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

                // Subtle bottom-edge status or contextual gesture whisper
                val footerText = when {
                    state.isHeroTurn && toCall == 0L -> "Double-tap felt to check • Flick or tap wheel to bet"
                    state.isHeroTurn && toCall > 0L -> "Flick or tap wheel to call/raise • Flick cards up to fold"
                    state.tableTerminated -> "Table closed"
                    state.isPaused -> "Table paused"
                    hero == null -> "Tap any '+ Sit' seat to join the table"
                    state.actingSeat != null -> {
                        val name = state.seats.firstOrNull { it.seat == state.actingSeat }?.displayName
                            ?.ifBlank { "Seat ${state.actingSeat + 1}" } ?: "player"
                        "Waiting for $name to act..."
                    }
                    state.street == Street.SHOWDOWN -> "Hand complete • Next hand dealing shortly"
                    state.seatedCount < 2 -> "Waiting for another player to sit..."
                    else -> "Waiting for next hand..."
                }
                Text(
                    text = footerText,
                    color = if (state.isHeroTurn) PokerColors.GoldSoft else Color(0xB3DCE8E0),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp, start = 12.dp, end = 12.dp),
                )
            }
        }

        // 4. Movable Radial Casino Betting Wheel — confined strictly INSIDE action felt at rest;
        //    crosses onto the table side ONLY when actively dragged upward to bet!
        AnimatedVisibility(
            visible = chipSpec != null,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.88f, animationSpec = tween(160)),
            exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.90f, animationSpec = tween(110)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    IntOffset(
                        x = (restingWheelX + wheelDragX.value).roundToInt(),
                        y = (restingWheelY + wheelDragY.value).roundToInt(),
                    )
                }
                .graphicsLayer {
                    alpha = wheelTossAlpha.value
                    val s = if (wheelOverTable) 1.07f else 1f
                    scaleX = s
                    scaleY = s
                }
                .zIndex(30f),
        ) {
            val spec = chipSpec
            if (spec != null) {
                val sliderFraction = if (canRaise && maxTotal > minRaise) {
                    if (raiseMode) {
                        ((selectedRaise - minRaise).toFloat() / (maxTotal - minRaise).toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                } else {
                    0f
                }
                RadialBettingWheel(
                    wheelSize = wheelSizeDp,
                    spec = spec,
                    wedges = wedges,
                    raiseMode = raiseMode,
                    selectedRaise = selectedRaise,
                    canRaise = canRaise,
                    sliderFraction = sliderFraction,
                    enabled = enabled,
                    hapticsEnabled = displayPrefs.hapticsEnabled,
                    feedback = feedback,
                    onSliderFractionChange = { frac ->
                        if (canRaise && maxTotal > minRaise) {
                            raiseMode = true
                            val raw = minRaise + ((maxTotal - minRaise) * frac).roundToInt().toLong()
                            val snapped = if (raw >= maxTotal - bbStep / 2) {
                                maxTotal
                            } else {
                                ((raw - minRaise) / bbStep) * bbStep + minRaise
                            }
                            sliderValue = snapped.coerceIn(minRaise, maxTotal).toFloat()
                        }
                    },
                    onStepDown = {
                        if (toCall > 0L && (!raiseMode || selectedRaise <= minRaise)) {
                            raiseMode = false
                        } else if (canRaise) {
                            raiseMode = true
                            sliderValue = (selectedRaise - bbStep).coerceIn(minRaise, maxTotal).toFloat()
                        }
                        if (displayPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onStepUp = {
                        if (canRaise) {
                            if (!raiseMode) {
                                raiseMode = true
                                sliderValue = minRaise.toFloat()
                            } else {
                                sliderValue = (selectedRaise + bbStep).coerceIn(minRaise, maxTotal).toFloat()
                            }
                            if (displayPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onSelectWedge = { wedge ->
                        if (wedge.isCall) {
                            raiseMode = false
                        } else if (canRaise) {
                            raiseMode = true
                            sliderValue = wedge.amount.coerceIn(minRaise, maxTotal).toFloat()
                        }
                        if (displayPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onCenterDragMove = { dx, dy, isMoving ->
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
                        wheelOverTable = overTable
                        wheelDragBanner = when {
                            !isMoving -> null
                            overTable -> "✓ Release on table to ${spec.title} ${spec.amountLabel}"
                            else -> "Move wheel • Flick up to ${spec.title}"
                        }
                        scope.launch {
                            wheelDragX.snapTo(clampedDx)
                            wheelDragY.snapTo(clampedDy)
                        }
                    },
                    onCenterDragEnd = { dx, dy, upwardVelocityPxPerSec, wasQuickTap ->
                        val finalCenterY = restingWheelY + wheelSizePx / 2f + wheelDragY.value
                        val flickVelThreshold = with(density) { 720.dp.toPx() }
                        val flickMinDist = with(density) { 24.dp.toPx() }
                        val committedByDragOrFlick = isWheelBetDraggedOntoTable(finalCenterY, dividerYPx) ||
                            isUpwardFlickCommit(
                                dx = dx,
                                dy = dy,
                                upwardVelocityPxPerSec = upwardVelocityPxPerSec,
                                velocityThresholdPxPerSec = flickVelThreshold,
                                minUpwardDistancePx = flickMinDist,
                            )
                        wheelDragBanner = null
                        wheelOverTable = false

                        if (committedByDragOrFlick) {
                            feedback.play(spec.commitCue, displayPrefs.soundEffectsEnabled, displayPrefs.hapticsEnabled)
                            scope.launch {
                                launch {
                                    wheelDragY.animateTo(
                                        wheelDragY.value - with(density) { 92.dp.toPx() },
                                        tween(130, easing = FastOutLinearInEasing),
                                    )
                                }
                                launch {
                                    wheelTossAlpha.animateTo(0f, tween(130))
                                }.join()
                                onAction(spec.actionKind, spec.commitAmount)
                                wheelDragX.snapTo(0f)
                                wheelDragY.snapTo(0f)
                                wheelTossAlpha.snapTo(1f)
                            }
                        } else if (wasQuickTap) {
                            feedback.play(spec.commitCue, displayPrefs.soundEffectsEnabled, displayPrefs.hapticsEnabled)
                            scope.launch {
                                wheelDragX.snapTo(0f)
                                wheelDragY.snapTo(0f)
                            }
                            onAction(spec.actionKind, spec.commitAmount)
                        } else {
                            // Repositioned inside the action felt — persist new clamped normalized anchor!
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
                            }
                        }
                    },
                )
            }
        }

        // Floating Betting-Line Drop Indicator above the gold divider when dragging the wheel
        AnimatedVisibility(
            visible = wheelDragBanner != null,
            enter = fadeIn(tween(90)),
            exit = fadeOut(tween(110)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, (dividerYPx - with(density) { 42.dp.toPx() }).roundToInt()) }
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
internal fun RadialBettingWheel(
    wheelSize: androidx.compose.ui.unit.Dp = 168.dp,
    spec: RealWorldChipActionSpec,
    wedges: List<RadialPresetWedge>,
    raiseMode: Boolean,
    selectedRaise: Long,
    canRaise: Boolean,
    sliderFraction: Float,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    feedback: PokerFeedbackEngine?,
    onSliderFractionChange: (Float) -> Unit,
    onStepDown: () -> Unit,
    onStepUp: () -> Unit,
    onSelectWedge: (RadialPresetWedge) -> Unit,
    onCenterDragMove: (dx: Float, dy: Float, isMoving: Boolean) -> Unit,
    onCenterDragEnd: (dx: Float, dy: Float, upwardVelocityPxPerSec: Float, wasQuickTap: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val centerScale = remember { Animatable(1f) }
    var lastHapticBucket by remember { mutableStateOf(-1) }
    val quickTapSlopPx = with(density) { 14.dp.toPx() }

    Box(
        modifier = Modifier
            .size(wheelSize)
            .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .pointerInput(enabled, canRaise, wedges, raiseMode, selectedRaise, spec.title, spec.amountLabel) {
                if (!enabled) return@pointerInput
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerR = size.width / 2f
                val innerR = outerR * 0.48f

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
                                    onCenterDragMove(curDx, curDy, true)
                                }
                            }
                        } finally {
                            scope.launch {
                                centerScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                            }
                            val durationMs = (lastUptimeMs - downTimeMs).coerceAtLeast(0L)
                            val wasQuickTap = isQuickTap(durationMs, maxTravelPx, quickTapSlopPx)
                            val upwardVel = -velocityTracker.calculateVelocity().y
                            onCenterDragEnd(curDx, curDy, upwardVel, wasQuickTap)
                        }
                    } else if (canRaise && computeArcFractionFromAngle(angle0) != null) {
                        // Top curved arc slider drag
                        val initFrac = computeArcFractionFromAngle(angle0)
                        if (initFrac != null) {
                            onSliderFractionChange(initFrac)
                            lastHapticBucket = (initFrac * 12).roundToInt()
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) break
                            change.consume()
                            val dx = change.position.x - cx
                            val dy = change.position.y - cy
                            val a = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()) + 360f) % 360f
                            val frac = computeArcFractionFromAngle(a)
                            if (frac != null) {
                                onSliderFractionChange(frac)
                                val bucket = (frac * 12).roundToInt()
                                if (bucket != lastHapticBucket) {
                                    lastHapticBucket = bucket
                                    feedback?.play(PokerCue.DRAG_THRESHOLD, false, hapticsEnabled)
                                }
                            }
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
                            val wedgeIdx = computeRadialWedgeIndex(a, wedges.size)
                            when {
                                wedgeIdx in wedges.indices -> onSelectWedge(wedges[wedgeIdx])
                                a in 148f..205f -> onStepDown()
                                a <= 32f || a >= 335f -> onStepUp()
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val labelRadiusDp = wheelSize * 0.355f
        val sideOffsetDp = wheelSize * 0.36f
        val centerChipDp = wheelSize * 0.45f

        // Midnight Emerald, Obsidian Slate & Champagne Gold casino wheel (matches table & room theme)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension / 2f
            val innerR = outerR * 0.48f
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

            // 2. Left (−) and Right (+) dark emerald-slate pockets
            val sideArcTopLeft = Offset(cx - ringMidR, cy - ringMidR)
            val sideArcSize = Size(ringMidR * 2f, ringMidR * 2f)
            drawArc(
                color = Color(0xFF133327),
                startAngle = 152f,
                sweepAngle = 46f,
                useCenter = false,
                topLeft = sideArcTopLeft,
                size = sideArcSize,
                style = Stroke(width = ringThick * 0.78f),
            )
            drawArc(
                color = Color(0xFF133327),
                startAngle = -18f,
                sweepAngle = 46f,
                useCenter = false,
                topLeft = sideArcTopLeft,
                size = sideArcSize,
                style = Stroke(width = ringThick * 0.78f),
            )

            // 3. Bottom curved preset wedges (dark emerald glass -> solid champagne gold when selected)
            if (wedges.isNotEmpty()) {
                val perWedge = RADIAL_WEDGE_SWEEP_DEG / wedges.size
                val endDeg = RADIAL_WEDGE_START_DEG + RADIAL_WEDGE_SWEEP_DEG
                wedges.forEachIndexed { idx, wedge ->
                    val startA = endDeg - (idx + 1) * perWedge
                    val isSelected = if (wedge.isCall) {
                        !raiseMode
                    } else {
                        raiseMode && selectedRaise == wedge.amount
                    }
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
            drawArc(
                color = Color(0xFF050E0A),
                startAngle = RADIAL_ARC_START_DEG,
                sweepAngle = RADIAL_ARC_SWEEP_DEG,
                useCenter = false,
                topLeft = trackTopLeft,
                size = trackSize,
                style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round),
            )
            if (canRaise && sliderFraction > 0.01f) {
                drawArc(
                    color = PokerColors.Gold,
                    startAngle = RADIAL_ARC_START_DEG,
                    sweepAngle = RADIAL_ARC_SWEEP_DEG * sliderFraction,
                    useCenter = false,
                    topLeft = trackTopLeft,
                    size = trackSize,
                    style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            if (canRaise) {
                val knobAngleRad = Math.toRadians((RADIAL_ARC_START_DEG + RADIAL_ARC_SWEEP_DEG * sliderFraction).toDouble())
                val kx = cx + (cos(knobAngleRad) * trackR).toFloat()
                val ky = cy + (sin(knobAngleRad) * trackR).toFloat()
                drawCircle(
                    color = Color(0x88000000),
                    radius = 10.5.dp.toPx(),
                    center = Offset(kx, ky + 1.5.dp.toPx()),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF4CC), PokerColors.Gold, Color(0xFF9C7224)),
                        center = Offset(kx - 2.dp.toPx(), ky - 2.dp.toPx()),
                        radius = 11.dp.toPx(),
                    ),
                    radius = 9.5.dp.toPx(),
                    center = Offset(kx, ky),
                )
                drawCircle(
                    color = Color(0xFF0A1A13),
                    radius = 9.5.dp.toPx(),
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

        // Side − and + labels in champagne gold
        Text(
            text = "−",
            color = PokerColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.offset(x = -sideOffsetDp, y = 2.dp),
        )
        Text(
            text = "+",
            color = PokerColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.offset(x = sideOffsetDp, y = 2.dp),
        )

        // Bottom preset wedge labels positioned along the arc
        if (wedges.isNotEmpty()) {
            val perWedge = RADIAL_WEDGE_SWEEP_DEG / wedges.size
            val endDeg = RADIAL_WEDGE_START_DEG + RADIAL_WEDGE_SWEEP_DEG
            wedges.forEachIndexed { idx, wedge ->
                val midAngleDeg = endDeg - (idx + 0.5f) * perWedge
                val rad = Math.toRadians(midAngleDeg.toDouble())
                val lx = (cos(rad) * labelRadiusDp.value).dp
                val ly = (sin(rad) * labelRadiusDp.value).dp
                val isSelected = if (wedge.isCall) {
                    !raiseMode
                } else {
                    raiseMode && selectedRaise == wedge.amount
                }
                Text(
                    text = wedge.label,
                    color = if (isSelected) Color(0xFF08140F) else Color(0xFFE6EFEA),
                    fontSize = 12.sp,
                    lineHeight = 12.sp,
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
                .size(centerChipDp * centerScale.value)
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
                    text = spec.title,
                    color = centerTitleColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 13.sp,
                    maxLines = 1,
                )
                Text(
                    text = spec.amountLabel,
                    color = Color.White,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
