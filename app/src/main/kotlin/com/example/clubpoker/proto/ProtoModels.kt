package com.example.clubpoker.proto

/**
 * Strongly typed Kotlin representations of `crates/poker-proto/src/schema.rs`.
 */
enum class SignalQuality(val wire: Int) {
    GOOD(0),
    FAIR(1),
    POOR(2);

    companion object {
        fun fromWire(v: Int): SignalQuality = entries.firstOrNull { it.wire == v } ?: GOOD
    }
}

enum class GameVariant(val wire: Int, val label: String) {
    NLH(0, "NLH"),
    PLO4(1, "PLO4"),
    PLO5(2, "PLO5");

    val isOmaha: Boolean
        get() = this == PLO4 || this == PLO5

    companion object {
        fun fromWire(v: Int): GameVariant = entries.firstOrNull { it.wire == v } ?: NLH
    }
}

enum class Street(val wire: Int, val label: String) {
    WAITING(0, "Waiting"),
    PREFLOP(1, "Preflop"),
    FLOP(2, "Flop"),
    TURN(3, "Turn"),
    RIVER(4, "River"),
    SHOWDOWN(5, "Showdown"),
    RIT_CONSENT(6, "Run It Twice");

    companion object {
        fun fromWire(v: Int): Street = entries.firstOrNull { it.wire == v } ?: WAITING
    }
}

enum class SeatStatus(val wire: Int) {
    EMPTY(0),
    ACTIVE(1),
    FOLDED(2),
    ALL_IN(3),
    SITTING_OUT(4),
    DISCONNECTED(5);

    companion object {
        fun fromWire(v: Int): SeatStatus = entries.firstOrNull { it.wire == v } ?: EMPTY
    }
}

enum class ActionKind(val wire: Int) {
    FOLD(0),
    CHECK(1),
    CALL(2),
    BET(3),
    RAISE_TO(4),
    ALL_IN(5),
    POST_STRADDLE(6);

    companion object {
        fun fromWire(v: Int): ActionKind = entries.firstOrNull { it.wire == v } ?: FOLD
    }
}

enum class ShowMask(val wire: Int) {
    MUCK(0),
    FIRST(1),
    SECOND(2),
    BOTH(3),
    CUSTOM(4);
}

enum class ActionRejectReason(val wire: Int, val label: String) {
    NONE(0, "OK"),
    STALE_TURN(1, "Turn expired"),
    ILLEGAL_ACTION(2, "Illegal action"),
    INVALID_AMOUNT(3, "Invalid bet amount"),
    NOT_YOUR_TURN(4, "Not your turn"),
    TABLE_PAUSED(5, "Table is paused");

    companion object {
        fun fromWire(v: Int): ActionRejectReason = entries.firstOrNull { it.wire == v } ?: NONE
    }
}

enum class PreActionKind(val wire: Int) {
    PRE_ACTION_NONE(0),
    PRE_ACTION_CHECK_OR_FOLD(1),
    PRE_ACTION_CHECK(2),
    PRE_ACTION_CALL(3),
    PRE_ACTION_CALL_ANY(4),
    PRE_ACTION_FOLD(5);

    companion object {
        fun fromWire(v: Int): PreActionKind = entries.firstOrNull { it.wire == v } ?: PRE_ACTION_NONE
    }
}

/**
 * Compact 1-byte card (`0..51`) matching `crates/poker-eval/src/card.rs`:
 * `rank = raw % 13` (`0=2 .. 8=T, 9=J, 10=Q, 11=K, 12=A`)
 * `suit = raw / 13` (`0=Clubs, 1=Diamonds, 2=Hearts, 3=Spades`)
 */
data class PokerCard(val raw: Int) {
    val rankIndex: Int get() = raw % 13
    val suitIndex: Int get() = raw / 13

    val rankText: String
        get() = when (rankIndex) {
            0 -> "2"
            1 -> "3"
            2 -> "4"
            3 -> "5"
            4 -> "6"
            5 -> "7"
            6 -> "8"
            7 -> "9"
            8 -> "10"
            9 -> "J"
            10 -> "Q"
            11 -> "K"
            12 -> "A"
            else -> "?"
        }

    val suitSymbol: String
        get() = when (suitIndex) {
            0 -> "♣"
            1 -> "♦"
            2 -> "♥"
            3 -> "♠"
            else -> "?"
        }

