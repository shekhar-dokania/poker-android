package com.example.clubpoker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.clubpoker.billing.GooglePlayBillingManager
import com.example.clubpoker.data.ActiveTableSession
import com.example.clubpoker.data.AuthSessionManager
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.NotificationDeepLinkTarget
import com.example.clubpoker.data.NotificationItem
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.SessionStore
import com.example.clubpoker.data.extractClubInviteCode
import com.example.clubpoker.data.extractSharedHandId
import com.example.clubpoker.data.extractSharedHandSlug
import com.example.clubpoker.data.extractTableRoomCode
import com.example.clubpoker.data.optBool
import com.example.clubpoker.data.optLongOrNull
import com.example.clubpoker.data.optStringOrNull
import com.example.clubpoker.data.resolveNotificationDeepLink
import com.example.clubpoker.notifications.ClubPokerPushManager
import com.example.clubpoker.ui.auth.AuthScreen
import com.example.clubpoker.ui.auth.SocialAuthCallbackBus
import com.example.clubpoker.ui.billing.BillingRunwayScreen
import com.example.clubpoker.ui.clubs.ClubDetailScreen
import com.example.clubpoker.ui.clubs.ClubLedgerScreen
import com.example.clubpoker.ui.clubs.ClubsScreen
import com.example.clubpoker.ui.clubs.TournamentLobbyScreen
import com.example.clubpoker.ui.compliance.GrievanceScreen
import com.example.clubpoker.ui.history.HandHistoryScreen
import com.example.clubpoker.ui.history.HandReplayScreen
import com.example.clubpoker.ui.lobby.LobbyScreen
import com.example.clubpoker.ui.notifications.NotificationsSheet
import com.example.clubpoker.ui.table.TableLedgerScreen
import com.example.clubpoker.ui.table.TableScreen
import com.example.clubpoker.ui.table.TableViewModel
import com.example.clubpoker.ui.theme.ClubPokerTheme
import kotlinx.coroutines.launch
import java.util.UUID

internal sealed interface AppRoute {
    data object Auth : AppRoute
    data object Lobby : AppRoute
    data object Clubs : AppRoute
    data class ClubDetail(
        val clubId: Long,
        val clubName: String,
        val role: String,
        val status: String,
        val nickname: String,
        val initialOpenMembers: Boolean = false,
    ) : AppRoute
    data class CombinedLedger(
        val clubId: Long,
        val clubName: String,
        val tableIds: List<Long>,
    ) : AppRoute
    data class TournamentLobby(
        val clubId: Long,
        val clubName: String,
        val tournamentId: Long,
        val isAdminOrManager: Boolean = false,
    ) : AppRoute
    data class Table(
        val tableIdOrCode: String,
        val roomCode: String?,
        val tableName: String? = null,
        val numericTableId: Long? = null,
        val instanceId: String = UUID.randomUUID().toString(),
    ) : AppRoute
    data class TableHands(val tableIdOrCode: String, val tableName: String) : AppRoute
    data class TableLedger(val tableIdOrCode: String, val tableName: String) : AppRoute
    data class HandReplay(val handId: Long = 0L, val shareSlug: String? = null) : AppRoute
    data object BillingRunway : AppRoute
    data class Grievance(val initialCategory: String = "Gameplay") : AppRoute
}

private val AppRouteListSaver: Saver<List<AppRoute>, List<String>> = Saver(
    save = { routes ->
        routes.map { r ->
            val obj = when (r) {
                AppRoute.Auth -> MiniJson.objOf("type" to "Auth")
                AppRoute.Lobby -> MiniJson.objOf("type" to "Lobby")
                AppRoute.Clubs -> MiniJson.objOf("type" to "Clubs")
                is AppRoute.ClubDetail -> MiniJson.objOf(
                    "type" to "ClubDetail",
                    "clubId" to r.clubId,
                    "clubName" to r.clubName,
                    "role" to r.role,
                    "status" to r.status,
                    "nickname" to r.nickname,
                    "initialOpenMembers" to r.initialOpenMembers,
                )
                is AppRoute.CombinedLedger -> MiniJson.objOf(
                    "type" to "CombinedLedger",
                    "clubId" to r.clubId,
                    "clubName" to r.clubName,
                    "tableIds" to r.tableIds.joinToString(","),
                )
                is AppRoute.TournamentLobby -> MiniJson.objOf(
                    "type" to "TournamentLobby",
                    "clubId" to r.clubId,
                    "clubName" to r.clubName,
                    "tournamentId" to r.tournamentId,
                    "isAdminOrManager" to r.isAdminOrManager,
                )
                is AppRoute.Table -> linkedMapOf<String, Any?>(
                    "type" to "Table",
                    "tableIdOrCode" to r.tableIdOrCode,
                    "instanceId" to r.instanceId,
                ).apply {
                    if (r.roomCode != null) this["roomCode"] = r.roomCode
                    if (r.tableName != null) this["tableName"] = r.tableName
                    if (r.numericTableId != null) this["numericTableId"] = r.numericTableId
                }
                is AppRoute.TableHands -> MiniJson.objOf(
                    "type" to "TableHands",
                    "tableIdOrCode" to r.tableIdOrCode,
                    "tableName" to r.tableName,
                )
                is AppRoute.TableLedger -> MiniJson.objOf(
                    "type" to "TableLedger",
                    "tableIdOrCode" to r.tableIdOrCode,
                    "tableName" to r.tableName,
                )
                is AppRoute.HandReplay -> linkedMapOf<String, Any?>(
                    "type" to "HandReplay",
                    "handId" to r.handId,
                ).apply {
                    if (r.shareSlug != null) this["shareSlug"] = r.shareSlug
                }
                AppRoute.BillingRunway -> MiniJson.objOf("type" to "BillingRunway")
                is AppRoute.Grievance -> MiniJson.objOf(
                    "type" to "Grievance",
                    "initialCategory" to r.initialCategory,
                )
            }
            MiniJson.stringify(obj)
        }
    },
    restore = { saved ->
        saved.mapNotNull { raw ->
            runCatching {
                val obj = MiniJson.parseObject(raw)
                when (obj.optStringOrNull("type")) {
                    "Auth" -> AppRoute.Auth
                    "Lobby" -> AppRoute.Lobby
                    "Clubs" -> AppRoute.Clubs
                    "ClubDetail" -> AppRoute.ClubDetail(
                        clubId = obj.optLongOrNull("clubId") ?: return@mapNotNull null,
                        clubName = obj.optStringOrNull("clubName") ?: "Club",
                        role = obj.optStringOrNull("role") ?: "Member",
                        status = obj.optStringOrNull("status") ?: "Active",
                        nickname = obj.optStringOrNull("nickname") ?: "",
                        initialOpenMembers = obj.optBool("initialOpenMembers", false),
                    )
                    "CombinedLedger" -> AppRoute.CombinedLedger(
                        clubId = obj.optLongOrNull("clubId") ?: return@mapNotNull null,
                        clubName = obj.optStringOrNull("clubName") ?: "Club",
                        tableIds = obj.optStringOrNull("tableIds")
                            ?.split(',')
                            ?.mapNotNull { it.trim().toLongOrNull() }
                            .orEmpty(),
                    )
                    "TournamentLobby" -> AppRoute.TournamentLobby(
                        clubId = obj.optLongOrNull("clubId") ?: return@mapNotNull null,
                        clubName = obj.optStringOrNull("clubName") ?: "Club",
                        tournamentId = obj.optLongOrNull("tournamentId") ?: return@mapNotNull null,
                        isAdminOrManager = obj.optBool("isAdminOrManager", false),
                    )
                    "Table" -> AppRoute.Table(
                        tableIdOrCode = obj.optStringOrNull("tableIdOrCode") ?: return@mapNotNull null,
                        roomCode = obj.optStringOrNull("roomCode"),
                        tableName = obj.optStringOrNull("tableName"),
                        numericTableId = obj.optLongOrNull("numericTableId"),
                        instanceId = obj.optStringOrNull("instanceId") ?: UUID.randomUUID().toString(),
                    )
                    "TableHands" -> AppRoute.TableHands(
                        tableIdOrCode = obj.optStringOrNull("tableIdOrCode") ?: return@mapNotNull null,
                        tableName = obj.optStringOrNull("tableName") ?: "Table",
                    )
                    "TableLedger" -> AppRoute.TableLedger(
                        tableIdOrCode = obj.optStringOrNull("tableIdOrCode") ?: return@mapNotNull null,
                        tableName = obj.optStringOrNull("tableName") ?: "Table",
                    )
                    "HandReplay" -> {
                        val hid = obj.optLongOrNull("handId") ?: 0L
                        val slug = obj.optStringOrNull("shareSlug")
                        if (hid <= 0L && slug.isNullOrBlank()) return@mapNotNull null
                        AppRoute.HandReplay(handId = hid, shareSlug = slug)
                    }
                    "BillingRunway" -> AppRoute.BillingRunway
                    "Grievance" -> AppRoute.Grievance(
                        initialCategory = obj.optStringOrNull("initialCategory") ?: "Gameplay",
                    )
                    else -> null
                }
            }.getOrNull()
        }
    },
)

