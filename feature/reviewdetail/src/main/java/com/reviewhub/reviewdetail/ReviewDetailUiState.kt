package com.reviewhub.reviewdetail

import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ScreenState

data class ReviewDetailUiState(
    val review: Review? = null,
    val draftReply: String = "",
    val isLoading: Boolean = true,
    val isNotFound: Boolean = false,
    val screenState: ScreenState = ScreenState.LOADING,
    val connectionState: ConnectionState = ConnectionState.ONLINE,
    val errorMessage: String? = null,
    val sendStatus: ReplySendStatus = ReplySendStatus.IDLE,
) {
    val canSend: Boolean
        get() = review != null &&
            draftReply.isNotBlank() &&
            sendStatus != ReplySendStatus.SENDING
}

enum class ReplySendStatus {
    IDLE,
    SENDING,
    SENT,
    FAILED,
}
