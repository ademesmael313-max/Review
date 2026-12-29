package com.reviewhub.reviewdetail

import app.cash.turbine.test
import androidx.lifecycle.SavedStateHandle
import com.reviewhub.domain.model.Review
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewDetailViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    @Test
    fun `blank draft does not call repository`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeReviewRepository().apply { review.value = review() }
        val viewModel = viewModel(repository, "demo-1")

        viewModel.uiState.test {
            awaitItem()
            advanceUntilIdle()
            awaitItem()
            viewModel.onDraftChanged("   ")
            assertFalse(awaitItem().canSend)
            viewModel.onSendClicked()
            advanceUntilIdle()
            assertTrue(repository.savedReplies.isEmpty())
        }
    }

    @Test
    fun `send persists exact draft after explicit click`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeReviewRepository().apply { review.value = review() }
        val viewModel = viewModel(repository, "demo-1")

        viewModel.uiState.test {
            awaitItem()
            advanceUntilIdle()
            awaitItem()
            viewModel.onDraftChanged("Thank you for the feedback.")
            assertEquals("Thank you for the feedback.", awaitItem().draftReply)
            viewModel.onSendClicked()
            assertEquals(ReplySendStatus.SENDING, awaitItem().sendStatus)
            advanceUntilIdle()
            assertEquals(ReplySendStatus.SENT, awaitItem().sendStatus)
            assertEquals(listOf("demo-1" to "Thank you for the feedback."), repository.savedReplies)
        }
    }

    @Test
    fun `save failure exposes failed status`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeReviewRepository().apply {
            review.value = review()
            failSave = true
        }
        val viewModel = viewModel(repository, "demo-1")

        viewModel.uiState.test {
            awaitItem()
            advanceUntilIdle()
            awaitItem()
            viewModel.onDraftChanged("A reply")
            awaitItem()
            viewModel.onSendClicked()
            awaitItem()
            advanceUntilIdle()
            assertEquals(ReplySendStatus.FAILED, awaitItem().sendStatus)
        }
    }

    @Test
    fun `existing reply initializes editable draft`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeReviewRepository().apply {
            review.value = review(replyComment = "Original reply")
        }
        val viewModel = viewModel(repository, "demo-1")

        viewModel.uiState.test {
            awaitItem()
            advanceUntilIdle()
            val state = awaitItem()
            assertEquals("Original reply", state.draftReply)
            assertTrue(state.canSend)
        }
    }

    @Test
    fun `missing route argument shows not found`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(FakeReviewRepository(), reviewId = null)

        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.isNotFound)
            assertNull(state.review)
        }
    }

    private fun viewModel(
        repository: FakeReviewRepository,
        reviewId: String?,
        facebook: FakeFacebookRepository = FakeFacebookRepository(),
    ) =
        ReviewDetailViewModel(
            SavedStateHandle(mapOf(REVIEW_ID_ARG to reviewId)),
            repository,
            facebook,
        )

    private fun review(replyComment: String? = null) = Review(
        id = "demo-1",
        reviewerName = "Demo reviewer",
        avatarUrl = null,
        source = com.reviewhub.domain.model.ReviewSource.GOOGLE,
        locationId = com.reviewhub.domain.model.ReviewLocations.DOWNTOWN,
        rating = 1,
        recommendation = null,
        comment = "Demo comment",
        createdAtEpochMillis = 100,
        reply = replyComment?.let { com.reviewhub.domain.model.OwnerReply(it, 200) },
    )
}
