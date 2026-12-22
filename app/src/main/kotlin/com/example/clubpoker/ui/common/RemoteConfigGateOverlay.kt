package com.example.clubpoker.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.clubpoker.data.AppGateState
import com.example.clubpoker.ui.theme.PokerColors

@Composable
fun RemoteConfigGateOverlay(
    gate: AppGateState,
    onDismissSoftUpdate: (Int) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    when (gate) {
        AppGateState.None -> Unit
        is AppGateState.SoftUpdate -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(12.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = gate.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onDismissSoftUpdate(gate.recommendedBuild) }) {
                        Text("Later", color = PokerColors.TextMuted)
                    }
                    Button(
                        onClick = { runCatching { uriHandler.openUri(gate.storeUrl) } },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.Gold,
                            contentColor = Color(0xFF1A1405),
                        ),
                    ) {
                        Text("Update", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        is AppGateState.ForceUpdate -> {
            BlockingGateDialog(
                isMaintenance = false,
                title = gate.title,
                message = gate.message,
                primaryLabel = "Update Now",
                onPrimaryClick = { runCatching { uriHandler.openUri(gate.storeUrl) } },
                supportUrl = gate.supportUrl,
                onSupportClick = { runCatching { uriHandler.openUri(gate.supportUrl) } },
            )
        }
        is AppGateState.Maintenance -> {
            BlockingGateDialog(
                isMaintenance = true,
                title = gate.title,
                message = gate.message,
                primaryLabel = null,
                onPrimaryClick = {},
                supportUrl = gate.supportUrl,
                onSupportClick = { runCatching { uriHandler.openUri(gate.supportUrl) } },
            )
        }
    }
}

@Composable
private fun BlockingGateDialog(
    isMaintenance: Boolean,
    title: String,
    message: String,
    primaryLabel: String?,
    onPrimaryClick: () -> Unit,
    supportUrl: String,
    onSupportClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PokerColors.DeepBg.copy(alpha = 0.96f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = if (isMaintenance) Icons.Default.Build else Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = PokerColors.Gold,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PokerColors.TextMuted,
                    textAlign = TextAlign.Center,
                )
                if (primaryLabel != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onPrimaryClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.Gold,
                            contentColor = Color(0xFF1A1405),
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(primaryLabel, fontWeight = FontWeight.Bold)
                    }
                }
                if (supportUrl.isNotBlank()) {
                    TextButton(onClick = onSupportClick) {
                        Text("Contact Support", color = PokerColors.Gold)
                    }
                }
            }
        }
    }
}
