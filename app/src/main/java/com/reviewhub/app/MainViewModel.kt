package com.reviewhub.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.ThemePreference
import com.reviewhub.domain.repository.ReviewRepository
import com.reviewhub.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    reviewRepository: ReviewRepository,
) : ViewModel() {
    init {
        // Seed the demo data once so the first screen has content to render.
        viewModelScope.launch { reviewRepository.refresh() }
    }

    val theme: StateFlow<ThemePreference> = settingsRepository.observeTheme()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ThemePreference.SYSTEM,
        )
}
