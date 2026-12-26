package com.example.clubpoker.ui.table

import androidx.compose.ui.graphics.Color
import com.example.clubpoker.data.GameplayDisplayPrefs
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
        assertEquals(Color(0xFF1E6BB8), pokerBetChipColor(amount = 20L, bigBlind = 20L, smallBlind = 10L))
        assertEquals(Color(0xFF1E6BB8), pokerBetChipColor(amount = 40L, bigBlind = 20L, smallBlind = 10L))
        assertEquals(Color(0xFF1E6BB8), pokerBetChipColor(amount = 49L, bigBlind = 20L, smallBlind = 10L))
        assertEquals(Color(0xFFC62828), pokerBetChipColor(amount = 50L, bigBlind = 20L, smallBlind = 10L))
        assertEquals(Color(0xFFC62828), pokerBetChipColor(amount = 199L, bigBlind = 20L, smallBlind = 10L))
        assertEquals(Color(0xFFD99B26), pokerBetChipColor(amount = 200L, bigBlind = 20L, smallBlind = 10L))
        assertEquals(POKER_OVERSIZED_ALL_IN_CHIP_COLOR, pokerBetChipColor(amount = 1000L, bigBlind = 20L, smallBlind = 10L))

        val midSpec = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 0L,
            heroStack = 1000L,
            selectedRaise = 50L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
            smallBlind = 10L,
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
    fun resolveChipFlightAmountAndPotSweepColorAndWheelRingPalette() {
        // Street-closing action where seatStreetBet already reset to 0 falls back to actionAmount
        assertEquals(
            120L,
            resolveChipFlightAmount(seatStreetBet = 0L, actionAmount = 120L, currentBet = 0L, bigBlind = 20L, isAllIn = false),
        )
        // Normal bet uses max of seatStreetBet and actionAmount
        assertEquals(
            240L,
            resolveChipFlightAmount(seatStreetBet = 240L, actionAmount = 160L, currentBet = 240L, bigBlind = 20L, isAllIn = false),
        )
        // Missing direct amounts fall back to currentBet, then isAllIn (10 BB), then BB
        assertEquals(
            80L,
            resolveChipFlightAmount(seatStreetBet = 0L, actionAmount = 0L, currentBet = 80L, bigBlind = 20L, isAllIn = false),
        )
        assertEquals(
            200L,
            resolveChipFlightAmount(seatStreetBet = 0L, actionAmount = 0L, currentBet = 0L, bigBlind = 20L, isAllIn = true),
        )
        assertEquals(
            20L,
            resolveChipFlightAmount(seatStreetBet = 0L, actionAmount = 0L, currentBet = 0L, bigBlind = 20L, isAllIn = false),
        )

        // PotSweep color tracks awarded pot tier (blue < 3 BB, crimson 3..10 BB, gold >= 10 BB)
        assertEquals(Color(0xFF1E6BB8), resolvePotSweepChipColor(winnerAwardAmount = 40L, potTotal = 40L, bigBlind = 20L))
        assertEquals(Color(0xFFC62828), resolvePotSweepChipColor(winnerAwardAmount = 100L, potTotal = 100L, bigBlind = 20L))
        assertEquals(Color(0xFFD99B26), resolvePotSweepChipColor(winnerAwardAmount = 200L, potTotal = 200L, bigBlind = 20L))
        assertEquals(Color(0xFFC62828), resolvePotSweepChipColor(winnerAwardAmount = 0L, potTotal = 80L, bigBlind = 20L))

        // Radial wheel ring palettes are distinct across all 3 canonical chip tiers
        val blueWheel = radialWheelRingPalette(Color(0xFF1E6BB8))
        val crimsonWheel = radialWheelRingPalette(Color(0xFFC62828))
        val goldWheel = radialWheelRingPalette(Color(0xFFD99B26))
        assertEquals(3, blueWheel.casingColors.size)
        assertEquals(3, crimsonWheel.casingColors.size)
        assertEquals(3, goldWheel.casingColors.size)
        assertNotEquals(blueWheel, crimsonWheel)
        assertNotEquals(crimsonWheel, goldWheel)
        assertNotEquals(blueWheel, goldWheel)
    }

    @Test
    fun oversizedAllInUsesRoyalImperialPurpleTierAcrossChipAndWheel() {
        // Not oversized when not all-in, or when pot is <= 0, or when < 2x pot baseline
        assertFalse(isOversizedAllIn(amount = 1000L, potTotal = 100L, bigBlind = 20L, isAllIn = false))
        assertFalse(isOversizedAllIn(amount = 1000L, potTotal = 0L, bigBlind = 20L, isAllIn = true))
        assertFalse(isOversizedAllIn(amount = 300L, potTotal = 200L, bigBlind = 20L, isAllIn = true))
        // Exactly 2x pot (and >= 2x 2-BB baseline) triggers oversized all-in
        assertTrue(isOversizedAllIn(amount = 400L, potTotal = 200L, bigBlind = 20L, isAllIn = true))
        assertTrue(isOversizedAllIn(amount = 2000L, potTotal = 100L, bigBlind = 20L, isAllIn = true))
        // Small pot uses 2*BB baseline (40 -> threshold 80)
        assertFalse(isOversizedAllIn(amount = 79L, potTotal = 30L, bigBlind = 20L, isAllIn = true))
        assertTrue(isOversizedAllIn(amount = 80L, potTotal = 30L, bigBlind = 20L, isAllIn = true))

        assertEquals(
            POKER_OVERSIZED_ALL_IN_CHIP_COLOR,
            pokerBetChipColor(amount = 40L, bigBlind = 20L, isOversizedAllIn = true),
        )

        val oversizedSpec = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 0L,
            heroStack = 1000L,
            selectedRaise = 1000L,
            maxTotal = 1000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
            potTotal = 200L,
        )
        assertEquals(ActionKind.ALL_IN, oversizedSpec?.actionKind)
        assertEquals(POKER_OVERSIZED_ALL_IN_CHIP_COLOR, oversizedSpec?.chipColor)

        val normalAllInSpec = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 0L,
            heroStack = 300L,
            selectedRaise = 300L,
            maxTotal = 300L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
            potTotal = 200L,
        )
        assertEquals(ActionKind.ALL_IN, normalAllInSpec?.actionKind)
        assertEquals(Color(0xFFD99B26), normalAllInSpec?.chipColor)

        val nonAllInOverbetSpec = computeRealWorldChipSpec(
            toCall = 0L,
            currentBet = 0L,
            heroStack = 2000L,
            selectedRaise = 800L,
            maxTotal = 2000L,
            bigBlind = 20L,
            raiseMode = true,
            canRaise = true,
            displayInBigBlinds = false,
            potTotal = 200L,
            minBuyin = 400L,
            maxBuyin = 2000L,
            smallBlind = 10L,
        )
        assertEquals(ActionKind.BET, nonAllInOverbetSpec?.actionKind)
        assertEquals(Color(0xFFD99B26), nonAllInOverbetSpec?.chipColor)

        val purpleWheel = radialWheelRingPalette(POKER_OVERSIZED_ALL_IN_CHIP_COLOR)
        assertNotEquals(purpleWheel, radialWheelRingPalette(Color(0xFF1E6BB8)))
        assertNotEquals(purpleWheel, radialWheelRingPalette(Color(0xFFC62828)))
        assertNotEquals(purpleWheel, radialWheelRingPalette(Color(0xFFD99B26)))

        val purpleUnarmed = preActionCasinoChipPalette(POKER_OVERSIZED_ALL_IN_CHIP_COLOR, isArmed = false)
        val purpleArmed = preActionCasinoChipPalette(POKER_OVERSIZED_ALL_IN_CHIP_COLOR, isArmed = true)
        assertEquals(POKER_OVERSIZED_ALL_IN_CHIP_COLOR, purpleUnarmed.bodyColors[1])
        assertEquals(POKER_OVERSIZED_ALL_IN_CHIP_COLOR, purpleArmed.bodyColors[1])
        assertNotEquals(purpleUnarmed.medallionColors, purpleArmed.medallionColors)
    }

    @Test
    fun tableChipThresholdsScaleWithBlindsAndBuyinRange() {
        // Unified canonical denomination ladders across blinds & buyins
        assertEquals(TableChipThresholds(50L, 200L, 1000L), computeTableChipThresholds(20L, 400L, 2000L, smallBlind = 10L))
        assertEquals(TableChipThresholds(25L, 100L, 500L), computeTableChipThresholds(10L, 200L, 1000L, smallBlind = 5L))
        assertEquals(TableChipThresholds(100L, 500L, 2500L), computeTableChipThresholds(50L, 1000L, 5000L, smallBlind = 25L))
        // Ultra-deep 10/20 (maxBuyin >= 12 * 1000) promotes purple tier to 5000
        assertEquals(TableChipThresholds(50L, 200L, 5000L), computeTableChipThresholds(20L, 1000L, 12000L, smallBlind = 10L))
        // Tournament / default (min=0, max=0) at 500/1000
        assertEquals(TableChipThresholds(2500L, 10000L, 50000L), computeTableChipThresholds(1000L, 0L, 0L, smallBlind = 500L))

        // 10/20 maps 40 -> blue, 50 -> crimson, 200 -> gold, 1000 -> purple
        assertEquals(Color(0xFF1E6BB8), pokerBetChipColor(40L, 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L))
        assertEquals(Color(0xFFC62828), pokerBetChipColor(50L, 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L))
        assertEquals(Color(0xFFD99B26), pokerBetChipColor(200L, 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L))
        assertEquals(POKER_OVERSIZED_ALL_IN_CHIP_COLOR, pokerBetChipColor(1000L, 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L))

        // PotSweep honors unified denomination thresholds
        assertEquals(
            Color(0xFF1E6BB8),
            resolvePotSweepChipColor(40L, 40L, 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L),
        )
        assertEquals(
            Color(0xFFD99B26),
            resolvePotSweepChipColor(200L, 200L, 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L),
        )
        assertEquals(
            POKER_OVERSIZED_ALL_IN_CHIP_COLOR,
            resolvePotSweepChipColor(5000L, 5000L, 20L, minBuyin = 1000L, maxBuyin = 12000L, smallBlind = 10L),
        )

        val base2000 = computeHeroChipStackColumns(2000L, bigBlind = 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L)

        // Regression 1: 50 bet on 10/20 -> Crimson wheel matching 1x50 Crimson side Bet Stack
        val bet50Spec = computeRealWorldChipSpec(
            toCall = 0L, currentBet = 0L, heroStack = 2000L, selectedRaise = 50L, maxTotal = 2000L,
            bigBlind = 20L, raiseMode = true, canRaise = true, displayInBigBlinds = false,
            minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L, heroStreetBet = 0L,
        )
        val bet50Split = computeHeroStackSplitForBet(base2000, 2000L, true, true, bet50Spec!!.chipsFromStack, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        assertEquals(Color(0xFFC62828), bet50Spec.chipColor)
        assertEquals(2, bet50Spec.stackLayers)
        assertEquals(Color(0xFFC62828), bet50Split.betOutColumns.first().chipColor)
        assertEquals(1, bet50Split.betOutColumns.first().discCount)

        // Regression 2: Call 30 from BB (streetBet = 20, facing 50) -> Blue wheel matching 3x10 Blue leaving stack
        val callBbSpec = computeRealWorldChipSpec(
            toCall = 30L, currentBet = 50L, heroStack = 2000L, selectedRaise = 80L, maxTotal = 2000L,
            bigBlind = 20L, raiseMode = false, canRaise = true, displayInBigBlinds = false,
            minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L, heroStreetBet = 20L,
        )
        val callBbSplit = computeHeroStackSplitForBet(base2000, 2000L, true, true, callBbSpec!!.chipsFromStack, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        assertEquals(30L, callBbSpec.chipsFromStack)
        assertEquals(Color(0xFF1E6BB8), callBbSpec.chipColor)
        assertEquals(1, callBbSpec.stackLayers)
        assertEquals(Color(0xFF1E6BB8), callBbSplit.betOutColumns.first().chipColor)
        assertEquals(3, callBbSplit.betOutColumns.first().discCount)

        // Regression 3: Raise to 60 from SB (streetBet = 10) -> chipsFromStack == 50, Crimson matching 1x50 Crimson
        val raiseSbSpec = computeRealWorldChipSpec(
            toCall = 10L, currentBet = 20L, heroStack = 2000L, selectedRaise = 60L, maxTotal = 2000L,
            bigBlind = 20L, raiseMode = true, canRaise = true, displayInBigBlinds = false,
            minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L, heroStreetBet = 10L,
        )
        val raiseSbSplit = computeHeroStackSplitForBet(base2000, 2000L, true, true, raiseSbSpec!!.chipsFromStack, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        assertEquals(50L, raiseSbSpec.chipsFromStack)
        assertEquals(Color(0xFFC62828), raiseSbSpec.chipColor)
        assertEquals(Color(0xFFC62828), raiseSbSplit.betOutColumns.first().chipColor)
        assertEquals(1, raiseSbSplit.betOutColumns.first().discCount)
    }

    @Test
    fun heroChipStackColumnsDisplayStackAndAnchorWorkAcrossTableTypes() {
        // Real-casino denomination ladders
        assertEquals(TableChipDenominations(10L, 50L, 200L, 1000L), computeTableChipDenominations(10L, 20L, 2000L))
        assertEquals(TableChipDenominations(5L, 25L, 100L, 500L), computeTableChipDenominations(5L, 10L, 1000L))
        assertEquals(TableChipDenominations(25L, 100L, 500L, 2500L), computeTableChipDenominations(25L, 50L, 5000L))
        assertEquals(TableChipDenominations(1L, 5L, 20L, 100L), computeTableChipDenominations(1L, 2L, 200L))
        assertEquals("10", formatChipDenomLabel(10L))
        assertEquals("200", formatChipDenomLabel(200L))
        assertEquals("1K", formatChipDenomLabel(1000L))
        assertEquals("2.5K", formatChipDenomLabel(2500L))

        // 0 stack -> empty
        assertTrue(computeHeroChipStackColumns(0L, 20L, 400L, 2000L, smallBlind = 10L).isEmpty())

        // Exact countability on 10/20 (10/50/200/1000): sum(discCount * denomValue) == stack
        for (stack in listOf(400L, 1000L, 1450L, 2000L, 5000L)) {
            val cols = computeHeroChipStackColumns(stack, 20L, 400L, 2000L, smallBlind = 10L)
            val totalValue = cols.sumOf { it.discCount.toLong() * it.denomValue }
            assertEquals("Stack $stack must be exactly countable from physical chips", stack, totalValue)
        }

        // Display stack shrinks live only when sizing/dragging on Hero's turn
        assertEquals(1000L, computeHeroDisplayStack(1000L, isHeroTurn = false, isSizingOrDragging = true, previewCommitAmount = 400L))
        assertEquals(1000L, computeHeroDisplayStack(1000L, isHeroTurn = true, isSizingOrDragging = false, previewCommitAmount = 400L))
        assertEquals(600L, computeHeroDisplayStack(1000L, isHeroTurn = true, isSizingOrDragging = true, previewCommitAmount = 400L))
        assertEquals(0L, computeHeroDisplayStack(1000L, isHeroTurn = true, isSizingOrDragging = true, previewCommitAmount = 1500L))
    }

    @Test
    fun heroStackSplitForBetConservesChipsAndShrinksMonotonically() {
        val base = computeHeroChipStackColumns(2000L, 20L, 400L, 2000L, smallBlind = 10L)
        assertEquals(2000L, base.sumOf { it.discCount.toLong() * it.denomValue })

        // At rest: untouched
        val restSplit = computeHeroStackSplitForBet(
            baseColumns = base,
            heroStack = 2000L,
            isHeroTurn = true,
            isSizingOrDragging = false,
            previewCommitAmount = 60L,
            smallBlind = 10L,
            bigBlind = 20L,
            maxBuyin = 2000L,
        )
        assertEquals(base, restSplit.remainingColumns)
        assertTrue(restSplit.betOutColumns.isEmpty())

        // Exact side-bet withdrawal: sum(betOut) == commit AND sum(remaining) == stack - commit
        for (commit in listOf(60L, 250L, 500L, 1250L, 2000L)) {
            val split = computeHeroStackSplitForBet(
                baseColumns = base,
                heroStack = 2000L,
                isHeroTurn = true,
                isSizingOrDragging = true,
                previewCommitAmount = commit,
                smallBlind = 10L,
                bigBlind = 20L,
                maxBuyin = 2000L,
            )
            val betVal = split.betOutColumns.sumOf { it.discCount.toLong() * it.denomValue }
            val remVal = split.remainingColumns.sumOf { it.discCount.toLong() * it.denomValue }
            assertEquals("betOut value must equal commit=$commit", commit, betVal)
            assertEquals("remaining value must equal 2000-$commit", 2000L - commit, remVal)
        }

        // Make-change fallback: 1070 (1x1000 + 1x50 + 2x10) betting 300 breaks 1000 chip cleanly
        val changeBase = listOf(
            HeroChipStackColumn(POKER_OVERSIZED_ALL_IN_CHIP_COLOR, 1, 1000L),
            HeroChipStackColumn(Color(0xFFC62828), 1, 50L),
            HeroChipStackColumn(Color(0xFF1E6BB8), 2, 10L),
        )
        val changeSplit = computeHeroStackSplitForBet(
            baseColumns = changeBase,
            heroStack = 1070L,
            isHeroTurn = true,
            isSizingOrDragging = true,
            previewCommitAmount = 300L,
            smallBlind = 10L,
            bigBlind = 20L,
            maxBuyin = 2000L,
        )
        assertEquals(300L, changeSplit.betOutColumns.sumOf { it.discCount.toLong() * it.denomValue })
        assertEquals(770L, changeSplit.remainingColumns.sumOf { it.discCount.toLong() * it.denomValue })
    }

    @Test
    fun heroChipStackAnchorMatchesOptionAPokerSeatLayout() {
        assertEquals(0f to 1f, snapWheelDockSide(0f))
        assertEquals(0f to 1f, snapWheelDockSide(0.49f))
        assertEquals(1f to 1f, snapWheelDockSide(0.5f))
        assertEquals(1f to 1f, snapWheelDockSide(1.0f))

        // Option A anchor: off-turn centers Hero's 3D chip stacks on Top Shelf above shrunk cards
        val fullAnchor = computeHeroChipStackAnchor(
            totalWidth = 393f,
            tier2TopY = 460f,
            tier2BottomY = 690f,
            wheelCenterX = 300f,
            wheelCenterY = 580f,
            wheelSize = 166f,
            isWheelOrPreActionVisible = false,
            cardsLeftX = 120f,
            cardsRightX = 270f,
        )
        assertFalse(fullAnchor.isCompact)
        assertEquals(196.5f, fullAnchor.centerX, 0.1f)
        assertTrue(fullAnchor.scale in 0.84f..1.0f)
        assertTrue("Chip stack box must not bleed above tier2TopY", fullAnchor.centerY - 42f * fullAnchor.scale >= 460f)

        // Option A anchor: on-turn docks stacks inside opposite horizontal Seat Column (Wheel Right -> Stacks Left)
        val wheelRightAnchor = computeHeroChipStackAnchor(
            totalWidth = 393f,
            tier2TopY = 460f,
            tier2BottomY = 690f,
            wheelCenterX = 302f,
            wheelCenterY = 580f,
            wheelSize = 166f,
            isWheelOrPreActionVisible = true,
            cardsLeftX = 30f,
            cardsRightX = 190f,
        )
        assertFalse(wheelRightAnchor.isCompact)
        val wheelRightEdgeLeft = 302f - 166f / 2f
        assertTrue("Stacks center must stay left of wheel edge", wheelRightAnchor.centerX + 40f <= wheelRightEdgeLeft)

        // Option A anchor: on-turn Wheel Left -> Stacks Right
        val wheelLeftAnchor = computeHeroChipStackAnchor(
            totalWidth = 393f,
            tier2TopY = 460f,
            tier2BottomY = 690f,
            wheelCenterX = 91f,
            wheelCenterY = 580f,
            wheelSize = 166f,
            isWheelOrPreActionVisible = true,
            cardsLeftX = 200f,
            cardsRightX = 360f,
        )
        assertFalse(wheelLeftAnchor.isCompact)
        val wheelLeftEdgeRight = 91f + 166f / 2f
        assertTrue("Stacks center must stay right of wheel edge", wheelLeftAnchor.centerX - 40f >= wheelLeftEdgeRight)

        // Compact Top Shelf when Tier 2 height is tight (e.g. prompt active)
        val compactAnchor = computeHeroChipStackAnchor(
            totalWidth = 393f,
            tier2TopY = 520f,
            tier2BottomY = 660f,
            wheelCenterX = 302f,
            wheelCenterY = 590f,
            wheelSize = 132f,
            isWheelOrPreActionVisible = true,
            cardsLeftX = 30f,
            cardsRightX = 190f,
        )
        assertTrue(compactAnchor.isCompact)
        assertTrue(compactAnchor.scale in 0.68f..0.85f)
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
        val playHeights = listOf(140f, 200f, 230f, 265f)
        for (w in widths) {
            for (h in playHeights) {
                for (cardCount in listOf(2, 4, 5)) {
                    val wheelSize = computeRadialWheelSizeDp(w, h, cardCount, avoidWheelOverlap = true)
                    val verticalReserve = if (h >= 185f) 28f else 8f
                    assertTrue("Wheel overflows playHeight $h on ${w}x$h (count=$cardCount)", wheelSize + verticalReserve <= h + 0.01f)
                    val minWheelX = 8f
                    val maxWheelX = (w - wheelSize - 8f).coerceAtLeast(minWheelX)
                    val chipZoneH = computeHeroChipStackZoneHeightDp(h, reserveChipStackSpace = true)

                    // Off-turn: shrunk crisp cards centered below chip stack zone
                    val idleLayout = computeNonOverlappingCardsLayout(
                        matWidthDp = w,
                        playHeightDp = h,
                        cardCount = cardCount,
                        hasContextualPrompt = h < 160f,
                        wheelVisible = false,
                        wheelLeftDp = minWheelX,
                        wheelSizeDp = wheelSize,
                        avoidWheelOverlap = true,
                        reserveChipStackSpace = true,
                    )
                    assertEquals(0f, idleLayout.centerOffsetXDp, 0.01f)
                    val idleCardTop = h / 2f + idleLayout.centerOffsetYDp - idleLayout.cardHeightDp / 2f
                    assertTrue(
                        "Off-turn cards top $idleCardTop overlaps chip zone bottom $chipZoneH on ${w}x$h (count=$cardCount)",
                        idleCardTop >= chipZoneH - 0.5f,
                    )
                    if (cardCount <= 2) {
                        assertTrue("Off-turn NLH cards must stay shrunk <= 128dp (${idleLayout.cardHeightDp})", idleLayout.cardHeightDp <= 128.01f)
                    }

                    // No chip stack space -> vertically centered
                    val noStackLayout = computeNonOverlappingCardsLayout(
                        matWidthDp = w,
                        playHeightDp = h,
                        cardCount = cardCount,
                        hasContextualPrompt = false,
                        wheelVisible = false,
                        wheelLeftDp = minWheelX,
                        wheelSizeDp = wheelSize,
                        reserveChipStackSpace = false,
                    )
                    assertEquals(0f, noStackLayout.centerOffsetYDp, 0.01f)

                    // On-turn: test both Left (0f) and Right (1f) snapped docks
                    for (sideNormX in listOf(0f, 1f)) {
                        val (snappedX, _) = snapWheelDockSide(sideNormX)
                        val wheelLeft = if (snappedX >= 0.5f) maxWheelX else minWheelX
                        val wheelRight = wheelLeft + wheelSize
                        val wheelCenterX = wheelLeft + wheelSize / 2f

                        val activeLayout = computeNonOverlappingCardsLayout(
                            matWidthDp = w,
                            playHeightDp = h,
                            cardCount = cardCount,
                            hasContextualPrompt = h < 160f,
                            wheelVisible = true,
                            wheelLeftDp = wheelLeft,
                            wheelSizeDp = wheelSize,
                            avoidWheelOverlap = false, // Option A avoids wheel regardless of peek pref
                            reserveChipStackSpace = true,
                        )
                        val cardsCenter = w / 2f + activeLayout.centerOffsetXDp
                        val cardsLeft = cardsCenter - activeLayout.totalWidthDp / 2f
                        val cardsRight = cardsCenter + activeLayout.totalWidthDp / 2f
                        val cardsTop = h / 2f + activeLayout.centerOffsetYDp - activeLayout.cardHeightDp / 2f

                        assertTrue(
                            "Cards top $cardsTop overlaps chip zone bottom $chipZoneH on ${w}x$h side=$snappedX (count=$cardCount)",
                            cardsTop >= chipZoneH - 0.5f,
                        )
                        assertTrue(
                            "Cards left $cardsLeft clipped < 7.9 on ${w}x$h side=$snappedX (count=$cardCount)",
                            cardsLeft >= 7.9f,
                        )
                        assertTrue(
                            "Cards right $cardsRight clipped > ${w - 7.9f} on ${w}x$h side=$snappedX (count=$cardCount)",
                            cardsRight <= w - 7.9f,
                        )
                        val noCardWheelOverlap = cardsRight <= wheelLeft + 0.5f || cardsLeft >= wheelRight - 0.5f
                        assertTrue(
                            "Cards [$cardsLeft, $cardsRight] overlap wheel [$wheelLeft, $wheelRight] on ${w}x$h side=$snappedX (count=$cardCount)",
                            noCardWheelOverlap,
                        )

                        val stackAnchor = computeHeroChipStackAnchor(
                            totalWidth = w,
                            tier2TopY = 0f,
                            tier2BottomY = h,
                            wheelCenterX = wheelCenterX,
                            wheelCenterY = h - wheelSize / 2f,
                            wheelSize = wheelSize,
                            isWheelOrPreActionVisible = true,
                            cardsLeftX = cardsLeft,
                            cardsRightX = cardsRight,
                        )
                        val stackClearOfWheel = if (snappedX >= 0.5f) {
                            stackAnchor.centerX <= wheelLeft - 40f
                        } else {
                            stackAnchor.centerX >= wheelRight + 40f
                        }
                        assertTrue(
                            "Chip stack center ${stackAnchor.centerX} too close to wheel [$wheelLeft, $wheelRight] on ${w}x$h side=$snappedX",
                            stackClearOfWheel,
                        )
                    }
                }
            }
        }

        val phoneWheel = computeRadialWheelSizeDp(393f, 230f, 2, avoidWheelOverlap = true)
        assertTrue("Expected wheel >= 158dp on 393x230, got $phoneWheel", phoneWheel >= 158f)
        assertTrue("Expected wheel <= 166dp on 393x230, got $phoneWheel", phoneWheel <= 166f)

        val roomyLayout = computeNonOverlappingCardsLayout(
            matWidthDp = 393f,
            playHeightDp = 230f,
            cardCount = 2,
            hasContextualPrompt = false,
            wheelVisible = true,
            wheelLeftDp = 393f - phoneWheel - 8f,
            wheelSizeDp = phoneWheel,
            avoidWheelOverlap = true,
        )
        assertTrue("Expected crisp 2-card NLH width >= 80dp beside wheel, got ${roomyLayout.cardWidthDp}", roomyLayout.cardWidthDp >= 80f)

        val ploWheel = computeRadialWheelSizeDp(393f, 230f, 4, avoidWheelOverlap = true)
        val roomyPloLayout = computeNonOverlappingCardsLayout(
            matWidthDp = 393f,
            playHeightDp = 230f,
            cardCount = 4,
            hasContextualPrompt = false,
            wheelVisible = true,
            wheelLeftDp = 393f - ploWheel - 8f,
            wheelSizeDp = ploWheel,
            avoidWheelOverlap = true,
        )
        assertTrue("Expected readable 4-card PLO4 width >= 60dp beside wheel, got ${roomyPloLayout.cardWidthDp}", roomyPloLayout.cardWidthDp >= 60f)
        assertTrue(
            "Expected exposed PLO4 card index strip >= 36dp, got ${roomyPloLayout.cardWidthDp + roomyPloLayout.cardSpacingDp}",
            roomyPloLayout.cardWidthDp + roomyPloLayout.cardSpacingDp >= 36f,
        )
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

    @Test
    fun betLaunchChipTrainMatchesExactBetSizeAndTimingIsTrainStructured() {
        // 10/20 blinds -> denoms: 10 (Blue), 50 (Crimson), 200 (Gold), 1000 (Purple)
        val c20 = computeBetChipColumns(20L, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        assertEquals(1, c20.size)
        assertEquals(2, c20[0].discCount)
        assertEquals(10L, c20[0].denomValue)

        val c60 = computeBetChipColumns(60L, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        assertEquals(listOf(50L to 1, 10L to 1), c60.map { it.denomValue to it.discCount })

        val c200 = computeBetChipColumns(200L, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        assertEquals(listOf(200L to 1), c200.map { it.denomValue to it.discCount })

        val c500 = computeBetChipColumns(500L, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        assertEquals(listOf(200L to 2, 50L to 2), c500.map { it.denomValue to it.discCount })

        // Verify buildBetLaunchChipTrain matches exact rendered discs of computeHeroStackSplitForBet
        val base2000 = computeHeroChipStackColumns(2000L, bigBlind = 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L)

        val split60 = computeHeroStackSplitForBet(base2000, 2000L, true, true, 60L, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        val train60 = buildBetLaunchChipTrain(split60.betOutColumns, fallbackColor = Color(0xFF1E6BB8))
        assertEquals(listOf("50", "10"), train60.map { it.denomLabel })

        val split200 = computeHeroStackSplitForBet(base2000, 2000L, true, true, 200L, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        val train200 = buildBetLaunchChipTrain(split200.betOutColumns, fallbackColor = Color(0xFF1E6BB8))
        assertEquals(listOf("200"), train200.map { it.denomLabel })

        val split500 = computeHeroStackSplitForBet(base2000, 2000L, true, true, 500L, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        val train500 = buildBetLaunchChipTrain(split500.betOutColumns, fallbackColor = Color(0xFF1E6BB8))
        assertEquals(4, train500.size)

        val splitAllIn = computeHeroStackSplitForBet(base2000, 2000L, true, true, 2000L, smallBlind = 10L, bigBlind = 20L, maxBuyin = 2000L)
        val trainAllIn = buildBetLaunchChipTrain(splitAllIn.betOutColumns, fallbackColor = Color(0xFF1E6BB8))
        assertEquals(13, trainAllIn.size)

        val fallback = buildBetLaunchChipTrain(emptyList(), fallbackColor = Color(0xFFD99B26))
        assertEquals(1, fallback.size)
        assertEquals(Color(0xFFD99B26), fallback[0].chipColor)

        // Verify train timing invariants for 1, 2, 4, 13 chips
        for (n in listOf(1, 2, 4, 13)) {
            val timing = computeChipTrainTiming(chipCount = n)
            assertTrue("totalDurationMs=${timing.totalDurationMs} out of range for n=$n", timing.totalDurationMs in 240..560)
            var prevDelay = -1f
            for (i in 0 until n) {
                val d = timing.chipDelayFraction(i)
                assertTrue("delay not monotonic for n=$n i=$i", d > prevDelay)
                prevDelay = d
            }
            val lastEnd = timing.chipDelayFraction(n - 1) + timing.flightSpanFraction
            assertTrue("lastEnd=$lastEnd > 1.01 for n=$n", lastEnd <= 1.01f)
        }
    }

    @Test
    fun chipShuffleHandAndRifflePosesPreserveRealChipsAndInterleaveCleanly() {
        // Multi-denomination stack (2000 on 10/20) builds contrasting halves <= 5 each
        val base2000 = computeHeroChipStackColumns(2000L, bigBlind = 20L, minBuyin = 400L, maxBuyin = 2000L, smallBlind = 10L)
        val validLabels = base2000.map { formatChipDenomLabel(it.denomValue) }.toSet()
        val hand = buildChipShuffleHand(base2000)
        assertTrue(hand.left.size in 1..5)
        assertTrue(hand.right.size in 1..5)
        assertTrue(hand.totalCount <= 10)
        assertTrue(hand.left.all { it.denomLabel in validLabels })
        assertTrue(hand.right.all { it.denomLabel in validLabels })
        assertTrue(kotlin.math.abs(hand.left.size - hand.right.size) <= 1)

        // Single-denomination multi-chip stack splits evenly
        val singleCol = listOf(HeroChipStackColumn(Color(0xFF1E6BB8), discCount = 7, denomValue = 10L))
        val singleHand = buildChipShuffleHand(singleCol)
        assertEquals(4, singleHand.left.size)
        assertEquals(3, singleHand.right.size)
        assertFalse(singleHand.isSingleChipRoll)

        // 1-chip stack triggers knuckle roll
        val oneChip = listOf(HeroChipStackColumn(Color(0xFF1E6BB8), discCount = 1, denomValue = 10L))
        val rollHand = buildChipShuffleHand(oneChip)
        assertTrue(rollHand.isSingleChipRoll)
        for (p in listOf(0f, 0.5f, 1f)) {
            val poses = computeChipShuffleDiscPoses(rollHand, p, chipRadius = 19f, stepY = 3.5f)
            assertEquals(1, poses.size)
        }

        // Split phase (p = 0.20): left negative X, right positive X
        val splitPoses = computeChipShuffleDiscPoses(hand, 0.20f, chipRadius = 19f, stepY = 3.5f)
        assertEquals(hand.totalCount, splitPoses.size)
        assertTrue(splitPoses.any { it.offsetX < -10f })
        assertTrue(splitPoses.any { it.offsetX > 10f })

        // Lift phase (p = 0.38): elevated V-tent
        val liftPoses = computeChipShuffleDiscPoses(hand, 0.38f, chipRadius = 19f, stepY = 3.5f)
        assertTrue(liftPoses.all { it.liftAmount > 5f })

        // Interleave phase (p = 0.65): drawn strictly bottom-to-top
        val interleavePoses = computeChipShuffleDiscPoses(hand, 0.65f, chipRadius = 19f, stepY = 3.5f)
        assertEquals(hand.totalCount, interleavePoses.size)

        // Settle phase (p = 0.95): converged cleanly to offsetX == 0
        val settlePoses = computeChipShuffleDiscPoses(hand, 0.95f, chipRadius = 19f, stepY = 3.5f)
        assertTrue(settlePoses.all { it.offsetX == 0f })
        assertEquals(1, settlePoses.count { it.showDenomLabel })

        // Pop-out envelope lifts smoothly on entry, stays raised across held loops, drops cleanly on release
        assertEquals(0f, computeChipShufflePopFactor(0, 0f, isHolding = true), 1e-4f)
        assertEquals(1f, computeChipShufflePopFactor(0, 0.5f, isHolding = true), 1e-4f)
        assertEquals(1f, computeChipShufflePopFactor(1, 0.05f, isHolding = true), 1e-4f)
        assertTrue(computeChipShufflePopFactor(0, 0.90f, isHolding = false) < 1f)
        assertEquals(0f, computeChipShufflePopFactor(0, 1.0f, isHolding = false), 1e-4f)

        // In-place wheel/pre-bet hold shuffle never pops vertically
        for (p in listOf(0f, 0.5f, 0.9f, 1f)) {
            assertEquals(0f, computeChipShufflePopFactor(0, p, isHolding = true, inPlace = true), 1e-4f)
            assertEquals(0f, computeChipShufflePopFactor(1, p, isHolding = false, inPlace = true), 1e-4f)
        }

        // Hold-to-shuffle gate for betting wheel & pre-bet chip
        assertFalse(shouldTriggerWheelHoldShuffle(WHEEL_HOLD_SHUFFLE_MS - 1, 0f, 14f, isMoving = false, canShuffle = true))
        assertTrue(shouldTriggerWheelHoldShuffle(WHEEL_HOLD_SHUFFLE_MS, 4f, 14f, isMoving = false, canShuffle = true))
        assertFalse(shouldTriggerWheelHoldShuffle(WHEEL_HOLD_SHUFFLE_MS, 15f, 14f, isMoving = false, canShuffle = true))
        assertFalse(shouldTriggerWheelHoldShuffle(WHEEL_HOLD_SHUFFLE_MS, 4f, 14f, isMoving = true, canShuffle = true))
        assertFalse(shouldTriggerWheelHoldShuffle(WHEEL_HOLD_SHUFFLE_MS, 4f, 14f, isMoving = false, canShuffle = false))

        // Tier 1 reserved floor ensures Muck / Show All, RIT, and Rabbit Hunt clear Hero's chip stacks
        assertEquals(0f, computeMinTier1HeightDp(false, false, false, false, false), 1e-4f)
        assertEquals(44f, computeMinTier1HeightDp(false, false, false, false, true), 1e-4f)
        assertEquals(52f, computeMinTier1HeightDp(true, false, false, false, true), 1e-4f)
        assertEquals(74f, computeMinTier1HeightDp(false, true, false, false, true), 1e-4f)
        assertEquals(74f, computeMinTier1HeightDp(false, false, true, false, true), 1e-4f)
        assertEquals(108f, computeMinTier1HeightDp(false, true, false, true, true), 1e-4f)
    }

    @Test
    fun proCardFaceMetricsPreventOverlapAcrossAllCardSizes() {
        val mini = computeProCardFaceMetrics(widthDp = 24f, heightDp = 34f, isTen = false)
        assertTrue(mini.isMiniCentered)
        assertFalse(mini.showCenterSuit)

        for ((w, h) in listOf(46f to 66f, 58f to 84f, 74f to 106f, 92f to 122f, 115f to 156f)) {
            val ace = computeProCardFaceMetrics(widthDp = w, heightDp = h, isTen = false)
            val ten = computeProCardFaceMetrics(widthDp = w, heightDp = h, isTen = true)
            val expectCenter = w >= 54f
            assertFalse(ace.isMiniCentered)
            assertFalse(ten.isMiniCentered)
            assertEquals("Center suit visibility mismatch on ${w}x$h", expectCenter, ace.showCenterSuit)
            assertEquals("Center suit visibility mismatch on ${w}x$h", expectCenter, ten.showCenterSuit)
            assertTrue("10 should be slightly smaller than A on ${w}x$h", ten.rankFontSp < ace.rankFontSp)
            assertTrue("10 should have tighter negative kerning on ${w}x$h", ten.rankLetterSpacingEm < ace.rankLetterSpacingEm)
            assertEquals("Suit size must be uniform across ranks on ${w}x$h", ace.suitSizeDp, ten.suitSizeDp, 1e-4f)
            for (m in listOf(ace, ten)) {
                val cornerBlockHeight = m.rankFontSp + m.indexGapDp + m.suitSizeDp
                val topIndexBottom = m.padVerticalDp + cornerBlockHeight
                val bottomIndexTop = h - m.padVerticalDp - cornerBlockHeight
                val leftColRight = m.padHorizontalDp + m.indexColumnWidthDp
                val rightColLeft = w - m.padHorizontalDp - m.indexColumnWidthDp
                assertTrue("Vertical overlap on ${w}x$h: topIndexBottom=$topIndexBottom bottomIndexTop=$bottomIndexTop", topIndexBottom < bottomIndexTop)
                assertTrue("Horizontal overlap on ${w}x$h: leftColRight=$leftColRight rightColLeft=$rightColLeft", leftColRight < rightColLeft)

                if (m.showCenterSuit) {
                    val centerTop = (h - m.suitSizeDp) / 2f
                    val centerBottom = centerTop + m.suitSizeDp
                    val centerLeft = (w - m.suitSizeDp) / 2f
                    val centerRight = centerLeft + m.suitSizeDp
                    assertTrue("Top index overlaps center suit on ${w}x$h: topIndexBottom=$topIndexBottom centerTop=$centerTop", topIndexBottom < centerTop)
                    assertTrue("Center suit overlaps bottom index on ${w}x$h: centerBottom=$centerBottom bottomIndexTop=$bottomIndexTop", centerBottom < bottomIndexTop)
                    assertTrue("Left index overlaps center suit on ${w}x$h: leftColRight=$leftColRight centerLeft=$centerLeft", leftColRight < centerLeft)
                    assertTrue("Center suit overlaps right index on ${w}x$h: centerRight=$centerRight rightColLeft=$rightColLeft", centerRight < rightColLeft)
                }
            }
        }
    }
}
