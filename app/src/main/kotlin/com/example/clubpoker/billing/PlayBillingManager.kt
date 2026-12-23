package com.example.clubpoker.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.PurchaseCreditsResponse
import com.example.clubpoker.data.UserSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest

val PLAY_BILLING_SKUS: List<String> = listOf(
    "pack_starter_10",
    "pack_regular_45",
    "pack_club_125",
)

data class StoreProductInfo(
    val sku: String,
    val formattedPrice: String,
    val priceCurrencyCode: String? = null,
)

sealed interface StorePurchaseResult {
    data class Success(val response: PurchaseCreditsResponse) : StorePurchaseResult
    data object Cancelled : StorePurchaseResult
    data object Pending : StorePurchaseResult
    data object Unavailable : StorePurchaseResult
    data class Error(val message: String) : StorePurchaseResult
}

interface StoreBillingPort {
    val products: StateFlow<Map<String, StoreProductInfo>>
    suspend fun queryProductDetails(): Map<String, StoreProductInfo>
    suspend fun queryProductDetails(overrideSkus: List<String>?): Map<String, StoreProductInfo> = queryProductDetails()
    suspend fun launchPurchase(activity: Activity, session: UserSession, sku: String): StorePurchaseResult
    suspend fun recoverUnconsumedPurchases(session: UserSession): List<PurchaseCreditsResponse>
}

internal data class PlayPurchaseRecord(
    val products: List<String>,
    val purchaseToken: String,
    val orderId: String?,
    val purchaseState: Int,
)

internal data class PlayQueryProductsResult(
    val responseCode: Int,
    val debugMessage: String,
    val products: List<StoreProductInfo>,
)

internal data class PlayQueryPurchasesResult(
    val responseCode: Int,
    val debugMessage: String,
    val purchases: List<PlayPurchaseRecord>,
)

internal data class PlayBillingOpResult(
    val responseCode: Int,
    val debugMessage: String,
)

internal data class PlayPurchaseUpdate(
    val responseCode: Int,
    val debugMessage: String,
    val purchases: List<PlayPurchaseRecord>,
)

/**
 * Derives a deterministic, privacy-preserving Google Play `obfuscatedAccountId`
 * (64 lowercase hex chars, SHA-256 of `"acekicker:user:$userId"`).
 */
