package com.example.clubpoker.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.ApiHttpException
import com.example.clubpoker.data.CreditPassOption
import com.example.clubpoker.data.RedeemStatsPassResponse
import com.example.clubpoker.data.RemoteStatsConfig
import com.example.clubpoker.data.StatsEntitlement
import com.example.clubpoker.data.TrialActivationResponse
import com.example.clubpoker.data.formatPassDurationLabel
import com.example.clubpoker.data.formatStatsTierLabel
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.billing.formatCredits
import com.example.clubpoker.ui.common.TopBannerTone
import com.example.clubpoker.ui.common.TopMessageBanner
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch
import java.util.UUID

internal data class ProSubscriptionOption(
    val sku: String,
    val title: String,
    val subtitle: String,
    val testTag: String,
    val badge: String? = null,
    val isHighlighted: Boolean = false,
)

internal fun buildProSubscriptionOptions(remoteStatsConfig: RemoteStatsConfig): List<ProSubscriptionOption> {
    val monthlySku = remoteStatsConfig.proMonthlySku.trim()
    val annualSku = remoteStatsConfig.proAnnualSku.trim()
    return buildList {
        if (monthlySku.isNotEmpty()) {
            add(
                ProSubscriptionOption(
                    sku = monthlySku,
                    title = "Pro Monthly",
                    subtitle = "Auto-renewing Google Play subscription",
                    testTag = "stats_sub_monthly_btn",
                ),
            )
        }
        if (annualSku.isNotEmpty()) {
            add(
                ProSubscriptionOption(
                    sku = annualSku,
                    title = "Pro Annual",
                    subtitle = "Auto-renewing Google Play subscription",
                    testTag = "stats_sub_annual_btn",
                    badge = "BEST VALUE",
                    isHighlighted = true,
                ),
            )
        }
    }
}

