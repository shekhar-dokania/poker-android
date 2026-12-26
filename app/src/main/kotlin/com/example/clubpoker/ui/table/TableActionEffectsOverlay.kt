package com.example.clubpoker.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.example.clubpoker.ui.theme.PokerColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal val POKER_OVERSIZED_ALL_IN_CHIP_COLOR = Color(0xFF7B2CBF) // Royal imperial purple (oversized all-in)

internal fun isOversizedAllIn(
    amount: Long,
    potTotal: Long,
    bigBlind: Long,
    isAllIn: Boolean,
): Boolean {
    if (!isAllIn || potTotal <= 0L) return false
    val bb = bigBlind.coerceAtLeast(1L)
    val potBaseline = maxOf(potTotal, bb * 2L)
    return amount >= potBaseline * 2L
}

internal data class TableChipThresholds(
    val crimsonMin: Long,
    val goldMin: Long,
    val purpleMin: Long,
)

internal fun computeTableChipThresholds(
    bigBlind: Long,
    minBuyin: Long = 0L,
    maxBuyin: Long = 0L,
    smallBlind: Long = 0L,
): TableChipThresholds {
    val denoms = computeTableChipDenominations(
        smallBlind = smallBlind,
        bigBlind = bigBlind,
        maxBuyin = maxBuyin,
    )
    return TableChipThresholds(
        crimsonMin = denoms.crimson,
        goldMin = denoms.gold,
        purpleMin = denoms.purple,
    )
}

internal fun pokerBetChipColor(
    amount: Long,
    bigBlind: Long,
    minBuyin: Long = 0L,
    maxBuyin: Long = 0L,
    isOversizedAllIn: Boolean = false,
    smallBlind: Long = 0L,
): Color {
    val thresholds = computeTableChipThresholds(bigBlind, minBuyin, maxBuyin, smallBlind = smallBlind)
    return when {
        isOversizedAllIn || amount >= thresholds.purpleMin -> POKER_OVERSIZED_ALL_IN_CHIP_COLOR // Royal imperial purple
        amount >= thresholds.goldMin -> Color(0xFFD99B26)                                        // Gold high-value chip
        amount >= thresholds.crimsonMin -> Color(0xFFC62828)                                     // Crimson mid-value chip
        else -> Color(0xFF1E6BB8)                                                                // Royal blue standard chip
    }
}

internal fun resolveChipFlightAmount(
    seatStreetBet: Long,
    actionAmount: Long,
    currentBet: Long,
    bigBlind: Long,
    isAllIn: Boolean,
): Long {
    val bb = bigBlind.coerceAtLeast(1L)
    val direct = maxOf(seatStreetBet, actionAmount)
    return when {
        direct > 0L -> direct
        currentBet > 0L -> currentBet
        isAllIn -> bb * 10L
        else -> bb
    }
}

internal fun resolvePotSweepChipColor(
    winnerAwardAmount: Long,
    potTotal: Long,
    bigBlind: Long,
    minBuyin: Long = 0L,
    maxBuyin: Long = 0L,
    smallBlind: Long = 0L,
): Color {
    val bb = bigBlind.coerceAtLeast(1L)
    val amt = if (winnerAwardAmount > 0L) winnerAwardAmount else potTotal.coerceAtLeast(bb)
    return pokerBetChipColor(amt, bb, minBuyin = minBuyin, maxBuyin = maxBuyin, smallBlind = smallBlind)
}

internal data class TableChipDenominations(
    val blue: Long,
    val crimson: Long,
    val gold: Long,
    val purple: Long,
)

/**
 * Real-casino 4-tier chip denomination ladder derived from the table's `chip_unit`
 * (`10/20` -> `10/50/200/1000`, `5/10` -> `5/25/100/500`, `25/50` -> `25/100/500/2500`, `1/2` -> `1/5/20/100`).
 */
internal fun computeTableChipDenominations(
    smallBlind: Long,
    bigBlind: Long,
    maxBuyin: Long = 0L,
): TableChipDenominations {
    val u = computeTableChipUnit(smallBlind, bigBlind)
    val blue: Long
    val crimson: Long
    val gold: Long
    var purple: Long
    if (u == 25L) {
        blue = 25L
        crimson = 100L
        gold = 500L
        purple = 2500L
    } else {
        blue = u
        crimson = u * 5L
        gold = u * 20L
        purple = u * 100L
    }
    if (maxBuyin >= purple * 12L) {
        purple = u * 500L
    }
    return TableChipDenominations(
        blue = blue,
        crimson = crimson,
        gold = gold,
        purple = purple,
    )
}

internal fun formatChipDenomLabel(value: Long): String = when {
    value >= 1_000_000L && value % 1_000_000L == 0L -> "${value / 1_000_000L}M"
    value >= 1_000_000L && value % 500_000L == 0L -> "${value / 1_000_000L}.5M"
    value >= 1_000L && value % 1_000L == 0L -> "${value / 1_000L}K"
    value >= 1_000L && value % 500L == 0L -> "${value / 1_000L}.5K"
    else -> value.toString()
}

internal data class HeroChipStackColumn(
    val chipColor: Color,
    val discCount: Int,
    val denomValue: Long = 0L,
)

/**
 * Exact countable casino "working-change" chip breakdown for Hero's personal felt stack.
 * Reserves 1 chip of each higher denomination so players carry playable working stacks
 * and `sum(discCount * denomValue) == stack` (within `< blue`).
 */
internal fun computeHeroChipStackColumns(
    stack: Long,
    bigBlind: Long,
    minBuyin: Long = 0L,
    maxBuyin: Long = 0L,
    smallBlind: Long = 0L,
): List<HeroChipStackColumn> {
    if (stack <= 0L) return emptyList()
    val denoms = computeTableChipDenominations(smallBlind, bigBlind, maxBuyin)
    val tiers = listOf(
        POKER_OVERSIZED_ALL_IN_CHIP_COLOR to denoms.purple,
        Color(0xFFD99B26) to denoms.gold,
        Color(0xFFC62828) to denoms.crimson,
        Color(0xFF1E6BB8) to denoms.blue,
    )
    var remaining = stack
    val out = ArrayList<HeroChipStackColumn>(4)
    tiers.forEachIndexed { idx, (color, unit) ->
        if (unit <= 0L) return@forEachIndexed
        val isBaseTier = idx == tiers.lastIndex
        val count = if (isBaseTier) {
            remaining / unit
        } else if (remaining >= unit * 2L) {
            (remaining - unit) / unit
        } else {
            0L
        }
        if (count > 0L) {
            out.add(
                HeroChipStackColumn(
                    chipColor = color,
                    discCount = count.toInt().coerceAtLeast(1),
                    denomValue = unit,
                ),
            )
            remaining -= count * unit
        }
    }
    if (out.isEmpty()) {
        out.add(
            HeroChipStackColumn(
                chipColor = Color(0xFF1E6BB8),
                discCount = 1,
                denomValue = denoms.blue,
            ),
        )
    }
    return out
}

