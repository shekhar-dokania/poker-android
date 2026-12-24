package com.example.clubpoker.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoteAlt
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
import com.example.clubpoker.data.StatGlossary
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
    canManageCoHosts: Boolean = false,
    isTableHost: Boolean = false,
    isClubManager: Boolean = false,
    isCoHost: Boolean = false,
    coHostBusy: Boolean = false,
    refreshNonce: Int = 0,
    onLoadIntel: suspend (variant: String) -> Result<OpponentIntelResponse>,
    onSaveNote: suspend (colorTag: String, noteText: String?) -> Result<UpsertNoteResponse>,
    onNoteSaved: (PlayerNote) -> Unit = {},
    onOpenPaywall: () -> Unit,
    onToggleCoHost: () -> Unit = {},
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
    var selectedVariant by remember(seat.userId) { mutableStateOf("all") }

    var noteColorDraft by remember(seat.userId) { mutableStateOf(hudPlayer?.note?.colorTag ?: "none") }
    var noteTextDraft by remember(seat.userId) { mutableStateOf(hudPlayer?.note?.noteText.orEmpty()) }
    var savingNote by remember { mutableStateOf(false) }
    var noteBanner by remember { mutableStateOf<String?>(null) }
    var noteBannerTone by remember { mutableStateOf(TopBannerTone.SUCCESS) }

    var activeStatInfo by remember(seat.userId) { mutableStateOf<ActiveStatInfo?>(null) }
    var showStatGuide by remember(seat.userId) { mutableStateOf(false) }

    LaunchedEffect(seat.userId, clubId, selectedVariant, refreshNonce) {
        if (clubId == null) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        loadError = null
        onLoadIntel(selectedVariant)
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = seat.displayName.ifBlank { "Seat ${seat.seat + 1}" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = PokerColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isTableHost) {
                            Text(
                                text = "HOST",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1A1304),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(PokerColors.Gold)
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        } else if (isClubManager) {
                            Text(
                                text = "MANAGER",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PokerColors.SignalGood,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(PokerColors.SignalGood.copy(alpha = 0.16f))
                                    .border(1.dp, PokerColors.SignalGood.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                        if (isCoHost) {
                            Text(
                                text = "CO-HOST",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isTableHost) PokerColors.Gold else Color(0xFF1A1304),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (isTableHost) PokerColors.Gold.copy(alpha = 0.16f) else PokerColors.Gold)
                                    .then(
                                        if (isTableHost) {
                                            Modifier.border(1.dp, PokerColors.Gold.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                        if (isPro) {
                            StatsProPillBadge()
                        }
                    }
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
                            SampleConfidenceBadge(
                                confidence = confidence,
                                handsDealt = handsDealt,
                                onClick = {
                                    activeStatInfo = ActiveStatInfo(
                                        key = "sample_confidence",
                                        currentValue = handsDealt?.let { "${formatCompactNumber(it)} hands" },
                                        handsDealt = handsDealt,
                                    )
                                },
                            )
                        }
                        if (!statsSuppressed && archetype != null && archetype.key != "unknown") {
                            ArchetypePill(
                                label = archetype.label,
                                key = archetype.key,
                                onClick = {
                                    activeStatInfo = ActiveStatInfo(
                                        key = "archetype",
                                        currentValue = archetype.label,
                                        handsDealt = handsDealt,
                                    )
                                },
                            )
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

            // Tabs right below tags (1:1 parity with iOS): Stats | Vs You | Showdowns | Note
            val tabLabels = listOf("Stats", "Vs You", "Showdowns", "Note")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PokerColors.DeepBg)
                    .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(10.dp)),
            ) {
                tabLabels.forEachIndexed { idx, label ->
                    val isSelected = selectedTab == idx
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = idx }
                            .padding(top = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) PokerColors.Gold else PokerColors.TextMuted,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (isSelected) PokerColors.Gold else Color.Transparent),
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    // Variant filter pills (All / NLH / PLO4) matching iOS
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        STATS_VARIANT_OPTIONS.forEach { (key, label) ->
                            val active = selectedVariant == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (active) PokerColors.Gold else PokerColors.DeepBg)
                                    .border(
                                        1.dp,
                                        if (active) PokerColors.Gold else PokerColors.SurfaceElevated,
                                        RoundedCornerShape(999.dp),
                                    )
                                    .clickable { selectedVariant = key }
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color(0xFF1A1405) else PokerColors.TextPrimary,
                                )
                            }
                        }
                    }

                    if (loading && intel == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PokerColors.Gold, modifier = Modifier.size(22.dp))
                        }
                    } else if (clubId == null) {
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
                                text = "Opponent stats HUD is disabled for this table or club. Your private color tag and notes are still saved below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    } else {
                        // Unified Core Stats Card (all 8 KPIs in 2x4 grid, identical to iOS)
                        StatsSectionCard(
                            title = "Core Stats",
                            leadingIcon = Icons.Default.BarChart,
                            onInfoClick = {
                                activeStatInfo = ActiveStatInfo("vpip", formatStatsPct(vpipValue), vpipValue, handsDealt)
                            },
                        ) {
                            if (archetype?.summary?.isNotBlank() == true) {
                                Text(
                                    text = archetype.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.TextMuted,
                                )
                            }
                            StatGuideHintRow(text = "Tap any stat for a plain-English guide")
                            StatsHandsSummaryTile(
                                handsDealt = handsDealt,
                                confidence = confidence,
                                onInfoClick = {
                                    activeStatInfo = ActiveStatInfo(
                                        key = "hands",
                                        currentValue = handsDealt?.let { "${formatCompactNumber(it)} hands" },
                                        handsDealt = handsDealt,
                                    )
                                },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                StatsKpiTile(
                                    label = "VPIP",
                                    value = formatStatsPct(vpipValue),
                                    onInfoClick = {
                                        activeStatInfo = ActiveStatInfo("vpip", formatStatsPct(vpipValue), vpipValue, handsDealt)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StatsKpiTile(
                                    label = "PFR",
                                    value = formatStatsPct(pfrValue),
                                    onInfoClick = {
                                        activeStatInfo = ActiveStatInfo("pfr", formatStatsPct(pfrValue), pfrValue, handsDealt)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                StatsKpiTile(
                                    label = "BB/100",
                                    value = formatBbPer100(bbPer100),
                                    valueColor = if (bbPer100 != null) bbColor(bbPer100) else PokerColors.TextMuted,
                                    sublabel = "Play Chips",
                                    onInfoClick = {
                                        activeStatInfo = ActiveStatInfo(
                                            "bb_per_100",
                                            "${formatBbPer100(bbPer100)} BB/100",
                                            bbPer100,
                                            handsDealt,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StatsKpiTile(
                                    label = "Aggression (AF)",
                                    value = formatAggressionFactor(afValue),
                                    valueColor = PokerColors.Gold,
                                    onInfoClick = {
                                        activeStatInfo = ActiveStatInfo("af", formatAggressionFactor(afValue), afValue, handsDealt)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                StatsKpiTile(
                                    label = "WTSD",
                                    value = formatStatsPct(basics?.wtsd ?: hudPlayer?.wtsd),
                                    onInfoClick = {
                                        val w = basics?.wtsd ?: hudPlayer?.wtsd
                                        activeStatInfo = ActiveStatInfo("wtsd", formatStatsPct(w), w, handsDealt)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StatsKpiTile(
                                    label = "W\$SD", // compliance-allow: standard poker stat acronym W$SD (Won at Showdown)
                                    value = formatStatsPct(basics?.wsd ?: hudPlayer?.wsd),
                                    onInfoClick = {
                                        val w = basics?.wsd ?: hudPlayer?.wsd
                                        activeStatInfo = ActiveStatInfo("wsd", formatStatsPct(w), w, handsDealt)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                StatsKpiTile(
                                    label = "WWSF",
                                    value = formatStatsPct(basics?.wwsf),
                                    onInfoClick = {
                                        activeStatInfo = ActiveStatInfo("wwsf", formatStatsPct(basics?.wwsf), basics?.wwsf, handsDealt)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StatsKpiTile(
                                    label = "AFq",
                                    value = formatStatsPct(basics?.afq),
                                    onInfoClick = {
                                        activeStatInfo = ActiveStatInfo("afq", formatStatsPct(basics?.afq), basics?.afq, handsDealt)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (handsDealt != null) {
                                StatGlossary.smallSampleHint(handsDealt, bbPer100)?.let { hint ->
                                    EarlySampleExplainerBanner(
                                        hint = hint,
                                        onClick = {
                                            activeStatInfo = ActiveStatInfo(
                                                "bb_per_100",
                                                "${formatBbPer100(bbPer100)} BB/100",
                                                bbPer100,
                                                handsDealt,
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        if (isPro) {
                            val tips = intel?.exploitTips.orEmpty()
                            if (tips.isNotEmpty()) {
                                StatsSectionCard(
                                    title = "Historical Tendencies",
                                    leadingIcon = Icons.Default.Lightbulb,
                                    isProBadge = true,
                                ) {
                                    tips.forEach { tip ->
                                        val accent = exploitToneColor(tip.tone, tip.severity)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(PokerColors.DeepBg)
                                                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = tip.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accent,
                                            )
                                            Text(
                                                text = tip.body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PokerColors.TextPrimary.copy(alpha = 0.9f),
                                            )
                                        }
                                    }
                                }
                            }
                            intel?.advanced?.let { adv ->
                                AdvancedStatsGridCard(
                                    title = "Preflop & Postflop Tendencies",
                                    advanced = adv,
                                    isProBadge = true,
                                    onSectionInfoClick = {
                                        activeStatInfo = ActiveStatInfo("preflop_frequencies", handsDealt = handsDealt)
                                    },
                                    onStatInfoClick = { key, formatted, numeric ->
                                        activeStatInfo = ActiveStatInfo(key, formatted, numeric, handsDealt)
                                    },
                                )
                            }
                            intel?.profitSplit?.let { split ->
                                ProfitSplitCard(
                                    split = split,
                                    isProBadge = true,
                                    onSectionInfoClick = {
                                        activeStatInfo = ActiveStatInfo("profit_split", handsDealt = handsDealt)
                                    },
                                    onRowInfoClick = { key, formatted, numeric ->
                                        activeStatInfo = ActiveStatInfo(key, formatted, numeric, handsDealt)
                                    },
                                )
                            }
                            intel?.sizing?.let { sizing ->
                                BetSizingBreakdownCard(
                                    sizing = sizing,
                                    isProBadge = true,
                                    onSectionInfoClick = {
                                        activeStatInfo = ActiveStatInfo("bet_sizing", handsDealt = handsDealt)
                                    },
                                )
                            }
                            if (intel?.byPosition?.isNotEmpty() == true) {
                                PositionBreakdownCard(
                                    rows = intel!!.byPosition,
                                    isProBadge = true,
                                    onSectionInfoClick = {
                                        activeStatInfo = ActiveStatInfo("positions", handsDealt = handsDealt)
                                    },
                                )
                            }
                            if (intel?.byStack?.isNotEmpty() == true) {
                                StackDepthBreakdownCard(
                                    rows = intel!!.byStack,
                                    isProBadge = true,
                                    onSectionInfoClick = {
                                        activeStatInfo = ActiveStatInfo("stack_depth", handsDealt = handsDealt)
                                    },
                                )
                            }
                        } else {
                            StatsLockedTeaserCard(
                                title = "Unlock H2H, Tendencies & Sizing",
                                description = "See Head-to-Head results, Historical Tendencies, 3-Bet/C-Bet splits, Bet Sizing, Position splits, and revealed Showdowns.",
                                ctaLabel = "Upgrade to Table Intel Pro",
                                isProBadge = true,
                                onInfoClick = { activeStatInfo = ActiveStatInfo("preflop_frequencies") },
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
                            title = "Head-to-Head vs You",
                            description = "See hands played together, net Play Chips BB/100, biggest pot won/lost, and mutual tendencies.",
                            ctaLabel = "Upgrade to Table Intel Pro",
                            isProBadge = true,
                            onInfoClick = { activeStatInfo = ActiveStatInfo("h2h") },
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
                                subtitle = "${formatCompactNumber(h2h.handsTogether)}h",
                                leadingIcon = Icons.AutoMirrored.Filled.CompareArrows,
                                isProBadge = true,
                                onInfoClick = {
                                    activeStatInfo = ActiveStatInfo("h2h", "${formatCompactNumber(h2h.handsTogether)} hands", handsDealt = h2h.handsTogether)
                                },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val netChipsStr = (if (h2h.heroNetChips > 0) "+" else "") + formatCompactNumber(h2h.heroNetChips)
                                    StatsKpiTile(
                                        label = "Net Chips",
                                        value = netChipsStr,
                                        valueColor = if (h2h.heroNetChips > 0) PokerColors.SignalGood else if (h2h.heroNetChips < 0) PokerColors.SignalPoor else PokerColors.TextMuted,
                                        onInfoClick = {
                                            activeStatInfo = ActiveStatInfo("h2h_net_chips", netChipsStr, handsDealt = h2h.handsTogether)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatsKpiTile(
                                        label = "Net BB/100",
                                        value = formatBbPer100(h2h.heroNetBbPer100),
                                        valueColor = bbColor(h2h.heroNetBbPer100),
                                        onInfoClick = {
                                            activeStatInfo = ActiveStatInfo(
                                                "bb_per_100",
                                                "${formatBbPer100(h2h.heroNetBbPer100)} BB/100",
                                                h2h.heroNetBbPer100,
                                                h2h.handsTogether,
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatsKpiTile(
                                        label = "Best Won",
                                        value = "+${formatCompactNumber(h2h.biggestPotWon)}",
                                        valueColor = PokerColors.SignalGood,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatsKpiTile(
                                        label = "Worst Lost",
                                        value = formatCompactNumber(-kotlin.math.abs(h2h.biggestPotLost)),
                                        valueColor = PokerColors.SignalPoor,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatsKpiTile(
                                        label = "3-Bet vs",
                                        value = formatStatsPct(h2h.hero3betVsPct),
                                        onInfoClick = {
                                            activeStatInfo = ActiveStatInfo("h2h_3bet", formatStatsPct(h2h.hero3betVsPct), h2h.hero3betVsPct, h2h.handsTogether)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatsKpiTile(
                                        label = "C-Bet Win",
                                        value = formatStatsPct(h2h.heroCbetWinPct),
                                        onInfoClick = {
                                            activeStatInfo = ActiveStatInfo("h2h_cbet_win", formatStatsPct(h2h.heroCbetWinPct), h2h.heroCbetWinPct, h2h.handsTogether)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatsKpiTile(
                                        label = "V Bluff",
                                        value = formatStatsPct(h2h.villainRiverBluffPct),
                                        onInfoClick = {
                                            activeStatInfo = ActiveStatInfo("river_bluff", formatStatsPct(h2h.villainRiverBluffPct), h2h.villainRiverBluffPct, h2h.handsTogether)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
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
                            title = "Recent Showdowns",
                            description = "Review this player's publicly revealed showdown hands and sizing lines with Table Intel Pro.",
                            ctaLabel = "Upgrade to Table Intel Pro",
                            isProBadge = true,
                            onInfoClick = { activeStatInfo = ActiveStatInfo("recent_showdowns") },
                            onUpgrade = onOpenPaywall,
                        )
                    } else {
                        val samples = intel?.showdowns.orEmpty()
                        StatsSectionCard(
                            title = "Recent Showdowns",
                            subtitle = "${samples.size} revealed",
                            leadingIcon = Icons.Default.Favorite,
                            isProBadge = true,
                            onInfoClick = {
                                activeStatInfo = ActiveStatInfo("recent_showdowns", handsDealt = handsDealt)
                            },
                        ) {
                            if (samples.isEmpty()) {
                                Text(
                                    text = "No revealed showdowns recorded yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PokerColors.TextMuted,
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
                }
                3 -> {
                    StatsSectionCard(
                        title = "Private Note (only visible to you)",
                        leadingIcon = Icons.Default.NoteAlt,
                    ) {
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
                if (canManageCoHosts) {
                    OutlinedButton(
                        onClick = onToggleCoHost,
                        enabled = !coHostBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = if (isCoHost) "Remove Co-Host" else "Make Co-Host",
                            color = PokerColors.Gold,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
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
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Force Sit Out", color = PokerColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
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

    activeStatInfo?.let { info ->
        StatInfoBottomSheet(
            info = info,
            onOpenFullGuide = {
                activeStatInfo = null
                showStatGuide = true
            },
            onDismiss = { activeStatInfo = null },
        )
    }

    if (showStatGuide) {
        StatGuideBottomSheet(onDismiss = { showStatGuide = false })
    }
}
