package com.reviewhub.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = if (lowRating) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
    val status = when {
        review.needsAttention -> stringResource(R.string.review_status_needs_attention)
        review.reply != null -> stringResource(R.string.review_status_replied)
        review.rating <= Review.LOW_RATING_THRESHOLD -> stringResource(R.string.review_status_low_rating)
        else -> stringResource(R.string.review_status_new)
    }
    val container = when {
        review.needsAttention -> MaterialTheme.colorScheme.errorContainer
        review.reply != null -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when {
        review.needsAttention -> MaterialTheme.colorScheme.onErrorContainer
        review.reply != null -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = status,
        style = MaterialTheme.typography.labelLarge,
        color = content,
        modifier = Modifier
            .background(container, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Preview
@Composable
private fun ReviewCardPreview() {
    ReviewHubTheme(dynamicColor = false) {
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
