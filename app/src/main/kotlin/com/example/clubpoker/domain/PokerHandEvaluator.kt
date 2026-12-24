package com.example.clubpoker.domain

import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.PokerCard

/**
 * Pure, zero-dependency poker hand strength evaluator for live beginner hints.
 *
 * Card encoding matches [PokerCard] / `crates/poker-eval/src/card.rs`:
 * - `rank = raw % 13` (`0=2 .. 8=T, 9=J, 10=Q, 11=K, 12=A`)
 * - `suit = raw / 13` (`0=Clubs, 1=Diamonds, 2=Hearts, 3=Spades`)
 *
 * Supports:
 * - NLH (2 hole cards + 0/3/4/5 board cards)
 * - Exact PLO4 rules (MUST use exact 2 hole cards + exact 3 board cards)
 * - Double-Board Bomb Pots / Run-It-Twice dual boards (`"A: Flush • B: Two Pair"`)
 */
enum class HandRank(val strength: Int) {
    HIGH_CARD(0),
    ONE_PAIR(1),
    TWO_PAIR(2),
    THREE_OF_A_KIND(3),
    STRAIGHT(4),
    FLUSH(5),
    FULL_HOUSE(6),
    FOUR_OF_A_KIND(7),
    STRAIGHT_FLUSH(8),
    ROYAL_FLUSH(9),
}

data class EvaluatedHand(
    val rank: HandRank,
    /** Lexicographically ordered 24-bit hand score (rank strength + up to 5 tie-breaker nibbles). */
    val score: Long,
    /** Beginner-friendly label (e.g., `"Pair of Kings"`, `"Two Pair • Aces & Tens"`, `"Flush"`). */
    val label: String,
    /** Compact label for dual-board pills (e.g., `"Flush"`, `"Two Pair"`, `"Pair"`). */
    val shortLabel: String,
) : Comparable<EvaluatedHand> {
    override fun compareTo(other: EvaluatedHand): Int = score.compareTo(other.score)
}

object PokerHandEvaluator {
    private const val WHEEL_MASK = (1 shl 12) or 0x0F // A-5-4-3-2

    private val SHORT_RANK_NAMES = arrayOf(
        "2", "3", "4", "5", "6", "7", "8", "9", "T", "J", "Q", "K", "A",
    )

    private val SINGULAR_RANK_NAMES = arrayOf(
        "Two", "Three", "Four", "Five", "Six", "Seven",
        "Eight", "Nine", "Ten", "Jack", "Queen", "King", "Ace",
    )

    private val PLURAL_RANK_NAMES = arrayOf(
        "Twos", "Threes", "Fours", "Fives", "Sixes", "Sevens",
        "Eights", "Nines", "Tens", "Jacks", "Queens", "Kings", "Aces",
    )

    /**
     * Returns a formatted live hand-strength pill label, or `null` when fewer than 2 valid hole
     * cards are available.
     *
     * When both [boardA] and [boardB] have at least 3 valid cards, both boards are evaluated
     * independently and formatted as `"A: <short> • B: <short>"`.
     */
    fun evaluateLabel(
        holeCards: List<PokerCard>,
        boardA: List<PokerCard>,
        boardB: List<PokerCard> = emptyList(),
        variant: GameVariant = GameVariant.NLH,
    ): String? {
        val validHole = sanitizeCards(holeCards)
        if (validHole.size < 2) return null

        val validBoardA = sanitizeCards(boardA)
        val validBoardB = sanitizeCards(boardB)
        val isPlo = variant == GameVariant.PLO4 || validHole.size >= 4

        return when {
            validBoardA.size >= 3 && validBoardB.size >= 3 -> {
                val evalA = evaluateBoard(validHole, validBoardA, isPlo) ?: return null
                val evalB = evaluateBoard(validHole, validBoardB, isPlo) ?: return null
                "A: ${evalA.shortLabel} • B: ${evalB.shortLabel}"
            }
            validBoardA.size >= 3 -> evaluateBoard(validHole, validBoardA, isPlo)?.label
            validBoardB.size >= 3 -> evaluateBoard(validHole, validBoardB, isPlo)?.label
            else -> evaluatePreflop(validHole, isPlo)?.label
        }
    }

