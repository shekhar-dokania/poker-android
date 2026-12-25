package com.example.clubpoker.ui.table

import com.example.clubpoker.data.BountyMode
import com.example.clubpoker.data.BuyinRequestItem
import com.example.clubpoker.data.CreditCatalogResponse
import com.example.clubpoker.data.TournamentEntryMode
import com.example.clubpoker.data.TournamentLobbyResponse
import com.example.clubpoker.data.TournamentStatus
import com.example.clubpoker.data.TournamentWsEnvelope
import com.example.clubpoker.data.TournamentWsEvent
import com.example.clubpoker.data.WsConnectionState
import com.example.clubpoker.data.WsDisconnectKind
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.BoardPotAward
import com.example.clubpoker.proto.ChatContent
import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.proto.PotView
import com.example.clubpoker.proto.PreActionKind
import com.example.clubpoker.proto.RitChoiceKind
import com.example.clubpoker.proto.RitDecisionKind
import com.example.clubpoker.proto.SeatStatus
import com.example.clubpoker.proto.SeatView
import com.example.clubpoker.proto.SeedCeremonyEvent
import com.example.clubpoker.proto.SeedCeremonyPhase
import com.example.clubpoker.proto.SeedCeremonyResponse
import com.example.clubpoker.proto.ServerEnvelope
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.SessionNotice
import com.example.clubpoker.proto.SignalQuality
import com.example.clubpoker.proto.Street
import com.example.clubpoker.proto.TableDeltaKind

data class ChatFeedItem(
    val id: Long,
    val senderSeat: Int,
    val senderName: String,
    val text: String,
    val isReaction: Boolean,
    val senderUserId: Long = 0L,
    val timestampMs: Long = 0L,
    val handId: Long = 0L,
    val streetLabel: String = "",
)

val FRIENDLY_EMOJIS: List<String> = listOf(
    "👍", "😂", "🔥", "😮", "😬", "👏", "🤝", "👀", "🤔", "🙏", "😅", "😎", "🤯", "😭",
)

val WAITING_PHRASES: List<String> = listOf(
    "Hi all!",
    "Good luck!",
    "One sec",
    "Ready!",
    "Brb",
    "Last hand",
)

val IN_HAND_PHRASES: List<String> = listOf(
    "Tough spot",
    "Good bet",
    "Take your time",
    "Thinking...",
    "Interesting",
    "You got it?",
)

val RIVER_PHRASES: List<String> = listOf(
    "Good bet",
    "Tough spot",
    "Bluff?",
    "What a river!",
    "Good luck!",
)

val ALL_IN_PHRASES: List<String> = listOf(
    "Run it twice?",
    "One time!",
    "Good luck!",
    "Hold!",
    "Sweating...",
    "Clean runout",
)

val SHOWDOWN_PHRASES: List<String> = listOf(
    "Nice hand!",
    "WP!",
    "Good call",
    "Good fold",
    "Unlucky",
    "What a river!",
    "Show one?",
    "That's poker",
)

val BANTER_PHRASES: List<String> = listOf(
    "Nice hand!",
    "WP!",
    "Good luck!",
    "Unlucky",
    "Good call",
    "Good fold",
    "Tough spot",
    "Take your time",
    "One sec",
    "Brb",
    "Hi all!",
    "Last hand",
    "Run it twice?",
    "What a river!",
    "Show one?",
    "Dealer, one time!",
    "Let's gamble!",
)

val TROLLING_PHRASES: List<String> = listOf(
    "Thanks for the chips!",
    "Nice donation!",
    "Did you misclick?",
    "Don't tap the glass",
    "Tank harder pls",
    "I had 7-2",
    "Call the clock!",
    "Folded the winner",
)

val QUICK_REPLY_PHRASES: List<String> = BANTER_PHRASES + TROLLING_PHRASES

/** Returns friendly quick replies ordered for the current hand moment (no extra UI chrome). */
fun contextualChatPhrases(
    street: Street,
    isAllInRunout: Boolean,
    ritOffered: Boolean,
    hasAwards: Boolean,
): List<String> {
    val primary = when {
        isAllInRunout || ritOffered -> ALL_IN_PHRASES
        hasAwards || street == Street.SHOWDOWN -> SHOWDOWN_PHRASES
        street == Street.WAITING -> WAITING_PHRASES
        street == Street.RIVER -> RIVER_PHRASES
        else -> IN_HAND_PHRASES
    }
    return (primary + BANTER_PHRASES).distinct()
}

enum class PresetReactionCategory(val title: String) {
    STICKERS("Stickers"),
    TROLLING("Trolling"),
    REACTIONS("Reactions"),
}

enum class PresetReaction(val id: Int, val label: String, val stickerTitle: String? = null) {
    NICE_HAND(1, "Nice hand!"),
    GG(2, "GG"),
    FIRE(3, "🔥"),
    SWEAT(4, "😅"),
    COOL(5, "😎"),
    SHIP_IT(6, "Ship it!"),
    SHARK(7, "🦈"),
    FISH(8, "🐟"),
    BOMB(9, "💣"),
    CLOVER(10, "🍀"),
    MONEY_BAG(11, "💰"),
    SOB(12, "😭"),
    MIND_BLOWN(13, "🤯"),
    CLAP(14, "👏"),
    SICK(15, "Sick!"),
    ALL_IN(16, "All in!"),
    CLOWN(17, "🤡"),
    HOOKED(18, "🎣"),
    SALT(19, "🧂"),
    YAWN(20, "🥱"),
    FLYING_CASH(21, "💸"),
    POPCORN(22, "🍿"),
    BLUFF(23, "Bluff?"),
    FOLD_CALL(24, "Fold!"),
    // Custom animated GIF-style poker stickers
    STICKER_SHIP_IT(25, "💰🚀", "Ship It!"),
    STICKER_HOOKED(26, "🎣🐟", "Hooked!"),
    STICKER_BLUFF_BUSTED(27, "🤡🎪", "Bluff Busted!"),
    STICKER_DONATION(28, "💸👋", "Donation!"),
    STICKER_TANK_CLOCK(29, "⏰🥱", "Tank Clock!"),
    STICKER_DRAMA(30, "🍿🔥", "Drama!"),
    STICKER_RIVER_MAGIC(31, "🃏✨", "River Magic!"),
    STICKER_DINNER_TIME(32, "🦈🍽️", "Dinner Time!"),
    STICKER_PRINTER(33, "🤑💎", "Printer!"),
    STICKER_ICE_COLD(34, "🥶❄️", "Ice Cold!"),
    STICKER_ONE_TIME(35, "🙏🍀", "One Time!"),
    STICKER_RIP_STACK(36, "💀⚰️", "R.I.P. Stack");

    val isAnimatedSticker: Boolean
        get() = id >= 25

    val category: PresetReactionCategory
        get() = when {
            id >= 25 -> PresetReactionCategory.STICKERS
            id >= 17 -> PresetReactionCategory.TROLLING
            else -> PresetReactionCategory.REACTIONS
        }

    companion object {
        fun labelFor(id: Int): String = entries.firstOrNull { it.id == id }?.label ?: "👏"
        fun fromLabel(text: String): PresetReaction? = entries.firstOrNull { it.label == text }
    }
}

data class SeatActionBadge(
    val label: String,
    val kind: ActionKind,
    val seq: Long,
)

data class LowCreditsAlert(
    val remainingMinutes: Int,
    val balanceCentiCredits: Long,
    val dismissed: Boolean = false,
)

data class TournamentHudState(
    val status: TournamentStatus = TournamentStatus.RUNNING,
    val currentLevel: Int = 1,
    val currentLevelIdx: Int = 0,
    val isBreak: Boolean = false,
    val smallBlind: Long = 0L,
    val bigBlind: Long = 0L,
    val ante: Long = 0L,
    val bigBlindAnte: Boolean = true,
    val nextSmallBlind: Long? = null,
    val nextBigBlind: Long? = null,
    val nextAnte: Long? = null,
    val nextBigBlindAnte: Boolean? = null,
    val levelRemainingMs: Long = 0L,
    val playersRemaining: Int = 0,
    val totalEntries: Int = 0,
    val activeTables: Int = 1,
    val avgStack: Long = 0L,
    val prizePoolChips: Long = 0L,
    val lateRegClosed: Boolean = false,
    val handForHand: Boolean = false,
    val paidPlaces: Int = 0,
)

data class TournamentBreakState(
    val durationSecs: Long = 300L,
    val remainingMs: Long = 300_000L,
    val manual: Boolean = false,
    val message: String = "Tournament break in progress",
)

data class TournamentAnnouncementState(
    val id: Long = System.nanoTime(),
    val message: String,
    val actorUserId: Long = 0L,
)

data class QueuedOfflineAction(
    val handId: Long,
    val turnToken: Long,
    val kind: ActionKind,
    val amount: Long,
    val label: String,
)

