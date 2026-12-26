package com.example.clubpoker.ui.auth

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.compositionLocalOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal val LocalBiometricLocked = compositionLocalOf { false }

enum class BiometricLockStatus {
    UNLOCKED,
    LOCKED,
    AUTHENTICATING,
    FAILED,
    DEVICE_UNSECURED,
}

enum class BiometricAvailability {
    AVAILABLE,
    NO_CREDENTIAL_ENROLLED,
    TEMPORARILY_UNAVAILABLE,
}

sealed interface BiometricPromptResult {
    data object Succeeded : BiometricPromptResult
    data object Cancelled : BiometricPromptResult
    data class Failed(val message: String, val isLockout: Boolean = false) : BiometricPromptResult
    data object DeviceUnsecured : BiometricPromptResult
}

interface BiometricAuthenticator {
    fun checkAvailability(): BiometricAvailability
    fun authenticate(
        title: String,
        subtitle: String,
        onResult: (BiometricPromptResult) -> Unit,
    )
}

data class BiometricLockState(
    val isAuthenticated: Boolean = false,
    val isEnabled: Boolean = true,
    val status: BiometricLockStatus = BiometricLockStatus.UNLOCKED,
    val errorMessage: String? = null,
    val isConfirmingDisable: Boolean = false,
    val disableErrorMessage: String? = null,
) {
    val isBlocking: Boolean
        get() = isAuthenticated && isEnabled && status != BiometricLockStatus.UNLOCKED
}

