package com.example.clubpoker.data

/**
 * Bounded, account-and-server-scoped in-memory Stale-While-Revalidate (SWR) cache
 * so Android screen pushes/pops render cached snapshots on frame 0 while revalidating
 * silently in the background. Cleared on sign-out, server switch, and account deletion.
 */
class ScreenDataCacheStore internal constructor(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    data class LobbySnapshot(
        val walletCenti: Long?,
        val activeTables: List<ActiveTableSummary>,
        val terminatedTables: List<TerminatedTableSummary>,
        val myTournaments: List<MyTournamentItem>,
        val clubs: List<ClubSummary>,
    )

    data class ClubsSnapshot(
        val clubs: List<ClubSummary>,
        val liveTableCounts: Map<Long, Int>,
    )

    data class BillingSnapshot(
        val wallet: WalletSnapshot?,
        val runway: RunwayEstimate?,
        val catalog: CreditCatalogResponse?,
        val history: CreditHistoryResponse?,
        val entries: List<CreditLedgerEntryItem>,
    )

    data class NotificationsSnapshot(
        val items: List<NotificationItem>,
        val prefs: NotificationPreferences?,
    )

    private class LruMap<K, V>(private val limit: Int) : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > limit
    }

    private val lock = Any()
    private val lobby = LruMap<String, LobbySnapshot>(maxEntries)
    private val clubs = LruMap<String, ClubsSnapshot>(maxEntries)
    private val clubTables = LruMap<String, List<ClubTableSummary>>(maxEntries)
    private val clubSettings = LruMap<String, ClubSettings>(maxEntries)
    private val clubTournaments = LruMap<String, TournamentListResponse>(maxEntries)
    private val clubLeaderboards = LruMap<String, ClubLeaderboardResponse>(maxEntries)
    private val tournamentLobbies = LruMap<String, TournamentLobbyResponse>(maxEntries)
    private val tournamentResults = LruMap<String, TournamentResultsResponse>(maxEntries)
    private val tableHands = LruMap<String, List<HandSummaryItem>>(maxEntries)
    private val bookmarkedHands = LruMap<String, BookmarkedHandsResponse>(maxEntries)
    private val handReplays = LruMap<String, HandReplayView>(maxEntries)
    private val tableLedgers = LruMap<String, TableLedgerResponse>(maxEntries)
    private val clubLedgers = LruMap<String, CombinedLedgerResponse>(maxEntries)
    private val playerStats = LruMap<String, MyStatsResponse>(maxEntries)
    private val statsEntitlements = LruMap<String, StatsEntitlement>(maxEntries)
    private val statsClubs = LruMap<String, List<ClubSummary>>(maxEntries)
    private val billingSnapshots = LruMap<String, BillingSnapshot>(maxEntries)
    private val notifications = LruMap<String, NotificationsSnapshot>(maxEntries)

    fun scopeKey(serverUrl: String, userId: Long): String =
        "${serverUrl.trim().trimEnd('/').lowercase()}|$userId"

    private fun replayKey(scope: String, handId: Long, shareSlug: String?): String {
        val slug = shareSlug?.trim().orEmpty()
        return if (slug.isNotEmpty()) "$scope|hr:slug:$slug" else "$scope|hr:hand:$handId"
    }

    private fun statsKey(scope: String, format: String, variant: String, clubId: Long?): String =
        "$scope|ps:$format|$variant|${clubId ?: "all"}"

    private fun clubLedgerKey(scope: String, clubId: Long, tableIds: List<Long>): String =
        "$scope|cl:$clubId:${tableIds.sorted().joinToString(",")}"

    private fun normalizeTableKey(tableIdOrCode: String): String =
        tableIdOrCode.trim().uppercase()

    fun getLobby(serverUrl: String, userId: Long): LobbySnapshot? =
        synchronized(lock) { lobby[scopeKey(serverUrl, userId)] }

    fun putLobby(serverUrl: String, userId: Long, snapshot: LobbySnapshot) {
        if (serverUrl.isBlank() || userId <= 0L) return
        synchronized(lock) { lobby[scopeKey(serverUrl, userId)] = snapshot }
    }

    fun getClubs(serverUrl: String, userId: Long): ClubsSnapshot? =
        synchronized(lock) { clubs[scopeKey(serverUrl, userId)] }

    fun putClubs(serverUrl: String, userId: Long, snapshot: ClubsSnapshot) {
        if (serverUrl.isBlank() || userId <= 0L) return
        synchronized(lock) { clubs[scopeKey(serverUrl, userId)] = snapshot }
    }

    fun getClubTables(serverUrl: String, userId: Long, clubId: Long): List<ClubTableSummary>? =
        synchronized(lock) { clubTables["${scopeKey(serverUrl, userId)}|club:$clubId"] }

    fun putClubTables(serverUrl: String, userId: Long, clubId: Long, tables: List<ClubTableSummary>) {
        if (serverUrl.isBlank() || userId <= 0L || clubId <= 0L) return
        synchronized(lock) { clubTables["${scopeKey(serverUrl, userId)}|club:$clubId"] = tables }
    }

    fun getClubSettings(serverUrl: String, userId: Long, clubId: Long): ClubSettings? =
        synchronized(lock) { clubSettings["${scopeKey(serverUrl, userId)}|club:$clubId"] }

    fun putClubSettings(serverUrl: String, userId: Long, clubId: Long, settings: ClubSettings) {
        if (serverUrl.isBlank() || userId <= 0L || clubId <= 0L) return
        synchronized(lock) { clubSettings["${scopeKey(serverUrl, userId)}|club:$clubId"] = settings }
    }

    fun getClubTournaments(serverUrl: String, userId: Long, clubId: Long): TournamentListResponse? =
        synchronized(lock) { clubTournaments["${scopeKey(serverUrl, userId)}|club:$clubId"] }

    fun putClubTournaments(serverUrl: String, userId: Long, clubId: Long, list: TournamentListResponse) {
        if (serverUrl.isBlank() || userId <= 0L || clubId <= 0L) return
        synchronized(lock) { clubTournaments["${scopeKey(serverUrl, userId)}|club:$clubId"] = list }
    }

    fun getClubLeaderboard(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        window: ClubLeaderboardWindow,
    ): ClubLeaderboardResponse? =
        synchronized(lock) {
            clubLeaderboards["${scopeKey(serverUrl, userId)}|club:$clubId|win:${window.name}"]
        }

    fun putClubLeaderboard(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        window: ClubLeaderboardWindow,
        response: ClubLeaderboardResponse,
    ) {
        if (serverUrl.isBlank() || userId <= 0L || clubId <= 0L) return
        synchronized(lock) {
            clubLeaderboards["${scopeKey(serverUrl, userId)}|club:$clubId|win:${window.name}"] = response
        }
    }

    fun getTournamentLobby(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tournamentId: Long,
    ): TournamentLobbyResponse? =
        synchronized(lock) {
            tournamentLobbies["${scopeKey(serverUrl, userId)}|t:$clubId:$tournamentId"]
        }

    fun putTournamentLobby(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tournamentId: Long,
        response: TournamentLobbyResponse,
    ) {
        if (serverUrl.isBlank() || userId <= 0L || tournamentId <= 0L) return
        synchronized(lock) {
            tournamentLobbies["${scopeKey(serverUrl, userId)}|t:$clubId:$tournamentId"] = response
        }
    }

    fun getTournamentResults(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tournamentId: Long,
    ): TournamentResultsResponse? =
        synchronized(lock) {
            tournamentResults["${scopeKey(serverUrl, userId)}|t:$clubId:$tournamentId"]
        }

    fun putTournamentResults(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tournamentId: Long,
        response: TournamentResultsResponse,
    ) {
        if (serverUrl.isBlank() || userId <= 0L || tournamentId <= 0L) return
        synchronized(lock) {
            tournamentResults["${scopeKey(serverUrl, userId)}|t:$clubId:$tournamentId"] = response
        }
    }

    fun getTableHands(serverUrl: String, userId: Long, tableIdOrCode: String): List<HandSummaryItem>? =
        synchronized(lock) {
            tableHands["${scopeKey(serverUrl, userId)}|th:${normalizeTableKey(tableIdOrCode)}"]
        }

    fun putTableHands(
        serverUrl: String,
        userId: Long,
        tableIdOrCode: String,
        hands: List<HandSummaryItem>,
    ) {
        if (serverUrl.isBlank() || userId <= 0L || tableIdOrCode.isBlank()) return
        synchronized(lock) {
            tableHands["${scopeKey(serverUrl, userId)}|th:${normalizeTableKey(tableIdOrCode)}"] = hands
        }
    }

    fun getBookmarkedHands(serverUrl: String, userId: Long): BookmarkedHandsResponse? =
        synchronized(lock) { bookmarkedHands[scopeKey(serverUrl, userId)] }

    fun putBookmarkedHands(serverUrl: String, userId: Long, response: BookmarkedHandsResponse) {
        if (serverUrl.isBlank() || userId <= 0L) return
        synchronized(lock) { bookmarkedHands[scopeKey(serverUrl, userId)] = response }
    }

    fun updateHandBookmarked(serverUrl: String, userId: Long, handId: Long, bookmarked: Boolean) {
        if (serverUrl.isBlank() || userId <= 0L || handId <= 0L) return
        val scope = scopeKey(serverUrl, userId)
        synchronized(lock) {
            val replayCacheKey = "$scope|hr:hand:$handId"
            handReplays[replayCacheKey]?.let { existing ->
                handReplays[replayCacheKey] = existing.copy(bookmarked = bookmarked)
            }
            val tablePrefix = "$scope|th:"
            tableHands.keys.filter { it.startsWith(tablePrefix) }.toList().forEach { key ->
                val list = tableHands[key] ?: return@forEach
                if (list.any { it.handId == handId && it.bookmarked != bookmarked }) {
                    tableHands[key] = list.map { if (it.handId == handId) it.copy(bookmarked = bookmarked) else it }
                }
            }
            bookmarkedHands[scope]?.let { saved ->
                val updatedHands = if (bookmarked) {
                    saved.hands.map { if (it.handId == handId) it.copy(bookmarked = true) else it }
                } else {
                    saved.hands.filterNot { it.handId == handId }
                }
                if (updatedHands != saved.hands) {
                    bookmarkedHands[scope] = saved.copy(hands = updatedHands)
                }
            }
        }
    }

    fun getHandReplay(
        serverUrl: String,
        userId: Long,
        handId: Long,
        shareSlug: String?,
    ): HandReplayView? =
        synchronized(lock) {
            handReplays[replayKey(scopeKey(serverUrl, userId), handId, shareSlug)]
        }

    fun putHandReplay(
        serverUrl: String,
        userId: Long,
        handId: Long,
        shareSlug: String?,
        replay: HandReplayView,
    ) {
        val hasSlug = !shareSlug.isNullOrBlank()
        if (serverUrl.isBlank() || (!hasSlug && (userId <= 0L || handId <= 0L))) return
        synchronized(lock) {
            handReplays[replayKey(scopeKey(serverUrl, userId), handId, shareSlug)] = replay
        }
    }

    fun getTableLedger(serverUrl: String, userId: Long, tableIdOrCode: String): TableLedgerResponse? =
        synchronized(lock) {
            tableLedgers["${scopeKey(serverUrl, userId)}|tl:${normalizeTableKey(tableIdOrCode)}"]
        }

    fun putTableLedger(
        serverUrl: String,
        userId: Long,
        tableIdOrCode: String,
        ledger: TableLedgerResponse,
    ) {
        if (serverUrl.isBlank() || userId <= 0L || tableIdOrCode.isBlank()) return
        synchronized(lock) {
            tableLedgers["${scopeKey(serverUrl, userId)}|tl:${normalizeTableKey(tableIdOrCode)}"] = ledger
        }
    }

    fun getClubLedger(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tableIds: List<Long>,
    ): CombinedLedgerResponse? =
        synchronized(lock) {
            clubLedgers[clubLedgerKey(scopeKey(serverUrl, userId), clubId, tableIds)]
        }

    fun putClubLedger(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tableIds: List<Long>,
        ledger: CombinedLedgerResponse,
    ) {
        if (serverUrl.isBlank() || userId <= 0L || clubId <= 0L || tableIds.isEmpty()) return
        synchronized(lock) {
            clubLedgers[clubLedgerKey(scopeKey(serverUrl, userId), clubId, tableIds)] = ledger
        }
    }

    fun getPlayerStats(
        serverUrl: String,
        userId: Long,
        format: String,
        variant: String,
        clubId: Long?,
    ): MyStatsResponse? =
        synchronized(lock) {
            playerStats[statsKey(scopeKey(serverUrl, userId), format, variant, clubId)]
        }

    fun putPlayerStats(
        serverUrl: String,
        userId: Long,
        format: String,
        variant: String,
        clubId: Long?,
        stats: MyStatsResponse,
    ) {
        if (serverUrl.isBlank() || userId <= 0L) return
        synchronized(lock) {
            playerStats[statsKey(scopeKey(serverUrl, userId), format, variant, clubId)] = stats
        }
    }

    fun getStatsEntitlement(serverUrl: String, userId: Long): StatsEntitlement? =
        synchronized(lock) { statsEntitlements[scopeKey(serverUrl, userId)] }

    fun putStatsEntitlement(serverUrl: String, userId: Long, entitlement: StatsEntitlement) {
        if (serverUrl.isBlank() || userId <= 0L) return
        synchronized(lock) { statsEntitlements[scopeKey(serverUrl, userId)] = entitlement }
    }

    fun getStatsClubs(serverUrl: String, userId: Long): List<ClubSummary>? =
        synchronized(lock) { statsClubs[scopeKey(serverUrl, userId)] }

    fun putStatsClubs(serverUrl: String, userId: Long, clubList: List<ClubSummary>) {
        if (serverUrl.isBlank() || userId <= 0L) return
        synchronized(lock) { statsClubs[scopeKey(serverUrl, userId)] = clubList }
    }

    fun getBilling(serverUrl: String, userId: Long, filterKey: String): BillingSnapshot? =
        synchronized(lock) { billingSnapshots["${scopeKey(serverUrl, userId)}|bill:$filterKey"] }

    fun putBilling(serverUrl: String, userId: Long, filterKey: String, snapshot: BillingSnapshot) {
        if (serverUrl.isBlank() || userId <= 0L) return
        synchronized(lock) {
            billingSnapshots["${scopeKey(serverUrl, userId)}|bill:$filterKey"] = snapshot
        }
    }

    fun getNotifications(serverUrl: String, userId: Long): NotificationsSnapshot? =
        synchronized(lock) { notifications[scopeKey(serverUrl, userId)] }

    fun putNotifications(serverUrl: String, userId: Long, snapshot: NotificationsSnapshot) {
        if (serverUrl.isBlank() || userId <= 0L) return
        synchronized(lock) { notifications[scopeKey(serverUrl, userId)] = snapshot }
    }

    fun clear() {
        synchronized(lock) {
            lobby.clear()
            clubs.clear()
            clubTables.clear()
            clubSettings.clear()
            clubTournaments.clear()
            clubLeaderboards.clear()
            tournamentLobbies.clear()
            tournamentResults.clear()
            tableHands.clear()
            bookmarkedHands.clear()
            handReplays.clear()
            tableLedgers.clear()
            clubLedgers.clear()
            playerStats.clear()
            statsEntitlements.clear()
            statsClubs.clear()
            billingSnapshots.clear()
            notifications.clear()
        }
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 24
    }
}

