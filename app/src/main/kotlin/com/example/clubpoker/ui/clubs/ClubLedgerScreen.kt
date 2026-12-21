package com.example.clubpoker.ui.clubs

import com.example.clubpoker.data.userFriendlyMessage
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.clubpoker.data.ClubCycleTableItem
import com.example.clubpoker.data.ClubLedgerCycleItem
import com.example.clubpoker.data.ClubLedgerData
import com.example.clubpoker.data.ClubLedgerRow
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.parseClubLedgerCsv
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LedgerViewMode(val label: String) {
    SUMMARY("Summary"),
    CARD("Share Card"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubLedgerScreen(
    api: PokerApiClient,
    session: UserSession,
    clubId: Long,
    clubName: String,
    onOpenTableLedger: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onOpenHandHistory: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(LedgerViewMode.SUMMARY) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var ledgerData by remember { mutableStateOf<ClubLedgerData?>(null) }
    var memberNames by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var cycles by remember { mutableStateOf<List<ClubLedgerCycleItem>>(emptyList()) }
    var cycleTables by remember { mutableStateOf<List<ClubCycleTableItem>>(emptyList()) }
    var selectedPeriodId by remember { mutableStateOf<Long?>(null) }
    var canCloseCycle by remember { mutableStateOf(false) }
    var runningClubTables by remember { mutableStateOf(0) }
    var showEndCycleDialog by remember { mutableStateOf(false) }
    var closingCycle by remember { mutableStateOf(false) }

    fun resolvePlayerName(userId: Long): String =
        memberNames[userId]?.takeIf { it.isNotBlank() } ?: "Club Member"

    fun loadLedger(targetMode: LedgerViewMode = mode, targetPeriodId: Long? = selectedPeriodId) {
        scope.launch {
            loading = true
            errorMessage = null

            // Resolve member display names / nicknames so we never show raw #IDs
            api.listClubMembers(session.serverUrl, session.accessToken, clubId)
                .onSuccess { resp ->
                    memberNames = (resp.members + resp.pendingRequests).associate { m ->
                        val label = m.nickname.takeIf { it.isNotBlank() } ?: "Club Member"
                        m.userId to label
                    }
                }

            api.listClubLedgerCycles(session.serverUrl, session.accessToken, clubId)
                .onSuccess { cResp ->
                    cycles = cResp.cycles
                    canCloseCycle = cResp.canCloseCycle
                    runningClubTables = cResp.runningClubTables
                }

            api.listClubCycleTables(session.serverUrl, session.accessToken, clubId, targetPeriodId)
                .onSuccess { cycleTables = it }

            api.getClubLedgerCsv(session.serverUrl, session.accessToken, clubId, targetPeriodId)
                .onSuccess { rawCsv ->
                    ledgerData = parseClubLedgerCsv(rawCsv)
                }
                .onFailure { err ->
                    errorMessage = err.userFriendlyMessage("Failed to load club ledger")
                }
            loading = false
        }
    }

    LaunchedEffect(clubId, session.accessToken, session.serverUrl) {
        loadLedger(mode)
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
                            text = "$clubName Ledger",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "All tables • Current settlement cycle",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.Gold,
                        )
                    }
                },
                actions = {
                    if (mode == LedgerViewMode.SUMMARY && ledgerData != null) {
                        IconButton(
                            onClick = {
                                val data = ledgerData ?: return@IconButton
                                val shareText = formatClubLedgerShareText(clubName, data, ::resolvePlayerName)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "$clubName Club Ledger")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                try {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Club Ledger"))
                                } catch (_: ActivityNotFoundException) {
                                    errorMessage = "No app available to share ledger"
                                }
                            },
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share Ledger", tint = PokerColors.Gold)
                        }
                    }
                    IconButton(onClick = { loadLedger(mode) }, enabled = !loading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = PokerColors.Gold)
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = loading,
            onRefresh = { loadLedger(mode) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Clean 2-tab toggle: Summary vs Share Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PokerColors.SurfaceDark)
                        .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LedgerViewMode.entries.forEach { item ->
                        val selected = mode == item
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) PokerColors.Gold else Color.Transparent)
                                .clickable {
                                    if (mode != item) {
                                        mode = item
                                        if (ledgerData == null) {
                                            loadLedger(item)
                                        }
                                    }
                                }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color(0xFF1A1304) else PokerColors.TextMuted,
                            )
                        }
                    }
                }

                // Human-readable Settlement Cycle Selector (Current + Past Archived Cycles)
                if (cycles.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        cycles.forEach { cycle ->
                            val isSelected = if (selectedPeriodId == null) {
                                cycle.isActive
                            } else {
                                selectedPeriodId == cycle.periodId
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val nextPid = if (cycle.isActive) null else cycle.periodId
                                    selectedPeriodId = nextPid
                                    loadLedger(mode, nextPid)
                                },
                                label = {
                                    Text(
                                        text = formatCycleChipLabel(cycle),
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }

                if (statusNotice != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0x2E1D8A5E)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = statusNotice.orEmpty(),
                                color = PokerColors.SignalGood,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { statusNotice = null }) {
                                Text("OK", color = PokerColors.Gold)
                            }
                        }
                    }
                }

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
                            TextButton(onClick = { loadLedger(mode) }) {
                                Text("Retry", color = PokerColors.Gold)
                            }
                        }
                    }
                }

                if (loading && ledgerData == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = PokerColors.Gold)
                    }
                } else {
                    when (mode) {
                        LedgerViewMode.SUMMARY -> {
                            val data = ledgerData
                            if (data != null) {
                                val sortedRows = remember(data.rows) {
                                    data.rows.sortedByDescending { it.netDelta }
                                }
                                val totalIn = sortedRows.sumOf { it.chipsIn }
                                val totalOut = sortedRows.sumOf { it.chipsOut }

                                val viewingActive = selectedPeriodId == null ||
                                    cycles.firstOrNull { it.periodId == selectedPeriodId }?.isActive == true

                                // Status badge + Owner "End Cycle" action
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (viewingActive) PokerColors.SignalGood.copy(alpha = 0.16f)
                                                else PokerColors.SurfaceElevated,
                                            )
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = if (viewingActive) "ACTIVE SETTLEMENT CYCLE" else "ARCHIVED CYCLE",
                                            color = if (viewingActive) PokerColors.SignalGood else PokerColors.TextMuted,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (canCloseCycle && viewingActive) {
                                        OutlinedButton(
                                            onClick = { showEndCycleDialog = true },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.7f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = "End Cycle & Reset",
                                                color = PokerColors.Gold,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Spans all club tables",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PokerColors.TextMuted,
                                        )
                                    }
                                }

                                // KPI Summary Card
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        ClubLedgerStat("Players", sortedRows.size.toString())
                                        ClubLedgerStat("Total Buy-In", totalIn.toString())
                                        ClubLedgerStat("Total Cash-Out", totalOut.toString())
                                    }
                                }

                                if (sortedRows.isEmpty()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "No Completed Sessions Yet",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PokerColors.TextPrimary,
                                            )
                                            Text(
                                                text = "Player totals across all club tables will appear here once players stand up or a table is terminated.",
                                                color = PokerColors.TextMuted,
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                } else {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(PokerColors.SurfaceElevated)
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                            ) {
                                                ClubHeaderCell("Player", weight = 1.6f, alignEnd = false)
                                                ClubHeaderCell("Buy-In", weight = 1.0f, alignEnd = true)
                                                ClubHeaderCell("Out", weight = 1.0f, alignEnd = true)
                                                ClubHeaderCell("Net", weight = 1.05f, alignEnd = true)
                                            }
                                            HorizontalDivider(color = Color(0x22FFFFFF))
                                            sortedRows.forEachIndexed { idx, row ->
                                                ClubLedgerRowItem(
                                                    playerName = resolvePlayerName(row.userId),
                                                    row = row,
                                                )
                                                if (idx < sortedRows.lastIndex) {
                                                    HorizontalDivider(color = Color(0x14FFFFFF))
                                                }
                                            }
                                        }
                                    }
                                }

                                // Tables Included in This Cycle (drill-down for reconciliation)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tables Included in Cycle (${cycleTables.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.TextPrimary,
                                )
                                if (cycleTables.isEmpty()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "No settled table sessions recorded in this cycle yet.",
                                            color = PokerColors.TextMuted,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(14.dp),
                                        )
                                    }
                                } else {
                                    cycleTables.forEach { tbl ->
                                        val isLive = tbl.status.equals("Active", ignoreCase = true)
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onOpenTableLedger(tbl.tableId.toString(), tbl.tableName)
                                                },
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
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
                                                            text = tbl.tableName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = PokerColors.TextPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(
                                                                    if (isLive) Color(0x2E1D8A5E)
                                                                    else PokerColors.SurfaceElevated,
                                                                )
                                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                                        ) {
                                                            Text(
                                                                text = if (isLive) "Running" else "Terminated",
                                                                color = if (isLive) PokerColors.SignalGood else PokerColors.TextMuted,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = "${tbl.playerCount} players • In ${tbl.totalBuyIn} • Out ${tbl.totalCashOut}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = PokerColors.TextMuted,
                                                    )
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    OutlinedButton(
                                                        onClick = { onOpenHandHistory(tbl.tableId.toString(), tbl.tableName) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, Color(0x44FFFFFF)),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                                                    ) {
                                                        Icon(Icons.Default.History, contentDescription = null, tint = PokerColors.TextPrimary, modifier = Modifier.size(13.dp))
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text("Hands", color = PokerColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                    OutlinedButton(
                                                        onClick = { onOpenTableLedger(tbl.tableId.toString(), tbl.tableName) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.65f)),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                                                    ) {
                                                        Text("Ledger", color = PokerColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        LedgerViewMode.CARD -> {
                            val data = ledgerData
                            if (data != null && data.rows.isNotEmpty()) {
                                val selectedCycle = cycles.firstOrNull {
                                    if (selectedPeriodId == null) it.isActive else it.periodId == selectedPeriodId
                                }
                                val cycleLabel = selectedCycle?.let { formatCycleChipLabel(it) } ?: "Settlement Cycle"
                                val sortedRows = remember(data.rows, memberNames) {
                                    data.rows
                                        .sortedByDescending { it.netDelta }
                                        .map { r ->
                                            ScorecardRowItem(
                                                name = resolvePlayerName(r.userId),
                                                chipsIn = r.chipsIn,
                                                chipsOut = r.chipsOut,
                                                netDelta = r.netDelta,
                                                handsPlayed = r.handsPlayed,
                                            )
                                        }
                                }
                                val totalIn = sortedRows.sumOf { it.chipsIn }
                                val totalOut = sortedRows.sumOf { it.chipsOut }

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Shareable Club Scorecard",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        runCatching {
                                                            val file = withContext(Dispatchers.IO) {
                                                                val pngBytes = renderClubScorecardPng(
                                                                    clubName = clubName,
                                                                    cycleLabel = cycleLabel,
                                                                    totalIn = totalIn,
                                                                    totalOut = totalOut,
                                                                    rows = sortedRows,
                                                                )
                                                                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                                                File(exportDir, "club_${clubId}_ledger.png").apply {
                                                                    writeBytes(pngBytes)
                                                                }
                                                            }
                                                            val uri = FileProvider.getUriForFile(
                                                                context,
                                                                "${context.packageName}.fileprovider",
                                                                file,
                                                            )
                                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                type = "image/png"
                                                                putExtra(Intent.EXTRA_SUBJECT, "$clubName Club Ledger")
                                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                                clipData = ClipData.newUri(context.contentResolver, "Club Ledger", uri)
                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            }
                                                            context.startActivity(Intent.createChooser(shareIntent, "Share Scorecard"))
                                                        }.onFailure { err ->
                                                            errorMessage = err.userFriendlyMessage("Unable to share scorecard")
                                                        }
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = PokerColors.Gold,
                                                    contentColor = Color(0xFF1A1304),
                                                ),
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Share Image", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        ClubScorecardCard(
                                            clubName = clubName,
                                            cycleLabel = cycleLabel,
                                            totalIn = totalIn,
                                            totalOut = totalOut,
                                            rows = sortedRows,
                                        )
                                    }
                                }
                            } else if (errorMessage == null) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "No settled sessions yet in this cycle.",
                                        color = PokerColors.TextMuted,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
            }
        }
    }

    if (showEndCycleDialog) {
        AlertDialog(
            onDismissRequest = { if (!closingCycle) showEndCycleDialog = false },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("End Current Settlement Cycle?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This will archive the current cycle's totals (so you can still review or share them anytime) and open a fresh settlement cycle starting at 0.",
                        color = PokerColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (runningClubTables > 0) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0x33FBBF24)),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "Heads-up: $runningClubTables club table(s) are currently running. Players still seated will settle into the new cycle unless those tables are terminated first.",
                                color = PokerColors.SignalFair,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !closingCycle,
                    onClick = {
                        closingCycle = true
                        scope.launch {
                            api.closeClubLedgerCycle(session.serverUrl, session.accessToken, clubId)
                                .onSuccess { res ->
                                    closingCycle = false
                                    showEndCycleDialog = false
                                    selectedPeriodId = null
                                    statusNotice = "Previous cycle archived. Fresh cycle started!"
                                    loadLedger(mode, null)
                                }
                                .onFailure { err ->
                                    closingCycle = false
                                    showEndCycleDialog = false
                                    errorMessage = err.userFriendlyMessage("Failed to close settlement cycle")
                                }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1304),
                    ),
                ) {
                    Text(if (closingCycle) "Archiving…" else "End & Start New", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !closingCycle, onClick = { showEndCycleDialog = false }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }
}

