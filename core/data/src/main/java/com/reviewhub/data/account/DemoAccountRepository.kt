package com.reviewhub.data.account

import com.reviewhub.domain.model.BusinessLocation
import com.reviewhub.domain.model.GoogleConnection
import com.reviewhub.domain.model.ReplyState
import com.reviewhub.domain.model.ReplyStatus
import com.reviewhub.domain.model.SignInResult
import com.reviewhub.domain.model.SignInUser
import com.reviewhub.domain.model.SyncSummary
import com.reviewhub.domain.repository.AccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline stand-in for [AccountRepository]. It lets the Accounts screen run without
 * Firebase configuration while exercising the same UI states: connected profile, location
 * selection, sync summary, and pending/approved/rejected replies.
 */
@Singleton
class DemoAccountRepository @Inject constructor() : AccountRepository {

    private val user = MutableStateFlow<SignInUser?>(null)
    private val connection = MutableStateFlow(GoogleConnection())
    private val locations = MutableStateFlow(
        listOf(
            BusinessLocation("201", "accounts/100/locations/201", "Downtown", "1 Main St", selected = true),
            BusinessLocation("202", "accounts/100/locations/202", "Riverside", "2 River Rd"),
        ),
    )
    private val replies = MutableStateFlow(
        listOf(
            ReplyState("r1", ReplyStatus.APPROVED, replyComment = "Thank you for the kind words — see you soon!"),
            ReplyState(
                "r2",
                ReplyStatus.REJECTED,
                reason = "Refunds and money-back offers must be handled privately.",
                replyComment = "We will refund you today.",
            ),
            ReplyState("r3", ReplyStatus.PENDING, replyComment = "Merci pour votre visite !"),
        ),
    )

    override fun observeUser(): Flow<SignInUser?> = user

    override suspend fun signInWithGoogle(): SignInResult {
        val signedIn = SignInUser(uid = "demo-owner", email = "owner@example.com", displayName = "Demo Owner")
        user.value = signedIn
        connection.value = GoogleConnection(connected = true, accountEmail = signedIn.email, connectedAtEpochMillis = System.currentTimeMillis())
        return SignInResult.Success(signedIn)
    }

    override suspend fun signOut() {
        user.value = null
        connection.value = GoogleConnection()
    }

    override fun observeConnection(): Flow<GoogleConnection> = connection

    override suspend fun googleAuthUrl(): String = ""

    override fun observeLocations(): Flow<List<BusinessLocation>> = locations

    override suspend fun refreshLocations(): List<BusinessLocation> = locations.value

    override suspend fun setLocations(locationIds: List<String>): List<BusinessLocation> {
        val updated = locations.value.map { it.copy(selected = it.id in locationIds) }
        locations.value = updated
        return updated
    }

    override suspend fun syncReviews(): SyncSummary = SyncSummary(synced = 12, locations = 2, pages = 3)

    override fun observeReplyStates(): Flow<List<ReplyState>> = replies

    override suspend fun submitReply(reviewId: String, comment: String): ReplyState {
        val reason = demoModeration(comment)
        val state = if (reason == null) {
            ReplyState(reviewId, ReplyStatus.APPROVED, replyComment = comment)
        } else {
            ReplyState(reviewId, ReplyStatus.REJECTED, reason = reason, replyComment = comment)
        }
        replies.update { current -> current.filterNot { it.reviewId == reviewId } + state }
        return state
    }

    override suspend fun updateReply(reviewId: String, comment: String): ReplyState = submitReply(reviewId, comment)

    override suspend fun deleteReply(reviewId: String): ReplyState {
        val state = ReplyState(reviewId, ReplyStatus.PENDING)
        replies.update { current -> current.filterNot { it.reviewId == reviewId } + state }
        return state
    }

    override suspend fun deleteAccount() {
        replies.value = emptyList()
        signOut()
    }

    private fun demoModeration(comment: String): String? {
        val text = comment.lowercase()
        return when {
            "refund" in text || "money back" in text ->
                "Refunds and money-back offers must be handled privately."

            "discount" in text || "free meal" in text || "coupon" in text ->
                "Discounts and free items must be handled privately."

            "our fault" in text || "liability" in text ->
                "Do not admit fault or liability in a public reply."

            else -> null
        }
    }
}
