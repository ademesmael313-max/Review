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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.R
import com.reviewhub.designsystem.theme.ReviewHubTheme
import com.reviewhub.designsystem.theme.ReviewHubTokens
import com.reviewhub.domain.model.FacebookRecommendation
import com.reviewhub.domain.model.OwnerReply
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.ReviewSource

@Composable
fun ReviewCard(
    review: Review,
    relativeDate: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    location: ReviewLocation? = null,
    showLocation: Boolean = true,
    sharedKey: String? = null,
) {
    val sharedScope = LocalReviewSharedTransitionScope.current
    val animatedScope = LocalReviewAnimatedVisibilityScope.current
    val sharedModifier = if (sharedScope != null && sharedKey != null && animatedScope != null) {
        with(sharedScope) { reviewSharedElement(sharedKey, animatedScope) }
    } else {
        Modifier
    }
    Card(
        onClick = onClick,
        modifier = sharedModifier.then(modifier).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = ReviewHubTokens.elevation.card),
        border = if (review.needsAttention) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.error)
        } else {
            null
        },
    ) {
        val ratingLabel = review.rating?.let { stringResource(R.string.review_rating, it, Review.MAX_RATING) }
            ?: stringResource(R.string.source_facebook)
        val statusLabel = stringResource(
            when {
                review.needsAttention -> R.string.review_status_needs_attention
                review.handled -> R.string.review_status_handled
                review.reply != null -> R.string.review_status_replied
                review.isNegative -> R.string.review_status_low_rating
                else -> R.string.review_status_new
            },
        )
        Column(
            modifier = Modifier
                .padding(20.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = stringResource(
                        R.string.review_card_semantics,
                        review.reviewerName,
                        ratingLabel,
                        statusLabel,
                    )
                },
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text(
                            text = relativeDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (showLocation && location != null) {
                            LocationBadge(location = location)
                        }
                    }
                }
                SourceRating(review = review, showValue = false)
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
        review.handled -> SentimentChip(Sentiment.Resolved)
        review.reply != null -> SentimentChip(Sentiment.Resolved)
        review.isNegative -> SentimentChip(Sentiment.Urgent)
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
                source = ReviewSource.GOOGLE,
                locationId = ReviewLocations.DOWNTOWN,
                rating = 1,
                recommendation = null,
                comment = stringResource(R.string.preview_review_comment),
                createdAtEpochMillis = 0,
                reply = null,
            ),
            relativeDate = stringResource(R.string.preview_relative_date),
            location = ReviewLocation(ReviewLocations.DOWNTOWN),
            onClick = {},
        )
    }
}

@Preview
@Composable
private fun ReviewCardFacebookPreview() {
    ReviewHubTheme {
        ReviewCard(
            review = Review(
                id = "preview-fb",
                reviewerName = stringResource(R.string.preview_reviewer_name),
                avatarUrl = null,
                source = ReviewSource.FACEBOOK,
                locationId = ReviewLocations.AIRPORT,
                rating = null,
                recommendation = FacebookRecommendation.RECOMMENDED,
                comment = stringResource(R.string.preview_review_comment),
                createdAtEpochMillis = 0,
                reply = OwnerReply(stringResource(R.string.preview_owner_reply), 0),
            ),
            relativeDate = stringResource(R.string.preview_relative_date),
            location = ReviewLocation(ReviewLocations.AIRPORT),
            onClick = {},
        )
    }
}
