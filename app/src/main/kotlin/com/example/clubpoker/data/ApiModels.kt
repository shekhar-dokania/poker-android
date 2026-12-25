package com.example.clubpoker.data

import com.example.clubpoker.BuildConfig
import com.example.clubpoker.proto.PokerCard
import java.net.URI
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class GoogleProviderConfig(
    val enabled: Boolean = false,
    val clientId: String? = null,
    val iosClientId: String? = null,
    val androidClientId: String? = null,
    val redirectUri: String? = null,
    val scopes: List<String> = listOf("openid", "email", "profile"),
)

data class AppleProviderConfig(
    val enabled: Boolean = false,
    val serviceId: String? = null,
    val bundleId: String? = null,
    val redirectUri: String? = null,
    val scopes: List<String> = listOf("name", "email"),
)

data class FacebookProviderConfig(
    val enabled: Boolean = false,
    val appId: String? = null,
    val redirectUri: String? = null,
    val oauthSupported: Boolean = false,
    val limitedLoginSupported: Boolean = false,
    val scopes: List<String> = listOf("public_profile", "email"),
)

data class PhoneProviderConfig(
    val enabled: Boolean = false,
    val otpLength: Int = 6,
    val resendCooldownSecs: Long = 60L,
    val allowedCountryCodes: List<String> = emptyList(),
    val indiaDltEnabled: Boolean = false,
    val defaultCountryCode: String = "1",
)

data class PhoneOtpDispatchResponse(
    val sent: Boolean = true,
    val phoneMasked: String,
    val expiresInSecs: Long = 300L,
    val resendCooldownSecs: Long = 60L,
)

data class PhoneLinkResponse(
    val linked: Boolean = true,
    val userId: Long,
    val phoneMasked: String,
)

private val ITU_3_DIGIT_CALLING_CODES = setOf(
    "211", "212", "213", "216", "218", "220", "221", "222", "223", "224", "225", "226", "227",
    "228", "229", "230", "231", "232", "233", "234", "235", "236", "237", "238", "239", "240",
    "241", "242", "243", "244", "245", "246", "247", "248", "249", "250", "251", "252", "253",
    "254", "255", "256", "257", "258", "260", "261", "262", "263", "264", "265", "266", "267",
    "268", "269", "290", "291", "297", "298", "299", "350", "351", "352", "353", "354", "355",
    "356", "357", "358", "359", "370", "371", "372", "373", "374", "375", "376", "377", "378",
    "379", "380", "381", "382", "383", "385", "386", "387", "389", "420", "421", "423", "500",
    "501", "502", "503", "504", "505", "506", "507", "508", "509", "590", "591", "592", "593",
    "594", "595", "596", "597", "598", "599", "670", "672", "673", "674", "675", "676", "677",
    "678", "679", "680", "681", "682", "683", "685", "686", "687", "688", "689", "690", "691",
    "692", "800", "808", "850", "852", "853", "855", "856", "870", "878", "880", "881", "882",
    "883", "886", "888", "960", "961", "962", "963", "964", "965", "966", "967", "968", "970",
    "971", "972", "973", "974", "975", "976", "977", "979", "991", "992", "993", "994", "995",
    "996", "998",
)

private val ITU_2_DIGIT_CALLING_CODES = setOf(
    "20", "27", "30", "31", "32", "33", "34", "36", "39", "40", "41", "43", "44", "45", "46",
    "47", "48", "49", "51", "52", "53", "54", "55", "56", "57", "58", "60", "61", "62", "63",
    "64", "65", "66", "81", "82", "84", "86", "90", "91", "92", "93", "94", "95", "98",
)

fun normalizeE164Phone(raw: String): String? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith('+')) return null
    val sb = StringBuilder(trimmed.length)
    sb.append('+')
    for (i in 1 until trimmed.length) {
        val ch = trimmed[i]
        when {
            ch == ' ' || ch == '-' || ch == '(' || ch == ')' -> continue
            ch in '0'..'9' -> sb.append(ch)
            else -> return null
        }
    }
    val digits = sb.substring(1)
    if (digits.length !in 7..15) return null
    if (digits[0] == '0') return null
    if (digits.startsWith("91")) {
        val national = digits.substring(2)
        if (national.length != 10 || national[0] !in '6'..'9') return null
    } else if (digits.startsWith("1")) {
        val national = digits.substring(1)
        if (national.length != 10 || national[0] !in '2'..'9') return null
    }
    return sb.toString()
}

fun extractPhoneCallingCode(e164: String): String? {
    val trimmed = e164.trim()
    val digits = if (trimmed.startsWith('+')) trimmed.substring(1) else trimmed
    if (digits.isEmpty() || !digits.all { it in '0'..'9' }) return null
    if (digits.length >= 3) {
        val p3 = digits.substring(0, 3)
        if (p3 in ITU_3_DIGIT_CALLING_CODES) return p3
    }
    if (digits.length >= 2) {
        val p2 = digits.substring(0, 2)
        if (p2 in ITU_2_DIGIT_CALLING_CODES) return p2
    }
    return when (digits[0]) {
        '1' -> "1"
        '7' -> "7"
        else -> null
    }
}

fun maskPhoneE164(e164: String): String {
    val trimmed = e164.trim()
    if (trimmed.startsWith('+')) {
        val digits = trimmed.substring(1)
        if (digits.length >= 5 && digits.all { it in '0'..'9' }) {
            val suffixLen = if (digits.length >= 10) 4 else 2
            val cc = extractPhoneCallingCode(trimmed).orEmpty()
            val suffix = digits.takeLast(suffixLen)
            return if (cc.length + suffixLen < digits.length) {
                val bullets = "•".repeat(digits.length - cc.length - suffixLen)
                "+$cc$bullets$suffix"
            } else {
                val bullets = "•".repeat((digits.length - suffixLen).coerceAtLeast(0))
                "+$bullets$suffix"
            }
        }
    }
    return if (trimmed.length <= 2) {
        "••••"
    } else {
        "••••${trimmed.takeLast(2)}"
    }
}

data class AuthProvidersResponse(
    val devLoginEnabled: Boolean = true,
    val google: GoogleProviderConfig = GoogleProviderConfig(),
    val apple: AppleProviderConfig = AppleProviderConfig(),
    val facebook: FacebookProviderConfig = FacebookProviderConfig(),
    val phone: PhoneProviderConfig = PhoneProviderConfig(),
) {
    companion object {
        fun fallback(googleWebClientId: String = ""): AuthProvidersResponse {
            val cleanGoogleId = googleWebClientId.trim().takeIf { it.isNotEmpty() }
            return AuthProvidersResponse(
                devLoginEnabled = false,
                google = GoogleProviderConfig(
                    enabled = cleanGoogleId != null,
                    clientId = cleanGoogleId,
                ),
                apple = AppleProviderConfig(enabled = false),
                facebook = FacebookProviderConfig(enabled = false),
                phone = PhoneProviderConfig(enabled = false),
            )
        }
    }
}

data class LogoutResponse(
    val loggedOut: Boolean,
    val revokedSessions: Long = 0L,
)

data class ClubSummary(
    val clubId: Long,
    val name: String,
    val ownerId: Long = 0L,
    val role: String = "Member",
    val nickname: String = "",
    val status: String = "Active",
    val allowMembersToHost: Boolean = false,
    val showLedgerToAll: Boolean = false,
) {
    val isPending: Boolean get() = status.equals("Pending", ignoreCase = true)
    val isActive: Boolean get() = !isPending
    val isOwner: Boolean get() = role.equals("Owner", ignoreCase = true)
    val isManager: Boolean get() = role.equals("Manager", ignoreCase = true)
    val isAdminOrManager: Boolean get() = isActive && (isOwner || isManager)
}

data class ClubSettings(
    val clubId: Long = 0L,
    val name: String? = null,
    val allowMembersToHost: Boolean = false,
    val showLedgerToAll: Boolean = false,
    val showMembersToAll: Boolean = false,
    val autoApproveJoinRequests: Boolean = false,
    val allowStraddles: Boolean = true,
    val allowRunItTwice: Boolean = true,
    val allowRabbitHunt: Boolean = true,
    val allowBombPots: Boolean = true,
    val allowOpponentHud: Boolean = true,
    val defaultClubPoolBps: Int = 0,
    val defaultClubPoolCapChips: Long = 0L,
    val defaultClubPoolNoFlopNoDrop: Boolean = true,
)

fun formatPlayerDisplayName(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "Player"
    if (trimmed == "Deleted User" || trimmed.startsWith("Player #")) return trimmed
    val replaced = buildString(trimmed.length) {
        for (ch in trimmed) {
            when {
                ch == '.' || ch == ',' || ch == '_' || ch == '-' || ch == '+' || ch == '/' || ch == '\\' -> append(' ')
                ch.isLetterOrDigit() || ch.isWhitespace() -> append(ch)
                else -> append(' ')
            }
        }
    }
    val words = replaced.split(Regex("\\s+")).filter { it.isNotEmpty() }.map { word ->
        val first = word.first().uppercaseChar()
        val rest = word.substring(1)
        val hasLower = rest.any { it.isLowerCase() }
        val hasUpper = rest.any { it.isUpperCase() }
        val tail = if (hasLower && hasUpper) rest else rest.lowercase()
        first + tail
    }
    if (words.isEmpty()) return trimmed
    return words.joinToString(" ").take(32).trim()
}

data class ClubInviteResponse(
    val inviteId: Long,
    val clubId: Long,
    val clubCode: String,
    val inviteUrl: String,
    val deepLink: String,
    val usesCount: Int = 0,
)

data class ClubMemberItem(
    val userId: Long,
    val nickname: String,
    val role: String,
    val status: String,
    val joinedAtSecs: Long = 0L,
    val avatarId: String? = null,
    val nicknameLocked: Boolean = false,
)

data class ClubNicknameUpdateResult(
    val clubId: Long,
    val userId: Long,
    val nickname: String,
    val nicknameLocked: Boolean = false,
)

data class ClubMembersResponse(
    val clubId: Long,
    val members: List<ClubMemberItem>,
    val pendingRequests: List<ClubMemberItem>,
)

data class NotificationItem(
    val notificationId: Long,
    val kind: String,
    val clubId: Long? = null,
    val tableId: Long? = null,
    val tournamentId: Long? = null,
    val title: String,
    val body: String,
    val isRead: Boolean = false,
    val createdAtSecs: Long = 0L,
    val actionRequired: Boolean = false,
    val resolvedAtSecs: Long? = null,
    val resolutionLabel: String? = null,
    val applicantUserId: Long? = null,
) {
    val isUnresolvedAction: Boolean
        get() = actionRequired && !isRead && resolvedAtSecs == null
}

data class NotificationsResponse(
    val unreadCount: Int = 0,
    val actionRequiredCount: Int = 0,
    val notifications: List<NotificationItem> = emptyList(),
)

data class NotificationPreferences(
    val clubTableStarted: Boolean = true,
    val clubJoinRequests: Boolean = true,
    val membershipUpdates: Boolean = true,
    val ledgerUpdates: Boolean = true,
    val tableAlerts: Boolean = true,
    val mutedClubIds: List<Long> = emptyList(),
)

data class PushTokenRequest(
    val platform: String,
    val token: String,
    val apnsEnvironment: String? = null,
)

sealed interface NotificationDeepLinkTarget {
    data class OpenTable(val tableId: Long) : NotificationDeepLinkTarget
    data class OpenTournament(
        val clubId: Long,
        val tournamentId: Long,
        val openPlayers: Boolean = false,
    ) : NotificationDeepLinkTarget
    data class OpenClubMembers(val clubId: Long) : NotificationDeepLinkTarget
    data class OpenClubDetail(val clubId: Long) : NotificationDeepLinkTarget
    data class OpenClubLedger(val clubId: Long) : NotificationDeepLinkTarget
    data object OpenBilling : NotificationDeepLinkTarget
    data object OpenClubs : NotificationDeepLinkTarget
    data object OpenLobby : NotificationDeepLinkTarget
}

fun resolveNotificationDeepLink(
    kind: String,
    clubId: Long?,
    tableId: Long?,
    tournamentId: Long? = null,
): NotificationDeepLinkTarget = when (kind) {
    "TOURNAMENT_STARTED",
    "TOURNAMENT_RESUMED",
    "TOURNAMENT_FINAL_TABLE",
    "TOURNAMENT_TABLE_MOVED", -> if (tableId != null && tableId > 0L) {
        NotificationDeepLinkTarget.OpenTable(tableId)
    } else if (clubId != null && clubId > 0L && tournamentId != null && tournamentId > 0L) {
        NotificationDeepLinkTarget.OpenTournament(clubId, tournamentId)
    } else if (clubId != null && clubId > 0L) {
        NotificationDeepLinkTarget.OpenClubDetail(clubId)
    } else {
        NotificationDeepLinkTarget.OpenLobby
    }
    "TOURNAMENT_ENTRY_REQUEST" -> if (clubId != null && clubId > 0L && tournamentId != null && tournamentId > 0L) {
        NotificationDeepLinkTarget.OpenTournament(clubId, tournamentId, openPlayers = true)
    } else if (tableId != null && tableId > 0L) {
        NotificationDeepLinkTarget.OpenTable(tableId)
    } else if (clubId != null && clubId > 0L) {
        NotificationDeepLinkTarget.OpenClubDetail(clubId)
    } else {
        NotificationDeepLinkTarget.OpenClubs
    }
    "TOURNAMENT_CREATED",
    "TOURNAMENT_STARTING_SOON",
    "TOURNAMENT_ENTRY_APPROVED",
    "TOURNAMENT_ENTRY_REJECTED",
    "TOURNAMENT_ENTRY_REMOVED",
    "TOURNAMENT_ANNOUNCEMENT",
    "TOURNAMENT_CANCELLED",
    "TOURNAMENT_FINISHED", -> if (clubId != null && clubId > 0L && tournamentId != null && tournamentId > 0L) {
        NotificationDeepLinkTarget.OpenTournament(clubId, tournamentId)
    } else if (tableId != null && tableId > 0L) {
        NotificationDeepLinkTarget.OpenTable(tableId)
    } else if (clubId != null && clubId > 0L) {
        NotificationDeepLinkTarget.OpenClubDetail(clubId)
    } else {
        NotificationDeepLinkTarget.OpenClubs
    }
    "CLUB_TABLE_STARTED",
    "TABLE_RESUMED",
    "TABLE_RECOVERED",
    "TABLE_BUYIN_REQUEST",
    "TABLE_BUYIN_DECISION", -> if (tableId != null && tableId > 0L) {
        NotificationDeepLinkTarget.OpenTable(tableId)
    } else if (clubId != null && clubId > 0L) {
        NotificationDeepLinkTarget.OpenClubDetail(clubId)
    } else {
        NotificationDeepLinkTarget.OpenLobby
    }
    "CLUB_JOIN_REQUEST" -> if (clubId != null && clubId > 0L) {
        NotificationDeepLinkTarget.OpenClubMembers(clubId)
    } else {
        NotificationDeepLinkTarget.OpenClubs
    }
    "CLUB_JOIN_DECISION", "CLUB_ROLE_CHANGED" -> if (clubId != null && clubId > 0L) {
        NotificationDeepLinkTarget.OpenClubDetail(clubId)
    } else {
        NotificationDeepLinkTarget.OpenClubs
    }
    "CLUB_LEDGER_CLOSED" -> if (clubId != null && clubId > 0L) {
        NotificationDeepLinkTarget.OpenClubDetail(clubId)
    } else {
        NotificationDeepLinkTarget.OpenClubs
    }
    "YOUR_TURN" -> if (tableId != null && tableId > 0L) {
        NotificationDeepLinkTarget.OpenTable(tableId)
    } else {
        NotificationDeepLinkTarget.OpenLobby
    }
    "CLUB_GAME_SCHEDULED",
    "CLUB_GAME_REMINDER", -> if (clubId != null && clubId > 0L) {
        NotificationDeepLinkTarget.OpenClubDetail(clubId)
    } else {
        NotificationDeepLinkTarget.OpenClubs
    }
    "LOW_HOSTING_CREDITS" -> NotificationDeepLinkTarget.OpenBilling
    "CLUB_MEMBER_REMOVED" -> NotificationDeepLinkTarget.OpenClubs
    else -> NotificationDeepLinkTarget.OpenLobby
}

private val CUSTOM_DEEP_LINK_SCHEMES = setOf("clubpoker", "acekicker")
private val PROD_DEEP_LINK_HOSTS = setOf("acekicker.app", "api.acekicker.app")
private val STAGING_DEEP_LINK_HOSTS = setOf("staging.acekicker.app", "staging-api.acekicker.app")
private val DEBUG_LOCAL_HTTP_HOSTS = setOf("127.0.0.1", "localhost", "10.0.2.2")

private val SHARED_HAND_SLUG_REGEX = Regex("^[A-Za-z0-9_-]{1,64}$")
private val TOURNAMENT_CODE_REGEX = Regex("^[A-Za-z0-9_-]{4,32}$")
private val TABLE_CODE_REGEX = Regex("^[A-Za-z0-9_-]{1,32}$")

/**
 * Validates whether a deep-link host/scheme pair is on the Ace Kicker allowlist (SEC-27).
 * Rejects non-HTTPS production hosts, lookalike domains (`acekicker.app.evil.com`),
 * and restricts staging/loopback hosts to matching build configurations.
 */
fun isAllowedDeepLinkHost(
    scheme: String?,
    host: String?,
    allowStaging: Boolean = BuildConfig.ALLOW_ENV_SWITCH,
    allowLocalHttp: Boolean = BuildConfig.DEBUG,
): Boolean {
    val normScheme = scheme?.lowercase(Locale.US) ?: return false
    val normHost = host?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() } ?: return false
    if (normHost.endsWith('.')) return false
    return when (normScheme) {
        "https" -> normHost in PROD_DEEP_LINK_HOSTS || (allowStaging && normHost in STAGING_DEEP_LINK_HOSTS)
        "http" -> allowLocalHttp && normHost in DEBUG_LOCAL_HTTP_HOSTS
        else -> false
    }
}

private fun parseAllowedDeepLinkUri(
    raw: String,
    allowStaging: Boolean,
    allowLocalHttp: Boolean,
): URI? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.contains('\\') || trimmed.any { it.isWhitespace() || it.isISOControl() }) {
        return null
    }
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    if (uri.rawUserInfo != null) return null
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
    if (scheme in CUSTOM_DEEP_LINK_SCHEMES) {
        if (uri.host.isNullOrBlank() || uri.port != -1) return null
        return uri
    }
    if (!isAllowedDeepLinkHost(scheme, uri.host, allowStaging, allowLocalHttp)) return null
    if (scheme == "https" && uri.port != -1 && uri.port != 443) return null
    return uri
}

/**
 * Extracts an 8-char invite code from a raw code or a shared URL on an allowlisted host
 * (`https://acekicker.app/join/ABCD1234`, `clubpoker://join/ABCD1234`, `acekicker://join/ABCD1234`, `/c/ABCD1234`).
 */
fun extractClubInviteCode(
    raw: String,
    allowStaging: Boolean = BuildConfig.ALLOW_ENV_SWITCH,
    allowLocalHttp: Boolean = BuildConfig.DEBUG,
): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val candidate = when {
        trimmed.contains("://") -> {
            val uri = parseAllowedDeepLinkUri(trimmed, allowStaging, allowLocalHttp) ?: return null
            val scheme = uri.scheme.lowercase(Locale.US)
            if (scheme in CUSTOM_DEEP_LINK_SCHEMES) {
                val host = uri.host?.lowercase(Locale.US)
                if (host != "join" && host != "c") return null
                uri.rawPath?.trim('/') ?: return null
            } else {
                val path = uri.rawPath.orEmpty()
                when {
                    path.startsWith("/join/", ignoreCase = true) -> path.substring(6).trim('/')
                    path.startsWith("/c/", ignoreCase = true) -> path.substring(3).trim('/')
                    else -> return null
                }
            }
        }
        trimmed.startsWith("/join/", ignoreCase = true) ->
            trimmed.substring(6).substringBefore('?').substringBefore('#').trim('/')
        trimmed.startsWith("/c/", ignoreCase = true) ->
            trimmed.substring(3).substringBefore('?').substringBefore('#').trim('/')
        else -> trimmed
    }
    return if (candidate.length == 8 && candidate.all { it.isLetterOrDigit() }) {
        candidate.uppercase(Locale.US)
    } else {
        null
    }
}

/**
 * Maps API hostnames to their public non-API web share domain (`acekicker.app` / `staging.acekicker.app`)
 * so shared hand, club invite, and table invite links use clean web/App-Link URLs.
 */
fun canonicalShareBaseUrl(rawUrl: String, overrideBaseUrl: String? = null): String {
    val cleanOverride = overrideBaseUrl?.trim()?.trimEnd('/')
    if (!cleanOverride.isNullOrEmpty() && cleanOverride.startsWith("https://")) {
        return cleanOverride
    }
    val trimmed = rawUrl.trim().trimEnd('/')
    if (trimmed.isEmpty()) return "https://acekicker.app"
    return trimmed
        .replace("://staging-api.acekicker.app", "://staging.acekicker.app")
        .replace("://api.acekicker.app", "://acekicker.app")
}

/**
 * Extracts a shared hand slug from a `/h/{slug}` deep link URL on an allowlisted host
 * (`clubpoker://h/<slug>`, `acekicker://h/<slug>`, or `https://acekicker.app/h/<slug>`).
 */
