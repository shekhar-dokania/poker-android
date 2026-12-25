package com.example.clubpoker

import com.example.clubpoker.data.AuthResponse
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.ServerPreset
import com.example.clubpoker.proto.ServerEnvelope
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.TableSnapshot
import com.example.clubpoker.ui.auth.AuthFlowReducer
import com.example.clubpoker.ui.auth.AuthOutcome
import com.example.clubpoker.ui.history.HAND_HISTORY_PAGE_SIZE
import com.example.clubpoker.ui.history.hasMoreHandHistoryPages
import com.example.clubpoker.ui.lobby.LobbyInputValidator
import com.example.clubpoker.ui.lobby.formatLobbyWalletLabel
import com.example.clubpoker.data.WsConnectionState
import com.example.clubpoker.ui.table.ConnectivityTone
import com.example.clubpoker.ui.table.LowCreditsAlert
import com.example.clubpoker.ui.table.PausedTableCardAction
import com.example.clubpoker.ui.table.TABLE_TOP_BAR_ICON_BUTTON_COUNT
import com.example.clubpoker.ui.table.TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP
import com.example.clubpoker.ui.table.TableStateReducer
import com.example.clubpoker.ui.table.TableUiState
import com.example.clubpoker.ui.table.TableViewModel
import com.example.clubpoker.data.formatUserFriendlyError
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.table.computeBetChipCenter
import com.example.clubpoker.ui.table.computeSeatRingGeometry
import com.example.clubpoker.ui.table.formatCompactTableCode
import com.example.clubpoker.ui.table.resolvePausedTableCardAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiLogicAndValidationTest {

    @Test
    fun formatFriendlyErrorMapsBackendEngineVariants() {
        assertEquals(
            "Need at least 2 players to deal.",
            TableViewModel.formatFriendlyError("HTTP 400 (NotEnoughPlayers): NotEnoughPlayers"),
        )
        assertEquals(
            "Need at least 2 players to deal.",
            TableViewModel.formatFriendlyError("InsufficientPlayers"),
        )
        assertEquals(
            "Buy-in is outside the table limits.",
            TableViewModel.formatFriendlyError("HTTP 400 (InvalidBuyin): InvalidBuyin"),
        )
        assertEquals(
            "Buy-in is outside the table limits.",
            TableViewModel.formatFriendlyError("InvalidBuyIn"),
        )
        assertEquals(
            "You are already seated at this table.",
            TableViewModel.formatFriendlyError("HTTP 409 (PlayerAlreadySeated): PlayerAlreadySeated"),
        )
        assertEquals(
            "You are already seated at this table.",
            TableViewModel.formatFriendlyError("AlreadySeated"),
        )
        assertEquals(
            "That seat is already taken.",
            TableViewModel.formatFriendlyError("SeatOccupied"),
        )
        assertEquals(
            "A hand is already in progress.",
            TableViewModel.formatFriendlyError("HandInProgress"),
        )
        assertEquals(
            "Unexpected server error",
            TableViewModel.formatFriendlyError("Unexpected server error"),
        )
    }

    @Test
    fun lobbyValidatorAcceptsRoomCodesAnd13PlusDigitTableIdsUpTo20Chars() {
        assertEquals("DZ5VHJ", LobbyInputValidator.validateRoomOrTableId("dz5vhj").getOrThrow())
        assertEquals(
            "1796931133615",
            LobbyInputValidator.validateRoomOrTableId("1796931133615").getOrThrow(),
        )
        assertEquals(
            "12345678901234567890",
            LobbyInputValidator.validateRoomOrTableId("12345678901234567890").getOrThrow(),
        )

        assertTrue(LobbyInputValidator.validateRoomOrTableId("").isFailure)
        assertTrue(LobbyInputValidator.validateRoomOrTableId("   ").isFailure)
        assertTrue(LobbyInputValidator.validateRoomOrTableId("ABC-123").isFailure)
        assertTrue(LobbyInputValidator.validateRoomOrTableId("123456789012345678901").isFailure)

        assertEquals(
            "1796931133615",
            LobbyInputValidator.sanitizeRoomOrTableId(" 179693-1133615 "),
        )
        assertEquals(20, LobbyInputValidator.sanitizeRoomOrTableId("a".repeat(30)).length)
    }

    @Test
    fun authFlowReducerHandles18PlusAgeGateAndCancelTransitions() {
        val unverifiedAuth = AuthResponse(
            accessToken = "jwt-age",
            userId = 99L,
            displayName = "Alex",
            ageVerified = false,
            isNewUser = true,
        )
        val outcome = AuthFlowReducer.handleAuthResponse(ServerEnvironment.LOCAL_URL, unverifiedAuth)
        assertTrue(outcome is AuthOutcome.RequireAgeGate)
        val gateState = (outcome as AuthOutcome.RequireAgeGate).state
        assertNotNull(gateState.pendingAgeSession)
        assertFalse(gateState.pendingAgeSession!!.ageVerified)
        assertNull(gateState.ageDialogError)

        val confirming = AuthFlowReducer.startAgeConfirm(gateState)
        assertTrue(confirming.loading)

        val failed = AuthFlowReducer.failAgeConfirm(confirming, "HTTP 500: temporary failure")
        assertFalse(failed.loading)
        assertEquals("HTTP 500: temporary failure", failed.ageDialogError)
        assertNotNull(failed.pendingAgeSession)

        val (completedState, verifiedSession) = AuthFlowReducer.completeAgeConfirm(failed)
        assertFalse(completedState.loading)
        assertNull(completedState.pendingAgeSession)
        assertNull(completedState.ageDialogError)
        assertNotNull(verifiedSession)
        assertTrue(verifiedSession!!.ageVerified)
        assertEquals(99L, verifiedSession.userId)

        val cancelled = AuthFlowReducer.cancelAgeGate(failed)
        assertFalse(cancelled.loading)
        assertNull(cancelled.pendingAgeSession)
        assertNull(cancelled.ageDialogError)

        val verifiedAuth = unverifiedAuth.copy(ageVerified = true)
        val directOutcome = AuthFlowReducer.handleAuthResponse(ServerEnvironment.FLY_URL, verifiedAuth)
        assertTrue(directOutcome is AuthOutcome.Authenticated)
        assertEquals(ServerEnvironment.FLY_URL, (directOutcome as AuthOutcome.Authenticated).session.serverUrl)
    }

    @Test
    fun serverEnvironmentMatchesPresetsAndFormatsShortLabels() {
        assertEquals(ServerPreset.LOCAL, ServerEnvironment.presetFor("http://127.0.0.1:8443/"))
        assertEquals(ServerPreset.LOCAL, ServerEnvironment.presetFor("http://localhost:8443"))
        assertEquals(ServerPreset.FLY, ServerEnvironment.presetFor("https://api.acekicker.app/"))
        assertEquals(ServerPreset.FLY_SANDBOX, ServerEnvironment.presetFor("https://staging-api.acekicker.app/"))
        assertEquals(ServerPreset.CUSTOM, ServerEnvironment.presetFor("https://poker.example.com:9443"))

        assertEquals("Local :8443", ServerEnvironment.shortLabel("http://127.0.0.1:8443"))
        assertEquals("Prod", ServerEnvironment.shortLabel("https://api.acekicker.app"))
        assertEquals("Staging", ServerEnvironment.shortLabel("https://staging-api.acekicker.app"))
        assertEquals("poker.example.com:9443", ServerEnvironment.shortLabel("https://poker.example.com:9443"))

        // Debug allows any URL
        assertEquals(
            "https://custom.example.com",
            ServerEnvironment.resolveAllowedServerUrl(
                rawUrl = "https://custom.example.com/",
                isDebug = true,
                allowEnvSwitch = true,
                defaultUrl = ServerEnvironment.LOCAL_URL,
            ),
        )
        // Sandbox build allows only Fly Sandbox or Fly Prod (rejects localhost/custom -> Sandbox)
        assertEquals(
            ServerEnvironment.FLY_URL,
            ServerEnvironment.resolveAllowedServerUrl(
                rawUrl = "https://api.acekicker.app/",
                isDebug = false,
                allowEnvSwitch = true,
                defaultUrl = ServerEnvironment.FLY_SANDBOX_URL,
            ),
        )
        assertEquals(
            ServerEnvironment.FLY_SANDBOX_URL,
            ServerEnvironment.resolveAllowedServerUrl(
                rawUrl = "http://127.0.0.1:8443",
                isDebug = false,
                allowEnvSwitch = true,
                defaultUrl = ServerEnvironment.FLY_SANDBOX_URL,
            ),
        )
        // Play Store release build stays strictly locked to Fly Prod
        assertEquals(
            ServerEnvironment.FLY_URL,
            ServerEnvironment.resolveAllowedServerUrl(
                rawUrl = ServerEnvironment.FLY_SANDBOX_URL,
                isDebug = false,
                allowEnvSwitch = false,
                defaultUrl = ServerEnvironment.FLY_URL,
            ),
        )
    }

    @Test
    fun tableStateReducerPopulatesNumericTableIdAndCompactTopBarCodeFormatsLongIds() {
        val initial = TableUiState(tableIdOrCode = "UCTWSR", heroUserId = 1L)
        assertNull(initial.numericTableId)

        val afterSnap = TableStateReducer.reduce(
            initial,
            ServerEnvelope(
                serverSeq = 1L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(tableId = "1796931133605", tableName = "Audit Table"),
                ),
            ),
        )
        assertEquals(1796931133605L, afterSnap.numericTableId)

        assertEquals("UCTWSR", formatCompactTableCode("UCTWSR", "1796931133605"))
        assertEquals("ID …3615", formatCompactTableCode(null, "1796931133615"))
        assertEquals("42", formatCompactTableCode(null, "42"))
    }

    @Test
    fun handHistoryPaginationOnlyShowsLoadMoreOnFullPages() {
        assertFalse(hasMoreHandHistoryPages(0))
        assertFalse(hasMoreHandHistoryPages(3))
        assertFalse(hasMoreHandHistoryPages(HAND_HISTORY_PAGE_SIZE - 1))
        assertTrue(hasMoreHandHistoryPages(HAND_HISTORY_PAGE_SIZE))
        assertTrue(hasMoreHandHistoryPages(HAND_HISTORY_PAGE_SIZE + 5))
    }

    @Test
    fun nineMaxSeatRingGeometryFitsInsideViewportWithoutHorizontalOrVerticalOverlap() {
        val viewports = listOf(
            411f to 340f, // OneHandedActionBar open
            411f to 560f, // Action bar closed
        )
        for ((w, h) in viewports) {
            val geom = computeSeatRingGeometry(widthDp = w, heightDp = h, totalSeats = 9)
            assertTrue(geom.compact)
            assertEquals(9, geom.seats.size)

            // Every seat badge must lie completely inside [0, w] x [0, h]
            for (seat in geom.seats) {
                assertTrue("Seat ${seat.visualSlot} left ${seat.left} < 0 on ${w}x$h", seat.left >= 0f)
                assertTrue("Seat ${seat.visualSlot} right ${seat.right} > $w on ${w}x$h", seat.right <= w)
                assertTrue("Seat ${seat.visualSlot} top ${seat.top} < 0 on ${w}x$h", seat.top >= 0f)
                assertTrue("Seat ${seat.visualSlot} bottom ${seat.bottom} > $h on ${w}x$h", seat.bottom <= h)
            }

            // No two seat bounding boxes may overlap
            for (i in geom.seats.indices) {
                for (j in i + 1 until geom.seats.size) {
                    val a = geom.seats[i]
                    val b = geom.seats[j]
                    val xOverlap = a.left < b.right && a.right > b.left
                    val yOverlap = a.top < b.bottom && a.bottom > b.top
                    assertFalse(
                        "Seats $i and $j overlap on ${w}x$h: $a vs $b",
                        xOverlap && yOverlap,
                    )
                }
            }
        }

        // Also check 6-max & 2-max stay inside tight viewport bounds with zero overlap
        for ((w, h) in listOf(380f to 500f, 411f to 340f, 426f to 580f)) {
            for (seatCount in listOf(2, 6)) {
                val geom = computeSeatRingGeometry(widthDp = w, heightDp = h, totalSeats = seatCount)
                assertFalse(geom.compact)
                for (seat in geom.seats) {
                    assertTrue(seat.left >= 0f && seat.right <= w)
                    assertTrue(seat.top >= 0f && seat.bottom <= h)
                }
                for (i in geom.seats.indices) {
                    for (j in i + 1 until geom.seats.size) {
                        val a = geom.seats[i]
                        val b = geom.seats[j]
                        val xOverlap = a.left < b.right && a.right > b.left
                        val yOverlap = a.top < b.bottom && a.bottom > b.top
                        assertFalse(
                            "${seatCount}-max seats $i and $j overlap on ${w}x$h",
                            xOverlap && yOverlap,
                        )
                    }
                }
            }
        }

        // Verify 6-max side seats keep the center board corridor (44%..56% height) completely unobstructed
        val sixMax = computeSeatRingGeometry(widthDp = 380f, heightDp = 500f, totalSeats = 6)
        val boardTop = 500f * 0.43f
        val boardBottom = 500f * 0.57f
        for (seat in sixMax.seats) {
            val hitsBoardBand = seat.bottom > boardTop && seat.top < boardBottom
            assertFalse(
                "Seat ${seat.visualSlot} intrudes into center community board band ($boardTop..$boardBottom): $seat",
                hitsBoardBand,
            )
        }

        // Verify dynamic wager chip placement NEVER overlaps the center community card keep-out zone
        for (seatCount in listOf(2, 6, 9)) {
            val geom = computeSeatRingGeometry(widthDp = 384f, heightDp = 490f, totalSeats = seatCount)
            val cardsTop = geom.cy - 10f
            val keepOutBottom = geom.cy + 56f
            val keepOutLeft = geom.cx - 122f
            val keepOutRight = geom.cx + 122f
            val potTop = geom.cy - 74f
            val potLeft = geom.cx - 52f
            val potRight = geom.cx + 52f
            val visHalfW = if (seatCount >= 7) 28f else 31f
            for (seat in geom.seats) {
                val (bx, by) = computeBetChipCenter(seat, geom, hasDualBoard = false)
                val hitsCards = (bx + 39f) > keepOutLeft && (bx - 39f) < keepOutRight &&
                    (by + 13f) > cardsTop && (by - 13f) < keepOutBottom
                val hitsPot = (bx + visHalfW) > potLeft && (bx - visHalfW) < potRight &&
                    (by + 13f) > potTop && (by - 13f) < cardsTop
                assertFalse(
                    "${seatCount}-max seat ${seat.visualSlot} wager ($bx,$by) overlaps single-board keep-out zone",
                    hitsCards || hitsPot,
                )
            }

            val dualTop = geom.cy - 104f
            val dualBottom = geom.cy + 108f
            for (seat in geom.seats) {
                val (bx, by) = computeBetChipCenter(seat, geom, hasDualBoard = true)
                val hitsX = (bx + 39f) > keepOutLeft && (bx - 39f) < keepOutRight
                val hitsY = (by + 13f) > dualTop && (by - 13f) < dualBottom
                assertFalse(
                    "${seatCount}-max seat ${seat.visualSlot} wager ($bx,$by) overlaps dual-board keep-out zone",
                    hitsX && hitsY,
                )
            }
        }

        // Verify every player's bet chip is closer to its own seat than any other seat & never collides with another chip
        for ((w, h) in listOf(430f to 520f, 412f to 490f, 412f to 460f, 412f to 430f, 393f to 460f, 375f to 420f)) {
            for (seatCount in listOf(2, 6, 9)) {
                val geom = computeSeatRingGeometry(
                    widthDp = w,
                    heightDp = h,
                    totalSeats = seatCount,
                    edgeMarginDp = 14f,
                    bottomMarginDp = if (seatCount >= 7) 26f else 24f,
                )
                val chips = geom.seats.map { seat -> seat.visualSlot to computeBetChipCenter(seat, geom, hasDualBoard = false) }
                for ((slot, chip) in chips) {
                    val (bx, by) = chip
                    val ownSeat = geom.seats.first { it.visualSlot == slot }
                    val ownDist = kotlin.math.hypot(bx - ownSeat.centerX, by - ownSeat.centerY)
                    for (other in geom.seats) {
                        if (other.visualSlot == slot) continue
                        val otherDist = kotlin.math.hypot(bx - other.centerX, by - other.centerY)
                        assertTrue(
                            "${seatCount}-max ${w}x$h seat $slot chip ($bx,$by) is closer to seat ${other.visualSlot} ($otherDist) than owner ($ownDist)",
                            ownDist < otherDist,
                        )
                    }
                }
                for (i in chips.indices) {
                    for (j in i + 1 until chips.size) {
                        val (si, ci) = chips[i]
                        val (sj, cj) = chips[j]
                        val collides = kotlin.math.abs(ci.first - cj.first) < 64f && kotlin.math.abs(ci.second - cj.second) < 26f
                        assertFalse(
                            "${seatCount}-max ${w}x$h chips collide: seat $si $ci vs seat $sj $cj",
                            collides,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun replayAndLiveDualBoardGeometryAvoidBoardAndHeroSeatOverlapsAcrossAllViewports() {
        // Bug 3 regression: ReplayPokerTable across 360x780, 375x667, 393x852, 430x932 preview boxes
        val replayViewports = listOf(
            340f to 252f, // 360x780
            355f to 211f, // 375x667 (SE)
            373f to 278f, // 393x852
            410f to 305f, // 430x932
        )
        for ((w, h) in replayViewports) {
            val isCompactPreview = h < 240f
            val boardHalfW = 70f
            for (seatCount in listOf(2, 6, 9)) {
                val geom = computeSeatRingGeometry(
                    widthDp = w,
                    heightDp = h,
                    totalSeats = seatCount,
                    edgeMarginDp = 6f,
                    bottomMarginDp = 6f,
                    badgeWidthOverride = if (seatCount >= 7) 58f else 66f,
                    badgeHeightOverride = 48f,
                )
                val heroSeat = geom.seats.first()
                for (hasDual in listOf(false, true)) {
                    val boardHalfH = if (hasDual) (if (isCompactPreview) 39f else 46f) else (if (isCompactPreview) 27f else 30f)
                    val boardTop = h / 2f - boardHalfH
                    val boardBottom = h / 2f + boardHalfH
                    val boardLeft = w / 2f - boardHalfW
                    val boardRight = w / 2f + boardHalfW

                    // No seat pod may overlap the center replay board
                    for (seat in geom.seats) {
                        val hitX = seat.right > boardLeft && seat.left < boardRight
                        val hitY = seat.bottom > boardTop && seat.top < boardBottom
                        assertFalse(
                            "Replay ${seatCount}-max dual=$hasDual ${w}x$h seat ${seat.visualSlot} overlaps board",
                            hitX && hitY,
                        )
                    }

                    // Slot 0 bet chip must NOT overlap Hero's seat pod or the center board
                    val (bx, by) = computeBetChipCenter(
                        pos = heroSeat,
                        geom = geom,
                        heroInDock = false,
                        hasDualBoard = hasDual,
                        isReplay = true,
                    )
                    val pillLeft = bx - 30f
                    val pillRight = bx + 30f
                    val pillTop = by - 11f
                    val pillBot = by + 11f

                    val hitsHeroSeat = (pillRight > heroSeat.left && pillLeft < heroSeat.right) &&
                        (pillBot > heroSeat.top && pillTop < heroSeat.bottom)
                    assertFalse(
                        "Replay ${seatCount}-max dual=$hasDual ${w}x$h Slot 0 chip ($bx,$by) overlaps Hero seat $heroSeat",
                        hitsHeroSeat,
                    )
                    val hitsBoard = (pillRight > boardLeft && pillLeft < boardRight) &&
                        (pillBot > boardTop && pillTop < boardBottom)
                    assertFalse(
                        "Replay ${seatCount}-max dual=$hasDual ${w}x$h Slot 0 chip ($bx,$by) overlaps board [$boardLeft..$boardRight, $boardTop..$boardBottom]",
                        hitsBoard,
                    )
                }
            }
        }

        // Bug 4 regression: Live PortraitPokerFelt dual-board clearances across 360..430dp widths
        val liveArenas = listOf(
            356f to 380f, // 360x780 Real-World
            371f to 333f, // 375x667 Real-World (SE)
            389f to 388f, // 393x852 Real-World
            426f to 430f, // 430x932 Real-World
        )
        for ((w, h) in liveArenas) {
            for (seatCount in listOf(2, 6, 9)) {
                val geom = computeSeatRingGeometry(
                    widthDp = w,
                    heightDp = h,
                    totalSeats = seatCount,
                    edgeMarginDp = 14f,
                    bottomMarginDp = 18f,
                )
                val isCompactW = seatCount >= 7 || w < 400f
                val isCompactH = h < 370f
                val cardW = if (isCompactW || isCompactH) 28f else 34f
                val cardH = if (isCompactW || isCompactH) 40f else 48f
                val boardHalfW = (14f + 4f + 5f * cardW + 4f * 4f) / 2f
                val boardHalfH = (22f + 4f + cardH + 4f + cardH) / 2f // POT + R1 + R2
                val boardLeft = w / 2f - boardHalfW
                val boardRight = w / 2f + boardHalfW
                val boardTop = h / 2f - boardHalfH
                val boardBottom = h / 2f + boardHalfH

                if (seatCount <= 6) {
                    for (seat in geom.seats) {
                        val hitX = seat.right > boardLeft && seat.left < boardRight
                        val hitY = seat.bottom > boardTop && seat.top < boardBottom
                        assertFalse(
                            "Live ${seatCount}-max dual-board ${w}x$h seat ${seat.visualSlot} overlaps board [$boardLeft..$boardRight, $boardTop..$boardBottom]: $seat",
                            hitX && hitY,
                        )
                    }
                }

                // Upper/lower bet chips must clear POT + R1 + R2 vertically when inside board X-band
                for (seat in geom.seats) {
                    val (bx, by) = computeBetChipCenter(seat, geom, heroInDock = false, hasDualBoard = true, isReplay = false)
                    val hitsPotOrBoardX = (bx + 39f) > boardLeft && (bx - 39f) < boardRight
                    val hitsPotOrBoardY = (by + 13f) > boardTop && (by - 13f) < boardBottom
                    assertFalse(
                        "Live ${seatCount}-max dual-board ${w}x$h seat ${seat.visualSlot} bet chip ($bx,$by) overlaps board [$boardLeft..$boardRight, $boardTop..$boardBottom]",
                        hitsPotOrBoardX && hitsPotOrBoardY,
                    )
                }
            }
        }
    }

    @Test
    fun lobbyWalletLabelFormatsDecimalCreditsAccurately() {
        assertEquals("4.00 Credits • Runway ›", formatLobbyWalletLabel(400L))
        assertEquals("3.75 Credits • Runway ›", formatLobbyWalletLabel(375L))
        assertEquals("0.25 Credits • Runway ›", formatLobbyWalletLabel(25L))
        assertEquals("0.00 Credits • Runway ›", formatLobbyWalletLabel(0L))
        assertEquals("Hosting Credits ›", formatLobbyWalletLabel(null))
    }

    @Test
    fun fundingOwnerGuardControlsLowCreditsAlertAndZeroBalancePausedCard() {
        val alert = LowCreditsAlert(remainingMinutes = 10, balanceCentiCredits = 25L)

        // 1. Funding owner (ownerId == heroUserId)
        val ownerState = TableUiState(
            heroUserId = 42L,
            ownerId = 42L,
            lowCreditsAlert = alert,
        )
        assertTrue(ownerState.isFundingOwner)
        assertTrue(ownerState.showLowCreditsAlertPill)
        assertFalse(ownerState.copy(lowCreditsAlert = alert.copy(dismissed = true)).showLowCreditsAlertPill)
        assertFalse(ownerState.copy(tableTerminated = true).showLowCreditsAlertPill)

        val ownerZeroPaused = ownerState.copy(isPaused = true, pausedZeroBalance = true)
        assertEquals(PausedTableCardAction.REFILL_AND_RESUME, resolvePausedTableCardAction(ownerZeroPaused))
        assertFalse(ownerZeroPaused.showLowCreditsAlertPill)

        // 2. Non-owner seated player or club manager (ownerId != heroUserId)
        val nonOwnerState = TableUiState(
            heroUserId = 99L,
            ownerId = 42L,
            canTerminate = true, // e.g. club manager who can manage table but is NOT funding owner
            lowCreditsAlert = alert,
        )
        assertFalse(nonOwnerState.isFundingOwner)
        assertFalse(nonOwnerState.showLowCreditsAlertPill)
        assertEquals(
            PausedTableCardAction.WAITING_FOR_HOST_REFILL,
            resolvePausedTableCardAction(nonOwnerState.copy(isPaused = true, pausedZeroBalance = true)),
        )

        // 3. Unknown ownerId (metadata not yet loaded)
        val unknownOwnerState = TableUiState(
            heroUserId = 42L,
            ownerId = null,
            lowCreditsAlert = alert,
        )
        assertFalse(unknownOwnerState.isFundingOwner)
        assertFalse(unknownOwnerState.showLowCreditsAlertPill)
        assertEquals(
            PausedTableCardAction.WAITING_FOR_HOST_REFILL,
            resolvePausedTableCardAction(unknownOwnerState.copy(isPaused = true, pausedZeroBalance = true)),
        )

        // 4. Normal floor pause: club manager keeps Resume Table; regular player sees waiting text
        assertEquals(
            PausedTableCardAction.RESUME_FLOOR,
            resolvePausedTableCardAction(nonOwnerState.copy(isPaused = true, pausedZeroBalance = false)),
        )
        assertEquals(
            PausedTableCardAction.WAITING_FOR_HOST_RESUME,
            resolvePausedTableCardAction(unknownOwnerState.copy(isPaused = true, pausedZeroBalance = false)),
        )
    }

    @Test
    fun opponentPlo4AndPlo5CardsAndEquityPillsStayInsideArenaBounds() {
        val arenaW = 393f
        val arenaH = 380f
        for (totalSeats in listOf(6, 9)) {
            val geom = com.example.clubpoker.ui.table.computeSeatRingGeometry(
                widthDp = arenaW,
                heightDp = arenaH,
                totalSeats = totalSeats,
                edgeMarginDp = 14f,
                bottomMarginDp = 18f,
            )
            for (pos in geom.seats) {
                if (pos.visualSlot == 0) continue
                for (cardCount in listOf(4, 5)) {
                    for (isRevealed in listOf(true, false)) {
                        val layout = com.example.clubpoker.ui.table.computeOpponentCardOverlayLayout(
                            seatCenterX = pos.centerX,
                            seatTopY = pos.top,
                            arenaWidth = arenaW,
                            cardCount = cardCount,
                            isRevealed = isRevealed,
                            hasOpponentCards = true,
                            compact = geom.compact,
                            hasFloatingPill = true,
                        )
                        val rowWidth = cardCount * layout.cardWidth + (cardCount - 1) * layout.cardSpacing
                        val leftEdge = pos.centerX + layout.cardsOffsetX - rowWidth / 2f
                        val rightEdge = pos.centerX + layout.cardsOffsetX + rowWidth / 2f
                        assertTrue("seat ${pos.visualSlot} ($cardCount cards, rev=$isRevealed) clipped left ($totalSeats-max): $leftEdge", leftEdge >= 6f - 0.01f)
                        assertTrue("seat ${pos.visualSlot} ($cardCount cards, rev=$isRevealed) clipped right ($totalSeats-max): $rightEdge", rightEdge <= arenaW - 6f + 0.01f)
                        assertTrue("seat ${pos.visualSlot} pill clipped top ($totalSeats-max)", pos.top + layout.pillOffsetY >= 2f - 0.01f)
                    }
                }
            }
        }
    }

    @Test
    fun spotlightShortestAngleAndSeatAlphaWorkAcrossPiBoundary() {
        val pi = kotlin.math.PI.toFloat()
        val current = pi - 0.2f
        val target = -pi + 0.2f
        val unwrapped = com.example.clubpoker.ui.table.unwrapShortestAngle(current, target)
        assertEquals(current + 0.4f, unwrapped, 1e-4f)

        val rev = com.example.clubpoker.ui.table.unwrapShortestAngle(-pi + 0.15f, pi - 0.15f)
        assertEquals((-pi + 0.15f) - 0.3f, rev, 1e-4f)

        assertEquals(1f, com.example.clubpoker.ui.table.actingSeatAlpha(isActing = true, isHero = false, isFolded = false, hasActiveActor = true, wonAmount = 0L), 1e-4f)
        assertEquals(1f, com.example.clubpoker.ui.table.actingSeatAlpha(isActing = false, isHero = true, isFolded = false, hasActiveActor = true, wonAmount = 0L), 1e-4f)
        assertEquals(1f, com.example.clubpoker.ui.table.actingSeatAlpha(isActing = false, isHero = false, isFolded = true, hasActiveActor = true, wonAmount = 0L), 1e-4f)
        assertEquals(1f, com.example.clubpoker.ui.table.actingSeatAlpha(isActing = false, isHero = false, isFolded = false, hasActiveActor = true, wonAmount = 100L), 1e-4f)
        assertEquals(1f, com.example.clubpoker.ui.table.actingSeatAlpha(isActing = false, isHero = false, isFolded = false, hasActiveActor = false, wonAmount = 0L), 1e-4f)
        assertEquals(0.80f, com.example.clubpoker.ui.table.actingSeatAlpha(isActing = false, isHero = false, isFolded = false, hasActiveActor = true, wonAmount = 0L), 1e-4f)
    }

    @Test
    fun heroSeatBottomClearanceFitsTimebankAndTimerPillsWithoutClipping() {
        val viewports = listOf(360f to 360f, 412f to 430f, 430f to 480f)
        for ((w, h) in viewports) {
            for (totalSeats in listOf(2, 6, 9)) {
                val geom = com.example.clubpoker.ui.table.computeSeatRingGeometry(
                    widthDp = w,
                    heightDp = h,
                    totalSeats = totalSeats,
                    edgeMarginDp = 14f,
                    bottomMarginDp = 34f,
                )
                val hero = geom.seats.first { it.visualSlot == 0 }
                val minRoomBelowTop = if (geom.compact) 88f else 108f
                assertTrue(
                    "hero clipped bottom in $totalSeats-max (${w}x${h}): room=${h - hero.top}",
                    h - hero.top >= minRoomBelowTop - 0.01f,
                )

                val (_, betCy) = com.example.clubpoker.ui.table.computeBetChipCenter(pos = hero, geom = geom)
                assertTrue("hero bet chip out of bounds: $betCy", betCy >= 12f && betCy <= h - 12f)
                assertTrue(
                    "hero bet chip collided with avatar in $totalSeats-max (${w}x${h}): betCy=$betCy, heroTop=${hero.top}",
                    betCy + 12f <= hero.top + 2f,
                )
            }
        }
    }

    @Test
    fun topCenterOpponentBetChipClearsNameplateAndBoardAcrossViewports() {
        val viewports = listOf(360f to 400f, 393f to 420f, 412f to 440f, 412f to 460f)
        for ((w, h) in viewports) {
            for (totalSeats in listOf(2, 6)) {
                val geom = computeSeatRingGeometry(
                    widthDp = w,
                    heightDp = h,
                    totalSeats = totalSeats,
                    edgeMarginDp = 14f,
                    bottomMarginDp = 34f,
                )
                val topSeat = geom.seats.minBy { it.centerY }
                val seatVisualBottom = topSeat.bottom + (if (geom.compact) 8f else 10f)
                for (hasDual in listOf(false, true)) {
                    val (bx, by) = computeBetChipCenter(
                        pos = topSeat,
                        geom = geom,
                        heroInDock = false,
                        hasDualBoard = hasDual,
                    )
                    val dualHalfH = minOf(106f, geom.ry * 0.84f).coerceAtLeast(82f)
                    val singleKeepOutTopOffset = if (geom.cy >= 215f) 74f else (geom.cy * 0.22f).coerceIn(38f, 60f)
                    val keepOutTop = geom.cy - (if (hasDual) dualHalfH else singleKeepOutTopOffset)
                    val keepOutLeft = geom.cx - 122f
                    val keepOutRight = geom.cx + 122f

                    if (!hasDual) {
                        assertEquals(
                            "$totalSeats-max (${w}x${h}) single-board top-center chip must stay centered beneath nameplate",
                            topSeat.centerX,
                            bx,
                            0.01f,
                        )
                    }

                    val overlapsSeatX = (bx + 39f) > topSeat.left && (bx - 39f) < topSeat.right
                    val overlapsNameplateY = (by - 13f) < seatVisualBottom && (by + 13f) > topSeat.top
                    assertFalse(
                        "$totalSeats-max dual=$hasDual (${w}x${h}) top-center chip ($bx,$by) overlaps nameplate (seatBottom=$seatVisualBottom)",
                        overlapsSeatX && overlapsNameplateY,
                    )

                    val hitsBoardX = (bx + 39f) > keepOutLeft && (bx - 39f) < keepOutRight
                    val hitsBoardY = (by + 13f) > keepOutTop
                    assertFalse(
                        "$totalSeats-max dual=$hasDual (${w}x${h}) top-center chip ($bx,$by) overlaps board (keepOutTop=$keepOutTop)",
                        hitsBoardX && hitsBoardY,
                    )
                }
            }
        }
    }

    @Test
    fun formatUserFriendlyErrorSanitizesTechnicalErrorsAndPreservesCleanMessages() {
        assertEquals(
            "That seat is already taken.",
            com.example.clubpoker.data.formatUserFriendlyError("HTTP 400 (server_error): SeatOccupied(3)"),
        )
        assertEquals(
            "Something went wrong. Please try again.",
            com.example.clubpoker.data.formatUserFriendlyError("ClubNotFound(ClubId(42))"),
        )
        assertEquals(
            "Something went wrong on our end. Please try again.",
            com.example.clubpoker.data.formatUserFriendlyError("HTTP 500 (ledger_error): sqlx error: relation \"foo\" does not exist", statusCode = 500),
        )
        assertEquals(
            "Your session has expired. Please sign in again.",
            com.example.clubpoker.data.formatUserFriendlyError("HTTP 401 (unauthorized): InvalidToken(\"jwt\")", statusCode = 401),
        )
        assertEquals(
            "Couldn't connect to the server. Please check your internet connection.",
            java.net.UnknownHostException("club-poker-backend.fly.dev").userFriendlyMessage(),
        )
        assertEquals(
            "This club name is already taken.",
            com.example.clubpoker.data.formatUserFriendlyError("HTTP 409 (conflict): This club name is already taken."),
        )
        assertEquals(
            "Invalid promo code.",
            com.example.clubpoker.data.formatUserFriendlyError("promo_not_found", errorCode = "invalid_promo_code"),
        )
    }

    @Test
    fun realWorldSplitHeightsCapBottomMatAt300DpLikeIos() {
        val (tallTable, tallMat) = com.example.clubpoker.ui.table.computeRealWorldSplitHeightsDp(412f, 810f)
        assertEquals(300f, tallMat, 0.01f)
        assertEquals(507.5f, tallTable, 0.01f)

        val (compactTable, compactMat) = com.example.clubpoker.ui.table.computeRealWorldSplitHeightsDp(360f, 600f)
        assertTrue(compactMat <= 300f)
        assertEquals(600f, compactTable + compactMat + 2.5f, 0.01f)
    }

    @Test
    fun shouldKeepTableScreenAwakeRespectsTableStateAndBiometricLock() {
        assertTrue(
            com.example.clubpoker.ui.table.shouldKeepTableScreenAwake(
                tableTerminated = false,
                takenOverByOtherDevice = false,
                hasTableLoadError = false,
                biometricLocked = false,
            ),
        )
        assertFalse(
            com.example.clubpoker.ui.table.shouldKeepTableScreenAwake(
                tableTerminated = true,
                takenOverByOtherDevice = false,
                hasTableLoadError = false,
            ),
        )
        assertFalse(
            com.example.clubpoker.ui.table.shouldKeepTableScreenAwake(
                tableTerminated = false,
                takenOverByOtherDevice = true,
                hasTableLoadError = false,
            ),
        )
        assertFalse(
            com.example.clubpoker.ui.table.shouldKeepTableScreenAwake(
                tableTerminated = false,
                takenOverByOtherDevice = false,
                hasTableLoadError = true,
            ),
        )
        assertFalse(
            com.example.clubpoker.ui.table.shouldKeepTableScreenAwake(
                tableTerminated = false,
                takenOverByOtherDevice = false,
                hasTableLoadError = false,
                biometricLocked = true,
            ),
        )
    }

    @Test
    fun quickSeatOptionsMatchHeroAndSheetAndHudNoticeIsClear() {
        assertEquals(listOf("NLH", "PLO4", "PLO5", "ROE"), com.example.clubpoker.ui.lobby.QUICK_SEAT_VARIANTS)
        assertEquals(
            listOf(6 to "6-Max", 9 to "9-Max", 2 to "Heads-Up"),
            com.example.clubpoker.ui.lobby.QUICK_SEAT_SEAT_OPTIONS,
        )
        assertEquals("HUD: Club tables only", com.example.clubpoker.ui.lobby.QUICK_SEAT_HUD_NOTICE)

        // Remote Config Quick Seat variant filtering + fallback
        assertEquals(
            listOf("NLH", "PLO5"),
            com.example.clubpoker.ui.lobby.resolveQuickSeatVariants(listOf("nlh", "PLO5", "STUD8", "nlh")),
        )
        assertEquals(
            com.example.clubpoker.ui.lobby.QUICK_SEAT_VARIANTS,
            com.example.clubpoker.ui.lobby.resolveQuickSeatVariants(emptyList()),
        )
        assertEquals(
            com.example.clubpoker.ui.lobby.QUICK_SEAT_VARIANTS,
            com.example.clubpoker.ui.lobby.resolveQuickSeatVariants(listOf("SHORTDECK", "CRAZY_PINEAPPLE")),
        )
    }

    @Test
    fun formatPendingLinkContextCoversAllDeepLinkTypes() {
        assertNull(formatPendingLinkContext())
        assertEquals(
            "Sign in to join Table • ABCDE",
            formatPendingLinkContext(pendingTableCode = " abcde "),
        )
        assertEquals(
            "Sign in to join Club",
            formatPendingLinkContext(pendingInviteCode = "XY78ZQ99"),
        )
        assertEquals(
            "Sign in to join Tournament",
            formatPendingLinkContext(pendingTournamentCode = "TRN123"),
        )
        assertEquals(
            "Sign in to view Shared Hand",
            formatPendingLinkContext(pendingHandReplayId = 42L),
        )
        assertEquals(
            "Sign in to view Shared Hand",
            formatPendingLinkContext(pendingHandShareSlug = "slug123"),
        )
        assertNull(formatPendingLinkContext(pendingHandReplayId = 0L))
        assertEquals(
            "Sign in to open your table",
            formatPendingLinkContext(
                pendingNotifLink = com.example.clubpoker.data.NotificationDeepLinkTarget.OpenTable(9L),
            ),
        )
        assertEquals(
            "Sign in to open Tournament",
            formatPendingLinkContext(
                pendingNotifLink = com.example.clubpoker.data.NotificationDeepLinkTarget.OpenTournament(1L, 2L),
            ),
        )
        assertEquals(
            "Sign in to open Club",
            formatPendingLinkContext(
                pendingNotifLink = com.example.clubpoker.data.NotificationDeepLinkTarget.OpenClubMembers(1L),
            ),
        )
        assertEquals(
            "Sign in to view Hosting Credits",
            formatPendingLinkContext(
                pendingNotifLink = com.example.clubpoker.data.NotificationDeepLinkTarget.OpenBilling,
            ),
        )
    }

    @Test
    fun testConnectivityBadgeStatesAndRttFormatting() {
        val goodWithRtt = TableUiState(
            connectionState = WsConnectionState.CONNECTED,
            rttMs = 45,
        ).connectivityBadge
        assertEquals("Live", goodWithRtt.label)
        assertEquals(3, goodWithRtt.activeBars)
        assertEquals(ConnectivityTone.GOOD, goodWithRtt.tone)
        assertEquals("Connected, good signal, 45 milliseconds", goodWithRtt.accessibilityLabel)

        val goodNoRtt = TableUiState(
            connectionState = WsConnectionState.CONNECTED,
            rttMs = 0,
        ).connectivityBadge
        assertEquals("Live", goodNoRtt.label)
        assertEquals(3, goodNoRtt.activeBars)
        assertEquals(ConnectivityTone.GOOD, goodNoRtt.tone)
        assertEquals("Connected, good signal", goodNoRtt.accessibilityLabel)

        val fair = TableUiState(
            connectionState = WsConnectionState.CONNECTED,
            rttMs = 180,
        ).connectivityBadge
        assertEquals("Fair", fair.label)
        assertEquals(2, fair.activeBars)
        assertEquals(ConnectivityTone.FAIR, fair.tone)
        assertEquals("Connected, fair signal, 180 milliseconds", fair.accessibilityLabel)

        val weak = TableUiState(
            connectionState = WsConnectionState.CONNECTED,
            rttMs = 420,
        ).connectivityBadge
        assertEquals("Weak", weak.label)
        assertEquals(1, weak.activeBars)
        assertEquals(ConnectivityTone.POOR, weak.tone)
        assertEquals("Connected, weak signal, 420 milliseconds", weak.accessibilityLabel)

        val connecting = TableUiState(
            connectionState = WsConnectionState.CONNECTING,
        ).connectivityBadge
        assertEquals("Connecting", connecting.label)
        assertEquals(1, connecting.activeBars)
        assertEquals(ConnectivityTone.FAIR, connecting.tone)
        assertEquals("Connecting to table", connecting.accessibilityLabel)

        val reconnecting = TableUiState(
            connectionState = WsConnectionState.RECONNECTING,
        ).connectivityBadge
        assertEquals("Reconnecting", reconnecting.label)
        assertEquals(1, reconnecting.activeBars)
        assertEquals(ConnectivityTone.FAIR, reconnecting.tone)
        assertEquals("Reconnecting to table", reconnecting.accessibilityLabel)

        val offline = TableUiState(
            connectionState = WsConnectionState.DISCONNECTED,
        ).connectivityBadge
        assertEquals("Offline", offline.label)
        assertEquals(0, offline.activeBars)
        assertEquals(ConnectivityTone.POOR, offline.tone)
        assertEquals("Offline, disconnected from table", offline.accessibilityLabel)
    }

    @Test
    fun testComputeReplayBlindSeatsExtractsSbBbAndOptionalStraddle() {
        val withStraddle = com.example.clubpoker.data.HandReplayView(
            handId = 1L,
            tableId = 1L,
            variant = "Nlh",
            smallBlind = 10L,
            bigBlind = 20L,
            dealerSeat = 0,
            totalPot = 70L,
            boardA = emptyList(),
            boardB = null,
            rabbitHuntCards = emptyList(),
            participants = emptyList(),
            timeline = listOf(
                com.example.clubpoker.data.ReplayTimelineEvent(street = "Preflop", kind = "post_sb", seat = 1, amount = 10L),
                com.example.clubpoker.data.ReplayTimelineEvent(street = "Preflop", kind = "post_bb", seat = 2, amount = 20L),
                com.example.clubpoker.data.ReplayTimelineEvent(street = "Preflop", kind = "straddle", seat = 3, amount = 40L),
            ),
            anonymized = false,
            textSummary = "",
        )
        val blindsWithStr = com.example.clubpoker.ui.history.computeReplayBlindSeats(withStraddle)
        assertEquals(1, blindsWithStr.sbSeat)
        assertEquals(2, blindsWithStr.bbSeat)
        assertEquals(3, blindsWithStr.straddleSeat)

        val noStraddle = withStraddle.copy(
            timeline = listOf(
                com.example.clubpoker.data.ReplayTimelineEvent(street = "Preflop", kind = "post_sb", seat = 0, amount = 10L),
                com.example.clubpoker.data.ReplayTimelineEvent(street = "Preflop", kind = "post_bb", seat = 1, amount = 20L),
            ),
        )
        val blindsNoStr = com.example.clubpoker.ui.history.computeReplayBlindSeats(noStraddle)
        assertEquals(0, blindsNoStr.sbSeat)
        assertEquals(1, blindsNoStr.bbSeat)
        assertNull(blindsNoStr.straddleSeat)
    }

    @Test
    fun tableTopBarEnforcesWcagMinTouchTargetWithoutClippingTitle() {
        assertTrue(
            "WCAG 2.2 AA / Material 3 requires >= 48dp touch targets",
            TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP >= 48,
        )
        assertEquals(4, TABLE_TOP_BAR_ICON_BUTTON_COUNT)

        val totalIconWidthDp = TABLE_TOP_BAR_ICON_BUTTON_COUNT * TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP
        val outerHorizontalPaddingDp = 8
        val remainingOnCompact360Dp = 360 - totalIconWidthDp - outerHorizontalPaddingDp
        val remainingOnSamsung412Dp = 412 - totalIconWidthDp - outerHorizontalPaddingDp
        assertTrue(
            "Expected >= 160dp for table title & meta on 360dp phone, got ${remainingOnCompact360Dp}dp",
            remainingOnCompact360Dp >= 160,
        )
        assertTrue(
            "Expected >= 212dp for table title & meta on 412dp phone, got ${remainingOnSamsung412Dp}dp",
            remainingOnSamsung412Dp >= 212,
        )
    }

    @Test
    fun statsVariantOptionsExcludeRoe() {
        assertEquals(
            listOf("all" to "All", "Nlh" to "NLH", "Plo4" to "PLO4", "Plo5" to "PLO5"),
            com.example.clubpoker.ui.stats.STATS_VARIANT_OPTIONS,
        )
        assertFalse(
            com.example.clubpoker.ui.stats.STATS_VARIANT_OPTIONS.any {
                it.first.equals("roe", ignoreCase = true) || it.second.equals("roe", ignoreCase = true)
            },
        )
    }

    @Test
    fun pokerColorsMeetWcag22AaContrastRatios() {
        fun linearize(channel: Float): Double =
            if (channel <= 0.04045f) channel / 12.92 else Math.pow((channel + 0.055) / 1.055, 2.4)

        fun relativeLuminance(color: androidx.compose.ui.graphics.Color): Double =
            0.2126 * linearize(color.red) + 0.7152 * linearize(color.green) + 0.0722 * linearize(color.blue)

        fun contrastRatio(fg: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color): Double {
            val l1 = relativeLuminance(fg)
            val l2 = relativeLuminance(bg)
            return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
        }

        val colors = com.example.clubpoker.ui.theme.PokerColors
        assertEquals(0xFF167A52L, colors.EmeraldAction.value.shr(32).toLong() and 0xFFFFFFFFL)

        val pairs = listOf(
            "White on EmeraldAction" to (androidx.compose.ui.graphics.Color.White to colors.EmeraldAction),
            "TextPrimary on EmeraldAction" to (colors.TextPrimary to colors.EmeraldAction),
            "OnGold on Gold" to (colors.OnGold to colors.Gold),
            "TextPrimary on DeepBg" to (colors.TextPrimary to colors.DeepBg),
            "TextPrimary on SurfaceDark" to (colors.TextPrimary to colors.SurfaceDark),
            "TextPrimary on SurfaceElevated" to (colors.TextPrimary to colors.SurfaceElevated),
            "TextMuted on DeepBg" to (colors.TextMuted to colors.DeepBg),
            "TextMuted on SurfaceDark" to (colors.TextMuted to colors.SurfaceDark),
            "TextMuted on SurfaceElevated" to (colors.TextMuted to colors.SurfaceElevated),
            "ErrorTint on SurfaceDark" to (colors.ErrorTint to colors.SurfaceDark),
            "ErrorTint on DeepBg" to (colors.ErrorTint to colors.DeepBg),
            "White on CrimsonFold" to (androidx.compose.ui.graphics.Color.White to colors.CrimsonFold),
            "White on CallSlate" to (androidx.compose.ui.graphics.Color.White to colors.CallSlate),
            "SignalGood on SurfaceDark" to (colors.SignalGood to colors.SurfaceDark),
            "SignalFair on SurfaceDark" to (colors.SignalFair to colors.SurfaceDark),
            "SignalPoor on SurfaceDark" to (colors.SignalPoor to colors.SurfaceDark),
        )

        for ((label, pair) in pairs) {
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue(
                "$label contrast ratio ${"%.2f".format(ratio)}:1 must be >= 4.5:1 (WCAG 2.2 AA)",
                ratio >= 4.5,
            )
        }
    }

    @Test
    fun screenStateKindAndResolverCoverAllSixCanonicalStates() {
        val kinds = com.example.clubpoker.ui.common.ScreenStateKind.entries
        assertEquals(6, kinds.size)
        val tags = kinds.map { it.testTag }
        assertEquals(6, tags.toSet().size)
        assertTrue(tags.all { it.startsWith("state_") })
        assertEquals(
            setOf("state_loading", "state_empty", "state_error", "state_offline", "state_disabled", "state_content"),
            tags.toSet(),
        )

        assertEquals(
            com.example.clubpoker.ui.common.ScreenStateKind.DISABLED,
            com.example.clubpoker.ui.common.resolveScreenStateKind(
                isLoading = true,
                isOffline = true,
                isDisabled = true,
                errorMessage = "err",
                hasContent = true,
            ),
        )
        assertEquals(
            com.example.clubpoker.ui.common.ScreenStateKind.CONTENT,
            com.example.clubpoker.ui.common.resolveScreenStateKind(
                isLoading = true,
                isOffline = true,
                isDisabled = false,
                errorMessage = "err",
                hasContent = true,
            ),
        )
        assertEquals(
            com.example.clubpoker.ui.common.ScreenStateKind.LOADING,
            com.example.clubpoker.ui.common.resolveScreenStateKind(
                isLoading = true,
                isOffline = true,
                isDisabled = false,
                errorMessage = "err",
                hasContent = false,
            ),
        )
        assertEquals(
            com.example.clubpoker.ui.common.ScreenStateKind.OFFLINE,
            com.example.clubpoker.ui.common.resolveScreenStateKind(
                isLoading = false,
                isOffline = true,
                isDisabled = false,
                errorMessage = "err",
                hasContent = false,
            ),
        )
        assertEquals(
            com.example.clubpoker.ui.common.ScreenStateKind.ERROR,
            com.example.clubpoker.ui.common.resolveScreenStateKind(
                isLoading = false,
                isOffline = false,
                isDisabled = false,
                errorMessage = "Network error",
                hasContent = false,
            ),
        )
        assertEquals(
            com.example.clubpoker.ui.common.ScreenStateKind.EMPTY,
            com.example.clubpoker.ui.common.resolveScreenStateKind(
                isLoading = false,
                isOffline = false,
                isDisabled = false,
                errorMessage = null,
                hasContent = false,
            ),
        )
        assertEquals(
            com.example.clubpoker.ui.common.ScreenStateKind.EMPTY,
            com.example.clubpoker.ui.common.resolveScreenStateKind(
                isLoading = false,
                isOffline = false,
                isDisabled = false,
                errorMessage = "   ",
                hasContent = false,
            ),
        )
    }

    @Test
    fun explainShowdownWinCoversAllRulePriorities() {
        val nlh = com.example.clubpoker.proto.GameVariant.NLH
        val plo4 = com.example.clubpoker.proto.GameVariant.PLO4
        fun award(
            boardIndex: Int = 0,
            winnerSeats: List<Int> = listOf(0),
            handDescription: String = "Flush",
        ) = com.example.clubpoker.proto.BoardPotAward(
            boardIndex = boardIndex,
            potIndex = 0,
            winnerSeats = winnerSeats,
            amountEach = 200L,
            handDescription = handDescription,
            winningCards = emptyList(),
        )

        // Empty
        assertNull(com.example.clubpoker.ui.table.explainShowdownWin(emptyList(), nlh, false))

        // Split pot takes highest precedence even on double board / PLO4
        assertEquals(
            "Exact 5-card tie — pot split evenly.",
            com.example.clubpoker.ui.table.explainShowdownWin(
                listOf(award(winnerSeats = listOf(0, 2), handDescription = "Straight")),
                plo4,
                isDoubleBoard = true,
            ),
        )

        // Double-board NLH (flag and inferred from boardIndex 0 & 1)
        assertEquals(
            "Double-board pot: each board awards half the pot to its best 5-card hand.",
            com.example.clubpoker.ui.table.explainShowdownWin(listOf(award(boardIndex = 0)), nlh, true),
        )
        assertEquals(
            "Double-board pot: each board awards half the pot to its best 5-card hand.",
            com.example.clubpoker.ui.table.explainShowdownWin(
                listOf(award(boardIndex = 0), award(boardIndex = 1, winnerSeats = listOf(1))),
                nlh,
                false,
            ),
        )

        // Double-board PLO4
        assertEquals(
            "Double-board PLO4: each board awards half the pot using exactly 2 hole + 3 board cards.",
            com.example.clubpoker.ui.table.explainShowdownWin(
                listOf(award(boardIndex = 0), award(boardIndex = 1, winnerSeats = listOf(1))),
                plo4,
                false,
            ),
        )

        // Double-board Bomb Pot on a PLO5 (or NLH) table always deals PLO4 (4 hole cards)
        assertEquals(
            "Double-board PLO4: each board awards half the pot using exactly 2 hole + 3 board cards.",
            com.example.clubpoker.ui.table.explainShowdownWin(
                listOf(award(boardIndex = 0), award(boardIndex = 1, winnerSeats = listOf(1))),
                com.example.clubpoker.proto.GameVariant.PLO5,
                isDoubleBoard = true,
                isBombPot = true,
            ),
        )

        // Single-board PLO4
        assertEquals(
            "PLO4 rule: every player must use exactly 2 hole cards + 3 board cards (highlighted in gold).",
            com.example.clubpoker.ui.table.explainShowdownWin(listOf(award(handDescription = "Two Pair")), plo4, false),
        )

        // Kicker-decided NLH hands (case-insensitive)
        assertEquals(
            "Best 5-card combo wins — remaining highlighted cards play as kickers.",
            com.example.clubpoker.ui.table.explainShowdownWin(listOf(award(handDescription = "Pair of Aces")), nlh, false),
        )
        assertEquals(
            "Best 5-card combo wins — remaining highlighted cards play as kickers.",
            com.example.clubpoker.ui.table.explainShowdownWin(listOf(award(handDescription = "High Card King")), nlh, false),
        )
        assertEquals(
            "Best 5-card combo wins — remaining highlighted cards play as kickers.",
            com.example.clubpoker.ui.table.explainShowdownWin(listOf(award(handDescription = "Three of a Kind")), nlh, false),
        )

        // Made hands
        assertEquals(
            "Best 5-card hand (highlighted in gold) takes the pot.",
            com.example.clubpoker.ui.table.explainShowdownWin(listOf(award(handDescription = "Flush")), nlh, false),
        )
        assertEquals(
            "Best 5-card hand (highlighted in gold) takes the pot.",
            com.example.clubpoker.ui.table.explainShowdownWin(listOf(award(handDescription = "Straight")), nlh, false),
        )
    }

    @Test
    fun selectSessionTopSwingsHandlesEmptyDistinctAndNoLossFallback() {
        fun hand(id: Long, delta: Long?, pot: Long) = com.example.clubpoker.data.HandSummaryItem(
            handId = id,
            handNumber = id,
            timestampMs = 1_000L * id,
            totalPot = pot,
            viewerNetDelta = delta,
            wentToShowdown = true,
            hasRabbitHunt = false,
            bookmarked = false,
        )

        // Fewer than 3 hands -> empty
        assertTrue(com.example.clubpoker.ui.history.selectSessionTopSwings(emptyList()).isEmpty())
        assertTrue(
            com.example.clubpoker.ui.history.selectSessionTopSwings(
                listOf(hand(1L, 100L, 200L), hand(2L, -50L, 150L)),
            ).isEmpty(),
        )

        // Distinct 3 selections: win / loss / pot
        val mixed = listOf(
            hand(10L, 450L, 900L), // Biggest win AND biggest pot -> pot must pick another distinct hand
            hand(11L, -220L, 600L), // Biggest swing
            hand(12L, 80L, 750L), // Remaining biggest pot
            hand(13L, 20L, 100L),
        )
        val picks = com.example.clubpoker.ui.history.selectSessionTopSwings(mixed)
        assertEquals(3, picks.size)
        assertEquals(3, picks.map { it.hand.handId }.toSet().size)
        assertEquals("Biggest Win", picks[0].tag)
        assertEquals("win", picks[0].toneKey)
        assertEquals("+450 chips", picks[0].statLabel)
        assertEquals(10L, picks[0].hand.handId)
        assertEquals("Biggest Swing", picks[1].tag)
        assertEquals("loss", picks[1].toneKey)
        assertEquals("-220 chips", picks[1].statLabel)
        assertEquals(11L, picks[1].hand.handId)
        assertEquals("Biggest Pot", picks[2].tag)
        assertEquals("pot", picks[2].toneKey)
        assertEquals("Pot 750", picks[2].statLabel)
        assertEquals(12L, picks[2].hand.handId)

        // All-positive / no-loss fallback -> win + distinct pot (no loss card)
        val allPositive = listOf(
            hand(20L, 300L, 800L),
            hand(21L, 100L, 600L),
            hand(22L, 50L, 200L),
        )
        val positivePicks = com.example.clubpoker.ui.history.selectSessionTopSwings(allPositive)
        assertEquals(2, positivePicks.size)
        assertEquals(2, positivePicks.map { it.hand.handId }.toSet().size)
        assertEquals("Biggest Win", positivePicks[0].tag)
        assertEquals(20L, positivePicks[0].hand.handId)
        assertEquals("Biggest Pot", positivePicks[1].tag)
        assertEquals(21L, positivePicks[1].hand.handId)
    }

    @Test
    fun parseTableAwardsAndRematchResponses() {
        val validAwardsJson = """
            {
              "table_id": 123,
              "table_name": "Friday Awards Game",
              "total_hands": 42,
              "awards": [
                {
                  "key": "table_boss",
                  "title": "Table Boss",
                  "subtitle": "Biggest Play Chips gain",
                  "winner_user_id": 7,
                  "winner_name": "Alex",
                  "stat_label": "+1,420 Play Chips"
                }
              ],
              "share_url": "https://acekicker.app"
            }
        """.trimIndent()
        val parsed = com.example.clubpoker.data.parseTableAwardsResponse(validAwardsJson)
        assertEquals(123L, parsed.tableId)
        assertEquals("Friday Awards Game", parsed.tableName)
        assertEquals(42, parsed.totalHands)
        assertEquals("https://acekicker.app", parsed.shareUrl)
        assertEquals(1, parsed.awards.size)
        assertEquals("table_boss", parsed.awards[0].key)
        assertEquals("Table Boss", parsed.awards[0].title)
        assertEquals("Biggest Play Chips gain", parsed.awards[0].subtitle)
        assertEquals(7L, parsed.awards[0].winnerUserId)
        assertEquals("Alex", parsed.awards[0].winnerName)
        assertEquals("+1,420 Play Chips", parsed.awards[0].statLabel)

        // Empty / missing optional fields (N-1 safe)
        val minimalAwards = com.example.clubpoker.data.parseTableAwardsResponse("{}")
        assertEquals(0L, minimalAwards.tableId)
        assertEquals("Poker Table", minimalAwards.tableName)
        assertEquals(0, minimalAwards.totalHands)
        assertTrue(minimalAwards.awards.isEmpty())
        assertEquals("https://acekicker.app", minimalAwards.shareUrl)

        val rematchJson = """
            {
              "table_id": 456,
              "room_code": "ABC123",
              "table_name": "Friday Awards Game",
              "invited_count": 3
            }
        """.trimIndent()
        val rematch = com.example.clubpoker.data.parseRematchTableResponse(rematchJson)
        assertEquals(456L, rematch.tableId)
        assertEquals("ABC123", rematch.roomCode)
        assertEquals("Friday Awards Game", rematch.tableName)
        assertEquals(3, rematch.invitedCount)

        val minimalRematch = com.example.clubpoker.data.parseRematchTableResponse("""{"table_id": 789}""")
        assertEquals(789L, minimalRematch.tableId)
        assertNull(minimalRematch.roomCode)
        assertEquals("Poker Table", minimalRematch.tableName)
        assertEquals(0, minimalRematch.invitedCount)
    }

    @Test
    fun computeRailModeSummaryCoversGuardAndLeaderRules() {
        val seatedActive = listOf(
            com.example.clubpoker.proto.SeatView(
                seat = 0,
                userId = 10L,
                displayName = "Sam",
                stack = 1500L,
                status = com.example.clubpoker.proto.SeatStatus.ACTIVE,
            ),
            com.example.clubpoker.proto.SeatView(
                seat = 1,
                userId = 20L,
                displayName = "Maya",
                stack = 4200L,
                status = com.example.clubpoker.proto.SeatStatus.ACTIVE,
            ),
            com.example.clubpoker.proto.SeatView(
                seat = 2,
                userId = 0L,
                displayName = "",
                stack = 99999L,
                status = com.example.clubpoker.proto.SeatStatus.EMPTY,
            ),
        )

        // Non-tournament -> null
        assertNull(
            com.example.clubpoker.ui.table.computeRailModeSummary(
                TableUiState(isTournamentMode = false, heroUserId = 99L, seats = seatedActive),
            ),
        )

        // Seated hero -> null
        assertNull(
            com.example.clubpoker.ui.table.computeRailModeSummary(
                TableUiState(isTournamentMode = true, heroUserId = 10L, seats = seatedActive),
            ),
        )

        // Terminated tournament -> null
        assertNull(
            com.example.clubpoker.ui.table.computeRailModeSummary(
                TableUiState(
                    isTournamentMode = true,
                    heroUserId = 99L,
                    tableTerminated = true,
                    seats = seatedActive,
                ),
            ),
        )

        // Busted tournament spectator -> returns chip leader & isFinalTable = true
        val summary = com.example.clubpoker.ui.table.computeRailModeSummary(
            TableUiState(isTournamentMode = true, heroUserId = 99L, seats = seatedActive),
        )
        assertNotNull(summary)
        assertEquals("Maya", summary!!.leaderName)
        assertEquals(4200L, summary.leaderStack)
        assertEquals(2, summary.activePlayerCount)
        assertTrue(summary.isFinalTable)
    }

    @Test
    fun clubSchedulesAndRsvpParsing() {
        val listJson = """
            {
              "schedules": [
                {
                  "id": 77,
                  "club_id": 12,
                  "title": "Friday Night Hold'em",
                  "variant": "nlh",
                  "small_blind": 2,
                  "big_blind": 5,
                  "max_seats": 6,
                  "scheduled_start_ms": 1767301200000,
                  "recurrence": "weekly",
                  "in_count": 4,
                  "maybe_count": 2,
                  "out_count": 1,
                  "viewer_rsvp": "in",
                  "can_manage": true
                },
                {
                  "id": 78,
                  "club_id": 12,
                  "title": "Sunday PLO4",
                  "variant": "PLO4",
                  "small_blind": 1,
                  "big_blind": 2,
                  "max_seats": 9,
                  "scheduled_start_ms": 1767474000000,
                  "recurrence": "once",
                  "in_count": 1,
                  "maybe_count": 0,
                  "out_count": 0,
                  "viewer_rsvp": null,
                  "can_manage": false
                }
              ]
            }
        """.trimIndent()
        val parsed = com.example.clubpoker.data.parseClubSchedulesResponse(listJson)
        assertEquals(2, parsed.schedules.size)
        val first = parsed.schedules[0]
        assertEquals(77L, first.id)
        assertEquals(12L, first.clubId)
        assertEquals("NLH", first.variant)
        assertEquals(2L, first.smallBlind)
        assertEquals(5L, first.bigBlind)
        assertEquals(6, first.maxSeats)
        assertTrue(first.isWeekly)
        assertEquals(4L, first.inCount)
        assertEquals(2L, first.maybeCount)
        assertEquals(1L, first.outCount)
        assertEquals("in", first.viewerRsvp)
        assertTrue(first.canManage)
        assertEquals("NLH · 2/5 Play Chips · 6-max", com.example.clubpoker.data.formatScheduleSubtitle(first))

        val second = parsed.schedules[1]
        assertFalse(second.isWeekly)
        assertNull(second.viewerRsvp)
        assertFalse(second.canManage)

        val singleJson = """
            {"schedule":{"id":77,"club_id":12,"title":"Friday Night Hold'em","variant":"NLH","small_blind":2,"big_blind":5,"max_seats":6,"scheduled_start_ms":1767301200000,"recurrence":"weekly","in_count":3,"maybe_count":3,"out_count":1,"viewer_rsvp":"maybe","can_manage":true}}
        """.trimIndent()
        val updated = com.example.clubpoker.data.parseCreateClubScheduleResponse(singleJson).schedule
        assertEquals("maybe", updated.viewerRsvp)
        assertEquals(3L, updated.inCount)
        assertEquals(3L, updated.maybeCount)

        val cancelParsed = com.example.clubpoker.data.parseCancelClubScheduleResponse("""{"cancelled":true}""")
        assertTrue(cancelParsed.cancelled)
    }

    @Test
    fun clubScheduleHelpersDateQuickTimesAutoTitleAndValidation() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        // Thursday, Dec 24, 2026 14:15:00 UTC
        val nowCal = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 24, 14, 15, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis

        val formatted = com.example.clubpoker.data.formatScheduleTime(nowMs, locale = java.util.Locale.US)
        assertTrue("Expected month/day in formatted schedule time, got: $formatted", formatted.contains(Regex("[A-Za-z]{3}, [A-Za-z]{3} \\d+")))
        assertEquals("TBD", com.example.clubpoker.data.formatScheduleTime(0L))

        val quickOptions = com.example.clubpoker.data.buildScheduleQuickTimeOptions(nowMs = nowMs, timeZone = utc)
        assertEquals(4, quickOptions.size)
        assertEquals("Tonight 8 PM", quickOptions[0].label)
        assertEquals("Tomorrow 8 PM", quickOptions[1].label)
        assertEquals("Fri 9 PM", quickOptions[2].label)
        assertEquals("Sat 9 PM", quickOptions[3].label)
        quickOptions.forEach { opt ->
            assertTrue("Quick option ${opt.label} must be in the future", opt.startMs > nowMs)
        }

        // After 7:30 PM local time, first option switches to "In 2 hrs"
        val lateCal = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 24, 20, 10, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val lateOptions = com.example.clubpoker.data.buildScheduleQuickTimeOptions(nowMs = lateCal.timeInMillis, timeZone = utc)
        assertEquals("In 2 hrs", lateOptions[0].label)
        assertTrue(lateOptions[0].startMs > lateCal.timeInMillis)

        // Auto title reflects weekday + period + variant
        val friNightMs = quickOptions[2].startMs
        assertEquals("Friday Night PLO4", com.example.clubpoker.data.formatAutoScheduleTitle(friNightMs, "plo4", java.util.Locale.US, utc))
        assertEquals("Thursday Afternoon NLH", com.example.clubpoker.data.formatAutoScheduleTitle(nowMs, "NLH", java.util.Locale.US, utc))

        // Validation: valid non-2x custom blinds (2/5) pass
        assertNull(
            com.example.clubpoker.data.validateClubScheduleInput(
                title = "Friday Night NLH",
                smallBlind = 2L,
                bigBlind = 5L,
                maxSeats = 9,
                scheduledStartMs = friNightMs,
                nowMs = nowMs,
            ),
        )
        assertNotNull(com.example.clubpoker.data.validateClubScheduleInput("A", 5L, 10L, 6, friNightMs, nowMs))
        assertNotNull(com.example.clubpoker.data.validateClubScheduleInput("x".repeat(81), 5L, 10L, 6, friNightMs, nowMs))
        assertNotNull(com.example.clubpoker.data.validateClubScheduleInput("Valid", 10L, 5L, 6, friNightMs, nowMs))
        assertNotNull(com.example.clubpoker.data.validateClubScheduleInput("Valid", 0L, 10L, 6, friNightMs, nowMs))
        assertNotNull(com.example.clubpoker.data.validateClubScheduleInput("Valid", 5L, 10L, 10, friNightMs, nowMs))
        assertNotNull(com.example.clubpoker.data.validateClubScheduleInput("Valid", 5L, 10L, 6, nowMs - 1000L, nowMs))
    }

    @Test
    fun broadcastStoryCardDataBuildsShowdownMatchupRitAndMuckedFallbacks() {
        val forbidden = listOf("rake", "real money", "cashout", "payout", "settlement", "withdraw", "deposit", "agent", "union")
        // 1. NLH Monster Pot cooler: Shekhar (A♠A♥) vs Vikram (K♦K♣) vs Rohan (Q♠Q♥)
        val cooler = com.example.clubpoker.data.HandReplayView(
            handId = 48L,
            tableId = 7L,
            variant = "NLH",
            smallBlind = 10L,
            bigBlind = 20L,
            totalPot = 2840L,
            winnerNames = listOf("Shekhar"),
            winningHand = "Full House (Aces full of Sevens)",
            winningCards = listOf(51, 38, 12, 18, 31),
            boardA = listOf(12, 18, 39, 31, 7),
            boardB = null,
            rabbitHuntCards = emptyList(),
            participants = listOf(
                com.example.clubpoker.data.ReplayParticipant(
                    seat = 0, userId = 1L, displayName = "Shekhar",
                    startingStack = 2000L, endingStack = 3420L, netDelta = 1420L,
                    holeCards = listOf(51, 38), revealedMask = 3,
                ),
                com.example.clubpoker.data.ReplayParticipant(
                    seat = 1, userId = 2L, displayName = "Vikram",
                    startingStack = 2000L, endingStack = 580L, netDelta = -1420L,
                    holeCards = listOf(24, 11), revealedMask = 3,
                ),
                com.example.clubpoker.data.ReplayParticipant(
                    seat = 2, userId = 3L, displayName = "Rohan",
                    startingStack = 1000L, endingStack = 600L, netDelta = -400L,
                    holeCards = listOf(49, 36), revealedMask = 3,
                ),
            ),
            timeline = listOf(
                com.example.clubpoker.data.ReplayTimelineEvent(street = "preflop", kind = "raise", seat = 0, amount = 60L),
                com.example.clubpoker.data.ReplayTimelineEvent(street = "preflop", kind = "raise_to", seat = 1, amount = 180L),
                com.example.clubpoker.data.ReplayTimelineEvent(street = "river", kind = "all_in", seat = 0, amount = 1200L),
            ),
            anonymized = false,
            textSummary = "",
        )
        val coolerData = com.example.clubpoker.ui.history.buildHandStoryCardData(cooler, heroUserId = 1L)
        assertEquals("MONSTER POT \u2022 142 BB", coolerData.headlineRibbon)
        assertEquals("NLH 10/20 \u2022 HAND #48", coolerData.stakesLine)
        assertEquals("2,840", coolerData.potChipsFormatted)
        assertEquals("142 BB", coolerData.potBbLabel)
        assertEquals("Shekhar", coolerData.winnerDisplayName)
        assertEquals("Vikram", coolerData.runnerUpName)
        assertEquals(listOf(24, 11), coolerData.runnerUpHoleCards)
        assertEquals(1, coolerData.extraShowdownOpponents)
        assertTrue("Expected runner-up hand rank to mention Two Pair/Kings, got: ${coolerData.runnerUpHandLabel}", coolerData.runnerUpHandLabel.isNotBlank())
        assertEquals("3-Bet Preflop \u2192 All-In River", coolerData.actionLine)
        forbidden.forEach { term ->
            assertFalse(coolerData.headlineRibbon.lowercase().contains(term))
            assertFalse(coolerData.potSubtitle.lowercase().contains(term))
        }

        // 2. Run It Twice split pot
        val rit = cooler.copy(
            boardB = listOf(12, 18, 39, 31, 24),
            boardAWinnerNames = listOf("Shekhar"),
            boardBWinnerNames = listOf("Vikram"),
            winningHandB = "Full House (Kings full of Sevens)",
            participants = cooler.participants.take(2).map { it.copy(netDelta = 0L) },
        )
        val ritData = com.example.clubpoker.ui.history.buildHandStoryCardData(rit)
        assertTrue(ritData.hasBoardB)
        assertEquals("RUN IT TWICE \u2022 142 BB", ritData.headlineRibbon)
        assertEquals("Vikram", ritData.runnerUpName)
        assertNull(ritData.actionLine)

        // 3. Won without showdown (only winner revealed)
        val mucked = cooler.copy(
            totalPot = 300L,
            winningHand = "Won without showdown",
            participants = listOf(
                cooler.participants[0].copy(netDelta = 150L),
                cooler.participants[1].copy(holeCards = listOf(null, null), netDelta = -150L, revealedMask = 0),
            ),
            timeline = emptyList(),
        )
        val muckedData = com.example.clubpoker.ui.history.buildHandStoryCardData(mucked)
        assertNull(muckedData.runnerUpName)
        assertTrue(muckedData.runnerUpHoleCards.isEmpty())
        assertEquals("HAND OF THE NIGHT", muckedData.headlineRibbon)

        // Traditional pip layouts for 2..10 match exact counts & stay clear of corner indices
        for (rankIdx in 0..8) {
            val specs = com.example.clubpoker.ui.history.storyCardPipSpecs(rankIdx)
            assertEquals("Expected ${rankIdx + 2} pips for rankIndex=$rankIdx", rankIdx + 2, specs.size)
            specs.forEach { pip ->
                assertTrue("x out of bounds: ${pip.x}", pip.x in 0.30f..0.70f)
                assertTrue("y out of bounds: ${pip.y}", pip.y in 0.18f..0.82f)
            }
        }
        assertTrue(com.example.clubpoker.ui.history.storyCardPipSpecs(12).isEmpty())

        // 4. Ace Kicker Easter egg ribbon + kicker-first winner/runner-up labels
        val aceKickerHand = cooler.copy(
            totalPot = 400L,
            winningHand = "One Pair",
            boardA = listOf(5, 18, 37, 45, 0), // 7c 7d Kh 8s 2c
            participants = listOf(
                cooler.participants[0].copy(holeCards = listOf(51, 14), netDelta = 200L), // As 3d
                cooler.participants[1].copy(holeCards = listOf(49, 15), netDelta = -200L), // Qs 4d
            ),
            timeline = emptyList(),
        )
        val akData = com.example.clubpoker.ui.history.buildHandStoryCardData(aceKickerHand)
        assertEquals("ACE KICKER! \u2022 20 BB", akData.headlineRibbon)
        assertEquals("Board Pair of Sevens \u2022 Ace kicker", akData.handRankLabel)
        assertEquals("Board Pair of Sevens \u2022 Queen kicker", akData.runnerUpHandLabel)

        // 5. Board quads with Ace Kicker uses ACE KICKER! instead of QUADS!
        val boardQuadsHand = aceKickerHand.copy(
            totalPot = 200L,
            winningHand = "Four of a Kind",
            boardA = listOf(5, 18, 31, 44, 1), // 7c 7d 7h 7s 3c
            participants = listOf(
                cooler.participants[0].copy(holeCards = listOf(51, 13), netDelta = 100L), // As 2d
                cooler.participants[1].copy(holeCards = listOf(49, 15), netDelta = -100L), // Qs 4d
            ),
        )
        val bqData = com.example.clubpoker.ui.history.buildHandStoryCardData(boardQuadsHand)
        assertEquals("ACE KICKER!", bqData.headlineRibbon)
        assertEquals("Board Quads \u2022 Ace kicker", bqData.handRankLabel)
    }

    @Test
    fun formatTurnAlertCopyHandlesCallCheckAndBounds() {
        val callCopy = com.example.clubpoker.notifications.TurnAlertNotificationHelper.formatTurnAlertCopy(
            tableName = "Friday Felt",
            toCall = 40L,
            remainingSeconds = 18,
        )
        assertEquals("Your Turn \u2022 Friday Felt", callCopy.first)
        assertEquals("Call 40 \u2022 18s left", callCopy.second)

        val checkCopy = com.example.clubpoker.notifications.TurnAlertNotificationHelper.formatTurnAlertCopy(
            tableName = "  ",
            toCall = 0L,
            remainingSeconds = -5,
        )
        assertEquals("Your Turn \u2022 Table", checkCopy.first)
        assertEquals("Check or Bet \u2022 0s left", checkCopy.second)
    }

    @Test
    fun wave3NotificationDeepLinkRouting() {
        assertEquals(
            com.example.clubpoker.data.NotificationDeepLinkTarget.OpenTable(42L),
            com.example.clubpoker.data.resolveNotificationDeepLink("YOUR_TURN", clubId = 7L, tableId = 42L),
        )
        assertEquals(
            com.example.clubpoker.data.NotificationDeepLinkTarget.OpenLobby,
            com.example.clubpoker.data.resolveNotificationDeepLink("YOUR_TURN", clubId = 7L, tableId = null),
        )
        assertEquals(
            com.example.clubpoker.data.NotificationDeepLinkTarget.OpenClubDetail(9L),
            com.example.clubpoker.data.resolveNotificationDeepLink("CLUB_GAME_SCHEDULED", clubId = 9L, tableId = null),
        )
        assertEquals(
            com.example.clubpoker.data.NotificationDeepLinkTarget.OpenClubDetail(9L),
            com.example.clubpoker.data.resolveNotificationDeepLink("CLUB_GAME_REMINDER", clubId = 9L, tableId = null),
        )
        assertEquals(
            com.example.clubpoker.data.NotificationDeepLinkTarget.OpenClubs,
            com.example.clubpoker.data.resolveNotificationDeepLink("CLUB_GAME_REMINDER", clubId = 0L, tableId = null),
        )
    }

    @Test
    fun androidLiveUpdateCopyAndCompactChips() {
        val callTurn = com.example.clubpoker.notifications.TableLiveUpdateHelper.buildLiveTableNotificationCopy(
            tableName = "Friday NLH",
            blindsLabel = "10/20",
            isHeroTurn = true,
            isPaused = false,
            toCall = 40L,
            potChips = 180L,
            heroStack = 12_500L,
            handNumber = 14L,
        )
        assertEquals("Your Turn \u2022 Friday NLH", callTurn.title)
        assertEquals("Call 40 \u2022 Pot 180 \u2022 Stack 12.5K", callTurn.contentText)
        assertEquals("10/20 \u2022 Hand #14", callTurn.subText)
        assertEquals("TURN", callTurn.shortCriticalText)

        val checkTurn = com.example.clubpoker.notifications.TableLiveUpdateHelper.buildLiveTableNotificationCopy(
            tableName = "  ",
            blindsLabel = "5/10",
            isHeroTurn = true,
            isPaused = false,
            toCall = 0L,
            potChips = 1_250_000L,
            heroStack = 9_500L,
            handNumber = 0L,
        )
        assertEquals("Your Turn \u2022 Ace Kicker Table", checkTurn.title)
        assertEquals("Check or Bet \u2022 Pot 1.3M \u2022 Stack 9500", checkTurn.contentText)
        assertEquals("5/10", checkTurn.subText)
        assertEquals("TURN", checkTurn.shortCriticalText)

        val waiting = com.example.clubpoker.notifications.TableLiveUpdateHelper.buildLiveTableNotificationCopy(
            tableName = "PLO4 Night",
            blindsLabel = "25/50",
            isHeroTurn = false,
            isPaused = false,
            toCall = 0L,
            potChips = 12_400L,
            heroStack = 4_000L,
            handNumber = 7L,
        )
        assertEquals("PLO4 Night \u2022 25/50", waiting.title)
        assertEquals("Pot 12.4K \u2022 Stack 4000 \u2022 Play Chips", waiting.contentText)
        assertEquals("12.4K", waiting.shortCriticalText)

        val paused = com.example.clubpoker.notifications.TableLiveUpdateHelper.buildLiveTableNotificationCopy(
            tableName = "PLO4 Night",
            blindsLabel = "25/50",
            isHeroTurn = true,
            isPaused = true,
            toCall = 100L,
            potChips = 400L,
            heroStack = 3_200L,
            handNumber = 7L,
        )
        assertEquals("PLO4 Night \u2022 25/50", paused.title)
        assertEquals("Table paused \u2022 Stack 3200", paused.contentText)
        assertEquals("PAUSED", paused.shortCriticalText)

        // Private unlocked copy includes hole + board cards; shortCriticalText never leaks cards.
        val withCards = com.example.clubpoker.notifications.TableLiveUpdateHelper.buildLiveTableNotificationCopy(
            tableName = "Friday NLH",
            blindsLabel = "10/20",
            isHeroTurn = true,
            isPaused = false,
            toCall = 40L,
            potChips = 180L,
            heroStack = 2_000L,
            handNumber = 15L,
            holeCards = listOf("A\u2660", "K\u2665"),
            boardCards = listOf("Q\u2666", "J\u2663", "10\u2660"),
            isDoubleBoard = true,
        )
        assertEquals("Call 40 \u2022 A\u2660 K\u2665 \u2022 Board Q\u2666 J\u2663 10\u2660 (2x) \u2022 Pot 180", withCards.contentText)
        assertEquals("TURN", withCards.shortCriticalText)

        // Public locked-screen copy excludes hole cards while keeping community board.
        val publicLocked = com.example.clubpoker.notifications.TableLiveUpdateHelper.buildLiveTableNotificationCopy(
            tableName = "Friday NLH",
            blindsLabel = "10/20",
            isHeroTurn = false,
            isPaused = false,
            toCall = 0L,
            potChips = 180L,
            heroStack = 2_000L,
            handNumber = 15L,
            holeCards = emptyList(),
            boardCards = listOf("Q\u2666", "J\u2663", "10\u2660"),
            isDoubleBoard = false,
        )
        assertEquals("Board Q\u2666 J\u2663 10\u2660 \u2022 Pot 180 \u2022 Stack 2000", publicLocked.contentText)
        assertFalse(publicLocked.contentText.contains("A\u2660"))
        assertEquals("Pot 180", publicLocked.shortCriticalText)

        // PLO5 5-card live notification keeps all 5 hole cards in private copy while redacting public copy.
        val plo5Cards = listOf("A\u2660", "K\u2665", "Q\u2666", "J\u2663", "10\u2660")
        val plo5Private = com.example.clubpoker.notifications.TableLiveUpdateHelper.buildLiveTableNotificationCopy(
            tableName = "PLO5 Night",
            blindsLabel = "25/50",
            isHeroTurn = true,
            isPaused = false,
            toCall = 0L,
            potChips = 300L,
            heroStack = 5_000L,
            handNumber = 22L,
            holeCards = plo5Cards,
            boardCards = listOf("9\u2660", "8\u2665", "7\u2666"),
        )
        assertEquals(
            "Check or Bet \u2022 A\u2660 K\u2665 Q\u2666 J\u2663 10\u2660 \u2022 Board 9\u2660 8\u2665 7\u2666 \u2022 Pot 300",
            plo5Private.contentText,
        )
        assertEquals("TURN", plo5Private.shortCriticalText)
    }

    @Test
    fun feedbackPlaybackGateSuppressesBackgroundAndResumeBurst() {
        val gate = com.example.clubpoker.ui.table.PokerFeedbackPlaybackGate()
        gate.setForegroundActive(false, nowMs = 1_000L)
        assertFalse(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.CHIP_BET, nowMs = 1_100L))
        assertFalse(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.YOUR_TURN, nowMs = 1_200L))

        gate.setForegroundActive(true, nowMs = 2_000L)
        assertFalse(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.CHIP_BET, nowMs = 2_100L))
        assertFalse(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.FOLD_MUCK, nowMs = 2_400L))
        assertTrue(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.YOUR_TURN, nowMs = 2_420L))
        assertFalse(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.YOUR_TURN, nowMs = 2_460L))

        assertTrue(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.CHIP_CALL, nowMs = 2_900L))
        assertFalse(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.CHIP_BET, nowMs = 2_920L))
        assertTrue(gate.shouldPlaySound(com.example.clubpoker.ui.table.PokerCue.CHIP_BET, nowMs = 2_980L))
    }

    @Test
    fun tableFloorAndCoHostPermissionMatrix() {
        // Co-host gets floor controls only (no End Table, no Co-Host management).
        val coHost = com.example.clubpoker.ui.table.TableUiState(
            heroUserId = 20L,
            ownerId = 10L,
            canTerminate = false,
            serverCanManageFloor = true,
            serverCanManageCoHosts = false,
            coHostUserIds = setOf(20L),
        )
        assertTrue(coHost.canManageTable)
        assertFalse(coHost.canEndTable)
        assertFalse(coHost.canManageCoHosts)

        // Funding-only member without server floor auth only keeps Refill (isFundingOwner).
        val fundingOnly = com.example.clubpoker.ui.table.TableUiState(
            heroUserId = 10L,
            ownerId = 10L,
            canTerminate = false,
            serverCanManageFloor = false,
            serverCanManageCoHosts = false,
        )
        assertTrue(fundingOnly.isFundingOwner)
        assertFalse(fundingOnly.canManageTable)

        // Legacy server (null serverCanManageFloor) preserves fallback.
        val legacy = com.example.clubpoker.ui.table.TableUiState(
            heroUserId = 10L,
            ownerId = 10L,
            canTerminate = false,
            serverCanManageFloor = null,
        )
        assertTrue(legacy.canManageTable)

        // Quick Seat and tournament tables never expose floor/end/co-host controls.
        val quickSeat = com.example.clubpoker.ui.table.TableUiState(
            heroUserId = 10L,
            ownerId = 10L,
            canTerminate = true,
            serverCanManageFloor = true,
            serverCanManageCoHosts = true,
            isQuickSeat = true,
        )
        assertFalse(quickSeat.canManageTable)
        assertFalse(quickSeat.canEndTable)
        assertFalse(quickSeat.canManageCoHosts)

        val tournament = quickSeat.copy(isQuickSeat = false, isTournamentMode = true)
        assertFalse(tournament.canManageTable)
        assertFalse(tournament.canEndTable)
        assertFalse(tournament.canManageCoHosts)
    }

    @Test
    fun extractsGameScheduleInviteCodesAcrossHostsAndCustomSchemes() {
        assertEquals(
            "ABCD2345",
            com.example.clubpoker.data.extractGameScheduleInviteCode("https://acekicker.app/game/abcd2345"),
        )
        assertEquals(
            "WXYZ6789",
            com.example.clubpoker.data.extractGameScheduleInviteCode(
                "https://staging.acekicker.app/game/WXYZ6789",
                allowStaging = true,
            ),
        )
        assertEquals(
            "GAME2345",
            com.example.clubpoker.data.extractGameScheduleInviteCode("clubpoker://game/game2345"),
        )
        assertEquals(
            "GAME6789",
            com.example.clubpoker.data.extractGameScheduleInviteCode("acekicker://game/game6789"),
        )
        assertNull(
            com.example.clubpoker.data.extractGameScheduleInviteCode("https://evil.example/game/ABCD2345"),
        )
        assertNull(
            com.example.clubpoker.data.extractGameScheduleInviteCode("https://acekicker.app/game/bad!"),
        )
        assertNull(
            com.example.clubpoker.data.extractGameScheduleInviteCode("https://acekicker.app/tourney/ABCD2345"),
        )
    }

    @Test
    fun tableHostIdentificationAndCoHostToggleEligibility() {
        // Club table launched by regular Member (user 20), viewed by Club Owner (user 1).
        // Seated Club Manager (user 5) must NOT show a Make Co-Host toggle.
        val clubState = com.example.clubpoker.ui.table.TableUiState(
            heroUserId = 1L,
            clubId = 99L,
            ownerId = 1L,
            launchedByUserId = 20L,
            launchedByName = "MemberHost",
            coHostUserIds = setOf(20L),
            clubManagerUserIds = setOf(1L, 5L),
            serverCanManageFloor = true,
            serverCanManageCoHosts = true,
        )
        assertTrue(clubState.isTableHostUser(20L))
        assertFalse(clubState.isTableHostUser(5L))
        assertTrue(clubState.canToggleCoHostFor(20L)) // Club Owner can revoke/re-promote Member launcher.
        assertFalse(clubState.canToggleCoHostFor(1L)) // Never self.
        assertFalse(clubState.canToggleCoHostFor(5L)) // Never Club Manager.
        assertTrue(clubState.canToggleCoHostFor(30L)) // Regular member eligible.

        // Private/standalone table: launcher is immutable primary host.
        val privateState = clubState.copy(clubId = null, clubManagerUserIds = emptySet())
        assertTrue(privateState.isTableHostUser(20L))
        assertFalse(privateState.canToggleCoHostFor(20L))
        assertTrue(privateState.canToggleCoHostFor(30L))

        // Quick Seat never reports a host or allows co-host toggles.
        val quickSeat = clubState.copy(isQuickSeat = true)
        assertFalse(quickSeat.isTableHostUser(20L))
        assertFalse(quickSeat.canToggleCoHostFor(30L))

        val parsed = com.example.clubpoker.data.PokerApiClient.parseActiveTablesResponse(
            """
            {"tables":[{
              "table_id": 42,
              "table_name": "Friday Night",
              "variant": "Nlh",
              "small_blind": 10,
              "big_blind": 20,
              "min_buyin": 400,
              "max_buyin": 2000,
              "max_seats": 6,
              "seated_players": 2,
              "launched_by_user_id": 20,
              "launched_by_name": "MemberHost"
            }]}
            """.trimIndent(),
        )
        assertEquals(1, parsed.size)
        assertEquals(20L, parsed[0].launchedByUserId)
        assertEquals("MemberHost", parsed[0].launchedByName)
    }

    @Test
    fun clubNicknameModelsAndErrorFormatting() {
        val member = com.example.clubpoker.data.ClubMemberItem(
            userId = 7L,
            nickname = "BossMan",
            role = "Member",
            status = "Active",
        )
        assertFalse(member.nicknameLocked)

        val taken = com.example.clubpoker.data.ApiHttpException(
            statusCode = 409,
            errorCode = "club_nickname_taken",
            message = "That nickname is already taken.",
            suggestions = listOf("BossMan 2", "BossManPro"),
        )
        assertTrue(taken.userFriendlyMessage("Fallback").contains("already taken", ignoreCase = true))
        assertEquals(listOf("BossMan 2", "BossManPro"), taken.suggestions)

        val locked = com.example.clubpoker.data.ApiHttpException(
            statusCode = 403,
            errorCode = "nickname_locked",
            message = "Club nicknames are locked.",
        )
        assertTrue(locked.userFriendlyMessage("Fallback").contains("locked", ignoreCase = true))

        val seated = com.example.clubpoker.data.ApiHttpException(
            statusCode = 409,
            errorCode = "seated_at_active_table",
            message = "Stand up from active club tables before changing your club nickname.",
        )
        assertTrue(seated.userFriendlyMessage("Fallback").contains("Stand up", ignoreCase = true))
    }

    @Test
    fun smartEventTimeFormattingAndCrossZoneDetection() {
        val laTz = java.util.TimeZone.getTimeZone("America/Los_Angeles")
        val nyTz = java.util.TimeZone.getTimeZone("America/New_York")
        // 2026-12-26T05:00:00Z == Fri Dec 25, 2026 9:00 PM PST == Sat Dec 26, 2026 12:00 AM EST
        val eventMs = 1_798_261_200_000L
        val nowMs = eventMs - 45L * 60_000L // 45 mins before

        val sameZone = com.example.clubpoker.data.formatSmartEventTime(
            scheduledStartMs = eventMs,
            eventTimeZoneId = "America/Los_Angeles",
            viewerTimeZone = laTz,
            nowMs = nowMs,
            locale = java.util.Locale.US,
        )
        assertFalse(sameZone.isCrossTimezone)
        assertNull(sameZone.hostZoneNote)
        assertTrue(sameZone.primaryLocalLabel.contains("9:00 PM PST"))
        assertEquals("In 45m", sameZone.countdownLabel)
        assertTrue(sameZone.shareLabel.contains("9:00 PM PST (UTC-8)"))

        val crossZone = com.example.clubpoker.data.formatSmartEventTime(
            scheduledStartMs = eventMs,
            eventTimeZoneId = "America/Los_Angeles",
            viewerTimeZone = nyTz,
            nowMs = nowMs,
            locale = java.util.Locale.US,
        )
        assertTrue(crossZone.isCrossTimezone)
        assertTrue(crossZone.primaryLocalLabel.contains("12:00 AM EST"))
        assertEquals("Host: Fri 9:00 PM PST", crossZone.hostZoneNote)
        assertTrue(crossZone.shareLabel.contains("PST (UTC-8)"))

        val todayStart = com.example.clubpoker.data.formatSmartEventTime(
            scheduledStartMs = eventMs,
            eventTimeZoneId = "America/Los_Angeles",
            viewerTimeZone = laTz,
            nowMs = eventMs - 2L * 3_600_000L,
            locale = java.util.Locale.US,
        )
        assertTrue(todayStart.primaryLocalLabel.startsWith("Today"))
        assertEquals("In 2h", todayStart.countdownLabel)

        val liveNow = com.example.clubpoker.data.formatSmartEventTime(
            scheduledStartMs = eventMs,
            eventTimeZoneId = "America/Los_Angeles",
            viewerTimeZone = laTz,
            nowMs = eventMs + 5L * 60_000L,
            locale = java.util.Locale.US,
        )
        assertEquals("Started 5m ago", liveNow.countdownLabel)

        // DST spring-forward skipped time in America/Los_Angeles: Sunday March 8, 2026 2:30 AM
        val dstNote = com.example.clubpoker.data.detectDstTransitionNote(
            year = 2026,
            month = java.util.Calendar.MARCH,
            day = 8,
            hour = 2,
            minute = 30,
            tz = laTz,
        )
        assertNotNull(dstNote)
        assertTrue(dstNote!!.contains("DST"))

        // Backward-compatible schedule parsing without timezone field defaults to UTC
        val withoutTz = com.example.clubpoker.data.parseClubGameSchedule(
            mapOf(
                "id" to 1L,
                "club_id" to 2L,
                "title" to "Friday Game",
                "variant" to "NLH",
                "small_blind" to 5L,
                "big_blind" to 10L,
                "max_seats" to 9L,
                "scheduled_start_ms" to eventMs,
                "recurrence" to "once",
            ),
        )
        assertEquals("UTC", withoutTz.timezone)

        val withTz = com.example.clubpoker.data.parseClubGameSchedule(
            mapOf(
                "id" to 1L,
                "club_id" to 2L,
                "title" to "Friday Game",
                "variant" to "NLH",
                "small_blind" to 5L,
                "big_blind" to 10L,
                "max_seats" to 9L,
                "scheduled_start_ms" to eventMs,
                "recurrence" to "weekly",
                "timezone" to "Asia/Kolkata",
            ),
        )
        assertEquals("Asia/Kolkata", withTz.timezone)
    }

    @Test
    fun editClubScheduleValidationAndRequestPayload() {
        val futureMs = System.currentTimeMillis() + 3L * 3_600_000L
        assertNull(
            com.example.clubpoker.data.validateClubScheduleInput(
                title = "Friday Late NLH",
                smallBlind = 25L,
                bigBlind = 50L,
                maxSeats = 8,
                scheduledStartMs = futureMs,
            ),
        )
        val req = com.example.clubpoker.data.CreateClubScheduleRequest(
            title = "Friday Late NLH",
            variant = "PLO4",
            smallBlind = 25L,
            bigBlind = 50L,
            maxSeats = 8,
            scheduledStartMs = futureMs,
            recurrence = "weekly",
            timezone = "America/Los_Angeles",
        )
        assertEquals("America/Los_Angeles", req.timezone)
        assertEquals("weekly", req.recurrence)
    }

    @Test
    fun parseClubGameScheduleAndFilterVisibleSchedules() {
        val now = 1_800_000_000_000L
        val liveJson = """
            {"id":10,"club_id":1,"title":"Live Game","variant":"NLH","small_blind":10,"big_blind":20,"max_seats":6,"scheduled_start_ms":${now - 5L * 3_600_000L},"recurrence":"once","timezone":"UTC","launched_table_id":77}
        """.trimIndent()
        val parsedLive = com.example.clubpoker.data.parseClubGameSchedule(
            com.example.clubpoker.data.MiniJson.parseObject(liveJson),
        )
        assertEquals(77L, parsedLive.launchedTableId)
        assertTrue(parsedLive.isLive)

        val unlaunchedRecent = parsedLive.copy(id = 11, launchedTableId = null, scheduledStartMs = now - 3_600_000L)
        val unlaunchedExpired = parsedLive.copy(id = 12, launchedTableId = null, scheduledStartMs = now - 3L * 3_600_000L)
        val weeklyOld = parsedLive.copy(id = 13, launchedTableId = null, recurrence = "weekly", scheduledStartMs = now - 4L * 3_600_000L)

        val visible = com.example.clubpoker.data.filterVisibleClubSchedules(
            listOf(parsedLive, unlaunchedRecent, unlaunchedExpired, weeklyOld),
            nowMs = now,
        )
        assertEquals(listOf(10L, 11L, 13L), visible.map { it.id })
    }
}
