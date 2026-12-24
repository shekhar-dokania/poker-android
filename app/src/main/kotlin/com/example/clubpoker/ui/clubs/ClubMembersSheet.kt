package com.example.clubpoker.ui.clubs

import com.example.clubpoker.data.userFriendlyMessage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.ApiHttpException
import com.example.clubpoker.data.ClubMemberItem
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.ui.common.PokerAvatarBadge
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
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busyUserId by remember { mutableStateOf<Long?>(null) }
    var removeTarget by remember { mutableStateOf<ClubMemberItem?>(null) }
    var roleChangeTarget by remember { mutableStateOf<ClubMemberItem?>(null) }
    var nicknameEditTarget by remember { mutableStateOf<ClubMemberItem?>(null) }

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

    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                        )
                        Text(
                            text = "${members.size} active • ${pendingRequests.size} pending",
                            style = MaterialTheme.typography.labelMedium,
                            color = PokerColors.TextMuted,
                        )
                    }
                    IconButton(onClick = { loadRoster() }, enabled = !loading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = PokerColors.Gold)
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = Color(0xFFFFB4AB),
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
                        Modifier.fillMaxWidth().heightIn(max = 440.dp)
                    },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (pendingRequests.isNotEmpty()) {
                        item {
                            Text(
                                text = "Pending Join Requests (${pendingRequests.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PokerColors.Gold,
                            )
                        }
                        items(pendingRequests, key = { "pending_${it.userId}" }) { req ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceElevated),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(12.dp)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.nickname,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PokerColors.TextPrimary,
                                        )
                                        Text(
                                            text = "Pending approval",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PokerColors.TextMuted,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp), tint = Color.White)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Approve", color = Color.White)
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
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Reject", modifier = Modifier.size(16.dp), tint = PokerColors.CrimsonFold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val selfMember = members.firstOrNull { it.userId == session.userId }
                        ?: ClubMemberItem(
                            userId = session.userId,
                            nickname = club.nickname.ifBlank { session.displayName.ifBlank { "Player" } },
                            role = club.role,
                            status = club.status,
                            avatarId = session.avatarId,
                            nicknameLocked = false,
                        )
                    val selfNickLocked = selfMember.nicknameLocked && !club.isOwner && !club.isManager
                    item(key = "self_nickname_card") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceElevated),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, PokerColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PokerAvatarBadge(
                                    avatarId = selfMember.avatarId ?: session.avatarId,
                                    displayName = selfMember.nickname,
                                    size = 38.dp,
                                    borderColor = PokerColors.Gold,
                                    borderWidth = 1.5.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Your Club Nickname",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PokerColors.TextMuted,
                                    )
                                    Text(
                                        text = selfMember.nickname,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PokerColors.TextPrimary,
                                    )
                                    Text(
                                        text = if (selfNickLocked) {
                                            "Locked by club admin"
                                        } else {
                                            "Shown at tables & leaderboards in ${club.name}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selfNickLocked) PokerColors.TextMuted else PokerColors.Gold.copy(alpha = 0.85f),
                                        fontSize = 10.sp,
                                    )
                                }
                                if (selfNickLocked) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(PokerColors.SurfaceDark)
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Locked",
                                            tint = PokerColors.TextMuted,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = "Locked",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PokerColors.TextMuted,
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(PokerColors.GoldSoft)
                                            .border(1.dp, PokerColors.Gold.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                            .clickable(enabled = busyUserId == null) {
                                                nicknameEditTarget = selfMember
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "Edit",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PokerColors.Gold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Active Members (${members.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                        )
                    }

                    items(members, key = { "member_${it.userId}" }) { member ->
                        val isSelf = member.userId == session.userId
                        val isTargetOwner = member.role.equals("Owner", ignoreCase = true)
                        val isTargetManager = member.role.equals("Manager", ignoreCase = true)
                        val canEditNickname = (isSelf && (!member.nicknameLocked || club.isOwner || club.isManager)) ||
                            (!isSelf && !isTargetOwner && (club.isOwner || (club.isManager && !isTargetManager)))
                        val canChangeRole = club.isOwner &&
                            !isSelf &&
                            !isTargetOwner
                        val canRemove = !isSelf &&
                            !isTargetOwner &&
                            (club.isOwner || (club.isManager && !isTargetManager))

                        Card(
                            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceElevated),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PokerAvatarBadge(
                                    avatarId = member.avatarId,
                                    displayName = member.nickname,
                                    size = 34.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = member.nickname,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PokerColors.TextPrimary,
                                        )
                                        if (isSelf) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(PokerColors.Gold.copy(alpha = 0.16f))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                            ) {
                                                Text(
                                                    text = "You",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    color = PokerColors.Gold,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    when {
                                                        isTargetOwner -> PokerColors.GoldSoft
                                                        isTargetManager -> Color(0x331D8A5E)
                                                        else -> PokerColors.SurfaceDark
                                                    },
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = member.role,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    isTargetOwner -> PokerColors.Gold
                                                    isTargetManager -> PokerColors.SignalGood
                                                    else -> PokerColors.TextMuted
                                                },
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }

                                if (canEditNickname) {
                                    IconButton(
                                        onClick = { nicknameEditTarget = member },
                                        enabled = busyUserId == null,
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Edit club nickname",
                                            tint = PokerColors.Gold,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                if (canChangeRole) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isTargetManager) Color(0xFF1E2D26) else PokerColors.GoldSoft)
                                            .border(
                                                width = 1.dp,
                                                color = if (isTargetManager) PokerColors.TextMuted.copy(alpha = 0.35f) else PokerColors.Gold.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            .clickable(enabled = busyUserId == null) {
                                                roleChangeTarget = member
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = if (isTargetManager) "Revoke Mgr" else "Make Mgr",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isTargetManager) PokerColors.TextMuted else PokerColors.Gold,
                                        )
                                    }
                                }

                                if (canRemove) {
                                    IconButton(
                                        onClick = { removeTarget = member },
                                        enabled = busyUserId == null,
                                    ) {
                                        Icon(
                                            Icons.Default.PersonRemove,
                                            contentDescription = "Remove member",
                                            tint = PokerColors.CrimsonFold,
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
            containerColor = PokerColors.SurfaceDark,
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

    val editTarget = nicknameEditTarget
    if (editTarget != null) {
        EditClubNicknameDialog(
            api = api,
            session = session,
            club = club,
            target = editTarget,
            onDismiss = { nicknameEditTarget = null },
            onSaved = { updatedNick ->
                nicknameEditTarget = null
                if (editTarget.userId == session.userId) {
                    onOwnNicknameChanged(updatedNick)
                }
                loadRoster()
            },
        )
    }
}

@Composable
private fun EditClubNicknameDialog(
    api: PokerApiClient,
    session: UserSession,
    club: ClubSummary,
    target: ClubMemberItem,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isSelf = target.userId == session.userId
    var input by remember(target.userId, target.nickname) { mutableStateOf(target.nickname.take(24)) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    val trimmed = input.trim()
    val isValid = trimmed.length in 2..24

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = PokerColors.SurfaceDark,
        title = {
            Text(
                text = if (isSelf) "Edit Club Nickname" else "Rename ${target.nickname}",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Shown at tables & leaderboards in ${club.name}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { next ->
                        if (next.length <= 24) {
                            input = next
                            errorMsg = null
                            suggestions = emptyList()
                        }
                    },
                    enabled = !saving,
                    singleLine = true,
                    label = { Text("Club Nickname") },
                    supportingText = {
                        Text(
                            text = if (trimmed.length < 2) {
                                "Enter 2 to 24 characters"
                            } else {
                                "${trimmed.length}/24 • Unique in ${club.name}"
                            },
                            color = if (trimmed.length < 2) Color(0xFFFF8A80) else PokerColors.TextMuted,
                        )
                    },
                    isError = trimmed.length < 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PokerColors.Gold,
                        unfocusedBorderColor = PokerColors.TextMuted.copy(alpha = 0.4f),
                        focusedLabelColor = PokerColors.Gold,
                        unfocusedLabelColor = PokerColors.TextMuted,
                        focusedTextColor = PokerColors.TextPrimary,
                        unfocusedTextColor = PokerColors.TextPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isSelf && session.displayName.isNotBlank() && !session.displayName.equals(trimmed, ignoreCase = true)) {
                    TextButton(
                        enabled = !saving,
                        onClick = {
                            input = session.displayName.take(24)
                            errorMsg = null
                            suggestions = emptyList()
                        },
                    ) {
                        Text(
                            text = "Use global name (${session.displayName})",
                            color = PokerColors.Gold,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                if (suggestions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Try:",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.TextMuted,
                        )
                        suggestions.take(3).forEach { suggestion ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(PokerColors.Gold.copy(alpha = 0.14f))
                                    .border(1.dp, PokerColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                    .clickable(enabled = !saving) {
                                        input = suggestion.take(24)
                                        errorMsg = null
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PokerColors.Gold,
                                )
                            }
                        }
                    }
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = Color(0xFFFF8A80),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && isValid,
                onClick = {
                    scope.launch {
                        saving = true
                        errorMsg = null
                        api.updateClubNickname(
                            serverUrl = session.serverUrl,
                            token = session.accessToken,
                            clubId = club.clubId,
                            targetUserId = target.userId,
                            nickname = trimmed,
                        )
                            .onSuccess { res -> onSaved(res.nickname) }
                            .onFailure { err ->
                                errorMsg = err.userFriendlyMessage("Failed to update club nickname")
                                if (err is ApiHttpException && err.suggestions.isNotEmpty()) {
                                    suggestions = err.suggestions
                                }
                            }
                        saving = false
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF1A1304),
                    )
                } else {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) {
                Text("Cancel", color = PokerColors.TextMuted)
            }
        },
    )
}
