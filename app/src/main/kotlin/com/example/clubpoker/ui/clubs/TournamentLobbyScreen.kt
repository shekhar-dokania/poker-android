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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.clubpoker.data.BountyMode
import com.example.clubpoker.data.DirectorActionRequest
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.TournamentActiveTable
import com.example.clubpoker.data.TournamentDirectorAction
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.TournamentEntryStatus
import com.example.clubpoker.data.TournamentLobbyResponse
import com.example.clubpoker.data.TournamentLobbyWsClient
import com.example.clubpoker.data.TournamentRankingRow
import com.example.clubpoker.data.TournamentResultsResponse
import com.example.clubpoker.data.TournamentStanding
import com.example.clubpoker.data.TournamentStatus
import com.example.clubpoker.data.TournamentTableStatus
import com.example.clubpoker.data.TournamentWsEvent
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.formatBlindsSummary
import com.example.clubpoker.data.formatCompactNumber
import com.example.clubpoker.data.formatStackInBigBlinds
import com.example.clubpoker.data.formatTournamentClock
import com.example.clubpoker.data.formatTournamentFormatBadges
import com.example.clubpoker.data.formatTournamentResultsCsv
import com.example.clubpoker.data.formatTournamentResultsShareText
import com.example.clubpoker.data.formatTournamentVariantLabel
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.TopBannerTone
import com.example.clubpoker.ui.common.TopMessageBanner
import com.example.clubpoker.ui.common.pokerFilterChipBorder
import com.example.clubpoker.ui.common.pokerFilterChipColors
import com.example.clubpoker.ui.common.pokerOutlinedTextFieldColors
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TournamentLobbyTab(val label: String) {
    OVERVIEW("Overview"),
    PLAYERS("Players"),
    TABLES("Tables"),
    BLINDS("Blinds"),
    PAYOUTS("Prizes"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentLobbyScreen(
    api: PokerApiClient,
    session: UserSession,
    clubId: Long,
    clubName: String,
    tournamentId: Long,
    isAdminOrManager: Boolean = false,
    inviteCode: String? = null,
    initialOpenPlayers: Boolean = false,
    refreshNonce: Long = 0L,
    onOpenTable: (tableId: Long, tableName: String) -> Unit,
    onOpenHandHistory: (tableIdOrCode: String, tableName: String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val timeFmt = remember { SimpleDateFormat("MMM d • h:mm a", Locale.US) }

    val cachedLobby = remember(session.userId, session.serverUrl, clubId, tournamentId) {
        ScreenDataCache.getTournamentLobby(session.serverUrl, session.userId, clubId, tournamentId)
    }
    val cachedResults = remember(session.userId, session.serverUrl, clubId, tournamentId) {
        ScreenDataCache.getTournamentResults(session.serverUrl, session.userId, clubId, tournamentId)
    }
    var lobby by remember(session.userId, session.serverUrl, clubId, tournamentId) {
        mutableStateOf(cachedLobby)
    }
    var results by remember(session.userId, session.serverUrl, clubId, tournamentId) {
        mutableStateOf(cachedResults)
    }
    var selectedTab by remember(tournamentId) {
        mutableStateOf(if (initialOpenPlayers) TournamentLobbyTab.PLAYERS else TournamentLobbyTab.OVERVIEW)
    }
    var loading by remember(session.userId, session.serverUrl, clubId, tournamentId) {
        mutableStateOf(cachedLobby == null)
    }
    var pullRefreshing by remember { mutableStateOf(false) }
    var actionBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var announcementBanner by remember { mutableStateOf<String?>(null) }
    var playerQuery by remember { mutableStateOf("") }
    var displayRemainingMs by remember(session.userId, session.serverUrl, clubId, tournamentId) {
        mutableLongStateOf(cachedLobby?.levelRemainingMs ?: 0L)
    }

    var showAnnounceDialog by remember { mutableStateOf(false) }
    var announceDraft by remember { mutableStateOf("") }
    var showBreakDialog by remember { mutableStateOf(false) }
    var breakDurationMins by remember { mutableIntStateOf(5) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<TournamentStanding?>(null) }
    var showClubInviteModal by remember { mutableStateOf(false) }
    var joiningClub by remember { mutableStateOf(false) }

    val wsClient = remember(tournamentId) { TournamentLobbyWsClient(scope, api.httpClient) }

    fun loadResultsIfNeeded(status: TournamentStatus) {
        if (status != TournamentStatus.FINISHED && status != TournamentStatus.CANCELLED) return
        scope.launch {
            api.getTournamentResults(session.serverUrl, session.accessToken, clubId, tournamentId)
                .onSuccess {
                    results = it
                    ScreenDataCache.putTournamentResults(session.serverUrl, session.userId, clubId, tournamentId, it)
                }
        }
    }

    fun refreshLobby(silent: Boolean = false, userPull: Boolean = false) {
        scope.launch {
            if (!silent) loading = true
            if (userPull) pullRefreshing = true
            if (!silent) errorMessage = null
            api.getTournamentLobby(session.serverUrl, session.accessToken, clubId, tournamentId, inviteCode)
                .onSuccess { resp ->
                    lobby = resp
                    displayRemainingMs = resp.levelRemainingMs
                    ScreenDataCache.putTournamentLobby(session.serverUrl, session.userId, clubId, tournamentId, resp)
                    loadResultsIfNeeded(resp.status)
                }
                .onFailure { err ->
                    if (!silent) errorMessage = err.userFriendlyMessage("Failed to load tournament")
                }
            if (!silent) loading = false
            pullRefreshing = false
        }
    }

    fun shareInviteLink(targetLobby: TournamentLobbyResponse) {
        val url = targetLobby.inviteUrl ?: return
        val hostClub = targetLobby.clubName ?: clubName
        val variantLabel = formatTournamentVariantLabel(targetLobby.config.variant)
        val stackTxt = nf.format(targetLobby.config.startingStack)
        val text = buildString {
            appendLine("🃏 ${targetLobby.name}")
            appendLine("Hosted by $hostClub • $variantLabel ${targetLobby.config.tableSize}-Max • $stackTxt starting chips")
            targetLobby.config.scheduledStartMs?.takeIf { it > 0L }?.let { startMs ->
                val smart = com.example.clubpoker.data.formatSmartEventTime(startMs, targetLobby.config.timezone)
                appendLine("Starts: ${smart.shareLabel}")
            }
            appendLine()
            appendLine("Seats are open — tap to jump in on Ace Kicker:")
            append(url)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, targetLobby.name)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Tournament Invite"))
        }
    }

    fun requestJoinClubFromTournament() {
        if (joiningClub) return
        joiningClub = true
        errorMessage = null
        val displayClub = lobby?.clubName ?: clubName
        scope.launch {
            api.joinClubFromTournament(session.serverUrl, session.accessToken, clubId, tournamentId)
                .onSuccess { summary ->
                    joiningClub = false
                    showClubInviteModal = false
                    val normStatus = if (summary.status.equals("Active", ignoreCase = true)) "active" else "pending"
                    val updatedLobby = lobby?.copy(clubMembershipStatus = normStatus)
                    lobby = updatedLobby
                    if (updatedLobby != null) {
                        ScreenDataCache.putTournamentLobby(session.serverUrl, session.userId, clubId, tournamentId, updatedLobby)
                    }
                    statusNotice = if (normStatus == "active") {
                        "Welcome to $displayClub! You'll get alerts for future tournaments."
                    } else {
                        "Join request sent to $displayClub — awaiting host approval."
                    }
                }
                .onFailure { err ->
                    joiningClub = false
                    errorMessage = err.userFriendlyMessage("Unable to join club")
                }
        }
    }

    LaunchedEffect(clubId, tournamentId, session.serverUrl, session.accessToken, inviteCode) {
        refreshLobby(silent = lobby != null)
    }

    LaunchedEffect(initialOpenPlayers, refreshNonce) {
        if (initialOpenPlayers) {
            selectedTab = TournamentLobbyTab.PLAYERS
        }
        if (refreshNonce > 0L) {
            refreshLobby(silent = lobby != null)
        }
    }

    // Authenticated lobby observer WS
    DisposableEffect(session.serverUrl, session.accessToken, tournamentId, inviteCode) {
        wsClient.connect(session.serverUrl, tournamentId, session.accessToken, inviteCode)
        onDispose { wsClient.disconnect() }
    }

    LaunchedEffect(wsClient) {
        wsClient.events.collect { env ->
            when (val ev = env.event) {
                is TournamentWsEvent.HudUpdate -> {
                    val currentLobbySnap = lobby
                    val isDir = currentLobbySnap?.isDirector ?: isAdminOrManager
                    val wasPending = currentLobbySnap?.myEntry?.status == TournamentEntryStatus.PENDING
                    val currentPendingCount = currentLobbySnap?.standings?.count { it.status == TournamentEntryStatus.PENDING } ?: 0
                    val pendingChanged = (ev.pendingEntries != null && ev.pendingEntries != currentPendingCount) ||
                        (ev.pendingEntries == null && isDir && ev.status == TournamentStatus.REGISTERING)
                    val rosterOrStateChanged = currentLobbySnap != null && (
                        ev.totalEntries != currentLobbySnap.totalEntries ||
                            ev.playersRemaining != currentLobbySnap.playersRemaining ||
                            ev.status != currentLobbySnap.status ||
                            ev.lateRegClosed != currentLobbySnap.lateRegClosed
                        )
                    displayRemainingMs = ev.levelRemainingMs
                    lobby = currentLobbySnap?.copy(
                        status = ev.status,
                        currentLevelIdx = ev.currentLevelIdx,
                        levelRemainingMs = ev.levelRemainingMs,
                        currentBlinds = currentLobbySnap.currentBlinds.copy(
                            level = ev.currentLevel,
                            smallBlind = ev.smallBlind,
                            bigBlind = ev.bigBlind,
                            ante = ev.ante,
                            bigBlindAnte = ev.bigBlindAnte,
                            isBreak = ev.isBreak,
                        ),
                        lateRegClosed = ev.lateRegClosed,
                        prizePoolChips = ev.prizePoolChips,
                        playersRemaining = ev.playersRemaining,
                        totalEntries = ev.totalEntries,
                        avgStack = ev.avgStack,
                    )
                    if (wasPending || pendingChanged || rosterOrStateChanged) {
                        refreshLobby(silent = true)
                    }
                }
                is TournamentWsEvent.Announcement -> {
                    if (ev.message.isNotBlank()) announcementBanner = "Director: ${ev.message}"
                }
                is TournamentWsEvent.BreakStarted -> {
                    displayRemainingMs = ev.remainingMs
                    refreshLobby(silent = true)
                }
                is TournamentWsEvent.BreakEnded,
                is TournamentWsEvent.Eliminated,
                is TournamentWsEvent.Finished, -> {
                    refreshLobby(silent = true)
                }
                is TournamentWsEvent.TableMoved -> {
                    if (ev.userId == session.userId) {
                        val dest = if (ev.isFinalTable) "Final Table" else "Table ${ev.toTableNumber}"
                        statusNotice = "Moved to $dest • Seat ${ev.toSeat + 1}"
                        refreshLobby(silent = true)
                    }
                }
            }
        }
    }

    // Smooth 1s local clock countdown between WS ticks
    LaunchedEffect(lobby?.status) {
        while (isActive) {
            delay(1_000L)
            val st = lobby?.status
            if (st == TournamentStatus.RUNNING || st == TournamentStatus.ON_BREAK || st == TournamentStatus.HAND_FOR_HAND) {
                if (displayRemainingMs > 0L) {
                    displayRemainingMs = (displayRemainingMs - 1_000L).coerceAtLeast(0L)
                }
            }
        }
    }

    fun runPlayerAction(label: String, block: suspend () -> Result<TournamentLobbyResponse>) {
        if (actionBusy) return
        actionBusy = true
        errorMessage = null
        scope.launch {
            block()
                .onSuccess { updated ->
                    lobby = updated
                    displayRemainingMs = updated.levelRemainingMs
                    ScreenDataCache.putTournamentLobby(session.serverUrl, session.userId, clubId, tournamentId, updated)
                    statusNotice = label
                    actionBusy = false
                    loadResultsIfNeeded(updated.status)
                    val seatedTableId = updated.myEntry?.takeIf { it.status == TournamentEntryStatus.SEATED }?.tableId
                    if (label.startsWith("Registered")) {
                        if (updated.clubMembershipStatus == "none") {
                            showClubInviteModal = true
                        } else if (updated.status.isLive && seatedTableId != null) {
                            onOpenTable(seatedTableId, updated.name)
                        }
                    }
                }
                .onFailure { err ->
                    errorMessage = err.userFriendlyMessage("Action failed")
                    actionBusy = false
                }
        }
    }

    fun runDirectorAction(
        action: TournamentDirectorAction,
        successMsg: String,
        targetUserId: Long? = null,
        breakDurationSecs: Long? = null,
        message: String? = null,
    ) {
        if (actionBusy) return
        actionBusy = true
        errorMessage = null
        scope.launch {
            api.executeTournamentDirectorAction(
                serverUrl = session.serverUrl,
                token = session.accessToken,
                clubId = clubId,
                tournamentId = tournamentId,
                request = DirectorActionRequest(
                    action = action,
                    targetUserId = targetUserId,
                    breakDurationSecs = breakDurationSecs,
                    message = message,
                ),
            ).onSuccess { updated ->
                lobby = updated
                displayRemainingMs = updated.levelRemainingMs
                ScreenDataCache.putTournamentLobby(session.serverUrl, session.userId, clubId, tournamentId, updated)
                statusNotice = successMsg
                actionBusy = false
                loadResultsIfNeeded(updated.status)
            }.onFailure { err ->
                errorMessage = err.userFriendlyMessage("Director action failed")
                actionBusy = false
            }
        }
    }

    fun shareResultsText(res: TournamentResultsResponse) {
        val shareUrl = lobby?.takeIf { it.allowGuestLink }?.inviteUrl?.takeIf { it.isNotBlank() }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${res.name} Results")
            putExtra(Intent.EXTRA_TEXT, formatTournamentResultsShareText(res, shareUrl = shareUrl))
        }
        try {
            context.startActivity(Intent.createChooser(sendIntent, "Share Tournament Results"))
        } catch (_: ActivityNotFoundException) {
            errorMessage = "No app available to share results."
        }
    }

    fun exportResultsCsv(res: TournamentResultsResponse) {
        scope.launch {
            runCatching {
                val csvFile = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    File(dir, "tournament_${res.tournamentId}_results.csv").apply {
                        writeText(formatTournamentResultsCsv(res))
                    }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvFile)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_SUBJECT, "${res.name} Results CSV")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newUri(context.contentResolver, "Tournament Results CSV", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Export Results CSV"))
            }.onFailure { err ->
                errorMessage = err.userFriendlyMessage("Unable to export CSV")
            }
        }
    }

    fun shareResultsPng(res: TournamentResultsResponse) {
        scope.launch {
            runCatching {
                val pngFile = withContext(Dispatchers.IO) {
                    val bytes = renderTournamentScorecardPng(res)
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    File(dir, "tournament_${res.tournamentId}_scorecard.png").apply {
                        writeBytes(bytes)
                    }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_SUBJECT, "${res.name} Scorecard")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newUri(context.contentResolver, "Tournament Scorecard", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share Scorecard Image"))
            }.onFailure { err ->
                errorMessage = err.userFriendlyMessage("Unable to render scorecard")
            }
        }
    }

    val currentLobby = lobby
    val effectiveIsDirector = currentLobby?.isDirector ?: isAdminOrManager

    Scaffold(
        containerColor = PokerColors.DeepBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PokerColors.SurfaceDark),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PokerColors.TextPrimary)
                    }
                },
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = currentLobby?.name ?: "Tournament",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            currentLobby?.let { TournamentStatusPill(it.status) }
                        }
                        val resolvedClubName = currentLobby?.clubName ?: clubName
                        val memberSuffix = currentLobby?.clubMemberCount?.takeIf { it > 0 }?.let { " • $it members" }.orEmpty()
                        Text(
                            text = "Hosted by $resolvedClubName$memberSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.Gold,
                            maxLines = 1,
                        )
                    }
                },
                actions = {
                    val res = results
                    val scheduledStartMs = currentLobby?.config?.scheduledStartMs
                    if (currentLobby != null &&
                        currentLobby.status != TournamentStatus.FINISHED &&
                        scheduledStartMs != null &&
                        scheduledStartMs > 0L
                    ) {
                        IconButton(
                            onClick = {
                                val calDesc = buildString {
                                    append("${formatTournamentVariantLabel(currentLobby.config.variant)} ${currentLobby.config.tableSize}-Max • ${nf.format(currentLobby.config.startingStack)} starting chips")
                                    currentLobby.inviteUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                        append("\n\nJoin on Ace Kicker: $url")
                                    }
                                }
                                val intent = com.example.clubpoker.data.buildAddToCalendarIntent(
                                    title = currentLobby.name,
                                    description = calDesc,
                                    startMs = scheduledStartMs,
                                    timezoneId = currentLobby.config.timezone ?: "UTC",
                                    isWeekly = false,
                                )
                                runCatching { context.startActivity(intent) }
                            },
                        ) {
                            Icon(Icons.Default.Event, contentDescription = "Add to Calendar", tint = PokerColors.Gold)
                        }
                    }
                    if (currentLobby?.status == TournamentStatus.FINISHED && res != null) {
                        IconButton(onClick = { shareResultsText(res) }) {
                            Icon(Icons.Default.Share, contentDescription = "Share Results", tint = PokerColors.Gold)
                        }
                    } else if (
                        currentLobby != null &&
                        currentLobby.allowGuestLink &&
                        !currentLobby.inviteUrl.isNullOrBlank() &&
                        (effectiveIsDirector || currentLobby.myEntry != null)
                    ) {
                        IconButton(onClick = { shareInviteLink(currentLobby) }) {
                            Icon(Icons.Default.Share, contentDescription = "Share Invite Link", tint = PokerColors.Gold)
                        }
                    }
                    IconButton(onClick = { refreshLobby() }, enabled = !loading) {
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
            // Banners
            if (announcementBanner != null || statusNotice != null || errorMessage != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TopMessageBanner(
                        message = announcementBanner,
                        tone = TopBannerTone.NOTICE,
                        maxWidth = 720.dp,
                        onDismiss = { announcementBanner = null },
                    )
                    TopMessageBanner(
                        message = statusNotice,
                        tone = TopBannerTone.SUCCESS,
                        maxWidth = 720.dp,
                        onDismiss = { statusNotice = null },
                    )
                    TopMessageBanner(
                        message = errorMessage,
                        tone = TopBannerTone.ERROR,
                        maxWidth = 720.dp,
                        actionLabel = "Retry",
                        onAction = { refreshLobby() },
                        onDismiss = { errorMessage = null },
                    )
                }
            }

            if (loading && currentLobby == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DelayedLoadingSpinner(visible = true)
                }
                return@Column
            }

            if (currentLobby == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Unable to load tournament details.", color = PokerColors.TextMuted)
                }
                return@Column
            }

            PullToRefreshBox(
                isRefreshing = pullRefreshing,
                onRefresh = { refreshLobby(userPull = true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                    ) {
                        // Live KPI Banner + Player CTA + Director Controls
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TournamentKpiBanner(
                                lobby = currentLobby,
                                remainingMs = displayRemainingMs,
                                nf = nf,
                            )

                            TournamentPrimaryCtaRow(
                                lobby = currentLobby,
                                busy = actionBusy,
                                nf = nf,
                                onRegister = {
                                    runPlayerAction("Registered for ${currentLobby.name}") {
                                        api.registerTournament(session.serverUrl, session.accessToken, clubId, tournamentId, inviteCode)
                                    }
                                },
                                onUnregister = {
                                    runPlayerAction("Withdrew registration") {
                                        api.unregisterTournament(session.serverUrl, session.accessToken, clubId, tournamentId)
                                    }
                                },
                                onReenter = {
                                    runPlayerAction("Re-entered ${currentLobby.name}") {
                                        api.reenterTournament(session.serverUrl, session.accessToken, clubId, tournamentId)
                                    }
                                },
                                onRebuy = {
                                    runPlayerAction("Rebuy applied!") {
                                        api.rebuyTournament(session.serverUrl, session.accessToken, clubId, tournamentId)
                                    }
                                },
                                onAddon = {
                                    runPlayerAction("Add-on applied!") {
                                        api.addonTournament(session.serverUrl, session.accessToken, clubId, tournamentId)
                                    }
                                },
                                onTakeSeat = { tableId ->
                                    onOpenTable(tableId, currentLobby.name)
                                },
                                onViewResults = {
                                    selectedTab = TournamentLobbyTab.PAYOUTS
                                },
                            )

                            // Persistent Club Recruitment Banner for Guest Players
                            val memStatus = currentLobby.clubMembershipStatus
                            val hostName = currentLobby.clubName ?: clubName
                            if (memStatus == "none") {
                                val canJoinClubNow = currentLobby.myEntry != null
                                Surface(
                                    color = Color(0xFF132C24),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "Guest Invite • Join $hostName",
                                                color = PokerColors.Gold,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                if (canJoinClubNow) {
                                                    "Get notified for future tournaments & club games."
                                                } else {
                                                    "Register for this tournament first to join $hostName."
                                                },
                                                color = PokerColors.TextMuted,
                                                fontSize = 11.sp,
                                            )
                                        }
                                        if (canJoinClubNow) {
                                            Button(
                                                enabled = !joiningClub,
                                                onClick = { requestJoinClubFromTournament() },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = PokerColors.Gold,
                                                    contentColor = Color(0xFF1A1304),
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp),
                                            ) {
                                                Text(
                                                    if (currentLobby.clubAutoApprove) "Join" else "Request",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (memStatus == "pending") {
                                Surface(
                                    color = PokerColors.SurfaceDark,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        "Join request sent to $hostName — awaiting host approval.",
                                        color = PokerColors.TextMuted,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }

                            val pendingCount = remember(currentLobby.standings) {
                                currentLobby.standings.count { it.status == TournamentEntryStatus.PENDING }
                            }
                            val showPendingAlert = effectiveIsDirector && !currentLobby.status.isTerminal && pendingCount > 0

                            // Director Controls Bar (Owners & Managers ONLY)
                            if (effectiveIsDirector && !currentLobby.status.isTerminal) {
                                DirectorControlsBar(
                                    status = currentLobby.status,
                                    lateRegClosed = currentLobby.lateRegClosed,
                                    busy = actionBusy,
                                    onStartNow = { runDirectorAction(TournamentDirectorAction.START_NOW, "Tournament started!") },
                                    onPause = { runDirectorAction(TournamentDirectorAction.PAUSE, "Tournament paused") },
                                    onResume = { runDirectorAction(TournamentDirectorAction.RESUME, "Tournament resumed") },
                                    onOpenBreak = { showBreakDialog = true },
                                    onCloseLateReg = { runDirectorAction(TournamentDirectorAction.CLOSE_LATE_REG, "Late registration closed") },
                                    onOpenAnnounce = {
                                        announceDraft = ""
                                        showAnnounceDialog = true
                                    },
                                    onOpenCancel = { showCancelDialog = true },
                                )
                            }

                            if (showPendingAlert && selectedTab != TournamentLobbyTab.PLAYERS) {
                                Surface(
                                    color = PokerColors.SignalFair.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PokerColors.SignalFair.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedTab = TournamentLobbyTab.PLAYERS },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "$pendingCount pending registration ${if (pendingCount == 1) "request" else "requests"}",
                                            color = PokerColors.SignalFair,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "Review →",
                                            color = PokerColors.Gold,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        val tabPendingCount = remember(currentLobby.standings) {
                            currentLobby.standings.count { it.status == TournamentEntryStatus.PENDING }
                        }
                        val tabShowPendingAlert = effectiveIsDirector && !currentLobby.status.isTerminal && tabPendingCount > 0

                        // Workspace Tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PokerColors.SurfaceDark)
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            TournamentLobbyTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                val badge = when (tab) {
                                    TournamentLobbyTab.PLAYERS -> "${currentLobby.playersRemaining}"
                                    TournamentLobbyTab.TABLES -> currentLobby.tables.count { it.status == TournamentTableStatus.ACTIVE }.takeIf { it > 0 }?.toString()
                                    else -> null
                                }
                                Column(
                                    modifier = Modifier
                                        .clickable { selectedTab = tab }
                                        .then(
                                            if (tab == TournamentLobbyTab.PLAYERS) {
                                                Modifier.testTag("tourney_players_tab")
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                    Text(
                                        text = tab.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) PokerColors.GoldBright else PokerColors.TextMuted,
                                        maxLines = 1,
                                    )
                                    if (badge != null) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) PokerColors.OnGold else PokerColors.TextPrimary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (selected) PokerColors.Gold else PokerColors.SurfaceElevated)
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                        )
                                    }
                                        if (tab == TournamentLobbyTab.PLAYERS && tabShowPendingAlert) {
                                            Text(
                                                text = "$tabPendingCount pending",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(PokerColors.CrimsonFold)
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                                    .testTag("tourney_pending_badge"),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(2.5.dp)
                                            .background(if (selected) PokerColors.Gold else Color.Transparent),
                                    )
                                }
                            }
                        }
                        PokerHairlineDivider()

                        // Tab Body
                        when (selectedTab) {
                            TournamentLobbyTab.OVERVIEW -> OverviewTabContent(currentLobby, timeFmt, nf)
                            TournamentLobbyTab.PLAYERS -> PlayersTabContent(
                                lobby = currentLobby,
                                query = playerQuery,
                                onQueryChange = { playerQuery = it },
                                isDirector = effectiveIsDirector,
                                busy = actionBusy,
                                nf = nf,
                                onApprove = { uid -> runDirectorAction(TournamentDirectorAction.APPROVE_ENTRY, "Entry approved", targetUserId = uid) },
                                onReject = { uid -> runDirectorAction(TournamentDirectorAction.REJECT_ENTRY, "Entry rejected", targetUserId = uid) },
                                onRemove = { st -> removeTarget = st },
                                onApproveClubMember = { uid ->
                                    scope.launch {
                                        api.approveClubRequest(session.serverUrl, session.accessToken, clubId, uid)
                                            .onSuccess {
                                                statusNotice = "Player approved for ${lobby?.clubName ?: clubName}!"
                                                refreshLobby(silent = true)
                                            }
                                            .onFailure { err ->
                                                errorMessage = err.userFriendlyMessage("Failed to approve club request")
                                            }
                                    }
                                },
                            )
                            TournamentLobbyTab.TABLES -> TablesTabContent(
                                lobby = currentLobby,
                                nf = nf,
                                onSpectate = { tbl ->
                                    val label = if (tbl.isFinalTable) "${currentLobby.name} • Final Table" else "${currentLobby.name} • Table ${tbl.tableNumber}"
                                    onOpenTable(tbl.tableId, label)
                                },
                                onHandHistory = { tbl ->
                                    val label = if (tbl.isFinalTable) "${currentLobby.name} • Final Table" else "${currentLobby.name} • Table ${tbl.tableNumber}"
                                    onOpenHandHistory(tbl.tableId.toString(), label)
                                },
                            )
                            TournamentLobbyTab.BLINDS -> BlindsTabContent(currentLobby)
                            TournamentLobbyTab.PAYOUTS -> PayoutsTabContent(
                                lobby = currentLobby,
                                results = results,
                                nf = nf,
                                onShareText = { shareResultsText(it) },
                                onSharePng = { shareResultsPng(it) },
                                onExportCsv = { exportResultsCsv(it) },
                            )
                        }
                    }
                }
            }
        }
    }

    // Director Announce Dialog
    if (showAnnounceDialog) {
        AlertDialog(
            onDismissRequest = { showAnnounceDialog = false },
            containerColor = PokerColors.SheetBg,
            title = { Text("Broadcast Announcement", fontWeight = FontWeight.Bold, color = PokerColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = announceDraft,
                    onValueChange = { if (it.length <= 160) announceDraft = it },
                    label = { Text("Message to all active tables") },
                    singleLine = false,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = { Text("${announceDraft.trim().length}/160", style = MaterialTheme.typography.labelSmall.tabularNumbers(), color = PokerColors.TextMuted) },
                    colors = pokerOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = announceDraft.trim().isNotEmpty(),
                    onClick = {
                        val msg = announceDraft.trim()
                        showAnnounceDialog = false
                        runDirectorAction(TournamentDirectorAction.ANNOUNCE, "Announcement sent", message = msg)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
                ) { Text("Send", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAnnounceDialog = false }) { Text("Cancel", color = PokerColors.TextMuted) }
            },
        )
    }

    // Call Break Dialog
    if (showClubInviteModal && currentLobby != null) {
        val hostName = currentLobby.clubName ?: clubName
        AlertDialog(
            onDismissRequest = {
                showClubInviteModal = false
                val stTid = currentLobby.myEntry?.takeIf { it.status == TournamentEntryStatus.SEATED }?.tableId
                if (currentLobby.status.isLive && stTid != null) onOpenTable(stTid, currentLobby.name)
            },
            containerColor = PokerColors.SurfaceDark,
            title = {
                Text(
                    "You're In! Join $hostName",
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.Gold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "You're registered for ${currentLobby.name}. Join $hostName so you never miss future games:",
                        color = PokerColors.TextPrimary,
                        fontSize = 13.5.sp,
                    )
                    Text("• Push alerts when new tournaments open", color = PokerColors.TextMuted, fontSize = 12.5.sp)
                    Text("• Access private club cash tables & leaderboards", color = PokerColors.TextMuted, fontSize = 12.5.sp)
                    Text("• One-tap registration next time", color = PokerColors.TextMuted, fontSize = 12.5.sp)
                }
            },
            confirmButton = {
                Button(
                    enabled = !joiningClub,
                    onClick = { requestJoinClubFromTournament() },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
                ) {
                    Text(
                        if (currentLobby.clubAutoApprove) "Join $hostName" else "Request to Join $hostName",
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showClubInviteModal = false
                        val stTid = currentLobby.myEntry?.takeIf { it.status == TournamentEntryStatus.SEATED }?.tableId
                        if (currentLobby.status.isLive && stTid != null) onOpenTable(stTid, currentLobby.name)
                    },
                ) { Text("Maybe Later", color = PokerColors.TextMuted) }
            },
        )
    }

    if (showBreakDialog) {
        AlertDialog(
            onDismissRequest = { showBreakDialog = false },
            containerColor = PokerColors.SheetBg,
            title = { Text("Call Synchronized Break", fontWeight = FontWeight.Bold, color = PokerColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tables will pause after the current hand finishes.", color = PokerColors.TextMuted, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 5, 10, 15).forEach { mins ->
                            FilterChip(
                                selected = breakDurationMins == mins,
                                onClick = { breakDurationMins = mins },
                                label = { Text("${mins}m", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium.tabularNumbers()) },
                                colors = pokerFilterChipColors(),
                                border = pokerFilterChipBorder(breakDurationMins == mins),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBreakDialog = false
                        runDirectorAction(
                            TournamentDirectorAction.TRIGGER_BREAK,
                            "Called ${breakDurationMins}m break",
                            breakDurationSecs = breakDurationMins.toLong() * 60L,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
                ) { Text("Call Break", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showBreakDialog = false }) { Text("Cancel", color = PokerColors.TextMuted) }
            },
        )
    }

    // Cancel Tournament Dialog
    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("Cancel Tournament?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "All active tables will close and stop accruing hosting credits immediately. This action cannot be undone.",
                    color = PokerColors.TextMuted,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        runDirectorAction(TournamentDirectorAction.CANCEL, "Tournament cancelled")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.CrimsonFold, contentColor = Color.White),
                ) { Text("Cancel Tournament", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text("Keep Running", color = PokerColors.TextMuted) }
            },
        )
    }

    val rem = removeTarget
    if (rem != null) {
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("Remove ${rem.displayName}?", fontWeight = FontWeight.Bold) },
            text = { Text("Removes this player from the tournament entry list.", color = PokerColors.TextMuted) },
            confirmButton = {
                Button(
                    onClick = {
                        removeTarget = null
                        runDirectorAction(TournamentDirectorAction.REMOVE_ENTRY, "Removed ${rem.displayName}", targetUserId = rem.userId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.CrimsonFold, contentColor = Color.White),
                ) { Text("Remove", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) { Text("Cancel", color = PokerColors.TextMuted) }
            },
        )
    }
}