sealed interface QueuedActionResolution {
    data object Send : QueuedActionResolution
    data class Discard(val reasonMessage: String) : QueuedActionResolution
}

data class TableUiState(
    val serverUrl: String = "",
    val tableIdOrCode: String = "",
    val numericTableId: Long? = null,
    val roomCode: String? = null,
    val tableName: String = "Private Table",
    val ownerId: Long? = null,
    val clubId: Long? = null,
    val canTerminate: Boolean = false,
    val serverCanManageFloor: Boolean? = null,
    val serverCanManageCoHosts: Boolean = false,
    val coHostUserIds: Set<Long> = emptySet(),
    val launchedByUserId: Long? = null,
    val launchedByName: String? = null,
    val clubManagerUserIds: Set<Long> = emptySet(),
    val coHostBusyUserId: Long? = null,
    val isQuickSeat: Boolean = false,
    val isTerminating: Boolean = false,
    val tableTerminated: Boolean = false,
    val minBuyin: Long = 400L,
    val maxBuyin: Long = 2000L,
    val variant: GameVariant = GameVariant.NLH,
    val maxSeats: Int = 6,
    val smallBlind: Long = 10L,
    val bigBlind: Long = 20L,
    val ante: Long = 0L,
    val handId: Long = 0L,
    val street: Street = Street.WAITING,
    val dealerSeat: Int = 0,
    val actingSeat: Int? = null,
    val turnToken: Long = 0L,
    val turnRemainingMs: Int = 0,
    val turnTotalMs: Int = 20_000,
    val isDisconnectGrace: Boolean = false,
    val isTimebankActive: Boolean = false,
    val timebankChipMs: Int = 0,
    val isRoe: Boolean = false,
    val requireBuyinApproval: Boolean = false,
    val pendingBuyinRequestCount: Int = 0,
    val buyinRequests: List<BuyinRequestItem> = emptyList(),
    val buyinRequestsLoading: Boolean = false,
    val buyinRequestsError: String? = null,
    val decidingBuyinRequestIds: Set<Long> = emptySet(),
    val isPaused: Boolean = false,
    val pauseReason: String? = null,
    val pausedZeroBalance: Boolean = false,
    val lowCreditsAlert: LowCreditsAlert? = null,
    val refillSheetOpen: Boolean = false,
    val refillCatalog: CreditCatalogResponse? = null,
    val refillWalletCenti: Long? = null,
    val refillLoading: Boolean = false,
    val refillSubmitting: Boolean = false,
    val refillError: String? = null,
    val isDoubleBoard: Boolean = false,
    val isBombPot: Boolean = false,
    val boardA: List<PokerCard> = emptyList(),
    val boardB: List<PokerCard> = emptyList(),
    val pots: List<PotView> = emptyList(),
    val potTotalOverride: Long? = null,
    val seats: List<SeatView> = emptyList(),
    val currentBet: Long = 0L,
    val minRaiseTo: Long = 0L,
    val ritOffered: Boolean = false,
    val ritRemainingMs: Int = 0,
    val ritEligibleSeats: List<Int> = emptyList(),
    val ritChoices: Map<Int, RitChoiceKind> = emptyMap(),
    val ritDecision: RitDecisionKind = RitDecisionKind.NONE,
    val rabbitHuntAvailable: Boolean = false,
    val rabbitHuntCards: List<PokerCard> = emptyList(),
    val allowUtgStraddle: Boolean = false,
    val allowMississippiStraddle: Boolean = false,
    val heroStraddleOptIn: Boolean = false,
    val isAllInRunout: Boolean = false,
    val postHandRemainingMs: Int = 0,
    val postHandTotalMs: Int = 0,
    val lastAwards: List<BoardPotAward> = emptyList(),
    val showdownRevealedSeats: Set<Int> = emptySet(),
    val showMuckChoice: com.example.clubpoker.proto.ShowMask? = null,
    val showMuckCustomMask: Int = 0,
    val showMuckDecidedHandId: Long? = null,
    val viewerPreAction: PreActionKind = PreActionKind.PRE_ACTION_NONE,
    val viewerPreActionAmount: Long = 0L,
    val fairnessHash: String = "",
    val seedCeremonyHandId: Long = 0L,
    val heroParticipatedInShuffle: Boolean = false,
    val seedCeremonyContributorCount: Int = 0,
    val serverSeedCommitHex: String = "",
    val heroClientCommitHex: String = "",
    val viewerRatholeMinBuyin: Long = 0L,
    val viewerRatholeExpiresAtMs: Long = 0L,
    val lastBuyInAmount: Long? = null,
    val tableCreatedAtMs: Long = 0L,
    val lastActionBanner: String? = null,
    val noticeBanner: String? = null,
    val tableLoadError: String? = null,
    val tableNotFound: Boolean = false,
    val takenOverByOtherDevice: Boolean = false,
    val pendingActionMsgId: Long? = null,
    val queuedOfflineAction: QueuedOfflineAction? = null,
    val connectionState: WsConnectionState = WsConnectionState.DISCONNECTED,
    val disconnectKind: WsDisconnectKind = WsDisconnectKind.NONE,
    val rttMs: Int = 0,
    val networkQualityOverride: SignalQuality? = null,
    val lastServerSeq: Long = 0L,
    val heroUserId: Long = 0L,
    val chatMessages: List<ChatFeedItem> = emptyList(),
    val chatOpen: Boolean = false,
    val chatMuted: Boolean = false,
    val unreadChatCount: Int = 0,
    val latestChatPreview: ChatFeedItem? = null,
    val seatReactions: Map<Int, String> = emptyMap(),
    val seatActionBadges: Map<Int, SeatActionBadge> = emptyMap(),
    // Tournament mode state
    val tournamentId: Long? = null,
    val tournamentName: String? = null,
    val isTournamentMode: Boolean = false,
    val tournamentClubId: Long? = null,
    val tournamentClubName: String? = null,
    val tournamentClubMembershipStatus: String? = null,
    val tournamentClubAutoApprove: Boolean = false,
    val tournamentIsDirector: Boolean = false,
    val tournamentStatus: TournamentStatus? = null,
    val tournamentHud: TournamentHudState? = null,
    val tournamentBreak: TournamentBreakState? = null,
    val tournamentAnnouncement: TournamentAnnouncementState? = null,
    val tournamentEliminatedEvent: TournamentWsEvent.Eliminated? = null,
    val tournamentFinishedEvent: TournamentWsEvent.Finished? = null,
    val tournamentPendingMove: TournamentWsEvent.TableMoved? = null,
    val tournamentBountyMode: BountyMode = BountyMode.NONE,
    val tournamentEntryMode: TournamentEntryMode = TournamentEntryMode.FREEZEOUT,
    val tournamentSeatBounties: Map<Long, Long> = emptyMap(),
    val tournamentCanReenter: Boolean = false,
    val tournamentCanRebuy: Boolean = false,
    val tournamentCanAddon: Boolean = false,
    val tournamentRebuyCost: Long = 0L,
    val tournamentAddonCost: Long = 0L,
    val tournamentHeroFinishRank: Int? = null,
    val tournamentHeroPayoutChips: Long = 0L,
    val tournamentHeroBountiesWonChips: Long = 0L,
    val tournamentHeroKnockouts: Int = 0,
    val tournamentActionBusy: Boolean = false,
    val tableHud: com.example.clubpoker.data.TableHudResponse? = null,
) {
    val inTournamentMode: Boolean
        get() = isTournamentMode || tournamentHud != null || tournamentId != null

    val statusBanner: String?
        get() = noticeBanner

    val potTotal: Long
        get() = potTotalOverride ?: (pots.sumOf { it.amount } + seats.sumOf { it.streetBet })

    val heroSeat: SeatView?
        get() = seats.firstOrNull { it.userId == heroUserId && it.status != SeatStatus.EMPTY }

    val isHeroTurn: Boolean
        get() = heroSeat != null && actingSeat == heroSeat?.seat && !isPaused

    val seatedCount: Int
        get() = seats.count { it.status != SeatStatus.EMPTY && it.userId > 0L }

    val canDealNextHand: Boolean
        get() = handId == 0L &&
            seatedCount >= 2 &&
            street == Street.WAITING &&
            !isPaused &&
            !isTerminating &&
            !tableTerminated &&
            !inTournamentMode

    val isShowdownWithAwards: Boolean
        get() = street == Street.SHOWDOWN && lastAwards.isNotEmpty()

    val straddleEnabled: Boolean
        get() = allowUtgStraddle || allowMississippiStraddle

    val isFundingOwner: Boolean
        get() = !isQuickSeat && ownerId != null && ownerId > 0L && ownerId == heroUserId

    val canManageTable: Boolean
        get() = !isQuickSeat && !inTournamentMode && (serverCanManageFloor ?: (canTerminate || isFundingOwner))

    val canEndTable: Boolean
        get() = !isQuickSeat && !inTournamentMode && canTerminate

    val canManageCoHosts: Boolean
        get() = !isQuickSeat && !inTournamentMode && serverCanManageCoHosts

    fun isTableHostUser(userId: Long): Boolean =
        !isQuickSeat && !inTournamentMode && userId > 0L && launchedByUserId == userId

    fun canToggleCoHostFor(userId: Long): Boolean =
        canManageCoHosts &&
            userId > 0L &&
            userId != heroUserId &&
            userId !in clubManagerUserIds &&
            !(clubId == null && isTableHostUser(userId))

    val showLowCreditsAlertPill: Boolean
        get() = isFundingOwner &&
            lowCreditsAlert?.let { !it.dismissed } == true &&
            !tableTerminated &&
            !(isPaused && pausedZeroBalance)

    val winningCardsBoardA: Set<Int> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (!isShowdownWithAwards) emptySet()
        else lastAwards.filter { it.boardIndex == 0 }.flatMap { it.winningCards }.map { it.raw }.toSet()
    }

    val winningCardsBoardB: Set<Int> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (!isShowdownWithAwards) emptySet()
        else lastAwards.filter { it.boardIndex == 1 }.flatMap { it.winningCards }.map { it.raw }.toSet()
    }

    val winningCardsAll: Set<Int> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        winningCardsBoardA + winningCardsBoardB
    }

    val winningSeatIndices: Set<Int> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (!isShowdownWithAwards) emptySet()
        else lastAwards.flatMap { it.winnerSeats }.toSet()
    }

    val winningHandSummary: String?
        get() {
            if (!isShowdownWithAwards) return null
            val descA = lastAwards.firstOrNull { it.boardIndex == 0 && it.handDescription.isNotBlank() }?.handDescription
            val descB = lastAwards.firstOrNull { it.boardIndex == 1 && it.handDescription.isNotBlank() }?.handDescription
            return when {
                descA != null && descB != null -> "R1: $descA • R2: $descB"
                descA != null -> descA
                descB != null -> descB
                else -> null
            }
        }

    val signalQuality: SignalQuality
        get() = when {
            connectionState != WsConnectionState.CONNECTED -> SignalQuality.POOR
            networkQualityOverride != null -> networkQualityOverride
            rttMs > 300 -> SignalQuality.POOR
            rttMs >= 120 -> SignalQuality.FAIR
            else -> SignalQuality.GOOD
        }

    val connectivityBadge: ConnectivityBadgeState
        get() = when (connectionState) {
            WsConnectionState.CONNECTED -> when (signalQuality) {
                SignalQuality.GOOD -> ConnectivityBadgeState(
                    label = "Live",
                    activeBars = 3,
                    tone = ConnectivityTone.GOOD,
                    accessibilityLabel = if (rttMs > 0) {
                        "Connected, good signal, ${rttMs} milliseconds"
                    } else {
                        "Connected, good signal"
                    },
                )
                SignalQuality.FAIR -> ConnectivityBadgeState(
                    label = "Fair",
                    activeBars = 2,
                    tone = ConnectivityTone.FAIR,
                    accessibilityLabel = if (rttMs > 0) {
                        "Connected, fair signal, ${rttMs} milliseconds"
                    } else {
                        "Connected, fair signal"
                    },
                )
                SignalQuality.POOR -> ConnectivityBadgeState(
                    label = "Weak",
                    activeBars = 1,
                    tone = ConnectivityTone.POOR,
                    accessibilityLabel = if (rttMs > 0) {
                        "Connected, weak signal, ${rttMs} milliseconds"
                    } else {
                        "Connected, weak signal"
                    },
                )
            }
            WsConnectionState.CONNECTING -> ConnectivityBadgeState(
                label = "Connecting",
                activeBars = 1,
                tone = ConnectivityTone.FAIR,
                accessibilityLabel = "Connecting to table",
            )
            WsConnectionState.RECONNECTING -> ConnectivityBadgeState(
                label = "Reconnecting",
                activeBars = 1,
                tone = ConnectivityTone.FAIR,
                accessibilityLabel = "Reconnecting to table",
            )
            WsConnectionState.DISCONNECTED -> ConnectivityBadgeState(
                label = "Offline",
                activeBars = 0,
                tone = ConnectivityTone.POOR,
                accessibilityLabel = "Offline, disconnected from table",
            )
        }
}

