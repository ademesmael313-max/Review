package com.reviewhub.data.repository

import com.reviewhub.data.demo.ReviewSeeder
import com.reviewhub.data.local.ReviewDao
import com.reviewhub.data.preferences.ReviewPreferences
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.InboxFilters
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.RefreshResult
import com.reviewhub.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReviewRepositoryImpl @Inject constructor(
    private val dao: ReviewDao,
    private val seeder: ReviewSeeder,
    private val preferences: ReviewPreferences,
) : ReviewRepository {

    override fun observeReviews(): Flow<List<Review>> =
        combine(dao.observeAll(), preferences.scenario) { entities, scenario ->
            when (scenario) {
                DemoScenario.EMPTY -> emptyList()
                else -> entities.map { it.toDomain() }
            }
        }

    override fun observeReview(reviewId: String): Flow<Review?> =
        dao.observeById(reviewId).let { flow ->
            combine(flow, preferences.scenario) { entity, scenario ->
                if (scenario == DemoScenario.EMPTY) null else entity?.toDomain()
            }
        }

    override fun observeFilter(): Flow<ReviewFilter> = preferences.filter

    override suspend fun setFilter(filter: ReviewFilter) = preferences.setFilter(filter)

    override fun observeLocations(): Flow<List<ReviewLocation>> = flowOf(ReviewLocations.all)

    override fun observeFilters(): Flow<InboxFilters> = preferences.inboxFilters

    override suspend fun setFilters(filters: InboxFilters) = preferences.setInboxFilters(filters)

    override suspend fun saveReply(reviewId: String, reply: String) {
        dao.updateReply(reviewId, reply.trim(), System.currentTimeMillis())
    }

    override suspend fun setHandled(reviewId: String, handled: Boolean) {
        dao.updateHandled(reviewId, handled)
    }

    override suspend fun refresh(): RefreshResult {
        seeder.seedIfEmpty()
        return when (preferences.scenario.first()) {
            DemoScenario.OFFLINE -> RefreshResult.OFFLINE
            DemoScenario.ERROR -> RefreshResult.FAILED
            else -> RefreshResult.SUCCESS
        }
    }

    override fun observeConnectionState(): Flow<ConnectionState> = preferences.connectionState

    override fun observeScenario(): Flow<DemoScenario> = preferences.scenario

    override suspend fun setScenario(scenario: DemoScenario) = preferences.setScenario(scenario)
}
