package com.example.clubpoker.data

import com.example.clubpoker.proto.GameVariant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

data class AuthResponse(
    val accessToken: String,
    val userId: Long,
    val displayName: String,
    val ageVerified: Boolean,
    val isNewUser: Boolean,
    val avatarId: String? = null,
    val refreshToken: String? = null,
    val expiresAtSecs: Long? = null,
    val refreshExpiresAtSecs: Long? = null,
    val sessionId: String? = null,
    val provider: String? = null,
)

class ApiHttpException(
    val statusCode: Int,
    val errorCode: String?,
    message: String,
    val suggestions: List<String> = emptyList(),
    val retryAfterSecs: Long? = null,
) : IllegalStateException(message)

private val HTTP_PREFIX_REGEX = Regex("""^HTTP\s+\d+(?:\s*\([^)]*\))?:?\s*""", RegexOption.IGNORE_CASE)
private val RUST_DEBUG_VARIANT_REGEX = Regex("""^[A-Z][A-Za-z0-9]+(\s*\(.*\)|\s*\{.*\})$""")
private val SNAKE_CASE_CODE_REGEX = Regex("""^[a-z][a-z0-9_]{2,}$""")

fun formatUserFriendlyError(
    raw: String?,
    fallback: String = "Something went wrong. Please try again.",
    statusCode: Int? = null,
    errorCode: String? = null,
): String {
    val normCode = errorCode?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
    val trimmed = raw?.trim().orEmpty()
    val stripped = trimmed.replace(HTTP_PREFIX_REGEX, "").trim()
    val lower = stripped.lowercase(Locale.US)
    val rawLower = trimmed.lowercase(Locale.US)

    if (normCode != null) {
        when (normCode) {
            "age_verification_required" -> return "Please confirm you are 18+ to continue."
            "not_a_club_member" -> return "Only approved members of this club can access this."
            "insufficient_credits" -> return "You don't have enough hosting credits. Top up your wallet to join or launch a table."
            "manager_cap_exceeded" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "Your club hosting spend limit has been reached."
            "billing_error" -> {
                if ("insufficientcredits" in lower || "insufficient credits" in lower) {
                    return "You don't have enough hosting credits. Top up your wallet to join or launch a table."
                }
                if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) {
                    return stripped
                }
                return "You don't have enough hosting credits. Top up your wallet to continue."
            }
            "promo_not_found" -> return "Promo code not found. Check the spelling and try again."
            "invalid_promo_code" -> return "Invalid promo code."
            "promo_already_redeemed" -> return "You have already redeemed this promo code."
            "promo_exhausted" -> return "This promo code has reached its redemption limit."
            "rate_limited" -> {
                if (stripped.isNotEmpty() && stripped.contains("second", ignoreCase = true)) {
                    return stripped
                }
                return "Too many attempts. Please wait a moment and try again."
            }
            "invalid_phone_number" -> return "Please enter a valid phone number in international format."
            "phone_region_unsupported" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "SMS verification is not currently available for this region."
            "invalid_otp_code" -> return "Invalid verification code. Please check and try again."
            "otp_expired" -> return "Your verification code has expired. Please request a new one."
            "otp_locked_out" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "Too many failed verification attempts. Please wait and try again."
            "provider_already_bound" -> return "This phone number or sign-in account is already linked."
            "sms_delivery_failed" -> return "Unable to send verification code right now. Please try again."
            "phone_auth_not_configured" -> return "Phone number sign-in is not currently available."
            "account_suspended" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "Your account has been suspended."
            "tournaments_disabled" -> return "Club tournaments are not currently enabled."
            "stats_disabled" -> return "Table Intel & Smart HUD is currently disabled."
            "display_name_taken" -> return "That player name is already taken. Try one of the suggestions below."
            "display_name_reserved" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "That player name is reserved. Please pick another name."
            "display_name_cooldown" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "You can change your player name once every 30 days."
            "club_nicknames_removed" -> return "Club nicknames are no longer used. Update your player name from your profile."
            "club_nickname_taken" -> return "That club nickname is already taken. Try one of the suggestions below."
            "club_nickname_reserved" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "That club nickname is reserved. Please pick another name."
            "nickname_locked" -> return "Club nicknames are locked by the club admin."
            "invalid_nickname" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "Club nickname must be 2 to 24 letters or numbers."
            "seated_at_active_table" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped)) stripped else "Stand up from your active table before changing your name."
            "pro_required" -> return "Upgrade to Table Intel Pro to unlock this feature."
            "not_found" -> return if (stripped.isNotEmpty() && !looksTechnicalError(stripped) && !stripped.equals("not found", ignoreCase = true)) stripped else "This item could not be found."
        }
    }

    // Known engine / gameplay tokens
    when {
        "seatoccupied" in lower -> return "That seat is already taken."
        "playeralreadyseated" in lower || "alreadyseated" in lower -> return "You are already seated at this table."
        "handinprogress" in lower -> return "A hand is already in progress."
        "notenoughplayers" in lower || "insufficientplayers" in lower -> return "Need at least 2 players to deal."
        "invalidbuyin" in lower -> return "Buy-in is outside the table limits."
        "notyourturn" in lower -> return "It isn't your turn to act."
        "tablefull" in lower -> return "This table is full."
        "tablepaused" in lower -> return "This table is currently paused."
        "invalidaction" in lower -> return "That action isn't available right now."
    }

    // Network / connectivity messages
    when {
        "unknownhost" in rawLower || "unable to resolve host" in rawLower || "failed to connect" in rawLower ||
            "enotfound" in rawLower || "econnrefused" in rawLower || "econnreset" in rawLower ||
            "connection refused" in rawLower || "network is unreachable" in rawLower ->
            return "Couldn't connect to the server. Please check your internet connection."
        "sockettimeout" in rawLower || "timed out" in rawLower || "timeout" in rawLower ->
            return "Request timed out. Please try again."
        "sslexception" in rawLower || "certificate" in rawLower || "handshake" in rawLower ->
            return "Secure connection failed. Please try again."
    }

    if (statusCode != null) {
        if (statusCode >= 500) return "Something went wrong on our end. Please try again."
        if (statusCode == 401) return "Your session has expired. Please sign in again."
        if (statusCode == 402) {
            if ("insufficientcredits" in lower || looksTechnicalError(stripped) || stripped.isEmpty()) {
                return "You don't have enough hosting credits. Top up your wallet to join or launch a table."
            }
        }
        if (statusCode == 429) return "Too many requests. Please wait a moment and try again."
    }

    if (stripped.isEmpty() || looksTechnicalError(stripped)) {
        return fallback
    }

    return stripped.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
    }
}

private fun looksTechnicalError(text: String): Boolean {
    if (text.isBlank()) return true
    if (RUST_DEBUG_VARIANT_REGEX.matches(text)) return true
    if (SNAKE_CASE_CODE_REGEX.matches(text)) return true
    val lower = text.lowercase(Locale.US)
    val markers = listOf(
        "sqlx", "postgres", "relation \"", "exception", "java.", "kotlin.", "okhttp",
        "retrofit", "unexpected end of stream", "<!doctype", "<html", "status code",
        "http 5", "http 4", "decode", "parse error", "json", "stacktrace", "panic",
        "internal server error", "bad gateway", "service unavailable",
    )
    if (markers.any { it in lower }) return true
    if (lower == "null" || lower == "cancelled" || lower == "canceled") return true
    return false
}

fun Throwable.userFriendlyMessage(
    fallback: String = "Something went wrong. Please try again.",
): String = when (this) {
    is ApiHttpException -> formatUserFriendlyError(
        raw = message,
        fallback = fallback,
        statusCode = statusCode,
        errorCode = errorCode,
    )
    is UnknownHostException, is ConnectException ->
        "Couldn't connect to the server. Please check your internet connection."
    is SocketTimeoutException ->
        "Request timed out. Please try again."
    is SSLException ->
        "Secure connection failed. Please try again."
    is IOException ->
        "Network error. Please check your connection and try again."
    else -> formatUserFriendlyError(raw = message, fallback = fallback)
}

val Throwable.userFriendlyMessage: String
    get() = userFriendlyMessage()

/**
 * Cancellation-safe variant of [runCatching] for suspending code paths.
 * Always rethrows [CancellationException] so structured concurrency is preserved.
 */
inline fun <T> runSuspendCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (ce: CancellationException) {
    throw ce
} catch (t: Throwable) {
    Result.failure(t)
}

data class CreatedTable(
    val tableId: Long,
    val roomCode: String,
)

data class TopUpResult(
    val tableId: Long,
    val amount: Long,
    val pending: Boolean,
    val stack: Long,
    val pendingTopup: Long,
    val pendingApproval: Boolean = false,
    val requestId: Long? = null,
)

data class ActiveTableSummary(
    val tableId: Long,
    val roomCode: String?,
    val tableName: String,
    val variant: String,
    val smallBlind: Long,
    val bigBlind: Long,
    val minBuyin: Long,
    val maxBuyin: Long,
    val maxSeats: Int,
    val seatedPlayers: Int,
    val clubId: Long? = null,
    val clubName: String? = null,
    val canTerminate: Boolean = false,
    val terminating: Boolean = false,
    val isHeroSeated: Boolean = false,
    val isHeroTurn: Boolean = false,
    val isQuickSeat: Boolean = false,
    val tournamentId: Long? = null,
    val tournamentName: String? = null,
    val launchedByUserId: Long = 0L,
    val launchedByName: String? = null,
)

data class CreateTableParams(
    val tableName: String,
    val variant: String = "NLH",
    val maxSeats: Int = 6,
    val smallBlind: Long = 10,
    val bigBlind: Long = 20,
    val minBuyin: Long = 400,
    val maxBuyin: Long = 2000,
    val actionClockMs: Long? = 20_000L,
    val disconnectGraceMs: Long = 60_000L,
    val allowRunItTwice: Boolean = true,
    val allowRabbitHunt: Boolean = true,
    val allowUtgStraddle: Boolean = false,
    val allowMississippiStraddle: Boolean = false,
    val timebankInitialMs: Long = 30_000L,
    val timebankMaxChips: Int = 3,
    val timebankReplenishHands: Int = 10,
    val requireBuyinApproval: Boolean = false,
)

