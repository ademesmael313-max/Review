package com.reviewhub.dashboard

import app.cash.turbine.test
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.model.OwnerReply
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    @Test
    fun `emits sorted visible reviews and triage summary`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeReviewRepository().apply {
            reviews.value = listOf(review("positive", 5, 300), review("urgent", 1, 200))
            filter.value = ReviewFilter.NEEDS_ATTENTION
        }
        val viewModel = DashboardViewModel(repository)

        viewModel.uiState.test {
            assertTrue(awaitItem().isLoading)
            advanceUntilIdle()
            val state = awaitItem()
            assertFalse(state.isLoading)
            assertEquals(listOf("urgent"), state.visibleReviews.map(Review::id))
            assertEquals(1, state.attentionCount)
            assertEquals(ReviewFilter.NEEDS_ATTENTION, state.filter)
        }
    }

    @Test
    fun `selecting filter persists it`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeReviewRepository()
        val viewModel = DashboardViewModel(repository)

        viewModel.onFilterSelected(ReviewFilter.LOW_RATINGS)
        advanceUntilIdle()

        assertEquals(ReviewFilter.LOW_RATINGS, repository.filter.first())
    }

    @Test
    fun `filter persistence failure exposes error and retry clears it`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakeReviewRepository().apply { failFilterUpdates = true }
            val viewModel = DashboardViewModel(repository)

            viewModel.uiState.test {
                assertTrue(awaitItem().isLoading)
                advanceUntilIdle()
                awaitItem()
                viewModel.onFilterSelected(ReviewFilter.LOW_RATINGS)
                advanceUntilIdle()
                assertTrue(awaitItem().hasError)

                repository.failFilterUpdates = false
                viewModel.onRetry()
                advanceUntilIdle()
                assertFalse(awaitItem().hasError)
            }
        }

    private fun review(id: String, rating: Int, createdAt: Long) = Review(
        id = id,
        reviewerName = "Demo reviewer",
        avatarUrl = null,
        rating = rating,
        comment = "Demo comment",
        createdAtEpochMillis = createdAt,
        reply = if (id == "replied") OwnerReply("Thanks", createdAt + 1) else null,
    )
}
