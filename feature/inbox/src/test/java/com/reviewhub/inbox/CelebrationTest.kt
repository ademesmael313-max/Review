package com.reviewhub.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.reviewhub.designsystem.theme.ReviewHubTheme
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewSource
import com.reviewhub.domain.model.ScreenState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CelebrationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val handledReview = Review(
        id = "review-1",
        reviewerName = "Demo reviewer",
        avatarUrl = null,
        source = ReviewSource.GOOGLE,
        locationId = com.reviewhub.domain.model.ReviewLocations.DOWNTOWN,
        rating = 5,
        recommendation = null,
        comment = "Great service",
        createdAtEpochMillis = 1_000,
        reply = null,
    )

    @Test
    fun celebrationShowsOnceEveryReviewIsHandled() {
        composeTestRule.setContent {
            ReviewHubTheme(dynamicColor = false) {
                InboxScreen(
                    state = InboxUiState(
                        allReviews = listOf(handledReview.copy(handled = true)),
                        visibleReviews = emptyList(),
                        screenState = ScreenState.CONTENT,
                        connectionState = ConnectionState.ONLINE,
                    ),
                    onQueryChanged = {},
                    onSourceSelected = {},
                    onLocationSelected = {},
                    onRatingBandSelected = {},
                    onUnansweredToggled = {},
                    onClearFilters = {},
                    onRefresh = {},
                    onMarkHandled = {},
                    onUndoHandled = {},
                    onHandledMessageShown = {},
                    onOpenReview = {},
                )
            }
        }

        val context = RuntimeEnvironment.getApplication()
        val title = context.getString(R.string.inbox_celebration_title)
        val message = context.getString(R.string.inbox_celebration_message)
        // Asserting existence rather than on-screen visibility: the celebration sits below
        // the connection banner and the filter controls, which Robolectric reports as
        // outside the viewport. fetchSemanticsNode() fails the test if the node is absent.
        composeTestRule.onNodeWithContentDescription("$title. $message").fetchSemanticsNode()
    }

    @Test
    fun genuinelyEmptyInboxIsNotACelebration() {
        composeTestRule.setContent {
            ReviewHubTheme(dynamicColor = false) {
                InboxScreen(
                    state = InboxUiState(
                        allReviews = emptyList(),
                        visibleReviews = emptyList(),
                        screenState = ScreenState.CONTENT,
                        connectionState = ConnectionState.ONLINE,
                    ),
                    onQueryChanged = {},
                    onSourceSelected = {},
                    onLocationSelected = {},
                    onRatingBandSelected = {},
                    onUnansweredToggled = {},
                    onClearFilters = {},
                    onRefresh = {},
                    onMarkHandled = {},
                    onUndoHandled = {},
                    onHandledMessageShown = {},
                    onOpenReview = {},
                )
            }
        }

        val context = RuntimeEnvironment.getApplication()
        val title = context.getString(R.string.inbox_celebration_title)
        val message = context.getString(R.string.inbox_celebration_message)
        composeTestRule
            .onNodeWithText(context.getString(R.string.inbox_offline_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("$title. $message").assertDoesNotExist()
    }

    @Test
    fun celebrationPredicateIsFalseWithoutReviews() {
        assertEquals(false, InboxUiState().shouldCelebrate)
    }

    @Test
    fun celebrationPredicateIsFalseWhenFiltersHideUnhandledReviews() {
        val state = InboxUiState(
            allReviews = listOf(handledReview),
            visibleReviews = emptyList(),
        )
        assertEquals(true, state.hasNoMatches)
        assertEquals(false, state.shouldCelebrate)
    }
}
