package com.example.clubpoker.ui.clubs

import com.example.clubpoker.data.userFriendlyMessage
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.ClubInviteResponse
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.ScreenDataCacheStore
import com.example.clubpoker.BuildConfig
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.SessionStore
import com.example.clubpoker.data.TableCreationDefaults
import com.example.clubpoker.data.TableVariantOption
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.ui.common.NumericOutlinedTextField
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.extractClubInviteCode
import com.example.clubpoker.data.disambiguateTableName
import com.example.clubpoker.data.formatAutoTableName
import com.example.clubpoker.ui.common.ActiveServerTag
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.ui.common.PokerStateCard
import com.example.clubpoker.ui.common.ScreenStateKind
import com.example.clubpoker.ui.notifications.NotificationBellButton
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val CLUB_MIN_BUYIN_FLOOR = 20L
private const val CLUB_MAX_BUYIN_CEILING = 2_000_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubsScreen(
    api: PokerApiClient,
    session: UserSession,
    sessionStore: SessionStore,
    unreadNotificationsCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    initialInviteCode: String? = null,
    onConsumeInviteCode: () -> Unit = {},
    onSelectClub: (ClubSummary) -> Unit = {},
    onOpenClubTable: (tableId: Long, tableName: String) -> Unit = { _, _ -> },
    onOpenClubLedger: (clubId: Long, clubName: String) -> Unit = { _, _ -> },
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val cachedClubs = remember(session.userId, session.serverUrl) {
        ScreenDataCache.getClubs(session.serverUrl, session.userId)
    }
    var clubs by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedClubs?.clubs ?: sessionStore.savedClubs(session.serverUrl))
    }
    var liveTableCounts by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedClubs?.liveTableCounts.orEmpty())
    }
    var loading by remember(session.userId, session.serverUrl) { mutableStateOf(clubs.isEmpty()) }
    var pullRefreshing by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var prefilledInviteCode by remember { mutableStateOf<String?>(null) }
    var inviteDialogData by remember { mutableStateOf<Triple<ClubSummary, ClubInviteResponse, Boolean?>?>(null) }

    LaunchedEffect(initialInviteCode) {
        if (!initialInviteCode.isNullOrBlank()) {
            prefilledInviteCode = initialInviteCode
            showJoinDialog = true
            onConsumeInviteCode()
        }
    }

    fun refreshClubs(userPull: Boolean = false) {
        scope.launch {
            loading = true
            if (userPull) pullRefreshing = true
            errorMessage = null
            coroutineScope {
                val clubsDef = async { api.listClubs(session.serverUrl, session.accessToken) }
                val activeDef = async { api.listActiveTables(session.serverUrl, session.accessToken) }
                val clubsRes = clubsDef.await()
                val activeRes = activeDef.await()

                var nextClubs = clubs
                var nextCounts = liveTableCounts
                clubsRes
                    .onSuccess { remote ->
                        nextClubs = remote
                        clubs = remote
                        sessionStore.replaceSavedClubs(remote, session.serverUrl)
                    }
                    .onFailure { err ->
                        nextClubs = sessionStore.savedClubs(session.serverUrl)
                        clubs = nextClubs
                        errorMessage = err.userFriendlyMessage("Failed to load clubs")
                    }
                activeRes.onSuccess { tables ->
                    nextCounts = tables.mapNotNull { it.clubId }.groupingBy { it }.eachCount()
                    liveTableCounts = nextCounts
                }
                ScreenDataCache.putClubs(
                    serverUrl = session.serverUrl,
                    userId = session.userId,
                    snapshot = ScreenDataCacheStore.ClubsSnapshot(
                        clubs = nextClubs,
                        liveTableCounts = nextCounts,
                    ),
                )
            }
            loading = false
            pullRefreshing = false
        }
    }

    LaunchedEffect(session.userId, session.serverUrl) {
        refreshClubs()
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
                            text = "Private Clubs",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (BuildConfig.DEBUG) {
                                "Create, join & manage • ${ServerEnvironment.shortLabel(session.serverUrl)}"
                            } else {
                                "Create, join & manage"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                        )
                    }
                },
                actions = {
                    ActiveServerTag(
                        serverUrl = session.serverUrl,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                    IconButton(onClick = { refreshClubs() }, enabled = !loading) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh clubs",
                            tint = PokerColors.TextMuted,
                        )
                    }
                    NotificationBellButton(
                        unreadCount = unreadNotificationsCount,
                        onClick = onOpenNotifications,
                    )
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
            if (statusNotice != null || errorMessage != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
                        onAction = { refreshClubs() },
                        onDismiss = { errorMessage = null },
                    )
                }
            }
            PullToRefreshBox(
                isRefreshing = pullRefreshing,
                onRefresh = { refreshClubs(userPull = true) },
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
            item { Spacer(modifier = Modifier.height(6.dp)) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.Gold,
                            contentColor = Color(0xFF1A1304),
                        ),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Club", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { showJoinDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            Icons.Default.Group,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = PokerColors.Gold,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Join Club", color = PokerColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (loading && clubs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        DelayedLoadingSpinner(visible = true)
                    }
                }
            } else if (clubs.isEmpty() && !errorMessage.isNullOrBlank()) {
                item {
                    PokerStateCard(
                        kind = ScreenStateKind.ERROR,
                        title = "Couldn't Load Clubs",
                        message = errorMessage!!,
                        retryLabel = "Retry",
                        onRetry = { refreshClubs() },
                    )
                }
            } else if (clubs.isEmpty()) {
                item {
                    PokerStateCard(
                        kind = ScreenStateKind.EMPTY,
                        title = "No Clubs Yet",
                        message = "Create your own private poker club or join an existing club using an invite link or code.",
                        icon = Icons.Default.Group,
                        ctaLabel = "Create Club",
                        onCta = { showCreateDialog = true },
                    )
                }
            } else {
                if (clubs.size > 5) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search clubs…") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                val q = searchQuery.trim()
                val sortedFilteredClubs = clubs
                    .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
                    .sortedWith(
                        compareByDescending<ClubSummary> { liveTableCounts[it.clubId] ?: 0 }
                            .thenByDescending { it.isActive }
                            .thenBy { it.name.lowercase() },
                    )
                items(sortedFilteredClubs, key = { it.clubId }) { club ->
                    ClubCard(
                        club = club,
                        liveTableCount = liveTableCounts[club.clubId] ?: 0,
                        onOpenClub = { if (club.isActive) onSelectClub(club) },
                        onInvite = {
                            scope.launch {
                                errorMessage = null
                                api.createClubInvite(session.serverUrl, session.accessToken, club.clubId)
                                    .onSuccess { inv ->
                                        val autoApprove = api.getClubSettings(session.serverUrl, session.accessToken, club.clubId)
                                            .getOrNull()
                                            ?.autoApproveJoinRequests
                                        inviteDialogData = Triple(club, inv, autoApprove)
                                    }
                                    .onFailure { err -> errorMessage = err.userFriendlyMessage("Failed to create invite") }
                            }
                        },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
        }
        }
        }
    }

    if (showCreateDialog) {
        CreateClubDialog(
            api = api,
            session = session,
            onDismiss = { showCreateDialog = false },
            onCreated = { created ->
                sessionStore.addSavedClub(created, session.serverUrl)
                showCreateDialog = false
                refreshClubs()
            },
        )
    }

    if (showJoinDialog) {
        JoinClubDialog(
            api = api,
            session = session,
            initialCode = prefilledInviteCode,
            onDismiss = {
                showJoinDialog = false
                prefilledInviteCode = null
            },
            onJoined = { joined ->
                showJoinDialog = false
                prefilledInviteCode = null
                statusNotice = if (joined.isPending) {
                    "Join request sent to ${joined.name}. Waiting for admin/manager approval."
                } else {
                    "Joined ${joined.name}!"
                }
                refreshClubs()
            },
        )
    }

    val invTriple = inviteDialogData
    if (invTriple != null) {
        ClubInviteDialog(
            clubName = invTriple.first.name,
            invite = invTriple.second,
            autoApproveJoinRequests = invTriple.third,
            onCopied = { msg ->
                statusNotice = msg
                inviteDialogData = null
            },
            onShareUnavailable = { msg -> statusNotice = msg },
            onDismiss = { inviteDialogData = null },
        )
    }
}

