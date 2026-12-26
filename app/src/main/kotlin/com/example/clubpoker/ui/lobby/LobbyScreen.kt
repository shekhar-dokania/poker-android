package com.example.clubpoker.ui.lobby

import androidx.compose.ui.zIndex
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import com.example.clubpoker.data.userFriendlyMessage
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VpnKey
import java.text.NumberFormat
import java.util.Locale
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.ActiveTableSummary
import com.example.clubpoker.data.CreateTableParams
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.RecentTableEntry
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.ScreenDataCacheStore
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.ServerPreset
import com.example.clubpoker.data.SessionStore
import com.example.clubpoker.ui.common.NumericOutlinedTextField
import com.example.clubpoker.data.TableCreationDefaults
import com.example.clubpoker.data.TableVariantOption
import com.example.clubpoker.data.TerminatedTableSummary
import com.example.clubpoker.data.formatPlayerDisplayName
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.formatAutoTableName
import com.example.clubpoker.ui.billing.formatCredits
import com.example.clubpoker.ui.common.ActiveServerPill
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerPrimaryButton
import com.example.clubpoker.ui.common.PokerSheetDragHandle
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.ProdWarningPill
import com.example.clubpoker.ui.common.AvatarPickerBottomSheet
import com.example.clubpoker.ui.common.PokerAvatarBadge
import com.example.clubpoker.ui.common.pokerFilterChipBorder
import com.example.clubpoker.ui.common.pokerFilterChipColors
import com.example.clubpoker.ui.common.pokerOutlinedTextFieldColors
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.notifications.NotificationBellButton
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal fun formatLobbyWalletLabel(walletCenti: Long?): String =
    walletCenti?.let { "${formatCredits(it)} Credits • Runway ›" } ?: "Hosting Credits ›"

internal val QUICK_SEAT_VARIANTS = listOf("NLH", "PLO4", "PLO5", "ROE")
internal val SUPPORTED_QUICK_SEAT_VARIANTS = setOf("NLH", "PLO4", "PLO5", "ROE")
internal val QUICK_SEAT_SEAT_OPTIONS = listOf(6 to "6-Max", 9 to "9-Max", 2 to "Heads-Up")
internal const val QUICK_SEAT_HUD_NOTICE = "HUD: Club tables only"

internal fun resolveQuickSeatVariants(remoteVariants: List<String>): List<String> {
    val filtered = remoteVariants
        .map { it.trim().uppercase(java.util.Locale.US) }
        .filter { it in SUPPORTED_QUICK_SEAT_VARIANTS }
        .distinct()
    return filtered.ifEmpty { QUICK_SEAT_VARIANTS }
}

internal fun sanitizeDisplayTableName(label: String): String {
    val trimmed = label.trim()
    if (trimmed.isEmpty() || trimmed.matches(Regex("^(Table\\s*#?\\d+|\\d+)$", RegexOption.IGNORE_CASE))) {
        return "Poker Table"
    }
    return trimmed
}

object LobbyInputValidator {
    const val MAX_CODE_OR_ID_LENGTH = 20
    private val ALPHANUMERIC_PATTERN = Regex("^[A-Z0-9]{1,20}$")
    private val TABLE_LINK_REGEX = Regex("/t/([A-Za-z0-9]+)")

    fun sanitizeRoomOrTableId(raw: String): String {
        val trimmed = raw.trim()
        val linkMatch = TABLE_LINK_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
        val source = linkMatch ?: trimmed
        return source.uppercase().filter { it.isLetterOrDigit() }.take(MAX_CODE_OR_ID_LENGTH)
    }

