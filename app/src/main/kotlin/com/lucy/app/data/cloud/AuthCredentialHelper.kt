package com.lucy.app.data.cloud

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.lucy.app.BuildConfig
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult

/**
 * Resolves a Google ID Token using AndroidX Credential Manager and the Web Client ID
 * generated from `app/google-services.json` (`R.string.default_web_client_id`).
 */
object AuthCredentialHelper {
    private const val TAG = "AuthCredentialHelper"

    suspend fun fetchGoogleIdToken(activity: Activity): AppResult<String> {
        val webClientId = resolveWebClientId(activity)
            ?: run {
                logDebugFailure("resolveWebClientId", IllegalStateException("Missing default_web_client_id string resource"))
                return AppResult.Failure(
                    AppError.Validation(
                        "Google Sign-In is not configured for this build.",
                    ),
                )
            }

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(
                request = request,
                context = activity,
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleIdTokenCredential.idToken.trim()
                if (idToken.isEmpty()) {
                    AppResult.Failure(AppError.Validation("Google Sign-In returned an empty credential. Please try again."))
                } else {
                    AppResult.Success(idToken)
                }
            } else {
                logDebugFailure(
                    "fetchGoogleIdToken",
                    IllegalStateException("Unexpected credential type: ${credential.type}"),
                )
                AppResult.Failure(AppError.Validation("Unexpected Google credential response received."))
            }
        } catch (t: Throwable) {
            logDebugFailure("fetchGoogleIdToken", t)
            AppResult.Failure(mapGoogleCredentialThrowable(t))
        }
    }

    internal fun mapGoogleCredentialThrowable(t: Throwable): AppError =
        when (t) {
            is GetCredentialCancellationException ->
                AppError.Validation("Google Sign-In was cancelled.")
            is NoCredentialException -> {
                val detail = (t.errorMessage?.toString() ?: t.message).orEmpty()
                if (looksLikeConfigurationError(detail)) {
                    AppError.Persistence(
                        "Google Sign-In is not configured for this app signing key or OAuth client in Firebase.",
                    )
                } else {
                    AppError.Validation(
                        "No Google account is signed in on this device or Google Sign-In is unavailable.",
                    )
                }
            }
            is GetCredentialProviderConfigurationException ->
                AppError.Persistence(
                    "Google Sign-In provider is unavailable on this device. Update Google Play services and try again.",
                )
            is GetCredentialUnsupportedException ->
                AppError.Persistence("Google Sign-In is not supported on this device.")
            is GetCredentialInterruptedException ->
                AppError.Persistence("Google Sign-In was interrupted. Please try again.")
            is GoogleIdTokenParsingException ->
                AppError.Validation("Google Sign-In returned an invalid credential. Please try again.")
            is GetCredentialCustomException ->
                mapCredentialDetailMessage(t.errorMessage?.toString() ?: t.message)
            is GetCredentialException ->
                mapCredentialDetailMessage(t.errorMessage?.toString() ?: t.message)
            else ->
                mapCredentialDetailMessage(t.message)
        }

    private fun mapCredentialDetailMessage(rawMessage: String?): AppError {
        val detail = rawMessage.orEmpty()
        return when {
            looksLikeConfigurationError(detail) -> AppError.Persistence(
                "Google Sign-In configuration check failed for this build. Verify Firebase Android OAuth and SHA certificates.",
            )
            detail.contains("network", ignoreCase = true) ||
                detail.contains("timeout", ignoreCase = true) -> AppError.Persistence(
                "Network unavailable during Google Sign-In. Check your connection and try again.",
            )
            else -> AppError.Persistence(
                "Google Sign-In could not be completed on this device. Please try again.",
            )
        }
    }

    private fun looksLikeConfigurationError(detail: String): Boolean {
        val lower = detail.lowercase()
        return lower.contains("developer_error") ||
            lower.contains("sha-1") ||
            lower.contains("sha1") ||
            lower.contains("sha-256") ||
            lower.contains("28444") ||
            lower.contains("[10]") ||
            lower.contains("status code: 10") ||
            lower.contains("reauth") && lower.contains("16") ||
            lower.contains("not registered") ||
            lower.contains("client_id")
    }

    private fun logDebugFailure(stage: String, t: Throwable) {
        if (!BuildConfig.DEBUG) return
        val detail = when (t) {
            is GetCredentialException -> "${t.type}: ${t.errorMessage ?: t.message}"
            else -> t.message
        }?.take(240) ?: "no message"
        runCatching {
            Log.w(TAG, "$stage failed [${t::class.java.simpleName}]: $detail")
        }
    }

    private fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName,
        )
        if (resId == 0) return null
        return context.getString(resId).trim().takeIf { it.isNotEmpty() }
    }
}
