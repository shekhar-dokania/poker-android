package com.example.clubpoker

import android.content.SharedPreferences
import com.example.clubpoker.data.ApiHttpException
import com.example.clubpoker.data.AuthProvidersResponse
import com.example.clubpoker.data.AuthResponse
import com.example.clubpoker.data.AuthSessionManager
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.PhoneProviderConfig
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.PokerWebSocketClient
import com.example.clubpoker.data.SessionInvalidatedException
import com.example.clubpoker.data.SessionStore
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.WsConnectionState
import com.example.clubpoker.data.extractPhoneCallingCode
import com.example.clubpoker.data.maskPhoneE164
import com.example.clubpoker.data.normalizeE164Phone
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.SessionNotice
import com.example.clubpoker.ui.auth.AuthFlowReducer
import com.example.clubpoker.ui.auth.AuthOutcome
import com.example.clubpoker.ui.auth.DefaultSocialAuthClient
import com.example.clubpoker.ui.auth.GoogleNoCredentialException
import com.example.clubpoker.ui.auth.GoogleSignInCancelledException
import com.example.clubpoker.ui.auth.PhoneAuthReducer
import com.example.clubpoker.ui.auth.PhoneAuthState
import com.example.clubpoker.ui.auth.PhoneAuthStep
import com.example.clubpoker.ui.auth.PkceAuthHelper
import com.example.clubpoker.ui.auth.SocialAuthBrowserLauncher
import com.example.clubpoker.ui.auth.SocialAuthCallbackBus
import com.example.clubpoker.ui.auth.extractAppleFullName
import com.example.clubpoker.ui.auth.parseSocialAuthCallbackUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class SocialAuthAndRefreshTest {

    @Test
    fun authProvidersAndSocialEndpointsFollowBackendContracts() = runBlocking {
        val recorded = CopyOnWriteArrayList<TestHttpRequest>()
        val server = TestHttpStub { req ->
            recorded += req
            when {
                req.method == "GET" && req.path == "/v1/auth/providers" -> TestHttpResponse(
                    200,
                    "application/json",
                    """
                    {
                      "dev_login_enabled": true,
                      "google": {
                        "enabled": true,
                        "client_id": "g-web.apps.googleusercontent.com",
                        "ios_client_id": "g-ios.apps.googleusercontent.com",
                        "android_client_id": "g-android.apps.googleusercontent.com",
                        "redirect_uri": "https://api.example.com/v1/auth/google/callback",
                        "scopes": ["openid", "email", "profile"]
                      },
                      "apple": {
                        "enabled": true,
                        "service_id": "com.example.clubpoker.signin",
                        "bundle_id": "com.example.clubpoker",
                        "redirect_uri": "https://api.example.com/v1/auth/apple/callback",
                        "scopes": ["name", "email"]
                      },
                      "facebook": {
                        "enabled": true,
                        "app_id": "9988776655",
                        "redirect_uri": "https://api.example.com/v1/auth/facebook/callback",
                        "oauth_supported": true,
                        "limited_login_supported": true,
                        "scopes": ["public_profile", "email"]
                      }
                    }
                    """.trimIndent().toByteArray(),
                )
                req.method == "POST" && req.path == "/v1/auth/google" -> TestHttpResponse(
                    200,
                    "application/json",
                    """
                    {
                      "access_token": "jwt-g-1",
                      "expires_at_secs": 2000000900,
                      "refresh_token": "rt_google_1",
                      "refresh_expires_at_secs": 2002592000,
                      "session_id": "sess_g_1",
                      "user_id": 101,
                      "display_name": "Google Player",
                      "age_verified_18_plus": false,
                      "is_new_user": true,
                      "avatar_id": null,
                      "provider": "google"
                    }
                    """.trimIndent().toByteArray(),
                )
                req.method == "POST" && req.path == "/v1/auth/apple" -> TestHttpResponse(
                    200,
                    "application/json",
                    """
                    {
                      "access_token": "jwt-a-1",
                      "expires_at_secs": 2000000900,
                      "refresh_token": "rt_apple_1",
                      "refresh_expires_at_secs": 2002592000,
                      "session_id": "sess_a_1",
                      "user_id": 102,
                      "display_name": "Apple Player",
                      "age_verified_18_plus": true,
                      "is_new_user": false,
                      "avatar_id": "spade",
                      "provider": "apple"
                    }
                    """.trimIndent().toByteArray(),
                )
                req.method == "POST" && req.path == "/v1/auth/facebook" -> TestHttpResponse(
                    200,
                    "application/json",
                    """
                    {
                      "access_token": "jwt-fb-1",
                      "expires_at_secs": 2000000900,
                      "refresh_token": "rt_fb_1",
                      "refresh_expires_at_secs": 2002592000,
                      "session_id": "sess_fb_1",
                      "user_id": 103,
                      "display_name": "FB Player",
                      "age_verified_18_plus": false,
                      "is_new_user": true,
                      "avatar_id": null,
                      "provider": "facebook"
                    }
                    """.trimIndent().toByteArray(),
                )
                req.method == "POST" && req.path == "/v1/auth/logout" -> TestHttpResponse(
                    200,
                    "application/json",
                    """{"logged_out":true,"revoked_sessions":1}""".toByteArray(),
                )
                else -> TestHttpResponse(404, "application/json", """{"error":"not_found"}""".toByteArray())
            }
        }

        try {
            val api = PokerApiClient()
            val providers = api.getAuthProviders(server.baseUrl).getOrThrow()
            assertTrue(providers.devLoginEnabled)
            assertTrue(providers.google.enabled)
            assertEquals("g-web.apps.googleusercontent.com", providers.google.clientId)
            assertEquals("g-android.apps.googleusercontent.com", providers.google.androidClientId)
            assertTrue(providers.apple.enabled)
            assertEquals("com.example.clubpoker.signin", providers.apple.serviceId)
            assertTrue(providers.facebook.enabled)
            assertEquals("9988776655", providers.facebook.appId)
            assertTrue(providers.facebook.oauthSupported)

            val gAuth = api.googleSignIn(
                baseUrl = server.baseUrl,
                code = "g-auth-code",
                codeVerifier = "verifier-123",
                redirectUri = "https://api.example.com/v1/auth/google/callback",
                clientId = "g-android.apps.googleusercontent.com",
                nonce = "nonce-123",
            ).getOrThrow()
            assertEquals("jwt-g-1", gAuth.accessToken)
            assertEquals("rt_google_1", gAuth.refreshToken)
            assertEquals("sess_g_1", gAuth.sessionId)
            assertEquals("google", gAuth.provider)
            val gReqJson = MiniJson.parseObject(recorded.last { it.path == "/v1/auth/google" }.body)
            assertEquals("g-auth-code", gReqJson["code"])
            assertEquals("verifier-123", gReqJson["code_verifier"])
            assertEquals("g-android.apps.googleusercontent.com", gReqJson["client_id"])
            assertEquals("nonce-123", gReqJson["nonce"])

            val aAuth = api.appleSignIn(
                baseUrl = server.baseUrl,
                idToken = "apple-id-jwt",
                authorizationCode = "apple-code",
                redirectUri = "https://api.example.com/v1/auth/apple/callback",
                clientId = "com.example.clubpoker.signin",
                nonce = "raw-nonce",
                fullName = "Ada Lovelace",
            ).getOrThrow()
            assertEquals("jwt-a-1", aAuth.accessToken)
            assertEquals("rt_apple_1", aAuth.refreshToken)
            assertEquals("spade", aAuth.avatarId)
            val aReqJson = MiniJson.parseObject(recorded.last { it.path == "/v1/auth/apple" }.body)
            assertEquals("apple-id-jwt", aReqJson["id_token"])
            assertEquals("apple-code", aReqJson["authorization_code"])
            assertEquals("Ada Lovelace", aReqJson["full_name"])

            val fbAuth = api.facebookSignIn(
                baseUrl = server.baseUrl,
                code = "fb-code",
                codeVerifier = "fb-verifier",
                redirectUri = "https://api.example.com/v1/auth/facebook/callback",
            ).getOrThrow()
            assertEquals("jwt-fb-1", fbAuth.accessToken)
            assertEquals("rt_fb_1", fbAuth.refreshToken)
            assertEquals("facebook", fbAuth.provider)

            val logout = api.logout(
                baseUrl = server.baseUrl,
                accessToken = null,
                refreshToken = "rt_fb_1",
                allSessions = false,
            ).getOrThrow()
            assertTrue(logout.loggedOut)
            assertEquals(1L, logout.revokedSessions)
            val logoutReq = recorded.last { it.path == "/v1/auth/logout" }
            assertNull(logoutReq.authorization)
            assertEquals("rt_fb_1", MiniJson.parseObject(logoutReq.body)["refresh_token"])
        } finally {
            server.close()
        }
    }

    @Test
    fun singleFlightAuto401RefreshRetriesOnceAcrossConcurrentRequests() = runBlocking {
        val refreshCount = AtomicInteger(0)
        val walletAttempts = AtomicInteger(0)
        val server = TestHttpStub { req ->
            when {
                req.method == "POST" && req.path == "/v1/auth/refresh" -> {
                    val count = refreshCount.incrementAndGet()
                    Thread.sleep(60L) // Encourage concurrent callers to hit the Mutex together
                    val bodyObj = MiniJson.parseObject(req.body)
                    assertEquals("rt_old", bodyObj["refresh_token"])
                    TestHttpResponse(
                        200,
                        "application/json",
                        """
                        {
                          "access_token": "jwt-fresh-$count",
                          "expires_at_secs": 4102444800,
                          "refresh_token": "rt_rotated_$count",
                          "refresh_expires_at_secs": 4105036800,
                          "session_id": "sess_1",
                          "user_id": 42,
                          "display_name": "Shekhar",
                          "age_verified_18_plus": true,
                          "is_new_user": false,
                          "provider": "google"
                        }
                        """.trimIndent().toByteArray(),
                    )
                }
                req.method == "GET" && req.path == "/v1/billing/wallet" -> {
                    walletAttempts.incrementAndGet()
                    if (req.authorization == "Bearer jwt-fresh-1") {
                        TestHttpResponse(
                            200,
                            "application/json",
                            """{"owner_id":42,"balance_centi_credits":1200,"starter_grant_claimed":true,"active_tables":[]}""".toByteArray(),
                        )
                    } else {
                        TestHttpResponse(
                            401,
                            "application/json",
                            """{"error":"token_expired","message":"access token expired"}""".toByteArray(),
                        )
                    }
                }
                else -> TestHttpResponse(404, "application/json", """{"error":"not_found"}""".toByteArray())
            }
        }

        try {
            val prefs = TestMemorySharedPreferences()
            val store = SessionStore(prefs)
            val api = PokerApiClient()
            val manager = AuthSessionManager(store, api)
            api.attachSessionManager(manager)

            manager.updateSession(
                UserSession(
                    serverUrl = server.baseUrl,
                    accessToken = "jwt-expired",
                    userId = 42L,
                    displayName = "Shekhar",
                    ageVerified = true,
                    refreshToken = "rt_old",
                    expiresAtSecs = 100L,
                    sessionId = "sess_1",
                    provider = "google",
                ),
            )

            // Fire 8 concurrent authenticated API calls holding the old JWT.
            val results = (1..8).map {
                async(Dispatchers.IO) {
                    api.getWallet(server.baseUrl, "jwt-expired")
                }
            }.awaitAll()

            assertTrue(results.all { it.isSuccess })
            assertEquals(8, results.count { it.getOrThrow().balanceCentiCredits == 1200L })
            assertEquals(1, refreshCount.get())
            assertEquals("jwt-fresh-1", manager.currentSession().accessToken)
            assertEquals("rt_rotated_1", manager.currentSession().refreshToken)
            assertEquals("jwt-fresh-1", store.load().accessToken)
        } finally {
            server.close()
        }
    }

    @Test
    fun refreshFailureClearsAuthOnlyOn401Or403AndPreservesTokensOn500() = runBlocking {
        val statusToReturn = AtomicInteger(500)
        val server = TestHttpStub { req ->
            when {
                req.method == "POST" && req.path == "/v1/auth/refresh" -> {
                    val code = statusToReturn.get()
                    TestHttpResponse(
                        code,
                        "application/json",
                        """{"error":"refresh_error","message":"status $code"}""".toByteArray(),
                    )
                }
                req.method == "GET" && req.path == "/v1/clubs" -> TestHttpResponse(
                    401,
                    "application/json",
                    """{"error":"unauthorized","message":"expired"}""".toByteArray(),
                )
                else -> TestHttpResponse(404, "application/json", """{"error":"not_found"}""".toByteArray())
            }
        }

        try {
            val store = SessionStore(TestMemorySharedPreferences())
            val api = PokerApiClient()
            val manager = AuthSessionManager(store, api)
            api.attachSessionManager(manager)

            val invalidatedEvents = CopyOnWriteArrayList<Unit>()
            val collectorScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            collectorScope.launch {
                manager.sessionInvalidatedEvents.collect { invalidatedEvents += it }
            }

            manager.updateSession(
                UserSession(
                    serverUrl = server.baseUrl,
                    accessToken = "jwt-stale",
                    userId = 7L,
                    displayName = "Alice",
                    ageVerified = true,
                    refreshToken = "rt_keep",
                ),
            )

            // 1. Transient 500 on refresh must NOT clear stored session tokens.
            statusToReturn.set(500)
            val res500 = api.listClubs(server.baseUrl, "jwt-stale")
            assertTrue(res500.isFailure)
            assertEquals(500, (res500.exceptionOrNull() as? ApiHttpException)?.statusCode)
            assertTrue(manager.currentSession().isSignedIn)
            assertEquals("rt_keep", store.load().refreshToken)
            assertEquals(0, invalidatedEvents.size)

            // 2. 401/403 on refresh MUST clear stored session tokens and emit invalidation event.
            statusToReturn.set(401)
            val res401 = api.listClubs(server.baseUrl, "jwt-stale")
            assertTrue(res401.isFailure)
            assertFalse(manager.currentSession().isSignedIn)
            assertNull(store.load().refreshToken)
            assertEquals(1, invalidatedEvents.size)

            // 3. Missing refresh token immediately invalidates.
            manager.updateSession(
                UserSession(
                    serverUrl = server.baseUrl,
                    accessToken = "jwt-no-rt",
                    userId = 7L,
                    displayName = "Alice",
                    ageVerified = true,
                    refreshToken = null,
                ),
            )
            val resNoRt = manager.refreshIfNeeded(failedAccessToken = "jwt-no-rt")
            assertTrue(resNoRt.exceptionOrNull() is SessionInvalidatedException)
            assertFalse(store.load().isSignedIn)
            assertEquals(2, invalidatedEvents.size)

            collectorScope.cancel()
        } finally {
            server.close()
        }
    }

    @Test
    fun sessionStorePersistsRefreshFieldsAndMigratesLegacyPrefsOnce() {
        val legacy = TestMemorySharedPreferences()
        legacy.edit()
            .putString("server_url", "https://api.example.com")
            .putString("access_token", "legacy-jwt")
            .putLong("user_id", 88L)
            .putString("display_name", "LegacyUser")
            .putBoolean("age_verified", true)
            .putString("avatar_id", "diamond")
            .putString("recent_codes_abc", "ROOM1,ROOM2")
            .apply()

        val secure = TestMemorySharedPreferences()
        SessionStore.migrateLegacyPrefs(legacy, secure)

        val store = SessionStore(secure)
        val loaded = store.load()
        assertEquals("https://api.example.com", loaded.serverUrl)
        assertEquals("legacy-jwt", loaded.accessToken)
        assertEquals(88L, loaded.userId)
        assertEquals("LegacyUser", loaded.displayName)
        assertTrue(loaded.ageVerified)
        assertEquals("diamond", loaded.avatarId)

        // Sensitive keys are wiped from legacy SharedPreferences after migration.
        assertFalse(legacy.contains("access_token"))
        assertFalse(legacy.contains("user_id"))
        assertFalse(legacy.contains("display_name"))
        assertFalse(legacy.contains("age_verified"))
        assertFalse(legacy.contains("avatar_id"))
        // Non-sensitive data remains migrated to secure.
        assertEquals("ROOM1,ROOM2", secure.getString("recent_codes_abc", null))

        // Persist and reload extended refresh fields.
        store.save(
            loaded.copy(
                refreshToken = "rt_new",
                expiresAtSecs = 1765500900L,
                refreshExpiresAtSecs = 1768092900L,
                sessionId = "sess_99",
                provider = "apple",
            ),
        )
        val reloaded = SessionStore(secure).load()
        assertEquals("rt_new", reloaded.refreshToken)
        assertEquals(1765500900L, reloaded.expiresAtSecs)
        assertEquals(1768092900L, reloaded.refreshExpiresAtSecs)
        assertEquals("sess_99", reloaded.sessionId)
        assertEquals("apple", reloaded.provider)

        store.clearAuth()
        val cleared = SessionStore(secure).load()
        assertFalse(cleared.isSignedIn)
        assertNull(cleared.refreshToken)
        assertNull(cleared.expiresAtSecs)
        assertNull(cleared.sessionId)
        assertNull(cleared.provider)
    }

    @Test
    fun webSocketClientRefreshesExpiringJwtOnReconnectAndSnapshotResync() = runBlocking {
        val jwtsSeen = CopyOnWriteArrayList<String>()
        val wsStub = TestWebSocketStub(
            onClientFrame = { frame ->
                extractJoinOrResumeJwt(frame)?.let { jwtsSeen += it }
            },
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        val nowSecs = System.currentTimeMillis() / 1000L
        val soonExpiringJwt = makeFakeJwt(expEpochSecs = nowSecs + 5L) // Within 30s leeway
        val freshJwt = makeFakeJwt(expEpochSecs = nowSecs + 900L)
        val providerCalls = AtomicInteger(0)

        val client = PokerWebSocketClient(
            scope = scope,
            defaultTokenProvider = { _ ->
                providerCalls.incrementAndGet()
                freshJwt
            },
        )
        val envChannel = Channel<com.example.clubpoker.proto.ServerEnvelope>(Channel.UNLIMITED)
        val collector = scope.launch {
            client.envelopes.collect { envChannel.trySend(it) }
        }

        try {
            delay(50L)
            // 1. Initial connect with expiring JWT resolves freshJwt BEFORE JoinOrResume!
            client.connect(wsStub.baseUrl, "55", soonExpiringJwt)
            withTimeout(3_000L) {
                while (jwtsSeen.isEmpty()) delay(20L)
            }
            assertEquals(freshJwt, jwtsSeen.first())
            assertTrue(providerCalls.get() >= 1)

            // 2. NeedsSnapshotResync invokes tokenProvider before sending resync JoinOrResume.
            val resyncInner = byteArrayOf(0x08, 0x01)
            val noticeResync = byteArrayOf(0x1A, resyncInner.size.toByte()) + resyncInner
            val envResync = byteArrayOf(0x08, 0x05, 0x42, noticeResync.size.toByte()) + noticeResync
            wsStub.sendBinaryFrame(envResync)

            withTimeout(3_000L) {
                while (true) {
                    val env = envChannel.receive()
                    if ((env.payload as? ServerPayload.Notice)?.notice is SessionNotice.NeedsSnapshotResync) {
                        break
                    }
                }
            }
            withTimeout(3_000L) {
                while (jwtsSeen.size < 2) delay(20L)
            }
            assertEquals(freshJwt, jwtsSeen[1])
            assertTrue(providerCalls.get() >= 2)
        } finally {
            collector.cancel()
            client.disconnect()
            wsStub.close()
            scope.cancel()
        }
    }

    @Test
    fun webSocketClientHeartbeatIntervalStopsOnNullTokenAndReconnectsWhenStale() = runBlocking {
        // 1. Heartbeat interval must be <= 25s so Fly.io's 60s idle proxy never drops idle players.
        assertTrue(PokerWebSocketClient.HEARTBEAT_INTERVAL_MS <= 25_000L)

        // 2. When tokenProvider returns null (e.g. session invalidated after 401/403), WS stops cleanly without looping.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val providerCalls = AtomicInteger(0)
        val jwtsSeen = CopyOnWriteArrayList<String>()
        val wsStub = TestWebSocketStub(
            onClientFrame = { frame ->
                extractJoinOrResumeJwt(frame)?.let { jwtsSeen += it }
            },
        )
        val nowSecs = System.currentTimeMillis() / 1000L
        val expiredJwt = makeFakeJwt(expEpochSecs = nowSecs - 60L)
        val validJwt = makeFakeJwt(expEpochSecs = nowSecs + 900L)

        val invalidatedClient = PokerWebSocketClient(
            scope = scope,
            defaultTokenProvider = { _ ->
                providerCalls.incrementAndGet()
                null
            },
        )
        try {
            invalidatedClient.connect(wsStub.baseUrl, "77", expiredJwt)
            withTimeout(2_000L) {
                while (providerCalls.get() == 0) delay(20L)
                while (invalidatedClient.connectionState.value != com.example.clubpoker.data.WsConnectionState.DISCONNECTED) {
                    delay(20L)
                }
            }
            delay(250L)
            assertEquals(1, providerCalls.get())
            assertTrue("Should not open WS with dead JWT when provider returns null", jwtsSeen.isEmpty())
            assertEquals(com.example.clubpoker.data.WsConnectionState.DISCONNECTED, invalidatedClient.connectionState.value)

            // 3. On app resume, reconnectIfDisconnectedOrStale immediately opens a fresh socket when stale.
            val resumeClient = PokerWebSocketClient(
                scope = scope,
                defaultTokenProvider = { _ -> validJwt },
            )
            try {
                resumeClient.connect(wsStub.baseUrl, "77", validJwt)
                withTimeout(3_000L) {
                    while (jwtsSeen.isEmpty()) delay(20L)
                }
                delay(60L)
                // Simulate app returning from background with a stale threshold smaller than elapsed time
                resumeClient.reconnectIfDisconnectedOrStale(staleThresholdMs = 10L)
                withTimeout(3_000L) {
                    while (jwtsSeen.size < 2) delay(20L)
                }
                assertEquals(validJwt, jwtsSeen[1])
            } finally {
                resumeClient.disconnect()
            }
        } finally {
            invalidatedClient.disconnect()
            wsStub.close()
            scope.cancel()
        }
    }

    @Test
    fun pkceCallbackBusAndSocialAuthClientVerifyStateAndSupportAllProviders() = runBlocking {
        // 1. RFC 7636 PKCE S256 verification
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", PkceAuthHelper.codeChallengeS256(verifier))

        // 2. Callback URI parsing isolates auth vs join deep links
        assertNull(parseSocialAuthCallbackUri("clubpoker://join/ABCD1234"))
        val appleCb = parseSocialAuthCallbackUri(
            "clubpoker://auth/apple?code=ac_1&id_token=it_1&state=st_1&user=%7B%22name%22%3A%7B%22firstName%22%3A%22Ada%22%2C%22lastName%22%3A%22Lovelace%22%7D%7D",
        )
        assertNotNull(appleCb)
        assertEquals("apple", appleCb!!.provider)
        assertEquals("ac_1", appleCb.code)
        assertEquals("it_1", appleCb.idToken)
        assertEquals("st_1", appleCb.state)
        assertEquals("Ada Lovelace", extractAppleFullName(appleCb.userJson))

        // 3. CSRF state mismatch is rejected
        val bus = SocialAuthCallbackBus()
        assertTrue(bus.dispatchUri("clubpoker://auth/facebook?code=fb1&state=wrong-state"))
        val mismatchRes = runCatching {
            bus.awaitCallback(expectedProvider = "facebook", expectedState = "expected-state", timeoutMs = 1_000L)
        }
        assertTrue(mismatchRes.isFailure)
        assertTrue(mismatchRes.exceptionOrNull()?.message.orEmpty().contains("state", ignoreCase = true))

        // 4. DefaultSocialAuthClient flows (Google PKCE fallback, Apple, Facebook)
        val server = TestHttpStub { req ->
            when {
                req.method == "POST" && req.path == "/v1/auth/google" -> {
                    val j = MiniJson.parseObject(req.body)
                    assertEquals("g-code-fallback", j["code"])
                    assertFalse(j["code_verifier"]?.toString().isNullOrBlank())
                    TestHttpResponse(
                        200,
                        "application/json",
                        """{"access_token":"g-jwt","refresh_token":"g-rt","user_id":11,"display_name":"G","age_verified_18_plus":true,"is_new_user":false,"provider":"google"}""".toByteArray(),
                    )
                }
                req.method == "POST" && req.path == "/v1/auth/apple" -> {
                    val j = MiniJson.parseObject(req.body)
                    assertEquals("Ada Lovelace", j["full_name"])
                    TestHttpResponse(
                        200,
                        "application/json",
                        """{"access_token":"a-jwt","refresh_token":"a-rt","user_id":12,"display_name":"Ada Lovelace","age_verified_18_plus":false,"is_new_user":true,"provider":"apple"}""".toByteArray(),
                    )
                }
                req.method == "POST" && req.path == "/v1/auth/facebook" -> {
                    val j = MiniJson.parseObject(req.body)
                    assertEquals("fb-code-1", j["code"])
                    TestHttpResponse(
                        200,
                        "application/json",
                        """{"access_token":"fb-jwt","refresh_token":"fb-rt","user_id":13,"display_name":"FB","age_verified_18_plus":true,"is_new_user":false,"provider":"facebook"}""".toByteArray(),
                    )
                }
                else -> TestHttpResponse(404, "application/json", """{}""".toByteArray())
            }
        }

        try {
            val api = PokerApiClient()
            val testBus = SocialAuthCallbackBus()
            val launchedUrls = CopyOnWriteArrayList<String>()
            val testLauncher = object : SocialAuthBrowserLauncher {
                override fun launch(url: String) {
                    launchedUrls += url
                    val uri = URI(url)
                    val q = parseQuery(uri.rawQuery)
                    val state = q["state"].orEmpty()
                    when {
                        url.contains("accounts.google.com") -> {
                            testBus.dispatchUri("clubpoker://auth/google?code=g-code-fallback&state=$state")
                        }
                        url.contains("appleid.apple.com") -> {
                            testBus.dispatchUri(
                                "clubpoker://auth/apple?code=a-code-1&id_token=a-id-1&state=$state&user=%7B%22name%22%3A%7B%22firstName%22%3A%22Ada%22%2C%22lastName%22%3A%22Lovelace%22%7D%7D",
                            )
                        }
                        url.contains("facebook.com") -> {
                            testBus.dispatchUri("clubpoker://auth/facebook?code=fb-code-1&state=$state")
                        }
                    }
                }
            }

            val providers = AuthProvidersResponse(
                devLoginEnabled = true,
                google = com.example.clubpoker.data.GoogleProviderConfig(
                    enabled = true,
                    clientId = "g-web-id",
                    redirectUri = "${server.baseUrl}/v1/auth/google/callback",
                ),
                apple = com.example.clubpoker.data.AppleProviderConfig(
                    enabled = true,
                    serviceId = "com.example.clubpoker.signin",
                    redirectUri = "${server.baseUrl}/v1/auth/apple/callback",
                ),
                facebook = com.example.clubpoker.data.FacebookProviderConfig(
                    enabled = true,
                    appId = "123456",
                    redirectUri = "${server.baseUrl}/v1/auth/facebook/callback",
                    oauthSupported = true,
                ),
            )

            // Google falls back to Custom Tabs PKCE when Credential Manager reports NoCredentialException.
            val socialClient = DefaultSocialAuthClient(
                api = api,
                callbackBus = testBus,
                browserLauncher = testLauncher,
                credentialGoogleSignIn = { _, _ -> Result.failure(GoogleNoCredentialException("no account")) },
            )
            val gRes = socialClient.signInWithGoogle(server.baseUrl, providers).getOrThrow()
            assertEquals("g-jwt", gRes.accessToken)
            assertEquals(1, launchedUrls.size)

            // User cancellation on Credential Manager does NOT fall back to Custom Tabs.
            val cancellingClient = DefaultSocialAuthClient(
                api = api,
                callbackBus = testBus,
                browserLauncher = testLauncher,
                credentialGoogleSignIn = { _, _ -> Result.failure(GoogleSignInCancelledException("cancelled")) },
            )
            val cancelRes = cancellingClient.signInWithGoogle(server.baseUrl, providers)
            assertTrue(cancelRes.isFailure)
            assertEquals(1, launchedUrls.size)

            // Apple Sign-In flow
            val aRes = socialClient.signInWithApple(server.baseUrl, providers).getOrThrow()
            assertEquals("a-jwt", aRes.accessToken)
            assertFalse(aRes.ageVerified)

            // Age Gate -> post-18+ refresh upgrades token in AuthFlowReducer
            val outcome = AuthFlowReducer.handleAuthResponse(server.baseUrl, aRes)
            assertTrue(outcome is AuthOutcome.RequireAgeGate)
            val gateState = (outcome as AuthOutcome.RequireAgeGate).state
            val refreshedAuth = AuthResponse(
                accessToken = "a-jwt-age18",
                userId = 12L,
                displayName = "Ada Lovelace",
                ageVerified = true,
                isNewUser = false,
                refreshToken = "a-rt-rotated",
                expiresAtSecs = 4102444800L,
                sessionId = "sess_apple",
                provider = "apple",
            )
            val (afterGate, upgradedSession) = AuthFlowReducer.completeAgeConfirm(gateState, refreshedAuth)
            assertNull(afterGate.pendingAgeSession)
            assertNotNull(upgradedSession)
            assertEquals("a-jwt-age18", upgradedSession!!.accessToken)
            assertEquals("a-rt-rotated", upgradedSession.refreshToken)
            assertTrue(upgradedSession.ageVerified)
            assertNotEquals(aRes.accessToken, upgradedSession.accessToken)

            // Facebook Sign-In flow
            val fbRes = socialClient.signInWithFacebook(server.baseUrl, providers).getOrThrow()
            assertEquals("fb-jwt", fbRes.accessToken)
        } finally {
            server.close()
        }
    }

    @Test
    fun inFlightRefreshDoesNotOverwriteConcurrentSignOutServerSwitchOrRelogin() = runBlocking {
        val refreshEntered = CountDownLatch(1)
        val allowRefreshReturn = CountDownLatch(1)
        val statusToReturn = AtomicInteger(401)
        val server = TestHttpStub { req ->
            when {
                req.method == "POST" && req.path == "/v1/auth/refresh" -> {
                    refreshEntered.countDown()
                    assertTrue(allowRefreshReturn.await(5, TimeUnit.SECONDS))
                    val code = statusToReturn.get()
                    if (code == 200) {
                        TestHttpResponse(
                            200,
                            "application/json",
                            """
                            {
                              "access_token": "jwt-stale-200",
                              "expires_at_secs": 4102444800,
                              "refresh_token": "rt_stale_200",
                              "session_id": "sess_old",
                              "user_id": 10,
                              "display_name": "OldUser",
                              "age_verified_18_plus": true,
                              "is_new_user": false,
                              "provider": "google"
                            }
                            """.trimIndent().toByteArray(),
                        )
                    } else {
                        TestHttpResponse(
                            401,
                            "application/json",
                            """{"error":"invalid_refresh_token","message":"revoked"}""".toByteArray(),
                        )
                    }
                }
                else -> TestHttpResponse(404, "application/json", """{}""".toByteArray())
            }
        }

        try {
            val store = SessionStore(TestMemorySharedPreferences())
            val api = PokerApiClient()
            val manager = AuthSessionManager(store, api)
            api.attachSessionManager(manager)

            val invalidatedEvents = CopyOnWriteArrayList<Unit>()
            val collectorScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            collectorScope.launch {
                manager.sessionInvalidatedEvents.collect { invalidatedEvents += it }
            }

            // Case 1: In-flight 401 refresh during clearSession() + saveServerUrl(serverB)
            manager.updateSession(
                UserSession(
                    serverUrl = server.baseUrl,
                    accessToken = "jwt-old",
                    userId = 10L,
                    displayName = "OldUser",
                    ageVerified = true,
                    refreshToken = "rt_old",
                ),
            )
            statusToReturn.set(401)
            val refreshJob1 = async(Dispatchers.IO) {
                manager.refreshIfNeeded(failedAccessToken = "jwt-old", force = true)
            }
            assertTrue(refreshEntered.await(5, TimeUnit.SECONDS))

            val serverB = "https://server-b.example.com"
            manager.clearSession()
            manager.saveServerUrl(serverB)
            allowRefreshReturn.countDown()

            val res1 = refreshJob1.await()
            assertTrue(res1.isFailure)
            assertFalse(store.load().isSignedIn)
            assertEquals(serverB, store.load().serverUrl)
            assertFalse(manager.currentSession().isSignedIn)
            assertEquals(serverB, manager.currentSession().serverUrl)
            assertEquals(0, invalidatedEvents.size)

            // Case 2: In-flight 200 refresh during re-login (updateSession with new user) must NOT overwrite new user!
            val refreshEntered2 = CountDownLatch(1)
            val allowRefreshReturn2 = CountDownLatch(1)
            val server2 = TestHttpStub { req ->
                if (req.method == "POST" && req.path == "/v1/auth/refresh") {
                    refreshEntered2.countDown()
                    assertTrue(allowRefreshReturn2.await(5, TimeUnit.SECONDS))
                    TestHttpResponse(
                        200,
                        "application/json",
                        """
                        {
                          "access_token": "jwt-stale-from-user-1",
                          "expires_at_secs": 4102444800,
                          "refresh_token": "rt_stale_1",
                          "session_id": "sess_1",
                          "user_id": 10,
                          "display_name": "OldUser",
                          "age_verified_18_plus": true,
                          "is_new_user": false
                        }
                        """.trimIndent().toByteArray(),
                    )
                } else {
                    TestHttpResponse(404, "application/json", """{}""".toByteArray())
                }
            }

            try {
                manager.updateSession(
                    UserSession(
                        serverUrl = server2.baseUrl,
                        accessToken = "jwt-user-1",
                        userId = 10L,
                        displayName = "OldUser",
                        ageVerified = true,
                        refreshToken = "rt_user_1",
                    ),
                )
                val refreshJob2 = async(Dispatchers.IO) {
                    manager.refreshIfNeeded(failedAccessToken = "jwt-user-1", force = true)
                }
                assertTrue(refreshEntered2.await(5, TimeUnit.SECONDS))

                val newSession = UserSession(
                    serverUrl = server2.baseUrl,
                    accessToken = "jwt-user-2",
                    userId = 20L,
                    displayName = "NewUser",
                    ageVerified = true,
                    refreshToken = "rt_user_2",
                )
                manager.updateSession(newSession)
                allowRefreshReturn2.countDown()

                val res2 = refreshJob2.await()
                assertTrue(res2.isFailure)
                assertEquals("jwt-user-2", store.load().accessToken)
                assertEquals(20L, store.load().userId)
                assertEquals("rt_user_2", store.load().refreshToken)
                assertEquals("jwt-user-2", manager.currentSession().accessToken)
            } finally {
                server2.close()
            }

            collectorScope.cancel()
        } finally {
            server.close()
        }
    }

    @Test
    fun cancellingOneRefreshCallerDoesNotFailSharedRefreshForOtherCallers() = runBlocking {
        val refreshEntered = CountDownLatch(1)
        val allowRefreshReturn = CountDownLatch(1)
        val server = TestHttpStub { req ->
            if (req.method == "POST" && req.path == "/v1/auth/refresh") {
                refreshEntered.countDown()
                assertTrue(allowRefreshReturn.await(5, TimeUnit.SECONDS))
                TestHttpResponse(
                    200,
                    "application/json",
                    """
                    {
                      "access_token": "jwt-rotated-shared",
                      "expires_at_secs": 4102444800,
                      "refresh_token": "rt_rotated_shared",
                      "session_id": "sess_shared",
                      "user_id": 42,
                      "display_name": "SharedUser",
                      "age_verified_18_plus": true,
                      "is_new_user": false
                    }
                    """.trimIndent().toByteArray(),
                )
            } else {
                TestHttpResponse(404, "application/json", """{}""".toByteArray())
            }
        }
        try {
            val store = SessionStore(TestMemorySharedPreferences())
            val api = PokerApiClient()
            val manager = AuthSessionManager(store, api)
            api.attachSessionManager(manager)
            manager.updateSession(
                UserSession(
                    serverUrl = server.baseUrl,
                    accessToken = "jwt-stale",
                    userId = 42L,
                    displayName = "SharedUser",
                    ageVerified = true,
                    refreshToken = "rt_old",
                ),
            )

            val caller1 = async(Dispatchers.IO) {
                manager.refreshIfNeeded(failedAccessToken = "jwt-stale", force = true)
            }
            assertTrue(refreshEntered.await(5, TimeUnit.SECONDS))
            val caller2 = async(Dispatchers.IO) {
                manager.refreshIfNeeded(failedAccessToken = "jwt-stale", force = true)
            }
            delay(50L)
            // Cancel the caller that initiated the single-flight refresh.
            caller1.cancel()
            allowRefreshReturn.countDown()

            val res2 = caller2.await()
            assertTrue("Expected second caller to succeed even though first caller was cancelled", res2.isSuccess)
            assertEquals("jwt-rotated-shared", res2.getOrThrow().accessToken)
            assertEquals("jwt-rotated-shared", store.load().accessToken)
        } finally {
            server.close()
        }
    }

    @Test
    fun googlePkceFallbackPrefersWebClientIdOverAndroidClientIdForHttpsRedirect() = runBlocking {
        val recordedBodies = CopyOnWriteArrayList<String>()
        val server = TestHttpStub { req ->
            if (req.method == "POST" && req.path == "/v1/auth/google") {
                recordedBodies += req.body
                TestHttpResponse(
                    200,
                    "application/json",
                    """{"access_token":"g-jwt-web","refresh_token":"g-rt-web","user_id":42,"display_name":"WebUser","age_verified_18_plus":true,"is_new_user":false,"provider":"google"}""".toByteArray(),
                )
            } else {
                TestHttpResponse(404, "application/json", """{}""".toByteArray())
            }
        }

        try {
            val api = PokerApiClient()
            val testBus = SocialAuthCallbackBus()
            val launchedUrls = CopyOnWriteArrayList<String>()
            val testLauncher = object : SocialAuthBrowserLauncher {
                override fun launch(url: String) {
                    launchedUrls += url
                    val q = parseQuery(URI(url).rawQuery)
                    val state = q["state"].orEmpty()
                    testBus.dispatchUri("clubpoker://auth/google?code=web-code-1&state=$state")
                }
            }
            val providers = AuthProvidersResponse(
                devLoginEnabled = true,
                google = com.example.clubpoker.data.GoogleProviderConfig(
                    enabled = true,
                    clientId = "web-id",
                    androidClientId = "android-id",
                    redirectUri = "${server.baseUrl}/v1/auth/google/callback",
                ),
            )
            val socialClient = DefaultSocialAuthClient(
                api = api,
                callbackBus = testBus,
                browserLauncher = testLauncher,
                credentialGoogleSignIn = { _, _ -> Result.failure(GoogleNoCredentialException("no account")) },
            )

            val res = socialClient.signInWithGoogle(server.baseUrl, providers).getOrThrow()
            assertEquals("g-jwt-web", res.accessToken)
            assertEquals(1, launchedUrls.size)

            val authParams = parseQuery(URI(launchedUrls.single()).rawQuery)
            assertEquals("web-id", authParams["client_id"])
            assertEquals("${server.baseUrl}/v1/auth/google/callback", authParams["redirect_uri"])

            val reqJson = MiniJson.parseObject(recordedBodies.single())
            assertEquals("web-id", reqJson["client_id"])
            assertEquals("web-code-1", reqJson["code"])
        } finally {
            server.close()
        }
    }

    @Test
    fun phoneAuthEndpointsContractsErrorsAndNMinus1ProvidersFallback() = runBlocking {
        val includePhoneInProviders = AtomicInteger(1)
        val server = TestHttpStub { req ->
            when {
                req.method == "GET" && req.path == "/v1/auth/providers" -> {
                    val body = if (includePhoneInProviders.get() == 1) {
                        """
                        {
                          "dev_login_enabled": false,
                          "google": { "enabled": false },
                          "apple": { "enabled": false },
                          "facebook": { "enabled": false },
                          "phone": {
                            "enabled": true,
                            "otp_length": 6,
                            "resend_cooldown_secs": 60,
                            "allowed_country_codes": ["1", "44", "91"],
                            "india_dlt_enabled": true,
                            "default_country_code": "1"
                          }
                        }
                        """.trimIndent()
                    } else {
                        """
                        {
                          "dev_login_enabled": false,
                          "google": { "enabled": false },
                          "apple": { "enabled": false },
                          "facebook": { "enabled": false }
                        }
                        """.trimIndent()
                    }
                    TestHttpResponse(200, "application/json", body.toByteArray())
                }
                req.method == "POST" && req.path == "/v1/auth/phone/request" -> {
                    val obj = MiniJson.parseObject(req.body)
                    when (obj["phone"]) {
                        "+14155552671" -> TestHttpResponse(
                            200,
                            "application/json",
                            """{"sent":true,"phone_masked":"+1••••••2671","expires_in_secs":300,"resend_cooldown_secs":60}""".toByteArray(),
                        )
                        "+919876543210" -> TestHttpResponse(
                            400,
                            "application/json",
                            """{"error":"phone_region_unsupported","message":"SMS verification is not currently available for +91 numbers."}""".toByteArray(),
                        )
                        "+14155550000" -> TestHttpResponse(
                            429,
                            "application/json",
                            """{"error":"rate_limited","message":"Too many attempts. Please try again in 42 seconds.","retry_after_secs":42}""".toByteArray(),
                        )
                        else -> TestHttpResponse(
                            400,
                            "application/json",
                            """{"error":"invalid_phone_number","message":"Please enter a valid phone number in international format."}""".toByteArray(),
                        )
                    }
                }
                req.method == "POST" && req.path == "/v1/auth/phone/verify" -> {
                    val obj = MiniJson.parseObject(req.body)
                    when (obj["code"]) {
                        "482910" -> TestHttpResponse(
                            200,
                            "application/json",
                            """
                            {
                              "access_token": "jwt-phone-1",
                              "expires_at_secs": 2000000900,
                              "refresh_token": "rt_phone_1",
                              "refresh_expires_at_secs": 2002592000,
                              "session_id": "sess_p_1",
                              "user_id": 501,
                              "display_name": "River Ace",
                              "age_verified_18_plus": false,
                              "is_new_user": true,
                              "avatar_id": null,
                              "provider": "phone_e164"
                            }
                            """.trimIndent().toByteArray(),
                        )
                        "000000" -> TestHttpResponse(
                            400,
                            "application/json",
                            """{"error":"invalid_otp_code","message":"Invalid verification code. Please check and try again."}""".toByteArray(),
                        )
                        "111111" -> TestHttpResponse(
                            400,
                            "application/json",
                            """{"error":"otp_expired","message":"Your verification code has expired. Please request a new one."}""".toByteArray(),
                        )
                        else -> TestHttpResponse(
                            429,
                            "application/json",
                            """{"error":"otp_locked_out","message":"Too many failed verification attempts. Please try again in 900 seconds.","retry_after_secs":900}""".toByteArray(),
                        )
                    }
                }
                req.method == "POST" && req.path == "/v1/auth/phone/link" -> {
                    assertEquals("Bearer jwt-phone-1", req.authorization)
                    val obj = MiniJson.parseObject(req.body)
                    if (obj["phone"] == "+14155552671") {
                        TestHttpResponse(
                            200,
                            "application/json",
                            """{"linked":true,"user_id":501,"phone_masked":"+1••••••2671"}""".toByteArray(),
                        )
                    } else {
                        TestHttpResponse(
                            409,
                            "application/json",
                            """{"error":"provider_already_bound","message":"This phone number or sign-in account is already linked."}""".toByteArray(),
                        )
                    }
                }
                else -> TestHttpResponse(404, "application/json", """{}""".toByteArray())
            }
        }

        try {
            val api = PokerApiClient()

            // N server provider discovery
            val providers = api.getAuthProviders(server.baseUrl).getOrThrow()
            assertTrue(providers.phone.enabled)
            assertEquals(6, providers.phone.otpLength)
            assertEquals(60L, providers.phone.resendCooldownSecs)
            assertEquals(listOf("1", "44", "91"), providers.phone.allowedCountryCodes)
            assertTrue(providers.phone.indiaDltEnabled)
            assertEquals("1", providers.phone.defaultCountryCode)

            // N-1 server omits `phone` -> defaults enabled = false
            includePhoneInProviders.set(0)
            val legacyProviders = api.getAuthProviders(server.baseUrl).getOrThrow()
            assertFalse(legacyProviders.phone.enabled)

            // OTP request success
            val dispatch = api.requestPhoneOtp(server.baseUrl, "+14155552671").getOrThrow()
            assertTrue(dispatch.sent)
            assertEquals("+1••••••2671", dispatch.phoneMasked)
            assertEquals(300L, dispatch.expiresInSecs)
            assertEquals(60L, dispatch.resendCooldownSecs)

            // OTP request errors (region unsupported, rate_limited + retryAfterSecs, invalid)
            val regionErr = api.requestPhoneOtp(server.baseUrl, "+919876543210").exceptionOrNull() as ApiHttpException
            assertEquals("phone_region_unsupported", regionErr.errorCode)
            assertTrue(regionErr.userFriendlyMessage().contains("+91"))

            val rateErr = api.requestPhoneOtp(server.baseUrl, "+14155550000").exceptionOrNull() as ApiHttpException
            assertEquals(429, rateErr.statusCode)
            assertEquals(42L, rateErr.retryAfterSecs)
            assertTrue(rateErr.userFriendlyMessage().contains("42 seconds"))

            val invalidErr = api.requestPhoneOtp(server.baseUrl, "bad").exceptionOrNull() as ApiHttpException
            assertEquals("invalid_phone_number", invalidErr.errorCode)
            assertEquals("Please enter a valid phone number in international format.", invalidErr.userFriendlyMessage())

            // OTP verify success -> RequireAgeGate for new user
            val auth = api.verifyPhoneOtp(server.baseUrl, "+14155552671", "482910").getOrThrow()
            assertEquals("jwt-phone-1", auth.accessToken)
            assertEquals("phone_e164", auth.provider)
            assertFalse(auth.ageVerified)
            val outcome = AuthFlowReducer.handleAuthResponse(server.baseUrl, auth)
            assertTrue(outcome is AuthOutcome.RequireAgeGate)

            // OTP verify errors: invalid, expired, locked_out
            val badOtp = api.verifyPhoneOtp(server.baseUrl, "+14155552671", "000000").exceptionOrNull() as ApiHttpException
            assertEquals("invalid_otp_code", badOtp.errorCode)
            assertEquals("Invalid verification code. Please check and try again.", badOtp.userFriendlyMessage())

            val expOtp = api.verifyPhoneOtp(server.baseUrl, "+14155552671", "111111").exceptionOrNull() as ApiHttpException
            assertEquals("otp_expired", expOtp.errorCode)
            assertEquals("Your verification code has expired. Please request a new one.", expOtp.userFriendlyMessage())

            val lockedOtp = api.verifyPhoneOtp(server.baseUrl, "+14155552671", "222222").exceptionOrNull() as ApiHttpException
            assertEquals("otp_locked_out", lockedOtp.errorCode)
            assertEquals(900L, lockedOtp.retryAfterSecs)
            assertTrue(lockedOtp.userFriendlyMessage().contains("900 seconds"))

            // Phone link success & 409 conflict
            val linkRes = api.linkPhoneOtp(server.baseUrl, "jwt-phone-1", "+14155552671", "482910").getOrThrow()
            assertTrue(linkRes.linked)
            assertEquals(501L, linkRes.userId)
            assertEquals("+1••••••2671", linkRes.phoneMasked)

            val conflictErr = api.linkPhoneOtp(server.baseUrl, "jwt-phone-1", "+14155559999", "482910").exceptionOrNull() as ApiHttpException
            assertEquals(409, conflictErr.statusCode)
            assertEquals("provider_already_bound", conflictErr.errorCode)
            assertEquals("This phone number or sign-in account is already linked.", conflictErr.userFriendlyMessage())
        } finally {
            server.close()
        }
    }

    @Test
    fun phoneAuthReducerFiltersCountriesNormalizesE164TracksDeadlineAndResets() {
        // 1. E.164 normalization, calling code extraction, and masking
        assertEquals("+14155552671", normalizeE164Phone(" +1 (415) 555-2671 "))
        assertEquals("+919876543210", normalizeE164Phone("+91 98765-43210"))
        assertNull(normalizeE164Phone("4155552671"))
        assertNull(normalizeE164Phone("+11123456789")) // NANPA exchange cannot start with 1
        assertNull(normalizeE164Phone("+911234567890")) // India mobile must start with 6-9
        assertEquals("971", extractPhoneCallingCode("+971501234567"))
        assertEquals("1", extractPhoneCallingCode("+14155552671"))
        assertEquals("+1••••••2671", maskPhoneE164("+14155552671"))
        assertEquals("+1••••67", maskPhoneE164("+1234567"))

        // 2. Country filtering + India DLT gating + defaultCountryCode
        val noDltConfig = PhoneProviderConfig(
            enabled = true,
            allowedCountryCodes = listOf("1", "91", "44"),
            indiaDltEnabled = false,
            defaultCountryCode = "44",
        )
        val filtered = PhoneAuthReducer.availableCountries(noDltConfig)
        assertEquals(listOf("1", "44"), filtered.map { it.callingCode })
        assertTrue(filtered.none { it.callingCode == "91" })

        var state = PhoneAuthReducer.syncProviderConfig(PhoneAuthState(), noDltConfig)
        assertEquals("44", state.selectedCountry.callingCode)

        // 3. Pasted `+`-prefixed E.164 does NOT double-prepend selected calling code (`+44`)
        state = PhoneAuthReducer.onPhoneInputChanged(state, "+1 (415) 555-2671")
        val (e164, err) = PhoneAuthReducer.validateForRequest(state, noDltConfig)
        assertNull(err)
        assertEquals("+14155552671", e164)

        // Pasted +91 when indiaDltEnabled == false is rejected cleanly
        val pastedInState = PhoneAuthReducer.onPhoneInputChanged(state, "+919876543210")
        val (inE164, inErr) = PhoneAuthReducer.validateForRequest(pastedInState, noDltConfig)
        assertNull(inE164)
        assertNotNull(inErr)

        // 4. National input prepends selected calling code
        state = PhoneAuthReducer.onPhoneInputChanged(state, "20 7946 0958")
        val (ukE164, ukErr) = PhoneAuthReducer.validateForRequest(state, noDltConfig)
        assertNull(ukErr)
        assertEquals("+442079460958", ukE164)

        // 5. Elapsed-realtime deadline countdown survives app backgrounding
        state = PhoneAuthReducer.startRequestCode(state)
        state = PhoneAuthReducer.completeRequestCode(
            state = state,
            e164 = "+442079460958",
            response = com.example.clubpoker.data.PhoneOtpDispatchResponse(
                sent = true,
                phoneMasked = "+44••••••0958",
                expiresInSecs = 300L,
                resendCooldownSecs = 60L,
            ),
            nowElapsedMs = 10_000L,
        )
        assertEquals(PhoneAuthStep.ENTER_CODE, state.step)
        assertEquals(60, PhoneAuthReducer.remainingResendSecs(state, 10_000L))
        assertEquals(15, PhoneAuthReducer.remainingResendSecs(state, 55_000L))
        assertEquals(0, PhoneAuthReducer.remainingResendSecs(state, 70_000L))

        // OTP input filters non-digits and caps at otpLength
        state = PhoneAuthReducer.onOtpChanged(state, "48a29-1099")
        assertEquals("482910", state.otpCode)

        // 6. Server URL change resets PhoneAuthState cleanly
        val reset = PhoneAuthReducer.resetForServerChange(noDltConfig)
        assertEquals(PhoneAuthStep.ENTER_PHONE, reset.step)
        assertEquals("", reset.phoneInput)
        assertEquals("", reset.otpCode)
        assertEquals("", reset.submittedE164)
        assertNull(reset.errorMessage)
        assertNull(reset.resendDeadlineElapsedMs)
        assertEquals("44", reset.selectedCountry.callingCode)
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = linkedMapOf<String, String>()
        for (pair in rawQuery.split('&')) {
            val eq = pair.indexOf('=')
            if (eq > 0) {
                val k = URLDecoder.decode(pair.substring(0, eq), "UTF-8")
                val v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                map[k] = v
            }
        }
        return map
    }

    private fun makeFakeJwt(expEpochSecs: Long): String {
        val header = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"sub":42,"exp":$expEpochSecs}""".toByteArray())
        return "$header.$payload.fakesig"
    }

    private fun extractJoinOrResumeJwt(bytes: ByteArray): String? {
        // ClientEnvelope: field 1 = client_msg_id, field 2 = JoinOrResume { field 1=table_id, field 2=auth_jwt }
        var pos = 0
        while (pos < bytes.size) {
            val tag = readVarint(bytes, pos)
            pos = tag.nextPos
            val field = (tag.value ushr 3).toInt()
            val wire = (tag.value and 0x7L).toInt()
            when (wire) {
                0 -> pos = readVarint(bytes, pos).nextPos
                2 -> {
                    val len = readVarint(bytes, pos)
                    val start = len.nextPos
                    val end = start + len.value.toInt()
                    if (field == 2) {
                        return extractField2String(bytes.copyOfRange(start, end))
                    }
                    pos = end
                }
                else -> return null
            }
        }
        return null
    }

    private fun extractField2String(sub: ByteArray): String? {
        var pos = 0
        while (pos < sub.size) {
            val tag = readVarint(sub, pos)
            pos = tag.nextPos
            val field = (tag.value ushr 3).toInt()
            val wire = (tag.value and 0x7L).toInt()
            when (wire) {
                0 -> pos = readVarint(sub, pos).nextPos
                2 -> {
                    val len = readVarint(sub, pos)
                    val start = len.nextPos
                    val end = start + len.value.toInt()
                    if (field == 2) {
                        return sub.copyOfRange(start, end).toString(Charsets.UTF_8)
                    }
                    pos = end
                }
                else -> return null
            }
        }
        return null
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
}

private data class TestHttpRequest(
    val method: String,
    val path: String,
    val query: String?,
    val authorization: String?,
    val body: String,
)

private data class TestHttpResponse(
    val status: Int,
    val contentType: String,
    val body: ByteArray,
)

private class TestHttpStub(
    private val handler: (TestHttpRequest) -> TestHttpResponse,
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
                        val req = readHttpRequest(s.getInputStream()) ?: return@runCatching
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

    private fun readHttpRequest(input: InputStream): TestHttpRequest? {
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
        val lines = headerBytes.toString(Charsets.UTF_8.name()).split("\r\n").filter { it.isNotEmpty() }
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
        return TestHttpRequest(method, path, query, authorization, bodyBytes.copyOf(read).toString(Charsets.UTF_8))
    }

    override fun close() {
        running = false
        runCatching { server.close() }
        worker.join(500)
    }
}

private class TestWebSocketStub(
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
            out.write(0x82)
            when {
                payload.size < 126 -> out.write(payload.size)
                payload.size <= 65535 -> {
                    out.write(126)
                    out.write((payload.size ushr 8) and 0xFF)
                    out.write(payload.size and 0xFF)
                }
                else -> error("Payload too large")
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

private class TestMemorySharedPreferences : SharedPreferences {
    private val map = linkedMapOf<String, Any?>()

    @Synchronized override fun getAll(): MutableMap<String, *> = LinkedHashMap(map)
    @Synchronized override fun getString(key: String?, defValue: String?): String? = (map[key] as? String) ?: defValue
    @Suppress("UNCHECKED_CAST")
    @Synchronized override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (map[key] as? MutableSet<String>) ?: defValues
    @Synchronized override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
    @Synchronized override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
    @Synchronized override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
    @Synchronized override fun getBoolean(key: String?, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
    @Synchronized override fun contains(key: String?): Boolean = map.containsKey(key)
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
            synchronized(this@TestMemorySharedPreferences) {
                if (clear) map.clear()
                removals.forEach { map.remove(it) }
                pending.forEach { (k, v) ->
                    if (v == null) map.remove(k) else map[k] = v
                }
            }
        }
    }
}
