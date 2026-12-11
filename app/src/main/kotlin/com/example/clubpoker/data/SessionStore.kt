package com.example.clubpoker.data

import android.content.Context
import android.content.SharedPreferences
import com.example.clubpoker.BuildConfig
import java.security.MessageDigest

data class UserSession(
    val serverUrl: String,
    val accessToken: String,
    val userId: Long,
    val displayName: String,
    val ageVerified: Boolean,
    val avatarId: String? = null,
) {
    val isSignedIn: Boolean get() = accessToken.isNotBlank() && userId > 0L
}

class SessionStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.getSharedPreferences("club_poker_session", Context.MODE_PRIVATE),
    )

    @Volatile
    private var cachedSession: UserSession? = null
    private val codesCache = mutableMapOf<String, List<String>>()
    private val clubsCache = mutableMapOf<String, List<ClubSummary>>()
    private val tablesCache = mutableMapOf<String, List<RecentTableEntry>>()

    private fun activeServerUrl(): String = load().serverUrl

    private fun serverScopeKey(serverUrl: String): String {
        val norm = ServerEnvironment.normalizeKey(serverUrl).ifBlank {
            ServerEnvironment.normalizeKey(BuildConfig.DEFAULT_SERVER_URL)
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(norm.toByteArray(Charsets.UTF_8))
        return buildString(16) {
            for (i in 0 until 8) {
                val b = digest[i].toInt() and 0xFF
                append("0123456789abcdef"[b ushr 4])
                append("0123456789abcdef"[b and 0x0F])
            }
        }
    }

    private fun scopedKey(baseKey: String, serverUrl: String): String =
        "${baseKey}_${serverScopeKey(serverUrl)}"

    fun load(): UserSession {
        cachedSession?.let { return it }
        val loaded = UserSession(
            serverUrl = prefs.getString(KEY_SERVER_URL, BuildConfig.DEFAULT_SERVER_URL)
                ?.trim()?.trimEnd('/')
                ?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_SERVER_URL,
            accessToken = prefs.getString(KEY_TOKEN, "").orEmpty(),
            userId = prefs.getLong(KEY_USER_ID, 0L),
            displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
            ageVerified = prefs.getBoolean(KEY_AGE_VERIFIED, false),
            avatarId = prefs.getString(KEY_AVATAR_ID, null)?.takeIf { it.isNotBlank() },
        )
        cachedSession = loaded
        return loaded
    }

    fun save(session: UserSession) {
        val cleanUrl = session.serverUrl.trim().trimEnd('/').ifBlank { BuildConfig.DEFAULT_SERVER_URL }
        val normalized = session.copy(serverUrl = cleanUrl)
        cachedSession = normalized
        prefs.edit()
            .putString(KEY_SERVER_URL, normalized.serverUrl)
            .putString(KEY_TOKEN, normalized.accessToken)
            .putLong(KEY_USER_ID, normalized.userId)
            .putString(KEY_DISPLAY_NAME, normalized.displayName)
            .putBoolean(KEY_AGE_VERIFIED, normalized.ageVerified)
            .apply {
                val av = normalized.avatarId?.trim()?.takeIf { it.isNotEmpty() }
                if (av != null) putString(KEY_AVATAR_ID, av) else remove(KEY_AVATAR_ID)
            }
            .apply()
    }

    fun saveServerUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.isBlank()) return
        cachedSession = load().copy(serverUrl = clean)
        prefs.edit().putString(KEY_SERVER_URL, clean).apply()
    }

    fun markAgeVerified() {
        cachedSession = load().copy(ageVerified = true)
        prefs.edit().putBoolean(KEY_AGE_VERIFIED, true).apply()
    }

    fun saveAvatarId(avatarId: String?) {
        val clean = avatarId?.trim()?.takeIf { it.isNotEmpty() }
        cachedSession = load().copy(avatarId = clean)
        prefs.edit().apply {
            if (clean != null) putString(KEY_AVATAR_ID, clean) else remove(KEY_AVATAR_ID)
        }.apply()
    }

    fun clearAuth() {
        val current = load()
        val clubsKey = scopedKey(KEY_SAVED_CLUBS, current.serverUrl)
        clubsCache[clubsKey] = emptyList()
        cachedSession = current.copy(
            accessToken = "",
            userId = 0L,
            displayName = "",
            ageVerified = false,
            avatarId = null,
        )
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_AGE_VERIFIED)
            .remove(KEY_AVATAR_ID)
            .remove(clubsKey)
            .remove(KEY_SAVED_CLUBS)
            .apply()
    }

    fun recentRoomCodes(serverUrl: String = activeServerUrl()): List<String> {
        val key = scopedKey(KEY_RECENT_CODES, serverUrl)
        codesCache[key]?.let { return it }
        val parsed = prefs.getString(key, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        codesCache[key] = parsed
        return parsed
    }

    fun addRecentRoomCode(code: String, serverUrl: String = activeServerUrl()) {
        val clean = code.trim().uppercase()
        if (clean.isBlank()) return
        val key = scopedKey(KEY_RECENT_CODES, serverUrl)
        val updated = (listOf(clean) + recentRoomCodes(serverUrl).filterNot { it == clean }).take(6)
        codesCache[key] = updated
        prefs.edit().putString(key, updated.joinToString(",")).apply()
    }

    fun savedClubs(serverUrl: String = activeServerUrl()): List<ClubSummary> {
        val key = scopedKey(KEY_SAVED_CLUBS, serverUrl)
        clubsCache[key]?.let { return it }
        val raw = prefs.getString(key, null)?.trim().orEmpty()
        val parsed = if (raw.isEmpty()) {
            emptyList()
        } else {
            runCatching {
                MiniJson.parseArray(raw).mapNotNull { item ->
                    @Suppress("UNCHECKED_CAST")
                    val obj = item as? Map<String, Any?> ?: return@mapNotNull null
                    val clubId = obj.optLongOrNull("club_id") ?: return@mapNotNull null
                    ClubSummary(
                        clubId = clubId,
                        name = obj.optStringOrNull("name") ?: "Club #$clubId",
                        ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                        role = obj.optStringOrNull("role") ?: "Member",
                        nickname = obj.optStringOrNull("nickname") ?: "",
                    )
                }
            }.getOrDefault(emptyList())
        }
        clubsCache[key] = parsed
        return parsed
    }

    fun addSavedClub(club: ClubSummary, serverUrl: String = activeServerUrl()) {
        val key = scopedKey(KEY_SAVED_CLUBS, serverUrl)
        val updated = (listOf(club) + savedClubs(serverUrl).filterNot { it.clubId == club.clubId }).take(20)
        clubsCache[key] = updated
        val encoded = MiniJson.stringify(
            updated.map { c ->
                MiniJson.objOf(
                    "club_id" to c.clubId,
                    "name" to c.name,
                    "owner_id" to c.ownerId,
                    "role" to c.role,
                    "nickname" to c.nickname,
                )
            },
        )
        prefs.edit().putString(key, encoded).apply()
    }

    fun recentTableIds(serverUrl: String = activeServerUrl()): List<RecentTableEntry> {
        val key = scopedKey(KEY_RECENT_TABLES, serverUrl)
        tablesCache[key]?.let { return it }
        val raw = prefs.getString(key, null)?.trim().orEmpty()
        val parsed = if (raw.isEmpty()) {
            emptyList()
        } else {
            runCatching {
                MiniJson.parseArray(raw).mapNotNull { item ->
                    @Suppress("UNCHECKED_CAST")
                    val obj = item as? Map<String, Any?> ?: return@mapNotNull null
                    val id = obj.optStringOrNull("id")?.trim() ?: return@mapNotNull null
                    val label = obj.optStringOrNull("label")?.trim().orEmpty().ifBlank { id }
                    val tableId = obj.optLongOrNull("table_id")
                    RecentTableEntry(tableIdOrCode = id, label = label, tableId = tableId)
                }
            }.getOrDefault(emptyList())
        }
        tablesCache[key] = parsed
        return parsed
    }

    fun addRecentTableId(
        tableIdOrCode: String,
        label: String,
        tableId: Long? = null,
        serverUrl: String = activeServerUrl(),
    ) {
        val cleanId = tableIdOrCode.trim()
        if (cleanId.isBlank()) return
        val key = scopedKey(KEY_RECENT_TABLES, serverUrl)
        val existingList = recentTableIds(serverUrl)
        val existingMatch = existingList.firstOrNull {
            it.tableIdOrCode.equals(cleanId, ignoreCase = true)
        }
        val cleanLabel = label.trim().ifBlank { cleanId }
        val resolvedTableId = tableId ?: existingMatch?.tableId
        val entry = RecentTableEntry(
            tableIdOrCode = cleanId,
            label = cleanLabel,
            tableId = resolvedTableId,
        )
        val updated = (listOf(entry) + existingList.filterNot {
            it.tableIdOrCode.equals(cleanId, ignoreCase = true)
        }).take(10)
        tablesCache[key] = updated
        val encoded = MiniJson.stringify(
            updated.map { e ->
                linkedMapOf<String, Any?>(
                    "id" to e.tableIdOrCode,
                    "label" to e.label,
                ).apply {
                    if (e.tableId != null) {
                        this["table_id"] = e.tableId
                    }
                }
            },
        )
        prefs.edit().putString(key, encoded).apply()
    }

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_TOKEN = "access_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_AGE_VERIFIED = "age_verified"
        private const val KEY_AVATAR_ID = "avatar_id"
        private const val KEY_RECENT_CODES = "recent_codes"
        private const val KEY_SAVED_CLUBS = "saved_clubs"
        private const val KEY_RECENT_TABLES = "recent_tables"
    }
}
