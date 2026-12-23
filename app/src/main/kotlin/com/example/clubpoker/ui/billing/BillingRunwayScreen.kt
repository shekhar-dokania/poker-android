package com.example.clubpoker.ui.billing

import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.ScreenDataCacheStore
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.clubpoker.billing.StoreBillingPort
import com.example.clubpoker.billing.StoreProductInfo
import com.example.clubpoker.billing.StorePurchaseResult
import com.example.clubpoker.data.CreditCatalogResponse
import com.example.clubpoker.data.CreditHistoryResponse
import com.example.clubpoker.data.CreditLedgerEntryItem
import com.example.clubpoker.data.CreditPackItem
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.RunwayEstimate
import com.example.clubpoker.BuildConfig
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.WalletSnapshot
import com.example.clubpoker.ui.common.ActiveServerTag
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class BillingHistoryFilter(val apiKind: String, val label: String) {
    ALL("all", "All"),
    CREDITS("credits", "Credits"),
    CHARGES("charges", "Charges"),
}

internal const val DEFAULT_HOURLY_RATE_CENTI_CREDITS = 100L
internal const val DEFAULT_TICK_COST_CENTI_CREDITS = 25L
internal const val BILLING_HISTORY_PAGE_SIZE = 30
const val HOSTING_CREDITS_DISCLOSURE =
    "Hosting Credits pay for private table hosting time only; no cash value, cannot be exchanged for chips or cash"

val ALLOW_DEV_BILLING_OPTIONS: Boolean = BuildConfig.DEBUG || BuildConfig.ALLOW_ENV_SWITCH

enum class PurchaseMode {
    StoreIap,
    BetaSandbox,
    Unavailable,
}

fun resolvePurchaseMode(
    hasStoreProduct: Boolean,
    betaPurchaseEnabled: Boolean,
    allowDevBilling: Boolean = ALLOW_DEV_BILLING_OPTIONS,
): PurchaseMode = when {
    hasStoreProduct -> PurchaseMode.StoreIap
    allowDevBilling && betaPurchaseEnabled -> PurchaseMode.BetaSandbox
    else -> PurchaseMode.Unavailable
}

fun resolvePackDisplayPrice(
    pack: CreditPackItem,
    storeProducts: Map<String, StoreProductInfo>,
): String = storeProducts[pack.sku]?.formattedPrice ?: pack.displayPrice

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun formatCredits(centiCredits: Long): String {
    val negative = centiCredits < 0L
    val absVal = if (negative) -centiCredits else centiCredits
    val whole = absVal / 100L
    val frac = absVal % 100L
    val formatted = String.format(Locale.US, "%d.%02d", whole, frac)
    return if (negative) "-$formatted" else formatted
}

fun formatSignedCreditDelta(deltaCentiCredits: Long): String {
    return when {
        deltaCentiCredits > 0L -> "+${formatCredits(deltaCentiCredits)} Credits"
        deltaCentiCredits < 0L -> "${formatCredits(deltaCentiCredits)} Credits"
        else -> "0.00 Credits"
    }
}

fun formatHourlyRateSubtitle(
    hourlyRateCentiCredits: Long = DEFAULT_HOURLY_RATE_CENTI_CREDITS,
    tickCostCentiCredits: Long = DEFAULT_TICK_COST_CENTI_CREDITS,
    tickDurationSecs: Long = 900L,
): String {
    val hourly = formatCredits(hourlyRateCentiCredits)
    val tick = formatCredits(tickCostCentiCredits)
    val mins = maxOf(1L, tickDurationSecs / 60L)
    return "Rate: $hourly Credit/hr ($tick / ${mins}m)"
}

fun computePackHostingHours(
    centiCredits: Long,
    hourlyRateCentiCredits: Long = DEFAULT_HOURLY_RATE_CENTI_CREDITS,
): Long {
    if (centiCredits <= 0L) return 0L
    val rate = if (hourlyRateCentiCredits > 0L) hourlyRateCentiCredits else DEFAULT_HOURLY_RATE_CENTI_CREDITS
    return centiCredits / rate
}

fun normalizePromoCodeInput(raw: String): String =
    raw.trim().uppercase(Locale.US)

fun validatePromoCodeInput(raw: String): String? {
    val normalized = normalizePromoCodeInput(raw)
    if (normalized.isEmpty()) return "Enter a promo or voucher code."
    if (normalized.length > 64) return "Promo code must be 64 characters or fewer."
    if (!normalized.all { it in 'A'..'Z' || it in '0'..'9' || it == '_' || it == '-' }) {
        return "Promo code may only contain letters, numbers, '-' and '_'."
    }
    return null
}

