package com.reviewhub.reviewdetail

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.reviewhub.designsystem.theme.ReviewHubTheme
import com.reviewhub.domain.model.Review
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ReviewDetailScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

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
            var draftReply by remember { mutableStateOf("") }
            ReviewHubTheme(dynamicColor = false) {
                ReviewDetailScreen(
                    state = ReviewDetailUiState(
                        review = review,
                        draftReply = draftReply,
                        isLoading = false,
                    ),
                    onBack = {},
                    onDraftChanged = { draftReply = it },
                    onSendClicked = { sendCount++ },
                )
            }
        }

        val sendLabel = RuntimeEnvironment.getApplication().resources.getString(R.string.send_reply)
        composeTestRule.onNodeWithText(sendLabel).assertIsNotEnabled()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("Thank you for the feedback.")
        composeTestRule.onNodeWithText(sendLabel).assertIsEnabled()

        composeTestRule.onNodeWithText(sendLabel).performClick()
        composeTestRule.runOnIdle { assertTrue(sendCount == 1) }
    }
}
