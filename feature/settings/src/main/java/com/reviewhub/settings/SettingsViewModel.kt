package com.reviewhub.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.NotificationSettings
import com.reviewhub.domain.model.ReviewSource
import com.reviewhub.domain.model.ThemePreference
import com.reviewhub.domain.repository.ReviewRepository
import com.reviewhub.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.observeTheme(),
                settingsRepository.observeNotifications(),
                settingsRepository.observeAccounts(),
                settingsRepository.observeLocations(),
                reviewRepository.observeScenario(),
            ) { theme, notifications, accounts, locations, scenario ->
                SettingsUiState(
                    theme = theme,
                    notifications = notifications,
                    accounts = accounts,
                    locations = locations,
                    scenario = scenario,
                    isLoading = false,
                )
            }.collect { state -> _uiState.value = state }
        }
    }

    fun onThemeSelected(preference: ThemePreference) {
        viewModelScope.launch { settingsRepository.setTheme(preference) }
    }

    fun onPushToggled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setNotifications(_uiState.value.notifications.copy(pushEnabled = enabled))
        }
    }

    fun onLowRatingToggled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setNotifications(_uiState.value.notifications.copy(lowRatingAlerts = enabled))
        }
    }

    fun onDigestToggled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setNotifications(_uiState.value.notifications.copy(weeklyDigest = enabled))
        }
    }

    fun onAccountToggled(source: ReviewSource, connected: Boolean) {
        viewModelScope.launch { settingsRepository.setAccountConnected(source, connected) }
    }

    fun onScenarioSelected(scenario: DemoScenario) {
        viewModelScope.launch { reviewRepository.setScenario(scenario) }
    }
}
