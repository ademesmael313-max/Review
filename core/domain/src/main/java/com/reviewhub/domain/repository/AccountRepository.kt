package com.reviewhub.domain.repository

import com.reviewhub.domain.model.BusinessLocation
import com.reviewhub.domain.model.GoogleConnection
import com.reviewhub.domain.model.ReplyState
import com.reviewhub.domain.model.SignInResult
import com.reviewhub.domain.model.SignInUser
import com.reviewhub.domain.model.SyncSummary
import kotlinx.coroutines.flow.Flow

/**
 * Account, Google Business Profile connection and reply lifecycle.
 *
 * Every mutating call goes to the backend, which owns the OAuth tokens, moderation, and the
 * Google API calls. The app never talks to Google directly.
 */
interface AccountRepository {
    fun observeUser(): Flow<SignInUser?>
    suspend fun signInWithGoogle(): SignInResult
    suspend fun signOut()

    fun observeConnection(): Flow<GoogleConnection>

    /** Returns the Google consent URL the owner must open to connect the profile. */
    suspend fun googleAuthUrl(): String

    fun observeLocations(): Flow<List<BusinessLocation>>
    suspend fun refreshLocations(): List<BusinessLocation>
    suspend fun setLocations(locationIds: List<String>): List<BusinessLocation>
    suspend fun syncReviews(): SyncSummary

    fun observeReplyStates(): Flow<List<ReplyState>>
    suspend fun submitReply(reviewId: String, comment: String): ReplyState
    suspend fun updateReply(reviewId: String, comment: String): ReplyState
    suspend fun deleteReply(reviewId: String): ReplyState

    /** Deletes the account, its stored data and the Firebase user. */
    suspend fun deleteAccount()
}
