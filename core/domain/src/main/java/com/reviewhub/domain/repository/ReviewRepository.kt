package com.reviewhub.domain.repository

import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.InboxFilters
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.RefreshResult
import kotlinx.coroutines.flow.Flow

interface ReviewRepository {
    fun observeReviews(): Flow<List<Review>>
    fun observeReview(reviewId: String): Flow<Review?>
    fun observeFilter(): Flow<ReviewFilter>
    suspend fun setFilter(filter: ReviewFilter)

    fun observeLocations(): Flow<List<ReviewLocation>>
    fun observeFilters(): Flow<InboxFilters>
    suspend fun setFilters(filters: InboxFilters)

    /**
     * Persists a reply only after the screen's explicit Send action invokes this method.
     * The demo implementation stores locally; a future live implementation may post to a backend.
     */
    suspend fun saveReply(reviewId: String, reply: String)

    /** Marks a review handled, or reopens it. Used by the inbox swipe action and its undo. */
    suspend fun setHandled(reviewId: String, handled: Boolean)

    /** Re-reads reviews from the source. Reports offline/failure instead of throwing. */
    suspend fun refresh(): RefreshResult

    fun observeConnectionState(): Flow<ConnectionState>

    /** Demo-only scenario switch so every screen state can be inspected. */
    fun observeScenario(): Flow<DemoScenario>
    suspend fun setScenario(scenario: DemoScenario)
}