internal data class ClubInviteCopy(
    val dialogDescription: String,
    val shareBody: String,
)

internal fun formatClubInviteCopy(
    clubName: String,
    clubCode: String,
    displayInviteUrl: String,
    autoApproveJoinRequests: Boolean?,
): ClubInviteCopy {
    val (dialogDescription, shareNote) = when (autoApproveJoinRequests) {
        true -> (
            "Share this code or invite link. Invited players join immediately because auto-approve is enabled." to
                "(Auto-approve is on — tap the link or enter the code to join immediately!)"
            )
        false -> (
            "Share this code or invite link. Invited players will submit a join request for admin/manager approval." to
                "(Your join request will be approved by the club admin/manager.)"
            )
        null -> (
            "Share this code or invite link. Invited players will join immediately if auto-approve is enabled, or submit a request for approval." to
                "(Depending on club settings, you'll join immediately or submit a request for approval.)"
            )
    }
    val shareBody = "Join my private poker club \"$clubName\"!\n" +
        "Invite Code: $clubCode\n" +
        "Link: $displayInviteUrl\n" +
        shareNote
    return ClubInviteCopy(
        dialogDescription = dialogDescription,
        shareBody = shareBody,
    )
}

@Composable
internal fun ClubInviteDialog(
    clubName: String,
    invite: ClubInviteResponse,
    autoApproveJoinRequests: Boolean? = null,
    onCopied: (String) -> Unit,
    onShareUnavailable: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val displayInviteUrl = com.example.clubpoker.data.canonicalShareBaseUrl(invite.inviteUrl)
    val inviteCopy = remember(clubName, invite.clubCode, displayInviteUrl, autoApproveJoinRequests) {
        formatClubInviteCopy(
            clubName = clubName,
            clubCode = invite.clubCode,
            displayInviteUrl = displayInviteUrl,
            autoApproveJoinRequests = autoApproveJoinRequests,
        )
    }
    val shareBody = inviteCopy.shareBody
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PokerColors.SurfaceDark,
        title = { Text("Invite to $clubName", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = inviteCopy.dialogDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PokerColors.SurfaceElevated)
                        .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(12.dp))
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = invite.clubCode,
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = PokerColors.Gold,
                    )
                }
                Text(
                    text = displayInviteUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Join $clubName on Ace Kicker")
                        putExtra(Intent.EXTRA_TEXT, shareBody)
                    }
                    try {
                        context.startActivity(Intent.createChooser(sendIntent, "Share Club Invite"))
                    } catch (_: ActivityNotFoundException) {
                        onShareUnavailable("No share app available — copy the invite code instead.")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Link", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("Club Invite", shareBody))
                        onCopied("Copied invite code ${invite.clubCode}")
                    },
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = PokerColors.Gold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", color = PokerColors.Gold)
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = PokerColors.TextMuted)
                }
            }
        },
    )
}