enum class ConnectivityTone {
    GOOD,
    FAIR,
    POOR,
}

data class ConnectivityBadgeState(
    val label: String,
    val activeBars: Int,
    val tone: ConnectivityTone,
    val accessibilityLabel: String,
)

data class PreActionOption(
    val kind: PreActionKind,
    val label: String,
    val expectedBet: Long = 0L,
)

data class RailModeSummary(
    val leaderName: String,
    val leaderStack: Long,
    val activePlayerCount: Int,
    val isFinalTable: Boolean,
)

fun computeRailModeSummary(state: TableUiState): RailModeSummary? {
    if (!state.isTournamentMode || state.heroSeat != null || state.tableTerminated) return null
    val activeSeats = state.seats.filter { it.status != SeatStatus.EMPTY && it.userId > 0L }
    if (activeSeats.isEmpty()) return null
    val leader = activeSeats.maxByOrNull { it.stack } ?: return null
    val leaderName = leader.displayName.takeIf { it.isNotBlank() } ?: "Player"
    val activeCount = activeSeats.size
    return RailModeSummary(
        leaderName = leaderName,
        leaderStack = leader.stack,
        activePlayerCount = activeCount,
        isFinalTable = activeCount in 2..9,
    )
}

fun TableUiState.canShowPreActions(): Boolean {
    val hero = heroSeat ?: return false
    if (isPaused || tableTerminated || handId == 0L || isAllInRunout) return false
    if (street !in listOf(Street.PREFLOP, Street.FLOP, Street.TURN, Street.RIVER)) return false
    if (hero.status != SeatStatus.ACTIVE) return false
    if (hero.holeCards.isEmpty() && hero.holeCardCount <= 0) return false
    return actingSeat != null && actingSeat != hero.seat
}

fun computeShowMuckRevealedMask(state: TableUiState): Int {
    if (state.street != Street.SHOWDOWN || state.showMuckDecidedHandId != state.handId) return 0
    return state.showMuckCustomMask
}

fun computeShowMuckPending(state: TableUiState, hero: SeatView?): Boolean {
    if (hero == null || state.street != Street.SHOWDOWN || hero.status == SeatStatus.SITTING_OUT) return false
    val cardCount = if (hero.holeCards.isNotEmpty()) hero.holeCards.size else hero.holeCardCount
    if (cardCount <= 0) return false
    if (hero.seat in state.showdownRevealedSeats) return false
    if (state.showMuckDecidedHandId == state.handId && state.showMuckChoice == com.example.clubpoker.proto.ShowMask.MUCK) return false
    val allMask = (1 shl cardCount.coerceAtMost(5)) - 1
    val revealedMask = computeShowMuckRevealedMask(state)
    return (revealedMask and allMask) != allMask
}

fun computePreActionOptions(state: TableUiState, displayInBigBlinds: Boolean): List<PreActionOption> {
    if (!state.canShowPreActions()) return emptyList()
    val hero = state.heroSeat ?: return emptyList()
    val toCall = (state.currentBet - hero.streetBet).coerceAtLeast(0L)
    return if (toCall == 0L) {
        listOf(
            PreActionOption(PreActionKind.PRE_ACTION_FOLD, "Fold", 0L),
            PreActionOption(PreActionKind.PRE_ACTION_CHECK_OR_FOLD, "Check / Fold", 0L),
            PreActionOption(PreActionKind.PRE_ACTION_CHECK, "Check", 0L),
            PreActionOption(PreActionKind.PRE_ACTION_CALL_ANY, "Call Any", 0L),
        )
    } else {
        val callDisplay = minOf(toCall, hero.stack)
        val amtText = formatChipAmount(
            chips = callDisplay,
            bigBlind = state.bigBlind.coerceAtLeast(1L),
            displayInBigBlinds = displayInBigBlinds,
        )
        listOf(
            PreActionOption(PreActionKind.PRE_ACTION_FOLD, "Fold", 0L),
            PreActionOption(PreActionKind.PRE_ACTION_CALL, "Call $amtText", expectedBet = state.currentBet),
            PreActionOption(PreActionKind.PRE_ACTION_CALL_ANY, "Call Any", 0L),
        )
    }
}

