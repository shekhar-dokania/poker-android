package com.example.clubpoker.ui.notifications

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.clubpoker.data.ApiHttpException
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.DirectorActionRequest
import com.example.clubpoker.data.NotificationItem
import com.example.clubpoker.data.NotificationPreferences
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.TournamentDirectorAction
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.notifications.ClubPokerPushManager
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.ScreenDataCacheStore
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerSheetDragHandle
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.TopBannerTone
import com.example.clubpoker.ui.common.TopMessageBanner
import com.example.clubpoker.ui.common.pokerFilterChipBorder
import com.example.clubpoker.ui.common.pokerFilterChipColors
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch

private enum class NotificationTrayFilter(val label: String) {
    ALL("All"),
    ACTION_NEEDED("Action Needed"),
    UNREAD("Unread"),
}

@Composable
fun NotificationBellButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag("lobby_notif_bell"),
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = "Notifications",
                tint = PokerColors.Gold,
            )
        }
        if (unreadCount > 0) {
            val label = if (unreadCount > 9) "9+" else unreadCount.toString()
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = 4.dp)
                    .heightIn(min = 17.dp)
                    .widthIn(min = 17.dp)
                    .clip(CircleShape)
                    .background(PokerColors.CrimsonFold)
                    .border(1.dp, PokerColors.Gold, CircleShape)
                    .padding(horizontal = 4.dp)
                    .testTag("lobby_notif_badge"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    api: PokerApiClient,
    session: UserSession,
    clubs: List<ClubSummary>,
    onUnreadCountChanged: (Int) -> Unit,
    onOpenNotification: (NotificationItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showingPrefs by remember { mutableStateOf(false) }
    var pushEnabled by remember { mutableStateOf(arePushNotificationsEnabled(context)) }
    val cachedNotifications = remember(session.userId, session.serverUrl) {
        ScreenDataCache.getNotifications(session.serverUrl, session.userId)
    }
    var loading by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedNotifications == null)
    }
    var notifications by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedNotifications?.items.orEmpty())
    }
    var selectedFilter by remember { mutableStateOf(NotificationTrayFilter.ALL) }
    var busyNotificationIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var prefs by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedNotifications?.prefs ?: NotificationPreferences())
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun saveNotificationsCache(
        items: List<NotificationItem> = notifications,
        currentPrefs: NotificationPreferences = prefs,
    ) {
        ScreenDataCache.putNotifications(
            serverUrl = session.serverUrl,
            userId = session.userId,
            snapshot = ScreenDataCacheStore.NotificationsSnapshot(
                items = items,
                prefs = currentPrefs,
            ),
        )
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowEnabled = arePushNotificationsEnabled(context)
                if (nowEnabled && !pushEnabled) {
                    ClubPokerPushManager.syncCurrentToken(context, api)
                }
                pushEnabled = nowEnabled
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun loadAll() {
        scope.launch {
            loading = true
            errorMessage = null
            api.listNotifications(session.serverUrl, session.accessToken)
                .onSuccess { res ->
                    notifications = res.notifications
                    saveNotificationsCache(items = res.notifications)
                    onUnreadCountChanged(res.unreadCount)
                }
                .onFailure { errorMessage = it.userFriendlyMessage("Failed to load notifications") }
            api.getNotificationPreferences(session.serverUrl, session.accessToken)
                .onSuccess {
                    prefs = it
                    saveNotificationsCache(currentPrefs = it)
                }
            loading = false
        }
    }

    LaunchedEffect(session.userId, session.serverUrl) {
        loadAll()
    }

    fun updatePrefs(next: NotificationPreferences) {
        prefs = next
        saveNotificationsCache(currentPrefs = next)
        scope.launch {
            api.updateNotificationPreferences(session.serverUrl, session.accessToken, next)
                .onSuccess {
                    prefs = it
                    saveNotificationsCache(currentPrefs = it)
                }
        }
    }

    fun handleInlineDecision(item: NotificationItem, approve: Boolean) {
        if (item.notificationId in busyNotificationIds) return
        val applicantId = item.applicantUserId ?: return
        val clubId = item.clubId ?: return
        busyNotificationIds = busyNotificationIds + item.notificationId
        errorMessage = null
        statusMessage = null
        scope.launch {
            val result: Result<Unit> = when (item.kind) {
                "CLUB_JOIN_REQUEST" -> {
                    if (approve) {
                        api.approveClubRequest(session.serverUrl, session.accessToken, clubId, applicantId)
                    } else {
                        api.rejectClubRequest(session.serverUrl, session.accessToken, clubId, applicantId)
                    }
                }
                "TOURNAMENT_ENTRY_REQUEST" -> {
                    val tid = item.tournamentId
                    if (tid == null || tid <= 0L) {
                        Result.failure(IllegalStateException("Missing tournament ID for this request."))
                    } else {
                        api.executeTournamentDirectorAction(
                            serverUrl = session.serverUrl,
                            token = session.accessToken,
                            clubId = clubId,
                            tournamentId = tid,
                            request = DirectorActionRequest(
                                action = if (approve) {
                                    TournamentDirectorAction.APPROVE_ENTRY
                                } else {
                                    TournamentDirectorAction.REJECT_ENTRY
                                },
                                targetUserId = applicantId,
                            ),
                        ).map { Unit }
                    }
                }
                else -> Result.failure(IllegalStateException("Unsupported action"))
            }
            result
                .onSuccess {
                    val label = if (approve) "Approved" else "Rejected"
                    val nowSecs = System.currentTimeMillis() / 1000L
                    notifications = notifications.map { row ->
                        if (row.notificationId == item.notificationId) {
                            row.copy(
                                isRead = true,
                                resolvedAtSecs = nowSecs,
                                resolutionLabel = label,
                            )
                        } else {
                            row
                        }
                    }
                    saveNotificationsCache()
                    statusMessage = "Request $label."
                    api.markNotificationsRead(
                        session.serverUrl,
                        session.accessToken,
                        notificationIds = listOf(item.notificationId),
                    ).onSuccess { unread ->
                        onUnreadCountChanged(unread)
                    }.onFailure {
                        onUnreadCountChanged(notifications.count { !it.isRead })
                    }
                }
                .onFailure { err ->
                    if (err is ApiHttpException && err.statusCode == 409) {
                        errorMessage = err.userFriendlyMessage("This request was already handled.")
                        api.listNotifications(session.serverUrl, session.accessToken)
                            .onSuccess { res ->
                                notifications = res.notifications
                                saveNotificationsCache(items = res.notifications)
                                onUnreadCountChanged(res.unreadCount)
                            }
                    } else {
                        errorMessage = err.userFriendlyMessage("Unable to process request.")
                    }
                }
            busyNotificationIds = busyNotificationIds - item.notificationId
        }
    }

    val actionNeededCount = remember(notifications) {
        notifications.count { it.isUnresolvedAction }
    }
    val unreadCount = remember(notifications) {
        notifications.count { !it.isRead }
    }
    val filteredNotifications = remember(notifications, selectedFilter) {
        when (selectedFilter) {
            NotificationTrayFilter.ALL -> notifications
            NotificationTrayFilter.ACTION_NEEDED -> notifications.filter { it.isUnresolvedAction }
            NotificationTrayFilter.UNREAD -> notifications.filter { !it.isRead }
        }
    }
    val pinnedActionItems = remember(filteredNotifications, selectedFilter) {
        if (selectedFilter == NotificationTrayFilter.ALL || selectedFilter == NotificationTrayFilter.ACTION_NEEDED) {
            filteredNotifications.filter { it.isUnresolvedAction }
        } else {
            emptyList()
        }
    }
    val recentItems = remember(filteredNotifications, pinnedActionItems) {
        val pinnedIds = pinnedActionItems.map { it.notificationId }.toSet()
        filteredNotifications.filterNot { it.notificationId in pinnedIds }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (showingPrefs) "Notification Settings" else "Notifications",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!showingPrefs && notifications.any { !it.isRead && !it.isUnresolvedAction }) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                api.markFyiNotificationsRead(session.serverUrl, session.accessToken)
                                    .onSuccess { unread ->
                                        notifications = notifications.map { row ->
                                            if (row.isUnresolvedAction) row else row.copy(isRead = true)
                                        }
                                        saveNotificationsCache()
                                        onUnreadCountChanged(unread)
                                    }
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("notif_mark_all_read_btn"),
                    ) {
                        Text("Mark all read", color = PokerColors.Gold, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                IconButton(
                    onClick = { showingPrefs = !showingPrefs },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = if (showingPrefs) "Back to feed" else "Notification settings",
                        tint = if (showingPrefs) PokerColors.Gold else PokerColors.TextMuted,
                    )
                }
            }

            if (!showingPrefs && notifications.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NotificationTrayFilter.entries.forEach { filter ->
                        val badge = when (filter) {
                            NotificationTrayFilter.ALL -> null
                            NotificationTrayFilter.ACTION_NEEDED -> actionNeededCount.takeIf { it > 0 }
                            NotificationTrayFilter.UNREAD -> unreadCount.takeIf { it > 0 }
                        }
                        val label = if (badge != null) "${filter.label} ($badge)" else filter.label
                        val chipTag = when (filter) {
                            NotificationTrayFilter.ALL -> "notif_chip_all"
                            NotificationTrayFilter.ACTION_NEEDED -> "notif_chip_action"
                            NotificationTrayFilter.UNREAD -> "notif_chip_unread"
                        }
                        val isSelected = selectedFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier.testTag(chipTag),
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(isSelected),
                        )
                    }
                }
            }

            PokerHairlineDivider(color = PokerColors.BorderSubtle)

            TopMessageBanner(
                message = statusMessage,
                tone = TopBannerTone.SUCCESS,
                onDismiss = { statusMessage = null },
            )
            TopMessageBanner(
                message = errorMessage,
                tone = TopBannerTone.ERROR,
                onDismiss = { errorMessage = null },
            )

            if (showingPrefs) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PushPermissionStatusCard(
                        enabled = pushEnabled,
                        onManageSettings = { openAppNotificationSettings(context) },
                    )
                    PrefToggleRow(
                        title = "New Club Games",
                        subtitle = "Alert when a club table starts",
                        checked = prefs.clubTableStarted,
                        onCheckedChange = { updatePrefs(prefs.copy(clubTableStarted = it)) },
                    )
                    PrefToggleRow(
                        title = "Club Join Requests",
                        subtitle = "Alert Owners & Managers when players ask to join",
                        checked = prefs.clubJoinRequests,
                        onCheckedChange = { updatePrefs(prefs.copy(clubJoinRequests = it)) },
                    )
                    PrefToggleRow(
                        title = "Membership & Role Updates",
                        subtitle = "Approvals, Manager promotions, or removals",
                        checked = prefs.membershipUpdates,
                        onCheckedChange = { updatePrefs(prefs.copy(membershipUpdates = it)) },
                    )
                    PrefToggleRow(
                        title = "Ledger Summaries",
                        subtitle = "Alert when a club ledger cycle closes",
                        checked = prefs.ledgerUpdates,
                        onCheckedChange = { updatePrefs(prefs.copy(ledgerUpdates = it)) },
                    )
                    PrefToggleRow(
                        title = "Table & Credit Alerts",
                        subtitle = "Table removals and low hosting credits",
                        checked = prefs.tableAlerts,
                        onCheckedChange = { updatePrefs(prefs.copy(tableAlerts = it)) },
                    )

                    if (clubs.isNotEmpty()) {
                        PokerHairlineDivider(color = PokerColors.BorderSubtle)
                        Text(
                            text = "Mute Specific Clubs",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.GoldBright,
                        )
                        clubs.forEach { c ->
                            val isMuted = c.clubId in prefs.mutedClubIds
                            PrefToggleRow(
                                title = "Mute ${c.name}",
                                subtitle = "Silence game & join alerts for this club",
                                checked = isMuted,
                                onCheckedChange = { mute ->
                                    val nextMuted = if (mute) {
                                        (prefs.mutedClubIds + c.clubId).distinct()
                                    } else {
                                        prefs.mutedClubIds.filterNot { it == c.clubId }
                                    }
                                    updatePrefs(prefs.copy(mutedClubIds = nextMuted))
                                },
                            )
                        }
                    }
                }
            } else if (loading && notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DelayedLoadingSpinner(visible = true)
                }
            } else if (filteredNotifications.isEmpty()) {
                PokerSurfaceCard(
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(PokerColors.Gold.copy(alpha = 0.14f))
                                .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (selectedFilter == NotificationTrayFilter.ALL) {
                                    Icons.Default.Notifications
                                } else {
                                    Icons.Default.NotificationsActive
                                },
                                contentDescription = null,
                                tint = PokerColors.Gold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Text(
                            text = when (selectedFilter) {
                                NotificationTrayFilter.ALL -> "No notifications yet."
                                NotificationTrayFilter.ACTION_NEEDED -> "No pending actions right now."
                                NotificationTrayFilter.UNREAD -> "You're all caught up!"
                            },
                            color = PokerColors.TextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = when (selectedFilter) {
                                NotificationTrayFilter.ALL -> "Game invites, club requests, and ledger summaries will appear here."
                                NotificationTrayFilter.ACTION_NEEDED -> "Requests awaiting your approval will be pinned at the top."
                                NotificationTrayFilter.UNREAD -> "Check back anytime for new club and table activity."
                            },
                            color = PokerColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (pinnedActionItems.isNotEmpty()) {
                        item(key = "section_action_needed") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                            ) {
                                Text(
                                    text = "ACTION NEEDED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PokerColors.GoldBright,
                                    letterSpacing = 0.8.sp,
                                )
                                PokerStatusPill(
                                    text = pinnedActionItems.size.toString(),
                                    tone = PokerPillTone.GOLD,
                                )
                            }
                        }
                        items(pinnedActionItems, key = { "action_${it.notificationId}" }) { item ->
                            NotificationRowCard(
                                item = item,
                                isActionPinned = true,
                                isBusy = item.notificationId in busyNotificationIds,
                                onOpen = {
                                    if (!item.isRead) {
                                        notifications = notifications.map { row ->
                                            if (row.notificationId == item.notificationId) row.copy(isRead = true) else row
                                        }
                                        saveNotificationsCache()
                                        scope.launch {
                                            api.markNotificationsRead(
                                                session.serverUrl,
                                                session.accessToken,
                                                notificationIds = listOf(item.notificationId),
                                            ).onSuccess { unread -> onUnreadCountChanged(unread) }
                                        }
                                    }
                                    onOpenNotification(item)
                                },
                                onApprove = { handleInlineDecision(item, approve = true) },
                                onReject = { handleInlineDecision(item, approve = false) },
                            )
                        }
                    }

                    if (recentItems.isNotEmpty()) {
                        item(key = "section_recent_updates") {
                            Text(
                                text = "RECENT UPDATES",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PokerColors.TextMuted,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(top = if (pinnedActionItems.isNotEmpty()) 6.dp else 2.dp, bottom = 2.dp),
                            )
                        }
                        items(recentItems, key = { "recent_${it.notificationId}" }) { item ->
                            NotificationRowCard(
                                item = item,
                                isActionPinned = false,
                                isBusy = item.notificationId in busyNotificationIds,
                                onOpen = {
                                    if (!item.isRead) {
                                        notifications = notifications.map { row ->
                                            if (row.notificationId == item.notificationId) row.copy(isRead = true) else row
                                        }
                                        saveNotificationsCache()
                                        scope.launch {
                                            api.markNotificationsRead(
                                                session.serverUrl,
                                                session.accessToken,
                                                notificationIds = listOf(item.notificationId),
                                            ).onSuccess { unread -> onUnreadCountChanged(unread) }
                                        }
                                    }
                                    onOpenNotification(item)
                                },
                                onApprove = { handleInlineDecision(item, approve = true) },
                                onReject = { handleInlineDecision(item, approve = false) },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun NotificationRowCard(
    item: NotificationItem,
    isActionPinned: Boolean,
    isBusy: Boolean,
    onOpen: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val supportsInlineDecision = item.isUnresolvedAction &&
        item.clubId != null &&
        item.clubId > 0L &&
        item.applicantUserId != null &&
        item.applicantUserId > 0L &&
        (
            item.kind == "CLUB_JOIN_REQUEST" ||
                (item.kind == "TOURNAMENT_ENTRY_REQUEST" && item.tournamentId != null && item.tournamentId > 0L)
            )
    val bgColor = when {
        isActionPinned -> Color(0xFF211C0D)
        !item.isRead -> Color(0xFF132D24)
        else -> PokerColors.CardGradientBottom
    }
    val borderColor = when {
        isActionPinned -> PokerColors.BorderGold
        !item.isRead -> PokerColors.BorderEmerald
        else -> PokerColors.BorderSubtle
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bgColor),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .border(
                width = if (isActionPinned) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActionPinned) PokerColors.Gold.copy(alpha = 0.16f)
                            else PokerColors.SurfaceElevated,
                        )
                        .border(
                            1.dp,
                            if (isActionPinned) PokerColors.BorderGold else PokerColors.BorderSubtle,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = iconForNotificationKind(item.kind),
                        contentDescription = null,
                        tint = if (isActionPinned) PokerColors.SignalFair else PokerColors.Gold,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold,
                            color = PokerColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatRelativeSecs(item.createdAtSecs),
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = if (!item.isRead) PokerColors.TextPrimary.copy(alpha = 0.78f) else PokerColors.TextMuted,
                        )
                        if (!item.isRead) {
                            val dotColor = if (isActionPinned) PokerColors.SignalFair else PokerColors.GoldBright
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                        }
                    }
                    Text(
                        text = item.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!item.resolutionLabel.isNullOrBlank()) {
                        PokerStatusPill(
                            text = item.resolutionLabel,
                            tone = if (item.resolutionLabel.equals("Approved", ignoreCase = true)) {
                                PokerPillTone.LIVE
                            } else {
                                PokerPillTone.NEUTRAL
                            },
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            if (supportsInlineDecision) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 44.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.EmeraldAction,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp),
                            )
                        } else {
                            Text("Approve", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, PokerColors.CrimsonFold.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp),
                    ) {
                        Text(
                            "Reject",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.ErrorTint,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PushPermissionStatusCard(
    enabled: Boolean,
    onManageSettings: () -> Unit,
) {
    val accent = if (enabled) PokerColors.SignalGood else PokerColors.Gold
    val container = if (enabled) PokerColors.EmeraldAction.copy(alpha = 0.16f) else Color(0xFF211C0D)
    Card(
        colors = CardDefaults.cardColors(containerColor = container),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (enabled) PokerColors.BorderEmerald else PokerColors.BorderGold),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notif_push_status_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (enabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Device Push Notifications",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PokerColors.TextPrimary,
                        )
                        PokerStatusPill(
                            text = if (enabled) "On" else "Off",
                            tone = if (enabled) PokerPillTone.LIVE else PokerPillTone.GOLD,
                        )
                    }
                    Text(
                        text = if (enabled) {
                            "System notifications are enabled for game, club, and ledger alerts."
                        } else {
                            "System notifications are disabled. Turn them on in Android Settings for live alerts."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                }
            }
            OutlinedButton(
                onClick = onManageSettings,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .testTag("notif_manage_settings_btn"),
            ) {
                Text(
                    text = "Manage in Settings",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
        }
    }
}

private fun arePushNotificationsEnabled(context: Context): Boolean {
    val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    val postPermissionGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    return systemEnabled && postPermissionGranted
}

private fun openAppNotificationSettings(context: Context) {
    val primaryIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }
    runCatching { context.startActivity(primaryIntent) }
        .onFailure {
            val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            runCatching { context.startActivity(fallbackIntent) }
        }
}

@Composable
private fun PrefToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PokerColors.CardGradientBottom)
            .border(1.dp, PokerColors.BorderSubtle, RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = PokerColors.TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF1A1304),
                checkedTrackColor = PokerColors.Gold,
            ),
        )
    }
}

