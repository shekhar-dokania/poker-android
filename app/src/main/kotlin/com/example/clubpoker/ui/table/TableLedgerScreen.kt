package com.example.clubpoker.ui.table

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.TableAwardItem
import com.example.clubpoker.data.TableAwardsResponse
import com.example.clubpoker.data.TableLedgerPlayerRow
import com.example.clubpoker.data.TableLedgerResponse
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.TopBannerTone
import com.example.clubpoker.ui.common.TopMessageBanner
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableLedgerScreen(
    api: PokerApiClient,
    session: UserSession,
    tableIdOrCode: String,
    initialTableName: String,
    onOpenHandHistory: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onOpenTable: ((tableIdOrCode: String, tableName: String) -> Unit)? = null,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val cachedLedger = remember(session.userId, session.serverUrl, tableIdOrCode) {
        ScreenDataCache.getTableLedger(session.serverUrl, session.userId, tableIdOrCode)
    }
    var ledger by remember(session.userId, session.serverUrl, tableIdOrCode) {
        mutableStateOf(cachedLedger)
    }
    var awardsResponse by remember(session.userId, session.serverUrl, tableIdOrCode) {
        mutableStateOf<TableAwardsResponse?>(null)
    }
    var loading by remember(session.userId, session.serverUrl, tableIdOrCode) {
        mutableStateOf(cachedLedger == null)
    }
    var sharingAwards by remember { mutableStateOf(false) }
    var rematchBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadLedger() {
        scope.launch {
            loading = true
            errorMessage = null
            // Fetch Awards Night recap concurrently — silent fallback on 404 or error (N-1 safe).
            launch {
                api.getTableAwards(session.serverUrl, session.accessToken, tableIdOrCode)
                    .onSuccess { awardsResponse = it }
            }
            api.getTableLedger(session.serverUrl, session.accessToken, tableIdOrCode)
                .onSuccess {
                    ledger = it
                    ScreenDataCache.putTableLedger(session.serverUrl, session.userId, tableIdOrCode, it)
                }
                .onFailure { err ->
                    val raw = err.message.orEmpty()
                    val isNotFound = raw.contains("404") ||
                        raw.contains("not_found", ignoreCase = true) ||
                        raw.contains("table not found", ignoreCase = true)
                    errorMessage = if (isNotFound) {
                        "This table has ended and its ledger is no longer available."
                    } else {
                        raw.ifBlank { "Failed to load table ledger" }
                    }
                }
            loading = false
        }
    }

    LaunchedEffect(tableIdOrCode) {
        loadLedger()
    }

    val titleName = ledger?.tableName?.takeIf { it.isNotBlank() } ?: initialTableName

    Scaffold(
        containerColor = PokerColors.DeepBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PokerColors.SheetBg,
                    titleContentColor = PokerColors.TextPrimary,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PokerColors.TextPrimary,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "$titleName Ledger",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val info = ledger
                        if (info != null) {
                            Text(
                                text = "${info.variant.uppercase()} • ${info.smallBlind}/${info.bigBlind} • Play Chips",
                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                color = PokerColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val target = ledger?.tableId?.toString() ?: tableIdOrCode
                            onOpenHandHistory(target, titleName)
                        },
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Hand History", tint = PokerColors.TextPrimary)
                    }
                    if (ledger != null) {
                        IconButton(
                            onClick = {
                                val data = ledger ?: return@IconButton
                                val shareText = formatTableLedgerShareText(data)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    putExtra(Intent.EXTRA_SUBJECT, "${data.tableName} Table Ledger")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                    type = "text/plain"
                                }
                                try {
                                    context.startActivity(Intent.createChooser(intent, "Share Table Ledger"))
                                } catch (_: ActivityNotFoundException) {
                                    errorMessage = "No app available to share ledger."
                                }
                            },
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share Ledger", tint = PokerColors.Gold)
                        }
                    }
                    IconButton(onClick = { loadLedger() }, enabled = !loading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = PokerColors.Gold)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PokerHairlineDivider()
            if (statusMessage != null) {
                TopMessageBanner(
                    message = statusMessage,
                    tone = TopBannerTone.SUCCESS,
                    maxWidth = 720.dp,
                    onDismiss = { statusMessage = null },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            if (errorMessage != null && ledger != null) {
                TopMessageBanner(
                    message = errorMessage,
                    tone = TopBannerTone.ERROR,
                    maxWidth = 720.dp,
                    onDismiss = { errorMessage = null },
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
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading && ledger == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DelayedLoadingSpinner(visible = true)
                }
            } else if (errorMessage != null && ledger == null) {
                PokerSurfaceCard(
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(errorMessage.orEmpty(), color = PokerColors.SignalPoor)
                        TextButton(onClick = { loadLedger() }) {
                            Text("Retry", color = PokerColors.Gold)
                        }
                    }
                }
            } else {
                val data = ledger
                if (data != null) {
                    val statusTone = when (data.status.lowercase()) {
                        "running" -> PokerPillTone.LIVE
                        "terminating" -> PokerPillTone.GOLD
                        else -> PokerPillTone.DANGER
                    }
                    val statusLabel = when (data.status.lowercase()) {
                        "running" -> "RUNNING • LIVE"
                        "terminating" -> "CLOSING AFTER HAND"
                        else -> "TERMINATED • FINAL"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PokerStatusPill(
                                text = statusLabel,
                                tone = statusTone,
                                leadingDot = data.status.equals("running", ignoreCase = true),
                            )
                            if (data.createdAtMs > 0L) {
                                val endMs = data.terminatedAtMs ?: System.currentTimeMillis()
                                val diffSec = ((endMs - data.createdAtMs) / 1000L).coerceAtLeast(0L)
                                val hours = diffSec / 3600L
                                val mins = (diffSec % 3600L) / 60L
                                val durLabel = if (hours > 0L) "${hours}h ${mins}m" else "${mins.coerceAtLeast(1L)}m"
                                Text(
                                    text = durLabel,
                                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                    color = PokerColors.TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        val canRunItBack = data.ownerId == session.userId &&
                            !data.isTournamentMode &&
                            !data.isQuickSeat &&
                            onOpenTable != null
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (canRunItBack) {
                                Button(
                                    onClick = {
                                        if (rematchBusy) return@Button
                                        rematchBusy = true
                                        errorMessage = null
                                        statusMessage = null
                                        scope.launch {
                                            api.rematchTable(
                                                baseUrl = session.serverUrl,
                                                authJwt = session.accessToken,
                                                tableIdOrCode = data.roomCode ?: data.tableId.toString(),
                                            ).onSuccess { rematch ->
                                                val invited = rematch.invitedCount
                                                statusMessage = if (invited == 1) {
                                                    "Rematch started — invited 1 player"
                                                } else {
                                                    "Rematch started — invited $invited players"
                                                }
                                                val target = rematch.roomCode?.takeIf { it.isNotBlank() }
                                                    ?: rematch.tableId.toString()
                                                onOpenTable?.invoke(target, rematch.tableName.ifBlank { data.tableName })
                                            }.onFailure { err ->
                                                errorMessage = err.message?.takeIf { it.isNotBlank() }
                                                    ?: "Could not start rematch"
                                            }
                                            rematchBusy = false
                                        }
                                    },
                                    enabled = !rematchBusy,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PokerColors.Gold,
                                        contentColor = Color(0xFF1A1304),
                                    ),
                                    modifier = Modifier
                                        .height(30.dp)
                                        .testTag("ledger_run_it_back_btn"),
                                ) {
                                    if (rematchBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF1A1304),
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Replay,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Run It Back",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (data.clubId != null) {
                                PokerStatusPill(
                                    text = data.clubName?.takeIf { it.isNotBlank() } ?: "Club",
                                    tone = PokerPillTone.GOLD,
                                )
                            }
                        }
                    }

                    // Awards Night Recap card strip (N-1 safe: hidden when empty or unsupported)
                    val awardsData = awardsResponse
                    if (awardsData != null && awardsData.awards.isNotEmpty()) {
                        AwardsNightSection(
                            awardsResponse = awardsData,
                            sharing = sharingAwards,
                            onShareAwards = {
                                if (sharingAwards) return@AwardsNightSection
                                sharingAwards = true
                                errorMessage = null
                                scope.launch {
                                    try {
                                        val uri = renderAwardsPosterUri(context, awardsData)
                                        shareAwardsPosterIntent(context, uri, awardsData.tableName)
                                    } catch (err: Exception) {
                                        errorMessage = err.message?.takeIf { it.isNotBlank() }
                                            ?: "Could not share awards poster"
                                    } finally {
                                        sharingAwards = false
                                    }
                                }
                            },
                        )
                    }

                    // Summary KPI card
                    if (data.showSummaryTotals) {
                        PokerSurfaceCard(
                            accentBorder = true,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                LedgerStat("Players", data.rows.size.toString())
                                LedgerStat("Chips In", data.totalBuyIn.toString())
                                LedgerStat(
                                    if (data.status.equals("Terminated", ignoreCase = true)) "Chips Out" else "Total Stack",
                                    data.totalChipsOut.toString(),
                                )
                                val poolChips = data.totalClubPoolChips ?: 0L
                                if (poolChips > 0L) {
                                    LedgerStat("Club Pool", poolChips.toString())
                                }
                            }
                        }
                    }

                    if (data.rows.isEmpty()) {
                        PokerSurfaceCard(
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Text(
                                text = "No players have joined this table with Play Chips yet.",
                                color = PokerColors.TextMuted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    } else {
                        PokerSurfaceCard(
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PokerColors.SurfaceElevated)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    HeaderCell("Player", weight = 1.6f, alignEnd = false)
                                    HeaderCell("Chips In", weight = 1.0f, alignEnd = true)
                                    HeaderCell(
                                        if (data.status.equals("Terminated", ignoreCase = true)) "Chips Out" else "Stack",
                                        weight = 1.0f,
                                        alignEnd = true,
                                    )
                                    HeaderCell("Net Delta", weight = 1.05f, alignEnd = true)
                                }
                                PokerHairlineDivider()
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(data.rows, key = { it.userId }) { row ->
                                        TableLedgerRowItem(
                                            row = row,
                                            isHost = data.ownerId != null && row.userId == data.ownerId,
                                        )
                                        PokerHairlineDivider(color = PokerColors.BorderSubtle.copy(alpha = 0.55f))
                                    }
                                    item {
                                        Text(
                                            text = "Play Chips • No Cash Value",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PokerColors.TextMuted.copy(alpha = 0.72f),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
        }
    }
}

@Composable
private fun AwardsNightSection(
    awardsResponse: TableAwardsResponse,
    sharing: Boolean,
    onShareAwards: () -> Unit,
) {
    PokerSurfaceCard(
        accentBorder = true,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.testTag("ledger_awards_section"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "🏆", fontSize = 15.sp)
                    Column {
                        Text(
                            text = "Awards Night",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.GoldBright,
                        )
                        if (awardsResponse.totalHands > 0) {
                            Text(
                                text = "${awardsResponse.totalHands} hands • Play Chips",
                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                fontSize = 10.sp,
                                color = PokerColors.TextMuted,
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onShareAwards,
                    enabled = !sharing,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, PokerColors.BorderGold),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(30.dp)
                        .testTag("ledger_share_awards_btn"),
                ) {
                    if (sharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 2.dp,
                            color = PokerColors.Gold,
                        )
                    } else {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = null,
                            tint = PokerColors.Gold,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Share Awards",
                        color = PokerColors.GoldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                awardsResponse.awards.forEachIndexed { idx, award ->
                    AwardBadgeCard(award = award, index = idx)
                }
            }
        }
    }
}

@Composable
private fun AwardBadgeCard(award: TableAwardItem, index: Int) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PokerColors.SurfaceElevated)
            .border(1.dp, PokerColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = awardEmojiForKey(award.key, index), fontSize = 12.sp)
            Text(
                text = award.title.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = PokerColors.Gold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = award.winnerName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = PokerColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (award.statLabel.isNotBlank()) {
            Text(
                text = award.statLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (award.statLabel.startsWith("+")) PokerColors.SignalGood else PokerColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (award.subtitle.isNotBlank()) {
            Text(
                text = award.subtitle,
                fontSize = 10.sp,
                color = PokerColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LedgerStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = PokerColors.TextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabularNumbers(),
            fontWeight = FontWeight.Bold,
            color = PokerColors.TextPrimary,
        )
    }
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float, alignEnd: Boolean) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        style = MaterialTheme.typography.labelSmall,
        color = PokerColors.GoldBright,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
    )
}

@Composable
private fun TableLedgerRowItem(
    row: TableLedgerPlayerRow,
    isHost: Boolean = false,
) {
    val netColor = when {
        row.netDelta > 0 -> PokerColors.SignalGood
        row.netDelta < 0 -> PokerColors.SignalPoor
        else -> PokerColors.TextMuted
    }
    val netText = if (row.netDelta > 0) "+${row.netDelta}" else row.netDelta.toString()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1.6f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (row.isSeated) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(PokerColors.SignalGood),
                )
            }
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = row.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isHost) {
                        PokerStatusPill(
                            text = "HOST",
                            tone = PokerPillTone.GOLD,
                        )
                    }
                }
                if (row.handsPlayed > 0) {
                    Text(
                        text = "${row.handsPlayed} hands",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        fontSize = 10.sp,
                        color = PokerColors.TextMuted,
                    )
                }
            }
        }
        Text(
            text = row.chipsIn.toString(),
            modifier = Modifier.weight(1.0f),
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            color = PokerColors.TextMuted,
            textAlign = TextAlign.End,
        )
        Text(
            text = row.chipsOut.toString(),
            modifier = Modifier.weight(1.0f),
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            color = PokerColors.TextPrimary,
            textAlign = TextAlign.End,
        )
        Text(
            text = netText,
            modifier = Modifier.weight(1.05f),
            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
            fontWeight = FontWeight.Bold,
            color = netColor,
            textAlign = TextAlign.End,
        )
    }
}

