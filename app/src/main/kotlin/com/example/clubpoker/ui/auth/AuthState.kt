package com.example.clubpoker.ui.auth

import com.example.clubpoker.data.AuthResponse
import com.example.clubpoker.data.PhoneOtpDispatchResponse
import com.example.clubpoker.data.PhoneProviderConfig
import com.example.clubpoker.data.UserSession
import com.example.clubpoker.data.extractPhoneCallingCode
import com.example.clubpoker.data.maskPhoneE164
import com.example.clubpoker.data.normalizeE164Phone

data class PhoneCountryOption(
    val callingCode: String,
    val name: String,
    val flag: String,
) {
    val dialPrefix: String get() = "+$callingCode"
}

val DEFAULT_PHONE_COUNTRY_OPTIONS: List<PhoneCountryOption> = listOf(
    PhoneCountryOption(callingCode = "1", name = "United States / Canada", flag = "🇺🇸"),
    PhoneCountryOption(callingCode = "91", name = "India", flag = "🇮🇳"),
    PhoneCountryOption(callingCode = "44", name = "United Kingdom", flag = "🇬🇧"),
    PhoneCountryOption(callingCode = "61", name = "Australia", flag = "🇦🇺"),
    PhoneCountryOption(callingCode = "65", name = "Singapore", flag = "🇸🇬"),
    PhoneCountryOption(callingCode = "971", name = "UAE", flag = "🇦🇪"),
    PhoneCountryOption(callingCode = "49", name = "Germany", flag = "🇩🇪"),
    PhoneCountryOption(callingCode = "33", name = "France", flag = "🇫🇷"),
    PhoneCountryOption(callingCode = "81", name = "Japan", flag = "🇯🇵"),
    PhoneCountryOption(callingCode = "55", name = "Brazil", flag = "🇧🇷"),
    PhoneCountryOption(callingCode = "852", name = "Hong Kong", flag = "🇭🇰"),
    PhoneCountryOption(callingCode = "353", name = "Ireland", flag = "🇮🇪"),
)

enum class PhoneAuthStep {
    ENTER_PHONE,
    ENTER_CODE,
}

data class PhoneAuthState(
    val step: PhoneAuthStep = PhoneAuthStep.ENTER_PHONE,
    val selectedCountry: PhoneCountryOption = DEFAULT_PHONE_COUNTRY_OPTIONS.first(),
    val userSelectedCountry: Boolean = false,
    val phoneInput: String = "",
    val submittedE164: String = "",
    val maskedPhone: String = "",
    val otpCode: String = "",
    val otpLength: Int = 6,
    val resendDeadlineElapsedMs: Long? = null,
    val loading: Boolean = false,
    val errorMessage: String? = null,
)

object PhoneAuthReducer {
    fun availableCountries(config: PhoneProviderConfig): List<PhoneCountryOption> {
        val allowed = config.allowedCountryCodes
            .map { it.trim().trimStart('+') }
            .filter { it.isNotEmpty() }
            .distinct()

        val baseList = if (allowed.isEmpty()) {
            DEFAULT_PHONE_COUNTRY_OPTIONS
        } else {
            val byCode = DEFAULT_PHONE_COUNTRY_OPTIONS.associateBy { it.callingCode }
            allowed.map { code ->
                byCode[code] ?: PhoneCountryOption(
                    callingCode = code,
                    name = "Region +$code",
                    flag = "🌐",
                )
            }
        }

        val filtered = baseList.filter { option ->
            config.indiaDltEnabled || option.callingCode != "91"
        }
        return if (filtered.isNotEmpty()) {
            filtered
        } else {
            listOf(DEFAULT_PHONE_COUNTRY_OPTIONS.first())
        }
    }

    fun defaultCountry(
        config: PhoneProviderConfig,
        available: List<PhoneCountryOption> = availableCountries(config),
    ): PhoneCountryOption {
        val preferred = config.defaultCountryCode.trim().trimStart('+').ifEmpty { "1" }
        return available.firstOrNull { it.callingCode == preferred }
            ?: available.firstOrNull { it.callingCode == "1" }
            ?: available.first()
    }