fun formatQueuedActionLabel(kind: ActionKind, amount: Long, state: TableUiState): String {
    val toCall = (state.currentBet - (state.heroSeat?.streetBet ?: 0L)).coerceAtLeast(0L)
    return when (kind) {
        ActionKind.FOLD -> "Fold"
        ActionKind.CHECK -> "Check"
        ActionKind.CALL -> if (toCall > 0L) "Call $toCall" else "Call"
        ActionKind.BET -> "Bet $amount"
        ActionKind.RAISE_TO -> "Raise to $amount"
        ActionKind.ALL_IN -> "All-In"
        else -> kind.name
    }
}

fun isQueueableTurnAction(kind: ActionKind): Boolean = when (kind) {
    ActionKind.FOLD,
    ActionKind.CHECK,
    ActionKind.CALL,
    ActionKind.BET,
    ActionKind.RAISE_TO,
    ActionKind.ALL_IN,
    -> true
    ActionKind.POST_STRADDLE -> false
}

fun evaluateQueuedOfflineAction(
    queued: QueuedOfflineAction,
    state: TableUiState,
): QueuedActionResolution {
    if (state.tableTerminated) {
        return QueuedActionResolution.Discard("Table ended — queued ${queued.label} discarded")
    }
    if (state.isPaused) {
        return QueuedActionResolution.Discard("Table paused — queued ${queued.label} discarded")
    }
    if (state.handId != queued.handId) {
        return QueuedActionResolution.Discard("Hand moved on — queued ${queued.label} discarded")
    }
    if (!state.isHeroTurn || state.turnToken != queued.turnToken) {
        return QueuedActionResolution.Discard("Turn expired — queued ${queued.label} discarded")
    }
    val hero = state.heroSeat
        ?: return QueuedActionResolution.Discard("Action no longer valid — queued ${queued.label} discarded")
    val toCall = (state.currentBet - hero.streetBet).coerceAtLeast(0L)
    val maxTotalBet = hero.stack + hero.streetBet
    val valid = when (queued.kind) {
        ActionKind.FOLD, ActionKind.ALL_IN -> true
        ActionKind.CHECK -> toCall == 0L
        ActionKind.CALL -> toCall > 0L
        ActionKind.BET -> toCall == 0L &&
            queued.amount > 0L &&
            queued.amount <= maxTotalBet &&
            (queued.amount >= state.bigBlind || queued.amount == maxTotalBet)
        ActionKind.RAISE_TO -> toCall > 0L &&
            queued.amount > state.currentBet &&
            queued.amount <= maxTotalBet &&
            (queued.amount >= state.minRaiseTo || queued.amount == maxTotalBet)
        else -> false
    }
    return if (valid) {
        QueuedActionResolution.Send
    } else {
        QueuedActionResolution.Discard("Action no longer valid — queued ${queued.label} discarded")
    }
}

object TableStateReducer {
    fun reduce(state: TableUiState, env: ServerEnvelope): TableUiState {
        val nextSeq = maxOf(state.lastServerSeq, env.serverSeq)
        val payload = env.payload ?: return state.copy(lastServerSeq = nextSeq)

        val reduced = when (payload) {
            is ServerPayload.Snapshot -> {
                val s = payload.snapshot
                val fullSeats = (0 until s.maxSeats.coerceAtLeast(2)).map { idx ->
                    s.seats.firstOrNull { it.seat == idx } ?: SeatView(seat = idx, status = SeatStatus.EMPTY)
                }
                val resolvedSeats = if (s.handId == 0L) {
                    fullSeats.map {
                        it.copy(
                            streetBet = 0L,
                            holeCards = emptyList(),
                            holeCardCount = 0,
                            equityBps = null,
                        )
                    }
                } else {
                    fullSeats
                }
                val isCleanIdle = s.handId == 0L ||
                    (s.boardA.isEmpty() && s.seats.all { it.holeCards.isEmpty() && it.holeCardCount == 0 } && s.actingSeat == null)
                val clearStaleShowdown =
                    s.handId != state.handId || s.street !in listOf(Street.WAITING, Street.SHOWDOWN) || isCleanIdle
                val clearBannerAndBadges = isCleanIdle || s.handId != state.handId
                val snapHero = resolvedSeats.firstOrNull { it.userId == state.heroUserId && it.status != SeatStatus.EMPTY }
                val clearViewerPreAction = s.handId == 0L ||
                    s.street in listOf(Street.WAITING, Street.SHOWDOWN) ||
                    isCleanIdle ||
                    (snapHero != null && snapHero.seat == s.actingSeat)
                val turnChanged = s.actingSeat != state.actingSeat || s.turnToken != state.turnToken || s.isDisconnectGrace != state.isDisconnectGrace
                val nextTurnTotal = when {
                    s.turnRemainingMs <= 0 -> state.turnTotalMs
                    turnChanged -> s.turnRemainingMs.coerceAtLeast(1_000)
                    else -> maxOf(state.turnTotalMs, s.turnRemainingMs)
                }
                state.copy(
                    numericTableId = s.tableId.toLongOrNull() ?: state.numericTableId,
                    tableName = s.tableName.ifBlank { state.tableName },
                    variant = s.variant,
                    maxSeats = s.maxSeats.coerceAtLeast(2),
                    smallBlind = s.smallBlind,
                    bigBlind = s.bigBlind,
                    ante = s.ante,
                    handId = s.handId,
                    street = s.street,
                    dealerSeat = s.dealerSeat,
                    actingSeat = s.actingSeat,
                    turnToken = s.turnToken,
                    turnRemainingMs = s.turnRemainingMs,
                    turnTotalMs = nextTurnTotal,
                    isDisconnectGrace = s.isDisconnectGrace,
                    isTimebankActive = s.isTimebankActive,
                    timebankChipMs = s.timebankChipMs,
                    isRoe = s.isRoe,
                    requireBuyinApproval = s.requireBuyinApproval,
                    pendingBuyinRequestCount = s.pendingBuyinRequestCount,
                    isPaused = s.isPaused,
                    pauseReason = if (s.isPaused) state.pauseReason else null,
                    pausedZeroBalance = if (s.isPaused) state.pausedZeroBalance else false,
                    isDoubleBoard = s.isDoubleBoard,
                    isBombPot = if (s.handId != state.handId || isCleanIdle) false else state.isBombPot,
                    boardA = s.boardA,
                    boardB = s.boardB,
                    pots = s.pots,
                    potTotalOverride = null,
                    seats = resolvedSeats,
                    currentBet = s.currentBet,
                    minRaiseTo = s.minRaiseTo,
                    ritOffered = s.ritOffered,
                    ritRemainingMs = s.ritRemainingMs,
                    ritEligibleSeats = if (!s.ritOffered) emptyList() else if (s.ritChoices.isNotEmpty()) s.ritChoices.map { it.seat } else state.ritEligibleSeats,
                    ritChoices = if (s.ritOffered) s.ritChoices.associate { it.seat to it.choice } else emptyMap(),
                    ritDecision = s.ritDecision,
                    rabbitHuntAvailable = s.rabbitHuntAvailable,
                    allowUtgStraddle = s.allowUtgStraddle,
                    allowMississippiStraddle = s.allowMississippiStraddle,
                    heroStraddleOptIn = s.viewerStraddleOptIn,
                    isAllInRunout = s.isAllInRunout,
                    postHandRemainingMs = s.postHandRemainingMs,
                    postHandTotalMs = if (s.postHandRemainingMs > 0) maxOf(state.postHandTotalMs, s.postHandRemainingMs) else 0,
                    lastAwards = if (clearStaleShowdown) emptyList() else state.lastAwards,
                    showdownRevealedSeats = if (clearStaleShowdown) emptySet() else state.showdownRevealedSeats,
                    showMuckChoice = if (clearStaleShowdown) null else state.showMuckChoice,
                    showMuckCustomMask = if (clearStaleShowdown) 0 else state.showMuckCustomMask,
                    showMuckDecidedHandId = if (clearStaleShowdown) null else state.showMuckDecidedHandId,
                    viewerPreAction = if (clearViewerPreAction) PreActionKind.PRE_ACTION_NONE else s.viewerPreAction,
                    viewerPreActionAmount = if (clearViewerPreAction) 0L else s.viewerPreActionAmount,
                    fairnessHash = if (isCleanIdle) "" else s.fairnessHash,
                    viewerRatholeMinBuyin = s.viewerRatholeMinBuyin,
                    viewerRatholeExpiresAtMs = s.viewerRatholeExpiresAtMs,
                    tableCreatedAtMs = s.tableCreatedAtMs,
                    lastActionBanner = if (clearBannerAndBadges) null else state.lastActionBanner,
                    seatActionBadges = if (clearBannerAndBadges) emptyMap() else state.seatActionBadges,
                    rabbitHuntCards = if (clearStaleShowdown) emptyList() else state.rabbitHuntCards,
                    pendingActionMsgId = null,
                    lastServerSeq = env.serverSeq,
                )
            }

            is ServerPayload.Delta -> {
                if (env.serverSeq > 0L && env.serverSeq <= state.lastServerSeq) {
                    return state
                }
                reduceDelta(
                    state = state.copy(lastServerSeq = nextSeq),
                    handId = payload.delta.handId,
                    kind = payload.delta.kind,
                    serverTimeMs = env.serverTimeMs,
                )
            }

            is ServerPayload.Ack -> {
                val ack = payload.ack
                val matchesPending =
                    state.pendingActionMsgId == null || ack.clientMsgId == state.pendingActionMsgId
                val nextPending = if (matchesPending) null else state.pendingActionMsgId
                if (ack.accepted) {
                    state.copy(pendingActionMsgId = nextPending, lastServerSeq = nextSeq)
                } else {
                    state.copy(
                        pendingActionMsgId = nextPending,
                        noticeBanner = if (matchesPending) "Action rejected: ${ack.reason.label}" else state.noticeBanner,
                        lastServerSeq = nextSeq,
                    )
                }
            }

            is ServerPayload.PongPayload -> state.copy(lastServerSeq = nextSeq)

            is ServerPayload.SignalUpdate -> {
                val sigMap = payload.update.entries.associateBy { it.seat }
                val updatedSeats = state.seats.map { seat ->
                    sigMap[seat.seat]?.let { seat.copy(signal = it.quality) } ?: seat
                }
                state.copy(seats = updatedSeats, lastServerSeq = nextSeq)
            }

            is ServerPayload.Notice -> {
                val n = payload.notice
                val isTerminatedNotice =
                    n is SessionNotice.TablePaused && n.reason.contains("terminated", ignoreCase = true)
                val isClosingNotice =
                    n is SessionNotice.Moderation && n.message.contains("closing after this hand", ignoreCase = true)
                val nextNoticeBanner = when (n) {
                    is SessionNotice.Moderation -> if (isClosingNotice) null else n.message
                    is SessionNotice.LowCredits,
                    is SessionNotice.TakenOverByNewDevice,
                    is SessionNotice.NeedsSnapshotResync,
                    is SessionNotice.TablePaused,
                    -> null
                }
                val nextLowCreditsAlert = if (n is SessionNotice.LowCredits) {
                    LowCreditsAlert(
                        remainingMinutes = n.remainingMinutes,
                        balanceCentiCredits = n.balanceCentiCredits,
                        dismissed = false,
                    )
                } else {
                    state.lowCreditsAlert
                }
                state.copy(
                    isPaused = if (n is SessionNotice.TablePaused) true else state.isPaused,
                    pauseReason = if (n is SessionNotice.TablePaused) n.reason else state.pauseReason,
                    pausedZeroBalance = if (n is SessionNotice.TablePaused) n.zeroBalance else state.pausedZeroBalance,
                    lowCreditsAlert = nextLowCreditsAlert,
                    isTerminating = if (isClosingNotice || isTerminatedNotice) true else state.isTerminating,
                    tableTerminated = if (isTerminatedNotice) true else state.tableTerminated,
                    tableLoadError = if (isTerminatedNotice) {
                        "This table has been closed by the floor. All final stacks have been settled to the table ledger."
                    } else {
                        state.tableLoadError
                    },
                    lastActionBanner = when {
                        isTerminatedNotice -> null
                        isClosingNotice -> "Table closing after this hand"
                        else -> state.lastActionBanner
                    },
                    takenOverByOtherDevice = if (n is SessionNotice.TakenOverByNewDevice) true else state.takenOverByOtherDevice,
                    noticeBanner = nextNoticeBanner,
                    lastServerSeq = nextSeq,
                )
            }

            is ServerPayload.SeedCeremony -> state
        }
        val cleaned = clearFinishedHandIfPausedOrTerminated(reduced)
        val resetCeremony = cleaned.seedCeremonyHandId > 0L &&
            (cleaned.handId == 0L || (cleaned.handId != state.handId && cleaned.handId != cleaned.seedCeremonyHandId))
        return if (resetCeremony) {
            cleaned.copy(
                seedCeremonyHandId = 0L,
                heroParticipatedInShuffle = false,
                seedCeremonyContributorCount = 0,
                serverSeedCommitHex = "",
                heroClientCommitHex = "",
            )
        } else {
            cleaned
        }
    }

