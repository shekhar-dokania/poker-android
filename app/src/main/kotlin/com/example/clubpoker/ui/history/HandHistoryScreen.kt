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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.data.HandSummaryItem
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.ui.common.ActiveServerTag
import com.example.clubpoker.ui.common.PokerStateCard
import com.example.clubpoker.ui.common.ScreenStateKind
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal const val HAND_HISTORY_PAGE_SIZE = 50

internal fun hasMoreHandHistoryPages(returnedCount: Int, pageSize: Int = HAND_HISTORY_PAGE_SIZE): Boolean =
    returnedCount >= pageSize

data class SessionSwingHighlight(
    val tag: String,
    val hand: HandSummaryItem,
    val statLabel: String,
    val toneKey: String, // "win" | "loss" | "pot"
)

internal fun selectSessionTopSwings(hands: List<HandSummaryItem>): List<SessionSwingHighlight> {
    if (hands.size < 3) return emptyList()
    val pickedIds = mutableSetOf<Long>()
    val result = mutableListOf<SessionSwingHighlight>()

    val biggestWin = hands
        .filter { (it.viewerNetDelta ?: 0L) > 0L }
        .maxByOrNull { it.viewerNetDelta ?: 0L }
    if (biggestWin != null) {
        val delta = biggestWin.viewerNetDelta ?: 0L
        pickedIds.add(biggestWin.handId)
        result.add(
            SessionSwingHighlight(
                tag = "Biggest Win",
                hand = biggestWin,
                statLabel = "+${delta} chips",
                toneKey = "win",
            ),
        )
    }

    val biggestLoss = hands
        .filter { it.handId !in pickedIds && (it.viewerNetDelta ?: 0L) < 0L }
        .minByOrNull { it.viewerNetDelta ?: 0L }
    if (biggestLoss != null) {
        val delta = biggestLoss.viewerNetDelta ?: 0L
        pickedIds.add(biggestLoss.handId)
        result.add(
            SessionSwingHighlight(
                tag = "Biggest Swing",
                hand = biggestLoss,
                statLabel = "${delta} chips",
                toneKey = "loss",
            ),
        )
    }

    val biggestPot = hands
        .filter { it.handId !in pickedIds && it.totalPot > 0L }
        .maxByOrNull { it.totalPot }
    if (biggestPot != null) {
        pickedIds.add(biggestPot.handId)
        result.add(
            SessionSwingHighlight(
                tag = "Biggest Pot",
                hand = biggestPot,
                statLabel = "Pot ${biggestPot.totalPot}",
                toneKey = "pot",
            ),
        )
    }

    return result
}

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

internal data class StreetActionChip(
    val stepIndex: Int,
    val seat: Int,
    val playerName: String,
    val label: String,
    val kind: String,
)

private fun shortPlayerName(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "Seat"
    val first = trimmed.split(Regex("\\s+")).firstOrNull().orEmpty()
    return if (first.length > 9) first.take(8) + "…" else first
}