object ScreenDataCache {
    private val store = ScreenDataCacheStore()

    fun scopeKey(serverUrl: String, userId: Long): String = store.scopeKey(serverUrl, userId)

    fun getLobby(serverUrl: String, userId: Long): ScreenDataCacheStore.LobbySnapshot? =
        store.getLobby(serverUrl, userId)

    fun putLobby(serverUrl: String, userId: Long, snapshot: ScreenDataCacheStore.LobbySnapshot) =
        store.putLobby(serverUrl, userId, snapshot)

    fun getClubs(serverUrl: String, userId: Long): ScreenDataCacheStore.ClubsSnapshot? =
        store.getClubs(serverUrl, userId)

    fun putClubs(serverUrl: String, userId: Long, snapshot: ScreenDataCacheStore.ClubsSnapshot) =
        store.putClubs(serverUrl, userId, snapshot)

    fun getClubTables(serverUrl: String, userId: Long, clubId: Long): List<ClubTableSummary>? =
        store.getClubTables(serverUrl, userId, clubId)

    fun putClubTables(serverUrl: String, userId: Long, clubId: Long, tables: List<ClubTableSummary>) =
        store.putClubTables(serverUrl, userId, clubId, tables)

    fun getClubSettings(serverUrl: String, userId: Long, clubId: Long): ClubSettings? =
        store.getClubSettings(serverUrl, userId, clubId)

