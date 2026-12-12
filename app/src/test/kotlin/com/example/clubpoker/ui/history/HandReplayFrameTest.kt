package com.example.clubpoker.ui.history

import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.data.ReplayParticipant
import com.example.clubpoker.data.ReplayTimelineEvent
import com.example.clubpoker.proto.PokerCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandReplayFrameTest {

    private fun sampleReplay(events: List<ReplayTimelineEvent>, boardB: List<Int>?): HandReplayView =
        HandReplayView(
            handId = 1L,
            tableId = 1L,
            variant = "Nlh",
            smallBlind = 10L,
            bigBlind = 20L,
            dealerSeat = 0,
            totalPot = 2000L,
            boardA = listOf(0, 1, 2, 3, 4),
            boardB = boardB,
            rabbitHuntCards = emptyList(),
            participants = listOf(
                ReplayParticipant(0, 1L, "Alice", null, 1000L, 1000L, 0L, listOf(10, 11), 3),
                ReplayParticipant(1, 2L, "Bob", null, 1000L, 1000L, 0L, listOf(20, 21), 3),
            ),
            timeline = events,
            anonymized = false,
            textSummary = "",
        )

    @Test
    fun runItTwiceFromTurnAlignsBoardBTurnAndRiverUnderBoardA() {
        val events = listOf(
            ReplayTimelineEvent(street = "Flop", kind = "board_dealt", boardIndex = 0, cards = listOf(0, 1, 2)),
            ReplayTimelineEvent(street = "Turn", kind = "board_dealt", boardIndex = 0, cards = listOf(3)),
            ReplayTimelineEvent(street = "River", kind = "board_dealt", boardIndex = 0, cards = listOf(4)),
            ReplayTimelineEvent(street = "Turn", kind = "board_dealt", boardIndex = 1, cards = listOf(15)),
            ReplayTimelineEvent(street = "River", kind = "board_dealt", boardIndex = 1, cards = listOf(16)),
        )
        val replay = sampleReplay(events, boardB = listOf(0, 1, 2, 15, 16))

        val frameBeforeRun2 = computeReplayFrame(replay, stepCount = 3)
        assertFalse(frameBeforeRun2.hasBoardB)
        assertEquals(listOf(0, 1, 2, 3, 4).map { PokerCard(it) }, frameBeforeRun2.boardA)

        val frameFinal = computeReplayFrame(replay, stepCount = 5)
        assertTrue(frameFinal.hasBoardB)
        assertNull(frameFinal.boardB[0])
        assertNull(frameFinal.boardB[1])
        assertNull(frameFinal.boardB[2])
        assertEquals(PokerCard(15), frameFinal.boardB[3])
        assertEquals(PokerCard(16), frameFinal.boardB[4])
    }

    @Test
    fun runItTwiceFromRiverAlignsBoardBRiverAtSlot4() {
        val events = listOf(
            ReplayTimelineEvent(street = "Flop", kind = "board_dealt", boardIndex = 0, cards = listOf(0, 1, 2)),
            ReplayTimelineEvent(street = "Turn", kind = "board_dealt", boardIndex = 0, cards = listOf(3)),
            ReplayTimelineEvent(street = "River", kind = "board_dealt", boardIndex = 0, cards = listOf(4)),
            ReplayTimelineEvent(street = "River", kind = "board_dealt", boardIndex = 1, cards = listOf(29)),
        )
        val replay = sampleReplay(events, boardB = listOf(0, 1, 2, 3, 29))

        val frame = computeReplayFrame(replay, stepCount = 4)
        assertTrue(frame.hasBoardB)
        assertNull(frame.boardB[0])
        assertNull(frame.boardB[1])
        assertNull(frame.boardB[2])
        assertNull(frame.boardB[3])
        assertEquals(PokerCard(29), frame.boardB[4])
    }

    @Test
    fun runItTwiceFromPreflopPopulatesAll5SlotsOnBothBoards() {
        val events = listOf(
            ReplayTimelineEvent(street = "Flop", kind = "board_dealt", boardIndex = 0, cards = listOf(0, 1, 2)),
            ReplayTimelineEvent(street = "Turn", kind = "board_dealt", boardIndex = 0, cards = listOf(3)),
            ReplayTimelineEvent(street = "River", kind = "board_dealt", boardIndex = 0, cards = listOf(4)),
            ReplayTimelineEvent(street = "Flop", kind = "board_dealt", boardIndex = 1, cards = listOf(10, 11, 12)),
            ReplayTimelineEvent(street = "Turn", kind = "board_dealt", boardIndex = 1, cards = listOf(13)),
            ReplayTimelineEvent(street = "River", kind = "board_dealt", boardIndex = 1, cards = listOf(14)),
        )
        val replay = sampleReplay(events, boardB = listOf(10, 11, 12, 13, 14))

        val frame = computeReplayFrame(replay, stepCount = 6)
        assertEquals(listOf(0, 1, 2, 3, 4).map { PokerCard(it) }, frame.boardA)
        assertEquals(listOf(10, 11, 12, 13, 14).map { PokerCard(it) }, frame.boardB)
    }

    @Test
    fun foldedPlayerTracksShowdownRevealMaskAndStreetPreviewMapping() {
        val events = listOf(
            ReplayTimelineEvent(street = "Preflop", kind = "fold", seat = 0, label = "FOLD"),
            ReplayTimelineEvent(street = "Flop", kind = "board_dealt", boardIndex = 0, cards = listOf(0, 1, 2)),
            ReplayTimelineEvent(street = "Turn", kind = "board_dealt", boardIndex = 0, cards = listOf(3)),
            ReplayTimelineEvent(street = "Showdown", kind = "showdown", seat = 1, label = "Pair"),
        )
        val replay = HandReplayView(
            handId = 2L,
            tableId = 1L,
            variant = "Nlh",
            smallBlind = 10L,
            bigBlind = 20L,
            dealerSeat = 0,
            totalPot = 100L,
            boardA = listOf(0, 1, 2, 3),
            boardB = null,
            rabbitHuntCards = emptyList(),
            participants = listOf(
                ReplayParticipant(0, 1L, "Folder", null, 1000L, 1000L, 0L, listOf(10, 11), revealedMask = 0),
                ReplayParticipant(1, 2L, "Winner", null, 1000L, 1100L, 100L, listOf(20, 21), revealedMask = 3),
            ),
            timeline = events,
            anonymized = false,
            textSummary = "",
        )

        val preStep = computeStepIndexForPreviewStreet(replay, ReplayPreviewStreet.PRE)
        assertEquals(1, preStep)
        val preFrame = computeReplayFrame(replay, preStep)
        assertTrue(preFrame.seats[0]!!.folded)
        assertFalse(preFrame.seats[0]!!.hasShowdownReveal)
        assertTrue(preFrame.seats[1]!!.hasShowdownReveal)

        val avail = availablePreviewStreets(replay)
        assertTrue(ReplayPreviewStreet.PRE in avail)
        assertTrue(ReplayPreviewStreet.FLOP in avail)
        assertTrue(ReplayPreviewStreet.TURN in avail)
        assertFalse(ReplayPreviewStreet.RIVER in avail)
        assertTrue(ReplayPreviewStreet.SHOWDOWN in avail)
    }
}