fun extractSharedHandSlug(
    raw: String,
    allowStaging: Boolean = BuildConfig.ALLOW_ENV_SWITCH,
    allowLocalHttp: Boolean = BuildConfig.DEBUG,
): String? {
    val uri = parseAllowedDeepLinkUri(raw, allowStaging, allowLocalHttp) ?: return null
    val scheme = uri.scheme.lowercase(Locale.US)
    val rawSlug = if (scheme in CUSTOM_DEEP_LINK_SCHEMES) {
        if (!uri.host.equals("h", ignoreCase = true)) return null
        uri.rawPath?.trim('/') ?: return null
    } else {
        val path = uri.rawPath.orEmpty()
        if (!path.startsWith("/h/", ignoreCase = true)) return null
        path.substring(3).trim('/')
    }
    return rawSlug.takeIf { SHARED_HAND_SLUG_REGEX.matches(it) }
}

/**
 * Extracts a numeric hand ID from a `/h/{handId}` deep link URL when the slug is purely numeric.
 */
fun extractSharedHandId(
    raw: String,
    allowStaging: Boolean = BuildConfig.ALLOW_ENV_SWITCH,
    allowLocalHttp: Boolean = BuildConfig.DEBUG,
): Long? = extractSharedHandSlug(raw, allowStaging, allowLocalHttp)?.toLongOrNull()?.takeIf { it > 0L }

/**
 * Extracts a tournament invite code from a shareable tournament link on an allowlisted host
 * (`https://acekicker.app/tourney/<CODE>`, `clubpoker://tourney/<CODE>`, `acekicker://tourney/<CODE>`).
 */
fun extractTournamentInviteCode(
    raw: String,
    allowStaging: Boolean = BuildConfig.ALLOW_ENV_SWITCH,
    allowLocalHttp: Boolean = BuildConfig.DEBUG,
): String? {
    val uri = parseAllowedDeepLinkUri(raw, allowStaging, allowLocalHttp) ?: return null
    val scheme = uri.scheme.lowercase(Locale.US)
    val rawCode = if (scheme in CUSTOM_DEEP_LINK_SCHEMES) {
        if (!uri.host.equals("tourney", ignoreCase = true)) return null
        uri.rawPath?.trim('/') ?: return null
    } else {
        val path = uri.rawPath.orEmpty()
        if (!path.startsWith("/tourney/", ignoreCase = true)) return null
        path.substring(9).trim('/')
    }
    return rawCode.takeIf { TOURNAMENT_CODE_REGEX.matches(it) }?.uppercase(Locale.US)
}

/**
 * Extracts a scheduled game invite code from a shareable game link on an allowlisted host
 * (`https://acekicker.app/game/<CODE>`, `clubpoker://game/<CODE>`, `acekicker://game/<CODE>`).
 */
fun extractGameScheduleInviteCode(
    raw: String,
    allowStaging: Boolean = BuildConfig.ALLOW_ENV_SWITCH,
    allowLocalHttp: Boolean = BuildConfig.DEBUG,
): String? {
    val uri = parseAllowedDeepLinkUri(raw, allowStaging, allowLocalHttp) ?: return null
    val scheme = uri.scheme.lowercase(Locale.US)
    val rawCode = if (scheme in CUSTOM_DEEP_LINK_SCHEMES) {
        if (!uri.host.equals("game", ignoreCase = true)) return null
        uri.rawPath?.trim('/') ?: return null
    } else {
        val path = uri.rawPath.orEmpty()
        if (!path.startsWith("/game/", ignoreCase = true)) return null
        path.substring(6).trim('/')
    }
    return rawCode.takeIf { TOURNAMENT_CODE_REGEX.matches(it) }?.uppercase(Locale.US)
}

data class DisplayNameCheckResponse(
    val available: Boolean,
    val normalized: String,
    val reason: String? = null,
    val suggestions: List<String> = emptyList(),
)

data class ScheduleInviteDetailResponse(
    val schedule: ClubGameSchedule,
    val clubId: Long,
    val clubName: String,
    val clubMembershipStatus: String,
    val autoApproveJoinRequests: Boolean,
    val inviteUrl: String? = null,
)

data class ScheduleInviteRsvpResponse(
    val schedule: ClubGameSchedule,
    val clubId: Long,
    val clubName: String,
    val clubMembershipStatus: String,
    val joinedClub: Boolean,
    val clubJoinPending: Boolean,
    val inviteUrl: String? = null,
)

/**
 * Extracts a table room code or table ID from a table deep link on an allowlisted host
 * (`https://acekicker.app/t/<CODE>`, `clubpoker://t/<CODE>`, `clubpoker://table/<CODE>`, `acekicker://t/<CODE>`).
 */
fun extractTableRoomCode(
    raw: String,
    allowStaging: Boolean = BuildConfig.ALLOW_ENV_SWITCH,
    allowLocalHttp: Boolean = BuildConfig.DEBUG,
): String? {
    val uri = parseAllowedDeepLinkUri(raw, allowStaging, allowLocalHttp) ?: return null
    val scheme = uri.scheme.lowercase(Locale.US)
    val rawCode = if (scheme in CUSTOM_DEEP_LINK_SCHEMES) {
        val host = uri.host?.lowercase(Locale.US)
        if (host != "t" && host != "table") return null
        uri.rawPath?.trim('/') ?: return null
    } else {
        val path = uri.rawPath.orEmpty()
        if (!path.startsWith("/t/", ignoreCase = true)) return null
        path.substring(3).trim('/')
    }
    if (!TABLE_CODE_REGEX.matches(rawCode)) return null
    return rawCode.takeIf { it.all { ch -> ch.isLetterOrDigit() } }?.uppercase(Locale.US)
        ?: rawCode
}

data class SeatPlayerResult(
    val pendingApproval: Boolean = false,
    val requestId: Long? = null,
)

data class BuyinRequestItem(
    val requestId: Long,
    val kind: String,
    val userId: Long,
    val displayName: String,
    val seat: Int,
    val amount: Long,
    val createdAtMs: Long,
)

data class BuyinRequestDecisionResult(
    val requestId: Long,
    val approved: Boolean,
    val kind: String,
    val userId: Long,
    val amount: Long,
)

/**
 * Returns a human-readable poker variant label (`"Hold'em"`, `"Omaha"`, `"5-Card Omaha"`, `"Mixed"`).
 */
fun formatReadableVariantName(variant: String): String = when (variant.trim().uppercase(java.util.Locale.US)) {
    "PLO5", "5-CARD OMAHA" -> "5-Card Omaha"
    "PLO4", "OMAHA", "PLO" -> "Omaha"
    "ROE", "MIXED" -> "Mixed"
    else -> "Hold'em"
}

/**
 * Formats an automatic readable table name from the local day, time-of-day, and variant
 * (e.g. `"Friday Night Hold'em"`, `"Sunday Afternoon Omaha"`, `"Thursday Evening Mixed"`).
 */
fun formatAutoTableName(
    variant: String,
    smallBlind: Long = 0L,
    bigBlind: Long = 0L,
    nowMillis: Long = System.currentTimeMillis(),
): String {
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
    val day = when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
        java.util.Calendar.SUNDAY -> "Sunday"
        java.util.Calendar.MONDAY -> "Monday"
        java.util.Calendar.TUESDAY -> "Tuesday"
        java.util.Calendar.WEDNESDAY -> "Wednesday"
        java.util.Calendar.THURSDAY -> "Thursday"
        java.util.Calendar.FRIDAY -> "Friday"
        else -> "Saturday"
    }
    val timeOfDay = when (cal.get(java.util.Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Morning"
        in 12..16 -> "Afternoon"
        in 17..20 -> "Evening"
        else -> "Night"
    }
    val game = formatReadableVariantName(variant)
    return "$day $timeOfDay $game"
}

/**
 * Appends a short `#2`, `#3`, ... suffix when [baseName] already exists on the same local day.
 */
fun disambiguateTableName(
    baseName: String,
    existingNamesOnSameDay: Collection<String>,
): String {
    val trimmedBase = baseName.trim().ifEmpty { "Poker Table" }
    val taken = existingNamesOnSameDay.map { it.trim().lowercase(java.util.Locale.US) }.toSet()
    if (trimmedBase.lowercase(java.util.Locale.US) !in taken) return trimmedBase
    var n = 2
    while ("$trimmedBase #$n".lowercase(java.util.Locale.US) in taken) {
        n++
    }
    return "$trimmedBase #$n"
}

fun isSameLocalCalendarDay(aMillis: Long, bMillis: Long): Boolean {
    if (aMillis <= 0L || bMillis <= 0L) return false
    val a = java.util.Calendar.getInstance().apply { timeInMillis = aMillis }
    val b = java.util.Calendar.getInstance().apply { timeInMillis = bMillis }
    return a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) &&
        a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR)
}

data class ClubTableSummary(
    val tableId: Long,
    val tableName: String,
    val clubId: Long,
    val roomCode: String?,
    val status: String,
    val variant: String,
    val smallBlind: Long,
    val bigBlind: Long,
    val minBuyin: Long,
    val maxBuyin: Long,
    val maxSeats: Int,
    val seatedPlayers: Int,
    val playerCount: Int,
    val totalBuyIn: Long,
    val handsPlayed: Long,
    val createdAtMs: Long,
    val terminatedAtMs: Long?,
    val isHeroSeated: Boolean = false,
    val isHeroTurn: Boolean = false,
    val canTerminate: Boolean = false,
    val terminating: Boolean = false,
    val launchedByUserId: Long = 0L,
    val launchedByName: String? = null,
) {
    val isLive: Boolean
        get() = status.equals("Running", ignoreCase = true) ||
            status.equals("Terminating", ignoreCase = true) ||
            status.equals("Active", ignoreCase = true)
}

enum class ClubTableListFilter(val label: String) {
    ALL("All"),
    LIVE("Live"),
    ENDED("Ended"),
}

data class ClubTableDateSection(
    val key: String,
    val title: String,
    val isLiveSection: Boolean,
    val tables: List<ClubTableSummary>,
)

fun groupAndFilterClubTables(
    tables: List<ClubTableSummary>,
    filter: ClubTableListFilter,
    query: String,
    nowMillis: Long = System.currentTimeMillis(),
): List<ClubTableDateSection> {
    val q = query.trim().lowercase(java.util.Locale.US)
    val filtered = tables.filter { tbl ->
        val matchesFilter = when (filter) {
            ClubTableListFilter.ALL -> true
            ClubTableListFilter.LIVE -> tbl.isLive
            ClubTableListFilter.ENDED -> !tbl.isLive
        }
        if (!matchesFilter) return@filter false
        if (q.isEmpty()) return@filter true
        val readableGame = formatReadableVariantName(tbl.variant).lowercase(java.util.Locale.US)
        val stakes = "${tbl.smallBlind}/${tbl.bigBlind}"
        tbl.tableName.lowercase(java.util.Locale.US).contains(q) ||
            tbl.variant.lowercase(java.util.Locale.US).contains(q) ||
            readableGame.contains(q) ||
            stakes.contains(q)
    }

    val sections = mutableListOf<ClubTableDateSection>()
    val live = filtered.filter { it.isLive }.sortedByDescending { it.createdAtMs }
    if (live.isNotEmpty()) {
        sections += ClubTableDateSection(
            key = "live",
            title = "Live Now",
            isLiveSection = true,
            tables = live,
        )
    }

    val ended = filtered.filter { !it.isLive }.sortedByDescending { it.terminatedAtMs ?: it.createdAtMs }
    if (ended.isNotEmpty()) {
        val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val yestCal = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        val sameYearFmt = SimpleDateFormat("EEE, MMM d", java.util.Locale.US)
        val diffYearFmt = SimpleDateFormat("EEE, MMM d, yyyy", java.util.Locale.US)
        val grouped = linkedMapOf<String, Pair<String, MutableList<ClubTableSummary>>>()
        ended.forEach { tbl ->
            val ts = tbl.createdAtMs.takeIf { it > 0L } ?: (tbl.terminatedAtMs ?: nowMillis)
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = ts }
            val key = "${cal.get(java.util.Calendar.YEAR)}-${cal.get(java.util.Calendar.DAY_OF_YEAR)}"
            val title = when {
                cal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR) &&
                    cal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR) -> "Today"
                cal.get(java.util.Calendar.YEAR) == yestCal.get(java.util.Calendar.YEAR) &&
                    cal.get(java.util.Calendar.DAY_OF_YEAR) == yestCal.get(java.util.Calendar.DAY_OF_YEAR) -> "Yesterday"
                cal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR) -> sameYearFmt.format(java.util.Date(ts))
                else -> diffYearFmt.format(java.util.Date(ts))
            }
            val bucket = grouped.getOrPut(key) { title to mutableListOf() }
            bucket.second += tbl
        }
        grouped.forEach { (key, pair) ->
            sections += ClubTableDateSection(
                key = key,
                title = pair.first,
                isLiveSection = false,
                tables = pair.second,
            )
        }
    }
    return sections
}

data class CombinedLedgerTableItem(
    val tableId: Long,
    val tableName: String,
    val status: String,
    val variant: String,
    val smallBlind: Long,
    val bigBlind: Long,
    val createdAtMs: Long,
    val terminatedAtMs: Long?,
    val playerCount: Int,
    val totalBuyIn: Long,
    val totalChipsOut: Long,
    val handsPlayed: Long,
    val clubPoolChips: Long? = null,
) {
    val isLive: Boolean
        get() = status.equals("Running", ignoreCase = true) ||
            status.equals("Terminating", ignoreCase = true)
}

data class CombinedLedgerPlayerRow(
    val userId: Long,
    val displayName: String,
    val chipsIn: Long,
    val chipsOut: Long,
    val netDelta: Long,
    val handsPlayed: Long,
    val sessionsCount: Int,
    val tablesPlayed: Int,
    val isSeated: Boolean,
)

data class CombinedLedgerResponse(
    val clubId: Long,
    val clubName: String,
    val tableCount: Int,
    val hasLiveTables: Boolean,
    val totalBuyIn: Long,
    val totalChipsOut: Long,
    val netCheck: Long,
    val totalClubPoolChips: Long? = null,
    val showSummaryTotals: Boolean = true,
    val tables: List<CombinedLedgerTableItem>,
    val rows: List<CombinedLedgerPlayerRow>,
)

fun formatCombinedLedgerShareText(data: CombinedLedgerResponse): String = buildString {
    val fmt = { n: Long -> String.format(java.util.Locale.US, "%,d", n) }
    val sorted = data.rows.sortedWith(
        compareByDescending<CombinedLedgerPlayerRow> { it.netDelta }
            .thenBy { it.displayName.lowercase(java.util.Locale.US) },
    )
    appendLine("♠️ ${data.clubName} — Combined Ledger")
    val meta = buildList {
        add("${data.tableCount} table${if (data.tableCount == 1) "" else "s"}")
        add("${sorted.size} player${if (sorted.size == 1) "" else "s"}")
        if (data.showSummaryTotals) {
            add("Total ${fmt(data.totalBuyIn)}")
            val poolChips = data.totalClubPoolChips ?: 0L
            if (poolChips > 0L) add("Club Pool ${fmt(poolChips)}")
        }
        if (data.hasLiveTables) add("Includes live stacks")
    }
    appendLine(meta.joinToString(" • "))
    appendLine()
    sorted.forEach { r ->
        val dot = when {
            r.netDelta > 0L -> "🟢"
            r.netDelta < 0L -> "🔴"
            else -> "⚪️"
        }
        val net = if (r.netDelta > 0L) "+${fmt(r.netDelta)}" else fmt(r.netDelta)
        appendLine("$dot ${r.displayName}: $net")
        val tableSuffix = if (r.tablesPlayed > 1) " • ${r.tablesPlayed}t" else ""
        val handsSuffix = if (r.handsPlayed > 0L) " • ${r.handsPlayed}h" else ""
        appendLine("   In ${fmt(r.chipsIn)} → Out ${fmt(r.chipsOut)}$tableSuffix$handsSuffix")
    }
    if (data.showSummaryTotals && data.netCheck != 0L) {
        val diff = if (data.netCheck > 0L) "+${fmt(data.netCheck)}" else fmt(data.netCheck)
        appendLine()
        appendLine("⚠️ Unbalanced: $diff")
    }
    appendLine()
    append("Shared from Ace Kicker")
}

private val CSV_FORMULA_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')

/**
 * Encodes a string cell for RFC 4180 CSV export with OWASP spreadsheet formula
 * neutralization (prefixing values starting with `=`, `+`, `-`, `@`, `\t`, or `\r`
 * with `'`, and quoting values containing `,`, `"`, `\n`, or `\r`) (SEC-31).
 */
fun escapeCsvCell(raw: String): String {
    val neutralized = if (raw.isNotEmpty() && raw[0] in CSV_FORMULA_PREFIXES) {
        "'$raw"
    } else {
        raw
    }
    return if (neutralized.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"${neutralized.replace("\"", "\"\"")}\""
    } else {
        neutralized
    }
}

fun formatCombinedLedgerCsv(data: CombinedLedgerResponse): String = buildString {
    appendLine("Player,Tables Played,Hands Played,Buy-In,Out,Net")
    data.rows.sortedByDescending { it.netDelta }.forEach { r ->
        appendLine("${escapeCsvCell(r.displayName)},${r.tablesPlayed},${r.handsPlayed},${r.chipsIn},${r.chipsOut},${r.netDelta}")
    }
    val poolChips = data.totalClubPoolChips ?: 0L
    if (poolChips > 0L) {
        appendLine("Club Pool,0,0,0,$poolChips,$poolChips")
    }
}

data class CreatedClub(
    val clubId: Long,
    val name: String,
)

data class CreatedClubTable(
    val tableId: Long,
    val clubId: Long,
)

data class TableDetailView(
    val tableId: Long,
    val clubId: Long?,
    val ownerId: Long,
    val roomCode: String?,
    val tableName: String,
    val variant: String,
    val maxSeats: Int,
    val smallBlind: Long,
    val bigBlind: Long,
    val minBuyin: Long,
    val maxBuyin: Long,
    val phase: String,
    val handId: Long?,
    val street: String,
    val potTotal: Long,
    val seatedPlayers: Int,
    val canTerminate: Boolean = false,
    val canManageFloor: Boolean? = null,
    val canManageCoHosts: Boolean = false,
    val coHostUserIds: List<Long> = emptyList(),
    val launchedByUserId: Long = 0L,
    val launchedByName: String? = null,
    val clubManagerUserIds: List<Long> = emptyList(),
    val isQuickSeat: Boolean = false,
    val tournamentId: Long? = null,
    val tournamentName: String? = null,
    val isTournamentMode: Boolean = false,
)

data class LaunchQuickSeatResult(
    val tableId: Long,
    val tableName: String,
    val isQuickSeat: Boolean,
)

data class TerminateTableResponse(
    val tableId: Long,
    val terminated: Boolean,
    val status: String,
)

data class TerminatedTableSummary(
    val tableId: Long,
    val tableName: String,
    val clubId: Long?,
    val clubName: String? = null,
    val roomCode: String?,
    val variant: String,
    val smallBlind: Long,
    val bigBlind: Long,
    val maxSeats: Int,
    val createdAtMs: Long,
    val terminatedAtMs: Long?,
)

data class TableLedgerPlayerRow(
    val userId: Long,
    val displayName: String,
    val chipsIn: Long,
    val chipsOut: Long,
    val netDelta: Long,
    val handsPlayed: Int,
    val sessionsCount: Int,
    val isSeated: Boolean,
)

data class TableLedgerResponse(
    val tableId: Long,
    val tableName: String,
    val clubId: Long?,
    val clubName: String? = null,
    val roomCode: String?,
    val status: String,
    val variant: String,
    val smallBlind: Long,
    val bigBlind: Long,
    val createdAtMs: Long,
    val terminatedAtMs: Long?,
    val totalBuyIn: Long,
    val totalChipsOut: Long,
    val netCheck: Long,
    val totalClubPoolChips: Long? = null,
    val showSummaryTotals: Boolean = true,
    val ownerId: Long? = null,
    val isTournamentMode: Boolean = false,
    val isQuickSeat: Boolean = false,
    val rows: List<TableLedgerPlayerRow>,
)

data class TableAwardItem(
    val key: String,
    val title: String,
    val subtitle: String = "",
    val winnerUserId: Long = 0L,
    val winnerName: String = "Player",
    val statLabel: String = "",
)

data class TableAwardsResponse(
    val tableId: Long = 0L,
    val tableName: String = "Poker Table",
    val totalHands: Int = 0,
    val awards: List<TableAwardItem> = emptyList(),
    val shareUrl: String = "https://acekicker.app",
)

data class RematchTableResponse(
    val tableId: Long = 0L,
    val roomCode: String? = null,
    val tableName: String = "Poker Table",
    val invitedCount: Int = 0,
)