internal fun computeHeroDisplayStack(
    heroStack: Long,
    isHeroTurn: Boolean,
    isSizingOrDragging: Boolean,
    previewCommitAmount: Long,
): Long {
    val safeStack = heroStack.coerceAtLeast(0L)
    if (!isHeroTurn || !isSizingOrDragging) return safeStack
    return (safeStack - previewCommitAmount.coerceAtLeast(0L)).coerceAtLeast(0L)
}

internal data class HeroStackBetPreviewSplit(
    val remainingColumns: List<HeroChipStackColumn>,
    val betOutColumns: List<HeroChipStackColumn>,
)

/**
 * Splits Hero's existing felt chip columns into exact `remainingColumns` + side `betOutColumns`
 * for the selected bet size (breaking 1 chip for change only if direct greedy pull leaves a remainder).
 */
internal fun computeHeroStackSplitForBet(
    baseColumns: List<HeroChipStackColumn>,
    heroStack: Long,
    isHeroTurn: Boolean,
    isSizingOrDragging: Boolean,
    previewCommitAmount: Long,
    smallBlind: Long = 0L,
    bigBlind: Long = 1L,
    maxBuyin: Long = 0L,
): HeroStackBetPreviewSplit {
    if (baseColumns.isEmpty() || heroStack <= 0L || !isHeroTurn || !isSizingOrDragging || previewCommitAmount <= 0L) {
        return HeroStackBetPreviewSplit(remainingColumns = baseColumns, betOutColumns = emptyList())
    }
    val denoms = computeTableChipDenominations(smallBlind, bigBlind, maxBuyin)
    val colors = arrayOf(
        POKER_OVERSIZED_ALL_IN_CHIP_COLOR,
        Color(0xFFD99B26),
        Color(0xFFC62828),
        Color(0xFF1E6BB8),
    )
    val units = longArrayOf(denoms.purple, denoms.gold, denoms.crimson, denoms.blue)
    val remCounts = IntArray(4)
    val betCounts = IntArray(4)
    for (col in baseColumns) {
        val tierIdx = units.indexOfFirst { it == col.denomValue }
            .takeIf { it >= 0 }
            ?: colors.indexOfFirst { it == col.chipColor }
        if (tierIdx in 0..3) {
            remCounts[tierIdx] += col.discCount.coerceAtLeast(0)
        }
    }

    val clampedCommit = previewCommitAmount.coerceIn(0L, heroStack)
    if (clampedCommit >= heroStack) {
        for (i in 0..3) {
            betCounts[i] = remCounts[i]
            remCounts[i] = 0
        }
    } else {
        var need = clampedCommit
        // 1. Direct pull from Hero's existing chips (highest denomination first)
        for (i in 0..3) {
            val u = units[i]
            if (u <= 0L || need < u || remCounts[i] <= 0) continue
            val take = minOf(remCounts[i].toLong(), need / u).toInt()
            if (take > 0) {
                remCounts[i] -= take
                betCounts[i] += take
                need -= take.toLong() * u
            }
        }
        // 2. Make change from the smallest single chip larger than the remaining need
        if (need > 0L) {
            val breakIdx = (3 downTo 0).firstOrNull { remCounts[it] > 0 && units[it] > need }
            if (breakIdx != null) {
                remCounts[breakIdx] -= 1
                val changeTotal = units[breakIdx] - need
                var betNeed = need
                for (i in (breakIdx + 1)..3) {
                    val u = units[i]
                    if (u <= 0L || betNeed < u) continue
                    val take = (betNeed / u).toInt()
                    betCounts[i] += take
                    betNeed -= take.toLong() * u
                }
                var changeNeed = changeTotal
                for (i in (breakIdx + 1)..3) {
                    val u = units[i]
                    if (u <= 0L || changeNeed < u) continue
                    val put = (changeNeed / u).toInt()
                    remCounts[i] += put
                    changeNeed -= put.toLong() * u
                }
            }
        }
    }

    val usedTiers = BooleanArray(4)
    val remainingCols = ArrayList<HeroChipStackColumn>(4)
    for (col in baseColumns) {
        val tierIdx = units.indexOfFirst { it == col.denomValue }
            .takeIf { it >= 0 }
            ?: colors.indexOfFirst { it == col.chipColor }
        if (tierIdx in 0..3 && !usedTiers[tierIdx]) {
            usedTiers[tierIdx] = true
            remainingCols.add(HeroChipStackColumn(colors[tierIdx], remCounts[tierIdx], units[tierIdx]))
        }
    }
    for (i in 0..3) {
        if (!usedTiers[i] && remCounts[i] > 0) {
            remainingCols.add(HeroChipStackColumn(colors[i], remCounts[i], units[i]))
        }
    }
    val betOutCols = ArrayList<HeroChipStackColumn>(4)
    for (i in 0..3) {
        if (betCounts[i] > 0) {
            betOutCols.add(HeroChipStackColumn(colors[i], betCounts[i], units[i]))
        }
    }
    return HeroStackBetPreviewSplit(
        remainingColumns = remainingCols,
        betOutColumns = betOutCols,
    )
}

data class BetLaunchChipItem(
    val chipColor: Color,
    val denomLabel: String? = null,
)

internal data class ChipTrainTiming(
    val totalDurationMs: Int,
    val singleFlightMs: Int,
    val perChipMs: Float,
) {
    fun chipDelayFraction(index: Int): Float =
        if (totalDurationMs <= 0) 0f else (index * perChipMs) / totalDurationMs.toFloat()

    val flightSpanFraction: Float
        get() = if (totalDurationMs <= 0) 1f else (singleFlightMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0.15f, 1f)
}