class MainActivity : ComponentActivity() {
    private var pendingInviteCodeState = mutableStateOf<String?>(null)
    private var pendingTableCodeState = mutableStateOf<String?>(null)
    private var pendingHandReplayIdState = mutableStateOf<Long?>(null)
    private var pendingHandShareSlugState = mutableStateOf<String?>(null)
    private var pendingNotifLinkState = mutableStateOf<NotificationDeepLinkTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ClubPokerPushManager.ensureNotificationChannels(this)
        handleIncomingIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            ClubPokerTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize()) {
                    ClubPokerRoot(
                        pendingInviteCode = pendingInviteCodeState.value,
                        onConsumeInviteCode = { pendingInviteCodeState.value = null },
                        pendingTableCode = pendingTableCodeState.value,
                        onConsumeTableCode = { pendingTableCodeState.value = null },
                        pendingHandReplayId = pendingHandReplayIdState.value,
                        onConsumeHandReplayId = { pendingHandReplayIdState.value = null },
                        pendingHandShareSlug = pendingHandShareSlugState.value,
                        onConsumeHandShareSlug = { pendingHandShareSlugState.value = null },
                        pendingNotifLink = pendingNotifLinkState.value,
                        onConsumeNotifLink = { pendingNotifLinkState.value = null },
                    )
                    if (showSplash) {
                        AnimatedSplashOverlay(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val notifKind = intent?.getStringExtra(ClubPokerPushManager.EXTRA_NOTIF_KIND)
        if (!notifKind.isNullOrBlank()) {
            val clubId = if (intent.hasExtra(ClubPokerPushManager.EXTRA_NOTIF_CLUB_ID)) {
                intent.getLongExtra(ClubPokerPushManager.EXTRA_NOTIF_CLUB_ID, 0L).takeIf { it > 0L }
            } else {
                null
            }
            val tableId = if (intent.hasExtra(ClubPokerPushManager.EXTRA_NOTIF_TABLE_ID)) {
                intent.getLongExtra(ClubPokerPushManager.EXTRA_NOTIF_TABLE_ID, 0L).takeIf { it > 0L }
            } else {
                null
            }
            pendingNotifLinkState.value = resolveNotificationDeepLink(notifKind, clubId, tableId)
            return
        }
        val dataUri = intent?.data ?: return
        val uriText = dataUri.toString()
        if (dataUri.scheme.equals("clubpoker", ignoreCase = true) &&
            dataUri.host.equals("auth", ignoreCase = true)
        ) {
            SocialAuthCallbackBus.shared.dispatchUri(uriText)
            return
        }
        val shareSlug = extractSharedHandSlug(uriText)
        if (!shareSlug.isNullOrBlank()) {
            pendingHandShareSlugState.value = shareSlug
            return
        }
        val handId = extractSharedHandId(uriText)
        if (handId != null) {
            pendingHandReplayIdState.value = handId
            return
        }
        val tableCode = extractTableRoomCode(uriText)
        if (!tableCode.isNullOrBlank()) {
            pendingTableCodeState.value = tableCode
            return
        }
        val code = extractClubInviteCode(uriText)
        if (!code.isNullOrBlank()) {
            pendingInviteCodeState.value = code
        }
    }
}

@Composable
private fun ClubPokerRoot(
    pendingInviteCode: String? = null,
    onConsumeInviteCode: () -> Unit = {},
    pendingTableCode: String? = null,
    onConsumeTableCode: () -> Unit = {},
    pendingHandReplayId: Long? = null,
    onConsumeHandReplayId: () -> Unit = {},
    pendingHandShareSlug: String? = null,
    onConsumeHandShareSlug: () -> Unit = {},
    pendingNotifLink: NotificationDeepLinkTarget? = null,
    onConsumeNotifLink: () -> Unit = {},
) {
    val context = LocalContext.current
    val appScope = rememberCoroutineScope()
    val sessionStore = remember { SessionStore(context.applicationContext) }
    val remoteConfigStore = remember {
        com.example.clubpoker.data.RemoteConfigStore(context.applicationContext)
    }
    val api = remember { PokerApiClient() }
    val authSessionManager = remember(sessionStore, api) {
        AuthSessionManager(sessionStore, api).also { api.attachSessionManager(it) }
    }
    val playBilling = remember { GooglePlayBillingManager(context.applicationContext, api) }

    var session by remember { mutableStateOf(authSessionManager.currentSession()) }
    remember(session.serverUrl) { remoteConfigStore.loadForServer(session.serverUrl) }
    val remoteConfig by remoteConfigStore.config.collectAsState()
    var softUpdateDismissedBuild by remember { mutableStateOf(0) }
    var recentCodes by remember { mutableStateOf(sessionStore.recentRoomCodes(session.serverUrl)) }
    var recentTables by remember { mutableStateOf(sessionStore.recentTableIds(session.serverUrl)) }
    var unreadNotificationsCount by remember { mutableStateOf(0) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var lobbyNotice by remember { mutableStateOf<String?>(null) }
    var tableMoveToast by remember { mutableStateOf<String?>(null) }
    var notifClubs by remember { mutableStateOf<List<ClubSummary>>(emptyList()) }
    var notifPermissionRequested by remember { mutableStateOf(false) }
    val hasLaunchDeepLink = pendingNotifLink != null ||
        !pendingInviteCode.isNullOrBlank() ||
        !pendingTableCode.isNullOrBlank() ||
        pendingHandReplayId != null ||
        !pendingHandShareSlug.isNullOrBlank()
    val initialResumableTable = remember {
        if (session.isSignedIn && session.ageVerified && !hasLaunchDeepLink) {
            sessionStore.loadActiveTable(session.serverUrl)
        } else {
            null
        }
    }
    var backStack by rememberSaveable(stateSaver = AppRouteListSaver) {
        mutableStateOf(
            resolveInitialBackStack(
                isAuthenticated = session.isSignedIn && session.ageVerified,
                hasLaunchDeepLink = hasLaunchDeepLink,
                resumableTable = initialResumableTable,
            ),
        )
    }
    val tableStores = remember { mutableMapOf<String, ViewModelStore>() }
    val tableViewModels = remember { mutableMapOf<String, TableViewModel>() }
    val retainedTableRoutes = remember { mutableMapOf<String, AppRoute.Table>() }
    var serverSeatedFallback by remember { mutableStateOf<com.example.clubpoker.data.ActiveTableSummary?>(null) }
    var activeSeatedBanner by remember { mutableStateOf<SeatedTableBannerState?>(null) }
    var dismissedSeatedBannerKey by remember { mutableStateOf<String?>(null) }
    var tableStateVersion by remember { mutableStateOf(0) }
    val unavailableTableInstanceIds = remember { mutableSetOf<String>() }
    var lastPersistedTableInstanceId by remember {
        mutableStateOf(backStack.filterIsInstance<AppRoute.Table>().lastOrNull()?.instanceId)
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { ClubPokerPushManager.syncCurrentToken(context, api) },
    )

    fun refreshNotificationsBadge() {
        if (!session.isSignedIn || !session.ageVerified || session.accessToken.isBlank()) return
        appScope.launch {
            api.listNotifications(session.serverUrl, session.accessToken, limit = 1)
                .onSuccess { unreadNotificationsCount = it.unreadCount }
            api.listClubs(session.serverUrl, session.accessToken)
                .onSuccess { list ->
                    notifClubs = list
                    list.forEach { sessionStore.addSavedClub(it, session.serverUrl) }
                }
            api.listActiveTables(session.serverUrl, session.accessToken)
                .onSuccess { list ->
                    serverSeatedFallback = list.firstOrNull { it.isHeroTurn } ?: list.firstOrNull { it.isHeroSeated }
                }
        }
    }

    LaunchedEffect(authSessionManager) {
        authSessionManager.sessionFlow.collect { updated ->
            session = updated
        }
    }

    LaunchedEffect(authSessionManager) {
        authSessionManager.sessionInvalidatedEvents.collect {
            tableStores.values.forEach { it.clear() }
            tableStores.clear()
            tableViewModels.clear()
            retainedTableRoutes.clear()
            serverSeatedFallback = null
            activeSeatedBanner = null
            unavailableTableInstanceIds.clear()
            lastPersistedTableInstanceId = null
            sessionStore.clearActiveTable(session.serverUrl)
            backStack = listOf(AppRoute.Auth)
        }
    }

    LaunchedEffect(session.serverUrl, session.userId) {
        recentCodes = sessionStore.recentRoomCodes(session.serverUrl)
        recentTables = sessionStore.recentTableIds(session.serverUrl)
    }

    LaunchedEffect(playBilling, remoteConfig.billing.packs) {
        val dynamicSkus = remoteConfig.billing.packs.map { it.sku }.filter { it.isNotBlank() }.distinct()
        playBilling.queryProductDetails(dynamicSkus.takeIf { it.isNotEmpty() })
    }

    LaunchedEffect(session.serverUrl) {
        remoteConfigStore.refresh(api, session.serverUrl, force = false)
    }

    val appLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(appLifecycleOwner, session.serverUrl, remoteConfigStore) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                appScope.launch {
                    remoteConfigStore.refresh(api, session.serverUrl, force = false)
                }
            }
        }
        appLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { appLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(session.serverUrl, session.userId, session.accessToken, session.ageVerified) {
        playBilling.updateSession(session)
        if (session.isSignedIn && session.ageVerified && session.accessToken.isNotBlank()) {
            playBilling.recoverUnconsumedPurchases(session)
            refreshNotificationsBadge()
            ClubPokerPushManager.syncCurrentToken(context, api)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionRequested) {
                notifPermissionRequested = true
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else {
            unreadNotificationsCount = 0
        }
    }

    DisposableEffect(playBilling) {
        onDispose {
            playBilling.close()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tableStores.values.forEach { it.clear() }
            tableStores.clear()
        }
    }

    val currentRoute = backStack.lastOrNull()
        ?: if (session.isSignedIn && session.ageVerified) AppRoute.Lobby else AppRoute.Auth

    fun syncActiveTablePersistence(routes: List<AppRoute>) {
        if (!session.isSignedIn || !session.ageVerified) {
            lastPersistedTableInstanceId = null
            return
        }
        val topValidTable = routes.lastOrNull {
            it is AppRoute.Table && it.instanceId !in unavailableTableInstanceIds
        } as? AppRoute.Table
        if (topValidTable == null) {
            lastPersistedTableInstanceId = null
            sessionStore.clearActiveTable(session.serverUrl)
        } else if (topValidTable.instanceId != lastPersistedTableInstanceId) {
            lastPersistedTableInstanceId = topValidTable.instanceId
            sessionStore.saveActiveTable(
                ActiveTableSession(
                    tableIdOrCode = topValidTable.tableIdOrCode,
                    roomCode = topValidTable.roomCode,
                    tableName = topValidTable.tableName,
                    numericTableId = topValidTable.numericTableId,
                ),
                serverUrl = session.serverUrl,
            )
        }
    }

    fun setBackStack(next: List<AppRoute>) {
        val activeTableIds = next.filterIsInstance<AppRoute.Table>().map { it.instanceId }.toSet()
        val staleKeys = tableStores.keys.filter { key ->
            if (key in activeTableIds) return@filter false
            val st = tableViewModels[key]?.uiState?.value
            !(st != null && !st.tableTerminated && st.heroSeat != null)
        }
        staleKeys.forEach { key ->
            tableStores.remove(key)?.clear()
            tableViewModels.remove(key)
            retainedTableRoutes.remove(key)
        }
        unavailableTableInstanceIds.retainAll(activeTableIds)
        backStack = next
        syncActiveTablePersistence(next)
        tableStateVersion++
    }

    fun pushRoute(next: AppRoute) {
        if (backStack.lastOrNull() != next) {
            setBackStack(backStack + next)
        }
    }

    fun popRoute() {
        val next = if (backStack.size > 1) {
            backStack.dropLast(1)
        } else {
            listOf(if (session.isSignedIn && session.ageVerified) AppRoute.Lobby else AppRoute.Auth)
        }
        setBackStack(next)
    }

    fun cleanupClosedTable(tableId: Long) {
        val matchingIds = tableViewModels.entries
            .filter { (_, vm) ->
                val st = vm.uiState.value
                st.numericTableId == tableId || st.tableIdOrCode.toLongOrNull() == tableId
            }
            .map { it.key }
        matchingIds.forEach { key ->
            tableStores.remove(key)?.clear()
            tableViewModels.remove(key)
            retainedTableRoutes.remove(key)
            unavailableTableInstanceIds.remove(key)
        }
        syncActiveTablePersistence(backStack)
        tableStateVersion++
    }

    fun openTable(
        idOrCode: String,
        roomCode: String?,
        tableName: String?,
        numericTableId: Long? = idOrCode.trim().toLongOrNull(),
    ) {
        val cleanId = idOrCode.trim()
        if (cleanId.isEmpty()) return
        val resolvedNumericId = numericTableId ?: cleanId.toLongOrNull()
        val existingEntry = tableViewModels.entries.firstOrNull { (_, vm) ->
            val st = vm.uiState.value
            !st.tableTerminated && (
                (resolvedNumericId != null && st.numericTableId == resolvedNumericId) ||
                    st.roomCode?.equals(cleanId, ignoreCase = true) == true
                )
        }
        if (existingEntry != null) {
            val existingId = existingEntry.key
            val existingIdx = backStack.indexOfLast { it is AppRoute.Table && it.instanceId == existingId }
            if (existingIdx >= 0) {
                setBackStack(backStack.subList(0, existingIdx + 1))
                return
            }
            retainedTableRoutes[existingId]?.let { retained ->
                pushRoute(retained)
                return
            }
        }
        if (!roomCode.isNullOrBlank()) {
            sessionStore.addRecentRoomCode(roomCode, serverUrl = session.serverUrl)
            recentCodes = sessionStore.recentRoomCodes(session.serverUrl)
        }
        val label = tableName?.takeIf { it.isNotBlank() } ?: cleanId
        sessionStore.addRecentTableId(
            tableIdOrCode = cleanId,
            label = label,
            tableId = resolvedNumericId,
            serverUrl = session.serverUrl,
        )
        recentTables = sessionStore.recentTableIds(session.serverUrl)
        pushRoute(
            AppRoute.Table(
                tableIdOrCode = cleanId,
                roomCode = roomCode,
                tableName = tableName,
                numericTableId = resolvedNumericId,
            ),
        )
    }

    fun performSignOutAndSwitchServer(targetServerUrl: String?) {
        val previous = authSessionManager.currentSession()
        if (previous.serverUrl.isNotBlank() && previous.accessToken.isNotBlank()) {
            ClubPokerPushManager.unregisterStoredToken(
                context = context,
                api = api,
                serverUrl = previous.serverUrl,
                accessToken = previous.accessToken,
            )
        }
        unavailableTableInstanceIds.clear()
        lastPersistedTableInstanceId = null
        sessionStore.clearActiveTable(previous.serverUrl)
        authSessionManager.clearSession()
        if (!targetServerUrl.isNullOrBlank()) {
            authSessionManager.saveServerUrl(targetServerUrl)
        }
        val nextSession = authSessionManager.currentSession()
        session = nextSession
        recentCodes = sessionStore.recentRoomCodes(nextSession.serverUrl)
        recentTables = sessionStore.recentTableIds(nextSession.serverUrl)
        tableStores.values.forEach { it.clear() }
        tableStores.clear()
        tableViewModels.clear()
        retainedTableRoutes.clear()
        serverSeatedFallback = null
        activeSeatedBanner = null
        setBackStack(listOf(AppRoute.Auth))

        val hasCredentials = previous.accessToken.isNotBlank() || !previous.refreshToken.isNullOrBlank()
        if (previous.serverUrl.isNotBlank() && hasCredentials) {
            appScope.launch {
                api.logout(
                    baseUrl = previous.serverUrl,
                    accessToken = previous.accessToken.takeIf { it.isNotBlank() },
                    refreshToken = previous.refreshToken,
                    allSessions = false,
                )
            }
        }
    }

    suspend fun performDeleteMyAccount(): Result<Unit> {
        val current = authSessionManager.currentSession()
        val result = api.deleteMyAccount(current.serverUrl, current.accessToken)
        if (result.isSuccess) {
            unavailableTableInstanceIds.clear()
            lastPersistedTableInstanceId = null
            sessionStore.clearActiveTable(current.serverUrl)
            authSessionManager.clearSession()
            val nextSession = authSessionManager.currentSession()
            session = nextSession
            recentCodes = sessionStore.recentRoomCodes(nextSession.serverUrl)
            recentTables = sessionStore.recentTableIds(nextSession.serverUrl)
            tableStores.values.forEach { it.clear() }
            tableStores.clear()
            tableViewModels.clear()
            retainedTableRoutes.clear()
            serverSeatedFallback = null
            activeSeatedBanner = null
            setBackStack(listOf(AppRoute.Auth))
        }
        return result
    }

    BackHandler(enabled = backStack.size > 1) {
        popRoute()
    }

    fun handleNotificationTarget(target: NotificationDeepLinkTarget) {
        when (target) {
            is NotificationDeepLinkTarget.OpenTable -> openTable(
                idOrCode = target.tableId.toString(),
                roomCode = null,
                tableName = null,
                numericTableId = target.tableId,
            )
            is NotificationDeepLinkTarget.OpenTournament -> {
                val cached = notifClubs.firstOrNull { it.clubId == target.clubId }
                    ?: sessionStore.savedClubs(session.serverUrl).firstOrNull { it.clubId == target.clubId }
                pushRoute(
                    AppRoute.TournamentLobby(
                        clubId = target.clubId,
                        clubName = cached?.name ?: "Club",
                        tournamentId = target.tournamentId,
                        isAdminOrManager = cached?.isAdminOrManager == true,
                    ),
                )
            }
            is NotificationDeepLinkTarget.OpenClubMembers,
            is NotificationDeepLinkTarget.OpenClubDetail -> {
                val cid = when (target) {
                    is NotificationDeepLinkTarget.OpenClubMembers -> target.clubId
                    is NotificationDeepLinkTarget.OpenClubDetail -> target.clubId
                    else -> 0L
                }
                val openMembers = target is NotificationDeepLinkTarget.OpenClubMembers
                val cached = notifClubs.firstOrNull { it.clubId == cid }
                    ?: sessionStore.savedClubs(session.serverUrl).firstOrNull { it.clubId == cid }
                if (cached != null) {
                    pushRoute(
                        AppRoute.ClubDetail(
                            clubId = cached.clubId,
                            clubName = cached.name,
                            role = cached.role,
                            status = cached.status,
                            nickname = cached.nickname,
                            initialOpenMembers = openMembers,
                        ),
                    )
                } else {
                    appScope.launch {
                        api.listClubs(session.serverUrl, session.accessToken)
                            .onSuccess { list ->
                                notifClubs = list
                                val found = list.firstOrNull { it.clubId == cid }
                                if (found != null) {
                                    pushRoute(
                                        AppRoute.ClubDetail(
                                            clubId = found.clubId,
                                            clubName = found.name,
                                            role = found.role,
                                            status = found.status,
                                            nickname = found.nickname,
                                            initialOpenMembers = openMembers,
                                        ),
                                    )
                                } else {
                                    pushRoute(AppRoute.Clubs)
                                }
                            }
                            .onFailure { pushRoute(AppRoute.Clubs) }
                    }
                }
            }
            is NotificationDeepLinkTarget.OpenClubLedger -> {
                val cached = notifClubs.firstOrNull { it.clubId == target.clubId }
                    ?: sessionStore.savedClubs(session.serverUrl).firstOrNull { it.clubId == target.clubId }
                pushRoute(
                    AppRoute.ClubDetail(
                        clubId = target.clubId,
                        clubName = cached?.name ?: "Club",
                        role = cached?.role ?: "Member",
                        status = cached?.status ?: "Active",
                        nickname = cached?.nickname.orEmpty(),
                    ),
                )
            }
            NotificationDeepLinkTarget.OpenBilling -> pushRoute(AppRoute.BillingRunway)
            NotificationDeepLinkTarget.OpenClubs -> pushRoute(AppRoute.Clubs)
            NotificationDeepLinkTarget.OpenLobby -> setBackStack(listOf(AppRoute.Lobby))
        }
    }

    LaunchedEffect(pendingNotifLink, session.isSignedIn, session.ageVerified) {
        val target = pendingNotifLink
        if (target != null && session.isSignedIn && session.ageVerified) {
            onConsumeNotifLink()
            handleNotificationTarget(target)
        }
    }

    LaunchedEffect(pendingInviteCode, session.isSignedIn, session.ageVerified) {
        if (!pendingInviteCode.isNullOrBlank() && session.isSignedIn && session.ageVerified) {
            if (backStack.lastOrNull() != AppRoute.Clubs) {
                setBackStack(backStack + AppRoute.Clubs)
            }
        }
    }

    LaunchedEffect(pendingTableCode, session.isSignedIn, session.ageVerified) {
        val targetCode = pendingTableCode
        if (!targetCode.isNullOrBlank() && session.isSignedIn && session.ageVerified) {
            onConsumeTableCode()
            openTable(
                idOrCode = targetCode,
                roomCode = targetCode,
                tableName = null,
            )
        }
    }

    LaunchedEffect(pendingHandReplayId, session.isSignedIn, session.ageVerified) {
        val targetHandId = pendingHandReplayId
        if (targetHandId != null && session.isSignedIn && session.ageVerified) {
            onConsumeHandReplayId()
            pushRoute(AppRoute.HandReplay(handId = targetHandId))
        }
    }

    LaunchedEffect(pendingHandShareSlug, session.isSignedIn, session.ageVerified) {
        val targetSlug = pendingHandShareSlug
        if (!targetSlug.isNullOrBlank() && session.isSignedIn && session.ageVerified) {
            onConsumeHandShareSlug()
            pushRoute(AppRoute.HandReplay(shareSlug = targetSlug))
        }
    }

    val vmKeysSnapshot = tableViewModels.keys.toList()
    LaunchedEffect(vmKeysSnapshot, currentRoute, serverSeatedFallback, tableStateVersion) {
        val flows = vmKeysSnapshot.mapNotNull { key ->
            tableViewModels[key]?.uiState?.let { flow -> key to flow }
        }
        if (flows.isEmpty()) {
            val fb = serverSeatedFallback
            activeSeatedBanner = if (currentRoute !is AppRoute.Table && currentRoute != AppRoute.Auth && fb != null && fb.isHeroSeated && !fb.terminating) {
                SeatedTableBannerState(
                    instanceId = null,
                    tableIdOrCode = fb.roomCode ?: fb.tableId.toString(),
                    roomCode = fb.roomCode,
                    tableName = fb.tableName,
                    numericTableId = fb.tableId,
                    isHeroTurn = fb.isHeroTurn,
                    turnRemainingSecs = null,
                )
            } else {
                null
            }
            return@LaunchedEffect
        }
        kotlinx.coroutines.flow.combine(flows.map { it.second }) { states ->
            flows.indices.map { idx -> flows[idx].first to states[idx] }
        }.collect { pairs ->
            val activeIds = backStack.filterIsInstance<AppRoute.Table>().map { it.instanceId }.toSet()
            pairs.forEach { (key, st) ->
                if (key !in activeIds && (st.tableTerminated || st.heroSeat == null)) {
                    val fb = serverSeatedFallback
                    if (fb != null && (fb.tableId == st.numericTableId || (fb.roomCode != null && fb.roomCode == st.roomCode))) {
                        serverSeatedFallback = null
                    }
                    tableStores.remove(key)?.clear()
                    tableViewModels.remove(key)
                    retainedTableRoutes.remove(key)
                }
            }
            val currentTableRoute = currentRoute as? AppRoute.Table
            val currentTableVm = currentTableRoute?.let { tableViewModels[it.instanceId]?.uiState?.value }
            val spectatingOtherTable = currentTableRoute != null && currentTableVm?.heroSeat == null
            if (currentRoute == AppRoute.Auth || (currentTableRoute != null && !spectatingOtherTable)) {
                activeSeatedBanner = null
                return@collect
            }
            val seated = pairs.filter { (key, st) ->
                !st.tableTerminated && !st.isQuickSeat && st.heroSeat != null &&
                    (currentTableRoute == null || key != currentTableRoute.instanceId)
            }
            val chosen = seated.firstOrNull { it.second.isHeroTurn }
                ?: seated.firstOrNull { it.second.inTournamentMode }
                ?: seated.firstOrNull()
            if (chosen != null) {
                val (instId, st) = chosen
                val route = retainedTableRoutes[instId]
                val cleanName = st.tableName.trim().ifEmpty { route?.tableName ?: "Poker Table" }
                activeSeatedBanner = SeatedTableBannerState(
                    instanceId = instId,
                    tableIdOrCode = route?.tableIdOrCode ?: st.roomCode ?: st.numericTableId?.toString() ?: st.tableIdOrCode,
                    roomCode = route?.roomCode ?: st.roomCode,
                    tableName = cleanName,
                    numericTableId = st.numericTableId ?: route?.numericTableId,
                    isHeroTurn = st.isHeroTurn,
                    turnRemainingSecs = if (st.isHeroTurn && st.turnRemainingMs > 0) (st.turnRemainingMs + 999) / 1000 else null,
                    isTournamentSpectate = spectatingOtherTable && st.inTournamentMode,
                )
            } else {
                val fb = serverSeatedFallback
                activeSeatedBanner = if (fb != null && fb.isHeroSeated && !fb.terminating) {
                    SeatedTableBannerState(
                        instanceId = null,
                        tableIdOrCode = fb.roomCode ?: fb.tableId.toString(),
                        roomCode = fb.roomCode,
                        tableName = fb.tableName,
                        numericTableId = fb.tableId,
                        isHeroTurn = fb.isHeroTurn,
                        turnRemainingSecs = null,
                    )
                } else {
                    null
                }
            }
        }
    }

    fun returnToSeatedTable() {
        val banner = activeSeatedBanner ?: return
        val id = banner.instanceId
        if (id != null) {
            val idx = backStack.indexOfLast { it is AppRoute.Table && it.instanceId == id }
            if (idx >= 0) {
                setBackStack(backStack.subList(0, idx + 1))
                return
            }
            retainedTableRoutes[id]?.let { route ->
                pushRoute(route)
                return
            }
        }
        openTable(
            idOrCode = banner.tableIdOrCode,
            roomCode = banner.roomCode,
            tableName = banner.tableName,
            numericTableId = banner.numericTableId,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
    AnimatedContent(
        targetState = currentRoute,
        transitionSpec = {
            (fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 12 }) togetherWith
                (fadeOut(tween(140)) + slideOutHorizontally(tween(160)) { -it / 16 })
        },
        label = "appRouteTransition",
    ) { r ->
    when (r) {
        AppRoute.Auth -> AuthScreen(
            api = api,
            initialServerUrl = session.serverUrl,
            onServerUrlChanged = { normalized ->
                authSessionManager.saveServerUrl(normalized)
                session = authSessionManager.currentSession()
                recentCodes = sessionStore.recentRoomCodes(normalized)
                recentTables = sessionStore.recentTableIds(normalized)
            },
            onAuthenticated = { authed ->
                authSessionManager.updateSession(authed)
                session = authSessionManager.currentSession()
                recentCodes = sessionStore.recentRoomCodes(authed.serverUrl)
                recentTables = sessionStore.recentTableIds(authed.serverUrl)
                setBackStack(listOf(AppRoute.Lobby))
            },
            remoteConfig = remoteConfig,
        )

        AppRoute.Lobby -> LobbyScreen(
            api = api,
            session = session,
            recentCodes = recentCodes,
            recentTables = recentTables,
            unreadNotificationsCount = unreadNotificationsCount,
            lobbyNotice = lobbyNotice,
            onDismissLobbyNotice = { lobbyNotice = null },
            onOpenNotifications = {
                refreshNotificationsBadge()
                showNotificationsSheet = true
            },
            onProfileUpdated = { nextName, newAvatarId ->
                authSessionManager.saveProfile(nextName, newAvatarId)
                session = authSessionManager.currentSession()
            },
            onOpenTable = { idOrCode, code, tableName, numericTableId ->
                openTable(idOrCode, code, tableName, numericTableId)
            },
            onOpenClubs = { pushRoute(AppRoute.Clubs) },
            onSelectClub = { club ->
                pushRoute(
                    AppRoute.ClubDetail(
                        clubId = club.clubId,
                        clubName = club.name,
                        role = club.role,
                        status = club.status,
                        nickname = club.nickname,
                    ),
                )
            },
            onOpenBilling = { pushRoute(AppRoute.BillingRunway) },
            onOpenGrievance = { pushRoute(AppRoute.Grievance("Gameplay")) },
            onOpenHandHistory = { idOrCode, tableName ->
                pushRoute(AppRoute.TableHands(tableIdOrCode = idOrCode, tableName = tableName))
            },
            onOpenTableLedger = { idOrCode, tableName ->
                pushRoute(AppRoute.TableLedger(tableIdOrCode = idOrCode, tableName = tableName))
            },
            onTableClosed = { tid ->
                cleanupClosedTable(tid)
            },
            onSwitchServer = { targetUrl ->
                performSignOutAndSwitchServer(targetUrl)
            },
            onSignOut = {
                performSignOutAndSwitchServer(null)
            },
            remoteConfig = remoteConfig,
            onDeleteAccount = {
                performDeleteMyAccount()
            },
        )

        AppRoute.Clubs -> ClubsScreen(
            api = api,
            session = session,
            sessionStore = sessionStore,
            unreadNotificationsCount = unreadNotificationsCount,
            onOpenNotifications = {
                refreshNotificationsBadge()
                showNotificationsSheet = true
            },
            initialInviteCode = pendingInviteCode,
            onConsumeInviteCode = onConsumeInviteCode,
            onSelectClub = { club ->
                pushRoute(
                    AppRoute.ClubDetail(
                        clubId = club.clubId,
                        clubName = club.name,
                        role = club.role,
                        status = club.status,
                        nickname = club.nickname,
                    ),
                )
            },
            onOpenClubTable = { tableId, tableName ->
                openTable(tableId.toString(), null, tableName, tableId)
            },
            onOpenClubLedger = { _, _ -> },
            remoteConfig = remoteConfig,
            onBack = { popRoute() },
        )

        is AppRoute.ClubDetail -> ClubDetailScreen(
            api = api,
            session = session,
            club = ClubSummary(
                clubId = r.clubId,
                name = r.clubName,
                role = r.role,
                nickname = r.nickname,
                status = r.status,
            ),
            initialOpenMembers = r.initialOpenMembers,
            remoteConfig = remoteConfig,
            onOpenTable = { tableId, tableName ->
                openTable(tableId.toString(), null, tableName, tableId)
            },
            onOpenTableLedger = { idOrCode, tableName ->
                pushRoute(AppRoute.TableLedger(tableIdOrCode = idOrCode, tableName = tableName))
            },
            onOpenHandHistory = { idOrCode, tableName ->
                pushRoute(AppRoute.TableHands(tableIdOrCode = idOrCode, tableName = tableName))
            },
            onOpenCombinedLedger = { clubId, clubName, tableIds ->
                pushRoute(AppRoute.CombinedLedger(clubId = clubId, clubName = clubName, tableIds = tableIds))
            },
            onOpenTournament = { clubId, clubName, tournamentId, isAdminOrManager ->
                pushRoute(
                    AppRoute.TournamentLobby(
                        clubId = clubId,
                        clubName = clubName,
                        tournamentId = tournamentId,
                        isAdminOrManager = isAdminOrManager,
                    ),
                )
            },
            onClubDeleted = {
                popRoute()
            },
            onBack = { popRoute() },
        )

        is AppRoute.CombinedLedger -> ClubLedgerScreen(
            api = api,
            session = session,
            clubId = r.clubId,
            clubName = r.clubName,
            tableIds = r.tableIds,
            onOpenTableLedger = { idOrCode, tableName ->
                pushRoute(AppRoute.TableLedger(tableIdOrCode = idOrCode, tableName = tableName))
            },
            onOpenHandHistory = { idOrCode, tableName ->
                pushRoute(AppRoute.TableHands(tableIdOrCode = idOrCode, tableName = tableName))
            },
            onBack = { popRoute() },
        )

        is AppRoute.TournamentLobby -> TournamentLobbyScreen(
            api = api,
            session = session,
            clubId = r.clubId,
            clubName = r.clubName,
            tournamentId = r.tournamentId,
            isAdminOrManager = r.isAdminOrManager,
            onOpenTable = { tableId, tableName ->
                openTable(tableId.toString(), null, tableName, tableId)
            },
            onOpenHandHistory = { idOrCode, tableName ->
                pushRoute(AppRoute.TableHands(tableIdOrCode = idOrCode, tableName = tableName))
            },
            onBack = { popRoute() },
        )

        is AppRoute.Table -> {
            val tableStore = remember(r.instanceId) {
                tableStores.getOrPut(r.instanceId) { ViewModelStore() }
            }
            val tableOwner = remember(tableStore) {
                object : ViewModelStoreOwner {
                    override val viewModelStore: ViewModelStore = tableStore
                }
            }
            CompositionLocalProvider(LocalViewModelStoreOwner provides tableOwner) {
                val vm: TableViewModel = viewModel(
                    key = "table_${r.instanceId}_${session.userId}",
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            TableViewModel(
                                api = api,
                                session = session,
                                tableIdOrCode = r.tableIdOrCode,
                                roomCode = r.roomCode,
                                initialTableName = r.tableName,
                                initialNumericTableId = r.numericTableId,
                                storeBilling = playBilling,
                                onResolvedTableInfo = { resolvedId, resolvedName, resolvedRoomCode ->
                                    sessionStore.addRecentTableId(
                                        tableIdOrCode = r.tableIdOrCode,
                                        label = resolvedName,
                                        tableId = resolvedId,
                                        serverUrl = session.serverUrl,
                                    )
                                    recentTables = sessionStore.recentTableIds(session.serverUrl)
                                    unavailableTableInstanceIds.remove(r.instanceId)
                                    val topTableInstanceId = backStack.filterIsInstance<AppRoute.Table>().lastOrNull()?.instanceId
                                    if (topTableInstanceId == r.instanceId && session.isSignedIn && session.ageVerified) {
                                        lastPersistedTableInstanceId = r.instanceId
                                        sessionStore.saveActiveTable(
                                            ActiveTableSession(
                                                tableIdOrCode = r.tableIdOrCode,
                                                roomCode = resolvedRoomCode ?: r.roomCode,
                                                tableName = resolvedName,
                                                numericTableId = resolvedId,
                                            ),
                                            serverUrl = session.serverUrl,
                                        )
                                    }
                                },
                                onTableUnavailable = {
                                    unavailableTableInstanceIds.add(r.instanceId)
                                    syncActiveTablePersistence(backStack)
                                },
                            ) as T
                    },
                )
                SideEffect {
                    if (tableViewModels[r.instanceId] !== vm) {
                        tableViewModels[r.instanceId] = vm
                        retainedTableRoutes[r.instanceId] = r
                        tableStateVersion++
                    }
                }
                TableScreen(
                    viewModel = vm,
                    heroDisplayName = session.displayName,
                    currentAvatarId = session.avatarId,
                    remoteConfig = remoteConfig,
                    onSaveProfile = { nextName, chosenAvatar ->
                        api.updateMyProfile(session.serverUrl, session.accessToken, nextName, chosenAvatar)
                            .onSuccess { saved ->
                                authSessionManager.saveProfile(
                                    saved.displayName.ifEmpty { nextName },
                                    saved.avatarId,
                                )
                                session = authSessionManager.currentSession()
                            }
                    },
                    onOpenHandHistory = { idOrCode, tableName ->
                        pushRoute(AppRoute.TableHands(tableIdOrCode = idOrCode, tableName = tableName))
                    },
                    onOpenTableLedger = { idOrCode, tableName ->
                        pushRoute(AppRoute.TableLedger(tableIdOrCode = idOrCode, tableName = tableName))
                    },
                    onOpenGrievance = {
                        pushRoute(AppRoute.Grievance("Gameplay"))
                    },
                    onOpenTournamentLobby = { clubId, tournamentId, isDirector ->
                        val cached = notifClubs.firstOrNull { it.clubId == clubId }
                            ?: sessionStore.savedClubs(session.serverUrl).firstOrNull { it.clubId == clubId }
                        pushRoute(
                            AppRoute.TournamentLobby(
                                clubId = clubId,
                                clubName = cached?.name ?: "Club",
                                tournamentId = tournamentId,
                                isAdminOrManager = isDirector || cached?.isAdminOrManager == true,
                            ),
                        )
                    },
                    onTournamentTableMoved = { toTableId, toTableNumber, toSeat, isFinalTable, _ ->
                        val destLabel = if (isFinalTable) "Final Table" else "Table $toTableNumber"
                        tableMoveToast = "Moved to $destLabel • Seat ${toSeat + 1}"
                        val oldKey = r.instanceId
                        val withoutOld = backStack.filterNot { it is AppRoute.Table && it.instanceId == oldKey }
                        val nextRoute = AppRoute.Table(
                            tableIdOrCode = toTableId.toString(),
                            roomCode = null,
                            tableName = destLabel,
                            numericTableId = toTableId,
                        )
                        tableStores.remove(oldKey)?.clear()
                        tableViewModels.remove(oldKey)
                        retainedTableRoutes.remove(oldKey)
                        setBackStack(withoutOld + nextRoute)
                    },
                    onTableEndedNotice = { msg -> lobbyNotice = msg },
                    onLeaveTable = { popRoute() },
                )
            }
        }

        is AppRoute.TableHands -> HandHistoryScreen(
            api = api,
            session = session,
            tableIdOrCode = r.tableIdOrCode,
            tableName = r.tableName,
            bottomOverlayPadding = if (activeSeatedBanner != null) 88.dp else 0.dp,
            onOpenReplay = { handId ->
                pushRoute(AppRoute.HandReplay(handId))
            },
            onBack = { popRoute() },
        )

        is AppRoute.TableLedger -> TableLedgerScreen(
            api = api,
            session = session,
            tableIdOrCode = r.tableIdOrCode,
            initialTableName = r.tableName,
            onOpenHandHistory = { idOrCode, tableName ->
                pushRoute(AppRoute.TableHands(tableIdOrCode = idOrCode, tableName = tableName))
            },
            onBack = { popRoute() },
        )

        is AppRoute.HandReplay -> HandReplayScreen(
            api = api,
            session = session,
            handId = r.handId,
            shareSlug = r.shareSlug,
            bottomOverlayPadding = if (activeSeatedBanner != null) 88.dp else 0.dp,
            onBack = { popRoute() },
        )

        AppRoute.BillingRunway -> BillingRunwayScreen(
            api = api,
            session = session,
            onBack = { popRoute() },
            storeBilling = playBilling,
            remoteConfig = remoteConfig,
        )

        is AppRoute.Grievance -> GrievanceScreen(
            api = api,
            session = session,
            initialCategory = r.initialCategory,
            onBack = { popRoute() },
            remoteConfig = remoteConfig,
        )
    }
    }

    val isInActiveTable = currentRoute is AppRoute.Table
    val rawGate = com.example.clubpoker.data.evaluateAppGate(
        config = remoteConfig,
        currentBuild = BuildConfig.VERSION_CODE,
        isInActiveTable = isInActiveTable,
    )
    val visibleGate = if (
        rawGate is com.example.clubpoker.data.AppGateState.SoftUpdate &&
        (remoteConfigStore.isSoftUpdateDismissed(rawGate.recommendedBuild) || softUpdateDismissedBuild >= rawGate.recommendedBuild)
    ) {
        com.example.clubpoker.data.AppGateState.None
    } else {
        rawGate
    }
    com.example.clubpoker.ui.common.RemoteConfigGateOverlay(
        gate = visibleGate,
        onDismissSoftUpdate = { build ->
            softUpdateDismissedBuild = build
            remoteConfigStore.dismissSoftUpdate(build)
        },
    )

    LaunchedEffect(tableMoveToast) {
        if (tableMoveToast != null) {
            delay(4_500L)
            tableMoveToast = null
        }
    }

    AnimatedVisibility(
        visible = tableMoveToast != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 56.dp, start = 16.dp, end = 16.dp),
    ) {
        com.example.clubpoker.ui.common.TopMessageBanner(
            message = tableMoveToast,
            tone = com.example.clubpoker.ui.common.TopBannerTone.NOTICE,
            opaqueBackground = true,
            maxWidth = 460.dp,
            onDismiss = { tableMoveToast = null },
        )
    }

    LaunchedEffect(activeSeatedBanner, currentRoute) {
        val banner = activeSeatedBanner
        if (banner == null || (!banner.isHeroTurn && !banner.isTournamentSpectate)) {
            dismissedSeatedBannerKey = null
        }
    }

    val visibleSeatedBanner = activeSeatedBanner?.takeIf { banner ->
        (banner.isHeroTurn || banner.isTournamentSpectate) && banner.tableIdOrCode != dismissedSeatedBannerKey
    }

    AnimatedVisibility(
        visible = visibleSeatedBanner != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        visibleSeatedBanner?.let { banner ->
            ReturnToTableBanner(
                banner = banner,
                onReturn = { returnToSeatedTable() },
                onDismiss = { dismissedSeatedBannerKey = banner.tableIdOrCode },
            )
        }
    }
    }

    if (showNotificationsSheet && session.isSignedIn && session.ageVerified) {
        NotificationsSheet(
            api = api,
            session = session,
            clubs = notifClubs.ifEmpty { sessionStore.savedClubs(session.serverUrl) },
            onUnreadCountChanged = { unreadNotificationsCount = it },
            onOpenNotification = { item ->
                showNotificationsSheet = false
                handleNotificationTarget(
                    resolveNotificationDeepLink(item.kind, item.clubId, item.tableId),
                )
            },
            onDismiss = { showNotificationsSheet = false },
        )
    }
}

