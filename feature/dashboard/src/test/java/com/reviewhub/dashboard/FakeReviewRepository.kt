package com.reviewhub.dashboard

import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeReviewRepository : ReviewRepository {
    val reviews = MutableStateFlow<List<Review>>(emptyList())
    val filter = MutableStateFlow(ReviewFilter.ALL)
    var failFilterUpdates = false

    override fun observeReviews(): Flow<List<Review>> = reviews
    override fun observeReview(reviewId: String): Flow<Review?> =
        MutableStateFlow(reviews.value.firstOrNull { it.id == reviewId })

    override fun observeFilter(): Flow<ReviewFilter> = filter

    override suspend fun setFilter(filter: ReviewFilter) {
        if (failFilterUpdates) error("Filter update failed")
        this.filter.value = filter
    }

    override suspend fun saveReply(reviewId: String, reply: String) = Unit
}
