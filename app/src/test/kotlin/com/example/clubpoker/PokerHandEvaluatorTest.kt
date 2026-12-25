package com.example.clubpoker

import com.example.clubpoker.domain.HandRank
import com.example.clubpoker.domain.PokerHandEvaluator
import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.PokerCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PokerHandEvaluatorTest {

    private fun card(code: String): PokerCard {
        require(code.length == 2) { "Invalid card code: $code" }
        val rank = when (code[0]) {
            '2' -> 0
            '3' -> 1
            '4' -> 2
            '5' -> 3
            '6' -> 4
            '7' -> 5
            '8' -> 6
            '9' -> 7
            'T' -> 8
            'J' -> 9
            'Q' -> 10
            'K' -> 11
            'A' -> 12
            else -> error("Invalid rank in $code")
        }
        val suit = when (code[1]) {
            'c' -> 0
            'd' -> 1
            'h' -> 2
            's' -> 3
            else -> error("Invalid suit in $code")
        }
        return PokerCard(suit * 13 + rank)
    }

    private fun cards(vararg codes: String): List<PokerCard> = codes.map(::card)

    @Test
    fun preflopNlhLabelsAndEmptyInput() {
        assertNull(PokerHandEvaluator.evaluateLabel(emptyList(), emptyList()))
        assertNull(PokerHandEvaluator.evaluateLabel(cards("As"), emptyList()))
        assertEquals("Pocket Aces", PokerHandEvaluator.evaluateLabel(cards("As", "Ah"), emptyList()))
        assertEquals("Pocket Twos", PokerHandEvaluator.evaluateLabel(cards("2c", "2d"), emptyList()))
        assertEquals("Ace High", PokerHandEvaluator.evaluateLabel(cards("As", "Kd"), emptyList()))
        assertEquals("Queen High", PokerHandEvaluator.evaluateLabel(cards("Jh", "Qs"), emptyList()))
    }

    @Test
    fun nlhEvaluatesAllTenHandRanks() {
        // 1. High Card
        val highCard = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Kd"),
            board = cards("9c", "7h", "4d", "3s", "2c"),
            variant = GameVariant.NLH,
        )
        assertNotNull(highCard)
        assertEquals(HandRank.HIGH_CARD, highCard!!.rank)
        assertEquals("Ace High • King kicker", highCard.label)

        // 2. One Pair
        val onePair = PokerHandEvaluator.evaluate(
            holeCards = cards("Ks", "Qd"),
            board = cards("Kh", "7c", "4d", "3s", "2c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.ONE_PAIR, onePair!!.rank)
        assertEquals("Pair of Kings • Queen kicker", onePair.label)

        // 3. Two Pair
        val twoPair = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Td"),
            board = cards("Ah", "Tc", "4d", "3s", "2c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.TWO_PAIR, twoPair!!.rank)
        assertEquals("Two Pair • Aces & Tens", twoPair.label)

        // 4. Three of a Kind
        val trips = PokerHandEvaluator.evaluate(
            holeCards = cards("Qs", "Qd"),
            board = cards("Qh", "Tc", "4d", "3s", "2c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.THREE_OF_A_KIND, trips!!.rank)
        assertEquals("Set of Queens", trips.label)

        // 5. Straight
        val straight = PokerHandEvaluator.evaluate(
            holeCards = cards("9s", "8d"),
            board = cards("7h", "6c", "5d", "Kc", "2s"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.STRAIGHT, straight!!.rank)
        assertEquals("Nine-High Straight", straight.label)

        // 6. Flush
        val flush = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "9s"),
            board = cards("Ks", "6s", "2s", "4h", "3d"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.FLUSH, flush!!.rank)
        assertEquals("Ace-High Flush", flush.label)

        // 7. Full House
        val fullHouse = PokerHandEvaluator.evaluate(
            holeCards = cards("Js", "Jd"),
            board = cards("Jh", "8c", "8d", "2s", "3c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.FULL_HOUSE, fullHouse!!.rank)
        assertEquals("Full House • Jacks full of Eights", fullHouse.label)

        // 8. Four of a Kind
        val quads = PokerHandEvaluator.evaluate(
            holeCards = cards("9s", "9d"),
            board = cards("9h", "9c", "Kd", "2s", "3c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.FOUR_OF_A_KIND, quads!!.rank)
        assertEquals("Quad Nines", quads.label)

        // 9. Straight Flush
        val straightFlush = PokerHandEvaluator.evaluate(
            holeCards = cards("9h", "8h"),
            board = cards("7h", "6h", "5h", "Kc", "2s"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.STRAIGHT_FLUSH, straightFlush!!.rank)
        assertEquals("Straight Flush", straightFlush.label)

        // 10. Royal Flush
        val royalFlush = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Ks"),
            board = cards("Qs", "Js", "Ts", "2c", "3d"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.ROYAL_FLUSH, royalFlush!!.rank)
        assertEquals("Royal Flush", royalFlush.label)

        // Strict ordering across all 10 ranks
        val ordered = listOf(
            highCard, onePair, twoPair, trips, straight,
            flush, fullHouse, quads, straightFlush, royalFlush,
        )
        for (i in 0 until ordered.lastIndex) {
            assertTrue(
                "${ordered[i].rank} should lose to ${ordered[i + 1].rank}",
                ordered[i] < ordered[i + 1],
            )
        }
    }

    @Test
    fun wheelStraightAndNonWraparound() {
        val wheel = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "2d"),
            board = cards("3c", "4h", "5s", "Kd", "9c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.STRAIGHT, wheel!!.rank)
        assertEquals("Five-High Straight", wheel.label)

        val sixHigh = PokerHandEvaluator.evaluate(
            holeCards = cards("6s", "2d"),
            board = cards("3c", "4h", "5s", "Kd", "9c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.STRAIGHT, sixHigh!!.rank)
        assertTrue("Wheel straight must lose to 6-high straight", wheel < sixHigh)

        val steelWheel = PokerHandEvaluator.evaluate(
            holeCards = cards("Ah", "2h"),
            board = cards("3h", "4h", "5h", "Kd", "9c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.STRAIGHT_FLUSH, steelWheel!!.rank)
        assertEquals("Straight Flush", steelWheel.label)

        val nonWrap = PokerHandEvaluator.evaluate(
            holeCards = cards("Ks", "Ad"),
            board = cards("2c", "3h", "4s", "8d", "Tc"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.HIGH_CARD, nonWrap!!.rank)
        assertEquals("Ace High • King kicker", nonWrap.label)
    }

    @Test
    fun plo4ExactTwoPlusThreeTraps() {
        // Trap 1: 3 spades on board + 1 spade in hand is NOT a flush in PLO4.
        val notFlush = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Kd", "Qh", "Jc"),
            board = cards("9s", "7s", "2s", "4h", "5c"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.HIGH_CARD, notFlush!!.rank)
        assertEquals("Ace High • King kicker", notFlush.label)

        // Contrast: 2 spades in hand + 3 spades on board IS a flush in PLO4.
        val realFlush = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Ks", "Qh", "Jc"),
            board = cards("9s", "7s", "2s", "4h", "5c"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.FLUSH, realFlush!!.rank)
        assertEquals("Ace-High Flush", realFlush.label)

        // Trap 2: 4-of-a-kind on board + 0 matching cards in hand is NOT quads in PLO4.
        val notQuads = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Kd", "Qh", "Jc"),
            board = cards("7s", "7d", "7h", "7c", "2s"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.THREE_OF_A_KIND, notQuads!!.rank)
        assertEquals("Board Trips of Sevens • Ace & King kickers", notQuads.label)

        // Pocket Aces + quads on board -> Full House (AA + 777), still NOT quads.
        val fullHouseNotQuads = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Ad", "Qh", "Jc"),
            board = cards("7s", "7d", "7h", "7c", "2s"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.FULL_HOUSE, fullHouseNotQuads!!.rank)
        assertEquals("Full House • Sevens full of Aces", fullHouseNotQuads.label)

        // Trap 3: Straight on board + broadway hole cards is NOT a straight in PLO4.
        val notStraight = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Kd", "Qh", "Jc"),
            board = cards("5s", "6d", "7h", "8c", "9s"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.HIGH_CARD, notStraight!!.rank)

        // Trap 4: 1 wheel card in hand + 4 wheel cards on board is NOT a straight in PLO4.
        val notWheel = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Kd", "Qh", "Jc"),
            board = cards("2s", "3d", "4h", "5c", "9s"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.HIGH_CARD, notWheel!!.rank)

        // Valid PLO4 wheel: 2 wheel cards in hand (A,2) + 3 on board (3,4,5).
        val validWheel = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "2d", "Qh", "Jc"),
            board = cards("3s", "4d", "5h", "Kc", "9s"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.STRAIGHT, validWheel!!.rank)

        // Trap 5: Preflop 4-of-a-kind or trips in hand in PLO4 is strictly a pocket pair.
        assertEquals(
            "Pocket Aces",
            PokerHandEvaluator.evaluateLabel(cards("As", "Ad", "Ah", "Ac"), emptyList(), variant = GameVariant.PLO4),
        )
        assertEquals(
            "Pocket Kings",
            PokerHandEvaluator.evaluateLabel(cards("Ks", "Kd", "Kh", "2c"), emptyList(), variant = GameVariant.PLO4),
        )

        // Valid PLO4 quads: pair in hand + pair on board.
        val realQuads = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Ad", "Kh", "Qc"),
            board = cards("Ah", "Ac", "7d", "3s", "2c"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.FOUR_OF_A_KIND, realQuads!!.rank)
    }

    @Test
    fun doubleBoardBombPotEvaluatesBothBoards() {
        val label = PokerHandEvaluator.evaluateLabel(
            holeCards = cards("As", "Ks", "Th", "2c"),
            boardA = cards("Qs", "9s", "3s", "4d", "7c"),
            boardB = cards("Ad", "Tc", "5h", "6d", "8c"),
            variant = GameVariant.PLO4,
        )
        assertEquals("A: Flush • B: Two Pair", label)

        // NLH double-board with only boardA populated falls back to single-board label
        val singleOnly = PokerHandEvaluator.evaluateLabel(
            holeCards = cards("As", "Ks"),
            boardA = cards("Qs", "9s", "3s"),
            boardB = emptyList(),
            variant = GameVariant.NLH,
        )
        assertEquals("Ace-High Flush", singleOnly)
    }

    @Test
    fun kickerAndBoardPairEdgeLabels() {
        // User's PLO4 scenario: pair of sixes on board, hero holds Q-J
        assertEquals(
            "Board Pair of Sixes • Queen & Jack kickers",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("Qs", "Jh", "8s", "4c"),
                boardA = cards("6c", "6d", "2h"),
                variant = GameVariant.PLO4,
            ),
        )
        // PLO4 paired board with stronger vs weaker hero kickers
        assertEquals(
            "Board Pair of Sixes • Ace & Queen kickers",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("As", "Qd", "5h", "4c"),
                boardA = cards("6c", "6d", "Kh", "8s", "2c"),
                variant = GameVariant.PLO4,
            ),
        )
        assertEquals(
            "Board Pair of Sixes • Five & Four kickers",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("3s", "2d", "5h", "4c"),
                boardA = cards("6c", "6d", "Kh", "9s", "8c"),
                variant = GameVariant.PLO4,
            ),
        )
        // PLO4 board trips trap (quads on board) shows hero's kickers
        assertEquals(
            "Board Trips of Aces • Nine & Eight kickers",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("9d", "8d", "7h", "6h"),
                boardA = cards("Ac", "Ad", "Ah", "As", "2c"),
                variant = GameVariant.PLO4,
            ),
        )
        // NLH paired board vs trips vs pocket pair
        assertEquals(
            "Trips (Sixes) • Ace kicker",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("6s", "Ad"),
                boardA = cards("6c", "6d", "Kh"),
                variant = GameVariant.NLH,
            ),
        )
        assertEquals(
            "Pocket Eights",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("8s", "8h"),
                boardA = cards("Kd", "7h", "4s"),
                variant = GameVariant.NLH,
            ),
        )
        // NLH playing the board has zero hero kickers
        assertEquals(
            "Playing the Board • Ace High",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("3s", "2h"),
                boardA = cards("As", "Kd", "Qc", "9h", "7d"),
                variant = GameVariant.NLH,
            ),
        )
    }

    @Test
    fun aceKickerFirstAndPlayingTheBoardEdgeCases() {
        val aceKickerBoardPair = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "3d"),
            board = cards("7c", "7d", "Kh", "8s", "2c"),
            variant = GameVariant.NLH,
        )!!
        assertEquals("Board Pair of Sevens • Ace kicker", aceKickerBoardPair.label)
        assertEquals("Ace Kicker", aceKickerBoardPair.shortLabel)

        val queenKickerBoardPair = PokerHandEvaluator.evaluate(
            holeCards = cards("Qs", "4d"),
            board = cards("7c", "7d", "Kh", "8s", "2c"),
            variant = GameVariant.NLH,
        )!!
        assertEquals("Board Pair of Sevens • Queen kicker", queenKickerBoardPair.label)
        assertEquals("Queen Kicker", queenKickerBoardPair.shortLabel)

        val boardPairPlayingBoard = PokerHandEvaluator.evaluate(
            holeCards = cards("3s", "2d"),
            board = cards("7c", "7d", "Kh", "Qs", "9c"),
            variant = GameVariant.NLH,
        )!!
        assertEquals("Playing the Board • Sevens", boardPairPlayingBoard.label)
        assertEquals("Board", boardPairPlayingBoard.shortLabel)

        assertEquals(
            "Board Two Pair • Ace kicker",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("As", "2d"),
                boardA = cards("Kd", "Kc", "Qh", "Qs", "3c"),
                variant = GameVariant.NLH,
            ),
        )
        assertEquals(
            "Playing the Board • Two Pair",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("4s", "2d"),
                boardA = cards("Kd", "Kc", "Qh", "Qs", "9c"),
                variant = GameVariant.NLH,
            ),
        )
        assertEquals(
            "Board Quads • Ace kicker",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("As", "2d"),
                boardA = cards("7c", "7d", "7h", "7s", "3c"),
                variant = GameVariant.NLH,
            ),
        )
        assertEquals(
            "Playing the Board • Quads",
            PokerHandEvaluator.evaluateLabel(
                holeCards = cards("3s", "2d"),
                boardA = cards("7c", "7d", "7h", "7s", "Kc"),
                variant = GameVariant.NLH,
            ),
        )
        val boardStraight = PokerHandEvaluator.evaluate(
            holeCards = cards("3s", "2d"),
            board = cards("5c", "6d", "7h", "8s", "9c"),
            variant = GameVariant.NLH,
        )!!
        assertEquals("Playing the Board • Straight", boardStraight.label)
        assertEquals("Board", boardStraight.shortLabel)

        // Tie-break prefers hero's hole card over playing the board with identical score.
        val heroStraightTieBreak = PokerHandEvaluator.evaluate(
            holeCards = cards("8d", "2c"),
            board = cards("5c", "6d", "7h", "8s", "9c"),
            variant = GameVariant.NLH,
        )!!
        assertEquals("Nine-High Straight", heroStraightTieBreak.label)
        assertEquals("Straight", heroStraightTieBreak.shortLabel)
    }

    @Test
    fun kickerAndTieBreakOrdering() {
        val aceKicker = PokerHandEvaluator.evaluate(
            holeCards = cards("Ks", "Ad"),
            board = cards("Kh", "9c", "5d", "3s", "2c"),
            variant = GameVariant.NLH,
        )!!
        val queenKicker = PokerHandEvaluator.evaluate(
            holeCards = cards("Ks", "Qd"),
            board = cards("Kh", "9c", "5d", "3s", "2c"),
            variant = GameVariant.NLH,
        )!!
        assertTrue(aceKicker > queenKicker)
        assertEquals("Pair of Kings • Ace kicker", aceKicker.label)
        assertEquals("Pair of Kings • Queen kicker", queenKicker.label)
    }

    @Test
    fun plo5EvaluatesPreflopAndExactTwoOfFivePlusThreeOfFivePostflop() {
        // Preflop: Omaha only allows 2 hole cards, so trips (AAAKQ) and double-paired hands (AAKK2)
        // are both strictly Pocket Aces preflop.
        assertEquals(
            "Pocket Aces",
            PokerHandEvaluator.evaluateLabel(cards("As", "Ad", "Ah", "Kc", "Qd"), emptyList(), variant = GameVariant.PLO5),
        )
        assertEquals(
            "Pocket Aces",
            PokerHandEvaluator.evaluateLabel(cards("As", "Ad", "Kh", "Kc", "2d"), emptyList(), variant = GameVariant.PLO5),
        )
        assertEquals(
            "Pocket Aces",
            PokerHandEvaluator.evaluateLabel(cards("As", "Ad", "Kh", "Kc"), emptyList(), variant = GameVariant.PLO4),
        )
        assertEquals(
            "Ace High",
            PokerHandEvaluator.evaluateLabel(cards("As", "Kd", "Qh", "Jc", "9s"), emptyList(), variant = GameVariant.PLO5),
        )

        // Postflop trap: 1 spade in hand + 4 spades on board is NOT a flush in PLO5.
        val notFlush = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Kd", "Qh", "Jc", "9d"),
            board = cards("Ks", "7s", "4s", "2s", "3c"),
            variant = GameVariant.PLO5,
        )!!
        assertEquals(HandRank.ONE_PAIR, notFlush.rank)

        // 5th hole card forms Royal Flush using exact 2-of-5 hole + 3-of-5 board (100 combos).
        val royalUsingLastTwo = PokerHandEvaluator.evaluate(
            holeCards = cards("2c", "3d", "4h", "As", "Ks"),
            board = cards("Qs", "Js", "Ts", "8d", "7c"),
            variant = GameVariant.PLO5,
        )!!
        assertEquals(HandRank.ROYAL_FLUSH, royalUsingLastTwo.rank)
        assertEquals("Royal Flush", royalUsingLastTwo.label)

        // Quads on board + unpaired 5-card hand is still Board Trips (not quads).
        val boardTrips = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Kd", "Qh", "Jc", "9d"),
            board = cards("7s", "7d", "7h", "7c", "2s"),
            variant = GameVariant.PLO5,
        )!!
        assertEquals(HandRank.THREE_OF_A_KIND, boardTrips.rank)
        assertEquals("Board Trips of Sevens • Ace & King kickers", boardTrips.label)

        // Double-board PLO5 evaluates both boards independently with 2-of-5 + 3-of-5.
        val dualLabel = PokerHandEvaluator.evaluateLabel(
            holeCards = cards("As", "Ks", "Qh", "Qd", "2c"),
            boardA = cards("Js", "9s", "3s", "4d", "7c"),
            boardB = cards("Qc", "8h", "8d", "8c", "5s"),
            variant = GameVariant.PLO5,
        )
        assertEquals("A: Flush • B: Full House", dualLabel)
    }
}