fun deriveObfuscatedAccountId(userId: Long): String {
    require(userId > 0L) { "userId must be positive to derive obfuscatedAccountId" }
    val digest = MessageDigest.getInstance("SHA-256")
        .digest("acekicker:user:$userId".toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
}

internal interface PlayBillingGateway {
    suspend fun ensureConnected(): PlayBillingOpResult
    suspend fun queryProductDetails(skus: List<String>): PlayQueryProductsResult
    suspend fun launchBillingFlow(
        activity: Activity,
        sku: String,
        obfuscatedAccountId: String,
    ): PlayBillingOpResult
    suspend fun queryInAppPurchases(): PlayQueryPurchasesResult
    suspend fun consumePurchase(purchaseToken: String): PlayBillingOpResult
    fun setPurchaseUpdateHandler(handler: (PlayPurchaseUpdate) -> Unit)
    fun close() {}
}

internal class AndroidPlayBillingGateway(
    context: Context,
) : PlayBillingGateway {
    private val appContext = context.applicationContext
    private val connectMutex = Mutex()
    private val cachedDetails = mutableMapOf<String, ProductDetails>()

    @Volatile
    private var updateHandler: ((PlayPurchaseUpdate) -> Unit)? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        val mapped = purchases.orEmpty().map { it.toRecord() }
        updateHandler?.invoke(
            PlayPurchaseUpdate(
                responseCode = billingResult.responseCode,
                debugMessage = billingResult.debugMessage,
                purchases = mapped,
            ),
        )
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
        .build()

    override fun setPurchaseUpdateHandler(handler: (PlayPurchaseUpdate) -> Unit) {
        updateHandler = handler
    }

    override suspend fun ensureConnected(): PlayBillingOpResult {
        if (billingClient.isReady) {
            return PlayBillingOpResult(BillingClient.BillingResponseCode.OK, "")
        }
        return connectMutex.withLock {
            if (billingClient.isReady) {
                return@withLock PlayBillingOpResult(BillingClient.BillingResponseCode.OK, "")
            }
            val deferred = CompletableDeferred<PlayBillingOpResult>()
            billingClient.startConnection(
                object : BillingClientStateListener {
                    override fun onBillingSetupFinished(billingResult: BillingResult) {
                        if (!deferred.isCompleted) {
                            deferred.complete(
                                PlayBillingOpResult(
                                    responseCode = billingResult.responseCode,
                                    debugMessage = billingResult.debugMessage,
                                ),
                            )
                        }
                    }

                    override fun onBillingServiceDisconnected() {
                        if (!deferred.isCompleted) {
                            deferred.complete(
                                PlayBillingOpResult(
                                    responseCode = BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
                                    debugMessage = "Play Billing service disconnected",
                                ),
                            )
                        }
                    }
                },
            )
            withTimeoutOrNull(10_000L) { deferred.await() }
                ?: PlayBillingOpResult(
                    responseCode = BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
                    debugMessage = "Timed out connecting to Google Play Billing",
                )
        }
    }

    override suspend fun queryProductDetails(skus: List<String>): PlayQueryProductsResult {
        val productList = skus.map { sku ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(sku)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()
        val result = billingClient.queryProductDetails(params)
        val list = result.productDetailsList.orEmpty()
        val mapped = list.mapNotNull { details ->
            val offer = details.oneTimePurchaseOfferDetails ?: return@mapNotNull null
            cachedDetails[details.productId] = details
            StoreProductInfo(
                sku = details.productId,
                formattedPrice = offer.formattedPrice,
                priceCurrencyCode = offer.priceCurrencyCode,
            )
        }
        return PlayQueryProductsResult(
            responseCode = result.billingResult.responseCode,
            debugMessage = result.billingResult.debugMessage,
            products = mapped,
        )
    }

    override suspend fun launchBillingFlow(
        activity: Activity,
        sku: String,
        obfuscatedAccountId: String,
    ): PlayBillingOpResult {
        val details = cachedDetails[sku]
            ?: return PlayBillingOpResult(
                responseCode = BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
                debugMessage = "Product $sku is not loaded",
            )
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .setObfuscatedAccountId(obfuscatedAccountId)
            .build()
        val res = billingClient.launchBillingFlow(activity, flowParams)
        return PlayBillingOpResult(res.responseCode, res.debugMessage)
    }

    override suspend fun queryInAppPurchases(): PlayQueryPurchasesResult {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val result = billingClient.queryPurchasesAsync(params)
        return PlayQueryPurchasesResult(
            responseCode = result.billingResult.responseCode,
            debugMessage = result.billingResult.debugMessage,
            purchases = result.purchasesList.map { it.toRecord() },
        )
    }

    override suspend fun consumePurchase(purchaseToken: String): PlayBillingOpResult {
        val params = ConsumeParams.newBuilder()
            .setPurchaseToken(purchaseToken)
            .build()
        val result = billingClient.consumePurchase(params)
        return PlayBillingOpResult(
            responseCode = result.billingResult.responseCode,
            debugMessage = result.billingResult.debugMessage,
        )
    }

    override fun close() {
        updateHandler = null
        runCatching { billingClient.endConnection() }
    }

    private fun Purchase.toRecord(): PlayPurchaseRecord = PlayPurchaseRecord(
        products = products,
        purchaseToken = purchaseToken,
        orderId = orderId,
        purchaseState = purchaseState,
    )
}

class GooglePlayBillingManager internal constructor(
    private val api: PokerApiClient,
    private val gateway: PlayBillingGateway,
    private val skus: List<String> = PLAY_BILLING_SKUS,
) : StoreBillingPort {

    constructor(
        context: Context,
        api: PokerApiClient,
    ) : this(
        api = api,
        gateway = AndroidPlayBillingGateway(context),
        skus = PLAY_BILLING_SKUS,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _products = MutableStateFlow<Map<String, StoreProductInfo>>(emptyMap())
    override val products: StateFlow<Map<String, StoreProductInfo>> = _products.asStateFlow()

    private val inFlightMutex = Mutex()
    private val inFlightTokens = HashSet<String>()

    private val purchaseWaiterMutex = Mutex()
    private var pendingWaiter: CompletableDeferred<PlayPurchaseUpdate>? = null

    @Volatile
    private var latestSession: UserSession? = null

    init {
        gateway.setPurchaseUpdateHandler { update ->
            scope.launch {
                val waiter = purchaseWaiterMutex.withLock { pendingWaiter }
                if (waiter != null && !waiter.isCompleted) {
                    waiter.complete(update)
                } else if (update.responseCode == BillingClient.BillingResponseCode.OK) {
                    val session = latestSession
                    if (session != null && isAuthenticatedSession(session)) {
                        update.purchases
                            .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                            .forEach { record ->
                                processPurchasedRecord(session, record)
                            }
                    }
                }
            }
        }
    }

    fun updateSession(session: UserSession?) {
        latestSession = session
    }

    override suspend fun queryProductDetails(): Map<String, StoreProductInfo> =
        queryProductDetails(overrideSkus = null)

    override suspend fun queryProductDetails(overrideSkus: List<String>?): Map<String, StoreProductInfo> {
        val conn = gateway.ensureConnected()
        if (conn.responseCode != BillingClient.BillingResponseCode.OK) {
            return _products.value
        }
        val activeSkus = overrideSkus
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.takeIf { it.isNotEmpty() }
            ?: skus
        val queryResult = gateway.queryProductDetails(activeSkus)
        if (queryResult.responseCode == BillingClient.BillingResponseCode.OK && queryResult.products.isNotEmpty()) {
            val updated = queryResult.products.associateBy { it.sku }
            _products.value = updated
        }
        return _products.value
    }

    override suspend fun launchPurchase(
        activity: Activity,
        session: UserSession,
        sku: String,
    ): StorePurchaseResult {
        return launchPurchaseWithLauncher(session, sku) { targetSku, obfuscatedAccountId ->
            gateway.launchBillingFlow(activity, targetSku, obfuscatedAccountId)
        }
    }

    internal suspend fun launchPurchaseWithLauncher(
        session: UserSession,
        sku: String,
        flowLauncher: suspend (sku: String, obfuscatedAccountId: String) -> PlayBillingOpResult,
    ): StorePurchaseResult {
        latestSession = session
        if (!isAuthenticatedSession(session)) {
            return StorePurchaseResult.Error("Sign in and confirm age 18+ before purchasing.")
        }
        val obfuscatedAccountId = deriveObfuscatedAccountId(session.userId)

        val conn = gateway.ensureConnected()
        if (conn.responseCode != BillingClient.BillingResponseCode.OK) {
            return if (isStoreUnavailableCode(conn.responseCode)) {
                StorePurchaseResult.Unavailable
            } else {
                StorePurchaseResult.Error(conn.debugMessage.ifBlank { "Unable to connect to Google Play Billing." })
            }
        }

        if (_products.value[sku] == null) {
            queryProductDetails()
        }
        if (_products.value[sku] == null) {
            return StorePurchaseResult.Unavailable
        }

        val deferred = CompletableDeferred<PlayPurchaseUpdate>()
        purchaseWaiterMutex.withLock {
            pendingWaiter?.cancel()
            pendingWaiter = deferred
        }

        return try {
            val launchRes = flowLauncher(sku, obfuscatedAccountId)
            when (launchRes.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    val update = withTimeoutOrNull(180_000L) { deferred.await() }
                        ?: return StorePurchaseResult.Error("Purchase timed out waiting for Google Play.")
                    handlePurchaseUpdate(session, sku, update)
                }
                BillingClient.BillingResponseCode.USER_CANCELED -> StorePurchaseResult.Cancelled
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> recoverOwnedItemForSku(session, sku)
                BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
                BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
                BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
                BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED,
                -> StorePurchaseResult.Unavailable
                else -> StorePurchaseResult.Error(
                    launchRes.debugMessage.ifBlank { "Unable to start Google Play purchase (code ${launchRes.responseCode})." },
                )
            }
        } finally {
            purchaseWaiterMutex.withLock {
                if (pendingWaiter === deferred) {
                    pendingWaiter = null
                }
            }
        }
    }

    override suspend fun recoverUnconsumedPurchases(session: UserSession): List<PurchaseCreditsResponse> {
        latestSession = session
        if (!isAuthenticatedSession(session)) {
            return emptyList()
        }
        val conn = gateway.ensureConnected()
        if (conn.responseCode != BillingClient.BillingResponseCode.OK) {
            return emptyList()
        }
        val query = gateway.queryInAppPurchases()
        if (query.responseCode != BillingClient.BillingResponseCode.OK) {
            return emptyList()
        }
        val recovered = mutableListOf<PurchaseCreditsResponse>()
        for (purchase in query.purchases) {
            if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) continue
            val sku = purchase.products.firstOrNull() ?: continue
            if (sku !in skus) continue
            when (val res = processPurchasedRecord(session, purchase)) {
                is StorePurchaseResult.Success -> recovered += res.response
                else -> Unit
            }
        }
        return recovered
    }

    private suspend fun handlePurchaseUpdate(
        session: UserSession,
        targetSku: String,
        update: PlayPurchaseUpdate,
    ): StorePurchaseResult {
        return when (update.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val matching = update.purchases.filter { targetSku in it.products }
                val candidates = matching.ifEmpty { update.purchases }
                if (candidates.isEmpty()) {
                    return StorePurchaseResult.Error("Google Play returned no purchase record.")
                }
                val purchased = candidates.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                if (purchased != null) {
                    processPurchasedRecord(session, purchased)
                } else if (candidates.any { it.purchaseState == Purchase.PurchaseState.PENDING }) {
                    StorePurchaseResult.Pending
                } else {
                    StorePurchaseResult.Error("Purchase is in an unexpected state.")
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> StorePurchaseResult.Cancelled
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> recoverOwnedItemForSku(session, targetSku)
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED,
            -> StorePurchaseResult.Unavailable
            else -> StorePurchaseResult.Error(
                update.debugMessage.ifBlank { "Google Play purchase failed (code ${update.responseCode})." },
            )
        }
    }

    private suspend fun recoverOwnedItemForSku(
        session: UserSession,
        sku: String,
    ): StorePurchaseResult {
        val query = gateway.queryInAppPurchases()
        if (query.responseCode != BillingClient.BillingResponseCode.OK) {
            return StorePurchaseResult.Error(
                query.debugMessage.ifBlank { "Failed to recover owned purchase (code ${query.responseCode})." },
            )
        }
        val owned = query.purchases.firstOrNull { sku in it.products }
            ?: return StorePurchaseResult.Error("Item already owned, but no matching purchase was returned by Google Play.")
        return when (owned.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> processPurchasedRecord(session, owned)
            Purchase.PurchaseState.PENDING -> StorePurchaseResult.Pending
            else -> StorePurchaseResult.Error("Owned purchase is not ready for confirmation yet.")
        }
    }

    private suspend fun processPurchasedRecord(
        session: UserSession,
        purchase: PlayPurchaseRecord,
    ): StorePurchaseResult {
        val token = purchase.purchaseToken.trim()
        if (token.isEmpty()) {
            return StorePurchaseResult.Error("Google Play purchase missing purchase token.")
        }
        val sku = purchase.products.firstOrNull()?.trim().orEmpty()
        if (sku.isEmpty()) {
            return StorePurchaseResult.Error("Google Play purchase missing product SKU.")
        }

        val acquired = inFlightMutex.withLock {
            if (token in inFlightTokens) {
                false
            } else {
                inFlightTokens.add(token)
                true
            }
        }
        if (!acquired) {
            return StorePurchaseResult.Pending
        }

        return try {
            val externalTxId = purchase.orderId?.takeIf { it.isNotBlank() } ?: token
            val serverResult = api.submitIapReceipt(
                serverUrl = session.serverUrl,
                token = session.accessToken,
                provider = "google_play",
                externalTxId = externalTxId,
                productSku = sku,
                payloadToken = token,
            )
            val response = serverResult.getOrElse { err ->
                // Server did NOT confirm receipt: do NOT call consumePurchase so Google Play retains
                // the purchase for retry / startup recovery.
                return StorePurchaseResult.Error(err.message ?: "Receipt verification failed.")
            }
            // Server confirmed receipt: now consume the one-time product so it can be bought again.
            gateway.consumePurchase(token)
            StorePurchaseResult.Success(response)
        } finally {
            inFlightMutex.withLock {
                inFlightTokens.remove(token)
            }
        }
    }

    private fun isAuthenticatedSession(session: UserSession): Boolean =
        session.isSignedIn && session.ageVerified && session.accessToken.isNotBlank()

    private fun isStoreUnavailableCode(code: Int): Boolean =
        code == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ||
            code == BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE ||
            code == BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED ||
            code == BillingClient.BillingResponseCode.ITEM_UNAVAILABLE

    fun close() {
        gateway.close()
        scope.cancel()
    }
}