fun parseTableAwardsResponse(json: String): TableAwardsResponse {
    val obj = MiniJson.parseObject(json)
    val awards = obj.optObjList("awards").mapNotNull { item ->
        val title = item.optStringOrNull("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val key = item.optStringOrNull("key")?.takeIf { it.isNotBlank() } ?: title.lowercase()
        TableAwardItem(
            key = key,
            title = title,
            subtitle = item.optStringOrNull("subtitle").orEmpty(),
            winnerUserId = item.optLongOrNull("winner_user_id") ?: 0L,
            winnerName = formatPlayerDisplayName(item.optStringOrNull("winner_name") ?: "Player"),
            statLabel = item.optStringOrNull("stat_label").orEmpty(),
        )
    }
    return TableAwardsResponse(
        tableId = obj.optLongOrNull("table_id") ?: 0L,
        tableName = obj.optStringOrNull("table_name")?.takeIf { it.isNotBlank() } ?: "Poker Table",
        totalHands = obj.optIntOrNull("total_hands") ?: 0,
        awards = awards,
        shareUrl = obj.optStringOrNull("share_url")?.takeIf { it.isNotBlank() } ?: "https://acekicker.app",
    )
}

fun parseRematchTableResponse(json: String): RematchTableResponse {
    val obj = MiniJson.parseObject(json)
    return RematchTableResponse(
        tableId = obj.optLongOrNull("table_id") ?: 0L,
        roomCode = obj.optStringOrNull("room_code")?.takeIf { it.isNotBlank() },
        tableName = obj.optStringOrNull("table_name")?.takeIf { it.isNotBlank() } ?: "Poker Table",
        invitedCount = obj.optIntOrNull("invited_count") ?: 0,
    )
}

data class HandSummaryItem(
    val handId: Long,
    val handNumber: Long = 0L,
    val timestampMs: Long,
    val totalPot: Long,
    val viewerNetDelta: Long?,
    val wentToShowdown: Boolean,
    val hasRabbitHunt: Boolean,
    val bookmarked: Boolean,
    val variant: String = "",
    val smallBlind: Long = 0L,
    val bigBlind: Long = 0L,
    val winnerNames: List<String> = emptyList(),
    val winningHand: String = "",
    val boardA: List<Int> = emptyList(),
    val viewerHoleCards: List<Int?> = emptyList(),
    val tableCreatedAtMs: Long? = null,
    val tableTerminatedAtMs: Long? = null,
    val tableId: Long = 0L,
    val clubId: Long? = null,
    val tableName: String = "",
    val clubName: String = "",
)

data class BookmarkedHandsResponse(
    val hands: List<HandSummaryItem>,
    val limit: Int = 50,
)

data class UserProfileResult(
    val displayName: String,
    val avatarId: String?,
)

data class ReplayParticipant(
    val seat: Int,
    val userId: Long?,
    val displayName: String,
    val avatarId: String? = null,
    val startingStack: Long,
    val endingStack: Long,
    val netDelta: Long,
    val holeCards: List<Int?>,
    val revealedMask: Int,
)

data class ReplayTimelineEvent(
    val street: String,
    val kind: String,
    val seat: Int? = null,
    val amount: Long = 0L,
    val boardIndex: Int = 0,
    val cards: List<Int> = emptyList(),
    val category: String? = null,
    val label: String = "",
)

data class HandFairnessProof(
    val hash: String,
    val runout: List<String> = emptyList(),
    val runoutCards: List<Int> = emptyList(),
    val salt: String,
    val preimage: String,
)

data class SeedCeremonyContribution(
    val seat: Int,
    val playerId: Long? = null,
    val clientCommit: String,
    val clientSecret: String? = null,
    val verified: Boolean,
)

data class SeedCeremonyProof(
    val serverSeed: String,
    val serverCommit: String,
    val finalSeed: String,
    val contributions: List<SeedCeremonyContribution> = emptyList(),
    val serverVerified: Boolean? = null,
)

data class SeedCeremonyVerificationResult(
    val status: FairnessVerificationStatus,
    val serverCommitValid: Boolean = false,
    val finalSeedValid: Boolean = false,
    val computedFinalSeed: String? = null,
    val verifiedContributors: Int = 0,
    val totalContributors: Int = 0,
    val reason: String? = null,
)

enum class FairnessVerificationStatus {
    VERIFIED,
    MISMATCH,
    UNAVAILABLE,
}

data class FairnessVerificationResult(
    val status: FairnessVerificationStatus,
    val computedHash: String? = null,
    val reason: String? = null,
)

/**
 * Verifies a completed hand replay's provably-fair commit-reveal proof:
 * 1. Canonical card notation (`2..9,T,J,Q,K,A` + `c,d,h,s`) and `v1:runout=<...>:salt=<hex>` preimage.
 * 2. SHA-256(preimage) == fairness.hash.
 * 3. Every dealt board card (Board A + rabbit hunt, and Board B if present) appears in strict deal order
 *    inside the committed `runout_cards` prefix.
 */
fun verifyHandFairness(replay: HandReplayView): FairnessVerificationResult {
    val proof = replay.fairness ?: return FairnessVerificationResult(
        status = FairnessVerificationStatus.UNAVAILABLE,
        reason = "No fairness commitment recorded for this hand.",
    )
    val normalizedHash = proof.hash.trim().lowercase(Locale.US)
    val normalizedSalt = proof.salt.trim().lowercase(Locale.US)
    if (normalizedHash.length != 64 || !normalizedHash.all { it in '0'..'9' || it in 'a'..'f' }) {
        return FairnessVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Malformed SHA-256 hash.")
    }
    if (normalizedSalt.length != 64 || !normalizedSalt.all { it in '0'..'9' || it in 'a'..'f' }) {
        return FairnessVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Malformed salt.")
    }
    if (proof.runoutCards.isEmpty()) {
        return FairnessVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Committed runout is empty.")
    }
    if (proof.runoutCards.any { it !in 0..51 }) {
        return FairnessVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Runout contains an invalid card byte.")
    }
    if (proof.runoutCards.distinct().size != proof.runoutCards.size) {
        return FairnessVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Committed runout contains duplicate cards.")
    }

    val canonicalRunout = proof.runoutCards.map { PokerCard(it).canonicalCode }
    if (proof.runout.isNotEmpty() && proof.runout != canonicalRunout) {
        return FairnessVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Runout string list does not match card bytes.")
    }
    val expectedPreimage = "v1:runout=${canonicalRunout.joinToString(",")}:salt=$normalizedSalt"
    if (proof.preimage != expectedPreimage) {
        return FairnessVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Canonical preimage mismatch.")
    }

    val digest = MessageDigest.getInstance("SHA-256").digest(proof.preimage.toByteArray(Charsets.UTF_8))
    val computedHash = digest.joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xFF) }
    if (computedHash != normalizedHash) {
        return FairnessVerificationResult(
            status = FairnessVerificationStatus.MISMATCH,
            computedHash = computedHash,
            reason = "SHA-256(preimage) does not match committed hash.",
        )
    }

    val boardAAndRabbit = replay.boardA + replay.rabbitHuntCards
    if (!isStrictSubsequence(boardAAndRabbit, proof.runoutCards)) {
        return FairnessVerificationResult(
            status = FairnessVerificationStatus.MISMATCH,
            computedHash = computedHash,
            reason = "Dealt Board A / rabbit-hunt cards do not match committed runout sequence.",
        )
    }
    val boardB = replay.boardB.orEmpty()
    if (boardB.isNotEmpty() && !isStrictSubsequence(boardB, proof.runoutCards)) {
        return FairnessVerificationResult(
            status = FairnessVerificationStatus.MISMATCH,
            computedHash = computedHash,
            reason = "Dealt Board B cards do not match committed runout sequence.",
        )
    }

    return FairnessVerificationResult(
        status = FairnessVerificationStatus.VERIFIED,
        computedHash = computedHash,
    )
}

/**
 * Independently verifies the multi-party commit-reveal hand seed ceremony:
 * 1. `SHA-256(server_seed) == server_commit`
 * 2. Each seat contribution's `SHA-256(client_secret) == client_commit`
 * 3. `SHA-256("CP_SEED_V1" || server_seed || sorted_verified_client_secrets) == final_seed`
 */
fun verifySeedCeremony(replay: HandReplayView): SeedCeremonyVerificationResult {
    val proof = replay.seedCeremony ?: return SeedCeremonyVerificationResult(
        status = FairnessVerificationStatus.UNAVAILABLE,
        reason = "No multi-party seed ceremony recorded for this hand.",
    )
    val serverSeed = decodeHex32(proof.serverSeed)
        ?: return SeedCeremonyVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Malformed server_seed.")
    val serverCommit = decodeHex32(proof.serverCommit)
        ?: return SeedCeremonyVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Malformed server_commit.")
    val recordedFinalSeed = decodeHex32(proof.finalSeed)
        ?: return SeedCeremonyVerificationResult(FairnessVerificationStatus.MISMATCH, reason = "Malformed final_seed.")

    val sha256 = MessageDigest.getInstance("SHA-256")
    val serverCommitValid = sha256.digest(serverSeed).contentEquals(serverCommit)

    val sortedContribs = proof.contributions.sortedBy { it.seat }
    val verifiedSecrets = mutableListOf<ByteArray>()
    var flagsMatch = true
    for (c in sortedContribs) {
        val commitBytes = decodeHex32(c.clientCommit)
        val secretBytes = c.clientSecret?.let(::decodeHex32)
        val hashValid = commitBytes != null && secretBytes != null && sha256.digest(secretBytes).contentEquals(commitBytes)
        if (hashValid && secretBytes != null) {
            verifiedSecrets += secretBytes
        }
        if (c.verified != hashValid) {
            flagsMatch = false
        }
    }

    val preimageSize = 10 + 32 + verifiedSecrets.size * 32
    val preimage = ByteArray(preimageSize)
    val tag = "CP_SEED_V1".toByteArray(Charsets.US_ASCII)
    System.arraycopy(tag, 0, preimage, 0, tag.size)
    System.arraycopy(serverSeed, 0, preimage, 10, 32)
    var offset = 42
    for (sec in verifiedSecrets) {
        System.arraycopy(sec, 0, preimage, offset, 32)
        offset += 32
    }
    val computedFinalBytes = sha256.digest(preimage)
    val computedFinalHex = computedFinalBytes.joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xFF) }
    val finalSeedValid = serverCommitValid && flagsMatch && computedFinalBytes.contentEquals(recordedFinalSeed)

    val status = if (serverCommitValid && finalSeedValid && (proof.serverVerified != false)) {
        FairnessVerificationStatus.VERIFIED
    } else {
        FairnessVerificationStatus.MISMATCH
    }
    val reason = when {
        status == FairnessVerificationStatus.VERIFIED -> null
        !serverCommitValid -> "Revealed server seed does not match pre-deal commitment."
        !flagsMatch -> "Contributor verification flag mismatch."
        !computedFinalBytes.contentEquals(recordedFinalSeed) -> "Recomputed CP_SEED_V1 final seed does not match."
        else -> "Server-side deck verification failed."
    }
    return SeedCeremonyVerificationResult(
        status = status,
        serverCommitValid = serverCommitValid,
        finalSeedValid = finalSeedValid,
        computedFinalSeed = computedFinalHex,
        verifiedContributors = verifiedSecrets.size,
        totalContributors = sortedContribs.size,
        reason = reason,
    )
}

private fun decodeHex32(hex: String): ByteArray? {
    val clean = hex.trim()
    if (clean.length != 64) return null
    val out = ByteArray(32)
    for (i in 0 until 32) {
        val hi = clean[i * 2].digitToIntOrNull(16) ?: return null
        val lo = clean[i * 2 + 1].digitToIntOrNull(16) ?: return null
        out[i] = ((hi shl 4) or lo).toByte()
    }
    return out
}

private fun isStrictSubsequence(needle: List<Int>, haystack: List<Int>): Boolean {
    var cursor = 0
    for (item in needle) {
        var found = false
        while (cursor < haystack.size) {
            if (haystack[cursor] == item) {
                cursor += 1
                found = true
                break
            }
            cursor += 1
        }
        if (!found) return false
    }
    return true
}

data class HandReplayView(
    val handId: Long,
    val tableId: Long,
    val variant: String,
    val smallBlind: Long,
    val bigBlind: Long,
    val dealerSeat: Int = 0,
    val totalPot: Long,
    val winnerNames: List<String> = emptyList(),
    val boardAWinnerNames: List<String> = emptyList(),
    val boardBWinnerNames: List<String> = emptyList(),
    val winningHand: String = "",
    val winningCards: List<Int> = emptyList(),
    val winningHandB: String? = null,
    val winningCardsB: List<Int> = emptyList(),
    val boardA: List<Int>,
    val boardB: List<Int>?,
    val rabbitHuntCards: List<Int>,
    val participants: List<ReplayParticipant>,
    val timeline: List<ReplayTimelineEvent> = emptyList(),
    val anonymized: Boolean,
    val textSummary: String,
    val fairness: HandFairnessProof? = null,
    val seedCeremony: SeedCeremonyProof? = null,
    val bookmarked: Boolean = false,
)

data class ShareLinkResponse(
    val slug: String,
    val path: String,
)

data class WalletSnapshot(
    val ownerId: Long,
    val balanceCentiCredits: Long,
    val starterGrantClaimed: Boolean,
    val activeTables: List<String>,
)

data class RunwayEstimate(
    val ownerId: Long,
    val balanceCentiCredits: Long,
    val totalHourlyBurn: Long,
    val remainingSeconds: Long?,
    val remainingMinutes: Long?,
    val warning: String,
)

data class CreditPackItem(
    val sku: String,
    val title: String,
    val subtitle: String,
    val centiCredits: Long,
    val credits: Long,
    val estimatedHours: Long,
    val displayPrice: String,
    val currency: String,
    val badge: String? = null,
)

data class CreditCatalogResponse(
    val hourlyRateCentiCredits: Long,
    val tickCostCentiCredits: Long,
    val tickDurationSecs: Long,
    val starterGrantCentiCredits: Long,
    val preflightMinCentiCredits: Long,
    val betaPurchaseEnabled: Boolean,
    val packs: List<CreditPackItem>,
)

data class PromoRedeemResponse(
    val ownerId: Long,
    val code: String,
    val creditedCentiCredits: Long,
    val newBalanceCentiCredits: Long,
)

data class PurchaseCreditsResponse(
    val ownerId: Long,
    val provider: String,
    val productSku: String,
    val externalTxId: String,
    val creditedCentiCredits: Long,
    val newBalanceCentiCredits: Long,
    val alreadyProcessed: Boolean,
)

data class CreditLedgerEntryItem(
    val entryId: Long,
    val deltaCentiCredits: Long,
    val balanceAfterCentiCredits: Long,
    val kind: String,
    val reason: String,
    val tableId: String? = null,
    val tableName: String? = null,
    val createdAtSecs: Long,
)

data class CreditHistoryResponse(
    val ownerId: Long,
    val balanceCentiCredits: Long,
    val entries: List<CreditLedgerEntryItem>,
    val nextCursor: Long? = null,
    val hasMore: Boolean = false,
)

data class GrievanceReceipt(
    val ticketId: Long,
)

data class ClubLedgerRow(
    val recordType: String,
    val clubId: Long,
    val periodId: Long,
    val periodStatus: String,
    val userId: Long,
    val sessionsAttended: Int,
    val handsPlayed: Long,
    val chipsIn: Long,
    val chipsOut: Long,
    val manualAdjustments: Long,
    val netDelta: Long,
)

data class ClubLedgerData(
    val clubId: Long?,
    val periodId: Long?,
    val periodStatus: String?,
    val rows: List<ClubLedgerRow>,
    val rawCsv: String,
)

data class ClubLedgerCycleItem(
    val periodId: Long,
    val status: String,
    val openedAtMs: Long,
    val closedAtMs: Long?,
    val sessionCount: Int,
) {
    val isActive: Boolean get() = status.equals("Active", ignoreCase = true)
}

data class ClubLedgerCyclesResponse(
    val clubId: Long,
    val canCloseCycle: Boolean,
    val runningClubTables: Int,
    val cycles: List<ClubLedgerCycleItem>,
)

data class CloseClubCycleResponse(
    val clubId: Long,
    val archivedPeriodId: Long,
    val newPeriodId: Long,
)

enum class ClubLeaderboardWindow(val wire: String, val shortLabel: String) {
    DAY("24h", "24H"),
    WEEK("7d", "7D"),
    MONTH("30d", "30D"),
    ALL_TIME("all_time", "All Time");

    companion object {
        fun fromWire(raw: String?): ClubLeaderboardWindow =
            entries.firstOrNull { it.wire == raw } ?: WEEK
    }
}

data class ClubLeaderboardEntry(
    val rank: Int,
    val userId: Long,
    val displayName: String,
    val avatarId: String?,
    val role: String,
    val netDelta: Long,
    val chipsIn: Long,
    val chipsOut: Long,
    val handsPlayed: Long,
    val sessionsCount: Long,
    val bestSessionDelta: Long,
)

data class ClubLeaderboardResponse(
    val clubId: Long,
    val window: ClubLeaderboardWindow,
    val totalPlayers: Int,
    val totalHands: Long,
    val heroEntry: ClubLeaderboardEntry?,
    val entries: List<ClubLeaderboardEntry>,
)

data class ClubCycleTableItem(
    val tableId: Long,
    val tableName: String,
    val status: String,
    val playerCount: Int,
    val sessionCount: Int,
    val totalBuyIn: Long,
    val totalCashOut: Long,
    val lastActivityMs: Long,
)

data class RecentTableEntry(
    val tableIdOrCode: String,
    val label: String,
    val tableId: Long? = null,
)

fun parseClubLedgerCsv(csv: String): ClubLedgerData {
    val lines = csv
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    if (lines.isEmpty()) {
        return ClubLedgerData(
            clubId = null,
            periodId = null,
            periodStatus = null,
            rows = emptyList(),
            rawCsv = csv,
        )
    }

    val rows = mutableListOf<ClubLedgerRow>()
    lines.forEachIndexed { index, line ->
        val cols = parseCsvLine(line)
        if (cols.isEmpty()) return@forEachIndexed
        if (index == 0 && cols[0].equals("Record Type", ignoreCase = true)) {
            return@forEachIndexed
        }
        if (cols.size < 11) return@forEachIndexed

        val clubId = parseSignedLong(cols[1]) ?: return@forEachIndexed
        val periodId = parseSignedLong(cols[2]) ?: return@forEachIndexed
        val userId = parseSignedLong(cols[4]) ?: return@forEachIndexed
        val sessionsAttended = parseSignedLong(cols[5])?.toInt() ?: return@forEachIndexed
        val handsPlayed = parseSignedLong(cols[6]) ?: return@forEachIndexed
        val chipsIn = parseSignedLong(cols[7]) ?: return@forEachIndexed
        val chipsOut = parseSignedLong(cols[8]) ?: return@forEachIndexed
        val manualAdjustments = parseSignedLong(cols[9]) ?: return@forEachIndexed
        val netDelta = parseSignedLong(cols[10]) ?: return@forEachIndexed

        rows += ClubLedgerRow(
            recordType = cols[0],
            clubId = clubId,
            periodId = periodId,
            periodStatus = cols[3],
            userId = userId,
            sessionsAttended = sessionsAttended,
            handsPlayed = handsPlayed,
            chipsIn = chipsIn,
            chipsOut = chipsOut,
            manualAdjustments = manualAdjustments,
            netDelta = netDelta,
        )
    }

    val first = rows.firstOrNull()
    return ClubLedgerData(
        clubId = first?.clubId,
        periodId = first?.periodId,
        periodStatus = first?.periodStatus,
        rows = rows,
        rawCsv = csv,
    )
}

private fun parseSignedLong(raw: String): Long? {
    val clean = raw.trim().removePrefix("+")
    return clean.toLongOrNull()
}

private fun parseCsvLine(line: String): List<String> {
    val fields = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        if (inQuotes) {
            if (ch == '"') {
                if (i + 1 < line.length && line[i + 1] == '"') {
                    current.append('"')
                    i += 2
                    continue
                } else {
                    inQuotes = false
                }
            } else {
                current.append(ch)
            }
        } else {
            when (ch) {
                ',' -> {
                    fields += current.toString().trim()
                    current.setLength(0)
                }
                '"' -> inQuotes = true
                else -> current.append(ch)
            }
        }
        i++
    }
    fields += current.toString().trim()
    return fields
}

/**
 * Pure-Kotlin RFC-8259 JSON parser & serializer so API/session serialization works identically
 * on Android runtime and JVM unit tests without `org.json` Android framework stubs.
 */
internal object MiniJson {
    fun parseObject(text: String): Map<String, Any?> {
        val parsed = Parser(text).parseRoot()
        @Suppress("UNCHECKED_CAST")
        return parsed as? Map<String, Any?>
            ?: throw IllegalArgumentException("Expected JSON object")
    }

    fun parseArray(text: String): List<Any?> {
        val parsed = Parser(text).parseRoot()
        @Suppress("UNCHECKED_CAST")
        return parsed as? List<Any?>
            ?: throw IllegalArgumentException("Expected JSON array")
    }

    fun stringify(value: Any?): String {
        val sb = StringBuilder()
        writeValue(sb, value)
        return sb.toString()
    }

    fun objOf(vararg pairs: Pair<String, Any?>): Map<String, Any?> = linkedMapOf(*pairs)

