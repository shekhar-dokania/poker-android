package com.example.clubpoker.ui.table

import com.example.clubpoker.data.userFriendlyMessage
import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clubpoker.billing.StoreBillingPort
import com.example.clubpoker.billing.StoreProductInfo
import com.example.clubpoker.billing.StorePurchaseResult
import com.example.clubpoker.data.CreditPackItem
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.PokerWebSocketClient
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.WsConnectionState
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.ChatContent
import com.example.clubpoker.proto.FloorCommand
import com.example.clubpoker.proto.PreActionKind
import com.example.clubpoker.proto.SeedCeremonyResponder
import com.example.clubpoker.proto.SeedCeremonyResponse
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.SessionNotice
import com.example.clubpoker.proto.ShowMask
import com.example.clubpoker.proto.TableDeltaKind
import com.example.clubpoker.ui.billing.ALLOW_DEV_BILLING_OPTIONS
import com.example.clubpoker.ui.billing.PurchaseMode
import com.example.clubpoker.ui.billing.TopUpIdempotencyTracker
import com.example.clubpoker.ui.billing.formatBillingErrorMessage
import com.example.clubpoker.ui.billing.formatCredits
import com.example.clubpoker.ui.billing.normalizePromoCodeInput
import com.example.clubpoker.ui.billing.resolvePurchaseMode
import com.example.clubpoker.ui.billing.validatePromoCodeInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TableViewModel(
    private val api: PokerApiClient,
    private val session: UserSession,
    tableIdOrCode: String,
    roomCode: String?,
    initialTableName: String? = null,
    initialNumericTableId: Long? = tableIdOrCode.trim().toLongOrNull(),
    private val storeBilling: StoreBillingPort? = null,
    private val onResolvedTableInfo: (numericTableId: Long, tableName: String, roomCode: String?) -> Unit = { _, _, _ -> },
    private val onTableUnavailable: () -> Unit = {},
) : ViewModel() {

    val storeProducts: StateFlow<Map<String, StoreProductInfo>> =
        storeBilling?.products ?: MutableStateFlow(emptyMap())

    private val _blockedUserIds = MutableStateFlow<Set<Long>>(emptySet())
    val blockedUserIds: StateFlow<Set<Long>> = _blockedUserIds.asStateFlow()

    private val _actionEffectEvents = MutableSharedFlow<Triple<Int, ActionKind, Long>>(extraBufferCapacity = 32)
    val actionEffectEvents: SharedFlow<Triple<Int, ActionKind, Long>> = _actionEffectEvents.asSharedFlow()

    private val wsTokenProvider: suspend (String?) -> String? = { failedJwt ->
        val mgr = api.sessionManagerOrNull()
        if (mgr != null) {
            if (failedJwt != null || mgr.isAccessTokenExpiringSoon()) {
                mgr.refreshIfNeeded(failedAccessToken = failedJwt).getOrNull()?.accessToken
                    ?: mgr.currentAccessToken()
            } else {
                mgr.currentAccessToken()
            }
        } else {
            currentToken()
        }
    }

    private val ws = PokerWebSocketClient(
        scope = viewModelScope,
        okHttp = api.httpClient,
        defaultTokenProvider = wsTokenProvider,
        deviceIdProvider = { api.deviceId() },
    )

    private val _uiState = MutableStateFlow(
        TableUiState(
            serverUrl = session.serverUrl,
            tableIdOrCode = tableIdOrCode,
            numericTableId = initialNumericTableId,
            roomCode = roomCode,
            tableName = initialTableName?.takeIf { it.isNotBlank() } ?: "Private Table",
            heroUserId = session.userId,
        ),
    )
    val uiState: StateFlow<TableUiState> = _uiState.asStateFlow()

    private fun currentSession(): UserSession =
        api.sessionManagerOrNull()?.currentSession() ?: session

    private fun currentToken(): String = currentSession().accessToken

    private var timerJob: Job? = null
    private var noticeJob: Job? = null
    private var pendingActionTimeoutJob: Job? = null
    private var awaitingReconnectSync = false
    private var chatPreviewJob: Job? = null
    private var tournamentAnnouncementJob: Job? = null
    private val reactionJobs = mutableMapOf<Int, Job>()
    private val actionBadgeJobs = mutableMapOf<Int, Job>()
    private val refillIdempotencyTracker = TopUpIdempotencyTracker()
    private val seedCeremonyResponder = SeedCeremonyResponder()
    private var statsEnabled: Boolean = false
    private var lastHudHandId: Long = -1L
    private var hudRefreshJob: Job? = null

    fun applyRemoteConfig(config: com.example.clubpoker.data.RemoteConfig) {
        ws.applyRemoteConfig(config)
        val wasEnabled = statsEnabled
        statsEnabled = config.stats.enabled
        if (!wasEnabled && statsEnabled) {
            refreshTableHud()
        } else if (!statsEnabled && _uiState.value.tableHud != null) {
            _uiState.update { it.copy(tableHud = null) }
        }
    }

    fun refreshTableHud() {
        if (!statsEnabled) return
        val st = _uiState.value
        val target = st.numericTableId?.toString() ?: st.tableIdOrCode.takeIf { it.isNotBlank() } ?: return
        hudRefreshJob?.cancel()
        hudRefreshJob = viewModelScope.launch {
            api.getTableHud(session.serverUrl, currentToken(), target)
                .onSuccess { hud ->
                    _uiState.update { cur -> cur.copy(tableHud = hud) }
                }
        }
    }

    fun updatePlayerNoteInHud(targetUserId: Long, note: com.example.clubpoker.data.PlayerNote) {
        _uiState.update { st ->
            val hud = st.tableHud ?: return@update st
            val updatedPlayers = hud.players.map { p ->
                if (p.userId == targetUserId) p.copy(note = note) else p
            }
            st.copy(tableHud = hud.copy(players = updatedPlayers))
        }
    }

    suspend fun getStatsEntitlement(): Result<com.example.clubpoker.data.StatsEntitlement> =
        api.getStatsEntitlement(session.serverUrl, currentToken())

    suspend fun getWalletCentiCredits(): Result<Long> =
        api.getWalletCentiCredits(session.serverUrl, currentToken()).also { res ->
            res.onSuccess { balance ->
                _uiState.update { st -> st.copy(refillWalletCenti = balance) }
            }
        }

    suspend fun startStatsTrial(): Result<com.example.clubpoker.data.TrialActivationResponse> =
        api.startStatsTrial(session.serverUrl, currentToken()).also { res ->
            if (res.isSuccess) refreshTableHud()
        }

    suspend fun redeemStatsPass(
        passKind: String,
        idempotencyKey: String,
    ): Result<com.example.clubpoker.data.RedeemStatsPassResponse> =
        api.redeemStatsPass(session.serverUrl, currentToken(), passKind, idempotencyKey).also { res ->
            res.onSuccess { redeemed ->
                _uiState.update { st -> st.copy(refillWalletCenti = redeemed.balanceAfterCenti) }
                refreshTableHud()
            }
        }

    suspend fun getOpponentIntel(
        targetUserId: Long,
        clubId: Long?,
        variant: String?,
    ): Result<com.example.clubpoker.data.OpponentIntelResponse> =
        api.getPlayerIntel(session.serverUrl, currentToken(), targetUserId, clubId, variant)

    suspend fun saveOpponentNote(
        targetUserId: Long,
        colorTag: String,
        noteText: String?,
    ): Result<com.example.clubpoker.data.UpsertNoteResponse> =
        api.savePlayerNote(session.serverUrl, currentToken(), targetUserId, colorTag, noteText).also { res ->
            res.onSuccess { saved ->
                updatePlayerNoteInHud(
                    targetUserId,
                    com.example.clubpoker.data.PlayerNote(
                        colorTag = saved.colorTag,
                        noteText = saved.noteText,
                        updatedAtMs = saved.updatedAtMs,
                    ),
                )
            }
        }

    init {
        viewModelScope.launch {
            ws.connectionState.collect { conn ->
                if (conn != WsConnectionState.CONNECTED) {
                    awaitingReconnectSync = true
                    pendingActionTimeoutJob?.cancel()
                    pendingActionTimeoutJob = null
                }
                _uiState.update { st ->
                    if (conn != WsConnectionState.CONNECTED) {
                        st.copy(connectionState = conn, pendingActionMsgId = null)
                    } else {
                        st.copy(connectionState = conn)
                    }
                }
            }
        }
        viewModelScope.launch {
            ws.disconnectKind.collect { kind ->
                _uiState.update { it.copy(disconnectKind = kind) }
            }
        }
        viewModelScope.launch {
            ws.rttMs.collect { rtt ->
                _uiState.update { it.copy(rttMs = rtt) }
            }
        }
        viewModelScope.launch {
            ws.networkQuality.collect { quality ->
                _uiState.update { it.copy(networkQualityOverride = quality) }
            }
        }
        viewModelScope.launch {
            ws.tableNotFound.collect { notFound ->
                if (notFound) {
                    _uiState.update { st ->
                        st.copy(
                            tableNotFound = true,
                            tableLoadError = if (st.isQuickSeat) "This Quick Seat table has ended." else "This table has ended.",
                        )
                    }
                    ws.disconnect()
                    onTableUnavailable()
                }
            }
        }
        viewModelScope.launch {
            ws.envelopes.collect { env ->
                val ceremonyPayload = env.payload as? ServerPayload.SeedCeremony
                if (ceremonyPayload != null) {
                    val resp = seedCeremonyResponder.onEvent(ceremonyPayload.event)
                    when (resp) {
                        is SeedCeremonyResponse.Commit -> ws.sendSeedCommit(resp.handId, resp.clientCommit)
                        is SeedCeremonyResponse.Reveal -> ws.sendSeedReveal(resp.handId, resp.clientSecret)
                        null -> Unit
                    }
                    _uiState.update { TableStateReducer.recordSeedCeremony(it, ceremonyPayload.event, resp) }
                    return@collect
                }
                val prevBanner = _uiState.value.noticeBanner
                val prevNumericId = _uiState.value.numericTableId
                val prevHandId = _uiState.value.handId
                val prevPreviewId = _uiState.value.latestChatPreview?.id
                _uiState.update { TableStateReducer.reduce(it, env) }
                val after = _uiState.value
                val resolvedId = after.numericTableId
                if (resolvedId != null && prevNumericId == null) {
                    onResolvedTableInfo(resolvedId, after.tableName, after.roomCode)
                    if (statsEnabled) refreshTableHud()
                }
                if (statsEnabled && after.handId > 0L && after.handId != prevHandId && after.handId != lastHudHandId) {
                    lastHudHandId = after.handId
                    refreshTableHud()
                }
                if (after.tableTerminated) {
                    ws.disconnect()
                    onTableUnavailable()
                }
                val modNotice = (env.payload as? ServerPayload.Notice)?.notice as? SessionNotice.Moderation
                if (modNotice != null && modNotice.message.contains("co-host", ignoreCase = true)) {
                    loadTableMetadata()
                }
                if (_uiState.value.pendingActionMsgId == null) {
                    pendingActionTimeoutJob?.cancel()
                    pendingActionTimeoutJob = null
                }
                val nextBanner = _uiState.value.noticeBanner
                if (nextBanner != null && nextBanner != prevBanner) {
                    noticeJob?.cancel()
                    noticeJob = viewModelScope.launch {
                        delay(4_000L)
                        _uiState.update { st -> if (st.noticeBanner == nextBanner) st.copy(noticeBanner = null) else st }
                    }
                }

                if (after.tableTerminated || after.takenOverByOtherDevice) {
                    awaitingReconnectSync = false
                    if (after.queuedOfflineAction != null) {
                        _uiState.update { it.copy(queuedOfflineAction = null) }
                    }
                } else if (env.payload is ServerPayload.Snapshot || env.payload is ServerPayload.Delta) {
                    if (after.connectionState == WsConnectionState.CONNECTED) {
                        val queued = after.queuedOfflineAction
                        if (queued != null && (awaitingReconnectSync || env.payload is ServerPayload.Snapshot)) {
                            awaitingReconnectSync = false
                            _uiState.update { it.copy(queuedOfflineAction = null) }
                            when (val resolution = evaluateQueuedOfflineAction(queued, after)) {
                                QueuedActionResolution.Send -> {
                                    val msgId = ws.sendPlayerAction(
                                        queued.handId,
                                        queued.turnToken,
                                        queued.kind,
                                        queued.amount,
                                    )
                                    if (msgId != null) {
                                        _uiState.update { it.copy(pendingActionMsgId = msgId) }
                                        startPendingActionTimeout(msgId)
                                        showTransientNotice("Reconnected — sent ${queued.label}")
                                    } else {
                                        awaitingReconnectSync = true
                                        _uiState.update { it.copy(queuedOfflineAction = queued) }
                                    }
                                }
                                is QueuedActionResolution.Discard -> {
                                    showTransientNotice(resolution.reasonMessage)
                                }
                            }
                        }
                    }
                }

                // Auto-clear action badge after 2.6s when an ActionApplied arrives
                val actionKindDelta = (env.payload as? ServerPayload.Delta)?.delta?.kind as? TableDeltaKind.Action
                if (actionKindDelta != null) {
                    val actSeat = actionKindDelta.event.seat
                    _actionEffectEvents.tryEmit(Triple(actSeat, actionKindDelta.event.actionKind, actionKindDelta.event.amount))
                    val badgeSeq = _uiState.value.seatActionBadges[actSeat]?.seq
                    if (badgeSeq != null) {
                        actionBadgeJobs.remove(actSeat)?.cancel()
                        actionBadgeJobs[actSeat] = viewModelScope.launch {
                            delay(2_600L)
                            _uiState.update { st ->
                                val cur = st.seatActionBadges[actSeat]
                                if (cur != null && cur.seq == badgeSeq) {
                                    st.copy(seatActionBadges = st.seatActionBadges - actSeat)
                                } else {
                                    st
                                }
                            }
                            actionBadgeJobs.remove(actSeat)
                        }
                    }
                }

                // Auto-clear overhead seat chat/reaction bubble after 3s
                val chatKind = (env.payload as? ServerPayload.Delta)?.delta?.kind as? TableDeltaKind.Chat
                if (chatKind != null && chatKind.event.content != null) {
                    val seat = chatKind.event.senderSeat
                    reactionJobs.remove(seat)?.cancel()
                    reactionJobs[seat] = viewModelScope.launch {
                        delay(3_000L)
                        _uiState.update { st -> st.copy(seatReactions = st.seatReactions - seat) }
                        reactionJobs.remove(seat)
                    }
                }

                // Auto-clear incoming text chat preview pill after 3.5s
                val nextPreview = _uiState.value.latestChatPreview
                if (nextPreview != null && nextPreview.id != prevPreviewId) {
                    chatPreviewJob?.cancel()
                    chatPreviewJob = viewModelScope.launch {
                        delay(3_500L)
                        _uiState.update { st ->
                            if (st.latestChatPreview?.id == nextPreview.id) {
                                st.copy(latestChatPreview = null)
                            } else {
                                st
                            }
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            ws.tournamentEvents.collect { envelope ->
                val prevAnnouncementId = _uiState.value.tournamentAnnouncement?.id
                _uiState.update { st ->
                    TableStateReducer.reduceTournamentEvent(st, envelope, currentSession().userId)
                }
                val afterAnnouncement = _uiState.value.tournamentAnnouncement
                if (afterAnnouncement != null && afterAnnouncement.id != prevAnnouncementId) {
                    tournamentAnnouncementJob?.cancel()
                    tournamentAnnouncementJob = viewModelScope.launch {
                        delay(6_000L)
                        _uiState.update { st ->
                            if (st.tournamentAnnouncement?.id == afterAnnouncement.id) {
                                st.copy(tournamentAnnouncement = null)
                            } else st
                        }
                    }
                }
                when (val ev = envelope.event) {
                    is com.example.clubpoker.data.TournamentWsEvent.BreakEnded,
                    is com.example.clubpoker.data.TournamentWsEvent.BreakStarted,
                    is com.example.clubpoker.data.TournamentWsEvent.Finished -> refreshTournamentLobby()
                    is com.example.clubpoker.data.TournamentWsEvent.Eliminated -> {
                        if (ev.userId == currentSession().userId) {
                            refreshTournamentLobby()
                        }
                    }
                    else -> Unit
                }
            }
        }
        startCountdownTicker()
        loadTableMetadata()
        val initialJwt = currentToken()
        ws.connect(session.serverUrl, tableIdOrCode, initialJwt, wsTokenProvider)
    }

    fun refreshTableMetadata() {
        loadTableMetadata()
    }

    private fun loadTableMetadata() {
        val idOrCode = _uiState.value.tableIdOrCode
        viewModelScope.launch {
            api.getTableView(session.serverUrl, currentToken(), idOrCode)
                .onSuccess { detail ->
                    val resolvedName = detail.tableName.ifBlank { _uiState.value.tableName }
                    _uiState.update { st ->
                        st.copy(
                            numericTableId = detail.tableId,
                            ownerId = detail.ownerId,
                            clubId = detail.clubId,
                            canTerminate = detail.canTerminate,
                            serverCanManageFloor = detail.canManageFloor,
                            serverCanManageCoHosts = detail.canManageCoHosts,
                            coHostUserIds = detail.coHostUserIds.toSet(),
                            launchedByUserId = detail.launchedByUserId.takeIf { it > 0L },
                            launchedByName = detail.launchedByName?.takeIf { it.isNotBlank() },
                            clubManagerUserIds = detail.clubManagerUserIds.toSet(),
                            isQuickSeat = detail.isQuickSeat,
                            minBuyin = detail.minBuyin.coerceAtLeast(1L),
                            maxBuyin = detail.maxBuyin.coerceAtLeast(detail.minBuyin.coerceAtLeast(1L)),
                            roomCode = detail.roomCode ?: st.roomCode,
                            tableName = resolvedName,
                            smallBlind = detail.smallBlind,
                            bigBlind = detail.bigBlind,
                            maxSeats = detail.maxSeats.coerceAtLeast(2),
                            tournamentId = detail.tournamentId ?: st.tournamentId,
                            tournamentName = detail.tournamentName ?: st.tournamentName,
                            isTournamentMode = detail.isTournamentMode || st.isTournamentMode || detail.tournamentId != null,
                            tournamentClubId = if (detail.isTournamentMode || detail.tournamentId != null) detail.clubId ?: st.tournamentClubId else st.tournamentClubId,
                            tableLoadError = null,
                        )
                    }
                    if (!detail.isQuickSeat) {
                        onResolvedTableInfo(detail.tableId, resolvedName, detail.roomCode ?: _uiState.value.roomCode)
                    }
                    if ((detail.isTournamentMode || detail.tournamentId != null) && detail.clubId != null && detail.tournamentId != null) {
                        refreshTournamentLobby(detail.clubId, detail.tournamentId)
                    }
                    if (statsEnabled) {
                        refreshTableHud()
                    }
                }
                .onFailure { err ->
                    val raw = err.message.orEmpty()
                    val isNotFound = raw.contains("404") ||
                        raw.contains("not_found", ignoreCase = true) ||
                        raw.contains("table not found", ignoreCase = true)
                    val isMissingOrForbidden = isNotFound ||
                        raw.contains("403") ||
                        raw.contains("forbidden", ignoreCase = true)
                    val friendly = when {
                        isNotFound ->
                            if (_uiState.value.isQuickSeat) "This Quick Seat table has ended." else "This table has ended."
                        raw.contains("403") || raw.contains("forbidden", ignoreCase = true) ->
                            "You do not have access to this table."
                        else -> com.example.clubpoker.data.formatUserFriendlyError(raw).ifBlank { "Unable to load table details." }
                    }
                    _uiState.update { it.copy(tableLoadError = friendly, tableNotFound = isNotFound) }
                    if (isMissingOrForbidden) {
                        ws.disconnect()
                        onTableUnavailable()
                    }
                }
        }
    }

    fun retryConnection() {
        _uiState.update { it.copy(tableLoadError = null, tableNotFound = false, takenOverByOtherDevice = false) }
        loadTableMetadata()
        val currentJwt = currentToken()
        ws.connect(session.serverUrl, _uiState.value.tableIdOrCode, currentJwt, wsTokenProvider)
    }

    /**
     * Triggered when the Android activity resumes from background or screen lock.
     * Immediately reconnects/resyncs if the socket dropped or went stale while backgrounded.
     */
    fun onAppResumed() {
        val st = _uiState.value
        if (st.tableTerminated || st.tableNotFound || st.takenOverByOtherDevice || st.tableLoadError != null) return
        if (st.connectionState != WsConnectionState.CONNECTED) {
            _uiState.update { it.copy(rttMs = 0) }
        }
        ws.reconnectIfDisconnectedOrStale()
        loadTableMetadata()
    }

    private fun startCountdownTicker() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(250L)
                _uiState.update { st ->
                    val canTickTournament = st.inTournamentMode && st.tournamentHud != null
                    if (st.connectionState != WsConnectionState.CONNECTED && !canTickTournament) {
                        st
                    } else {
                        TableStateReducer.advanceTimersTick(st, 250)
                    }
                }
            }
        }
    }

    fun refreshTournamentLobby(
        clubIdOverride: Long? = null,
        tournamentIdOverride: Long? = null,
    ) {
        val st = _uiState.value
        val cid = clubIdOverride ?: st.tournamentClubId ?: st.clubId ?: return
        val tid = tournamentIdOverride ?: st.tournamentId ?: return
        viewModelScope.launch {
            api.getTournamentLobby(session.serverUrl, currentToken(), cid, tid)
                .onSuccess { lobby ->
                    _uiState.update { cur -> TableStateReducer.reduceTournamentLobby(cur, lobby) }
                }
        }
    }

    fun consumeTournamentMove() {
        _uiState.update { it.copy(tournamentPendingMove = null) }
    }

    fun dismissTournamentAnnouncement() {
        tournamentAnnouncementJob?.cancel()
        _uiState.update { it.copy(tournamentAnnouncement = null) }
    }

    fun dismissTournamentEliminated() {
        _uiState.update { it.copy(tournamentEliminatedEvent = null) }
    }

    fun dismissTournamentFinished() {
        _uiState.update { it.copy(tournamentFinishedEvent = null) }
    }

    fun joinClubFromTournament(clubId: Long, tournamentId: Long) {
        viewModelScope.launch {
            api.joinClubFromTournament(session.serverUrl, currentToken(), clubId, tournamentId)
                .onSuccess { summary ->
                    val norm = if (summary.status.equals("Active", ignoreCase = true)) "active" else "pending"
                    _uiState.update { cur ->
                        cur.copy(
                            tournamentClubMembershipStatus = norm,
                            noticeBanner = if (norm == "active") {
                                "Welcome to ${summary.name}!"
                            } else {
                                "Join request sent to ${summary.name}."
                            },
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { cur ->
                        cur.copy(noticeBanner = err.userFriendlyMessage("Unable to join club"))
                    }
                }
        }
    }

    fun tournamentReenter() {
        val st = _uiState.value
        val cid = st.tournamentClubId ?: st.clubId ?: return
        val tid = st.tournamentId ?: return
        if (st.tournamentActionBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(tournamentActionBusy = true) }
            api.reenterTournament(session.serverUrl, currentToken(), cid, tid)
                .onSuccess { lobby ->
                    _uiState.update { cur ->
                        val updated = TableStateReducer.reduceTournamentLobby(cur, lobby)
                            .copy(tournamentActionBusy = false, tournamentEliminatedEvent = null)
                        val newTid = lobby.myEntry?.tableId
                        if (newTid != null && newTid != cur.numericTableId) {
                            updated.copy(
                                tournamentPendingMove = com.example.clubpoker.data.TournamentWsEvent.TableMoved(
                                    userId = currentSession().userId,
                                    fromTableId = cur.numericTableId ?: 0L,
                                    fromSeat = cur.heroSeat?.seat ?: 0,
                                    toTableId = newTid,
                                    toTableNumber = lobby.tables.firstOrNull { it.tableId == newTid }?.tableNumber ?: 1,
                                    toSeat = lobby.myEntry.seatIdx ?: 0,
                                    stackChips = lobby.myEntry.stackChips,
                                    isFinalTable = lobby.tables.firstOrNull { it.tableId == newTid }?.isFinalTable == true,
                                    reason = "reentry",
                                ),
                            )
                        } else updated
                    }
                    showTransientNotice("Re-entered tournament!")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(tournamentActionBusy = false) }
                    showTransientNotice(err.userFriendlyMessage("Could not re-enter tournament"))
                }
        }
    }

    fun tournamentRebuy() {
        val st = _uiState.value
        val cid = st.tournamentClubId ?: st.clubId ?: return
        val tid = st.tournamentId ?: return
        if (st.tournamentActionBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(tournamentActionBusy = true) }
            api.rebuyTournament(session.serverUrl, currentToken(), cid, tid)
                .onSuccess { lobby ->
                    _uiState.update { cur ->
                        TableStateReducer.reduceTournamentLobby(cur, lobby)
                            .copy(tournamentActionBusy = false, tournamentEliminatedEvent = null)
                    }
                    showTransientNotice("Rebuy applied!")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(tournamentActionBusy = false) }
                    showTransientNotice(err.userFriendlyMessage("Rebuy unavailable"))
                }
        }
    }

    fun tournamentAddon() {
        val st = _uiState.value
        val cid = st.tournamentClubId ?: st.clubId ?: return
        val tid = st.tournamentId ?: return
        if (st.tournamentActionBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(tournamentActionBusy = true) }
            api.addonTournament(session.serverUrl, currentToken(), cid, tid)
                .onSuccess { lobby ->
                    _uiState.update { cur ->
                        TableStateReducer.reduceTournamentLobby(cur, lobby)
                            .copy(tournamentActionBusy = false)
                    }
                    showTransientNotice("Add-on applied!")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(tournamentActionBusy = false) }
                    showTransientNotice(err.userFriendlyMessage("Add-on unavailable"))
                }
        }
    }

    fun dismissNotice() {
        noticeJob?.cancel()
        _uiState.update { it.copy(noticeBanner = null) }
    }

    fun showNotice(message: String) {
        showTransientNotice(message)
    }

    private fun showTransientNotice(raw: String) {
        val clean = formatFriendlyError(raw)
        noticeJob?.cancel()
        _uiState.update { it.copy(noticeBanner = clean) }
        noticeJob = viewModelScope.launch {
            delay(4_000L)
            _uiState.update { st -> if (st.noticeBanner == clean) st.copy(noticeBanner = null) else st }
        }
    }

    companion object {
        fun formatFriendlyError(raw: String): String = when {
            raw.contains("SeatOccupied", ignoreCase = true) ->
                "That seat is already taken."
            raw.contains("PlayerAlreadySeated", ignoreCase = true) ||
                raw.contains("AlreadySeated", ignoreCase = true) ->
                "You are already seated at this table."
            raw.contains("HandInProgress", ignoreCase = true) ->
                "A hand is already in progress."
            raw.contains("NotEnoughPlayers", ignoreCase = true) ||
                raw.contains("InsufficientPlayers", ignoreCase = true) ->
                "Need at least 2 players to deal."
            raw.contains("InvalidBuyin", ignoreCase = true) ->
                "Buy-in is outside the table limits."
            else -> com.example.clubpoker.data.formatUserFriendlyError(raw)
        }
    }

    fun recordLastBuyInAmount(amount: Long) {
        if (amount <= 0L) return
        _uiState.update { it.copy(lastBuyInAmount = amount) }
    }

    fun seatAt(seatIndex: Int, buyin: Long) {
        if (_uiState.value.heroSeat != null) return
        viewModelScope.launch {
            api.seatPlayer(
                baseUrl = session.serverUrl,
                authJwt = currentToken(),
                tableIdOrCode = _uiState.value.tableIdOrCode,
                seat = seatIndex,
                buyin = buyin,
                displayName = session.displayName,
            ).onSuccess { res ->
                if (buyin > 0L) {
                    _uiState.update { it.copy(lastBuyInAmount = buyin) }
                }
                if (res.pendingApproval) {
                    showTransientNotice("Buy-in request sent to host for approval")
                }
            }.onFailure { err ->
                showTransientNotice(err.userFriendlyMessage("Failed to sit down"))
            }
        }
    }

    fun standUp() {
        viewModelScope.launch {
            api.standUp(session.serverUrl, currentToken(), _uiState.value.tableIdOrCode)
                .onFailure { err ->
                    showTransientNotice(err.userFriendlyMessage("Failed to stand up"))
                }
        }
    }

    fun topUp(amount: Long) {
        val priorStack = _uiState.value.heroSeat?.stack ?: 0L
        viewModelScope.launch {
            api.topUpAtTable(
                baseUrl = session.serverUrl,
                authJwt = currentToken(),
                tableIdOrCode = _uiState.value.tableIdOrCode,
                amount = amount,
            ).onSuccess { res ->
                val targetBuyIn = if (priorStack <= 0L) {
                    amount
                } else {
                    (priorStack + amount).coerceAtMost(_uiState.value.maxBuyin.coerceAtLeast(priorStack + amount))
                }
                if (targetBuyIn > 0L) {
                    _uiState.update { it.copy(lastBuyInAmount = targetBuyIn) }
                }
                val msg = when {
                    res.pendingApproval -> "Reload request sent to host for approval"
                    res.pending -> "Queued +${res.amount} chips (added after this hand)"
                    else -> "Added +${res.amount} chips to your stack"
                }
                showTransientNotice(msg)
            }.onFailure { err ->
                showTransientNotice(err.userFriendlyMessage("Failed to top up chips"))
            }
        }
    }

    fun toggleSitOut(sittingOut: Boolean) {
        viewModelScope.launch {
            api.setSitOut(session.serverUrl, currentToken(), _uiState.value.tableIdOrCode, sittingOut)
                .onFailure { err ->
                    showTransientNotice(err.userFriendlyMessage("Failed to update sit-out"))
                }
        }
    }

    fun startHand() {
        viewModelScope.launch {
            api.startHand(session.serverUrl, currentToken(), _uiState.value.tableIdOrCode)
                .onFailure { err ->
                    showTransientNotice(err.userFriendlyMessage("Could not start hand"))
                }
        }
    }

    private fun startPendingActionTimeout(msgId: Long, timeoutMessage: String = "Action timed out") {
        pendingActionTimeoutJob?.cancel()
        pendingActionTimeoutJob = viewModelScope.launch {
            delay(5_000L)
            if (_uiState.value.pendingActionMsgId == msgId) {
                _uiState.update { it.copy(pendingActionMsgId = null) }
                showTransientNotice(timeoutMessage)
            }
        }
    }

    fun sendAction(kind: ActionKind, amount: Long = 0L) {
        val st = _uiState.value
        val msgId = ws.sendPlayerAction(st.handId, st.turnToken, kind, amount)
        if (msgId == null) {
            if (isQueueableTurnAction(kind) &&
                st.isHeroTurn &&
                st.handId > 0L &&
                st.turnToken > 0L &&
                !st.tableTerminated &&
                !st.isPaused
            ) {
                val queued = QueuedOfflineAction(
                    handId = st.handId,
                    turnToken = st.turnToken,
                    kind = kind,
                    amount = amount,
                    label = formatQueuedActionLabel(kind, amount, st),
                )
                awaitingReconnectSync = true
                _uiState.update { it.copy(queuedOfflineAction = queued) }
                showTransientNotice("Offline — queued ${queued.label}")
            } else {
                showTransientNotice("Not connected — action not sent")
            }
            return
        }
        awaitingReconnectSync = false
        _uiState.update { it.copy(pendingActionMsgId = msgId, queuedOfflineAction = null) }
        startPendingActionTimeout(msgId)
    }

    fun cancelQueuedOfflineAction() {
        if (_uiState.value.queuedOfflineAction == null) return
        awaitingReconnectSync = false
        _uiState.update { it.copy(queuedOfflineAction = null) }
        showTransientNotice("Queued action cancelled")
    }

    fun setPreAction(kind: PreActionKind, expectedBet: Long = 0L) {
        val st = _uiState.value
        val resolved = resolvePreActionToggle(st, kind, expectedBet) ?: return
        val (targetKind, targetBet) = resolved
        _uiState.update { it.copy(viewerPreAction = targetKind, viewerPreActionAmount = targetBet) }
        val msgId = ws.sendSetPreAction(
            handId = st.handId,
            kind = targetKind,
            expectedBet = targetBet,
        )
        if (msgId == null) {
            _uiState.update {
                it.copy(
                    viewerPreAction = st.viewerPreAction,
                    viewerPreActionAmount = st.viewerPreActionAmount,
                )
            }
            showTransientNotice("Not connected — pre-action not sent")
        }
    }

    fun activateTimebank() {
        val st = _uiState.value
        val hero = st.heroSeat ?: return
        if (!st.isHeroTurn || st.isDisconnectGrace || hero.timebankChips <= 0) {
            return
        }
        val msgId = ws.sendActivateTimebank(st.handId, st.turnToken)
        if (msgId == null) {
            showTransientNotice("Not connected — timebank not activated")
            return
        }
        _uiState.update { it.copy(pendingActionMsgId = msgId) }
        startPendingActionTimeout(msgId, "Timebank request timed out")
    }

    fun respondRit(accept: Boolean) {
        ws.sendRitResponse(_uiState.value.handId, accept)
        _uiState.update { it.copy(ritOffered = false) }
    }

    fun showCards(mask: ShowMask, customMask: Int = 0) {
        val currentState = _uiState.value
        val currentHandId = currentState.handId
        ws.sendShowCards(currentHandId, mask, customMask)
        val cardCount = (currentState.heroSeat?.holeCards?.size ?: 2).coerceIn(2, 5)
        val allMask = (1 shl cardCount) - 1
        val existingMask = if (currentState.showMuckDecidedHandId == currentHandId) currentState.showMuckCustomMask else 0
        val addedBits = when (mask) {
            ShowMask.MUCK -> 0
            ShowMask.BOTH -> allMask
            ShowMask.FIRST -> 0b0001
            ShowMask.SECOND -> 0b0010
            ShowMask.CUSTOM -> customMask
        }
        val nextMask = (existingMask or addedBits) and allMask
        val resolvedChoice = when {
            mask == ShowMask.MUCK -> ShowMask.MUCK
            nextMask == allMask -> ShowMask.BOTH
            else -> ShowMask.CUSTOM
        }
        val suffix = if (currentState.isTerminating) "Table closing..." else "Next hand dealing..."
        val shownLabels = (currentState.heroSeat?.holeCards ?: emptyList()).mapIndexedNotNull { idx, card ->
            if ((nextMask and (1 shl idx)) != 0) "${card.rankText}${card.suitSymbol}" else null
        }
        val banner = when {
            mask == ShowMask.MUCK -> "You mucked • $suffix"
            shownLabels.isNotEmpty() -> "Shown: ${shownLabels.joinToString(" ")} • $suffix"
            else -> "Cards shown • $suffix"
        }
        _uiState.update {
            it.copy(
                showMuckChoice = resolvedChoice,
                showMuckCustomMask = nextMask,
                showMuckDecidedHandId = currentHandId,
                lastActionBanner = banner,
            )
        }
    }

    fun requestRabbitHunt() {
        ws.sendRabbitHunt(_uiState.value.handId)
    }

    fun sendChatText(text: String) {
        ws.sendChatText(text)
    }

    fun sendChatReaction(reaction: PresetReaction) {
        ws.sendChatReaction(reaction.id)
    }

    fun setChatOpen(open: Boolean) {
        if (open) {
            chatPreviewJob?.cancel()
            chatPreviewJob = null
        }
        _uiState.update { st ->
            if (open) {
                st.copy(chatOpen = true, unreadChatCount = 0, latestChatPreview = null)
            } else {
                st.copy(chatOpen = false)
            }
        }
    }

    fun setChatMuted(muted: Boolean) {
        if (muted) {
            chatPreviewJob?.cancel()
            chatPreviewJob = null
        }
        _uiState.update { st ->
            if (muted) {
                st.copy(chatMuted = true, unreadChatCount = 0, latestChatPreview = null)
            } else {
                st.copy(chatMuted = false)
            }
        }
    }

    fun dismissChatPreview() {
        chatPreviewJob?.cancel()
        chatPreviewJob = null
        _uiState.update { it.copy(latestChatPreview = null) }
    }

    fun loadBlockedUsers() {
        viewModelScope.launch {
            api.listBlockedUsers(session.serverUrl, currentToken())
                .onSuccess { ids -> _blockedUserIds.value = ids.toSet() }
        }
    }

    fun blockUser(targetUserId: Long) {
        if (targetUserId <= 0L || targetUserId == session.userId) return
        viewModelScope.launch {
            api.blockUser(session.serverUrl, currentToken(), targetUserId)
                .onSuccess {
                    _blockedUserIds.update { it + targetUserId }
                    if (_uiState.value.latestChatPreview?.senderUserId == targetUserId) {
                        dismissChatPreview()
                    }
                }
        }
    }

    fun unblockAllUsers() {
        val targets = _blockedUserIds.value.toList()
        viewModelScope.launch {
            targets.forEach { uid ->
                api.unblockUser(session.serverUrl, currentToken(), uid)
            }
            _blockedUserIds.value = emptySet()
        }
    }

    fun reportChatMessage(item: ChatFeedItem) {
        viewModelScope.launch {
            api.submitAbuseReport(
                baseUrl = session.serverUrl,
                authJwt = currentToken(),
                targetUserId = item.senderUserId,
                tableId = _uiState.value.numericTableId,
                category = "abusive_chat",
                details = "Chat message from ${item.senderName}: ${item.text}",
            )
        }
    }

    fun pauseTable(paused: Boolean) {
        ws.sendFloorPause(paused, if (paused) "Paused by host" else "Resumed by host")
    }

    fun togglePause() {
        pauseTable(!_uiState.value.isPaused)
    }

    fun dismissLowCreditsAlert() {
        _uiState.update { st ->
            st.copy(lowCreditsAlert = st.lowCreditsAlert?.copy(dismissed = true))
        }
    }

    fun openRefillSheet() {
        if (!_uiState.value.isFundingOwner) return
        _uiState.update { st ->
            st.copy(
                refillSheetOpen = true,
                refillError = null,
            )
        }
        reloadRefillData()
    }

    fun closeRefillSheet() {
        if (_uiState.value.refillSubmitting) return
        _uiState.update { st ->
            st.copy(
                refillSheetOpen = false,
                refillError = null,
            )
        }
    }

    fun reloadRefillData() {
        if (!_uiState.value.isFundingOwner) return
        if (storeBilling != null && storeProducts.value.isEmpty()) {
            viewModelScope.launch {
                storeBilling.queryProductDetails()
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(refillLoading = true, refillError = null) }
            try {
                val (catalogRes, walletRes) = coroutineScope {
                    val cat = async { api.getBillingCatalog(session.serverUrl, currentToken()) }
                    val wal = async { api.getWallet(session.serverUrl, currentToken()) }
                    cat.await() to wal.await()
                }
                val errMsg = catalogRes.exceptionOrNull()?.message
                    ?: walletRes.exceptionOrNull()?.message
                _uiState.update { st ->
                    st.copy(
                        refillCatalog = catalogRes.getOrNull() ?: st.refillCatalog,
                        refillWalletCenti = walletRes.getOrNull()?.balanceCentiCredits ?: st.refillWalletCenti,
                        refillLoading = false,
                        refillError = errMsg?.let { formatBillingErrorMessage(it) },
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { st ->
                    st.copy(
                        refillLoading = false,
                        refillError = formatBillingErrorMessage(e.message),
                    )
                }
            }
        }
    }

    fun purchaseRefillPack(pack: CreditPackItem, activity: Activity? = null) {
        val st = _uiState.value
        if (!st.isFundingOwner || st.refillSubmitting) return
        val hasStoreProduct = storeProducts.value[pack.sku] != null
        val betaEnabled = ALLOW_DEV_BILLING_OPTIONS && (st.refillCatalog?.betaPurchaseEnabled == true)
        when (resolvePurchaseMode(hasStoreProduct = hasStoreProduct, betaPurchaseEnabled = betaEnabled)) {
            PurchaseMode.StoreIap -> {
                val billing = storeBilling
                if (activity == null || billing == null) {
                    if (betaEnabled) {
                        executeBetaRefillPurchase(pack)
                    } else {
                        _uiState.update {
                            it.copy(refillError = "Google Play Billing is unavailable in this context.")
                        }
                    }
                    return
                }
                viewModelScope.launch {
                    _uiState.update { it.copy(refillSubmitting = true, refillError = null) }
                    when (val result = billing.launchPurchase(activity, currentSession(), pack.sku)) {
                        is StorePurchaseResult.Success -> {
                            val res = result.response
                            val msg = if (res.alreadyProcessed) {
                                "${pack.title} already credited • Balance: ${formatCredits(res.newBalanceCentiCredits)} cr"
                            } else {
                                "Added +${formatCredits(res.creditedCentiCredits)} Credits • Balance: ${formatCredits(res.newBalanceCentiCredits)} cr"
                            }
                            handleRefillSuccess(res.newBalanceCentiCredits, msg)
                        }
                        StorePurchaseResult.Cancelled -> {
                            _uiState.update { it.copy(refillSubmitting = false) }
                        }
                        StorePurchaseResult.Pending -> {
                            _uiState.update { it.copy(refillSubmitting = false, refillError = null) }
                            showTransientNotice("Purchase pending Google Play confirmation.")
                        }
                        StorePurchaseResult.Unavailable -> {
                            if (betaEnabled) {
                                runBetaRefillPurchaseSuspended(pack)
                            } else {
                                _uiState.update {
                                    it.copy(
                                        refillSubmitting = false,
                                        refillError = "Google Play Billing is unavailable on this device.",
                                    )
                                }
                            }
                        }
                        is StorePurchaseResult.Error -> {
                            _uiState.update {
                                it.copy(
                                    refillSubmitting = false,
                                    refillError = formatBillingErrorMessage(result.message),
                                )
                            }
                        }
                    }
                }
            }
            PurchaseMode.BetaSandbox -> {
                if (ALLOW_DEV_BILLING_OPTIONS) executeBetaRefillPurchase(pack)
            }
            PurchaseMode.Unavailable -> {
                _uiState.update {
                    it.copy(refillError = "In-app purchases are currently unavailable on this device.")
                }
            }
        }
    }

    private fun executeBetaRefillPurchase(pack: CreditPackItem) {
        viewModelScope.launch {
            _uiState.update { it.copy(refillSubmitting = true, refillError = null) }
            runBetaRefillPurchaseSuspended(pack)
        }
    }

    private suspend fun runBetaRefillPurchaseSuspended(pack: CreditPackItem) {
        val idempotencyKey = refillIdempotencyTracker.keyForAttempt(pack.sku)
        api.purchaseCreditPack(
            serverUrl = session.serverUrl,
            token = currentToken(),
            productSku = pack.sku,
            idempotencyKey = idempotencyKey,
        ).onSuccess { res ->
            refillIdempotencyTracker.markResolved(pack.sku)
            val msg = if (res.alreadyProcessed) {
                "${pack.title} already credited • Balance: ${formatCredits(res.newBalanceCentiCredits)} cr"
            } else {
                "Added +${formatCredits(res.creditedCentiCredits)} Credits • Balance: ${formatCredits(res.newBalanceCentiCredits)} cr"
            }
            handleRefillSuccess(res.newBalanceCentiCredits, msg)
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    refillSubmitting = false,
                    refillError = formatBillingErrorMessage(err.message),
                )
            }
        }
    }

    fun redeemRefillPromo(rawCode: String, allowRemotePromo: Boolean = false) {
        if (!ALLOW_DEV_BILLING_OPTIONS && !allowRemotePromo) return
        val st = _uiState.value
        if (!st.isFundingOwner || st.refillSubmitting) return
        val validationErr = validatePromoCodeInput(rawCode)
        if (validationErr != null) {
            _uiState.update { it.copy(refillError = validationErr) }
            return
        }
        val normalized = normalizePromoCodeInput(rawCode)
        viewModelScope.launch {
            _uiState.update { it.copy(refillSubmitting = true, refillError = null) }
            api.redeemPromoCode(
                serverUrl = session.serverUrl,
                token = currentToken(),
                code = normalized,
            ).onSuccess { res ->
                val msg = "Redeemed ${res.code}: +${formatCredits(res.creditedCentiCredits)} cr • Balance: ${formatCredits(res.newBalanceCentiCredits)} cr"
                handleRefillSuccess(res.newBalanceCentiCredits, msg)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        refillSubmitting = false,
                        refillError = formatBillingErrorMessage(err.message),
                    )
                }
            }
        }
    }

    private fun handleRefillSuccess(newBalanceCenti: Long, message: String) {
        val shouldResume = _uiState.value.let { it.isPaused && it.pausedZeroBalance }
        _uiState.update { st ->
            st.copy(
                refillWalletCenti = newBalanceCenti,
                lowCreditsAlert = null,
                refillSheetOpen = false,
                refillSubmitting = false,
                refillError = null,
            )
        }
        showTransientNotice(message)
        if (shouldResume) {
            ws.sendFloorPause(false, "Resumed after credit refill")
        }
    }

    fun queueBombPot() {
        val ante = (_uiState.value.bigBlind * 2).coerceAtLeast(20L)
        queueBombPot(ante = ante, doubleBoard = true)
    }

    fun queueBombPot(ante: Long, doubleBoard: Boolean) {
        ws.sendFloorBombPot(ante = ante.coerceAtLeast(1L), doubleBoard = doubleBoard)
        val suffix = if (doubleBoard) ", double-board PLO" else ""
        showTransientNotice("Bomb Pot queued (ante $ante$suffix)")
    }

    fun sendFloorCommand(command: FloorCommand) {
        val msgId = ws.sendFloorCommand(command)
        if (msgId == null) {
            showTransientNotice("Not connected — floor command not sent")
        }
    }

    fun kickPlayer(userId: Long, seat: Int, reason: String = "Removed by floor") {
        val msgId = ws.sendFloorKick(
            userId = userId,
            seat = seat,
            banFromClub = false,
            reason = reason.trim().ifBlank { "Removed by floor" },
        )
        if (msgId == null) {
            showTransientNotice("Not connected — could not remove player")
        } else {
            showTransientNotice("Removing Seat ${seat + 1} from table (can rejoin)")
        }
    }

    fun forceSitOut(userId: Long, seat: Int) {
        val msgId = ws.sendFloorForceSitOut(userId = userId, seat = seat)
        if (msgId == null) {
            showTransientNotice("Not connected — could not sit out player")
        } else {
            showTransientNotice("Sitting out Seat ${seat + 1}")
        }
    }

    fun adjustStack(seat: Int, delta: Long, reason: String = "Floor adjustment") {
        if (delta == 0L) return
        val msgId = ws.sendFloorAdjustStack(seat = seat, delta = delta, reason = reason)
        if (msgId == null) {
            showTransientNotice("Not connected — could not adjust stack")
        } else {
            val sign = if (delta > 0L) "+$delta" else "$delta"
            showTransientNotice("Stack adjustment ($sign) queued for Seat ${seat + 1}")
        }
    }

    fun approveBuyIn(requestId: String, userId: Long, amount: Long, approved: Boolean) {
        val msgId = ws.sendFloorApproveBuyIn(requestId = requestId, userId = userId, amount = amount, approved = approved)
        if (msgId == null) {
            showTransientNotice("Not connected — buy-in decision not sent")
        } else {
            showTransientNotice(if (approved) "Buy-in approved" else "Buy-in rejected")
        }
    }

    fun loadBuyinRequests() {
        val st = _uiState.value
        if (!st.canManageTable) return
        viewModelScope.launch {
            _uiState.update { it.copy(buyinRequestsLoading = true, buyinRequestsError = null) }
            api.listBuyinRequests(
                baseUrl = session.serverUrl,
                authJwt = currentToken(),
                tableIdOrCode = st.tableIdOrCode,
            ).onSuccess { list ->
                _uiState.update { cur ->
                    cur.copy(
                        buyinRequests = list,
                        pendingBuyinRequestCount = list.size,
                        buyinRequestsLoading = false,
                        buyinRequestsError = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        buyinRequestsLoading = false,
                        buyinRequestsError = err.userFriendlyMessage("Unable to load buy-in requests"),
                    )
                }
            }
        }
    }

    fun decideBuyinRequest(requestId: Long, approve: Boolean) {
        val st = _uiState.value
        if (!st.canManageTable || requestId in st.decidingBuyinRequestIds) return
        viewModelScope.launch {
            _uiState.update { cur ->
                cur.copy(decidingBuyinRequestIds = cur.decidingBuyinRequestIds + requestId)
            }
            api.decideBuyinRequest(
                baseUrl = session.serverUrl,
                authJwt = currentToken(),
                tableIdOrCode = st.tableIdOrCode,
                requestId = requestId,
                approve = approve,
            ).onSuccess { res ->
                _uiState.update { cur ->
                    val remaining = cur.buyinRequests.filterNot { it.requestId == requestId }
                    cur.copy(
                        buyinRequests = remaining,
                        pendingBuyinRequestCount = if (cur.buyinRequests.any { it.requestId == requestId }) {
                            remaining.size
                        } else {
                            (cur.pendingBuyinRequestCount - 1).coerceAtLeast(0)
                        },
                        decidingBuyinRequestIds = cur.decidingBuyinRequestIds - requestId,
                    )
                }
                val actionLabel = if (res.approved) "Approved" else "Declined"
                val kindLabel = if (res.kind.equals("reload", ignoreCase = true)) "reload" else "buy-in"
                showTransientNotice("$actionLabel $kindLabel (${res.amount} chips)")
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(decidingBuyinRequestIds = cur.decidingBuyinRequestIds - requestId)
                }
                showTransientNotice(err.userFriendlyMessage("Failed to process request"))
            }
        }
    }

    fun setCoHost(targetUserId: Long, promote: Boolean) {
        val st = _uiState.value
        if (!st.canManageCoHosts || targetUserId <= 0L || st.coHostBusyUserId == targetUserId) return
        viewModelScope.launch {
            _uiState.update { it.copy(coHostBusyUserId = targetUserId) }
            val result = if (promote) {
                api.addTableCoHost(session.serverUrl, currentToken(), st.tableIdOrCode, targetUserId)
            } else {
                api.removeTableCoHost(session.serverUrl, currentToken(), st.tableIdOrCode, targetUserId)
            }
            result.onSuccess { updatedIds ->
                _uiState.update { cur ->
                    cur.copy(
                        coHostUserIds = updatedIds.toSet(),
                        coHostBusyUserId = if (cur.coHostBusyUserId == targetUserId) null else cur.coHostBusyUserId,
                    )
                }
                showTransientNotice(if (promote) "Added Co-Host" else "Removed Co-Host")
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        coHostBusyUserId = if (cur.coHostBusyUserId == targetUserId) null else cur.coHostBusyUserId,
                    )
                }
                showTransientNotice(err.userFriendlyMessage("Failed to update Co-Host"))
            }
        }
    }

    fun toggleStraddle(enabled: Boolean) {
        val st = _uiState.value
        if (!st.straddleEnabled || st.heroSeat == null) return
        ws.sendPlayerAction(
            handId = st.handId,
            turnToken = st.turnToken,
            kind = ActionKind.POST_STRADDLE,
            amount = if (enabled) 1L else 0L,
        )
        _uiState.update { it.copy(heroStraddleOptIn = enabled) }
        showTransientNotice(if (enabled) "Auto-Straddle (2×BB) ON" else "Auto-Straddle OFF")
    }

    fun leaveQuickSeatTable() {
        val st = _uiState.value
        if (!st.isQuickSeat) return
        val target = st.numericTableId?.toString() ?: st.tableIdOrCode
        ws.disconnect()
        onTableUnavailable()
        viewModelScope.launch {
            api.terminateTable(session.serverUrl, currentToken(), target)
        }
    }

    fun reloadQuickSeatChips(amount: Long = 2000L) {
        if (!_uiState.value.isQuickSeat) return
        topUp(amount)
    }

    fun terminateTable(onTerminated: () -> Unit) {
        val target = _uiState.value.numericTableId?.toString() ?: _uiState.value.tableIdOrCode
        viewModelScope.launch {
            api.terminateTable(session.serverUrl, currentToken(), target)
                .onSuccess { resp ->
                    if (resp.terminated) {
                        ws.disconnect()
                        onTableUnavailable()
                        onTerminated()
                    } else {
                        _uiState.update {
                            it.copy(
                                isTerminating = true,
                                lastActionBanner = "Table closing after this hand",
                            )
                        }
                    }
                }
                .onFailure { err ->
                    val raw = err.message.orEmpty()
                    if (raw.contains("404") || raw.contains("not_found", ignoreCase = true) || raw.contains("table not found", ignoreCase = true)) {
                        ws.disconnect()
                        onTableUnavailable()
                        onTerminated()
                    } else {
                        showNotice(raw.ifBlank { "Failed to terminate table" })
                    }
                }
        }
    }

    fun updateTableRules(
        variant: String,
        smallBlind: Long,
        bigBlind: Long,
        ante: Long,
        minBuyin: Long,
        maxBuyin: Long,
        allowUtgStraddle: Boolean,
        allowMississippiStraddle: Boolean,
        requireBuyinApproval: Boolean,
        onComplete: (Result<String>) -> Unit,
    ) {
        val target = _uiState.value.numericTableId?.toString() ?: _uiState.value.tableIdOrCode
        viewModelScope.launch {
            val res = api.updateTableRules(
                serverUrl = session.serverUrl,
                token = currentToken(),
                tableIdOrCode = target,
                variant = variant,
                smallBlind = smallBlind,
                bigBlind = bigBlind,
                ante = ante,
                minBuyin = minBuyin,
                maxBuyin = maxBuyin,
                allowUtgStraddle = allowUtgStraddle,
                allowMississippiStraddle = allowMississippiStraddle,
                requireBuyinApproval = requireBuyinApproval,
            )
            res.onSuccess { msg -> showNotice(msg) }
            onComplete(res)
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        noticeJob?.cancel()
        pendingActionTimeoutJob?.cancel()
        chatPreviewJob?.cancel()
        tournamentAnnouncementJob?.cancel()
        reactionJobs.values.forEach { it.cancel() }
        reactionJobs.clear()
        actionBadgeJobs.values.forEach { it.cancel() }
        actionBadgeJobs.clear()
        ws.disconnect()
        super.onCleared()
    }
}