    /**
     * Evaluates the hero's best hand on a single board (preflop if [board] has fewer than 3 cards).
     */
    fun evaluate(
        holeCards: List<PokerCard>,
        board: List<PokerCard>,
        variant: GameVariant = GameVariant.NLH,
    ): EvaluatedHand? {
        val validHole = sanitizeCards(holeCards)
        if (validHole.size < 2) return null
        val validBoard = sanitizeCards(board)
        val isPlo = variant == GameVariant.PLO4 || validHole.size >= 4
        return if (validBoard.size >= 3) {
            evaluateBoard(validHole, validBoard, isPlo)
        } else {
            evaluatePreflop(validHole, isPlo)
        }
    }

    private fun sanitizeCards(cards: List<PokerCard>): IntArray {
        if (cards.isEmpty()) return IntArray(0)
        var seenMask = 0L
        val out = IntArray(cards.size)
        var count = 0
        for (card in cards) {
            val raw = card.raw
            if (raw !in 0..51) continue
            val bit = 1L shl raw
            if ((seenMask and bit) != 0L) continue
            seenMask = seenMask or bit
            out[count++] = raw
        }
        return if (count == out.size) out else out.copyOf(count)
    }

    private fun evaluatePreflop(hole: IntArray, isPlo: Boolean): EvaluatedHand? {
        if (hole.size < 2) return null
        if (!isPlo) {
            val r0 = hole[0] % 13
            val r1 = hole[1] % 13
            return if (r0 == r1) {
                val label = "Pocket ${PLURAL_RANK_NAMES[r0]}"
                EvaluatedHand(
                    rank = HandRank.ONE_PAIR,
                    score = packScore(HandRank.ONE_PAIR, r0, 0, 0, 0, 0),
                    label = label,
                    shortLabel = "Pair",
                )
            } else {
                val high = if (r0 >= r1) r0 else r1
                val low = if (r0 >= r1) r1 else r0
                val label = "${SINGULAR_RANK_NAMES[high]}-High"
                EvaluatedHand(
                    rank = HandRank.HIGH_CARD,
                    score = packScore(HandRank.HIGH_CARD, high, low, 0, 0, 0),
                    label = label,
                    shortLabel = label,
                )
            }
        }

        // Exact PLO4 preflop: hero can only ever use 2 of their 4 hole cards.
        // Therefore AAAx / AAAA is strictly a pocket pair of Aces (not trips or quads).
        val counts = IntArray(13)
        var maxRank = -1
        for (c in hole) {
            val r = c % 13
            counts[r]++
            if (r > maxRank) maxRank = r
        }
        var pairHigh = -1
        var pairLow = -1
        for (r in 12 downTo 0) {
            if (counts[r] >= 2) {
                if (pairHigh < 0) pairHigh = r
                else if (pairLow < 0) pairLow = r
            }
        }
        return when {
            pairHigh >= 0 && pairLow >= 0 -> EvaluatedHand(
                rank = HandRank.TWO_PAIR,
                score = packScore(HandRank.TWO_PAIR, pairHigh, pairLow, 0, 0, 0),
                label = "Two Pair • ${PLURAL_RANK_NAMES[pairHigh]} & ${PLURAL_RANK_NAMES[pairLow]}",
                shortLabel = "Two Pair",
            )
            pairHigh >= 0 -> EvaluatedHand(
                rank = HandRank.ONE_PAIR,
                score = packScore(HandRank.ONE_PAIR, pairHigh, 0, 0, 0, 0),
                label = "Pocket ${PLURAL_RANK_NAMES[pairHigh]}",
                shortLabel = "Pair",
            )
            else -> {
                val label = "${SINGULAR_RANK_NAMES[maxRank]}-High"
                EvaluatedHand(
                    rank = HandRank.HIGH_CARD,
                    score = packScore(HandRank.HIGH_CARD, maxRank, 0, 0, 0, 0),
                    label = label,
                    shortLabel = label,
                )
            }
        }
    }