fun formatBillingTimestamp(
    createdAtSecs: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
): String {
    if (createdAtSecs <= 0L) return "—"
    val fmt = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US).apply {
        this.timeZone = timeZone
    }
    return fmt.format(Date(createdAtSecs * 1000L))
}

fun formatBillingErrorMessage(raw: String?): String {
    val msg = raw?.trim().orEmpty()
    if (msg.isEmpty()) return "Request failed. Please try again."
    val lower = msg.lowercase(Locale.US)
    return when {
        "promo_already_redeemed" in lower -> "You have already redeemed this promo code."
        "promo_not_found" in lower -> "Promo code not found. Check the spelling and try again."
        "promo_exhausted" in lower -> "This promo code has reached its redemption limit."
        "promo_expired" in lower -> "This promo code has expired."
        "promo_inactive" in lower -> "This promo code is no longer active."
        "invalid_promo_code" in lower -> "Invalid promo code."
        "beta_purchase_disabled" in lower -> "Beta credit pack purchases are disabled on this server."
        "receipt_conflict" in lower -> "This purchase receipt conflicts with an existing transaction."
        "invalid_receipt" in lower -> "Credit pack or receipt could not be verified."
        else -> com.example.clubpoker.data.formatUserFriendlyError(
            raw = msg,
            fallback = "Unable to complete billing request. Please try again.",
        )
    }
}

