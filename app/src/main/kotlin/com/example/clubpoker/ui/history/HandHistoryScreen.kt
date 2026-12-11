package com.example.clubpoker.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.clubpoker.data.HandSummaryItem
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.ui.common.ActiveServerTag
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal const val HAND_HISTORY_PAGE_SIZE = 50

internal fun hasMoreHandHistoryPages(returnedCount: Int, pageSize: Int = HAND_HISTORY_PAGE_SIZE): Boolean =
    returnedCount >= pageSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandHistoryScreen(
    api: PokerApiClient,
    session: UserSession,
    tableIdOrCode: String,
    tableName: String,
    onOpenReplay: (handId: Long) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var hands by remember { mutableStateOf<List<HandSummaryItem>>(emptyList()) }
    var loadingInitial by remember { mutableStateOf(false) }
    var loadingOlder by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadFirstPage() {
        scope.launch {
            loadingInitial = true
            errorMessage = null
            api.listTableHands(session.serverUrl, session.accessToken, tableIdOrCode, cursor = null)
                .onSuccess { list ->
                    hands = list
                    hasMore = hasMoreHandHistoryPages(list.size)
                }
                .onFailure { err ->
                    errorMessage = err.message ?: "Failed to load hand history"
                }
            loadingInitial = false
        }
    }

    fun loadOlderHands() {
        val lastId = hands.lastOrNull()?.handId ?: return
        if (loadingOlder || !hasMore) return
        scope.launch {
            loadingOlder = true
            errorMessage = null
            api.listTableHands(session.serverUrl, session.accessToken, tableIdOrCode, cursor = lastId)
                .onSuccess { older ->
                    val existingIds = hands.map { it.handId }.toSet()
                    val fresh = older.filterNot { it.handId in existingIds }
                    if (fresh.isEmpty()) {
                        hasMore = false
                    } else {
                        hands = hands + fresh
                        hasMore = hasMoreHandHistoryPages(older.size)
                    }
                }
                .onFailure { err ->
                    errorMessage = err.message ?: "Failed to load older hands"
                }
            loadingOlder = false
        }
    }

    LaunchedEffect(tableIdOrCode, session.accessToken, session.serverUrl) {
        loadFirstPage()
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
                            text = "Hand History",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "$tableName • Table $tableIdOrCode • ${ServerEnvironment.shortLabel(session.serverUrl)}",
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
                    IconButton(onClick = { loadFirstPage() }, enabled = !loadingInitial) {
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Spacer(modifier = Modifier.height(6.dp)) }

            if (errorMessage != null) {
                item {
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
                            TextButton(onClick = { loadFirstPage() }) {
                                Text("Retry", color = PokerColors.Gold)
                            }
                        }
                    }
                }
            }

            if (loadingInitial && hands.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = PokerColors.Gold)
                    }
                }
            } else if (hands.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "No Hands Recorded Yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Completed hands at this table will appear here with pot totals, chip results, and full street-by-street replays.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                            )
                        }
                    }
                }
            } else {
                items(hands, key = { it.handId }) { item ->
                    HandSummaryCard(
                        item = item,
                        onClick = { onOpenReplay(item.handId) },
                    )
                }

                if (hasMore) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            OutlinedButton(
                                onClick = { loadOlderHands() },
                                enabled = !loadingOlder,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (loadingOlder) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = PokerColors.Gold,
                                    )
                                } else {
                                    Text(
                                        text = "Load Older Hands",
                                        color = PokerColors.Gold,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HandSummaryCard(
    item: HandSummaryItem,
    onClick: () -> Unit,
) {
    val delta = item.viewerNetDelta
    val deltaText = when {
        delta == null -> "—"
        delta > 0L -> "+$delta chips"
        delta < 0L -> "$delta chips"
        else -> "0 chips"
    }
    val deltaColor = when {
        delta == null || delta == 0L -> PokerColors.TextMuted
        delta > 0L -> PokerColors.SignalGood
        else -> PokerColors.SignalPoor
    }

    val formattedTime = remember(item.timestampMs) {
        if (item.timestampMs <= 0L) {
            ""
        } else {
            SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(item.timestampMs))
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Hand #${item.handId}",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                    if (item.bookmarked) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = "Bookmarked",
                            tint = PokerColors.Gold,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = deltaColor,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pot: ${item.totalPot} chips",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.Medium,
                )
                if (formattedTime.isNotEmpty()) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
            }

            if (item.wentToShowdown || item.hasRabbitHunt || item.bookmarked) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.wentToShowdown) {
                        HistoryBadge("Showdown", PokerColors.EmeraldAction)
                    }
                    if (item.hasRabbitHunt) {
                        HistoryBadge("Rabbit Hunt", PokerColors.CallSlate)
                    }
                    if (item.bookmarked) {
                        HistoryBadge("Bookmarked", PokerColors.GoldSoft, textColor = PokerColors.Gold)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryBadge(
    label: String,
    bgColor: Color,
    textColor: Color = Color.White,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor.copy(alpha = 0.25f))
            .border(1.dp, bgColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
        )
    }
}
