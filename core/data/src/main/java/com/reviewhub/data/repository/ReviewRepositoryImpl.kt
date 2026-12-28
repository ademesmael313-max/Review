package com.reviewhub.data.repository

import com.reviewhub.data.demo.DemoReviewSeeder
import com.reviewhub.data.local.ReviewDao
import com.reviewhub.data.local.ReviewEntity
import com.reviewhub.data.local.toDomain
import com.reviewhub.data.preferences.ReviewPreferenceStore
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReviewRepositoryImpl @Inject constructor(
    private val reviewDao: ReviewDao,
    private val preferenceStore: ReviewPreferenceStore,
    private val demoSeeder: DemoReviewSeeder,
) : ReviewRepository {
    override fun observeReviews(): Flow<List<Review>> = flow {
        demoSeeder.ensureSeeded()
        emitAll(reviewDao.observeAll().map { entities -> entities.map(ReviewEntity::toDomain) })
    }

    override fun observeReview(reviewId: String): Flow<Review?> =
        reviewDao.observeById(reviewId).map { entity -> entity?.toDomain() }

    override fun observeFilter(): Flow<ReviewFilter> = preferenceStore.selectedFilter

    override suspend fun setFilter(filter: ReviewFilter) {
        preferenceStore.setFilter(filter)
    }

    override suspend fun saveReply(reviewId: String, reply: String) {
        val normalizedReply = reply.trim()
        require(normalizedReply.isNotEmpty()) { "A reply cannot be empty." }
        val updatedRows = reviewDao.updateReply(
            reviewId = reviewId,
            comment = normalizedReply,
            updatedAtEpochMillis = System.currentTimeMillis(),
        )
        check(updatedRows == 1) { "The review could not be updated." }
    }
}