class TopUpIdempotencyTracker(
    private val keyGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    private val pendingKeys = linkedMapOf<String, String>()

    fun keyForAttempt(sku: String): String =
        pendingKeys.getOrPut(sku) { keyGenerator() }

    fun markResolved(sku: String) {
        pendingKeys.remove(sku)
    }

    fun peekKey(sku: String): String? = pendingKeys[sku]

    fun clearAll() {
        pendingKeys.clear()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingRunwayScreen(
    api: PokerApiClient,
    session: UserSession,
    onBack: () -> Unit,
    storeBilling: StoreBillingPort? = null,
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val storeProductsState = storeBilling?.products?.collectAsStateWithLifecycle()
    val storeProducts = storeProductsState?.value ?: emptyMap()
    val scope = rememberCoroutineScope()
    val cachedBilling = remember(session.userId, session.serverUrl) {
        ScreenDataCache.getBilling(session.serverUrl, session.userId, BillingHistoryFilter.ALL.name)
    }
    var wallet by remember(session.userId, session.serverUrl) { mutableStateOf(cachedBilling?.wallet) }
    var runway by remember(session.userId, session.serverUrl) { mutableStateOf(cachedBilling?.runway) }
    var catalog by remember(session.userId, session.serverUrl) { mutableStateOf(cachedBilling?.catalog) }
    var history by remember(session.userId, session.serverUrl) { mutableStateOf(cachedBilling?.history) }
    var historyEntries by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedBilling?.entries.orEmpty())
    }
    var selectedFilter by remember { mutableStateOf(BillingHistoryFilter.ALL) }

    var loading by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedBilling?.wallet == null && cachedBilling?.runway == null)
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var catalogError by remember { mutableStateOf<String?>(null) }

    // Promo state
    var promoInput by remember { mutableStateOf("") }
    var promoSubmitting by remember { mutableStateOf(false) }
    var promoError by remember { mutableStateOf<String?>(null) }
    var promoSuccess by remember { mutableStateOf<String?>(null) }

    // Top-up pack state
    val idempotencyTracker = remember(session.serverUrl, session.userId) { TopUpIdempotencyTracker() }
    var confirmPack by remember { mutableStateOf<CreditPackItem?>(null) }
    var purchasingSku by remember { mutableStateOf<String?>(null) }
    var purchaseError by remember { mutableStateOf<String?>(null) }
    var purchaseSuccess by remember { mutableStateOf<String?>(null) }

    // History pagination state
    var historyLoading by remember { mutableStateOf(false) }
    var historyLoadingMore by remember { mutableStateOf(false) }
    var historyError by remember { mutableStateOf<String?>(null) }

    fun saveBillingCache(filter: BillingHistoryFilter = selectedFilter) {
        ScreenDataCache.putBilling(
            serverUrl = session.serverUrl,
            userId = session.userId,
            filterKey = filter.name,
            snapshot = ScreenDataCacheStore.BillingSnapshot(
                wallet = wallet,
                runway = runway,
                catalog = catalog,
                history = history,
                entries = historyEntries,
            ),
        )
    }

    suspend fun refreshWalletRunwayAndHistory(filter: BillingHistoryFilter = selectedFilter) {
        val (walletRes, runwayRes, historyRes) = coroutineScope {
            val w = async { api.getWallet(session.serverUrl, session.accessToken) }
            val r = async { api.getRunway(session.serverUrl, session.accessToken) }
            val h = async {
                api.getBillingHistory(
                    serverUrl = session.serverUrl,
                    token = session.accessToken,
                    limit = BILLING_HISTORY_PAGE_SIZE,
                    beforeEntryId = null,
                    kind = filter.apiKind,
                )
            }
            Triple(w.await(), r.await(), h.await())
        }
        walletRes.onSuccess { wallet = it }
        runwayRes.onSuccess { runway = it }
        historyRes.onSuccess { page ->
            history = page
            historyEntries = page.entries
            historyError = null
        }.onFailure { err ->
            historyError = formatBillingErrorMessage(err.message)
        }
        saveBillingCache(filter)
    }

    fun loadBilling() {
        val reqFilter = selectedFilter
        scope.launch {
            loading = true
            errorMessage = null
            catalogError = null
            try {
                val (walletRes, runwayRes, catalogRes, historyRes) = coroutineScope {
                    val w = async { api.getWallet(session.serverUrl, session.accessToken) }
                    val r = async { api.getRunway(session.serverUrl, session.accessToken) }
                    val c = async { api.getBillingCatalog(session.serverUrl, session.accessToken) }
                    val h = async {
                        api.getBillingHistory(
                            serverUrl = session.serverUrl,
                            token = session.accessToken,
                            limit = BILLING_HISTORY_PAGE_SIZE,
                            beforeEntryId = null,
                            kind = reqFilter.apiKind,
                        )
                    }
                    listOf(w.await(), r.await(), c.await(), h.await())
                }
                @Suppress("UNCHECKED_CAST")
                val wRes = walletRes as Result<WalletSnapshot>
                @Suppress("UNCHECKED_CAST")
                val rRes = runwayRes as Result<RunwayEstimate>
                @Suppress("UNCHECKED_CAST")
                val cRes = catalogRes as Result<CreditCatalogResponse>
                @Suppress("UNCHECKED_CAST")
                val hRes = historyRes as Result<CreditHistoryResponse>

                wRes.onSuccess { wallet = it }
                rRes.onSuccess { runway = it }
                cRes.onSuccess { catalog = it }
                    .onFailure { catalogError = formatBillingErrorMessage(it.message) }
                hRes.onSuccess { page ->
                    if (selectedFilter == reqFilter) {
                        history = page
                        historyEntries = page.entries
                        historyError = null
                    }
                    ScreenDataCache.putBilling(
                        serverUrl = session.serverUrl,
                        userId = session.userId,
                        filterKey = reqFilter.name,
                        snapshot = ScreenDataCacheStore.BillingSnapshot(
                            wallet = wallet,
                            runway = runway,
                            catalog = catalog,
                            history = page,
                            entries = page.entries,
                        ),
                    )
                }.onFailure { err ->
                    historyError = formatBillingErrorMessage(err.message)
                    saveBillingCache(reqFilter)
                }

                val firstCoreErr = wRes.exceptionOrNull() ?: rRes.exceptionOrNull()
                if (firstCoreErr != null) {
                    errorMessage = firstCoreErr.message ?: "Failed to load Hosting Credits"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                errorMessage = e.userFriendlyMessage("Failed to load Hosting Credits")
            } finally {
                loading = false
            }
        }
        if (storeBilling != null) {
            scope.launch {
                storeBilling.queryProductDetails()
            }
        }
    }

    fun switchHistoryFilter(filter: BillingHistoryFilter) {
        if (filter == selectedFilter && history != null) return
        selectedFilter = filter
        val cached = ScreenDataCache.getBilling(session.serverUrl, session.userId, filter.name)
        if (cached != null) {
            history = cached.history
            historyEntries = cached.entries
        }
        scope.launch {
            historyLoading = cached == null
            historyError = null
            api.getBillingHistory(
                serverUrl = session.serverUrl,
                token = session.accessToken,
                limit = BILLING_HISTORY_PAGE_SIZE,
                beforeEntryId = null,
                kind = filter.apiKind,
            ).onSuccess { page ->
                if (selectedFilter == filter) {
                    history = page
                    historyEntries = page.entries
                }
                ScreenDataCache.putBilling(
                    serverUrl = session.serverUrl,
                    userId = session.userId,
                    filterKey = filter.name,
                    snapshot = ScreenDataCacheStore.BillingSnapshot(
                        wallet = wallet,
                        runway = runway,
                        catalog = catalog,
                        history = page,
                        entries = page.entries,
                    ),
                )
            }.onFailure { err ->
                if (selectedFilter == filter) {
                    historyError = formatBillingErrorMessage(err.message)
                }
            }
            historyLoading = false
        }
    }

    fun loadMoreHistory() {
        val reqFilter = selectedFilter
        val cursor = history?.nextCursor ?: return
        if (historyLoadingMore || history?.hasMore != true) return
        scope.launch {
            historyLoadingMore = true
            historyError = null
            api.getBillingHistory(
                serverUrl = session.serverUrl,
                token = session.accessToken,
                limit = BILLING_HISTORY_PAGE_SIZE,
                beforeEntryId = cursor,
                kind = reqFilter.apiKind,
            ).onSuccess { page ->
                val seenIds = historyEntries.asSequence().map { it.entryId }.toHashSet()
                val appended = page.entries.filter { it.entryId !in seenIds }
                val merged = historyEntries + appended
                if (selectedFilter == reqFilter) {
                    history = page
                    historyEntries = merged
                }
                ScreenDataCache.putBilling(
                    serverUrl = session.serverUrl,
                    userId = session.userId,
                    filterKey = reqFilter.name,
                    snapshot = ScreenDataCacheStore.BillingSnapshot(
                        wallet = wallet,
                        runway = runway,
                        catalog = catalog,
                        history = page,
                        entries = merged,
                    ),
                )
            }.onFailure { err ->
                historyError = formatBillingErrorMessage(err.message)
            }
            historyLoadingMore = false
        }
    }

    fun submitPromo() {
        val validationErr = validatePromoCodeInput(promoInput)
        if (validationErr != null) {
            promoError = validationErr
            promoSuccess = null
            return
        }
        val codeToRedeem = normalizePromoCodeInput(promoInput)
        scope.launch {
            promoSubmitting = true
            promoError = null
            promoSuccess = null
            api.redeemPromoCode(
                serverUrl = session.serverUrl,
                token = session.accessToken,
                code = codeToRedeem,
            ).onSuccess { res ->
                promoInput = ""
                promoSuccess = "Redeemed ${res.code}: +${formatCredits(res.creditedCentiCredits)} Credits " +
                    "(Balance: ${formatCredits(res.newBalanceCentiCredits)} Credits)"
                refreshWalletRunwayAndHistory()
            }.onFailure { err ->
                promoError = formatBillingErrorMessage(err.message)
            }
            promoSubmitting = false
        }
    }

    fun executeBetaPackPurchase(pack: CreditPackItem) {
        val idempotencyKey = idempotencyTracker.keyForAttempt(pack.sku)
        scope.launch {
            purchasingSku = pack.sku
            purchaseError = null
            purchaseSuccess = null
            api.purchaseCreditPack(
                serverUrl = session.serverUrl,
                token = session.accessToken,
                productSku = pack.sku,
                idempotencyKey = idempotencyKey,
            ).onSuccess { res ->
                idempotencyTracker.markResolved(pack.sku)
                purchaseSuccess = if (res.alreadyProcessed) {
                    "${pack.title} already credited (Balance: ${formatCredits(res.newBalanceCentiCredits)} Credits)"
                } else {
                    "Added +${formatCredits(res.creditedCentiCredits)} Credits from ${pack.title} " +
                        "(Balance: ${formatCredits(res.newBalanceCentiCredits)} Credits)"
                }
                refreshWalletRunwayAndHistory()
            }.onFailure { err ->
                purchaseError = formatBillingErrorMessage(err.message)
            }
            purchasingSku = null
        }
    }

    fun executeStorePackPurchase(pack: CreditPackItem, betaEnabled: Boolean) {
        val effectiveBeta = ALLOW_DEV_BILLING_OPTIONS && betaEnabled
        val hostActivity = activity
        val billing = storeBilling
        if (hostActivity == null || billing == null) {
            if (effectiveBeta) {
                confirmPack = pack
            } else {
                purchaseError = "Google Play Billing is unavailable in this context."
            }
            return
        }
        scope.launch {
            purchasingSku = pack.sku
            purchaseError = null
            purchaseSuccess = null
            when (val result = billing.launchPurchase(hostActivity, session, pack.sku)) {
                is StorePurchaseResult.Success -> {
                    val res = result.response
                    purchaseSuccess = if (res.alreadyProcessed) {
                        "${pack.title} already credited (Balance: ${formatCredits(res.newBalanceCentiCredits)} Credits)"
                    } else {
                        "Added +${formatCredits(res.creditedCentiCredits)} Credits from ${pack.title} " +
                            "(Balance: ${formatCredits(res.newBalanceCentiCredits)} Credits)"
                    }
                    refreshWalletRunwayAndHistory()
                }
                StorePurchaseResult.Cancelled -> Unit
                StorePurchaseResult.Pending -> {
                    purchaseSuccess = "Purchase pending Google Play confirmation. Credits will appear once confirmed."
                }
                StorePurchaseResult.Unavailable -> {
                    if (effectiveBeta) {
                        confirmPack = pack
                    } else {
                        purchaseError = "Google Play Billing is unavailable on this device."
                    }
                }
                is StorePurchaseResult.Error -> {
                    purchaseError = formatBillingErrorMessage(result.message)
                }
            }
            purchasingSku = null
        }
    }

    LaunchedEffect(session.accessToken, session.serverUrl) {
        loadBilling()
    }

    if (ALLOW_DEV_BILLING_OPTIONS) {
        confirmPack?.let { pack ->
        val rateCenti = catalog?.hourlyRateCentiCredits ?: DEFAULT_HOURLY_RATE_CENTI_CREDITS
        val hours = if (pack.estimatedHours > 0L) {
            pack.estimatedHours
        } else {
            computePackHostingHours(pack.centiCredits, rateCenti)
        }
        AlertDialog(
            onDismissRequest = { if (purchasingSku == null) confirmPack = null },
            containerColor = PokerColors.SurfaceDark,
            titleContentColor = PokerColors.TextPrimary,
            textContentColor = PokerColors.TextMuted,
            title = {
                Text(
                    text = "Confirm Beta Top-Up",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${pack.title}: +${formatCredits(pack.centiCredits)} Credits (${hours}h table hosting)",
                        color = PokerColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "List price: ${pack.displayPrice} (${pack.currency}). This server has beta sandbox purchases enabled—no real payment will be charged.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmPack = null
                        executeBetaPackPurchase(pack)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1B1405),
                    ),
                ) {
                    Text("Top Up +${pack.credits} cr", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmPack = null }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }
    }

    Scaffold(
        containerColor = PokerColors.DeepBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PokerColors.SurfaceDark),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PokerColors.TextPrimary,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Hosting Credits & Runway",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (BuildConfig.DEBUG) {
                                "Table hosting meter • ${ServerEnvironment.shortLabel(session.serverUrl)}"
                            } else {
                                "Table hosting meter"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                        )
                    }
                },
                actions = {
                    ActiveServerTag(
                        serverUrl = session.serverUrl,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                    IconButton(onClick = { loadBilling() }, enabled = !loading) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = PokerColors.TextMuted,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val activeTopError = errorMessage ?: purchaseError ?: promoError ?: catalogError
            if (activeTopError != null) {
                com.example.clubpoker.ui.common.TopMessageBanner(
                    message = activeTopError,
                    tone = com.example.clubpoker.ui.common.TopBannerTone.ERROR,
                    maxWidth = 640.dp,
                    actionLabel = if (errorMessage != null) "Retry" else null,
                    onAction = if (errorMessage != null) ({ loadBilling() }) else null,
                    onDismiss = {
                        when {
                            errorMessage != null -> errorMessage = null
                            purchaseError != null -> purchaseError = null
                            promoError != null -> promoError = null
                            catalogError != null -> catalogError = null
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter,
            ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (loading && wallet == null && runway == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DelayedLoadingSpinner(visible = true)
                }
            } else {
                val balanceCenti = runway?.balanceCentiCredits ?: wallet?.balanceCentiCredits ?: 0L
                val creditsFormatted = formatCredits(balanceCenti)
                val hourlyRateCenti = catalog?.hourlyRateCentiCredits ?: DEFAULT_HOURLY_RATE_CENTI_CREDITS
                val tickCostCenti = catalog?.tickCostCentiCredits ?: DEFAULT_TICK_COST_CENTI_CREDITS

                // 1. Wallet Balance Hero Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.FeltEdge),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(18.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Hosting Credits Balance",
                                style = MaterialTheme.typography.labelLarge,
                                color = PokerColors.TextMuted,
                            )
                            val starterClaimed = wallet?.starterGrantClaimed ?: false
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (starterClaimed) PokerColors.GoldSoft else PokerColors.SurfaceElevated,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (starterClaimed) "Starter Grant Claimed" else "Starter Grant Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (starterClaimed) PokerColors.Gold else PokerColors.TextMuted,
                                )
                            }
                        }

                        Text(
                            text = "$creditsFormatted Credits",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = PokerColors.Gold,
                        )

                        Text(
                            text = formatHourlyRateSubtitle(
                                hourlyRateCentiCredits = hourlyRateCenti,
                                tickCostCentiCredits = tickCostCenti,
                                tickDurationSecs = catalog?.tickDurationSecs?.takeIf { it > 0L }
                                    ?: remoteConfig.billing.rates.tickDurationSecs,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PokerColors.TextPrimary,
                        )

                        Text(
                            text = "${formatCredits(balanceCenti)} Credits • ${session.displayName.ifBlank { "Account" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PokerColors.TextMuted,
                        )
                    }
                }

                // 2. Warning Status Banner & Hosting Runway Estimate
                val warning = runway?.warning ?: "None"
                RunwayWarningBanner(warning = warning)

                val burn = runway?.totalHourlyBurn ?: 0L
                val burnFormatted = formatCredits(burn)
                val runwayLabel = when {
                    burn <= 0L || runway?.remainingMinutes == null -> "Unlimited"
                    else -> formatMinutes(runway?.remainingMinutes ?: 0L)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Hosting Runway Estimate",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "Total Hourly Burn",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PokerColors.TextMuted,
                                )
                                Text(
                                    text = "$burnFormatted Credits/hr",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.TextPrimary,
                                )
                                Text(
                                    text = "$burnFormatted Credits/hr",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = PokerColors.TextMuted,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Remaining Runway",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PokerColors.TextMuted,
                                )
                                Text(
                                    text = runwayLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (runwayLabel == "Unlimited") PokerColors.SignalGood else PokerColors.Gold,
                                )
                                val remSecs = runway?.remainingSeconds
                                if (burn > 0L && remSecs != null) {
                                    Text(
                                        text = "${remSecs}s remaining",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = PokerColors.TextMuted,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Redeem Promo / Voucher Code Card (Debug / Sandbox or remote promo flag)
                val playStoreActive = catalog?.packs?.any { storeProducts[it.sku] != null } == true
                val effectiveBetaEnabled = ALLOW_DEV_BILLING_OPTIONS && (catalog?.betaPurchaseEnabled == true)
                val promoEnabled = ALLOW_DEV_BILLING_OPTIONS || remoteConfig.billing.promoRedemptionEnabled.android
                val promoPrimaryInBeta = !playStoreActive && !effectiveBetaEnabled
                if (promoEnabled) {
                    Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (promoPrimaryInBeta) 1.5.dp else 1.dp,
                            color = if (promoPrimaryInBeta) PokerColors.GoldSoft else PokerColors.SurfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ConfirmationNumber,
                                    contentDescription = null,
                                    tint = PokerColors.Gold,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Redeem Promo / Voucher Code",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (promoPrimaryInBeta) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PokerColors.GoldSoft)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "Beta Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PokerColors.Gold,
                                    )
                                }
                            }
                        }

                        if (promoPrimaryInBeta) {
                            Text(
                                text = remoteConfig.billing.promoBannerCopy,
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = promoInput,
                                onValueChange = { raw ->
                                    promoInput = raw.uppercase(Locale.US)
                                    promoError = null
                                },
                                label = { Text("Voucher code") },
                                placeholder = { Text(remoteConfig.billing.promoPlaceholder) },
                                singleLine = true,
                                enabled = !promoSubmitting,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (!promoSubmitting) submitPromo() },
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PokerColors.Gold,
                                    unfocusedBorderColor = PokerColors.SurfaceElevated,
                                    focusedTextColor = PokerColors.TextPrimary,
                                    unfocusedTextColor = PokerColors.TextPrimary,
                                    focusedLabelColor = PokerColors.Gold,
                                    unfocusedLabelColor = PokerColors.TextMuted,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { submitPromo() },
                                enabled = !promoSubmitting && promoInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PokerColors.Gold,
                                    contentColor = Color(0xFF1B1405),
                                ),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                if (promoSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF1B1405),
                                    )
                                } else {
                                    Text("Redeem", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (remoteConfig.billing.promoHints.isNotEmpty()) {
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                remoteConfig.billing.promoHints.forEach { hint ->
                                    androidx.compose.material3.FilterChip(
                                        selected = promoInput.equals(hint, ignoreCase = true),
                                        onClick = {
                                            promoInput = hint
                                            promoError = null
                                        },
                                        enabled = !promoSubmitting,
                                        label = {
                                            Text(
                                                text = hint,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        if (promoSuccess != null) {
                            InlineFeedbackPill(
                                text = promoSuccess.orEmpty(),
                                isSuccess = true,
                            )
                        }
                    }
                }
                }

                // 4. Top-Up Credit Packs Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ShoppingCart,
                                    contentDescription = null,
                                    tint = PokerColors.Gold,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Top-Up Credit Packs",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            val hasAnyStoreProduct = catalog?.packs?.any { storeProducts[it.sku] != null } == true
                            if (hasAnyStoreProduct) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PokerColors.GoldSoft)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "Google Play",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PokerColors.Gold,
                                    )
                                }
                            } else if (effectiveBetaEnabled) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PokerColors.GoldSoft)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "Beta Sandbox",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PokerColors.Gold,
                                    )
                                }
                            } else if (ALLOW_DEV_BILLING_OPTIONS && catalog != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PokerColors.SurfaceElevated)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "Play Store Soon",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PokerColors.TextMuted,
                                    )
                                }
                            }
                        }

                        if (purchaseSuccess != null) {
                            InlineFeedbackPill(text = purchaseSuccess.orEmpty(), isSuccess = true)
                        }

                        val currentCatalog = catalog
                        when {
                            currentCatalog == null && catalogError != null -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = catalogError.orEmpty(),
                                        color = PokerColors.SignalPoor,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { loadBilling() }) {
                                        Text("Retry", color = PokerColors.Gold)
                                    }
                                }
                            }
                            currentCatalog == null -> {
                                Text(
                                    text = "Loading credit pack catalog…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.TextMuted,
                                )
                            }
                            else -> {
                                val anyStoreProduct = currentCatalog.packs.any { storeProducts[it.sku] != null }
                                if (!anyStoreProduct && !effectiveBetaEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0x22D9B25F))
                                            .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(10.dp))
                                            .padding(12.dp),
                                    ) {
                                        Text(
                                            text = if (ALLOW_DEV_BILLING_OPTIONS) {
                                                "Google Play Store purchases aren't active in this beta build yet. Use Redeem Promo / Voucher Code above to add Hosting Credits."
                                            } else {
                                                remoteConfig.billing.iapUnavailableCopy.android
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PokerColors.TextPrimary,
                                        )
                                    }
                                }

                                currentCatalog.packs.forEach { pack ->
                                    val hours = if (pack.estimatedHours > 0L) {
                                        pack.estimatedHours
                                    } else {
                                        computePackHostingHours(
                                            pack.centiCredits,
                                            currentCatalog.hourlyRateCentiCredits,
                                        )
                                    }
                                    val isBuyingThis = purchasingSku == pack.sku
                                    val purchaseMode = resolvePurchaseMode(
                                        hasStoreProduct = storeProducts[pack.sku] != null,
                                        betaPurchaseEnabled = effectiveBetaEnabled,
                                    )
                                    val displayPrice = resolvePackDisplayPrice(pack, storeProducts)
                                    CreditPackRow(
                                        pack = pack,
                                        displayPrice = displayPrice,
                                        estimatedHours = hours,
                                        purchaseMode = purchaseMode,
                                        isLoading = isBuyingThis,
                                        anyBuying = purchasingSku != null,
                                        unavailableLabel = remoteConfig.billing.iapUnavailableButtonLabel,
                                        onTopUpClick = {
                                            purchaseError = null
                                            purchaseSuccess = null
                                            when (purchaseMode) {
                                                PurchaseMode.StoreIap ->
                                                    executeStorePackPurchase(pack, effectiveBetaEnabled)
                                                PurchaseMode.BetaSandbox ->
                                                    if (ALLOW_DEV_BILLING_OPTIONS) confirmPack = pack
                                                PurchaseMode.Unavailable -> Unit
                                            }
                                        },
                                    )
                                }

                                Text(
                                    text = remoteConfig.billing.hostingCreditsDisclosure,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PokerColors.TextMuted,
                                )
                            }
                        }
                    }
                }

                // 5. Credit Transaction History Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = PokerColors.Gold,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Credit Transaction History",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BillingHistoryFilter.entries.forEach { filter ->
                                val selected = filter == selectedFilter
                                FilterChip(
                                    selected = selected,
                                    onClick = { switchHistoryFilter(filter) },
                                    label = {
                                        Text(
                                            text = filter.label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PokerColors.GoldSoft,
                                        selectedLabelColor = PokerColors.Gold,
                                        containerColor = PokerColors.SurfaceElevated,
                                        labelColor = PokerColors.TextMuted,
                                    ),
                                )
                            }
                        }

                        if (historyError != null) {
                            InlineFeedbackPill(text = historyError.orEmpty(), isSuccess = false)
                        }

                        when {
                            historyLoading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = PokerColors.Gold,
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                    )
                                }
                            }
                            historyEntries.isEmpty() -> {
                                Text(
                                    text = "No credit transactions recorded for this filter yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.TextMuted,
                                )
                            }
                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    historyEntries.forEachIndexed { idx, entry ->
                                        CreditHistoryRow(entry = entry)
                                        if (idx < historyEntries.lastIndex) {
                                            HorizontalDivider(color = PokerColors.SurfaceElevated)
                                        }
                                    }
                                }
                            }
                        }

                        if (history?.hasMore == true && history?.nextCursor != null) {
                            OutlinedButton(
                                onClick = { loadMoreHistory() },
                                enabled = !historyLoadingMore,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                if (historyLoadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = PokerColors.Gold,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = if (historyLoadingMore) "Loading…" else "Load More",
                                    color = PokerColors.Gold,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                // 6. Active Hosted Tables Card
                val activeTables = wallet?.activeTables.orEmpty()
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Active Hosted Tables (${activeTables.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (activeTables.isEmpty()) {
                            Text(
                                text = "No active hosted tables currently consuming Hosting Credits.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                            )
                        } else {
                            activeTables.forEach { tableRef ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PokerColors.SurfaceElevated)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = tableRef,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = PokerColors.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
        }
        }
    }
}

@Composable
private fun CreditPackRow(
    pack: CreditPackItem,
    displayPrice: String,
    estimatedHours: Long,
    purchaseMode: PurchaseMode,
    isLoading: Boolean,
    anyBuying: Boolean,
    unavailableLabel: String = "Unavailable",
    onTopUpClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.SurfaceElevated)
            .border(
                width = 1.dp,
                color = if (pack.badge != null) PokerColors.GoldSoft else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = pack.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                if (!pack.badge.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PokerColors.GoldSoft)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = pack.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.Gold,
                        )
                    }
                }
            }
            Text(
                text = "${pack.credits} Credits • ${estimatedHours}h hosting • $displayPrice",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = PokerColors.Gold,
            )
            if (pack.subtitle.isNotBlank()) {
                Text(
                    text = pack.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted,
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Button(
            onClick = onTopUpClick,
            enabled = purchaseMode != PurchaseMode.Unavailable && !anyBuying,
            modifier = if (pack.sku.contains("starter", ignoreCase = true)) {
                Modifier.testTag("billing_pack_starter")
            } else {
                Modifier
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = PokerColors.EmeraldAction,
                contentColor = Color.White,
                disabledContainerColor = PokerColors.SurfaceDark,
                disabledContentColor = PokerColors.TextMuted,
            ),
            shape = RoundedCornerShape(10.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
            } else {
                Text(
                    text = if (purchaseMode != PurchaseMode.Unavailable) {
                        "Top Up"
                    } else if (ALLOW_DEV_BILLING_OPTIONS) {
                        "Beta Soon"
                    } else {
                        unavailableLabel
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun CreditHistoryRow(entry: CreditLedgerEntryItem) {
    val isCredit = entry.deltaCentiCredits >= 0L
    val deltaColor = if (isCredit) PokerColors.SignalGood else PokerColors.SignalPoor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = entry.reason.ifBlank { entry.kind },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = PokerColors.TextPrimary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatBillingTimestamp(entry.createdAtSecs),
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted,
                )
                if (!entry.tableId.isNullOrBlank() || !entry.tableName.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(PokerColors.SurfaceElevated)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = entry.tableName?.takeIf { it.isNotBlank() } ?: "Poker Table",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatSignedCreditDelta(entry.deltaCentiCredits),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = deltaColor,
            )
            Text(
                text = "Bal: ${formatCredits(entry.balanceAfterCentiCredits)} cr",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = PokerColors.TextMuted,
            )
        }
    }
}

@Composable
private fun InlineFeedbackPill(
    text: String,
    isSuccess: Boolean,
) {
    val bg = if (isSuccess) Color(0x221D8A5E) else Color(0x33B22A30)
    val fg = if (isSuccess) PokerColors.SignalGood else Color(0xFFFFB4AB)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = fg,
        )
    }
}

@Composable
private fun RunwayWarningBanner(warning: String) {
    val (bg, border, fg, title, subtitle, isHealthy) = when (warning) {
        "Exhausted" -> BannerStyle(
            bg = Color(0x33B22A30),
            border = PokerColors.CrimsonFold,
            fg = Color(0xFFFFB4AB),
            title = "Hosting Credits Exhausted",
            subtitle = "Active hosted tables will pause until Hosting Credits are replenished.",
            isHealthy = false,
        )
        "FiveMinutes" -> BannerStyle(
            bg = Color(0x33E65100),
            border = Color(0xFFFF7043),
            fg = Color(0xFFFFAB91),
            title = "Critical Runway Warning (< 5 min)",
            subtitle = "Less than 5 minutes of table hosting runway remaining.",
            isHealthy = false,
        )
        "FifteenMinutes" -> BannerStyle(
            bg = Color(0x33FBBF24),
            border = PokerColors.SignalFair,
            fg = PokerColors.SignalFair,
            title = "Low Runway Warning (< 15 min)",
            subtitle = "Less than 15 minutes of table hosting runway remaining.",
            isHealthy = false,
        )
        else -> BannerStyle(
            bg = Color(0x221D8A5E),
            border = PokerColors.SignalGood.copy(alpha = 0.5f),
            fg = PokerColors.SignalGood,
            title = "Runway Status: Healthy",
            subtitle = "Your Hosting Credits balance is sufficient for current table activity.",
            isHealthy = true,
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, border, RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isHealthy) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(22.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextPrimary,
                )
            }
        }
    }
}

private data class BannerStyle(
    val bg: Color,
    val border: Color,
    val fg: Color,
    val title: String,
    val subtitle: String,
    val isHealthy: Boolean,
)

private fun formatMinutes(minutes: Long): String {
    if (minutes < 60L) return "${minutes}m"
    val hours = minutes / 60L
    val mins = minutes % 60L
    return if (mins == 0L) "${hours}h" else "${hours}h ${mins}m"
}