private fun iconForNotificationKind(kind: String): ImageVector = when {
    kind.startsWith("TOURNAMENT_") -> Icons.Default.EmojiEvents
    kind == "CLUB_TABLE_STARTED" || kind == "TABLE_RESUMED" || kind == "TABLE_RECOVERED" ||
        kind == "YOUR_TURN" || kind == "CLUB_GAME_SCHEDULED" || kind == "CLUB_GAME_REMINDER" -> Icons.Default.Casino
    kind == "CLUB_JOIN_REQUEST" || kind == "CLUB_JOIN_DECISION" ||
        kind == "TABLE_BUYIN_REQUEST" || kind == "TABLE_BUYIN_DECISION" -> Icons.Default.GroupAdd
    kind == "CLUB_ROLE_CHANGED" -> Icons.Default.ManageAccounts
    kind == "CLUB_LEDGER_CLOSED" -> Icons.AutoMirrored.Filled.ReceiptLong
    kind == "LOW_HOSTING_CREDITS" || kind == "CLUB_MEMBER_REMOVED" || kind == "TABLE_PLAYER_KICKED" -> Icons.Default.Warning
    else -> Icons.Default.Notifications
}

internal fun formatRelativeSecs(createdAtSecs: Long, nowSecs: Long = System.currentTimeMillis() / 1000L): String {
    if (createdAtSecs <= 0L) return ""
    val diff = (nowSecs - createdAtSecs).coerceAtLeast(0L)
    return when {
        diff < 60L -> "now"
        diff < 3600L -> "${diff / 60L}m"
        diff < 86_400L -> "${diff / 3600L}h"
        else -> "${diff / 86_400L}d"
    }
}
