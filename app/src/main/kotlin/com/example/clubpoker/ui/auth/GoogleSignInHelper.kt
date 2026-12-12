package com.example.clubpoker.ui.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.clubpoker.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

data class GoogleSignInPayload(
    val idToken: String,
    val displayName: String?,
)

class GoogleSignInCancelledException(message: String) : IllegalStateException(message)

class GoogleNoCredentialException(message: String) : IllegalStateException(message)

object GoogleSignInHelper {
    suspend fun signIn(
        context: Context,
        serverClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID,
        nonce: String? = null,
    ): Result<GoogleSignInPayload> = runCatching {
        val webClientId = serverClientId.trim()
        if (webClientId.isEmpty()) {
            throw GoogleNoCredentialException(
                "Google Web Client ID is not configured yet. " +
                    "Add your Google Cloud Web OAuth Client ID or use Sandbox Quick Login below.",
            )
        }
        val credentialManager = CredentialManager.create(context)
        val googleOptionBuilder = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
        if (!nonce.isNullOrBlank()) {
            googleOptionBuilder.setNonce(nonce.trim())
        }
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOptionBuilder.build())
            .build()

        val result = try {
            credentialManager.getCredential(context = context, request = request)
        } catch (_: GetCredentialCancellationException) {
            throw GoogleSignInCancelledException("Google Sign-In cancelled")
        } catch (e: NoCredentialException) {
            throw GoogleNoCredentialException(e.message ?: "No Google credentials available")
        } catch (e: GetCredentialException) {
            throw GoogleNoCredentialException(e.message ?: "Google Credential Manager unavailable")
        }

        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            GoogleSignInPayload(
                idToken = googleCred.idToken,
                displayName = googleCred.displayName,
            )
        } else {
            error("Unexpected credential type: ${credential.type}")
        }
    }
}
