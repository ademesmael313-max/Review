package com.reviewhub.settings

import com.reviewhub.domain.model.ConnectedAccount
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.NotificationSettings
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ThemePreference

data class SettingsUiState(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val notifications: NotificationSettings = NotificationSettings(),
    val accounts: List<ConnectedAccount> = emptyList(),
    val locations: List<ReviewLocation> = emptyList(),
    val scenario: DemoScenario = DemoScenario.NORMAL,
    val isLoading: Boolean = true,
)
