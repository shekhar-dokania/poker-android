package com.example.clubpoker.ui.table

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.PokerWebSocketClient
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.WsConnectionState
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.ChatContent
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.ShowMask
import com.example.clubpoker.proto.TableDeltaKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
    private val onResolvedTableInfo: (numericTableId: Long, tableName: String) -> Unit = { _, _ -> },
) : ViewModel() {

    private val ws = PokerWebSocketClient(viewModelScope, api.httpClient)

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

    private var timerJob: Job? = null
    private var noticeJob: Job? = null
    private var pendingActionTimeoutJob: Job? = null
    private val reactionJobs = mutableMapOf<Int, Job>()

    init {
        viewModelScope.launch {
            ws.connectionState.collect { conn ->
                if (conn != WsConnectionState.CONNECTED) {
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
            ws.rttMs.collect { rtt ->
                _uiState.update { it.copy(rttMs = rtt) }
            }
        }
        viewModelScope.launch {
            ws.envelopes.collect { env ->
                val prevBanner = _uiState.value.noticeBanner
                val prevNumericId = _uiState.value.numericTableId
                _uiState.update { TableStateReducer.reduce(it, env) }
                val after = _uiState.value
                val resolvedId = after.numericTableId
                if (resolvedId != null && prevNumericId == null) {
                    onResolvedTableInfo(resolvedId, after.tableName)
                }
                if (after.tableTerminated) {
                    ws.disconnect()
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

                // Auto-clear action badge after 2.6s when an ActionApplied arrives
                val actionKindDelta = (env.payload as? ServerPayload.Delta)?.delta?.kind as? TableDeltaKind.Action
                if (actionKindDelta != null) {
                    val actSeat = actionKindDelta.event.seat
                    val badgeSeq = _uiState.value.seatActionBadges[actSeat]?.seq
                    if (badgeSeq != null) {
                        viewModelScope.launch {
                            delay(2_600L)
                            _uiState.update { st ->
                                val cur = st.seatActionBadges[actSeat]
                                if (cur != null && cur.seq == badgeSeq) {
                                    st.copy(seatActionBadges = st.seatActionBadges - actSeat)
                                } else {
                                    st
                                }
                            }
                        }
                    }
                }

                // Auto-clear reaction bubble after 3s ONLY when a PresetReaction arrives
                val chatKind = (env.payload as? ServerPayload.Delta)?.delta?.kind as? TableDeltaKind.Chat
                if (chatKind != null && chatKind.event.content is ChatContent.PresetReaction) {
                    val seat = chatKind.event.senderSeat
                    reactionJobs.remove(seat)?.cancel()
                    reactionJobs[seat] = viewModelScope.launch {
                        delay(3_000L)
                        _uiState.update { st -> st.copy(seatReactions = st.seatReactions - seat) }
                        reactionJobs.remove(seat)
                    }
                }
            }
        }
        startCountdownTicker()
        loadTableMetadata()
        ws.connect(session.serverUrl, tableIdOrCode, session.accessToken)
    }

    private fun loadTableMetadata() {
        val idOrCode = _uiState.value.tableIdOrCode
        viewModelScope.launch {
            api.getTableView(session.serverUrl, session.accessToken, idOrCode)
                .onSuccess { detail ->
                    val resolvedName = detail.tableName.ifBlank { _uiState.value.tableName }
                    _uiState.update { st ->
                        st.copy(
                            numericTableId = detail.tableId,
                            ownerId = detail.ownerId,
                            clubId = detail.clubId,
                            canTerminate = detail.canTerminate,
                            minBuyin = detail.minBuyin.coerceAtLeast(1L),
                            maxBuyin = detail.maxBuyin.coerceAtLeast(detail.minBuyin.coerceAtLeast(1L)),
                            roomCode = detail.roomCode ?: st.roomCode,
                            tableName = resolvedName,
                            smallBlind = detail.smallBlind,
                            bigBlind = detail.bigBlind,
                            maxSeats = detail.maxSeats.coerceAtLeast(2),
                            tableLoadError = null,
                        )
                    }
                    onResolvedTableInfo(detail.tableId, resolvedName)
                }
                .onFailure { err ->
                    val raw = err.message.orEmpty()
                    val isAuthOrMissing = raw.contains("404") ||
                        raw.contains("403") ||
                        raw.contains("not_found", ignoreCase = true) ||
                        raw.contains("forbidden", ignoreCase = true)
                    val friendly = when {
                        raw.contains("404") || raw.contains("not_found", ignoreCase = true) ->
                            "Table not found or no longer active."
                        raw.contains("403") || raw.contains("forbidden", ignoreCase = true) ->
                            "You do not have access to this table."
                        else -> raw.ifBlank { "Unable to load table details." }
                    }
                    _uiState.update { it.copy(tableLoadError = friendly) }
                    if (isAuthOrMissing) {
                        ws.disconnect()
                    }
                }
        }
    }

    fun retryConnection() {
        _uiState.update { it.copy(tableLoadError = null, takenOverByOtherDevice = false) }
        loadTableMetadata()
        ws.connect(session.serverUrl, _uiState.value.tableIdOrCode, session.accessToken)
    }

    private fun startCountdownTicker() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(250L)
                _uiState.update { st ->
                    if (st.actingSeat != null && st.turnRemainingMs > 0 && !st.isPaused) {
                        st.copy(turnRemainingMs = (st.turnRemainingMs - 250).coerceAtLeast(0))
                    } else {
                        st
                    }
                }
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
            else -> raw
        }
    }

    fun seatAt(seatIndex: Int, buyin: Long) {
        if (_uiState.value.heroSeat != null) return
        viewModelScope.launch {
            api.seatPlayer(
                baseUrl = session.serverUrl,
                authJwt = session.accessToken,
                tableIdOrCode = _uiState.value.tableIdOrCode,
                seat = seatIndex,
                buyin = buyin,
                displayName = session.displayName,
            ).onFailure { err ->
                showTransientNotice(err.message ?: "Failed to sit down")
            }
        }
    }

    fun standUp() {
        viewModelScope.launch {
            api.standUp(session.serverUrl, session.accessToken, _uiState.value.tableIdOrCode)
                .onFailure { err ->
                    showTransientNotice(err.message ?: "Failed to stand up")
                }
        }
    }

    fun topUp(amount: Long) {
        viewModelScope.launch {
            api.topUpAtTable(
                baseUrl = session.serverUrl,
                authJwt = session.accessToken,
                tableIdOrCode = _uiState.value.tableIdOrCode,
                amount = amount,
            ).onSuccess { res ->
                val msg = if (res.pending) {
                    "Queued +${res.amount} chips (added after this hand)"
                } else {
                    "Added +${res.amount} chips to your stack"
                }
                showTransientNotice(msg)
            }.onFailure { err ->
                showTransientNotice(err.message ?: "Failed to top up chips")
            }
        }
    }

    fun toggleSitOut(sittingOut: Boolean) {
        viewModelScope.launch {
            api.setSitOut(session.serverUrl, session.accessToken, _uiState.value.tableIdOrCode, sittingOut)
                .onFailure { err ->
                    showTransientNotice(err.message ?: "Failed to update sit-out")
                }
        }
    }

    fun startHand() {
        viewModelScope.launch {
            api.startHand(session.serverUrl, session.accessToken, _uiState.value.tableIdOrCode)
                .onFailure { err ->
                    showTransientNotice(err.message ?: "Could not start hand")
                }
        }
    }

    fun sendAction(kind: ActionKind, amount: Long = 0L) {
        val st = _uiState.value
        val msgId = ws.sendPlayerAction(st.handId, st.turnToken, kind, amount)
        if (msgId == null) {
            showTransientNotice("Not connected — action not sent")
            return
        }
        _uiState.update { it.copy(pendingActionMsgId = msgId) }
        pendingActionTimeoutJob?.cancel()
        pendingActionTimeoutJob = viewModelScope.launch {
            delay(5_000L)
            if (_uiState.value.pendingActionMsgId == msgId) {
                _uiState.update { it.copy(pendingActionMsgId = null) }
                showTransientNotice("Action timed out")
            }
        }
    }

    fun respondRit(accept: Boolean) {
        ws.sendRitResponse(_uiState.value.handId, accept)
        _uiState.update { it.copy(ritOffered = false) }
    }

    fun showCards(mask: ShowMask) {
        val currentHandId = _uiState.value.handId
        ws.sendShowCards(currentHandId, mask)
        val suffix = if (_uiState.value.isTerminating) "Table closing..." else "Next hand dealing..."
        val banner = if (mask == ShowMask.MUCK) {
            "You mucked • $suffix"
        } else {
            "Cards shown • $suffix"
        }
        _uiState.update {
            it.copy(
                showMuckChoice = mask,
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

    fun pauseTable(paused: Boolean) {
        ws.sendFloorPause(paused, if (paused) "Paused by host" else "Resumed by host")
    }

    fun togglePause() {
        pauseTable(!_uiState.value.isPaused)
    }

    fun queueBombPot() {
        val ante = (_uiState.value.bigBlind * 2).coerceAtLeast(20L)
        ws.sendFloorBombPot(ante = ante, doubleBoard = false)
        showTransientNotice("Bomb Pot queued (ante $ante)")
    }

    fun terminateTable(onTerminated: () -> Unit) {
        val target = _uiState.value.numericTableId?.toString() ?: _uiState.value.tableIdOrCode
        viewModelScope.launch {
            api.terminateTable(session.serverUrl, session.accessToken, target)
                .onSuccess { resp ->
                    if (resp.terminated) {
                        ws.disconnect()
                        onTerminated()
                    } else {
                        _uiState.update {
                            it.copy(
                                isTerminating = true,
                                lastActionBanner = "Table closing after this hand",
                            )
                        }
                        showNotice("Table will terminate once the current hand finishes.")
                    }
                }
                .onFailure { err ->
                    showNotice(err.message ?: "Failed to terminate table")
                }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        noticeJob?.cancel()
        pendingActionTimeoutJob?.cancel()
        reactionJobs.values.forEach { it.cancel() }
        reactionJobs.clear()
        ws.disconnect()
        super.onCleared()
    }
}