    fun validateRoomOrTableId(raw: String): Result<String> {
        val trimmed = raw.trim()
        val extracted = TABLE_LINK_REGEX.find(trimmed)?.groupValues?.getOrNull(1) ?: trimmed
        val code = extracted.uppercase()
        return when {
            code.isEmpty() -> Result.failure(IllegalArgumentException("Enter a table link or code"))
            code.length > MAX_CODE_OR_ID_LENGTH ->
                Result.failure(IllegalArgumentException("Table link or code must be at most $MAX_CODE_OR_ID_LENGTH characters"))
            !code.matches(ALPHANUMERIC_PATTERN) ->
                Result.failure(IllegalArgumentException("Table code must be alphanumeric (A–Z, 0–9)"))
            else -> Result.success(code)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbyScreen(
    api: PokerApiClient,
    session: UserSession,
    recentCodes: List<String>,
    recentTables: List<RecentTableEntry> = emptyList(),
    unreadNotificationsCount: Int = 0,
    lobbyNotice: String? = null,
    onDismissLobbyNotice: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onProfileUpdated: (String, String?) -> Unit = { _, _ -> },
    onOpenTable: (tableIdOrCode: String, roomCode: String?, tableName: String?, numericTableId: Long?) -> Unit,
    onOpenClubs: () -> Unit = {},
    onSelectClub: (com.example.clubpoker.data.ClubSummary) -> Unit = {},
    onOpenTournament: (clubId: Long, clubName: String, tournamentId: Long, inviteCode: String?) -> Unit = { _, _, _, _ -> },
    onOpenBilling: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenSavedHands: () -> Unit = {},
    onOpenHandReplay: (handId: Long) -> Unit = {},
    onOpenGrievance: () -> Unit = {},
    onOpenHandHistory: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onOpenTableLedger: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onTableClosed: (tableId: Long) -> Unit = {},
    onSwitchServer: (targetServerUrl: String) -> Unit = {},
    onSignOut: () -> Unit,
    biometricLockEnabled: Boolean = false,
    biometricLockBusy: Boolean = false,
    biometricLockError: String? = null,
    onClearBiometricLockError: () -> Unit = {},
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onDeleteAccount: suspend () -> Result<Unit> = { Result.failure(IllegalStateException("Not configured")) },
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val userPrefs = remember(context) { UserPreferencesStore(context) }
    val sessionStore = remember(context) { SessionStore(context) }
    val cachedLobby = remember(session.userId, session.serverUrl) {
        ScreenDataCache.getLobby(session.serverUrl, session.userId)
    }
    var walletCenti by remember(session.userId, session.serverUrl) { mutableStateOf(cachedLobby?.walletCenti) }
    var myClubs by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedLobby?.clubs ?: sessionStore.savedClubs(session.serverUrl))
    }
    var hasLoadedLobby by remember(session.userId, session.serverUrl) { mutableStateOf(cachedLobby != null) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showFairDealGuide by remember { mutableStateOf(false) }
    var infoNotice by remember { mutableStateOf<String?>(null) }
    var activeTables by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedLobby?.activeTables.orEmpty())
    }
    var terminatedTables by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedLobby?.terminatedTables.orEmpty())
    }
    var showAllTournaments by remember { mutableStateOf(false) }
    var showAllTables by remember { mutableStateOf(false) }
    var savedHands by remember(session.userId, session.serverUrl) {
        mutableStateOf(ScreenDataCache.getBookmarkedHands(session.serverUrl, session.userId)?.hands.orEmpty())
    }
    var myStats by remember(session.userId, session.serverUrl) {
        mutableStateOf<com.example.clubpoker.data.MyStatsResponse?>(null)
    }
    var myTournaments by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedLobby?.myTournaments.orEmpty())
    }
    var showTerminatedTab by remember { mutableStateOf(false) }
    var joinCode by remember { mutableStateOf("") }
    var joinError by remember { mutableStateOf<String?>(null) }
    var joining by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showQuickSeatSheet by remember { mutableStateOf(false) }
    val quickSeatVariants = remember(remoteConfig.quickSeat.variants) {
        resolveQuickSeatVariants(remoteConfig.quickSeat.variants)
    }
    var quickSeatVariant by remember(remoteConfig.quickSeat.defaultVariant) {
        val def = remoteConfig.quickSeat.defaultVariant.trim().uppercase(java.util.Locale.US)
        mutableStateOf(if (def in quickSeatVariants) def else quickSeatVariants.first())
    }
    LaunchedEffect(quickSeatVariants) {
        if (quickSeatVariant !in quickSeatVariants) {
            quickSeatVariant = quickSeatVariants.first()
        }
    }
    var quickSeatMaxSeats by remember(remoteConfig.quickSeat.defaultMaxSeats) {
        mutableStateOf(remoteConfig.quickSeat.defaultMaxSeats)
    }
    var launchingQuickSeat by remember { mutableStateOf(false) }
    var quickSeatLookupActive by remember { mutableStateOf(false) }
    var quickSeatLookupDurationMs by remember { mutableStateOf(4_500L) }
    var quickSeatLaunchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showSwitchServerDialog by remember { mutableStateOf(false) }
    var nameTapCount by remember { mutableStateOf(0) }
    var lastNameTapMs by remember { mutableStateOf(0L) }
    var showAvatarPicker by remember { mutableStateOf(false) }
    val clubNameById = remember(session.serverUrl, myClubs, activeTables, terminatedTables) {
        val base = sessionStore.savedClubs(session.serverUrl).associate { it.clubId to it.name }.toMutableMap()
        myClubs.forEach { base[it.clubId] = it.name }
        base
    }
    var statusError by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var pullRefreshing by remember { mutableStateOf(false) }
    var terminateTarget by remember { mutableStateOf<ActiveTableSummary?>(null) }
    var terminating by remember { mutableStateOf(false) }

    fun refreshLobby(userPull: Boolean = false) {
        scope.launch {
            refreshing = true
            if (userPull) pullRefreshing = true
            statusError = null
            coroutineScope {
                val walletDef = async { api.getWalletCentiCredits(session.serverUrl, session.accessToken) }
                val profileDef = async { api.getMyProfile(session.serverUrl, session.accessToken) }
                val activeDef = async { api.listActiveTables(session.serverUrl, session.accessToken) }
                val terminatedDef = async { api.listTerminatedTables(session.serverUrl, session.accessToken) }
                val tournamentsDef = async { api.getMyTournaments(session.serverUrl, session.accessToken) }
                val clubsDef = async { api.listClubs(session.serverUrl, session.accessToken) }
                val savedHandsDef = async { api.listBookmarkedHands(session.serverUrl, session.accessToken) }
                val myStatsDef = if (remoteConfig.stats.enabled) {
                    async { api.getMyStats(session.serverUrl, session.accessToken) }
                } else {
                    null
                }

                val walletRes = walletDef.await()
                val profileRes = profileDef.await()
                val activeRes = activeDef.await()
                val terminatedRes = terminatedDef.await()
                val tournamentsRes = tournamentsDef.await()
                val clubsRes = clubsDef.await()
                val savedHandsRes = savedHandsDef.await()
                val myStatsRes = myStatsDef?.await()

                var nextWallet = walletCenti
                var nextActive = activeTables
                var nextTerminated = terminatedTables
                var nextTournaments = myTournaments
                var nextClubs = myClubs

                walletRes.onSuccess {
                    nextWallet = it
                    walletCenti = it
                }
                profileRes.onSuccess { fetched ->
                    val nameChanged = fetched.displayName.isNotEmpty() && fetched.displayName != session.displayName
                    val avatarChanged = fetched.avatarId != session.avatarId
                    if (nameChanged || avatarChanged) {
                        onProfileUpdated(
                            fetched.displayName.ifEmpty { session.displayName },
                            fetched.avatarId,
                        )
                    }
                }
                activeRes
                    .onSuccess {
                        nextActive = it
                        activeTables = it
                    }
                    .onFailure { statusError = it.userFriendlyMessage("Unable to refresh tables") }
                terminatedRes.onSuccess {
                    nextTerminated = it
                    terminatedTables = it
                }
                tournamentsRes.onSuccess {
                    nextTournaments = it
                    myTournaments = it
                }
                savedHandsRes.onSuccess { resp ->
                    savedHands = resp.hands
                    ScreenDataCache.putBookmarkedHands(session.serverUrl, session.userId, resp)
                }
                myStatsRes?.onSuccess { resp ->
                    myStats = resp
                }
                clubsRes
                    .onSuccess {
                        sessionStore.replaceSavedClubs(it, session.serverUrl)
                        nextClubs = it
                        myClubs = it
                    }
                    .onFailure {
                        if (nextClubs.isEmpty()) {
                            nextClubs = sessionStore.savedClubs(session.serverUrl)
                            myClubs = nextClubs
                        }
                    }

                ScreenDataCache.putLobby(
                    serverUrl = session.serverUrl,
                    userId = session.userId,
                    snapshot = ScreenDataCacheStore.LobbySnapshot(
                        walletCenti = nextWallet,
                        activeTables = nextActive,
                        terminatedTables = nextTerminated,
                        myTournaments = nextTournaments,
                        clubs = nextClubs,
                    ),
                )
            }
            hasLoadedLobby = true
            refreshing = false
            pullRefreshing = false
        }
    }

    fun tryJoinRoomCode(rawCode: String) {
        val code = LobbyInputValidator.validateRoomOrTableId(rawCode).getOrElse { err ->
            joinError = err.message ?: "Enter a table link or code"
            return
        }
        scope.launch {
            joining = true
            joinError = null
            api.getTableView(session.serverUrl, session.accessToken, code)
                .onSuccess { detail ->
                    joining = false
                    val idOrCode = detail.roomCode?.takeIf { it.isNotBlank() } ?: detail.tableId.toString()
                    onOpenTable(idOrCode, detail.roomCode, detail.tableName, detail.tableId)
                }
                .onFailure { err ->
                    joining = false
                    val msg = err.message.orEmpty()
                    joinError = when {
                        msg.contains("404") || msg.contains("not_found", ignoreCase = true) ->
                            "Table '$code' was not found or has closed."
                        msg.contains("403") || msg.contains("forbidden", ignoreCase = true) ->
                            "You do not have access to table '$code'."
                        else -> msg.ifBlank { "Unable to join '$code'" }
                    }
                }
        }
    }

    fun launchQuickSeat(
        variant: String = quickSeatVariant,
        maxSeats: Int = quickSeatMaxSeats,
        forceSwitch: Boolean = false,
    ) {
        if (launchingQuickSeat) return
        val existing = activeTables.firstOrNull { it.isQuickSeat }
        if (existing != null && !forceSwitch) {
            showQuickSeatSheet = false
            onOpenTable(existing.tableId.toString(), null, existing.tableName, existing.tableId)
            return
        }
        launchingQuickSeat = true
        statusError = null
        infoNotice = null
        onDismissLobbyNotice()
        showQuickSeatSheet = false
        val minLookup = remoteConfig.quickSeat.lookupMinMs.coerceIn(0L, 15_000L)
        val maxLookup = remoteConfig.quickSeat.lookupMaxMs.coerceIn(minLookup, 15_000L)
        val durationMs = if (maxLookup > minLookup) {
            kotlin.random.Random.nextLong(minLookup, maxLookup + 1L)
        } else {
            minLookup
        }
        quickSeatLookupDurationMs = durationMs
        quickSeatLookupActive = true
        quickSeatLaunchJob = scope.launch {
            val startedAt = System.currentTimeMillis()
            val result = api.launchQuickSeatTable(session.serverUrl, session.accessToken, variant, maxSeats)
            if (result.isSuccess) {
                val remainingMs = (durationMs - (System.currentTimeMillis() - startedAt)).coerceAtLeast(0L)
                if (remainingMs > 0L) delay(remainingMs)
            }
            quickSeatLaunchJob = null
            launchingQuickSeat = false
            quickSeatLookupActive = false
            result
                .onSuccess { created ->
                    onOpenTable(created.tableId.toString(), null, created.tableName, created.tableId)
                }
                .onFailure { err ->
                    statusError = err.userFriendlyMessage("Unable to open Quick Seat table")
                }
        }
    }

    LaunchedEffect(session.userId, session.serverUrl) {
        refreshLobby()
    }

    Scaffold(
        containerColor = PokerColors.DeepBg,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PokerColors.SheetBg),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable { showAvatarPicker = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                PokerAvatarBadge(
                                    avatarId = session.avatarId,
                                    displayName = session.displayName,
                                    size = 36.dp,
                                    borderColor = PokerColors.Gold,
                                    borderWidth = 1.5.dp,
                                    bgFallback = PokerColors.FeltCenter,
                                    initialColor = PokerColors.Gold,
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(PokerColors.Gold)
                                        .border(1.dp, PokerColors.SheetBg, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Change avatar",
                                        tint = PokerColors.OnGold,
                                        modifier = Modifier.size(8.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = formatPlayerDisplayName(session.displayName),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable(
                                        enabled = !com.example.clubpoker.BuildConfig.DEBUG && com.example.clubpoker.BuildConfig.ALLOW_ENV_SWITCH,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        val now = System.currentTimeMillis()
                                        nameTapCount = if (now - lastNameTapMs > 2000L) 1 else nameTapCount + 1
                                        lastNameTapMs = now
                                        if (nameTapCount >= 5) {
                                            nameTapCount = 0
                                            showSwitchServerDialog = true
                                        }
                                    },
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(PokerColors.Gold.copy(alpha = 0.12f))
                                        .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                                        .clickable { onOpenBilling() }
                                        .padding(horizontal = 7.dp, vertical = 1.5.dp),
                                ) {
                                    Text(
                                        text = formatLobbyWalletLabel(walletCenti),
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        color = PokerColors.GoldBright,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        if (com.example.clubpoker.BuildConfig.DEBUG) {
                            ActiveServerPill(
                                serverUrl = session.serverUrl,
                                onClick = { showSwitchServerDialog = true },
                            )
                        } else if (
                            com.example.clubpoker.BuildConfig.ALLOW_ENV_SWITCH &&
                            ServerEnvironment.presetFor(session.serverUrl) == ServerPreset.FLY
                        ) {
                            ProdWarningPill(
                                onClick = { showSwitchServerDialog = true },
                                modifier = Modifier.padding(end = 2.dp),
                            )
                        }
                        NotificationBellButton(
                            unreadCount = unreadNotificationsCount,
                            onClick = onOpenNotifications,
                        )
                        IconButton(onClick = { showAccountMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Account Menu", tint = PokerColors.TextPrimary)
                        }
                    },
                )
                PokerHairlineDivider(color = PokerColors.BorderSubtle)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val activeNotice = infoNotice ?: lobbyNotice
            val errText = statusError
            if (activeNotice != null || errText != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    com.example.clubpoker.ui.common.TopMessageBanner(
                        message = activeNotice,
                        tone = com.example.clubpoker.ui.common.TopBannerTone.NOTICE,
                        maxWidth = 720.dp,
                        onDismiss = {
                            infoNotice = null
                            onDismissLobbyNotice()
                        },
                    )
                    val isBillingErr = errText != null && (
                        errText.contains("credit", ignoreCase = true) ||
                            errText.contains("wallet", ignoreCase = true)
                        )
                    com.example.clubpoker.ui.common.TopMessageBanner(
                        message = errText,
                        tone = com.example.clubpoker.ui.common.TopBannerTone.ERROR,
                        maxWidth = 720.dp,
                        actionLabel = if (isBillingErr) "Top Up" else null,
                        actionStylePill = isBillingErr,
                        onAction = if (isBillingErr) {
                            {
                                statusError = null
                                onOpenBilling()
                            }
                        } else {
                            null
                        },
                        onDismiss = { statusError = null },
                    )
                }
            }
            PullToRefreshBox(
                isRefreshing = pullRefreshing,
                onRefresh = { refreshLobby(userPull = true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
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

        // Featured Quick Seat card for new players with no clubs or live tables yet
            if (hasLoadedLobby && myClubs.isEmpty() && activeTables.isEmpty()) {
                item {
                    PokerSurfaceCard(
                        accentBorder = true,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "Quick Seat",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PokerColors.TextPrimary,
                                    )
                                    Text(
                                        text = "Jump straight into a 10/20 table — no invite needed",
                                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                        color = PokerColors.GoldBright,
                                    )
                                }
                                PokerStatusPill(
                                    text = "INSTANT",
                                    tone = PokerPillTone.GOLD,
                                    leadingDot = true,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                quickSeatVariants.forEach { v ->
                                    val selected = quickSeatVariant == v
                                    FilterChip(
                                        selected = selected,
                                        onClick = { quickSeatVariant = v },
                                        label = { Text(v, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                        colors = pokerFilterChipColors(),
                                        border = pokerFilterChipBorder(selected),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                QUICK_SEAT_SEAT_OPTIONS.forEach { (seats, label) ->
                                    val selected = quickSeatMaxSeats == seats
                                    FilterChip(
                                        selected = selected,
                                        onClick = { quickSeatMaxSeats = seats },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        },
                                        colors = pokerFilterChipColors(),
                                        border = pokerFilterChipBorder(selected),
                                    )
                                }
                            }
                            Text(
                                text = QUICK_SEAT_HUD_NOTICE,
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.TextMuted.copy(alpha = 0.85f),
                                modifier = Modifier.testTag("quick_seat_hero_hud_notice"),
                            )
                            PokerPrimaryButton(
                                text = if (launchingQuickSeat) "Seating you…" else "Play Now",
                                onClick = { launchQuickSeat() },
                                enabled = !launchingQuickSeat,
                                loading = launchingQuickSeat,
                                icon = Icons.Default.Bolt,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // TABLES Section Header (list renders first, actions below)
            item {
                val displayedTableCount = if (showTerminatedTab) terminatedTables.size else activeTables.size
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(PokerColors.Gold.copy(alpha = 0.14f))
                                    .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                PokerTableIcon()
                            }
                            Text(
                                text = "Tables",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                                color = PokerColors.TextPrimary,
                            )
                        }
                        if (displayedTableCount > 3) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(PokerColors.Gold.copy(alpha = 0.12f))
                                    .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(999.dp))
                                    .clickable { showAllTables = !showAllTables }
                                    .testTag("lobby_tables_toggle")
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = if (showAllTables) "Show Less" else "Show All ($displayedTableCount)",
                                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = PokerColors.GoldBright,
                                )
                            }
                        }
                    }
                }
            }

            // Active & Terminated Tables Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val liveSelected = !showTerminatedTab
                        FilterChip(
                            selected = liveSelected,
                            onClick = {
                                showTerminatedTab = false
                                showAllTables = false
                            },
                            label = {
                                Text(
                                    text = "Live (${activeTables.size})",
                                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(liveSelected),
                        )
                        val historySelected = showTerminatedTab
                        FilterChip(
                            selected = historySelected,
                            onClick = {
                                showTerminatedTab = true
                                showAllTables = false
                            },
                            label = {
                                Text(
                                    text = "History (${terminatedTables.size})",
                                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(historySelected),
                        )
                    }
                    if (refreshing) {
                        Text("Syncing...", style = MaterialTheme.typography.labelSmall, color = PokerColors.TextMuted)
                    }
                }
            }

            if (showTerminatedTab) {
                if (terminatedTables.isEmpty()) {
                    item {
                        PokerSurfaceCard(cornerRadius = 14.dp, contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "No terminated tables yet.",
                                color = PokerColors.TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                } else {
                    val visibleTerminated = if (showAllTables) terminatedTables else terminatedTables.take(3)
                    items(visibleTerminated, key = { it.tableId }) { table ->
                        PokerSurfaceCard(
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                onOpenTableLedger(table.tableId.toString(), table.tableName)
                            },
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (table.clubId != null) {
                                        Text(
                                            text = table.clubName?.takeIf { it.isNotBlank() }
                                                ?: clubNameById[table.clubId]
                                                ?: "Club",
                                            color = PokerColors.Gold,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                                        )
                                    } else {
                                        Text(
                                            text = "Private Table",
                                            color = PokerColors.TextMuted,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    PokerStatusPill(text = "Ended", tone = PokerPillTone.NEUTRAL)
                                }
                                Text(
                                    text = table.tableName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${table.variant.uppercase()} • ${table.smallBlind}/${table.bigBlind}",
                                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                        color = PokerColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { onOpenHandHistory(table.tableId.toString(), table.tableName) },
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, PokerColors.BorderSubtle),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.History,
                                                contentDescription = null,
                                                tint = PokerColors.TextPrimary,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Hands", color = PokerColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        OutlinedButton(
                                            onClick = { onOpenTableLedger(table.tableId.toString(), table.tableName) },
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, PokerColors.BorderGold),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text("Ledger", color = PokerColors.GoldBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (activeTables.isEmpty()) {
                item {
                    PokerSurfaceCard(cornerRadius = 14.dp, contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "No active tables yet. Tap 'Host Table' below to start a game.",
                            color = PokerColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            } else {
                val visibleActive = if (showAllTables) activeTables else activeTables.take(3)
                items(visibleActive, key = { it.tableId }) { table ->
                    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
                    PokerSurfaceCard(
                        accentBorder = table.tournamentId != null || table.isQuickSeat,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(14.dp),
                        onClick = {
                            onOpenTable(
                                table.roomCode ?: table.tableId.toString(),
                                table.roomCode,
                                table.tableName,
                                table.tableId,
                            )
                        },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (table.tournamentId != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                                    ) {
                                        PokerStatusPill(
                                            text = "TOURNAMENT",
                                            tone = PokerPillTone.GOLD,
                                        )
                                        Text(
                                            text = table.tournamentName?.takeIf { it.isNotBlank() }
                                                ?: table.clubName?.takeIf { it.isNotBlank() }
                                                ?: "Tournament",
                                            color = PokerColors.GoldBright,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                } else if (table.clubId != null) {
                                    Text(
                                        text = table.clubName?.takeIf { it.isNotBlank() }
                                            ?: clubNameById[table.clubId]
                                            ?: "Club",
                                        color = PokerColors.Gold,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                                    )
                                } else if (table.isQuickSeat) {
                                    PokerStatusPill(
                                        text = "Quick Seat",
                                        tone = PokerPillTone.GOLD,
                                        icon = Icons.Default.Bolt,
                                    )
                                } else {
                                    Text(
                                        text = "Private Table",
                                        color = PokerColors.TextMuted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                PokerStatusPill(
                                    text = "${table.seatedPlayers}/${table.maxSeats}",
                                    tone = if (table.seatedPlayers > 0) PokerPillTone.LIVE else PokerPillTone.NEUTRAL,
                                    leadingDot = table.seatedPlayers > 0,
                                    icon = if (table.seatedPlayers == 0) Icons.Default.Group else null,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = table.tableName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (table.terminating) {
                                    PokerStatusPill(text = "Closing", tone = PokerPillTone.DANGER)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (table.tournamentId != null) {
                                    Text(
                                        text = "${table.variant.uppercase()} • Blinds ${table.smallBlind}/${table.bigBlind}",
                                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                        color = PokerColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Button(
                                        onClick = {
                                            onOpenTable(
                                                table.roomCode ?: table.tableId.toString(),
                                                table.roomCode,
                                                table.tableName,
                                                table.tableId,
                                            )
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PokerColors.Gold,
                                            contentColor = PokerColors.OnGold,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                    ) {
                                        Text("Play", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    val hostSuffix = if (!table.isQuickSeat && !table.launchedByName.isNullOrBlank()) {
                                        " • Host: ${table.launchedByName}"
                                    } else {
                                        ""
                                    }
                                    Text(
                                        text = "${table.variant.uppercase()} • ${table.smallBlind}/${table.bigBlind} • Buy-in ${nf.format(table.minBuyin)}–${nf.format(table.maxBuyin)}$hostSuffix",
                                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                        color = PokerColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = { onOpenTableLedger(table.tableId.toString(), table.tableName) },
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, PokerColors.BorderGold),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text("Ledger", color = PokerColors.GoldBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        if (table.canTerminate && !table.terminating) {
                                            OutlinedButton(
                                                onClick = { terminateTarget = table },
                                                shape = RoundedCornerShape(9.dp),
                                                border = BorderStroke(1.dp, PokerColors.CrimsonFold.copy(alpha = 0.7f)),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.padding(start = 6.dp),
                                            ) {
                                                Text(
                                                    text = if (table.isQuickSeat) "Leave" else "End",
                                                    color = PokerColors.SignalPoor,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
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

            // Primary Table Actions (below Live / History table list for quick access to active tables)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showCreateSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.Gold,
                            contentColor = Color(0xFF1A1304),
                        ),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Host Table",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            joinError = null
                            val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                                ?.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
                            if (joinCode.isBlank() && clip.length in 5..8 && clip.all { it.isLetterOrDigit() }) {
                                joinCode = clip.uppercase()
                            }
                            showJoinDialog = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        border = BorderStroke(1.5.dp, PokerColors.EmeraldAction),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = null,
                                tint = PokerColors.SignalGood,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = "Join Code",
                                color = PokerColors.SignalGood,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val existing = activeTables.firstOrNull { it.isQuickSeat }
                            if (existing != null) {
                                onOpenTable(existing.tableId.toString(), null, existing.tableName, existing.tableId)
                            } else {
                                showQuickSeatSheet = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .testTag("lobby_quick_seat_btn"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.EmeraldAction,
                            contentColor = Color.White,
                        ),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Quick Seat",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 1-Tap My Clubs Strip
            item {
                Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = PokerColors.BorderSubtle, thickness = 0.75.dp)
                    if (myTournaments.isNotEmpty()) {
                        val visibleTournaments = if (showAllTournaments) myTournaments else myTournaments.take(3)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(PokerColors.Gold.copy(alpha = 0.14f))
                                            .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.EmojiEvents,
                                            contentDescription = null,
                                            tint = PokerColors.Gold,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = "Tournaments",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp,
                                        color = PokerColors.TextPrimary,
                                    )
                                }
                                if (myTournaments.size > 3) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .heightIn(min = 34.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(PokerColors.Gold.copy(alpha = 0.12f))
                                            .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(999.dp))
                                            .clickable { showAllTournaments = !showAllTournaments }
                                            .testTag("lobby_tournaments_toggle")
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = if (showAllTournaments) "Show Less" else "Show All (${myTournaments.size})",
                                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                            fontWeight = FontWeight.SemiBold,
                                            color = PokerColors.GoldBright,
                                        )
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                visibleTournaments.forEach { mt ->
                                    PokerSurfaceCard(
                                        accentBorder = true,
                                        cornerRadius = 14.dp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                        onClick = {
                                            onOpenTournament(
                                                mt.clubId,
                                                mt.clubName,
                                                mt.tournamentId,
                                                mt.inviteCode.takeIf { it.isNotBlank() },
                                            )
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = mt.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PokerColors.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${mt.clubName} • ${mt.status.label}" +
                                                        if (mt.clubMembershipStatus != "active") " • Guest" else "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PokerColors.Gold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            PokerStatusPill(
                                                text = if (mt.myStatus == com.example.clubpoker.data.TournamentEntryStatus.SEATED && mt.tableId != null) "Play →" else "Open →",
                                                tone = PokerPillTone.GOLD,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        PokerHairlineDivider(
                            color = PokerColors.BorderSubtle,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(PokerColors.Gold.copy(alpha = 0.14f))
                                    .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    tint = PokerColors.Gold,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = "Clubs",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                                color = PokerColors.TextPrimary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.Gold.copy(alpha = 0.12f))
                                .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenClubs)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (myClubs.isEmpty()) "Create / Join" else "Manage / Join",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PokerColors.GoldBright,
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = PokerColors.GoldBright,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }

                    if (myClubs.isEmpty()) {
                        PokerSurfaceCard(
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(12.dp),
                            onClick = onOpenClubs,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PokerColors.Gold.copy(alpha = 0.14f))
                                        .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = PokerColors.Gold)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Create or Join a Club",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PokerColors.TextPrimary,
                                    )
                                    Text(
                                        text = "Host private club games with persistent ledgers",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PokerColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = PokerColors.TextMuted)
                            }
                        }
                    } else {
                        val sortedClubs = myClubs.sortedWith(
                            compareByDescending<com.example.clubpoker.data.ClubSummary> { club ->
                                activeTables.count { it.clubId == club.clubId }
                            }.thenByDescending { it.isActive }
                                .thenBy { it.name.lowercase() },
                        )
                        if (sortedClubs.size <= 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                sortedClubs.forEach { club ->
                                    val liveCount = activeTables.count { it.clubId == club.clubId }
                                    LobbyClubCard(
                                        club = club,
                                        liveCount = liveCount,
                                        onClick = { if (club.isActive) onSelectClub(club) else onOpenClubs() },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                sortedClubs.take(6).forEach { club ->
                                    val liveCount = activeTables.count { it.clubId == club.clubId }
                                    LobbyClubCard(
                                        club = club,
                                        liveCount = liveCount,
                                        onClick = { if (club.isActive) onSelectClub(club) else onOpenClubs() },
                                        modifier = Modifier.width(176.dp),
                                    )
                                }
                                if (sortedClubs.size > 6) {
                                    PokerSurfaceCard(
                                        accentBorder = true,
                                        cornerRadius = 14.dp,
                                        contentPadding = PaddingValues(8.dp),
                                        onClick = onOpenClubs,
                                        modifier = Modifier
                                            .width(112.dp)
                                            .height(74.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ChevronRight,
                                                contentDescription = null,
                                                tint = PokerColors.GoldBright,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = "See All (${sortedClubs.size})",
                                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                                fontWeight = FontWeight.Bold,
                                                color = PokerColors.GoldBright,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // STATS Section (aligned with Tournaments / Clubs / Tables header & card tokens)
            if (remoteConfig.stats.enabled) {
                item {
                    Column(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PokerHairlineDivider(color = PokerColors.BorderSubtle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(PokerColors.Gold.copy(alpha = 0.14f))
                                        .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BarChart,
                                        contentDescription = null,
                                        tint = PokerColors.Gold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = "Stats",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.2).sp,
                                    color = PokerColors.TextPrimary,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(PokerColors.Gold.copy(alpha = 0.12f))
                                    .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(999.dp))
                                    .clickable { onOpenStats() }
                                    .testTag("lobby_stats_open_btn")
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "Open",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PokerColors.GoldBright,
                                )
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = PokerColors.GoldBright,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        PokerSurfaceCard(
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(0.dp),
                            onClick = onOpenStats,
                            modifier = Modifier.testTag("lobby_stats_card"),
                        ) {
                            val st = myStats
                            if (st != null && st.handsDealt > 0L) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LobbyStatKpi(
                                        label = "HANDS",
                                        value = st.handsDealt.toString(),
                                        valueColor = PokerColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    LobbyStatKpi(
                                        label = "VPIP",
                                        value = com.example.clubpoker.data.formatStatsPct(st.basics.vpip),
                                        valueColor = PokerColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    LobbyStatKpi(
                                        label = "PFR",
                                        value = com.example.clubpoker.data.formatStatsPct(st.basics.pfr),
                                        valueColor = PokerColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    val bbVal = st.basics.bbPer100
                                    LobbyStatKpi(
                                        label = "BB/100",
                                        value = com.example.clubpoker.data.formatBbPer100(bbVal),
                                        valueColor = if (bbVal > 0.05) PokerColors.SignalGood else if (bbVal < -0.05) PokerColors.SignalPoor else PokerColors.TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (st == null) "Loading VPIP, PFR & BB/100…" else "Play hands to unlock VPIP, PFR & BB/100",
                                        fontSize = 12.sp,
                                        color = PokerColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = PokerColors.TextMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // SAVED HANDS Section (standalone section with matching Lobby header tokens)
            item {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PokerHairlineDivider(color = PokerColors.BorderSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(PokerColors.Gold.copy(alpha = 0.14f))
                                    .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = null,
                                    tint = PokerColors.Gold,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            Text(
                                text = "Saved Hands",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                                color = PokerColors.TextPrimary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.Gold.copy(alpha = 0.12f))
                                .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(999.dp))
                                .clickable { onOpenSavedHands() }
                                .testTag("lobby_saved_hands_open_btn")
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (savedHands.size > 3) "Show All (${savedHands.size})" else "Open",
                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                fontWeight = FontWeight.SemiBold,
                                color = PokerColors.GoldBright,
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = PokerColors.GoldBright,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    if (savedHands.isEmpty()) {
                        PokerSurfaceCard(
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            onClick = onOpenSavedHands,
                            modifier = Modifier.testTag("lobby_saved_hands_card"),
                        ) {
                            Text(
                                text = "No saved hands yet. Bookmark hands during replay to revisit them here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            savedHands.take(3).forEach { hand ->
                                LobbySavedHandRow(
                                    hand = hand,
                                    onClick = { onOpenHandReplay(hand.handId) },
                                )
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

    if (showJoinDialog) {
        val liveRecentCodes = recentCodes.filter { code ->
            activeTables.any { it.roomCode.equals(code, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { if (!joining) showJoinDialog = false },
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            containerColor = PokerColors.SheetBg,
            title = { Text("Join Table", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = {
                            joinCode = LobbyInputValidator.sanitizeRoomOrTableId(it)
                            joinError = null
                        },
                        placeholder = { Text("Paste table link or code") },
                        singleLine = true,
                        isError = joinError != null,
                        colors = pokerOutlinedTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lobby_join_code_input"),
                    )
                    if (joinError != null) {
                        Text(
                            text = joinError.orEmpty(),
                            color = PokerColors.ErrorTint,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (liveRecentCodes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            liveRecentCodes.take(4).forEach { code ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        showJoinDialog = false
                                        tryJoinRoomCode(code)
                                    },
                                    label = { Text(code, fontFamily = FontFamily.Monospace) },
                                    colors = pokerFilterChipColors(),
                                    border = pokerFilterChipBorder(false),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = joinCode.isNotBlank() && !joining,
                    onClick = {
                        showJoinDialog = false
                        tryJoinRoomCode(joinCode)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction),
                    modifier = Modifier.testTag("lobby_join_btn"),
                ) {
                    Text(if (joining) "Joining..." else "Join Table", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !joining, onClick = { showJoinDialog = false }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }

    if (showAccountMenu) {
        LobbyAccountMenuBottomSheet(
            displayName = session.displayName,
            walletLabel = formatLobbyWalletLabel(walletCenti),
            statsEnabled = remoteConfig.stats.enabled,
            onOpenWallet = {
                showAccountMenu = false
                onOpenBilling()
            },
            onOpenStats = {
                showAccountMenu = false
                onOpenStats()
            },
            onOpenSavedHands = {
                showAccountMenu = false
                onOpenSavedHands()
            },
            onOpenProfile = {
                showAccountMenu = false
                showAvatarPicker = true
            },
            onOpenFairDeal = {
                showAccountMenu = false
                showFairDealGuide = true
            },
            onOpenSupport = {
                showAccountMenu = false
                onOpenGrievance()
            },
            onSignOut = {
                showAccountMenu = false
                onSignOut()
            },
            biometricLockEnabled = biometricLockEnabled,
            biometricLockBusy = biometricLockBusy,
            biometricLockError = biometricLockError,
            onToggleBiometricLock = onToggleBiometricLock,
            onDismiss = {
                onClearBiometricLockError()
                showAccountMenu = false
            },
        )
    }

    if (showFairDealGuide) {
        com.example.clubpoker.ui.components.FairDealSecuritySheet(
            liveContext = null,
            onDismiss = { showFairDealGuide = false },
        )
    }

    if (showAvatarPicker) {
        AvatarPickerBottomSheet(
            displayName = session.displayName,
            currentAvatarId = session.avatarId,
            onDismiss = { showAvatarPicker = false },
            onSaveProfile = { nextName, chosenAvatar ->
                api.updateMyProfile(session.serverUrl, session.accessToken, nextName, chosenAvatar)
                    .onSuccess { saved ->
                        onProfileUpdated(saved.displayName.ifEmpty { nextName }, saved.avatarId)
                    }
            },
            onCheckDisplayName = { candidate ->
                api.checkDisplayNameAvailability(session.serverUrl, session.accessToken, candidate)
            },
            onDeleteAccount = { onDeleteAccount() },
        )
    }

    if (showQuickSeatSheet) {
        val qsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val existingQuickSeat = activeTables.firstOrNull { it.isQuickSeat }
        ModalBottomSheet(
            onDismissRequest = { if (!launchingQuickSeat) showQuickSeatSheet = false },
            sheetState = qsSheetState,
            containerColor = PokerColors.SheetBg,
            contentColor = PokerColors.TextPrimary,
            dragHandle = { PokerSheetDragHandle() },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Quick Seat",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = PokerColors.TextPrimary,
                    )
                    if (existingQuickSeat != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        PokerPrimaryButton(
                            text = "Resume ${existingQuickSeat.tableName}",
                            onClick = {
                                showQuickSeatSheet = false
                                onOpenTable(
                                    existingQuickSeat.tableId.toString(),
                                    null,
                                    existingQuickSeat.tableName,
                                    existingQuickSeat.tableId,
                                )
                            },
                            enabled = !launchingQuickSeat,
                            containerColor = PokerColors.EmeraldAction,
                            contentColor = Color.White,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Or switch to another table (leaves current)",
                            style = MaterialTheme.typography.bodySmall,
                            color = PokerColors.TextMuted,
                        )
                    } else {
                        Text(
                            text = "Jump straight into a 10/20 table — no invite needed",
                            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                            color = PokerColors.TextMuted,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickSeatVariants.forEach { v ->
                        val selected = quickSeatVariant == v
                        FilterChip(
                            selected = selected,
                            onClick = { quickSeatVariant = v },
                            label = { Text(v, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(selected),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QUICK_SEAT_SEAT_OPTIONS.forEach { (seats, label) ->
                        val selected = quickSeatMaxSeats == seats
                        FilterChip(
                            selected = selected,
                            onClick = { quickSeatMaxSeats = seats },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            modifier = Modifier.testTag("quick_seat_sheet_seats_$seats"),
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(selected),
                        )
                    }
                }
                Text(
                    text = QUICK_SEAT_HUD_NOTICE,
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("quick_seat_sheet_hud_notice"),
                )
                PokerPrimaryButton(
                    text = if (launchingQuickSeat) "Seating you…" else "Play Now",
                    onClick = { launchQuickSeat(variant = quickSeatVariant, maxSeats = quickSeatMaxSeats, forceSwitch = true) },
                    enabled = !launchingQuickSeat,
                    loading = launchingQuickSeat,
                    icon = Icons.Default.Bolt,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showCreateSheet) {
        CreateTableBottomSheet(
            api = api,
            session = session,
            userPrefs = userPrefs,
            hostableClubs = myClubs.filter { it.isActive && (it.isAdminOrManager || it.allowMembersToHost) },
            onDismiss = { showCreateSheet = false },
            onCreated = { created, name ->
                showCreateSheet = false
                onOpenTable(
                    created.roomCode.ifBlank { created.tableId.toString() },
                    created.roomCode.takeIf { it.isNotBlank() },
                    name,
                    created.tableId,
                )
            },
        )
    }

    val targetToTerminate = terminateTarget
    if (targetToTerminate != null) {
        AlertDialog(
            onDismissRequest = { if (!terminating) terminateTarget = null },
            containerColor = PokerColors.SheetBg,
            title = {
                Text(
                    if (targetToTerminate.isQuickSeat) "Leave Quick Seat Table?" else "End Table?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = if (targetToTerminate.isQuickSeat) {
                        "Leave your seat at \"${targetToTerminate.tableName}\"?"
                    } else {
                        "If a hand is currently in progress, \"${targetToTerminate.tableName}\" will finish the hand first and then close and record all stacks in the ledger. Otherwise it will close immediately. Ledger and hand history are kept."
                    },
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
                                if (resp.terminated || targetToTerminate.isQuickSeat) {
                                    onTableClosed(targetToTerminate.tableId)
                                } else {
                                    statusError = "\"${targetToTerminate.tableName}\" will end once the current hand finishes."
                                }
                                refreshLobby()
                            }.onFailure { err ->
                                terminating = false
                                terminateTarget = null
                                val msg = err.message.orEmpty()
                                val isNotFound = msg.contains("404") ||
                                    msg.contains("not_found", ignoreCase = true) ||
                                    msg.contains("table not found", ignoreCase = true)
                                if (isNotFound) {
                                    onTableClosed(targetToTerminate.tableId)
                                    statusError = null
                                    infoNotice = "This table has already ended."
                                    refreshLobby()
                                } else {
                                    statusError = msg.ifBlank { "Failed to terminate table" }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.CrimsonFold,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        if (targetToTerminate.isQuickSeat) {
                            if (terminating) "Leaving…" else "Leave"
                        } else {
                            if (terminating) "Ending…" else "End Table"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !terminating,
                    onClick = { terminateTarget = null },
                ) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }

    if (quickSeatLookupActive) {
        QuickSeatLookupOverlay(
            variant = quickSeatVariant,
            maxSeats = quickSeatMaxSeats,
            durationMs = quickSeatLookupDurationMs,
            onCancel = {
                quickSeatLaunchJob?.cancel()
                quickSeatLaunchJob = null
                quickSeatLookupActive = false
                launchingQuickSeat = false
            },
            modifier = Modifier.zIndex(100f),
        )
    }

    if ((com.example.clubpoker.BuildConfig.DEBUG || com.example.clubpoker.BuildConfig.ALLOW_ENV_SWITCH) && showSwitchServerDialog) {
        SwitchServerDialog(
            api = api,
            currentServerUrl = session.serverUrl,
            restrictedToSandboxAndProd = !com.example.clubpoker.BuildConfig.DEBUG,
            onDismiss = { showSwitchServerDialog = false },
            onConfirmSwitch = { targetUrl ->
                showSwitchServerDialog = false
                onSwitchServer(targetUrl)
            },
        )
    }
}

@Composable
private fun SwitchServerDialog(
    api: PokerApiClient,
    currentServerUrl: String,
    restrictedToSandboxAndProd: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmSwitch: (String) -> Unit,
) {
    var candidateUrl by remember(currentServerUrl) { mutableStateOf(currentServerUrl) }
    var urlError by remember(currentServerUrl) { mutableStateOf<String?>(null) }
    val selectedPreset = ServerEnvironment.presetFor(candidateUrl)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PokerColors.SheetBg,
        title = { Text(if (restrictedToSandboxAndProd) "Switch Environment" else "Switch Server", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current: ${ServerEnvironment.shortLabel(currentServerUrl)} ($currentServerUrl)",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.Gold,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = "Switching servers signs you out so you can re-authenticate on the selected server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
                if (restrictedToSandboxAndProd) {
                    listOf(
                        Triple(ServerEnvironment.FLY_SANDBOX_URL, "Fly Sandbox (Default)", "QA & sandbox environment"),
                        Triple(ServerEnvironment.FLY_URL, "Fly Production", "Live production servers — use with care"),
                    ).forEach { (url, title, desc) ->
                        val isSelected = ServerEnvironment.normalizeKey(candidateUrl) == ServerEnvironment.normalizeKey(url)
                        val isProd = url == ServerEnvironment.FLY_URL
                        Card(
                            onClick = {
                                candidateUrl = url
                                urlError = null
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) PokerColors.GoldSoft else PokerColors.DeepBg,
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) PokerColors.Gold else PokerColors.SurfaceElevated,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isProd) PokerColors.CrimsonFold else PokerColors.SignalFair),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) PokerColors.Gold else PokerColors.TextPrimary,
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PokerColors.TextMuted,
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PokerColors.Gold, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                } else {
                listOf(
                    listOf(
                        ServerPreset.FLY_SANDBOX to ServerEnvironment.FLY_SANDBOX_URL,
                        ServerPreset.FLY to ServerEnvironment.FLY_URL,
                    ),
                    listOf(
                        ServerPreset.LOCAL to ServerEnvironment.LOCAL_URL,
                        ServerPreset.LAN to ServerEnvironment.MAC_LAN_URL,
                    ),
                ).forEach { rowPresets ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowPresets.forEach { (preset, url) ->
                            val isSelected = selectedPreset == preset
                            OutlinedButton(
                                onClick = {
                                    candidateUrl = url
                                    urlError = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) PokerColors.Gold else PokerColors.SurfaceElevated,
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isSelected) PokerColors.GoldSoft else Color.Transparent,
                                    contentColor = if (isSelected) PokerColors.Gold else PokerColors.TextPrimary,
                                ),
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = PokerColors.Gold)
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(preset.label, maxLines = 1)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = candidateUrl,
                    onValueChange = {
                        candidateUrl = it
                        if (urlError != null) {
                            urlError = api.normalizeAndValidateServerUrl(it).exceptionOrNull()?.message
                        }
                    },
                    label = { Text("Server URL") },
                    singleLine = true,
                    isError = urlError != null,
                    supportingText = urlError?.let { msg -> { Text(msg) } },
                    colors = pokerOutlinedTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    api.normalizeAndValidateServerUrl(candidateUrl)
                        .onSuccess { normalized -> onConfirmSwitch(normalized) }
                        .onFailure { err -> urlError = err.message ?: "Invalid server URL" }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
            ) {
                Text("Switch & Sign Out", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PokerColors.TextMuted)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateTableBottomSheet(
    api: PokerApiClient,
    session: UserSession,
    userPrefs: UserPreferencesStore,
    hostableClubs: List<com.example.clubpoker.data.ClubSummary> = emptyList(),
    onDismiss: () -> Unit,
    onCreated: (com.example.clubpoker.data.CreatedTable, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val saved = remember { userPrefs.loadTableCreationDefaults() }

    val blindPresets = remember { listOf(10L to 20L, 25L to 50L, 50L to 100L) }
    var selectedClubId by remember { mutableStateOf<Long?>(null) }
    var variant by remember { mutableStateOf(saved.variant) }
    var maxSeats by remember { mutableIntStateOf(saved.maxSeats) }
    var smallBlind by remember { mutableLongStateOf(saved.smallBlind) }
    var bigBlind by remember { mutableLongStateOf(saved.bigBlind) }
    var customBlindsExpanded by remember {
        mutableStateOf(blindPresets.none { (sb, bb) -> sb == saved.smallBlind && bb == saved.bigBlind })
    }
    var customTableName by remember { mutableStateOf(formatAutoTableName(saved.variant.wireValue)) }
    var hasEditedTableName by remember { mutableStateOf(false) }
    var smallBlindText by remember { mutableStateOf(saved.smallBlind.toString()) }
    var bigBlindText by remember { mutableStateOf(saved.bigBlind.toString()) }
    var minBuyinText by remember { mutableStateOf(saved.minBuyin.toString()) }
    var maxBuyinText by remember { mutableStateOf(saved.maxBuyin.toString()) }
    var actionClockMs by remember { mutableStateOf<Long?>(saved.actionClockMs) }
    var timebankInitialMs by remember { mutableLongStateOf(saved.timebankInitialMs) }
    var timebankMaxChips by remember { mutableIntStateOf(saved.timebankMaxChips.coerceIn(1, 10)) }
    var disconnectGraceMs by remember { mutableLongStateOf(saved.disconnectGraceMs) }
    var allowRit by remember { mutableStateOf(saved.allowRunItTwice) }
    var allowRabbit by remember { mutableStateOf(saved.allowRabbitHunt) }
    var allowUtgStraddle by remember { mutableStateOf(saved.allowUtgStraddle) }
    var allowMissStraddle by remember { mutableStateOf(saved.allowMississippiStraddle) }
    var requireBuyinApproval by remember { mutableStateOf(saved.requireBuyinApproval) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        contentColor = PokerColors.TextPrimary,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val dismissInput: () -> Unit = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { dismissInput() }) }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Create Private Table", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PokerColors.TextPrimary)

            val suggestedTableName = remember(variant) { formatAutoTableName(variant.wireValue) }
            OutlinedTextField(
                value = customTableName,
                onValueChange = {
                    if (it.length <= 48) {
                        hasEditedTableName = true
                        customTableName = it
                    }
                },
                label = { Text("Table Name") },
                placeholder = { Text(suggestedTableName) },
                trailingIcon = {
                    if (customTableName.isNotEmpty()) {
                        IconButton(onClick = {
                            hasEditedTableName = true
                            customTableName = ""
                        }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear table name",
                                tint = PokerColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                singleLine = true,
                colors = pokerOutlinedTextFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (hostableClubs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Host In:",
                        style = MaterialTheme.typography.labelLarge,
                        color = PokerColors.TextMuted,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val personalSelected = selectedClubId == null
                        FilterChip(
                            selected = personalSelected,
                            onClick = {
                                dismissInput()
                                selectedClubId = null
                            },
                            label = { Text("Personal Table", maxLines = 1, softWrap = false) },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(personalSelected),
                        )
                        hostableClubs.forEach { club ->
                            val clubSelected = selectedClubId == club.clubId
                            FilterChip(
                                selected = clubSelected,
                                onClick = {
                                    dismissInput()
                                    selectedClubId = club.clubId
                                },
                                label = { Text(club.name, maxLines = 1, softWrap = false) },
                                colors = pokerFilterChipColors(),
                                border = pokerFilterChipBorder(clubSelected),
                            )
                        }
                    }
                }
            }

            // Variant selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TableVariantOption.entries.forEach { v ->
                    val selected = variant == v
                    FilterChip(
                        selected = selected,
                        onClick = {
                            dismissInput()
                            variant = v
                            if (!hasEditedTableName) {
                                customTableName = formatAutoTableName(v.wireValue)
                            }
                        },
                        label = {
                            Text(
                                text = v.displayLabel,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(selected),
                    )
                }
            }

            // Seats selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Seats:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                listOf(2, 6, 9).forEach { seats ->
                    val selected = maxSeats == seats
                    FilterChip(
                        selected = selected,
                        onClick = {
                            dismissInput()
                            maxSeats = seats
                        },
                        label = { Text("$seats-Max", style = MaterialTheme.typography.labelMedium.tabularNumbers(), maxLines = 1, softWrap = false) },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(selected),
                    )
                }
            }

            // Blinds presets + custom option
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Blinds:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                    blindPresets.forEach { (sb, bb) ->
                        val selected = !customBlindsExpanded && smallBlind == sb && bigBlind == bb
                        FilterChip(
                            selected = selected,
                            onClick = {
                                dismissInput()
                                customBlindsExpanded = false
                                smallBlind = sb
                                bigBlind = bb
                                smallBlindText = sb.toString()
                                bigBlindText = bb.toString()
                                minBuyinText = (bb * 20).toString()
                                maxBuyinText = (bb * 100).toString()
                                error = null
                            },
                            label = { Text("$sb/$bb", style = MaterialTheme.typography.labelMedium.tabularNumbers(), maxLines = 1, softWrap = false) },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(selected),
                        )
                    }
                    val customSelected = customBlindsExpanded || blindPresets.none { (sb, bb) -> sb == smallBlind && bb == bigBlind }
                    FilterChip(
                        selected = customSelected,
                        onClick = {
                            dismissInput()
                            customBlindsExpanded = !customBlindsExpanded
                            if (customBlindsExpanded) {
                                smallBlindText = smallBlind.toString()
                                bigBlindText = bigBlind.toString()
                            }
                        },
                        label = { Text("Custom", maxLines = 1, softWrap = false) },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(customSelected),
                    )
                }

                if (customBlindsExpanded) {
                    val activeSb = smallBlindText.toLongOrNull()?.takeIf { it > 0L }
                    val computedBbText = activeSb?.let { (it * 2L).toString() } ?: "—"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericOutlinedTextField(
                            value = smallBlindText,
                            onValueChange = { filtered ->
                                smallBlindText = filtered
                                filtered.toLongOrNull()?.takeIf { it > 0L }?.let { sb ->
                                    smallBlind = sb
                                    bigBlind = sb * 2L
                                    bigBlindText = (sb * 2L).toString()
                                }
                                error = null
                            },
                            label = "Small Blind",
                            imeAction = ImeAction.Done,
                            onDone = dismissInput,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = computedBbText,
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            label = { Text("Big Blind (2× SB)") },
                            singleLine = true,
                            colors = pokerOutlinedTextFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Buy-in presets & bounds
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Buy-in:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                    listOf(20L to 100L, 40L to 100L, 50L to 200L).forEach { (minMult, maxMult) ->
                        val minVal = bigBlind * minMult
                        val maxVal = bigBlind * maxMult
                        val selected = minBuyinText.toLongOrNull() == minVal && maxBuyinText.toLongOrNull() == maxVal
                        FilterChip(
                            selected = selected,
                            onClick = {
                                dismissInput()
                                minBuyinText = minVal.toString()
                                maxBuyinText = maxVal.toString()
                                error = null
                            },
                            label = { Text("$minMult–$maxMult BB", style = MaterialTheme.typography.labelMedium.tabularNumbers(), maxLines = 1, softWrap = false) },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(selected),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericOutlinedTextField(
                        value = minBuyinText,
                        onValueChange = {
                            minBuyinText = it
                            error = null
                        },
                        label = "Min Buy-in",
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                    NumericOutlinedTextField(
                        value = maxBuyinText,
                        onValueChange = {
                            maxBuyinText = it
                            error = null
                        },
                        label = "Max Buy-in",
                        imeAction = ImeAction.Done,
                        onDone = dismissInput,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Action Timer presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Timer:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                listOf(15_000L to "15s", 20_000L to "20s", 30_000L to "30s", null to "Off").forEach { (ms, label) ->
                    val selected = actionClockMs == ms
                    FilterChip(
                        selected = selected,
                        onClick = {
                            dismissInput()
                            actionClockMs = ms
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium.tabularNumbers(), maxLines = 1, softWrap = false) },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(selected),
                    )
                }
            }

            if (actionClockMs != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Timebank:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                        listOf(0L to "Off", 15_000L to "15s", 30_000L to "30s", 60_000L to "60s").forEach { (ms, label) ->
                            val selected = timebankInitialMs == ms
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    dismissInput()
                                    timebankInitialMs = ms
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium.tabularNumbers(), maxLines = 1, softWrap = false) },
                                colors = pokerFilterChipColors(),
                                border = pokerFilterChipBorder(selected),
                            )
                        }
                    }
                    if (timebankInitialMs > 0L) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("TB Chips:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                            listOf(1, 2, 3, 5).forEach { chips ->
                                val selected = timebankMaxChips == chips
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        dismissInput()
                                        timebankMaxChips = chips
                                    },
                                    label = { Text("$chips×", style = MaterialTheme.typography.labelMedium.tabularNumbers(), maxLines = 1, softWrap = false) },
                                    colors = pokerFilterChipColors(),
                                    border = pokerFilterChipBorder(selected),
                                )
                            }
                        }
                    }
                    Text(
                        text = "Replenishes every 10 hands",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
            }

            // Disconnect Grace presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Grace:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                listOf(30_000L to "30s", 60_000L to "60s", 90_000L to "90s").forEach { (ms, label) ->
                    val selected = disconnectGraceMs == ms
                    FilterChip(
                        selected = selected,
                        onClick = {
                            dismissInput()
                            disconnectGraceMs = ms
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium.tabularNumbers(), maxLines = 1, softWrap = false) },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(selected),
                    )
                }
            }

            PokerHairlineDivider(color = PokerColors.BorderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Allow Run It Twice", style = MaterialTheme.typography.bodyMedium, color = PokerColors.TextPrimary)
                Switch(checked = allowRit, onCheckedChange = { dismissInput(); allowRit = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Allow Rabbit Hunt", style = MaterialTheme.typography.bodyMedium, color = PokerColors.TextPrimary)
                Switch(checked = allowRabbit, onCheckedChange = { dismissInput(); allowRabbit = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("UTG Straddle (2×BB)", style = MaterialTheme.typography.bodyMedium, color = PokerColors.TextPrimary)
                Switch(checked = allowUtgStraddle, onCheckedChange = { dismissInput(); allowUtgStraddle = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Button Straddle (2×BB)", style = MaterialTheme.typography.bodyMedium, color = PokerColors.TextPrimary)
                Switch(checked = allowMissStraddle, onCheckedChange = { dismissInput(); allowMissStraddle = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Buy-in & Reload Approval", style = MaterialTheme.typography.bodyMedium, color = PokerColors.TextPrimary)
                Switch(checked = requireBuyinApproval, onCheckedChange = { dismissInput(); requireBuyinApproval = it })
            }

            if (error != null) {
                Text(error.orEmpty(), color = PokerColors.ErrorTint, style = MaterialTheme.typography.bodySmall)
            }

            PokerPrimaryButton(
                text = if (creating) "Launching..." else "Launch Table",
                onClick = {
                    dismissInput()
                    val resolvedSb = if (customBlindsExpanded) smallBlindText.toLongOrNull() ?: 0L else smallBlind
                    val resolvedBb = if (customBlindsExpanded) resolvedSb * 2L else bigBlind
                    smallBlind = resolvedSb
                    bigBlind = resolvedBb
                    val minBuyin = minBuyinText.toLongOrNull()
                    val maxBuyin = maxBuyinText.toLongOrNull()
                    when {
                        resolvedSb <= 0L || resolvedSb >= resolvedBb -> {
                            error = "Small blind must be positive and less than big blind"
                            return@PokerPrimaryButton
                        }
                        minBuyin == null || maxBuyin == null || minBuyin <= 0L -> {
                            error = "Enter valid positive min and max buy-in values"
                            return@PokerPrimaryButton
                        }
                        minBuyin < resolvedBb -> {
                            error = "Min buy-in must be at least 1 big blind ($resolvedBb)"
                            return@PokerPrimaryButton
                        }
                        minBuyin > maxBuyin -> {
                            error = "Min buy-in ($minBuyin) cannot exceed max buy-in ($maxBuyin)"
                            return@PokerPrimaryButton
                        }
                    }

                    val autoName = customTableName.trim().ifEmpty { formatAutoTableName(variant.wireValue) }
                    val resolvedTbMs = if (actionClockMs != null) timebankInitialMs else 0L
                    val resolvedTbChips = if (resolvedTbMs > 0L) timebankMaxChips else 0

                    scope.launch {
                        creating = true
                        error = null
                        val params = CreateTableParams(
                            tableName = autoName,
                            variant = variant.wireValue,
                            maxSeats = maxSeats,
                            smallBlind = smallBlind,
                            bigBlind = bigBlind,
                            minBuyin = minBuyin,
                            maxBuyin = maxBuyin,
                            actionClockMs = actionClockMs,
                            disconnectGraceMs = disconnectGraceMs,
                            allowRunItTwice = allowRit,
                            allowRabbitHunt = allowRabbit,
                            allowUtgStraddle = allowUtgStraddle,
                            allowMississippiStraddle = allowMissStraddle,
                            timebankInitialMs = resolvedTbMs,
                            timebankMaxChips = resolvedTbChips,
                            timebankReplenishHands = 10,
                            requireBuyinApproval = requireBuyinApproval,
                        )
                        val launchRes = if (selectedClubId != null) {
                            api.createClubTable(
                                serverUrl = session.serverUrl,
                                token = session.accessToken,
                                clubId = selectedClubId!!,
                                tableName = autoName,
                                variant = variant.wireValue,
                                maxSeats = maxSeats,
                                smallBlind = smallBlind,
                                bigBlind = bigBlind,
                                minBuyin = minBuyin,
                                maxBuyin = maxBuyin,
                                actionClockMs = actionClockMs,
                                disconnectGraceMs = disconnectGraceMs,
                                allowRunItTwice = allowRit,
                                allowRabbitHunt = allowRabbit,
                                allowUtgStraddle = allowUtgStraddle,
                                allowMississippiStraddle = allowMissStraddle,
                                proTier = false,
                                timebankInitialMs = resolvedTbMs,
                                timebankMaxChips = resolvedTbChips,
                                timebankReplenishHands = 10,
                                requireBuyinApproval = requireBuyinApproval,
                            ).map { clubTable ->
                                com.example.clubpoker.data.CreatedTable(
                                    tableId = clubTable.tableId,
                                    roomCode = "",
                                )
                            }
                        } else {
                            api.createStandaloneTable(session.serverUrl, session.accessToken, params)
                        }
                        launchRes
                            .onSuccess {
                                userPrefs.saveTableCreationDefaults(
                                    TableCreationDefaults(
                                        variant = variant,
                                        maxSeats = maxSeats,
                                        smallBlind = smallBlind,
                                        bigBlind = bigBlind,
                                        minBuyin = minBuyin,
                                        maxBuyin = maxBuyin,
                                        actionClockMs = actionClockMs,
                                        disconnectGraceMs = disconnectGraceMs,
                                        allowRunItTwice = allowRit,
                                        allowRabbitHunt = allowRabbit,
                                        allowUtgStraddle = allowUtgStraddle,
                                        allowMississippiStraddle = allowMissStraddle,
                                        timebankInitialMs = timebankInitialMs,
                                        timebankMaxChips = timebankMaxChips,
                                        requireBuyinApproval = requireBuyinApproval,
                                    ),
                                )
                                onCreated(it, autoName)
                            }
                            .onFailure {
                                creating = false
                                error = it.userFriendlyMessage("Unable to create table")
                            }
                    }
                },
                enabled = !creating,
                loading = creating,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LobbyAccountMenuBottomSheet(
    displayName: String,
    walletLabel: String,
    statsEnabled: Boolean = false,
    onOpenWallet: () -> Unit,
    onOpenStats: () -> Unit = {},
    onOpenSavedHands: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onOpenFairDeal: () -> Unit,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit,
    biometricLockEnabled: Boolean = false,
    biometricLockBusy: Boolean = false,
    biometricLockError: String? = null,
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        contentColor = PokerColors.TextPrimary,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Account",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                TextButton(onClick = onDismiss) {
                    Text("Done", color = PokerColors.Gold, fontWeight = FontWeight.SemiBold)
                }
            }

            LobbyMenuRow(
                title = "Hosting Credits & Wallet",
                subtitle = walletLabel,
                icon = Icons.Default.AccountBalanceWallet,
                tint = PokerColors.Gold,
                onClick = onOpenWallet,
            )
            if (statsEnabled) {
                LobbyMenuRow(
                    title = "My Stats",
                    subtitle = "Play Chips VPIP, PFR, BB/100 & Table Intel",
                    icon = Icons.Default.BarChart,
                    tint = PokerColors.Gold,
                    onClick = onOpenStats,
                )
            }
            LobbyMenuRow(
                title = "Saved Hands",
                subtitle = "Bookmarked replays across all your clubs",
                icon = Icons.Default.Bookmark,
                tint = PokerColors.Gold,
                onClick = onOpenSavedHands,
            )
            LobbyMenuRow(
                title = "Edit Profile & Avatar",
                subtitle = displayName,
                icon = Icons.Default.Person,
                tint = PokerColors.TextPrimary,
                onClick = onOpenProfile,
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PokerColors.CardGradientBottom,
                border = BorderStroke(1.dp, PokerColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Biometric App Lock",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PokerColors.TextPrimary,
                        )
                        Text(
                            text = "Require fingerprint, face, or device lock on launch",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!biometricLockError.isNullOrBlank()) {
                            Text(
                                text = biometricLockError,
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.ErrorTint,
                            )
                        }
                    }
                    Switch(
                        checked = biometricLockEnabled,
                        enabled = !biometricLockBusy,
                        onCheckedChange = onToggleBiometricLock,
                        modifier = Modifier.testTag("account_biometric_lock_switch"),
                    )
                }
            }
            LobbyMenuRow(
                title = "Fair Deal & Security",
                subtitle = "How every hand is shuffled & verified",
                icon = Icons.Default.VerifiedUser,
                tint = PokerColors.SignalGood,
                onClick = onOpenFairDeal,
            )
            LobbyMenuRow(
                title = "Support & Help",
                subtitle = "Report an issue or contact support",
                icon = Icons.Default.SupportAgent,
                tint = PokerColors.TextPrimary,
                onClick = onOpenSupport,
            )
            PokerHairlineDivider(color = PokerColors.BorderSubtle)
            LobbyMenuRow(
                title = "Sign Out",
                subtitle = null,
                icon = Icons.AutoMirrored.Filled.ExitToApp,
                tint = PokerColors.ErrorTint,
                destructive = true,
                onClick = onSignOut,
            )
        }
    }
}

@Composable
private fun LobbyStatKpi(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PokerColors.DeepBg)
            .border(1.dp, PokerColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.tabularNumbers(),
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
        )
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = PokerColors.TextMuted,
            letterSpacing = 0.5.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun LobbySavedHandRow(
    hand: com.example.clubpoker.data.HandSummaryItem,
    onClick: () -> Unit,
) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val title = hand.tableName.trim().ifEmpty {
        val num = if (hand.handNumber > 0L) hand.handNumber else hand.handId
        "Hand #$num"
    }
    val meta = buildString {
        if (hand.variant.isNotBlank()) append(hand.variant.uppercase(Locale.US))
        if (hand.smallBlind > 0L && hand.bigBlind > 0L) {
            if (isNotEmpty()) append(" ")
            append("${hand.smallBlind}/${hand.bigBlind}")
        }
        if (hand.totalPot > 0L) {
            if (isNotEmpty()) append(" • ")
            append("Pot ${nf.format(hand.totalPot)}")
        }
        if (hand.clubName.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(hand.clubName.trim())
        }
    }
    val delta = hand.viewerNetDelta
    PokerSurfaceCard(
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = PokerColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (delta != null) {
                val deltaText = if (delta > 0L) "+${nf.format(delta)}" else nf.format(delta)
                val deltaColor = when {
                    delta > 0L -> PokerColors.SignalGood
                    delta < 0L -> PokerColors.SignalPoor
                    else -> PokerColors.TextMuted
                }
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                    fontWeight = FontWeight.Bold,
                    color = deltaColor,
                )
            } else {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = PokerColors.TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SavedHandsQuickCard(
    onClick: () -> Unit,
) {
    PokerSurfaceCard(
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
        modifier = Modifier.testTag("lobby_saved_hands_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Bookmarked Replays",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Saved hands across all your clubs • up to 50",
                    fontSize = 11.5.sp,
                    color = PokerColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = PokerColors.TextMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun LobbyMenuRow(
    title: String,
    subtitle: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (destructive) PokerColors.CrimsonFold.copy(alpha = 0.14f) else PokerColors.CardGradientBottom)
            .border(
                1.dp,
                if (destructive) PokerColors.CrimsonFold.copy(alpha = 0.45f) else PokerColors.BorderSubtle,
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (destructive) Color(0xFFFFB4AB) else PokerColors.TextPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = PokerColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = PokerColors.TextMuted.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun LobbyClubCard(
    club: com.example.clubpoker.data.ClubSummary,
    liveCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initial = club.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C"
    PokerSurfaceCard(
        accentBorder = liveCount > 0,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(12.dp),
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(PokerColors.FeltCenter)
                        .border(1.dp, PokerColors.BorderGold, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.GoldBright,
                    )
                }
                Text(
                    text = club.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = PokerColors.TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PokerStatusPill(
                    text = if (club.isPending) "Pending" else club.role.ifBlank { "Member" },
                    tone = PokerPillTone.GOLD,
                )
                if (liveCount > 0) {
                    PokerStatusPill(
                        text = "$liveCount live",
                        tone = PokerPillTone.LIVE,
                        leadingDot = true,
                    )
                } else {
                    Text(
                        text = "Idle",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun PokerTableIcon() {
    Box(
        modifier = Modifier
            .width(20.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(PokerColors.FeltCenter)
            .border(1.6.dp, PokerColors.Gold, RoundedCornerShape(999.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .border(0.7.dp, PokerColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(999.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(PokerColors.Gold),
                )
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(PokerColors.Gold),
                )
            }
        }
    }
}
