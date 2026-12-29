package com.reviewhub.replydraft

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.designsystem.components.ErrorBanner
import com.reviewhub.designsystem.components.LoadingState
import com.reviewhub.designsystem.components.MessageState
import com.reviewhub.designsystem.components.ReviewPrimaryButton
import com.reviewhub.designsystem.components.ReviewTextButton
import com.reviewhub.designsystem.components.SourceRating
import com.reviewhub.designsystem.theme.ReviewHubTokens
import com.reviewhub.domain.model.ReplyTone

@Composable
fun ReplyDraftRoute(
    reviewId: String,
    onBack: () -> Unit,
    viewModel: ReplyDraftViewModel = hiltViewModel(),
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    ReplyDraftScreen(
        state = state,
        onBack = onBack,
        onToneSelected = viewModel::onToneSelected,
        onOwnerNotesChanged = viewModel::onOwnerNotesChanged,
        onGenerate = viewModel::onGenerate,
        onDraftChanged = viewModel::onDraftChanged,
        onSaveDraft = viewModel::onSaveDraft,
        onApplyTemplate = viewModel::onApplyTemplate,
        onDeleteTemplate = viewModel::onDeleteTemplate,
        onTemplateSavedShown = viewModel::onTemplateSavedShown,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplyDraftScreen(
    state: ReplyDraftUiState,
    onBack: () -> Unit,
    onToneSelected: (ReplyTone) -> Unit,
    onOwnerNotesChanged: (String) -> Unit,
    onGenerate: () -> Unit,
    onDraftChanged: (Int, String) -> Unit,
    onSaveDraft: (Int) -> Unit,
    onApplyTemplate: (com.reviewhub.domain.model.ReplyTemplate) -> Unit,
    onDeleteTemplate: (com.reviewhub.domain.model.ReplyTemplate) -> Unit,
    onTemplateSavedShown: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val savedMessage = stringResource(R.string.reply_draft_template_saved)
    var skipReveal by remember(state.drafts) { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(state.lastSavedTemplateId) {
        val id = state.lastSavedTemplateId ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(savedMessage)
        onTemplateSavedShown()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.reply_draft_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.reply_draft_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(com.reviewhub.designsystem.R.string.action_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            state.isLoadingReview -> LoadingState(
                label = R.string.reply_draft_loading_review,
                modifier = Modifier.padding(padding),
            )

            state.review == null -> MessageState(
                title = stringResource(com.reviewhub.designsystem.R.string.state_error_title),
                message = stringResource(R.string.reply_draft_review_missing),
                actionLabel = stringResource(com.reviewhub.designsystem.R.string.action_back),
                onAction = onBack,
                modifier = Modifier.padding(padding),
            )

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ReviewContextCard(state = state)
                ToneSelector(selected = state.tone, onSelected = onToneSelected)
                OutlinedTextField(
                    value = state.ownerNotes,
                    onValueChange = onOwnerNotesChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.reply_draft_notes)) },
                    supportingText = { Text(stringResource(R.string.reply_draft_notes_hint)) },
                    minLines = 2,
                    maxLines = 5,
                )
                ReviewPrimaryButton(
                    labelRes = if (state.drafts.isEmpty()) {
                        R.string.reply_draft_generate
                    } else {
                        R.string.reply_draft_regenerate
                    },
                    onClick = onGenerate,
                    enabled = state.canGenerate,
                    icon = Icons.Outlined.AutoAwesome,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.isGenerating) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(R.string.reply_draft_generating),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.errorMessage?.let { message ->
                    ErrorBanner(message = message, onRetry = onGenerate)
                }
                state.warning?.let { warning ->
                    WarningCard(warning = warning)
                }
                DraftsSection(
                    state = state,
                    skipReveal = skipReveal,
                    onSkip = { skipReveal = true },
                    editingIndex = editingIndex,
                    onEdit = { index -> editingIndex = index },
                    onDoneEditing = { editingIndex = null },
                    onDraftChanged = onDraftChanged,
                    onSaveDraft = { index -> onSaveDraft(index) },
                )
                TemplatesSection(
                    templates = state.savedTemplates,
                    onUse = onApplyTemplate,
                    onDelete = onDeleteTemplate,
                )
            }
        }
    }
}

