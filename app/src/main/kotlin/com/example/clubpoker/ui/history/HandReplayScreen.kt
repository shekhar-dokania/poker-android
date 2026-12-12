package com.example.clubpoker.ui.history

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.ui.common.PokerAvatarBadge
import com.example.clubpoker.ui.table.PlayingCardView
import com.example.clubpoker.ui.table.computeSeatRingGeometry
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandReplayScreen(
    api: PokerApiClient,
    session: UserSession,
    handId: Long,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val fourColorDeck = remember(context) { UserPreferencesStore(context).loadDisplayPrefs().fourColorDeck }
    var replay by remember { mutableStateOf<HandReplayView?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showTextLog by remember { mutableStateOf(false) }

    var stepIndex by remember(handId) { mutableIntStateOf(0) }
    var isPlaying by remember(handId) { mutableStateOf(false) }
    var fastSpeed by remember(handId) { mutableStateOf(false) }

    val totalSteps = replay?.timeline?.size ?: 0

    LaunchedEffect(isPlaying, stepIndex, totalSteps, fastSpeed) {
        if (isPlaying && totalSteps > 0) {
            if (stepIndex >= totalSteps) {
                isPlaying = false
            } else {
                delay(if (fastSpeed) 550L else 1100L)
                if (stepIndex < totalSteps) {
                    stepIndex += 1
                } else {
                    isPlaying = false
                }
            }
        }
    }

    fun loadReplay() {
        scope.launch {
            loading = true
            errorMessage = null
            api.getHandReplay(session.serverUrl, session.accessToken, handId)
                .onSuccess { loaded ->
                    replay = loaded
                    stepIndex = 0
                    isPlaying = loaded.timeline.isNotEmpty()
                }
                .onFailure { err ->
                    errorMessage = err.message ?: "Failed to load hand replay"
                }
            loading = false
        }
    }

    LaunchedEffect(handId, session.accessToken, session.serverUrl) {
        loadReplay()
    }

    Scaffold(
        containerColor = PokerColors.DeepBg,
        topBar = {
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
                    Column {
                        Text(
                            text = "Hand #$handId Replay",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val r = replay
                        Text(
                            text = if (r != null) {
                                "${r.variant.uppercase()} • ${r.smallBlind}/${r.bigBlind} • Pot ${r.totalPot}"
                            } else {
                                "Loading hand..."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.Gold,
                        )
                    }
                },
                actions = {
                    if (replay != null) {
                        IconButton(onClick = { showShareSheet = true }) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share hand",
                                tint = PokerColors.Gold,
                            )
                        }
                    }
                    IconButton(onClick = { loadReplay() }, enabled = !loading) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = PokerColors.TextMuted,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0x33B22A30)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = Color(0xFFFFB4AB),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { loadReplay() }) {
                            Text("Retry", color = PokerColors.Gold)
                        }
                    }
                }
            }

            if (loading && replay == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PokerColors.Gold)
                }
            } else {
                val r = replay
                if (r != null) {
                    val frame = remember(r, stepIndex) { computeReplayFrame(r, stepIndex) }

                    // 1. Top Winner Tile: Who won + Winning Hand (+ both boards when Run It Twice)
                    val isRunItTwice = !r.boardB.isNullOrEmpty()
                    val winnerHeadline = when {
                        r.winnerNames.isNotEmpty() -> {
                            val names = r.winnerNames.joinToString(" & ")
                            if (r.winnerNames.size > 1) "Split Pot: $names" else "$names won ${r.totalPot}"
                        }
                        else -> {
                            val top = r.participants.maxByOrNull { it.netDelta }
                            if (top != null && top.netDelta > 0L) "${top.displayName} won ${r.totalPot}" else "Pot ${r.totalPot}"
                        }
                    }
                    val winningHandLabel = r.winningHand.ifBlank { "Hand complete" }

                    val run1WinnerNames = r.boardAWinnerNames.ifEmpty { r.winnerNames }
                    val run1Winner = r.participants.firstOrNull { p ->
                        run1WinnerNames.any { it.equals(p.displayName, ignoreCase = true) }
                    } ?: r.participants.maxByOrNull { it.netDelta }
                    val run1HoleCards = run1Winner?.holeCards
                        ?.takeIf { it.any { c -> c != null } }
                        ?: r.participants.firstOrNull { it.userId == session.userId }?.holeCards.orEmpty()
                    val run1OwnerSeat = if (run1Winner?.holeCards?.any { it != null } == true) {
                        run1Winner.seat
                    } else {
                        r.participants.firstOrNull { it.userId == session.userId }?.seat
                    }

                    val run2WinnerNames = r.boardBWinnerNames
                    val run2Winner = if (isRunItTwice) {
                        r.participants.firstOrNull { p ->
                            run2WinnerNames.any { it.equals(p.displayName, ignoreCase = true) }
                        } ?: run1Winner
                    } else null
                    val run2HoleCards = run2Winner?.holeCards
                        ?.takeIf { it.any { c -> c != null } }
                        ?: run1HoleCards
                    val run2OwnerSeat = if (isRunItTwice && run2Winner?.holeCards?.any { it != null } == true) {
                        run2Winner.seat
                    } else null

                    val shownWinnerSeats = setOfNotNull(run1OwnerSeat, run2OwnerSeat)
                    val otherVisibleHands = remember(r.participants, shownWinnerSeats) {
                        r.participants
                            .filter { p -> p.seat !in shownWinnerSeats && p.holeCards.any { it != null } }
                            .sortedByDescending { it.netDelta }
                    }
                    val seatShowdownCategory = remember(r.timeline) {
                        r.timeline
                            .mapNotNull { ev ->
                                val s = ev.seat
                                val c = ev.category?.takeIf { it.isNotBlank() }
                                if (ev.kind == "showdown" && s != null && c != null) s to c else null
                            }
                            .toMap()
                    }
                    val compactTileCards = run1HoleCards.size + r.boardA.size > 7
                    val tileCardW = if (compactTileCards) 24.dp else 28.dp
                    val tileCardH = if (compactTileCards) 34.dp else 40.dp

                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.FeltEdge),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(16.dp)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = winnerHeadline,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PokerColors.Gold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (isRunItTwice) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x33D9B25F))
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = "RUN IT TWICE",
                                                color = PokerColors.Gold,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x331D8A5E))
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = winningHandLabel,
                                                color = PokerColors.SignalGood,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${r.variant.uppercase()} • ${r.smallBlind}/${r.bigBlind}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PokerColors.TextMuted,
                                    )
                                }
                            }

                            if (isRunItTwice) {
                                val run1Title = run1WinnerNames.joinToString(" & ").ifBlank { run1Winner?.displayName ?: "Winner" }
                                val run2Title = run2WinnerNames.joinToString(" & ").ifBlank { run2Winner?.displayName ?: "Winner" }
                                ReplayBoardComboStrip(
                                    runTag = "RUN 1",
                                    runWinnerLabel = run1Title,
                                    runHandLabel = winningHandLabel,
                                    handOwnerLabel = (run1Winner?.displayName ?: "HAND").uppercase(),
                                    holeCards = run1HoleCards,
                                    boardCards = r.boardA,
                                    winningCards = r.winningCards,
                                    cardW = tileCardW,
                                    cardH = tileCardH,
                                    fourColorDeck = fourColorDeck,
                                )
                                HorizontalDivider(color = PokerColors.SurfaceElevated.copy(alpha = 0.7f))
                                ReplayBoardComboStrip(
                                    runTag = "RUN 2",
                                    runWinnerLabel = run2Title,
                                    runHandLabel = r.winningHandB ?: "Showdown",
                                    handOwnerLabel = (run2Winner?.displayName ?: "HAND").uppercase(),
                                    holeCards = run2HoleCards,
                                    boardCards = r.boardB.orEmpty(),
                                    winningCards = r.winningCardsB,
                                    cardW = tileCardW,
                                    cardH = tileCardH,
                                    fourColorDeck = fourColorDeck,
                                )
                            } else if (run1HoleCards.isNotEmpty() || r.boardA.isNotEmpty()) {
                                val tileOwnerName = r.participants
                                    .firstOrNull { it.seat == run1OwnerSeat }
                                    ?.displayName
                                ReplayBoardComboStrip(
                                    runTag = null,
                                    runWinnerLabel = null,
                                    runHandLabel = null,
                                    handOwnerLabel = if (otherVisibleHands.isNotEmpty() && !tileOwnerName.isNullOrBlank()) {
                                        tileOwnerName.uppercase()
                                    } else {
                                        "HAND"
                                    },
                                    holeCards = run1HoleCards,
                                    boardCards = r.boardA,
                                    winningCards = r.winningCards,
                                    cardW = tileCardW,
                                    cardH = tileCardH,
                                    fourColorDeck = fourColorDeck,
                                )
                            }

                            if (otherVisibleHands.isNotEmpty()) {
                                HorizontalDivider(color = PokerColors.SurfaceElevated.copy(alpha = 0.7f))
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "OTHER HANDS",
                                        color = PokerColors.TextMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    otherVisibleHands.forEach { loser ->
                                        val handCat = seatShowdownCategory[loser.seat]
                                        val isWinnerShare = loser.netDelta > 0L
                                        val deltaText = when {
                                            loser.netDelta > 0L -> "+${loser.netDelta}"
                                            loser.netDelta < 0L -> "${loser.netDelta}"
                                            else -> "0"
                                        }
                                        val deltaColor = when {
                                            loser.netDelta > 0L -> PokerColors.SignalGood
                                            loser.netDelta < 0L -> Color(0xFFFF8A80)
                                            else -> PokerColors.TextMuted
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    loser.holeCards.forEach { raw ->
                                                        val card = raw?.takeIf { it in 0..51 }?.let { PokerCard(it) }
                                                        PlayingCardView(
                                                            card = card,
                                                            width = 22.dp,
                                                            height = 31.dp,
                                                            fourColorDeck = fourColorDeck,
                                                        )
                                                    }
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    Text(
                                                        text = loser.displayName,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = PokerColors.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    val subtitle = when {
                                                        handCat != null -> handCat
                                                        isWinnerShare -> "Split pot"
                                                        loser.revealedMask != 0 -> "Shown"
                                                        loser.userId == session.userId -> "Your hand"
                                                        else -> "Shown"
                                                    }
                                                    Text(
                                                        text = subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = PokerColors.TextMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = deltaText,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = deltaColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Visual Table Replay Arena
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                    ) {
                        ReplayPokerTable(
                            replay = r,
                            frame = frame,
                            heroUserId = session.userId,
                            fourColorDeck = fourColorDeck,
                        )
                    }

                    // 3. Play / Pause / Step / Speed Transport Bar
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${frame.streetLabel} • ${frame.caption}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PokerColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "$stepIndex / $totalSteps",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = PokerColors.Gold,
                                )
                            }

                            if (totalSteps > 0) {
                                Slider(
                                    value = stepIndex.toFloat().coerceIn(0f, totalSteps.toFloat()),
                                    onValueChange = {
                                        isPlaying = false
                                        stepIndex = it.roundToInt().coerceIn(0, totalSteps)
                                    },
                                    valueRange = 0f..totalSteps.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = PokerColors.Gold,
                                        activeTrackColor = PokerColors.Gold,
                                    ),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = {
                                        isPlaying = false
                                        stepIndex = 0
                                    },
                                ) {
                                    Icon(Icons.Default.Replay, contentDescription = "Restart", tint = PokerColors.TextPrimary)
                                }
                                IconButton(
                                    enabled = stepIndex > 0,
                                    onClick = {
                                        isPlaying = false
                                        stepIndex = (stepIndex - 1).coerceAtLeast(0)
                                    },
                                ) {
                                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = PokerColors.TextPrimary)
                                }
                                Button(
                                    onClick = {
                                        if (isPlaying) {
                                            isPlaying = false
                                        } else {
                                            if (stepIndex >= totalSteps) stepIndex = 0
                                            isPlaying = true
                                        }
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PokerColors.Gold,
                                        contentColor = Color(0xFF1A1304),
                                    ),
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                IconButton(
                                    enabled = stepIndex < totalSteps,
                                    onClick = {
                                        isPlaying = false
                                        stepIndex = (stepIndex + 1).coerceAtMost(totalSteps)
                                    },
                                ) {
                                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = PokerColors.TextPrimary)
                                }
                                TextButton(onClick = { fastSpeed = !fastSpeed }) {
                                    Text(
                                        text = if (fastSpeed) "2x" else "1x",
                                        color = PokerColors.Gold,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }

                    // 4. Optional Collapsible Text Log
                    TextButton(
                        onClick = { showTextLog = !showTextLog },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = if (showTextLog) "Hide Text Action Log" else "Show Text Action Log",
                            color = PokerColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }

                    if (showTextLog) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = r.textSummary.ifBlank { "No text log available." },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = PokerColors.TextPrimary,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showShareSheet) {
        ShareHandBottomSheet(
            api = api,
            session = session,
            handId = handId,
            onDismiss = { showShareSheet = false },
        )
    }
}

