package com.example.clubpoker

import android.content.SharedPreferences
import com.example.clubpoker.data.ActiveTableSession
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.CreateTableParams
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.PokerWebSocketClient
import com.example.clubpoker.data.RecentTableEntry
import com.example.clubpoker.data.SessionStore
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.WsConnectionState
import com.example.clubpoker.data.parseClubLedgerCsv
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.SessionNotice
import com.example.clubpoker.ui.lobby.sanitizeDisplayTableName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList

class ApiAndWsContractTest {

    @Test
    fun normalizeAndValidateServerUrlHandlesLocalAndRemoteHosts() {
        val api = PokerApiClient()

        assertEquals(
            "http://127.0.0.1:8443",
            api.normalizeAndValidateServerUrl("  http://127.0.0.1:8443/  ").getOrThrow(),
        )
        assertEquals(
            "http://localhost:8443",
            api.normalizeAndValidateServerUrl("HTTP://LOCALHOST:8443///").getOrThrow(),
        )
        assertEquals(
            "http://10.0.2.2:8443",
            api.normalizeAndValidateServerUrl("http://10.0.2.2:8443").getOrThrow(),
        )
        assertEquals(
            "http://127.0.0.1:8443",
            api.normalizeAndValidateServerUrl("127.0.0.1:8443").getOrThrow(),
        )
        assertEquals(
            "http://192.168.1.169:8443",
            api.normalizeAndValidateServerUrl("http://192.168.1.169:8443/").getOrThrow(),
        )
        assertEquals(
            "http://shekhars-macbook-air.local:8443",
            api.normalizeAndValidateServerUrl("http://Shekhars-MacBook-Air.local:8443").getOrThrow(),
        )
        assertEquals(
            "https://api.acekicker.app",
            api.normalizeAndValidateServerUrl("https://api.acekicker.app/").getOrThrow(),
        )
        assertEquals(
            "https://api.acekicker.app",
            api.normalizeAndValidateServerUrl("http://api.acekicker.app").getOrThrow(),
        )
        assertEquals(
            "https://api.acekicker.app",
            api.normalizeAndValidateServerUrl("http://api.acekicker.app:80/").getOrThrow(),
        )
        assertEquals(
            "https://api.acekicker.app",
            api.normalizeAndValidateServerUrl("api.acekicker.app").getOrThrow(),
        )

        assertTrue(api.normalizeAndValidateServerUrl("").isFailure)
        assertTrue(api.normalizeAndValidateServerUrl("   ").isFailure)
        assertTrue(api.normalizeAndValidateServerUrl("ftp://api.acekicker.app").isFailure)
        assertTrue(api.normalizeAndValidateServerUrl("ws://127.0.0.1:8443").isFailure)
        assertTrue(api.normalizeAndValidateServerUrl("https://").isFailure)
        assertTrue(api.normalizeAndValidateServerUrl("https://example.com?a=1").isFailure)
        assertTrue(api.normalizeAndValidateServerUrl("https://user:pass@example.com").isFailure)
    }

    @Test
    fun parseClubLedgerCsvParsesValidRowsAndHandlesEmptyAndMalformed() {
        val empty = parseClubLedgerCsv("")
        assertTrue(empty.rows.isEmpty())
        assertNull(empty.clubId)

        val headerOnly = parseClubLedgerCsv(
            "Record Type,Club ID,Period ID,Period Status,User ID,Sessions Attended,Hands Played,Chips In,Chips Out,Manual Adjustments,Net Delta\n",
        )
        assertTrue(headerOnly.rows.isEmpty())
        assertNull(headerOnly.periodId)

        val csv = """
            Record Type,Club ID,Period ID,Period Status,User ID,Sessions Attended,Hands Played,Chips In,Chips Out,Manual Adjustments,Net Delta
            "Club Ledger",42,7,Active,101,3,54,2000,4500,+100,+2600
            Club Ledger,42,7,Active,102,2,40,1500,300,0,-1200
            bad,row,with,few,cols
            Club Ledger,not_num,7,Active,103,1,10,100,100,0,0
        """.trimIndent()

        val parsed = parseClubLedgerCsv(csv)
        assertEquals(42L, parsed.clubId)
        assertEquals(7L, parsed.periodId)
        assertEquals("Active", parsed.periodStatus)
        assertEquals(2, parsed.rows.size)

        assertEquals("Club Ledger", parsed.rows[0].recordType)
        assertEquals(101L, parsed.rows[0].userId)
        assertEquals(3, parsed.rows[0].sessionsAttended)
        assertEquals(54L, parsed.rows[0].handsPlayed)
        assertEquals(2000L, parsed.rows[0].chipsIn)
        assertEquals(4500L, parsed.rows[0].chipsOut)
        assertEquals(100L, parsed.rows[0].manualAdjustments)
        assertEquals(2600L, parsed.rows[0].netDelta)

        assertEquals(102L, parsed.rows[1].userId)
        assertEquals(-1200L, parsed.rows[1].netDelta)
    }

    @Test
    fun sessionStorePersistsClubsRecentTablesAndServerUrl() {
        val store = SessionStore(InMemorySharedPreferences())
        val initialSession = UserSession(
            serverUrl = "http://127.0.0.1:8443",
            accessToken = "jwt-1",
            userId = 77L,
            displayName = "Alice",
            ageVerified = false,
        )
        store.save(initialSession)
        store.markAgeVerified()
        store.saveServerUrl("https://api.acekicker.app/")

        val loaded = store.load()
        assertEquals("https://api.acekicker.app", loaded.serverUrl)
        assertEquals("jwt-1", loaded.accessToken)
        assertEquals(77L, loaded.userId)
        assertTrue(loaded.ageVerified)

        val club1 = ClubSummary(clubId = 10L, name = "Home Game", ownerId = 77L, role = "Owner", nickname = "Alice")
        val club2 = ClubSummary(clubId = 20L, name = "Friday Club", ownerId = 88L, role = "Member", nickname = "Al")
        store.addSavedClub(club1)
        store.addSavedClub(club2)
        store.addSavedClub(club1.copy(name = "Home Game Updated"))

        val clubs = store.savedClubs()
        assertEquals(2, clubs.size)
        assertEquals(10L, clubs[0].clubId)
        assertEquals("Home Game Updated", clubs[0].name)
        assertEquals(20L, clubs[1].clubId)

        store.addRecentTableId("123", "Friday NLH")
        store.addRecentTableId("ABC123", "Home PLO4")
        store.addRecentTableId("123", "Friday NLH 2")
        store.addRecentTableId("   ", "Ignored")

        val recent = store.recentTableIds()
        assertEquals(
            listOf(
                RecentTableEntry("123", "Friday NLH 2"),
                RecentTableEntry("ABC123", "Home PLO4"),
            ),
            recent,
        )

        store.clearAuth()
        assertFalse(store.load().isSignedIn)
        assertEquals("https://api.acekicker.app", store.load().serverUrl)
        assertTrue(store.savedClubs().isEmpty())
    }

