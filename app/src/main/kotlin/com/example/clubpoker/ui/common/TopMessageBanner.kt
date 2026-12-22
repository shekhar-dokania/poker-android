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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.sp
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
            TopBannerTone.ERROR -> if (opaqueBackground) Color(0xEE2B1417) else Color(0x33B22A30)
            TopBannerTone.NOTICE -> if (opaqueBackground) Color(0xF015221C) else PokerColors.SurfaceDark
            TopBannerTone.SUCCESS -> if (opaqueBackground) Color(0xEE132A20) else Color(0x2E1D8A5E)
        }
        val borderColor = when (tone) {
            TopBannerTone.ERROR -> PokerColors.CrimsonFold.copy(alpha = 0.55f)
            TopBannerTone.NOTICE -> PokerColors.GoldSoft
            TopBannerTone.SUCCESS -> PokerColors.EmeraldAction.copy(alpha = 0.55f)
        }
        val textColor = when (tone) {
            TopBannerTone.ERROR -> Color(0xFFFFD0CB)
            TopBannerTone.NOTICE -> PokerColors.Gold
            TopBannerTone.SUCCESS -> PokerColors.SignalGood
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = bgColor),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                                color = Color(0xFF1A1405),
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
                                color = PokerColors.Gold,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (onDismiss != null) {
                    Text(
                        text = "×",
                        color = PokerColors.TextMuted,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
