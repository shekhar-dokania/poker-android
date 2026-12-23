package com.example.clubpoker.ui.stats

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun ArchetypePill(
    label: String,
    key: String?,
    modifier: Modifier = Modifier,
) {
    val accent = archetypeAccentColor(key)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
fun StatsKpiTile(
    label: String,
    value: String,
    valueColor: Color = PokerColors.TextPrimary,
    sublabel: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PokerColors.DeepBg)
            .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.TextMuted,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!sublabel.isNullOrBlank()) {
            Text(
                text = sublabel,
                fontSize = 9.sp,
                color = PokerColors.TextMuted.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun StatsLockedTeaserCard(
    title: String,
    description: String,
    ctaLabel: String = "Unlock Table Intel Pro",
    onUpgrade: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PokerColors.DeepBg),
        border = BorderStroke(1.dp, PokerColors.GoldSoft),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = PokerColors.Gold,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.TextMuted,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onUpgrade,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1405),
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(ctaLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun AdvancedStatsGridCard(
    title: String,
    advanced: AdvancedStats,
    modifier: Modifier = Modifier,
) {
    val preflopItems = listOf(
        "3-Bet" to formatStatsPct(advanced.threebetPct),
        "Fold 3B" to formatStatsPct(advanced.foldTo3betPct),
        "4-Bet" to formatStatsPct(advanced.fourbetPct),
        "Limp" to formatStatsPct(advanced.limpPct),
        "Limp-Fold" to formatStatsPct(advanced.limpFoldPct),
        "ATS" to formatStatsPct(advanced.atsPct),
        "Fold BB Steal" to formatStatsPct(advanced.foldBbVsStealPct),
        "Squeeze" to formatStatsPct(advanced.squeezePct),
        "Straddle" to formatStatsPct(advanced.straddlePct),
    )
    val postflopItems = listOf(
        "Saw Flop" to formatStatsPct(advanced.sawFlopPct),
        "Flop C-Bet" to formatStatsPct(advanced.cbetFlopPct),
        "Fold C-Bet" to formatStatsPct(advanced.foldCbetFlopPct),
        "Flop X/R" to formatStatsPct(advanced.xrFlopPct),
        "Turn Barrel" to formatStatsPct(advanced.turnBarrelPct),
        "Fold Turn" to formatStatsPct(advanced.foldTurnBarrelPct),
        "River Bet" to formatStatsPct(advanced.riverBetPct),
        "Fold River" to formatStatsPct(advanced.foldRiverBetPct),
        "Donk Flop" to formatStatsPct(advanced.donkFlopPct),
        "River Bluff" to formatStatsPct(advanced.riverBluffPct),
        "RIT Accept" to formatStatsPct(advanced.ritAcceptPct),
    )

    StatsSectionCard(title = title, modifier = modifier) {
        Text(
            text = "PREFLOP",
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.Gold,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
        )
        MetricPillGrid(items = preflopItems)
        HorizontalDivider(color = PokerColors.SurfaceElevated)
        Text(
            text = "POSTFLOP & SHOWDOWN",
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.Gold,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
        )
        MetricPillGrid(items = postflopItems)
    }
}

@Composable
private fun MetricPillGrid(items: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowItems.forEach { (label, value) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PokerColors.DeepBg)
                            .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(10.dp))
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            color = PokerColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = value,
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
    modifier: Modifier = Modifier,
) {
    val maxMag = maxOf(
        1.0,
        abs(split.bbPer100),
        abs(split.showdownBbPer100),
        abs(split.nonShowdownBbPer100),
    )
    StatsSectionCard(
        title = "Virtual Chip Win Rate Split (BB/100)",
        subtitle = "Play Chips • No Cash Value",
        modifier = modifier,
    ) {
        ProfitBarRow("Total", split.bbPer100, maxMag, PokerColors.Gold)
        ProfitBarRow("Showdown", split.showdownBbPer100, maxMag, Color(0xFF38BDF8))
        ProfitBarRow("Non-Showdown", split.nonShowdownBbPer100, maxMag, Color(0xFFF87171))
    }
}

@Composable
private fun ProfitBarRow(
    label: String,
    bbPer100: Double,
    maxMag: Double,
    neutralAccent: Color,
) {
    val valueColor = when {
        bbPer100 > 0.05 -> PokerColors.SignalGood
        bbPer100 < -0.05 -> PokerColors.SignalPoor
        else -> PokerColors.TextMuted
    }
    val frac = (abs(bbPer100) / maxMag).toFloat().coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
            Text(
                text = "${formatBbPer100(bbPer100)} BB/100",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(PokerColors.DeepBg),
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
    modifier: Modifier = Modifier,
) {
    val buckets = listOf(
        Triple("Small (≤40%)", sizing.smallPct, PokerColors.SignalGood),
        Triple("Medium (41–75%)", sizing.medPct, Color(0xFF38BDF8)),
        Triple("Large (76–100%)", sizing.largePct, PokerColors.Gold),
        Triple("Overbet (>100%)", sizing.overbetPct, Color(0xFFF97316)),
    )
    StatsSectionCard(title = "Postflop Bet Sizing", modifier = modifier) {
        val totalCnt = sizing.smallCnt + sizing.medCnt + sizing.largeCnt + sizing.overbetCnt
        if (totalCnt == 0L) {
            Text(
                text = "No postflop bets recorded in this sample yet.",
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.TextMuted,
            )
        } else {
            buckets.forEach { (label, pct, color) ->
                val frac = ((pct ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(label, style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
                        Text(
                            text = formatStatsPct(pct),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(PokerColors.DeepBg),
                    ) {
                        if (frac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac.coerceAtLeast(0.03f))
                                    .height(7.dp)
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
    modifier: Modifier = Modifier,
) {
    val ordered = listOf("ep", "mp", "co", "btn", "sb", "bb")
    val sorted = rows.sortedBy { row ->
        val idx = ordered.indexOf(row.position.lowercase(Locale.US))
        if (idx >= 0) idx else 99
    }
    StatsSectionCard(title = "Positional Breakdown", modifier = modifier) {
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
            HorizontalDivider(color = PokerColors.SurfaceElevated)
            sorted.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatPositionLabel(row.position),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.Gold,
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
            }
        }
    }
}

@Composable
fun StackDepthBreakdownCard(
    rows: List<StackStatRow>,
    modifier: Modifier = Modifier,
) {
    val ordered = listOf("lt15", "b15_30", "b30_60", "b60_100", "gt100")
    val sorted = rows.sortedBy { row ->
        val idx = ordered.indexOf(row.stackBucket.lowercase(Locale.US))
        if (idx >= 0) idx else 99
    }
    StatsSectionCard(title = "Stack-Depth Splits", modifier = modifier) {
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
            HorizontalDivider(color = PokerColors.SurfaceElevated)
            sorted.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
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
            .background(PokerColors.DeepBg)
            .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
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
                    fontSize = 10.sp,
                    color = PokerColors.TextMuted,
                )
            }
            Text(
                text = "$deltaText chips",
                style = MaterialTheme.typography.labelMedium,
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
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
        border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 10.sp,
                        color = PokerColors.TextMuted,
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
                            selected -> PokerColors.Gold
                            else -> PokerColors.SurfaceElevated
                        },
                        shape = RoundedCornerShape(999.dp),
                    )
                    .clickable {
                        if (locked) onLockedTagTap() else onSelectTag(tag)
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (dotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
                Text(
                    text = playerNoteTagLabel(tag),
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (locked) PokerColors.TextMuted else PokerColors.TextPrimary,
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
        style = MaterialTheme.typography.bodySmall,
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
