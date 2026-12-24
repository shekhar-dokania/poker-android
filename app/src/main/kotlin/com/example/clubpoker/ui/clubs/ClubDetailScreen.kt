package com.example.clubpoker.ui.clubs

import com.example.clubpoker.data.userFriendlyMessage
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale
import com.example.clubpoker.data.ClubGameSchedule
import com.example.clubpoker.data.ClubInviteResponse
import com.example.clubpoker.data.ClubLeaderboardEntry
import com.example.clubpoker.data.ClubLeaderboardResponse
import com.example.clubpoker.data.ClubLeaderboardWindow
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.ClubTableListFilter
import com.example.clubpoker.data.ClubTableSummary
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.TournamentListResponse
import com.example.clubpoker.data.TournamentStatus
import com.example.clubpoker.data.TournamentSummary
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.formatBlindsSummary
import com.example.clubpoker.data.formatCompactNumber
import com.example.clubpoker.data.formatReadableVariantName
import com.example.clubpoker.data.formatTournamentFormatBadges
import com.example.clubpoker.data.formatTournamentVariantLabel
import com.example.clubpoker.data.groupAndFilterClubTables
import com.example.clubpoker.data.isSameLocalCalendarDay
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.ui.theme.PokerColors
import java.text.SimpleDateFormat
import java.util.Date
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubDetailScreen(
    api: PokerApiClient,
    session: UserSession,
    club: ClubSummary,
    initialOpenMembers: Boolean = false,
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
    onOpenTable: (tableId: Long, tableName: String) -> Unit,
    onOpenTableLedger: (tableIdOrCode: String, tableName: String) -> Unit,
    onOpenHandHistory: (tableIdOrCode: String, tableName: String) -> Unit,
    onOpenCombinedLedger: (clubId: Long, clubName: String, tableIds: List<Long>) -> Unit,
    onOpenTournament: (clubId: Long, clubName: String, tournamentId: Long, isAdminOrManager: Boolean) -> Unit = { _, _, _, _ -> },
    onClubDeleted: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val cachedTables = remember(session.userId, session.serverUrl, club.clubId) {
        ScreenDataCache.getClubTables(session.serverUrl, session.userId, club.clubId)
    }
    val cachedSettings = remember(session.userId, session.serverUrl, club.clubId) {
        ScreenDataCache.getClubSettings(session.serverUrl, session.userId, club.clubId)
    }
    val cachedTournaments = remember(session.userId, session.serverUrl, club.clubId) {
        ScreenDataCache.getClubTournaments(session.serverUrl, session.userId, club.clubId)
    }
    var clubTables by remember(session.userId, session.serverUrl, club.clubId) {
        mutableStateOf(cachedTables.orEmpty())
    }
    var clubSchedules by remember(session.userId, session.serverUrl, club.clubId) {
        mutableStateOf<List<ClubGameSchedule>>(emptyList())
    }
    var busyScheduleIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCreateScheduleSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ClubGameSchedule?>(null) }
    var creatingSchedule by remember { mutableStateOf(false) }
    var scheduleSubmitError by remember { mutableStateOf<String?>(null) }
    var launchPrefillSchedule by remember { mutableStateOf<ClubGameSchedule?>(null) }
    var tournamentList by remember(session.userId, session.serverUrl, club.clubId) {
        mutableStateOf(cachedTournaments)
    }
    var tournamentsLoading by remember(session.userId, session.serverUrl, club.clubId) {
        mutableStateOf(cachedTournaments == null)
    }
    var tournamentsPullRefreshing by remember { mutableStateOf(false) }
    var showCreateTournamentSheet by remember { mutableStateOf(false) }
    var selectedClubTab by remember { mutableStateOf(0) } // 0 = Tables, 1 = Members, 2 = Ranks, 3 = Tournaments
    var pendingMembersCount by remember { mutableStateOf(0) }
    var listFilter by remember { mutableStateOf(ClubTableListFilter.ALL) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedTableIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var activeQuickPreset by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var tablesPullRefreshing by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showLaunchSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showDeleteClubDialog by remember { mutableStateOf(false) }
    var showLeaveClubDialog by remember { mutableStateOf(false) }
    var clubSettings by remember(session.userId, session.serverUrl, club.clubId) {
        mutableStateOf(cachedSettings ?: com.example.clubpoker.data.ClubSettings(clubId = club.clubId))
    }
    var clubSettingsLoaded by remember(session.userId, session.serverUrl, club.clubId) {
        mutableStateOf(cachedSettings != null)
    }
    var clubName by remember(club.clubId, club.name) {
        mutableStateOf(cachedSettings?.name?.trim()?.takeIf { it.isNotEmpty() } ?: club.name)
    }
    var inviteData by remember { mutableStateOf<ClubInviteResponse?>(null) }
    var terminateTarget by remember { mutableStateOf<ClubTableSummary?>(null) }
    var terminating by remember { mutableStateOf(false) }

    val liveCount = remember(clubTables) { clubTables.count { it.isLive } }
    val endedCount = remember(clubTables) { clubTables.count { !it.isLive } }
    val groupedSections = remember(clubTables, listFilter) {
        groupAndFilterClubTables(clubTables, listFilter, "")
    }
    val canCombineLedger = club.isAdminOrManager || clubSettings.showLedgerToAll
    val todayTableIds = remember(clubTables) {
        val now = System.currentTimeMillis()
        clubTables.filter { it.isLive || isSameLocalCalendarDay(it.createdAtMs, now) }.map { it.tableId }.toSet()
    }
    val last7dTableIds = remember(clubTables) {
        val cutoff = System.currentTimeMillis() - 7L * 86_400_000L
        clubTables.filter { it.isLive || (it.terminatedAtMs ?: it.createdAtMs) >= cutoff }.map { it.tableId }.toSet()
    }
    val last30dTableIds = remember(clubTables) {
        val cutoff = System.currentTimeMillis() - 30L * 86_400_000L
        clubTables.filter { it.isLive || (it.terminatedAtMs ?: it.createdAtMs) >= cutoff }.map { it.tableId }.toSet()
    }
    val allTableIds = remember(clubTables) {
        clubTables.map { it.tableId }.toSet()
    }
    val todayTableNames = remember(clubTables) {
        val now = System.currentTimeMillis()
        clubTables.filter { isSameLocalCalendarDay(it.createdAtMs, now) }.map { it.tableName }
    }
    val selectedBuyInTotal = remember(clubTables, selectedTableIds) {
        clubTables.filter { it.tableId in selectedTableIds }.sumOf { it.totalBuyIn }
    }

    fun refreshClubTables(userPull: Boolean = false) {
        scope.launch {
            refreshing = true
            if (userPull) tablesPullRefreshing = true
            errorMessage = null
            coroutineScope {
                val tablesDef = async { api.listClubTables(session.serverUrl, session.accessToken, club.clubId) }
                val settingsDef = async { api.getClubSettings(session.serverUrl, session.accessToken, club.clubId) }
                val schedulesDef = async { api.getClubSchedules(session.serverUrl, session.accessToken, club.clubId) }
                val tablesRes = tablesDef.await()
                val settingsRes = settingsDef.await()
                val schedulesRes = schedulesDef.await()

                tablesRes
                    .onSuccess { list ->
                        clubTables = list
                        ScreenDataCache.putClubTables(session.serverUrl, session.userId, club.clubId, list)
                        val validIds = list.map { it.tableId }.toSet()
                        selectedTableIds = selectedTableIds.intersect(validIds)
                    }
                    .onFailure { errorMessage = it.userFriendlyMessage("Failed to load club tables") }
                settingsRes.onSuccess { loaded ->
                    clubSettings = loaded
                    clubSettingsLoaded = true
                    ScreenDataCache.putClubSettings(session.serverUrl, session.userId, club.clubId, loaded)
                    loaded.name?.trim()?.takeIf { it.isNotEmpty() }?.let { clubName = it }
                }
                schedulesRes.onSuccess { list ->
                    clubSchedules = list
                }
            }
            refreshing = false
            tablesPullRefreshing = false
        }
    }

    fun refreshClubTournaments(userPull: Boolean = false) {
        if (!remoteConfig.tournaments.enabled) return
        scope.launch {
            tournamentsLoading = true
            if (userPull) tournamentsPullRefreshing = true
            api.listClubTournaments(session.serverUrl, session.accessToken, club.clubId)
                .onSuccess {
                    tournamentList = it
                    ScreenDataCache.putClubTournaments(session.serverUrl, session.userId, club.clubId, it)
                }
                .onFailure { err ->
                    if (selectedClubTab == 3) {
                        errorMessage = err.userFriendlyMessage("Failed to load tournaments")
                    }
                }
            tournamentsLoading = false
            tournamentsPullRefreshing = false
        }
    }

    LaunchedEffect(club.clubId, session.accessToken, session.serverUrl) {
        refreshClubTables()
        if (remoteConfig.tournaments.enabled) {
            refreshClubTournaments()
        }
    }

    LaunchedEffect(remoteConfig.tournaments.enabled, selectedClubTab) {
        if (remoteConfig.tournaments.enabled && selectedClubTab == 3) {
            refreshClubTournaments()
        } else if (!remoteConfig.tournaments.enabled && selectedClubTab == 3) {
            selectedClubTab = 0
        }
    }

    LaunchedEffect(initialOpenMembers, club.clubId) {
        if (initialOpenMembers && club.isAdminOrManager) {
            selectedClubTab = 1
        }
    }

    fun requestClubInvite() {
        scope.launch {
            errorMessage = null
            api.createClubInvite(session.serverUrl, session.accessToken, club.clubId)
                .onSuccess { inv -> inviteData = inv }
                .onFailure { err -> errorMessage = err.userFriendlyMessage("Failed to create invite") }
        }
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
                    val clubInitial = clubName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(PokerColors.FeltCenter)
                                .border(1.dp, PokerColors.Gold.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = clubInitial,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PokerColors.Gold,
                            )
                        }
                        Column {
                            Text(
                                text = clubName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = club.role.ifBlank { "Member" },
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.Gold,
                            )
                        }
                    }
                },
                actions = {
                    if (club.isAdminOrManager && club.isActive) {
                        IconButton(onClick = { requestClubInvite() }) {
                            Icon(Icons.Default.Share, contentDescription = "Invite Members", tint = PokerColors.Gold)
                        }
                    }
                    if (club.isOwner && club.isActive) {
                        IconButton(onClick = { showSettingsSheet = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Club Settings", tint = PokerColors.Gold)
                        }
                        IconButton(onClick = { showDeleteClubDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Club", tint = PokerColors.CrimsonFold)
                        }
                    } else if (!club.isOwner) {
                        IconButton(onClick = { showLeaveClubDialog = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Leave Club",
                                tint = PokerColors.CrimsonFold,
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (selectedClubTab == 0 && selectionMode) {
                val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
                Surface(
                    color = PokerColors.SurfaceDark,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        HorizontalDivider(color = PokerColors.Gold.copy(alpha = 0.35f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${selectedTableIds.size} table${if (selectedTableIds.size == 1) "" else "s"} selected",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PokerColors.TextPrimary,
                                    )
                                    if (selectedTableIds.isNotEmpty()) {
                                        Text(
                                            text = "Clear",
                                            color = PokerColors.Gold,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    selectedTableIds = emptySet()
                                                    activeQuickPreset = null
                                                }
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = if (selectedTableIds.isEmpty()) {
                                        "Tap tables above to combine"
                                    } else {
                                        "Total buy-in ${nf.format(selectedBuyInTotal)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PokerColors.TextMuted,
                                )
                            }
                            Button(
                                enabled = selectedTableIds.isNotEmpty(),
                                onClick = {
                                    val ordered = clubTables
                                        .filter { it.tableId in selectedTableIds }
                                        .map { it.tableId }
                                    selectionMode = false
                                    selectedTableIds = emptySet()
                                    activeQuickPreset = null
                                    onOpenCombinedLedger(club.clubId, clubName, ordered)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PokerColors.Gold,
                                    contentColor = Color(0xFF1A1304),
                                ),
                            ) {
                                Text("Generate Ledger", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // 3-Tab Club Workspace Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PokerColors.SurfaceDark),
                contentAlignment = Alignment.Center,
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
            ) {
                ClubWorkspaceTab(
                    title = "Tables",
                    badge = liveCount.takeIf { it > 0 }?.toString(),
                    badgeColor = PokerColors.EmeraldAction,
                    selected = selectedClubTab == 0,
                    onClick = { selectedClubTab = 0 },
                    modifier = Modifier.weight(1f),
                )
                if (club.isActive && remoteConfig.tournaments.enabled) {
                    val liveTournCount = tournamentList?.live?.size ?: 0
                    ClubWorkspaceTab(
                        title = "Tournaments",
                        badge = liveTournCount.takeIf { it > 0 }?.toString(),
                        badgeColor = PokerColors.Gold,
                        selected = selectedClubTab == 3,
                        onClick = { selectedClubTab = 3 },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (club.isActive) {
                    ClubWorkspaceTab(
                        title = "Ranks",
                        badge = null,
                        badgeColor = PokerColors.Gold,
                        selected = selectedClubTab == 2,
                        onClick = { selectedClubTab = 2 },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (club.isActive && (club.isAdminOrManager || clubSettings.showMembersToAll)) {
                    ClubWorkspaceTab(
                        title = "Members",
                        badge = pendingMembersCount.takeIf { club.isAdminOrManager && it > 0 }?.toString(),
                        badgeColor = PokerColors.CrimsonFold,
                        selected = selectedClubTab == 1,
                        onClick = { selectedClubTab = 1 },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            }
            HorizontalDivider(color = PokerColors.SurfaceElevated)

            if (statusNotice != null || errorMessage != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    com.example.clubpoker.ui.common.TopMessageBanner(
                        message = statusNotice,
                        tone = com.example.clubpoker.ui.common.TopBannerTone.SUCCESS,
                        maxWidth = 720.dp,
                        onDismiss = { statusNotice = null },
                    )
                    com.example.clubpoker.ui.common.TopMessageBanner(
                        message = errorMessage,
                        tone = com.example.clubpoker.ui.common.TopBannerTone.ERROR,
                        maxWidth = 720.dp,
                        actionLabel = "Retry",
                        onAction = { refreshClubTables() },
                        onDismiss = { errorMessage = null },
                    )
                }
            }

            if (selectedClubTab == 3 && club.isActive && remoteConfig.tournaments.enabled) {
                ClubTournamentsTabContent(
                    api = api,
                    session = session,
                    club = club,
                    tournamentList = tournamentList,
                    loading = tournamentsLoading,
                    pullRefreshing = tournamentsPullRefreshing,
                    onRefresh = { refreshClubTournaments(userPull = true) },
                    onHostTournament = { showCreateTournamentSheet = true },
                    onOpenTournament = { tId ->
                        onOpenTournament(club.clubId, clubName, tId, club.isAdminOrManager)
                    },
                    onActionError = { msg -> errorMessage = msg },
                    onActionSuccess = { msg ->
                        statusNotice = msg
                        refreshClubTournaments()
                    },
                )
            } else if (selectedClubTab == 2 && club.isActive) {
                ClubLeaderboardContent(
                    api = api,
                    session = session,
                    clubId = club.clubId,
                )
            } else if (selectedClubTab == 1 && club.isActive && (club.isAdminOrManager || clubSettings.showMembersToAll)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (club.isAdminOrManager) "Club Roster & Requests" else "Club Members",
                            style = MaterialTheme.typography.labelLarge,
                            color = PokerColors.TextMuted,
                        )
                        if (club.isAdminOrManager) {
                            Button(
                                onClick = { requestClubInvite() },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PokerColors.Gold,
                                    contentColor = PokerColors.DeepBg,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Invite Members", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    ClubMembersSheet(
                        api = api,
                        session = session,
                        club = club,
                        embedded = true,
                        onPendingCountChanged = { pendingMembersCount = it },
                        onDismiss = {},
                    )
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = tablesPullRefreshing,
                    onRefresh = { refreshClubTables(userPull = true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { Spacer(modifier = Modifier.height(4.dp)) }

                    val canHost = club.isActive && (club.isAdminOrManager || clubSettings.allowMembersToHost)
                    val showCombineAction = club.isActive && canCombineLedger && clubTables.isNotEmpty()
                    if (!selectionMode && (canHost || showCombineAction)) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (canHost) {
                                    Button(
                                        onClick = { showLaunchSheet = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PokerColors.Gold,
                                            contentColor = Color(0xFF1A1304),
                                        ),
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (showCombineAction) "Launch Table" else "Launch Club Table",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                if (showCombineAction) {
                                    OutlinedButton(
                                        onClick = {
                                            selectionMode = true
                                            selectedTableIds = emptySet()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.55f)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = PokerColors.SurfaceDark,
                                            contentColor = PokerColors.Gold,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ReceiptLong,
                                            contentDescription = null,
                                            tint = PokerColors.Gold,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Combine Ledger",
                                            color = PokerColors.Gold,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!selectionMode && club.isActive && (clubSchedules.isNotEmpty() || club.isAdminOrManager)) {
                        item(key = "upcoming_games_section") {
                            UpcomingGamesSection(
                                schedules = clubSchedules,
                                canManage = club.isAdminOrManager,
                                busyScheduleIds = busyScheduleIds,
                                onScheduleGame = {
                                    editingSchedule = null
                                    scheduleSubmitError = null
                                    showCreateScheduleSheet = true
                                },
                                onEdit = { schedule ->
                                    editingSchedule = schedule
                                    scheduleSubmitError = null
                                    showCreateScheduleSheet = true
                                },
                                onLaunchTable = { schedule ->
                                    launchPrefillSchedule = schedule
                                    showLaunchSheet = true
                                },
                                onRsvp = { scheduleId, rsvpStatus ->
                                    if (scheduleId in busyScheduleIds) return@UpcomingGamesSection
                                    val previous = clubSchedules
                                    // Optimistic update for instant feedback
                                    clubSchedules = clubSchedules.map { item ->
                                        if (item.id != scheduleId) item else {
                                            val old = item.viewerRsvp
                                            item.copy(
                                                viewerRsvp = rsvpStatus,
                                                inCount = (item.inCount - (if (old == "in") 1L else 0L) + (if (rsvpStatus == "in") 1L else 0L)).coerceAtLeast(0L),
                                                maybeCount = (item.maybeCount - (if (old == "maybe") 1L else 0L) + (if (rsvpStatus == "maybe") 1L else 0L)).coerceAtLeast(0L),
                                                outCount = (item.outCount - (if (old == "out") 1L else 0L) + (if (rsvpStatus == "out") 1L else 0L)).coerceAtLeast(0L),
                                            )
                                        }
                                    }
                                    busyScheduleIds = busyScheduleIds + scheduleId
                                    scope.launch {
                                        api.rsvpClubSchedule(
                                            serverUrl = session.serverUrl,
                                            token = session.accessToken,
                                            clubId = club.clubId,
                                            scheduleId = scheduleId,
                                            status = rsvpStatus,
                                        ).onSuccess { updated ->
                                            clubSchedules = clubSchedules.map { if (it.id == updated.id) updated else it }
                                        }.onFailure { err ->
                                            clubSchedules = previous
                                            errorMessage = err.userFriendlyMessage("Failed to update RSVP")
                                        }
                                        busyScheduleIds = busyScheduleIds - scheduleId
                                    }
                                },
                                onCancel = { scheduleId ->
                                    if (scheduleId in busyScheduleIds) return@UpcomingGamesSection
                                    busyScheduleIds = busyScheduleIds + scheduleId
                                    scope.launch {
                                        api.deleteClubSchedule(
                                            serverUrl = session.serverUrl,
                                            token = session.accessToken,
                                            clubId = club.clubId,
                                            scheduleId = scheduleId,
                                        ).onSuccess {
                                            clubSchedules = clubSchedules.filterNot { it.id == scheduleId }
                                        }.onFailure { err ->
                                            errorMessage = err.userFriendlyMessage("Failed to cancel scheduled game")
                                        }
                                        busyScheduleIds = busyScheduleIds - scheduleId
                                    }
                                },
                            )
                        }
                    }

                    // Filter row OR Multi-select toolbar
            item {
                if (selectionMode) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Select tables to combine",
                                color = PokerColors.Gold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                            )
                            Text(
                                text = "Cancel",
                                color = PokerColors.TextMuted,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectionMode = false
                                        selectedTableIds = emptySet()
                                        activeQuickPreset = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        val presets = listOf(
                            Triple("today", "Today", todayTableIds),
                            Triple("7d", "7 Days", last7dTableIds),
                            Triple("30d", "30 Days", last30dTableIds),
                            Triple("all", "All", allTableIds),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            presets.forEach { (key, label, ids) ->
                                val enabled = ids.isNotEmpty()
                                val isActive = enabled && activeQuickPreset == key && selectedTableIds == ids
                                Surface(
                                    color = when {
                                        isActive -> PokerColors.Gold
                                        enabled -> PokerColors.SurfaceDark
                                        else -> PokerColors.SurfaceDark.copy(alpha = 0.45f)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = when {
                                            isActive -> PokerColors.Gold
                                            enabled -> PokerColors.SurfaceElevated
                                            else -> PokerColors.SurfaceElevated.copy(alpha = 0.4f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = enabled) {
                                            if (isActive) {
                                                selectedTableIds = emptySet()
                                                activeQuickPreset = null
                                            } else {
                                                selectedTableIds = ids
                                                activeQuickPreset = key
                                            }
                                        },
                                ) {
                                    Text(
                                        text = label,
                                        color = when {
                                            isActive -> Color(0xFF1A1304)
                                            enabled -> PokerColors.TextPrimary
                                            else -> PokerColors.TextMuted.copy(alpha = 0.45f)
                                        },
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(
                            ClubTableListFilter.ALL to "All (${clubTables.size})",
                            ClubTableListFilter.LIVE to "Live ($liveCount)",
                            ClubTableListFilter.ENDED to "Ended ($endedCount)",
                        ).forEach { (flt, label) ->
                            FilterChip(
                                selected = listFilter == flt,
                                onClick = { listFilter = flt },
                                label = { Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PokerColors.Gold,
                                    selectedLabelColor = Color(0xFF1A1304),
                                    containerColor = PokerColors.SurfaceDark,
                                    labelColor = PokerColors.TextPrimary,
                                ),
                            )
                        }
                    }
                }
            }

            if (groupedSections.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = when {
                                listFilter == ClubTableListFilter.LIVE -> "No live tables in this club right now."
                                listFilter == ClubTableListFilter.ENDED -> "No ended tables in this club yet."
                                club.isAdminOrManager -> "No tables in this club yet. Tap 'Launch Club Table' above to start a game."
                                else -> "No tables in this club yet. Pull to refresh when the host launches a table."
                            },
                            color = PokerColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                groupedSections.forEach { section ->
                    item(key = "header_${section.key}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (section.isLiveSection) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(PokerColors.SignalGood),
                                )
                            }
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (section.isLiveSection) PokerColors.SignalGood else PokerColors.TextMuted,
                            )
                            Text(
                                text = "(${section.tables.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.TextMuted,
                            )
                            if (selectionMode) {
                                Spacer(modifier = Modifier.weight(1f))
                                val sectionIds = section.tables.map { it.tableId }.toSet()
                                val allSectionSelected = sectionIds.isNotEmpty() && sectionIds.all { it in selectedTableIds }
                                Surface(
                                    color = if (allSectionSelected) PokerColors.Gold.copy(alpha = 0.16f) else Color.Transparent,
                                    shape = RoundedCornerShape(7.dp),
                                    border = if (allSectionSelected) {
                                        BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.55f))
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable {
                                            selectedTableIds = if (allSectionSelected) {
                                                selectedTableIds - sectionIds
                                            } else {
                                                selectedTableIds + sectionIds
                                            }
                                            activeQuickPreset = null
                                        },
                                ) {
                                    Text(
                                        text = if (allSectionSelected) "Selected" else "Select",
                                        color = PokerColors.Gold,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                    items(section.tables, key = { it.tableId }) { table ->
                        val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
                        val isSelected = table.tableId in selectedTableIds
                        val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
                        val endMetaLabel = remember(table.createdAtMs, table.terminatedAtMs) {
                            val start = if (table.createdAtMs > 0L) timeFmt.format(Date(table.createdAtMs)) else ""
                            val endMs = table.terminatedAtMs
                            val dur = if (table.createdAtMs > 0L && endMs != null && endMs > table.createdAtMs) {
                                val mins = ((endMs - table.createdAtMs) / 60_000L).coerceAtLeast(1L)
                                if (mins >= 60L) "${mins / 60L}h ${mins % 60L}m" else "${mins}m"
                            } else {
                                ""
                            }
                            listOf(start, dur).filter { it.isNotEmpty() }.joinToString(" • ").ifEmpty { "Ended" }
                        }
                        val toggleSelection: () -> Unit = {
                            selectedTableIds = if (isSelected) {
                                selectedTableIds - table.tableId
                            } else {
                                selectedTableIds + table.tableId
                            }
                            activeQuickPreset = null
                        }

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectionMode && isSelected) {
                                    PokerColors.FeltCenter.copy(alpha = 0.72f)
                                } else {
                                    PokerColors.SurfaceDark
                                },
                            ),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (selectionMode && isSelected) 1.5.dp else 1.dp,
                                color = if (selectionMode && isSelected) PokerColors.Gold else PokerColors.SurfaceElevated.copy(alpha = 0.8f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (selectionMode) {
                                        toggleSelection()
                                    } else if (table.isLive) {
                                        onOpenTable(table.tableId, table.tableName)
                                    } else {
                                        onOpenTableLedger(table.tableId.toString(), table.tableName)
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (selectionMode) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) PokerColors.Gold else Color.Transparent)
                                            .border(
                                                width = 1.8.dp,
                                                color = if (isSelected) PokerColors.Gold else PokerColors.TextMuted.copy(alpha = 0.6f),
                                                shape = CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = Color(0xFF1A1304),
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        ) {
                                            Text(
                                                text = table.tableName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (table.terminating) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(PokerColors.CrimsonFold.copy(alpha = 0.22f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                                ) {
                                                    Text("Closing", color = PokerColors.SignalPoor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        if (table.isLive) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(PokerColors.SurfaceElevated.copy(alpha = 0.65f))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                if (table.seatedPlayers > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(PokerColors.SignalGood),
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Default.Group,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(12.dp),
                                                        tint = PokerColors.TextMuted,
                                                    )
                                                }
                                                Text(
                                                    text = "${table.seatedPlayers}/${table.maxSeats}",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (table.seatedPlayers > 0) PokerColors.SignalGood else PokerColors.TextMuted,
                                                )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(PokerColors.SurfaceElevated.copy(alpha = 0.55f))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(
                                                    text = endMetaLabel,
                                                    color = PokerColors.TextMuted,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val game = formatReadableVariantName(table.variant)
                                        val subtitle = buildString {
                                            append("$game • ${table.smallBlind}/${table.bigBlind}")
                                            if (!table.launchedByName.isNullOrBlank()) {
                                                append(" • Host: ${table.launchedByName}")
                                            }
                                            if (!table.isLive && table.playerCount > 0) {
                                                append(" • ${table.playerCount} ${if (table.playerCount == 1) "player" else "players"}")
                                            }
                                        }
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PokerColors.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        )
                                        if (!selectionMode) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (!table.isLive) {
                                                    OutlinedButton(
                                                        onClick = { onOpenHandHistory(table.tableId.toString(), table.tableName) },
                                                        shape = RoundedCornerShape(9.dp),
                                                        border = BorderStroke(1.dp, Color(0x44FFFFFF)),
                                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                                    ) {
                                                        Icon(Icons.Default.History, contentDescription = null, tint = PokerColors.TextPrimary, modifier = Modifier.size(13.dp))
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text("Hands", color = PokerColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = { onOpenTableLedger(table.tableId.toString(), table.tableName) },
                                                    shape = RoundedCornerShape(9.dp),
                                                    border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.65f)),
                                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                                ) {
                                                    Text("Ledger", color = PokerColors.Gold, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                                if (table.isLive && table.canTerminate && !table.terminating) {
                                                    OutlinedButton(
                                                        onClick = { terminateTarget = table },
                                                        shape = RoundedCornerShape(9.dp),
                                                        border = BorderStroke(1.dp, PokerColors.CrimsonFold.copy(alpha = 0.7f)),
                                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                                    ) {
                                                        Text("End", color = PokerColors.SignalPoor, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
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

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
        }
        }
        }
        }
    }

    if (showLaunchSheet) {
        LaunchClubTableSheet(
            api = api,
            session = session,
            club = club,
            existingTodayTableNames = todayTableNames,
            clubSettings = clubSettings,
            remoteConfig = remoteConfig,
            initialSchedule = launchPrefillSchedule,
            onDismiss = {
                showLaunchSheet = false
                launchPrefillSchedule = null
            },
            onCreated = { tableId, tableName ->
                showLaunchSheet = false
                launchPrefillSchedule = null
                onOpenTable(tableId, tableName)
            },
        )
    }

    if (showCreateScheduleSheet && club.isAdminOrManager) {
        val targetEdit = editingSchedule
        CreateClubScheduleSheet(
            clubId = club.clubId,
            clubName = clubName,
            initialSchedule = targetEdit,
            isSubmitting = creatingSchedule,
            submitError = scheduleSubmitError,
            onClearSubmitError = { scheduleSubmitError = null },
            onSubmit = { req ->
                creatingSchedule = true
                scheduleSubmitError = null
                scope.launch {
                    val result = if (targetEdit != null) {
                        api.updateClubSchedule(
                            serverUrl = session.serverUrl,
                            token = session.accessToken,
                            clubId = club.clubId,
                            scheduleId = targetEdit.id,
                            request = req,
                        )
                    } else {
                        api.createClubSchedule(
                            serverUrl = session.serverUrl,
                            token = session.accessToken,
                            clubId = club.clubId,
                            request = req,
                        )
                    }
                    result.onSuccess { savedSched ->
                        clubSchedules = (clubSchedules.filterNot { it.id == savedSched.id } + savedSched)
                            .sortedBy { it.scheduledStartMs }
                        showCreateScheduleSheet = false
                        editingSchedule = null
                        scheduleSubmitError = null
                    }.onFailure { err ->
                        scheduleSubmitError = err.userFriendlyMessage(
                            if (targetEdit != null) "Failed to update scheduled game" else "Failed to schedule game",
                        )
                    }
                    creatingSchedule = false
                }
            },
            onDismiss = {
                if (!creatingSchedule) {
                    showCreateScheduleSheet = false
                    editingSchedule = null
                    scheduleSubmitError = null
                }
            },
        )
    }

    if (showCreateTournamentSheet && remoteConfig.tournaments.enabled && club.isAdminOrManager) {
        CreateTournamentSheet(
            api = api,
            session = session,
            club = club.copy(name = clubName),
            remoteConfig = remoteConfig,
            onDismiss = { showCreateTournamentSheet = false },
            onCreated = { created ->
                showCreateTournamentSheet = false
                refreshClubTournaments()
                onOpenTournament(club.clubId, clubName, created.id, club.isAdminOrManager)
            },
        )
    }

    val inv = inviteData
    if (inv != null) {
        ClubInviteDialog(
            clubName = clubName,
            invite = inv,
            autoApproveJoinRequests = if (clubSettingsLoaded) clubSettings.autoApproveJoinRequests else null,
            onCopied = { msg ->
                statusNotice = msg
                inviteData = null
            },
            onShareUnavailable = { msg -> statusNotice = msg },
            onDismiss = { inviteData = null },
        )
    }

    if (showSettingsSheet) {
        ClubSettingsBottomSheet(
            api = api,
            session = session,
            club = club,
            currentClubName = clubName,
            initialSettings = clubSettings,
            remoteConfig = remoteConfig,
            onSaved = { updated ->
                clubSettings = updated
                updated.name?.trim()?.takeIf { it.isNotEmpty() }?.let { clubName = it }
                statusNotice = "Club settings updated."
            },
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showLeaveClubDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveClubDialog = false },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("Leave $clubName?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Leaving will remove you from $clubName and stand you up from any active club tables. You can rejoin later via invite.",
                    color = PokerColors.TextMuted,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveClubDialog = false
                        scope.launch {
                            api.leaveClub(session.serverUrl, session.accessToken, club.clubId)
                                .onSuccess { onClubDeleted() }
                                .onFailure { err -> errorMessage = err.userFriendlyMessage("Failed to leave club") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.CrimsonFold),
                ) {
                    Text("Leave Club", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveClubDialog = false }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }

    if (showDeleteClubDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteClubDialog = false },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("Delete $clubName?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This will permanently delete the club, close any active club tables, and remove all memberships and ledger history.",
                    color = PokerColors.TextMuted,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteClubDialog = false
                        scope.launch {
                            api.deleteClub(session.serverUrl, session.accessToken, club.clubId)
                                .onSuccess { onClubDeleted() }
                                .onFailure { err -> errorMessage = err.userFriendlyMessage("Failed to delete club") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.CrimsonFold),
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteClubDialog = false }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }

    val targetToTerminate = terminateTarget
    if (targetToTerminate != null) {
        AlertDialog(
            onDismissRequest = { if (!terminating) terminateTarget = null },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("End Table?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "If a hand is currently in progress, \"${targetToTerminate.tableName}\" will finish the hand first and then close and settle all stacks to the ledger. Otherwise it will close immediately. Ledger and hand history are kept.",
                    color = PokerColors.TextMuted,
                )
            },
            confirmButton = {
                Button(
                    enabled = !terminating,
                    onClick = {
                        terminating = true
                        scope.launch {
                            api.terminateTable(
                                session.serverUrl,
                                session.accessToken,
                                targetToTerminate.tableId.toString(),
                            ).onSuccess { resp ->
                                terminating = false
                                terminateTarget = null
                                statusNotice = if (resp.terminated) {
                                    "\"${targetToTerminate.tableName}\" ended."
                                } else {
                                    "\"${targetToTerminate.tableName}\" will end once the current hand finishes."
                                }
                                refreshClubTables()
                            }.onFailure { err ->
                                terminating = false
                                terminateTarget = null
                                errorMessage = err.userFriendlyMessage("Failed to end table")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.CrimsonFold, contentColor = Color.White),
                ) {
                    Text(if (terminating) "Ending…" else "End Table", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !terminating, onClick = { terminateTarget = null }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }
}

@Composable
private fun ClubWorkspaceTab(
    title: String,
    badge: String?,
    badgeColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) PokerColors.Gold else PokerColors.TextMuted,
            )
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeColor)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(if (selected) PokerColors.Gold else Color.Transparent),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClubSettingsBottomSheet(
    api: PokerApiClient,
    session: UserSession,
    club: ClubSummary,
    currentClubName: String,
    initialSettings: com.example.clubpoker.data.ClubSettings,
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
    onSaved: (com.example.clubpoker.data.ClubSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var clubNameDraft by remember(currentClubName) { mutableStateOf(currentClubName) }
    var settings by remember { mutableStateOf(initialSettings) }
    var clubPoolEnabledDraft by remember { mutableStateOf(initialSettings.defaultClubPoolBps > 0) }
    var clubPoolBpsDraft by remember { mutableIntStateOf(if (initialSettings.defaultClubPoolBps > 0) initialSettings.defaultClubPoolBps else 500) }
    var clubPoolCapInput by remember { mutableStateOf(if (initialSettings.defaultClubPoolCapChips > 0L) initialSettings.defaultClubPoolCapChips.toString() else "60") }
    var clubPoolNoFlopDraft by remember { mutableStateOf(initialSettings.defaultClubPoolNoFlopNoDrop) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val trimmedClubName = clubNameDraft.trim()
    val isClubNameValid = trimmedClubName.isNotEmpty() && trimmedClubName.length <= 64

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Club Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            }

            OutlinedTextField(
                value = clubNameDraft,
                onValueChange = { if (it.length <= 64) clubNameDraft = it },
                label = { Text("Club Name") },
                singleLine = true,
                isError = clubNameDraft.isNotBlank() && !isClubNameValid || trimmedClubName.isEmpty(),
                supportingText = {
                    if (trimmedClubName.isEmpty()) {
                        Text("Club name cannot be empty")
                    } else {
                        Text("${trimmedClubName.length}/64", color = PokerColors.TextMuted)
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = PokerColors.TextPrimary,
                    unfocusedTextColor = PokerColors.TextPrimary,
                    focusedBorderColor = PokerColors.Gold,
                    unfocusedBorderColor = PokerColors.SurfaceElevated,
                    focusedLabelColor = PokerColors.Gold,
                    unfocusedLabelColor = PokerColors.TextMuted,
                    cursorColor = PokerColors.Gold,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            ClubSettingToggleRow("Allow Members to Host Tables", settings.allowMembersToHost) {
                settings = settings.copy(allowMembersToHost = it)
            }
            ClubSettingToggleRow("Allow Members to Combine Ledgers", settings.showLedgerToAll) {
                settings = settings.copy(showLedgerToAll = it)
            }
            ClubSettingToggleRow("Show Members to All", settings.showMembersToAll) {
                settings = settings.copy(showMembersToAll = it)
            }
            ClubSettingToggleRow("Auto Approve Join Requests", settings.autoApproveJoinRequests) {
                settings = settings.copy(autoApproveJoinRequests = it)
            }
            HorizontalDivider(color = PokerColors.SurfaceElevated)
            ClubSettingToggleRow("Allow Straddles", settings.allowStraddles) {
                settings = settings.copy(allowStraddles = it)
            }
            ClubSettingToggleRow("Allow Run It Twice", settings.allowRunItTwice) {
                settings = settings.copy(allowRunItTwice = it)
            }
            ClubSettingToggleRow("Allow Rabbit Hunt", settings.allowRabbitHunt) {
                settings = settings.copy(allowRabbitHunt = it)
            }
            ClubSettingToggleRow("Allow Bomb Pots", settings.allowBombPots) {
                settings = settings.copy(allowBombPots = it)
            }

            if (remoteConfig.stats.enabled) {
                HorizontalDivider(color = PokerColors.SurfaceElevated)
                ClubSettingToggleRow("Allow Opponent Stats HUD", settings.allowOpponentHud) {
                    settings = settings.copy(allowOpponentHud = it)
                }
                Text(
                    text = "Allow members to view historical Play Chips HUD stats at club tables. Private player notes remain enabled.",
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted,
                )
            }

            if (remoteConfig.tables.clubPoolEnabled) {
                HorizontalDivider(color = PokerColors.SurfaceElevated)
                ClubSettingToggleRow("Club Pool (Play Chips)", clubPoolEnabledDraft) {
                    clubPoolEnabledDraft = it
                }
                Text(
                    text = "Virtual play chips tracked in the club owner ledger. Tables can override this off or on at launch.",
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted,
                )
                if (clubPoolEnabledDraft) {
                    val maxBps = remoteConfig.tables.clubPoolMaxBps.coerceIn(0, 1000)
                    val pctOptions = listOf(250, 500, 750, 1000).filter { it <= maxBps }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pctOptions.forEach { bps ->
                            val label = if (bps % 100 == 0) "${bps / 100}%" else "${bps / 100.0}%"
                            FilterChip(
                                selected = clubPoolBpsDraft == bps,
                                onClick = { clubPoolBpsDraft = bps },
                                label = { Text(label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = clubPoolCapInput,
                        onValueChange = { clubPoolCapInput = it.filter(Char::isDigit).take(6) },
                        label = { Text("Cap per hand (chips)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PokerColors.TextPrimary,
                            unfocusedTextColor = PokerColors.TextPrimary,
                            focusedBorderColor = PokerColors.Gold,
                            unfocusedBorderColor = PokerColors.SurfaceElevated,
                            focusedLabelColor = PokerColors.Gold,
                            unfocusedLabelColor = PokerColors.TextMuted,
                            cursorColor = PokerColors.Gold,
                        ),
                    )
                    ClubSettingToggleRow("No Flop, No Drop", clubPoolNoFlopDraft) {
                        clubPoolNoFlopDraft = it
                    }
                }
            }

            errorMsg?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = PokerColors.SignalPoor)
            }

            Button(
                onClick = {
                    if (!isClubNameValid) {
                        errorMsg = "Club name must be 1 to 64 characters"
                        return@Button
                    }
                    val resolvedCap = clubPoolCapInput.toLongOrNull() ?: 0L
                    if (remoteConfig.tables.clubPoolEnabled && clubPoolEnabledDraft && resolvedCap <= 0L) {
                        errorMsg = "Club Pool cap must be greater than 0 chips"
                        return@Button
                    }
                    saving = true
                    errorMsg = null
                    scope.launch {
                        val payload = settings.copy(
                            name = trimmedClubName,
                            defaultClubPoolBps = if (clubPoolEnabledDraft) clubPoolBpsDraft.coerceIn(0, remoteConfig.tables.clubPoolMaxBps) else 0,
                            defaultClubPoolCapChips = if (clubPoolEnabledDraft) resolvedCap else 0L,
                            defaultClubPoolNoFlopNoDrop = clubPoolNoFlopDraft,
                        )
                        api.updateClubSettings(session.serverUrl, session.accessToken, club.clubId, payload)
                            .onSuccess { updated ->
                                saving = false
                                onSaved(updated)
                                onDismiss()
                            }
                            .onFailure { err ->
                                saving = false
                                errorMsg = err.userFriendlyMessage("Failed to save club settings")
                            }
                    }
                },
                enabled = !saving && isClubNameValid,
                colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = PokerColors.DeepBg),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (saving) "Saving..." else "Save Club Settings", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ClubSettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = PokerColors.TextPrimary, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private enum class LeaderboardSortMetric(val label: String) {
    NET_PROFIT("Net Virtual Chips"),
    HANDS_PLAYED("Hands"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClubLeaderboardContent(
    api: PokerApiClient,
    session: UserSession,
    clubId: Long,
) {
    val scope = rememberCoroutineScope()
    var selectedWindow by remember { mutableStateOf(ClubLeaderboardWindow.WEEK) }
    var sortMetric by remember { mutableStateOf(LeaderboardSortMetric.NET_PROFIT) }
    val initialLeaderboard = remember(session.userId, session.serverUrl, clubId) {
        ScreenDataCache.getClubLeaderboard(session.serverUrl, session.userId, clubId, ClubLeaderboardWindow.WEEK)
    }
    var response by remember(session.userId, session.serverUrl, clubId) {
        mutableStateOf(initialLeaderboard)
    }
    var loading by remember(session.userId, session.serverUrl, clubId) {
        mutableStateOf(initialLeaderboard == null)
    }
    var pullRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadLeaderboard(window: ClubLeaderboardWindow = selectedWindow, userPull: Boolean = false) {
        val cached = ScreenDataCache.getClubLeaderboard(session.serverUrl, session.userId, clubId, window)
        if (!userPull && cached != null) {
            response = cached
        }
        scope.launch {
            loading = true
            if (userPull) pullRefreshing = true
            errorMessage = null
            api.getClubLeaderboard(session.serverUrl, session.accessToken, clubId, window)
                .onSuccess {
                    ScreenDataCache.putClubLeaderboard(session.serverUrl, session.userId, clubId, window, it)
                    if (selectedWindow == window) {
                        response = it
                    }
                }
                .onFailure {
                    if (selectedWindow == window) {
                        errorMessage = it.userFriendlyMessage("Failed to load leaderboard")
                    }
                }
            if (selectedWindow == window) {
                loading = false
            }
            pullRefreshing = false
        }
    }

    LaunchedEffect(clubId, session.serverUrl, session.accessToken) {
        loadLeaderboard(selectedWindow)
    }

    val sortedEntries = remember(response, sortMetric) {
        val raw = response?.entries.orEmpty()
        when (sortMetric) {
            LeaderboardSortMetric.NET_PROFIT -> raw
            LeaderboardSortMetric.HANDS_PLAYED -> raw
                .sortedWith(compareByDescending<ClubLeaderboardEntry> { it.handsPlayed }.thenByDescending { it.netDelta })
                .mapIndexed { idx, item -> item.copy(rank = idx + 1) }
        }
    }

    fun formatMetric(entry: ClubLeaderboardEntry): String = when (sortMetric) {
        LeaderboardSortMetric.NET_PROFIT -> if (entry.netDelta > 0L) "+${entry.netDelta}" else entry.netDelta.toString()
        LeaderboardSortMetric.HANDS_PLAYED -> "${entry.handsPlayed} h"
    }

    fun metricColor(entry: ClubLeaderboardEntry): Color = when (sortMetric) {
        LeaderboardSortMetric.NET_PROFIT -> when {
            entry.netDelta > 0L -> PokerColors.SignalGood
            entry.netDelta < 0L -> PokerColors.CrimsonFold
            else -> PokerColors.TextPrimary
        }
        LeaderboardSortMetric.HANDS_PLAYED -> PokerColors.Gold
    }

    PullToRefreshBox(
        isRefreshing = pullRefreshing,
        onRefresh = { loadLeaderboard(selectedWindow, userPull = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ClubLeaderboardWindow.entries.forEach { win ->
                        val selected = selectedWindow == win
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selectedWindow != win) {
                                    selectedWindow = win
                                    loadLeaderboard(win)
                                }
                            },
                            label = {
                                Text(
                                    text = win.shortLabel,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PokerColors.Gold,
                                selectedLabelColor = PokerColors.DeepBg,
                            ),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LeaderboardSortMetric.entries.forEach { metric ->
                            val active = sortMetric == metric
                            Text(
                                text = metric.label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) PokerColors.Gold else PokerColors.TextMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (active) PokerColors.Gold.copy(alpha = 0.14f) else PokerColors.SurfaceDark,
                                    )
                                    .clickable { sortMetric = metric }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    response?.let { resp ->
                        Text(
                            text = "${resp.totalPlayers} players • ${resp.totalHands} hands",
                            fontSize = 11.sp,
                            color = PokerColors.TextMuted,
                        )
                    }
                }
            }

            if (loading && response == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        DelayedLoadingSpinner(visible = true)
                    }
                }
            } else if (errorMessage != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(errorMessage.orEmpty(), color = PokerColors.CrimsonFold, fontSize = 13.sp)
                            TextButton(onClick = { loadLeaderboard(selectedWindow) }) {
                                Text("Retry", color = PokerColors.Gold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (sortedEntries.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "No settled sessions in ${selectedWindow.shortLabel}",
                                color = PokerColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                            Text(
                                text = "Rankings update when players stand up or a club table closes.",
                                color = PokerColors.TextMuted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                if (sortedEntries.size >= 2) {
                    item {
                        val top3 = sortedEntries.take(3)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                if (top3.size > 1) {
                                    LeaderboardPodiumSlot(
                                        entry = top3[1],
                                        medalColor = Color(0xFFC7D1DB),
                                        metricText = formatMetric(top3[1]),
                                        metricColor = metricColor(top3[1]),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                LeaderboardPodiumSlot(
                                    entry = top3[0],
                                    medalColor = PokerColors.Gold,
                                    metricText = formatMetric(top3[0]),
                                    metricColor = metricColor(top3[0]),
                                    modifier = Modifier.weight(1f),
                                )
                                if (top3.size > 2) {
                                    LeaderboardPodiumSlot(
                                        entry = top3[2],
                                        medalColor = Color(0xFFCC8040),
                                        metricText = formatMetric(top3[2]),
                                        metricColor = metricColor(top3[2]),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                sortedEntries.firstOrNull { it.userId == session.userId }?.let { hero ->
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(PokerColors.Gold.copy(alpha = 0.1f))
                                .border(1.dp, PokerColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Your Rank: #${hero.rank}", color = PokerColors.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(formatMetric(hero), color = metricColor(hero), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            sortedEntries.forEachIndexed { idx, entry ->
                                val isHero = entry.userId == session.userId
                                val initial = entry.displayName.trim().firstOrNull()?.uppercase() ?: "P"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isHero) PokerColors.Gold.copy(alpha = 0.06f) else Color.Transparent)
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "#${entry.rank}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (entry.rank <= 3) PokerColors.Gold else PokerColors.TextMuted,
                                        modifier = Modifier.width(28.dp),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(PokerColors.FeltCenter),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(initial, color = PokerColors.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(
                                                text = entry.displayName,
                                                color = PokerColors.TextPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isHero) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (isHero) {
                                                Text(
                                                    text = "YOU",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PokerColors.DeepBg,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(PokerColors.Gold)
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${entry.handsPlayed} hands • ${entry.sessionsCount} sessions",
                                            color = PokerColors.TextMuted,
                                            fontSize = 11.sp,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatMetric(entry),
                                            color = metricColor(entry),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (sortMetric == LeaderboardSortMetric.NET_PROFIT && entry.bestSessionDelta > 0L) {
                                            Text(
                                                text = "Best +${entry.bestSessionDelta}",
                                                color = PokerColors.TextMuted,
                                                fontSize = 10.sp,
                                            )
                                        }
                                    }
                                }
                                if (idx < sortedEntries.lastIndex) {
                                    HorizontalDivider(color = PokerColors.SurfaceElevated.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Based on settled table sessions (excludes manual adjustments).",
                        color = PokerColors.TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun LeaderboardPodiumSlot(
    entry: ClubLeaderboardEntry,
    medalColor: Color,
    metricText: String,
    metricColor: Color,
    modifier: Modifier = Modifier,
) {
    val initial = entry.displayName.trim().firstOrNull()?.uppercase() ?: "P"
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.SurfaceElevated.copy(alpha = 0.55f))
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text("#${entry.rank}", color = medalColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(PokerColors.FeltCenter)
                .border(1.5.dp, medalColor.copy(alpha = 0.75f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(initial, color = medalColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Text(
            text = entry.displayName,
            color = PokerColors.TextPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(metricText, color = metricColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClubTournamentsTabContent(
    api: PokerApiClient,
    session: UserSession,
    club: ClubSummary,
    tournamentList: TournamentListResponse?,
    loading: Boolean,
    pullRefreshing: Boolean,
    onRefresh: () -> Unit,
    onHostTournament: () -> Unit,
    onOpenTournament: (tournamentId: Long) -> Unit,
    onActionError: (String) -> Unit,
    onActionSuccess: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val timeFmt = remember { SimpleDateFormat("EEE, MMM d • h:mm a", Locale.US) }
    var registeringId by remember { mutableStateOf<Long?>(null) }

    val live = tournamentList?.live.orEmpty()
    val upcoming = tournamentList?.upcoming.orEmpty()
    val completed = tournamentList?.completed.orEmpty()
    val isEmpty = live.isEmpty() && upcoming.isEmpty() && completed.isEmpty()

    PullToRefreshBox(
        isRefreshing = pullRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Spacer(modifier = Modifier.height(4.dp)) }

                if (club.isAdminOrManager && club.isActive) {
                    item {
                        Button(
                            onClick = onHostTournament,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PokerColors.Gold,
                                contentColor = Color(0xFF1A1304),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Host Tournament", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }

                if (loading && tournamentList == null) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) { DelayedLoadingSpinner(visible = true) }
                    }
                } else if (isEmpty) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (club.isAdminOrManager) {
                                    "No club tournaments yet. Tap 'Host Tournament' to launch a Sit & Go, MTT, or PKO event."
                                } else {
                                    "No club tournaments scheduled yet. Pull to refresh for updates."
                                },
                                color = PokerColors.TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    if (live.isNotEmpty()) {
                        item {
                            Text(
                                "LIVE (${live.size})",
                                color = PokerColors.SignalGood,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp,
                            )
                        }
                        items(live, key = { "live_${it.id}" }) { t ->
                            ClubTournamentCard(
                                summary = t,
                                nf = nf,
                                timeFmt = timeFmt,
                                registering = registeringId == t.id,
                                onOpen = { onOpenTournament(t.id) },
                                onQuickAction = {
                                    if (!t.lateRegClosed && registeringId == null) {
                                        registeringId = t.id
                                        scope.launch {
                                            api.registerTournament(session.serverUrl, session.accessToken, club.clubId, t.id)
                                                .onSuccess {
                                                    registeringId = null
                                                    onActionSuccess("Joined ${t.name}")
                                                    onOpenTournament(t.id)
                                                }
                                                .onFailure {
                                                    registeringId = null
                                                    onOpenTournament(t.id)
                                                }
                                        }
                                    } else {
                                        onOpenTournament(t.id)
                                    }
                                },
                            )
                        }
                    }

                    if (upcoming.isNotEmpty()) {
                        item {
                            Text(
                                "UPCOMING (${upcoming.size})",
                                color = PokerColors.Gold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp,
                            )
                        }
                        items(upcoming, key = { "up_${it.id}" }) { t ->
                            ClubTournamentCard(
                                summary = t,
                                nf = nf,
                                timeFmt = timeFmt,
                                registering = registeringId == t.id,
                                onOpen = { onOpenTournament(t.id) },
                                onQuickAction = {
                                    if (registeringId == null) {
                                        registeringId = t.id
                                        scope.launch {
                                            api.registerTournament(session.serverUrl, session.accessToken, club.clubId, t.id)
                                                .onSuccess {
                                                    registeringId = null
                                                    onActionSuccess("Registered for ${t.name}")
                                                    onOpenTournament(t.id)
                                                }
                                                .onFailure { err ->
                                                    registeringId = null
                                                    onActionError(err.userFriendlyMessage("Could not register"))
                                                    onOpenTournament(t.id)
                                                }
                                        }
                                    }
                                },
                            )
                        }
                    }

                    if (completed.isNotEmpty()) {
                        item {
                            Text(
                                "COMPLETED (${completed.size})",
                                color = PokerColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp,
                            )
                        }
                        items(completed, key = { "done_${it.id}" }) { t ->
                            ClubTournamentCard(
                                summary = t,
                                nf = nf,
                                timeFmt = timeFmt,
                                registering = false,
                                onOpen = { onOpenTournament(t.id) },
                                onQuickAction = { onOpenTournament(t.id) },
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun ClubTournamentCard(
    summary: TournamentSummary,
    nf: NumberFormat,
    timeFmt: SimpleDateFormat,
    registering: Boolean,
    onOpen: () -> Unit,
    onQuickAction: () -> Unit,
) {
    val badges = formatTournamentFormatBadges(
        startMode = summary.startMode,
        entryMode = summary.entryMode,
        bountyMode = summary.bountyMode,
        maxPlayers = summary.maxPlayers,
        tableSize = summary.tableSize,
    )
    val actionLabel = when {
        summary.status == TournamentStatus.REGISTERING -> "Register"
        summary.status.isLive && !summary.lateRegClosed -> "Join"
        else -> "View"
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        border = if (summary.status.isLive) BorderStroke(1.dp, PokerColors.GoldSoft) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary.name,
                    color = PokerColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                TournamentStatusPill(summary.status)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(PokerColors.Gold.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(formatTournamentVariantLabel(summary.variant), color = PokerColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                badges.forEach { badge ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PokerColors.SurfaceElevated)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(badge, color = PokerColors.SignalGood, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = "${summary.totalEntries}/${summary.maxPlayers}",
                    color = PokerColors.TextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    val infoLine = when {
                        summary.status.isLive -> "Lvl ${summary.currentLevel} • ${formatBlindsSummary(summary.smallBlind, summary.bigBlind, summary.ante, summary.bigBlindAnte)}"
                        summary.scheduledStartMs != null && summary.scheduledStartMs > 0L ->
                            com.example.clubpoker.data.formatSmartEventTime(summary.scheduledStartMs, summary.timezone).primaryLocalLabel
                        else -> "Buy-in ${nf.format(summary.buyinChips)} • Stack ${formatCompactNumber(summary.startingStack)}"
                    }
                    Text(infoLine, color = PokerColors.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val poolText = if (summary.prizePoolChips > 0L) {
                        "Pool ${formatCompactNumber(summary.prizePoolChips)} chips" +
                            if (summary.status.isLive) " • ${summary.playersRemaining} left" else ""
                    } else {
                        "Buy-in ${nf.format(summary.buyinChips)} play chips"
                    }
                    Text(poolText, color = PokerColors.SignalGood, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    enabled = !registering,
                    onClick = onQuickAction,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (actionLabel == "View") PokerColors.SurfaceElevated else PokerColors.Gold,
                        contentColor = if (actionLabel == "View") PokerColors.Gold else Color(0xFF1A1304),
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp),
                ) {
                    Text(if (registering) "…" else actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