class BiometricLockController(
    initialAuthenticator: BiometricAuthenticator,
    initialAuthenticated: Boolean,
    initialEnabled: Boolean = true,
    private val lockTimeoutMs: Long = DEFAULT_LOCK_TIMEOUT_MS,
    private val nowElapsedMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val promptTitle: String = "Unlock Ace Kicker",
    private val promptSubtitle: String = "Verify your identity to continue",
) {
    private var authenticator: BiometricAuthenticator? = initialAuthenticator
    private var isSplashVisible: Boolean = initialAuthenticated && initialEnabled
    private var isInForeground: Boolean = false
    private var backgroundedAtMs: Long? = null
    private var authAttemptToken: Long = 0L
    private var disableAttemptToken: Long = 0L

    private val _state = MutableStateFlow(
        BiometricLockState(
            isAuthenticated = initialAuthenticated,
            isEnabled = initialEnabled,
            status = if (initialAuthenticated && initialEnabled) BiometricLockStatus.LOCKED else BiometricLockStatus.UNLOCKED,
            errorMessage = null,
        ),
    )
    val state: StateFlow<BiometricLockState> = _state.asStateFlow()

    fun bindAuthenticator(authenticator: BiometricAuthenticator) {
        this.authenticator = authenticator
    }

    fun unbindAuthenticator(expected: BiometricAuthenticator? = null) {
        if (expected != null && this.authenticator !== expected) return
        this.authenticator = null
        val current = _state.value
        if (current.status == BiometricLockStatus.AUTHENTICATING) {
            authAttemptToken++
            _state.value = current.copy(status = BiometricLockStatus.LOCKED)
        }
        if (current.isConfirmingDisable) {
            disableAttemptToken++
            _state.value = _state.value.copy(isConfirmingDisable = false)
        }
    }

    fun setSplashVisible(visible: Boolean) {
        isSplashVisible = visible
        if (!visible) {
            triggerAuthenticationIfNeeded()
        }
    }

    fun setEnabled(enabled: Boolean) {
        val current = _state.value
        if (current.isEnabled == enabled) return
        if (!enabled) {
            authAttemptToken++
            disableAttemptToken++
            backgroundedAtMs = null
            _state.value = current.copy(
                isEnabled = false,
                status = BiometricLockStatus.UNLOCKED,
                errorMessage = null,
                isConfirmingDisable = false,
                disableErrorMessage = null,
            )
        } else {
            disableAttemptToken++
            // Keep the current active session unlocked; lock applies on next cold launch or background timeout.
            _state.value = current.copy(
                isEnabled = true,
                isConfirmingDisable = false,
                disableErrorMessage = null,
            )
        }
    }

    fun clearDisableError() {
        if (_state.value.disableErrorMessage != null) {
            _state.value = _state.value.copy(disableErrorMessage = null)
        }
    }

    fun requestEnable(onEnabled: () -> Unit) {
        val current = _state.value
        if (current.isEnabled) {
            onEnabled()
            return
        }
        if (current.isConfirmingDisable || current.status == BiometricLockStatus.AUTHENTICATING) {
            return
        }
        val auth = authenticator ?: run {
            _state.value = current.copy(
                disableErrorMessage = "Authentication unavailable. Please try again.",
            )
            return
        }
        when (auth.checkAvailability()) {
            BiometricAvailability.NO_CREDENTIAL_ENROLLED -> {
                _state.value = current.copy(
                    disableErrorMessage = "Set a device passcode or biometric lock in Settings first.",
                )
            }
            BiometricAvailability.TEMPORARILY_UNAVAILABLE -> {
                _state.value = current.copy(
                    disableErrorMessage = "Biometrics temporarily unavailable. Try again.",
                )
            }
            BiometricAvailability.AVAILABLE -> {
                setEnabled(true)
                onEnabled()
            }
        }
    }

    fun requestDisable(onDisabled: () -> Unit) {
        val current = _state.value
        if (!current.isEnabled) {
            onDisabled()
            return
        }
        if (current.isConfirmingDisable || current.status == BiometricLockStatus.AUTHENTICATING) {
            return
        }
        val auth = authenticator ?: run {
            _state.value = current.copy(
                disableErrorMessage = "Authentication unavailable. Please try again.",
            )
            return
        }
        when (auth.checkAvailability()) {
            BiometricAvailability.NO_CREDENTIAL_ENROLLED -> {
                setEnabled(false)
                onDisabled()
                return
            }
            BiometricAvailability.TEMPORARILY_UNAVAILABLE -> {
                _state.value = current.copy(
                    disableErrorMessage = "Biometrics temporarily unavailable. Try again.",
                )
                return
            }
            BiometricAvailability.AVAILABLE -> Unit
        }

        val token = ++disableAttemptToken
        _state.value = current.copy(
            isConfirmingDisable = true,
            disableErrorMessage = null,
        )
        auth.authenticate(
            title = "Disable Biometric App Lock",
            subtitle = "Verify your identity to turn off app lock",
        ) { result ->
            if (token != disableAttemptToken) return@authenticate
            val latest = _state.value
            if (!latest.isConfirmingDisable) return@authenticate
            when (result) {
                BiometricPromptResult.Succeeded,
                BiometricPromptResult.DeviceUnsecured -> {
                    authAttemptToken++
                    backgroundedAtMs = null
                    _state.value = latest.copy(
                        isEnabled = false,
                        status = BiometricLockStatus.UNLOCKED,
                        errorMessage = null,
                        isConfirmingDisable = false,
                        disableErrorMessage = null,
                    )
                    onDisabled()
                }
                BiometricPromptResult.Cancelled -> {
                    _state.value = latest.copy(
                        isConfirmingDisable = false,
                        disableErrorMessage = "Authentication required to disable Biometric App Lock.",
                    )
                }
                is BiometricPromptResult.Failed -> {
                    _state.value = latest.copy(
                        isConfirmingDisable = false,
                        disableErrorMessage = result.message,
                    )
                }
            }
        }
    }

    fun onAppForegrounded() {
        isInForeground = true
        val current = _state.value
        if (!current.isAuthenticated || !current.isEnabled) return
        if (current.status == BiometricLockStatus.AUTHENTICATING || current.isConfirmingDisable) return

        when (current.status) {
            BiometricLockStatus.UNLOCKED -> {
                val bgAt = backgroundedAtMs ?: return
                backgroundedAtMs = null
                val elapsed = (nowElapsedMs() - bgAt).coerceAtLeast(0L)
                if (elapsed >= lockTimeoutMs) {
                    _state.value = current.copy(
                        status = BiometricLockStatus.LOCKED,
                        errorMessage = null,
                    )
                    triggerAuthenticationIfNeeded()
                }
            }
            BiometricLockStatus.LOCKED -> {
                triggerAuthenticationIfNeeded()
            }
            BiometricLockStatus.DEVICE_UNSECURED -> {
                val auth = authenticator ?: return
                if (auth.checkAvailability() != BiometricAvailability.NO_CREDENTIAL_ENROLLED) {
                    _state.value = current.copy(
                        status = BiometricLockStatus.LOCKED,
                        errorMessage = null,
                    )
                    triggerAuthenticationIfNeeded()
                }
            }
            BiometricLockStatus.FAILED -> Unit
            BiometricLockStatus.AUTHENTICATING -> Unit
        }
    }

    fun onAppBackgrounded() {
        isInForeground = false
        val current = _state.value
        if (!current.isAuthenticated || !current.isEnabled) return
        if (current.status == BiometricLockStatus.AUTHENTICATING || current.isConfirmingDisable) return
        if (current.status == BiometricLockStatus.UNLOCKED && backgroundedAtMs == null) {
            backgroundedAtMs = nowElapsedMs()
        }
    }

    fun onInteractiveLoginCompleted() {
        authAttemptToken++
        backgroundedAtMs = null
        _state.value = BiometricLockState(
            isAuthenticated = true,
            isEnabled = _state.value.isEnabled,
            status = BiometricLockStatus.UNLOCKED,
            errorMessage = null,
        )
    }

    fun onLoggedOut() {
        authAttemptToken++
        disableAttemptToken++
        backgroundedAtMs = null
        _state.value = BiometricLockState(
            isAuthenticated = false,
            isEnabled = _state.value.isEnabled,
            status = BiometricLockStatus.UNLOCKED,
            errorMessage = null,
            isConfirmingDisable = false,
            disableErrorMessage = null,
        )
    }

    fun syncAuthenticatedSession(isAuthenticated: Boolean) {
        val current = _state.value
        if (current.isAuthenticated == isAuthenticated) return
        if (!isAuthenticated) {
            onLoggedOut()
        } else {
            authAttemptToken++
            backgroundedAtMs = null
            _state.value = BiometricLockState(
                isAuthenticated = true,
                isEnabled = current.isEnabled,
                status = if (current.isEnabled) BiometricLockStatus.LOCKED else BiometricLockStatus.UNLOCKED,
                errorMessage = null,
            )
            triggerAuthenticationIfNeeded()
        }
    }

    fun triggerAuthenticationIfNeeded() {
        val current = _state.value
        if (!current.isAuthenticated || !current.isEnabled || isSplashVisible || !isInForeground) return
        if (current.status != BiometricLockStatus.LOCKED) return
        startAuthentication()
    }

    fun retryUnlock() {
        val current = _state.value
        if (!current.isAuthenticated || !current.isEnabled) return
        if (current.status == BiometricLockStatus.UNLOCKED ||
            current.status == BiometricLockStatus.AUTHENTICATING
        ) return
        startAuthentication()
    }

    private fun startAuthentication() {
        val auth = authenticator ?: return
        when (auth.checkAvailability()) {
            BiometricAvailability.NO_CREDENTIAL_ENROLLED -> {
                _state.value = _state.value.copy(
                    status = BiometricLockStatus.DEVICE_UNSECURED,
                    errorMessage = DEVICE_UNSECURED_MESSAGE,
                )
                return
            }
            BiometricAvailability.TEMPORARILY_UNAVAILABLE -> {
                _state.value = _state.value.copy(
                    status = BiometricLockStatus.FAILED,
                    errorMessage = "Biometric hardware is temporarily unavailable. Tap Unlock to try again.",
                )
                return
            }
            BiometricAvailability.AVAILABLE -> Unit
        }

        val token = ++authAttemptToken
        _state.value = _state.value.copy(
            status = BiometricLockStatus.AUTHENTICATING,
            errorMessage = null,
        )

        auth.authenticate(
            title = promptTitle,
            subtitle = promptSubtitle,
        ) { result ->
            if (token != authAttemptToken) return@authenticate
            val latest = _state.value
            if (!latest.isAuthenticated || latest.status != BiometricLockStatus.AUTHENTICATING) {
                return@authenticate
            }
            when (result) {
                BiometricPromptResult.Succeeded -> {
                    backgroundedAtMs = null
                    _state.value = latest.copy(
                        status = BiometricLockStatus.UNLOCKED,
                        errorMessage = null,
                    )
                }
                BiometricPromptResult.Cancelled -> {
                    _state.value = latest.copy(
                        status = BiometricLockStatus.FAILED,
                        errorMessage = "Authentication cancelled. Tap Unlock to try again.",
                    )
                }
                is BiometricPromptResult.Failed -> {
                    _state.value = latest.copy(
                        status = BiometricLockStatus.FAILED,
                        errorMessage = result.message,
                    )
                }
                BiometricPromptResult.DeviceUnsecured -> {
                    _state.value = latest.copy(
                        status = BiometricLockStatus.DEVICE_UNSECURED,
                        errorMessage = DEVICE_UNSECURED_MESSAGE,
                    )
                }
            }
        }
    }

    companion object {
        const val DEFAULT_LOCK_TIMEOUT_MS = 60_000L
        const val DEVICE_UNSECURED_MESSAGE =
            "Device Lock Required — Set a device passcode or biometric lock in Settings to protect your Ace Kicker session."
    }
}