    fun syncProviderConfig(
        state: PhoneAuthState,
        config: PhoneProviderConfig,
    ): PhoneAuthState {
        val available = availableCountries(config)
        val currentAllowed = available.firstOrNull { it.callingCode == state.selectedCountry.callingCode }
        val nextCountry = if (!state.userSelectedCountry || currentAllowed == null) {
            defaultCountry(config, available)
        } else {
            currentAllowed
        }
        return state.copy(
            selectedCountry = nextCountry,
            otpLength = config.otpLength.coerceIn(4, 10),
        )
    }

    fun resetForServerChange(config: PhoneProviderConfig = PhoneProviderConfig()): PhoneAuthState =
        PhoneAuthState(
            selectedCountry = defaultCountry(config),
            otpLength = config.otpLength.coerceIn(4, 10),
        )

    fun composeE164(selectedCountryCode: String, rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith('+')) {
            return normalizeE164Phone(trimmed)
        }
        val cleanCode = selectedCountryCode.trim().trimStart('+')
        if (cleanCode.isEmpty() || !cleanCode.all { it in '0'..'9' }) return null
        val cleanedNational = buildString(trimmed.length) {
            for (ch in trimmed) {
                when {
                    ch == ' ' || ch == '-' || ch == '(' || ch == ')' -> continue
                    ch in '0'..'9' -> append(ch)
                    else -> return null
                }
            }
        }
        if (cleanedNational.isEmpty()) return null
        return normalizeE164Phone("+$cleanCode$cleanedNational")
    }

    fun validateForRequest(
        state: PhoneAuthState,
        config: PhoneProviderConfig,
    ): Pair<String?, String?> {
        val e164 = composeE164(state.selectedCountry.callingCode, state.phoneInput)
            ?: return null to "Please enter a valid phone number."
        val cc = extractPhoneCallingCode(e164)
        if (!config.indiaDltEnabled && (e164.startsWith("+91") || cc == "91")) {
            return null to "SMS verification is not currently available for +91 numbers."
        }
        val allowed = config.allowedCountryCodes.map { it.trim().trimStart('+') }.filter { it.isNotEmpty() }
        if (allowed.isNotEmpty() && (cc == null || cc !in allowed)) {
            return null to "SMS verification is not currently available for this region."
        }
        return e164 to null
    }

    fun onCountrySelected(state: PhoneAuthState, country: PhoneCountryOption): PhoneAuthState =
        state.copy(
            selectedCountry = country,
            userSelectedCountry = true,
            errorMessage = null,
        )

    fun onPhoneInputChanged(state: PhoneAuthState, input: String): PhoneAuthState =
        state.copy(
            phoneInput = input,
            errorMessage = null,
        )

    fun onOtpChanged(state: PhoneAuthState, input: String): PhoneAuthState {
        val digitsOnly = input.filter { it in '0'..'9' }.take(state.otpLength.coerceIn(4, 10))
        return state.copy(
            otpCode = digitsOnly,
            errorMessage = null,
        )
    }

    fun startRequestCode(state: PhoneAuthState): PhoneAuthState =
        state.copy(loading = true, errorMessage = null)

    fun completeRequestCode(
        state: PhoneAuthState,
        e164: String,
        response: PhoneOtpDispatchResponse,
        nowElapsedMs: Long,
    ): PhoneAuthState {
        val cooldownMs = response.resendCooldownSecs.coerceAtLeast(1L) * 1000L
        val masked = response.phoneMasked.takeIf { it.isNotBlank() } ?: maskPhoneE164(e164)
        return state.copy(
            step = PhoneAuthStep.ENTER_CODE,
            submittedE164 = e164,
            maskedPhone = masked,
            otpCode = "",
            resendDeadlineElapsedMs = nowElapsedMs + cooldownMs,
            loading = false,
            errorMessage = null,
        )
    }

    fun failRequestCode(
        state: PhoneAuthState,
        message: String,
        retryAfterSecs: Long? = null,
        nowElapsedMs: Long = 0L,
    ): PhoneAuthState {
        val nextDeadline = if (retryAfterSecs != null && retryAfterSecs > 0L && nowElapsedMs > 0L) {
            nowElapsedMs + retryAfterSecs * 1000L
        } else {
            state.resendDeadlineElapsedMs
        }
        return state.copy(
            loading = false,
            resendDeadlineElapsedMs = nextDeadline,
            errorMessage = message,
        )
    }

    fun startVerifyCode(state: PhoneAuthState): PhoneAuthState =
        state.copy(loading = true, errorMessage = null)

    fun failVerifyCode(state: PhoneAuthState, message: String): PhoneAuthState =
        state.copy(loading = false, errorMessage = message)

    fun completeVerifyCode(state: PhoneAuthState): PhoneAuthState =
        state.copy(loading = false, errorMessage = null)

    fun changeNumber(state: PhoneAuthState): PhoneAuthState =
        state.copy(
            step = PhoneAuthStep.ENTER_PHONE,
            otpCode = "",
            loading = false,
            errorMessage = null,
        )

    fun remainingResendSecs(state: PhoneAuthState, nowElapsedMs: Long): Int {
        val deadline = state.resendDeadlineElapsedMs ?: return 0
        val diff = deadline - nowElapsedMs
        if (diff <= 0L) return 0
        return ((diff + 999L) / 1000L).toInt().coerceAtLeast(0)
    }
}

