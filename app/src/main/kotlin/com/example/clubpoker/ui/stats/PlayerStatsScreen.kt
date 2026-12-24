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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.ClubSummary
import com.example.clubpoker.data.MyStatsResponse
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.RemoteConfig
import com.example.clubpoker.data.StatGlossary
import com.example.clubpoker.data.StatsEntitlement
import com.example.clubpoker.data.TournamentCareerStats
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.formatAggressionFactor
import com.example.clubpoker.data.formatBbPer100
import com.example.clubpoker.data.formatCompactNumber
import com.example.clubpoker.data.formatStatsPct
import com.example.clubpoker.data.formatStatsTierLabel
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.userFriendlyMessage
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.ui.common.PokerStateCard
import com.example.clubpoker.ui.common.ScreenStateKind
import com.example.clubpoker.ui.common.TopBannerTone
import com.example.clubpoker.ui.common.TopMessageBanner
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

private val FORMAT_OPTIONS = listOf("all" to "All", "cash" to "Cash", "tournament" to "Tournament")
internal val STATS_VARIANT_OPTIONS = listOf("all" to "All", "Nlh" to "NLH", "Plo4" to "PLO4")

internal fun filterActiveStatsClubs(clubs: List<ClubSummary>): List<ClubSummary> =
    clubs.filter { it.isActive && it.clubId > 0L }.distinctBy { it.clubId }

