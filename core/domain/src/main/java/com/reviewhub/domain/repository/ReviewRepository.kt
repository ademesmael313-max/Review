package com.reviewhub.domain.repository

import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import kotlinx.coroutines.flow.Flow

interface ReviewRepository {
    fun observeReviews(): Flow<List<Review>>
    fun observeReview(reviewId: String): Flow<Review?>
    fun observeFilter(): Flow<ReviewFilter>
    suspend fun setFilter(filter: ReviewFilter)

    /**
     * Persists a reply only after the screen's explicit Send action invokes this method.
     * The demo implementation stores locally; a future live implementation may post to a backend.
     */
    suspend fun saveReply(reviewId: String, reply: String)
}