internal fun computeChipTrainTiming(
    chipCount: Int,
    baseSingleFlightMs: Int = 270,
    intensity: Float = 0f,
): ChipTrainTiming {
    val n = chipCount.coerceAtLeast(1)
    val singleMs = (baseSingleFlightMs * (1f - 0.12f * intensity.coerceIn(0f, 1f))).roundToInt().coerceIn(220, 320)
    val perChip = when {
        n <= 1 -> 0f
        n <= 5 -> 38f
        n <= 10 -> 28f
        else -> (240f / (n - 1).toFloat()).coerceAtLeast(14f)
    }
    val totalMs = (singleMs + (n - 1) * perChip).roundToInt().coerceIn(240, 560)
    return ChipTrainTiming(
        totalDurationMs = totalMs,
        singleFlightMs = singleMs,
        perChipMs = perChip,
    )
}

internal fun computeBetChipColumns(
    amount: Long,
    smallBlind: Long = 0L,
    bigBlind: Long = 1L,
    maxBuyin: Long = 0L,
): List<HeroChipStackColumn> {
    if (amount <= 0L) return emptyList()
    val denoms = computeTableChipDenominations(smallBlind, bigBlind, maxBuyin)
    val tiers = listOf(
        POKER_OVERSIZED_ALL_IN_CHIP_COLOR to denoms.purple,
        Color(0xFFD99B26) to denoms.gold,
        Color(0xFFC62828) to denoms.crimson,
        Color(0xFF1E6BB8) to denoms.blue,
    )
    var remaining = amount
    val out = ArrayList<HeroChipStackColumn>(4)
    for ((color, unit) in tiers) {
        if (unit <= 0L || remaining < unit) continue
        val count = remaining / unit
        if (count > 0L) {
            out.add(
                HeroChipStackColumn(
                    chipColor = color,
                    discCount = count.toInt().coerceAtLeast(1),
                    denomValue = unit,
                ),
            )
            remaining -= count * unit
        }
    }
    if (out.isEmpty()) {
        out.add(
            HeroChipStackColumn(
                chipColor = Color(0xFF1E6BB8),
                discCount = 1,
                denomValue = denoms.blue,
            ),
        )
    }
    return out
}

internal fun buildBetLaunchChipTrain(
    betOutColumns: List<HeroChipStackColumn>,
    fallbackColor: Color,
    fallbackDenomLabel: String? = null,
    maxChipsPerColumn: Int = 10,
    maxTotalChips: Int? = null,
): List<BetLaunchChipItem> {
    val out = ArrayList<BetLaunchChipItem>()
    for (col in betOutColumns) {
        val label = if (col.denomValue > 0L) formatChipDenomLabel(col.denomValue) else null
        val discs = col.discCount.coerceIn(1, maxChipsPerColumn)
        repeat(discs) {
            if (maxTotalChips == null || out.size < maxTotalChips) {
                out.add(BetLaunchChipItem(chipColor = col.chipColor, denomLabel = label))
            }
        }
    }
    return if (out.isEmpty()) {
        listOf(BetLaunchChipItem(chipColor = fallbackColor, denomLabel = fallbackDenomLabel))
    } else {
        out
    }
}

internal data class ChipShuffleHand(
    val left: List<BetLaunchChipItem>,
    val right: List<BetLaunchChipItem>,
) {
    val totalCount: Int get() = left.size + right.size
    val isSingleChipRoll: Boolean get() = totalCount == 1
}

internal data class ChipShuffleDiscPose(
    val chip: BetLaunchChipItem,
    val offsetX: Float,
    val offsetY: Float,
    val liftAmount: Float,
    val inlayAngleRad: Float,
    val scaleY: Float,
    val showDenomLabel: Boolean,
)

internal fun buildChipShuffleHand(
    columns: List<HeroChipStackColumn>,
    maxPerHalf: Int = 5,
): ChipShuffleHand {
    val valid = columns.filter { it.discCount > 0 }
    if (valid.isEmpty()) return ChipShuffleHand(emptyList(), emptyList())

    fun toItem(col: HeroChipStackColumn): BetLaunchChipItem =
        BetLaunchChipItem(
            chipColor = col.chipColor,
            denomLabel = if (col.denomValue > 0L) formatChipDenomLabel(col.denomValue) else null,
        )

    if (valid.size == 1) {
        val item = toItem(valid[0])
        val total = minOf(maxPerHalf * 2, valid[0].discCount)
        if (total == 1) {
            return ChipShuffleHand(left = listOf(item), right = emptyList())
        }
        val leftCount = (total + 1) / 2
        val rightCount = total / 2
        return ChipShuffleHand(
            left = List(leftCount) { item },
            right = List(rightCount) { item },
        )
    }

    val sorted = valid.sortedByDescending { it.discCount }
    val leftItem = toItem(sorted[0])
    val rightItem = toItem(sorted[1])
    val leftList = MutableList(minOf(maxPerHalf, sorted[0].discCount)) { leftItem }
    val rightList = MutableList(minOf(maxPerHalf, sorted[1].discCount)) { rightItem }

    if (rightList.size < leftList.size && sorted.size >= 3) {
        for (idx in 2 until sorted.size) {
            val extraItem = toItem(sorted[idx])
            var avail = sorted[idx].discCount
            while (rightList.size < leftList.size && rightList.size < maxPerHalf && avail > 0) {
                rightList.add(extraItem)
                avail--
            }
        }
    }
    while (leftList.size - rightList.size > 1 && rightList.size < maxPerHalf) {
        rightList.add(leftList.removeAt(leftList.lastIndex))
    }
    return ChipShuffleHand(
        left = leftList.take(maxPerHalf),
        right = rightList.take(maxPerHalf),
    )
}

