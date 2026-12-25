package com.example.clubpoker.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.StatGlossary
import com.example.clubpoker.data.StatGlossaryCategory
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerPrimaryButton
import com.example.clubpoker.ui.common.PokerSecondaryButton
import com.example.clubpoker.ui.common.PokerSheetDragHandle
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors

data class ActiveStatInfo(
    val key: String,
    val currentValue: String? = null,
    val numericValue: Double? = null,
    val handsDealt: Long? = null,
)

@Composable
fun StatGuideHintRow(
    text: String = "Tap any stat to see what it means in plain English",
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = PokerColors.Gold.copy(alpha = 0.85f),
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = text,
            fontSize = 11.sp,
            color = PokerColors.TextMuted,
        )
    }
}

@Composable
fun EarlySampleExplainerBanner(
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.Gold.copy(alpha = 0.09f))
            .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = "Early sample note",
            tint = PokerColors.GoldBright,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(15.dp),
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            lineHeight = 17.sp,
            color = PokerColors.TextPrimary.copy(alpha = 0.92f),
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatInfoBottomSheet(
    info: ActiveStatInfo,
    onOpenFullGuide: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val entry = StatGlossary.byKey(info.key)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (entry == null) {
                Text(
                    text = "Stat Details",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                Text(
                    text = "No explanation available for this stat yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PokerStatusPill(
                        text = entry.badge,
                        tone = PokerPillTone.GOLD,
                    )
                    PokerStatusPill(
                        text = entry.category.title,
                        tone = PokerPillTone.NEUTRAL,
                    )
                }

                Text(
                    text = entry.fullName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = PokerColors.TextPrimary,
                )

                if (!info.currentValue.isNullOrBlank()) {
                    val interpretation = StatGlossary.interpretValue(
                        key = entry.key,
                        numericValue = info.numericValue,
                        handsDealt = info.handsDealt,
                    )
                    PokerSurfaceCard(
                        accentBorder = true,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(13.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Current Reading",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PokerColors.TextMuted,
                                )
                                Text(
                                    text = info.currentValue,
                                    style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PokerColors.GoldBright,
                                )
                            }
                            if (!interpretation.isNullOrBlank()) {
                                Text(
                                    text = interpretation,
                                    style = MaterialTheme.typography.bodySmall,
                                    lineHeight = 18.sp,
                                    color = PokerColors.TextPrimary,
                                )
                            }
                        }
                    }
                }

                StatInfoBlock(label = "What It Means", body = entry.summary)
                StatInfoBlock(
                    label = "Typical Range",
                    body = entry.typicalRange,
                    highlighted = true,
                )
                StatInfoBlock(label = "How to Use It", body = entry.tip)
            }

            Spacer(Modifier.height(2.dp))

            if (onOpenFullGuide != null) {
                PokerSecondaryButton(
                    text = "Browse Full Stat Guide",
                    onClick = onOpenFullGuide,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            PokerPrimaryButton(
                text = "Got It",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StatInfoBlock(
    label: String,
    body: String,
    highlighted: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) PokerColors.EmeraldAction.copy(alpha = 0.16f) else PokerColors.DeepBg.copy(alpha = 0.9f))
            .border(
                1.dp,
                if (highlighted) PokerColors.BorderGold else PokerColors.BorderSubtle,
                RoundedCornerShape(12.dp),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (highlighted) PokerColors.GoldBright else PokerColors.TextMuted,
            letterSpacing = 0.7.sp,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 18.sp,
            color = PokerColors.TextPrimary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatGuideBottomSheet(
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Beginner's Stat Guide",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = PokerColors.TextPrimary,
                )
                Text(
                    text = "Plain-English definitions and typical ranges for every Play Chips stat (No Cash Value).",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
            }

            EarlySampleExplainerBanner(
                hint = "Quick rule of thumb: BB/100 measures big blinds won per 100 hands. Under 100 hands, swings like +310 BB/100 are normal after winning a few big pots. Over 1,000+ hands, +5 to +15 BB/100 is already strong.",
                onClick = {},
            )

            StatGlossaryCategory.entries.forEach { category ->
                val items = StatGlossary.entriesForCategory(category)
                if (items.isNotEmpty()) {
                    PokerSurfaceCard(
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(13.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = category.title.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PokerColors.Gold,
                                letterSpacing = 0.7.sp,
                            )
                            items.forEachIndexed { idx, entry ->
                                if (idx > 0) {
                                    PokerHairlineDivider()
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PokerStatusPill(
                                            text = entry.badge,
                                            tone = PokerPillTone.GOLD,
                                        )
                                        Text(
                                            text = entry.fullName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PokerColors.TextPrimary,
                                        )
                                    }
                                    Text(
                                        text = entry.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        lineHeight = 17.sp,
                                        color = PokerColors.TextPrimary.copy(alpha = 0.9f),
                                    )
                                    Text(
                                        text = "Typical: ${entry.typicalRange}",
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        color = PokerColors.GoldBright.copy(alpha = 0.92f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PokerPrimaryButton(
                text = "Done",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