internal fun resolveSelectedStatsClubId(selectedClubId: Long?, availableClubs: List<ClubSummary>): Long? =
    selectedClubId?.takeIf { id -> availableClubs.any { it.clubId == id } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerStatsScreen(
    api: PokerApiClient,
    session: UserSession,
    remoteConfig: RemoteConfig,
    clubs: List<ClubSummary> = emptyList(),
    onOpenBilling: () -> Unit = {},
    onPlayHand: (() -> Unit)? = null,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val fourColorDeck = remember(context) { UserPreferencesStore(context).loadDisplayPrefs().fourColorDeck }

    var selectedFormat by remember { mutableStateOf("all") }
    var selectedVariant by remember { mutableStateOf("all") }
    val cachedStatsClubs = remember(session.userId, session.serverUrl) {
        ScreenDataCache.getStatsClubs(session.serverUrl, session.userId)
    }
    var fetchedClubs by remember(session.userId, session.serverUrl) {
        mutableStateOf(cachedStatsClubs)
    }
    val availableClubs = remember(clubs, fetchedClubs) { filterActiveStatsClubs(fetchedClubs ?: clubs) }
    var selectedClubId by remember(session.userId, session.serverUrl) { mutableStateOf<Long?>(null) }
    val initialStats = remember(session.userId, session.serverUrl) {
        ScreenDataCache.getPlayerStats(session.serverUrl, session.userId, "all", "all", null)
    }
    val initialEntitlement = remember(session.userId, session.serverUrl) {
        ScreenDataCache.getStatsEntitlement(session.serverUrl, session.userId)
    }
    var stats by remember(session.userId, session.serverUrl) { mutableStateOf(initialStats) }
    var entitlement by remember(session.userId, session.serverUrl) { mutableStateOf(initialEntitlement) }
    var loading by remember(session.userId, session.serverUrl) { mutableStateOf(initialStats == null) }
    var refreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var noticeMsg by remember { mutableStateOf<String?>(null) }
    var showPaywall by remember { mutableStateOf(false) }
    var activeStatInfo by remember { mutableStateOf<ActiveStatInfo?>(null) }
    var showStatGuide by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    suspend fun loadData(userPull: Boolean = false, reloadClubs: Boolean = false) {
        val reqFormat = selectedFormat
        val reqVariant = selectedVariant
        val reqClubId = selectedClubId
        val cachedForFilter = ScreenDataCache.getPlayerStats(
            serverUrl = session.serverUrl,
            userId = session.userId,
            format = reqFormat,
            variant = reqVariant,
            clubId = reqClubId,
        )
        if (!userPull && cachedForFilter != null) {
            stats = cachedForFilter
        }
        if (userPull) refreshing = true else if (stats == null) loading = true
        errorMsg = null
        coroutineScope {
            val statsDef = async {
                api.getMyStats(
                    serverUrl = session.serverUrl,
                    token = session.accessToken,
                    clubId = reqClubId,
                    variant = reqVariant,
                    format = reqFormat,
                )
            }
            val entDef = async {
                api.getStatsEntitlement(session.serverUrl, session.accessToken)
            }
            val clubsDef = if (reloadClubs || fetchedClubs == null) {
                async { api.listClubs(session.serverUrl, session.accessToken) }
            } else {
                null
            }
            val statsRes = statsDef.await()
            val entRes = entDef.await()
            val clubsRes = clubsDef?.await()
            statsRes
                .onSuccess { loaded ->
                    ScreenDataCache.putPlayerStats(
                        serverUrl = session.serverUrl,
                        userId = session.userId,
                        format = reqFormat,
                        variant = reqVariant,
                        clubId = reqClubId,
                        stats = loaded,
                    )
                    if (selectedFormat == reqFormat && selectedVariant == reqVariant && selectedClubId == reqClubId) {
                        stats = loaded
                    }
                }
                .onFailure {
                    if (selectedFormat == reqFormat && selectedVariant == reqVariant && selectedClubId == reqClubId) {
                        errorMsg = it.userFriendlyMessage("Unable to load player stats.")
                    }
                }
            entRes.onSuccess { loaded ->
                entitlement = loaded
                ScreenDataCache.putStatsEntitlement(session.serverUrl, session.userId, loaded)
            }
            clubsRes?.onSuccess { fetched ->
                val active = filterActiveStatsClubs(fetched)
                fetchedClubs = active
                ScreenDataCache.putStatsClubs(session.serverUrl, session.userId, active)
                val nextSelected = resolveSelectedStatsClubId(selectedClubId, active)
                if (nextSelected != selectedClubId) {
                    selectedClubId = nextSelected
                }
            }
        }
        loading = false
        refreshing = false
    }

    LaunchedEffect(selectedFormat, selectedVariant, selectedClubId, reloadNonce, session.userId, session.serverUrl) {
        loadData(userPull = false)
    }

    val isPro = entitlement?.isPro ?: stats?.isPro ?: false
    val proLocked = stats?.proLocked ?: !isPro

    Scaffold(
        containerColor = PokerColors.DeepBg,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PokerColors.SurfaceDark),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = PokerColors.TextPrimary,
                            )
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "My Stats",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.TextPrimary,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isPro) PokerColors.Gold.copy(alpha = 0.2f) else PokerColors.SurfaceElevated)
                                        .border(
                                            1.dp,
                                            if (isPro) PokerColors.Gold else PokerColors.TextMuted.copy(alpha = 0.4f),
                                            RoundedCornerShape(999.dp),
                                        )
                                        .clickable { showPaywall = true }
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = if (isPro) "PRO" else "FREE",
                                        color = if (isPro) PokerColors.Gold else PokerColors.TextMuted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            Text(
                                text = "Play Chips • Virtual Chip Win Rate (BB/100)",
                                fontSize = 10.sp,
                                color = PokerColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.Gold.copy(alpha = 0.14f))
                                .border(1.dp, PokerColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .clickable { showStatGuide = true }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Open stat guide",
                                tint = PokerColors.Gold,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Guide",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PokerColors.Gold,
                            )
                        }
                        IconButton(onClick = { scope.launch { loadData(userPull = false, reloadClubs = true) } }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh stats",
                                tint = PokerColors.TextPrimary,
                            )
                        }
                    },
                )
                HorizontalDivider(color = PokerColors.SurfaceElevated)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (errorMsg != null || noticeMsg != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TopMessageBanner(
                        message = noticeMsg,
                        tone = TopBannerTone.SUCCESS,
                        onDismiss = { noticeMsg = null },
                    )
                    TopMessageBanner(
                        message = errorMsg,
                        tone = TopBannerTone.ERROR,
                        onDismiss = { errorMsg = null },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { loadData(userPull = true, reloadClubs = true) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Format & Variant Filters
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FORMAT_OPTIONS.forEach { (key, label) ->
                                        FilterChip(
                                            selected = selectedFormat == key,
                                            onClick = { selectedFormat = key },
                                            label = { Text(label, fontSize = 12.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PokerColors.Gold.copy(alpha = 0.22f),
                                                selectedLabelColor = PokerColors.Gold,
                                                labelColor = PokerColors.TextMuted,
                                            ),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    STATS_VARIANT_OPTIONS.forEach { (key, label) ->
                                        FilterChip(
                                            selected = selectedVariant == key,
                                            onClick = { selectedVariant = key },
                                            label = { Text(label, fontSize = 12.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PokerColors.EmeraldAction.copy(alpha = 0.35f),
                                                selectedLabelColor = PokerColors.SignalGood,
                                                labelColor = PokerColors.TextMuted,
                                            ),
                                        )
                                    }
                                }
                                if (availableClubs.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        FilterChip(
                                            selected = selectedClubId == null,
                                            onClick = { selectedClubId = null },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Groups,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            },
                                            label = { Text("All Clubs", fontSize = 12.sp, maxLines = 1) },
                                            modifier = Modifier.testTag("stats_club_chip_all"),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PokerColors.Gold.copy(alpha = 0.22f),
                                                selectedLabelColor = PokerColors.Gold,
                                                selectedLeadingIconColor = PokerColors.Gold,
                                                labelColor = PokerColors.TextMuted,
                                                iconColor = PokerColors.TextMuted,
                                            ),
                                        )
                                        availableClubs.forEach { club ->
                                            FilterChip(
                                                selected = selectedClubId == club.clubId,
                                                onClick = { selectedClubId = club.clubId },
                                                label = {
                                                    Text(
                                                        text = club.name,
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.widthIn(max = 180.dp),
                                                    )
                                                },
                                                modifier = Modifier.testTag("stats_club_chip_${club.clubId}"),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = PokerColors.Gold.copy(alpha = 0.22f),
                                                    selectedLabelColor = PokerColors.Gold,
                                                    labelColor = PokerColors.TextMuted,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Pro Status / Upgrade Banner Card
                        item {
                            ProStatusBannerCard(
                                entitlement = entitlement,
                                isPro = isPro,
                                proTrialDays = remoteConfig.stats.proTrialDays,
                                onOpenPaywall = { showPaywall = true },
                            )
                        }

                        val data = stats
                        if (loading && data == null) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    DelayedLoadingSpinner(visible = true)
                                }
                            }
                        } else if (data == null && !errorMsg.isNullOrBlank()) {
                            item {
                                PokerStateCard(
                                    kind = ScreenStateKind.ERROR,
                                    title = "Couldn't Load Stats",
                                    message = errorMsg!!,
                                    retryLabel = "Retry",
                                    onRetry = { scope.launch { loadData(userPull = false, reloadClubs = true) } },
                                )
                            }
                        } else if (data == null) {
                            item {
                                PokerStateCard(
                                    kind = ScreenStateKind.EMPTY,
                                    title = "No Stats Yet",
                                    message = "Play a few hands at a club table to unlock your Play Chips career overview, archetype, and leak insights.",
                                    ctaLabel = "Play a Hand",
                                    onCta = { (onPlayHand ?: onBack)() },
                                )
                            }
                        } else {
                            val selectedClubName = selectedClubId?.let { id ->
                                availableClubs.firstOrNull { it.clubId == id }?.name
                            }
                            // Unified Career Overview (Archetype + Sample Confidence + 2x4 KPIs)
                            item {
                                StatsSectionCard(
                                    title = "Career Overview",
                                    subtitle = selectedClubName ?: "Play Chips • No Cash Value",
                                    leadingIcon = Icons.Default.Speed,
                                    onInfoClick = {
                                        activeStatInfo = ActiveStatInfo(
                                            key = "bb_per_100",
                                            currentValue = "${formatBbPer100(data.basics.bbPer100)} BB/100",
                                            numericValue = data.basics.bbPer100,
                                            handsDealt = data.handsDealt,
                                        )
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ArchetypePill(
                                            label = data.archetype.label,
                                            key = data.archetype.key,
                                            onClick = {
                                                activeStatInfo = ActiveStatInfo(
                                                    key = "archetype",
                                                    currentValue = data.archetype.label,
                                                    handsDealt = data.handsDealt,
                                                )
                                            },
                                        )
                                        SampleConfidenceBadge(
                                            confidence = data.sampleConfidence,
                                            handsDealt = data.handsDealt,
                                            onClick = {
                                                activeStatInfo = ActiveStatInfo(
                                                    key = "sample_confidence",
                                                    currentValue = "${formatCompactNumber(data.handsDealt)} hands",
                                                    handsDealt = data.handsDealt,
                                                )
                                            },
                                        )
                                    }
                                    if (data.archetype.summary.isNotBlank()) {
                                        Text(
                                            text = data.archetype.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PokerColors.TextMuted,
                                        )
                                    }
                                    val minHands = remoteConfig.stats.minHandsForArchetype.coerceAtLeast(1)
                                    if (data.handsDealt < minHands.toLong()) {
                                        val clampedHands = data.handsDealt.coerceIn(0L, minHands.toLong())
                                        val unlockProgress = (clampedHands.toFloat() / minHands.toFloat()).coerceIn(0f, 1f)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(PokerColors.DeepBg)
                                                .border(1.dp, PokerColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "$clampedHands / $minHands hands to unlock Archetype & Leaks",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = PokerColors.Gold,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Button(
                                                    onClick = {
                                                        (onPlayHand ?: onBack)()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = PokerColors.Gold,
                                                        contentColor = Color(0xFF1A1405),
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .height(30.dp)
                                                        .testTag("stats_play_hand_btn"),
                                                ) {
                                                    Text(
                                                        text = "Play a Hand",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                    )
                                                }
                                            }
                                            LinearProgressIndicator(
                                                progress = { unlockProgress },
                                                color = PokerColors.Gold,
                                                trackColor = PokerColors.SurfaceElevated,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(999.dp)),
                                            )
                                        }
                                    }

                                    StatGuideHintRow()

                                    StatsHandsSummaryTile(
                                        handsDealt = data.handsDealt,
                                        confidence = data.sampleConfidence,
                                        onInfoClick = {
                                            activeStatInfo = ActiveStatInfo(
                                                key = "hands",
                                                currentValue = "${formatCompactNumber(data.handsDealt)} hands",
                                                handsDealt = data.handsDealt,
                                            )
                                        },
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StatsKpiTile(
                                            label = "VPIP",
                                            value = formatStatsPct(data.basics.vpip),
                                            onInfoClick = {
                                                activeStatInfo = ActiveStatInfo("vpip", formatStatsPct(data.basics.vpip), data.basics.vpip, data.handsDealt)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        StatsKpiTile(
                                            label = "PFR",
                                            value = formatStatsPct(data.basics.pfr),
                                            onInfoClick = {
                                                activeStatInfo = ActiveStatInfo("pfr", formatStatsPct(data.basics.pfr), data.basics.pfr, data.handsDealt)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StatsKpiTile(
                                            label = "Virtual Chip Win Rate",
                                            value = formatBbPer100(data.basics.bbPer100),
                                            valueColor = bbColor(data.basics.bbPer100),
                                            sublabel = "BB/100 • No Cash Value",
                                            onInfoClick = {
                                                activeStatInfo = ActiveStatInfo(
                                                    "bb_per_100",
                                                    "${formatBbPer100(data.basics.bbPer100)} BB/100",
                                                    data.basics.bbPer100,
                                                    data.handsDealt,
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        StatsKpiTile(
                                            label = "Aggression (AF)",
                                            value = formatAggressionFactor(data.basics.af),
                                            valueColor = PokerColors.Gold,
                                            sublabel = "Bets + Raises ÷ Calls",
                                            onInfoClick = {
                                                activeStatInfo = ActiveStatInfo("af", formatAggressionFactor(data.basics.af), data.basics.af, data.handsDealt)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StatsKpiTile(
                                            label = "WTSD",
                                            value = formatStatsPct(data.basics.wtsd),
                                            onInfoClick = {
                                                activeStatInfo = ActiveStatInfo("wtsd", formatStatsPct(data.basics.wtsd), data.basics.wtsd, data.handsDealt)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        StatsKpiTile(
                                            label = "W\$SD", // compliance-allow: standard poker stat acronym W$SD (Won at Showdown)
                                            value = formatStatsPct(data.basics.wsd),
                                            onInfoClick = {
                                                activeStatInfo = ActiveStatInfo("wsd", formatStatsPct(data.basics.wsd), data.basics.wsd, data.handsDealt)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StatsKpiTile(
                                            label = "WWSF",
                                            value = formatStatsPct(data.basics.wwsf),
                                            onInfoClick = {
                                                activeStatInfo = ActiveStatInfo("wwsf", formatStatsPct(data.basics.wwsf), data.basics.wwsf, data.handsDealt)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        StatsKpiTile(
                                            label = "AFq",
                                            value = formatStatsPct(data.basics.afq),
                                            onInfoClick = {
                                                activeStatInfo = ActiveStatInfo("afq", formatStatsPct(data.basics.afq), data.basics.afq, data.handsDealt)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    StatGlossary.smallSampleHint(data.handsDealt, data.basics.bbPer100)?.let { hint ->
                                        EarlySampleExplainerBanner(
                                            hint = hint,
                                            onClick = {
                                                activeStatInfo = ActiveStatInfo(
                                                    key = "bb_per_100",
                                                    currentValue = "${formatBbPer100(data.basics.bbPer100)} BB/100",
                                                    numericValue = data.basics.bbPer100,
                                                    handsDealt = data.handsDealt,
                                                )
                                            },
                                        )
                                    }
                                }
                            }

                            // Profit Split (Showdown vs Non-Showdown)
                            item {
                                if (!proLocked && data.profitSplit != null) {
                                    ProfitSplitCard(
                                        split = data.profitSplit,
                                        isProBadge = true,
                                        onSectionInfoClick = {
                                            activeStatInfo = ActiveStatInfo("profit_split", handsDealt = data.handsDealt)
                                        },
                                        onRowInfoClick = { key, formatted, numeric ->
                                            activeStatInfo = ActiveStatInfo(key, formatted, numeric, data.handsDealt)
                                        },
                                    )
                                } else {
                                    StatsLockedTeaserCard(
                                        title = "Showdown vs Non-Showdown",
                                        description = "Separate your showdown Play Chips win rate from non-showdown pressure.",
                                        isProBadge = true,
                                        onInfoClick = { activeStatInfo = ActiveStatInfo("profit_split") },
                                        onUpgrade = { showPaywall = true },
                                    )
                                }
                            }

                            // Preflop / Postflop & Bet Sizing
                            item {
                                if (!proLocked && data.advanced != null) {
                                    AdvancedStatsGridCard(
                                        title = "Preflop & Postflop Tendencies",
                                        advanced = data.advanced,
                                        isProBadge = true,
                                        onSectionInfoClick = {
                                            activeStatInfo = ActiveStatInfo("preflop_frequencies", handsDealt = data.handsDealt)
                                        },
                                        onStatInfoClick = { key, formatted, numeric ->
                                            activeStatInfo = ActiveStatInfo(key, formatted, numeric, data.handsDealt)
                                        },
                                    )
                                } else {
                                    StatsLockedTeaserCard(
                                        title = "Preflop, Postflop & Bet Sizing",
                                        description = "Track 3-Bet, Fold to C-Bet, Turn Barrel, River Bluff, and sizing buckets across your Play Chips hands.",
                                        isProBadge = true,
                                        onInfoClick = { activeStatInfo = ActiveStatInfo("preflop_frequencies") },
                                        onUpgrade = { showPaywall = true },
                                    )
                                }
                            }

                            if (!proLocked && data.sizing != null) {
                                item {
                                    BetSizingBreakdownCard(
                                        sizing = data.sizing,
                                        isProBadge = true,
                                        onSectionInfoClick = {
                                            activeStatInfo = ActiveStatInfo("bet_sizing", handsDealt = data.handsDealt)
                                        },
                                    )
                                }
                            }

                            // Positional Grid (EP/MP/CO/BTN/SB/BB)
                            item {
                                if (!proLocked) {
                                    PositionBreakdownCard(
                                        rows = data.byPosition,
                                        isProBadge = true,
                                        onSectionInfoClick = {
                                            activeStatInfo = ActiveStatInfo("positions", handsDealt = data.handsDealt)
                                        },
                                    )
                                } else {
                                    StatsLockedTeaserCard(
                                        title = "Positional Breakdown",
                                        description = "Compare VPIP, PFR, 3-Bet, and Virtual Chip Win Rate (BB/100) from every seat (EP / MP / CO / BTN / SB / BB).",
                                        isProBadge = true,
                                        onInfoClick = { activeStatInfo = ActiveStatInfo("positions") },
                                        onUpgrade = { showPaywall = true },
                                    )
                                }
                            }

                            // Stack-Depth Splits
                            item {
                                if (!proLocked) {
                                    StackDepthBreakdownCard(
                                        rows = data.byStack,
                                        isProBadge = true,
                                        onSectionInfoClick = {
                                            activeStatInfo = ActiveStatInfo("stack_depth", handsDealt = data.handsDealt)
                                        },
                                    )
                                } else {
                                    StatsLockedTeaserCard(
                                        title = "Stack-Depth Splits",
                                        description = "Measure how your play shifts from short stacks (<15 BB) to deep Play Chips games (100+ BB).",
                                        isProBadge = true,
                                        onInfoClick = { activeStatInfo = ActiveStatInfo("stack_depth") },
                                        onUpgrade = { showPaywall = true },
                                    )
                                }
                            }

                            // Tournament Career Card (Always visible)
                            item {
                                TournamentCareerCard(
                                    career = data.tournamentCareer,
                                    onInfoClick = { key, currentVal ->
                                        activeStatInfo = ActiveStatInfo(key, currentVal)
                                    },
                                )
                            }

                            // Top Leaks Card
                            item {
                                if (!proLocked) {
                                    StatsSectionCard(
                                        title = "Top Leaks",
                                        subtitle = "Auto-detected",
                                        leadingIcon = Icons.Default.Warning,
                                        isProBadge = true,
                                        onInfoClick = {
                                            activeStatInfo = ActiveStatInfo("top_leaks", handsDealt = data.handsDealt)
                                        },
                                    ) {
                                        if (data.leaks.isEmpty()) {
                                            Text(
                                                text = "No major leaks flagged in this sample yet. Keep building hand volume!",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PokerColors.TextMuted,
                                            )
                                        } else {
                                            data.leaks.forEach { leak ->
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(PokerColors.SignalFair.copy(alpha = 0.08f))
                                                        .border(1.dp, PokerColors.SignalFair.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                                        .padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = leak.title,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = PokerColors.SignalFair,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        if (leak.estimatedImpact.isNotBlank()) {
                                                            Text(
                                                                text = leak.estimatedImpact,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = PokerColors.Gold,
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = leak.body,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = PokerColors.TextPrimary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    StatsLockedTeaserCard(
                                        title = "Top Leaks Finder",
                                        description = "Surface actionable leaks with estimated BB/100 impact from your Play Chips history.",
                                        isProBadge = true,
                                        onInfoClick = { activeStatInfo = ActiveStatInfo("top_leaks") },
                                        onUpgrade = { showPaywall = true },
                                    )
                                }
                            }

                            // Recent Showdowns List
                            item {
                                if (!proLocked) {
                                    StatsSectionCard(
                                        title = "Recent Showdowns",
                                        subtitle = "${data.showdowns.size} revealed",
                                        leadingIcon = Icons.Default.Favorite,
                                        isProBadge = true,
                                        onInfoClick = {
                                            activeStatInfo = ActiveStatInfo("recent_showdowns", handsDealt = data.handsDealt)
                                        },
                                    ) {
                                        if (data.showdowns.isEmpty()) {
                                            Text(
                                                text = "No revealed showdown hands yet in this filter.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PokerColors.TextMuted,
                                            )
                                        } else {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                data.showdowns.forEach { sample ->
                                                    ShowdownSampleRow(sample = sample, fourColorDeck = fourColorDeck)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    StatsLockedTeaserCard(
                                        title = "Recent Revealed Showdowns",
                                        description = "Review your publicly revealed showdown hands with board textures and Play Chips results.",
                                        isProBadge = true,
                                        onInfoClick = { activeStatInfo = ActiveStatInfo("recent_showdowns") },
                                        onUpgrade = { showPaywall = true },
                                    )
                                }
                            }
                        }

                        // Compliance Footer
                        item {
                            Text(
                                text = stats?.complianceNotice?.takeIf { it.isNotBlank() }
                                    ?: "Play Chips • Virtual Chip Win Rate (BB/100) • No Cash Value",
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.TextMuted.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPaywall) {
        StatsProPaywallSheet(
            remoteStatsConfig = remoteConfig.stats,
            initialEntitlement = entitlement,
            onLoadEntitlement = { api.getStatsEntitlement(session.serverUrl, session.accessToken) },
            onLoadWalletCentiCredits = { api.getWalletCentiCredits(session.serverUrl, session.accessToken) },
            onStartTrial = { api.startStatsTrial(session.serverUrl, session.accessToken) },
            onRedeemPass = { passKind, idemKey ->
                api.redeemStatsPass(session.serverUrl, session.accessToken, passKind, idemKey)
            },
            onOpenBilling = onOpenBilling,
            onEntitlementUpdated = { updated ->
                entitlement = updated
                noticeMsg = "Table Intel Pro updated (${formatStatsTierLabel(updated.tier)})."
                reloadNonce++
            },
            onDismiss = { showPaywall = false },
        )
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

@Composable
private fun ProStatusBannerCard(
    entitlement: StatsEntitlement?,
    isPro: Boolean,
    proTrialDays: Int,
    onOpenPaywall: () -> Unit,
) {
    val expiry = formatStatsExpiryTimestamp(entitlement?.expiresAtSecs)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenPaywall() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPro) PokerColors.EmeraldAction.copy(alpha = 0.16f) else PokerColors.SurfaceDark,
        ),
        border = BorderStroke(1.dp, if (isPro) PokerColors.Gold else PokerColors.GoldSoft),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = PokerColors.Gold,
                    modifier = Modifier.size(22.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isPro) {
                            "Table Intel Pro • ${formatStatsTierLabel(entitlement?.tier ?: "trial")}"
                        } else {
                            "Upgrade to Table Intel Pro"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isPro) PokerColors.Gold else PokerColors.TextPrimary,
                    )
                    Text(
                        text = when {
                            isPro && !expiry.isNullOrBlank() -> "Active — $expiry. Tap to extend."
                            isPro -> "All advanced analytics & scouting unlocked."
                            entitlement?.trialAvailable == true -> "Start your $proTrialDays-day free trial or use Hosting Credits."
                            else -> "Unlock leaks, splits, Vs You & written notes."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
            }
            if (!isPro) {
                Button(
                    onClick = onOpenPaywall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1405),
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("stats_unlock_pass_btn"),
                ) {
                    Text(
                        text = if (entitlement?.trialAvailable == true) "Try Free" else "Upgrade",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun TournamentCareerCard(
    career: TournamentCareerStats,
    onInfoClick: (key: String, currentValue: String?) -> Unit,
) {
    StatsSectionCard(
        title = "Tournament Career",
        subtitle = "Play Chips • No Cash Value",
        leadingIcon = Icons.Default.EmojiEvents,
        onInfoClick = { onInfoClick("tournament_career", "${career.tournamentsPlayed} played") },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatsKpiTile(
                label = "Played",
                value = career.tournamentsPlayed.toString(),
                onInfoClick = { onInfoClick("tournament_career", career.tournamentsPlayed.toString()) },
                modifier = Modifier.weight(1f),
            )
            StatsKpiTile(
                label = "Wins",
                value = career.wins.toString(),
                valueColor = PokerColors.Gold,
                onInfoClick = { onInfoClick("wins", career.wins.toString()) },
                modifier = Modifier.weight(1f),
            )
            StatsKpiTile(
                label = "ITM%",
                value = formatStatsPct(career.itmPct),
                sublabel = "${career.itmCount} finishes",
                onInfoClick = { onInfoClick("itm", formatStatsPct(career.itmPct)) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatsKpiTile(
                label = "Chip Prizes",
                value = formatCompactNumber(career.totalPayoutChips),
                valueColor = PokerColors.SignalGood,
                sublabel = "Play Chips",
                onInfoClick = { onInfoClick("chip_prizes", formatCompactNumber(career.totalPayoutChips)) },
                modifier = Modifier.weight(1f),
            )
            StatsKpiTile(
                label = "KOs",
                value = career.totalKnockouts.toString(),
                onInfoClick = { onInfoClick("kos", career.totalKnockouts.toString()) },
                modifier = Modifier.weight(1f),
            )
            StatsKpiTile(
                label = "Bounties",
                value = formatCompactNumber(career.bountiesWonChips),
                onInfoClick = { onInfoClick("bounties", formatCompactNumber(career.bountiesWonChips)) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val avgText = career.avgFinishRank?.let { String.format(Locale.US, "#%.1f", it) } ?: "—"
            val rebuyAddonText = "${career.totalRebuys} / ${career.totalAddons}"
            StatsKpiTile(
                label = "Avg Finish",
                value = avgText,
                onInfoClick = { onInfoClick("avg_rank", avgText) },
                modifier = Modifier.weight(1f),
            )
            StatsKpiTile(
                label = "Entries",
                value = career.totalEntries.toString(),
                onInfoClick = { onInfoClick("entries", career.totalEntries.toString()) },
                modifier = Modifier.weight(1f),
            )
            StatsKpiTile(
                label = "Rebuys / Add",
                value = rebuyAddonText,
                onInfoClick = { onInfoClick("rebuys_addons", rebuyAddonText) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
