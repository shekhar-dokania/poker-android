package com.example.clubpoker.data

import com.example.clubpoker.proto.PokerCard
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

data class AuthProvidersResponse(
    val devLoginEnabled: Boolean = true,
    val google: GoogleProviderConfig = GoogleProviderConfig(),
    val apple: AppleProviderConfig = AppleProviderConfig(),
    val facebook: FacebookProviderConfig = FacebookProviderConfig(),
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
    val title: String,
    val body: String,
    val isRead: Boolean = false,
    val createdAtSecs: Long = 0L,
)

data class NotificationsResponse(
    val unreadCount: Int = 0,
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
): NotificationDeepLinkTarget = when (kind) {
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
    "LOW_HOSTING_CREDITS" -> NotificationDeepLinkTarget.OpenBilling
    "CLUB_MEMBER_REMOVED" -> NotificationDeepLinkTarget.OpenClubs
    else -> NotificationDeepLinkTarget.OpenLobby
}

/**
 * Extracts an 8-char invite code from a raw code or a shared URL
 * (`.../join/ABCD1234`, `clubpoker://join/ABCD1234`, `/c/ABCD1234`).
 */
fun extractClubInviteCode(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val candidate = when {
        trimmed.contains("/join/", ignoreCase = true) ->
            trimmed.substringAfterLast("/join/").substringBefore('?').substringBefore('#').trim('/')
        trimmed.contains("/c/", ignoreCase = true) ->
            trimmed.substringAfterLast("/c/").substringBefore('?').substringBefore('#').trim('/')
        else -> trimmed
    }
    return if (candidate.length == 8 && candidate.all { it.isLetterOrDigit() }) {
        candidate.uppercase()
    } else {
        null
    }
}

private val SHARED_HAND_LINK_REGEX = Regex(
    pattern = """^(?:clubpoker://h/|https?://[^?#]+/h/)([A-Za-z0-9_-]{1,64})/?(?:[?#].*)?$""",
    option = RegexOption.IGNORE_CASE,
)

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
 * Extracts a shared hand slug from a `/h/{slug}` deep link URL
 * (`clubpoker://h/<slug>` or `https?://.../h/<slug>`).
 */
fun extractSharedHandSlug(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val match = SHARED_HAND_LINK_REGEX.matchEntire(trimmed) ?: return null
    return match.groupValues[1].takeIf { it.isNotEmpty() }
}

/**
 * Extracts a numeric hand ID from a `/h/{handId}` deep link URL when the slug is purely numeric.
 */
fun extractSharedHandId(raw: String): Long? =
    extractSharedHandSlug(raw)?.toLongOrNull()?.takeIf { it > 0L }

private val TABLE_DEEP_LINK_REGEX = Regex(
    pattern = """^(?:clubpoker://(?:t|table)/|https?://[^?#]+/t/)([A-Za-z0-9_-]{1,32})/?(?:[?#].*)?$""",
    option = RegexOption.IGNORE_CASE,
)

/**
 * Extracts a table room code or table ID from a table deep link
 * (`https://<host>/t/<CODE>`, `clubpoker://t/<CODE>`, `clubpoker://table/<CODE>`).
 */
fun extractTableRoomCode(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val match = TABLE_DEEP_LINK_REGEX.matchEntire(trimmed) ?: return null
    val candidate = match.groupValues[1].trim()
    return candidate.takeIf { it.isNotEmpty() && it.all { ch -> ch.isLetterOrDigit() } }?.uppercase()
        ?: candidate.takeIf { it.isNotEmpty() }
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
 * Returns a human-readable poker variant label (`"Hold'em"`, `"Omaha"`, `"Mixed"`).
 */
fun formatReadableVariantName(variant: String): String = when (variant.trim().uppercase(java.util.Locale.US)) {
    "PLO4", "OMAHA" -> "Omaha"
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

fun formatCombinedLedgerCsv(data: CombinedLedgerResponse): String = buildString {
    fun esc(s: String): String =
        if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"${s.replace("\"", "\"\"")}\"" else s
    appendLine("Player,Tables Played,Hands Played,Buy-In,Out,Net")
    data.rows.sortedByDescending { it.netDelta }.forEach { r ->
        appendLine("${esc(r.displayName)},${r.tablesPlayed},${r.handsPlayed},${r.chipsIn},${r.chipsOut},${r.netDelta}")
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
    val isQuickSeat: Boolean = false,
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
    val rows: List<TableLedgerPlayerRow>,
)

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
