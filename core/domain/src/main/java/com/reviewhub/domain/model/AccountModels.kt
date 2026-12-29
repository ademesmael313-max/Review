package com.reviewhub.domain.model

/** The signed-in owner. `uid` matches the Firestore document id under `accounts/{uid}`. */
data class SignInUser(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null,
    val photoUrl: String? = null,
)

sealed interface SignInResult {
    data class Success(val user: SignInUser) : SignInResult
    data object Cancelled : SignInResult
    data class Failure(val message: String) : SignInResult
}

data class GoogleConnection(
    val connected: Boolean = false,
    val accountEmail: String? = null,
    val connectedAtEpochMillis: Long = 0L,
)

data class BusinessLocation(
    val id: String,
    val name: String,
    val title: String,
    val address: String? = null,
    val selected: Boolean = false,
)

enum class ReplyStatus {
    /** Awaiting moderation or awaiting confirmation from Google. */
    PENDING,

    /** Posted to Google. */
    APPROVED,

    /** Blocked by moderation; `reason` explains what to change. */
    REJECTED,
}

data class ReplyState(
    val reviewId: String,
    val status: ReplyStatus,
    val reason: String? = null,
    val replyComment: String? = null,
    val errorMessage: String? = null,
) {
    val isRetryable: Boolean
        get() = status == ReplyStatus.PENDING && errorMessage != null
}

data class SyncSummary(
    val synced: Int,
    val locations: Int,
    val pages: Int,
    val truncated: Boolean = false,
)

class AccountException(message: String, cause: Throwable? = null) : Exception(message, cause)
