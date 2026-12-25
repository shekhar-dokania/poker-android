package com.example.clubpoker.ui.table

import com.example.clubpoker.data.GameplayDisplayPrefs
import com.example.clubpoker.proto.ShowMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeekableHoleCardTrayTest {

    @Test
    fun hideHoleCardsDefaultsToFalse() {
        assertFalse(GameplayDisplayPrefs().hideHoleCardsByDefault)
    }

    @Test
    fun computePeelProgressClampsToUnitRange() {
        assertEquals(0f, computePeelProgress(0f, 0f, 200f), 1e-4f)
        assertEquals(0f, computePeelProgress(0f, 50f, 200f), 1e-4f) // downward drag does not lift
        val half = computePeelProgress(0f, -115f, 200f)
        assertEquals(0.5f, half, 1e-3f)
        assertEquals(1f, computePeelProgress(-120f, -260f, 200f), 1e-4f)
        assertEquals(0f, computePeelProgress(0f, -100f, 0f), 1e-4f)
    }

    @Test
    fun resolvePeelCornerFollowsDragDirection() {
        assertEquals(PeelCorner.BOTTOM_RIGHT, resolvePeelCorner(0f))
        assertEquals(PeelCorner.BOTTOM_RIGHT, resolvePeelCorner(-40f))
        assertEquals(PeelCorner.BOTTOM_LEFT, resolvePeelCorner(30f))
    }

    @Test
    fun quickTapDisambiguatesFromHoldToPeekAndDrag() {
        assertTrue(isQuickTap(durationMs = 80L, maxTravelPx = 0f, maxTravelThresholdPx = 35f))
        assertTrue(isQuickTap(durationMs = 80L, maxTravelPx = 4f, maxTravelThresholdPx = 35f))
        assertTrue(isQuickTap(durationMs = 200L, maxTravelPx = 4f, maxTravelThresholdPx = 35f))
        assertTrue(isQuickTap(durationMs = QUICK_TAP_MAX_DURATION_MS, maxTravelPx = 35f, maxTravelThresholdPx = 35f))
        // Hold-to-peek exceeds quick tap duration
        assertFalse(isQuickTap(durationMs = QUICK_TAP_MAX_DURATION_MS + 1L, maxTravelPx = 0f, maxTravelThresholdPx = 35f))
        // Drag-to-peel or muck exceeds travel slop
        assertFalse(isQuickTap(durationMs = 60L, maxTravelPx = 40f, maxTravelThresholdPx = 35f))
    }

    @Test
    fun doubleTapWindowAcceptsFastSecondTapAndRejectsSlow() {
        assertFalse(isDoubleTapWithinWindow(previousTapReleaseMs = 0L, currentTapReleaseMs = 100L))
        assertTrue(isDoubleTapWithinWindow(previousTapReleaseMs = 1000L, currentTapReleaseMs = 1220L))
        assertTrue(isDoubleTapWithinWindow(previousTapReleaseMs = 1000L, currentTapReleaseMs = 1000L + DOUBLE_TAP_MAX_INTERVAL_MS))
        assertFalse(isDoubleTapWithinWindow(previousTapReleaseMs = 1000L, currentTapReleaseMs = 1001L + DOUBLE_TAP_MAX_INTERVAL_MS))
    }

    @Test
    fun cardMuckFlickAcceptsBriskUpwardFlickAndRejectsSlowOrDiagonalPeek() {
        // Brisk upward flick commits fold
        assertTrue(
            isCardMuckFlick(
                dx = 15f,
                dy = -120f,
                upwardVelocityPxPerSec = 2600f,
                velocityThresholdPxPerSec = 2000f,
                minUpwardDistancePx = 80f,
            ),
        )
        // Slow upward drag does not count as flick
        assertFalse(
            isCardMuckFlick(
                dx = 0f,
                dy = -120f,
                upwardVelocityPxPerSec = 500f,
                velocityThresholdPxPerSec = 2000f,
                minUpwardDistancePx = 80f,
            ),
        )
        // Diagonal lateral corner peel must never accidentally flick-fold
        assertFalse(
            isCardMuckFlick(
                dx = 140f,
                dy = -100f,
                upwardVelocityPxPerSec = 2800f,
                velocityThresholdPxPerSec = 2000f,
                minUpwardDistancePx = 80f,
            ),
        )
    }

    @Test
    fun resolveHeroShowdownCardVisibilityHidesOnMuckAndRevealsOnShow() {
        // When user's Hide Hole Cards pref is disabled, Muck must keep Hero's cards face-up (dimmed)
        assertEquals(
            false to emptySet<Int>(),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = false,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.MUCK,
                decidedThisHand = true,
                hasWinningCombo = false,
                userHideHoleCardsPref = false,
                isRabbitHuntRevealed = false,
            ),
        )
        // When user's Hide Hole Cards pref is enabled and Rabbit Hunt is NOT revealed, Muck keeps cards face-down
        assertEquals(
            true to emptySet<Int>(),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = false,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.MUCK,
                decidedThisHand = true,
                hasWinningCombo = false,
                userHideHoleCardsPref = true,
                isRabbitHuntRevealed = false,
            ),
        )
        // During Rabbit Hunt, Hero's cards stay face-up even if Hide Hole Cards pref is enabled
        assertEquals(
            false to emptySet<Int>(),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = false,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.MUCK,
                decidedThisHand = true,
                hasWinningCombo = false,
                userHideHoleCardsPref = true,
                isRabbitHuntRevealed = true,
            ),
        )
        // Show Both reveals all cards even when hideByDefaultPref is true
        assertEquals(
            false to emptySet<Int>(),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = true,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.BOTH,
                decidedThisHand = true,
                hasWinningCombo = false,
            ),
        )
        // Show 1 reveals only index 0
        assertEquals(
            true to setOf(0),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = true,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.FIRST,
                decidedThisHand = true,
                hasWinningCombo = false,
            ),
        )
        // Show 2 reveals only index 1
        assertEquals(
            true to setOf(1),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = true,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.SECOND,
                decidedThisHand = true,
                hasWinningCombo = false,
            ),
        )
        // PLO4 Show 3 / Show 4 via ShowMask.CUSTOM reveals only the chosen card index
        assertEquals(
            true to setOf(2),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = true,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.CUSTOM,
                decidedThisHand = true,
                hasWinningCombo = false,
                showMuckCustomMask = 0b0100,
            ),
        )
        assertEquals(
            true to setOf(3),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = true,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.CUSTOM,
                decidedThisHand = true,
                hasWinningCombo = false,
                showMuckCustomMask = 0b1000,
            ),
        )
        // PLO5 Show 5th card via ShowMask.CUSTOM (bit 0b10000) reveals card index 4
        assertEquals(
            true to setOf(4),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = true,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.CUSTOM,
                decidedThisHand = true,
                hasWinningCombo = false,
                showMuckCustomMask = 0b10000,
            ),
        )
    }

    @Test
    fun orderHoleCardsKeepsPairsAndSuitsAdjacent() {
        val aS = com.example.clubpoker.proto.PokerCard(3 * 13 + 12)
        val aH = com.example.clubpoker.proto.PokerCard(2 * 13 + 12)
        val aD = com.example.clubpoker.proto.PokerCard(1 * 13 + 12)
        val aC = com.example.clubpoker.proto.PokerCard(0 * 13 + 12)
        val kS = com.example.clubpoker.proto.PokerCard(3 * 13 + 11)
        val kH = com.example.clubpoker.proto.PokerCard(2 * 13 + 11)
        val kD = com.example.clubpoker.proto.PokerCard(1 * 13 + 11)
        val qS = com.example.clubpoker.proto.PokerCard(3 * 13 + 10)
        val qH = com.example.clubpoker.proto.PokerCard(2 * 13 + 10)
        val nineD = com.example.clubpoker.proto.PokerCard(1 * 13 + 7)

        val singleSuited = orderHoleCardsForDisplay(listOf(aS, aH, qS, nineD))
        assertEquals(listOf(aH, aS, qS, nineD), singleSuited.map { it.card })
        assertEquals(listOf(1, 0, 2, 3), singleSuited.map { it.originalIndex })

        val doubleSuitedPair = orderHoleCardsForDisplay(listOf(aS, aH, kS, qH))
        assertEquals(listOf(kS, aS, aH, qH), doubleSuitedPair.map { it.card })

        val doubleSuitedTwoPair = orderHoleCardsForDisplay(listOf(aS, aH, kS, kH))
        assertEquals(listOf(aH, aS, kS, kH), doubleSuitedTwoPair.map { it.card })

        val singleSuitedTwoPair = orderHoleCardsForDisplay(listOf(aS, aC, kS, kD))
        assertEquals(listOf(aC, aS, kS, kD), singleSuitedTwoPair.map { it.card })

        val tripsSuited = orderHoleCardsForDisplay(listOf(aS, aH, aD, kS))
        assertEquals(listOf(aH, aD, aS, kS), tripsSuited.map { it.card })

        // Connected rundown stays in straight order even when single-suited: J♠ T♥ 9♦ 8♠
        val jS = com.example.clubpoker.proto.PokerCard(3 * 13 + 9)
        val tH = com.example.clubpoker.proto.PokerCard(2 * 13 + 8)
        val eightS = com.example.clubpoker.proto.PokerCard(3 * 13 + 6)
        val rundown = orderHoleCardsForDisplay(listOf(eightS, jS, nineD, tH))
        assertEquals(listOf(jS, tH, nineD, eightS), rundown.map { it.card })

        // Non-rundown double-suited unpaired groups by suit: A♠ 8♠ K♥ 4♥
        val fourH = com.example.clubpoker.proto.PokerCard(2 * 13 + 2)
        val dsUnpaired = orderHoleCardsForDisplay(listOf(aS, kH, eightS, fourH))
        assertEquals(listOf(aS, eightS, kH, fourH), dsUnpaired.map { it.card })

        // PLO5 5-card connected rundown stays in descending rank order: J♠ T♥ 9♦ 8♠ 7♣
        val sevenC = com.example.clubpoker.proto.PokerCard(0 * 13 + 5)
        val plo5Rundown = orderHoleCardsForDisplay(listOf(eightS, jS, sevenC, nineD, tH))
        assertEquals(listOf(jS, tH, nineD, eightS, sevenC), plo5Rundown.map { it.card })

        // PLO5 5-card paired double-suited keeps pair contiguous with adjacent suits: K♠ A♠ A♥ Q♥ 9♦
        val plo5Paired = orderHoleCardsForDisplay(listOf(aS, nineD, qH, aH, kS))
        assertEquals(listOf(kS, aS, aH, qH, nineD), plo5Paired.map { it.card })
    }

    @Test
    fun classifyFoldGestureDistinguishesButtonSlideAngledAndPowerWhip() {
        val btn = classifyFoldGesture(dxDp = 0f, dyDp = 0f, vxDpPerSec = 0f, vyDpPerSec = 0f, fromButton = true)
        assertEquals(FoldStyle.BUTTON_TAP, btn.style)
        assertEquals(0f, btn.angleNorm, 1e-4f)
        assertEquals(PokerCue.FOLD_MUCK, resolveFoldFeedbackCue(btn))

        val gentle = classifyFoldGesture(dxDp = 4f, dyDp = -95f, vxDpPerSec = 25f, vyDpPerSec = -280f)
        assertEquals(FoldStyle.GENTLE_SLIDE, gentle.style)
        assertEquals(PokerCue.FOLD_MUCK, resolveFoldFeedbackCue(gentle))

        val leftFlick = classifyFoldGesture(dxDp = -60f, dyDp = -100f, vxDpPerSec = -480f, vyDpPerSec = -900f)
        val rightFlick = classifyFoldGesture(dxDp = 60f, dyDp = -100f, vxDpPerSec = 480f, vyDpPerSec = -900f)
        assertEquals(FoldStyle.ANGLED_FLICK, leftFlick.style)
        assertEquals(FoldStyle.ANGLED_FLICK, rightFlick.style)
        assertTrue(leftFlick.angleNorm < -0.4f)
        assertTrue(rightFlick.angleNorm > 0.4f)

        val whip = classifyFoldGesture(dxDp = 85f, dyDp = -130f, vxDpPerSec = 980f, vyDpPerSec = -1850f)
        assertEquals(FoldStyle.POWER_WHIP, whip.style)
        assertEquals(PokerCue.FOLD_WHIP, resolveFoldFeedbackCue(whip))
        assertTrue(whip.exitDurationMs < gentle.exitDurationMs)
        assertTrue(whip.feltDurationMs < gentle.feltDurationMs)
    }

    @Test
    fun computeShowCashRebuyCtaCoversShowdownAndSittingOutWithoutTournamentOrAllIn() {
        assertTrue(
            computeShowCashRebuyCta(
                inTournamentMode = false,
                isQuickSeat = false,
                heroStack = 0L,
                heroStatus = com.example.clubpoker.proto.SeatStatus.ALL_IN,
                isHeroTurn = false,
                isPaused = false,
                tableTerminated = false,
                street = com.example.clubpoker.proto.Street.SHOWDOWN,
            ),
        )
        assertTrue(
            computeShowCashRebuyCta(
                inTournamentMode = false,
                isQuickSeat = false,
                heroStack = 0L,
                heroStatus = com.example.clubpoker.proto.SeatStatus.SITTING_OUT,
                isHeroTurn = false,
                isPaused = false,
                tableTerminated = false,
                street = com.example.clubpoker.proto.Street.FLOP,
            ),
        )
        assertFalse(
            computeShowCashRebuyCta(
                inTournamentMode = false,
                isQuickSeat = false,
                heroStack = 0L,
                heroStatus = com.example.clubpoker.proto.SeatStatus.ALL_IN,
                isHeroTurn = false,
                isPaused = false,
                tableTerminated = false,
                street = com.example.clubpoker.proto.Street.TURN,
            ),
        )
        assertFalse(
            computeShowCashRebuyCta(
                inTournamentMode = true,
                isQuickSeat = false,
                heroStack = 0L,
                heroStatus = com.example.clubpoker.proto.SeatStatus.SITTING_OUT,
                isHeroTurn = false,
                isPaused = false,
                tableTerminated = false,
                street = com.example.clubpoker.proto.Street.WAITING,
            ),
        )
        assertTrue(
            computeShowCashRebuyCta(
                inTournamentMode = false,
                isQuickSeat = true,
                heroStack = 0L,
                heroStatus = com.example.clubpoker.proto.SeatStatus.SITTING_OUT,
                isHeroTurn = false,
                isPaused = false,
                tableTerminated = false,
                street = com.example.clubpoker.proto.Street.SHOWDOWN,
            ),
        )
        assertFalse(
            computeShowCashRebuyCta(
                inTournamentMode = false,
                isQuickSeat = false,
                heroStack = 500L,
                heroStatus = com.example.clubpoker.proto.SeatStatus.SITTING_OUT,
                isHeroTurn = false,
                isPaused = false,
                tableTerminated = false,
                street = com.example.clubpoker.proto.Street.WAITING,
            ),
        )
        // Busted out and next hand dealt (backend reports ACTIVE with no hole cards)
        assertTrue(
            computeShowCashRebuyCta(
                inTournamentMode = false,
                isQuickSeat = true,
                heroStack = 0L,
                heroStatus = com.example.clubpoker.proto.SeatStatus.ACTIVE,
                isHeroTurn = false,
                isPaused = false,
                tableTerminated = false,
                street = com.example.clubpoker.proto.Street.PREFLOP,
                heroHasHoleCards = false,
            ),
        )
        // Live all-in runout still has hole cards -> must NOT show rebuy CTA
        assertFalse(
            computeShowCashRebuyCta(
                inTournamentMode = false,
                isQuickSeat = false,
                heroStack = 0L,
                heroStatus = com.example.clubpoker.proto.SeatStatus.ALL_IN,
                isHeroTurn = false,
                isPaused = false,
                tableTerminated = false,
                street = com.example.clubpoker.proto.Street.FLOP,
                heroHasHoleCards = true,
            ),
        )
    }

    @Test
    fun resolveQuickReloadAmountUsesLastBuyInClampedToTableLimits() {
        assertEquals(1200L, resolveQuickReloadAmount(lastBuyInAmount = 1200L, minBuyin = 400L, maxBuyin = 4000L, fallbackAmount = 2000L))
        assertEquals(400L, resolveQuickReloadAmount(lastBuyInAmount = 200L, minBuyin = 400L, maxBuyin = 4000L, fallbackAmount = 2000L))
        assertEquals(4000L, resolveQuickReloadAmount(lastBuyInAmount = 5000L, minBuyin = 400L, maxBuyin = 4000L, fallbackAmount = 2000L))
        assertEquals(2000L, resolveQuickReloadAmount(lastBuyInAmount = null, minBuyin = 400L, maxBuyin = 4000L, fallbackAmount = 2000L))
        assertEquals(2000L, resolveQuickReloadAmount(lastBuyInAmount = 0L, minBuyin = 400L, maxBuyin = 4000L, fallbackAmount = 2000L))
    }
}
