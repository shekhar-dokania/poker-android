package com.example.clubpoker.ui.history

import com.example.clubpoker.data.userFriendlyMessage
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.data.FairnessVerificationStatus
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.ScreenDataCache
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.verifyHandFairness
import com.example.clubpoker.data.verifySeedCeremony
import com.example.clubpoker.domain.PokerHandEvaluator
import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.PokerCard
import com.example.clubpoker.ui.common.DelayedLoadingSpinner
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerPrimaryButton
import com.example.clubpoker.ui.common.PokerSecondaryButton
import com.example.clubpoker.ui.common.PokerSheetDragHandle
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.table.PlayingCardView
import com.example.clubpoker.ui.theme.PokerColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandReplayScreen(
    api: PokerApiClient,
    session: UserSession,
    handId: Long = 0L,
    shareSlug: String? = null,
    bottomOverlayPadding: androidx.compose.ui.unit.Dp = 0.dp,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val displayPrefs = remember(context) { UserPreferencesStore(context).loadDisplayPrefs() }
    val fourColorDeck = displayPrefs.fourColorDeck
    val displayInBigBlinds = displayPrefs.displayInBigBlinds
    val cachedReplay = remember(session.userId, session.serverUrl, handId, shareSlug) {
        ScreenDataCache.getHandReplay(session.serverUrl, session.userId, handId, shareSlug)
    }
    var replay by remember(session.userId, session.serverUrl, handId, shareSlug) {
        mutableStateOf(cachedReplay)
    }
    var loading by remember(session.userId, session.serverUrl, handId, shareSlug) {
        mutableStateOf(cachedReplay == null)
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var bookmarkBusy by remember(handId) { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showTextLog by remember { mutableStateOf(false) }
    var sharingStoryCard by remember { mutableStateOf(false) }
    var storyPreview by remember { mutableStateOf<HandStoryCardPreview?>(null) }

    var stepIndex by remember(handId, shareSlug) { mutableIntStateOf(0) }
    var isPlaying by remember(handId, shareSlug) {
        mutableStateOf(cachedReplay != null && cachedReplay.timeline.isNotEmpty())
    }
    var fastSpeed by remember(handId, shareSlug) { mutableStateOf(false) }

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

    fun loadReplay(forceReset: Boolean = false) {
        scope.launch {
            loading = true
            errorMessage = null
            val result = if (!shareSlug.isNullOrBlank()) {
                api.getSharedHandReplay(session.serverUrl, shareSlug)
            } else {
                api.getHandReplay(session.serverUrl, session.accessToken, handId)
            }
            result
                .onSuccess { loaded ->
                    val shouldReset = forceReset || replay == null || replay?.handId != loaded.handId
                    replay = loaded
                    ScreenDataCache.putHandReplay(session.serverUrl, session.userId, handId, shareSlug, loaded)
                    if (shouldReset) {
                        stepIndex = 0
                        isPlaying = false
                        isPlaying = loaded.timeline.isNotEmpty()
                    }
                }
                .onFailure { err ->
                    val raw = err.message.orEmpty()
                    val isNotFound = raw.contains("404") ||
                        raw.contains("not_found", ignoreCase = true) ||
                        raw.contains("hand not found", ignoreCase = true) ||
                        raw.contains("table not found", ignoreCase = true)
                    errorMessage = if (isNotFound) {
                        "This table has ended and this hand replay is no longer available."
                    } else {
                        raw.ifBlank { "Failed to load hand replay" }
                    }
                }
            loading = false
        }
    }

    LaunchedEffect(handId, shareSlug, session.userId, session.serverUrl) {
        loadReplay()
    }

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
                        Column {
                            Text(
                                text = if (!shareSlug.isNullOrBlank()) "Shared Hand Replay" else "Hand Replay",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val r = replay
                            Text(
                                text = if (r != null) {
                                    "${r.variant.uppercase()} • ${r.smallBlind}/${r.bigBlind} • Pot ${r.totalPot}"
                                } else {
                                    "Loading hand..."
                                },
                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                color = PokerColors.GoldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        val currentReplay = replay
                        if (currentReplay != null) {
                            Row(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0x28D9B25F))
                                    .border(1.dp, PokerColors.BorderGold, RoundedCornerShape(999.dp))
                                    .clickable(enabled = !sharingStoryCard) {
                                        scope.launch {
                                            sharingStoryCard = true
                                            runCatching {
                                                renderHandStoryCardPreview(
                                                    context = context,
                                                    replay = currentReplay,
                                                    fourColorDeck = fourColorDeck,
                                                    heroUserId = session.userId,
                                                    handNumber = currentReplay.handId,
                                                )
                                            }.onSuccess { preview ->
                                                storyPreview = preview
                                            }.onFailure { err ->
                                                errorMessage = err.userFriendlyMessage("Unable to create story card")
                                            }
                                            sharingStoryCard = false
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("replay_share_story_btn"),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = "Share story card",
                                    tint = PokerColors.GoldBright,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = if (sharingStoryCard) "Creating..." else "Story Card",
                                    color = PokerColors.GoldBright,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                            if (shareSlug.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        if (bookmarkBusy || currentReplay.handId <= 0L) return@IconButton
                                        val prev = currentReplay
                                        val targetBookmarked = !prev.bookmarked
                                        replay = prev.copy(bookmarked = targetBookmarked)
                                        ScreenDataCache.updateHandBookmarked(
                                            session.serverUrl,
                                            session.userId,
                                            prev.handId,
                                            targetBookmarked,
                                        )
                                        bookmarkBusy = true
                                        errorMessage = null
                                        scope.launch {
                                            val res = if (targetBookmarked) {
                                                api.bookmarkHand(session.serverUrl, session.accessToken, prev.handId)
                                            } else {
                                                api.unbookmarkHand(session.serverUrl, session.accessToken, prev.handId)
                                            }
                                            res.onSuccess { confirmed ->
                                                replay = replay?.let {
                                                    if (it.handId == prev.handId) it.copy(bookmarked = confirmed) else it
                                                }
                                                ScreenDataCache.updateHandBookmarked(
                                                    session.serverUrl,
                                                    session.userId,
                                                    prev.handId,
                                                    confirmed,
                                                )
                                            }.onFailure { err ->
                                                replay = replay?.let {
                                                    if (it.handId == prev.handId) it.copy(bookmarked = prev.bookmarked) else it
                                                }
                                                ScreenDataCache.updateHandBookmarked(
                                                    session.serverUrl,
                                                    session.userId,
                                                    prev.handId,
                                                    prev.bookmarked,
                                                )
                                                errorMessage = err.userFriendlyMessage(
                                                    if (targetBookmarked) {
                                                        "Couldn't save hand (limit reached or unavailable)."
                                                    } else {
                                                        "Couldn't remove saved hand."
                                                    },
                                                )
                                            }
                                            bookmarkBusy = false
                                        }
                                    },
                                    enabled = !bookmarkBusy,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("replay_bookmark_btn"),
                                ) {
                                    Icon(
                                        imageVector = if (currentReplay.bookmarked) {
                                            Icons.Default.Bookmark
                                        } else {
                                            Icons.Default.BookmarkBorder
                                        },
                                        contentDescription = if (currentReplay.bookmarked) "Remove bookmark" else "Save hand",
                                        tint = if (currentReplay.bookmarked) PokerColors.GoldBright else PokerColors.TextMuted,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showShareSheet = true },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share hand",
                                    tint = PokerColors.Gold,
                                )
                            }
                        }
                        IconButton(
                            onClick = { loadReplay(forceReset = true) },
                            enabled = !loading,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh",
                                tint = PokerColors.TextMuted,
                            )
                        }
                    },
                )
                PokerHairlineDivider()
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            com.example.clubpoker.ui.common.TopMessageBanner(
                message = errorMessage,
                tone = com.example.clubpoker.ui.common.TopBannerTone.ERROR,
                maxWidth = 760.dp,
                actionLabel = "Retry",
                onAction = { loadReplay() },
                onDismiss = { errorMessage = null },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter,
            ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(top = 14.dp, bottom = 14.dp + bottomOverlayPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading && replay == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DelayedLoadingSpinner(visible = true)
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
                    val revealedCount = r.participants.count { p -> p.holeCards.any { it != null } }
                    val isShowdown = !r.winningHand.equals("Won without showdown", ignoreCase = true) || revealedCount >= 2
                    val replayVariant = when {
                        r.variant.trim().equals("PLO5", ignoreCase = true) ||
                            r.participants.any { p -> p.holeCards.count { it != null && it in 0..51 } >= 5 } ->
                            GameVariant.PLO5
                        r.variant.trim().equals("PLO4", ignoreCase = true) ||
                            r.participants.any { p -> p.holeCards.count { it != null && it in 0..51 } == 4 } ->
                            GameVariant.PLO4
                        else -> GameVariant.NLH
                    }
                    val replayBoardA = remember(r.boardA) { r.boardA.filter { it in 0..51 }.map(::PokerCard) }
                    val replayBoardB = remember(r.boardB) { r.boardB.orEmpty().filter { it in 0..51 }.map(::PokerCard) }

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

                    val run1EvalLabel = remember(run1Winner, replayBoardA, replayVariant, isShowdown) {
                        val validWinnerHole = run1Winner?.holeCards?.filterNotNull()?.filter { it in 0..51 }.orEmpty()
                        if (isShowdown && validWinnerHole.size >= 2 && replayBoardA.size >= 3) {
                            PokerHandEvaluator.evaluateLabel(
                                holeCards = validWinnerHole.map(::PokerCard),
                                boardA = replayBoardA,
                                variant = replayVariant,
                            )
                        } else {
                            null
                        }
                    }
                    val run2EvalLabel = remember(run2Winner, replayBoardB, replayVariant, isRunItTwice, isShowdown) {
                        val validWinnerHole = run2Winner?.holeCards?.filterNotNull()?.filter { it in 0..51 }.orEmpty()
                        if (isRunItTwice && isShowdown && validWinnerHole.size >= 2 && replayBoardB.size >= 3) {
                            PokerHandEvaluator.evaluateLabel(
                                holeCards = validWinnerHole.map(::PokerCard),
                                boardA = replayBoardB,
                                variant = replayVariant,
                            )
                        } else {
                            null
                        }
                    }

                    val winningHandLabel = when {
                        !run1EvalLabel.isNullOrBlank() -> run1EvalLabel
                        r.winningHand.equals("Won without showdown", ignoreCase = true) &&
                            r.boardA.size >= 5 &&
                            revealedCount >= 2 &&
                            r.winningCards.isNotEmpty() -> "Showdown"
                        r.winningHand.isNotBlank() -> r.winningHand
                        r.boardA.size >= 5 && revealedCount >= 2 -> "Showdown"
                        else -> "Hand complete"
                    }
                    val winningHandBLabel = run2EvalLabel?.takeIf { it.isNotBlank() } ?: r.winningHandB ?: "Showdown"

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
                    val isPlo5Tile = run1HoleCards.size >= 5
                    val tileCardW = if (isPlo5Tile) 22.dp else if (compactTileCards) 24.dp else 28.dp
                    val tileCardH = if (isPlo5Tile) 31.dp else if (compactTileCards) 34.dp else 40.dp

                    PokerSurfaceCard(
                        accentBorder = true,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = winnerHeadline,
                                    style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PokerColors.GoldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (isRunItTwice) {
                                        PokerStatusPill(
                                            text = "RUN IT TWICE",
                                            tone = PokerPillTone.GOLD,
                                        )
                                    } else {
                                        PokerStatusPill(
                                            text = winningHandLabel,
                                            tone = PokerPillTone.LIVE,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                    }
                                    Text(
                                        text = "${r.variant.uppercase()} • ${r.smallBlind}/${r.bigBlind}",
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        color = PokerColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
                                PokerHairlineDivider()
                                ReplayBoardComboStrip(
                                    runTag = "RUN 2",
                                    runWinnerLabel = run2Title,
                                    runHandLabel = winningHandBLabel,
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
                                PokerHairlineDivider()
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "OTHER HANDS",
                                        color = PokerColors.TextMuted,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.6.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    otherVisibleHands.forEach { loser ->
                                        val loserValidHole = loser.holeCards.filterNotNull().filter { it in 0..51 }
                                        val loserEvalLabel = remember(loserValidHole, replayBoardA, replayVariant) {
                                            if (loserValidHole.size >= 2 && replayBoardA.size >= 3) {
                                                PokerHandEvaluator.evaluateLabel(
                                                    holeCards = loserValidHole.map(::PokerCard),
                                                    boardA = replayBoardA,
                                                    variant = replayVariant,
                                                )
                                            } else {
                                                null
                                            }
                                        }
                                        val handCat = loserEvalLabel?.takeIf { it.isNotBlank() } ?: seatShowdownCategory[loser.seat]
                                        val isWinnerShare = loser.netDelta > 0L
                                        val deltaText = when {
                                            loser.netDelta > 0L -> "+${loser.netDelta}"
                                            loser.netDelta < 0L -> "${loser.netDelta}"
                                            else -> "0"
                                        }
                                        val deltaColor = when {
                                            loser.netDelta > 0L -> PokerColors.SignalGood
                                            loser.netDelta < 0L -> PokerColors.SignalPoor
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
                                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                                fontWeight = FontWeight.Bold,
                                                color = deltaColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Visual Table Replay Arena (full-width matching live TableScreen)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp),
                    ) {
                        ReplayPokerTable(
                            replay = r,
                            frame = frame,
                            heroUserId = session.userId,
                            fourColorDeck = fourColorDeck,
                            displayInBigBlinds = displayInBigBlinds,
                        )
                    }

                    // 2b. Street Jump Pills + Tappable Action Sequence Strip
                    val availStreets = remember(r) { availablePreviewStreets(r) }
                    val activeStreet = remember(r, stepIndex, totalSteps) {
                        when {
                            stepIndex >= totalSteps && totalSteps > 0 -> ReplayPreviewStreet.SHOWDOWN
                            stepIndex <= 0 -> ReplayPreviewStreet.PRE
                            else -> when (r.timeline.getOrNull(stepIndex - 1)?.street?.trim()?.lowercase()) {
                                "flop" -> ReplayPreviewStreet.FLOP
                                "turn" -> ReplayPreviewStreet.TURN
                                "river" -> ReplayPreviewStreet.RIVER
                                "showdown" -> ReplayPreviewStreet.SHOWDOWN
                                else -> ReplayPreviewStreet.PRE
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReplayPreviewStreet.entries.forEach { st ->
                            val enabled = st in availStreets
                            val isSelected = activeStreet == st
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        when {
                                            isSelected -> PokerColors.Gold
                                            enabled -> PokerColors.SurfaceDark
                                            else -> Color(0x5512201A)
                                        },
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = when {
                                            isSelected -> PokerColors.GoldBright
                                            enabled -> PokerColors.BorderSubtle
                                            else -> Color(0x18FFFFFF)
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                    )
                                    .clickable(enabled = enabled) {
                                        isPlaying = false
                                        stepIndex = computeStepIndexForPreviewStreet(r, st)
                                    }
                                    .padding(horizontal = 13.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = st.label,
                                    color = when {
                                        isSelected -> PokerColors.OnGold
                                        enabled -> PokerColors.TextPrimary
                                        else -> PokerColors.TextMuted.copy(alpha = 0.42f)
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    val streetActions = remember(r, activeStreet) {
                        computeStreetActions(r, activeStreet)
                    }
                    if (streetActions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            streetActions.forEach { chip ->
                                val isChipSelected = chip.stepIndex == stepIndex
                                val accent = when (chip.kind) {
                                    "fold", "auto_fold" -> PokerColors.CrimsonFold
                                    "bet", "raise", "raise_to" -> PokerColors.EmeraldAction
                                    "call" -> PokerColors.CallSlate
                                    else -> Color(0xFF475569)
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 32.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isChipSelected) PokerColors.Gold.copy(alpha = 0.22f) else accent.copy(alpha = 0.22f))
                                        .border(
                                            width = if (isChipSelected) 1.25.dp else 0.75.dp,
                                            color = if (isChipSelected) PokerColors.BorderGold else accent.copy(alpha = 0.72f),
                                            shape = RoundedCornerShape(999.dp),
                                        )
                                        .clickable {
                                            isPlaying = false
                                            stepIndex = chip.stepIndex
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${chip.playerName} ${chip.label}",
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        color = if (isChipSelected) PokerColors.GoldBright else PokerColors.TextPrimary,
                                        fontWeight = if (isChipSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    // 3. Play / Pause / Step / Speed Transport Dock
                    PokerSurfaceCard(
                        accentBorder = false,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PokerStatusPill(
                                    text = if (totalSteps == 0) "SUMMARY" else frame.streetLabel.uppercase(),
                                    tone = if (totalSteps == 0) PokerPillTone.NEUTRAL else PokerPillTone.GOLD,
                                )
                                Text(
                                    text = if (totalSteps == 0) {
                                        "No action steps"
                                    } else {
                                        frame.caption
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PokerColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "$stepIndex / $totalSteps",
                                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                    fontWeight = FontWeight.Bold,
                                    color = PokerColors.GoldBright,
                                    maxLines = 1,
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
                                        thumbColor = PokerColors.GoldBright,
                                        activeTrackColor = PokerColors.Gold,
                                        inactiveTrackColor = PokerColors.BorderSubtle,
                                    ),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    enabled = totalSteps > 0,
                                    onClick = {
                                        isPlaying = false
                                        stepIndex = 0
                                    },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Replay,
                                        contentDescription = "Restart",
                                        tint = if (totalSteps > 0) PokerColors.TextPrimary else PokerColors.TextMuted.copy(alpha = 0.5f),
                                    )
                                }
                                IconButton(
                                    enabled = stepIndex > 0,
                                    onClick = {
                                        isPlaying = false
                                        stepIndex = (stepIndex - 1).coerceAtLeast(0)
                                    },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        Icons.Default.SkipPrevious,
                                        contentDescription = "Previous",
                                        tint = if (stepIndex > 0) PokerColors.TextPrimary else PokerColors.TextMuted.copy(alpha = 0.45f),
                                    )
                                }
                                Button(
                                    enabled = totalSteps > 0,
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
                                        contentColor = PokerColors.OnGold,
                                        disabledContainerColor = PokerColors.Gold.copy(alpha = 0.35f),
                                        disabledContentColor = PokerColors.OnGold.copy(alpha = 0.5f),
                                    ),
                                    modifier = Modifier
                                        .size(52.dp)
                                        .shadow(
                                            elevation = if (totalSteps > 0) 6.dp else 0.dp,
                                            shape = CircleShape,
                                            ambientColor = PokerColors.Gold,
                                            spotColor = PokerColors.Gold,
                                        ),
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                IconButton(
                                    enabled = stepIndex < totalSteps,
                                    onClick = {
                                        isPlaying = false
                                        stepIndex = (stepIndex + 1).coerceAtMost(totalSteps)
                                    },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        Icons.Default.SkipNext,
                                        contentDescription = "Next",
                                        tint = if (stepIndex < totalSteps) PokerColors.TextPrimary else PokerColors.TextMuted.copy(alpha = 0.45f),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .widthIn(min = 48.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (fastSpeed) PokerColors.Gold.copy(alpha = 0.2f) else PokerColors.SurfaceElevated)
                                        .border(
                                            width = 1.dp,
                                            color = if (fastSpeed) PokerColors.BorderGold else PokerColors.BorderSubtle,
                                            shape = RoundedCornerShape(999.dp),
                                        )
                                        .clickable { fastSpeed = !fastSpeed }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (fastSpeed) "2x" else "1x",
                                        style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                                        color = if (fastSpeed) PokerColors.GoldBright else PokerColors.Gold,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // 4. Provably Fair Verification Card (post-hand SHA-256 commit-reveal)
                    if (r.fairness != null || r.seedCeremony != null) {
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                            ReplayFairnessCard(
                                replay = r,
                                fourColorDeck = fourColorDeck,
                            )
                        }
                    }

                    // 5. Optional Collapsible Text Log
                    TextButton(
                        onClick = { showTextLog = !showTextLog },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .heightIn(min = 44.dp),
                    ) {
                        Text(
                            text = if (showTextLog) "Hide Text Action Log" else "Show Text Action Log",
                            color = PokerColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }

                    if (showTextLog) {
                        PokerSurfaceCard(
                            accentBorder = false,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                        ) {
                            Text(
                                text = r.textSummary.ifBlank { "No text log available." },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = PokerColors.TextPrimary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.navigationBarsPadding().height(16.dp))
        }
        }
        }
    }

    if (showShareSheet) {
        val shareHandId = replay?.handId?.takeIf { it > 0L } ?: handId
        if (shareHandId > 0L) {
            ShareHandBottomSheet(
                api = api,
                session = session,
                handId = shareHandId,
                onDismiss = { showShareSheet = false },
            )
        }
    }

    storyPreview?.let { preview ->
        HandStoryCardPreviewDialog(
            preview = preview,
            onDismiss = { storyPreview = null },
            onShare = {
                runCatching {
                    shareHandStoryCardIntent(
                        context = context,
                        uri = preview.uri,
                        handLabel = "Hand #${preview.handId}",
                    )
                }.onFailure { err ->
                    errorMessage = err.userFriendlyMessage("Unable to share story card")
                }
            },
        )
    }
}

@Composable
private fun HandStoryCardPreviewDialog(
    preview: HandStoryCardPreview,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    var copied by remember(preview.uri) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000L)
            copied = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PokerColors.DeepBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Story Card",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                    Text(
                        text = "Hand #${preview.handId} • 9:16 Preview",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = PokerColors.GoldBright,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PokerColors.SurfaceElevated)
                        .border(1.dp, PokerColors.BorderSubtle, CircleShape)
                        .testTag("story_preview_close_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close story card preview",
                        tint = PokerColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val aspect = 9f / 16f
                val fitW = minOf(maxWidth, maxHeight * aspect)
                val fitH = fitW / aspect
                Image(
                    bitmap = preview.bitmap.asImageBitmap(),
                    contentDescription = "Story Card Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(width = fitW, height = fitH)
                        .shadow(14.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.2.dp, PokerColors.BorderGold, RoundedCornerShape(18.dp))
                        .testTag("story_preview_image"),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PokerSecondaryButton(
                    text = if (copied) "Copied!" else "Copy",
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = ClipData.newUri(context.contentResolver, "Ace Kicker Story Card", preview.uri)
                        cm?.setPrimaryClip(clip)
                        copied = true
                    },
                    accentColor = if (copied) PokerColors.SignalGood else PokerColors.TextPrimary,
                    icon = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("story_preview_copy_btn"),
                )

                PokerPrimaryButton(
                    text = "Share",
                    onClick = onShare,
                    icon = Icons.Default.Share,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("story_preview_share_btn"),
                )
            }
        }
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
                    color = PokerColors.GoldBright,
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
                    PokerStatusPill(
                        text = runHandLabel,
                        tone = PokerPillTone.LIVE,
                    )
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
                            .background(PokerColors.BorderSubtle),
                    )
                }

                if (boardCards.isNotEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (hasWinningCombo) "BOARD • BEST 5 HIGHLIGHTED" else "BOARD",
                            color = if (hasWinningCombo) PokerColors.GoldBright else PokerColors.TextMuted,
                            fontSize = 9.sp,
                            letterSpacing = 0.5.sp,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShareHandBottomSheet(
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

    val sheetSwitchColors = SwitchDefaults.colors(
        checkedThumbColor = PokerColors.OnGold,
        checkedTrackColor = PokerColors.Gold,
        checkedBorderColor = PokerColors.GoldBright,
        uncheckedThumbColor = PokerColors.TextMuted,
        uncheckedTrackColor = PokerColors.SurfaceElevated,
        uncheckedBorderColor = PokerColors.BorderSubtle,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Share Hand",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = PokerColors.TextPrimary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Anonymize player names", style = MaterialTheme.typography.bodyMedium, color = PokerColors.TextPrimary)
                    Text(
                        "Replaces names with Seat 1, Seat 2, etc.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
                Switch(checked = anonymizeNames, onCheckedChange = { anonymizeNames = it }, colors = sheetSwitchColors)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Show my hole cards", style = MaterialTheme.typography.bodyMedium, color = PokerColors.TextPrimary)
                    Text(
                        "Include your dealt cards in the shared replay",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
                Switch(checked = showSharerHoleCards, onCheckedChange = { showSharerHoleCards = it }, colors = sheetSwitchColors)
            }

            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    color = PokerColors.ErrorTint,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            PokerPrimaryButton(
                text = if (generating) "Generating Link..." else "Create Share Link",
                loading = generating,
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
                            val cleanBase = com.example.clubpoker.data.canonicalShareBaseUrl(session.serverUrl)
                            val cleanPath = if (resp.path.startsWith("/")) resp.path else "/h/${resp.slug}"
                            shareUrl = "$cleanBase$cleanPath"
                        }.onFailure { err ->
                            error = err.userFriendlyMessage("Failed to create share link")
                        }
                        generating = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            val url = shareUrl
            if (url != null) {
                PokerHairlineDivider()
                PokerSurfaceCard(
                    accentBorder = true,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = PokerColors.GoldBright,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PokerSecondaryButton(
                        text = if (copied) "Copied!" else "Copy Link",
                        icon = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                        accentColor = if (copied) PokerColors.SignalGood else PokerColors.Gold,
                        onClick = {
                            clipboardManager.setText(AnnotatedString(url))
                            copied = true
                        },
                        modifier = Modifier.weight(1f),
                    )

                    PokerPrimaryButton(
                        text = "Share",
                        icon = Icons.Default.Share,
                        containerColor = PokerColors.EmeraldAction,
                        contentColor = Color.White,
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Ace Kicker Hand Replay")
                                putExtra(Intent.EXTRA_TEXT, url)
                            }
                            try {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Hand Replay"))
                            } catch (_: ActivityNotFoundException) {
                                error = "No app available to share link."
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ReplayFairnessCard(
    replay: HandReplayView,
    fourColorDeck: Boolean,
) {
    val proof = replay.fairness
    val seedProof = replay.seedCeremony
    if (proof == null && seedProof == null) return
    val result = remember(replay) { if (proof != null) verifyHandFairness(replay) else null }
    val seedResult = remember(replay) { if (seedProof != null) verifySeedCeremony(replay) else null }
    val runoutVerified = result == null || result.status == FairnessVerificationStatus.VERIFIED
    val seedVerified = seedResult == null || seedResult.status == FairnessVerificationStatus.VERIFIED
    val verified = runoutVerified && seedVerified
    val keySalt = proof?.hash ?: seedProof?.finalSeed ?: ""
    var expanded by remember(replay.handId, keySalt) { mutableStateOf(!verified) }
    var showTechnical by remember(replay.handId, keySalt) { mutableStateOf(!verified) }
    var copiedLabel by remember(replay.handId, keySalt) { mutableStateOf<String?>(null) }
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val accentColor = if (verified) PokerColors.SignalGood else PokerColors.CrimsonFold
    val verifiedContributors = seedResult?.verifiedContributors ?: 0
    val failureReason = seedResult?.takeIf { it.status != FairnessVerificationStatus.VERIFIED }?.reason
        ?: result?.reason
    val headline = com.example.clubpoker.ui.components.FairDealCopy.replayHeadline(verified)
    val subtitle = com.example.clubpoker.ui.components.FairDealCopy.replaySubtitle(
        verified = verified,
        hasRunoutProof = proof != null,
        hasSeedProof = seedProof != null,
        verifiedContributors = verifiedContributors,
        failureReason = failureReason,
    )
    val checklist = com.example.clubpoker.ui.components.FairDealCopy.replayChecklist(
        runoutVerified = runoutVerified,
        hasRunoutProof = proof != null,
        seedVerified = seedVerified,
        hasSeedProof = seedProof != null,
        verifiedContributors = verifiedContributors,
    )

    Surface(
        color = PokerColors.SurfaceDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (verified) Icons.Default.VerifiedUser else Icons.Default.Warning,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = PokerColors.TextMuted,
                )
            }

            if (expanded) {
                PokerHairlineDivider()

                // Plain-English verification checklist
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    checklist.forEach { (label, ok) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Default.VerifiedUser else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (ok) PokerColors.SignalGood else PokerColors.CrimsonFold,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = PokerColors.TextPrimary,
                            )
                        }
                    }
                }

                // Sealed Board Cards visual row (kept front-and-center)
                if (proof != null && proof.runoutCards.isNotEmpty()) {
                    Text(
                        text = "Sealed Board Cards (${proof.runoutCards.size} cards)",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = PokerColors.TextMuted,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        proof.runoutCards.forEach { cardRaw ->
                            PlayingCardView(
                                card = PokerCard(cardRaw),
                                modifier = Modifier.size(width = 30.dp, height = 42.dp),
                                fourColorDeck = fourColorDeck,
                            )
                        }
                    }
                }

                // Nested collapsible Technical Details drawer
                Surface(
                    color = PokerColors.DeepBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PokerColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clickable { showTechnical = !showTechnical }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Technical Details",
                                style = MaterialTheme.typography.labelMedium,
                                color = PokerColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(
                                imageVector = if (showTechnical) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showTechnical) "Hide technical details" else "Show technical details",
                                tint = PokerColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        if (showTechnical) {
                            PokerHairlineDivider()
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (proof != null) {
                                    FairnessMonoField(label = "SHA-256 Hash", value = proof.hash, valueColor = PokerColors.GoldBright)
                                    FairnessMonoField(label = "Salt (256-bit)", value = proof.salt, valueColor = PokerColors.TextPrimary)
                                    FairnessMonoField(label = "Canonical Preimage", value = proof.preimage, valueColor = PokerColors.TextPrimary)

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PokerSecondaryButton(
                                            text = if (copiedLabel == "hash") "Hash Copied" else "Copy Hash",
                                            icon = if (copiedLabel == "hash") Icons.Default.Check else Icons.Default.ContentCopy,
                                            accentColor = if (copiedLabel == "hash") PokerColors.SignalGood else PokerColors.Gold,
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(proof.hash))
                                                copiedLabel = "hash"
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        PokerSecondaryButton(
                                            text = if (copiedLabel == "preimage") "Copied" else "Copy Preimage",
                                            icon = if (copiedLabel == "preimage") Icons.Default.Check else Icons.Default.ContentCopy,
                                            accentColor = if (copiedLabel == "preimage") PokerColors.SignalGood else PokerColors.Gold,
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(proof.preimage))
                                                copiedLabel = "preimage"
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                if (seedProof != null && seedResult != null) {
                                    if (proof != null) {
                                        PokerHairlineDivider()
                                    }
                                    Text(
                                        text = if (seedVerified) {
                                            "Multi-Party Seed Ceremony • Verified (${seedResult.verifiedContributors}/${seedResult.totalContributors} players)"
                                        } else {
                                            "Multi-Party Seed Ceremony • Failed (${seedResult.reason ?: "Mismatch"})"
                                        },
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        color = if (seedVerified) PokerColors.SignalGood else PokerColors.CrimsonFold,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    FairnessMonoField(label = "Server Commit", value = seedProof.serverCommit, valueColor = PokerColors.TextPrimary)
                                    FairnessMonoField(label = "Server Seed (Revealed)", value = seedProof.serverSeed, valueColor = PokerColors.GoldBright)
                                    FairnessMonoField(label = "Final Mixed Seed (CP_SEED_V1)", value = seedProof.finalSeed, valueColor = PokerColors.TextPrimary)
                                    seedProof.contributions.sortedBy { it.seat }.forEach { c ->
                                        val statusTag = when {
                                            c.verified -> "Verified ✓"
                                            c.clientSecret != null -> "Hash Mismatch (Excluded)"
                                            else -> "Timed Out (Excluded)"
                                        }
                                        FairnessMonoField(
                                            label = "Seat ${c.seat + 1} Commit • $statusTag",
                                            value = buildString {
                                                append("commit: ${c.clientCommit}")
                                                if (c.clientSecret != null) append("\nsecret: ${c.clientSecret}")
                                            },
                                            valueColor = if (c.verified) PokerColors.SignalGood else PokerColors.TextMuted,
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
}

@Composable
private fun FairnessMonoField(
    label: String,
    value: String,
    valueColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.TextMuted,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(PokerColors.DeepBg)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = valueColor,
            )
        }
    }
}