    fun recordSeedCeremony(
        state: TableUiState,
        event: SeedCeremonyEvent,
        response: SeedCeremonyResponse?,
    ): TableUiState {
        if (event.handId <= 0L) return state
        val serverHex = if (event.serverCommit.isNotEmpty()) {
            event.serverCommit.toLowerHex()
        } else {
            if (state.seedCeremonyHandId == event.handId) state.serverSeedCommitHex else ""
        }
        return when (event.phase) {
            SeedCeremonyPhase.SEED_CEREMONY_COMMIT -> {
                val commitResp = response as? SeedCeremonyResponse.Commit
                state.copy(
                    seedCeremonyHandId = event.handId,
                    heroParticipatedInShuffle = commitResp != null,
                    seedCeremonyContributorCount = maxOf(event.clientCommits.size, if (commitResp != null) 1 else 0),
                    serverSeedCommitHex = serverHex,
                    heroClientCommitHex = commitResp?.clientCommit?.toLowerHex().orEmpty(),
                )
            }

            SeedCeremonyPhase.SEED_CEREMONY_REVEAL -> {
                val sameHand = state.seedCeremonyHandId == event.handId
                val revealResp = response as? SeedCeremonyResponse.Reveal
                val prevHeroParticipated = sameHand && state.heroParticipatedInShuffle
                val prevCount = if (sameHand) state.seedCeremonyContributorCount else 0
                state.copy(
                    seedCeremonyHandId = event.handId,
                    heroParticipatedInShuffle = prevHeroParticipated || revealResp != null,
                    seedCeremonyContributorCount = maxOf(prevCount, event.clientCommits.size, if (revealResp != null) 1 else 0),
                    serverSeedCommitHex = serverHex,
                    heroClientCommitHex = if (sameHand) state.heroClientCommitHex else "",
                )
            }

            SeedCeremonyPhase.SEED_CEREMONY_UNSPECIFIED -> state
        }
    }

    private fun ByteArray.toLowerHex(): String = joinToString(separator = "") { "%02x".format(it) }

    /**
     * When a table is paused or terminated and no active hand is in progress (`WAITING` or
     * `SHOWDOWN`), sweeps the previous hand's cards, board, pots, wagers, and post-hand prompts
     * off the felt so the paused/terminated table looks clean.
     */
    internal fun clearFinishedHandIfPausedOrTerminated(state: TableUiState): TableUiState {
        val stopped = state.isPaused || state.tableTerminated
        val handFinished = state.street == Street.WAITING || state.street == Street.SHOWDOWN
        if (!stopped || !handFinished) return state
        val cleanedSeats = state.seats.map { seat ->
            val nextStatus = if (seat.status == SeatStatus.FOLDED || seat.status == SeatStatus.ALL_IN) {
                SeatStatus.ACTIVE
            } else {
                seat.status
            }
            seat.copy(
                status = nextStatus,
                streetBet = 0L,
                holeCards = emptyList(),
                holeCardCount = 0,
                isStraddling = false,
                equityBps = null,
            )
        }
        return state.copy(
            street = Street.WAITING,
            actingSeat = null,
            turnRemainingMs = 0,
            isDisconnectGrace = false,
            isTimebankActive = false,
            isDoubleBoard = false,
            isBombPot = false,
            isAllInRunout = false,
            postHandRemainingMs = 0,
            postHandTotalMs = 0,
            boardA = emptyList(),
            boardB = emptyList(),
            pots = emptyList(),
            potTotalOverride = 0L,
            currentBet = 0L,
            minRaiseTo = 0L,
            ritOffered = false,
            ritRemainingMs = 0,
            ritEligibleSeats = emptyList(),
            ritChoices = emptyMap(),
            ritDecision = RitDecisionKind.NONE,
            rabbitHuntAvailable = false,
            rabbitHuntCards = emptyList(),
            lastAwards = emptyList(),
            showdownRevealedSeats = emptySet(),
            showMuckChoice = null,
            showMuckCustomMask = 0,
            showMuckDecidedHandId = null,
            viewerPreAction = PreActionKind.PRE_ACTION_NONE,
            viewerPreActionAmount = 0L,
            fairnessHash = "",
            lastActionBanner = null,
            seatActionBadges = emptyMap(),
            seatReactions = emptyMap(),
            seats = cleanedSeats,
        )
    }

