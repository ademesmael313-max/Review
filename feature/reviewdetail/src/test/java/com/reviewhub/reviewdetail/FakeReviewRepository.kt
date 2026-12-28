package com.reviewhub.reviewdetail

import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeReviewRepository : ReviewRepository {
    val review = MutableStateFlow<Review?>(null)
    val savedReplies = mutableListOf<Pair<String, String>>()
    var failSave = false

    override fun observeReviews(): Flow<List<Review>> = MutableStateFlow(emptyList())

    override fun observeReview(reviewId: String): Flow<Review?> = review

    override fun observeFilter(): Flow<ReviewFilter> = MutableStateFlow(ReviewFilter.ALL)

    override suspend fun setFilter(filter: ReviewFilter) = Unit

    override suspend fun saveReply(reviewId: String, reply: String) {
        if (failSave) error("Save failed")
        savedReplies += reviewId to reply
    }
}
