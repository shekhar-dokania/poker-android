package com.example.clubpoker.ui.notifications

import com.example.clubpoker.data.userFriendlyMessage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.NotificationItem
import com.example.clubpoker.data.NotificationPreferences
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch

@Composable
fun NotificationBellButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        IconButton(onClick = onClick) {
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
                    .padding(horizontal = 4.dp),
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showingPrefs by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var notifications by remember { mutableStateOf<List<NotificationItem>>(emptyList()) }
    var prefs by remember { mutableStateOf(NotificationPreferences()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadAll() {
        scope.launch {
            loading = true
            errorMessage = null
            api.listNotifications(session.serverUrl, session.accessToken)
                .onSuccess { res ->
                    notifications = res.notifications
                    onUnreadCountChanged(res.unreadCount)
                }
                .onFailure { errorMessage = it.userFriendlyMessage("Failed to load notifications") }
            api.getNotificationPreferences(session.serverUrl, session.accessToken)
                .onSuccess { prefs = it }
            loading = false
        }
    }

    LaunchedEffect(session.userId, session.serverUrl) {
        loadAll()
    }

    fun updatePrefs(next: NotificationPreferences) {
        prefs = next
        scope.launch {
            api.updateNotificationPreferences(session.serverUrl, session.accessToken, next)
                .onSuccess { prefs = it }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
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
                    modifier = Modifier.weight(1f),
                )
                if (!showingPrefs && notifications.any { !it.isRead }) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                api.markNotificationsRead(session.serverUrl, session.accessToken, all = true)
                                    .onSuccess { unread ->
                                        notifications = notifications.map { it.copy(isRead = true) }
                                        onUnreadCountChanged(unread)
                                    }
                            }
                        },
                    ) {
                        Text("Mark all read", color = PokerColors.Gold, fontWeight = FontWeight.SemiBold)
                    }
                }
                IconButton(onClick = { showingPrefs = !showingPrefs }) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = if (showingPrefs) "Back to feed" else "Notification settings",
                        tint = if (showingPrefs) PokerColors.Gold else PokerColors.TextMuted,
                    )
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = Color(0xFFFFB4AB),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (showingPrefs) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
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
                        title = "Ledger Settlements",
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
                        HorizontalDivider(color = PokerColors.SurfaceElevated)
                        Text(
                            text = "Mute Specific Clubs",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.Gold,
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
                    CircularProgressIndicator(color = PokerColors.Gold)
                }
            } else if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No notifications yet.",
                        color = PokerColors.TextMuted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(notifications, key = { it.notificationId }) { item ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.isRead) PokerColors.SurfaceElevated.copy(alpha = 0.72f) else Color(0xFF153429),
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = if (item.isRead) Color.Transparent else PokerColors.Gold.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    if (!item.isRead) {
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
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = iconForNotificationKind(item.kind),
                                    contentDescription = null,
                                    tint = PokerColors.Gold,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PokerColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = formatRelativeSecs(item.createdAtSecs),
                                            fontSize = 11.sp,
                                            color = PokerColors.TextMuted,
                                        )
                                        if (!item.isRead) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(PokerColors.Gold),
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PokerColors.TextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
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
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.SurfaceElevated)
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

private fun iconForNotificationKind(kind: String): ImageVector = when (kind) {
    "CLUB_TABLE_STARTED", "TABLE_RESUMED", "TABLE_RECOVERED" -> Icons.Default.Casino
    "CLUB_JOIN_REQUEST", "CLUB_JOIN_DECISION", "TABLE_BUYIN_REQUEST", "TABLE_BUYIN_DECISION" -> Icons.Default.GroupAdd
    "CLUB_ROLE_CHANGED" -> Icons.Default.ManageAccounts
    "CLUB_LEDGER_CLOSED" -> Icons.AutoMirrored.Filled.ReceiptLong
    "LOW_HOSTING_CREDITS", "CLUB_MEMBER_REMOVED", "TABLE_PLAYER_KICKED" -> Icons.Default.Warning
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
