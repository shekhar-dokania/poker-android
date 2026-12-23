package com.example.clubpoker

import android.app.Activity
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.Purchase.PurchaseState
import com.example.clubpoker.billing.GooglePlayBillingManager
import com.example.clubpoker.billing.PLAY_BILLING_SKUS
import com.example.clubpoker.billing.PlayBillingGateway
import com.example.clubpoker.billing.PlayBillingOpResult
import com.example.clubpoker.billing.PlayPurchaseRecord
import com.example.clubpoker.billing.PlayPurchaseUpdate
import com.example.clubpoker.billing.PlayQueryProductsResult
import com.example.clubpoker.billing.PlayQueryPurchasesResult
import com.example.clubpoker.billing.StoreProductInfo
import com.example.clubpoker.billing.StorePurchaseResult
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.UserSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList

class PlayBillingManagerTest {

    private class FakePlayBillingGateway : PlayBillingGateway {
        var connectResult = PlayBillingOpResult(BillingResponseCode.OK, "")
        var productsResult = PlayQueryProductsResult(
            responseCode = BillingResponseCode.OK,
            debugMessage = "",
            products = listOf(
                StoreProductInfo("pack_starter_10", "$4.99", "USD"),
                StoreProductInfo("pack_regular_45", "$14.99", "USD"),
                StoreProductInfo("pack_club_125", "$29.99", "USD"),
            ),
        )
        var purchasesResult = PlayQueryPurchasesResult(BillingResponseCode.OK, "", emptyList())
        var consumeResult = PlayBillingOpResult(BillingResponseCode.OK, "")
        var onFlowLaunch: suspend (String) -> PlayBillingOpResult = {
            PlayBillingOpResult(BillingResponseCode.OK, "")
        }

        val events = CopyOnWriteArrayList<String>()
        val consumedTokens = CopyOnWriteArrayList<String>()
        var queryPurchasesCalls = 0
        private var updateHandler: ((PlayPurchaseUpdate) -> Unit)? = null

        override suspend fun ensureConnected(): PlayBillingOpResult = connectResult

        override suspend fun queryProductDetails(skus: List<String>): PlayQueryProductsResult {
            events += "query_products:${skus.joinToString(",")}"
            return productsResult
        }

        override suspend fun launchBillingFlow(
            activity: Activity,
            sku: String,
            obfuscatedAccountId: String,
        ): PlayBillingOpResult =
            error("Use launchPurchaseWithLauncher in JVM unit tests")

        override suspend fun queryInAppPurchases(): PlayQueryPurchasesResult {
            queryPurchasesCalls++
            events += "query_purchases"
            return purchasesResult
        }

        override suspend fun consumePurchase(purchaseToken: String): PlayBillingOpResult {
            consumedTokens += purchaseToken
            events += "consume:$purchaseToken"
            return consumeResult
        }

        override fun setPurchaseUpdateHandler(handler: (PlayPurchaseUpdate) -> Unit) {
            updateHandler = handler
        }

        fun emitUpdate(update: PlayPurchaseUpdate) {
            updateHandler?.invoke(update)
        }
    }

    private data class RecordedReceiptReq(
        val authorization: String?,
        val body: Map<String, Any?>,
    )

