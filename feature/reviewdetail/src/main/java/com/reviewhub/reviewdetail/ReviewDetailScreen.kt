package com.reviewhub.reviewdetail

import android.text.format.DateUtils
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.reviewdetail.R
import com.reviewhub.designsystem.components.LoadingState
import com.reviewhub.designsystem.components.MessageState
import com.reviewhub.designsystem.components.RatingStars
import com.reviewhub.designsystem.R as DesignR

const val REVIEW_ID_ARG = "reviewId"
const val REVIEW_DETAIL_ROUTE = "review/{$REVIEW_ID_ARG}"

fun reviewDetailRoute(reviewId: String) = "review/$reviewId"

@Composable
fun ReviewDetailRoute(
    reviewId: String,
    onBack: () -> Unit,
    viewModel: ReviewDetailViewModel = hiltViewModel(),
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()
    ReviewDetailScreen(
        state = uiState.value,
        onBack = onBack,
        onDraftChanged = viewModel::onDraftChanged,
        onSendClicked = viewModel::onSendClicked,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewDetailScreen(
    state: ReviewDetailUiState,
    onBack: () -> Unit,
    onDraftChanged: (String) -> Unit,
    onSendClicked: () -> Unit,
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
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (state.review != null) {
                ReplyActionBar(
                    state = state,
                    onSendClicked = onSendClicked,
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingState(
                label = DesignR.string.state_loading_reviews,
                modifier = Modifier.padding(padding),
            )
            state.isNotFound || state.review == null -> MessageState(
                title = stringResource(R.string.review_not_found_title),
                message = stringResource(R.string.review_not_found_message),
                actionLabel = stringResource(R.string.action_back_to_reviews),
                onAction = onBack,
                modifier = Modifier.padding(padding),
            )
            else -> ReviewDetailContent(
                state = state,
                onDraftChanged = onDraftChanged,
                contentPadding = padding,
            )
        }
    }
}

@Composable
private fun ReviewDetailContent(
    state: ReviewDetailUiState,
    onDraftChanged: (String) -> Unit,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
) {
    val review = state.review ?: return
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = review.reviewerName,
                style = MaterialTheme.typography.titleLarge,
            )
            RatingStars(rating = review.rating)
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

        Text(
            text = review.comment,
            style = MaterialTheme.typography.bodyLarge,
        )

        if (review.reply != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.current_owner_reply),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = review.reply.comment,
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
private fun ReplyActionBar(
    state: ReviewDetailUiState,
    onSendClicked: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onSendClicked,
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
}