internal fun computeChipShuffleDiscPoses(
    hand: ChipShuffleHand,
    cycleProgress: Float,
    chipRadius: Float,
    stepY: Float,
): List<ChipShuffleDiscPose> {
    val p = cycleProgress.coerceIn(0f, 1f)
    if (hand.totalCount == 0) return emptyList()

    if (hand.isSingleChipRoll) {
        val chip = hand.left.firstOrNull() ?: hand.right.first()
        val arc = sin(PI * p.toDouble()).toFloat()
        val offsetX = sin(2.0 * PI * p.toDouble()).toFloat() * chipRadius * 0.45f
        val lift = arc * chipRadius * 1.15f
        val scaleY = 0.54f + 0.22f * arc
        val inlay = (p * 2.0 * PI).toFloat()
        return listOf(
            ChipShuffleDiscPose(
                chip = chip,
                offsetX = offsetX,
                offsetY = -lift,
                liftAmount = lift,
                inlayAngleRad = inlay,
                scaleY = scaleY,
                showDenomLabel = true,
            ),
        )
    }

    data class ShuffleEntry(
        val chip: BetLaunchChipItem,
        val side: Float,
        val slot: Int,
        val rawOrder: Int,
        val order: Int = 0,
    )

    val rawEntries = ArrayList<ShuffleEntry>(hand.totalCount)
    hand.left.forEachIndexed { idx, chip ->
        rawEntries.add(ShuffleEntry(chip = chip, side = -1f, slot = idx, rawOrder = idx * 2))
    }
    hand.right.forEachIndexed { idx, chip ->
        rawEntries.add(ShuffleEntry(chip = chip, side = 1f, slot = idx, rawOrder = idx * 2 + 1))
    }
    val ordered = rawEntries.sortedBy { it.rawOrder }.mapIndexed { idx, e -> e.copy(order = idx) }
    val total = ordered.size

    fun smooth(x: Float): Float = x * x * (3f - 2f * x)

    val drawOrdered = if (p < 0.42f) {
        ordered.sortedWith(compareBy<ShuffleEntry> { it.slot }.thenBy { it.side })
    } else {
        ordered.sortedBy { it.order }
    }

    return drawOrdered.map { entry ->
        val side = entry.side
        val slot = entry.slot
        val order = entry.order
        when {
            p < 0.22f -> {
                val u = smooth((p / 0.22f).coerceIn(0f, 1f))
                val ox = side * chipRadius * 1.06f * u
                val lift = chipRadius * 0.14f * u
                val oy = -slot * stepY - lift
                val showLabel = (side < 0f && slot == hand.left.lastIndex) || (side > 0f && slot == hand.right.lastIndex)
                ChipShuffleDiscPose(
                    chip = entry.chip,
                    offsetX = ox,
                    offsetY = oy,
                    liftAmount = lift,
                    inlayAngleRad = side * 0.16f * u,
                    scaleY = 0.54f,
                    showDenomLabel = showLabel,
                )
            }
            p < 0.42f -> {
                val u = 1f - (1f - ((p - 0.22f) / 0.20f).coerceIn(0f, 1f)).pow(2f)
                val ox = side * chipRadius * (1.06f - 0.28f * u)
                val lift = chipRadius * 0.14f + (chipRadius * 0.56f + slot * stepY * 0.35f) * u
                val oy = -slot * stepY - lift
                val showLabel = (side < 0f && slot == hand.left.lastIndex) || (side > 0f && slot == hand.right.lastIndex)
                ChipShuffleDiscPose(
                    chip = entry.chip,
                    offsetX = ox,
                    offsetY = oy,
                    liftAmount = lift,
                    inlayAngleRad = side * (0.16f + 0.12f * u),
                    scaleY = 0.54f + 0.05f * u,
                    showDenomLabel = showLabel,
                )
            }
            p < 0.80f -> {
                val startX = side * chipRadius * 0.78f
                val startLift = chipRadius * 0.70f + slot * stepY * 0.35f
                val startY = -slot * stepY - startLift
                val landY = -order * stepY
                val chipStart = 0.42f + (order.toFloat() / maxOf(1, total - 1).toFloat()) * 0.22f
                val d = ((p - chipStart) / 0.16f).coerceIn(0f, 1f)
                val e = 1f - (1f - d).pow(2.4f)
                val lipArc = sin(PI * d.toDouble()).toFloat() * chipRadius * 0.14f
                val ox = startX * (1f - e)
                val oy = startY + (landY - startY) * e - lipArc
                val lift = (startLift * (1f - e) + lipArc).coerceAtLeast(0f)
                val targetInlay = if (order % 2 == 0) 0f else 0.52f
                ChipShuffleDiscPose(
                    chip = entry.chip,
                    offsetX = ox,
                    offsetY = oy,
                    liftAmount = lift,
                    inlayAngleRad = side * 0.28f * (1f - e) + targetInlay * e,
                    scaleY = 0.59f - 0.05f * e,
                    showDenomLabel = (order == total - 1),
                )
            }
            else -> {
                val u = ((p - 0.80f) / 0.20f).coerceIn(0f, 1f)
                val bounce = sin(PI * (u / 0.55f).coerceIn(0f, 1f).toDouble()).toFloat()
                ChipShuffleDiscPose(
                    chip = entry.chip,
                    offsetX = 0f,
                    offsetY = -order * stepY * (1f - 0.07f * bounce),
                    liftAmount = 0f,
                    inlayAngleRad = if (order % 2 == 0) 0f else 0.52f,
                    scaleY = 0.54f - 0.03f * bounce,
                    showDenomLabel = (order == total - 1),
                )
            }
        }
    }
}

internal const val WHEEL_HOLD_SHUFFLE_MS = 260L

internal fun shouldTriggerWheelHoldShuffle(
    holdDurationMs: Long,
    maxTravelPx: Float,
    slopPx: Float,
    isMoving: Boolean,
    canShuffle: Boolean,
): Boolean = canShuffle &&
    !isMoving &&
    holdDurationMs >= WHEEL_HOLD_SHUFFLE_MS &&
    slopPx > 0f &&
    maxTravelPx >= 0f &&
    maxTravelPx <= slopPx

internal fun computeMinTier1HeightDp(
    showSittingOutCta: Boolean,
    showMuckPending: Boolean,
    showRitPrompt: Boolean,
    showRabbitHunt: Boolean,
    hasTier1: Boolean,
): Float = when {
    showMuckPending && showRabbitHunt -> 108f
    showMuckPending || showRitPrompt -> 74f
    showSittingOutCta -> 52f
    hasTier1 -> 44f
    else -> 0f
}

internal fun computeChipShufflePopFactor(
    cycleIndex: Int,
    cycleProgress: Float,
    isHolding: Boolean,
    inPlace: Boolean = false,
): Float {
    if (inPlace) return 0f
    val p = cycleProgress.coerceIn(0f, 1f)
    if (cycleIndex <= 0 && p < 0.16f) {
        val t = (p / 0.16f).coerceIn(0f, 1f)
        return 1f - (1f - t) * (1f - t)
    }
    if (!isHolding && p > 0.82f) {
        val t = ((p - 0.82f) / 0.18f).coerceIn(0f, 1f)
        return 1f - t * t
    }
    return 1f
}