internal fun resolveInitialBackStack(
    isAuthenticated: Boolean,
    hasLaunchDeepLink: Boolean,
    resumableTable: ActiveTableSession?,
): List<AppRoute> {
    if (!isAuthenticated) return listOf(AppRoute.Auth)
    if (!hasLaunchDeepLink && resumableTable != null) {
        return listOf(
            AppRoute.Lobby,
            AppRoute.Table(
                tableIdOrCode = resumableTable.tableIdOrCode,
                roomCode = resumableTable.roomCode,
                tableName = resumableTable.tableName,
                numericTableId = resumableTable.numericTableId,
            ),
        )
    }
    return listOf(AppRoute.Lobby)
}

@Composable
private fun AnimatedSplashOverlay(onFinished: () -> Unit) {
    val glowAlpha = remember { Animatable(0f) }
    val glowScale = remember { Animatable(0.82f) }
    val logoScale = remember { Animatable(0.92f) }
    val logoBorderAlpha = remember { Animatable(0f) }
    val ring1Scale = remember { Animatable(0.92f) }
    val ring1Alpha = remember { Animatable(0f) }
    val ring2Scale = remember { Animatable(0.92f) }
    val ring2Alpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(14f) }
    val dismissAlpha = remember { Animatable(1f) }
    val dismissScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Phase 1: Ambient glow + logo spring pulse + first expanding gold chip ring
        launch {
            glowAlpha.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            glowScale.animateTo(1.15f, tween(550, easing = FastOutSlowInEasing))
        }
        launch {
            logoBorderAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                1.07f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            )
            logoScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
            )
        }
        launch {
            ring1Alpha.snapTo(0.85f)
            launch { ring1Scale.animateTo(1.85f, tween(750, easing = FastOutSlowInEasing)) }
            ring1Alpha.animateTo(0f, tween(750, easing = FastOutSlowInEasing))
        }

        // Phase 2: Second gold ripple + title reveal
        delay(150L)
        launch {
            ring2Alpha.snapTo(0.65f)
            launch { ring2Scale.animateTo(2.25f, tween(820, easing = FastOutSlowInEasing)) }
            ring2Alpha.animateTo(0f, tween(820, easing = FastOutSlowInEasing))
        }
        launch {
            textAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            textOffsetY.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
        }

        // Phase 3: Hold briefly so brand reads cleanly, then dissolve into the live app
        delay(780L)
        launch {
            dismissScale.animateTo(1.04f, tween(300, easing = FastOutSlowInEasing))
        }
        dismissAlpha.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .scale(dismissScale.value)
            .alpha(dismissAlpha.value)
            .background(Color(0xFF071610)),
        contentAlignment = Alignment.Center,
    ) {
        // Radial felt + gold ambient bloom
        Box(
            modifier = Modifier
                .size(460.dp)
                .scale(glowScale.value)
                .alpha(glowAlpha.value)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            PokerColors.Gold.copy(alpha = 0.20f),
                            PokerColors.FeltCenter.copy(alpha = 0.45f),
                            Color.Transparent,
                        ),
                    ),
                    shape = CircleShape,
                ),
        )

        // Expanding gold chip-ring ripples
        Box(
            modifier = Modifier
                .size(132.dp)
                .scale(ring1Scale.value)
                .alpha(ring1Alpha.value)
                .border(2.dp, PokerColors.Gold.copy(alpha = 0.55f), CircleShape),
        )
        Box(
            modifier = Modifier
                .size(132.dp)
                .scale(ring2Scale.value)
                .alpha(ring2Alpha.value)
                .border(1.5.dp, PokerColors.Gold.copy(alpha = 0.32f), CircleShape),
        )

        // Centered app icon artwork
        val iconShape = RoundedCornerShape(28.dp)
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_artwork),
            contentDescription = "Ace Kicker",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(120.dp)
                .scale(logoScale.value)
                .shadow(elevation = 16.dp, shape = iconShape, clip = false)
                .clip(iconShape)
                .border(
                    width = 1.75.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            PokerColors.Gold.copy(alpha = 0.9f * logoBorderAlpha.value),
                            PokerColors.Gold.copy(alpha = 0.25f * logoBorderAlpha.value),
                        ),
                    ),
                    shape = iconShape,
                ),
        )

        // Title & suit pips positioned below the centered logo
        Column(
            modifier = Modifier
                .offset(y = (118f + textOffsetY.value).dp)
                .alpha(textAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Ace Kicker",
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                color = PokerColors.TextPrimary,
            )
            Text(
                text = "Private Home Games",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = PokerColors.TextMuted,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "♠   ♥   ♦   ♣",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = PokerColors.Gold.copy(alpha = 0.85f),
            )
        }
    }
}

