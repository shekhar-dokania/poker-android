package com.example.clubpoker.ui.table

import com.example.clubpoker.data.userFriendlyMessage
import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.clubpoker.billing.StoreProductInfo
import com.example.clubpoker.data.BuyInPreference
import com.example.clubpoker.data.BuyinRequestItem
import com.example.clubpoker.data.CreditCatalogResponse
import com.example.clubpoker.data.CreditPackItem
import com.example.clubpoker.data.GameplayDisplayPrefs
import com.example.clubpoker.data.ServerEnvironment
import com.example.clubpoker.data.TableControlMode
import com.example.clubpoker.data.UserPreferencesStore
import com.example.clubpoker.data.WsConnectionState
import com.example.clubpoker.data.WsDisconnectKind
import com.example.clubpoker.domain.PokerHandEvaluator
import com.example.clubpoker.notifications.TableLiveUpdateHelper
import com.example.clubpoker.notifications.TurnAlertNotificationHelper
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.FloorCommand
import com.example.clubpoker.proto.SeatStatus
import com.example.clubpoker.proto.SeatView
import com.example.clubpoker.proto.ShowMask
import com.example.clubpoker.proto.SignalQuality
import com.example.clubpoker.proto.Street
import com.example.clubpoker.ui.billing.ALLOW_DEV_BILLING_OPTIONS
import com.example.clubpoker.ui.billing.HOSTING_CREDITS_DISCLOSURE
import com.example.clubpoker.ui.billing.PurchaseMode
import com.example.clubpoker.ui.billing.findActivity
import com.example.clubpoker.ui.billing.formatCredits
import com.example.clubpoker.ui.billing.formatHourlyRateSubtitle
import com.example.clubpoker.ui.billing.resolvePackDisplayPrice
import com.example.clubpoker.ui.billing.resolvePurchaseMode
import com.example.clubpoker.ui.common.AvatarPickerBottomSheet
import com.example.clubpoker.data.UserProfileResult
import com.example.clubpoker.ui.common.PokerAvatarBadge
import com.example.clubpoker.ui.common.PokerAvatarCatalog
import com.example.clubpoker.ui.common.PokerHairlineDivider
import com.example.clubpoker.ui.common.PokerPillTone
import com.example.clubpoker.ui.common.PokerPrimaryButton
import com.example.clubpoker.ui.common.PokerSheetDragHandle
import com.example.clubpoker.ui.common.PokerStatusPill
import com.example.clubpoker.ui.common.PokerSurfaceCard
import com.example.clubpoker.ui.common.pokerFilterChipBorder
import com.example.clubpoker.ui.common.pokerFilterChipColors
import com.example.clubpoker.ui.common.pokerOutlinedTextFieldColors
import com.example.clubpoker.ui.common.tabularNumbers
import com.example.clubpoker.ui.theme.PokerColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableScreen(
    viewModel: TableViewModel,
    userPrefs: UserPreferencesStore? = null,
    heroDisplayName: String = "",
    currentAvatarId: String? = null,
    onSaveProfile: (suspend (String, String?) -> Result<UserProfileResult>)? = null,
    onCheckDisplayName: (suspend (String) -> Result<com.example.clubpoker.data.DisplayNameCheckResponse>)? = null,
    onOpenHandHistory: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onOpenTableLedger: (tableIdOrCode: String, tableName: String) -> Unit = { _, _ -> },
    onOpenGrievance: () -> Unit = {},
    onOpenBilling: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenTournamentLobby: (clubId: Long, tournamentId: Long, isDirector: Boolean) -> Unit = { _, _, _ -> },
    onTournamentTableMoved: (toTableId: Long, toTableNumber: Int, toSeat: Int, isFinalTable: Boolean, reason: String) -> Unit = { _, _, _, _, _ -> },
    onTableEndedNotice: (String) -> Unit = {},
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
    onLeaveTable: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(remoteConfig) {
        viewModel.applyRemoteConfig(remoteConfig)
    }
    androidx.compose.runtime.LaunchedEffect(state.tournamentPendingMove) {
        val mv = state.tournamentPendingMove ?: return@LaunchedEffect
        viewModel.consumeTournamentMove()
        onTournamentTableMoved(mv.toTableId, mv.toTableNumber, mv.toSeat, mv.isFinalTable, mv.reason)
    }
    var didAutoLeaveMissingTable by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(state.tableNotFound) {
        if (state.tableNotFound && !didAutoLeaveMissingTable) {
            didAutoLeaveMissingTable = true
            onTableEndedNotice(if (state.isQuickSeat) "This Quick Seat table has ended." else "This table has ended.")
            onLeaveTable()
        }
    }
    val storeProducts by viewModel.storeProducts.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptic = LocalHapticFeedback.current
    val effectivePrefs = remember(userPrefs, context) { userPrefs ?: UserPreferencesStore(context) }
    val feedback = remember(context) { PokerFeedbackEngine(context) }
    androidx.compose.runtime.DisposableEffect(feedback) {
        onDispose { feedback.release() }
    }

    // Reconnect / resync WebSocket immediately when returning from background or screen lock
    val lifecycleOwner = LocalLifecycleOwner.current
    var wasBackgrounded by remember { mutableStateOf(false) }
    var isAppBackgrounded by remember { mutableStateOf(false) }
    var lastAlertedTurnKey by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    val alertTableId = state.numericTableId ?: state.tableIdOrCode.toLongOrNull() ?: 0L
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, viewModel, context, alertTableId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    isAppBackgrounded = true
                    feedback.setForegroundActive(false)
                }
                Lifecycle.Event.ON_STOP -> {
                    wasBackgrounded = true
                    isAppBackgrounded = true
                    feedback.setForegroundActive(false)
                }
                Lifecycle.Event.ON_RESUME -> {
                    isAppBackgrounded = false
                    feedback.setForegroundActive(true)
                    if (alertTableId > 0L) {
                        TurnAlertNotificationHelper.cancelTurnAlert(context, alertTableId)
                    }
                    if (wasBackgrounded) {
                        wasBackgrounded = false
                        viewModel.onAppResumed()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (alertTableId > 0L) {
                TurnAlertNotificationHelper.cancelTurnAlert(context, alertTableId)
                TableLiveUpdateHelper.cancelLiveTableUpdate(context, alertTableId)
            }
        }
    }

    // Background "Your Turn" high-priority local alert (fires once per turnToken)
    androidx.compose.runtime.LaunchedEffect(
        isAppBackgrounded,
        state.isHeroTurn,
        state.turnToken,
        state.tableTerminated,
        state.isPaused,
        alertTableId,
    ) {
        if (alertTableId <= 0L) return@LaunchedEffect
        val turnKey = alertTableId to state.turnToken
        if (isAppBackgrounded && state.isHeroTurn && !state.tableTerminated && !state.isPaused) {
            if (lastAlertedTurnKey != turnKey) {
                lastAlertedTurnKey = turnKey
                val heroStreetBet = state.heroSeat?.streetBet ?: 0L
                val toCall = (state.currentBet - heroStreetBet).coerceAtLeast(0L)
                val remainingSeconds = ((state.turnRemainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                TurnAlertNotificationHelper.showTurnAlert(
                    context = context,
                    tableId = alertTableId,
                    tableName = state.tableName,
                    toCall = toCall,
                    remainingSeconds = remainingSeconds,
                )
            }
        } else {
            TurnAlertNotificationHelper.cancelTurnAlert(context, alertTableId)
            if (!state.isHeroTurn || state.tableTerminated) {
                lastAlertedTurnKey = null
            }
        }
    }

    var displayPrefs by remember { mutableStateOf(effectivePrefs.loadDisplayPrefs()) }

    // Android 16 Live Update (status bar pill, Samsung Now Bar, and Lock Screen card)
    val liveHeroSeat = state.heroSeat
    val liveHeroToCall = if (liveHeroSeat != null) {
        (state.currentBet - liveHeroSeat.streetBet).coerceAtLeast(0L)
    } else {
        0L
    }
    val liveHeroStack = liveHeroSeat?.stack ?: 0L
    val liveHeroCards = if (displayPrefs.showLiveActivityCards) liveHeroSeat?.holeCards.orEmpty() else emptyList()
    val liveBoardCards = state.boardA
    val liveCardsKey = liveHeroCards.joinToString(",") { it.canonicalCode } + "|" +
        liveBoardCards.joinToString(",") { it.canonicalCode } + "|" + state.isDoubleBoard
    androidx.compose.runtime.LaunchedEffect(
        alertTableId,
        liveHeroSeat != null,
        state.tableTerminated,
        state.isPaused,
        state.isHeroTurn,
        state.handId,
        state.potTotal,
        liveHeroToCall,
        liveHeroStack,
        liveCardsKey,
    ) {
        if (alertTableId <= 0L) return@LaunchedEffect
        if (liveHeroSeat != null && !state.tableTerminated) {
            val remainingSeconds = ((state.turnRemainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
            val tableName = state.tableName
            val blindsLabel = "${state.smallBlind}/${state.bigBlind}"
            val isHeroTurn = state.isHeroTurn
            val isPaused = state.isPaused
            val potTotal = state.potTotal
            val handId = state.handId
            val isDoubleBoard = state.isDoubleBoard
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                TableLiveUpdateHelper.upsertLiveTableUpdate(
                    context = context,
                    tableId = alertTableId,
                    tableName = tableName,
                    blindsLabel = blindsLabel,
                    isHeroTurn = isHeroTurn,
                    isPaused = isPaused,
                    toCall = liveHeroToCall,
                    potChips = potTotal,
                    heroStack = liveHeroStack,
                    remainingSeconds = remainingSeconds,
                    handNumber = handId,
                    holeCards = liveHeroCards,
                    boardCards = liveBoardCards,
                    isDoubleBoard = isDoubleBoard,
                )
            }
        } else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                TableLiveUpdateHelper.cancelLiveTableUpdate(context, alertTableId)
            }
        }
    }

    androidx.compose.runtime.DisposableEffect(activity, displayPrefs.tableScreenPrivacy) {
        val window = activity?.window
        if (displayPrefs.tableScreenPrivacy) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    val density = LocalDensity.current
    var settingsOpen by remember { mutableStateOf(false) }
    var floorControlsOpen by remember { mutableStateOf(false) }
    var gameSettingsOpen by remember { mutableStateOf(false) }
    var buyinRequestsOpen by remember { mutableStateOf(false) }
    var selectedManageSeat by remember { mutableStateOf<SeatView?>(null) }
    var selectedIntelSeat by remember { mutableStateOf<SeatView?>(null) }
    var showStatsPaywall by remember { mutableStateOf(false) }
    var intelRefreshNonce by remember { mutableStateOf(0) }
    var kickConfirmTarget by remember { mutableStateOf<SeatView?>(null) }
    var showRealFeltGuide by remember { mutableStateOf(false) }
    var bottomControlsHeightPx by remember { mutableStateOf(0) }
    var avatarPickerOpen by remember { mutableStateOf(false) }
    var buyInSeatTarget by remember { mutableStateOf<Int?>(null) }
    var heroSeatActionsOpen by remember { mutableStateOf(false) }
    var topUpOpen by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }
    var recentChatEmojis by remember { mutableStateOf(effectivePrefs.loadRecentChatEmojis()) }
    var showSitDownGreet by remember { mutableStateOf(false) }
    var didOfferSitDownGreet by remember { mutableStateOf(false) }
    val canManage = state.canManageTable

    val isHeroSeated = state.heroSeat != null
    androidx.compose.runtime.LaunchedEffect(isHeroSeated) {
        if (isHeroSeated && !didOfferSitDownGreet) {
            didOfferSitDownGreet = true
            showSitDownGreet = true
            kotlinx.coroutines.delay(6_000L)
            showSitDownGreet = false
        } else if (!isHeroSeated) {
            showSitDownGreet = false
        }
    }

    androidx.compose.runtime.LaunchedEffect(
        floorControlsOpen,
        buyinRequestsOpen,
        state.pendingBuyinRequestCount,
        canManage,
    ) {
        if ((floorControlsOpen || buyinRequestsOpen) && canManage) {
            viewModel.loadBuyinRequests()
        }
    }

    androidx.compose.runtime.LaunchedEffect(displayPrefs.controlMode, displayPrefs.hasSeenRealFeltGuide) {
        if (displayPrefs.controlMode == TableControlMode.REAL_WORLD && !displayPrefs.hasSeenRealFeltGuide) {
            showRealFeltGuide = true
        }
    }

    androidx.compose.runtime.LaunchedEffect(displayPrefs.chatMuted) {
        viewModel.setChatMuted(displayPrefs.chatMuted)
    }
    androidx.compose.runtime.LaunchedEffect(chatOpen) {
        viewModel.setChatOpen(chatOpen)
    }
    var showTerminateDialog by remember { mutableStateOf(false) }
    var showFairnessDialog by remember { mutableStateOf(false) }
    var fairnessCopied by remember { mutableStateOf(false) }
    var feltEffects by remember { mutableStateOf<List<FeltEffect>>(emptyList()) }
    var nextEffectId by remember { mutableStateOf(1L) }
    var pendingHeroFoldKinematics by remember { mutableStateOf<Pair<Long, FoldGestureKinematics>?>(null) }
    var pendingHeroChipKinematics by remember { mutableStateOf<Pair<Long, ChipGestureKinematics>?>(null) }

    androidx.compose.runtime.LaunchedEffect(state.handId) {
        pendingHeroFoldKinematics = null
        pendingHeroChipKinematics = null
    }

    fun pushFeltEffect(kind: FeltEffectKind) {
        val id = nextEffectId++
        feltEffects = (feltEffects + FeltEffect(id, kind)).takeLast(12)
    }

    fun playQuickButtonFeedback(kind: ActionKind) {
        val cue = when (kind) {
            ActionKind.CHECK -> PokerCue.CHECK_KNOCK
            ActionKind.CALL -> PokerCue.CHIP_CALL
            ActionKind.BET, ActionKind.RAISE_TO -> PokerCue.CHIP_BET
            ActionKind.ALL_IN -> PokerCue.ALL_IN
            ActionKind.FOLD -> PokerCue.FOLD_MUCK
            else -> PokerCue.CHIP_CALL
        }
        feedback.play(cue, displayPrefs.soundEffectsEnabled, displayPrefs.hapticsEnabled)
    }

    // Soft chime + gentle attention pulse when action arrives on Hero
    androidx.compose.runtime.LaunchedEffect(state.isHeroTurn, state.turnToken) {
        if (state.isHeroTurn) {
            feedback.play(
                cue = PokerCue.YOUR_TURN,
                playSound = displayPrefs.soundEffectsEnabled,
                playHaptic = displayPrefs.hapticsEnabled,
            )
        }
    }

    // Card deal flick sound / dramatic sweat reveal whenever new community cards hit the felt
    var lastBoardSize by remember(state.handId) { mutableStateOf(0) }
    var lastBoardBSize by remember(state.handId) { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(state.handId, state.boardA.size, state.boardB.size) {
        val grewA = state.boardA.size > lastBoardSize
        val grewB = state.boardB.size > lastBoardBSize
        if (grewA || grewB) {
            if (state.isAllInRunout) {
                feedback.play(
                    cue = PokerCue.SWEAT_REVEAL,
                    playSound = displayPrefs.soundEffectsEnabled,
                    playHaptic = displayPrefs.hapticsEnabled,
                )
            } else if (grewA) {
                feedback.play(
                    cue = PokerCue.CARD_DEAL,
                    playSound = displayPrefs.soundEffectsEnabled,
                    playHaptic = false,
                )
            }
        }
        lastBoardSize = state.boardA.size
        lastBoardBSize = state.boardB.size
    }

    // Subtle heartbeat pulse while sweating the next upcoming street during an all-in runout
    androidx.compose.runtime.LaunchedEffect(
        state.handId,
        state.isAllInRunout,
        state.isPaused,
        state.boardA.size,
        state.boardB.size,
    ) {
        val awaitingBoard = state.boardA.size < 5 || (state.isDoubleBoard && state.boardB.size < 5)
        if (state.isAllInRunout && !state.isPaused && awaitingBoard) {
            kotlinx.coroutines.delay(520L)
            feedback.play(
                cue = PokerCue.SWEAT_PULSE,
                playSound = displayPrefs.soundEffectsEnabled,
                playHaptic = displayPrefs.hapticsEnabled,
            )
        }
    }

    // Table-wide on-felt action animations & opponent audio cues (one-shot stream so rapid street Deal never swallows the closing action)
    val heroSeatIdx = state.heroSeat?.seat
    val currentHeroSeatIdx by androidx.compose.runtime.rememberUpdatedState(heroSeatIdx)
    val currentPlaySound by androidx.compose.runtime.rememberUpdatedState(displayPrefs.soundEffectsEnabled)
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.actionEffectEvents.collect { (seatIdx, kind) ->
            val isOpponent = seatIdx != currentHeroSeatIdx
            val nowMs = android.os.SystemClock.uptimeMillis()
            when (kind) {
                ActionKind.CHECK -> {
                    pushFeltEffect(FeltEffectKind.CheckKnock(seatIdx))
                    if (isOpponent) feedback.play(PokerCue.CHECK_KNOCK, currentPlaySound, false)
                }
                ActionKind.FOLD -> {
                    val kin = if (!isOpponent) {
                        val pending = pendingHeroFoldKinematics
                        pendingHeroFoldKinematics = null
                        if (pending != null && nowMs - pending.first <= 2500L) pending.second else FoldGestureKinematics.defaultSubtle()
                    } else {
                        FoldGestureKinematics.defaultSubtle()
                    }
                    pushFeltEffect(FeltEffectKind.CardMuck(seatIdx, kin))
                    if (isOpponent) feedback.play(PokerCue.FOLD_MUCK, currentPlaySound, false)
                }
                ActionKind.ALL_IN, ActionKind.CALL, ActionKind.BET, ActionKind.RAISE_TO -> {
                    val snap = viewModel.uiState.value
                    val bb = snap.bigBlind.coerceAtLeast(1L)
                    val seatBet = snap.seats.firstOrNull { it.seat == seatIdx }?.streetBet ?: 0L
                    val isAllIn = kind == ActionKind.ALL_IN
                    val resolvedAmount = when {
                        seatBet > 0L -> seatBet
                        snap.currentBet > 0L -> snap.currentBet
                        isAllIn -> bb * 10L
                        else -> bb
                    }
                    val chipColor = pokerBetChipColor(resolvedAmount, bb)
                    val defaultKin = when (kind) {
                        ActionKind.ALL_IN -> ChipGestureKinematics.opponentAllIn()
                        ActionKind.CALL -> ChipGestureKinematics.defaultSubtle(isAllIn = false)
                        else -> ChipGestureKinematics.opponentBet()
                    }
                    val kin = if (!isOpponent) {
                        val pending = pendingHeroChipKinematics
                        pendingHeroChipKinematics = null
                        if (pending != null && nowMs - pending.first <= 2500L) pending.second else defaultKin
                    } else {
                        defaultKin
                    }
                    pushFeltEffect(FeltEffectKind.ChipFlight(seatIdx, isAllIn = isAllIn, chipColor = chipColor, kinematics = kin))
                    if (isOpponent) {
                        val cue = when (kind) {
                            ActionKind.ALL_IN -> PokerCue.ALL_IN
                            ActionKind.CALL -> PokerCue.CHIP_CALL
                            else -> PokerCue.CHIP_BET
                        }
                        feedback.play(cue, currentPlaySound, false)
                    }
                }
                else -> {}
            }
        }
    }

    // Pot sweep animation + chip rake celebration when a hand awards chips
    val heroWonThisHand = remember(state.lastAwards, heroSeatIdx) {
        heroSeatIdx != null && state.lastAwards.any { heroSeatIdx in it.winnerSeats && it.amountEach > 0L }
    }
    var lastAwardedHandId by remember { mutableStateOf(-1L) }
    androidx.compose.runtime.LaunchedEffect(state.handId, state.lastAwards) {
        if (state.lastAwards.isNotEmpty() && state.handId != lastAwardedHandId) {
            lastAwardedHandId = state.handId
            state.lastAwards.flatMap { it.winnerSeats }.distinct().forEach { wSeat ->
                pushFeltEffect(FeltEffectKind.PotSweep(wSeat))
            }
            feedback.play(
                cue = PokerCue.POT_WIN,
                playSound = displayPrefs.soundEffectsEnabled,
                playHaptic = heroWonThisHand && displayPrefs.hapticsEnabled,
            )
        }
    }

    Scaffold(
        containerColor = PokerColors.DeepBg,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Compact Top Bar
                TableTopBar(
                    state = state,
                    onBack = {
                        onLeaveTable()
                    },
                    onOpenHandHistory = {
                        val historyTarget = state.numericTableId?.toString() ?: state.tableIdOrCode
                        onOpenHandHistory(historyTarget, state.tableName)
                    },
                    onOpenTableLedger = {
                        val ledgerTarget = state.numericTableId?.toString() ?: state.tableIdOrCode
                        onOpenTableLedger(ledgerTarget, state.tableName)
                    },
                    onOpenFairness = {
                        fairnessCopied = false
                        showFairnessDialog = true
                    },
                    onOpenSettings = { settingsOpen = true },
                    onOpenBuyinRequests = { buyinRequestsOpen = true },
                )

                // Compact Tournament HUD Strip (tappable to open Tournament Lobby)
                val hud = state.tournamentHud
                if (state.inTournamentMode && hud != null) {
                    val tClubId = state.tournamentClubId ?: state.clubId
                    val tId = state.tournamentId
                    TournamentTableHudStrip(
                        hud = hud,
                        tournamentName = state.tournamentName,
                        onClick = {
                            if (tClubId != null && tId != null) {
                                onOpenTournamentLobby(tClubId, tId, state.tournamentIsDirector)
                            }
                        },
                    )
                }

                // Director Announcement Top Banner
                val ann = state.tournamentAnnouncement
                if (ann != null) {
                    com.example.clubpoker.ui.common.TopMessageBanner(
                        message = "Director: ${ann.message}",
                        tone = com.example.clubpoker.ui.common.TopBannerTone.NOTICE,
                        opaqueBackground = true,
                        onDismiss = { viewModel.dismissTournamentAnnouncement() },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                // Final-Table Rail Mode bar for busted / spectating tournament railbirds
                val railSummary = remember(state.isTournamentMode, state.heroSeat, state.tableTerminated, state.seats) {
                    computeRailModeSummary(state)
                }
                if (railSummary != null) {
                    FinalTableRailBar(
                        summary = railSummary,
                        onCrowdReaction = { emoji ->
                            when (emoji) {
                                "🔥" -> viewModel.sendChatReaction(PresetReaction.FIRE)
                                "👏" -> viewModel.sendChatReaction(PresetReaction.CLAP)
                                else -> viewModel.sendChatText(emoji)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                val notice = state.noticeBanner
                val showTransientNotice = notice != null &&
                    !(notice.startsWith("Low hosting credits:") && (state.showLowCreditsAlertPill || !state.isFundingOwner))
                val alert = state.lowCreditsAlert

                // Reusable Poker Felt Arena
                val tableArenaContent: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth()
                                .widthIn(max = 760.dp),
                        ) {
                            PortraitPokerFelt(
                                state = state,
                                displayPrefs = displayPrefs,
                                feltEffects = feltEffects,
                                canManage = canManage,
                                statsEnabled = remoteConfig.stats.enabled,
                                onEffectFinished = { id -> feltEffects = feltEffects.filterNot { it.id == id } },
                                onToggleBigBlinds = {
                                    val next = !displayPrefs.displayInBigBlinds
                                    effectivePrefs.setDisplayInBigBlinds(next)
                                    displayPrefs = displayPrefs.copy(displayInBigBlinds = next)
                                },
                                onTapEmptySeat = { seatIdx -> if (!state.inTournamentMode) buyInSeatTarget = seatIdx },
                                onTapHeroSeat = {
                                    if (remoteConfig.stats.enabled) {
                                        viewModel.refreshTableHud()
                                    }
                                    heroSeatActionsOpen = true
                                },
                                onTapOpponentSeat = { seat ->
                                    if (canManage) {
                                        viewModel.refreshTableMetadata()
                                    }
                                    if (remoteConfig.stats.enabled) {
                                        selectedIntelSeat = seat
                                    } else if (canManage) {
                                        selectedManageSeat = seat
                                    }
                                },
                                onDealNextHand = { viewModel.startHand() },
                                onResumeTable = { viewModel.pauseTable(false) },
                                onOpenRefill = { viewModel.openRefillSheet() },
                                onCancelQueuedAction = { viewModel.cancelQueuedOfflineAction() },
                            )
                        }

                        // Floating Break Countdown Overlay during synchronized tournament breaks
                        val activeBreak = state.tournamentBreak
                        if (state.inTournamentMode && activeBreak != null && !state.tableTerminated) {
                            TournamentBreakOverlayCard(
                                breakState = activeBreak,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .zIndex(35f),
                            )
                        }

                        // Rebuy / Add-on floating pills when eligible in RebuyAddon tournaments
                        if (state.inTournamentMode && (state.tournamentCanRebuy || state.tournamentCanAddon) && !state.tableTerminated) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp)
                                    .zIndex(25f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (state.tournamentCanRebuy) {
                                    Button(
                                        enabled = !state.tournamentActionBusy,
                                        onClick = { viewModel.tournamentRebuy() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PokerColors.Gold,
                                            contentColor = Color(0xFF1A1304),
                                        ),
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text("Rebuy (${state.tournamentRebuyCost})", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                    }
                                }
                                if (state.tournamentCanAddon) {
                                    Button(
                                        enabled = !state.tournamentActionBusy,
                                        onClick = { viewModel.tournamentAddon() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PokerColors.EmeraldAction,
                                            contentColor = Color.White,
                                        ),
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text("Add-on (${state.tournamentAddonCost})", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }

                        // Floating top notice overlay (zero layout shift; never pushes the felt down)
                        if ((state.showLowCreditsAlertPill && alert != null && !state.isQuickSeat) || showTransientNotice) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .zIndex(30f)
                                    .fillMaxWidth()
                                    .widthIn(max = 600.dp)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = state.showLowCreditsAlertPill && alert != null && !state.isQuickSeat,
                                    enter = fadeIn(tween(120)),
                                    exit = fadeOut(tween(120)),
                                ) {
                                    if (alert != null) {
                                        LowCreditsAlertPill(
                                            alert = alert,
                                            onRefill = { viewModel.openRefillSheet() },
                                            onDismiss = { viewModel.dismissLowCreditsAlert() },
                                        )
                                    }
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showTransientNotice,
                                    enter = fadeIn(tween(120)),
                                    exit = fadeOut(tween(120)),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xEE182620))
                                            .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(12.dp))
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = notice.orEmpty(),
                                            color = PokerColors.Gold,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        TextButton(
                                            onClick = { viewModel.dismissNotice() },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        ) {
                                            Text("OK", color = PokerColors.Gold, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2, 3 & 4. Table Arena + Controls
                val lastBuyInTableKey = state.numericTableId?.toString() ?: state.tableIdOrCode
                androidx.compose.runtime.LaunchedEffect(lastBuyInTableKey, state.tableIdOrCode) {
                    if (state.lastBuyInAmount == null) {
                        val saved = effectivePrefs.loadTableLastBuyIn(lastBuyInTableKey)
                            ?: effectivePrefs.loadTableLastBuyIn(state.tableIdOrCode)
                        if (saved != null) {
                            viewModel.recordLastBuyInAmount(saved)
                        }
                    }
                }
                androidx.compose.runtime.LaunchedEffect(lastBuyInTableKey, state.tableIdOrCode, state.lastBuyInAmount) {
                    val amt = state.lastBuyInAmount
                    if (amt != null && amt > 0L) {
                        effectivePrefs.saveTableLastBuyIn(lastBuyInTableKey, amt)
                        if (state.tableIdOrCode != lastBuyInTableKey) {
                            effectivePrefs.saveTableLastBuyIn(state.tableIdOrCode, amt)
                        }
                    }
                }
                val resolvedQuickReloadAmount = remember(
                    state.lastBuyInAmount,
                    state.minBuyin,
                    state.maxBuyin,
                    remoteConfig.quickSeat.reloadAmount,
                ) {
                    resolveQuickReloadAmount(
                        lastBuyInAmount = state.lastBuyInAmount,
                        minBuyin = state.minBuyin,
                        maxBuyin = state.maxBuyin,
                        fallbackAmount = remoteConfig.quickSeat.reloadAmount,
                    )
                }
                val cashRebuyLabel = remember(state.isQuickSeat, resolvedQuickReloadAmount) {
                    if (state.isQuickSeat) {
                        "Reload ${NumberFormat.getIntegerInstance(Locale.US).format(resolvedQuickReloadAmount)}"
                    } else {
                        "Rebuy Chips"
                    }
                }
                val onCashRebuyAction: () -> Unit = {
                    if (state.isQuickSeat) {
                        viewModel.reloadQuickSeatChips(resolvedQuickReloadAmount)
                    } else {
                        topUpOpen = true
                    }
                }
                if (displayPrefs.controlMode == TableControlMode.REAL_WORLD) {
                    // Pokerrrr-style Split-Screen: Top Table Arena + Gold Rail + Bottom Personal Felt Mat + Radial Betting Wheel
                    RealWorldSplitTableLayout(
                        state = state,
                        displayPrefs = displayPrefs,
                        feedback = feedback,
                        onAction = { kind, amt -> viewModel.sendAction(kind, amt) },
                        onRit = { accept -> viewModel.respondRit(accept) },
                        onShowCards = { mask, customMask -> viewModel.showCards(mask, customMask) },
                        onRabbitHunt = { viewModel.requestRabbitHunt() },
                        onOpenTopUp = onCashRebuyAction,
                        rebuyCtaLabel = cashRebuyLabel,
                        onToggleSitOut = { sittingOut -> viewModel.toggleSitOut(sittingOut) },
                        onActivateTimebank = { viewModel.activateTimebank() },
                        onSetPreAction = { kind, expectedBet -> viewModel.setPreAction(kind, expectedBet) },
                        onOpenGuide = { showRealFeltGuide = true },
                        onBottomMatHeightChanged = { hPx -> bottomControlsHeightPx = hPx },
                        onSaveWheelPosition = { nx, ny ->
                            effectivePrefs.setRadialWheelPosition(nx, ny)
                            displayPrefs = displayPrefs.copy(radialWheelPosX = nx, radialWheelPosY = ny)
                        },
                        onHeroFoldKinematics = { kin ->
                            pendingHeroFoldKinematics = android.os.SystemClock.uptimeMillis() to kin
                        },
                        onHeroChipActionKinematics = { kin ->
                            pendingHeroChipKinematics = android.os.SystemClock.uptimeMillis() to kin
                        },
                        tableContent = tableArenaContent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                } else {
                    // Quick Buttons mode: Full Oval Felt + Hero Hole Cards + Fixed-Height One-Handed Action Dock
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        tableArenaContent()
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { bottomControlsHeightPx = it.height },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp),
                        ) {
                        HeroZone(
                            state = state,
                            displayPrefs = displayPrefs,
                            feedback = feedback,
                            onRit = { accept -> viewModel.respondRit(accept) },
                            onShowCards = { mask, customMask -> viewModel.showCards(mask, customMask) },
                            onRabbitHunt = { viewModel.requestRabbitHunt() },
                            onFoldByMuckKinematics = { kin ->
                                pendingHeroFoldKinematics = android.os.SystemClock.uptimeMillis() to kin
                            },
                            onFoldByMuck = { viewModel.sendAction(ActionKind.FOLD, 0L) },
                            onToggleSitOut = { sittingOut -> viewModel.toggleSitOut(sittingOut) },
                            onOpenTopUp = { topUpOpen = true },
                        )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 166.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = state.isHeroTurn,
                                enter = fadeIn(tween(140)),
                                exit = fadeOut(tween(110)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PokerColors.SurfaceDark),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    OneHandedActionBar(
                                        state = state,
                                        displayPrefs = displayPrefs,
                                        onActivateTimebank = { viewModel.activateTimebank() },
                                        onAction = { kind, amt ->
                                            val nowMs = android.os.SystemClock.uptimeMillis()
                                            when (kind) {
                                                ActionKind.FOLD -> pendingHeroFoldKinematics = nowMs to FoldGestureKinematics.buttonTap()
                                                ActionKind.CALL, ActionKind.BET, ActionKind.RAISE_TO, ActionKind.ALL_IN ->
                                                    pendingHeroChipKinematics = nowMs to ChipGestureKinematics.smoothSlide(kind == ActionKind.ALL_IN)
                                                else -> {}
                                            }
                                            playQuickButtonFeedback(kind)
                                            viewModel.sendAction(kind, amt)
                                        },
                                    )
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = !state.isHeroTurn,
                                enter = fadeIn(tween(140)),
                                exit = fadeOut(tween(100)),
                            ) {
                                val preActionOptions = remember(state, displayPrefs.displayInBigBlinds) {
                                    computePreActionOptions(state, displayPrefs.displayInBigBlinds)
                                }
                                val showDockCashRebuy = computeShowCashRebuyCta(
                                    inTournamentMode = state.inTournamentMode,
                                    isQuickSeat = state.isQuickSeat,
                                    heroStack = state.heroSeat?.stack,
                                    heroStatus = state.heroSeat?.status,
                                    isHeroTurn = state.isHeroTurn,
                                    isPaused = state.isPaused,
                                    tableTerminated = state.tableTerminated,
                                    street = state.street,
                                    heroHasHoleCards = state.heroSeat?.let {
                                        it.holeCards.isNotEmpty() || it.holeCardCount > 0
                                    } ?: false,
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 600.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (showDockCashRebuy) {
                                        Button(
                                            onClick = onCashRebuyAction,
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = PokerColors.Gold,
                                                contentColor = Color(0xFF1A1304),
                                            ),
                                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .padding(vertical = 4.dp)
                                                .testTag("cash_rebuy_cta"),
                                        ) {
                                            Text(cashRebuyLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }
                                    } else if (preActionOptions.isNotEmpty()) {
                                        PreActionToggleBar(
                                            options = preActionOptions,
                                            viewerPreAction = state.viewerPreAction,
                                            viewerPreActionAmount = state.viewerPreActionAmount,
                                            currentBet = state.currentBet,
                                            hapticsEnabled = displayPrefs.hapticsEnabled,
                                            onSelect = { opt -> viewModel.setPreAction(opt.kind, opt.expectedBet) },
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                        )
                                    }
                                    IdleActionDockFooter(state = state)
                                }
                            }
                        }
                    }
                }
            }

            // Floating thumb-zone chat button, unread badge, quick reactions & incoming preview pill
            // Measured dynamically above lower controls (mat in Real-World, HeroZone+Dock in Quick Buttons)
            if (!state.takenOverByOtherDevice && state.tableLoadError == null) {
                val measuredBottomDp = with(density) { bottomControlsHeightPx.toDp() }
                val chatBottomPadding = if (bottomControlsHeightPx > 0) {
                    measuredBottomDp + 8.dp
                } else {
                    if (displayPrefs.controlMode == TableControlMode.REAL_WORLD) 260.dp else 174.dp
                }
                FloatingChatOverlay(
                    bottomPadding = chatBottomPadding,
                    onLeft = displayPrefs.chatFabOnLeft,
                    unreadCount = state.unreadChatCount,
                    chatMuted = displayPrefs.chatMuted,
                    previewMessage = state.latestChatPreview,
                    chatOpen = chatOpen,
                    hapticsEnabled = displayPrefs.hapticsEnabled,
                    showQuickGreet = showSitDownGreet,
                    onSnapSide = { left ->
                        effectivePrefs.setChatFabOnLeft(left)
                        displayPrefs = displayPrefs.copy(chatFabOnLeft = left)
                    },
                    onOpenChat = {
                        showSitDownGreet = false
                        chatOpen = true
                    },
                    onDismissPreview = { viewModel.dismissChatPreview() },
                    onSendReaction = { viewModel.sendChatReaction(it) },
                    onSendQuickGreet = {
                        showSitDownGreet = false
                        viewModel.sendChatText("Hi all! Good luck!")
                    },
                )
            }

            if (showRealFeltGuide) {
                RealFeltGuideOverlay(
                    onDismiss = {
                        showRealFeltGuide = false
                        effectivePrefs.markRealFeltGuideSeen()
                        displayPrefs = displayPrefs.copy(hasSeenRealFeltGuide = true)
                    },
                )
            }

            // Takeover / Load Error Blocking Overlay
            if (state.takenOverByOtherDevice || state.tableLoadError != null) {
                TableBlockingOverlay(
                    state = state,
                    onOpenTableLedger = onOpenTableLedger,
                    onRetryConnection = { viewModel.retryConnection() },
                    onLeaveTable = onLeaveTable,
                )
            }
        }
    }

    TableModalsAndDialogs(
        viewModel = viewModel,
        state = state,
        effectivePrefs = effectivePrefs,
        displayPrefs = displayPrefs,
        onDisplayPrefsChange = { displayPrefs = it },
        storeProducts = storeProducts,
        activity = activity,
        heroDisplayName = heroDisplayName,
        currentAvatarId = currentAvatarId,
        canManage = canManage,
        remoteConfig = remoteConfig,
        buyInSeatTarget = buyInSeatTarget,
        onBuyInSeatTargetChange = { buyInSeatTarget = it },
        heroSeatActionsOpen = heroSeatActionsOpen,
        onHeroSeatActionsOpenChange = { heroSeatActionsOpen = it },
        topUpOpen = topUpOpen,
        onTopUpOpenChange = { topUpOpen = it },
        chatOpen = chatOpen,
        onChatOpenChange = { chatOpen = it },
        recentChatEmojis = recentChatEmojis,
        onRecentChatEmojisChange = { recentChatEmojis = it },
        selectedIntelSeat = selectedIntelSeat,
        onSelectedIntelSeatChange = { selectedIntelSeat = it },
        showStatsPaywall = showStatsPaywall,
        onShowStatsPaywallChange = { showStatsPaywall = it },
        intelRefreshNonce = intelRefreshNonce,
        onIntelRefreshNonceChange = { intelRefreshNonce = it },
        kickConfirmTarget = kickConfirmTarget,
        onKickConfirmTargetChange = { kickConfirmTarget = it },
        avatarPickerOpen = avatarPickerOpen,
        onAvatarPickerOpenChange = { avatarPickerOpen = it },
        showFairnessDialog = showFairnessDialog,
        onShowFairnessDialogChange = { showFairnessDialog = it },
        showTerminateDialog = showTerminateDialog,
        onShowTerminateDialogChange = { showTerminateDialog = it },
        onSaveProfile = onSaveProfile,
        onCheckDisplayName = onCheckDisplayName,
        onOpenHandHistory = onOpenHandHistory,
        onOpenBilling = onOpenBilling,
        onOpenStats = onOpenStats,
        onOpenTournamentLobby = onOpenTournamentLobby,
        onLeaveTable = onLeaveTable,
    )

    TableSettingsAndFloorSheets(
        viewModel = viewModel,
        state = state,
        effectivePrefs = effectivePrefs,
        displayPrefs = displayPrefs,
        onDisplayPrefsChange = { displayPrefs = it },
        currentAvatarId = currentAvatarId,
        heroDisplayName = heroDisplayName,
        canManage = canManage,
        remoteConfig = remoteConfig,
        settingsOpen = settingsOpen,
        onSettingsOpenChange = { settingsOpen = it },
        floorControlsOpen = floorControlsOpen,
        onFloorControlsOpenChange = { floorControlsOpen = it },
        gameSettingsOpen = gameSettingsOpen,
        onGameSettingsOpenChange = { gameSettingsOpen = it },
        buyinRequestsOpen = buyinRequestsOpen,
        onBuyinRequestsOpenChange = { buyinRequestsOpen = it },
        selectedManageSeat = selectedManageSeat,
        onSelectedManageSeatChange = { selectedManageSeat = it },
        onRequestKick = { kickConfirmTarget = it },
        onOpenAvatarPicker = if (onSaveProfile != null) {
            {
                settingsOpen = false
                avatarPickerOpen = true
            }
        } else {
            null
        },
        onOpenRealFeltGuide = {
            settingsOpen = false
            showRealFeltGuide = true
        },
        onOpenTerminateDialog = {
            settingsOpen = false
            showTerminateDialog = true
        },
        onOpenFairnessDialog = {
            settingsOpen = false
            showFairnessDialog = true
        },
        onOpenGrievance = {
            settingsOpen = false
            onOpenGrievance()
        },
        onOpenStats = {
            settingsOpen = false
            onOpenStats()
        },
        onLeaveTable = onLeaveTable,
    )
}

@Composable
private fun TableBlockingOverlay(
    state: TableUiState,
    onOpenTableLedger: (tableIdOrCode: String, tableName: String) -> Unit,
    onRetryConnection: () -> Unit,
    onLeaveTable: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD6040A08))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        PokerSurfaceCard(
            accentBorder = true,
            cornerRadius = 20.dp,
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val isTableEnded = state.tableNotFound || (state.tableTerminated && state.isQuickSeat)
                Text(
                    text = when {
                        isTableEnded -> "Table Ended"
                        state.tableTerminated -> "Table Terminated"
                        state.takenOverByOtherDevice -> "Session Taken Over"
                        else -> "Unable to Load Table"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.GoldBright,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = when {
                        isTableEnded -> state.tableLoadError?.takeIf { it.isNotBlank() }
                            ?: if (state.isQuickSeat) "This Quick Seat table has ended." else "This table has ended."
                        state.takenOverByOtherDevice ->
                            "This seat session was opened on another device. Return to the lobby or reconnect here."
                        else -> state.tableLoadError.orEmpty()
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = PokerColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isTableEnded) {
                        if (state.tableTerminated) {
                            OutlinedButton(
                                onClick = {
                                    val ledgerTarget = state.numericTableId?.toString() ?: state.tableIdOrCode
                                    onOpenTableLedger(ledgerTarget, state.tableName)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PokerColors.BorderGold),
                            ) {
                                Text("View Ledger", color = PokerColors.GoldBright, maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onRetryConnection,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PokerColors.BorderSubtle),
                            ) {
                                Text(if (state.takenOverByOtherDevice) "Reconnect" else "Retry", color = PokerColors.TextPrimary)
                            }
                        }
                    }
                    PokerPrimaryButton(
                        text = "Return to Lobby",
                        onClick = onLeaveTable,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TableModalsAndDialogs(
    viewModel: TableViewModel,
    state: TableUiState,
    effectivePrefs: UserPreferencesStore,
    displayPrefs: GameplayDisplayPrefs,
    onDisplayPrefsChange: (GameplayDisplayPrefs) -> Unit,
    storeProducts: Map<String, StoreProductInfo>,
    activity: android.app.Activity?,
    heroDisplayName: String,
    currentAvatarId: String?,
    canManage: Boolean,
    remoteConfig: com.example.clubpoker.data.RemoteConfig,
    buyInSeatTarget: Int?,
    onBuyInSeatTargetChange: (Int?) -> Unit,
    heroSeatActionsOpen: Boolean,
    onHeroSeatActionsOpenChange: (Boolean) -> Unit,
    topUpOpen: Boolean,
    onTopUpOpenChange: (Boolean) -> Unit,
    chatOpen: Boolean,
    onChatOpenChange: (Boolean) -> Unit,
    recentChatEmojis: List<String>,
    onRecentChatEmojisChange: (List<String>) -> Unit,
    selectedIntelSeat: SeatView?,
    onSelectedIntelSeatChange: (SeatView?) -> Unit,
    showStatsPaywall: Boolean,
    onShowStatsPaywallChange: (Boolean) -> Unit,
    intelRefreshNonce: Int,
    onIntelRefreshNonceChange: (Int) -> Unit,
    kickConfirmTarget: SeatView?,
    onKickConfirmTargetChange: (SeatView?) -> Unit,
    avatarPickerOpen: Boolean,
    onAvatarPickerOpenChange: (Boolean) -> Unit,
    showFairnessDialog: Boolean,
    onShowFairnessDialogChange: (Boolean) -> Unit,
    showTerminateDialog: Boolean,
    onShowTerminateDialogChange: (Boolean) -> Unit,
    onSaveProfile: (suspend (String, String?) -> Result<UserProfileResult>)?,
    onCheckDisplayName: (suspend (String) -> Result<com.example.clubpoker.data.DisplayNameCheckResponse>)?,
    onOpenHandHistory: (tableIdOrCode: String, tableName: String) -> Unit,
    onOpenBilling: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenTournamentLobby: (clubId: Long, tournamentId: Long, isDirector: Boolean) -> Unit,
    onLeaveTable: () -> Unit,
) {
    val context = LocalContext.current

    // Buy-In Modal Sheet
    val targetSeat = buyInSeatTarget
    if (targetSeat != null && !state.inTournamentMode) {
        val nowMs = System.currentTimeMillis()
        val ratholeActive = state.viewerRatholeMinBuyin > 0L && state.viewerRatholeExpiresAtMs > nowMs
        val ratholeMin = if (ratholeActive) state.viewerRatholeMinBuyin else 0L
        val safeMin = maxOf(1L, state.minBuyin, ratholeMin)
        val safeMax = maxOf(safeMin, state.maxBuyin, ratholeMin)
        val ratholeRemMins = if (ratholeActive) {
            ((state.viewerRatholeExpiresAtMs - nowMs + 59_999L) / 60_000L).coerceAtLeast(1L).toInt()
        } else {
            null
        }
        BuyInBottomSheet(
            seatIndex = targetSeat,
            minBuyin = safeMin,
            maxBuyin = safeMax,
            bigBlind = state.bigBlind.coerceAtLeast(1L),
            initialBuyIn = effectivePrefs.computeDefaultBuyIn(safeMin, safeMax),
            initialPref = effectivePrefs.loadBuyInPreference(),
            requireApproval = state.requireBuyinApproval && !state.canManageTable,
            ratholeRemainingMinutes = ratholeRemMins,
            onDismiss = { onBuyInSeatTargetChange(null) },
            onConfirm = { amount, chosenPref ->
                chosenPref?.let { effectivePrefs.saveBuyInPreference(it) }
                onBuyInSeatTargetChange(null)
                viewModel.seatAt(targetSeat, amount)
            },
        )
    }

    // Hero Seat Actions Modal Sheet
    val heroForSeatActions = state.heroSeat
    if (heroSeatActionsOpen && heroForSeatActions != null) {
        val heroHudPlayer = state.tableHud?.players?.firstOrNull {
            it.isSelf || (state.heroUserId > 0L && it.userId == state.heroUserId)
        }
        HeroSeatActionSheet(
            seat = heroForSeatActions,
            displayName = heroForSeatActions.displayName.ifBlank { heroDisplayName.ifBlank { "You" } },
            avatarId = currentAvatarId ?: heroForSeatActions.avatarId,
            statsEnabled = remoteConfig.stats.enabled,
            heroHudPlayer = heroHudPlayer,
            isProHud = state.tableHud?.isPro ?: false,
            onOpenStats = {
                onHeroSeatActionsOpenChange(false)
                onOpenStats()
            },
            isTournamentMode = state.inTournamentMode,
            straddleEnabled = !state.inTournamentMode && state.straddleEnabled,
            straddleSubtitle = when {
                state.allowUtgStraddle && state.allowMississippiStraddle -> "Auto-post 2×BB on UTG or Button (3+ players)"
                state.allowMississippiStraddle -> "Auto-post 2×BB on the Button (3+ players)"
                else -> "Auto-post 2×BB on UTG (3+ players)"
            },
            heroStraddleOptIn = state.heroStraddleOptIn,
            onToggleStraddle = { enabled -> viewModel.toggleStraddle(enabled) },
            onDismiss = { onHeroSeatActionsOpenChange(false) },
            onTopUp = {
                onHeroSeatActionsOpenChange(false)
                onTopUpOpenChange(true)
            },
            onToggleSitOut = {
                onHeroSeatActionsOpenChange(false)
                val sitting = heroForSeatActions.status == SeatStatus.SITTING_OUT
                viewModel.toggleSitOut(!sitting)
            },
            onStandUp = {
                onHeroSeatActionsOpenChange(false)
                if (state.isQuickSeat) {
                    viewModel.leaveQuickSeatTable()
                    onLeaveTable()
                } else {
                    viewModel.standUp()
                }
            },
        )
    }

    // Elimination / Winner Podium Dialogs
    val elimEvent = state.tournamentEliminatedEvent
    val finishedEvent = state.tournamentFinishedEvent
    if (finishedEvent != null) {
        val isHeroWinner = finishedEvent.winnerUserId == state.heroUserId
        TournamentFinishedPodiumDialog(
            event = finishedEvent,
            isHeroWinner = isHeroWinner,
            tournamentName = state.tournamentName ?: "Tournament",
            recruitClubName = if (state.tournamentClubMembershipStatus == "none") (state.tournamentClubName ?: "Host Club") else null,
            recruitAutoApprove = state.tournamentClubAutoApprove,
            onJoinClub = {
                val cid = state.tournamentClubId ?: state.clubId
                val tid = state.tournamentId
                if (cid != null && tid != null) {
                    viewModel.joinClubFromTournament(cid, tid)
                }
            },
            onViewResults = {
                viewModel.dismissTournamentFinished()
                val cid = state.tournamentClubId ?: state.clubId
                val tid = state.tournamentId
                if (cid != null && tid != null) onOpenTournamentLobby(cid, tid, state.tournamentIsDirector)
            },
            onShare = {
                val nf = NumberFormat.getIntegerInstance(Locale.US)
                val txt = buildString {
                    appendLine("🏆 ${state.tournamentName ?: "Tournament"} — Champion!")
                    appendLine(
                        "${finishedEvent.winnerDisplayName} won ${nf.format(finishedEvent.winnerPayoutChips)} virtual chips" +
                            if (finishedEvent.winnerBountiesWonChips > 0L) " + ${nf.format(finishedEvent.winnerBountiesWonChips)} bounty chips!" else "!",
                    )
                    appendLine("Virtual Play Chips • No Cash Value")
                    append("Play on Ace Kicker: https://acekicker.app")
                }
                runCatching {
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, txt)
                            },
                            "Share Tournament Winner",
                        ),
                    )
                }
            },
            onDismiss = { viewModel.dismissTournamentFinished() },
        )
    } else if (elimEvent != null) {
        TournamentEliminatedDialog(
            event = elimEvent,
            tournamentName = state.tournamentName ?: "Tournament",
            busy = state.tournamentActionBusy,
            recruitClubName = if (state.tournamentClubMembershipStatus == "none") (state.tournamentClubName ?: "Host Club") else null,
            recruitAutoApprove = state.tournamentClubAutoApprove,
            onJoinClub = {
                val cid = state.tournamentClubId ?: state.clubId
                val tid = state.tournamentId
                if (cid != null && tid != null) {
                    viewModel.joinClubFromTournament(cid, tid)
                }
            },
            onReenter = { viewModel.tournamentReenter() },
            onSpectate = { viewModel.dismissTournamentEliminated() },
            onViewResults = {
                viewModel.dismissTournamentEliminated()
                val cid = state.tournamentClubId ?: state.clubId
                val tid = state.tournamentId
                if (cid != null && tid != null) onOpenTournamentLobby(cid, tid, state.tournamentIsDirector)
            },
            onShare = {
                val rankTxt = elimEvent.finishRank?.let { "#$it" } ?: "Out"
                val txt = "Finished $rankTxt in ${state.tournamentName ?: "Tournament"} on Ace Kicker (Play Chips • No Cash Value)\nPlay on Ace Kicker: https://acekicker.app"
                runCatching {
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, txt)
                            },
                            "Share Result",
                        ),
                    )
                }
            },
        )
    }

    // Top-Up / Rebuy Modal Sheet (hidden in tournament mode)
    val heroForTopUp = state.heroSeat
    if (!state.inTournamentMode && topUpOpen && heroForTopUp != null) {
        val safeMax = state.maxBuyin.coerceAtLeast(state.minBuyin.coerceAtLeast(1L))
        val isMidHand = state.street !in listOf(Street.WAITING, Street.SHOWDOWN) &&
            heroForTopUp.status in listOf(SeatStatus.ACTIVE, SeatStatus.ALL_IN, SeatStatus.DISCONNECTED)
        TopUpBottomSheet(
            currentStack = heroForTopUp.stack,
            maxBuyin = safeMax,
            bigBlind = state.bigBlind.coerceAtLeast(1L),
            isMidHand = isMidHand,
            requireApproval = state.requireBuyinApproval && !state.canManageTable,
            preferredBuyInAmount = state.lastBuyInAmount,
            onDismiss = { onTopUpOpenChange(false) },
            onConfirm = { addAmount ->
                onTopUpOpenChange(false)
                viewModel.topUp(addAmount)
            },
        )
    }

    // One-Handed Compact Chat & Quick Reactions Drawer
    val blockedUserIds by viewModel.blockedUserIds.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(chatOpen) {
        if (chatOpen) {
            viewModel.loadBlockedUsers()
        }
    }
    if (chatOpen) {
        val visibleChat = remember(state.chatMessages, blockedUserIds) {
            state.chatMessages.filterNot { it.senderUserId in blockedUserIds }
        }
        val contextualPhrases = remember(state.street, state.isAllInRunout, state.ritOffered, state.lastAwards.isNotEmpty()) {
            contextualChatPhrases(
                street = state.street,
                isAllInRunout = state.isAllInRunout,
                ritOffered = state.ritOffered,
                hasAwards = state.lastAwards.isNotEmpty(),
            )
        }
        OneHandedChatSheet(
            messages = visibleChat,
            heroUserId = state.heroUserId,
            isHeroTurn = state.isHeroTurn,
            chatMuted = displayPrefs.chatMuted,
            hapticsEnabled = displayPrefs.hapticsEnabled,
            blockedCount = blockedUserIds.size,
            contextualPhrases = contextualPhrases,
            recentEmojis = recentChatEmojis,
            onRecordEmoji = { emoji ->
                effectivePrefs.recordRecentChatEmoji(emoji)
                onRecentChatEmojisChange(effectivePrefs.loadRecentChatEmojis())
            },
            onToggleMute = { muted ->
                effectivePrefs.setChatMuted(muted)
                onDisplayPrefsChange(displayPrefs.copy(chatMuted = muted))
                viewModel.setChatMuted(muted)
            },
            onDismiss = { onChatOpenChange(false) },
            onSendText = { viewModel.sendChatText(it) },
            onSendReaction = { viewModel.sendChatReaction(it) },
            onReportMessage = { item -> viewModel.reportChatMessage(item) },
            onBlockUser = { targetId, _ -> viewModel.blockUser(targetId) },
            onUnblockAll = { viewModel.unblockAllUsers() },
        )
    }

    val intelTarget = selectedIntelSeat
    if (intelTarget != null && remoteConfig.stats.enabled) {
        val liveSeat = state.seats.firstOrNull { it.seat == intelTarget.seat && it.userId == intelTarget.userId } ?: intelTarget
        val hud = state.tableHud
        val hudPlayer = hud?.players?.firstOrNull { it.userId == liveSeat.userId }
        val resolvedClubId = hud?.clubId ?: state.clubId
        val isTargetCoHost = liveSeat.userId in state.coHostUserIds
        val isTargetHost = state.isTableHostUser(liveSeat.userId)
        val isTargetClubManager = liveSeat.userId in state.clubManagerUserIds
        com.example.clubpoker.ui.stats.OpponentIntelBottomSheet(
            seat = liveSeat,
            clubId = resolvedClubId,
            hudPlayer = hudPlayer,
            hudAllowed = hud?.hudAllowed ?: (resolvedClubId != null),
            isProHint = hud?.isPro ?: false,
            fourColorDeck = displayPrefs.fourColorDeck,
            canManage = canManage,
            canManageCoHosts = state.canToggleCoHostFor(liveSeat.userId),
            isTableHost = isTargetHost,
            isClubManager = isTargetClubManager,
            isCoHost = isTargetCoHost,
            coHostBusy = state.coHostBusyUserId == liveSeat.userId,
            refreshNonce = intelRefreshNonce,
            onLoadIntel = { variant ->
                viewModel.getOpponentIntel(
                    targetUserId = liveSeat.userId,
                    clubId = resolvedClubId,
                    variant = variant,
                )
            },
            onSaveNote = { colorTag, noteText ->
                viewModel.saveOpponentNote(liveSeat.userId, colorTag, noteText)
            },
            onNoteSaved = { updatedNote ->
                viewModel.updatePlayerNoteInHud(liveSeat.userId, updatedNote)
            },
            onOpenPaywall = { onShowStatsPaywallChange(true) },
            onToggleCoHost = {
                viewModel.setCoHost(liveSeat.userId, promote = !isTargetCoHost)
            },
            onRequestKick = {
                onSelectedIntelSeatChange(null)
                onKickConfirmTargetChange(liveSeat)
            },
            onForceSitOut = {
                onSelectedIntelSeatChange(null)
                viewModel.forceSitOut(liveSeat.userId, liveSeat.seat)
            },
            onAdjustStack = { delta, reason ->
                onSelectedIntelSeatChange(null)
                viewModel.adjustStack(liveSeat.seat, delta, reason)
            },
            onDismiss = { onSelectedIntelSeatChange(null) },
        )
    }

    if (showStatsPaywall && remoteConfig.stats.enabled) {
        com.example.clubpoker.ui.stats.StatsProPaywallSheet(
            remoteStatsConfig = remoteConfig.stats,
            initialWalletCentiCredits = state.refillWalletCenti ?: state.lowCreditsAlert?.balanceCentiCredits,
            onLoadEntitlement = { viewModel.getStatsEntitlement() },
            onLoadWalletCentiCredits = { viewModel.getWalletCentiCredits() },
            onStartTrial = { viewModel.startStatsTrial() },
            onRedeemPass = { passKind, idemKey -> viewModel.redeemStatsPass(passKind, idemKey) },
            onOpenBilling = {
                if (state.isFundingOwner) {
                    viewModel.openRefillSheet()
                } else {
                    onOpenBilling()
                }
            },
            onEntitlementUpdated = {
                onIntelRefreshNonceChange(intelRefreshNonce + 1)
                viewModel.refreshTableHud()
            },
            onDismiss = { onShowStatsPaywallChange(false) },
        )
    }

    val kickSeat = kickConfirmTarget
    if (kickSeat != null) {
        AlertDialog(
            onDismissRequest = { onKickConfirmTargetChange(null) },
            containerColor = PokerColors.SheetBg,
            title = { Text("Kick ${kickSeat.displayName.ifBlank { "Seat ${kickSeat.seat + 1}" }}?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "This removes the player from Seat ${kickSeat.seat + 1} and records their remaining Play Chips stack (${kickSeat.stack} chips). They will still be allowed to rejoin an open seat.",
                    color = PokerColors.TextMuted,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onKickConfirmTargetChange(null)
                        viewModel.kickPlayer(kickSeat.userId, kickSeat.seat, reason = "Removed by floor")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.CrimsonFold,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Kick from Seat", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { onKickConfirmTargetChange(null) }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }

    if (avatarPickerOpen && onSaveProfile != null) {
        AvatarPickerBottomSheet(
            displayName = state.heroSeat?.displayName?.ifBlank { heroDisplayName } ?: heroDisplayName.ifBlank { "Player" },
            currentAvatarId = currentAvatarId,
            onDismiss = { onAvatarPickerOpenChange(false) },
            onSaveProfile = onSaveProfile,
            onCheckDisplayName = onCheckDisplayName,
        )
    }

    if (showFairnessDialog) {
        val ceremonyMatchesHand = state.handId > 0L && state.seedCeremonyHandId == state.handId
        val liveContext = com.example.clubpoker.ui.components.FairDealLiveHandContext(
            handId = state.handId,
            fairnessHash = state.fairnessHash,
            isQuickSeat = state.isQuickSeat,
            heroParticipatedInShuffle = ceremonyMatchesHand && state.heroParticipatedInShuffle,
            contributorCount = if (ceremonyMatchesHand) state.seedCeremonyContributorCount else 0,
            serverSeedCommitHex = if (ceremonyMatchesHand) state.serverSeedCommitHex else "",
            heroClientCommitHex = if (ceremonyMatchesHand) state.heroClientCommitHex else "",
        )
        com.example.clubpoker.ui.components.FairDealSecuritySheet(
            liveContext = liveContext,
            onDismiss = { onShowFairnessDialogChange(false) },
            onOpenHandHistory = {
                val historyTarget = state.numericTableId?.toString() ?: state.tableIdOrCode
                onOpenHandHistory(historyTarget, state.tableName)
            },
        )
    }

    if (showTerminateDialog) {
        AlertDialog(
            onDismissRequest = { onShowTerminateDialogChange(false) },
            containerColor = PokerColors.SheetBg,
            title = { Text("End Table?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "If a hand is currently in progress, \"${state.tableName}\" will finish the hand first and then close and record all Play Chips stacks in the ledger. Otherwise it will close immediately. Ledger and hand history are kept.",
                    color = PokerColors.TextMuted,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onShowTerminateDialogChange(false)
                        viewModel.terminateTable(onTerminated = onLeaveTable)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.CrimsonFold,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("End Table", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { onShowTerminateDialogChange(false) }) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            },
        )
    }

    if (state.refillSheetOpen && state.isFundingOwner && !state.isQuickSeat) {
        InTableRefillBottomSheet(
            walletCenti = state.refillWalletCenti ?: state.lowCreditsAlert?.balanceCentiCredits,
            catalog = state.refillCatalog,
            storeProducts = storeProducts,
            loading = state.refillLoading,
            submitting = state.refillSubmitting,
            error = state.refillError,
            pausedForZeroBalance = state.isPaused && state.pausedZeroBalance,
            onDismiss = { viewModel.closeRefillSheet() },
            onRetryLoad = { viewModel.reloadRefillData() },
            onPurchasePack = { pack -> viewModel.purchaseRefillPack(pack, activity) },
            onRedeemPromo = { code ->
                viewModel.redeemRefillPromo(code, allowRemotePromo = remoteConfig.billing.promoRedemptionEnabled.android)
            },
            remoteConfig = remoteConfig,
        )
    }
}

@Composable
private fun TableSettingsAndFloorSheets(
    viewModel: TableViewModel,
    state: TableUiState,
    effectivePrefs: UserPreferencesStore,
    displayPrefs: GameplayDisplayPrefs,
    onDisplayPrefsChange: (GameplayDisplayPrefs) -> Unit,
    currentAvatarId: String?,
    heroDisplayName: String,
    canManage: Boolean,
    remoteConfig: com.example.clubpoker.data.RemoteConfig,
    settingsOpen: Boolean,
    onSettingsOpenChange: (Boolean) -> Unit,
    floorControlsOpen: Boolean,
    onFloorControlsOpenChange: (Boolean) -> Unit,
    gameSettingsOpen: Boolean,
    onGameSettingsOpenChange: (Boolean) -> Unit,
    buyinRequestsOpen: Boolean,
    onBuyinRequestsOpenChange: (Boolean) -> Unit,
    selectedManageSeat: SeatView?,
    onSelectedManageSeatChange: (SeatView?) -> Unit,
    onRequestKick: (SeatView) -> Unit,
    onOpenAvatarPicker: (() -> Unit)?,
    onOpenRealFeltGuide: () -> Unit,
    onOpenTerminateDialog: () -> Unit,
    onOpenFairnessDialog: () -> Unit,
    onOpenGrievance: () -> Unit,
    onOpenStats: () -> Unit,
    onLeaveTable: () -> Unit,
) {
    val context = LocalContext.current

    // Unified Table Settings Sheet
    if (settingsOpen) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            viewModel.refreshTableMetadata()
        }
        TableSettingsBottomSheet(
            displayPrefs = displayPrefs,
            currentAvatarId = currentAvatarId,
            heroDisplayName = state.heroSeat?.displayName?.ifBlank { heroDisplayName } ?: heroDisplayName,
            hostedByName = if (!state.isQuickSeat && !state.inTournamentMode) state.launchedByName else null,
            onOpenAvatarPicker = onOpenAvatarPicker,
            onDismiss = { onSettingsOpenChange(false) },
            straddleEnabled = state.straddleEnabled && state.heroSeat != null,
            straddleSubtitle = when {
                state.allowUtgStraddle && state.allowMississippiStraddle -> "Auto-post 2×BB on UTG or Button (3+ players)"
                state.allowMississippiStraddle -> "Auto-post 2×BB on the Button (3+ players)"
                else -> "Auto-post 2×BB under the gun (3+ players)"
            },
            heroStraddleOptIn = state.heroStraddleOptIn,
            onToggleStraddle = { enabled -> viewModel.toggleStraddle(enabled) },
            onSelectControlMode = { mode ->
                effectivePrefs.setTableControlMode(mode)
                onDisplayPrefsChange(displayPrefs.copy(controlMode = mode))
            },
            onToggleHideHoleCards = { next ->
                effectivePrefs.setHideHoleCardsByDefault(next)
                onDisplayPrefsChange(displayPrefs.copy(hideHoleCardsByDefault = next))
            },
            onToggleFourColor = { next ->
                effectivePrefs.setFourColorDeck(next)
                onDisplayPrefsChange(displayPrefs.copy(fourColorDeck = next))
            },
            onToggleBigBlinds = { next ->
                effectivePrefs.setDisplayInBigBlinds(next)
                onDisplayPrefsChange(displayPrefs.copy(displayInBigBlinds = next))
            },
            onToggleHandStrength = { next ->
                effectivePrefs.setShowHandStrength(next)
                onDisplayPrefsChange(displayPrefs.copy(showHandStrength = next))
            },
            onToggleScreenPrivacy = { next ->
                effectivePrefs.setTableScreenPrivacy(next)
                onDisplayPrefsChange(displayPrefs.copy(tableScreenPrivacy = next))
            },
            onToggleLiveActivityCards = { next ->
                effectivePrefs.setShowLiveActivityCards(next)
                onDisplayPrefsChange(displayPrefs.copy(showLiveActivityCards = next))
            },
            statsEnabled = remoteConfig.stats.enabled,
            onToggleTableHud = { next ->
                effectivePrefs.setShowTableHud(next)
                onDisplayPrefsChange(displayPrefs.copy(showTableHud = next))
            },
            onToggleSound = { next ->
                effectivePrefs.setSoundEffectsEnabled(next)
                onDisplayPrefsChange(displayPrefs.copy(soundEffectsEnabled = next))
            },
            onToggleHaptics = { next ->
                effectivePrefs.setHapticsEnabled(next)
                onDisplayPrefsChange(displayPrefs.copy(hapticsEnabled = next))
            },
            onOpenRealFeltGuide = onOpenRealFeltGuide,
            isFundingOwner = state.isFundingOwner && !state.isQuickSeat,
            canManageFloor = canManage,
            canEndTable = state.canEndTable,
            isTournamentMode = state.inTournamentMode,
            isPaused = state.isPaused,
            canTogglePause = !(state.isPaused && state.pausedZeroBalance && !state.isFundingOwner),
            onOpenRefill = {
                onSettingsOpenChange(false)
                viewModel.openRefillSheet()
            },
            onTogglePause = {
                onSettingsOpenChange(false)
                viewModel.togglePause()
            },
            onOpenGameSettings = {
                onSettingsOpenChange(false)
                onGameSettingsOpenChange(true)
            },
            onBombPot = {
                onSettingsOpenChange(false)
                viewModel.queueBombPot()
            },
            onOpenFloorControls = {
                onSettingsOpenChange(false)
                onFloorControlsOpenChange(true)
            },
            onRequestTerminate = onOpenTerminateDialog,
            onOpenGrievance = onOpenGrievance,
            onOpenFairness = onOpenFairnessDialog,
            onOpenStats = onOpenStats,
            onShareCode = if (!state.isQuickSeat) {
                {
                    onSettingsOpenChange(false)
                    val code = state.roomCode ?: state.tableIdOrCode
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, formatShareTableMessage(state.serverUrl, code))
                        type = "text/plain"
                    }
                    try {
                        context.startActivity(Intent.createChooser(sendIntent, "Share Table Link"))
                    } catch (_: ActivityNotFoundException) {
                        viewModel.showNotice("No app available to share table link.")
                    }
                }
            } else {
                null
            },
            onLeaveTable = {
                onSettingsOpenChange(false)
                if (state.isQuickSeat) {
                    viewModel.leaveQuickSeatTable()
                }
                onLeaveTable()
            },
        )
    }

    val manageTarget = selectedManageSeat
    if (manageTarget != null && canManage) {
        val isTargetCoHost = manageTarget.userId in state.coHostUserIds
        val isTargetHost = state.isTableHostUser(manageTarget.userId)
        val isTargetClubManager = manageTarget.userId in state.clubManagerUserIds
        ManagerSeatActionSheet(
            seat = manageTarget,
            canManageCoHosts = state.canToggleCoHostFor(manageTarget.userId),
            isTableHost = isTargetHost,
            isClubManager = isTargetClubManager,
            isCoHost = isTargetCoHost,
            coHostBusy = state.coHostBusyUserId == manageTarget.userId,
            onToggleCoHost = {
                viewModel.setCoHost(manageTarget.userId, promote = !isTargetCoHost)
            },
            onDismiss = { onSelectedManageSeatChange(null) },
            onRequestKick = {
                onSelectedManageSeatChange(null)
                onRequestKick(manageTarget)
            },
            onForceSitOut = {
                onSelectedManageSeatChange(null)
                viewModel.forceSitOut(manageTarget.userId, manageTarget.seat)
            },
            onAdjustStack = { delta, reason ->
                onSelectedManageSeatChange(null)
                viewModel.adjustStack(manageTarget.seat, delta, reason)
            },
        )
    }

    if (buyinRequestsOpen && canManage && !state.inTournamentMode) {
        BuyinRequestsBottomSheet(
            state = state,
            onRefresh = { viewModel.loadBuyinRequests() },
            onDecide = { requestId, approve -> viewModel.decideBuyinRequest(requestId, approve) },
            onDismiss = { onBuyinRequestsOpenChange(false) },
        )
    }

    if (gameSettingsOpen && canManage) {
        TableGameSettingsBottomSheet(
            state = state,
            onSave = { variant, sb, bb, ante, minB, maxB, utg, miss, reqApproval, onDone ->
                viewModel.updateTableRules(
                    variant = variant,
                    smallBlind = sb,
                    bigBlind = bb,
                    ante = ante,
                    minBuyin = minB,
                    maxBuyin = maxB,
                    allowUtgStraddle = utg,
                    allowMississippiStraddle = miss,
                    requireBuyinApproval = reqApproval,
                    onComplete = onDone,
                )
            },
            onDismiss = { onGameSettingsOpenChange(false) },
        )
    }

    if (floorControlsOpen && canManage) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            viewModel.refreshTableMetadata()
        }
        FloorControlsSheet(
            state = state,
            onToggleCoHost = { userId, promote -> viewModel.setCoHost(userId, promote) },
            onRequestKickPlayer = { seat ->
                onFloorControlsOpenChange(false)
                onRequestKick(seat)
            },
            onForceSitOut = { userId, seat -> viewModel.forceSitOut(userId, seat) },
            onAdjustStack = { seat, delta, reason -> viewModel.adjustStack(seat, delta, reason) },
            onRefreshBuyinRequests = { viewModel.loadBuyinRequests() },
            onDecideBuyinRequest = { requestId, approve -> viewModel.decideBuyinRequest(requestId, approve) },
            onDismiss = { onFloorControlsOpenChange(false) },
        )
    }
}