    @Test
    fun pokerApiClientCallsAllEndpointsWithExpectedContracts() = runBlocking {
        val recorded = CopyOnWriteArrayList<RecordedHttpRequest>()
        val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

        val server = LoopbackHttpStub { req ->
            recorded += req
            when {
                req.method == "POST" && req.path == "/v1/auth/dev" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"access_token":"tok-1","user_id":5,"display_name":"Alice","age_verified_18_plus":true,"is_new_user":true}""".toByteArray(),
                    )
                req.method == "POST" && req.path == "/v1/clubs" ->
                    StubHttpResponse(201, "application/json", """{"club_id":99,"name":"Sharks"}""".toByteArray())
                req.method == "GET" && req.path == "/v1/clubs" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"clubs":[{"club_id":99,"name":"Sharks","owner_id":5,"role":"Owner","nickname":"Alice"}]}""".toByteArray(),
                    )
                req.method == "POST" && req.path == "/v1/clubs/99/join" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"club_id":99,"name":"Sharks","owner_id":5,"role":"Member","nickname":"Bob"}""".toByteArray(),
                    )
                req.method == "POST" && req.path == "/v1/tables/club" ->
                    StubHttpResponse(201, "application/json", """{"table_id":501,"club_id":99}""".toByteArray())
                req.method == "POST" && req.path == "/v1/tables/standalone" ->
                    StubHttpResponse(201, "application/json", """{"table_id":502,"room_code":"XYZ789"}""".toByteArray())
                req.method == "GET" && req.path == "/v1/tables/active" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"tables":[{"table_id":501,"room_code":null,"club_id":99,"table_name":"Club PLO","variant":"Plo4","small_blind":25,"big_blind":50,"min_buyin":1000,"max_buyin":5000,"max_seats":6,"seated_players":2}]}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/tables/501" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"table_id":501,"club_id":99,"owner_id":5,"room_code":null,"table_name":"Club PLO","variant":"Plo4","max_seats":6,"small_blind":25,"big_blind":50,"min_buyin":1000,"max_buyin":5000,"phase":"Playing","hand_id":88,"street":"Flop","pot_total":300,"seated_players":2}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/tables/501/hands" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"hands":[{"hand_id":88,"timestamp_ms":1700000000000,"total_pot":300,"viewer_net_delta":150,"went_to_showdown":true,"has_rabbit_hunt":false,"bookmarked":true}]}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/hands/88/replay" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"hand_id":88,"table_id":501,"variant":"Nlh","small_blind":10,"big_blind":20,"total_pot":300,"bookmarked":true,"board_a":[0,1,2,3,4],"board_b":null,"rabbit_hunt_cards":[5],"participants":[{"seat":0,"user_id":5,"display_name":"Alice","starting_stack":1000,"ending_stack":1150,"net_delta":150,"hole_cards":[51,38],"revealed_mask":3},{"seat":1,"user_id":null,"display_name":"Anon","starting_stack":1000,"ending_stack":850,"net_delta":-150,"hole_cards":[null,null],"revealed_mask":0}],"anonymized":false,"text_summary":"Hand #88 summary"}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/hands/bookmarks" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"hands":[{"hand_id":88,"table_id":501,"club_id":99,"table_name":"Club PLO","club_name":"Sharks","timestamp_ms":1700000000000,"total_pot":300,"viewer_net_delta":150,"went_to_showdown":true,"has_rabbit_hunt":false,"bookmarked":true}],"limit":50}""".toByteArray(),
                    )
                req.method == "POST" && req.path == "/v1/hands/88/bookmark" ->
                    StubHttpResponse(200, "application/json", """{"hand_id":88,"bookmarked":true}""".toByteArray())
                req.method == "DELETE" && req.path == "/v1/hands/88/bookmark" ->
                    StubHttpResponse(200, "application/json", """{"hand_id":88,"bookmarked":false}""".toByteArray())
                req.method == "POST" && req.path == "/v1/hands/88/share" ->
                    StubHttpResponse(201, "application/json", """{"slug":"abc123","path":"/h/abc123"}""".toByteArray())
                req.method == "GET" && req.path == "/v1/billing/wallet" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"owner_id":5,"balance_centi_credits":25000,"starter_grant_claimed":true,"active_tables":["501"]}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/billing/runway" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"owner_id":5,"balance_centi_credits":25000,"total_hourly_burn":500,"remaining_seconds":180000,"remaining_minutes":3000,"warning":"None"}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/clubs/99/ledger.csv" ->
                    StubHttpResponse(
                        200,
                        "text/csv; charset=utf-8",
                        "Record Type,Club ID,Period ID,Period Status,User ID,Sessions Attended,Hands Played,Chips In,Chips Out,Manual Adjustments,Net Delta\nClub Ledger,99,1,Active,5,1,12,1000,1500,0,+500\n".toByteArray(),
                    )
                req.method == "GET" && req.path == "/clubs/99/ledger.png" ->
                    StubHttpResponse(200, "image/png", pngBytes)
                req.method == "POST" && req.path == "/v1/compliance/grievances" ->
                    StubHttpResponse(201, "application/json", """{"ticket_id":777}""".toByteArray())
                req.method == "GET" && req.path == "/v1/tables/404" ->
                    StubHttpResponse(404, "application/json", """{"error":"not_found","message":"table not found"}""".toByteArray())
                else ->
                    StubHttpResponse(404, "application/json", """{"error":"not_found","message":"unhandled"}""".toByteArray())
            }
        }

        try {
            val base = server.baseUrl
            val api = PokerApiClient()
            val tok = "my-jwt"

            val auth = api.devSignIn(base, "Alice").getOrThrow()
            assertEquals("tok-1", auth.accessToken)
            assertEquals(5L, auth.userId)

            val createdClub = api.createClub(base, tok, 99L, "Sharks", "Alice").getOrThrow()
            assertEquals(99L, createdClub.clubId)

            val clubs = api.listClubs(base, tok).getOrThrow()
            assertEquals(1, clubs.size)
            assertEquals("Owner", clubs[0].role)

            val joined = api.joinClub(base, tok, 99L, "Bob").getOrThrow()
            assertEquals("Member", joined.role)

            val clubTable = api.createClubTable(
                serverUrl = base,
                token = tok,
                clubId = 99L,
                tableName = "Club PLO",
                variant = GameVariant.PLO4,
                maxSeats = 6,
                smallBlind = 25L,
                bigBlind = 50L,
                minBuyin = 1000L,
                maxBuyin = 5000L,
                allowRunItTwice = true,
                allowRabbitHunt = true,
                proTier = true,
            ).getOrThrow()
            assertEquals(501L, clubTable.tableId)
            assertEquals(99L, clubTable.clubId)

            val standalone = api.createStandaloneTable(base, tok, CreateTableParams("Friends")).getOrThrow()
            assertEquals("XYZ789", standalone.roomCode)

            val active = api.listActiveTables(base, tok).getOrThrow()
            assertEquals(1, active.size)
            assertEquals(99L, active[0].clubId)
            assertNull(active[0].roomCode)

            val detail = api.getTableView(base, tok, "501").getOrThrow()
            assertEquals(5L, detail.ownerId)
            assertEquals(99L, detail.clubId)
            assertEquals(88L, detail.handId)
            assertEquals(300L, detail.potTotal)

            val handsNoCursor = api.listTableHands(base, tok, "501").getOrThrow()
            assertEquals(1, handsNoCursor.size)
            assertEquals(150L, handsNoCursor[0].viewerNetDelta)

            api.listTableHands(base, tok, "501", cursor = 88L).getOrThrow()
            val cursorReq = recorded.last { it.path == "/v1/tables/501/hands" }
            assertEquals("cursor=88", cursorReq.query)

            val replay = api.getHandReplay(base, tok, 88L).getOrThrow()
            assertEquals(501L, replay.tableId)
            assertEquals(listOf(0, 1, 2, 3, 4), replay.boardA)
            assertNull(replay.boardB)
            assertEquals(listOf(5), replay.rabbitHuntCards)
            assertEquals(2, replay.participants.size)
            assertEquals(listOf(51, 38), replay.participants[0].holeCards)
            assertEquals(listOf(null, null), replay.participants[1].holeCards)
            assertTrue(replay.bookmarked)

            val savedHands = api.listBookmarkedHands(base, tok).getOrThrow()
            assertEquals(50, savedHands.limit)
            assertEquals(1, savedHands.hands.size)
            assertEquals(501L, savedHands.hands[0].tableId)
            assertEquals(99L, savedHands.hands[0].clubId)
            assertEquals("Club PLO", savedHands.hands[0].tableName)
            assertEquals("Sharks", savedHands.hands[0].clubName)
            assertTrue(savedHands.hands[0].bookmarked)
            assertTrue(api.bookmarkHand(base, tok, 88L).getOrThrow())
            assertFalse(api.unbookmarkHand(base, tok, 88L).getOrThrow())

            val share = api.shareHand(base, tok, 88L, anonymizeNames = true, showSharerHoleCards = false).getOrThrow()
            assertEquals("abc123", share.slug)
            assertEquals("/h/abc123", share.path)

            val wallet = api.getWallet(base, tok).getOrThrow()
            assertEquals(25000L, wallet.balanceCentiCredits)
            assertTrue(wallet.starterGrantClaimed)
            assertEquals(listOf("501"), wallet.activeTables)

            val runway = api.getRunway(base, tok).getOrThrow()
            assertEquals(500L, runway.totalHourlyBurn)
            assertEquals("None", runway.warning)

            val csv = api.getClubLedgerCsv(base, tok, 99L, periodId = null).getOrThrow()
            assertEquals(1, parseClubLedgerCsv(csv).rows.size)
            val csvReqNoPeriod = recorded.last { it.path == "/clubs/99/ledger.csv" }
            assertNull(csvReqNoPeriod.query)
            assertEquals("Bearer my-jwt", csvReqNoPeriod.authorization)

            api.getClubLedgerCsv(base, tok, 99L, periodId = 3L).getOrThrow()
            val csvReqWithPeriod = recorded.last { it.path == "/clubs/99/ledger.csv" }
            assertEquals("period_id=3", csvReqWithPeriod.query)

            val png = api.getClubLedgerPng(base, tok, 99L, periodId = null).getOrThrow()
            assertArrayEquals(pngBytes, png)
            val pngReq = recorded.last { it.path == "/clubs/99/ledger.png" }
            assertNull(pngReq.query)
            assertEquals("Bearer my-jwt", pngReq.authorization)

            val grievance = api.submitGrievance(base, tok, "Gameplay", "Seat bug", "Details").getOrThrow()
            assertEquals(777L, grievance.ticketId)

            val errRes = api.getTableView(base, tok, "404")
            assertTrue(errRes.isFailure)
            val errMsg = errRes.exceptionOrNull()?.message.orEmpty()
            assertTrue("Expected readable error message, got: $errMsg", errMsg.contains("404") && errMsg.contains("table not found"))
        } finally {
            server.close()
        }
    }

    @Test
    fun billingCatalogRedeemPurchaseReceiptsAndHistoryContracts() = runBlocking {
        val recorded = CopyOnWriteArrayList<RecordedHttpRequest>()
        val server = LoopbackHttpStub { req ->
            recorded += req
            when {
                req.method == "GET" && req.path == "/v1/billing/catalog" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """
                        {
                          "hourly_rate_centi_credits": 100,
                          "tick_cost_centi_credits": 25,
                          "tick_duration_secs": 900,
                          "starter_grant_centi_credits": 400,
                          "preflight_min_centi_credits": 100,
                          "beta_purchase_enabled": true,
                          "packs": [
                            {
                              "sku": "pack_starter_10",
                              "title": "Starter Pack",
                              "subtitle": "10 hosting hours at 1 cr/hr",
                              "centi_credits": 1000,
                              "credits": 10,
                              "estimated_hours": 10,
                              "display_price": "$4.99",
                              "currency": "USD",
                              "badge": null
                            },
                            {
                              "sku": "pack_regular_45",
                              "title": "Regular Pack",
                              "subtitle": "45 hosting hours at 1 cr/hr",
                              "centi_credits": 4500,
                              "credits": 45,
                              "estimated_hours": 45,
                              "display_price": "$14.99",
                              "currency": "USD",
                              "badge": "Popular"
                            }
                          ]
                        }
                        """.trimIndent().toByteArray(),
                    )
                req.method == "POST" && req.path == "/v1/billing/redeem" -> {
                    val bodyObj = MiniJson.parseObject(req.body)
                    when (bodyObj["code"]) {
                        "FRIENDS50" -> StubHttpResponse(
                            200,
                            "application/json",
                            """{"owner_id":5,"code":"FRIENDS50","credited_centi_credits":5000,"new_balance_centi_credits":5400}""".toByteArray(),
                        )
                        "USED" -> StubHttpResponse(
                            409,
                            "application/json",
                            """{"error":"promo_already_redeemed","message":"already redeemed"}""".toByteArray(),
                        )
                        else -> StubHttpResponse(
                            404,
                            "application/json",
                            """{"error":"promo_not_found","message":"unknown code"}""".toByteArray(),
                        )
                    }
                }
                req.method == "POST" && req.path == "/v1/billing/purchase" -> {
                    val bodyObj = MiniJson.parseObject(req.body)
                    val idemp = bodyObj["idempotency_key"]?.toString().orEmpty()
                    val already = idemp == "idem-replay"
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"owner_id":5,"provider":"beta_sandbox","product_sku":"${bodyObj["product_sku"]}","external_tx_id":"$idemp","credited_centi_credits":${if (already) 0 else 1000},"new_balance_centi_credits":6400,"already_processed":$already}""".toByteArray(),
                    )
                }
                req.method == "POST" && req.path == "/v1/billing/receipts" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"owner_id":5,"provider":"google_play","product_sku":"pack_regular_45","external_tx_id":"GPA.3312-4455-6677","credited_centi_credits":4500,"new_balance_centi_credits":10900,"already_processed":false}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/billing/history" -> {
                    if (req.query?.contains("before_entry_id=17") == true) {
                        StubHttpResponse(
                            200,
                            "application/json",
                            """{"owner_id":5,"balance_centi_credits":1400,"entries":[{"entry_id":16,"delta_centi_credits":400,"balance_after_centi_credits":400,"kind":"starter_grant","reason":"Starter credit grant","table_id":null,"created_at_secs":1765460000}],"next_cursor":null,"has_more":false}""".toByteArray(),
                        )
                    } else {
                        StubHttpResponse(
                            200,
                            "application/json",
                            """{"owner_id":5,"balance_centi_credits":1400,"entries":[{"entry_id":18,"delta_centi_credits":-25,"balance_after_centi_credits":1375,"kind":"table_tick","reason":"15-min table runtime tick","table_id":"1796931133605","created_at_secs":1765469700},{"entry_id":17,"delta_centi_credits":1000,"balance_after_centi_credits":1400,"kind":"pack_purchase","reason":"Credit pack purchase (pack_starter_10)","table_id":null,"created_at_secs":1765468800}],"next_cursor":17,"has_more":true}""".toByteArray(),
                        )
                    }
                }
                else -> StubHttpResponse(404, "application/json", """{"error":"not_found"}""".toByteArray())
            }
        }

        try {
            val base = server.baseUrl
            val api = PokerApiClient()
            val tok = "billing-jwt"

            val catalog = api.getBillingCatalog(base, tok).getOrThrow()
            assertEquals(100L, catalog.hourlyRateCentiCredits)
            assertEquals(25L, catalog.tickCostCentiCredits)
            assertEquals(900L, catalog.tickDurationSecs)
            assertEquals(400L, catalog.starterGrantCentiCredits)
            assertEquals(100L, catalog.preflightMinCentiCredits)
            assertTrue(catalog.betaPurchaseEnabled)
            assertEquals(2, catalog.packs.size)
            assertEquals("pack_starter_10", catalog.packs[0].sku)
            assertNull(catalog.packs[0].badge)
            assertEquals("Popular", catalog.packs[1].badge)
            assertEquals(45L, catalog.packs[1].estimatedHours)
            assertEquals("Bearer billing-jwt", recorded.last { it.path == "/v1/billing/catalog" }.authorization)

            // Promo code is trimmed & uppercased before POST
            val promo = api.redeemPromoCode(base, tok, "  friends50 ").getOrThrow()
            assertEquals("FRIENDS50", promo.code)
            assertEquals(5000L, promo.creditedCentiCredits)
            assertEquals(5400L, promo.newBalanceCentiCredits)
            val promoReq = recorded.last { it.path == "/v1/billing/redeem" }
            assertEquals("FRIENDS50", MiniJson.parseObject(promoReq.body)["code"])

            val promoConflict = api.redeemPromoCode(base, tok, "used")
            assertTrue(promoConflict.isFailure)
            assertTrue(promoConflict.exceptionOrNull()?.message.orEmpty().contains("promo_already_redeemed"))

            // Purchase credit pack & replay idempotency
            val purchase = api.purchaseCreditPack(base, tok, "pack_starter_10", "idem-123").getOrThrow()
            assertEquals("beta_sandbox", purchase.provider)
            assertEquals("pack_starter_10", purchase.productSku)
            assertEquals("idem-123", purchase.externalTxId)
            assertEquals(1000L, purchase.creditedCentiCredits)
            assertFalse(purchase.alreadyProcessed)
            val purchaseReqJson = MiniJson.parseObject(recorded.last { it.path == "/v1/billing/purchase" }.body)
            assertEquals("pack_starter_10", purchaseReqJson["product_sku"])
            assertEquals("idem-123", purchaseReqJson["idempotency_key"])
            assertEquals("beta_sandbox", purchaseReqJson["provider"])

            val replayPurchase = api.purchaseCreditPack(base, tok, "pack_starter_10", "idem-replay").getOrThrow()
            assertTrue(replayPurchase.alreadyProcessed)
            assertEquals(0L, replayPurchase.creditedCentiCredits)

            // IAP receipt submission
            val receipt = api.submitIapReceipt(
                serverUrl = base,
                token = tok,
                provider = "google_play",
                externalTxId = "GPA.3312-4455-6677",
                productSku = "pack_regular_45",
                payloadToken = "opaque-token",
            ).getOrThrow()
            assertEquals("google_play", receipt.provider)
            assertEquals(4500L, receipt.creditedCentiCredits)
            val receiptReqJson = MiniJson.parseObject(recorded.last { it.path == "/v1/billing/receipts" }.body)
            assertEquals("google_play", receiptReqJson["provider"])
            assertEquals("GPA.3312-4455-6677", receiptReqJson["external_tx_id"])
            assertEquals("pack_regular_45", receiptReqJson["product_sku"])
            assertEquals("opaque-token", receiptReqJson["payload_token"])
            assertNotNull(receiptReqJson["issued_at_secs"])

            // History page 1 with filter + page 2 cursor pagination
            val page1 = api.getBillingHistory(base, tok, limit = 30, beforeEntryId = null, kind = "all").getOrThrow()
            assertEquals(2, page1.entries.size)
            assertEquals(-25L, page1.entries[0].deltaCentiCredits)
            assertEquals("1796931133605", page1.entries[0].tableId)
            assertNull(page1.entries[1].tableId)
            assertEquals(17L, page1.nextCursor)
            assertTrue(page1.hasMore)
            val h1Query = recorded.last { it.path == "/v1/billing/history" }.query.orEmpty()
            assertTrue(h1Query.contains("limit=30"))
            assertTrue(h1Query.contains("kind=all"))
            assertFalse(h1Query.contains("before_entry_id"))

            val page2 = api.getBillingHistory(base, tok, limit = 15, beforeEntryId = 17L, kind = "credits").getOrThrow()
            assertEquals(1, page2.entries.size)
            assertEquals(16L, page2.entries[0].entryId)
            assertEquals("starter_grant", page2.entries[0].kind)
            assertFalse(page2.hasMore)
            assertNull(page2.nextCursor)
            val h2Query = recorded.last { it.path == "/v1/billing/history" }.query.orEmpty()
            assertTrue(h2Query.contains("limit=15"))
            assertTrue(h2Query.contains("before_entry_id=17"))
            assertTrue(h2Query.contains("kind=credits"))
        } finally {
            server.close()
        }
    }

    @Test
    fun webSocketClientUrlNormalizationAndDisconnectedAction() {
        assertEquals(
            "ws://127.0.0.1:8443/ws?table_id=ROOM01",
            PokerWebSocketClient.toWebSocketUrl("HTTP://127.0.0.1:8443/", "ROOM01"),
        )
        assertEquals(
            "wss://api.acekicker.app/ws?table_id=42",
            PokerWebSocketClient.toWebSocketUrl("HTTPS://api.acekicker.app/", "42"),
        )

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val ws = PokerWebSocketClient(scope)
            val msgId = ws.sendPlayerAction(handId = 1L, turnToken = 1L, kind = ActionKind.CHECK)
            assertNull(msgId)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun webSocketResyncAndTakeoverHandling() = runBlocking {
        val receivedFrames = CopyOnWriteArrayList<ByteArray>()
        val wsStub = LoopbackWebSocketStub(onClientFrame = { receivedFrames += it })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val client = PokerWebSocketClient(scope)
        val envChannel = Channel<com.example.clubpoker.proto.ServerEnvelope>(Channel.UNLIMITED)
        val collectorJob = scope.launch {
            client.envelopes.collect { envChannel.trySend(it) }
        }

        try {
            // Give collector coroutine a moment to subscribe to SharedFlow
            delay(50L)
            client.connect(wsStub.baseUrl, "77", "jwt-abc")

            // Wait until connected and JoinOrResume frame received
            withTimeout(3_000L) {
                while (client.connectionState.value != WsConnectionState.CONNECTED || receivedFrames.isEmpty()) {
                    delay(20L)
                }
            }
            assertNotNull(client.sendPlayerAction(handId = 1L, turnToken = 1L, kind = ActionKind.FOLD))

            // Server sends NeedsSnapshotResync (ServerEnvelope field 1=seq 5, field 8=SessionNotice { field 3=NeedsSnapshotResync { field 1=expected_seq 1 } })
            val resyncInner = byteArrayOf(0x08, 0x01)
            val noticeResync = byteArrayOf(0x1A, resyncInner.size.toByte()) + resyncInner
            val envResync = byteArrayOf(0x08, 0x05, 0x42, noticeResync.size.toByte()) + noticeResync
            wsStub.sendBinaryFrame(envResync)

            val resyncNotice = withTimeout(3_000L) {
                while (true) {
                    val env = envChannel.receive()
                    if ((env.payload as? ServerPayload.Notice)?.notice is SessionNotice.NeedsSnapshotResync) {
                        return@withTimeout env
                    }
                }
                @Suppress("UNREACHABLE_CODE")
                error("unreachable")
            }
            assertTrue((resyncNotice.payload as ServerPayload.Notice).notice is SessionNotice.NeedsSnapshotResync)

            // Verify client sent another JoinOrResume frame
            withTimeout(3_000L) {
                while (receivedFrames.count { isJoinOrResumeFrame(it) } < 2) {
                    delay(20L)
                }
            }

            // Server sends TakenOverByNewDevice (field 8=SessionNotice { field 2=TakenOver { field 1="Taken over" } })
            val msgBytes = "Taken over".toByteArray()
            val takeOverInner = byteArrayOf(0x0A, msgBytes.size.toByte()) + msgBytes
            val noticeTakeOver = byteArrayOf(0x12, takeOverInner.size.toByte()) + takeOverInner
            val envTakeOver = byteArrayOf(0x08, 0x06, 0x42, noticeTakeOver.size.toByte()) + noticeTakeOver
            wsStub.sendBinaryFrame(envTakeOver)

            withTimeout(3_000L) {
                while (true) {
                    val env = envChannel.receive()
                    if ((env.payload as? ServerPayload.Notice)?.notice is SessionNotice.TakenOverByNewDevice) {
                        break
                    }
                }
            }
            withTimeout(3_000L) {
                while (client.connectionState.value != WsConnectionState.DISCONNECTED) {
                    delay(20L)
                }
            }
            // Wait briefly and confirm no reconnect attempt occurs
            delay(250L)
            assertEquals(WsConnectionState.DISCONNECTED, client.connectionState.value)
        } finally {
            collectorJob.cancel()
            client.disconnect()
            wsStub.close()
            scope.cancel()
        }
    }

    private fun isJoinOrResumeFrame(bytes: ByteArray): Boolean {
        // ClientEnvelope: field 1 = client_msg_id (tag 0x08), field 2 = JoinOrResume (tag 0x12)
        var pos = 0
        while (pos < bytes.size) {
            val tag = readVarint(bytes, pos)
            pos = tag.nextPos
            val field = (tag.value ushr 3).toInt()
            val wire = (tag.value and 0x7L).toInt()
            if (field == 2 && wire == 2) return true
            when (wire) {
                0 -> pos = readVarint(bytes, pos).nextPos
                2 -> {
                    val len = readVarint(bytes, pos)
                    pos = len.nextPos + len.value.toInt()
                }
                else -> return false
            }
        }
        return false
    }

    private data class VarintRead(val value: Long, val nextPos: Int)

    private fun readVarint(buf: ByteArray, start: Int): VarintRead {
        var res = 0L
        var shift = 0
        var i = start
        while (i < buf.size) {
            val b = buf[i++].toInt() and 0xFF
            res = res or ((b.toLong() and 0x7FL) shl shift)
            if ((b and 0x80) == 0) break
            shift += 7
        }
        return VarintRead(res, i)
    }

    @Test
    fun miniJsonAndCsvBoundaryEdgeCasesHandleEscapesUnicodeNullsNegativeAndLargeLongIds() {
        val rawText = "Line1\nLine2\t\"Quoted\" \\slash\\ \u2660\u0007"
        val largeId = 9_000_000_000_123L
        val json = MiniJson.stringify(
            MiniJson.objOf(
                "id" to largeId,
                "max_id" to Long.MAX_VALUE,
                "neg_delta" to -42_500L,
                "null_field" to null,
                "text" to rawText,
                "arr" to listOf(null, -1, 51),
            ),
        )
        val parsed = MiniJson.parseObject(json)
        assertEquals(largeId, (parsed["id"] as Number).toLong())
        assertEquals(Long.MAX_VALUE, (parsed["max_id"] as Number).toLong())
        assertEquals(-42_500L, (parsed["neg_delta"] as Number).toLong())
        assertNull(parsed["null_field"])
        assertEquals(rawText, parsed["text"])
        assertEquals(listOf(null, -1L, 51L), parsed["arr"])

        val unicodeJson = MiniJson.parseObject("""{"s":"hi\u0020\u2665\\\/\b\f\n\r\t\"end\""}""")
        assertEquals("hi ♥\\/\b\u000C\n\r\t\"end\"", unicodeJson["s"])

        // CSV edge cases: quoted commas, escaped quotes, CRLF, blank rows, negative deltas, > Int.MAX_VALUE IDs.
        val csv = listOf(
            "Record Type,Club ID,Period ID,Period Status,User ID,Sessions Attended,Hands Played,Chips In,Chips Out,Manual Adjustments,Net Delta",
            "",
            "\"Club, \"\"VIP\"\" Ledger\",$largeId,9,Archived,$largeId,12,250,10000,7500,-500,-3000",
            "   ",
            "Club Ledger,$largeId,9,Archived,102,1,5,500,1200,+0,+700",
        ).joinToString("\r\n") + "\r\n"

        val ledger = parseClubLedgerCsv(csv)
        assertEquals(largeId, ledger.clubId)
        assertEquals(9L, ledger.periodId)
        assertEquals("Archived", ledger.periodStatus)
        assertEquals(2, ledger.rows.size)
        assertEquals("Club, \"VIP\" Ledger", ledger.rows[0].recordType)
        assertEquals(largeId, ledger.rows[0].userId)
        assertEquals(-500L, ledger.rows[0].manualAdjustments)
        assertEquals(-3000L, ledger.rows[0].netDelta)
        assertEquals(700L, ledger.rows[1].netDelta)
    }

    @Test
    fun googleSignInAndConfirmAge18PlusContracts() = runBlocking {
        val recorded = CopyOnWriteArrayList<RecordedHttpRequest>()
        val server = LoopbackHttpStub { req ->
            recorded += req
            when {
                req.method == "POST" && req.path == "/v1/auth/google" -> {
                    val parsed = MiniJson.parseObject(req.body)
                    if (parsed["id_token"] == "bad-token") {
                        StubHttpResponse(
                            401,
                            "application/json",
                            """{"error":"unauthorized","message":"invalid google token"}""".toByteArray(),
                        )
                    } else {
                        StubHttpResponse(
                            200,
                            "application/json",
                            """{"access_token":"g-jwt-1","user_id":42,"display_name":"Shekhar","age_verified_18_plus":false,"is_new_user":true}""".toByteArray(),
                        )
                    }
                }
                req.method == "POST" && req.path == "/v1/auth/age/confirm" -> {
                    if (req.authorization == "Bearer g-jwt-1") {
                        StubHttpResponse(
                            200,
                            "application/json",
                            """{"user_id":42,"age_verified_18_plus":true}""".toByteArray(),
                        )
                    } else {
                        StubHttpResponse(
                            401,
                            "application/json",
                            """{"error":"unauthorized","message":"missing bearer"}""".toByteArray(),
                        )
                    }
                }
                else -> StubHttpResponse(404, "application/json", """{"error":"not_found"}""".toByteArray())
            }
        }

        try {
            val base = server.baseUrl
            val api = PokerApiClient()

            val auth = api.googleSignIn(base, idToken = "oidc-tok-123", displayName = "Shekhar").getOrThrow()
            assertEquals("g-jwt-1", auth.accessToken)
            assertEquals(42L, auth.userId)
            assertEquals("Shekhar", auth.displayName)
            assertFalse(auth.ageVerified)
            assertTrue(auth.isNewUser)

            val googleReq = recorded.last { it.path == "/v1/auth/google" }
            val googleJson = MiniJson.parseObject(googleReq.body)
            assertEquals("oidc-tok-123", googleJson["id_token"])
            assertEquals("Shekhar", googleJson["display_name"])

            val failedGoogle = api.googleSignIn(base, idToken = "bad-token")
            assertTrue(failedGoogle.isFailure)
            assertTrue(failedGoogle.exceptionOrNull()?.message.orEmpty().contains("invalid google token"))

            api.confirmAge18Plus(base, auth.accessToken).getOrThrow()
            val ageReq = recorded.last { it.path == "/v1/auth/age/confirm" }
            assertEquals("Bearer g-jwt-1", ageReq.authorization)
            assertEquals(true, MiniJson.parseObject(ageReq.body)["confirmed_18_plus"])
        } finally {
            server.close()
        }
    }

    @Test
    fun sessionStoreIsolatesCachesPerServerAndPersistsNumericTableId() {
        val prefs = InMemorySharedPreferences()
        val store = SessionStore(prefs)

        val localUrl = "http://127.0.0.1:8443"
        val flyUrl = "https://api.acekicker.app"

        store.save(
            UserSession(
                serverUrl = localUrl,
                accessToken = "local-jwt",
                userId = 10L,
                displayName = "LocalUser",
                ageVerified = true,
            ),
        )
        store.addSavedClub(ClubSummary(clubId = 101L, name = "Local Sharks", ownerId = 10L, role = "Owner"))
        store.addRecentRoomCode("LOC123")
        store.addRecentTableId("UCTWSR", "Local Table", tableId = 1796931133605L)
        // Updating label without passing tableId must preserve previously stored numeric tableId.
        store.addRecentTableId("UCTWSR", "Local Table Renamed")

        assertEquals(1, store.savedClubs().size)
        assertEquals(listOf("LOC123"), store.recentRoomCodes())
        assertEquals(
            listOf(RecentTableEntry("UCTWSR", "Local Table Renamed", tableId = 1796931133605L)),
            store.recentTableIds(),
        )

        // Switch to Fly.io: local caches must NOT leak into Fly.io.
        store.clearAuth()
        store.saveServerUrl(flyUrl)
        assertTrue(store.savedClubs().isEmpty())
        assertTrue(store.recentRoomCodes().isEmpty())
        assertTrue(store.recentTableIds().isEmpty())

        store.save(
            UserSession(
                serverUrl = flyUrl,
                accessToken = "fly-jwt",
                userId = 20L,
                displayName = "FlyUser",
                ageVerified = true,
            ),
        )
        store.addSavedClub(ClubSummary(clubId = 202L, name = "Fly Aces", ownerId = 20L, role = "Member"))
        store.addRecentRoomCode("FLY999")
        store.addRecentTableId("FLY999", "Fly Table", tableId = 9998887776661L)

        assertEquals(listOf("Fly Aces"), store.savedClubs().map { it.name })
        assertEquals(listOf("FLY999"), store.recentRoomCodes())
        assertEquals(listOf(9998887776661L), store.recentTableIds().map { it.tableId })

        // Re-create SessionStore from same SharedPreferences: user 20 on Local must NOT see user 10's recent tables/codes.
        val reloaded = SessionStore(prefs)
        reloaded.saveServerUrl(localUrl)
        assertTrue(reloaded.recentRoomCodes().isEmpty())
        assertTrue(reloaded.recentTableIds().isEmpty())
        // Fly.io caches for user 20 remain scoped to Fly.io + user 20.
        assertEquals(listOf("FLY999"), reloaded.recentRoomCodes(flyUrl))
        assertEquals(listOf("Fly Aces"), reloaded.savedClubs(flyUrl).map { it.name })

        // Signing back in as user 10 on Local restores user 10's own recent codes/tables.
        reloaded.save(
            UserSession(
                serverUrl = localUrl,
                accessToken = "local-jwt-2",
                userId = 10L,
                displayName = "LocalUser",
                ageVerified = true,
            ),
        )
        assertEquals(listOf("LOC123"), reloaded.recentRoomCodes())
        assertEquals(
            listOf(RecentTableEntry("UCTWSR", "Local Table Renamed", tableId = 1796931133605L)),
            reloaded.recentTableIds(),
        )
    }

    @Test
    fun sessionStoreActiveTablePersistenceIsolationTtlAndClear() {
        val prefs = InMemorySharedPreferences()
        val store = SessionStore(prefs)
        val localUrl = "http://127.0.0.1:8443"
        val flyUrl = "https://api.acekicker.app"
        val baseNowMs = 1_797_200_000_000L

        // Signed-out user (userId == 0) must not save or load active table
        store.saveActiveTable(ActiveTableSession(tableIdOrCode = "ANON1", savedAtMs = baseNowMs))
        assertNull(store.loadActiveTable(nowMs = baseNowMs))

        store.save(
            UserSession(
                serverUrl = localUrl,
                accessToken = "jwt-u10",
                userId = 10L,
                displayName = "UserTen",
                ageVerified = true,
            ),
        )
        val saved = ActiveTableSession(
            tableIdOrCode = "ROOM10",
            roomCode = "ROOM10",
            tableName = "NLH 10/20",
            numericTableId = 5001L,
            savedAtMs = baseNowMs,
        )
        store.saveActiveTable(saved)

        val reloaded = SessionStore(prefs)
        assertEquals(saved, reloaded.loadActiveTable(nowMs = baseNowMs + 60_000L))
        assertNull(reloaded.loadActiveTable(serverUrl = flyUrl, nowMs = baseNowMs + 60_000L))

        // Another user on the same server must not see user 10's active table
        reloaded.save(
            UserSession(
                serverUrl = localUrl,
                accessToken = "jwt-u20",
                userId = 20L,
                displayName = "UserTwenty",
                ageVerified = true,
            ),
        )
        assertNull(reloaded.loadActiveTable(nowMs = baseNowMs + 60_000L))

        // Switch back to user 10 -> valid at TTL boundary, cleared after TTL
        reloaded.save(
            UserSession(
                serverUrl = localUrl,
                accessToken = "jwt-u10",
                userId = 10L,
                displayName = "UserTen",
                ageVerified = true,
            ),
        )
        assertEquals(saved, reloaded.loadActiveTable(nowMs = baseNowMs + SessionStore.ACTIVE_TABLE_TTL_MS))
        assertNull(reloaded.loadActiveTable(nowMs = baseNowMs + SessionStore.ACTIVE_TABLE_TTL_MS + 1L))
        assertNull(reloaded.loadActiveTable(nowMs = baseNowMs))

        // clearActiveTable removes entry
        reloaded.saveActiveTable(saved)
        assertEquals(saved, reloaded.loadActiveTable(nowMs = baseNowMs))
        reloaded.clearActiveTable()
        assertNull(reloaded.loadActiveTable(nowMs = baseNowMs))

        // clearAuth removes entry for the user
        reloaded.saveActiveTable(saved)
        reloaded.clearAuth()
        reloaded.save(
            UserSession(
                serverUrl = localUrl,
                accessToken = "jwt-u10",
                userId = 10L,
                displayName = "UserTen",
                ageVerified = true,
            ),
        )
        assertNull(reloaded.loadActiveTable(nowMs = baseNowMs))
    }

    @Test
    fun resolveInitialBackStackRestoresActiveTableUnlessDeepLinkOrUnauthenticated() {
        val table = ActiveTableSession(
            tableIdOrCode = "ROOM10",
            roomCode = "ROOM10",
            tableName = "NLH 10/20",
            numericTableId = 5001L,
            savedAtMs = 1_797_200_000_000L,
        )

        assertEquals(
            listOf(AppRoute.Auth),
            resolveInitialBackStack(
                isAuthenticated = false,
                hasLaunchDeepLink = false,
                resumableTable = table,
            ),
        )
        assertEquals(
            listOf(AppRoute.Lobby),
            resolveInitialBackStack(
                isAuthenticated = true,
                hasLaunchDeepLink = true,
                resumableTable = table,
            ),
        )
        assertEquals(
            listOf(AppRoute.Lobby),
            resolveInitialBackStack(
                isAuthenticated = true,
                hasLaunchDeepLink = false,
                resumableTable = null,
            ),
        )

        val resumed = resolveInitialBackStack(
            isAuthenticated = true,
            hasLaunchDeepLink = false,
            resumableTable = table,
        )
        assertEquals(2, resumed.size)
        assertEquals(AppRoute.Lobby, resumed[0])
        val route = resumed[1] as AppRoute.Table
        assertEquals("ROOM10", route.tableIdOrCode)
        assertEquals("ROOM10", route.roomCode)
        assertEquals("NLH 10/20", route.tableName)
        assertEquals(5001L, route.numericTableId)
    }

    @Test
    fun roeTableLaunchBuyinApprovalAndSharedHandReplayContracts() = runBlocking {
        val recorded = CopyOnWriteArrayList<RecordedHttpRequest>()
        val server = LoopbackHttpStub { req ->
            recorded += req
            when {
                req.method == "POST" && req.path == "/v1/tables/standalone" ->
                    StubHttpResponse(201, "application/json", """{"table_id":601,"room_code":"ROE601"}""".toByteArray())
                req.method == "POST" && req.path == "/v1/tables/club" ->
                    StubHttpResponse(201, "application/json", """{"table_id":602,"club_id":99}""".toByteArray())
                req.method == "POST" && req.path == "/v1/tables/ROE601/seat" ->
                    StubHttpResponse(200, "application/json", """{"pending_approval":true,"request_id":11}""".toByteArray())
                req.method == "POST" && req.path == "/v1/tables/ROE601/topup" ->
                    StubHttpResponse(200, "application/json", """{"table_id":601,"amount":500,"pending":false,"stack":1000,"pending_topup":0,"pending_approval":true,"request_id":12}""".toByteArray())
                req.method == "GET" && req.path == "/v1/tables/ROE601/buyin-requests" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"requests":[{"request_id":11,"kind":"buy_in","user_id":8,"display_name":"Bob","seat":1,"amount":1000,"created_at_ms":1700000000000}]}""".toByteArray(),
                    )
                req.method == "POST" && req.path == "/v1/tables/ROE601/buyin-requests/11/decision" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"request_id":11,"approved":true,"kind":"buy_in","user_id":8,"amount":1000}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/hands/shared/abc123/replay" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"hand_id":88,"table_id":601,"variant":"Nlh","small_blind":10,"big_blind":20,"total_pot":300,"board_a":[0,1,2,3,4],"board_b":null,"rabbit_hunt_cards":[],"participants":[],"anonymized":false,"text_summary":"Shared Hand #88"}""".toByteArray(),
                    )
                else ->
                    StubHttpResponse(404, "application/json", """{"error":"not_found"}""".toByteArray())
            }
        }
        try {
            val api = PokerApiClient()
            val base = server.baseUrl
            val tok = "tok"

            api.createStandaloneTable(
                base,
                tok,
                CreateTableParams(
                    tableName = "ROE 10/20",
                    variant = "ROE",
                    timebankInitialMs = 30_000L,
                    timebankMaxChips = 5,
                    requireBuyinApproval = true,
                ),
            ).getOrThrow()
            val standaloneBody = MiniJson.parseObject(recorded.last { it.path == "/v1/tables/standalone" }.body)
            assertEquals("ROE", standaloneBody["variant"])
            assertEquals(true, standaloneBody["require_buyin_approval"])
            assertEquals(30_000L, (standaloneBody["timebank_initial_ms"] as Number).toLong())
            assertEquals(5, (standaloneBody["timebank_max_chips"] as Number).toInt())

            api.createClubTable(
                serverUrl = base,
                token = tok,
                clubId = 99L,
                tableName = "ROE Club",
                variant = "ROE",
                timebankInitialMs = 0L,
                timebankMaxChips = 3,
                requireBuyinApproval = true,
            ).getOrThrow()
            val clubBody = MiniJson.parseObject(recorded.last { it.path == "/v1/tables/club" }.body)
            assertEquals("ROE", clubBody["variant"])
            assertEquals(true, clubBody["require_buyin_approval"])
            assertEquals(0, (clubBody["timebank_max_chips"] as Number).toInt())

            val seatRes = api.seatPlayer(base, tok, "ROE601", 1, 1000L, "Bob").getOrThrow()
            assertTrue(seatRes.pendingApproval)
            assertEquals(11L, seatRes.requestId)

            val topupRes = api.topUpAtTable(base, tok, "ROE601", 500L).getOrThrow()
            assertTrue(topupRes.pendingApproval)
            assertEquals(12L, topupRes.requestId)

            val reqs = api.listBuyinRequests(base, tok, "ROE601").getOrThrow()
            assertEquals(1, reqs.size)
            assertEquals("buy_in", reqs[0].kind)
            assertEquals("Bob", reqs[0].displayName)

            val decision = api.decideBuyinRequest(base, tok, "ROE601", 11L, approve = true).getOrThrow()
            assertTrue(decision.approved)
            assertEquals(1000L, decision.amount)

            val sharedReplay = api.getSharedHandReplay(base, "abc123").getOrThrow()
            assertEquals(88L, sharedReplay.handId)
            assertEquals("Shared Hand #88", sharedReplay.textSummary)
        } finally {
            server.close()
        }
    }

    @Test
    fun parsesClubAndTableNamesForHumanReadableDisplay() = runBlocking {
        val server = LoopbackHttpStub { req ->
            when {
                req.method == "GET" && req.path == "/v1/tables/active" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"tables":[{"table_id":701,"room_code":"ACT701","club_id":99,"club_name":"Sunday Sharks","table_name":"NLH 10/20 • 9:00 PM","variant":"Nlh","small_blind":10,"big_blind":20,"min_buyin":400,"max_buyin":2000,"max_seats":6,"seated_players":2,"can_terminate":true,"terminating":false}]}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/tables/terminated" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"tables":[{"table_id":702,"table_name":"PLO4 20/40 • 8:00 PM","club_id":99,"club_name":"Sunday Sharks","room_code":"TRM702","variant":"Plo4","small_blind":20,"big_blind":40,"max_seats":6,"created_at_ms":1700000000000,"terminated_at_ms":1700003600000}]}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/tables/701/ledger" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"table_id":701,"table_name":"NLH 10/20 • 9:00 PM","club_id":99,"club_name":"Sunday Sharks","room_code":"ACT701","status":"Running","variant":"Nlh","small_blind":10,"big_blind":20,"created_at_ms":1700000000000,"terminated_at_ms":null,"total_buy_in":1000,"total_chips_out":1000,"net_check":0,"rows":[]}""".toByteArray(),
                    )
                req.method == "GET" && req.path == "/v1/billing/history" ->
                    StubHttpResponse(
                        200,
                        "application/json",
                        """{"owner_id":1,"balance_centi_credits":500,"entries":[{"entry_id":9,"delta_centi_credits":-20,"balance_after_centi_credits":500,"kind":"table_tick","reason":"Table hosting charge","table_id":"701","table_name":"NLH 10/20 • 9:00 PM","created_at_secs":1700000100}],"next_cursor":null,"has_more":false}""".toByteArray(),
                    )
                else -> StubHttpResponse(404, "application/json", """{"error":"not_found"}""".toByteArray())
            }
        }
        try {
            val api = PokerApiClient()
            val base = server.baseUrl
            val tok = "tok"

            val active = api.listActiveTables(base, tok).getOrThrow()
            assertEquals(1, active.size)
            assertEquals("Sunday Sharks", active[0].clubName)

            val terminated = api.listTerminatedTables(base, tok).getOrThrow()
            assertEquals(1, terminated.size)
            assertEquals("Sunday Sharks", terminated[0].clubName)

            val ledger = api.getTableLedger(base, tok, "701").getOrThrow()
            assertEquals("Sunday Sharks", ledger.clubName)

            val history = api.getBillingHistory(base, tok).getOrThrow()
            assertEquals(1, history.entries.size)
            assertEquals("NLH 10/20 • 9:00 PM", history.entries[0].tableName)

            assertEquals("Poker Table", sanitizeDisplayTableName("Table #701"))
            assertEquals("Poker Table", sanitizeDisplayTableName("1797075569"))
            assertEquals("Sunday Game", sanitizeDisplayTableName(" Sunday Game "))
        } finally {
            server.close()
        }
    }
}

private data class RecordedHttpRequest(
    val method: String,
    val path: String,
    val query: String?,
    val authorization: String?,
    val body: String,
)

private data class StubHttpResponse(
    val status: Int,
    val contentType: String,
    val body: ByteArray,
)

private class LoopbackHttpStub(
    private val handler: (RecordedHttpRequest) -> StubHttpResponse,
) : AutoCloseable {
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val baseUrl: String = "http://127.0.0.1:${server.localPort}"

    @Volatile private var running = true
    private val worker = Thread {
        while (running) {
            val sock = runCatching { server.accept() }.getOrNull() ?: break
            Thread {
                sock.use { s ->
                    runCatching {
                        val input = s.getInputStream()
                        val req = readHttpRequest(input) ?: return@runCatching
                        val resp = handler(req)
                        val out = s.getOutputStream()
                        val header = buildString {
                            append("HTTP/1.1 ${resp.status} OK\r\n")
                            append("Content-Type: ${resp.contentType}\r\n")
                            append("Content-Length: ${resp.body.size}\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(header.toByteArray(Charsets.US_ASCII))
                        out.write(resp.body)
                        out.flush()
                    }
                }
            }.apply { isDaemon = true; start() }
        }
    }.apply { isDaemon = true; start() }

    private fun readHttpRequest(input: InputStream): RecordedHttpRequest? {
        val headerBytes = ByteArrayOutputStream()
        var matched = 0
        while (true) {
            val b = input.read()
            if (b == -1) return null
            headerBytes.write(b)
            matched = when {
                matched == 0 && b == '\r'.code -> 1
                matched == 1 && b == '\n'.code -> 2
                matched == 2 && b == '\r'.code -> 3
                matched == 3 && b == '\n'.code -> 4
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) break
        }
        val headerText = headerBytes.toString(Charsets.UTF_8.name())
        val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        val parts = lines[0].split(' ')
        val method = parts.getOrNull(0) ?: "GET"
        val rawTarget = parts.getOrNull(1) ?: "/"
        val path = rawTarget.substringBefore('?')
        val query = if (rawTarget.contains('?')) rawTarget.substringAfter('?') else null

        var contentLength = 0
        var authorization: String? = null
        for (line in lines.drop(1)) {
            val idx = line.indexOf(':')
            if (idx > 0) {
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim()
                if (k.equals("Content-Length", ignoreCase = true)) {
                    contentLength = v.toIntOrNull() ?: 0
                } else if (k.equals("Authorization", ignoreCase = true)) {
                    authorization = v
                }
            }
        }
        val bodyBytes = ByteArray(contentLength)
        var read = 0
        while (read < contentLength) {
            val n = input.read(bodyBytes, read, contentLength - read)
            if (n <= 0) break
            read += n
        }
        return RecordedHttpRequest(
            method = method,
            path = path,
            query = query,
            authorization = authorization,
            body = bodyBytes.copyOf(read).toString(Charsets.UTF_8),
        )
    }

    override fun close() {
        running = false
        runCatching { server.close() }
        worker.join(500)
    }
}

private class LoopbackWebSocketStub(
    private val onClientFrame: (ByteArray) -> Unit,
) : AutoCloseable {
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val baseUrl: String = "http://127.0.0.1:${server.localPort}"

    @Volatile private var running = true
    @Volatile private var clientOut: OutputStream? = null

    private val worker = Thread {
        while (running) {
            val sock = runCatching { server.accept() }.getOrNull() ?: break
            Thread {
                sock.use { s ->
                    runCatching {
                        val input = s.getInputStream()
                        val out = s.getOutputStream()
                        val headers = readHeaders(input) ?: return@runCatching
                        val key = headers.firstOrNull {
                            it.startsWith("Sec-WebSocket-Key:", ignoreCase = true)
                        }?.substringAfter(':')?.trim() ?: return@runCatching
                        val accept = Base64.getEncoder().encodeToString(
                            MessageDigest.getInstance("SHA-1")
                                .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.US_ASCII)),
                        )
                        val resp = buildString {
                            append("HTTP/1.1 101 Switching Protocols\r\n")
                            append("Upgrade: websocket\r\n")
                            append("Connection: Upgrade\r\n")
                            append("Sec-WebSocket-Accept: $accept\r\n\r\n")
                        }
                        synchronized(out) {
                            out.write(resp.toByteArray(Charsets.US_ASCII))
                            out.flush()
                        }
                        clientOut = out

                        while (running) {
                            val frame = readWsFrame(input) ?: break
                            if (frame.opcode == 8) break
                            if (frame.opcode == 2) onClientFrame(frame.payload)
                        }
                    }
                }
            }.apply { isDaemon = true; start() }
        }
    }.apply { isDaemon = true; start() }

    fun sendBinaryFrame(payload: ByteArray) {
        val out = clientOut ?: return
        synchronized(out) {
            out.write(0x82) // FIN + binary opcode
            when {
                payload.size < 126 -> out.write(payload.size)
                payload.size <= 65535 -> {
                    out.write(126)
                    out.write((payload.size ushr 8) and 0xFF)
                    out.write(payload.size and 0xFF)
                }
                else -> error("Payload too large for test stub")
            }
            out.write(payload)
            out.flush()
        }
    }

    private fun readHeaders(input: InputStream): List<String>? {
        val buf = ByteArrayOutputStream()
        var matched = 0
        while (true) {
            val b = input.read()
            if (b == -1) return null
            buf.write(b)
            matched = when {
                matched == 0 && b == '\r'.code -> 1
                matched == 1 && b == '\n'.code -> 2
                matched == 2 && b == '\r'.code -> 3
                matched == 3 && b == '\n'.code -> 4
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) break
        }
        return buf.toString(Charsets.UTF_8.name()).split("\r\n").filter { it.isNotEmpty() }
    }

    private data class WsFrame(val opcode: Int, val payload: ByteArray)

    private fun readWsFrame(input: InputStream): WsFrame? {
        val b0 = input.read()
        if (b0 == -1) return null
        val b1 = input.read()
        if (b1 == -1) return null
        val opcode = b0 and 0x0F
        val masked = (b1 and 0x80) != 0
        var len = b1 and 0x7F
        if (len == 126) {
            len = ((input.read() and 0xFF) shl 8) or (input.read() and 0xFF)
        } else if (len == 127) {
            var longLen = 0L
            repeat(8) { longLen = (longLen shl 8) or (input.read().toLong() and 0xFFL) }
            len = longLen.toInt()
        }
        val mask = ByteArray(4)
        if (masked) readFully(input, mask)
        val payload = ByteArray(len)
        readFully(input, payload)
        if (masked) {
            for (i in payload.indices) {
                payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            }
        }
        return WsFrame(opcode, payload)
    }

    private fun readFully(input: InputStream, dest: ByteArray) {
        var off = 0
        while (off < dest.size) {
            val n = input.read(dest, off, dest.size - off)
            if (n <= 0) break
            off += n
        }
    }

    override fun close() {
        running = false
        runCatching { server.close() }
        worker.join(500)
    }
}

private class InMemorySharedPreferences : SharedPreferences {
    private val map = linkedMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = LinkedHashMap(map)
    override fun getString(key: String?, defValue: String?): String? = (map[key] as? String) ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (map[key] as? MutableSet<String>) ?: defValues
    override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
    override fun contains(key: String?): Boolean = map.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = linkedMapOf<String, Any?>()
        private val removals = linkedSetOf<String>()
        private var clear = false

        override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
        override fun remove(key: String?) = apply { if (key != null) removals += key }
        override fun clear() = apply { clear = true }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clear) map.clear()
            removals.forEach { map.remove(it) }
            pending.forEach { (k, v) ->
                if (v == null) map.remove(k) else map[k] = v
            }
        }
    }
}
