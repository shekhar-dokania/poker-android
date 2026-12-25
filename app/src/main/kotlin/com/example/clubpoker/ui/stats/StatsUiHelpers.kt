package com.example.clubpoker.ui.stats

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.AdvancedStats
import com.example.clubpoker.data.BetSizingStats
import com.example.clubpoker.data.PositionStatRow
import com.example.clubpoker.data.ProfitSplitStats
import com.example.clubpoker.data.ShowdownSample
import com.example.clubpoker.data.StackStatRow
import com.example.clubpoker.data.formatBbPer100
import com.example.clubpoker.data.formatCompactNumber
import com.example.clubpoker.data.formatPositionLabel
import com.example.clubpoker.data.formatSampleConfidenceLabel
import com.example.clubpoker.data.formatStackBucketLabel
import com.example.clubpoker.data.formatStatsPct
import com.example.clubpoker.data.parseStatsCardCode
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPrimaryButton
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.table.PlayingCardView
import com.example.clubpoker.ui.theme.PokerColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun playerNoteTagColor(tag: String?): Color? = when (tag?.lowercase(Locale.US)) {
    "red" -> Color(0xFFEF4444)
    "green" -> Color(0xFF22C55E)
    "blue" -> Color(0xFF3B82F6)
    "yellow" -> Color(0xFFFACC15)
    "purple" -> Color(0xFFA855F7)
    else -> null
}

fun playerNoteTagLabel(tag: String): String = when (tag.lowercase(Locale.US)) {
    "red" -> "Red"
    "green" -> "Green"
    "blue" -> "Blue"
    "yellow" -> "Yellow"
    "purple" -> "Purple"
    else -> "None"
}

fun archetypeAccentColor(key: String?): Color = when (key?.lowercase(Locale.US)) {
    "tag", "shark" -> Color(0xFF34D399)
    "lag", "maniac" -> Color(0xFFF97316)
    "nit", "rock" -> Color(0xFF60A5FA)
    "calling_station", "station", "loose_passive" -> Color(0xFFFBBF24)
    "reg" -> Color(0xFF2DD4BF)
    "fish", "whale" -> Color(0xFFF87171)
    else -> PokerColors.TextMuted
}

fun sampleConfidenceColor(confidence: String?): Color = when (confidence?.lowercase(Locale.US)) {
    "reliable" -> PokerColors.SignalGood
    "developing" -> PokerColors.SignalFair
    else -> PokerColors.TextMuted
}

fun exploitToneColor(tone: String?, severity: String?): Color = when {
    tone.equals("exploit", ignoreCase = true) || severity.equals("high", ignoreCase = true) -> PokerColors.Gold
    tone.equals("caution", ignoreCase = true) || severity.equals("medium", ignoreCase = true) -> PokerColors.SignalFair
    else -> Color(0xFF60A5FA)
}

fun formatStatsExpiryTimestamp(epochSecs: Long?): String? {
    if (epochSecs == null || epochSecs <= 0L) return null
    val nowSecs = System.currentTimeMillis() / 1000L
    val remaining = epochSecs - nowSecs
    if (remaining <= 0L) return "Expired"
    val days = remaining / 86_400L
    val hours = (remaining % 86_400L) / 3_600L
    val mins = (remaining % 3_600L) / 60L
    return when {
        days >= 2L -> "${days}d ${hours}h left"
        days == 1L -> "1d ${hours}h left"
        hours >= 1L -> "${hours}h ${mins}m left"
        else -> "${mins.coerceAtLeast(1L)}m left"
    }
}

fun formatShortTimestampMs(tsMs: Long): String {
    if (tsMs <= 0L) return ""
    return SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(tsMs))
}

@Composable
fun SampleConfidenceBadge(
    confidence: String?,
    handsDealt: Long?,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = sampleConfidenceColor(confidence)
    val label = buildString {
        append(formatSampleConfidenceLabel(confidence))
        if (handsDealt != null) {
            append(" • ")
            append(formatCompactNumber(handsDealt))
            append("h")
        }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        if (onClick != null) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "About sample confidence",
                tint = accent.copy(alpha = 0.9f),
                modifier = Modifier.size(11.dp),
            )
        }
    }
}

