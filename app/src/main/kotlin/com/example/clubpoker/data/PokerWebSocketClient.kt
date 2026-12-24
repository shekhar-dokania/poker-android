package com.example.clubpoker.data

import android.util.Log
import com.example.clubpoker.proto.ActionKind
import com.example.clubpoker.proto.FloorCommand
import com.example.clubpoker.proto.PreActionKind
import com.example.clubpoker.proto.ProtoCodec
import com.example.clubpoker.proto.ServerEnvelope
import com.example.clubpoker.proto.ServerPayload
import com.example.clubpoker.proto.SessionNotice
import com.example.clubpoker.proto.ShowMask
import com.example.clubpoker.proto.SignalQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

enum class WsConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
}

enum class WsDisconnectKind {
    NONE,
    LOCAL_NETWORK,
    SERVER_OUTAGE,
}

data class NetworkQualitySnapshot(
    val rttMs: Int,
    val jitterMs: Int,
    val missedPings: Int,
    val recentDrops: Int,
    val quality: SignalQuality,
)

class NetworkQualityTracker {
    private val window = ArrayDeque<Boolean>()
    private var pendingPingTsMs: Long? = null
    private var smoothedRttMs: Double? = null
    private var lastRawRttMs: Int? = null
    private var smoothedJitterMs: Double = 0.0
    private val unexpectedDropTimestampsMs = ArrayDeque<Long>()
    private var displayedQuality: SignalQuality = SignalQuality.GOOD
    private var consecutiveDegradeSamples: Int = 0
    private var consecutiveCleanPongs: Int = 0

    private fun pruneDrops(nowMs: Long) {
        unexpectedDropTimestampsMs.removeAll { ts -> nowMs - ts > DROP_WINDOW_MS }
    }

    private fun inFlightAgeMs(nowMs: Long): Long =
        pendingPingTsMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L

    private fun missedPingCount(): Int = window.count { !it }

    private fun recordOutcome(acked: Boolean) {
        window.addLast(acked)
        while (window.size > MAX_WINDOW_SIZE) {
            window.removeFirst()
        }
    }

    private fun severity(quality: SignalQuality): Int = when (quality) {
        SignalQuality.GOOD -> 0
        SignalQuality.FAIR -> 1
        SignalQuality.POOR -> 2
    }

    private fun applyHardDegrade(nowMs: Long) {
        val age = inFlightAgeMs(nowMs)
        val missed = missedPingCount()
        val drops = unexpectedDropTimestampsMs.size
        when {
            age >= STALLED_POOR_MS || missed >= 2 || drops >= 2 -> {
                displayedQuality = SignalQuality.POOR
                consecutiveCleanPongs = 0
            }
            age >= STALLED_FAIR_MS || missed >= 1 || drops == 1 -> {
                if (displayedQuality == SignalQuality.GOOD) {
                    displayedQuality = SignalQuality.FAIR
                }
                consecutiveCleanPongs = 0
            }
        }
    }

    fun snapshot(nowMs: Long): NetworkQualitySnapshot {
        pruneDrops(nowMs)
        return NetworkQualitySnapshot(
            rttMs = smoothedRttMs?.roundToInt() ?: 0,
            jitterMs = smoothedJitterMs.roundToInt(),
            missedPings = missedPingCount(),
            recentDrops = unexpectedDropTimestampsMs.size,
            quality = displayedQuality,
        )
    }

    fun onPingSent(nowMs: Long): NetworkQualitySnapshot {
        if (pendingPingTsMs != null) {
            recordOutcome(false)
            consecutiveCleanPongs = 0
        }
        pendingPingTsMs = nowMs
        pruneDrops(nowMs)
        applyHardDegrade(nowMs)
        return snapshot(nowMs)
    }

    fun onPongReceived(clientTsMs: Long, nowMs: Long): NetworkQualitySnapshot {
        val rawRtt = (nowMs - clientTsMs).coerceIn(0L, MAX_RAW_RTT_MS).toInt()
        pendingPingTsMs = null
        recordOutcome(true)
        smoothedRttMs = smoothedRttMs?.let { prev ->
            prev + RTT_EWMA_ALPHA * (rawRtt - prev)
        } ?: rawRtt.toDouble()
        val prevRaw = lastRawRttMs
        if (prevRaw != null) {
            val delta = abs(rawRtt - prevRaw).toDouble()
            smoothedJitterMs = (smoothedJitterMs + (delta - smoothedJitterMs) / 4.0).coerceAtLeast(0.0)
        }
        lastRawRttMs = rawRtt

        pruneDrops(nowMs)
        val missed = missedPingCount()
        val drops = unexpectedDropTimestampsMs.size

        if (missed >= 2 || drops >= 2) {
            displayedQuality = SignalQuality.POOR
            consecutiveCleanPongs = 0
            consecutiveDegradeSamples = 0
        } else if ((missed >= 1 || drops == 1) && displayedQuality == SignalQuality.GOOD) {
            displayedQuality = SignalQuality.FAIR
            consecutiveCleanPongs = 0
            consecutiveDegradeSamples = 0
        } else {
            val rtt = smoothedRttMs ?: 0.0
            val jitter = smoothedJitterMs
            val softTarget = when {
                rtt >= SOFT_POOR_RTT_MS || jitter >= SOFT_POOR_JITTER_MS -> SignalQuality.POOR
                rtt >= SOFT_FAIR_RTT_MS || jitter >= SOFT_FAIR_JITTER_MS -> SignalQuality.FAIR
                else -> SignalQuality.GOOD
            }
            if (severity(softTarget) > severity(displayedQuality)) {
                consecutiveDegradeSamples++
                consecutiveCleanPongs = 0
                if (consecutiveDegradeSamples >= HYSTERESIS_SAMPLES) {
                    displayedQuality = softTarget
                    consecutiveDegradeSamples = 0
                }
            } else {
                consecutiveDegradeSamples = 0
                when (displayedQuality) {
                    SignalQuality.POOR -> {
                        if (rtt < RECOVER_TO_FAIR_RTT_MS && jitter < RECOVER_TO_FAIR_JITTER_MS && missed < 2 && drops < 2) {
                            consecutiveCleanPongs++
                            if (consecutiveCleanPongs >= HYSTERESIS_SAMPLES) {
                                displayedQuality = SignalQuality.FAIR
                                consecutiveCleanPongs = 0
                            }
                        } else {
                            consecutiveCleanPongs = 0
                        }
                    }
                    SignalQuality.FAIR -> {
                        if (rtt < RECOVER_TO_GOOD_RTT_MS && jitter < RECOVER_TO_GOOD_JITTER_MS && missed == 0 && drops == 0) {
                            consecutiveCleanPongs++
                            if (consecutiveCleanPongs >= HYSTERESIS_SAMPLES) {
                                displayedQuality = SignalQuality.GOOD
                                consecutiveCleanPongs = 0
                            }
                        } else {
                            consecutiveCleanPongs = 0
                        }
                    }
                    SignalQuality.GOOD -> {
                        consecutiveCleanPongs = 0
                    }
                }
            }
        }
        return snapshot(nowMs)
    }

