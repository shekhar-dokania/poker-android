package com.example.clubpoker.ui.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.example.clubpoker.BuildConfig
import com.example.clubpoker.data.AuthProvidersResponse
import com.example.clubpoker.data.AuthResponse
import com.example.clubpoker.data.AuthSessionManager
import com.example.clubpoker.data.MiniJson
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.optObjOrNull
import com.example.clubpoker.data.optStringOrNull
import com.example.clubpoker.data.runSuspendCatching
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

object PkceAuthHelper {
    private val secureRandom = SecureRandom()

    fun generateCodeVerifier(byteLength: Int = 32): String {
        val bytes = ByteArray(byteLength.coerceIn(32, 96))
        secureRandom.nextBytes(bytes)
        return AuthSessionManager.encodeBase64Url(bytes)
    }

    fun codeChallengeS256(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return AuthSessionManager.encodeBase64Url(digest)
    }

    fun generateState(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return AuthSessionManager.encodeBase64Url(bytes)
    }

    fun generateNonce(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return AuthSessionManager.encodeBase64Url(bytes)
    }

    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) {
                val v = b.toInt() and 0xFF
                append("0123456789abcdef"[v ushr 4])
                append("0123456789abcdef"[v and 0x0F])
            }
        }
    }

    fun buildGoogleAuthorizeUrl(
        clientId: String,
        redirectUri: String,
        state: String,
        codeChallenge: String,
        nonce: String?,
        scopes: List<String> = listOf("openid", "email", "profile"),
    ): String {
        val params = linkedMapOf(
            "response_type" to "code",
            "client_id" to clientId.trim(),
            "redirect_uri" to redirectUri.trim(),
            "scope" to scopes.joinToString(" ").ifBlank { "openid email profile" },
            "state" to state,
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256",
        )
        if (!nonce.isNullOrBlank()) {
            params["nonce"] = nonce.trim()
        }
        return buildUrl("https://accounts.google.com/o/oauth2/v2/auth", params)
    }

    fun buildAppleAuthorizeUrl(
        serviceId: String,
        redirectUri: String,
        state: String,
        hashedNonce: String?,
        scopes: List<String> = listOf("name", "email"),
    ): String {
        val params = linkedMapOf(
            "response_type" to "code id_token",
            "response_mode" to "form_post",
            "client_id" to serviceId.trim(),
            "redirect_uri" to redirectUri.trim(),
            "scope" to scopes.joinToString(" ").ifBlank { "name email" },
            "state" to state,
        )
        if (!hashedNonce.isNullOrBlank()) {
            params["nonce"] = hashedNonce.trim()
        }
        return buildUrl("https://appleid.apple.com/auth/authorize", params)
    }

    fun buildFacebookAuthorizeUrl(
        appId: String,
        redirectUri: String,
        state: String,
        codeChallenge: String,
        scopes: List<String> = listOf("public_profile", "email"),
        oauthDialogUrl: String = "https://www.facebook.com/v21.0/dialog/oauth",
    ): String {
        val params = linkedMapOf(
            "response_type" to "code",
            "client_id" to appId.trim(),
            "redirect_uri" to redirectUri.trim(),
            "scope" to scopes.joinToString(",").ifBlank { "public_profile,email" },
            "state" to state,
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256",
        )
        return buildUrl(oauthDialogUrl, params)
    }

    private fun buildUrl(base: String, params: Map<String, String>): String {
        val query = params.entries.joinToString("&") { (k, v) ->
            "${urlEncode(k)}=${urlEncode(v)}"
        }
        return "$base?$query"
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
}

data class SocialAuthCallbackResult(
    val provider: String,
    val code: String? = null,
    val idToken: String? = null,
    val state: String? = null,
    val userJson: String? = null,
    val error: String? = null,
    val errorDescription: String? = null,
)

