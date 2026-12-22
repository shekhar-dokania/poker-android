package com.example.clubpoker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

class RemoteConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    private val _config = MutableStateFlow(RemoteConfig.DEFAULT)
    val config: StateFlow<RemoteConfig> = _config.asStateFlow()

    @Volatile private var loadedKey: String = ""
    @Volatile private var cachedEtag: String? = null
    @Volatile private var lastFetchedAtMs: Long = 0L

    private fun keyForServer(serverUrl: String): String {
        val normalized = ServerEnvironment.normalizeKey(serverUrl)
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        val prefix = digest.take(8).joinToString("") { "%02x".format(it) }
        return "cfg_$prefix"
    }

    fun loadForServer(serverUrl: String): RemoteConfig {
        val key = keyForServer(serverUrl)
        if (key == loadedKey) return _config.value
        loadedKey = key
        val raw = prefs.getString("${key}_json", null)
        cachedEtag = prefs.getString("${key}_etag", null)
        lastFetchedAtMs = prefs.getLong("${key}_ts", 0L)
        val parsed = raw?.let(::parseRemoteConfig) ?: RemoteConfig.DEFAULT
        _config.value = parsed
        return parsed
    }

    fun isSoftUpdateDismissed(recommendedBuild: Int): Boolean =
        prefs.getInt(KEY_DISMISSED_SOFT_BUILD, 0) >= recommendedBuild

    fun dismissSoftUpdate(recommendedBuild: Int) {
        prefs.edit().putInt(KEY_DISMISSED_SOFT_BUILD, recommendedBuild).apply()
    }

    suspend fun refresh(
        api: PokerApiClient,
        serverUrl: String,
        force: Boolean = false,
    ): RemoteConfig {
        loadForServer(serverUrl)
        val nowMs = System.currentTimeMillis()
        val ttlMs = _config.value.ttlSecs * 1000L
        if (!force && lastFetchedAtMs > 0L && (nowMs - lastFetchedAtMs) < ttlMs) {
            return _config.value
        }

        val key = keyForServer(serverUrl)
        when (val result = api.fetchRemoteConfig(serverUrl, cachedEtag)) {
            is RemoteConfigFetchResult.Updated -> {
                cachedEtag = result.etag
                lastFetchedAtMs = nowMs
                _config.value = result.config
                prefs.edit()
                    .putString("${key}_json", result.rawJson)
                    .putString("${key}_etag", result.etag)
                    .putLong("${key}_ts", nowMs)
                    .apply()
            }
            RemoteConfigFetchResult.NotModified -> {
                lastFetchedAtMs = nowMs
                prefs.edit().putLong("${key}_ts", nowMs).apply()
            }
            is RemoteConfigFetchResult.Failure -> {
                // Keep last-known-good cached config on transient failure.
            }
        }
        return _config.value
    }

    companion object {
        private const val PREFS_NAME = "club_poker_remote_config"
        private const val KEY_DISMISSED_SOFT_BUILD = "dismissed_soft_update_build"
    }
}
