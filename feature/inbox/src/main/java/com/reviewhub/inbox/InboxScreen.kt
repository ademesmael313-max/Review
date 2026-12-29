package com.reviewhub.inbox

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.designsystem.components.ConnectionBanner
import com.reviewhub.designsystem.components.ErrorState
import com.reviewhub.designsystem.components.CelebrationState
import com.reviewhub.designsystem.components.HapticCue
import com.reviewhub.designsystem.components.rememberHaptics
import com.reviewhub.designsystem.components.MessageState
import com.reviewhub.designsystem.components.ReviewCard
import com.reviewhub.designsystem.components.ReviewShimmerSkeleton
import com.reviewhub.designsystem.components.locationLabel
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.InboxFilters
import com.reviewhub.domain.model.RatingBand
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.ReviewSource
import com.reviewhub.domain.model.ScreenState
import kotlinx.coroutines.launch

@Composable
fun InboxRoute(
    onOpenReview: (String) -> Unit,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    InboxScreen(
        state = state,
        onQueryChanged = viewModel::onQueryChanged,
        onSourceSelected = viewModel::onSourceSelected,
        onLocationSelected = viewModel::onLocationSelected,
        onRatingBandSelected = viewModel::onRatingBandSelected,
        onUnansweredToggled = viewModel::onUnansweredToggled,
        onClearFilters = viewModel::onClearFilters,
        onRefresh = viewModel::onRefresh,
        onMarkHandled = viewModel::onMarkHandled,
        onUndoHandled = viewModel::onUndoHandled,
        onHandledMessageShown = viewModel::onHandledMessageShown,
        onOpenReview = onOpenReview,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    state: InboxUiState,
    onQueryChanged: (String) -> Unit,
    onSourceSelected: (ReviewSource?) -> Unit,
    onLocationSelected: (String?) -> Unit,
    onRatingBandSelected: (RatingBand?) -> Unit,
    onUnansweredToggled: () -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onMarkHandled: (Review) -> Unit,
    onUndoHandled: () -> Unit,
    onHandledMessageShown: () -> Unit,
    onOpenReview: (String) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showFilterSheet by remember { mutableStateOf(false) }
    val handledMessage = stringResource(R.string.inbox_handled_snackbar)
    val undoLabel = stringResource(R.string.inbox_undo)

    val haptics = rememberHaptics()

    // The subtitle is the only place that reads the counts, so it recomposes on its own
    // while the list keeps its stable per-review keys.
    val subtitle by remember(state.allReviews) {
        derivedStateOf { state.allReviews.size to state.attentionCount }
    }

    LaunchedEffect(state.lastHandled?.id) {
        val handled = state.lastHandled ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = handledMessage,
            actionLabel = undoLabel,
        )
        if (result == SnackbarResult.ActionPerformed) {
            haptics(HapticCue.LIGHT)
            onUndoHandled()
        }
        onHandledMessageShown()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.inbox_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.inbox_subtitle, subtitle.first, subtitle.second),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.inbox_refresh),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ConnectionBanner(
                state = state.connectionState,
                onRetry = if (state.connectionState == ConnectionState.OFFLINE) onRefresh else null,
            )
            InboxControls(
                state = state,
                onQueryChanged = onQueryChanged,
                onSourceSelected = onSourceSelected,
                onUnansweredToggled = onUnansweredToggled,
                onOpenFilters = { showFilterSheet = true },
            )
            when (state.screenState) {
                ScreenState.LOADING -> InboxLoading()
                ScreenState.ERROR -> ErrorState(
                    message = state.errorMessage ?: "Reviews could not be loaded.",
                    onRetry = onRefresh,
                )
                ScreenState.EMPTY -> MessageState(
                    title = stringResource(R.string.inbox_empty_title),
                    message = stringResource(R.string.inbox_empty_message),
                )
                ScreenState.CONTENT, ScreenState.OFFLINE -> InboxList(
                    state = state,
                    onRefresh = onRefresh,
                    onMarkHandled = onMarkHandled,
                    onClearFilters = onClearFilters,
                    onOpenReview = onOpenReview,
                )
            }
        }
    }

    if (showFilterSheet) {
        FilterSheet(
            filters = state.filters,
            onSourceSelected = onSourceSelected,
            onLocationSelected = onLocationSelected,
            onRatingBandSelected = onRatingBandSelected,
            onUnansweredToggled = onUnansweredToggled,
            onClear = onClearFilters,
            onDismiss = { showFilterSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxControls(
    state: InboxUiState,
    onQueryChanged: (String) -> Unit,
    onSourceSelected: (ReviewSource?) -> Unit,
    onUnansweredToggled: () -> Unit,
    onOpenFilters: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onQueryChanged,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChanged("") }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.inbox_search_clear),
                        )
                    }
                }
            },
            placeholder = { Text(stringResource(R.string.inbox_search_placeholder)) },
            singleLine = true,
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = state.filters.source == null,
                onClick = { onSourceSelected(null) },
                label = { Text(stringResource(R.string.inbox_source_all)) },
            )
            FilterChip(
                selected = state.filters.source == ReviewSource.GOOGLE,
                onClick = { onSourceSelected(ReviewSource.GOOGLE) },
                label = { Text(stringResource(R.string.inbox_source_google)) },
            )
            FilterChip(
                selected = state.filters.source == ReviewSource.FACEBOOK,
                onClick = { onSourceSelected(ReviewSource.FACEBOOK) },
                label = { Text(stringResource(R.string.inbox_source_facebook)) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = state.filters.activeFilterCount > 0,
                onClick = onOpenFilters,
                leadingIcon = { Icon(Icons.Outlined.FilterList, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = {
                    Text(
                        if (state.filters.activeFilterCount > 0) {
                            stringResource(R.string.inbox_filter_active, state.filters.activeFilterCount)
                        } else {
                            stringResource(R.string.inbox_filter)
                        },
                    )
                },
            )
            FilterChip(
                selected = state.filters.unansweredOnly,
                onClick = onUnansweredToggled,
                label = { Text(stringResource(R.string.inbox_unanswered_only)) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxList(
    state: InboxUiState,
    onRefresh: () -> Unit,
    onMarkHandled: (Review) -> Unit,
    onClearFilters: () -> Unit,
    onOpenReview: (String) -> Unit,
) {
    if (state.allReviews.isEmpty()) {
        MessageState(
            title = stringResource(R.string.inbox_offline_title),
            message = stringResource(R.string.inbox_offline_message),
            actionLabel = stringResource(R.string.inbox_refresh),
            onAction = onRefresh,
        )
        return
    }
    if (state.shouldCelebrate) {
        CelebrationState(
            title = stringResource(R.string.inbox_celebration_title),
            message = stringResource(R.string.inbox_celebration_message),
        )
        return
    }
    if (state.hasNoMatches) {
        MessageState(
            title = stringResource(R.string.inbox_no_matches_title),
            message = stringResource(R.string.inbox_no_matches_message),
            actionLabel = stringResource(R.string.inbox_clear_filters),
            onAction = onClearFilters,
        )
        return
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.visibleReviews, key = { it.id }) { review ->
                SwipeableReviewRow(
                    review = review,
                    onMarkHandled = onMarkHandled,
                    onOpenReview = onOpenReview,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableReviewRow(
    review: Review,
    onMarkHandled: (Review) -> Unit,
    onOpenReview: (String) -> Unit,
) {
    val haptics = rememberHaptics()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    haptics(HapticCue.SUCCESS)
                    onMarkHandled(review)
                    true
                }

                SwipeToDismissBoxValue.StartToEnd -> {
                    haptics(HapticCue.LIGHT)
                    onOpenReview(review.id)
                    false
                }

                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    LaunchedEffect(review.handled) {
        if (review.handled) dismissState.reset()
    }

    val dismissDirection = dismissState.dismissDirection
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        backgroundContent = {
            val replying = dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (replying) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                    )
                    .padding(horizontal = 24.dp),
                contentAlignment = if (replying) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (replying) Icons.Outlined.Reply else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (replying) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                    Text(
                        text = stringResource(
                            if (replying) R.string.inbox_reply_swipe else R.string.inbox_mark_handled,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (replying) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                }
            }
        },
    ) {
        ReviewCard(
            review = review,
            relativeDate = relativeDate(review.createdAtEpochMillis),
            location = ReviewLocations.all.firstOrNull { it.id == review.locationId },
            sharedKey = "review-${review.id}",
            onClick = {
                haptics(HapticCue.LIGHT)
                onOpenReview(review.id)
            },
        )
    }
}

@Composable
private fun InboxLoading() {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ReviewShimmerSkeleton()
        ReviewShimmerSkeleton()
        ReviewShimmerSkeleton()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    filters: InboxFilters,
    onSourceSelected: (ReviewSource?) -> Unit,
    onLocationSelected: (String?) -> Unit,
    onRatingBandSelected: (RatingBand?) -> Unit,
    onUnansweredToggled: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.inbox_filter), style = MaterialTheme.typography.titleLarge)

            FilterSection(R.string.inbox_sheet_source) {
                ChipRow {
                    Chip(
                        selected = filters.source == null,
                        label = stringResource(R.string.inbox_source_all),
                        onClick = { onSourceSelected(null) },
                    )
                    Chip(
                        selected = filters.source == ReviewSource.GOOGLE,
                        label = stringResource(R.string.inbox_source_google),
                        onClick = { onSourceSelected(ReviewSource.GOOGLE) },
                    )
                    Chip(
                        selected = filters.source == ReviewSource.FACEBOOK,
                        label = stringResource(R.string.inbox_source_facebook),
                        onClick = { onSourceSelected(ReviewSource.FACEBOOK) },
                    )
                }
            }

            FilterSection(R.string.inbox_sheet_location) {
                ChipRow {
                    Chip(
                        selected = filters.locationId == null,
                        label = stringResource(R.string.inbox_location_all),
                        onClick = { onLocationSelected(null) },
                    )
                    ReviewLocations.all.forEach { location ->
                        Chip(
                            selected = filters.locationId == location.id,
                            label = locationLabel(location),
                            onClick = { onLocationSelected(location.id) },
                        )
                    }
                }
            }

            FilterSection(R.string.inbox_sheet_rating) {
                ChipRow {
                    Chip(
                        selected = filters.ratingBand == null,
                        label = stringResource(R.string.inbox_rating_all),
                        onClick = { onRatingBandSelected(null) },
                    )
                    Chip(
                        selected = filters.ratingBand == RatingBand.LOW,
                        label = stringResource(R.string.inbox_rating_low),
                        onClick = { onRatingBandSelected(RatingBand.LOW) },
                    )
                    Chip(
                        selected = filters.ratingBand == RatingBand.MID,
                        label = stringResource(R.string.inbox_rating_mid),
                        onClick = { onRatingBandSelected(RatingBand.MID) },
                    )
                    Chip(
                        selected = filters.ratingBand == RatingBand.HIGH,
                        label = stringResource(R.string.inbox_rating_high),
                        onClick = { onRatingBandSelected(RatingBand.HIGH) },
                    )
                }
                Text(
                    text = stringResource(R.string.inbox_sheet_rating_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FilterSection(R.string.inbox_sheet_unanswered) {
                ChipRow {
                    Chip(
                        selected = filters.unansweredOnly,
                        label = stringResource(R.string.inbox_unanswered_only),
                        onClick = onUnansweredToggled,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.inbox_sheet_clear))
                }
                androidx.compose.material3.Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.inbox_sheet_done))
                }
            }
        }
    }
}

@Composable
private fun FilterSection(
    @androidx.annotation.StringRes titleRes: Int,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun Chip(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

@Composable
private fun relativeDate(timestamp: Long): String =
    DateUtils.getRelativeTimeSpanString(timestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
