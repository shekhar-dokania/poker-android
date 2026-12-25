package com.example.clubpoker

import com.example.clubpoker.data.FairnessVerificationStatus
import com.example.clubpoker.data.GameplayDisplayPrefs
import com.example.clubpoker.data.HandFairnessProof
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.data.NetworkQualityTracker
import com.example.clubpoker.data.SeedCeremonyContribution
import com.example.clubpoker.data.SeedCeremonyProof
import com.example.clubpoker.data.TableCreationDefaults
import com.example.clubpoker.data.TableVariantOption
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.WsConnectionState
import com.example.clubpoker.data.verifyHandFairness
import com.example.clubpoker.data.verifySeedCeremony
import com.example.clubpoker.proto.ActionAck
import com.example.clubpoker.proto.ActionApplied
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.ActionRejectReason
import com.example.clubpoker.proto.BoardPotAward
import com.example.clubpoker.proto.ChatContent
import com.example.clubpoker.proto.ChatEvent
import com.example.clubpoker.proto.DealEvent
import com.example.clubpoker.proto.DoubleBoardAwardEvent
import com.example.clubpoker.proto.FloorCommand
import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.proto.PreActionKind
import com.example.clubpoker.proto.ProtoCodec
import com.example.clubpoker.proto.RabbitHuntEvent
import com.example.clubpoker.proto.RevealedHand
import com.example.clubpoker.proto.RitOfferEvent
import com.example.clubpoker.proto.SeatSeedCommit
import com.example.clubpoker.proto.SeatStatus
import com.example.clubpoker.proto.SeatView
import com.example.clubpoker.proto.SeedCeremonyEvent
import com.example.clubpoker.proto.SeedCeremonyPhase
import com.example.clubpoker.proto.SeedCeremonyResponder
import com.example.clubpoker.proto.SeedCeremonyResponse
import com.example.clubpoker.proto.SeedCommitCmd
import com.example.clubpoker.proto.SeedRevealCmd
import com.example.clubpoker.proto.ServerEnvelope
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.SessionNotice
import com.example.clubpoker.proto.SetPreActionCmd
import com.example.clubpoker.proto.ShowMask
import com.example.clubpoker.proto.SignalQuality
import com.example.clubpoker.proto.Street
import com.example.clubpoker.proto.TableDelta
import com.example.clubpoker.proto.TableDeltaKind
import com.example.clubpoker.proto.TableSnapshot
import com.example.clubpoker.ui.table.LowCreditsAlert
import com.example.clubpoker.ui.table.PresetReaction
import com.example.clubpoker.ui.table.QueuedActionResolution
import com.example.clubpoker.ui.table.QueuedOfflineAction
import com.example.clubpoker.ui.table.SeatActionBadge
import com.example.clubpoker.ui.table.TableStateReducer
import com.example.clubpoker.ui.table.TableUiState
import com.example.clubpoker.ui.table.contextualChatPhrases
import com.example.clubpoker.ui.table.evaluateQueuedOfflineAction
import com.example.clubpoker.ui.table.formatQueuedActionLabel
import com.example.clubpoker.ui.table.isQueueableTurnAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class ProtoCodecAndReducerTest {

    @Test
    fun pokerCardDecodingMatchesBackendCardRs() {
        // rank = raw % 13 (0=2 .. 12=A), suit = raw / 13 (0=♣, 1=♦, 2=♥, 3=♠)
        val twoClubs = PokerCard(0)
        assertEquals("2", twoClubs.rankText)
        assertEquals("♣", twoClubs.suitSymbol)
        assertFalse(twoClubs.isRed)

        val aceDiamonds = PokerCard(13 + 12)
        assertEquals("A", aceDiamonds.rankText)
        assertEquals("♦", aceDiamonds.suitSymbol)
        assertTrue(aceDiamonds.isRed)

        val aceSpades = PokerCard(51)
        assertEquals("A", aceSpades.rankText)
        assertEquals("♠", aceSpades.suitSymbol)
        assertFalse(aceSpades.isRed)
    }

    @Test
    fun playerActionFrameStaysCompactUnder50Bytes() {
        val bytes = ProtoCodec.encodePlayerAction(
            clientMsgId = 42L,
            handId = 1001L,
            turnToken = 7L,
            actionKind = ActionKind.RAISE_TO,
            amount = 250L,
        )
        assertTrue("Expected < 50 bytes, got ${bytes.size}", bytes.size < 50)
    }

    @Test
    fun encodeShowCardsSupportsAllShowMaskVariants() {
        val masks = listOf(
            ShowMask.MUCK to 0,
            ShowMask.FIRST to 1,
            ShowMask.SECOND to 2,
            ShowMask.BOTH to 3,
            ShowMask.CUSTOM to 4,
        )
        for ((mask, expectedWire) in masks) {
            val encoded = ProtoCodec.encodeShowCards(
                clientMsgId = 10L,
                handId = 55L,
                mask = mask,
                customMask = if (mask == ShowMask.CUSTOM) 5 else 0,
            )
            // ClientEnvelope: field 1=client_msg_id (0x08, 0x0A), field 5=ShowCardsCmd (tag 0x2A)
            assertTrue(encoded.isNotEmpty())
            assertEquals(expectedWire, mask.wire)
            val showFieldOffset = encoded.indexOf(0x2A.toByte())
            assertTrue("Expected ShowCardsCmd field tag 0x2A for $mask", showFieldOffset >= 0)
            val bodyLen = encoded[showFieldOffset + 1].toInt() and 0xFF
            val body = encoded.copyOfRange(showFieldOffset + 2, showFieldOffset + 2 + bodyLen)
            if (mask == ShowMask.MUCK) {
                // Proto3 omits default enum value 0
                assertFalse(body.contains(0x10.toByte()))
            } else {
                val maskTagIdx = body.indexOf(0x10.toByte())
                assertTrue("Expected mask field tag 0x10 for $mask", maskTagIdx >= 0)
                assertEquals(expectedWire, body[maskTagIdx + 1].toInt())
            }
        }
    }

    @Test
    fun decodeServerEnvelopePongAndActionAck() {
        // Hand-craft ServerEnvelope(seq=9, time=1000, Pong(client=500, server=1000))
        val pongBody = byteArrayOf(
            0x08, 0xF4.toByte(), 0x03, // field 1 = 500
            0x10, 0xE8.toByte(), 0x07, // field 2 = 1000
        )
        val envBytes = ByteArrayOutputStream().apply {
            write(byteArrayOf(0x08, 0x09)) // field 1: server_seq = 9
            write(byteArrayOf(0x10, 0xE8.toByte(), 0x07)) // field 2: server_time_ms = 1000
            write(0x32) // field 6 (Pong), wire type 2
            write(pongBody.size)
            write(pongBody)
        }.toByteArray()

        val decoded = ProtoCodec.decodeServerEnvelope(envBytes)
        assertEquals(9L, decoded.serverSeq)
        assertEquals(1000L, decoded.serverTimeMs)
        val pong = (decoded.payload as ServerPayload.PongPayload).pong
        assertEquals(500L, pong.clientTsMs)
        assertEquals(1000L, pong.serverTsMs)
    }

    @Test
    fun decodeRitOfferRabbitHuntAndDoubleBoardAwardWireFrames() {
        // RitOfferEvent: timeout_ms=10000 (field 1), eligible_seats=[0,2] packed (field 2), is_resolved=false, accepted=false
        val ritBody = byteArrayOf(
            0x08, 0x90.toByte(), 0x4E, // timeout_ms = 10000
            0x12, 0x02, 0x00, 0x02, // packed eligible_seats = [0, 2]
        )
        val deltaRit = byteArrayOf(
            0x08, 0x0C, // hand_id = 12
            0x22, ritBody.size.toByte(), // field 4 = RitOffer
        ) + ritBody
        val envRit = ProtoCodec.decodeServerEnvelope(
            byteArrayOf(0x08, 0x01, 0x22, deltaRit.size.toByte()) + deltaRit,
        )
        val ritKind = ((envRit.payload as ServerPayload.Delta).delta.kind as TableDeltaKind.RitOffer).event
        assertEquals(10000, ritKind.timeoutMs)
        assertEquals(listOf(0, 2), ritKind.eligibleSeats)
        assertFalse(ritKind.isResolved)

        // RabbitHuntEvent: from_street=FLOP(2), cards=[10, 11], not_dealt=false, requested_by_seat=1
        val rhBody = byteArrayOf(
            0x08, 0x02, // from_street = FLOP
            0x12, 0x02, 0x0A, 0x0B, // cards = [10, 11]
            0x20, 0x01, // requested_by_seat = 1
        )
        val deltaRh = byteArrayOf(0x08, 0x0C, 0x32, rhBody.size.toByte()) + rhBody
        val envRh = ProtoCodec.decodeServerEnvelope(
            byteArrayOf(0x08, 0x02, 0x22, deltaRh.size.toByte()) + deltaRh,
        )
        val rhKind = ((envRh.payload as ServerPayload.Delta).delta.kind as TableDeltaKind.RabbitHunt).event
        assertEquals(Street.FLOP, rhKind.fromStreet)
        assertEquals(listOf(PokerCard(10), PokerCard(11)), rhKind.cards)
        assertEquals(1, rhKind.requestedBySeat)
    }

    @Test
    fun tableStateReducerHydratesSnapshotAndAppliesDeltas() {
        val initial = TableUiState(tableIdOrCode = "ROOM01", heroUserId = 1L)
        val snap = TableSnapshot(
            tableId = "1",
            tableName = "Friday Night",
            maxSeats = 6,
            smallBlind = 10L,
            bigBlind = 20L,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Alice", stack = 1000L, status = SeatStatus.ACTIVE),
                SeatView(seat = 1, userId = 2L, displayName = "Bob", stack = 1000L, status = SeatStatus.ACTIVE),
            ),
        )
        val afterSnap = TableStateReducer.reduce(
            initial,
            ServerEnvelope(serverSeq = 1L, payload = ServerPayload.Snapshot(snap)),
        )
        assertEquals("Friday Night", afterSnap.tableName)
        assertEquals(2, afterSnap.seatedCount)
        assertTrue(afterSnap.canDealNextHand)
        assertFalse(afterSnap.copy(handId = 1L, street = Street.SHOWDOWN).canDealNextHand)

        val showdownWithCombo = afterSnap.copy(
            handId = 1L,
            street = Street.SHOWDOWN,
            lastAwards = listOf(
                BoardPotAward(
                    boardIndex = 0,
                    potIndex = 0,
                    winnerSeats = listOf(0),
                    amountEach = 400L,
                    handDescription = "Full House, Aces full of Kings",
                    winningCards = listOf(12, 25, 38, 11, 24).map { PokerCard(it) },
                ),
            ),
        )
        assertEquals(setOf(12, 25, 38, 11, 24), showdownWithCombo.winningCardsBoardA)
        assertEquals("Full House, Aces full of Kings", showdownWithCombo.winningHandSummary)
        assertEquals(setOf(0), showdownWithCombo.winningSeatIndices)

        val deal = DealEvent(
            street = Street.PREFLOP,
            viewerHoleCards = listOf(PokerCard(51), PokerCard(38)), // As, Ah
            dealerSeat = 0,
            nextActorSeat = 0,
            turnRemainingMs = 20_000,
            turnToken = 5L,
            potTotal = 30L,
        )
        val afterDeal = TableStateReducer.reduce(
            afterSnap,
            ServerEnvelope(serverSeq = 2L, payload = ServerPayload.Delta(TableDelta(handId = 10L, kind = TableDeltaKind.Deal(deal)))),
        )
        assertEquals(Street.PREFLOP, afterDeal.street)
        assertTrue(afterDeal.isHeroTurn)
        assertEquals(2, afterDeal.heroSeat?.holeCards?.size)
        assertEquals(30L, afterDeal.potTotal)

        val action = ActionApplied(
            seat = 0,
            actionKind = ActionKind.RAISE_TO,
            amount = 60L,
            newStack = 940L,
            potTotal = 80L,
            nextActorSeat = 1,
            turnRemainingMs = 20_000,
        )
        val afterAct = TableStateReducer.reduce(
            afterDeal,
            ServerEnvelope(serverSeq = 3L, payload = ServerPayload.Delta(TableDelta(handId = 10L, kind = TableDeltaKind.Action(action)))),
        )
        assertFalse(afterAct.isHeroTurn)
        assertEquals(1, afterAct.actingSeat)
        assertEquals(940L, afterAct.heroSeat?.stack)
        assertEquals(80L, afterAct.potTotal)
    }

    @Test
    fun ritOfferPopulatesAndClearsEligibleSeatsAcrossDealAndSnapshot() {
        val base = TableUiState(
            tableIdOrCode = "ROOM01",
            heroUserId = 1L,
            handId = 10L,
            street = Street.FLOP,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Alice", stack = 1000L, status = SeatStatus.ALL_IN),
                SeatView(seat = 1, userId = 2L, displayName = "Bob", stack = 1000L, status = SeatStatus.ALL_IN),
                SeatView(seat = 2, userId = 3L, displayName = "Carol", stack = 500L, status = SeatStatus.FOLDED),
            ),
        )

        val afterOffer = TableStateReducer.reduce(
            base,
            ServerEnvelope(
                serverSeq = 4L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.RitOffer(
                            RitOfferEvent(
                                timeoutMs = 8_000,
                                eligibleSeats = listOf(0, 1),
                                isResolved = false,
                                accepted = false,
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertTrue(afterOffer.ritOffered)
        assertEquals(8_000, afterOffer.ritRemainingMs)
        assertEquals(listOf(0, 1), afterOffer.ritEligibleSeats)

        // Snapshot with ritOffered=false clears ritEligibleSeats
        val afterSnapNoRit = TableStateReducer.reduce(
            afterOffer,
            ServerEnvelope(
                serverSeq = 5L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(handId = 10L, street = Street.TURN, ritOffered = false, seats = base.seats),
                ),
            ),
        )
        assertFalse(afterSnapNoRit.ritOffered)
        assertTrue(afterSnapNoRit.ritEligibleSeats.isEmpty())

        // Deal also clears ritEligibleSeats
        val afterDeal = TableStateReducer.reduce(
            afterOffer,
            ServerEnvelope(
                serverSeq = 6L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Deal(DealEvent(street = Street.TURN)),
                    ),
                ),
            ),
        )
        assertFalse(afterDeal.ritOffered)
        assertTrue(afterDeal.ritEligibleSeats.isEmpty())
    }

    @Test
    fun doubleBoardAwardRabbitHuntAndSnapshotStaleAwardClearing() {
        val base = TableUiState(
            tableIdOrCode = "1",
            heroUserId = 1L,
            handId = 10L,
            street = Street.RIVER,
            rabbitHuntAvailable = true,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Alice", stack = 1000L, status = SeatStatus.ACTIVE),
                SeatView(seat = 1, userId = 2L, displayName = "Bob", stack = 1000L, status = SeatStatus.ACTIVE),
            ),
        )

        val awardEvent = DoubleBoardAwardEvent(
            awards = listOf(
                BoardPotAward(
                    boardIndex = 0,
                    potIndex = 0,
                    winnerSeats = listOf(0),
                    amountEach = 500L,
                    handDescription = "Flush, Ace high",
                ),
                BoardPotAward(
                    boardIndex = 1,
                    potIndex = 0,
                    winnerSeats = listOf(1),
                    amountEach = 500L,
                    handDescription = "Two Pair",
                ),
            ),
            revealedHands = listOf(
                RevealedHand(seat = 1, cards = listOf(PokerCard(12), PokerCard(25))),
            ),
        )

        val afterAward = TableStateReducer.reduce(
            base,
            ServerEnvelope(
                serverSeq = 7L,
                payload = ServerPayload.Delta(TableDelta(handId = 10L, kind = TableDeltaKind.Award(awardEvent))),
            ),
        )
        assertEquals(Street.SHOWDOWN, afterAward.street)
        assertNull(afterAward.actingSeat)
        assertEquals(2, afterAward.lastAwards.size)
        assertEquals(listOf(PokerCard(12), PokerCard(25)), afterAward.seats.first { it.seat == 1 }.holeCards)
        assertTrue(afterAward.lastActionBanner.orEmpty().contains("Alice won 500"))

        val afterRabbit = TableStateReducer.reduce(
            afterAward,
            ServerEnvelope(
                serverSeq = 8L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.RabbitHunt(
                            RabbitHuntEvent(
                                fromStreet = Street.TURN,
                                cards = listOf(PokerCard(40), PokerCard(41)),
                                notDealt = false,
                                requestedBySeat = 0,
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(listOf(PokerCard(40), PokerCard(41)), afterRabbit.rabbitHuntCards)
        assertFalse(afterRabbit.rabbitHuntAvailable)

        // Same handId on SHOWDOWN preserves awards & rabbit hunt
        val sameHandSnap = TableStateReducer.reduce(
            afterRabbit,
            ServerEnvelope(
                serverSeq = 9L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(handId = 10L, street = Street.SHOWDOWN, seats = afterRabbit.seats),
                ),
            ),
        )
        assertEquals(2, sameHandSnap.lastAwards.size)
        assertEquals(2, sameHandSnap.rabbitHuntCards.size)

        // New handId snapshot clears stale awards & rabbit hunt
        val newHandSnap = TableStateReducer.reduce(
            afterRabbit,
            ServerEnvelope(
                serverSeq = 10L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(handId = 11L, street = Street.PREFLOP, seats = afterRabbit.seats),
                ),
            ),
        )
        assertTrue(newHandSnap.lastAwards.isEmpty())
        assertTrue(newHandSnap.rabbitHuntCards.isEmpty())
    }

    @Test
    fun chatTextAndPresetReactionUpdateFeedAndSeatReactions() {
        val base = TableUiState(tableIdOrCode = "1", heroUserId = 1L)

        val afterText = TableStateReducer.reduce(
            base,
            ServerEnvelope(
                serverSeq = 1L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Chat(
                            ChatEvent(
                                senderSeat = 2,
                                senderUserId = 3L,
                                senderName = "Carol",
                                content = ChatContent.Text("Nice call!"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(1, afterText.chatMessages.size)
        assertFalse(afterText.chatMessages[0].isReaction)
        assertEquals("Nice call!", afterText.chatMessages[0].text)
        assertEquals("Nice call!", afterText.seatReactions[2])

        val afterReaction = TableStateReducer.reduce(
            afterText,
            ServerEnvelope(
                serverSeq = 2L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Chat(
                            ChatEvent(
                                senderSeat = 1,
                                senderUserId = 2L,
                                senderName = "Bob",
                                content = ChatContent.PresetReaction(PresetReaction.FIRE.id),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(2, afterReaction.chatMessages.size)
        assertTrue(afterReaction.chatMessages[1].isReaction)
        assertEquals(PresetReaction.FIRE.label, afterReaction.seatReactions[1])
    }

    @Test
    fun actionAckRejectionAndSessionNoticesUpdateStateProperly() {
        val base = TableUiState(tableIdOrCode = "1", heroUserId = 1L, pendingActionMsgId = 99L)

        val afterReject = TableStateReducer.reduce(
            base,
            ServerEnvelope(
                serverSeq = 1L,
                payload = ServerPayload.Ack(
                    ActionAck(
                        clientMsgId = 99L,
                        handId = 10L,
                        turnToken = 3L,
                        accepted = false,
                        reason = ActionRejectReason.STALE_TURN,
                    ),
                ),
            ),
        )
        assertNull(afterReject.pendingActionMsgId)
        assertEquals("Action rejected: Turn expired", afterReject.noticeBanner)

        val afterPaused = TableStateReducer.reduce(
            afterReject,
            ServerEnvelope(
                serverSeq = 2L,
                payload = ServerPayload.Notice(SessionNotice.TablePaused("Out of hosting credits", zeroBalance = true)),
            ),
        )
        assertTrue(afterPaused.isPaused)
        assertNull(afterPaused.noticeBanner)

        val afterResync = TableStateReducer.reduce(
            afterPaused,
            ServerEnvelope(
                serverSeq = 3L,
                payload = ServerPayload.Notice(SessionNotice.NeedsSnapshotResync(expectedSeq = 1L)),
            ),
        )
        assertNull(afterResync.noticeBanner)

        // Decode TakenOverByNewDevice from wire bytes and verify reducer state
        val msg = "Replaced by new login".toByteArray()
        val takeOverBody = byteArrayOf(0x0A, msg.size.toByte()) + msg
        val noticeBody = byteArrayOf(0x12, takeOverBody.size.toByte()) + takeOverBody
        val wireEnv = byteArrayOf(0x08, 0x04, 0x42, noticeBody.size.toByte()) + noticeBody
        val decodedTakeOver = ProtoCodec.decodeServerEnvelope(wireEnv)
        assertNotNull(decodedTakeOver.payload)

        val afterTakeOver = TableStateReducer.reduce(afterResync, decodedTakeOver)
        assertTrue(afterTakeOver.takenOverByOtherDevice)
        assertNull(afterTakeOver.noticeBanner)
        assertNull(afterTakeOver.statusBanner)
    }

    @Test
    fun protoCodecBoundaryValuesPlo4UnknownFieldsAndActionAckRejections() {
        // Test PLO4 4 hole cards, max Long / u64::MAX varints, empty strings, DoubleBoardAward with oddChipSeat=0,
        // ActionAck rejection reasons, and unknown wire fields (varint, 64-bit, length-delimited, 32-bit) skipping.
        val seatBytes = ByteArrayOutputStream().apply {
            // unknown varint field 99 = 123 (tag (99 << 3) | 0 = 792 = [0x98, 0x06])
            write(byteArrayOf(0x98.toByte(), 0x06, 0x7B))
            // field 1: seat = 0 (omitted)
            // field 2: user_id = Long.MAX_VALUE
            write(byteArrayOf(0x10, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x7F))
            // field 3: display_name = "" (empty string)
            write(byteArrayOf(0x1A, 0x00))
            // field 7: hole_cards = 4 PLO4 cards [0, 13, 26, 51]
            write(byteArrayOf(0x3A, 0x04, 0x00, 0x0D, 0x1A, 0x33))
            // field 8: hole_card_count = 4
            write(byteArrayOf(0x40, 0x04))
        }.toByteArray()

        val snapBytes = ByteArrayOutputStream().apply {
            // unknown 64-bit fixed field 98 (wire type 1)
            write(byteArrayOf(0x89.toByte(), 0x06, 1, 2, 3, 4, 5, 6, 7, 8))
            // unknown 32-bit fixed field 97 (wire type 5)
            write(byteArrayOf(0x8D.toByte(), 0x06, 1, 2, 3, 4))
            // field 1: table_id = ""
            write(byteArrayOf(0x0A, 0x00))
            // field 3: variant = PLO4 (1)
            write(byteArrayOf(0x18, 0x01))
            // field 4: max_seats = 9
            write(byteArrayOf(0x20, 0x09))
            // field 8: hand_id = u64::MAX (-1L)
            write(byteArrayOf(0x40, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x01))
            // field 20: seat
            write(byteArrayOf(0xA2.toByte(), 0x01, seatBytes.size.toByte()))
            write(seatBytes)
        }.toByteArray()

        val envBytes = ByteArrayOutputStream().apply {
            // unknown length-delimited field 99
            write(byteArrayOf(0x9A.toByte(), 0x06, 0x03, 0x41, 0x42, 0x43))
            // field 1: server_seq = 42
            write(byteArrayOf(0x08, 0x2A))
            // field 3: Snapshot
            write(byteArrayOf(0x1A, snapBytes.size.toByte()))
            write(snapBytes)
        }.toByteArray()

        val decoded = ProtoCodec.decodeServerEnvelope(envBytes)
        assertEquals(42L, decoded.serverSeq)
        val snap = (decoded.payload as ServerPayload.Snapshot).snapshot
        assertEquals("", snap.tableId)
        assertEquals(GameVariant.PLO4, snap.variant)
        assertEquals(9, snap.maxSeats)
        assertEquals(-1L, snap.handId)
        assertEquals(1, snap.seats.size)
        assertEquals(Long.MAX_VALUE, snap.seats[0].userId)
        assertEquals("", snap.seats[0].displayName)
        assertEquals(4, snap.seats[0].holeCardCount)
        assertEquals(listOf(PokerCard(0), PokerCard(13), PokerCard(26), PokerCard(51)), snap.seats[0].holeCards)

        // Verify ActionAck rejected decode with TABLE_PAUSED (5)
        val ackBody = byteArrayOf(0x08, 0x07, 0x30, 0x05)
        val ackEnv = ProtoCodec.decodeServerEnvelope(byteArrayOf(0x08, 0x2B, 0x2A, ackBody.size.toByte()) + ackBody)
        val ack = (ackEnv.payload as ServerPayload.Ack).ack
        assertEquals(7L, ack.clientMsgId)
        assertFalse(ack.accepted)
        assertEquals(ActionRejectReason.TABLE_PAUSED, ack.reason)
    }

    @Test
    fun decodeRabbitHuntRespectsProto3DefaultFalseAndWaiting() {
        // In Proto3, RabbitHuntEvent { from_street: Waiting (0), cards: [10], not_dealt: false, requested_by_seat: 1 }
        // omits from_street (0) and not_dealt (false) on the wire.
        val rhBody = byteArrayOf(
            0x12, 0x01, 0x0A, // field 2: cards = [10]
            0x20, 0x01, // field 4: requested_by_seat = 1
        )
        val deltaRh = byteArrayOf(0x08, 0x0C, 0x32, rhBody.size.toByte()) + rhBody
        val envRh = ProtoCodec.decodeServerEnvelope(
            byteArrayOf(0x08, 0x02, 0x22, deltaRh.size.toByte()) + deltaRh,
        )
        val rh = ((envRh.payload as ServerPayload.Delta).delta.kind as TableDeltaKind.RabbitHunt).event
        assertEquals(Street.WAITING, rh.fromStreet)
        assertFalse("Proto3 omitted boolean field 3 must decode as false", rh.notDealt)
        assertEquals(listOf(PokerCard(10)), rh.cards)
    }

    @Test
    fun tableStateReducerIgnoresStaleOutOfOrderDeltaAndMismatchedActionAck() {
        val current = TableUiState(
            tableIdOrCode = "1",
            heroUserId = 1L,
            handId = 20L,
            street = Street.TURN,
            potTotalOverride = 500L,
            actingSeat = 1,
            pendingActionMsgId = 100L,
            lastServerSeq = 10L,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Alice", stack = 750L, status = SeatStatus.ACTIVE),
                SeatView(seat = 1, userId = 2L, displayName = "Bob", stack = 750L, status = SeatStatus.ACTIVE),
            ),
        )

        // Late ActionAck for an older timed-out msgId (99L) must not clear current pendingActionMsgId (100L).
        val afterMismatchedAck = TableStateReducer.reduce(
            current,
            ServerEnvelope(
                serverSeq = 10L,
                payload = ServerPayload.Ack(
                    ActionAck(clientMsgId = 99L, handId = 20L, turnToken = 1L, accepted = true),
                ),
            ),
        )
        assertEquals(100L, afterMismatchedAck.pendingActionMsgId)

        // Out-of-order / stale TableDelta with serverSeq=5 (< lastServerSeq=10) must be ignored.
        val afterStaleDelta = TableStateReducer.reduce(
            current,
            ServerEnvelope(
                serverSeq = 5L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 19L,
                        kind = TableDeltaKind.Deal(
                            DealEvent(street = Street.PREFLOP, potTotal = 30L, nextActorSeat = 0),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(20L, afterStaleDelta.handId)
        assertEquals(Street.TURN, afterStaleDelta.street)
        assertEquals(500L, afterStaleDelta.potTotal)
        assertEquals(1, afterStaleDelta.actingSeat)
    }

    @Test
    fun lowCreditsAndZeroBalancePauseNoticesUpdateAndClearOnResumeSnapshot() {
        val initial = TableUiState(
            tableIdOrCode = "ROOM01",
            heroUserId = 10L,
            ownerId = 10L,
        )

        // 1. LowCredits sets persistent lowCreditsAlert WITHOUT duplicate noticeBanner
        val afterLowCredits = TableStateReducer.reduce(
            initial,
            ServerEnvelope(
                serverSeq = 1L,
                payload = ServerPayload.Notice(
                    SessionNotice.LowCredits(remainingMinutes = 15, balanceCentiCredits = 25L),
                ),
            ),
        )
        assertEquals(
            LowCreditsAlert(remainingMinutes = 15, balanceCentiCredits = 25L, dismissed = false),
            afterLowCredits.lowCreditsAlert,
        )
        assertNull(afterLowCredits.noticeBanner)
        assertTrue(afterLowCredits.showLowCreditsAlertPill)

        // Dismissed alert is re-activated if a newer LowCredits notice arrives (e.g. 5m threshold)
        val dismissedState = afterLowCredits.copy(
            lowCreditsAlert = afterLowCredits.lowCreditsAlert?.copy(dismissed = true),
        )
        assertFalse(dismissedState.showLowCreditsAlertPill)

        val afterFiveMinWarning = TableStateReducer.reduce(
            dismissedState,
            ServerEnvelope(
                serverSeq = 2L,
                payload = ServerPayload.Notice(
                    SessionNotice.LowCredits(remainingMinutes = 5, balanceCentiCredits = 5L),
                ),
            ),
        )
        assertEquals(
            LowCreditsAlert(remainingMinutes = 5, balanceCentiCredits = 5L, dismissed = false),
            afterFiveMinWarning.lowCreditsAlert,
        )
        assertNull(afterFiveMinWarning.noticeBanner)

        // 2. TablePaused(zeroBalance = true) sets isPaused, pauseReason, and pausedZeroBalance
        val afterZeroPaused = TableStateReducer.reduce(
            afterFiveMinWarning,
            ServerEnvelope(
                serverSeq = 3L,
                payload = ServerPayload.Notice(
                    SessionNotice.TablePaused(reason = "Hosting credits depleted", zeroBalance = true),
                ),
            ),
        )
        assertTrue(afterZeroPaused.isPaused)
        assertTrue(afterZeroPaused.pausedZeroBalance)
        assertEquals("Hosting credits depleted", afterZeroPaused.pauseReason)

        // Snapshot while still paused preserves pausedZeroBalance and pauseReason
        val pausedSnap = TableStateReducer.reduce(
            afterZeroPaused,
            ServerEnvelope(
                serverSeq = 4L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(tableId = "100", isPaused = true),
                ),
            ),
        )
        assertTrue(pausedSnap.isPaused)
        assertTrue(pausedSnap.pausedZeroBalance)
        assertEquals("Hosting credits depleted", pausedSnap.pauseReason)

        // 3. Snapshot with isPaused = false clears pausedZeroBalance and pauseReason
        val resumedSnap = TableStateReducer.reduce(
            pausedSnap,
            ServerEnvelope(
                serverSeq = 5L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(tableId = "100", isPaused = false),
                ),
            ),
        )
        assertFalse(resumedSnap.isPaused)
        assertFalse(resumedSnap.pausedZeroBalance)
        assertNull(resumedSnap.pauseReason)

        // 4. Non-zero-balance floor pause sets pausedZeroBalance = false
        val floorPaused = TableStateReducer.reduce(
            resumedSnap,
            ServerEnvelope(
                serverSeq = 6L,
                payload = ServerPayload.Notice(
                    SessionNotice.TablePaused(reason = "Paused by host", zeroBalance = false),
                ),
            ),
        )
        assertTrue(floorPaused.isPaused)
        assertFalse(floorPaused.pausedZeroBalance)
        assertEquals("Paused by host", floorPaused.pauseReason)
    }

    @Test
    fun decodeAllInRunoutFlagAndEquityBpsFieldsAndReduceCleanly() {
        fun encodeVarint(out: ByteArrayOutputStream, value: Long) {
            var v = value
            while (true) {
                if ((v and 0x7FL.inv()) == 0L) {
                    out.write(v.toInt())
                    return
                }
                out.write((v.toInt() and 0x7F) or 0x80)
                v = v ushr 7
            }
        }

        fun seatBytes(seatIdx: Int, userId: Long, equityBps: Int?): ByteArray {
            val s = ByteArrayOutputStream()
            // field 1: seat
            encodeVarint(s, (1 shl 3).toLong())
            encodeVarint(s, seatIdx.toLong())
            // field 2: user_id
            encodeVarint(s, (2 shl 3).toLong())
            encodeVarint(s, userId)
            // field 6: status
            encodeVarint(s, (6 shl 3).toLong())
            encodeVarint(s, SeatStatus.ALL_IN.wire.toLong())
            if (equityBps != null) {
                // field 13: equity_bps
                encodeVarint(s, (13 shl 3).toLong())
                encodeVarint(s, equityBps.toLong())
            }
            return s.toByteArray()
        }

        val s0 = seatBytes(0, 1L, 6850)
        val s1 = seatBytes(1, 2L, 0)
        val s2 = seatBytes(2, 3L, null)

        val snapOut = ByteArrayOutputStream().apply {
            for (seatBytesChunk in listOf(s0, s1, s2)) {
                encodeVarint(this, ((20 shl 3) or 2).toLong())
                encodeVarint(this, seatBytesChunk.size.toLong())
                write(seatBytesChunk)
            }
            // field 8: hand_id = 42
            encodeVarint(this, (8 shl 3).toLong())
            encodeVarint(this, 42L)
            // field 9: street = FLOP(2)
            encodeVarint(this, (9 shl 3).toLong())
            encodeVarint(this, Street.FLOP.wire.toLong())
            // field 30: is_all_in_runout = true
            encodeVarint(this, (30 shl 3).toLong())
            encodeVarint(this, 1L)
        }.toByteArray()

        val envOut = ByteArrayOutputStream().apply {
            encodeVarint(this, (1 shl 3).toLong())
            encodeVarint(this, 10L)
            encodeVarint(this, ((3 shl 3) or 2).toLong())
            encodeVarint(this, snapOut.size.toLong())
            write(snapOut)
        }.toByteArray()

        val decoded = ProtoCodec.decodeServerEnvelope(envOut)
        val snap = (decoded.payload as ServerPayload.Snapshot).snapshot
        assertTrue(snap.isAllInRunout)
        assertEquals(6850, snap.seats[0].equityBps)
        assertEquals(0, snap.seats[1].equityBps)
        assertNull(snap.seats[2].equityBps)

        val reduced = TableStateReducer.reduce(TableUiState(heroUserId = 1L), decoded)
        assertTrue(reduced.isAllInRunout)
        assertEquals(6850, reduced.seats[0].equityBps)

        val afterAward = TableStateReducer.reduce(
            reduced,
            ServerEnvelope(
                serverSeq = 11L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 42L,
                        kind = TableDeltaKind.Award(
                            DoubleBoardAwardEvent(
                                awards = listOf(BoardPotAward(winnerSeats = listOf(0), amountEach = 2000L)),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertFalse(afterAward.isAllInRunout)
    }

    @Test
    fun oneHandedChatUnreadBadgeAndPreviewFollowOpenMuteAndSenderRules() {
        val prefs = GameplayDisplayPrefs()
        assertFalse(prefs.chatFabOnLeft)
        assertFalse(prefs.chatMuted)

        val base = TableUiState(tableIdOrCode = "1", heroUserId = 10L)

        // 1. Incoming opponent text when closed & unmuted increments unread and sets preview
        val afterOpponentText = TableStateReducer.reduce(
            base,
            ServerEnvelope(
                serverSeq = 1L,
                serverTimeMs = 1_700_000_000_000L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 5L,
                        kind = TableDeltaKind.Chat(
                            ChatEvent(
                                senderSeat = 1,
                                senderUserId = 20L,
                                senderName = "Alice",
                                content = ChatContent.Text("Run it twice?"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(1, afterOpponentText.unreadChatCount)
        assertEquals(20L, afterOpponentText.latestChatPreview?.senderUserId)
        assertEquals(1_700_000_000_000L, afterOpponentText.latestChatPreview?.timestampMs)
        assertEquals("Run it twice?", afterOpponentText.latestChatPreview?.text)

        // 2. Incoming opponent preset reaction increments unread & shows seat reaction, but does NOT overwrite preview
        val afterReaction = TableStateReducer.reduce(
            afterOpponentText,
            ServerEnvelope(
                serverSeq = 2L,
                serverTimeMs = 1_700_000_002_000L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 5L,
                        kind = TableDeltaKind.Chat(
                            ChatEvent(
                                senderSeat = 2,
                                senderUserId = 30L,
                                senderName = "Bob",
                                content = ChatContent.PresetReaction(PresetReaction.FIRE.id),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(2, afterReaction.unreadChatCount)
        assertEquals("Run it twice?", afterReaction.latestChatPreview?.text)
        assertEquals(PresetReaction.FIRE.label, afterReaction.seatReactions[2])

        // 3. Hero's own message does NOT increment unread or set preview
        val afterHeroText = TableStateReducer.reduce(
            afterReaction.copy(latestChatPreview = null),
            ServerEnvelope(
                serverSeq = 3L,
                serverTimeMs = 1_700_000_003_000L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 5L,
                        kind = TableDeltaKind.Chat(
                            ChatEvent(
                                senderSeat = 0,
                                senderUserId = 10L,
                                senderName = "Hero",
                                content = ChatContent.Text("Sure"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(2, afterHeroText.unreadChatCount)
        assertNull(afterHeroText.latestChatPreview)

        // 4. When chat is open or muted, unread count stays frozen and preview stays null
        val whileOpen = TableStateReducer.reduce(
            base.copy(chatOpen = true),
            ServerEnvelope(
                serverSeq = 4L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 5L,
                        kind = TableDeltaKind.Chat(
                            ChatEvent(
                                senderSeat = 1,
                                senderUserId = 20L,
                                senderName = "Alice",
                                content = ChatContent.Text("Hello"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(0, whileOpen.unreadChatCount)
        assertNull(whileOpen.latestChatPreview)

        val whileMuted = TableStateReducer.reduce(
            base.copy(chatMuted = true),
            ServerEnvelope(
                serverSeq = 5L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 5L,
                        kind = TableDeltaKind.Chat(
                            ChatEvent(
                                senderSeat = 1,
                                senderUserId = 20L,
                                senderName = "Alice",
                                content = ChatContent.Text("Muted check"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(0, whileMuted.unreadChatCount)
        assertNull(whileMuted.latestChatPreview)
    }

    @Test
    fun decodeTableSnapshotTimebankAndPostHandFieldsAndAwardTimeout() {
        fun writeVarint(out: ByteArrayOutputStream, value: Long) {
            var v = value
            while ((v and 0x7FL.inv()) != 0L) {
                out.write(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
            out.write((v and 0x7F).toInt())
        }

        // TableSnapshot: field 8 hand_id=77, field 9 street=SHOWDOWN(5), field 31 post_hand_remaining_ms=4250, field 32 is_timebank_active=true
        val snapBytes = ByteArrayOutputStream().apply {
            writeVarint(this, (8 shl 3).toLong()); writeVarint(this, 77L)
            writeVarint(this, (9 shl 3).toLong()); writeVarint(this, Street.SHOWDOWN.wire.toLong())
            writeVarint(this, (31 shl 3).toLong()); writeVarint(this, 4250L)
            writeVarint(this, (32 shl 3).toLong()); writeVarint(this, 1L)
        }.toByteArray()
        val envSnapBytes = ByteArrayOutputStream().apply {
            writeVarint(this, (1 shl 3).toLong()); writeVarint(this, 12L)
            writeVarint(this, ((3 shl 3) or 2).toLong()); writeVarint(this, snapBytes.size.toLong())
            write(snapBytes)
        }.toByteArray()

        val decodedSnap = (ProtoCodec.decodeServerEnvelope(envSnapBytes).payload as ServerPayload.Snapshot).snapshot
        assertEquals(77L, decodedSnap.handId)
        assertEquals(4250, decodedSnap.postHandRemainingMs)
        assertTrue(decodedSnap.isTimebankActive)

        // DoubleBoardAwardEvent: field 3 post_hand_timeout_ms = 5000
        val awardBody = ByteArrayOutputStream().apply {
            writeVarint(this, (3 shl 3).toLong()); writeVarint(this, 5000L)
        }.toByteArray()
        val deltaBody = ByteArrayOutputStream().apply {
            writeVarint(this, (1 shl 3).toLong()); writeVarint(this, 77L)
            writeVarint(this, ((5 shl 3) or 2).toLong()); writeVarint(this, awardBody.size.toLong())
            write(awardBody)
        }.toByteArray()
        val envAwardBytes = ByteArrayOutputStream().apply {
            writeVarint(this, (1 shl 3).toLong()); writeVarint(this, 13L)
            writeVarint(this, ((4 shl 3) or 2).toLong()); writeVarint(this, deltaBody.size.toLong())
            write(deltaBody)
        }.toByteArray()

        val awardEv = ((ProtoCodec.decodeServerEnvelope(envAwardBytes).payload as ServerPayload.Delta).delta.kind as TableDeltaKind.Award).event
        assertEquals(5000, awardEv.postHandTimeoutMs)
    }

    @Test
    fun encodeActivateTimebankAndAllFloorCommandsMatchProtoWireFormat() {
        // ActivateTimebankCmd: ClientEnvelope field 11 -> tag (11<<3)|2 = 0x5A
        val tbBytes = ProtoCodec.encodeActivateTimebank(clientMsgId = 7L, handId = 55L, turnToken = 9L)
        assertTrue(tbBytes.isNotEmpty())
        val expectedTb = byteArrayOf(
            0x08, 0x07, // client_msg_id = 7
            0x5A, 0x04, // field 11, len 4
            0x08, 0x37, // hand_id = 55
            0x10, 0x09, // turn_token = 9
        )
        assertTrue(tbBytes.contentEquals(expectedTb))

        // FloorCommand: KickPlayer (field 4 inside FloorCommand, tag 0x22)
        val kickBytes = ProtoCodec.encodeFloorCommand(
            clientMsgId = 1L,
            command = FloorCommand.KickPlayer(userId = 42L, seat = 3, banFromClub = false, reason = "AFK"),
        )
        assertTrue(kickBytes.isNotEmpty())
        // ClientEnvelope field 9 -> tag 0x4A
        assertTrue(kickBytes.contains(0x4A.toByte()))
        // FloorCommand field 4 -> tag 0x22
        assertTrue(kickBytes.contains(0x22.toByte()))

        // FloorCommand: AdjustStackCmd with negative delta (-250 -> zigzag 499 = [0xF3, 0x03])
        val adjustBytes = ProtoCodec.encodeFloorCommand(
            clientMsgId = 2L,
            command = FloorCommand.AdjustStackCmd(seat = 1, delta = -250L, reason = "Fix"),
        )
        // Field 6 inside FloorCommand -> tag (6<<3)|2 = 0x32; inside AdjustStackCmd field 2 -> tag 0x10, value [0xF3, 0x03]
        assertTrue(adjustBytes.contains(0x32.toByte()))
        val idx = adjustBytes.indexOf(0x10.toByte())
        assertTrue(idx >= 0 && idx + 2 < adjustBytes.size)
        assertEquals(0xF3.toByte(), adjustBytes[idx + 1])
        assertEquals(0x03.toByte(), adjustBytes[idx + 2])

        // Verify remaining FloorCommand variants encode cleanly without throwing
        assertTrue(ProtoCodec.encodeFloorCommand(3L, FloorCommand.ApproveBuyIn("req-1", 10L, 500L, true)).isNotEmpty())
        assertTrue(ProtoCodec.encodeFloorCommand(4L, FloorCommand.PauseTable(true, "Break")).isNotEmpty())
        assertTrue(ProtoCodec.encodeFloorCommand(5L, FloorCommand.QueueBombPot(40L, true)).isNotEmpty())
        assertTrue(ProtoCodec.encodeFloorCommand(6L, FloorCommand.ForceSitOut(10L, 2)).isNotEmpty())
    }

    @Test
    fun reducerClearsFoldedCardsTracksTimebankAndAdvancesAllTimersBy250ms() {
        val base = TableUiState(
            tableIdOrCode = "1",
            heroUserId = 1L,
            handId = 10L,
            street = Street.FLOP,
            actingSeat = 1,
            turnRemainingMs = 5_000,
            turnTotalMs = 20_000,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 1000L, status = SeatStatus.ACTIVE, holeCards = listOf(PokerCard(0), PokerCard(1)), holeCardCount = 2),
                SeatView(seat = 1, userId = 2L, displayName = "Opp", stack = 1000L, status = SeatStatus.ACTIVE, holeCardCount = 2),
            ),
        )

        // Folding opponent clears holeCards & holeCardCount immediately
        val afterFold = TableStateReducer.reduce(
            base,
            ServerEnvelope(
                serverSeq = 1L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Action(
                            ActionApplied(seat = 1, actionKind = ActionKind.FOLD, newStack = 1000L, potTotal = 40L, nextActorSeat = null),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(SeatStatus.FOLDED, afterFold.seats[1].status)
        assertEquals(0, afterFold.seats[1].holeCardCount)
        assertTrue(afterFold.seats[1].holeCards.isEmpty())

        // Award populates postHandRemainingMs and clears actingSeat/isTimebankActive
        val afterAward = TableStateReducer.reduce(
            afterFold.copy(isTimebankActive = true),
            ServerEnvelope(
                serverSeq = 2L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Award(
                            DoubleBoardAwardEvent(
                                awards = listOf(BoardPotAward(winnerSeats = listOf(0), amountEach = 40L)),
                                postHandTimeoutMs = 5_000,
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(5_000, afterAward.postHandRemainingMs)
        assertEquals(5_000, afterAward.postHandTotalMs)
        assertFalse(afterAward.isTimebankActive)

        // 250ms ticker decrements turnRemainingMs, ritRemainingMs, and postHandRemainingMs cleanly
        val tickingState = afterAward.copy(
            actingSeat = 0,
            turnRemainingMs = 1_000,
            ritOffered = true,
            ritRemainingMs = 2_000,
            postHandRemainingMs = 5_000,
        )
        val afterTick = TableStateReducer.advanceTimersTick(tickingState, 250)
        assertEquals(750, afterTick.turnRemainingMs)
        assertEquals(1_750, afterTick.ritRemainingMs)
        assertEquals(4_750, afterTick.postHandRemainingMs)

        // Paused state freezes all countdowns
        val afterPausedTick = TableStateReducer.advanceTimersTick(afterTick.copy(isPaused = true), 250)
        assertEquals(750, afterPausedTick.turnRemainingMs)
        assertEquals(1_750, afterPausedTick.ritRemainingMs)
        assertEquals(4_750, afterPausedTick.postHandRemainingMs)

        // Timebank activation snapshot expands turnTotalMs smoothly
        val afterTbSnap = TableStateReducer.reduce(
            afterTick,
            ServerEnvelope(
                serverSeq = 3L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(
                        handId = 10L,
                        street = Street.TURN,
                        actingSeat = 0,
                        turnToken = afterTick.turnToken,
                        turnRemainingMs = 35_000,
                        isTimebankActive = true,
                    ),
                ),
            ),
        )
        assertTrue(afterTbSnap.isTimebankActive)
        assertEquals(35_000, afterTbSnap.turnRemainingMs)
        assertEquals(35_000, afterTbSnap.turnTotalMs)
    }

    @Test
    fun userPreferencesStorePersistsRealFeltGuideAndTimebankDefaults() {
        val backing = linkedMapOf<String, Any?>()
        val fakePrefs = object : android.content.SharedPreferences {
            override fun getAll(): MutableMap<String, *> = backing
            override fun getString(key: String?, defValue: String?): String? = backing[key] as? String ?: defValue
            override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
            override fun getInt(key: String?, defValue: Int): Int = (backing[key] as? Int) ?: defValue
            override fun getLong(key: String?, defValue: Long): Long = (backing[key] as? Long) ?: defValue
            override fun getFloat(key: String?, defValue: Float): Float = (backing[key] as? Float) ?: defValue
            override fun getBoolean(key: String?, defValue: Boolean): Boolean = (backing[key] as? Boolean) ?: defValue
            override fun contains(key: String?): Boolean = backing.containsKey(key)
            override fun edit(): android.content.SharedPreferences.Editor = object : android.content.SharedPreferences.Editor {
                private val pending = linkedMapOf<String, Any?>()
                override fun putString(key: String?, value: String?): android.content.SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
                override fun putStringSet(key: String?, values: MutableSet<String>?): android.content.SharedPreferences.Editor = this
                override fun putInt(key: String?, value: Int): android.content.SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
                override fun putLong(key: String?, value: Long): android.content.SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
                override fun putFloat(key: String?, value: Float): android.content.SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
                override fun putBoolean(key: String?, value: Boolean): android.content.SharedPreferences.Editor { if (key != null) pending[key] = value; return this }
                override fun remove(key: String?): android.content.SharedPreferences.Editor { if (key != null) pending[key] = null; return this }
                override fun clear(): android.content.SharedPreferences.Editor { backing.clear(); return this }
                override fun commit(): Boolean { apply(); return true }
                override fun apply() { pending.forEach { (k, v) -> if (v == null) backing.remove(k) else backing[k] = v } }
            }
            override fun registerOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
            override fun unregisterOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
        }

        val store = UserPreferencesStore(fakePrefs)
        assertFalse(store.loadDisplayPrefs().hasSeenRealFeltGuide)
        assertTrue(store.loadDisplayPrefs().showHandStrength)
        assertEquals(30_000L, store.loadTableCreationDefaults().timebankInitialMs)

        store.setShowHandStrength(false)
        assertFalse(store.loadDisplayPrefs().showHandStrength)
        store.setShowHandStrength(true)
        assertTrue(store.loadDisplayPrefs().showHandStrength)

        store.markRealFeltGuideSeen()
        assertTrue(store.loadDisplayPrefs().hasSeenRealFeltGuide)

        store.setHasSeenRealFeltGuide(false)
        assertFalse(store.loadDisplayPrefs().hasSeenRealFeltGuide)

        store.saveTableCreationDefaults(TableCreationDefaults(timebankInitialMs = 60_000L))
        assertEquals(60_000L, store.loadTableCreationDefaults().timebankInitialMs)

        store.saveTableCreationDefaults(
            TableCreationDefaults(
                variant = TableVariantOption.ROE,
                timebankInitialMs = 30_000L,
                timebankMaxChips = 5,
                requireBuyinApproval = true,
            ),
        )
        val reloaded = store.loadTableCreationDefaults()
        assertEquals(TableVariantOption.ROE, reloaded.variant)
        assertEquals(5, reloaded.timebankMaxChips)
        assertTrue(reloaded.requireBuyinApproval)
    }

    @Test
    fun decodeTableSnapshotFields33To36AndSeatViewField14AndPropagateToUiState() {
        fun ByteArrayOutputStream.writeVarint(value: Long) {
            var v = value
            while ((v and 0x7FL.inv()) != 0L) {
                write(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
            write((v and 0x7F).toInt())
        }
        fun ByteArrayOutputStream.writeTagVarint(field: Int, value: Long) {
            writeVarint((field shl 3).toLong())
            writeVarint(value)
        }

        val seatBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, 2L) // seat = 2
            writeTagVarint(2, 77L) // userId = 77
            writeTagVarint(6, SeatStatus.ACTIVE.wire.toLong())
            writeTagVarint(14, 3L) // timebank_chips = 3
        }.toByteArray()

        val snapBytes = ByteArrayOutputStream().apply {
            writeTagVarint(3, GameVariant.PLO4.wire.toLong())
            writeTagVarint(8, 42L) // handId
            // field 20 (wire type 2) = SeatView
            writeVarint(((20 shl 3) or 2).toLong())
            writeVarint(seatBytes.size.toLong())
            write(seatBytes)
            writeTagVarint(33, 1L) // is_roe = true
            writeTagVarint(34, 1L) // require_buyin_approval = true
            writeTagVarint(35, 4L) // pending_buyin_request_count = 4
            writeTagVarint(36, 30_000L) // timebank_chip_ms = 30_000
        }.toByteArray()

        val envBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, 9L)
            writeVarint(((3 shl 3) or 2).toLong())
            writeVarint(snapBytes.size.toLong())
            write(snapBytes)
        }.toByteArray()

        val env = ProtoCodec.decodeServerEnvelope(envBytes)
        val snap = (env.payload as ServerPayload.Snapshot).snapshot
        assertEquals(GameVariant.PLO4, snap.variant)
        assertTrue(snap.isRoe)
        assertTrue(snap.requireBuyinApproval)
        assertEquals(4, snap.pendingBuyinRequestCount)
        assertEquals(30_000, snap.timebankChipMs)
        assertEquals(3, snap.seats.first { it.seat == 2 }.timebankChips)

        val state = TableStateReducer.reduce(TableUiState(tableIdOrCode = "1", heroUserId = 77L), env)
        assertTrue(state.isRoe)
        assertTrue(state.requireBuyinApproval)
        assertEquals(4, state.pendingBuyinRequestCount)
        assertEquals(30_000, state.timebankChipMs)
        assertEquals(3, state.heroSeat?.timebankChips)
    }

    @Test
    fun cleanIdleSnapshotClearsStaleShowdownBannerRevealedHandsAndHeroCards() {
        val dirtyState = TableUiState(
            tableIdOrCode = "1",
            heroUserId = 1L,
            handId = 10L,
            street = Street.SHOWDOWN,
            seats = listOf(
                SeatView(
                    seat = 0,
                    userId = 1L,
                    displayName = "Alice",
                    stack = 1200L,
                    status = SeatStatus.ACTIVE,
                    holeCards = listOf(PokerCard(51), PokerCard(38)),
                    holeCardCount = 2,
                ),
                SeatView(
                    seat = 1,
                    userId = 2L,
                    displayName = "Bob",
                    stack = 800L,
                    status = SeatStatus.ACTIVE,
                    holeCards = listOf(PokerCard(12), PokerCard(25)),
                    holeCardCount = 2,
                ),
            ),
            lastAwards = listOf(
                BoardPotAward(
                    boardIndex = 0,
                    potIndex = 0,
                    winnerSeats = listOf(0),
                    amountEach = 400L,
                    handDescription = "Pair of Aces",
                ),
            ),
            showdownRevealedSeats = setOf(0, 1),
            showMuckChoice = ShowMask.BOTH,
            showMuckCustomMask = 3,
            showMuckDecidedHandId = 10L,
            lastActionBanner = "Alice won 400",
            seatActionBadges = mapOf(0 to SeatActionBadge("BET 100", ActionKind.BET, 5L)),
        )

        // 1. Snapshot with handId == 0L clears everything
        val afterZeroHand = TableStateReducer.reduce(
            dirtyState,
            ServerEnvelope(
                serverSeq = 10L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(
                        handId = 0L,
                        street = Street.WAITING,
                        seats = listOf(
                            SeatView(seat = 0, userId = 1L, status = SeatStatus.ACTIVE, stack = 1200L),
                            SeatView(seat = 1, userId = 2L, status = SeatStatus.ACTIVE, stack = 800L),
                        ),
                    ),
                ),
            ),
        )
        assertTrue(afterZeroHand.lastAwards.isEmpty())
        assertTrue(afterZeroHand.showdownRevealedSeats.isEmpty())
        assertNull(afterZeroHand.showMuckChoice)
        assertEquals(0, afterZeroHand.showMuckCustomMask)
        assertNull(afterZeroHand.showMuckDecidedHandId)
        assertNull(afterZeroHand.lastActionBanner)
        assertTrue(afterZeroHand.seatActionBadges.isEmpty())
        assertTrue(afterZeroHand.heroSeat?.holeCards.orEmpty().isEmpty())

        // 2. Same handId snapshot with empty boardA, empty holeCards & holeCardCount == 0, actingSeat == null
        val afterCleanIdleSameHand = TableStateReducer.reduce(
            dirtyState,
            ServerEnvelope(
                serverSeq = 11L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(
                        handId = 10L,
                        street = Street.WAITING,
                        boardA = emptyList(),
                        actingSeat = null,
                        seats = listOf(
                            SeatView(seat = 0, userId = 1L, status = SeatStatus.ACTIVE, stack = 1200L),
                            SeatView(seat = 1, userId = 2L, status = SeatStatus.ACTIVE, stack = 800L),
                        ),
                    ),
                ),
            ),
        )
        assertTrue(afterCleanIdleSameHand.lastAwards.isEmpty())
        assertTrue(afterCleanIdleSameHand.showdownRevealedSeats.isEmpty())
        assertNull(afterCleanIdleSameHand.showMuckChoice)
        assertNull(afterCleanIdleSameHand.showMuckDecidedHandId)
        assertNull(afterCleanIdleSameHand.lastActionBanner)
        assertTrue(afterCleanIdleSameHand.heroSeat?.holeCards.orEmpty().isEmpty())
    }

    @Test
    fun preActionKindWireRoundTripsEncodeSetPreActionAndSnapshotFields37And38() {
        val expectedWires = listOf(
            PreActionKind.PRE_ACTION_NONE to 0,
            PreActionKind.PRE_ACTION_CHECK_OR_FOLD to 1,
            PreActionKind.PRE_ACTION_CHECK to 2,
            PreActionKind.PRE_ACTION_CALL to 3,
            PreActionKind.PRE_ACTION_CALL_ANY to 4,
            PreActionKind.PRE_ACTION_FOLD to 5,
        )
        for ((kind, wire) in expectedWires) {
            assertEquals(wire, kind.wire)
            assertEquals(kind, PreActionKind.fromWire(wire))
        }
        assertEquals(PreActionKind.PRE_ACTION_NONE, PreActionKind.fromWire(99))

        // Zero-value SetPreActionCmd must still emit field 12 length-delimited submessage (0x62 0x00)
        val zeroClear = ProtoCodec.encodeSetPreAction(
            clientMsgId = 1L,
            handId = 0L,
            kind = PreActionKind.PRE_ACTION_NONE,
            expectedBet = 0L,
        )
        assertTrue(zeroClear.contentEquals(byteArrayOf(0x08, 0x01, 0x62, 0x00)))
        val (zeroMsgId, zeroCmd) = ProtoCodec.decodeSetPreActionEnvelope(zeroClear)
        assertEquals(1L, zeroMsgId)
        assertEquals(SetPreActionCmd(0L, PreActionKind.PRE_ACTION_NONE, 0L), zeroCmd)

        for ((kind, _) in expectedWires) {
            val expectedBet = if (kind == PreActionKind.PRE_ACTION_CALL) 60L else 0L
            val encoded = ProtoCodec.encodeSetPreAction(
                clientMsgId = 42L,
                handId = 9001L,
                kind = kind,
                expectedBet = expectedBet,
            )
            val (msgId, cmd) = ProtoCodec.decodeSetPreActionEnvelope(encoded)
            assertEquals(42L, msgId)
            assertEquals(9001L, cmd.handId)
            assertEquals(kind, cmd.kind)
            assertEquals(expectedBet, cmd.expectedBet)
        }

        // Decode TableSnapshot fields 37 (viewer_pre_action) & 38 (viewer_pre_action_amount)
        fun ByteArrayOutputStream.writeVarint(value: Long) {
            var v = value
            while ((v and 0x7FL.inv()) != 0L) {
                write(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
            write((v and 0x7F).toInt())
        }
        fun ByteArrayOutputStream.writeTagVarint(field: Int, value: Long) {
            writeVarint((field shl 3).toLong())
            writeVarint(value)
        }

        val snapBytes = ByteArrayOutputStream().apply {
            writeTagVarint(8, 55L) // hand_id = 55
            writeTagVarint(9, Street.FLOP.wire.toLong())
            writeTagVarint(37, PreActionKind.PRE_ACTION_CALL.wire.toLong())
            writeTagVarint(38, 120L)
        }.toByteArray()
        val envBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, 20L)
            writeVarint(((3 shl 3) or 2).toLong())
            writeVarint(snapBytes.size.toLong())
            write(snapBytes)
        }.toByteArray()

        val decodedEnv = ProtoCodec.decodeServerEnvelope(envBytes)
        val snap = (decodedEnv.payload as ServerPayload.Snapshot).snapshot
        assertEquals(PreActionKind.PRE_ACTION_CALL, snap.viewerPreAction)
        assertEquals(120L, snap.viewerPreActionAmount)

        // Omitted fields 37 & 38 default to PRE_ACTION_NONE / 0L
        val defaultSnapEnv = ProtoCodec.decodeServerEnvelope(
            ByteArrayOutputStream().apply {
                writeTagVarint(1, 21L)
                writeVarint(((3 shl 3) or 2).toLong())
                writeVarint(2L)
                writeTagVarint(8, 55L)
            }.toByteArray(),
        )
        val defaultSnap = (defaultSnapEnv.payload as ServerPayload.Snapshot).snapshot
        assertEquals(PreActionKind.PRE_ACTION_NONE, defaultSnap.viewerPreAction)
        assertEquals(0L, defaultSnap.viewerPreActionAmount)
    }

    @Test
    fun tableStateReducerHandlesPreActionHydrationEscalationAndClearing() {
        val seats = listOf(
            SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 1000L, streetBet = 20L, status = SeatStatus.ACTIVE, holeCardCount = 2),
            SeatView(seat = 1, userId = 2L, displayName = "Villain", stack = 1000L, streetBet = 20L, status = SeatStatus.ACTIVE, holeCardCount = 2),
        )
        val base = TableUiState(
            tableIdOrCode = "1",
            heroUserId = 1L,
            handId = 10L,
            street = Street.PREFLOP,
            actingSeat = 1,
            currentBet = 20L,
            seats = seats,
        )

        // 1. Snapshot hydrates viewerPreAction when Hero is waiting
        val hydrated = TableStateReducer.reduce(
            base,
            ServerEnvelope(
                serverSeq = 1L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(
                        handId = 10L,
                        street = Street.PREFLOP,
                        actingSeat = 1,
                        currentBet = 20L,
                        seats = seats,
                        viewerPreAction = PreActionKind.PRE_ACTION_CHECK,
                        viewerPreActionAmount = 0L,
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_CHECK, hydrated.viewerPreAction)
        assertEquals(0L, hydrated.viewerPreActionAmount)

        // 2. Opponent check (no bet escalation) keeps PRE_ACTION_CHECK until Hero's turn
        val afterCheckToOther = TableStateReducer.reduce(
            hydrated.copy(seats = seats + SeatView(seat = 2, userId = 3L, displayName = "Carol", stack = 1000L, streetBet = 20L, status = SeatStatus.ACTIVE)),
            ServerEnvelope(
                serverSeq = 2L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Action(
                            ActionApplied(seat = 1, actionKind = ActionKind.CHECK, nextActorSeat = 2),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_CHECK, afterCheckToOther.viewerPreAction)

        // 3. Bet escalation clears PRE_ACTION_CHECK immediately
        val afterRaiseClearsCheck = TableStateReducer.reduce(
            afterCheckToOther,
            ServerEnvelope(
                serverSeq = 3L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Action(
                            ActionApplied(seat = 2, actionKind = ActionKind.RAISE_TO, amount = 60L, newStack = 940L, potTotal = 100L, nextActorSeat = 1),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_NONE, afterRaiseClearsCheck.viewerPreAction)
        assertEquals(0L, afterRaiseClearsCheck.viewerPreActionAmount)

        // 4. PRE_ACTION_CALL clears when newCurrentBet > viewerPreActionAmount, preserves when <=
        val withPreCall = afterRaiseClearsCheck.copy(
            viewerPreAction = PreActionKind.PRE_ACTION_CALL,
            viewerPreActionAmount = 60L,
        )
        val afterFlatCall = TableStateReducer.reduce(
            withPreCall,
            ServerEnvelope(
                serverSeq = 4L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Action(
                            ActionApplied(seat = 1, actionKind = ActionKind.CALL, amount = 40L, newStack = 940L, potTotal = 140L, nextActorSeat = 2),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_CALL, afterFlatCall.viewerPreAction)
        assertEquals(60L, afterFlatCall.viewerPreActionAmount)

        val afterReRaiseClearsCall = TableStateReducer.reduce(
            afterFlatCall,
            ServerEnvelope(
                serverSeq = 5L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Action(
                            ActionApplied(seat = 2, actionKind = ActionKind.RAISE_TO, amount = 180L, newStack = 820L, potTotal = 260L, nextActorSeat = 1),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_NONE, afterReRaiseClearsCall.viewerPreAction)
        assertEquals(0L, afterReRaiseClearsCall.viewerPreActionAmount)

        // 5. PRE_ACTION_CALL_ANY survives bet escalation, clears when Hero becomes nextActorSeat
        val withCallAny = afterReRaiseClearsCall.copy(
            viewerPreAction = PreActionKind.PRE_ACTION_CALL_ANY,
            viewerPreActionAmount = 0L,
        )
        val afterAllInSurvives = TableStateReducer.reduce(
            withCallAny,
            ServerEnvelope(
                serverSeq = 6L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Action(
                            ActionApplied(seat = 1, actionKind = ActionKind.ALL_IN, amount = 940L, newStack = 0L, potTotal = 1200L, nextActorSeat = 2),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_CALL_ANY, afterAllInSurvives.viewerPreAction)

        val afterTurnMovesToHero = TableStateReducer.reduce(
            afterAllInSurvives,
            ServerEnvelope(
                serverSeq = 7L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Action(
                            ActionApplied(seat = 2, actionKind = ActionKind.CALL, amount = 820L, newStack = 0L, potTotal = 2020L, nextActorSeat = 0),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_NONE, afterTurnMovesToHero.viewerPreAction)

        // 6. Street Deal and Award also clear viewerPreAction
        val withFoldOnFlop = afterAllInSurvives.copy(
            viewerPreAction = PreActionKind.PRE_ACTION_FOLD,
            viewerPreActionAmount = 0L,
        )
        val afterStreetDeal = TableStateReducer.reduce(
            withFoldOnFlop,
            ServerEnvelope(
                serverSeq = 8L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Deal(
                            DealEvent(street = Street.FLOP, nextActorSeat = 1, potTotal = 200L),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_NONE, afterStreetDeal.viewerPreAction)

        val afterAward = TableStateReducer.reduce(
            afterStreetDeal.copy(viewerPreAction = PreActionKind.PRE_ACTION_CALL_ANY),
            ServerEnvelope(
                serverSeq = 9L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 10L,
                        kind = TableDeltaKind.Award(
                            DoubleBoardAwardEvent(
                                awards = listOf(BoardPotAward(winnerSeats = listOf(0), amountEach = 200L)),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_NONE, afterAward.viewerPreAction)

        // 7. Snapshot with actingSeat == hero.seat clears stale viewerPreAction
        val heroTurnSnap = TableStateReducer.reduce(
            withFoldOnFlop,
            ServerEnvelope(
                serverSeq = 10L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(
                        handId = 10L,
                        street = Street.FLOP,
                        actingSeat = 0,
                        seats = seats,
                        viewerPreAction = PreActionKind.PRE_ACTION_FOLD,
                    ),
                ),
            ),
        )
        assertEquals(PreActionKind.PRE_ACTION_NONE, heroTurnSnap.viewerPreAction)
    }

    @Test
    fun decodeFairnessHashField39OnSnapshotAndField12OnDealEventAndPropagateUiState() {
        fun ByteArrayOutputStream.writeVarint(value: Long) {
            var v = value
            while ((v and 0x7FL.inv()) != 0L) {
                write(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
            write((v and 0x7F).toInt())
        }
        fun ByteArrayOutputStream.writeTagVarint(field: Int, value: Long) {
            writeVarint((field shl 3).toLong())
            writeVarint(value)
        }
        fun ByteArrayOutputStream.writeTagString(field: Int, value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            writeVarint(((field shl 3) or 2).toLong())
            writeVarint(bytes.size.toLong())
            write(bytes)
        }

        val hash1 = "a".repeat(64)
        val snapBytes = ByteArrayOutputStream().apply {
            writeTagVarint(8, 25L) // handId
            writeTagVarint(9, Street.FLOP.wire.toLong())
            writeTagVarint(11, 0L) // actingSeat = 0 (active hand, not clean idle)
            writeTagString(39, hash1)
        }.toByteArray()
        val snapEnvBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, 5L)
            writeVarint(((3 shl 3) or 2).toLong())
            writeVarint(snapBytes.size.toLong())
            write(snapBytes)
        }.toByteArray()

        val snapEnv = ProtoCodec.decodeServerEnvelope(snapEnvBytes)
        val decodedSnap = (snapEnv.payload as ServerPayload.Snapshot).snapshot
        assertEquals(hash1, decodedSnap.fairnessHash)

        var state = TableStateReducer.reduce(TableUiState(tableIdOrCode = "1", heroUserId = 1L), snapEnv)
        assertEquals(hash1, state.fairnessHash)

        // Subsequent street DealEvent without field 12 preserves current hand hash
        val turnDealBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, Street.TURN.wire.toLong())
        }.toByteArray()
        val turnDeltaBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, 25L)
            writeVarint(((3 shl 3) or 2).toLong())
            writeVarint(turnDealBytes.size.toLong())
            write(turnDealBytes)
        }.toByteArray()
        val turnEnvBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, 6L)
            writeVarint(((4 shl 3) or 2).toLong())
            writeVarint(turnDeltaBytes.size.toLong())
            write(turnDeltaBytes)
        }.toByteArray()

        state = TableStateReducer.reduce(state, ProtoCodec.decodeServerEnvelope(turnEnvBytes))
        assertEquals(hash1, state.fairnessHash)

        // New hand DealEvent carrying field 12 replaces fairnessHash
        val hash2 = "b".repeat(64)
        val newHandDealBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, Street.PREFLOP.wire.toLong())
            writeTagString(12, hash2)
        }.toByteArray()
        val newHandDeltaBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, 26L)
            writeVarint(((3 shl 3) or 2).toLong())
            writeVarint(newHandDealBytes.size.toLong())
            write(newHandDealBytes)
        }.toByteArray()
        val newHandEnvBytes = ByteArrayOutputStream().apply {
            writeTagVarint(1, 7L)
            writeVarint(((4 shl 3) or 2).toLong())
            writeVarint(newHandDeltaBytes.size.toLong())
            write(newHandDeltaBytes)
        }.toByteArray()

        val decodedNewDeal = ((ProtoCodec.decodeServerEnvelope(newHandEnvBytes).payload as ServerPayload.Delta).delta.kind as TableDeltaKind.Deal).event
        assertEquals(hash2, decodedNewDeal.fairnessHash)
        state = TableStateReducer.reduce(state, ProtoCodec.decodeServerEnvelope(newHandEnvBytes))
        assertEquals(hash2, state.fairnessHash)

        // Finished & paused clears fairnessHash
        val cleared = TableStateReducer.clearFinishedHandIfPausedOrTerminated(
            state.copy(isPaused = true, street = Street.SHOWDOWN),
        )
        assertEquals("", cleared.fairnessHash)
    }

    @Test
    fun verifyHandFairnessValidStandardRitDoubleBoardRabbitHuntAndRejectsTampering() {
        fun sha256Hex(input: String): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(java.util.Locale.US, it.toInt() and 0xFF) }
        }
        fun makeReplay(
            runoutCards: List<Int>,
            boardA: List<Int>,
            boardB: List<Int>? = null,
            rabbitHunt: List<Int> = emptyList(),
        ): HandReplayView {
            val salt = "0123456789abcdef".repeat(4)
            val runoutCodes = runoutCards.map { PokerCard(it).canonicalCode }
            val preimage = "v1:runout=${runoutCodes.joinToString(",")}:salt=$salt"
            return HandReplayView(
                handId = 99L,
                tableId = 1L,
                variant = "Nlh",
                smallBlind = 10L,
                bigBlind = 20L,
                totalPot = 400L,
                boardA = boardA,
                boardB = boardB,
                rabbitHuntCards = rabbitHunt,
                participants = emptyList(),
                anonymized = false,
                textSummary = "",
                fairness = HandFairnessProof(
                    hash = sha256Hex(preimage),
                    runout = runoutCodes,
                    runoutCards = runoutCards,
                    salt = salt,
                    preimage = preimage,
                ),
            )
        }

        // Canonical Ten card check: 34 = 2*13 + 8 -> 10 of Hearts = "Th"
        assertEquals("Th", PokerCard(34).canonicalCode)

        // 1. Standard NLH with Rabbit Hunt (flop + turn dealt, river rabbit-hunted)
        val runout = listOf(51, 34, 0, 14, 29, 5, 19, 31, 40, 12)
        val standardWithRabbit = makeReplay(
            runoutCards = runout,
            boardA = listOf(51, 34, 0, 14),
            rabbitHunt = listOf(29),
        )
        assertEquals(FairnessVerificationStatus.VERIFIED, verifyHandFairness(standardWithRabbit).status)

        // 2. Flop Run-It-Twice (Board A takes turn+river from [3,4], Board B shares flop [0..2] + takes [5,6])
        val flopRit = makeReplay(
            runoutCards = runout,
            boardA = listOf(51, 34, 0, 14, 29),
            boardB = listOf(51, 34, 0, 5, 19),
        )
        assertEquals(FairnessVerificationStatus.VERIFIED, verifyHandFairness(flopRit).status)

        // 3. Double-Board Bomb Pot (interleaved flop A [0..2], flop B [3..5], turns/rivers [6..9])
        val doubleBoard = makeReplay(
            runoutCards = runout,
            boardA = listOf(runout[0], runout[1], runout[2], runout[6], runout[8]),
            boardB = listOf(runout[3], runout[4], runout[5], runout[7], runout[9]),
        )
        assertEquals(FairnessVerificationStatus.VERIFIED, verifyHandFairness(doubleBoard).status)

        // 4. Tampered Board A card outside runout -> MISMATCH
        val tamperedBoard = standardWithRabbit.copy(boardA = listOf(51, 34, 0, 15))
        assertEquals(FairnessVerificationStatus.MISMATCH, verifyHandFairness(tamperedBoard).status)

        // 5. Tampered hash -> MISMATCH
        val tamperedHash = standardWithRabbit.copy(
            fairness = standardWithRabbit.fairness!!.copy(hash = "f".repeat(64)),
        )
        assertEquals(FairnessVerificationStatus.MISMATCH, verifyHandFairness(tamperedHash).status)

        // 6. Legacy hand with null fairness -> UNAVAILABLE
        val legacy = standardWithRabbit.copy(fairness = null)
        assertEquals(FairnessVerificationStatus.UNAVAILABLE, verifyHandFairness(legacy).status)
    }

    @Test
    fun seedCeremony_protoRoundTrip_responderCommitReveal_andLocalVerification() {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xFF) }

        // 1. SeedCeremonyEvent ServerEnvelope round-trip
        val serverCommit = ByteArray(32) { (it + 1).toByte() }
        val c0Hash = ByteArray(32) { 0x11.toByte() }
        val c1Hash = ByteArray(32) { 0x22.toByte() }
        val ev = SeedCeremonyEvent(
            handId = 77L,
            phase = SeedCeremonyPhase.SEED_CEREMONY_REVEAL,
            serverCommit = serverCommit,
            clientCommits = listOf(
                SeatSeedCommit(seat = 0, clientCommit = c0Hash),
                SeatSeedCommit(seat = 2, clientCommit = c1Hash),
            ),
        )
        val encodedEv = ProtoCodec.encodeServerEnvelopeForTest(
            ServerEnvelope(serverSeq = 99L, serverTimeMs = 1234L, payload = ServerPayload.SeedCeremony(ev)),
        )
        val decodedEv = ProtoCodec.decodeServerEnvelope(encodedEv)
        assertEquals(ev, (decodedEv.payload as ServerPayload.SeedCeremony).event)

        // 2. SeedCommitCmd & SeedRevealCmd ClientEnvelope round-trip
        val commitBytes = ProtoCodec.encodeSeedCommit(10L, 77L, c0Hash)
        val (commitMsgId, decodedCommit) = ProtoCodec.decodeSeedCommitEnvelope(commitBytes)
        assertEquals(10L, commitMsgId)
        assertEquals(SeedCommitCmd(handId = 77L, clientCommit = c0Hash), decodedCommit)

        val secretRaw = ByteArray(32) { 0x55.toByte() }
        val revealBytes = ProtoCodec.encodeSeedReveal(11L, 77L, secretRaw)
        val (revealMsgId, decodedReveal) = ProtoCodec.decodeSeedRevealEnvelope(revealBytes)
        assertEquals(11L, revealMsgId)
        assertEquals(SeedRevealCmd(handId = 77L, clientSecret = secretRaw), decodedReveal)

        // 3. SeedCeremonyResponder generates matching secret & commit per hand
        val responder = SeedCeremonyResponder()
        val commitResp = responder.onEvent(
            SeedCeremonyEvent(handId = 88L, phase = SeedCeremonyPhase.SEED_CEREMONY_COMMIT, serverCommit = serverCommit),
        ) as SeedCeremonyResponse.Commit
        val revealResp = responder.onEvent(
            SeedCeremonyEvent(handId = 88L, phase = SeedCeremonyPhase.SEED_CEREMONY_REVEAL, serverCommit = serverCommit),
        ) as SeedCeremonyResponse.Reveal
        assertTrue(md.digest(revealResp.clientSecret).contentEquals(commitResp.clientCommit))
        // Second reveal returns null after secret consumed
        assertEquals(
            null,
            responder.onEvent(SeedCeremonyEvent(handId = 88L, phase = SeedCeremonyPhase.SEED_CEREMONY_REVEAL)),
        )

        // 4. Local CP_SEED_V1 verification passes valid proof & rejects tampering
        val serverSeed = ByteArray(32) { 0x99.toByte() }
        val honestSecret = revealResp.clientSecret
        val preimage = "CP_SEED_V1".toByteArray(Charsets.US_ASCII) + serverSeed + honestSecret
        val finalSeed = md.digest(preimage)
        val replayWithSeed = HandReplayView(
            handId = 88L,
            tableId = 1L,
            variant = "Nlh",
            smallBlind = 10L,
            bigBlind = 20L,
            totalPot = 40L,
            boardA = emptyList(),
            boardB = null,
            rabbitHuntCards = emptyList(),
            participants = emptyList(),
            anonymized = false,
            textSummary = "",
            seedCeremony = SeedCeremonyProof(
                serverSeed = serverSeed.toHex(),
                serverCommit = md.digest(serverSeed).toHex(),
                finalSeed = finalSeed.toHex(),
                contributions = listOf(
                    SeedCeremonyContribution(
                        seat = 0,
                        playerId = 1L,
                        clientCommit = commitResp.clientCommit.toHex(),
                        clientSecret = honestSecret.toHex(),
                        verified = true,
                    ),
                    SeedCeremonyContribution(
                        seat = 1,
                        playerId = 2L,
                        clientCommit = "33".repeat(32),
                        clientSecret = null,
                        verified = false,
                    ),
                ),
                serverVerified = true,
            ),
        )
        val validRes = verifySeedCeremony(replayWithSeed)
        assertEquals(FairnessVerificationStatus.VERIFIED, validRes.status)
        assertTrue(validRes.serverCommitValid)
        assertTrue(validRes.finalSeedValid)
        assertEquals(1, validRes.verifiedContributors)
        assertEquals(2, validRes.totalContributors)

        val tamperedReplay = replayWithSeed.copy(
            seedCeremony = replayWithSeed.seedCeremony!!.copy(finalSeed = "00".repeat(32)),
        )
        assertEquals(FairnessVerificationStatus.MISMATCH, verifySeedCeremony(tamperedReplay).status)
    }

    @Test
    fun contextualChatPhrasesOrderByTableMoment() {
        val waiting = contextualChatPhrases(Street.WAITING, isAllInRunout = false, ritOffered = false, hasAwards = false)
        assertEquals("Hi all!", waiting.first())

        val inHand = contextualChatPhrases(Street.FLOP, isAllInRunout = false, ritOffered = false, hasAwards = false)
        assertEquals("Tough spot", inHand.first())

        val river = contextualChatPhrases(Street.RIVER, isAllInRunout = false, ritOffered = false, hasAwards = false)
        assertEquals("Good bet", river.first())
        assertTrue(river.take(5).contains("What a river!"))

        val allIn = contextualChatPhrases(Street.TURN, isAllInRunout = true, ritOffered = false, hasAwards = false)
        assertEquals("Run it twice?", allIn.first())

        val rit = contextualChatPhrases(Street.FLOP, isAllInRunout = false, ritOffered = true, hasAwards = false)
        assertEquals("Run it twice?", rit.first())

        val showdown = contextualChatPhrases(Street.SHOWDOWN, isAllInRunout = false, ritOffered = false, hasAwards = true)
        assertEquals("Nice hand!", showdown.first())
        assertEquals(showdown.toSet().size, showdown.size)
    }

    @Test
    fun decodeServerEnvelopeSkipsHugeUnknownLengthPrefixedFieldWithoutOverflow() {
        fun encodeVarint(value: Long): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            var v = value
            while (true) {
                if ((v and 0x7FL.inv()) == 0L) {
                    out.write(v.toInt())
                    break
                } else {
                    out.write(((v.toInt() and 0x7F) or 0x80))
                    v = v ushr 7
                }
            }
            return out.toByteArray()
        }

        // Field 1 = seq 42, followed by unknown field 15 (wire type 2 = WIRE_LEN) with huge length
        val hugeLengths = listOf(
            Int.MAX_VALUE.toLong(),
            0x1_0000_0001L, // would wrap .toInt() to 1 if truncated before range check
            -1L, // uint64::MAX
        )
        for (len in hugeLengths) {
            val out = java.io.ByteArrayOutputStream()
            out.write(0x08) // field 1, wire 0
            out.write(42)
            out.write((15 shl 3) or 2) // field 15, wire 2 (WIRE_LEN)
            out.write(encodeVarint(len))
            // Trailing bytes that must be skipped, not parsed as field 1
            out.write(0x08)
            out.write(99)

            val env = ProtoCodec.decodeServerEnvelope(out.toByteArray())
            assertEquals("Expected seq=42 without overflow for len=$len", 42L, env.serverSeq)
        }
    }

    @Test
    fun formatQueuedActionLabelAndQueueabilityCheckAllKinds() {
        val base = TableUiState(
            tableIdOrCode = "1",
            heroUserId = 1L,
            bigBlind = 20L,
            currentBet = 60L,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 1000L, streetBet = 20L, status = SeatStatus.ACTIVE),
            ),
        )
        assertEquals("Fold", formatQueuedActionLabel(ActionKind.FOLD, 0L, base))
        assertEquals("Check", formatQueuedActionLabel(ActionKind.CHECK, 0L, base))
        assertEquals("Call 40", formatQueuedActionLabel(ActionKind.CALL, 0L, base))
        assertEquals("Call", formatQueuedActionLabel(ActionKind.CALL, 0L, base.copy(currentBet = 20L)))
        assertEquals("Bet 100", formatQueuedActionLabel(ActionKind.BET, 100L, base))
        assertEquals("Raise to 180", formatQueuedActionLabel(ActionKind.RAISE_TO, 180L, base))
        assertEquals("All-In", formatQueuedActionLabel(ActionKind.ALL_IN, 0L, base))
        assertEquals("POST_STRADDLE", formatQueuedActionLabel(ActionKind.POST_STRADDLE, 40L, base))

        assertTrue(isQueueableTurnAction(ActionKind.FOLD))
        assertTrue(isQueueableTurnAction(ActionKind.CHECK))
        assertTrue(isQueueableTurnAction(ActionKind.CALL))
        assertTrue(isQueueableTurnAction(ActionKind.BET))
        assertTrue(isQueueableTurnAction(ActionKind.RAISE_TO))
        assertTrue(isQueueableTurnAction(ActionKind.ALL_IN))
        assertFalse(isQueueableTurnAction(ActionKind.POST_STRADDLE))
    }

    @Test
    fun evaluateQueuedOfflineActionValidatesAndDiscardsSafely() {
        fun makeState(
            currentBet: Long = 0L,
            streetBet: Long = 0L,
            stack: Long = 500L,
            bigBlind: Long = 20L,
            minRaiseTo: Long = 40L,
            handId: Long = 10L,
            turnToken: Long = 7L,
            actingSeat: Int? = 0,
            isPaused: Boolean = false,
            tableTerminated: Boolean = false,
        ) = TableUiState(
            tableIdOrCode = "1",
            heroUserId = 1L,
            handId = handId,
            turnToken = turnToken,
            actingSeat = actingSeat,
            street = Street.FLOP,
            bigBlind = bigBlind,
            currentBet = currentBet,
            minRaiseTo = minRaiseTo,
            isPaused = isPaused,
            tableTerminated = tableTerminated,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = stack, streetBet = streetBet, status = SeatStatus.ACTIVE),
                SeatView(seat = 1, userId = 2L, displayName = "Villain", stack = 500L, streetBet = currentBet, status = SeatStatus.ACTIVE),
            ),
        )

        fun queued(kind: ActionKind, amount: Long = 0L, label: String = kind.name) = QueuedOfflineAction(
            handId = 10L,
            turnToken = 7L,
            kind = kind,
            amount = amount,
            label = label,
        )

        // Valid Send cases
        assertEquals(QueuedActionResolution.Send, evaluateQueuedOfflineAction(queued(ActionKind.FOLD, label = "Fold"), makeState()))
        assertEquals(QueuedActionResolution.Send, evaluateQueuedOfflineAction(queued(ActionKind.ALL_IN, label = "All-In"), makeState()))
        assertEquals(QueuedActionResolution.Send, evaluateQueuedOfflineAction(queued(ActionKind.CHECK, label = "Check"), makeState(currentBet = 0L)))
        assertEquals(QueuedActionResolution.Send, evaluateQueuedOfflineAction(queued(ActionKind.CALL, label = "Call 40"), makeState(currentBet = 60L, streetBet = 20L)))
        assertEquals(QueuedActionResolution.Send, evaluateQueuedOfflineAction(queued(ActionKind.BET, amount = 40L, label = "Bet 40"), makeState(currentBet = 0L, bigBlind = 20L)))
        assertEquals(QueuedActionResolution.Send, evaluateQueuedOfflineAction(queued(ActionKind.BET, amount = 15L, label = "Bet 15"), makeState(currentBet = 0L, stack = 15L, bigBlind = 20L)))
        assertEquals(QueuedActionResolution.Send, evaluateQueuedOfflineAction(queued(ActionKind.RAISE_TO, amount = 120L, label = "Raise to 120"), makeState(currentBet = 60L, minRaiseTo = 100L)))
        assertEquals(QueuedActionResolution.Send, evaluateQueuedOfflineAction(queued(ActionKind.RAISE_TO, amount = 80L, label = "Raise to 80"), makeState(currentBet = 60L, stack = 80L, streetBet = 0L, minRaiseTo = 100L)))

        // Discard: terminal / state transitions
        assertEquals(
            QueuedActionResolution.Discard("Table ended — queued Fold discarded"),
            evaluateQueuedOfflineAction(queued(ActionKind.FOLD, label = "Fold"), makeState(tableTerminated = true)),
        )
        assertEquals(
            QueuedActionResolution.Discard("Table paused — queued Fold discarded"),
            evaluateQueuedOfflineAction(queued(ActionKind.FOLD, label = "Fold"), makeState(isPaused = true)),
        )
        assertEquals(
            QueuedActionResolution.Discard("Hand moved on — queued Check discarded"),
            evaluateQueuedOfflineAction(queued(ActionKind.CHECK, label = "Check"), makeState(handId = 11L)),
        )
        assertEquals(
            QueuedActionResolution.Discard("Turn expired — queued Check discarded"),
            evaluateQueuedOfflineAction(queued(ActionKind.CHECK, label = "Check"), makeState(turnToken = 8L)),
        )
        assertEquals(
            QueuedActionResolution.Discard("Turn expired — queued Check discarded"),
            evaluateQueuedOfflineAction(queued(ActionKind.CHECK, label = "Check"), makeState(actingSeat = 1)),
        )

        // Discard: illegal actions & invalid sizings
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.CHECK, label = "Check"), makeState(currentBet = 40L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.CALL, label = "Call"), makeState(currentBet = 0L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.BET, amount = 10L, label = "Bet 10"), makeState(currentBet = 0L, stack = 500L, bigBlind = 20L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.BET, amount = 600L, label = "Bet 600"), makeState(currentBet = 0L, stack = 500L, bigBlind = 20L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.BET, amount = 40L, label = "Bet 40"), makeState(currentBet = 20L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.RAISE_TO, amount = 80L, label = "Raise to 80"), makeState(currentBet = 60L, stack = 500L, minRaiseTo = 100L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.RAISE_TO, amount = 60L, label = "Raise to 60"), makeState(currentBet = 60L, stack = 500L, minRaiseTo = 100L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.RAISE_TO, amount = 600L, label = "Raise to 600"), makeState(currentBet = 60L, stack = 500L, minRaiseTo = 100L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.RAISE_TO, amount = 100L, label = "Raise to 100"), makeState(currentBet = 0L)) is QueuedActionResolution.Discard)
        assertTrue(evaluateQueuedOfflineAction(queued(ActionKind.POST_STRADDLE, amount = 40L), makeState()) is QueuedActionResolution.Discard)
    }

    @Test
    fun reducerPreservesQueuedOfflineActionAcrossSnapshotAndDelta() {
        val queued = QueuedOfflineAction(
            handId = 10L,
            turnToken = 7L,
            kind = ActionKind.CALL,
            amount = 0L,
            label = "Call 40",
        )
        val initial = TableUiState(
            tableIdOrCode = "1",
            heroUserId = 1L,
            handId = 10L,
            turnToken = 7L,
            queuedOfflineAction = queued,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Hero", stack = 1000L, status = SeatStatus.ACTIVE),
                SeatView(seat = 1, userId = 2L, displayName = "Villain", stack = 1000L, status = SeatStatus.ACTIVE),
            ),
        )
        val afterSnap = TableStateReducer.reduce(
            initial,
            ServerEnvelope(
                serverSeq = 2L,
                payload = ServerPayload.Snapshot(
                    TableSnapshot(tableId = "1", handId = 11L, street = Street.PREFLOP, turnToken = 8L, seats = initial.seats),
                ),
            ),
        )
        assertEquals(queued, afterSnap.queuedOfflineAction)

        val afterDelta = TableStateReducer.reduce(
            afterSnap,
            ServerEnvelope(
                serverSeq = 3L,
                payload = ServerPayload.Delta(
                    TableDelta(
                        handId = 11L,
                        kind = TableDeltaKind.Action(
                            ActionApplied(seat = 1, actionKind = ActionKind.FOLD, amount = 0L, newStack = 1000L, potTotal = 30L),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(queued, afterDelta.queuedOfflineAction)
    }

    @Test
    fun networkQualityTrackerIgnoresSingleIsolatedRttSpike() {
        val tracker = NetworkQualityTracker()
        var t = 10_000L

        tracker.onPingSent(t)
        assertEquals(SignalQuality.GOOD, tracker.onPongReceived(t, t + 50L).quality)

        // Single isolated spike (50ms -> 260ms -> 50ms) stays GOOD
        t += 5_000L
        tracker.onPingSent(t)
        assertEquals(SignalQuality.GOOD, tracker.onPongReceived(t, t + 260L).quality)

        t += 5_000L
        tracker.onPingSent(t)
        assertEquals(SignalQuality.GOOD, tracker.onPongReceived(t, t + 50L).quality)
    }

    @Test
    fun networkQualityTrackerDegradesOnSustainedHighRtt() {
        val tracker = NetworkQualityTracker()
        var t = 10_000L

        // 2 consecutive FAIR-range pongs degrade GOOD -> FAIR
        tracker.onPingSent(t)
        assertEquals(SignalQuality.GOOD, tracker.onPongReceived(t, t + 180L).quality)
        t += 5_000L
        tracker.onPingSent(t)
        assertEquals(SignalQuality.FAIR, tracker.onPongReceived(t, t + 180L).quality)

        // Sustained POOR-range pongs degrade FAIR -> POOR after 2 consecutive degraded samples
        val poorTracker = NetworkQualityTracker()
        var pt = 10_000L
        poorTracker.onPingSent(pt)
        assertEquals(SignalQuality.GOOD, poorTracker.onPongReceived(pt, pt + 400L).quality)
        pt += 5_000L
        poorTracker.onPingSent(pt)
        assertEquals(SignalQuality.POOR, poorTracker.onPongReceived(pt, pt + 400L).quality)
    }

    @Test
    fun networkQualityTrackerDegradesOnStalledInFlightPingViaTick() {
        val tracker = NetworkQualityTracker()
        val t0 = 20_000L

        tracker.onPingSent(t0)
        assertEquals(SignalQuality.GOOD, tracker.onTick(t0 + 1_499L).quality)
        assertEquals(SignalQuality.FAIR, tracker.onTick(t0 + 1_500L).quality)
        assertEquals(SignalQuality.FAIR, tracker.onTick(t0 + 2_499L).quality)
        assertEquals(SignalQuality.POOR, tracker.onTick(t0 + 2_500L).quality)
    }

    @Test
    fun networkQualityTrackerDegradesOnMissedPingsEvenWithFastPong() {
        val tracker = NetworkQualityTracker()
        var t = 30_000L

        // First ping sent and never ponged -> second ping records 1st miss -> FAIR
        tracker.onPingSent(t)
        t += 5_000L
        val afterOneMiss = tracker.onPingSent(t)
        assertEquals(1, afterOneMiss.missedPings)
        assertEquals(SignalQuality.FAIR, afterOneMiss.quality)

        // Fast pong does not immediately erase the miss
        val afterFastPong1 = tracker.onPongReceived(t, t + 30L)
        assertEquals(1, afterFastPong1.missedPings)
        assertEquals(SignalQuality.FAIR, afterFastPong1.quality)

        // Another missed ping -> 2 misses -> POOR even after a fast pong
        t += 5_000L
        tracker.onPingSent(t)
        t += 5_000L
        val afterTwoMisses = tracker.onPingSent(t)
        assertEquals(2, afterTwoMisses.missedPings)
        assertEquals(SignalQuality.POOR, afterTwoMisses.quality)

        val afterFastPong2 = tracker.onPongReceived(t, t + 30L)
        assertEquals(2, afterFastPong2.missedPings)
        assertEquals(SignalQuality.POOR, afterFastPong2.quality)
    }

    @Test
    fun networkQualityTrackerRecoversStepWiseWithTwoCleanPongsPerTier() {
        val tracker = NetworkQualityTracker()
        var t = 40_000L

        // Drive to POOR via sustained high RTT
        tracker.onPingSent(t)
        tracker.onPongReceived(t, t + 400L)
        t += 5_000L
        tracker.onPingSent(t)
        assertEquals(SignalQuality.POOR, tracker.onPongReceived(t, t + 400L).quality)

        // Push smoothed RTT well below 115ms and let jitter settle; verify never snaps POOR -> GOOD on 1 pong
        // First fast pong (smoothed ~268ms >= 260) stays POOR
        t += 5_000L
        tracker.onPingSent(t)
        assertEquals(SignalQuality.POOR, tracker.onPongReceived(t, t + 20L).quality)

        // Feed fast pongs and record exact sequence of transitions
        val transitions = mutableListOf<SignalQuality>()
        repeat(15) {
            t += 5_000L
            tracker.onPingSent(t)
            transitions += tracker.onPongReceived(t, t + 20L).quality
        }
        val firstFairIdx = transitions.indexOfFirst { it == SignalQuality.FAIR }
        val firstGoodIdx = transitions.indexOfFirst { it == SignalQuality.GOOD }
        assertTrue("Expected step through FAIR before GOOD, got $transitions", firstFairIdx >= 0)
        assertTrue("Expected eventual recovery to GOOD, got $transitions", firstGoodIdx > firstFairIdx + 1)
        assertEquals(SignalQuality.FAIR, transitions[firstFairIdx + 1])

        // Clean check: direct reset+POOR via stalled ping with low RTT verifies exact 2-pong counts
        val clean = NetworkQualityTracker()
        var ct = 50_000L
        clean.onPingSent(ct)
        assertEquals(SignalQuality.POOR, clean.onTick(ct + 2_600L).quality)
        // 1st clean pong stays POOR
        assertEquals(SignalQuality.POOR, clean.onPongReceived(ct + 2_580L, ct + 2_600L).quality)
        // 2nd clean pong steps POOR -> FAIR (never GOOD)
        assertEquals(SignalQuality.FAIR, clean.onPongReceived(ct + 5_000L, ct + 5_020L).quality)
        // 3rd clean pong stays FAIR
        assertEquals(SignalQuality.FAIR, clean.onPongReceived(ct + 10_000L, ct + 10_020L).quality)
        // 4th clean pong steps FAIR -> GOOD
        assertEquals(SignalQuality.GOOD, clean.onPongReceived(ct + 15_000L, ct + 15_020L).quality)
    }

    @Test
    fun networkQualityTrackerDegradesOnDropsAndDecaysAfter60s() {
        val tracker = NetworkQualityTracker()
        val t0 = 100_000L

        val afterDrop = tracker.onUnexpectedDrop(t0)
        assertEquals(1, afterDrop.recentDrops)
        assertEquals(SignalQuality.POOR, afterDrop.quality)

        // Reset preserving drops keeps recentDrops=1 and starts at FAIR
        val afterReconnect = tracker.reset(preserveDrops = true, nowMs = t0 + 1_000L)
        assertEquals(1, afterReconnect.recentDrops)
        assertEquals(SignalQuality.FAIR, afterReconnect.quality)

        // Clean pongs within 60s window cannot promote FAIR -> GOOD while drop is still active
        assertEquals(SignalQuality.FAIR, tracker.onPongReceived(t0 + 2_000L, t0 + 2_030L).quality)
        assertEquals(SignalQuality.FAIR, tracker.onPongReceived(t0 + 7_000L, t0 + 7_030L).quality)

        // After 60_000ms the drop decays and 2 clean pongs promote FAIR -> GOOD
        val afterDecay1 = tracker.onPongReceived(t0 + 60_001L, t0 + 60_031L)
        assertEquals(0, afterDecay1.recentDrops)
        assertEquals(SignalQuality.FAIR, afterDecay1.quality)

        val afterDecay2 = tracker.onPongReceived(t0 + 65_001L, t0 + 65_031L)
        assertEquals(0, afterDecay2.recentDrops)
        assertEquals(SignalQuality.GOOD, afterDecay2.quality)

        // reset(preserveDrops = false) clears drops immediately
        tracker.onUnexpectedDrop(t0 + 70_000L)
        val fullReset = tracker.reset(preserveDrops = false, nowMs = t0 + 70_100L)
        assertEquals(0, fullReset.recentDrops)
        assertEquals(SignalQuality.GOOD, fullReset.quality)
    }

    @Test
    fun tableUiStateSignalQualityHonorsOverrideWhenConnectedAndFallsBackToRtt() {
        // Connected with override uses override regardless of rttMs
        val overrideFair = TableUiState(
            connectionState = WsConnectionState.CONNECTED,
            rttMs = 30,
            networkQualityOverride = SignalQuality.FAIR,
        )
        assertEquals(SignalQuality.FAIR, overrideFair.signalQuality)

        val overrideGood = TableUiState(
            connectionState = WsConnectionState.CONNECTED,
            rttMs = 450,
            networkQualityOverride = SignalQuality.GOOD,
        )
        assertEquals(SignalQuality.GOOD, overrideGood.signalQuality)

        // Disconnected always reports POOR even if override is GOOD
        val disconnected = TableUiState(
            connectionState = WsConnectionState.RECONNECTING,
            rttMs = 20,
            networkQualityOverride = SignalQuality.GOOD,
        )
        assertEquals(SignalQuality.POOR, disconnected.signalQuality)

        // Connected with null override falls back to rttMs thresholds
        assertEquals(
            SignalQuality.GOOD,
            TableUiState(connectionState = WsConnectionState.CONNECTED, rttMs = 80, networkQualityOverride = null).signalQuality,
        )
        assertEquals(
            SignalQuality.FAIR,
            TableUiState(connectionState = WsConnectionState.CONNECTED, rttMs = 150, networkQualityOverride = null).signalQuality,
        )
        assertEquals(
            SignalQuality.POOR,
            TableUiState(connectionState = WsConnectionState.CONNECTED, rttMs = 350, networkQualityOverride = null).signalQuality,
        )
    }

    @Test
    fun plo5VariantWireMappingDealFiveCardsBombPotFourCardsAndShowdownExplainer() {
        assertEquals(2, GameVariant.PLO5.wire)
        assertEquals("PLO5", GameVariant.PLO5.label)
        assertTrue(GameVariant.PLO5.isOmaha)
        assertTrue(GameVariant.PLO4.isOmaha)
        assertFalse(GameVariant.NLH.isOmaha)
        assertEquals(GameVariant.PLO5, GameVariant.fromWire(2))
        assertEquals(GameVariant.NLH, GameVariant.fromWire(99))
        assertEquals(TableVariantOption.PLO5, TableVariantOption.fromWire("plo5"))

        val base = TableUiState(
            tableIdOrCode = "PLO501",
            heroUserId = 1L,
            variant = GameVariant.PLO5,
            bigBlind = 20L,
            seats = listOf(
                SeatView(seat = 0, userId = 1L, displayName = "Alice", stack = 2000L, status = SeatStatus.ACTIVE),
                SeatView(seat = 1, userId = 2L, displayName = "Bob", stack = 2000L, status = SeatStatus.ACTIVE),
            ),
        )
        val plo5Deal = DealEvent(
            street = Street.PREFLOP,
            viewerHoleCards = listOf(PokerCard(51), PokerCard(50), PokerCard(49), PokerCard(48), PokerCard(47)),
            dealerSeat = 0,
            nextActorSeat = 1,
            turnRemainingMs = 20_000,
            turnToken = 1L,
            isBombPot = false,
            potTotal = 30L,
        )
        val afterPlo5Deal = TableStateReducer.reduce(
            base,
            ServerEnvelope(serverSeq = 1L, payload = ServerPayload.Delta(TableDelta(handId = 100L, kind = TableDeltaKind.Deal(plo5Deal)))),
        )
        assertFalse(afterPlo5Deal.isBombPot)
        assertEquals(5, afterPlo5Deal.seats[0].holeCards.size)
        assertEquals(5, afterPlo5Deal.seats[0].holeCardCount)
        assertTrue(afterPlo5Deal.seats[1].holeCards.isEmpty())
        assertEquals(5, afterPlo5Deal.seats[1].holeCardCount)

        // Bomb pot on a PLO5 table still deals Double-Board PLO4 (4 cards) so 9-max never exhausts deck
        val bombDeal = DealEvent(
            street = Street.FLOP,
            viewerHoleCards = listOf(PokerCard(51), PokerCard(50), PokerCard(49), PokerCard(48)),
            boardACards = listOf(PokerCard(0), PokerCard(1), PokerCard(2)),
            boardBCards = listOf(PokerCard(13), PokerCard(14), PokerCard(15)),
            dealerSeat = 0,
            nextActorSeat = 1,
            isBombPot = true,
            isDoubleBoard = true,
            potTotal = 80L,
        )
        val afterBombDeal = TableStateReducer.reduce(
            base,
            ServerEnvelope(serverSeq = 2L, payload = ServerPayload.Delta(TableDelta(handId = 101L, kind = TableDeltaKind.Deal(bombDeal)))),
        )
        assertTrue(afterBombDeal.isBombPot)
        assertEquals(4, afterBombDeal.seats[0].holeCards.size)
        assertEquals(4, afterBombDeal.seats[0].holeCardCount)
        assertEquals(4, afterBombDeal.seats[1].holeCardCount)

        // Show/Muck pending handles 5-card mask (0b11111 = 31)
        val showdownState = afterPlo5Deal.copy(
            street = Street.SHOWDOWN,
            showMuckDecidedHandId = 100L,
            showMuckChoice = ShowMask.CUSTOM,
            showMuckCustomMask = 0b01111,
        )
        assertTrue(com.example.clubpoker.ui.table.computeShowMuckPending(showdownState, showdownState.heroSeat))
        assertFalse(
            com.example.clubpoker.ui.table.computeShowMuckPending(
                showdownState.copy(showMuckCustomMask = 0b11111),
                showdownState.heroSeat,
            ),
        )

        val singleExplainer = com.example.clubpoker.ui.table.explainShowdownWin(
            awards = listOf(BoardPotAward(boardIndex = 0, potIndex = 0, winnerSeats = listOf(0), amountEach = 400L)),
            variant = GameVariant.PLO5,
            isDoubleBoard = false,
        )
        assertEquals(
            "PLO5 rule: every player must use exactly 2 hole cards + 3 board cards (highlighted in gold).",
            singleExplainer,
        )
        val dualExplainer = com.example.clubpoker.ui.table.explainShowdownWin(
            awards = listOf(
                BoardPotAward(boardIndex = 0, potIndex = 0, winnerSeats = listOf(0), amountEach = 200L),
                BoardPotAward(boardIndex = 1, potIndex = 0, winnerSeats = listOf(1), amountEach = 200L),
            ),
            variant = GameVariant.PLO5,
            isDoubleBoard = true,
        )
        assertEquals(
            "Double-board PLO5: each board awards half the pot using exactly 2 hole + 3 board cards.",
            dualExplainer,
        )
        val bombExplainer = com.example.clubpoker.ui.table.explainShowdownWin(
            awards = listOf(
                BoardPotAward(boardIndex = 0, potIndex = 0, winnerSeats = listOf(0), amountEach = 200L),
                BoardPotAward(boardIndex = 1, potIndex = 0, winnerSeats = listOf(1), amountEach = 200L),
            ),
            variant = GameVariant.PLO5,
            isDoubleBoard = true,
            isBombPot = true,
        )
        assertEquals(
            "Double-board PLO4: each board awards half the pot using exactly 2 hole + 3 board cards.",
            bombExplainer,
        )
    }
}
