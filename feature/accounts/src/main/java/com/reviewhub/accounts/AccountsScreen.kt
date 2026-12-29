package com.reviewhub.accounts

import android.content.Intent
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
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.designsystem.components.LoadingState
import com.reviewhub.designsystem.theme.ReviewHubTokens
import com.reviewhub.domain.model.BusinessLocation
import com.reviewhub.domain.model.ReplyState
import com.reviewhub.domain.model.ReplyStatus
import kotlinx.coroutines.launch

@Composable
fun AccountsRoute(
    onBack: () -> Unit,
    viewModel: AccountsViewModel = hiltViewModel(),
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    AccountsScreen(
        state = state,
        onBack = onBack,
        onSignIn = viewModel::onSignIn,
        onSignOut = viewModel::onSignOut,
        onConnect = viewModel::onConnect,
        onRefreshLocations = viewModel::onRefreshLocations,
        onLocationToggled = viewModel::onLocationToggled,
        onSync = viewModel::onSync,
        onReplySubmitted = viewModel::onReplySubmitted,
        onReplyDeleted = viewModel::onReplyDeleted,
        onMessageShown = viewModel::onMessageShown,
        onErrorShown = viewModel::onErrorShown,
        onFacebookConnect = viewModel::onFacebookConnect,
        onFacebookRefresh = viewModel::onFacebookRefresh,
        onFacebookPageToggled = viewModel::onFacebookPageToggled,
        onFacebookSync = viewModel::onFacebookSync,
        onFacebookDisconnect = viewModel::onFacebookDisconnect,
        onDeleteAccount = viewModel::onDeleteAccount,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    state: AccountsUiState,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onConnect: () -> Unit,
    onRefreshLocations: () -> Unit,
    onLocationToggled: (BusinessLocation, Boolean) -> Unit,
    onSync: () -> Unit,
    onReplySubmitted: (String, String) -> Unit,
    onReplyDeleted: (String) -> Unit,
    onMessageShown: () -> Unit,
    onErrorShown: () -> Unit,
    onFacebookConnect: () -> Unit,
    onFacebookRefresh: () -> Unit,
    onFacebookPageToggled: (com.reviewhub.domain.model.FacebookPage, Boolean) -> Unit,
    onFacebookSync: () -> Unit,
    onFacebookDisconnect: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.accounts_delete_title)) },
            text = { Text(stringResource(R.string.accounts_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.accounts_delete_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.accounts_delete_cancel))
                }
            },
        )
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        if (message.startsWith("https://accounts.google.com")) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(message)))
            }
        } else {
            snackbarHostState.showSnackbar(message)
        }
        onMessageShown()
    }

    LaunchedEffect(state.errorMessage) {
        val message = state.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onErrorShown()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.accounts_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.accounts_subtitle),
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
        if (!state.isLoaded) {
            LoadingState(
                label = com.reviewhub.designsystem.R.string.state_loading_reviews,
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (state.user == null) {
                SectionCard(title = stringResource(R.string.accounts_sign_in_title)) {
                    Text(
                        text = stringResource(R.string.accounts_sign_in_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onSignIn, enabled = !state.isBusy) {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.accounts_sign_in),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.accounts_demo_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@Column
            }

            SectionCard(title = stringResource(R.string.accounts_title)) {
                Text(
                    text = stringResource(
                        R.string.accounts_signed_in_as,
                        state.user.email ?: state.user.uid,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onSignOut) {
                    Text(stringResource(R.string.accounts_sign_out))
                }
            }

            SectionCard(title = stringResource(R.string.accounts_connection)) {
                Text(
                    text = if (state.connection.connected) {
                        stringResource(
                            R.string.accounts_connected,
                            state.connection.accountEmail ?: state.user.email ?: "",
                        )
                    } else {
                        stringResource(R.string.accounts_not_connected)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = onConnect, enabled = !state.isBusy) {
                    Icon(
                        imageVector = Icons.Outlined.Business,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.accounts_connect),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            SectionCard(title = stringResource(R.string.accounts_locations)) {
                if (state.locations.isEmpty()) {
                    Text(
                        text = stringResource(R.string.accounts_locations_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.locations.forEachIndexed { index, location ->
                        if (index > 0) HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = location.selected,
                                onCheckedChange = { checked -> onLocationToggled(location, checked) },
                            )
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(text = location.title, style = MaterialTheme.typography.bodyLarge)
                                location.address?.let { address ->
                                    Text(
                                        text = address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onRefreshLocations, enabled = !state.isBusy) {
                        Text(stringResource(R.string.accounts_refresh))
                    }
                    OutlinedButton(
                        onClick = onSync,
                        enabled = !state.isBusy && state.selectedLocationIds.isNotEmpty(),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(
                                if (state.isBusy) R.string.accounts_syncing else R.string.accounts_sync,
                            ),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            FacebookSection(
                facebook = state.facebook,
                enabled = !state.isBusy,
                onConnect = onFacebookConnect,
                onRefresh = onFacebookRefresh,
                onPageToggled = onFacebookPageToggled,
                onSync = onFacebookSync,
                onDisconnect = onFacebookDisconnect,
            )

            SectionCard(title = stringResource(R.string.accounts_privacy)) {
                val privacyUrl = stringResource(R.string.accounts_privacy_policy_url)
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, android.net.Uri.parse(privacyUrl)),
                            )
                        }
                    },
                ) {
                    Text(stringResource(R.string.accounts_privacy_policy))
                }
                TextButton(onClick = { showDeleteDialog = true }, enabled = !state.isBusy) {
                    Text(
                        text = stringResource(R.string.accounts_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            SectionCard(title = stringResource(R.string.accounts_replies)) {
                if (state.replyStates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.accounts_replies_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.replyStates.forEachIndexed { index, reply ->
                        if (index > 0) HorizontalDivider()
                        ReplyRow(
                            reply = reply,
                            enabled = !state.isBusy,
                            onSend = { comment -> onReplySubmitted(reply.reviewId, comment) },
                            onDelete = { onReplyDeleted(reply.reviewId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FacebookSection(
    facebook: com.reviewhub.domain.model.FacebookStatus,
    enabled: Boolean,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onPageToggled: (com.reviewhub.domain.model.FacebookPage, Boolean) -> Unit,
    onSync: () -> Unit,
    onDisconnect: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.facebook_section_title)) {
        if (facebook.needsReconnect) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.facebook_reconnect_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = stringResource(R.string.facebook_reconnect_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    TextButton(onClick = onConnect, enabled = enabled) {
                        Text(stringResource(R.string.facebook_reconnect_action))
                    }
                }
            }
        }

        Text(
            text = if (facebook.connected) {
                stringResource(R.string.facebook_connected, facebook.scopes.joinToString(", "))
            } else {
                stringResource(R.string.facebook_not_connected)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = stringResource(
                R.string.facebook_capabilities,
                capabilityLabel(facebook.readCapability),
                capabilityLabel(facebook.replyCapability),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (facebook.readCapability != com.reviewhub.domain.model.CapabilityState.CONFIRMED) {
            Text(
                text = facebook.readReason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (facebook.pages.isEmpty()) {
            Text(
                text = stringResource(R.string.facebook_pages_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            facebook.pages.forEachIndexed { index, page ->
                if (index > 0) HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = page.selected,
                        onCheckedChange = { checked -> onPageToggled(page, checked) },
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(text = page.name, style = MaterialTheme.typography.bodyLarge)
                        page.category?.let { category ->
                            Text(
                                text = category,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = if (facebook.connected) onRefresh else onConnect, enabled = enabled) {
                Text(
                    stringResource(
                        if (facebook.connected) R.string.facebook_refresh else R.string.facebook_connect,
                    ),
                )
            }
            OutlinedButton(
                onClick = onSync,
                enabled = enabled && facebook.pages.any { it.selected },
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudSync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.facebook_sync),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (facebook.connected) {
                TextButton(onClick = onDisconnect, enabled = enabled) {
                    Text(stringResource(R.string.facebook_disconnect))
                }
            }
        }
    }
}

@Composable
private fun capabilityLabel(state: com.reviewhub.domain.model.CapabilityState): String = stringResource(
    when (state) {
        com.reviewhub.domain.model.CapabilityState.CONFIRMED -> R.string.facebook_capability_confirmed
        com.reviewhub.domain.model.CapabilityState.NEEDS_APPROVAL -> R.string.facebook_capability_needs_approval
        com.reviewhub.domain.model.CapabilityState.UNAVAILABLE -> R.string.facebook_capability_unavailable
    },
)

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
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
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ReplyRow(
    reply: ReplyState,
    enabled: Boolean,
    onSend: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var draft by remember(reply.reviewId) { mutableStateOf(reply.replyComment.orEmpty()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = reply.reviewId,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            StatusChip(reply.status)
        }
        val rejectionReason = reply.reason
        if (reply.status == ReplyStatus.REJECTED && rejectionReason != null) {
            Text(
                text = stringResource(R.string.accounts_rejected_reason, rejectionReason),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        val pendingError = reply.errorMessage
        if (reply.status == ReplyStatus.PENDING && pendingError != null) {
            Text(
                text = stringResource(R.string.accounts_pending_error, pendingError),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.accounts_reply_hint)) },
            minLines = 2,
            maxLines = 5,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onSend(draft) }, enabled = enabled && draft.isNotBlank()) {
                Text(stringResource(R.string.accounts_send))
            }
            if (reply.status == ReplyStatus.APPROVED) {
                TextButton(onClick = onDelete, enabled = enabled) {
                    Text(stringResource(R.string.accounts_delete_reply))
                }
            }
        }
    }
}

@Composable
private fun StatusChip(status: ReplyStatus) {
    val (label, container, content) = when (status) {
        ReplyStatus.APPROVED -> Triple(
            stringResource(R.string.accounts_status_approved),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )

        ReplyStatus.REJECTED -> Triple(
            stringResource(R.string.accounts_status_rejected),
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )

        ReplyStatus.PENDING -> Triple(
            stringResource(R.string.accounts_status_pending),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
