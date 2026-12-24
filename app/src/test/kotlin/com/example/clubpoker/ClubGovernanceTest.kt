package com.example.clubpoker

import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.NotificationDeepLinkTarget
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.extractClubInviteCode
import com.example.clubpoker.data.extractSharedHandId
import com.example.clubpoker.data.extractSharedHandSlug
import com.example.clubpoker.data.extractTableRoomCode
import com.example.clubpoker.data.extractTournamentInviteCode
import com.example.clubpoker.data.resolveNotificationDeepLink
import com.example.clubpoker.data.ClubTableListFilter
import com.example.clubpoker.data.ClubTableSummary
import com.example.clubpoker.data.CombinedLedgerPlayerRow
import com.example.clubpoker.data.CombinedLedgerResponse
import com.example.clubpoker.data.CombinedLedgerTableItem
import com.example.clubpoker.data.disambiguateTableName
import com.example.clubpoker.data.formatAutoTableName
import com.example.clubpoker.data.formatCombinedLedgerCsv
import com.example.clubpoker.data.formatCombinedLedgerShareText
import com.example.clubpoker.data.groupAndFilterClubTables
import com.example.clubpoker.data.resolveNotificationDeepLink
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClubGovernanceTest {

    @Test
    fun extractClubInviteCodeParsesRawCodesAndLinks() {
        assertEquals("ABCD2345", extractClubInviteCode("abcd2345"))
        assertEquals("XY78ZQ99", extractClubInviteCode("https://acekicker.app/join/xy78zq99"))
        assertEquals("XY78ZQ99", extractClubInviteCode("clubpoker://join/XY78ZQ99?src=wa"))
        assertEquals("MN34PQ56", extractClubInviteCode("http://127.0.0.1:8443/join/MN34PQ56/"))
        assertEquals("KL23MN45", extractClubInviteCode("/c/kl23mn45"))
        assertNull(extractClubInviteCode("123456"))
        assertNull(extractClubInviteCode(""))
    }

    @Test
    fun extractSharedHandSlugAndIdParsesFlyAndLocalLinks() {
        assertEquals("abc123", extractSharedHandSlug("https://acekicker.app/h/abc123"))
        assertEquals("abc", extractSharedHandSlug("clubpoker://h/abc"))
        assertEquals("abc_123-xy", extractSharedHandSlug("clubpoker://h/abc_123-xy?src=share#top"))
        assertEquals("abc_123-xy", extractSharedHandSlug("https://acekicker.app/h/abc_123-xy?src=share#top"))
        assertEquals("98765", extractSharedHandSlug("http://127.0.0.1:8443/h/98765/"))
        assertNull(extractSharedHandSlug("https://acekicker.app/join/XY78ZQ99"))
        assertNull(extractSharedHandSlug("https://acekicker.app/h/"))
        assertNull(extractSharedHandSlug("clubpoker://h/"))

        assertEquals(98765L, extractSharedHandId("https://acekicker.app/h/98765"))
        assertEquals(42L, extractSharedHandId("http://127.0.0.1:8443/h/42?ref=wa"))
        assertNull(extractSharedHandId("https://acekicker.app/h/abc123"))
        assertNull(extractSharedHandId("https://acekicker.app/h/0"))
    }

    @Test
    fun clubSummaryRoleAndStatusHelpers() {
        val owner = ClubSummary(clubId = 1L, name = "VIP", role = "Owner", status = "Active")
        assertTrue(owner.isOwner)
        assertTrue(owner.isAdminOrManager)
        assertFalse(owner.isPending)

        val pending = ClubSummary(clubId = 1L, name = "VIP", role = "Member", status = "Pending")
        assertTrue(pending.isPending)
        assertFalse(pending.isActive)
        assertFalse(pending.isAdminOrManager)

        val activeManager = ClubSummary(clubId = 1L, name = "VIP", role = "Manager", status = "Active")
        assertFalse(activeManager.isOwner)
        assertTrue(activeManager.isManager)
        assertTrue(activeManager.isAdminOrManager)

        val pendingManager = ClubSummary(clubId = 1L, name = "VIP", role = "Manager", status = "Pending")
        assertFalse(pendingManager.isAdminOrManager)
    }

    @Test
    fun notificationsJsonParsingAndDeepLinkRoutingWorkAcrossAllEventKinds() {
        val rawFeed = """
            {
              "unread_count": 2,
              "notifications": [
                {
                  "notification_id": 101,
                  "kind": "CLUB_TABLE_STARTED",
                  "club_id": 7,
                  "table_id": 88,
                  "title": "New game in VIP",
                  "body": "NLH 10/20 is live!",
                  "is_read": false,
                  "created_at_secs": 1700000100
                },
                {
                  "notification_id": 100,
                  "kind": "CLUB_JOIN_REQUEST",
                  "club_id": 7,
                  "table_id": null,
                  "title": "Join request",
                  "body": "Alice requested to join.",
                  "is_read": true,
                  "created_at_secs": 1700000000
                }
              ]
            }
        """.trimIndent()
        val parsed = PokerApiClient.parseNotificationsResponse(rawFeed)
        assertEquals(2, parsed.unreadCount)
        assertEquals(2, parsed.notifications.size)
        assertEquals(101L, parsed.notifications[0].notificationId)
        assertEquals(88L, parsed.notifications[0].tableId)
        assertFalse(parsed.notifications[0].isRead)
        assertTrue(parsed.notifications[1].isRead)

        val prefsRaw = """
            {
              "club_table_started": false,
              "club_join_requests": true,
              "membership_updates": true,
              "ledger_updates": false,
              "table_alerts": true,
              "muted_club_ids": [5, 12]
            }
        """.trimIndent()
        val prefs = PokerApiClient.parseNotificationPreferences(MiniJson.parseObject(prefsRaw))
        assertFalse(prefs.clubTableStarted)
        assertTrue(prefs.clubJoinRequests)
        assertFalse(prefs.ledgerUpdates)
        assertEquals(listOf(5L, 12L), prefs.mutedClubIds)

        assertEquals(
            NotificationDeepLinkTarget.OpenTable(88L),
            resolveNotificationDeepLink("CLUB_TABLE_STARTED", 7L, 88L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenClubMembers(7L),
            resolveNotificationDeepLink("CLUB_JOIN_REQUEST", 7L, null),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenClubDetail(7L),
            resolveNotificationDeepLink("CLUB_ROLE_CHANGED", 7L, null),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenClubDetail(7L),
            resolveNotificationDeepLink("CLUB_LEDGER_CLOSED", 7L, null),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenBilling,
            resolveNotificationDeepLink("LOW_HOSTING_CREDITS", 7L, 88L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenClubs,
            resolveNotificationDeepLink("CLUB_MEMBER_REMOVED", 7L, null),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTable(99L),
            resolveNotificationDeepLink("TABLE_RESUMED", 7L, 99L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTable(1234L),
            resolveNotificationDeepLink("TABLE_RESUMED", null, 1234L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTable(99L),
            resolveNotificationDeepLink("TABLE_BUYIN_REQUEST", 7L, 99L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTable(99L),
            resolveNotificationDeepLink("TABLE_BUYIN_DECISION", 7L, 99L),
        )
    }

    @Test
    fun extractTableRoomCodeParsesCustomSchemeAndHttpsTableLinks() {
        assertEquals("XYZ789", extractTableRoomCode("https://acekicker.app/t/xyz789"))
        assertEquals("XYZ789", extractTableRoomCode("https://acekicker.app/t/XYZ789?src=wa#top"))
        assertEquals("501", extractTableRoomCode("http://127.0.0.1:8443/t/501/"))
        assertEquals("ABC123", extractTableRoomCode("clubpoker://t/abc123"))
        assertEquals("ABC123", extractTableRoomCode("clubpoker://table/ABC123?ref=share"))
        assertNull(extractTableRoomCode("https://acekicker.app/join/XY78ZQ99"))
        assertNull(extractTableRoomCode("https://acekicker.app/h/123"))
        assertNull(extractTableRoomCode("https://acekicker.app/t/"))
        assertNull(extractTableRoomCode("clubpoker://t/"))
        assertNull(extractTableRoomCode(""))
    }

    @Test
    fun formatAutoTableNameUsesReadableDayTimeAndGameAndDisambiguates() {
        val friNight = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 18, 22, 15, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val sunAfternoon = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 20, 14, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val thuEvening = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 17, 18, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals("Friday Night Hold'em", formatAutoTableName("nlh", 10L, 20L, friNight))
        assertEquals("Sunday Afternoon Omaha", formatAutoTableName("PLO4", 25L, 50L, sunAfternoon))
        assertEquals("Thursday Evening Mixed", formatAutoTableName("roe", 10L, 20L, thuEvening))

        assertEquals("Friday Night Hold'em", disambiguateTableName("Friday Night Hold'em", emptyList()))
        assertEquals(
            "Friday Night Hold'em #2",
            disambiguateTableName("Friday Night Hold'em", listOf("friday night hold'em")),
        )
        assertEquals(
            "Friday Night Hold'em #3",
            disambiguateTableName("Friday Night Hold'em", listOf("Friday Night Hold'em", "Friday Night Hold'em #2")),
        )
    }

    @Test
    fun groupAndFilterClubTablesGroupsLiveTodayYesterdayAndFiltersSearch() {
        val now = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 22, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterday = now - 24L * 3_600_000L
        val older = now - 4L * 24L * 3_600_000L

        val tables = listOf(
            ClubTableSummary(1L, "Tuesday Afternoon Hold'em", 9L, null, "Running", "NLH", 10, 20, 400, 2000, 9, 4, 4, 4000, 12, now - 600_000L, null),
            ClubTableSummary(2L, "Tuesday Morning Omaha", 9L, null, "Terminated", "PLO4", 25, 50, 1000, 5000, 6, 0, 5, 10000, 30, now - 7_200_000L, now - 3_600_000L),
            ClubTableSummary(3L, "Monday Night Hold'em", 9L, null, "Terminated", "NLH", 10, 20, 400, 2000, 9, 0, 6, 6000, 40, yesterday, yesterday + 3_600_000L),
            ClubTableSummary(4L, "Friday Night Mixed", 9L, null, "Terminated", "ROE", 5, 10, 200, 1000, 6, 0, 4, 2000, 20, older, older + 3_600_000L),
        )

        val allSections = groupAndFilterClubTables(tables, ClubTableListFilter.ALL, "", now)
        assertEquals(listOf("Live Now", "Today", "Yesterday", "Fri, Dec 18"), allSections.map { it.title })

        val liveOnly = groupAndFilterClubTables(tables, ClubTableListFilter.LIVE, "", now)
        assertEquals(listOf("Live Now"), liveOnly.map { it.title })

        val endedOmaha = groupAndFilterClubTables(tables, ClubTableListFilter.ENDED, "omaha", now)
        assertEquals(1, endedOmaha.size)
        assertEquals(listOf(2L), endedOmaha[0].tables.map { it.tableId })

        val stakeMatch = groupAndFilterClubTables(tables, ClubTableListFilter.ALL, "25/50", now)
        assertEquals(listOf(2L), stakeMatch.flatMap { it.tables }.map { it.tableId })
    }

    @Test
    fun formatCombinedLedgerShareTextAndCsvProduceReadableOutput() {
        val data = CombinedLedgerResponse(
            clubId = 7L,
            clubName = "Friday Crew",
            tableCount = 2,
            hasLiveTables = true,
            totalBuyIn = 3000L,
            totalChipsOut = 3000L,
            netCheck = 0L,
            tables = listOf(
                CombinedLedgerTableItem(1L, "Friday Night Hold'em", "Running", "NLH", 10, 20, 1000L, null, 2, 1000L, 1200L, 10L),
                CombinedLedgerTableItem(2L, "Friday Night Omaha", "Terminated", "PLO4", 25, 50, 2000L, 5000L, 2, 2000L, 1800L, 20L),
            ),
            rows = listOf(
                CombinedLedgerPlayerRow(1L, "Alice", 1500L, 2000L, 500L, 30L, 2, 2, true),
                CombinedLedgerPlayerRow(2L, "Bob", 1500L, 1000L, -500L, 30L, 2, 2, false),
            ),
        )
        val text = formatCombinedLedgerShareText(data)
        assertTrue(text.contains("Friday Crew — Combined Ledger"))
        assertTrue(text.contains("2 tables • 2 players • Total 3,000 • Includes live stacks"))
        assertTrue(text.contains("Alice: +500"))
        assertTrue(text.contains("Bob: -500"))
        val csv = formatCombinedLedgerCsv(data)
        assertTrue(csv.startsWith("Player,Tables Played,Hands Played,Buy-In,Out,Net"))
        assertTrue(csv.contains("Alice,2,30,1500,2000,500"))
    }

    @Test
    fun extractTournamentInviteCodeParsesValidLinksAndRejectsOthers() {
        assertEquals("ABCD2345", extractTournamentInviteCode("https://acekicker.app/tourney/ABCD2345"))
        assertEquals("ABCD2345", extractTournamentInviteCode("https://acekicker.app/tourney/abcd2345?src=wa#top"))
        assertEquals("XY78ZQ99", extractTournamentInviteCode("clubpoker://tourney/xy78zq99?ref=share"))
        assertNull(extractTournamentInviteCode("https://acekicker.app/t/ABCD2345"))
        assertNull(extractTournamentInviteCode("https://acekicker.app/join/ABCD2345"))
        assertNull(extractTournamentInviteCode("clubpoker://tourney/"))
        assertNull(extractTournamentInviteCode(""))
    }

    @Test
    fun resolveNotificationDeepLinkRoutesTournamentsCorrectly() {
        assertEquals(
            NotificationDeepLinkTarget.OpenTournament(clubId = 10L, tournamentId = 77L, openPlayers = true),
            resolveNotificationDeepLink("TOURNAMENT_ENTRY_REQUEST", 10L, null, 77L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTournament(clubId = 10L, tournamentId = 77L, openPlayers = false),
            resolveNotificationDeepLink("TOURNAMENT_ENTRY_APPROVED", 10L, null, 77L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTable(tableId = 99L),
            resolveNotificationDeepLink("TOURNAMENT_STARTED", 10L, 99L, 77L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTournament(clubId = 10L, tournamentId = 77L),
            resolveNotificationDeepLink("TOURNAMENT_STARTED", 10L, null, 77L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTournament(clubId = 10L, tournamentId = 77L),
            resolveNotificationDeepLink("TOURNAMENT_CANCELLED", 10L, null, 77L),
        )
        assertEquals(
            NotificationDeepLinkTarget.OpenTournament(clubId = 10L, tournamentId = 77L),
            resolveNotificationDeepLink("TOURNAMENT_CREATED", 10L, null, 77L),
        )
    }

    @Test
    fun smartNotificationsParsingCoversActionRequiredResolutionAndApplicantFallbacks() {
        assertEquals("http://192.168.1.158:8443", com.example.clubpoker.data.ServerEnvironment.MAC_LAN_URL)

        val rawFeed = """
            {
              "unread_count": 3,
              "action_required_count": 2,
              "notifications": [
                {
                  "notification_id": 201,
                  "kind": "CLUB_JOIN_REQUEST",
                  "club_id": 7,
                  "table_id": null,
                  "title": "Join request",
                  "body": "Alice wants to join.",
                  "is_read": false,
                  "action_required": true,
                  "resolved_at_secs": null,
                  "resolution_label": null,
                  "payload_json": { "applicant_user_id": 501 },
                  "created_at_secs": 1700000300
                },
                {
                  "notification_id": 202,
                  "kind": "TOURNAMENT_ENTRY_REQUEST",
                  "club_id": 7,
                  "table_id": null,
                  "title": "Entry request",
                  "body": "Bob wants to enter Friday PKO.",
                  "is_read": false,
                  "action_required": true,
                  "resolved_at_secs": null,
                  "resolution_label": null,
                  "payload_json": { "requester_user_id": 602, "tournament_id": 88 },
                  "created_at_secs": 1700000250
                },
                {
                  "notification_id": 203,
                  "kind": "CLUB_JOIN_REQUEST",
                  "club_id": 7,
                  "table_id": null,
                  "title": "Resolved join request",
                  "body": "Carol was approved.",
                  "is_read": true,
                  "action_required": true,
                  "resolved_at_secs": 1700000200,
                  "resolution_label": "Approved",
                  "payload_json": "{\"user_id\": 703}",
                  "created_at_secs": 1700000100
                }
              ]
            }
        """.trimIndent()

        val parsed = PokerApiClient.parseNotificationsResponse(rawFeed)
        assertEquals(3, parsed.unreadCount)
        assertEquals(2, parsed.actionRequiredCount)
        assertEquals(3, parsed.notifications.size)

        val n1 = parsed.notifications[0]
        assertTrue(n1.actionRequired)
        assertTrue(n1.isUnresolvedAction)
        assertEquals(501L, n1.applicantUserId)
        assertEquals(null, n1.resolvedAtSecs)
        assertEquals(null, n1.resolutionLabel)

        val n2 = parsed.notifications[1]
        assertTrue(n2.actionRequired)
        assertTrue(n2.isUnresolvedAction)
        assertEquals(602L, n2.applicantUserId)
        assertEquals(88L, n2.tournamentId)

        val n3 = parsed.notifications[2]
        assertTrue(n3.actionRequired)
        assertFalse(n3.isUnresolvedAction)
        assertEquals(1700000200L, n3.resolvedAtSecs)
        assertEquals("Approved", n3.resolutionLabel)
        assertEquals(703L, n3.applicantUserId)
    }

    @Test
    fun formatClubInviteCopyAdaptsToAutoApproveSetting() {
        val autoOn = com.example.clubpoker.ui.clubs.formatClubInviteCopy(
            clubName = "High Stakes",
            clubCode = "ABC123",
            displayInviteUrl = "https://acekicker.app/c/ABC123",
            autoApproveJoinRequests = true,
        )
        assertTrue(autoOn.dialogDescription.contains("auto-approve is enabled"))
        assertTrue(autoOn.shareBody.contains("join immediately"))
        assertFalse(autoOn.shareBody.contains("will be approved by the club admin"))

        val autoOff = com.example.clubpoker.ui.clubs.formatClubInviteCopy(
            clubName = "High Stakes",
            clubCode = "ABC123",
            displayInviteUrl = "https://acekicker.app/c/ABC123",
            autoApproveJoinRequests = false,
        )
        assertTrue(autoOff.dialogDescription.contains("admin/manager approval"))
        assertTrue(autoOff.shareBody.contains("approved by the club admin/manager"))

        val unknown = com.example.clubpoker.ui.clubs.formatClubInviteCopy(
            clubName = "High Stakes",
            clubCode = "ABC123",
            displayInviteUrl = "https://acekicker.app/c/ABC123",
            autoApproveJoinRequests = null,
        )
        assertTrue(unknown.dialogDescription.contains("if auto-approve is enabled"))
        assertTrue(unknown.shareBody.contains("Depending on club settings"))
    }
}
