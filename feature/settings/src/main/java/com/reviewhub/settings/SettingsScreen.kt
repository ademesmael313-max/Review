package com.reviewhub.settings

import androidx.annotation.StringRes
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
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.designsystem.components.LoadingState
import com.reviewhub.designsystem.components.locationLabel
import com.reviewhub.designsystem.theme.ReviewHubTokens
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.ReviewSource
import com.reviewhub.domain.model.ThemePreference

@Composable
fun SettingsRoute(
    onOpenAccounts: () -> Unit,
    onOpenBilling: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    SettingsScreen(
        state = state,
        onThemeSelected = viewModel::onThemeSelected,
        onPushToggled = viewModel::onPushToggled,
        onLowRatingToggled = viewModel::onLowRatingToggled,
        onDigestToggled = viewModel::onDigestToggled,
        onAccountToggled = viewModel::onAccountToggled,
        onScenarioSelected = viewModel::onScenarioSelected,
        onOpenAccounts = onOpenAccounts,
        onOpenBilling = onOpenBilling,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onThemeSelected: (ThemePreference) -> Unit,
    onPushToggled: (Boolean) -> Unit,
    onLowRatingToggled: (Boolean) -> Unit,
    onDigestToggled: (Boolean) -> Unit,
    onAccountToggled: (ReviewSource, Boolean) -> Unit,
    onScenarioSelected: (DemoScenario) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenBilling: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.settings_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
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
            SettingsCard(
                icon = Icons.Outlined.Place,
                titleRes = R.string.settings_locations,
                subtitleRes = R.string.settings_locations_subtitle,
            ) {
                state.locations.forEachIndexed { index, location ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Place,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = locationLabel(location),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.settings_account_connected),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            SettingsCard(
                icon = Icons.Outlined.Business,
                titleRes = R.string.settings_accounts,
                subtitleRes = R.string.settings_accounts_subtitle,
            ) {
                state.accounts.forEachIndexed { index, account ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = when (account.source) {
                                ReviewSource.GOOGLE -> Icons.Outlined.Business
                                ReviewSource.FACEBOOK -> Icons.Outlined.People
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (account.source == ReviewSource.GOOGLE) {
                                        R.string.settings_account_google
                                    } else {
                                        R.string.settings_account_facebook
                                    },
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = account.accountName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = account.connected,
                            onCheckedChange = { checked -> onAccountToggled(account.source, checked) },
                        )
                    }
                }
                HorizontalDivider()
                TextButton(
                    onClick = onOpenAccounts,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_manage_accounts))
                }
                HorizontalDivider()
                TextButton(
                    onClick = onOpenBilling,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_manage_billing))
                }
            }

            SettingsCard(
                icon = Icons.Outlined.Notifications,
                titleRes = R.string.settings_notifications,
                subtitleRes = R.string.settings_notifications_subtitle,
            ) {
                ToggleRow(
                    titleRes = R.string.settings_push,
                    descriptionRes = R.string.settings_push_desc,
                    checked = state.notifications.pushEnabled,
                    onCheckedChange = onPushToggled,
                )
                HorizontalDivider()
                ToggleRow(
                    titleRes = R.string.settings_low_rating,
                    descriptionRes = R.string.settings_low_rating_desc,
                    checked = state.notifications.lowRatingAlerts,
                    onCheckedChange = onLowRatingToggled,
                )
                HorizontalDivider()
                ToggleRow(
                    titleRes = R.string.settings_digest,
                    descriptionRes = R.string.settings_digest_desc,
                    checked = state.notifications.weeklyDigest,
                    onCheckedChange = onDigestToggled,
                )
            }

            SettingsCard(
                icon = Icons.Outlined.Palette,
                titleRes = R.string.settings_appearance,
                subtitleRes = R.string.settings_appearance_subtitle,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeChip(
                        label = stringResource(R.string.settings_theme_system),
                        selected = state.theme == ThemePreference.SYSTEM,
                        onClick = { onThemeSelected(ThemePreference.SYSTEM) },
                    )
                    ThemeChip(
                        label = stringResource(R.string.settings_theme_light),
                        selected = state.theme == ThemePreference.LIGHT,
                        onClick = { onThemeSelected(ThemePreference.LIGHT) },
                    )
                    ThemeChip(
                        label = stringResource(R.string.settings_theme_dark),
                        selected = state.theme == ThemePreference.DARK,
                        onClick = { onThemeSelected(ThemePreference.DARK) },
                    )
                }
            }

            SettingsCard(
                icon = Icons.Outlined.Science,
                titleRes = R.string.settings_demo,
                subtitleRes = R.string.settings_demo_subtitle,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipGroup {
                        ThemeChip(
                            label = stringResource(R.string.settings_demo_normal),
                            selected = state.scenario == DemoScenario.NORMAL,
                            onClick = { onScenarioSelected(DemoScenario.NORMAL) },
                        )
                        ThemeChip(
                            label = stringResource(R.string.settings_demo_loading),
                            selected = state.scenario == DemoScenario.LOADING,
                            onClick = { onScenarioSelected(DemoScenario.LOADING) },
                        )
                        ThemeChip(
                            label = stringResource(R.string.settings_demo_empty),
                            selected = state.scenario == DemoScenario.EMPTY,
                            onClick = { onScenarioSelected(DemoScenario.EMPTY) },
                        )
                    }
                    ChipGroup {
                        ThemeChip(
                            label = stringResource(R.string.settings_demo_error),
                            selected = state.scenario == DemoScenario.ERROR,
                            onClick = { onScenarioSelected(DemoScenario.ERROR) },
                        )
                        ThemeChip(
                            label = stringResource(R.string.settings_demo_offline),
                            selected = state.scenario == DemoScenario.OFFLINE,
                            onClick = { onScenarioSelected(DemoScenario.OFFLINE) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column {
                    Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(subtitleRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    @StringRes titleRes: Int,
    @StringRes descriptionRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(titleRes), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ChipGroup(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun ThemeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}
