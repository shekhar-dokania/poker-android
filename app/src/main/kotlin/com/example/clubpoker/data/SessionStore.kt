package com.example.clubpoker.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.clubpoker.BuildConfig
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class UserSession(
    val serverUrl: String,
    val accessToken: String,
    val userId: Long,
    val displayName: String,
    val ageVerified: Boolean,
    val avatarId: String? = null,
    val refreshToken: String? = null,
    val expiresAtSecs: Long? = null,
    val refreshExpiresAtSecs: Long? = null,
    val sessionId: String? = null,
    val provider: String? = null,
) {
    val isSignedIn: Boolean get() = accessToken.isNotBlank() && userId > 0L
}

data class ActiveTableSession(
    val tableIdOrCode: String,
    val roomCode: String? = null,
    val tableName: String? = null,
    val numericTableId: Long? = null,
    val savedAtMs: Long = System.currentTimeMillis(),
)

class SessionStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(createAndMigrateEncryptedPrefs(context.applicationContext))

    private val lock = Any()
    private val generationCounter = AtomicLong(0L)

    fun generation(): Long = generationCounter.get()

    @Volatile
    private var cachedSession: UserSession? = null
    @Volatile
    private var cachedDeviceId: String? = null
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

    private fun scopedKey(baseKey: String, serverUrl: String, userId: Long = load().userId): String =
        "${baseKey}_${serverScopeKey(serverUrl)}_u$userId"

    fun load(): UserSession = synchronized(lock) {
        cachedSession?.let { return it }
        val resolvedServerUrl = ServerEnvironment.resolveAllowedServerUrl(
            rawUrl = prefs.getString(KEY_SERVER_URL, BuildConfig.DEFAULT_SERVER_URL),
            isDebug = BuildConfig.DEBUG,
            allowEnvSwitch = BuildConfig.ALLOW_ENV_SWITCH,
            defaultUrl = BuildConfig.DEFAULT_SERVER_URL,
        )
        val rawDisplayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty()
        val loaded = UserSession(
            serverUrl = resolvedServerUrl,
            accessToken = prefs.getString(KEY_TOKEN, "").orEmpty(),
            userId = prefs.getLong(KEY_USER_ID, 0L),
            displayName = if (rawDisplayName.isBlank()) "" else com.example.clubpoker.data.formatPlayerDisplayName(rawDisplayName),
            ageVerified = prefs.getBoolean(KEY_AGE_VERIFIED, false),
            avatarId = prefs.getString(KEY_AVATAR_ID, null)?.takeIf { it.isNotBlank() },
            refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() },
            expiresAtSecs = if (prefs.contains(KEY_EXPIRES_AT_SECS)) prefs.getLong(KEY_EXPIRES_AT_SECS, 0L) else null,
            refreshExpiresAtSecs = if (prefs.contains(KEY_REFRESH_EXPIRES_AT_SECS)) {
                prefs.getLong(KEY_REFRESH_EXPIRES_AT_SECS, 0L)
            } else {
                null
            },
            sessionId = prefs.getString(KEY_SESSION_ID, null)?.takeIf { it.isNotBlank() },
            provider = prefs.getString(KEY_PROVIDER, null)?.takeIf { it.isNotBlank() },
        )
        cachedSession = loaded
        loaded
    }

    fun save(session: UserSession): Unit = synchronized(lock) {
        val cleanUrl = ServerEnvironment.resolveAllowedServerUrl(
            rawUrl = session.serverUrl,
            isDebug = BuildConfig.DEBUG,
            allowEnvSwitch = BuildConfig.ALLOW_ENV_SWITCH,
            defaultUrl = BuildConfig.DEFAULT_SERVER_URL,
        )
        val cleanAvatar = session.avatarId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanRefresh = session.refreshToken?.trim()?.takeIf { it.isNotEmpty() }
        val cleanSessionId = session.sessionId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanProvider = session.provider?.trim()?.takeIf { it.isNotEmpty() }
        val cleanDisplayName = session.displayName.trim().let { if (it.isEmpty()) "" else com.example.clubpoker.data.formatPlayerDisplayName(it) }
        val normalized = session.copy(
            serverUrl = cleanUrl,
            displayName = cleanDisplayName,
            avatarId = cleanAvatar,
            refreshToken = cleanRefresh,
            sessionId = cleanSessionId,
            provider = cleanProvider,
        )
        cachedSession = normalized
        generationCounter.incrementAndGet()
        prefs.edit()
            .putString(KEY_SERVER_URL, normalized.serverUrl)
            .putString(KEY_TOKEN, normalized.accessToken)
            .putLong(KEY_USER_ID, normalized.userId)
            .putString(KEY_DISPLAY_NAME, normalized.displayName)
            .putBoolean(KEY_AGE_VERIFIED, normalized.ageVerified)
            .apply {
                if (cleanAvatar != null) putString(KEY_AVATAR_ID, cleanAvatar) else remove(KEY_AVATAR_ID)
                if (cleanRefresh != null) putString(KEY_REFRESH_TOKEN, cleanRefresh) else remove(KEY_REFRESH_TOKEN)
                if (normalized.expiresAtSecs != null) {
                    putLong(KEY_EXPIRES_AT_SECS, normalized.expiresAtSecs)
                } else {
                    remove(KEY_EXPIRES_AT_SECS)
                }
                if (normalized.refreshExpiresAtSecs != null) {
                    putLong(KEY_REFRESH_EXPIRES_AT_SECS, normalized.refreshExpiresAtSecs)
                } else {
                    remove(KEY_REFRESH_EXPIRES_AT_SECS)
                }
                if (cleanSessionId != null) putString(KEY_SESSION_ID, cleanSessionId) else remove(KEY_SESSION_ID)
                if (cleanProvider != null) putString(KEY_PROVIDER, cleanProvider) else remove(KEY_PROVIDER)
            }
            .apply()
    }

    fun saveServerUrl(url: String): Unit = synchronized(lock) {
        if (!BuildConfig.DEBUG && !BuildConfig.ALLOW_ENV_SWITCH) return
        val clean = url.trim().trimEnd('/')
        if (clean.isBlank()) return
        cachedSession = load().copy(serverUrl = clean)
        generationCounter.incrementAndGet()
        prefs.edit().putString(KEY_SERVER_URL, clean).apply()
    }

    fun markAgeVerified(): Unit = synchronized(lock) {
        cachedSession = load().copy(ageVerified = true)
        prefs.edit().putBoolean(KEY_AGE_VERIFIED, true).apply()
    }

    fun saveAvatarId(avatarId: String?): Unit = synchronized(lock) {
        val clean = avatarId?.trim()?.takeIf { it.isNotEmpty() }
        cachedSession = load().copy(avatarId = clean)
        prefs.edit().apply {
            if (clean != null) putString(KEY_AVATAR_ID, clean) else remove(KEY_AVATAR_ID)
        }.apply()
    }

    fun saveProfile(displayName: String, avatarId: String?): Unit = synchronized(lock) {
        val current = load()
        val cleanName = displayName.trim().takeIf { it.isNotEmpty() }?.let { com.example.clubpoker.data.formatPlayerDisplayName(it) } ?: current.displayName
        val cleanAvatar = avatarId?.trim()?.takeIf { it.isNotEmpty() }
        cachedSession = current.copy(displayName = cleanName, avatarId = cleanAvatar)
        prefs.edit().apply {
            putString(KEY_DISPLAY_NAME, cleanName)
            if (cleanAvatar != null) putString(KEY_AVATAR_ID, cleanAvatar) else remove(KEY_AVATAR_ID)
        }.apply()
    }

    fun deviceId(): String = synchronized(lock) {
        cachedDeviceId?.let { return it }
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim()?.lowercase(Locale.ROOT)
        if (!existing.isNullOrEmpty() && isValidUuidV4(existing)) {
            cachedDeviceId = existing
            return existing
        }
        val generated = UUID.randomUUID().toString().lowercase(Locale.ROOT)
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        cachedDeviceId = generated
        generated
    }

    fun clearAndRotateDeviceId(): String = synchronized(lock) {
        val generated = UUID.randomUUID().toString().lowercase(Locale.ROOT)
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        cachedDeviceId = generated
        generated
    }

    fun clearAuth(): Unit = synchronized(lock) {
        val current = load()
        val clubsKey = scopedKey(KEY_SAVED_CLUBS, current.serverUrl, current.userId)
        val activeTableKey = scopedKey(KEY_ACTIVE_TABLE, current.serverUrl, current.userId)
        val legacyServerKey = serverScopeKey(current.serverUrl)
        clubsCache[clubsKey] = emptyList()
        cachedSession = current.copy(
            accessToken = "",
            userId = 0L,
            displayName = "",
            ageVerified = false,
            avatarId = null,
            refreshToken = null,
            expiresAtSecs = null,
            refreshExpiresAtSecs = null,
            sessionId = null,
            provider = null,
        )
        generationCounter.incrementAndGet()
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_AGE_VERIFIED)
            .remove(KEY_AVATAR_ID)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT_SECS)
            .remove(KEY_REFRESH_EXPIRES_AT_SECS)
            .remove(KEY_SESSION_ID)
            .remove(KEY_PROVIDER)
            .remove(clubsKey)
            .remove(activeTableKey)
            .remove(KEY_SAVED_CLUBS)
            .remove("${KEY_SAVED_CLUBS}_$legacyServerKey")
            .remove("${KEY_RECENT_TABLES}_$legacyServerKey")
            .remove("${KEY_RECENT_CODES}_$legacyServerKey")
            .apply()
    }

    fun recentRoomCodes(serverUrl: String = activeServerUrl()): List<String> = synchronized(lock) {
        val key = scopedKey(KEY_RECENT_CODES, serverUrl)
        codesCache[key]?.let { return it }
        val parsed = prefs.getString(key, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        codesCache[key] = parsed
        parsed
    }

    fun addRecentRoomCode(code: String, serverUrl: String = activeServerUrl()): Unit = synchronized(lock) {
        val clean = code.trim().uppercase()
        if (clean.isBlank()) return
        val key = scopedKey(KEY_RECENT_CODES, serverUrl)
        val updated = (listOf(clean) + recentRoomCodes(serverUrl).filterNot { it == clean }).take(6)
        codesCache[key] = updated
        prefs.edit().putString(key, updated.joinToString(",")).apply()
    }

    fun savedClubs(serverUrl: String = activeServerUrl()): List<ClubSummary> = synchronized(lock) {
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
                        name = obj.optStringOrNull("name") ?: "Club",
                        ownerId = obj.optLongOrNull("owner_id") ?: 0L,
                        role = obj.optStringOrNull("role") ?: "Member",
                        nickname = obj.optStringOrNull("nickname")?.takeIf { it.isNotBlank() }?.let { com.example.clubpoker.data.formatPlayerDisplayName(it) } ?: "",
                    )
                }
            }.getOrDefault(emptyList())
        }
        clubsCache[key] = parsed
        parsed
    }

    fun addSavedClub(club: ClubSummary, serverUrl: String = activeServerUrl()): Unit = synchronized(lock) {
        val updated = (listOf(club) + savedClubs(serverUrl).filterNot { it.clubId == club.clubId }).take(20)
        persistSavedClubsLocked(updated, serverUrl)
    }

    fun replaceSavedClubs(clubs: List<ClubSummary>, serverUrl: String = activeServerUrl()): Unit = synchronized(lock) {
        persistSavedClubsLocked(clubs.take(20), serverUrl)
    }

    fun removeSavedClub(clubId: Long, serverUrl: String = activeServerUrl()): Unit = synchronized(lock) {
        val updated = savedClubs(serverUrl).filterNot { it.clubId == clubId }
        persistSavedClubsLocked(updated, serverUrl)
    }

    private fun persistSavedClubsLocked(clubs: List<ClubSummary>, serverUrl: String) {
        val key = scopedKey(KEY_SAVED_CLUBS, serverUrl)
        clubsCache[key] = clubs
        val encoded = MiniJson.stringify(
            clubs.map { c ->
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

    fun recentTableIds(serverUrl: String = activeServerUrl()): List<RecentTableEntry> = synchronized(lock) {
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
        parsed
    }

    fun addRecentTableId(
        tableIdOrCode: String,
        label: String,
        tableId: Long? = null,
        serverUrl: String = activeServerUrl(),
    ): Unit = synchronized(lock) {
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

    fun saveActiveTable(
        entry: ActiveTableSession,
        serverUrl: String = activeServerUrl(),
    ): Unit = synchronized(lock) {
        val current = load()
        if (current.userId <= 0L) return
        val cleanId = entry.tableIdOrCode.trim()
        if (cleanId.isBlank()) return
        val key = scopedKey(KEY_ACTIVE_TABLE, serverUrl, current.userId)
        val cleanRoomCode = entry.roomCode?.trim()?.takeIf { it.isNotEmpty() }
        val cleanName = entry.tableName?.trim()?.takeIf { it.isNotEmpty() }
        val encoded = MiniJson.stringify(
            linkedMapOf<String, Any?>(
                "id" to cleanId,
                "saved_at_ms" to entry.savedAtMs,
            ).apply {
                if (cleanRoomCode != null) this["room_code"] = cleanRoomCode
                if (cleanName != null) this["name"] = cleanName
                if (entry.numericTableId != null) this["table_id"] = entry.numericTableId
            },
        )
        prefs.edit().putString(key, encoded).apply()
    }

    fun loadActiveTable(
        serverUrl: String = activeServerUrl(),
        nowMs: Long = System.currentTimeMillis(),
    ): ActiveTableSession? = synchronized(lock) {
        val current = load()
        if (current.userId <= 0L) return null
        val key = scopedKey(KEY_ACTIVE_TABLE, serverUrl, current.userId)
        val raw = prefs.getString(key, null)?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val obj = runCatching { MiniJson.parseObject(raw) }.getOrNull()
        val cleanId = obj?.optStringOrNull("id")?.trim()?.takeIf { it.isNotEmpty() }
        val savedAtMs = obj?.optLongOrNull("saved_at_ms")
        if (cleanId == null || savedAtMs == null || savedAtMs <= 0L) {
            prefs.edit().remove(key).apply()
            return null
        }
        val expired = if (nowMs >= savedAtMs) {
            (nowMs - savedAtMs) > ACTIVE_TABLE_TTL_MS
        } else {
            (savedAtMs - nowMs) > 300_000L
        }
        if (expired) {
            prefs.edit().remove(key).apply()
            return null
        }
        return ActiveTableSession(
            tableIdOrCode = cleanId,
            roomCode = obj.optStringOrNull("room_code")?.trim()?.takeIf { it.isNotEmpty() },
            tableName = obj.optStringOrNull("name")?.trim()?.takeIf { it.isNotEmpty() },
            numericTableId = obj.optLongOrNull("table_id"),
            savedAtMs = savedAtMs,
        )
    }

    fun clearActiveTable(serverUrl: String = activeServerUrl()): Unit = synchronized(lock) {
        val current = load()
        val key = scopedKey(KEY_ACTIVE_TABLE, serverUrl, current.userId)
        prefs.edit().remove(key).apply()
    }

    companion object {
        const val LEGACY_PREFS_NAME = "club_poker_session"
        const val SECURE_PREFS_NAME = "club_poker_secure_session"
        const val ACTIVE_TABLE_TTL_MS: Long = 24L * 60L * 60L * 1000L

        private const val KEY_MIGRATED_FROM_LEGACY = "_migrated_from_legacy_v1"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_TOKEN = "access_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_AGE_VERIFIED = "age_verified"
        private const val KEY_AVATAR_ID = "avatar_id"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT_SECS = "expires_at_secs"
        private const val KEY_REFRESH_EXPIRES_AT_SECS = "refresh_expires_at_secs"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_RECENT_CODES = "recent_codes"
        private const val KEY_SAVED_CLUBS = "saved_clubs"
        private const val KEY_RECENT_TABLES = "recent_tables"
        private const val KEY_ACTIVE_TABLE = "active_table"
        private const val KEY_DEVICE_ID = "install_device_id"

        private val UUID_V4_REGEX = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")

        fun isValidUuidV4(value: String): Boolean = UUID_V4_REGEX.matches(value)

        private val SENSITIVE_AUTH_KEYS = listOf(
            KEY_TOKEN,
            KEY_USER_ID,
            KEY_DISPLAY_NAME,
            KEY_AGE_VERIFIED,
            KEY_AVATAR_ID,
            KEY_REFRESH_TOKEN,
            KEY_EXPIRES_AT_SECS,
            KEY_REFRESH_EXPIRES_AT_SECS,
            KEY_SESSION_ID,
            KEY_PROVIDER,
        )

        private fun openEncryptedPrefs(context: Context): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }

        private fun createAndMigrateEncryptedPrefs(context: Context): SharedPreferences {
            val legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            val secure = runCatching {
                openEncryptedPrefs(context)
            }.recoverCatching { firstErr ->
                runCatching { Log.w("SessionStore", "Encrypted prefs open failed (${firstErr.javaClass.simpleName}); resetting store") }
                runCatching { context.deleteSharedPreferences(SECURE_PREFS_NAME) }
                openEncryptedPrefs(context)
            }.getOrElse { secondErr ->
                // Fail closed: never read/write access or refresh tokens from plaintext SharedPreferences.
                runCatching { Log.e("SessionStore", "Encrypted prefs unavailable (${secondErr.javaClass.simpleName}); using ephemeral in-memory session") }
                return EphemeralSharedPreferences()
            }
            migrateLegacyPrefs(legacy, secure)
            return secure
        }

        private class EphemeralSharedPreferences : SharedPreferences {
            private val lock = Any()
            private val data = mutableMapOf<String, Any?>()
            private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

            override fun getAll(): MutableMap<String, *> = synchronized(lock) { HashMap(data) }
            override fun getString(key: String?, defValue: String?): String? = synchronized(lock) { (data[key] as? String) ?: defValue }
            override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = synchronized(lock) {
                @Suppress("UNCHECKED_CAST")
                (data[key] as? Set<String>)?.toMutableSet() ?: defValues
            }
            override fun getInt(key: String?, defValue: Int): Int = synchronized(lock) { (data[key] as? Int) ?: defValue }
            override fun getLong(key: String?, defValue: Long): Long = synchronized(lock) { (data[key] as? Long) ?: defValue }
            override fun getFloat(key: String?, defValue: Float): Float = synchronized(lock) { (data[key] as? Float) ?: defValue }
            override fun getBoolean(key: String?, defValue: Boolean): Boolean = synchronized(lock) { (data[key] as? Boolean) ?: defValue }
            override fun contains(key: String?): Boolean = synchronized(lock) { data.containsKey(key) }
            override fun edit(): SharedPreferences.Editor = EditorImpl()
            override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
                if (listener != null) synchronized(lock) { listeners.add(listener) }
            }
            override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
                if (listener != null) synchronized(lock) { listeners.remove(listener) }
            }

            private inner class EditorImpl : SharedPreferences.Editor {
                private val pending = mutableMapOf<String, Any?>()
                private val removals = mutableSetOf<String>()
                private var clearAll = false

                override fun putString(key: String, value: String?): SharedPreferences.Editor = apply {
                    if (value == null) removals.add(key) else pending[key] = value
                }
                override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                    if (values == null) removals.add(key) else pending[key] = HashSet(values)
                }
                override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply { pending[key] = value }
                override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply { pending[key] = value }
                override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply { pending[key] = value }
                override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply { pending[key] = value }
                override fun remove(key: String): SharedPreferences.Editor = apply { removals.add(key); pending.remove(key) }
                override fun clear(): SharedPreferences.Editor = apply { clearAll = true; pending.clear(); removals.clear() }
                override fun commit(): Boolean {
                    apply()
                    return true
                }
                override fun apply() {
                    val changedKeys: List<String>
                    val snapshotListeners: List<SharedPreferences.OnSharedPreferenceChangeListener>
                    synchronized(lock) {
                        changedKeys = mutableListOf()
                        if (clearAll) {
                            changedKeys.addAll(data.keys)
                            data.clear()
                        }
                        for (k in removals) {
                            if (data.remove(k) != null || clearAll) changedKeys.add(k)
                        }
                        for ((k, v) in pending) {
                            data[k] = v
                            changedKeys.add(k)
                        }
                        snapshotListeners = listeners.toList()
                    }
                    for (listener in snapshotListeners) {
                        for (k in changedKeys) {
                            listener.onSharedPreferenceChanged(this@EphemeralSharedPreferences, k)
                        }
                    }
                }
            }
        }

        internal fun migrateLegacyPrefs(
            legacy: SharedPreferences,
            secure: SharedPreferences,
        ) {
            if (secure.getBoolean(KEY_MIGRATED_FROM_LEGACY, false)) {
                return
            }
            val legacyEntries = legacy.all
            val secureEditor = secure.edit()
            if (legacyEntries.isNotEmpty()) {
                for ((key, value) in legacyEntries) {
                    if (secure.contains(key)) continue
                    when (value) {
                        is String -> secureEditor.putString(key, value)
                        is Long -> secureEditor.putLong(key, value)
                        is Int -> secureEditor.putInt(key, value)
                        is Boolean -> secureEditor.putBoolean(key, value)
                        is Float -> secureEditor.putFloat(key, value)
                        is Set<*> -> {
                            @Suppress("UNCHECKED_CAST")
                            (value as? Set<String>)?.let { secureEditor.putStringSet(key, it) }
                        }
                    }
                }
            }
            secureEditor.putBoolean(KEY_MIGRATED_FROM_LEGACY, true).apply()

            if (legacyEntries.keys.any { it in SENSITIVE_AUTH_KEYS }) {
                val legacyEditor = legacy.edit()
                SENSITIVE_AUTH_KEYS.forEach { legacyEditor.remove(it) }
                legacyEditor.apply()
            }
        }
    }
}
