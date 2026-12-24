package com.example.clubpoker

import com.example.clubpoker.data.ClubLeaderboardResponse
import com.example.clubpoker.data.ClubLeaderboardWindow
import com.example.clubpoker.data.ClubSettings
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.CombinedLedgerResponse
import com.example.clubpoker.data.CreditCatalogResponse
import com.example.clubpoker.data.CreditHistoryResponse
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.data.HandSummaryItem
import com.example.clubpoker.data.MyStatsResponse
import com.example.clubpoker.data.NotificationItem
import com.example.clubpoker.data.NotificationPreferences
import com.example.clubpoker.data.RunwayEstimate
import com.example.clubpoker.data.ScreenDataCacheStore
import com.example.clubpoker.data.StatsEntitlement
import com.example.clubpoker.data.TableLedgerResponse
import com.example.clubpoker.data.TournamentConfig
import com.example.clubpoker.data.TournamentCurrentBlinds
import com.example.clubpoker.data.TournamentListResponse
import com.example.clubpoker.data.TournamentLobbyResponse
import com.example.clubpoker.data.TournamentResultsResponse
import com.example.clubpoker.data.TournamentStatus
import com.example.clubpoker.data.WalletSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenDataCacheTest {

    private fun sampleReplay(handId: Long) = HandReplayView(
        handId = handId,
        tableId = 10L,
        variant = "nlh",
        smallBlind = 10L,
        bigBlind = 20L,
        totalPot = 100L,
        boardA = listOf(1, 2, 3),
        boardB = null,
        rabbitHuntCards = emptyList(),
        participants = emptyList(),
        anonymized = false,
        textSummary = "hand $handId",
    )

    private fun sampleTableLedger(tableId: Long) = TableLedgerResponse(
        tableId = tableId,
        tableName = "Table $tableId",
        clubId = 1L,
        roomCode = "ABC$tableId",
        status = "live",
        variant = "nlh",
        smallBlind = 10L,
        bigBlind = 20L,
        createdAtMs = 1L,
        terminatedAtMs = null,
        totalBuyIn = 1000L,
        totalChipsOut = 0L,
        netCheck = 0L,
        rows = emptyList(),
    )

    private fun sampleTournamentLobby(id: Long, clubId: Long = 1L) = TournamentLobbyResponse(
        id = id,
        clubId = clubId,
        creatorUserId = 1L,
        name = "T$id",
        status = TournamentStatus.REGISTERING,
        config = TournamentConfig(),
        blindLevels = emptyList(),
        currentLevelIdx = 0,
        levelRemainingMs = 60_000L,
        currentBlinds = TournamentCurrentBlinds(
            level = 1,
            smallBlind = 10L,
            bigBlind = 20L,
            ante = 0L,
            bigBlindAnte = false,
            isBreak = false,
        ),
        nextBlinds = null,
        lateRegClosed = false,
        prizePoolChips = 0L,
        bountyPoolChips = 0L,
        totalEntries = 0,
        totalRebuys = 0,
        totalAddons = 0,
        playersRemaining = 0,
        avgStack = 0L,
        payouts = emptyList(),
        standings = emptyList(),
        tables = emptyList(),
        events = emptyList(),
        myEntry = null,
        isDirector = false,
        createdAtMs = 1L,
        startedAtMs = null,
        endedAtMs = null,
        updatedAtMs = 1L,
    )

    @Test
    fun scopeKeyIsolatesUsersAndNormalizesServerUrl() {
        val cache = ScreenDataCacheStore()
        assertEquals(
            cache.scopeKey("https://api.acekicker.app/", 42L),
            cache.scopeKey("  HTTPS://API.ACEKICKER.APP  ", 42L),
        )

        val userA = ScreenDataCacheStore.LobbySnapshot(
            walletCenti = 500L,
            activeTables = emptyList(),
            terminatedTables = emptyList(),
            myTournaments = emptyList(),
            clubs = listOf(ClubSummary(clubId = 1L, name = "Alpha")),
        )
        cache.putLobby("https://api.acekicker.app/", 1L, userA)

        assertEquals(500L, cache.getLobby("https://api.acekicker.app", 1L)?.walletCenti)
        assertNull(cache.getLobby("https://api.acekicker.app", 2L))
        assertNull(cache.getLobby("https://staging.acekicker.app", 1L))
    }

    @Test
    fun lruEvictsOldestEntriesPastMaxCapacity() {
        val cache = ScreenDataCacheStore(maxEntries = 24)
        for (i in 1..25) {
            cache.putHandReplay("https://api.acekicker.app", 7L, handId = i.toLong(), shareSlug = null, replay = sampleReplay(i.toLong()))
        }
        // Entry 1 should be evicted, while 2..25 remain.
        assertNull(cache.getHandReplay("https://api.acekicker.app", 7L, handId = 1L, shareSlug = null))
        assertNotNull(cache.getHandReplay("https://api.acekicker.app", 7L, handId = 2L, shareSlug = null))
        assertNotNull(cache.getHandReplay("https://api.acekicker.app", 7L, handId = 25L, shareSlug = null))

        // Touch entry 2 so entry 3 becomes the least recently used.
        assertNotNull(cache.getHandReplay("https://api.acekicker.app", 7L, handId = 2L, shareSlug = null))
        cache.putHandReplay("https://api.acekicker.app", 7L, handId = 26L, shareSlug = null, replay = sampleReplay(26L))
        assertNotNull(cache.getHandReplay("https://api.acekicker.app", 7L, handId = 2L, shareSlug = null))
        assertNull(cache.getHandReplay("https://api.acekicker.app", 7L, handId = 3L, shareSlug = null))
    }

    @Test
    fun clubLedgerNormalizesTableIdOrderAndReplaySeparatesSlugAndHandId() {
        val cache = ScreenDataCacheStore()
        val combined = CombinedLedgerResponse(
            clubId = 9L,
            clubName = "Night Club",
            tableCount = 2,
            hasLiveTables = false,
            totalBuyIn = 200L,
            totalChipsOut = 200L,
            netCheck = 0L,
            tables = emptyList(),
            rows = emptyList(),
        )
        cache.putClubLedger("https://api.acekicker.app", 1L, 9L, listOf(22L, 11L), combined)
        assertEquals(combined, cache.getClubLedger("https://api.acekicker.app", 1L, 9L, listOf(11L, 22L)))

        val byId = sampleReplay(50L)
        val bySlug = sampleReplay(51L)
        cache.putHandReplay("https://api.acekicker.app", 1L, handId = 50L, shareSlug = null, replay = byId)
        cache.putHandReplay("https://api.acekicker.app", 0L, handId = 0L, shareSlug = "pub-slug", replay = bySlug)
        assertEquals(50L, cache.getHandReplay("https://api.acekicker.app", 1L, handId = 50L, shareSlug = null)?.handId)
        assertEquals(51L, cache.getHandReplay("https://api.acekicker.app", 0L, handId = 0L, shareSlug = "pub-slug")?.handId)
        // Unauthenticated non-slug replay must not be cached.
        cache.putHandReplay("https://api.acekicker.app", 0L, handId = 99L, shareSlug = null, replay = sampleReplay(99L))
        assertNull(cache.getHandReplay("https://api.acekicker.app", 0L, handId = 99L, shareSlug = null))
    }

    @Test
    fun clearWipesEveryBucket() {
        val cache = ScreenDataCacheStore()
        val url = "https://api.acekicker.app"
        val uid = 12L

        cache.putLobby(url, uid, ScreenDataCacheStore.LobbySnapshot(100L, emptyList(), emptyList(), emptyList(), emptyList()))
        cache.putClubs(url, uid, ScreenDataCacheStore.ClubsSnapshot(listOf(ClubSummary(1L, "A")), mapOf(1L to 2)))
        cache.putClubTables(url, uid, 1L, emptyList())
        cache.putClubSettings(url, uid, 1L, ClubSettings(clubId = 1L, name = "A"))
        cache.putClubTournaments(url, uid, 1L, TournamentListResponse(emptyList(), emptyList(), emptyList(), emptyList()))
        cache.putClubLeaderboard(
            url,
            uid,
            1L,
            ClubLeaderboardWindow.WEEK,
            ClubLeaderboardResponse(1L, ClubLeaderboardWindow.WEEK, 0, 0L, null, emptyList()),
        )
        cache.putTournamentLobby(url, uid, 1L, 5L, sampleTournamentLobby(5L, 1L))
        cache.putTournamentResults(
            url,
            uid,
            1L,
            5L,
            TournamentResultsResponse(5L, 1L, "T5", TournamentStatus.FINISHED, 0L, 0L, 0L, 0L, 0, 0, 0, emptyList(), emptyList(), null, null, false),
        )
        cache.putTableHands(url, uid, "abc123", listOf(HandSummaryItem(1L, 1L, 1L, 10L, 0L, false, false, false)))
        cache.putBookmarkedHands(
            url,
            uid,
            com.example.clubpoker.data.BookmarkedHandsResponse(
                hands = listOf(HandSummaryItem(1L, 1L, 1L, 10L, 0L, false, false, true, tableId = 501L, tableName = "Night Game", clubName = "Sharks")),
                limit = 50,
            ),
        )
        cache.putHandReplay(url, uid, 1L, null, sampleReplay(1L))
        cache.updateHandBookmarked(url, uid, 1L, true)
        assertEquals(true, cache.getHandReplay(url, uid, 1L, null)?.bookmarked)
        assertEquals(true, cache.getTableHands(url, uid, "ABC123")?.firstOrNull()?.bookmarked)
        cache.updateHandBookmarked(url, uid, 1L, false)
        assertEquals(false, cache.getHandReplay(url, uid, 1L, null)?.bookmarked)
        assertEquals(false, cache.getTableHands(url, uid, "ABC123")?.firstOrNull()?.bookmarked)
        assertEquals(0, cache.getBookmarkedHands(url, uid)?.hands?.size)
        cache.putBookmarkedHands(
            url,
            uid,
            com.example.clubpoker.data.BookmarkedHandsResponse(
                hands = listOf(HandSummaryItem(1L, 1L, 1L, 10L, 0L, false, false, true)),
                limit = 50,
            ),
        )
        cache.putTableLedger(url, uid, "abc123", sampleTableLedger(1L))
        cache.putClubLedger(url, uid, 1L, listOf(1L), CombinedLedgerResponse(1L, "A", 1, false, 0L, 0L, 0L, tables = emptyList(), rows = emptyList()))
        cache.putPlayerStats(url, uid, "all", "all", null, MyStatsResponse(userId = uid))
        cache.putStatsEntitlement(url, uid, StatsEntitlement(isPro = true))
        cache.putStatsClubs(url, uid, listOf(ClubSummary(1L, "A")))
        cache.putBilling(
            url,
            uid,
            "ALL",
            ScreenDataCacheStore.BillingSnapshot(
                wallet = WalletSnapshot(uid, 100L, true, emptyList()),
                runway = RunwayEstimate(uid, 100L, 10L, 600L, 10L, ""),
                catalog = CreditCatalogResponse(10L, 1L, 360L, 100L, 10L, false, emptyList()),
                history = CreditHistoryResponse(uid, 100L, emptyList()),
                entries = emptyList(),
            ),
        )
        cache.putNotifications(
            url,
            uid,
            ScreenDataCacheStore.NotificationsSnapshot(
                items = listOf(NotificationItem(1L, "INFO", title = "Hi", body = "Body")),
                prefs = NotificationPreferences(),
            ),
        )

        cache.clear()

        assertNull(cache.getLobby(url, uid))
        assertNull(cache.getClubs(url, uid))
        assertNull(cache.getClubTables(url, uid, 1L))
        assertNull(cache.getClubSettings(url, uid, 1L))
        assertNull(cache.getClubTournaments(url, uid, 1L))
        assertNull(cache.getClubLeaderboard(url, uid, 1L, ClubLeaderboardWindow.WEEK))
        assertNull(cache.getTournamentLobby(url, uid, 1L, 5L))
        assertNull(cache.getTournamentResults(url, uid, 1L, 5L))
        assertNull(cache.getTableHands(url, uid, "ABC123"))
        assertNull(cache.getBookmarkedHands(url, uid))
        assertNull(cache.getHandReplay(url, uid, 1L, null))
        assertNull(cache.getTableLedger(url, uid, "ABC123"))
        assertNull(cache.getClubLedger(url, uid, 1L, listOf(1L)))
        assertNull(cache.getPlayerStats(url, uid, "all", "all", null))
        assertNull(cache.getStatsEntitlement(url, uid))
        assertNull(cache.getStatsClubs(url, uid))
        assertNull(cache.getBilling(url, uid, "ALL"))
        assertNull(cache.getNotifications(url, uid))
    }
}
