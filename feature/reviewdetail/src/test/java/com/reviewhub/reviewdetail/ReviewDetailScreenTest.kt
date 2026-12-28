package com.reviewhub.reviewdetail

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.reviewhub.designsystem.theme.ReviewHubTheme
import com.reviewhub.domain.model.Review
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ReviewDetailScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun sendRequiresTextAndExplicitClick() {
        var sendCount = 0
        val review = Review(
            id = "demo-1",
            reviewerName = "Demo reviewer",
            avatarUrl = null,
            rating = 1,
            comment = "Demo comment",
            createdAtEpochMillis = 100,
            reply = null,
        )

        composeTestRule.setContent {
            ReviewHubTheme(dynamicColor = false) {
                ReviewDetailScreen(
                    state = ReviewDetailUiState(review = review, isLoading = false),
                    onBack = {},
                    onDraftChanged = {},
                    onSendClicked = { sendCount++ },
                )
            }
        }

        val sendLabel = composeTestRule.activity.resources.getString(R.string.send_reply)
        composeTestRule.onNodeWithText(sendLabel).assertIsNotEnabled()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("Thank you for the feedback.")
        composeTestRule.onNodeWithText(sendLabel).assertIsNotEnabled()

        composeTestRule.setContent {
            ReviewHubTheme(dynamicColor = false) {
                ReviewDetailScreen(
                    state = ReviewDetailUiState(
                        review = review,
                        draftReply = "Thank you for the feedback.",
                        isLoading = false,
                    ),
                    onBack = {},
                    onDraftChanged = {},
                    onSendClicked = { sendCount++ },
                )
            }
        }

        composeTestRule.onNodeWithText(sendLabel).performClick()
        composeTestRule.runOnIdle { assertTrue(sendCount == 1) }
    }
}