fun parseSocialAuthCallbackUri(uriString: String): SocialAuthCallbackResult? {
    val parsed = runCatching { URI(uriString.trim()) }.getOrNull() ?: return null
    val scheme = parsed.scheme?.lowercase() ?: return null
    val host = parsed.host?.lowercase() ?: return null
    if (scheme != "clubpoker" || host != "auth") return null

    val provider = parsed.path
        ?.trim('/')
        ?.substringBefore('/')
        ?.lowercase()
        ?.takeIf { it.isNotEmpty() }
        ?: return null

    val params = linkedMapOf<String, String>()
    fun parseQueryPairs(raw: String?) {
        if (raw.isNullOrBlank()) return
        for (pair in raw.split('&')) {
            if (pair.isBlank()) continue
            val eq = pair.indexOf('=')
            val key = if (eq >= 0) pair.substring(0, eq) else pair
            val value = if (eq >= 0) pair.substring(eq + 1) else ""
            val decodedKey = runCatching { URLDecoder.decode(key, Charsets.UTF_8.name()) }.getOrDefault(key)
            val decodedVal = runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)
            if (decodedKey.isNotBlank() && decodedVal.isNotEmpty()) {
                params[decodedKey] = decodedVal
            }
        }
    }
    parseQueryPairs(parsed.rawQuery)
    parseQueryPairs(parsed.rawFragment)

    return SocialAuthCallbackResult(
        provider = provider,
        code = params["code"],
        idToken = params["id_token"],
        state = params["state"],
        userJson = params["user"],
        error = params["error"],
        errorDescription = params["error_description"] ?: params["error_reason"],
    )
}

fun extractAppleFullName(userJson: String?): String? {
    val raw = userJson?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val obj = runCatching { MiniJson.parseObject(raw) }.getOrNull() ?: return null
    val nameObj = obj.optObjOrNull("name") ?: return null
    val first = nameObj.optStringOrNull("firstName")?.trim().orEmpty()
    val last = nameObj.optStringOrNull("lastName")?.trim().orEmpty()
    return listOf(first, last).filter { it.isNotEmpty() }.joinToString(" ").takeIf { it.isNotEmpty() }
}

class SocialAuthCallbackBus {
    private val _callbacks = MutableSharedFlow<SocialAuthCallbackResult>(extraBufferCapacity = 16)
    private val pendingLock = Any()
    @Volatile
    private var pendingCallback: SocialAuthCallbackResult? = null

    fun clearPending() {
        synchronized(pendingLock) {
            pendingCallback = null
        }
    }

    fun dispatchUri(uriString: String): Boolean {
        val parsed = parseSocialAuthCallbackUri(uriString) ?: return false
        synchronized(pendingLock) {
            pendingCallback = parsed
        }
        _callbacks.tryEmit(parsed)
        return true
    }

    suspend fun awaitCallback(
        expectedProvider: String,
        expectedState: String,
        timeoutMs: Long = 180_000L,
    ): SocialAuthCallbackResult {
        val normalizedProvider = expectedProvider.trim().lowercase()
        val immediate = synchronized(pendingLock) {
            val current = pendingCallback
            if (current != null && current.provider.equals(normalizedProvider, ignoreCase = true)) {
                pendingCallback = null
                current
            } else {
                null
            }
        }

        val callback = immediate ?: withTimeout(timeoutMs) {
            _callbacks.first { it.provider.equals(normalizedProvider, ignoreCase = true) }
        }
        synchronized(pendingLock) {
            if (pendingCallback === callback) {
                pendingCallback = null
            }
        }

        if (callback.state.isNullOrBlank() || callback.state != expectedState) {
            error("OAuth state verification failed. Please try signing in again.")
        }
        if (!callback.error.isNullOrBlank()) {
            val detail = callback.errorDescription?.takeIf { it.isNotBlank() } ?: callback.error
            error("Sign-in cancelled or failed: $detail")
        }
        return callback
    }

    companion object {
        val shared = SocialAuthCallbackBus()
    }
}

interface SocialAuthBrowserLauncher {
    fun launch(url: String)
}

class CustomTabBrowserLauncher(private val context: Context) : SocialAuthBrowserLauncher {
    override fun launch(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            putExtras(
                Bundle().apply {
                    putBinder(EXTRA_CUSTOM_TABS_SESSION, null)
                },
            )
            putExtra(EXTRA_CUSTOM_TABS_SHARE_STATE, 2)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    }

    companion object {
        private const val EXTRA_CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION"
        private const val EXTRA_CUSTOM_TABS_SHARE_STATE = "androidx.browser.customtabs.extra.SHARE_STATE"
    }
}