    fun putClubSettings(serverUrl: String, userId: Long, clubId: Long, settings: ClubSettings) =
        store.putClubSettings(serverUrl, userId, clubId, settings)

    fun getClubTournaments(serverUrl: String, userId: Long, clubId: Long): TournamentListResponse? =
        store.getClubTournaments(serverUrl, userId, clubId)

    fun putClubTournaments(serverUrl: String, userId: Long, clubId: Long, list: TournamentListResponse) =
        store.putClubTournaments(serverUrl, userId, clubId, list)

    fun getClubLeaderboard(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        window: ClubLeaderboardWindow,
    ): ClubLeaderboardResponse? =
        store.getClubLeaderboard(serverUrl, userId, clubId, window)

    fun putClubLeaderboard(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        window: ClubLeaderboardWindow,
        response: ClubLeaderboardResponse,
    ) = store.putClubLeaderboard(serverUrl, userId, clubId, window, response)

    fun getTournamentLobby(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tournamentId: Long,
    ): TournamentLobbyResponse? =
        store.getTournamentLobby(serverUrl, userId, clubId, tournamentId)

    fun putTournamentLobby(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tournamentId: Long,
        response: TournamentLobbyResponse,
    ) = store.putTournamentLobby(serverUrl, userId, clubId, tournamentId, response)

