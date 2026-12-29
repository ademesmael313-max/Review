package com.reviewhub.app

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.reviewhub.data.account.GoogleIdTokenProvider
import javax.inject.Inject
import javax.inject.Singleton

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

    override suspend fun getIdToken(): String? {
        val host = activity ?: return null
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) return null

        val manager = CredentialManager.create(host)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = manager.getCredential(host, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                GoogleIdTokenCredential.createFrom(credential.data).id
            } else {
                null
            }
        } catch (error: GetCredentialCancellationException) {
            null
        } catch (error: Exception) {
            null
        }
    }
}
