package com.example.clubpoker

import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.NotificationDeepLinkTarget
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.extractClubInviteCode
import com.example.clubpoker.data.extractSharedHandId
import com.example.clubpoker.data.extractSharedHandSlug
import com.example.clubpoker.data.extractTableRoomCode
import com.example.clubpoker.data.formatAutoTableName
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
        assertEquals("XY78ZQ99", extractClubInviteCode("https://club-poker-backend.fly.dev/join/xy78zq99"))
        assertEquals("XY78ZQ99", extractClubInviteCode("clubpoker://join/XY78ZQ99?src=wa"))
        assertEquals("MN34PQ56", extractClubInviteCode("http://127.0.0.1:8443/join/MN34PQ56/"))
        assertEquals("KL23MN45", extractClubInviteCode("/c/kl23mn45"))
        assertNull(extractClubInviteCode("123456"))
        assertNull(extractClubInviteCode(""))
    }

    @Test
    fun extractSharedHandSlugAndIdParsesFlyAndLocalLinks() {
        assertEquals("abc123", extractSharedHandSlug("https://club-poker-backend.fly.dev/h/abc123"))
        assertEquals("abc", extractSharedHandSlug("clubpoker://h/abc"))
        assertEquals("abc_123-xy", extractSharedHandSlug("clubpoker://h/abc_123-xy?src=share#top"))
        assertEquals("abc_123-xy", extractSharedHandSlug("https://club-poker-backend.fly.dev/h/abc_123-xy?src=share#top"))
        assertEquals("98765", extractSharedHandSlug("http://127.0.0.1:8443/h/98765/"))
        assertNull(extractSharedHandSlug("https://club-poker-backend.fly.dev/join/XY78ZQ99"))
        assertNull(extractSharedHandSlug("https://club-poker-backend.fly.dev/h/"))
        assertNull(extractSharedHandSlug("clubpoker://h/"))

        assertEquals(98765L, extractSharedHandId("https://club-poker-backend.fly.dev/h/98765"))
        assertEquals(42L, extractSharedHandId("http://127.0.0.1:8443/h/42?ref=wa"))
        assertNull(extractSharedHandId("https://club-poker-backend.fly.dev/h/abc123"))
        assertNull(extractSharedHandId("https://club-poker-backend.fly.dev/h/0"))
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
            NotificationDeepLinkTarget.OpenClubLedger(7L),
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
        assertEquals("XYZ789", extractTableRoomCode("https://club-poker-backend.fly.dev/t/xyz789"))
        assertEquals("XYZ789", extractTableRoomCode("https://club-poker-backend.fly.dev/t/XYZ789?src=wa#top"))
        assertEquals("501", extractTableRoomCode("http://127.0.0.1:8443/t/501/"))
        assertEquals("ABC123", extractTableRoomCode("clubpoker://t/abc123"))
        assertEquals("ABC123", extractTableRoomCode("clubpoker://table/ABC123?ref=share"))
        assertNull(extractTableRoomCode("https://club-poker-backend.fly.dev/join/XY78ZQ99"))
        assertNull(extractTableRoomCode("https://club-poker-backend.fly.dev/h/123"))
        assertNull(extractTableRoomCode("https://club-poker-backend.fly.dev/t/"))
        assertNull(extractTableRoomCode("clubpoker://t/"))
        assertNull(extractTableRoomCode(""))
    }

    @Test
    fun formatAutoTableNameFormatsVariantBlindsAndLocalTime() {
        val sampleMillis = 1_700_000_000_000L
        val expectedTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(sampleMillis))
        assertEquals("NLH 10/20 • $expectedTime", formatAutoTableName("nlh", 10L, 20L, sampleMillis))
        assertEquals("PLO4 25/50 • $expectedTime", formatAutoTableName("PLO4", 25L, 50L, sampleMillis))
        assertEquals("ROE 10/20 • $expectedTime", formatAutoTableName("roe", 10L, 20L, sampleMillis))
    }
}
