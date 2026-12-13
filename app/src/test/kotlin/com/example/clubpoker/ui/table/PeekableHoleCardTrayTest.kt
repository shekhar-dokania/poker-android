package com.example.clubpoker.ui.table

import com.example.clubpoker.data.GameplayDisplayPrefs
import com.example.clubpoker.proto.ShowMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeekableHoleCardTrayTest {

    @Test
    fun hideHoleCardsDefaultsToTrue() {
        assertTrue(GameplayDisplayPrefs().hideHoleCardsByDefault)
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
        // Muck must ALWAYS keep Hero's cards face-down (even if hideByDefaultPref is false)
        assertEquals(
            true to emptySet<Int>(),
            resolveHeroShowdownCardVisibility(
                hideByDefaultPref = false,
                heroAlreadyShown = false,
                showMuckChoice = ShowMask.MUCK,
                decidedThisHand = true,
                hasWinningCombo = false,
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
    }
}