@Composable
private fun ReviewContextCard(state: ReplyDraftUiState) {
    val review = state.review ?: return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = ReviewHubTokens.elevation.card),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = review.reviewerName,
                style = MaterialTheme.typography.titleMedium,
            )
            SourceRating(review = review)
            Text(
                text = review.comment,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ToneSelector(selected: ReplyTone, onSelected: (ReplyTone) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.reply_draft_tone), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReplyTone.entries.forEach { tone ->
                FilterChip(
                    selected = selected == tone,
                    onClick = { onSelected(tone) },
                    label = {
                        Text(
                            stringResource(
                                when (tone) {
                                    ReplyTone.WARM -> R.string.reply_draft_tone_warm
                                    ReplyTone.PROFESSIONAL -> R.string.reply_draft_tone_professional
                                    ReplyTone.SHORT -> R.string.reply_draft_tone_short
                                },
                            ),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
    }
}

@Composable
private fun WarningCard(warning: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = stringResource(R.string.reply_draft_warning_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Text(
                text = warning,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun DraftsSection(
    state: ReplyDraftUiState,
    skipReveal: Boolean,
    onSkip: () -> Unit,
    editingIndex: Int?,
    onEdit: (Int) -> Unit,
    onDoneEditing: () -> Unit,
    onDraftChanged: (Int, String) -> Unit,
    onSaveDraft: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.drafts.isEmpty()) {
            MessageState(
                title = stringResource(R.string.reply_draft_empty_title),
                message = stringResource(R.string.reply_draft_empty_message),
            )
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(stringResource(R.string.reply_draft_drafts), style = MaterialTheme.typography.titleLarge)
                Text(
                    text = stringResource(R.string.reply_draft_language, state.language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!skipReveal) {
                ReviewTextButton(labelRes = R.string.reply_draft_skip, onClick = onSkip)
            }
        }

        state.drafts.forEachIndexed { index, draft ->
            DraftCard(
                index = index,
                draft = draft,
                skipReveal = skipReveal,
                isEditing = editingIndex == index,
                onEdit = { onEdit(index) },
                onDoneEditing = onDoneEditing,
                onDraftChanged = { text -> onDraftChanged(index, text) },
                onSave = { onSaveDraft(index) },
            )
        }
    }
}

@Composable
private fun DraftCard(
    index: Int,
    draft: String,
    skipReveal: Boolean,
    isEditing: Boolean,
    onEdit: () -> Unit,
    onDoneEditing: () -> Unit,
    onDraftChanged: (String) -> Unit,
    onSave: () -> Unit,
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.reply_draft_number, index + 1),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row {
                    IconButton(onClick = if (isEditing) onDoneEditing else onEdit) {
                        Icon(
                            imageVector = if (isEditing) Icons.Outlined.Check else Icons.Outlined.Edit,
                            contentDescription = stringResource(
                                if (isEditing) R.string.reply_draft_done else R.string.reply_draft_edit,
                            ),
                        )
                    }
                    IconButton(onClick = onSave) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdd,
                            contentDescription = stringResource(R.string.reply_draft_save_template),
                        )
                    }
                }
            }
            if (isEditing) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChanged,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 8,
                )
            } else {
                TypingRevealText(
                    text = draft,
                    skip = skipReveal,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun TemplatesSection(
    templates: List<com.reviewhub.domain.model.ReplyTemplate>,
    onUse: (com.reviewhub.domain.model.ReplyTemplate) -> Unit,
    onDelete: (com.reviewhub.domain.model.ReplyTemplate) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.reply_draft_templates), style = MaterialTheme.typography.titleLarge)
        if (templates.isEmpty()) {
            Text(
                text = stringResource(R.string.reply_draft_templates_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        templates.forEach { template ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = template.text,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = template.tone.apiValue,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onUse(template) }) {
                        Text(stringResource(R.string.reply_draft_use_template))
                    }
                    IconButton(onClick = { onDelete(template) }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.reply_draft_delete_template),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
