package com.example.clubpoker.ui.history

import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.data.ReplayParticipant
import com.example.clubpoker.data.ReplayTimelineEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandHistoryActionStripTest {

    private fun sampleReplay(events: List<ReplayTimelineEvent>): HandReplayView = HandReplayView(
        handId = 10L,
        tableId = 1L,
        variant = "NLH",
        smallBlind = 10L,
        bigBlind = 20L,
        dealerSeat = 0,
        totalPot = 1000L,
        boardA = emptyList(),
        boardB = null,
        rabbitHuntCards = emptyList(),
        participants = listOf(
            ReplayParticipant(seat = 0, userId = 1L, displayName = "Shekhar Dokania", startingStack = 2000L, endingStack = 2600L, netDelta = 600L, holeCards = emptyList(), revealedMask = 0),
            ReplayParticipant(seat = 1, userId = 2L, displayName = "Rishav", startingStack = 2000L, endingStack = 1400L, netDelta = -600L, holeCards = emptyList(), revealedMask = 0),
            ReplayParticipant(seat = 2, userId = 3L, displayName = "Gaurav", startingStack = 2000L, endingStack = 2000L, netDelta = 0L, holeCards = emptyList(), revealedMask = 0),
        ),
        timeline = events,
        anonymized = false,
        textSummary = "",
    )

    @Test
    fun postflopBetRaiseThreeBetFoldAndCallAreCapturedInOrder() {
        val replay = sampleReplay(
            listOf(
                ReplayTimelineEvent(street = "Preflop", kind = "post_sb", seat = 0, amount = 10L, label = "SB 10"),
                ReplayTimelineEvent(street = "Preflop", kind = "post_bb", seat = 1, amount = 20L, label = "BB 20"),
                ReplayTimelineEvent(street = "Flop", kind = "bet", seat = 0, amount = 100L, label = "BET 100"),
                ReplayTimelineEvent(street = "Flop", kind = "raise_to", seat = 1, amount = 300L, label = "RAISE 300"),
                ReplayTimelineEvent(street = "Flop", kind = "raise_to", seat = 2, amount = 900L, label = "RAISE 900"),
                ReplayTimelineEvent(street = "Flop", kind = "fold", seat = 0, amount = 0L, label = "FOLD"),
                ReplayTimelineEvent(street = "Flop", kind = "call", seat = 1, amount = 900L, label = "CALL 900"),
            ),
        )

        val flop = computeStreetActions(replay, ReplayPreviewStreet.FLOP)
        assertEquals(5, flop.size)
        assertEquals(listOf("B 100", "R 300", "3B 900", "F", "C 900"), flop.map { it.label })
        assertEquals(listOf("Shekhar", "Rishav", "Gaurav", "Shekhar", "Rishav"), flop.map { it.playerName })
        assertEquals(listOf(3, 4, 5, 6, 7), flop.map { it.stepIndex })
    }

    @Test
    fun preflopCountsBigBlindSoRaisesLabelAsOpenThreeBetFourBet() {
        val replay = sampleReplay(
            listOf(
                ReplayTimelineEvent(street = "Preflop", kind = "post_sb", seat = 0, amount = 10L, label = "SB 10"),
                ReplayTimelineEvent(street = "Preflop", kind = "post_bb", seat = 1, amount = 20L, label = "BB 20"),
                ReplayTimelineEvent(street = "Preflop", kind = "raise_to", seat = 2, amount = 60L, label = "RAISE 60"),
                ReplayTimelineEvent(street = "Preflop", kind = "raise_to", seat = 0, amount = 200L, label = "RAISE 200"),
                ReplayTimelineEvent(street = "Preflop", kind = "raise_to", seat = 1, amount = 600L, label = "RAISE 600"),
                ReplayTimelineEvent(street = "Preflop", kind = "fold", seat = 2, amount = 0L, label = "FOLD"),
            ),
        )

        val pre = computeStreetActions(replay, ReplayPreviewStreet.PRE)
        assertEquals(listOf("R 60", "3B 200", "4B 600", "F"), pre.map { it.label })
        assertTrue(computeStreetActions(replay, ReplayPreviewStreet.SHOWDOWN).isEmpty())
        assertTrue(computeStreetActions(replay, ReplayPreviewStreet.RIVER).isEmpty())
    }
}