internal fun formatTableLedgerShareText(data: TableLedgerResponse): String = buildString {
    val statusUpper = data.status.uppercase(java.util.Locale.US)
    val isLive = statusUpper == "RUNNING" || statusUpper == "ACTIVE"
    val statusLabel = when (statusUpper) {
        "RUNNING", "ACTIVE" -> "Live"
        "PAUSED" -> "Paused"
        "TERMINATED", "CLOSED", "SETTLED" -> "Final"
        else -> data.status.lowercase(java.util.Locale.US).replaceFirstChar { it.titlecase(java.util.Locale.US) }
    }
    val outLabel = if (isLive || statusUpper == "PAUSED") "Stack" else "Out"
    val fmt = { n: Long -> String.format(java.util.Locale.US, "%,d", n) }

    val sorted = data.rows.sortedWith(
        compareByDescending<TableLedgerPlayerRow> { it.netDelta }.thenBy { it.displayName.lowercase(java.util.Locale.US) }
    )
    appendLine("♠️ ${data.tableName} ($statusLabel)")
    val metaParts = buildList {
        data.clubName?.takeIf { it.isNotBlank() }?.let { add(it) }
        add("${sorted.size} player${if (sorted.size == 1) "" else "s"}")
        if (data.showSummaryTotals) {
            add("Total ${fmt(data.totalBuyIn)}")
            val poolChips = data.totalClubPoolChips ?: 0L
            if (poolChips > 0L) add("Club Pool ${fmt(poolChips)}")
        }
    }
    appendLine(metaParts.joinToString(" • "))
    appendLine()

    sorted.forEach { r ->
        val dot = when {
            r.netDelta > 0L -> "🟢"
            r.netDelta < 0L -> "🔴"
            else -> "⚪️"
        }
        val net = if (r.netDelta > 0L) "+${fmt(r.netDelta)}" else fmt(r.netDelta)
        appendLine("$dot ${r.displayName}: $net")
        val handsSuffix = if (r.handsPlayed > 0) " • ${r.handsPlayed}h" else ""
        appendLine("   In ${fmt(r.chipsIn)} → $outLabel ${fmt(r.chipsOut)}$handsSuffix")
    }

    if (data.showSummaryTotals && data.netCheck != 0L) {
        val diff = if (data.netCheck > 0L) "+${fmt(data.netCheck)}" else fmt(data.netCheck)
        appendLine()
        appendLine("⚠️ Unbalanced: $diff")
    }
    appendLine()
    append("Shared from Ace Kicker")
}