    fun onTick(nowMs: Long): NetworkQualitySnapshot {
        pruneDrops(nowMs)
        applyHardDegrade(nowMs)
        return snapshot(nowMs)
    }

    fun onUnexpectedDrop(nowMs: Long): NetworkQualitySnapshot {
        pruneDrops(nowMs)
        unexpectedDropTimestampsMs.addLast(nowMs)
        while (unexpectedDropTimestampsMs.size > MAX_DROP_HISTORY) {
            unexpectedDropTimestampsMs.removeFirst()
        }
        pendingPingTsMs = null
        displayedQuality = SignalQuality.POOR
        consecutiveCleanPongs = 0
        consecutiveDegradeSamples = 0
        return snapshot(nowMs)
    }

    fun reset(preserveDrops: Boolean, nowMs: Long? = null): NetworkQualitySnapshot {
        window.clear()
        pendingPingTsMs = null
        smoothedRttMs = null
        lastRawRttMs = null
        smoothedJitterMs = 0.0
        consecutiveDegradeSamples = 0
        consecutiveCleanPongs = 0
        if (preserveDrops) {
            if (nowMs != null) pruneDrops(nowMs)
        } else {
            unexpectedDropTimestampsMs.clear()
        }
        displayedQuality = if (preserveDrops && unexpectedDropTimestampsMs.isNotEmpty()) {
            SignalQuality.FAIR
        } else {
            SignalQuality.GOOD
        }
        return NetworkQualitySnapshot(
            rttMs = 0,
            jitterMs = 0,
            missedPings = 0,
            recentDrops = unexpectedDropTimestampsMs.size,
            quality = displayedQuality,
        )
    }

    companion object {
        const val MAX_WINDOW_SIZE = 10
        const val MAX_DROP_HISTORY = 20
        const val DROP_WINDOW_MS = 60_000L
        const val MAX_RAW_RTT_MS = 9_999L
        const val RTT_EWMA_ALPHA = 0.35
        const val HYSTERESIS_SAMPLES = 2
        const val STALLED_FAIR_MS = 1_500L
        const val STALLED_POOR_MS = 2_500L
        const val SOFT_FAIR_RTT_MS = 150.0
        const val SOFT_POOR_RTT_MS = 320.0
        const val SOFT_FAIR_JITTER_MS = 60.0
        const val SOFT_POOR_JITTER_MS = 140.0
        const val RECOVER_TO_FAIR_RTT_MS = 260.0
        const val RECOVER_TO_FAIR_JITTER_MS = 110.0
        const val RECOVER_TO_GOOD_RTT_MS = 115.0
        const val RECOVER_TO_GOOD_JITTER_MS = 45.0
    }
}