@Composable
fun ArchetypePill(
    label: String,
    key: String?,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = archetypeAccentColor(key)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        if (onClick != null) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "About archetype",
                tint = accent.copy(alpha = 0.9f),
                modifier = Modifier.size(11.dp),
            )
        }
    }
}

@Composable
fun StatsProPillBadge(modifier: Modifier = Modifier) {
    Text(
        text = "PRO",
        fontSize = 9.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.4.sp,
        color = PokerColors.OnGold,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(PokerColors.Gold)
            .border(0.75.dp, PokerColors.GoldBright.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 1.5.dp),
    )
}

@Composable
fun StatsKpiTile(
    label: String,
    value: String,
    valueColor: Color = PokerColors.TextPrimary,
    sublabel: String? = null,
    onInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.DeepBg.copy(alpha = 0.88f))
            .border(1.dp, PokerColors.BorderSubtle, RoundedCornerShape(12.dp))
            .then(if (onInfoClick != null) Modifier.clickable(onClick = onInfoClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.TextMuted,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onInfoClick != null) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "About $label",
                    tint = PokerColors.TextMuted.copy(alpha = 0.72f),
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(12.dp),
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabularNumbers(),
            color = valueColor,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!sublabel.isNullOrBlank()) {
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                color = PokerColors.TextMuted.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun StatsHandsSummaryTile(
    handsDealt: Long?,
    confidence: String?,
    onInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val confColor = sampleConfidenceColor(confidence)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.DeepBg.copy(alpha = 0.88f))
            .border(1.dp, PokerColors.BorderSubtle, RoundedCornerShape(12.dp))
            .then(if (onInfoClick != null) Modifier.clickable(onClick = onInfoClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Hands Played",
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                if (onInfoClick != null) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "About Hands Played",
                        tint = PokerColors.TextMuted.copy(alpha = 0.72f),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Text(
                text = "Sample: ${formatSampleConfidenceLabel(confidence)}",
                fontSize = 10.sp,
                color = confColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        Text(
            text = handsDealt?.let { formatCompactNumber(it) } ?: "—",
            style = MaterialTheme.typography.titleMedium.tabularNumbers(),
            color = PokerColors.TextPrimary,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
fun StatsLockedTeaserCard(
    title: String,
    description: String,
    ctaLabel: String = "Unlock Table Intel Pro",
    isProBadge: Boolean = true,
    onInfoClick: (() -> Unit)? = null,
    onUpgrade: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PokerSurfaceCard(
        modifier = modifier,
        accentBorder = true,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(PokerColors.Gold.copy(alpha = 0.14f))
                        .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isProBadge) {
                    StatsProPillBadge()
                }
                if (onInfoClick != null) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onInfoClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "About $title",
                            tint = PokerColors.Gold.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.TextMuted,
                textAlign = TextAlign.Center,
            )
            PokerPrimaryButton(
                text = ctaLabel,
                onClick = onUpgrade,
                icon = Icons.Default.Star,
            )
        }
    }
}

private data class MetricPillSpec(
    val key: String,
    val label: String,
    val value: String,
    val numeric: Double?,
)

@Composable
fun AdvancedStatsGridCard(
    title: String,
    advanced: AdvancedStats,
    isProBadge: Boolean = false,
    onSectionInfoClick: (() -> Unit)? = null,
    onStatInfoClick: ((key: String, value: String, numeric: Double?) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val preflopItems = listOf(
        MetricPillSpec("threebet", "3-Bet", formatStatsPct(advanced.threebetPct), advanced.threebetPct),
        MetricPillSpec("fold_to_3bet", "Fold 3B", formatStatsPct(advanced.foldTo3betPct), advanced.foldTo3betPct),
        MetricPillSpec("fourbet", "4-Bet", formatStatsPct(advanced.fourbetPct), advanced.fourbetPct),
        MetricPillSpec("limp", "Limp", formatStatsPct(advanced.limpPct), advanced.limpPct),
        MetricPillSpec("limp_fold", "Limp-Fold", formatStatsPct(advanced.limpFoldPct), advanced.limpFoldPct),
        MetricPillSpec("squeeze", "Squeeze", formatStatsPct(advanced.squeezePct), advanced.squeezePct),
        MetricPillSpec("ats", "ATS", formatStatsPct(advanced.atsPct), advanced.atsPct),
        MetricPillSpec("fold_bb_steal", "Fold BB Steal", formatStatsPct(advanced.foldBbVsStealPct), advanced.foldBbVsStealPct),
        MetricPillSpec("straddle", "Straddle", formatStatsPct(advanced.straddlePct), advanced.straddlePct),
    )
    val postflopItems = listOf(
        MetricPillSpec("saw_flop", "Saw Flop", formatStatsPct(advanced.sawFlopPct), advanced.sawFlopPct),
        MetricPillSpec("cbet_flop", "Flop C-Bet", formatStatsPct(advanced.cbetFlopPct), advanced.cbetFlopPct),
        MetricPillSpec("fold_cbet_flop", "Fold C-Bet", formatStatsPct(advanced.foldCbetFlopPct), advanced.foldCbetFlopPct),
        MetricPillSpec("xr_flop", "Flop X/R", formatStatsPct(advanced.xrFlopPct), advanced.xrFlopPct),
        MetricPillSpec("turn_barrel", "Turn Barrel", formatStatsPct(advanced.turnBarrelPct), advanced.turnBarrelPct),
        MetricPillSpec("fold_turn", "Fold Turn", formatStatsPct(advanced.foldTurnBarrelPct), advanced.foldTurnBarrelPct),
        MetricPillSpec("river_bet", "River Bet", formatStatsPct(advanced.riverBetPct), advanced.riverBetPct),
        MetricPillSpec("fold_river", "Fold River", formatStatsPct(advanced.foldRiverBetPct), advanced.foldRiverBetPct),
        MetricPillSpec("donk_flop", "Donk Flop", formatStatsPct(advanced.donkFlopPct), advanced.donkFlopPct),
        MetricPillSpec("river_bluff", "River Bluff", formatStatsPct(advanced.riverBluffPct), advanced.riverBluffPct),
        MetricPillSpec("rit_accept", "RIT Accept", formatStatsPct(advanced.ritAcceptPct), advanced.ritAcceptPct),
    )

    StatsSectionCard(
        title = title,
        leadingIcon = Icons.Default.Style,
        isProBadge = isProBadge,
        onInfoClick = onSectionInfoClick,
        modifier = modifier,
    ) {
        Text(
            text = "PREFLOP",
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.Gold,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
        )
        MetricPillGrid(items = preflopItems, onStatInfoClick = onStatInfoClick)
        PokerHairlineDivider()
        Text(
            text = "POSTFLOP & SHOWDOWN",
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.Gold,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
        )
        MetricPillGrid(items = postflopItems, onStatInfoClick = onStatInfoClick)
    }
}

@Composable
private fun MetricPillGrid(
    items: List<MetricPillSpec>,
    onStatInfoClick: ((key: String, value: String, numeric: Double?) -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        items.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                rowItems.forEach { item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(PokerColors.DeepBg.copy(alpha = 0.88f))
                            .border(1.dp, PokerColors.BorderSubtle, RoundedCornerShape(11.dp))
                            .then(
                                if (onStatInfoClick != null) {
                                    Modifier.clickable { onStatInfoClick(item.key, item.value, item.numeric) }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = item.label,
                                fontSize = 9.5.sp,
                                color = PokerColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (onStatInfoClick != null) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "About ${item.label}",
                                    tint = PokerColors.TextMuted.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .padding(start = 2.dp)
                                        .size(10.dp),
                                )
                            }
                        }
                        Text(
                            text = item.value,
                            style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                            maxLines = 1,
                        )
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun ProfitSplitCard(
    split: ProfitSplitStats,
    isProBadge: Boolean = false,
    onSectionInfoClick: (() -> Unit)? = null,
    onRowInfoClick: ((key: String, value: String, numeric: Double) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val maxMag = maxOf(
        1.0,
        abs(split.bbPer100),
        abs(split.showdownBbPer100),
        abs(split.nonShowdownBbPer100),
    )
    StatsSectionCard(
        title = "Showdown vs Non-Showdown",
        subtitle = "BB/100 • Play Chips",
        leadingIcon = Icons.AutoMirrored.Filled.ShowChart,
        isProBadge = isProBadge,
        onInfoClick = onSectionInfoClick,
        modifier = modifier,
    ) {
        ProfitBarRow(
            label = "Total",
            bbPer100 = split.bbPer100,
            maxMag = maxMag,
            neutralAccent = PokerColors.Gold,
            onClick = onRowInfoClick?.let { cb ->
                { cb("bb_per_100", "${formatBbPer100(split.bbPer100)} BB/100", split.bbPer100) }
            },
        )
        ProfitBarRow(
            label = "Showdown",
            bbPer100 = split.showdownBbPer100,
            maxMag = maxMag,
            neutralAccent = Color(0xFF38BDF8),
            onClick = onRowInfoClick?.let { cb ->
                { cb("showdown_bb_per_100", "${formatBbPer100(split.showdownBbPer100)} BB/100", split.showdownBbPer100) }
            },
        )
        ProfitBarRow(
            label = "Non-Showdown",
            bbPer100 = split.nonShowdownBbPer100,
            maxMag = maxMag,
            neutralAccent = Color(0xFFF87171),
            onClick = onRowInfoClick?.let { cb ->
                { cb("non_showdown_bb_per_100", "${formatBbPer100(split.nonShowdownBbPer100)} BB/100", split.nonShowdownBbPer100) }
            },
        )
    }
}

@Composable
private fun ProfitBarRow(
    label: String,
    bbPer100: Double,
    maxMag: Double,
    neutralAccent: Color,
    onClick: (() -> Unit)? = null,
) {
    val valueColor = when {
        bbPer100 > 0.05 -> PokerColors.SignalGood
        bbPer100 < -0.05 -> PokerColors.SignalPoor
        else -> PokerColors.TextMuted
    }
    val frac = (abs(bbPer100) / maxMag).toFloat().coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
                if (onClick != null) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "About $label",
                        tint = PokerColors.TextMuted.copy(alpha = 0.72f),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Text(
                text = "${formatBbPer100(bbPer100)} BB/100",
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                fontWeight = FontWeight.Bold,
                color = valueColor,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(PokerColors.DeepBg)
                .border(0.75.dp, PokerColors.BorderSubtle, RoundedCornerShape(999.dp)),
        ) {
            if (frac > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac.coerceAtLeast(0.04f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (bbPer100 < -0.05) PokerColors.SignalPoor else neutralAccent),
                )
            }
        }
    }
}

@Composable
fun BetSizingBreakdownCard(
    sizing: BetSizingStats,
    isProBadge: Boolean = false,
    onSectionInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val buckets = listOf(
        Triple("Small (≤40%)", sizing.smallPct to sizing.smallCnt, PokerColors.SignalGood),
        Triple("Medium (41–75%)", sizing.medPct to sizing.medCnt, Color(0xFF38BDF8)),
        Triple("Large (76–100%)", sizing.largePct to sizing.largeCnt, PokerColors.Gold),
        Triple("Overbet (>100%)", sizing.overbetPct to sizing.overbetCnt, Color(0xFFF97316)),
    )
    StatsSectionCard(
        title = "Postflop Bet Sizing",
        leadingIcon = Icons.Default.BarChart,
        isProBadge = isProBadge,
        onInfoClick = onSectionInfoClick,
        modifier = modifier,
    ) {
        val totalCnt = sizing.smallCnt + sizing.medCnt + sizing.largeCnt + sizing.overbetCnt
        if (totalCnt == 0L) {
            Text(
                text = "No postflop bets recorded in this sample yet.",
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.TextMuted,
            )
        } else {
            buckets.forEach { (label, pctAndCnt, color) ->
                val (pct, cnt) = pctAndCnt
                val frac = ((pct ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.padding(vertical = 1.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(label, style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
                        Text(
                            text = "${formatStatsPct(pct)} ($cnt)",
                            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(PokerColors.DeepBg)
                            .border(0.75.dp, PokerColors.BorderSubtle, RoundedCornerShape(999.dp)),
                    ) {
                        if (frac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac.coerceAtLeast(0.03f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(color),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PositionBreakdownCard(
    rows: List<PositionStatRow>,
    isProBadge: Boolean = false,
    onSectionInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ordered = listOf("ep", "mp", "co", "btn", "sb", "bb")
    val sorted = rows.sortedBy { row ->
        val idx = ordered.indexOf(row.position.lowercase(Locale.US))
        if (idx >= 0) idx else 99
    }
    StatsSectionCard(
        title = "Positional Breakdown",
        leadingIcon = Icons.Default.GridView,
        isProBadge = isProBadge,
        onInfoClick = onSectionInfoClick,
        modifier = modifier,
    ) {
        if (sorted.isEmpty()) {
            Text("No positional samples yet.", style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                HeaderCell("Pos", Modifier.weight(0.9f))
                HeaderCell("Hands", Modifier.weight(0.95f), TextAlign.End)
                HeaderCell("VPIP", Modifier.weight(0.85f), TextAlign.End)
                HeaderCell("PFR", Modifier.weight(0.85f), TextAlign.End)
                HeaderCell("3B", Modifier.weight(0.8f), TextAlign.End)
                HeaderCell("BB/100", Modifier.weight(1.1f), TextAlign.End)
            }
            PokerHairlineDivider()
            sorted.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatPositionLabel(row.position),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.GoldBright,
                        modifier = Modifier.weight(0.9f),
                    )
                    DataCell(formatCompactNumber(row.handsDealt), Modifier.weight(0.95f))
                    DataCell(formatStatsPct(row.vpip), Modifier.weight(0.85f))
                    DataCell(formatStatsPct(row.pfr), Modifier.weight(0.85f))
                    DataCell(formatStatsPct(row.threebetPct), Modifier.weight(0.8f))
                    DataCell(
                        formatBbPer100(row.bbPer100),
                        Modifier.weight(1.1f),
                        color = bbColor(row.bbPer100),
                    )
                }
                if (idx < sorted.lastIndex) {
                    PokerHairlineDivider(color = PokerColors.BorderSubtle.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
fun StackDepthBreakdownCard(
    rows: List<StackStatRow>,
    isProBadge: Boolean = false,
    onSectionInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ordered = listOf("lt15", "b15_30", "b30_60", "b60_100", "gt100")
    val sorted = rows.sortedBy { row ->
        val idx = ordered.indexOf(row.stackBucket.lowercase(Locale.US))
        if (idx >= 0) idx else 99
    }
    StatsSectionCard(
        title = "Stack-Depth Splits",
        leadingIcon = Icons.Default.Layers,
        isProBadge = isProBadge,
        onInfoClick = onSectionInfoClick,
        modifier = modifier,
    ) {
        if (sorted.isEmpty()) {
            Text("No stack-depth samples yet.", style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                HeaderCell("Stack", Modifier.weight(1.3f))
                HeaderCell("Hands", Modifier.weight(0.9f), TextAlign.End)
                HeaderCell("VPIP", Modifier.weight(0.85f), TextAlign.End)
                HeaderCell("PFR", Modifier.weight(0.85f), TextAlign.End)
                HeaderCell("BB/100", Modifier.weight(1.1f), TextAlign.End)
            }
            PokerHairlineDivider()
            sorted.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatStackBucketLabel(row.stackBucket),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.TextPrimary,
                        modifier = Modifier.weight(1.3f),
                    )
                    DataCell(formatCompactNumber(row.handsDealt), Modifier.weight(0.9f))
                    DataCell(formatStatsPct(row.vpip), Modifier.weight(0.85f))
                    DataCell(formatStatsPct(row.pfr), Modifier.weight(0.85f))
                    DataCell(
                        formatBbPer100(row.bbPer100),
                        Modifier.weight(1.1f),
                        color = bbColor(row.bbPer100),
                    )
                }
                if (idx < sorted.lastIndex) {
                    PokerHairlineDivider(color = PokerColors.BorderSubtle.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
fun ShowdownSampleRow(
    sample: ShowdownSample,
    fourColorDeck: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val deltaColor = when {
        sample.netDelta > 0L -> PokerColors.SignalGood
        sample.netDelta < 0L -> PokerColors.SignalPoor
        else -> PokerColors.TextMuted
    }
    val deltaText = when {
        sample.netDelta > 0L -> "+${formatCompactNumber(sample.netDelta)}"
        else -> formatCompactNumber(sample.netDelta)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.DeepBg.copy(alpha = 0.9f))
            .border(1.dp, PokerColors.BorderSubtle, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sample.handCategory.ifBlank { "Showdown" },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                Text(
                    text = buildString {
                        append(sample.variant.uppercase(Locale.US))
                        append(" • Pot ")
                        append(formatCompactNumber(sample.potSize))
                        val ts = formatShortTimestampMs(sample.timestampMs)
                        if (ts.isNotEmpty()) {
                            append(" • ")
                            append(ts)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    fontSize = 10.sp,
                    color = PokerColors.TextMuted,
                )
            }
            Text(
                text = "$deltaText chips",
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                fontWeight = FontWeight.ExtraBold,
                color = deltaColor,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (sample.holeCards.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    sample.holeCards.forEach { code ->
                        val card = parseStatsCardCode(code)
                        if (card != null) {
                            PlayingCardView(card = card, width = 28.dp, height = 40.dp, fourColorDeck = fourColorDeck)
                        } else {
                            FallbackCardChip(code)
                        }
                    }
                }
            }
            if (sample.boardCards.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(PokerColors.SurfaceElevated),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    sample.boardCards.forEach { code ->
                        val card = parseStatsCardCode(code)
                        if (card != null) {
                            PlayingCardView(card = card, width = 24.dp, height = 34.dp, fourColorDeck = fourColorDeck)
                        } else {
                            FallbackCardChip(code)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackCardChip(code: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(PokerColors.CardBg)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Text(code, color = PokerColors.CardBlack, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StatsSectionCard(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    isProBadge: Boolean = false,
    onInfoClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    PokerSurfaceCard(
        modifier = modifier,
        accentBorder = isProBadge,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (leadingIcon != null) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(PokerColors.Gold.copy(alpha = 0.14f))
                                .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = leadingIcon,
                                contentDescription = null,
                                tint = PokerColors.Gold,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isProBadge) {
                        StatsProPillBadge()
                    }
                    if (onInfoClick != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onInfoClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "About $title",
                                tint = PokerColors.Gold.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        fontSize = 10.sp,
                        color = PokerColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            content()
        }
    }
}

@Composable
fun ColorTagSelectorRow(
    tags: List<String>,
    selectedTag: String,
    isPro: Boolean,
    onSelectTag: (String) -> Unit,
    onLockedTagTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val freeSet = setOf("none", "red", "green", "blue")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tags.forEach { tag ->
            val locked = !isPro && tag !in freeSet
            val selected = selectedTag.equals(tag, ignoreCase = true)
            val dotColor = playerNoteTagColor(tag)
            Row(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        when {
                            selected && dotColor != null -> dotColor.copy(alpha = 0.22f)
                            selected -> PokerColors.Gold.copy(alpha = 0.16f)
                            else -> PokerColors.DeepBg
                        },
                    )
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = when {
                            selected && dotColor != null -> dotColor
                            selected -> PokerColors.GoldBright
                            else -> PokerColors.BorderSubtle
                        },
                        shape = RoundedCornerShape(999.dp),
                    )
                    .clickable {
                        if (locked) onLockedTagTap() else onSelectTag(tag)
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (dotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(dotColor.copy(alpha = 0.25f))
                                        .border(1.2.dp, dotColor.copy(alpha = 0.9f), CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (selected) 8.dp else 9.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
                Text(
                    text = playerNoteTagLabel(tag),
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        locked -> PokerColors.TextMuted
                        selected && dotColor == null -> PokerColors.GoldBright
                        else -> PokerColors.TextPrimary
                    },
                )
                if (locked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Pro tag",
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(
    text: String,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = PokerColors.TextMuted,
        textAlign = align,
        modifier = modifier,
        maxLines = 1,
    )
}

@Composable
private fun DataCell(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PokerColors.TextPrimary,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
        color = color,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.End,
        modifier = modifier,
        maxLines = 1,
    )
}

fun bbColor(bbPer100: Double): Color = when {
    bbPer100 > 0.05 -> PokerColors.SignalGood
    bbPer100 < -0.05 -> PokerColors.SignalPoor
    else -> PokerColors.TextMuted
}