    val isRed: Boolean get() = suitIndex == 1 || suitIndex == 2

    val canonicalCode: String
        get() {
            val rankChar = when (rankIndex) {
                0 -> "2"
                1 -> "3"
                2 -> "4"
                3 -> "5"
                4 -> "6"
                5 -> "7"
                6 -> "8"
                7 -> "9"
                8 -> "T"
                9 -> "J"
                10 -> "Q"
                11 -> "K"
                12 -> "A"
                else -> "?"
            }
            val suitChar = when (suitIndex) {
                0 -> "c"
                1 -> "d"
                2 -> "h"
                3 -> "s"
                else -> "?"
            }
            return "$rankChar$suitChar"
        }

    override fun toString(): String = "$rankText$suitSymbol"

    companion object {
        fun fromBytes(bytes: ByteArray): List<PokerCard> =
            bytes.map { it.toInt() and 0xFF }.filter { it in 0..51 }.map { PokerCard(it) }
    }
}

data class ServerEnvelope(
    val serverSeq: Long = 0L,
    val serverTimeMs: Long = 0L,
    val payload: ServerPayload? = null,
)

sealed interface ServerPayload {
    data class Snapshot(val snapshot: TableSnapshot) : ServerPayload
    data class Delta(val delta: TableDelta) : ServerPayload
    data class Ack(val ack: ActionAck) : ServerPayload
    data class PongPayload(val pong: Pong) : ServerPayload
    data class SignalUpdate(val update: SignalMapUpdate) : ServerPayload
    data class Notice(val notice: SessionNotice) : ServerPayload
    data class SeedCeremony(val event: SeedCeremonyEvent) : ServerPayload
}

enum class SeedCeremonyPhase(val wire: Int) {
    SEED_CEREMONY_UNSPECIFIED(0),
    SEED_CEREMONY_COMMIT(1),
    SEED_CEREMONY_REVEAL(2),
    ;

    companion object {
        fun fromWire(value: Int): SeedCeremonyPhase =
            entries.firstOrNull { it.wire == value } ?: SEED_CEREMONY_UNSPECIFIED
    }
}

data class SeatSeedCommit(
    val seat: Int = 0,
    val clientCommit: ByteArray = ByteArray(0),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SeatSeedCommit) return false
        return seat == other.seat && clientCommit.contentEquals(other.clientCommit)
    }

    override fun hashCode(): Int = 31 * seat + clientCommit.contentHashCode()
}

data class SeedCeremonyEvent(
    val handId: Long = 0L,
    val phase: SeedCeremonyPhase = SeedCeremonyPhase.SEED_CEREMONY_UNSPECIFIED,
    val serverCommit: ByteArray = ByteArray(0),
    val clientCommits: List<SeatSeedCommit> = emptyList(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SeedCeremonyEvent) return false
        return handId == other.handId &&
            phase == other.phase &&
            serverCommit.contentEquals(other.serverCommit) &&
            clientCommits == other.clientCommits
    }

    override fun hashCode(): Int {
        var result = handId.hashCode()
        result = 31 * result + phase.hashCode()
        result = 31 * result + serverCommit.contentHashCode()
        result = 31 * result + clientCommits.hashCode()
        return result
    }
}

data class SeedCommitCmd(
    val handId: Long = 0L,
    val clientCommit: ByteArray = ByteArray(0),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SeedCommitCmd) return false
        return handId == other.handId && clientCommit.contentEquals(other.clientCommit)
    }

    override fun hashCode(): Int = 31 * handId.hashCode() + clientCommit.contentHashCode()
}

data class SeedRevealCmd(
    val handId: Long = 0L,
    val clientSecret: ByteArray = ByteArray(0),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SeedRevealCmd) return false
        return handId == other.handId && clientSecret.contentEquals(other.clientSecret)
    }

    override fun hashCode(): Int = 31 * handId.hashCode() + clientSecret.contentHashCode()
}

