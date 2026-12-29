package com.reviewhub.reviewdetail

import android.text.format.DateUtils
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.reviewdetail.R
import com.reviewhub.designsystem.components.ConnectionBanner
import com.reviewhub.designsystem.components.ErrorState
import com.reviewhub.designsystem.components.LoadingState
import com.reviewhub.designsystem.components.LocationBadge
import com.reviewhub.designsystem.components.LocalReviewAnimatedVisibilityScope
import com.reviewhub.designsystem.components.LocalReviewSharedTransitionScope
import com.reviewhub.designsystem.components.MessageState
import com.reviewhub.designsystem.components.ReviewAvatar
import com.reviewhub.designsystem.components.SourceRating
import com.reviewhub.designsystem.components.reviewSharedElement
import com.reviewhub.designsystem.R as DesignR
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewEvent
import com.reviewhub.domain.model.ReviewEventType
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.ScreenState

const val REVIEW_ID_ARG = "reviewId"
const val REVIEW_DETAIL_ROUTE = "review/{$REVIEW_ID_ARG}"

fun reviewDetailRoute(reviewId: String) = "review/$reviewId"

fun reviewSharedKey(reviewId: String) = "review-$reviewId"

@Composable
fun ReviewDetailRoute(
    reviewId: String,
    onBack: () -> Unit,
    onOpenDrafts: (String) -> Unit,
    viewModel: ReviewDetailViewModel = hiltViewModel(),
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()
    ReviewDetailScreen(
        state = uiState.value,
        onBack = onBack,
        onDraftChanged = viewModel::onDraftChanged,
        onSendClicked = viewModel::onSendClicked,
        onRefresh = viewModel::onRefresh,
        onOpenDrafts = onOpenDrafts,
        onManualAction = viewModel::onManualAction,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewDetailScreen(
    state: ReviewDetailUiState,
    onBack: () -> Unit,
    onDraftChanged: (String) -> Unit,
    onSendClicked: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDrafts: (String) -> Unit,
    onManualAction: (String, com.reviewhub.domain.model.ManualAction) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val sentMessage = stringResource(R.string.reply_sent_message)
    val failedMessage = stringResource(R.string.reply_failed_message)

    LaunchedEffect(state.sendStatus) {
        when (state.sendStatus) {
            ReplySendStatus.SENT -> snackbarHostState.showSnackbar(sentMessage)
            ReplySendStatus.FAILED -> snackbarHostState.showSnackbar(failedMessage)
            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.review_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(DesignR.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { state.review?.let { onOpenDrafts(it.id) } },
                        enabled = state.review != null,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = stringResource(R.string.review_draft_replies),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (state.review != null && state.screenState == ScreenState.CONTENT) {
                ReplyActionBar(
                    state = state,
                    onSendClicked = onSendClicked,
                    onManualAction = onManualAction,
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ConnectionBanner(
                state = state.connectionState,
                onRetry = if (state.connectionState == ConnectionState.OFFLINE) onRefresh else null,
            )
            when (state.screenState) {
                ScreenState.LOADING -> LoadingState(label = DesignR.string.state_loading_reviews)
                ScreenState.ERROR -> ErrorState(
                    message = state.errorMessage ?: stringResource(DesignR.string.state_error_title),
                    onRetry = onRefresh,
                )
                ScreenState.EMPTY -> MessageState(
                    title = stringResource(R.string.review_not_found_title),
                    message = stringResource(R.string.review_not_found_message),
                    actionLabel = stringResource(R.string.action_back_to_reviews),
                    onAction = onBack,
                )
                ScreenState.OFFLINE, ScreenState.CONTENT -> {
                    val review = state.review
                    if (review == null) {
                        MessageState(
                            title = stringResource(R.string.review_not_found_title),
                            message = stringResource(R.string.review_not_found_message),
                            actionLabel = stringResource(R.string.action_back_to_reviews),
                            onAction = onBack,
                        )
                    } else {
                        ReviewDetailContent(
                            state = state,
                            review = review,
                            onDraftChanged = onDraftChanged,
                            contentPadding = padding,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun ReviewDetailContent(
    state: ReviewDetailUiState,
    review: Review,
    onDraftChanged: (String) -> Unit,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
) {
    val sharedScope = LocalReviewSharedTransitionScope.current
    val animatedScope = LocalReviewAnimatedVisibilityScope.current
    val sharedModifier = if (sharedScope != null && animatedScope != null) {
        with(sharedScope) { reviewSharedElement(reviewSharedKey(review.id), animatedScope) }
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = sharedModifier,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReviewAvatar(name = review.reviewerName, imageUrl = review.avatarUrl)
            Column {
                Text(
                    text = review.reviewerName,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = DateUtils.getRelativeTimeSpanString(
                        review.createdAtEpochMillis,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                    ).toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SourceRating(review = review)
            ReviewLocations.all.firstOrNull { it.id == review.locationId }?.let { location ->
                LocationBadge(location = location)
            }
        }

        Text(
            text = review.comment,
            style = MaterialTheme.typography.bodyLarge,
        )

        HorizontalDivider()

        HistoryTimeline(history = review.history)

        review.reply?.let { reply ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.current_owner_reply),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = reply.comment,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        HorizontalDivider()

        OutlinedTextField(
            value = state.draftReply,
            onValueChange = onDraftChanged,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(
                    stringResource(
                        if (review.reply == null) {
                            R.string.write_reply_label
                        } else {
                            R.string.edit_reply_label
                        },
                    ),
                )
            },
            supportingText = { Text(stringResource(R.string.reply_manual_notice)) },
            minLines = 4,
            maxLines = 8,
        )
    }
}

@Composable
private fun HistoryTimeline(history: List<ReviewEvent>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.review_history_title), style = MaterialTheme.typography.titleMedium)
        history.forEach { event ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = when (event.type) {
                        ReviewEventType.RECEIVED -> Icons.Outlined.Forum
                        ReviewEventType.REPLIED -> Icons.Outlined.CheckCircle
                        ReviewEventType.MARKED_HANDLED -> Icons.Outlined.CheckCircle
                        ReviewEventType.REOPENED -> Icons.Outlined.Schedule
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            when (event.type) {
                                ReviewEventType.RECEIVED -> R.string.review_event_received
                                ReviewEventType.REPLIED -> R.string.review_event_replied
                                ReviewEventType.MARKED_HANDLED -> R.string.review_event_handled
                                ReviewEventType.REOPENED -> R.string.review_event_reopened
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = DateUtils.getRelativeTimeSpanString(
                            event.timestampEpochMillis,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS,
                        ).toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FacebookReplyFallback(
    review: com.reviewhub.domain.model.Review,
    state: ReviewDetailUiState,
    onManualAction: (String, com.reviewhub.domain.model.ManualAction) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val replyText = state.draftReply.ifBlank { review.reply?.comment.orEmpty() }
    val pageUrl = if (review.locationId.startsWith("location_")) {
        "https://www.facebook.com/"
    } else {
        "https://www.facebook.com/${review.locationId}/reviews"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.review_facebook_reply_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText("Review reply", replyText),
                    )
                    onManualAction(review.id, com.reviewhub.domain.model.ManualAction.COPIED)
                },
                enabled = replyText.isNotBlank(),
            ) {
                Text(stringResource(R.string.review_facebook_copy_reply))
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(pageUrl)),
                        )
                    }
                    onManualAction(review.id, com.reviewhub.domain.model.ManualAction.OPENED)
                },
            ) {
                Text(stringResource(R.string.review_facebook_open))
            }
        }
    }
}

@Composable
private fun ReplyActionBar(
    state: ReviewDetailUiState,
    onSendClicked: () -> Unit,
    onManualAction: (String, com.reviewhub.domain.model.ManualAction) -> Unit,
) {
    val review = state.review
    if (review != null && review.source == com.reviewhub.domain.model.ReviewSource.FACEBOOK) {
        FacebookReplyFallback(review = review, state = state, onManualAction = onManualAction)
        return
    }
    val haptics = com.reviewhub.designsystem.components.rememberHaptics()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = {
                haptics(com.reviewhub.designsystem.components.HapticCue.SUCCESS)
                onSendClicked()
            },
            enabled = state.canSend,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(top = 4.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
            )
            Text(
                text = stringResource(
                    when {
                        state.sendStatus == ReplySendStatus.SENDING -> R.string.sending_reply
                        state.review?.reply == null -> R.string.send_reply
                        else -> R.string.update_reply
                    },
                ),
                modifier = Modifier.padding(start = 8.dp),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