private fun formatCycleChipLabel(cycle: ClubLedgerCycleItem): String {
    val fmt = SimpleDateFormat("MMM d", Locale.US)
    val opened = if (cycle.openedAtMs > 0L) fmt.format(Date(cycle.openedAtMs)) else ""
    return if (cycle.isActive) {
        if (opened.isNotEmpty()) "Current (Since $opened)" else "Current Cycle"
    } else {
        val closed = cycle.closedAtMs?.let { fmt.format(Date(it)) }.orEmpty()
        if (opened.isNotEmpty() && closed.isNotEmpty()) {
            "$opened – $closed"
        } else {
            "Archived Cycle"
        }
    }
}

@Composable
private fun ClubLedgerStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = PokerColors.TextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = PokerColors.TextPrimary,
        )
    }
}

@Composable
private fun RowScope.ClubHeaderCell(text: String, weight: Float, alignEnd: Boolean) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        style = MaterialTheme.typography.labelSmall,
        color = PokerColors.Gold,
        fontWeight = FontWeight.Bold,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
    )
}

@Composable
private fun ClubLedgerRowItem(
    playerName: String,
    row: ClubLedgerRow,
) {
    val netColor = when {
        row.netDelta > 0L -> PokerColors.SignalGood
        row.netDelta < 0L -> PokerColors.SignalPoor
        else -> PokerColors.TextMuted
    }
    val netText = if (row.netDelta > 0L) "+${row.netDelta}" else row.netDelta.toString()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1.6f)) {
            Text(
                text = playerName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = PokerColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = buildString {
                if (row.handsPlayed > 0L) append("${row.handsPlayed} hands")
                if (row.manualAdjustments != 0L) {
                    if (isNotEmpty()) append(" • ")
                    val adj = if (row.manualAdjustments > 0L) "+${row.manualAdjustments}" else row.manualAdjustments.toString()
                    append("Adj $adj")
                }
            }
            if (sub.isNotEmpty()) {
                Text(text = sub, fontSize = 10.sp, color = PokerColors.TextMuted)
            }
        }
        Text(
            text = row.chipsIn.toString(),
            modifier = Modifier.weight(1.0f),
            style = MaterialTheme.typography.bodySmall,
            color = PokerColors.TextMuted,
            textAlign = TextAlign.End,
        )
        Text(
            text = row.chipsOut.toString(),
            modifier = Modifier.weight(1.0f),
            style = MaterialTheme.typography.bodySmall,
            color = PokerColors.TextPrimary,
            textAlign = TextAlign.End,
        )
        Text(
            text = netText,
            modifier = Modifier.weight(1.05f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = netColor,
            textAlign = TextAlign.End,
        )
    }
}

