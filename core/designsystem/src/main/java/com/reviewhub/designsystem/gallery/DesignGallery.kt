package com.reviewhub.designsystem.gallery

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.R
import com.reviewhub.designsystem.components.ConnectionBanner
import com.reviewhub.designsystem.components.CountUpNumber
import com.reviewhub.designsystem.components.ErrorState
import com.reviewhub.designsystem.components.MessageState
import com.reviewhub.designsystem.components.RatingStars
import com.reviewhub.designsystem.components.RatingTrendChart
import com.reviewhub.designsystem.components.ReviewBottomBar
import com.reviewhub.designsystem.components.ReviewBottomNav
import com.reviewhub.designsystem.components.ReviewCard
import com.reviewhub.designsystem.components.ReviewFilterChips
import com.reviewhub.designsystem.components.ReviewPrimaryButton
import com.reviewhub.designsystem.components.ReviewSecondaryButton
import com.reviewhub.designsystem.components.ReviewShimmerSkeleton
import com.reviewhub.designsystem.components.ReviewTextButton
import com.reviewhub.designsystem.components.ReviewTab
import com.reviewhub.designsystem.components.Sentiment
import com.reviewhub.designsystem.components.SentimentChip
import com.reviewhub.designsystem.components.SourceBadge
import com.reviewhub.designsystem.components.SourceRating
import com.reviewhub.designsystem.components.StatEmphasis
import com.reviewhub.designsystem.components.StatTile
import com.reviewhub.designsystem.components.LocationBadge
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.FacebookRecommendation
import com.reviewhub.domain.model.OwnerReply
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.ReviewSource

@Composable
fun DesignGalleryScreen(
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            GalleryHeading(
                title = stringResource(R.string.gallery_title),
                subtitle = stringResource(R.string.gallery_subtitle),
            )

            GallerySection(R.string.gallery_cards) {
                ReviewCard(
                    review = googleReview(rating = 1, reply = null),
                    relativeDate = stringResource(R.string.preview_relative_date),
                    location = ReviewLocation(ReviewLocations.DOWNTOWN),
                    onClick = {},
                )
                ReviewCard(
                    review = googleReview(
                        rating = 5,
                        reply = OwnerReply(stringResource(R.string.preview_owner_reply), 0),
                    ),
                    relativeDate = stringResource(R.string.preview_relative_date),
                    location = ReviewLocation(ReviewLocations.RIVERSIDE),
                    onClick = {},
                )
                ReviewCard(
                    review = facebookReview(FacebookRecommendation.RECOMMENDED),
                    relativeDate = stringResource(R.string.preview_relative_date),
                    location = ReviewLocation(ReviewLocations.AIRPORT),
                    onClick = {},
                )
                ReviewCard(
                    review = facebookReview(FacebookRecommendation.NOT_RECOMMENDED),
                    relativeDate = stringResource(R.string.preview_relative_date),
                    location = ReviewLocation(ReviewLocations.AIRPORT),
                    onClick = {},
                )
            }

            GallerySection(R.string.gallery_sources) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SourceRating(googleReview(rating = 4, reply = null))
                    SourceRating(facebookReview(FacebookRecommendation.RECOMMENDED))
                    SourceRating(facebookReview(FacebookRecommendation.NOT_RECOMMENDED))
                    RatingStars(rating = 2)
                }
            }

            GallerySection(R.string.gallery_badges) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceBadge(ReviewSource.GOOGLE)
                    SourceBadge(ReviewSource.FACEBOOK)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SentimentChip(Sentiment.Urgent)
                    SentimentChip(Sentiment.Neutral)
                    SentimentChip(Sentiment.Resolved)
                }
            }

            GallerySection(R.string.gallery_locations) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReviewLocations.all.forEach { location -> LocationBadge(location) }
                }
            }

            GallerySection(R.string.gallery_trend) {
                RatingTrendChart(
                    values = listOf(3.1, 3.4, 3.2, 4.0, 4.2, 4.4, 4.6),
                    contentDescription = stringResource(R.string.gallery_trend_label),
                )
            }

            GallerySection(R.string.gallery_count_up) {
                CountUpNumber(value = 4.6, decimals = 1)
            }

            GallerySection(R.string.gallery_offline) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ConnectionBanner(state = ConnectionState.OFFLINE, onRetry = {})
                }
            }

            GallerySection(R.string.gallery_filters) {
                var selected by remember { mutableIntStateOf(0) }
                ReviewFilterChips(
                    filters = listOf(R.string.filter_all, R.string.filter_needs_attention, R.string.filter_low_ratings),
                    selectedIndex = selected,
                    onSelected = { selected = it },
                )
            }

            GallerySection(R.string.gallery_stats) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        "3",
                        stringResource(R.string.gallery_needs_attention),
                        Icons.Filled.PriorityHigh,
                        emphasis = StatEmphasis.Urgent,
                    )
                    StatTile(
                        "4.6",
                        stringResource(R.string.gallery_average_rating),
                        Icons.Outlined.StarOutline,
                        emphasis = StatEmphasis.Star,
                    )
                }
            }

            GallerySection(R.string.gallery_buttons) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReviewPrimaryButton(R.string.action_send, onClick = {})
                    ReviewPrimaryButton(R.string.action_send, onClick = {}, enabled = false)
                    ReviewSecondaryButton(R.string.action_cancel, onClick = {})
                    ReviewTextButton(R.string.action_retry, onClick = {})
                }
            }

            GallerySection(R.string.gallery_states) {
                ReviewShimmerSkeleton()
                MessageState(
                    title = stringResource(R.string.gallery_empty_title),
                    message = stringResource(R.string.gallery_empty_message),
                )
                ErrorState(message = stringResource(R.string.gallery_error_message), onRetry = {})
            }

            GallerySection(R.string.gallery_bottom_bar) {
                ReviewBottomBar(
                    titleRes = R.string.gallery_reply_title,
                    subtitle = stringResource(R.string.gallery_reply_subtitle),
                    onLeadingClick = {},
                    onAction = {},
                )
            }

            GallerySection(R.string.gallery_bottom_nav) {
                var tab by remember { mutableStateOf(ReviewTab.HOME) }
                ReviewBottomNav(current = tab, onSelect = { tab = it }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun GalleryHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.displaySmall)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GallerySection(@StringRes titleRes: Int, content: @Composable () -> Unit) {
    val title = stringResource(titleRes)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        HorizontalDivider()
        content()
    }
}

@Composable
private fun googleReview(rating: Int, reply: OwnerReply?): Review = Review(
    id = "gallery-google-$rating",
    reviewerName = stringResource(R.string.preview_reviewer_name),
    avatarUrl = null,
    source = ReviewSource.GOOGLE,
    locationId = ReviewLocations.DOWNTOWN,
    rating = rating,
    recommendation = null,
    comment = stringResource(R.string.preview_review_comment),
    createdAtEpochMillis = 0,
    reply = reply,
)

@Composable
private fun facebookReview(recommendation: FacebookRecommendation): Review = Review(
    id = "gallery-facebook-$recommendation",
    reviewerName = stringResource(R.string.preview_reviewer_name),
    avatarUrl = null,
    source = ReviewSource.FACEBOOK,
    locationId = ReviewLocations.AIRPORT,
    rating = null,
    recommendation = recommendation,
    comment = stringResource(R.string.preview_review_comment),
    createdAtEpochMillis = 0,
    reply = null,
)
