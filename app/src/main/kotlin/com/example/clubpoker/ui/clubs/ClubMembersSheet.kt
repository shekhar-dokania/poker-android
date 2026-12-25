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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.ApiHttpException
import com.example.clubpoker.data.ClubMemberItem
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.ui.common.PokerAvatarBadge
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerSheetDragHandle
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.pokerOutlinedTextFieldColors
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubMembersSheet(
    api: PokerApiClient,
    session: UserSession,
    club: ClubSummary,
    embedded: Boolean = false,
    onPendingCountChanged: (Int) -> Unit = {},
    onOwnNicknameChanged: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var loading by remember { mutableStateOf(true) }
    var members by remember { mutableStateOf<List<ClubMemberItem>>(emptyList()) }
    var pendingRequests by remember { mutableStateOf<List<ClubMemberItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busyUserId by remember { mutableStateOf<Long?>(null) }
    var removeTarget by remember { mutableStateOf<ClubMemberItem?>(null) }
    var roleChangeTarget by remember { mutableStateOf<ClubMemberItem?>(null) }

    fun loadRoster() {
        scope.launch {
            loading = true
            errorMessage = null
            api.listClubMembers(session.serverUrl, session.accessToken, club.clubId)
                .onSuccess { res ->
                    members = res.members
                    pendingRequests = res.pendingRequests
                }
                .onFailure { err ->
                    errorMessage = err.userFriendlyMessage("Failed to load members")
                }
            loading = false
        }
    }

    LaunchedEffect(club.clubId) {
        loadRoster()
    }

    LaunchedEffect(pendingRequests.size) {
        onPendingCountChanged(pendingRequests.size)
    }

    val filteredQuery = searchQuery.trim()
    val filteredPending = remember(pendingRequests, filteredQuery) {
        if (filteredQuery.isEmpty()) pendingRequests
        else pendingRequests.filter { it.nickname.contains(filteredQuery, ignoreCase = true) }
    }
    val filteredMembers = remember(members, filteredQuery) {
        if (filteredQuery.isEmpty()) members
        else members.filter { it.nickname.contains(filteredQuery, ignoreCase = true) }
    }

    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (embedded) Modifier
                    else Modifier.imePadding().navigationBarsPadding(),
                )
                .padding(horizontal = if (embedded) 16.dp else 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!embedded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${club.name} — Members",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${members.size} active • ${pendingRequests.size} pending",
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                            color = PokerColors.TextMuted,
                        )
                    }
                    IconButton(
                        onClick = { loadRoster() },
                        enabled = !loading,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = PokerColors.Gold)
                    }
                }
            }

            if (members.size + pendingRequests.size > 5) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search members…") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = PokerColors.TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = PokerColors.TextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = pokerOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = PokerColors.ErrorTint,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (loading && members.isEmpty() && pendingRequests.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PokerColors.Gold)
                }
            } else {
                LazyColumn(
                    modifier = if (embedded) {
                        Modifier.fillMaxWidth().weight(1f)
                    } else {
                        Modifier.fillMaxWidth().heightIn(max = 460.dp)
                    },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (filteredPending.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Pending Join Requests",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.GoldBright,
                                )
                                PokerStatusPill(text = filteredPending.size.toString(), tone = PokerPillTone.GOLD)
                            }
                        }
                        items(filteredPending, key = { "pending_${it.userId}" }) { req ->
                            PokerSurfaceCard(
                                accentBorder = true,
                                cornerRadius = 14.dp,
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PokerAvatarBadge(
                                            avatarId = req.avatarId,
                                            displayName = req.nickname,
                                            size = 38.dp,
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = req.nickname,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = PokerColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            PokerStatusPill(text = "Pending", tone = PokerPillTone.INFO)
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    busyUserId = req.userId
                                                    api.approveClubRequest(session.serverUrl, session.accessToken, club.clubId, req.userId)
                                                        .onSuccess { loadRoster() }
                                                        .onFailure { errorMessage = it.userFriendlyMessage("Action failed") }
                                                    busyUserId = null
                                                }
                                            },
                                            enabled = busyUserId == null,
                                            colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 44.dp),
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp), tint = Color.White)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Approve", color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    busyUserId = req.userId
                                                    api.rejectClubRequest(session.serverUrl, session.accessToken, club.clubId, req.userId)
                                                        .onSuccess { loadRoster() }
                                                        .onFailure { errorMessage = it.userFriendlyMessage("Action failed") }
                                                    busyUserId = null
                                                }
                                            },
                                            enabled = busyUserId == null,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, PokerColors.CrimsonFold.copy(alpha = 0.65f)),
                                            contentPadding = PaddingValues(0.dp),
                                            modifier = Modifier
                                                .widthIn(min = 44.dp)
                                                .heightIn(min = 44.dp),
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Reject", modifier = Modifier.size(18.dp), tint = PokerColors.SignalPoor)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Active Members",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PokerColors.TextPrimary,
                            )
                            PokerStatusPill(text = filteredMembers.size.toString(), tone = PokerPillTone.NEUTRAL)
                        }
                    }

                    items(filteredMembers, key = { "member_${it.userId}" }) { member ->
                        val isSelf = member.userId == session.userId
                        val isTargetOwner = member.role.equals("Owner", ignoreCase = true)
                        val isTargetManager = member.role.equals("Manager", ignoreCase = true)
                        val canChangeRole = club.isOwner &&
                            !isSelf &&
                            !isTargetOwner
                        val canRemove = !isSelf &&
                            !isTargetOwner &&
                            (club.isOwner || (club.isManager && !isTargetManager))

                        PokerSurfaceCard(
                            accentBorder = isTargetOwner,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PokerAvatarBadge(
                                    avatarId = member.avatarId,
                                    displayName = member.nickname,
                                    size = 38.dp,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = member.nickname,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PokerColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PokerStatusPill(
                                            text = member.role,
                                            tone = when {
                                                isTargetOwner -> PokerPillTone.GOLD
                                                isTargetManager -> PokerPillTone.LIVE
                                                else -> PokerPillTone.NEUTRAL
                                            },
                                        )
                                        if (isSelf) {
                                            PokerStatusPill(text = "You", tone = PokerPillTone.INFO)
                                        }
                                    }
                                }

                                if (canChangeRole) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (isTargetManager) PokerColors.DeepBg else PokerColors.GoldSoft)
                                            .border(
                                                width = 1.dp,
                                                color = if (isTargetManager) PokerColors.BorderSubtle else PokerColors.BorderGold,
                                                shape = RoundedCornerShape(9.dp),
                                            )
                                            .clickable(enabled = busyUserId == null) {
                                                roleChangeTarget = member
                                            }
                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (isTargetManager) "Revoke Mgr" else "Make Mgr",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isTargetManager) PokerColors.TextMuted else PokerColors.GoldBright,
                                            maxLines = 1,
                                        )
                                    }
                                }

                                if (canRemove) {
                                    IconButton(
                                        onClick = { removeTarget = member },
                                        enabled = busyUserId == null,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.PersonRemove,
                                            contentDescription = "Remove member",
                                            tint = PokerColors.SignalPoor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (embedded) {
        content()
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = PokerColors.SheetBg,
            dragHandle = { PokerSheetDragHandle() },
        ) {
            content()
        }
    }

    val toRemove = removeTarget
    if (toRemove != null) {
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            containerColor = PokerColors.SurfaceDark,
            title = { Text("Remove ${toRemove.nickname}?") },
            text = {
                Text(
                    "Removing ${toRemove.nickname} will revoke their access to ${club.name} and stand them up from any active club table.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        removeTarget = null
                        scope.launch {
                            busyUserId = toRemove.userId
                            api.removeClubMember(session.serverUrl, session.accessToken, club.clubId, toRemove.userId)
                                .onSuccess { loadRoster() }
                                .onFailure { errorMessage = it.userFriendlyMessage("Action failed") }
                            busyUserId = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.CrimsonFold),
                ) {
                    Text("Remove", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    val roleTarget = roleChangeTarget
    if (roleTarget != null) {
        val currentlyManager = roleTarget.role.equals("Manager", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { roleChangeTarget = null },
            containerColor = PokerColors.SurfaceDark,
            title = {
                Text(if (currentlyManager) "Revoke Manager Role?" else "Appoint ${roleTarget.nickname} as Manager?")
            },
            text = {
                Text(
                    if (currentlyManager) {
                        "${roleTarget.nickname} will become a regular club member and will no longer manage tables, members, or ledger exports in ${club.name}."
                    } else {
                        "Managers can launch and moderate tables (using owner credits), approve or remove regular members, and view the club ledger. They cannot delete the club, appoint other managers, fund hosting credits, or close ledger cycles."
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        roleChangeTarget = null
                        scope.launch {
                            busyUserId = roleTarget.userId
                            val call = if (currentlyManager) {
                                api.revokeClubManager(session.serverUrl, session.accessToken, club.clubId, roleTarget.userId)
                            } else {
                                api.appointClubManager(session.serverUrl, session.accessToken, club.clubId, roleTarget.userId)
                            }
                            call
                                .onSuccess { loadRoster() }
                                .onFailure { errorMessage = it.userFriendlyMessage("Action failed") }
                            busyUserId = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (currentlyManager) PokerColors.CrimsonFold else PokerColors.EmeraldAction,
                    ),
                ) {
                    Text(
                        text = if (currentlyManager) "Revoke Manager" else "Make Manager",
                        color = Color.White,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { roleChangeTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}
