package com.reviewhub.billing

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
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.designsystem.components.LoadingState
import com.reviewhub.designsystem.theme.ReviewHubTokens
import com.reviewhub.domain.model.AlertSettings
import com.reviewhub.domain.model.Plan

@Composable
fun BillingRoute(
    onBack: () -> Unit,
    viewModel: BillingViewModel = hiltViewModel(),
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    BillingScreen(
        state = state,
        onBack = onBack,
        onSubscribe = viewModel::onSubscribe,
        onRestore = viewModel::onRestore,
        onAlertsChanged = viewModel::onAlertsChanged,
        trialDaysLeft = { viewModel.trialDaysLeft(state.entitlement) },
        onMessageShown = viewModel::onMessageShown,
        onErrorShown = viewModel::onErrorShown,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(
    state: BillingUiState,
    onBack: () -> Unit,
    onSubscribe: (String) -> Unit,
    onRestore: () -> Unit,
    onAlertsChanged: (AlertSettings) -> Unit,
    trialDaysLeft: () -> Long,
    onMessageShown: () -> Unit,
    onErrorShown: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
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
                        Text(stringResource(R.string.billing_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.billing_subtitle),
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
        if (state.isLoading) {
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
            if (state.isPurchasing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.billing_purchasing), style = MaterialTheme.typography.bodySmall)
            }

            SectionCard(title = stringResource(R.string.billing_title)) {
                val entitlement = state.entitlement
                Text(
                    text = when {
                        entitlement.trialActive ->
                            stringResource(R.string.billing_entitlement_trial, entitlement.locations)
                        entitlement.isActive ->
                            stringResource(R.string.billing_entitlement_active, entitlement.locations)
                        else -> stringResource(R.string.billing_entitlement_none)
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                if (entitlement.trialActive) {
                    Text(
                        text = stringResource(R.string.billing_trial_note, trialDaysLeft()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onRestore, enabled = !state.isPurchasing) {
                        Icon(
                            imageVector = Icons.Outlined.Restore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.billing_restore),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    TextButton(onClick = {}, enabled = false) {
                        Text(stringResource(R.string.billing_manage))
                    }
                }
            }

            SectionCard(title = stringResource(R.string.billing_plans_title)) {
                if (state.plans.isEmpty()) {
                    Text(
                        text = stringResource(R.string.billing_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.plans.forEachIndexed { index, plan ->
                        if (index > 0) HorizontalDivider()
                        PlanRow(
                            plan = plan,
                            isCurrent = state.entitlement.productId == plan.productId,
                            enabled = !state.isPurchasing,
                            onSubscribe = { onSubscribe(plan.productId) },
                        )
                    }
                }
            }

            SectionCard(title = stringResource(R.string.alerts_title)) {
                val alerts = state.alerts
                AlertToggle(
                    title = stringResource(R.string.alerts_push),
                    description = stringResource(R.string.alerts_push_desc),
                    checked = alerts.pushEnabled,
                    onCheckedChange = { onAlertsChanged(alerts.copy(pushEnabled = it)) },
                )
                HorizontalDivider()
                AlertToggle(
                    title = stringResource(R.string.alerts_bad_reviews),
                    description = stringResource(R.string.alerts_push_desc),
                    checked = alerts.badReviewAlerts,
                    onCheckedChange = { onAlertsChanged(alerts.copy(badReviewAlerts = it)) },
                )
                HorizontalDivider()
                AlertToggle(
                    title = stringResource(R.string.alerts_weekly),
                    description = stringResource(R.string.alerts_weekly_desc),
                    checked = alerts.weeklyDigest,
                    onCheckedChange = { onAlertsChanged(alerts.copy(weeklyDigest = it)) },
                )
                HorizontalDivider()
                AlertToggle(
                    title = stringResource(R.string.alerts_quiet),
                    description = stringResource(R.string.alerts_quiet_desc),
                    checked = alerts.quietHoursEnabled,
                    onCheckedChange = { onAlertsChanged(alerts.copy(quietHoursEnabled = it)) },
                )
                if (alerts.quietHoursEnabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(
                                R.string.alerts_quiet_start,
                                "%02d:00".format(alerts.quietStartHour),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = {
                            onAlertsChanged(alerts.copy(quietStartHour = (alerts.quietStartHour + 1) % 24))
                        }) {
                            Text("＋")
                        }
                        Text(
                            text = stringResource(
                                R.string.alerts_quiet_end,
                                "%02d:00".format(alerts.quietEndHour),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = {
                            onAlertsChanged(alerts.copy(quietEndHour = (alerts.quietEndHour + 1) % 24))
                        }) {
                            Text("＋")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanRow(
    plan: Plan,
    isCurrent: Boolean,
    enabled: Boolean,
    onSubscribe: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.WorkspacePremium,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.billing_locations, plan.locations),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = plan.formattedPrice
                    ?: stringResource(R.string.billing_trial_days, plan.trialDays),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isCurrent) {
            Text(
                text = stringResource(R.string.billing_current_plan),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            OutlinedButton(onClick = onSubscribe, enabled = enabled) {
                Text(stringResource(R.string.billing_subscribe))
            }
        }
    }
}

@Composable
private fun AlertToggle(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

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
