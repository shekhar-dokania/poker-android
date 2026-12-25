package com.example.clubpoker.ui.table

import androidx.compose.ui.graphics.Color
import com.example.clubpoker.data.GameplayDisplayPrefs
import com.example.clubpoker.data.TableControlMode
import com.example.clubpoker.data.canonicalShareBaseUrl
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.proto.PotView
import com.example.clubpoker.proto.PreActionKind
import com.example.clubpoker.proto.SeatStatus
import com.example.clubpoker.proto.SeatView
import com.example.clubpoker.proto.ServerEnvelope
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.Street
import com.example.clubpoker.proto.TableSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RealWorldActionTrayTest {

    @Test
    fun controlModeDefaultsToRealWorldAndRoundTrips() {
        assertEquals(TableControlMode.REAL_WORLD, GameplayDisplayPrefs().controlMode)
        assertEquals(TableControlMode.REAL_WORLD, TableControlMode.fromKey(null))
        assertEquals(TableControlMode.REAL_WORLD, TableControlMode.fromKey("real_world"))
        assertEquals(TableControlMode.MOBILE_BUTTONS, TableControlMode.fromKey("mobile_buttons"))
    }

    @Test
    fun chipTossThresholdRequiresUpwardDragPastLine() {
        assertFalse(isChipTossCommitted(0f, 120f))
        assertFalse(isChipTossCommitted(40f, 120f)) // downward
        assertFalse(isChipTossCommitted(-119f, 120f)) // pulled back before line
        assertTrue(isChipTossCommitted(-120f, 120f))
        assertTrue(isChipTossCommitted(-180f, 120f))
        assertFalse(isChipTossCommitted(-180f, 0f))
    }

    @Test
    fun cardMuckThresholdRequiresFarUpwardDrag() {
        assertFalse(isCardMuckCommitted(0f, 260f))
        assertFalse(isCardMuckCommitted(-150f, 260f)) // light peek must never fold
        assertTrue(isCardMuckCommitted(-260f, 260f))
        assertTrue(isCardMuckCommitted(-320f, 260f))
    }

    @Test
    fun computeBlindSeatsHandlesHeadsUpAndMultiWay() {
        // Heads-Up: Dealer posts SB, other player posts BB
        assertEquals(0 to 3, computeBlindSeats(dealerSeat = 0, activeSeatIndices = listOf(3, 0)))
        assertEquals(3 to 0, computeBlindSeats(dealerSeat = 3, activeSeatIndices = listOf(3, 0)))
        // 3+ players: next clockwise is SB, following is BB
        assertEquals(2 to 5, computeBlindSeats(dealerSeat = 0, activeSeatIndices = listOf(0, 2, 5)))
        assertEquals(0 to 2, computeBlindSeats(dealerSeat = 5, activeSeatIndices = listOf(0, 2, 5)))
        // < 2 players: no blinds
        assertEquals(null to null, computeBlindSeats(dealerSeat = 0, activeSeatIndices = listOf(0)))
    }

    @Test
    fun computeRealWorldChipSpecTransitionsBetweenBetCallRaiseAndAllIn() {
        // Postflop free to check, currentBet == 0 -> Bet
        val bet = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 0L,
            heroStack = 1000L,
            selectedRaise = 60L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
        )
        assertNotNull(bet)
        assertEquals("Bet", bet!!.title)
        assertEquals(ActionKind.BET, bet.actionKind)
        assertEquals(60L, bet.commitAmount)

        // Preflop Big Blind facing a limp (toCall == 0, currentBet == 20) -> MUST use RAISE_TO!
        val bbLimpRaise = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 20L,
            heroStack = 980L,
            selectedRaise = 60L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
        )
        assertNotNull(bbLimpRaise)
        assertEquals("Raise", bbLimpRaise!!.title)
        assertEquals(ActionKind.RAISE_TO, bbLimpRaise.actionKind)
        assertEquals(60L, bbLimpRaise.commitAmount)

        // Free to check, cannot raise -> null (double-tap cards to check only)
        val noChip = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 0L,
            heroStack = 0L,
            selectedRaise = 0L,
            maxTotal = 0L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = false,
            displayInBigBlinds = false,
        )
        assertNull(noChip)

        // Facing a bet with raiseMode = false -> Call
        val call = computeRealWorldChipSpec(
            toCall = 60L,
            currentBet = 60L,
            heroStack = 1000L,
            selectedRaise = 120L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = false,
            canRaise = true,
            displayInBigBlinds = false,
        )
        assertNotNull(call)
        assertEquals("Call", call!!.title)
        assertEquals(ActionKind.CALL, call.actionKind)
        assertEquals(60L, call.commitAmount)

        // Facing a bet with raiseMode = true -> Raise
        val raise = computeRealWorldChipSpec(
            toCall = 60L,
            currentBet = 60L,
            heroStack = 1000L,
            selectedRaise = 180L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
        )
        assertNotNull(raise)
        assertEquals("Raise", raise!!.title)
        assertEquals(ActionKind.RAISE_TO, raise.actionKind)
        assertEquals(180L, raise.commitAmount)

        // Facing a bet with selectedRaise == maxTotal -> All-In
        val allIn = computeRealWorldChipSpec(
            toCall = 60L,
            currentBet = 60L,
            heroStack = 1000L,
            selectedRaise = 1000L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
        )
        assertNotNull(allIn)
        assertEquals("All-In", allIn!!.title)
        assertEquals(ActionKind.ALL_IN, allIn.actionKind)
        assertEquals(1000L, allIn.commitAmount)
    }

    @Test
    fun radialArcFractionMapsTopAnglesAndIgnoresBottom() {
        assertEquals(0f, computeArcFractionFromAngle(RADIAL_ARC_START_DEG)!!, 1e-4f)
        assertEquals(0.5f, computeArcFractionFromAngle(270f)!!, 1e-4f)
        assertEquals(1f, computeArcFractionFromAngle(RADIAL_ARC_START_DEG + RADIAL_ARC_SWEEP_DEG)!!, 1e-4f)
        assertNull(computeArcFractionFromAngle(90f)) // bottom rim is wedges, not slider
    }

    @Test
    fun radialWedgeIndexMapsBottomArcLeftToRight() {
        // Leftmost bottom wedge is near 145°, rightmost near 35°
        assertEquals(0, computeRadialWedgeIndex(140f, 4))
        assertEquals(1, computeRadialWedgeIndex(105f, 4))
        assertEquals(2, computeRadialWedgeIndex(75f, 4))
        assertEquals(3, computeRadialWedgeIndex(40f, 4))
        assertEquals(-1, computeRadialWedgeIndex(270f, 4)) // top arc is not a wedge
    }

    @Test
    fun buildRadialPresetWedgesIncludesCallWhenFacingBet() {
        val presets = listOf(
            BetSizingPreset("⅓ Pot", 80L),
            BetSizingPreset("½ Pot", 120L),
            BetSizingPreset("Pot", 200L),
            BetSizingPreset("All-In", 1000L),
        )
        val facing = buildRadialPresetWedges(toCall = 60L, presets = presets)
        assertEquals(4, facing.size)
        assertTrue(facing.first().isCall)
        assertEquals(listOf("Call", "1/2", "Pot", "All"), facing.map { it.label })

        val free = buildRadialPresetWedges(toCall = 0L, presets = presets)
        assertEquals(4, free.size)
        assertFalse(free.first().isCall)
        assertEquals(listOf("1/3", "1/2", "Pot", "All"), free.map { it.label })

        val nlhPostflopFacing = listOf(
            BetSizingPreset("Min", 200L),
            BetSizingPreset("3x", 300L),
            BetSizingPreset("Pot", 500L),
            BetSizingPreset("All-In", 2000L),
        )
        assertEquals(
            listOf("Call", "Min", "3x", "All"),
            buildRadialPresetWedges(toCall = 100L, presets = nlhPostflopFacing).map { it.label },
        )

        val ploFacing = listOf(
            BetSizingPreset("Min", 40L),
            BetSizingPreset("1/2", 45L),
            BetSizingPreset("3/4", 57L),
            BetSizingPreset("Pot", 70L),
        )
        assertEquals(
            listOf("Call", "1/2", "3/4", "Pot"),
            buildRadialPresetWedges(toCall = 20L, presets = ploFacing).map { it.label },
        )

        val postflop5 = listOf(
            BetSizingPreset("1/3", 80L),
            BetSizingPreset("1/2", 120L),
            BetSizingPreset("3/4", 160L),
            BetSizingPreset("Pot", 200L),
            BetSizingPreset("All-In", 1000L),
        )
        assertEquals(
            listOf("1/2", "3/4", "Pot", "All"),
            buildRadialPresetWedges(toCall = 0L, presets = postflop5).map { it.label },
        )
    }

    @Test
    fun clampWheelNormalizedPosConfinesRestingWheelToActionFelt() {
        assertEquals(0f to 0f, clampWheelNormalizedPos(-0.4f, -0.2f))
        assertEquals(1f to 1f, clampWheelNormalizedPos(1.5f, 2.0f))
        assertEquals(0.35f to 0.65f, clampWheelNormalizedPos(0.35f, 0.65f))
    }

    @Test
    fun wheelBetDraggedOntoTableOnlyTriggersAboveDivider() {
        assertFalse(isWheelBetDraggedOntoTable(wheelCenterY = 520f, dividerY = 450f))
        assertFalse(isWheelBetDraggedOntoTable(wheelCenterY = 450f, dividerY = 450f))
        assertTrue(isWheelBetDraggedOntoTable(wheelCenterY = 449f, dividerY = 450f))
        assertTrue(isWheelBetDraggedOntoTable(wheelCenterY = 380f, dividerY = 450f))
    }

    @Test
    fun upwardFlickCommitAcceptsQuickUpwardFlickAndRejectsSidewaysMove() {
        assertTrue(
            isUpwardFlickCommit(
                dx = 20f,
                dy = -90f,
                upwardVelocityPxPerSec = 2400f,
                velocityThresholdPxPerSec = 1800f,
                minUpwardDistancePx = 60f,
            ),
        )
        // Sideways reposition must not fire bet
        assertFalse(
            isUpwardFlickCommit(
                dx = 180f,
                dy = -70f,
                upwardVelocityPxPerSec = 2400f,
                velocityThresholdPxPerSec = 1800f,
                minUpwardDistancePx = 60f,
            ),
        )
        // Slow nudge must not fire bet
        assertFalse(
            isUpwardFlickCommit(
                dx = 0f,
                dy = -90f,
                upwardVelocityPxPerSec = 600f,
                velocityThresholdPxPerSec = 1800f,
                minUpwardDistancePx = 60f,
            ),
        )
    }

    @Test
    fun feltMatCardSizeExpandsFullAreaAndSqueezesForPrompts() {
        val (fullW, fullH) = computeFeltMatCardSize(
            matWidthDp = 384f,
            matHeightDp = 310f,
            cardCount = 2,
            hasContextualPrompt = false,
        )
        val (squeezedW, squeezedH) = computeFeltMatCardSize(
            matWidthDp = 384f,
            matHeightDp = 310f,
            cardCount = 2,
            hasContextualPrompt = true,
        )
        assertTrue("Full-area NLH cards should be tall ($fullH)", fullH >= 200f)
        assertTrue("Full-area NLH cards should be wide ($fullW)", fullW >= 140f)
        assertTrue("Prompt mode should squeeze height ($squeezedH < $fullH)", squeezedH < fullH)
        assertTrue("Prompt mode should squeeze width ($squeezedW < $fullW)", squeezedW < fullW)

        val (ploFullW, ploFullH) = computeFeltMatCardSize(
            matWidthDp = 384f,
            matHeightDp = 310f,
            cardCount = 4,
            hasContextualPrompt = false,
        )
        assertTrue("PLO4 4 cards fit comfortably across width ($ploFullW)", ploFullW * 3.82f <= 384f)
        assertTrue("PLO4 cards use vertical space generously ($ploFullH)", ploFullH >= 160f)

        val (_, ploPromptH) = computeFeltMatCardSize(
            matWidthDp = 384f,
            matHeightDp = 310f,
            cardCount = 4,
            hasContextualPrompt = true,
        )
        assertTrue("PLO4 squeezes for contextual prompts ($ploPromptH < $ploFullH)", ploPromptH < ploFullH)

        // PLO5 (5 cards) on narrow 360dp phone fits without horizontal clipping and squeezes for prompts
        val (plo5NarrowW, plo5NarrowH) = computeFeltMatCardSize(
            matWidthDp = 360f,
            matHeightDp = 280f,
            cardCount = 5,
            hasContextualPrompt = false,
        )
        assertTrue("PLO5 5 cards fit across 360dp width ($plo5NarrowW)", plo5NarrowW * 4.45f <= 360f)
        assertTrue("PLO5 card width stays readable >= 52dp ($plo5NarrowW)", plo5NarrowW >= 52f)
        val (_, plo5PromptH) = computeFeltMatCardSize(
            matWidthDp = 360f,
            matHeightDp = 280f,
            cardCount = 5,
            hasContextualPrompt = true,
        )
        assertTrue("PLO5 squeezes for contextual prompts ($plo5PromptH < $plo5NarrowH)", plo5PromptH < plo5NarrowH)
    }

    @Test
    fun pausedOrTerminatedClearsFinishedHandButPreservesInProgressHand() {
        val sampleSeat = SeatView(
            seat = 0,
            userId = 1L,
            displayName = "Hero",
            stack = 1000L,
            streetBet = 60L,
            status = SeatStatus.FOLDED,
            holeCards = listOf(PokerCard(0), PokerCard(1)),
            holeCardCount = 2,
        )
        val finishedPaused = TableUiState(
            isPaused = true,
            street = Street.SHOWDOWN,
            boardA = listOf(PokerCard(10), PokerCard(11), PokerCard(12)),
            pots = listOf(PotView(amount = 200L)),
            rabbitHuntAvailable = true,
            lastActionBanner = "Alice won 200",
            seats = listOf(sampleSeat),
        )
        val cleaned = TableStateReducer.clearFinishedHandIfPausedOrTerminated(finishedPaused)
        assertEquals(Street.WAITING, cleaned.street)
        assertTrue(cleaned.boardA.isEmpty())
        assertTrue(cleaned.pots.isEmpty())
        assertFalse(cleaned.rabbitHuntAvailable)
        assertNull(cleaned.lastActionBanner)
        assertTrue(cleaned.seats.first().holeCards.isEmpty())
        assertEquals(0, cleaned.seats.first().holeCardCount)
        assertEquals(0L, cleaned.seats.first().streetBet)
        assertEquals(SeatStatus.ACTIVE, cleaned.seats.first().status)

        // Mid-hand pause must preserve the active hand
        val midHandPaused = finishedPaused.copy(street = Street.FLOP)
        val preserved = TableStateReducer.clearFinishedHandIfPausedOrTerminated(midHandPaused)
        assertEquals(Street.FLOP, preserved.street)
        assertEquals(3, preserved.boardA.size)
        assertEquals(2, preserved.seats.first().holeCards.size)
    }

    @Test
    fun straddleSnapshotHydratesFlagsAndClearsStraddlingOnPause() {
        val snap = TableSnapshot(
            tableId = "99",
            tableName = "Straddle Table",
            maxSeats = 6,
            smallBlind = 10L,
            bigBlind = 20L,
            street = Street.PREFLOP,
            currentBet = 40L,
            minRaiseTo = 80L,
            allowUtgStraddle = true,
            allowMississippiStraddle = false,
            viewerStraddleOptIn = true,
            seats = listOf(
                SeatView(seat = 2, userId = 7L, displayName = "UTG", stack = 960L, streetBet = 40L, status = SeatStatus.ACTIVE, isStraddling = true),
            ),
        )
        val reduced = TableStateReducer.reduce(
            TableUiState(heroUserId = 7L),
            ServerEnvelope(serverSeq = 1L, serverTimeMs = 1000L, payload = ServerPayload.Snapshot(snap)),
        )
        assertTrue(reduced.straddleEnabled)
        assertTrue(reduced.allowUtgStraddle)
        assertFalse(reduced.allowMississippiStraddle)
        assertTrue(reduced.heroStraddleOptIn)
        assertTrue(reduced.seats[2].isStraddling)

        val cleaned = TableStateReducer.clearFinishedHandIfPausedOrTerminated(
            reduced.copy(isPaused = true, street = Street.SHOWDOWN),
        )
        assertFalse(cleaned.seats[2].isStraddling)
    }

    @Test
    fun pokerBetChipColorMatchesCanonicalDenominationTiers() {
        assertEquals(Color(0xFF1E6BB8), pokerBetChipColor(amount = 20L, bigBlind = 20L))
        assertEquals(Color(0xFF1E6BB8), pokerBetChipColor(amount = 59L, bigBlind = 20L))
        assertEquals(Color(0xFFC62828), pokerBetChipColor(amount = 60L, bigBlind = 20L))
        assertEquals(Color(0xFFC62828), pokerBetChipColor(amount = 199L, bigBlind = 20L))
        assertEquals(Color(0xFFD99B26), pokerBetChipColor(amount = 200L, bigBlind = 20L))

        val midSpec = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 0L,
            heroStack = 1000L,
            selectedRaise = 60L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
        )
        assertEquals(Color(0xFFC62828), midSpec?.chipColor)

        val bigSpec = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 0L,
            heroStack = 1000L,
            selectedRaise = 240L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
        )
        assertEquals(Color(0xFFD99B26), bigSpec?.chipColor)
    }

    @Test
    fun preActionCasinoChipPaletteMatchesCanonicalDenominationTiers() {
        val tiers = listOf(
            Color(0xFF1E6BB8),
            Color(0xFFC62828),
            Color(0xFFD99B26),
        )
        tiers.forEach { tierColor ->
            val unarmed = preActionCasinoChipPalette(tierColor, isArmed = false)
            val armed = preActionCasinoChipPalette(tierColor, isArmed = true)
            assertEquals(tierColor, unarmed.bodyColors[1])
            assertEquals(tierColor, armed.bodyColors[1])
            assertEquals(3, unarmed.bodyColors.size)
            assertEquals(3, armed.bodyColors.size)
            assertEquals(3, unarmed.medallionColors.size)
            assertEquals(3, armed.medallionColors.size)
            assertNotEquals(unarmed.medallionColors, armed.medallionColors)
        }
    }

    @Test
    fun canFoldAndCanDragToFoldRemainTrueEvenWhenToCallIsZeroOrStaleSitOut() {
        assertTrue(computeCanFold(isHeroTurn = true, heroStatus = SeatStatus.ACTIVE, pendingAction = false))
        assertTrue(computeCanDragToFold(isHeroTurn = true, heroStatus = SeatStatus.ACTIVE, pendingAction = false))
        // Bug 2 defense-in-depth: active in hand on Hero's turn must allow Fold even if snapshot status was SITTING_OUT
        assertTrue(computeCanFold(isHeroTurn = true, heroStatus = SeatStatus.SITTING_OUT, pendingAction = false))
        assertTrue(computeCanDragToFold(isHeroTurn = true, heroStatus = SeatStatus.SITTING_OUT, pendingAction = false))

        assertFalse(computeCanFold(isHeroTurn = false, heroStatus = SeatStatus.ACTIVE, pendingAction = false))
        assertFalse(computeCanDragToFold(isHeroTurn = true, heroStatus = SeatStatus.FOLDED, pendingAction = false))
        assertFalse(computeCanDragToFold(isHeroTurn = true, heroStatus = SeatStatus.ALL_IN, pendingAction = false))
        assertFalse(computeCanFold(isHeroTurn = true, heroStatus = SeatStatus.FOLDED, pendingAction = false))
        assertFalse(computeCanFold(isHeroTurn = true, heroStatus = SeatStatus.ALL_IN, pendingAction = false))
        assertFalse(computeCanDragToFold(isHeroTurn = true, heroStatus = SeatStatus.ACTIVE, pendingAction = true))
    }

    @Test
    fun computeCanRaiseReturnsFalseWhenAllOpponentsAreAllInOrInactive() {
        val hero = SeatView(seat = 0, stack = 1000L, streetBet = 0L, status = SeatStatus.ACTIVE, holeCardCount = 2)
        val oppAllIn = SeatView(seat = 1, stack = 0L, streetBet = 500L, status = SeatStatus.ALL_IN, holeCardCount = 2)
        val oppAllIn2 = SeatView(seat = 2, stack = 0L, streetBet = 500L, status = SeatStatus.ALL_IN, holeCardCount = 2)
        val oppActive = SeatView(seat = 2, stack = 700L, streetBet = 500L, status = SeatStatus.ACTIVE, holeCardCount = 2)
        val oppFoldedWithChips = SeatView(seat = 3, stack = 1200L, streetBet = 0L, status = SeatStatus.FOLDED, holeCardCount = 0)
        val oppSittingOutWithChips = SeatView(seat = 4, stack = 900L, streetBet = 0L, status = SeatStatus.SITTING_OUT, holeCardCount = 0)
        val oppEmpty = SeatView(seat = 5, stack = 0L, status = SeatStatus.EMPTY)

        // Heads-up opponent all-in -> false
        assertFalse(computeCanRaise(maxTotal = 1000L, currentBet = 500L, heroSeat = 0, seats = listOf(hero, oppAllIn)))

        // 3-way: 1 all-in + 1 active opponent with chips -> true
        assertTrue(computeCanRaise(maxTotal = 1000L, currentBet = 500L, heroSeat = 0, seats = listOf(hero, oppAllIn, oppActive)))

        // 3-way: 2 all-in -> false
        assertFalse(computeCanRaise(maxTotal = 1000L, currentBet = 500L, heroSeat = 0, seats = listOf(hero, oppAllIn, oppAllIn2)))

        // Folded / sitting out / empty seats with chips -> false
        assertFalse(
            computeCanRaise(
                maxTotal = 1000L,
                currentBet = 500L,
                heroSeat = 0,
                seats = listOf(hero, oppAllIn, oppFoldedWithChips, oppSittingOutWithChips, oppEmpty),
            ),
        )

        // Hero cannot exceed currentBet -> false even with active opponent
        assertFalse(computeCanRaise(maxTotal = 500L, currentBet = 500L, heroSeat = 0, seats = listOf(hero, oppActive)))
    }

    @Test
    fun nonOverlappingCardsLayoutNeverCollidesWithRadialWheelAcrossAllWidthsAndNormX() {
        val widths = listOf(360f, 375f, 393f, 430f)
        val playHeights = listOf(92f, 140f, 200f)
        for (w in widths) {
            for (h in playHeights) {
                for (cardCount in listOf(2, 4, 5)) {
                    val hiddenWheelSize = computeRadialWheelSizeDp(w, h, cardCount, avoidWheelOverlap = false)
                    val wheelSize = computeRadialWheelSizeDp(w, h, cardCount, avoidWheelOverlap = true)
                    assertTrue("Hidden wheel overflows playHeight $h on ${w}x$h (count=$cardCount)", hiddenWheelSize + 8f <= h + 0.01f)
                    assertTrue("Wheel overflows playHeight $h on ${w}x$h (count=$cardCount)", wheelSize + 8f <= h + 0.01f)
                    val minWheelX = 8f
                    val maxWheelX = (w - wheelSize - 8f).coerceAtLeast(minWheelX)
                    for (step in 0..20) {
                        val normX = step / 20f
                        val wheelLeft = minWheelX + normX * (maxWheelX - minWheelX)
                        val wheelRight = wheelLeft + wheelSize
                        val activeHidden = computeNonOverlappingCardsLayout(
                            matWidthDp = w,
                            playHeightDp = h,
                            cardCount = cardCount,
                            hasContextualPrompt = h < 120f,
                            wheelVisible = true,
                            wheelLeftDp = wheelLeft,
                            wheelSizeDp = hiddenWheelSize,
                            avoidWheelOverlap = false,
                        )
                        val activeLayout = computeNonOverlappingCardsLayout(
                            matWidthDp = w,
                            playHeightDp = h,
                            cardCount = cardCount,
                            hasContextualPrompt = h < 120f,
                            wheelVisible = true,
                            wheelLeftDp = wheelLeft,
                            wheelSizeDp = wheelSize,
                            avoidWheelOverlap = true,
                        )
                        val idleLayout = computeNonOverlappingCardsLayout(
                            matWidthDp = w,
                            playHeightDp = h,
                            cardCount = cardCount,
                            hasContextualPrompt = h < 120f,
                            wheelVisible = false,
                            wheelLeftDp = wheelLeft,
                            wheelSizeDp = hiddenWheelSize,
                            avoidWheelOverlap = false,
                        )
                        assertEquals(idleLayout, activeHidden)
                        assertEquals(0f, idleLayout.centerOffsetXDp, 0.01f)

                        val cardsCenter = w / 2f + activeLayout.centerOffsetXDp
                        val cardsLeft = cardsCenter - activeLayout.totalWidthDp / 2f
                        val cardsRight = cardsCenter + activeLayout.totalWidthDp / 2f

                        assertTrue(
                            "Cards height ${activeLayout.cardHeightDp} exceeded playHeight $h on ${w}x$h",
                            activeLayout.cardHeightDp <= h,
                        )
                        assertTrue(
                            "Cards left $cardsLeft clipped < 7.9 on ${w}x$h normX=$normX (count=$cardCount)",
                            cardsLeft >= 7.9f,
                        )
                        assertTrue(
                            "Cards right $cardsRight clipped > ${w - 7.9f} on ${w}x$h normX=$normX (count=$cardCount)",
                            cardsRight <= w - 7.9f,
                        )
                        val noOverlap = cardsRight <= wheelLeft + 0.5f || cardsLeft >= wheelRight - 0.5f
                        assertTrue(
                            "Cards [$cardsLeft, $cardsRight] overlap wheel [$wheelLeft, $wheelRight] on ${w}x$h normX=$normX (count=$cardCount)",
                            noOverlap,
                        )
                    }
                }
            }
        }
        val phoneWheel = computeRadialWheelSizeDp(393f, 200f, 2, avoidWheelOverlap = true)
        assertTrue("Expected compact floating wheel >= 165dp on 393x200, got $phoneWheel", phoneWheel >= 165f)
        assertTrue("Expected floating wheel <= 176dp on 393x200, got $phoneWheel", phoneWheel <= 176f)
        val hiddenRoomyLayout = computeNonOverlappingCardsLayout(
            matWidthDp = 393f,
            playHeightDp = 210f,
            cardCount = 2,
            hasContextualPrompt = false,
            wheelVisible = true,
            wheelLeftDp = 8f + 0.04f * (393f - phoneWheel - 16f),
            wheelSizeDp = phoneWheel,
            avoidWheelOverlap = false,
        )
        assertTrue("Expected full-size centered 2-card width >= 120dp when hidden, got ${hiddenRoomyLayout.cardWidthDp}", hiddenRoomyLayout.cardWidthDp >= 120f)

        val roomyLayout = computeNonOverlappingCardsLayout(
            matWidthDp = 393f,
            playHeightDp = 210f,
            cardCount = 2,
            hasContextualPrompt = false,
            wheelVisible = true,
            wheelLeftDp = 8f + 0.04f * (393f - phoneWheel - 16f),
            wheelSizeDp = phoneWheel,
            avoidWheelOverlap = true,
        )
        assertTrue("Expected crisp 2-card NLH width >= 90dp beside wheel, got ${roomyLayout.cardWidthDp}", roomyLayout.cardWidthDp >= 90f)

        val ploWheel = computeRadialWheelSizeDp(393f, 210f, 4, avoidWheelOverlap = true)
        assertTrue("Expected PLO4 floating wheel >= 158dp on 393x210, got $ploWheel", ploWheel >= 158f)
        val roomyPloLayout = computeNonOverlappingCardsLayout(
            matWidthDp = 393f,
            playHeightDp = 210f,
            cardCount = 4,
            hasContextualPrompt = false,
            wheelVisible = true,
            wheelLeftDp = 8f + 0.04f * (393f - ploWheel - 16f),
            wheelSizeDp = ploWheel,
            avoidWheelOverlap = true,
        )
        assertTrue("Expected readable 4-card PLO4 width >= 64dp beside wheel, got ${roomyPloLayout.cardWidthDp}", roomyPloLayout.cardWidthDp >= 64f)
        assertTrue(
            "Expected exposed PLO4 card index strip >= 40dp, got ${roomyPloLayout.cardWidthDp + roomyPloLayout.cardSpacingDp}",
            roomyPloLayout.cardWidthDp + roomyPloLayout.cardSpacingDp >= 40f,
        )

        val ploLayout = computeNonOverlappingCardsLayout(
            matWidthDp = 393f,
            playHeightDp = 130f,
            cardCount = 4,
            hasContextualPrompt = true,
            wheelVisible = false,
            wheelLeftDp = 8f,
            wheelSizeDp = phoneWheel,
        )
        assertTrue("Expected positive spacing for 4-card PLO4, got ${ploLayout.cardSpacingDp}", ploLayout.cardSpacingDp > 0f)
        assertTrue("Expected PLO4 cards to fit inside 130dp play height, got ${ploLayout.cardHeightDp}", ploLayout.cardHeightDp <= 112f)
    }

    @Test
    fun wheelFadeAlphaFadesSmoothlyOnPeekAndFold() {
        assertEquals(1f, computeWheelFadeAlpha(peekProgress = 0f, isFolding = false), 1e-4f)
        assertEquals(1f, computeWheelFadeAlpha(peekProgress = 0.05f, isFolding = false), 1e-4f)
        assertEquals(0.5f, computeWheelFadeAlpha(peekProgress = 0.30f, isFolding = false), 1e-4f)
        assertEquals(0f, computeWheelFadeAlpha(peekProgress = 0.55f, isFolding = false), 1e-4f)
        assertEquals(0f, computeWheelFadeAlpha(peekProgress = 0.88f, isFolding = false), 1e-4f)
        assertEquals(0f, computeWheelFadeAlpha(peekProgress = 0f, isFolding = true), 1e-4f)
    }

    @Test
    fun activeCardPeekInteractionOnlyFadesWheelWhenHoldingFaceDownCards() {
        // Face-up hole cards must never hide the betting wheel
        val faceUpNotHolding = computeActiveCardPeekInteraction(
            hideByDefault = false,
            isHoldingPeek = false,
            peekProgress = 1f,
        )
        assertEquals(0f, faceUpNotHolding, 1e-4f)
        assertEquals(1f, computeWheelFadeAlpha(peekProgress = faceUpNotHolding, isFolding = false), 1e-4f)

        val faceUpHolding = computeActiveCardPeekInteraction(
            hideByDefault = false,
            isHoldingPeek = true,
            peekProgress = 1f,
        )
        assertEquals(0f, faceUpHolding, 1e-4f)
        assertEquals(1f, computeWheelFadeAlpha(peekProgress = faceUpHolding, isFolding = false), 1e-4f)

        // Released face-down cards must not keep the wheel faded
        val releasedFaceDown = computeActiveCardPeekInteraction(
            hideByDefault = true,
            isHoldingPeek = false,
            peekProgress = 0.88f,
        )
        assertEquals(0f, releasedFaceDown, 1e-4f)
        assertEquals(1f, computeWheelFadeAlpha(peekProgress = releasedFaceDown, isFolding = false), 1e-4f)

        // Actively holding face-down cards fades out the wheel
        val activelyHolding = computeActiveCardPeekInteraction(
            hideByDefault = true,
            isHoldingPeek = true,
            peekProgress = 0.88f,
        )
        assertEquals(0.88f, activelyHolding, 1e-4f)
        assertEquals(0f, computeWheelFadeAlpha(peekProgress = activelyHolding, isFolding = false), 1e-4f)

        // Dragging to fold still fades the wheel out even when cards are face up
        assertEquals(0f, computeWheelFadeAlpha(peekProgress = faceUpNotHolding, isFolding = true), 1e-4f)
    }

    @Test
    fun countdownFormattingAndRealFeltWhisperTextCoverAllStates() {
        assertEquals(0, formatCountdownSeconds(0))
        assertEquals(0, formatCountdownSeconds(-500))
        assertEquals(1, formatCountdownSeconds(1))
        assertEquals(1, formatCountdownSeconds(250))
        assertEquals(2, formatCountdownSeconds(1001))

        assertEquals(
            "Double-tap to check • Wheel ↑ Bet • Cards ↑ Fold",
            computeRealFeltWhisperText(
                isHeroTurn = true,
                toCall = 0L,
                hasCards = true,
                postHandRemainingMs = 0,
                street = Street.FLOP,
                isPaused = false,
                tableTerminated = false,
                heroSeated = true,
                actingPlayerName = "Hero",
                seatedCount = 2,
            ),
        )
        assertEquals(
            "Wheel ↑ Call/Raise • Cards ↑ Fold",
            computeRealFeltWhisperText(
                isHeroTurn = true,
                toCall = 40L,
                hasCards = true,
                postHandRemainingMs = 0,
                street = Street.FLOP,
                isPaused = false,
                tableTerminated = false,
                heroSeated = true,
                actingPlayerName = "Hero",
                seatedCount = 2,
            ),
        )
        assertEquals(
            "Double-tap: Auto-Check • Cards ↑: Fold",
            computeRealFeltWhisperText(
                isHeroTurn = false,
                toCall = 0L,
                hasCards = true,
                postHandRemainingMs = 0,
                street = Street.FLOP,
                isPaused = false,
                tableTerminated = false,
                heroSeated = true,
                actingPlayerName = "Villain",
                seatedCount = 2,
            ),
        )
        assertEquals(
            "Next hand in 4s",
            computeRealFeltWhisperText(
                isHeroTurn = false,
                toCall = 0L,
                hasCards = false,
                postHandRemainingMs = 3_250,
                street = Street.SHOWDOWN,
                isPaused = false,
                tableTerminated = false,
                heroSeated = true,
                actingPlayerName = null,
                seatedCount = 2,
            ),
        )
    }

    @Test
    fun continuousArcDragFractionClampsOverflowEndsSmoothly() {
        assertEquals(0f, computeContinuousArcDragFraction(205f), 1e-4f)
        assertEquals(0.5f, computeContinuousArcDragFraction(270f), 1e-4f)
        assertEquals(1f, computeContinuousArcDragFraction(335f), 1e-4f)
        // Left overflow clamps to 0f (min raise)
        assertEquals(0f, computeContinuousArcDragFraction(180f), 1e-4f)
        assertEquals(0f, computeContinuousArcDragFraction(120f), 1e-4f)
        assertEquals(0f, computeContinuousArcDragFraction(90f), 1e-4f)
        // Right overflow clamps to 1f (max/all-in)
        assertEquals(1f, computeContinuousArcDragFraction(350f), 1e-4f)
        assertEquals(1f, computeContinuousArcDragFraction(-10f), 1e-4f)
        assertEquals(1f, computeContinuousArcDragFraction(0f), 1e-4f)
        assertEquals(1f, computeContinuousArcDragFraction(45f), 1e-4f)
        assertEquals(1f, computeContinuousArcDragFraction(89.9f), 1e-4f)
    }

    @Test
    fun timebankChipLabelsRoeHeaderAndShareMessageFormatCorrectly() {
        assertEquals(
            "+TB 30s ×3",
            formatTimebankActionChipLabel(timebankChipMs = 30_000, timebankRemainingMs = 90_000, timebankChips = 3),
        )
        assertEquals(
            "+TB 15s ×1",
            formatTimebankActionChipLabel(timebankChipMs = 0, timebankRemainingMs = 15_000, timebankChips = 1),
        )
        assertEquals("TB ×3", formatSeatTimebankChipBadge(3))
        assertNull(formatSeatTimebankChipBadge(0))

        assertEquals("ROE • NLH", formatTableHeaderVariant(isRoe = true, variant = GameVariant.NLH))
        assertEquals("ROE • PLO4", formatTableHeaderVariant(isRoe = true, variant = GameVariant.PLO4))
        assertEquals("NLH", formatTableHeaderVariant(isRoe = false, variant = GameVariant.NLH))
        assertEquals("PLO4", formatTableHeaderVariant(isRoe = false, variant = GameVariant.PLO4))
        assertEquals("PLO5", formatTableHeaderVariant(isRoe = false, variant = GameVariant.PLO5))
        assertEquals("5-Card Omaha", com.example.clubpoker.data.formatReadableVariantName("PLO5"))
        assertEquals("PLO5", com.example.clubpoker.data.formatTournamentVariantLabel("Plo5"))

        assertEquals(
            "Join my Ace Kicker table: https://acekicker.app/t/XYZ789",
            formatShareTableMessage("https://api.acekicker.app/", "XYZ789"),
        )
        assertEquals(
            "Join my Ace Kicker table: https://staging.acekicker.app/t/ABC123",
            formatShareTableMessage("https://staging-api.acekicker.app/", "ABC123"),
        )
        assertEquals("https://acekicker.app", canonicalShareBaseUrl("https://api.acekicker.app/"))
        assertEquals("https://staging.acekicker.app", canonicalShareBaseUrl("https://staging-api.acekicker.app"))
        assertEquals("https://acekicker.app", canonicalShareBaseUrl("https://acekicker.app/"))
        assertEquals("http://localhost:8080", canonicalShareBaseUrl("http://localhost:8080/"))
    }

    @Test
    fun canShowPreActionsEnforcesActiveWaitingBettingConstraints() {
        val base = TableUiState(
            heroUserId = 1L,
            handId = 42L,
            street = Street.FLOP,
            actingSeat = 1,
            currentBet = 0L,
            bigBlind = 20L,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 1000L, status = SeatStatus.ACTIVE, holeCardCount = 2),
                SeatView(seat = 1, userId = 2L, displayName = "Villain", stack = 1000L, status = SeatStatus.ACTIVE, holeCardCount = 2),
            ),
        )
        assertTrue(base.canShowPreActions())
        assertFalse(
            base.copy(
                seats = listOf(
                    SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 1000L, status = SeatStatus.ACTIVE, holeCardCount = 0),
                    SeatView(seat = 1, userId = 2L, displayName = "Villain", stack = 1000L, status = SeatStatus.ACTIVE, holeCardCount = 2),
                ),
            ).canShowPreActions(),
        )

        // Disallowed on Hero's turn, non-betting streets, paused/terminated/runout, or non-active statuses
        assertFalse(base.copy(actingSeat = 0).canShowPreActions())
        assertFalse(base.copy(actingSeat = null).canShowPreActions())
        assertFalse(base.copy(handId = 0L).canShowPreActions())
        assertFalse(base.copy(isPaused = true).canShowPreActions())
        assertFalse(base.copy(tableTerminated = true).canShowPreActions())
        assertFalse(base.copy(isAllInRunout = true).canShowPreActions())
        assertFalse(base.copy(street = Street.WAITING).canShowPreActions())
        assertFalse(base.copy(street = Street.SHOWDOWN).canShowPreActions())
        assertFalse(base.copy(street = Street.RIT_CONSENT).canShowPreActions())
        assertFalse(base.copy(heroUserId = 999L).canShowPreActions()) // spectator

        for (badStatus in listOf(SeatStatus.FOLDED, SeatStatus.ALL_IN, SeatStatus.SITTING_OUT, SeatStatus.DISCONNECTED, SeatStatus.EMPTY)) {
            val withBadStatus = base.copy(
                seats = listOf(
                    base.seats[0].copy(status = badStatus),
                    base.seats[1],
                ),
            )
            assertFalse("Status $badStatus must hide pre-actions", withBadStatus.canShowPreActions())
        }
    }

    @Test
    fun computePreActionOptionsFormatsChipsAndBigBlindsAndKeepsExpectedBetInvariant() {
        // 1. toCall == 0 (including Hero BB with streetBet == currentBet == 20)
        val freeCheckState = TableUiState(
            heroUserId = 1L,
            handId = 10L,
            street = Street.PREFLOP,
            actingSeat = 1,
            currentBet = 20L,
            bigBlind = 20L,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 980L, streetBet = 20L, status = SeatStatus.ACTIVE, holeCardCount = 2),
                SeatView(seat = 1, userId = 2L, displayName = "Villain", stack = 980L, streetBet = 20L, status = SeatStatus.ACTIVE, holeCardCount = 2),
            ),
        )
        val freeOpts = computePreActionOptions(freeCheckState, displayInBigBlinds = false)
        assertEquals(
            listOf(
                PreActionOption(PreActionKind.PRE_ACTION_FOLD, "Fold", 0L),
                PreActionOption(PreActionKind.PRE_ACTION_CHECK_OR_FOLD, "Check / Fold", 0L),
                PreActionOption(PreActionKind.PRE_ACTION_CHECK, "Check", 0L),
                PreActionOption(PreActionKind.PRE_ACTION_CALL_ANY, "Call Any", 0L),
            ),
            freeOpts,
        )

        // 2. toCall > 0 when Hero already posted 20 and villain opens to 60 -> label shows 40 (or 2 BB), expectedBet = currentBet (60)
        val facingOpenState = freeCheckState.copy(currentBet = 60L)
        val chipOpts = computePreActionOptions(facingOpenState, displayInBigBlinds = false)
        assertEquals(
            listOf(
                PreActionOption(PreActionKind.PRE_ACTION_FOLD, "Fold", 0L),
                PreActionOption(PreActionKind.PRE_ACTION_CALL, "Call 40", expectedBet = 60L),
                PreActionOption(PreActionKind.PRE_ACTION_CALL_ANY, "Call Any", 0L),
            ),
            chipOpts,
        )

        val bbOpts = computePreActionOptions(facingOpenState, displayInBigBlinds = true)
        assertEquals("Call 2 BB", bbOpts[1].label)
        assertEquals(60L, bbOpts[1].expectedBet)

        // 3. Short stack caps Call display at hero.stack while keeping expectedBet = currentBet
        val shortStackState = facingOpenState.copy(
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 25L, streetBet = 20L, status = SeatStatus.ACTIVE, holeCardCount = 2),
                SeatView(seat = 1, userId = 2L, displayName = "Villain", stack = 940L, streetBet = 60L, status = SeatStatus.ACTIVE, holeCardCount = 2),
            ),
        )
        val shortOpts = computePreActionOptions(shortStackState, displayInBigBlinds = false)
        assertEquals("Call 25", shortOpts[1].label)
        assertEquals(60L, shortOpts[1].expectedBet)
    }

    @Test
    fun preActionOptionSelectionAndToggleRulesWorkAcrossCheckOrFoldAndCallEscalation() {
        val foldOpt = PreActionOption(PreActionKind.PRE_ACTION_FOLD, "Fold", 0L)
        val checkFoldOpt = PreActionOption(PreActionKind.PRE_ACTION_CHECK_OR_FOLD, "Check / Fold", 0L)
        val checkOpt = PreActionOption(PreActionKind.PRE_ACTION_CHECK, "Check", 0L)
        val callOpt = PreActionOption(PreActionKind.PRE_ACTION_CALL, "Call 40", expectedBet = 60L)
        val callAnyOpt = PreActionOption(PreActionKind.PRE_ACTION_CALL_ANY, "Call Any", 0L)

        // PRE_ACTION_CHECK_OR_FOLD highlights Fold when facing a bet, and Check / Fold when free
        assertTrue(isPreActionOptionSelected(foldOpt, PreActionKind.PRE_ACTION_CHECK_OR_FOLD, 0L, 60L))
        assertTrue(isPreActionOptionSelected(foldOpt, PreActionKind.PRE_ACTION_FOLD, 0L, 60L))
        assertTrue(isPreActionOptionSelected(checkFoldOpt, PreActionKind.PRE_ACTION_CHECK_OR_FOLD, 0L, 0L))
        assertFalse(isPreActionOptionSelected(checkFoldOpt, PreActionKind.PRE_ACTION_FOLD, 0L, 0L))

        // PRE_ACTION_CALL only highlights when viewerPreActionAmount >= currentBet
        assertTrue(isPreActionOptionSelected(callOpt, PreActionKind.PRE_ACTION_CALL, 60L, 60L))
        assertFalse(isPreActionOptionSelected(callOpt, PreActionKind.PRE_ACTION_CALL, 40L, 60L))
        assertTrue(isPreActionOptionSelected(checkOpt, PreActionKind.PRE_ACTION_CHECK, 0L, 0L))
        assertTrue(isPreActionOptionSelected(callAnyOpt, PreActionKind.PRE_ACTION_CALL_ANY, 0L, 60L))

        // Toggle logic
        val base = TableUiState(
            heroUserId = 1L,
            handId = 10L,
            street = Street.FLOP,
            actingSeat = 1,
            currentBet = 60L,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 1000L, streetBet = 20L, status = SeatStatus.ACTIVE, holeCardCount = 2),
                SeatView(seat = 1, userId = 2L, displayName = "Villain", stack = 1000L, streetBet = 60L, status = SeatStatus.ACTIVE, holeCardCount = 2),
            ),
        )
        assertEquals(
            PreActionKind.PRE_ACTION_CALL to 60L,
            resolvePreActionToggle(base, PreActionKind.PRE_ACTION_CALL, 60L),
        )
        assertEquals(
            PreActionKind.PRE_ACTION_NONE to 0L,
            resolvePreActionToggle(
                base.copy(viewerPreAction = PreActionKind.PRE_ACTION_CALL, viewerPreActionAmount = 60L),
                PreActionKind.PRE_ACTION_CALL,
                60L,
            ),
        )
        // Cross-toggle Fold <-> Check / Fold clears to NONE
        assertEquals(
            PreActionKind.PRE_ACTION_NONE to 0L,
            resolvePreActionToggle(
                base.copy(viewerPreAction = PreActionKind.PRE_ACTION_CHECK_OR_FOLD),
                PreActionKind.PRE_ACTION_FOLD,
                0L,
            ),
        )
        assertEquals(
            PreActionKind.PRE_ACTION_NONE to 0L,
            resolvePreActionToggle(
                base.copy(viewerPreAction = PreActionKind.PRE_ACTION_FOLD),
                PreActionKind.PRE_ACTION_CHECK_OR_FOLD,
                0L,
            ),
        )
        // When toCall == 0, PRE_ACTION_FOLD and PRE_ACTION_CHECK_OR_FOLD are distinct and switch instead of toggling off
        assertEquals(
            PreActionKind.PRE_ACTION_FOLD to 0L,
            resolvePreActionToggle(
                base.copy(currentBet = 20L, viewerPreAction = PreActionKind.PRE_ACTION_CHECK_OR_FOLD),
                PreActionKind.PRE_ACTION_FOLD,
                0L,
            ),
        )
        // Guard blocks setting non-NONE when ineligible, while NONE still clears
        assertNull(resolvePreActionToggle(base.copy(actingSeat = 0), PreActionKind.PRE_ACTION_FOLD, 0L))
        assertEquals(
            PreActionKind.PRE_ACTION_NONE to 0L,
            resolvePreActionToggle(
                base.copy(actingSeat = 0, viewerPreAction = PreActionKind.PRE_ACTION_FOLD),
                PreActionKind.PRE_ACTION_NONE,
                0L,
            ),
        )
        // Stale PRE_ACTION_CALL (viewerPreActionAmount < currentBet) updates to new currentBet instead of toggling off
        assertEquals(
            PreActionKind.PRE_ACTION_CALL to 60L,
            resolvePreActionToggle(
                base.copy(
                    currentBet = 60L,
                    viewerPreAction = PreActionKind.PRE_ACTION_CALL,
                    viewerPreActionAmount = 40L,
                ),
                PreActionKind.PRE_ACTION_CALL,
                60L,
            ),
        )
    }

    @Test
    fun piecewiseWheelSizingMonotonicDeepStackAndPlo4Limits() {
        val bb = 100L
        val pot = 600L
        val minRaise = 100L
        val maxTotal = 20_000L
        val potRaise = computePotRaiseAmount(currentBet = 0L, potTotal = pot, playerStreetBet = 0L, bigBlind = bb)
        assertEquals(600L, potRaise)

        // 1. Monotonicity across 0.0 -> 1.0
        var prev = 0L
        for (step in 0..100) {
            val frac = step / 100f
            val amt = computeArcAmountFromFraction(
                fraction = frac,
                minRaise = minRaise,
                maxTotal = maxTotal,
                potRaiseAmount = potRaise,
                currentBet = 0L,
                bigBlind = bb,
                isPlo4 = false,
                street = Street.FLOP,
                enableMagneticSnap = false,
            )
            assertTrue("must be monotonic at step $step: $amt >= $prev", amt >= prev)
            prev = amt
        }

        // 2. Deep-stack precision: 0.45 hits Pot (600), 0.65 lands inside overbet zone
        val atPot = computeArcAmountFromFraction(0.45f, minRaise, maxTotal, potRaise, 0L, bb, false, Street.FLOP)
        assertEquals(600L, atPot)

        val atOverbet = computeArcAmountFromFraction(0.65f, minRaise, maxTotal, potRaise, 0L, bb, false, Street.FLOP)
        assertTrue(atOverbet in 601L..1_999L)

        // 3. Round-trip inverse accuracy
        val frac15x = computeArcFractionFromAmount(900L, minRaise, maxTotal, potRaise, 0L, bb, false)
        val roundTrip = computeArcAmountFromFraction(frac15x, minRaise, maxTotal, potRaise, 0L, bb, false, Street.FLOP)
        assertEquals(900L, roundTrip)

        // 4. Adaptive +/- stepping above Pot hops cleanly across landmarks
        val s1 = computeAdaptiveStepAmount(600L, 1, minRaise, maxTotal, potRaise, 0L, bb, false)
        val s2 = computeAdaptiveStepAmount(s1, 1, minRaise, maxTotal, potRaise, 0L, bb, false)
        val s3 = computeAdaptiveStepAmount(s2, 1, minRaise, maxTotal, potRaise, 0L, bb, false)
        assertEquals(750L, s1)  // 1.25x
        assertEquals(900L, s2)  // 1.5x
        assertEquals(1050L, s3) // 1.75x

        // 5. Overbet wedges emitted for NLH deep stack, empty for PLO4
        val nlhOverbets = buildOverbetPresetWedges(minRaise, maxTotal, potRaise, 0L, bb, false)
        assertEquals(listOf("1.25x", "1.5x", "2x", "All"), nlhOverbets.map { it.label })

        val ploOverbets = buildOverbetPresetWedges(minRaise, potRaise, potRaise, 0L, bb, true)
        assertTrue(ploOverbets.isEmpty())
    }

    @Test
    fun radialWedgeSelectionDoesNotLinkEqualAmounts() {
        val callWedge = RadialPresetWedge(label = "Call", isCall = true, amount = 20L)
        val threeXWedge = RadialPresetWedge(label = "3x", isCall = false, amount = 150L)
        val potWedge = RadialPresetWedge(label = "Pot", isCall = false, amount = 150L)
        val allWedge = RadialPresetWedge(label = "All", isCall = false, amount = 2000L)

        // Selecting 3x (index 1) highlights ONLY index 1, never Pot (index 2)
        assertFalse(isRadialWedgeSelected(0, callWedge, raiseMode = true, selectedWedgeIndex = 1))
        assertTrue(isRadialWedgeSelected(1, threeXWedge, raiseMode = true, selectedWedgeIndex = 1))
        assertFalse(isRadialWedgeSelected(2, potWedge, raiseMode = true, selectedWedgeIndex = 1))
        assertFalse(isRadialWedgeSelected(3, allWedge, raiseMode = true, selectedWedgeIndex = 1))

        // Selecting Pot (index 2) highlights ONLY index 2
        assertFalse(isRadialWedgeSelected(1, threeXWedge, raiseMode = true, selectedWedgeIndex = 2))
        assertTrue(isRadialWedgeSelected(2, potWedge, raiseMode = true, selectedWedgeIndex = 2))

        // Clearing selectedWedgeIndex (arc drag / stepper / # Exact) highlights neither preset
        assertFalse(isRadialWedgeSelected(1, threeXWedge, raiseMode = true, selectedWedgeIndex = null))
        assertFalse(isRadialWedgeSelected(2, potWedge, raiseMode = true, selectedWedgeIndex = null))

        // Call wedge highlights iff !raiseMode
        assertTrue(isRadialWedgeSelected(0, callWedge, raiseMode = false, selectedWedgeIndex = null))
        assertFalse(isRadialWedgeSelected(1, threeXWedge, raiseMode = false, selectedWedgeIndex = 1))
    }

    @Test
    fun preActionCompactChipModeAndSizingAndWhisperText() {
        assertTrue(isPreActionCompactChipMode(isHeroTurn = false, preActionActive = true, toCall = 20L))
        assertFalse(isPreActionCompactChipMode(isHeroTurn = false, preActionActive = true, toCall = 0L))
        assertFalse(isPreActionCompactChipMode(isHeroTurn = true, preActionActive = true, toCall = 20L))
        assertFalse(isPreActionCompactChipMode(isHeroTurn = false, preActionActive = false, toCall = 20L))

        assertEquals(120.96f, computePreActionChipSizeDp(168f), 0.01f)
        assertEquals(126.72f, computePreActionChipSizeDp(176f), 0.01f)
        assertEquals(128f, computePreActionChipSizeDp(200f), 0.01f)
        assertEquals(110f, computePreActionChipSizeDp(110f), 0.01f)
        assertEquals(80f, computePreActionChipSizeDp(80f), 0.01f)

        assertEquals(
            "Chip ↑: Auto-Call • Cards ↑: Fold",
            computeRealFeltWhisperText(
                isHeroTurn = false,
                toCall = 20L,
                hasCards = true,
                postHandRemainingMs = 0,
                street = Street.PREFLOP,
                isPaused = false,
                tableTerminated = false,
                heroSeated = true,
                actingPlayerName = "Villain",
                seatedCount = 2,
            ),
        )
    }

    @Test
    fun classifyChipGestureDistinguishesButtonSlidePlacedPushArcedTossAndSplash() {
        val btn = classifyChipGesture(
            dxDp = 0f,
            dyDp = 0f,
            vxDpPerSec = 0f,
            vyDpPerSec = 0f,
            wasButtonOrQuickTap = true,
            draggedOverTable = false,
            isAllIn = false,
        )
        assertEquals(ChipMotionStyle.SMOOTH_SLIDE, btn.style)
        assertEquals(PokerCue.CHIP_CALL, resolveChipFeedbackCue(ActionKind.CALL, btn))
        assertEquals(PokerCue.CHIP_BET, resolveChipFeedbackCue(ActionKind.BET, btn))

        val slowPush = classifyChipGesture(
            dxDp = 12f,
            dyDp = -120f,
            vxDpPerSec = 40f,
            vyDpPerSec = -260f,
            wasButtonOrQuickTap = false,
            draggedOverTable = true,
            isAllIn = false,
        )
        assertEquals(ChipMotionStyle.PLACED_PUSH, slowPush.style)
        assertEquals(PokerCue.CHIP_CALL, resolveChipFeedbackCue(ActionKind.CALL, slowPush))

        val toss = classifyChipGesture(
            dxDp = 50f,
            dyDp = -110f,
            vxDpPerSec = 320f,
            vyDpPerSec = -780f,
            wasButtonOrQuickTap = false,
            draggedOverTable = false,
            isAllIn = false,
        )
        assertEquals(ChipMotionStyle.ARCED_TOSS, toss.style)
        assertTrue(toss.angleNorm > 0.25f)

        val splash = classifyChipGesture(
            dxDp = 140f,
            dyDp = -120f,
            vxDpPerSec = 1400f,
            vyDpPerSec = -1500f,
            wasButtonOrQuickTap = false,
            draggedOverTable = true,
            isAllIn = false,
        )
        assertEquals(ChipMotionStyle.CHIP_SPLASH, splash.style)
        assertEquals(1f, splash.angleNorm, 1e-4f)
        assertEquals(PokerCue.CHIP_SPLASH, resolveChipFeedbackCue(ActionKind.CALL, splash))

        val allInSplash = classifyChipGesture(
            dxDp = 0f,
            dyDp = -160f,
            vxDpPerSec = 0f,
            vyDpPerSec = -1800f,
            wasButtonOrQuickTap = false,
            draggedOverTable = true,
            isAllIn = true,
        )
        assertEquals(ChipMotionStyle.CHIP_SPLASH, allInSplash.style)
        assertEquals(PokerCue.ALL_IN, resolveChipFeedbackCue(ActionKind.ALL_IN, allInSplash))

        val briskThrow = classifyChipGesture(
            dxDp = 45f,
            dyDp = -105f,
            vxDpPerSec = 350f,
            vyDpPerSec = -980f,
            wasButtonOrQuickTap = false,
            draggedOverTable = false,
            isAllIn = false,
        )
        assertEquals(ChipMotionStyle.CHIP_SPLASH, briskThrow.style)
        assertEquals(PokerCue.CHIP_SPLASH, resolveChipFeedbackCue(ActionKind.CALL, briskThrow))

        val oppBet = ChipGestureKinematics.opponentBet()
        assertEquals(ChipMotionStyle.ARCED_TOSS, oppBet.style)
        assertEquals(540, oppBet.feltDurationMs)

        val oppAllIn = ChipGestureKinematics.opponentAllIn()
        assertEquals(ChipMotionStyle.CHIP_SPLASH, oppAllIn.style)
        assertEquals(720, oppAllIn.feltDurationMs)
    }
}