internal fun resolvePreActionToggle(
    state: TableUiState,
    kind: PreActionKind,
    expectedBet: Long = 0L,
): Pair<PreActionKind, Long>? {
    val toCall = (state.currentBet - (state.heroSeat?.streetBet ?: 0L)).coerceAtLeast(0L)
    val isSameNonStaleKind = kind == state.viewerPreAction &&
        (kind != PreActionKind.PRE_ACTION_CALL || state.viewerPreActionAmount >= state.currentBet)
    val isFoldAliasToggleOff = toCall > 0L && (
        (kind == PreActionKind.PRE_ACTION_FOLD && state.viewerPreAction == PreActionKind.PRE_ACTION_CHECK_OR_FOLD) ||
            (kind == PreActionKind.PRE_ACTION_CHECK_OR_FOLD && state.viewerPreAction == PreActionKind.PRE_ACTION_FOLD)
        )
    val isToggleOff = kind == PreActionKind.PRE_ACTION_NONE ||
        isSameNonStaleKind ||
        isFoldAliasToggleOff
    return if (isToggleOff) {
        PreActionKind.PRE_ACTION_NONE to 0L
    } else {
        if (!state.canShowPreActions()) return null
        val targetBet = if (kind == PreActionKind.PRE_ACTION_CALL) expectedBet else 0L
        kind to targetBet
    }
}
