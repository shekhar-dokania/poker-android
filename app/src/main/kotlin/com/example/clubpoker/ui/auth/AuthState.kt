package com.example.clubpoker.ui.auth

import com.example.clubpoker.data.AuthResponse
import com.example.clubpoker.data.UserSession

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

    fun completeAgeConfirm(state: AuthGateState): Pair<AuthGateState, UserSession?> {
        val target = state.pendingAgeSession ?: return state.copy(loading = false) to null
        val verified = target.copy(ageVerified = true)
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