data class TableSnapshot(
    val tableId: String = "",
    val tableName: String = "",
    val variant: GameVariant = GameVariant.NLH,
    val maxSeats: Int = 6,
    val smallBlind: Long = 0L,
    val bigBlind: Long = 0L,
    val ante: Long = 0L,
    val handId: Long = 0L,
    val street: Street = Street.WAITING,
    val dealerSeat: Int = 0,
    val actingSeat: Int? = null,
    val turnToken: Long = 0L,
    val turnRemainingMs: Int = 0,
    val isDisconnectGrace: Boolean = false,
    val isPaused: Boolean = false,
    val isDoubleBoard: Boolean = false,
    val boardA: List<PokerCard> = emptyList(),
    val boardB: List<PokerCard> = emptyList(),
    val pots: List<PotView> = emptyList(),
    val seats: List<SeatView> = emptyList(),
    val currentBet: Long = 0L,
    val minRaiseTo: Long = 0L,
    val waitlistUserIds: List<Long> = emptyList(),
    val ritOffered: Boolean = false,
    val ritRemainingMs: Int = 0,
    val rabbitHuntAvailable: Boolean = false,
    val allowUtgStraddle: Boolean = false,
    val allowMississippiStraddle: Boolean = false,
    val viewerStraddleOptIn: Boolean = false,
    val isAllInRunout: Boolean = false,
    val postHandRemainingMs: Int = 0,
    val isTimebankActive: Boolean = false,
    val isRoe: Boolean = false,
    val requireBuyinApproval: Boolean = false,
    val pendingBuyinRequestCount: Int = 0,
    val timebankChipMs: Int = 0,
    val viewerPreAction: PreActionKind = PreActionKind.PRE_ACTION_NONE,
    val viewerPreActionAmount: Long = 0L,
    val fairnessHash: String = "",
    val viewerRatholeMinBuyin: Long = 0L,
    val viewerRatholeExpiresAtMs: Long = 0L,
    val tableCreatedAtMs: Long = 0L,
    val ritChoices: List<RitSeatChoice> = emptyList(),
    val ritDecision: RitDecisionKind = RitDecisionKind.NONE,
)

data class PotView(
    val amount: Long = 0L,
    val eligibleSeats: List<Int> = emptyList(),
)

data class SeatView(
    val seat: Int = 0,
    val userId: Long = 0L,
    val displayName: String = "",
    val stack: Long = 0L,
    val streetBet: Long = 0L,
    val status: SeatStatus = SeatStatus.EMPTY,
    val holeCards: List<PokerCard> = emptyList(),
    val holeCardCount: Int = 0,
    val signal: SignalQuality = SignalQuality.GOOD,
    val timebankRemainingMs: Int = 0,
    val isStraddling: Boolean = false,
    val avatarId: String = "",
    val equityBps: Int? = null,
    val timebankChips: Int = 0,
)

data class TableDelta(
    val handId: Long = 0L,
    val kind: TableDeltaKind? = null,
)

sealed interface TableDeltaKind {
    data class Action(val event: ActionApplied) : TableDeltaKind
    data class Deal(val event: DealEvent) : TableDeltaKind
    data class RitOffer(val event: RitOfferEvent) : TableDeltaKind
    data class Award(val event: DoubleBoardAwardEvent) : TableDeltaKind
    data class RabbitHunt(val event: RabbitHuntEvent) : TableDeltaKind
    data class Chat(val event: ChatEvent) : TableDeltaKind
}

data class ActionApplied(
    val seat: Int = 0,
    val actionKind: ActionKind = ActionKind.FOLD,
    val amount: Long = 0L,
    val newStack: Long = 0L,
    val potTotal: Long = 0L,
    val nextActorSeat: Int? = null,
    val turnRemainingMs: Int = 0,
    val isAutoAction: Boolean = false,
)

data class DealEvent(
    val street: Street = Street.PREFLOP,
    val boardACards: List<PokerCard> = emptyList(),
    val boardBCards: List<PokerCard> = emptyList(),
    val viewerHoleCards: List<PokerCard> = emptyList(),
    val dealerSeat: Int = 0,
    val nextActorSeat: Int? = null,
    val turnRemainingMs: Int = 0,
    val turnToken: Long = 0L,
    val isBombPot: Boolean = false,
    val isDoubleBoard: Boolean = false,
    val potTotal: Long = 0L,
    val fairnessHash: String = "",
)

enum class RitChoiceKind(val wireValue: Int) {
    PENDING(0),
    TWICE(1),
    ONCE(2);