private data class SeatedTableBannerState(
    val instanceId: String?,
    val tableIdOrCode: String,
    val roomCode: String?,
    val tableName: String,
    val numericTableId: Long?,
    val isHeroTurn: Boolean,
    val turnRemainingSecs: Int?,
    val isTournamentSpectate: Boolean = false,
)

@Composable
private fun ReturnToTableBanner(
    banner: SeatedTableBannerState,
    onReturn: () -> Unit,
    onDismiss: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(banner.isHeroTurn) {
        if (banner.isHeroTurn) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PokerColors.SurfaceElevated,
        shadowElevation = 10.dp,
        border = BorderStroke(
            width = if (banner.isHeroTurn) 1.5.dp else 1.dp,
            color = if (banner.isHeroTurn) PokerColors.Gold else PokerColors.EmeraldAction.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .clickable(onClick = onReturn),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (banner.isHeroTurn) PokerColors.Gold.copy(alpha = 0.24f) else PokerColors.FeltCenter)
                    .border(
                        1.dp,
                        if (banner.isHeroTurn) PokerColors.Gold else PokerColors.EmeraldAction.copy(alpha = 0.6f),
                        RoundedCornerShape(8.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (banner.isHeroTurn) Icons.Default.Bolt else Icons.Default.Casino,
                    contentDescription = null,
                    tint = if (banner.isHeroTurn) PokerColors.Gold else PokerColors.SignalGood,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (banner.isHeroTurn) "Your Turn to Act" else "Seated at Table",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (banner.isHeroTurn) PokerColors.Gold else PokerColors.TextPrimary,
                    )
                    if (banner.isHeroTurn && banner.turnRemainingSecs != null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(PokerColors.Gold)
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                text = "${banner.turnRemainingSecs}s",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF1A1304),
                            )
                        }
                    }
                }
                Text(
                    text = banner.tableName,
                    fontSize = 12.sp,
                    color = PokerColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (banner.isHeroTurn) PokerColors.Gold else PokerColors.Gold.copy(alpha = 0.14f))
                    .then(
                        if (banner.isHeroTurn) Modifier
                        else Modifier.border(1.dp, PokerColors.Gold.copy(alpha = 0.45f), CircleShape),
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = if (banner.isHeroTurn) "Act Now" else "Return",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (banner.isHeroTurn) Color(0xFF1A1304) else PokerColors.Gold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = if (banner.isHeroTurn) Color(0xFF1A1304) else PokerColors.Gold,
                    modifier = Modifier.size(13.dp),
                )
            }
            if (onDismiss != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = PokerColors.TextMuted,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}