internal enum class PausedTableCardAction {
    RESUME_FLOOR,
    WAITING_FOR_HOST_RESUME,
    REFILL_AND_RESUME,
    WAITING_FOR_HOST_REFILL,
}

internal fun resolvePausedTableCardAction(state: TableUiState): PausedTableCardAction = when {
    state.pausedZeroBalance && state.isFundingOwner -> PausedTableCardAction.REFILL_AND_RESUME
    state.pausedZeroBalance -> PausedTableCardAction.WAITING_FOR_HOST_REFILL
    state.canManageTable -> PausedTableCardAction.RESUME_FLOOR
    else -> PausedTableCardAction.WAITING_FOR_HOST_RESUME
}

@Composable
private fun LowCreditsAlertPill(
    alert: LowCreditsAlert,
    onRefill: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xF02B1B07))
            .border(1.dp, PokerColors.SignalFair, RoundedCornerShape(12.dp))
            .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = PokerColors.SignalFair,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "Low credits: ~${alert.remainingMinutes}m left (${formatCredits(alert.balanceCentiCredits)} cr)",
            color = Color(0xFFFFE082),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Button(
            onClick = onRefill,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PokerColors.Gold,
                contentColor = Color(0xFF1A1304),
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.height(30.dp),
        ) {
            Text("Refill", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Dismiss low credits alert",
                tint = PokerColors.TextMuted,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InTableRefillBottomSheet(
    walletCenti: Long?,
    catalog: CreditCatalogResponse?,
    storeProducts: Map<String, StoreProductInfo>,
    loading: Boolean,
    submitting: Boolean,
    error: String?,
    pausedForZeroBalance: Boolean,
    onDismiss: () -> Unit,
    onRetryLoad: () -> Unit,
    onPurchasePack: (CreditPackItem) -> Unit,
    onRedeemPromo: (String) -> Unit,
    remoteConfig: com.example.clubpoker.data.RemoteConfig = com.example.clubpoker.data.RemoteConfig.DEFAULT,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promoCode by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Refill Hosting Credits",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                }
                if (walletCenti != null) {
                    PokerStatusPill(
                        text = "${formatCredits(walletCenti)} cr",
                        tone = PokerPillTone.GOLD,
                    )
                }
            }

            if (pausedForZeroBalance) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x33FBBF24))
                        .border(1.dp, PokerColors.SignalFair.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Table is paused with 0 hosting credits. Top up below to resume immediately without leaving the table.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFE082),
                    )
                }
            }

            if (error != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x33B22A30))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFB4AB),
                        modifier = Modifier.weight(1f),
                    )
                    if (catalog == null && !loading) {
                        TextButton(onClick = onRetryLoad) {
                            Text("Retry", color = PokerColors.Gold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (loading && catalog == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = PokerColors.Gold,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Loading credit packs…",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                }
            } else if (catalog != null) {
                Text(
                    text = formatHourlyRateSubtitle(
                        hourlyRateCentiCredits = catalog.hourlyRateCentiCredits,
                        tickCostCentiCredits = catalog.tickCostCentiCredits,
                        tickDurationSecs = catalog.tickDurationSecs.takeIf { it > 0L }
                            ?: remoteConfig.billing.rates.tickDurationSecs,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = PokerColors.TextMuted,
                )

                val anyStoreProduct = catalog.packs.any { storeProducts[it.sku] != null }
                val effectiveBetaEnabled = ALLOW_DEV_BILLING_OPTIONS && catalog.betaPurchaseEnabled
                val anyPackAvailable = catalog.packs.any {
                    resolvePurchaseMode(
                        hasStoreProduct = storeProducts[it.sku] != null,
                        betaPurchaseEnabled = effectiveBetaEnabled,
                    ) != PurchaseMode.Unavailable
                }
                if (anyPackAvailable) {
                    Text(
                        text = if (anyStoreProduct || !ALLOW_DEV_BILLING_OPTIONS) "Quick Top-Up (Google Play)" else "Quick Top-Up (Beta Sandbox)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.TextPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        catalog.packs.forEach { pack ->
                            val purchaseMode = resolvePurchaseMode(
                                hasStoreProduct = storeProducts[pack.sku] != null,
                                betaPurchaseEnabled = effectiveBetaEnabled,
                            )
                            val displayPrice = resolvePackDisplayPrice(pack, storeProducts)
                            OutlinedButton(
                                onClick = { onPurchasePack(pack) },
                                enabled = purchaseMode != PurchaseMode.Unavailable && !submitting,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (pack.badge != null) 1.5.dp else 1.dp,
                                    color = PokerColors.GoldSoft,
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = PokerColors.SurfaceElevated,
                                    contentColor = PokerColors.TextPrimary,
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "+${pack.credits} cr",
                                        color = PokerColors.Gold,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = displayPrice,
                                        color = PokerColors.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x22D9B25F))
                            .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = if (ALLOW_DEV_BILLING_OPTIONS) {
                                "Google Play Store purchases aren't active in this beta build yet. Redeem a promo or voucher code below to refill immediately."
                            } else {
                                remoteConfig.billing.iapUnavailableCopy.android
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = PokerColors.TextPrimary,
                        )
                    }
                }

                Text(
                    text = remoteConfig.billing.hostingCreditsDisclosure,
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.TextMuted,
                )
            }

            if (ALLOW_DEV_BILLING_OPTIONS || remoteConfig.billing.promoRedemptionEnabled.android) {
                PokerHairlineDivider()

                Text(
                    text = "Or Redeem Promo / Voucher Code",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = promoCode,
                        onValueChange = { promoCode = it.uppercase(Locale.US) },
                        label = { Text("Promo code") },
                        placeholder = { Text(remoteConfig.billing.promoPlaceholder) },
                        singleLine = true,
                        enabled = !submitting,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (!submitting && promoCode.isNotBlank()) onRedeemPromo(promoCode) },
                        ),
                        colors = pokerOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { onRedeemPromo(promoCode) },
                        enabled = !submitting && promoCode.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.Gold,
                            contentColor = Color(0xFF1A1304),
                        ),
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF1A1304),
                            )
                        } else {
                            Text("Redeem", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (submitting) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = PokerColors.Gold,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (pausedForZeroBalance) "Refilling & resuming table…" else "Applying refill…",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.Gold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

internal fun formatCompactTableCode(roomCode: String?, tableIdOrCode: String): String {
    val raw = roomCode?.takeIf { it.isNotBlank() } ?: tableIdOrCode.trim()
    return if (roomCode.isNullOrBlank() && raw.length > 8 && raw.all { it.isDigit() }) {
        "ID …${raw.takeLast(4)}"
    } else {
        raw
    }
}

internal fun formatShareTableMessage(serverUrl: String, code: String): String {
    val baseUrl = com.example.clubpoker.data.canonicalShareBaseUrl(serverUrl)
    return "Join my Ace Kicker table: $baseUrl/t/$code"
}

internal const val TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP = 48
internal const val TABLE_TOP_BAR_ICON_BUTTON_COUNT = 4

@Composable
private fun FinalTableRailBar(
    summary: RailModeSummary,
    onCrowdReaction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val reactions = remember { listOf("🔥", "👏", "😱", "🏆", "💀") }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xE60B1D17))
            .border(1.dp, PokerColors.Gold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("table_rail_mode_bar"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(PokerColors.Gold.copy(alpha = 0.22f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (summary.isFinalTable) "FINAL TABLE" else "RAIL MODE",
                        color = PokerColors.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
                Text(
                    text = "${summary.activePlayerCount} left",
                    color = PokerColors.TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
            Text(
                text = "👑 ${summary.leaderName} · ${nf.format(summary.leaderStack)}",
                color = PokerColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            reactions.forEach { emoji ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(PokerColors.SurfaceElevated)
                        .clickable { onCrowdReaction(emoji) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = emoji, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun TableTopBar(
    state: TableUiState,
    onBack: () -> Unit,
    onOpenHandHistory: () -> Unit,
    onOpenTableLedger: () -> Unit,
    onOpenFairness: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBuyinRequests: () -> Unit,
) {
    val canManage = state.canManageTable
    val isHandSealed = state.fairnessHash.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PokerColors.SheetBg),
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TableTopBarIconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Leave",
                tint = PokerColors.TextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Fair Deal & Hand Security",
                    onClick = onOpenFairness,
                )
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = state.tableName,
                    style = TextStyle(
                        fontSize = 14.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = PokerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = if (isHandSealed) "Fair Deal sealed hand" else "Fair Deal & Hand Security",
                    tint = if (isHandSealed) PokerColors.SignalGood else PokerColors.TextMuted.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp),
                )
                if (state.isRoe) {
                    Text(
                        text = "ROE",
                        color = PokerColors.Gold,
                        style = TextStyle(
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        modifier = Modifier
                            .semantics { contentDescription = "Round of Each mixed game" }
                            .clip(RoundedCornerShape(999.dp))
                            .background(PokerColors.Gold.copy(alpha = 0.16f))
                            .border(1.dp, PokerColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    )
                }
                if (state.isQuickSeat) {
                    Text(
                        text = "QUICK SEAT",
                        color = PokerColors.Gold,
                        style = TextStyle(
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(PokerColors.Gold.copy(alpha = 0.16f))
                            .border(1.dp, PokerColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val badge = state.connectivityBadge
                val (toneColor, fillAlpha, borderAlpha) = when (badge.tone) {
                    ConnectivityTone.GOOD -> Triple(PokerColors.SignalGood, 0.16f, 0.45f)
                    ConnectivityTone.FAIR -> Triple(PokerColors.SignalFair, 0.18f, 0.50f)
                    ConnectivityTone.POOR -> Triple(PokerColors.SignalPoor, 0.20f, 0.55f)
                }
                Row(
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {
                            contentDescription = badge.accessibilityLabel
                        }
                        .clip(RoundedCornerShape(999.dp))
                        .background(toneColor.copy(alpha = fillAlpha))
                        .border(1.dp, toneColor.copy(alpha = borderAlpha), RoundedCornerShape(999.dp))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(1.2.dp),
                    ) {
                        val barHeights = listOf(4.dp, 6.5.dp, 9.dp)
                        barHeights.forEachIndexed { idx, height ->
                            val barColor = if (idx + 1 <= badge.activeBars) {
                                toneColor
                            } else {
                                toneColor.copy(alpha = 0.24f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 2.dp, height = height)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(barColor),
                            )
                        }
                    }
                    Text(
                        text = badge.label,
                        color = toneColor,
                        style = TextStyle(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.sp,
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                val handPart = if (state.handId > 0L) "#${state.handId}" else ""
                val elapsedPart = if (state.tableCreatedAtMs > 0L) {
                    val diffSec = ((System.currentTimeMillis() - state.tableCreatedAtMs) / 1000L).coerceAtLeast(0L)
                    val hours = diffSec / 3600L
                    val mins = (diffSec % 3600L) / 60L
                    if (hours > 0L) "${hours}h${mins}m" else "${mins.coerceAtLeast(1L)}m"
                } else {
                    ""
                }
                val trailingMeta = listOf("${state.smallBlind}/${state.bigBlind}", handPart, elapsedPart)
                    .filter { it.isNotEmpty() }
                    .joinToString(" · ")
                Text(
                    text = trailingMeta,
                    style = TextStyle(
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.sp,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = PokerColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }

        if (canManage && state.pendingBuyinRequestCount > 0) {
            Box(
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP.dp,
                        minHeight = TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP.dp,
                    )
                    .minimumInteractiveComponentSize()
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Open buy-in requests",
                        onClick = onOpenBuyinRequests,
                    )
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF7C2D12))
                        .border(1.dp, PokerColors.Gold, RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Requests (${state.pendingBuyinRequestCount})",
                        color = PokerColors.GoldBright,
                        style = TextStyle(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.sp,
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        TableTopBarIconButton(onClick = onOpenTableLedger) {
            Icon(
                Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = "Table Ledger",
                tint = PokerColors.Gold,
                modifier = Modifier.size(18.5.dp),
            )
        }

        TableTopBarIconButton(onClick = onOpenHandHistory) {
            Icon(
                Icons.Default.History,
                contentDescription = "Hand History",
                tint = PokerColors.Gold,
                modifier = Modifier.size(18.5.dp),
            )
        }

        TableTopBarIconButton(onClick = onOpenSettings) {
            Icon(
                Icons.Default.Settings,
                contentDescription = "Table Settings",
                tint = PokerColors.TextPrimary,
                modifier = Modifier.size(18.5.dp),
            )
        }
    }
    PokerHairlineDivider()
    }
}

@Composable
private fun TableTopBarIconButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP.dp)
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun TableMenuActionRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = PokerColors.TextPrimary,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TABLE_TOP_BAR_MIN_TOUCH_TARGET_DP.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (destructive) PokerColors.CrimsonFold.copy(alpha = 0.14f) else PokerColors.DeepBg)
            .border(
                width = 1.dp,
                color = if (destructive) PokerColors.CrimsonFold.copy(alpha = 0.45f) else PokerColors.BorderSubtle,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (destructive) Color(0xFFFFB4AB) else PokerColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = PokerColors.TextMuted.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp),
        )
    }
}

internal data class SeatPosition(
    val visualSlot: Int,
    val centerX: Float,
    val centerY: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal data class SeatRingGeometry(
    val cx: Float,
    val cy: Float,
    val rx: Float,
    val ry: Float,
    val badgeWidth: Float,
    val badgeHeight: Float,
    val compact: Boolean,
    val seats: List<SeatPosition>,
)

internal fun computeBlindSeats(
    dealerSeat: Int,
    activeSeatIndices: List<Int>,
): Pair<Int?, Int?> {
    val sorted = activeSeatIndices.distinct().sorted()
    if (sorted.size < 2) return null to null
    val dealerIdx = sorted.indexOf(dealerSeat).takeIf { it >= 0 } ?: 0
    return if (sorted.size == 2) {
        val sb = sorted[dealerIdx]
        val bb = sorted[(dealerIdx + 1) % 2]
        sb to bb
    } else {
        val sb = sorted[(dealerIdx + 1) % sorted.size]
        val bb = sorted[(dealerIdx + 2) % sorted.size]
        sb to bb
    }
}

internal fun computeBetChipCenter(
    pos: SeatPosition,
    geom: SeatRingGeometry,
    heroInDock: Boolean = false,
    hasDualBoard: Boolean = false,
    isReplay: Boolean = false,
): Pair<Float, Float> {
    val dx = pos.centerX - geom.cx
    val dy = pos.centerY - geom.cy
    val pillHalfW = if (isReplay) 30f else 39f
    val pillHalfH = if (isReplay) 11f else 13f

    // Center keep-out zone covering POT pill, community cards (single or R1/R2 dual board), and winner/action banner
    val keepOutLeft: Float
    val keepOutRight: Float
    val keepOutTop: Float
    val keepOutBottom: Float
    if (isReplay) {
        keepOutLeft = geom.cx - 82f
        keepOutRight = geom.cx + 82f
        keepOutTop = geom.cy - (if (hasDualBoard) 50f else 38f)
        keepOutBottom = geom.cy + (if (hasDualBoard) 50f else 38f)
    } else {
        keepOutLeft = geom.cx - 122f
        keepOutRight = geom.cx + 122f
        val dualHalfH = minOf(106f, geom.ry * 0.84f).coerceAtLeast(82f)
        val singleKeepOutTopOffset = if (geom.cy >= 215f) 74f else (geom.cy * 0.24f).coerceIn(44f, 60f)
        val singleKeepOutBottomOffset = if (geom.cy >= 215f) 56f else (geom.cy * 0.25f).coerceIn(44f, 56f)
        keepOutTop = geom.cy - (if (hasDualBoard) dualHalfH else singleKeepOutTopOffset)
        keepOutBottom = geom.cy + (if (hasDualBoard) dualHalfH + 4f else singleKeepOutBottomOffset)
    }

    var bx: Float
    var by: Float
    val extraBottom = if (geom.compact) 16f else 14f
    val seatHalfW = geom.badgeWidth / 2f
    val visPillHalfW = if (geom.compact) 28f else 31f
    val isMidSideNineMax = !isReplay && geom.compact && pos.visualSlot != 0 && kotlin.math.abs(dy) < geom.ry * 0.30f
    val isUpperSideNineMax = !isReplay && geom.compact && pos.visualSlot != 0 && dy < 0f && !isMidSideNineMax && pos.centerY >= geom.cy * 0.50f && kotlin.math.abs(dx) >= geom.rx * 0.25f
    val seatVisualBottom = pos.bottom + extraBottom
    val hasTopCenter = !isReplay && geom.seats.any { other ->
        other.visualSlot != pos.visualSlot &&
            kotlin.math.abs(other.centerX - geom.cx) < geom.rx * 0.25f &&
            other.centerY < geom.cy
    }

    when {
        // Hero bottom seat: place chips cleanly inside the lower felt above Hero's avatar
        pos.visualSlot == 0 -> {
            if (isReplay) {
                // In replay mode Hero's hole cards sit directly above the avatar, so place
                // the wager chip cleanly to the left of Hero's pod instead of over the cards.
                bx = (pos.left - pillHalfW - 8f).coerceAtLeast(pillHalfW + 4f)
                by = (pos.centerY - 4f).coerceAtLeast(keepOutBottom + pillHalfH + 2f)
            } else {
                val minClearY = keepOutBottom + pillHalfH + 2f
                if (heroInDock) {
                    bx = geom.cx
                    by = (pos.centerY - 12f).coerceAtLeast(minClearY)
                } else {
                    val heroAvatarHalfW = if (geom.compact) 21f else 27f
                    val maxClearY = pos.top - pillHalfH - 2f
                    val heroVisualTop = pos.top - if (geom.compact) 14f else 10f
                    if (minClearY <= maxClearY) {
                        bx = geom.cx
                        by = (heroVisualTop - pillHalfH - 6f).coerceIn(minClearY, maxClearY)
                    } else {
                        bx = (geom.cx + heroAvatarHalfW + pillHalfW + 3f).coerceAtMost(geom.cx * 2f - pillHalfW - 6f)
                        by = minClearY
                    }
                }
            }
        }
        // Top-center seat (2-max slot 1, 6-max slot 3): directly beneath full rendered stack pill
        kotlin.math.abs(dx) < geom.rx * 0.25f && dy < 0f -> {
            if (isReplay) {
                bx = pos.centerX
                val verticalGap = keepOutTop - pos.bottom
                by = if (verticalGap >= pillHalfH * 2f + 2f) {
                    (pos.bottom + keepOutTop) / 2f
                } else {
                    (pos.bottom + pillHalfH + 2f).coerceAtMost(keepOutTop - pillHalfH - 2f)
                }
            } else {
                val minClearY = seatVisualBottom + pillHalfH + 4f
                val maxClearY = keepOutTop - pillHalfH - 2f
                if (minClearY <= maxClearY) {
                    bx = pos.centerX
                    by = minClearY + (maxClearY - minClearY) * 0.45f
                } else {
                    bx = (pos.centerX + seatHalfW + pillHalfW + 6f).coerceAtMost(geom.cx * 2f - pillHalfW - 6f)
                    by = (pos.centerY + 6f).coerceIn(pillHalfH + 4f, (keepOutTop - pillHalfH - 2f).coerceAtLeast(pillHalfH + 4f))
                }
            }
        }
        // Top-row corner/side seats (9-max slots 4/5 & 6-max slots 2/4): cleanly BELOW stack pill
        !isReplay && dy < 0f && pos.centerY < geom.cy * 0.50f -> {
            val inwardShift = if (geom.compact && !hasTopCenter) 18f else 6f
            bx = pos.centerX + if (dx > 0f) -inwardShift else inwardShift
            by = seatVisualBottom + pillHalfH + if (geom.compact) 2f else 4f
            if (hasTopCenter) {
                val tc = geom.seats.firstOrNull { other ->
                    other.visualSlot != pos.visualSlot &&
                        kotlin.math.abs(other.centerX - geom.cx) < geom.rx * 0.25f &&
                        other.centerY < geom.cy
                }
                if (tc != null) {
                    val tcLeft = tc.centerX - seatHalfW
                    val tcRight = tc.centerX + seatHalfW
                    if (dx < 0f && bx + pillHalfW > tcLeft - 4f) {
                        bx = minOf(bx, tcLeft - pillHalfW - 4f)
                    } else if (dx > 0f && bx - pillHalfW < tcRight + 4f) {
                        bx = maxOf(bx, tcRight + pillHalfW + 4f)
                    }
                }
            }
            if (by + pillHalfH > keepOutTop - 2f) {
                by = maxOf(seatVisualBottom + pillHalfH + 2f, keepOutTop - pillHalfH - 2f)
            }
        }
        // 9-max Mid-Left / Mid-Right seats (slots 2/7): on single-board, place ABOVE-INWARD of the player
        // in the open felt corner beside the POT pill and cleanly above the 5 community cards.
        isMidSideNineMax -> {
            if (!hasDualBoard) {
                bx = if (dx < 0f) pos.centerX + seatHalfW + visPillHalfW else pos.centerX - seatHalfW - visPillHalfW
                by = geom.cy - 24f
            } else {
                bx = if (dx < 0f) pos.centerX + seatHalfW + visPillHalfW + 2f else pos.centerX - seatHalfW - visPillHalfW - 2f
                by = maxOf(pos.centerY + 16f, keepOutBottom + pillHalfH + 2f)
            }
        }
        // Mid-upper side seats (9-max slots 3/6): strictly inward beside avatar
        dy < 0f -> {
            if (isReplay) {
                bx = geom.cx + dx * 0.48f
                by = pos.centerY + 18f
            } else {
                bx = if (dx < 0f) pos.centerX + seatHalfW + visPillHalfW + 1f else pos.centerX - seatHalfW - visPillHalfW - 1f
                by = if (isUpperSideNineMax && !hasDualBoard) {
                    minOf(geom.cy - 52f, maxOf(134f, maxOf(pos.centerY + 24f, keepOutTop - pillHalfH - 2f)))
                } else {
                    minOf(keepOutTop - pillHalfH - 2f, pos.centerY + if (geom.compact) 20f else 4f)
                }
            }
        }
        // 9-max lower corner seats (slots 1/8, e.g. Kenji/Sofia): place above-inward of avatar (clearing hole cards & forming an arc with Hero)
        !isReplay && geom.compact && pos.visualSlot != 0 && pos.centerY > geom.cy * 1.4f && (pos.top - pillHalfH - 1f) >= (keepOutBottom + pillHalfH + 2f) -> {
            bx = pos.centerX + if (dx < 0f) 54f else -54f
            by = maxOf(keepOutBottom + pillHalfH + 2f, pos.top - pillHalfH - 1f)
        }
        // Lower side seats (6-max slots 1/5) when open felt exists ABOVE avatar
        !isReplay && !geom.compact && pos.centerY > geom.cy * 1.4f && (pos.top - pillHalfH - 4f) >= (keepOutBottom + pillHalfH + 2f) -> {
            bx = pos.centerX
            by = pos.top - pillHalfH - 8f
            val hero = geom.seats.firstOrNull { it.visualSlot == 0 }
            if (hero != null) {
                val heroLeft = hero.centerX - seatHalfW
                val heroRight = hero.centerX + seatHalfW
                if (dx < 0f && bx + pillHalfW > heroLeft - 4f) {
                    bx = heroLeft - pillHalfW - 4f
                } else if (dx > 0f && bx - pillHalfW < heroRight + 4f) {
                    bx = heroRight + pillHalfW + 4f
                }
            }
        }
        // Mid-lower side seats (9-max slots 2/7) or tight lower seats: strictly inward clear of own stack & hero
        else -> {
            if (isReplay) {
                bx = geom.cx + dx * 0.45f
                by = pos.centerY + 14f
            } else {
                bx = if (dx < 0f) pos.centerX + seatHalfW + visPillHalfW + 2f else pos.centerX - seatHalfW - visPillHalfW - 2f
                by = if (pos.centerY > geom.cy * 1.4f) pos.centerY - 10f else pos.centerY - 8f
            }
        }
    }

    if (!isReplay) {
        bx = bx.coerceIn(pillHalfW + 4f, (geom.cx * 2f - pillHalfW - 4f).coerceAtLeast(pillHalfW + 4f))
        by = by.coerceIn(pillHalfH + 4f, (geom.cy * 2f - pillHalfH - 4f).coerceAtLeast(pillHalfH + 4f))
    }

    // Dynamic keep-out push: if the wager pill would intersect the POT/board/banner zone,
    // push it cleanly above (for upper seats) or below (for lower/mid seats) the keep-out band.
    val inSingleBoardPotCorner = (isMidSideNineMax || isUpperSideNineMax) && !hasDualBoard
    val hitsX = (bx + pillHalfW) > keepOutLeft && (bx - pillHalfW) < keepOutRight
    val hitsY = (by + pillHalfH) > keepOutTop && (by - pillHalfH) < keepOutBottom
    if (!inSingleBoardPotCorner && hitsX && hitsY) {
        if (isReplay && pos.visualSlot == 0) {
            bx = (pos.left - pillHalfW - 6f).coerceAtLeast(pillHalfW + 4f)
            by = pos.centerY
        } else if (pos.visualSlot != 0) {
            by = if (pos.centerY < geom.cy) {
                keepOutTop - pillHalfH - (if (isReplay) 3f else 4f)
            } else {
                minOf(geom.cy * 2f - pillHalfH - 4f, keepOutBottom + pillHalfH + (if (isReplay) 3f else 2f))
            }
        }
    }

    // Final safety pass: never overlap own seat's avatar or stack pill (nudge horizontally so board keep-out stays intact)
    if (!isReplay && pos.visualSlot != 0) {
        val ownLeft = pos.centerX - seatHalfW
        val ownRight = pos.centerX + seatHalfW
        val ownVisualBottom = if (isMidSideNineMax) pos.bottom + 2f else seatVisualBottom
        val overlapsOwn = (bx + visPillHalfW) > ownLeft &&
            (bx - visPillHalfW) < ownRight &&
            (by + pillHalfH) > pos.top &&
            (by - pillHalfH) < ownVisualBottom
        if (overlapsOwn) {
            if (kotlin.math.abs(dx) < geom.rx * 0.25f) {
                val candX = ownRight + visPillHalfW + 4f
                bx = if (candX + pillHalfW <= geom.cx * 2f - 4f) candX else (ownLeft - visPillHalfW - 4f).coerceAtLeast(pillHalfW + 4f)
            } else {
                val inwardX = if (dx < 0f) ownRight + visPillHalfW + 3f else ownLeft - visPillHalfW - 3f
                val hitsInwardBoard = (inwardX + pillHalfW) > keepOutLeft &&
                    (inwardX - pillHalfW) < keepOutRight &&
                    (by + pillHalfH) > keepOutTop &&
                    (by - pillHalfH) < keepOutBottom
                bx = if (!hitsInwardBoard) {
                    inwardX.coerceIn(pillHalfW + 4f, (geom.cx * 2f - pillHalfW - 4f).coerceAtLeast(pillHalfW + 4f))
                } else {
                    val altX = if (dx < 0f) (ownLeft - visPillHalfW - 3f) else (ownRight + visPillHalfW + 3f)
                    altX.coerceIn(pillHalfW + 4f, (geom.cx * 2f - pillHalfW - 4f).coerceAtLeast(pillHalfW + 4f))
                }
            }
        }
    }

    if (!isReplay && pos.visualSlot != 0 && dy > 0f && !inSingleBoardPotCorner) {
        val hero = geom.seats.firstOrNull { it.visualSlot == 0 }
        if (hero != null) {
            val heroMinClearY = keepOutBottom + pillHalfH + 2f
            val heroMaxClearY = hero.top - pillHalfH - 2f
            if (heroMinClearY <= heroMaxClearY) {
                val heroVisualTop = hero.top - if (geom.compact) 14f else 10f
                val heroChipY = (heroVisualTop - pillHalfH - 6f).coerceIn(heroMinClearY, heroMaxClearY)
                val hitsHeroChipX = (bx + visPillHalfW) > (geom.cx - visPillHalfW) && (bx - visPillHalfW) < (geom.cx + visPillHalfW)
                val hitsHeroChipY = kotlin.math.abs(by - heroChipY) < (pillHalfH * 2f + 2f)
                if (hitsHeroChipX && hitsHeroChipY) {
                    by = (heroChipY + pillHalfH * 2f + 4f).coerceAtMost(geom.cy * 2f - pillHalfH - 4f)
                }
            }
        }
    }

    return bx to by
}

internal fun computeSeatRingGeometry(
    widthDp: Float,
    heightDp: Float,
    totalSeats: Int,
    edgeMarginDp: Float = 4f,
    bottomMarginDp: Float = edgeMarginDp,
    badgeWidthOverride: Float? = null,
    badgeHeightOverride: Float? = null,
): SeatRingGeometry {
    val seatCount = totalSeats.coerceAtLeast(2)
    val compact = seatCount >= 7
    val badgeW = badgeWidthOverride ?: if (compact) 64f else if (widthDp < 400f) 74f else 84f
    val badgeH = badgeHeightOverride ?: if (compact) 56f else 78f
    val halfW = badgeW / 2f
    val halfH = badgeH / 2f

    val usableHeight = (heightDp - (bottomMarginDp - edgeMarginDp).coerceAtLeast(0f)).coerceAtLeast(badgeH)
    val cx = widthDp / 2f
    val cy = usableHeight * 0.50f

    val minX = edgeMarginDp + halfW
    val maxX = (widthDp - edgeMarginDp - halfW).coerceAtLeast(minX)
    val minY = edgeMarginDp + halfH
    val maxY = (heightDp - bottomMarginDp - halfH).coerceAtLeast(minY)

    val rx = ((maxX - minX) / 2f).coerceAtLeast(0f)
    val ry = ((maxY - minY) / 2f).coerceAtLeast(0f)

    // Hand-tuned normalized portrait anchors that keep the center community-card band (y ≈ 0.40..0.60)
    // 100% clear of opponent seats on 2-max, 6-max, and 9-max tables.
    val normalizedAnchors: List<Pair<Float, Float>>? = when (seatCount) {
        2 -> listOf(
            0.50f to 0.92f, // Hero (bottom)
            0.50f to 0.13f, // Opponent (top)
        )
        6 -> listOf(
            0.50f to 0.91f, // Slot 0: Hero (bottom)
            0.11f to 0.69f, // Slot 1: Lower-Left (even hexagonal spacing, clears board & chat FAB)
            0.11f to 0.31f, // Slot 2: Upper-Left (even hexagonal spacing, clears board)
            0.50f to 0.10f, // Slot 3: Top-Center
            0.89f to 0.31f, // Slot 4: Upper-Right (even hexagonal spacing, clears board)
            0.89f to 0.69f, // Slot 5: Lower-Right (even hexagonal spacing, clears board & chat FAB)
        )
        9 -> listOf(
            0.50f to 0.91f, // Slot 0: Hero (bottom)
            0.16f to 0.81f, // Slot 1: Lower-Left
            0.09f to 0.54f, // Slot 2: Mid-Left
            0.11f to 0.28f, // Slot 3: Upper-Left
            0.32f to 0.08f, // Slot 4: Top-Left
            0.68f to 0.08f, // Slot 5: Top-Right
            0.89f to 0.28f, // Slot 6: Upper-Right
            0.91f to 0.54f, // Slot 7: Mid-Right
            0.84f to 0.81f, // Slot 8: Lower-Right
        )
        else -> null
    }

    val positions = if (normalizedAnchors != null) {
        normalizedAnchors.mapIndexed { visualSlot, (nx, ny) ->
            val x = (widthDp * nx).coerceIn(minX, maxX)
            val y = (heightDp * ny).coerceIn(minY, maxY)
            SeatPosition(
                visualSlot = visualSlot,
                centerX = x,
                centerY = y,
                left = x - halfW,
                top = y - halfH,
                right = x + halfW,
                bottom = y + halfH,
            )
        }
    } else {
        val ellipseRx = (widthDp * 0.43f).coerceAtMost(rx)
        val ellipseRy = (usableHeight * 0.40f).coerceAtMost(ry)
        (0 until seatCount).map { visualSlot ->
            val angle = (PI / 2.0) + (2.0 * PI * visualSlot / seatCount)
            val x = (cx + (ellipseRx * cos(angle)).toFloat()).coerceIn(minX, maxX)
            val y = (cy + (ellipseRy * sin(angle)).toFloat()).coerceIn(minY, maxY)
            SeatPosition(
                visualSlot = visualSlot,
                centerX = x,
                centerY = y,
                left = x - halfW,
                top = y - halfH,
                right = x + halfW,
                bottom = y + halfH,
            )
        }
    }

    return SeatRingGeometry(
        cx = cx,
        cy = cy,
        rx = rx,
        ry = ry,
        badgeWidth = badgeW,
        badgeHeight = badgeH,
        compact = compact,
        seats = positions,
    )
}

@Composable
private fun PortraitPokerFelt(
    state: TableUiState,
    displayPrefs: GameplayDisplayPrefs,
    feltEffects: List<FeltEffect>,
    canManage: Boolean = false,
    statsEnabled: Boolean = false,
    onEffectFinished: (Long) -> Unit,
    onToggleBigBlinds: () -> Unit,
    onTapEmptySeat: (Int) -> Unit,
    onTapHeroSeat: () -> Unit,
    onTapOpponentSeat: (SeatView) -> Unit = {},
    onDealNextHand: () -> Unit,
    onResumeTable: () -> Unit,
    onOpenRefill: () -> Unit = {},
    onCancelQueuedAction: () -> Unit = {},
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wDp = maxWidth.value
        val hDp = maxHeight.value
        val totalSeats = state.maxSeats.coerceAtLeast(2)
        val rotationOffset = state.heroSeat?.seat ?: 0
        val seatsByIdx = remember(state.seats) { state.seats.associateBy { it.seat } }
        val geom = remember(wDp, hDp, totalSeats) {
            computeSeatRingGeometry(
                widthDp = wDp,
                heightDp = hDp,
                totalSeats = totalSeats,
                edgeMarginDp = 14f,
                bottomMarginDp = if (totalSeats >= 7) 26f else if (hDp < 380f) 20f else 24f,
            )
        }

        val actingSeat = state.actingSeat
        val hasActiveActor = actingSeat != null &&
            !state.isPaused &&
            state.street != Street.WAITING &&
            state.street != Street.SHOWDOWN
        val actingPos = if (hasActiveActor) {
            val activeIdx = actingSeat
            val visualSlot = ((activeIdx - rotationOffset) % totalSeats + totalSeats) % totalSeats
            geom.seats.firstOrNull { it.visualSlot == visualSlot }
        } else {
            null
        }
        val targetSpotlightAngle = actingPos?.let {
            atan2(it.centerY - geom.cy, it.centerX - geom.cx)
        }
        var unwrappedSpotlightAngle by remember { mutableFloatStateOf(targetSpotlightAngle ?: 0f) }
        var wasSpotlightVisible by remember { mutableStateOf(actingPos != null) }
        androidx.compose.runtime.LaunchedEffect(targetSpotlightAngle, actingPos != null) {
            if (targetSpotlightAngle != null) {
                unwrappedSpotlightAngle = if (wasSpotlightVisible) {
                    unwrapShortestAngle(unwrappedSpotlightAngle, targetSpotlightAngle)
                } else {
                    targetSpotlightAngle
                }
                wasSpotlightVisible = true
            } else {
                wasSpotlightVisible = false
            }
        }
        val animatedSpotlightAngle by animateFloatAsState(
            targetValue = unwrappedSpotlightAngle,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 220f),
            label = "spotlightAngle",
        )
        val spotlightAlpha by animateFloatAsState(
            targetValue = if (actingPos != null) 1f else 0f,
            animationSpec = tween(durationMillis = 220),
            label = "spotlightAlpha",
        )
        val spotlightTargetColor = when {
            state.isTimebankActive || state.isDisconnectGrace -> Color(0xFFF59E0B)
            state.turnRemainingMs in 1..3_000 -> PokerColors.CrimsonFold
            state.turnRemainingMs in 3_001..5_000 -> Color(0xFFF59E0B)
            else -> Color(0xFFF5D782)
        }
        val animatedSpotlightColor by animateColorAsState(
            targetValue = spotlightTargetColor,
            animationSpec = tween(durationMillis = 240),
            label = "spotlightColor",
        )

        // Draw wider full-bleed portrait stadium oval felt + wood rail + rotating acting spotlight cone
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = size.width * (if (geom.compact) 0.105f else 0.145f)
            val padTop = size.height * (if (geom.compact) 0.085f else 0.115f)
            val padBottom = size.height * (if (geom.compact) 0.125f else 0.165f)
            val ovalW = (size.width - padX * 2f).coerceAtLeast(20f)
            val ovalH = (size.height - padTop - padBottom).coerceAtLeast(20f)
            val corner = minOf(ovalW, ovalH) * 0.42f
            val railPx = 7.dp.toPx()
            val trimPx = 2.dp.toPx()
            val trimStrokePx = 1.5.dp.toPx()
            val insetPx = 11.dp.toPx()
            val feltCenterY = padTop + ovalH / 2f

            // Outer rail
            drawRoundRect(
                color = PokerColors.RailWood,
                topLeft = Offset(padX - railPx, padTop - railPx),
                size = Size(ovalW + railPx * 2f, ovalH + railPx * 2f),
                cornerRadius = CornerRadius(corner + railPx, corner + railPx),
            )
            // Gold trim
            drawRoundRect(
                color = PokerColors.GoldSoft,
                topLeft = Offset(padX - trimPx, padTop - trimPx),
                size = Size(ovalW + trimPx * 2f, ovalH + trimPx * 2f),
                cornerRadius = CornerRadius(corner + trimPx, corner + trimPx),
                style = Stroke(width = trimStrokePx),
            )
            // Felt radial fill
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(PokerColors.FeltCenter, PokerColors.FeltEdge),
                    center = Offset(size.width / 2f, feltCenterY),
                    radius = maxOf(ovalW, ovalH) * 0.65f,
                ),
                topLeft = Offset(padX, padTop),
                size = Size(ovalW, ovalH),
                cornerRadius = CornerRadius(corner, corner),
            )
            // Subtle inner betting line ring for casino felt depth
            if (ovalW > insetPx * 3f && ovalH > insetPx * 3f) {
                drawRoundRect(
                    color = Color(0x1AD9B25F),
                    topLeft = Offset(padX + insetPx, padTop + insetPx),
                    size = Size(ovalW - insetPx * 2f, ovalH - insetPx * 2f),
                    cornerRadius = CornerRadius((corner - insetPx).coerceAtLeast(10f), (corner - insetPx).coerceAtLeast(10f)),
                    style = Stroke(width = 1.5f),
                )
            }
            // Rotating casino spotlight cone pointing toward the acting player
            if (spotlightAlpha > 0.01f && ovalW > 20f && ovalH > 20f) {
                val feltClip = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = padX,
                            top = padTop,
                            right = padX + ovalW,
                            bottom = padTop + ovalH,
                            cornerRadius = CornerRadius(corner, corner),
                        ),
                    )
                }
                clipPath(feltClip) {
                    val cx = size.width / 2f
                    val cy = feltCenterY
                    val spread = 0.38f
                    val reach = hypot(ovalW, ovalH) * 0.62f
                    val leftPt = Offset(
                        cx + cos(animatedSpotlightAngle - spread) * reach,
                        cy + sin(animatedSpotlightAngle - spread) * reach,
                    )
                    val rightPt = Offset(
                        cx + cos(animatedSpotlightAngle + spread) * reach,
                        cy + sin(animatedSpotlightAngle + spread) * reach,
                    )
                    val endPt = Offset(
                        cx + cos(animatedSpotlightAngle) * reach,
                        cy + sin(animatedSpotlightAngle) * reach,
                    )
                    val conePath = Path().apply {
                        moveTo(cx, cy)
                        lineTo(leftPt.x, leftPt.y)
                        lineTo(rightPt.x, rightPt.y)
                        close()
                    }
                    drawPath(
                        path = conePath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                animatedSpotlightColor.copy(alpha = 0.03f * spotlightAlpha),
                                animatedSpotlightColor.copy(alpha = 0.24f * spotlightAlpha),
                            ),
                            start = Offset(cx, cy),
                            end = endPt,
                        ),
                    )
                    val poolCenter = Offset(
                        cx + cos(animatedSpotlightAngle) * ovalW * 0.43f,
                        cy + sin(animatedSpotlightAngle) * ovalH * 0.43f,
                    )
                    val poolRadius = (if (geom.compact) 54f else 68f) * density
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedSpotlightColor.copy(alpha = 0.26f * spotlightAlpha),
                                Color.Transparent,
                            ),
                            center = poolCenter,
                            radius = poolRadius,
                        ),
                        radius = poolRadius,
                        center = poolCenter,
                    )
                }
            }
        }

        // Center Pot + Community Board + Action/Deal Banner
        val hasDualBoard = state.boardB.isNotEmpty()
        val isCompactW = (state.maxSeats >= 7 && wDp < 560f) || wDp < 400f
        val isCompactH = hDp < 370f
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (hasDualBoard || isCompactH) 4.dp else 7.dp),
        ) {
            // Pot Pill with spring pulse on pot increase
            var potPulseTrigger by remember { mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(state.potTotal) {
                if (state.potTotal > 0L) {
                    potPulseTrigger = true
                    kotlinx.coroutines.delay(180L)
                    potPulseTrigger = false
                }
            }
            val potScale by animateFloatAsState(
                targetValue = if (potPulseTrigger) 1.14f else 1f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
                label = "potPulse",
            )
            val sweatBorderColor = if (state.isAllInRunout) {
                val sweatTrans = rememberInfiniteTransition(label = "potSweatBorder")
                val c by sweatTrans.animateColor(
                    initialValue = PokerColors.Gold,
                    targetValue = Color(0xFFE05246),
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "potSweatGlow",
                )
                c
            } else {
                PokerColors.GoldSoft
            }
            if (!state.ritOffered && state.ritDecision != com.example.clubpoker.proto.RitDecisionKind.NONE) {
                val isTwice = state.ritDecision == com.example.clubpoker.proto.RitDecisionKind.TWICE
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isTwice) Color(0x591B7F4C) else Color(0x8C000000))
                        .border(
                            width = 1.dp,
                            color = if (isTwice) PokerColors.GoldSoft else Color(0x38FFFFFF),
                            shape = RoundedCornerShape(999.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (isTwice) "RUNNING IT TWICE" else "RUNNING IT ONCE",
                        color = if (isTwice) PokerColors.Gold else PokerColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp,
                    )
                }
            }
            if (state.potTotal > 0L && !state.isPaused && !state.tableTerminated) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .scale(potScale)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x99000000))
                            .border(
                                width = if (state.isAllInRunout) 2.dp else 1.dp,
                                color = sweatBorderColor,
                                shape = RoundedCornerShape(999.dp),
                            )
                            .clickable { onToggleBigBlinds() }
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "POT ${formatChipAmount(state.potTotal, state.bigBlind, displayPrefs.displayInBigBlinds)}",
                            color = PokerColors.Gold,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            modifier = Modifier.testTag("table_pot_label"),
                        )
                    }
                    if (state.pots.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            state.pots.forEachIndexed { idx, pot ->
                                val potLabel = if (idx == 0) "Main" else "Side $idx"
                                val potAmt = formatChipAmount(pot.amount, state.bigBlind, displayPrefs.displayInBigBlinds)
                                val bg = if (idx == 0) Color(0xD10B291E) else Color(0xD1291E0B)
                                val border = (if (idx == 0) PokerColors.Gold else Color(0xFFF59E0B)).copy(alpha = 0.55f)
                                val fg = if (idx == 0) PokerColors.Gold else Color(0xFFFCD34D)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(bg)
                                        .border(1.dp, border, RoundedCornerShape(999.dp))
                                        .clickable { onToggleBigBlinds() }
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "$potLabel $potAmt",
                                        color = fg,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Board A (up to 5 casino-legible cards; scaled cleanly on 7-9max & compact viewports to avoid side-seat collisions)
            val boardCardW = when {
                hasDualBoard && (isCompactW || isCompactH) -> 28.dp
                hasDualBoard -> 34.dp
                isCompactW || isCompactH -> 36.dp
                else -> 42.dp
            }
            val boardCardH = when {
                hasDualBoard && (isCompactW || isCompactH) -> 40.dp
                hasDualBoard -> 48.dp
                isCompactW || isCompactH -> 52.dp
                else -> 60.dp
            }
            val winCardsA = state.winningCardsBoardA
            val hasWinComboA = winCardsA.isNotEmpty()
            val sweatSlotsA = remember(state.isAllInRunout, state.boardA.size) {
                if (!state.isAllInRunout) emptySet()
                else when (state.boardA.size) {
                    0 -> setOf(0, 1, 2)
                    3 -> setOf(3)
                    4 -> setOf(4)
                    else -> emptySet()
                }
            }
            val sweatSlotsB = remember(state.isAllInRunout, state.ritDecision, state.street, state.boardA.size, state.boardB.size) {
                if (!state.isAllInRunout) emptySet()
                else if (state.ritDecision == com.example.clubpoker.proto.RitDecisionKind.TWICE) {
                    when {
                        state.boardA.size == 5 && state.boardB.size == 1 && state.street == Street.TURN -> setOf(4)
                        state.boardB.size == 3 -> setOf(3)
                        state.boardB.size == 4 -> setOf(4)
                        else -> emptySet()
                    }
                } else if (state.boardB.isNotEmpty() && state.boardB.size < 5 && (state.boardA.size == 5 || state.boardA.size == state.boardB.size)) {
                    when (state.boardB.size) {
                        0 -> setOf(0, 1, 2)
                        3 -> setOf(3)
                        4 -> setOf(4)
                        else -> emptySet()
                    }
                } else {
                    emptySet()
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasDualBoard) {
                    Text(
                        text = "R1",
                        color = PokerColors.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.width(15.dp),
                    )
                }
                for (i in 0 until 5) {
                    val card = state.boardA.getOrNull(i)
                    val rabbitCard = if (card == null) {
                        state.rabbitHuntCards.getOrNull(i - state.boardA.size)
                    } else {
                        null
                    }
                    if (card != null) {
                        val chipBeatMs = 340L
                        val stagger = if (state.isAllInRunout && i < 3) {
                            chipBeatMs + i * 170L
                        } else if (i < 3) {
                            chipBeatMs + i * 60L
                        } else {
                            chipBeatMs
                        }
                        val inCombo = hasWinComboA && card.raw in winCardsA
                        val comboDimmed = hasWinComboA && !inCombo
                        Box(
                            modifier = Modifier
                                .offset(y = if (inCombo) (-4).dp else 0.dp)
                                .alpha(if (comboDimmed) 0.42f else 1f)
                                .then(
                                    if (inCombo) {
                                        Modifier.border(1.5.dp, PokerColors.Gold, RoundedCornerShape(8.dp))
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            AnimatedPlayingCard(
                                card = card,
                                animKey = "${state.handId}_bA_${i}_${card.raw}",
                                width = boardCardW,
                                height = boardCardH,
                                fourColorDeck = displayPrefs.fourColorDeck,
                                delayMs = stagger,
                                dramaticFlip = state.isAllInRunout,
                                flipDurationMs = if (i == 4) 620 else 460,
                            )
                        }
                    } else if (rabbitCard != null) {
                        AnimatedPlayingCard(
                            card = rabbitCard,
                            animKey = "${state.handId}_rh_${i}_${rabbitCard.raw}",
                            width = boardCardW,
                            height = boardCardH,
                            dimmed = true,
                            fourColorDeck = displayPrefs.fourColorDeck,
                            delayMs = (i - state.boardA.size).coerceAtLeast(0) * 55L,
                        )
                    } else if (i in sweatSlotsA) {
                        SweatCardBackSlot(
                            width = boardCardW,
                            height = boardCardH,
                            isRiver = i == 4,
                        )
                    } else if (state.street != Street.WAITING) {
                        Box(
                            modifier = Modifier
                                .size(width = boardCardW, height = boardCardH)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp)),
                        )
                    }
                }
            }

            // Board B (Double Board / RIT) aligned column-for-column with Board A
            if (hasDualBoard) {
                val winCardsB = state.winningCardsBoardB
                val hasWinComboB = winCardsB.isNotEmpty()
                val boardBOffset = when {
                    state.boardB.size >= 3 || (state.isDoubleBoard && state.ritDecision != com.example.clubpoker.proto.RitDecisionKind.TWICE) -> 0
                    state.boardB.size == 1 && state.street == Street.TURN -> 3
                    else -> (5 - state.boardB.size).coerceAtLeast(0)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "R2",
                        color = PokerColors.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.width(15.dp),
                    )
                    for (slot in 0 until 5) {
                        val bIdx = slot - boardBOffset
                        val card = if (bIdx in state.boardB.indices) state.boardB[bIdx] else null
                        if (card != null) {
                            val inCombo = hasWinComboB && card.raw in winCardsB
                            val comboDimmed = hasWinComboB && !inCombo
                            Box(
                                modifier = Modifier
                                    .offset(y = if (inCombo) (-4).dp else 0.dp)
                                    .alpha(if (comboDimmed) 0.42f else 1f)
                                    .then(
                                        if (inCombo) {
                                            Modifier.border(1.5.dp, PokerColors.Gold, RoundedCornerShape(8.dp))
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                AnimatedPlayingCard(
                                    card = card,
                                    animKey = "${state.handId}_bB_${slot}_${card.raw}",
                                    width = boardCardW,
                                    height = boardCardH,
                                    fourColorDeck = displayPrefs.fourColorDeck,
                                    delayMs = if (state.isAllInRunout && bIdx < 3) bIdx * 170L else if (bIdx < 3) bIdx * 60L else 0L,
                                    dramaticFlip = state.isAllInRunout && slot >= 3,
                                    flipDurationMs = if (slot == 4) 620 else 460,
                                )
                            }
                        } else if (slot in sweatSlotsB) {
                            SweatCardBackSlot(
                                width = boardCardW,
                                height = boardCardH,
                                isRiver = slot == 4,
                            )
                        } else {
                            Spacer(modifier = Modifier.size(width = boardCardW, height = boardCardH))
                        }
                    }
                }
            }

            // Rabbit Hunt badge when undealt runout cards are shown on the board
            if (state.rabbitHuntCards.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "RABBIT HUNT",
                        color = PokerColors.Gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Compact Showdown Result Card (replaces duplicate winner + hand description rows)
            if (state.street == Street.SHOWDOWN) {
                ShowdownResultCard(
                    handId = state.handId,
                    awards = state.lastAwards,
                    seats = state.seats,
                    boardA = state.boardA,
                    boardB = state.boardB,
                    variant = state.variant,
                    isDoubleBoard = state.isDoubleBoard,
                    bigBlind = state.bigBlind.coerceAtLeast(1L),
                    displayInBigBlinds = displayPrefs.displayInBigBlinds,
                    fallbackBanner = state.lastActionBanner,
                    heroSeatIndex = state.heroSeat?.seat,
                )
            }

            // Connection Lost / Server Unavailable Banner (grace period avoids flashing on routine background resume)
            var showDisconnectCard by remember { mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(state.connectionState, state.disconnectKind, state.tableTerminated) {
                if (state.connectionState == WsConnectionState.CONNECTED || state.tableTerminated) {
                    showDisconnectCard = false
                } else {
                    val waitMs = if (state.disconnectKind == WsDisconnectKind.SERVER_OUTAGE) 500L else 3_000L
                    kotlinx.coroutines.delay(waitMs)
                    showDisconnectCard = true
                }
            }
            AnimatedVisibility(
                visible = (showDisconnectCard || state.queuedOfflineAction != null) &&
                    !state.tableTerminated &&
                    (state.connectionState == WsConnectionState.RECONNECTING ||
                        state.connectionState == WsConnectionState.DISCONNECTED ||
                        state.queuedOfflineAction != null),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
            ) {
                val isServerOutage = state.disconnectKind == WsDisconnectKind.SERVER_OUTAGE
                val isSyncingQueued = state.connectionState == WsConnectionState.CONNECTED && state.queuedOfflineAction != null
                Column(
                    modifier = Modifier
                        .widthIn(max = 216.dp)
                        .testTag("table_conn_banner")
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xEB0B1C16))
                        .border(
                            1.dp,
                            if (isServerOutage || isSyncingQueued) PokerColors.GoldSoft else Color(0xA6EF4444),
                            RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = when {
                            isSyncingQueued -> "Syncing Table"
                            isServerOutage -> "Server Unavailable"
                            else -> "Connection Lost"
                        },
                        color = if (isServerOutage || isSyncingQueued) PokerColors.Gold else Color(0xFFFCA5A5),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = when {
                            isSyncingQueued -> "Confirming latest table state."
                            isServerOutage -> "Seat protected. Reconnecting soon."
                            else -> "Reconnecting — seat protected."
                        },
                        color = PokerColors.TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                    )
                    val queued = state.queuedOfflineAction
                    if (queued != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Queued: ${queued.label}",
                                color = PokerColors.Gold,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            TextButton(
                                onClick = onCancelQueuedAction,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .heightIn(min = 24.dp)
                                    .testTag("table_conn_cancel_queued_btn"),
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = PokerColors.TextPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Paused Table overlay card OR Deal Next Hand CTA
            if (state.isPaused && !state.tableTerminated) {
                val pausedAction = resolvePausedTableCardAction(state)
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xDD0B1C16))
                        .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (state.pausedZeroBalance) "Hosting Credits Depleted" else "Table Paused",
                        color = PokerColors.Gold,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = state.pauseReason?.ifBlank { null }
                            ?: if (state.pausedZeroBalance) "Hosting credits depleted" else "Paused by floor",
                        color = PokerColors.TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                    when (pausedAction) {
                        PausedTableCardAction.REFILL_AND_RESUME -> {
                            Button(
                                onClick = onOpenRefill,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PokerColors.Gold,
                                    contentColor = Color(0xFF1A1304),
                                ),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                            ) {
                                Text("Refill & Resume", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        PausedTableCardAction.WAITING_FOR_HOST_REFILL -> {
                            Text(
                                text = "Waiting for host to refill hosting credits",
                                color = PokerColors.Gold,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                        }
                        PausedTableCardAction.WAITING_FOR_HOST_RESUME -> {
                            Text(
                                text = "Waiting for host to resume table",
                                color = PokerColors.Gold,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                        }
                        PausedTableCardAction.RESUME_FLOOR -> {
                            Button(
                                onClick = onResumeTable,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PokerColors.Gold,
                                    contentColor = Color(0xFF1A1304),
                                ),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                            ) {
                                Text("Resume Table", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else if (state.canDealNextHand) {
                Button(
                    onClick = onDealNextHand,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1304),
                    ),
                ) {
                    Text("Deal Hand", fontWeight = FontWeight.Bold)
                }
            } else if (state.inTournamentMode && state.seatedCount >= 2 && state.tournamentBreak == null && state.tournamentFinishedEvent == null && state.street == Street.WAITING) {
                Text(
                    text = "Dealing next hand…",
                    color = PokerColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            } else if (state.seatedCount < 2) {
                Text(
                    text = if (state.inTournamentMode) {
                        if (state.tournamentFinishedEvent != null) "Tournament complete" else "Waiting for tournament players…"
                    } else {
                        "Tap any '+ Sit' seat • Need 2+ players to deal"
                    },
                    color = PokerColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        val seatWonAmounts = remember(state.lastAwards) {
            buildMap<Int, Long> {
                state.lastAwards.forEach { award ->
                    award.winnerSeats.forEach { wSeat ->
                        put(wSeat, (get(wSeat) ?: 0L) + award.amountEach)
                    }
                }
            }
        }

        val activeSeatIndices = remember(state.seats) {
            state.seats
                .filter { it.userId > 0L && it.status != SeatStatus.EMPTY && it.status != SeatStatus.SITTING_OUT }
                .map { it.seat }
        }
        val (sbSeat, bbSeat) = remember(state.dealerSeat, activeSeatIndices, state.street) {
            if (state.street == Street.WAITING) null to null
            else computeBlindSeats(state.dealerSeat, activeSeatIndices)
        }

        geom.seats.forEach { pos ->
            val actualSeatIdx = (pos.visualSlot + rotationOffset) % totalSeats
            val seat = seatsByIdx[actualSeatIdx] ?: SeatView(seat = actualSeatIdx, status = SeatStatus.EMPTY)
            val isHeroSeat = seat.userId == state.heroUserId && seat.userId > 0L

            val isLeftSide = pos.centerX < geom.cx - geom.rx * 0.25f
            val isRightSide = pos.centerX > geom.cx + geom.rx * 0.25f

            Box(
                modifier = Modifier
                    .offset(x = pos.left.dp, y = pos.top.dp)
                    .size(width = geom.badgeWidth.dp, height = geom.badgeHeight.dp)
                    .zIndex(if (state.actingSeat == seat.seat) 10f else 1f),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier.wrapContentSize(unbounded = true),
                    contentAlignment = Alignment.Center,
                ) {
                    SeatNode(
                        seat = seat,
                        seatCenterX = pos.centerX,
                        seatTopY = pos.top,
                        arenaWidth = wDp,
                        isHero = isHeroSeat,
                        heroAlreadySeated = state.heroSeat != null || state.inTournamentMode,
                        canManage = canManage,
                        statsEnabled = statsEnabled,
                        hudAllowed = state.tableHud?.hudAllowed ?: false,
                        isProHud = state.tableHud?.isPro ?: false,
                        hudPlayer = if (statsEnabled && seat.userId > 0L) {
                            state.tableHud?.players?.firstOrNull { it.userId == seat.userId }
                        } else null,
                        hasActiveActor = hasActiveActor,
                        isLeftSide = isLeftSide,
                        isRightSide = isRightSide,
                        isDealer = state.dealerSeat == seat.seat && state.street != Street.WAITING,
                        isSmallBlind = sbSeat == seat.seat && state.street != Street.WAITING,
                        isBigBlind = bbSeat == seat.seat && state.street != Street.WAITING,
                        isActing = state.actingSeat == seat.seat,
                        isDisconnectGrace = state.actingSeat == seat.seat && state.isDisconnectGrace,
                        isTimebankActive = state.actingSeat == seat.seat && state.isTimebankActive,
                        actionClockActive = state.street !in listOf(Street.WAITING, Street.SHOWDOWN) && state.turnTotalMs > 0,
                        turnRemainingMs = if (state.actingSeat == seat.seat) state.turnRemainingMs else 0,
                        turnProgress = if (state.actingSeat == seat.seat && state.turnTotalMs > 0) {
                            (state.turnRemainingMs.toFloat() / state.turnTotalMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f,
                        wonAmount = seatWonAmounts[seat.seat] ?: 0L,
                        winningCards = if (seat.seat in state.winningSeatIndices) state.winningCardsAll else emptySet(),
                        bigBlind = state.bigBlind.coerceAtLeast(1L),
                        displayPrefs = displayPrefs,
                        bountyChips = if (state.tournamentBountyMode != com.example.clubpoker.data.BountyMode.NONE && seat.userId > 0L) {
                            state.tournamentSeatBounties[seat.userId] ?: 0L
                        } else 0L,
                        reactionText = state.seatReactions[seat.seat],
                        actionBadge = state.seatActionBadges[seat.seat],
                        ritChoice = if (state.ritOffered) state.ritChoices[seat.seat] else null,
                        heroShownCards = if (state.heroSeat?.seat == seat.seat) {
                            val mask = computeShowMuckRevealedMask(state)
                            if (mask != 0) {
                                seat.holeCards.filterIndexed { idx, _ -> (mask and (1 shl idx)) != 0 }
                            } else {
                                emptyList()
                            }
                        } else {
                            emptyList()
                        },
                        compact = geom.compact,
                        onTapEmpty = { onTapEmptySeat(seat.seat) },
                        onTapHero = onTapHeroSeat,
                        onTapOpponent = { onTapOpponentSeat(seat) },
                    )
                }
            }
        }

        // Dedicated On-Table Bet Chip Layer: always rendered cleanly in front of each player inside the felt
        val betPillW = 78f
        val betPillH = 24f
        geom.seats.forEach { pos ->
            val actualSeatIdx = (pos.visualSlot + rotationOffset) % totalSeats
            val seat = seatsByIdx[actualSeatIdx] ?: return@forEach
            val (betCx, betCy) = computeBetChipCenter(
                pos = pos,
                geom = geom,
                heroInDock = false,
                hasDualBoard = state.boardB.isNotEmpty(),
            )
            Box(
                modifier = Modifier
                    .offset(
                        x = (betCx - betPillW / 2f).dp,
                        y = (betCy - betPillH / 2f).dp,
                    )
                    .width(betPillW.dp)
                    .zIndex(6f),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visible = seat.streetBet > 0L && seat.userId > 0L,
                    enter = scaleIn(initialScale = 0.65f, animationSpec = spring(dampingRatio = 0.6f, stiffness = 480f)) + fadeIn(),
                    exit = scaleOut(targetScale = 0.75f) + fadeOut(),
                ) {
                    PokerBetChipPill(
                        amount = seat.streetBet,
                        bigBlind = state.bigBlind.coerceAtLeast(1L),
                        displayInBigBlinds = displayPrefs.displayInBigBlinds,
                    )
                }
            }
        }

        // Transient On-Felt Action Effects (Check ripples, Chip flights, All-In shockwaves, Muck cards, Pot sweeps)
        TableActionEffectsOverlay(
            effects = feltEffects,
            geom = geom,
            rotationOffset = rotationOffset,
            totalSeats = totalSeats,
            onEffectFinished = onEffectFinished,
            modifier = Modifier.zIndex(20f),
        )
    }
}

@Composable
private fun SeatNode(
    seat: SeatView,
    seatCenterX: Float = 200f,
    seatTopY: Float = 100f,
    arenaWidth: Float = 400f,
    isHero: Boolean,
    heroAlreadySeated: Boolean,
    canManage: Boolean = false,
    statsEnabled: Boolean = false,
    hudAllowed: Boolean = false,
    isProHud: Boolean = false,
    hudPlayer: com.example.clubpoker.data.TableHudPlayer? = null,
    hasActiveActor: Boolean = false,
    isLeftSide: Boolean = false,
    isRightSide: Boolean = false,
    isDealer: Boolean,
    isSmallBlind: Boolean,
    isBigBlind: Boolean,
    isActing: Boolean,
    isDisconnectGrace: Boolean,
    isTimebankActive: Boolean = false,
    actionClockActive: Boolean = false,
    turnRemainingMs: Int,
    turnProgress: Float,
    wonAmount: Long,
    winningCards: Set<Int> = emptySet(),
    bigBlind: Long,
    displayPrefs: GameplayDisplayPrefs,
    bountyChips: Long = 0L,
    reactionText: String?,
    actionBadge: SeatActionBadge?,
    ritChoice: com.example.clubpoker.proto.RitChoiceKind? = null,
    compact: Boolean = false,
    onTapEmpty: () -> Unit,
    onTapHero: () -> Unit = {},
    onTapOpponent: () -> Unit = {},
    heroShownCards: List<com.example.clubpoker.proto.PokerCard> = emptyList(),
) {
    val isEmpty = seat.status == SeatStatus.EMPTY || seat.userId == 0L
    val avatarSize = if (compact) 42.dp else 54.dp
    val countdownSize = avatarSize + 3.dp
    val dealerSize = if (compact) 18.dp else 21.dp
    val emptySitSize = if (compact) 44.dp else 54.dp
    val emptyDotSize = if (compact) 32.dp else 40.dp

    if (isEmpty) {
        if (heroAlreadySeated) {
            Box(
                modifier = Modifier
                    .size(emptyDotSize)
                    .testTag("table_seat_${seat.seat}")
                    .clip(CircleShape)
                    .background(Color(0x33000000))
                    .border(1.dp, Color(0x339BB8AC), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("•", color = Color(0x559BB8AC), fontSize = if (compact) 12.sp else 14.sp)
            }
        } else {
            Box(
                modifier = Modifier
                    .size(emptySitSize)
                    .testTag("table_seat_${seat.seat}")
                    .clip(CircleShape)
                    .background(Color(0x55000000))
                    .border(1.dp, Color(0x669BB8AC), CircleShape)
                    .clickable { onTapEmpty() },
                contentAlignment = Alignment.Center,
            ) {
                Text("+ Sit", color = PokerColors.TextMuted, fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }

    val timerColor = when {
        isTimebankActive -> Color(0xFFF59E0B)
        isDisconnectGrace -> PokerColors.SignalFair
        turnRemainingMs in 1..3_000 -> PokerColors.CrimsonFold
        turnRemainingMs in 3_001..5_000 -> Color(0xFFF59E0B)
        turnRemainingMs in 5_001..8_000 -> PokerColors.Gold
        else -> PokerColors.SignalGood
    }
    val borderColor = when {
        isActing -> Color.Transparent
        isHero -> PokerColors.EmeraldAction
        seat.status == SeatStatus.FOLDED -> Color(0x55666666)
        else -> Color(0x99FFFFFF)
    }

    val seatScale by animateFloatAsState(
        targetValue = if (isActing) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "seatScale",
    )
    val seatAlpha by animateFloatAsState(
        targetValue = actingSeatAlpha(
            isActing = isActing,
            isHero = isHero,
            isFolded = seat.status == SeatStatus.FOLDED,
            hasActiveActor = hasActiveActor,
            wonAmount = wonAmount,
        ),
        animationSpec = tween(durationMillis = 220),
        label = "seatAlpha",
    )
    val haloScaleState = if (isActing) {
        val haloTransition = rememberInfiniteTransition(label = "seatHalo")
        haloTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "seatHaloScale",
        )
    } else {
        null
    }

    // Fixed-origin container: avatar + nameplate stay anchored at (pos.left, pos.top);
    // opponent hole cards sit cleanly centered above the avatar (in front, never behind or over the board).
    // Apply alpha on children (ModulateAlpha) rather than the outer Box so Auto saveLayer never clips negative-Y cards.
    Box(
        modifier = Modifier
            .testTag("table_seat_${seat.seat}")
            .graphicsLayer {
                scaleX = seatScale
                scaleY = seatScale
                clip = false
            },
        contentAlignment = Alignment.Center,
    ) {
        // 1. Core Avatar + Nameplate Column (fixed anchor, zero downward shift)
        Column(
            modifier = Modifier.graphicsLayer {
                alpha = seatAlpha
                clip = false
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .drawBehind {
                        if (isActing) {
                            val haloScale = haloScaleState?.value ?: 1f
                            val haloRadius = maxOf(1f, ((avatarSize + 28.dp).toPx() / 2f) * haloScale)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        timerColor.copy(alpha = 0.48f),
                                        Color.Transparent,
                                    ),
                                    center = center,
                                    radius = haloRadius,
                                ),
                                radius = haloRadius,
                                center = center,
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isActing) {
                    Canvas(modifier = Modifier.requiredSize(countdownSize)) {
                        drawArc(
                            color = Color(0x28FFFFFF),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = timerColor,
                            startAngle = -90f,
                            sweepAngle = 360f * (if (turnRemainingMs > 0) turnProgress else 1f),
                            useCenter = false,
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .then(
                            when {
                                isHero -> Modifier.clickable { onTapHero() }
                                canManage || statsEnabled -> Modifier.clickable { onTapOpponent() }
                                else -> Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PokerAvatarBadge(
                        avatarId = seat.avatarId,
                        displayName = seat.displayName,
                        fallbackText = seat.displayName.take(2).uppercase().ifBlank { "P${seat.seat + 1}" },
                        size = avatarSize,
                        borderColor = borderColor,
                        borderWidth = if (isActing) 0.dp else 2.dp,
                        bgFallback = if (seat.status == SeatStatus.FOLDED) Color(0x88181818) else PokerColors.SurfaceElevated,
                        initialColor = if (seat.status == SeatStatus.FOLDED) PokerColors.TextMuted else PokerColors.TextPrimary,
                        modifier = Modifier.alpha(if (seat.status == SeatStatus.FOLDED) 0.48f else 1f),
                    )

                    if (isDealer) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .offset(x = 9.dp)
                                .size(dealerSize)
                                .clip(CircleShape)
                                .background(Color(0xFFFAF8F2))
                                .border(1.5.dp, PokerColors.Gold, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "D",
                                color = Color(0xFF1A1304),
                                style = TextStyle(
                                    fontSize = if (compact) 9.sp else 10.sp,
                                    lineHeight = if (compact) 9.sp else 10.sp,
                                    fontWeight = FontWeight.Black,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                maxLines = 1,
                            )
                        }
                    }

                    val blindLabel = when {
                        seat.isStraddling -> "STR"
                        isSmallBlind -> "SB"
                        isBigBlind -> "BB"
                        else -> null
                    }
                    if (blindLabel != null) {
                        val blindBg = when {
                            seat.isStraddling -> Color(0xFF7C3AED) // Royal purple live straddle badge
                            isSmallBlind -> Color(0xFF1D6FA5)
                            else -> Color(0xFFD97706)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = (-10).dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(blindBg)
                                .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 4.dp, vertical = 1.5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = blindLabel,
                                color = Color.White,
                                style = TextStyle(
                                    fontSize = if (compact) 8.sp else 9.sp,
                                    lineHeight = if (compact) 8.sp else 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Nameplate & Stack (aligned outward on side seats so they never intrude into center boards)
            val nameplateOffsetX = when {
                isLeftSide -> (-4).dp
                isRightSide -> 4.dp
                else -> 0.dp
            }
            Column(
                modifier = Modifier
                    .wrapContentWidth(unbounded = true)
                    .widthIn(min = if (compact) 58.dp else 66.dp, max = if (compact) 76.dp else 86.dp)
                    .offset(x = nameplateOffsetX, y = (-4).dp)
                    .then(
                        if (isActing) {
                            Modifier.shadow(elevation = 6.dp, shape = RoundedCornerShape(8.dp), ambientColor = timerColor, spotColor = timerColor)
                        } else {
                            Modifier
                        },
                    )
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isActing) Color(0xF00A1813) else Color(0xE60A1813))
                    .then(
                        if (isActing) {
                            Modifier.background(timerColor.copy(alpha = 0.14f))
                        } else {
                            Modifier
                        },
                    )
                    .border(
                        width = if (isActing) 1.5.dp else 1.dp,
                        color = when {
                            wonAmount > 0L -> PokerColors.Gold
                            isActing -> timerColor
                            else -> Color(0x33FFFFFF)
                        },
                        shape = RoundedCornerShape(8.dp),
                    )
                    .then(
                        when {
                            isHero -> Modifier.clickable { onTapHero() }
                            canManage || statsEnabled -> Modifier.clickable { onTapOpponent() }
                            else -> Modifier
                        },
                    )
                    .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 2.dp else 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                val tightStyle = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                Text(
                    text = seat.displayName.ifBlank { "Seat ${seat.seat + 1}" },
                    color = PokerColors.TextPrimary,
                    fontSize = if (compact) 10.sp else 11.5.sp,
                    lineHeight = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    style = tightStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatChipAmount(seat.stack, bigBlind, displayPrefs.displayInBigBlinds),
                    color = if (wonAmount > 0L) PokerColors.SignalGood else PokerColors.Gold,
                    fontSize = if (compact) 10.sp else 12.sp,
                    lineHeight = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = tightStyle,
                    maxLines = 1,
                )
                if (bountyChips > 0L) {
                    Text(
                        text = "🎯 ${com.example.clubpoker.data.formatCompactNumber(bountyChips)}",
                        color = Color(0xFFFFD166),
                        fontSize = if (compact) 8.5.sp else 9.5.sp,
                        lineHeight = if (compact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = tightStyle,
                        maxLines = 1,
                    )
                }
            }

            if (statsEnabled && !isHero && hudPlayer != null) {
                val noteDot = com.example.clubpoker.ui.stats.playerNoteTagColor(hudPlayer.note?.colorTag)
                val showStatsPill = displayPrefs.showTableHud &&
                    hudAllowed &&
                    !hudPlayer.statsSuppressed &&
                    (hudPlayer.handsDealt ?: 0L) >= 5L &&
                    hudPlayer.vpip != null
                if (showStatsPill) {
                    val archKey = if (isProHud) hudPlayer.archetype?.key?.takeIf { it != "unknown" } else null
                    val archTint = archKey?.let { com.example.clubpoker.ui.stats.archetypeAccentColor(it) }
                    val dotTint = noteDot ?: archTint
                    val hudLabel = if (isProHud && hudPlayer.pfr != null) {
                        "${hudPlayer.vpip.toInt()}/${hudPlayer.pfr.toInt()}"
                    } else {
                        "${hudPlayer.vpip.toInt()}%"
                    }
                    Row(
                        modifier = Modifier
                            .offset(y = (-2).dp)
                            .testTag("table_hud_seat_${seat.seat}")
                            .wrapContentWidth(unbounded = true)
                            .clip(RoundedCornerShape(999.dp))
                            .background(archTint?.copy(alpha = 0.22f) ?: Color(0xD90A1813))
                            .border(
                                0.8.dp,
                                archTint?.copy(alpha = 0.65f) ?: Color(0x44FFFFFF),
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { onTapOpponent() }
                            .padding(horizontal = 5.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (dotTint != null) {
                            Box(
                                modifier = Modifier
                                    .size(if (compact) 5.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(dotTint),
                            )
                        }
                        Text(
                            text = hudLabel,
                            color = PokerColors.TextPrimary,
                            fontSize = if (compact) 8.sp else 9.sp,
                            lineHeight = if (compact) 9.sp else 10.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else if (noteDot != null) {
                    Box(
                        modifier = Modifier
                            .offset(y = (-2).dp)
                            .size(if (compact) 7.dp else 8.dp)
                            .clip(CircleShape)
                            .background(noteDot)
                            .border(0.8.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            .clickable { onTapOpponent() },
                    )
                }
            }

            val hasStatusTag = seat.status in listOf(
                SeatStatus.FOLDED,
                SeatStatus.ALL_IN,
                SeatStatus.SITTING_OUT,
                SeatStatus.DISCONNECTED,
            )
            val seatTbBadge = if (isHero && !isActing && wonAmount == 0L) formatSeatTimebankChipBadge(seat.timebankChips) else null
            if (wonAmount > 0L || hasStatusTag || seatTbBadge != null) {
                Row(
                    modifier = Modifier
                        .offset(y = (-2).dp)
                        .wrapContentWidth(unbounded = true),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (wonAmount > 0L) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PokerColors.EmeraldAction)
                                .border(1.dp, PokerColors.Gold, RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                text = "+${formatChipAmount(wonAmount, bigBlind, displayPrefs.displayInBigBlinds)}",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else if (hasStatusTag) {
                        SeatStatusTag(seat = seat, topPad = false)
                    }
                    if (seatTbBadge != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xD92B1D05))
                                .border(0.8.dp, PokerColors.Gold.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = seatTbBadge,
                                color = PokerColors.Gold,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        // 3. Floating Overhead Pill (Reactions, RIT vote, & Live All-In Equity)
        val floatingPill: (@Composable () -> Unit)? = when {
            reactionText != null -> ({
                val sticker = PresetReaction.fromLabel(reactionText)?.takeIf { it.isAnimatedSticker }
                when {
                    sticker != null -> SeatAnimatedStickerPill(sticker = sticker)
                    isEmojiOnlyText(reactionText) -> {
                        Text(
                            text = reactionText,
                            fontSize = 34.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(unbounded = true),
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .wrapContentWidth(unbounded = true)
                                .widthIn(max = 190.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xE60B1612))
                                .border(0.75.dp, Color(0x33FFFFFF), RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                reactionText,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            })
            ritChoice != null -> ({
                RitChoiceSeatPill(choice = ritChoice)
            })
            seat.equityBps != null -> ({
                SeatEquityPill(equityBps = seat.equityBps)
            })
            else -> null
        }

        // 2. Opponent hole cards (and voluntarily shown hero cards) rendered ON TOP of avatar, clamped within arena bounds
        val cardsToShow = if (isHero) heroShownCards else seat.holeCards
        val hasShownHeroCards = isHero && heroShownCards.isNotEmpty()
        val hasOpponentCards = (!isHero && (seat.holeCards.isNotEmpty() || (seat.status != SeatStatus.FOLDED && seat.holeCardCount > 0))) || hasShownHeroCards
        val hasRevealedOpponentCards = (!isHero && seat.holeCards.isNotEmpty()) || hasShownHeroCards
        val visibleCardCount = if (hasRevealedOpponentCards) cardsToShow.size else seat.holeCardCount.coerceIn(0, 5)
        val cardLayout = computeOpponentCardOverlayLayout(
            seatCenterX = seatCenterX,
            seatTopY = seatTopY,
            arenaWidth = arenaWidth,
            cardCount = visibleCardCount,
            isRevealed = hasRevealedOpponentCards,
            hasOpponentCards = hasOpponentCards,
            compact = compact,
            hasFloatingPill = floatingPill != null,
        )
        if (hasOpponentCards) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = cardLayout.cardsOffsetX.dp, y = cardLayout.cardsOffsetY.dp)
                    .wrapContentWidth(unbounded = true)
                    .graphicsLayer {
                        alpha = if (hasRevealedOpponentCards) 1f else seatAlpha
                        clip = false
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
                horizontalArrangement = Arrangement.spacedBy(cardLayout.cardSpacing.dp),
            ) {
                if (hasRevealedOpponentCards) {
                    val hasWinHighlight = wonAmount > 0L && winningCards.isNotEmpty()
                    cardsToShow.forEach { c ->
                        val inCombo = hasWinHighlight && c.raw in winningCards
                        val comboDimmed = hasWinHighlight && !inCombo
                        Box(
                            modifier = Modifier
                                .offset(y = if (inCombo) (-4).dp else 0.dp)
                                .alpha(if (comboDimmed) 0.45f else 1f)
                                .then(
                                    if (inCombo) {
                                        Modifier.border(2.dp, PokerColors.Gold, RoundedCornerShape(7.dp))
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            PlayingCardView(
                                card = c,
                                width = cardLayout.cardWidth.dp,
                                height = cardLayout.cardHeight.dp,
                                fourColorDeck = displayPrefs.fourColorDeck,
                            )
                        }
                    }
                } else {
                    val count = seat.holeCardCount.coerceIn(0, 5)
                    val fanAngles = when {
                        count >= 5 -> listOf(-12f, -6f, 0f, 6f, 12f)
                        count > 2 -> listOf(-9f, -3f, 3f, 9f)
                        else -> listOf(0f, 0f)
                    }
                    val fanArchY = when {
                        count >= 5 -> listOf(2f, 0.5f, 0f, 0.5f, 2f)
                        count > 2 -> listOf(1f, 0f, 0f, 1f)
                        else -> listOf(0f, 0f)
                    }
                    repeat(count) { idx ->
                        Box(
                            modifier = Modifier
                                .offset(y = (fanArchY.getOrElse(idx) { 0f }).dp)
                                .graphicsLayer {
                                    rotationZ = fanAngles.getOrElse(idx) { 0f }
                                },
                        ) {
                            PlayingCardView(
                                card = null,
                                width = cardLayout.cardWidth.dp,
                                height = cardLayout.cardHeight.dp,
                            )
                        }
                    }
                }
            }
        }

        if (floatingPill != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = cardLayout.pillOffsetX.dp, y = cardLayout.pillOffsetY.dp)
                    .graphicsLayer {
                        alpha = if (hasRevealedOpponentCards) 1f else seatAlpha
                        clip = false
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
                contentAlignment = Alignment.Center,
            ) {
                floatingPill()
            }
        }
    }
}

internal data class OpponentCardOverlayLayout(
    val cardWidth: Float,
    val cardHeight: Float,
    val cardSpacing: Float,
    val cardsOffsetX: Float,
    val cardsOffsetY: Float,
    val pillOffsetX: Float,
    val pillOffsetY: Float,
)

internal fun computeOpponentCardOverlayLayout(
    seatCenterX: Float,
    seatTopY: Float,
    arenaWidth: Float,
    cardCount: Int,
    isRevealed: Boolean,
    hasOpponentCards: Boolean,
    compact: Boolean,
    hasFloatingPill: Boolean,
): OpponentCardOverlayLayout {
    val clampedCount = cardCount.coerceIn(0, 5)
    val isFiveCard = clampedCount >= 5
    val isMultiCard = clampedCount > 2
    val cardSpacing: Float
    val cardWidth: Float
    val cardHeight: Float
    if (isRevealed) {
        if (isFiveCard) {
            cardSpacing = if (compact) -9f else -10f
            cardWidth = if (compact) 24f else 28f
            cardHeight = if (compact) 34f else 40f
        } else if (isMultiCard) {
            cardSpacing = if (compact) -7f else -8f
            cardWidth = if (compact) 26f else 30f
            cardHeight = if (compact) 37f else 42f
        } else {
            cardSpacing = if (compact) 2f else 3f
            cardWidth = if (compact) 36f else 44f
            cardHeight = if (compact) 50f else 62f
        }
    } else if (isFiveCard) {
        cardSpacing = if (compact) -11f else -12f
        cardWidth = if (compact) 17f else 19f
        cardHeight = if (compact) 24f else 27f
    } else if (isMultiCard) {
        cardSpacing = if (compact) -10f else -11f
        cardWidth = if (compact) 18f else 20f
        cardHeight = if (compact) 25f else 28f
    } else {
        cardSpacing = 2f
        cardWidth = if (compact) 22f else 26f
        cardHeight = if (compact) 30f else 36f
    }

    val safeMargin = 6f
    val rowWidth = if (clampedCount > 0) clampedCount * cardWidth + (clampedCount - 1) * cardSpacing else 0f
    val clampedCardsCenterX = if (hasOpponentCards && rowWidth > 0f && arenaWidth > safeMargin * 2f) {
        val halfRow = rowWidth / 2f
        val minCenter = safeMargin + halfRow
        val maxCenter = maxOf(minCenter, arenaWidth - safeMargin - halfRow)
        seatCenterX.coerceIn(minCenter, maxCenter)
    } else {
        seatCenterX
    }
    val cardsOffsetX = clampedCardsCenterX - seatCenterX

    val desiredCardsOffsetY = if (isRevealed) {
        if (compact) -28f else -34f
    } else {
        if (compact) -18f else -22f
    }
    val minCardsTop = if (hasFloatingPill) 22f else 4f
    val cardsOffsetY = maxOf(desiredCardsOffsetY, minCardsTop - seatTopY)

    val pillHalfWidth = 28f
    val desiredPillCenterX = if (hasOpponentCards) clampedCardsCenterX else seatCenterX
    val clampedPillCenterX = if (arenaWidth > (safeMargin + pillHalfWidth) * 2f) {
        val minPillX = safeMargin + pillHalfWidth
        val maxPillX = arenaWidth - safeMargin - pillHalfWidth
        desiredPillCenterX.coerceIn(minPillX, maxPillX)
    } else {
        desiredPillCenterX
    }
    val pillOffsetX = clampedPillCenterX - seatCenterX
    val desiredPillOffsetY = if (hasOpponentCards) cardsOffsetY - 20f else -18f
    val pillOffsetY = maxOf(desiredPillOffsetY, 2f - seatTopY)

    return OpponentCardOverlayLayout(
        cardWidth = cardWidth,
        cardHeight = cardHeight,
        cardSpacing = cardSpacing,
        cardsOffsetX = cardsOffsetX,
        cardsOffsetY = cardsOffsetY,
        pillOffsetX = pillOffsetX,
        pillOffsetY = pillOffsetY,
    )
}

internal fun unwrapShortestAngle(current: Float, target: Float): Float {
    val twoPi = (2.0 * PI).toFloat()
    val piF = PI.toFloat()
    var delta = (target - current) % twoPi
    if (delta > piF) delta -= twoPi
    if (delta <= -piF) delta += twoPi
    return current + delta
}

internal fun actingSeatAlpha(
    isActing: Boolean,
    isHero: Boolean,
    isFolded: Boolean,
    hasActiveActor: Boolean,
    wonAmount: Long,
): Float = if (isActing || isHero || wonAmount > 0L || !hasActiveActor || isFolded) 1f else 0.80f

private val SHORT_KICKER_RANK_REGEX = Regex("^([AKQJ2-9]|10)(,\\s*([AKQJ2-9]|10))?$")

private fun splitHandRankDisplay(desc: String): Pair<String, String?> {
    val sep = when {
        " • " in desc -> " • "
        " · " in desc -> " · "
        else -> return desc to null
    }
    val idx = desc.indexOf(sep)
    val headline = desc.substring(0, idx).trim()
    val rawDetail = desc.substring(idx + sep.length).trim()
    if (headline.isEmpty()) return desc to null
    if (rawDetail.isEmpty()) return headline to null
    val detail = if (SHORT_KICKER_RANK_REGEX.matches(rawDetail)) {
        "$rawDetail Kicker"
    } else {
        rawDetail
    }
    return headline to detail
}

@Composable
private fun ShowdownResultCard(
    handId: Long,
    awards: List<com.example.clubpoker.proto.BoardPotAward>,
    seats: List<SeatView>,
    boardA: List<com.example.clubpoker.proto.PokerCard>,
    boardB: List<com.example.clubpoker.proto.PokerCard>,
    variant: com.example.clubpoker.proto.GameVariant,
    isDoubleBoard: Boolean,
    bigBlind: Long,
    displayInBigBlinds: Boolean,
    fallbackBanner: String?,
    heroSeatIndex: Int? = null,
) {
    fun winnerNames(seatIndices: List<Int>): String = seatIndices.joinToString(", ") { idx ->
        val raw = seats.firstOrNull { it.seat == idx }?.displayName?.trim().orEmpty()
        if (raw.isEmpty()) "Seat ${idx + 1}" else raw.substringBefore(' ')
    }

    @Composable
    fun HandRankBanner(
        runTag: String?,
        award: com.example.clubpoker.proto.BoardPotAward,
        compact: Boolean,
    ) {
        val names = winnerNames(award.winnerSeats)
        val amt = formatChipAmount(award.amountEach, bigBlind, displayInBigBlinds)
        val targetBoard = if (award.boardIndex == 1) boardB else boardA
        val winnerHoleCards = award.winnerSeats.firstOrNull()
            ?.let { idx -> seats.firstOrNull { it.seat == idx }?.holeCards }
            ?.filter { it.raw in 0..51 }
            .orEmpty()
        val evaluatedDesc = remember(winnerHoleCards, targetBoard, variant) {
            if (winnerHoleCards.size >= 2 && targetBoard.size >= 3) {
                PokerHandEvaluator.evaluateLabel(
                    holeCards = winnerHoleCards,
                    boardA = targetBoard,
                    variant = variant,
                )
            } else {
                null
            }
        }
        val desc = evaluatedDesc?.takeIf { it.isNotBlank() } ?: award.handDescription.trim()
        val isHeroWin = heroSeatIndex != null && heroSeatIndex in award.winnerSeats
        val bodyShape = RoundedCornerShape(18.dp)
        val eyebrowShape = RoundedCornerShape(999.dp)
        val obsidianBrush = Brush.verticalGradient(listOf(Color(0xF50D1915), Color(0xF7060E0B)))
        val eyebrowBrush = Brush.verticalGradient(listOf(Color(0xFF13261F), Color(0xFF0C1A15)))

        if (desc.isEmpty()) {
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = if (isHeroWin) 10.dp else 4.dp,
                        shape = eyebrowShape,
                        ambientColor = if (isHeroWin) PokerColors.Gold else Color.Black,
                        spotColor = if (isHeroWin) PokerColors.Gold else Color.Black,
                    )
                    .clip(eyebrowShape)
                    .background(obsidianBrush)
                    .border(
                        width = if (isHeroWin) 1.5.dp else 1.25.dp,
                        color = PokerColors.Gold.copy(alpha = if (isHeroWin) 0.92f else 0.65f),
                        shape = eyebrowShape,
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (runTag != null) {
                        Text(
                            text = runTag,
                            color = Color(0xFFF5D784),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = names,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "+$amt",
                        color = Color(0xFFF5D784),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }
        } else {
            val (headline, detail) = remember(desc) { splitHandRankDisplay(desc) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Calm eyebrow capsule: winner + amount stays legible without competing with the hand rank
                Box(
                    modifier = Modifier
                        .zIndex(1f)
                        .shadow(4.dp, eyebrowShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(eyebrowShape)
                        .background(eyebrowBrush)
                        .border(1.dp, PokerColors.Gold.copy(alpha = 0.50f), eyebrowShape)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (runTag != null) {
                            Text(
                                text = runTag,
                                color = Color(0xFFF5D784),
                                fontSize = if (compact) 9.5.sp else 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = names,
                            color = Color(0xFFDCE8E2),
                            fontSize = if (compact) 9.5.sp else 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "·",
                            color = Color(0xFF7E9A8E),
                            fontSize = if (compact) 9.5.sp else 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "+$amt",
                            color = Color(0xFF7EE2A8),
                            fontSize = if (compact) 9.5.sp else 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                }
                // Hero main pill: unmistakable hand rank headline + optional detail/kicker
                Column(
                    modifier = Modifier
                        .offset(y = (-8).dp)
                        .widthIn(min = if (compact) 150.dp else 170.dp, max = if (compact) 295.dp else 310.dp)
                        .shadow(
                            elevation = if (isHeroWin) 12.dp else 6.dp,
                            shape = bodyShape,
                            ambientColor = if (isHeroWin) PokerColors.Gold else Color.Black,
                            spotColor = if (isHeroWin) PokerColors.Gold else Color.Black,
                        )
                        .clip(bodyShape)
                        .background(obsidianBrush)
                        .border(
                            width = if (isHeroWin) 1.5.dp else 1.25.dp,
                            color = PokerColors.Gold.copy(alpha = if (isHeroWin) 0.92f else 0.65f),
                            shape = bodyShape,
                        )
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = if (compact) 11.dp else 13.dp,
                            bottom = if (compact) 6.dp else 8.dp,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = headline,
                        color = Color.White,
                        fontSize = if (compact) 13.5.sp else 16.sp,
                        lineHeight = if (compact) 16.sp else 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    if (detail != null) {
                        Text(
                            text = detail,
                            color = Color(0xFFF5D784),
                            fontSize = if (compact) 10.5.sp else 12.sp,
                            lineHeight = if (compact) 13.sp else 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    val board0 = awards.firstOrNull { it.boardIndex == 0 }
    val board1 = awards.firstOrNull { it.boardIndex == 1 }
    when {
        board0 != null && board1 != null -> {
            Column(
                modifier = Modifier.testTag("table_showdown_result_card"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                HandRankBanner(runTag = "R1", award = board0, compact = true)
                HandRankBanner(runTag = "R2", award = board1, compact = true)
            }
        }
        awards.isNotEmpty() -> {
            Box(modifier = Modifier.testTag("table_showdown_result_card")) {
                HandRankBanner(runTag = null, award = awards.first(), compact = false)
            }
        }
        !fallbackBanner.isNullOrBlank() -> {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xA6000000))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = fallbackBanner,
                    color = Color(0xFFE6F4EE),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RitChoiceSeatPill(choice: com.example.clubpoker.proto.RitChoiceKind) {
    val (label, bg, border, fg) = when (choice) {
        com.example.clubpoker.proto.RitChoiceKind.TWICE -> Quadruple("2x", Color(0xEB1B7F4C), PokerColors.Gold, Color.White)
        com.example.clubpoker.proto.RitChoiceKind.ONCE -> Quadruple("1x", Color(0xEB8A5A12), PokerColors.GoldSoft, Color.White)
        com.example.clubpoker.proto.RitChoiceKind.PENDING -> Quadruple("...", Color(0xB8000000), Color(0x59FFFFFF), PokerColors.TextMuted)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun SeatEquityPill(equityBps: Int) {
    val targetPct = ((equityBps + 50) / 100).coerceIn(0, 100)
    val animatedPct by animateIntAsState(
        targetValue = targetPct,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "seatEquityPct",
    )
    val (bgColor, textColor, borderColor) = when {
        targetPct == 100 -> Triple(Color(0xFF1B7A43), Color.White, PokerColors.Gold)
        targetPct >= 60 -> Triple(Color(0xE6145832), Color(0xFFD9FFE8), Color(0xFF34D399))
        targetPct >= 40 -> Triple(Color(0xE63A2D0B), PokerColors.Gold, PokerColors.GoldSoft)
        targetPct > 0 -> Triple(Color(0xE67F2323), Color(0xFFFFD8D8), Color(0xFFE05246))
        else -> Triple(Color(0xD9222C29), Color(0xFF9FB0AA), Color(0x55FFFFFF))
    }
    Box(
        modifier = Modifier
            .wrapContentWidth(unbounded = true)
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .border(if (targetPct == 100) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = "$animatedPct%",
            color = textColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun PokerBetChipPill(
    amount: Long,
    bigBlind: Long,
    displayInBigBlinds: Boolean = false,
) {
    val chipColor = pokerBetChipColor(amount, bigBlind)
    val stacked = amount >= bigBlind * 4

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xD9071310))
            .border(1.dp, PokerColors.Gold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
            .padding(start = 4.dp, end = 7.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(modifier = Modifier.size(width = if (stacked) 18.dp else 15.dp, height = 15.dp)) {
            val r = size.height / 2f
            val chipRadius = (r - 0.5.dp.toPx()).coerceAtLeast(1f)
            if (stacked) {
                drawCasinoChipDisc(center = Offset(r, r), radius = chipRadius, chipColor = chipColor)
                drawCasinoChipDisc(center = Offset(r + 3.dp.toPx(), r), radius = chipRadius, chipColor = chipColor)
            } else {
                drawCasinoChipDisc(center = Offset(r, r), radius = chipRadius, chipColor = chipColor)
            }
        }
        Text(
            text = formatChipAmount(amount, bigBlind, displayInBigBlinds),
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun SeatStatusTag(seat: SeatView, topPad: Boolean = false) {
    if (seat.status in listOf(SeatStatus.FOLDED, SeatStatus.ALL_IN, SeatStatus.SITTING_OUT, SeatStatus.DISCONNECTED)) {
        val (tag, bgColor, borderColor, textColor) = when (seat.status) {
            SeatStatus.ALL_IN -> Quad("ALL-IN", Color(0xFFB91C1C), Color(0xFFFCA5A5), Color.White)
            SeatStatus.DISCONNECTED -> Quad("OFFLINE", Color(0xFF9A3412), Color(0xFFFDBA74), Color.White)
            SeatStatus.SITTING_OUT -> Quad("SIT OUT", Color(0xFF1E293B), Color(0xFF94A3B8), Color(0xFFE2E8F0))
            SeatStatus.FOLDED -> Quad("FOLD", Color(0xFF27272A), Color(0xFF71717A), Color(0xFFD4D4D8))
            else -> return
        }
        Box(
            modifier = Modifier
                .padding(top = if (topPad) 2.dp else 0.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(bgColor)
                .border(0.75.dp, borderColor, RoundedCornerShape(999.dp))
                .padding(horizontal = 6.dp, vertical = 1.5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tag,
                color = textColor,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun HeroZone(
    state: TableUiState,
    displayPrefs: GameplayDisplayPrefs,
    feedback: PokerFeedbackEngine,
    onRit: (Boolean) -> Unit,
    onShowCards: (ShowMask, Int) -> Unit,
    onRabbitHunt: () -> Unit,
    onFoldByMuck: () -> Unit,
    onFoldByMuckKinematics: ((FoldGestureKinematics) -> Unit)? = null,
    onToggleSitOut: (Boolean) -> Unit = {},
    onOpenTopUp: () -> Unit,
) {
    val hero = state.heroSeat ?: return
    val isRitEligible = state.ritEligibleSeats.isEmpty() || hero.seat in state.ritEligibleSeats
    val hasCardsInHand = hero.holeCards.isNotEmpty() || hero.holeCardCount > 0

    val heroAlreadyShown = hero.seat in state.showdownRevealedSeats
    val showMuckPending = computeShowMuckPending(state, hero)
    val alreadyShownMask = computeShowMuckRevealedMask(state)
    var selectedShowMask by remember(state.handId) { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(showMuckPending) {
        if (!showMuckPending) selectedShowMask = 0
    }
    val heroMucked = state.street == Street.SHOWDOWN &&
        state.showMuckDecidedHandId == state.handId &&
        state.showMuckChoice == ShowMask.MUCK
    val showRebuyCta = computeShowCashRebuyCta(
        inTournamentMode = state.inTournamentMode,
        isQuickSeat = state.isQuickSeat,
        heroStack = hero.stack,
        heroStatus = hero.status,
        isHeroTurn = state.isHeroTurn,
        isPaused = state.isPaused,
        tableTerminated = state.tableTerminated,
        street = state.street,
        heroHasHoleCards = hasCardsInHand,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
    ) {
        if (hero.status == SeatStatus.SITTING_OUT && !showRebuyCta && !state.tableTerminated) {
            Button(
                onClick = { onToggleSitOut(false) },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.Gold,
                    contentColor = Color(0xFF1A1304),
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp),
            ) {
                Text("I'm Back", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
        if (state.ritOffered && isRitEligible) {
            val ritSecs = formatCountdownSeconds(state.ritRemainingMs)
            val ritProgress = (state.ritRemainingMs.toFloat() / 8000f).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCC0A1C15))
                    .border(1.dp, PokerColors.GoldSoft, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (ritSecs > 0) "Run It Twice? • ${ritSecs}s" else "Run It Twice?",
                    color = PokerColors.Gold,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (state.ritRemainingMs > 0) {
                    LinearProgressIndicator(
                        progress = { ritProgress },
                        color = PokerColors.Gold,
                        trackColor = Color(0x33FFFFFF),
                        modifier = Modifier
                            .width(148.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onRit(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("rit_accept_btn"),
                    ) { Text("YES", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    OutlinedButton(
                        onClick = { onRit(false) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(30.dp),
                    ) { Text("Once", fontSize = 12.sp, maxLines = 1) }
                }
            }
        }
        if (state.rabbitHuntAvailable) {
            val postSecs = formatCountdownSeconds(state.postHandRemainingMs)
            OutlinedButton(
                onClick = onRabbitHunt,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp),
            ) {
                Text(if (postSecs > 0) "Rabbit Hunt • ${postSecs}s" else "Rabbit Hunt Peek", fontSize = 12.sp)
            }
        }
        if (showMuckPending) {
            val postSecs = formatCountdownSeconds(state.postHandRemainingMs)
            val cardCount = if (hero.holeCards.isNotEmpty()) hero.holeCards.size else hero.holeCardCount
            ShowMuckPickerBar(
                postSecs = postSecs,
                cardCount = cardCount.coerceIn(2, 5),
                selectedShowMask = selectedShowMask,
                alreadyShownMask = alreadyShownMask,
                onShowCards = { mask, customMask ->
                    onShowCards(mask, customMask)
                    selectedShowMask = 0
                },
            )
        }

        if (hero.holeCards.isNotEmpty()) {
            val heroWinningCards = if (hero.seat in state.winningSeatIndices && state.winningCardsAll.isNotEmpty()) {
                state.winningCardsAll
            } else {
                emptySet()
            }
            val (hideCards, forcedRevealed) = resolveHeroShowdownCardVisibility(
                hideByDefaultPref = if (
                    state.street == Street.SHOWDOWN ||
                    (state.isAllInRunout && hero.status != SeatStatus.FOLDED)
                ) {
                    false
                } else {
                    displayPrefs.hideHoleCardsByDefault
                },
                heroAlreadyShown = heroAlreadyShown,
                showMuckChoice = state.showMuckChoice,
                decidedThisHand = state.street == Street.SHOWDOWN && state.showMuckDecidedHandId == state.handId,
                hasWinningCombo = heroWinningCards.isNotEmpty(),
                showMuckCustomMask = state.showMuckCustomMask,
                userHideHoleCardsPref = displayPrefs.hideHoleCardsByDefault,
                isRabbitHuntRevealed = state.rabbitHuntCards.isNotEmpty(),
            )
            val canDragToFold = computeCanDragToFold(
                isHeroTurn = state.isHeroTurn,
                heroStatus = hero.status,
                pendingAction = state.pendingActionMsgId != null,
            )
            val handStrengthLabel = remember(
                displayPrefs.showHandStrength,
                hero.holeCards,
                hero.status,
                heroMucked,
                state.boardA,
                state.boardB,
                state.variant,
            ) {
                if (displayPrefs.showHandStrength && hero.holeCards.isNotEmpty() && hero.status != SeatStatus.FOLDED && !heroMucked) {
                    PokerHandEvaluator.evaluateLabel(
                        holeCards = hero.holeCards,
                        boardA = state.boardA,
                        boardB = state.boardB,
                        variant = state.variant,
                    )
                } else {
                    null
                }
            }
            val isPlo = hero.holeCards.size > 2
            val isPlo5 = hero.holeCards.size >= 5
            PeekableHoleCardTray(
                cards = hero.holeCards,
                handId = state.handId,
                hideByDefault = hideCards,
                dimmed = heroMucked,
                fourColorDeck = displayPrefs.fourColorDeck,
                hapticsEnabled = displayPrefs.hapticsEnabled,
                soundEnabled = displayPrefs.soundEffectsEnabled,
                feedback = feedback,
                canDragToFold = canDragToFold,
                onFoldByMuck = onFoldByMuck,
                onFoldByMuckKinematics = onFoldByMuckKinematics,
                highlightedCards = heroWinningCards,
                forcedRevealedIndices = forcedRevealed,
                selectableForShow = showMuckPending,
                selectedShowMask = selectedShowMask,
                alreadyShownMask = alreadyShownMask,
                onToggleShowCardIndex = { idx ->
                    selectedShowMask = selectedShowMask xor (1 shl idx)
                },
                cardWidth = if (isPlo5) 40.dp else if (isPlo) 44.dp else 60.dp,
                cardHeight = if (isPlo5) 56.dp else if (isPlo) 62.dp else 86.dp,
                cardSpacing = if (isPlo5) 2.dp else if (isPlo) 3.dp else (-10).dp,
                handStrengthLabel = handStrengthLabel,
            )
        }
    }
}

@Composable
private fun IdleActionDockFooter(state: TableUiState) {
    val actingPlayerName = state.actingSeat?.let { seatIdx ->
        state.seats.firstOrNull { it.seat == seatIdx }?.displayName?.ifBlank { "Seat ${seatIdx + 1}" }
    }
    val postSecs = formatCountdownSeconds(state.postHandRemainingMs)
    val statusText = when {
        state.tableTerminated -> "Table closed"
        state.isPaused -> "Table paused"
        state.heroSeat == null -> "Tap any '+ Sit' seat to join the table"
        actingPlayerName != null -> "Waiting for $actingPlayerName to act..."
        state.street == Street.SHOWDOWN && postSecs > 0 -> "Next hand in ${postSecs}s"
        state.street == Street.SHOWDOWN -> "Hand complete • Next hand dealing shortly"
        state.seatedCount < 2 -> "Waiting for another player to sit..."
        else -> "Waiting for next hand..."
    }
    val showPulse = actingPlayerName != null && !state.isPaused && !state.tableTerminated

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0x990B1C16))
                .border(1.dp, PokerColors.SurfaceElevated, RoundedCornerShape(999.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showPulse) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(PokerColors.Gold),
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = PokerColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun computeCanFold(
    isHeroTurn: Boolean,
    heroStatus: SeatStatus?,
    pendingAction: Boolean,
): Boolean = isHeroTurn &&
    !pendingAction &&
    heroStatus != null &&
    heroStatus != SeatStatus.FOLDED &&
    heroStatus != SeatStatus.ALL_IN &&
    heroStatus != SeatStatus.EMPTY

internal fun computeCanRaise(
    maxTotal: Long,
    currentBet: Long,
    heroSeat: Int,
    seats: List<SeatView>,
): Boolean {
    if (maxTotal <= currentBet) return false
    return seats.any { s ->
        s.seat != heroSeat &&
            s.status != SeatStatus.EMPTY &&
            s.status != SeatStatus.FOLDED &&
            s.status != SeatStatus.SITTING_OUT &&
            s.status != SeatStatus.ALL_IN &&
            s.stack > 0L &&
            (s.holeCardCount > 0 || s.holeCards.isNotEmpty() || s.streetBet > 0L)
    }
}

@Composable
private fun OneHandedActionBar(
    state: TableUiState,
    displayPrefs: GameplayDisplayPrefs,
    onActivateTimebank: () -> Unit = {},
    onAction: (ActionKind, Long) -> Unit,
) {
    val hero = state.heroSeat ?: return
    val toCall = (state.currentBet - hero.streetBet).coerceAtLeast(0L)
    val maxStackTotal = hero.stack + hero.streetBet
    val maxTotal = computeMaxLegalStreetBet(
        variant = state.variant,
        currentBet = state.currentBet,
        playerStreetBet = hero.streetBet,
        heroStack = hero.stack,
        potTotal = state.potTotal,
    )
    val allowAllIn = maxTotal >= maxStackTotal
    val minRaise = state.minRaiseTo
        .coerceAtLeast(state.currentBet + state.bigBlind)
        .coerceAtMost(maxTotal)
    val canRaise = computeCanRaise(
        maxTotal = maxTotal,
        currentBet = state.currentBet,
        heroSeat = hero.seat,
        seats = state.seats,
    )
    val bbStep = state.bigBlind.coerceAtLeast(1L)

    var sliderValue by remember(state.handId, state.turnToken, minRaise, maxTotal) {
        mutableFloatStateOf(minRaise.toFloat())
    }
    val selectedRaise = sliderValue.roundToInt().toLong().coerceIn(minRaise, maxTotal)
    val presets = remember(
        state.variant,
        state.street,
        state.currentBet,
        state.potTotal,
        state.bigBlind,
        minRaise,
        maxTotal,
        allowAllIn,
        hero.streetBet,
    ) {
        computeBetSizingPresets(
            street = state.street,
            currentBet = state.currentBet,
            potTotal = state.potTotal,
            bigBlind = state.bigBlind,
            minRaise = minRaise,
            maxTotal = maxTotal,
            allowAllIn = allowAllIn,
            variant = state.variant,
            playerStreetBet = hero.streetBet,
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = PokerColors.SurfaceDark),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (state.isHeroTurn && state.turnRemainingMs > 0) {
                val secs = formatCountdownSeconds(state.turnRemainingMs)
                val tbMs = hero.timebankRemainingMs
                val tbSecs = formatCountdownSeconds(tbMs)
                val pillBg = when {
                    state.isDisconnectGrace -> Color(0xE692400E)
                    state.isTimebankActive -> Color(0xE678350F)
                    secs <= 3 -> Color(0xE67F1D1D)
                    secs <= 5 -> Color(0xE678350F)
                    else -> Color(0xE60B291E)
                }
                val pillBorder = when {
                    state.isTimebankActive -> Color(0xFFF59E0B)
                    state.isDisconnectGrace -> PokerColors.SignalFair
                    secs <= 3 -> PokerColors.CrimsonFold
                    secs <= 5 -> PokerColors.Gold
                    else -> PokerColors.EmeraldAction
                }
                val timerLabel = when {
                    state.isDisconnectGrace -> "RECONNECT • ${secs}s"
                    state.isTimebankActive -> "TIMEBANK • ${secs}s"
                    else -> "YOUR TURN • ${secs}s"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = timerLabel,
                            color = if (state.isTimebankActive) PokerColors.Gold else Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                    val tbChips = hero.timebankChips
                    if (!state.isDisconnectGrace && tbChips > 0) {
                        val tbLabel = formatTimebankActionChipLabel(
                            timebankChipMs = state.timebankChipMs,
                            timebankRemainingMs = tbMs,
                            timebankChips = tbChips,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xE62E2208))
                                .border(1.dp, PokerColors.Gold, RoundedCornerShape(999.dp))
                                .clickable(enabled = state.pendingActionMsgId == null) { onActivateTimebank() }
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = tbLabel,
                                color = PokerColors.Gold,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (canRaise) {
                // Context-Aware Quick Bet Sizing Pills (full-size crisp typography, never squished)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    presets.forEach { preset ->
                        val isSelected = selectedRaise == preset.amount
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .then(
                                    if (preset.label == "All-In") {
                                        Modifier.testTag("action_allin_preset")
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) PokerColors.Gold else Color(0xFF132D22))
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) PokerColors.Gold else PokerColors.SurfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { sliderValue = preset.amount.toFloat() }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = preset.label,
                                color = if (isSelected) Color(0xFF0A1611) else PokerColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (maxTotal > minRaise) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                sliderValue = (selectedRaise - bbStep).coerceIn(minRaise, maxTotal).toFloat()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text("−", color = PokerColors.Gold, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        }
                        Slider(
                            value = sliderValue.coerceIn(minRaise.toFloat(), maxTotal.toFloat()),
                            onValueChange = { sliderValue = it },
                            valueRange = minRaise.toFloat()..maxTotal.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = PokerColors.Gold,
                                activeTrackColor = PokerColors.Gold,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                sliderValue = (selectedRaise + bbStep).coerceIn(minRaise, maxTotal).toFloat()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text("+", color = PokerColors.Gold, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        }
                    }
                }
            }

            // Primary 3-Button Row (Fold is always allowed on Hero's turn, even when Check is available)
            val canFold = computeCanFold(
                isHeroTurn = state.isHeroTurn,
                heroStatus = hero.status,
                pendingAction = state.pendingActionMsgId != null,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onAction(ActionKind.FOLD, 0L) },
                    enabled = canFold,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.CrimsonFold,
                        disabledContainerColor = PokerColors.SurfaceElevated,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("action_fold"),
                ) {
                    Text(
                        text = "Fold",
                        color = if (canFold) Color.White else PokerColors.TextMuted.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = {
                        if (toCall == 0L) {
                            onAction(ActionKind.CHECK, 0L)
                        } else {
                            onAction(ActionKind.CALL, toCall.coerceAtMost(hero.stack))
                        }
                    },
                    enabled = state.pendingActionMsgId == null,
                    colors = ButtonDefaults.buttonColors(containerColor = PokerColors.CallSlate),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("action_check_call"),
                ) {
                    Text(
                        text = if (toCall == 0L) "Check" else "Call ${toCall.coerceAtMost(hero.stack)}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (canRaise) {
                    val isAllIn = selectedRaise >= maxStackTotal
                    val actionKind = when {
                        isAllIn -> ActionKind.ALL_IN
                        state.currentBet == 0L -> ActionKind.BET
                        else -> ActionKind.RAISE_TO
                    }
                    val actionLabel = when {
                        isAllIn -> "All-In $maxStackTotal"
                        state.currentBet == 0L -> "Bet $selectedRaise"
                        else -> "Raise $selectedRaise"
                    }
                    Button(
                        onClick = { onAction(actionKind, selectedRaise) },
                        enabled = state.pendingActionMsgId == null,
                        colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(50.dp)
                            .testTag("action_bet_raise"),
                    ) {
                        Text(
                            text = actionLabel,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuyInBottomSheet(
    seatIndex: Int,
    minBuyin: Long,
    maxBuyin: Long,
    bigBlind: Long,
    initialBuyIn: Long,
    initialPref: BuyInPreference,
    requireApproval: Boolean = false,
    ratholeRemainingMinutes: Int? = null,
    onDismiss: () -> Unit,
    onConfirm: (Long, BuyInPreference?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val safeMin = minBuyin.coerceAtLeast(1L)
    val safeMax = maxBuyin.coerceAtLeast(safeMin)
    val halfBuyIn = safeMin + (safeMax - safeMin) / 2L
    val initialClamped = initialBuyIn.coerceIn(safeMin, safeMax)
    var sliderVal by remember(safeMin, safeMax, initialBuyIn) {
        mutableFloatStateOf(initialClamped.toFloat())
    }
    var buyInText by remember(safeMin, safeMax, initialBuyIn) {
        mutableStateOf(initialClamped.toString())
    }
    var selectedPref by remember(initialPref) { mutableStateOf<BuyInPreference?>(initialPref) }
    val amount = sliderVal.roundToInt().toLong().coerceIn(safeMin, safeMax)
    val bbEquiv = formatChipAmount(amount, bigBlind, displayInBigBlinds = true)

    fun commitBuyInText() {
        val parsed = buyInText.toLongOrNull() ?: amount
        val clamped = parsed.coerceIn(safeMin, safeMax)
        sliderVal = clamped.toFloat()
        buyInText = clamped.toString()
        selectedPref = when (clamped) {
            safeMin -> BuyInPreference.MIN
            safeMax -> BuyInPreference.MAX
            halfBuyIn -> BuyInPreference.HALF
            else -> null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val dismissInput: () -> Unit = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .imePadding()
                .navigationBarsPadding()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            commitBuyInText()
                            dismissInput()
                        },
                    )
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Sit at Seat ${seatIndex + 1}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = buyInText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() }
                        buyInText = filtered
                        filtered.toLongOrNull()?.let { parsed ->
                            val clamped = parsed.coerceIn(safeMin, safeMax)
                            sliderVal = clamped.toFloat()
                            selectedPref = when (clamped) {
                                safeMin -> BuyInPreference.MIN
                                safeMax -> BuyInPreference.MAX
                                halfBuyIn -> BuyInPreference.HALF
                                else -> null
                            }
                        }
                    },
                    singleLine = true,
                    enabled = safeMax > safeMin,
                    label = { Text("Buy-in chips") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            commitBuyInText()
                            dismissInput()
                        },
                    ),
                    colors = pokerOutlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.titleMedium.tabularNumbers().copy(
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (!it.isFocused) commitBuyInText() },
                )
                Text(
                    text = "($bbEquiv)",
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    color = PokerColors.TextMuted,
                )
            }
            if (ratholeRemainingMinutes != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PokerColors.GoldSoft)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = PokerColors.Gold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Cooldown active: returning within ${ratholeRemainingMinutes}m requires at least your previous stack ($safeMin chips).",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.Gold,
                    )
                }
            }
            if (safeMax > safeMin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        Triple("Min", safeMin, BuyInPreference.MIN),
                        Triple("50%", halfBuyIn, BuyInPreference.HALF),
                        Triple("Max", safeMax, BuyInPreference.MAX),
                    ).forEach { (label, target, pref) ->
                        val chipSelected = amount == target
                        FilterChip(
                            selected = chipSelected,
                            onClick = {
                                dismissInput()
                                sliderVal = target.toFloat()
                                buyInText = target.toString()
                                selectedPref = pref
                            },
                            label = {
                                Text(
                                    "$label ($target)",
                                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                            },
                            colors = pokerFilterChipColors(),
                            border = pokerFilterChipBorder(chipSelected),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Slider(
                    value = sliderVal.coerceIn(safeMin.toFloat(), safeMax.toFloat()),
                    onValueChange = {
                        sliderVal = it
                        val snapped = it.roundToInt().toLong().coerceIn(safeMin, safeMax)
                        buyInText = snapped.toString()
                        selectedPref = when (snapped) {
                            safeMin -> BuyInPreference.MIN
                            safeMax -> BuyInPreference.MAX
                            halfBuyIn -> BuyInPreference.HALF
                            else -> null
                        }
                    },
                    valueRange = safeMin.toFloat()..safeMax.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = PokerColors.Gold,
                        activeTrackColor = PokerColors.Gold,
                    ),
                )
            }
            PokerPrimaryButton(
                text = if (requireApproval) "Request Buy-in" else "Sit Down & Buy In",
                onClick = {
                    commitBuyInText()
                    dismissInput()
                    val finalAmount = (buyInText.toLongOrNull() ?: amount).coerceIn(safeMin, safeMax)
                    onConfirm(finalAmount, selectedPref)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("table_sit_confirm_btn"),
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

internal data class TopUpRange(
    val minAdd: Long,
    val maxAdd: Long,
    val quarterAdd: Long,
    val halfAdd: Long,
)

internal fun computeTopUpRange(
    currentStack: Long,
    maxBuyin: Long,
    bigBlind: Long,
): TopUpRange? {
    val maxAdd = (maxBuyin - currentStack).coerceAtLeast(0L)
    if (maxAdd <= 0L) return null
    val safeBb = bigBlind.coerceAtLeast(1L)
    val minAdd = minOf(safeBb, maxAdd).coerceAtLeast(1L)
    val quarterAdd = ((maxAdd / 4L).coerceAtLeast(minAdd)).coerceAtMost(maxAdd)
    val halfAdd = ((maxAdd / 2L).coerceAtLeast(minAdd)).coerceAtMost(maxAdd)
    return TopUpRange(
        minAdd = minAdd,
        maxAdd = maxAdd,
        quarterAdd = quarterAdd,
        halfAdd = halfAdd,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopUpBottomSheet(
    currentStack: Long,
    maxBuyin: Long,
    bigBlind: Long,
    isMidHand: Boolean,
    requireApproval: Boolean = false,
    preferredBuyInAmount: Long? = null,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val range = remember(currentStack, maxBuyin, bigBlind) {
        computeTopUpRange(currentStack, maxBuyin, bigBlind)
    }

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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (currentStack == 0L) "Rebuy Chips" else "Add Chips / Top Up",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                Text(
                    text = "Current stack: $currentStack • Table max: $maxBuyin",
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = PokerColors.TextMuted,
                )
            }

            if (range == null) {
                Text(
                    text = "Your stack is already at or above the table max buy-in ($maxBuyin).",
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    color = PokerColors.TextMuted,
                )
                PokerPrimaryButton(
                    text = "Done",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                val defaultAdd = when {
                    currentStack <= 0L && preferredBuyInAmount != null && preferredBuyInAmount > 0L ->
                        preferredBuyInAmount.coerceIn(range.minAdd, range.maxAdd)
                    currentStack > 0L && preferredBuyInAmount != null && preferredBuyInAmount > currentStack ->
                        (preferredBuyInAmount - currentStack).coerceIn(range.minAdd, range.maxAdd)
                    else -> range.maxAdd
                }
                var sliderVal by remember(range.maxAdd, defaultAdd) { mutableFloatStateOf(defaultAdd.toFloat()) }
                val amount = sliderVal.roundToInt().toLong().coerceIn(range.minAdd, range.maxAdd)
                val targetStack = currentStack + amount
                val bbCount = (amount.toDouble() / bigBlind.coerceAtLeast(1L).toDouble())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = "+$amount chips",
                            style = MaterialTheme.typography.headlineSmall.tabularNumbers(),
                            fontWeight = FontWeight.ExtraBold,
                            color = PokerColors.GoldBright,
                        )
                        Text(
                            text = "New stack: $targetStack (${"%.1f".format(bbCount)} BB added)",
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = PokerColors.TextMuted,
                        )
                    }
                }

                if (isMidHand) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x26D9B25F))
                            .border(1.dp, PokerColors.BorderGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Hand in progress — added chips will be queued and applied automatically after this hand.",
                            style = MaterialTheme.typography.labelSmall,
                            color = PokerColors.GoldBright,
                        )
                    }
                }

                if (range.maxAdd > range.minAdd) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val presets = buildList {
                            if (range.quarterAdd < range.halfAdd) add("+25%" to range.quarterAdd)
                            if (range.halfAdd < range.maxAdd) add("+50%" to range.halfAdd)
                            add("Max" to range.maxAdd)
                        }
                        presets.forEach { (label, target) ->
                            val chipSelected = amount == target
                            FilterChip(
                                selected = chipSelected,
                                onClick = { sliderVal = target.toFloat() },
                                label = {
                                    Text(
                                        "$label (+$target)",
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                },
                                colors = pokerFilterChipColors(),
                                border = pokerFilterChipBorder(chipSelected),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Slider(
                        value = sliderVal.coerceIn(range.minAdd.toFloat(), range.maxAdd.toFloat()),
                        onValueChange = { sliderVal = it },
                        valueRange = range.minAdd.toFloat()..range.maxAdd.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = PokerColors.Gold,
                            activeTrackColor = PokerColors.Gold,
                        ),
                    )
                }

                PokerPrimaryButton(
                    text = when {
                        requireApproval -> "Request Reload"
                        isMidHand -> "Queue +$amount Chips"
                        else -> "Add +$amount Chips"
                    },
                    onClick = { onConfirm(amount) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TableSettingsBottomSheet(
    displayPrefs: GameplayDisplayPrefs,
    currentAvatarId: String? = null,
    heroDisplayName: String = "",
    hostedByName: String? = null,
    onOpenAvatarPicker: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    straddleEnabled: Boolean = false,
    straddleSubtitle: String = "Auto-post 2×BB when eligible",
    heroStraddleOptIn: Boolean = false,
    onToggleStraddle: (Boolean) -> Unit = {},
    onSelectControlMode: (TableControlMode) -> Unit,
    onToggleHideHoleCards: (Boolean) -> Unit,
    onToggleFourColor: (Boolean) -> Unit,
    onToggleBigBlinds: (Boolean) -> Unit,
    onToggleHandStrength: (Boolean) -> Unit = {},
    onToggleScreenPrivacy: (Boolean) -> Unit = {},
    onToggleLiveActivityCards: (Boolean) -> Unit = {},
    statsEnabled: Boolean = false,
    onToggleTableHud: (Boolean) -> Unit = {},
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onOpenRealFeltGuide: () -> Unit = {},
    isFundingOwner: Boolean = false,
    canManageFloor: Boolean = false,
    canEndTable: Boolean = false,
    isTournamentMode: Boolean = false,
    isPaused: Boolean = false,
    canTogglePause: Boolean = true,
    onOpenRefill: () -> Unit = {},
    onTogglePause: () -> Unit = {},
    onOpenGameSettings: () -> Unit = {},
    onBombPot: () -> Unit = {},
    onOpenFloorControls: () -> Unit = {},
    onRequestTerminate: () -> Unit = {},
    onOpenGrievance: () -> Unit = {},
    onOpenFairness: () -> Unit = {},
    onOpenStats: (() -> Unit)? = null,
    onShareCode: (() -> Unit)? = null,
    onLeaveTable: () -> Unit = {},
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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Table Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                Text(
                    text = "Saved automatically across all tables",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
                if (!hostedByName.isNullOrBlank()) {
                    PokerStatusPill(
                        text = "Hosted by $hostedByName",
                        tone = PokerPillTone.GOLD,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (onShareCode != null) {
                TableMenuActionRow(
                    title = "Share Table Link",
                    icon = Icons.Default.Share,
                    tint = PokerColors.Gold,
                    onClick = onShareCode,
                )
            }

            if (onOpenAvatarPicker != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E1B16))
                        .border(1.dp, PokerColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { onOpenAvatarPicker() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PokerAvatarBadge(
                            avatarId = currentAvatarId,
                            displayName = heroDisplayName.ifBlank { "P" },
                            size = 38.dp,
                            borderColor = PokerColors.Gold,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Player Avatar",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PokerColors.TextPrimary,
                            )
                            Text(
                                text = PokerAvatarCatalog.find(currentAvatarId)?.label ?: "Using initials",
                                style = MaterialTheme.typography.bodySmall,
                                color = PokerColors.TextMuted,
                            )
                        }
                    }
                    Text(
                        text = "Change ›",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = PokerColors.Gold,
                    )
                }
            }

            // 1. Controls Mode
            Text(
                text = "CONTROLS",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.Gold,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val isRealWorld = displayPrefs.controlMode == TableControlMode.REAL_WORLD
                TableControlModeOption(
                    title = "Real-World Felt",
                    subtitle = "Drag chips, knock, muck",
                    selected = isRealWorld,
                    onClick = { onSelectControlMode(TableControlMode.REAL_WORLD) },
                    modifier = Modifier.weight(1f),
                )
                TableControlModeOption(
                    title = "Quick Buttons",
                    subtitle = "One-handed action bar",
                    selected = !isRealWorld,
                    onClick = { onSelectControlMode(TableControlMode.MOBILE_BUTTONS) },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E1B16))
                    .border(1.dp, PokerColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .clickable { onOpenRealFeltGuide() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = "Real Felt Gesture Guide",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.TextPrimary,
                    )
                    Text(
                        text = "Peek, double-tap check, flick to fold & wheel sizing",
                        style = MaterialTheme.typography.bodySmall,
                        color = PokerColors.TextMuted,
                    )
                }
                Text(
                    text = "Open ›",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.Gold,
                )
            }

            PokerHairlineDivider()

            // 2. Cards & Display
            Text(
                text = "CARDS & DISPLAY",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.Gold,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            TableSettingSwitchRow(
                title = "Hide Hole Cards (Peek)",
                subtitle = "Tap & hold anywhere on cards to peek",
                checked = displayPrefs.hideHoleCardsByDefault,
                onCheckedChange = onToggleHideHoleCards,
            )
            TableSettingSwitchRow(
                title = "4-Color Deck",
                subtitle = "Blue diamonds & green clubs for quick reading",
                checked = displayPrefs.fourColorDeck,
                onCheckedChange = onToggleFourColor,
            )
            TableSettingSwitchRow(
                title = "Show Stacks in BB",
                subtitle = "Display chip counts in Big Blinds",
                checked = displayPrefs.displayInBigBlinds,
                onCheckedChange = onToggleBigBlinds,
            )
            TableSettingSwitchRow(
                title = "Show Hand Strength",
                subtitle = "Display live hand rank above your cards",
                checked = displayPrefs.showHandStrength,
                onCheckedChange = onToggleHandStrength,
            )
            TableSettingSwitchRow(
                title = "Screen Privacy (Block Screenshots)",
                subtitle = "Block screenshots and screen recording at live tables",
                checked = displayPrefs.tableScreenPrivacy,
                onCheckedChange = onToggleScreenPrivacy,
            )
            TableSettingSwitchRow(
                title = "Live Update Hole Cards",
                subtitle = "Show your hole cards when unlocked (community cards always show)",
                checked = displayPrefs.showLiveActivityCards,
                onCheckedChange = onToggleLiveActivityCards,
            )
            if (statsEnabled) {
                TableSettingSwitchRow(
                    title = "Show Seat Stats HUD",
                    subtitle = "Display historical Play Chips HUD pills on opponent seats",
                    checked = displayPrefs.showTableHud,
                    onCheckedChange = onToggleTableHud,
                )
            }

            if (straddleEnabled) {
                TableSettingSwitchRow(
                    title = "Auto-Straddle (2×BB)",
                    subtitle = straddleSubtitle,
                    checked = heroStraddleOptIn,
                    onCheckedChange = onToggleStraddle,
                )
            }

            PokerHairlineDivider()

            // 3. Audio & Haptics
            Text(
                text = "AUDIO & HAPTICS",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.Gold,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            TableSettingSwitchRow(
                title = "Sound Effects",
                subtitle = "Wood knock, clay chips & felt audio",
                checked = displayPrefs.soundEffectsEnabled,
                onCheckedChange = onToggleSound,
            )
            TableSettingSwitchRow(
                title = "Haptic Feedback",
                subtitle = "Tactile vibration for turns & actions",
                checked = displayPrefs.hapticsEnabled,
                onCheckedChange = onToggleHaptics,
            )

            val showCashFloorControls = canManageFloor && !isTournamentMode
            val showPauseFloorControl = canManageFloor && canTogglePause && !isTournamentMode
            if (isFundingOwner || showCashFloorControls || showPauseFloorControl) {
                PokerHairlineDivider()
                Text(
                    text = "HOST & FLOOR",
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                )
                if (isFundingOwner) {
                    TableMenuActionRow(
                        title = "Hosting Credits / Refill",
                        icon = Icons.Default.AccountBalanceWallet,
                        tint = PokerColors.Gold,
                        onClick = onOpenRefill,
                    )
                }
                if (showCashFloorControls) {
                    if (canTogglePause) {
                        TableMenuActionRow(
                            title = if (isPaused) "Resume Table (Floor)" else "Pause Table (Floor)",
                            icon = if (isPaused) Icons.Default.PlayCircleOutline else Icons.Default.PauseCircleOutline,
                            onClick = onTogglePause,
                        )
                    }
                    TableMenuActionRow(
                        title = "Game Settings (Floor)",
                        icon = Icons.Default.Tune,
                        tint = PokerColors.Gold,
                        onClick = onOpenGameSettings,
                    )
                    TableMenuActionRow(
                        title = "Queue Bomb Pot (Floor)",
                        icon = Icons.Default.LocalFireDepartment,
                        tint = PokerColors.Gold,
                        onClick = onBombPot,
                    )
                    TableMenuActionRow(
                        title = "Floor Player Controls",
                        icon = Icons.Default.AdminPanelSettings,
                        onClick = onOpenFloorControls,
                    )
                    if (canEndTable) {
                        TableMenuActionRow(
                            title = "End Table",
                            icon = Icons.Default.Cancel,
                            tint = Color(0xFFFFB4AB),
                            destructive = true,
                            onClick = onRequestTerminate,
                        )
                    }
                }
            }

            PokerHairlineDivider()
            Text(
                text = "SUPPORT",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.Gold,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            if (statsEnabled && onOpenStats != null) {
                TableMenuActionRow(
                    title = "My Stats",
                    icon = Icons.Default.BarChart,
                    tint = PokerColors.Gold,
                    onClick = onOpenStats,
                )
            }
            TableMenuActionRow(
                title = "Fair Deal & Hand Security",
                icon = Icons.Default.VerifiedUser,
                tint = PokerColors.SignalGood,
                onClick = onOpenFairness,
            )
            TableMenuActionRow(
                title = "Report Issue",
                icon = Icons.Default.ReportProblem,
                onClick = onOpenGrievance,
            )
            TableMenuActionRow(
                title = "Leave Table",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                tint = PokerColors.CrimsonFold,
                onClick = onLeaveTable,
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TableControlModeOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) PokerColors.BorderGold else PokerColors.BorderSubtle
    val bgColor = if (selected) Color(0xFF163529) else PokerColors.DeepBg
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) PokerColors.Gold else PokerColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TableSettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = PokerColors.TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.TextMuted,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF1A1304),
                checkedTrackColor = PokerColors.Gold,
                uncheckedThumbColor = PokerColors.TextMuted,
                uncheckedTrackColor = Color(0xFF1A2A23),
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManagerSeatActionSheet(
    seat: SeatView,
    canManageCoHosts: Boolean = false,
    isTableHost: Boolean = false,
    isClubManager: Boolean = false,
    isCoHost: Boolean = false,
    coHostBusy: Boolean = false,
    onToggleCoHost: () -> Unit = {},
    onDismiss: () -> Unit,
    onRequestKick: () -> Unit,
    onForceSitOut: () -> Unit,
    onAdjustStack: (delta: Long, reason: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAdjust by remember(seat.seat) { mutableStateOf(false) }
    var deltaText by remember(seat.seat) { mutableStateOf("") }
    var adjustReason by remember(seat.seat) { mutableStateOf("Floor adjustment") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = seat.displayName.ifBlank { "Seat ${seat.seat + 1}" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                        )
                        if (isTableHost) {
                            PokerStatusPill(text = "HOST", tone = PokerPillTone.GOLD)
                        } else if (isClubManager) {
                            PokerStatusPill(text = "MANAGER", tone = PokerPillTone.LIVE)
                        }
                        if (isCoHost) {
                            PokerStatusPill(text = "CO-HOST", tone = PokerPillTone.GOLD)
                        }
                    }
                    Text(
                        text = "Seat ${seat.seat + 1} • Stack: ${seat.stack} chips",
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = PokerColors.GoldBright,
                    )
                }
            }

            PokerHairlineDivider()

            if (canManageCoHosts) {
                OutlinedButton(
                    onClick = onToggleCoHost,
                    enabled = !coHostBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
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
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PokerColors.CrimsonFold,
                    contentColor = Color.White,
                ),
            ) {
                Text("Kick from Seat (Allow Rejoin)", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onForceSitOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Force Sit Out", color = PokerColors.TextPrimary, fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeroSeatActionSheet(
    seat: SeatView,
    displayName: String,
    avatarId: String?,
    statsEnabled: Boolean = false,
    heroHudPlayer: com.example.clubpoker.data.TableHudPlayer? = null,
    isProHud: Boolean = false,
    onOpenStats: (() -> Unit)? = null,
    isTournamentMode: Boolean = false,
    straddleEnabled: Boolean = false,
    straddleSubtitle: String = "Auto-post 2×BB when eligible",
    heroStraddleOptIn: Boolean = false,
    onToggleStraddle: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    onTopUp: () -> Unit,
    onToggleSitOut: () -> Unit,
    onStandUp: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isSittingOut = seat.status == SeatStatus.SITTING_OUT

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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PokerAvatarBadge(
                    avatarId = avatarId,
                    displayName = displayName,
                    size = 42.dp,
                    borderColor = PokerColors.Gold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PokerColors.TextPrimary,
                        )
                        if (isSittingOut) {
                            PokerStatusPill(text = "SITTING OUT", tone = PokerPillTone.GOLD)
                        }
                    }
                    Text(
                        text = "Seat ${seat.seat + 1} • Stack: ${seat.stack} chips",
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = PokerColors.GoldBright,
                    )
                }
            }

            PokerHairlineDivider()

            if (statsEnabled) {
                HeroTableStatsCard(
                    hudPlayer = heroHudPlayer,
                    isPro = isProHud,
                    onOpenFullStats = onOpenStats,
                )
            }

            if (!isTournamentMode) {
                TableMenuActionRow(
                    title = if (seat.stack == 0L) "Rebuy Chips" else "Add Chips / Top Up",
                    icon = Icons.Default.AddCircleOutline,
                    tint = PokerColors.Gold,
                    onClick = onTopUp,
                )
            }
            TableMenuActionRow(
                title = if (isSittingOut) "I'm Back" else "Sit Out Next Hand",
                icon = Icons.Default.PauseCircleOutline,
                tint = if (isSittingOut) PokerColors.Gold else PokerColors.TextPrimary,
                onClick = onToggleSitOut,
            )
            if (straddleEnabled) {
                TableSettingSwitchRow(
                    title = "Auto-Straddle (2×BB)",
                    subtitle = straddleSubtitle,
                    checked = heroStraddleOptIn,
                    onCheckedChange = onToggleStraddle,
                )
            }
            if (!isTournamentMode) {
                TableMenuActionRow(
                    title = "Stand Up",
                    icon = Icons.Default.DirectionsWalk,
                    onClick = onStandUp,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun HeroTableStatsCard(
    hudPlayer: com.example.clubpoker.data.TableHudPlayer?,
    isPro: Boolean,
    onOpenFullStats: (() -> Unit)?,
) {
    PokerSurfaceCard(
        accentBorder = false,
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(12.dp),
        onClick = onOpenFullStats,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_seat_stats_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "YOUR TABLE STATS",
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                )
                val arch = hudPlayer?.archetype
                if (arch != null && arch.key.isNotBlank() && arch.key != "unknown" && arch.label.isNotBlank()) {
                    PokerStatusPill(text = arch.label, tone = PokerPillTone.GOLD)
                }
                Spacer(modifier = Modifier.weight(1f))
                if (onOpenFullStats != null) {
                    Text(
                        text = "Full Stats ›",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.GoldBright,
                    )
                }
            }

            val hands = hudPlayer?.handsDealt ?: 0L
            if (hudPlayer != null && hands > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroStatKpiCell(
                        label = "Hands",
                        value = hands.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    HeroStatKpiCell(
                        label = "VPIP",
                        value = hudPlayer.vpip?.let { "${it.toInt()}%" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    HeroStatKpiCell(
                        label = "PFR",
                        value = hudPlayer.pfr?.let { "${it.toInt()}%" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    HeroStatKpiCell(
                        label = "AF",
                        value = hudPlayer.af?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                }
                if (isPro && (hudPlayer.threebetPct != null || hudPlayer.cbetFlopPct != null || hudPlayer.wtsd != null || hudPlayer.wsd != null)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HeroStatKpiCell(
                            label = "3-Bet",
                            value = hudPlayer.threebetPct?.let { "${it.toInt()}%" } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        HeroStatKpiCell(
                            label = "C-Bet",
                            value = hudPlayer.cbetFlopPct?.let { "${it.toInt()}%" } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        HeroStatKpiCell(
                            label = "WTSD",
                            value = hudPlayer.wtsd?.let { "${it.toInt()}%" } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        HeroStatKpiCell(
                            label = "WSD",
                            value = hudPlayer.wsd?.let { "${it.toInt()}%" } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (hands < 5L) {
                    Text(
                        text = "Building sample (< 5 hands)",
                        style = MaterialTheme.typography.labelSmall,
                        color = PokerColors.TextMuted,
                    )
                }
            } else {
                Text(
                    text = "Play hands to see your table VPIP, PFR & AF — tap for full career stats",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokerColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun HeroStatKpiCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.TextMuted,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
            fontWeight = FontWeight.Bold,
            color = PokerColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun BuyinRequestsListSection(
    state: TableUiState,
    onRefresh: () -> Unit,
    onDecide: (requestId: Long, approve: Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "BUY-IN & RELOAD REQUESTS (${state.buyinRequests.size})",
            style = MaterialTheme.typography.labelSmall,
            color = PokerColors.Gold,
            fontWeight = FontWeight.SemiBold,
        )
        TextButton(onClick = onRefresh, enabled = !state.buyinRequestsLoading) {
            Text(if (state.buyinRequestsLoading) "Refreshing..." else "Refresh", color = PokerColors.Gold, fontSize = 12.sp)
        }
    }
    if (state.buyinRequestsError != null) {
        Text(
            text = state.buyinRequestsError,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFFFB4AB),
        )
    }
    if (state.buyinRequestsLoading && state.buyinRequests.isEmpty()) {
        Text("Loading pending requests...", style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
    } else if (state.buyinRequests.isEmpty()) {
        Text("No pending buy-in or reload requests.", style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.buyinRequests.forEach { req ->
                val isDeciding = req.requestId in state.decidingBuyinRequestIds
                val kindLabel = if (req.kind.equals("reload", ignoreCase = true)) "Reload" else "Buy-in"
                PokerSurfaceCard(
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${req.displayName} • Seat ${req.seat + 1}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PokerColors.TextPrimary,
                            )
                            Text(
                                text = "$kindLabel: ${req.amount} chips",
                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                color = PokerColors.GoldBright,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        OutlinedButton(
                            onClick = { onDecide(req.requestId, false) },
                            enabled = !isDeciding,
                            border = BorderStroke(1.dp, PokerColors.CrimsonFold.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text("Decline", color = PokerColors.CrimsonFold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onDecide(req.requestId, true) },
                            enabled = !isDeciding,
                            colors = ButtonDefaults.buttonColors(containerColor = PokerColors.EmeraldAction),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text("Approve", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuyinRequestsBottomSheet(
    state: TableUiState,
    onRefresh: () -> Unit,
    onDecide: (requestId: Long, approve: Boolean) -> Unit,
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
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Pending Buy-in & Reload Requests",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = PokerColors.TextPrimary,
            )
            BuyinRequestsListSection(
                state = state,
                onRefresh = onRefresh,
                onDecide = onDecide,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FloorControlsSheet(
    state: TableUiState,
    onToggleCoHost: (userId: Long, promote: Boolean) -> Unit,
    onRequestKickPlayer: (SeatView) -> Unit,
    onForceSitOut: (userId: Long, seat: Int) -> Unit,
    onAdjustStack: (seat: Int, delta: Long, reason: String) -> Unit,
    onRefreshBuyinRequests: () -> Unit,
    onDecideBuyinRequest: (requestId: Long, approve: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val seatedPlayers = state.seats.filter { it.status != SeatStatus.EMPTY && it.userId > 0L }
    val seatedUserIds = seatedPlayers.map { it.userId }.toSet()
    val unseatedCoHosts = state.coHostUserIds.filter { it !in seatedUserIds }.sorted()
    var selectedSeatForAdjust by remember { mutableStateOf<Int?>(null) }
    var stackDeltaText by remember { mutableStateOf("") }
    var stackReason by remember { mutableStateOf("Floor adjustment") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Floor Player Controls",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                if (!state.isQuickSeat && !state.inTournamentMode && !state.launchedByName.isNullOrBlank()) {
                    Text(
                        text = "Hosted by ${state.launchedByName}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PokerColors.Gold,
                    )
                }
            }

            // 1. Seated Players & Co-Host Delegation
            Text(
                text = "SEATED PLAYERS",
                style = MaterialTheme.typography.labelSmall,
                color = PokerColors.Gold,
                fontWeight = FontWeight.SemiBold,
            )
            if (seatedPlayers.isEmpty()) {
                Text("No seated players.", style = MaterialTheme.typography.bodySmall, color = PokerColors.TextMuted)
            } else {
                seatedPlayers.forEach { seat ->
                    val isSeatHost = state.isTableHostUser(seat.userId)
                    val isSeatClubManager = seat.userId in state.clubManagerUserIds
                    val isSeatCoHost = seat.userId in state.coHostUserIds
                    val canToggleSeatCoHost = state.canToggleCoHostFor(seat.userId)
                    val coHostBusy = state.coHostBusyUserId == seat.userId
                    PokerSurfaceCard(
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "Seat ${seat.seat + 1} • ${seat.displayName.ifBlank { "Player" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PokerColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isSeatHost) {
                                    PokerStatusPill(text = "HOST", tone = PokerPillTone.GOLD)
                                } else if (isSeatClubManager) {
                                    PokerStatusPill(text = "MANAGER", tone = PokerPillTone.LIVE)
                                }
                                if (isSeatCoHost) {
                                    PokerStatusPill(text = "CO-HOST", tone = PokerPillTone.GOLD)
                                }
                            }
                            Text(
                                text = "${seat.stack} chips",
                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                fontWeight = FontWeight.Bold,
                                color = PokerColors.GoldBright,
                            )
                        }
                        if (canToggleSeatCoHost) {
                            OutlinedButton(
                                onClick = { onToggleCoHost(seat.userId, !isSeatCoHost) },
                                enabled = !coHostBusy,
                                border = BorderStroke(1.dp, PokerColors.BorderGold.copy(alpha = 0.65f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp),
                            ) {
                                Text(
                                    text = if (isSeatCoHost) "Remove Co-Host" else "Make Co-Host",
                                    fontSize = 11.sp,
                                    color = PokerColors.GoldBright,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onForceSitOut(seat.userId, seat.seat) },
                                border = BorderStroke(1.dp, PokerColors.BorderSubtle),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp),
                            ) {
                                Text("Force Sit-Out", fontSize = 11.sp, color = PokerColors.TextPrimary)
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Button(
                                onClick = { onRequestKickPlayer(seat) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PokerColors.CrimsonFold,
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp),
                            ) {
                                Text("Kick (Allow Rejoin)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        }
                    }
                }
            }

            if (state.canManageCoHosts && unseatedCoHosts.isNotEmpty()) {
                PokerHairlineDivider()
                Text(
                    text = "UNSEATED CO-HOSTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = PokerColors.Gold,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    unseatedCoHosts.forEach { uid ->
                        val busy = state.coHostBusyUserId == uid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0E1B16))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val unseatedLabel = if (uid == state.launchedByUserId && !state.launchedByName.isNullOrBlank()) {
                                "${state.launchedByName} (Host)"
                            } else {
                                "Player #$uid"
                            }
                            Text(
                                text = unseatedLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PokerColors.TextPrimary,
                            )
                            OutlinedButton(
                                onClick = { onToggleCoHost(uid, false) },
                                enabled = !busy,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text("Remove", fontSize = 11.sp, color = PokerColors.CrimsonFold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            PokerHairlineDivider()

            // 2. Live Pending Buy-In & Reload Requests
            BuyinRequestsListSection(
                state = state,
                onRefresh = onRefreshBuyinRequests,
                onDecide = onDecideBuyinRequest,
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TableGameSettingsBottomSheet(
    state: TableUiState,
    onSave: (
        variant: String,
        smallBlind: Long,
        bigBlind: Long,
        ante: Long,
        minBuyin: Long,
        maxBuyin: Long,
        allowUtgStraddle: Boolean,
        allowMississippiStraddle: Boolean,
        requireBuyinApproval: Boolean,
        onDone: (Result<String>) -> Unit,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var variant by remember {
        mutableStateOf(
            when {
                state.isRoe -> "roe"
                state.variant == com.example.clubpoker.proto.GameVariant.PLO5 -> "plo5"
                state.variant == com.example.clubpoker.proto.GameVariant.PLO4 -> "plo4"
                else -> "nlh"
            },
        )
    }
    var sbText by remember { mutableStateOf(state.smallBlind.coerceAtLeast(1L).toString()) }
    var bbText by remember { mutableStateOf(state.bigBlind.coerceAtLeast(2L).toString()) }
    var anteText by remember { mutableStateOf(state.ante.coerceAtLeast(0L).toString()) }
    var minBuyinText by remember { mutableStateOf(state.minBuyin.coerceAtLeast(1L).toString()) }
    var maxBuyinText by remember { mutableStateOf(state.maxBuyin.coerceAtLeast(1L).toString()) }
    var allowUtg by remember { mutableStateOf(state.allowUtgStraddle) }
    var allowMississippi by remember { mutableStateOf(state.allowMississippiStraddle) }
    var requireApproval by remember { mutableStateOf(state.requireBuyinApproval) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Game Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PokerColors.TextPrimary,
                )
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = PokerColors.TextMuted)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                listOf("nlh" to "NLH", "plo4" to "PLO4", "plo5" to "PLO5", "roe" to "ROE").forEach { (key, label) ->
                    val chipSelected = variant == key
                    FilterChip(
                        selected = chipSelected,
                        onClick = { variant = key },
                        label = { Text(label, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                        colors = pokerFilterChipColors(),
                        border = pokerFilterChipBorder(chipSelected),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = sbText,
                    onValueChange = { sbText = it.filter(Char::isDigit) },
                    label = { Text("Small Blind") },
                    singleLine = true,
                    colors = pokerOutlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = bbText,
                    onValueChange = { bbText = it.filter(Char::isDigit) },
                    label = { Text("Big Blind") },
                    singleLine = true,
                    colors = pokerOutlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = anteText,
                    onValueChange = { anteText = it.filter(Char::isDigit) },
                    label = { Text("Ante") },
                    singleLine = true,
                    colors = pokerOutlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = minBuyinText,
                    onValueChange = { minBuyinText = it.filter(Char::isDigit) },
                    label = { Text("Min Buy-In") },
                    singleLine = true,
                    colors = pokerOutlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = maxBuyinText,
                    onValueChange = { maxBuyinText = it.filter(Char::isDigit) },
                    label = { Text("Max Buy-In") },
                    singleLine = true,
                    colors = pokerOutlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("UTG Straddle", color = PokerColors.TextPrimary)
                Switch(checked = allowUtg, onCheckedChange = { allowUtg = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Mississippi Straddle", color = PokerColors.TextPrimary)
                Switch(checked = allowMississippi, onCheckedChange = { allowMississippi = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Require Buy-In Approval", color = PokerColors.TextPrimary)
                Switch(checked = requireApproval, onCheckedChange = { requireApproval = it })
            }

            Text(
                text = "Changes apply immediately between hands, or on the next hand if a hand is in progress.",
                style = MaterialTheme.typography.bodySmall,
                color = PokerColors.TextMuted,
            )

            errorMsg?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = PokerColors.SignalPoor)
            }

            PokerPrimaryButton(
                text = if (saving) "Saving..." else "Save Game Settings",
                loading = saving,
                enabled = !saving,
                onClick = {
                    val sb = sbText.toLongOrNull()
                    val bb = bbText.toLongOrNull()
                    val ante = anteText.toLongOrNull() ?: 0L
                    val minB = minBuyinText.toLongOrNull()
                    val maxB = maxBuyinText.toLongOrNull()
                    if (sb == null || sb <= 0L || bb == null || bb < sb || minB == null || minB <= 0L || maxB == null || maxB < minB) {
                        errorMsg = "Please enter valid blinds and buy-in limits."
                        return@PokerPrimaryButton
                    }
                    saving = true
                    errorMsg = null
                    onSave(variant, sb, bb, ante, minB, maxB, allowUtg, allowMississippi, requireApproval) { res ->
                        saving = false
                        res.onSuccess { onDismiss() }
                            .onFailure { err -> errorMsg = err.userFriendlyMessage("Failed to save settings") }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TournamentTableHudStrip(
    hud: TournamentHudState,
    tournamentName: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A1D17))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            val blindsText = if (hud.isBreak) {
                "BREAK"
            } else {
                "Lvl ${hud.currentLevel} • ${
                    com.example.clubpoker.data.formatBlindsSummary(
                        hud.smallBlind,
                        hud.bigBlind,
                        hud.ante,
                        hud.bigBlindAnte,
                    )
                }"
            }
            Text(
                text = blindsText,
                color = if (hud.isBreak) PokerColors.SignalFair else PokerColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (hud.handForHand) {
                Text(
                    text = "H4H",
                    color = Color(0xFFFFD0CB),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(PokerColors.CrimsonFold.copy(alpha = 0.35f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = com.example.clubpoker.data.formatTournamentClock(hud.levelRemainingMs),
                color = PokerColors.Gold,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = "Rank ${hud.playersRemaining}/${hud.totalEntries}",
                color = PokerColors.SignalGood,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = tournamentName ?: "Tournament Lobby",
                tint = PokerColors.Gold,
                modifier = Modifier.size(14.dp),
            )
        }
    }
    HorizontalDivider(color = PokerColors.GoldSoft.copy(alpha = 0.4f))
}

@Composable
private fun TournamentBreakOverlayCard(
    breakState: TournamentBreakState,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xF00E211B)),
        border = BorderStroke(1.5.dp, PokerColors.Gold),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "TOURNAMENT BREAK",
                color = PokerColors.Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = com.example.clubpoker.data.formatTournamentClock(breakState.remainingMs),
                color = PokerColors.TextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = breakState.message,
                color = PokerColors.TextMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatTournamentOrdinal(rank: Int): String {
    val mod100 = rank % 100
    val suffix = if (mod100 in 11..13) {
        "th"
    } else {
        when (rank % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
    }
    return "$rank$suffix"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TournamentEliminatedDialog(
    event: com.example.clubpoker.data.TournamentWsEvent.Eliminated,
    tournamentName: String,
    busy: Boolean,
    recruitClubName: String? = null,
    recruitAutoApprove: Boolean = false,
    onJoinClub: () -> Unit = {},
    onReenter: () -> Unit,
    onSpectate: () -> Unit,
    onViewResults: () -> Unit,
    onShare: () -> Unit,
) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onSpectate,
        sheetState = sheetState,
        containerColor = PokerColors.SheetBg,
        dragHandle = { PokerSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Eliminated",
                    color = PokerColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                TextButton(onClick = onSpectate) {
                    Text("Spectate", color = PokerColors.TextMuted, fontWeight = FontWeight.SemiBold)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0E261C), Color(0xFF08150F)),
                        ),
                    )
                    .border(1.2.dp, PokerColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(PokerColors.FeltCenter)
                            .border(1.5.dp, PokerColors.Gold.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("🏁", fontSize = 26.sp)
                    }

                    Text(
                        text = tournamentName,
                        color = PokerColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = event.finishRank?.let { "Finished ${formatTournamentOrdinal(it)}" } ?: "Eliminated",
                        color = if ((event.finishRank ?: Int.MAX_VALUE) <= 3) PokerColors.Gold else PokerColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                    )

                    Text(
                        text = "${event.playersRemaining} player${if (event.playersRemaining == 1) "" else "s"} remaining",
                        color = PokerColors.TextMuted,
                        fontSize = 13.sp,
                    )

                    if (event.bountyLockedChips > 0L) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.25f))
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("Bounties Claimed", color = PokerColors.TextMuted, fontSize = 11.sp)
                            Text(
                                text = "+${nf.format(event.bountyLockedChips)}",
                                color = PokerColors.Gold,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }

                    Text(
                        text = "Play Chips Only • Virtual Prize Pool",
                        color = PokerColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (event.canReenter) {
                    Button(
                        enabled = !busy,
                        onClick = onReenter,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.Gold,
                            contentColor = Color(0xFF1A1304),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Text(
                            text = if (busy) "Re-entering…" else "Re-enter Tournament",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (recruitClubName != null) {
                    androidx.compose.material3.Surface(
                        color = Color(0xFF132C24),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Play Again with $recruitClubName", color = PokerColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("Join for future club tournament alerts", color = PokerColors.TextMuted, fontSize = 10.5.sp)
                            }
                            Button(
                                onClick = onJoinClub,
                                colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text(if (recruitAutoApprove) "Join" else "Request", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onViewResults,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.SurfaceElevated,
                            contentColor = PokerColors.Gold,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                    ) {
                        Text("Results & Lobby", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onShare,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PokerColors.Gold,
                            contentColor = Color(0xFF1A1304),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TournamentFinishedPodiumDialog(
    event: com.example.clubpoker.data.TournamentWsEvent.Finished,
    isHeroWinner: Boolean,
    tournamentName: String,
    recruitClubName: String? = null,
    recruitAutoApprove: Boolean = false,
    onJoinClub: () -> Unit = {},
    onViewResults: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isHeroWinner) "Champion!" else "Tournament Complete",
                    color = if (isHeroWinner) PokerColors.Gold else PokerColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                TextButton(onClick = onDismiss) {
                    Text("Close", color = PokerColors.TextMuted, fontWeight = FontWeight.SemiBold)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0E261C), Color(0xFF08150F)),
                        ),
                    )
                    .border(1.2.dp, PokerColors.Gold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(PokerColors.FeltCenter)
                            .border(1.5.dp, PokerColors.Gold.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (isHeroWinner) "🏆" else "🏅", fontSize = 28.sp)
                    }

                    Text(
                        text = tournamentName,
                        color = PokerColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = if (isHeroWinner) "You won the tournament!" else "Winner: ${event.winnerDisplayName}",
                        color = PokerColors.Gold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )

                    if (isHeroWinner) {
                        Text(
                            text = "Finished 1st",
                            color = PokerColors.Gold,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.25f))
                            .padding(vertical = 12.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Chip Prize", color = PokerColors.TextMuted, fontSize = 10.5.sp)
                            Text(
                                text = "+${nf.format(event.winnerPayoutChips)}",
                                color = PokerColors.SignalGood,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        if (event.winnerBountiesWonChips > 0L) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Bounties", color = PokerColors.TextMuted, fontSize = 10.5.sp)
                                Text(
                                    text = "+${nf.format(event.winnerBountiesWonChips)}",
                                    color = PokerColors.Gold,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Prize Pool", color = PokerColors.TextMuted, fontSize = 10.5.sp)
                            Text(
                                text = nf.format(event.prizePoolChips),
                                color = PokerColors.Gold,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Entries", color = PokerColors.TextMuted, fontSize = 10.5.sp)
                            Text(
                                text = "${event.totalEntries}",
                                color = PokerColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }

                    Text(
                        text = "Play Chips Only • Virtual Prize Pool",
                        color = PokerColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }
            }

            if (recruitClubName != null) {
                androidx.compose.material3.Surface(
                    color = Color(0xFF132C24),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PokerColors.Gold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Play Again with $recruitClubName", color = PokerColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Join for future club tournament alerts", color = PokerColors.TextMuted, fontSize = 10.5.sp)
                        }
                        Button(
                            onClick = onJoinClub,
                            colors = ButtonDefaults.buttonColors(containerColor = PokerColors.Gold, contentColor = Color(0xFF1A1304)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Text(if (recruitAutoApprove) "Join" else "Request", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onViewResults,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.SurfaceElevated,
                        contentColor = PokerColors.Gold,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Text("Results & Lobby", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PokerColors.Gold,
                        contentColor = Color(0xFF1A1304),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