interface SocialAuthClient {
    suspend fun signInWithGoogle(
        serverUrl: String,
        providers: AuthProvidersResponse,
    ): Result<AuthResponse>

    suspend fun signInWithApple(
        serverUrl: String,
        providers: AuthProvidersResponse,
    ): Result<AuthResponse>

    suspend fun signInWithFacebook(
        serverUrl: String,
        providers: AuthProvidersResponse,
    ): Result<AuthResponse>
}

class DefaultSocialAuthClient(
    private val api: PokerApiClient,
    private val callbackBus: SocialAuthCallbackBus = SocialAuthCallbackBus.shared,
    private val browserLauncher: SocialAuthBrowserLauncher,
    private val credentialGoogleSignIn: suspend (serverClientId: String, nonce: String) -> Result<GoogleSignInPayload>,
) : SocialAuthClient {

    constructor(
        context: Context,
        api: PokerApiClient,
        callbackBus: SocialAuthCallbackBus = SocialAuthCallbackBus.shared,
    ) : this(
        api = api,
        callbackBus = callbackBus,
        browserLauncher = CustomTabBrowserLauncher(context),
        credentialGoogleSignIn = { clientId, nonce ->
            GoogleSignInHelper.signIn(context, serverClientId = clientId, nonce = nonce)
        },
    )

    override suspend fun signInWithGoogle(
        serverUrl: String,
        providers: AuthProvidersResponse,
    ): Result<AuthResponse> = runSuspendCatching {
        val rawNonce = PkceAuthHelper.generateNonce()
        val credentialClientId = providers.google.clientId?.trim()?.takeIf { it.isNotEmpty() }
            ?: BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()

        if (credentialClientId.isNotEmpty()) {
            val credRes = credentialGoogleSignIn(credentialClientId, rawNonce)
            if (credRes.isSuccess) {
                val payload = credRes.getOrThrow()
                return@runSuspendCatching api.googleSignIn(
                    baseUrl = serverUrl,
                    idToken = payload.idToken,
                    displayName = payload.displayName,
                    nonce = rawNonce,
                ).getOrThrow()
            }
            val err = credRes.exceptionOrNull()
            if (err is GoogleSignInCancelledException) {
                throw err
            }
            // Fall through to Custom Tabs OAuth2 PKCE on NoCredentialException / Credential Manager unavailability.
            // Prefer Web clientId (required for HTTPS /v1/auth/google/callback redirect URIs and client_secret exchange).
            val pkceClientId = providers.google.clientId?.trim()?.takeIf { it.isNotEmpty() }
                ?: credentialClientId.takeIf { it.isNotEmpty() }
                ?: providers.google.androidClientId?.trim()?.takeIf { it.isNotEmpty() }
                ?: error("Google Web Client ID is not configured.")
            val redirectUri = providers.google.redirectUri?.trim()?.takeIf { it.isNotEmpty() }
                ?: "${serverUrl.trimEnd('/')}/v1/auth/google/callback"
            return@runSuspendCatching launchGooglePkceFlow(
                serverUrl = serverUrl,
                clientId = pkceClientId,
                redirectUri = redirectUri,
                nonce = rawNonce,
                scopes = providers.google.scopes,
            )
        } else {
            val pkceClientId = providers.google.clientId?.trim()?.takeIf { it.isNotEmpty() }
                ?: providers.google.androidClientId?.trim()?.takeIf { it.isNotEmpty() }
                ?: error(
                    "Google Sign-In is not configured on this server or in local.properties. " +
                        "Add GOOGLE_WEB_CLIENT_ID or configure server Google OAuth credentials.",
                )
            val redirectUri = providers.google.redirectUri?.trim()?.takeIf { it.isNotEmpty() }
                ?: "${serverUrl.trimEnd('/')}/v1/auth/google/callback"
            return@runSuspendCatching launchGooglePkceFlow(
                serverUrl = serverUrl,
                clientId = pkceClientId,
                redirectUri = redirectUri,
                nonce = rawNonce,
                scopes = providers.google.scopes,
            )
        }
    }

    private suspend fun launchGooglePkceFlow(
        serverUrl: String,
        clientId: String,
        redirectUri: String,
        nonce: String,
        scopes: List<String>,
    ): AuthResponse {
        val state = PkceAuthHelper.generateState()
        val codeVerifier = PkceAuthHelper.generateCodeVerifier()
        val challenge = PkceAuthHelper.codeChallengeS256(codeVerifier)
        val authUrl = PkceAuthHelper.buildGoogleAuthorizeUrl(
            clientId = clientId,
            redirectUri = redirectUri,
            state = state,
            codeChallenge = challenge,
            nonce = nonce,
            scopes = scopes,
        )
        callbackBus.clearPending()
        browserLauncher.launch(authUrl)
        val callback = callbackBus.awaitCallback(expectedProvider = "google", expectedState = state)
        val code = callback.code?.trim()?.takeIf { it.isNotEmpty() }
            ?: error("Google OAuth callback did not return an authorization code")
        return api.googleSignIn(
            baseUrl = serverUrl,
            code = code,
            codeVerifier = codeVerifier,
            redirectUri = redirectUri,
            clientId = clientId,
            nonce = nonce,
        ).getOrThrow()
    }

    override suspend fun signInWithApple(
        serverUrl: String,
        providers: AuthProvidersResponse,
    ): Result<AuthResponse> = runSuspendCatching {
        val serviceId = providers.apple.serviceId?.trim()?.takeIf { it.isNotEmpty() }
            ?: error("Sign in with Apple is not configured on this server.")
        val redirectUri = providers.apple.redirectUri?.trim()?.takeIf { it.isNotEmpty() }
            ?: "${serverUrl.trimEnd('/')}/v1/auth/apple/callback"

        val state = PkceAuthHelper.generateState()
        val rawNonce = PkceAuthHelper.generateNonce()
        val hashedNonce = PkceAuthHelper.sha256Hex(rawNonce)
        val authUrl = PkceAuthHelper.buildAppleAuthorizeUrl(
            serviceId = serviceId,
            redirectUri = redirectUri,
            state = state,
            hashedNonce = hashedNonce,
            scopes = providers.apple.scopes,
        )
        callbackBus.clearPending()
        browserLauncher.launch(authUrl)
        val callback = callbackBus.awaitCallback(expectedProvider = "apple", expectedState = state)
        val idToken = callback.idToken?.trim()?.takeIf { it.isNotEmpty() }
        val code = callback.code?.trim()?.takeIf { it.isNotEmpty() }
        if (idToken == null && code == null) {
            error("Apple OAuth callback did not return an authorization code or ID token")
        }
        api.appleSignIn(
            baseUrl = serverUrl,
            idToken = idToken,
            authorizationCode = code,
            redirectUri = redirectUri,
            clientId = serviceId,
            nonce = rawNonce,
            fullName = extractAppleFullName(callback.userJson),
        ).getOrThrow()
    }

    override suspend fun signInWithFacebook(
        serverUrl: String,
        providers: AuthProvidersResponse,
    ): Result<AuthResponse> = runSuspendCatching {
        val appId = providers.facebook.appId?.trim()?.takeIf { it.isNotEmpty() }
            ?: error("Facebook Login is not configured on this server.")
        val redirectUri = providers.facebook.redirectUri?.trim()?.takeIf { it.isNotEmpty() }
            ?: "${serverUrl.trimEnd('/')}/v1/auth/facebook/callback"

        val state = PkceAuthHelper.generateState()
        val codeVerifier = PkceAuthHelper.generateCodeVerifier()
        val challenge = PkceAuthHelper.codeChallengeS256(codeVerifier)
        val authUrl = PkceAuthHelper.buildFacebookAuthorizeUrl(
            appId = appId,
            redirectUri = redirectUri,
            state = state,
            codeChallenge = challenge,
            scopes = providers.facebook.scopes,
        )
        callbackBus.clearPending()
        browserLauncher.launch(authUrl)
        val callback = callbackBus.awaitCallback(expectedProvider = "facebook", expectedState = state)
        val code = callback.code?.trim()?.takeIf { it.isNotEmpty() }
            ?: error("Facebook OAuth callback did not return an authorization code")
        api.facebookSignIn(
            baseUrl = serverUrl,
            code = code,
            codeVerifier = codeVerifier,
            redirectUri = redirectUri,
        ).getOrThrow()
    }
}
