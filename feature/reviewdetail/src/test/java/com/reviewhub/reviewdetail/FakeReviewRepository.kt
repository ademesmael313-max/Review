package com.reviewhub.reviewdetail

import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.InboxFilters
import com.reviewhub.domain.model.RefreshResult
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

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

    override fun observeLocations(): Flow<List<ReviewLocation>> = flowOf(ReviewLocations.all)

    override fun observeFilters(): Flow<InboxFilters> = MutableStateFlow(InboxFilters())

    override suspend fun setFilters(filters: InboxFilters) = Unit

    override suspend fun setHandled(reviewId: String, handled: Boolean) = Unit

    override suspend fun refresh(): RefreshResult = RefreshResult.SUCCESS

    override fun observeConnectionState(): Flow<ConnectionState> = MutableStateFlow(ConnectionState.ONLINE)

    override fun observeScenario(): Flow<DemoScenario> = MutableStateFlow(DemoScenario.NORMAL)

    override suspend fun setScenario(scenario: DemoScenario) = Unit
}