    private fun reduceDelta(
        state: TableUiState,
        handId: Long,
        kind: TableDeltaKind?,
        serverTimeMs: Long = 0L,
    ): TableUiState {
        if (kind == null) return state
        return when (kind) {
            is TableDeltaKind.Deal -> {
                val d = kind.event
                val isNewHand = handId != state.handId || d.street == Street.PREFLOP
                val updatedSeats = state.seats.map { seat ->
                    val resetBet = if (isNewHand || d.street != state.street) 0L else seat.streetBet
                    val cards = if (seat.userId == state.heroUserId && d.viewerHoleCards.isNotEmpty()) {
                        d.viewerHoleCards
                    } else if (isNewHand) {
                        emptyList()
                    } else {
                        seat.holeCards
                    }
                    val cardCount = if (isNewHand && seat.status != SeatStatus.EMPTY && seat.status != SeatStatus.SITTING_OUT) {
                        when {
                            d.isBombPot -> 4
                            state.variant == GameVariant.PLO5 -> 5
                            state.variant == GameVariant.PLO4 -> 4
                            else -> 2
                        }
                    } else {
                        seat.holeCardCount
                    }
                    val status = if (isNewHand && seat.status == SeatStatus.FOLDED) SeatStatus.ACTIVE else seat.status
                    seat.copy(
                        streetBet = resetBet,
                        holeCards = cards,
                        holeCardCount = cardCount,
                        status = status,
                    )
                }
                val newBoardA = if (isNewHand) d.boardACards else (state.boardA + d.boardACards).distinctBy { it.raw }
                val newBoardB = if (isNewHand) d.boardBCards else (state.boardB + d.boardBCards).distinctBy { it.raw }
                val heroSeatNum = state.heroSeat?.seat
                val clearPreAction = isNewHand ||
                    d.street != state.street ||
                    (heroSeatNum != null && d.nextActorSeat == heroSeatNum)

                state.copy(
                    handId = handId,
                    street = d.street,
                    dealerSeat = d.dealerSeat,
                    actingSeat = d.nextActorSeat,
                    turnToken = if (d.turnToken != 0L) d.turnToken else state.turnToken,
                    turnRemainingMs = d.turnRemainingMs,
                    turnTotalMs = if (d.turnRemainingMs > 0) d.turnRemainingMs else state.turnTotalMs,
                    isDisconnectGrace = false,
                    isTimebankActive = false,
                    isDoubleBoard = d.isDoubleBoard,
                    isBombPot = if (isNewHand) d.isBombPot else (state.isBombPot || d.isBombPot),
                    boardA = newBoardA,
                    boardB = newBoardB,
                    potTotalOverride = d.potTotal,
                    currentBet = if (d.street == Street.PREFLOP) state.bigBlind else 0L,
                    minRaiseTo = if (d.street == Street.PREFLOP) state.bigBlind * 2 else state.bigBlind,
                    seats = updatedSeats,
                    seatActionBadges = if (isNewHand || d.street != state.street) emptyMap() else state.seatActionBadges,
                    lastAwards = if (isNewHand) emptyList() else state.lastAwards,
                    showdownRevealedSeats = if (isNewHand) emptySet() else state.showdownRevealedSeats,
                    rabbitHuntCards = if (isNewHand) emptyList() else state.rabbitHuntCards,
                    rabbitHuntAvailable = if (isNewHand) false else state.rabbitHuntAvailable,
                    showMuckChoice = if (isNewHand) null else state.showMuckChoice,
                    showMuckDecidedHandId = if (isNewHand) null else state.showMuckDecidedHandId,
                    viewerPreAction = if (clearPreAction) PreActionKind.PRE_ACTION_NONE else state.viewerPreAction,
                    viewerPreActionAmount = if (clearPreAction) 0L else state.viewerPreActionAmount,
                    fairnessHash = when {
                        d.fairnessHash.isNotBlank() -> d.fairnessHash
                        isNewHand -> ""
                        else -> state.fairnessHash
                    },
                    isAllInRunout = if (isNewHand) false else state.isAllInRunout,
                    postHandRemainingMs = 0,
                    postHandTotalMs = 0,
                    ritOffered = false,
                    ritEligibleSeats = emptyList(),
                    ritChoices = emptyMap(),
                    ritDecision = if (isNewHand) RitDecisionKind.NONE else state.ritDecision,
                    lastActionBanner = if (d.isBombPot) "Bomb Pot!" else "${d.street.label} dealt",
                )
            }

            is TableDeltaKind.Action -> {
                val a = kind.event
                val updatedSeats = state.seats.map { seat ->
                    if (seat.seat == a.seat) {
                        val nextStatus = when (a.actionKind) {
                            ActionKind.FOLD -> SeatStatus.FOLDED
                            ActionKind.ALL_IN -> SeatStatus.ALL_IN
                            else -> seat.status
                        }
                        val nextBet = when (a.actionKind) {
                            ActionKind.FOLD, ActionKind.CHECK -> seat.streetBet
                            ActionKind.RAISE_TO, ActionKind.BET -> a.amount
                            ActionKind.CALL, ActionKind.ALL_IN, ActionKind.POST_STRADDLE -> seat.streetBet + a.amount
                        }
                        if (a.actionKind == ActionKind.FOLD) {
                            seat.copy(
                                stack = a.newStack,
                                streetBet = nextBet,
                                status = nextStatus,
                                holeCards = emptyList(),
                                holeCardCount = 0,
                            )
                        } else {
                            seat.copy(stack = a.newStack, streetBet = nextBet, status = nextStatus)
                        }
                    } else {
                        seat
                    }
                }
                val newCurrentBet = maxOf(state.currentBet, updatedSeats.firstOrNull { it.seat == a.seat }?.streetBet ?: 0L)
                val actorName = state.seats.firstOrNull { it.seat == a.seat }?.displayName?.ifBlank { "Seat ${a.seat + 1}" } ?: "Seat ${a.seat + 1}"
                val verb = when (a.actionKind) {
                    ActionKind.FOLD -> "folded"
                    ActionKind.CHECK -> "checked"
                    ActionKind.CALL -> "called ${a.amount}"
                    ActionKind.BET -> "bet ${a.amount}"
                    ActionKind.RAISE_TO -> "raised to ${a.amount}"
                    ActionKind.ALL_IN -> "went ALL-IN (${a.amount})"
                    ActionKind.POST_STRADDLE -> "straddled ${a.amount}"
                }
                val badgeLabel = when (a.actionKind) {
                    ActionKind.FOLD -> if (a.isAutoAction) "AUTO FOLD" else "FOLD"
                    ActionKind.CHECK -> if (a.isAutoAction) "AUTO CHECK" else "CHECK"
                    ActionKind.CALL -> "CALL ${a.amount}"
                    ActionKind.BET -> "BET ${a.amount}"
                    ActionKind.RAISE_TO -> "RAISE ${a.amount}"
                    ActionKind.ALL_IN -> "ALL-IN"
                    ActionKind.POST_STRADDLE -> "STRADDLE"
                }
                val badge = SeatActionBadge(label = badgeLabel, kind = a.actionKind, seq = state.lastServerSeq)
                val nextMinRaiseTo = if (newCurrentBet > state.currentBet) {
                    val raiseIncrement = (newCurrentBet - state.currentBet).coerceAtLeast(state.bigBlind)
                    maxOf(newCurrentBet + raiseIncrement, state.minRaiseTo)
                } else {
                    state.minRaiseTo.coerceAtLeast(newCurrentBet + state.bigBlind)
                }
                val heroSeatNum = state.heroSeat?.seat
                val clearPreAction = (heroSeatNum != null && (a.seat == heroSeatNum || a.nextActorSeat == heroSeatNum)) ||
                    (state.viewerPreAction == PreActionKind.PRE_ACTION_CHECK && newCurrentBet > state.currentBet) ||
                    (state.viewerPreAction == PreActionKind.PRE_ACTION_CALL && newCurrentBet > state.viewerPreActionAmount)
                state.copy(
                    seats = updatedSeats,
                    potTotalOverride = a.potTotal,
                    currentBet = newCurrentBet,
                    minRaiseTo = nextMinRaiseTo,
                    actingSeat = a.nextActorSeat,
                    turnToken = state.turnToken + 1,
                    turnRemainingMs = a.turnRemainingMs,
                    turnTotalMs = if (a.turnRemainingMs > 0) a.turnRemainingMs else state.turnTotalMs,
                    isDisconnectGrace = false,
                    isTimebankActive = false,
                    pendingActionMsgId = null,
                    viewerPreAction = if (clearPreAction) PreActionKind.PRE_ACTION_NONE else state.viewerPreAction,
                    viewerPreActionAmount = if (clearPreAction) 0L else state.viewerPreActionAmount,
                    lastActionBanner = "$actorName $verb",
                    seatActionBadges = state.seatActionBadges + (a.seat to badge),
                )
            }

            is TableDeltaKind.RitOffer -> {
                val r = kind.event
                state.copy(
                    ritOffered = !r.isResolved,
                    ritRemainingMs = r.timeoutMs,
                    ritEligibleSeats = if (r.isResolved) emptyList() else r.eligibleSeats,
                    ritChoices = if (r.isResolved) emptyMap() else r.choices.associate { it.seat to it.choice },
                    ritDecision = if (r.isResolved) {
                        if (r.accepted) RitDecisionKind.TWICE else RitDecisionKind.ONCE
                    } else {
                        RitDecisionKind.NONE
                    },
                    lastActionBanner = if (r.isResolved) {
                        if (r.accepted) "Running It Twice!" else "Running It Once"
                    } else if (r.choices.all { it.choice == RitChoiceKind.PENDING }) {
                        "Run It Twice offered"
                    } else {
                        state.lastActionBanner
                    },
                )
            }

            is TableDeltaKind.Award -> {
                val ev = kind.event
                val revealedMap = ev.revealedHands.associate { it.seat to it.cards }
                val updatedSeats = state.seats.map { seat ->
                    revealedMap[seat.seat]?.let { seat.copy(holeCards = it) } ?: seat
                }
                val topAward = ev.awards.firstOrNull()
                val boardBAward = ev.awards.firstOrNull { it.boardIndex == 1 }
                val winnerText = if (topAward != null && boardBAward != null) {
                    fun seatNames(seats: List<Int>): String = seats.joinToString(", ") { idx ->
                        state.seats.firstOrNull { it.seat == idx }?.displayName?.ifBlank { "Seat ${idx + 1}" } ?: "Seat ${idx + 1}"
                    }
                    "R1: ${seatNames(topAward.winnerSeats)} won ${topAward.amountEach} • R2: ${seatNames(boardBAward.winnerSeats)} won ${boardBAward.amountEach}"
                } else {
                    topAward?.let { a ->
                        val names = a.winnerSeats.joinToString(", ") { idx ->
                            state.seats.firstOrNull { it.seat == idx }?.displayName?.ifBlank { "Seat ${idx + 1}" } ?: "Seat ${idx + 1}"
                        }
                        "$names won ${a.amountEach}"
                    }
                }
                state.copy(
                    street = Street.SHOWDOWN,
                    actingSeat = null,
                    isAllInRunout = false,
                    isTimebankActive = false,
                    postHandRemainingMs = ev.postHandTimeoutMs,
                    postHandTotalMs = ev.postHandTimeoutMs,
                    seats = updatedSeats,
                    lastAwards = ev.awards,
                    showdownRevealedSeats = state.showdownRevealedSeats + ev.revealedHands.map { it.seat },
                    viewerPreAction = PreActionKind.PRE_ACTION_NONE,
                    viewerPreActionAmount = 0L,
                    lastActionBanner = winnerText ?: "Hand complete",
                )
            }

            is TableDeltaKind.RabbitHunt -> {
                state.copy(
                    rabbitHuntCards = kind.event.cards,
                    rabbitHuntAvailable = false,
                    lastActionBanner = "Rabbit Hunt revealed",
                )
            }

            is TableDeltaKind.Chat -> {
                val c = kind.event
                val (text, isReaction) = when (val content = c.content) {
                    is ChatContent.Text -> content.text to false
                    is ChatContent.PresetReaction -> PresetReaction.labelFor(content.reactionId) to true
                    null -> return state
                }
                val ts = serverTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                val resolvedHandId = if (handId > 0L) handId else state.handId
                val item = ChatFeedItem(
                    id = System.nanoTime(),
                    senderSeat = c.senderSeat,
                    senderName = c.senderName.ifBlank { "Seat ${c.senderSeat + 1}" },
                    text = text,
                    isReaction = isReaction,
                    senderUserId = c.senderUserId,
                    timestampMs = ts,
                    handId = resolvedHandId,
                    streetLabel = state.street.label,
                )
                val updatedFeed = (state.chatMessages + item).takeLast(50)
                val updatedReactions = state.seatReactions + (c.senderSeat to text)
                val isFromOther = if (state.heroUserId != 0L) {
                    c.senderUserId != state.heroUserId
                } else {
                    c.senderSeat != state.heroSeat?.seat
                }
                val nextUnread = if (isFromOther && !state.chatOpen && !state.chatMuted) {
                    (state.unreadChatCount + 1).coerceAtMost(99)
                } else {
                    state.unreadChatCount
                }
                val nextPreview = if (isFromOther && !isReaction && !state.chatOpen && !state.chatMuted) {
                    item
                } else {
                    state.latestChatPreview
                }
                state.copy(
                    chatMessages = updatedFeed,
                    seatReactions = updatedReactions,
                    unreadChatCount = nextUnread,
                    latestChatPreview = nextPreview,
                )
            }
        }
    }

