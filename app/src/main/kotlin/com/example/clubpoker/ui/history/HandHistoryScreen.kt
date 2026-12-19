package com.example.clubpoker.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.data.HandSummaryItem
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.UserPreferencesStore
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

internal enum class ReplayPreviewStreet(val label: String) {
    PRE("Pre"),
    FLOP("Flop"),
    TURN("Turn"),
    RIVER("River"),
    SHOWDOWN("Showdown"),
}

internal fun computeStepIndexForPreviewStreet(
    replay: HandReplayView,
    street: ReplayPreviewStreet,
): Int {
    val timeline = replay.timeline
    if (timeline.isEmpty()) return 0
    if (street == ReplayPreviewStreet.SHOWDOWN) return timeline.size

    val targetKey = when (street) {
        ReplayPreviewStreet.PRE -> "preflop"
        ReplayPreviewStreet.FLOP -> "flop"
        ReplayPreviewStreet.TURN -> "turn"
        ReplayPreviewStreet.RIVER -> "river"
        ReplayPreviewStreet.SHOWDOWN -> "showdown"
    }

    var lastIdxForStreet = -1
    timeline.forEachIndexed { idx, ev ->
        val evStreet = ev.street.trim().lowercase()
        if (evStreet == targetKey && ev.kind != "pot_award" && ev.kind != "showdown") {
            lastIdxForStreet = idx
        }
    }
    if (lastIdxForStreet >= 0) {
        return lastIdxForStreet + 1
    }
    return when (street) {
        ReplayPreviewStreet.PRE -> 0
        else -> timeline.size
    }
}

