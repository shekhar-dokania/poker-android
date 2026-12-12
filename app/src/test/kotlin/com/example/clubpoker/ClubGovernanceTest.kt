package com.example.clubpoker

import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.extractClubInviteCode
import com.example.clubpoker.data.extractSharedHandId
import com.example.clubpoker.data.extractSharedHandSlug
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
        assertEquals("abc_123-xy", extractSharedHandSlug("https://club-poker-backend.fly.dev/h/abc_123-xy?src=share#top"))
        assertEquals("98765", extractSharedHandSlug("http://127.0.0.1:8443/h/98765/"))
        assertNull(extractSharedHandSlug("https://club-poker-backend.fly.dev/join/XY78ZQ99"))
        assertNull(extractSharedHandSlug("https://club-poker-backend.fly.dev/h/"))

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
    }
}
