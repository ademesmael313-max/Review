package com.reviewhub.data.repository

import com.reviewhub.data.demo.ReviewSeeder
import com.reviewhub.data.local.ReviewDao
import com.reviewhub.data.local.ReviewEntity
import com.reviewhub.data.preferences.ReviewPreferences
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.FacebookRecommendation
import com.reviewhub.domain.model.InboxFilters
import com.reviewhub.domain.model.RefreshResult
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.ReviewSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewRepositoryImplTest {
    @Test
    fun saveReply_trimsTextAndPersistsIt() = runBlocking {
        val dao = RecordingReviewDao()
        val repository = ReviewRepositoryImpl(dao, FakeSeeder(), FakePreferences())

        repository.saveReply("demo-1", "  Thank you for the feedback.  ")

        assertEquals("Thank you for the feedback.", dao.savedComment)
        assertEquals(1, dao.savedRows)
    }

    @Test
    fun emptyScenarioHidesReviewsWithoutDeletingThem() = runBlocking {
        val dao = RecordingReviewDao().apply {
            entities.value = listOf(googleEntity("demo-1"))
        }
        val preferences = FakePreferences().apply { scenarioFlow.value = DemoScenario.EMPTY }
        val repository = ReviewRepositoryImpl(dao, FakeSeeder(), preferences)

        val visible = repository.observeReviews().first()

        assertTrue(visible.isEmpty())
        assertEquals(1, dao.entities.value.size)
    }

    @Test
    fun refreshReportsOfflineWhenScenarioIsOffline() = runBlocking {
        val preferences = FakePreferences().apply { scenarioFlow.value = DemoScenario.OFFLINE }
        val repository = ReviewRepositoryImpl(RecordingReviewDao(), FakeSeeder(), preferences)

        assertEquals(RefreshResult.OFFLINE, repository.refresh())
    }

    @Test
    fun entityMappingKeepsFacebookReviewsWithoutStars() {
        val review = facebookEntity("demo-2").toDomain()

        assertEquals(ReviewSource.FACEBOOK, review.source)
        assertNull(review.rating)
        assertTrue(review.isNegative)
    }
}

private class RecordingReviewDao : ReviewDao {
    val entities = MutableStateFlow<List<ReviewEntity>>(emptyList())
    var savedComment: String? = null
    var savedRows = 0

    override fun observeAll(): Flow<List<ReviewEntity>> = entities
    override fun observeById(reviewId: String): Flow<ReviewEntity?> =
        entities.map { list -> list.firstOrNull { it.id == reviewId } }
    override suspend fun count(): Int = entities.value.size
    override suspend fun insertAll(reviews: List<ReviewEntity>) {
        entities.value = reviews
    }
    override suspend fun updateReply(reviewId: String, comment: String, updatedAtEpochMillis: Long) {
        savedComment = comment
        savedRows = 1
    }
    override suspend fun updateHandled(reviewId: String, handled: Boolean) = Unit
}

private class FakeSeeder : ReviewSeeder {
    override suspend fun seedIfEmpty() = Unit
}

private class FakePreferences : ReviewPreferences {
    val scenarioFlow = MutableStateFlow(DemoScenario.NORMAL)
    private val filters = MutableStateFlow(InboxFilters())
    private val reviewFilter = MutableStateFlow(ReviewFilter.ALL)
    override val inboxFilters: Flow<InboxFilters> = filters
    override val scenario: Flow<DemoScenario> = scenarioFlow
    override val connectionState: Flow<ConnectionState> = MutableStateFlow(ConnectionState.ONLINE)
    override val filter: Flow<ReviewFilter> = reviewFilter
    override suspend fun setFilter(filter: ReviewFilter) {
        reviewFilter.value = filter
    }
    override suspend fun setInboxFilters(filters: InboxFilters) {
        this.filters.value = filters
    }
    override suspend fun setScenario(scenario: DemoScenario) {
        scenarioFlow.value = scenario
    }
}

private fun googleEntity(id: String) = ReviewEntity(
    id = id,
    reviewerName = "Demo",
    avatarUrl = null,
    source = ReviewSource.GOOGLE.name,
    locationId = ReviewLocations.DOWNTOWN,
    rating = 5,
    recommendation = null,
    comment = "Great",
    createdAtEpochMillis = 1_000,
    replyComment = null,
    replyUpdatedAtEpochMillis = null,
    handled = false,
)

private fun facebookEntity(id: String) = ReviewEntity(
    id = id,
    reviewerName = "Demo",
    avatarUrl = null,
    source = ReviewSource.FACEBOOK.name,
    locationId = ReviewLocations.AIRPORT,
    rating = null,
    recommendation = FacebookRecommendation.NOT_RECOMMENDED.name,
    comment = "Slow service",
    createdAtEpochMillis = 2_000,
    replyComment = null,
    replyUpdatedAtEpochMillis = null,
    handled = false,
)