internal data class HeroChipStackPlacement(
    val centerX: Float,
    val centerY: Float,
    val scale: Float,
    val isCompact: Boolean,
)

private fun darkenChipClay(color: Color): Color = Color(
    red = color.red * 0.58f,
    green = color.green * 0.58f,
    blue = color.blue * 0.58f,
    alpha = color.alpha,
)

internal fun DrawScope.draw3DCasinoChip(
    center: Offset,
    radius: Float,
    chipColor: Color,
    edgeThickness: Float,
    alpha: Float = 1f,
    inlayAngleRad: Float = 0f,
    scaleY: Float = 0.54f,
    denomLabel: String? = null,
) {
    if (alpha <= 0.005f) return
    val r = radius
    val ry = r * scaleY
    val sideColor = darkenChipClay(chipColor).copy(alpha = alpha)

    // 1. Cylindrical 3D clay side wall (bottom curved ellipse + vertical side band)
    drawOval(
        color = sideColor,
        topLeft = Offset(center.x - r, center.y - ry + edgeThickness),
        size = Size(r * 2f, ry * 2f),
    )
    drawRect(
        color = sideColor,
        topLeft = Offset(center.x - r, center.y),
        size = Size(r * 2f, edgeThickness),
    )

    // 2. Three vertical warm-ivory clay edge stripes wrapping down the front cylinder wall
    val stripeColor = Color(0xFFFAF0D4).copy(alpha = alpha * 0.86f)
    val stripeW = maxOf(1.4.dp.toPx(), r * 0.16f)
    val stripeOffsets = floatArrayOf(-0.62f, 0f, 0.62f)
    for (fx in stripeOffsets) {
        val sx = center.x + r * fx
        val curveOffset = ry * kotlin.math.sqrt((1f - fx * fx).coerceAtLeast(0f))
        drawLine(
            color = stripeColor,
            start = Offset(sx, center.y + curveOffset * 0.88f),
            end = Offset(sx, center.y + edgeThickness + curveOffset * 0.88f),
            strokeWidth = stripeW,
            cap = StrokeCap.Butt,
        )
    }

    // 3. Canonical top face disc
    drawCasinoChipDisc(
        center = center,
        radius = r,
        chipColor = chipColor,
        alpha = alpha,
        inlayAngleRad = inlayAngleRad,
        scaleY = scaleY,
        innerRadiusRatio = 0.54f,
    )

    // 4. Subtle top-left directional highlight crescent for tactile clay depth
    drawArc(
        color = Color.White.copy(alpha = alpha * 0.14f),
        startAngle = 195f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.86f, center.y - ry * 0.86f),
        size = Size(r * 1.72f, ry * 1.72f),
        style = Stroke(width = maxOf(0.8.dp.toPx(), r * 0.08f), cap = StrokeCap.Round),
    )

    // 5. Crisp denomination value centered inside the top chip's dark medallion
    if (!denomLabel.isNullOrEmpty() && r >= 10.dp.toPx()) {
        val fontFactor = when {
            denomLabel.length >= 4 -> 0.34f
            denomLabel.length == 3 -> 0.40f
            else -> 0.46f
        }
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.argb((alpha * 245f).toInt().coerceIn(0, 255), 0xFA, 0xF0, 0xD4)
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textSize = r * fontFactor
        }
        val fm = paint.fontMetrics
        val textY = center.y - (fm.ascent + fm.descent) * 0.5f
        drawContext.canvas.nativeCanvas.drawText(denomLabel, center.x, textY, paint)
    }
}

internal fun computeHeroChipStackAnchor(
    totalWidth: Float,
    tier2TopY: Float,
    tier2BottomY: Float,
    wheelCenterX: Float,
    wheelCenterY: Float,
    wheelSize: Float,
    isWheelOrPreActionVisible: Boolean,
    cardsLeftX: Float,
    cardsRightX: Float,
): HeroChipStackPlacement {
    val playH = (tier2BottomY - tier2TopY).coerceAtLeast(64f)
    val chipZoneH = computeHeroChipStackZoneHeightDp(playH, reserveChipStackSpace = true)
    val centerX = if (!isWheelOrPreActionVisible) {
        totalWidth / 2f
    } else {
        val wheelOnRight = wheelCenterX >= totalWidth / 2f
        val seatLeft: Float
        val seatRight: Float
        if (wheelOnRight) {
            seatLeft = 8f
            seatRight = (wheelCenterX - wheelSize / 2f - 8f).coerceAtLeast(seatLeft + 76f)
        } else {
            seatLeft = (wheelCenterX + wheelSize / 2f + 8f).coerceAtMost((totalWidth - 84f).coerceAtLeast(8f))
            seatRight = (totalWidth - 8f).coerceAtLeast(seatLeft)
        }
        (seatLeft + seatRight) / 2f
    }
    val isCompact = chipZoneH < 72f
    val scale = if (!isCompact) {
        (chipZoneH / 92f).coerceIn(0.84f, 1.0f)
    } else {
        (chipZoneH / 68f).coerceIn(0.68f, 0.85f)
    }
    val halfBox = (if (isCompact) 33f else 42f) * scale
    val centerY = maxOf(tier2TopY + chipZoneH / 2f + 2f, tier2TopY + halfBox + 3f)
    return HeroChipStackPlacement(
        centerX = centerX,
        centerY = centerY,
        scale = scale,
        isCompact = isCompact,
    )
}

sealed interface FeltEffectKind {
    data class CheckKnock(val seatIdx: Int) : FeltEffectKind
    data class ChipFlight(
        val seatIdx: Int,
        val isAllIn: Boolean = false,
        val chipColor: Color = Color(0xFF1E6BB8),
        val kinematics: ChipGestureKinematics = ChipGestureKinematics.defaultSubtle(isAllIn),
        val chipTrain: List<BetLaunchChipItem> = listOf(BetLaunchChipItem(chipColor)),
    ) : FeltEffectKind
    data class CardMuck(
        val seatIdx: Int,
        val kinematics: FoldGestureKinematics = FoldGestureKinematics.defaultSubtle(),
    ) : FeltEffectKind
    data class PotSweep(
        val toSeatIdx: Int,
        val chipColor: Color = Color(0xFFD99B26),
    ) : FeltEffectKind
}

