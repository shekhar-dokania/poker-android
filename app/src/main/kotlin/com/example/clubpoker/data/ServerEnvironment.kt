package com.example.clubpoker.data

import com.example.clubpoker.BuildConfig
import java.net.URI

enum class ServerPreset(val label: String, val url: String?) {
    LOCAL("Local :8443", ServerEnvironment.LOCAL_URL),
    LAN("Mac Wi-Fi", ServerEnvironment.MAC_LAN_URL),
    FLY("Prod", ServerEnvironment.FLY_URL),
    FLY_SANDBOX("Staging", ServerEnvironment.FLY_SANDBOX_URL),
    CUSTOM("Custom", null),
}

object ServerEnvironment {
    const val LOCAL_URL = "http://127.0.0.1:8443"
    val MAC_LAN_URL: String = if (BuildConfig.DEBUG) "http://192.168.1.158:8443" else ""
    const val FLY_URL = "https://api.acekicker.app"
    const val FLY_SANDBOX_URL = "https://staging-api.acekicker.app"
    const val PUBLIC_WEB_URL = "https://acekicker.app"

    fun normalizeKey(rawUrl: String): String =
        rawUrl.trim().trimEnd('/').lowercase()

    fun resolveAllowedServerUrl(
        rawUrl: String?,
        isDebug: Boolean,
        allowEnvSwitch: Boolean,
        defaultUrl: String,
    ): String {
        val rawClean = rawUrl?.trim()?.trimEnd('/').orEmpty()
        val clean = when (rawClean.lowercase()) {
            "https://club-poker-backend.fly.dev", "http://club-poker-backend.fly.dev" -> FLY_URL
            "https://club-poker-sandbox.fly.dev", "http://club-poker-sandbox.fly.dev" -> FLY_SANDBOX_URL
            else -> rawClean
        }
        if (isDebug) {
            return clean.ifBlank { defaultUrl }
        }
        if (allowEnvSwitch) {
            return if (normalizeKey(clean) == normalizeKey(FLY_URL)) {
                FLY_URL
            } else {
                FLY_SANDBOX_URL
            }
        }
        return defaultUrl
    }

    fun isPrivateLanHost(host: String): Boolean {
        val h = host.trim().lowercase()
        if (h == "127.0.0.1" || h == "localhost" || h == "10.0.2.2" || h.endsWith(".local")) {
            return true
        }
        val parts = h.split('.')
        if (parts.size == 4) {
            val a = parts[0].toIntOrNull()
            val b = parts[1].toIntOrNull()
            val c = parts[2].toIntOrNull()
            val d = parts[3].toIntOrNull()
            if (a != null && b != null && c != null && d != null &&
                a in 0..255 && b in 0..255 && c in 0..255 && d in 0..255
            ) {
                return a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31)
            }
        }
        return false
    }

    fun presetFor(rawUrl: String): ServerPreset {
        val norm = normalizeKey(rawUrl)
        return when {
            norm == LOCAL_URL || norm == "http://localhost:8443" || norm == "http://10.0.2.2:8443" -> ServerPreset.LOCAL
            BuildConfig.DEBUG && MAC_LAN_URL.isNotEmpty() && norm == normalizeKey(MAC_LAN_URL) -> ServerPreset.LAN
            norm == normalizeKey(FLY_URL) -> ServerPreset.FLY
            norm == normalizeKey(FLY_SANDBOX_URL) -> ServerPreset.FLY_SANDBOX
            else -> ServerPreset.CUSTOM
        }
    }

    fun shortLabel(rawUrl: String): String {
        val norm = rawUrl.trim().trimEnd('/')
        return when (presetFor(norm)) {
            ServerPreset.LOCAL -> {
                val lower = norm.lowercase()
                when {
                    lower.contains("localhost") -> "Localhost :8443"
                    lower.contains("10.0.2.2") -> "Emulator :8443"
                    else -> "Local :8443"
                }
            }
            ServerPreset.LAN -> "Mac Wi-Fi"
            ServerPreset.FLY -> "Prod"
            ServerPreset.FLY_SANDBOX -> "Staging"
            ServerPreset.CUSTOM -> {
                val parsed = runCatching { URI(norm) }.getOrNull()
                val host = parsed?.host?.takeIf { it.isNotBlank() }
                if (host != null) {
                    val port = parsed.port
                    if (port > 0) "$host:$port" else host
                } else {
                    norm.removePrefix("https://").removePrefix("http://").ifBlank { "Custom" }
                }
            }
        }
    }
}