    private fun writeValue(sb: StringBuilder, value: Any?) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(value)
            is Number -> sb.append(value)
            is String -> writeString(sb, value)
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeString(sb, k.toString())
                    sb.append(':')
                    writeValue(sb, v)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                for (item in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeValue(sb, item)
                }
                sb.append(']')
            }
            else -> writeString(sb, value.toString())
        }
    }

    private fun writeString(sb: StringBuilder, s: String) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseRoot(): Any? {
            skipWs()
            val v = readValue()
            skipWs()
            if (pos != src.length) {
                throw IllegalArgumentException("Unexpected trailing JSON content at index $pos")
            }
            return v
        }

        private fun readValue(): Any? {
            skipWs()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val ch = src[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                '-', in '0'..'9' -> readNumber()
                else -> throw IllegalArgumentException("Unexpected JSON char '$ch' at $pos")
            }
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWs()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                if (pos >= src.length || src[pos] != '"') {
                    throw IllegalArgumentException("Expected object key at $pos")
                }
                val key = readString()
                skipWs()
                if (pos >= src.length || src[pos] != ':') {
                    throw IllegalArgumentException("Expected ':' at $pos")
                }
                pos++
                val value = readValue()
                map[key] = value
                skipWs()
                if (pos >= src.length) throw IllegalArgumentException("Unterminated JSON object")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWs()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list += readValue()
                skipWs()
                if (pos >= src.length) throw IllegalArgumentException("Unterminated JSON array")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun readString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun readBoolean(): Boolean =
            if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Invalid boolean at $pos")
            }

        private fun readNull(): Any? {
            if (src.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalArgumentException("Invalid null at $pos")
        }

        private fun readNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWs() {
            while (pos < src.length && src[pos] in charArrayOf(' ', '\t', '\n', '\r')) {
                pos++
            }
        }
    }
}

internal fun Map<String, Any?>.optStringOrNull(key: String): String? {
    val v = this[key] ?: return null
    val s = v.toString()
    return s.takeIf { it.isNotEmpty() }
}

internal fun Map<String, Any?>.reqString(key: String): String =
    (this[key] as? String) ?: throw IllegalArgumentException("Missing string field '$key'")

internal fun Map<String, Any?>.optString(key: String, default: String = ""): String =
    optStringOrNull(key) ?: default

internal fun Map<String, Any?>.optLongOrNull(key: String): Long? =
    (this[key] as? Number)?.toLong()

internal fun Map<String, Any?>.reqLong(key: String): Long =
    (this[key] as? Number)?.toLong() ?: throw IllegalArgumentException("Missing numeric field '$key'")

internal fun Map<String, Any?>.optIntOrNull(key: String): Int? =
    (this[key] as? Number)?.toInt()

internal fun Map<String, Any?>.optDoubleOrNull(key: String): Double? =
    (this[key] as? Number)?.toDouble()?.takeIf { it.isFinite() }

internal fun Map<String, Any?>.optBool(key: String, default: Boolean = false): Boolean =
    (this[key] as? Boolean) ?: default

@Suppress("UNCHECKED_CAST")
internal fun Map<String, Any?>.optObjOrNull(key: String): Map<String, Any?>? =
    this[key] as? Map<String, Any?>

