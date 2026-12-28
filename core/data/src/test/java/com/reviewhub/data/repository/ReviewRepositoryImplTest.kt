package com.reviewhub.data.repository

import com.reviewhub.data.local.ReviewDao
import com.reviewhub.data.local.ReviewEntity
import com.reviewhub.data.demo.ReviewSeeder
import com.reviewhub.data.preferences.ReviewPreferenceStore
import com.reviewhub.domain.model.ReviewFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewRepositoryImplTest {
    @Test
    fun saveReply_trimsTextAndPersistsIt() = runBlocking {
        val dao = RecordingReviewDao()
        val repository = ReviewRepositoryImpl(dao, FakePreferenceStore(), NoopSeeder)

        repository.saveReply("demo-1", "  Thank you for the feedback.  ")

        assertEquals("Thank you for the feedback.", dao.savedComment)
        assertEquals(1, dao.savedRows)
    }
}

private class RecordingReviewDao : ReviewDao {
    val entities = MutableStateFlow<List<ReviewEntity>>(emptyList())
    var savedComment: String? = null
    var savedRows = 0

    override fun observeAll(): Flow<List<ReviewEntity>> = entities
    override fun observeById(reviewId: String): Flow<ReviewEntity?> =
        entities.map { list -> list.firstOrNull { it.id == reviewId } }
    override suspend fun count() = entities.value.size
    override suspend fun upsertAll(reviews: List<ReviewEntity>) {
        entities.value = reviews
    }
    override suspend fun updateReply(
        reviewId: String,
        comment: String,
        updatedAtEpochMillis: Long,
    ): Int {
        savedComment = comment
        savedRows = 1
        return 1
    }
}

private class FakePreferenceStore : ReviewPreferenceStore {
    private val filters = MutableStateFlow(ReviewFilter.ALL)
    override val selectedFilter: Flow<ReviewFilter> = filters
    override suspend fun setFilter(filter: ReviewFilter) {
        filters.value = filter
    }
}

private object NoopSeeder : ReviewSeeder {
    override suspend fun ensureSeeded() = Unit
}