class PokerWebSocketClient(
    private val scope: CoroutineScope,
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
    private val defaultTokenProvider: (suspend (failedJwt: String?) -> String?)? = null,
    private val deviceIdProvider: (() -> String?)? = null,
) {
    private val _connectionState = MutableStateFlow(WsConnectionState.DISCONNECTED)
    val connectionState: StateFlow<WsConnectionState> = _connectionState.asStateFlow()

    private val _disconnectKind = MutableStateFlow(WsDisconnectKind.NONE)
    val disconnectKind: StateFlow<WsDisconnectKind> = _disconnectKind.asStateFlow()

    private val _rttMs = MutableStateFlow(0)
    val rttMs: StateFlow<Int> = _rttMs.asStateFlow()

    private val _networkQuality = MutableStateFlow<SignalQuality?>(null)
    val networkQuality: StateFlow<SignalQuality?> = _networkQuality.asStateFlow()

    private val _tableNotFound = MutableStateFlow(false)
    val tableNotFound: StateFlow<Boolean> = _tableNotFound.asStateFlow()

    private val qualityTracker = NetworkQualityTracker()
    private val qualityLock = Any()

    private fun publishQuality(snap: NetworkQualitySnapshot) {
        _rttMs.value = snap.rttMs
        _networkQuality.value = snap.quality
    }

    private val _envelopes = MutableSharedFlow<ServerEnvelope>(extraBufferCapacity = 64)
    val envelopes: SharedFlow<ServerEnvelope> = _envelopes.asSharedFlow()

    private val _tournamentEvents = MutableSharedFlow<TournamentWsEnvelope>(extraBufferCapacity = 64)
    val tournamentEvents: SharedFlow<TournamentWsEnvelope> = _tournamentEvents.asSharedFlow()

    private val socketLock = Any()
    private val stateLock = Any()
    @Volatile private var socket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var healthProbeJob: Job? = null
    private var tokenResolveJob: Job? = null
    private var envelopeForwarderJob: Job? = null
    private var envelopeChannel: Channel<ServerEnvelope>? = null
    private val msgIdCounter = AtomicLong(1L)
    private val openAttemptCounter = AtomicLong(0L)

    private enum class JobSlot {
        HEARTBEAT,
        RECONNECT,
        HEALTH_PROBE,
        TOKEN_RESOLVE,
        ENVELOPE_FORWARDER,
    }

    private fun startTrackedJob(
        slot: JobSlot,
        block: suspend CoroutineScope.() -> Unit,
    ) {
        val created = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY, block = block)
        val old = synchronized(stateLock) {
            when (slot) {
                JobSlot.HEARTBEAT -> heartbeatJob.also { heartbeatJob = created }
                JobSlot.RECONNECT -> reconnectJob.also { reconnectJob = created }
                JobSlot.HEALTH_PROBE -> healthProbeJob.also { healthProbeJob = created }
                JobSlot.TOKEN_RESOLVE -> tokenResolveJob.also { tokenResolveJob = created }
                JobSlot.ENVELOPE_FORWARDER -> envelopeForwarderJob.also { envelopeForwarderJob = created }
            }
        }
        old?.cancel()
        created.start()
    }

    private fun cancelJobs(
        heartbeat: Boolean = false,
        reconnect: Boolean = false,
        healthProbe: Boolean = false,
        tokenResolve: Boolean = false,
        forwarder: Boolean = false,
    ) {
        val toCancel = mutableListOf<Job>()
        val channelToClose: Channel<ServerEnvelope>?
        synchronized(stateLock) {
            if (heartbeat) {
                heartbeatJob?.let { toCancel += it }
                heartbeatJob = null
            }
            if (reconnect) {
                reconnectJob?.let { toCancel += it }
                reconnectJob = null
            }
            if (healthProbe) {
                healthProbeJob?.let { toCancel += it }
                healthProbeJob = null
            }
            if (tokenResolve) {
                tokenResolveJob?.let { toCancel += it }
                tokenResolveJob = null
            }
            if (forwarder) {
                envelopeForwarderJob?.let { toCancel += it }
                envelopeForwarderJob = null
                channelToClose = envelopeChannel
                envelopeChannel = null
            } else {
                channelToClose = null
            }
        }
        channelToClose?.close()
        toCancel.forEach { it.cancel() }
    }

    private fun resetEnvelopePipeline() {
        val channel = Channel<ServerEnvelope>(Channel.UNLIMITED)
        val forwarder = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            for (env in channel) {
                _envelopes.emit(env)
            }
        }
        val oldChannel: Channel<ServerEnvelope>?
        val oldForwarder: Job?
        synchronized(stateLock) {
            oldChannel = envelopeChannel
            oldForwarder = envelopeForwarderJob
            envelopeChannel = channel
            envelopeForwarderJob = forwarder
        }
        oldChannel?.close()
        oldForwarder?.cancel()
        forwarder.start()
    }

    private fun enqueueEnvelope(env: ServerEnvelope): Boolean {
        val ch = synchronized(stateLock) { envelopeChannel } ?: return false
        return ch.trySend(env).isSuccess
    }

    @Volatile private var closedByUser = false
    @Volatile private var isForegroundReconnect = false
    @Volatile private var lastSeenSeq = 0L
    @Volatile private var reconnectAttempts = 0
    @Volatile private var consecutiveAuthFailures = 0
    @Volatile private var targetBaseUrl = ""
    @Volatile private var targetTableId = ""
    @Volatile private var targetJwt = ""
    @Volatile private var wsConfig: RemoteWsConfig = RemoteWsConfig()
    @Volatile private var connectivityProbeUrl: String = "https://cp.cloudflare.com/generate_204"

    fun applyRemoteConfig(config: RemoteConfig) {
        wsConfig = config.limits.ws
        connectivityProbeUrl = config.urls.connectivityProbeUrl
    }
    @Volatile private var activeTokenProvider: (suspend (failedJwt: String?) -> String?)? = defaultTokenProvider
    @Volatile private var receivedFrameSinceOpen = false
    @Volatile private var lastDisconnectMayBeAuth = false
    @Volatile private var lastHealthProbeMs = 0L
    @Volatile private var lastInboundFrameMs = 0L

    fun connect(baseUrl: String, tableIdOrCode: String, authJwt: String) {
        connect(baseUrl, tableIdOrCode, authJwt, defaultTokenProvider)
    }

    fun connect(
        baseUrl: String,
        tableIdOrCode: String,
        authJwt: String,
        tokenProvider: (suspend (failedJwt: String?) -> String?)?,
    ) {
        closedByUser = false
        _tableNotFound.value = false
        targetBaseUrl = baseUrl.trim().trimEnd('/')
        targetTableId = tableIdOrCode.trim()
        targetJwt = authJwt.trim()
        activeTokenProvider = tokenProvider ?: defaultTokenProvider
        lastSeenSeq = 0L
        reconnectAttempts = 0
        consecutiveAuthFailures = 0
        lastDisconnectMayBeAuth = false
        lastInboundFrameMs = 0L
        resetEnvelopePipeline()
        openSocket(isReconnect = false)
    }

    /**
     * Called when the Android activity returns to the foreground (e.g., after screen lock or
     * app switching). Immediately reconnects if the socket dropped or is sitting in backoff,
     * forces a fresh socket if no server frames arrived within [staleThresholdMs], or sends an
     * immediate ping to detect silently half-open connections.
     */
    fun reconnectIfDisconnectedOrStale(staleThresholdMs: Long = wsConfig.staleTimeoutMs) {
        if (closedByUser || targetBaseUrl.isBlank() || targetTableId.isBlank()) return
        val currentWs = synchronized(socketLock) { socket }
        val state = _connectionState.value
        val now = System.currentTimeMillis()
        when {
            currentWs == null || state != WsConnectionState.CONNECTED -> {
                reconnectAttempts = 0
                consecutiveAuthFailures = 0
                isForegroundReconnect = true
                try {
                    openSocket(isReconnect = true)
                } finally {
                    isForegroundReconnect = false
                }
            }
            lastInboundFrameMs > 0L && (now - lastInboundFrameMs) > staleThresholdMs -> {
                reconnectAttempts = 0
                isForegroundReconnect = true
                try {
                    openSocket(isReconnect = true)
                } finally {
                    isForegroundReconnect = false
                }
            }
            else -> {
                val ping = ProtoCodec.encodePing(msgIdCounter.getAndIncrement(), now)
                if (!currentWs.send(ByteString.of(*ping))) {
                    reconnectAttempts = 0
                    isForegroundReconnect = true
                    try {
                        openSocket(isReconnect = true)
                    } finally {
                        isForegroundReconnect = false
                    }
                }
            }
        }
    }

    private fun isCurrentSocket(webSocket: WebSocket): Boolean =
        synchronized(socketLock) { webSocket === this@PokerWebSocketClient.socket }

    private fun logWarn(msg: String) {
        runCatching { Log.w("ClubPokerWS", msg) }
    }

    private fun openSocket(isReconnect: Boolean) {
        val resetSnap = synchronized(qualityLock) {
            qualityTracker.reset(preserveDrops = isReconnect, nowMs = System.currentTimeMillis())
        }
        publishQuality(resetSnap)
        cancelJobs(reconnect = true, heartbeat = true, tokenResolve = true)
        val oldSocket = synchronized(socketLock) {
            val prev = socket
            socket = null
            prev
        }
        oldSocket?.close(1000, "Reopening")

        _connectionState.value = if (isReconnect) WsConnectionState.RECONNECTING else WsConnectionState.CONNECTING
        receivedFrameSinceOpen = false

        val attemptId = openAttemptCounter.incrementAndGet()
        val provider = activeTokenProvider
        if (provider != null && (isReconnect || targetJwt.isBlank() || isJwtExpiringSoon(targetJwt))) {
            val failedArg = if (isReconnect && (lastDisconnectMayBeAuth || isJwtExpiringSoon(targetJwt))) {
                targetJwt.takeIf { it.isNotBlank() }
            } else {
                null
            }
            startTrackedJob(JobSlot.TOKEN_RESOLVE) {
                val resolved = runSuspendCatching { provider.invoke(failedArg) }.getOrNull()?.trim()
                if (resolved.isNullOrEmpty()) {
                    // Session was invalidated or backend/network unreachable during refresh.
                    if (!closedByUser && openAttemptCounter.get() == attemptId) {
                        if (isReconnect) {
                            probeHealthzForDisconnectKind()
                            if (lastDisconnectMayBeAuth) {
                                consecutiveAuthFailures++
                            }
                            if (!lastDisconnectMayBeAuth || consecutiveAuthFailures < MAX_CONSECUTIVE_AUTH_FAILURES) {
                                scheduleReconnect()
                                return@startTrackedJob
                            }
                        }
                        _connectionState.value = WsConnectionState.DISCONNECTED
                    }
                    return@startTrackedJob
                }
                if (failedArg != null && resolved == failedArg) {
                    if (lastDisconnectMayBeAuth) {
                        consecutiveAuthFailures++
                        if (consecutiveAuthFailures >= MAX_CONSECUTIVE_AUTH_FAILURES) {
                            logWarn("Stopping WS reconnect after $consecutiveAuthFailures consecutive auth failures")
                            if (!closedByUser && openAttemptCounter.get() == attemptId) {
                                _connectionState.value = WsConnectionState.DISCONNECTED
                            }
                            return@startTrackedJob
                        }
                    }
                } else {
                    consecutiveAuthFailures = 0
                    targetJwt = resolved
                    lastDisconnectMayBeAuth = false
                }
                if (!closedByUser && openAttemptCounter.get() == attemptId) {
                    launchWebSocket(attemptId)
                }
            }
        } else if (targetJwt.isBlank()) {
            _connectionState.value = WsConnectionState.DISCONNECTED
        } else {
            launchWebSocket(attemptId)
        }
    }

    private fun launchWebSocket(attemptId: Long) {
        if (closedByUser || openAttemptCounter.get() != attemptId) return

        val url = toWebSocketUrl(targetBaseUrl, targetTableId)
        val requestBuilder = Request.Builder()
            .url(url)
            .header("X-Platform", "android")
            .header("X-App-Platform", "android")
            .header("X-App-Version", com.example.clubpoker.BuildConfig.VERSION_NAME)
            .header("X-App-Build", com.example.clubpoker.BuildConfig.VERSION_CODE.toString())
            .header(
                "User-Agent",
                "AceKicker-Android/${com.example.clubpoker.BuildConfig.VERSION_NAME} (${com.example.clubpoker.BuildConfig.VERSION_CODE})",
            )
        (deviceIdProvider?.invoke() ?: PokerApiClient.currentDeviceId())
            ?.trim()
            ?.lowercase(java.util.Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
            ?.let { requestBuilder.header(PokerApiClient.HEADER_DEVICE_ID, it) }
        val request = requestBuilder.build()

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (!isCurrentSocket(webSocket)) return
                lastInboundFrameMs = System.currentTimeMillis()
                cancelJobs(healthProbe = true)
                _disconnectKind.value = WsDisconnectKind.NONE
                _connectionState.value = WsConnectionState.CONNECTED
                DiagnosticBreadcrumbBuffer.shared.record(
                    "ws",
                    "connected table=$targetTableId seq=$lastSeenSeq",
                )
                val frame = ProtoCodec.encodeJoinOrResume(
                    clientMsgId = msgIdCounter.getAndIncrement(),
                    tableId = targetTableId,
                    authJwt = targetJwt,
                    lastSeenServerSeq = lastSeenSeq,
                    takeOver = true,
                )
                webSocket.send(ByteString.of(*frame))
                startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (!isCurrentSocket(webSocket)) return
                val envelope = parseTournamentWsEvent(text) ?: return
                receivedFrameSinceOpen = true
                lastDisconnectMayBeAuth = false
                reconnectAttempts = 0
                consecutiveAuthFailures = 0
                lastInboundFrameMs = System.currentTimeMillis()
                _tournamentEvents.tryEmit(envelope)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (!isCurrentSocket(webSocket)) return
                val env = runCatching { ProtoCodec.decodeServerEnvelope(bytes.toByteArray()) }
                    .onFailure { logWarn("Decode failed: ${it.message}") }
                    .getOrNull() ?: return

                receivedFrameSinceOpen = true
                lastDisconnectMayBeAuth = false
                reconnectAttempts = 0
                consecutiveAuthFailures = 0
                lastInboundFrameMs = System.currentTimeMillis()

                val notice = (env.payload as? ServerPayload.Notice)?.notice
                when (notice) {
                    is SessionNotice.NeedsSnapshotResync -> {
                        lastSeenSeq = 0L
                        val provider = activeTokenProvider
                        if (provider != null) {
                            scope.launch(Dispatchers.IO) {
                                val failedArg = if (isJwtExpiringSoon(targetJwt)) {
                                    targetJwt.takeIf { it.isNotBlank() }
                                } else {
                                    null
                                }
                                val resolved = runSuspendCatching { provider.invoke(failedArg) }.getOrNull()?.trim()
                                if (!resolved.isNullOrEmpty()) {
                                    targetJwt = resolved
                                }
                                if (isCurrentSocket(webSocket) && !closedByUser) {
                                    val resyncFrame = ProtoCodec.encodeJoinOrResume(
                                        clientMsgId = msgIdCounter.getAndIncrement(),
                                        tableId = targetTableId,
                                        authJwt = targetJwt,
                                        lastSeenServerSeq = 0L,
                                        takeOver = true,
                                    )
                                    webSocket.send(ByteString.of(*resyncFrame))
                                }
                            }
                        } else {
                            val resyncFrame = ProtoCodec.encodeJoinOrResume(
                                clientMsgId = msgIdCounter.getAndIncrement(),
                                tableId = targetTableId,
                                authJwt = targetJwt,
                                lastSeenServerSeq = 0L,
                                takeOver = true,
                            )
                            webSocket.send(ByteString.of(*resyncFrame))
                        }
                        enqueueEnvelope(env)
                        return
                    }

                    is SessionNotice.TakenOverByNewDevice -> {
                        closedByUser = true
                        cancelJobs(reconnect = true, heartbeat = true, tokenResolve = true)
                        _connectionState.value = WsConnectionState.DISCONNECTED
                        enqueueEnvelope(env)
                        return
                    }

                    else -> Unit
                }

                // Only advance lastSeenSeq and send AckSeq after reliable delivery into the unbounded channel.
                if (!enqueueEnvelope(env)) {
                    logWarn("Envelope channel unavailable; skipping seq ack for seq=${env.serverSeq}")
                    return
                }
                if (env.payload is ServerPayload.Snapshot) {
                    lastSeenSeq = env.serverSeq
                    if (lastSeenSeq > 0L) {
                        val ack = ProtoCodec.encodeAckSeq(msgIdCounter.getAndIncrement(), lastSeenSeq)
                        webSocket.send(ByteString.of(*ack))
                    }
                } else if (env.serverSeq > lastSeenSeq) {
                    lastSeenSeq = env.serverSeq
                    val ack = ProtoCodec.encodeAckSeq(msgIdCounter.getAndIncrement(), lastSeenSeq)
                    webSocket.send(ByteString.of(*ack))
                }
                if (env.payload is ServerPayload.PongPayload) {
                    val now = System.currentTimeMillis()
                    val snap = synchronized(qualityLock) {
                        qualityTracker.onPongReceived(env.payload.pong.clientTsMs, now)
                    }
                    publishQuality(snap)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (!isCurrentSocket(webSocket)) return
                if (isTableNotFoundReason(reason)) {
                    handleTerminalTableNotFound(webSocket)
                    webSocket.close(1000, null)
                    return
                }
                if (isAuthCloseReason(code, reason)) {
                    lastDisconnectMayBeAuth = true
                }
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!isCurrentSocket(webSocket)) return
                DiagnosticBreadcrumbBuffer.shared.record(
                    "ws",
                    "closed code=$code reason=$reason table=$targetTableId",
                )
                if (isTableNotFoundReason(reason)) {
                    handleTerminalTableNotFound(webSocket)
                    return
                }
                cancelJobs(heartbeat = true)
                if (!receivedFrameSinceOpen || isAuthCloseReason(code, reason)) {
                    lastDisconnectMayBeAuth = true
                }
                if (code == 1001 || reason.contains("restart", ignoreCase = true) || reason.contains("maintenance", ignoreCase = true)) {
                    _disconnectKind.value = WsDisconnectKind.SERVER_OUTAGE
                } else if (!closedByUser && _disconnectKind.value == WsDisconnectKind.NONE) {
                    _disconnectKind.value = WsDisconnectKind.LOCAL_NETWORK
                }
                synchronized(socketLock) {
                    if (socket === webSocket) socket = null
                }
                if (!closedByUser) {
                    if (!isForegroundReconnect) {
                        val dropSnap = synchronized(qualityLock) {
                            qualityTracker.onUnexpectedDrop(System.currentTimeMillis())
                        }
                        publishQuality(dropSnap)
                    }
                    probeHealthzForDisconnectKind()
                    scheduleReconnect()
                } else {
                    _connectionState.value = WsConnectionState.DISCONNECTED
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!isCurrentSocket(webSocket)) return
                logWarn("WS failure: ${t.message}")
                DiagnosticBreadcrumbBuffer.shared.record(
                    "ws",
                    "failure code=${response?.code ?: -1} msg=${t.message ?: "unknown"}",
                )
                if (response?.code == 404) {
                    handleTerminalTableNotFound(webSocket)
                    return
                }
                cancelJobs(heartbeat = true)
                if (response?.code == 401 || response?.code == 403) {
                    lastDisconnectMayBeAuth = true
                }
                if (response?.code in listOf(502, 503, 504)) {
                    _disconnectKind.value = WsDisconnectKind.SERVER_OUTAGE
                } else if (!closedByUser && _disconnectKind.value == WsDisconnectKind.NONE) {
                    _disconnectKind.value = WsDisconnectKind.LOCAL_NETWORK
                }
                synchronized(socketLock) {
                    if (socket === webSocket) socket = null
                }
                if (!closedByUser) {
                    if (!isForegroundReconnect) {
                        val dropSnap = synchronized(qualityLock) {
                            qualityTracker.onUnexpectedDrop(System.currentTimeMillis())
                        }
                        publishQuality(dropSnap)
                    }
                    probeHealthzForDisconnectKind()
                    scheduleReconnect()
                } else {
                    _connectionState.value = WsConnectionState.DISCONNECTED
                }
            }
        }

        synchronized(socketLock) {
            if (closedByUser || openAttemptCounter.get() != attemptId) return
            socket = okHttp.newWebSocket(request, listener)
        }
    }

    private fun isTableNotFoundReason(reason: String): Boolean =
        reason.equals("table_not_found", ignoreCase = true) ||
            reason.contains("table not found", ignoreCase = true)

    private fun handleTerminalTableNotFound(webSocket: WebSocket) {
        closedByUser = true
        cancelJobs(heartbeat = true, reconnect = true, healthProbe = true, tokenResolve = true, forwarder = true)
        synchronized(socketLock) {
            if (socket === webSocket) socket = null
        }
        _connectionState.value = WsConnectionState.DISCONNECTED
        _tableNotFound.value = true
    }

    private fun isAuthCloseReason(code: Int, reason: String): Boolean {
        if (reason.equals("table_not_found", ignoreCase = true) ||
            reason.equals("not_a_club_member", ignoreCase = true)
        ) {
            return false
        }
        return code == 1008 ||
            reason.contains("auth", ignoreCase = true) ||
            reason.contains("token", ignoreCase = true) ||
            reason.contains("expired", ignoreCase = true) ||
            reason.contains("unauthorized", ignoreCase = true)
    }

    private fun startHeartbeat(ws: WebSocket) {
        startTrackedJob(JobSlot.HEARTBEAT) {
            var lastPingSentAtMs = 0L
            while (isActive && isCurrentSocket(ws) && !closedByUser) {
                val now = System.currentTimeMillis()
                val staleLimitMs = wsConfig.staleTimeoutMs.coerceIn(8_000L, 60_000L)
                if (lastInboundFrameMs > 0L && (now - lastInboundFrameMs) > staleLimitMs) {
                    logWarn("WS heartbeat timeout (${now - lastInboundFrameMs}ms since last frame); reconnecting")
                    ws.cancel()
                    if (!closedByUser && isCurrentSocket(ws)) {
                        openSocket(isReconnect = true)
                    }
                    return@startTrackedJob
                }
                val pingIntervalMs = wsConfig.heartbeatIntervalMs.coerceIn(2_000L, 30_000L)
                if (now - lastPingSentAtMs >= pingIntervalMs) {
                    val ping = ProtoCodec.encodePing(msgIdCounter.getAndIncrement(), now)
                    if (!ws.send(ByteString.of(*ping))) {
                        logWarn("WS ping send failed; reconnecting")
                        if (!closedByUser && isCurrentSocket(ws)) {
                            openSocket(isReconnect = true)
                        }
                        return@startTrackedJob
                    }
                    lastPingSentAtMs = now
                    val snap = synchronized(qualityLock) {
                        qualityTracker.onPingSent(now)
                    }
                    publishQuality(snap)
                } else {
                    val snap = synchronized(qualityLock) {
                        qualityTracker.onTick(now)
                    }
                    publishQuality(snap)
                }
                delay(HEARTBEAT_SUB_TICK_MS)
            }
        }
    }

    private fun scheduleReconnect() {
        _connectionState.value = WsConnectionState.RECONNECTING
        startTrackedJob(JobSlot.RECONNECT) {
            val backoffMs = (1000L shl reconnectAttempts.coerceAtMost(3)).coerceAtMost(8_000L)
            reconnectAttempts++
            delay(backoffMs)
            if (!closedByUser) openSocket(isReconnect = true)
        }
    }

    fun sendPlayerAction(handId: Long, turnToken: Long, kind: ActionKind, amount: Long = 0L): Long? {
        val ws = socket ?: return null
        val msgId = msgIdCounter.getAndIncrement()
        val frame = ProtoCodec.encodePlayerAction(msgId, handId, turnToken, kind, amount)
        return if (ws.send(ByteString.of(*frame))) msgId else null
    }

    fun sendRitResponse(handId: Long, accept: Boolean) {
        val frame = ProtoCodec.encodeRitResponse(msgIdCounter.getAndIncrement(), handId, accept)
        socket?.send(ByteString.of(*frame))
    }

    fun sendShowCards(handId: Long, mask: ShowMask, customMask: Int = 0) {
        val frame = ProtoCodec.encodeShowCards(msgIdCounter.getAndIncrement(), handId, mask, customMask)
        socket?.send(ByteString.of(*frame))
    }

    fun sendRabbitHunt(handId: Long) {
        val frame = ProtoCodec.encodeRabbitHunt(msgIdCounter.getAndIncrement(), handId)
        socket?.send(ByteString.of(*frame))
    }

    fun sendChatText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val frame = ProtoCodec.encodeChatText(msgIdCounter.getAndIncrement(), trimmed)
        socket?.send(ByteString.of(*frame))
    }

    fun sendChatReaction(reactionId: Int) {
        val frame = ProtoCodec.encodeChatReaction(msgIdCounter.getAndIncrement(), reactionId)
        socket?.send(ByteString.of(*frame))
    }

    fun sendFloorPause(paused: Boolean, reason: String) {
        val frame = ProtoCodec.encodeFloorPause(msgIdCounter.getAndIncrement(), paused, reason)
        socket?.send(ByteString.of(*frame))
    }

    fun sendFloorBombPot(ante: Long, doubleBoard: Boolean) {
        val frame = ProtoCodec.encodeFloorBombPot(msgIdCounter.getAndIncrement(), ante, doubleBoard)
        socket?.send(ByteString.of(*frame))
    }

    fun sendFloorCommand(command: FloorCommand): Long? {
        val ws = socket ?: return null
        val msgId = msgIdCounter.getAndIncrement()
        val frame = ProtoCodec.encodeFloorCommand(msgId, command)
        return if (ws.send(ByteString.of(*frame))) msgId else null
    }

    fun sendFloorKick(userId: Long, seat: Int, banFromClub: Boolean = false, reason: String = ""): Long? =
        sendFloorCommand(FloorCommand.KickPlayer(userId = userId, seat = seat, banFromClub = banFromClub, reason = reason))

    fun sendFloorForceSitOut(userId: Long, seat: Int): Long? =
        sendFloorCommand(FloorCommand.ForceSitOut(userId = userId, seat = seat))

    fun sendFloorAdjustStack(seat: Int, delta: Long, reason: String = ""): Long? =
        sendFloorCommand(FloorCommand.AdjustStackCmd(seat = seat, delta = delta, reason = reason))

    fun sendFloorApproveBuyIn(requestId: String, userId: Long, amount: Long, approved: Boolean): Long? =
        sendFloorCommand(FloorCommand.ApproveBuyIn(requestId = requestId, userId = userId, amount = amount, approved = approved))

    fun sendActivateTimebank(handId: Long, turnToken: Long): Long? {
        val ws = socket ?: return null
        val msgId = msgIdCounter.getAndIncrement()
        val frame = ProtoCodec.encodeActivateTimebank(msgId, handId, turnToken)
        return if (ws.send(ByteString.of(*frame))) msgId else null
    }

    fun sendSeedCommit(handId: Long, clientCommit: ByteArray): Long? {
        val ws = socket ?: return null
        val msgId = msgIdCounter.getAndIncrement()
        val frame = ProtoCodec.encodeSeedCommit(msgId, handId, clientCommit)
        return if (ws.send(ByteString.of(*frame))) msgId else null
    }

    fun sendSeedReveal(handId: Long, clientSecret: ByteArray): Long? {
        val ws = socket ?: return null
        val msgId = msgIdCounter.getAndIncrement()
        val frame = ProtoCodec.encodeSeedReveal(msgId, handId, clientSecret)
        return if (ws.send(ByteString.of(*frame))) msgId else null
    }

    fun sendSetPreAction(handId: Long, kind: PreActionKind, expectedBet: Long = 0L): Long? {
        val ws = socket ?: return null
        val msgId = msgIdCounter.getAndIncrement()
        val frame = ProtoCodec.encodeSetPreAction(msgId, handId, kind, expectedBet)
        return if (ws.send(ByteString.of(*frame))) msgId else null
    }

    fun disconnect() {
        closedByUser = true
        openAttemptCounter.incrementAndGet()
        cancelJobs(tokenResolve = true, reconnect = true, heartbeat = true, healthProbe = true, forwarder = true)
        val oldSocket = synchronized(socketLock) {
            val prev = socket
            socket = null
            prev
        }
        oldSocket?.close(1000, "User left table")
        _connectionState.value = WsConnectionState.DISCONNECTED
    }

    private fun probeHealthzForDisconnectKind() {
        val healthUrl = toHealthzUrl(targetBaseUrl) ?: return
        val now = System.currentTimeMillis()
        if (_disconnectKind.value == WsDisconnectKind.SERVER_OUTAGE && (now - lastHealthProbeMs) < 5_000L) {
            return
        }
        lastHealthProbeMs = now
        startTrackedJob(JobSlot.HEALTH_PROBE) {
            val probeClient = okHttp.newBuilder()
                .callTimeout(2_500L, TimeUnit.MILLISECONDS)
                .build()
            val healthOk = runCatching {
                val req = Request.Builder().url(healthUrl).get().build()
                probeClient.newCall(req).execute().use { resp -> resp.code in 200..399 }
            }.getOrDefault(false)

            if (closedByUser || _connectionState.value == WsConnectionState.CONNECTED) return@startTrackedJob
            if (healthOk) return@startTrackedJob

            val internetUp = runCatching {
                val netReq = Request.Builder().url(connectivityProbeUrl).get().build()
                probeClient.newCall(netReq).execute().use { resp -> resp.code in 200..399 }
            }.getOrDefault(false)

            if (closedByUser || _connectionState.value == WsConnectionState.CONNECTED) return@startTrackedJob
            val kind = if (internetUp) {
                WsDisconnectKind.SERVER_OUTAGE
            } else {
                WsDisconnectKind.LOCAL_NETWORK
            }
            if (_disconnectKind.value != kind) {
                DiagnosticBreadcrumbBuffer.shared.record(
                    "ws",
                    "disconnectKind=$kind table=$targetTableId",
                )
            }
            _disconnectKind.value = kind
        }
    }

    companion object {
        const val HEARTBEAT_INTERVAL_MS = 5_000L
        const val HEARTBEAT_SUB_TICK_MS = 1_000L
        const val STALE_SOCKET_TIMEOUT_MS = 25_000L
        const val MAX_CONSECUTIVE_AUTH_FAILURES = 4

        fun toHealthzUrl(baseUrl: String): String? {
            val trimmed = baseUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val httpBase = when {
                trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("http://", ignoreCase = true) -> trimmed
                trimmed.startsWith("wss://", ignoreCase = true) -> "https://" + trimmed.substring(6)
                trimmed.startsWith("ws://", ignoreCase = true) -> "http://" + trimmed.substring(5)
                else -> "https://$trimmed"
            }
            return "$httpBase/healthz"
        }

        fun isJwtExpiringSoon(
            jwt: String,
            leewaySecs: Long = 30L,
            nowEpochSecs: Long = System.currentTimeMillis() / 1000L,
        ): Boolean {
            val exp = AuthSessionManager.decodeJwtExpEpochSecs(jwt) ?: return false
            return nowEpochSecs + leewaySecs >= exp
        }

        fun toWebSocketUrl(baseUrl: String, tableIdOrCode: String): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            val wsBase = when {
                trimmed.startsWith("https://", ignoreCase = true) -> "wss://" + trimmed.substring(8)
                trimmed.startsWith("http://", ignoreCase = true) -> "ws://" + trimmed.substring(7)
                trimmed.startsWith("wss://", ignoreCase = true) -> "wss://" + trimmed.substring(6)
                trimmed.startsWith("ws://", ignoreCase = true) -> "ws://" + trimmed.substring(5)
                else -> "wss://$trimmed"
            }
            val encodedTableId = URLEncoder.encode(tableIdOrCode.trim(), Charsets.UTF_8.name())
                .replace("+", "%20")
            return "$wsBase/ws?table_id=$encodedTableId"
        }

        fun toTournamentObserverUrl(
            baseUrl: String,
            tournamentId: Long,
            inviteCode: String? = null,
        ): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            val wsBase = when {
                trimmed.startsWith("https://", ignoreCase = true) -> "wss://" + trimmed.substring(8)
                trimmed.startsWith("http://", ignoreCase = true) -> "ws://" + trimmed.substring(7)
                trimmed.startsWith("wss://", ignoreCase = true) -> "wss://" + trimmed.substring(6)
                trimmed.startsWith("ws://", ignoreCase = true) -> "ws://" + trimmed.substring(5)
                else -> "wss://$trimmed"
            }
            val invParam = inviteCode?.trim()?.takeIf { it.isNotEmpty() }?.let {
                "&invite_code=${URLEncoder.encode(it.uppercase(), Charsets.UTF_8.name())}"
            }.orEmpty()
            return "$wsBase/ws?tournament_id=$tournamentId$invParam"
        }
    }
}

