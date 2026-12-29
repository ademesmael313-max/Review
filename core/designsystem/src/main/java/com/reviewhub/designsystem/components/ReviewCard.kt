package com.reviewhub.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.R
import com.reviewhub.designsystem.theme.ReviewHubTheme
import com.reviewhub.designsystem.theme.ReviewHubTokens
import com.reviewhub.domain.model.Review

@Composable
fun ReviewCard(
    review: Review,
    relativeDate: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lowRating = review.rating <= Review.LOW_RATING_THRESHOLD
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = ReviewHubTokens.elevation.card),
        border = if (review.needsAttention) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.error)
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ReviewAvatar(name = review.reviewerName, imageUrl = review.avatarUrl)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.reviewerName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = relativeDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RatingStars(rating = review.rating, showValue = false)
            }

            Text(
                text = review.comment,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            ReviewStatusBadge(review = review)
        }
    }
}

@Composable
private fun ReviewStatusBadge(review: Review) {
    when {
        review.needsAttention -> SentimentChip(Sentiment.Urgent)
        review.reply != null -> SentimentChip(Sentiment.Resolved)
        review.rating <= Review.LOW_RATING_THRESHOLD -> SentimentChip(Sentiment.Urgent)
        else -> SentimentChip(Sentiment.Neutral)
    }
}

@Preview
@Composable
private fun ReviewCardPreview() {
    ReviewHubTheme {
        ReviewCard(
            review = Review(
                id = "preview",
                reviewerName = stringResource(R.string.preview_reviewer_name),
                avatarUrl = null,
                rating = 1,
                comment = stringResource(R.string.preview_review_comment),
                createdAtEpochMillis = 0,
                reply = null,
            ),
            relativeDate = stringResource(R.string.preview_relative_date),
            onClick = {},
        )
    }
}
