package com.reviewhub.home

import android.text.format.DateUtils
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
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.designsystem.components.ConnectionBanner
import com.reviewhub.designsystem.components.CountUpNumber
import com.reviewhub.designsystem.components.ErrorState
import com.reviewhub.designsystem.components.MessageState
import com.reviewhub.designsystem.components.RatingTrendChart
import com.reviewhub.designsystem.components.ReviewCard
import com.reviewhub.designsystem.components.ReviewShimmerSkeleton
import com.reviewhub.designsystem.components.StatEmphasis
import com.reviewhub.designsystem.components.StatTile
import com.reviewhub.designsystem.theme.ReviewHubTokens
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.ScreenState

@Composable
fun HomeRoute(
    onOpenReview: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    HomeScreen(
        state = state,
        onRefresh = viewModel::onRefresh,
        onOpenReview = onOpenReview,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onRefresh: () -> Unit,
    onOpenReview: (String) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.home_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.home_refresh),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            ConnectionBanner(
                state = state.connectionState,
                onRetry = if (state.connectionState == ConnectionState.OFFLINE) onRefresh else null,
            )
            when (state.screenState) {
                ScreenState.LOADING -> HomeLoading()
                ScreenState.ERROR -> ErrorState(
                    message = state.errorMessage ?: "Reviews could not be loaded.",
                    onRetry = onRefresh,
                )
                ScreenState.EMPTY -> MessageState(
                    title = stringResource(R.string.home_empty_title),
                    message = stringResource(R.string.home_empty_message),
                )
                ScreenState.OFFLINE -> if (state.reviews.isEmpty()) {
                    MessageState(
                        title = stringResource(R.string.home_offline_title),
                        message = stringResource(R.string.home_offline_message),
                        actionLabel = stringResource(R.string.home_refresh),
                        onAction = onRefresh,
                    )
                } else {
                    HomeContent(
                        state = state,
                        onOpenReview = onOpenReview,
                        offline = true,
                    )
                }
                ScreenState.CONTENT -> HomeContent(
                    state = state,
                    onOpenReview = onOpenReview,
                    offline = false,
                )
            }
        }
    }
}

@Composable
private fun HomeLoading() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ReviewShimmerSkeleton()
        ReviewShimmerSkeleton()
        ReviewShimmerSkeleton()
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onOpenReview: (String) -> Unit,
    offline: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AverageRatingCard(state)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                value = state.needsAttention.size.toString(),
                label = stringResource(R.string.home_needs_attention),
                icon = Icons.Filled.PriorityHigh,
                modifier = Modifier.weight(1f),
                emphasis = if (state.needsAttention.isEmpty()) StatEmphasis.Success else StatEmphasis.Urgent,
            )
            StatTile(
                value = state.unansweredCount.toString(),
                label = stringResource(R.string.home_unanswered),
                icon = Icons.Outlined.Forum,
                modifier = Modifier.weight(1f),
            )
        }
        TrendCard(state)
        NeedsAttentionSection(
            reviews = state.needsAttention,
            onOpenReview = onOpenReview,
            offline = offline,
        )
    }
}

@Composable
private fun AverageRatingCard(state: HomeUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = ReviewHubTokens.elevation.card),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.home_average_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.averageRating != null) {
                    CountUpNumber(
                        value = state.averageRating,
                        decimals = 1,
                        style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    Text(
                        text = " / 5",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                } else {
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text(
                text = if (state.ratedReviewCount > 0) {
                    stringResource(R.string.home_average_caption, state.ratedReviewCount)
                } else {
                    stringResource(R.string.home_average_no_data)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(R.string.home_facebook_excluded),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun TrendCard(state: HomeUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = ReviewHubTokens.elevation.card),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Outlined.StarOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column {
                    Text(stringResource(R.string.home_trend_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.home_trend_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            RatingTrendChart(
                values = state.trend,
                contentDescription = stringResource(R.string.home_trend_subtitle),
            )
        }
    }
}

@Composable
private fun NeedsAttentionSection(
    reviews: List<Review>,
    onOpenReview: (String) -> Unit,
    offline: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.home_needs_attention_section),
            style = MaterialTheme.typography.titleLarge,
        )
        if (reviews.isEmpty()) {
            Text(
                text = stringResource(R.string.home_all_clear_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        reviews.forEach { review ->
            ReviewCard(
                review = review,
                relativeDate = relativeDate(review.createdAtEpochMillis),
                location = ReviewLocations.all.firstOrNull { it.id == review.locationId },
                sharedKey = "review-${review.id}",
                onClick = { onOpenReview(review.id) },
            )
        }
    }
}

@Composable
private fun relativeDate(timestamp: Long): String =
    DateUtils.getRelativeTimeSpanString(timestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