data class FeltEffect(
    val id: Long,
    val kind: FeltEffectKind,
)

private fun quadBezier(p0: Float, p1: Float, p2: Float, t: Float): Float {
    val inv = 1f - t
    return inv * inv * p0 + 2f * inv * t * p1 + t * t * p2
}

internal fun DrawScope.drawCasinoChipDisc(
    center: Offset,
    radius: Float,
    chipColor: Color,
    alpha: Float = 1f,
    inlayAngleRad: Float = 0f,
    scaleY: Float = 1f,
    innerRadiusRatio: Float = 0.56f,
    medallionColors: List<Color>? = null,
    isHighlighted: Boolean = false,
) {
    if (alpha <= 0.005f) return
    val r = radius
    val ry = r * scaleY
    drawOval(
        color = chipColor.copy(alpha = alpha),
        topLeft = Offset(center.x - r, center.y - ry),
        size = Size(r * 2f, ry * 2f),
    )
    val tickInner = r * (innerRadiusRatio + 0.04f)
    val tickOuter = r * 0.94f
    val tickStroke = maxOf(1.15.dp.toPx(), r * 0.17f)
    val tickColor = Color(0xFFFAF0D4).copy(alpha = alpha * (if (isHighlighted) 0.95f else 0.90f))
    for (k in 0 until 6) {
        val a = inlayAngleRad + (k * (PI / 3.0)).toFloat()
        val ca = cos(a)
        val sa = sin(a)
        drawLine(
            color = tickColor,
            start = Offset(center.x + ca * tickInner, center.y + sa * tickInner * scaleY),
            end = Offset(center.x + ca * tickOuter, center.y + sa * tickOuter * scaleY),
            strokeWidth = tickStroke,
            cap = StrokeCap.Butt,
        )
    }
    val innerR = r * innerRadiusRatio
    val innerRy = ry * innerRadiusRatio
    if (medallionColors != null && medallionColors.size >= 2) {
        drawOval(
            brush = Brush.radialGradient(
                colors = medallionColors.map { it.copy(alpha = it.alpha * alpha) },
                center = Offset(center.x, center.y - innerRy * 0.14f),
                radius = maxOf(innerR, innerRy) * 1.1f,
            ),
            topLeft = Offset(center.x - innerR, center.y - innerRy),
            size = Size(innerR * 2f, innerRy * 2f),
        )
    } else {
        drawOval(
            color = Color.Black.copy(alpha = alpha * 0.40f),
            topLeft = Offset(center.x - innerR, center.y - innerRy),
            size = Size(innerR * 2f, innerRy * 2f),
        )
    }
    drawOval(
        color = if (isHighlighted) Color(0xFFFFE599).copy(alpha = alpha) else PokerColors.Gold.copy(alpha = alpha * 0.80f),
        topLeft = Offset(center.x - innerR, center.y - innerRy),
        size = Size(innerR * 2f, innerRy * 2f),
        style = Stroke(
            width = if (isHighlighted) maxOf(1.8.dp.toPx(), r * 0.048f) else (r * 0.085f).coerceIn(0.75.dp.toPx(), 1.8.dp.toPx()),
        ),
    )
    if (isHighlighted) {
        val glowInset = 2.5.dp.toPx()
        val glowRx = (r - glowInset).coerceAtLeast(0.5f)
        val glowRy = (ry - glowInset * scaleY).coerceAtLeast(0.5f)
        drawOval(
            color = PokerColors.Gold.copy(alpha = alpha * 0.42f),
            topLeft = Offset(center.x - glowRx, center.y - glowRy),
            size = Size(glowRx * 2f, glowRy * 2f),
            style = Stroke(width = 5.dp.toPx()),
        )
    }
    val rimWidth = if (isHighlighted) maxOf(2.8.dp.toPx(), r * 0.06f) else (r * 0.105f).coerceIn(0.95.dp.toPx(), 2.6.dp.toPx())
    val outerRx = (r - rimWidth / 2f).coerceAtLeast(0.5f)
    val outerRy = (ry - rimWidth / 2f).coerceAtLeast(0.5f)
    drawOval(
        color = if (isHighlighted) Color(0xFFFFE599).copy(alpha = alpha) else PokerColors.Gold.copy(alpha = alpha * 0.95f),
        topLeft = Offset(center.x - outerRx, center.y - outerRy),
        size = Size(outerRx * 2f, outerRy * 2f),
        style = Stroke(width = rimWidth),
    )
}

private fun DrawScope.drawCasinoChip(
    center: Offset,
    radius: Float,
    chipColor: Color,
    alpha: Float,
    shadowOffsetY: Float,
    inlayAngleRad: Float,
    scaleY: Float = 1f,
    drawShadow: Boolean = true,
) {
    if (alpha <= 0.005f) return
    val r = radius
    val ry = r * scaleY
    if (drawShadow) {
        val loftSoft = (1f - (shadowOffsetY / 42.dp.toPx()).coerceIn(0f, 0.45f))
        drawOval(
            color = Color.Black.copy(alpha = (alpha * 0.30f * loftSoft).coerceIn(0f, 1f)),
            topLeft = Offset(center.x - r * 0.96f, center.y + shadowOffsetY - ry * 0.78f),
            size = Size(r * 1.92f, ry * 1.56f),
        )
    }
    drawCasinoChipDisc(
        center = center,
        radius = r,
        chipColor = chipColor,
        alpha = alpha,
        inlayAngleRad = inlayAngleRad,
        scaleY = scaleY,
    )
}