internal fun formatClubLedgerShareText(
    clubName: String,
    data: ClubLedgerData,
    nameFor: (Long) -> String,
): String = buildString {
    val fmt = { n: Long -> String.format(java.util.Locale.US, "%,d", n) }
    val sorted = data.rows.sortedWith(
        compareByDescending<ClubLedgerRow> { it.netDelta }.thenBy { nameFor(it.userId).lowercase(java.util.Locale.US) }
    )
    val totalIn = sorted.sumOf { it.chipsIn }
    val totalOut = sorted.sumOf { it.chipsOut }
    appendLine("♠️ $clubName — Club Settlement Ledger")
    appendLine("${sorted.size} player${if (sorted.size == 1) "" else "s"} • Total ${fmt(totalIn)}")
    appendLine()
    sorted.forEach { r ->
        val dot = when {
            r.netDelta > 0L -> "🟢"
            r.netDelta < 0L -> "🔴"
            else -> "⚪️"
        }
        val net = if (r.netDelta > 0L) "+${fmt(r.netDelta)}" else fmt(r.netDelta)
        appendLine("$dot ${nameFor(r.userId)}: $net")
        appendLine("   In ${fmt(r.chipsIn)} → Out ${fmt(r.chipsOut)}")
    }
    val diff = totalOut - totalIn
    if (diff != 0L) {
        val diffText = if (diff > 0L) "+${fmt(diff)}" else fmt(diff)
        appendLine()
        appendLine("⚠️ Unbalanced: $diffText")
    }
    appendLine()
    append("Shared from Ace Kicker")
}

