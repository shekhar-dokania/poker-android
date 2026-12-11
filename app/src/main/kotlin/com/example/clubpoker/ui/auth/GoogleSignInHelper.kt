package com.example.clubpoker.ui.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.clubpoker.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

data class GoogleSignInPayload(
    val idToken: String,
    val displayName: String?,
)

object GoogleSignInHelper {
    suspend fun signIn(context: Context): Result<GoogleSignInPayload> = runCatching {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isEmpty()) {
            error(
                "GOOGLE_WEB_CLIENT_ID is not configured in local.properties yet. " +
                    "Add your Google Cloud Web OAuth Client ID or use Sandbox Quick Login below.",
            )
        }
        val credentialManager = CredentialManager.create(context)
        val googleOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        val result = try {
            credentialManager.getCredential(context = context, request = request)
        } catch (e: GetCredentialCancellationException) {
            error("Google Sign-In cancelled")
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