internal fun availablePreviewStreets(replay: HandReplayView): Set<ReplayPreviewStreet> {
    val set = mutableSetOf(ReplayPreviewStreet.PRE, ReplayPreviewStreet.SHOWDOWN)
    replay.timeline.forEach { ev ->
        when (ev.street.trim().lowercase()) {
            "flop" -> set.add(ReplayPreviewStreet.FLOP)
            "turn" -> set.add(ReplayPreviewStreet.TURN)
            "river" -> set.add(ReplayPreviewStreet.RIVER)
        }
    }
    return set
}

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
    val context = LocalContext.current
    val fourColorDeck = remember(context) { UserPreferencesStore(context).loadDisplayPrefs().fourColorDeck }

    var hands by remember { mutableStateOf<List<HandSummaryItem>>(emptyList()) }
    var loadingInitial by remember { mutableStateOf(false) }
    var loadingOlder by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var selectedHandId by remember { mutableStateOf<Long?>(null) }
    var replayCache by remember { mutableStateOf<Map<Long, HandReplayView>>(emptyMap()) }
    var previewLoading by remember { mutableStateOf(false) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var selectedStreet by remember { mutableStateOf(ReplayPreviewStreet.SHOWDOWN) }

    fun loadFirstPage() {
        scope.launch {
            loadingInitial = true
            errorMessage = null
            api.listTableHands(session.serverUrl, session.accessToken, tableIdOrCode, cursor = null)
                .onSuccess { list ->
                    hands = list
                    hasMore = hasMoreHandHistoryPages(list.size)
                    if (selectedHandId == null || list.none { it.handId == selectedHandId }) {
                        selectedHandId = list.firstOrNull()?.handId
                        selectedStreet = ReplayPreviewStreet.SHOWDOWN
                    }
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

    LaunchedEffect(selectedHandId, session.accessToken, session.serverUrl) {
        val targetId = selectedHandId ?: return@LaunchedEffect
        if (replayCache[targetId] != null) {
            previewError = null
            previewLoading = false
            return@LaunchedEffect
        }
        previewLoading = true
        previewError = null
        api.getHandReplay(session.serverUrl, session.accessToken, targetId)
            .onSuccess { view ->
                replayCache = replayCache + (targetId to view)
            }
            .onFailure { err ->
                previewError = err.message ?: "Unable to load hand preview"
            }
        previewLoading = false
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
                        val durationSuffix = hands.firstOrNull()?.tableCreatedAtMs?.takeIf { it > 0L }?.let { created ->
                            val endMs = hands.firstOrNull()?.tableTerminatedAtMs ?: System.currentTimeMillis()
                            val diffSec = ((endMs - created) / 1000L).coerceAtLeast(0L)
                            val hours = diffSec / 3600L
                            val mins = (diffSec % 3600L) / 60L
                            if (hours > 0L) " • ${hours}h ${mins}m" else " • ${mins.coerceAtLeast(1L)}m"
                        } ?: ""
                        Text(
                            text = "$tableName$durationSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // TOP SECTION (~46% height): Bounded interactive Real-Table Preview (zero overlap into list below)
            if (hands.isNotEmpty()) {
                val activeId = selectedHandId ?: hands.first().handId
                val cachedReplay = replayCache[activeId]

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.46f)
                        .clipToBounds()
                        .background(Color(0xFF07130E))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .weight(1f)
                            .clipToBounds(),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            cachedReplay != null -> {
                                val stepIdx = remember(cachedReplay, selectedStreet) {
                                    computeStepIndexForPreviewStreet(cachedReplay, selectedStreet)
                                }
                                val frame = remember(cachedReplay, stepIdx) {
                                    computeReplayFrame(cachedReplay, stepIdx)
                                }
                                ReplayPokerTable(
                                    replay = cachedReplay,
                                    frame = frame,
                                    heroUserId = session.userId,
                                    fourColorDeck = fourColorDeck,
                                )
                            }
                            previewLoading -> {
                                CircularProgressIndicator(color = PokerColors.Gold, modifier = Modifier.size(28.dp))
                            }
                            else -> {
                                Text(
                                    text = previewError ?: "Select a hand to preview",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.TextMuted,
                                )
                            }
                        }
                    }

                    // Street selector pills + Step Replay button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val avail = remember(cachedReplay) {
                            cachedReplay?.let { availablePreviewStreets(it) } ?: setOf(ReplayPreviewStreet.SHOWDOWN)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ReplayPreviewStreet.entries.forEach { st ->
                                val enabled = st in avail
                                val isSelected = selectedStreet == st
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            when {
                                                isSelected -> PokerColors.Gold
                                                enabled -> PokerColors.SurfaceDark
                                                else -> Color(0x5512201A)
                                            },
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = when {
                                                isSelected -> PokerColors.Gold
                                                enabled -> PokerColors.SurfaceElevated
                                                else -> Color(0x22FFFFFF)
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                        )
                                        .clickable(enabled = enabled) { selectedStreet = st }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = st.label,
                                        color = when {
                                            isSelected -> Color(0xFF1A1304)
                                            enabled -> PokerColors.TextPrimary
                                            else -> PokerColors.TextMuted.copy(alpha = 0.45f)
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { onOpenReplay(activeId) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PokerColors.Gold,
                                contentColor = Color(0xFF1A1304),
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .height(30.dp),
                        ) {
                            Text("Step Replay ›", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                    }
                }

                HorizontalDivider(color = PokerColors.Gold.copy(alpha = 0.35f), thickness = 1.dp)
            }

            // BOTTOM SECTION: Scrollable List of Hands
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .weight(if (hands.isNotEmpty()) 0.54f else 1f)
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
                            selected = item.handId == selectedHandId,
                            onSelect = {
                                selectedHandId = item.handId
                                selectedStreet = ReplayPreviewStreet.SHOWDOWN
                            },
                            onOpenReplay = { onOpenReplay(item.handId) },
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HandSummaryCard(
    item: HandSummaryItem,
    selected: Boolean,
    onSelect: () -> Unit,
    onOpenReplay: () -> Unit,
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
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFF132A21) else PokerColors.SurfaceDark,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) PokerColors.Gold else PokerColors.SurfaceElevated,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onSelect),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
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
                    val displayNum = if (item.handNumber > 0L) item.handNumber else item.handId
                    val handLabel = if (displayNum > 0L) "Hand #$displayNum" else "Hand"
                    val titleText = if (formattedTime.isNotBlank()) "$handLabel • $formattedTime" else handLabel
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) PokerColors.Gold else PokerColors.TextPrimary,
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onOpenReplay,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp),
                    ) {
                        Text("Replay ›", color = PokerColors.Gold, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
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