@Composable
internal fun TournamentStatusPill(status: TournamentStatus) {
    val tone = when (status) {
        TournamentStatus.REGISTERING -> PokerPillTone.GOLD
        TournamentStatus.RUNNING -> PokerPillTone.LIVE
        TournamentStatus.ON_BREAK -> PokerPillTone.GOLD
        TournamentStatus.HAND_FOR_HAND -> PokerPillTone.DANGER
        TournamentStatus.PAUSED -> PokerPillTone.GOLD
        TournamentStatus.FINISHED -> PokerPillTone.NEUTRAL
        TournamentStatus.CANCELLED -> PokerPillTone.DANGER
    }
    PokerStatusPill(
        text = status.label.uppercase(Locale.US),
        tone = tone,
        leadingDot = status == TournamentStatus.RUNNING || status == TournamentStatus.HAND_FOR_HAND,
    )
}

@Composable
private fun TournamentKpiBanner(
    lobby: TournamentLobbyResponse,
    remainingMs: Long,
    nf: NumberFormat,
) {
    PokerSurfaceCard(
        accentBorder = true,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (lobby.currentBlinds.isBreak) {
                            "BREAK"
                        } else {
                            "LEVEL ${lobby.currentBlinds.level} • ${formatBlindsSummary(lobby.currentBlinds.smallBlind, lobby.currentBlinds.bigBlind, lobby.currentBlinds.ante, lobby.currentBlinds.bigBlindAnte)}"
                        },
                        style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                        color = if (lobby.currentBlinds.isBreak) PokerColors.SignalFair else PokerColors.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val nextText = lobby.nextBlinds?.let {
                        "Next: ${formatBlindsSummary(it.smallBlind, it.bigBlind, it.ante, it.bigBlindAnte)}"
                    } ?: if (lobby.status == TournamentStatus.REGISTERING) {
                        "Starts when full or by director"
                    } else "Final level"
                    Text(
                        text = nextText,
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = PokerColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = PokerColors.DeepBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PokerColors.BorderGold),
                ) {
                    Text(
                        text = formatTournamentClock(remainingMs),
                        style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                        color = PokerColors.GoldBright,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            PokerHairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                KpiCell("Entrants", "${lobby.playersRemaining}/${lobby.totalEntries}", PokerColors.TextPrimary)
                KpiCell("Prize Chips", formatCompactNumber(lobby.prizePoolChips), PokerColors.SignalGood)
                KpiCell(
                    "Avg Stack",
                    if (lobby.avgStack > 0L) formatCompactNumber(lobby.avgStack) else "—",
                    PokerColors.TextPrimary,
                )
                KpiCell(
                    "Level",
                    if (lobby.currentBlinds.isBreak) "BRK" else "L${lobby.currentBlinds.level}",
                    PokerColors.GoldBright,
                )
            }

            // Club Pool strictly shown ONLY when returned by backend (Owner/Manager private!)
            val poolChips = lobby.clubPoolChips
            if (lobby.isDirector && poolChips != null && poolChips > 0L) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(PokerColors.Gold.copy(alpha = 0.14f))
                        .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = PokerColors.Gold, modifier = Modifier.size(13.dp))
                    Text(
                        text = "Club Pool (Owner/Manager Private): ${nf.format(poolChips)} play chips",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = PokerColors.GoldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiCell(label: String, value: String, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = PokerColors.TextMuted, fontSize = 10.sp)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.tabularNumbers(),
            color = color,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun TournamentPrimaryCtaRow(
    lobby: TournamentLobbyResponse,
    busy: Boolean,
    nf: NumberFormat,
    onRegister: () -> Unit,
    onUnregister: () -> Unit,
    onReenter: () -> Unit,
    onRebuy: () -> Unit,
    onAddon: () -> Unit,
    onTakeSeat: (Long) -> Unit,
    onViewResults: () -> Unit,
) {
    val me = lobby.myEntry
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            lobby.status == TournamentStatus.FINISHED -> {
                Button(
                    onClick = onViewResults,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Text("View Results", fontWeight = FontWeight.Bold)
                }
            }
            lobby.status == TournamentStatus.CANCELLED -> {
                Surface(
                    color = PokerColors.CrimsonFold.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Tournament Cancelled", color = PokerColors.SignalPoor, fontWeight = FontWeight.Bold)
                    }
                }
            }
            me != null && me.status == TournamentEntryStatus.SEATED && me.tableId != null -> {
                Button(
                    enabled = !busy,
                    onClick = { onTakeSeat(me.tableId) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("tourney_enter_table_btn"),
                ) {
                    Text("Take Seat${me.seatIdx?.let { " • Seat ${it + 1}" } ?: ""}", fontWeight = FontWeight.Bold)
                }
            }
            me != null && me.canReenter -> {
                Button(
                    enabled = !busy,
                    onClick = onReenter,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Text("Re-enter (${nf.format(lobby.config.buyinChips)} chips)", fontWeight = FontWeight.Bold)
                }
            }
            me != null && me.status == TournamentEntryStatus.PENDING -> {
                Surface(
                    color = PokerColors.SignalFair.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PokerColors.SignalFair.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Pending Approval", color = PokerColors.SignalFair, fontWeight = FontWeight.Bold)
                    }
                }
                if (lobby.status == TournamentStatus.REGISTERING) {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = onUnregister,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(44.dp),
                    ) { Text("Cancel Request", color = PokerColors.TextMuted) }
                }
            }
            me != null && me.status == TournamentEntryStatus.REGISTERED && lobby.status == TournamentStatus.REGISTERING -> {
                Surface(
                    color = PokerColors.SignalGood.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PokerColors.SignalGood.copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Registered ✓", color = PokerColors.SignalGood, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    enabled = !busy,
                    onClick = onUnregister,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PokerColors.CrimsonFold.copy(alpha = 0.6f)),
                    modifier = Modifier.height(44.dp),
                ) { Text("Unregister", color = PokerColors.SignalPoor, fontWeight = FontWeight.SemiBold) }
            }
            me == null || me.status == TournamentEntryStatus.REMOVED -> {
                if (!lobby.lateRegClosed) {
                    Button(
                        enabled = !busy,
                        onClick = onRegister,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("tourney_register_btn"),
                    ) {
                        val label = if (lobby.status == TournamentStatus.REGISTERING) "Register" else "Late Register"
                        Text("$label • ${nf.format(lobby.config.buyinChips)} chips", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Surface(
                        color = PokerColors.SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Registration Closed", color = PokerColors.TextMuted, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (lobby.canMyEntryRebuy) {
            OutlinedButton(
                enabled = !busy,
                onClick = onRebuy,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PokerColors.Gold),
                modifier = Modifier.height(44.dp),
            ) {
                Text("Rebuy", color = PokerColors.Gold, fontWeight = FontWeight.Bold)
            }
        }
        if (lobby.canMyEntryAddon) {
            OutlinedButton(
                enabled = !busy,
                onClick = onAddon,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PokerColors.Gold),
                modifier = Modifier.height(44.dp),
            ) {
                Text("Add-on", color = PokerColors.Gold, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DirectorControlsBar(
    status: TournamentStatus,
    lateRegClosed: Boolean,
    busy: Boolean,
    onStartNow: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpenBreak: () -> Unit,
    onCloseLateReg: () -> Unit,
    onOpenAnnounce: () -> Unit,
    onOpenCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.SurfaceDark)
            .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "DIRECTOR CONTROLS",
            color = PokerColors.Gold,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (status == TournamentStatus.REGISTERING) {
                DirectorActionChip("Start Now", Icons.Default.PlayArrow, PokerColors.EmeraldAction, !busy, onStartNow)
            }
            if (status == TournamentStatus.PAUSED) {
                DirectorActionChip("Resume", Icons.Default.PlayArrow, PokerColors.EmeraldAction, !busy, onResume)
            } else if (status == TournamentStatus.RUNNING || status == TournamentStatus.HAND_FOR_HAND || status == TournamentStatus.ON_BREAK) {
                DirectorActionChip("Pause", Icons.Default.Pause, PokerColors.SignalFair, !busy, onPause)
            }
            if (status == TournamentStatus.RUNNING || status == TournamentStatus.HAND_FOR_HAND) {
                DirectorActionChip("Call Break", Icons.Default.Coffee, PokerColors.Gold, !busy, onOpenBreak)
            }
            if (!lateRegClosed && status != TournamentStatus.REGISTERING) {
                DirectorActionChip("Close Late Reg", Icons.Default.Lock, PokerColors.Gold, !busy, onCloseLateReg)
            }
            DirectorActionChip("Announce", Icons.Default.Campaign, PokerColors.Gold, !busy, onOpenAnnounce)
            DirectorActionChip("Cancel", Icons.Default.Cancel, PokerColors.SignalPoor, !busy, onOpenCancel)
        }
    }
}

@Composable
private fun DirectorActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(label, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun OverviewTabContent(
    lobby: TournamentLobbyResponse,
    timeFmt: SimpleDateFormat,
    nf: NumberFormat,
) {
    val badges = formatTournamentFormatBadges(
        startMode = lobby.config.startMode,
        entryMode = lobby.config.entryMode,
        bountyMode = lobby.config.bountyMode,
        maxPlayers = lobby.config.maxPlayers,
        tableSize = lobby.config.tableSize,
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FormatPill(formatTournamentVariantLabel(lobby.config.variant), PokerColors.Gold)
                        badges.forEach { b -> FormatPill(b, PokerColors.SignalGood) }
                    }
                    InfoRow("Buy-In (Play Chips)", nf.format(lobby.config.buyinChips))
                    InfoRow("Starting Stack", "${nf.format(lobby.config.startingStack)} chips")
                    InfoRow("Field Size", "${lobby.config.minPlayers}–${lobby.config.maxPlayers} players (${lobby.config.tableSize}-max)")
                    InfoRow("Blind Speed", lobby.config.blindSpeed.label)
                    InfoRow("Entry Mode", lobby.config.entryMode.label + if (lobby.config.maxReentries > 0) " (max ${lobby.config.maxReentries})" else "")
                    if (lobby.config.bountyMode != BountyMode.NONE) {
                        InfoRow("Bounty", "${lobby.config.bountyMode.label} • ${nf.format(lobby.config.bountyChips)} chips")
                    }
                    InfoRow("Chip Prize Split", lobby.config.payoutScheme.label)
                    InfoRow("Late Registration", if (lobby.lateRegClosed) "Closed" else "Open (${lobby.config.lateRegLevels} lvls)")
                    if (lobby.config.scheduledStartMs != null && lobby.config.scheduledStartMs > 0L) {
                        val smart = com.example.clubpoker.data.formatSmartEventTime(
                            lobby.config.scheduledStartMs,
                            lobby.config.timezone,
                        )
                        InfoRow("Scheduled Start", smart.primaryLocalLabel)
                        smart.countdownLabel?.let { InfoRow("Countdown", it) }
                        smart.hostZoneNote?.let { InfoRow("Host Time", it) }
                    }
                }
            }
        }

        item {
            Text(
                text = "ACTIVITY FEED",
                color = PokerColors.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
            )
        }
        if (lobby.events.isEmpty()) {
            item {
                Text("No tournament events yet.", color = PokerColors.TextMuted, fontSize = 12.5.sp)
            }
        } else {
            items(lobby.events, key = { it.id }) { ev ->
                Surface(
                    color = PokerColors.SurfaceDark,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ev.message,
                            color = PokerColors.TextPrimary,
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Text(
                            text = SimpleDateFormat("HH:mm", Locale.US).format(Date(ev.createdAtMs)),
                            color = PokerColors.TextMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun PlayersTabContent(
    lobby: TournamentLobbyResponse,
    query: String,
    onQueryChange: (String) -> Unit,
    isDirector: Boolean,
    busy: Boolean,
    nf: NumberFormat,
    onApprove: (Long) -> Unit,
    onReject: (Long) -> Unit,
    onRemove: (TournamentStanding) -> Unit,
    onApproveClubMember: (Long) -> Unit = {},
) {
    val q = query.trim().lowercase(Locale.US)
    val tableNums = remember(lobby.tables) { lobby.tables.associate { it.tableId to it.tableNumber } }
    val filtered = remember(lobby.standings, q) {
        lobby.standings
            .filter { q.isEmpty() || it.displayName.lowercase(Locale.US).contains(q) }
            .sortedWith(
                compareBy<TournamentStanding> {
                    when (it.status) {
                        TournamentEntryStatus.PENDING -> 0
                        TournamentEntryStatus.SEATED -> 1
                        TournamentEntryStatus.REGISTERED -> 2
                        TournamentEntryStatus.FINISHED -> 3
                        TournamentEntryStatus.ELIMINATED -> 4
                        TournamentEntryStatus.REMOVED -> 5
                    }
                }
                    .thenBy { it.finishRank ?: Int.MAX_VALUE }
                    .thenByDescending { it.stackChips },
            )
    }
    val hasBounty = lobby.config.bountyMode != BountyMode.NONE

    val pendingRows = remember(filtered) { filtered.filter { it.status == TournamentEntryStatus.PENDING } }
    val otherRows = remember(filtered) { filtered.filter { it.status != TournamentEntryStatus.PENDING } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search players…", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = PokerColors.TextMuted, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = pokerOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (filtered.isEmpty()) {
            item {
                Text("No players match your filter.", color = PokerColors.TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
            }
        } else {
            if (pendingRows.isNotEmpty()) {
                item(key = "hdr_pending") {
                    Text(
                        text = "PENDING APPROVAL (${pendingRows.size})",
                        color = PokerColors.SignalFair,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(pendingRows, key = { it.userId }) { p ->
                    TournamentPlayerRowCard(
                        p = p,
                        lobby = lobby,
                        tableNums = tableNums,
                        hasBounty = hasBounty,
                        isDirector = isDirector,
                        busy = busy,
                        nf = nf,
                        onApprove = onApprove,
                        onReject = onReject,
                        onRemove = onRemove,
                        onApproveClubMember = onApproveClubMember,
                    )
                }
            }
            if (otherRows.isNotEmpty()) {
                if (pendingRows.isNotEmpty()) {
                    item(key = "hdr_players") {
                        Text(
                            text = "PLAYERS (${otherRows.size})",
                            color = PokerColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                items(otherRows, key = { it.userId }) { p ->
                    TournamentPlayerRowCard(
                        p = p,
                        lobby = lobby,
                        tableNums = tableNums,
                        hasBounty = hasBounty,
                        isDirector = isDirector,
                        busy = busy,
                        nf = nf,
                        onApprove = onApprove,
                        onReject = onReject,
                        onRemove = onRemove,
                        onApproveClubMember = onApproveClubMember,
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun TournamentPlayerRowCard(
    p: TournamentStanding,
    lobby: TournamentLobbyResponse,
    tableNums: Map<Long, Int>,
    hasBounty: Boolean,
    isDirector: Boolean,
    busy: Boolean,
    nf: NumberFormat,
    onApprove: (Long) -> Unit,
    onReject: (Long) -> Unit,
    onRemove: (TournamentStanding) -> Unit,
    onApproveClubMember: (Long) -> Unit,
) {
    PokerSurfaceCard(
        accentBorder = p.status == TournamentEntryStatus.PENDING,
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = p.finishRank?.let { "#$it" } ?: "•",
                        color = if (p.finishRank in 1..3) PokerColors.Gold else PokerColors.TextMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Column {
                        Text(
                            text = p.displayName,
                            color = PokerColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = buildList {
                            p.tableId?.let { tid -> add("T${tableNums[tid] ?: tid}") }
                            if (p.entryCount > 1) add("${p.entryCount}x")
                            if (p.rebuyCount > 0) add("${p.rebuyCount}R")
                            if (hasBounty && (p.currentBountyChips > 0L || p.bountiesWonChips > 0L)) {
                                add("Bounty ${formatCompactNumber(p.currentBountyChips)} • Won ${formatCompactNumber(p.bountiesWonChips)}")
                            }
                        }.joinToString(" • ")
                        if (sub.isNotEmpty()) {
                            Text(sub, color = PokerColors.TextMuted, fontSize = 11.sp)
                        }
                        if (isDirector && p.clubMembershipStatus == "none") {
                            FormatPill("Guest", PokerColors.Gold)
                        } else if (isDirector && p.clubMembershipStatus == "pending") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FormatPill("Club Req", PokerColors.SignalFair)
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = { onApproveClubMember(p.userId) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                    border = BorderStroke(1.dp, PokerColors.SignalGood),
                                    modifier = Modifier.height(24.dp),
                                ) {
                                    Text("Approve Club", color = PokerColors.SignalGood, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (p.status == TournamentEntryStatus.SEATED || p.status == TournamentEntryStatus.REGISTERED) {
                        Text(
                            text = formatCompactNumber(p.stackChips),
                            color = PokerColors.Gold,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (lobby.currentBlinds.bigBlind > 0L && p.stackChips > 0L) {
                            Text(
                                text = formatStackInBigBlinds(p.stackChips, lobby.currentBlinds.bigBlind),
                                color = PokerColors.TextMuted,
                                fontSize = 10.5.sp,
                            )
                        }
                    } else {
                        val badgeColor = when (p.status) {
                            TournamentEntryStatus.PENDING -> PokerColors.SignalFair
                            TournamentEntryStatus.FINISHED -> PokerColors.SignalGood
                            else -> PokerColors.SignalPoor
                        }
                        Text(
                            text = p.status.label.uppercase(Locale.US),
                            color = badgeColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (p.payoutChips > 0L) {
                            Text("+${nf.format(p.payoutChips)}", color = PokerColors.SignalGood, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (isDirector && !lobby.status.isTerminal &&
                p.status in listOf(TournamentEntryStatus.PENDING, TournamentEntryStatus.REGISTERED, TournamentEntryStatus.SEATED)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (p.status == TournamentEntryStatus.PENDING) {
                        OutlinedButton(
                            enabled = !busy,
                            onClick = { onApprove(p.userId) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            border = BorderStroke(1.dp, PokerColors.SignalGood),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = PokerColors.SignalGood, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Approve", color = PokerColors.SignalGood, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            enabled = !busy,
                            onClick = { onReject(p.userId) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            border = BorderStroke(1.dp, PokerColors.CrimsonFold),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = PokerColors.SignalPoor, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Reject", color = PokerColors.SignalPoor, fontSize = 11.sp)
                        }
                    } else {
                        TextButton(
                            enabled = !busy,
                            onClick = { onRemove(p) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp),
                        ) {
                            Text("Remove", color = PokerColors.SignalPoor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TablesTabContent(
    lobby: TournamentLobbyResponse,
    nf: NumberFormat,
    onSpectate: (TournamentActiveTable) -> Unit,
    onHandHistory: (TournamentActiveTable) -> Unit,
) {
    val ordered = remember(lobby.tables) {
        lobby.tables.sortedWith(
            compareBy<TournamentActiveTable> { if (it.status == TournamentTableStatus.ACTIVE) 0 else 1 }
                .thenByDescending { it.isFinalTable }
                .thenBy { it.tableNumber },
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (ordered.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Tables will appear once the tournament starts.",
                        color = PokerColors.TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(ordered, key = { it.tableId }) { tbl ->
                val isActive = tbl.status == TournamentTableStatus.ACTIVE
                PokerSurfaceCard(
                    accentBorder = tbl.isFinalTable && isActive,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    text = if (tbl.isFinalTable) "Final Table" else "Table ${tbl.tableNumber}",
                                    color = if (tbl.isFinalTable) PokerColors.Gold else PokerColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                FormatPill(
                                    text = tbl.status.label.uppercase(Locale.US),
                                    color = if (isActive) PokerColors.SignalGood else PokerColors.TextMuted,
                                )
                            }
                            Text(
                                text = "${tbl.seatedCount}/${lobby.config.tableSize} seated",
                                color = PokerColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Hand #${tbl.handNumber}", color = PokerColors.TextMuted, fontSize = 11.5.sp)
                            Text(
                                text = "Min ${formatCompactNumber(tbl.minStack)} • Avg ${formatCompactNumber(tbl.avgStack)} • Max ${formatCompactNumber(tbl.maxStack)}",
                                color = PokerColors.TextMuted,
                                fontSize = 11.sp,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isActive) {
                                Button(
                                    onClick = { onSpectate(tbl) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction, contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(34.dp),
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Spectate", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = { onHandHistory(tbl) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = PokerColors.Gold, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Hand History", color = PokerColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun BlindsTabContent(lobby: TournamentLobbyResponse) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(lobby.blindLevels.size) { idx ->
            val lvl = lobby.blindLevels[idx]
            val isCurrent = idx == lobby.currentLevelIdx && lobby.status.isLive
            Surface(
                color = when {
                    isCurrent -> PokerColors.Gold.copy(alpha = 0.16f)
                    lvl.isBreak -> PokerColors.SignalFair.copy(alpha = 0.08f)
                    else -> PokerColors.SurfaceDark
                },
                shape = RoundedCornerShape(10.dp),
                border = if (isCurrent) BorderStroke(1.dp, PokerColors.Gold) else null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (lvl.isBreak) {
                        Text("BREAK", color = PokerColors.SignalFair, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "L${lvl.level}",
                                color = if (isCurrent) PokerColors.Gold else PokerColors.TextMuted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                text = formatBlindsSummary(lvl.smallBlind, lvl.bigBlind, lvl.ante, lvl.bigBlindAnte),
                                color = PokerColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Medium,
                            )
                        }
                    }
                    Text(
                        text = "${lvl.durationSecs / 60}m",
                        color = if (isCurrent) PokerColors.Gold else PokerColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun PayoutsTabContent(
    lobby: TournamentLobbyResponse,
    results: TournamentResultsResponse?,
    nf: NumberFormat,
    onShareText: (TournamentResultsResponse) -> Unit,
    onSharePng: (TournamentResultsResponse) -> Unit,
    onExportCsv: (TournamentResultsResponse) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (results != null && lobby.status == TournamentStatus.FINISHED) {
            val sortedRankings = results.rankings.sortedWith(
                compareBy<com.example.clubpoker.data.TournamentRankingRow> { it.finishRank ?: Int.MAX_VALUE }
                    .thenByDescending { it.payoutChips }
                    .thenBy { it.displayName.lowercase(Locale.US) },
            )
            val remainingRows = sortedRankings.drop(10)

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Results & Export",
                        color = PokerColors.TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        color = PokerColors.SurfaceElevated,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onShareText(results) },
                    ) {
                        Text(
                            text = "Text",
                            color = PokerColors.Gold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        color = PokerColors.SurfaceElevated,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onExportCsv(results) },
                    ) {
                        Text(
                            text = "CSV",
                            color = PokerColors.Gold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        color = PokerColors.Gold,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSharePng(results) },
                    ) {
                        Text(
                            text = "PNG",
                            color = Color(0xFF1A1304),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            item {
                TournamentScorecardCard(
                    results = results,
                    sortedRankings = sortedRankings,
                    nf = nf,
                )
            }

            if (remainingRows.isNotEmpty()) {
                item {
                    Text(
                        text = "FULL STANDINGS",
                        color = PokerColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                    )
                }
                items(remainingRows, key = { it.userId }) { row ->
                    Surface(
                        color = PokerColors.SurfaceDark,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "#${row.finishRank ?: "—"}",
                                    fontSize = 12.5.sp,
                                    color = PokerColors.TextMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Column {
                                    Text(
                                        text = row.displayName,
                                        color = PokerColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (row.knockouts > 0 || row.entryCount > 1) {
                                        Text(
                                            text = listOfNotNull(
                                                if (row.knockouts > 0) "${row.knockouts} KO" else null,
                                                if (row.entryCount > 1) "${row.entryCount} entries" else null,
                                            ).joinToString(" • "),
                                            color = PokerColors.TextMuted,
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (row.payoutChips > 0L) nf.format(row.payoutChips) else "—",
                                    color = if (row.payoutChips > 0L) PokerColors.SignalGood else PokerColors.TextMuted,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                if (row.bountiesWonChips > 0L) {
                                    Text(
                                        text = "+${nf.format(row.bountiesWonChips)} bounty",
                                        color = PokerColors.Gold,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "VIRTUAL CHIP PRIZE SPLIT (${lobby.config.payoutScheme.label})",
                    color = PokerColors.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
            }
            if (lobby.payouts.isEmpty()) {
                item {
                    PokerSurfaceCard {
                        Text(
                            "Prize split will populate as players register.",
                            color = PokerColors.TextMuted,
                            fontSize = 13.sp,
                        )
                    }
                }
            } else {
                items(lobby.payouts.size) { idx ->
                    val prize = lobby.payouts[idx]
                    val pct = if (lobby.prizePoolChips > 0L) (prize * 100.0 / lobby.prizePoolChips) else 0.0
                    Surface(
                        color = PokerColors.SurfaceDark,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Place #${idx + 1}",
                                color = if (idx < 3) PokerColors.Gold else PokerColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${nf.format(prize)} chips (${String.format(Locale.US, "%.1f%%", pct)})",
                                color = PokerColors.SignalGood,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
        item {
            Text(
                text = "Virtual play chips only • No cash value",
                color = PokerColors.TextMuted,
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun FormatPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
    ) {
        Text(text, color = color, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = PokerColors.TextMuted, fontSize = 12.5.sp)
        Text(value, color = PokerColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TournamentScorecardCard(
    results: TournamentResultsResponse,
    sortedRankings: List<com.example.clubpoker.data.TournamentRankingRow>,
    nf: NumberFormat,
) {
    val displayed = sortedRankings.take(10)
    val showBounties = results.bountyPoolChips > 0L
    val clubPool = results.clubPoolChips ?: 0L

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tourney_results_card")
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0E261C), Color(0xFF08150F)),
                ),
            )
            .border(1.5.dp, PokerColors.Gold.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(PokerColors.FeltCenter)
                        .border(1.dp, PokerColors.Gold.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("🏆", fontSize = 16.sp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = results.name,
                        color = PokerColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Tournament Results Scorecard",
                        color = PokerColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Surface(
                    color = PokerColors.Gold.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = results.status.label.uppercase(Locale.US),
                        color = PokerColors.Gold,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.24f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ScorecardStatCell("Entries", "${results.totalEntries}", PokerColors.TextPrimary)
                ScorecardStatCell("Prize Pool", nf.format(results.prizePoolChips), PokerColors.Gold)
                if (showBounties) {
                    ScorecardStatCell("Bounties", nf.format(results.bountyPoolChips), PokerColors.TextPrimary)
                }
                if (results.isDirector && clubPool > 0L) {
                    ScorecardStatCell("Club Pool", nf.format(clubPool), PokerColors.SignalGood)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.20f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#",
                        color = PokerColors.Gold,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(30.dp),
                    )
                    Text(
                        text = "Player",
                        color = PokerColors.Gold,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (showBounties) {
                        Text(
                            text = "KO",
                            color = PokerColors.Gold,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(56.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                    Text(
                        text = "Prize",
                        color = PokerColors.Gold,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(72.dp),
                        textAlign = TextAlign.End,
                    )
                }

                displayed.forEachIndexed { idx, row ->
                    val rankColor = when (row.finishRank) {
                        1 -> PokerColors.Gold
                        2 -> Color(0xFFC7D1DB)
                        3 -> Color(0xFFCC8040)
                        else -> PokerColors.TextMuted
                    }
                    val subMeta = listOfNotNull(
                        if (row.knockouts > 0) "${row.knockouts} KO" else null,
                        if (row.entryCount > 1) "${row.entryCount} entries" else null,
                    ).joinToString(" • ")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = row.finishRank?.let { "#$it" } ?: "—",
                            color = rankColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(30.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.displayName,
                                color = PokerColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (subMeta.isNotEmpty()) {
                                Text(
                                    text = subMeta,
                                    color = PokerColors.TextMuted,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                        if (showBounties) {
                            Text(
                                text = if (row.bountiesWonChips > 0L) nf.format(row.bountiesWonChips) else "—",
                                color = if (row.bountiesWonChips > 0L) PokerColors.SignalFair else PokerColors.TextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.width(56.dp),
                                textAlign = TextAlign.End,
                            )
                        }
                        Text(
                            text = if (row.payoutChips > 0L) nf.format(row.payoutChips) else "—",
                            color = if (row.payoutChips > 0L) PokerColors.SignalGood else PokerColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(72.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                    if (idx < displayed.lastIndex) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (sortedRankings.size > displayed.size) {
                        "Top ${displayed.size} of ${sortedRankings.size} • Play Chips"
                    } else {
                        "Play Chips • Virtual Prize Pool"
                    },
                    color = PokerColors.TextMuted,
                    fontSize = 10.5.sp,
                )
                Text(
                    text = "Ace Kicker",
                    color = PokerColors.Gold.copy(alpha = 0.85f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ScorecardStatCell(
    label: String,
    value: String,
    valueColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, color = PokerColors.TextMuted, fontSize = 10.sp)
        Text(
            text = value,
            color = valueColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

private fun renderTournamentScorecardPng(results: TournamentResultsResponse): ByteArray {
    val nf = NumberFormat.getIntegerInstance(Locale.US)
    val rows = results.rankings.take(15)
    val width = 1080
    val pad = 54f
    val rowHeight = 78f
    val headerHeight = 250f
    val footerHeight = 72f
    val totalHeight = (headerHeight + rows.size * rowHeight + footerHeight + pad).toInt().coerceAtLeast(480)

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawRect(0f, 0f, width.toFloat(), totalHeight.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0A1F17.toInt() })
    canvas.drawRoundRect(
        RectF(18f, 18f, width - 18f, totalHeight - 18f),
        32f,
        32f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66D4AF37
            style = Paint.Style.STROKE
            strokeWidth = 3f
        },
    )

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF3F6F4.toInt()
        textSize = 42f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD4AF37.toInt()
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9EB3A9.toInt()
        textSize = 22f
    }
    canvas.drawText(results.name.take(30), pad, 92f, titlePaint)
    val sub = "${results.totalEntries} entries • Virtual Prize Pool ${nf.format(results.prizePoolChips)}" +
        if (results.isDirector && (results.clubPoolChips ?: 0L) > 0L) " • Club Pool ${nf.format(results.clubPoolChips ?: 0L)}" else ""
    canvas.drawText(sub, pad, 134f, goldPaint)

    val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF214A3B.toInt(); strokeWidth = 2f }
    canvas.drawText("Rank", pad, 198f, goldPaint)
    canvas.drawText("Player", pad + 120f, 198f, goldPaint)
    val rightGold = Paint(goldPaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText("Chip Prize", width - pad, 198f, rightGold)
    canvas.drawLine(pad, 214f, width - pad, 214f, divider)

    val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF3F6F4.toInt()
        textSize = 28f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val prizePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF34D399.toInt()
        textSize = 28f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }

    var y = 262f
    rows.forEachIndexed { idx, row: TournamentRankingRow ->
        canvas.drawText("#${row.finishRank ?: (idx + 1)}", pad, y, goldPaint)
        canvas.drawText(row.displayName.take(24), pad + 120f, y, namePaint)
        val prizeTxt = buildString {
            append(nf.format(row.payoutChips))
            if (row.bountiesWonChips > 0L) append(" (+${nf.format(row.bountiesWonChips)})")
        }
        canvas.drawText(prizeTxt, width - pad, y, prizePaint)
        if (idx < rows.lastIndex) canvas.drawLine(pad, y + 26f, width - pad, y + 26f, divider)
        y += rowHeight
    }

    val footerY = totalHeight - 36f
    canvas.drawText("Ace Kicker", pad, footerY, mutedPaint)
    val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText("Virtual Play Chips • No Cash Value", width - pad, footerY, rightMuted)

    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    bitmap.recycle()
    return out.toByteArray()
}
