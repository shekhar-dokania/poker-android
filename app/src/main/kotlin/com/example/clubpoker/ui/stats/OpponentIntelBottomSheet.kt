package com.example.clubpoker.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.FREE_PLAYER_NOTE_TAGS
import com.example.clubpoker.data.H2hStats
import com.example.clubpoker.data.OpponentIntelResponse
import com.example.clubpoker.data.PRO_PLAYER_NOTE_TAGS
import com.example.clubpoker.data.PlayerNote
import com.example.clubpoker.data.TableHudPlayer
import com.example.clubpoker.data.UpsertNoteResponse
import com.example.clubpoker.data.formatAggressionFactor
import com.example.clubpoker.data.formatBbPer100
import com.example.clubpoker.data.formatCompactNumber
import com.example.clubpoker.data.formatStatsPct
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.proto.SeatView
import com.example.clubpoker.ui.common.PokerAvatarBadge
import com.example.clubpoker.ui.common.TopBannerTone
import com.example.clubpoker.ui.common.TopMessageBanner
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpponentIntelBottomSheet(
    seat: SeatView,
    clubId: Long?,
    hudPlayer: TableHudPlayer?,
    hudAllowed: Boolean,
    isProHint: Boolean,
    fourColorDeck: Boolean = true,
    canManage: Boolean = false,
    refreshNonce: Int = 0,
    onLoadIntel: suspend () -> Result<OpponentIntelResponse>,
    onSaveNote: suspend (colorTag: String, noteText: String?) -> Result<UpsertNoteResponse>,
    onNoteSaved: (PlayerNote) -> Unit = {},
    onOpenPaywall: () -> Unit,
    onRequestKick: () -> Unit = {},
    onForceSitOut: () -> Unit = {},
    onAdjustStack: (delta: Long, reason: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var intel by remember(seat.userId) { mutableStateOf<OpponentIntelResponse?>(null) }
    var loading by remember(seat.userId) { mutableStateOf(clubId != null) }
    var loadError by remember(seat.userId) { mutableStateOf<String?>(null) }
    var selectedTab by remember(seat.userId) { mutableIntStateOf(0) }

    var noteColorDraft by remember(seat.userId) { mutableStateOf(hudPlayer?.note?.colorTag ?: "none") }
    var noteTextDraft by remember(seat.userId) { mutableStateOf(hudPlayer?.note?.noteText.orEmpty()) }
    var savingNote by remember { mutableStateOf(false) }
    var noteBanner by remember { mutableStateOf<String?>(null) }
    var noteBannerTone by remember { mutableStateOf(TopBannerTone.SUCCESS) }

    var showManageAdjust by remember(seat.seat) { mutableStateOf(false) }
    var adjustDeltaText by remember(seat.seat) { mutableStateOf("") }
    var adjustReason by remember(seat.seat) { mutableStateOf("Floor adjustment") }

    LaunchedEffect(seat.userId, clubId, refreshNonce) {
        if (clubId == null) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        loadError = null
        onLoadIntel()
            .onSuccess { res ->
                intel = res
                noteColorDraft = res.note?.colorTag ?: noteColorDraft
                if (res.note?.noteText != null) {
                    noteTextDraft = res.note.noteText
                }
                loading = false
            }
            .onFailure { err ->
                loading = false
                loadError = err.userFriendlyMessage("Unable to load opponent stats.")
            }
    }

    val isPro = intel?.isPro ?: isProHint
    val statsSuppressed = intel?.statsSuppressed ?: (!hudAllowed || hudPlayer?.statsSuppressed == true)
    val handsDealt = intel?.handsDealt ?: hudPlayer?.handsDealt
    val confidence = intel?.sampleConfidence ?: hudPlayer?.sampleConfidence
    val archetype = intel?.archetype ?: hudPlayer?.archetype
    val basics = intel?.basics
    val vpipValue = basics?.vpip ?: hudPlayer?.vpip
    val pfrValue = basics?.pfr ?: hudPlayer?.pfr
    val afValue = basics?.af ?: hudPlayer?.af
    val bbPer100 = basics?.bbPer100

    fun persistNote(tag: String, text: String?) {
        savingNote = true
        noteBanner = null
        scope.launch {
            val payloadText = if (isPro) text?.trim().orEmpty() else null
            onSaveNote(tag, payloadText)
                .onSuccess { saved ->
                    val updated = PlayerNote(
                        colorTag = saved.colorTag,
                        noteText = saved.noteText,
                        updatedAtMs = saved.updatedAtMs,
                    )
                    noteColorDraft = saved.colorTag
                    if (saved.noteText != null) noteTextDraft = saved.noteText
                    onNoteSaved(updated)
                    noteBannerTone = TopBannerTone.SUCCESS
                    noteBanner = "Note saved."
                    savingNote = false
                }
                .onFailure { err ->
                    noteBannerTone = TopBannerTone.ERROR
                    noteBanner = err.userFriendlyMessage("Unable to save note.")
                    savingNote = false
                }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header: Avatar + Name + Seat/Stack + Confidence + Archetype
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PokerAvatarBadge(
                    avatarId = seat.avatarId,
                    displayName = seat.displayName,
                    size = 50.dp,
                    borderColor = playerNoteTagColor(noteColorDraft) ?: PokerColors.Gold,
                    borderWidth = 2.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = seat.displayName.ifBlank { "Seat ${seat.seat + 1}" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = PokerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Seat ${seat.seat + 1} • ${formatCompactNumber(seat.stack)} Play Chips",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.Gold,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!statsSuppressed && clubId != null) {
                            SampleConfidenceBadge(confidence = confidence, handsDealt = handsDealt)
                        }
                        if (!statsSuppressed && archetype != null && archetype.key != "unknown") {
                            ArchetypePill(label = archetype.label, key = archetype.key)
                        }
                    }
                }
            }

            // Color Tag Chips
            ColorTagSelectorRow(
                tags = if (isPro) PRO_PLAYER_NOTE_TAGS else (FREE_PLAYER_NOTE_TAGS + listOf("yellow", "purple")),
                selectedTag = noteColorDraft,
                isPro = isPro,
                onSelectTag = { tag ->
                    noteColorDraft = tag
                    persistNote(tag, if (isPro) noteTextDraft else null)
                },
                onLockedTagTap = onOpenPaywall,
            )

            TopMessageBanner(
                message = noteBanner,
                tone = noteBannerTone,
                onDismiss = { noteBanner = null },
            )
            TopMessageBanner(
                message = loadError,
                tone = TopBannerTone.ERROR,
                onDismiss = { loadError = null },
            )

            if (clubId == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = PokerColors.DeepBg),
                    border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
                ) {
                    Text(
                        text = "Opponent HUD stats are scoped to Club tables. Your color tag and private notes still apply at every table.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else if (statsSuppressed) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = PokerColors.DeepBg),
                    border = BorderStroke(1.dp, PokerColors.GoldSoft),
                ) {
                    Text(
                        text = "This club has Opponent Stats HUD turned off. Your private tags & notes still work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                // 3 Key Stat Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatsKpiTile(
                        label = "VPIP",
                        value = formatStatsPct(vpipValue),
                        modifier = Modifier.weight(1f),
                    )
                    StatsKpiTile(
                        label = "PFR",
                        value = formatStatsPct(pfrValue),
                        modifier = Modifier.weight(1f),
                    )
                    if (afValue != null) {
                        StatsKpiTile(
                            label = "AF",
                            value = formatAggressionFactor(afValue),
                            valueColor = PokerColors.Gold,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        StatsKpiTile(
                            label = "BB/100",
                            value = formatBbPer100(bbPer100),
                            valueColor = if (bbPer100 != null) bbColor(bbPer100) else PokerColors.TextMuted,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // How to Exploit card
                if (isPro) {
                    val tips = intel?.exploitTips.orEmpty()
                    if (tips.isNotEmpty()) {
                        StatsSectionCard(title = "How to Exploit", subtitle = "Historical tendencies") {
                            tips.forEach { tip ->
                                val accent = exploitToneColor(tip.tone, tip.severity)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.1f))
                                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = tip.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                        )
                                        Text(
                                            text = tip.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PokerColors.TextPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!loading && (archetype?.summary?.isNotBlank() == true)) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = PokerColors.DeepBg),
                            border = BorderStroke(1.dp, PokerColors.SurfaceElevated),
                        ) {
                            Text(
                                text = archetype.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                } else {
                    StatsLockedTeaserCard(
                        title = "How to Exploit",
                        description = "Unlock tailored historical adjustments, leak reads, Vs You metrics, and revealed showdowns with Pro.",
                        onUpgrade = onOpenPaywall,
                    )
                }
            }

            if (loading && intel == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PokerColors.Gold, modifier = Modifier.size(22.dp))
                }
            }

            // Tabs: Stats, Vs You, Showdowns, Note
            val tabLabels = listOf("Stats", "Vs You", "Showdowns", "Note")
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = PokerColors.DeepBg,
                contentColor = PokerColors.Gold,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = PokerColors.Gold,
                    )
                },
                modifier = Modifier.clip(RoundedCornerShape(10.dp)),
            ) {
                tabLabels.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTab == idx) PokerColors.Gold else PokerColors.TextMuted,
                                maxLines = 1,
                            )
                        },
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    if (clubId == null || statsSuppressed) {
                        Text(
                            text = "Stats are unavailable in this view.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PokerColors.TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        basics?.let { b ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatsKpiTile("WTSD", formatStatsPct(b.wtsd), modifier = Modifier.weight(1f))
                                StatsKpiTile("W\$SD", formatStatsPct(b.wsd), modifier = Modifier.weight(1f)) // compliance-allow: standard poker stat acronym W$SD (Won at Showdown)
                                StatsKpiTile("WWSF", formatStatsPct(b.wwsf), modifier = Modifier.weight(1f))
                                StatsKpiTile("AFQ", formatStatsPct(b.afq), modifier = Modifier.weight(1f))
                            }
                        }
                        if (isPro) {
                            intel?.advanced?.let { adv ->
                                AdvancedStatsGridCard(title = "Full Tendency Breakdown", advanced = adv)
                            }
                            intel?.profitSplit?.let { ProfitSplitCard(it) }
                            intel?.sizing?.let { BetSizingBreakdownCard(it) }
                            if (intel?.byPosition?.isNotEmpty() == true) {
                                PositionBreakdownCard(intel!!.byPosition)
                            }
                            if (intel?.byStack?.isNotEmpty() == true) {
                                StackDepthBreakdownCard(intel!!.byStack)
                            }
                        } else {
                            StatsLockedTeaserCard(
                                title = "Advanced Opponent Breakdown",
                                description = "View 3-Bet, Fold to C-Bet, Turn Barrel, Bet Sizing, and Position splits with Table Intel Pro.",
                                onUpgrade = onOpenPaywall,
                            )
                        }
                    }
                }
                1 -> {
                    if (clubId == null || statsSuppressed) {
                        Text(
                            text = "Head-to-head history is available at Club tables with Opponent HUD enabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PokerColors.TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else if (!isPro) {
                        StatsLockedTeaserCard(
                            title = "Vs You (Head-to-Head)",
                            description = "See hands played together, net Play Chips BB/100, biggest pot won/lost, and mutual bluff tendencies.",
                            onUpgrade = onOpenPaywall,
                        )
                    } else {
                        val h2h: H2hStats? = intel?.h2h
                        if (h2h == null || h2h.handsTogether == 0L) {
                            Text(
                                text = "No shared hands recorded against this player in this club yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            StatsSectionCard(
                                title = "Head-to-Head vs You",
                                subtitle = "${formatCompactNumber(h2h.handsTogether)} hands",
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatsKpiTile(
                                        label = "Net Chips",
                                        value = (if (h2h.heroNetChips > 0) "+" else "") + formatCompactNumber(h2h.heroNetChips),
                                        valueColor = if (h2h.heroNetChips > 0) PokerColors.SignalGood else if (h2h.heroNetChips < 0) PokerColors.SignalPoor else PokerColors.TextMuted,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatsKpiTile(
                                        label = "BB/100",
                                        value = formatBbPer100(h2h.heroNetBbPer100),
                                        valueColor = bbColor(h2h.heroNetBbPer100),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatsKpiTile(
                                        label = "Biggest Won",
                                        value = "+${formatCompactNumber(h2h.biggestPotWon)}",
                                        valueColor = PokerColors.SignalGood,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatsKpiTile(
                                        label = "Biggest Lost",
                                        value = formatCompactNumber(-kotlin.math.abs(h2h.biggestPotLost)),
                                        valueColor = PokerColors.SignalPoor,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatsKpiTile("Hero 3B%", formatStatsPct(h2h.hero3betVsPct), modifier = Modifier.weight(1f))
                                    StatsKpiTile("C-Bet Win", formatStatsPct(h2h.heroCbetWinPct), modifier = Modifier.weight(1f))
                                    StatsKpiTile("V Bluff", formatStatsPct(h2h.villainRiverBluffPct), modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (clubId == null || statsSuppressed) {
                        Text(
                            text = "Revealed showdown history is available at Club tables with Opponent HUD enabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PokerColors.TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else if (!isPro) {
                        StatsLockedTeaserCard(
                            title = "Revealed Showdowns",
                            description = "Review this player's publicly revealed showdown hands and sizing lines with Table Intel Pro.",
                            onUpgrade = onOpenPaywall,
                        )
                    } else {
                        val samples = intel?.showdowns.orEmpty()
                        if (samples.isEmpty()) {
                            Text(
                                text = "No revealed showdowns recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                samples.forEach { sample ->
                                    ShowdownSampleRow(sample = sample, fourColorDeck = fourColorDeck)
                                }
                            }
                        }
                    }
                }
                3 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Private Note (only visible to you)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                        )
                        if (isPro) {
                            OutlinedTextField(
                                value = noteTextDraft,
                                onValueChange = { if (it.length <= 280) noteTextDraft = it },
                                placeholder = { Text("Add read, sizing tell, or note...") },
                                minLines = 3,
                                maxLines = 5,
                                supportingText = {
                                    Text("${noteTextDraft.length}/280", color = PokerColors.TextMuted)
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = PokerColors.TextPrimary,
                                    unfocusedTextColor = PokerColors.TextPrimary,
                                    focusedBorderColor = PokerColors.Gold,
                                    unfocusedBorderColor = PokerColors.SurfaceElevated,
                                    cursorColor = PokerColors.Gold,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { persistNote(noteColorDraft, noteTextDraft) },
                                enabled = !savingNote,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PokerColors.Gold,
                                    contentColor = Color(0xFF1A1405),
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (savingNote) "Saving..." else "Save Note", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = PokerColors.DeepBg),
                                border = BorderStroke(1.dp, PokerColors.GoldSoft),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = PokerColors.Gold, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "Written Notes & Yellow/Purple Tags are Pro",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PokerColors.TextPrimary,
                                        )
                                    }
                                    Text(
                                        text = "Free players can save Red, Green, and Blue tags above. Upgrade to add custom text notes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PokerColors.TextMuted,
                                    )
                                    TextButton(onClick = onOpenPaywall) {
                                        Text("Upgrade to Pro", color = PokerColors.Gold, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Embedded Host Manage Seat controls when caller canManage
            if (canManage) {
                HorizontalDivider(color = PokerColors.SurfaceElevated)
                Text(
                    text = "HOST & FLOOR CONTROLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                )
                Button(
                    onClick = onRequestKick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.CrimsonFold,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Kick from Seat (Allow Rejoin)", fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onForceSitOut,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Force Sit Out", color = PokerColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showManageAdjust = !showManageAdjust },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Adjust Stack", color = PokerColors.Gold, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                if (showManageAdjust) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E1B16))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = adjustDeltaText,
                            onValueChange = { raw ->
                                adjustDeltaText = raw.filter { it.isDigit() || it == '-' }.take(9)
                            },
                            label = { Text("Chip delta (e.g. 500 or -200)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = PokerColors.TextPrimary,
                                unfocusedTextColor = PokerColors.TextPrimary,
                                focusedBorderColor = PokerColors.Gold,
                                unfocusedBorderColor = PokerColors.SurfaceElevated,
                            ),
                        )
                        OutlinedTextField(
                            value = adjustReason,
                            onValueChange = { adjustReason = it.take(80) },
                            label = { Text("Reason") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = PokerColors.TextPrimary,
                                unfocusedTextColor = PokerColors.TextPrimary,
                                focusedBorderColor = PokerColors.Gold,
                                unfocusedBorderColor = PokerColors.SurfaceElevated,
                            ),
                        )
                        Button(
                            onClick = {
                                val delta = adjustDeltaText.toLongOrNull() ?: return@Button
                                if (delta != 0L) {
                                    onAdjustStack(delta, adjustReason.ifBlank { "Floor adjustment" })
                                }
                            },
                            enabled = (adjustDeltaText.toLongOrNull() ?: 0L) != 0L,
                            colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = PokerColors.DeepBg),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Apply Adjustment", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Text(
                text = "Play Chips • Virtual Chip Win Rate (BB/100) • No Cash Value",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.TextMuted.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