    private fun evaluateBoard(hole: IntArray, board: IntArray, isPlo: Boolean): EvaluatedHand? {
        if (board.size < 3 || hole.size < 2) return null
        var bestScore = -1L
        var bestHoleUsedCount = -1
        var bestHole0 = -1
        var bestHole1 = -1

        if (isPlo) {
            // Exact PLO4 rule: MUST pick exact 2 hole cards + exact 3 board cards.
            val hLen = hole.size
            val bLen = board.size
            for (h1 in 0 until hLen - 1) {
                val c0 = hole[h1]
                for (h2 in h1 + 1 until hLen) {
                    val c1 = hole[h2]
                    for (b1 in 0 until bLen - 2) {
                        val c2 = board[b1]
                        for (b2 in b1 + 1 until bLen - 1) {
                            val c3 = board[b2]
                            for (b3 in b2 + 1 until bLen) {
                                val c4 = board[b3]
                                val s = scoreFiveCards(c0, c1, c2, c3, c4)
                                if (s > bestScore || (s == bestScore && 2 > bestHoleUsedCount)) {
                                    bestScore = s
                                    bestHoleUsedCount = 2
                                    bestHole0 = c0
                                    bestHole1 = c1
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val hLen = hole.size
            val total = hLen + board.size
            val combined = IntArray(total)
            System.arraycopy(hole, 0, combined, 0, hLen)
            System.arraycopy(board, 0, combined, hLen, board.size)
            if (total < 5) return null
            for (i in 0 until total - 4) {
                val c0 = combined[i]
                for (j in i + 1 until total - 3) {
                    val c1 = combined[j]
                    for (k in j + 1 until total - 2) {
                        val c2 = combined[k]
                        for (l in k + 1 until total - 1) {
                            val c3 = combined[l]
                            for (m in l + 1 until total) {
                                val c4 = combined[m]
                                val s = scoreFiveCards(c0, c1, c2, c3, c4)
                                var usedCount = 0
                                if (i < hLen) usedCount++
                                if (j < hLen) usedCount++
                                if (k < hLen) usedCount++
                                if (l < hLen) usedCount++
                                if (m < hLen) usedCount++
                                if (s > bestScore || (s == bestScore && usedCount > bestHoleUsedCount)) {
                                    bestScore = s
                                    bestHoleUsedCount = usedCount
                                    // Record up to 2 hero hole cards used in this winning 5-card hand.
                                    var h0 = -1
                                    var h1 = -1
                                    if (i < hLen) { h0 = c0 }
                                    if (j < hLen) { if (h0 < 0) h0 = c1 else if (h1 < 0) h1 = c1 }
                                    if (k < hLen) { if (h0 < 0) h0 = c2 else if (h1 < 0) h1 = c2 }
                                    if (l < hLen) { if (h0 < 0) h0 = c3 else if (h1 < 0) h1 = c3 }
                                    if (m < hLen) { if (h0 < 0) h0 = c4 else if (h1 < 0) h1 = c4 }
                                    bestHole0 = h0
                                    bestHole1 = h1
                                }
                            }
                        }
                    }
                }
            }
        }

        if (bestScore < 0L) return null
        val boardCounts = IntArray(13)
        for (c in board) {
            boardCounts[c % 13]++
        }
        val holeUsed = IntArray(2)
        var holeUsedCount = 0
        if (bestHole0 >= 0) holeUsed[holeUsedCount++] = bestHole0 % 13
        if (bestHole1 >= 0) holeUsed[holeUsedCount++] = bestHole1 % 13
        return decodeEvaluatedHand(bestScore, boardCounts, holeUsed, holeUsedCount)
    }

    internal fun scoreFiveCards(c0: Int, c1: Int, c2: Int, c3: Int, c4: Int): Long {
        val r0 = c0 % 13
        val r1 = c1 % 13
        val r2 = c2 % 13
        val r3 = c3 % 13
        val r4 = c4 % 13

        val s0 = c0 / 13
        val isFlush = s0 == (c1 / 13) && s0 == (c2 / 13) && s0 == (c3 / 13) && s0 == (c4 / 13)

        val rankCounts = IntArray(13)
        rankCounts[r0]++
        rankCounts[r1]++
        rankCounts[r2]++
        rankCounts[r3]++
        rankCounts[r4]++

        val rankMask = (1 shl r0) or (1 shl r1) or (1 shl r2) or (1 shl r3) or (1 shl r4)
        val distinctRanks = Integer.bitCount(rankMask)

        if (distinctRanks == 5) {
            val straightHigh = findStraightHigh(rankMask)
            if (isFlush && straightHigh == 12) {
                return packScore(HandRank.ROYAL_FLUSH, 12, 0, 0, 0, 0)
            }
            if (isFlush && straightHigh >= 0) {
                return packScore(HandRank.STRAIGHT_FLUSH, straightHigh, 0, 0, 0, 0)
            }
            if (isFlush) {
                var k0 = 0
                var k1 = 0
                var k2 = 0
                var k3 = 0
                var k4 = 0
                var idx = 0
                for (r in 12 downTo 0) {
                    if ((rankMask and (1 shl r)) != 0) {
                        when (idx++) {
                            0 -> k0 = r
                            1 -> k1 = r
                            2 -> k2 = r
                            3 -> k3 = r
                            else -> k4 = r
                        }
                    }
                }
                return packScore(HandRank.FLUSH, k0, k1, k2, k3, k4)
            }
            if (straightHigh >= 0) {
                return packScore(HandRank.STRAIGHT, straightHigh, 0, 0, 0, 0)
            }
            var k0 = 0
            var k1 = 0
            var k2 = 0
            var k3 = 0
            var k4 = 0
            var idx = 0
            for (r in 12 downTo 0) {
                if ((rankMask and (1 shl r)) != 0) {
                    when (idx++) {
                        0 -> k0 = r
                        1 -> k1 = r
                        2 -> k2 = r
                        3 -> k3 = r
                        else -> k4 = r
                    }
                }
            }
            return packScore(HandRank.HIGH_CARD, k0, k1, k2, k3, k4)
        }

        // Group ranks by multiplicity descending, then rank descending
        var quad = -1
        var trips = -1
        var pairHigh = -1
        var pairLow = -1
        var k0 = -1
        var k1 = -1
        var k2 = -1
        for (r in 12 downTo 0) {
            when (rankCounts[r]) {
                4 -> quad = r
                3 -> trips = r
                2 -> if (pairHigh < 0) pairHigh = r else pairLow = r
                1 -> when {
                    k0 < 0 -> k0 = r
                    k1 < 0 -> k1 = r
                    else -> k2 = r
                }
            }
        }

        return when {
            quad >= 0 -> packScore(HandRank.FOUR_OF_A_KIND, quad, k0, 0, 0, 0)
            trips >= 0 && pairHigh >= 0 -> packScore(HandRank.FULL_HOUSE, trips, pairHigh, 0, 0, 0)
            trips >= 0 -> packScore(HandRank.THREE_OF_A_KIND, trips, k0, k1, 0, 0)
            pairHigh >= 0 && pairLow >= 0 -> packScore(HandRank.TWO_PAIR, pairHigh, pairLow, k0, 0, 0)
            else -> packScore(HandRank.ONE_PAIR, pairHigh, k0, k1, k2, 0)
        }
    }

    private fun findStraightHigh(rankMask: Int): Int {
        if (rankMask == WHEEL_MASK) return 3 // 5-high wheel straight (A-2-3-4-5)
        for (high in 12 downTo 4) {
            if (((rankMask ushr (high - 4)) and 0x1F) == 0x1F) {
                return high
            }
        }
        return -1
    }

    private fun packScore(
        rank: HandRank,
        t0: Int,
        t1: Int,
        t2: Int,
        t3: Int,
        t4: Int,
    ): Long = (rank.strength.toLong() shl 20) or
        (t0.toLong() shl 16) or
        (t1.toLong() shl 12) or
        (t2.toLong() shl 8) or
        (t3.toLong() shl 4) or
        t4.toLong()

    private fun extractHeroKickerRanks(
        holeUsed: IntArray,
        holeUsedCount: Int,
        excluded0: Int,
        excluded1: Int = -1,
    ): Pair<Int, Int> {
        var k0 = -1
        var k1 = -1
        for (i in 0 until holeUsedCount) {
            val r = holeUsed[i]
            if (r == excluded0 || r == excluded1) continue
            if (r > k0) {
                k1 = k0
                k0 = r
            } else if (r > k1) {
                k1 = r
            }
        }
        return k0 to k1
    }

    private fun formatShortKickers(k0: Int, k1: Int): String = when {
        k0 >= 0 && k1 >= 0 -> "${SHORT_RANK_NAMES[k0]}-${SHORT_RANK_NAMES[k1]}"
        k0 >= 0 -> SHORT_RANK_NAMES[k0]
        else -> ""
    }

    private fun formatKickerFirst(k0: Int, k1: Int, context: String): Pair<String, String> = when {
        k0 >= 0 && k1 >= 0 ->
            "${SINGULAR_RANK_NAMES[k0]}-${SHORT_RANK_NAMES[k1]} Kickers • $context" to "${SINGULAR_RANK_NAMES[k0]} Kicker"
        k0 >= 0 ->
            "${SINGULAR_RANK_NAMES[k0]} Kicker • $context" to "${SINGULAR_RANK_NAMES[k0]} Kicker"
        else ->
            "Playing the Board • $context" to "Board"
    }

    private fun countHoleRank(holeUsed: IntArray, holeUsedCount: Int, target: Int): Int {
        var c = 0
        for (i in 0 until holeUsedCount) {
            if (holeUsed[i] == target) c++
        }
        return c
    }

    private fun decodeEvaluatedHand(
        score: Long,
        boardCounts: IntArray,
        holeUsed: IntArray,
        holeUsedCount: Int,
    ): EvaluatedHand {
        val rankStrength = ((score ushr 20) and 0xF).toInt()
        val t0 = ((score ushr 16) and 0xF).toInt().coerceIn(0, 12)
        val t1 = ((score ushr 12) and 0xF).toInt().coerceIn(0, 12)
        val rank = HandRank.entries.first { it.strength == rankStrength }
        val (label, shortLabel) = when (rank) {
            HandRank.HIGH_CARD -> {
                val (k0, k1) = extractHeroKickerRanks(holeUsed, holeUsedCount, t0)
                val base = "${SINGULAR_RANK_NAMES[t0]}-High"
                if (countHoleRank(holeUsed, holeUsedCount, t0) > 0) {
                    val kickers = formatShortKickers(k0, k1)
                    val lbl = if (kickers.isNotEmpty()) "$base • $kickers" else base
                    lbl to base
                } else {
                    formatKickerFirst(k0, k1, base)
                }
            }
            HandRank.ONE_PAIR -> {
                val holePairCount = countHoleRank(holeUsed, holeUsedCount, t0)
                val (k0, k1) = extractHeroKickerRanks(holeUsed, holeUsedCount, t0)
                when {
                    boardCounts[t0] >= 2 && holePairCount == 0 ->
                        if (k0 >= 0) {
                            formatKickerFirst(k0, k1, "Board ${PLURAL_RANK_NAMES[t0]}")
                        } else {
                            "Playing the Board • ${PLURAL_RANK_NAMES[t0]}" to "Board"
                        }
                    holePairCount == 2 -> "Pocket ${PLURAL_RANK_NAMES[t0]}" to "Pair"
                    k0 == 12 && k1 < 0 -> "Pair of ${PLURAL_RANK_NAMES[t0]} • Ace Kicker" to "Pair"
                    else -> {
                        val kickers = formatShortKickers(k0, k1)
                        val kSuffix = if (kickers.isNotEmpty()) " • $kickers" else ""
                        "Pair of ${PLURAL_RANK_NAMES[t0]}$kSuffix" to "Pair"
                    }
                }
            }
            HandRank.TWO_PAIR -> {
                val h0 = countHoleRank(holeUsed, holeUsedCount, t0)
                val h1 = countHoleRank(holeUsed, holeUsedCount, t1)
                if (boardCounts[t0] >= 2 && boardCounts[t1] >= 2 && h0 == 0 && h1 == 0) {
                    val (k0, _) = extractHeroKickerRanks(holeUsed, holeUsedCount, t0, t1)
                    if (k0 >= 0) {
                        "${SINGULAR_RANK_NAMES[k0]} Kicker • Board Two Pair" to "${SINGULAR_RANK_NAMES[k0]} Kicker"
                    } else {
                        "Playing the Board • Two Pair" to "Board"
                    }
                } else {
                    "Two Pair • ${PLURAL_RANK_NAMES[t0]} & ${PLURAL_RANK_NAMES[t1]}" to "Two Pair"
                }
            }
            HandRank.THREE_OF_A_KIND -> {
                val holeTripsCount = countHoleRank(holeUsed, holeUsedCount, t0)
                val (k0, k1) = extractHeroKickerRanks(holeUsed, holeUsedCount, t0)
                when {
                    holeTripsCount == 2 -> "Set of ${PLURAL_RANK_NAMES[t0]}" to "Trips"
                    boardCounts[t0] >= 3 && holeTripsCount == 0 ->
                        if (k0 >= 0) {
                            formatKickerFirst(k0, k1, "Board ${PLURAL_RANK_NAMES[t0]}")
                        } else {
                            "Playing the Board • Trips" to "Board"
                        }
                    boardCounts[t0] >= 2 && holeTripsCount == 1 ->
                        if (k0 == 12 && k1 < 0) {
                            "Trips • ${PLURAL_RANK_NAMES[t0]} • Ace Kicker" to "Trips"
                        } else {
                            val kickers = formatShortKickers(k0, k1)
                            val kSuffix = if (kickers.isNotEmpty()) " • $kickers" else ""
                            "Trips • ${PLURAL_RANK_NAMES[t0]}$kSuffix" to "Trips"
                        }
                    else -> "Three ${PLURAL_RANK_NAMES[t0]}" to "Trips"
                }
            }
            HandRank.STRAIGHT -> {
                val base = "${SINGULAR_RANK_NAMES[t0]}-High Straight"
                if (holeUsedCount == 0) "Playing the Board • Straight" to "Board" else base to "Straight"
            }
            HandRank.FLUSH -> {
                val base = "${SINGULAR_RANK_NAMES[t0]}-High Flush"
                if (holeUsedCount == 0) "Playing the Board • Flush" to "Board" else base to "Flush"
            }
            HandRank.FULL_HOUSE -> {
                val base = "${PLURAL_RANK_NAMES[t0]} over ${PLURAL_RANK_NAMES[t1]}"
                if (holeUsedCount == 0) "Playing the Board • Full House" to "Board" else base to "Full House"
            }
            HandRank.FOUR_OF_A_KIND -> {
                if (boardCounts[t0] >= 4 && countHoleRank(holeUsed, holeUsedCount, t0) == 0) {
                    val (k0, _) = extractHeroKickerRanks(holeUsed, holeUsedCount, t0)
                    if (k0 >= 0) {
                        "${SINGULAR_RANK_NAMES[k0]} Kicker • Board Quads" to "${SINGULAR_RANK_NAMES[k0]} Kicker"
                    } else {
                        "Playing the Board • Quads" to "Board"
                    }
                } else {
                    "Quad ${PLURAL_RANK_NAMES[t0]}" to "Quads"
                }
            }
            HandRank.STRAIGHT_FLUSH -> {
                if (holeUsedCount == 0) "Playing the Board • Straight Flush" to "Board" else "Straight Flush" to "Straight Flush"
            }
            HandRank.ROYAL_FLUSH -> {
                if (holeUsedCount == 0) "Playing the Board • Royal Flush" to "Board" else "Royal Flush" to "Royal Flush"
            }
        }
        return EvaluatedHand(
            rank = rank,
            score = score,
            label = label,
            shortLabel = shortLabel,
        )
    }
}