class BiometricLockViewModel(
    initialAuthenticator: BiometricAuthenticator,
    initialAuthenticated: Boolean,
    initialEnabled: Boolean = true,
    lockTimeoutMs: Long = BiometricLockController.DEFAULT_LOCK_TIMEOUT_MS,
    nowElapsedMs: () -> Long = { SystemClock.elapsedRealtime() },
) : ViewModel() {
    val controller: BiometricLockController = BiometricLockController(
        initialAuthenticator = initialAuthenticator,
        initialAuthenticated = initialAuthenticated,
        initialEnabled = initialEnabled,
        lockTimeoutMs = lockTimeoutMs,
        nowElapsedMs = nowElapsedMs,
    )

    override fun onCleared() {
        controller.unbindAuthenticator()
        super.onCleared()
    }

    companion object {
        fun factory(
            authenticator: BiometricAuthenticator,
            initialAuthenticated: Boolean,
            initialEnabled: Boolean = true,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return BiometricLockViewModel(
                    initialAuthenticator = authenticator,
                    initialAuthenticated = initialAuthenticated,
                    initialEnabled = initialEnabled,
                ) as T
            }
        }
    }
}

class AndroidBiometricAuthenticator(
    private val activity: FragmentActivity,
) : BiometricAuthenticator {

    private var pendingCallback: ((BiometricPromptResult) -> Unit)? = null

    private val promptCallback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            val cb = pendingCallback
            pendingCallback = null
            cb?.invoke(BiometricPromptResult.Succeeded)
        }

        override fun onAuthenticationFailed() {
            // Keep BiometricPrompt active so user can retry or fall back to device PIN/pattern/password.
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            val cb = pendingCallback
            pendingCallback = null
            val mapped = when (errorCode) {
                BiometricPrompt.ERROR_USER_CANCELED,
                BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                BiometricPrompt.ERROR_CANCELED -> BiometricPromptResult.Cancelled
                BiometricPrompt.ERROR_NO_BIOMETRICS,
                BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> {
                    if (!isDeviceSecure()) {
                        BiometricPromptResult.DeviceUnsecured
                    } else {
                        BiometricPromptResult.Failed("Authentication unavailable. Tap Unlock to try again.")
                    }
                }
                BiometricPrompt.ERROR_LOCKOUT,
                BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricPromptResult.Failed(
                    message = "Too many biometric attempts. Tap Unlock to verify with your device passcode.",
                    isLockout = true,
                )
                else -> BiometricPromptResult.Failed("Authentication unavailable. Tap Unlock to try again.")
            }
            cb?.invoke(mapped)
        }
    }

    private val biometricPrompt: BiometricPrompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        promptCallback,
    )

    fun detach() {
        pendingCallback = null
    }

    private fun isDeviceSecure(): Boolean {
        val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return keyguard?.isDeviceSecure == true
    }

    override fun checkAvailability(): BiometricAvailability {
        val canAuth = BiometricManager.from(activity).canAuthenticate(ALLOWED_AUTHENTICATORS)
        val secure = isDeviceSecure()
        return when (canAuth) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> {
                if (secure) BiometricAvailability.AVAILABLE
                else BiometricAvailability.NO_CREDENTIAL_ENROLLED
            }
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> {
                BiometricAvailability.TEMPORARILY_UNAVAILABLE
            }
            else -> {
                if (secure) BiometricAvailability.AVAILABLE
                else BiometricAvailability.TEMPORARILY_UNAVAILABLE
            }
        }
    }

    override fun authenticate(
        title: String,
        subtitle: String,
        onResult: (BiometricPromptResult) -> Unit,
    ) {
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            onResult(BiometricPromptResult.Failed("Authentication unavailable. Tap Unlock to try again."))
            return
        }
        pendingCallback = onResult
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()
        try {
            biometricPrompt.authenticate(promptInfo)
        } catch (_: Throwable) {
            val cb = pendingCallback
            pendingCallback = null
            cb?.invoke(
                if (!isDeviceSecure()) {
                    BiometricPromptResult.DeviceUnsecured
                } else {
                    BiometricPromptResult.Failed("Authentication unavailable. Tap Unlock to try again.")
                },
            )
        }
    }

    companion object {
        const val ALLOWED_AUTHENTICATORS: Int =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }
}

fun openDeviceSecuritySettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val enrollIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
            putExtra(
                Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                AndroidBiometricAuthenticator.ALLOWED_AUTHENTICATORS,
            )
        }
        val launched = runCatching {
            context.startActivity(enrollIntent)
            true
        }.getOrDefault(false)
        if (launched) return
    }
    runCatching {
        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