private data class ScorecardRowItem(
    val name: String,
    val chipsIn: Long,
    val chipsOut: Long,
    val netDelta: Long,
    val handsPlayed: Long,
)

@Composable
private fun ClubScorecardCard(
    clubName: String,
    cycleLabel: String,
    totalIn: Long,
    totalOut: Long,
    rows: List<ScorecardRowItem>,
) {
    val initial = clubName.trim().firstOrNull()?.uppercase() ?: "C"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0A1F17))
            .border(1.dp, PokerColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(PokerColors.FeltCenter)
                    .border(1.dp, PokerColors.Gold.copy(alpha = 0.6f), androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(initial, color = PokerColors.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = clubName,
                    color = PokerColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Settlement Scorecard • $cycleLabel",
                    color = PokerColors.Gold,
                    fontSize = 11.sp,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(PokerColors.SurfaceElevated.copy(alpha = 0.6f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ScorecardKpi("Players", rows.size.toString(), PokerColors.TextPrimary)
            ScorecardKpi("Total Buy-In", totalIn.toString(), PokerColors.TextPrimary)
            ScorecardKpi("Total Out", totalOut.toString(), PokerColors.TextPrimary)
        }

        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Player", color = PokerColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.9f))
                Text("In", color = PokerColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.95f))
                Text("Out", color = PokerColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.95f))
                Text("Net", color = PokerColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1.0f))
            }
            HorizontalDivider(color = PokerColors.SurfaceElevated)
            rows.forEachIndexed { idx, row ->
                val netText = if (row.netDelta > 0L) "+${row.netDelta}" else row.netDelta.toString()
                val netColor = when {
                    row.netDelta > 0L -> PokerColors.SignalGood
                    row.netDelta < 0L -> PokerColors.CrimsonFold
                    else -> PokerColors.TextPrimary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1.9f)) {
                        Text(
                            text = row.name,
                            color = PokerColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (row.handsPlayed > 0L) {
                            Text("${row.handsPlayed} hands", color = PokerColors.TextMuted, fontSize = 10.sp)
                        }
                    }
                    Text(row.chipsIn.toString(), color = PokerColors.TextMuted, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.95f))
                    Text(row.chipsOut.toString(), color = PokerColors.TextPrimary, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.95f))
                    Text(netText, color = netColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1.0f))
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = PokerColors.SurfaceElevated.copy(alpha = 0.5f))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Ace Kicker", color = PokerColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Text("Virtual Chips • No Cash Value", color = PokerColors.TextMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ScorecardKpi(label: String, value: String, valueColor: Color) {
    Column {
        Text(label, color = PokerColors.TextMuted, fontSize = 10.sp)
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

private fun renderClubScorecardPng(
    clubName: String,
    cycleLabel: String,
    totalIn: Long,
    totalOut: Long,
    rows: List<ScorecardRowItem>,
): ByteArray {
    val width = 1080
    val pad = 54f
    val rowHeight = 86f
    val headerHeight = 290f
    val tableHeaderHeight = 64f
    val footerHeight = 76f
    val totalHeight = (headerHeight + tableHeaderHeight + rows.size * rowHeight + footerHeight + pad).toInt().coerceAtLeast(460)

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0A1F17.toInt() }
    canvas.drawRect(0f, 0f, width.toFloat(), totalHeight.toFloat(), bgPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x66D4AF37
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    canvas.drawRoundRect(RectF(18f, 18f, width - 18f, totalHeight - 18f), 32f, 32f, borderPaint)

    // Monogram circle
    val circleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF143C2E.toInt() }
    val circleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99D4AF37.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    canvas.drawCircle(pad + 40f, pad + 42f, 40f, circleFill)
    canvas.drawCircle(pad + 40f, pad + 42f, 40f, circleStroke)

    val goldBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD4AF37.toInt()
        textSize = 36f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val initial = clubName.trim().firstOrNull()?.uppercase() ?: "C"
    val initWidth = goldBold.measureText(initial)
    canvas.drawText(initial, pad + 40f - initWidth / 2f, pad + 54f, goldBold)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF3F6F4.toInt()
        textSize = 42f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(clubName.take(28), pad + 104f, pad + 42f, titlePaint)

    val subGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD4AF37.toInt()
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText("Settlement Scorecard • $cycleLabel", pad + 104f, pad + 78f, subGoldPaint)

    // KPI box
    val kpiRect = RectF(pad, 152f, width - pad, 260f)
    val kpiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x9917372B.toInt() }
    canvas.drawRoundRect(kpiRect, 20f, 20f, kpiPaint)

    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9EB3A9.toInt()
        textSize = 24f
    }
    val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF3F6F4.toInt()
        textSize = 34f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("Players", pad + 28f, 194f, mutedPaint)
    canvas.drawText(rows.size.toString(), pad + 28f, 236f, kpiValPaint)

    canvas.drawText("Total Buy-In", pad + 340f, 194f, mutedPaint)
    canvas.drawText(totalIn.toString(), pad + 340f, 236f, kpiValPaint)

    canvas.drawText("Total Out", pad + 700f, 194f, mutedPaint)
    canvas.drawText(totalOut.toString(), pad + 700f, 236f, kpiValPaint)

    // Table headers
    val headerY = 324f
    val colHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD4AF37.toInt()
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val colHdrRight = Paint(colHdrPaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText("Player", pad, headerY, colHdrPaint)
    canvas.drawText("In", width - pad - 340f, headerY, colHdrRight)
    canvas.drawText("Out", width - pad - 170f, headerY, colHdrRight)
    canvas.drawText("Net", width - pad, headerY, colHdrRight)

    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF214A3B.toInt()
        strokeWidth = 2f
    }
    canvas.drawLine(pad, headerY + 18f, width - pad, headerY + 18f, dividerPaint)

    val rowNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF3F6F4.toInt()
        textSize = 30f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val rowSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9EB3A9.toInt()
        textSize = 22f
    }
    val rowNumMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9EB3A9.toInt()
        textSize = 28f
        textAlign = Paint.Align.RIGHT
    }
    val rowNumPrimary = Paint(rowNumMuted).apply { color = 0xFFF3F6F4.toInt() }

    var y = headerY + 68f
    rows.forEachIndexed { idx, row ->
        canvas.drawText(row.name.take(24), pad, y, rowNamePaint)
        if (row.handsPlayed > 0L) {
            canvas.drawText("${row.handsPlayed} hands", pad, y + 28f, rowSubPaint)
        }
        canvas.drawText(row.chipsIn.toString(), width - pad - 340f, y + 6f, rowNumMuted)
        canvas.drawText(row.chipsOut.toString(), width - pad - 170f, y + 6f, rowNumPrimary)
        val netText = if (row.netDelta > 0L) "+${row.netDelta}" else row.netDelta.toString()
        val netPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            color = when {
                row.netDelta > 0L -> 0xFF39D98A.toInt()
                row.netDelta < 0L -> 0xFFFF5C5C.toInt()
                else -> 0xFFF3F6F4.toInt()
            }
        }
        canvas.drawText(netText, width - pad, y + 6f, netPaint)
        if (idx < rows.lastIndex) {
            canvas.drawLine(pad, y + 44f, width - pad, y + 44f, dividerPaint)
        }
        y += rowHeight
    }

    val footerY = totalHeight - 38f
    canvas.drawText("Ace Kicker", pad, footerY, rowSubPaint)
    val footerRight = Paint(rowSubPaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText("Virtual Chips • No Cash Value", width - pad, footerY, footerRight)

    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    bitmap.recycle()
    return out.toByteArray()
}