@Composable
private fun ClubCard(
    club: ClubSummary,
    liveTableCount: Int,
    onOpenClub: () -> Unit,
    onInvite: () -> Unit,
) {
    val roleBg = when {
        club.isPending -> Color(0x33FBBF24)
        club.isOwner -> PokerColors.GoldSoft
        club.isManager -> Color(0x331D8A5E)
        else -> PokerColors.SurfaceElevated
    }
    val roleFg = when {
        club.isPending -> PokerColors.SignalFair
        club.isOwner -> PokerColors.Gold
        club.isManager -> PokerColors.SignalGood
        else -> PokerColors.TextMuted
    }
    val badgeLabel = if (club.isPending) "Pending Approval" else club.role.ifBlank { "Member" }

    Card(
        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (club.isPending) Color(0x55FBBF24) else PokerColors.SurfaceElevated, RoundedCornerShape(16.dp))
            .clickable(enabled = club.isActive, onClick = onOpenClub),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = club.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(roleBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = roleFg,
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (club.isActive) {
                            val liveBg = if (liveTableCount > 0) Color(0x2E1D8A5E) else PokerColors.SurfaceElevated
                            val liveFg = if (liveTableCount > 0) PokerColors.SignalGood else PokerColors.TextMuted
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(liveBg)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (liveTableCount == 1) "1 Live Table" else "$liveTableCount Live Tables",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = liveFg,
                                )
                            }
                        }
                    }
                }

                if (club.isActive) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (club.isAdminOrManager) {
                            IconButton(onClick = onInvite, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Invite to Club",
                                    tint = PokerColors.Gold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Club",
                            tint = PokerColors.TextMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            if (club.isPending) {
                Text(
                    text = "Waiting for an admin or manager to approve your join request.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun CreateClubDialog(
    api: PokerApiClient,
    session: UserSession,
    onDismiss: () -> Unit,
    onCreated: (ClubSummary) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val generatedClubId = remember { Random.nextLong(100_000L, 999_999L) }
    var clubName by remember { mutableStateOf("") }
    var allowMembersToHost by remember { mutableStateOf(false) }
    var showLedgerToAll by remember { mutableStateOf(false) }
    var showMembersToAll by remember { mutableStateOf(false) }
    var autoApproveJoinRequests by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = PokerColors.SurfaceDark,
        title = { Text("Create Private Club", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = clubName,
                    onValueChange = { clubName = it.take(64) },
                    label = { Text("Club Name (1-64 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Club Settings",
                    style = MaterialTheme.typography.labelMedium,
                    color = PokerColors.TextMuted,
                )
                CreateClubToggleRow("Allow Members to Host Tables", allowMembersToHost) { allowMembersToHost = it }
                CreateClubToggleRow("Allow Members to Combine Ledgers", showLedgerToAll) { showLedgerToAll = it }
                CreateClubToggleRow("Show Members to All", showMembersToAll) { showMembersToAll = it }
                CreateClubToggleRow("Auto Approve Join Requests", autoApproveJoinRequests) { autoApproveJoinRequests = it }
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        color = Color(0xFFFFB4AB),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = clubName.trim()
                    val cleanNick = session.displayName.trim().ifEmpty { "Owner" }.take(32)
                    when {
                        cleanName.isEmpty() ->
                            error = "Club Name cannot be empty."
                        else -> {
                            scope.launch {
                                submitting = true
                                error = null
                                api.createClub(
                                    serverUrl = session.serverUrl,
                                    token = session.accessToken,
                                    clubId = generatedClubId,
                                    name = cleanName,
                                    ownerNickname = cleanNick,
                                    allowMembersToHost = allowMembersToHost,
                                    showLedgerToAll = showLedgerToAll,
                                    showMembersToAll = showMembersToAll,
                                    autoApproveJoinRequests = autoApproveJoinRequests,
                                ).onSuccess { created ->
                                    submitting = false
                                    onCreated(
                                        ClubSummary(
                                            clubId = created.clubId,
                                            name = created.name,
                                            ownerId = session.userId,
                                            role = "Owner",
                                            nickname = cleanNick,
                                            allowMembersToHost = allowMembersToHost,
                                            showLedgerToAll = showLedgerToAll,
                                        ),
                                    )
                                }.onFailure { err ->
                                    submitting = false
                                    error = err.userFriendlyMessage("Failed to create club")
                                }
                            }
                        }
                    }
                },
                enabled = !submitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
            ) {
                Text(if (submitting) "Creating..." else "Create", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text("Cancel", color = PokerColors.TextMuted)
            }
        },
    )
}

@Composable
private fun CreateClubToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = PokerColors.TextPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PokerColors.DeepBg,
                checkedTrackColor = PokerColors.Gold,
            ),
        )
    }
}