class PokerApiClient(
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val reqBuilder = chain.request().newBuilder()
                .header("X-Platform", "android")
                .header("X-App-Platform", "android")
                .header("X-App-Version", com.example.clubpoker.BuildConfig.VERSION_NAME)
                .header("X-App-Build", com.example.clubpoker.BuildConfig.VERSION_CODE.toString())
                .header(
                    "User-Agent",
                    "AceKicker-Android/${com.example.clubpoker.BuildConfig.VERSION_NAME} (${com.example.clubpoker.BuildConfig.VERSION_CODE})",
                )
            currentDeviceId()?.let { reqBuilder.header(HEADER_DEVICE_ID, it) }
            chain.proceed(reqBuilder.build())
        }
        .build(),
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var sessionManager: AuthSessionManager? = null

    fun attachSessionManager(manager: AuthSessionManager?) {
        sessionManager = manager
    }

    fun sessionManagerOrNull(): AuthSessionManager? = sessionManager

    fun deviceId(): String? =
        sessionManager?.deviceId()?.trim()?.lowercase(java.util.Locale.ROOT)?.takeIf { it.isNotEmpty() }
            ?: currentDeviceId()

    fun normalizeAndValidateServerUrl(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim().trimEnd('/')
        require(trimmed.isNotEmpty()) { "Server URL cannot be empty" }
        require(!trimmed.any { it.isWhitespace() }) { "Server URL must not contain whitespace" }

        val candidate = if (trimmed.contains("://")) {
            val scheme = trimmed.substringBefore("://").lowercase()
            require(scheme == "http" || scheme == "https") {
                "Unsupported URL scheme '$scheme' (only http or https is allowed)"
            }
            val rest = trimmed.substringAfter("://")
            require(rest.isNotEmpty()) { "Server URL host cannot be empty" }
            "$scheme://$rest"
        } else {
            // Bare hostname or host:port — reject non-HTTP scheme syntax like "ftp:foo" or "mailto:a@b"
            val authority = trimmed.substringBefore('/')
            if (authority.contains(':')) {
                val portStr = authority.substringAfterLast(':')
                val port = portStr.toIntOrNull()
                require(port != null && port in 1..65535) { "Invalid server URL or port" }
            }
            "http://$trimmed"
        }

        val parsed = candidate.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid server URL")
        require(parsed.username.isEmpty() && parsed.password.isEmpty()) {
            "Server URL must not contain credentials"
        }
        require(parsed.query == null && parsed.fragment == null) {
            "Server URL must not contain query parameters or fragments"
        }
        val host = parsed.host
        require(host.isNotBlank()) { "Server URL host cannot be empty" }

        val isLocal = ServerEnvironment.isPrivateLanHost(host)

        val finalUrl = if (!isLocal && parsed.scheme == "http") {
            val builder = parsed.newBuilder().scheme("https")
            if (parsed.port == 80) {
                builder.port(443)
            }
            builder.build()
        } else {
            parsed
        }

        finalUrl.toString().trimEnd('/')
    }

    private fun resolveBaseUrl(raw: String): String =
        normalizeAndValidateServerUrl(raw).getOrThrow()

    private fun encodeSegment(segment: String): String =
        URLEncoder.encode(segment.trim(), Charsets.UTF_8.name()).replace("+", "%20")

    private fun parseHttpError(code: Int, body: String, retryAfterHeader: String? = null): ApiHttpException {
        val trimmed = body.trim()
        val parsed = runCatching { MiniJson.parseObject(trimmed) }.getOrNull()
        val errCode = parsed?.optStringOrNull("code")?.trim()?.takeIf { it.isNotEmpty() }
            ?: parsed?.optStringOrNull("error")?.trim()
        val suggestions = parsed?.optStringList("suggestions").orEmpty()
        val retryAfterSecs = parsed?.optLongOrNull("retry_after_secs")
            ?: retryAfterHeader?.trim()?.toLongOrNull()
        val msg = if (parsed != null) {
            val message = parsed.optStringOrNull("message")?.trim()
            if (!message.isNullOrBlank()) {
                if (!errCode.isNullOrBlank()) "HTTP $code ($errCode): $message" else "HTTP $code: $message"
            } else if (!errCode.isNullOrBlank()) {
                "HTTP $code: $errCode"
            } else {
                if (trimmed.isNotBlank()) "HTTP $code: $trimmed" else "HTTP $code"
            }
        } else {
            if (trimmed.isNotBlank()) "HTTP $code: $trimmed" else "HTTP $code"
        }
        return ApiHttpException(
            statusCode = code,
            errorCode = errCode,
            message = msg,
            suggestions = suggestions,
            retryAfterSecs = retryAfterSecs,
        )
    }

    private suspend inline fun <T> executeAuthenticated(
        baseUrl: String,
        passedJwt: String,
        crossinline buildRequest: (root: String, bearerJwt: String) -> Request,
        crossinline parseResponse: (code: Int, body: String) -> T,
    ): Result<T> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(baseUrl)
            val mgr = sessionManager
            val mgrToken = mgr?.currentAccessToken()
            val initialJwt = mgrToken ?: passedJwt.trim()
            val firstReq = buildRequest(root, initialJwt)
            var needsRefresh = false
            val firstValue = httpClient.newCall(firstReq).execute().use { resp ->
                if (resp.code == 401 && mgr != null && mgrToken != null) {
                    needsRefresh = true
                    null
                } else {
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw parseHttpError(resp.code, body, resp.header("Retry-After"))
                    parseResponse(resp.code, body)
                }
            }
            if (!needsRefresh || mgr == null) {
                @Suppress("UNCHECKED_CAST")
                return@runSuspendCatching firstValue as T
            }
            val refreshed = mgr.refreshIfNeeded(failedAccessToken = initialJwt).getOrThrow()
            val retryReq = buildRequest(root, refreshed.accessToken.trim())
            httpClient.newCall(retryReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw parseHttpError(resp.code, body, resp.header("Retry-After"))
                parseResponse(resp.code, body)
            }
        }
    }

    private suspend inline fun executeAuthenticatedBytes(
        baseUrl: String,
        passedJwt: String,
        crossinline buildRequest: (root: String, bearerJwt: String) -> Request,
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(baseUrl)
            val mgr = sessionManager
            val mgrToken = mgr?.currentAccessToken()
            val initialJwt = mgrToken ?: passedJwt.trim()
            val firstReq = buildRequest(root, initialJwt)
            var needsRefresh = false
            val firstValue = httpClient.newCall(firstReq).execute().use { resp ->
                if (resp.code == 401 && mgr != null && mgrToken != null) {
                    needsRefresh = true
                    null
                } else {
                    if (!resp.isSuccessful) {
                        val reqId = resp.header("X-Request-Id") ?: "-"
                        DiagnosticBreadcrumbBuffer.shared.record(
                            "http",
                            "${resp.request.method} ${resp.request.url.encodedPath} -> ${resp.code} req_id=$reqId",
                        )
                        val errBody = resp.body?.string().orEmpty()
                        throw parseHttpError(resp.code, errBody)
                    }
                    resp.body?.bytes() ?: ByteArray(0)
                }
            }
            if (!needsRefresh || mgr == null) {
                return@runSuspendCatching firstValue ?: ByteArray(0)
            }
            val refreshed = mgr.refreshIfNeeded(failedAccessToken = initialJwt).getOrThrow()
            val retryReq = buildRequest(root, refreshed.accessToken.trim())
            httpClient.newCall(retryReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val reqId = resp.header("X-Request-Id") ?: "-"
                    DiagnosticBreadcrumbBuffer.shared.record(
                        "http",
                        "${resp.request.method} ${resp.request.url.encodedPath} -> ${resp.code} req_id=$reqId",
                    )
                    val errBody = resp.body?.string().orEmpty()
                    throw parseHttpError(resp.code, errBody)
                }
                resp.body?.bytes() ?: ByteArray(0)
            }
        }
    }

    suspend fun getAuthProviders(baseUrl: String): Result<AuthProvidersResponse> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                val root = resolveBaseUrl(baseUrl)
                val req = Request.Builder()
                    .url("$root/v1/auth/providers")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw parseHttpError(resp.code, body)
                    parseAuthProvidersResponse(MiniJson.parseObject(body))
                }
            }
        }

    private fun parseAuthProvidersResponse(obj: Map<String, Any?>): AuthProvidersResponse {
        val googleObj = obj.optObjOrNull("google")
        val appleObj = obj.optObjOrNull("apple")
        val facebookObj = obj.optObjOrNull("facebook")
        val phoneObj = obj.optObjOrNull("phone")
        return AuthProvidersResponse(
            devLoginEnabled = obj.optBool("dev_login_enabled", true),
            google = GoogleProviderConfig(
                enabled = googleObj?.optBool("enabled", false) ?: false,
                clientId = googleObj?.optStringOrNull("client_id"),
                iosClientId = googleObj?.optStringOrNull("ios_client_id"),
                androidClientId = googleObj?.optStringOrNull("android_client_id"),
                redirectUri = googleObj?.optStringOrNull("redirect_uri"),
                scopes = googleObj?.optStringList("scopes")?.takeIf { it.isNotEmpty() }
                    ?: listOf("openid", "email", "profile"),
            ),
            apple = AppleProviderConfig(
                enabled = appleObj?.optBool("enabled", false) ?: false,
                serviceId = appleObj?.optStringOrNull("service_id"),
                bundleId = appleObj?.optStringOrNull("bundle_id"),
                redirectUri = appleObj?.optStringOrNull("redirect_uri"),
                scopes = appleObj?.optStringList("scopes")?.takeIf { it.isNotEmpty() }
                    ?: listOf("name", "email"),
            ),
            facebook = FacebookProviderConfig(
                enabled = facebookObj?.optBool("enabled", false) ?: false,
                appId = facebookObj?.optStringOrNull("app_id"),
                redirectUri = facebookObj?.optStringOrNull("redirect_uri"),
                oauthSupported = facebookObj?.optBool("oauth_supported", false) ?: false,
                limitedLoginSupported = facebookObj?.optBool("limited_login_supported", false) ?: false,
                scopes = facebookObj?.optStringList("scopes")?.takeIf { it.isNotEmpty() }
                    ?: listOf("public_profile", "email"),
            ),
            phone = PhoneProviderConfig(
                enabled = phoneObj?.optBool("enabled", false) ?: false,
                otpLength = (phoneObj?.optIntOrNull("otp_length") ?: 6).coerceIn(4, 10),
                resendCooldownSecs = (phoneObj?.optLongOrNull("resend_cooldown_secs") ?: 60L).coerceAtLeast(1L),
                allowedCountryCodes = phoneObj?.optStringList("allowed_country_codes")
                    ?.map { it.trim().trimStart('+') }
                    ?.filter { it.isNotEmpty() }
                    ?: emptyList(),
                indiaDltEnabled = phoneObj?.optBool("india_dlt_enabled", false) ?: false,
                defaultCountryCode = phoneObj?.optStringOrNull("default_country_code")
                    ?.trim()
                    ?.trimStart('+')
                    ?.takeIf { it.isNotEmpty() }
                    ?: "1",
            ),
        )
    }

    suspend fun requestPhoneOtp(
        baseUrl: String,
        phone: String,
    ): Result<PhoneOtpDispatchResponse> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(baseUrl)
            val payload = MiniJson.stringify(
                MiniJson.objOf("phone" to phone.trim()),
            )
            val req = Request.Builder()
                .url("$root/v1/auth/phone/request")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw parseHttpError(resp.code, body, resp.header("Retry-After"))
                }
                val obj = MiniJson.parseObject(body)
                PhoneOtpDispatchResponse(
                    sent = obj.optBool("sent", true),
                    phoneMasked = obj.optStringOrNull("phone_masked").orEmpty(),
                    expiresInSecs = obj.optLongOrNull("expires_in_secs") ?: 300L,
                    resendCooldownSecs = obj.optLongOrNull("resend_cooldown_secs") ?: 60L,
                )
            }
        }
    }

    suspend fun verifyPhoneOtp(
        baseUrl: String,
        phone: String,
        code: String,
        displayName: String? = null,
    ): Result<AuthResponse> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(baseUrl)
            val payloadMap = linkedMapOf<String, Any?>(
                "phone" to phone.trim(),
                "code" to code.trim(),
            )
            if (!displayName.isNullOrBlank()) {
                payloadMap["display_name"] = displayName.trim()
            }
            val req = Request.Builder()
                .url("$root/v1/auth/phone/verify")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw parseHttpError(resp.code, body, resp.header("Retry-After"))
                }
                parseAuthResponse(MiniJson.parseObject(body))
            }
        }
    }

    suspend fun linkPhoneOtp(
        baseUrl: String,
        authJwt: String,
        phone: String,
        code: String,
    ): Result<PhoneLinkResponse> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "phone" to phone.trim(),
                    "code" to code.trim(),
                ),
            )
            Request.Builder()
                .url("$root/v1/auth/phone/link")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            PhoneLinkResponse(
                linked = obj.optBool("linked", true),
                userId = obj.reqLong("user_id"),
                phoneMasked = obj.optStringOrNull("phone_masked").orEmpty(),
            )
        },
    )

    suspend fun googleSignIn(
        baseUrl: String,
        idToken: String? = null,
        displayName: String? = null,
        code: String? = null,
        codeVerifier: String? = null,
        redirectUri: String? = null,
        clientId: String? = null,
        nonce: String? = null,
    ): Result<AuthResponse> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(baseUrl)
            val payloadMap = linkedMapOf<String, Any?>()
            if (!idToken.isNullOrBlank()) payloadMap["id_token"] = idToken.trim()
            if (!code.isNullOrBlank()) payloadMap["code"] = code.trim()
            if (!codeVerifier.isNullOrBlank()) payloadMap["code_verifier"] = codeVerifier.trim()
            if (!redirectUri.isNullOrBlank()) payloadMap["redirect_uri"] = redirectUri.trim()
            if (!clientId.isNullOrBlank()) payloadMap["client_id"] = clientId.trim()
            if (!nonce.isNullOrBlank()) payloadMap["nonce"] = nonce.trim()
            if (!displayName.isNullOrBlank()) payloadMap["display_name"] = displayName.trim()
            val req = Request.Builder()
                .url("$root/v1/auth/google")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw parseHttpError(resp.code, body)
                parseAuthResponse(MiniJson.parseObject(body))
            }
        }
    }

    suspend fun appleSignIn(
        baseUrl: String,
        idToken: String? = null,
        authorizationCode: String? = null,
        codeVerifier: String? = null,
        redirectUri: String? = null,
        clientId: String? = null,
        nonce: String? = null,
        fullName: String? = null,
        displayName: String? = null,
    ): Result<AuthResponse> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(baseUrl)
            val payloadMap = linkedMapOf<String, Any?>()
            if (!idToken.isNullOrBlank()) payloadMap["id_token"] = idToken.trim()
            if (!authorizationCode.isNullOrBlank()) payloadMap["authorization_code"] = authorizationCode.trim()
            if (!codeVerifier.isNullOrBlank()) payloadMap["code_verifier"] = codeVerifier.trim()
            if (!redirectUri.isNullOrBlank()) payloadMap["redirect_uri"] = redirectUri.trim()
            if (!clientId.isNullOrBlank()) payloadMap["client_id"] = clientId.trim()
            if (!nonce.isNullOrBlank()) payloadMap["nonce"] = nonce.trim()
            if (!fullName.isNullOrBlank()) payloadMap["full_name"] = fullName.trim()
            if (!displayName.isNullOrBlank()) payloadMap["display_name"] = displayName.trim()
            val req = Request.Builder()
                .url("$root/v1/auth/apple")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw parseHttpError(resp.code, body)
                parseAuthResponse(MiniJson.parseObject(body))
            }
        }
    }

    suspend fun facebookSignIn(
        baseUrl: String,
        idToken: String? = null,
        accessToken: String? = null,
        code: String? = null,
        codeVerifier: String? = null,
        redirectUri: String? = null,
        nonce: String? = null,
        displayName: String? = null,
    ): Result<AuthResponse> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(baseUrl)
            val payloadMap = linkedMapOf<String, Any?>()
            if (!idToken.isNullOrBlank()) payloadMap["id_token"] = idToken.trim()
            if (!accessToken.isNullOrBlank()) payloadMap["access_token"] = accessToken.trim()
            if (!code.isNullOrBlank()) payloadMap["code"] = code.trim()
            if (!codeVerifier.isNullOrBlank()) payloadMap["code_verifier"] = codeVerifier.trim()
            if (!redirectUri.isNullOrBlank()) payloadMap["redirect_uri"] = redirectUri.trim()
            if (!nonce.isNullOrBlank()) payloadMap["nonce"] = nonce.trim()
            if (!displayName.isNullOrBlank()) payloadMap["display_name"] = displayName.trim()
            val req = Request.Builder()
                .url("$root/v1/auth/facebook")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw parseHttpError(resp.code, body)
                parseAuthResponse(MiniJson.parseObject(body))
            }
        }
    }

    suspend fun refreshSession(baseUrl: String, refreshToken: String): Result<AuthResponse> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                val root = resolveBaseUrl(baseUrl)
                val payload = MiniJson.stringify(
                    MiniJson.objOf("refresh_token" to refreshToken.trim()),
                )
                val req = Request.Builder()
                    .url("$root/v1/auth/refresh")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw parseHttpError(resp.code, body)
                    parseAuthResponse(MiniJson.parseObject(body))
                }
            }
        }

    suspend fun logout(
        baseUrl: String,
        accessToken: String? = null,
        refreshToken: String? = null,
        allSessions: Boolean = false,
    ): Result<LogoutResponse> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(baseUrl)
            val payloadMap = linkedMapOf<String, Any?>("all_sessions" to allSessions)
            if (!refreshToken.isNullOrBlank()) {
                payloadMap["refresh_token"] = refreshToken.trim()
            }
            val builder = Request.Builder()
                .url("$root/v1/auth/logout")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer ${accessToken.trim()}")
            }
            httpClient.newCall(builder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw parseHttpError(resp.code, body)
                val obj = MiniJson.parseObject(body)
                LogoutResponse(
                    loggedOut = obj.optBool("logged_out", true),
                    revokedSessions = obj.optLongOrNull("revoked_sessions") ?: 0L,
                )
            }
        }
    }

    suspend fun devSignIn(baseUrl: String, displayName: String): Result<AuthResponse> =
        withContext(Dispatchers.IO) {
            runSuspendCatching {
                val root = resolveBaseUrl(baseUrl)
                val payload = MiniJson.stringify(
                    MiniJson.objOf("display_name" to displayName.trim()),
                )
                val req = Request.Builder()
                    .url("$root/v1/auth/dev")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw parseHttpError(resp.code, body)
                    parseAuthResponse(MiniJson.parseObject(body))
                }
            }
        }

    private fun parseAuthResponse(obj: Map<String, Any?>): AuthResponse = AuthResponse(
        accessToken = obj.reqString("access_token"),
        userId = obj.reqLong("user_id"),
        displayName = formatPlayerDisplayName(obj.optStringOrNull("display_name") ?: "Player"),
        ageVerified = obj.optBool("age_verified_18_plus", false),
        isNewUser = obj.optBool("is_new_user", false),
        avatarId = obj.optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() },
        refreshToken = obj.optStringOrNull("refresh_token")?.takeIf { it.isNotBlank() },
        expiresAtSecs = obj.optLongOrNull("expires_at_secs"),
        refreshExpiresAtSecs = obj.optLongOrNull("refresh_expires_at_secs"),
        sessionId = obj.optStringOrNull("session_id")?.takeIf { it.isNotBlank() },
        provider = obj.optStringOrNull("provider")?.takeIf { it.isNotBlank() },
    )

    suspend fun getMyProfile(baseUrl: String, authJwt: String): Result<UserProfileResult> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/users/me")
                    .header("Authorization", "Bearer $jwt")
                    .get()
                    .build()
            },
            parseResponse = { _, body ->
                val obj = MiniJson.parseObject(body)
                UserProfileResult(
                    displayName = obj.optStringOrNull("display_name")?.trim()?.takeIf { it.isNotEmpty() }?.let { formatPlayerDisplayName(it) }.orEmpty(),
                    avatarId = obj.optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() },
                )
            },
        )

    suspend fun getMyAvatar(baseUrl: String, authJwt: String): Result<String?> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/users/me")
                    .header("Authorization", "Bearer $jwt")
                    .get()
                    .build()
            },
            parseResponse = { _, body ->
                MiniJson.parseObject(body).optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() }
            },
        )

    suspend fun updateMyAvatar(
        baseUrl: String,
        authJwt: String,
        avatarId: String?,
    ): Result<String?> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(MiniJson.objOf("avatar_id" to avatarId))
            Request.Builder()
                .url("$root/v1/users/me/avatar")
                .header("Authorization", "Bearer $jwt")
                .put(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            MiniJson.parseObject(body).optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() }
        },
    )

    suspend fun updateMyProfile(
        baseUrl: String,
        authJwt: String,
        displayName: String,
        avatarId: String?,
    ): Result<UserProfileResult> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "display_name" to displayName.trim(),
                    "avatar_id" to avatarId,
                    "update_avatar" to true,
                ),
            )
            Request.Builder()
                .url("$root/v1/users/me/profile")
                .header("Authorization", "Bearer $jwt")
                .put(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            UserProfileResult(
                displayName = obj.optStringOrNull("display_name")?.trim()?.takeIf { it.isNotEmpty() }?.let { formatPlayerDisplayName(it) }.orEmpty(),
                avatarId = obj.optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() },
            )
        },
    )

    suspend fun deleteMyAccount(baseUrl: String, authJwt: String): Result<Unit> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/users/me")
                    .header("Authorization", "Bearer $jwt")
                    .delete()
                    .build()
            },
            parseResponse = { _, _ -> Unit },
        )

    suspend fun listBlockedUsers(baseUrl: String, authJwt: String): Result<List<Long>> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/moderation/blocks")
                    .header("Authorization", "Bearer $jwt")
                    .get()
                    .build()
            },
            parseResponse = { _, body ->
                val obj = MiniJson.parseObject(body)
                obj.optLongList("blocked_user_ids")
            },
        )

    suspend fun blockUser(baseUrl: String, authJwt: String, targetUserId: Long): Result<Unit> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                val payload = MiniJson.stringify(MiniJson.objOf("target_user_id" to targetUserId))
                Request.Builder()
                    .url("$root/v1/moderation/blocks")
                    .header("Authorization", "Bearer $jwt")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
            },
            parseResponse = { _, _ -> Unit },
        )

    suspend fun unblockUser(baseUrl: String, authJwt: String, targetUserId: Long): Result<Unit> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/moderation/blocks/$targetUserId")
                    .header("Authorization", "Bearer $jwt")
                    .delete()
                    .build()
            },
            parseResponse = { _, _ -> Unit },
        )

    suspend fun submitAbuseReport(
        baseUrl: String,
        authJwt: String,
        targetUserId: Long,
        tableId: Long?,
        category: String = "abusive_chat",
        details: String,
    ): Result<Long> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val fields = linkedMapOf<String, Any?>(
                "target_user_id" to targetUserId,
                "category" to category,
                "details" to details,
            )
            if (tableId != null) {
                fields["table_id"] = tableId
            }
            val payload = MiniJson.stringify(fields)
            Request.Builder()
                .url("$root/v1/moderation/reports")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            obj.optLongOrNull("report_id") ?: 0L
        },
    )

    suspend fun confirmAge18Plus(baseUrl: String, authJwt: String): Result<Unit> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                val payload = MiniJson.stringify(MiniJson.objOf("confirmed_18_plus" to true))
                Request.Builder()
                    .url("$root/v1/auth/age/confirm")
                    .header("Authorization", "Bearer $jwt")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
            },
            parseResponse = { _, _ -> Unit },
        )

    suspend fun fetchRemoteConfig(
        serverUrl: String,
        etag: String? = null,
    ): RemoteConfigFetchResult = withContext(Dispatchers.IO) {
        val root = normalizeAndValidateServerUrl(serverUrl).getOrElse {
            return@withContext RemoteConfigFetchResult.Failure(it.message ?: "Invalid server URL")
        }
        val reqBuilder = Request.Builder()
            .url("$root/v1/config")
            .get()
        val cleanEtag = etag?.trim().orEmpty()
        if (cleanEtag.isNotEmpty()) {
            reqBuilder.header("If-None-Match", cleanEtag)
        }
        runSuspendCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 304) {
                    return@withContext RemoteConfigFetchResult.NotModified
                }
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext RemoteConfigFetchResult.Failure("HTTP ${resp.code}")
                }
                val parsed = parseRemoteConfig(bodyStr)
                    ?: return@withContext RemoteConfigFetchResult.Failure("Invalid remote config payload")
                RemoteConfigFetchResult.Updated(
                    rawJson = bodyStr,
                    config = parsed,
                    etag = resp.header("ETag"),
                )
            }
        }.getOrElse { err ->
            RemoteConfigFetchResult.Failure(err.message ?: "Network error")
        }
    }

    suspend fun getWalletCentiCredits(baseUrl: String, authJwt: String): Result<Long> =
        getWallet(baseUrl, authJwt).map { it.balanceCentiCredits }

    suspend fun getWallet(serverUrl: String, token: String): Result<WalletSnapshot> =
        executeAuthenticated(
            baseUrl = serverUrl,
            passedJwt = token,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/billing/wallet")
                    .header("Authorization", "Bearer $jwt")
                    .get()
                    .build()
            },
            parseResponse = { _, body ->
                val obj = MiniJson.parseObject(body)
                WalletSnapshot(
                    ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                    balanceCentiCredits = obj.optLongOrNull("balance_centi_credits") ?: 0L,
                    starterGrantClaimed = obj.optBool("starter_grant_claimed", false),
                    activeTables = obj.optStringList("active_tables"),
                )
            },
        )

    suspend fun getRunway(serverUrl: String, token: String): Result<RunwayEstimate> =
        executeAuthenticated(
            baseUrl = serverUrl,
            passedJwt = token,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/billing/runway")
                    .header("Authorization", "Bearer $jwt")
                    .get()
                    .build()
            },
            parseResponse = { _, body ->
                val obj = MiniJson.parseObject(body)
                RunwayEstimate(
                    ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                    balanceCentiCredits = obj.optLongOrNull("balance_centi_credits") ?: 0L,
                    totalHourlyBurn = obj.optLongOrNull("total_hourly_burn") ?: 0L,
                    remainingSeconds = obj.optLongOrNull("remaining_seconds"),
                    remainingMinutes = obj.optLongOrNull("remaining_minutes"),
                    warning = obj.optStringOrNull("warning") ?: "None",
                )
            },
        )

    suspend fun getBillingCatalog(serverUrl: String, token: String): Result<CreditCatalogResponse> =
        executeAuthenticated(
            baseUrl = serverUrl,
            passedJwt = token,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/billing/catalog")
                    .header("Authorization", "Bearer $jwt")
                    .get()
                    .build()
            },
            parseResponse = { _, body ->
                val obj = MiniJson.parseObject(body)
                val packs = obj.optObjList("packs").map { p ->
                    CreditPackItem(
                        sku = p.reqString("sku"),
                        title = p.optStringOrNull("title") ?: p.reqString("sku"),
                        subtitle = p.optStringOrNull("subtitle").orEmpty(),
                        centiCredits = p.optLongOrNull("centi_credits") ?: 0L,
                        credits = p.optLongOrNull("credits") ?: ((p.optLongOrNull("centi_credits") ?: 0L) / 100L),
                        estimatedHours = p.optLongOrNull("estimated_hours") ?: 0L,
                        displayPrice = p.optStringOrNull("display_price").orEmpty(),
                        currency = p.optStringOrNull("currency") ?: "USD",
                        badge = p.optStringOrNull("badge"),
                    )
                }
                CreditCatalogResponse(
                    hourlyRateCentiCredits = obj.optLongOrNull("hourly_rate_centi_credits") ?: 100L,
                    tickCostCentiCredits = obj.optLongOrNull("tick_cost_centi_credits") ?: 25L,
                    tickDurationSecs = obj.optLongOrNull("tick_duration_secs") ?: 900L,
                    starterGrantCentiCredits = obj.optLongOrNull("starter_grant_centi_credits") ?: 400L,
                    preflightMinCentiCredits = obj.optLongOrNull("preflight_min_centi_credits") ?: 100L,
                    betaPurchaseEnabled = obj.optBool("beta_purchase_enabled", false),
                    packs = packs,
                )
            },
        )

    suspend fun redeemPromoCode(
        serverUrl: String,
        token: String,
        code: String,
    ): Result<PromoRedeemResponse> {
        val normalizedCode = code.trim().uppercase()
        return executeAuthenticated(
            baseUrl = serverUrl,
            passedJwt = token,
            buildRequest = { root, jwt ->
                val payload = MiniJson.stringify(MiniJson.objOf("code" to normalizedCode))
                Request.Builder()
                    .url("$root/v1/billing/redeem")
                    .header("Authorization", "Bearer $jwt")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
            },
            parseResponse = { _, body ->
                val obj = MiniJson.parseObject(body)
                PromoRedeemResponse(
                    ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                    code = obj.optStringOrNull("code") ?: normalizedCode,
                    creditedCentiCredits = obj.optLongOrNull("credited_centi_credits") ?: 0L,
                    newBalanceCentiCredits = obj.optLongOrNull("new_balance_centi_credits") ?: 0L,
                )
            },
        )
    }

    suspend fun purchaseCreditPack(
        serverUrl: String,
        token: String,
        productSku: String,
        idempotencyKey: String,
    ): Result<PurchaseCreditsResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "product_sku" to productSku.trim(),
                    "idempotency_key" to idempotencyKey.trim(),
                    "provider" to "beta_sandbox",
                ),
            )
            Request.Builder()
                .url("$root/v1/billing/purchase")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parsePurchaseCreditsResponse(MiniJson.parseObject(body)) },
    )

    suspend fun submitIapReceipt(
        serverUrl: String,
        token: String,
        provider: String,
        externalTxId: String,
        productSku: String,
        payloadToken: String,
    ): Result<PurchaseCreditsResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "provider" to provider.trim(),
                    "external_tx_id" to externalTxId.trim(),
                    "product_sku" to productSku.trim(),
                    "payload_token" to payloadToken,
                    "issued_at_secs" to (System.currentTimeMillis() / 1000L),
                ),
            )
            Request.Builder()
                .url("$root/v1/billing/receipts")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parsePurchaseCreditsResponse(MiniJson.parseObject(body)) },
    )

    suspend fun getBillingHistory(
        serverUrl: String,
        token: String,
        limit: Int = 30,
        beforeEntryId: Long? = null,
        kind: String? = null,
    ): Result<CreditHistoryResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val urlBuilder = "$root/v1/billing/history".toHttpUrl().newBuilder()
                .addQueryParameter("limit", limit.coerceIn(1, 100).toString())
            if (beforeEntryId != null) {
                urlBuilder.addQueryParameter("before_entry_id", beforeEntryId.toString())
            }
            if (!kind.isNullOrBlank()) {
                urlBuilder.addQueryParameter("kind", kind.trim())
            }
            Request.Builder()
                .url(urlBuilder.build())
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            val entries = obj.optObjList("entries").map { e ->
                CreditLedgerEntryItem(
                    entryId = e.reqLong("entry_id"),
                    deltaCentiCredits = e.optLongOrNull("delta_centi_credits") ?: 0L,
                    balanceAfterCentiCredits = e.optLongOrNull("balance_after_centi_credits") ?: 0L,
                    kind = e.optStringOrNull("kind") ?: "other",
                    reason = e.optStringOrNull("reason").orEmpty(),
                    tableId = e.optStringOrNull("table_id"),
                    tableName = e.optStringOrNull("table_name"),
                    createdAtSecs = e.optLongOrNull("created_at_secs") ?: 0L,
                )
            }
            CreditHistoryResponse(
                ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                balanceCentiCredits = obj.optLongOrNull("balance_centi_credits") ?: 0L,
                entries = entries,
                nextCursor = obj.optLongOrNull("next_cursor"),
                hasMore = obj.optBool("has_more", false),
            )
        },
    )

    private fun parsePurchaseCreditsResponse(obj: Map<String, Any?>): PurchaseCreditsResponse =
        PurchaseCreditsResponse(
            ownerId = obj.optLongOrNull("owner_id") ?: 0L,
            provider = obj.optStringOrNull("provider").orEmpty(),
            productSku = obj.optStringOrNull("product_sku").orEmpty(),
            externalTxId = obj.optStringOrNull("external_tx_id").orEmpty(),
            creditedCentiCredits = obj.optLongOrNull("credited_centi_credits") ?: 0L,
            newBalanceCentiCredits = obj.optLongOrNull("new_balance_centi_credits") ?: 0L,
            alreadyProcessed = obj.optBool("already_processed", false),
        )

    suspend fun createClub(
        serverUrl: String,
        token: String,
        clubId: Long,
        name: String,
        ownerNickname: String,
        allowMembersToHost: Boolean = false,
        showLedgerToAll: Boolean = false,
        showMembersToAll: Boolean = false,
        autoApproveJoinRequests: Boolean = false,
    ): Result<CreatedClub> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "club_id" to clubId,
                    "name" to name.trim(),
                    "owner_nickname" to ownerNickname.trim(),
                    "allow_members_to_host" to allowMembersToHost,
                    "show_ledger_to_all" to showLedgerToAll,
                    "show_members_to_all" to showMembersToAll,
                    "auto_approve_join_requests" to autoApproveJoinRequests,
                ),
            )
            Request.Builder()
                .url("$root/v1/clubs")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            CreatedClub(
                clubId = obj.reqLong("club_id"),
                name = obj.optStringOrNull("name") ?: name.trim(),
            )
        },
    )

    suspend fun listClubs(serverUrl: String, token: String): Result<List<ClubSummary>> =
        executeAuthenticated(
            baseUrl = serverUrl,
            passedJwt = token,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/clubs")
                    .header("Authorization", "Bearer $jwt")
                    .get()
                    .build()
            },
            parseResponse = { _, body ->
                MiniJson.parseObject(body).optObjList("clubs").map { parseClubSummary(it) }
            },
        )

    suspend fun joinClub(
        serverUrl: String,
        token: String,
        clubId: Long,
        nickname: String? = null,
    ): Result<ClubSummary> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payloadMap = linkedMapOf<String, Any?>()
            if (!nickname.isNullOrBlank()) payloadMap["nickname"] = nickname.trim()
            Request.Builder()
                .url("$root/v1/clubs/$clubId/join")
                .header("Authorization", "Bearer $jwt")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseClubSummary(MiniJson.parseObject(body)) },
    )

    suspend fun joinClubByCode(
        serverUrl: String,
        token: String,
        code: String,
        nickname: String? = null,
    ): Result<ClubSummary> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payloadMap = linkedMapOf<String, Any?>("code" to code.trim().uppercase())
            if (!nickname.isNullOrBlank()) payloadMap["nickname"] = nickname.trim()
            Request.Builder()
                .url("$root/v1/clubs/join-by-code")
                .header("Authorization", "Bearer $jwt")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseClubSummary(MiniJson.parseObject(body)) },
    )

    suspend fun deleteClub(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun leaveClub(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/leave")
                .header("Authorization", "Bearer $jwt")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun getClubSettings(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<ClubSettings> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/settings")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            parseClubSettings(MiniJson.parseObject(body), clubId)
        },
    )

    suspend fun updateClubSettings(
        serverUrl: String,
        token: String,
        clubId: Long,
        settings: ClubSettings,
    ): Result<ClubSettings> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val fields = linkedMapOf<String, Any?>(
                "allow_members_to_host" to settings.allowMembersToHost,
                "show_ledger_to_all" to settings.showLedgerToAll,
                "show_members_to_all" to settings.showMembersToAll,
                "auto_approve_join_requests" to settings.autoApproveJoinRequests,
                "allow_straddles" to settings.allowStraddles,
                "allow_run_it_twice" to settings.allowRunItTwice,
                "allow_rabbit_hunt" to settings.allowRabbitHunt,
                "allow_bomb_pots" to settings.allowBombPots,
                "allow_opponent_hud" to settings.allowOpponentHud,
                "default_club_pool_bps" to settings.defaultClubPoolBps,
                "default_club_pool_cap_chips" to settings.defaultClubPoolCapChips,
                "default_club_pool_no_flop_no_drop" to settings.defaultClubPoolNoFlopNoDrop,
            )
            settings.name?.trim()?.takeIf { it.isNotEmpty() }?.let { fields["name"] = it }
            val payload = MiniJson.stringify(fields)
            Request.Builder()
                .url("$root/v1/clubs/$clubId/settings")
                .header("Authorization", "Bearer $jwt")
                .put(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            parseClubSettings(MiniJson.parseObject(body), clubId)
        },
    )

    suspend fun createClubInvite(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<ClubInviteResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/invites")
                .header("Authorization", "Bearer $jwt")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            ClubInviteResponse(
                inviteId = obj.optLongOrNull("invite_id") ?: 0L,
                clubId = obj.optLongOrNull("club_id") ?: clubId,
                clubCode = obj.optStringOrNull("club_code").orEmpty(),
                inviteUrl = obj.optStringOrNull("invite_url").orEmpty(),
                deepLink = obj.optStringOrNull("deep_link").orEmpty(),
                usesCount = (obj.optLongOrNull("uses_count") ?: 0L).toInt(),
            )
        },
    )

    suspend fun listClubMembers(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<ClubMembersResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/members")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            fun parseMember(m: Map<String, Any?>) = ClubMemberItem(
                userId = m.reqLong("user_id"),
                nickname = formatPlayerDisplayName(m.optStringOrNull("nickname") ?: "Player"),
                role = m.optStringOrNull("role") ?: "Member",
                status = m.optStringOrNull("status") ?: "Active",
                joinedAtSecs = m.optLongOrNull("joined_at_secs") ?: 0L,
                avatarId = m.optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() },
                nicknameLocked = m.optBool("nickname_locked", false),
            )
            ClubMembersResponse(
                clubId = obj.optLongOrNull("club_id") ?: clubId,
                members = obj.optObjList("members").map(::parseMember),
                pendingRequests = obj.optObjList("pending_requests").map(::parseMember),
            )
        },
    )

    suspend fun updateClubNickname(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
        nickname: String,
    ): Result<ClubNicknameUpdateResult> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf("nickname" to nickname.trim()),
            )
            Request.Builder()
                .url("$root/v1/clubs/$clubId/members/$targetUserId/nickname")
                .header("Authorization", "Bearer $jwt")
                .put(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            ClubNicknameUpdateResult(
                clubId = obj.optLongOrNull("club_id") ?: clubId,
                userId = obj.optLongOrNull("user_id") ?: targetUserId,
                nickname = formatPlayerDisplayName(
                    obj.optStringOrNull("nickname")?.takeIf { it.isNotBlank() } ?: nickname.trim(),
                ),
                nicknameLocked = obj.optBool("nickname_locked", false),
            )
        },
    )

    suspend fun approveClubRequest(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/requests/$targetUserId/approve")
                .header("Authorization", "Bearer $jwt")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun rejectClubRequest(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/requests/$targetUserId/reject")
                .header("Authorization", "Bearer $jwt")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun removeClubMember(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/members/$targetUserId")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun appointClubManager(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/managers/$targetUserId")
                .header("Authorization", "Bearer $jwt")
                .put("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun revokeClubManager(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/managers/$targetUserId")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun listNotifications(
        serverUrl: String,
        token: String,
        limit: Int = 40,
    ): Result<NotificationsResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/notifications?limit=$limit")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseNotificationsResponse(body) },
    )

    suspend fun markNotificationsRead(
        serverUrl: String,
        token: String,
        notificationIds: List<Long> = emptyList(),
        all: Boolean = false,
    ): Result<Int> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                linkedMapOf<String, Any?>(
                    "notification_ids" to notificationIds,
                    "all" to all,
                ),
            )
            Request.Builder()
                .url("$root/v1/notifications/read")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            MiniJson.parseObject(body).optIntOrNull("unread_count") ?: 0
        },
    )

    suspend fun markFyiNotificationsRead(
        serverUrl: String,
        token: String,
    ): Result<Int> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                linkedMapOf<String, Any?>(
                    "fyi_only" to true,
                ),
            )
            Request.Builder()
                .url("$root/v1/notifications/read")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            MiniJson.parseObject(body).optIntOrNull("unread_count") ?: 0
        },
    )

    suspend fun markNotificationContextRead(
        serverUrl: String,
        token: String,
        clubId: Long? = null,
        tableId: Long? = null,
        tournamentId: Long? = null,
    ): Result<Int> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val fields = linkedMapOf<String, Any?>()
            if (clubId != null && clubId > 0L) fields["club_id"] = clubId
            if (tableId != null && tableId > 0L) fields["table_id"] = tableId
            if (tournamentId != null && tournamentId > 0L) fields["tournament_id"] = tournamentId
            Request.Builder()
                .url("$root/v1/notifications/read-context")
                .header("Authorization", "Bearer $jwt")
                .post(MiniJson.stringify(fields).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            MiniJson.parseObject(body).optIntOrNull("unread_count") ?: 0
        },
    )

    suspend fun getNotificationPreferences(
        serverUrl: String,
        token: String,
    ): Result<NotificationPreferences> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/notifications/preferences")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseNotificationPreferences(MiniJson.parseObject(body)) },
    )

    suspend fun updateNotificationPreferences(
        serverUrl: String,
        token: String,
        prefs: NotificationPreferences,
    ): Result<NotificationPreferences> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                linkedMapOf<String, Any?>(
                    "club_table_started" to prefs.clubTableStarted,
                    "club_join_requests" to prefs.clubJoinRequests,
                    "membership_updates" to prefs.membershipUpdates,
                    "ledger_updates" to prefs.ledgerUpdates,
                    "table_alerts" to prefs.tableAlerts,
                    "muted_club_ids" to prefs.mutedClubIds,
                ),
            )
            Request.Builder()
                .url("$root/v1/notifications/preferences")
                .header("Authorization", "Bearer $jwt")
                .put(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseNotificationPreferences(MiniJson.parseObject(body)) },
    )

    suspend fun registerPushToken(
        serverUrl: String,
        token: String,
        req: PushTokenRequest,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val map = linkedMapOf<String, Any?>(
                "platform" to req.platform,
                "token" to req.token,
            )
            if (!req.apnsEnvironment.isNullOrBlank()) {
                map["apns_environment"] = req.apnsEnvironment
            }
            Request.Builder()
                .url("$root/v1/devices/push-token")
                .header("Authorization", "Bearer $jwt")
                .post(MiniJson.stringify(map).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun unregisterPushToken(
        serverUrl: String,
        token: String,
        pushToken: String,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(MiniJson.objOf("token" to pushToken))
            Request.Builder()
                .url("$root/v1/devices/push-token")
                .header("Authorization", "Bearer $jwt")
                .delete(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    companion object {
        const val HEADER_DEVICE_ID = "X-Device-Id"

        @Volatile
        private var processDeviceIdProvider: (() -> String?)? = null

        fun configureDeviceIdProvider(provider: (() -> String?)?) {
            processDeviceIdProvider = provider
        }

        fun currentDeviceId(): String? =
            processDeviceIdProvider?.invoke()?.trim()?.lowercase(java.util.Locale.ROOT)?.takeIf { it.isNotEmpty() }

        internal fun parseNotificationsResponse(raw: String): NotificationsResponse {
            val obj = MiniJson.parseObject(raw)
            val unread = obj.optIntOrNull("unread_count") ?: 0
            val actionRequiredCount = obj.optIntOrNull("action_required_count") ?: 0
            val list = obj.optObjList("notifications").map { n ->
                val payloadObj = n.optObjOrNull("payload_json")
                    ?: n.optStringOrNull("payload_json")?.let { str ->
                        runCatching { MiniJson.parseObject(str) }.getOrNull()
                    }
                val applicantId = payloadObj?.optLongOrNull("applicant_user_id")?.takeIf { it > 0L }
                    ?: payloadObj?.optLongOrNull("requester_user_id")?.takeIf { it > 0L }
                    ?: payloadObj?.optLongOrNull("user_id")?.takeIf { it > 0L }
                NotificationItem(
                    notificationId = n.reqLong("notification_id"),
                    kind = n.optStringOrNull("kind") ?: "GENERAL",
                    clubId = n.optLongOrNull("club_id"),
                    tableId = n.optLongOrNull("table_id"),
                    tournamentId = payloadObj?.optLongOrNull("tournament_id")?.takeIf { it > 0L },
                    title = n.optStringOrNull("title") ?: "Notification",
                    body = n.optStringOrNull("body") ?: "",
                    isRead = n.optBool("is_read", false),
                    createdAtSecs = n.optLongOrNull("created_at_secs") ?: 0L,
                    actionRequired = n.optBool("action_required", false),
                    resolvedAtSecs = n.optLongOrNull("resolved_at_secs"),
                    resolutionLabel = n.optStringOrNull("resolution_label")?.takeIf { it.isNotBlank() },
                    applicantUserId = applicantId,
                )
            }
            return NotificationsResponse(
                unreadCount = unread,
                actionRequiredCount = actionRequiredCount,
                notifications = list,
            )
        }

        internal fun parseNotificationPreferences(obj: Map<String, Any?>): NotificationPreferences =
            NotificationPreferences(
                clubTableStarted = obj.optBool("club_table_started", true),
                clubJoinRequests = obj.optBool("club_join_requests", true),
                membershipUpdates = obj.optBool("membership_updates", true),
                ledgerUpdates = obj.optBool("ledger_updates", true),
                tableAlerts = obj.optBool("table_alerts", true),
                mutedClubIds = obj.optLongList("muted_club_ids"),
            )

        internal fun parseActiveTablesResponse(raw: String): List<ActiveTableSummary> {
            val obj = MiniJson.parseObject(raw)
            return obj.optObjList("tables").map { t ->
                ActiveTableSummary(
                    tableId = t.reqLong("table_id"),
                    roomCode = t.optStringOrNull("room_code"),
                    tableName = t.optStringOrNull("table_name") ?: "Table",
                    variant = t.optStringOrNull("variant") ?: "Nlh",
                    smallBlind = t.optLongOrNull("small_blind") ?: 10L,
                    bigBlind = t.optLongOrNull("big_blind") ?: 20L,
                    minBuyin = t.optLongOrNull("min_buyin") ?: 400L,
                    maxBuyin = t.optLongOrNull("max_buyin") ?: 2000L,
                    maxSeats = t.optIntOrNull("max_seats") ?: 6,
                    seatedPlayers = t.optIntOrNull("seated_players") ?: 0,
                    clubId = t.optLongOrNull("club_id"),
                    clubName = t.optStringOrNull("club_name"),
                    canTerminate = t.optBool("can_terminate", false),
                    terminating = t.optBool("terminating", false),
                    isHeroSeated = t.optBool("is_hero_seated", false),
                    isHeroTurn = t.optBool("is_hero_turn", false),
                    isQuickSeat = t.optBool("is_quick_seat", false),
                    tournamentId = t.optLongOrNull("tournament_id"),
                    tournamentName = t.optStringOrNull("tournament_name"),
                    launchedByUserId = t.optLongOrNull("launched_by_user_id") ?: 0L,
                    launchedByName = t.optStringOrNull("launched_by_name")?.takeIf { it.isNotBlank() }?.let { formatPlayerDisplayName(it) },
                )
            }
        }
    }

    private fun parseClubSummary(obj: Map<String, Any?>): ClubSummary = ClubSummary(
        clubId = obj.reqLong("club_id"),
        name = obj.optStringOrNull("name") ?: "Club",
        ownerId = obj.optLongOrNull("owner_id") ?: 0L,
        role = obj.optStringOrNull("role") ?: "Member",
        nickname = obj.optStringOrNull("nickname")?.takeIf { it.isNotBlank() }?.let { formatPlayerDisplayName(it) } ?: "",
        status = obj.optStringOrNull("status") ?: "Active",
        allowMembersToHost = obj.optBool("allow_members_to_host", false),
        showLedgerToAll = obj.optBool("show_ledger_to_all", false),
    )

    private fun parseClubSettings(obj: Map<String, Any?>, clubId: Long): ClubSettings = ClubSettings(
        clubId = obj.optLongOrNull("club_id") ?: clubId,
        name = obj.optStringOrNull("name")?.trim()?.ifEmpty { null },
        allowMembersToHost = obj.optBool("allow_members_to_host", false),
        showLedgerToAll = obj.optBool("show_ledger_to_all", false),
        showMembersToAll = obj.optBool("show_members_to_all", false),
        autoApproveJoinRequests = obj.optBool("auto_approve_join_requests", false),
        allowStraddles = obj.optBool("allow_straddles", true),
        allowRunItTwice = obj.optBool("allow_run_it_twice", true),
        allowRabbitHunt = obj.optBool("allow_rabbit_hunt", true),
        allowBombPots = obj.optBool("allow_bomb_pots", true),
        allowOpponentHud = obj.optBool("allow_opponent_hud", true),
        defaultClubPoolBps = obj.optIntOrNull("default_club_pool_bps") ?: 0,
        defaultClubPoolCapChips = obj.optLongOrNull("default_club_pool_cap_chips") ?: 0L,
        defaultClubPoolNoFlopNoDrop = obj.optBool("default_club_pool_no_flop_no_drop", true),
    )

    private fun normalizeLaunchVariant(raw: String): String = when (raw.trim().uppercase()) {
        "PLO5" -> "PLO5"
        "PLO4" -> "PLO4"
        "ROE" -> "ROE"
        else -> "NLH"
    }

    suspend fun createStandaloneTable(
        baseUrl: String,
        authJwt: String,
        params: CreateTableParams,
    ): Result<CreatedTable> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val resolvedTimebankMs = params.timebankInitialMs.coerceAtLeast(0L)
            val resolvedMaxChips = if (resolvedTimebankMs > 0L) params.timebankMaxChips.coerceIn(0, 10) else 0
            val payloadMap = linkedMapOf<String, Any?>(
                "table_name" to params.tableName.trim().ifBlank { "Private Table" },
                "variant" to normalizeLaunchVariant(params.variant),
                "max_seats" to params.maxSeats,
                "small_blind" to params.smallBlind,
                "big_blind" to params.bigBlind,
                "min_buyin" to params.minBuyin,
                "max_buyin" to params.maxBuyin,
                "disconnect_grace_ms" to params.disconnectGraceMs,
                "allow_run_it_twice" to params.allowRunItTwice,
                "allow_rabbit_hunt" to params.allowRabbitHunt,
                "allow_utg_straddle" to params.allowUtgStraddle,
                "allow_mississippi_straddle" to params.allowMississippiStraddle,
                "require_buyin_approval" to params.requireBuyinApproval,
                "timebank_initial_ms" to resolvedTimebankMs,
                "timebank_max_chips" to resolvedMaxChips,
                "timebank_replenish_hands" to params.timebankReplenishHands,
            )
            if (params.actionClockMs != null) {
                payloadMap["action_clock_ms"] = params.actionClockMs
            }
            val payload = MiniJson.stringify(payloadMap)
            Request.Builder()
                .url("$root/v1/tables/standalone")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            CreatedTable(
                tableId = obj.reqLong("table_id"),
                roomCode = obj.optStringOrNull("room_code").orEmpty(),
            )
        },
    )

    suspend fun createClubTable(
        serverUrl: String,
        token: String,
        clubId: Long,
        tableName: String,
        variant: GameVariant = GameVariant.NLH,
        maxSeats: Int = 6,
        smallBlind: Long = 10L,
        bigBlind: Long = 20L,
        minBuyin: Long = 400L,
        maxBuyin: Long = 2000L,
        actionClockMs: Long? = 20_000L,
        disconnectGraceMs: Long = 60_000L,
        allowRunItTwice: Boolean = true,
        allowRabbitHunt: Boolean = true,
        allowUtgStraddle: Boolean = false,
        allowMississippiStraddle: Boolean = false,
        proTier: Boolean = false,
        timebankInitialMs: Long = 30_000L,
        timebankMaxChips: Int = if (timebankInitialMs > 0L) 3 else 0,
        timebankReplenishHands: Int = 10,
        requireBuyinApproval: Boolean = false,
        clubPoolBps: Int = 0,
        clubPoolCapChips: Long = 0L,
        clubPoolNoFlopNoDrop: Boolean = true,
    ): Result<CreatedClubTable> = createClubTable(
        serverUrl = serverUrl,
        token = token,
        clubId = clubId,
        tableName = tableName,
        variant = variant.label,
        maxSeats = maxSeats,
        smallBlind = smallBlind,
        bigBlind = bigBlind,
        minBuyin = minBuyin,
        maxBuyin = maxBuyin,
        actionClockMs = actionClockMs,
        disconnectGraceMs = disconnectGraceMs,
        allowRunItTwice = allowRunItTwice,
        allowRabbitHunt = allowRabbitHunt,
        allowUtgStraddle = allowUtgStraddle,
        allowMississippiStraddle = allowMississippiStraddle,
        proTier = proTier,
        timebankInitialMs = timebankInitialMs,
        timebankMaxChips = timebankMaxChips,
        timebankReplenishHands = timebankReplenishHands,
        requireBuyinApproval = requireBuyinApproval,
        clubPoolBps = clubPoolBps,
        clubPoolCapChips = clubPoolCapChips,
        clubPoolNoFlopNoDrop = clubPoolNoFlopNoDrop,
    )

    suspend fun createClubTable(
        serverUrl: String,
        token: String,
        clubId: Long,
        tableName: String,
        variant: String,
        maxSeats: Int = 6,
        smallBlind: Long = 10L,
        bigBlind: Long = 20L,
        minBuyin: Long = 400L,
        maxBuyin: Long = 2000L,
        actionClockMs: Long? = 20_000L,
        disconnectGraceMs: Long = 60_000L,
        allowRunItTwice: Boolean = true,
        allowRabbitHunt: Boolean = true,
        allowUtgStraddle: Boolean = false,
        allowMississippiStraddle: Boolean = false,
        proTier: Boolean = false,
        timebankInitialMs: Long = 30_000L,
        timebankMaxChips: Int = if (timebankInitialMs > 0L) 3 else 0,
        timebankReplenishHands: Int = 10,
        requireBuyinApproval: Boolean = false,
        clubPoolBps: Int = 0,
        clubPoolCapChips: Long = 0L,
        clubPoolNoFlopNoDrop: Boolean = true,
        scheduleId: Long? = null,
    ): Result<CreatedClubTable> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val normalizedVariant = normalizeLaunchVariant(variant)
            val resolvedTimebankMs = timebankInitialMs.coerceAtLeast(0L)
            val resolvedMaxChips = if (resolvedTimebankMs > 0L) timebankMaxChips.coerceIn(0, 10) else 0
            val payloadMap = linkedMapOf<String, Any?>(
                "club_id" to clubId,
                "table_name" to tableName.trim().ifBlank { "Club Table" },
                "variant" to normalizedVariant,
                "max_seats" to maxSeats,
                "small_blind" to smallBlind,
                "big_blind" to bigBlind,
                "min_buyin" to minBuyin,
                "max_buyin" to maxBuyin,
                "disconnect_grace_ms" to disconnectGraceMs,
                "allow_run_it_twice" to allowRunItTwice,
                "allow_rabbit_hunt" to allowRabbitHunt,
                "allow_utg_straddle" to allowUtgStraddle,
                "allow_mississippi_straddle" to allowMississippiStraddle,
                "pro_tier" to proTier,
                "require_buyin_approval" to requireBuyinApproval,
                "timebank_initial_ms" to resolvedTimebankMs,
                "timebank_max_chips" to resolvedMaxChips,
                "timebank_replenish_hands" to timebankReplenishHands,
                "club_pool_bps" to clubPoolBps.coerceIn(0, 1000),
                "club_pool_cap_chips" to clubPoolCapChips.coerceAtLeast(0L),
                "club_pool_no_flop_no_drop" to clubPoolNoFlopNoDrop,
            )
            if (actionClockMs != null) {
                payloadMap["action_clock_ms"] = actionClockMs
            }
            if (scheduleId != null && scheduleId > 0L) {
                payloadMap["schedule_id"] = scheduleId
            }
            val payload = MiniJson.stringify(payloadMap)
            Request.Builder()
                .url("$root/v1/tables/club")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            CreatedClubTable(
                tableId = obj.reqLong("table_id"),
                clubId = obj.optLongOrNull("club_id") ?: clubId,
            )
        },
    )

    suspend fun listActiveTables(baseUrl: String, authJwt: String): Result<List<ActiveTableSummary>> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/tables/active")
                    .header("Authorization", "Bearer $jwt")
                    .get()
                    .build()
            },
            parseResponse = { _, body -> parseActiveTablesResponse(body) },
        )

    suspend fun getTableView(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
    ): Result<TableDetailView> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            TableDetailView(
                tableId = obj.reqLong("table_id"),
                clubId = obj.optLongOrNull("club_id"),
                ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                roomCode = obj.optStringOrNull("room_code"),
                tableName = obj.optStringOrNull("table_name") ?: "Table",
                variant = obj.optStringOrNull("variant") ?: "Nlh",
                maxSeats = obj.optIntOrNull("max_seats") ?: 6,
                smallBlind = obj.optLongOrNull("small_blind") ?: 10L,
                bigBlind = obj.optLongOrNull("big_blind") ?: 20L,
                minBuyin = obj.optLongOrNull("min_buyin") ?: 400L,
                maxBuyin = obj.optLongOrNull("max_buyin") ?: 2000L,
                phase = obj.optStringOrNull("phase") ?: "Waiting",
                handId = obj.optLongOrNull("hand_id"),
                street = obj.optStringOrNull("street") ?: "Waiting",
                potTotal = obj.optLongOrNull("pot_total") ?: 0L,
                seatedPlayers = obj.optIntOrNull("seated_players") ?: 0,
                canTerminate = obj.optBool("can_terminate", false),
                canManageFloor = if (obj.containsKey("can_manage_floor") && obj["can_manage_floor"] != null) {
                    obj.optBool("can_manage_floor", false)
                } else {
                    null
                },
                canManageCoHosts = obj.optBool("can_manage_co_hosts", false),
                coHostUserIds = obj.optLongList("co_host_user_ids"),
                launchedByUserId = obj.optLongOrNull("launched_by_user_id") ?: 0L,
                launchedByName = obj.optStringOrNull("launched_by_name")?.takeIf { it.isNotBlank() }?.let { formatPlayerDisplayName(it) },
                clubManagerUserIds = obj.optLongList("club_manager_user_ids"),
                isQuickSeat = obj.optBool("is_quick_seat", false),
                tournamentId = obj.optLongOrNull("tournament_id"),
                tournamentName = obj.optStringOrNull("tournament_name"),
                isTournamentMode = obj.optBool("is_tournament_mode", false),
            )
        },
    )

    suspend fun addTableCoHost(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        userId: Long,
    ): Result<List<Long>> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(MiniJson.objOf("user_id" to userId))
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/co-hosts")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            MiniJson.parseObject(body).optLongList("co_host_user_ids")
        },
    )

    suspend fun removeTableCoHost(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        userId: Long,
    ): Result<List<Long>> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/co-hosts/$userId")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
        },
        parseResponse = { _, body ->
            MiniJson.parseObject(body).optLongList("co_host_user_ids")
        },
    )

    suspend fun launchQuickSeatTable(
        serverUrl: String,
        token: String,
        variant: String = "NLH",
        maxSeats: Int = 6,
    ): Result<LaunchQuickSeatResult> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                mapOf(
                    "variant" to variant,
                    "max_seats" to maxSeats,
                ),
            )
            Request.Builder()
                .url("$root/v1/tables/quick-seat")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            LaunchQuickSeatResult(
                tableId = obj.reqLong("table_id"),
                tableName = obj.optStringOrNull("table_name") ?: "Quick Seat",
                isQuickSeat = obj.optBool("is_quick_seat", true),
            )
        },
    )

    suspend fun terminateTable(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
    ): Result<TerminateTableResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
        },
        parseResponse = { code, body ->
            val obj = MiniJson.parseObject(body)
            TerminateTableResponse(
                tableId = obj.optLongOrNull("table_id") ?: 0L,
                terminated = obj.optBool("terminated", code == 200),
                status = obj.optStringOrNull("status")
                    ?: if (code == 202) "terminating_after_hand" else "terminated",
            )
        },
    )

    suspend fun updateTableRules(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
        variant: String,
        smallBlind: Long,
        bigBlind: Long,
        ante: Long,
        minBuyin: Long,
        maxBuyin: Long,
        allowUtgStraddle: Boolean,
        allowMississippiStraddle: Boolean,
        requireBuyinApproval: Boolean,
    ): Result<String> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                linkedMapOf<String, Any?>(
                    "variant" to variant,
                    "small_blind" to smallBlind,
                    "big_blind" to bigBlind,
                    "ante" to ante,
                    "min_buyin" to minBuyin,
                    "max_buyin" to maxBuyin,
                    "allow_utg_straddle" to allowUtgStraddle,
                    "allow_mississippi_straddle" to allowMississippiStraddle,
                    "require_buyin_approval" to requireBuyinApproval,
                ),
            )
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/rules")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            obj.optStringOrNull("message") ?: "Game settings updated."
        },
    )

    suspend fun listTerminatedTables(
        baseUrl: String,
        authJwt: String,
    ): Result<List<TerminatedTableSummary>> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tables/terminated")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            obj.optObjList("tables").map { t ->
                TerminatedTableSummary(
                    tableId = t.reqLong("table_id"),
                    tableName = t.optStringOrNull("table_name") ?: "Poker Table",
                    clubId = t.optLongOrNull("club_id"),
                    clubName = t.optStringOrNull("club_name"),
                    roomCode = t.optStringOrNull("room_code"),
                    variant = t.optStringOrNull("variant") ?: "Nlh",
                    smallBlind = t.optLongOrNull("small_blind") ?: 10L,
                    bigBlind = t.optLongOrNull("big_blind") ?: 20L,
                    maxSeats = t.optIntOrNull("max_seats") ?: 6,
                    createdAtMs = t.optLongOrNull("created_at_ms") ?: 0L,
                    terminatedAtMs = t.optLongOrNull("terminated_at_ms"),
                )
            }
        },
    )

    suspend fun getTableLedger(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
    ): Result<TableLedgerResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/ledger")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            val rows = obj.optObjList("rows").map { r ->
                TableLedgerPlayerRow(
                    userId = r.reqLong("user_id"),
                    displayName = formatPlayerDisplayName(r.optStringOrNull("display_name") ?: "Player"),
                    chipsIn = r.optLongOrNull("chips_in") ?: 0L,
                    chipsOut = r.optLongOrNull("chips_out") ?: 0L,
                    netDelta = r.optLongOrNull("net_delta") ?: 0L,
                    handsPlayed = r.optIntOrNull("hands_played") ?: 0,
                    sessionsCount = r.optIntOrNull("sessions_count") ?: 1,
                    isSeated = r.optBool("is_seated", false),
                )
            }
            TableLedgerResponse(
                tableId = obj.reqLong("table_id"),
                tableName = obj.optStringOrNull("table_name") ?: "Poker Table",
                clubId = obj.optLongOrNull("club_id"),
                clubName = obj.optStringOrNull("club_name"),
                roomCode = obj.optStringOrNull("room_code"),
                status = obj.optStringOrNull("status") ?: "Running",
                variant = obj.optStringOrNull("variant") ?: "Nlh",
                smallBlind = obj.optLongOrNull("small_blind") ?: 10L,
                bigBlind = obj.optLongOrNull("big_blind") ?: 20L,
                createdAtMs = obj.optLongOrNull("created_at_ms") ?: 0L,
                terminatedAtMs = obj.optLongOrNull("terminated_at_ms"),
                totalBuyIn = obj.optLongOrNull("total_buy_in") ?: 0L,
                totalChipsOut = obj.optLongOrNull("total_chips_out") ?: 0L,
                netCheck = obj.optLongOrNull("net_check") ?: 0L,
                totalClubPoolChips = obj.optLongOrNull("total_club_pool_chips"),
                showSummaryTotals = obj.optBool("show_summary_totals", true),
                ownerId = obj.optLongOrNull("owner_id"),
                isTournamentMode = obj.optBool("is_tournament_mode", false),
                isQuickSeat = obj.optBool("is_quick_seat", false),
                rows = rows,
            )
        },
    )

    suspend fun getTableAwards(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
    ): Result<TableAwardsResponse> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/awards")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseTableAwardsResponse(body) },
    )

    suspend fun rematchTable(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
    ): Result<RematchTableResponse> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/rematch")
                .header("Authorization", "Bearer $jwt")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseRematchTableResponse(body) },
    )

    suspend fun seatPlayer(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        seat: Int,
        buyin: Long,
        displayName: String,
    ): Result<SeatPlayerResult> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "seat" to seat,
                    "buyin" to buyin,
                    "display_name" to formatPlayerDisplayName(displayName),
                ),
            )
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/seat")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = if (body.isBlank()) {
                emptyMap()
            } else {
                runCatching { MiniJson.parseObject(body) }.getOrDefault(emptyMap())
            }
            SeatPlayerResult(
                pendingApproval = obj.optBool("pending_approval", false),
                requestId = obj.optLongOrNull("request_id"),
            )
        },
    )

    suspend fun standUp(baseUrl: String, authJwt: String, tableIdOrCode: String): Result<Unit> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/stand")
                    .header("Authorization", "Bearer $jwt")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
            },
            parseResponse = { _, _ -> Unit },
        )

    suspend fun topUpAtTable(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        amount: Long,
        grantId: Long = System.currentTimeMillis(),
    ): Result<TopUpResult> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "amount" to amount,
                    "grant_id" to grantId,
                ),
            )
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/topup")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            TopUpResult(
                tableId = obj.optLongOrNull("table_id") ?: 0L,
                amount = obj.optLongOrNull("amount") ?: amount,
                pending = obj.optBool("pending", false),
                stack = obj.optLongOrNull("stack") ?: 0L,
                pendingTopup = obj.optLongOrNull("pending_topup") ?: 0L,
                pendingApproval = obj.optBool("pending_approval", false),
                requestId = obj.optLongOrNull("request_id"),
            )
        },
    )

    suspend fun listBuyinRequests(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
    ): Result<List<BuyinRequestItem>> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/buyin-requests")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            obj.optObjList("requests").map { r ->
                val userId = r.optLongOrNull("user_id") ?: 0L
                BuyinRequestItem(
                    requestId = r.reqLong("request_id"),
                    kind = r.optStringOrNull("kind") ?: "buy_in",
                    userId = userId,
                    displayName = formatPlayerDisplayName(r.optStringOrNull("display_name") ?: "Player"),
                    seat = r.optIntOrNull("seat") ?: 0,
                    amount = r.optLongOrNull("amount") ?: 0L,
                    createdAtMs = r.optLongOrNull("created_at_ms") ?: 0L,
                )
            }
        },
    )

    suspend fun decideBuyinRequest(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        requestId: Long,
        approve: Boolean,
    ): Result<BuyinRequestDecisionResult> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(MiniJson.objOf("approve" to approve))
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/buyin-requests/$requestId/decision")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            BuyinRequestDecisionResult(
                requestId = obj.optLongOrNull("request_id") ?: requestId,
                approved = obj.optBool("approved", approve),
                kind = obj.optStringOrNull("kind") ?: "buy_in",
                userId = obj.optLongOrNull("user_id") ?: 0L,
                amount = obj.optLongOrNull("amount") ?: 0L,
            )
        },
    )

    suspend fun setSitOut(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        sittingOut: Boolean,
    ): Result<Unit> = executeAuthenticated(
        baseUrl = baseUrl,
        passedJwt = authJwt,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(MiniJson.objOf("sitting_out" to sittingOut))
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/sit-out")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, _ -> Unit },
    )

    suspend fun startHand(baseUrl: String, authJwt: String, tableIdOrCode: String): Result<Unit> =
        executeAuthenticated(
            baseUrl = baseUrl,
            passedJwt = authJwt,
            buildRequest = { root, jwt ->
                Request.Builder()
                    .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/start-hand")
                    .header("Authorization", "Bearer $jwt")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
            },
            parseResponse = { _, _ -> Unit },
        )

    private fun parseHandSummaryItem(
        h: Map<String, Any?>,
        tableCreatedAtMs: Long? = null,
        tableTerminatedAtMs: Long? = null,
    ): HandSummaryItem = HandSummaryItem(
        handId = h.reqLong("hand_id"),
        handNumber = h.optLongOrNull("hand_number") ?: 0L,
        timestampMs = h.optLongOrNull("timestamp_ms") ?: 0L,
        totalPot = h.optLongOrNull("total_pot") ?: 0L,
        viewerNetDelta = h.optLongOrNull("viewer_net_delta"),
        wentToShowdown = h.optBool("went_to_showdown", false),
        hasRabbitHunt = h.optBool("has_rabbit_hunt", false),
        bookmarked = h.optBool("bookmarked", false),
        variant = h.optStringOrNull("variant").orEmpty(),
        smallBlind = h.optLongOrNull("small_blind") ?: 0L,
        bigBlind = h.optLongOrNull("big_blind") ?: 0L,
        winnerNames = h.optStringList("winner_names").map { formatPlayerDisplayName(it) },
        winningHand = h.optStringOrNull("winning_hand").orEmpty(),
        boardA = h.optIntList("board_a"),
        viewerHoleCards = h.optNullableIntList("viewer_hole_cards"),
        tableCreatedAtMs = tableCreatedAtMs,
        tableTerminatedAtMs = tableTerminatedAtMs,
        tableId = h.optLongOrNull("table_id") ?: 0L,
        clubId = h.optLongOrNull("club_id")?.takeIf { it > 0L },
        tableName = h.optStringOrNull("table_name").orEmpty(),
        clubName = h.optStringOrNull("club_name").orEmpty(),
    )

    suspend fun listTableHands(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
        cursor: Long? = null,
    ): Result<List<HandSummaryItem>> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val suffix = if (cursor != null) "?cursor=$cursor" else ""
            Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/hands$suffix")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            val tableCreatedAtMs = obj.optLongOrNull("table_created_at_ms")
            val tableTerminatedAtMs = obj.optLongOrNull("table_terminated_at_ms")
            obj.optObjList("hands").map { h ->
                parseHandSummaryItem(
                    h = h,
                    tableCreatedAtMs = tableCreatedAtMs,
                    tableTerminatedAtMs = tableTerminatedAtMs,
                )
            }
        },
    )

    suspend fun listBookmarkedHands(
        serverUrl: String,
        token: String,
    ): Result<BookmarkedHandsResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/hands/bookmarks")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            BookmarkedHandsResponse(
                hands = obj.optObjList("hands").map { h -> parseHandSummaryItem(h) },
                limit = obj.optIntOrNull("limit") ?: 50,
            )
        },
    )

    suspend fun bookmarkHand(
        serverUrl: String,
        token: String,
        handId: Long,
    ): Result<Boolean> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/hands/$handId/bookmark")
                .header("Authorization", "Bearer $jwt")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            if (body.isBlank()) true else MiniJson.parseObject(body).optBool("bookmarked", true)
        },
    )

    suspend fun unbookmarkHand(
        serverUrl: String,
        token: String,
        handId: Long,
    ): Result<Boolean> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/hands/$handId/bookmark")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
        },
        parseResponse = { _, body ->
            if (body.isBlank()) false else MiniJson.parseObject(body).optBool("bookmarked", false)
        },
    )

    private fun parseHandReplayView(body: String): HandReplayView {
        val obj = MiniJson.parseObject(body)
        val participants = obj.optObjList("participants").map { p ->
            ReplayParticipant(
                seat = p.optIntOrNull("seat") ?: 0,
                userId = p.optLongOrNull("user_id"),
                displayName = formatPlayerDisplayName(p.optStringOrNull("display_name") ?: "Player"),
                avatarId = p.optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() },
                startingStack = p.optLongOrNull("starting_stack") ?: 0L,
                endingStack = p.optLongOrNull("ending_stack") ?: 0L,
                netDelta = p.optLongOrNull("net_delta") ?: 0L,
                holeCards = p.optNullableIntList("hole_cards"),
                revealedMask = p.optIntOrNull("revealed_mask") ?: 0,
            )
        }
        val timeline = obj.optObjList("timeline").map { ev ->
            ReplayTimelineEvent(
                street = ev.optStringOrNull("street") ?: "Preflop",
                kind = ev.optStringOrNull("kind") ?: "",
                seat = ev.optIntOrNull("seat"),
                amount = ev.optLongOrNull("amount") ?: 0L,
                boardIndex = ev.optIntOrNull("board_index") ?: 0,
                cards = ev.optIntList("cards"),
                category = ev.optStringOrNull("category"),
                label = ev.optStringOrNull("label") ?: "",
            )
        }
        return HandReplayView(
            handId = obj.reqLong("hand_id"),
            tableId = obj.optLongOrNull("table_id") ?: 0L,
            variant = obj.optStringOrNull("variant") ?: "Nlh",
            smallBlind = obj.optLongOrNull("small_blind") ?: 0L,
            bigBlind = obj.optLongOrNull("big_blind") ?: 0L,
            dealerSeat = obj.optIntOrNull("dealer_seat") ?: 0,
            totalPot = obj.optLongOrNull("total_pot") ?: 0L,
            winnerNames = obj.optStringList("winner_names").map { formatPlayerDisplayName(it) },
            boardAWinnerNames = obj.optStringList("board_a_winner_names").map { formatPlayerDisplayName(it) },
            boardBWinnerNames = obj.optStringList("board_b_winner_names").map { formatPlayerDisplayName(it) },
            winningHand = obj.optStringOrNull("winning_hand") ?: "",
            winningCards = obj.optIntList("winning_cards"),
            winningHandB = obj.optStringOrNull("winning_hand_b")?.takeIf { it.isNotBlank() },
            winningCardsB = obj.optIntList("winning_cards_b"),
            boardA = obj.optIntList("board_a"),
            boardB = obj.optNullableIntListOrNull("board_b"),
            rabbitHuntCards = obj.optIntList("rabbit_hunt_cards"),
            participants = participants,
            timeline = timeline,
            anonymized = obj.optBool("anonymized", false),
            textSummary = obj.optStringOrNull("text_summary").orEmpty(),
            fairness = obj.optObjOrNull("fairness")?.let { fObj ->
                val hash = fObj.optStringOrNull("hash")?.takeIf { it.isNotBlank() }
                val salt = fObj.optStringOrNull("salt")?.takeIf { it.isNotBlank() }
                val preimage = fObj.optStringOrNull("preimage").orEmpty()
                if (hash != null && salt != null) {
                    HandFairnessProof(
                        hash = hash,
                        runout = fObj.optStringList("runout"),
                        runoutCards = fObj.optIntList("runout_cards"),
                        salt = salt,
                        preimage = preimage,
                    )
                } else {
                    null
                }
            },
            seedCeremony = obj.optObjOrNull("seed_ceremony")?.let { scObj ->
                val serverSeed = scObj.optStringOrNull("server_seed")?.takeIf { it.isNotBlank() }
                val serverCommit = scObj.optStringOrNull("server_commit")?.takeIf { it.isNotBlank() }
                val finalSeed = scObj.optStringOrNull("final_seed")?.takeIf { it.isNotBlank() }
                if (serverSeed != null && serverCommit != null && finalSeed != null) {
                    val contribs = scObj.optObjList("contributions").map { cObj ->
                        SeedCeremonyContribution(
                            seat = cObj.optIntOrNull("seat") ?: 0,
                            playerId = cObj.optLongOrNull("player_id"),
                            clientCommit = cObj.optStringOrNull("client_commit").orEmpty(),
                            clientSecret = cObj.optStringOrNull("client_secret")?.takeIf { it.isNotBlank() },
                            verified = cObj.optBool("verified", false),
                        )
                    }
                    val serverVerified = scObj.optObjOrNull("verification")?.let { vObj ->
                        vObj.optBool("verified", false)
                    }
                    SeedCeremonyProof(
                        serverSeed = serverSeed,
                        serverCommit = serverCommit,
                        finalSeed = finalSeed,
                        contributions = contribs,
                        serverVerified = serverVerified,
                    )
                } else {
                    null
                }
            },
            bookmarked = obj.optBool("bookmarked", false),
        )
    }

    suspend fun getHandReplay(
        serverUrl: String,
        token: String,
        handId: Long,
    ): Result<HandReplayView> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/hands/$handId/replay")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseHandReplayView(body) },
    )

    suspend fun getSharedHandReplay(
        serverUrl: String,
        slug: String,
    ): Result<HandReplayView> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val root = resolveBaseUrl(serverUrl)
            val cleanSlug = slug.trim()
            require(cleanSlug.isNotEmpty()) { "Share slug cannot be empty" }
            val req = Request.Builder()
                .url("$root/v1/hands/shared/${encodeSegment(cleanSlug)}/replay")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw parseHttpError(resp.code, body)
                parseHandReplayView(body)
            }
        }
    }

    suspend fun shareHand(
        serverUrl: String,
        token: String,
        handId: Long,
        anonymizeNames: Boolean = false,
        showSharerHoleCards: Boolean = true,
    ): Result<ShareLinkResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "anonymize_names" to anonymizeNames,
                    "show_sharer_hole_cards" to showSharerHoleCards,
                ),
            )
            Request.Builder()
                .url("$root/v1/hands/$handId/share")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            ShareLinkResponse(
                slug = obj.reqString("slug"),
                path = obj.optStringOrNull("path") ?: "/h/${obj.reqString("slug")}",
            )
        },
    )

    suspend fun listClubTables(
        serverUrl: String,
        token: String,
        clubId: Long,
        limit: Int = 150,
    ): Result<List<ClubTableSummary>> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tables?limit=$limit")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            obj.optObjList("tables").map { t ->
                ClubTableSummary(
                    tableId = t.reqLong("table_id"),
                    tableName = t.optStringOrNull("table_name") ?: "Poker Table",
                    clubId = t.optLongOrNull("club_id") ?: clubId,
                    roomCode = t.optStringOrNull("room_code"),
                    status = t.optStringOrNull("status") ?: "Terminated",
                    variant = t.optStringOrNull("variant") ?: "NLH",
                    smallBlind = t.optLongOrNull("small_blind") ?: 0L,
                    bigBlind = t.optLongOrNull("big_blind") ?: 0L,
                    minBuyin = t.optLongOrNull("min_buyin") ?: 0L,
                    maxBuyin = t.optLongOrNull("max_buyin") ?: 0L,
                    maxSeats = t.optIntOrNull("max_seats") ?: 9,
                    seatedPlayers = t.optIntOrNull("seated_players") ?: 0,
                    playerCount = t.optIntOrNull("player_count") ?: 0,
                    totalBuyIn = t.optLongOrNull("total_buy_in") ?: 0L,
                    handsPlayed = t.optLongOrNull("hands_played") ?: 0L,
                    createdAtMs = t.optLongOrNull("created_at_ms") ?: 0L,
                    terminatedAtMs = t.optLongOrNull("terminated_at_ms"),
                    isHeroSeated = t.optBool("is_hero_seated", false),
                    isHeroTurn = t.optBool("is_hero_turn", false),
                    canTerminate = t.optBool("can_terminate", false),
                    terminating = t.optBool("terminating", false),
                    launchedByUserId = t.optLongOrNull("launched_by_user_id") ?: 0L,
                    launchedByName = t.optStringOrNull("launched_by_name")?.takeIf { it.isNotBlank() }?.let { formatPlayerDisplayName(it) },
                )
            }
        },
    )

    suspend fun getCombinedClubLedger(
        serverUrl: String,
        token: String,
        clubId: Long,
        tableIds: List<Long>,
    ): Result<CombinedLedgerResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf("table_ids" to tableIds),
            )
            Request.Builder()
                .url("$root/v1/clubs/$clubId/ledger/combined")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            val tables = obj.optObjList("tables").map { t ->
                CombinedLedgerTableItem(
                    tableId = t.reqLong("table_id"),
                    tableName = t.optStringOrNull("table_name") ?: "Poker Table",
                    status = t.optStringOrNull("status") ?: "Terminated",
                    variant = t.optStringOrNull("variant") ?: "NLH",
                    smallBlind = t.optLongOrNull("small_blind") ?: 0L,
                    bigBlind = t.optLongOrNull("big_blind") ?: 0L,
                    createdAtMs = t.optLongOrNull("created_at_ms") ?: 0L,
                    terminatedAtMs = t.optLongOrNull("terminated_at_ms"),
                    playerCount = t.optIntOrNull("player_count") ?: 0,
                    totalBuyIn = t.optLongOrNull("total_buy_in") ?: 0L,
                    totalChipsOut = t.optLongOrNull("total_chips_out") ?: 0L,
                    handsPlayed = t.optLongOrNull("hands_played") ?: 0L,
                    clubPoolChips = t.optLongOrNull("club_pool_chips"),
                )
            }
            val rows = obj.optObjList("rows").map { r ->
                CombinedLedgerPlayerRow(
                    userId = r.reqLong("user_id"),
                    displayName = r.optStringOrNull("display_name") ?: "Player",
                    chipsIn = r.optLongOrNull("chips_in") ?: 0L,
                    chipsOut = r.optLongOrNull("chips_out") ?: 0L,
                    netDelta = r.optLongOrNull("net_delta") ?: 0L,
                    handsPlayed = r.optLongOrNull("hands_played") ?: 0L,
                    sessionsCount = r.optIntOrNull("sessions_count") ?: 0,
                    tablesPlayed = r.optIntOrNull("tables_played") ?: 1,
                    isSeated = r.optBool("is_seated", false),
                )
            }
            CombinedLedgerResponse(
                clubId = obj.optLongOrNull("club_id") ?: clubId,
                clubName = obj.optStringOrNull("club_name") ?: "Club",
                tableCount = obj.optIntOrNull("table_count") ?: tables.size,
                hasLiveTables = obj.optBool("has_live_tables", false),
                totalBuyIn = obj.optLongOrNull("total_buy_in") ?: 0L,
                totalChipsOut = obj.optLongOrNull("total_chips_out") ?: 0L,
                netCheck = obj.optLongOrNull("net_check") ?: 0L,
                totalClubPoolChips = obj.optLongOrNull("total_club_pool_chips"),
                showSummaryTotals = obj.optBool("show_summary_totals", true),
                tables = tables,
                rows = rows,
            )
        },
    )

    suspend fun getClubLedgerCsv(
        serverUrl: String,
        token: String,
        clubId: Long,
        periodId: Long? = null,
    ): Result<String> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val suffix = if (periodId != null) "?period_id=$periodId" else ""
            Request.Builder()
                .url("$root/clubs/$clubId/ledger.csv$suffix")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> body },
    )

    suspend fun getClubLedgerPng(
        serverUrl: String,
        token: String,
        clubId: Long,
        periodId: Long? = null,
    ): Result<ByteArray> = executeAuthenticatedBytes(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val suffix = if (periodId != null) "?period_id=$periodId" else ""
            Request.Builder()
                .url("$root/clubs/$clubId/ledger.png$suffix")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
    )

    suspend fun listClubLedgerCycles(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<ClubLedgerCyclesResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/ledger/cycles")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            val cycles = obj.optObjList("cycles").map { c ->
                ClubLedgerCycleItem(
                    periodId = c.reqLong("period_id"),
                    status = c.optStringOrNull("status") ?: "Active",
                    openedAtMs = c.optLongOrNull("opened_at_ms") ?: 0L,
                    closedAtMs = c.optLongOrNull("closed_at_ms"),
                    sessionCount = c.optIntOrNull("session_count") ?: 0,
                )
            }
            ClubLedgerCyclesResponse(
                clubId = obj.optLongOrNull("club_id") ?: clubId,
                canCloseCycle = obj.optBool("can_close_cycle", false),
                runningClubTables = obj.optIntOrNull("running_club_tables") ?: 0,
                cycles = cycles,
            )
        },
    )

    suspend fun closeClubLedgerCycle(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<CloseClubCycleResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/ledger/cycles/close")
                .header("Authorization", "Bearer $jwt")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            CloseClubCycleResponse(
                clubId = obj.optLongOrNull("club_id") ?: clubId,
                archivedPeriodId = obj.optLongOrNull("archived_period_id") ?: 0L,
                newPeriodId = obj.optLongOrNull("new_period_id") ?: 0L,
            )
        },
    )

    suspend fun getClubLeaderboard(
        serverUrl: String,
        token: String,
        clubId: Long,
        window: ClubLeaderboardWindow,
    ): Result<ClubLeaderboardResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/leaderboard?window=${window.wire}")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            fun parseEntry(raw: Map<String, Any?>): ClubLeaderboardEntry = ClubLeaderboardEntry(
                rank = raw.optIntOrNull("rank") ?: 0,
                userId = raw.optLongOrNull("user_id") ?: 0L,
                displayName = raw.optStringOrNull("display_name") ?: "Player",
                avatarId = raw.optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() },
                role = raw.optStringOrNull("role") ?: "Member",
                netDelta = raw.optLongOrNull("net_delta") ?: 0L,
                chipsIn = raw.optLongOrNull("chips_in") ?: 0L,
                chipsOut = raw.optLongOrNull("chips_out") ?: 0L,
                handsPlayed = raw.optLongOrNull("hands_played") ?: 0L,
                sessionsCount = raw.optLongOrNull("sessions_count") ?: 0L,
                bestSessionDelta = raw.optLongOrNull("best_session_delta") ?: 0L,
            )
            val entries = obj.optObjList("entries").map(::parseEntry)
            @Suppress("UNCHECKED_CAST")
            val heroEntry = (obj["hero_entry"] as? Map<String, Any?>)?.let(::parseEntry)
            ClubLeaderboardResponse(
                clubId = obj.optLongOrNull("club_id") ?: clubId,
                window = ClubLeaderboardWindow.fromWire(obj.optStringOrNull("window")),
                totalPlayers = obj.optIntOrNull("total_players") ?: entries.size,
                totalHands = obj.optLongOrNull("total_hands") ?: 0L,
                heroEntry = heroEntry,
                entries = entries,
            )
        },
    )

    suspend fun listClubCycleTables(
        serverUrl: String,
        token: String,
        clubId: Long,
        periodId: Long? = null,
    ): Result<List<ClubCycleTableItem>> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val suffix = periodId?.let { "?period_id=$it" }.orEmpty()
            Request.Builder()
                .url("$root/v1/clubs/$clubId/ledger/tables$suffix")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            obj.optObjList("tables").map { t ->
                ClubCycleTableItem(
                    tableId = t.reqLong("table_id"),
                    tableName = t.optStringOrNull("table_name") ?: "Poker Table",
                    status = t.optStringOrNull("status") ?: "Terminated",
                    playerCount = t.optIntOrNull("player_count") ?: 0,
                    sessionCount = t.optIntOrNull("session_count") ?: 0,
                    totalBuyIn = t.optLongOrNull("total_buy_in") ?: 0L,
                    totalCashOut = t.optLongOrNull("total_cash_out") ?: 0L,
                    lastActivityMs = t.optLongOrNull("last_activity_ms") ?: 0L,
                )
            }
        },
    )

    suspend fun submitGrievance(
        serverUrl: String,
        token: String,
        category: String,
        subject: String,
        description: String,
    ): Result<GrievanceReceipt> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "category" to category.trim(),
                    "subject" to subject.trim(),
                    "description" to description.trim(),
                ),
            )
            Request.Builder()
                .url("$root/v1/compliance/grievances")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            GrievanceReceipt(ticketId = obj.reqLong("ticket_id"))
        },
    )

    suspend fun submitDiagnosticReport(
        serverUrl: String,
        token: String,
        summary: String,
        platform: String = "android",
        appVersion: String,
        tableId: Long? = null,
        handId: Long? = null,
        recentEvents: List<String> = DiagnosticBreadcrumbBuffer.shared.snapshot(),
    ): Result<String> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val fields = mutableListOf<Pair<String, Any?>>(
                "summary" to summary.trim().take(500),
                "platform" to platform,
                "app_version" to appVersion,
                "recent_events" to recentEvents.takeLast(100),
            )
            if (tableId != null) fields += "table_id" to tableId
            if (handId != null) fields += "hand_id" to handId
            val payload = MiniJson.stringify(MiniJson.objOf(*fields.toTypedArray()))
            Request.Builder()
                .url("$root/v1/diagnostics/report")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            (obj["report_id"] as? String).orEmpty()
        },
    )

    // -----------------------------------------------------------------------
    // Club Tournaments (Multi-Table MTT + SNG + Director Console) REST API
    // -----------------------------------------------------------------------

    suspend fun createTournament(
        serverUrl: String,
        token: String,
        clubId: Long,
        request: CreateTournamentRequest,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                linkedMapOf(
                    "name" to request.name.trim(),
                    "config" to request.config.toWireMap(),
                ),
            )
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun listClubTournaments(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<TournamentListResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseTournamentListResponse(body) },
    )

    suspend fun getTournamentLobby(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
        inviteCode: String? = null,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val q = inviteCode?.trim()?.takeIf { it.isNotEmpty() }?.let {
                "?invite_code=${URLEncoder.encode(it, "UTF-8")}"
            }.orEmpty()
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId$q")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun resolveTournamentInvite(
        serverUrl: String,
        token: String,
        inviteCode: String,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val encoded = URLEncoder.encode(inviteCode.trim().uppercase(), "UTF-8")
            Request.Builder()
                .url("$root/v1/tournaments/invite/$encoded")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun getMyTournaments(
        serverUrl: String,
        token: String,
    ): Result<List<MyTournamentItem>> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/tournaments/mine")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseMyTournamentsResponse(body) },
    )

    suspend fun joinClubFromTournament(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
        nickname: String? = null,
    ): Result<ClubSummary> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = if (!nickname.isNullOrBlank()) {
                MiniJson.stringify(mapOf("nickname" to nickname.trim()))
            } else {
                "{}"
            }
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId/join-club")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseClubSummary(MiniJson.parseObject(body)) },
    )

    suspend fun registerTournament(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
        inviteCode: String? = null,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val q = inviteCode?.trim()?.takeIf { it.isNotEmpty() }?.let {
                "?invite_code=${URLEncoder.encode(it, "UTF-8")}"
            }.orEmpty()
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId/register$q")
                .header("Authorization", "Bearer $jwt")
                .post(ByteArray(0).toRequestBody(null))
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun unregisterTournament(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId/register")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun reenterTournament(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId/reenter")
                .header("Authorization", "Bearer $jwt")
                .post(ByteArray(0).toRequestBody(null))
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun rebuyTournament(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId/rebuy")
                .header("Authorization", "Bearer $jwt")
                .post(ByteArray(0).toRequestBody(null))
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun addonTournament(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId/addon")
                .header("Authorization", "Bearer $jwt")
                .post(ByteArray(0).toRequestBody(null))
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun executeTournamentDirectorAction(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
        request: DirectorActionRequest,
    ): Result<TournamentLobbyResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val payload = MiniJson.stringify(
                linkedMapOf<String, Any?>(
                    "action" to request.action.wire,
                    "target_user_id" to request.targetUserId,
                    "break_duration_secs" to request.breakDurationSecs,
                    "message" to request.message?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId/director")
                .header("Authorization", "Bearer $jwt")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseTournamentLobbyResponse(body) },
    )

    suspend fun getTournamentResults(
        serverUrl: String,
        token: String,
        clubId: Long,
        tournamentId: Long,
    ): Result<TournamentResultsResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/tournaments/$tournamentId/results")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseTournamentResultsResponse(body) },
    )

    // ---------------------------------------------------------------------------
    // Stage 2A: Table Intel & Smart HUD APIs
    // ---------------------------------------------------------------------------

    suspend fun getStatsEntitlement(
        serverUrl: String,
        token: String,
    ): Result<StatsEntitlement> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/stats/entitlement")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseStatsEntitlement(MiniJson.parseObject(body)) },
    )

    suspend fun startStatsTrial(
        serverUrl: String,
        token: String,
    ): Result<TrialActivationResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/stats/trial")
                .header("Authorization", "Bearer $jwt")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseTrialActivationResponse(MiniJson.parseObject(body)) },
    )

    suspend fun redeemStatsPass(
        serverUrl: String,
        token: String,
        passKind: String,
        idempotencyKey: String? = null,
    ): Result<RedeemStatsPassResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val fields = linkedMapOf<String, Any?>("pass_kind" to passKind.trim().lowercase(Locale.US))
            idempotencyKey?.trim()?.takeIf { it.isNotEmpty() }?.let { fields["idempotency_key"] = it }
            Request.Builder()
                .url("$root/v1/stats/redeem-pass")
                .header("Authorization", "Bearer $jwt")
                .post(MiniJson.stringify(fields).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseRedeemStatsPassResponse(MiniJson.parseObject(body)) },
    )

    suspend fun getMyStats(
        serverUrl: String,
        token: String,
        clubId: Long? = null,
        variant: String? = null,
        format: String? = null,
    ): Result<MyStatsResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val urlBuilder = "$root/v1/stats/me".toHttpUrl().newBuilder()
            if (clubId != null && clubId > 0L) urlBuilder.addQueryParameter("club_id", clubId.toString())
            if (!variant.isNullOrBlank()) urlBuilder.addQueryParameter("variant", variant.trim())
            if (!format.isNullOrBlank()) urlBuilder.addQueryParameter("format", format.trim())
            Request.Builder()
                .url(urlBuilder.build())
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseMyStatsResponse(MiniJson.parseObject(body)) },
    )

    suspend fun getTableHud(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
    ): Result<TableHudResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val seg = encodeSegment(tableIdOrCode)
            Request.Builder()
                .url("$root/v1/stats/table/$seg/hud")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseTableHudResponse(MiniJson.parseObject(body)) },
    )

    suspend fun getPlayerIntel(
        serverUrl: String,
        token: String,
        targetUserId: Long,
        clubId: Long? = null,
        variant: String? = null,
    ): Result<OpponentIntelResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val urlBuilder = "$root/v1/stats/players/$targetUserId".toHttpUrl().newBuilder()
            if (clubId != null && clubId > 0L) urlBuilder.addQueryParameter("club_id", clubId.toString())
            if (!variant.isNullOrBlank()) urlBuilder.addQueryParameter("variant", variant.trim())
            Request.Builder()
                .url(urlBuilder.build())
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseOpponentIntelResponse(MiniJson.parseObject(body)) },
    )

    suspend fun savePlayerNote(
        serverUrl: String,
        token: String,
        targetUserId: Long,
        colorTag: String,
        noteText: String? = null,
    ): Result<UpsertNoteResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val fields = linkedMapOf<String, Any?>(
                "color_tag" to colorTag.trim().lowercase(Locale.US).ifEmpty { "none" },
            )
            if (noteText != null) {
                fields["note_text"] = noteText
            }
            Request.Builder()
                .url("$root/v1/stats/notes/$targetUserId")
                .header("Authorization", "Bearer $jwt")
                .put(MiniJson.stringify(fields).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseUpsertNoteResponse(MiniJson.parseObject(body)) },
    )

    // ---------------------------------------------------------------------------
    // UX Delight Wave 3: Club Upcoming Games & RSVP APIs
    // ---------------------------------------------------------------------------

    suspend fun getClubSchedules(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<List<ClubGameSchedule>> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/schedules")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body -> parseClubSchedulesResponse(body).schedules },
    ).recoverCatching { err ->
        if (err is ApiHttpException && err.statusCode == 404) {
            emptyList()
        } else {
            throw err
        }
    }

    suspend fun createClubSchedule(
        serverUrl: String,
        token: String,
        clubId: Long,
        request: CreateClubScheduleRequest,
    ): Result<ClubGameSchedule> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val fields = linkedMapOf<String, Any?>(
                "title" to request.title.trim(),
                "variant" to request.variant.trim().uppercase(Locale.US),
                "small_blind" to request.smallBlind,
                "big_blind" to request.bigBlind,
                "max_seats" to request.maxSeats,
                "scheduled_start_ms" to request.scheduledStartMs,
                "recurrence" to request.recurrence.trim().lowercase(Locale.US),
                "timezone" to request.timezone.trim(),
            )
            Request.Builder()
                .url("$root/v1/clubs/$clubId/schedules")
                .header("Authorization", "Bearer $jwt")
                .post(MiniJson.stringify(fields).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseCreateClubScheduleResponse(body).schedule },
    )

    suspend fun updateClubSchedule(
        serverUrl: String,
        token: String,
        clubId: Long,
        scheduleId: Long,
        request: CreateClubScheduleRequest,
    ): Result<ClubGameSchedule> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val fields = linkedMapOf<String, Any?>(
                "title" to request.title.trim(),
                "variant" to request.variant.trim().uppercase(Locale.US),
                "small_blind" to request.smallBlind,
                "big_blind" to request.bigBlind,
                "max_seats" to request.maxSeats,
                "scheduled_start_ms" to request.scheduledStartMs,
                "recurrence" to request.recurrence.trim().lowercase(Locale.US),
                "timezone" to request.timezone.trim(),
            )
            Request.Builder()
                .url("$root/v1/clubs/$clubId/schedules/$scheduleId")
                .header("Authorization", "Bearer $jwt")
                .put(MiniJson.stringify(fields).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseCreateClubScheduleResponse(body).schedule },
    )

    suspend fun rsvpClubSchedule(
        serverUrl: String,
        token: String,
        clubId: Long,
        scheduleId: Long,
        status: String,
    ): Result<ClubGameSchedule> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val req = ClubScheduleRsvpRequest(status = status.trim().lowercase(Locale.US))
            val fields = linkedMapOf<String, Any?>("status" to req.status)
            Request.Builder()
                .url("$root/v1/clubs/$clubId/schedules/$scheduleId/rsvp")
                .header("Authorization", "Bearer $jwt")
                .post(MiniJson.stringify(fields).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body -> parseCreateClubScheduleResponse(body).schedule },
    )

    suspend fun deleteClubSchedule(
        serverUrl: String,
        token: String,
        clubId: Long,
        scheduleId: Long,
    ): Result<Boolean> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            Request.Builder()
                .url("$root/v1/clubs/$clubId/schedules/$scheduleId")
                .header("Authorization", "Bearer $jwt")
                .delete()
                .build()
        },
        parseResponse = { _, body -> parseCancelClubScheduleResponse(body).cancelled },
    )

    suspend fun checkDisplayNameAvailability(
        serverUrl: String,
        token: String,
        name: String,
    ): Result<DisplayNameCheckResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val encoded = encodeSegment(name)
            Request.Builder()
                .url("$root/v1/users/me/display-name/check?name=$encoded")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            DisplayNameCheckResponse(
                available = obj.optBool("available", false),
                normalized = obj.optString("normalized", ""),
                reason = obj.optStringOrNull("reason")?.takeIf { it.isNotBlank() },
                suggestions = obj.optStringList("suggestions"),
            )
        },
    )

    suspend fun getScheduleByInvite(
        serverUrl: String,
        token: String,
        inviteCode: String,
    ): Result<ScheduleInviteDetailResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val code = encodeSegment(inviteCode.trim().uppercase(Locale.US))
            Request.Builder()
                .url("$root/v1/schedules/invite/$code")
                .header("Authorization", "Bearer $jwt")
                .get()
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            val schedObj = obj.optObjOrNull("schedule") ?: obj
            ScheduleInviteDetailResponse(
                schedule = parseClubGameSchedule(schedObj),
                clubId = obj.optLongOrNull("club_id") ?: schedObj.optLongOrNull("club_id") ?: 0L,
                clubName = obj.optString("club_name", "Ace Kicker Club"),
                clubMembershipStatus = obj.optString("club_membership_status", "none"),
                autoApproveJoinRequests = obj.optBool("auto_approve_join_requests", false),
                inviteUrl = obj.optStringOrNull("invite_url")?.takeIf { it.isNotBlank() },
            )
        },
    )

    suspend fun rsvpScheduleByInvite(
        serverUrl: String,
        token: String,
        inviteCode: String,
        status: String,
    ): Result<ScheduleInviteRsvpResponse> = executeAuthenticated(
        baseUrl = serverUrl,
        passedJwt = token,
        buildRequest = { root, jwt ->
            val code = encodeSegment(inviteCode.trim().uppercase(Locale.US))
            val fields = linkedMapOf<String, Any?>("status" to status.trim().lowercase(Locale.US))
            Request.Builder()
                .url("$root/v1/schedules/invite/$code/rsvp")
                .header("Authorization", "Bearer $jwt")
                .post(MiniJson.stringify(fields).toRequestBody(jsonMediaType))
                .build()
        },
        parseResponse = { _, body ->
            val obj = MiniJson.parseObject(body)
            val schedObj = obj.optObjOrNull("schedule") ?: obj
            ScheduleInviteRsvpResponse(
                schedule = parseClubGameSchedule(schedObj),
                clubId = obj.optLongOrNull("club_id") ?: schedObj.optLongOrNull("club_id") ?: 0L,
                clubName = obj.optString("club_name", "Ace Kicker Club"),
                clubMembershipStatus = obj.optString("club_membership_status", "none"),
                joinedClub = obj.optBool("joined_club", false),
                clubJoinPending = obj.optBool("club_join_pending", false),
                inviteUrl = obj.optStringOrNull("invite_url")?.takeIf { it.isNotBlank() },
            )
        },
    )
}
