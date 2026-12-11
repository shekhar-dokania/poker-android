package com.example.clubpoker.data

import com.example.clubpoker.proto.GameVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class AuthResponse(
    val accessToken: String,
    val userId: Long,
    val displayName: String,
    val ageVerified: Boolean,
    val isNewUser: Boolean,
    val avatarId: String? = null,
)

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
    val canTerminate: Boolean = false,
    val terminating: Boolean = false,
)

data class CreateTableParams(
    val tableName: String,
    val variant: GameVariant = GameVariant.NLH,
    val maxSeats: Int = 6,
    val smallBlind: Long = 10,
    val bigBlind: Long = 20,
    val minBuyin: Long = 400,
    val maxBuyin: Long = 2000,
    val actionClockMs: Long? = 20_000L,
    val disconnectGraceMs: Long = 60_000L,
    val allowRunItTwice: Boolean = true,
    val allowRabbitHunt: Boolean = true,
)

class PokerApiClient(
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build(),
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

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

    private fun parseError(code: Int, body: String): String {
        val trimmed = body.trim()
        val parsed = runCatching { MiniJson.parseObject(trimmed) }.getOrNull()
        if (parsed != null) {
            val message = parsed.optStringOrNull("message")?.trim()
            val errCode = parsed.optStringOrNull("error")?.trim()
            if (!message.isNullOrBlank()) {
                return if (!errCode.isNullOrBlank()) "HTTP $code ($errCode): $message" else "HTTP $code: $message"
            }
            if (!errCode.isNullOrBlank()) {
                return "HTTP $code: $errCode"
            }
        }
        return if (trimmed.isNotBlank()) "HTTP $code: $trimmed" else "HTTP $code"
    }

    suspend fun googleSignIn(
        baseUrl: String,
        idToken: String,
        displayName: String? = null,
    ): Result<AuthResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(baseUrl)
            val payloadMap = linkedMapOf<String, Any?>("id_token" to idToken)
            if (!displayName.isNullOrBlank()) payloadMap["display_name"] = displayName
            val req = Request.Builder()
                .url("$root/v1/auth/google")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                parseAuthResponse(MiniJson.parseObject(body))
            }
        }
    }

    suspend fun devSignIn(baseUrl: String, displayName: String): Result<AuthResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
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
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                    parseAuthResponse(MiniJson.parseObject(body))
                }
            }
        }

    private fun parseAuthResponse(obj: Map<String, Any?>): AuthResponse = AuthResponse(
        accessToken = obj.reqString("access_token"),
        userId = obj.reqLong("user_id"),
        displayName = obj.optStringOrNull("display_name") ?: "Player",
        ageVerified = obj.optBool("age_verified_18_plus", false),
        isNewUser = obj.optBool("is_new_user", false),
        avatarId = obj.optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() },
    )

    suspend fun getMyAvatar(baseUrl: String, authJwt: String): Result<String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = resolveBaseUrl(baseUrl)
                val req = Request.Builder()
                    .url("$root/v1/users/me")
                    .header("Authorization", "Bearer ${authJwt.trim()}")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                    MiniJson.parseObject(body).optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() }
                }
            }
        }

    suspend fun updateMyAvatar(
        baseUrl: String,
        authJwt: String,
        avatarId: String?,
    ): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(baseUrl)
            val payload = MiniJson.stringify(MiniJson.objOf("avatar_id" to avatarId))
            val req = Request.Builder()
                .url("$root/v1/users/me/avatar")
                .header("Authorization", "Bearer ${authJwt.trim()}")
                .put(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                MiniJson.parseObject(body).optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() }
            }
        }
    }

    suspend fun confirmAge18Plus(baseUrl: String, authJwt: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = resolveBaseUrl(baseUrl)
                val payload = MiniJson.stringify(MiniJson.objOf("confirmed_18_plus" to true))
                val req = Request.Builder()
                    .url("$root/v1/auth/age/confirm")
                    .header("Authorization", "Bearer ${authJwt.trim()}")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                }
            }
        }

    suspend fun getWalletCentiCredits(baseUrl: String, authJwt: String): Result<Long> =
        getWallet(baseUrl, authJwt).map { it.balanceCentiCredits }

    suspend fun getWallet(serverUrl: String, token: String): Result<WalletSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = resolveBaseUrl(serverUrl)
                val req = Request.Builder()
                    .url("$root/v1/billing/wallet")
                    .header("Authorization", "Bearer ${token.trim()}")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                    val obj = MiniJson.parseObject(body)
                    WalletSnapshot(
                        ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                        balanceCentiCredits = obj.optLongOrNull("balance_centi_credits") ?: 0L,
                        starterGrantClaimed = obj.optBool("starter_grant_claimed", false),
                        activeTables = obj.optStringList("active_tables"),
                    )
                }
            }
        }

    suspend fun getRunway(serverUrl: String, token: String): Result<RunwayEstimate> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = resolveBaseUrl(serverUrl)
                val req = Request.Builder()
                    .url("$root/v1/billing/runway")
                    .header("Authorization", "Bearer ${token.trim()}")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                    val obj = MiniJson.parseObject(body)
                    RunwayEstimate(
                        ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                        balanceCentiCredits = obj.optLongOrNull("balance_centi_credits") ?: 0L,
                        totalHourlyBurn = obj.optLongOrNull("total_hourly_burn") ?: 0L,
                        remainingSeconds = obj.optLongOrNull("remaining_seconds"),
                        remainingMinutes = obj.optLongOrNull("remaining_minutes"),
                        warning = obj.optStringOrNull("warning") ?: "None",
                    )
                }
            }
        }

    suspend fun createClub(
        serverUrl: String,
        token: String,
        clubId: Long,
        name: String,
        ownerNickname: String,
    ): Result<CreatedClub> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "club_id" to clubId,
                    "name" to name.trim(),
                    "owner_nickname" to ownerNickname.trim(),
                ),
            )
            val req = Request.Builder()
                .url("$root/v1/clubs")
                .header("Authorization", "Bearer ${token.trim()}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                CreatedClub(
                    clubId = obj.reqLong("club_id"),
                    name = obj.optStringOrNull("name") ?: name.trim(),
                )
            }
        }
    }

    suspend fun listClubs(serverUrl: String, token: String): Result<List<ClubSummary>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = resolveBaseUrl(serverUrl)
                val req = Request.Builder()
                    .url("$root/v1/clubs")
                    .header("Authorization", "Bearer ${token.trim()}")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                    val obj = MiniJson.parseObject(body)
                    obj.optObjList("clubs").map { parseClubSummary(it) }
                }
            }
        }

    suspend fun joinClub(
        serverUrl: String,
        token: String,
        clubId: Long,
        nickname: String? = null,
    ): Result<ClubSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val payloadMap = linkedMapOf<String, Any?>()
            if (!nickname.isNullOrBlank()) payloadMap["nickname"] = nickname.trim()
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/join")
                .header("Authorization", "Bearer ${token.trim()}")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                parseClubSummary(MiniJson.parseObject(body))
            }
        }
    }

    suspend fun joinClubByCode(
        serverUrl: String,
        token: String,
        code: String,
        nickname: String? = null,
    ): Result<ClubSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val payloadMap = linkedMapOf<String, Any?>("code" to code.trim().uppercase())
            if (!nickname.isNullOrBlank()) payloadMap["nickname"] = nickname.trim()
            val req = Request.Builder()
                .url("$root/v1/clubs/join-by-code")
                .header("Authorization", "Bearer ${token.trim()}")
                .post(MiniJson.stringify(payloadMap).toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                parseClubSummary(MiniJson.parseObject(body))
            }
        }
    }

    suspend fun deleteClub(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId")
                .header("Authorization", "Bearer ${token.trim()}")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
            }
        }
    }

    suspend fun createClubInvite(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<ClubInviteResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/invites")
                .header("Authorization", "Bearer ${token.trim()}")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                ClubInviteResponse(
                    inviteId = obj.optLongOrNull("invite_id") ?: 0L,
                    clubId = obj.optLongOrNull("club_id") ?: clubId,
                    clubCode = obj.optStringOrNull("club_code").orEmpty(),
                    inviteUrl = obj.optStringOrNull("invite_url").orEmpty(),
                    deepLink = obj.optStringOrNull("deep_link").orEmpty(),
                    usesCount = (obj.optLongOrNull("uses_count") ?: 0L).toInt(),
                )
            }
        }
    }

    suspend fun listClubMembers(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<ClubMembersResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/members")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                fun parseMember(m: Map<String, Any?>) = ClubMemberItem(
                    userId = m.reqLong("user_id"),
                    nickname = m.optStringOrNull("nickname") ?: "Player",
                    role = m.optStringOrNull("role") ?: "Member",
                    status = m.optStringOrNull("status") ?: "Active",
                    joinedAtSecs = m.optLongOrNull("joined_at_secs") ?: 0L,
                    avatarId = m.optStringOrNull("avatar_id")?.takeIf { it.isNotBlank() },
                )
                ClubMembersResponse(
                    clubId = obj.optLongOrNull("club_id") ?: clubId,
                    members = obj.optObjList("members").map(::parseMember),
                    pendingRequests = obj.optObjList("pending_requests").map(::parseMember),
                )
            }
        }
    }

    suspend fun approveClubRequest(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/requests/$targetUserId/approve")
                .header("Authorization", "Bearer ${token.trim()}")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
            }
        }
    }

    suspend fun rejectClubRequest(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/requests/$targetUserId/reject")
                .header("Authorization", "Bearer ${token.trim()}")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
            }
        }
    }

    suspend fun removeClubMember(
        serverUrl: String,
        token: String,
        clubId: Long,
        targetUserId: Long,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/members/$targetUserId")
                .header("Authorization", "Bearer ${token.trim()}")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
            }
        }
    }

    private fun parseClubSummary(obj: Map<String, Any?>): ClubSummary = ClubSummary(
        clubId = obj.reqLong("club_id"),
        name = obj.optStringOrNull("name") ?: "Club",
        ownerId = obj.optLongOrNull("owner_id") ?: 0L,
        role = obj.optStringOrNull("role") ?: "Member",
        nickname = obj.optStringOrNull("nickname") ?: "",
        status = obj.optStringOrNull("status") ?: "Active",
    )

    suspend fun createStandaloneTable(
        baseUrl: String,
        authJwt: String,
        params: CreateTableParams,
    ): Result<CreatedTable> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(baseUrl)
            val payloadMap = linkedMapOf<String, Any?>(
                "table_name" to params.tableName.trim().ifBlank { "Private Table" },
                "variant" to if (params.variant == GameVariant.PLO4) "plo4" else "nlh",
                "max_seats" to params.maxSeats,
                "small_blind" to params.smallBlind,
                "big_blind" to params.bigBlind,
                "min_buyin" to params.minBuyin,
                "max_buyin" to params.maxBuyin,
                "disconnect_grace_ms" to params.disconnectGraceMs,
                "allow_run_it_twice" to params.allowRunItTwice,
                "allow_rabbit_hunt" to params.allowRabbitHunt,
            )
            if (params.actionClockMs != null) {
                payloadMap["action_clock_ms"] = params.actionClockMs
            }
            val payload = MiniJson.stringify(payloadMap)
            val req = Request.Builder()
                .url("$root/v1/tables/standalone")
                .header("Authorization", "Bearer ${authJwt.trim()}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                CreatedTable(
                    tableId = obj.reqLong("table_id"),
                    roomCode = obj.optStringOrNull("room_code").orEmpty(),
                )
            }
        }
    }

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
        proTier: Boolean = false,
    ): Result<CreatedClubTable> = createClubTable(
        serverUrl = serverUrl,
        token = token,
        clubId = clubId,
        tableName = tableName,
        variant = if (variant == GameVariant.PLO4) "plo4" else "nlh",
        maxSeats = maxSeats,
        smallBlind = smallBlind,
        bigBlind = bigBlind,
        minBuyin = minBuyin,
        maxBuyin = maxBuyin,
        actionClockMs = actionClockMs,
        disconnectGraceMs = disconnectGraceMs,
        allowRunItTwice = allowRunItTwice,
        allowRabbitHunt = allowRabbitHunt,
        proTier = proTier,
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
        proTier: Boolean = false,
    ): Result<CreatedClubTable> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val normalizedVariant = if (variant.equals("plo4", ignoreCase = true)) "plo4" else "nlh"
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
                "pro_tier" to proTier,
            )
            if (actionClockMs != null) {
                payloadMap["action_clock_ms"] = actionClockMs
            }
            val payload = MiniJson.stringify(payloadMap)
            val req = Request.Builder()
                .url("$root/v1/tables/club")
                .header("Authorization", "Bearer ${token.trim()}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                CreatedClubTable(
                    tableId = obj.reqLong("table_id"),
                    clubId = obj.optLongOrNull("club_id") ?: clubId,
                )
            }
        }
    }

    suspend fun listActiveTables(baseUrl: String, authJwt: String): Result<List<ActiveTableSummary>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = resolveBaseUrl(baseUrl)
                val req = Request.Builder()
                    .url("$root/v1/tables/active")
                    .header("Authorization", "Bearer ${authJwt.trim()}")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                    val obj = MiniJson.parseObject(body)
                    obj.optObjList("tables").map { t ->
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
                            canTerminate = t.optBool("can_terminate", false),
                            terminating = t.optBool("terminating", false),
                        )
                    }
                }
            }
        }

    suspend fun getTableView(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
    ): Result<TableDetailView> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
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
                )
            }
        }
    }

    suspend fun terminateTable(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
    ): Result<TerminateTableResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}")
                .header("Authorization", "Bearer ${token.trim()}")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                TerminateTableResponse(
                    tableId = obj.optLongOrNull("table_id") ?: 0L,
                    terminated = obj.optBool("terminated", resp.code == 200),
                    status = obj.optStringOrNull("status")
                        ?: if (resp.code == 202) "terminating_after_hand" else "terminated",
                )
            }
        }
    }

    suspend fun listTerminatedTables(
        baseUrl: String,
        authJwt: String,
    ): Result<List<TerminatedTableSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(baseUrl)
            val req = Request.Builder()
                .url("$root/v1/tables/terminated")
                .header("Authorization", "Bearer ${authJwt.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                obj.optObjList("tables").map { t ->
                    TerminatedTableSummary(
                        tableId = t.reqLong("table_id"),
                        tableName = t.optStringOrNull("table_name") ?: "Table",
                        clubId = t.optLongOrNull("club_id"),
                        roomCode = t.optStringOrNull("room_code"),
                        variant = t.optStringOrNull("variant") ?: "Nlh",
                        smallBlind = t.optLongOrNull("small_blind") ?: 10L,
                        bigBlind = t.optLongOrNull("big_blind") ?: 20L,
                        maxSeats = t.optIntOrNull("max_seats") ?: 6,
                        createdAtMs = t.optLongOrNull("created_at_ms") ?: 0L,
                        terminatedAtMs = t.optLongOrNull("terminated_at_ms"),
                    )
                }
            }
        }
    }

    suspend fun getTableLedger(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
    ): Result<TableLedgerResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/ledger")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                val rows = obj.optObjList("rows").map { r ->
                    TableLedgerPlayerRow(
                        userId = r.reqLong("user_id"),
                        displayName = r.optStringOrNull("display_name") ?: "Player #${r.reqLong("user_id")}",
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
                    tableName = obj.optStringOrNull("table_name") ?: "Table",
                    clubId = obj.optLongOrNull("club_id"),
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
                    rows = rows,
                )
            }
        }
    }

    suspend fun seatPlayer(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        seat: Int,
        buyin: Long,
        displayName: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(baseUrl)
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "seat" to seat,
                    "buyin" to buyin,
                    "display_name" to displayName,
                ),
            )
            val req = Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/seat")
                .header("Authorization", "Bearer ${authJwt.trim()}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
            }
        }
    }

    suspend fun standUp(baseUrl: String, authJwt: String, tableIdOrCode: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = resolveBaseUrl(baseUrl)
                val req = Request.Builder()
                    .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/stand")
                    .header("Authorization", "Bearer ${authJwt.trim()}")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                }
            }
        }

    suspend fun topUpAtTable(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        amount: Long,
        grantId: Long = System.currentTimeMillis(),
    ): Result<TopUpResult> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(baseUrl)
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "amount" to amount,
                    "grant_id" to grantId,
                ),
            )
            val req = Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/topup")
                .header("Authorization", "Bearer ${authJwt.trim()}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                TopUpResult(
                    tableId = obj.optLongOrNull("table_id") ?: 0L,
                    amount = obj.optLongOrNull("amount") ?: amount,
                    pending = obj.optBool("pending", false),
                    stack = obj.optLongOrNull("stack") ?: 0L,
                    pendingTopup = obj.optLongOrNull("pending_topup") ?: 0L,
                )
            }
        }
    }

    suspend fun setSitOut(
        baseUrl: String,
        authJwt: String,
        tableIdOrCode: String,
        sittingOut: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(baseUrl)
            val payload = MiniJson.stringify(MiniJson.objOf("sitting_out" to sittingOut))
            val req = Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/sit-out")
                .header("Authorization", "Bearer ${authJwt.trim()}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
            }
        }
    }

    suspend fun startHand(baseUrl: String, authJwt: String, tableIdOrCode: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = resolveBaseUrl(baseUrl)
                val req = Request.Builder()
                    .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/start-hand")
                    .header("Authorization", "Bearer ${authJwt.trim()}")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(parseError(resp.code, body))
                }
            }
        }

    suspend fun listTableHands(
        serverUrl: String,
        token: String,
        tableIdOrCode: String,
        cursor: Long? = null,
    ): Result<List<HandSummaryItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val suffix = if (cursor != null) "?cursor=$cursor" else ""
            val req = Request.Builder()
                .url("$root/v1/tables/${encodeSegment(tableIdOrCode)}/hands$suffix")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                obj.optObjList("hands").map { h ->
                    HandSummaryItem(
                        handId = h.reqLong("hand_id"),
                        timestampMs = h.optLongOrNull("timestamp_ms") ?: 0L,
                        totalPot = h.optLongOrNull("total_pot") ?: 0L,
                        viewerNetDelta = h.optLongOrNull("viewer_net_delta"),
                        wentToShowdown = h.optBool("went_to_showdown", false),
                        hasRabbitHunt = h.optBool("has_rabbit_hunt", false),
                        bookmarked = h.optBool("bookmarked", false),
                    )
                }
            }
        }
    }

    suspend fun getHandReplay(
        serverUrl: String,
        token: String,
        handId: Long,
    ): Result<HandReplayView> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/hands/$handId/replay")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                val participants = obj.optObjList("participants").map { p ->
                    ReplayParticipant(
                        seat = p.optIntOrNull("seat") ?: 0,
                        userId = p.optLongOrNull("user_id"),
                        displayName = p.optStringOrNull("display_name") ?: "Player",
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
                HandReplayView(
                    handId = obj.reqLong("hand_id"),
                    tableId = obj.optLongOrNull("table_id") ?: 0L,
                    variant = obj.optStringOrNull("variant") ?: "Nlh",
                    smallBlind = obj.optLongOrNull("small_blind") ?: 0L,
                    bigBlind = obj.optLongOrNull("big_blind") ?: 0L,
                    dealerSeat = obj.optIntOrNull("dealer_seat") ?: 0,
                    totalPot = obj.optLongOrNull("total_pot") ?: 0L,
                    winnerNames = obj.optStringList("winner_names"),
                    boardAWinnerNames = obj.optStringList("board_a_winner_names"),
                    boardBWinnerNames = obj.optStringList("board_b_winner_names"),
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
                )
            }
        }
    }

    suspend fun shareHand(
        serverUrl: String,
        token: String,
        handId: Long,
        anonymizeNames: Boolean = false,
        showSharerHoleCards: Boolean = true,
    ): Result<ShareLinkResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "anonymize_names" to anonymizeNames,
                    "show_sharer_hole_cards" to showSharerHoleCards,
                ),
            )
            val req = Request.Builder()
                .url("$root/v1/hands/$handId/share")
                .header("Authorization", "Bearer ${token.trim()}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                ShareLinkResponse(
                    slug = obj.reqString("slug"),
                    path = obj.optStringOrNull("path") ?: "/h/${obj.reqString("slug")}",
                )
            }
        }
    }

    suspend fun getClubLedgerCsv(
        serverUrl: String,
        token: String,
        clubId: Long,
        periodId: Long? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val suffix = if (periodId != null) "?period_id=$periodId" else ""
            val req = Request.Builder()
                .url("$root/clubs/$clubId/ledger.csv$suffix")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                body
            }
        }
    }

    suspend fun getClubLedgerPng(
        serverUrl: String,
        token: String,
        clubId: Long,
        periodId: Long? = null,
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val suffix = if (periodId != null) "?period_id=$periodId" else ""
            val req = Request.Builder()
                .url("$root/clubs/$clubId/ledger.png$suffix")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty()
                    error(parseError(resp.code, errBody))
                }
                resp.body?.bytes() ?: ByteArray(0)
            }
        }
    }

    suspend fun listClubLedgerCycles(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<ClubLedgerCyclesResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/ledger/cycles")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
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
            }
        }
    }

    suspend fun closeClubLedgerCycle(
        serverUrl: String,
        token: String,
        clubId: Long,
    ): Result<CloseClubCycleResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/ledger/cycles/close")
                .header("Authorization", "Bearer ${token.trim()}")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                CloseClubCycleResponse(
                    clubId = obj.optLongOrNull("club_id") ?: clubId,
                    archivedPeriodId = obj.optLongOrNull("archived_period_id") ?: 0L,
                    newPeriodId = obj.optLongOrNull("new_period_id") ?: 0L,
                )
            }
        }
    }

    suspend fun listClubCycleTables(
        serverUrl: String,
        token: String,
        clubId: Long,
        periodId: Long? = null,
    ): Result<List<ClubCycleTableItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val suffix = periodId?.let { "?period_id=$it" }.orEmpty()
            val req = Request.Builder()
                .url("$root/v1/clubs/$clubId/ledger/tables$suffix")
                .header("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                obj.optObjList("tables").map { t ->
                    ClubCycleTableItem(
                        tableId = t.reqLong("table_id"),
                        tableName = t.optStringOrNull("table_name") ?: "Table #${t.reqLong("table_id")}",
                        status = t.optStringOrNull("status") ?: "Terminated",
                        playerCount = t.optIntOrNull("player_count") ?: 0,
                        sessionCount = t.optIntOrNull("session_count") ?: 0,
                        totalBuyIn = t.optLongOrNull("total_buy_in") ?: 0L,
                        totalCashOut = t.optLongOrNull("total_cash_out") ?: 0L,
                        lastActivityMs = t.optLongOrNull("last_activity_ms") ?: 0L,
                    )
                }
            }
        }
    }

    suspend fun submitGrievance(
        serverUrl: String,
        token: String,
        category: String,
        subject: String,
        description: String,
    ): Result<GrievanceReceipt> = withContext(Dispatchers.IO) {
        runCatching {
            val root = resolveBaseUrl(serverUrl)
            val payload = MiniJson.stringify(
                MiniJson.objOf(
                    "category" to category.trim(),
                    "subject" to subject.trim(),
                    "description" to description.trim(),
                ),
            )
            val req = Request.Builder()
                .url("$root/v1/compliance/grievances")
                .header("Authorization", "Bearer ${token.trim()}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error(parseError(resp.code, body))
                val obj = MiniJson.parseObject(body)
                GrievanceReceipt(ticketId = obj.reqLong("ticket_id"))
            }
        }
    }
}
