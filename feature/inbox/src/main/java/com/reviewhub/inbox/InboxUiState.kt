package com.reviewhub.inbox

import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.InboxFilters
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ScreenState

data class InboxUiState(
    val filters: InboxFilters = InboxFilters(),
    val searchQuery: String = "",
    val allReviews: List<Review> = emptyList(),
    val visibleReviews: List<Review> = emptyList(),
    val screenState: ScreenState = ScreenState.LOADING,
    val connectionState: ConnectionState = ConnectionState.ONLINE,
    val errorMessage: String? = null,
    val isRefreshing: Boolean = false,
    val lastHandled: Review? = null,
) {
    val attentionCount: Int
        get() = allReviews.count { it.needsAttention }

    val hasNoMatches: Boolean
        get() = allReviews.isNotEmpty() && visibleReviews.isEmpty()

    /**
     * True when the inbox had reviews and every one of them has now been handled or replied
     * to — the moment worth a short celebration. An account with no reviews at all is not a
     * celebration, and neither is a filter that happens to hide everything.
     */
    val shouldCelebrate: Boolean
        get() = allReviews.isNotEmpty() &&
            visibleReviews.isEmpty() &&
            allReviews.all { it.handled || it.reply != null }
}
