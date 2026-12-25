package com.example.clubpoker

import android.content.SharedPreferences
import com.example.clubpoker.billing.deriveObfuscatedAccountId
import com.example.clubpoker.data.CombinedLedgerPlayerRow
import com.example.clubpoker.data.CombinedLedgerResponse
import com.example.clubpoker.data.MaintenanceConfig
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.PokerWebSocketClient
import com.example.clubpoker.data.RemoteConfig
import com.example.clubpoker.data.RemoteQuickSeatConfig
import com.example.clubpoker.data.RemoteStatsConfig
import com.example.clubpoker.data.RemoteTournamentsConfig
import com.example.clubpoker.data.SentryScrubber
import com.example.clubpoker.data.SessionStore
import com.example.clubpoker.data.TournamentEntryStatus
import com.example.clubpoker.data.TournamentRankingRow
import com.example.clubpoker.data.TournamentResultsResponse
import com.example.clubpoker.data.TournamentStatus
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.escapeCsvCell
import com.example.clubpoker.data.extractClubInviteCode
import com.example.clubpoker.data.extractSharedHandId
import com.example.clubpoker.data.extractSharedHandSlug
import com.example.clubpoker.data.extractTableRoomCode
import com.example.clubpoker.data.extractTournamentInviteCode
import com.example.clubpoker.data.formatCombinedLedgerCsv
import com.example.clubpoker.data.formatTournamentResultsCsv
import com.example.clubpoker.notifications.ClubPokerPushManager
import io.sentry.Breadcrumb
import io.sentry.SentryEvent
import io.sentry.protocol.Message
import io.sentry.protocol.Request
import io.sentry.protocol.SentryException
import io.sentry.protocol.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class SecurityHardeningTest {

    // ---- SEC-31: OWASP CSV formula neutralization ----

    @Test
    fun escapeCsvCellNeutralizesFormulaPrefixesAndQuotesSpecialChars() {
        assertEquals("'=CMD|' /C calc'!A0", escapeCsvCell("=CMD|' /C calc'!A0"))
        assertEquals("'+1+1", escapeCsvCell("+1+1"))
        assertEquals("'-1-1", escapeCsvCell("-1-1"))
        assertEquals("'@SUM(1+1)", escapeCsvCell("@SUM(1+1)"))
        assertEquals("'\tformula", escapeCsvCell("\tformula"))
        assertEquals("\"'\rformula\"", escapeCsvCell("\rformula"))
        assertEquals("\"'=1,2\"", escapeCsvCell("=1,2"))
        assertEquals("\"Alice, \"\"Pro\"\"\"", escapeCsvCell("Alice, \"Pro\""))
        assertEquals("\"line1\nline2\"", escapeCsvCell("line1\nline2"))
        assertEquals("\"line1\r\nline2\"", escapeCsvCell("line1\r\nline2"))
        assertEquals("Alice", escapeCsvCell("Alice"))
        assertEquals("", escapeCsvCell(""))
    }

    @Test
    fun csvFormattersNeutralizeMaliciousDisplayNames() {
        val combined = CombinedLedgerResponse(
            clubId = 1L,
            clubName = "Test Club",
            tableCount = 1,
            hasLiveTables = false,
            totalBuyIn = 1000L,
            totalChipsOut = 1000L,
            netCheck = 0L,
            tables = emptyList(),
            rows = listOf(
                CombinedLedgerPlayerRow(1L, "=HYPERLINK(\"https://evil.example\")", 1000L, 1200L, 200L, 10L, 1, 1, false),
                CombinedLedgerPlayerRow(2L, "@SUM(A1:A2)", 1000L, 800L, -200L, 10L, 1, 1, false),
            ),
        )
        val combinedCsv = formatCombinedLedgerCsv(combined)
        assertTrue(combinedCsv.contains("\"'=HYPERLINK(\"\"https://evil.example\"\")\",1,10,1000,1200,200"))
        assertTrue(combinedCsv.contains("'@SUM(A1:A2),1,10,1000,800,-200"))

        val tourney = TournamentResultsResponse(
            tournamentId = 9L,
            clubId = 1L,
            name = "Cup",
            status = TournamentStatus.FINISHED,
            prizePoolChips = 1000L,
            bountyPoolChips = 0L,
            totalPayoutsChips = 1000L,
            totalBountiesWonChips = 0L,
            totalEntries = 2,
            totalRebuys = 0,
            totalAddons = 0,
            payouts = listOf(1000L),
            rankings = listOf(
                TournamentRankingRow(
                    userId = 1L,
                    displayName = "+CMD|' /C calc'!A0",
                    status = TournamentEntryStatus.FINISHED,
                    finishRank = 1,
                    payoutChips = 1000L,
                    bountiesWonChips = 0L,
                    currentBountyChips = 0L,
                    knockouts = 0,
                    entryCount = 1,
                    rebuyCount = 0,
                    addonTaken = false,
                    eliminatedBy = emptyList(),
                    eliminatedAtMs = null,
                ),
            ),
            startedAtMs = 1L,
            endedAtMs = 2L,
            isDirector = false,
        )
        val tourneyCsv = formatTournamentResultsCsv(tourney)
        assertTrue(tourneyCsv.contains("1,'+CMD|' /C calc'!A0,Finished,1000"))
    }

    // ---- SEC-23: Tournament WS URL & Sentry scrubbing ----

    @Test
    fun tournamentObserverUrlOmitsTokenQueryParameter() {
        val url = PokerWebSocketClient.toTournamentObserverUrl(
            baseUrl = "https://api.acekicker.app/",
            tournamentId = 42L,
            inviteCode = "ab12cd34",
        )
        assertEquals("wss://api.acekicker.app/ws?tournament_id=42&invite_code=AB12CD34", url)
        assertFalse(url.contains("token="))
        assertFalse(url.contains("eyJ"))

        val urlNoInvite = PokerWebSocketClient.toTournamentObserverUrl(
            baseUrl = "http://127.0.0.1:8443",
            tournamentId = 7L,
        )
        assertEquals("ws://127.0.0.1:8443/ws?tournament_id=7", urlNoInvite)
    }

    @Test
    fun sentryScrubberRedactsUrlsTokensHeadersEventsAndBreadcrumbs() {
        val fakeJwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiI0MiJ9.signature123"
        val rawUrl = "wss://api.acekicker.app/ws?tournament_id=9&token=$fakeJwt&invite_code=ABCD1234#access_token=fragTok"
        val scrubbedUrl = SentryScrubber.scrubUrl(rawUrl)
        assertFalse(scrubbedUrl.contains(fakeJwt))
        assertFalse(scrubbedUrl.contains("ABCD1234"))
        assertFalse(scrubbedUrl.contains("fragTok"))
        assertTrue(scrubbedUrl.contains("tournament_id=9"))
        assertTrue(scrubbedUrl.contains("token=[REDACTED]"))
        assertTrue(scrubbedUrl.contains("invite_code=[REDACTED]"))
        assertTrue(scrubbedUrl.contains("access_token=[REDACTED]"))

        val oauthUrl = "https://api.acekicker.app/v1/auth/facebook/callback?code=oauthCode123&state=csrfState"
        val scrubbedOauth = SentryScrubber.scrubUrl(oauthUrl)
        assertFalse(scrubbedOauth.contains("oauthCode123"))
        assertFalse(scrubbedOauth.contains("csrfState"))
        assertTrue(scrubbedOauth.contains("code=[REDACTED]"))
        assertTrue(scrubbedOauth.contains("state=[REDACTED]"))

        val scrubbedMsg = SentryScrubber.scrubText("HTTP failed Authorization: Bearer $fakeJwt purchase_token=gpTok99")
        assertFalse(scrubbedMsg.contains(fakeJwt))
        assertFalse(scrubbedMsg.contains("gpTok99"))
        assertTrue(scrubbedMsg.contains("Bearer [REDACTED]"))
        assertTrue(scrubbedMsg.contains("purchase_token=[REDACTED]"))
        assertEquals("Invalid token expired", SentryScrubber.scrubText("Invalid token expired"))

        val scrubbedHeaders = SentryScrubber.scrubHeaders(
            mapOf(
                "Authorization" to "Bearer $fakeJwt",
                "Cookie" to "session=abc",
                "X-Admin-Secret" to "topsecret",
                "X-Platform" to "android",
            ),
        )
        assertEquals("[REDACTED]", scrubbedHeaders["Authorization"])
        assertEquals("[REDACTED]", scrubbedHeaders["Cookie"])
        assertEquals("[REDACTED]", scrubbedHeaders["X-Admin-Secret"])
        assertEquals("android", scrubbedHeaders["X-Platform"])

        val breadcrumb = Breadcrumb("GET $rawUrl").apply {
            setData("url", rawUrl)
            setData("authorization", "Bearer $fakeJwt")
            setData("table_id", 77L)
            setData("headers", mapOf("Authorization" to "Bearer $fakeJwt", "Accept" to "application/json"))
        }
        val cleanedCrumb = SentryScrubber.scrubBreadcrumb(breadcrumb)
        assertFalse(cleanedCrumb.message.orEmpty().contains(fakeJwt))
        assertFalse(cleanedCrumb.getData("url").toString().contains(fakeJwt))
        assertEquals("[REDACTED]", cleanedCrumb.getData("authorization"))
        assertEquals(77L, cleanedCrumb.getData("table_id"))
        @Suppress("UNCHECKED_CAST")
        val nestedHeaders = cleanedCrumb.getData("headers") as Map<String, Any?>
        assertEquals("[REDACTED]", nestedHeaders["Authorization"])
        assertEquals("application/json", nestedHeaders["Accept"])

        val event = SentryEvent().apply {
            message = Message().apply {
                formatted = "Auth failed for Bearer $fakeJwt"
                message = "Raw $fakeJwt"
            }
            request = Request().apply {
                url = rawUrl
                queryString = "tournament_id=9&token=$fakeJwt"
                headers = mapOf("Authorization" to "Bearer $fakeJwt", "Content-Type" to "application/json")
                cookies = "sid=secret"
                data = "{\"refresh_token\":\"ref123\"}"
            }
            exceptions = listOf(SentryException().apply { value = "Boom token=$fakeJwt" })
            breadcrumbs = listOf(breadcrumb)
            setExtra("payload_token", "secret-iap-token")
            setExtra("ok_flag", "true")
            user = User().apply {
                id = "anon-42"
                email = "player@example.com"
                ipAddress = "198.51.100.10"
                username = "player"
            }
        }
        val cleanedEvent = SentryScrubber.scrubEvent(event)
        assertFalse(cleanedEvent.message!!.formatted!!.contains(fakeJwt))
        assertFalse(cleanedEvent.message!!.message!!.contains(fakeJwt))
        assertFalse(cleanedEvent.request!!.url!!.contains(fakeJwt))
        assertFalse(cleanedEvent.request!!.queryString!!.contains(fakeJwt))
        assertTrue(cleanedEvent.request!!.queryString!!.contains("tournament_id=9"))
        assertEquals("[REDACTED]", cleanedEvent.request!!.headers!!["Authorization"])
        assertEquals("application/json", cleanedEvent.request!!.headers!!["Content-Type"])
        assertEquals("[REDACTED]", cleanedEvent.request!!.cookies)
        assertFalse(cleanedEvent.request!!.data.toString().contains("ref123"))
        assertFalse(cleanedEvent.exceptions!!.first().value!!.contains(fakeJwt))
        assertEquals("[REDACTED]", cleanedEvent.getExtra("payload_token"))
        assertEquals("true", cleanedEvent.getExtra("ok_flag"))
        assertEquals("anon-42", cleanedEvent.user!!.id)
        assertNull(cleanedEvent.user!!.email)
        assertNull(cleanedEvent.user!!.ipAddress)
        assertNull(cleanedEvent.user!!.username)
    }

    @Test
    fun sentryScrubberRedactsPhoneAndOtpWithoutFalsePositives() {
        val scrubbedData = SentryScrubber.scrubDataMap(
            mapOf(
                "phone" to "+14155552671",
                "phone_number" to "+919876543210",
                "e164" to "+442079460958",
                "otp" to "482910",
                "otp_code" to "112233",
                "verification_code" to "998877",
                "chip_delta" to "+1000000",
            ),
        )
        for (key in listOf("phone", "phone_number", "e164", "otp", "otp_code", "verification_code")) {
            assertEquals("[REDACTED]", scrubbedData[key])
        }
        assertEquals("+1000000", scrubbedData["chip_delta"])

        val raw = "OTP failed for +14155552671 and +919876543210; " +
            "phone_number=+442079460958 otp_code=482910 verification_code=999111 " +
            "email=alice+12345678@example.com sub=alice+919876543210@example.com " +
            "chip_delta=+1000000 large_delta=+10000000"
        val scrubbed = SentryScrubber.scrubText(raw)
        assertFalse("US E.164 leaked: $scrubbed", scrubbed.contains("4155552671"))
        assertFalse("IN E.164 leaked: $scrubbed", scrubbed.contains("9876543210"))
        assertFalse("UK E.164 leaked: $scrubbed", scrubbed.contains("442079460958"))
        assertFalse("otp_code leaked: $scrubbed", scrubbed.contains("482910"))
        assertFalse("verification_code leaked: $scrubbed", scrubbed.contains("999111"))
        assertFalse("subaddressed email leaked: $scrubbed", scrubbed.contains("alice+12345678"))
        assertTrue("chip_delta +1000000 must stay intact: $scrubbed", scrubbed.contains("chip_delta=+1000000"))
        assertTrue("large_delta +10000000 must stay intact: $scrubbed", scrubbed.contains("large_delta=+10000000"))

        val subaddress = SentryScrubber.scrubText("contact alice+12345678@example.com for support")
        assertEquals("contact [REDACTED] for support", subaddress)
    }

    // ---- SEC-22: Play Billing obfuscatedAccountId ----

    @Test
    fun obfuscatedAccountIdIsDeterministicSha256HexAndDistinctPerUser() {
        val idA1 = deriveObfuscatedAccountId(42L)
        val idA2 = deriveObfuscatedAccountId(42L)
        val idB = deriveObfuscatedAccountId(43L)

        assertEquals(idA1, idA2)
        assertNotEquals(idA1, idB)
        assertTrue(idA1.length <= 64)
        assertEquals(64, idA1.length)
        assertTrue(idA1.all { it in '0'..'9' || it in 'a'..'f' })

        val expected = MessageDigest.getInstance("SHA-256")
            .digest("acekicker:user:42".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertEquals(expected, idA1)

        var threw = false
        try {
            deriveObfuscatedAccountId(0L)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("Expected non-positive userId to be rejected", threw)
    }

    // ---- SEC-27: Notification intent nonce & HTTPS deep-link host allowlist ----

    @Test
    fun notificationIntentNonceAcceptsOnlyExactMatch() {
        val nonce = ClubPokerPushManager.internalIntentNonce()
        assertTrue(nonce.isNotBlank())
        assertTrue(ClubPokerPushManager.isTrustedNotificationIntent(nonce))
        assertFalse(ClubPokerPushManager.isTrustedNotificationIntent(null))
        assertFalse(ClubPokerPushManager.isTrustedNotificationIntent(""))
        assertFalse(ClubPokerPushManager.isTrustedNotificationIntent("spoofed-nonce"))
        assertFalse(ClubPokerPushManager.isTrustedNotificationIntent(nonce + "x"))
        assertFalse(ClubPokerPushManager.isTrustedNotificationIntent("abc", expectedNonce = ""))

        val persistedCandidate = ClubPokerPushManager.generateInternalIntentNonce()
        val otherCandidate = ClubPokerPushManager.generateInternalIntentNonce()
        assertEquals(32, persistedCandidate.length)
        assertTrue(persistedCandidate.all { it in '0'..'9' || it in 'a'..'f' })
        assertTrue(persistedCandidate != otherCandidate)
        assertTrue(ClubPokerPushManager.isTrustedNotificationIntent(persistedCandidate, expectedNonce = persistedCandidate))
        assertFalse(ClubPokerPushManager.isTrustedNotificationIntent(otherCandidate, expectedNonce = persistedCandidate))
    }

    @Test
    fun deepLinkExtractorsEnforceHostAndSchemeAllowlist() {
        // Production allowlisted hosts & custom schemes
        assertEquals("ABCD2345", extractClubInviteCode("https://acekicker.app/join/abcd2345", allowStaging = false, allowLocalHttp = false))
        assertEquals("ABCD2345", extractClubInviteCode("https://api.acekicker.app/join/abcd2345", allowStaging = false, allowLocalHttp = false))
        assertEquals("ABCD2345", extractClubInviteCode("acekicker://join/abcd2345?src=share", allowStaging = false, allowLocalHttp = false))
        assertEquals("ABCD2345", extractClubInviteCode("clubpoker://join/abcd2345", allowStaging = false, allowLocalHttp = false))

        assertEquals("hand_slug-1", extractSharedHandSlug("https://acekicker.app/h/hand_slug-1", allowStaging = false, allowLocalHttp = false))
        assertEquals("hand_slug-1", extractSharedHandSlug("https://api.acekicker.app/h/hand_slug-1", allowStaging = false, allowLocalHttp = false))
        assertEquals("hand_slug-1", extractSharedHandSlug("acekicker://h/hand_slug-1", allowStaging = false, allowLocalHttp = false))
        assertEquals(77L, extractSharedHandId("https://acekicker.app/h/77", allowStaging = false, allowLocalHttp = false))

        assertEquals("TOURNY88", extractTournamentInviteCode("https://acekicker.app/tourney/tourny88", allowStaging = false, allowLocalHttp = false))
        assertEquals("TOURNY88", extractTournamentInviteCode("https://api.acekicker.app/tourney/tourny88", allowStaging = false, allowLocalHttp = false))
        assertEquals("TOURNY88", extractTournamentInviteCode("acekicker://tourney/tourny88", allowStaging = false, allowLocalHttp = false))

        assertEquals("ROOM99", extractTableRoomCode("https://acekicker.app/t/room99", allowStaging = false, allowLocalHttp = false))
        assertEquals("ROOM99", extractTableRoomCode("https://api.acekicker.app/t/room99", allowStaging = false, allowLocalHttp = false))
        assertEquals("ROOM99", extractTableRoomCode("acekicker://table/room99", allowStaging = false, allowLocalHttp = false))

        // Reject untrusted / spoofed / downgraded hosts & bypass attempts
        val badHosts = listOf(
            "https://evil.com",
            "https://acekicker.app.evil.com",
            "https://evil.acekicker.app",
            "https://acekicker.app.",
            "https://acekicker.app@evil.com",
            "https://acekicker.app\\@evil.com",
            "http://acekicker.app",
            "https://acekicker.app:8443",
            "javascript://acekicker.app",
        )
        for (base in badHosts) {
            assertNull("Should reject club invite $base", extractClubInviteCode("$base/join/ABCD2345", allowStaging = false, allowLocalHttp = false))
            assertNull("Should reject hand slug $base", extractSharedHandSlug("$base/h/abc123", allowStaging = false, allowLocalHttp = false))
            assertNull("Should reject hand id $base", extractSharedHandId("$base/h/42", allowStaging = false, allowLocalHttp = false))
            assertNull("Should reject tourney $base", extractTournamentInviteCode("$base/tourney/TOURNY88", allowStaging = false, allowLocalHttp = false))
            assertNull("Should reject table $base", extractTableRoomCode("$base/t/ROOM99", allowStaging = false, allowLocalHttp = false))
        }

        // Staging and loopback HTTP gated strictly by build-config flags
        assertNull(extractClubInviteCode("https://staging.acekicker.app/join/ABCD2345", allowStaging = false, allowLocalHttp = false))
        assertEquals("ABCD2345", extractClubInviteCode("https://staging.acekicker.app/join/ABCD2345", allowStaging = true, allowLocalHttp = false))
        assertNull(extractTableRoomCode("http://127.0.0.1:8443/t/ROOM99", allowStaging = false, allowLocalHttp = false))
        assertEquals("ROOM99", extractTableRoomCode("http://127.0.0.1:8443/t/ROOM99", allowStaging = false, allowLocalHttp = true))
    }

    // ---- P1 #11: Sentry Remote Config tags ----

    @Test
    fun sentryRemoteConfigTagsIncludeAllFiveFlagsForMixedStates() {
        val mixedA = RemoteConfig(
            tournaments = RemoteTournamentsConfig(enabled = true),
            stats = RemoteStatsConfig(enabled = false, opponentHudEnabled = true),
            quickSeat = RemoteQuickSeatConfig(enabled = false),
            maintenance = MaintenanceConfig(enabled = true),
        )
        assertEquals(
            mapOf(
                "rc_tournaments" to "true",
                "rc_stats" to "false",
                "rc_opponent_hud" to "true",
                "rc_quick_seat" to "false",
                "rc_maintenance" to "true",
            ),
            SentryScrubber.remoteConfigTags(mixedA),
        )

        val mixedB = RemoteConfig(
            tournaments = RemoteTournamentsConfig(enabled = false),
            stats = RemoteStatsConfig(enabled = true, opponentHudEnabled = false),
            quickSeat = RemoteQuickSeatConfig(enabled = true),
            maintenance = MaintenanceConfig(enabled = false),
        )
        assertEquals(
            mapOf(
                "rc_tournaments" to "false",
                "rc_stats" to "true",
                "rc_opponent_hud" to "false",
                "rc_quick_seat" to "true",
                "rc_maintenance" to "false",
            ),
            SentryScrubber.remoteConfigTags(mixedB),
        )

        // Ensure tagRemoteConfig never throws when Sentry SDK is uninitialized in unit tests
        SentryScrubber.tagRemoteConfig(mixedA)
    }

    // ---- SEC-27 Wave 2: Screen privacy toggle & X-Device-Id ----

    @Test
    fun tableScreenPrivacyDefaultsFalseAndRoundTrips() {
        val prefs = SecurityTestSharedPreferences()
        val store = UserPreferencesStore(prefs)

        assertFalse(store.loadDisplayPrefs().tableScreenPrivacy)
        assertFalse(prefs.contains(UserPreferencesStore.KEY_TABLE_SCREEN_PRIVACY))

        store.setTableScreenPrivacy(true)
        assertTrue(store.loadDisplayPrefs().tableScreenPrivacy)
        assertTrue(prefs.getBoolean(UserPreferencesStore.KEY_TABLE_SCREEN_PRIVACY, false))

        store.setTableScreenPrivacy(false)
        assertFalse(store.loadDisplayPrefs().tableScreenPrivacy)
    }

    @Test
    fun sessionStoreDeviceIdIsLowercaseUuidV4AndRotatesOnClear() {
        val prefs = SecurityTestSharedPreferences()
        val store = SessionStore(prefs)

        val first = store.deviceId()
        assertTrue(SessionStore.isValidUuidV4(first))
        assertEquals(first.lowercase(java.util.Locale.ROOT), first)
        assertEquals(first, store.deviceId())

        // Normal auth clear keeps install device ID stable
        store.clearAuth()
        assertEquals(first, store.deviceId())

        // Re-opening store reads the same persisted ID
        val reloaded = SessionStore(prefs)
        assertEquals(first, reloaded.deviceId())

        // Account deletion rotation replaces it with a new valid lowercase UUIDv4
        val rotated = store.clearAndRotateDeviceId()
        assertTrue(SessionStore.isValidUuidV4(rotated))
        assertEquals(rotated.lowercase(java.util.Locale.ROOT), rotated)
        assertNotEquals(first, rotated)
        assertEquals(rotated, store.deviceId())
        assertEquals(rotated, SessionStore(prefs).deviceId())

        // PokerApiClient helper returns the lowercased value
        PokerApiClient.configureDeviceIdProvider { rotated.uppercase(java.util.Locale.ROOT) }
        try {
            assertEquals(rotated, PokerApiClient.currentDeviceId())
        } finally {
            PokerApiClient.configureDeviceIdProvider(null)
        }
    }

    private class SecurityTestSharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = HashMap(data)
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
            @Suppress("UNCHECKED_CAST")
            return (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        }
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String, value: String?) = apply { if (value == null) removals.add(key) else pending[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?) = apply { if (values == null) removals.add(key) else pending[key] = HashSet(values) }
            override fun putInt(key: String, value: Int) = apply { pending[key] = value }
            override fun putLong(key: String, value: Long) = apply { pending[key] = value }
            override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
            override fun remove(key: String) = apply { removals.add(key); pending.remove(key) }
            override fun clear() = apply { clearAll = true; pending.clear(); removals.clear() }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) data.clear()
                removals.forEach { data.remove(it) }
                data.putAll(pending)
            }
        }
    }
}