    fun reduceTournamentLobby(state: TableUiState, lobby: TournamentLobbyResponse): TableUiState {
        val bountyMap = lobby.standings
            .filter { it.currentBountyChips > 0L }
            .associate { it.userId to it.currentBountyChips }
        val me = lobby.myEntry
        val prevHud = state.tournamentHud
        val hud = TournamentHudState(
            status = lobby.status,
            currentLevel = lobby.currentBlinds.level,
            currentLevelIdx = lobby.currentLevelIdx,
            isBreak = lobby.currentBlinds.isBreak,
            smallBlind = lobby.currentBlinds.smallBlind,
            bigBlind = lobby.currentBlinds.bigBlind,
            ante = lobby.currentBlinds.ante,
            bigBlindAnte = lobby.currentBlinds.bigBlindAnte,
            nextSmallBlind = lobby.nextBlinds?.smallBlind,
            nextBigBlind = lobby.nextBlinds?.bigBlind,
            nextAnte = lobby.nextBlinds?.ante,
            nextBigBlindAnte = lobby.nextBlinds?.bigBlindAnte,
            levelRemainingMs = lobby.levelRemainingMs,
            playersRemaining = lobby.playersRemaining,
            totalEntries = lobby.totalEntries,
            activeTables = lobby.tables.count { it.status == com.example.clubpoker.data.TournamentTableStatus.ACTIVE },
            avgStack = lobby.avgStack,
            prizePoolChips = lobby.prizePoolChips,
            lateRegClosed = lobby.lateRegClosed,
            handForHand = lobby.status == TournamentStatus.HAND_FOR_HAND,
            paidPlaces = lobby.payouts.size,
        )
        val breakState = if (lobby.status == TournamentStatus.ON_BREAK) {
            state.tournamentBreak?.copy(remainingMs = lobby.levelRemainingMs)
                ?: TournamentBreakState(
                    durationSecs = (lobby.blindLevels.getOrNull(lobby.currentLevelIdx)?.durationSecs ?: 300L),
                    remainingMs = lobby.levelRemainingMs,
                    manual = false,
                    message = "Tournament Break",
                )
        } else {
            null
        }
        return state.copy(
            tournamentId = lobby.id,
            tournamentName = lobby.name,
            isTournamentMode = true,
            tournamentClubId = lobby.clubId,
            tournamentClubName = lobby.clubName ?: state.tournamentClubName,
            tournamentClubMembershipStatus = lobby.clubMembershipStatus ?: state.tournamentClubMembershipStatus,
            tournamentClubAutoApprove = lobby.clubAutoApprove,
            tournamentIsDirector = lobby.isDirector,
            tournamentStatus = lobby.status,
            tournamentHud = hud,
            tournamentBreak = breakState,
            tournamentBountyMode = lobby.config.bountyMode,
            tournamentEntryMode = lobby.config.entryMode,
            tournamentSeatBounties = bountyMap,
            tournamentCanReenter = me?.canReenter ?: (prevHud != null && state.tournamentCanReenter),
            tournamentCanRebuy = lobby.canMyEntryRebuy,
            tournamentCanAddon = lobby.canMyEntryAddon,
            tournamentRebuyCost = lobby.config.buyinChips,
            tournamentAddonCost = lobby.config.addonCostChips.takeIf { it > 0L } ?: lobby.config.buyinChips,
            tournamentHeroFinishRank = me?.finishRank ?: state.tournamentHeroFinishRank,
            tournamentHeroPayoutChips = me?.payoutChips ?: state.tournamentHeroPayoutChips,
            tournamentHeroBountiesWonChips = me?.bountiesWonChips ?: state.tournamentHeroBountiesWonChips,
            tournamentHeroKnockouts = me?.knockouts ?: state.tournamentHeroKnockouts,
        )
    }

