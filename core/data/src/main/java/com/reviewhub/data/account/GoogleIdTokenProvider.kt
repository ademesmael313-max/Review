package com.reviewhub.data.account

/**
 * Supplies a Google ID token for Firebase sign-in. The app implements this with Credential
 * Manager (or the platform sign-in it prefers) so `core:data` does not depend on an
 * Activity or a specific Google sign-in SDK.
 */
interface GoogleIdTokenProvider {
    /** @return the ID token, or null when the owner cancelled the consent sheet. */
    suspend fun getIdToken(): String?
}
