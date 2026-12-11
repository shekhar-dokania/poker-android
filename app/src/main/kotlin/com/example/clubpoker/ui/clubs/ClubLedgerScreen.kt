package com.example.clubpoker.ui.clubs

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
    var ledgerBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var ledgerPngBytes by remember { mutableStateOf<ByteArray?>(null) }

    fun resolvePlayerName(userId: Long): String =
        memberNames[userId]?.takeIf { it.isNotBlank() } ?: "Member #$userId"

    fun loadLedger(targetMode: LedgerViewMode = mode, targetPeriodId: Long? = selectedPeriodId) {
        scope.launch {
            loading = true
            errorMessage = null

            // Resolve member display names / nicknames so we never show raw #IDs
            api.listClubMembers(session.serverUrl, session.accessToken, clubId)
                .onSuccess { resp ->
                    memberNames = (resp.members + resp.pendingRequests).associate { m ->
                        val label = m.nickname.takeIf { it.isNotBlank() } ?: "Member #${m.userId}"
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

            when (targetMode) {
                LedgerViewMode.SUMMARY -> {
                    api.getClubLedgerCsv(session.serverUrl, session.accessToken, clubId, targetPeriodId)
                        .onSuccess { rawCsv ->
                            ledgerData = parseClubLedgerCsv(rawCsv)
                        }
                        .onFailure { err ->
                            errorMessage = err.message ?: "Failed to load club ledger"
                        }
                }
                LedgerViewMode.CARD -> {
                    api.getClubLedgerPng(session.serverUrl, session.accessToken, clubId, targetPeriodId)
                        .onSuccess { bytes ->
                            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (decoded == null) {
                                ledgerBitmap = null
                                ledgerPngBytes = null
                                errorMessage = "Unable to decode summary card image"
                            } else {
                                ledgerPngBytes = bytes
                                ledgerBitmap = decoded
                            }
                        }
                        .onFailure { err ->
                            ledgerBitmap = null
                            ledgerPngBytes = null
                            errorMessage = err.message ?: "Failed to load summary card"
                        }
                }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                                        loadLedger(item)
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

                if (loading && ledgerData == null && ledgerBitmap == null) {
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
                            val bmp = ledgerBitmap
                            val pngBytes = ledgerPngBytes
                            if (bmp != null && pngBytes != null) {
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
                                                            errorMessage = err.message ?: "Unable to share scorecard"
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
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Club ledger summary card",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp)),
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
                                        text = "No summary card image available yet.",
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
                                    statusNotice = "Cycle #${res.archivedPeriodId} archived. Fresh Cycle #${res.newPeriodId} started!"
                                    loadLedger(mode, null)
                                }
                                .onFailure { err ->
                                    closingCycle = false
                                    showEndCycleDialog = false
                                    errorMessage = err.message ?: "Failed to close settlement cycle"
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
            "Cycle #${cycle.periodId} ($opened – $closed)"
        } else {
            "Cycle #${cycle.periodId} (Archived)"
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

private fun formatClubLedgerShareText(
    clubName: String,
    data: ClubLedgerData,
    nameFor: (Long) -> String,
): String = buildString {
    appendLine("$clubName — Club Settlement Ledger")
    val sorted = data.rows.sortedByDescending { it.netDelta }
    appendLine("Players: ${sorted.size} | Total Buy-In: ${sorted.sumOf { it.chipsIn }} | Total Cash-Out: ${sorted.sumOf { it.chipsOut }}")
    appendLine()
    appendLine("Player | Buy-In | Cash-Out | Net")
    sorted.forEach { r ->
        val net = if (r.netDelta > 0L) "+${r.netDelta}" else r.netDelta.toString()
        appendLine("${nameFor(r.userId)} | ${r.chipsIn} | ${r.chipsOut} | $net")
    }
}
