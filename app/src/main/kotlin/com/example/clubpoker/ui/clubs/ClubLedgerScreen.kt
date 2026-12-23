package com.example.clubpoker.ui.clubs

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.clubpoker.data.CombinedLedgerPlayerRow
import com.example.clubpoker.data.CombinedLedgerResponse
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.formatCombinedLedgerCsv
import com.example.clubpoker.data.formatCombinedLedgerShareText
import com.example.clubpoker.data.formatReadableVariantName
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.NumberFormat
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
    tableIds: List<Long>,
    onOpenTableLedger: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onOpenHandHistory: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(LedgerViewMode.SUMMARY) }
    val cachedLedger = remember(session.userId, session.serverUrl, clubId, tableIds) {
        if (tableIds.isEmpty()) null
        else ScreenDataCache.getClubLedger(session.serverUrl, session.userId, clubId, tableIds)
    }
    var loading by remember(session.userId, session.serverUrl, clubId, tableIds) {
        mutableStateOf(cachedLedger == null && tableIds.isNotEmpty())
    }
    var pullRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var ledgerData by remember(session.userId, session.serverUrl, clubId, tableIds) {
        mutableStateOf(cachedLedger)
    }

    fun loadLedger(userPull: Boolean = false) {
        if (tableIds.isEmpty()) {
            errorMessage = "No tables selected."
            loading = false
            pullRefreshing = false
            return
        }
        scope.launch {
            loading = true
            if (userPull) pullRefreshing = true
            errorMessage = null
            api.getCombinedClubLedger(session.serverUrl, session.accessToken, clubId, tableIds)
                .onSuccess {
                    ledgerData = it
                    ScreenDataCache.putClubLedger(session.serverUrl, session.userId, clubId, tableIds, it)
                }
                .onFailure { err ->
                    errorMessage = err.userFriendlyMessage("Failed to load combined ledger")
                }
            loading = false
            pullRefreshing = false
        }
    }

    LaunchedEffect(clubId, tableIds, session.accessToken, session.serverUrl) {
        loadLedger()
    }

    val subtitleLabel = remember(ledgerData, tableIds) {
        val count = ledgerData?.tableCount ?: tableIds.size
        when {
            count == 1 && ledgerData?.tables?.firstOrNull() != null -> ledgerData!!.tables.first().tableName
            else -> "$count table${if (count == 1) "" else "s"} combined"
        }
    }

    val dateSpanLabel = remember(ledgerData) {
        val tables = ledgerData?.tables.orEmpty()
        if (tables.isEmpty()) return@remember "Combined"
        val timestamps = tables.mapNotNull { it.createdAtMs.takeIf { ts -> ts > 0L } }.sorted()
        if (timestamps.isEmpty()) return@remember "${tables.size} Tables"
        val fmt = SimpleDateFormat("MMM d", Locale.US)
        val first = fmt.format(Date(timestamps.first()))
        val last = fmt.format(Date(timestamps.last()))
        if (first == last) first else "$first–$last"
    }

    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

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
                            text = subtitleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.Gold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    if (mode == LedgerViewMode.SUMMARY && ledgerData != null) {
                        IconButton(
                            onClick = {
                                val data = ledgerData ?: return@IconButton
                                val shareText = formatCombinedLedgerShareText(data)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "$clubName Combined Ledger")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                try {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Combined Ledger"))
                                } catch (_: ActivityNotFoundException) {
                                    errorMessage = "No app available to share ledger"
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
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            com.example.clubpoker.ui.common.TopMessageBanner(
                message = errorMessage,
                tone = com.example.clubpoker.ui.common.TopBannerTone.ERROR,
                maxWidth = 720.dp,
                actionLabel = "Retry",
                onAction = { loadLedger() },
                onDismiss = { errorMessage = null },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            PullToRefreshBox(
                isRefreshing = pullRefreshing,
                onRefresh = { loadLedger(userPull = true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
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
                    // 2-tab toggle: Summary vs Share Card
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
                                    .clickable { mode = item }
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

                    if (loading && ledgerData == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            DelayedLoadingSpinner(visible = true)
                        }
                    } else {
                        val data = ledgerData
                        if (data != null) {
                            when (mode) {
                                LedgerViewMode.SUMMARY -> {
                                    // Status row + Export CSV button
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    if (data.hasLiveTables) PokerColors.SignalGood.copy(alpha = 0.16f)
                                                    else PokerColors.SurfaceElevated,
                                                )
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = if (data.hasLiveTables) "INCLUDES LIVE STACKS" else "FINAL • COMBINED",
                                                color = if (data.hasLiveTables) PokerColors.SignalGood else PokerColors.TextMuted,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    runCatching {
                                                        val csvFile = withContext(Dispatchers.IO) {
                                                            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                                            File(exportDir, "club_${clubId}_combined_ledger.csv").apply {
                                                                writeText(formatCombinedLedgerCsv(data))
                                                            }
                                                        }
                                                        val uri = FileProvider.getUriForFile(
                                                            context,
                                                            "${context.packageName}.fileprovider",
                                                            csvFile,
                                                        )
                                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/csv"
                                                            putExtra(Intent.EXTRA_SUBJECT, "$clubName Combined Ledger")
                                                            putExtra(Intent.EXTRA_STREAM, uri)
                                                            clipData = ClipData.newUri(context.contentResolver, "Combined Ledger CSV", uri)
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(Intent.createChooser(intent, "Export CSV"))
                                                    }.onFailure { err ->
                                                        errorMessage = err.userFriendlyMessage("Unable to export CSV")
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.65f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text("Export CSV", color = PokerColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    // KPI Summary Card
                                    if (data.showSummaryTotals) {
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
                                                ClubLedgerStat("Players", data.rows.size.toString())
                                                ClubLedgerStat("Tables", data.tableCount.toString())
                                                ClubLedgerStat("Buy-In", nf.format(data.totalBuyIn))
                                                ClubLedgerStat(
                                                    if (data.hasLiveTables) "Out / Stack" else "Out",
                                                    nf.format(data.totalChipsOut),
                                                )
                                                val poolChips = data.totalClubPoolChips ?: 0L
                                                if (poolChips > 0L) {
                                                    ClubLedgerStat("Club Pool", nf.format(poolChips))
                                                }
                                            }
                                        }
                                    }

                                    if (data.showSummaryTotals && data.netCheck != 0L) {
                                        val diff = if (data.netCheck > 0L) "+${nf.format(data.netCheck)}" else nf.format(data.netCheck)
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = Color(0x33FBBF24)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Unbalanced total: $diff (some chips may be in an active hand).",
                                                color = PokerColors.SignalFair,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(10.dp),
                                            )
                                        }
                                    }

                                    if (data.rows.isEmpty()) {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "No player buy-ins recorded across the selected tables yet.",
                                                color = PokerColors.TextMuted,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(16.dp),
                                            )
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
                                                    ClubHeaderCell(if (data.hasLiveTables) "Out/Stack" else "Out", weight = 1.0f, alignEnd = true)
                                                    ClubHeaderCell("Net", weight = 1.05f, alignEnd = true)
                                                }
                                                HorizontalDivider(color = Color(0x22FFFFFF))
                                                data.rows.forEachIndexed { idx, row ->
                                                    CombinedLedgerRowItem(row = row)
                                                    if (idx < data.rows.lastIndex) {
                                                        HorizontalDivider(color = Color(0x14FFFFFF))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Tables Included list
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Tables Included (${data.tables.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PokerColors.TextPrimary,
                                    )
                                    data.tables.forEach { tbl ->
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
                                                                    if (tbl.isLive) Color(0x2E1D8A5E)
                                                                    else PokerColors.SurfaceElevated,
                                                                )
                                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                                        ) {
                                                            Text(
                                                                text = if (tbl.isLive) "Live" else "Ended",
                                                                color = if (tbl.isLive) PokerColors.SignalGood else PokerColors.TextMuted,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = buildString {
                                                            append("${formatReadableVariantName(tbl.variant)} • ${tbl.smallBlind}/${tbl.bigBlind}")
                                                            if (tbl.playerCount > 0) {
                                                                append(" • ${tbl.playerCount} ${if (tbl.playerCount == 1) "player" else "players"}")
                                                            }
                                                            if (tbl.handsPlayed > 0L) {
                                                                append(" • ${tbl.handsPlayed} ${if (tbl.handsPlayed == 1L) "hand" else "hands"}")
                                                            }
                                                        },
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

                                LedgerViewMode.CARD -> {
                                    if (data.rows.isNotEmpty()) {
                                        val cardSubtitle = "${data.tableCount} Table${if (data.tableCount == 1) "" else "s"} Combined • $dateSpanLabel"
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
                                                        text = "Shareable Scorecard",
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
                                                                            subtitle = cardSubtitle,
                                                                            totalIn = data.totalBuyIn,
                                                                            totalOut = data.totalChipsOut,
                                                                            clubPoolChips = data.totalClubPoolChips ?: 0L,
                                                                            showSummaryTotals = data.showSummaryTotals,
                                                                            rows = data.rows,
                                                                        )
                                                                        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                                                        File(exportDir, "club_${clubId}_combined_ledger.png").apply {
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
                                                                        putExtra(Intent.EXTRA_SUBJECT, "$clubName Combined Ledger")
                                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                                        clipData = ClipData.newUri(context.contentResolver, "Combined Ledger", uri)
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
                                                    subtitle = cardSubtitle,
                                                    totalIn = data.totalBuyIn,
                                                    totalOut = data.totalChipsOut,
                                                    clubPoolChips = data.totalClubPoolChips ?: 0L,
                                                    showSummaryTotals = data.showSummaryTotals,
                                                    rows = data.rows,
                                                )
                                            }
                                        }
                                    } else {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "No player buy-ins recorded yet across the selected tables.",
                                                color = PokerColors.TextMuted,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(16.dp),
                                            )
                                        }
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
private fun CombinedLedgerRowItem(row: CombinedLedgerPlayerRow) {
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
            Column {
                Text(
                    text = row.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PokerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = buildString {
                    append("${row.tablesPlayed} table${if (row.tablesPlayed == 1) "" else "s"}")
                    if (row.handsPlayed > 0L) append(" • ${row.handsPlayed} hands")
                }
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

@Composable
private fun ClubScorecardCard(
    clubName: String,
    subtitle: String,
    totalIn: Long,
    totalOut: Long,
    clubPoolChips: Long = 0L,
    showSummaryTotals: Boolean = true,
    rows: List<CombinedLedgerPlayerRow>,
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
                    .clip(CircleShape)
                    .background(PokerColors.FeltCenter)
                    .border(1.dp, PokerColors.Gold.copy(alpha = 0.6f), CircleShape),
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
                    text = subtitle,
                    color = PokerColors.Gold,
                    fontSize = 11.sp,
                )
            }
        }

        if (showSummaryTotals) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PokerColors.SurfaceElevated.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (clubPoolChips > 0L) {
                    ScorecardKpi("Players", rows.size.toString(), PokerColors.TextPrimary)
                    ScorecardKpi("Buy-In", totalIn.toString(), PokerColors.TextPrimary)
                    ScorecardKpi("Out", totalOut.toString(), PokerColors.TextPrimary)
                    ScorecardKpi("Club Pool", clubPoolChips.toString(), PokerColors.Gold)
                } else {
                    ScorecardKpi("Players", rows.size.toString(), PokerColors.TextPrimary)
                    ScorecardKpi("Total Buy-In", totalIn.toString(), PokerColors.TextPrimary)
                    ScorecardKpi("Total Out", totalOut.toString(), PokerColors.TextPrimary)
                }
            }
        }

        Column {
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
                            text = row.displayName,
                            color = PokerColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${row.tablesPlayed} table${if (row.tablesPlayed == 1) "" else "s"}" +
                                if (row.handsPlayed > 0L) " • ${row.handsPlayed} hands" else "",
                            color = PokerColors.TextMuted,
                            fontSize = 10.sp,
                        )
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
    subtitle: String,
    totalIn: Long,
    totalOut: Long,
    clubPoolChips: Long = 0L,
    showSummaryTotals: Boolean = true,
    rows: List<CombinedLedgerPlayerRow>,
): ByteArray {
    val width = 1080
    val pad = 54f
    val rowHeight = 86f
    val headerHeight = if (showSummaryTotals) 290f else 170f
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
    canvas.drawText(subtitle.take(44), pad + 104f, pad + 78f, subGoldPaint)

    if (showSummaryTotals) {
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
        if (clubPoolChips > 0L) {
            canvas.drawText("Players", pad + 28f, 194f, mutedPaint)
            canvas.drawText(rows.size.toString(), pad + 28f, 236f, kpiValPaint)

            canvas.drawText("Buy-In", pad + 240f, 194f, mutedPaint)
            canvas.drawText(totalIn.toString(), pad + 240f, 236f, kpiValPaint)

            canvas.drawText("Total Out", pad + 500f, 194f, mutedPaint)
            canvas.drawText(totalOut.toString(), pad + 500f, 236f, kpiValPaint)

            canvas.drawText("Club Pool", pad + 760f, 194f, mutedPaint)
            canvas.drawText(clubPoolChips.toString(), pad + 760f, 236f, kpiValPaint)
        } else {
            canvas.drawText("Players", pad + 28f, 194f, mutedPaint)
            canvas.drawText(rows.size.toString(), pad + 28f, 236f, kpiValPaint)

            canvas.drawText("Total Buy-In", pad + 340f, 194f, mutedPaint)
            canvas.drawText(totalIn.toString(), pad + 340f, 236f, kpiValPaint)

            canvas.drawText("Total Out", pad + 700f, 194f, mutedPaint)
            canvas.drawText(totalOut.toString(), pad + 700f, 236f, kpiValPaint)
        }
    }

    val headerY = if (showSummaryTotals) 324f else 204f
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
        canvas.drawText(row.displayName.take(24), pad, y, rowNamePaint)
        val subText = "${row.tablesPlayed} table${if (row.tablesPlayed == 1) "" else "s"}" +
            if (row.handsPlayed > 0L) " • ${row.handsPlayed} hands" else ""
        canvas.drawText(subText, pad, y + 28f, rowSubPaint)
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
