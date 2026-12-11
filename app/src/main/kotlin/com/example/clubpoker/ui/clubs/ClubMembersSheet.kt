package com.example.clubpoker.ui.clubs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
                    errorMessage = err.message ?: "Failed to load members"
                }
            loading = false
        }
    }

    LaunchedEffect(club.clubId) {
        loadRoster()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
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
                                            text = "User #${req.userId} • Pending approval",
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
                                                        .onFailure { errorMessage = it.message }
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
                                                        .onFailure { errorMessage = it.message }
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

                    item {
                        Text(
                            text = "Active Members (${members.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                        )
                    }

                    items(members, key = { "member_${it.userId}" }) { member ->
                        val isTargetOwner = member.role.equals("Owner", ignoreCase = true)
                        val isTargetManager = member.role.equals("Manager", ignoreCase = true)
                        val canRemove = member.userId != session.userId &&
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PokerAvatarBadge(
                                    avatarId = member.avatarId,
                                    displayName = member.nickname,
                                    size = 34.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = member.nickname,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PokerColors.TextPrimary,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (isTargetOwner) PokerColors.GoldSoft else PokerColors.SurfaceDark)
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = member.role,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isTargetOwner) PokerColors.Gold else PokerColors.TextMuted,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "User #${member.userId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PokerColors.TextMuted,
                                    )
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
                                .onFailure { errorMessage = it.message }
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
}
