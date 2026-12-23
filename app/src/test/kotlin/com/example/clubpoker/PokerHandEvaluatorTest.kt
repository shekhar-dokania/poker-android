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
        assertEquals("Ace-High", PokerHandEvaluator.evaluateLabel(cards("As", "Kd"), emptyList()))
        assertEquals("Queen-High", PokerHandEvaluator.evaluateLabel(cards("Jh", "Qs"), emptyList()))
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
        assertEquals("Ace-High", highCard.label)

        // 2. One Pair
        val onePair = PokerHandEvaluator.evaluate(
            holeCards = cards("Ks", "Qd"),
            board = cards("Kh", "7c", "4d", "3s", "2c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.ONE_PAIR, onePair!!.rank)
        assertEquals("Pair of Kings", onePair.label)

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
        assertEquals("Three of a Kind", trips.label)

        // 5. Straight
        val straight = PokerHandEvaluator.evaluate(
            holeCards = cards("9s", "8d"),
            board = cards("7h", "6c", "5d", "Kc", "2s"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.STRAIGHT, straight!!.rank)
        assertEquals("Straight", straight.label)

        // 6. Flush
        val flush = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "9s"),
            board = cards("Ks", "6s", "2s", "4h", "3d"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.FLUSH, flush!!.rank)
        assertEquals("Flush", flush.label)

        // 7. Full House
        val fullHouse = PokerHandEvaluator.evaluate(
            holeCards = cards("Js", "Jd"),
            board = cards("Jh", "8c", "8d", "2s", "3c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.FULL_HOUSE, fullHouse!!.rank)
        assertEquals("Full House", fullHouse.label)

        // 8. Four of a Kind
        val quads = PokerHandEvaluator.evaluate(
            holeCards = cards("9s", "9d"),
            board = cards("9h", "9c", "Kd", "2s", "3c"),
            variant = GameVariant.NLH,
        )
        assertEquals(HandRank.FOUR_OF_A_KIND, quads!!.rank)
        assertEquals("Four of a Kind", quads.label)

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
        assertEquals("Straight", wheel.label)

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
        assertEquals("Ace-High", nonWrap.label)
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
        assertEquals("Ace-High", notFlush.label)

        // Contrast: 2 spades in hand + 3 spades on board IS a flush in PLO4.
        val realFlush = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Ks", "Qh", "Jc"),
            board = cards("9s", "7s", "2s", "4h", "5c"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.FLUSH, realFlush!!.rank)
        assertEquals("Flush", realFlush.label)

        // Trap 2: 4-of-a-kind on board + 0 matching cards in hand is NOT quads in PLO4.
        val notQuads = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Kd", "Qh", "Jc"),
            board = cards("7s", "7d", "7h", "7c", "2s"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.THREE_OF_A_KIND, notQuads!!.rank)
        assertEquals("Three of a Kind", notQuads.label)

        // Pocket Aces + quads on board -> Full House (AA + 777), still NOT quads.
        val fullHouseNotQuads = PokerHandEvaluator.evaluate(
            holeCards = cards("As", "Ad", "Qh", "Jc"),
            board = cards("7s", "7d", "7h", "7c", "2s"),
            variant = GameVariant.PLO4,
        )
        assertEquals(HandRank.FULL_HOUSE, fullHouseNotQuads!!.rank)
        assertEquals("Full House", fullHouseNotQuads.label)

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
        assertEquals("Flush", singleOnly)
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
    }
}
