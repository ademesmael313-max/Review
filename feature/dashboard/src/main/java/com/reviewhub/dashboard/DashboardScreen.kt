package com.reviewhub.dashboard

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.dashboard.R
import com.reviewhub.designsystem.components.ErrorState
import com.reviewhub.designsystem.components.LoadingState
import com.reviewhub.designsystem.components.ReviewCard
import com.reviewhub.designsystem.components.SummaryCard
import com.reviewhub.designsystem.R as DesignR
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.model.roundedToOneDecimal
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.outlined.StarOutline
import android.text.format.DateUtils

@Composable
fun DashboardRoute(
    onReviewSelected: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(
        state = uiState.value,
        onFilterSelected = viewModel::onFilterSelected,
        onReviewSelected = onReviewSelected,
        onRetry = viewModel::onRetry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onFilterSelected: (ReviewFilter) -> Unit,
    onReviewSelected: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.dashboard_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = stringResource(R.string.dashboard_shop_name),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingState(
                label = DesignR.string.state_loading_reviews,
                modifier = Modifier.padding(padding),
            )
            state.hasError -> ErrorState(
                message = stringResource(R.string.dashboard_error_message),
                onRetry = onRetry,
                modifier = Modifier.padding(padding),
            )
            else -> DashboardContent(
                state = state,
                onFilterSelected = onFilterSelected,
                onReviewSelected = onReviewSelected,
                contentPadding = padding,
            )
        }
    }
}

@Composable
private fun DashboardContent(
    state: DashboardUiState,
    onFilterSelected: (ReviewFilter) -> Unit,
    onReviewSelected: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            DemoNotice()
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard(
                    value = state.attentionCount.toString(),
                    label = stringResource(R.string.dashboard_needs_attention),
                    icon = Icons.Filled.PriorityHigh,
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    value = state.averageRating?.let {
                        stringResource(R.string.dashboard_average_value, it.roundedToOneDecimal())
                    } ?: stringResource(R.string.dashboard_no_rating),
                    label = stringResource(R.string.dashboard_average_rating),
                    icon = Icons.Outlined.StarOutline,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            FilterChips(
                selected = state.filter,
                onSelected = onFilterSelected,
            )
        }
        item {
            Text(
                text = pluralStringResource(
                    R.plurals.dashboard_review_count,
                    state.visibleReviews.size,
                    state.visibleReviews.size,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.visibleReviews.isEmpty()) {
            item {
                com.reviewhub.designsystem.components.MessageState(
                    title = stringResource(R.string.dashboard_empty_title),
                    message = stringResource(R.string.dashboard_empty_message),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp),
                )
            }
        } else {
            items(
                items = state.visibleReviews,
                key = Review::id,
            ) { review ->
                ReviewCard(
                    review = review,
                    relativeDate = rememberRelativeDate(review.createdAtEpochMillis),
                    onClick = { onReviewSelected(review.id) },
                )
            }
        }
    }
}

@Composable
private fun DemoNotice() {
    Text(
        text = stringResource(R.string.dashboard_demo_notice),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    )
}

@Composable
private fun FilterChips(
    selected: ReviewFilter,
    onSelected: (ReviewFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReviewFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelected(filter) },
                label = { Text(stringResource(filter.labelRes)) },
            )
        }
    }
}

@Composable
private fun rememberRelativeDate(timestamp: Long): String {
    val configuration = LocalConfiguration.current
    return remember(timestamp, configuration.locales) {
        DateUtils.getRelativeTimeSpanString(
            timestamp,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
        ).toString()
    }
}

@get:StringRes
private val ReviewFilter.labelRes: Int
    get() = when (this) {
        ReviewFilter.ALL -> R.string.filter_all
        ReviewFilter.NEEDS_ATTENTION -> R.string.filter_needs_attention
        ReviewFilter.LOW_RATINGS -> R.string.filter_low_ratings
    }