    fun getTournamentResults(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tournamentId: Long,
    ): TournamentResultsResponse? =
        store.getTournamentResults(serverUrl, userId, clubId, tournamentId)

    fun putTournamentResults(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tournamentId: Long,
        response: TournamentResultsResponse,
    ) = store.putTournamentResults(serverUrl, userId, clubId, tournamentId, response)

    fun getTableHands(serverUrl: String, userId: Long, tableIdOrCode: String): List<HandSummaryItem>? =
        store.getTableHands(serverUrl, userId, tableIdOrCode)

    fun putTableHands(
        serverUrl: String,
        userId: Long,
        tableIdOrCode: String,
        hands: List<HandSummaryItem>,
    ) = store.putTableHands(serverUrl, userId, tableIdOrCode, hands)

    fun getBookmarkedHands(serverUrl: String, userId: Long): BookmarkedHandsResponse? =
        store.getBookmarkedHands(serverUrl, userId)

    fun putBookmarkedHands(serverUrl: String, userId: Long, response: BookmarkedHandsResponse) =
        store.putBookmarkedHands(serverUrl, userId, response)

    fun updateHandBookmarked(serverUrl: String, userId: Long, handId: Long, bookmarked: Boolean) =
        store.updateHandBookmarked(serverUrl, userId, handId, bookmarked)

