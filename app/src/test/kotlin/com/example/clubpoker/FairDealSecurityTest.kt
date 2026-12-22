package com.example.clubpoker

import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.SeatSeedCommit
import com.example.clubpoker.proto.SeedCeremonyEvent
import com.example.clubpoker.proto.SeedCeremonyPhase
import com.example.clubpoker.proto.SeedCeremonyResponse
import com.example.clubpoker.proto.ServerEnvelope
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.Street
import com.example.clubpoker.proto.TableSnapshot
import com.example.clubpoker.ui.components.FairDealCopy
import com.example.clubpoker.ui.components.FairDealLiveHandContext
import com.example.clubpoker.ui.table.TableStateReducer
import com.example.clubpoker.ui.table.TableUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FairDealSecurityTest {
    @Test
    fun recordSeedCeremonyTracksCommitRevealAndResetsOnNewHand() {
        val base = TableUiState(handId = 0L)
        val serverCommit = byteArrayOf(0x01, 0x0a, 0xff.toByte())
        val clientCommit = byteArrayOf(0xde.toByte(), 0xad.toByte(), 0xbe.toByte(), 0xef.toByte())
        val clientSecret = byteArrayOf(0x11, 0x22, 0x33)

        val commitEvent = SeedCeremonyEvent(
            handId = 42L,
            phase = SeedCeremonyPhase.SEED_CEREMONY_COMMIT,
            serverCommit = serverCommit,
            clientCommits = emptyList(),
        )
        val afterCommit = TableStateReducer.recordSeedCeremony(
            state = base,
            event = commitEvent,
            response = SeedCeremonyResponse.Commit(handId = 42L, clientCommit = clientCommit),
        )
        assertEquals(42L, afterCommit.seedCeremonyHandId)
        assertTrue(afterCommit.heroParticipatedInShuffle)
        assertEquals(1, afterCommit.seedCeremonyContributorCount)
        assertEquals("010aff", afterCommit.serverSeedCommitHex)
        assertEquals("deadbeef", afterCommit.heroClientCommitHex)

        val revealEvent = SeedCeremonyEvent(
            handId = 42L,
            phase = SeedCeremonyPhase.SEED_CEREMONY_REVEAL,
            serverCommit = serverCommit,
            clientCommits = listOf(
                SeatSeedCommit(seat = 0, clientCommit = clientCommit),
                SeatSeedCommit(seat = 1, clientCommit = byteArrayOf(0x02)),
                SeatSeedCommit(seat = 2, clientCommit = byteArrayOf(0x03)),
            ),
        )
        val afterReveal = TableStateReducer.recordSeedCeremony(
            state = afterCommit,
            event = revealEvent,
            response = SeedCeremonyResponse.Reveal(handId = 42L, clientSecret = clientSecret),
        )
        assertEquals(42L, afterReveal.seedCeremonyHandId)
        assertTrue(afterReveal.heroParticipatedInShuffle)
        assertEquals(3, afterReveal.seedCeremonyContributorCount)
        assertEquals("deadbeef", afterReveal.heroClientCommitHex)

        // Transitioning to hand 43 resets stale ceremony metadata
        val snap43 = ServerEnvelope(
            serverSeq = 10L,
            serverTimeMs = 1000L,
            payload = ServerPayload.Snapshot(
                TableSnapshot(
                    tableId = "1",
                    variant = GameVariant.NLH,
                    maxSeats = 6,
                    smallBlind = 10L,
                    bigBlind = 20L,
                    handId = 43L,
                    street = Street.PREFLOP,
                ),
            ),
        )
        val afterNextHand = TableStateReducer.reduce(afterReveal, snap43)
        assertEquals(0L, afterNextHand.seedCeremonyHandId)
        assertFalse(afterNextHand.heroParticipatedInShuffle)
        assertEquals(0, afterNextHand.seedCeremonyContributorCount)
        assertEquals("", afterNextHand.serverSeedCommitHex)
        assertEquals("", afterNextHand.heroClientCommitHex)

        // Transitioning back to waiting (handId = 0) also resets ceremony metadata
        val snapWaiting = snap43.copy(
            serverSeq = 11L,
            payload = ServerPayload.Snapshot(
                TableSnapshot(
                    tableId = "1",
                    variant = GameVariant.NLH,
                    maxSeats = 6,
                    smallBlind = 10L,
                    bigBlind = 20L,
                    handId = 0L,
                    street = Street.WAITING,
                ),
            ),
        )
        val afterWaiting = TableStateReducer.reduce(afterReveal, snapWaiting)
        assertEquals(0L, afterWaiting.seedCeremonyHandId)
    }

    @Test
    fun fairDealCopyProducesLaymanFriendlyCopyAndProtectsQuickSeat() {
        // General guide mode
        assertEquals("Fair Deal Protection", FairDealCopy.liveHeaderTitle(null))
        assertEquals(
            listOf("Multi-Player Shuffle", "Board Sealed Pre-Flop", "Mucked Cards Private"),
            FairDealCopy.liveStatusPills(null),
        )

        // Between hands (empty hash)
        val betweenHands = FairDealLiveHandContext(
            handId = 0L,
            fairnessHash = "",
            isQuickSeat = false,
            heroParticipatedInShuffle = false,
            contributorCount = 0,
            serverSeedCommitHex = "",
            heroClientCommitHex = "",
        )
        assertEquals("Fair Deal Protection", FairDealCopy.liveHeaderTitle(betweenHands))
        assertEquals(3, FairDealCopy.liveStatusPills(betweenHands).size)

        // Private multi-player sealed hand
        val privateCtx = FairDealLiveHandContext(
            handId = 42L,
            fairnessHash = "abc123",
            isQuickSeat = false,
            heroParticipatedInShuffle = true,
            contributorCount = 3,
            serverSeedCommitHex = "srv",
            heroClientCommitHex = "cli",
        )
        assertEquals("Hand #42 is Sealed", FairDealCopy.liveHeaderTitle(privateCtx))
        assertEquals(
            listOf("Board Locked Pre-Flop", "Your Device + 2 Players Cut the Deck"),
            FairDealCopy.liveStatusPills(privateCtx),
        )

        // Quick Seat hides raw seat count ratio
        val quickCtx = privateCtx.copy(isQuickSeat = true, contributorCount = 1)
        assertEquals(
            listOf("Board Locked Pre-Flop", "Your Device Cut the Deck"),
            FairDealCopy.liveStatusPills(quickCtx),
        )

        // Replay copy
        assertEquals("Fair Deal Verified ✓", FairDealCopy.replayHeadline(true))
        assertEquals("Verification Failed", FairDealCopy.replayHeadline(false))
        assertEquals(
            "Community cards matched pre-flop seal • 3 players helped cut the deck",
            FairDealCopy.replaySubtitle(true, true, true, 3, null),
        )
        assertEquals(
            "Community cards matched pre-flop seal • Deck shuffle verified",
            FairDealCopy.replaySubtitle(true, true, true, 1, null),
        )
        assertEquals(
            "Hash mismatch",
            FairDealCopy.replaySubtitle(false, true, true, 2, "Hash mismatch"),
        )
        val checklist = FairDealCopy.replayChecklist(true, true, true, true, 3)
        assertEquals(3, checklist.size)
        assertEquals("Deck cut by 3 players & dealer" to true, checklist[0])
        assertEquals("Flop, Turn & River matched the pre-flop seal" to true, checklist[1])
        assertEquals("Folded & mucked cards stayed private" to true, checklist[2])
    }

    @Test
    fun formatUserFriendlyErrorHandlesInsufficientCreditsAndBillingError() {
        val friendly = "You don't have enough hosting credits. Top up your wallet to join or launch a table."
        assertEquals(
            friendly,
            com.example.clubpoker.data.formatUserFriendlyError(
                raw = "InsufficientCredits { required: 100, available: 0 }",
                errorCode = "billing_error",
                statusCode = 402,
            ),
        )
        assertEquals(
            friendly,
            com.example.clubpoker.data.formatUserFriendlyError(
                raw = "not enough",
                errorCode = "insufficient_credits",
                statusCode = 402,
            ),
        )
        assertEquals(
            friendly,
            com.example.clubpoker.data.formatUserFriendlyError(
                raw = "InsufficientCredits { required: 100, available: 0 }",
                statusCode = 402,
            ),
        )
        assertEquals(
            "Quick Seat tables are temporarily full. Please try again shortly.",
            com.example.clubpoker.data.formatUserFriendlyError(
                raw = "Quick Seat tables are temporarily full. Please try again shortly.",
                errorCode = "billing_error",
                statusCode = 402,
            ),
        )
    }
}
