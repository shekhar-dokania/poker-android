package com.example.clubpoker.ui.billing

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.RunwayEstimate
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.WalletSnapshot
import com.example.clubpoker.ui.common.ActiveServerTag
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingRunwayScreen(
    api: PokerApiClient,
    session: UserSession,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var wallet by remember { mutableStateOf<WalletSnapshot?>(null) }
    var runway by remember { mutableStateOf<RunwayEstimate?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadBilling() {
        scope.launch {
            loading = true
            errorMessage = null
            try {
                val (walletRes, runwayRes) = coroutineScope {
                    val w = async { api.getWallet(session.serverUrl, session.accessToken) }
                    val r = async { api.getRunway(session.serverUrl, session.accessToken) }
                    w.await() to r.await()
                }
                walletRes.onSuccess { wallet = it }
                runwayRes.onSuccess { runway = it }
                val firstErr = walletRes.exceptionOrNull() ?: runwayRes.exceptionOrNull()
                if (firstErr != null) {
                    errorMessage = firstErr.message ?: "Failed to load Hosting Credits"
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: "Failed to load Hosting Credits"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(session.accessToken, session.serverUrl) {
        loadBilling()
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
                            text = "Table hosting meter • ${ServerEnvironment.shortLabel(session.serverUrl)}",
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0x33B22A30)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = Color(0xFFFFB4AB),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { loadBilling() }) {
                            Text("Retry", color = PokerColors.Gold)
                        }
                    }
                }
            }

            if (loading && wallet == null && runway == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PokerColors.Gold)
                }
            } else {
                val balanceCenti = runway?.balanceCentiCredits ?: wallet?.balanceCentiCredits ?: 0L
                val creditsFormatted = String.format(Locale.US, "%.2f", balanceCenti / 100.0)

                // Wallet Balance Hero Card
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
                            text = "$balanceCenti CentiCredits • Owner #${runway?.ownerId ?: wallet?.ownerId ?: session.userId}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = PokerColors.TextMuted,
                        )
                    }
                }

                // Warning Status Banner
                val warning = runway?.warning ?: "None"
                RunwayWarningBanner(warning = warning)

                // Runway & Burn Metrics
                val burn = runway?.totalHourlyBurn ?: 0L
                val burnFormatted = String.format(Locale.US, "%.2f", burn / 100.0)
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
                                    text = "$burn CentiCredits/hr",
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

                // Active Metered Tables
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