@Suppress("UNCHECKED_CAST")
internal fun Map<String, Any?>.optObjList(key: String): List<Map<String, Any?>> =
    (this[key] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

internal fun Map<String, Any?>.optIntList(key: String): List<Int> =
    (this[key] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()

internal fun Map<String, Any?>.optLongList(key: String): List<Long> =
    (this[key] as? List<*>)?.mapNotNull { (it as? Number)?.toLong() } ?: emptyList()

internal fun Map<String, Any?>.optNullableIntList(key: String): List<Int?> =
    (this[key] as? List<*>)?.map { (it as? Number)?.toInt() } ?: emptyList()

internal fun Map<String, Any?>.optNullableIntListOrNull(key: String): List<Int>? =
    (this[key] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }

internal fun Map<String, Any?>.optStringList(key: String): List<String> =
    (this[key] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()

// ---------------------------------------------------------------------------
// Club Tournaments (Multi-Table MTT + SNG + Director Console) Wire Models
// ---------------------------------------------------------------------------

enum class TournamentStatus(val wire: String, val label: String) {
    REGISTERING("registering", "Registering"),
    RUNNING("running", "Running"),
    ON_BREAK("on_break", "On Break"),
    HAND_FOR_HAND("hand_for_hand", "Hand-for-Hand"),
    PAUSED("paused", "Paused"),
    FINISHED("finished", "Finished"),
    CANCELLED("cancelled", "Cancelled");

    val isLive: Boolean
        get() = this == RUNNING || this == ON_BREAK || this == HAND_FOR_HAND || this == PAUSED

    val isTerminal: Boolean
        get() = this == FINISHED || this == CANCELLED

    companion object {
        fun fromWire(raw: String?): TournamentStatus =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: REGISTERING
    }
}

enum class TournamentEntryStatus(val wire: String, val label: String) {
    PENDING("pending", "Pending"),
    REGISTERED("registered", "Registered"),
    SEATED("seated", "Seated"),
    ELIMINATED("eliminated", "Out"),
    REMOVED("removed", "Removed"),
    FINISHED("finished", "Finished");

    companion object {
        fun fromWire(raw: String?): TournamentEntryStatus =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: REGISTERED
    }
}

enum class TournamentTableStatus(val wire: String, val label: String) {
    ACTIVE("active", "Active"),
    BROKEN("broken", "Broken"),
    FINISHED("finished", "Finished");

    companion object {
        fun fromWire(raw: String?): TournamentTableStatus =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

enum class TournamentStartMode(val wire: String, val label: String) {
    SNG("Sng", "Sit & Go"),
    SCHEDULED("Scheduled", "Scheduled");

    companion object {
        fun fromWire(raw: String?): TournamentStartMode =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: SNG
    }
}

enum class TournamentEntryMode(val wire: String, val label: String) {
    FREEZEOUT("Freezeout", "Freezeout"),
    REENTRY("Reentry", "Re-entry"),
    REBUY_ADDON("RebuyAddon", "Rebuy + Add-on");

    companion object {
        fun fromWire(raw: String?): TournamentEntryMode =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: FREEZEOUT
    }
}

enum class BountyMode(val wire: String, val label: String) {
    NONE("None", "None"),
    FIXED("Fixed", "Fixed KO"),
    PROGRESSIVE("Progressive", "PKO");

    companion object {
        fun fromWire(raw: String?): BountyMode =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class BlindSpeed(val wire: String, val label: String, val defaultDurationSecs: Long) {
    DEEPSTACK("Deepstack", "Deepstack", 900L),
    REGULAR("Regular", "Regular", 600L),
    TURBO("Turbo", "Turbo", 300L),
    HYPER("Hyper", "Hyper", 180L),
    CUSTOM("Custom", "Custom", 480L);

    companion object {
        fun fromWire(raw: String?): BlindSpeed =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: REGULAR
    }
}

enum class TournamentDirectorAction(val wire: String, val label: String) {
    START_NOW("start_now", "Start Now"),
    PAUSE("pause", "Pause"),
    RESUME("resume", "Resume"),
    TRIGGER_BREAK("trigger_break", "Call Break"),
    CLOSE_LATE_REG("close_late_reg", "Close Late Reg"),
    CANCEL("cancel", "Cancel Tournament"),
    APPROVE_ENTRY("approve_entry", "Approve"),
    REJECT_ENTRY("reject_entry", "Reject"),
    REMOVE_ENTRY("remove_entry", "Remove"),
    ANNOUNCE("announce", "Announce");
}

sealed interface PayoutScheme {
    val label: String

    data object WinnerTakeAll : PayoutScheme {
        override val label: String = "Winner Take All"
    }
    data object Top2 : PayoutScheme {
        override val label: String = "Top 2 (65/35)"
    }
    data object Top3 : PayoutScheme {
        override val label: String = "Top 3 (50/30/20)"
    }
    data object Top15Pct : PayoutScheme {
        override val label: String = "Top 15%"
    }
    data object Top20Pct : PayoutScheme {
        override val label: String = "Top 20%"
    }
    data class Custom(val weightsBps: List<Int>) : PayoutScheme {
        override val label: String = "Custom (${weightsBps.size} places)"
    }

    fun toWireValue(): Any = when (this) {
        WinnerTakeAll -> "WinnerTakeAll"
        Top2 -> "Top2"
        Top3 -> "Top3"
        Top15Pct -> "Top15Pct"
        Top20Pct -> "Top20Pct"
        is Custom -> mapOf("Custom" to weightsBps)
    }

    companion object {
        val presets: List<PayoutScheme> = listOf(WinnerTakeAll, Top2, Top3, Top15Pct, Top20Pct)

        fun fromWire(raw: Any?): PayoutScheme = when (raw) {
            is String -> when (raw.trim()) {
                "WinnerTakeAll" -> WinnerTakeAll
                "Top2" -> Top2
                "Top3" -> Top3
                "Top15Pct" -> Top15Pct
                "Top20Pct" -> Top20Pct
                else -> Top3
            }
            is Map<*, *> -> {
                val weights = (raw["Custom"] as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toInt() }
                    ?.filter { it > 0 }
                    .orEmpty()
                if (weights.isNotEmpty()) Custom(weights) else Top3
            }
            else -> Top3
        }
    }
}

data class BlindLevel(
    val level: Int,
    val smallBlind: Long,
    val bigBlind: Long,
    val ante: Long = 0L,
    val bigBlindAnte: Boolean = true,
    val durationSecs: Long = 600L,
    val isBreak: Boolean = false,
) {
    fun toWireMap(): Map<String, Any?> = linkedMapOf(
        "level" to level,
        "small_blind" to smallBlind,
        "big_blind" to bigBlind,
        "ante" to ante,
        "big_blind_ante" to bigBlindAnte,
        "duration_secs" to durationSecs,
        "is_break" to isBreak,
    )
}

data class TournamentCurrentBlinds(
    val level: Int,
    val smallBlind: Long,
    val bigBlind: Long,
    val ante: Long,
    val bigBlindAnte: Boolean,
    val isBreak: Boolean,
)

data class TournamentNextBlinds(
    val level: Int,
    val smallBlind: Long,
    val bigBlind: Long,
    val ante: Long,
    val bigBlindAnte: Boolean,
)

data class TournamentTableBlinds(
    val smallBlind: Long,
    val bigBlind: Long,
    val ante: Long,
    val bigBlindAnte: Boolean,
)

data class TournamentConfig(
    val variant: String = "Nlh",
    val tableSize: Int = 9,
    val minPlayers: Int = 2,
    val maxPlayers: Int = 27,
    val startingStack: Long = 10_000L,
    val buyinChips: Long = 1_000L,
    val startMode: TournamentStartMode = TournamentStartMode.SNG,
    val scheduledStartMs: Long? = null,
    val timezone: String? = null,
    val entryMode: TournamentEntryMode = TournamentEntryMode.FREEZEOUT,
    val maxReentries: Int = 0,
    val lateRegLevels: Int = 0,
    val rebuyLevels: Int = 0,
    val rebuyChips: Long = 0L,
    val addonChips: Long = 0L,
    val addonCostChips: Long = 0L,
    val bountyMode: BountyMode = BountyMode.NONE,
    val bountyChips: Long = 0L,
    val blindSpeed: BlindSpeed = BlindSpeed.REGULAR,
    val blindLevels: List<BlindLevel> = emptyList(),
    val payoutScheme: PayoutScheme = PayoutScheme.Top3,
    val actionClockMs: Long = 20_000L,
    val timebankInitialMs: Long = 15_000L,
    val timebankMaxChips: Int = 3,
    val requireApproval: Boolean = false,
    val clubPoolEntryBps: Int? = null,
    val allowGuestLink: Boolean = true,
) {
    fun toWireMap(): Map<String, Any?> {
        val m = linkedMapOf<String, Any?>(
            "variant" to variant,
            "table_size" to tableSize,
            "min_players" to minPlayers,
            "max_players" to maxPlayers,
            "starting_stack" to startingStack,
            "buyin_chips" to buyinChips,
            "start_mode" to startMode.wire,
            "scheduled_start_ms" to if (startMode == TournamentStartMode.SCHEDULED) scheduledStartMs else null,
            "timezone" to if (startMode == TournamentStartMode.SCHEDULED) timezone else null,
            "entry_mode" to entryMode.wire,
            "max_reentries" to maxReentries,
            "late_reg_levels" to lateRegLevels,
            "rebuy_levels" to rebuyLevels,
            "rebuy_chips" to rebuyChips,
            "addon_chips" to addonChips,
            "addon_cost_chips" to addonCostChips,
            "bounty_mode" to bountyMode.wire,
            "bounty_chips" to if (bountyMode == BountyMode.NONE) 0L else bountyChips,
            "blind_speed" to blindSpeed.wire,
            "blind_levels" to blindLevels.map { it.toWireMap() },
            "payout_scheme" to payoutScheme.toWireValue(),
            "action_clock_ms" to actionClockMs,
            "timebank_initial_ms" to timebankInitialMs,
            "timebank_max_chips" to timebankMaxChips,
            "require_approval" to requireApproval,
            "allow_guest_link" to allowGuestLink,
        )
        if (clubPoolEntryBps != null) {
            m["club_pool_entry_bps"] = clubPoolEntryBps
        }
        return m
    }
}

data class CreateTournamentRequest(
    val name: String,
    val config: TournamentConfig,
)

data class DirectorActionRequest(
    val action: TournamentDirectorAction,
    val targetUserId: Long? = null,
    val breakDurationSecs: Long? = null,
    val message: String? = null,
)

data class TournamentSummary(
    val id: Long,
    val clubId: Long,
    val creatorUserId: Long,
    val name: String,
    val status: TournamentStatus,
    val variant: String,
    val tableSize: Int,
    val minPlayers: Int,
    val maxPlayers: Int,
    val buyinChips: Long,
    val startingStack: Long,
    val startMode: TournamentStartMode,
    val scheduledStartMs: Long?,
    val timezone: String? = null,
    val entryMode: TournamentEntryMode,
    val bountyMode: BountyMode,
    val bountyChips: Long,
    val blindSpeed: BlindSpeed,
    val currentLevel: Int,
    val smallBlind: Long,
    val bigBlind: Long,
    val ante: Long,
    val bigBlindAnte: Boolean,
    val levelRemainingMs: Long,
    val lateRegClosed: Boolean,
    val prizePoolChips: Long,
    val bountyPoolChips: Long,
    val playersRemaining: Int,
    val totalEntries: Int,
    val activeTables: Int,
    val createdAtMs: Long,
    val startedAtMs: Long?,
    val endedAtMs: Long?,
    val clubPoolChips: Long? = null,
    val clubPoolEntryBps: Int? = null,
)

data class TournamentListResponse(
    val tournaments: List<TournamentSummary>,
    val upcoming: List<TournamentSummary>,
    val live: List<TournamentSummary>,
    val completed: List<TournamentSummary>,
)

data class TournamentStanding(
    val userId: Long,
    val displayName: String,
    val status: TournamentEntryStatus,
    val entryCount: Int,
    val rebuyCount: Int,
    val addonTaken: Boolean,
    val tableId: Long?,
    val seatIdx: Int?,
    val stackChips: Long,
    val currentBountyChips: Long,
    val bountiesWonChips: Long,
    val knockouts: Int,
    val finishRank: Int?,
    val payoutChips: Long,
    val eliminatedBy: List<Long>,
    val eliminatedAtMs: Long?,
    val canReenter: Boolean,
    val clubMembershipStatus: String? = null,
)

data class TournamentActiveTable(
    val tableId: Long,
    val tableNumber: Int,
    val isFinalTable: Boolean,
    val status: TournamentTableStatus,
    val seatedCount: Int,
    val handNumber: Long,
    val minStack: Long,
    val maxStack: Long,
    val avgStack: Long,
    val blinds: TournamentTableBlinds,
)

data class TournamentEventItem(
    val id: Long,
    val kind: String,
    val message: String,
    val actorUserId: Long?,
    val createdAtMs: Long,
)

data class TournamentMyEntry(
    val userId: Long,
    val displayName: String,
    val status: TournamentEntryStatus,
    val entryCount: Int,
    val rebuyCount: Int,
    val addonTaken: Boolean,
    val tableId: Long?,
    val seatIdx: Int?,
    val stackChips: Long,
    val currentBountyChips: Long,
    val bountiesWonChips: Long,
    val knockouts: Int,
    val finishRank: Int?,
    val payoutChips: Long,
    val canReenter: Boolean,
)

data class TournamentLobbyResponse(
    val id: Long,
    val clubId: Long,
    val creatorUserId: Long,
    val name: String,
    val status: TournamentStatus,
    val config: TournamentConfig,
    val blindLevels: List<BlindLevel>,
    val currentLevelIdx: Int,
    val levelRemainingMs: Long,
    val currentBlinds: TournamentCurrentBlinds,
    val nextBlinds: TournamentNextBlinds?,
    val lateRegClosed: Boolean,
    val prizePoolChips: Long,
    val bountyPoolChips: Long,
    val totalEntries: Int,
    val totalRebuys: Int,
    val totalAddons: Int,
    val playersRemaining: Int,
    val avgStack: Long,
    val payouts: List<Long>,
    val standings: List<TournamentStanding>,
    val tables: List<TournamentActiveTable>,
    val events: List<TournamentEventItem>,
    val myEntry: TournamentMyEntry?,
    val isDirector: Boolean,
    val createdAtMs: Long,
    val startedAtMs: Long?,
    val endedAtMs: Long?,
    val updatedAtMs: Long,
    val clubPoolChips: Long? = null,
    val totalBuyinCollected: Long? = null,
    val clubName: String? = null,
    val clubMemberCount: Int? = null,
    val inviteCode: String? = null,
    val inviteUrl: String? = null,
    val deepLink: String? = null,
    val allowGuestLink: Boolean = true,
    val clubMembershipStatus: String? = null,
    val clubAutoApprove: Boolean = false,
) {
    val playingLevelsStarted: Int
        get() = blindLevels.take(currentLevelIdx + 1).count { !it.isBreak }

    val canMyEntryRebuy: Boolean
        get() {
            val me = myEntry ?: return false
            if (config.entryMode != TournamentEntryMode.REBUY_ADDON) return false
            if (!status.isLive || status == TournamentStatus.PAUSED) return false
            if (playingLevelsStarted > config.rebuyLevels) return false
            return (me.status == TournamentEntryStatus.SEATED && me.stackChips <= config.startingStack) ||
                me.status == TournamentEntryStatus.ELIMINATED
        }

    val canMyEntryAddon: Boolean
        get() {
            val me = myEntry ?: return false
            if (config.entryMode != TournamentEntryMode.REBUY_ADDON || config.addonChips <= 0L) return false
            if (status != TournamentStatus.ON_BREAK && status != TournamentStatus.RUNNING && status != TournamentStatus.PAUSED) return false
            if (me.addonTaken || me.status != TournamentEntryStatus.SEATED) return false
            return status == TournamentStatus.ON_BREAK || playingLevelsStarted >= config.rebuyLevels
        }
}

data class TournamentRankingRow(
    val userId: Long,
    val displayName: String,
    val status: TournamentEntryStatus,
    val finishRank: Int?,
    val payoutChips: Long,
    val bountiesWonChips: Long,
    val currentBountyChips: Long,
    val knockouts: Int,
    val entryCount: Int,
    val rebuyCount: Int,
    val addonTaken: Boolean,
    val eliminatedBy: List<Long>,
    val eliminatedAtMs: Long?,
)

data class TournamentResultsResponse(
    val tournamentId: Long,
    val clubId: Long,
    val name: String,
    val status: TournamentStatus,
    val prizePoolChips: Long,
    val bountyPoolChips: Long,
    val totalPayoutsChips: Long,
    val totalBountiesWonChips: Long,
    val totalEntries: Int,
    val totalRebuys: Int,
    val totalAddons: Int,
    val payouts: List<Long>,
    val rankings: List<TournamentRankingRow>,
    val startedAtMs: Long?,
    val endedAtMs: Long?,
    val isDirector: Boolean,
    val clubPoolChips: Long? = null,
    val clubPoolEntryBps: Int? = null,
    val totalBuyinCollected: Long? = null,
)

// WebSocket tournament event envelope + 7 exact variants
sealed interface TournamentWsEvent {
    data class HudUpdate(
        val status: TournamentStatus,
        val currentLevel: Int,
        val currentLevelIdx: Int,
        val isBreak: Boolean,
        val smallBlind: Long,
        val bigBlind: Long,
        val ante: Long,
        val bigBlindAnte: Boolean,
        val nextSmallBlind: Long?,
        val nextBigBlind: Long?,
        val nextAnte: Long?,
        val nextBigBlindAnte: Boolean?,
        val levelRemainingMs: Long,
        val playersRemaining: Int,
        val totalEntries: Int,
        val activeTables: Int,
        val avgStack: Long,
        val prizePoolChips: Long,
        val lateRegClosed: Boolean,
        val handForHand: Boolean,
        val paidPlaces: Int,
        val pendingEntries: Int? = null,
    ) : TournamentWsEvent

    data class TableMoved(
        val userId: Long,
        val fromTableId: Long,
        val fromSeat: Int,
        val toTableId: Long,
        val toTableNumber: Int,
        val toSeat: Int,
        val stackChips: Long,
        val isFinalTable: Boolean,
        val reason: String,
    ) : TournamentWsEvent

    data class BreakStarted(
        val durationSecs: Long,
        val remainingMs: Long,
        val manual: Boolean,
        val message: String,
    ) : TournamentWsEvent

    data class BreakEnded(
        val currentLevel: Int,
        val smallBlind: Long,
        val bigBlind: Long,
        val ante: Long,
        val bigBlindAnte: Boolean,
    ) : TournamentWsEvent

    data class Announcement(
        val message: String,
        val actorUserId: Long,
    ) : TournamentWsEvent

    data class Eliminated(
        val userId: Long,
        val displayName: String,
        val tableId: Long,
        val seat: Int,
        val finishRank: Int?,
        val eliminatedBy: List<Long>,
        val bountyLockedChips: Long,
        val bountyHeadAddedChips: Long,
        val playersRemaining: Int,
        val canReenter: Boolean,
    ) : TournamentWsEvent

    data class Finished(
        val winnerUserId: Long,
        val winnerDisplayName: String,
        val winnerPayoutChips: Long,
        val winnerBountiesWonChips: Long,
        val prizePoolChips: Long,
        val totalEntries: Int,
    ) : TournamentWsEvent
}

data class TournamentWsEnvelope(
    val serverSeq: Long,
    val serverTimeMs: Long,
    val tournamentId: Long,
    val event: TournamentWsEvent,
)

// Pure-Kotlin JSON Parsers

internal fun parseBlindLevel(obj: Map<String, Any?>): BlindLevel = BlindLevel(
    level = obj.optIntOrNull("level") ?: 1,
    smallBlind = obj.optLongOrNull("small_blind") ?: 0L,
    bigBlind = obj.optLongOrNull("big_blind") ?: 0L,
    ante = obj.optLongOrNull("ante") ?: 0L,
    bigBlindAnte = obj.optBool("big_blind_ante", true),
    durationSecs = obj.optLongOrNull("duration_secs") ?: 600L,
    isBreak = obj.optBool("is_break", false),
)

internal fun parseTournamentConfig(obj: Map<String, Any?>): TournamentConfig = TournamentConfig(
    variant = obj.optString("variant", "Nlh"),
    tableSize = obj.optIntOrNull("table_size") ?: 9,
    minPlayers = obj.optIntOrNull("min_players") ?: 2,
    maxPlayers = obj.optIntOrNull("max_players") ?: 27,
    startingStack = obj.optLongOrNull("starting_stack") ?: 10_000L,
    buyinChips = obj.optLongOrNull("buyin_chips") ?: 1_000L,
    startMode = TournamentStartMode.fromWire(obj.optStringOrNull("start_mode")),
    scheduledStartMs = obj.optLongOrNull("scheduled_start_ms"),
    timezone = obj.optStringOrNull("timezone")?.takeIf { it.isNotBlank() },
    entryMode = TournamentEntryMode.fromWire(obj.optStringOrNull("entry_mode")),
    maxReentries = obj.optIntOrNull("max_reentries") ?: 0,
    lateRegLevels = obj.optIntOrNull("late_reg_levels") ?: 0,
    rebuyLevels = obj.optIntOrNull("rebuy_levels") ?: 0,
    rebuyChips = obj.optLongOrNull("rebuy_chips") ?: 0L,
    addonChips = obj.optLongOrNull("addon_chips") ?: 0L,
    addonCostChips = obj.optLongOrNull("addon_cost_chips") ?: 0L,
    bountyMode = BountyMode.fromWire(obj.optStringOrNull("bounty_mode")),
    bountyChips = obj.optLongOrNull("bounty_chips") ?: 0L,
    blindSpeed = BlindSpeed.fromWire(obj.optStringOrNull("blind_speed")),
    blindLevels = obj.optObjList("blind_levels").map(::parseBlindLevel),
    payoutScheme = PayoutScheme.fromWire(obj["payout_scheme"]),
    actionClockMs = obj.optLongOrNull("action_clock_ms") ?: 20_000L,
    timebankInitialMs = obj.optLongOrNull("timebank_initial_ms") ?: 15_000L,
    timebankMaxChips = obj.optIntOrNull("timebank_max_chips") ?: 3,
    requireApproval = obj.optBool("require_approval", false),
    clubPoolEntryBps = if (obj.containsKey("club_pool_entry_bps")) obj.optIntOrNull("club_pool_entry_bps") else null,
    allowGuestLink = obj.optBool("allow_guest_link", true),
)

internal fun parseTournamentSummary(obj: Map<String, Any?>): TournamentSummary = TournamentSummary(
    id = obj.reqLong("id"),
    clubId = obj.optLongOrNull("club_id") ?: 0L,
    creatorUserId = obj.optLongOrNull("creator_user_id") ?: 0L,
    name = obj.optString("name", "Tournament"),
    status = TournamentStatus.fromWire(obj.optStringOrNull("status")),
    variant = obj.optString("variant", "Nlh"),
    tableSize = obj.optIntOrNull("table_size") ?: 9,
    minPlayers = obj.optIntOrNull("min_players") ?: 2,
    maxPlayers = obj.optIntOrNull("max_players") ?: 9,
    buyinChips = obj.optLongOrNull("buyin_chips") ?: 0L,
    startingStack = obj.optLongOrNull("starting_stack") ?: 0L,
    startMode = TournamentStartMode.fromWire(obj.optStringOrNull("start_mode")),
    scheduledStartMs = obj.optLongOrNull("scheduled_start_ms"),
    timezone = obj.optStringOrNull("timezone")?.takeIf { it.isNotBlank() },
    entryMode = TournamentEntryMode.fromWire(obj.optStringOrNull("entry_mode")),
    bountyMode = BountyMode.fromWire(obj.optStringOrNull("bounty_mode")),
    bountyChips = obj.optLongOrNull("bounty_chips") ?: 0L,
    blindSpeed = BlindSpeed.fromWire(obj.optStringOrNull("blind_speed")),
    currentLevel = obj.optIntOrNull("current_level") ?: 1,
    smallBlind = obj.optLongOrNull("small_blind") ?: 0L,
    bigBlind = obj.optLongOrNull("big_blind") ?: 0L,
    ante = obj.optLongOrNull("ante") ?: 0L,
    bigBlindAnte = obj.optBool("big_blind_ante", true),
    levelRemainingMs = obj.optLongOrNull("level_remaining_ms") ?: 0L,
    lateRegClosed = obj.optBool("late_reg_closed", false),
    prizePoolChips = obj.optLongOrNull("prize_pool_chips") ?: 0L,
    bountyPoolChips = obj.optLongOrNull("bounty_pool_chips") ?: 0L,
    playersRemaining = obj.optIntOrNull("players_remaining") ?: 0,
    totalEntries = obj.optIntOrNull("total_entries") ?: 0,
    activeTables = obj.optIntOrNull("active_tables") ?: 0,
    createdAtMs = obj.optLongOrNull("created_at_ms") ?: 0L,
    startedAtMs = obj.optLongOrNull("started_at_ms"),
    endedAtMs = obj.optLongOrNull("ended_at_ms"),
    clubPoolChips = if (obj.containsKey("club_pool_chips")) obj.optLongOrNull("club_pool_chips") else null,
    clubPoolEntryBps = if (obj.containsKey("club_pool_entry_bps")) obj.optIntOrNull("club_pool_entry_bps") else null,
)

fun parseTournamentListResponse(rawJson: String): TournamentListResponse {
    val obj = MiniJson.parseObject(rawJson)
    return TournamentListResponse(
        tournaments = obj.optObjList("tournaments").map(::parseTournamentSummary),
        upcoming = obj.optObjList("upcoming").map(::parseTournamentSummary),
        live = obj.optObjList("live").map(::parseTournamentSummary),
        completed = obj.optObjList("completed").map(::parseTournamentSummary),
    )
}

fun parseTournamentLobbyResponse(rawJson: String): TournamentLobbyResponse {
    val obj = MiniJson.parseObject(rawJson)
    val curObj = obj.optObjOrNull("current_blinds")
    val nextObj = obj.optObjOrNull("next_blinds")
    val myObj = obj.optObjOrNull("my_entry")
    return TournamentLobbyResponse(
        id = obj.reqLong("id"),
        clubId = obj.optLongOrNull("club_id") ?: 0L,
        creatorUserId = obj.optLongOrNull("creator_user_id") ?: 0L,
        name = obj.optString("name", "Tournament"),
        status = TournamentStatus.fromWire(obj.optStringOrNull("status")),
        config = obj.optObjOrNull("config")?.let(::parseTournamentConfig) ?: TournamentConfig(),
        blindLevels = obj.optObjList("blind_levels").map(::parseBlindLevel),
        currentLevelIdx = obj.optIntOrNull("current_level_idx") ?: 0,
        levelRemainingMs = obj.optLongOrNull("level_remaining_ms") ?: 0L,
        currentBlinds = TournamentCurrentBlinds(
            level = curObj?.optIntOrNull("level") ?: 1,
            smallBlind = curObj?.optLongOrNull("small_blind") ?: 0L,
            bigBlind = curObj?.optLongOrNull("big_blind") ?: 0L,
            ante = curObj?.optLongOrNull("ante") ?: 0L,
            bigBlindAnte = curObj?.optBool("big_blind_ante", true) ?: true,
            isBreak = curObj?.optBool("is_break", false) ?: false,
        ),
        nextBlinds = nextObj?.let {
            TournamentNextBlinds(
                level = it.optIntOrNull("level") ?: 1,
                smallBlind = it.optLongOrNull("small_blind") ?: 0L,
                bigBlind = it.optLongOrNull("big_blind") ?: 0L,
                ante = it.optLongOrNull("ante") ?: 0L,
                bigBlindAnte = it.optBool("big_blind_ante", true),
            )
        },
        lateRegClosed = obj.optBool("late_reg_closed", false),
        prizePoolChips = obj.optLongOrNull("prize_pool_chips") ?: 0L,
        bountyPoolChips = obj.optLongOrNull("bounty_pool_chips") ?: 0L,
        totalEntries = obj.optIntOrNull("total_entries") ?: 0,
        totalRebuys = obj.optIntOrNull("total_rebuys") ?: 0,
        totalAddons = obj.optIntOrNull("total_addons") ?: 0,
        playersRemaining = obj.optIntOrNull("players_remaining") ?: 0,
        avgStack = obj.optLongOrNull("avg_stack") ?: 0L,
        payouts = obj.optLongList("payouts"),
        standings = obj.optObjList("standings").map { s ->
            TournamentStanding(
                userId = s.optLongOrNull("user_id") ?: 0L,
                displayName = formatPlayerDisplayName(s.optString("display_name", "Player")),
                status = TournamentEntryStatus.fromWire(s.optStringOrNull("status")),
                entryCount = s.optIntOrNull("entry_count") ?: 1,
                rebuyCount = s.optIntOrNull("rebuy_count") ?: 0,
                addonTaken = s.optBool("addon_taken", false),
                tableId = s.optLongOrNull("table_id"),
                seatIdx = s.optIntOrNull("seat_idx"),
                stackChips = s.optLongOrNull("stack_chips") ?: 0L,
                currentBountyChips = s.optLongOrNull("current_bounty_chips") ?: 0L,
                bountiesWonChips = s.optLongOrNull("bounties_won_chips") ?: 0L,
                knockouts = s.optIntOrNull("knockouts") ?: 0,
                finishRank = s.optIntOrNull("finish_rank"),
                payoutChips = s.optLongOrNull("payout_chips") ?: 0L,
                eliminatedBy = s.optLongList("eliminated_by"),
                eliminatedAtMs = s.optLongOrNull("eliminated_at_ms"),
                canReenter = s.optBool("can_reenter", false),
                clubMembershipStatus = s.optStringOrNull("club_membership_status"),
            )
        },
        tables = obj.optObjList("tables").map { t ->
            val bObj = t.optObjOrNull("blinds")
            TournamentActiveTable(
                tableId = t.optLongOrNull("table_id") ?: 0L,
                tableNumber = t.optIntOrNull("table_number") ?: 1,
                isFinalTable = t.optBool("is_final_table", false),
                status = TournamentTableStatus.fromWire(t.optStringOrNull("status")),
                seatedCount = t.optIntOrNull("seated_count") ?: 0,
                handNumber = t.optLongOrNull("hand_number") ?: 0L,
                minStack = t.optLongOrNull("min_stack") ?: 0L,
                maxStack = t.optLongOrNull("max_stack") ?: 0L,
                avgStack = t.optLongOrNull("avg_stack") ?: 0L,
                blinds = TournamentTableBlinds(
                    smallBlind = bObj?.optLongOrNull("small_blind") ?: 0L,
                    bigBlind = bObj?.optLongOrNull("big_blind") ?: 0L,
                    ante = bObj?.optLongOrNull("ante") ?: 0L,
                    bigBlindAnte = bObj?.optBool("big_blind_ante", true) ?: true,
                ),
            )
        },
        events = obj.optObjList("events").map { e ->
            TournamentEventItem(
                id = e.optLongOrNull("id") ?: 0L,
                kind = e.optString("kind", ""),
                message = e.optString("message", ""),
                actorUserId = e.optLongOrNull("actor_user_id"),
                createdAtMs = e.optLongOrNull("created_at_ms") ?: 0L,
            )
        },
        myEntry = myObj?.let { m ->
            TournamentMyEntry(
                userId = m.optLongOrNull("user_id") ?: 0L,
                displayName = formatPlayerDisplayName(m.optString("display_name", "Player")),
                status = TournamentEntryStatus.fromWire(m.optStringOrNull("status")),
                entryCount = m.optIntOrNull("entry_count") ?: 1,
                rebuyCount = m.optIntOrNull("rebuy_count") ?: 0,
                addonTaken = m.optBool("addon_taken", false),
                tableId = m.optLongOrNull("table_id"),
                seatIdx = m.optIntOrNull("seat_idx"),
                stackChips = m.optLongOrNull("stack_chips") ?: 0L,
                currentBountyChips = m.optLongOrNull("current_bounty_chips") ?: 0L,
                bountiesWonChips = m.optLongOrNull("bounties_won_chips") ?: 0L,
                knockouts = m.optIntOrNull("knockouts") ?: 0,
                finishRank = m.optIntOrNull("finish_rank"),
                payoutChips = m.optLongOrNull("payout_chips") ?: 0L,
                canReenter = m.optBool("can_reenter", false),
            )
        },
        isDirector = obj.optBool("is_director", false),
        createdAtMs = obj.optLongOrNull("created_at_ms") ?: 0L,
        startedAtMs = obj.optLongOrNull("started_at_ms"),
        endedAtMs = obj.optLongOrNull("ended_at_ms"),
        updatedAtMs = obj.optLongOrNull("updated_at_ms") ?: 0L,
        clubPoolChips = if (obj.containsKey("club_pool_chips")) obj.optLongOrNull("club_pool_chips") else null,
        totalBuyinCollected = if (obj.containsKey("total_buyin_collected")) obj.optLongOrNull("total_buyin_collected") else null,
        clubName = obj.optStringOrNull("club_name"),
        clubMemberCount = obj.optIntOrNull("club_member_count"),
        inviteCode = obj.optStringOrNull("invite_code"),
        inviteUrl = obj.optStringOrNull("invite_url"),
        deepLink = obj.optStringOrNull("deep_link"),
        allowGuestLink = obj.optBool("allow_guest_link", true),
        clubMembershipStatus = obj.optStringOrNull("club_membership_status"),
        clubAutoApprove = obj.optBool("club_auto_approve", false),
    )
}

data class MyTournamentItem(
    val tournamentId: Long,
    val clubId: Long,
    val clubName: String,
    val clubMembershipStatus: String,
    val name: String,
    val inviteCode: String,
    val status: TournamentStatus,
    val myStatus: TournamentEntryStatus,
    val tableId: Long?,
    val variant: String,
    val playersRemaining: Int,
    val totalEntries: Int,
    val scheduledStartMs: Long?,
    val timezone: String? = null,
    val updatedAtMs: Long,
    val endedAtMs: Long?,
)

fun parseMyTournamentsResponse(rawJson: String): List<MyTournamentItem> {
    val obj = MiniJson.parseObject(rawJson)
    return obj.optObjList("tournaments").map { t ->
        MyTournamentItem(
            tournamentId = t.optLongOrNull("tournament_id") ?: 0L,
            clubId = t.optLongOrNull("club_id") ?: 0L,
            clubName = t.optString("club_name", "Club"),
            clubMembershipStatus = t.optString("club_membership_status", "none"),
            name = t.optString("name", "Tournament"),
            inviteCode = t.optString("invite_code", ""),
            status = TournamentStatus.fromWire(t.optStringOrNull("status")),
            myStatus = TournamentEntryStatus.fromWire(t.optStringOrNull("my_status")),
            tableId = t.optLongOrNull("table_id"),
            variant = t.optString("variant", "Nlh"),
            playersRemaining = t.optIntOrNull("players_remaining") ?: 0,
            totalEntries = t.optIntOrNull("total_entries") ?: 0,
            scheduledStartMs = t.optLongOrNull("scheduled_start_ms"),
            timezone = t.optStringOrNull("timezone")?.takeIf { it.isNotBlank() },
            updatedAtMs = t.optLongOrNull("updated_at_ms") ?: 0L,
            endedAtMs = t.optLongOrNull("ended_at_ms"),
        )
    }
}

fun parseTournamentResultsResponse(rawJson: String): TournamentResultsResponse {
    val obj = MiniJson.parseObject(rawJson)
    return TournamentResultsResponse(
        tournamentId = obj.reqLong("tournament_id"),
        clubId = obj.optLongOrNull("club_id") ?: 0L,
        name = obj.optString("name", "Tournament"),
        status = TournamentStatus.fromWire(obj.optStringOrNull("status")),
        prizePoolChips = obj.optLongOrNull("prize_pool_chips") ?: 0L,
        bountyPoolChips = obj.optLongOrNull("bounty_pool_chips") ?: 0L,
        totalPayoutsChips = obj.optLongOrNull("total_payouts_chips") ?: 0L,
        totalBountiesWonChips = obj.optLongOrNull("total_bounties_won_chips") ?: 0L,
        totalEntries = obj.optIntOrNull("total_entries") ?: 0,
        totalRebuys = obj.optIntOrNull("total_rebuys") ?: 0,
        totalAddons = obj.optIntOrNull("total_addons") ?: 0,
        payouts = obj.optLongList("payouts"),
        rankings = obj.optObjList("rankings").map { r ->
            TournamentRankingRow(
                userId = r.optLongOrNull("user_id") ?: 0L,
                displayName = formatPlayerDisplayName(r.optString("display_name", "Player")),
                status = TournamentEntryStatus.fromWire(r.optStringOrNull("status")),
                finishRank = r.optIntOrNull("finish_rank"),
                payoutChips = r.optLongOrNull("payout_chips") ?: 0L,
                bountiesWonChips = r.optLongOrNull("bounties_won_chips") ?: 0L,
                currentBountyChips = r.optLongOrNull("current_bounty_chips") ?: 0L,
                knockouts = r.optIntOrNull("knockouts") ?: 0,
                entryCount = r.optIntOrNull("entry_count") ?: 1,
                rebuyCount = r.optIntOrNull("rebuy_count") ?: 0,
                addonTaken = r.optBool("addon_taken", false),
                eliminatedBy = r.optLongList("eliminated_by"),
                eliminatedAtMs = r.optLongOrNull("eliminated_at_ms"),
            )
        },
        startedAtMs = obj.optLongOrNull("started_at_ms"),
        endedAtMs = obj.optLongOrNull("ended_at_ms"),
        isDirector = obj.optBool("is_director", false),
        clubPoolChips = if (obj.containsKey("club_pool_chips")) obj.optLongOrNull("club_pool_chips") else null,
        clubPoolEntryBps = if (obj.containsKey("club_pool_entry_bps")) obj.optIntOrNull("club_pool_entry_bps") else null,
        totalBuyinCollected = if (obj.containsKey("total_buyin_collected")) obj.optLongOrNull("total_buyin_collected") else null,
    )
}

fun parseTournamentWsEvent(rawText: String): TournamentWsEnvelope? = runCatching {
    val obj = MiniJson.parseObject(rawText)
    val type = obj.optStringOrNull("type") ?: return@runCatching null
    val tournamentId = obj.optLongOrNull("tournament_id") ?: return@runCatching null
    val p = obj.optObjOrNull("payload") ?: return@runCatching null
    val serverSeq = obj.optLongOrNull("server_seq") ?: 0L
    val serverTimeMs = obj.optLongOrNull("server_time_ms") ?: 0L
    val event: TournamentWsEvent = when (type) {
        "TournamentHudUpdate" -> TournamentWsEvent.HudUpdate(
            status = TournamentStatus.fromWire(p.optStringOrNull("status")),
            currentLevel = p.optIntOrNull("current_level") ?: 1,
            currentLevelIdx = p.optIntOrNull("current_level_idx") ?: 0,
            isBreak = p.optBool("is_break", false),
            smallBlind = p.optLongOrNull("small_blind") ?: 0L,
            bigBlind = p.optLongOrNull("big_blind") ?: 0L,
            ante = p.optLongOrNull("ante") ?: 0L,
            bigBlindAnte = p.optBool("big_blind_ante", true),
            nextSmallBlind = p.optLongOrNull("next_small_blind"),
            nextBigBlind = p.optLongOrNull("next_big_blind"),
            nextAnte = p.optLongOrNull("next_ante"),
            nextBigBlindAnte = if (p.containsKey("next_big_blind_ante") && p["next_big_blind_ante"] != null) {
                p.optBool("next_big_blind_ante", true)
            } else null,
            levelRemainingMs = p.optLongOrNull("level_remaining_ms") ?: 0L,
            playersRemaining = p.optIntOrNull("players_remaining") ?: 0,
            totalEntries = p.optIntOrNull("total_entries") ?: 0,
            activeTables = p.optIntOrNull("active_tables") ?: 0,
            avgStack = p.optLongOrNull("avg_stack") ?: 0L,
            prizePoolChips = p.optLongOrNull("prize_pool_chips") ?: 0L,
            lateRegClosed = p.optBool("late_reg_closed", false),
            handForHand = p.optBool("hand_for_hand", false),
            paidPlaces = p.optIntOrNull("paid_places") ?: 0,
            pendingEntries = p.optIntOrNull("pending_entries"),
        )
        "TournamentTableMoved" -> TournamentWsEvent.TableMoved(
            userId = p.optLongOrNull("user_id") ?: 0L,
            fromTableId = p.optLongOrNull("from_table_id") ?: 0L,
            fromSeat = p.optIntOrNull("from_seat") ?: 0,
            toTableId = p.optLongOrNull("to_table_id") ?: 0L,
            toTableNumber = p.optIntOrNull("to_table_number") ?: 1,
            toSeat = p.optIntOrNull("to_seat") ?: 0,
            stackChips = p.optLongOrNull("stack_chips") ?: 0L,
            isFinalTable = p.optBool("is_final_table", false),
            reason = p.optString("reason", "balance"),
        )
        "TournamentBreakStarted" -> TournamentWsEvent.BreakStarted(
            durationSecs = p.optLongOrNull("duration_secs") ?: 300L,
            remainingMs = p.optLongOrNull("remaining_ms") ?: 300_000L,
            manual = p.optBool("manual", false),
            message = p.optString("message", "Tournament break in progress"),
        )
        "TournamentBreakEnded" -> TournamentWsEvent.BreakEnded(
            currentLevel = p.optIntOrNull("current_level") ?: 1,
            smallBlind = p.optLongOrNull("small_blind") ?: 0L,
            bigBlind = p.optLongOrNull("big_blind") ?: 0L,
            ante = p.optLongOrNull("ante") ?: 0L,
            bigBlindAnte = p.optBool("big_blind_ante", true),
        )
        "TournamentAnnouncement" -> TournamentWsEvent.Announcement(
            message = p.optString("message", ""),
            actorUserId = p.optLongOrNull("actor_user_id") ?: 0L,
        )
        "TournamentEliminated" -> TournamentWsEvent.Eliminated(
            userId = p.optLongOrNull("user_id") ?: 0L,
            displayName = formatPlayerDisplayName(p.optString("display_name", "Player")),
            tableId = p.optLongOrNull("table_id") ?: 0L,
            seat = p.optIntOrNull("seat") ?: 0,
            finishRank = p.optIntOrNull("finish_rank"),
            eliminatedBy = p.optLongList("eliminated_by"),
            bountyLockedChips = p.optLongOrNull("bounty_locked_chips") ?: 0L,
            bountyHeadAddedChips = p.optLongOrNull("bounty_head_added_chips") ?: 0L,
            playersRemaining = p.optIntOrNull("players_remaining") ?: 0,
            canReenter = p.optBool("can_reenter", false),
        )
        "TournamentFinished" -> TournamentWsEvent.Finished(
            winnerUserId = p.optLongOrNull("winner_user_id") ?: 0L,
            winnerDisplayName = formatPlayerDisplayName(p.optString("winner_display_name", "Winner")),
            winnerPayoutChips = p.optLongOrNull("winner_payout_chips") ?: 0L,
            winnerBountiesWonChips = p.optLongOrNull("winner_bounties_won_chips") ?: 0L,
            prizePoolChips = p.optLongOrNull("prize_pool_chips") ?: 0L,
            totalEntries = p.optIntOrNull("total_entries") ?: 0,
        )
        else -> return@runCatching null
    }
    TournamentWsEnvelope(
        serverSeq = serverSeq,
        serverTimeMs = serverTimeMs,
        tournamentId = tournamentId,
        event = event,
    )
}.getOrNull()

// Formatting & Preview Helpers (Compliance-Clean: Play Chips / Virtual Prize Pool / Club Pool)

fun formatTournamentClock(remainingMs: Long): String {
    val totalSecs = ((remainingMs.coerceAtLeast(0L) + 999L) / 1000L)
    val hours = totalSecs / 3600L
    val mins = (totalSecs % 3600L) / 60L
    val secs = totalSecs % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatBlindsSummary(
    smallBlind: Long,
    bigBlind: Long,
    ante: Long = 0L,
    bigBlindAnte: Boolean = true,
): String {
    val base = "${formatCompactNumber(smallBlind)}/${formatCompactNumber(bigBlind)}"
    return when {
        ante <= 0L -> base
        bigBlindAnte -> "$base (BBA ${formatCompactNumber(ante)})"
        else -> "$base (ante ${formatCompactNumber(ante)})"
    }
}

fun formatCompactNumber(value: Long): String {
    val abs = kotlin.math.abs(value)
    return when {
        abs >= 1_000_000L -> {
            val s = String.format(Locale.US, "%.2f", value / 1_000_000.0).trimEnd('0').trimEnd('.')
            "${s}M"
        }
        abs >= 100_000L -> "${value / 1_000L}K"
        abs >= 10_000L && value % 1_000L == 0L -> "${value / 1_000L}K"
        else -> String.format(Locale.US, "%,d", value)
    }
}

fun formatStackInBigBlinds(stack: Long, bigBlind: Long): String {
    if (bigBlind <= 0L) return "—"
    val bbs = stack.toDouble() / bigBlind.toDouble()
    return if (bbs >= 10.0) {
        String.format(Locale.US, "%.0f BB", bbs)
    } else {
        String.format(Locale.US, "%.1f BB", bbs)
    }
}

fun formatTournamentVariantLabel(variant: String): String = when (variant.trim().uppercase(Locale.US)) {
    "PLO5" -> "PLO5"
    "PLO4" -> "PLO4"
    "ROE" -> "ROE"
    else -> "NLH"
}

fun formatTournamentFormatBadges(
    startMode: TournamentStartMode,
    entryMode: TournamentEntryMode,
    bountyMode: BountyMode,
    maxPlayers: Int,
    tableSize: Int,
): List<String> = buildList {
    add(if (startMode == TournamentStartMode.SNG && maxPlayers <= tableSize) "SNG" else "MTT")
    when (entryMode) {
        TournamentEntryMode.REENTRY -> add("Re-entry")
        TournamentEntryMode.REBUY_ADDON -> add("Rebuy")
        TournamentEntryMode.FREEZEOUT -> Unit
    }
    when (bountyMode) {
        BountyMode.FIXED -> add("KO")
        BountyMode.PROGRESSIVE -> add("PKO")
        BountyMode.NONE -> Unit
    }
}

fun formatTournamentResultsShareText(
    results: TournamentResultsResponse,
    shareUrl: String? = null,
    includeClubPool: Boolean = false,
): String = buildString {
    val fmt = { n: Long -> String.format(Locale.US, "%,d", n) }
    appendLine("🏆 ${results.name} — Final Results")
    val meta = buildList {
        add("${results.totalEntries} ${if (results.totalEntries == 1) "entry" else "entries"}")
        if (results.totalRebuys > 0) add("${results.totalRebuys} rebuy${if (results.totalRebuys == 1) "" else "s"}")
        if (results.totalAddons > 0) add("${results.totalAddons} add-on${if (results.totalAddons == 1) "" else "s"}")
        add("Virtual Prize Pool ${fmt(results.prizePoolChips)}")
        if (results.bountyPoolChips > 0L) add("Bounty Pool ${fmt(results.bountyPoolChips)}")
        if (includeClubPool && results.isDirector) {
            val pool = results.clubPoolChips ?: 0L
            if (pool > 0L) add("Club Pool ${fmt(pool)}")
        }
    }
    appendLine(meta.joinToString(" • "))
    appendLine()
    val sorted = results.rankings.sortedWith(
        compareBy<TournamentRankingRow> { it.finishRank ?: Int.MAX_VALUE }
            .thenByDescending { it.payoutChips + it.bountiesWonChips },
    )
    sorted.forEach { row ->
        val rank = row.finishRank?.let { "#$it" } ?: "—"
        val medal = when (row.finishRank) {
            1 -> "🥇"
            2 -> "🥈"
            3 -> "🥉"
            else -> "•"
        }
        val prizeParts = buildList {
            if (row.payoutChips > 0L) add("${fmt(row.payoutChips)} chips")
            if (row.bountiesWonChips > 0L) add("${fmt(row.bountiesWonChips)} bounty (${row.knockouts} KO)")
        }
        val suffix = if (prizeParts.isNotEmpty()) " — ${prizeParts.joinToString(" + ")}" else ""
        appendLine("$medal $rank ${row.displayName}$suffix")
    }
    appendLine()
    val link = shareUrl?.trim()?.takeIf { it.isNotEmpty() } ?: "https://acekicker.app"
    appendLine("Play on Ace Kicker: $link")
    append("Virtual Play Chips • No Cash Value")
}

fun formatTournamentResultsCsv(results: TournamentResultsResponse): String = buildString {
    appendLine("Rank,Player,Status,Chip Prize,Bounties Won,Knockouts,Entries,Rebuys,Add-on")
    results.rankings
        .sortedWith(compareBy<TournamentRankingRow> { it.finishRank ?: Int.MAX_VALUE }.thenBy { it.displayName.lowercase(Locale.US) })
        .forEach { r ->
            appendLine(
                "${r.finishRank ?: ""},${escapeCsvCell(r.displayName)},${escapeCsvCell(r.status.label)},${r.payoutChips},${r.bountiesWonChips},${r.knockouts},${r.entryCount},${r.rebuyCount},${if (r.addonTaken) "Yes" else "No"}",
            )
        }
    if (results.isDirector) {
        val poolChips = results.clubPoolChips ?: 0L
        if (poolChips > 0L) {
            appendLine(",Club Pool,Summary,$poolChips,0,0,0,0,No")
        }
    }
}

fun generatePreviewBlindLevels(
    speed: BlindSpeed,
    startingStack: Long,
    bigBlindAnte: Boolean = true,
): List<BlindLevel> {
    val dur = speed.defaultDurationSecs
    val baseBb = (startingStack / 200L).coerceAtLeast(20L)
    val multipliers = listOf(1, 2, 3, 4, 5, 6, 8, 10, 12, 16, 20, 25, 30, 40, 50)
    fun roundNice(raw: Long): Long = when {
        raw >= 10_000L -> ((raw + 2500L) / 5000L) * 5000L
        raw >= 1_000L -> ((raw + 250L) / 500L) * 500L
        raw >= 200L -> ((raw + 50L) / 100L) * 100L
        raw >= 50L -> ((raw + 10L) / 25L) * 25L
        else -> ((raw + 5L) / 10L) * 10L
    }.coerceAtLeast(10L)

    val out = mutableListOf<BlindLevel>()
    var levelNum = 1
    multipliers.forEachIndexed { idx, mult ->
        val bb = roundNice(baseBb * mult)
        val sb = (bb / 2L).coerceAtLeast(5L)
        val ante = if (idx >= 2) {
            if (bigBlindAnte) bb else roundNice(bb / 8L)
        } else 0L
        out += BlindLevel(
            level = levelNum++,
            smallBlind = sb,
            bigBlind = bb,
            ante = ante,
            bigBlindAnte = bigBlindAnte,
            durationSecs = dur,
            isBreak = false,
        )
        if ((idx + 1) % 4 == 0 && idx < multipliers.lastIndex) {
            out += BlindLevel(
                level = 0,
                smallBlind = 0L,
                bigBlind = 0L,
                ante = 0L,
                bigBlindAnte = false,
                durationSecs = 300L,
                isBreak = true,
            )
        }
    }
    return out
}

fun computePayoutPreviewChips(
    prizePool: Long,
    expectedPlayers: Int,
    scheme: PayoutScheme,
): List<Pair<Int, Long>> {
    if (prizePool <= 0L || expectedPlayers <= 0) return emptyList()
    val weights: List<Int> = when (scheme) {
        PayoutScheme.WinnerTakeAll -> listOf(10000)
        PayoutScheme.Top2 -> if (expectedPlayers <= 1) listOf(10000) else listOf(6500, 3500)
        PayoutScheme.Top3 -> when {
            expectedPlayers <= 1 -> listOf(10000)
            expectedPlayers == 2 -> listOf(6500, 3500)
            else -> listOf(5000, 3000, 2000)
        }
        PayoutScheme.Top15Pct -> defaultPctWeights(((expectedPlayers * 15 + 99) / 100).coerceIn(1, expectedPlayers))
        PayoutScheme.Top20Pct -> defaultPctWeights(((expectedPlayers * 20 + 99) / 100).coerceIn(1, expectedPlayers))
        is PayoutScheme.Custom -> scheme.weightsBps.take(expectedPlayers).filter { it > 0 }.ifEmpty { listOf(10000) }
    }
    val totalWeight = weights.sum().toLong().coerceAtLeast(1L)
    val amounts = weights.map { (prizePool * it.toLong()) / totalWeight }.toMutableList()
    val remainder = prizePool - amounts.sum()
    if (amounts.isNotEmpty()) amounts[0] += remainder
    return amounts.mapIndexed { idx, chips -> (idx + 1) to chips }
}

private fun defaultPctWeights(places: Int): List<Int> = when (places) {
    1 -> listOf(10000)
    2 -> listOf(6500, 3500)
    3 -> listOf(5000, 3000, 2000)
    4 -> listOf(4500, 2700, 1700, 1100)
    5 -> listOf(4000, 2500, 1500, 1100, 900)
    else -> {
        val raw = (0 until places).map { i -> kotlin.math.max(100, 10000 / (i + 2)) }
        val sum = raw.sum().coerceAtLeast(1)
        val scaled = raw.map { (it * 10000) / sum }.toMutableList()
        scaled[0] += 10000 - scaled.sum()
        scaled
    }
}

// ---------------------------------------------------------------------------
// Stage 2A: Table Intel & Smart HUD (Play Chips • No Cash Value)
// ---------------------------------------------------------------------------

data class CreditPassOption(
    val passKind: String,
    val costCenti: Long,
    val durationSecs: Long,
)

data class StatsEntitlement(
    val isPro: Boolean = false,
    val tier: String = "free",
    val source: String = "free",
    val expiresAtSecs: Long? = null,
    val trialAvailable: Boolean = false,
    val trialUsed: Boolean = false,
    val trialActive: Boolean = false,
    val trialStartedAtSecs: Long? = null,
    val passExpiresAtSecs: Long? = null,
    val subProvider: String? = null,
    val subStatus: String? = null,
    val subExpiresAtSecs: Long? = null,
    val creditPasses: List<CreditPassOption> = emptyList(),
    val proMonthlySku: String = "",
    val proAnnualSku: String = "",
    val complianceNotice: String = STATS_DEFAULT_COMPLIANCE_NOTICE,
)

data class TrialActivationResponse(
    val activated: Boolean,
    val entitlement: StatsEntitlement,
)

data class RedeemStatsPassResponse(
    val passKind: String,
    val chargedCenti: Long,
    val balanceAfterCenti: Long,
    val idempotentReplay: Boolean,
    val entitlement: StatsEntitlement,
)

data class ArchetypeInfo(
    val key: String,
    val label: String,
    val summary: String,
)

data class PlayerNote(
    val colorTag: String = "none",
    val noteText: String? = null,
    val updatedAtMs: Long = 0L,
)

data class UpsertNoteResponse(
    val ownerUserId: Long,
    val targetUserId: Long,
    val colorTag: String,
    val noteText: String? = null,
    val updatedAtMs: Long = 0L,
    val isPro: Boolean = false,
)

data class BasicStats(
    val vpip: Double = 0.0,
    val pfr: Double = 0.0,
    val wtsd: Double? = null,
    val wsd: Double? = null,
    val wwsf: Double? = null,
    val bbPer100: Double = 0.0,
    val af: Double? = null,
    val afq: Double? = null,
)

data class AdvancedStats(
    val threebetPct: Double? = null,
    val foldTo3betPct: Double? = null,
    val fourbetPct: Double? = null,
    val limpPct: Double? = null,
    val limpFoldPct: Double? = null,
    val atsPct: Double? = null,
    val foldBbVsStealPct: Double? = null,
    val squeezePct: Double? = null,
    val straddlePct: Double = 0.0,
    val sawFlopPct: Double = 0.0,
    val cbetFlopPct: Double? = null,
    val foldCbetFlopPct: Double? = null,
    val xrFlopPct: Double? = null,
    val turnBarrelPct: Double? = null,
    val foldTurnBarrelPct: Double? = null,
    val riverBetPct: Double? = null,
    val foldRiverBetPct: Double? = null,
    val donkFlopPct: Double? = null,
    val riverBluffPct: Double? = null,
    val ritAcceptPct: Double? = null,
)

data class PositionStatRow(
    val position: String,
    val handsDealt: Long,
    val vpip: Double,
    val pfr: Double,
    val threebetPct: Double? = null,
    val atsPct: Double? = null,
    val bbPer100: Double = 0.0,
)

data class StackStatRow(
    val stackBucket: String,
    val handsDealt: Long,
    val vpip: Double,
    val pfr: Double,
    val threebetPct: Double? = null,
    val bbPer100: Double = 0.0,
)

data class BetSizingStats(
    val smallCnt: Long = 0L,
    val medCnt: Long = 0L,
    val largeCnt: Long = 0L,
    val overbetCnt: Long = 0L,
    val smallPct: Double? = null,
    val medPct: Double? = null,
    val largePct: Double? = null,
    val overbetPct: Double? = null,
)

data class ProfitSplitStats(
    val totalBbWonX100: Long = 0L,
    val showdownBbWonX100: Long = 0L,
    val nonShowdownBbWonX100: Long = 0L,
    val bbPer100: Double = 0.0,
    val showdownBbPer100: Double = 0.0,
    val nonShowdownBbPer100: Double = 0.0,
)

data class H2hStats(
    val handsTogether: Long = 0L,
    val heroNetChips: Long = 0L,
    val heroNetBbPer100: Double = 0.0,
    val biggestPotWon: Long = 0L,
    val biggestPotLost: Long = 0L,
    val hero3betVsPct: Double? = null,
    val heroCbetWinPct: Double? = null,
    val villainRiverBluffPct: Double? = null,
)

data class ExploitTip(
    val title: String,
    val body: String,
    val severity: String = "info",
    val tone: String = "info",
)

data class HeroLeak(
    val title: String,
    val body: String,
    val estimatedImpact: String = "",
)

data class ShowdownSample(
    val handId: Long,
    val tableId: Long,
    val clubId: Long? = null,
    val userId: Long,
    val variant: String,
    val holeCards: List<String> = emptyList(),
    val boardCards: List<String> = emptyList(),
    val handCategory: String = "",
    val netDelta: Long = 0L,
    val potSize: Long = 0L,
    val timestampMs: Long = 0L,
)

data class TournamentCareerStats(
    val tournamentsPlayed: Long = 0L,
    val itmCount: Long = 0L,
    val itmPct: Double? = null,
    val wins: Long = 0L,
    val totalPayoutChips: Long = 0L,
    val totalKnockouts: Long = 0L,
    val bountiesWonChips: Long = 0L,
    val avgFinishRank: Double? = null,
    val totalEntries: Long = 0L,
    val totalRebuys: Long = 0L,
    val totalAddons: Long = 0L,
)

data class MyStatsResponse(
    val userId: Long,
    val scopeKind: String = "global_self",
    val clubId: Long? = null,
    val variant: String = "all",
    val format: String = "all",
    val isPro: Boolean = false,
    val proLocked: Boolean = true,
    val handsDealt: Long = 0L,
    val sampleConfidence: String = "low",
    val basics: BasicStats = BasicStats(),
    val archetype: ArchetypeInfo = ArchetypeInfo("unknown", "Unknown", "Play more hands to classify style."),
    val tournamentCareer: TournamentCareerStats = TournamentCareerStats(),
    val advanced: AdvancedStats? = null,
    val byPosition: List<PositionStatRow> = emptyList(),
    val byStack: List<StackStatRow> = emptyList(),
    val sizing: BetSizingStats? = null,
    val profitSplit: ProfitSplitStats? = null,
    val leaks: List<HeroLeak> = emptyList(),
    val showdowns: List<ShowdownSample> = emptyList(),
    val complianceNotice: String = STATS_DEFAULT_COMPLIANCE_NOTICE,
)

data class TableHudPlayer(
    val seat: Int,
    val userId: Long,
    val displayName: String,
    val isSelf: Boolean = false,
    val statsSuppressed: Boolean = false,
    val proLocked: Boolean? = null,
    val note: PlayerNote? = null,
    val handsDealt: Long? = null,
    val sampleConfidence: String? = null,
    val vpip: Double? = null,
    val pfr: Double? = null,
    val archetype: ArchetypeInfo? = null,
    val af: Double? = null,
    val threebetPct: Double? = null,
    val cbetFlopPct: Double? = null,
    val foldCbetFlopPct: Double? = null,
    val foldBbVsStealPct: Double? = null,
    val riverBluffPct: Double? = null,
    val wtsd: Double? = null,
    val wsd: Double? = null,
)

data class TableHudResponse(
    val tableId: Long,
    val clubId: Long? = null,
    val variant: String = "Nlh",
    val format: String = "cash",
    val clubHudEnabled: Boolean = false,
    val hudAllowed: Boolean = false,
    val isPro: Boolean = false,
    val players: List<TableHudPlayer> = emptyList(),
    val complianceNotice: String = STATS_DEFAULT_COMPLIANCE_NOTICE,
)

data class OpponentIntelResponse(
    val targetUserId: Long,
    val clubId: Long? = null,
    val variant: String = "all",
    val isSelf: Boolean = false,
    val hudAllowed: Boolean = true,
    val statsSuppressed: Boolean = false,
    val isPro: Boolean = false,
    val proLocked: Boolean = true,
    val note: PlayerNote? = null,
    val handsDealt: Long? = null,
    val sampleConfidence: String? = null,
    val basics: BasicStats? = null,
    val archetype: ArchetypeInfo? = null,
    val advanced: AdvancedStats? = null,
    val byPosition: List<PositionStatRow> = emptyList(),
    val byStack: List<StackStatRow> = emptyList(),
    val sizing: BetSizingStats? = null,
    val profitSplit: ProfitSplitStats? = null,
    val h2h: H2hStats? = null,
    val exploitTips: List<ExploitTip> = emptyList(),
    val showdowns: List<ShowdownSample> = emptyList(),
    val complianceNotice: String = STATS_DEFAULT_COMPLIANCE_NOTICE,
)

const val STATS_DEFAULT_COMPLIANCE_NOTICE: String =
    "Play Chips analytics only — No Cash Value. Virtual Chip Win Rate and BB/100 reflect historical play only."

val FREE_PLAYER_NOTE_TAGS: List<String> = listOf("none", "red", "green", "blue")
val PRO_PLAYER_NOTE_TAGS: List<String> = listOf("none", "red", "green", "yellow", "blue", "purple")

internal fun parseStatsEntitlement(obj: Map<String, Any?>): StatsEntitlement {
    val passes = obj.optObjList("credit_passes").mapNotNull { p ->
        val kind = p.optStringOrNull("pass_kind")?.trim().orEmpty()
        if (kind.isEmpty()) return@mapNotNull null
        CreditPassOption(
            passKind = kind,
            costCenti = p.optLongOrNull("cost_centi") ?: 0L,
            durationSecs = p.optLongOrNull("duration_secs") ?: 0L,
        )
    }
    return StatsEntitlement(
        isPro = obj.optBool("is_pro", false),
        tier = obj.optString("tier", "free"),
        source = obj.optString("source", "free"),
        expiresAtSecs = obj.optLongOrNull("expires_at_secs"),
        trialAvailable = obj.optBool("trial_available", false),
        trialUsed = obj.optBool("trial_used", false),
        trialActive = obj.optBool("trial_active", false),
        trialStartedAtSecs = obj.optLongOrNull("trial_started_at_secs"),
        passExpiresAtSecs = obj.optLongOrNull("pass_expires_at_secs"),
        subProvider = obj.optStringOrNull("sub_provider"),
        subStatus = obj.optStringOrNull("sub_status"),
        subExpiresAtSecs = obj.optLongOrNull("sub_expires_at_secs"),
        creditPasses = passes,
        proMonthlySku = obj.optString("pro_monthly_sku", ""),
        proAnnualSku = obj.optString("pro_annual_sku", ""),
        complianceNotice = obj.optString("compliance_notice", STATS_DEFAULT_COMPLIANCE_NOTICE),
    )
}

internal fun parseTrialActivationResponse(obj: Map<String, Any?>): TrialActivationResponse =
    TrialActivationResponse(
        activated = obj.optBool("activated", false),
        entitlement = parseStatsEntitlement(obj),
    )

internal fun parseRedeemStatsPassResponse(obj: Map<String, Any?>): RedeemStatsPassResponse =
    RedeemStatsPassResponse(
        passKind = obj.optString("pass_kind", ""),
        chargedCenti = obj.optLongOrNull("charged_centi") ?: 0L,
        balanceAfterCenti = obj.optLongOrNull("balance_after_centi") ?: 0L,
        idempotentReplay = obj.optBool("idempotent_replay", false),
        entitlement = obj.optObjOrNull("entitlement")?.let(::parseStatsEntitlement) ?: StatsEntitlement(),
    )

private fun parseArchetypeInfo(obj: Map<String, Any?>): ArchetypeInfo = ArchetypeInfo(
    key = obj.optString("key", "unknown"),
    label = obj.optString("label", "Unknown"),
    summary = obj.optString("summary", ""),
)

private fun parsePlayerNote(obj: Map<String, Any?>): PlayerNote = PlayerNote(
    colorTag = obj.optString("color_tag", "none").lowercase(Locale.US),
    noteText = obj.optStringOrNull("note_text"),
    updatedAtMs = obj.optLongOrNull("updated_at_ms") ?: 0L,
)

internal fun parseUpsertNoteResponse(obj: Map<String, Any?>): UpsertNoteResponse = UpsertNoteResponse(
    ownerUserId = obj.optLongOrNull("owner_user_id") ?: 0L,
    targetUserId = obj.optLongOrNull("target_user_id") ?: 0L,
    colorTag = obj.optString("color_tag", "none").lowercase(Locale.US),
    noteText = obj.optStringOrNull("note_text"),
    updatedAtMs = obj.optLongOrNull("updated_at_ms") ?: 0L,
    isPro = obj.optBool("is_pro", false),
)

private fun parseBasicStats(obj: Map<String, Any?>): BasicStats = BasicStats(
    vpip = obj.optDoubleOrNull("vpip") ?: 0.0,
    pfr = obj.optDoubleOrNull("pfr") ?: 0.0,
    wtsd = obj.optDoubleOrNull("wtsd"),
    wsd = obj.optDoubleOrNull("wsd"),
    wwsf = obj.optDoubleOrNull("wwsf"),
    bbPer100 = obj.optDoubleOrNull("bb_per_100") ?: 0.0,
    af = obj.optDoubleOrNull("af"),
    afq = obj.optDoubleOrNull("afq"),
)

private fun parseAdvancedStats(obj: Map<String, Any?>): AdvancedStats = AdvancedStats(
    threebetPct = obj.optDoubleOrNull("threebet_pct"),
    foldTo3betPct = obj.optDoubleOrNull("fold_to_3bet_pct"),
    fourbetPct = obj.optDoubleOrNull("fourbet_pct"),
    limpPct = obj.optDoubleOrNull("limp_pct"),
    limpFoldPct = obj.optDoubleOrNull("limp_fold_pct"),
    atsPct = obj.optDoubleOrNull("ats_pct"),
    foldBbVsStealPct = obj.optDoubleOrNull("fold_bb_vs_steal_pct"),
    squeezePct = obj.optDoubleOrNull("squeeze_pct"),
    straddlePct = obj.optDoubleOrNull("straddle_pct") ?: 0.0,
    sawFlopPct = obj.optDoubleOrNull("saw_flop_pct") ?: 0.0,
    cbetFlopPct = obj.optDoubleOrNull("cbet_flop_pct"),
    foldCbetFlopPct = obj.optDoubleOrNull("fold_cbet_flop_pct"),
    xrFlopPct = obj.optDoubleOrNull("xr_flop_pct"),
    turnBarrelPct = obj.optDoubleOrNull("turn_barrel_pct"),
    foldTurnBarrelPct = obj.optDoubleOrNull("fold_turn_barrel_pct"),
    riverBetPct = obj.optDoubleOrNull("river_bet_pct"),
    foldRiverBetPct = obj.optDoubleOrNull("fold_river_bet_pct"),
    donkFlopPct = obj.optDoubleOrNull("donk_flop_pct"),
    riverBluffPct = obj.optDoubleOrNull("river_bluff_pct"),
    ritAcceptPct = obj.optDoubleOrNull("rit_accept_pct"),
)

private fun parsePositionRows(root: Map<String, Any?>): List<PositionStatRow> =
    root.optObjList("by_position").map { r ->
        PositionStatRow(
            position = r.optString("position", ""),
            handsDealt = r.optLongOrNull("hands_dealt") ?: 0L,
            vpip = r.optDoubleOrNull("vpip") ?: 0.0,
            pfr = r.optDoubleOrNull("pfr") ?: 0.0,
            threebetPct = r.optDoubleOrNull("threebet_pct"),
            atsPct = r.optDoubleOrNull("ats_pct"),
            bbPer100 = r.optDoubleOrNull("bb_per_100") ?: 0.0,
        )
    }

private fun parseStackRows(root: Map<String, Any?>): List<StackStatRow> =
    root.optObjList("by_stack").map { r ->
        StackStatRow(
            stackBucket = r.optString("stack_bucket", ""),
            handsDealt = r.optLongOrNull("hands_dealt") ?: 0L,
            vpip = r.optDoubleOrNull("vpip") ?: 0.0,
            pfr = r.optDoubleOrNull("pfr") ?: 0.0,
            threebetPct = r.optDoubleOrNull("threebet_pct"),
            bbPer100 = r.optDoubleOrNull("bb_per_100") ?: 0.0,
        )
    }

private fun parseBetSizing(obj: Map<String, Any?>): BetSizingStats = BetSizingStats(
    smallCnt = obj.optLongOrNull("small_cnt") ?: 0L,
    medCnt = obj.optLongOrNull("med_cnt") ?: 0L,
    largeCnt = obj.optLongOrNull("large_cnt") ?: 0L,
    overbetCnt = obj.optLongOrNull("overbet_cnt") ?: 0L,
    smallPct = obj.optDoubleOrNull("small_pct"),
    medPct = obj.optDoubleOrNull("med_pct"),
    largePct = obj.optDoubleOrNull("large_pct"),
    overbetPct = obj.optDoubleOrNull("overbet_pct"),
)

private fun parseProfitSplit(obj: Map<String, Any?>): ProfitSplitStats = ProfitSplitStats(
    totalBbWonX100 = obj.optLongOrNull("total_bb_won_x100") ?: 0L,
    showdownBbWonX100 = obj.optLongOrNull("showdown_bb_won_x100") ?: 0L,
    nonShowdownBbWonX100 = obj.optLongOrNull("non_showdown_bb_won_x100") ?: 0L,
    bbPer100 = obj.optDoubleOrNull("bb_per_100") ?: 0.0,
    showdownBbPer100 = obj.optDoubleOrNull("showdown_bb_per_100") ?: 0.0,
    nonShowdownBbPer100 = obj.optDoubleOrNull("non_showdown_bb_per_100") ?: 0.0,
)

private fun parseH2hStats(obj: Map<String, Any?>): H2hStats = H2hStats(
    handsTogether = obj.optLongOrNull("hands_together") ?: 0L,
    heroNetChips = obj.optLongOrNull("hero_net_chips") ?: 0L,
    heroNetBbPer100 = obj.optDoubleOrNull("hero_net_bb_per_100") ?: 0.0,
    biggestPotWon = obj.optLongOrNull("biggest_pot_won") ?: 0L,
    biggestPotLost = obj.optLongOrNull("biggest_pot_lost") ?: 0L,
    hero3betVsPct = obj.optDoubleOrNull("hero_3bet_vs_pct"),
    heroCbetWinPct = obj.optDoubleOrNull("hero_cbet_win_pct"),
    villainRiverBluffPct = obj.optDoubleOrNull("villain_river_bluff_pct"),
)

private fun parseShowdowns(root: Map<String, Any?>): List<ShowdownSample> =
    root.optObjList("showdowns").map { s ->
        ShowdownSample(
            handId = s.optLongOrNull("hand_id") ?: 0L,
            tableId = s.optLongOrNull("table_id") ?: 0L,
            clubId = s.optLongOrNull("club_id"),
            userId = s.optLongOrNull("user_id") ?: 0L,
            variant = s.optString("variant", "Nlh"),
            holeCards = s.optStringList("hole_cards"),
            boardCards = s.optStringList("board_cards"),
            handCategory = s.optString("hand_category", ""),
            netDelta = s.optLongOrNull("net_delta") ?: 0L,
            potSize = s.optLongOrNull("pot_size") ?: 0L,
            timestampMs = s.optLongOrNull("timestamp_ms") ?: 0L,
        )
    }

private fun parseTournamentCareer(obj: Map<String, Any?>): TournamentCareerStats = TournamentCareerStats(
    tournamentsPlayed = obj.optLongOrNull("tournaments_played") ?: 0L,
    itmCount = obj.optLongOrNull("itm_count") ?: 0L,
    itmPct = obj.optDoubleOrNull("itm_pct"),
    wins = obj.optLongOrNull("wins") ?: 0L,
    totalPayoutChips = obj.optLongOrNull("total_payout_chips") ?: 0L,
    totalKnockouts = obj.optLongOrNull("total_knockouts") ?: 0L,
    bountiesWonChips = obj.optLongOrNull("bounties_won_chips") ?: 0L,
    avgFinishRank = obj.optDoubleOrNull("avg_finish_rank"),
    totalEntries = obj.optLongOrNull("total_entries") ?: 0L,
    totalRebuys = obj.optLongOrNull("total_rebuys") ?: 0L,
    totalAddons = obj.optLongOrNull("total_addons") ?: 0L,
)

internal fun parseMyStatsResponse(obj: Map<String, Any?>): MyStatsResponse = MyStatsResponse(
    userId = obj.optLongOrNull("user_id") ?: 0L,
    scopeKind = obj.optString("scope_kind", "global_self"),
    clubId = obj.optLongOrNull("club_id"),
    variant = obj.optString("variant", "all"),
    format = obj.optString("format", "all"),
    isPro = obj.optBool("is_pro", false),
    proLocked = obj.optBool("pro_locked", true),
    handsDealt = obj.optLongOrNull("hands_dealt") ?: 0L,
    sampleConfidence = obj.optString("sample_confidence", "low"),
    basics = obj.optObjOrNull("basics")?.let(::parseBasicStats) ?: BasicStats(),
    archetype = obj.optObjOrNull("archetype")?.let(::parseArchetypeInfo)
        ?: ArchetypeInfo("unknown", "Unknown", "Play more hands to classify style."),
    tournamentCareer = obj.optObjOrNull("tournament_career")?.let(::parseTournamentCareer)
        ?: TournamentCareerStats(),
    advanced = obj.optObjOrNull("advanced")?.let(::parseAdvancedStats),
    byPosition = parsePositionRows(obj),
    byStack = parseStackRows(obj),
    sizing = obj.optObjOrNull("sizing")?.let(::parseBetSizing),
    profitSplit = obj.optObjOrNull("profit_split")?.let(::parseProfitSplit),
    leaks = obj.optObjList("leaks").map { l ->
        HeroLeak(
            title = l.optString("title", ""),
            body = l.optString("body", ""),
            estimatedImpact = l.optString("estimated_impact", ""),
        )
    },
    showdowns = parseShowdowns(obj),
    complianceNotice = obj.optString("compliance_notice", STATS_DEFAULT_COMPLIANCE_NOTICE),
)

internal fun parseTableHudResponse(obj: Map<String, Any?>): TableHudResponse {
    val players = obj.optObjList("players").map { p ->
        TableHudPlayer(
            seat = p.optIntOrNull("seat") ?: 0,
            userId = p.optLongOrNull("user_id") ?: 0L,
            displayName = formatPlayerDisplayName(p.optString("display_name", "Player")),
            isSelf = p.optBool("is_self", false),
            statsSuppressed = p.optBool("stats_suppressed", false),
            proLocked = p["pro_locked"] as? Boolean,
            note = p.optObjOrNull("note")?.let(::parsePlayerNote),
            handsDealt = p.optLongOrNull("hands_dealt"),
            sampleConfidence = p.optStringOrNull("sample_confidence"),
            vpip = p.optDoubleOrNull("vpip"),
            pfr = p.optDoubleOrNull("pfr"),
            archetype = p.optObjOrNull("archetype")?.let(::parseArchetypeInfo),
            af = p.optDoubleOrNull("af"),
            threebetPct = p.optDoubleOrNull("threebet_pct"),
            cbetFlopPct = p.optDoubleOrNull("cbet_flop_pct"),
            foldCbetFlopPct = p.optDoubleOrNull("fold_cbet_flop_pct"),
            foldBbVsStealPct = p.optDoubleOrNull("fold_bb_vs_steal_pct"),
            riverBluffPct = p.optDoubleOrNull("river_bluff_pct"),
            wtsd = p.optDoubleOrNull("wtsd"),
            wsd = p.optDoubleOrNull("wsd"),
        )
    }
    return TableHudResponse(
        tableId = obj.optLongOrNull("table_id") ?: 0L,
        clubId = obj.optLongOrNull("club_id"),
        variant = obj.optString("variant", "Nlh"),
        format = obj.optString("format", "cash"),
        clubHudEnabled = obj.optBool("club_hud_enabled", false),
        hudAllowed = obj.optBool("hud_allowed", false),
        isPro = obj.optBool("is_pro", false),
        players = players,
        complianceNotice = obj.optString("compliance_notice", STATS_DEFAULT_COMPLIANCE_NOTICE),
    )
}

internal fun parseOpponentIntelResponse(obj: Map<String, Any?>): OpponentIntelResponse =
    OpponentIntelResponse(
        targetUserId = obj.optLongOrNull("target_user_id") ?: 0L,
        clubId = obj.optLongOrNull("club_id"),
        variant = obj.optString("variant", "all"),
        isSelf = obj.optBool("is_self", false),
        hudAllowed = obj.optBool("hud_allowed", true),
        statsSuppressed = obj.optBool("stats_suppressed", false),
        isPro = obj.optBool("is_pro", false),
        proLocked = obj.optBool("pro_locked", true),
        note = obj.optObjOrNull("note")?.let(::parsePlayerNote),
        handsDealt = obj.optLongOrNull("hands_dealt"),
        sampleConfidence = obj.optStringOrNull("sample_confidence"),
        basics = obj.optObjOrNull("basics")?.let(::parseBasicStats),
        archetype = obj.optObjOrNull("archetype")?.let(::parseArchetypeInfo),
        advanced = obj.optObjOrNull("advanced")?.let(::parseAdvancedStats),
        byPosition = parsePositionRows(obj),
        byStack = parseStackRows(obj),
        sizing = obj.optObjOrNull("sizing")?.let(::parseBetSizing),
        profitSplit = obj.optObjOrNull("profit_split")?.let(::parseProfitSplit),
        h2h = obj.optObjOrNull("h2h")?.let(::parseH2hStats),
        exploitTips = obj.optObjList("exploit_tips").map { t ->
            ExploitTip(
                title = t.optString("title", ""),
                body = t.optString("body", ""),
                severity = t.optString("severity", "info"),
                tone = t.optString("tone", "info"),
            )
        },
        showdowns = parseShowdowns(obj),
        complianceNotice = obj.optString("compliance_notice", STATS_DEFAULT_COMPLIANCE_NOTICE),
    )

/** Parses canonical card string like `"As"`, `"Th"`, `"2c"` into a [PokerCard], or null if invalid. */
fun parseStatsCardCode(code: String): PokerCard? {
    val clean = code.trim()
    if (clean.length < 2) return null
    val suitChar = clean.last().lowercaseChar()
    val suit = when (suitChar) {
        'c' -> 0
        'd' -> 1
        'h' -> 2
        's' -> 3
        else -> return null
    }
    val rankPart = clean.dropLast(1).uppercase(Locale.US)
    val rank = when (rankPart) {
        "2" -> 0
        "3" -> 1
        "4" -> 2
        "5" -> 3
        "6" -> 4
        "7" -> 5
        "8" -> 6
        "9" -> 7
        "T", "10" -> 8
        "J" -> 9
        "Q" -> 10
        "K" -> 11
        "A" -> 12
        else -> return null
    }
    return PokerCard(suit * 13 + rank)
}

fun formatStatsPct(value: Double?, decimals: Int = 0): String {
    if (value == null || !value.isFinite()) return "—"
    return if (decimals <= 0) {
        String.format(Locale.US, "%.0f%%", value)
    } else {
        String.format(Locale.US, "%.${decimals}f%%", value)
    }
}

fun formatBbPer100(value: Double?): String {
    if (value == null || !value.isFinite()) return "—"
    val sign = if (value > 0.05) "+" else ""
    return String.format(Locale.US, "%s%.1f", sign, value)
}

fun formatAggressionFactor(value: Double?): String {
    if (value == null || !value.isFinite()) return "—"
    return String.format(Locale.US, "%.1f", value)
}

fun formatStackBucketLabel(bucket: String): String = when (bucket.lowercase(Locale.US)) {
    "lt15" -> "<15 BB"
    "b15_30" -> "15–30 BB"
    "b30_60" -> "30–60 BB"
    "b60_100" -> "60–100 BB"
    "gt100" -> "100+ BB"
    else -> bucket.uppercase(Locale.US)
}

fun formatPositionLabel(pos: String): String = pos.uppercase(Locale.US)

fun formatSampleConfidenceLabel(confidence: String?): String = when (confidence?.lowercase(Locale.US)) {
    "reliable" -> "Reliable"
    "developing" -> "Developing"
    else -> "Low Sample"
}

fun formatPassDurationLabel(passKind: String): String = when (passKind.lowercase(Locale.US)) {
    "24h" -> "24-Hour Pass"
    "7d" -> "7-Day Pass"
    "30d" -> "30-Day Pass"
    else -> "$passKind Pass"
}

fun formatStatsTierLabel(tier: String): String = when (tier.lowercase(Locale.US)) {
    "trial" -> "Pro Trial"
    "credit_pass" -> "Credit Pass"
    "apple_sub" -> "App Store Pro"
    "google_sub" -> "Google Play Pro"
    else -> "Free"
}

// ---------------------------------------------------------------------------
// UX Delight Wave 3: Club Upcoming Games & RSVP Models
// ---------------------------------------------------------------------------

data class ClubGameSchedule(
    val id: Long,
    val clubId: Long,
    val title: String,
    val variant: String = "NLH",
    val smallBlind: Long = 1L,
    val bigBlind: Long = 2L,
    val maxSeats: Int = 9,
    val scheduledStartMs: Long = 0L,
    val recurrence: String = "once",
    val timezone: String = "UTC",
    val inCount: Long = 0L,
    val maybeCount: Long = 0L,
    val outCount: Long = 0L,
    val viewerRsvp: String? = null,
    val canManage: Boolean = false,
    val inviteCode: String = "",
    val inviteUrl: String? = null,
    val launchedTableId: Long? = null,
) {
    val isWeekly: Boolean get() = recurrence.equals("weekly", ignoreCase = true)
    val isLive: Boolean get() = (launchedTableId ?: 0L) > 0L
    val resolvedInviteUrl: String?
        get() = inviteUrl?.takeIf { it.isNotBlank() }
            ?: inviteCode.takeIf { it.isNotBlank() }?.let { "https://acekicker.app/game/$it" }
}

const val CLUB_SCHEDULE_EXPIRY_GRACE_MS = 2L * 3_600_000L

/**
 * Defensive client-side visibility filter matching backend rules:
 * hides unlaunched one-time schedules more than 2 hours past `scheduledStartMs`.
 */
fun filterVisibleClubSchedules(
    schedules: List<ClubGameSchedule>,
    nowMs: Long = System.currentTimeMillis(),
): List<ClubGameSchedule> {
    val cutoff = nowMs - CLUB_SCHEDULE_EXPIRY_GRACE_MS
    return schedules.filter { s ->
        s.isLive || s.isWeekly || s.scheduledStartMs >= cutoff
    }
}

data class ClubSchedulesResponse(
    val schedules: List<ClubGameSchedule> = emptyList(),
)

data class CreateClubScheduleRequest(
    val title: String,
    val variant: String,
    val smallBlind: Long,
    val bigBlind: Long,
    val maxSeats: Int,
    val scheduledStartMs: Long,
    val recurrence: String = "once",
    val timezone: String = "UTC",
)

data class CreateClubScheduleResponse(
    val schedule: ClubGameSchedule,
)

data class ClubScheduleRsvpRequest(
    val status: String,
)

data class CancelClubScheduleResponse(
    val cancelled: Boolean = false,
)

fun parseClubGameSchedule(obj: Map<String, Any?>): ClubGameSchedule = ClubGameSchedule(
    id = obj.optLongOrNull("id") ?: 0L,
    clubId = obj.optLongOrNull("club_id") ?: 0L,
    title = obj.optString("title", "Club Game"),
    variant = obj.optString("variant", "NLH").uppercase(Locale.US),
    smallBlind = obj.optLongOrNull("small_blind") ?: 1L,
    bigBlind = obj.optLongOrNull("big_blind") ?: 2L,
    maxSeats = (obj.optIntOrNull("max_seats") ?: 9).coerceIn(2, 10),
    scheduledStartMs = obj.optLongOrNull("scheduled_start_ms") ?: 0L,
    recurrence = obj.optString("recurrence", "once").lowercase(Locale.US),
    timezone = obj.optStringOrNull("timezone")?.takeIf { it.isNotBlank() } ?: "UTC",
    inCount = (obj.optLongOrNull("in_count") ?: 0L).coerceAtLeast(0L),
    maybeCount = (obj.optLongOrNull("maybe_count") ?: 0L).coerceAtLeast(0L),
    outCount = (obj.optLongOrNull("out_count") ?: 0L).coerceAtLeast(0L),
    viewerRsvp = obj.optStringOrNull("viewer_rsvp")?.lowercase(Locale.US)?.takeIf {
        it == "in" || it == "maybe" || it == "out"
    },
    canManage = obj.optBool("can_manage", false),
    inviteCode = obj.optString("invite_code", "").uppercase(Locale.US),
    inviteUrl = obj.optStringOrNull("invite_url")?.takeIf { it.isNotBlank() },
    launchedTableId = obj.optLongOrNull("launched_table_id")?.takeIf { it > 0L },
)

fun parseClubSchedulesResponse(json: String): ClubSchedulesResponse {
    val obj = MiniJson.parseObject(json)
    return ClubSchedulesResponse(
        schedules = obj.optObjList("schedules").map(::parseClubGameSchedule),
    )
}

fun parseCreateClubScheduleResponse(json: String): CreateClubScheduleResponse {
    val obj = MiniJson.parseObject(json)
    val schedObj = obj.optObjOrNull("schedule") ?: obj
    return CreateClubScheduleResponse(schedule = parseClubGameSchedule(schedObj))
}

fun parseCancelClubScheduleResponse(json: String): CancelClubScheduleResponse {
    val obj = MiniJson.parseObject(json)
    return CancelClubScheduleResponse(cancelled = obj.optBool("cancelled", false))
}

fun formatScheduleTime(
    scheduledStartMs: Long,
    eventTimeZoneId: String? = null,
    locale: Locale = Locale.getDefault(),
): String {
    if (scheduledStartMs <= 0L) return "TBD"
    return if (!eventTimeZoneId.isNullOrBlank()) {
        formatSmartEventTime(
            scheduledStartMs = scheduledStartMs,
            eventTimeZoneId = eventTimeZoneId,
            locale = locale,
        ).primaryLocalLabel
    } else {
        SimpleDateFormat("EEE, MMM d \u00b7 h:mm a", locale).format(Date(scheduledStartMs))
    }
}

data class PokerTimeZoneOption(
    val id: String,
    val cityLabel: String,
    val regionHint: String,
)

val CURATED_POKER_TIMEZONES: List<PokerTimeZoneOption> = listOf(
    PokerTimeZoneOption("America/Los_Angeles", "Los Angeles (PT)", "US West"),
    PokerTimeZoneOption("America/Denver", "Denver (MT)", "US Mountain"),
    PokerTimeZoneOption("America/Chicago", "Chicago (CT)", "US Central"),
    PokerTimeZoneOption("America/New_York", "New York (ET)", "US East"),
    PokerTimeZoneOption("Europe/London", "London (UK)", "GMT / BST"),
    PokerTimeZoneOption("Europe/Berlin", "Berlin / Paris (CET)", "Central Europe"),
    PokerTimeZoneOption("Asia/Kolkata", "India (IST)", "Mumbai / Delhi"),
    PokerTimeZoneOption("Asia/Bangkok", "Bangkok (ICT)", "Thailand / Vietnam"),
    PokerTimeZoneOption("Asia/Singapore", "Singapore (SGT)", "Singapore / HK"),
    PokerTimeZoneOption("Asia/Tokyo", "Tokyo (JST)", "Japan"),
    PokerTimeZoneOption("Australia/Sydney", "Sydney (AEST)", "Australia"),
    PokerTimeZoneOption("UTC", "UTC", "Coordinated Universal Time"),
)

private val TZ_REGION_ALIASES: Map<String, String> = mapOf(
    "US" to "usa america us",
    "GB" to "uk britain england",
    "AE" to "uae emirates",
    "KR" to "korea",
    "NL" to "holland",
    "HK" to "hong kong",
)

private val timeZoneCountryCache = java.util.concurrent.ConcurrentHashMap<String, String>()

/** Lowercased country name + aliases for [tzId] (e.g. "india" for Asia/Kolkata) so country search works. */
fun timeZoneCountryKeywords(tzId: String): String = timeZoneCountryCache.getOrPut(tzId) {
    runCatching {
        val region = android.icu.util.TimeZone.getRegion(tzId)
        if (region.isNullOrBlank() || region == "001" || region == "ZZ") {
            ""
        } else {
            val country = Locale("", region).getDisplayCountry(Locale.ENGLISH)
            "${country.lowercase(Locale.US)} ${TZ_REGION_ALIASES[region].orEmpty()}".trim()
        }
    }.getOrDefault("")
}

data class SmartEventTime(
    val primaryLocalLabel: String,
    val countdownLabel: String?,
    val hostZoneNote: String?,
    val shareLabel: String,
    val eventTzShort: String,
    val isCrossTimezone: Boolean,
)

private val AVAILABLE_TZ_IDS: Set<String> by lazy {
    TimeZone.getAvailableIDs().toSet()
}

fun resolveSafeTimeZone(id: String?): TimeZone {
    val trimmed = id?.trim().orEmpty()
    if (trimmed.isEmpty()) return TimeZone.getTimeZone("UTC")
    val match = if (trimmed in AVAILABLE_TZ_IDS) {
        trimmed
    } else {
        AVAILABLE_TZ_IDS.firstOrNull { it.equals(trimmed, ignoreCase = true) }
    }
    return if (match != null) TimeZone.getTimeZone(match) else TimeZone.getTimeZone("UTC")
}

fun formatUtcOffset(tz: TimeZone, atMs: Long): String {
    val offsetSecs = tz.getOffset(atMs) / 1000
    if (offsetSecs == 0) return "UTC"
    val sign = if (offsetSecs >= 0) "+" else "-"
    val abs = kotlin.math.abs(offsetSecs)
    val h = abs / 3600
    val m = (abs % 3600) / 60
    return if (m == 0) "UTC$sign$h" else String.format(Locale.US, "UTC%s%d:%02d", sign, h, m)
}

fun formatShortTzAbbrev(tz: TimeZone, atMs: Long): String {
    val offsetSecs = tz.getOffset(atMs) / 1000
    return when (tz.id to offsetSecs) {
        "America/Los_Angeles" to -28_800, "US/Pacific" to -28_800 -> "PST"
        "America/Los_Angeles" to -25_200, "US/Pacific" to -25_200 -> "PDT"
        "America/Denver" to -25_200, "US/Mountain" to -25_200, "America/Phoenix" to -25_200 -> "MST"
        "America/Denver" to -21_600, "US/Mountain" to -21_600 -> "MDT"
        "America/Chicago" to -21_600, "US/Central" to -21_600 -> "CST"
        "America/Chicago" to -18_000, "US/Central" to -18_000 -> "CDT"
        "America/New_York" to -18_000, "US/Eastern" to -18_000 -> "EST"
        "America/New_York" to -14_400, "US/Eastern" to -14_400 -> "EDT"
        "Europe/London" to 0 -> "GMT"
        "Europe/London" to 3_600 -> "BST"
        "Europe/Berlin" to 3_600, "Europe/Paris" to 3_600, "Europe/Amsterdam" to 3_600, "Europe/Madrid" to 3_600 -> "CET"
        "Europe/Berlin" to 7_200, "Europe/Paris" to 7_200, "Europe/Amsterdam" to 7_200, "Europe/Madrid" to 7_200 -> "CEST"
        "Asia/Kolkata" to 19_800, "Asia/Calcutta" to 19_800 -> "IST"
        "Asia/Bangkok" to 25_200 -> "ICT"
        "Asia/Singapore" to 28_800 -> "SGT"
        "Asia/Tokyo" to 32_400 -> "JST"
        "Australia/Sydney" to 36_000 -> "AEST"
        "Australia/Sydney" to 39_600 -> "AEDT"
        "UTC" to 0, "Etc/UTC" to 0 -> "UTC"
        else -> formatUtcOffset(tz, atMs)
    }
}

fun friendlyTimeZoneCityLabel(tzId: String): String {
    CURATED_POKER_TIMEZONES.firstOrNull { it.id.equals(tzId, ignoreCase = true) }?.let {
        return it.cityLabel
    }
    return tzId.substringAfterLast('/').replace('_', ' ').ifBlank { tzId }
}

private fun smartDayPrefix(targetMs: Long, nowMs: Long, tz: TimeZone, locale: Locale): String {
    val targetCal = Calendar.getInstance(tz).apply { timeInMillis = targetMs }
    val nowCal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
    val sameDay = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return "Today"
    val tomorrowCal = Calendar.getInstance(tz).apply {
        timeInMillis = nowMs
        add(Calendar.DAY_OF_YEAR, 1)
    }
    val isTomorrow = targetCal.get(Calendar.YEAR) == tomorrowCal.get(Calendar.YEAR) &&
        targetCal.get(Calendar.DAY_OF_YEAR) == tomorrowCal.get(Calendar.DAY_OF_YEAR)
    if (isTomorrow) return "Tomorrow"
    return SimpleDateFormat("EEE, MMM d", locale).apply { timeZone = tz }.format(Date(targetMs))
}

fun formatCountdownLabel(scheduledStartMs: Long, nowMs: Long = System.currentTimeMillis()): String? {
    val diffMin = ((scheduledStartMs - nowMs) / 60_000L)
    return when {
        diffMin in 0L..2L -> "Starting soon"
        diffMin in 3L..59L -> "In ${diffMin}m"
        diffMin in 60L..1439L -> {
            val h = diffMin / 60L
            val m = diffMin % 60L
            if (m > 0L) "In ${h}h ${m}m" else "In ${h}h"
        }
        diffMin in 1440L..2879L -> {
            val d = diffMin / 1440L
            val h = (diffMin % 1440L) / 60L
            if (h > 0L) "In ${d}d ${h}h" else "In ${d}d"
        }
        diffMin in -120L..-1L -> "Started ${-diffMin}m ago"
        else -> null
    }
}

fun formatSmartEventTime(
    scheduledStartMs: Long,
    eventTimeZoneId: String?,
    viewerTimeZone: TimeZone = TimeZone.getDefault(),
    nowMs: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault(),
): SmartEventTime {
    if (scheduledStartMs <= 0L) {
        return SmartEventTime(
            primaryLocalLabel = "TBD",
            countdownLabel = null,
            hostZoneNote = null,
            shareLabel = "TBD",
            eventTzShort = "UTC",
            isCrossTimezone = false,
        )
    }
    val eventTz = resolveSafeTimeZone(eventTimeZoneId)
    val viewerAbbrev = formatShortTzAbbrev(viewerTimeZone, scheduledStartMs)
    val eventAbbrev = formatShortTzAbbrev(eventTz, scheduledStartMs)
    val eventOffset = formatUtcOffset(eventTz, scheduledStartMs)

    val viewerDay = smartDayPrefix(scheduledStartMs, nowMs, viewerTimeZone, locale)
    val viewerClock = SimpleDateFormat("h:mm a", locale).apply { timeZone = viewerTimeZone }.format(Date(scheduledStartMs))
    val primary = "$viewerDay \u00b7 $viewerClock $viewerAbbrev"

    val hostFullDay = SimpleDateFormat("EEE, MMM d", locale).apply { timeZone = eventTz }.format(Date(scheduledStartMs))
    val hostClock = SimpleDateFormat("h:mm a", locale).apply { timeZone = eventTz }.format(Date(scheduledStartMs))
    val hostShortDay = SimpleDateFormat("EEE", locale).apply { timeZone = eventTz }.format(Date(scheduledStartMs))
    val shareLabel = "$hostFullDay \u00b7 $hostClock $eventAbbrev ($eventOffset)"

    val isCross = viewerTimeZone.getOffset(scheduledStartMs) != eventTz.getOffset(scheduledStartMs)
    val hostNote = if (isCross) {
        "Host: $hostShortDay $hostClock $eventAbbrev"
    } else {
        null
    }

    return SmartEventTime(
        primaryLocalLabel = primary,
        countdownLabel = formatCountdownLabel(scheduledStartMs, nowMs),
        hostZoneNote = hostNote,
        shareLabel = shareLabel,
        eventTzShort = eventAbbrev,
        isCrossTimezone = isCross,
    )
}

fun detectDstTransitionNote(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
    tz: TimeZone,
): String? {
    val cal = Calendar.getInstance(tz).apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (cal.get(Calendar.HOUR_OF_DAY) != hour || cal.get(Calendar.MINUTE) != minute) {
        return "Heads up: ${formatShortTzAbbrev(tz, cal.timeInMillis)} skips this clock time for DST — adjusted to ${SimpleDateFormat("h:mm a", Locale.US).apply { timeZone = tz }.format(cal.time)}."
    }
    val ms = cal.timeInMillis
    val beforeDst = tz.inDaylightTime(Date(ms - 3_600_000L))
    val afterDst = tz.inDaylightTime(Date(ms + 3_600_000L))
    if (beforeDst != afterDst && tz.getOffset(ms - 3_600_000L) > tz.getOffset(ms + 3_600_000L)) {
        return "Heads up: clocks fall back for DST near this time in ${friendlyTimeZoneCityLabel(tz.id)}."
    }
    return null
}

fun buildAddToCalendarIntent(
    title: String,
    description: String,
    startMs: Long,
    durationMs: Long = 3L * 3_600_000L,
    timezoneId: String = "UTC",
    isWeekly: Boolean = false,
): android.content.Intent = android.content.Intent(android.content.Intent.ACTION_INSERT).apply {
    data = android.provider.CalendarContract.Events.CONTENT_URI
    putExtra(android.provider.CalendarContract.Events.TITLE, title)
    putExtra(android.provider.CalendarContract.Events.DESCRIPTION, description)
    putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
    putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, startMs + durationMs)
    putExtra(android.provider.CalendarContract.Events.EVENT_TIMEZONE, resolveSafeTimeZone(timezoneId).id)
    if (isWeekly) {
        putExtra(android.provider.CalendarContract.Events.RRULE, "FREQ=WEEKLY")
    }
}

fun formatScheduleSubtitle(schedule: ClubGameSchedule): String =
    "${schedule.variant} · ${schedule.smallBlind}/${schedule.bigBlind} Play Chips · ${schedule.maxSeats}-max"

val CLUB_SCHEDULE_BLIND_PRESETS: List<Pair<Long, Long>> = listOf(
    5L to 10L,
    10L to 20L,
    25L to 50L,
    50L to 100L,
)

val CLUB_SCHEDULE_SEAT_OPTIONS: List<Int> = listOf(2, 6, 9)

data class ScheduleQuickTimeOption(
    val label: String,
    val startMs: Long,
)

fun defaultNextFridayNinePmMs(
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): Long = nextWeekdayAtHourMs(
    nowMs = nowMs,
    dayOfWeek = Calendar.FRIDAY,
    hourOfDay = 21,
    timeZone = timeZone,
)

private fun nextWeekdayAtHourMs(
    nowMs: Long,
    dayOfWeek: Int,
    hourOfDay: Int,
    timeZone: TimeZone,
): Long {
    val target = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, hourOfDay)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        while (get(Calendar.DAY_OF_WEEK) != dayOfWeek || timeInMillis <= nowMs) {
            add(Calendar.DAY_OF_YEAR, 1)
        }
    }
    return target.timeInMillis
}

fun buildScheduleQuickTimeOptions(
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): List<ScheduleQuickTimeOption> {
    val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
    val hour = nowCal.get(Calendar.HOUR_OF_DAY)
    val minute = nowCal.get(Calendar.MINUTE)
    val firstOption = if (hour < 19 || (hour == 19 && minute < 30)) {
        val tonight = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        ScheduleQuickTimeOption("Tonight 8 PM", tonight.timeInMillis)
    } else {
        val twoHours = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs + 2L * 3_600_000L
            val min = get(Calendar.MINUTE)
            val sec = get(Calendar.SECOND)
            val ms = get(Calendar.MILLISECOND)
            val remainder = min % 30
            if (remainder != 0 || sec > 0 || ms > 0) {
                add(Calendar.MINUTE, 30 - remainder)
            }
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        ScheduleQuickTimeOption("In 2 hrs", twoHours.timeInMillis)
    }
    val tomorrow = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMs
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 20)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return listOf(
        firstOption,
        ScheduleQuickTimeOption("Tomorrow 8 PM", tomorrow.timeInMillis),
        ScheduleQuickTimeOption("Fri 9 PM", nextWeekdayAtHourMs(nowMs, Calendar.FRIDAY, 21, timeZone)),
        ScheduleQuickTimeOption("Sat 9 PM", nextWeekdayAtHourMs(nowMs, Calendar.SATURDAY, 21, timeZone)),
    )
}

fun formatAutoScheduleTitle(
    scheduledStartMs: Long,
    variant: String,
    locale: Locale = Locale.getDefault(),
    timeZone: TimeZone = TimeZone.getDefault(),
): String {
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = scheduledStartMs }
    val weekday = SimpleDateFormat("EEEE", locale).apply { this.timeZone = timeZone }.format(Date(scheduledStartMs))
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val period = when {
        hour >= 17 -> "Night"
        hour >= 12 -> "Afternoon"
        else -> "Game"
    }
    val normalizedVariant = variant.trim().uppercase(Locale.US).ifEmpty { "NLH" }
    return "$weekday $period $normalizedVariant".take(80)
}

fun validateClubScheduleInput(
    title: String,
    smallBlind: Long?,
    bigBlind: Long?,
    maxSeats: Int,
    scheduledStartMs: Long,
    nowMs: Long = System.currentTimeMillis(),
): String? {
    val trimmed = title.trim()
    return when {
        trimmed.length < 2 -> "Game title must be at least 2 characters."
        trimmed.length > 80 -> "Game title must be 80 characters or fewer."
        smallBlind == null || bigBlind == null || smallBlind <= 0L || bigBlind < smallBlind ->
            "Enter valid Play Chips blinds (Big Blind must be \u2265 Small Blind)."
        maxSeats !in 2..9 -> "Max seats must be between 2 and 9."
        scheduledStartMs <= nowMs -> "Choose a start time in the future."
        else -> null
    }
}