internal fun computeStreetActions(
    replay: HandReplayView,
    street: ReplayPreviewStreet,
): List<StreetActionChip> {
    if (street == ReplayPreviewStreet.SHOWDOWN) return emptyList()
    val targetKey = when (street) {
        ReplayPreviewStreet.PRE -> "preflop"
        ReplayPreviewStreet.FLOP -> "flop"
        ReplayPreviewStreet.TURN -> "turn"
        ReplayPreviewStreet.RIVER -> "river"
        ReplayPreviewStreet.SHOWDOWN -> return emptyList()
    }
    val nameBySeat = replay.participants.associate { it.seat to shortPlayerName(it.displayName) }
    var aggressionCount = if (street == ReplayPreviewStreet.PRE) 1 else 0
    val chips = mutableListOf<StreetActionChip>()
    replay.timeline.forEachIndexed { idx, ev ->
        if (ev.street.trim().lowercase() != targetKey) return@forEachIndexed
        val kind = ev.kind.trim().lowercase()
        val label = when (kind) {
            "check" -> "X"
            "fold", "auto_fold" -> "F"
            "call" -> if (ev.amount > 0L) "C ${ev.amount}" else "C"
            "bet" -> {
                aggressionCount += 1
                if (ev.amount > 0L) "B ${ev.amount}" else "B"
            }
            "raise_to", "raise" -> {
                aggressionCount += 1
                val prefix = when (aggressionCount) {
                    1 -> "B"
                    2 -> "R"
                    else -> "${aggressionCount}B"
                }
                if (ev.amount > 0L) "$prefix ${ev.amount}" else prefix
            }
            else -> return@forEachIndexed
        }
        val seat = ev.seat ?: -1
        val playerName = nameBySeat[seat] ?: if (seat >= 0) "S${seat + 1}" else "Player"
        chips.add(
            StreetActionChip(
                stepIndex = idx + 1,
                seat = seat,
                playerName = playerName,
                label = label,
                kind = kind,
            ),
        )
    }
    return chips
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
    bottomOverlayPadding: androidx.compose.ui.unit.Dp = 0.dp,
    onOpenReplay: (handId: Long) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val fourColorDeck = remember(context) { UserPreferencesStore(context).loadDisplayPrefs().fourColorDeck }

    val cachedHands = remember(session.userId, session.serverUrl, tableIdOrCode) {
        ScreenDataCache.getTableHands(session.serverUrl, session.userId, tableIdOrCode)
    }
    var hands by remember(session.userId, session.serverUrl, tableIdOrCode) {
        mutableStateOf(cachedHands.orEmpty())
    }
    var loadingInitial by remember(session.userId, session.serverUrl, tableIdOrCode) {
        mutableStateOf(cachedHands == null)
    }
    var loadingOlder by remember { mutableStateOf(false) }
    var hasMore by remember(session.userId, session.serverUrl, tableIdOrCode) {
        mutableStateOf(cachedHands != null && hasMoreHandHistoryPages(cachedHands.size))
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var shareHandId by remember { mutableStateOf<Long?>(null) }
    var showFairDealGuide by remember { mutableStateOf(false) }

    fun loadFirstPage() {
        scope.launch {
            loadingInitial = true
            errorMessage = null
            api.listTableHands(session.serverUrl, session.accessToken, tableIdOrCode, cursor = null)
                .onSuccess { list ->
                    hands = list
                    hasMore = hasMoreHandHistoryPages(list.size)
                    ScreenDataCache.putTableHands(session.serverUrl, session.userId, tableIdOrCode, list)
                }
                .onFailure { err ->
                    val raw = err.message.orEmpty()
                    val isNotFound = raw.contains("404") ||
                        raw.contains("not_found", ignoreCase = true) ||
                        raw.contains("table not found", ignoreCase = true)
                    errorMessage = if (isNotFound) {
                        "This table has ended and its hand history is no longer available."
                    } else {
                        raw.ifBlank { "Failed to load hand history" }
                    }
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
                        val merged = hands + fresh
                        hands = merged
                        hasMore = hasMoreHandHistoryPages(older.size)
                        ScreenDataCache.putTableHands(session.serverUrl, session.userId, tableIdOrCode, merged)
                    }
                }
                .onFailure { err ->
                    val raw = err.message.orEmpty()
                    val isNotFound = raw.contains("404") ||
                        raw.contains("not_found", ignoreCase = true) ||
                        raw.contains("table not found", ignoreCase = true)
                    errorMessage = if (isNotFound) {
                        "This table has ended and its hand history is no longer available."
                    } else {
                        raw.ifBlank { "Failed to load older hands" }
                    }
                }
            loadingOlder = false
        }
    }

    LaunchedEffect(tableIdOrCode, session.userId, session.serverUrl) {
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
                    IconButton(onClick = { showFairDealGuide = true }) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Fair Deal & Hand Security",
                            tint = PokerColors.SignalGood,
                        )
                    }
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
            com.example.clubpoker.ui.common.TopMessageBanner(
                message = errorMessage,
                tone = com.example.clubpoker.ui.common.TopBannerTone.ERROR,
                maxWidth = 720.dp,
                actionLabel = "Retry",
                onAction = { loadFirstPage() },
                onDismiss = { errorMessage = null },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            // Full-height scrollable list of enriched hand cards
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { Spacer(modifier = Modifier.height(6.dp)) }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(PokerColors.SignalGood.copy(alpha = 0.09f))
                            .border(1.dp, PokerColors.SignalGood.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                            .clickable { showFairDealGuide = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = PokerColors.SignalGood,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Every hand is sealed before the flop — tap Step Replay to verify.",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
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
                            DelayedLoadingSpinner(visible = true)
                        }
                    }
                } else if (hands.isEmpty() && !errorMessage.isNullOrBlank()) {
                    item {
                        PokerStateCard(
                            kind = ScreenStateKind.ERROR,
                            title = "Couldn't Load Hand History",
                            message = errorMessage!!,
                            retryLabel = "Retry",
                            onRetry = { loadFirstPage() },
                        )
                    }
                } else if (hands.isEmpty()) {
                    item {
                        PokerStateCard(
                            kind = ScreenStateKind.EMPTY,
                            title = "No Hands Recorded Yet",
                            message = "Completed hands at this table will appear here with pot totals, chip results, and full street-by-street replays.",
                        )
                    }
                } else {
                    val topSwings = selectSessionTopSwings(hands)
                    if (topSwings.isNotEmpty()) {
                        item(key = "session_top_swings") {
                            SessionTopSwingsStrip(
                                highlights = topSwings,
                                onOpenReplay = onOpenReplay,
                            )
                        }
                    }

                    items(hands, key = { it.handId }) { item ->
                        HandSummaryCard(
                            item = item,
                            selected = false,
                            fourColorDeck = fourColorDeck,
                            onSelect = { onOpenReplay(item.handId) },
                            onShare = { shareHandId = item.handId },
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

                item { Spacer(modifier = Modifier.height(24.dp + bottomOverlayPadding)) }
            }
        }
    }

    if (showFairDealGuide) {
        com.example.clubpoker.ui.components.FairDealSecuritySheet(
            liveContext = null,
            onDismiss = { showFairDealGuide = false },
        )
    }

    val pendingShareId = shareHandId
    if (pendingShareId != null) {
        ShareHandBottomSheet(
            api = api,
            session = session,
            handId = pendingShareId,
            onDismiss = { shareHandId = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HandSummaryCard(
    item: HandSummaryItem,
    selected: Boolean,
    fourColorDeck: Boolean,
    onSelect: () -> Unit,
    onShare: () -> Unit,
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
                    modifier = Modifier.weight(1f),
                ) {
                    val displayNum = if (item.handNumber > 0L) item.handNumber else item.handId
                    val handLabel = if (displayNum > 0L) "Hand #$displayNum" else "Hand"
                    val variantPart = item.variant.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                    val stakesPart = if (item.smallBlind > 0L && item.bigBlind > 0L) " ${item.smallBlind}/${item.bigBlind}" else ""
                    val titleText = "$handLabel$variantPart$stakesPart"
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) PokerColors.Gold else PokerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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

            val outcomeText = buildString {
                if (item.winnerNames.isNotEmpty()) {
                    val names = item.winnerNames.joinToString(" & ")
                    append(if (item.winnerNames.size > 1) "Split: $names" else "$names won ${item.totalPot}")
                } else {
                    append("Pot: ${item.totalPot} chips")
                }
                if (item.winningHand.isNotBlank()) {
                    append(" • ")
                    append(item.winningHand)
                }
            }
            Text(
                text = outcomeText,
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.Gold,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val heroCards = item.viewerHoleCards.filterNotNull().filter { it in 0..51 }
            val boardCards = item.boardA.filter { it in 0..51 }
            if (heroCards.isNotEmpty() || boardCards.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (heroCards.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            heroCards.forEach { c ->
                                com.example.clubpoker.ui.table.PlayingCardView(
                                    card = com.example.clubpoker.proto.PokerCard(c),
                                    width = 19.dp,
                                    height = 27.dp,
                                    fourColorDeck = fourColorDeck,
                                )
                            }
                        }
                    }
                    if (heroCards.isNotEmpty() && boardCards.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(20.dp)
                                .background(PokerColors.SurfaceElevated),
                        )
                    }
                    if (boardCards.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            boardCards.forEach { c ->
                                com.example.clubpoker.ui.table.PlayingCardView(
                                    card = com.example.clubpoker.proto.PokerCard(c),
                                    width = 19.dp,
                                    height = 27.dp,
                                    fourColorDeck = fourColorDeck,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Hand",
                            tint = PokerColors.Gold,
                            modifier = Modifier.size(16.dp),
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
private fun SessionTopSwingsStrip(
    highlights: List<SessionSwingHighlight>,
    onOpenReplay: (handId: Long) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Key Hands",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = PokerColors.Gold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("history_top_swings_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            highlights.forEach { item ->
                val accent = when (item.toneKey) {
                    "win" -> PokerColors.SignalGood
                    "loss" -> PokerColors.SignalPoor
                    else -> PokerColors.Gold
                }
                val displayNum = if (item.hand.handNumber > 0L) item.hand.handNumber else item.hand.handId
                val handCaption = buildString {
                    if (displayNum > 0L) append("Hand #$displayNum")
                    if (item.hand.winningHand.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(item.hand.winningHand)
                    }
                }.ifBlank { "Tap to replay" }
                Column(
                    modifier = Modifier
                        .widthIn(min = 148.dp, max = 186.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PokerColors.SurfaceDark)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable { onOpenReplay(item.hand.handId) }
                        .padding(horizontal = 11.dp, vertical = 9.dp)
                        .testTag("history_swing_card_${item.hand.handId}"),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = item.tag.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        maxLines = 1,
                    )
                    Text(
                        text = item.statLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = handCaption,
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