    fun reduceTournamentEvent(
        state: TableUiState,
        envelope: TournamentWsEnvelope,
        heroUserId: Long,
    ): TableUiState {
        return when (val ev = envelope.event) {
            is TournamentWsEvent.HudUpdate -> {
                val hud = TournamentHudState(
                    status = ev.status,
                    currentLevel = ev.currentLevel,
                    currentLevelIdx = ev.currentLevelIdx,
                    isBreak = ev.isBreak,
                    smallBlind = ev.smallBlind,
                    bigBlind = ev.bigBlind,
                    ante = ev.ante,
                    bigBlindAnte = ev.bigBlindAnte,
                    nextSmallBlind = ev.nextSmallBlind,
                    nextBigBlind = ev.nextBigBlind,
                    nextAnte = ev.nextAnte,
                    nextBigBlindAnte = ev.nextBigBlindAnte,
                    levelRemainingMs = ev.levelRemainingMs,
                    playersRemaining = ev.playersRemaining,
                    totalEntries = ev.totalEntries,
                    activeTables = ev.activeTables,
                    avgStack = ev.avgStack,
                    prizePoolChips = ev.prizePoolChips,
                    lateRegClosed = ev.lateRegClosed,
                    handForHand = ev.handForHand,
                    paidPlaces = ev.paidPlaces,
                )
                val nextBreak = when {
                    ev.status == TournamentStatus.ON_BREAK || ev.isBreak -> {
                        state.tournamentBreak?.copy(remainingMs = ev.levelRemainingMs)
                            ?: TournamentBreakState(
                                durationSecs = (ev.levelRemainingMs / 1000L).coerceAtLeast(1L),
                                remainingMs = ev.levelRemainingMs,
                                message = "Tournament Break",
                            )
                    }
                    else -> null
                }
                state.copy(
                    tournamentId = envelope.tournamentId,
                    isTournamentMode = true,
                    tournamentStatus = ev.status,
                    tournamentHud = hud,
                    tournamentBreak = nextBreak,
                    smallBlind = if (ev.smallBlind > 0L) ev.smallBlind else state.smallBlind,
                    bigBlind = if (ev.bigBlind > 0L) ev.bigBlind else state.bigBlind,
                    ante = ev.ante,
                )
            }

            is TournamentWsEvent.TableMoved -> {
                if (heroUserId > 0L && ev.userId == heroUserId && ev.toTableId != (state.numericTableId ?: -1L)) {
                    state.copy(
                        tournamentId = envelope.tournamentId,
                        isTournamentMode = true,
                        tournamentPendingMove = ev,
                    )
                } else {
                    state
                }
            }

            is TournamentWsEvent.BreakStarted -> state.copy(
                tournamentId = envelope.tournamentId,
                isTournamentMode = true,
                tournamentStatus = TournamentStatus.ON_BREAK,
                tournamentBreak = TournamentBreakState(
                    durationSecs = ev.durationSecs,
                    remainingMs = ev.remainingMs,
                    manual = ev.manual,
                    message = ev.message.ifBlank { "Tournament Break" },
                ),
            )

            is TournamentWsEvent.BreakEnded -> state.copy(
                tournamentId = envelope.tournamentId,
                isTournamentMode = true,
                tournamentStatus = TournamentStatus.RUNNING,
                tournamentBreak = null,
                smallBlind = if (ev.smallBlind > 0L) ev.smallBlind else state.smallBlind,
                bigBlind = if (ev.bigBlind > 0L) ev.bigBlind else state.bigBlind,
                ante = ev.ante,
            )

            is TournamentWsEvent.Announcement -> {
                if (ev.message.isBlank()) {
                    state
                } else {
                    state.copy(
                        tournamentId = envelope.tournamentId,
                        isTournamentMode = true,
                        tournamentAnnouncement = TournamentAnnouncementState(
                            id = System.nanoTime(),
                            message = ev.message,
                            actorUserId = ev.actorUserId,
                        ),
                    )
                }
            }

            is TournamentWsEvent.Eliminated -> {
                val isHero = heroUserId > 0L && ev.userId == heroUserId
                val updatedBounties = if (ev.bountyHeadAddedChips > 0L && ev.eliminatedBy.size == 1) {
                    val killerId = ev.eliminatedBy.first()
                    val existing = state.tournamentSeatBounties[killerId] ?: 0L
                    state.tournamentSeatBounties + (killerId to (existing + ev.bountyHeadAddedChips)) - ev.userId
                } else {
                    state.tournamentSeatBounties - ev.userId
                }
                state.copy(
                    tournamentId = envelope.tournamentId,
                    isTournamentMode = true,
                    tournamentSeatBounties = updatedBounties,
                    tournamentHud = state.tournamentHud?.copy(playersRemaining = ev.playersRemaining),
                    tournamentCanReenter = if (isHero) ev.canReenter else state.tournamentCanReenter,
                    tournamentHeroFinishRank = if (isHero) ev.finishRank else state.tournamentHeroFinishRank,
                    tournamentEliminatedEvent = if (isHero) ev else state.tournamentEliminatedEvent,
                )
            }

            is TournamentWsEvent.Finished -> state.copy(
                tournamentId = envelope.tournamentId,
                isTournamentMode = true,
                tournamentStatus = TournamentStatus.FINISHED,
                tournamentBreak = null,
                tournamentCanReenter = false,
                tournamentCanRebuy = false,
                tournamentCanAddon = false,
                tournamentFinishedEvent = ev,
            )
        }
    }

    fun advanceTimersTick(state: TableUiState, stepMs: Int = 250): TableUiState {
        if (stepMs <= 0) return state
        val tickTableTimers = !state.isPaused
        val nextTurn = if (tickTableTimers && state.actingSeat != null && state.turnRemainingMs > 0) {
            (state.turnRemainingMs - stepMs).coerceAtLeast(0)
        } else {
            state.turnRemainingMs
        }
        val nextRit = if (tickTableTimers && state.ritOffered && state.ritRemainingMs > 0) {
            (state.ritRemainingMs - stepMs).coerceAtLeast(0)
        } else {
            state.ritRemainingMs
        }
        val nextPostHand = if (tickTableTimers && state.postHandRemainingMs > 0) {
            (state.postHandRemainingMs - stepMs).coerceAtLeast(0)
        } else {
            state.postHandRemainingMs
        }
        val tStatus = state.tournamentStatus
        val tickTournamentClock = tStatus == TournamentStatus.ON_BREAK ||
            (tStatus != TournamentStatus.PAUSED && tStatus != TournamentStatus.FINISHED && tStatus != TournamentStatus.CANCELLED && state.tournamentHud?.status != TournamentStatus.REGISTERING)
        val curHud = state.tournamentHud
        val nextHud = if (tickTournamentClock && curHud != null && curHud.levelRemainingMs > 0L) {
            curHud.copy(levelRemainingMs = (curHud.levelRemainingMs - stepMs.toLong()).coerceAtLeast(0L))
        } else {
            curHud
        }
        val curBreak = state.tournamentBreak
        val nextBreak = if (curBreak != null && curBreak.remainingMs > 0L) {
            curBreak.copy(remainingMs = (curBreak.remainingMs - stepMs.toLong()).coerceAtLeast(0L))
        } else {
            curBreak
        }
        return if (nextTurn == state.turnRemainingMs &&
            nextRit == state.ritRemainingMs &&
            nextPostHand == state.postHandRemainingMs &&
            nextHud === curHud &&
            nextBreak === curBreak
        ) {
            state
        } else {
            state.copy(
                turnRemainingMs = nextTurn,
                ritRemainingMs = nextRit,
                postHandRemainingMs = nextPostHand,
                tournamentHud = nextHud,
                tournamentBreak = nextBreak,
            )
        }
    }
}

fun explainShowdownWin(
    awards: List<com.example.clubpoker.proto.BoardPotAward>,
    variant: GameVariant,
    isDoubleBoard: Boolean,
    isBombPot: Boolean = false,
): String? {
    if (awards.isEmpty()) return null
    if (awards.any { it.winnerSeats.size > 1 }) {
        return "Exact 5-card tie — pot split evenly."
    }
    if (isDoubleBoard || (awards.any { it.boardIndex == 0 } && awards.any { it.boardIndex == 1 })) {
        return when {
            isBombPot -> "Double-board PLO4: each board awards half the pot using exactly 2 hole + 3 board cards."
            variant.isOmaha -> "Double-board ${variant.label}: each board awards half the pot using exactly 2 hole + 3 board cards."
            else -> "Double-board pot: each board awards half the pot to its best 5-card hand."
        }
    }
    if (isBombPot) {
        return "PLO4 rule: every player must use exactly 2 hole cards + 3 board cards (highlighted in gold)."
    }
    if (variant.isOmaha) {
        return "${variant.label} rule: every player must use exactly 2 hole cards + 3 board cards (highlighted in gold)."
    }
    val desc = awards.first().handDescription.lowercase()
    if ("high card" in desc || "pair" in desc || "three of a kind" in desc) {
        return "Best 5-card combo wins — remaining highlighted cards play as kickers."
    }
    return "Best 5-card hand (highlighted in gold) takes the pot."
}

internal fun shouldKeepTableScreenAwake(
    tableTerminated: Boolean,
    takenOverByOtherDevice: Boolean,
    hasTableLoadError: Boolean,
    biometricLocked: Boolean = false,
): Boolean = !tableTerminated && !takenOverByOtherDevice && !hasTableLoadError && !biometricLocked