/**
 * Pure-Kotlin state machine for Auth & mandatory 18+ Age Gate transitions,
 * enabling deterministic JVM unit testing without Compose runtime dependencies.
 */
data class AuthGateState(
    val loading: Boolean = false,
    val errorMessage: String? = null,
    val pendingAgeSession: UserSession? = null,
    val ageDialogError: String? = null,
)

sealed interface AuthOutcome {
    data class Authenticated(val session: UserSession) : AuthOutcome
    data class RequireAgeGate(val state: AuthGateState) : AuthOutcome
}

object AuthFlowReducer {
    fun handleAuthResponse(
        normalizedServerUrl: String,
        auth: AuthResponse,
    ): AuthOutcome {
        val session = UserSession(
            serverUrl = normalizedServerUrl,
            accessToken = auth.accessToken,
            userId = auth.userId,
            displayName = auth.displayName,
            ageVerified = auth.ageVerified,
            avatarId = auth.avatarId,
            refreshToken = auth.refreshToken,
            expiresAtSecs = auth.expiresAtSecs,
            refreshExpiresAtSecs = auth.refreshExpiresAtSecs,
            sessionId = auth.sessionId,
            provider = auth.provider,
        )
        return if (session.ageVerified) {
            AuthOutcome.Authenticated(session)
        } else {
            AuthOutcome.RequireAgeGate(
                AuthGateState(
                    loading = false,
                    errorMessage = null,
                    pendingAgeSession = session,
                    ageDialogError = null,
                ),
            )
        }
    }

    fun startAgeConfirm(state: AuthGateState): AuthGateState =
        state.copy(loading = true, ageDialogError = null)

    fun completeAgeConfirm(state: AuthGateState): Pair<AuthGateState, UserSession?> =
        completeAgeConfirm(state, refreshedAuth = null)

    fun completeAgeConfirm(
        state: AuthGateState,
        refreshedAuth: AuthResponse?,
    ): Pair<AuthGateState, UserSession?> {
        val target = state.pendingAgeSession ?: return state.copy(loading = false) to null
        val verified = if (refreshedAuth != null) {
            target.copy(
                accessToken = refreshedAuth.accessToken,
                userId = refreshedAuth.userId,
                displayName = refreshedAuth.displayName,
                ageVerified = true,
                avatarId = refreshedAuth.avatarId ?: target.avatarId,
                refreshToken = refreshedAuth.refreshToken ?: target.refreshToken,
                expiresAtSecs = refreshedAuth.expiresAtSecs ?: target.expiresAtSecs,
                refreshExpiresAtSecs = refreshedAuth.refreshExpiresAtSecs ?: target.refreshExpiresAtSecs,
                sessionId = refreshedAuth.sessionId ?: target.sessionId,
                provider = refreshedAuth.provider ?: target.provider,
            )
        } else {
            target.copy(ageVerified = true)
        }
        return state.copy(
            loading = false,
            pendingAgeSession = null,
            ageDialogError = null,
        ) to verified
    }

    fun failAgeConfirm(state: AuthGateState, message: String?): AuthGateState =
        state.copy(
            loading = false,
            ageDialogError = message?.takeIf { it.isNotBlank() }
                ?: "Age confirmation failed. Please try again.",
        )

    fun cancelAgeGate(state: AuthGateState): AuthGateState =
        state.copy(
            loading = false,
            pendingAgeSession = null,
            ageDialogError = null,
        )
}
