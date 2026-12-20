package com.example.clubpoker.ui.table

import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.Street
import kotlin.math.roundToLong

data class BetSizingPreset(
    val label: String,
    val amount: Long,
)

/**
 * Formats chip counts either as raw chips (`1,250` or `1250`) or in Big Blinds (`62.5 BB`).
 */
fun formatChipAmount(
    chips: Long,
    bigBlind: Long,
    displayInBigBlinds: Boolean,
): String {
    if (!displayInBigBlinds || bigBlind <= 0L) {
        return chips.toString()
    }
    val tenths = ((chips.toDouble() / bigBlind.toDouble()) * 10.0).roundToLong()
    val whole = tenths / 10L
    val frac = kotlin.math.abs(tenths % 10L)
    return if (frac == 0L) "${whole} BB" else "${whole}.${frac} BB"
}

/**
 * Exact Pot-Limit Omaha (PLO4) maximum legal street bet total, mirroring `poker_eval::plo_max_street_bet`.
 */
fun computePloMaxStreetBet(
    currentBet: Long,
    playerStreetBet: Long,
    totalPotIncludingStreetBets: Long,
): Long {
    val callAmount = (currentBet - playerStreetBet).coerceAtLeast(0L)
    val potAfterCall = totalPotIncludingStreetBets + callAmount
    return currentBet + potAfterCall
}

/**
 * Maximum legal street bet total for the given [variant]:
 * - NLH: entire stack (`heroStack + playerStreetBet`).
 * - PLO4: Pot-Limit max capped by Hero's stack.
 */
fun computeMaxLegalStreetBet(
    variant: GameVariant,
    currentBet: Long,
    playerStreetBet: Long,
    heroStack: Long,
    potTotal: Long,
): Long {
    val maxStackTotal = heroStack + playerStreetBet
    return when (variant) {
        GameVariant.NLH -> maxStackTotal
        GameVariant.PLO4 -> computePloMaxStreetBet(currentBet, playerStreetBet, potTotal)
            .coerceAtMost(maxStackTotal)
    }
}

/**
 * Context-aware bet sizing presets:
 * - NLH Preflop unopened/limped: `2.2x`, `2.5x`, `3x`, `All-In`
 * - NLH Preflop facing a raise: `2.5x`, `3x`, `Pot`, `All-In`
 * - PLO4 (all streets including Preflop): pot-relative fractions (`1/3`, `1/2`, `3/4`, `Pot`, plus `All-In` only if legal)
 * - NLH Postflop: `1/3`, `1/2`, `3/4`, `Pot`, `All-In`
 */
fun computeBetSizingPresets(
    street: Street,
    currentBet: Long,
    potTotal: Long,
    bigBlind: Long,
    minRaise: Long,
    maxTotal: Long,
    allowAllIn: Boolean = true,
    variant: GameVariant = GameVariant.NLH,
    playerStreetBet: Long = 0L,
): List<BetSizingPreset> {
    val safeBb = bigBlind.coerceAtLeast(1L)
    val safePot = potTotal.coerceAtLeast(safeBb)
    val raw: List<Pair<String, Long>> = if (variant == GameVariant.PLO4) {
        // In Pot-Limit Omaha, both preflop and postflop sizings are relative to the pot-after-call.
        val callAmt = (currentBet - playerStreetBet).coerceAtLeast(0L)
        val potAfterCall = (safePot + callAmt).coerceAtLeast(safeBb)
        buildList {
            if (callAmt > 0L) {
                add("Min" to minRaise)
            } else {
                add("1/3" to (currentBet + potAfterCall / 3L))
            }
            add("1/2" to (currentBet + potAfterCall / 2L))
            add("3/4" to (currentBet + (potAfterCall * 3L) / 4L))
            add("Pot" to maxTotal)
            if (allowAllIn) {
                add("All-In" to maxTotal)
            }
        }
    } else if (street == Street.PREFLOP) {
        if (currentBet <= safeBb) {
            buildList {
                add("2.2x" to (safeBb * 22L / 10L))
                add("2.5x" to (safeBb * 25L / 10L))
                add("3x" to (safeBb * 3L))
                if (allowAllIn) {
                    add("All-In" to maxTotal)
                } else {
                    add("Pot" to maxTotal)
                }
            }
        } else {
            buildList {
                add("2.5x" to (currentBet * 25L / 10L))
                add("3x" to (currentBet * 3L))
                add("Pot" to if (allowAllIn) (currentBet + safePot) else maxTotal)
                if (allowAllIn) {
                    add("All-In" to maxTotal)
                }
            }
        }
    } else {
        val callAmt = (currentBet - playerStreetBet).coerceAtLeast(0L)
        if (callAmt > 0L) {
            // Facing a postflop bet in NLH: raise in bet multiples + true pot-sized raise
            buildList {
                add("Min" to minRaise)
                add("3x" to (currentBet * 3L))
                add("Pot" to if (allowAllIn) (currentBet + safePot + callAmt) else maxTotal)
                if (allowAllIn) {
                    add("All-In" to maxTotal)
                }
            }
        } else {
            buildList {
                add("1/3" to (currentBet + safePot / 3L))
                add("1/2" to (currentBet + safePot / 2L))
                add("3/4" to (currentBet + (safePot * 3L) / 4L))
                add("Pot" to if (allowAllIn) (currentBet + safePot) else maxTotal)
                if (allowAllIn) {
                    add("All-In" to maxTotal)
                }
            }
        }
    }
    val mapped = raw.map { (label, target) ->
        val clamped = target.coerceIn(minRaise, maxTotal)
        BetSizingPreset(label = label, amount = clamped)
    }
    return if (allowAllIn && variant != GameVariant.PLO4) {
        mapped
    } else {
        // In PLO, deduplicate clamped amounts while preferring 1/2 over 1/3, and Pot/All-In at top
        val seen = LinkedHashMap<Long, BetSizingPreset>()
        mapped.forEach { preset ->
            val existing = seen[preset.amount]
            val shouldReplace = existing == null ||
                preset.label == "Pot" ||
                preset.label == "All-In" ||
                (existing.label == "1/3" && preset.label == "1/2")
            if (shouldReplace) {
                seen[preset.amount] = preset
            }
        }
        seen.values.toList()
    }
}