/**
 * Lightweight authenticated observer socket for `/ws?tournament_id=<id>`.
 * Authenticates via the `Authorization: Bearer <jwt>` header (never in the URL query string).
 * Receives UTF-8 JSON `TournamentWsEnvelope` text frames without sending binary table frames.
 */
class TournamentLobbyWsClient(
    private val scope: CoroutineScope,
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build(),
) {
    private val _events = MutableSharedFlow<TournamentWsEnvelope>(extraBufferCapacity = 64)
    val events: SharedFlow<TournamentWsEnvelope> = _events.asSharedFlow()

    @Volatile private var socket: WebSocket? = null
    @Volatile private var closed = false
    private var reconnectJob: Job? = null
    private var baseUrl = ""
    private var tournamentId = 0L
    private var authJwt = ""
    private var inviteCode: String? = null
    private var attempts = 0

    fun connect(serverUrl: String, targetTournamentId: Long, jwt: String, inviteCode: String? = null) {
        closed = false
        baseUrl = serverUrl
        tournamentId = targetTournamentId
        authJwt = jwt
        this.inviteCode = inviteCode
        attempts = 0
        open()
    }

    private fun open() {
        reconnectJob?.cancel()
        socket?.close(1000, "Reopening")
        if (closed || baseUrl.isBlank() || tournamentId <= 0L || authJwt.isBlank()) return
        val url = PokerWebSocketClient.toTournamentObserverUrl(baseUrl, tournamentId, inviteCode)
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${authJwt.trim()}")
            .header("X-Platform", "android")
            .header("X-App-Platform", "android")
            .header("X-App-Version", com.example.clubpoker.BuildConfig.VERSION_NAME)
            .header("X-App-Build", com.example.clubpoker.BuildConfig.VERSION_CODE.toString())
        PokerApiClient.currentDeviceId()?.let { reqBuilder.header(PokerApiClient.HEADER_DEVICE_ID, it) }
        val req = reqBuilder.build()
        socket = okHttp.newWebSocket(
            req,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (webSocket === socket) attempts = 0
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (webSocket !== socket) return
                    val env = parseTournamentWsEvent(text) ?: return
                    _events.tryEmit(env)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (webSocket === socket && !closed) scheduleReconnect()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (webSocket === socket && !closed) scheduleReconnect()
                }
            },
        )
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO) {
            val backoffMs = (1000L shl attempts.coerceAtMost(3)).coerceAtMost(8_000L)
            attempts++
            delay(backoffMs)
            if (!closed) open()
        }
    }

    fun disconnect() {
        closed = true
        reconnectJob?.cancel()
        socket?.close(1000, "Left tournament lobby")
        socket = null
    }
}
