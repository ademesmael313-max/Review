package com.reviewhub.app

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.reviewhub.data.account.GoogleIdTokenProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Bridges Credential Manager (which needs an Activity) to [GoogleIdTokenProvider].
 * MainActivity attaches itself in onCreate so sign-in can be triggered from a ViewModel.
 */
@Singleton
class ActivityGoogleIdTokenProvider @Inject constructor() : GoogleIdTokenProvider {

    @Volatile
    private var activity: Activity? = null

    fun attach(activity: Activity) {
        this.activity = activity
    }

    fun detach(activity: Activity) {
        if (this.activity === activity) this.activity = null
    }

    override suspend fun getIdToken(): String? = suspendCancellableCoroutine { continuation ->
        val host = activity
        if (host == null || BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }

        val manager = CredentialManager.create(host)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        manager.getCredential(host, request)
            .addOnSuccessListener { result ->
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    runCatching {
                        continuation.resume(
                            GoogleIdTokenCredential.createFrom(credential.data).id,
                        )
                    }.getOrElse { continuation.resume(null) }
                } else {
                    continuation.resume(null)
                }
            }
            .addOnFailureListener { error ->
                if (error is GetCredentialCancellationException) {
                    continuation.resume(null)
                } else {
                    continuation.resume(null)
                }
            }
    }
}