internal fun nextPassRedemptionKey(
    currentPassKind: String?,
    currentKey: String?,
    selectedPassKind: String,
    keyGenerator: () -> String = { UUID.randomUUID().toString() },
): Pair<String, String> {
    if (currentPassKind == selectedPassKind && !currentKey.isNullOrBlank()) {
        return selectedPassKind to currentKey
    }
    return selectedPassKind to keyGenerator()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsProPaywallSheet(
    remoteStatsConfig: RemoteStatsConfig,
    initialEntitlement: StatsEntitlement? = null,
    initialWalletCentiCredits: Long? = null,
    onLoadEntitlement: suspend () -> Result<StatsEntitlement>,
    onLoadWalletCentiCredits: (suspend () -> Result<Long>)? = null,
    onStartTrial: suspend () -> Result<TrialActivationResponse>,
    onRedeemPass: suspend (passKind: String, idempotencyKey: String) -> Result<RedeemStatsPassResponse>,
    onOpenBilling: (() -> Unit)? = null,
    onSubscribeSku: ((String) -> Unit)? = null,
    onEntitlementUpdated: (StatsEntitlement) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var entitlement by remember(initialEntitlement) { mutableStateOf(initialEntitlement) }
    var walletCentiCredits by remember(initialWalletCentiCredits) { mutableStateOf(initialWalletCentiCredits) }
    var loading by remember { mutableStateOf(initialEntitlement == null) }
    var busyAction by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }
    var showTopUpCta by remember { mutableStateOf(false) }
    var pendingConfirmPass by remember { mutableStateOf<CreditPassOption?>(null) }
    var activeAttemptPassKind by remember { mutableStateOf<String?>(null) }
    var activeAttemptIdempotencyKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (entitlement == null) loading = true
        if (onLoadWalletCentiCredits != null) {
            launch {
                onLoadWalletCentiCredits()
                    .onSuccess { balance -> walletCentiCredits = balance }
            }
        }
        onLoadEntitlement()
            .onSuccess { fetched ->
                entitlement = fetched
                loading = false
            }
            .onFailure { err ->
                loading = false
                errorMsg = err.userFriendlyMessage("Unable to load Table Intel Pro status.")
            }
    }

    fun executePassRedemption(pass: CreditPassOption) {
        if (busyAction != null) return
        val (attemptKind, idemKey) = nextPassRedemptionKey(
            currentPassKind = activeAttemptPassKind,
            currentKey = activeAttemptIdempotencyKey,
            selectedPassKind = pass.passKind,
        )
        activeAttemptPassKind = attemptKind
        activeAttemptIdempotencyKey = idemKey
        busyAction = pass.passKind
        errorMsg = null
        successMsg = null
        showTopUpCta = false
        scope.launch {
            onRedeemPass(pass.passKind, idemKey)
                .onSuccess { res ->
                    entitlement = res.entitlement
                    walletCentiCredits = res.balanceAfterCenti
                    activeAttemptPassKind = null
                    activeAttemptIdempotencyKey = null
                    showTopUpCta = false
                    onEntitlementUpdated(res.entitlement)
                    successMsg = "${formatPassDurationLabel(res.passKind)} activated! Remaining balance: ${formatCredits(res.balanceAfterCenti)} Credits."
                    busyAction = null
                }
                .onFailure { err ->
                    val isShort = err is ApiHttpException &&
                        (err.statusCode == 402 || err.errorCode.equals("insufficient_credits", ignoreCase = true))
                    showTopUpCta = isShort
                    errorMsg = if (isShort) {
                        "Not enough Hosting Credits for the ${formatPassDurationLabel(pass.passKind)}. Top up your wallet and try again."
                    } else {
                        err.userFriendlyMessage("Unable to redeem credit pass.")
                    }
                    busyAction = null
                }
        }
    }

    val effectivePasses: List<CreditPassOption> = entitlement?.creditPasses?.takeIf { it.isNotEmpty() }
        ?: listOf(
            CreditPassOption("24h", remoteStatsConfig.creditPass24hCostCenti, 86_400L),
            CreditPassOption("7d", remoteStatsConfig.creditPass7dCostCenti, 604_800L),
            CreditPassOption("30d", remoteStatsConfig.creditPass30dCostCenti, 2_592_000L),
        )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = "Table Intel Pro",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = PokerColors.TextPrimary,
                        )
                        Text(
                            text = "Smart HUD & historical opponent scouting",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = PokerColors.TextMuted)
                }
            }

            TopMessageBanner(
                message = errorMsg,
                tone = TopBannerTone.ERROR,
                onDismiss = {
                    errorMsg = null
                    showTopUpCta = false
                },
            )
            if (showTopUpCta && onOpenBilling != null) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenBilling()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1405),
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    Text(
                        text = "Top Up Credits",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            TopMessageBanner(
                message = successMsg,
                tone = TopBannerTone.SUCCESS,
                onDismiss = { successMsg = null },
            )

            val ent = entitlement
            if (ent != null && ent.isPro) {
                val expiry = formatStatsExpiryTimestamp(ent.expiresAtSecs)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = PokerColors.EmeraldAction.copy(alpha = 0.2f)),
                    border = BorderStroke(1.dp, PokerColors.SignalGood.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Active: ${formatStatsTierLabel(ent.tier)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = PokerColors.SignalGood,
                            )
                            Text(
                                text = "Extend anytime with a Hosting Credit Pass below.",
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.TextMuted,
                            )
                        }
                        if (!expiry.isNullOrBlank()) {
                            Text(
                                text = expiry,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PokerColors.Gold,
                            )
                        }
                    }
                }
            }

            // Free vs Pro Comparison Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PokerColors.DeepBg),
                border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Feature",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                            modifier = Modifier.weight(1.7f),
                        )
                        Text(
                            text = "Free",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.6f),
                        )
                        Text(
                            text = "Pro",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.Gold,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.6f),
                        )
                    }
                    HorizontalDivider(color = PokerColors.SurfaceElevated)
                    ComparisonRow("Basic HUD (VPIP / PFR / Archetype)", freeIncluded = true, proIncluded = true)
                    ComparisonRow("Career Basics & Tournament Summary", freeIncluded = true, proIncluded = true)
                    ComparisonRow("Color Tags (Red / Green / Blue)", freeIncluded = true, proIncluded = true)
                    ComparisonRow("Full Preflop / Postflop / Sizing Stats", freeIncluded = false, proIncluded = true)
                    ComparisonRow("Positional & Stack-Depth Splits", freeIncluded = false, proIncluded = true)
                    ComparisonRow("Showdown vs Non-Showdown BB/100", freeIncluded = false, proIncluded = true)
                    ComparisonRow("How to Exploit Tips & Leak Finder", freeIncluded = false, proIncluded = true)
                    ComparisonRow("Head-to-Head (Vs You) & Showdowns", freeIncluded = false, proIncluded = true)
                    ComparisonRow("Yellow / Purple Tags & Written Notes", freeIncluded = false, proIncluded = true)
                }
            }

            if (loading && ent == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PokerColors.Gold, modifier = Modifier.size(24.dp))
                }
            }

            if (ent?.trialAvailable == true) {
                Button(
                    onClick = {
                        if (busyAction != null) return@Button
                        busyAction = "trial"
                        errorMsg = null
                        successMsg = null
                        scope.launch {
                            onStartTrial()
                                .onSuccess { res ->
                                    entitlement = res.entitlement
                                    onEntitlementUpdated(res.entitlement)
                                    successMsg = if (res.activated) {
                                        "${remoteStatsConfig.proTrialDays}-day Pro Trial activated!"
                                    } else {
                                        "Your free trial has already been used."
                                    }
                                    busyAction = null
                                }
                                .onFailure { err ->
                                    errorMsg = err.userFriendlyMessage("Unable to activate free trial.")
                                    busyAction = null
                                }
                        }
                    },
                    enabled = busyAction == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1405),
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("stats_trial_btn"),
                ) {
                    if (busyAction == "trial") {
                        CircularProgressIndicator(color = Color(0xFF1A1405), modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "Start ${remoteStatsConfig.proTrialDays}-Day Free Trial",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            val subOptions = remember(remoteStatsConfig.proMonthlySku, remoteStatsConfig.proAnnualSku) {
                buildProSubscriptionOptions(remoteStatsConfig)
            }
            if (subOptions.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stats_pro_subscriptions_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Google Play Subscription",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                    subOptions.forEach { option ->
                        ProSubscriptionCard(
                            option = option,
                            enabled = busyAction == null && onSubscribeSku != null,
                            onSubscribe = { onSubscribeSku?.invoke(option.sku) },
                        )
                    }
                    Text(
                        text = "Manage or cancel anytime in Google Play Subscriptions.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider(
                        color = PokerColors.SurfaceElevated,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Hosting Credit Passes",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                val balText = walletCentiCredits?.let { "${formatCredits(it)} Credits" } ?: "—"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(PokerColors.Gold.copy(alpha = 0.14f))
                        .border(1.dp, PokerColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "Balance: $balText",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.Gold,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                effectivePasses.forEach { pass ->
                    val isBusy = busyAction == pass.passKind
                    val costLabel = "${formatCredits(pass.costCenti)} Credits"
                    val isRecommended = pass.passKind.equals("7d", ignoreCase = true)
                    OutlinedButton(
                        onClick = {
                            if (busyAction != null) return@OutlinedButton
                            pendingConfirmPass = pass
                        },
                        enabled = busyAction == null,
                        border = BorderStroke(
                            width = if (isRecommended) 1.5.dp else 1.dp,
                            color = if (isRecommended) PokerColors.Gold else PokerColors.SurfaceElevated,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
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
                                Text(
                                    text = formatPassDurationLabel(pass.passKind),
                                    color = PokerColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (isRecommended) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(PokerColors.Gold.copy(alpha = 0.2f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "POPULAR",
                                            color = PokerColors.Gold,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                            }
                            if (isBusy) {
                                CircularProgressIndicator(color = PokerColors.Gold, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text(
                                    text = costLabel,
                                    color = PokerColors.Gold,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Play Chips • Virtual Chip Win Rate (BB/100) • No Cash Value. Hosting Credit Passes grant temporary access to Table Intel Pro analytics and do not affect card dealing or outcomes.",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.TextMuted.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }

    val confirmPass = pendingConfirmPass
    if (confirmPass != null) {
        val currentBal = walletCentiCredits
        AlertDialog(
            onDismissRequest = { pendingConfirmPass = null },
            containerColor = PokerColors.SurfaceDark,
            title = {
                Text(
                    text = "Confirm Pro Pass",
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Unlock ${formatPassDurationLabel(confirmPass.passKind)} for ${formatCredits(confirmPass.costCenti)} Credits?",
                        color = PokerColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (currentBal != null) {
                        val isShort = currentBal < confirmPass.costCenti
                        Text(
                            text = if (isShort) {
                                "Current balance: ${formatCredits(currentBal)} Credits (insufficient — you can top up after)."
                            } else {
                                "Current balance: ${formatCredits(currentBal)} Credits"
                            },
                            color = if (isShort) PokerColors.SignalFair else PokerColors.TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmPass = null
                        executePassRedemption(confirmPass)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1405),
                    ),
                ) {
                    Text("Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmPass = null }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }
}

@Composable
private fun ProSubscriptionCard(
    option: ProSubscriptionOption,
    enabled: Boolean,
    onSubscribe: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (option.isHighlighted) PokerColors.Gold.copy(alpha = 0.10f) else PokerColors.DeepBg,
        ),
        border = BorderStroke(
            width = if (option.isHighlighted) 1.5.dp else 1.dp,
            color = if (option.isHighlighted) PokerColors.Gold else PokerColors.SurfaceElevated,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = option.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = PokerColors.TextPrimary,
                    )
                    if (!option.badge.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.Gold.copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = option.badge,
                                color = PokerColors.Gold,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted,
                )
            }
            Button(
                onClick = onSubscribe,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (option.isHighlighted) PokerColors.Gold else PokerColors.SurfaceElevated,
                    contentColor = if (option.isHighlighted) Color(0xFF1A1405) else PokerColors.TextPrimary,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag(option.testTag),
            ) {
                Text(
                    text = if (enabled) "Subscribe" else "Soon",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ComparisonRow(
    feature: String,
    freeIncluded: Boolean,
    proIncluded: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = feature,
            style = MaterialTheme.typography.bodySmall,
            color = PokerColors.TextPrimary,
            modifier = Modifier.weight(1.7f),
        )
        Box(modifier = Modifier.weight(0.6f), contentAlignment = Alignment.Center) {
            if (freeIncluded) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Included", tint = PokerColors.SignalGood, modifier = Modifier.size(16.dp))
            } else {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = PokerColors.TextMuted.copy(alpha = 0.55f), modifier = Modifier.size(14.dp))
            }
        }
        Box(modifier = Modifier.weight(0.6f), contentAlignment = Alignment.Center) {
            if (proIncluded) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Included", tint = PokerColors.Gold, modifier = Modifier.size(16.dp))
            }
        }
    }
}