    private class LocalReceiptStub(
        private val handler: suspend (RecordedReceiptReq) -> Pair<Int, String>,
    ) : AutoCloseable {
        private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val baseUrl: String = "http://127.0.0.1:${server.localPort}"
        val requests = CopyOnWriteArrayList<RecordedReceiptReq>()
        @Volatile private var running = true

        private val worker = Thread {
            while (running) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                Thread {
                    sock.use { s ->
                        runCatching {
                            val req = readRequest(s.getInputStream()) ?: return@runCatching
                            requests += req
                            val (status, json) = runBlocking { handler(req) }
                            val bodyBytes = json.toByteArray(Charsets.UTF_8)
                            val out = s.getOutputStream()
                            val hdr = "HTTP/1.1 $status OK\r\n" +
                                "Content-Type: application/json\r\n" +
                                "Content-Length: ${bodyBytes.size}\r\n" +
                                "Connection: close\r\n\r\n"
                            out.write(hdr.toByteArray(Charsets.US_ASCII))
                            out.write(bodyBytes)
                            out.flush()
                        }
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        private fun readRequest(input: InputStream): RecordedReceiptReq? {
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
            var len = 0
            var auth: String? = null
            for (line in lines.drop(1)) {
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val k = line.substring(0, idx).trim()
                    val v = line.substring(idx + 1).trim()
                    if (k.equals("Content-Length", ignoreCase = true)) len = v.toIntOrNull() ?: 0
                    if (k.equals("Authorization", ignoreCase = true)) auth = v
                }
            }
            val buf = ByteArray(len)
            var off = 0
            while (off < len) {
                val n = input.read(buf, off, len - off)
                if (n <= 0) break
                off += n
            }
            val parsed = MiniJson.parseObject(buf.copyOf(off).toString(Charsets.UTF_8))
            return RecordedReceiptReq(auth, parsed)
        }

        override fun close() {
            running = false
            runCatching { server.close() }
            worker.join(500)
        }
    }

    private fun signedInSession(baseUrl: String) = UserSession(
        serverUrl = baseUrl,
        accessToken = "jwt-play-test",
        userId = 42L,
        displayName = "HostPlayer",
        ageVerified = true,
    )

    @Test
    fun queryProductDetailsUpdatesStateFlowAndHandlesUnavailableStore() = runBlocking {
        val gateway = FakePlayBillingGateway()
        val manager = GooglePlayBillingManager(PokerApiClient(), gateway)
        try {
            val loaded = manager.queryProductDetails()
            assertEquals(3, loaded.size)
            assertEquals("$4.99", manager.products.value["pack_starter_10"]?.formattedPrice)
            assertEquals("$14.99", manager.products.value["pack_regular_45"]?.formattedPrice)
            assertEquals("$29.99", manager.products.value["pack_club_125"]?.formattedPrice)
            assertEquals(
                listOf("query_products:${PLAY_BILLING_SKUS.joinToString(",")}"),
                gateway.events.toList(),
            )

            // Unavailable billing service returns Unavailable when products are empty
            val offlineGateway = FakePlayBillingGateway().apply {
                connectResult = PlayBillingOpResult(BillingResponseCode.BILLING_UNAVAILABLE, "No Play Store")
            }
            val offlineManager = GooglePlayBillingManager(PokerApiClient(), offlineGateway)
            try {
                val res = offlineManager.launchPurchaseWithLauncher(
                    session = signedInSession("http://127.0.0.1:8443"),
                    sku = "pack_starter_10",
                ) { _, _ ->
                    PlayBillingOpResult(BillingResponseCode.OK, "")
                }
                assertEquals(StorePurchaseResult.Unavailable, res)
            } finally {
                offlineManager.close()
            }
        } finally {
            manager.close()
        }
    }

    @Test
    fun receiptConfirmationPrecedesConsumeAsyncAndSubmitsGooglePlayPayload() = runBlocking {
        val gateway = FakePlayBillingGateway()
        val stub = LocalReceiptStub { req ->
            gateway.events += "server_receipt:${req.body["payload_token"]}"
            200 to """
                {
                  "owner_id": 42,
                  "provider": "google_play",
                  "product_sku": "${req.body["product_sku"]}",
                  "external_tx_id": "${req.body["external_tx_id"]}",
                  "credited_centi_credits": 4500,
                  "new_balance_centi_credits": 4900,
                  "already_processed": false
                }
            """.trimIndent()
        }
        val manager = GooglePlayBillingManager(PokerApiClient(), gateway)
        try {
            manager.queryProductDetails()
            gateway.events.clear()

            val capturedAccountIds = CopyOnWriteArrayList<String>()
            val result = manager.launchPurchaseWithLauncher(
                session = signedInSession(stub.baseUrl),
                sku = "pack_regular_45",
            ) { sku, obfuscatedAccountId ->
                capturedAccountIds += obfuscatedAccountId
                gateway.emitUpdate(
                    PlayPurchaseUpdate(
                        responseCode = BillingResponseCode.OK,
                        debugMessage = "",
                        purchases = listOf(
                            PlayPurchaseRecord(
                                products = listOf(sku),
                                purchaseToken = "tok-gp-45",
                                orderId = "GPA.1111-2222-3333",
                                purchaseState = PurchaseState.PURCHASED,
                            ),
                        ),
                    ),
                )
                PlayBillingOpResult(BillingResponseCode.OK, "")
            }

            assertTrue(result is StorePurchaseResult.Success)
            val resp = (result as StorePurchaseResult.Success).response
            assertEquals("google_play", resp.provider)
            assertEquals(4500L, resp.creditedCentiCredits)
            assertEquals(4900L, resp.newBalanceCentiCredits)

            assertEquals(
                listOf(com.example.clubpoker.billing.deriveObfuscatedAccountId(42L)),
                capturedAccountIds.toList(),
            )
            // Verify server receipt came strictly BEFORE consumeAsync
            assertEquals(
                listOf("server_receipt:tok-gp-45", "consume:tok-gp-45"),
                gateway.events.toList(),
            )
            assertEquals(1, stub.requests.size)
            val req = stub.requests.single()
            assertEquals("Bearer jwt-play-test", req.authorization)
            assertEquals("google_play", req.body["provider"])
            assertEquals("GPA.1111-2222-3333", req.body["external_tx_id"])
            assertEquals("pack_regular_45", req.body["product_sku"])
            assertEquals("tok-gp-45", req.body["payload_token"])
        } finally {
            manager.close()
            stub.close()
        }
    }

    @Test
    fun serverReceiptFailureNeverCallsConsumeAsync() = runBlocking {
        val gateway = FakePlayBillingGateway()
        val stub = LocalReceiptStub {
            500 to """{"error":"verification_failed","message":"Google Play API timeout"}"""
        }
        val manager = GooglePlayBillingManager(PokerApiClient(), gateway)
        try {
            manager.queryProductDetails()

            val result = manager.launchPurchaseWithLauncher(
                session = signedInSession(stub.baseUrl),
                sku = "pack_starter_10",
            ) { sku, _ ->
                gateway.emitUpdate(
                    PlayPurchaseUpdate(
                        responseCode = BillingResponseCode.OK,
                        debugMessage = "",
                        purchases = listOf(
                            PlayPurchaseRecord(
                                products = listOf(sku),
                                purchaseToken = "tok-unconfirmed",
                                orderId = null,
                                purchaseState = PurchaseState.PURCHASED,
                            ),
                        ),
                    ),
                )
                PlayBillingOpResult(BillingResponseCode.OK, "")
            }

            assertTrue(result is StorePurchaseResult.Error)
            assertTrue(gateway.consumedTokens.isEmpty())
            assertEquals(1, stub.requests.size)
            // When orderId is null/blank, external_tx_id falls back to purchaseToken
            assertEquals("tok-unconfirmed", stub.requests.single().body["external_tx_id"])
        } finally {
            manager.close()
            stub.close()
        }
    }

    @Test
    fun itemAlreadyOwnedRecoversViaQueryPurchasesAndConsumesAfterServerAck() = runBlocking {
        val gateway = FakePlayBillingGateway().apply {
            purchasesResult = PlayQueryPurchasesResult(
                responseCode = BillingResponseCode.OK,
                debugMessage = "",
                purchases = listOf(
                    PlayPurchaseRecord(
                        products = listOf("pack_club_125"),
                        purchaseToken = "tok-owned-125",
                        orderId = "GPA.9999-0000-1111",
                        purchaseState = PurchaseState.PURCHASED,
                    ),
                ),
            )
        }
        val stub = LocalReceiptStub { req ->
            gateway.events += "server_receipt:${req.body["payload_token"]}"
            200 to """
                {
                  "owner_id": 42,
                  "provider": "google_play",
                  "product_sku": "pack_club_125",
                  "external_tx_id": "GPA.9999-0000-1111",
                  "credited_centi_credits": 12500,
                  "new_balance_centi_credits": 12900,
                  "already_processed": false
                }
            """.trimIndent()
        }
        val manager = GooglePlayBillingManager(PokerApiClient(), gateway)
        try {
            manager.queryProductDetails()
            gateway.events.clear()

            val result = manager.launchPurchaseWithLauncher(
                session = signedInSession(stub.baseUrl),
                sku = "pack_club_125",
            ) { _, _ ->
                PlayBillingOpResult(BillingResponseCode.ITEM_ALREADY_OWNED, "Already owned")
            }

            assertTrue(result is StorePurchaseResult.Success)
            assertEquals(12500L, (result as StorePurchaseResult.Success).response.creditedCentiCredits)
            assertEquals(
                listOf("query_purchases", "server_receipt:tok-owned-125", "consume:tok-owned-125"),
                gateway.events.toList(),
            )
        } finally {
            manager.close()
            stub.close()
        }
    }

    @Test
    fun startupRecoveryIsAuthGatedAndConsumesOnlyConfirmedPurchasedItems() = runBlocking {
        val gateway = FakePlayBillingGateway().apply {
            purchasesResult = PlayQueryPurchasesResult(
                responseCode = BillingResponseCode.OK,
                debugMessage = "",
                purchases = listOf(
                    PlayPurchaseRecord(
                        products = listOf("pack_starter_10"),
                        purchaseToken = "tok-recover-ok",
                        orderId = "GPA.1000",
                        purchaseState = PurchaseState.PURCHASED,
                    ),
                    PlayPurchaseRecord(
                        products = listOf("pack_regular_45"),
                        purchaseToken = "tok-recover-pending",
                        orderId = "GPA.2000",
                        purchaseState = PurchaseState.PENDING,
                    ),
                    PlayPurchaseRecord(
                        products = listOf("pack_club_125"),
                        purchaseToken = "tok-recover-fail",
                        orderId = "GPA.3000",
                        purchaseState = PurchaseState.PURCHASED,
                    ),
                ),
            )
        }
        val stub = LocalReceiptStub { req ->
            if (req.body["payload_token"] == "tok-recover-ok") {
                200 to """
                    {
                      "owner_id": 42,
                      "provider": "google_play",
                      "product_sku": "pack_starter_10",
                      "external_tx_id": "GPA.1000",
                      "credited_centi_credits": 1000,
                      "new_balance_centi_credits": 1400,
                      "already_processed": false
                    }
                """.trimIndent()
            } else {
                400 to """{"error":"invalid_receipt","message":"rejected"}"""
            }
        }
        val manager = GooglePlayBillingManager(PokerApiClient(), gateway)
        try {
            // 1. Signed-out or unverified sessions must NOT query purchases or hit backend
            assertTrue(
                manager.recoverUnconsumedPurchases(
                    UserSession(stub.baseUrl, "", 0L, "", ageVerified = false),
                ).isEmpty(),
            )
            assertTrue(
                manager.recoverUnconsumedPurchases(
                    UserSession(stub.baseUrl, "tok", 42L, "Host", ageVerified = false),
                ).isEmpty(),
            )
            assertEquals(0, gateway.queryPurchasesCalls)
            assertTrue(stub.requests.isEmpty())

            // 2. Authenticated & age-verified session recovers only PURCHASED items, skipping PENDING,
            // and consumes ONLY the server-confirmed token.
            val recovered = manager.recoverUnconsumedPurchases(signedInSession(stub.baseUrl))
            assertEquals(1, recovered.size)
            assertEquals("pack_starter_10", recovered.single().productSku)
            assertEquals(listOf("tok-recover-ok"), gateway.consumedTokens.toList())
            assertEquals(2, stub.requests.size) // PENDING item was never sent
        } finally {
            manager.close()
            stub.close()
        }
    }

    @Test
    fun inFlightPurchaseTokenDeduplicationPreventsConcurrentDoubleSubmit() = runBlocking {
        val receiptStarted = CompletableDeferred<Unit>()
        val releaseReceipt = CompletableDeferred<Unit>()

        val gateway = FakePlayBillingGateway().apply {
            purchasesResult = PlayQueryPurchasesResult(
                responseCode = BillingResponseCode.OK,
                debugMessage = "",
                purchases = listOf(
                    PlayPurchaseRecord(
                        products = listOf("pack_starter_10"),
                        purchaseToken = "tok-shared-dup",
                        orderId = "GPA.7777",
                        purchaseState = PurchaseState.PURCHASED,
                    ),
                ),
            )
        }
        val stub = LocalReceiptStub {
            receiptStarted.complete(Unit)
            releaseReceipt.await()
            200 to """
                {
                  "owner_id": 42,
                  "provider": "google_play",
                  "product_sku": "pack_starter_10",
                  "external_tx_id": "GPA.7777",
                  "credited_centi_credits": 1000,
                  "new_balance_centi_credits": 1400,
                  "already_processed": false
                }
            """.trimIndent()
        }
        val manager = GooglePlayBillingManager(PokerApiClient(), gateway)
        try {
            manager.queryProductDetails()
            val session = signedInSession(stub.baseUrl)

            val purchaseJob = async {
                manager.launchPurchaseWithLauncher(session, "pack_starter_10") { sku, _ ->
                    gateway.emitUpdate(
                        PlayPurchaseUpdate(
                            responseCode = BillingResponseCode.OK,
                            debugMessage = "",
                            purchases = listOf(
                                PlayPurchaseRecord(
                                    products = listOf(sku),
                                    purchaseToken = "tok-shared-dup",
                                    orderId = "GPA.7777",
                                    purchaseState = PurchaseState.PURCHASED,
                                ),
                            ),
                        ),
                    )
                    PlayBillingOpResult(BillingResponseCode.OK, "")
                }
            }

            receiptStarted.await()
            val concurrentRecovery = async {
                manager.recoverUnconsumedPurchases(session)
            }
            delay(50L)
            releaseReceipt.complete(Unit)

            val purchaseRes = purchaseJob.await()
            val recoveryRes = concurrentRecovery.await()

            assertTrue(purchaseRes is StorePurchaseResult.Success)
            assertTrue(recoveryRes.isEmpty())
            assertEquals(1, stub.requests.size)
            assertEquals(listOf("tok-shared-dup"), gateway.consumedTokens.toList())
        } finally {
            manager.close()
            stub.close()
        }
    }

    @Test
    fun pendingAndCancelledPurchasesDoNotSubmitReceiptsOrConsume() = runBlocking {
        val gateway = FakePlayBillingGateway()
        val stub = LocalReceiptStub {
            200 to "{}"
        }
        val manager = GooglePlayBillingManager(PokerApiClient(), gateway)
        try {
            manager.queryProductDetails()
            val session = signedInSession(stub.baseUrl)

            val pendingRes = manager.launchPurchaseWithLauncher(session, "pack_starter_10") { sku, _ ->
                gateway.emitUpdate(
                    PlayPurchaseUpdate(
                        responseCode = BillingResponseCode.OK,
                        debugMessage = "",
                        purchases = listOf(
                            PlayPurchaseRecord(
                                products = listOf(sku),
                                purchaseToken = "tok-pending",
                                orderId = null,
                                purchaseState = PurchaseState.PENDING,
                            ),
                        ),
                    ),
                )
                PlayBillingOpResult(BillingResponseCode.OK, "")
            }
            assertEquals(StorePurchaseResult.Pending, pendingRes)

            val cancelRes = manager.launchPurchaseWithLauncher(session, "pack_starter_10") { _, _ ->
                gateway.emitUpdate(
                    PlayPurchaseUpdate(
                        responseCode = BillingResponseCode.USER_CANCELED,
                        debugMessage = "Cancelled",
                        purchases = emptyList(),
                    ),
                )
                PlayBillingOpResult(BillingResponseCode.OK, "")
            }
            assertEquals(StorePurchaseResult.Cancelled, cancelRes)

            assertTrue(stub.requests.isEmpty())
            assertTrue(gateway.consumedTokens.isEmpty())
        } finally {
            manager.close()
            stub.close()
        }
    }
}