    fun getHandReplay(
        serverUrl: String,
        userId: Long,
        handId: Long,
        shareSlug: String?,
    ): HandReplayView? = store.getHandReplay(serverUrl, userId, handId, shareSlug)

    fun putHandReplay(
        serverUrl: String,
        userId: Long,
        handId: Long,
        shareSlug: String?,
        replay: HandReplayView,
    ) = store.putHandReplay(serverUrl, userId, handId, shareSlug, replay)

    fun getTableLedger(serverUrl: String, userId: Long, tableIdOrCode: String): TableLedgerResponse? =
        store.getTableLedger(serverUrl, userId, tableIdOrCode)

    fun putTableLedger(
        serverUrl: String,
        userId: Long,
        tableIdOrCode: String,
        ledger: TableLedgerResponse,
    ) = store.putTableLedger(serverUrl, userId, tableIdOrCode, ledger)

    fun getClubLedger(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tableIds: List<Long>,
    ): CombinedLedgerResponse? = store.getClubLedger(serverUrl, userId, clubId, tableIds)

    fun putClubLedger(
        serverUrl: String,
        userId: Long,
        clubId: Long,
        tableIds: List<Long>,
        ledger: CombinedLedgerResponse,
    ) = store.putClubLedger(serverUrl, userId, clubId, tableIds, ledger)

    fun getPlayerStats(
        serverUrl: String,
        userId: Long,
        format: String,
        variant: String,
        clubId: Long?,
    ): MyStatsResponse? = store.getPlayerStats(serverUrl, userId, format, variant, clubId)

    fun putPlayerStats(
        serverUrl: String,
        userId: Long,
        format: String,
        variant: String,
        clubId: Long?,
        stats: MyStatsResponse,
    ) = store.putPlayerStats(serverUrl, userId, format, variant, clubId, stats)

    fun getStatsEntitlement(serverUrl: String, userId: Long): StatsEntitlement? =
        store.getStatsEntitlement(serverUrl, userId)

    fun putStatsEntitlement(serverUrl: String, userId: Long, entitlement: StatsEntitlement) =
        store.putStatsEntitlement(serverUrl, userId, entitlement)

    fun getStatsClubs(serverUrl: String, userId: Long): List<ClubSummary>? =
        store.getStatsClubs(serverUrl, userId)

    fun putStatsClubs(serverUrl: String, userId: Long, clubList: List<ClubSummary>) =
        store.putStatsClubs(serverUrl, userId, clubList)

    fun getBilling(serverUrl: String, userId: Long, filterKey: String): ScreenDataCacheStore.BillingSnapshot? =
        store.getBilling(serverUrl, userId, filterKey)

    fun putBilling(
        serverUrl: String,
        userId: Long,
        filterKey: String,
        snapshot: ScreenDataCacheStore.BillingSnapshot,
    ) = store.putBilling(serverUrl, userId, filterKey, snapshot)

    fun getNotifications(serverUrl: String, userId: Long): ScreenDataCacheStore.NotificationsSnapshot? =
        store.getNotifications(serverUrl, userId)

    fun putNotifications(
        serverUrl: String,
        userId: Long,
        snapshot: ScreenDataCacheStore.NotificationsSnapshot,
    ) = store.putNotifications(serverUrl, userId, snapshot)

    fun clear() = store.clear()
}
