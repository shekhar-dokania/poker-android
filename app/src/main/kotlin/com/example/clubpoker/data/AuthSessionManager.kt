package com.example.clubpoker.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SessionInvalidatedException(message: String) : IllegalStateException(message)

/**
 * Single-flight authentication lifecycle manager wrapping [SessionStore] and [PokerApiClient].
 * Serializes concurrent 401 refresh requests via [Mutex] + in-flight [CompletableDeferred],
 * guards commits against concurrent sign-out / server-switch / re-login via [SessionStore.generation],
 * propagates rotated tokens via [sessionFlow], and emits [sessionInvalidatedEvents] when refresh
 * is rejected (401/403) or no refresh token exists.
 */
class AuthSessionManager(
    private val sessionStore: SessionStore,
    private val api: PokerApiClient,
    private val clockEpochSecs: () -> Long = { System.currentTimeMillis() / 1000L },
    private val refreshScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private data class InFlightRefresh(
        val generation: Long,
        val serverUrl: String,
        val refreshToken: String,
        val deferred: CompletableDeferred<Result<UserSession>>,
    )

    private val refreshMutex = Mutex()
    private val stateLock = Any()
    private var inFlightRefresh: InFlightRefresh? = null

    private val _sessionFlow = MutableStateFlow(sessionStore.load())
    val sessionFlow: StateFlow<UserSession> = _sessionFlow.asStateFlow()

    private val _sessionInvalidatedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val sessionInvalidatedEvents: SharedFlow<Unit> = _sessionInvalidatedEvents.asSharedFlow()

    fun currentSession(): UserSession = synchronized(stateLock) {
        val stored = sessionStore.load()
        if (_sessionFlow.value != stored) {
            _sessionFlow.value = stored
        }
        stored
    }

    fun currentAccessToken(): String? =
        currentSession().accessToken.trim().takeIf { it.isNotEmpty() }

    fun deviceId(): String = sessionStore.deviceId()

    fun updateSession(session: UserSession) {
        synchronized(stateLock) {
            inFlightRefresh = null
            sessionStore.save(session)
            _sessionFlow.value = sessionStore.load()
        }
    }

    fun saveServerUrl(serverUrl: String) {
        synchronized(stateLock) {
            inFlightRefresh = null
            sessionStore.saveServerUrl(serverUrl)
            _sessionFlow.value = sessionStore.load()
        }
    }

    fun saveAvatarId(avatarId: String?) {
        synchronized(stateLock) {
            sessionStore.saveAvatarId(avatarId)
            _sessionFlow.value = sessionStore.load()
        }
    }

    fun saveProfile(displayName: String, avatarId: String?) {
        synchronized(stateLock) {
            sessionStore.saveProfile(displayName, avatarId)
            _sessionFlow.value = sessionStore.load()
        }
    }

    fun clearSession() {
        synchronized(stateLock) {
            inFlightRefresh = null
            sessionStore.clearAuth()
            _sessionFlow.value = sessionStore.load()
        }
    }

    fun isAccessTokenExpiringSoon(
        session: UserSession = currentSession(),
        leewaySecs: Long = 30L,
    ): Boolean {
        val token = session.accessToken.trim()
        if (token.isEmpty()) return true
        val exp = session.expiresAtSecs ?: decodeJwtExpEpochSecs(token) ?: return false
        return clockEpochSecs() + leewaySecs >= exp
    }

    suspend fun refreshIfNeeded(
        failedAccessToken: String? = null,
        force: Boolean = false,
    ): Result<UserSession> {
        val cleanFailed = failedAccessToken?.trim()?.takeIf { it.isNotEmpty() }

        var joinDeferred: CompletableDeferred<Result<UserSession>>? = null
        var ownedEntry: InFlightRefresh? = null

        refreshMutex.withLock {
            synchronized(stateLock) {
                val current = sessionStore.load()
                val startGen = sessionStore.generation()

                // Double-checked token comparison: another in-flight request already rotated the token.
                if (cleanFailed != null &&
                    current.accessToken.isNotBlank() &&
                    current.accessToken != cleanFailed
                ) {
                    _sessionFlow.value = current
                    return Result.success(current)
                }

                if (!force &&
                    cleanFailed == null &&
                    current.isSignedIn &&
                    !isAccessTokenExpiringSoon(current)
                ) {
                    _sessionFlow.value = current
                    return Result.success(current)
                }

                val refreshToken = current.refreshToken?.trim()?.takeIf { it.isNotEmpty() }
                if (refreshToken == null) {
                    invalidateLocalSessionLocked()
                    return Result.failure(
                        SessionInvalidatedException("Session expired. Please sign in again."),
                    )
                }

                val existing = inFlightRefresh
                if (existing != null &&
                    existing.generation == startGen &&
                    existing.serverUrl == current.serverUrl &&
                    existing.refreshToken == refreshToken
                ) {
                    joinDeferred = existing.deferred
                } else {
                    val created = InFlightRefresh(
                        generation = startGen,
                        serverUrl = current.serverUrl,
                        refreshToken = refreshToken,
                        deferred = CompletableDeferred(),
                    )
                    inFlightRefresh = created
                    ownedEntry = created
                }
            }
        }

        joinDeferred?.let { return it.await() }

        val entry = ownedEntry ?: return Result.failure(IllegalStateException("Refresh entry missing"))
        // Execute the single-flight refresh on an isolated supervisor scope so cancelling one caller
        // awaiting entry.deferred does not cancel or fail the shared refresh for other callers.
        refreshScope.launch {
            val finalResult: Result<UserSession> = try {
                val networkRes = api.refreshSession(entry.serverUrl, entry.refreshToken)

                refreshMutex.withLock {
                    synchronized(stateLock) {
                        if (inFlightRefresh === entry) {
                            inFlightRefresh = null
                        }
                        val latest = sessionStore.load()
                        val latestGen = sessionStore.generation()
                        val sameSession = latestGen == entry.generation &&
                            latest.serverUrl == entry.serverUrl &&
                            latest.refreshToken == entry.refreshToken

                        if (!sameSession) {
                            // A newer sign-out, server switch, or re-login occurred while refresh was in flight.
                            // Discard the stale refresh result without modifying SessionStore or invalidating.
                            Result.failure(SessionInvalidatedException("Session changed while refreshing."))
                        } else {
                            networkRes.fold(
                                onSuccess = { auth ->
                                    val updated = UserSession(
                                        serverUrl = latest.serverUrl,
                                        accessToken = auth.accessToken,
                                        userId = auth.userId,
                                        displayName = auth.displayName,
                                        ageVerified = auth.ageVerified,
                                        avatarId = auth.avatarId ?: latest.avatarId,
                                        refreshToken = auth.refreshToken ?: entry.refreshToken,
                                        expiresAtSecs = auth.expiresAtSecs,
                                        refreshExpiresAtSecs = auth.refreshExpiresAtSecs ?: latest.refreshExpiresAtSecs,
                                        sessionId = auth.sessionId ?: latest.sessionId,
                                        provider = auth.provider ?: latest.provider,
                                    )
                                    sessionStore.save(updated)
                                    val persisted = sessionStore.load()
                                    _sessionFlow.value = persisted
                                    Result.success(persisted)
                                },
                                onFailure = { err ->
                                    val httpErr = err as? ApiHttpException
                                    if (httpErr != null && (httpErr.statusCode == 401 || httpErr.statusCode == 403)) {
                                        invalidateLocalSessionLocked()
                                    }
                                    Result.failure(err)
                                },
                            )
                        }
                    }
                }
            } catch (t: Throwable) {
                synchronized(stateLock) {
                    if (inFlightRefresh === entry) {
                        inFlightRefresh = null
                    }
                }
                entry.deferred.complete(Result.failure(t))
                if (t is CancellationException) throw t
                return@launch
            }
            entry.deferred.complete(finalResult)
        }
        return entry.deferred.await()
    }

    suspend fun logout(allSessions: Boolean = false): Result<LogoutResponse?> {
        val current = currentSession()
        clearSession()
        val hasToken = current.accessToken.isNotBlank() || !current.refreshToken.isNullOrBlank()
        return if (current.serverUrl.isNotBlank() && hasToken) {
            api.logout(
                baseUrl = current.serverUrl,
                accessToken = current.accessToken.takeIf { it.isNotBlank() },
                refreshToken = current.refreshToken,
                allSessions = allSessions,
            )
        } else {
            Result.success(null)
        }
    }

    private fun invalidateLocalSessionLocked() {
        inFlightRefresh = null
        sessionStore.clearAuth()
        _sessionFlow.value = sessionStore.load()
        _sessionInvalidatedEvents.tryEmit(Unit)
    }

    companion object {
        fun decodeJwtExpEpochSecs(jwt: String): Long? {
            val parts = jwt.trim().split('.')
            if (parts.size < 2) return null
            val decodedBytes = decodeBase64Url(parts[1]) ?: return null
            val jsonText = decodedBytes.toString(Charsets.UTF_8)
            return runCatching { MiniJson.parseObject(jsonText).optLongOrNull("exp") }.getOrNull()
        }

        internal fun decodeBase64Url(input: String): ByteArray? {
            val clean = input.trim().replace('-', '+').replace('_', '/')
            if (clean.isEmpty()) return null
            val padded = when (clean.length % 4) {
                0 -> clean
                2 -> "$clean=="
                3 -> "$clean="
                else -> return null
            }
            val out = ByteArray((padded.length * 3) / 4)
            var outIdx = 0
            var i = 0
            while (i < padded.length) {
                val c0 = base64CharValue(padded[i])
                val c1 = base64CharValue(padded[i + 1])
                val c2 = if (padded[i + 2] == '=') -2 else base64CharValue(padded[i + 2])
                val c3 = if (padded[i + 3] == '=') -2 else base64CharValue(padded[i + 3])
                if (c0 < 0 || c1 < 0 || c2 == -1 || c3 == -1) return null

                val triple = (c0 shl 18) or (c1 shl 12) or
                    ((if (c2 >= 0) c2 else 0) shl 6) or
                    (if (c3 >= 0) c3 else 0)
                out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
                if (c2 >= 0) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
                if (c3 >= 0) out[outIdx++] = (triple and 0xFF).toByte()
                i += 4
            }
            return out.copyOf(outIdx)
        }

        internal fun encodeBase64Url(bytes: ByteArray): String {
            val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
            val sb = StringBuilder((bytes.size * 4 + 2) / 3)
            var i = 0
            while (i < bytes.size) {
                val b0 = bytes[i].toInt() and 0xFF
                val hasB1 = i + 1 < bytes.size
                val hasB2 = i + 2 < bytes.size
                val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
                val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

                val triple = (b0 shl 16) or (b1 shl 8) or b2
                sb.append(alphabet[(triple ushr 18) and 0x3F])
                sb.append(alphabet[(triple ushr 12) and 0x3F])
                if (hasB1) sb.append(alphabet[(triple ushr 6) and 0x3F])
                if (hasB2) sb.append(alphabet[triple and 0x3F])
                i += 3
            }
            return sb.toString()
        }

        private fun base64CharValue(ch: Char): Int = when (ch) {
            in 'A'..'Z' -> ch.code - 'A'.code
            in 'a'..'z' -> ch.code - 'a'.code + 26
            in '0'..'9' -> ch.code - '0'.code + 52
            '+' -> 62
            '/' -> 63
            else -> -1
        }
    }
}
