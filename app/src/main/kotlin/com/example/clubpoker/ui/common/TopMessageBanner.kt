package com.example.clubpoker.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.clubpoker.ui.theme.PokerColors

enum class TopBannerTone {
    ERROR,
    NOTICE,
    SUCCESS,
}

@Composable
fun TopMessageBanner(
    message: String?,
    tone: TopBannerTone = TopBannerTone.ERROR,
    opaqueBackground: Boolean = false,
    actionLabel: String? = null,
    actionStylePill: Boolean = false,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    maxWidth: Dp = 760.dp,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier,
    ) {
        val bgColor = when (tone) {
            TopBannerTone.ERROR -> if (opaqueBackground) Color(0xF22B1417) else Color(0x38B22A30)
            TopBannerTone.NOTICE -> if (opaqueBackground) Color(0xF212231D) else PokerColors.SurfaceDark
            TopBannerTone.SUCCESS -> if (opaqueBackground) Color(0xF2122A20) else Color(0x301D8A5E)
        }
        val borderColor = when (tone) {
            TopBannerTone.ERROR -> PokerColors.CrimsonFold.copy(alpha = 0.6f)
            TopBannerTone.NOTICE -> PokerColors.BorderGold
            TopBannerTone.SUCCESS -> PokerColors.BorderEmerald
        }
        val textColor = when (tone) {
            TopBannerTone.ERROR -> Color(0xFFFFD0CB)
            TopBannerTone.NOTICE -> PokerColors.GoldBright
            TopBannerTone.SUCCESS -> PokerColors.SignalGood
        }
        val icon = when (tone) {
            TopBannerTone.ERROR -> Icons.Default.ErrorOutline
            TopBannerTone.NOTICE -> Icons.Default.Info
            TopBannerTone.SUCCESS -> Icons.Default.CheckCircle
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = bgColor),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = if (opaqueBackground) 4.dp else 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = if (onDismiss != null) 6.dp else 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = message.orEmpty(),
                    color = textColor,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (tone == TopBannerTone.NOTICE) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                if (!actionLabel.isNullOrBlank() && onAction != null) {
                    if (actionStylePill) {
                        TextButton(
                            onClick = onAction,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.Gold),
                        ) {
                            Text(
                                text = actionLabel,
                                color = PokerColors.OnGold,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        TextButton(
                            onClick = onAction,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = actionLabel,
                                color = PokerColors.GoldBright,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (onDismiss != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = PokerColors.TextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