@Composable
internal fun TableActionEffectsOverlay(
    effects: List<FeltEffect>,
    geom: SeatRingGeometry,
    rotationOffset: Int,
    totalSeats: Int,
    onEffectFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (effects.isEmpty()) return

    fun seatPositionFor(actualSeatIdx: Int): SeatPosition? {
        val visualSlot = ((actualSeatIdx - rotationOffset) % totalSeats + totalSeats) % totalSeats
        return geom.seats.firstOrNull { it.visualSlot == visualSlot }
    }

    Box(modifier = modifier.fillMaxSize()) {
        effects.forEach { effect ->
            key(effect.id) {
                SingleFeltEffect(
                    effect = effect,
                    geom = geom,
                    seatPos = when (val k = effect.kind) {
                        is FeltEffectKind.CheckKnock -> seatPositionFor(k.seatIdx)
                        is FeltEffectKind.ChipFlight -> seatPositionFor(k.seatIdx)
                        is FeltEffectKind.CardMuck -> seatPositionFor(k.seatIdx)
                        is FeltEffectKind.PotSweep -> seatPositionFor(k.toSeatIdx)
                    },
                    onFinished = { onEffectFinished(effect.id) },
                )
            }
        }
    }
}

@Composable
private fun SingleFeltEffect(
    effect: FeltEffect,
    geom: SeatRingGeometry,
    seatPos: SeatPosition?,
    onFinished: () -> Unit,
) {
    val durationMs = when (val k = effect.kind) {
        is FeltEffectKind.CheckKnock -> 440
        is FeltEffectKind.ChipFlight -> computeChipTrainTiming(
            chipCount = k.chipTrain.size.coerceAtLeast(1),
            baseSingleFlightMs = 260,
            intensity = k.kinematics.intensity,
        ).totalDurationMs
        is FeltEffectKind.CardMuck -> k.kinematics.feltDurationMs
        is FeltEffectKind.PotSweep -> 500
    }
    val progress = remember(effect.id) { Animatable(0f) }

    LaunchedEffect(effect.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
        )
        onFinished()
    }

    if (seatPos == null) return

    Canvas(modifier = Modifier.fillMaxSize()) {
        val rawP = progress.value.coerceIn(0f, 1f)
        val p = FastOutSlowInEasing.transform(rawP)
        val seatX = seatPos.centerX.dp.toPx()
        val seatY = seatPos.centerY.dp.toPx()
        val cx = geom.cx.dp.toPx()
        val cy = geom.cy.dp.toPx()

        when (val k = effect.kind) {
            is FeltEffectKind.CheckKnock -> {
                // Two staggered concentric gold knock ripples (double-knock feel)
                val r1 = 18.dp.toPx() + p * 34.dp.toPx()
                val a1 = (1f - p).coerceIn(0f, 1f) * 0.78f
                drawCircle(
                    color = PokerColors.Gold.copy(alpha = a1),
                    radius = r1,
                    center = Offset(seatX, seatY),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                val p2 = ((p - 0.22f) / 0.78f).coerceIn(0f, 1f)
                if (p2 > 0f) {
                    val r2 = 16.dp.toPx() + p2 * 30.dp.toPx()
                    val a2 = (1f - p2) * 0.85f
                    drawCircle(
                        color = Color.White.copy(alpha = a2),
                        radius = r2,
                        center = Offset(seatX, seatY),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            is FeltEffectKind.ChipFlight -> {
                val kin = k.kinematics
                val targetX = cx + (seatX - cx) * 0.42f
                val targetY = cy + (seatY - cy) * 0.46f
                val train = k.chipTrain.ifEmpty { listOf(BetLaunchChipItem(k.chipColor)) }
                val timing = computeChipTrainTiming(
                    chipCount = train.size,
                    baseSingleFlightMs = 260,
                    intensity = kin.intensity,
                )
                val ctrlX = (seatX + targetX) * 0.5f + kin.angleNorm * 10.dp.toPx()
                val ctrlY = (seatY + targetY) * 0.5f - 6.dp.toPx()
                val dir = if (kin.angleNorm >= 0f) 1f else -1f
                val chipR = if (k.isAllIn) 9.2.dp.toPx() else 8.4.dp.toPx()

                for (i in (train.size - 1) downTo 0) {
                    val delay = timing.chipDelayFraction(i)
                    val t = ((rawP - delay) / timing.flightSpanFraction).coerceIn(0f, 1f)
                    if (rawP < delay || t <= 0f || t >= 1f) continue
                    val e = 1f - (1f - t).pow(2.3f)
                    val px = quadBezier(seatX, ctrlX, targetX, e)
                    val py = quadBezier(seatY, ctrlY, targetY, e)
                    val lift = sin(PI * e.toDouble()).toFloat() * 3.5.dp.toPx()
                    val inAlpha = (t / 0.10f).coerceIn(0f, 1f)
                    val outAlpha = 1f - ((t - 0.80f) / 0.20f).coerceIn(0f, 1f)
                    val alpha = minOf(inAlpha, outAlpha)
                    drawCasinoChip(
                        center = Offset(px, py - lift),
                        radius = chipR,
                        chipColor = train[i].chipColor,
                        alpha = alpha,
                        shadowOffsetY = 2.0.dp.toPx() + lift * 0.22f,
                        inlayAngleRad = e * dir * 0.30f,
                    )
                }

                // Subtle All-In arrival pulse ring on landing
                if (k.isAllIn && rawP > 0.60f) {
                    val shockP = ((rawP - 0.60f) / 0.40f).coerceIn(0f, 1f)
                    drawCircle(
                        color = PokerColors.Gold.copy(alpha = (1f - shockP) * 0.72f),
                        radius = 12.dp.toPx() + shockP * 38.dp.toPx(),
                        center = Offset(targetX, targetY),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            }

            is FeltEffectKind.CardMuck -> {
                val kin = k.kinematics
                val muckX = cx
                val muckY = cy + 10.dp.toPx()
                val scaleBase = 1f
                val cornerR = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                when (kin.style) {
                    FoldStyle.BUTTON_TAP -> {
                        val e = 1f - (1f - rawP).pow(3.0f)
                        val curX = seatX + (muckX - seatX) * e
                        val curY = seatY + (muckY - seatY) * e
                        val cardAlpha = (1f - ((rawP - 0.72f) / 0.28f).coerceIn(0f, 1f))
                        val scale = (scaleBase - 0.32f * e).coerceIn(0.68f, 1f)
                        val cw = 18.dp.toPx() * scale
                        val ch = 26.dp.toPx() * scale
                        val spreadMag = (5f - 3f * e).dp.toPx()
                        for (idx in 0..1) {
                            val spread = if (idx == 0) -spreadMag else spreadMag
                            val rot = if (idx == 0) (-8f - 14f * e) else (8f + 10f * e)
                            rotate(degrees = rot, pivot = Offset(curX + spread, curY)) {
                                drawRoundRect(
                                    color = Color(0x55000000).copy(alpha = cardAlpha * 0.22f),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f + 2.dp.toPx()),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = Color(0xFF122645).copy(alpha = cardAlpha),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = PokerColors.Gold.copy(alpha = cardAlpha),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                    style = Stroke(width = 1.2.dp.toPx()),
                                )
                            }
                        }
                    }

                    FoldStyle.GENTLE_SLIDE -> {
                        val e = 1f - (1f - rawP).pow(2.6f)
                        val ctrlX = (seatX + muckX) * 0.5f + kin.angleNorm * 26.dp.toPx()
                        val ctrlY = (seatY + muckY) * 0.5f - 4.dp.toPx()
                        val curX = quadBezier(seatX, ctrlX, muckX, e)
                        val curY = quadBezier(seatY, ctrlY, muckY, e)
                        val cardAlpha = (1f - ((rawP - 0.65f) / 0.35f).coerceIn(0f, 1f))
                        val scale = (scaleBase - 0.34f * e).coerceIn(0.66f, 1f)
                        val cw = 18.dp.toPx() * scale
                        val ch = 26.dp.toPx() * scale
                        for (idx in 0..1) {
                            val spread = if (idx == 0) -5.5.dp.toPx() else 5.5.dp.toPx()
                            val rot = (if (idx == 0) -12f else 12f) + e * (kin.angleNorm * 32f + (if (idx == 0) -14f else 14f))
                            rotate(degrees = rot, pivot = Offset(curX + spread, curY)) {
                                drawRoundRect(
                                    color = Color(0x55000000).copy(alpha = cardAlpha * 0.22f),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f + 2.5.dp.toPx()),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = Color(0xFF122645).copy(alpha = cardAlpha),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = PokerColors.Gold.copy(alpha = cardAlpha),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                    style = Stroke(width = 1.2.dp.toPx()),
                                )
                            }
                        }
                    }

                    FoldStyle.ANGLED_FLICK, FoldStyle.POWER_WHIP -> {
                        val isWhip = kin.style == FoldStyle.POWER_WHIP
                        val lag = if (isWhip) 0.085f else 0.06f
                        val power = if (isWhip) 3.8f else 3.1f
                        val endX = muckX + kin.angleNorm * (if (isWhip) 20f else 8f).dp.toPx() * kin.intensity
                        val endY = muckY
                        val ctrlX = (seatX + endX) * 0.5f + kin.angleNorm * (40f + 30f * kin.intensity).dp.toPx()
                        val ctrlY = (seatY + endY) * 0.5f - (10f + 8f * kin.intensity).dp.toPx()
                        val dir = if (kin.angleNorm >= 0f) 1f else -1f
                        val baseSpin = if (isWhip) (225f + 80f * kin.intensity) else (125f + 65f * kin.intensity)
                        for (idx in 0..1) {
                            val tCard = ((rawP - idx * lag) / (1f - lag)).coerceIn(0f, 1f)
                            val e = 1f - (1f - tCard).pow(power)
                            val bloom = sin(PI * tCard.toDouble()).toFloat() * (9f + 9f * kin.intensity).dp.toPx()
                            val spread = (if (idx == 0) -1f else 1f) * (5.dp.toPx() + bloom)
                            val curX = quadBezier(seatX, ctrlX, endX, e) + spread
                            val curY = quadBezier(seatY, ctrlY, endY, e)
                            val cardAlpha = (1f - ((tCard - 0.62f) / 0.38f).coerceIn(0f, 1f))
                            val scale = (scaleBase - 0.36f * e).coerceIn(0.62f, 1f)
                            val cw = 18.dp.toPx() * scale
                            val ch = 26.dp.toPx() * scale
                            val spinDelta = if (idx == 0) -16f else 22f
                            val rot = (if (idx == 0) -12f else 12f) + e * (dir * baseSpin + spinDelta)
                            val shadowDrop = 1.5.dp.toPx() + (1f - tCard) * 4.dp.toPx()

                            if (isWhip && tCard in 0.08f..0.44f) {
                                val ghostE = 1f - (1f - (tCard - 0.07f).coerceAtLeast(0f)).pow(power)
                                val ghostX = quadBezier(seatX, ctrlX, endX, ghostE) + spread * 0.85f
                                val ghostY = quadBezier(seatY, ctrlY, endY, ghostE)
                                rotate(degrees = rot * 0.85f, pivot = Offset(ghostX, ghostY)) {
                                    drawRoundRect(
                                        color = Color(0xFF122645).copy(alpha = cardAlpha * 0.14f),
                                        topLeft = Offset(ghostX - cw / 2f, ghostY - ch / 2f),
                                        size = Size(cw, ch),
                                        cornerRadius = cornerR,
                                    )
                                }
                            }

                            rotate(degrees = rot, pivot = Offset(curX, curY)) {
                                drawRoundRect(
                                    color = Color(0x55000000).copy(alpha = cardAlpha * 0.24f),
                                    topLeft = Offset(curX - cw / 2f, curY - ch / 2f + shadowDrop),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = Color(0xFF122645).copy(alpha = cardAlpha),
                                    topLeft = Offset(curX - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = PokerColors.Gold.copy(alpha = cardAlpha),
                                    topLeft = Offset(curX - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                    style = Stroke(width = 1.2.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }

            is FeltEffectKind.PotSweep -> {
                val potX = cx
                val potY = cy - 34.dp.toPx()
                for (i in 0 until 4) {
                    val delayFrac = i * 0.08f
                    val cp = ((p - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
                    if (cp <= 0f) continue
                    val arc = sin(PI * cp.toDouble()).toFloat() * (14f + i * 4f).dp.toPx()
                    val x = potX + (seatX - potX) * cp + (i - 1.5f) * 4.dp.toPx() * (1f - cp)
                    val y = potY + (seatY - potY) * cp - arc
                    val a = (1f - ((cp - 0.82f) / 0.18f).coerceIn(0f, 1f))
                    drawCasinoChip(
                        center = Offset(x, y),
                        radius = 8.0.dp.toPx(),
                        chipColor = k.chipColor,
                        alpha = a,
                        shadowOffsetY = arc * 0.35f + 2.dp.toPx(),
                        inlayAngleRad = cp * 4f + i * 0.8f,
                    )
                }
            }
        }
    }
}