@Composable
private fun ReplayBoardComboStrip(
    runTag: String?,
    runWinnerLabel: String?,
    runHandLabel: String?,
    handOwnerLabel: String,
    holeCards: List<Int?>,
    boardCards: List<Int>,
    winningCards: List<Int>,
    cardW: androidx.compose.ui.unit.Dp,
    cardH: androidx.compose.ui.unit.Dp,
    fourColorDeck: Boolean,
) {
    val winningSet = remember(winningCards) { winningCards.toSet() }
    val hasWinningCombo = winningSet.isNotEmpty()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (runTag != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = runTag,
                    color = PokerColors.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (!runWinnerLabel.isNullOrBlank()) {
                    Text(
                        text = runWinnerLabel,
                        color = PokerColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!runHandLabel.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x331D8A5E))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = runHandLabel,
                            color = PokerColors.SignalGood,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (holeCards.isNotEmpty() || boardCards.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (holeCards.isNotEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = handOwnerLabel,
                            color = PokerColors.TextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            holeCards.forEach { raw ->
                                val card = raw?.takeIf { it in 0..51 }?.let { PokerCard(it) }
                                val inCombo = hasWinningCombo && raw != null && raw in winningSet
                                val dimmed = hasWinningCombo && !inCombo
                                Box(
                                    modifier = Modifier
                                        .offset(y = if (inCombo) (-3).dp else 0.dp)
                                        .alpha(if (dimmed) 0.35f else 1f)
                                        .then(
                                            if (inCombo) {
                                                Modifier.border(
                                                    width = 1.5.dp,
                                                    color = PokerColors.Gold,
                                                    shape = RoundedCornerShape(6.dp),
                                                )
                                            } else {
                                                Modifier
                                            }
                                        ),
                                ) {
                                    PlayingCardView(
                                        card = card,
                                        width = cardW,
                                        height = cardH,
                                        fourColorDeck = fourColorDeck,
                                    )
                                }
                            }
                        }
                    }
                }

                if (holeCards.isNotEmpty() && boardCards.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(cardH)
                            .background(PokerColors.SurfaceElevated),
                    )
                }

                if (boardCards.isNotEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (hasWinningCombo) "BOARD • BEST 5 HIGHLIGHTED" else "BOARD",
                            color = if (hasWinningCombo) PokerColors.Gold else PokerColors.TextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            boardCards.forEach { raw ->
                                val card = raw.takeIf { it in 0..51 }?.let { PokerCard(it) }
                                val inCombo = hasWinningCombo && raw in winningSet
                                val dimmed = hasWinningCombo && !inCombo
                                Box(
                                    modifier = Modifier
                                        .offset(y = if (inCombo) (-3).dp else 0.dp)
                                        .alpha(if (dimmed) 0.35f else 1f)
                                        .then(
                                            if (inCombo) {
                                                Modifier.border(
                                                    width = 1.5.dp,
                                                    color = PokerColors.Gold,
                                                    shape = RoundedCornerShape(6.dp),
                                                )
                                            } else {
                                                Modifier
                                            }
                                        ),
                                ) {
                                    PlayingCardView(
                                        card = card,
                                        width = cardW,
                                        height = cardH,
                                        fourColorDeck = fourColorDeck,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class ReplaySeatState(
    val seat: Int,
    val displayName: String,
    val userId: Long?,
    val stack: Long,
    val streetBet: Long,
    val folded: Boolean,
    val holeCards: List<PokerCard?>,
    val actionLabel: String?,
    val wonAmount: Long,
    val showdownCategory: String?,
)

internal data class ReplayFrame(
    val streetLabel: String,
    val caption: String,
    val potTotal: Long,
    val boardA: List<PokerCard?>,
    val boardB: List<PokerCard?>,
    val rabbitHunt: List<PokerCard>,
    val seats: Map<Int, ReplaySeatState>,
    val actingSeat: Int?,
) {
    val hasBoardB: Boolean get() = boardB.any { it != null }
}

internal fun placeBoardCardsByStreet(
    slots: MutableList<PokerCard?>,
    street: String,
    cards: List<PokerCard>,
) {
    val startIdx = when (street.trim().lowercase()) {
        "flop" -> 0
        "turn" -> 3
        "river" -> 4
        else -> -1
    }
    if (startIdx >= 0) {
        cards.forEachIndexed { offset, card ->
            val idx = startIdx + offset
            if (idx in 0 until 5) {
                slots[idx] = card
            }
        }
    } else {
        for (card in cards) {
            val nextEmpty = slots.indexOfFirst { it == null }
            if (nextEmpty in 0 until 5) {
                slots[nextEmpty] = card
            }
        }
    }
}

internal fun computeReplayFrame(replay: HandReplayView, stepCount: Int): ReplayFrame {
    val seats = mutableMapOf<Int, ReplaySeatState>()
    replay.participants.forEach { p ->
        val cards = p.holeCards.map { raw -> raw?.takeIf { it in 0..51 }?.let { PokerCard(it) } }
        seats[p.seat] = ReplaySeatState(
            seat = p.seat,
            displayName = p.displayName.ifBlank { "Seat ${p.seat + 1}" },
            userId = p.userId,
            stack = p.startingStack,
            streetBet = 0L,
            folded = false,
            holeCards = cards,
            actionLabel = null,
            wonAmount = 0L,
            showdownCategory = null,
        )
    }

    var potTotal = 0L
    val boardA = MutableList<PokerCard?>(5) { null }
    val boardB = MutableList<PokerCard?>(5) { null }
    val rabbitHunt = mutableListOf<PokerCard>()
    var currentStreet = "Preflop"
    var caption = "Hand Dealt"
    var actingSeat: Int? = null
    val isDualBoard = !replay.boardB.isNullOrEmpty()

    val limit = stepCount.coerceIn(0, replay.timeline.size)
    for (idx in 0 until limit) {
        val ev = replay.timeline[idx]
        if (ev.street.isNotBlank() && ev.street != currentStreet) {
            currentStreet = ev.street
            seats.keys.toList().forEach { k ->
                seats[k]?.let { seats[k] = it.copy(streetBet = 0L, actionLabel = null) }
            }
        }
        actingSeat = ev.seat
        val seatNum = ev.seat
        val cur = seatNum?.let { seats[it] }

        when (ev.kind) {
            "post_sb", "post_bb", "post_ante", "straddle", "bomb_ante", "bet", "call" -> {
                if (cur != null) {
                    val paid = ev.amount.coerceAtMost(cur.stack)
                    potTotal += paid
                    seats[seatNum] = cur.copy(
                        stack = (cur.stack - paid).coerceAtLeast(0L),
                        streetBet = cur.streetBet + paid,
                        actionLabel = ev.label,
                    )
                    caption = "${cur.displayName}: ${ev.label}"
                }
            }
            "raise_to" -> {
                if (cur != null) {
                    val delta = (ev.amount - cur.streetBet).coerceAtLeast(0L).coerceAtMost(cur.stack)
                    potTotal += delta
                    seats[seatNum] = cur.copy(
                        stack = (cur.stack - delta).coerceAtLeast(0L),
                        streetBet = cur.streetBet + delta,
                        actionLabel = ev.label,
                    )
                    caption = "${cur.displayName}: ${ev.label}"
                }
            }
            "check" -> {
                if (cur != null) {
                    seats[seatNum] = cur.copy(actionLabel = ev.label)
                    caption = "${cur.displayName}: ${ev.label}"
                }
            }
            "fold" -> {
                if (cur != null) {
                    seats[seatNum] = cur.copy(folded = true, actionLabel = ev.label)
                    caption = "${cur.displayName}: ${ev.label}"
                }
            }
            "board_dealt" -> {
                val dealt = ev.cards.filter { it in 0..51 }.map { PokerCard(it) }
                if (ev.boardIndex == 1) {
                    placeBoardCardsByStreet(boardB, ev.street, dealt)
                    caption = "Run 2 ${ev.street} dealt"
                } else {
                    placeBoardCardsByStreet(boardA, ev.street, dealt)
                    caption = if (isDualBoard) "Run 1 ${ev.street} dealt" else "${ev.street} dealt"
                }
                seats.keys.toList().forEach { k ->
                    seats[k]?.let { seats[k] = it.copy(streetBet = 0L, actionLabel = null) }
                }
            }
            "showdown" -> {
                if (cur != null) {
                    seats[seatNum] = cur.copy(showdownCategory = ev.category ?: ev.label)
                    caption = "${cur.displayName}: ${ev.category ?: ev.label}"
                }
            }
            "pot_award" -> {
                if (cur != null) {
                    seats[seatNum] = cur.copy(
                        stack = cur.stack + ev.amount,
                        wonAmount = cur.wonAmount + ev.amount,
                        actionLabel = null,
                    )
                    potTotal = (potTotal - ev.amount).coerceAtLeast(0L)
                    caption = "${cur.displayName} won ${ev.amount}"
                }
            }
            "rabbit_hunt" -> {
                rabbitHunt.clear()
                rabbitHunt.addAll(ev.cards.filter { it in 0..51 }.map { PokerCard(it) })
                caption = "Rabbit Hunt revealed"
            }
        }
    }

    return ReplayFrame(
        streetLabel = currentStreet,
        caption = caption,
        potTotal = potTotal,
        boardA = boardA,
        boardB = boardB,
        rabbitHunt = rabbitHunt,
        seats = seats,
        actingSeat = actingSeat,
    )
}

@Composable
private fun ReplayPokerTable(
    replay: HandReplayView,
    frame: ReplayFrame,
    heroUserId: Long,
    fourColorDeck: Boolean,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wDp = maxWidth.value
        val hDp = maxHeight.value

        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = size.width * 0.11f
            val padY = size.height * 0.10f
            val ovalW = size.width - padX * 2f
            val ovalH = size.height - padY * 2f
            val corner = minOf(ovalW, ovalH) * 0.48f

            drawRoundRect(
                color = PokerColors.RailWood,
                topLeft = Offset(padX - 12f, padY - 12f),
                size = Size(ovalW + 24f, ovalH + 24f),
                cornerRadius = CornerRadius(corner + 12f, corner + 12f),
            )
            drawRoundRect(
                color = PokerColors.GoldSoft,
                topLeft = Offset(padX - 3f, padY - 3f),
                size = Size(ovalW + 6f, ovalH + 6f),
                cornerRadius = CornerRadius(corner + 3f, corner + 3f),
                style = Stroke(width = 2.5f),
            )
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(PokerColors.FeltCenter, PokerColors.FeltEdge),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = maxOf(ovalW, ovalH) * 0.65f,
                ),
                topLeft = Offset(padX, padY),
                size = Size(ovalW, ovalH),
                cornerRadius = CornerRadius(corner, corner),
            )
        }

        // Center Pot + Community Board + Rabbit Hunt
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x99000000))
                    .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "POT ${frame.potTotal}",
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                )
            }

            val isDualReplay = !replay.boardB.isNullOrEmpty()
            val cardW = if (isDualReplay) 30.dp else 32.dp
            val cardH = if (isDualReplay) 43.dp else 46.dp
            val dealtCountA = frame.boardA.count { it != null }

            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (frame.hasBoardB) {
                    Text(
                        text = "R1",
                        color = PokerColors.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.width(16.dp),
                    )
                }
                for (i in 0 until 5) {
                    val card = frame.boardA.getOrNull(i)
                    val rabbit = if (card == null) frame.rabbitHunt.getOrNull(i - dealtCountA) else null
                    if (card != null) {
                        PlayingCardView(card = card, width = cardW, height = cardH, fourColorDeck = fourColorDeck)
                    } else if (rabbit != null) {
                        PlayingCardView(card = rabbit, width = cardW, height = cardH, dimmed = true, fourColorDeck = fourColorDeck)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(width = cardW, height = cardH)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(6.dp)),
                        )
                    }
                }
            }

            if (frame.hasBoardB) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "R2",
                        color = PokerColors.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.width(16.dp),
                    )
                    for (i in 0 until 5) {
                        val card = frame.boardB.getOrNull(i)
                        if (card != null) {
                            PlayingCardView(card = card, width = cardW, height = cardH, fourColorDeck = fourColorDeck)
                        } else {
                            // Empty street-aligned spacer so Board 2 Turn/River align directly under Board 1 Turn/River
                            Spacer(modifier = Modifier.size(width = cardW, height = cardH))
                        }
                    }
                }
            }
        }

        val maxSeatIdx = (replay.participants.maxOfOrNull { it.seat } ?: 1).coerceAtLeast(1)
        val totalSlots = when {
            maxSeatIdx >= 6 -> 9
            maxSeatIdx >= 2 -> 6
            else -> 2
        }
        val heroSeatNum = replay.participants.firstOrNull { it.userId == heroUserId }?.seat ?: 0
        val geom = computeSeatRingGeometry(widthDp = wDp, heightDp = hDp, totalSeats = totalSlots)

        geom.seats.forEach { pos ->
            val seatIdx = (pos.visualSlot + heroSeatNum) % totalSlots
            val st = frame.seats[seatIdx] ?: return@forEach
            val isActing = frame.actingSeat == seatIdx

            Box(
                modifier = Modifier
                    .offset(x = pos.left.dp, y = pos.top.dp)
                    .width(geom.badgeWidth.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.alpha(if (st.folded) 0.45f else 1f),
                ) {
                    if (st.wonAmount > 0L) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .wrapContentWidth(unbounded = true)
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.EmeraldAction)
                                .border(1.dp, PokerColors.Gold, RoundedCornerShape(999.dp))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text("+${st.wonAmount}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    } else if (st.actionLabel != null) {
                        val badgeColor = when {
                            st.actionLabel.startsWith("FOLD") || st.actionLabel.startsWith("AUTO FOLD") -> PokerColors.CrimsonFold
                            st.actionLabel.startsWith("RAISE") || st.actionLabel.startsWith("BET") -> PokerColors.EmeraldAction
                            st.actionLabel.startsWith("CALL") -> PokerColors.CallSlate
                            else -> Color(0xFF475569)
                        }
                        Box(
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .wrapContentWidth(unbounded = true)
                                .clip(RoundedCornerShape(999.dp))
                                .background(badgeColor)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(st.actionLabel, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (st.holeCards.isNotEmpty()) {
                        Row(
                            modifier = Modifier.wrapContentWidth(unbounded = true),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            st.holeCards.forEach { card ->
                                PlayingCardView(
                                    card = card,
                                    width = 24.dp,
                                    height = 34.dp,
                                    fourColorDeck = fourColorDeck,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    Box(contentAlignment = Alignment.TopEnd) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            val participantAvatar = replay.participants.firstOrNull { it.seat == seatIdx }?.avatarId
                            PokerAvatarBadge(
                                avatarId = participantAvatar,
                                displayName = st.displayName,
                                size = 26.dp,
                                borderColor = if (st.wonAmount > 0L) PokerColors.Gold else if (isActing) PokerColors.SignalGood else null,
                            )
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xDD0B1C16))
                                    .border(
                                        width = if (st.wonAmount > 0L || isActing) 1.5.dp else 1.dp,
                                        color = if (st.wonAmount > 0L) PokerColors.Gold else if (isActing) PokerColors.SignalGood else PokerColors.SurfaceElevated,
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                val tightStyle = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                Text(
                                    text = st.displayName,
                                    color = PokerColors.TextPrimary,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = tightStyle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = st.stack.toString(),
                                    color = PokerColors.Gold,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = tightStyle,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (replay.dealerSeat == seatIdx) {
                            Box(
                                modifier = Modifier
                                    .offset(x = 5.dp, y = (-5).dp)
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .border(1.dp, Color.Black, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("D", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            if (st.streetBet > 0L) {
                val dx = pos.centerX - geom.cx
                val dy = pos.centerY - geom.cy
                val betCx = geom.cx + dx * 0.54f
                val betCy = geom.cy + dy * 0.62f
                Box(
                    modifier = Modifier
                        .offset(x = (betCx - 30f).dp, y = (betCy - 11f).dp)
                        .width(60.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xD9071310))
                            .border(1.dp, PokerColors.Gold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Canvas(modifier = Modifier.size(10.dp)) {
                            val r = size.minDimension / 2f
                            drawCircle(color = PokerColors.Gold, radius = r)
                            drawCircle(color = Color.White, radius = r * 0.5f, style = Stroke(width = 1f))
                        }
                        Text("${st.streetBet}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareHandBottomSheet(
    api: PokerApiClient,
    session: UserSession,
    handId: Long,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var anonymizeNames by remember { mutableStateOf(false) }
    var showSharerHoleCards by remember { mutableStateOf(true) }
    var generating by remember { mutableStateOf(false) }
    var shareUrl by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Share Hand #$handId",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Anonymize player names", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Replaces names with Seat 1, Seat 2, etc.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
                Switch(checked = anonymizeNames, onCheckedChange = { anonymizeNames = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Show my hole cards", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Include your dealt cards in the shared replay",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
                Switch(checked = showSharerHoleCards, onCheckedChange = { showSharerHoleCards = it })
            }

            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    color = Color(0xFFFFB4AB),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Button(
                onClick = {
                    scope.launch {
                        generating = true
                        error = null
                        copied = false
                        api.shareHand(
                            serverUrl = session.serverUrl,
                            token = session.accessToken,
                            handId = handId,
                            anonymizeNames = anonymizeNames,
                            showSharerHoleCards = showSharerHoleCards,
                        ).onSuccess { resp ->
                            val cleanPath = if (resp.path.startsWith("/")) resp.path else "/${resp.path}"
                            shareUrl = "${session.serverUrl.trimEnd('/')}$cleanPath"
                        }.onFailure { err ->
                            error = err.message ?: "Failed to create share link"
                        }
                        generating = false
                    }
                },
                enabled = !generating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
            ) {
                Text(
                    text = if (generating) "Generating Link..." else "Create Share Link",
                    fontWeight = FontWeight.Bold,
                )
            }

            val url = shareUrl
            if (url != null) {
                HorizontalDivider(color = PokerColors.SurfaceElevated)
                Card(
                    colors = CardDefaults.cardColors(containerColor = PokerColors.DeepBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(12.dp)),
                ) {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = PokerColors.Gold,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(url))
                            copied = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = PokerColors.Gold,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (copied) "Copied!" else "Copy Link", color = PokerColors.TextPrimary)
                    }

                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Club Poker Hand #$handId")
                                putExtra(Intent.EXTRA_TEXT, url)
                            }
                            try {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Hand Replay"))
                            } catch (_: ActivityNotFoundException) {
                                error = "No app available to share link."
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.EmeraldAction,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