@Composable
private fun JoinClubDialog(
    api: PokerApiClient,
    session: UserSession,
    initialCode: String? = null,
    onDismiss: () -> Unit,
    onJoined: (ClubSummary) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var codeOrIdInput by remember(initialCode) { mutableStateOf(initialCode.orEmpty()) }
    var nickname by remember { mutableStateOf(session.displayName.take(32)) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = PokerColors.SurfaceDark,
        title = { Text("Request to Join Club", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste a club invite link or 8-character invite code. An admin or manager will review your request.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
                OutlinedTextField(
                    value = codeOrIdInput,
                    onValueChange = { codeOrIdInput = it.take(128) },
                    label = { Text("Invite Link or Code") },
                    placeholder = { Text("e.g. ABCD2345 or invite link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it.take(32) },
                    label = { Text("Club Nickname (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        color = Color(0xFFFFB4AB),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = codeOrIdInput.trim()
                    val inviteCode = extractClubInviteCode(trimmed)
                    val numericId = trimmed.toLongOrNull()?.takeIf { it > 0L }
                    if (inviteCode == null && numericId == null) {
                        error = "Enter a valid club invite link or 8-character invite code."
                        return@Button
                    }
                    scope.launch {
                        submitting = true
                        error = null
                        val res = if (inviteCode != null) {
                            api.joinClubByCode(
                                serverUrl = session.serverUrl,
                                token = session.accessToken,
                                code = inviteCode,
                                nickname = nickname.trim().takeIf { it.isNotEmpty() },
                            )
                        } else if (numericId != null) {
                            api.joinClub(
                                serverUrl = session.serverUrl,
                                token = session.accessToken,
                                clubId = numericId,
                                nickname = nickname.trim().takeIf { it.isNotEmpty() },
                            )
                        } else {
                            Result.failure(IllegalArgumentException("Invalid club code or ID"))
                        }
                        res.onSuccess { summary ->
                            submitting = false
                            onJoined(summary)
                        }.onFailure { err ->
                            submitting = false
                            error = err.userFriendlyMessage("Failed to request join")
                        }
                    }
                },
                enabled = !submitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.EmeraldAction,
                    contentColor = Color.White,
                ),
            ) {
                Text(if (submitting) "Sending..." else "Request Join", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text("Cancel", color = PokerColors.TextMuted)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LaunchClubTableSheet(
    api: PokerApiClient,
    session: UserSession,
    club: ClubSummary,
    existingTodayTableNames: List<String> = emptyList(),
    clubSettings: com.example.clubpoker.data.ClubSettings? = null,
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
    initialSchedule: com.example.clubpoker.data.ClubGameSchedule? = null,
    onDismiss: () -> Unit,
    onCreated: (tableId: Long, tableName: String) -> Unit,
) {
    val context = LocalContext.current
    val userPrefs = remember(context) { UserPreferencesStore(context) }
    val saved = remember { userPrefs.loadTableCreationDefaults() }
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialVariant = remember(initialSchedule) {
        initialSchedule?.let { TableVariantOption.fromWire(it.variant) } ?: saved.variant
    }
    val initialMaxSeats = remember(initialSchedule) {
        initialSchedule?.maxSeats?.coerceIn(2, 9) ?: saved.maxSeats
    }
    val initialSb = remember(initialSchedule) {
        (initialSchedule?.smallBlind ?: saved.smallBlind).coerceAtLeast(1L)
    }
    val initialBb = remember(initialSchedule) {
        (initialSchedule?.bigBlind ?: saved.bigBlind).coerceAtLeast(initialSb)
    }
    val initialMinBuyin = remember(initialSchedule, initialBb) {
        if (initialSchedule != null) {
            (initialBb * 20L).coerceIn(CLUB_MIN_BUYIN_FLOOR, CLUB_MAX_BUYIN_CEILING)
        } else {
            saved.minBuyin
        }
    }
    val initialMaxBuyin = remember(initialSchedule, initialBb, initialMinBuyin) {
        if (initialSchedule != null) {
            (initialBb * 100L).coerceIn(initialMinBuyin, CLUB_MAX_BUYIN_CEILING)
        } else {
            saved.maxBuyin
        }
    }

    var variant by remember(initialSchedule) { mutableStateOf(initialVariant) }
    var customTableName by remember(initialSchedule) {
        val prefill = initialSchedule?.title?.trim()?.take(48).orEmpty()
        mutableStateOf(
            prefill.ifEmpty {
                disambiguateTableName(formatAutoTableName(initialVariant.wireValue), existingTodayTableNames)
            },
        )
    }
    var hasEditedTableName by remember(initialSchedule) {
        mutableStateOf(!initialSchedule?.title?.trim().isNullOrEmpty())
    }
    val suggestedTableName = remember(variant, existingTodayTableNames) {
        disambiguateTableName(formatAutoTableName(variant.wireValue), existingTodayTableNames)
    }
    var maxSeats by remember(initialSchedule) { mutableIntStateOf(initialMaxSeats) }
    var smallBlind by remember(initialSchedule) { mutableLongStateOf(initialSb) }
    val blindPresets = remember { listOf(5L to 10L, 10L to 20L, 25L to 50L, 50L to 100L) }
    var bigBlind by remember(initialSchedule) { mutableLongStateOf(initialBb) }
    var customBlindsExpanded by remember(initialSchedule) {
        mutableStateOf(blindPresets.none { (sb, bb) -> sb == initialSb && bb == initialBb })
    }
    var smallBlindText by remember(initialSchedule) { mutableStateOf(initialSb.toString()) }
    var bigBlindText by remember(initialSchedule) { mutableStateOf(initialBb.toString()) }
    var hasEditedBigBlind by remember(initialSchedule) { mutableStateOf(initialBb != initialSb * 2L) }
    var minBuyinInput by remember(initialSchedule) { mutableStateOf(initialMinBuyin.toString()) }
    var maxBuyinInput by remember(initialSchedule) { mutableStateOf(initialMaxBuyin.toString()) }
    var actionClockMs by remember { mutableStateOf<Long?>(saved.actionClockMs) }
    var timebankInitialMs by remember { mutableLongStateOf(saved.timebankInitialMs) }
    var timebankMaxChips by remember { mutableIntStateOf(saved.timebankMaxChips.coerceIn(1, 10)) }
    var disconnectGraceMs by remember { mutableLongStateOf(saved.disconnectGraceMs) }
    var allowRit by remember { mutableStateOf(saved.allowRunItTwice) }
    var allowRabbit by remember { mutableStateOf(saved.allowRabbitHunt) }
    var allowUtgStraddle by remember { mutableStateOf(saved.allowUtgStraddle) }
    var allowMissStraddle by remember { mutableStateOf(saved.allowMississippiStraddle) }
    var requireBuyinApproval by remember { mutableStateOf(saved.requireBuyinApproval) }
    var clubPoolEnabled by remember(clubSettings?.clubId, clubSettings?.defaultClubPoolBps) {
        mutableStateOf((clubSettings?.defaultClubPoolBps ?: 0) > 0)
    }
    var clubPoolBps by remember(clubSettings?.clubId, clubSettings?.defaultClubPoolBps) {
        mutableIntStateOf((clubSettings?.defaultClubPoolBps ?: 0).takeIf { it > 0 } ?: 500)
    }
    var clubPoolCapInput by remember(clubSettings?.clubId, clubSettings?.defaultClubPoolCapChips) {
        val cap = clubSettings?.defaultClubPoolCapChips ?: 0L
        mutableStateOf(if (cap > 0L) cap.toString() else (saved.bigBlind * 3L).coerceAtLeast(1L).toString())
    }
    var clubPoolNoFlop by remember(clubSettings?.clubId, clubSettings?.defaultClubPoolNoFlopNoDrop) {
        mutableStateOf(clubSettings?.defaultClubPoolNoFlopNoDrop ?: true)
    }
    var launching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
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
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { dismissInput() }) }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Launch Club Table",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${club.name} • ${club.role}",
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.Gold,
            )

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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TableVariantOption.entries.forEach { v ->
                    FilterChip(
                        selected = variant == v,
                        onClick = {
                            dismissInput()
                            variant = v
                            if (!hasEditedTableName) {
                                customTableName = disambiguateTableName(
                                    formatAutoTableName(v.wireValue),
                                    existingTodayTableNames,
                                )
                            }
                        },
                        label = { Text(v.shortLabel) },
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Seats:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                listOf(2, 6, 9).forEach { seats ->
                    FilterChip(
                        selected = maxSeats == seats,
                        onClick = { dismissInput(); maxSeats = seats },
                        label = { Text("$seats-Max") },
                    )
                }
            }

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
                        FilterChip(
                            selected = !customBlindsExpanded && smallBlind == sb && bigBlind == bb,
                            onClick = {
                                dismissInput()
                                customBlindsExpanded = false
                                smallBlind = sb
                                bigBlind = bb
                                smallBlindText = sb.toString()
                                bigBlindText = bb.toString()
                                hasEditedBigBlind = false
                                minBuyinInput = (bb * 20).toString()
                                maxBuyinInput = (bb * 100).toString()
                                error = null
                            },
                            label = { Text("$sb/$bb", maxLines = 1, softWrap = false) },
                        )
                    }
                    FilterChip(
                        selected = customBlindsExpanded || blindPresets.none { (sb, bb) -> sb == smallBlind && bb == bigBlind },
                        onClick = {
                            dismissInput()
                            customBlindsExpanded = !customBlindsExpanded
                            if (customBlindsExpanded) {
                                smallBlindText = smallBlind.toString()
                                bigBlindText = bigBlind.toString()
                                hasEditedBigBlind = bigBlind != smallBlind * 2L
                            }
                        },
                        label = { Text("Custom", maxLines = 1, softWrap = false) },
                    )
                }

                if (customBlindsExpanded) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumericOutlinedTextField(
                            value = smallBlindText,
                            onValueChange = { filtered ->
                                smallBlindText = filtered
                                filtered.toLongOrNull()?.takeIf { it > 0L }?.let { sb ->
                                    smallBlind = sb
                                    if (!hasEditedBigBlind) {
                                        val autoBb = sb * 2L
                                        bigBlind = autoBb
                                        bigBlindText = autoBb.toString()
                                    }
                                }
                                error = null
                            },
                            label = "Small Blind",
                            imeAction = ImeAction.Next,
                            maxLength = 6,
                            modifier = Modifier.weight(1f),
                        )
                        NumericOutlinedTextField(
                            value = bigBlindText,
                            onValueChange = { filtered ->
                                hasEditedBigBlind = true
                                bigBlindText = filtered
                                filtered.toLongOrNull()?.takeIf { it > 0L }?.let { bb ->
                                    bigBlind = bb
                                }
                                error = null
                            },
                            label = "Big Blind",
                            imeAction = ImeAction.Done,
                            onDone = dismissInput,
                            maxLength = 6,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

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
                        FilterChip(
                            selected = minBuyinInput.toLongOrNull() == minVal && maxBuyinInput.toLongOrNull() == maxVal,
                            onClick = {
                                dismissInput()
                                minBuyinInput = minVal.toString()
                                maxBuyinInput = maxVal.toString()
                                error = null
                            },
                            label = { Text("$minMult–$maxMult BB", maxLines = 1, softWrap = false) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NumericOutlinedTextField(
                        value = minBuyinInput,
                        onValueChange = {
                            minBuyinInput = it
                            error = null
                        },
                        label = "Min Buy-In (chips)",
                        imeAction = ImeAction.Next,
                        maxLength = 7,
                        modifier = Modifier.weight(1f),
                    )
                    NumericOutlinedTextField(
                        value = maxBuyinInput,
                        onValueChange = {
                            maxBuyinInput = it
                            error = null
                        },
                        label = "Max Buy-In (chips)",
                        imeAction = ImeAction.Done,
                        onDone = dismissInput,
                        maxLength = 7,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Text(
                text = "Guardrails: virtual chip buy-in range $CLUB_MIN_BUYIN_FLOOR .. $CLUB_MAX_BUYIN_CEILING",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.TextMuted,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Timer:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                listOf(15_000L to "15s", 20_000L to "20s", 30_000L to "30s", null to "Off").forEach { (ms, label) ->
                    FilterChip(
                        selected = actionClockMs == ms,
                        onClick = { dismissInput(); actionClockMs = ms },
                        label = { Text(label, maxLines = 1, softWrap = false) },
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
                            FilterChip(
                                selected = timebankInitialMs == ms,
                                onClick = { dismissInput(); timebankInitialMs = ms },
                                label = { Text(label, maxLines = 1, softWrap = false) },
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
                                FilterChip(
                                    selected = timebankMaxChips == chips,
                                    onClick = { dismissInput(); timebankMaxChips = chips },
                                    label = { Text("$chips×", maxLines = 1, softWrap = false) },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Grace:", style = MaterialTheme.typography.labelLarge, color = PokerColors.TextMuted)
                listOf(30_000L to "30s", 60_000L to "60s", 90_000L to "90s").forEach { (ms, label) ->
                    FilterChip(
                        selected = disconnectGraceMs == ms,
                        onClick = { dismissInput(); disconnectGraceMs = ms },
                        label = { Text(label, maxLines = 1, softWrap = false) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Allow Run It Twice", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = allowRit, onCheckedChange = { dismissInput(); allowRit = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Allow Rabbit Hunt", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = allowRabbit, onCheckedChange = { dismissInput(); allowRabbit = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("UTG Straddle (2×BB)", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = allowUtgStraddle, onCheckedChange = { dismissInput(); allowUtgStraddle = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Button Straddle (2×BB)", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = allowMissStraddle, onCheckedChange = { dismissInput(); allowMissStraddle = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Buy-in & Reload Approval", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = requireBuyinApproval, onCheckedChange = { dismissInput(); requireBuyinApproval = it })
            }

            if (remoteConfig.tables.clubPoolEnabled && club.isAdminOrManager) {
                HorizontalDivider(color = PokerColors.SurfaceElevated)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Club Pool (Play Chips)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Virtual play chips tracked for owners/managers only",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                        )
                    }
                    Switch(checked = clubPoolEnabled, onCheckedChange = { dismissInput(); clubPoolEnabled = it })
                }
                if (clubPoolEnabled) {
                    val maxBps = remoteConfig.tables.clubPoolMaxBps.coerceIn(0, 1000)
                    val pctOptions = listOf(250, 500, 750, 1000).filter { it <= maxBps }
                    val effectiveBb = (if (customBlindsExpanded) bigBlindText.toLongOrNull() ?: 0L else bigBlind).coerceAtLeast(1L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pctOptions.forEach { bps ->
                            val label = if (bps % 100 == 0) "${bps / 100}%" else "${bps / 100.0}%"
                            FilterChip(
                                selected = clubPoolBps == bps,
                                onClick = { dismissInput(); clubPoolBps = bps },
                                label = { Text(label) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(1, 2, 3, 5).forEach { mult ->
                            val capVal = effectiveBb * mult
                            FilterChip(
                                selected = clubPoolCapInput == capVal.toString(),
                                onClick = { dismissInput(); clubPoolCapInput = capVal.toString() },
                                label = { Text("${mult} BB") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = clubPoolCapInput,
                        onValueChange = { clubPoolCapInput = it.filter(Char::isDigit).take(6) },
                        label = { Text("Club Pool cap (chips)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("No Flop, No Drop", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = clubPoolNoFlop, onCheckedChange = { dismissInput(); clubPoolNoFlop = it })
                    }
                }
            }

            if (error != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0x33B22A30)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = error.orEmpty(),
                        color = Color(0xFFFFB4AB),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Button(
                onClick = {
                    dismissInput()
                    val resolvedSb = if (customBlindsExpanded) smallBlindText.toLongOrNull() ?: 0L else smallBlind
                    val resolvedBb = if (customBlindsExpanded) bigBlindText.toLongOrNull() ?: 0L else bigBlind
                    smallBlind = resolvedSb
                    bigBlind = resolvedBb
                    val minBuyin = minBuyinInput.toLongOrNull()
                    val maxBuyin = maxBuyinInput.toLongOrNull()
                    when {
                        resolvedSb <= 0L || resolvedBb < resolvedSb ->
                            error = "Enter valid Play Chips blinds (Big Blind must be \u2265 Small Blind)."
                        minBuyin == null || maxBuyin == null ->
                            error = "Enter valid numeric min and max buy-in chip amounts."
                        minBuyin < CLUB_MIN_BUYIN_FLOOR ->
                            error = "Min buy-in must be at least $CLUB_MIN_BUYIN_FLOOR virtual chips."
                        maxBuyin > CLUB_MAX_BUYIN_CEILING ->
                            error = "Max buy-in cannot exceed $CLUB_MAX_BUYIN_CEILING virtual chips."
                        minBuyin > maxBuyin ->
                            error = "Min buy-in cannot exceed max buy-in."
                        remoteConfig.tables.clubPoolEnabled && club.isAdminOrManager && clubPoolEnabled && (clubPoolCapInput.toLongOrNull() ?: 0L) <= 0L ->
                            error = "Club Pool cap must be greater than 0 chips."
                        else -> {
                            val autoName = customTableName.trim().ifEmpty { suggestedTableName }
                            val resolvedTbMs = if (actionClockMs != null) timebankInitialMs else 0L
                            val resolvedTbChips = if (resolvedTbMs > 0L) timebankMaxChips else 0
                            val resolvedPoolActive = remoteConfig.tables.clubPoolEnabled && club.isAdminOrManager && clubPoolEnabled
                            val resolvedPoolBps = if (resolvedPoolActive) clubPoolBps.coerceIn(0, remoteConfig.tables.clubPoolMaxBps) else 0
                            val resolvedPoolCap = if (resolvedPoolActive) (clubPoolCapInput.toLongOrNull() ?: 0L) else 0L
                            scope.launch {
                                launching = true
                                error = null
                                api.createClubTable(
                                    serverUrl = session.serverUrl,
                                    token = session.accessToken,
                                    clubId = club.clubId,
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
                                    clubPoolBps = resolvedPoolBps,
                                    clubPoolCapChips = resolvedPoolCap,
                                    clubPoolNoFlopNoDrop = clubPoolNoFlop,
                                ).onSuccess { created ->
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
                                    launching = false
                                    onCreated(created.tableId, autoName)
                                }.onFailure { err ->
                                    launching = false
                                    error = err.userFriendlyMessage("Unable to launch club table")
                                }
                            }
                        }
                    }
                },
                enabled = !launching,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
            ) {
                Text(
                    text = if (launching) "Launching..." else "Launch Club Table",
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
