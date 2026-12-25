package com.example.clubpoker.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.clubpoker.data.RemoteConfig
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.ServerPreset
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerSecondaryButton
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.pokerOutlinedTextFieldColors
import com.example.clubpoker.ui.theme.PokerColors

@Composable
internal fun SandboxQuickLoginCard(
    activeLabel: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    sandboxName: String,
    sandboxNameError: String?,
    onSandboxNameChanged: (String) -> Unit,
    anyAuthLoading: Boolean,
    sandboxLoading: Boolean,
    onSubmit: () -> Unit,
) {
    PokerSurfaceCard(
        accentBorder = false,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clickable(onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Sandbox Quick Login",
                        style = MaterialTheme.typography.titleSmall,
                        color = PokerColors.GoldBright,
                        fontWeight = FontWeight.SemiBold,
                    )
                    PokerStatusPill(text = "DEBUG", tone = PokerPillTone.GOLD)
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse Sandbox" else "Expand Sandbox",
                    tint = PokerColors.TextMuted,
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Sign in with any nickname (1–32 chars) on $activeLabel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                    OutlinedTextField(
                        value = sandboxName,
                        onValueChange = onSandboxNameChanged,
                        label = { Text("Player Nickname") },
                        placeholder = { Text("Enter your nickname") },
                        singleLine = true,
                        isError = sandboxNameError != null,
                        supportingText = sandboxNameError?.let { msg -> { Text(msg) } },
                        colors = pokerOutlinedTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_dev_name_input"),
                    )
                    val displayNameTrimmed = sandboxName.trim()
                    PokerSecondaryButton(
                        text = if (sandboxLoading) {
                            "Entering Sandbox…"
                        } else if (displayNameTrimmed.isNotEmpty()) {
                            "Enter Sandbox as $displayNameTrimmed"
                        } else {
                            "Enter Sandbox"
                        },
                        onClick = onSubmit,
                        enabled = !anyAuthLoading,
                        loading = sandboxLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_dev_signin_btn"),
                    )
                }
            }
        }
    }
}

@Composable
internal fun ServerEnvironmentCard(
    serverUrl: String,
    serverUrlError: String?,
    activePreset: ServerPreset?,
    activeLabel: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    anyAuthLoading: Boolean,
    onSelectPreset: (String) -> Unit,
    onServerUrlChanged: (String) -> Unit,
) {
    val showServerControls = expanded || serverUrlError != null
    PokerSurfaceCard(
        accentBorder = false,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clickable(onClick = onToggleExpanded),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Server",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.TextPrimary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PokerStatusPill(
                        text = activeLabel,
                        tone = if (activePreset == ServerPreset.FLY) PokerPillTone.DANGER else PokerPillTone.GOLD,
                    )
                    Icon(
                        imageVector = if (showServerControls) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showServerControls) "Collapse Server Picker" else "Expand Server Picker",
                        tint = PokerColors.TextMuted,
                    )
                }
            }

            AnimatedVisibility(visible = showServerControls) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ServerPresetButton(
                            label = ServerPreset.FLY_SANDBOX.label,
                            selected = activePreset == ServerPreset.FLY_SANDBOX,
                            enabled = !anyAuthLoading,
                            onClick = { onSelectPreset(ServerEnvironment.FLY_SANDBOX_URL) },
                            modifier = Modifier.weight(1f),
                        )
                        ServerPresetButton(
                            label = ServerPreset.FLY.label,
                            selected = activePreset == ServerPreset.FLY,
                            enabled = !anyAuthLoading,
                            onClick = { onSelectPreset(ServerEnvironment.FLY_URL) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ServerPresetButton(
                            label = ServerPreset.LOCAL.label,
                            selected = activePreset == ServerPreset.LOCAL,
                            enabled = !anyAuthLoading,
                            onClick = { onSelectPreset(ServerEnvironment.LOCAL_URL) },
                            modifier = Modifier.weight(1f),
                        )
                        ServerPresetButton(
                            label = ServerPreset.LAN.label,
                            selected = activePreset == ServerPreset.LAN,
                            enabled = !anyAuthLoading,
                            onClick = { onSelectPreset(ServerEnvironment.MAC_LAN_URL) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = onServerUrlChanged,
                        label = { Text("Server URL") },
                        singleLine = true,
                        isError = serverUrlError != null,
                        supportingText = serverUrlError?.let { msg -> { Text(msg) } },
                        colors = pokerOutlinedTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SandboxEnvironmentDialog(
    currentServerUrl: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedUrl by remember(currentServerUrl) { mutableStateOf(currentServerUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PokerColors.SheetBg,
        title = { Text("Switch Environment", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sandbox builds default to Fly Sandbox. Switch to Production only to debug live issues.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
                listOf(
                    Triple(ServerEnvironment.FLY_SANDBOX_URL, "Fly Sandbox (Default)", "QA & sandbox environment"),
                    Triple(ServerEnvironment.FLY_URL, "Fly Production", "Live production servers — use with care"),
                ).forEach { (url, title, desc) ->
                    val isSelected = ServerEnvironment.normalizeKey(selectedUrl) == ServerEnvironment.normalizeKey(url)
                    val isProd = url == ServerEnvironment.FLY_URL
                    Card(
                        onClick = { selectedUrl = url },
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
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedUrl) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
            ) {
                Text("Use Server", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PokerColors.TextMuted)
            }
        },
    )
}

@Composable
internal fun AgeGateConfirmationDialog(
    remoteConfig: RemoteConfig,
    gateState: AuthGateState,
    onOpenUrl: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = PokerColors.SheetBg,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = PokerColors.Gold) },
        title = { Text("18+ Age & Terms Confirmation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(remoteConfig.auth.ageGateCopy)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Terms of Service",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.Gold,
                        modifier = Modifier.clickable { onOpenUrl(remoteConfig.urls.termsUrl) },
                    )
                    Text("•", color = PokerColors.TextMuted)
                    Text(
                        text = "Privacy Policy",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.Gold,
                        modifier = Modifier.clickable { onOpenUrl(remoteConfig.urls.privacyUrl) },
                    )
                }
                if (gateState.ageDialogError != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0x33B22A30)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = gateState.ageDialogError.orEmpty(),
                            color = Color(0xFFFFB4AB),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !gateState.loading,
                modifier = Modifier.testTag("auth_age_confirm_btn"),
            ) {
                Text(if (gateState.loading) "Confirming..." else "I am 18 or older")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                enabled = !gateState.loading,
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun ServerPresetButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) PokerColors.BorderGold else PokerColors.BorderSubtle,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) Color(0xFF193C2E) else Color.Transparent,
            contentColor = if (selected) PokerColors.GoldBright else PokerColors.TextPrimary,
        ),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = PokerColors.Gold,
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