    companion object {
        fun fromWire(value: Int): RitChoiceKind = entries.firstOrNull { it.wireValue == value } ?: PENDING
    }
}

enum class RitDecisionKind(val wireValue: Int) {
    NONE(0),
    ONCE(1),
    TWICE(2);

    companion object {
        fun fromWire(value: Int): RitDecisionKind = entries.firstOrNull { it.wireValue == value } ?: NONE
    }
}

data class RitSeatChoice(
    val seat: Int = 0,
    val choice: RitChoiceKind = RitChoiceKind.PENDING,
)

data class RitOfferEvent(
    val timeoutMs: Int = 0,
    val eligibleSeats: List<Int> = emptyList(),
    val isResolved: Boolean = false,
    val accepted: Boolean = false,
    val choices: List<RitSeatChoice> = emptyList(),
)

data class DoubleBoardAwardEvent(
    val awards: List<BoardPotAward> = emptyList(),
    val revealedHands: List<RevealedHand> = emptyList(),
    val postHandTimeoutMs: Int = 0,
)

data class BoardPotAward(
    val boardIndex: Int = 0,
    val potIndex: Int = 0,
    val winnerSeats: List<Int> = emptyList(),
    val amountEach: Long = 0L,
    val oddChipSeat: Int? = null,
    val handDescription: String = "",
    val winningCards: List<PokerCard> = emptyList(),
)

data class RevealedHand(
    val seat: Int = 0,
    val cards: List<PokerCard> = emptyList(),
)

data class RabbitHuntEvent(
    val fromStreet: Street = Street.FLOP,
    val cards: List<PokerCard> = emptyList(),
    val notDealt: Boolean = true,
    val requestedBySeat: Int = 0,
)

sealed interface ChatContent {
    data class Text(val text: String) : ChatContent
    data class PresetReaction(val reactionId: Int) : ChatContent
}

data class ChatEvent(
    val senderSeat: Int = 0,
    val senderUserId: Long = 0L,
    val senderName: String = "",
    val content: ChatContent? = null,
)

data class ActionAck(
    val clientMsgId: Long = 0L,
    val handId: Long = 0L,
    val turnToken: Long = 0L,
    val accepted: Boolean = false,
    val duplicate: Boolean = false,
    val reason: ActionRejectReason = ActionRejectReason.NONE,
)

data class Pong(
    val clientTsMs: Long = 0L,
    val serverTsMs: Long = 0L,
)

data class SignalMapUpdate(
    val entries: List<SeatSignal> = emptyList(),
)

data class SeatSignal(
    val seat: Int = 0,
    val quality: SignalQuality = SignalQuality.GOOD,
    val rttMs: Int = 0,
)

sealed interface SessionNotice {
    data class LowCredits(val remainingMinutes: Int, val balanceCentiCredits: Long) : SessionNotice
    data class TakenOverByNewDevice(val message: String) : SessionNotice
    data class NeedsSnapshotResync(val expectedSeq: Long) : SessionNotice
    data class TablePaused(val reason: String, val zeroBalance: Boolean) : SessionNotice
    data class Moderation(val message: String) : SessionNotice
}

data class ActivateTimebankCmd(
    val handId: Long = 0L,
    val turnToken: Long = 0L,
)

data class SetPreActionCmd(
    val handId: Long = 0L,
    val kind: PreActionKind = PreActionKind.PRE_ACTION_NONE,
    val expectedBet: Long = 0L,
)

sealed interface FloorCommand {
    data class ApproveBuyIn(
        val requestId: String = "",
        val userId: Long = 0L,
        val amount: Long = 0L,
        val approved: Boolean = false,
    ) : FloorCommand

    data class PauseTable(
        val paused: Boolean = false,
        val reason: String = "",
    ) : FloorCommand

    data class QueueBombPot(
        val ante: Long = 0L,
        val doubleBoard: Boolean = false,
    ) : FloorCommand

    data class KickPlayer(
        val userId: Long = 0L,
        val seat: Int = 0,
        val banFromClub: Boolean = false,
        val reason: String = "",
    ) : FloorCommand

    data class ForceSitOut(
        val userId: Long = 0L,
        val seat: Int = 0,
    ) : FloorCommand

    data class AdjustStackCmd(
        val seat: Int = 0,
        val delta: Long = 0L,
        val reason: String = "",
    ) : FloorCommand
}
