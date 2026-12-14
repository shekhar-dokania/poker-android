package com.example.clubpoker.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.BuildConfig
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.ServerPreset
import com.example.clubpoker.ui.theme.PokerColors

@Composable
fun ActiveServerPill(
    serverUrl: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showSwapIcon: Boolean = onClick != null,
) {
    val preset = ServerEnvironment.presetFor(serverUrl)
    val label = ServerEnvironment.shortLabel(serverUrl)
    val dotColor = when (preset) {
        ServerPreset.LOCAL -> PokerColors.SignalGood
        ServerPreset.LAN -> Color(0xFF34D399)
        ServerPreset.FLY -> PokerColors.Gold
        ServerPreset.FLY_SANDBOX -> PokerColors.SignalFair
        ServerPreset.CUSTOM -> Color(0xFF60A5FA)
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(PokerColors.SurfaceElevated)
            .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(999.dp))
            .then(clickableMod)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            color = PokerColors.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (showSwapIcon) {
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = "Switch Server",
                tint = PokerColors.Gold,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
fun ActiveServerTag(
    serverUrl: String,
    modifier: Modifier = Modifier,
) {
    if (!BuildConfig.DEBUG) return
    val preset = ServerEnvironment.presetFor(serverUrl)
    val label = ServerEnvironment.shortLabel(serverUrl)
    val dotColor = when (preset) {
        ServerPreset.LOCAL -> PokerColors.SignalGood
        ServerPreset.LAN -> Color(0xFF34D399)
        ServerPreset.FLY -> PokerColors.Gold
        ServerPreset.FLY_SANDBOX -> PokerColors.SignalFair
        ServerPreset.CUSTOM -> Color(0xFF60A5FA)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(PokerColors.SurfaceElevated)
            .border(1.dp, PokerColors.GoldSoft.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = PokerColors.TextPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ProdWarningPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(PokerColors.CrimsonFold.copy(alpha = 0.24f))
            .border(1.dp, PokerColors.CrimsonFold.copy(alpha = 0.75f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(PokerColors.CrimsonFold),
        )
        Text(
            text = "PROD",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFFFFB4AB),
            maxLines = 1,
        )
    }
}
